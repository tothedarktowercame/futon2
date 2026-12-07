;; Same inputs, same number: risk against the preference distribution C (R19), in Lean and in Clojure.
;;
;;   clojure -M scripts/wm_alignment_r19.clj          prints the table, exit 0 only if every row agrees
;;   clojure -M scripts/wm_alignment_r19.clj --edn    the same as data
;;
;; Lean: DarkTower.WarMachine.OutcomeRiskKL
;;   outcomeRisk_padding_delta    : q = point mass on a, with b listed at mass 0; C = point mass on a  ->  0
;;   outcomeRisk_disjoint_deltas  : q = point mass on a; C = point mass on b                           ->  top
;;   and by the definition of outcomeRisk (no named theorem): q = point mass on a, C(a) = 11/20        ->  ln(20/11)
;; Clojure: futon2.aif.cascade-model-manifest/outcome-risk, which a click reaches once per scored
;; horizon step through rollout-evaluation (reading RD-R19, 2026-12-07).
;; What this does NOT show: that risk ranks cascades. On a click the want term is ranked and risk is
;; recorded beside it.
(require '[clojure.pprint :as pp]
         '[futon2.aif.cascade-model-manifest :as m])

(def tolerance 1e-12)
(def cases
  [{:name "padding (theorem)"  :q {:a 1 :b 0} :c {:a 1 :b 0}       :lean 0.0}
   {:name "disjoint (theorem)" :q {:a 1}      :c {:b 1}            :lean :infinite}
   {:name "11/20 (theorem)" :q {:a 1}      :c {:a 11/20 :b 9/20} :lean (Math/log 20/11)}])
(def checked
  (vec (for [{:keys [name q c lean]} cases
             :let [clj (m/outcome-risk q c)]]
         {:case name :lean lean :clojure clj
          :agree? (if (keyword? lean) (= lean clj)
                      (and (number? clj) (< (Math/abs (- (double lean) (double clj))) tolerance)))})))
(def result {:quantity "risk: KL divergence of predicted outcomes from the preference distribution"
             :lean "OutcomeRiskKL.outcomeRisk (two fixture theorems; 11/20 is ValueCheckInstances.outcome_risk_eleven_twentieths)"
             :clojure "futon2.aif.cascade-model-manifest/outcome-risk"
             :tolerance tolerance :rows checked :all-agree? (every? :agree? checked)})
(if (some #{"--edn"} *command-line-args*)
  (pp/pprint result)
  (do (doseq [{:keys [case lean clojure agree?]} checked]
        (println (format "%-20s Lean %-20s Clojure %-20s %s" case lean clojure (if agree? "agree" "DIFFER"))))
      (println (if (:all-agree? result) "all agree" "DISAGREEMENT"))))
(shutdown-agents)
(System/exit (if (:all-agree? result) 0 1))
