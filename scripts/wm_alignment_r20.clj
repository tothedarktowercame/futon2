;; Same inputs, same verdict: twelve of the thirteen tripwires (R20).
;;
;;   clojure -M scripts/wm_alignment_r20.clj [--edn]     exit 0 only if every row agrees
;;
;; Lean: DarkTower.WarMachine.EngineeringTripwires (mathlib4 c182e483e6): evalT1 ... evalT13.
;;   The Lean side of each row is one of the file's `example ... := by decide`
;;   instances: whether the wire returns a witness on that record.
;; Clojure: futon2.aif.tripwire/evaluate-wire, the function observe! calls on every phase record.
;; How the input is supplied: each Lean record is written out as the observation map the Clojure reads.
;;   `forced := true` is :tripwire/force? true. For the two T8 rows at the 24h boundary the current
;;   time has to be fixed, so those call livelock-violations (the body of the T8 wire) with now-ms.
;; Every case is one of the Lean file's own instances or absence theorems, copied; none is a Lean value
;;   worked out by hand here.
;; What is compared: tripped or clear, and the witness :kind when tripped. Not the witness payload.
;; Outside facts: Lean takes them as observed fields. Here T2's commit test runs the real git call on
;;   this repository (HEAD present, an all-zero sha absent); T5's sha test runs the real regex; T3 reads
;;   an empty temporary repair root, so the attempt has no finding statuses.
;; What this does NOT show: T10 (it inspects the loaded JVM image; no case here); T13's two git-dependent
;;   witnesses (commit time, failed predecessor); T3 with findings on disk; that observe! is handed these
;;   inputs on a click; non-integer durations and counts (naturals in Lean).
(require '[clojure.pprint :as pp] '[clojure.string] '[clojure.java.shell] '[futon2.aif.tripwire :as tw])
(def day (* 24 60 60 1000))
(defn wire [id obs] (mapv :kind (tw/evaluate-wire id obs)))
(defn att [fresh] {:selected-stop-line "r" :fresh-commit fresh})
(defn finding [id] {:repair/id id :failure-kind "k" :target "t"})
(defn finding-at [id ms] (assoc (finding id) :opened-at (str (java.time.Instant/ofEpochMilli ms))))
(defn zero-run [target]
  {:t12/readable? true :target target :outcome :o
   :run-output {:schema :wm/run-output-v1 :status :absent :reason :run-not-grounded :outcome :o}
   :terminal-commit {:absent :no-grounded-commit} :grounded-commit-reference? false})
(def head-sha (clojure.string/trim (:out (clojure.java.shell/sh "git" "rev-parse" "HEAD"))))
(def here (System/getProperty "user.dir"))
(def empty-root (str (java.nio.file.Files/createTempDirectory "r20-empty" (make-array java.nio.file.attribute.FileAttribute 0))))
(defn rec [sha id status] {:sha256 sha :record {:repair/id id :repair/status status}})
(defn t6 [before after] (wire :T6 {:repair-before before :repair-after after}))
(defn t3 [outcome] (wire :T3 {:phase :opportunity :transition :end :tripwire/force? true :outcome outcome
                              :attempt-id "a-none" :repair-root empty-root}))
