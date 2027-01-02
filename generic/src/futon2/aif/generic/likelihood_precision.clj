(ns futon2.aif.generic.likelihood-precision
  "One kind of outcome. Outcome position is both the sole kind's local
  index and the whole index. Each :Ak/:Az/:Tz matrix is [state][outcome].
  Prior :zeta belongs to the kind table. Settled :zeta belongs to the
  precision record. Neither the search nor this namespace runs inference."
  (:require [futon2.aif.generic.logcert :as logcert]
            [futon2.aif.generic.transcendental :as real]))

(defn exact? [x]
  {:pre []}
  (or (integer? x) (ratio? x)))

(defn- magnitude [x]
  {:pre [(exact? x)]}
  (if (neg? x) (-' x) x))

(defn- row-of? [row width]
  {:pre [(integer? width) (>= width 0)]}
  (and (vector? row) (= (count row) width) (every? exact? row)))

(defn- matrix-of? [matrix states width]
  {:pre [(integer? states) (>= states 0) (integer? width) (>= width 0)]}
  (and (vector? matrix) (= states (count matrix))
       (every? (fn [row] (row-of? row width)) matrix)))

(defn- shape [matrix]
  {:pre []}
  (when (and (vector? matrix) (seq matrix) (vector? (first matrix)) (seq (first matrix)))
    [(count matrix) (count (first matrix))]))

(defn- verdict [error]
  {:pre [(or (nil? error) (map? error))]}
  {:valid (nil? error) :errors (if error [error] [])})

(defn- at-cell [part s o]
  {:pre [(keyword? part) (integer? s) (integer? o)]}
  {:part part :state s :outcome o})

(defn- temper-options-error [z options]
  {:pre [(map? options)]}
  (let [delta (:delta options)
        dl (:delta-l options)
        bound (:exponent-bound options)
        n (:n options)]
    (cond
      (not (and (exact? delta) (>= delta 0))) {:part :delta_nonneg}
      (not (and (exact? dl) (>= dl 0))) {:part :delta_l_nonneg}
      (not (and (exact? bound) (>= bound 0))) {:part :exponent_bound_nonneg}
      (not (and (exact? z) (<= (magnitude z) bound))) {:part :exponent_bound}
      ;; LogCert's exact powers pass n to BigInteger.pow.
      (not (and (int? n) (pos? n) (<= n Integer/MAX_VALUE))) {:part :n})))

(defn- log-error [a l w z options]
  {:pre [(exact? a) (exact? l) (exact? w) (exact? z) (map? options)]}
  (let [n (:n options)
        dl (:delta-l options)]
    (cond
      (not (:valid (logcert/log-cert? n dl l a))) :logA
      (or (not (pos? w))
          (not (or (and (= z 1) (= w a))
                   (:valid (logcert/log-cert? n dl (*' z l) w))))) :log-weight)))

(defn- check-temper-row [rows s z options checked]
  {:pre [(map? rows) (integer? s) (>= s 0) (exact? z) (map? options)
         (map? checked) (vector? (get (:Ak rows) s))]}
  (let [a-row (get (:Ak rows) s)
        logs (get (:logA rows) s)
        weights (get (:w rows) s)
        points (get (:Az rows) s)
        total (reduce +' 0 weights)
        width (count a-row)
        o 0]
    ^{:decreases (-' width o)}
    (loop [o o seen checked]
      (if (= o width)
        {:checked seen}
        (let [a (get a-row o)
              l (get logs o)
              w (get weights o)
              point (get points o)
              known? (true? (get-in seen [a l w]))
              part (cond
                     (not (pos? a)) :Ak_pos
                     known? nil
                     :else (log-error a l w z options))]
          (cond
            part {:error (at-cell part s o)}
            (or (neg? point) (> point 1)) {:error (at-cell :Az_unit s o)}
            (> (magnitude (-' (*' point total) w)) (*' (:delta options) total))
            {:error (at-cell :Az_normalization s o)}
            :else
            (recur (inc' o)
                   (if known? seen (assoc seen a (assoc (get seen a) l
                                                       (assoc (get-in seen [a l]) w true)))))))))))

(defn ^{:spec/lean "DarkTower.AIF.QTempered"} check-tempered
  "Check both LogCerts and the cross-multiplied normalization per cell.
  The JVM LogCert adapter requires n <= Integer/MAX_VALUE. Lean does not.
  A JVM Ratio constructed with denominator zero is outside the domain,
  and the EDN reader cannot produce one."
  [Ak expo cert Az options]
  {:pre [(map? options)]}
  (let [dims (shape Ak)
        states (first dims)
        width (second dims)
        error (temper-options-error expo options)]
    (cond
      error (verdict error)
      (not (map? cert)) (verdict {:part :temper_shape})
      (not (and dims (matrix-of? Ak states width))) (verdict {:part :Ak_shape})
      (not (matrix-of? (:logA cert) states width)) (verdict {:part :logA_shape})
      (not (matrix-of? (:w cert) states width)) (verdict {:part :weight_shape})
      (not (matrix-of? Az states width)) (verdict {:part :Az_shape})
      :else
      (let [rows {:Ak Ak :logA (:logA cert) :w (:w cert) :Az Az}
            s 0]
        ^{:decreases (-' states s)}
        (loop [s s seen {}]
          (if (= s states)
            (verdict nil)
            (let [row (check-temper-row rows s expo options seen)]
              (if (:error row)
                (verdict (:error row))
                (recur (inc' s) (:checked row))))))))))

(defn- midpoint [lo hi]
  {:pre [(exact? lo) (exact? hi) (<= lo hi)]}
  (/ (+' lo hi) 2))

(defn- unit-law? [row]
  {:pre [(vector? row) (every? exact? row)]}
  (and (every? pos? row) (= 1 (reduce +' 0 row))))

(defn- likelihood-error [Ak]
  {:pre []}
  (let [dims (shape Ak)]
    (cond
      (not (and dims (matrix-of? Ak (first dims) (second dims)))) {:part :Ak_shape}
      (not (every? unit-law? Ak)) {:part :Ak_distribution})))

(defn- fuel? [fuel]
  {:pre []}
  (and (int? fuel) (>= fuel 0)))

(defn- log-points [values fuel]
  {:pre [(vector? values) (every? exact? values) (every? pos? values) (fuel? fuel)]}
  (let [size (count values)
        i 0]
    ^{:decreases (-' size i)}
    (loop [i i logs {}]
      (if (= i size)
        {:logs logs}
        (let [a (get values i)
              box (real/ln-interval fuel a)]
          (if (= :refused (:status box))
            {:error {:part :logA :value a :diagnostic box}}
            (recur (inc' i) (assoc logs a (midpoint (:lo box) (:hi box))))))))))

(defn- exp-point [a expo l fuel]
  {:pre [(exact? a) (pos? a) (exact? expo) (exact? l) (fuel? fuel)]}
  (cond
    (zero? expo) {:weight 1}
    (= expo 1) {:weight a}
    :else
    (let [box (real/exp-interval fuel (*' expo l))]
      (if (= :refused (:status box))
        {:error {:part :log-weight :value a :diagnostic box}}
        {:weight (midpoint (:lo box) (:hi box))}))))

(defn- exp-points [values logs expo fuel]
  {:pre [(vector? values) (map? logs) (exact? expo) (fuel? fuel)]}
  (let [size (count values)
        i 0]
    ^{:decreases (-' size i)}
    (loop [i i weights {}]
      (if (= i size)
        {:weights weights}
        (let [a (get values i)
              result (exp-point a expo (get logs a) fuel)]
          (if (:error result)
            result
            (recur (inc' i) (assoc weights a (:weight result)))))))))

(defn- lookup-row [values table]
  {:pre [(vector? values) (map? table)]}
  (mapv (fn [a] (get table a)) values))

(defn- lookup-matrix [Ak table]
  {:pre [(vector? Ak) (map? table)]}
  (mapv (fn [row] (lookup-row row table)) Ak))

(defn- normalise [row]
  {:pre [(vector? row) (every? exact? row) (every? pos? row) (seq row)]}
  (let [total (reduce +' 0 row)]
    (mapv (fn [w] (/ w total)) row)))

(defn- prepared-likelihood [Ak fuel]
  {:pre [(vector? Ak) (fuel? fuel)]}
  (let [values (vec (sort (into #{} (mapcat identity Ak))))
        result (log-points values fuel)]
    (if (:error result)
      result
      {:values values :logs (:logs result) :logA (lookup-matrix Ak (:logs result))})))

(defn- temper-prepared [Ak expo options prepared]
  {:pre [(vector? Ak) (exact? expo) (map? options) (map? prepared)]}
  (let [result (exp-points (:values prepared) (:logs prepared) expo (:fuel options))]
    (if (:error result)
      {:status :indeterminate :errors [(:error result)]}
      (let [weights (lookup-matrix Ak (:weights result))
            Az (if (= expo 1) Ak (mapv normalise weights))
            certificate {:logA (:logA prepared) :w weights}
            check (check-tempered Ak expo certificate Az options)]
        (if (:valid check)
          {:status :ok :Az Az :certificate certificate}
          {:status :indeterminate :errors (:errors check)})))))

(defn temper-table
  "Produce an exact rational point table and QTemperCert. At one the
  distribution is unchanged, and at zero the result is uniform."
  [Ak expo options]
  {:pre [(map? options)]}
  (let [error (or (temper-options-error expo options)
                  (likelihood-error Ak)
                  (when-not (fuel? (:fuel options)) {:part :fuel}))]
    (if error
      {:status :refused :errors [error]}
      (let [prepared (prepared-likelihood Ak (:fuel options))]
        (if (:error prepared)
          {:status :indeterminate :errors [(:error prepared)]}
          (temper-prepared Ak expo options prepared))))))

(defn- rate-row [points logs reading delta dl]
  {:pre [(vector? points) (row-of? logs (count points)) (row-of? reading (count points))
         (exact? delta) (>= delta 0) (exact? dl) (>= dl 0)]}
  (let [width (count points)
        o 0]
    ^{:decreases (-' width o)}
    (loop [o o rate 0 slack 0]
      (if (= o width)
        {:rate rate :slack slack}
        (let [p (get points o)
              l (get logs o)
              gap (-' p (get reading o))
              twice-delta (*' 2 delta)
              bound (+' (*' (magnitude gap) dl)
                        (*' twice-delta (+' (magnitude l) dl)))]
          (recur (inc' o) (+' rate (*' gap l)) (+' slack bound)))))))

(defn- rate-time [certificate masses reading delta dl]
  {:pre [(map? certificate) (vector? (:Tz certificate))
         (row-of? masses (count (:Tz certificate))) (vector? reading)
         (exact? delta) (>= delta 0) (exact? dl) (>= dl 0)]}
  (let [points (:Tz certificate)
        n (count points)
        s 0]
    ^{:decreases (-' n s)}
    (loop [s s rate 0 slack 0]
      (if (= s n)
        {:rate rate :slack slack}
        (let [x (get masses s)
              row (rate-row (get points s) (get-in certificate [:temper :logA s])
                            reading delta dl)]
          (recur (inc' s) (+' rate (*' x (:rate row)))
                 (+' slack (*' (magnitude x) (:slack row)))))))))

(defn- rate-terms*
  [smoothed tables certificate delta dl]
  {:pre [(vector? smoothed) (vector? tables) (= (count smoothed) (count tables))
         (map? certificate) (vector? (:Tz certificate))
         (exact? delta) (>= delta 0) (exact? dl) (>= dl 0)]}
  (let [length (count tables)
        t 0]
    ^{:decreases (-' length t)}
    (loop [t t rate 0 slack 0]
      (if (= t length)
        {:increment rate :slack slack}
        (let [table (get tables t)
              masses (get smoothed t)]
          (if (and (true? (:rcvK table)) (some? masses))
            (let [term (rate-time certificate masses (:vecK table) delta dl)]
              (recur (inc' t) (+' rate (:rate term)) (+' slack (:slack term))))
            (recur (inc' t) rate slack)))))))

(defn- raw-rate* [initial smoothed tables certificate delta dl]
  {:pre [(map? initial) (exact? (:rate0 initial))]}
  (let [terms (rate-terms* smoothed tables certificate delta dl)]
    (assoc terms :rate (+' (:rate0 initial) (:increment terms)))))

(defn- precision-options-error [options]
  {:pre [(map? options)]}
  (let [eps (:epsilon options)
        delta (:delta options)
        dl (:delta-l options)
        bound (:exponent-bound options)]
    (or (temper-options-error 0 options)
        (cond
          (not (and (exact? eps) (>= eps 0))) {:part :epsilon_nonneg}
          (> delta eps) {:part :delta_le_epsilon}
          (> delta 1) {:part :delta_le_one}
          :else (let [factor (*' 4 (+' bound 1))]
                  (when (> (*' factor dl) delta) {:part :temper_budget}))))))

(defn- precision-settings-error [initial precision]
  {:pre [(map? initial) (map? precision)]}
  (cond
    (not (boolean? (:muted initial))) {:part :muted}
    (not (exact? (:rate0 initial))) {:part :rate0}
    (not (and (exact? (:floor precision)) (pos? (:floor precision)))) {:part :floor_pos}
    (not (and (exact? (:omega precision)) (pos? (:omega precision)) (<= (:omega precision) 1)))
    {:part :omega_unit}
    (not (and (exact? (:rate1 precision)) (pos? (:rate1 precision)))) {:part :rate1_pos}))

(defn- rate-source-error [smoothed tables states width]
  {:pre [(integer? states) (>= states 0) (integer? width) (>= width 0)]}
  (if (not (and (vector? smoothed) (vector? tables) (= (count smoothed) (count tables))))
    {:part :rate_shape}
    (let [length (count tables)
          t 0]
      ^{:decreases (-' length t)}
      (loop [t t]
        (when (< t length)
          (let [table (get tables t)
                masses (get smoothed t)]
            (cond
              (and (some? table) (not (and (map? table) (boolean? (:rcvK table)))))
              {:part :rcvK :t t}
              (and (some? table) (not (row-of? (:vecK table) width)))
              {:part :vecK :t t}
              (and (some? masses) (not (row-of? masses states))) {:part :smoothed :t t}
              :else (recur (inc' t)))))))))

(defn- rate-input-error [smoothed tables certificate]
  {:pre []}
  (let [Tz (:Tz certificate)
        dims (shape Tz)]
    (cond
      (not (and (map? certificate) (map? (:temper certificate))
                dims (matrix-of? Tz (first dims) (second dims))))
      {:part :precision_certificate_shape}
      (not (matrix-of? (get-in certificate [:temper :logA]) (first dims) (second dims)))
      {:part :logA_shape}
      :else (rate-source-error smoothed tables (first dims) (second dims)))))

(defn ^{:spec/lean "DarkTower.AIF.rateSlack"} rate-terms
  "Return the rate increment and slack. Nil trace slots retain their
  meaning as absent smoothing or an absent kind."
  [smoothed tables certificate delta dl]
  {:pre [(exact? delta) (>= delta 0) (exact? dl) (>= dl 0)]}
  (let [error (rate-input-error smoothed tables certificate)]
    (if error {:status :refused :errors [error]}
        (rate-terms* smoothed tables certificate delta dl))))

(defn ^{:spec/lean "DarkTower.AIF.qrateOf"} raw-rate
  "Add the initial rate once to the masked increment, retaining its slack."
  [initial smoothed tables certificate delta dl]
  {:pre [(exact? delta) (>= delta 0) (exact? dl) (>= dl 0)]}
  (let [error (or (when-not (map? initial) {:part :kind_table_shape})
                  (when-not (exact? (:rate0 initial)) {:part :rate0})
                  (rate-input-error smoothed tables certificate))]
    (if error {:status :refused :errors [error]}
        (raw-rate* initial smoothed tables certificate delta dl))))

(defn ^{:spec/lean "DarkTower.AIF.PrecisionSettings.carriedRate"} next-rate
  "Store the floored value itself, including when a tolerant checker would
  have accepted a slightly smaller rational. A muted rate is carried exactly."
  [initial precision]
  {:pre []}
  (let [error (cond
                (not (map? initial)) {:part :kind_table_shape}
                (not (map? precision)) {:part :precision_shape}
                (not (boolean? (:muted initial))) {:part :muted}
                (not (exact? (:rate0 initial))) {:part :rate0}
                (not (:muted initial))
                (let [field (some (fn [key] (when-not (exact? (get precision key)) key))
                                  [:rate :floor :omega :rate1])]
                  (when field {:part :precision_setting_shape :field field})))]
    (cond
      error {:status :refused :errors [error]}
      (:muted initial) (:rate0 initial)
      :else (max (:floor precision)
                 (+' (*' (:omega precision) (:rate precision))
                     (*' (-' 1 (:omega precision)) (:rate1 precision)))))))

(defn- check-active [initial precision terms eps]
  {:pre [(map? initial) (map? precision) (map? terms) (exact? eps) (>= eps 0)]}
  (let [rate (:rate precision)
        expected (:rate terms)
        slack (:slack terms)
        z (:zeta precision)]
    (cond
      (or (not (exact? rate)) (> (+' (magnitude (-' rate expected)) slack) eps))
      {:part :rate_eq :recorded rate :expected expected :slack slack}
      (> (magnitude (-' (*' z (max (:floor precision) rate)) 1)) eps)
      {:part :settled_eq :zeta z :rate rate}
      (or (not (exact? (:next precision)))
          (> (magnitude (-' (:next precision) (next-rate initial precision))) eps))
      {:part :next_eq :recorded (:next precision) :expected (next-rate initial precision)})))

(defn- precision-trace [initial smoothed tables]
  {:pre []}
  (if (and (true? (:muted initial)) (nil? smoothed) (nil? tables))
    {:smoothed [] :tables []}
    {:smoothed smoothed :tables tables}))

(defn ^{:spec/lean "DarkTower.AIF.QPrecision"} check-precision
  "Check the settled certificate. The active qrate check includes rateSlack.
  The tolerant next-rate clause accepts exactly the stated residual."
  [initial smoothed tables precision certificate options]
  {:pre [(map? options)]}
  (let [Ak (:Ak initial)
        budget-error (or (when-not (map? initial) {:part :kind_table_shape})
                         (when-not (map? precision) {:part :precision_shape})
                         (when-not (map? certificate) {:part :precision_certificate_shape})
                         (precision-options-error options))
        tempered (when-not budget-error
                   (check-tempered Ak (:zeta precision) (:temper certificate) (:Tz certificate) options))
        dims (shape Ak)
        trace (precision-trace initial smoothed tables)
        error (or budget-error (first (:errors tempered))
                  (precision-settings-error initial precision)
                  (rate-source-error (:smoothed trace) (:tables trace) (first dims) (second dims)))
        eps (:epsilon options)]
    (cond
      error (verdict error)
      (:muted initial)
      (verdict (cond
                 (not (exact? (:rate precision))) {:part :rate_shape}
                 (not (zero? (:zeta precision))) {:part :muted_zeta}
                 (not= (:next precision) (:rate0 initial)) {:part :muted_next}))
      :else
      (let [terms (raw-rate* initial (:smoothed trace) (:tables trace) certificate
                             (:delta options) (:delta-l options))]
        (verdict (check-active initial precision terms eps))))))

(defn- settled-candidate [initial observations settings options prepared z]
  {:pre [(map? initial) (map? observations) (map? settings)
         (map? options) (map? prepared) (exact? z)]}
  (let [tempered (temper-prepared (:Ak initial) z options prepared)]
    (if (not= :ok (:status tempered))
      tempered
      (let [certificate {:temper (:certificate tempered) :Tz (:Az tempered)}
            muted? (:muted initial)
            terms (if muted?
                    {:rate (:rate0 initial) :slack 0}
                    (raw-rate* initial (:smoothed observations) (:tables observations)
                              certificate (:delta options) (:delta-l options)))
            rate (:rate terms)
            precision (assoc (assoc settings :zeta z) :rate rate)
            saved (assoc precision :next (next-rate initial precision))
            error (when-not muted? (check-active initial saved terms (:epsilon options)))
            slack (:slack terms)]
        {:precision saved :certificate certificate :check (verdict error)
         :rate-bound [(-' rate slack) (+' rate slack)]}))))

(defn- settle-bracket [initial observations settings options prepared]
  {:pre [(map? initial) (map? observations) (map? settings) (map? options) (map? prepared)
         (exact? (:floor settings)) (pos? (:floor settings)) (fuel? (:bisect-fuel options))]}
  (let [left (:bisect-fuel options)
        floor (:floor settings)]
    ^{:decreases left}
    (loop [left left lo 0 hi (if (:muted initial) 0 (/ 1 floor))]
      (if (and (zero? left) (not (:muted initial)))
        {:status :indeterminate :reason :fuel :bracket [lo hi]}
        (let [z (midpoint lo hi)
              result (settled-candidate initial observations settings options prepared z)
              p (:precision result)
              rate-bound (:rate-bound result)]
          (cond
            (= :indeterminate (:status result))
            (assoc (assoc result :bracket [lo hi]) :reason :temper-certificate)
            (get-in result [:check :valid])
            (let [certificate (:certificate result)
                  check (check-precision initial (:smoothed observations) (:tables observations)
                                         p certificate options)]
              (if (:valid check)
                (assoc (assoc result :status :ok) :bracket [lo hi])
                {:status :indeterminate :reason :precision-check :errors (:errors check)
                 :bracket [lo hi]}))
            (< (*' z (max floor (second rate-bound))) 1)
            (recur (dec' left) z hi)
            (> (*' z (max floor (first rate-bound))) 1)
            (recur (dec' left) lo z)
            :else {:status :indeterminate :reason :uncertain-sign :bracket [lo hi]
                   :errors (get-in result [:check :errors])}))))))

(defn settle
  "Bisect only on signs certified by the rate enclosure. With nonnegative
  smoothed masses the active root is unique. Signed masses may lead to an
  :indeterminate result. The returned precision passes check-precision."
  [initial smoothed tables settings options]
  {:pre [(map? options)]}
  (let [Ak (:Ak initial)
        dims (shape Ak)
        trace (precision-trace initial smoothed tables)
        error (or (when-not (map? initial) {:part :kind_table_shape})
                  (when-not (map? settings) {:part :precision_shape})
                  (precision-options-error options) (likelihood-error Ak)
                  (precision-settings-error initial settings)
                  (when-not (and (fuel? (:fuel options)) (fuel? (:bisect-fuel options)))
                    {:part :fuel})
                  (rate-source-error (:smoothed trace) (:tables trace) (first dims) (second dims)))]
    (if error
      {:status :refused :errors [error]}
      (let [prepared (prepared-likelihood Ak (:fuel options))]
        (if (:error prepared)
          {:status :indeterminate :reason :temper-certificate
           :errors [(:error prepared)]
           :bracket [0 (if (:muted initial) 0 (/ 1 (:floor settings)))]}
          (settle-bracket initial trace settings options prepared))))))

(defn- outcome-error [outcome width]
  {:pre [(integer? width) (pos? width)]}
  (when-not (and (integer? outcome) (>= outcome 0) (< outcome width))
    {:part :obsK :recorded outcome :outcomes width}))

(defn ^{:spec/lean "DarkTower.AIF.oneIndices"} one-indices
  [outcome width]
  {:pre [(integer? width) (pos? width)]}
  (let [error (outcome-error outcome width)]
    (if error {:status :refused :errors [error]}
        {:tagged [0 outcome] :whole [outcome] :whole-inverse outcome})))

(defn- point-vector [outcome width]
  {:pre [(integer? width) (pos? width) (integer? outcome) (>= outcome 0) (< outcome width)]}
  (mapv (fn [i] (if (= i outcome) 1 0)) (range width)))

(defn point-reading
  "Prepare a point for the live step. The run producer adds the kernel logs."
  [Az reading]
  {:pre []}
  (let [dims (shape Az)
        width (second dims)
        o (:value reading)]
    (cond
      (= :could-not-say (:kind reading)) {:status :refused :errors [{:part :could-not-say}]}
      (not (and dims (matrix-of? Az (first dims) width)))
      {:status :refused :errors [{:part :input_shape}]}
      (not (and (= :said (:kind reading)) (integer? o) (>= o 0) (< o width)))
      {:status :refused :errors [{:part :point_reading}]}
      :else
      (let [point (point-vector o width)]
        {:status :ok :table {:Az Az :rcvK true :vecK point :obsK o}
         :receipt {:kind :soft :K Az :xi point :l point
                   :likelihood (mapv (fn [row] (get row o)) Az)}}))))

(defn ^{:spec/lean "DarkTower.AIF.oneReceipt"} point-input
  "Build the stored soft receipt and its one-kind observation fields.
  logK is supplied by the existing soft likelihood certificate producer."
  [Az logK reading]
  {:pre []}
  (let [dims (shape Az)]
    (cond
      (= :could-not-say (:kind reading)) {:status :refused :errors [{:part :could-not-say}]}
      (not (and dims (matrix-of? logK (first dims) (second dims))))
      {:status :refused :errors [{:part :input_shape}]}
      :else
      (let [result (point-reading Az reading)]
        (if (= :ok (:status result))
          (assoc result :receipt (assoc (:receipt result) :logK logK))
          result)))))

(defn- points? [table width]
  {:pre [(map? table) (integer? width) (pos? width)]}
  (let [o (:obsK table)]
    (and (integer? o) (>= o 0) (< o width) (= (:vecK table) (point-vector o width)))))

(defn ^{:spec/lean "DarkTower.AIF.QVectors"} check-vectors [table width]
  {:pre [(integer? width) (pos? width)]}
  (let [v (:vecK table)
        mask (:rcvK table)
        outcome (outcome-error (:obsK table) width)]
    (verdict
     (cond
       (not (map? table)) {:part :kind_table_shape}
       outcome outcome
       (not (boolean? mask)) {:part :rcvK}
       (not (row-of? v width)) {:part :vecK_shape}
       (and mask (some neg? v)) {:part :vecK_nonneg}
       (and (not mask) (not (every? zero? v))) {:part :vecK_unreceived}))))

(defn- row-distance-error [actual expected delta field]
  {:pre [(vector? expected) (every? exact? expected) (exact? delta) (keyword? field)]}
  (let [width (count expected)
        o 0]
    (if (not (row-of? actual width))
      {:part field :shape true}
      ^{:decreases (-' width o)}
      (loop [o o]
        (when (< o width)
          (let [x (get actual o) y (get expected o)]
            (if (> (magnitude (-' x y)) delta)
              {:part field :outcome o :recorded x :expected y}
              (recur (inc' o)))))))))

(defn- matrix-distance-error [actual expected delta field]
  {:pre [(vector? expected) (every? vector? expected) (exact? delta) (keyword? field)]}
  (let [states (count expected)
        s 0]
    (if (not (and (vector? actual) (= states (count actual))))
      {:part field :shape true}
      ^{:decreases (-' states s)}
      (loop [s s]
        (when (< s states)
          (let [error (row-distance-error (get actual s) (get expected s) delta field)]
            (if error (assoc error :state s) (recur (inc' s)))))))))

(defn ^{:spec/lean "DarkTower.AIF.QInputStored"} check-input
  "The single-kind QInputAt/QInputStored check. QSoftLik checks the
  receipt's separate likelihood and logK equations in the ordinary run."
  [table receipt delta]
  {:pre [(exact? delta)]}
  (let [Az (:Az table)
        dims (shape Az)
        width (second dims)]
    (verdict
     (cond
       (not (map? table)) {:part :kind_table_shape}
       (= :could-not-say (:kind receipt)) {:part :could-not-say}
       (not= :soft (:kind receipt)) {:part :received_needs_soft}
       (not (and dims (matrix-of? Az (first dims) width))) {:part :Az_shape}
       :else
       (or (outcome-error (:obsK table) width)
           (matrix-distance-error (:K receipt) Az delta :input_kernel)
           (when-not (and (row-of? (:xi receipt) width) (row-of? (:vecK table) width)
                          (= (:xi receipt) (:vecK table))) {:part :input_xi})
           (when (or (not (row-of? (:l receipt) width))
                     (and (points? table width) (not= (:l receipt) (:vecK table))))
             {:part :input_whole_vector})
           (when-not (matrix-of? (:logK receipt) (first dims) width) {:part :input_logK_shape})
           (when-not (row-of? (:likelihood receipt) (first dims)) {:part :input_likelihood_shape}))))))

(defn- q-dist? [row delta]
  {:pre [(exact? delta)]}
  (and (vector? row) (every? exact? row) (not (some neg? row))
       (<= (magnitude (-' (reduce +' 0 row) 1)) delta)))

(defn- preference-error [rows preference delta]
  {:pre [(vector? preference) (exact? delta)]}
  (if (not (and (vector? rows) (seq rows)))
    {:part :flatten_C :shape true}
    (let [length (count rows)
          t 0]
      ^{:decreases (-' length t)}
      (loop [t t]
        (when (< t length)
          (let [error (row-distance-error (get rows t) preference delta :flatten_C)]
            (if error (assoc error :preference-step t) (recur (inc' t)))))))))

(defn- preference-count-error [step length]
  {:pre [(map? step) (integer? length) (pos? length)]}
  (let [rows (:C step)]
    (when-not (and (vector? rows) (= (count rows) length))
      {:part :flatten_C :shape true :expected-rows length
       :recorded-rows (when (vector? rows) (count rows))})))

(defn- policy-preference-error [step]
  {:pre [(map? step)]}
  (when (contains? step :policy)
    (let [policies (:policy step)]
      (cond
        (not (and (vector? policies) (every? vector? policies))) {:part :policy_shape}
        (seq policies)
        (let [horizon (count (first policies))]
          (if (every? (fn [policy] (= (count policy) horizon)) policies)
            (preference-count-error step (inc' horizon))
            {:part :policy_shape}))))))

(defn ^{:spec/lean "DarkTower.AIF.QFlattens"} check-flattened
  "Check H+1 preference rows if a policy row gives H. A projection with
  no policy row checks only the supplied rows. check-trial-kinds knows
  the horizon from the record's step slots and always checks their count."
  [table certificate step options]
  {:pre [(map? options)]}
  (let [Ak (:Ak table)
        Az (:Az table)
        Ck (:Ck table)
        delta (:delta options)
        z (:zeta table)
        rate0 (:rate0 table)
        muted (:muted table)
        shape-error (cond (not (map? table)) {:part :kind_table_shape}
                          (not (map? step)) {:part :step_shape})
        tempered (when-not shape-error (check-tempered Ak z certificate Az options))
        width (second (shape Ak))]
    (verdict
     (or shape-error (first (:errors tempered))
         (outcome-error (:obsK table) width)
         (policy-preference-error step)
         (cond
           (> delta 1) {:part :delta_le_one}
           (let [factor (*' 4 (+' (:exponent-bound options) 1))]
             (> (*' factor (:delta-l options)) delta)) {:part :temper_budget}
           (not (every? (fn [row] (q-dist? row delta)) Ak)) {:part :Ak_distribution}
           (not (and (row-of? Ck width) (q-dist? Ck delta) (every? pos? Ck)))
           {:part :Ck_distribution}
           (not (row-of? (:vecK table) width)) {:part :vecK_shape}
           (not (boolean? muted)) {:part :muted}
           (not (exact? rate0)) {:part :rate0}
           (and muted (not (zero? z))) {:part :prior_zeta}
           (and (not muted)
                (not (and (exact? rate0) (pos? rate0)
                          (<= (magnitude (-' (*' z rate0) 1)) delta)))) {:part :prior_zeta}
           :else
           (or (matrix-distance-error (:A step) Az delta :flatten_A)
               (preference-error (:C step) Ck delta)
               (when (and (points? table width) (not= (:obs step) (:obsK table)))
                 {:part :flatten_obs})))))))

(def ^:private same-kind-fields [:Ak :zeta :rate0 :muted :Ck])

(defn- same-kind-error [initial table]
  {:pre [(map? initial) (map? table)]}
  (let [field (some (fn [k] (when (not= (get initial k) (get table k)) k)) same-kind-fields)]
    (when field {:part :kind_same :field field})))

(defn- kind-step-error [initial table step receipt flatten options length]
  {:pre [(map? initial) (map? table) (or (nil? step) (map? step)) (map? options)
         (integer? length) (pos? length)]}
  (let [width (second (shape (:Ak initial)))]
    (or (same-kind-error initial table)
        (first (:errors (check-vectors table width)))
        (cond
          (= :could-not-say (:kind receipt)) {:part :could-not-say}
          (and step (:rcvK table))
          (first (:errors (check-input table receipt (:delta options)))))
        (when (not= (= :nothing (:kind receipt)) (not (:rcvK table))) {:part :kind_mask})
        (when step
          (or (preference-count-error step length)
              (first (:errors (check-flattened table flatten step options))))))))

(defn ^{:spec/lean "DarkTower.AIF.QTrialKinds"} check-trial-kinds
  "The kind-side clauses. The engine's QRunValid remains a separate check."
  [record initial tables precision certificates options]
  {:pre [(map? options)]}
  (let [steps (:step record)
        receipts (:rcv record)
        stop (:stop record)
        flatten (:flatten certificates)
        width (second (shape (:Ak initial)))
        budget-error (or (when-not (map? record) {:part :record_shape})
                         (when-not (map? initial) {:part :kind_table_shape})
                         (when-not (map? precision) {:part :precision_shape})
                         (when-not (map? certificates) {:part :kind_certificates_shape})
                         (precision-options-error options)
                         (when (and width (contains? initial :obsK))
                           (outcome-error (:obsK initial) width)))]
    (cond
      budget-error (verdict budget-error)
      (> (*' 5 (:delta options)) (:epsilon options)) (verdict {:part :kind_budget})
      (nil? (shape (:Ak initial))) (verdict {:part :Ak_shape})
      (not (and (vector? steps) (vector? tables) (vector? receipts) (vector? flatten)
                (= (count steps) (count tables)) (= (count steps) (count receipts))
                (= (count steps) (count flatten)) (integer? stop) (>= stop 0)
                (< stop (count steps)))) (verdict {:part :kind_steps_shape})
      :else
      (let [length (count tables)
            t 0]
        ^{:decreases (-' length t)}
        (loop [t t]
          (if (= t length)
            (check-precision initial (:smoothed record) tables precision
                             (:precision certificates) options)
            (let [table (get tables t)
                  step (get steps t)
                  receipt (get receipts t)
                  slot (get flatten t)
                  error (cond
                          (not= (<= t stop) (some? table)) {:part :kind_step_iff}
                          (and (some? step) (not (map? step))) {:part :step_shape}
                          (and (some? receipt) (not (map? receipt))) {:part :receipt_shape}
                          (and (some? slot) (not (map? slot)) (or (nil? table) (nil? step)))
                          {:part :temper_shape}
                          (nil? table) nil
                          (not (map? table)) {:part :kind_steps_shape}
                          :else (kind-step-error initial table step receipt slot options length))]
              (if error (verdict (assoc error :t t)) (recur (inc' t))))))))))

(defn- positive-count-row? [row width]
  {:pre [(integer? width) (>= width 0)]}
  (and (row-of? row width) (every? pos? row)))

(defn- counts-shape-error [record counts states width]
  {:pre [(map? record) (map? counts) (integer? states) (pos? states)
         (integer? width) (pos? width)]}
  (let [before (:aBefore counts)
        after (:aAfter counts)
        e (:eBefore record)]
    (cond
      (not (and (matrix-of? before states width)
                (every? (fn [row] (every? pos? row)) before))) {:part :aBefore_pos}
      (not (and (matrix-of? after states width)
                (every? (fn [row] (every? pos? row)) after))) {:part :aAfter_pos}
      (not (positive-count-row? (:cBefore counts) width)) {:part :cBefore_pos}
      (not (positive-count-row? (:cAfter counts) width)) {:part :cAfter_pos}
      (not (positive-count-row? (:dBefore record) states)) {:part :dBefore_pos}
      (not (and (vector? e) (every? exact? e) (not (some neg? e)))) {:part :eBefore_nonneg})))

(def ^:private eta-fields [:etaA :etaC :etaE])
(def ^:private omega-fields [:omegaA :omegaC :omegaD :omegaE])

(defn- count-rates-error [record]
  {:pre [(map? record)]}
  (let [eta (some (fn [key]
                   (let [x (get record key)] (when-not (and (exact? x) (>= x 0)) key))) eta-fields)
        omega (some (fn [key]
                     (let [x (get record key)]
                       (when-not (and (exact? x) (pos? x) (<= x 1)) key))) omega-fields)]
    (cond eta {:part :eta_nonneg :field eta}
          omega {:part :omega_unit :field omega})))

(defn- e-values [step]
  {:pre [(map? step)]}
  (when (vector? (:E step)) (mapv (fn [weight] (:value weight)) (:E step))))

(defn- count-step-error [steps handed? d e delta]
  {:pre [(vector? steps) (boolean? handed?) (vector? d) (vector? e) (exact? delta)]}
  (let [length (count steps)
        t 0]
    ^{:decreases (-' length t)}
    (loop [t t]
      (when (< t length)
        (let [step (get steps t)
              error (when step
                      (or (when-not handed? (row-distance-error (:D step) d delta :model_D))
                          (when (not= (e-values step) e) {:part :model_E})))]
          (if error (assoc error :t t) (recur (inc' t))))))))

(defn- stored-mass [smoothed t s]
  {:pre [(vector? smoothed) (integer? t) (>= t 0) (or (nil? s) (integer? s))]}
  (if (nil? s) 1 (if (nil? (get smoothed t)) 0 (get-in smoothed [t s]))))

(defn- observed-count [tables smoothed s o]
  {:pre [(vector? tables) (vector? smoothed) (or (nil? s) (integer? s))
         (integer? o) (>= o 0)]}
  (let [length (count tables)
        t 0]
    ^{:decreases (-' length t)}
    (loop [t t total 0]
      (if (= t length)
        total
        (let [table (get tables t)]
          (recur (inc' t)
                 (if (true? (:rcvK table))
                   (+' total (*' (get (:vecK table) o) (stored-mass smoothed t s)))
                   total)))))))

(defn- next-kind-row [before data source eta omega]
  {:pre [(vector? before) (map? data) (or (nil? source) (integer? source))
         (exact? eta) (exact? omega)]}
  (let [width (count before)
        o 0]
    ^{:decreases (-' width o)}
    (loop [o o row []]
      (if (= o width)
        row
        (let [mass (observed-count (:tables data) (:smoothed data) source o)
              value (+' (*' omega (get before o)) (*' eta mass))]
          (recur (inc' o) (conj row value)))))))

(defn- after-row [before observation eta omega]
  {:pre [(vector? before) (row-of? observation (count before)) (exact? eta) (exact? omega)]}
  (let [width (count before)
        i 0]
    ^{:decreases (-' width i)}
    (loop [i i row []]
      (if (= i width)
        row
        (let [value (+' (*' omega (get before i)) (*' eta (get observation i)))]
          (recur (inc' i) (conj row value)))))))

(defn- count-update-error [record counts tables states delta]
  {:pre [(map? record) (map? counts) (vector? tables) (integer? states) (pos? states)
         (exact? delta)]}
  (let [data {:tables tables :smoothed (:smoothed record)}
        learner {:before (:aBefore counts) :eta (:etaA record) :omega (:omegaA record)}
        expected-a (mapv (fn [s] (next-kind-row (get (:before learner) s) data s
                                               (:eta learner) (:omega learner)))
                         (range states))
        terminal (get (:step record) (:stop record))
        posterior (:posterior terminal)
        e (:eBefore record)]
    (or (matrix-distance-error (:aAfter counts) expected-a delta :a_after)
        (row-distance-error (:cAfter counts)
                            (next-kind-row (:cBefore counts) data nil (:etaC record) (:omegaC record))
                            delta :c_after)
        (row-distance-error (:dAfter record)
                            (after-row (:dBefore record)
                                       (or (get (:smoothed record) 0) (vec (repeat states 0)))
                                       1 (:omegaD record))
                            delta :d_after)
        (when terminal
          (if (not (row-of? posterior (count e)))
            {:part :e_after :shape true}
            (row-distance-error (:eAfter record)
                                (after-row e posterior (:etaE record) (:omegaE record))
                                delta :e_after))))))

(defn ^{:spec/lean "DarkTower.AIF.QTrialRecord.QKindCounts"} check-kind-counts
  "Check one kind's count side table and the shared d/e counts. For a
  missing or unreceived kind the count statistic is zero."
  [record initial tables counts delta]
  {:pre []}
  (let [Ak (:Ak initial)
        dims (shape Ak)
        states (first dims)
        width (second dims)]
    (verdict
     (cond
       (not (and (exact? delta) (>= delta 0))) {:part :delta_nonneg}
       (not (map? record)) {:part :record_shape}
       (not (map? initial)) {:part :kind_table_shape}
       (not (map? counts)) {:part :kind_counts_shape}
       (not (and dims (matrix-of? Ak states width))) {:part :Ak_shape}
       (not (and (vector? (:step record))
                 (every? (fn [step] (or (nil? step) (map? step))) (:step record)))) {:part :steps_shape}
       (not (and (vector? tables) (= (count tables) (count (:step record))))) {:part :rate_shape}
       (and (some? (:dHanded record)) (not (row-of? (:dHanded record) states))) {:part :dHanded_shape}
       (not (and (integer? (:stop record)) (>= (:stop record) 0)
                 (< (:stop record) (count (:step record))))) {:part :stop}
       :else
       (or (counts-shape-error record counts states width)
           (count-rates-error record)
           (rate-source-error (:smoothed record) tables states width)
           (matrix-distance-error Ak (mapv normalise (:aBefore counts)) delta :model_Ak)
           (row-distance-error (:Ck initial) (normalise (:cBefore counts)) delta :model_Ck)
           (count-step-error (:step record) (some? (:dHanded record))
                             (normalise (:dBefore record)) (:eBefore record) delta)
           (count-update-error record counts tables states delta))))))
