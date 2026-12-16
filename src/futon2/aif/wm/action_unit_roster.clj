(ns futon2.aif.wm.action-unit-roster
  "Pure finite action-unit roster for the third WM AIF layer.

  The selected fitted cascade determines the allowable occurrence identities.
  From the compiled enabled frontier this producer emits the empty no-op and
  each singleton occurrence. It emits the complete co-application unit only
  when a source-pinned witness names exactly those members. It does not score,
  select, or enact a unit."
  (:require [clojure.string :as str]
            [futon2.aif.action-identity :as identity]))

(def schema :wm/action-unit-roster-v1)

(defn- pin? [x]
  (and (string? x) (not (str/blank? x))))

(defn- refuse! [reason detail]
  (throw (ex-info "War Machine action-unit roster refused"
                  {:kind :wm-action-unit-roster/refused
                   :reason reason
                   :detail detail})))

(defn- unit [kind members]
  (let [members (vec members)]
    {:unit-id (str "sha256:" (identity/digest [:wm/action-unit-v1 members]))
     :kind kind
     :members members}))

(defn produce
  "Derive the bounded generated-unit roster from one certified compiled
  cascade record. OCCURRENCE-IDS is the selected fitted cascade's complete
  occurrence inventory; every frontier member must belong to it.

  The complete frontier is one named co-application candidate, not an
  instruction to run it. Duplicate candidates collapse by member vector."
  [{:keys [selected-cascade-digest compiled-cascade-digest occurrence-ids frontier
           co-application-witness]}]
  (when-not (pin? selected-cascade-digest)
    (refuse! :selected-cascade-digest-absent selected-cascade-digest))
  (when-not (pin? compiled-cascade-digest)
    (refuse! :compiled-cascade-digest-absent compiled-cascade-digest))
  (when-not (and (sequential? occurrence-ids) (seq occurrence-ids))
    (refuse! :selected-occurrence-inventory-absent occurrence-ids))
  (when-not (sequential? frontier)
    (refuse! :enabled-frontier-absent frontier))
  (let [selected (vec occurrence-ids)
        selected-set (set selected)
        enabled (mapv #(if (map? %) (:occurrence-id %) %) frontier)]
    (when-not (= (count selected) (count selected-set))
      (refuse! :duplicate-selected-occurrence selected))
    (when (some nil? enabled)
      (refuse! :frontier-occurrence-identity-absent frontier))
    (when-not (= (count enabled) (count (set enabled)))
      (refuse! :duplicate-frontier-occurrence enabled))
    (when-let [outside (seq (remove selected-set enabled))]
      (refuse! :frontier-outside-selected-cascade (vec outside)))
    (when (and co-application-witness
               (not (and (map? co-application-witness)
                         (pin? (:source-pin co-application-witness))
                         (= enabled (vec (:members co-application-witness))))))
      (refuse! :co-application-witness-invalid co-application-witness))
    (let [raw (concat [(unit :no-op [])]
                      (map #(unit :singleton [%]) enabled)
                      (when (and (seq enabled) co-application-witness)
                        [(assoc (unit :co-application enabled)
                                :coherence-witness co-application-witness)]))
          candidates (->> raw
                          (reduce (fn [m candidate]
                                    (assoc m (:members candidate) candidate)) {})
                          vals
                          (sort-by (juxt (comp count :members) :unit-id))
                          vec)]
      {:schema schema
       :selected-cascade-digest selected-cascade-digest
       :compiled-cascade-digest compiled-cascade-digest
       :selected-occurrence-ids selected
       :enabled-frontier enabled
       :roster-pin (str "sha256:" (identity/digest candidates))
       :candidates candidates})))

(defn require-generated!
  "Return the selected unit only when its id and exact members occur in the
  roster. A forged id, an outside member, or a changed member set refuses."
  [roster selected-unit]
  (let [candidate (first (filter #(= (:unit-id selected-unit) (:unit-id %))
                                 (:candidates roster)))]
    (when-not (= candidate selected-unit)
      (refuse! :selected-unit-not-generated
               {:selected selected-unit
                :candidate candidate
                :roster-pin (:roster-pin roster)}))
    candidate))
