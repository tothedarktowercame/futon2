(ns futon2.aif.wm.plan-habit
  "CascadeBuild.buildHabit on supplied catalogues, horizon and weights."
  (:require [futon2.aif.generic.model :as model]
            [futon2.aif.wm.plan-observation :as plan]))

(defn policies
  "Enumerate all length-horizon policies over the two explicit catalogues
  of IDs and hand-over (CascadeBuild.lean:137–141). Return move vectors in
  generic policy order. An empty catalogue is distinct from an absent one."
  [squares joinings horizon]
  (cond
    (not (pos-int? horizon)) {:status :refused :reason :invalid-horizon}
    (or (nil? squares) (nil? joinings)) {:status :refused :reason :missing-catalogue}
    :else
    (let [moves (vec (distinct (concat (map #(vector :add-square %) squares)
                                       (map #(vector :add-joining %) joinings)
                                       [[:hand-over]])))]
      (mapv #(mapv moves %) (model/enumerate-policies moves horizon)))))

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

(defn allowable?
  "CascadeBuild.Allowable (lines 298–310, 370–386). Every move must be
  fresh at its own step. The sequence must hand over and the supplied
  good predicate must accept the resulting square and joining sets."
  [good policy]
  (let [built (reduce (fn [partial move]
                        (if (fresh? move partial)
                          (plan/step move partial)
                          (reduced nil)))
                      plan/partial-start policy)]
    (and (some? built)
         (not= :building (:phase built))
         (boolean (good (:squares built) (:joinings built))))))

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
      (some #(not (contains? e0 %)) menu) {:status :refused :reason :missing-policy}
      (not-every? number? (vals e0)) {:status :refused :reason :invalid-weight}
      (some neg? (vals e0)) {:status :refused :reason :negative-weight}
      :else
      (let [weights (into {} (map (fn [policy]
                                   [policy (if (allowable? good policy) (e0 policy) 0)]))
                          menu)]
        (if (some pos? (vals weights))
          weights
          {:status :refused :reason :all-zero-habit})))))
