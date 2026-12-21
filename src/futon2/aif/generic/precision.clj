(ns futon2.aif.generic.precision
  "Certified temperature brackets for DarkTower.AIF.Trial.precisionError and
  PrecisionSettled (Turn.lean:465-472).

  The initial endpoints mirror PrecisionExists.exists_root: b=betaPrior+
  (max G-min G), and a=betaPrior/(2(1+K)), where K=sum(v)/v_i0 and i0 is a
  bound on argmin G over the prior support v_i=E_i (zero when G=top), F
  ignored (see lean-bracket).
  No uniqueness is claimed. Finite vectors use position i for Fin n policy i;
  exact ratios are Q embedded in R."
  (:require [futon2.aif.generic.posterior :as posterior]
            [futon2.aif.generic.transcendental :as transcendental]))

(defn- exact-rational? [value]
  (or (integer? value) (ratio? value)))

(defn signed-product
  "Enclose products of two signed rational intervals by all four corners."
  [left right]
  {:pre [(map? left) (map? right)
         (every? exact-rational? [(:lo left) (:hi left) (:lo right) (:hi right)])
         (<= (:lo left) (:hi left)) (<= (:lo right) (:hi right))]
   :post [(map? %) (<= (:lo %) (:hi %))]}
  (let [products [(* (:lo left) (:lo right)) (* (:lo left) (:hi right))
                  (* (:hi left) (:lo right)) (* (:hi left) (:hi right))]]
    {:lo (reduce min products) :hi (reduce max products)}))

(defn- add-intervals [left right]
  {:pre [(map? left) (map? right)] :post [(map? %)]}
  {:lo (+ (:lo left) (:lo right)) :hi (+ (:hi left) (:hi right))})

(defn- top? [value]
  {:pre [(map? value)] :post [(boolean? %)]}
  (= true (:top value)))

(defn- refusal? [value]
  {:pre [(map? value)] :post [(boolean? %)]}
  (= :refused (:status value)))

(defn ^{:spec/lean "DarkTower.AIF.Trial.precisionError"} precision-error
  "Enclose betaPrior-beta+sum_i (pi_i-pi0_i)*G_i. EReal top G contributes
  exact zero, matching EReal.toReal top."
  [fuel model beta fs gs]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (number? beta)
         (exact-rational? beta) (pos? beta) (vector? fs) (vector? gs)
         (= (count fs) (count gs)) (every? map? fs) (every? map? gs)]
   :post [(map? %)]}
  (let [post (posterior/policy-posterior fuel model beta fs gs)
        prior (posterior/policy-prior fuel model beta gs)]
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
                     (add-intervals total (signed-product difference g))))))
             {:lo base :hi base} indices)]
        (merge result {:beta beta :posterior post :prior prior
                       :error-bound (/ (- (:hi result) (:lo result)) 2)})))))

(defn- finite-policy? [e f g]
  {:pre [(number? e) (map? f) (map? g)] :post [(boolean? %)]}
  (and (pos? e) (not (top? f)) (not (top? g))))

(defn- eligible-indices [model fs gs]
  {:pre [(map? model) (vector? fs) (vector? gs)] :post [(vector? %)]}
  (let [weights (get-in model [:E :weights])]
    (reduce (fn [result index]
              (if (finite-policy? (get weights index) (get fs index) (get gs index))
                (conj result index) result))
            [] (vec (range (count fs))))))

(defn- g-as-finite [g]
  {:pre [(map? g)] :post [(map? %)]}
  (if (top? g) {:lo 0 :hi 0} g))

(defn- prior-support [model gs]
  ;; v_i = weightOf E_i 0 G_i (PrecisionExists.lean:233, exists_settledFrom
  ;; :345): positive exactly when E_i > 0 and G_i is not top. F plays no part,
  ;; so policies ruled out by F still count here.
  {:pre [(map? model) (vector? gs)] :post [(vector? %)]}
  (let [weights (get-in model [:E :weights])]
    (reduce (fn [result index]
              (if (and (pos? (get weights index)) (not (top? (get gs index))))
                (conj result index) result))
            [] (vec (range (count gs))))))

(defn ^{:spec/lean "DarkTower.AIF.PrecisionExists.exists_root"} lean-bracket
  "The two endpoints of exists_root's proof. Upper: betaPrior + (max g - min g)
  over every policy, g = G.toReal (top read as 0); any larger value keeps
  error <= 0, so interval G uses max hi and min lo. Lower: betaPrior/(2(1+K)),
  K = sum(v)/v_i0 over the prior support v (mean_le_small :105); the exact
  argmin i0 is not certified from interval G, so v_i0 is replaced by the least
  supported v, which gives K' >= K and a no-larger lower endpoint, where the
  theorem's error >= betaPrior/2 still holds. Requires a non-empty support."
  [model gs]
  {:pre [(map? model) (vector? gs) (pos? (count (prior-support model gs)))]
   :post [(vector? %) (= 2 (count %)) (< 0 (first %)) (<= (first %) (second %))]}
  (let [weights (get-in model [:E :weights])
        support-weights (mapv (fn [index] (get weights index))
                              (prior-support model gs))
        k (/ (reduce + 0 support-weights) (reduce min support-weights))
        beta-prior (:beta-prior model)
        all-g (mapv g-as-finite gs)
        max-g (reduce max (mapv (fn [g] (:hi g)) all-g))
        min-g (reduce min (mapv (fn [g] (:lo g)) all-g))]
    [(/ beta-prior (* 2 (+ 1 k))) (+ beta-prior (- max-g min-g))]))

