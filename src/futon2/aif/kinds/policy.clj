(ns futon2.aif.kinds.policy
  "Finite policy rollout, decomposed expected free energy, posterior, and
  action mass over the learned transition kernel."
  (:require [futon2.aif.kinds.model :as model]
            [futon2.aif.kinds.transitions :as transitions]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(defn- refusal [reason & [detail]]
  (merge {:status :refused :reason reason} detail))

(defn rollout
  [kind-model transition-kernel initial-belief actions]
  (loop [belief initial-belief actions actions trajectory [] total 0.0]
    (if (empty? actions)
      {:status :ready :trajectory trajectory :g total}
      (let [u (first actions)
            predicted (transitions/predict transition-kernel u belief)
            scored (model/expected-free-energy kind-model predicted)]
        (if (not= :ready (:status scored))
          (refusal :policy/g {:cause (:reason scored)})
          (recur predicted (rest actions)
                 (conj trajectory {:action-index u :predicted predicted
                                   :g (:g scored) :by-kind (:by-kind scored)})
                 (+ total (:g scored))))))))

(defn score
  "Score exactly the finite policies supplied by the fixed roster."
  [kind-model transition-kernel initial-belief policies]
  (let [n-actions (count transition-kernel)]
    (cond
      (empty? policies) (refusal :policy/empty)
      (not= (count policies) (count (set (map :policy-id policies))))
      (refusal :policy/duplicate-id)
      (not-every? #(and (keyword? (:policy-id %)) (vector? (:actions %))
                        (seq (:actions %))
                        (every? (fn [u] (and (integer? u) (<= 0 u (dec n-actions))))
                                (:actions %))) policies)
      (refusal :policy/actions)
      :else
      (let [rows (mapv (fn [p]
                         (merge (select-keys p [:policy-id :actions :policy-pin])
                                (select-keys (rollout kind-model transition-kernel
                                                      initial-belief (:actions p))
                                             [:status :trajectory :g]))) policies)]
        (if (every? #(= :ready (:status %)) rows)
          {:status :ready :rows rows}
          (refusal :policy/rollout))))))

(defn posterior
  "Q(pi) proportional to habit(pi) * exp(-beta*G(pi)); action mass is the
  posterior mass of policies whose first action is that action."
  [scored habits beta]
  (let [rows (:rows scored)]
    (cond
      (not= :ready (:status scored)) (refusal :posterior/scores)
      (not= (count rows) (count habits)) (refusal :posterior/habit-dimension)
      (not (and (number? beta) (pos? beta))) (refusal :posterior/temperature)
      (not-every? #(and (number? %) (not (neg? %))) habits)
      (refusal :posterior/habit)
      :else
      (let [weights (mapv (fn [habit row]
                            (* (double habit) (Math/exp (- (* (double beta) (:g row))))))
                          habits rows)
            z (reduce + 0.0 weights)]
        (if-not (pos? z)
          (refusal :posterior/zero-mass)
          (let [q (mapv #(/ % z) weights)
                masses (reduce (fn [m [row p]]
                                 (update m (first (:actions row)) (fnil + 0.0) p))
                               {} (map vector rows q))
                ranked (sort-by (comp - val) masses)
                top (first ranked)
                second-mass (some-> ranked second val)]
            {:status :ready :policy-posterior q :action-masses masses
             :selected-action (when (or (nil? second-mass) (> (val top) second-mass))
                                (key top))
             :abstain-reason (when (and second-mass (= (val top) second-mass))
                               :posterior/exact-action-tie)}))))))
