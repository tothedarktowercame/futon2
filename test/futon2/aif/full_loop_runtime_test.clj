(ns futon2.aif.full-loop-runtime-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.string :as str]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.action-identity :as action-identity]
            [futon2.aif.flight-runner :as flight-runner]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.selection-record :as selection-record]
            [futon2.aif.previous-run :as previous-run]
            [futon2.aif.task-execution-evidence :as task-evidence]
            [futon2.aif.wm.entry-choice :as entry-choice]
            [futon2.aif.wm.entry-field :as entry-field]
            [futon2.aif.meta-repair-coordinator :as coordinator]
            [futon2.aif.meta-self-heal-production :as meta-self-heal]
            [futon2.aif.standing-authority :as standing]
            [futon2.aif.outer-observation :as outer-observation]
            [futon2.aif.outer-state :as outer-state]
            [futon2.aif.placement-adapter :as placement-adapter]
            [futon2.aif.ticket-readiness-inputs :as readiness-inputs]
            [futon2.aif.ticket-readiness :as ticket-readiness]
            [futon2.aif.selected-target-reading :as selected-target-reading]
            [futon2.aif.interpretation-evidence :as evidence]
            [futon2.aif.interpretation-request :as interpretation-request]
            [futon2.aif.mission-registry :as mission-registry]
            [futon2.aif.reading-policy-precision :as reading-precision]
            [futon2.aif.wm.cascade-decision :as cascade-decision]
            [futon2.test-support.runner-fixture :as runner-fixture]))

;; contacted-readiness-retains-bounded-prompt-measurement goes through the
;; real seat-call-index/append!; without this the row lands in production
(use-fixtures :once runner-fixture/with-temp-seat-call-index)

(defn- run-supplied-task! [opts]
  (runtime/run-opportunity! (merge {:task {:id "M-production"}} opts)))

(defn- run-self-heal-task! [opts]
  (with-redefs [runtime/self-heal-enabled? (constantly true)]
    (run-supplied-task! opts)))

(defn- digest [x] (evidence/value-digest x))

