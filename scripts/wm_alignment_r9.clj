;; Same inputs, same result: the R9 author/reviewer evidence chain, in Lean and in Clojure.
;;
;;   clojure -M scripts/wm_alignment_r9.clj          prints the table, exit 0 only if every row agrees
;;   clojure -M scripts/wm_alignment_r9.clj --edn    the same as data
;;
;; Lean: DarkTower.WarMachine.EngineeringIndependenceChain (mathlib4 darktower 1a880e0aa9). Every expected value
;; below is a named theorem there (admitted_fixture and seventeen refusal theorems), each closed by `decide`.
;; The module is an engineering invariant: its only source is the catalogue sentence for R9.
;; Clojure: futon2.aif.r9-checker/check-independence, called directly. The fixture is the one in
;; futon2.aif.r9-checker-test (copied here because test/ is not on this script's classpath), with a valid anchor.
;; What this does NOT show:
;;  - that a click calls the checker. It does not.
;;  - R9's four validation properties (variance shrinks on informative evidence, F falls on average, both G
;;    terms respond, abstention under high uncertainty). The Lean module does not state them.
;;  - hashing, timestamp parsing or anchor validation. In Lean each is one observed Boolean; the pairing of a
;;    Clojure mutation with "this Boolean is false" is the one codex-1's report gives, read by me against
;;    r9_checker.clj. So each row checks which refusal follows from which failed step, and the order of steps.
;;  - the admission record beyond author and reviewer.
(require '[clojure.pprint :as pp] '[futon2.aif.r9-checker :as r9])
(def checker-sha (apply str (repeat 64 "a")))
(def verification {:repo "futon2" :path "verification.edn" :sha256 (apply str (repeat 64 "b"))})
(def commission {:agent-id "claude-15" :prompt "review exact artifact abc123" :caller "joe" :surface "invoke-stream"})
(def producer {:job-id "invoke-real-producer" :agent-id "codex-17" :caller "zai-7"
               :artifact-ref "52856d8f" :trace-id "trace-producer" :finished-at "2026-09-12T15:00:00Z"})
(def reviewer {:job-id "invoke-real-reviewer" :agent-id "claude-15" :caller "zai-7"
               :artifact-ref "52856d8f" :trace-id "trace-reviewer"
               :request-digest (r9/request-digest commission)
               :execution {:executed true :tool-events 3 :command-events 3}
               :finished-at "2026-09-12T15:51:10Z"})
(def valid
  {:role-binding {:author "codex-17" :reviewer "claude-15"}
   :producer-job producer :reviewer-job reviewer
   :subject {:boundary :test/witness-admission :artifact-ref "52856d8f" :digest "subject-digest"}
   :review-commission commission :verification-receipt verification
   :review-receipt {:reviewer "claude-15" :verification verification}
   :trace->job {"trace-producer" "invoke-real-producer" "trace-reviewer" "invoke-real-reviewer"}
   :checker-source-sha256 checker-sha
   :admission-at "2026-09-12T16:00:00Z"
   :ledger-source {:sha256 (apply str (repeat 64 "c"))}
   :bootstrap-anchor {:schema :wm/r9-bootstrap-anchor-v1 :status :anchored
                      :authority "operator:joe" :checker-source-sha256 checker-sha}})
(defn run [input]
  (try (let [r (r9/check-independence input)] [:admitted (get-in r [:roles :author]) (get-in r [:roles :reviewer])])
       (catch clojure.lang.ExceptionInfo e
         (let [{:keys [refusal failed-join]} (ex-data e)]
           (if failed-join [:refused refusal failed-join] [:refused refusal])))))
(defn same-seat [v] (-> v (assoc-in [:role-binding :reviewer] "codex-17") (assoc-in [:reviewer-job :agent-id] "codex-17")))
(def unjoin :r9/unjoinable-producer-reviewer-pair)
(def cases
  [['admitted_fixture [:admitted "codex-17" "claude-15"] valid]
   ['producer_identity_missing_fixture [:refused :r9/producer-identity-missing] (assoc-in valid [:role-binding :author] nil)]
   ['reviewer_identity_missing_fixture [:refused :r9/reviewer-identity-missing] (assoc-in valid [:role-binding :reviewer] nil)]
   ['producer_job_missing_fixture [:refused :r9/producer-job-missing] (dissoc valid :producer-job)]
   ['reviewer_job_missing_fixture [:refused :r9/reviewer-job-missing] (dissoc valid :reviewer-job)]
   ['author_equals_reviewer_fixture [:refused :r9/author-equals-reviewer] (same-seat valid)]
   ['declared_author_join_failure_fixture [:refused unjoin :declared-author-to-producer-agent] (assoc-in valid [:producer-job :agent-id] "other")]
   ['declared_reviewer_join_failure_fixture [:refused unjoin :declared-reviewer-to-reviewer-agent] (assoc-in valid [:reviewer-job :agent-id] "other")]
   ['artifact_binding_mismatch_fixture [:refused :r9/artifact-binding-mismatch] (assoc-in valid [:producer-job :artifact-ref] "wrong")]
   ['review_request_digest_join_failure_fixture [:refused unjoin :review-request-digest] (assoc-in valid [:reviewer-job :request-digest] "mutated")]
   ['review_receipt_join_failure_fixture [:refused unjoin :review-receipt-verification] (assoc-in valid [:review-receipt :verification] :wrong)]
   ['producer_trace_join_failure_fixture [:refused unjoin :producer-trace-to-job] (assoc-in valid [:trace->job "trace-producer"] "other")]
   ['reviewer_trace_join_failure_fixture [:refused unjoin :reviewer-trace-to-job] (assoc-in valid [:trace->job "trace-reviewer"] "other")]
   ['review_execution_missing_fixture [:refused :r9/review-execution-missing] (assoc-in valid [:reviewer-job :execution] {:executed false :tool-events 0})]
   ['review_precedes_admission_join_failure_fixture [:refused unjoin :review-precedes-admission] (assoc-in valid [:reviewer-job :finished-at] "2026-09-12T16:01:00Z")]
   ['anchor_missing_fixture [:refused :r9/anchor-missing] (dissoc valid :bootstrap-anchor)]
   ['order_identity_before_reviewer_fixture [:refused :r9/producer-identity-missing]
    (-> valid (assoc-in [:role-binding :author] nil) (assoc-in [:role-binding :reviewer] nil))]
   ['order_equal_identity_before_artifact_fixture [:refused :r9/author-equals-reviewer]
    (-> valid same-seat (assoc-in [:producer-job :artifact-ref] "wrong"))]])
(def rows (mapv (fn [[thm lean input]] (let [c (run input)] {:theorem thm :lean lean :clojure c :agree? (= lean c)})) cases))
(def all? (every? :agree? rows))
(if (some #{"--edn"} *command-line-args*)
  (pp/pprint {:rows rows :all-agree? all?})
  (do (doseq [{:keys [theorem lean clojure agree?]} rows]
        (println (format "%-48s %s  %s" (str theorem) (if agree? "agree" "DISAGREEMENT")
                         (if agree? (pr-str clojure) (str "Lean " (pr-str lean) " Clojure " (pr-str clojure))))))
      (println (if all? (str "all " (count rows) " agree") "DISAGREEMENT"))))
(shutdown-agents)
(System/exit (if all? 0 1))
