(ns futon2.aif.kinds.lean-bridge
  "Executable bridge from the frozen TightInformative Lean fixture to the
  Clojure model."
  (:require [clojure.edn :as edn]
            [futon2.aif.kinds.model :as model]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(defn close-vector? [expected actual tolerance]
  (and (= (count expected) (count actual))
       (every? true? (map #(<= (Math/abs (- (double %1) (double %2))) tolerance)
                           expected actual))))

(defn check-fixture [path]
  (let [fixture (edn/read-string (slurp path))
        tolerance (:tolerance fixture)
        built (model/build-model (:model-input fixture) (:precision fixture))
        inferred (when (= :ready (:status built))
                   (model/infer (:model built) (:prior fixture) (:observation fixture)))
        clauses {:schema (= :wm/lean-tight-informative-v1 (:schema/id fixture))
                 :authority (= "check_record" (get-in fixture [:authority :theorem]))
                 :model (= :ready (:status built))
                 :tempered
                 (and (= :ready (:status built))
                      (every? true?
                              (map #(close-vector? %1 %2 tolerance)
                                   (get-in fixture [:expected :tempered-informative])
                                   (get-in built [:model :az 1]))))
                 :inference (= :ready (:status inferred))
                 :posterior (and (= :ready (:status inferred))
                                 (close-vector? (get-in fixture [:expected :posterior])
                                                (:posterior inferred) tolerance))}]
    {:valid? (every? true? (vals clauses)) :clauses clauses
     :fixture fixture :built built :inferred inferred}))
