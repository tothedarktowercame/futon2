(ns futon2.aif.already-satisfied-review-test
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [clojure.edn :as edn]
            [cheshire.core :as json]
            [clojure.string :as str]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.mission-registry :as missions]
            [futon2.aif.stop-line :as stop]
            [futon2.aif.author-already-satisfied-test :as prior]
            [clojure.java.io :as io]
            [futon2.aif.meta-terminal-injury :as terminal]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.test-support.runner-fixture :as fixture]
            [futon2.aif.full-loop-runner-test :as runner-test]
            [futon2.aif.observation-checks :as observation-checks]
            [futon2.aif.token-outcome-test :as token-fixture]))
(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)
(defn exercise [author target verdict]
  (let [mission (first (filter #(= target (:id %)) (:missions (missions/load-missions "/home/joe/code"))))
        classification (runner/author-refusal-classification author
                         (if (= target "M-self-documenting-stack") "/home/joe/code/futon7" "/home/joe/code/futon0"))
        contacts (atom [])
        phases (atom [])
        charge (atom 0)
        result (runner/review-already-satisfied-claim!
                 {;; 3216b63c6 requires an existing-artifact claim to cite
                  ;; the selected target before reviewer dispatch.
                  :commit-message-fn (fn [_ _] (str "Complete " target))
                  :phase-log-fn #(swap! phases conj %)
                  :dispatch-fn (fn [_ seat caller t prompt]
                                 (swap! contacts conj {:seat seat :caller caller :target t :prompt prompt})
                                 {:job-id "retained-claim-review"})
                  :poll-fn (fn [_ id] {:job-id id :state "done" :result verdict
                                       :execution {:executed true :tool-events 1}})}
                 {} {:author "wm-author" :reviewer "wm-reviewer"}
                 target mission {} author classification #(swap! charge inc))]
    {:result result :contacts @contacts :phases @phases :charge @charge}))
(deftest actual-run001-claim-reaches-review-with-completion
  (let [author (:job (json/parse-string (slurp "test/resources/wm/already-satisfied-review/run001-author.json") true))
        {:keys [result contacts charge]} (exercise author "M-futonzero-prelim-practice"
                                          "FULL_LOOP_REVIEW: REJECT REPL startup is not prelim practice")
        prompt (:prompt (first contacts))]
    (is (= 1 charge))
    (is (= "wm-reviewer" (:seat (first contacts))))
    (is (str/includes? prompt "cfb1408629826c6d825e2ddc06aad84ee5ac6108"))
    (is (str/includes? prompt "The mission names the authoritative prelim-practice ledger"))
    (is (str/includes? prompt "One masked operator attempt"))
    (is (= :guardrail-refusal (:outcome result)))
    (is (= :reviewed-claim-refused (:failure-kind result)))
    (is (stop/no-finding-required? result))
    (is (str/includes? (:refusal-reason result) "REPL startup"))
    (is (empty? (#'tripwire/t5 {:grounded-commit (:grounded-commit result)
                              :reviewer-job (:review-job result) :cohort? true})))))
(deftest retained-click14-closes-only-after-review
  (let [author (assoc (dissoc (edn/read-string (slurp "test/resources/wm/already-satisfied-review/click14-author.edn")) :result-summary)
                      :result prior/click-14-reply)
        ;; This test pins the review gate; the want measurement a mission
        ;; claim now also needs is pinned in already-satisfied-want-measurement-test.
        {:keys [result contacts]} (with-redefs-fn {#'runner/claim-measured? (constantly true)}
                                    #(exercise author "M-self-documenting-stack" "FULL_LOOP_REVIEW: APPROVE"))]
    (is (= :already-satisfied (:outcome result)))
    (is (= "891001d08d8b37eaf50e13f985dee30c8d34340a" (get-in result [:grounded-commit :sha])))
    (is (= 1 (count contacts)))
    (is (= "retained-claim-review" (get-in result [:review-job :job-id])))))
(deftest apparatus-refusal-stays-a-failure
  (let [author (:job (json/parse-string (slurp "test/resources/wm/already-satisfied-review/run001-author.json") true))
        {:keys [result]} (exercise author "M-futonzero-prelim-practice"
                           "FULL_LOOP_REVIEW: REJECT bad apparatus\nFULL_LOOP_APPARATUS_DEFECT: completion binding broken")]
    (is (= :build-failed (:outcome result)))
    (is (= :reviewer-apparatus-defect (:failure-kind result)))
    (is (not (stop/no-finding-required? result)))))

(deftest commit-existence-and-missing-review-do-not-clear-c4
  (let [grounded {:repo "futon0" :sha "cfb1408629826c6d825e2ddc06aad84ee5ac6108"}]
    (is (seq (#'tripwire/t5 {:grounded-commit grounded :cohort? true})))
    (is (seq (#'tripwire/t5 {:grounded-commit grounded :cohort? true
                            :reviewer-job {:prompt "Review some other commit"}})))))

;; RETIRED: frozen-run001-drives-review-before-ordinary-refusal. It drove a
;; click from frozen run001 and can no longer be driven:
;; - since 4b34a46ec a click selects through :outer/selection and want
;;   execution, and its frozen D4 author/reviewer answers are bound to
;;   run001's reading-family cascade digest, which a want cascade's
;;   requisition never names;
;; - its author claim cites M-futonzero-prelim-practice and futon0 commit
;;   cfb14086, not the selected target, which 3216b63c6 refuses before review;
;; - a want click measures its mission, which for run001 would read today's
;;   live mission text and ~/code/futon0 HEAD.
;; want-click-already-satisfied-claim-is-reviewed-before-ordinary-refusal
;; (below) pins the same route on the token fixture's real mission.

(deftest ordinary-claim-refusal-is-not-an-injury
  (let [r {:run/id "claim-review" :click/id "claim-click"
           :failure {:kind :reviewed-claim-refused :stage :author-wait}
           :run-output {:outcome :guardrail-refusal}}
        c (terminal/classify r {:path "record.edn" :sha256 (apply str (repeat 64 "a"))})]
    (is (= :non-injury (:classification c)))))

(defn- token-repo []
  (io/file observation-checks/repo-root "futon2"))

(defn- commit-files [commit]
  (vec (remove str/blank?
               (str/split-lines
                (token-fixture/command (token-repo) "show" "--name-only"
                                       "--format=" commit)))))

(defn- token-claim-click
  "A want click on the token fixture's real mission whose author answers
  REFUSE :already-satisfied-at-base-head, claiming base HEAD: a fixture
  commit whose message names the selected mission (so the claim cites the
  selected target, 3216b63c6) and whose one file is not the mission text.
  The mission repository, revision and dispatch occurrence are the
  fixture's; primary-repos names only the fixture repository. Runner
  defaults throughout: the unmeasured-claim correction allowance is the
  production one (1).

  CORRECTION is the author's reply text to the correction round; REVIEW,
  the claim reviewer's verdict text, answered only if the click asks."
  [{:keys [correction review]}]
  (let [{:keys [root] :as cohort} (#'runner-test/retention-cohort "claim-review-")]
    (try
      (token-fixture/with-artifact
        (fn [_head]
          (let [note (io/file (token-repo) "notes" "policy-conditioned-eig-evidence.md")
                _ (io/make-parents note)
                _ (spit note "Existing evidence for the selected mission.\n")
                _ (token-fixture/command (token-repo) "add" ".")
                _ (token-fixture/command (token-repo) "-c" "user.name=Fixture"
                                         "-c" "user.email=fixture@example.invalid"
                                         "commit" "-qm"
                                         (str token-fixture/target
                                              ": existing evidence for the selected want"))
                claimed (token-fixture/command (token-repo) "rev-parse" "HEAD")
                card {:built "already satisfied: the evidence exists at base head"
                      :want-coverage "already satisfied at base head"
                      :matches-intent? true
                      :things-to-try ["git show --stat <proof-ref> -> the evidence note"]
                      :proof-ref claimed}
                findings (atom [])
                claim-job (fn [job-id summary]
                            {:job-id job-id :agent-id "zai-5" :state "done" :artifact-ref claimed
                             :result-summary summary
                             :result (str "FULL_LOOP_FEATURE_CARD: " (pr-str card)
                                          "\n\n" summary)
                             :feature-card card
                             :execution {:executed true :tool-events 1 :command-events 1}})
                author-job (claim-job "feature-author"
                                      "FULL_LOOP_AUTHOR: REFUSE :already-satisfied-at-base-head")
                ;; the harness's second dispatch to the author is "feature-cure"
                correction-job (claim-job "feature-cure" correction)
                ;; The harness reviewer's :result-summary is a fixed APPROVE,
                ;; read before :result, so the claim's reviewer is polled here.
                review-job {:job-id "feature-review" :agent-id "codex-7" :state "done"
                            :result-summary review
                            :execution {:executed true :tool-events 1 :command-events 1}}]
            (with-redefs [runner/primary-repos (fn [] [(.getPath (token-repo))])]
              (let [{:keys [result dispatches dispatch-requests]}
                    (#'runner-test/run-token-feature-card-attempt
                     cohort (#'runner-test/token-loop-exercised-decision)
                     {:real-mission? true
                      :artifact-sha claimed
                      :initial-author-job author-job
                      :build-files-fn commit-files
                      :runner-options
                      {:tripwire/cohort-history []
                       :tripwire/a-matrix-events []
                       :tripwire/grounding-witnesses []
                       :poll-fn (fn [_ job-id]
                                  (case job-id
                                    "feature-author" author-job
                                    "feature-cure" correction-job
                                    "feature-review" review-job))
                       ;; both repair producers a close can write through
                       :repair-system-record-fn
                       (fn [f] (swap! findings conj f) (assoc f :repair/id "claim-review-finding"))
                       :repair-record-fn
                       (fn [f] (swap! findings conj f) (assoc f :repair/id "claim-review-finding"))}})]
                {:result result :dispatches dispatches :claimed claimed
                 :dispatch-requests dispatch-requests
                 :findings @findings})))))
      (finally
        (doseq [f (reverse (file-seq (io/file root)))]
          (io/delete-file f true))))))

;; RETIRED (red fix 8): want-click-already-satisfied-claim-is-reviewed-before-
;; ordinary-refusal (f62c5d292) reached review-already-satisfied-claim! only by
;; setting :unmeasured-claim-corrections 0, the runner's legacy no-round mode,
;; not production. On a mission click every selected want's locator is C4
;; over the mission file itself (mission-hole-wants/hole-locator for checkbox
;; rows, mission-criteria/wants for criteria), so claim-mode measurement
;; refuses every already-satisfied claim :claim-mission-text-not-an-artifact,
;; whatever the claimed commit holds, and the default allowance (1) sends it
;; back to the author before any claim review. After that round a repeated
;; claim is the typed refusal (no review); a typed REFUSE reason is the
;; ordinary refusal; DONE <fresh sha> takes the normal build review. The
;; production sequence is pinned below.

(deftest want-click-already-satisfied-claim-gets-one-correction-round-then-typed-refusal
  (let [{:keys [result dispatches dispatch-requests claimed findings]}
        (token-claim-click
         {:correction "FULL_LOOP_AUTHOR: REFUSE :already-satisfied-at-base-head"
          :review "FULL_LOOP_REVIEW: REJECT the mission file is not the selected want"})
        prompt (get-in dispatch-requests ["feature-cure" :prompt])
        ;; the close keeps the terminal refusal's own data under :error-data
        correction (get-in result [:data :error-data :unmeasured-claim-correction])]
    ;; the author, then the author again for the one correction round; no
    ;; claim reviewer is contacted
    (is (= ["zai-5" "zai-5"] dispatches))
    (is (str/includes? (str prompt) "FULL-LOOP UNMEASURED CLAIM CORRECTION"))
    (is (str/includes? (str prompt) "holes/missions/M-aif-policy-conditioned-eig.md")
        "the round names the mission-text locator of the unmeasured want")
    (is (= :claim-mission-text-not-an-artifact
           (get-in correction [:claim-observation :reason])))
    (is (= [1 0 :repeated-claim]
           ((juxt :allowance :remaining-allowance :status) correction)))
    (is (= {:target token-fixture/target :author "zai-5"}
           (select-keys (:binding correction) [:target :author])))
    (is (= :guardrail-refusal (:outcome result)))
    (is (= :already-satisfied-wants-unmeasured (get-in result [:data :failure-kind])))
    (is (= claimed (get-in result [:data :author-job :artifact-ref])))
    (is (nil? (get-in result [:data :repair-obligation])))
    (is (empty? findings))))
