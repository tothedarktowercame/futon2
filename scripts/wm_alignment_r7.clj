;; Same inputs, same number: per-channel precision from that channel's error history (R7).
;;
;;   clojure -M scripts/wm_alignment_r7.clj [--edn]     exit 0 only if every row agrees
;;
;; Lean: DarkTower.WarMachine.MachinePrecisionWitness
;;   unitError   : machinePrecision defaults [1]   = 1
;;   halfError   : machinePrecision defaults [1/2] = 8/5
;;   tripleError : machinePrecision defaults [3]   = 1/5
;; Clojure: futon2.aif.precision/update-precision-state on a fresh channel with one present error,
;; default options; a click reaches it inside the judge's r3-inner-loop (reading RD-JUDGE, 2026-12-07).
;; What this does NOT show: that the cascade decision reads this precision. It does not; the next
;; click's judge does.
(require '[clojure.pprint :as pp] '[futon2.aif.precision :as p])
(def tolerance 1e-12)
(def checked
  (vec (for [[err lean thm] [[1.0 1 "unitError"] [0.5 8/5 "halfError"] [3.0 1/5 "tripleError"]]
             :let [st (get (p/update-precision-state {} {:ch {:error err :observed 0.0}} {}) :ch)
                   clj (:precision st)]]
         {:error err :theorem thm :lean lean :clojure clj :history (:error-history st)
          :agree? (and (number? clj) (= [err] (:error-history st))
                       (< (Math/abs (- (double lean) (double clj))) tolerance))})))
(def result {:quantity "precision of one channel after one error, default options"
             :lean "MachinePrecisionWitness.{unitError,halfError,tripleError}"
             :clojure "futon2.aif.precision/update-precision-state"
             :tolerance tolerance :rows checked :all-agree? (every? :agree? checked)})
(if (some #{"--edn"} *command-line-args*)
  (pp/pprint result)
  (do (doseq [{:keys [error theorem lean clojure agree?]} checked]
        (println (format "error %-4s %-12s Lean %-4s Clojure %-20s %s" error theorem lean clojure (if agree? "agree (1e-12)" "DIFFER"))))
      (println (if (:all-agree? result) "all agree" "DISAGREEMENT"))))
(shutdown-agents)
(System/exit (if (:all-agree? result) 0 1))
