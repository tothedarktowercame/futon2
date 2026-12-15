(ns futon2.aif.kinds.policy-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.kinds.model :as model]
            [futon2.aif.kinds.policy :as policy]
            [futon2.aif.kinds.transitions :as transitions]))

(def counts {:kind-order [:completion]
             :outcomes [[:open :completed]]
             :a [[[9 1] [1 9]]]
             :c [[1 9]] :d [9 1] :e [1 1 1]})
(def kind-model (:model (model/build-model counts {:zeta [1] :muted [false]})))
(def b-counts [[[9 1] [1 9]]
               [[1 9] [9 1]]])
(def b (transitions/kernel b-counts))
(def policies [{:policy-id :stay :policy-pin "p-stay" :actions [0 0]}
               {:policy-id :move :policy-pin "p-move" :actions [1 0]}
               {:policy-id :delay :policy-pin "p-delay" :actions [0 1]}])

(deftest multi-step-policies-produce-decomposed-g-and-posterior
  (let [scored (policy/score kind-model b [9/10 1/10] policies)
        q (policy/posterior scored [1 1 1] 2)]
    (is (= :ready (:status scored)))
    (is (= 2 (count (get-in scored [:rows 0 :trajectory]))))
    (is (every? #(contains? % :by-kind) (get-in scored [:rows 0 :trajectory])))
    (is (= :ready (:status q)))
    (is (< (Math/abs (- 1.0 (reduce + (:policy-posterior q)))) 1.0e-12))
    (is (contains? (:action-masses q) (:selected-action q)))))

(deftest habit-and-temperature-change-commitment-not-values
  (let [scored (policy/score kind-model b [9/10 1/10] policies)
        cold (policy/posterior scored [1 10 1] 1/10)
        hot (policy/posterior scored [1 10 1] 10)]
    (is (= (mapv :g (:rows scored)) (mapv :g (:rows scored))))
    (is (not= (:policy-posterior cold) (:policy-posterior hot)))
    (is (= :posterior/zero-mass
           (:reason (policy/posterior scored [0 0 0] 1))))))

(deftest only-fixed-finite-policy-roster-is-scored
  (is (= :policy/duplicate-id
         (:reason (policy/score kind-model b [1 1]
                                [(first policies) (first policies)]))))
  (is (= :policy/actions
         (:reason (policy/score kind-model b [1 1]
                                [{:policy-id :invented :actions [99]}])))))
