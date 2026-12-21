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

(defn- series-interval
  "ln y for exact rational y>0 by the atanh series after FUEL terms, with the
  omitted absolute tail bounded by 2|z|^(2FUEL+1)/((2FUEL+1)(1-|z|^2)),
  z=(y-1)/(y+1): replace every later denominator by 2FUEL+1 and sum the
  geometric series. Thus lo <= ln y <= hi."
  [fuel y]
  {:pre [(int? fuel) (>= fuel 0) (exact-rational? y) (pos? y)]
   :post [(map? %) (<= (:lo %) (:hi %))]}
  (let [z (/ (- y 1) (+ y 1))
        magnitude (if (neg? z) (- z) z)
        partial (* 2 (atanh-sum fuel z 0 z 0))
        exponent (inc (* 2 fuel))
        tail (/ (* 2 (reduce * 1 (vec (repeat exponent magnitude))))
                (* exponent (- 1 (* magnitude magnitude))))]
    {:lo (- partial tail) :hi (+ partial tail) :error-bound tail}))

(defn- halvings
  "Return [k m] with x = 2^k * m and 1/2 <= m < 2, or nil if FUEL runs out."
  [fuel x k]
  {:pre [(int? fuel) (>= fuel 0) (exact-rational? x) (pos? x) (int? k)]
   :decreases fuel}
  (cond
    (and (<= 1/2 x) (< x 2)) [k x]
    (zero? fuel) nil
    (>= x 2) (halvings (dec fuel) (/ x 2) (inc k))
    :else (halvings (dec fuel) (* x 2) (dec k))))

(defn- digit-count [n]
  (count (str (if (neg? n) (- n) n))))

(defn ^{:spec/lean "Real.log"} ln-interval
  "For exact rational x>0: write x = 2^k * m with 1/2 <= m < 2 (exact), so
  ln x = k ln 2 + ln m. Both ln 2 (z=1/3) and ln m (|z| <= 1/3) use the
  atanh series of series-interval, whose tail bound is stated there, so each
  converges by a factor of at least 9 per term whatever the size of x.
  Endpoints: lo = k*lo2 + lo_m, hi = k*hi2 + hi_m for k >= 0 (swapped
  factors of ln 2 for k < 0). Thus :lo <= ln x <= :hi. The rational interval
  is ℚ embedded in Lean's ℝ."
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
    (let [range-fuel (* 4 (if (ratio? x)
                                 (+ (digit-count (numerator x)) (digit-count (denominator x)))
                                 (digit-count x)))
          reduced (halvings range-fuel x 0)]
      (if (nil? reduced)
        {:status :refused :reason :range-reduction-exhausted :input x :fuel fuel}
        (let [k (first reduced)
              m (second reduced)
              ln2 (series-interval fuel 2)
              lnm (series-interval fuel m)
              lo (+ (:lo lnm) (if (neg? k) (* k (:hi ln2)) (* k (:lo ln2))))
              hi (+ (:hi lnm) (if (neg? k) (* k (:lo ln2)) (* k (:hi ln2))))]
          {:lo lo :hi hi :method :atanh-series-range-reduced :fuel fuel
           :input x :error-bound (/ (- hi lo) 2) :convergence :bounded})))))

(defn add-interval
  "Add two rational intervals."
  [a b]
  {:pre [(map? a) (map? b) (exact-rational? (:lo a)) (exact-rational? (:hi a))
         (exact-rational? (:lo b)) (exact-rational? (:hi b))]
   :post [(map? %) (<= (:lo %) (:hi %))]}
  {:lo (+ (:lo a) (:lo b)) :hi (+ (:hi a) (:hi b))})

(defn- absolute [x]
  {:pre [(exact-rational? x)]
   :post [(exact-rational? %) (>= % 0)]}
  (if (neg? x) (- x) x))

(defn- exp-reduction
  "Return [k y] with x=2^k*y and |y|<=1/2, choosing the least k, or nil
  when the structurally supplied reduction fuel is exhausted."
  [fuel x k]
  {:pre [(int? fuel) (>= fuel 0) (exact-rational? x) (int? k) (>= k 0)]
   :decreases fuel}
  (cond
    (<= (absolute x) 1/2) [k x]
    (zero? fuel) nil
    :else (exp-reduction (dec fuel) (/ x 2) (inc k))))

