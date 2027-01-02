(ns futon2.aif.generic.precision
  "Sound first-root brackets of the temperature for
  DarkTower.AIF.Trial.PrecisionSettledFromPrior
  (PrecisionFirstRoot.lean:170-171).

  The initial endpoints mirror PrecisionExists.exists_root: b=betaPrior+
  (max G-min G), and a=betaPrior/(2(1+K)), where K=sum(v)/v_i0 and i0 is a
  bound on argmin G over the prior support v_i=E_i (zero when G=top), F
  ignored (see lean-bracket).
  Cells strictly between betaPrior and the returned root cell carry a
  whole-cell precision-error enclosure excluding zero. This mirrors
  PrecisionExists.IsFirstRoot (PrecisionFirstRoot.lean:50-53), rather than
  selecting an arbitrary zero from the existence bracket. Finite vectors use
  position i for Fin n policy i; exact ratios are Q embedded in R."
  (:require [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.belief-reuse :as reuse]
            [futon2.aif.generic.logcert :as logcert]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.logcert-reuse :as log-reuse]
            [futon2.aif.generic.posterior :as posterior]
            [futon2.aif.generic.record-values :as record-values]
            [futon2.aif.generic.transcendental :as transcendental]))

(defn- exact-rational? [value]
  (or (integer? value) (ratio? value)))

(defn- add-intervals [left right]
  {:pre [(map? left) (map? right)] :post [(map? %)]}
  (let [left-lo (:lo left) left-hi (:hi left)
        right-lo (:lo right) right-hi (:hi right)]
    (if (number? left-lo)
      (if (number? left-hi)
        (if (number? right-lo)
          (if (number? right-hi)
            {:lo (+' left-lo right-lo) :hi (+' left-hi right-hi)}
            (throw (ex-info "Interval endpoints must be numeric"
                            {:reason :invalid-interval :left left :right right})))
          (throw (ex-info "Interval endpoints must be numeric"
                          {:reason :invalid-interval :left left :right right})))
        (throw (ex-info "Interval endpoints must be numeric"
                        {:reason :invalid-interval :left left :right right})))
      (throw (ex-info "Interval endpoints must be numeric"
                      {:reason :invalid-interval :left left :right right})))))

(defn- top? [value]
  {:pre [(map? value)] :post [(boolean? %)]}
  (= true (:top value)))

(defn- refusal? [value]
  {:pre [(map? value)] :post [(boolean? %)]}
  (= :refused (:status value)))

(defn- live-model [model fs]
  {:pre [(map? model) (vector? fs) (vector? (get-in model [:E :weights]))]
   :post [(map? %)]}
  (let [weights (get-in model [:E :weights])
        n (min (count weights) (count fs))
        live (mapv (fn [i]
                     (let [weight (get weights i)]
                       (if (and (pos? weight) (not (top? (get fs i)))) weight 0)))
                   (range n))]
    (assoc model :E (assoc (:E model) :weights live))))

(defn ^{:spec/lean "DarkTower.AIF.Trial.precisionError"} precision-error
  "Enclose betaPrior-beta+sum_i (pi_i-pi0_i)*G_i. EReal top G contributes
  exact zero, matching EReal.toReal top."
  [fuel model beta fs gs]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (number? beta)
         (exact-rational? beta) (pos? beta) (vector? fs) (vector? gs)
         (= (count fs) (count gs)) (every? map? fs) (every? map? gs)]
   :post [(map? %)]}
  (let [post (posterior/policy-posterior fuel model beta fs gs)
        prior (posterior/policy-prior fuel (live-model model fs) beta gs)]
    (cond
      (refusal? post) post
      (refusal? prior) prior
      :else
      (let [indices (vec (range (count gs)))
            base (- (:beta-prior model) beta)
            result
            (reduce
             (fn [total index]
               (let [g (get gs index)]
                 (if (top? g)
                   total
                   (let [p (get (:posterior post) index)
                         p0 (get (:posterior prior) index)
                         difference {:lo (- (:lo p) (:hi p0))
                                     :hi (- (:hi p) (:lo p0))}]
                     (add-intervals total (transcendental/signed-product difference g))))))
             {:lo base :hi base} indices)]
        (merge result {:beta beta :posterior post :prior prior
                       :error-bound (/ (- (:hi result) (:lo result)) 2)})))))

(defn ^{:spec/lean "DarkTower.AIF.Trial.precisionError"}
  precision-error-over-bracket
  "Enclose precisionError(beta) for every beta in exact positive [a,b].
  Gamma=1/beta lies in [1/b,1/a]. policy-posterior-over-bracket encloses
  every exp(-gamma*G-F) weight and its monotone normalization; the same call
  with F=0 encloses every prior. Subtraction, four-corner signed products,
  and betaPrior-[a,b] are inclusion-isotone interval operations, so their sum
  contains e(beta) throughout the cell. Vector indices represent Fin values
  and ratios represent Q embedded in R."
  [fuel model bracket fs gs]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? bracket)
         (= 2 (count bracket)) (every? exact-rational? bracket)
         (pos? (first bracket)) (<= (first bracket) (second bracket))
         (vector? fs) (vector? gs) (= (count fs) (count gs))
         (every? map? fs) (every? map? gs)]
   :post [(map? %)]}
  (let [post (posterior/policy-posterior-over-bracket fuel model bracket fs gs)
        zero-fs (mapv (fn [_] {:top false :lo 0 :hi 0}) fs)
        prior (posterior/policy-posterior-over-bracket
               fuel (live-model model fs) bracket zero-fs gs)]
    (cond
      (refusal? post) post
      (refusal? prior) prior
      :else
      (let [base {:lo (- (:beta-prior model) (second bracket))
                  :hi (- (:beta-prior model) (first bracket))}
            indices (vec (range (count gs)))
            result
            (reduce
             (fn [total index]
               (let [g (get gs index)]
                 (if (top? g)
                   total
                   (let [p (get (:posterior post) index)
                         p0 (get (:posterior prior) index)
                         difference {:lo (- (:lo p) (:hi p0))
                                     :hi (- (:hi p) (:lo p0))}]
                     (add-intervals total
                                    (transcendental/signed-product difference g))))))
             base indices)]
        (merge result {:beta-bracket bracket :posterior post :prior prior
                       :error-bound (/ (- (:hi result) (:lo result)) 2)})))))

