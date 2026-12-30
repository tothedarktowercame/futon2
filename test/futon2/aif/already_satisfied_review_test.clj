(ns futon2.aif.already-satisfied-review-test
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [clojure.edn :as edn]
            [cheshire.core :as json]
            [clojure.string :as str]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.mission-registry :as missions]
            [futon2.aif.stop-line :as stop]
            [futon2.aif.author-already-satisfied-test :as prior]
            [futon2.aif.meta-terminal-injury :as terminal]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.test-support.runner-fixture :as fixture]))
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

(deftest ordinary-claim-refusal-is-not-an-injury
  (let [r {:run/id "claim-review" :click/id "claim-click"
           :failure {:kind :reviewed-claim-refused :stage :author-wait}
           :run-output {:outcome :guardrail-refusal}}
        c (terminal/classify r {:path "record.edn" :sha256 (apply str (repeat 64 "a"))})]
    (is (= :non-injury (:classification c)))))
