(ns futon2.aif.generic.free-energy-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.free-energy :as free-energy]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.test-source :as source]
            [futon2.aif.generic.transcendental :as transcendental]))

(defn- ex-reason [thunk]
  (try (thunk) nil
       (catch clojure.lang.ExceptionInfo error (:reason (ex-data error)))
       (catch Throwable _ :wrong-exception)))

(defn- assertion-message [thunk]
  (try (thunk) nil
       (catch AssertionError error (.getMessage error))
       (catch Throwable _ nil)))

(deftest bounded-result-guards-nonnumeric-endpoints
  (let [bounded-result (var-get
                        (ns-resolve 'futon2.aif.generic.free-energy 'bounded-result))]
    (is (= [0 2] ((juxt :lo :hi) (bounded-result 4 {:lo 0 :hi 2}))))
    (is (= :invalid-interval
           (ex-reason #(bounded-result 4 {:lo 0 :hi "2"}))))))

(deftest joint-support-requires-exact-entries
  (doseq [bad [[nil] [0.0] [:missing]]]
    (is (thrown-with-msg? AssertionError #"exact-rational\? lik"
                          (#'free-energy/zero-joint-on-support? bad [1] [0])))
    (is (thrown-with-msg? AssertionError #"exact-rational\? prior"
                          (#'free-energy/zero-joint-on-support? [1] bad [0])))
    (is (thrown-with-msg? AssertionError #"exact-rational\? q"
                          (#'free-energy/zero-joint-on-support? [1] [1] bad))))
  (is (true? (#'free-energy/zero-joint-on-support? [0] [1] [1/2]))))

(deftest only-hard-likelihood-reads-a
  (doseq [m [{} {:A nil} {:A '([1])}]]
    (is (thrown-with-msg? AssertionError #"vector\? \(:A model\)"
                          (#'free-energy/likelihood m {:kind :said :value 0})))
    (is (= [1/2] (#'free-energy/likelihood m {:kind :soft :likelihood [1/2]}))))
  (is (= [1/2] (#'free-energy/likelihood {:A [[1/2 1/2]]} {:kind :said :value 0}))))

(deftest policy-action-requires-integer-action-indices
  (let [policy-action (var-get
                       (ns-resolve 'futon2.aif.generic.free-energy 'policy-action))]
    (is (= 1 (policy-action [0 1] 1)))
    (is (re-find #"every\? int\? policy"
                 (or (assertion-message #(policy-action [0 :bad] 1)) "")))))

(def arithmetic-model
  {:states [:s0 :s1] :observations [:o0 :o1] :actions [:u0 :u1]
   :A [[9/10 1/10] [1/5 4/5]]
   :B [[[4/5 1/5] [1/10 9/10]]
       [[1/5 4/5] [9/10 1/10]]]
   :D [3/4 1/4]
   :C [[9/10 1/10] [9/10 1/10] [9/10 1/10]]
   :novelty [[0 0] [0 0]] :horizon 2 :preference-extension :repeat-last})

(defn- contains-with-margin? [interval reference]
  (let [margin (* 4.0 (Math/ulp reference))]
    (and (<= (double (:lo interval)) (+ reference margin))
         (>= (double (:hi interval)) (- reference margin)))))

(defn- vfe-double [lik prior q]
  (reduce + 0.0
          (map (fn [l p posterior]
                 (if (zero? posterior)
                   0.0
                   (* (double posterior)
                      (- (Math/log (double posterior))
                         (Math/log (* (double l) (double p)))))))
               lik prior q)))

(deftest soft-free-energy-by-hand
  ;; q / (likelihood * prediction) is 2 on every positive joint at t=0
  ;; and 12/5 at t=1. The weighted log ratios sum to log 2 and log(12/5).
  (let [m {:D [1/2 1/3 1/6] :B [[[0 1 0] [0 0 1] [1 0 0]]]}
        messages [(model/received :soft (source/point-receipt [1/2 1/4 1] 2)) (model/received :soft (source/point-receipt [0 1/2 1] 2))]
        step #(free-energy/step-free-energy 20 m [0 0] messages %)]
    (is (contains-with-margin? (step 0) (Math/log 2)))
    (is (contains-with-margin? (step 1) (Math/log (/ 12.0 5))))
    (is (contains-with-margin? (free-energy/free-energy 20 m [0 0] messages 1)
                               (Math/log (/ 24.0 5))))))

(deftest situated-plan-scores-point-message
  ;; Four equally likely finishes. Evidence = (1 + 3/10)/4 = 13/40.
  (let [m {:D [1/4 1/4 1/4 1/4]}
        messages [(model/received :soft (source/point-receipt [1 1/10 1/10 1/10] 2))]]
    (is (contains-with-margin? (free-energy/free-energy 20 m [0] messages 0)
                               (- (Math/log (/ 13.0 40)))))))

(deftest soft-zero-evidence-gives-top
  (let [messages [(model/received :soft (source/point-receipt [0 0] 2)) (model/received :soft (source/point-receipt [1 1] 2))]]
    (doseq [t [0 1]]
      (is (:top (free-energy/step-free-energy 8 arithmetic-model [0 0] messages t)))
      (is (:top (free-energy/free-energy 8 arithmetic-model [0 0] messages t))))))

(deftest exact-posterior-free-energy-is-negative-log-evidence
  (let [result (free-energy/variational-free-energy
                20 [9/10 1/5] [3/4 1/4] [27/29 2/29])
        reference (- (Math/log (/ 29.0 40.0)))]
    (is (contains-with-margin? result reference))
    (is (< (double (- (:hi result) (:lo result))) 1.0e-9))
    (is (contains-with-margin?
         result (vfe-double [9/10 1/5] [3/4 1/4] [27/29 2/29])))))

(defn- uncached-variational-free-energy [fuel lik prior q]
  (let [joints (mapv * lik prior)]
    (if (some (fn [[q-s joint]] (and (pos? q-s) (zero? joint))) (map vector q joints))
      {:top true :method :atanh-series-range-reduced :fuel fuel}
      (let [{:keys [lo hi]}
            (reduce (fn [total [q-s joint]]
                      (transcendental/add-interval
                       total (if (zero? q-s)
                               {:lo 0 :hi 0}
                               (transcendental/scale-interval
                                q-s (transcendental/add-interval
                                     (transcendental/ln-interval fuel q-s)
                                     (transcendental/negate-interval
                                      (transcendental/ln-interval fuel joint)))))))
                    {:lo 0 :hi 0} (map vector q joints))
            error-bound (/ (- hi lo) 2)]
        {:top false :lo lo :hi hi :error-bound error-bound
         :method :atanh-series-range-reduced :fuel fuel
         :convergence (if (zero? error-bound) :exact :bounded)}))))

(deftest variational-free-energy-logs-distinct-positive-terms-once
  (let [ln-interval transcendental/ln-interval]
    (doseq [fuel [0 8 20]
            [lik prior q expected-xs]
            [[[1 1 1 0] [1/4 1/4 1/2 0] [1/4 1/4 1/2 0] [1/4 1/2]]
             ;; The finite-vector API accepts exact rationals without requiring normalization.
             [[1 1 1 1] [1 1 1 1] [1 1N 1 1N] [1]]
             [[1 0] [1/2 1/2] [1/2 1/2] []]]]
      (let [expected (uncached-variational-free-energy fuel lik prior q)
            calls (volatile! [])]
        (with-redefs [transcendental/ln-interval (fn [f x]
                                                 (vswap! calls conj [f (class x) x])
                                                 (ln-interval f x))]
          ;; A second invocation must do its own work, even for the same inputs.
          (dotimes [_ 2]
            (vreset! calls [])
            (is (= (pr-str expected) (pr-str (free-energy/variational-free-energy fuel lik prior q))))
            (is (= (mapv (fn [x] [fuel (class x) x]) expected-xs) @calls))))))))

(deftest variational-free-energy-requires-nonnegative-inputs
  (is (thrown-with-msg? AssertionError #"every\?.* q\)"
                        (free-energy/variational-free-energy 0 [1] [1] [-1])))
  (is (thrown-with-msg? AssertionError #"every\?.* prior\)"
                        (free-energy/variational-free-energy 0 [1] [-1] [1])))
  (is (thrown-with-msg? AssertionError #"every\?.* lik\)"
                        (free-energy/variational-free-energy 0 [-1] [1] [1])))
  (is (= [false 0 0] ((juxt :top :lo :hi) (free-energy/variational-free-energy 0 [1] [1] [1])))))

(deftest positive-posterior-on-zero-joint-is-top
  (is (= true (:top (free-energy/variational-free-energy
                     20 [1 0] [1/2 1/2] [1/2 1/2]))))
  (let [zero-evidence-model (assoc arithmetic-model :A [[1 0] [1 0]])
        observations [(model/received :said 1)]]
    (is (= true (:top (free-energy/step-free-energy
                       20 zero-evidence-model [0 0] observations 0))))))

(deftest rival-policies-have-disjoint-free-energy
  (let [observations [(model/received :said 0) (model/received :said 1)]
        left (free-energy/free-energy 20 arithmetic-model [0 0] observations 1)
        right (free-energy/free-energy 20 arithmetic-model [1 0] observations 1)]
    (is (not= :overlap (transcendental/interval-compare left right)))
    (is (= :gt (transcendental/interval-compare left right)))))

(deftest received-nothing-has-lean-backed-exact-zero-free-energy
  (let [result (free-energy/step-free-energy
                20 arithmetic-model [0 0] [(model/received :nothing)] 0)]
    (is (= false (:top result)))
    (is (= [0 0] ((juxt :lo :hi) result)))
    (is (= :exact (:convergence result)))
    (is (= "DarkTower.AIF.Trial.stepFreeEnergyReceived_nothing_zero"
           (:lean result)))))

(deftest received-nothing-contributes-exactly-zero-to-a-sum
  (let [observations [(model/received :said 0)
                      (model/received :nothing)
                      (model/received :said 1)]
        step0 (free-energy/step-free-energy 20 arithmetic-model [0 0] observations 0)
        step1 (free-energy/step-free-energy 20 arithmetic-model [0 0] observations 1)
        step2 (free-energy/step-free-energy 20 arithmetic-model [0 0] observations 2)
        total (free-energy/free-energy 20 arithmetic-model [0 0] observations 2)]
    (is (= [0 0] ((juxt :lo :hi) step1)))
    (is (= "DarkTower.AIF.Trial.stepFreeEnergyReceived_nothing_succ"
           (:lean step1)))
    (is (= (+ (:lo step0) (:lo step2)) (:lo total)))
    (is (= (+ (:hi step0) (:hi step2)) (:hi total)))))

(deftest free-energy-is-endpoint-wise-step-sum
  (let [observations [(model/received :said 0) (model/received :said 1)]
        step0 (free-energy/step-free-energy 20 arithmetic-model [0 0] observations 0)
        step1 (free-energy/step-free-energy 20 arithmetic-model [0 0] observations 1)
        total (free-energy/free-energy 20 arithmetic-model [0 0] observations 1)]
    (testing "the EReal sum is finite for this positive-support case"
      (is (= false (:top total))))
    (is (= (+ (:lo step0) (:lo step1)) (:lo total)))
    (is (= (+ (:hi step0) (:hi step1)) (:hi total)))
    (let [reference (+ (vfe-double [9/10 1/5] [3/4 1/4] [27/29 2/29])
                       (vfe-double [1/10 4/5] [109/145 36/145] [109/397 288/397]))]
      (is (contains-with-margin? total reference)))))

(deftest received-nothing-after-nil-belief-is-top
  ;; Lean's stepFreeEnergy is top wherever beliefUnder is none. With
  ;; A = [[1 0] [1 0]] the observation 1 is impossible, so the belief is nil
  ;; from step 0 on, and the later nothing step is top, not exact zero.
  (let [m (assoc arithmetic-model :A [[1 0] [1 0]])
        observations [(model/received :said 1) (model/received :nothing)]
        result (free-energy/step-free-energy 20 m [0 0] observations 1)]
    (is (= true (:top result)))
    (is (= "DarkTower.AIF.Trial.stepFreeEnergyReceived_of_none_before"
           (:lean result)))))

(def received-turn-citation-pattern
  #"DarkTower\.AIF\.Trial\.([A-Za-z0-9_]*Received[A-Za-z0-9_]*)")

(deftest received-turn-lean-citations-name-declared-definitions
  ;; mathlib4 checkout: FUTON_MATHLIB4_ROOT, else beside the futon2 checkout.
  (let [mathlib-root (or (System/getenv "FUTON_MATHLIB4_ROOT")
                         (.getCanonicalFile (io/file (source/source-root) "../../../../../../mathlib4")))
        lean-file (io/file mathlib-root "DarkTower/AIF/ReceivedTurn.lean")]
    (if-not (.isFile lean-file)
      (println "SKIP: ReceivedTurn.lean is absent at" (.getPath lean-file)
               "- citation agreement NOT checked; set FUTON_MATHLIB4_ROOT")
      (let [lean-source (slurp lean-file)
            declarations (set (map second
                                   (re-seq #"(?m)^\s*(?:theorem|def|noncomputable\s+def)\s+([A-Za-z0-9_]+)"
                                           lean-source)))
            generic-sources (source/source-files)
            cited (set (mapcat (fn [file]
                                 (map second (re-seq received-turn-citation-pattern
                                                     (slurp file))))
                               generic-sources))]
        (is (seq cited))
        (is (empty? (remove declarations cited))
            (str "undeclared ReceivedTurn citations: "
                 (vec (remove declarations cited))))))))

(deftest variational-free-energy-at-a-joint-beyond-long
  (let [lik [Long/MAX_VALUE]
        prior [2]
        zero (free-energy/variational-free-energy 8 lik prior [0])
        result (free-energy/variational-free-energy 8 lik prior [1])
        ;; 2*Long/MAX_VALUE = 2^64 (1-u). Bound ln 2 by the first
        ;; 30 terms of 2 atanh(1/3) and a geometric tail. Integrating
        ;; 1/(1-x) from 0 to u bounds -ln(1-u) by u and u/(1-u).
        u 1/9223372036854775808
        terms (take 31 (iterate #(/ % 9) 1/3))
        lower (* 2 (reduce + (map-indexed #(/ %2 (inc (* 2 %1))) (take 30 terms))))
        upper (+ lower (/ (* 2 (last terms)) (* 61 (- 1 1/9))))
        lo (- u (* 64 upper))
        hi (- (/ u (- 1 u)) (* 64 lower))]
    (is (= {:top false :lo 0 :hi 0 :error-bound 0 :method :atanh-series-range-reduced
            :fuel 8 :convergence :exact}
           zero))
    (is (= :bounded (:convergence result)))
    (is (<= (:lo result) lo hi (:hi result)))
    (is (= (:error-bound result) (/ (- (:hi result) (:lo result)) 2)))))
