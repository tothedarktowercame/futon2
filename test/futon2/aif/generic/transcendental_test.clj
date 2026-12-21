(ns futon2.aif.generic.transcendental-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.transcendental :as t]))

(defn- contains-reference? [interval reference]
  ;; The double oracle is itself only good to an ulp, and certified intervals
  ;; can be narrower than double spacing, so allow 4 ulps either side.
  (let [margin (* 4 (Math/ulp (double reference)))]
    (<= (- (double (:lo interval)) margin) reference (+ (double (:hi interval)) margin))))

(defn- integer-power [base exponent]
  (reduce *' 1 (vec (repeat exponent base))))

(deftest relative-outward-rounding-preserves-containment-and-sign
  (doseq [value [1/3 -1/3 -22/7 (/ (integer-power 10 40) 7)]]
    (let [rounded (t/round-outward 20 {:lo value :hi value})]
      (is (<= (:lo rounded) value (:hi rounded)))
      (is (< (:lo rounded) value))
      (is (> (:hi rounded) value))
      (is (<= (- (:hi rounded) (:lo rounded))
              (* (if (neg? value) (- value) value) (/ 2 (integer-power 2 20)))))
      (is (= (pos? value) (pos? (:lo rounded))))
      (is (= (neg? value) (neg? (:hi rounded))))))
  (let [rounded (t/round-outward 20 {:lo -1/3 :hi 1/3})]
    (is (<= (:lo rounded) -1/3))
    (is (>= (:hi rounded) 1/3)))
  (let [tiny (/ 1 (* 3 (integer-power 2 200)))
        rounded (t/round-outward 8 {:lo tiny :hi tiny})]
    (is (pos? (:lo rounded))))
  (is (= {:lo 3/8 :hi 3/8}
         (t/round-outward 8 {:lo 3/8 :hi 3/8}))))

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

(deftest exponential-intervals-contain-oracle
  (doseq [x [0 1/3 -1/3 1 -5 10 -20 7/2]]
    (let [interval (t/exp-interval 20 x)]
      (is (contains-reference? interval (Math/exp (double x))) (str x))
      (is (< (- (:hi interval) (:lo interval)) 1/1000000000) (str x)))))

(deftest exponential-width-shrinks-with-fuel
  (doseq [x [1/3 -1/3 1 -5 10 -20 7/2]]
    (let [wide (t/exp-interval 8 x)
          narrow (t/exp-interval 20 x)]
      (is (< (- (:hi narrow) (:lo narrow))
             (- (:hi wide) (:lo wide))) (str x)))))

(deftest exponential-lower-bound-is-positive-at-low-fuel
  (is (pos? (:lo (t/exp-interval 2 -50)))))

(deftest exponential-logarithm-round-trip
  (doseq [x [1/1000 3/2 100]]
    (let [logged (t/ln-interval 20 x)
          result (t/exp-of-interval 20 logged)]
      (is (<= (:lo result) x (:hi result)) (str x)))))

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

(deftest exponential-clamp-keeps-low-fuel-enclosures-positive
  ;; At fuel 0 the Taylor sum is 0 with radius 2, and at fuel 1 with
  ;; y = -1/2 it is 1 with radius 1: both lower ends are <= 0 before the
  ;; exp(-1/2) > 1/2 clamp, and squaring a non-positive interval is wrong.
  (doseq [fuel [0 1 2] x [-1 -50 1]]
    (let [interval (t/exp-interval fuel x)]
      (is (pos? (:lo interval)) (str fuel " " x))
      (is (contains-reference? interval (Math/exp (double x))) (str fuel " " x)))))
