(ns futon2.aif.selection-shared-prediction
  "Shadow of outer-select's policy grouping, keyed on the SHARED scorer's own
  prediction instead of outer-score's (M-cascade-live-causal; Joe 2026-11-25
  19:34, \"Let's do that now\": retire the special-track task selection. This
  handoff is the shadow step: it changes NO decision; outer-select/select
  carries it under :shared-prediction-shadow and every existing key stays
  byte-identical).

  What is still special to selection (retirement-plan.md row C1): each
  cascade's :prediction :outcomes comes from outer-score/outer-model +
  score-model, fed by outer-state's carried :state-counts/:c/:gain-counts;
  prediction-classes groups cascades by the digest of those outcomes and
  stopping-equivalence compares them with abstention-score's prediction.

  The shared scorer (selection-canonical-g/score ->
  cascade-coapply-g/compare-at-horizon, the same G the work run uses) already
  predicts: each scored entry's [:certificate :steps] carries the per-step
  predicted :belief (cascade-observation-scoring/score-candidate), and the
  stopping entry has the same shape. So a policy's prediction can be read off
  the shared scorer with no outer-state at all.

  The shared prediction of an entry is its per-step belief trajectory
  ([:certificate :steps] -> [{:tau :belief}]) and NOTHING else:

  * The trajectory determines the ending class the selection channel emits:
    the class-emission observation model reads the horizon belief, so two
    entries with the same trajectory have the same predicted ending class at
    every tau -- the analogue of outer-score's :outcomes.
  * The trajectory already contains what differs between policies: which
    tokens the cascade's patterns produce and when. G, the fired-pattern
    parameters, and the pick are already separate components of the class
    key (g-units, parameters-digest) or of the class itself, so digesting
    them again here would only double-count them.
  * It excludes the certificate's scores (risk/ambiguity/want terms): those
    are the G terms, not the prediction; grouping on them would split
    policies that predict identically but score differently, which the old
    grouping never did either.

  A refused entry has no trajectory: its shared prediction is typed
  {:status :no-shared-prediction :reason ...} and it groups under that typed
  absence, never under a digest of nothing.

  Stopping-equivalence: an entry is stopping-equivalent under the shadow when
  its shared-prediction digest equals the canonical stopping entry's. With
  theta 1 the co-application transition is deterministic, so a cascade whose
  patterns never fire keeps the initial state at every step, exactly as the
  empty policy does -- the shared analogue of \"predicts stopping\"."
  (:require [futon2.aif.action-identity :as identity]))

