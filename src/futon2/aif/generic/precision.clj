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
            [futon2.aif.generic.posterior :as posterior]
            [futon2.aif.generic.transcendental :as transcendental]))

(defn- exact-rational? [value]
  (or (integer? value) (ratio? value)))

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
        prior (posterior/policy-posterior-over-bracket fuel model bracket zero-fs gs)]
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

(defn- policy-action [policy t]
  {:pre [(vector? policy) (pos? (count policy)) (int? t) (>= t 0)]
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
        :else (belief/predicted-state
               (get (:B model) (policy-action policy (dec step))) previous)))))

(defn- f-signature [model policy observations t]
  {:pre [(map? model) (vector? policy) (vector? observations)
         (int? t) (>= t 0)]
   :post [(vector? %)]}
  (mapv (fn [step]
          {:prior (exact-prior-under model policy observations step)
           :belief (belief/belief-under model policy observations step)})
        (vec (range (inc t)))))

(defn- predicted-outcomes [model policy n]
  {:pre [(map? model) (vector? policy) (int? n) (>= n 0)]
   :post [(vector? %)]}
  (mapv (fn [outcome]
          (belief/predicted-outcome model policy n outcome))
        (vec (range (count (:observations model))))))

(defn- novelty-input-value [model state]
  {:pre [(map? model) (vector? state)] :post [(number? %)]}
  (reduce
   (fn [total state-index]
     (+ total
        (* (get state state-index)
           (reduce
            (fn [subtotal outcome]
              (+ subtotal (* (get-in model [:A state-index outcome])
                             (get-in model [:novelty outcome state-index]))))
            0 (vec (range (count (:observations model))))))))
   0 (vec (range (count state)))))

(defn- g-signature [model policy observations t]
  {:pre [(map? model) (vector? policy) (vector? observations)
         (int? t) (>= t 0)]
   :post [(or (nil? %) (vector? %) (map? %))]}
  (let [current (belief/belief-under model policy observations t)]
    (cond
      (nil? current) nil
      (map? current) current
      (>= t (:horizon model)) []
      :else
      (let [rest-policy (subvec policy t)
            planning-model (assoc model :D current)
            steps (vec (range 1 (inc (count rest-policy))))]
        (mapv
         (fn [n]
           (let [state (belief/rollout-state planning-model rest-policy n)]
             {:state state
              :outcome (predicted-outcomes planning-model rest-policy n)
              :preference (get (:C model) (min (+ t n) (:horizon model)))
              :novelty (novelty-input-value model state)}))
         steps)))))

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
             (+ total (get weights index)) total))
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

