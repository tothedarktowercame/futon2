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

(defn ^{:spec/lean "DarkTower.WarMachine.ExactBeliefTrajectory.predictedState"} predicted-state
  "Push a Fin n-indexed rational belief through a Fin n by Fin n transition;
  ratios represent ℚ embedded in the Lean ℝ. B-u stores each stochastic
  column by source state, so B-u[s][s-prime] = P(s-prime | s, u)."
  [B-u p]
  {:pre [(vector? B-u) (vector? p) (every? number? p)
         (distribution? p (count p))
         (= (count B-u) (count p))
         (every? #(distribution? % (count p)) B-u)]
   :post [(vector? %) (= (count p) (count %)) (= 1 (reduce + 0 %))]}
  (mapv (fn [s-prime]
          (reduce + 0 (map-indexed (fn [s mass] (* mass (get-in B-u [s s-prime]))) p)))
        (range (count p))))

(defn ^{:spec/lean "DarkTower.WarMachine.ExactBeliefTrajectory.observationProbability"}
  observation-probability
  "Return the exact rational mass of Fin |O| index O after one B push."
  [A B-u o p]
  {:pre [(vector? A) (vector? B-u) (int? o) (>= o 0)
         (vector? p) (every? number? p)]
   :post [(number? %) (<= 0 %) (<= % 1)]}
  (let [predicted (predicted-state B-u p)]
    (reduce + 0 (map-indexed (fn [s mass] (* (get-in A [s o]) mass)) predicted))))

(defn ^{:spec/lean "DarkTower.AIF.exactBeliefUpdate"} exact-belief-update
  "Return nil exactly when the observation probability is zero."
  [A B-u o p]
  {:pre [(vector? A) (vector? B-u) (int? o) (>= o 0)
         (vector? p) (every? number? p)]
   :post [(or (nil? %) (and (vector? %) (= (count p) (count %))
                            (= 1 (reduce + 0 %))))]}
  (let [predicted (predicted-state B-u p)
        evidence (reduce + 0 (map-indexed (fn [s mass] (* (get-in A [s o]) mass)) predicted))]
    (when-not (zero? evidence)
      (mapv (fn [s mass] (/ (* (get-in A [s o]) mass) evidence))
            (range (count predicted)) predicted))))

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

(defn ^{:spec/lean "DarkTower.AIF.PolicyRollout.rolloutState"} rollout-state
  "Roll a Fin T-indexed policy over exact rational B rows; positions map to
  Fin indices and ratios represent ℚ embedded in ℝ."
  [model policy n]
  {:pre [(map? model) (vector? policy) (int? n) (>= n 0)]
   :post [(vector? %) (= 1 (reduce + 0 %))]}
  (rollout-with-fuel n model policy 0 (:D model)))

(defn ^{:spec/lean "DarkTower.AIF.PolicyRollout.predictedOutcome"} predicted-outcome
  "Project an exact Fin |S| rollout through A onto Fin |O| index O."
  [model policy n o]
  {:pre [(map? model) (vector? policy) (int? n) (>= n 0)
         (int? o) (>= o 0)]
   :post [(number? %) (<= 0 %) (<= % 1)]}
  (reduce + 0 (map-indexed (fn [s mass] (* (get-in model [:A s o]) mass))
                           (rollout-state model policy n))))

(defn predicted-outcomes
  "Return mapv of DarkTower.AIF.PolicyRollout.predictedOutcome over all outcomes.
  Roll out the policy once, or project an already rolled-out state through A."
  ([model policy n]
   (predicted-outcomes model (rollout-state model policy n)))
  ([model state-mass]
   {:post [(every? (fn [mass] (and (number? mass) (<= 0 mass 1))) %)]}
   (mapv (fn [o]
           (reduce + 0 (map-indexed (fn [s mass] (* (get-in model [:A s o]) mass))
                                    state-mass)))
         (range (count (:observations model))))))

(defn- identity-transition [n]
  (mapv (fn [i] (mapv (fn [j] (if (= i j) 1 0)) (range n))) (range n)))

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
             (exact-belief-update (:A model) (identity-transition (count predicted)) o predicted))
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
