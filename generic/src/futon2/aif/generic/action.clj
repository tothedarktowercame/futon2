(ns futon2.aif.generic.action
  "Sound interval enclosures of action masses, and selection over generic finite policy vectors.

  Mirrors DarkTower.AIF.Trial.actionMass and Selects (Turn.lean:478-485).
  Vector position i represents Fin n value i and exact ratios are Q embedded
  in R. No midpoint ordering is used."
  )

(defn- exact-rational? [value]
  (or (integer? value) (ratio? value)))

(defn- refusal? [value]
  {:pre [(map? value)] :post [(boolean? %)]}
  (= :refused (:status value)))

(defn- sum-endpoint [posterior policies t action endpoint]
  {:pre [(vector? posterior) (vector? policies) (= (count posterior) (count policies))
         (int? t) (>= t 0) (int? action) (>= action 0) (keyword? endpoint)
         (every? map? posterior)
         (every? (fn [row] (exact-rational? (get row endpoint))) posterior)
         (every? vector? policies)]
   :post [(number? %) (exact-rational? %)]}
  (reduce (fn [total index]
            (if (= action (get (get policies index) t))
              (+' total (get (get posterior index) endpoint))
              total))
          0 (vec (range (count policies)))))

(defn- interval-metadata [posterior-result]
  {:pre [(map? posterior-result)] :post [(map? %)]}
  (cond-> {}
    (= true (:all-weights-zero posterior-result))
    (assoc :all-weights-zero true)))

(defn- raw-masses [posterior policies t actions]
  {:pre [(vector? posterior) (vector? policies) (= (count posterior) (count policies))
         (int? t) (>= t 0) (vector? actions) (every? int? actions)
         (every? vector? policies) (every? map? posterior)
         (every? (fn [row] (and (exact-rational? (:lo row)) (exact-rational? (:hi row)))) posterior)]}
  (let [i 0]
    ^{:decreases (-' (count actions) i)}
    (loop [i i result []]
      (if (= i (count actions))
        result
        (let [action (get actions i)
              interval {:lo (sum-endpoint posterior policies t action :lo)
                        :hi (sum-endpoint posterior policies t action :hi)}]
          (recur (inc' i) (conj result interval)))))))

(defn- complement-mass [raw action]
  {:pre [(vector? raw) (int? action) (<= 0 action) (< action (count raw))
         (every? map? raw)
         (every? (fn [row] (and (exact-rational? (:lo row)) (exact-rational? (:hi row)))) raw)]}
  (let [interval (get raw action)
        candidates (range (count raw))
        other-lo (reduce (fn [total i]
                           (if (= action i) total (+' total (:lo (get raw i)))))
                         0 candidates)
        other-hi (reduce (fn [total i]
                           (if (= action i) total (+' total (:hi (get raw i)))))
                         0 candidates)]
    {:lo (max (:lo interval) (-' 1 other-hi))
     :hi (min (:hi interval) (-' 1 other-lo))}))

(defn ^{:spec/lean "DarkTower.AIF.Trial.actionMass"} action-mass
  "Sum posterior boxes for policies whose Fin T action at step t is u.
  When real posterior mass sums to one, complement bounds are also sound:
  mass(u)=1-sum_{u'!=u}mass(u'), so max(sum lo,1-sum other hi) is a lower
  bound and min(sum hi,1-sum other lo) is an upper bound. The complement is
  not used for ENNReal's all-zero posterior."
  [posterior-result policies t n-actions]
  {:pre [(map? posterior-result) (vector? policies) (int? t) (>= t 0)
         (int? n-actions) (pos? n-actions)
         (or (refusal? posterior-result)
             (and (vector? (:posterior posterior-result))
                  (= (count (:posterior posterior-result)) (count policies))
                  (every? map? (:posterior posterior-result))
                  (every? (fn [row]
                            (and (exact-rational? (:lo row)) (exact-rational? (:hi row))
                                 (<= (:lo row) (:hi row))))
                          (:posterior posterior-result))))
         (every? (fn [policy]
                   (and (vector? policy) (< t (count policy))
                        (int? (get policy t)) (<= 0 (get policy t))
                        (< (get policy t) n-actions)))
                 policies)]
   :post [(or (map? %) (and (vector? %) (= n-actions (count %))))]}
  (if (refusal? posterior-result)
    posterior-result
    (let [posterior (:posterior posterior-result)
          actions (vec (range n-actions))
          raw (raw-masses posterior policies t actions)
          all-zero (= true (:all-weights-zero posterior-result))
          metadata (interval-metadata posterior-result)
          i 0]
      ^{:decreases (-' n-actions i)}
      (loop [i i result []]
        (if (= i n-actions)
          result
          (let [mass (if all-zero {:lo 0 :hi 0} (complement-mass raw i))]
            (recur (inc' i) (conj result (merge mass metadata)))))))))

(defn- dominates-all? [masses action]
  {:pre [(vector? masses) (int? action) (>= action 0) (< action (count masses))
         (every? map? masses)
         (every? (fn [mass]
                   (and (exact-rational? (:lo mass)) (exact-rational? (:hi mass))
                        (<= (:lo mass) (:hi mass))))
                 masses)]
   :post [(boolean? %)]}
  (reduce (fn [dominates candidate]
            (and dominates
                 (or (= action candidate)
                     (>= (:lo (get masses action)) (:hi (get masses candidate))))))
          true (vec (range (count masses)))))

(defn- dominated? [masses action]
  {:pre [(vector? masses) (int? action) (>= action 0) (< action (count masses))
         (every? map? masses)
         (every? (fn [mass]
                   (and (exact-rational? (:lo mass)) (exact-rational? (:hi mass))
                        (<= (:lo mass) (:hi mass))))
                 masses)]
   :post [(boolean? %)]}
  (reduce (fn [dominated candidate]
            (or dominated
                (and (not (= action candidate))
                     (> (:lo (get masses candidate)) (:hi (get masses action))))))
          false (vec (range (count masses)))))

(defn- degenerate-equal? [masses actions]
  {:pre [(vector? masses) (vector? actions)
         (every? (fn [a] (and (int? a) (>= a 0) (< a (count masses)))) actions)
         (every? (fn [a]
                   (let [mass (get masses a)]
                     (and (map? mass)
                          (exact-rational? (:lo mass)) (exact-rational? (:hi mass))
                          (<= (:lo mass) (:hi mass)))))
                 actions)]
   :post [(boolean? %)]}
  (if (empty? actions)
    false
    (let [first-mass (get masses (first actions))]
      (and (= (:lo first-mass) (:hi first-mass))
           (every? (fn [action]
                     (= [(:lo first-mass) (:hi first-mass)]
                        [(:lo (get masses action)) (:hi (get masses action))]))
                   actions)))))

(defn ^{:spec/lean "DarkTower.AIF.Trial.Selects"} select-action
  "Certify Selects by interval dominance, or return every action not strictly
  dominated. Exact equal degenerate leaders each satisfy Selects."
  [masses]
  {:pre [(vector? masses) (seq masses) (every? map? masses)
         (every? (fn [mass]
                   (and (exact-rational? (:lo mass)) (exact-rational? (:hi mass))
                        (<= (:lo mass) (:hi mass))))
                 masses)]
   :post [(map? %) (keyword? (:status %))]}
  (let [actions (vec (range (count masses)))
        all-zero (every? (fn [mass] (= true (:all-weights-zero mass))) masses)
        dominators (filterv (fn [action] (dominates-all? masses action)) actions)]
    (cond
      all-zero
      {:status :selected-tied :actions actions :all-weights-zero true
       :witness :ennreal-zero-div}
      (= 1 (count dominators))
      {:status :selected :action (first dominators)
       :witness :interval-dominance}
      (and (> (count dominators) 1) (degenerate-equal? masses dominators))
      {:status :selected-tied :actions dominators
       :witness :exact-equal-masses}
      :else
      {:status :indeterminate :reason :action-masses-overlap
       :candidates (filterv (fn [action] (not (dominated? masses action))) actions)})))

(defn certify-tie
  "Refine an overlap using the trial's complete supported policy signatures. Each
  [F class, G class, exact habit weight] fixes the same unnormalised weight
  E exp(-F-G/beta) for every beta in the shared bracket. Equal multisets
  therefore give equal action sums under the common normalisation. All
  other actions are strictly dominated, so each candidate satisfies Selects."
  [selection policies t signatures]
  {:pre [(map? selection) (vector? policies) (int? t) (>= t 0) (map? signatures)]
   :post [(map? %) (keyword? (:status %))]}
  (let [candidates (:candidates selection)
        by-action (group-by (fn [entry] (get-in policies [(key entry) t])) signatures)
        multisets (mapv #(frequencies (map second (get by-action %))) candidates)]
    (if (and (= :action-masses-overlap (:reason selection))
             (> (count candidates) 1)
             (every? seq multisets)
             (apply = multisets))
      {:status :selected-tied :actions candidates :witness :certified-equal-signatures}
      selection)))
