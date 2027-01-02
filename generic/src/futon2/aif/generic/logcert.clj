(ns futon2.aif.generic.logcert
  "Exact-rational adapter for DarkTower.AIF.LogCert.

  Mirrors RationalCheck.lean:69-72 and :114-120. Vector positions are Fin
  indices, and Clojure integers/ratios are Q embedded in Lean R. The stored
  logarithm comes from generic.transcendental; this namespace independently
  checks Lean's rational exponential enclosure rather than treating that
  interval as a LogCert."
  (:require [futon2.aif.generic.transcendental :as transcendental])
  (:import (clojure.lang Ratio)
           (java.math BigInteger)))

(defn- exact-rational? [value]
  {:pre []}
  (or (integer? value) (ratio? value)))

(defn- integer-power ^BigInteger [^BigInteger base exponent]
  {:pre [(instance? BigInteger base) (int? exponent) (>= exponent 0)]}
  ;; The fuel contract allows long exponents. Only 0 and ±1 can have
  ;; representable powers beyond BigInteger.pow's int exponent range.
  (if (and (> exponent Integer/MAX_VALUE) (<= (.bitLength (.abs base)) 1))
    (if (and (neg? (.signum base)) (even? exponent)) BigInteger/ONE base)
    (.pow base (int exponent))))

(defn- exact-power
  [fuel base exponent]
  ;; Keep the caller's original fuel budget check even though .pow no longer
  ;; consumes it recursively.
  {:pre [(int? fuel) (>= fuel 0) (exact-rational? base)
         (int? exponent) (>= exponent 0) (>= fuel exponent)]
   :post [(exact-rational? %)]}
  (cond
    (zero? exponent) 1
    (ratio? base)
    ;; exp-lo and exp-hi supply reduced bases with positive denominators.
    ;; Coprime components remain coprime under a positive power.
    (Ratio. (integer-power (numerator base) exponent)
            (integer-power (denominator base) exponent))
    :else
    (let [^BigInteger powered (integer-power (biginteger base) exponent)]
      ;; *' preserves the BigInt representation of a wide base, even if its
      ;; result fits a Long. For narrow bases it promotes only on overflow.
      (if (and (int? base) (<= (.bitLength powered) 63))
        (.longValue powered)
        (bigint powered)))))

(defn- reciprocal [value]
  ;; exp-hi requires x<n and n>0, so its powered base is positive.
  {:pre [(exact-rational? value) (not (zero? value))]}
  (if (ratio? value)
    (let [^BigInteger n (numerator value)
          ^BigInteger d (denominator value)]
      (cond
        (= BigInteger/ONE n) (bigint d)
        (= BigInteger/ONE (.negate n)) (bigint (.negate d))
        (neg? (.signum n)) (Ratio. (.negate d) (.negate n))
        :else (Ratio. d n)))
    (let [^BigInteger n (biginteger value)]
      (cond
        (= BigInteger/ONE (.abs n)) (if (int? value) value (bigint n))
        (neg? (.signum n)) (Ratio. (.negate BigInteger/ONE) (.negate n))
        :else (Ratio. BigInteger/ONE n)))))

;; Keep the checked fuel increment in both bounds. The finished-run
;; checker names :n when it receives the Long/MAX_VALUE overflow.
(defn ^{:spec/lean "DarkTower.AIF.expLo"} exp-lo
  "Return Lean expLo n x = (1+x/n)^n exactly (RationalCheck.lean:68-69)."
  [n x]
  {:pre [(int? n) (pos? n) (number? x) (exact-rational? x)]
   :post [(number? %) (exact-rational? %)]}
  (exact-power (inc n) (+ 1 (/ x n)) n))

(defn ^{:spec/lean "DarkTower.AIF.expHi"} exp-hi
  "Return Lean expHi n x = 1/(1-x/n)^n exactly; x<n is the theorem's
  positivity range (RationalCheck.lean:71-72)."
  [n x]
  {:pre [(int? n) (pos? n) (number? x) (exact-rational? x) (< x n)]
   :post [(number? %) (exact-rational? %)]}
  (reciprocal (exact-power (inc n) (- 1 (/ x n)) n)))

