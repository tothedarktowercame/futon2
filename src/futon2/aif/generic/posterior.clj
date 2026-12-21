(ns futon2.aif.generic.posterior
  "Sound interval boxes for policy weights and posteriors over Fin-indexed policy vectors.

  Mirrors DarkTower.AIF.extendedPolicyWeight / extendedPolicyPosterior and
  Trial.policyPosterior / policyPrior (Turn.lean:189-194,451-459). For beta>0,
  F=top or G=top makes -(G/beta)-F=bot and therefore weight zero by
  EReal.exp_bot (Mathlib/Analysis/SpecialFunctions/Log/ERealExp.lean:42).
  G produced by this engine is finite below (risk+ambiguity-novelty), never
  bot. If every weight is zero, ENNReal.zero_div
  (Mathlib/Data/ENNReal/Inv.lean:343) makes every 0/0 posterior exactly zero.

  For a weight box, w_i/sum(w) increases with w_i and decreases with every
  competing w_j. Hence lo_i/(lo_i+sum other hi) and
  hi_i/(hi_i+sum other lo) enclose every defined box point; the zero-total
  point follows ENNReal.zero_div. Before exponentiation, policyPosterior
  subtracts one common exact log shift from every finite exponent: the common
  positive exp(-shift) factor cancels from numerator and denominator, while
  subtraction first cancels shared rational terms and limits denominator
  growth. Exact ratios are Q embedded in R."
  (:require [futon2.aif.generic.transcendental :as transcendental]))

(defn- exact-rational? [value]
  (or (integer? value) (ratio? value)))

(defn- exact-interval [value]
  {:pre [(number? value) (exact-rational? value) (>= value 0)]
   :post [(map? %)]}
  {:lo value :hi value :error-bound 0 :convergence :exact})

(defn- interval-result [lo hi]
  {:pre [(number? lo) (number? hi) (exact-rational? lo) (exact-rational? hi)
         (<= 0 lo hi)]
   :post [(map? %)]}
  {:lo lo :hi hi :error-bound (/ (- hi lo) 2)
   :convergence (if (= lo hi) :exact :bounded)})

(defn- refusal? [value]
  {:pre [(map? value)] :post [(boolean? %)]}
  (= :refused (:status value)))

(defn- first-refusal [values]
  {:pre [(vector? values) (every? map? values)]
   :post [(or (nil? %) (map? %))]}
  (reduce (fn [found value]
            (if (some? found) found (if (refusal? value) value nil)))
          nil values))

(defn- policy-exponent [beta f g]
  {:pre [(number? beta) (exact-rational? beta) (pos? beta)
         (map? f) (map? g)]
   :post [(map? %)]}
  (cond
    (refusal? f) f
    (refusal? g) g
    (or (= true (:top f)) (= true (:top g))) {:top true}
    :else
    (transcendental/negate-interval
     (transcendental/add-interval
      (transcendental/scale-interval (/ 1 beta) g) f))))

(defn- weight-from-exponent [fuel e-weight exponent shift]
  {:pre [(int? fuel) (>= fuel 0) (number? e-weight) (exact-rational? e-weight)
         (>= e-weight 0) (map? exponent) (number? shift) (exact-rational? shift)]
   :post [(map? %)]}
  (cond
    (zero? e-weight) (exact-interval 0)
    (= true (:top exponent)) (exact-interval 0)
    :else
    (let [shifted {:lo (- (:lo exponent) shift)
                   :hi (- (:hi exponent) shift)}
          exponential (transcendental/exp-of-interval fuel shifted)]
      (if (refusal? exponential)
        exponential
        (let [weighted (transcendental/scale-interval e-weight exponential)]
          (interval-result (:lo weighted) (:hi weighted)))))))

(defn ^{:spec/lean "DarkTower.AIF.extendedPolicyWeight"} policy-weight
  "Enclose E*pi exp(-(G/beta)-F) for one Fin-indexed policy. Top F or G and
  zero habit weight each give the exact zero ENNReal weight."
  [fuel e-weight beta f g]
  {:pre [(int? fuel) (>= fuel 0) (number? e-weight) (exact-rational? e-weight)
         (>= e-weight 0) (number? beta) (exact-rational? beta) (pos? beta)
         (map? f) (map? g)]
   :post [(map? %)]}
  (cond
    (refusal? f) f
    (refusal? g) g
    (zero? e-weight) (exact-interval 0)
    (or (= true (:top f)) (= true (:top g))) (exact-interval 0)
    :else (weight-from-exponent fuel e-weight (policy-exponent beta f g) 0)))

(defn- other-sum [weights index endpoint]
  {:pre [(vector? weights) (int? index) (>= index 0) (< index (count weights))
         (keyword? endpoint)]
   :post [(number? %)]}
  (reduce (fn [total j]
            (if (= index j) total (+ total (get (get weights j) endpoint))))
          0 (vec (range (count weights)))))

(defn- normalize-one [weights index]
  {:pre [(vector? weights) (int? index) (>= index 0) (< index (count weights))]
   :post [(map? %)]}
  (let [weight (get weights index)]
    (if (zero? (:hi weight))
      (exact-interval 0)
      (let [lo-denominator (+ (:lo weight) (other-sum weights index :hi))
            hi-denominator (+ (:hi weight) (other-sum weights index :lo))
            lo (if (zero? lo-denominator) 0 (/ (:lo weight) lo-denominator))
            hi (/ (:hi weight) hi-denominator)]
        (interval-result lo hi)))))

