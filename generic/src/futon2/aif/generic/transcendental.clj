(ns futon2.aif.generic.transcendental
  "Sound rational interval enclosures of the transcendental terms of generic AIF.

  Vector position i represents Fin n value i. Inputs and interval endpoints
  are integers or ratios (ℚ), interpreted as embedded in Lean's ℝ. No
  floating-point value enters this namespace.")

(defn- exact-rational? [x]
  (or (integer? x) (ratio? x)))

(defn- power-of-two [exponent]
  {:pre [(int? exponent) (>= exponent 0)]
   :post [(integer? %) (pos? %)]
   :decreases exponent}
  (cond
    (zero? exponent) 1
    (even? exponent) (let [half (power-of-two (quot exponent 2))] (*' half half))
    :else (*' 2 (power-of-two (dec exponent)))))

(def ^:private bit-chunk-size 4096)
(def ^:private bit-chunk (power-of-two bit-chunk-size))

(defn- bounded-bit-length [low high n]
  {:pre [(int? low) (>= low 0) (int? high) (>= high low)
         (integer? n) (pos? n)]
   :post [(int? %) (pos? %)]
   :decreases (- high low)}
  (if (= low high)
    (inc low)
    (let [middle (quot (+ low high 1) 2)]
      (if (<= (power-of-two middle) n)
        (bounded-bit-length middle high n)
        (bounded-bit-length low (dec middle) n)))))

(defn- integer-bit-length [n chunks]
  {:pre [(integer? n) (pos? n) (int? chunks) (>= chunks 0)]
   :post [(int? %) (pos? %)]
   :decreases n}
  (if (< n bit-chunk)
    (+ (* chunks bit-chunk-size)
       (bounded-bit-length 0 (dec bit-chunk-size) n))
    (integer-bit-length (quot n bit-chunk) (inc chunks))))

(defn- absolute [x]
  {:pre [(exact-rational? x)]
   :post [(exact-rational? %) (>= % 0)]}
  (if (neg? x) (- x) x))

(defn- magnitude-exponent [x]
  {:pre [(exact-rational? x) (not (zero? x))]
   :post [(int? %)]}
  (let [magnitude (absolute x)
        n (if (ratio? magnitude) (numerator magnitude) magnitude)
        d (if (ratio? magnitude) (denominator magnitude) 1)
        candidate (- (integer-bit-length n 0) (integer-bit-length d 0))
        threshold (if (neg? candidate)
                    (/ 1 (power-of-two (- candidate)))
                    (power-of-two candidate))]
    (if (>= magnitude threshold) candidate (dec candidate))))

(defn- signed-power-of-two [exponent]
  {:pre [(int? exponent)] :post [(exact-rational? %) (pos? %)]}
  (if (neg? exponent)
    (/ 1 (power-of-two (- exponent)))
    (power-of-two exponent)))

(defn- floor-rational [x]
  {:pre [(exact-rational? x)] :post [(integer? %)]}
  (if (integer? x)
    x
    (let [n (numerator x) d (denominator x) q (quot n d) r (rem n d)]
      (if (and (neg? n) (not (zero? r))) (dec q) q))))

(defn- ceil-rational [x]
  {:pre [(exact-rational? x)] :post [(integer? %)]}
  (if (integer? x)
    x
    (let [n (numerator x) d (denominator x) q (quot n d) r (rem n d)]
      (if (and (pos? n) (not (zero? r))) (inc q) q))))

(defn- endpoint-grid [bits x]
  {:pre [(int? bits) (>= bits 2) (exact-rational? x) (not (zero? x))]
   :post [(exact-rational? %) (pos? %)]}
  (signed-power-of-two (inc (- (magnitude-exponent x) bits))))

(defn- round-down [bits x]
  {:pre [(int? bits) (>= bits 2) (exact-rational? x)]
   :post [(exact-rational? %) (<= % x)]}
  (if (zero? x)
    0
    (let [grid (endpoint-grid bits x)] (* (floor-rational (/ x grid)) grid))))

(defn- round-up [bits x]
  {:pre [(int? bits) (>= bits 2) (exact-rational? x)]
   :post [(exact-rational? %) (>= % x)]}
  (if (zero? x)
    0
    (let [grid (endpoint-grid bits x)] (* (ceil-rational (/ x grid)) grid))))

(defn round-outward
  "Round each nonzero endpoint outward to BITS significant binary bits, using
  its own grid 2^(e+1-BITS), where e=floor(log2 |x|). Floor proves lo'<=lo;
  ceiling proves hi'>=hi. Since |x|>=2^e and BITS>=2, flooring a positive
  endpoint retains at least 2^e*(1-2^(1-BITS))>0; the dual argument keeps a
  negative upper endpoint negative. Zero is unchanged. The scaled endpoint
  integer has at most BITS+1 bits."
  [bits interval]
  {:pre [(int? bits) (>= bits 2) (map? interval)
         (exact-rational? (:lo interval)) (exact-rational? (:hi interval))
         (<= (:lo interval) (:hi interval))]
   :post [(map? %) (<= (:lo %) (:lo interval)) (>= (:hi %) (:hi interval))
          (or (not (pos? (:lo interval))) (pos? (:lo %)))
          (or (not (neg? (:hi interval))) (neg? (:hi %)))]}
  {:lo (round-down bits (:lo interval))
   :hi (round-up bits (:hi interval))})

(defn- rounding-bits
  "Use max(8,4*FUEL) significant bits. Eight bits preserves useful directed
  bounds at fuel 0..1. At ordinary fuel, 2^(-4F) is below the atanh tail's
  approximate 3^(-2F) scale and the Taylor truncation scale, so rounding does
  not dominate the series enclosure."
  [fuel]
  {:pre [(int? fuel) (>= fuel 0)] :post [(int? %) (>= % 8)]}
  (max 8 (* 4 fuel)))

(defn rounding-unit
  "Relative dyadic resolution 2^-bits at the enclosure rounding precision."
  [fuel]
  {:pre [(int? fuel) (>= fuel 0)] :post [(exact-rational? %) (pos? %)]}
  (/ 1 (power-of-two (rounding-bits fuel))))

(defn- round-result [fuel result]
  {:pre [(int? fuel) (>= fuel 0) (map? result)] :post [(map? %)]}
  (cond
    (or (= :refused (:status result)) (= true (:top result))) result
    (and (zero? (:lo result)) (zero? (:hi result)))
    (assoc result :error-bound 0 :convergence :exact
           :rounding {:bits (rounding-bits fuel)})
    :else
    (let [bits (rounding-bits fuel)
          rounded (round-outward bits result)]
      (merge result rounded
             {:error-bound (/ (- (:hi rounded) (:lo rounded)) 2)
              :convergence (if (= (:lo rounded) (:hi rounded)) :exact :bounded)
              :rounding {:bits bits}}))))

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

(defn- interval-key [fuel x]
  {:pre [(int? fuel) (>= fuel 0) (exact-rational? x)]}
  (binding [*print-dup* true *print-readably* true *print-level* nil *print-length* nil]
    (pr-str [fuel x])))

(defn- ln-interval-uncached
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
    (round-result fuel {:lo 0 :hi 0 :method :atanh-series :fuel fuel :input x
                        :error-bound 0 :convergence :exact})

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
          (round-result
           fuel {:lo lo :hi hi :method :atanh-series-range-reduced :fuel fuel
                 :input x :error-bound (/ (- hi lo) 2) :convergence :bounded}))))))

(def ^:dynamic ^:private *ln-interval-cache* nil)

(defn ^:no-doc with-fresh-ln-interval-cache
  "Run an independent check without consulting the producer's table."
  [run]
  {:pre [(ifn? run)]}
  (binding [*ln-interval-cache* (volatile! {})]
    (run)))

(defn ^:no-doc with-ln-interval-cache
  "Share exact log results within a synchronous trial. Nested calls reuse
  the outer table. Work realised after the outer call returns runs outside it."
  [run]
  {:pre [(ifn? run)]}
  (if *ln-interval-cache*
    (run)
    (with-fresh-ln-interval-cache run)))

(defn ^{:spec/lean "Real.log"} ln-interval
  "Enclose ln x as in ln-interval-uncached, reusing the complete result,
  including refusals, only for the same fuel and exact input representation."
  [fuel x]
  {:pre [(int? fuel) (>= fuel 0) (exact-rational? x)]
   :post [(map? %)]}
  (if-let [cache *ln-interval-cache*]
    (let [key (interval-key fuel x)]
      (if-some [result (get @cache key)]
        result
        (let [result (ln-interval-uncached fuel x)]
          (vswap! cache assoc key result)
          result)))
    (ln-interval-uncached fuel x)))

(defn add-interval
  "Add two rational intervals."
  [a b]
  {:pre [(map? a) (map? b)
         (every? exact-rational? [(:lo a) (:hi a) (:lo b) (:hi b)])
         (<= (:lo a) (:hi a)) (<= (:lo b) (:hi b))]
   :post [(map? %) (<= (:lo %) (:hi %))]}
  (let [a-lo (:lo a) a-hi (:hi a) b-lo (:lo b) b-hi (:hi b)]
    (if (number? a-lo)
      (if (number? a-hi)
        (if (number? b-lo)
          (if (number? b-hi)
            (if (and (exact-rational? a-lo) (exact-rational? a-hi)
                     (exact-rational? b-lo) (exact-rational? b-hi))
              {:lo (+ a-lo b-lo) :hi (+ a-hi b-hi)}
              (throw (ex-info "Interval endpoints must be exact rationals"
                              {:reason :invalid-interval :left a :right b})))
            (throw (ex-info "Interval endpoints must be exact rationals"
                            {:reason :invalid-interval :left a :right b})))
          (throw (ex-info "Interval endpoints must be exact rationals"
                          {:reason :invalid-interval :left a :right b})))
        (throw (ex-info "Interval endpoints must be exact rationals"
                        {:reason :invalid-interval :left a :right b})))
      (throw (ex-info "Interval endpoints must be exact rationals"
                      {:reason :invalid-interval :left a :right b})))))

(defn signed-product
  "Enclose the product of two signed rational intervals by all four corners."
  [left right]
  {:pre [(map? left) (map? right)
         (every? exact-rational? [(:lo left) (:hi left) (:lo right) (:hi right)])
         (<= (:lo left) (:hi left)) (<= (:lo right) (:hi right))]
   :post [(map? %) (<= (:lo %) (:hi %))]}
  (let [products [(* (:lo left) (:lo right)) (* (:lo left) (:hi right))
                  (* (:hi left) (:lo right)) (* (:hi left) (:hi right))]]
    {:lo (reduce min products) :hi (reduce max products)}))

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

(defn- square-positive-intervals [fuel bits interval]
  {:pre [(int? fuel) (>= fuel 0) (int? bits) (>= bits 2) (map? interval)
         (exact-rational? (:lo interval)) (exact-rational? (:hi interval))
         (pos? (:lo interval)) (<= (:lo interval) (:hi interval))]
   :post [(map? %) (pos? (:lo %)) (<= (:lo %) (:hi %))]
   :decreases fuel}
  (if (zero? fuel)
    interval
    (square-positive-intervals
     ;; *' promotes: an integer endpoint (2 at fuel 0) squared k times
     ;; overflows a long, and plain * throws rather than growing.
     (dec fuel) bits
     (round-outward bits {:lo (*' (:lo interval) (:lo interval))
                         :hi (*' (:hi interval) (:hi interval))}))))

(defn- exp-interval-uncached [fuel x]
  (if (zero? x)
    (round-result fuel {:lo 1 :hi 1 :method :taylor-range-reduced :fuel fuel :input x
                        :error-bound 0 :convergence :exact})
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
              bits (+ (rounding-bits fuel) k 8)
              result (square-positive-intervals k bits reduced-interval)
              error-bound (/ (- (:hi result) (:lo result)) 2)]
          (round-result
           fuel {:lo (:lo result) :hi (:hi result)
                 :method :taylor-range-reduced :fuel fuel :input x
                 :error-bound error-bound :convergence :bounded}))))))

(def ^:dynamic ^:private *exp-interval-cache* nil)

(defn ^:no-doc with-exp-interval-cache
  "Run one synchronous precision computation with a fresh exact exp lookup."
  [settle]
  (binding [*exp-interval-cache* (volatile! {})]
    (settle)))

(defn ^{:spec/lean "Real.exp"} exp-interval
  "For exact rational x, choose the least k>=0 with y=x/2^k and |y|<=1/2.
  With n=FUEL, S_n=sum_{j<n} y^j/j! and Taylor's remainder obeys
  |R_n| <= |y|^n/n! * exp(|y|) < 2|y|^n/n!, since exp(1/2)<2.
  Thus exp(y) lies in [S_n-r,S_n+r]. Its lower bound is clamped to 1/2:
  exp(y)>=exp(-1/2)>1/2, the latter following by inversion from
  exp(1/2)<2. Squaring is monotone on positive intervals, and relative
  outward rounding preserves the enclosure at each step (cf. Lean expTaylor:
  DarkTower/AIF/RationalExpTaylor.lean:34–49). Endpoints are Q embedded in R."
  [fuel x]
  {:pre [(int? fuel) (>= fuel 0) (number? x) (exact-rational? x)]
   :post [(map? %)]}
  (if-let [cache *exp-interval-cache*]
    (let [key (interval-key fuel x)]
      (if-some [result (get @cache key)]
        result
        (let [result (exp-interval-uncached fuel x)]
          (vswap! cache assoc key result)
          result)))
    (exp-interval-uncached fuel x)))

(defn ^{:spec/lean "Real.exp"} exp-of-interval
  "Use monotonicity of Real.exp to enclose exp([lo,hi]) by the lower endpoint
  of exp(lo) and upper endpoint of exp(hi); exact ratios are Q embedded in R."
  [fuel interval]
  {:pre [(int? fuel) (>= fuel 0) (map? interval)
         (number? (:lo interval)) (number? (:hi interval))
         (exact-rational? (:lo interval)) (exact-rational? (:hi interval))
         (<= (:lo interval) (:hi interval))]
   :post [(map? %)]}
  (let [input (round-outward (rounding-bits fuel) interval)
        lower (exp-interval fuel (:lo input))
        upper (exp-interval fuel (:hi input))
        lo (:lo lower)
        hi (:hi upper)]
    (cond
      (= :refused (:status lower)) lower
      (= :refused (:status upper)) upper
      :else
      (round-result
       fuel {:lo lo :hi hi :method :taylor-range-reduced :fuel fuel :input interval
             :error-bound (/ (- hi lo) 2)
             :convergence (if (and (= :exact (:convergence lower))
                                   (= :exact (:convergence upper)))
                            :exact :bounded)}))))

(defn scale-interval
  "Scale a rational interval by nonnegative rational K."
  [k interval]
  {:pre [(exact-rational? k) (>= k 0) (map? interval)]
   :post [(map? %) (<= (:lo %) (:hi %))]}
  (let [lo (:lo interval) hi (:hi interval)]
    (if (number? lo)
      (if (number? hi)
        (if (and (exact-rational? lo) (exact-rational? hi))
          {:lo (* k lo) :hi (* k hi)}
          (throw (ex-info "Interval endpoints must be exact rationals"
                          {:reason :invalid-interval :value interval})))
        (throw (ex-info "Interval endpoints must be exact rationals"
                        {:reason :invalid-interval :value interval})))
      (throw (ex-info "Interval endpoints must be exact rationals"
                      {:reason :invalid-interval :value interval})))))

(defn negate-interval
  "Negate a rational interval, reversing endpoints."
  [interval]
  {:pre [(map? interval)]
   :post [(map? %) (<= (:lo %) (:hi %))]}
  (let [lo (:lo interval) hi (:hi interval)]
    (if (number? lo)
      (if (number? hi)
        (if (and (exact-rational? lo) (exact-rational? hi))
          {:lo (- hi) :hi (- lo)}
          (throw (ex-info "Interval endpoints must be exact rationals"
                          {:reason :invalid-interval :value interval})))
        (throw (ex-info "Interval endpoints must be exact rationals"
                        {:reason :invalid-interval :value interval})))
      (throw (ex-info "Interval endpoints must be exact rationals"
                      {:reason :invalid-interval :value interval})))))

(defn ^:no-doc ln-interval-once
  "Return [interval logs], threading an exact-input table owned by one sum."
  [logs fuel x]
  (let [key (binding [*print-dup* true *print-readably* true
                      *print-level* nil *print-length* nil]
              (pr-str [fuel x]))]
    (if-some [interval (get logs key)]
      [interval logs]
      (let [interval (ln-interval fuel x)]
        [interval (assoc logs key interval)]))))

(defn- neg-mul-log-term [logs fuel p]
  {:pre [(int? fuel) (>= fuel 0) (exact-rational? p) (>= p 0) (<= p 1)]}
  (if (zero? p)
    [(round-result fuel {:lo 0 :hi 0 :method :atanh-series :fuel fuel :input p
                         :error-bound 0 :convergence :exact}) logs]
    (let [[logged next-logs] (if (nil? logs)
                               [(ln-interval fuel p) nil]
                               (ln-interval-once logs fuel p))
          result (negate-interval (scale-interval p logged))]
      [(round-result
        fuel (merge logged result {:input p :error-bound (* p (:error-bound logged))}))
       next-logs])))

(defn ^{:spec/lean "Real.negMulLog"} neg-mul-log
  "Bound -p ln p, with the Lean convention 0 ln 0 = 0."
  [fuel p]
  {:post [(map? %)]}
  (first (neg-mul-log-term nil fuel p)))

(defn- sum-entropy [fuel probabilities]
  (first
   (reduce (fn [[total logs] p]
             (let [[term next-logs] (neg-mul-log-term logs fuel p)]
               [(add-interval total term) next-logs]))
           [{:lo 0 :hi 0} {}] probabilities)))

(defn ^{:spec/lean "DarkTower.AIF.Stopping.entropy"} entropy
  "Bound entropy of a Fin n-indexed exact rational distribution."
  [fuel probabilities]
  {:pre [(int? fuel) (>= fuel 0) (vector? probabilities)
         (every? exact-rational? probabilities) (every? #(>= % 0) probabilities)
         (= 1 (reduce + 0 probabilities))]
   :post [(map? %) (number? (:lo %)) (number? (:hi %)) (<= (:lo %) (:hi %))]}
  (let [result (sum-entropy fuel probabilities)
        error (/ (- (:hi result) (:lo result)) 2)]
    (round-result
     fuel (merge result {:method :atanh-series :fuel fuel :input probabilities
                         :error-bound error
                         :convergence (if (zero? error) :exact :bounded)}))))

(defn- kl-term [fuel q c]
  (if (zero? q)
    {:lo 0 :hi 0}
    (scale-interval q (add-interval (ln-interval fuel q)
                                    (negate-interval (ln-interval fuel c))))))

(defn- kl-top? [q c]
  {:pre [(vector? q) (vector? c) (seq q) (= (count q) (count c))
         (every? number? q) (every? number? c)]}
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
      (round-result
       fuel (merge result {:top false :method :atanh-series :fuel fuel
                           :input {:q q :c c} :error-bound error
                           :convergence (if (zero? error) :exact :bounded)})))))

(defn interval-compare
  "Compare interval enclosures without choosing a midpoint."
  [a b]
  {:pre [(map? a) (map? b)]
   :post [(keyword? %)]}
  (let [a-lo (:lo a) a-hi (:hi a) b-lo (:lo b) b-hi (:hi b)]
    (if (number? a-lo)
      (if (number? a-hi)
        (if (number? b-lo)
          (if (number? b-hi)
            (if (and (exact-rational? a-lo) (exact-rational? a-hi)
                     (exact-rational? b-lo) (exact-rational? b-hi))
              (cond
                (< a-hi b-lo) :lt
                (> a-lo b-hi) :gt
                :else :overlap)
              (throw (ex-info "Interval endpoints must be exact rationals"
                              {:reason :invalid-interval :left a :right b})))
            (throw (ex-info "Interval endpoints must be exact rationals"
                            {:reason :invalid-interval :left a :right b})))
          (throw (ex-info "Interval endpoints must be exact rationals"
                          {:reason :invalid-interval :left a :right b})))
        (throw (ex-info "Interval endpoints must be exact rationals"
                        {:reason :invalid-interval :left a :right b})))
      (throw (ex-info "Interval endpoints must be exact rationals"
                      {:reason :invalid-interval :left a :right b})))))
