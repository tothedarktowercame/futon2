(ns futon2.aif.generic.belief
  "Generic finite-state perception kernels over plain vectors.

  Mirrors predictedState and observationProbability
  (DarkTower/WarMachine/ExactBeliefTrajectory.lean:47-53), exactBeliefUpdate
  and its zero-evidence refusal (DarkTower/AIF/TermsIdentified.lean:96;
  DarkTower/AIF/Turn.lean:300-327), beliefUnder's first observation and
  policy-specific B steps (Turn.lean:275-289,379-384), and
  rolloutState/predictedOutcome
  (DarkTower/WarMachine/PolicyRollout.lean:38-46,114-116).

  The latter definitions are generic arithmetic despite their source path;
  this namespace gives them no domain-specific meaning.")

(defn predicted-state [B-u p]
  (mapv (fn [s-prime]
          (reduce + 0 (map-indexed (fn [s mass] (* mass (get-in B-u [s s-prime]))) p)))
        (range (count p))))

(defn observation-probability [A B-u o p]
  (let [predicted (predicted-state B-u p)]
    (reduce + 0 (map-indexed (fn [s mass] (* (get-in A [s o]) mass)) predicted))))

(defn exact-belief-update
  "Return nil exactly when the observation probability is zero."
  [A B-u o p]
  (let [predicted (predicted-state B-u p)
        evidence (reduce + 0 (map-indexed (fn [s mass] (* (get-in A [s o]) mass)) predicted))]
    (when-not (zero? evidence)
      (mapv (fn [s mass] (/ (* (get-in A [s o]) mass) evidence))
            (range (count predicted)) predicted))))

(defn- policy-action [policy n]
  (get policy (min n (dec (count policy)))))

(defn rollout-state [model policy n]
  (loop [step 0 p (:D model)]
    (if (= step n)
      p
      (recur (inc step)
             (predicted-state (get (:B model) (policy-action policy step)) p)))))

(defn predicted-outcome [model policy n o]
  (reduce + 0 (map-indexed (fn [s mass] (* (get-in model [:A s o]) mass))
                           (rollout-state model policy n))))

(defn- identity-transition [n]
  (mapv (fn [i] (mapv (fn [j] (if (= i j) 1 0)) (range n))) (range n)))

(defn- observation-index [model received]
  (let [value (:value received)]
    (if (and (integer? value) (<= 0 value) (< value (count (:observations model))))
      value
      (let [i (.indexOf ^java.util.List (:observations model) value)]
        (when-not (neg? i) i)))))

(defn belief-under
  "Belief after observations 0..t. :nothing retains the prediction; impossible
  evidence returns nil and remains nil later, matching Option.bind."
  [model policy observations t]
  (loop [step 0 p (:D model)]
    (if (> step t)
      p
      (if (nil? p)
        nil
        (let [received (get observations step)
              predicted (if (zero? step)
                          p
                          (predicted-state (get (:B model) (policy-action policy (dec step))) p))]
          (case (:kind received)
            :nothing (recur (inc step) predicted)
            :said (if-let [o (observation-index model received)]
                    (recur (inc step)
                           (exact-belief-update (:A model)
                                                (identity-transition (count predicted))
                                                o predicted))
                    {:status :refused :reason :unknown-observation :value (:value received)})
            :could-not-say {:status :refused :reason :could-not-say-unmodeled
                            :lean "DarkTower.AIF.Received.softLikelihood_couldNotSay"}
            {:status :refused :reason :invalid-received :detail received}))))))
