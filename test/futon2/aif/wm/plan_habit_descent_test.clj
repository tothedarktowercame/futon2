(ns futon2.aif.wm.plan-habit-descent-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.hole-fit :as fit]
            [futon2.aif.wm.plan-habit-descent :as descent]
            [futon2.aif.wm.plan-observation :as plan]))

;; CascadeBuildSituatedHabitWitness.lean:20–28,58–85. The witness
;; supplies its outcome directly, with both optional verdicts absent.
(def squares {false {:needs #{true} :yields #{false}}
              true {:needs #{} :yields #{true}}})
(def partial-build (plan/step [:add-square false] plan/partial-start))
(def good {:snapshot [#{true} partial-build] :fit nil :review nil})
(def bad (assoc good :snapshot [#{} partial-build]))
(def policy [#{false}])
(def noop [#{}])
(def e1 {noop 1 policy 1 [#{true}] 1 [#{false true}] 1})

(deftest two-start-witness
  (let [a (descent/descend squares e1 {good 1})
        b (descent/descend squares e1 {bad 1})]
    (is (= {:situation #{true} :cascade #{false}} (descent/situated-handed good)))
    (is (= {:situation #{} :cascade #{false}} (descent/situated-handed bad)))
    (is (= 1 (get-in a [:weights policy])))
    (is (= 0 (get-in b [:weights policy])))
    (is (not= (:weights a) (:weights b)))
    (is (= (assoc e1 [#{true}] 0 [#{false true}] 0) (:weights a)))
    (doseq [outcome [good bad]]
      (let [{:keys [situation cascade]} (descent/situated-handed outcome)]
        (is (= (descent/generated-unit-habit squares e1 situation cascade)
               (:weights (descent/descend squares e1 {outcome 1}))))))))

(deftest mixed-mass-without-normalization
  (is (= {:weights {policy 1/3 noop 1 [#{true}] 0 [#{false true}] 0}
          :support-empty? false}
         (descent/descend squares e1 {good 1/3 bad 2/3})))
  (is (= {policy 5/3 noop 7}
         (:weights (descent/descend squares {policy 5 noop 7} {good 1/3 bad 2/3}))))
  (is (= {:weights {policy 0} :support-empty? true}
         (descent/descend squares {policy 1} {bad 1})))
  (is (= {:weights {policy 0} :support-empty? true}
         (descent/descend squares {policy 1} {good 0}))))

(deftest projection-ignores-joinings-and-verdicts
  (let [changed (-> good
                    (assoc-in [:snapshot 1 :joinings] #{:j})
                    (assoc :fit :fits :review :could-not-say))]
    (is (= (descent/situated-handed good) (descent/situated-handed changed)))
    (is (= (descent/descend squares e1 {good 1})
           (descent/descend squares e1 {changed 1})))
    (is (= (descent/descend squares e1 {good 1})
           (descent/descend squares e1 {good 1/3 changed 2/3})))))

(deftest empty-units
  (doseq [start [#{} #{true} #{false} #{true false}]
          cascade [#{} #{true} #{false} #{true false}]]
    (is (descent/generates-units? squares start cascade [#{} #{} #{}]))))

(def chain {:a {:needs #{} :yields #{:x}}
            :b {:needs #{:x} :yields #{:y}}
            :c {:needs #{} :yields #{:z}}})

(deftest membership-and-supply
  (is (not (descent/generates-units? chain #{} #{:b} [#{:a}])))
  (is (not (descent/generates-units? chain #{} #{:a :b} [#{:b}])))
  (is (not (descent/generates-units? chain #{} #{:a :b} [#{:a :b}])))
  (is (descent/generates-units? chain #{} #{:a :b} [#{:a} #{} #{:b}]))
  (is (descent/generates-units? chain #{} #{:a :b :c} [#{:a :c} #{:b}])))

(deftest once-before-second-guard
  ;; A repeat also fails the guard because its yields are already held.
  ;; Count actual guard evaluations to distinguish the two checks.
  (let [guard fit/guard?
        calls (atom [])]
    (with-redefs [fit/guard? (fn [square available]
                              (swap! calls conj available)
                              (guard square available))]
      (is (not (descent/generates-units? chain #{} #{:a} [#{:a} #{:a}])))
      (is (= [#{}] @calls)))))

(deftest frontier-of-the-unit
  (is (descent/generates-units? chain #{} #{:a :c} [#{:a}]))
  (is (descent/generates-units? chain #{} #{:a :c} [#{:a :c}]))
  (is (not (descent/generates-units? chain #{:x} #{:a} [#{:a}])))
  (is (not (descent/generates-units? (assoc-in chain [:a :spoiled-by] #{:stop})
                                    #{:stop} #{:a} [#{:a}])))
  ;; Both guards hold, but a produces a need of b.
  (let [overlap (assoc-in chain [:a :yields] #{:x :z})]
    (is (descent/generates-units? overlap #{:x} #{:a :b} [#{:a}]))
    (is (descent/generates-units? overlap #{:x} #{:a :b} [#{:b}]))
    (is (not (descent/generates-units? overlap #{:x} #{:a :b} [#{:a :b}])))))

(deftest refusal-cases
  (doseq [[base mass reason] [[{} {good 1} :empty-e1]
                              [{policy -1} {good 1} :invalid-e1-weight]
                              [e1 {good -1/2} :invalid-outcome-mass]
                              [e1 {good 0.5} :invalid-outcome-mass]
                              [(assoc e1 [#{} #{}] 1) {good 1} :invalid-policy]
                              [{[:a] 1} {good 1} :invalid-policy]
                              [{:bad 1} {good 1} :invalid-policy]]]
    (is (= {:status :refused :reason reason} (descent/descend squares base mass))))
  (is (= {:status :refused :reason :invalid-policy}
         (descent/descend squares e1 {good 1} 2)))
  (is (= (descent/descend squares e1 {good 1})
         (descent/descend squares e1 {good 1} 1))))
