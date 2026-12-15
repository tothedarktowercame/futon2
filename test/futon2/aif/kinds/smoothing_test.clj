(ns futon2.aif.kinds.smoothing-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.kinds.model :as model]
            [futon2.aif.kinds.smoothing :as smoothing]
            [futon2.aif.kinds.transitions :as transitions]))

(def counts {:kind-order [:completion] :outcomes [[:open :completed]]
             :a [[[9 1] [1 9]]] :c [[1 1]] :d [1 1] :e [1]})
(def m (:model (model/build-model counts {:zeta [1] :muted [false]})))
(def b (transitions/kernel [[[9 1] [1 9]] [[1 9] [9 1]]]))
(def observations [[{:received? true :vector [1 0]}]
                   [{:received? true :vector [0 1]}]])

(deftest forward-backward-estimate-is-recomputed-from-sealed-inputs
  (let [r (smoothing/recompute m b [1/2 1/2] observations [1])
        xs (get-in r [:result :smoothed])]
    (is (= :ready (:status r)))
    (is (= 2 (count xs)))
    (is (every? #(< (Math/abs (- 1.0 (reduce + %))) 1.0e-12) xs))
    (is (not= (first xs) (get-in r [:result :filters 0])))
    (is (:valid? (smoothing/certify-recorded r xs)))))

(deftest self-consistent-but-unrecomputed-record-is-refused
  (let [r (smoothing/recompute m b [1/2 1/2] observations [1])]
    (is (false? (:valid? (smoothing/certify-recorded r [[1/2 1/2] [1/2 1/2]]))))
    (is (= :smoothing/action-count
           (:reason (smoothing/recompute m b [1/2 1/2] observations []))))))
