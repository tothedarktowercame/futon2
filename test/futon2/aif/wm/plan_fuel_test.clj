(ns futon2.aif.wm.plan-fuel-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.efe :as efe]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-first-fit-test :as fit]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-split-move-test :as split]
            [futon2.aif.wm.plan-fuel :as fuel]
            [futon2.aif.wm.plan-move :as move]
            [futon2.aif.wm.plan-typing-choice-test :as fixture]))

(def supply [(dissoc fit/alt :statement :verdict)])
(def ra [:type-hole "initial" ["press-alt" "press-v1"]])
(def rb [:fit-row "other"])
(def mixed-view fixture/fit-view)
(def mixed-save fixture/mixed-menu)

(defn padded [h & entries]
  (into (mapv #(vector :add-square %) entries) (repeat (- h (count entries)) [:hand-over])))

(deftest mathlib-list-order
  ;; Mathlib.Data.List.Defs.permutations and SituatedPlanFuel.lengthsAtFour, 761fc87acf.
  (is (= [[] [1] [2] [1 2] [3] [1 3] [2 3] [1 2 3]]
         (fuel/sublists [1 2 3] 4)))
  (is (= [[] [1] [2] [1 2] [3] [1 3] [2 3] [1 2 3]
          [4] [1 4] [2 4] [1 2 4] [3 4] [1 3 4] [2 3 4]]
         (fuel/sublists [1 2 3 4] 4)))
  (is (= [[1 2 3] [2 1 3] [3 2 1] [2 3 1] [3 1 2] [1 3 2]]
         (fuel/permutations [1 2 3])))
  (is (= [[1 2 3 4] [2 1 3 4] [3 2 1 4] [2 3 1 4] [3 1 2 4] [1 3 2 4]
          [4 3 2 1] [3 4 2 1] [3 2 4 1] [4 2 3 1] [2 4 3 1] [2 3 4 1]
          [4 1 2 3] [1 4 2 3] [1 2 4 3] [4 2 1 3] [2 4 1 3] [2 1 4 3]
          [4 1 3 2] [1 4 3 2] [1 3 4 2] [4 3 1 2] [3 4 1 2] [3 1 4 2]]
         (fuel/permutations [1 2 3 4])))
  (let [row (get-in ex/fresh [:mission :rows 0])
        saved (assoc ex/fresh :mission
                     (assoc (:mission ex/fresh) :rows
                            (mapv #(assoc-in row [:hole :id] %) ["a" "b" "c" "d"])
                            :want-of {"a" #{:a} "b" #{:b} "c" #{:c} "d" #{:d}}))]
    (is (= 41 (count (:plans (fuel/listing ex/view saved 4)))))))

(deftest mixed-comparison
  ;; SituatedPlanFuel.Example.five, mixedLeaders and mixedChoices, 761fc87acf.
  (let [plans [(padded 3) (padded 3 0) (padded 3 1) (padded 3 0 1) (padded 3 1 0)]
        returned {:kind :returned :reasons [["initial" []] ["other" []]]}]
    (doseq [[n label leaders] [[0 [:nothing-looked-at 0 5] []]
                              [2 [:best-found-within 2 2 3] [ra]]
                              [4 [:best-found-within 4 4 1] [ra]]
                              [5 [:complete 5 5] [ra rb]]
                              [6 [:complete 6 5] [ra rb]]]
            :let [{:keys [record move]} (fuel/decide mixed-view mixed-save supply 3 n)]]
      (is (= [0 1] (:entries record)))
      (is (= {0 ra 1 rb} (:actions record)))
      (is (= plans (into (:looked record) (:left record))))
      (is (= (min n 5) (count (:looked record))))
      (is (= label (:label record)))
      (is (= leaders (:leaders record)))
      (if (< n 5)
        (is (= returned move))
        (do
          (is (= ra (:action move)))
          (is (= [ra rb] (:plan-ties move))))))))

(deftest zero-fuel-and-strict-stop
  ;; SituatedPlanFuel.Example.atHalf, atTenth, atZero and stopTie, 761fc87acf.
  (let [failed (click/apply ex/view ex/typed ex/fill ex/failing)
        held (click/apply ex/view ex/typed ex/fill ex/passing)
        half (fuel/decide ex/view ex/typed [] 4 0)
        tenth (fuel/decide ex/view failed [] 4 0)]
    (is (= {:kind :act :action ex/fill :plan-ties [] :hole-ties []} (:move half)))
    (is (= {:kind :returned :reasons [["initial" [:not-better]]]} (:move tenth)))
    (is (fuel/check ex/view ex/typed [] 4 0 half))
    (with-redefs [fuel/listing (fn [& _] (throw (ex-info "searched before preemption" {})))]
      (is (= {:move {:kind :missing-pattern :row "initial" :key (get ra 2)}}
             (fuel/decide mixed-view mixed-save [] 3 0)))
      (is (= {:move {:kind :held-already}} (fuel/decide ex/view held [] 4 0))))
    (let [run step/run-trial]
      (with-redefs [step/run-trial (fn [model] (assoc (run model) :selected #{ex/fill :stop}))]
        (is (= :returned (get-in (fuel/decide ex/view ex/typed [] 4 0) [:move :kind])))))
    (doseq [n [nil -1 1/2 0.0 "5" :fuel]]
      (is (= {:refusal :invalid-plan-fuel} (fuel/decide mixed-view mixed-save supply 3 n))))))

(deftest agrees-with-ordinary-choice
  ;; SituatedPlanFuel.completeChoice and short, 761fc87acf, on existing fixtures.
  (doseq [[view saved patterns kinds]
          [[mixed-view mixed-save supply [:type-hole :fit-row]]
           [ex/view ex/fresh [] [:fit-row]]
           [split/view split/refused-on-list [ex/p split/q] [:fit-row :ask-split]]
           [split/written-view split/drafted [ex/p split/q] [:fit-row :split-by]]]]
    (let [listed (fuel/listing view saved 4)
          n (count (:plans listed))
          done (fuel/decide view saved patterns 4 n)
          short (fuel/decide view saved patterns 4 (dec n))]
      (is (pos? n))
      (is (= kinds (mapv #(first (get (:actions listed) %)) (:entries listed))))
      (is (= (move/decide-move view saved patterns 4) (:move done)))
      (is (fuel/check view saved patterns 4 n done))
      (is (= (move/reasons saved) (get-in short [:move :reasons])))
      (is (= 1 (count (get-in short [:record :left])))))))

(deftest budget-count-and-replay
  ;; PlanSearch.partition, bookkeeping and complete, 761fc87acf. Observe the
  ;; actual EFE evaluator's input and inspect the same columns in the record.
  (let [calls (atom [])
        rate efe/expected-free-energies
        run (fn [n]
              (with-redefs [efe/expected-free-energies
                            (fn [f m ps os t]
                              (when (= 3 (:horizon m)) (swap! calls conj ps))
                              (rate f m ps os t))]
                (fuel/decide mixed-view mixed-save supply 3 n)))
        empty-scan (run 0)
        zero-batches @calls
        partial-scan (run 2)]
    (is (empty? zero-batches))
    ;; Action indices here are two entries followed by hand-over. The
    ;; trial checker can replay scores, but every batch must be this prefix.
    (is (seq @calls))
    (is (= #{[[2 2 2] [0 2 2]]} (set @calls)))
    (is (nil? (:trial empty-scan)))
    (is (fuel/check mixed-view mixed-save supply 3 2 partial-scan))
    (is (false? (fuel/check mixed-view mixed-save supply 3 3 partial-scan)))
    (doseq [altered [(assoc-in partial-scan [:record :fuel] 3)
                     (update-in partial-scan [:record :entries] (comp vec reverse))
                     (-> partial-scan (update-in [:record :looked] conj (padded 3 1))
                         (update-in [:record :left] #(vec (rest %))))
                     (assoc-in partial-scan [:record :leaders] [rb])
                     (assoc-in partial-scan [:trial :stop] 1)]]
      (is (false? (fuel/check mixed-view mixed-save supply 3 2 altered))))))

(deftest request-entries-keep-click-order
  ;; SituatedPlanFuel.requestOrder, 761fc87acf. These ids sort in reverse of
  ;; the click menu.
  (let [saved (-> mixed-save (assoc :trail []) (update-in [:mission :rows] (comp vec reverse)))
        result (fuel/listing mixed-view saved 3)]
    (is (= [[:fit-row "other"] [:fit-row "initial"]]
           (mapv #(get (:actions result) %) (:entries result))))))

(deftest catalogue-entries-keep-click-order
  ;; SituatedPlanFuel.catalogueOrder and SituatedMove.names, 761fc87acf.
  ;; The physical model indexes fits by row id. The scan lists the catalogue
  ;; in click order and retains the engine indices in its policies.
  (let [other (assoc-in fit/second-pattern [:square :then] #{1})
        saved (-> mixed-save
                  (assoc :trail (conj (:trail mixed-save) (fixture/fitted-note other)))
                  (update-in [:mission :rows] (comp vec reverse)))
        result (fuel/listing fixture/view saved 3)
        ordinary (move/catalogue fixture/view saved (conj supply (dissoc other :verdict :statement)))]
    (is (= ["other" "initial"] (mapv (comp :row-id first) ordinary)))
    (is (= [1 0] (:entries result)))
    (is (= [(padded 3) (padded 3 1) (padded 3 0) (padded 3 1 0) (padded 3 0 1)]
           (:plans result)))))
