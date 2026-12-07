;; Same inputs, same verdict: six of the thirteen tripwires (R20).
;;
;;   clojure -M scripts/wm_alignment_r20.clj [--edn]     exit 0 only if every row agrees
;;
;; Lean: DarkTower.WarMachine.EngineeringTripwires (mathlib4 9844b1f798): evalT1, evalT9, evalT11,
;;   evalT7, evalT8, evalT12. The Lean side of each row is one of the file's `example ... := by decide`
;;   instances: whether the wire returns a witness on that record.
;; Clojure: futon2.aif.tripwire/evaluate-wire, the function observe! calls on every phase record.
;; How the input is supplied: each Lean record is written out as the observation map the Clojure reads.
;;   `forced := true` is :tripwire/force? true. For the two T8 rows at the 24h boundary the current
;;   time has to be fixed, so those call livelock-violations (the body of the T8 wire) with now-ms.
;; What is compared: tripped or clear, and the witness :kind when tripped. Not the witness payload.
;; What this does NOT show: T2-T6, T10, T13 (not yet in Lean); that observe! is handed these inputs on
;;   a click; non-integer durations and counts (naturals in Lean).
(require '[clojure.pprint :as pp] '[futon2.aif.tripwire :as tw])
(def day (* 24 60 60 1000))
(defn wire [id obs] (mapv :kind (tw/evaluate-wire id obs)))
(defn att [fresh] {:selected-stop-line "r" :fresh-commit fresh})
(defn finding [id] {:repair/id id :failure-kind "k" :target "t"})
(defn finding-at [id ms] (assoc (finding id) :opened-at (str (java.time.Instant/ofEpochMilli ms))))
(defn zero-run [target]
  {:t12/readable? true :target target :outcome :o
   :run-output {:schema :wm/run-output-v1 :status :absent :reason :run-not-grounded :outcome :o}
   :terminal-commit {:absent :no-grounded-commit} :grounded-commit-reference? false})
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
    :clj #(wire :T12 {:tripwire/force? true :t12-run-history [(zero-run "x") (zero-run "x") (zero-run "y") (zero-run "x")]})}])
(def checked (vec (for [{:keys [clj lean] :as c} cases :let [got (clj)]]
                    (-> c (dissoc :clj) (assoc :clojure got :agree? (= lean got))))))
(def result {:quantity "tripwire verdict (tripped or clear, witness kind) for T1, T9, T11, T7, T8, T12"
             :lean "EngineeringTripwires.evalT1, evalT9, evalT11, evalT7, evalT8, evalT12 (decide instances)"
             :clojure "futon2.aif.tripwire/evaluate-wire"
             :rows checked :all-agree? (every? :agree? checked)})
(if (some #{"--edn"} *command-line-args*)
  (pp/pprint result)
  (do (doseq [{:keys [wire case lean clojure agree?]} checked]
        (println (format "%-4s %-50s Lean %-48s Clojure %-48s %s" (name wire) case (pr-str lean) (pr-str clojure) (if agree? "agree" "DIFFER"))))
      (println (if (:all-agree? result) "all agree" "DISAGREEMENT"))))
(shutdown-agents)
(System/exit (if (:all-agree? result) 0 1))
