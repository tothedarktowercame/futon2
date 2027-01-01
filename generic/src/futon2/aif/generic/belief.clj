(ns futon2.aif.generic.belief
  "Generic finite-state perception kernels over plain vectors.

  Mirrors predictedState and observationProbability
  (DarkTower/WarMachine/ExactBeliefTrajectory.lean:47-53), exactBeliefUpdate
  and its zero-evidence refusal (DarkTower/AIF/TermsIdentified.lean:96;
  DarkTower/AIF/Turn.lean:300-327), beliefUnder's first observation and
  policy-specific B steps (Turn.lean:275-289,379-384), and
  rolloutState/predictedOutcome
  (DarkTower/AIF/PolicyRollout.lean:38-46,114-116).

  The latter definitions are generic arithmetic despite their source path;
  this namespace gives them no domain-specific meaning."
  (:require [futon2.aif.generic.model :as model]))

(defn- distribution? [xs n]
  (and (vector? xs) (= n (count xs))
       (every? #(and (number? %) (>= % 0)) xs)
       (= 1 (reduce + 0 xs))))

;; A scope is owned by one scorer or checker. Its matrices are identified
;; by object identity and its prefixes by the push, starting law and moves.
(def ^:dynamic ^:private *rollouts* nil)

(defn with-rollouts
  "Share prefixes for each push only during thunk. A nested producer can use
   its caller's scope on the same transition table. A checker starts fresh."
  [model fresh? thunk]
  {:pre [(or (nil? model) (map? model)) (boolean? fresh?) (ifn? thunk)]}
  (if (and (not fresh?) *rollouts* (identical? (:B model) (:B *rollouts*)))
    (thunk)
    (binding [*rollouts* {:B (:B model) :prefixes (volatile! {})
                          :transitions (java.util.IdentityHashMap.)
                          :validated-transitions (java.util.IdentityHashMap.)
                          :projections (java.util.IdentityHashMap.)
                          :novelty (java.util.IdentityHashMap.)}]
      (thunk))))

(defn- exact? [x]
  (or (integer? x) (ratio? x)))

(defn- wide? [x]
  (or (ratio? x) (instance? clojure.lang.BigInt x) (instance? java.math.BigInteger x)))

(defn weighted-sum
  "Exact dot product. Keep the original arithmetic for unsupported
   number types or malformed inputs, including bad zero-mass entries."
  [law values]
  (if (and (vector? law) (vector? values) (= (count law) (count values))
           (every? exact? law) (every? exact? values))
    (let [sum (reduce-kv (fn [total i mass]
                           (let [x (values i)]
                             (if (or (zero? mass) (zero? x))
                               total
                               (+ total (* mass x)))))
                         0 law)]
      (if (and (integer? sum) (or (some wide? law) (some wide? values)))
        (bigint sum)
        sum))
    (reduce + 0 (map-indexed (fn [i mass] (* mass (get values i))) law))))

(defn- sparse-rows [matrix width]
  ;; Even a zero product can promote a column's integer result to BigInt.
  ;; Preserve that representation for the printed certificates.
  (let [wide (boolean-array width)
        rows (mapv (fn [row]
                     (reduce-kv (fn [entries j value]
                                  (when (wide? value) (aset-boolean wide j true))
                                  (if (zero? value) entries (conj entries [j value])))
                                [] row))
                   matrix)]
    {:rows rows :wide wide :width width}))

(defn- prepared [matrix width transition?]
  {:pre [(vector? matrix) (integer? width) (>= width 0) (boolean? transition?)]}
  (let [cache (if transition? (:transitions *rollouts*) (:projections *rollouts*))
        entry (when cache (.get cache matrix))]
    (if (and entry (= width (:width entry)))
      entry
      (let [result (when (and (vector? matrix)
                              (every? #(and (vector? %) (= width (count %)) (every? exact? %))
                                      matrix))
                     (sparse-rows matrix width))]
        (when cache (.put cache matrix result))
        result))))

(defn- exact-rows? [matrix width i]
  {:pre [(vector? matrix) (integer? width) (>= width 0)
         (integer? i) (<= 0 i (count matrix))]
   :decreases (-' (count matrix) i)}
  (if (= i (count matrix))
    true
    (let [row (get matrix i)]
      (and (vector? row) (= width (count row)) (every? exact? row)
           (recur matrix width (inc' i))))))

(defn- novelty-row [a-row w s o total]
  {:pre [(vector? a-row) (vector? w) (= (count a-row) (count w))
         (integer? s) (>= s 0) (integer? o) (<= 0 o (count w))
         (exact? total)]
   :decreases (-' (count w) o)}
  (if (= o (count w))
    total
    (recur a-row w s (inc' o)
           (+' total (*' (get a-row o) (get-in w [o s]))))))

(defn- novelty-rows-from [a w s rows]
  {:pre [(vector? a) (vector? w) (integer? s) (<= 0 s (count a))
         (vector? rows) (= s (count rows))]
   :decreases (-' (count a) s)}
  (if (= s (count a))
    rows
    (recur a w (inc' s) (conj rows (novelty-row (get a s) w s 0 0)))))

(defn ^:no-doc compute-novelty-rows
  "The uncached inner sum used by both the scorer and the record checker."
  [model w]
  {:pre [(map? model) (vector? (:states model)) (vector? (:observations model))
         (vector? (:A model)) (vector? w)
         (= (count (:A model)) (count (:states model)))
         (= (count w) (count (:observations model)))
         (exact-rows? (:A model) (count w) 0)
         (exact-rows? w (count (:A model)) 0)]
   :post [(vector? %) (= (count %) (count (:states model)))]}
  (novelty-rows-from (:A model) w 0 []))

(defn novelty-rows
  "The inner A[s,o] W[o,s] sum is constant across policies. Share it
   only for the same A, W and dimensions in the current call."
  [model w]
  {:pre [(map? model) (vector? (:states model)) (vector? (:observations model))
         (vector? (:A model)) (vector? w)]}
  (let [cache (:novelty *rollouts*)
        a (:A model)
        dimensions [(count (:states model)) (count (:observations model))]
        rows (when cache (.get cache a))]
    (if (and rows (identical? w (:w rows)) (= dimensions (:dimensions rows)))
      (:values rows)
      (let [values (compute-novelty-rows model w)]
        (when cache (.put cache a {:w w :dimensions dimensions :values values}))
        values))))

(defn- dense-product [matrix p width]
  (mapv (fn [j]
          (reduce + 0 (map-indexed (fn [i mass] (* mass (get-in matrix [i j]))) p)))
        (range width)))

(defn- multiply-law [matrix p width transition?]
  (let [{:keys [rows wide]} (when (and (vector? p) (= (count p) (count matrix))
                                      (every? exact? p))
                              (prepared matrix width transition?))]
    (if-not rows
      (dense-product matrix p width)
      (let [wide-law? (some wide? p)
            totals (reduce-kv
                    (fn [acc i mass]
                      (if (zero? mass)
                        acc
                        (reduce (fn [out [j value]]
                                  (assoc! out j (+ (nth out j) (* mass value))))
                                acc (rows i))))
                    (transient (vec (repeat width 0))) p)]
        (mapv (fn [j value]
                (if (and (integer? value) (or wide-law? (aget ^booleans wide j)))
                  (bigint value)
                  value))
              (range width) (persistent! totals))))))

(defn- validated-transition? [B-u]
  ;; Validate every row, including those with zero current mass. Only
  ;; reuse validation of the identical immutable table in this scope.
  (let [checked (:validated-transitions *rollouts*)]
    (and checked (.containsKey checked B-u))))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.qpredState"} q-predicted-state
  "One rational matrix product for the record checker. QDist permits
  residuals, and successive products need not sum to one."
  [B-u p]
  {:pre [(vector? B-u) (vector? p) (= (count B-u) (count p))
         (every? exact? p)
         (every? #(and (vector? %) (= (count p) (count %)) (every? exact? %)) B-u)]
   :post [(vector? %) (= (count p) (count %))]}
  (multiply-law B-u p (count p) true))

(defn ^{:spec/lean "DarkTower.WarMachine.ExactBeliefTrajectory.predictedState"} predicted-state
  "Push a Fin n-indexed rational belief through a Fin n by Fin n transition;
  ratios represent ℚ embedded in the Lean ℝ. B-u stores each stochastic
  column by source state, so B-u[s][s-prime] = P(s-prime | s, u)."
  [B-u p]
  {:pre [(vector? B-u) (vector? p) (every? number? p)
         (distribution? p (count p))
         (= (count B-u) (count p))
         (or (validated-transition? B-u) (every? #(distribution? % (count p)) B-u))]
   :post [(vector? %) (= (count p) (count %)) (= 1 (reduce + 0 %))]}
  ;; Sparse preparation alone says nothing about the exact row sums.
  (when-let [checked (:validated-transitions *rollouts*)]
    (.put checked B-u true))
  (multiply-law B-u p (count p) true))

(defn ^{:spec/lean "DarkTower.WarMachine.ExactBeliefTrajectory.observationProbability"}
  observation-probability
  "Return the exact rational mass of Fin |O| index O after one B push."
  [A B-u o p]
  {:pre [(vector? A) (vector? B-u) (int? o) (>= o 0)
         (vector? p) (every? number? p)]
   :post [(number? %) (<= 0 %) (<= % 1)]}
  (let [predicted (predicted-state B-u p)]
    (reduce + 0 (map-indexed (fn [s mass] (* (get-in A [s o]) mass)) predicted))))

(defn- condition-on [A o predicted]
  (let [evidence (reduce + 0 (map-indexed (fn [s mass] (* (get-in A [s o]) mass)) predicted))]
    (when-not (zero? evidence)
      (mapv (fn [s mass] (/ (* (get-in A [s o]) mass) evidence))
            (range (count predicted)) predicted))))

(defn ^{:spec/lean "DarkTower.AIF.exactBeliefUpdate"} exact-belief-update
  "Return nil exactly when the observation probability is zero."
  [A B-u o p]
  {:pre [(vector? A) (vector? B-u) (int? o) (>= o 0)
         (vector? p) (every? number? p)]
   :post [(or (nil? %) (and (vector? %) (= (count p) (count %))
                            (= 1 (reduce + 0 %))))]}
  (condition-on A o (predicted-state B-u p)))

(defn- policy-action [policy n]
  (get policy (min n (dec (count policy)))))

(defn- rollout-with-fuel
  [fuel model policy step p]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policy)
         (int? step) (>= step 0) (vector? p) (every? number? p)]
   :decreases fuel}
  (if (zero? fuel)
    p
    (rollout-with-fuel (dec fuel) model policy (inc step)
                       (predicted-state (get (:B model) (policy-action policy step)) p))))

(defn- shared-rollout [model policy n push]
  {:pre [(map? model) (vector? (:D model)) (vector? (:B model))
         (vector? policy) (int? n) (>= n 0) (ifn? push)
         (some? (:prefixes *rollouts*))]}
  (let [prior (:D model)
        cache (:prefixes *rollouts*)]
    (loop [step 0 prefix [] law prior]
      (if (= step n)
        law
        (let [move (policy-action policy step)
              next-prefix (conj prefix move)
              key [push prior next-prefix]
              next-law (or (get @cache key)
                           (let [next-law (push (get (:B model) move) law)]
                             (vswap! cache assoc key next-law)
                             next-law))]
          (recur (inc step) next-prefix next-law))))))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.qpredState"} q-rollout-state
  "Evaluate a prefix of the remaining policy from the recorded belief."
  [model policy n]
  {:pre [(map? model) (vector? (:D model)) (vector? (:B model))
         (vector? policy) (int? n) (<= 0 n (count policy))
         (every? #(and (int? %) (<= 0 %) (< % (count (:B model)))) (take n policy))]
   :post [(vector? %) (= (count (:D model)) (count %))]}
  (if (and *rollouts* (identical? (:B model) (:B *rollouts*)))
    (shared-rollout model policy n q-predicted-state)
    (reduce (fn [law move] (q-predicted-state (get (:B model) move) law))
            (:D model) (take n policy))))

(defn ^{:spec/lean "DarkTower.AIF.PolicyRollout.rolloutState"} rollout-state
  "Roll a Fin T-indexed policy over exact rational B rows; positions map to
  Fin indices and ratios represent ℚ embedded in ℝ."
  [model policy n]
  {:pre [(map? model) (vector? policy) (int? n) (>= n 0)]
   :post [(vector? %) (= 1 (reduce + 0 %))]}
  (if (and *rollouts* (identical? (:B model) (:B *rollouts*)))
    (shared-rollout model policy n predicted-state)
    (rollout-with-fuel n model policy 0 (:D model))))

(defn ^{:spec/lean "DarkTower.AIF.PolicyRollout.predictedOutcome"} predicted-outcome
  "Project an exact Fin |S| rollout through A onto Fin |O| index O."
  [model policy n o]
  {:pre [(map? model) (vector? policy) (int? n) (>= n 0)
         (int? o) (>= o 0)]
   :post [(number? %) (<= 0 %) (<= % 1)]}
  (reduce + 0 (map-indexed (fn [s mass] (* (get-in model [:A s o]) mass))
                           (rollout-state model policy n))))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.qpredOutcome"} q-predicted-outcomes
  "Project a rational rollout through A without bounding the result by one."
  [model state-mass]
  {:pre [(map? model) (vector? (:observations model)) (vector? (:A model))
         (vector? state-mass) (= (count state-mass) (count (:A model)))
         (every? exact? state-mass)
         (every? #(and (vector? %) (= (count (:observations model)) (count %))
                       (every? exact? %)) (:A model))]
   :post [(vector? %) (= (count (:observations model)) (count %))]}
  (multiply-law (:A model) state-mass (count (:observations model)) false))

(defn predicted-outcomes
  "Return mapv of DarkTower.AIF.PolicyRollout.predictedOutcome over all outcomes.
  Roll out the policy once, or project an already rolled-out state through A."
  ([model policy n]
   (predicted-outcomes model (rollout-state model policy n)))
  ([model state-mass]
   {:post [(every? (fn [mass] (and (number? mass) (<= 0 mass 1))) %)]}
   (multiply-law (:A model) state-mass (count (:observations model)) false)))

(defn- identity-transition [n]
  (mapv (fn [i] (mapv (fn [j] (if (= i j) 1 0)) (range n))) (range n)))

(defn- observe-current [A o predicted]
  ;; The no-transition identity push leaves the law unchanged. Its zero
  ;; products can still widen integer coordinates in a rational law.
  (if (and (vector? A) (distribution? predicted (count predicted)) (every? exact? predicted))
    (condition-on A o (if (some wide? predicted)
                        (mapv #(if (integer? %) (bigint %) %) predicted)
                        predicted))
    (exact-belief-update A (identity-transition (count predicted)) o predicted)))

(defn- observation-index [model received]
  (let [observations (:observations model)]
    (if (vector? observations)
    (let [value (:value received)]
      (when (and (int? value) (>= value 0) (< value (count observations)))
        value))
      nil)))

(defn- soft-update
  "SoftPerception.lean:105–113. The supplied likelihood is already
  evaluated on the message. Zero evidence gives no posterior."
  [likelihood prediction]
  (let [joint (mapv *' likelihood prediction)
        evidence (reduce +' joint)]
    (when (pos? evidence)
      (mapv #(/ % evidence) joint))))

(defn- belief-with-fuel
  [fuel model policy observations step p]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policy)
         (vector? observations) (int? step) (>= step 0)
         (or (nil? p) (vector? p))]
   :decreases fuel}
  (cond
    (zero? fuel) p
    (nil? p) nil
    :else
    (let [received (get observations step)
          predicted (if (zero? step)
                      p
                      (predicted-state (get (:B model) (policy-action policy (dec step))) p))]
      (cond
        (= :nothing (:kind received))
        (belief-with-fuel (dec fuel) model policy observations (inc step) predicted)

        (= :soft (:kind received))
        (or (model/soft-error received (count predicted))
            (belief-with-fuel (dec fuel) model policy observations (inc step)
                              (soft-update (:likelihood received) predicted)))

        (= :said (:kind received))
        (let [o (observation-index model received)]
          (if (some? o)
            (belief-with-fuel
             (dec fuel) model policy observations (inc step)
             (observe-current (:A model) o predicted))
            {:status :refused :reason :unknown-observation :value (:value received)}))

        (= :could-not-say (:kind received))
        {:status :refused :reason :could-not-say-unmodeled
         :lean "DarkTower.AIF.Received.softLikelihood_couldNotSay"}

        :else {:status :refused :reason :invalid-received :detail received}))))

(defn ^{:spec/lean "DarkTower.AIF.Trial.beliefUnderReceived"} belief-under
  "Belief after observations 0..t. :nothing retains the prediction. :soft
  uses the supplied likelihood (SoftPerception.lean:313–318). Impossible
  evidence returns nil and remains nil later, matching Option.bind."
  [model policy observations t]
  {:pre [(map? model) (vector? policy) (vector? observations)
         (int? t) (>= t 0)]
   :post [(or (nil? %) (map? %) (and (vector? %) (= 1 (reduce + 0 %))))]}
  (belief-with-fuel (inc t) model policy observations 0 (:D model)))
