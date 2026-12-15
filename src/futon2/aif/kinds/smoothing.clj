(ns futon2.aif.kinds.smoothing
  "Independent forward-backward recomputation for the smoothing trust
  boundary.  Recorded vectors are accepted only by equality to this result."
  (:require [futon2.aif.action-identity :as identity]
            [futon2.aif.kinds.model :as model]
            [futon2.aif.kinds.transitions :as transitions]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(defn- normalize [xs]
  (let [z (reduce + 0.0 xs)]
    (when (pos? z) (mapv #(/ % z) xs))))

(defn observation-likelihood [kind-model observation state]
  (Math/exp
   (reduce
    + 0.0
    (map-indexed
     (fn [m {:keys [received? vector]}]
       (if received?
         (reduce + 0.0
                 (map #(* (double %1) (Math/log (double %2)))
                      vector (get-in kind-model [:az m state])))
         0.0)) observation))))

(defn recompute
  [kind-model transition-kernel initial-belief observations actions]
  (let [n-s (count initial-belief)]
    (cond
      (empty? observations) {:status :refused :reason :smoothing/no-observations}
      (not= (count actions) (dec (count observations)))
      {:status :refused :reason :smoothing/action-count}
      :else
      (let [forward
            (loop [t 0 prior initial-belief rows []]
              (if (= t (count observations))
                rows
                (let [filtered (model/infer kind-model prior (get observations t))]
                  (if (not= :ready (:status filtered))
                    filtered
                    (let [posterior (:posterior filtered)
                          next-prior (when (< t (count actions))
                                       (transitions/predict transition-kernel
                                                            (get actions t) posterior))]
                      (recur (inc t) next-prior (conj rows posterior)))))))]
        (if (map? forward)
          forward
          (let [backward
                (loop [t (dec (count observations))
                       next-beta (vec (repeat n-s 1.0)) rows {}]
                  (if (neg? t)
                    rows
                    (let [beta
                          (if (= t (dec (count observations)))
                            next-beta
                            (let [u (get actions t)
                                  next-observation (get observations (inc t))]
                              (mapv
                               (fn [s]
                                 (reduce + 0.0
                                         (for [s-next (range n-s)]
                                           (* (get-in transition-kernel [u s-next s])
                                              (observation-likelihood kind-model next-observation s-next)
                                              (get next-beta s-next)))))
                               (range n-s))))]
                      (recur (dec t) beta (assoc rows t beta)))))
                smoothed (mapv (fn [t]
                                 (normalize (mapv * (get forward t) (get backward t))))
                               (range (count observations)))
                body {:filters forward :smoothed smoothed :actions actions}]
            {:status :ready :result body
             :receipt {:schema/id :wm/recomputed-smoothing-v1
                       :model-digest (identity/digest kind-model)
                       :transition-digest (identity/digest transition-kernel)
                       :input-digest (identity/digest {:initial initial-belief
                                                       :observations observations
                                                       :actions actions})
                       :result-digest (identity/digest body)}}))))))

(defn certify-recorded [recomputed recorded]
  (if (= :ready (:status recomputed))
    (let [expected (get-in recomputed [:result :smoothed])]
      {:valid? (= expected recorded) :expected expected :recorded recorded
       :receipt (when (= expected recorded) (:receipt recomputed))})
    {:valid? false :reason (:reason recomputed)}))
