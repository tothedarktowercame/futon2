(ns futon2.aif.wm.selection-learned-preference-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.transcendental :as real]
            [futon2.aif.wm.learned-preferences :as pref]
            [futon2.aif.wm.mission-record :as record]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.selection-feasibility :as feasibility]
            [futon2.aif.wm.selection-feasibility-test :as ex]
            [futon2.aif.wm.selection-skim :as skim]
            [futon2.aif.wm.selection-skim-test :as fixture]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as w]))

(def one (assoc-in (fixture/field [w/a]) [:raw :relation] (constantly :focus)))
(def failed (assoc-in one [:saved "a"] (update w/typed :trail conj ex/failed ex/after-result)))
(def focused (pref/close-click (pref/initial-book) "delivered" :focused))

(defn run-input [input]
  (run/run (:raw (whole/ready input))))

(defn overlap? [a b]
  (and (:lo a) (:hi a) (:lo b) (:hi b)
       (<= (:lo a) (:hi b)) (<= (:lo b) (:hi a))))

(deftest starting-book-compatibility
  ;; WholeClick.startingPreference and skimAtStart.
  (doseq [input [w/input failed fixture/pair fixture/three]]
    (let [initial (assoc input :preferences (pref/initial-book))
          outputs (fn [i] [(run-input i)
                           (whole/click i (constantly w/fit-reply) 1)
                           (skim/skim-next i #{"a" "b" "c"})
                           (skim/skim-fields i "a")])
          before (outputs input)
          after (outputs initial)]
      (is (= before after))
      (is (= (pr-str before) (pr-str after))))))

(deftest ready-reads-the-book
  ;; WholeClickLearning.Skim.liveMass and stopShift.
  (let [raw (:raw (whole/ready (assoc failed :preferences focused)))
        weights (:preference raw)
        stop (:interval (record/stop-score weights))
        start (:interval (record/stop-score feasibility/preference))]
    (is (= 30/2453 (get weights 3)))
    (is (= 300/2453 (get weights 4)))
    (is (overlap? stop (real/ln-interval 30 2453/300)))
    (is (overlap? start (real/ln-interval 30 223/30)))
    (is (< (:hi start) (:lo stop)))))

(deftest ready-replaces-after-feed
  (let [input (assoc failed :preferences focused)
        result (run-input input)
        expected (pref/selection-preference focused)]
    (is (= feasibility/preference (:preference (whole/feed (:saved input) (:raw input)))))
    (is (not= feasibility/preference expected))
    (is (= expected (get-in result [:record :alternatives 0 :preference])))
    (is (= expected (get-in result [:outside-lean-record :provisional :preference :value])))
    (is (re-find #"LifecyclePreferenceTable.selectionC"
                 (get-in result [:outside-lean-record :provisional :preference :reason])))))

(deftest skim-uses-the-learned-stop
  ;; WholeClickLearning.Skim.noteDiff and WholeClick.skimNumbers.
  (let [input (assoc failed :preferences focused)
        best skim/best
        stop-preferences (atom [])
        [ask fields] (with-redefs [skim/best (fn [stop scores]
                                               (swap! stop-preferences conj (get-in stop [:terms 0 0 1]))
                                               (best stop scores))]
                       [(:ask (skim/skim-next input #{"a"})) (skim/skim-fields input "a")])
        p (:before fields)
        r (skim/r p)
        weighted (real/add-interval (real/scale-interval r (:if-yes fields))
                                    (real/scale-interval (- 1 r) (:if-no fields)))]
    (is (seq @stop-preferences))
    (is (every? #(= (pref/selection-preference focused) %) @stop-preferences))
    (is (= "a" (:id ask)))
    (is (= 2/11 p))
    (is (= 2/83 (skim/after p :no)))
    (is (= 2/83 (get-in (run-input (fixture/answer input ask :no nil))
                        [:record :alternatives 0 :chance])))
    (is (overlap? (:if-no fields) (real/ln-interval 30 2453/300)))
    (is (= (:best ask) (:if-no fields)))
    (is (overlap? (:price fields) weighted))))

(deftest check-requires-the-used-preference
  (let [raw (:raw (whole/ready (assoc failed :preferences focused)))
        result (run/run raw)
        changed (:raw (whole/ready failed))
        bad (run/check changed result)]
    (is (:valid? (run/check raw result)))
    (is (false? (:valid? bad)))
    (is (contains? (:failures bad) :preference))))

(deftest damaged-book-refuses-the-click
  (doseq [book [nil {} (assoc (pref/initial-book) :upper {})]]
    (let [input (assoc one :preferences book)
          result (whole/decide input)]
      (is (= {:refusal [:invalid-preference-book]} (:raw (whole/ready input))))
      (is (= :outside-lean (:kind result)))
      (is (= [:layer-1 :reader [:invalid-preference-book]] (:reason result)))
      (is (nil? (run/selected (:run result))))
      (is (= {} (skim/skim-next input #{"a"}))))))

(deftest learned-book-can-change-selection
  ;; New prepared fixture. Repeated not-yet-evaluated endings favor stopping.
  (let [book (reduce #(pref/close-click %1 (str "closed-" %2) :not-yet-evaluated)
                     (pref/initial-book) (range 100))
        before (run-input one)
        after (run-input (assoc one :preferences book))]
    (is (= 1 (run/selected before)))
    (is (nil? (run/selected after)))
    (let [g #(get-in % [:record :alternatives 0 :g])
          stop #(get-in % [:record :stop-g])]
      (is (< (:hi (g before)) (:lo (stop before))))
      (is (< (:hi (stop after)) (:lo (g after))))
      (is (fixture/near? (g before) 1211564/1000000 1/1000000))
      (is (fixture/near? (stop before) 2005974/1000000 1/1000000))
      (is (fixture/near? (g after) 3609459/1000000 1/1000000))
      (is (fixture/near? (stop after) 81947/1000000 1/1000000)))))
