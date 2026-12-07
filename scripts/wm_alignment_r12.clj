;; Same inputs, same result: the structural check and the layer labels of R12, in Lean and in Clojure.
;;
;;   clojure -M scripts/wm_alignment_r12.clj          prints the table, exit 0 only if every row agrees
;;   clojure -M scripts/wm_alignment_r12.clj --edn    the same as data
;;
;; Lean: DarkTower.WarMachine.EngineeringEvidenceLayers (mathlib4 darktower). Every expected value below is
;; one of the seven `decide` examples on `checkApparatus` (admittedFixture and its six variations), or the
;; theorems layer_one_never_value_evidence and layer_two_not_available_iff. Nothing here is worked by hand.
;; The module is an engineering invariant: no literature passage states the two-layer separation.
;; Clojure: futon2.aif.calibration-cycle/check-apparatus and apparatus-return, called directly (both pure).
;; What this does NOT show: any slower-loop inference (R12a). A click reads and labels; it updates nothing.
;; Not exercised: Lean's layer-2 value-evidence branch (eligible independent pair). The Clojure has no such
;; branch; its layer-2 status is a constant.
(require '[clojure.pprint :as pp] '[futon2.aif.calibration-cycle :as cc])
(def fixture {:available? true :per-class {:a {:alpha 1 :beta 1} :b {:alpha 2 :beta 3}} :class-count 2})
(defn outcome [scan]
  (let [r (cc/check-apparatus "c" "r" {:scan scan})]
    (if (= :approve (:verdict r))
      (if (:scan/available? r) [:approve-available (:scan/class-count r)] [:approve-unavailable])
      [(:reason r)])))
(def cases
  [{:lean "example: checkApparatus admittedFixture = approveAvailable 2" :scan fixture :expect [:approve-available 2]}
   {:lean "example: scanIsMap := false -> refuseScanNotMap" :scan [1 2] :expect [:r12/scan-not-a-map]}
   {:lean "example: availability := missing -> refuseMissingAvailability" :scan (dissoc fixture :available?) :expect [:r12/scan-missing-availability]}
   {:lean "example: availability := nonBoolean -> refuseAvailabilityNotBoolean" :scan (assoc fixture :available? "yes") :expect [:r12/scan-availability-not-boolean]}
   {:lean "example: perClassIsMap := false -> refuseMissingPerClass" :scan (dissoc fixture :per-class) :expect [:r12/scan-missing-per-class]}
   {:lean "example: everyPosteriorNumeric := false -> refuseNonnumericPosterior" :scan (assoc-in fixture [:per-class :a :alpha] "1") :expect [:r12/scan-nonnumeric-posterior]}
   {:lean "example: reportedClassCount := some 3 -> refuseCountMismatch" :scan (assoc fixture :class-count 3) :expect [:r12/scan-count-mismatch]}])
(def checked (mapv #(let [c (outcome (:scan %))] (assoc (dissoc % :scan) :clojure c :agree? (= c (:expect %)))) cases))
(def art (:artifact (cc/apparatus-return "c" "r" fixture)))
(def labels
  [{:lean "layer_one_never_value_evidence" :expect :never :clojure (get-in art [:layer-1/label :value-evidence])}
   {:lean "layer_two_not_available_iff (eligibleIndependentPair = false)" :expect :not-available
    :clojure (get-in art [:layer-2/independent-evidence :status])}])
(def labels-checked (mapv #(assoc % :agree? (= (:expect %) (:clojure %))) labels))
(def result {:quantity "R12: structural admission of the apparatus scan, and the two layer labels"
             :lean "DarkTower.WarMachine.EngineeringEvidenceLayers: checkApparatus (7 decide examples), layerLabel (2 theorems)"
             :clojure "futon2.aif.calibration-cycle/check-apparatus, apparatus-return"
             :rows (into checked labels-checked)
             :all-agree? (every? :agree? (concat checked labels-checked))})
(if (some #{"--edn"} *command-line-args*)
  (pp/pprint result)
  (do (doseq [{:keys [lean expect clojure agree?]} (:rows result)]
        (println (format "%-75s Lean %-36s Clojure %-36s %s" lean (pr-str expect) (pr-str clojure) (if agree? "agree" "DIFFER"))))
      (println (if (:all-agree? result) "all agree" "DISAGREEMENT"))))
(shutdown-agents)
(System/exit (if (:all-agree? result) 0 1))
