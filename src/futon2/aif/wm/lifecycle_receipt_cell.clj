(ns futon2.aif.wm.lifecycle-receipt-cell
  "WM-P3a: project one step-1 semantic observation cell from a genuine BUILD-1
  held click, bound to independently expected click/site bytes by the unchanged
  `decode-held-click` decoder.

  For a supported observed attempt the cell is the receipt's literal
  [observed-value cost-bucket]; for a verified operator return with no reading
  it is [nil cost-bucket] — the step-1 no-reading observation cell, not the
  step-0 :nothing event (LifecycleClickModel.lean `ModelRecordRepresentsTrial`:
  received `.observed o` maps to `observedOf (some o.value) o.cost`, received
  `.nothing cost` to `observedOf none cost`).

  This is symbolic only. The retained cost bucket was already declared and
  checked by the decoder; it is input here, not independently measured or
  inferred, and not a live receipt. No numeric observation index (that adapter
  is a later A07 packet), no token→bucket metering policy (P4-report: no
  declared mapping joins measured tokens to buckets), no outcome recomputation,
  no identifier normalisation. Decoder refusals pass through unchanged; any
  decoded shape outside the two supported verdicts fails closed. BUILD-1 v1
  does not support exhaustion, so no exhausted cell exists here."
  (:require [futon2.aif.wm.lifecycle-click-record :as record]))

(def ^:private observation-values #{:passing-witness :recorded-mismatch})
(def ^:private cost-buckets #{:low :medium :high :over-budget})

(defn held-click-observation-cell
  "Decode `bytes` against the independent `expected` site
  {:click-id :run-id :slot :source-sha256} via `decode-held-click`, then
  project the step-1 semantic observation cell.

  On success: {:status :ok :schema ... :click-id ... :run-id ... :slot ...
  :source-sha256 ... :observation-cell [observed-value-or-nil cost-bucket]}.
  The cell's first element is the literal :passing-witness/:recorded-mismatch
  for an observed attempt, or nil for a verified operator return (no reading).
  Any decoder refusal is returned unchanged; a decoded receipt that is neither
  supported verdict refuses with :unsupported-received."
  [bytes expected]
  (let [{:keys [status value] :as decoded} (record/decode-held-click bytes expected)]
    (if (not= :ok status)
      decoded
      (let [{:keys [received]} value
            site (select-keys value [:click-id :run-id :slot :source-sha256])
            tag (:tag received)
            cost (:cost received)]
        (cond
          (and (= :observed tag)
               (observation-values (:value received))
               (cost-buckets cost))
          (assoc site :status :ok :schema (:schema decoded)
                 :observation-cell [(:value received) cost])

          (and (= :nothing tag)
               (nil? (:value received))
               (cost-buckets cost))
          (assoc site :status :ok :schema (:schema decoded)
                 :observation-cell [nil cost])

          :else
          {:status :refused :reason :unsupported-received
           :detail {:problem :step-one-observation-cell
                    :source-sha256 (:source-sha256 value)}})))))