(defn- floor-rational [value]
  {:pre [(number? value) (exact-rational? value)] :post [(integer? %)]}
  (if (integer? value)
    value
    (let [n (numerator value) d (denominator value)
          q (quot n d) r (rem n d)]
      (if (and (neg? n) (not (zero? r))) (dec' q) q))))

(defn- ceil-rational [value]
  {:pre [(number? value) (exact-rational? value)] :post [(integer? %)]}
  (-' (floor-rational (-' value))))

(defn- pow-rational
  "The recurrence starts at literal 1 and consumes one fuel and one exponent
  per multiplication, so its closed form equals the Lean rational power at
  min(fuel, exponent) (used in DarkTower.AIF.taylorSum and taylorRad).
  Evaluate by binary powers with the original checked *, not promoting *'."
  [fuel base exponent]
  {:pre [(int? fuel) (>= fuel 0) (number? base) (exact-rational? base)
         (int? exponent) (>= exponent 0)]}
  (let [k (long (min fuel exponent))]
    (if (zero? k)
      1
      ;; The first multiply normalizes the representation (including raw
      ;; Ratios). Square only when that power is needed by the exponent.
      ^{:decreases k}
      (loop [k k, power (* base 1), acc 1]
        (if (= k 1)
          (* power acc)
          (recur (unsigned-bit-shift-right k 1)
                 (* power power)
                 (if (odd? k) (* power acc) acc)))))))

(defn- factorial [fuel n]
  {:pre [(int? fuel) (>= fuel 0) (int? n) (>= n 0)] :decreases fuel}
  (if (or (zero? n) (zero? fuel))
    1
    (*' n (factorial (dec' fuel) (dec' n)))))

(defn- two-power
  "The recurrence starts at literal 1 and consumes one fuel and one exponent
  per doubling, so its closed form equals the Lean power 2^min(fuel, exponent)
  (used in DarkTower.AIF.roundDown, roundUp and expTaylor). As with *', 2^62
  is still a Long but 2^63 and larger are BigInt."
  [fuel exponent]
  {:pre [(int? fuel) (>= fuel 0) (int? exponent) (>= exponent 0)]}
  (let [k (long (min fuel exponent))]
    (if (< k 63)
      (bit-shift-left 1 k)
      (bigint (.shiftLeft BigInteger/ONE (int k))))))

(defn- round-down-grid [p value]
  {:pre [(int? p) (>= p 0) (exact-rational? value)]}
  (let [scale (two-power (inc p) p)]
    (/ (floor-rational (* value scale)) scale)))

(defn- round-up-grid [p value]
  {:pre [(int? p) (>= p 0) (exact-rational? value)]}
  (let [scale (two-power (inc p) p)] (/ (ceil-rational (* value scale)) scale)))

(defn ^{:spec/lean "DarkTower.AIF.expTaylor"} exp-taylor
  "Exact seven-step expTaylor enclosure. Set y=x/2^k and refuse when
  |y|>1; sum m Taylor terms; use Real.exp_bound's remainder
  |y|^m(m+1)/(m!*m) (Exponential.lean:513); clamp the lower endpoint at zero;
  round outward to 2^-p; then square and outward-round k times. This is the
  executable bound proved by DarkTower.AIF.expTaylorOk in
  RationalExpTaylor.lean."
  [m k p x]
  {:pre [(int? m) (pos? m) (int? k) (>= k 0) (int? p) (pos? p)
         (number? x) (exact-rational? x)]
   :post [(map? %)]}
  (let [two-k (two-power (inc k) k)
        y (/ x two-k)
        magnitude (if (neg? y) (-' y) y)]
    (if (> magnitude 1)
      {:status :refused :reason :exp-taylor-range :x x :k k}
      (let [j 0
            sum ^{:decreases (-' m j)}
            (loop [j j total 0]
              (if (= j m)
                total
                (recur (inc' j) (+ total (/ (pow-rational (inc' j) y j)
                                             (factorial (inc' j) j))))))
            remainder (/ (* (pow-rational (inc m) magnitude m) (inc m))
                         (* (factorial (inc m) m) m))
            lo0 (max (- sum remainder) 0)
            hi0 (+ sum remainder)
            initial {:lo (round-down-grid p lo0) :hi (round-up-grid p hi0)}
            left k]
        ^{:decreases left}
        (loop [left left interval initial]
          (if (zero? left)
            (-> interval (assoc :m m) (assoc :k k) (assoc :p p) (assoc :input x))
            (recur (dec' left)
                   {:lo (round-down-grid p (* (:lo interval) (:lo interval)))
                    :hi (round-up-grid p (* (:hi interval) (:hi interval)))})))))))

(defn ^{:spec/lean "DarkTower.AIF.LogCert"} log-cert?
  "Transcribe all five LogCert conjuncts (RationalCheck.lean:114-120).
  Results name each conjunct; :valid is their conjunction."
  [n delta l v]
  {:pre [(int? n) (>= n 0) (number? delta) (exact-rational? delta)
         (>= delta 0) (number? l) (exact-rational? l)
         (number? v) (exact-rational? v) (>= v 0)]
   :post [(map? %) (boolean? (:valid %))]}
  (let [n-positive (pos? n)
        lower-range (and n-positive (<= (- n) (+ l delta)))
        upper-range (and n-positive (< (- l delta) n))
        exp-hi-lower (and upper-range (<= (exp-hi n (- l delta)) v))
        exp-lo-upper (and lower-range (<= v (exp-lo n (+ l delta))))
        conjuncts {:n-positive n-positive
                   :lower-range lower-range
                   :upper-range upper-range
                   :exp-hi-lower exp-hi-lower
                   :exp-lo-upper exp-lo-upper}]
    {:valid (and n-positive lower-range upper-range exp-hi-lower exp-lo-upper)
     :conjuncts conjuncts}))

(defn- expand-upper [fuel n l v candidate]
  {:pre [(int? fuel) (>= fuel 0) (int? n) (pos? n)
         (exact-rational? l) (exact-rational? v) (pos? v)
         (exact-rational? candidate) (pos? candidate)]
   :post [(map? %)]
   :decreases fuel}
  (let [check (log-cert? n candidate l v)]
    (cond
      (:valid check) {:status :ok :upper candidate :check check}
      (= fuel 0) {:status :refused :reason :certificate-search-exhausted
                  :last-delta candidate :check check}
      :else (expand-upper (dec' fuel) n l v (* 2 candidate)))))

(defn- bisect-delta [fuel n l v lower upper]
  {:pre [(int? fuel) (>= fuel 0) (int? n) (pos? n)
         (exact-rational? l) (exact-rational? v) (pos? v)
         (exact-rational? lower) (>= lower 0)
         (exact-rational? upper) (> upper lower)]
   :post [(map? %)]
   :decreases fuel}
  (if (= fuel 0)
    {:lower-failing lower :delta upper :check (log-cert? n upper l v)}
    (let [midpoint (/ (+ lower upper) 2)
          check (log-cert? n midpoint l v)]
      (if (:valid check)
        (bisect-delta (dec' fuel) n l v lower midpoint)
        (bisect-delta (dec' fuel) n l v midpoint upper)))))

(defn ^{:spec/lean "DarkTower.AIF.LogCert"} certify-log
  "For positive exact v, choose l from the certified ln interval, floored to
  the grid 2^-l-bits (option :l-bits, default 24), and find a
  dyadic bracket for the least delta making LogCert true at caller-supplied n.
  The search returns its failing lower endpoint as tightness evidence. For
  v=0 return :zero because Lean guards zero arguments outside LogCert."
  [v options]
  {:pre [(number? v) (exact-rational? v) (>= v 0) (map? options)]
   :post [(map? %)]}
  (let [n (:n options)
        delta-max (:delta-max options)
        fuel (:fuel options)
        l-bits (get options :l-bits 24)]
    (cond
      (= v 0) {:status :zero}
      (not (and (int? n) (pos? n) (number? delta-max)
                (exact-rational? delta-max) (>= delta-max 0)
                (int? fuel) (>= fuel 0) (int? l-bits) (pos? l-bits)))
      {:status :refused :reason :invalid-certificate-options :options options}
      :else
      (let [interval (transcendental/ln-interval fuel v)
            ;; l is floored to the grid 2^-l-bits so the numerals Lean's
            ;; decide must expand in expLo/expHi stay short. Any rational l
            ;; is honest: delta is searched for this l afterwards.
            grid (/ 1 (exact-power (inc l-bits) 2 l-bits))
            l (* (floor-rational (/ (/ (+ (:lo interval) (:hi interval)) 2) grid))
                 grid)
            initial grid
            start grid
            zero-check (log-cert? n 0 l v)
            expanded (if (:valid zero-check)
                       {:status :ok :upper 0 :check zero-check}
                       (expand-upper (+ fuel 128) n l v start))]
        (if (= :refused (:status expanded))
          expanded
          (let [lower (if (:valid (log-cert? n initial l v)) 0 initial)
                result (cond
                         (:valid zero-check)
                         {:lower-failing 0 :delta 0 :check zero-check}
                         (= lower (:upper expanded))
                         {:lower-failing 0 :delta lower
                          :check (log-cert? n lower l v)}
                         :else
                         (bisect-delta fuel n l v lower (:upper expanded)))
                certificate {:n n :delta (:delta result) :l l :v v}]
            (if (> (:delta result) delta-max)
              {:status :refused :reason :delta-exceeds-max
               :least-delta (:delta result)
               :lower-failing (:lower-failing result)
               :delta-max delta-max :certificate certificate}
              {:status :ok :certificate certificate
               :lower-failing (:lower-failing result)
               :check (:check result)
               :ln-interval interval})))))))
