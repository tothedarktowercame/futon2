;; Same inputs, same number: the posterior over candidate cascades (R6), in Lean and in Clojure.
;;
;;   clojure -M scripts/wm_alignment_r6.clj          prints the table, exit 0 only if every row agrees
;;   clojure -M scripts/wm_alignment_r6.clj --edn    the same as data
;;
;; Lean: DarkTower.WarMachine.Proof2.ExpectedFreeEnergyPosterior
;; .different_G_changes_normalised_weights proves, for two policies with habit 1, F 0, beta 1:
;;   both G = 0                 -> weights [1/2, 1/2]
;;   G(true) = ln 3, G(false)=0 -> weights [1/4, 3/4]
;; Clojure: futon2.aif.cascade-selection/selection-posterior, which a click reaches through
;; policy/select-action-cascades (reading RD-R6, 2026-12-07).
;; The Clojure works in doubles, so agreement is within 1e-12, not exact.
;; What this does NOT show: that the click chooses by this posterior. RD-R6 found that the click
;; computes it and then chooses the strict minimum of G; the posterior is a record.
(require '[clojure.pprint :as pp]
         '[futon2.aif.cascade-selection :as cs])

(def tolerance 1e-12)
(defn posterior [g-true g-false]
  (cs/selection-posterior {:beta 1.0 :candidates [{:id :true :habit 1.0 :f 0.0 :g g-true}
                                                  {:id :false :habit 1.0 :f 0.0 :g g-false}]}))
(def cases
  [{:g-true 0.0 :g-false 0.0 :lean {:true 1/2 :false 1/2}}
   {:g-true (Math/log 3) :g-false 0.0 :lean {:true 1/4 :false 3/4}}])

(def checked
  (vec (for [{:keys [g-true g-false lean]} cases
             :let [clj (posterior g-true g-false)]
             id [:true :false]]
         {:g-true g-true :g-false g-false :policy id :lean (lean id) :clojure (get clj id)
          :agree? (and (number? (get clj id)) (< (Math/abs (- (double (lean id)) (double (get clj id)))) tolerance))})))
(def result {:quantity "posterior weight of each of two candidates, habit 1, F 0, beta 1"
             :lean "Proof2.ExpectedFreeEnergyPosterior.different_G_changes_normalised_weights"
             :clojure "futon2.aif.cascade-selection/selection-posterior"
             :tolerance tolerance :rows checked :all-agree? (every? :agree? checked)})

(if (some #{"--edn"} *command-line-args*)
  (pp/pprint result)
  (do (doseq [{:keys [g-true policy lean clojure agree?]} checked]
        (println (format "G(true)=%-8.5f policy %-6s Lean %-4s Clojure %-20s %s" g-true (name policy) lean clojure
                         (if agree? "agree (1e-12)" "DIFFER"))))
      (println (if (:all-agree? result) "all agree" "DISAGREEMENT"))))
(shutdown-agents)
(System/exit (if (:all-agree? result) 0 1))
