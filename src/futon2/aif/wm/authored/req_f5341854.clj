(ns futon2.aif.wm.authored.req-f5341854
  "Compile-phase operational clauses for the held
  M-pattern-retrieval-calibration cascade."
  (:require [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def clauses
  {["futon-zero/count-the-pairs-until-the-verdict-turns" 3]
   {:operation :apply
    :capability :wm/pattern-apply
    :consumes [:retrieval-hit-records :canonical-calibration-reader]
    :produces [:threshold-backed-calibration-verdict]
    :completion-check [:at-least-thirty-hits-recorded
                       :canonical-reader-verdict-is-not-insufficient
                       :baseline-and-reweighted-top-three-rates-reported]}

   ["mmca/eye-before-metric" 3]
   {:operation :apply
    :capability :wm/pattern-apply
    :consumes [:uniformly-presented-hit-candidates :operator-best-hit-labels]
    :produces [:label-grounded-rate-comparison]
    :completion-check [:labels-recorded-before-reweighting
                       :baseline-top-three-rate-scored-against-labels
                       :reweighted-top-three-rate-scored-against-labels]}

   ["memory/pre-retrieve-post-witness-hooks" 3]
   {:operation :apply
    :capability :wm/pattern-apply
    :consumes [:pre-retrieval-candidate-records :post-adjudication-verdicts]
    :produces [:candidate-outcome-pairs]
    :completion-check [:every-calibration-hit-has-pre-retrieval-candidates
                       :every-calibration-hit-has-post-adjudication-verdict
                       :rates-derived-from-paired-candidate-outcomes]}

   ["mmca/instrument-horizon-must-match-system" 3]
   {:operation :apply
    :capability :wm/pattern-apply
    :consumes [:ordered-hit-series :rate-stability-check]
    :produces [:horizon-qualified-calibration-artifact]
    :completion-check [:rate-stability-evaluated-across-hit-prefixes
                       :observation-horizon-recorded
                       :unstable-horizon-reported-as-transient]}})

(defn decisions
  "Return this requisition's clauses only for its bound cascade and phase."
  [{:keys [cascade-digest phase]}]
  (if (and (= "69d84c98f5aa1d5864a54d3144d4619fcfa118535791100c7d0976cc18eff2ac"
              cascade-digest)
           (= :compile phase))
    clauses
    {:status :error
     :kind :patch-cascade-context-mismatch
     :cascade-digest cascade-digest
     :phase phase}))
