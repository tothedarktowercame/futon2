(ns futon2.aif.wm.plan-generated-end
  "Exact generated end predictions for supplied DoubleSquares."
  (:require [clojure.set :as set]
            [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.model :as model]
            [futon2.aif.wm.hole-fit :as fit]
            [futon2.aif.wm.plan-habit-descent :as descent]))

(defn- reaches-guarded? [edges guarded id]
  (loop [pending (get edges id) visited #{}]
    (when-let [entry (seq pending)]
      (let [next-id (first entry)]
        (cond
          (contains? guarded next-id) true
          (contains? visited next-id) (recur (rest entry) visited)
          :else (recur (into (rest entry) (get edges next-id))
                       (conj visited next-id)))))))

(defn enabled-frontier
  "Construction.lean:334–335 actionsNow. A guarded member is enabled if
  no guarded member is reachable from it by a nonempty containment path.
  An unguarded intermediate member can carry a path. K44 can check direct
  edges only because it requires every member's guard to hold."
  [squares c s]
  (let [guarded (into #{} (filter (fn [id]
                                   (let [{:keys [needs yields spoiled-by]} (squares id)]
                                     (fit/guard? {:if needs :then yields :spoiled-by spoiled-by}
                                                 s))))
                      c)
        successors (into {}
                         (for [a c]
                           [a (for [b c
                                    :when (and (not= a b)
                                               (seq (set/intersection (:yields (squares a))
                                                                      (:needs (squares b)))))]
                                b)]))]
    (into #{} (remove #(reaches-guarded? successors guarded %)) guarded)))

(defn- invalid-theta [squares c]
  (some (fn [id]
          (let [theta (:in-effect (squares id))]
            (when-not (and (or (integer? theta) (ratio? theta)) (<= 0 theta 1))
              {:status :refused :reason :invalid-theta :square id})))
        c))

(defn cascade-step-row
  "Construction.lean:193–199,366–369 and CoApplicationKernel.lean:99–103.
  Each frontier member independently succeeds with its :in-effect mass.
  Fold the success and failure branches, merging equal fact sets at each
  step. Return a sparse distribution, omitting zero masses."
  [squares c s]
  (or (invalid-theta squares c)
      (let [row (reduce (fn [row id]
                          (let [{:keys [in-effect yields]} (squares id)]
                            (reduce-kv (fn [next-row state mass]
                                         (-> next-row
                                             (update state (fnil +' 0) (*' mass (- 1 in-effect)))
                                             (update (set/union state yields) (fnil +' 0) (*' mass in-effect))))
                                       {} row)))
                        {s 1} (enabled-frontier squares c s))]
        (into {} (filter (comp pos? val)) row))))

(defn- subsets [ids]
  (reduce (fn [sets id] (into sets (map #(conj % id) sets))) [#{}] ids))

(defn generated-weights
  "CascadeBuildGeneratedEndCompare.lean:11–34. The menu has 2^(|p-squares| * t1)
  policies. Mask unit base weights by GeneratesUnits and normalize. The
  all-empty policy ensures a positive denominator. Policies using squares
  outside the partial have zero weight and are omitted."
  [squares p-squares start t1]
  (if-not (pos-int? t1)
    {:status :refused :reason :invalid-horizon}
    (let [units (subsets p-squares)
          policies (mapv #(mapv units %) (model/enumerate-policies units t1))
          masked (descent/generated-unit-habit squares (zipmap policies (repeat 1))
                                              start p-squares)
          total (reduce +' (vals masked))]
      (update-vals masked #(/ % total)))))

(defn- action-model [squares start units]
  ;; Every trajectory stays in the closure of start under unions of yields.
  (let [ids (reduce set/union #{} units)
        states (vec (reduce (fn [states id]
                              (let [yields (:yields (squares id))]
                                (into states (map #(set/union % yields)) states)))
                            #{start} ids))
        row (fn [unit state]
              (let [mass (cascade-step-row squares unit state)]
                (mapv #(get mass % 0) states)))]
    {:states states
     :D (mapv #(if (= % start) 1 0) states)
     :B (into {} (map (fn [unit] [unit (mapv #(row unit %) states)])) units)}))

(defn end-row
  "CascadeBuildGeneratedEnd.lean:14–38 mixEnd. The partial determines the
  weights. Each policy step applies cascadeStep with that step's unit as
  the cascade, starting from the preceding distribution. Return positive
  finish masses only."
  [squares p-squares start t1]
  (let [weights (generated-weights squares p-squares start t1)]
    (or (when (= :refused (:status weights)) weights)
        (invalid-theta squares p-squares)
        (let [supported (filter (comp pos? val) weights)
              units (set (mapcat key supported))
              model (action-model squares start units)]
          (reduce (fn [row [policy weight]]
                    (let [rollout (belief/rollout-state model policy t1)]
                      (reduce (fn [acc [finish mass]]
                                (if (pos? mass)
                                  (update acc finish (fnil +' 0) (*' weight mass))
                                  acc))
                              row (map vector (:states model) rollout))))
                  {} supported)))))
