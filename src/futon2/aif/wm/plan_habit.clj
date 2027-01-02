(ns futon2.aif.wm.plan-habit
  "CascadeBuild.buildHabit on supplied catalogues, horizon and weights."
  (:require [futon2.aif.generic.model :as model]
            [futon2.aif.wm.plan-observation :as plan]))

(defn- square-move [id]
  [:add-square id])

(defn- joining-move [id]
  [:add-joining id])

(defn- member?
  "Whether X is = to an element of the vector XS, scanned in order."
  [xs x]
  {:pre [(vector? xs)]}
  (let [index 0]
    ^{:decreases (-' (count xs) index)}
    (loop [index index]
      (cond
        (= (count xs) index) false
        (= x (get xs index)) true
        :else (recur (inc index))))))

(defn- append-distinct
  "Append each element of the vector ITEMS to the vector KEPT, in order,
  unless it is already there (the first occurrence wins, as in distinct)."
  [kept items]
  {:pre [(vector? kept) (vector? items)]}
  (let [index 0 kept kept]
    ^{:decreases (-' (count items) index)}
    (loop [index index kept kept]
      (if (< index (count items))
        (recur (inc index)
               (if (member? kept (get items index))
                 kept
                 (conj kept (get items index))))
        kept))))

(defn- index-moves
  "The moves named by one policy of action indices, in order."
  [moves indices]
  {:pre [(vector? moves) (vector? indices)]}
  (let [index 0 out []]
    ^{:decreases (-' (count indices) index)}
    (loop [index index out out]
      (if (< index (count indices))
        (recur (inc index) (conj out (nth moves (get indices index))))
        out))))

(defn- index-policies
  "Each index policy of POLICIES mapped to its moves, in order."
  [moves policies]
  {:pre [(vector? moves) (vector? policies)]}
  (let [index 0 out []]
    ^{:decreases (-' (count policies) index)}
    (loop [index index out out]
      (if (< index (count policies))
        (recur (inc index) (conj out (index-moves moves (get policies index))))
        out))))

(defn policies
  "Enumerate all length-horizon policies over the two explicit catalogues
  of IDs and hand-over (CascadeBuild.lean:137–141). Return move vectors in
  generic policy order. An empty catalogue is distinct from an absent one."
  [squares joinings horizon]
  (cond
    (not (pos-int? horizon)) {:status :refused :reason :invalid-horizon}
    (or (nil? squares) (nil? joinings)) {:status :refused :reason :missing-catalogue}
    :else
    (let [moves (-> []
                    (append-distinct (mapv square-move squares))
                    (append-distinct (mapv joining-move joinings))
                    (append-distinct [[:hand-over]]))]
      (index-policies moves (model/enumerate-policies moves horizon)))))

(defn- subsets-of-size [ids k]
  (if (zero? k)
    [[]]
    (for [i (range (inc (- (count ids) k)))
          rest-ids (subsets-of-size (subvec ids (inc i)) (dec k))]
      (into [(ids i)] rest-ids))))

(defn- permutations [ids]
  (if (empty? ids)
    [[]]
    (for [id ids
          tail (permutations (remove #{id} ids))]
      (into [id] tail))))

(defn orders
  "SituatedAllowedPlans.orders and moves, without joinings. Test each
   final set once, then pad every order with at least one hand-over."
  [squares horizon good]
  (let [ids (vec (distinct squares))]
    (vec (for [k (range (min horizon (inc (count ids))))
               subset (subsets-of-size ids k)
               :when (good (set subset) #{})
               order (permutations subset)]
           (into (mapv #(vector :add-square %) order)
                 (repeat (- horizon k) [:hand-over]))))))

(defn- fresh? [[move id] partial]
  (case move
    :add-square (and (= :building (:phase partial))
                     (not (contains? (:squares partial) id)))
    :add-joining (and (= :building (:phase partial))
                      (not (contains? (:joinings partial) id)))
    :hand-over true))

(defn- built-partial
  "Step the policy's moves from CascadeBuild.start in order. Nil at the
  first move that is not fresh at its own step."
  [moves]
  {:pre [(vector? moves)]}
  (let [index 0 partial plan/partial-start]
    ^{:decreases (-' (count moves) index)}
    (loop [index index partial partial]
      (cond
        (= (count moves) index) partial
        (fresh? (get moves index) partial)
        (recur (inc index) (plan/step (get moves index) partial))
        :else nil))))

(defn allowable?
  "CascadeBuild.Allowable (lines 298–310, 370–386). Every move must be
  fresh at its own step. The sequence must hand over and the supplied
  good predicate must accept the resulting square and joining sets."
  [good policy]
  (let [built (built-partial (into [] policy))]
    (and (some? built)
         (not= :building (:phase built))
         (boolean (good (:squares built) (:joinings built))))))

(defn- missing-policy?
  "Whether some policy of MENU, in order, is not a key of E0."
  [e0 menu]
  {:pre [(vector? menu)]}
  (let [index 0]
    ^{:decreases (-' (count menu) index)}
    (loop [index index]
      (cond
        (= (count menu) index) false
        (contains? e0 (get menu index)) (recur (inc index))
        :else true))))

(defn- masked-habit
  "The map from each policy of MENU, in order, to its E0 weight when the
  policy is allowable and to zero otherwise. GOOD is called once per
  policy that reaches it, in menu order."
  [good e0 menu]
  {:pre [(vector? menu)]}
  (let [index 0 weights {}]
    ^{:decreases (-' (count menu) index)}
    (loop [index index weights weights]
      (if (< index (count menu))
        (recur (inc index)
               (assoc weights (get menu index)
                      (if (allowable? good (get menu index)) (get e0 (get menu index)) 0)))
        weights))))

(defn build-habit
  "Mask the supplied E0 map by Allowable, retaining every policy key
  (CascadeBuild.lean:522–541). An all-zero result is refused because
  Trial.exists_settledFrom (PrecisionExists.lean:354–360) requires a
  positive habit weight with finite F and G. This check is necessary
  for that hypothesis. The trial still needs the finite scores."
  [squares joinings horizon good e0]
  (let [menu (policies squares joinings horizon)]
    (cond
      (= :refused (:status menu)) menu
      (not (map? e0)) {:status :refused :reason :invalid-habit}
      (missing-policy? e0 menu) {:status :refused :reason :missing-policy}
      (not-every? number? (vals e0)) {:status :refused :reason :invalid-weight}
      (some neg? (vals e0)) {:status :refused :reason :negative-weight}
      :else
      (let [weights (masked-habit good e0 menu)]
        (if (some pos? (vals weights))
          weights
          {:status :refused :reason :all-zero-habit})))))
