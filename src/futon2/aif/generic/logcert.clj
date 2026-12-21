(ns futon2.aif.generic.logcert
  "Exact-rational adapter for DarkTower.AIF.LogCert.

  Mirrors RationalCheck.lean:69-72 and :114-120. Vector positions are Fin
  indices, and Clojure integers/ratios are Q embedded in Lean R. The stored
  logarithm comes from generic.transcendental; this namespace independently
  checks Lean's rational exponential enclosure rather than treating that
  interval as a LogCert."
  (:require [futon2.aif.generic.transcendental :as transcendental]))

(defn- exact-rational? [value]
  (or (integer? value) (ratio? value)))

(defn- exact-power
  [fuel base exponent]
  {:pre [(int? fuel) (>= fuel 0) (exact-rational? base)
         (int? exponent) (>= exponent 0) (>= fuel exponent)]
   :post [(exact-rational? %)]
   :decreases fuel}
  (cond
    (= exponent 0) 1
    (even? exponent) (let [half (exact-power (dec fuel) base (quot exponent 2))]
                       (*' half half))
    :else (*' base (exact-power (dec fuel) base (dec exponent)))))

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
  (/ 1 (exact-power (inc n) (- 1 (/ x n)) n)))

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
    {:valid (every? true? (vals conjuncts))
     :conjuncts conjuncts}))

(defn- floor-rational [x]
  {:pre [(exact-rational? x)] :post [(integer? %)]}
  (if (integer? x)
    x
    (let [n (numerator x) d (denominator x) q (quot n d) r (rem n d)]
      (if (and (neg? n) (not (zero? r))) (dec q) q))))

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
      :else (expand-upper (dec fuel) n l v (* 2 candidate)))))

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
        (bisect-delta (dec fuel) n l v lower midpoint)
        (bisect-delta (dec fuel) n l v midpoint upper)))))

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
