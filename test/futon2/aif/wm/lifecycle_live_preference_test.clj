(ns futon2.aif.wm.lifecycle-live-preference-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.learned-preferences :as preferences]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]
            [futon2.aif.wm.plan-move :as move]
            [futon2.aif.wm.plan-next-move :as next-move]
            [futon2.aif.wm.plan-typing-choice :as plan]
            [futon2.aif.wm.whole-click :as whole]))

(def seed (:counts (cost/initial-costs)))
(def initial (preferences/initial-book))
(def levels [:low :medium :high :over-budget])

(defn receipt [id kind k]
  {:id (str id) :kind kind :mark [:whole k]})

(defn pass-book [levels]
  (reduce (fn [book [i k]]
            (preferences/observe book (receipt i :attempt-fill k) :attempt-fill :passing-witness))
          initial (map-indexed vector levels)))

(defn typed-at [b readout]
  (assoc (assoc-in ex/typed [:mission :rows 0 :belief] b) :current readout))

(defn scores [saved]
  (mapv :g (:actions (click/choose ex/view saved))))

(defn close-interval? [{:keys [lo hi]} value]
  ;; The test computes the real-valued expression independently. Code under
  ;; test computes a rational enclosure, with no floating-point arithmetic.
  (and lo hi (<= (- value 1e-10) (double lo) (double hi) (+ value 1e-10))))

(defn midpoint [{:keys [lo hi]}]
  (double (/ (+ lo hi) 2)))

(deftest starting-readout
  ;; Theorems startingReadout and startWin. Byte comparison also against
  ;; the marked starting costs, which have the same model as a bare save.
  (let [readout (preferences/project seed initial)]
    (is (= {:costs seed :learned nil} readout))
    (is (= (preferences/lower-preference initial)
           (preferences/readout-preference readout (:observations settings/settings))
           (settings/preference)))
    (is (= (settings/preference step/observations)
           (preferences/readout-preference readout step/observations)))
    (is (= (preferences/book-error {}) (preferences/project seed {})))
    (is (= :invalid-cost-counts (:build-error (click/choose ex/view (typed-at 1/2 seed)))))
    (doseq [saved [ex/typed (typed-at 1/10 nil)]]
      (let [a (click/choose ex/view saved)
            b (click/choose ex/view (assoc saved :current readout))]
        (is (= a b))
        (is (= (pr-str a) (pr-str b)))))))

(deftest one-pass-and-order
  ;; scores and half. Each k means one pass at that level independently.
  (let [base (preferences/project seed initial)]
    (doseq [k levels
            :let [book (pass-book [k])
                  readout (preferences/project seed book)
                  level-weight (get-in initial [:lower :counts k])]]
      (is (= (get-in book [:lower :counts]) (:learned readout)))
      (is (true? (click/wins readout 1/2)))
      (doseq [b [1/2 1/10]
              :let [saved (typed-at b readout)
                    cell (cost/cost-forecast seed :attempt-fill)
                    pass-mass (* (get cell k) (+ (* b 9/10) (* (- 1 b) 1/10)))
                    rise (Math/log (/ 11.0 10.0))
                    old-scores (scores (typed-at b base))
                    new-scores (scores saved)]]
        (is (close-interval? (second new-scores) (+ (midpoint (second old-scores)) rise)))
        (is (close-interval? (first new-scores)
                             (+ (midpoint (first old-scores)) rise
                                (- (* pass-mass (Math/log (/ (+ level-weight 1) level-weight)))))))))
    (let [picked [:passing-witness :low]
          learned (preferences/project seed (pass-book [:low]))
          model (click/trial ex/view (typed-at 1/2 learned))
          preference (first (:C model))
          before (settings/preference step/observations)
          in-other-order (zipmap (:observations settings/settings)
                                 (preferences/lower-preference (pass-book [:low])))]
      (is (= (mapv in-other-order (:observations model)) preference))
      (doseq [[observation a b] (map vector (:observations model) preference before)]
        (is (if (= picked observation) (> a b) (< a b))))
      (let [decision (click/choose ex/view (typed-at 1/2 learned))]
        (is (= {:source :learned :masses preference} (get-in decision [:provisional :preference])))
        (is (= "LifecyclePreferenceTable.Readout.preference"
               (get-in decision [:provisional :sources :preference])))
        (is (= [preference preference] (get-in decision [:trial :step 0 :C])))))))

