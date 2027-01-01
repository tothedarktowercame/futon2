(ns futon2.aif.wm.plan-preference-lean-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.plan-observation :as observation]
            [futon2.aif.wm.plan-preference :as preference]
            [futon2.aif.wm.plan-situated-model :as situated]))

(defn- with-joining [outcome]
  {:pre [(map? outcome)]}
  (assoc outcome :snapshot [(first (:snapshot outcome))
                            (assoc (second (:snapshot outcome)) :joinings #{:unit})]))

(defn- unit-outcomes []
  ;; Double the empty-joining product to include both subsets of Unit.
  (let [base (situated/outcomes #{:unit} {:unit {}})]
    (into base (mapv with-joining base))))

(deftest wanted-fact-values
  ;; 6c69a2b116 CascadeBuildPlanPreference.WantedFact.total, values,
  ;; strictly_preferred, canonical, with Partial Unit Unit and Option Verdict.
  (let [wanted #{:unit}
        outcomes (unit-outcomes)
        absent (observation/observation #{} observation/partial-start nil nil)
        present (observation/observation wanted observation/partial-start nil nil)
        canonical (preference/canonical-plan wanted outcomes)]
    (is (= 768 (count canonical)))
    (is (= 1536 (reduce +' (map #(preference/plan-preference wanted %) outcomes))))
    (is (= 1/1536 (canonical absent)))
    (is (= 1/512 (canonical present)))
    (is (< (canonical absent) (canonical present)))
    (is (= 1 (reduce +' (vals canonical))))
    (is (= 1/1536 (canonical (assoc absent :fit :fits :review :does-not))))))

(deftest finish-visibility
  ;; 6c69a2b116 CascadeBuildPlanPreference.WantedFact.final_finish_invisible,
  ;; distinct_finishes, values. Both finishes share a visible start.
  (let [wanted #{:unit}
        outcomes (unit-outcomes)
        canonical (preference/canonical-plan wanted outcomes)
        a {:start #{} :finish #{} :partial observation/partial-start}
        b (assoc a :finish wanted)
        first-reading (observation/observation (:start a) (:partial a) nil nil)
        second-reading (observation/observation (:start b) (:partial b) nil nil)]
    (is (not= (:finish a) (:finish b)))
    (is (= 1/1536 (canonical first-reading) (canonical second-reading)))
    (is (= (canonical (assoc first-reading :fit :fits :review :could-not-say))
           (canonical (assoc second-reading :fit :fits :review :could-not-say))))
    (is (= 1/512 (canonical (assoc second-reading :snapshot [(:finish b) (:partial b)]))))))

(deftest each-wanted-fact
  ;; 6c69a2b116 CascadeBuildPlanPreference.factBase, factWeight, PlanPreference,
  ;; weight_lt, complete_max, irrelevant, further.
  (let [wanted #{:a :b}
        outcome (observation/observation #{:a} observation/partial-start nil nil)
        complete (assoc-in outcome [:snapshot 0] #{:a :b :extra})]
    (is (= 3 (preference/fact-base)))
    (is (= 1 (preference/fact-weight wanted #{})))
    (is (= 3 (preference/plan-preference wanted outcome)))
    (is (= 9 (preference/plan-preference wanted complete)))
    (is (= 9 (preference/fact-weight wanted wanted)))
    (is (= 1 (preference/plan-preference #{} outcome)))))
