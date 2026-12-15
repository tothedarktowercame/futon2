(ns futon2.aif.kinds.transitions
  "Learned task-state transitions.  The action index is the enacted fitted
  binding or cascade, never merely a retrieved pattern id."
  (:require [futon2.aif.action-identity :as identity]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def schema :wm/learned-transitions-v1)

(defn- refusal [reason & [detail]]
  (merge {:status :refused :reason reason} detail))

(defn- positive-cube? [b]
  (and (vector? b) (seq b)
       (every? #(and (vector? %) (seq %)
                     (every? (fn [row]
                               (and (vector? row) (seq row)
                                    (every? (fn [x] (and (number? x) (pos? x))) row))) %)) b)))

(defn- square-cube? [b]
  (let [n-s (count (first b))]
    (and (pos? n-s)
         (every? #(and (= n-s (count %))
                       (every? (fn [row] (= n-s (count row))) %)) b))))

(defn pair-mass
  "Recomputed pairwise smoothing under each enacted action.  STEPS contain
  the independently recomputed :smoothed vectors and the transition from
  step t to t+1 is indexed by step t's :action-index."
  [steps n-actions n-states]
  (reduce
   (fn [mass [before after]]
     (let [u (:action-index before)]
       (reduce (fn [m [s-next s]]
                 (update-in m [u s-next s] +
                            (* (double (get (:smoothed after) s-next))
                               (double (get (:smoothed before) s)))))
               mass
               (for [s-next (range n-states) s (range n-states)] [s-next s]))))
   (vec (repeat n-actions (vec (repeat n-states (vec (repeat n-states 0.0))))))
   (partition 2 1 steps)))

(defn advance
  "Lean LearnedTransitions.Valid: after = omega*before + eta*pairMass."
  [before steps {:keys [omega eta enacted-binding-count]}]
  (let [n-actions (count before)
        n-states (count (first before))]
    (cond
      (not (positive-cube? before)) (refusal :transition/before-positive)
      (not (square-cube? before)) (refusal :transition/state-shape)
      (not= n-actions enacted-binding-count) (refusal :transition/action-shape)
      (not (and (number? omega) (< 0 omega) (<= omega 1)))
      (refusal :transition/omega)
      (not (and (number? eta) (<= 0 eta))) (refusal :transition/eta)
      (< (count steps) 2) (refusal :transition/consecutive-steps)
      (not-every? #(and (vector? (:smoothed %)) (= n-states (count (:smoothed %)))
                        (every? (fn [x] (and (number? x) (<= 0 x 1))) (:smoothed %))) steps)
      (refusal :transition/recomputed-smoothing)
      (not-every? #(and (integer? (:action-index %))
                        (<= 0 (:action-index %) (dec n-actions))
                        (string? (:enactment-receipt-pin %))) (butlast steps))
      (refusal :transition/enacted-binding)
      :else
      (let [mass (pair-mass steps n-actions n-states)
            after (mapv (fn [u]
                          (mapv (fn [s-next]
                                  (mapv (fn [s]
                                          (+ (* omega (get-in before [u s-next s]))
                                             (* eta (get-in mass [u s-next s]))))
                                        (range n-states)))
                                (range n-states)))
                        (range n-actions))
            receipt {:schema/id schema :scope :learned
                     :before-digest (identity/digest before)
                     :after-digest (identity/digest after)
                     :pair-mass-digest (identity/digest mass)
                     :omega omega :eta eta
                     :enactment-receipts (mapv :enactment-receipt-pin (butlast steps))}]
        {:status :ready :before before :pair-mass mass :after after :receipt receipt}))))

(defn kernel
  "Column-normalize transition counts: P(next-state | current-state, action)."
  [counts]
  (mapv (fn [action]
          (let [n-s (count action)]
            (mapv (fn [s-next]
                    (mapv (fn [s]
                            (let [z (reduce + (map #(get-in action [% s]) (range n-s)))]
                              (/ (get-in action [s-next s]) z)))
                          (range n-s)))
                  (range n-s))))
        counts))

(defn predict [transition-kernel action-index state-belief]
  (let [table (get transition-kernel action-index)]
    (mapv (fn [s-next]
            (reduce + 0.0 (map-indexed
                           (fn [s p] (* (double p) (get-in table [s-next s])))
                           state-belief)))
          (range (count state-belief)))))
