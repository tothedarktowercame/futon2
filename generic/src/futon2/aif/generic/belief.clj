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

(defn- numeric? [x]
  {:pre []}
  (number? x))

(defn- nonnegative-entries? [xs i]
  {:pre [(vector? xs) (integer? i) (<= 0 i (count xs))]
   :decreases (-' (count xs) i)}
  (if (= i (count xs))
    true
    (let [value (get xs i)]
      (if (and (number? value) (>= value 0))
        (recur xs (inc' i))
        false))))

(defn ^:no-doc distribution? [xs n]
  {:pre [(integer? n) (>= n 0)]}
  (and (vector? xs) (= n (count xs))
       (nonnegative-entries? xs 0)
       (= 1 (reduce +' 0 xs))))

(defn- exact? [x]
  {:pre []}
  (or (integer? x) (ratio? x)))

(defn- wide? [x]
  {:pre [(number? x)]}
  (or (ratio? x) (instance? clojure.lang.BigInt x) (instance? java.math.BigInteger x)))

(defn- dot-exact [law values i total]
  {:pre [(vector? law) (vector? values) (= (count law) (count values))
         (integer? i) (<= 0 i (count law)) (number? total)]
   :decreases (-' (count law) i)}
  (if (= i (count law))
    total
    (let [mass (get law i)
          x (get values i)]
      (recur law values (inc' i)
             (if (or (zero? mass) (zero? x)) total (+' total (*' mass x)))))))

(defn weighted-sum
  "Exact dot product. Keep the original arithmetic for unsupported
   number types or malformed inputs, including bad zero-mass entries."
  [law values]
  {:pre [(seqable? law)]}
  (if (and (vector? law) (vector? values) (= (count law) (count values))
           (every? exact? law) (every? exact? values))
    (let [sum (dot-exact law values 0 0)]
      (if (and (integer? sum) (or (some wide? law) (some wide? values)))
        (bigint sum)
        sum))
    (reduce + 0 (map-indexed (fn [i mass] (* mass (get values i))) law))))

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
  "The uncached A[s,o] W[o,s] sums."
  [model w]
  {:pre [(map? model) (vector? (:states model)) (vector? (:observations model))
         (vector? (:A model)) (vector? w)]}
  (compute-novelty-rows model w))

(defn- sparse-row [row j entries wide]
  {:pre [(vector? row) (integer? j) (<= 0 j (count row)) (vector? entries)
         (vector? wide) (= (count row) (count wide))]
   :decreases (-' (count row) j)}
  (if (= j (count row))
    [entries wide]
    (let [value (get row j)]
      (recur row (inc' j)
             (if (zero? value) entries (conj entries [j value]))
             (if (wide? value) (assoc wide j true) wide)))))

(defn- sparse-from [matrix i rows wide]
  {:pre [(vector? matrix) (integer? i) (<= 0 i (count matrix))
         (vector? rows) (= i (count rows)) (vector? wide)]
   :decreases (-' (count matrix) i)}
  (if (= i (count matrix))
    {:rows rows :wide wide :width (count wide)}
    (let [row (sparse-row (get matrix i) 0 [] wide)]
      (recur matrix (inc' i) (conj rows (get row 0)) (get row 1)))))

(defn ^:no-doc sparse-rows [matrix width]
  {:pre [(vector? matrix) (integer? width) (>= width 0)
         (exact-rows? matrix width 0)]}
  (sparse-from matrix 0 [] (vec (repeat width false))))

(defn ^:no-doc prepare [matrix width]
  {:pre [(vector? matrix) (integer? width) (>= width 0)]}
  (when (exact-rows? matrix width 0)
    (sparse-rows matrix width)))

(defn- dense-column [matrix p j i total]
  {:pre [(vector? matrix) (vector? p) (integer? j) (>= j 0)
         (integer? i) (<= 0 i (count p)) (number? total)]
   :decreases (-' (count p) i)}
  (if (= i (count p))
    total
    (recur matrix p j (inc' i) (+' total (*' (get p i) (get-in matrix [i j]))))))

(defn- dense-product [matrix p width j totals]
  {:pre [(vector? matrix) (vector? p) (integer? width) (>= width 0)
         (integer? j) (<= 0 j width) (vector? totals)]
   :decreases (-' width j)}
  (if (= j width)
    totals
    (recur matrix p width (inc' j) (conj totals (dense-column matrix p j 0 0)))))

(defn- scatter [entries mass i totals]
  {:pre [(vector? entries) (number? mass) (integer? i) (<= 0 i (count entries))
         (vector? totals)]
   :decreases (-' (count entries) i)}
  (if (= i (count entries))
    totals
    (let [entry (get entries i)
          j (get entry 0)]
      (recur entries mass (inc' i)
             (assoc totals j (+' (get totals j) (*' mass (get entry 1))))))))

(defn- sum-rows [rows p i totals]
  {:pre [(vector? rows) (vector? p) (= (count rows) (count p))
         (integer? i) (<= 0 i (count p)) (vector? totals)]
   :decreases (-' (count p) i)}
  (if (= i (count p))
    totals
    (let [mass (get p i)]
      (recur rows p (inc' i)
             (if (zero? mass) totals (scatter (get rows i) mass 0 totals))))))

;; Skipped zero products can still widen an integer to BigInt. Preserve
;; that printed form for the entire law or just the affected columns.
(defn- widen [totals wide whole? j result]
  {:pre [(vector? totals) (vector? wide) (= (count totals) (count wide))
         (boolean? whole?) (integer? j) (<= 0 j (count totals)) (vector? result)]
   :decreases (-' (count totals) j)}
  (if (= j (count totals))
    result
    (let [x (get totals j)]
      (recur totals wide whole? (inc' j)
             (conj result (if (and (integer? x) (or whole? (get wide j))) (bigint x) x))))))

(defn ^:no-doc multiply-law
  "One product for both paths. A prepared value is the output of prepare
   on this matrix and width. A non-exact input retains the dense fallback."
  [matrix p width prepared]
  {:pre [(vector? matrix) (vector? p) (integer? width) (>= width 0)
         (or (nil? prepared) (and (map? prepared) (= width (:width prepared))
                                   (vector? (:rows prepared)) (vector? (:wide prepared))))]}
  (if (and prepared (= (count p) (count matrix)) (every? exact? p))
    (widen (sum-rows (:rows prepared) p 0 (vec (repeat width 0)))
           (:wide prepared) (boolean (some wide? p)) 0 [])
    (dense-product matrix p width 0 [])))

(defn- distribution-rows? [matrix width i]
  {:pre [(vector? matrix) (integer? width) (>= width 0) (integer? i) (<= 0 i (count matrix))]
   :decreases (-' (count matrix) i)}
  (if (= i (count matrix))
    true
    (and (distribution? (get matrix i) width)
         (recur matrix width (inc' i)))))

(defn ^:no-doc stochastic? [B-u]
  {:pre [(vector? B-u)]}
  (distribution-rows? B-u (count B-u) 0))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.qpredState"} q-predicted-state
  "A rational product. Residuals need not sum to one."
  ([B-u p]
   {:pre [(vector? B-u) (vector? p) (= (count B-u) (count p))
          (every? exact? p) (exact-rows? B-u (count p) 0)]}
   (multiply-law B-u p (count p) (prepare B-u (count p))))
  ([B-u p prepared]
   {:pre [(vector? B-u) (vector? p) (= (count B-u) (count p))
          (every? exact? p) (map? prepared) (= (count p) (:width prepared))]
    :post [(vector? %) (= (count p) (count %))]}
   (multiply-law B-u p (count p) prepared)))

(defn ^{:spec/lean "DarkTower.WarMachine.ExactBeliefTrajectory.predictedState"} predicted-state
  "Push a belief through a stochastic matrix indexed by source state."
  ([B-u p]
   {:pre [(vector? B-u) (vector? p) (distribution? p (count p))
          (= (count B-u) (count p)) (stochastic? B-u)]}
   (multiply-law B-u p (count p) (prepare B-u (count p))))
  ([B-u p prepared]
   {:pre [(vector? B-u) (vector? p) (distribution? p (count p))
          (= (count B-u) (count p)) (or (nil? prepared) (map? prepared))]
    :post [(vector? %) (= (count p) (count %)) (= 1 (reduce +' 0 %))]}
   (multiply-law B-u p (count p) prepared)))

(defn ^{:spec/lean "DarkTower.WarMachine.ExactBeliefTrajectory.observationProbability"}
  observation-probability
  "Return the exact rational mass of Fin |O| index O after one B push."
  [A B-u o p]
  {:pre [(vector? A) (vector? B-u) (int? o) (>= o 0)
         (vector? p) (every? numeric? p)]
   :post [(number? %) (<= 0 %) (<= % 1)]}
  (dense-column A (predicted-state B-u p) o 0 0))

(defn- conditioned [A o predicted evidence s result]
  {:pre [(vector? A) (integer? o) (>= o 0) (vector? predicted)
         (number? evidence) (not (zero? evidence))
         (integer? s) (<= 0 s (count predicted)) (vector? result)]
   :decreases (-' (count predicted) s)}
  (if (= s (count predicted))
    result
    (recur A o predicted evidence (inc' s)
           (conj result (/ (*' (get-in A [s o]) (get predicted s)) evidence)))))

(defn- condition-on [A o predicted]
  {:pre [(vector? A) (integer? o) (>= o 0) (vector? predicted)]}
  (let [evidence (dense-column A predicted o 0 0)]
    (when-not (zero? evidence)
      (conditioned A o predicted evidence 0 []))))

(defn ^{:spec/lean "DarkTower.AIF.exactBeliefUpdate"} exact-belief-update
  "Return nil exactly when the observation probability is zero."
  [A B-u o p]
  {:pre [(vector? A) (vector? B-u) (int? o) (>= o 0)
         (vector? p) (every? numeric? p)]
   :post [(or (nil? %) (and (vector? %) (= (count p) (count %))
                            (= 1 (reduce +' 0 %))))]}
  (condition-on A o (predicted-state B-u p)))

(defn ^:no-doc policy-action [policy n]
  {:pre [(vector? policy) (integer? n) (>= n 0)]}
  (get policy (min n (dec' (count policy)))))

(defn ^:no-doc valid-prefix? [policy size n i]
  {:pre [(vector? policy) (integer? size) (>= size 0)
         (integer? n) (integer? i) (<= 0 i n (count policy))]
   :decreases (-' n i)}
  (if (= i n)
    true
    (let [move (get policy i)]
      (and (int? move) (<= 0 move) (< move size)
           (recur policy size n (inc' i))))))

(defn ^:no-doc prefix-step
  "One push for a prefix, with an optional prepared matrix."
  ([matrix p rational?]
   {:pre [(vector? matrix) (vector? p) (boolean? rational?)]}
   (if rational? (q-predicted-state matrix p) (predicted-state matrix p)))
  ([matrix p rational? prepared]
   {:pre [(vector? matrix) (vector? p) (boolean? rational?)
          (or (nil? prepared) (map? prepared))]}
   (if rational? (q-predicted-state matrix p prepared) (predicted-state matrix p prepared))))

(defn- rollout-with-fuel [fuel model policy step p rational?]
  {:pre [(integer? fuel) (>= fuel 0) (map? model) (vector? policy)
         (integer? step) (>= step 0) (vector? p) (every? numeric? p) (boolean? rational?)]
   :decreases fuel}
  (if (zero? fuel)
    p
    (recur (dec' fuel) model policy (inc' step)
           (prefix-step (get (:B model) (policy-action policy step)) p rational?) rational?)))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.qpredState"} q-rollout-state
  "Evaluate a prefix of the remaining policy from the recorded belief."
  [model policy n]
  {:pre [(map? model) (vector? (:D model)) (vector? (:B model))
         (vector? policy) (int? n) (<= 0 n (count policy))
         (valid-prefix? policy (count (:B model)) n 0)]
   :post [(vector? %) (= (count (:D model)) (count %))]}
  (rollout-with-fuel n model policy 0 (:D model) true))

(defn ^{:spec/lean "DarkTower.AIF.PolicyRollout.rolloutState"} rollout-state
  "Roll a Fin T-indexed policy over exact rational B rows."
  [model policy n]
  {:pre [(map? model) (vector? policy) (int? n) (>= n 0)]
   :post [(vector? %) (= 1 (reduce +' 0 %))]}
  (rollout-with-fuel n model policy 0 (:D model) false))

(defn ^{:spec/lean "DarkTower.AIF.PolicyRollout.predictedOutcome"} predicted-outcome
  "Project an exact Fin |S| rollout through A onto Fin |O| index O."
  [model policy n o]
  {:pre [(map? model) (vector? policy) (int? n) (>= n 0) (int? o) (>= o 0)]
   :post [(number? %) (<= 0 %) (<= % 1)]}
  (dense-column (:A model) (rollout-state model policy n) o 0 0))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.qpredOutcome"} q-predicted-outcomes
  "Project a rational rollout through A without bounding the result by one."
  ([model state-mass]
   {:pre [(map? model) (vector? (:observations model)) (vector? (:A model))
          (vector? state-mass) (= (count state-mass) (count (:A model)))
          (every? exact? state-mass) (exact-rows? (:A model) (count (:observations model)) 0)]}
   (q-predicted-outcomes model state-mass (prepare (:A model) (count (:observations model)))))
  ([model state-mass prepared]
   {:pre [(map? model) (vector? (:observations model)) (vector? (:A model))
          (vector? state-mass) (= (count state-mass) (count (:A model)))
          (every? exact? state-mass) (map? prepared)]
    :post [(vector? %) (= (count (:observations model)) (count %))]}
   (multiply-law (:A model) state-mass (count (:observations model)) prepared)))

(defn- probability? [x]
  {:pre [(number? x)]}
  (<= 0 x 1))

(defn ^:no-doc project [model state-mass prepared]
  {:pre [(map? model) (vector? (:A model)) (vector? (:observations model)) (vector? state-mass)]
   :post [(every? probability? %)]}
  (multiply-law (:A model) state-mass (count (:observations model)) prepared))

(defn predicted-outcomes
  "Project an already rolled-out law or a policy prefix through A."
  ([model policy n]
   {:pre [(map? model) (vector? policy) (int? n) (>= n 0)]}
   (predicted-outcomes model (rollout-state model policy n)))
  ([model state-mass]
   {:pre [(map? model) (vector? (:A model)) (vector? (:observations model)) (vector? state-mass)]}
   (project model state-mass (prepare (:A model) (count (:observations model))))))

(defn- observe-current [A o predicted]
  {:pre [(vector? A) (integer? o) (>= o 0) (vector? predicted)
         (distribution? predicted (count predicted))]}
  (condition-on A o (widen predicted (vec (repeat (count predicted) false))
                           (boolean (some wide? predicted)) 0 [])))

(defn- observation-index [model received]
  {:pre [(map? model)]}
  (let [observations (:observations model)]
    (if (vector? observations)
      (let [value (:value received)]
        (when (and (int? value) (>= value 0) (< value (count observations)))
          value))
      nil)))

(defn- product-cell [a b]
  {:pre [(number? a) (number? b)]}
  (*' a b))

(defn- normalize [joint evidence i result]
  {:pre [(vector? joint) (number? evidence) (pos? evidence)
         (integer? i) (<= 0 i (count joint)) (vector? result)]
   :decreases (-' (count joint) i)}
  (if (= i (count joint))
    result
    (recur joint evidence (inc' i) (conj result (/ (get joint i) evidence)))))

(defn- soft-update
  "SoftPerception.lean:105–113. The supplied likelihood is already
  evaluated on the message. Zero evidence gives no posterior."
  [likelihood prediction]
  {:pre [(vector? likelihood) (vector? prediction) (= (count likelihood) (count prediction))]}
  (let [joint (mapv product-cell likelihood prediction)
        evidence (reduce +' 0 joint)]
    (when (pos? evidence)
      (normalize joint evidence 0 []))))

(defn- belief-with-fuel
  [fuel model policy observations step p]
  {:pre [(integer? fuel) (>= fuel 0) (map? model) (vector? policy)
         (vector? observations) (integer? step) (>= step 0)
         (or (nil? p) (vector? p))]
   :decreases fuel}
  (cond
    (zero? fuel) p
    (nil? p) nil
    :else
    (let [received (get observations step)
          predicted (if (zero? step)
                      p
                      (prefix-step (get (:B model) (policy-action policy (dec' step))) p false))]
      (cond
        (= :nothing (:kind received))
        (recur (dec' fuel) model policy observations (inc' step) predicted)

        (= :soft (:kind received))
        (let [error (model/soft-error received (count predicted))]
          (if error error
              (recur (dec' fuel) model policy observations (inc' step)
                              (soft-update (:likelihood received) predicted))))

        (= :said (:kind received))
        (let [o (observation-index model received)]
          (if (some? o)
            (recur
             (dec' fuel) model policy observations (inc' step)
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
   :post [(or (nil? %) (map? %) (and (vector? %) (= 1 (reduce +' 0 %))))]}
  (belief-with-fuel (inc' t) model policy observations 0 (:D model)))
