(ns futon2.aif.mission-observation-deferred-test
  "Reviewed mission observation and the pre-author baseline sidecar, on
  ordinary want clicks (claude-11's ruling, 2026-12-12, on kimi-2's E-653).

  Retired here: the deferred-completion resume these tests once drove (a
  second attempt resuming a held author through a stop-line, its
  :grounded-change outcome, its feature-review dispatch, its
  selected-want-accounting :pass, and the missing-sidecar refusal before a
  new external send). Authority: Joe's Option A, 2026-09-19
  (holes/labs/wm-contract/RULING-selection-precedence-2026-09-19.md): every
  ordinary click runs selection; open repair obligations are evidence on the
  record and never pre-empt; deferred completion is dormant, serving only an
  explicitly selected finding, and no production caller selects one
  (420faeb03 binds the stop-line only for a selected repair action; the want
  path never selects one). Carry target: repairs the machine does not heal
  are repaired from outside.

  The sidecar's live readers are the resume (read-pre-author-baseline, under
  a deferred author job only) and cohort/closed-execution, which validates
  the sidecar when present (futon3c run4_historical_projection and
  run4_historical_successor call it). A missing sidecar is optional there,
  so only the tampered refusal has a live reader; it is pinned at
  closed-execution."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.full-loop-cohort :as cohort]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.full-loop-runner-test :as owner]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.mission-observation :as mission-observation]
            [futon2.aif.observation-checks :as observation-checks]
            [futon2.aif.token-outcome-test :as token-fixture]
            [futon2.test-support.runner-fixture :as runner-fixture]))

(use-fixtures :once hermetic/with-hermetic-stores
              runner-fixture/with-hermetic-traces)
(use-fixtures :each (var owner/with-field-desk-stub)
              (var owner/without-live-wm-status))

(def ^:private updater-row "- [ ] **Mint the shared posterior updater")

(defn- want-click
  "One ordinary want click on the token fixture's mission (want selection
  serves the mission; no deferral, no stop-line)."
  [cohort opts]
  (with-redefs [runner/refuse-on-runner-source-drift!
                (constantly {:runner/source-check :isolated-worktree})]
    ((var owner/run-token-feature-card-attempt)
     cohort nil (assoc opts :real-mission? true))))

(defn- attempt-file [cohort name]
  (io/file (:root cohort) "test-cohort-exhaustion" "attempt-001" name))

(defn- held-click
  "A first click whose author never answers: it closes :incomplete at
  attempt-001 with the pre-author baseline retained beside it."
  [label]
  (let [cohort ((var owner/retention-cohort) label)
        run (want-click cohort
                        {:runner-options
                         {:poll-fn (fn [_ job-id]
                                     (throw (ex-info "synthetic held author"
                                                     {:failure-kind :agent-budget-expired
                                                      :job-id job-id})))}})]
    {:cohort cohort :run run}))

(defn- reaching-click
  "A click whose author's commit ticks the updater row. The commit is made
  in the fixture repo and kept on a branch, HEAD is put back, and HEAD moves
  to it only when the author is dispatched, so the pre-author baseline sees
  the row open and the reviewed artifact sees it ticked."
  []
  (token-fixture/with-artifact
   (fn [sha]
     (let [repo (str observation-checks/repo-root "/futon2")
           mission (io/file repo "holes/missions/M-aif-policy-conditioned-eig.md")
           _ (spit mission (str/replace-first (slurp mission) updater-row
                                              "- [x] **Mint the shared posterior updater"))
           _ (token-fixture/command repo "add" "holes/missions/M-aif-policy-conditioned-eig.md")
           _ (token-fixture/command repo "-c" "user.name=Fixture" "-c"
                                    "user.email=fixture@example.invalid"
                                    "commit" "-q" "-m" "author: tick the updater row")
           ticked (token-fixture/command repo "rev-parse" "HEAD")
           _ (token-fixture/command repo "branch" "author-tick" ticked)
           _ (token-fixture/command repo "reset" "-q" "--hard" sha)
           cohort ((var owner/retention-cohort) "deferred-owner-reaching")
           run (want-click cohort
                           {:artifact-sha sha
                            :initial-artifact-ref ticked
                            :dispatch-observer
                            (fn [_agent _prompt]
                              (when (= sha (token-fixture/command repo "rev-parse" "HEAD"))
                                (token-fixture/command repo "reset" "-q" "--hard" ticked)))})
           sidecar-file (attempt-file cohort "pre-author-mission-baseline.edn")
           sidecar (when (.isFile sidecar-file) (edn/read-string (slurp sidecar-file)))
           close-file (attempt-file cohort "007-closed.edn")]
       {:sha sha :ticked ticked :run run
        :sidecar? (.isFile sidecar-file)
        :after (when sidecar
                 (mission-observation/capture-after
                  {:dispatch (get-in sidecar [:baseline :request :dispatch])
                   :repository repo :revision ticked}))
        :close (when (.isFile close-file) (edn/read-string (slurp close-file)))}))))

