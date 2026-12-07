;; Same inputs, same number: the prediction error of one channel (R8, the error part only).
;;
;;   clojure -M scripts/wm_alignment_r8.clj [--edn]     exit 0 only if every row agrees
;;
;; Lean: DarkTower.WarMachine.MachinePredictionError.present_eq says that with observation ob,
;; predicted mean m and variance v all present, the producer returns presentRecord minVariance ob m v:
;; error ob - m, precision 1 / max(v, minVariance), weighted error their product. For ob 3, m 1,
;; v 1/4, minVariance 1/100 that is 2, 4, 8 (read off presentRecord; no named theorem for the numbers).
;; Clojure: futon2.aif.free-energy/compute-prediction-error, reached on a click inside the judge's
;; r3-inner-loop through channel-prediction-error (reading RD-JUDGE, 2026-12-07).
;; What this does NOT show: a variational free energy. No reached function computes that scalar.
(require '[clojure.pprint :as pp] '[futon2.aif.free-energy :as fe])
(def r (fe/compute-prediction-error 3 {:mean 1 :variance 1/4} {:min-variance 1/100}))
(def checked
  (vec (for [[k lean] [[:error 2.0] [:precision 4.0] [:weighted-error 8.0]]]
         {:field k :lean lean :clojure (get r k) :agree? (and (= :present (:status r)) (= lean (get r k)))})))
(def result {:quantity "prediction error record for observed 3, predicted mean 1, variance 1/4"
             :lean "MachinePredictionError.presentRecord; theorems DarkTower.WarMachine.ValueCheckInstances.prediction_error_error, _precision, _weighted, mathlib4 94544d32a3"
             :clojure "futon2.aif.free-energy/compute-prediction-error"
             :rows checked :all-agree? (every? :agree? checked)})
(if (some #{"--edn"} *command-line-args*)
  (pp/pprint result)
  (do (doseq [{:keys [field lean clojure agree?]} checked]
        (println (format "%-16s Lean %-5s Clojure %-5s %s" field lean clojure (if agree? "agree (exact)" "DIFFER"))))
      (println (if (:all-agree? result) "all agree" "DISAGREEMENT"))))
(shutdown-agents)
(System/exit (if (:all-agree? result) 0 1))
