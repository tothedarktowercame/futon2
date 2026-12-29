(ns futon2.aif.wm.entry-field-stepped
  "Retain the field intake result at an armed after-stop. Only the serving
  JVM certifies a stop. A test JVM demonstrates the mechanism."
  (:require [futon2.aif.wm.debugger :as debugger]
            [futon2.aif.wm.entry-field :as field]))

(def breakpoint [:after :field])

(defn continue!
  "Only release the retained field or abort. Reject retry and substitution
  before delivering a restart to the waiting worker."
  [run-id restart]
  (when-not (#{:continue :abort} restart)
    (throw (ex-info "Field step accepts only continue or abort"
                    {:kind :field/invalid-restart :run-id run-id})))
  (debugger/continue! run-id restart))

(defn field-step
  "Read the whole field once. An attached, armed stop holds the original
  result, including a refusal. The caller owns the run id and dwell ledger."
  [run-id ledger]
  (let [result (field/read-field!)]
    (if (and (debugger/attached?) (debugger/breakpoint-armed? breakpoint))
      (let [restart (debugger/await-restart!
                     {:run-id run-id :phase :field
                      :debugger-dwell-ledger ledger
                      :debugger-has-stop-value? true :debugger-stop-value result}
                     (ex-info "After field" {:kind :wm/phase-breakpoint :phase :field}))]
        (case (:action restart)
          :continue (:value restart)
          :abort {:status :aborted :reason :operator-abort :run-id run-id}
          (throw (ex-info "Unsupported field restart"
                          {:kind :field/invalid-restart :run-id run-id}))))
      result)))