(defn- bracket-result [a b error-a error-b steps convergence provenance]
  {:pre [(number? a) (number? b) (<= a b) (map? error-a) (map? error-b)
         (int? steps) (>= steps 0) (keyword? convergence)]
   :post [(map? %)]}
  (cond-> {:beta-bracket [a b] :error-at [error-a error-b] :steps steps
           :convergence convergence :root-uniqueness :not-claimed
           :lean "DarkTower.AIF.PrecisionExists.exists_root"}
    (= :declared-reduction provenance)
    (assoc :provenance :declared-reduction :lean-correspondence :none)))

(defn- interval-contains-zero? [interval]
  {:pre [(map? interval)] :post [(boolean? %)]}
  (<= (:lo interval) 0 (:hi interval)))

(defn- declared-reduction-present? [fs]
  {:pre [(vector? fs) (every? map? fs)] :post [(boolean? %)]}
  (reduce (fn [found f]
            (or found (= :declared-reduction (:provenance f))))
          false fs))

(defn- rounded-midpoint [fuel a b]
  {:pre [(int? fuel) (>= fuel 0) (number? a) (number? b) (< a b)]
   :post [(number? %) (< a % b)]}
  (let [middle (/ (+ a b) 2)
        rounded (transcendental/round-outward (max 8 (* 4 fuel))
                                               {:lo middle :hi middle})]
    (cond
      (< a (:lo rounded) b) (:lo rounded)
      (< a (:hi rounded) b) (:hi rounded)
      :else middle)))

(defn- bisect [fuel model fs gs a b error-a error-b steps provenance]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? fs) (vector? gs)
         (number? a) (number? b) (< a b) (map? error-a) (map? error-b)
         (int? steps) (>= steps 0)]
   :decreases fuel}
  (if (zero? fuel)
    (bracket-result a b error-a error-b steps :bracketed provenance)
    (let [middle (rounded-midpoint fuel a b)
          error-middle (precision-error fuel model middle fs gs)]
      (cond
        (refusal? error-middle) error-middle
        (interval-contains-zero? error-middle)
        (bracket-result a b error-a error-b steps
                        :sign-uncertified-at-midpoint provenance)
        (pos? (:lo error-middle))
        (bisect (dec fuel) model fs gs middle b error-middle error-b
                (inc steps) provenance)
        (neg? (:hi error-middle))
        (bisect (dec fuel) model fs gs a middle error-a error-middle
                (inc steps) provenance)
        :else
        (bracket-result a b error-a error-b steps
                        :sign-uncertified-at-midpoint provenance)))))

(defn ^{:spec/lean "DarkTower.AIF.Trial.PrecisionSettled"} settle-precision
  "Return a certified beta bracket from PrecisionExists.exists_root. At t>=T,
  precisionSettled_final (Turn.lean:638) gives beta=betaPrior exactly."
  [fuel model fs gs t]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? fs) (vector? gs)
         (= (count fs) (count gs)) (int? t) (>= t 0)]
   :post [(map? %)]}
  (let [beta-prior (:beta-prior model)
        provenance (if (declared-reduction-present? fs)
                     :declared-reduction nil)]
    (cond
      (>= t (:horizon model))
      (bracket-result beta-prior beta-prior {:lo 0 :hi 0} {:lo 0 :hi 0}
                      0 :bracketed provenance)
      :else
      (let [support (eligible-indices model fs gs)]
        (if (empty? support)
          {:status :indeterminate :reason :exists-settled-hypothesis-fails
           :lean "DarkTower.AIF.Trial.exists_settledFrom"}
          (let [[lower upper] (lean-bracket model gs)
                error-lower (precision-error fuel model lower fs gs)
                error-upper (precision-error fuel model upper fs gs)]
            (cond
              (or (refusal? error-lower) (refusal? error-upper))
              (if (refusal? error-lower) error-lower error-upper)
              ;; exists_root proves error <= 0 (not < 0) at the upper
              ;; endpoint, e.g. exactly 0 when every G is equal. With
              ;; the lower sign certified, IVT still puts a root in
              ;; [lower, upper]; the upper sign comes from the theorem.
              (and (pos? (:lo error-lower))
                   (interval-contains-zero? error-upper))
              (bracket-result lower upper error-lower error-upper 0
                              :bracketed-by-lean-upper-bound provenance)
              (not (and (pos? (:lo error-lower)) (neg? (:hi error-upper))))
              {:status :indeterminate :reason :endpoint-sign-uncertified
               :beta-bracket [lower upper]
               :error-at [error-lower error-upper]
               :lean "DarkTower.AIF.PrecisionExists.exists_root"}
              :else
              (bisect fuel model fs gs lower upper error-lower error-upper
                      0 provenance))))))))
