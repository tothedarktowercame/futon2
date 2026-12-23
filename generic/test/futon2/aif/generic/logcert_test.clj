(ns futon2.aif.generic.logcert-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.logcert :as logcert]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.rollout-record-test :as fixture]
            [futon2.aif.generic.transcendental :as transcendental]
            [futon2.aif.generic.trial :as trial]))

;; The pre-PF-I definitions are the oracle; keep their recursion and operators.
(defn- exact-rational? [value]
  (or (integer? value) (ratio? value)))

(defn- pow-rational [fuel base exponent]
  {:pre [(int? fuel) (>= fuel 0) (number? base) (exact-rational? base)
         (int? exponent) (>= exponent 0)]
   :decreases fuel}
  (cond
    (zero? exponent) 1
    (zero? fuel) 1
    :else (* base (pow-rational (dec fuel) base (dec exponent)))))

(defn- two-power [fuel exponent]
  {:pre [(int? fuel) (>= fuel 0) (int? exponent) (>= exponent 0)]
   :decreases fuel}
  (if (or (zero? exponent) (zero? fuel))
    1
    (*' 2 (two-power (dec fuel) (dec exponent)))))

(defn- printed [x]
  (binding [*print-dup* true] (pr-str x)))

(defn- checked-power [f fuel base exponent]
  (try
    [:value (f fuel base exponent)]
    (catch ArithmeticException e
      [:arithmetic-exception (.getMessage e)])))

(deftest closed-form-rational-power-matches-recursion
  (doseq [base [0 1 1N (biginteger 1) (int 2) (short -2) (byte 2)
                -1 -2 -2N Long/MIN_VALUE Long/MAX_VALUE
                1/2 -2/3 3/2 -7/3
                (clojure.lang.Ratio. (biginteger 4) (biginteger 2))
                (clojure.lang.Ratio. (biginteger 3) (biginteger -6))
                (clojure.lang.Ratio. (biginteger 3) (biginteger 0))]
          exponent [0 1 2 5 62 63 64 71]
          fuel (distinct [0 1 (max 0 (dec exponent)) exponent (+ exponent 3)])]
    (let [expected (checked-power pow-rational fuel base exponent)
          actual (checked-power #'logcert/pow-rational fuel base exponent)
          label (pr-str {:fuel fuel :base (printed base) :exponent exponent})]
      (is (= expected actual) label)
      (is (= (printed expected) (printed actual)) label))))

(deftest closed-form-two-power-matches-recursion
  (doseq [exponent [0 1 2 31 62 63 64 200 213]
          fuel (distinct [0 1 (max 0 (dec exponent)) exponent (+ exponent 3)])]
    (let [expected (two-power fuel exponent)
          actual (#'logcert/two-power fuel exponent)
          label (pr-str {:fuel fuel :exponent exponent})]
      (is (= expected actual) label)
      (is (= (printed expected) (printed actual)) label))))

(defn- inside-double-bracket? [n x]
  (let [oracle (Math/exp (double x))]
    (and (<= (double (logcert/exp-lo n x)) oracle)
         (<= oracle (double (logcert/exp-hi n x))))))

(deftest rational-exponential-bounds-bracket-exp
  (doseq [[n x] [[10 0] [10 1/3] [100 -2] [100 7/3]]]
    (is (<= (logcert/exp-lo n x) (logcert/exp-hi n x)))
    (is (inside-double-bracket? n x))))

(deftest certificates-pass-and-search-is-tight
  (doseq [v [1/2 1/10 9/10 1/1000 3/7]
          n [10 100]]
    (let [result (logcert/certify-log v {:n n :delta-max 10 :fuel 20})
          {:keys [delta l]} (:certificate result)]
      (is (= :ok (:status result)) [v n result])
      (is (:valid (logcert/log-cert? n delta l v)))
      (is (not (:valid (logcert/log-cert? n (* 9/10 delta) l v)))
          [v n delta]))))

(deftest named-log-cert-conjuncts-fail
  (testing "n positive"
    (let [result (logcert/log-cert? 0 1 0 1)]
      (is (false? (get-in result [:conjuncts :n-positive])))))
  (testing "upper range"
    (let [result (logcert/log-cert? 10 0 10 1)]
      (is (false? (get-in result [:conjuncts :upper-range])))))
  (testing "a displaced log fails an exponential bound"
    (let [result (logcert/log-cert? 100 1/100 1 1)]
      (is (or (false? (get-in result [:conjuncts :exp-hi-lower]))
              (false? (get-in result [:conjuncts :exp-lo-upper])))))))

(deftest zero-and-budget-refusals-are-typed
  (is (= {:status :zero}
         (logcert/certify-log 0 {:n 100 :delta-max 1 :fuel 20})))
  (let [result (logcert/certify-log 1/10 {:n 10 :delta-max 1/1000000 :fuel 20})]
    (is (= :delta-exceeds-max (:reason result)))
    (is (pos? (:least-delta result)))
    (is (> (:least-delta result) (:delta-max result)))))

(deftest exact-unit-log-needs-zero-delta
  (let [result (logcert/certify-log 1 {:n 10 :delta-max 0 :fuel 20})]
    (is (= :ok (:status result)))
    (is (= 0 (get-in result [:certificate :l])))
    (is (= 0 (get-in result [:certificate :delta])))))

(deftest same-input-lean-soft-example
  ;; RationalCheckTrial.lean:849,853 certifies log(1/2) with these values.
  (is (:valid (logcert/log-cert? 256 (/ (/ 1 10) 12)
                                      -6931/10000 1/2))))

(deftest certificate-numerals-stay-short
  ;; l and delta lie on a dyadic grid, so Lean's expLo/expHi expand small
  ;; numerals; the least delta is still tight for that l.
  (doseq [v [1/2 1/3 1/1000 7/2]]
    (let [result (logcert/certify-log v {:n 256 :delta-max 10 :fuel 20})
          {:keys [delta l]} (:certificate result)]
      (is (= :ok (:status result)))
      (is (<= (count (str (denominator l))) 8) [v l])
      (is (<= (count (str (denominator delta))) 14) [v delta])
      (is (:valid (logcert/log-cert? 256 delta l v)))
      (is (not (:valid (logcert/log-cert? 256 (* 9/10 delta) l v)))))))

(def ^:private cache-options {:n 10 :fuel 8 :delta-max 10})

(deftest cache-distinguishes-full-options
  (let [a cache-options
        b (assoc a :n 20)
        expected (mapv #(logcert/certify-log 1/2 %) [a b])]
    (is (not= (:certificate (first expected)) (:certificate (second expected))))
    (is (= expected
           (logcert/with-certificate-cache
            #(mapv (fn [opts] (logcert/certify-log 1/2 opts)) [a b]))))))

(deftest reuse-is-limited-to-one-scope-and-exact-options
  (let [calls (volatile! 0)
        original transcendental/ln-interval
        certify #(logcert/certify-log 1/2 cache-options)]
    (with-redefs [transcendental/ln-interval (fn [fuel v]
                                               (vswap! calls inc)
                                               (original fuel v))]
      (certify)
      (certify)
      (is (= 2 @calls) "unscoped calls each search")
      (logcert/with-certificate-cache
       #(let [first-result (certify)]
          (is (= 3 @calls))
          (is (identical? first-result (certify)))
          (is (= 3 @calls))
          (is (= first-result (logcert/certify-log 1/2 (assoc cache-options :extra :x))))
          (is (= 4 @calls) "even extra option entries are part of the key")))
      (logcert/with-certificate-cache
       #(do (certify) (is (= 5 @calls) "the second scope starts empty"))))))

(deftest cache-preserves-printed-value-representations
  (let [values [1 1N (biginteger 1)]
        expected (mapv #(pr-str (logcert/certify-log % cache-options)) values)
        calls (volatile! 0)
        original transcendental/ln-interval]
    (is (not= (first expected) (second expected)))
    (with-redefs [transcendental/ln-interval (fn [fuel v]
                                               (vswap! calls inc)
                                               (original fuel v))]
      (is (= expected
             (mapv pr-str
                   (logcert/with-certificate-cache
                    #(mapv (fn [v] (logcert/certify-log v cache-options)) values)))))
      (is (= 3 @calls)))))

(deftest cache-preserves-option-guards-under-truncated-printing
  (let [options [cache-options (assoc cache-options :n 10N)
                 (assoc cache-options :n (biginteger 10))]
        certify #(mapv (fn [opts] (logcert/certify-log 1 opts)) options)
        expected (certify)
        cached (binding [*print-level* 0 *print-length* 0]
                 (logcert/with-certificate-cache certify))]
    (is (= [:ok :refused :refused] (mapv :status cached)))
    (is (= expected cached))
    (is (= (mapv pr-str expected) (mapv pr-str cached)))))

(deftest cache-preserves-mixed-exact-record-bytes
  (let [input (assoc fixture/arithmetic-model
                     :A [[1 0] [0 1N]] :record-options {:n 64 :fuel 8})
        state (reduce (fn [state observation]
                        (:state (trial/step 8 state (model/received :said observation))))
                      (trial/begin input) [0 1 0])
        uncached (with-redefs [logcert/with-certificate-cache (fn [assemble] (assemble))]
                   (trial/finish state))
        cached (trial/finish state)
        path [:record :logs 0 :certificates 1 :certificate :certificate :v]]
    (is (= :valid (get-in uncached [:verdict :run]) (get-in cached [:verdict :run])))
    (is (= "1N" (pr-str (get-in uncached path)) (pr-str (get-in cached path))))
    (is (= (pr-str (:record uncached)) (pr-str (:record cached))))
    (is (= (pr-str (:verdict uncached)) (pr-str (:verdict cached))))))
