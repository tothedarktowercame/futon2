(ns futon2.aif.task-policy-free-energy
  "F per task policy from an observed ending (R14 step 2,
  holes/labs/wm-contract/PLAN-R14-precision.md).

  The task choice (outer-select/select) scores rival policies over one
  outcome space: every benefit entry (a menu cascade or chain variant on one
  benefit) and stopping predict the click's ending class, and one is
  enacted. Each keeps q_pi(o) = A . q_pi(s_H), its predicted ending-class
  distribution at the horizon (selection-shared-prediction/ending-prediction,
  the scorer's own numbers). When the click's ending is observed, each
  policy's free energy is the accuracy term of Parr et al. 2022 eq. B.4:

    F_pi = -ln q_pi(o_observed)

  B is deterministic co-application (theta 1), so the complexity term is
  zero. This is the same surprisal the observation model's :condition
  returns for a belief (observation_model.clj, -ln sum_s q(s) A(o|s), via
  matched-observation-evidence/surprisal); it is read from the recorded
  q_pi(o) because the horizon belief itself is not retained (about 12 MB per
  entry on the live field, selection-shared-prediction/prediction-summary).

  Typed cases, none of them a number standing in for a missing one:
  * an ending that is not terminal (:not-yet-evaluated) is not an
    observation: no F term is written (Da Costa et al. 2020 eq. 8, terms
    only for observed epochs), and the result says the ending was
    unevaluated;
  * q_pi(o_observed) = 0 gives F = +inf, recorded as :F :infinite with
    status :observation-impossible-under-policy (a non-finite double cannot
    be digested into a receipt), never clipped;
  * a candidate whose record carries no q_pi(o) (a refused entry, or a
    selection recorded before R14 step 1) is typed :no-ending-prediction.

  Nothing reads these values yet (R14 steps 3-5); the choice is unchanged."
  (:require [futon2.aif.matched-observation-evidence :as evidence]))

(def terminal-ending-classes
  "The observed ending classes (outer-state/terminal-ending-classes; the
  outer-state test pins the two equal). Anything else is not an observation."
  #{:focused :related :unrelated :stop-the-line})

(def stopping-id
  "The key of the stopping candidate (the empty policy) in :by-candidate."
  :stopping)

(defn- trajectory-q
  "[q absence] from a :prediction :trajectory summary."
  [summary]
  (if-let [q (:ending-prediction summary)]
    [q nil]
    [nil (or (:ending-prediction-absent summary)
             (if (map? summary)
               (merge {:reason :selection-recorded-without-ending-prediction}
                      (select-keys summary [:status]))
               {:reason :no-prediction-summary}))]))

(defn candidate-predictions
  "Every candidate of a pinned selection record with its q_pi(o):
  [{:id :cascade-id :q | :absent}]. The candidates are the record's benefit
  entries (the units select scores and groups into classes) and stopping. A
  record without :benefit-entries falls back to its :cascades rows."
  [selection]
  (let [entries (:benefit-entries selection)
        rows (if (seq entries)
               (mapv (fn [e]
                       (let [q (:ending-prediction e)]
                         (cond-> {:id (:entry-id e) :cascade-id (:cascade-id e)}
                           q (assoc :q q)
                           (nil? q) (assoc :absent
                                           (or (:ending-prediction-absent e)
                                               {:reason :selection-recorded-without-ending-prediction})))))
                     entries)
               (mapv (fn [c]
                       (let [[q absent] (trajectory-q (get-in c [:prediction :trajectory]))]
                         (cond-> {:id (:id c) :cascade-id (:id c)}
                           q (assoc :q q)
                           absent (assoc :absent absent))))
                     (:cascades selection)))
        [sq sabsent] (trajectory-q (get-in selection [:abstention :prediction :trajectory]))]
    (conj rows (cond-> {:id stopping-id :cascade-id stopping-id}
                 sq (assoc :q sq)
                 sabsent (assoc :absent sabsent)))))

(defn candidate-free-energy
  "F_pi of one candidate for the observed terminal ending class."
  [{:keys [cascade-id q absent]} ending-class]
  (cond
    (nil? q)
    {:status :no-ending-prediction :cascade-id cascade-id
     :ending-class ending-class :absent absent}

    :else
    (let [qo (get q ending-class 0)]
      (if (zero? qo)
        {:status :observation-impossible-under-policy :cascade-id cascade-id
         :F :infinite :q-observed qo :ending-class ending-class}
        {:status :computed :cascade-id cascade-id
         :F (evidence/surprisal qo) :q-observed qo :ending-class ending-class}))))

(defn policy-free-energy
  "F_pi for every candidate of SELECTION (the pinned selection record) given
  the observed ENDING-CLASS. A non-terminal ending writes no F term."
  [selection ending-class]
  (if-not (contains? terminal-ending-classes ending-class)
    {:schema :wm/task-policy-free-energy-v1
     :status :ending-unevaluated
     :ending-class ending-class
     :reason :not-an-observation
     :law "Da Costa et al. 2020 eq. 8: F terms only for observed epochs"}
    {:schema :wm/task-policy-free-energy-v1
     :status :computed
     :ending-class ending-class
     :law "Parr et al. 2022 eq. B.4, accuracy term; B deterministic, complexity 0"
     :by-candidate (into {} (map (fn [c] [(:id c) (candidate-free-energy c ending-class)]))
                         (candidate-predictions selection))}))
