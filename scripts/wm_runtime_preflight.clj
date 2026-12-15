(ns wm-runtime-preflight
  "Read-only admission checks that must pass before a qualified WM click."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [futon2.aif.outer-state :as outer-state]))

(def self-heal-resource "wm/self-heal-runtime.edn")

(defn check
  "Return a typed admission result. State/makeup disagreement is evidence, not
  an exception escaping into a live click. Optional paths support falsifiers."
  ([] (check {}))
  ([{:keys [makeup-path state-path self-heal-config]
     :or {makeup-path outer-state/default-makeup-path
          state-path outer-state/default-state-path}}]
   (try
     (let [makeup (outer-state/load-makeup makeup-path)
           state (outer-state/read-state makeup state-path)
           config (or self-heal-config
                      (some-> self-heal-resource io/resource slurp edn/read-string))
           clauses {:makeup-state-current true
                    :self-heal-disabled (and (= :wm/self-heal-runtime-v1 (:schema config))
                                             (false? (:enabled? config)))}]
       (if (every? true? (vals clauses))
         {:status :ready :clauses clauses
          :makeup/sha256 (:makeup/sha256 makeup) :state-source (:source state)}
         {:status :refused :reason :runtime-preflight-clause-failed :clauses clauses}))
     (catch clojure.lang.ExceptionInfo e
       {:status :refused :reason (or (:kind (ex-data e)) :runtime-preflight-exception)
        :evidence (ex-data e)}))))

(defn -main [& _]
  (let [result (check)]
    (prn result)
    (when-not (= :ready (:status result))
      (System/exit 4))))
