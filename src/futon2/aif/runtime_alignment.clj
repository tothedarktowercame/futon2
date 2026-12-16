(ns futon2.aif.runtime-alignment
  "Computable ideal/actual comparison for the canonical click boundary."
  (:require [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def schema :wm/runtime-alignment-receipt-v1)

(defn assess
  [{:keys [run-id click-id self-heal-enabled? aligned-hook incident-hook]}]
  (let [clauses {:identity (and (string? run-id) (string? click-id))
                 :self-heal-disabled (false? self-heal-enabled?)
                 :aligned-hook-invoked (true? (:invoked? aligned-hook))
                 :aligned-carrier-accepted (= :ready (:status aligned-hook))
                 :incident-hook-installed (true? (:installed? incident-hook))}]
    {:schema/id schema
     :run/id run-id
     :click/id click-id
     :status (if (every? true? (vals clauses)) :aligned :refused)
     :clauses clauses
     :actual {:self-heal (if self-heal-enabled? :enabled :disabled)
              :aligned-hook (:status aligned-hook)
              :incident-hook (:status incident-hook)}}))