(defn- independent-f-g-evidence [model fs gs t context]
  {:pre [(map? model) (vector? fs) (vector? gs) (int? t) (>= t 0)
         (map? context)]
   :post [(or (nil? %) (map? %))]}
  (let [policies (:policies context)
        observations (:observations context)
        ;; W ranges over the set pi0 sums over (prior-support), so the rank
        ;; test and pi0 read one set. F=top policies form their own F class:
        ;; exp(-F_k)=0 removes that row from pi but not from pi0, and with
        ;; W[k][g]=a_k*b_g both pi.G and pi0.G reduce to nu.G, nu_g ~
        ;; b_g*exp(-G_g/beta), provided some F class is finite (claude-72 s57).
        support (prior-support model gs)]
    (when (and (vector? policies) (vector? observations)
               (= (count policies) (count fs)) (< t (count observations))
               (seq support)
               (some (fn [index] (not (top? (get fs index)))) support))
      (let [f-classes (partition-indices
                       support
                       (fn [index]
                         (if (top? (get fs index))
                           :top
                           (f-signature model (get policies index) observations t))))
            g-classes (partition-indices
                       support
                       (fn [index]
                         (g-signature model (get policies index) observations t)))
            matrix (habit-matrix (get-in model [:E :weights]) f-classes g-classes)]
        (when (rank-at-most-one? matrix)
          {:steps (vec (range (inc t))) :support support
           :f-classes (mapv :indices f-classes)
           :g-classes (mapv :indices g-classes)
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
  {:pre [(number? a) (number? b) (< a b)]
   :post [(number? %) (< a % b)]}
  (/ (+ a b) 2))

(defn- initial-sign-excluded? [direction enclosure]
  {:pre [(keyword? direction) (map? enclosure)] :post [(boolean? %)]}
  (cond
    (= direction :up) (pos? (:lo enclosure))
    (= direction :down) (neg? (:hi enclosure))
    :else false))

(defn- opposite-point-sign? [direction point-error]
  {:pre [(keyword? direction) (map? point-error)] :post [(boolean? %)]}
  (cond
    (= direction :up) (neg? (:hi point-error))
    (= direction :down) (pos? (:lo point-error))
    :else false))

(defn- search-cell [fuel direction near far enc point-error clear-cells steps]
  {:pre [(int? fuel) (>= fuel 0) (keyword? direction)
         (number? near) (number? far) (not= near far)
         (ifn? enc) (ifn? point-error) (vector? clear-cells)
         (int? steps) (>= steps 0)]
   :decreases fuel}
  (let [cell (if (< near far) [near far] [far near])
        enclosure (enc cell)]
    (cond
      (refusal? enclosure) enclosure
      (initial-sign-excluded? direction enclosure)
      {:search :clear :cells (conj clear-cells
                                   {:cell cell :enclosure enclosure})
       :steps (inc steps)}
      (zero? fuel)
      (let [far-error (point-error far)]
        (if (opposite-point-sign? direction far-error)
          (let [near-error (point-error near)]
            (bracket-result (first cell) (second cell)
                            (if (< near far) near-error far-error)
                            (if (< near far) far-error near-error)
                            (inc steps) :first-root-bracket clear-cells))
          {:search :uncertain :start near :cell cell :enclosure enclosure
           :zero-excluded-cells clear-cells :steps (inc steps)}))
      :else
      (let [middle (exact-midpoint (first cell) (second cell))
            near-result (search-cell (dec fuel) direction near middle enc point-error
                                     clear-cells (inc steps))]
        (cond
          (= :clear (:search near-result))
          (let [far-result (search-cell (dec fuel) direction middle far enc point-error
                                        (:cells near-result) (:steps near-result))]
            (if (= :uncertain (:search far-result))
              (let [far-error (point-error far)]
                (if (opposite-point-sign? direction far-error)
                  (let [root-cell (if (< (:start far-result) far)
                                    [(:start far-result) far] [far (:start far-result)])
                        start-error (point-error (:start far-result))]
                    (bracket-result (first root-cell) (second root-cell)
                                    (if (< (:start far-result) far) start-error far-error)
                                    (if (< (:start far-result) far) far-error start-error)
                                    (:steps far-result) :first-root-bracket
                                    (:zero-excluded-cells far-result)))
                  far-result))
              far-result))
          (= :uncertain (:search near-result))
          (let [far-error (point-error far)]
            (if (opposite-point-sign? direction far-error)
              (let [root-cell (if (< (:start near-result) far)
                                [(:start near-result) far] [far (:start near-result)])
                    start-error (point-error (:start near-result))]
                (bracket-result (first root-cell) (second root-cell)
                                (if (< (:start near-result) far) start-error far-error)
                                (if (< (:start near-result) far) far-error start-error)
                                (:steps near-result) :first-root-bracket
                                (:zero-excluded-cells near-result)))
              near-result))
          :else near-result)))))

(defn ^{:spec/lean "DarkTower.AIF.PrecisionExists.IsFirstRoot"} first-root-bracket
  "Walk from beta-prior toward bound. A cell is passed only when enc excludes
  zero over the whole cell with the initial sign. Cells containing zero are
  split near-first. At exhausted fuel, an opposite far-end sign brackets the
  first crossing; otherwise the result is indeterminate, which prevents a
  tangential zero from being skipped by endpoint sampling. Each subdivision
  spends two fuel units: one for its whole-cell enclosure and one reserved for
  the endpoint enclosure, so the recursive depth is floor(fuel/2)."
  [fuel beta-prior direction bound enc point-error]
  {:pre [(int? fuel) (>= fuel 0) (number? beta-prior)
         (exact-rational? beta-prior) (pos? beta-prior)
         (keyword? direction) (number? bound) (exact-rational? bound)
         (pos? bound) (ifn? enc) (ifn? point-error)
         (or (and (= direction :up) (< beta-prior bound))
             (and (= direction :down) (< bound beta-prior)))]
   :post [(map? %)]}
  (let [result (search-cell (quot fuel 2) direction beta-prior bound
                            enc point-error [] 0)]
    (if (= :uncertain (:search result))
      {:status :indeterminate :reason :first-root-zero-not-excluded
       :cell (:cell result) :enclosure (:enclosure result)
       :zero-excluded-cells (:zero-excluded-cells result)}
      result)))

(defn ^{:spec/lean "DarkTower.AIF.Trial.PrecisionSettledFromPrior"} settle-precision
  "Return the first-root cell reached from betaPrior, as specified by
  PrecisionFirstRoot.lean:170-171. IsFirstRoot.eq_prior (:61-67) selects the
  prior when its error is exactly zero. Exact F classes use identical rational
  priors and beliefs; exact G classes use identical future rollout states,
  outcomes, preferences, and novelty inputs; W ranges over the prior support
  (E>0, G finite), with F=top policies as one further F class. If W has rank
  at most one, W[k][g]=a_k*b_g and pi_i is proportional to
  E_i*exp(-F_k-G_g/beta); an F=top class has exp(-F_k)=0 and drops out of pi
  while staying in pi0, and since some F class is finite both pi.G and pi0.G
  equal nu.G with nu_g proportional to b_g*exp(-G_g/beta). Thus
  e(beta)=betaPrior-beta exactly. Otherwise whole-cell enclosures exclude
  intervening zeros. At t>=T, precisionSettled_final (Turn.lean:638)
  still gives beta=betaPrior exactly."
  [fuel model fs gs t context]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? fs) (vector? gs)
         (= (count fs) (count gs)) (int? t) (>= t 0) (map? context)]
   :post [(map? %)]}
  (let [beta-prior (:beta-prior model)]
    (cond
      (>= t (:horizon model))
      (bracket-result beta-prior beta-prior {:lo 0 :hi 0} {:lo 0 :hi 0}
                      0 :final-step [])
      :else
      (let [support (eligible-indices model fs gs)]
        (if (empty? support)
          {:status :indeterminate :reason :exists-settled-hypothesis-fails
           :lean "DarkTower.AIF.Trial.exists_settledFrom"}
          (let [[lower upper] (lean-bracket model gs)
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
                     :lean "DarkTower.AIF.PrecisionExists.IsFirstRoot.eq_prior")
              (and (= 0 (:lo error-prior)) (= 0 (:hi error-prior)))
              (bracket-result beta-prior beta-prior error-prior error-prior
                              0 :equal-prior [])
              (interval-contains-zero? error-prior)
              {:status :indeterminate :reason :prior-sign-uncertified
               :beta beta-prior :enclosure error-prior
               :lean "DarkTower.AIF.PrecisionExists.IsFirstRoot.eq_prior"}
              :else
              (let [direction (if (pos? (:lo error-prior)) :up :down)
                    bound (if (= direction :up) upper lower)
                    enc (fn [cell]
                          (precision-error-over-bracket fuel model cell fs gs))
                    point-error (fn [beta]
                                  (precision-error fuel model beta fs gs))]
                (first-root-bracket fuel beta-prior direction bound enc point-error)))))))))
