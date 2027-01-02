(ns futon2.aif.generic.efe-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.belief-reuse :as reuse]
            [futon2.aif.generic.efe :as efe]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.transcendental :as transcendental]))

(defn- ex-reason [thunk]
  (try (thunk) nil
       (catch clojure.lang.ExceptionInfo error (:reason (ex-data error)))
       (catch Throwable _ :wrong-exception)))

(deftest bounded-result-guards-nonnumeric-endpoints
  (let [bounded-result (var-get (ns-resolve 'futon2.aif.generic.efe 'bounded-result))]
    (is (= [0 2] ((juxt :lo :hi) (bounded-result 4 {:lo 0 :hi 2}))))
    (is (= :invalid-interval
           (ex-reason #(bounded-result 4 {:lo "0" :hi 2}))))))

(def identity-model
  {:states [:s0 :s1] :observations [:o0 :o1] :actions [:u0]
   :A [[1 0] [0 1]] :B [[[1 0] [0 1]]] :D [1/2 1/2]
   :C [[1/2 1/2] [1/2 1/2]] :novelty [[0 0] [0 0]]
   :horizon 1 :preference-extension :repeat-last})

(def arithmetic-model
  {:states [:s0 :s1] :observations [:o0 :o1] :actions [:u0 :u1]
   :A [[9/10 1/10] [1/5 4/5]]
   :B [[[4/5 1/5] [1/10 9/10]]
       [[1/5 4/5] [9/10 1/10]]]
   :D [3/4 1/4]
   :C [[9/10 1/10] [9/10 1/10] [9/10 1/10]]
   :novelty [[0 0] [0 0]] :horizon 2 :preference-extension :repeat-last})

(deftest identity-likelihood-has-zero-ambiguity
  (let [model identity-model]
    (is (= [0 0]
           ((juxt :lo :hi) (efe/step-ambiguity 20 model [0] 1))))))

(deftest equal-prediction-and-preference-has-zero-risk
  (let [result (efe/step-risk 20 identity-model [0] 1 [1/2 1/2])]
    (is (<= (:lo result) 0 (:hi result)))
    (is (< (double (- (:hi result) (:lo result))) 1.0e-9))))

(deftest top-absorbs-novelty
  (let [m (assoc identity-model :C [[1 0] [1 0]]
                                :novelty [[1 1] [1 1]])
        result (efe/expected-free-energy 20 m [0] [(model/received :nothing)] 0)]
    (is (= true (:top result)))))

(deftest final-step-is-zero-and-nil-belief-is-top
  (let [observations [(model/received :nothing) (model/received :nothing)]]
    (is (= [0 0] ((juxt :lo :hi)
                  (efe/expected-free-energy 20 identity-model [0] observations 1)))))
  (let [m (assoc identity-model :A [[1 0] [1 0]])
        result (efe/expected-free-energy 20 m [0] [(model/received :said 1)] 0)]
    (is (= true (:top result)))))

(defn- row-entropy-double [row]
  (- (reduce + 0.0 (map (fn [p] (if (zero? p) 0.0 (* (double p) (Math/log (double p))))) row))))

(defn- policy-g-double [m policy]
  (reduce
   + 0.0
   (map (fn [n]
          (let [qs (belief/rollout-state m policy n)
                qo (mapv (fn [o] (double (belief/predicted-outcome m policy n o))) [0 1])
                c (model/preference-at m n)
                risk (reduce + 0.0 (map (fn [q preferred]
                                         (if (zero? q) 0.0
                                             (* q (Math/log (/ q (double preferred))))))
                                       qo c))
                ambiguity (reduce + 0.0 (map (fn [mass row]
                                               (* (double mass) (row-entropy-double row)))
                                             qs (:A m)))]
            (+ risk ambiguity)))
        [1 2])))

(deftest rival-policies-have-disjoint-certified-g
  (let [observations [(model/received :nothing)]
        p0 [0 0]
        p1 [1 1]
        g0 (efe/expected-free-energy 20 arithmetic-model p0 observations 0)
        g1 (efe/expected-free-energy 20 arithmetic-model p1 observations 0)]
    (is (not= :overlap (transcendental/interval-compare g0 g1)))
    (doseq [[g reference] [[g0 (policy-g-double arithmetic-model p0)]
                           [g1 (policy-g-double arithmetic-model p1)]]]
      (let [margin (* 4.0 (Math/ulp reference))]
        (is (<= (double (:lo g)) (+ reference margin)))
        (is (>= (double (:hi g)) (- reference margin)))))))

(deftest novelty-subtracts-an-exact-rational
  (let [observations [(model/received :nothing)]
        baseline (efe/expected-free-energy 20 arithmetic-model [0 0] observations 0)
        novel-model (assoc arithmetic-model :novelty [[1 1] [1 1]])
        novel (efe/expected-free-energy 20 novel-model [0 0] observations 0)]
    ;; Two remaining steps, each with expected novelty exactly one.
    (is (= 2 (- (:lo baseline) (:lo novel))))
    (is (= 2 (- (:hi baseline) (:hi novel))))))

(deftest rollout-clamps-to-last-policy-action
  (let [short (efe/step-ambiguity 20 arithmetic-model [0 1] 3)
        explicit (efe/step-ambiguity 20 arithmetic-model [0 1 1] 3)]
    (is (= short explicit))))

(deftest novelty-reads-w-as-outcome-then-state
  ;; Lean Trial.noveltyStep: Σ_s Q(s_n) Σ_o A(o|s) W(o,s), W indexed [o][s].
  ;; Only W(o0,s1) = 1. Step 1 under action 0 from D=[3/4 1/4]: Q = [5/8 3/8],
  ;; so novelty = Q(s1) A(o0|s1) = 3/8 * 1/5 = 3/40. Reading W as [s][o]
  ;; would give Q(s0) A(o1|s0) = 5/8 * 1/10 = 1/16 instead.
  (let [m (assoc arithmetic-model :novelty [[0 1] [0 0]])]
    (is (= 3/40 (:lo (efe/novelty-step m [0 0] 1))))))

(def shifted-c-model
  ;; Nonconstant C: a missing C.shift t would read row n instead of row t+n.
  (assoc arithmetic-model :C [[1/2 1/2] [9/10 1/10] [1/10 9/10]]
                          :novelty [[1 0] [0 1]]))

(defn- one-step-planning-model [m policy observations t]
  ;; Trial.expectedFreeEnergy at t: planningModel with q0 = beliefUnder t,
  ;; C.shift t, over restOfPolicy, written out as an explicit t=0 model.
  (assoc m :D (belief/belief-under m policy observations t)
           :C (subvec (:C m) t)
           :horizon (- (:horizon m) t)))

(deftest g-at-t-reads-shifted-c-and-remaining-policy
  (let [observations [(model/received :said 0) (model/received :said 1)]]
    (doseq [policy [[0 1] [1 1] [0 0]]]
      (let [g (efe/expected-free-energy 20 shifted-c-model policy observations 1)
            reduced (efe/expected-free-energy
                     20 (one-step-planning-model shifted-c-model policy observations 1)
                     (subvec policy 1) [(model/received :nothing)] 0)]
        (is (= ((juxt :lo :hi) reduced) ((juxt :lo :hi) g)) (str policy))))
    (testing "the shift is visible: reading C row n instead of t+n changes G"
      (let [policy [0 1]
            g (efe/expected-free-energy 20 shifted-c-model policy observations 1)
            planning (one-step-planning-model shifted-c-model policy observations 1)
            unshifted (efe/expected-free-energy
                       20 (assoc planning :C (subvec (:C shifted-c-model) 0 2))
                       [1] [(model/received :nothing)] 0)]
        (is (not= :overlap (transcendental/interval-compare g unshifted)))))))

(deftest actions-before-t-reach-g-only-through-the-current-belief
  ;; B1 fixes D = [3/4 1/4], as B0 (identity) does, so prefixes [0 _] and
  ;; [1 _] give the same belief at t=1. G must then agree exactly.
  (let [m (assoc shifted-c-model :B [[[1 0] [0 1]] [[2/3 1/3] [1 0]]])
        observations [(model/received :nothing) (model/received :nothing)]]
    (is (= (belief/belief-under m [0 1] observations 1)
           (belief/belief-under m [1 1] observations 1)))
    (is (= ((juxt :lo :hi) (efe/expected-free-energy 20 m [0 1] observations 1))
           ((juxt :lo :hi) (efe/expected-free-energy 20 m [1 1] observations 1))))))

(defn- old-step-ambiguity [fuel model policy n]
  (let [q-state (belief/rollout-state model policy n)
        {:keys [lo hi]}
        (reduce (fn [total state]
                  (transcendental/add-interval
                   total
                   (transcendental/scale-interval
                    (get q-state state)
                    (transcendental/entropy fuel (get (:A model) state)))))
                {:lo 0 :hi 0} (range (count q-state)))
        error (/ (- hi lo) 2)]
    {:top false :lo lo :hi hi :error-bound error
     :method :atanh-series-range-reduced :fuel fuel
     :convergence (if (zero? error) :exact :bounded)}))

(deftest step-ambiguity-preserves-old-state-order-and-intervals
  (doseq [fuel [0 8 20]
          policy [[0 1] [1 0]]
          n [1 2]]
    (is (= (pr-str (old-step-ambiguity fuel arithmetic-model policy n))
           (pr-str (efe/step-ambiguity fuel arithmetic-model policy n))))))

(deftest batched-efe-reuses-the-same-rows-without-changing-any-policy
  (let [policies [[0 1] [1 0] [1 1]]
        observations (mapv #(model/received :said %) [0 1 0])
        row-entropy efe/row-entropy]
    (doseq [t [0 1 2]]
      (let [expected (mapv #(efe/expected-free-energy 8 shifted-c-model % observations t) policies)
            rows (volatile! [])]
        (with-redefs [efe/row-entropy (fn [fuel model state]
                                        (vswap! rows conj state)
                                        (row-entropy fuel model state))]
          (is (= (pr-str expected)
                 (pr-str (efe/expected-free-energies 8 shifted-c-model policies observations t)))))
        (is (= (if (= t 2) [] [0 1]) @rows))))))

(deftest shared-prefixes-retain-every-policy
  ;; 00, 01 and 10 have five different nonempty prefixes. The second
  ;; starting law must not reuse the first one's results.
  (let [policies [[0 0] [0 1] [1 0]]
        observations [(model/received :nothing)]
        push reuse/predicted-state
        calls (volatile! 0)]
    (doseq [m [arithmetic-model (assoc arithmetic-model :D [1 0])]]
      (let [expected (mapv #(efe/expected-free-energy 8 m % observations 0) policies)]
        (vreset! calls 0)
        (with-redefs [reuse/predicted-state (fn [matrix p]
                                              (vswap! calls inc)
                                              (push matrix p))]
          (is (= (pr-str expected) (pr-str (efe/expected-free-energies 8 m policies observations 0))))
          (is (= 5 @calls)))))))

(deftest equal-entropy-rows-keep-the-last-number-class
  (let [model (assoc identity-model :A [[1 0] [1N 0N]])
        rows (#'efe/row-entropies 8 model)]
    (is (= ["0N" "0N"] (mapv (comp pr-str :lo) rows)))
    (is (= ["0N" "0N"] (mapv (comp pr-str :hi) rows)))))

(deftest scores-accept-a-policy-list-and-absent-beliefs
  (let [observations [(model/received :said 0)]]
    (is (= (efe/expected-free-energies 4 identity-model [[0]] observations 0)
           (efe/expected-free-energies 4 identity-model '([0]) observations 0)))
    (is (= [nil] (efe/horizon-ambiguities 4 identity-model [[0]] nil 0)))))
