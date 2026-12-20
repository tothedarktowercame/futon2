(ns futon2.aif.wm.structure-seed-promotion-patch
  "Operational clauses for the held M-structure-seed-promotion compile phase."
  (:require [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def ^:private expected-cascade-digest
  "2bd05bab11c3e357f6003e5c10ad3f13437353eb52e01d8f2b17876ca269fe0d")

(defn decisions
  "Return the four operational clauses owed by the held compile phase."
  [{:keys [cascade-digest phase] :as context}]
  (when-not (= {:cascade-digest expected-cascade-digest :phase :compile}
               (select-keys context [:cascade-digest :phase]))
    (throw (ex-info "Patch context does not identify the held compile phase"
                    {:kind :wm/patch-context-mismatch
                     :expected {:cascade-digest expected-cascade-digest
                                :phase :compile}
                     :actual {:cascade-digest cascade-digest
                              :phase phase}})))
  {[
    "operator/stop-when-residual-defect-density-is-readable" 1]
   {:operation :apply
    :capability :wm/pattern-apply
    :consumes [:promotion-cycle/inhabitation-rate
               :promotion-cycle/loss-of-loss-threshold]
    :produces [:promotion-cycle/stop-decision]
    :completion-check [:inhabitation-rate-reported
                       :documented-epsilon-applied
                       :stop-decision-recorded]}

   ["operator/keep-repairing-until-the-machine-is-ready" 1]
   {:operation :apply
    :capability :wm/pattern-apply
    :consumes [:promotion-cycle/inhabitation-rate
               :promotion-cycle/readiness-threshold]
    :produces [:promotion-cycle/readiness-decision]
    :completion-check [:readiness-defined-by-checks
                       :passing-check-count-reported
                       :first-all-passing-cycle-stops]}

   ["apparatus/stop-loops-that-run-but-change-nothing" 1]
   {:operation :apply
    :capability :wm/pattern-apply
    :consumes [:promotion-cycle/inhabitation-history
               :promotion-cycle/loss-of-loss-threshold]
    :produces [:promotion-cycle/stop-record
               :promotion-cycle/restart-condition]
    :completion-check [:stopped-loop-recorded
                       :last-cycle-output-recorded
                       :restart-condition-recorded
                       :non-reappearance-checked]}

   ["mmca/threshold-shaped-events" 1]
   {:operation :apply
    :capability :wm/pattern-apply
    :consumes [:promotion-cycle/loss-episode-durations
               :promotion-cycle/loss-of-loss-threshold]
    :produces [:promotion-cycle/threshold-sensitivity-report]
    :completion-check [:episode-duration-distribution-computed
                       :distribution-compared-with-epsilon
                       :epsilon-reported-with-derived-values
                       :tail-rate-reported]}})
