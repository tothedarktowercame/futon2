(ns futon2.aif.wm.plan-habit-descent
  "Situated action habits on supplied squares and outcomes."
  (:require [clojure.set :as set]
            [futon2.aif.wm.hole-fit :as fit]))

(defn- enabled-unit? [squares available unit]
  ;; actionsNow is evaluated on the proposed unit. Once all guards hold,
  ;; any direct edge already violates the frontier condition. Conversely
  ;; without a direct edge there is no nonempty Reach path.
  (and (every? (fn [id]
                 (let [{:keys [needs yields spoiled-by]} (squares id)]
                   (fit/guard? {:if needs :then yields :spoiled-by spoiled-by}
                               available)))
               unit)
       (not-any? (fn [[a b]]
                   (seq (set/intersection (:yields (squares a)) (:needs (squares b)))))
                 (for [a unit b unit :when (not= a b)] [a b]))))

(defn generates-units?
  "Construction.lean:429–447 GeneratesUnits. Each square supplies :needs
  (DoubleSquare.needs, the union of IF, HOWEVER and BECAUSE), :yields
  (thenYields), and optionally :spoiled-by (spoiledBy, empty if omitted).
  A unit can use earlier yields, never its own. Every member must be
  enabled together by actionsNow (Construction.lean:334–335)."
  [squares start cascade policy]
  (loop [remaining (seq policy) used #{} available start]
    (if-let [unit (first remaining)]
      (and (set/subset? unit cascade)
           (empty? (set/intersection used unit))
           (every? #(set/subset? (:needs (squares %)) available) unit)
           (enabled-unit? squares available unit)
           (recur (next remaining)
                  (set/union used unit)
                  (reduce #(set/union %1 (:yields (squares %2))) available unit)))
      true)))

(defn generated-unit-habit
  "Keep every E1 policy, masking those outside GeneratesUnits to zero
  (Construction.lean:635–641)."
  [squares e1 start cascade]
  (into {} (map (fn [[policy weight]]
                  [policy (if (generates-units? squares start cascade policy) weight 0)]))
        e1))

(defn situated-handed
  "Read the visible start and partial squares (CascadeBuildSituatedHabit.lean:25–26)."
  [{[start partial] :snapshot}]
  {:situation start :cascade (:squares partial)})

(defn descend
  "HabitLink.descend (DeepLink.lean:329–345) sums each outcome's generated
  policy weight times its mass without normalization. Return :weights and
  :support-empty? even when every weight is zero. The three-argument form
  uses the common E1 policy length as T1. Supply T1 explicitly to check
  against an external horizon. This function hands down only the habit."
  ([squares e1 outcome-mass]
   (let [policy (first (keys e1))]
     (descend squares e1 outcome-mass (when (vector? policy) (count policy)))))
  ([squares e1 outcome-mass t1]
   (cond
     (empty? e1) {:status :refused :reason :empty-e1}
     (not (every? #(and (vector? %) (= t1 (count %)) (every? set? %)) (keys e1)))
     {:status :refused :reason :invalid-policy}
     (not (every? #(and (number? %) (<= 0 %) (not= ##Inf %)) (vals e1)))
     {:status :refused :reason :invalid-e1-weight}
     (not (every? #(and (or (integer? %) (ratio? %)) (<= 0 %)) (vals outcome-mass)))
     {:status :refused :reason :invalid-outcome-mass}
     :else
     (let [weights (reduce-kv
                    (fn [totals outcome mass]
                      (let [{:keys [situation cascade]} (situated-handed outcome)
                            row (generated-unit-habit squares e1 situation cascade)]
                        (reduce-kv (fn [acc policy weight]
                                     (update acc policy +' (*' weight mass)))
                                   totals row)))
                    (zipmap (keys e1) (repeat 0))
                    outcome-mass)]
       {:weights weights :support-empty? (not-any? pos? (vals weights))}))))