(deftest a-held-first-click-retains-its-baseline-at-attempt-001
  (let [{:keys [cohort run]} (held-click "deferred-owner-held")
        sidecar-file (attempt-file cohort "pre-author-mission-baseline.edn")
        sidecar (when (.isFile sidecar-file) (edn/read-string (slurp sidecar-file)))]
    (is (= :incomplete (get-in run [:result :outcome])))
    (is (= :agent-budget-expired (get-in run [:result :data :failure-kind])))
    (testing "the baseline sidecar is written for attempt-001, captured before the author"
      (is (.isFile sidecar-file))
      (is (= :wm/pre-author-mission-baseline-event-v1 (:schema sidecar)))
      (is (= "attempt-001" (:attempt/id sidecar)))
      (is (= :captured (get-in sidecar [:baseline :status]))))
    (testing "the closed attempt validates with its sidecar"
      (is (map? (cohort/closed-execution (:binding cohort) "attempt-001"))))
    (testing "a tampered sidecar is refused by closed-execution, its live reader"
      (spit sidecar-file (pr-str (assoc-in sidecar [:baseline :target] "M-foreign")))
      (let [refusal (try (cohort/closed-execution (:binding cohort) "attempt-001")
                         nil
                         (catch clojure.lang.ExceptionInfo e (ex-data e)))]
        (is (= {:reason :closed-execution-unavailable :failed [:pre-author-baseline]}
               refusal))))))

(deftest reviewed-mission-observations-reach-brief-and-close
  (testing "a first click that never reaches review is unobserved, not false"
    (let [{:keys [run]} (held-click "deferred-owner-unobserved")
          observation (get-in run [:item :mission-observation])]
      (is (= :unobserved (:status observation)))
      (is (= {} (get-in run [:item :universe-after])))
      (is (seq (:rows observation)))
      (is (every? #(= :unobserved (get-in % [:after :status])) (:rows observation)))))
  (testing "a click that reaches the close reads its reviewed artifact"
    (let [{:keys [ticked run after close sidecar?]} (reaching-click)
          brief (:item run)
          observation (:mission-observation brief)
          rows (:rows observation)
          accounting (get-in close [:payload :judgment :selected-want-outcomes])
          reached? (fn [row] (str/includes? (get-in row [:locator :decl] "")
                                            "Mint the shared posterior updater"))]
      (is sidecar? "the reaching click retains its baseline too")
      (is (= :grounded-change (get-in run [:result :outcome])) "a reached want is a grounded change")
      (is (= ticked (:commit brief)))
      (is (= :reviewed-artifact (:scope observation)))
      (is (= :observed (:status observation)))
      (is (= 1 (count (filter reached? rows))) "the updater row is among the selected wants")
      (is (every? #(false? (get-in % [:before :observed])) rows))
      (is (= (mapv reached? rows) (mapv #(get-in % [:after :observed]) rows))
          "the ticked row after true, every other row after false")
      (is (= (into {} (map (juxt :token #(get-in % [:after :observed])) rows))
             (:universe-after brief)))
      (is (every? :locator rows))
      (is (string? (get-in observation [:provenance :receipt-sha256])))
      (is (= (:commit brief) (:artifact-revision observation)))
      (is (= :verified (:status accounting)) (pr-str accounting))
      (is (= (mapv #(if (reached? %) :reached :untouched) rows)
             (mapv :classification (:outcomes accounting))))
      (is (= (mapv reached? rows) (mapv #(get-in % [:after :observed]) (:outcomes accounting))))
      (is (= (mapv reached? rows) (mapv #(get-in % [:result :observed]) after))
          "the sidecar's recorded dispatch, measured at the artifact, agrees")
      (is (map? (get-in close [:payload :judgment :token-outcome-comparison]))
          "pattern comparison remains separately retained"))))

(deftest absent-reviewed-evidence-is-unobserved-not-false
  (let [view (#'runner/reviewed-mission-observation
              {:target "M-test" :want [:hole/one :hole/two]} nil)]
    (is (= :unobserved (:status view)))
    (is (= :mission-observation-not-retained (:reason view)))
    (is (= {} (:universe-after view)))
    (is (= [["M-test" :hole/one] ["M-test" :hole/two]] (:unobserved view)))
    (is (every? #(not (contains? (:after %) :observed)) (:rows view)))))
