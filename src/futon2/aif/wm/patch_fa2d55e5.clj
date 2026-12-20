(ns futon2.aif.wm.patch-fa2d55e5
  "Compile-phase repair for the held M-stack-stereolithography cascade."
  (:require [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(defn decisions
  "Return the operational clauses owed by this cascade and phase."
  [{:keys [cascade-digest phase]}]
  (when (and (= "755800419b32b57b8783a7c0811ff838b56366344ed6f8c842e53a1036fac53d"
                cascade-digest)
             (= :compile phase))
    {["stereolithography/every-status-claim-carries-its-source" 1]
     {:operation :apply
      :capability :wm/pattern-apply
      :completion-check [:every-printed-status-has-resolving-source
                         :missing-source-emits-visible-gap]
      :consumes [:capability-status-claims :source-references]
      :produces [:source-backed-capability-printout]}

     ["stack-coherence/maturity-evidence-audit" 1]
     {:operation :apply
      :capability :wm/pattern-apply
      :completion-check [:each-maturity-claim-audited-against-evidence
                         :maturity-mismatches-flagged]
      :consumes [:maturity-claims :implementation-and-use-evidence]
      :produces [:maturity-audit-findings]}

     ["devmap-coherence/prototype-maturity-lifecycle" 1]
     {:operation :apply
      :capability :wm/pattern-apply
      :completion-check [:every-prototype-has-maturity-level
                         :promotion-and-demotion-use-recorded-evidence]
      :consumes [:prototype-lifecycle-state :maturity-evidence]
      :produces [:evidence-governed-maturity-levels]}}))