(defn- record-exponent-box [a b f g]
  {:pre [(exact-rational? a) (exact-rational? b) (pos? a) (<= a b)
         (or (nil? f) (exact-rational? f)) (exact-rational? g)]
   :post [(or (nil? %) (map? %))]}
  (when (some? f)
    (let [scaled (transcendental/signed-product {:lo (/ 1 b) :hi (/ 1 a)}
                                                {:lo g :hi g})]
      {:lo (-' (+' (:hi scaled) f)) :hi (-' (+' (:lo scaled) f))})))

(declare initial-sign-excluded?)

(defn- first-finite-lower [boxes]
  {:pre [(vector? boxes) (some some? boxes)
         (every? #(or (nil? %) (number? (:lo %))) boxes)]
   :post [(number? %)]}
  (reduce (fn [found box]
            (if (some? found) found (if (some? box) (:lo box) nil)))
          nil boxes))

(defn- least-k [x]
  {:pre [(number? x)] :post [(int? %) (>= % 0)]}
  (let [magnitude (if (neg? x) (-' x) x)
        divisor 1]
    ^{:decreases (quot magnitude divisor)}
    (loop [k 0 divisor divisor]
      (if (<= (/ magnitude divisor) 1)
        k
        (recur (inc' k) (*' 2 divisor))))))

(defn- record-weight [index e lo hi]
  {:pre [(integer? index) (>= index 0) (number? e)
         (map? lo) (map? hi)]}
  (if (or (= :refused (:status lo)) (= :refused (:status hi)))
    {:status :refused :reason :exp-taylor-range :policy index}
    {:lo (*' e (:lo lo)) :hi (*' e (:hi hi))}))

(defn- same-endpoint? [lo hi]
  {:pre []}
  (or (identical? lo hi)
      (and (ratio? lo) (ratio? hi)
           (= (numerator lo) (numerator hi))
           (= (denominator lo) (denominator hi)))))

(defn- record-weights [m p k shift weights boxes]
  {:pre [(int? m) (pos? m) (int? p) (pos? p) (int? k) (>= k 0) (number? shift)
         (vector? weights) (vector? boxes) (= (count weights) (count boxes))]
   :post [(map? %)]}
  (let [i 0]
    ^{:decreases (-' (count weights) i)}
    (loop [i i result []]
      (if (= i (count weights))
        {:weights result}
        (let [e (get weights i)
              box (get boxes i)]
          (if (or (zero? e) (nil? box))
            (recur (inc' i) (conj result {:lo 0 :hi 0}))
            (let [lower (:lo box)
                  upper (:hi box)
                  lo (logcert/exp-taylor m k p (-' lower shift))
                  hi (if (same-endpoint? lower upper) lo
                         (logcert/exp-taylor m k p (-' upper shift)))
                  weight (record-weight i e lo hi)]
              (if (= :refused (:status weight))
                weight
                (recur (inc' i) (conj result weight))))))))))

(defn- reuse-record-weights [m p k shift weights boxes]
  {:pre [(int? m) (pos? m) (int? p) (pos? p) (int? k) (>= k 0) (number? shift)
         (vector? weights) (vector? boxes) (= (count weights) (count boxes))]
   :post [(map? %)]}
  (let [i 0]
    ^{:decreases (-' (count weights) i)}
    (loop [i i result []]
      (if (= i (count weights))
        {:weights result}
        (let [e (get weights i)
              box (get boxes i)]
          (if (or (zero? e) (nil? box))
            (recur (inc' i) (conj result {:lo 0 :hi 0}))
            (let [lo (log-reuse/exp-taylor m k p (- (:lo box) shift))
                  hi (log-reuse/exp-taylor m k p (- (:hi box) shift))
                  weight (record-weight i e lo hi)]
              (if (= :refused (:status weight))
                weight
                (recur (inc' i) (conj result weight))))))))))

(defn- exponent-arguments [shift boxes]
  {:pre [(number? shift) (vector? boxes)
         (every? #(or (nil? %) (and (number? (:lo %)) (number? (:hi %)))) boxes)]
   :post [(vector? %)]}
  (reduce (fn [arguments box]
            (if (nil? box)
              arguments
              (conj arguments (- (:lo box) shift) (- (:hi box) shift))))
          [] boxes))

(defn- cell-k
  "One k for the whole cell, as PB3 reads it: the largest least k over every
  exponent argument of both copies, so expTaylorOk holds for each argument."
  [post-shift post-boxes prior-shift prior-boxes]
  (let [args (into (exponent-arguments post-shift post-boxes)
                   (exponent-arguments prior-shift prior-boxes))]
    (reduce (fn [largest argument] (max largest (least-k argument))) 0 args)))

(defn- sum-other [weights index endpoint]
  (reduce (fn [total j]
            (if (= index j) total (+' total (get-in weights [j endpoint]))))
          0 (vec (range (count weights)))))

(defn- normalize-record-weights [weights]
  (mapv
   (fn [index]
     (let [w (get weights index)]
       (if (zero? (:hi w))
         {:lo 0 :hi 0}
         {:lo (/ (:lo w) (+' (:lo w) (sum-other weights index :hi)))
          :hi (/ (:hi w) (+' (:hi w) (sum-other weights index :lo)))})))
   (vec (range (count weights)))))

(defn- live-record-weights [weights fs]
  {:pre [(vector? weights) (vector? fs)]}
  (let [n (min (count weights) (count fs))
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i result []]
      (if (= i n)
        result
        (let [weight (get weights i)
              live (and (pos? weight) (some? (get fs i)))]
          (recur (inc' i) (conj result (if live weight 0))))))))

(defn- record-cell-boxes [a b fs gs live-weights prior?]
  {:pre [(number? a) (number? b) (pos? a) (<= a b)
         (vector? fs) (vector? gs) (vector? live-weights) (boolean? prior?)]}
  (let [n (min (count live-weights) (count gs))
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i result []]
      (if (= i n)
        result
        (let [box (if (zero? (get live-weights i))
                    nil
                    (record-exponent-box a b (if prior? 0 (get fs i)) (get gs i)))]
          (recur (inc' i) (conj result box)))))))

(defn- record-cell-input [record-values a b params]
  {:pre [(map? record-values) (number? a) (number? b) (pos? a) (<= a b)
         (map? params)]}
  (let [weights (vec (:E record-values))
        fs (vec (:F record-values))
        gs (vec (:G record-values))
        live-weights (live-record-weights weights fs)
        post-boxes (record-cell-boxes a b fs gs live-weights false)
        prior-boxes (record-cell-boxes a b fs gs live-weights true)
        k (if (int? (:k params))
            (:k params)
            (cell-k (:s-post params) post-boxes (:s-prior params) prior-boxes))]
    {:weights live-weights :post-boxes post-boxes :prior-boxes prior-boxes :k k}))

(defn- record-cell-result [record-values a b direction k post prior]
  {:pre [(map? record-values) (number? a) (number? b) (keyword? direction)
         (int? k) (map? post) (map? prior)]}
  (let [gs (:G record-values)]
    (if (or (= :refused (:status post)) (= :refused (:status prior)))
      (if (= :refused (:status post)) post prior)
      (let [ps (normalize-record-weights (:weights post))
            p0s (normalize-record-weights (:weights prior))
            i 0
            initial {:lo (-' (:beta-prior record-values) b)
                     :hi (-' (:beta-prior record-values) a)}
            result ^{:decreases (-' (count gs) i)}
            (loop [i i total initial]
              (if (= i (count gs))
                total
                (let [p (get ps i)
                      p0 (get p0s i)
                      g (get gs i)
                      term (transcendental/signed-product
                            {:lo (-' (:lo p) (:hi p0))
                             :hi (-' (:hi p) (:lo p0))}
                            {:lo g :hi g})]
                  (recur (inc' i) (add-intervals total term)))))]
        (assoc (assoc result :clear (initial-sign-excluded? direction result))
               :k k)))))

(defn ^{:spec/lean "DarkTower.AIF.StepRecord.precisionErrorAt"} record-precision-cell
  "Compute the record-number precision-error enclosure on [a,b]. Steps:
  gamma is [1/b,1/a]; exact F-hat/G-hat form exponent boxes; distinct
  posterior/prior shifts are subtracted; expTaylor bounds Live weights;
  monotone box normalization bounds p and p0; signed products with G-hat are
  added to betaPrior-[a,b]. No dyadic rounding occurs."
  [record-values a b params direction]
  {:pre [(map? record-values) (number? a) (number? b) (pos? a) (<= a b)
         (map? params) (int? (:m params)) (pos? (:m params))
         (int? (:p params)) (pos? (:p params)) (keyword? direction)]
   :post [(map? %)]}
  (let [input (record-cell-input record-values a b params)
        k (:k input)
        post (record-weights (:m params) (:p params) k (:s-post params)
                              (:weights input) (:post-boxes input))
        prior (record-weights (:m params) (:p params) k (:s-prior params)
                               (:weights input) (:prior-boxes input))]
    (record-cell-result record-values a b direction k post prior)))

(defn- reuse-record-precision-cell [record-values a b params direction]
  {:pre [(map? record-values) (number? a) (number? b) (pos? a) (<= a b)
         (map? params) (int? (:m params)) (pos? (:m params))
         (int? (:p params)) (pos? (:p params)) (keyword? direction)]
   :post [(map? %)]}
  (let [input (record-cell-input record-values a b params)
        k (:k input)
        post (reuse-record-weights (:m params) (:p params) k (:s-post params)
                              (:weights input) (:post-boxes input))
        prior (reuse-record-weights (:m params) (:p params) k (:s-prior params)
                               (:weights input) (:prior-boxes input))]
    (record-cell-result record-values a b direction k post prior)))

(defn- record-shifts [record-values a b]
  {:pre [(map? record-values) (number? a) (number? b) (pos? a) (<= a b)
         (vector? (:E record-values)) (vector? (:F record-values)) (vector? (:G record-values))]}
  (let [fs (:F record-values)
        gs (:G record-values)
        live (live-record-weights (:E record-values) fs)
        post-boxes (record-cell-boxes a b fs gs live false)
        prior-boxes (record-cell-boxes a b fs gs live true)]
    {:s-post (first-finite-lower post-boxes)
     :s-prior (first-finite-lower prior-boxes)}))

(defn- least-record-parameters [record-values cell direction]
  {:pre [(map? record-values) (vector? cell) (= 2 (count cell))
         (number? (first cell)) (number? (second cell)) (keyword? direction)]}
  (log-reuse/with-exp-taylor-cache
   (fn []
     (let [a (first cell) b (second cell) shifts (record-shifts record-values a b)
           j 1]
       ^{:decreases (-' 17 j)}
       (loop [j j]
         (if (> j 16)
           {:status :not-clear}
           (let [params (merge shifts {:m (* 8 j) :p (* 32 j)})
                 result (reuse-record-precision-cell record-values a b params direction)]
             (if (:clear result)
               {:status :clear :params (assoc params :k (:k result)) :enclosure result}
               (recur (inc j))))))))))

(defn- record-clear-entry [cell result]
  {:pre [(vector? cell) (map? result) (= :clear (:status result))]
   :post [(map? %)]}
  {:cell cell
   :m (get-in result [:params :m])
   :p (get-in result [:params :p])
   :k (get-in result [:params :k])
   :s-post (get-in result [:params :s-post])
   :s-prior (get-in result [:params :s-prior])
   :enclosure (:enclosure result)})

(defn- point-witness [record-values beta direction]
  {:pre [(map? record-values) (number? beta) (pos? beta) (keyword? direction)]
   :post [(map? %)]}
  (let [cell [beta beta]
        result (least-record-parameters record-values cell direction)]
    (if (= :clear (:status result))
      (record-clear-entry cell result)
      {:status :indeterminate :reason :point-witness-not-certified
       :cell cell :direction direction})))

(defn- finite-policy? [e f g]
  {:pre [(number? e) (map? f) (map? g)] :post [(boolean? %)]}
  (and (pos? e) (not (top? f)) (not (top? g))))

(defn- eligible-indices [model fs gs]
  {:pre [(map? model) (vector? fs) (vector? gs)
         (vector? (get-in model [:E :weights]))
         (= (count fs) (count gs) (count (get-in model [:E :weights])))
         (every? number? (get-in model [:E :weights]))
         (every? map? fs) (every? map? gs)]
   :post [(vector? %)]}
  (let [weights (get-in model [:E :weights])
        i 0]
    ^{:decreases (-' (count fs) i)}
    (loop [i i result []]
      (if (= i (count fs))
        result
        (let [live (finite-policy? (get weights i) (get fs i) (get gs i))]
          (recur (inc' i) (if live (conj result i) result)))))))

(defn- policy-action [policy t]
  {:pre [(vector? policy) (every? int? policy)
         (pos? (count policy)) (int? t) (>= t 0)]
   :post [(int? %)]}
  (get policy (min t (dec (count policy)))))

(defn- exact-prior-under [model policy observations step]
  {:pre [(map? model) (vector? policy) (vector? observations)
         (int? step) (>= step 0)]
   :post [(or (nil? %) (vector? %) (map? %))]}
  (if (zero? step)
    (:D model)
    (let [previous (belief/belief-under model policy observations (dec step))]
      (cond
        (nil? previous) nil
        (map? previous) previous
        :else (reuse/predicted-state
               (get (:B model) (policy-action policy (dec step))) previous)))))

(defn- f-signature [model policy observations t]
  {:pre [(map? model) (vector? policy) (vector? observations)
         (int? t) (>= t 0)]
   :post [(vector? %)]}
  (mapv (fn [step]
          {:prior (exact-prior-under model policy observations step)
           :belief (belief/belief-under model policy observations step)})
        (vec (range (inc' t)))))

(defn- novelty-input-value [model state]
  {:pre [(map? model) (vector? state) (vector? (:observations model))]
   :post [(number? %)]}
  (reduce
   (fn [total state-index]
     (+' total
        (*' (get state state-index)
           (reduce
            (fn [subtotal outcome]
              (+' subtotal (*' (get-in model [:A state-index outcome])
                             (get-in model [:novelty outcome state-index]))))
            0 (vec (range (count (:observations model))))))))
   0 (vec (range (count state)))))

(defn- future-signature [model policy current t]
  {:pre [(map? model) (vector? policy) (vector? current) (int? t) (>= t 0)]}
  (let [remaining (model/policy-suffix policy t)
        planning-model (assoc model :D current)
        n 1]
    ^{:decreases (-' (inc' (count remaining)) n)}
    (loop [n n result []]
      (if (> n (count remaining))
        result
        (let [state (reuse/rollout-state planning-model remaining n)
              entry {:state state
                     :outcome (reuse/predicted-outcomes planning-model state)
                     :preference (get (:C model) (min (+' t n) (:horizon model)))
                     :novelty (novelty-input-value model state)}]
          (recur (inc' n) (conj result entry)))))))

(defn- g-signature [model policy observations t]
  {:pre [(map? model) (vector? policy) (vector? observations)
         (int? t) (>= t 0)]
   :post [(or (nil? %) (vector? %) (map? %))]}
  (let [current (belief/belief-under model policy observations t)]
    (cond
      (nil? current) nil
      (map? current) current
      (>= t (:horizon model)) []
      :else (future-signature model policy current t))))

(defn- partition-indices [indices signature]
  {:pre [(vector? indices) (ifn? signature)] :post [(vector? %)]}
  (reduce
   (fn [classes index]
     (let [value (signature index)
           class-index (first
                        (keep-indexed (fn [i entry]
                                        (when (= value (:signature entry)) i))
                                      classes))]
       (if (some? class-index)
         (update-in classes [class-index :indices] conj index)
         (conj classes {:signature value :indices [index]}))))
   [] indices))

(defn- habit-matrix [weights f-classes g-classes]
  {:pre [(vector? weights) (vector? f-classes) (vector? g-classes)]
   :post [(vector? %)]}
  (mapv
   (fn [f-class]
     (mapv
      (fn [g-class]
        (reduce
         (fn [total index]
           (if (and (some (fn [candidate] (= index candidate)) (:indices f-class))
                    (some (fn [candidate] (= index candidate)) (:indices g-class)))
             (+' total (get weights index)) total))
         0 (vec (range (count weights)))))
      g-classes))
   f-classes))

(defn- rank-at-most-one? [matrix]
  {:pre [(vector? matrix) (every? vector? matrix)] :post [(boolean? %)]}
  (let [rows (vec (range (count matrix)))
        columns (if (empty? matrix) [] (vec (range (count (first matrix)))))]
    (every?
     (fn [r1]
       (every?
        (fn [r2]
          (every?
           (fn [c1]
             (every?
              (fn [c2]
                (= (* (get-in matrix [r1 c1]) (get-in matrix [r2 c2]))
                   (* (get-in matrix [r1 c2]) (get-in matrix [r2 c1]))))
              columns))
           columns))
        rows))
     rows)))

(defn- prior-support [model fs]
  ;; StepRecord.Live is E_i>0 with a finite stored F (StepRecord.lean:295).
  ;; StepRecord.precisionErrorAt and priorAt sum both posterior copies over
  ;; that same Live support (StepRecordPrecision.lean).
  ;; Turn's policyPrior support lies within Live: F=top gives G=top and prior
  ;; mass 0 (mathlib4 99cd7152ed TurnSupport.lean,
  ;; Trial.expectedFreeEnergy_eq_top_of_freeEnergy_eq_top and
  ;; Trial.policyPrior_eq_zero_of_freeEnergy_eq_top). The converse
  ;; (G=top -> F=top under C>0) is NOT proved; the two supports coincide on
  ;; records because zero C entries are refused (rollout_record.clj:82).
  {:pre [(map? model) (vector? fs)
         (vector? (get-in model [:E :weights]))
         (= (count fs) (count (get-in model [:E :weights])))
         (every? number? (get-in model [:E :weights]))
         (every? map? fs)]
   :post [(vector? %)]}
  (let [weights (get-in model [:E :weights])]
    (filterv (fn [index]
               (and (pos? (get weights index)) (not (top? (get fs index)))))
             (vec (range (count fs))))))

(defn- signature-classes [model policies observations t support]
  {:pre [(map? model) (vector? policies) (vector? observations)
         (int? t) (>= t 0) (vector? support)]
   :post [(map? %)]}
  {:f-classes (partition-indices support
                                 #(f-signature model (get policies %) observations t))
   :g-classes (partition-indices support
                                 #(g-signature model (get policies %) observations t))})

(defn- class-index [classes]
  {:pre [(vector? classes) (every? vector? classes)] :post [(map? %)]}
  (let [i 0]
    ^{:decreases (-' (count classes) i)}
    (loop [i i result {}]
      (if (= i (count classes))
        result
        (let [members (get classes i)
              entries (mapv (fn [p] [p i]) members)]
          (recur (inc' i) (into result entries)))))))

(defn policy-signatures
  "Map each supported policy index to [F class, G class, exact habit weight].
  Reuse the settled trial's classes when available. The interval route also
  admits structural equality, independently of the rank-one precision test."
  [model fs gs t context settled]
  {:pre [(map? model) (vector? fs) (vector? gs) (= (count fs) (count gs))
         (int? t) (>= t 0) (map? context) (map? settled)
         (vector? (:policies context)) (= (count fs) (count (:policies context)))
         (vector? (:observations context)) (< t (count (:observations context)))]
   :post [(map? %)]}
  (let [support (eligible-indices model fs gs)
        classes (if (:f-classes settled)
                  settled
                  (let [parts (signature-classes model (:policies context)
                                                 (:observations context) t support)]
                    {:f-classes (mapv (fn [entry] (:indices entry)) (:f-classes parts))
                     :g-classes (mapv (fn [entry] (:indices entry)) (:g-classes parts))}))
        f-index (class-index (:f-classes classes))
        g-index (class-index (:g-classes classes))
        weights (get-in model [:E :weights])]
    (into {} (map (fn [index]
                    [index [(get f-index index) (get g-index index) (get weights index)]])
                  support))))

(defn- independent-f-g-evidence [model fs gs t context]
  {:pre [(map? model) (vector? fs) (vector? gs) (int? t) (>= t 0)
         (map? context)]
   :post [(or (nil? %) (map? %))]}
  (let [policies (:policies context)
        observations (:observations context)
        ;; Both copies sum over StepRecord.Live, so F=top policies are absent
        ;; from W, pi, and pi0.
        support (prior-support model fs)]
    (when (and (vector? policies) (vector? observations)
               (= (count policies) (count fs)) (< t (count observations))
               (seq support)
               (seq support))
      (let [{:keys [f-classes g-classes]}
            (signature-classes model policies observations t support)
            matrix (habit-matrix (get-in model [:E :weights]) f-classes g-classes)]
        (when (rank-at-most-one? matrix)
          {:steps (vec (range (inc' t))) :support support
           :f-classes (mapv (fn [entry] (:indices entry)) f-classes)
           :g-classes (mapv (fn [entry] (:indices entry)) g-classes)
           :habit-matrix matrix})))))

(defn- g-as-finite [g]
  {:pre [(map? g)] :post [(map? %)]}
  (if (top? g) {:lo 0 :hi 0} g))

(defn ^{:spec/lean "DarkTower.AIF.PrecisionExists.exists_root"} lean-bracket
  "The two endpoints of exists_root's proof. Upper: betaPrior + (max g - min g)
  over every policy, g = G.toReal (top read as 0); any larger value keeps
  error <= 0, so interval G uses max hi and min lo. Lower: betaPrior/(2(1+K)),
  K = sum(v)/v_i0 over the prior support v (mean_le_small :105); the exact
  argmin i0 is not certified from interval G, so v_i0 is replaced by the least
  supported v, which gives K' >= K and a no-larger lower endpoint, where the
  theorem's error >= betaPrior/2 still holds. Requires a non-empty support."
  [model fs gs]
  {:pre [(map? model) (vector? fs) (vector? gs)
         (pos? (count (prior-support model fs)))]
   :post [(vector? %) (= 2 (count %)) (< 0 (first %)) (<= (first %) (second %))]}
  (let [weights (get-in model [:E :weights])
        support-weights (mapv (fn [index] (get weights index))
                              (prior-support model fs))
        k (/ (reduce + 0 support-weights) (reduce min support-weights))
        beta-prior (:beta-prior model)
        all-g (mapv (fn [index] (g-as-finite (get gs index)))
                    (prior-support model fs))
        max-g (reduce max (mapv (fn [g] (:hi g)) all-g))
        min-g (reduce min (mapv (fn [g] (:lo g)) all-g))]
    [(/ beta-prior (* 2 (+ 1 k))) (+ beta-prior (- max-g min-g))]))

(defn- bracket-result [a b error-a error-b steps convergence cells]
  {:pre [(number? a) (number? b) (<= a b) (map? error-a) (map? error-b)
         (int? steps) (>= steps 0) (keyword? convergence)]
   :post [(map? %)]}
  {:beta-bracket [a b] :error-at [error-a error-b] :steps steps
   :convergence convergence :root-uniqueness :first-root
   :zero-excluded-cells cells
   :lean "DarkTower.AIF.Trial.PrecisionSettledFromPrior"})

(defn- interval-contains-zero? [interval]
  {:pre [(map? interval)] :post [(boolean? %)]}
  (<= (:lo interval) 0 (:hi interval)))

(defn- exact-midpoint
  "Exact rational bisection midpoint. Outward rounding is confined to
  transcendental outputs and exponential inputs; an exact midpoint is
  neither, so it is not rounded (codex-23 re-review R1 item 2)."
  [a b]
  {:pre [(exact-rational? a) (exact-rational? b) (< a b)]
   :post [(number? %) (< a % b)]}
  (/ (+ a b) 2))

(defn- initial-sign-excluded? [direction enclosure]
  {:pre [(keyword? direction) (map? enclosure)] :post [(boolean? %)]}
  (let [lo (:lo enclosure) hi (:hi enclosure)]
    (if (number? lo)
      (if (number? hi)
        (cond
          (= direction :up) (pos? lo)
          (= direction :down) (neg? hi)
          :else false)
        (throw (ex-info "Enclosure endpoints must be numeric"
                        {:reason :invalid-enclosure :value enclosure})))
      (throw (ex-info "Enclosure endpoints must be numeric"
                      {:reason :invalid-enclosure :value enclosure})))))

(defn- opposite-point-sign? [direction point-error]
  {:pre [(keyword? direction) (map? point-error)] :post [(boolean? %)]}
  (let [lo (:lo point-error) hi (:hi point-error)]
    (if (number? lo)
      (if (number? hi)
        (cond
          (= direction :up) (neg? hi)
          (= direction :down) (pos? lo)
          :else false)
        (throw (ex-info "Point-error endpoints must be numeric"
                        {:reason :invalid-point-error :value point-error})))
      (throw (ex-info "Point-error endpoints must be numeric"
                      {:reason :invalid-point-error :value point-error})))))

(defn- bounded-bracket
  [delta-beta direction near far point-error certify-far cells steps]
  (let [lower (min near far)
        upper (max near far)]
    (when (<= (- upper lower) delta-beta)
      (let [far-error (point-error far)]
        (when (and (not (refusal? far-error))
                   (opposite-point-sign? direction far-error))
          (let [witness (certify-far far)]
            (when (not= :indeterminate (:status witness))
              (let [near-error (point-error near)]
                (assoc (bracket-result lower upper
                                       (if (< near far) near-error far-error)
                                       (if (< near far) far-error near-error)
                                       steps :first-root-bracket cells)
                       :far-witness witness)))))))))

(defn- search-cell
  [halvings delta-beta direction near far enc point-error certify-far clear-cells steps]
  {:pre [(int? halvings) (>= halvings 0) (pos? delta-beta) (keyword? direction)
         (number? near) (number? far) (not= near far)
         (ifn? enc) (ifn? point-error) (ifn? certify-far) (vector? clear-cells)
         (int? steps) (>= steps 0)]
   :decreases halvings}
  (let [cell (if (< near far) [near far] [far near])
        enclosure (enc cell)
        steps (inc steps)]
    (cond
      (refusal? enclosure) enclosure
      (and (initial-sign-excluded? direction enclosure)
           (or (not (contains? enclosure :record-clear))
               (map? (:record-clear enclosure))))
      {:search :clear :cells (conj clear-cells
                                   (if (map? (:record-clear enclosure))
                                     (:record-clear enclosure)
                                     {:cell cell :enclosure enclosure}))
       :steps steps}
      :else
      (or (bounded-bracket delta-beta direction near far point-error certify-far clear-cells steps)
          (if (zero? halvings)
            {:search :uncertain :start near :cell cell :enclosure enclosure
             :zero-excluded-cells clear-cells :steps steps}
            (let [middle (exact-midpoint (first cell) (second cell))
                  near-result (search-cell (dec halvings) delta-beta direction near middle
                                           enc point-error certify-far clear-cells steps)
                  result (if (= :clear (:search near-result))
                           (search-cell (dec halvings) delta-beta direction middle far
                                        enc point-error certify-far (:cells near-result)
                                        (:steps near-result))
                           near-result)]
              (if (= :uncertain (:search result))
                ;; A clear prefix may have moved walkEnd close enough to an
                ;; ancestor's far endpoint. Never skip the uncertain cell.
                (or (when (not= near (:start result))
                      (bounded-bracket delta-beta direction (:start result) far
                                       point-error certify-far (:zero-excluded-cells result)
                                       (:steps result)))
                    result)
                result)))))))

(defn ^{:spec/lean "DarkTower.AIF.PrecisionExists.IsFirstRoot"} first-root-bracket
  "Walk from beta-prior toward bound, passing only cells certified to have
  the initial sign. Stop with a bracket when an opposite-sign far witness is
  within delta-beta of walkEnd. Otherwise subdivide uncleared cells near-first,
  even below delta-beta, down to the resolution floor beta-lo * 2^-bits,
  with bits from the enclosure rounding precision. At most max(0,
  ceil(log2(|bound - beta-prior| / floor))) halvings are needed on a path:
  after k halvings its width is |bound - beta-prior| / 2^k. If no bracket
  is certified, the first uncleared cell at or below the floor is indeterminate."
  [fuel delta-beta beta-lo beta-prior direction bound enc point-error certify-far]
  {:pre [(int? fuel) (>= fuel 0) (exact-rational? delta-beta) (pos? delta-beta)
         (exact-rational? beta-lo) (pos? beta-lo)
         (exact-rational? beta-prior) (exact-rational? bound)
         (<= beta-lo (min beta-prior bound)) (ifn? enc) (ifn? point-error)
         (ifn? certify-far)
         (or (and (= direction :up) (< beta-prior bound))
             (and (= direction :down) (< bound beta-prior)))]
   :post [(map? %)]}
  (let [width (- (max beta-prior bound) (min beta-prior bound))
        floor (* beta-lo (transcendental/rounding-unit fuel))
        halvings (loop [width width n 0]
                   (if (<= width floor) n (recur (/ width 2) (inc n))))
        result (search-cell halvings delta-beta direction beta-prior bound
                            enc point-error certify-far [] 0)]
    (if (= :uncertain (:search result))
      {:status :indeterminate :reason :first-root-zero-not-excluded
       :cell (:cell result) :enclosure (:enclosure result)
       :zero-excluded-cells (:zero-excluded-cells result)}
      result)))

(defn- settle-precision* [fuel model fs gs t context delta-beta]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? fs) (vector? gs)
         (= (count fs) (count gs)) (int? t) (>= t 0) (map? context)
         (number? delta-beta) (exact-rational? delta-beta) (>= delta-beta 0)
         (vector? (get-in model [:E :weights]))
         (= (count fs) (count (get-in model [:E :weights])))
         (every? number? (get-in model [:E :weights]))
         (number? (:horizon model)) (exact-rational? (:beta-prior model)) (pos? (:beta-prior model))
         (every? map? fs) (every? map? gs)
         (every? (fn [v] (or (= :refused (:status v)) (= true (:top v))
                             (and (number? (:lo v)) (number? (:hi v))))) fs)
         (every? (fn [v] (or (= :refused (:status v)) (= true (:top v))
                             (and (number? (:lo v)) (number? (:hi v))))) gs)]
   :post [(map? %)]}
  (let [beta-prior (:beta-prior model)]
    (cond
      (>= t (:horizon model))
      (assoc (bracket-result beta-prior beta-prior {:lo 0 :hi 0} {:lo 0 :hi 0}
                             0 :final-step [])
             :delta-beta delta-beta)
      :else
      (let [support (eligible-indices model fs gs)
            ;; Match posterior's F-before-G order before lean-bracket reads G endpoints.
            refusal (or (some (fn [i] (when (refusal? (get fs i)) (get fs i))) support)
                        (some (fn [i] (when (refusal? (get gs i)) (get gs i))) support))]
        (cond
          (empty? support)
          {:status :indeterminate :reason :exists-settled-hypothesis-fails
           :lean "DarkTower.AIF.Trial.exists_settledFrom"}
          (some? refusal) refusal
          :else
          (let [[lower upper] (lean-bracket model fs gs)
                independence (independent-f-g-evidence model fs gs t context)
                error-prior (precision-error fuel model beta-prior fs gs)]
            (cond
              (refusal? error-prior) error-prior
              (some? independence)
              (assoc (bracket-result beta-prior beta-prior
                                     {:lo 0 :hi 0} {:lo 0 :hi 0}
                                     0 :equal-prior [])
                     :zero-reason :free-energy-independent-of-expected-free-energy
                     :equal-free-energy-steps (:steps independence)
                     :equal-free-energy-support (:support independence)
                     :f-classes (:f-classes independence)
                     :g-classes (:g-classes independence)
                     :habit-matrix (:habit-matrix independence)
                     :delta-beta delta-beta
                     :lean "DarkTower.AIF.PrecisionExists.IsFirstRoot.eq_prior")
              ;; Zero width forces every live G to be zero, or both normalized copies
              ;; to be exact at a nonzero G. The latter requires equal live G and equal live F.
              (and (= 0 (:lo error-prior)) (= 0 (:hi error-prior)))
              (assoc (bracket-result beta-prior beta-prior error-prior error-prior
                                     0 :equal-prior [])
                     :delta-beta delta-beta)
              (zero? delta-beta)
              {:status :indeterminate :reason :delta-beta-zero-on-interval-route}
              (interval-contains-zero? error-prior)
              {:status :indeterminate :reason :prior-sign-uncertified
               :beta beta-prior :enclosure error-prior
               :lean "DarkTower.AIF.PrecisionExists.IsFirstRoot.eq_prior"}
              :else
              (let [direction (if (pos? (:lo error-prior)) :up :down)
                    bound (if (= direction :up) upper lower)
                    record-data {:E (get-in model [:E :weights])
                                 :F (mapv (fn [value]
                                            (record-values/record-point nil value)) fs)
                                 :G (mapv (fn [value]
                                            (record-values/record-point 0 value)) gs)
                                 :beta-prior beta-prior}
                    enc (fn [cell]
                          (let [cheap (precision-error-over-bracket
                                       fuel model cell fs gs)]
                            (if (initial-sign-excluded? direction cheap)
                              (let [record-clear (least-record-parameters
                                                  record-data cell direction)]
                                (if (= :refused (:status record-clear))
                                  record-clear
                                  (let [entry (if (= :clear (:status record-clear))
                                                (record-clear-entry cell record-clear)
                                                false)]
                                    (assoc cheap :record-clear entry))))
                              (assoc cheap :record-clear false))))
                    point-error (fn [beta]
                                  (precision-error fuel model beta fs gs))
                    certify-far (fn [beta]
                                  (point-witness record-data beta
                                                 (if (= direction :up) :down :up)))
                    result (first-root-bracket fuel delta-beta lower beta-prior direction
                                               bound enc point-error certify-far)]
                (if (contains? result :beta-bracket)
                  (let [head-witness (if (empty? (:zero-excluded-cells result))
                                       (point-witness record-data beta-prior direction)
                                       nil)]
                    (cond
                      (and (some? head-witness)
                           (= :indeterminate (:status head-witness)))
                      {:status :indeterminate :reason :point-witness-not-certified
                       :at :beta-prior :witness head-witness
                       :beta-bracket (:beta-bracket result)}

                      :else
                      (let [result-with-head
                            (if (some? head-witness)
                              (assoc result :zero-excluded-cells [head-witness])
                              result)
                            [a b] (:beta-bracket result-with-head)
                            width (- b a)
                            decorated (assoc result-with-head :up (= direction :up)
                                            :delta-beta delta-beta)]
                        (if (<= width delta-beta)
                          decorated
                          {:status :indeterminate
                           :reason :bracket-wider-than-delta-beta
                           :beta-bracket [a b] :width width
                           :delta-beta delta-beta :state-of-walk decorated}))))
                  result)))))))))

(defn ^{:spec/lean "DarkTower.AIF.Trial.PrecisionSettledFromPrior"} settle-precision
  "Return the first-root cell reached from betaPrior, as specified by
  PrecisionFirstRoot.lean:170-171. IsFirstRoot.eq_prior (:61-67) selects the
  prior when its error is exactly zero. Both policy copies use StepRecord.Live
  (E>0 and F finite), matching StepRecord.precisionErrorAt. Exact F classes use identical rational
  priors and beliefs; exact G classes use identical future rollout states,
  outcomes, preferences, and novelty inputs; W ranges over Live. If W has rank
  at most one, W[k][g]=a_k*b_g and pi_i is proportional to
  E_i*exp(-F_k-G_g/beta). Both pi.G and pi0.G equal nu.G with nu_g
  proportional to b_g*exp(-G_g/beta). Thus
  e(beta)=betaPrior-beta exactly. Otherwise whole-cell enclosures exclude
  intervening zeros. At t>=T, precisionSettled_final (Turn.lean:638)
  still gives beta=betaPrior exactly."
  [fuel model fs gs t context delta-beta]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? fs) (vector? gs)
         (= (count fs) (count gs)) (int? t) (>= t 0) (map? context)
         (number? delta-beta) (exact-rational? delta-beta) (>= delta-beta 0)
         (vector? (get-in model [:E :weights]))
         (= (count fs) (count (get-in model [:E :weights])))
         (every? number? (get-in model [:E :weights]))
         (number? (:horizon model)) (exact-rational? (:beta-prior model)) (pos? (:beta-prior model))
         (every? map? fs) (every? map? gs)
         (every? (fn [v] (or (= :refused (:status v)) (= true (:top v))
                             (and (number? (:lo v)) (number? (:hi v))))) fs)
         (every? (fn [v] (or (= :refused (:status v)) (= true (:top v))
                             (and (number? (:lo v)) (number? (:hi v))))) gs)]
   :post [(map? %)]}
  (settle-precision* fuel model fs gs t context delta-beta))
