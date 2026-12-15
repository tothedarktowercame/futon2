(ns futon2.aif.kinds.migration
  "Honest classification of legacy run records.  Missing modern evidence is
  an explicit migration gap; it is never synthesized from a default."
  (:require [futon2.aif.action-identity :as identity]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def required-evidence
  [:run-pin :ending :stage :lower-stopped-estimate :lower-checker-receipt
   :roster-pin :enacted-binding-pin :recomputed-smoothing :stop-test-value])

(defn classify [legacy-record]
  (let [missing (vec (filter #(nil? (get legacy-record %)) required-evidence))
        source-pin (:run-pin legacy-record)]
    (cond
      (not (string? (:run/id legacy-record)))
      {:status :refused :reason :migration/run-identity}
      (not (string? source-pin))
      {:status :unreplayable :reason :migration/source-unpinned
       :run/id (:run/id legacy-record) :missing [:run-pin]}
      (seq missing)
      {:status :unreplayable :reason :migration/evidence-gaps
       :run/id (:run/id legacy-record) :source-pin source-pin :missing missing
       :receipt {:schema/id :wm/legacy-migration-v1 :outcome :unreplayable
                 :source-pin source-pin :gaps missing}}
      :else
      {:status :eligible :run/id (:run/id legacy-record) :source-pin source-pin
       :receipt {:schema/id :wm/legacy-migration-v1 :outcome :eligible
                 :source-pin source-pin
                 :evidence-digest (identity/digest
                                   (select-keys legacy-record required-evidence))}})))