(def ok-job {:job-id "j1" :state "done" :created-at "2026-12-07T00:00:00Z"})
(def cases
  [{:wire :T1 :case "counts 4 and 4" :lean [] :clj #(wire :T1 {:runner/dispatched-turns 4 :agency/dispatch-count 4})}
   {:wire :T1 :case "counts 4 and 3" :lean [:turn-conservation] :clj #(wire :T1 {:runner/dispatched-turns 4 :agency/dispatch-count 3})}
   {:wire :T1 :case "one count absent (evalT1_absent_agency_clears)" :lean [] :clj #(wire :T1 {:runner/dispatched-turns 4})}
   {:wire :T9 :case "stalled job" :lean [:stalled-job] :clj #(wire :T9 {:job-liveness {:kind :stalled-job}})}
   {:wire :T9 :case "end, 200 ms on budget 100" :lean [] :clj #(wire :T9 {:transition :end :duration-ms 200 :phase-budget-ms 100})}
   {:wire :T9 :case "end, 201 ms on budget 100" :lean [:phase-budget-exceeded] :clj #(wire :T9 {:transition :end :duration-ms 201 :phase-budget-ms 100})}
   {:wire :T9 :case "budget absent (evalT9_absent_budget_clears)" :lean [] :clj #(wire :T9 {:transition :end :duration-ms 201})}
   {:wire :T11 :case "state done, one parsed time" :lean [] :clj #(wire :T11 {:job-snapshots [ok-job]})}
   {:wire :T11 :case "no state, no times" :lean [:unknown-job-state :unparseable-job-time] :clj #(wire :T11 {:job-snapshots [{:job-id "j1"}]})}
   {:wire :T11 :case "no snapshots (evalT11_no_snapshots_clears)" :lean [] :clj #(wire :T11 {})}
   {:wire :T7 :case "three attempts, same stop-line, no fresh commit" :lean [:consecutive-stop-line-wedge]
    :clj #(wire :T7 {:tripwire/force? true :cohort-history [(att nil) (att nil) (att nil)]})}
   {:wire :T7 :case "two attempts" :lean [] :clj #(wire :T7 {:tripwire/force? true :cohort-history [(att nil) (att nil)]})}
   {:wire :T7 :case "three attempts, one fresh commit" :lean []
    :clj #(wire :T7 {:tripwire/force? true :cohort-history [(att nil) (att "abc") (att nil)]})}
   {:wire :T8 :case "two in a group, newest exactly 24h old" :lean []
    :clj #(mapv :kind (tw/livelock-violations [(finding-at "a" 0) (finding-at "b" 0)] [] day))}
   {:wire :T8 :case "three in a group, newest exactly 24h old" :lean [:duplicate-finding-livelock]
    :clj #(mapv :kind (tw/livelock-violations [(finding-at "a" 0) (finding-at "b" 0) (finding-at "c" 0)] [] day))}
   {:wire :T8 :case "three in a group, newest 24h and 1 ms old" :lean []
    :clj #(mapv :kind (tw/livelock-violations [(finding-at "a" 0) (finding-at "b" 0) (finding-at "c" 0)] [] (inc day)))}
   {:wire :T8 :case "three in a group, none datable" :lean [:duplicate-finding-livelock]
    :clj #(wire :T8 {:tripwire/force? true :findings [(finding "a") (finding "b") (finding "c")]})}
   {:wire :T12 :case "three zero-grounding runs, same target" :lean []
    :clj #(wire :T12 {:tripwire/force? true :t12-run-history (repeat 3 (zero-run "x"))})}
   {:wire :T12 :case "four zero-grounding runs, same target" :lean [:four-opportunity-zero-grounding-target-wedge]
    :clj #(wire :T12 {:tripwire/force? true :t12-run-history (repeat 4 (zero-run "x"))})}
   {:wire :T12 :case "four runs, one other target" :lean []
    :clj #(wire :T12 {:tripwire/force? true :t12-run-history [(zero-run "x") (zero-run "x") (zero-run "y") (zero-run "x")]})}
   {:wire :T2 :case "referenced job in ledger, commit present" :lean []
    :clj #(wire :T2 {:referenced-job-ids ["j1"] :agency/job-ids ["j1"] :referenced-commits [{:repo here :sha head-sha}]})}
   {:wire :T2 :case "referenced job not in ledger" :lean [:missing-agency-jobs] :clj #(wire :T2 {:referenced-job-ids ["missing"]})}
   {:wire :T2 :case "referenced commit not present" :lean [:missing-commits]
    :clj #(wire :T2 {:referenced-commits [{:repo here :sha "0000000000000000000000000000000000000000"}]})}
   {:wire :T4 :case "events present and empty, witnesses absent" :lean [] :clj #(wire :T4 {:a-matrix-events []})}
   {:wire :T4 :case "one event, witnesses absent" :lean [:belief-witness-count-mismatch :belief-event-without-grounding]
    :clj #(wire :T4 {:a-matrix-events [{:event-id "e" :entity-id "x"}]})}
   {:wire :T4 :case "one event, witness for another id" :lean [:belief-event-without-grounding]
    :clj #(wire :T4 {:a-matrix-events [{:event-id "e" :entity-id "x"}] :grounding-witnesses [{:implementation-id "y"}]})}
   {:wire :T4 :case "no events, one unnamed witness" :lean [:belief-witness-count-mismatch :grounding-witness-without-implementation]
    :clj #(wire :T4 {:a-matrix-events [] :grounding-witnesses [{}]})}
   {:wire :T4 :case "events absent (evalT4_absent_events_clears)" :lean [] :clj #(wire :T4 {:grounding-witnesses [{}]})}
   {:wire :T5 :case "cohort, no grounded commit" :lean [] :clj #(wire :T5 {:cohort? true})}
   {:wire :T5 :case "grounded commit, no prompt" :lean [:review-grounding-commit-mismatch] :clj #(wire :T5 {:cohort? true :grounded-commit "abc"})}
   {:wire :T5 :case "grounded commit, prompt without the sha" :lean [:review-grounding-commit-mismatch]
    :clj #(wire :T5 {:cohort? true :grounded-commit "abc" :reviewer-job {:prompt "wrong"}})}
   {:wire :T5 :case "grounded commit, prompt with the sha" :lean []
    :clj #(wire :T5 {:cohort? true :grounded-commit "abc" :reviewer-job {:prompt "review abc please"}})}
   {:wire :T6 :case "same path, content sha changed" :lean [:repair-record-mutated]
    :clj #(t6 {"findings/p" (rec "a" "r" :open)} {"findings/p" (rec "b" "r" :open)})}
   {:wire :T6 :case "path deleted" :lean [:repair-record-deleted] :clj #(t6 {"findings/p" (rec "a" "r" :open)} {})}
   {:wire :T6 :case "open, then a resolutions record awaiting-validation under a new path" :lean []
    :clj #(t6 {"findings/f" (rec "a" "r" :open)} {"findings/f" (rec "a" "r" :open) "resolutions/i" (rec "b" "r" :awaiting-validation)})}
   {:wire :T6 :case "new id appearing as open" :lean [] :clj #(t6 {} {"findings/new" (rec "a" "r" :open)})}
   {:wire :T6 :case "new id appearing as awaiting-validation" :lean [:invalid-repair-status-edge]
    :clj #(t6 {} {"implementations/new" (rec "a" "r" :awaiting-validation)})}
   {:wire :T6 :case "resolved before, open after (same record, same sha)" :lean [:invalid-repair-status-edge]
    :clj #(t6 {"findings/p" (rec "a" "r" :resolved)} {"findings/p" (rec "a" "r" :open)})}
   {:wire :T6 :case "open before, an unknown status after" :lean [:invalid-repair-status-edge]
    :clj #(t6 {"findings/p" (rec "a" "r" :open)} {"findings/p" (rec "a" "r" :unknown)})}
   {:wire :T6 :case "before snapshot absent (evalT6_absent_before_clears)" :lean [] :clj #(wire :T6 {:repair-after {"findings/p" (rec "a" "r" :open)}})}
   {:wire :T3 :case "cohort complete" :lean [] :clj #(t3 :cohort-complete)}
   {:wire :T3 :case "outcome not enumerated, no durable finding" :lean [:unknown-outcome :missing-durable-stop-line] :clj #(t3 :not-an-outcome)}
   {:wire :T3 :case "not at opportunity end (evalT3_inactive_clears)" :lean [] :clj #(wire :T3 {:phase :opportunity :transition :start :tripwire/force? true :outcome :not-an-outcome})}
   {:wire :T13 :case "not a fresh author" :lean [] :clj #(wire :T13 {:tripwire/force? true})}
   {:wire :T13 :case "fresh author, forced, no reviewer commit" :lean [:reviewer-artifact-absent]
    :clj #(wire :T13 {:artifact-binding/fresh-author? true :tripwire/force? true})}])
(def checked (vec (for [{:keys [clj lean] :as c} cases :let [got (clj)]]
                    (-> c (dissoc :clj) (assoc :clojure got :agree? (= lean got))))))
(def result {:quantity "tripwire verdict (tripped or clear, witness kinds) for T1-T9, T11-T13"
             :lean "EngineeringTripwires.evalT1 ... evalT13 (decide instances and absence theorems)"
             :clojure "futon2.aif.tripwire/evaluate-wire"
             :rows checked :all-agree? (every? :agree? checked)})
(if (some #{"--edn"} *command-line-args*)
  (pp/pprint result)
  (do (doseq [{:keys [wire case lean clojure agree?]} checked]
        (println (format "%-4s %-50s Lean %-48s Clojure %-48s %s" (name wire) case (pr-str lean) (pr-str clojure) (if agree? "agree" "DIFFER"))))
      (println (if (:all-agree? result) "all agree" "DISAGREEMENT"))))
(shutdown-agents)
(System/exit (if (:all-agree? result) 0 1))
