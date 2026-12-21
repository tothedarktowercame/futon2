(ns futon2.aif.generic.transcendental
  "Certified rational intervals for the transcendental terms of generic AIF.

  Vector position i represents Fin n value i. Inputs and interval endpoints
  are integers or ratios (ℚ), interpreted as embedded in Lean's ℝ. No
  floating-point value enters this namespace.")

(defn- exact-rational? [x]
  (or (integer? x) (ratio? x)))

(defn- atanh-sum
  [fuel z k power total]
  {:pre [(int? fuel) (>= fuel 0) (exact-rational? z) (int? k) (>= k 0)
         (exact-rational? power) (exact-rational? total)]
   :decreases fuel}
  (if (zero? fuel)
    total
    (atanh-sum (dec fuel) z (inc k) (* power z z)
               (+ total (/ power (inc (* 2 k)))))))

(defn ^{:spec/lean "Real.log"} ln-interval
  "For x>0, use ln x = 2 Σ(k≥0) z^(2k+1)/(2k+1), z=(x-1)/(x+1).
  After FUEL terms the omitted absolute tail is at most
  2|z|^(2FUEL+1)/((2FUEL+1)(1-|z|²)): replace every later denominator by
  2FUEL+1 and sum the resulting geometric series. Thus :lo ≤ ln x ≤ :hi.
  The rational interval is ℚ embedded in Lean's ℝ."
  [fuel x]
  {:pre [(int? fuel) (>= fuel 0) (exact-rational? x)]
   :post [(map? %)]
   :decreases fuel}
  (cond
    (<= x 0)
    {:status :refused :reason :log-domain :input x :fuel fuel}

    (= x 1)
    {:lo 0 :hi 0 :method :atanh-series :fuel fuel :input x
     :error-bound 0 :convergence :exact}

    :else
    (let [z (/ (- x 1) (+ x 1))
          magnitude (if (neg? z) (- z) z)
          partial (* 2 (atanh-sum fuel z 0 z 0))
          exponent (inc (* 2 fuel))
          tail (/ (* 2 (reduce * 1 (vec (repeat exponent magnitude))))
                  (* exponent (- 1 (* magnitude magnitude))))]
      {:lo (- partial tail) :hi (+ partial tail)
       :method :atanh-series :fuel fuel :input x
       :error-bound tail :convergence :bounded})))

(defn add-interval
  "Add two rational intervals."
  [a b]
  {:pre [(map? a) (map? b) (exact-rational? (:lo a)) (exact-rational? (:hi a))
         (exact-rational? (:lo b)) (exact-rational? (:hi b))]
   :post [(map? %) (<= (:lo %) (:hi %))]}
  {:lo (+ (:lo a) (:lo b)) :hi (+ (:hi a) (:hi b))})

(defn scale-interval
  "Scale a rational interval by nonnegative rational K."
  [k interval]
  {:pre [(exact-rational? k) (>= k 0) (map? interval)
         (exact-rational? (:lo interval)) (exact-rational? (:hi interval))]
   :post [(map? %) (<= (:lo %) (:hi %))]}
  {:lo (* k (:lo interval)) :hi (* k (:hi interval))})

(defn negate-interval
  "Negate a rational interval, reversing endpoints."
  [interval]
  {:pre [(map? interval) (exact-rational? (:lo interval))
         (exact-rational? (:hi interval))]
   :post [(map? %) (<= (:lo %) (:hi %))]}
  {:lo (- (:hi interval)) :hi (- (:lo interval))})

(defn ^{:spec/lean "Real.negMulLog"} neg-mul-log
  "Bound -p ln p, with the Lean convention 0 ln 0 = 0."
  [fuel p]
  {:pre [(int? fuel) (>= fuel 0) (exact-rational? p) (>= p 0) (<= p 1)]
   :post [(map? %)]}
  (if (zero? p)
    {:lo 0 :hi 0 :method :atanh-series :fuel fuel :input p
     :error-bound 0 :convergence :exact}
    (let [logged (ln-interval fuel p)
          result (negate-interval (scale-interval p logged))]
      (merge logged result {:input p :error-bound (* p (:error-bound logged))}))))

(defn- sum-entropy [fuel probabilities]
  (reduce (fn [total p] (add-interval total (neg-mul-log fuel p)))
          {:lo 0 :hi 0} probabilities))

(defn ^{:spec/lean "DarkTower.AIF.Stopping.entropy"} entropy
  "Bound entropy of a Fin n-indexed exact rational distribution."
  [fuel probabilities]
  {:pre [(int? fuel) (>= fuel 0) (vector? probabilities)
         (every? exact-rational? probabilities) (= 1 (reduce + 0 probabilities))]
   :post [(map? %) (number? (:lo %)) (number? (:hi %)) (<= (:lo %) (:hi %))]}
  (let [result (sum-entropy fuel probabilities)
        error (/ (- (:hi result) (:lo result)) 2)]
    (merge result {:method :atanh-series :fuel fuel :input probabilities
                   :error-bound error
                   :convergence (if (zero? error) :exact :bounded)})))

(defn- kl-term [fuel q c]
  (if (zero? q)
    {:lo 0 :hi 0}
    (scale-interval q (add-interval (ln-interval fuel q)
                                    (negate-interval (ln-interval fuel c))))))

(defn- kl-top? [q c]
  (reduce (fn [top? index]
            (or top? (and (pos? (get q index)) (zero? (get c index)))))
          false (vec (range (count q)))))

(defn ^{:spec/lean "DarkTower.WarMachine.PolicyHorizon.stepRisk"} kl
  "Bound KL(q||c) on Fin n-indexed rational distributions. Return EReal top
  exactly when q_i>0 and c_i=0 for some i; q_i=0 terms are omitted."
  [fuel q c]
  {:pre [(int? fuel) (>= fuel 0) (vector? q) (vector? c)
         (= (count q) (count c)) (every? exact-rational? q) (every? exact-rational? c)
         (= 1 (reduce + 0 q)) (= 1 (reduce + 0 c))]
   :post [(map? %)]}
  (if (kl-top? q c)
    {:top true :method :atanh-series :fuel fuel :input {:q q :c c}
     :error-bound 0 :convergence :exact}
    (let [indices (vec (range (count q)))
          result (reduce (fn [total index]
                           (add-interval total (kl-term fuel (get q index) (get c index))))
                         {:lo 0 :hi 0} indices)
          error (/ (- (:hi result) (:lo result)) 2)]
      (merge result {:top false :method :atanh-series :fuel fuel
                     :input {:q q :c c} :error-bound error
                     :convergence (if (zero? error) :exact :bounded)}))))

(defn interval-compare
  "Compare certified intervals without choosing a midpoint."
  [a b]
  {:pre [(map? a) (map? b) (exact-rational? (:lo a)) (exact-rational? (:hi a))
         (exact-rational? (:lo b)) (exact-rational? (:hi b))]
   :post [(keyword? %)]}
  (cond
    (< (:hi a) (:lo b)) :lt
    (> (:lo a) (:hi b)) :gt
    :else :overlap))