(defn- exp-taylor-data
  "Return the first FUEL Taylor terms and the next term y^FUEL/FUEL!."
  [fuel y term total j]
  {:pre [(int? fuel) (>= fuel 0) (exact-rational? y)
         (exact-rational? term) (exact-rational? total)
         (int? j) (>= j 0)]
   :decreases fuel}
  (if (zero? fuel)
    {:sum total :next term}
    (exp-taylor-data (dec fuel) y (/ (* term y) (inc j))
                     (+ total term) (inc j))))

(defn- square-positive-intervals [fuel interval]
  {:pre [(int? fuel) (>= fuel 0) (map? interval)
         (exact-rational? (:lo interval)) (exact-rational? (:hi interval))
         (pos? (:lo interval)) (<= (:lo interval) (:hi interval))]
   :post [(map? %) (pos? (:lo %)) (<= (:lo %) (:hi %))]
   :decreases fuel}
  (if (zero? fuel)
    interval
    (square-positive-intervals
     ;; *' promotes: an integer endpoint (2 at fuel 0) squared k times
     ;; overflows a long, and plain * throws rather than growing.
     (dec fuel) {:lo (*' (:lo interval) (:lo interval))
                 :hi (*' (:hi interval) (:hi interval))})))

(defn ^{:spec/lean "Real.exp"} exp-interval
  "For exact rational x, choose the least k>=0 with y=x/2^k and |y|<=1/2.
  With n=FUEL, S_n=sum_{j<n} y^j/j! and Taylor's remainder obeys
  |R_n| <= |y|^n/n! * exp(|y|) < 2|y|^n/n!, since exp(1/2)<2.
  Thus exp(y) lies in [S_n-r,S_n+r]. Its lower bound is clamped to 1/2:
  exp(y)>=exp(-1/2)>1/2, the latter following by inversion from
  exp(1/2)<2. Squaring this positive interval k times is monotone and
  encloses exp(x). Vector-free rational endpoints are Q embedded in R."
  [fuel x]
  {:pre [(int? fuel) (>= fuel 0) (number? x) (exact-rational? x)]
   :post [(map? %)]}
  (if (zero? x)
    {:lo 1 :hi 1 :method :taylor-range-reduced :fuel fuel :input x
     :error-bound 0 :convergence :exact}
    (let [range-fuel (* 4 (if (ratio? x)
                            (+ (digit-count (numerator x))
                               (digit-count (denominator x)))
                            (digit-count x)))
          reduced (exp-reduction range-fuel x 0)]
      (if (nil? reduced)
        {:status :refused :reason :range-reduction-exhausted
         :input x :fuel fuel}
        (let [k (first reduced)
              y (second reduced)
              data (exp-taylor-data fuel y 1 0 0)
              radius (* 2 (absolute (:next data)))
              reduced-interval {:lo (max 1/2 (- (:sum data) radius))
                                :hi (+ (:sum data) radius)}
              result (square-positive-intervals k reduced-interval)
              error-bound (/ (- (:hi result) (:lo result)) 2)]
          {:lo (:lo result) :hi (:hi result)
           :method :taylor-range-reduced :fuel fuel :input x
           :error-bound error-bound :convergence :bounded})))))

(defn ^{:spec/lean "Real.exp"} exp-of-interval
  "Use monotonicity of Real.exp to enclose exp([lo,hi]) by the lower endpoint
  of exp(lo) and upper endpoint of exp(hi); exact ratios are Q embedded in R."
  [fuel interval]
  {:pre [(int? fuel) (>= fuel 0) (map? interval)
         (number? (:lo interval)) (number? (:hi interval))
         (exact-rational? (:lo interval)) (exact-rational? (:hi interval))
         (<= (:lo interval) (:hi interval))]
   :post [(map? %)]}
  (let [lower (exp-interval fuel (:lo interval))
        upper (exp-interval fuel (:hi interval))
        lo (:lo lower)
        hi (:hi upper)]
    (cond
      (= :refused (:status lower)) lower
      (= :refused (:status upper)) upper
      :else
    {:lo lo :hi hi :method :taylor-range-reduced :fuel fuel :input interval
     :error-bound (/ (- hi lo) 2)
     :convergence (if (and (= :exact (:convergence lower))
                           (= :exact (:convergence upper)))
                    :exact :bounded)})))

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
