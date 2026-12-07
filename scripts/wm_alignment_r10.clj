;; Same inputs, same result: the run-output receipt every click writes (the part of R10 a click does).
;;
;;   clojure -M scripts/wm_alignment_r10.clj          prints the table, exit 0 only if every row agrees
;;   clojure -M scripts/wm_alignment_r10.clj --edn    the same as data
;;
;; Lean: DarkTower.WarMachine.EngineeringRunOutputReceipt (mathlib4 darktower). Every expected value below is a
;; named instance theorem there, closed by rfl. Engineering invariant: no literature passage states the rule.
;; Clojure: futon2.aif.wm.run-output/receipt, called directly (pure).
;; What this does NOT show:
;;  - R10's own condition: that a step counted as live changed authoritative state. The click compares no
;;    before/after state. Lean's receipt_honest_liveness_of_present_changed needs the hypothesis "a present
;;    receipt implies the state changed", and nothing on a click establishes it.
;;  - schedule disabling and the no-op window. Not on a click, not stated.
;;  - that the record is persisted. Only the projection is compared.
;;  - for the three present cases, the Lean theorems state only that the receipt is present (and, for the last,
;;    that the reviewer note is absent). The pointer, outcome and artifact list printed for those rows are
;;    compared with what the Lean definition gives on my reading, not with a theorem.
;;  - non-string entries in :things-to-try (Lean's step list holds strings only).
(require '[clojure.pprint :as pp] '[futon2.aif.wm.run-output :as ro])
(def base
  {:outcome :grounded-change
   :data {:feature-card
          {:built "built" :want-coverage "covered" :matches-intent? true
           :things-to-try ["open -> observe"] :reviewer-note "reviewed"
           :fold-ref "fold.edn" :proof-ref "proof.txt"}}
   :morning-brief-ref "brief.edn"})
(defn card [f & args] (apply update-in base [:data :feature-card] f args))
(defn view [r]
  (case (:status r)
    :present [:present (get-in r [:summary :outcome]) (get-in r [:demo :pointer]) (get-in r [:review :reviewer-note])
              (mapv :kind (:supporting-artifacts r))]
    [(:status r) (:reason r) (:outcome r)]))
(def all-artifacts [:fold :proof :morning-brief])
(def missing-change [:missing :validated-output-evidence-not-retained :grounded-change])
(def cases
  [["grounded_change_instance" [:present :grounded-change "abc123" "reviewed" all-artifacts] base "abc123"]
   ["grounded_progress_instance"
    [:present :grounded-progress {:absent :no-grounded-artifact-pointer} "reviewed" all-artifacts]
    (assoc base :outcome :grounded-progress) nil]
   ["non_grounded_instance" [:absent :run-not-grounded :refused] (assoc base :outcome :refused) nil]
   ["absent_feature_card_instance" missing-change (assoc-in base [:data :feature-card] nil) nil]
   ["non_map_feature_card_instance" missing-change (assoc-in base [:data :feature-card] "not-a-map") nil]
   ["absent_built_instance" missing-change (card dissoc :built) nil]
   ["absent_want_coverage_instance" missing-change (card dissoc :want-coverage) nil]
   ["blank_built_instance" missing-change (card assoc :built "   ") nil]
   ["blank_want_coverage_instance" missing-change (card assoc :want-coverage "   ") nil]
   ["absent_steps_instance" missing-change (card dissoc :things-to-try) nil]
   ["empty_steps_instance" missing-change (card assoc :things-to-try []) nil]
   ["invalid_replay_step_instance" missing-change (card assoc :things-to-try ["no arrow"]) nil]
   ["absent_reviewer_note_instance"
    [:present :grounded-change {:absent :no-grounded-artifact-pointer} {:absent :no-reviewer-note} all-artifacts]
    (card dissoc :reviewer-note) nil]])
(def rows (mapv (fn [[thm lean input commit]]
                  (let [c (view (ro/receipt input commit))] {:theorem thm :lean lean :clojure c :agree? (= lean c)}))
                cases))
(def all? (every? :agree? rows))
(if (some #{"--edn"} *command-line-args*)
  (pp/pprint {:rows rows :all-agree? all?})
  (do (doseq [{:keys [theorem lean clojure agree?]} rows]
        (println (format "%-34s %s  %s" theorem (if agree? "agree" "DISAGREEMENT")
                         (if agree? (pr-str clojure) (str "Lean " (pr-str lean) " Clojure " (pr-str clojure))))))
      (println (if all? (str "all " (count rows) " agree") "DISAGREEMENT"))))
(shutdown-agents)
(System/exit (if all? 0 1))
