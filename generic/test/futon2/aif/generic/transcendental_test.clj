(ns futon2.aif.generic.transcendental-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.transcendental :as t]))

(defn- ex-reason [thunk]
  (try (thunk) nil
       (catch clojure.lang.ExceptionInfo error (:reason (ex-data error)))
       (catch Throwable _ :wrong-exception)))

(def ^:private add-interval*
  (var-get (ns-resolve 'futon2.aif.generic.transcendental 'add-interval)))
(def ^:private scale-interval*
  (var-get (ns-resolve 'futon2.aif.generic.transcendental 'scale-interval)))
(def ^:private negate-interval*
  (var-get (ns-resolve 'futon2.aif.generic.transcendental 'negate-interval)))
(def ^:private interval-compare*
  (var-get (ns-resolve 'futon2.aif.generic.transcendental 'interval-compare)))

(deftest add-interval-guards-nonnumeric-endpoints
  (is (= {:lo 4 :hi 6} (add-interval* {:lo 1 :hi 2} {:lo 3 :hi 4})))
  (is (thrown-with-msg? AssertionError #"exact-rational\?"
                        (add-interval* {:lo "1" :hi 2} {:lo 3 :hi 4}))))

(deftest add-interval-requires-ordered-operands
  (let [point {:lo 0 :hi 0} reversed {:lo 2 :hi 1}]
    (is (thrown-with-msg? AssertionError #":lo a" (t/add-interval reversed point)))
    (is (thrown-with-msg? AssertionError #":lo b" (t/add-interval point reversed)))
    (is (= point (t/add-interval point point)))
    (is (= {:lo 1/3 :hi 2/3} (t/add-interval point {:lo 1/3 :hi 2/3})))))

(deftest entropy-requires-nonnegative-mass
  (is (thrown-with-msg? AssertionError #"every\?.*probabilities" (t/entropy 0 [-1 2])))
  (is (= [0 0] ((juxt :lo :hi) (t/entropy 0 [1 0])))))

(deftest kl-top-requires-matched-numeric-vectors
  (is (thrown-with-msg? AssertionError #"vector\? q" (#'t/kl-top? '(1) [0])))
  (is (thrown-with-msg? AssertionError #"vector\? c" (#'t/kl-top? [1] '(0))))
  (is (thrown-with-msg? AssertionError #"count q.*count c" (#'t/kl-top? [1] [])))
  (is (thrown-with-msg? AssertionError #"seq q" (#'t/kl-top? [] [])))
  (is (thrown-with-msg? AssertionError #"number\? q" (#'t/kl-top? ["1"] [0])))
  (is (thrown-with-msg? AssertionError #"number\? c" (#'t/kl-top? [1] [nil])))
  (is (true? (#'t/kl-top? [1] [0])))
  (is (false? (#'t/kl-top? [0 1] [0 1]))))

(deftest scale-interval-guards-nonnumeric-endpoints
  (is (= {:lo 2 :hi 4} (scale-interval* 2 {:lo 1 :hi 2})))
  (is (thrown-with-msg? AssertionError #"exact-rational\? \(:hi interval\)"
                        (scale-interval* 2 {:lo 1 :hi "2"}))))

(deftest negate-interval-guards-nonnumeric-endpoints
  (is (= {:lo -2 :hi -1} (negate-interval* {:lo 1 :hi 2})))
  (is (thrown-with-msg? AssertionError #"exact-rational\? \(:hi interval\)"
                        (negate-interval* {:lo 1 :hi "2"}))))

(deftest interval-helpers-check-each-end-before-arithmetic
  (doseq [row [{:hi 1} {:lo nil :hi 1} {:lo 0.0 :hi 1}
               {:lo 0} {:lo 0 :hi nil} {:lo 0 :hi 1.0} {:lo 1 :hi 0}]]
    (is (thrown-with-msg? AssertionError #"Assert failed: \(every\? exact-rational\?|Assert failed: \(<="
                          (t/add-interval row {:lo 0 :hi 0})))
    (is (thrown-with-msg? AssertionError #"Assert failed: \(every\? exact-rational\?|Assert failed: \(<="
                          (t/add-interval {:lo 0 :hi 0} row)))
    (is (thrown-with-msg? AssertionError #"Assert failed: \(exact-rational\?|Assert failed: \(<= \(:lo interval\)"
                          (t/scale-interval 0 row)))
    (is (thrown-with-msg? AssertionError #"Assert failed: \(exact-rational\?|Assert failed: \(<= \(:lo interval\)"
                          (t/negate-interval row)))))

(deftest kl-checks-both-distributions-before-testing-support
  (is (thrown-with-msg? AssertionError #"every\?.* q\)" (t/kl 8 [-1 2] [1 0])))
  (is (thrown-with-msg? AssertionError #"every\?.* c\)" (t/kl 8 [0 1] [-1 2]))))

(deftest interval-compare-guards-nonnumeric-endpoints
  (is (= :lt (interval-compare* {:lo 0 :hi 1} {:lo 2 :hi 3})))
  (is (= :invalid-interval
         (ex-reason #(interval-compare* {:lo 0 :hi "1"}
                                       {:lo 2 :hi 3})))))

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

(deftest log-preserves-fuel-and-representation
  (let [raw (clojure.lang.Ratio. (biginteger 2) (biginteger 4))]
    (doseq [fuel [0 8] x [3/2 1 1N (int 1) (biginteger 1) 0 0N 1/2 raw]]
      (let [result (t/ln-interval fuel x)]
        (is (= fuel (:fuel result)))
        (is (identical? x (:input result)))
        (is (= (pr-str result) (pr-str (t/ln-interval fuel x))))))
    (is (not= (t/ln-interval 0 3/2) (t/ln-interval 8 3/2)))))

(deftest minimum-long-magnitude-and-digits
  (is (= 9223372036854775808N (#'t/absolute Long/MIN_VALUE)))
  (is (= 19 (#'t/digit-count Long/MIN_VALUE)))
  (is (= :log-domain (:reason (t/ln-interval 8 Long/MIN_VALUE))))
  (is (= {:lo 9223372036854775808N :hi 9223372036854775808N}
         (t/negate-interval {:lo Long/MIN_VALUE :hi Long/MIN_VALUE})))
  (is (= 1/8 (#'t/signed-power-of-two -3)))
  ;; The denominator of 2^Long/MIN_VALUE cannot be represented by BigInteger.
  (is (thrown-with-msg? AssertionError #"absolute exponent"
                        (#'t/signed-power-of-two Long/MIN_VALUE))))

(deftest interval-arithmetic-promotes-at-long-boundaries
  (let [large {:lo Long/MAX_VALUE :hi Long/MAX_VALUE}
        twice {:lo 18446744073709551614N :hi 18446744073709551614N}]
    (is (= twice (t/add-interval large large)))
    (is (= twice (t/scale-interval 2 large)))
    (is (= twice (t/signed-product large {:lo 2 :hi 2})))
    (is (= 36893488147419103228N (#'t/rounding-bits Long/MAX_VALUE)))))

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

(defn- uncached-neg-mul-log [fuel p]
  (if (zero? p)
    (#'t/round-result fuel {:lo 0 :hi 0 :method :atanh-series :fuel fuel :input p
                            :error-bound 0 :convergence :exact})
    (let [logged (t/ln-interval fuel p)
          result (t/negate-interval (t/scale-interval p logged))]
      (#'t/round-result
       fuel (merge logged result {:input p :error-bound (* p (:error-bound logged))})))))

(defn- uncached-entropy [fuel probabilities]
  (let [result (reduce (fn [total p] (t/add-interval total (uncached-neg-mul-log fuel p)))
                       {:lo 0 :hi 0} probabilities)
        error (/ (- (:hi result) (:lo result)) 2)]
    (#'t/round-result
     fuel (merge result {:method :atanh-series :fuel fuel :input probabilities
                         :error-bound error
                         :convergence (if (zero? error) :exact :bounded)}))))

(deftest entropy-logs-each-distinct-nonzero-input-once
  (let [ln-interval t/ln-interval]
    (doseq [fuel [0 8 20]
            [probabilities inputs] [[[1/8 1/8 1/4 0 1/4 1/4] [1/8 1/4]]
                                    [[1 0] [1]] [[0 1N] [1N]]]]
      (let [expected (uncached-entropy fuel probabilities)
            calls (volatile! [])]
        (with-redefs [t/ln-interval (fn [f x]
                                      (vswap! calls conj [f (class x) x])
                                      (ln-interval f x))]
          (dotimes [_ 2]
            (vreset! calls [])
            (is (= (pr-str expected) (pr-str (t/entropy fuel probabilities))))
            (is (= (mapv (fn [x] [fuel (class x) x]) inputs) @calls))))))
    (doseq [fuel [0 8 20] p [0 0N 1 1N 1/8]]
      (is (= (pr-str (uncached-neg-mul-log fuel p)) (pr-str (t/neg-mul-log fuel p)))))))

(deftest sum-keeps-input-representation-and-order
  (let [raw (clojure.lang.Ratio. (biginteger 2) (biginteger 4))]
    (doseq [fuel [0 8 20] row [[1N 0] [1 0N] [raw 1/2] [1/2 raw]]]
      (is (= (binding [*print-dup* true] (pr-str (uncached-entropy fuel row)))
             (binding [*print-dup* true] (pr-str (t/entropy fuel row))))))))

(deftest kl-logarithms-cover-only-the-positive-support
  (let [log t/ln-interval
        calls (volatile! [])]
    (with-redefs [t/ln-interval (fn [fuel x]
                                  (vswap! calls conj x)
                                  (log fuel x))]
      (let [result (t/kl 8 [1/4 1/4 1/2 0] [1/4 1/4 1/4 1/4])]
        (is (= [1/4 1/2] @calls))
        (is (<= (:lo result) 0.34657359028 (:hi result)))))))

(deftest entropy-respects-fuel-on-repeated-inputs
  (let [row [1/3 1/3 1/3]
        coarse (t/entropy 0 row)
        fine (t/entropy 20 row)]
    (is (= (pr-str (uncached-entropy 0 row)) (pr-str coarse)))
    (is (= (pr-str (uncached-entropy 20 row)) (pr-str fine)))
    (is (< (:error-bound fine) (:error-bound coarse)))
    (is (= (pr-str coarse) (pr-str (t/entropy 0 row))))))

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

(defn- old-reduced-box
  ;; Independent exact reference: the pre-rounding Taylor enclosure, with the
  ;; least k and the proven 2*|next term| remainder. No engine helpers here.
  [fuel x]
  (let [[k y] (loop [k 0 y x]
                (if (<= (abs y) 1/2) [k y] (recur (inc k) (/ y 2))))
        terms (reductions (fn [term j] (/ (* term y) j)) 1 (range 1 (inc fuel)))
        sum (reduce + (take fuel terms))
        radius (* 2 (abs (last terms)))]
    [k {:lo (max 1/2 (- sum radius)) :hi (+ sum radius)}]))

(defn- exact-power [x n]
  (let [a (if (ratio? x) (numerator x) x)
        b (if (ratio? x) (denominator x) 1)]
    (/ (.pow (biginteger a) n) (.pow (biginteger b) n))))

(defn- old-exact-squares [box count]
  (let [exponent (bit-shift-left 1 count)]
    {:lo (exact-power (:lo box) exponent)
     :hi (exact-power (:hi box) exponent)}))

(defn- encloses? [outer inner]
  (and (pos? (:lo outer))
       (<= (:lo outer) (:lo inner) (:hi inner) (:hi outer))))

(defn- observed-squarings [fuel x rounder]
  (let [trace (volatile! [])
        result (with-redefs [t/round-outward
                             (fn [bits box]
                               (let [out (rounder bits box)]
                                 (vswap! trace conj [bits out])
                                 out))]
                 (t/exp-interval fuel x))]
    ;; The last call is the unchanged final result rounding.
    {:steps (pop @trace) :result result}))

(deftest relative-squaring-encloses-the-unrounded-exact-reference
  (doseq [[fuel x] [[8 -170] [8 -50] [8 170] [20 -20] [20 10]]]
    (testing (str "fuel=" fuel " x=" x)
      (let [[k reduced] (old-reduced-box fuel x)
            {:keys [steps result]} (observed-squarings fuel x t/round-outward)]
        (is (= k (count steps)))
        (doseq [[i [bits rounded]] (map-indexed vector steps)]
          (is (= (+ (max 8 (* 4 fuel)) k 8) bits))
          (let [n (inc i)
                actual (#'t/square-positive-intervals n bits reduced)]
            (is (= rounded actual) (str "returned interval after squaring " n))
            (is (encloses? actual (old-exact-squares reduced n))
                (str "after squaring " n))))
        (is (encloses? result (old-exact-squares reduced k))))))
  (doseq [x [1/1000 3/2 100]]
    (testing (str "exp(ln " x ")")
      (let [fuel 20
            logged (t/ln-interval fuel x)
            [lo-k lo-box] (old-reduced-box fuel (:lo logged))
            [hi-k hi-box] (old-reduced-box fuel (:hi logged))
            old {:lo (:lo (old-exact-squares lo-box lo-k))
                 :hi (:hi (old-exact-squares hi-box hi-k))}]
        (is (encloses? (t/exp-of-interval fuel logged) old))))))

(deftest containment-detects-a-lower-endpoint-rounded-up
  (let [fuel 8 x -170
        [_ reduced] (old-reduced-box fuel x)
        first-exact (old-exact-squares reduced 1)
        normal t/round-outward
        planted (fn [bits box]
                  (let [out (normal bits box)]
                    (if (> bits (* 4 fuel))
                      (assoc out :lo (:hi (normal bits {:lo (:lo box) :hi (:lo box)})))
                      out)))
        {:keys [steps]} (observed-squarings fuel x planted)
        wrong (second (first steps))]
    (is (< (:lo first-exact) (:lo wrong)))
    (is (not (encloses? wrong first-exact)))))