(defn shared-prediction
  "The shared prediction of one canonical scored entry (a row of
  selection-canonical-g/score's :by-id or its :stopping): the per-step
  belief trajectory from its certificate. A refused entry has none, typed."
  [entry]
  (if (= :scored (:status entry))
    (let [steps (get-in entry [:certificate :steps])]
      (if (and (sequential? steps) (every? #(and (contains? % :tau) (contains? % :belief)) steps))
        {:status :ok
         :trajectory (mapv #(select-keys % [:tau :belief]) steps)}
        {:status :no-shared-prediction :reason :certificate-steps-incomplete
         :entry (:cascade-id entry)}))
    {:status :no-shared-prediction :reason (or (:status entry) :unknown)
     :refusal (:refusal entry) :entry (:cascade-id entry)}))

(defn shared-prediction-digest
  "Canonical digest of an entry's shared prediction trajectory, or nil when
  the entry has none (typed absence is the caller's key component instead)."
  [entry]
  (let [sp (shared-prediction entry)]
    (when (= :ok (:status sp))
      (identity/digest (:trajectory sp)))))

(defn ending-prediction
  "q_pi(o) at the horizon: the predicted ending-class distribution of one
  scored entry, A . q_pi(s_H), exactly as the scorer computed it. It is the
  class-emission model's :score :prediction on the entry's last certificate
  step (cascade-observation-scoring/score-candidate queries every step with
  the entry's own target; the last step is tau = horizon, where the emission
  is the terminal class). The scorer's own numbers: nothing is recomputed.
  R14 step 1 (PLAN-R14-precision.md): F_pi at consumption reads this.
  When the scorer recorded per-epoch predictions (:ending-predictions, R14
  2a), this is their first element, q_pi(o_1): for a chain that is pick 1's
  ending predicted from pick 1's units alone (Parr B.4: the state at click 1
  does not depend on later picks), not the whole-chain row's horizon class.
  Returns nil when the entry is not scored or carries no class prediction
  for click 1 (the caller types the absence)."
  [entry]
  (when (= :scored (:status entry))
    (let [steps (get-in entry [:certificate :steps])
          last-step (when (and (sequential? steps) (seq steps)) (last steps))
          eps (:ending-predictions entry)
          q (if (vector? eps) (first eps) (:prediction last-step))]
      (when (and (= :class-emission (get-in entry [:observation-model :kind]))
                 (map? q) (seq q)
                 (every? #(and (number? %) (<= 0 %)) (vals q)))
        q))))

(defn prediction-summary
  "What a selection record keeps of an entry's shared prediction: its
  canonical digest and step count, not the trajectory itself. The trajectory
  of one cascade over the live field is about 12 MB (9 steps of beliefs over
  every admitted item); keeping all of them made the 2026-12-04 selection
  record 332 MB and hashing them again took most of the 19-minute selection.
  It also keeps the entry's predicted ending-class distribution
  (:ending-prediction, see ending-prediction), a handful of numbers, so F_pi
  can be computed when the ending is observed (R14 step 1); an entry whose
  scorer output carries none keeps the typed :ending-prediction-absent.
  A refused entry keeps its typed absence."
  [entry]
  (let [sp (shared-prediction entry)]
    (if (= :ok (:status sp))
      (let [q (ending-prediction entry)]
        (cond-> {:status :ok
                 :trajectory-digest (identity/digest (:trajectory sp))
                 :steps (count (:trajectory sp))}
          q (assoc :ending-prediction q)
          ;; R14 2a: q_pi(o_1) .. q_pi(o_k), one per click epoch of a chain
          ;; (selection-canonical-g/score); one element for a single pick
          ;; or stopping. Its first element is :ending-prediction.
          (vector? (:ending-predictions entry))
          (assoc :ending-predictions (:ending-predictions entry))
          ;; R14 piece 1: T, the length the predictions were padded to.
          (:trial-length entry)
          (assoc :trial-length (:trial-length entry))
          (not (vector? (:ending-predictions entry)))
          (assoc :ending-predictions-absent {:reason :scorer-recorded-no-epoch-predictions})
          (nil? q) (assoc :ending-prediction-absent
                          (let [e1 (first (:ending-predictions entry))]
                            (if (= :no-ending-prediction (:status e1))
                              e1
                              {:reason :no-class-emission-prediction-at-horizon})))))
      sp)))

(defn canonical-prediction-classes
  "The same shape as outer-select/prediction-classes but keyed on
  [shared-prediction digest, g-units, parameters-digest]: the prediction is
  the shared scorer's own trajectory, so no outer-state feeds the grouping.

  ENTRIES: canonical entries (scored or refused). CASCADES: the corresponding
  outer-select cascade records (same order as in the evidence), which carry
  :G and [:prediction :parameters]. g-units-fn and parameters-digest-fn are
  outer-select/g-units and outer-select/parameters-digest, passed in so this
  namespace stays off outer-select's require path (outer-select requires
  this one for the shadow). Returns classes with :id :members
  :representative :g-units :parameters-digest :shared-prediction-digest
  (:no-shared-prediction typed when a member entry is refused)."
  [cascades canonical-by-id g-units-fn parameters-digest-fn]
  (let [key-of (fn [c]
                 ;; A cascade that already carries its prediction summary
                 ;; (outer-select) is keyed on that digest; otherwise the
                 ;; trajectory is read from the canonical entry and hashed.
                 (let [summary (get-in c [:prediction :trajectory])
                       sp (if (contains? summary :trajectory-digest)
                            summary
                            (prediction-summary (get canonical-by-id (:id c))))]
                   (if (= :ok (:status sp))
                     [(:trajectory-digest sp)
                      (g-units-fn (:G c))
                      (parameters-digest-fn c)]
                     [(:reason sp)
                      (g-units-fn (:G c))
                      (parameters-digest-fn c)])))
        ;; Each key once: the digest is the expensive part.
        keyed (mapv (fn [c] [(key-of c) c]) cascades)
        groups (reduce (fn [m [k c]] (update m k (fnil conj []) c)) {} keyed)]
    (mapv (fn [k]
            (let [members (get groups k) representative (first members)
                  refused? (not (string? (first k)))]
              (assert (every? #(= (second k) (g-units-fn (:G %))) members))
              (cond-> {:id (identity/sha256 (pr-str (if (nth k 2) k (subvec k 0 2))))
                       :g-units (second k)
                       :parameters-digest (nth k 2)
                       :members (mapv :id members)
                       :representative (:id representative)
                       :pick (:pick representative)}
                (not refused?) (assoc :shared-prediction-digest (first k))
                refused? (assoc :no-shared-prediction {:reason (first k)}))))
          (distinct (map first keyed)))))