(deftest pending-learning-replays-the-selection-pinned-placements
  ;; Before R32-b the placed-gate witness reached outer-score and threw
  ;; :outer-score/placement-unavailable because this replay field had no
  ;; :placement keys (PlacementReplay.witness_refuses_today_scores_repaired).
  (let [root (io/file "test/fixtures/placement-replay")
        previous-dir (io/file root "giraffe/previous")
        current-dir (io/file root "giraffe/current")
        tsv (io/file root "placements.tsv")
        tsv-sha "30a6c848c8c4a8c93116ea3fea7e1bdb9a7d696b39b95dc3e5af7b739ba609fb"
        observation (edn/read-string
                     (slurp (io/file previous-dir "observation.edn")))
        makeup {:fixture :placement-replay}
        base-selection
        {:selection {:selected {:target "M-alpha"
                                :steps [:ready-gate :placed-gate]}}
         :selected-relation :focused}
        pending {:run-id "pending-run" :giraffe/run-id "previous"
                 :selection (assoc base-selection :placement/source
                                   {:status :pinned
                                    :tsv {:path (.getPath tsv)
                                          :sha256 tsv-sha}})}
        base-state {:pending pending}
        current-observation observation
        replayed (atom nil)
        resolve! (fn [state]
                   (#'runtime/resolve-pending-learning
                    {} makeup state current-dir current-observation))
        consume (fn [_ state _ replay _]
                  (reset! replayed replay)
                  (is (every? #(contains? % :placement)
                              (vals (:facts replay))))
                  {:status :applied :state (dissoc state :pending)})]
    (with-redefs-fn {#'runtime/pending-run-ending
                     (fn [_ run-id]
                       {:status :ready :run-id run-id :record-pin "fixture"
                        :ending-class :ordinary})
                     #'outer-observation/giraffe-field
                     (fn [_ _] observation)
                     #'outer-state/consume-observation consume}
      (fn []
       (let [applied (resolve! base-state)]
        (is (= :applied (:status applied)))
        (is (nil? (get-in applied [:state :pending]))))

      (let [changed (assoc-in base-state
                              [:pending :selection :placement/source :tsv :sha256]
                              (apply str (repeat 64 "f")))
            result (resolve! changed)]
        (is (= :applied (:status result)))
        (is (nil? (get-in result [:state :pending])))
        (is (= :typed-absence (get-in result [:placement-source :resolution]))))

      (let [missing (assoc-in base-state
                              [:pending :selection :placement/source :tsv :path]
                              (str root "/missing.tsv"))
            result (resolve! missing)
            next-click (resolve! (:state result))]
        (is (= :applied (:status result)))
        (is (nil? (get-in result [:state :pending])))
        (is (= :typed-absence (get-in result [:placement-source :resolution])))
        (is (= :none (:status next-click))))

      (let [unpinned (-> base-state
                         (update-in [:pending :selection] dissoc :placement/source)
                         (assoc-in [:pending :selection :selection :selected :steps]
                                   [:ready-gate]))
            result (resolve! unpinned)]
        (is (= :applied (:status result)))
        (is (nil? (get-in result [:state :pending]))))

      (let [selection-absent
            (assoc-in base-state [:pending :selection :placement/source]
                      {:status :absent :reason :placements-unavailable
                       :tsv {:path (.getPath tsv) :status :absent}})
            result (resolve! selection-absent)]
        (is (= :applied (:status result)))
        (is (every? #(= :absent (get-in % [:placement :status]))
                    (vals (:facts @replayed)))))

      (let [classes (io/file root "classes.tsv")
            classes-absent
            (assoc-in base-state [:pending :selection :placement/source :classes]
                      {:path (.getPath classes) :status :absent})
            result (resolve! classes-absent)]
        (is (= :applied (:status result)))
        (is (not-any? #(= :class (get-in % [:placement :source]))
                      (vals (:facts @replayed)))))

      (let [repo (.toFile (java.nio.file.Files/createTempDirectory
                           "placement-history" (make-array java.nio.file.attribute.FileAttribute 0)))
            source (io/file repo "placements.tsv")
            store (io/file repo "retained")
            old-text (slurp tsv)
            old-sha (action-identity/sha256 old-text)]
        (spit source old-text)
        (shell/sh "git" "init" "-q" (.getPath repo))
        (shell/sh "git" "-C" (.getPath repo) "add" "placements.tsv")
        (shell/sh "git" "-C" (.getPath repo) "-c" "user.name=Test"
                  "-c" "user.email=test@example.invalid" "commit" "-qm" "old placements")
        (spit source (str old-text "\nchanged\n"))
        (let [historical (assoc-in base-state [:pending :selection :placement/source]
                                   {:status :pinned
                                    :tsv {:path (.getPath source) :sha256 old-sha}})
              result (#'runtime/resolve-pending-learning
                      {:placement/source-store-dir (.getPath store)}
                      makeup historical current-dir current-observation)]
          (is (= :applied (:status result)))
          (is (nil? (get-in result [:state :pending])))
          (is (= :git-history
                 (get-in result [:placement-source :resolution :tsv :resolution])))))))))

(deftest retained-placement-bytes-survive-authority-edit
  (let [root (.toFile (java.nio.file.Files/createTempDirectory
                       "placement-retention" (make-array java.nio.file.attribute.FileAttribute 0)))
        source (io/file root "placements.tsv")
        store (io/file root "store")
        text "id\twhat\tstatus\twing\tway\taction\tneed_goes_to\tfinish\nM-a\tx\tready\tleft\tnone\tdo\t\tok\n"]
    (spit source text)
    (let [loaded (placement-adapter/load-placements
                  {:tsv (.getPath source) :classes nil})
          retained (placement-adapter/retain-sources! loaded store)
          pin (assoc (:source retained) :status :pinned)]
      (spit source (str text "M-b\ty\tready\tright\tnone\tdo\t\tok\n"))
      (let [replayed (#'runtime/replay-placements
                      {:placement/source-store-dir (.getPath store)} pin)]
        (is (= :pinned (:status replayed)))
        (is (= #{"M-a"} (set (keys (:rows replayed)))))
        (is (= :retained-store
               (get-in replayed [:source :resolution :tsv :resolution])))))))

(deftest production-self-heal-options-carry-declared-static-correction-limit
  (let [declared (runtime/self-heal-runtime-config)
        composed (runtime/production-self-heal-options {})]
    (is (= :wm/self-heal-runtime-v1 (:schema declared)))
    (is (false? (:enabled? declared)))
    (is (false? (runtime/self-heal-enabled?)))
    (is (= (:acceptance-static-correction-limit declared)
           (:meta-acceptance-static-correction-limit composed)))
    (is (= 1 (:meta-acceptance-static-correction-limit composed)))
    (is (= (:acceptance-return-limit declared)
           (:meta-acceptance-return-limit composed)))
    (is (= 1 (:meta-acceptance-return-limit composed)))))

(deftest open-cascade-author-prompt-states-operational-clause-schema
  (let [prompt (#'runtime/open-cascade-author-prompt
                {:requisition-id "retained"
                 :prior-resume-cause
                 {:kind :resume-incomplete
                  :missing-fields
                  [{:hole-id ["pattern/a" 0]
                    :missing [:operation :capability :completion-check]}]}})]
    (is (str/includes? prompt ":operation"))
    (is (str/includes? prompt ":capability"))
    (is (str/includes? prompt ":completion-check"))
    (is (str/includes? prompt ":consumes"))
    (is (str/includes? prompt ":produces"))
    (is (str/includes? prompt ":resume-incomplete"))))

(defn- f32-root []
  (.getCanonicalPath
   (.toFile (java.nio.file.Files/createTempDirectory
             "wm-f32-carried-bindings"
             (make-array java.nio.file.attribute.FileAttribute 0)))))

(defn- f32-fixture [name]
  (edn/read-string
   (slurp (str "test/futon2/aif/fixtures/click-7-" name ".edn"))))

(defn- f32-seal [request status payload]
  (let [work-order (:work-order request)]
    (coordinator/seal-port-receipt
     {:phase (:phase request) :injury-id (:injury-id work-order)
      :repair-id (:repair-id work-order) :attempt (:attempt work-order)
      :predecessor-pin (:predecessor-pin request)
     :status status :payload payload})))

(deftest production-default-readiness-without-priority-contacts-nobody
  (let [dir (f32-root)
        manifest (str dir "/readiness.edn")
        contacts (atom 0)
        snapshot {:graph {:section-status {}}
                  :agency-source {:path "fixture://agency" :sha256 (digest :agency)}
                  :agency {:agents {}}}
        opts {:ticket-readiness-manifest-path manifest
              :author "fixture-unavailable"}
        config (with-redefs [readiness-inputs/fetch-pipeline-snapshot
                             (constantly snapshot)
                             runner/agent-roster (constantly {})
                             flight-runner/agency-answer-fn
                             (fn [_]
                               (fn [_]
                                 (swap! contacts inc)
                                 {:state :not-contacted}))]
                 (with-redefs-fn
                   {#'runtime/find-giraffe-run (constantly nil)}
                   #(runtime/ticket-readiness-refresh-config opts)))
        result (ticket-readiness/refresh-one! config)
        preview (with-redefs [flight-runner/agency-answer-fn
                              (fn [_]
                                (fn [_]
                                  (swap! contacts inc)
                                  {:state :not-contacted}))]
                  ;; Constructing production defaults is the public preview-side
                  ;; composition boundary: it must not execute refresh-one!.
                  (runtime/production-defaults opts))]
    (is (= 0 @contacts) "unavailable designated producer performs no transport")
    (is (= :priority-projection-unavailable (:status result)))
    (is (= :giraffe-run-unavailable (:reason result)))
    (is (not (.exists (io/file manifest))) "unavailable priority writes no attempt")
    (is (fn? (:ticket-readiness-refresh preview)))
    (is (nil? (:ticket-id result)))))

(deftest readiness-config-pins-verified-priority-from-selection-resolver
  (let [dir (io/file (f32-root) "giraffe-run")
        _ (.mkdirs dir)
        priority-path (io/file dir "priority.edn")
        rows [{:target "T-z" :priority-band :associated
               :cutoff-status :within-cutoff}]
        _ (spit priority-path (str (pr-str rows) "\n"))
        pin (ticket-readiness/file-pin priority-path)
        _ (spit (io/file dir "manifest.edn")
                (pr-str {:priority-projection
                         {:status :present :file "priority.edn"
                          :sha256 (:sha256 pin)}}))
        config (with-redefs [runner/agent-roster (constantly {})
                             flight-runner/agency-answer-fn
                             (fn [_] (constantly {:state :not-contacted}))]
                 (with-redefs-fn
                   {#'runtime/find-giraffe-run (constantly dir)}
                   #(runtime/ticket-readiness-refresh-config
                     {:author "fixture"
                      :ticket-readiness-manifest-path
                      (str (f32-root) "/readiness.edn")})))]
    (is (= :present (get-in config [:priority-source :status])))
    (is (= pin (get-in config [:priority-source :pin])))
    (is (= rows (get-in config [:priority-source :rows])))))

(defn- readiness-proposal-with-sources [n]
  {:schema :wm/cascade-proposal-request-v1
   :status :proposed
   :origin :retrieval-proposed
   :target {:id "T-evidence-pinned-to-mutable-prose-26082026"
            :path "/home/joe/code/futon3c/holes/tickets/T-evidence-pinned-to-mutable-prose-26082026.md"
            :sha256 (apply str (repeat 64 "a"))}
   :sources
   (mapv (fn [i]
           {:id (str "/retained/source/" i "#" (apply str (repeat 64 "b")))
            :path (str "/retained/source/" i)
            :sha256 (apply str (repeat 64 "b"))
            :revision (apply str (repeat 40 "c"))
            :body (apply str (repeat 4096 "unbounded source body "))})
         (range n))})

(deftest ^:slow real-retained-readiness-proposal-is-bounded-and-informative
  (let [evidence-root (.toFile (java.nio.file.Files/createTempDirectory
                                "futon2-readiness-proposal-"
                                (make-array java.nio.file.attribute.FileAttribute 0)))]
   (try
  (let [ticket-id "T-evidence-pinned-to-mutable-prose-26082026"
        ;; Exact ticket bytes from futon3c 0292cd2b, independent of the live registry.
        ticket (first (filter #(= ticket-id (:id %))
                              (:tickets (mission-registry/load-tickets "test/fixtures/readiness"))))
        _ (is (= "9bf15f9940ced6b82a2bf324872059ebda45050dd89d2b95b526aca8dc374d9d"
                 (get-in ticket [:source :sha256])))
        ;; The slow test still runs real retrieval. The configured code root
        ;; must supply the retrievers, indices and library. Write their pins
        ;; only to the temporary evidence root.
        proposal (interpretation-request/prepare-proposal!
                  ticket-id :ticket (str evidence-root)
                  {:resolve-fn (fn [{:keys [target]}]
                                 (when (= target (:id ticket)) ticket))})
        citations (get-in proposal [:retrieval :citations])
        result (#'runtime/ticket-readiness-prompt
                {:ticket-readiness-prompt-budget-chars
                 runtime/default-ticket-readiness-prompt-budget-chars
                 :ticket-readiness-source-summary-limit
                 runtime/default-ticket-readiness-source-summary-limit
                 :ticket-readiness-citation-limit
                 runtime/default-ticket-readiness-citation-limit
                 :ticket-readiness-citation-chars
                 runtime/default-ticket-readiness-citation-chars
                 :ticket-readiness-candidate-limit
                 runtime/default-ticket-readiness-candidate-limit
                 :ticket-readiness-candidate-chars
                 runtime/default-ticket-readiness-candidate-chars}
                proposal)]
    (is (> (count (pr-str proposal))
           runtime/default-ticket-readiness-prompt-budget-chars)
        "iteration-8 ticket reconstructs a genuinely over-budget proposal")
    (is (= :ready (:status result)))
    (is (< (:prompt-chars result) (:prompt-budget-chars result)))
    (is (seq (get-in result [:proposal-summary :candidates])))
    (doseq [citation citations]
      (let [prefix (subs (:quote citation)
                         0 (min 128 (count (:quote citation))))
            escaped-prefix (subs (pr-str prefix) 1 (dec (count (pr-str prefix))))]
        (is (str/includes? (:prompt result) escaped-prefix))))
    (is (str/includes? (:prompt result) (pr-str (:source ticket)))
        "the prompt contains the exact source-pin the validator requires"))
   (finally
     (doseq [f (reverse (file-seq evidence-root))]
       (io/delete-file f true))))))

(deftest over-budget-readiness-refuses-before-provider-contact
  (let [dir (f32-root)
        contacts (atom 0)
        proposal (readiness-proposal-with-sources 1)
        config (with-redefs [flight-runner/agency-answer-fn
                             (fn [_]
                               (fn [_]
                                 (swap! contacts inc)
                                 {:state :completed :text "unexpected"}))]
                 (runtime/ticket-readiness-refresh-config
                  {:author "wm-author"
                   :ticket-readiness-manifest-path (str dir "/manifest.edn")
                   :ticket-readiness-prompt-budget-chars 1
                   :ticket-readiness-source-summary-limit 1}))
        result ((:answer-fn config) proposal)]
    (is (= 0 @contacts))
    (is (= :refused (:status result)))
    (is (= :readiness/prompt-over-budget (:reason result)))
    (is (pos? (:prompt-chars result)))
    (is (= 1 (:prompt-budget-chars result)))
    (is (= (select-keys result [:prompt-chars :prompt-budget-chars :proposal-pin])
           (select-keys (edn/read-string (slurp (get-in result [:result-pin :path])))
                        [:prompt-chars :prompt-budget-chars :proposal-pin])))))

(deftest contacted-readiness-retains-bounded-prompt-measurement
  (let [dir (f32-root)
        proposal (readiness-proposal-with-sources 1)
        config (with-redefs [runner/agent-roster
                             (constantly {"wm-author" {:status :idle
                                                        :invoke-ready? true}})
                             flight-runner/agency-answer-fn
                             (fn [_]
                               (fn [_]
                                 {:job-id "job-readiness-bounded"
                                  :seat "wm-author" :state :completed
                                  :text "{}"}))]
                 (runtime/ticket-readiness-refresh-config
                  {:author "wm-author"
                   :ticket-readiness-manifest-path (str dir "/manifest.edn")}))
        result ((:answer-fn config) proposal)
        retained (edn/read-string (slurp (get-in result [:result-pin :path])))]
    (is (= "job-readiness-bounded" (:job-id retained)))
    (is (= (select-keys result [:prompt-chars :prompt-budget-chars :proposal-pin])
           (select-keys retained [:prompt-chars :prompt-budget-chars :proposal-pin])))
    (is (pos? (:prompt-chars retained)))
    (is (< (:prompt-chars retained) (:prompt-budget-chars retained)))))

(deftest claimed-injury-carries-intake-bindings-from-its-transaction
  (let [dir (f32-root)
        ledger-path (str dir "/ledger.edn")
        transaction-path (str dir "/transaction.edn")
        history (f32-fixture "ledger")
        transaction (f32-fixture "transaction")
        order (:work-order transaction)
        calls (atom {:diagnosis 0 :acceptance 0 :run 0 :admission-review 0})
        never (fn [key]
                (fn [& _]
                  (swap! calls update key inc)
                  {:status :refused :reason :unexpected-intake-call}))
        ports {:author #(f32-seal % :succeeded
                                  {:patch-sha (apply str (repeat 40 "a"))
                                   :worktree dir})
               :review #(f32-seal % :failed {:reason :review-offline})
               :enact #(f32-seal % :failed {:reason :unused})
               :retry #(f32-seal % :failed {:reason :unused})}
        _ (spit ledger-path (str (pr-str history) "\n"))
        _ (spit transaction-path (str (pr-str transaction) "\n"))
        result (run-self-heal-task!
                {:meta-injury-ledger-path ledger-path
                 :meta-repair-transaction-path transaction-path
                 :meta-diagnosis-fn (never :diagnosis)
                 :meta-acceptance-fn (never :acceptance)
                 :meta-acceptance-run-fn (never :run)
                 :meta-acceptance-review-fn (never :admission-review)
                 :meta-repair-ports ports
                 :author (:author order) :reviewer (:reviewer order)
                 :repair-reviewer "fixture/repair-reviewer"
                 :author-session "fixture-author-attempt-two"
                 :reviewer-session "fixture-reviewer-attempt-two"
                 :repair-reviewer-session "fixture-repair-reviewer-attempt-two"
                 :target-repository (:target-repository order)
                 :target-worktree dir})]
    (is (= {:diagnosis 0 :acceptance 0 :run 0 :admission-review 0} @calls))
    (is (= {:status :present :source :supplied}
           (select-keys (:diagnosis-observation result) [:status :source])))
    (is (= :present (get-in result [:acceptance-observation :status])))
    (is (= :carried-transaction (get-in result [:carried-bindings :source])))
    (is (= :dedicated-meta-self-heal (:route result)))
    ;; Restated after 1bd7428d2 (2026-10-31, "Enforce one-author-attempt and
    ;; one-retry-child operating caps from ledger evidence"; operator ruling
    ;; 2026-10-31, one self-heal author attempt per injury): the carried
    ;; transaction's second author attempt is refused at preparation. Old:
    ;; (:attempt result) 2. New: refused, cap 1, attempts spent [1].
    (is (= :refused (:status result)))
    (is (= :meta-self-heal/preparation-refused (:reason result)))
    (is (= {:reason :coordinator/policy-author-attempt-cap :cap 1 :attempts-spent [1]}
           (select-keys (get-in result [:prepare :policy-attempt])
                        [:reason :cap :attempts-spent])))
    (is (= 1 (get-in result [:continued-from 0 :attempt])))))

(def ^:private iteration-21-root
  "/home/joe/notes/wm-next/criteria-completeness/repair-iteration-21")

(defn- iteration-21-context [ledger-name]
  (let [ledger (edn/read-string (slurp (str iteration-21-root "/" ledger-name)))
        transaction-path (str iteration-21-root "/transaction-after.edn")
        transaction (edn/read-string (slurp transaction-path))
        injury-id (get-in transaction [:work-order :injury-id])
        latest (last (filter #(and (= :wm/meta-injury-transition-v1 (:schema %))
                                   (= injury-id (:injury-id %)))
                             (:entries ledger)))]
    {:opts {:meta-repair-transaction-path transaction-path}
     :context {:durable-ledger {:ledger ledger}
               :active-injuries {:status :computed :injuries {injury-id latest}}
               :injury-selection {:transaction-path transaction-path}}}))

(deftest iteration-21-claim-reopens-acceptance-but-stale-diagnosis-blocks-dispatch
  ;; The original receipt predates removal of strategic-selection! in 708a2bbc1.
  ;; The production test author-unsatisfiable-evidence-is-data-for-the-fresh-
  ;; acceptance-proposal covers dispatch with a resolvable diagnosis.
  (let [{:keys [opts context]} (iteration-21-context "ledger-after.edn")
        carried (meta-self-heal/carried-bindings-observation opts context)
        intake (runtime/self-heal-acceptance-intake opts carried context)
        claim (:acceptance-unsatisfiable-claim carried)
        calls (atom 0)
        proposal (meta-self-heal/produce-acceptance!
                  (assoc (:opts intake)
                         :meta-repository-root (System/getProperty "user.dir")
                         :meta-acceptance-fn (fn [_] (swap! calls inc) {:status :failed}))
                  (:diagnosis-observation intake))
        claims (filter #(= :acceptance-unsatisfiable-claimed (:observation-kind %))
                       (get-in context [:durable-ledger :ledger :entries]))]
    (is (= :available (get-in intake [:diagnosis-observation :status])))
    (is (nil? (get-in intake [:opts :acceptance-test])))
    (is (some? (:author-evidence claim)))
    (is (= claim (:acceptance-reconsideration intake)
           (get-in intake [:opts :meta-acceptance-unsatisfiable-claim])))
    (is (= [:refused :meta-self-heal/diagnosis-production-functions-absent]
           ((juxt :status :reason) proposal)))
    (is (some #{"futon2.aif.full-loop-runner/strategic-selection!"}
              (:unresolvable-vars proposal)))
    (is (zero? @calls))
    (is (= 1 (count claims)) "preparation does not spend another return")))
(deftest iteration-21-ordinary-resume-keeps-the-admitted-acceptance
  (let [{:keys [opts context]} (iteration-21-context "ledger-before.edn")
        carried (meta-self-heal/carried-bindings-observation opts context)
        intake (runtime/self-heal-acceptance-intake opts carried context)]
    (is (nil? (:acceptance-unsatisfiable-claim carried)))
    (is (= (:acceptance-test carried) (get-in intake [:opts :acceptance-test])))
    (is (= :present (get-in intake [:diagnosis-observation :status])))))

(deftest missing-transaction-preserves-diagnosis-production
  (let [dir (f32-root)
        ledger-path (str dir "/ledger.edn")
        calls (atom 0)
        _ (spit ledger-path (str (pr-str (f32-fixture "ledger")) "\n"))
        result (run-self-heal-task!
                {:meta-injury-ledger-path ledger-path
                 :meta-repair-transaction-path (str dir "/missing.edn")
                 :meta-diagnosis-fn (fn [& _]
                                      (swap! calls inc)
                                      {:status :unavailable
                                       :reason :fixture-unavailable})})]
    (is (= 1 @calls))
    (is (= {:status :absent :reason :no-transaction
            :injury-reason :effective-active-selected}
           (select-keys (:carried-bindings result)
                        [:status :reason :injury-reason])))))

(deftest production-registers-no-declared-beta-campaign
  ;; Restated after 6a36b6006 (2026-10-30, "Use R20 fixed-count betaPosterior
  ;; for reading-family selection"): the declared campaign beta was the
  ;; scoring temperature, i.e. betaPosterior, which is now computed by
  ;; R20Step.iteratePrecision on the prepared E/G/F, so production-defaults
  ;; no longer registers the 2026-10-17 campaign
  ;; (ensure-reading-precision-campaign! deleted). Old: :registered, beta 1,
  ;; identity-limit 4, remaining 4. New: no campaign registered.
  (runtime/production-defaults {})
  (is (nil? (reading-precision/campaign-status))))

(deftest occurrence-source-carries-the-actions-validated-square
  (let [square {:schema :wm/three-halves-square-v1 :fixture true}
        entry {:target "M-square"
               :action {:id "policy-square"
                        :arrangement
                        {:nodes [{:occurrence-id ["p/x" 0]
                                  :fragment-span {:start 1 :end 2}
                                  :source-sha256 (apply str (repeat 64 "a"))
                                  :blend-square square}]}}}
        readings (cascade-decision/occurrence-readings
                  entry {:excerpt-digest (digest :excerpt)
                         :analysis-digest (digest :analysis)})]
    (is (= square (get-in readings [["p/x" 0] :square])))
    (is (= ["p/x" 0] (first (keys readings))))))

(deftest production-resume-contacts-the-explicit-cast-in-work-mode
  (let [configurations (atom [])
        live-ledger (atom {:order [] :jobs {}})]
    (with-redefs [flight-runner/agency-answer-fn
                  (fn [configuration]
                    (swap! configurations conj configuration)
                    (constantly {:state :not-contacted}))]
      (let [handler (runtime/open-cascade-resume-handler
                     {:author "wm-author" :reviewer "wm-reviewer"})]
        (is (fn? handler))
        ;; Contacts are constructed at invocation, after the runner has minted
        ;; the registered ledger, rather than against stale composition opts.
        (handler {:kind :not-a-held-cascade}
                 {:registered-run/job-ledger live-ledger})))
    ;; Restated after 416f2817d (2026-10-31, one bounded objection round):
    ;; the handler also builds the objection-revision author and reviewer
    ;; contacts. Old: [author reviewer], ["work" "work"]. New: [author
    ;; reviewer revision-author revision-reviewer], four "work".
    (is (= ["wm-author" "wm-reviewer" "wm-author" "wm-reviewer"]
           (mapv :seat @configurations)))
    (is (= ["work" "work" "work" "work"]
           (mapv #(get-in % [:opts :invoke-mode]) @configurations)))
    (is (every? #(identical? live-ledger
                             (get-in % [:opts :registered-run/job-ledger]))
                @configurations))))

(deftest flight-runner-does-not-load-the-report
  ;; No :test alias in the child: since b463d85cc (2026-10-20) the alias
  ;; carries :main-opts for cognitect.test-runner, so "-M:test -e" started
  ;; the whole suite again, including this test, without end.  The child
  ;; only needs src, which the root :paths provide.
  (let [{:keys [exit out err]}
        (shell/sh "clojure" "-M" "-e"
                  (str "(require 'futon2.aif.flight-runner) "
                       "(prn (boolean (find-ns 'futon2.report.war-machine)))"))]
    (is (zero? exit) err)
    ;; JVM startup may emit container thread/timing diagnostics on stdout;
    ;; the child contract is its final EDN form.
    (is (= false (edn/read-string (last (str/split-lines out)))))))

(deftest production-defaults-carry-no-judge-and-no-revision-port
  ;; S6 piece 2: nothing on the production path can call the judge. With no
  ;; :cascade-revision-proposals-fn, cascade-revision/revise-from-blocker
  ;; gets no proposals and refuses typed; a click never reaches it, since its
  ;; chosen action is a :want-cascade
  (let [dir (f32-root)
        defaults (runtime/production-defaults
                  {:run-id "runtime-test" :flight {:target "T"}
                   :meta-injury-ledger-path (str dir "/ledger.edn")
                   :meta-repair-transaction-path (str dir "/transaction.edn")})]
    (is (map? defaults))
    (is (contains? defaults :scan-render-fn) "the defaults are the production map")
    (is (not (contains? defaults :judge-fn)))
    (is (not (contains? defaults :cascade-revision-proposals-fn)))))

(deftest production-defaults-install-authorized-factorized-preference
  (let [carrier (:factorized-preference (runtime/production-defaults {}))]
    (is (= :wm/factorized-preference-v1 (:schema carrier)))
    (is (map? (:terminal-distribution carrier)))
    (is (= 1 (reduce + (vals (:terminal-distribution carrier)))))
    (is (pos-int? (get-in carrier [:certificate :calibration-authorization])))
    (is (pos-int? (get-in carrier [:certificate :factorization-authorization])))))

(defn- reading-need-judgement
  "A judgement naming a selected target with an unmet reading need, the only
  case in which the production port prepares a reading (b06aa11d5,
  selected-target-reading/selected-need)."
  [target]
  {:task {:id target :source {:path (str "holes/" target ".md")}}
   :decision {:selection-certificate
              {:target-policy-field
               {:families [{:target-id target
                            :failures [{:kind :no-current-target-reading
                                        :expected-digest "fixture-digest"}]}]}}}})

(deftest selected-target-reading-contacts-only-the-designated-author
  (let [captured (atom nil)]
    (with-redefs [runner/agent-roster
                  (constantly {"random-idle-seat"
                               {:status :idle :invoke-ready? true}})
                  selected-target-reading/repair!
                  (fn [opts _]
                    (reset! captured ((:answer-fn opts) {:target "M-selected"}))
                    @captured)]
      (let [defaults (runtime/production-defaults
                      {:run-id "designated-author" :author "wm-author"
                       :reviewer "wm-reviewer"
                       :repair-reviewer "wm-repair-reviewer"})]
        ;; Restated after b06aa11d5 (2026-10-26, "Trigger bounded reading
        ;; preparation from retained field"): repair! runs only for a
        ;; judgement with a selected reading need. Old judgement {}; new: {}
        ;; prepares nothing, and a judgement naming M-selected's missing
        ;; reading contacts (only) the designated author.
        ((:selected-target-reading-fn defaults) {} {})
        (is (nil? @captured))
        ((:selected-target-reading-fn defaults) {} (reading-need-judgement "M-selected"))))
    (is (= {:state :not-contacted
            :reason :designated-author-unavailable
            :author "wm-author"}
           @captured))))

(deftest disabled-self-heal-replaces-narrow-authority-with-standing-ledger-verifier
  (let [seen (atom [])
        standing-verifier (constantly true)
        result (with-redefs-fn
                 {#'runtime/self-heal-enabled? (constantly false)
                  #'standing/standing-verifier (constantly standing-verifier)
                  #'runtime/run-ordinary-opportunity!
                  (fn [opts] (swap! seen conj opts) {:status :ran})
                  #'runtime/retain-selection! (constantly {:path "fixture"})
                  #'selection-record/complete! (constantly {})}
                 #(runtime/run-opportunity!
                   {:run-id "ordinary-with-disabled-self-heal"
                    :meta-medic-authority-verifier (constantly false)
                    :meta-medic-authority-resolution {:stale true}
                    :meta-medic-authority-context {:stale true}}))
        ordinary-opts (first @seen)]
    (is (= :ran (:status result)))
    (is (= 1 (count @seen)))
    (is (identical? standing-verifier (:meta-medic-authority-verifier ordinary-opts)))
    (is (not (contains? ordinary-opts :meta-medic-authority-resolution)))
    (is (not (contains? ordinary-opts :meta-medic-authority-context)))))

(deftest selected-target-answer-is-built-with-the-run-local-job-ledger
  (let [ledger (atom {:order [] :jobs {}})
        answer-opts (atom nil)]
    (with-redefs [runner/agent-roster
                  (constantly {"wm-author" {:status :idle :invoke-ready? true}})
                  flight-runner/agency-answer-fn
                  (fn [{:keys [opts]}]
                    (reset! answer-opts opts)
                    (fn [_] {:state :not-contacted :reason :test-probe}))
                  selected-target-reading/repair!
                  (fn [opts _]
                    ((:answer-fn opts) {:target "M-production"}))]
      (let [defaults (runtime/production-defaults
                      {:run-id "production-selected-reading"
                       :author "wm-author"})]
        ((:selected-target-reading-fn defaults)
         {:click-id "wm-click-probe"
          :registered-run/job-ledger ledger}
         {})))
    (is (identical? ledger (:registered-run/job-ledger @answer-opts)))
    (is (= "wm-click-probe" (:click-id @answer-opts)))))

(deftest runner-refuses-an-absent-runtime-default
  (binding [runner/*runtime-defaults* nil]
    (let [failure (try
                    (runner/runtime-default {} :scan-render-fn)
                    nil
                    (catch clojure.lang.ExceptionInfo e e))]
      (is (some? failure))
      (is (= {:failure-kind :missing-runtime-default
              :missing-default :scan-render-fn
              :supplied-by 'futon2.aif.full-loop-runtime}
             (ex-data failure))))))

(defn- persisted-ingress [refresh choose]
  ;; Synthetic field only. Keep the actual ingress, decision writer, incident
  ;; renderer and completion reader together in a fresh temporary directory.
  (let [dir (java.nio.file.Files/createTempDirectory
             "ingress-refusal" (make-array java.nio.file.attribute.FileAttribute 0))
        pins {:mission-sha256 "fixture-mission"
              :edges [{:benefit "fixture-benefit" :builds "fixture-build" :of "fixture-of"}]}
        field {:status :ok :entries [{:id "M-x" :tag :admitted}]
               :counts {:admitted 1} :selectable #{"M-x"}
               :rows [{:id "M-x" :pins pins}]}]
    (with-redefs [runtime/self-heal-enabled? (constantly false)
                  runner/emit-phase! (constantly nil)
                  mission-registry/refresh-mission-substrate! refresh
                  entry-field/read-field! (constantly field)
                  task-evidence/observe-repo-head (constantly {:head "fixture-head"})
                  entry-choice/layer-1-choice choose]
      (let [result (runtime/run-opportunity!
                    {:run-id "fixture-run" :startedAt "2026-12-30T00:00:00Z"
                     :run-record-dir (str dir) :selection-record/census (atom {})})
            ref (:selection-record result)
            decision (selection-record/read-reference ref)
            incident (:incident-report (selection-record/read-completion ref))
            receipt (edn/read-string (slurp (get-in incident [:receipt :path])))]
        (is (= :written (:status incident)))
        (is (= ref (:source-record-pin receipt)))
        (is (= :supplied (:stage-source receipt)))
        (is (= :selection (:task-station receipt)))
        (is (= :ordinary-ingress runtime/ordinary-ingress-stage
               (:stage result) (get-in decision [:selection-outcome :stage])
               (:runtime-stage receipt)))
        {:result result :outcome (:selection-outcome decision) :receipt receipt
         :content (slurp (get-in incident [:report :path]))}))))

(deftest plain-ingress-persists-supplied-stage
  (let [matching (fn [field]
                   (let [pins (:pins (first (:rows field)))]
                     {:mission "M-x" :field-run field :mission-sha (:mission-sha256 pins)
                      :benefit-pins (:edges pins)}))]
    (doseq [[choose reason] [[entry-choice/layer-1-choice :no-entry-field-choice]
                             [matching :layer-1-handoff-unbuilt]]]
      (let [{:keys [result outcome receipt content]}
            (persisted-ingress (constantly {:status :established}) choose)]
        (is (= :refused (:status result) (:status outcome)))
        (is (= reason (:reason result) (:kind outcome) (:failure-kind receipt)))
        (is (= (:details result) (:detail outcome)))
        (is (not (str/includes? content "Canonical click refused:")))
        (doseq [record [result outcome receipt]]
          (is (= :refused (:refusal-case record)))
          (is (not (contains? record :error)))
          (is (not (contains? record :cause))))))))

(deftest refresh-throw-persists-supplied-stage-and-cause
  (let [raw {:kind :mission-substrate-freshness-unestablished
             :scanned 12
             :stale (mapv (fn [n] {:id (str "M-" n) :expected {:sha256 "raw-row"}})
                          (range 8))
             :errors [{:id "M-9" :error "raw-error"} {:id "M-10" :error "raw-error"}]}
        expected {:kind :mission-substrate-freshness-unestablished
                  :scanned 12 :stale-count 8 :error-count 2
                  :stale-ids ["M-0" "M-1" "M-2" "M-3" "M-4"]}
        message "Registry revision changed"
        {:keys [result outcome receipt content]}
        (persisted-ingress #(throw (ex-info message raw)) entry-choice/layer-1-choice)
        decision (selection-record/read-reference (:selection-record result))]
    (is (= :refused (:status result) (:status outcome)))
    (is (= :mission-substrate-freshness-unestablished
           (:reason result) (:kind outcome) (:failure-kind receipt)))
    (is (= expected (:details result) (:detail outcome)
           (get-in decision [:outer/selection :failure-evidence])))
    (is (not (str/includes? (pr-str decision) "raw-row")))
    (is (not (str/includes? (pr-str decision) "raw-error")))
    (is (str/includes? content (str "Cause: " message)))
    (doseq [record [result outcome receipt]]
      (is (= :threw (:refusal-case record)))
      (is (= message (:error record)))
      (is (= "clojure.lang.ExceptionInfo" (:cause record))))))

(deftest refresh-throw-bounds-non-freshness-message-at-ingress
  (let [prefix (str "Registry read failed: " (apply str (repeat 488 "x")) "🐘")
        message (str prefix (apply str (repeat 1024 "y")) "omitted-tail")
        {:keys [result outcome receipt content]}
        (persisted-ingress #(throw (ex-info message {:kind :registry/read-failed}))
                           entry-choice/layer-1-choice)
        expected (str prefix "…")]
    (is (= :registry/read-failed (get-in result [:details :kind])
           (get-in outcome [:detail :kind])))
    (doseq [record [result outcome receipt]]
      (is (= "clojure.lang.ExceptionInfo" (:cause record)))
      (is (= expected (:error record))))
    (is (str/includes? content (str "Cause: " expected)))
    (is (not (str/includes? content "omitted-tail")))))

(deftest older-selection-outcome-retains-absent-stage
  (let [dir (java.nio.file.Files/createTempDirectory
             "legacy-selection" (make-array java.nio.file.attribute.FileAttribute 0))
        old {:status :refused :kind :outer-selection-failed :detail {:why :unavailable}}
        ref (selection-record/write-decision!
             (str dir) {:run-id "legacy" :startedAt "2026-11-01T00:00:00Z"}
             {:status :absent} old)
        record (selection-record/read-reference ref)
        previous (previous-run/selection-from-record record)]
    (is (= :refused (:outcome previous)))
    (is (= old (:selection-outcome record)
           (get-in (selection-record/read-chain ref) [:entries 0 :record :selection-outcome])
           (:selection-outcome previous)))))
