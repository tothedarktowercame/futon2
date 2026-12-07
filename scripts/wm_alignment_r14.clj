;; Same inputs, same number: how the policy precision enters the posterior (R14), in Lean and in Clojure.
;;
;;   clojure -M scripts/wm_alignment_r14.clj          prints the table, exit 0 only if every row agrees
;;   clojure -M scripts/wm_alignment_r14.clj --edn    the same as data
;;
;; Lean: DarkTower.WarMachine.MachineTemperature
;;   temperatureScore g tau = -g / tau
;;   selectionScore lnE g tau = lnE + temperatureScore g tau
;; So for two candidates with habit 1 (lnE = 0), G = 0 and G = 2, the difference of scores is 2 / tau.
;; The three Lean values are theorems temperature_gap_half, temperature_gap_one, temperature_gap_eight in
;; DarkTower.WarMachine.ValueCheckInstances (mathlib4 94544d32a3).
;; Clojure: futon2.aif.cascade-selection/selection-posterior with F 0 and tau = beta; the log of the
;; ratio of its two weights must equal that difference of scores (reading RD-R14, 2026-12-07).
;; What this does NOT show: that beta changes which cascade is enacted. RD-R14 and RD-R6 found that
;; the click enacts the strict minimum of G whatever beta is; the posterior is a record.
(require '[clojure.pprint :as pp]
         '[futon2.aif.cascade-selection :as cs])

(def tolerance 1e-12)
(defn log-odds [beta]
  (let [p (cs/selection-posterior {:beta beta :candidates [{:id :low :habit 1.0 :f 0.0 :g 0.0}
                                                           {:id :high :habit 1.0 :f 0.0 :g 2.0}]})]
    (Math/log (/ (double (:low p)) (double (:high p))))))
(def checked
  (vec (for [[beta lean] [[0.5 4] [1.0 2] [8.0 1/4]]
             :let [clj (log-odds beta)]]
         {:beta beta :lean lean :clojure clj
          :agree? (< (Math/abs (- (double lean) clj)) tolerance)})))
(def result {:quantity "log of the ratio of posterior weights, G = 0 against G = 2, habit 1, F 0"
             :lean "MachineTemperature.selectionScore; theorems DarkTower.WarMachine.ValueCheckInstances.temperature_gap_half, _one, _eight, mathlib4 94544d32a3"
             :clojure "futon2.aif.cascade-selection/selection-posterior"
             :tolerance tolerance :rows checked :all-agree? (every? :agree? checked)})
(if (some #{"--edn"} *command-line-args*)
  (pp/pprint result)
  (do (doseq [{:keys [beta lean clojure agree?]} checked]
        (println (format "beta=%-4s Lean %-4s Clojure %-22s %s" beta lean clojure (if agree? "agree (1e-12)" "DIFFER"))))
      (println (if (:all-agree? result) "all agree" "DISAGREEMENT"))))
(shutdown-agents)
(System/exit (if (:all-agree? result) 0 1))