(defn- declared-reduction-present? [fs]
  {:pre [(vector? fs) (every? map? fs)] :post [(boolean? %)]}
  (reduce (fn [found f]
            (or found (= :declared-reduction (:provenance f))))
          false fs))

(defn- first-finite-shift [e-weights exponents]
  {:pre [(vector? e-weights) (vector? exponents)
         (= (count e-weights) (count exponents))]
   :post [(or (nil? %) (and (number? %) (exact-rational? %)))]}
  (reduce (fn [shift index]
            (if (some? shift)
              shift
              (let [e-weight (get e-weights index)
                    exponent (get exponents index)]
                (if (and (pos? e-weight) (not (= true (:top exponent))))
                  (:lo exponent)
                  nil))))
          nil (vec (range (count exponents)))))

(defn- posterior-from-exponents [fuel model fs exponents metadata]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? fs)
         (vector? exponents) (= (count fs) (count exponents)) (map? metadata)]
   :post [(map? %)]}
  (let [e-weights (get-in model [:E :weights])
        shift-option (first-finite-shift e-weights exponents)
        shift (if (some? shift-option) shift-option 0)
        weights (mapv (fn [e exponent]
                        (weight-from-exponent fuel e exponent shift))
                      e-weights exponents)
        weight-refusal (first-refusal weights)]
    (if (some? weight-refusal)
      weight-refusal
      (let [all-zero (every? (fn [weight] (zero? (:hi weight))) weights)
            posterior (if all-zero
                        (mapv (fn [_] (exact-interval 0)) weights)
                        (mapv (fn [index] (normalize-one weights index))
                              (vec (range (count weights)))))
            result (merge {:posterior posterior :weights weights :exponents exponents
                           :method :sound-box-normalization
                           :fuel fuel :common-log-shift shift
                           :all-weights-zero all-zero}
                          metadata)]
        (if (declared-reduction-present? fs)
          (assoc result :provenance :declared-reduction
                 :lean-correspondence :none)
          result)))))

(defn ^{:spec/lean "DarkTower.AIF.extendedPolicyPosterior"} policy-posterior
  "Enclose the posterior in canonical model E order without ordering or
  selecting policies. Vector position i represents policy Fin n value i."
  [fuel model beta fs gs]
  {:pre [(int? fuel) (>= fuel 0) (map? model)
         (number? beta) (exact-rational? beta) (pos? beta)
         (vector? fs) (vector? gs) (= (count fs) (count gs))
         (= (count fs) (count (get-in model [:E :weights])))
         (every? map? fs) (every? map? gs)]
   :post [(map? %)]}
  (let [refusal (first-refusal (into fs gs))]
    (if (some? refusal)
      refusal
      (posterior-from-exponents
       fuel model fs (mapv (fn [f g] (policy-exponent beta f g)) fs gs)
       {:beta beta}))))

(defn- bracket-policy-exponent [gamma f g]
  {:pre [(map? gamma) (map? f) (map? g)] :post [(map? %)]}
  (cond
    (refusal? f) f
    (refusal? g) g
    (or (= true (:top f)) (= true (:top g))) {:top true}
    :else
    (transcendental/negate-interval
     (transcendental/add-interval
      (transcendental/signed-product gamma g) f))))

(defn ^{:spec/lean "DarkTower.AIF.Trial.policyPosterior"}
  policy-posterior-over-bracket
  "Enclose policyPosterior for every beta in [a,b]. Policy precision gamma
  ranges over [1/b,1/a]; four-corner multiplication encloses gamma*G even
  when G crosses zero. Each resulting weight box therefore contains every
  beta-specific weight, and monotone box normalization encloses every
  posterior point. Vector positions represent Fin n policies; ratios are Q
  embedded in R."
  [fuel model bracket fs gs]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? bracket)
         (= 2 (count bracket)) (every? exact-rational? bracket)
         (pos? (first bracket)) (<= (first bracket) (second bracket))
         (vector? fs) (vector? gs) (= (count fs) (count gs))
         (= (count fs) (count (get-in model [:E :weights])))
         (every? map? fs) (every? map? gs)]
   :post [(map? %)]}
  (let [refusal (first-refusal (into fs gs))]
    (if (some? refusal)
      refusal
      (let [a (first bracket)
            b (second bracket)
            gamma {:lo (/ 1 b) :hi (/ 1 a)}
            exponents (mapv (fn [f g] (bracket-policy-exponent gamma f g)) fs gs)]
        (posterior-from-exponents fuel model fs exponents
                                  {:beta-bracket bracket})))))

(defn ^{:spec/lean "DarkTower.AIF.Trial.policyPrior"} policy-prior
  "Enclose pi_0 by calling policyPosterior with exact zero F for every Fin n
  policy; only E, G and beta affect the result."
  [fuel model beta gs]
  {:pre [(int? fuel) (>= fuel 0) (map? model)
         (number? beta) (exact-rational? beta) (pos? beta)
         (vector? gs) (= (count gs) (count (get-in model [:E :weights])))
         (every? map? gs)]
   :post [(map? %)]}
  (policy-posterior fuel model beta
                    (mapv (fn [_] {:top false :lo 0 :hi 0}) gs) gs))
