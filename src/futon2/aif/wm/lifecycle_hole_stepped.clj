(ns futon2.aif.wm.lifecycle-hole-stepped
  "One after-result stop at the layer-3 mission step. Only the serving JVM
  certifies (futon2 CLAUDE.md rule 4). A test JVM shows the mechanism and
  certifies nothing about the live machine. Today's live inputs only reach
  refusal. A0 remains open until a stepped run reaches observation and fill."
  (:require [futon2.aif.wm.debugger :as debugger]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]))

(def breakpoint [:after :mission-step])

(defn continue!
  "Deliver a permitted restart to the waiting worker. Reject substitution
  and retry before delivering anything to the debugger."
  [run-id restart]
  (when-not (#{:continue :abort} restart)
    (throw (ex-info "Mission step accepts only continue or abort"
                    {:kind :mission-step/invalid-restart :run-id run-id})))
  (debugger/continue! run-id restart))

(defn mission-step
  "Compute the actual K4 result once. An armed, attached stop holds the
  original object, including a refusal. Continue returns that object.
  Abort ends the step. The caller owns the run id and its dwell ledger."
  ([run-id ledger path-or-table pin handed]
   (mission-step run-id ledger path-or-table pin handed nil))
  ([run-id ledger path-or-table pin handed catalogue]
   (let [table (if (string? path-or-table)
                 (choice/read-before path-or-table (slurp path-or-table :encoding "UTF-8"))
                 path-or-table)
         replay (choice/replay table catalogue)
         result (if (= :refused (:status replay))
                  (choice/mission-step replay pin handed nil)
                  (choice/mission-step table pin handed (:columns replay)))]
     (if (and (debugger/attached?) (debugger/breakpoint-armed? breakpoint))
       (let [restart (debugger/await-restart!
                      {:run-id run-id :phase :mission-step
                       :debugger-dwell-ledger ledger
                       :debugger-has-stop-value? true :debugger-stop-value result}
                      (ex-info "After mission-step" {:kind :wm/phase-breakpoint
                                                     :phase :mission-step}))]
         (case (:action restart)
           :continue (:value restart)
           :abort {:status :aborted :reason :operator-abort :run-id run-id}
           (throw (ex-info "Unsupported mission-step restart"
                           {:kind :mission-step/invalid-restart :run-id run-id}))))
       result))))
