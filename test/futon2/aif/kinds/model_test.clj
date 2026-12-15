(ns futon2.aif.kinds.model-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.kinds.model :as model]))

(def counts
  {:kind-order [:linked :completion]
   :outcomes [[:open :eased] [:stopped :completed]]
   :a [[[3 1] [1 3]] [[3 1] [1 3]]]
   :c [[1 3] [1 4]] :d [1 1] :e [1]})
(def precision {:zeta [2 0] :muted [false true]})

(deftest informative-product-updates-belief-and-decomposes-g
  (let [built (model/build-model counts precision)
        m (:model built)
        observation [{:received? true :vector [1 0]}
                     {:received? true :vector [0 1]}]
        inferred (model/infer m [1/2 1/2] observation)
        g (model/expected-free-energy m [3/4 1/4])]
    (is (= :ready (:status built)))
    ;; zeta 2 maps (3/4,1/4) to (9/10,1/10); the point favours state 0.
    (is (< 0.89 (first (:posterior inferred)) 0.91))
    ;; Muted kind is uniform even though its learned Ak is informative.
    (is (= [0.5 0.5] (get-in m [:az 1 0])))
    (is (= :ready (:status g)))
    (is (= 2 (count (:by-kind g))))
    (is (every? #(and (number? (:risk %)) (number? (:ambiguity %))) (:by-kind g)))))

(deftest shadow-ranking-is-finite-and-reproducible
  (let [m (:model (model/build-model counts precision))
        policies [{:id :stay :predicted-states [3/4 1/4]}
                  {:id :move :predicted-states [1/4 3/4]}]
        a (model/rank-policies m policies)]
    (is (= :ready (:status a)))
    (is (= a (model/rank-policies m policies)))
    (is (= #{:stay :move} (set (:ranking a))))))

(deftest model-and-inference-refuse-malformed-inputs
  (doseq [[reason result]
          [[:model/kind-dimension (model/build-model (assoc counts :c [[1 2]]) precision)]
           [:model/counts-positive (model/build-model (assoc-in counts [:c 0 0] 0) precision)]
           [:model/muted-zeta (model/build-model counts (assoc precision :zeta [2 1]))]
           [:infer/prior (model/infer (:model (model/build-model counts precision)) [1 0]
                                     [{:received? true :vector [1 0]}
                                      {:received? true :vector [0 1]}])]
           [:infer/vectors (model/infer (:model (model/build-model counts precision)) [1 1]
                                       [{:received? false :vector [1 0]}
                                        {:received? true :vector [0 1]}])]
           [:g/state-distribution
            (model/expected-free-energy (:model (model/build-model counts precision)) [1])]]]
    (testing (name reason) (is (= reason (:reason result))))))
