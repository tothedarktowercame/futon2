;; Same inputs, same number: the belief a click reads for a benefit (R1), in Lean and in Clojure.
;;
;;   clojure -M scripts/wm_alignment_r1.clj          prints the table, exit 0 only if every row agrees
;;   clojure -M scripts/wm_alignment_r1.clj --edn    the same as data
;;
;; Lean: DarkTower.WarMachine.R1ThreeAxesWitness proves, for the uniform belief over the 15
;; benefit states and one reading "availability is PENDING" of reliability 3/4 that says true:
;;   evid_pending               the evidence is 7/20
;;   witness_pending_marginal   the posterior chance of PENDING is 3/7
;;   witness_reach_unmoved      each reach value keeps chance 1/3
;; Clojure: futon2.aif.r1-three-axes (update-belief, evid, avail-marginal, reach-marginal); a click
;; reaches it, when the cache is rebuilt, through outer-select/select -> live-r1/item-r1 ->
;; cached-answers -> answer-for (reading RD-R1, 2026-12-07).
;; The Lean column is the value the named theorem states. This script does not run Lean and does
;; not go through item-r1 or any store.
(require '[clojure.pprint :as pp]
         '[futon2.aif.r1-three-axes :as r1t])

(def uniform (r1t/uniform-belief))
(def pending-reading (r1t/axis-reading :avail :pending 3/4))
(def updated (r1t/update-belief uniform pending-reading [:says-true]))

(def rows
  (vec
   (concat
    [{:quantity "evidence of the record" :lean-theorem "evid_pending" :lean 7/20
      :clojure (r1t/evid uniform pending-reading [:says-true])}
     {:quantity "posterior chance availability is PENDING" :lean-theorem "witness_pending_marginal"
      :lean 3/7 :clojure (r1t/avail-marginal updated :pending)}]
    (for [r r1t/reach-values]
      {:quantity (str "posterior chance reach is " (name r)) :lean-theorem "witness_reach_unmoved"
       :lean 1/3 :clojure (r1t/reach-marginal updated r)}))))

(def checked (mapv #(assoc % :agree? (= (:lean %) (:clojure %))) rows))
(def result {:quantity "per-benefit belief over availability, habit and reach, after one reading"
             :lean "DarkTower.WarMachine.R1ThreeAxesWitness"
             :clojure "futon2.aif.r1-three-axes"
             :states (count r1t/states)
             :rows checked
             :all-agree? (every? :agree? checked)})

(if (some #{"--edn"} *command-line-args*)
  (pp/pprint result)
  (do (doseq [{:keys [quantity lean clojure agree? lean-theorem]} checked]
        (println (format "%-45s Lean %-5s Clojure %-5s %s  (%s)" quantity lean clojure
                         (if agree? "agree" "DIFFER") lean-theorem)))
      (println (if (:all-agree? result) "all agree" "DISAGREEMENT"))))
(shutdown-agents)
(System/exit (if (:all-agree? result) 0 1))
