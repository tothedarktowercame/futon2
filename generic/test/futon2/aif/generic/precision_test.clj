(ns futon2.aif.generic.precision-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.efe :as efe]
            [futon2.aif.generic.free-energy :as free-energy]
            [futon2.aif.generic.logcert :as logcert]
            [futon2.aif.generic.logcert-reuse :as log-reuse]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.precision :as precision]
            [futon2.aif.generic.record-values :as record-values]
            [futon2.aif.generic.transcendental :as transcendental]))

(defn- ex-reason [thunk]
  (try (thunk) nil
       (catch clojure.lang.ExceptionInfo error (:reason (ex-data error)))
       (catch Throwable _ :wrong-exception)))

(defn- assertion-message [thunk]
  (try (thunk) nil
       (catch AssertionError error (.getMessage error))
       (catch Throwable _ nil)))

(deftest add-intervals-guards-nonnumeric-endpoints
  (let [add-intervals (var-get (ns-resolve 'futon2.aif.generic.precision 'add-intervals))]
    (is (= {:lo 4 :hi 6} (add-intervals {:lo 1 :hi 2} {:lo 3 :hi 4})))
    (is (= :invalid-interval
           (ex-reason #(add-intervals {:lo "1" :hi 2} {:lo 3 :hi 4}))))))

(deftest initial-sign-excluded-guards-nonnumeric-enclosure
  (let [initial-sign-excluded?
        (var-get (ns-resolve 'futon2.aif.generic.precision 'initial-sign-excluded?))]
    (is (true? (initial-sign-excluded? :up {:lo 1 :hi 2})))
    (is (= :invalid-enclosure
           (ex-reason #(initial-sign-excluded? :up {:lo "1" :hi 2}))))))

(deftest opposite-point-sign-guards-nonnumeric-error
  (let [opposite-point-sign?
        (var-get (ns-resolve 'futon2.aif.generic.precision 'opposite-point-sign?))]
    (is (true? (opposite-point-sign? :up {:lo -2 :hi -1})))
    (is (= :invalid-point-error
           (ex-reason #(opposite-point-sign? :up {:lo -2 :hi "-1"}))))))

(deftest policy-action-requires-integer-action-indices
  (let [policy-action (var-get (ns-resolve 'futon2.aif.generic.precision 'policy-action))]
    (is (= 1 (policy-action [0 1] 1)))
    (is (re-find #"every\? int\? policy"
                 (or (assertion-message #(policy-action [0 :bad] 1)) "")))))

(defn- exact [value]
  {:top false :lo value :hi value :error-bound 0 :convergence :exact})

(def top-value {:top true})

(def base-model
  {:actions [:u0 :u1] :horizon 2 :beta-prior 1
   :E {:weights [1 1 1 1]}})

(deftest novelty-input-requires-observation-vector
  (doseq [m [{} {:observations nil} {:observations '(:o)}]]
    (is (thrown-with-msg? AssertionError #"vector\? \(:observations model\)"
                          (#'precision/novelty-input-value m [1]))))
  (is (= 1/2 (#'precision/novelty-input-value
              {:observations [:o] :A [[1]] :novelty [[1/2]]} [1]))))

(defn- public-precision-pre [& args]
  ;; The same checks in the worker must not mask a missing public check.
  (with-redefs [transcendental/with-exp-interval-cache
                (fn [_] (throw (ex-info "Reached the public body" {})))]
    (apply precision/settle-precision args)))

(deftest settlement-checks-model-fields-on-both-entry-points
  (let [scores (vec (repeat 4 (exact 0)))]
    (doseq [settle [public-precision-pre #'precision/settle-precision*]
            [bad clause] [[(dissoc base-model :E) #"vector\? .*:weights"]
                          [(assoc-in base-model [:E :weights] '(1 1 1 1)) #"vector\? .*:weights"]
                          [(assoc-in base-model [:E :weights] [1]) #"count fs.*:weights"]
                          [(assoc-in base-model [:E :weights] [1 1 nil 1]) #"number\? .*:weights"]
                          [(dissoc base-model :horizon) #"number\? \(:horizon model\)"]
                          [(assoc base-model :horizon nil) #"number\? \(:horizon model\)"]
                          [(dissoc base-model :beta-prior) #"exact-rational\? \(:beta-prior model\)"]
                          [(assoc base-model :beta-prior 0.5) #"exact-rational\? \(:beta-prior model\)"]
                          [(assoc base-model :beta-prior 0) #"pos\? \(:beta-prior model\)"]]]
      (is (thrown-with-msg? AssertionError clause
                            (settle 8 bad scores scores 2 {} 0))))))

(deftest settlement-checks-score-rows-on-both-entry-points
  (let [scores (vec (repeat 4 (exact 0)))]
    (is (= :exists-settled-hypothesis-fails
           (:reason (precision/settle-precision 8 base-model scores (vec (repeat 4 {:top true})) 1 {} 0))))
    (doseq [settle [public-precision-pre #'precision/settle-precision*]]
      (is (thrown-with-msg? AssertionError #"map\? fs"
                            (settle 8 base-model (assoc scores 0 nil) scores 2 {} 0)))
      (is (thrown-with-msg? AssertionError #"map\? gs"
                            (settle 8 base-model scores (assoc scores 0 nil) 2 {} 0)))
      (doseq [row [{:hi 1} {:lo nil :hi 1} {:lo "0" :hi 1}
                   {:lo 0} {:lo 0 :hi nil} {:lo 0 :hi "1"}]]
        (is (thrown-with-msg? AssertionError #"number\? .* fs\)"
                              (settle 8 base-model (assoc scores 0 row) scores 2 {} 0)))
        (is (thrown-with-msg? AssertionError #"number\? .* gs\)"
                              (settle 8 base-model scores (assoc scores 0 row) 2 {} 0)))))))

(deftest settlement-worker-checks-call-arguments
  (let [args [8 base-model [(exact 0)] [(exact 0)] 2 {} 0]
        ;; Empty support avoids downstream checks on t, so only the worker can reject it.
        args (assoc-in args [1 :E :weights] [0])]
    (doseq [[i bad clause] [[0 1.0 #"int\? fuel"] [0 -1 #">= fuel"]
                            [1 (java.util.HashMap. (args 1)) #"map\? model"]
                            [2 (list (exact 0)) #"vector\? fs"] [3 (list (exact 0)) #"vector\? gs"]
                            [3 [] #"count fs.*count gs"]
                            [4 1.0 #"int\? t"] [4 -1 #">= t"] [5 nil #"map\? context"]
                            [6 nil #"number\? delta-beta"] [6 0.5 #"exact-rational\? delta-beta"]
                            [6 -1 #">= delta-beta"]]]
      (is (thrown-with-msg? AssertionError clause
                            (apply #'precision/settle-precision* (assoc args i bad)))))))

(deftest supported-refusals-precede-bracketing
  (let [scores (vec (repeat 4 (exact 0)))
        f {:status :refused :reason :could-not-say-unmodeled}
        g {:status :refused :reason :missing-forecast}
        fs (assoc scores 2 f)
        gs (assoc scores 1 g)
        settle #(precision/settle-precision 8 %1 %2 %3 1 {} 1/16)]
    (with-redefs [precision/lean-bracket (fn [& _] (throw (ex-info "unexpected bracket" {})))]
      (is (= f (settle base-model fs scores)))
      (is (= g (settle base-model scores gs)))
      (is (= f (settle base-model fs gs)))
      (let [model (assoc-in base-model [:E :weights] [0 1 1 1])]
        (is (= g (settle model (assoc scores 0 f) gs)))
        (is (= f (settle model fs (assoc scores 0 g)))))
      (is (= :exists-settled-hypothesis-fails
             (:reason (settle (assoc-in base-model [:E :weights] [0 0 0 0]) fs gs)))))
    (is (= :final-step (:convergence (precision/settle-precision 8 base-model fs gs 2 {} 0))))
    (is (= [:equal-prior [1 1]]
           ((juxt :convergence :beta-bracket) (settle base-model scores scores))))))

(deftest final-step-settles-exactly-at-prior
  (let [result (precision/settle-precision
                20 base-model (vec (repeat 4 (exact 0)))
                (vec (repeat 4 (exact 0))) 2 {} 0)]
    (is (= [1 1] (:beta-bracket result)))
    (is (= [{:lo 0 :hi 0} {:lo 0 :hi 0}] (:error-at result)))))

(deftest all-policies-ruled-out-is-indeterminate
  (let [result (precision/settle-precision
                20 base-model (vec (repeat 4 top-value))
                (vec (repeat 4 (exact 0))) 1 {} 1/16)]
    (is (= :indeterminate (:status result)))
    (is (= :exists-settled-hypothesis-fails (:reason result)))
    (is (nil? (:beta-bracket result)))))

(deftest equal-g-settles-at-beta-prior
  (let [fs (vec (repeat 4 (exact 0)))
        gs (vec (repeat 4 (exact 2)))
        result (precision/settle-precision 20 base-model fs gs 1 {} 0)
        at-prior (precision/precision-error 20 base-model 1 fs gs)]
    (is (<= (first (:beta-bracket result)) 1 (second (:beta-bracket result))))
    (is (= :equal-prior (:convergence result)))
    (is (<= (:lo at-prior) 0 (:hi at-prior)))))

(defn- typed-print [value]
  (binding [*print-dup* true *print-readably* true *print-level* nil *print-length* nil]
    (pr-str value)))

(deftest scoped-score-exp-distinguishes-fuel-and-numeric-representation
  (let [inputs [[0 1/3] [8 1/3] [8 1] [8 1N]]
        run (fn [] (mapv (fn [[fuel x]] (typed-print (transcendental/exp-interval fuel x))) inputs))
        uncached @#'transcendental/exp-interval-uncached
        misses (volatile! 0)]
    (with-redefs-fn
      {#'transcendental/exp-interval-uncached (fn [fuel x] (vswap! misses inc) (uncached fuel x))}
      (fn []
        (let [expected (run)]
          (is (= 4 @misses))
          (is (not= (expected 0) (expected 1)))
          (is (not= (expected 2) (expected 3)))
          (vreset! misses 0)
          (transcendental/with-exp-interval-cache
           (fn []
             (is (= expected (run)))
             (is (= expected (run)))
             (is (= 4 @misses))))
          (is (= expected (run)))
          (is (= 8 @misses)))))))

(deftest score-exp-cache-is-fresh-for-each-real-settle
  (let [fs (vec (repeat 4 (exact 0)))
        gs (vec (repeat 4 (exact 2)))
        settle #(precision/settle-precision 20 base-model fs gs 1 {} 0)
        exp transcendental/exp-interval
        uncached @#'transcendental/exp-interval-uncached
        requests (volatile! [])
        misses (volatile! [])
        run (fn []
              (vreset! requests [])
              (vreset! misses [])
              (let [result (settle)]
                (is (= :equal-prior (:convergence result)))
                (is (< 0 (count @misses) (count @requests)))
                (is (= (vec (distinct @requests)) @misses))
                [(typed-print result) @misses]))]
    (with-redefs-fn
      {#'transcendental/exp-interval (fn [fuel x]
                                     (vswap! requests conj (typed-print [fuel x]))
                                     (exp fuel x))
       #'transcendental/exp-interval-uncached (fn [fuel x]
                                              (vswap! misses conj (typed-print [fuel x]))
                                              (uncached fuel x))}
      (fn [] (is (= (run) (run)))))))

(deftest lean-bracket-uses-step-record-live-support
  ;; Live is E>0 and F finite, so policies 0 and 2 give K=2, lower=1/6,
  ;; and upper=1+(3-2)=2. F-top policy 1 and zero-habit policy 3 are absent.
  (let [m (assoc base-model :E {:weights [1 100 1 0]})
        fs [(exact 0) top-value (exact 0) (exact 0)]
        gs [(exact 2) (exact 5) (exact 3) top-value]]
    (is (= [1/6 2] (precision/lean-bracket m fs gs)))))

(deftest signed-product-uses-all-four-corners
  (is (= {:lo -15 :hi 21}
         (transcendental/signed-product {:lo -2 :hi 3} {:lo -5 :hi 7}))))

(def arithmetic-model
  {:states [:s0 :s1] :observations [:o0 :o1] :actions [:u0 :u1]
   :A [[9/10 1/10] [1/5 4/5]]
   :B [[[4/5 1/5] [1/10 9/10]] [[1/5 4/5] [9/10 1/10]]]
   :D [3/4 1/4] :C [[9/10 1/10] [9/10 1/10] [9/10 1/10]]
   :E {:weights [1 1 1 1]} :beta-prior 1 :novelty [[0 0] [0 0]]
   :horizon 2 :preference-extension :repeat-last})

(defn- real-scores []
  (let [observations [(model/received :said 0) (model/received :said 1)]
        policies (model/enumerate-policies (:actions arithmetic-model)
                                           (:horizon arithmetic-model))]
    {:fs (mapv (fn [policy]
                 (free-energy/free-energy 20 arithmetic-model policy observations 1))
               policies)
     :gs (mapv (fn [policy]
                 (efe/expected-free-energy 20 arithmetic-model policy observations 1))
               policies)}))

(deftest step-zero-proves-equal-free-energy-from-exact-beliefs
  (let [observations [(model/received :said 0)]
        policies (model/enumerate-policies (:actions arithmetic-model)
                                           (:horizon arithmetic-model))
        fs (mapv (fn [policy]
                   (free-energy/free-energy 8 arithmetic-model policy observations 0))
                 policies)
        gs (mapv (fn [policy]
                   (efe/expected-free-energy 8 arithmetic-model policy observations 0))
                 policies)
        without-evidence (precision/settle-precision
                          8 arithmetic-model fs gs 0 {} 1/16)
        result (precision/settle-precision
                8 arithmetic-model fs gs 0
                {:policies policies :observations observations} 1/16)]
    (is (= :prior-sign-uncertified (:reason without-evidence)))
    (is (= [1 1] (:beta-bracket result)))
    (is (= :free-energy-independent-of-expected-free-energy
           (:zero-reason result)))
    (is (= [0] (:equal-free-energy-steps result)))))

(def switching-model
  {:states [0 1] :observations [0 1] :actions [0 1]
   :A [[9/10 1/10] [1/10 9/10]]
   :B [[[1 0] [0 1]] [[0 1] [1 0]]]
   :D [1 0] :C [[3/4 1/4] [3/4 1/4] [3/4 1/4]]
   :E {:policies [[0 0] [0 1] [1 0] [1 1]] :weights [1 1 1 1]}
   :beta-prior 1 :novelty [[0 0] [0 0]] :horizon 2
   :preference-extension :repeat-last})

(defn- scores-at [mdl observations t]
  (let [policies (model/enumerate-policies (:actions mdl) (:horizon mdl))]
    {:policies policies
     :fs (mapv (fn [policy]
                 (free-energy/free-energy 8 mdl policy observations t)) policies)
     :gs (mapv (fn [policy]
                 (efe/expected-free-energy 8 mdl policy observations t)) policies)}))

(deftest switching-step-one-has-rank-one-f-by-g-habit-matrix
  (let [observations [(model/received :said 0) (model/received :said 1)]
        {:keys [policies fs gs]} (scores-at switching-model observations 1)
        result (precision/settle-precision
                8 switching-model fs gs 1
                {:policies policies :observations observations} 1/16)]
    (is (= [1 1] (:beta-bracket result)))
    (is (= :free-energy-independent-of-expected-free-energy
           (:zero-reason result)))
    (is (= [[0 1] [2 3]] (:f-classes result)))
    (is (= [[0 3] [1 2]] (:g-classes result)))
    (is (= [[1 1] [1 1]] (:habit-matrix result)))))

(deftest rank-two-habit-matrix-stays-on-interval-path
  (let [observations [(model/received :said 0) (model/received :said 1)]
        mdl (assoc switching-model :E {:policies [[0 0] [0 1] [1 0] [1 1]]
                                       :weights [2 1 1 1]})
        {:keys [policies fs gs]} (scores-at mdl observations 1)
        result (precision/settle-precision
                8 mdl fs gs 1 {:policies policies :observations observations} 1/16)]
    (is (nil? (:zero-reason result)))
    (is (= :first-root-bracket (:convergence result)))))

(deftest distinct-f-with-shared-g-inputs-does-not-bypass-rank-test
  (let [observations [(model/received :said 0) (model/received :said 1)]
        mdl (assoc switching-model :E {:policies [[0 0] [0 1] [1 0] [1 1]]
                                       :weights [1 2 3 4]})
        {:keys [policies fs gs]} (scores-at mdl observations 1)
        result (precision/settle-precision
                8 mdl fs gs 1 {:policies policies :observations observations} 1/16)]
    (is (nil? (:zero-reason result)))
    (is (not= [1 1] (:beta-bracket result)))))

(deftest differing-exact-beliefs-do-not-take-equal-free-energy-branch
  (let [observations [(model/received :said 0) (model/received :said 1)]
        policies (model/enumerate-policies (:actions arithmetic-model)
                                           (:horizon arithmetic-model))
        {:keys [fs gs]} (real-scores)
        result (precision/settle-precision
                20 arithmetic-model fs gs 1
                {:policies policies :observations observations} 1/16)]
    (is (nil? (:zero-reason result)))
    (is (= :first-root-bracket (:convergence result)))))

(defn- midpoint-double [interval]
  (/ (+ (double (:lo interval)) (double (:hi interval))) 2.0))

(defn- softmax-double [weights beta costs]
  (let [raw (mapv (fn [weight cost]
                    (* (double weight) (Math/exp (- (/ cost beta)))))
                  weights costs)
        total (reduce + 0.0 raw)]
    (mapv (fn [weight] (/ weight total)) raw)))

(defn- reference-error [beta fs gs]
  (let [weights (get-in arithmetic-model [:E :weights])
        g-values (mapv midpoint-double gs)
        f-values (mapv midpoint-double fs)
        posterior-costs (mapv + g-values (mapv (fn [f] (* beta f)) f-values))
        post (softmax-double weights beta posterior-costs)
        prior (softmax-double weights beta g-values)]
    (+ 1.0 (- beta)
       (reduce + 0.0 (map (fn [p p0 g] (* (- p p0) g)) post prior g-values)))))

(defn- reference-root [fs gs]
  (loop [low 1.0e-6 high 5.0 steps 100]
    (if (zero? steps)
      (/ (+ low high) 2.0)
      (let [middle (/ (+ low high) 2.0)]
        (if (pos? (reference-error middle fs gs))
          (recur middle high (dec steps))
          (recur low middle (dec steps)))))))

(deftest real-model-has-sound-bounded-bracket
  (let [{:keys [fs gs]} (real-scores)
        coarse (precision/settle-precision 8 arithmetic-model fs gs 1 {} 1/16)
        fine (precision/settle-precision 20 arithmetic-model fs gs 1 {} 1/16)
        [a b] (:beta-bracket fine)
        [error-a error-b] (:error-at fine)
        reference (reference-root fs gs)
        all-g (mapv (fn [g] (if (= true (:top g)) (exact 0) g)) gs)
        upper (+ 1 (- (reduce max (mapv (fn [g] (:hi g)) all-g))
                      (reduce min (mapv (fn [g] (:lo g)) all-g))))
        lower-error (precision/precision-error 20 arithmetic-model 1/10 fs gs)
        upper-error (precision/precision-error 20 arithmetic-model upper fs gs)]
    (is (pos? (:lo error-a)))
    (is (neg? (:hi error-b)))
    (is (<= (- b a) 1/16))
    (let [[lo hi] (:beta-bracket coarse)]
      (is (<= (- hi lo) 1/16))
      (is (<= (double lo) reference (double hi))))
    (is (<= (double a) reference (double b)))
    (is (pos? (:lo lower-error)))
    (is (<= (:hi upper-error) 0))))

(deftest first-root-walk-retains-zero-excluded-cells
  (let [{:keys [fs gs]} (real-scores)
        result (precision/settle-precision 20 arithmetic-model fs gs 1 {} 1/16)
        cells (:zero-excluded-cells result)]
    (is (= :first-root-bracket (:convergence result)))
    (is (seq cells))
    (is (every? (fn [entry]
                  (let [enclosure (:enclosure entry)]
                    (or (pos? (:lo enclosure)) (neg? (:hi enclosure)))))
                cells))))

(deftest zero-delta-beta-refuses-interval-route
  (let [{:keys [fs gs]} (real-scores)]
    (is (= {:status :indeterminate :reason :delta-beta-zero-on-interval-route}
           (precision/settle-precision 20 arithmetic-model fs gs 1 {} 0)))))

(deftest exp-taylor-is-an-outward-enclosure
  (doseq [x [0 1/2 -1 3 -20 10]]
    (let [k (loop [candidate 0 divisor 1]
              (if (<= (/ (abs x) divisor) 1)
                candidate (recur (inc candidate) (* 2 divisor))))
          interval (logcert/exp-taylor 16 k 64 x)
          oracle (Math/exp (double x))
          margin (* 4 (Math/ulp oracle))]
      (is (<= (- (double (:lo interval)) margin)
              oracle
              (+ (double (:hi interval)) margin)))))
  (is (= :exp-taylor-range
         (:reason (logcert/exp-taylor 8 0 32 3))))
  ;; With r=0, m=2 at x=1 would return S=2, which excludes exp(1).
  (is (not (<= 2 (Math/exp 1.0) 2))))

(deftest scoped-taylor-distinguishes-k-and-numeric-representation
  (let [inputs [[8 0 32 1/3] [8 1 32 1/3] [8 1 32 1] [8 1 32 1N]]
        run #(mapv (fn [args] (typed-print (apply log-reuse/exp-taylor args))) inputs)
        uncached logcert/exp-taylor
        misses (volatile! 0)]
    (with-redefs-fn
      {#'logcert/exp-taylor (fn [m k p x]
                                      (vswap! misses inc)
                                      (uncached m k p x))}
      (fn []
        (let [expected (run)]
          (is (= 4 @misses))
          (is (not= (expected 0) (expected 1)))
          (is (not= (expected 2) (expected 3)))
          (vreset! misses 0)
          (log-reuse/with-exp-taylor-cache
           (fn []
             (is (= expected (run)))
             (is (= expected (run)))
             (is (= 4 @misses))))
          (is (= expected (run)))
          (is (= 8 @misses)))))))

(deftest taylor-lookup-is-fresh-per-search-cell-and-absent-from-record-checks
  (let [values {:E [1 1] :F [3 0] :G [0 2] :beta-prior 1/5}
        search-cell (fn [] (#'precision/least-record-parameters values [1/5 1/5] :up))
        exp log-reuse/exp-taylor
        uncached logcert/exp-taylor
        requests (volatile! [])
        misses (volatile! [])
        clear! (fn [] (vreset! requests []) (vreset! misses []))
        run (fn []
              (clear!)
              (let [result (search-cell)]
                (is (= :clear (:status result)))
                (is (< 0 (count @misses) (count @requests)))
                (is (= (vec (distinct @requests)) @misses))
                [(typed-print (:enclosure result)) @misses]))]
    (with-redefs-fn
      {#'log-reuse/exp-taylor (fn [m k p x]
                             (vswap! requests conj (typed-print [m k p x]))
                             (exp m k p x))
       #'logcert/exp-taylor (fn [m k p x]
                                      (vswap! misses conj (typed-print [m k p x]))
                                      (uncached m k p x))}
      (fn []
        (is (= (run) (run)))
        (clear!)
        (precision/record-precision-cell values 1/5 1/5
                                         {:m 12 :k 4 :p 40 :s-post -3 :s-prior 0} :up)
        (is (empty? @requests))
        (is (seq @misses))))))

(deftest rational-precision-cell-agrees-with-lean-fixture
  (let [values {:E [1 1] :F [3 0] :G [0 2] :beta-prior 1/5}
        params {:m 12 :k 4 :p 40 :s-post -3 :s-prior 0}
        clear (precision/record-precision-cell values 1/5 201/1000 params :up)
        overlap (precision/record-precision-cell values 201/1000 203/1000 params :up)]
    (is (:clear clear))
    (is (not (:clear (precision/record-precision-cell
                      values 1/5 201/1000 params :down))))
    (is (not (:clear overlap)))
    (is (not (:clear (precision/record-precision-cell
                      values 201/1000 203/1000 params :down))))))

(deftest recorded-cells-and-far-witness-recompute-from-record-values
  (let [{:keys [fs gs]} (real-scores)
        result (precision/settle-precision 20 arithmetic-model fs gs 1 {} 1/16)
        values {:E (get-in arithmetic-model [:E :weights])
                :F (mapv (fn [f] (record-values/record-point nil f)) fs)
                :G (mapv (fn [g] (record-values/record-point 0 g)) gs)
                :beta-prior 1}
        cells (:zero-excluded-cells result)
        entries (conj cells (:far-witness result))]
    (is (= 1 (second (:cell (first cells)))))
    (is (every? true?
                (mapv (fn [left right]
                        (= (first (:cell left)) (second (:cell right))))
                      cells (subvec cells 1))))
    (doseq [entry entries]
      (let [[a b] (:cell entry)
            direction (if (neg? (get-in entry [:enclosure :hi])) :down :up)
            recomputed (precision/record-precision-cell
                        values a b (select-keys entry [:m :k :p :s-post :s-prior])
                        direction)]
        (is (:clear recomputed))
        (is (= (select-keys (:enclosure entry) [:lo :hi])
               (select-keys recomputed [:lo :hi])))))
    (let [entry (first cells)
          [a b] (:cell entry)
          smaller (precision/record-precision-cell
                   values a b (assoc (select-keys entry [:m :k :p :s-post :s-prior])
                                     :p (quot (:p entry) 2)) :down)]
      (is (not= (select-keys (:enclosure entry) [:lo :hi])
                (select-keys smaller [:lo :hi]))))))

(deftest engine-produced-f-top-also-has-g-top
  (let [m {:states [:s0 :s1] :observations [:o0 :o1] :actions [:stay :flip]
           :A [[1 0] [0 1]]
           :B [[[1 0] [0 1]] [[0 1] [1 0]]]
           :D [1 0] :C [[1/2 1/2] [1/2 1/2] [1/2 1/2]]
           :E {:weights [1 1 1 1]} :beta-prior 1 :novelty [[0 0] [0 0]]
           :horizon 2 :preference-extension :repeat-last}
        observations [(model/received :said 0) (model/received :said 0)]
        policy [1 0]
        f (free-energy/free-energy 8 m policy observations 1)
        g (efe/expected-free-energy 8 m policy observations 1)]
    (is (:top f))
    (is (:top g))))

(def first-root-counterexample
  {:actions [:u0 :u1] :horizon 2 :beta-prior 1/5
   :E {:weights [1 1]}})

(deftest settle-precision-selects-first-of-three-roots
  (let [fs [(exact 3) (exact 0)]
        gs [(exact 0) (exact 2)]
        result (precision/settle-precision 20 first-root-counterexample fs gs 1 {} 1/16)
        [a b] (:beta-bracket result)]
    (is (<= (double a) 0.20190 (double b)))
    (is (not (<= (double a) 0.38151 (double b))))
    (is (not (<= (double a) 1.46677 (double b))))
    (is (= :first-root-bracket (:convergence result)))))

(defn- square-enclosure [cell]
  (let [a (first cell)
        b (second cell)
        left (* (- a 1) (- a 1))
        right (* (- b 1) (- b 1))]
    {:lo (if (<= a 1 b) 0 (min left right))
     :hi (max left right)}))

(defn- square-point [beta]
  (let [value (* (- beta 1) (- beta 1))]
    {:lo value :hi value}))

(deftest touching-zero-is-not-skipped-by-endpoint-signs
  (let [result (precision/first-root-bracket
                20 1/16 1/2 1/2 :up 3/2 square-enclosure square-point (constantly {}))]
    (is (= :indeterminate (:status result)))
    (is (= :first-root-zero-not-excluded (:reason result)))
    (is (<= (first (:cell result)) 1 (second (:cell result))))
    (is (<= (apply - (reverse (:cell result)))
            (* 1/2 (transcendental/rounding-unit 20))))))

(defn- downward-enclosure [cell]
  {:lo (- 1 (second cell)) :hi (- 1 (first cell))})

(defn- downward-point [beta]
  (let [value (- 1 beta)] {:lo value :hi value}))

(deftest first-root-helper-searches-downward
  (let [result (precision/first-root-bracket
                16 3/4 1/2 3/2 :down 1/2 downward-enclosure downward-point (constantly {}))
        [a b] (:beta-bracket result)]
    (is (< b 3/2))
    (is (<= a 1 b))))

(deftest endpoint-sign-only-plant-would-skip-a-touching-root
  (let [bad-endpoint-helper
        (fn [prior bound point]
          (if (and (pos? (:lo (point prior)))
                   (pos? (:lo (point bound))))
            {:beta-bracket [prior bound]}
            {:status :indeterminate}))
        planted (bad-endpoint-helper 1/2 3/2 square-point)
        actual (precision/first-root-bracket
                20 1/16 1/2 1/2 :up 3/2 square-enclosure square-point (constantly {}))]
    (is (= [1/2 3/2] (:beta-bracket planted)))
    (is (= :first-root-zero-not-excluded (:reason actual)))))

(deftest f-top-policy-is-absent-from-both-posterior-copies
  (let [observations [(model/received :said 0)]
        policies (model/enumerate-policies (:actions arithmetic-model)
                                           (:horizon arithmetic-model))
        fs (mapv (fn [policy]
                   (free-energy/free-energy 8 arithmetic-model policy observations 0))
                 policies)
        gs (mapv (fn [policy]
                   (efe/expected-free-energy 8 arithmetic-model policy observations 0))
                 policies)
        planted (assoc fs 3 top-value)
        result (precision/settle-precision
                8 arithmetic-model planted gs 0
                {:policies policies :observations observations} 1/16)
        zero-model (assoc-in arithmetic-model [:E :weights 3] 0)
        without (precision/settle-precision
                 8 zero-model planted gs 0
                 {:policies policies :observations observations} 1/16)
        error (precision/precision-error 8 arithmetic-model 1 planted gs)]
    (is (not (:top (get gs 3))))
    (is (= {:lo 0 :hi 0}
           (select-keys (get-in error [:posterior :posterior 3]) [:lo :hi])))
    (is (= {:lo 0 :hi 0}
           (select-keys (get-in error [:prior :posterior 3]) [:lo :hi])))
    (is (= (:beta-bracket without) (:beta-bracket result)))))

(deftest record-exponent-box-requires-exact-inputs
  (doseq [args [[1.0 2.0 0 1] [1.0 2 0 1] [1 2.0 0 1] [1 2 0 1.0] [1 2 0.5 1]]]
    (is (thrown-with-msg? AssertionError #"exact-rational\? [abfg]\)"
                          (apply #'precision/record-exponent-box args))))
  (is (= {:lo -1 :hi -1/2} (#'precision/record-exponent-box 1 2 0 1)))
  (is (nil? (#'precision/record-exponent-box 1 2 nil 1))))

(deftest first-finite-lower-requires-a-numeric-bound
  (is (thrown-with-msg? AssertionError #"some some\? boxes"
                        (#'precision/first-finite-lower [])))
  (is (thrown-with-msg? AssertionError #"number\? \(:lo"
                        (#'precision/first-finite-lower [nil {}])))
  (is (= 0 (#'precision/first-finite-lower [nil {:lo 0} {:lo 3}]))))

(deftest support-requires-aligned-policy-vectors
  (let [model {:E {:weights [1]}}]
    (is (thrown-with-msg? AssertionError #"every\? map\? fs"
                          (#'precision/prior-support model [0])))
    (is (thrown-with-msg? AssertionError #"count gs"
                          (#'precision/eligible-indices model [{}] [])))
    (is (thrown-with-msg? AssertionError #"every\? map\? fs"
                          (#'precision/eligible-indices model [0] [{}])))
    (is (thrown-with-msg? AssertionError #"every\? map\? gs"
                          (#'precision/eligible-indices model [{}] [0])))
    (doseq [weights ['(1) [] [nil]]]
      (let [bad {:E {:weights weights}}]
        (is (thrown-with-msg? AssertionError #"weights"
                              (#'precision/prior-support bad [{}])))
        (is (thrown-with-msg? AssertionError #"weights"
                              (#'precision/eligible-indices bad [{}] [{}])))))
    (is (= [0] (#'precision/prior-support model [{}])))
    (is (= [0] (#'precision/eligible-indices model [{}] [{}])))
    (is (= [] (#'precision/eligible-indices model [{}] [{:top true}])))))

(deftest exponent-arguments-require-both-endpoints
  (doseq [box [{} {:lo 0} {:hi 2}]]
    (is (thrown-with-msg? AssertionError #"number\? \(:lo"
                          (#'precision/exponent-arguments 1 [box]))))
  (is (= [-1 1] (#'precision/exponent-arguments 1 [nil {:lo 0 :hi 2}]))))

(deftest midpoint-requires-exact-endpoints
  (is (thrown-with-msg? AssertionError #"exact-rational\? a"
                        (#'precision/exact-midpoint 1.0 (Math/nextUp 1.0))))
  (is (thrown-with-msg? AssertionError #"exact-rational\? b"
                        (#'precision/exact-midpoint 1 2.0)))
  (is (= 3/2 (#'precision/exact-midpoint 1 2))))

(deftest f-top-class-with-proportional-g-row-keeps-exact-route
  ;; F-top policies 2 and 3 are outside Live; the remaining single F class
  ;; has one policy in each G class, so its one-row W has rank one.
  (let [observations [(model/received :said 0) (model/received :said 1)]
        {:keys [policies fs gs]} (scores-at switching-model observations 1)
        planted (assoc fs 2 top-value 3 top-value)
        result (precision/settle-precision
                8 switching-model planted gs 1
                {:policies policies :observations observations} 1/16)
        step {:E (mapv (fn [weight] {:value weight})
                       (get-in switching-model [:E :weights]))
              :F (mapv (fn [f] {:value (record-values/record-point nil f)}) planted)
              :G (mapv (fn [g] (record-values/record-point 0 g)) gs)
              :beta 1 :beta0 1}
        table (record-values/exact-table step)]
    (is (= [1 1] (:beta-bracket result)))
    (is (= :free-energy-independent-of-expected-free-energy
           (:zero-reason result)))
    (is (= [[0 1]] (:f-classes result)))
    (is (= [[1 1]] (:habit-matrix result)))
    (is (:valid (record-values/check-exact-table step table)))
    ;; Relation (a): the finite value row is the engine matrix; the total
    ;; record partition additionally has the required zero F=top row.
    (is (= [[1 1] [0 0]] (:W table)))))

(deftest f-top-policy-does-not-enter-the-rank-test
  (let [observations [(model/received :said 0) (model/received :said 1)]
        {:keys [policies fs gs]} (scores-at switching-model observations 1)
        planted (assoc fs 3 top-value)
        result (precision/settle-precision
                8 switching-model planted gs 1
                {:policies policies :observations observations} 1/16)
        zero-model (assoc-in switching-model [:E :weights 3] 0)
        without (precision/settle-precision
                 8 zero-model planted gs 1
                 {:policies policies :observations observations} 1/16)
        error (precision/precision-error 8 switching-model 1 planted gs)]
    (is (= {:lo 0 :hi 0}
           (select-keys (get-in error [:posterior :posterior 3]) [:lo :hi])))
    (is (= {:lo 0 :hi 0}
           (select-keys (get-in error [:prior :posterior 3]) [:lo :hi])))
    (is (= (:beta-bracket without) (:beta-bracket result)))))
