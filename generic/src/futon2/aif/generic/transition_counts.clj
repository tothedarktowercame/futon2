(ns futon2.aif.generic.transition-counts
  "Exact transition concentrations beside QTrialRecord. Rewind recorded
  policies and use their stop posterior and adjacent smoothed marginals.")

(defn- exact-rational? [x]
  {:pre []}
  (or (integer? x) (ratio? x)))

(defn- exact-row? [row width]
  {:pre [(integer? width) (>= width 0)]}
  (and (vector? row) (= width (count row)) (every? exact-rational? row)))

(defn- fault [part move source successor]
  {:pre [(keyword? part)]}
  {:part part :move move :source source :successor successor})

(defn- row-error [row field move source width positive?]
  {:pre [(keyword? field) (integer? width) (>= width 0) (boolean? positive?)]}
  (if (not (and (vector? row) (= width (count row))))
    (fault field move source nil)
    (let [z 0]
      ^{:decreases (-' width z)}
      (loop [z z]
        (when (< z width)
          (let [x (get row z)]
            (if (and (exact-rational? x) (or (not positive?) (pos? x)))
              (recur (inc' z))
              (fault field move source z))))))))

(defn- matrix-error [matrix field move width positive?]
  {:pre [(keyword? field) (integer? width) (>= width 0) (boolean? positive?)]}
  (if (not (and (vector? matrix) (= width (count matrix))))
    (fault field move nil nil)
    (let [s 0]
      ^{:decreases (-' width s)}
      (loop [s s]
        (when (< s width)
          (let [error (row-error (get matrix s) field move s width positive?)]
            (if error error (recur (inc' s)))))))))

(defn tensor-error
  "Name the first bad dimension or cell in move/source/successor order."
  [tensor field moves states positive?]
  {:pre [(keyword? field) (integer? moves) (>= moves 0)
         (integer? states) (>= states 0) (boolean? positive?)]}
  (if (not (and (vector? tensor) (= moves (count tensor))))
    (fault field nil nil nil)
    (let [u 0]
      ^{:decreases (-' moves u)}
      (loop [u u]
        (when (< u moves)
          (let [error (matrix-error (get tensor u) field u states positive?)]
            (if error error (recur (inc' u)))))))))

(defn rates-error [eta omega]
  {:pre []}
  (cond
    (not (and (exact-rational? eta) (>= eta 0))) {:part :etaB}
    (not (and (exact-rational? omega) (pos? omega) (<= omega 1))) {:part :omegaB}))

(defn- divide-row [row total]
  {:pre [(vector? row) (every? exact-rational? row) (exact-rational? total) (not (zero? total))]}
  (mapv (fn [x] (/ x total)) row))

(defn- positive-row-law [row]
  {:pre [(vector? row) (seq row) (every? exact-rational? row) (every? pos? row)]}
  (divide-row row (reduce +' 0 row)))

(defn- move-law [matrix]
  {:pre [(vector? matrix)]}
  (mapv positive-row-law matrix))

(defn normalise-b
  "Normalize the positive rows of the supplied before counts."
  [before]
  {:pre [(vector? before)]}
  (mapv move-law before))

(defn- backward-mass [row prior successor filtered width]
  {:pre [(vector? prior) (vector? successor) (exact-rational? filtered)
         (integer? width) (>= width 0)
         (<= width (count prior)) (<= width (count successor))]}
  (let [z 0]
    ^{:decreases (-' width z)}
    (loop [z z total 0]
      (if (= z width)
        (*' filtered total)
        (let [mass (get prior z)
              term (if (zero? mass) 0 (*' (get row z) (/ (get successor z) mass)))]
          (recur (inc' z) (+' total term)))))))

(defn ^{:spec/lean "DarkTower.AIF.backOne"} backward-one
  "Rewind over the source filter's state indices. Zero-prior terms never
  read a transition cell. The transition checker admits square exact laws."
  [matrix filtered prior successor]
  {:pre [(vector? filtered) (every? exact-rational? filtered)
         (vector? prior) (vector? successor) (vector? matrix)
         (<= (count filtered) (count prior)) (<= (count filtered) (count successor))]}
  (let [width (count filtered)
        s 0
        raw ^{:decreases (-' width s)}
        (loop [s s result []]
          (if (= s width)
            result
            (recur (inc' s)
                   (conj result (backward-mass (get matrix s) prior successor
                                               (get filtered s) width)))))
        total (reduce +' 0 raw)]
    (when-not (zero? total)
      (divide-row raw total))))

(defn- rewind [steps t policy-index successor states]
  {:pre [(vector? steps) (integer? t) (<= 0 t) (< (inc' t) (count steps))
         (integer? policy-index) (>= policy-index 0)
         (integer? states) (>= states 0) (exact-row? successor states)]}
  (let [source (get steps t)
        move (get-in source [:policy policy-index t])
        matrices (:B source)
        filtered (get-in source [:belief policy-index])
        prior (get-in steps [(inc' t) :priorUnder policy-index])]
    (when (and (vector? matrices) (integer? move) (<= 0 move) (< move (count matrices))
               (exact-row? filtered states) (exact-row? prior states)
               (nil? (matrix-error (get matrices move) :B move states false)))
      (backward-one (get matrices move) filtered prior successor))))

(defn ^{:spec/lean "DarkTower.AIF.QTrialRecord.smoothAt"} smoothed-path
  "Time-indexed path for one policy. Missing terminal belief or a failed
  rewind leaves nil at the affected times, while a valid suffix is retained."
  [steps stop policy-index states]
  {:pre [(vector? steps) (integer? stop) (<= 0 stop) (< stop (count steps))
         (integer? policy-index) (>= policy-index 0) (integer? states) (>= states 0)]}
  (let [terminal (get-in steps [stop :belief policy-index])
        empty-path (vec (repeat (inc' stop) nil))
        t stop]
    (if (not (exact-row? terminal states))
      empty-path
      ^{:decreases t}
      (loop [t t successor terminal path (assoc empty-path stop terminal)]
        (if (zero? t)
          path
          (let [k (dec' t)
                belief (rewind steps k policy-index successor states)]
            (if (nil? belief) path (recur k belief (assoc path k belief)))))))))

(defn- prefix-error [steps stop]
  {:pre [(vector? steps) (integer? stop) (<= 0 stop) (< stop (count steps))]}
  (let [length (count steps)
        t 0]
    ^{:decreases (-' length t)}
    (loop [t t]
      (when (< t length)
        (if (if (<= t stop) (map? (get steps t)) (nil? (get steps t)))
          (recur (inc' t))
          {:part :step_iff :t t})))))

(defn- move-row-valid? [row horizon moves]
  {:pre [(integer? horizon) (>= horizon 0) (integer? moves) (>= moves 0)]}
  (and (vector? row) (= horizon (count row))
       (every? (fn [u] (and (integer? u) (<= 0 u) (< u moves))) row)))

(defn- collect-paths [steps stop states moves]
  {:pre [(vector? steps) (integer? stop) (<= 0 stop) (< stop (count steps))
         (integer? states) (> states 0) (integer? moves) (> moves 0)]}
  (let [terminal (get steps stop)
        weights (:posterior terminal)
        policies (:policy terminal)]
    (if (not (and (vector? policies) (exact-row? weights (count policies))))
      {:error {:part :paths}}
      (let [n (count policies)
            p 0]
        ^{:decreases (-' n p)}
        (loop [p p paths []]
          (if (= p n)
            {:paths paths :policies policies :weights weights :stop stop :states states :moves moves}
            (let [weight (get weights p)]
              (cond
                (neg? weight) {:error {:part :paths :policy p :value weight}}
                (not (move-row-valid? (get policies p) (dec' (count steps)) moves))
                {:error {:part :policy :t stop :policy p}}
                (zero? weight) (recur (inc' p) (conj paths nil))
                :else
                (let [path (smoothed-path steps stop p states)]
                  (if (nil? (first path))
                    {:error {:part :paths :policy p :t (dec' (count (take-while nil? path)))}}
                    (recur (inc' p) (conj paths path))))))))))))

(defn- policy-count-at [data t u s z]
  {:pre [(map? data) (vector? (:weights data)) (integer? t) (<= 0 t) (< t (:stop data))
         (integer? u) (integer? s) (integer? z)]}
  (let [weights (:weights data)
        n (count weights)
        p 0]
    ^{:decreases (-' n p)}
    (loop [p p total 0]
      (if (= p n)
        total
        (let [w (get weights p)]
          (recur (inc' p)
                 (if (and (pos? w) (= u (get-in data [:policies p t])))
                   (let [pair-mass (*' (get-in data [:paths p t s])
                                       (get-in data [:paths p (inc' t) z]))]
                     (+' total (*' w pair-mass)))
                   total)))))))

(defn ^{:spec/lean "DarkTower.AIF.QTrialRecord.transitionCount"} transition-count
  [data u s z]
  {:pre [(map? data) (integer? (:stop data)) (>= (:stop data) 0)
         (integer? u) (integer? s) (integer? z)]}
  (let [stop (:stop data)
        t 0]
    ^{:decreases (-' stop t)}
    (loop [t t total 0]
      (if (= t stop)
        total
        (recur (inc' t) (+' total (policy-count-at data t u s z)))))))

(defn- updated-row [before data u s eta omega]
  {:pre [(vector? before) (map? data) (integer? u) (integer? s)
         (exact-rational? eta) (exact-rational? omega)]}
  (let [width (count before)
        z 0]
    ^{:decreases (-' width z)}
    (loop [z z row []]
      (if (= z width)
        row
        (let [cell (+' (*' omega (get before z)) (*' eta (transition-count data u s z)))]
          (recur (inc' z) (conj row cell)))))))

(defn- updated-move [before data u eta omega]
  {:pre [(vector? before) (map? data) (integer? u) (exact-rational? eta) (exact-rational? omega)]}
  (let [width (count before)
        s 0]
    ^{:decreases (-' width s)}
    (loop [s s matrix []]
      (if (= s width)
        matrix
        (recur (inc' s)
               (conj matrix (updated-row (get before s) data u s eta omega)))))))

(defn- updated-counts [before data eta omega]
  {:pre [(vector? before) (map? data) (exact-rational? eta) (exact-rational? omega)]}
  (let [moves (count before)
        u 0]
    ^{:decreases (-' moves u)}
    (loop [u u tensor []]
      (if (= u moves)
        tensor
        (recur (inc' u)
               (conj tensor (updated-move (get before u) data u eta omega)))))))

(defn- row-residual [actual expected delta field u s]
  {:pre [(vector? expected) (exact-row? actual (count expected)) (exact-rational? delta)
         (keyword? field) (integer? u) (integer? s)]}
  (let [width (count expected)
        z 0]
    ^{:decreases (-' width z)}
    (loop [z z]
      (when (< z width)
        (let [x (get actual z)
              y (get expected z)
              gap (-' x y)
              magnitude (if (neg? gap) (-' gap) gap)]
          (if (> magnitude delta)
            (assoc (assoc (fault field u s z) :recorded x) :expected y)
            (recur (inc' z))))))))

(defn- matrix-residual [actual expected delta field u]
  {:pre [(vector? actual) (vector? expected) (= (count actual) (count expected))
         (exact-rational? delta) (keyword? field) (integer? u)]}
  (let [width (count expected)
        s 0]
    ^{:decreases (-' width s)}
    (loop [s s]
      (when (< s width)
        (let [error (row-residual (get actual s) (get expected s) delta field u s)]
          (if error error (recur (inc' s))))))))

(defn- tensor-residual [actual expected delta field]
  {:pre [(vector? actual) (vector? expected) (= (count actual) (count expected))
         (exact-rational? delta) (keyword? field)]}
  (let [moves (count expected)
        u 0]
    ^{:decreases (-' moves u)}
    (loop [u u]
      (when (< u moves)
        (let [error (matrix-residual (get actual u) (get expected u) delta field u)]
          (if error error (recur (inc' u))))))))

(defn- laws-error [steps stop law states delta]
  {:pre [(vector? steps) (integer? stop) (<= 0 stop) (< stop (count steps))
         (vector? law) (integer? states) (>= states 0) (exact-rational? delta) (>= delta 0)]}
  (let [t 0]
    ^{:decreases (-' (inc' stop) t)}
    (loop [t t]
      (when (<= t stop)
        (let [recorded (get-in steps [t :B])
              shape (tensor-error recorded :model_B (count law) states false)
              error (or shape (tensor-residual recorded law delta :model_B))]
          (if error (assoc error :t t) (recur (inc' t))))))))

(defn- transition-input [record before eta omega delta]
  {:pre [(map? record)]}
  (let [steps (:step record)
        stop (:stop record)
        first-step (when (vector? steps) (first steps))
        b (:B first-step)
        d (:D first-step)]
    (cond
      (not (and (exact-rational? delta) (>= delta 0))) {:error {:part :delta_nonneg}}
      (not (and (vector? steps) (integer? stop) (<= 0 stop) (< stop (count steps))))
      {:error {:part :stop}}
      (not (and (vector? b) (seq b) (vector? d) (seq d)))
      {:error {:part :model_B :t 0}}
      :else
      (let [moves (count b)
            states (count d)
            error (or (prefix-error steps stop)
                      (tensor-error before :bBefore_pos moves states true)
                      (rates-error eta omega)
                      (laws-error steps stop (normalise-b before) states delta))]
        (if error {:error error} (collect-paths steps stop states moves))))))

(defn ^{:spec/lean "DarkTower.AIF.Concentrations.runTransitions"} make-table
  "Produce the side table, or name the failed calculation."
  [record before eta omega]
  {:pre [(map? record)]}
  (let [data (transition-input record before eta omega 0)
        error (:error data)]
    (if error
      {:status :refused :reason :transitions :errors [error]}
      {:bBefore before :bAfter (updated-counts before data eta omega)
       :etaB eta :omegaB omega})))

(defn ^{:spec/lean "DarkTower.AIF.QTrialRecord.checkTransitions"} check-table
  "Check the transition clauses alone at delta. No saved mixtures or
  producer-supplied paths participate in this replay."
  [record table delta]
  {:pre [(map? record)]}
  (if (not (map? table))
    {:valid false :errors [{:part :transition-table}]}
    (let [before (:bBefore table)
          after (:bAfter table)
          eta (:etaB table)
          omega (:omegaB table)
          data (transition-input record before eta omega delta)
          error (or (:error data)
                    (tensor-error after :bAfter_pos (:moves data) (:states data) true)
                    (tensor-residual after (updated-counts before data eta omega) delta :b_after))]
      {:valid (nil? error) :errors (if error [error] [])})))

(defn- grid-scale [p]
  {:pre [(integer? p) (>= p 0)]}
  (let [left p]
    ^{:decreases left}
    (loop [left left base 2 scale 1]
      (cond
        (zero? left) scale
        (= left 1) (*' scale base)
        :else (recur (quot left 2) (*' base base)
                     (if (odd? left) (*' scale base) scale))))))

(defn- round-cell [scale q]
  {:pre [(integer? scale) (pos? scale) (exact-rational? q) (pos? q)]}
  (let [scaled (*' scale q)]
    (if (integer? scaled)
      q
      (/ (inc' (quot (numerator scaled) (denominator scaled))) scale))))

(defn- round-row [scale row]
  {:pre [(integer? scale) (pos? scale) (vector? row)]}
  (mapv (fn [x] (round-cell scale x)) row))

(defn- round-matrix [scale matrix]
  {:pre [(integer? scale) (pos? scale) (vector? matrix)]}
  (mapv (fn [row] (round-row scale row)) matrix))

(defn ^{:spec/lean "DarkTower.AIF.QTransitions.carries"} seam-error
  "Return the first seam fault, or nil. A nil p means exact carry.
  The two side tables have already been checked against their runs."
  [left right p]
  {:pre [(or (nil? left) (map? left)) (or (nil? right) (map? right))
         (or (nil? p) (and (integer? p) (>= p 0)))]}
  (cond
    (and (nil? left) (nil? right)) nil
    (or (nil? left) (nil? right)) {:part :transition-mode}
    (not= (:etaB left) (:etaB right)) {:part :etaB}
    (not= (:omegaB left) (:omegaB right)) {:part :omegaB}
    :else
    (let [after (:bAfter left)
          before (:bBefore right)
          states (count (first after))
          shape (tensor-error before :bBefore (count after) states true)]
      (or shape
          (let [expected (if (nil? p)
                           after
                           (let [scale (grid-scale p)]
                             (mapv (fn [m] (round-matrix scale m)) after)))]
            (tensor-residual before expected 0 :bBefore))))))
