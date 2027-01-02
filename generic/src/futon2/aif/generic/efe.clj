(ns futon2.aif.generic.efe
  "Certified categorical expected free energy over exact finite vectors.

  Vector position i represents Fin n value i; integers and ratios represent
  ℚ embedded in Lean's ℝ. Exact rollout and novelty remain rational. Only
  logarithmic risk and ambiguity widen, through generic.transcendental."
  (:require [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.belief-reuse :as reuse]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.transcendental :as transcendental]))

(defn- exact-result [fuel value]
  {:top false :lo value :hi value :error-bound 0
   :method :atanh-series-range-reduced :fuel fuel :convergence :exact})

(defn- bounded-result [fuel interval]
  {:pre [(int? fuel) (>= fuel 0) (map? interval)]}
  (let [lo (:lo interval)
        hi (:hi interval)]
    (if (number? lo)
      (if (number? hi)
        (let [error (/ (-' hi lo) 2)]
          {:top false :lo lo :hi hi :error-bound error
           :method :atanh-series-range-reduced :fuel fuel
           :convergence (if (zero? error) :exact :bounded)})
        (throw (ex-info "Interval endpoints must be numeric"
                        {:reason :invalid-interval :value interval})))
      (throw (ex-info "Interval endpoints must be numeric"
                      {:reason :invalid-interval :value interval})))))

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

(defn- last-row-index [rows start i]
  {:pre [(vector? rows) (integer? start) (integer? i) (<= 0 start i) (< i (count rows))]
   :decreases (-' i start)}
  (if (= (get rows start) (get rows i))
    i
    (recur rows start (dec' i))))

(defn- row-entropies [fuel model]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? (:A model))
         (every? vector? (:A model)) (vector? (:D model))
         (<= (count (:D model)) (count (:A model)))]}
  ;; The old index retained the last equal A row, including its number classes.
  (let [rows (:A model)
        n (count (:D model))
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i by-index {} result []]
      (if (= i n)
        result
        (let [index (last-row-index rows i (dec' (count rows)))
              value (if (contains? by-index index)
                      (get by-index index)
                      (row-entropy fuel model index))]
          (recur (inc' i) (assoc by-index index value) (conj result value)))))))

(defn ^:no-doc ambiguity-with-rows [fuel q-state rows]
  {:pre [(int? fuel) (>= fuel 0) (vector? q-state) (vector? rows)
         (= (count q-state) (count rows))]}
  (let [interval (reduce
                  (fn [total state]
                    (transcendental/add-interval
                     total
                     (transcendental/scale-interval
                      (get q-state state) (get rows state))))
                  {:lo 0 :hi 0} (range (count q-state)))]
    (bounded-result fuel interval)))

(defn ^{:spec/lean "DarkTower.WarMachine.PolicyHorizon.stepAmbiguity"} step-ambiguity
  "Bound Σ_s Q(s_n|policy) rowEntropy(s), with exact rational Q."
  [fuel model policy n]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policy)
         (int? n) (>= n 0)]
   :post [(map? %)]}
  (ambiguity-with-rows fuel (reuse/rollout-state model policy n) (row-entropies fuel model)))

(defn- ambiguity-sum [fuel model policy rows]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policy)
         (or (empty? policy) (vector? rows))]}
  (let [k 1]
    ^{:decreases (-' (inc' (count policy)) k)}
    (loop [k k total {:lo 0 :hi 0}]
      (if (> k (count policy))
        total
        (let [part (ambiguity-with-rows fuel (reuse/rollout-state model policy k) rows)]
          (recur (inc' k) {:lo (+' (:lo total) (:lo part))
                           :hi (+' (:hi total) (:hi part))}))))))

(defn- ambiguity-totals [fuel model policies beliefs t rows]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policies)
         (or (nil? beliefs) (vector? beliefs)) (integer? t) (>= t 0) (or (nil? rows) (vector? rows))]}
  (let [i 0]
    ^{:decreases (-' (count policies) i)}
    (loop [i i result []]
      (if (= i (count policies))
        result
        (let [current (get beliefs i)
              value (when (some? current)
                      (ambiguity-sum fuel (assoc model :D current)
                                     (model/policy-suffix (get policies i) t) rows))]
          (recur (inc' i) (conj result value)))))))

(defn horizon-ambiguities
  "Engine ambiguity sums for the record producer, in policy order. A ruled-out
  policy has no interval. Entropy of A is independent of each policy's D."
  [fuel model policies beliefs t]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policies)
         (or (nil? beliefs) (vector? beliefs)) (integer? t) (>= t 0)]}
  (reuse/with-rollouts model false
    (fn []
      (let [indices (range (count policies))
            rows (when (some #(and (some? (get beliefs %)) (< t (count (get policies %)))) indices)
                   (row-entropies fuel model))]
        (ambiguity-totals fuel model policies beliefs t rows)))))

(defn ^{:spec/lean "DarkTower.WarMachine.PolicyHorizon.stepRisk"} step-risk
  "Bound KL(Q(o_n|policy)||C); positive Q against zero C returns EReal top."
  [fuel model policy n preference]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policy)
         (int? n) (>= n 0) (vector? preference)]
   :post [(map? %)]}
  (let [result (transcendental/kl fuel (reuse/predicted-outcomes model policy n) preference)]
    (if (:top result) (top-result fuel) (bounded-result fuel result))))

(defn ^{:spec/lean "DarkTower.WarMachine.PolicyHorizon.stepTerm"} step-term
  "Add risk and ambiguity at the same rollout step n."
  [fuel model policy n preference]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policy)
         (int? n) (>= n 0) (vector? preference)]
   :post [(map? %)]}
  (reuse/with-rollouts model false
    (fn []
      (add-results fuel (step-risk fuel model policy n preference)
                   (step-ambiguity fuel model policy n)))))

(defn- horizon-efe-with-rows [fuel model policy preference-offset rows]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policy)
         (int? preference-offset) (>= preference-offset 0)
         (or (empty? policy) (vector? rows))]}
  (let [n 1]
    ^{:decreases (-' (inc' (count policy)) n)}
    (loop [n n total (exact-result fuel 0)]
      (if (> n (count policy))
        total
        (let [risk (step-risk fuel model policy n
                              (model/preference-at model (+' preference-offset n)))
              ambiguity (ambiguity-with-rows fuel (reuse/rollout-state model policy n) rows)]
          (recur (inc' n) (add-results fuel total (add-results fuel risk ambiguity))))))))

(defn ^{:spec/lean "DarkTower.WarMachine.PolicyHorizon.horizonEFE"} horizon-efe
  "Sum stepTerm at steps 1..T, reading C at PREFERENCE-OFFSET+n."
  [fuel model policy preference-offset]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policy)
         (int? preference-offset) (>= preference-offset 0)]
   :post [(map? %)]}
  (reuse/with-rollouts model false
    (fn []
      (horizon-efe-with-rows fuel model policy preference-offset
                             (when (seq policy) (row-entropies fuel model))))))

(defn ^{:spec/lean "DarkTower.AIF.Trial.noveltyStep"} novelty-step
  "Compute exact Σ_s Q(s_n) Σ_o A[s,o]W[o,s]."
  [model policy n]
  {:pre [(map? model) (vector? policy) (int? n) (>= n 0)]
   :post [(map? %) (= (:lo %) (:hi %))]}
  (let [q-state (reuse/rollout-state model policy n)
        rows (reuse/novelty-rows model (:novelty model))]
    (exact-result 0 (belief/weighted-sum q-state rows))))

(defn ^{:spec/lean "DarkTower.AIF.Trial.noveltyFrom"} novelty-from
  "Sum exact novelty over the remaining policy, from CURRENT-BELIEF."
  [model policy current-belief t]
  {:pre [(map? model) (vector? policy) (vector? current-belief)
         (int? t) (>= t 0)]
   :post [(map? %) (= (:lo %) (:hi %))]}
  (reuse/with-rollouts model false
    (fn []
      (let [rest-policy (model/policy-suffix policy t)
            planning-model (assoc model :D current-belief)
            steps (vec (range 1 (inc' (count rest-policy))))
            value (reduce (fn [total n]
                            (+' total (:lo (novelty-step planning-model rest-policy n))))
                          0 steps)]
        (exact-result 0 value)))))

(defn- policy-efe [fuel model policy current-belief t rows]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policy)
         (or (nil? current-belief) (map? current-belief) (vector? current-belief))
         (int? t) (>= t 0) (or (nil? rows) (vector? rows))]}
  (cond
    (nil? current-belief) (top-result fuel)
    (map? current-belief) current-belief
    (>= t (:horizon model)) (exact-result fuel 0)
    :else
    (let [rest-policy (model/policy-suffix policy t)
          planning-model (assoc model :D current-belief)
          horizon (horizon-efe-with-rows fuel planning-model rest-policy t
                                         (or rows (when (seq rest-policy) (row-entropies fuel model))))
          novelty (:lo (novelty-from model policy current-belief t))]
      (if (:top horizon)
        horizon
        (bounded-result fuel {:lo (-' (:lo horizon) novelty)
                              :hi (-' (:hi horizon) novelty)})))))

(defn ^{:spec/lean "DarkTower.AIF.Trial.expectedFreeEnergy"} expected-free-energy
  "Compute G at observation step t. Nil belief gives top; t>=T gives exact
  zero; otherwise horizon EFE from the current belief minus exact novelty."
  [fuel model policy observations t]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policy)
         (vector? observations) (int? t) (>= t 0)]
   :post [(map? %)]}
  (reuse/with-rollouts model false
    (fn []
      (policy-efe fuel model policy (belief/belief-under model policy observations t) t nil))))

(defn- policy-scores [fuel model policies beliefs t rows]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policies) (vector? beliefs)
         (= (count policies) (count beliefs)) (int? t) (>= t 0)
         (or (nil? rows) (vector? rows))]}
  (let [i 0]
    ^{:decreases (-' (count policies) i)}
    (loop [i i result []]
      (if (= i (count policies))
        result
        (let [score (policy-efe fuel model (get policies i) (get beliefs i) t rows)]
          (recur (inc' i) (conj result score)))))))

(defn expected-free-energies
  "Compute G for a step's policies, sharing entropy and equal rollout prefixes.
  Every policy retains its own conditional belief and score."
  [fuel model policies observations t]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (sequential? policies)
         (vector? observations) (int? t) (>= t 0)]}
  (reuse/with-rollouts model false
    (fn []
      (let [policies (vec policies)
            i 0
            beliefs ^{:decreases (-' (count policies) i)}
            (loop [i i result []]
              (if (= i (count policies))
                result
                (recur (inc' i) (conj result (belief/belief-under model (get policies i) observations t)))))
            rows (when (and (< t (:horizon model)) (some vector? beliefs))
                   (row-entropies fuel model))]
        (policy-scores fuel model policies beliefs t rows)))))
