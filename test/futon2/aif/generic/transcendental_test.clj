(ns futon2.aif.generic.transcendental-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.transcendental :as t]))

(defn- contains-reference? [interval reference]
  ;; The double oracle is itself only good to an ulp, and certified intervals
  ;; can be narrower than double spacing, so allow 4 ulps either side.
  (let [margin (* 4 (Math/ulp (double reference)))]
    (<= (- (double (:lo interval)) margin) reference (+ (double (:hi interval)) margin))))

(deftest logarithm-intervals-contain-oracle
  (doseq [x [2 1/3 10]]
    (let [interval (t/ln-interval 20 x)]
      (is (contains-reference? interval (Math/log (double x))) (str x)))))

(deftest logarithm-width-shrinks-with-fuel
  (doseq [x [2 1/3 10]]
    (let [wide (t/ln-interval 5 x)
          narrow (t/ln-interval 20 x)]
      (is (< (- (:hi narrow) (:lo narrow))
             (- (:hi wide) (:lo wide))) (str x)))))

(deftest logarithm-is-tight-for-small-and-large-arguments
  ;; Before range reduction, 20 terms gave ln(1/1000) in [-16.1, 6.4].
  (doseq [x [1/1000 1/1000000 1000000 7/3]]
    (let [interval (t/ln-interval 20 x)]
      (is (contains-reference? interval (Math/log (double x))) (str x))
      (is (< (- (:hi interval) (:lo interval)) 1/1000000000) (str x))
      (is (neg? (:hi (t/ln-interval 20 1/1000)))))))

(deftest logarithm-domain-and-one
  (is (= [0 0] ((juxt :lo :hi) (t/ln-interval 0 1))))
  (is (= :log-domain (:reason (t/ln-interval 5 0)))))

(deftest entropy-and-kl-bound-the-lean-terms
  (testing "point entropy is exact"
    (is (= [0 0] ((juxt :lo :hi) (t/entropy 10 [1 0])))))
  (testing "KL top iff positive predicted mass meets zero preference"
    (is (= true (:top (t/kl 10 [1/2 1/2] [1 0])))))
  (testing "self KL contains zero"
    (let [result (t/kl 20 [1/3 2/3] [1/3 2/3])]
      (is (<= (:lo result) 0 (:hi result)))
      (is (= false (:top result))))))

(deftest interval-comparison-does-not-invent-order
  (is (= :lt (t/interval-compare {:lo 0 :hi 1} {:lo 2 :hi 3})))
  (is (= :gt (t/interval-compare {:lo 3 :hi 4} {:lo 1 :hi 2})))
  (is (= :overlap (t/interval-compare {:lo 0 :hi 2} {:lo 1 :hi 3}))))
