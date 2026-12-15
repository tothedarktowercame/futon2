(ns futon2.aif.kinds.precision-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.kinds.model :as model]
            [futon2.aif.kinds.precision :as precision]))

(def counts {:kind-order [:linked :outside]
             :outcomes [[:open :eased] [:no :yes]]
             :a [[[3 1] [1 3]] [[2 2] [2 2]]]
             :c [[1 2] [1 1]] :d [1 1] :e [1]})
(def base-model (:model (model/build-model counts {:zeta [1 0] :muted [false true]})))
(def steps [{:kinds [{:received? true :vector [1 0]}
                     {:received? false :vector [0 0]}]
             :smoothed [1/2 1/2]}])
(def settings {:floor 1/10 :omega 3/4 :rate0 [1 2] :rate1 [1 2]
               :muted [false true]})

(deftest informative-kind-settles-and-muted-kind-carries
  (let [result (precision/settle base-model steps settings)
        p (:precision result)
        checked (precision/validate base-model steps p 1.0e-9)]
    (is (= :ready (:status result)))
    (is (:valid? checked) (pr-str checked))
    (is (not= 1.0 (first (:zeta p))))
    (is (= 0 (second (:zeta p))))
    (is (= 2 (second (:next p))))
    (is (<= (first (:iterations p)) 1000))))

(deftest precision-check-catches-the-real-producer-errors
  (let [p (:precision (precision/settle base-model steps settings))
        prior-z (/ 1.0 (first (:rate0 settings)))
        wrong-rate (assoc-in p [:rate 0]
                             (precision/rate-of (:ak base-model) steps
                                                (first (:rate0 settings)) 0 prior-z))
        omitted (assoc-in p [:rate 0] (first (:rate0 settings)))
        wrong-next (update-in p [:next 0] + 1/10)]
    (is (false? (get-in (precision/validate base-model steps wrong-rate 1.0e-9)
                        [:clauses :rate-eq])))
    (is (false? (get-in (precision/validate base-model steps omitted 1.0e-9)
                        [:clauses :rate-eq])))
    (is (false? (get-in (precision/validate base-model steps wrong-next 1.0e-9)
                        [:clauses :next])))))
