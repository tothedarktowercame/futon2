;; Same inputs, same number: a pattern's success rate from its recorded trials (R16).
;;
;;   clojure -M scripts/wm_alignment_r16.clj [--edn]     exit 0 only if every row agrees
;;
;; Lean: DarkTower.WarMachine.PatternTheta (mathlib4 35a106041d, prior counts positive rationals)
;;   clickReading                 : prior 1/2, 1/2
;;   clickReading_one_success     : thetaOf clickReading [true]              = 3/4
;;   clickReading_two_of_three    : thetaOf clickReading [true, false, true] = 5/8
;; Clojure: futon2.aif.learning-trial-ledger/pattern-theta, read on a click by
;;   cascade-shape-g/arranged->candidate (reading RD-R16, 2026-12-07).
;; How the input is supplied: the ledger file reader (read-trials) is replaced by a list of trial rows
;;   for one pattern; the counting and the formula are the production code.
;; Not checked here: with no trials pattern-theta returns {:status :no-recorded-trials} and
;;   arranged->candidate supplies 1/2 itself (Lean theta_nil at clickReading also gives 1/2).
;; What this does NOT show: that the ledger file is read correctly, or that the outside witness
;;   writes the right Booleans into it.
(require '[clojure.pprint :as pp] '[futon2.aif.learning-trial-ledger :as l])
(defn theta [outcomes]
  (with-redefs-fn {#'l/read-trials (fn [_] (map-indexed (fn [i o] {:theta-key "p" :identity i :observed o}) outcomes))}
    #(l/pattern-theta "p" "unused-root")))
(def cases [{:outcomes [true]            :lean 3/4 :theorem "clickReading_one_success"}
            {:outcomes [true false true] :lean 5/8 :theorem "clickReading_two_of_three"}
            {:outcomes [false false]     :lean 1/6 :theorem "ValueCheckInstances.click_reading_two_failures"}])
(def checked
  (vec (for [{:keys [outcomes lean] :as c} cases
             :let [r (theta outcomes)
                   clj (:theta r)]]
         (assoc c :clojure clj :status (:status r) :agree? (= lean clj)))))
(def result {:quantity "pattern success rate from recorded trials, prior 1/2, 1/2"
             :lean "PatternTheta.clickReading_one_success, clickReading_two_of_three"
             :clojure "futon2.aif.learning-trial-ledger/pattern-theta"
             :rows checked :all-agree? (every? :agree? checked)})
(if (some #{"--edn"} *command-line-args*)
  (pp/pprint result)
  (do (doseq [{:keys [outcomes lean clojure status theorem agree?]} checked]
        (println (format "%-20s %-28s Lean %-4s Clojure %-4s (%s) %s" (pr-str outcomes) theorem lean clojure (name status) (if agree? "agree (exact)" "DIFFER"))))
      (println (if (:all-agree? result) "all agree" "DISAGREEMENT"))))
(shutdown-agents)
(System/exit (if (:all-agree? result) 0 1))
