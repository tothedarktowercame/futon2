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

;; ---------------------------------------------------------------------------
;; R14 piece 3: F summed over a trial's observed epochs.
;;
;; A trial (task-trial, :outer/trial) pins every policy's padded predictions
;; :q, one per action. SPM indexing: o_1 is observed before action 1, and the
;; ending after action k is o_{k+1}; the carrier's :q[k-1] is the prediction
;; of that ending. So when consumption reads the ending after the trial's
;; k-th action, every policy is scored against its own :q[k-1], whatever
;; action was enacted (all rival policies are scored on the same outcomes and
;; none is removed by past action):
;;
;;   F_pi,k = -ln q_pi[k-1](o_{k+1})
;;   F_pi   = sum over observed epochs of F_pi,k   (Parr 2022 B.4; Da Costa
;;            et al. 2020 eq. 8: F over past outcomes)
;;
;; Typed cases: an enacted empty action (:stop) has no run and no ending, and
;; an ending that is not terminal is not an observation; both record the
;; epoch with :term :none and add no F. q(o) = 0 gives :infinite, and a sum
;; with an :infinite term is :infinite. A trial with no observed term has no
;; summed F (consumers read the epoch-1 common term per the trial's
;; :f-source); 0 is never written for "not yet observed".

(def ^:private stop-action
  "The empty action (task-trial/stop-action; that namespace requires this
  one, so the keyword is repeated here)."
  :stop)

(defn trial-epoch-term
  "The :observed entry for TRIAL's current epoch k, given what consumption
  read after the k-th action: {:run-id :ending-class :action}. ACTION is the
  enacted task (a pick) or :stop. Returns
    {:epoch k :run-id :action :ending-class :F {policy-id F | :infinite}}
  for an observed terminal ending, or the same without :F and with
  :term :none :reason (:empty-action-no-ending | :not-an-observation)."
  [trial {:keys [run-id ending-class action]}]
  (let [k (:epoch trial)
        base (cond-> {:epoch k}
               action (assoc :action action)
               run-id (assoc :run-id run-id))]
    (cond
      (= stop-action action)
      (assoc base :term :none :reason :empty-action-no-ending)

      (not (contains? terminal-ending-classes ending-class))
      (assoc base :ending-class ending-class :term :none :reason :not-an-observation)

      :else
      (assoc base :ending-class ending-class
             :F (into {}
                      (map (fn [{:keys [id q]}]
                             [id (:F (candidate-free-energy
                                      {:cascade-id id :q (nth q (dec k))}
                                      ending-class))]))
                      (:policies trial))))))

(defn trial-observe
  "TRIAL with the epoch term for OBS (see trial-epoch-term) appended to
  :observed and :epoch advanced by one. Every action epoch advances, whether
  or not it adds a term. Refuses (ex-info :kind :trial-complete) once all T
  action epochs are recorded (:epoch is T + 1)."
  [trial obs]
  (let [{:keys [epoch T]} trial]
    (when (> epoch T)
      (throw (ex-info "Outer trial refused: trial-complete"
                      {:status :refused :kind :trial-complete :epoch epoch :T T})))
    (-> trial
        (update :observed conj (trial-epoch-term trial obs))
        (update :epoch inc))))

(defn- add-f [a b]
  (if (or (= :infinite a) (= :infinite b)) :infinite (+ a b)))

(defn trial-free-energy
  "F_pi summed over TRIAL's observed epochs, for every policy:
    {:status :computed :epochs [k ...] :by-policy {id F | :infinite}}
  or, when no epoch has added a term, {:status :no-observed-epoch
  :f-source (:f-source trial)} with no number for any policy."
  [trial]
  (let [terms (filter :F (:observed trial))]
    (if (empty? terms)
      {:status :no-observed-epoch :f-source (:f-source trial)}
      {:status :computed
       :law "Parr et al. 2022 eq. B.4 summed over observed epochs (Da Costa et al. 2020 eq. 8)"
       :epochs (mapv :epoch terms)
       :by-policy (into {}
                        (map (fn [{:keys [id]}]
                               [id (reduce add-f (map #(get-in % [:F id]) terms))]))
                        (:policies trial))})))
