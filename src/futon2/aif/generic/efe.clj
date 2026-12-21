(ns futon2.aif.generic.efe
  "Certified categorical expected free energy over exact finite vectors.

  Vector position i represents Fin n value i; integers and ratios represent
  ℚ embedded in Lean's ℝ. Exact rollout and novelty remain rational. Only
  logarithmic risk and ambiguity widen, through generic.transcendental."
  (:require [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.transcendental :as transcendental]))

(defn- exact-result [fuel value]
  {:top false :lo value :hi value :error-bound 0
   :method :atanh-series-range-reduced :fuel fuel :convergence :exact})

(defn- bounded-result [fuel interval]
  (let [error (/ (- (:hi interval) (:lo interval)) 2)]
    {:top false :lo (:lo interval) :hi (:hi interval) :error-bound error
     :method :atanh-series-range-reduced :fuel fuel
     :convergence (if (zero? error) :exact :bounded)}))

(defn- top-result [fuel]
  {:top true :method :atanh-series-range-reduced :fuel fuel})

(defn- add-results [fuel a b]
  (if (or (:top a) (:top b))
    (top-result fuel)
    (bounded-result fuel (transcendental/add-interval a b))))

(defn ^{:spec/lean "DarkTower.WarMachine.PolicyHorizon.rowEntropy"} row-entropy
  "Bound -Σ_o A[s,o] log A[s,o] for Fin |O| row s."
  [fuel model state]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (int? state) (>= state 0)]
   :post [(map? %)]}
  (bounded-result fuel (transcendental/entropy fuel (get (:A model) state))))

(defn ^{:spec/lean "DarkTower.WarMachine.PolicyHorizon.stepAmbiguity"} step-ambiguity
  "Bound Σ_s Q(s_n|policy) rowEntropy(s), with exact rational Q."
  [fuel model policy n]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policy)
         (int? n) (>= n 0)]
   :post [(map? %)]}
  (let [q-state (belief/rollout-state model policy n)
        indices (vec (range (count q-state)))
        interval (reduce
                  (fn [total state]
                    (transcendental/add-interval
                     total
                     (transcendental/scale-interval
                      (get q-state state) (row-entropy fuel model state))))
                  {:lo 0 :hi 0} indices)]
    (bounded-result fuel interval)))

(defn- predicted-outcomes [model policy n]
  (mapv (fn [o] (belief/predicted-outcome model policy n o))
        (vec (range (count (:observations model))))))

(defn ^{:spec/lean "DarkTower.WarMachine.PolicyHorizon.stepRisk"} step-risk
  "Bound KL(Q(o_n|policy)||C); positive Q against zero C returns EReal top."
  [fuel model policy n preference]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policy)
         (int? n) (>= n 0) (vector? preference)]
   :post [(map? %)]}
  (let [result (transcendental/kl fuel (predicted-outcomes model policy n) preference)]
    (if (:top result) (top-result fuel) (bounded-result fuel result))))

(defn ^{:spec/lean "DarkTower.WarMachine.PolicyHorizon.stepTerm"} step-term
  "Add risk and ambiguity at the same rollout step n."
  [fuel model policy n preference]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policy)
         (int? n) (>= n 0) (vector? preference)]
   :post [(map? %)]}
  (add-results fuel (step-risk fuel model policy n preference)
               (step-ambiguity fuel model policy n)))

(defn ^{:spec/lean "DarkTower.WarMachine.PolicyHorizon.horizonEFE"} horizon-efe
  "Sum stepTerm at steps 1..T, reading C at PREFERENCE-OFFSET+n."
  [fuel model policy preference-offset]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policy)
         (int? preference-offset) (>= preference-offset 0)]
   :post [(map? %)]}
  (let [steps (vec (range 1 (inc (count policy))))]
    (reduce (fn [total n]
              (add-results fuel total
                           (step-term fuel model policy n
                                      (model/preference-at model (+ preference-offset n)))))
            (exact-result fuel 0) steps)))

(defn ^{:spec/lean "DarkTower.AIF.Trial.noveltyStep"} novelty-step
  "Compute exact Σ_s Q(s_n) Σ_o A[s,o]W[o,s]."
  [model policy n]
  {:pre [(map? model) (vector? policy) (int? n) (>= n 0)]
   :post [(map? %) (= (:lo %) (:hi %))]}
  (let [q-state (belief/rollout-state model policy n)
        states (vec (range (count q-state)))
        outcomes (vec (range (count (:observations model))))
        value (reduce
               (fn [total state]
                 (+ total
                    (* (get q-state state)
                       (reduce (fn [subtotal outcome]
                                 (+ subtotal (* (get-in model [:A state outcome])
                                                (get-in model [:novelty outcome state]))))
                               0 outcomes))))
               0 states)]
    (exact-result 0 value)))

(defn ^{:spec/lean "DarkTower.AIF.Trial.noveltyFrom"} novelty-from
  "Sum exact novelty over the remaining policy, from CURRENT-BELIEF."
  [model policy current-belief t]
  {:pre [(map? model) (vector? policy) (vector? current-belief)
         (int? t) (>= t 0)]
   :post [(map? %) (= (:lo %) (:hi %))]}
  (let [rest-policy (subvec policy t)
        planning-model (assoc model :D current-belief)
        steps (vec (range 1 (inc (count rest-policy))))
        value (reduce (fn [total n]
                        (+ total (:lo (novelty-step planning-model rest-policy n))))
                      0 steps)]
    (exact-result 0 value)))

(defn ^{:spec/lean "DarkTower.AIF.Trial.expectedFreeEnergy"} expected-free-energy
  "Compute G at observation step t. Nil belief gives top; t>=T gives exact
  zero; otherwise horizon EFE from the current belief minus exact novelty."
  [fuel model policy observations t]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policy)
         (vector? observations) (int? t) (>= t 0)]
   :post [(map? %)]}
  (let [current-belief (belief/belief-under model policy observations t)]
    (cond
      (nil? current-belief) (top-result fuel)
      (map? current-belief) current-belief
      (>= t (:horizon model)) (exact-result fuel 0)
      :else
      (let [rest-policy (subvec policy t)
            planning-model (assoc model :D current-belief)
            horizon (horizon-efe fuel planning-model rest-policy t)
            novelty (:lo (novelty-from model policy current-belief t))]
        (if (:top horizon)
          horizon
          (bounded-result fuel {:lo (- (:lo horizon) novelty)
                                :hi (- (:hi horizon) novelty)}))))))
