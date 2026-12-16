(ns futon2.aif.wm.action-construction
  "Construct one action-selection trial over generated action units.

  This adapter joins the finite roster producer to the common three-layer
  trial law.  It never invents scores and never reuses the planning layer's
  score: each candidate must carry action-model provenance.  The result is a
  pure decision receipt; enactment remains a separate, exact-member gate."
  (:require [clojure.string :as str]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.wm.action-unit-roster :as roster]
            [futon2.aif.wm-layer-trial :as layer-trial]))

(def schema :wm/action-construction-decision-v1)
(def score-authority :wm/action-generative-model-v1)
(def diagram-schema :diagramprover/wm-action-construction-roster-v1)

(defn- pin? [x]
  (and (string? x) (not (str/blank? x))))

(defn- refuse! [reason detail]
  (throw (ex-info "War Machine action construction refused"
                  {:kind :wm-action-construction/refused
                   :reason reason
                   :detail detail})))

(defn- score-map [scores]
  (when-not (and (vector? scores) (seq scores))
    (refuse! :action-scores-absent scores))
  (when-not (= (count scores) (count (set (map :unit-id scores))))
    (refuse! :duplicate-action-score-identity (mapv :unit-id scores)))
  (into {} (map (juxt :unit-id identity)) scores))

(defn produce
  "Produce one action-layer decision from a generated ROSTER.

  SCORES must cover the roster exactly.  Every row names the action model
  authority and a source pin and supplies the four fields consumed by the
  common trial law (`unit-id`, `habit`, `f`, `g`).  COUNTS, BETA and WITNESS
  are passed to that law without defaults.  DIAGRAM-RECEIPT identifies the
  structural construction that generated the candidate universe; it is not
  allowed to stand in for the action model or its G values."
  [{:keys [trial-id roster scores beta counts witness diagram-receipt]}]
  (when-not (= roster/schema (:schema roster))
    (refuse! :action-roster-invalid (:schema roster)))
  (let [by-id (score-map scores)
        candidate-ids (mapv :unit-id (:candidates roster))
        score-ids (mapv :unit-id scores)]
    (when-not (= (set candidate-ids) (set score-ids))
      (refuse! :action-score-roster-mismatch
               {:roster candidate-ids :scores score-ids}))
    (doseq [unit-id candidate-ids]
      (let [score (get by-id unit-id)]
        (when-not (= score-authority (:authority score))
          (refuse! :action-score-authority-invalid
                   {:unit-id unit-id :authority (:authority score)}))
        (when-not (pin? (:source-pin score))
          (refuse! :action-score-unpinned
                   {:unit-id unit-id :source-pin (:source-pin score)}))))
    (when-not (and (map? diagram-receipt)
                   (= diagram-schema (:schema diagram-receipt))
                   (= :structural-construction-not-G-or-enactment
                      (:claim-scope diagram-receipt))
                   (pin? (:source-pin diagram-receipt))
                   (pin? (:result-digest diagram-receipt))
                   (= (:roster-pin roster) (:roster-pin diagram-receipt))
                   (= candidate-ids
                      (mapv :unit-id (:candidates diagram-receipt)))
                   (every? #(and (= 1 (:application-count %))
                                 (pin? (:result-digest %)))
                           (:candidates diagram-receipt)))
      (refuse! :diagram-receipt-unpinned diagram-receipt))
    (let [trial (layer-trial/produce
                 {:role :action-selection
                  :trial-id trial-id
                  :roster-pin (:roster-pin roster)
                  :candidates
                  (mapv (fn [unit-id]
                          (let [{:keys [habit f g]} (get by-id unit-id)]
                            {:id unit-id :habit habit :f f :g g}))
                        candidate-ids)
                  :beta beta
                  :counts counts
                  :witness witness})
          selected-id (:selected trial)
          selected (first (filter #(= selected-id (:unit-id %))
                                  (:candidates roster)))
          selected (roster/require-generated! roster selected)]
      {:schema schema
       :trial trial
       :roster-pin (:roster-pin roster)
       :selected-cascade-digest (:selected-cascade-digest roster)
       :compiled-cascade-digest (:compiled-cascade-digest roster)
       :selected-unit selected
       :enacted-members (:members selected)
       :score-authority score-authority
       :score-input-digest (identity/digest scores)
       :diagram-receipt diagram-receipt
       :decision-digest
       (identity/digest [schema trial selected (:members selected)
                         score-authority scores diagram-receipt])})))

(defn require-enactment!
  "Return MEMBERS only when they are exactly the selected generated unit.
  This is the final pure gate before an external executor may be reached."
  [decision members]
  (when-not (= schema (:schema decision))
    (refuse! :action-decision-invalid (:schema decision)))
  (when-not (= (vec members) (vec (:enacted-members decision)))
    (refuse! :selected-enacted-mismatch
             {:selected (:enacted-members decision)
              :offered (vec members)}))
  (vec members))

(defn require-bound-decision!
  "Return the selected member vector only when DECISION belongs to the exact
  selected/compiled cascade and its selected trial identity and enactment
  projection agree.  FRONTIER is the complete enabled occurrence inventory;
  the selected unit may be empty, singleton, or a witnessed subset of it."
  [decision selected-cascade-digest compiled-cascade-digest frontier]
  (when-not (= schema (:schema decision))
    (refuse! :action-decision-invalid (:schema decision)))
  (when-not (= selected-cascade-digest (:selected-cascade-digest decision))
    (refuse! :selected-cascade-mismatch
             {:expected selected-cascade-digest
              :actual (:selected-cascade-digest decision)}))
  (when-not (= compiled-cascade-digest (:compiled-cascade-digest decision))
    (refuse! :compiled-cascade-mismatch
             {:expected compiled-cascade-digest
              :actual (:compiled-cascade-digest decision)}))
  (when-not (= (get-in decision [:selected-unit :unit-id])
               (get-in decision [:trial :selected]))
    (refuse! :trial-selected-unit-mismatch
             {:trial-selected (get-in decision [:trial :selected])
              :unit-id (get-in decision [:selected-unit :unit-id])}))
  (let [members (require-enactment! decision
                                    (get-in decision [:selected-unit :members]))
        frontier-set (set frontier)]
    (when-let [outside (seq (remove frontier-set members))]
      (refuse! :selected-unit-outside-frontier (vec outside)))
    (when-not (= (count members) (count (set members)))
      (refuse! :selected-unit-duplicates members))
    members))
