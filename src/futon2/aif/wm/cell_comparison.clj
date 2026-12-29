(ns futon2.aif.wm.cell-comparison
  "Pure readouts of retained values against independently cited Lean entries."
  (:require [futon2.aif.action-identity :as identity]))

(def lean-cells
  "Layer and square numbers follow wm-cell-ledger.md. A law without a
  numerical instance has neither a :value nor a corresponding :input."
  {[1 2] {:path "DarkTower/WarMachine/LifecycleUpper.lean"
          :declarations ["UpperObservation" "delivered" "outcomeOf" "NeedsWork" "CandidatesAreLive"]
          :mathlib-sha "ad0db87b0a81d36b83c578d71cacb6b9a52071f5"
          :hypotheses
          (str "Given an UpperField, finite candidate indices and decidable equality on "
               "candidates and missions, outcomeOf reads the focused candidate, its claim "
               "truth and whether every candidate of that mission holds. CandidatesAreLive "
               "requires admission and lifecycle states from intake. Its two directions "
               "require exactly the holes of admitted missions whose belief is below "
               "threshold. The field tags alone do not supply a focused state.")}})

(defn- enclosure? [value]
  (and (map? value) (number? (:lo value)) (number? (:hi value))))

(defn compare-cell
  "Keep the runtime value and Lean citation together. A numerical comparison
  requires the same revision and a present, matching input digest. Input data
  includes the pins, settings and indexing order. A law alone needs no
  fabricated input. Use inclusive bounds, never the midpoint."
  [stop-record lean-entry]
  (let [runtime (:value stop-record)
        expected (:value lean-entry)
        revision (:mathlib-sha stop-record)
        digest (get-in stop-record [:input :digest])
        law (select-keys lean-entry [:path :declarations :mathlib-sha :hypotheses])
        result {:runtime runtime :lean lean-entry}]
    (cond
      (or (not revision) (not= revision (:mathlib-sha lean-entry)))
      (assoc result :status :revision-mismatch)

      (nil? expected)
      (assoc result :status :no-lean-value :law law)

      (or (not digest) (not= digest (get-in lean-entry [:input :digest])))
      (assoc result :status :input-mismatch)

      (and (enclosure? expected) (number? runtime))
      (assoc result :status (if (<= (:lo expected) runtime (:hi expected))
                              :match :outside-enclosure))

      (and (enclosure? runtime) (number? expected))
      (assoc result :status (if (<= (:lo runtime) expected (:hi runtime))
                              :match :outside-enclosure))

      :else (assoc result :status (if (= runtime expected) :match :mismatch)))))

(defn- field-value [{:keys [entries counts selectable pins]}]
  (let [tags (into {} (map (juxt :id :tag)) entries)
        with-p1 (count (filter #(= :ok (get-in pins [:p1 % :status])) selectable))]
    {:counts (merge counts (frequencies (vals tags))
                    {:ids (count entries) :selectable-with-p1 with-p1})
     :tags tags}))

(defn field-cell
  "Project a K65 field result without changing it. K64 supplies :pins but
  no repository revision. The caller may associate the observed :futon0-sha
  on a projection copy. Without that pin there is no comparable input digest.
  The field has no trial settings. Preserve the actual K31 entry order."
  [field-result]
  (let [{:keys [status entries pins futon0-sha mathlib-sha]} field-result
        inputs {:layer 1 :cell 2 :phase :field :turn 0
                :pins {:futon0-sha futon0-sha :field pins}
                :order (mapv :id entries)}
        input (cond-> {:data inputs}
                (and futon0-sha pins) (assoc :digest (identity/digest inputs)))]
    (assoc inputs
           :mathlib-sha (or mathlib-sha (get-in lean-cells [[1 2] :mathlib-sha]))
           :input input
           :value (if (= :ok status)
                    (field-value field-result)
                    (select-keys field-result [:status :reason])))))