(deftest guarded-readings-and-cheap-wait
  ;; readings, guardedOrder and the cheapWait, costShift, freshScores example.
  (let [marks (for [n (range 3) k levels kind [:attempt-fill :stop]]
                [(receipt [n k kind] kind k) kind (when (= kind :attempt-fill) :recorded-mismatch)])
        book (reduce (fn [b [r kind verdict]] (preferences/observe b r kind verdict)) initial marks)
        readout (preferences/project seed book)
        wait (receipt "wait" :stop :low)
        price (cost/update-costs (cost/initial-costs) wait)
        waiting-book (preferences/observe initial wait :stop nil)
        waiting (preferences/project (:counts price) waiting-book)
        a (mapv :g (:actions (step/run-trial (click/direct 1/2))))
        b (scores (typed-at 1/2 waiting))]
    (is (= (preferences/lower-preference initial) (preferences/lower-preference book)))
    (is (= 24 (count (get-in book [:lower :history]))))
    (is (nil? (:learned readout)))
    (is (false? (click/wins readout 1/10)))
    (is (= {:costs (:counts price) :learned nil} waiting))
    (is (close-interval? (first b) (+ (midpoint (first a)) (/ (Math/log 2) 42))))
    (is (close-interval? (second b) (+ (midpoint (second a)) (/ (* 5 (Math/log 2)) 231))))
    (is (= ex/fill (:action (move/decide-move ex/view (typed-at 1/2 waiting) [] 4))))))

(defn low-passes [n]
  (let [levels (repeat n :low)
        table (cost/carry-costs (cost/initial-costs)
                                (mapv #(receipt % :attempt-fill :low) (range n)))]
    (preferences/project (:counts table) (pass-book levels))))

(deftest learned-hand-over
  ;; The three/four boundary is a calculation. The movement through the
  ;; Clojure plan and the hole trial is a separate prepared fixture.
  (let [base (typed-at 1/10 (preferences/project seed initial))
        three (typed-at 1/10 (low-passes 3))
        four (typed-at 1/10 (low-passes 4))]
    (doseq [[saved expected] [[three [3.1099747328618 3.082228149673072]]
                              [four [3.153212308078568 3.156336121826795]]]
            [interval value] (map vector (scores saved) expected)]
      (is (close-interval? interval value)))
    (is (false? (click/beats three "initial")))
    (is (true? (click/beats four "initial")))
    (is (= :stop (:selected (click/choose ex/view three))))
    (is (= ex/fill (:selected (click/choose ex/view four))))
    (is (= #{} (plan/attempts ex/view base)))
    (is (= #{"initial"} (plan/attempts ex/view four)))
    (is (= :returned (:kind (move/decide-move ex/view base [] 4))))
    (is (= ex/fill (:action (move/decide-move ex/view four [] 4))))
    (let [decision (next-move/choose ex/view four 4)]
      (is (= (scores four) (mapv :g (get-in decision [:hole :actions]))))
      (is (next-move/check ex/view four 4 decision))
      (is (not (next-move/check ex/view base 4 decision))))))

(deftest supplied-preference-must-match
  ;; Prepared real records with one differing model field. Use the same
  ;; cost counts for all three books so that the field refused is C.
  (let [a (typed-at 1/2 (preferences/project seed (pass-book [:low])))
        b (typed-at 1/2 (preferences/project seed (pass-book [:medium])))
        c (typed-at 1/2 (preferences/project seed initial))
        result (click/click ex/view a ex/failing)
        record (get-in result [:decision :trial])]
    (is (= :valid (:run (engine/check-record record))))
    (is (= {:valid? true :failures #{}} (click/check ex/view a ex/failing result)))
    (doseq [other [b c]]
      (let [settings (step/settings-for (click/trial ex/view other))
            verdict (engine/check-record record settings)
            checked (click/check ex/view other ex/failing result)]
        (is (= :invalid (:run verdict)))
        (is (= :supplied (:settings-source verdict)))
        (is (= #{:C} (set (map :field (:errors verdict)))))
        (is (false? (:valid? checked)))
        (is (contains? (:failures checked) :C))))))

(deftest working-copy-only
  ;; WholeClick.working and persisted. There is no supplied book yet.
  (let [table (cost/update-costs (cost/initial-costs) (receipt "wait" :stop :low))
        projected (low-passes 4)]
    (is (identical? ex/typed (whole/working (cost/initial-costs) ex/typed)))
    (is (= {:costs (:counts table) :learned nil} (:current (whole/working table ex/typed))))
    (is (= ex/typed (cost/persisted (assoc ex/typed :current projected))))))
