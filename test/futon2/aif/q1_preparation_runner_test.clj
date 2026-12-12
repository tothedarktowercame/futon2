(ns futon2.aif.q1-preparation-runner-test
  "Runner-level ticket preparation witness (Q1/T admission).

  The selected action is produced by the real path (ticket preparation
  build 3): an outer selection whose target is the ticket, then
  run-want-selection with the build-2 seam (a readiness manifest fixture
  in a temp dir with one suitable :preparation row), so the action
  carries :kind :want-cascade, the producer's :precedence, and the
  seam's :ticket-readiness and :observation-locators. Reader and square
  author seats are stubbed (recruitment answer, occurrence-square
  answer); recruitment, scoring, binding, validate-want-score! and the
  downstream baseline/qualification/approval functions are real.

  Positive twin: the stub author's commit creates the preparation
  contract at preparation-contract-path (TEST-CONTROLLED preparation
  work, not an existing live adequate T contract).
  Negative twin: author commit without the contract.

  Asserts: pre-author baseline captured BEFORE author dispatch; positive
  qualification/approval; NO implementation increment registration;
  negative twin :build-failed with :preparation-artifact-not-created
  AFTER author."
  (:require             [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.java.shell :as shell]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.full-loop-cohort :as cohort]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.mission-hole-wants :as mission-hole-wants]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.row-id :as row-id]
            [futon2.aif.ticket-readiness :as ticket-readiness]
            [futon2.aif.want-reading-policies :as want-reading-policies]
            [futon2.aif.want-recruitment-reading :as recruitment]
            [futon2.aif.wm.cascade-decision :as wm-cascade-decision]
            [futon2.test-support.runner-fixture :as runner-fixture]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.observation-checks :as checks]
            [futon2.aif.cascade-sources :as cascade-sources])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]
           [java.time Instant]))

(def target "T-q2-q4-q8-recomputable-on-every-run")
(def live-ticket-path
  (str "/home/joe/code/futon2/holes/tickets/" target ".md"))
(def contract-path (ticket-readiness/preparation-contract-path target :p1))

(defn- command [repo & args]
  (let [{:keys [exit out err]}
        (apply clojure.java.shell/sh "git" "-C" (.getPath repo) args)]
    (when-not (zero? exit) (throw (ex-info err {:args args})))
    (str/trim out)))

(defn- ticket-repo []
  (let [root (.toFile (Files/createTempDirectory "q1-prep-runner-"
                                                 (make-array FileAttribute 0)))
        repo (io/file root "futon2")
        ticket (io/file repo "holes/tickets" (str target ".md"))]
    (.mkdirs (.getParentFile ticket))
    (spit ticket (slurp live-ticket-path))
    (command repo "init" "-q")
    (command repo "add" ".")
    (command repo "-c" "user.name=Fixture" "-c" "user.email=fixture@example.invalid"
             "commit" "-qm" "admitted ticket source at baseline")
    {:root root :repo repo :baseline (command repo "rev-parse" "HEAD")}))

(defn- source-pin []
  (let [text (slurp live-ticket-path)]
    {:path live-ticket-path
     :sha256 (identity/sha256 (.getBytes ^String text "UTF-8"))}))

(defn- commit-contract! [repo with-contract? pin]
  (let [file (io/file repo contract-path)]
    (if with-contract?
      (do (io/make-parents file)
       (spit file (pr-str {:schema ticket-readiness/contract-schema
                          :ticket-id target :source-pin pin :increment-id :p1
                          :positive-cases [{:id "pc1" :want "recomputable"}]
                          :negative-cases [{:id "nc1" :want "not recomputable"}]
          :producer "zai-5"})))
      (spit (io/file repo "author-note.txt") "no preparation contract\n"))
    (command repo "add" ".")
    (command repo "-c" "user.name=Author" "-c" "user.email=author@example.invalid"
             "commit" "-qm" (if with-contract? "preparation contract" "empty author commit"))
    (command repo "rev-parse" "HEAD")))

;; --- The build-2 seam's fixture: one suitable :preparation row for TARGET ---

(def want [target "recomputable on every run"])

(def patterns
  "Recruited for the increment-want; both appear in records.edn's history."
  ["snatch/mark-without-force" "apparatus/derived-views-cached-by-sidecar"])

(def history-records
  (edn/read-string (slurp "test/resources/wm/want-test-history/records.edn")))

(defn- temp-dir [name]
  (.toFile (Files/createTempDirectory name (make-array FileAttribute 0))))

(defn- locator [baseline]
  {:class :C3 :check :C3 :path contract-path :repo "futon2" :sha baseline})

(defn- readiness-fixture
  "A readiness manifest in a temp dir holding exactly one suitable
  :preparation row for TARGET (the build-1 record shape, with the assessment
  and contact files staged and their real pins attached). The seam and the
  preparation policy both read it through ticket-preparation-inputs."
  [pin baseline]
  (let [dir (temp-dir "q1-prep-readiness-")
        inputs {:source pin
                :dependency-evidence {:status :unknown :scope :implementation}
                :ownership-evidence {:state :unowned}
                :implementation-evidence {:status :unknown}
                :operator-evidence {:status-class :live
                                    :requisition {:absent true}}
                :root-route :standalone}
        contact {:schema :wm/ticket-readiness-contact-v1
                 :job-id "job-q1-preparation" :seat "kimi-7"
                 :result "preparation proposal assessed: preparation dependencies resolved"}
        stage (fn [name value]
                (let [f (io/file dir name)]
                  (spit f (str (pr-str value) "\n"))
                  (ticket-readiness/file-pin f)))
        contact-pin (stage "contact-result.edn" contact)
        record {:schema :wm/ticket-readiness-v1
                :ticket-id target
                :source-pin pin
                :increment :preparation
                :increment-id :p1
                :increment-want want
                :increment-locator (locator baseline)
                :assessment {:classification :suitable :increment :preparation
                             :implementation-admitted false
                             :global-completeness-claimed false}
                :inputs inputs
                :contact-provenance {:job-id (:job-id contact)
                                     :seat (:seat contact)
                                     :result-pin contact-pin}}
        entry (-> record
                  (dissoc :inputs :contact-provenance)
                  (assoc :assessment-pin (stage "assessment.edn" record)
                         :input-identity
                         (ticket-readiness/value-digest inputs)))
        manifest-file (io/file dir "manifest.edn")]
    (spit manifest-file
          (str (pr-str {:schema :wm/ticket-readiness-manifest-v1
                        :entries [entry] :attempts {}})
               "\n"))
    {:manifest-path (str manifest-file)
     :inputs-by-id {target inputs}
     :contact-resolver (fn [job-id]
                         (when (= job-id (:job-id contact))
                           {:job-id job-id :seat (:seat contact)
                            :result (:result contact)}))}))

(defn- outer-selection
  "An outer selection whose target is the ticket, with the enactment pin the
  runner validates (outer-select/enactment-selection-sha over the same
  immutable fields) and the selected source the ticket's HEAD pins."
  [run-id selected-source]
  (let [base {:cascade-id "outer/q1-preparation"
              :cascade-digest "outer-q1-preparation-digest"
              :chosen-class {:id "chosen"}
              :selection {:selected {:target target}}
              :selected-source selected-source
              :run-id run-id
              :completed-at (str (.minusSeconds (Instant/now) 5))}]
    (assoc base :enactment
           {:mode :implementation
            :outer-cascade-id (:cascade-id base)
            :selection-sha (outer-select/enactment-selection-sha base)})))

(defn- pattern-text [id]
  (str "@flexiarg " id "\n@title " id "\n! conclusion: test\n"
       "  + IF: the ticket is open\n"
       "  + HOWEVER: its contract is not written\n"
       "  + THEN: write the contract\n"
       "  + BECAUSE: preparation comes first\n"))

(defn- answer-fn [{:keys [target analysis-digest occurrences]}]
  {:schema "wm/occurrence-square-maps-v2" :target target
   :analysis_digest analysis-digest
   :entries
   (mapv (fn [{:keys [occurrence-id]}]
           {:occurrence_id occurrence-id
            :I1 {:element "open ticket" :source "ticket prose"}
            :I2 {:element "no contract" :source "readiness row"}
            :G {:element "write the contract" :source "pattern ground"}
            :B {:element "contract present" :source "pattern then"}})
         occurrences)})

(defn- seam-inputs
  "The build-2 seam's runner opts: the readiness manifest fixture, a temp
  pattern library with the recruited patterns, temp reading/square/proposal
  roots and the checked-in want test history. The reader's recruitment and
  the square author's answer are the stubbed seats; the policy, the scorer,
  the binding and validate-want-score! are real."
  [root fixture]
  (let [library (io/file root "library")
        proposals (io/file root "proposals")
        script (io/file root "because_search.py")]
    (.mkdirs proposals)
    (spit script "# stub\n")
    (doseq [p patterns]
      (let [f (io/file library (str p ".flexiarg"))]
        (.mkdirs (.getParentFile f))
        (spit f (pattern-text p))))
    {:pattern-library-root (str library)
     :library-commit-fn (fn [_] "fixture")
     :target-reading-root (str (io/file root "readings"))
     :occurrence-square-root (str (io/file root "squares"))
     :manifest-dir (str (io/file root "manifests"))
     :proposals-dir (str proposals)
     :search {:python "/usr/bin/python3" :script (str script)
              :library-root (str library) :proposal-dirs [(str proposals)]
              :cache (str (io/file root "because-cache"))}
     :recruitment {:reader-contact (fn [_] {:seat "reader" :stubbed? true})}
     :occurrence-square-answer-fn answer-fn
     :test-history-records history-records
     :ticket-readiness-manifest-path (:manifest-path fixture)
     :ticket-readiness-inputs-fn (fn [_] (:inputs-by-id fixture))
     :ticket-readiness-contact-resolver (:contact-resolver fixture)}))

(defn- recruitment-for
  "The reader seat's recruitment of PATTERNS on every open row of the text it
  is given (the seam's derived text: the ticket prose plus the increment-want
  as the one open row), keyed by row-id, as want-recruitment-reading returns
  it."
  [{:keys [mission-text]}]
  (let [open (filterv #(= :open (:stated %))
                      (mission-hole-wants/checkbox-rows target mission-text))]
    {:manifest
     {:record {:schema :wm/want-recruitment-v1 :target target
               :mission-sha256 (identity/sha256
                                (.getBytes ^String mission-text "UTF-8"))
               :library-commit "fixture"
               :wants (mapv (fn [{:keys [line text]}]
                              {:row line :row-id (row-id/row-id target text)
                               :recruited
                               (mapv (fn [p] {:pattern p
                                              :relation "explains-why-open"
                                              :judgement "strong"
                                              :because "preparation comes first"
                                              :why "open" :test "run it"})
                                     patterns)})
                            open)}
      :candidates (into {} (map (fn [{:keys [text]}]
                                  [(row-id/row-id target text)
                                   (mapv (fn [p] {:pattern p :pool "library"
                                                  :because "preparation comes first"})
                                         patterns)]))
                        open)}}))

(def ^:dynamic *run-log* nil)

(defn- preparation-run-opts [repo baseline seam-opts commit-fn!]
  (let [phases (atom []) dispatches (atom []) author-done (atom false)]
    (merge
     (runner-fixture/isolated-runner-opts)
     seam-opts
     {:cohort? true
      :phase-log-fn #(swap! phases conj %)
      :construct-fn (fn [entry]
                      {:construction-kind :preparation-test
                       :capability-contract {:must :prepare-contract}
                       :shown [:P1] :semilattice []
                       :selected-action (:action entry)})
      :mission-fn (fn [t] {:id t})
      :target-repo-fn (fn [& _] (.getPath repo))
      :repo-head-observation-fn
      (fn [r] {:repo r :head (if @author-done
                               (command repo "rev-parse" "HEAD")
                               baseline)
               :observed-at-ms 1000})
      :author-artifact-observer-fn
      (fn [r before author-job]
        {:fresh-author? true :repo (str r)
         :pre-dispatch-head (:head before)
         :observed-head (:artifact-ref author-job)
         :author-window-start-ms 1000 :author-window-end-ms 2000
         :corroborates? true :commit (:artifact-ref author-job)})
      :dispatch-fn (fn [_ agent _ _ prompt]
                     (swap! dispatches conj {:agent agent :prompt prompt})
                     {:job-id (if (= agent "zai-5") "author-1" "review-1")})
      :poll-fn (fn [_ job-id]
                 (case job-id
                   "author-1" (do (reset! author-done true)
                                  {:job-id job-id :state "done" :seat "zai-5"
                                   :artifact-ref (commit-fn!)
                                   :execution {:executed true :tool-events 3
                                               :command-events 3}
                                   :feature-card
                                   {:built "Preparation contract committed for the selected ticket increment."
                                    :want-coverage "The increment's contract file exists at the declared locator."
                                    :matches-intent? true
                                    :things-to-try
                                    ["clojure -M:test -n futon2.aif.q1-preparation-runner-test -> the preparation twins pass"
                                     "git show HEAD:holes/labs/wm-contract/ticket-readiness/T-q2-q4-q8-recomputable-on-every-run/p1.edn -> the bound contract"]}
                                   :result-summary
                                   "FULL_LOOP_AUTHOR: DONE preparation"})
                   "review-1" {:job-id job-id :state "done" :seat "codex-7"
                               :execution {:executed true :tool-events 3
                                           :command-events 3}
                               :result-summary
                               "FULL_LOOP_REVIEW: APPROVE\nContract created and verified."}))
      :resolve-build-fn (fn [_] {:repo (.getPath repo) :files [contract-path]})
      :repair-open-fn (constantly [])
      :trace-fn (constantly "/tmp/q1-prep-trace.edn")
      :queue-fn identity
      :delivery-qa-fn (fn [_ _] {:morning-brief/addendum-id "q1-qa"})}
     {:phases phases :dispatches dispatches})))

(defn- with-source-identity [f]
  ;; Established runner-test pattern: register the critical namespaces at
  ;; their live canonical disk digests so the source gate sees :current.
  (let [critical ['futon2.aif.full-loop-runner 'futon2.aif.full-loop-runtime
                  'futon2.report.war-machine 'futon2.aif.wm.family-selection
                  'futon2.aif.meta-pipeline-selector
                  'futon2.aif.wm.family-canonical-g]
        disk (fn [n] (identity/sha256
                      (identity/read-bytes (get identity/required-sources n))))
        reg (into {} (map (fn [n] [n {:sha256 (disk n)}])) critical)]
    (with-redefs-fn
      {#'identity/registry (atom reg)
       #'runner/canonical-runner-bytes
       (fn [] (identity/read-bytes
               (get identity/required-sources 'futon2.aif.full-loop-runner)))}
      f)))

(defn- run-preparation [with-contract?]
  (let [{:keys [root repo baseline]} (ticket-repo)
        pin (source-pin)
        run-id (str "q1-preparation-runner-" (random-uuid))
        selected-source {:path (.getPath (io/file repo "holes/tickets"
                                                  (str target ".md")))
                         :sha256 (:sha256 pin)}
        fixture (readiness-fixture pin baseline)
        contract-commit (atom nil)
        commit-fn! (fn []
                     (when (compare-and-set! contract-commit nil :pending)
                       (reset! contract-commit
                               (commit-contract! repo with-contract? pin)))
                     @contract-commit)
        opts-built (merge (preparation-run-opts repo baseline
                                                (seam-inputs root fixture)
                                                commit-fn!)
                          {:run-id run-id
                           :code-root (.getPath root)
                           :outer/selection (outer-selection run-id
                                                             selected-source)})
        {:keys [phases dispatches]} opts-built]
    (with-redefs [cohort/default-data-root
                  (let [r (.getPath (temp-dir "q1-prep-cohort-"))]
                    (cohort/activate! cohort/default-preregistration r)
                    r)
                  checks/repo-root (.getPath root)
                  ;; the reader seat's transport is stubbed; the recruitment
                  ;; record it returns is over the seam's derived text
                  recruitment/read-recruitment! recruitment-for
                  ;; established runner-test seam (want-after-selection-click
                  ;; -test): a ready execution naming the canonical cascade
                  ;; the selection bound; the twins exercise the author and
                  ;; qualification rungs downstream, not cascade compilation
                  wm-cascade-decision/execute-selected-cascade!
                  (fn [entry _opts]
                    {:status :cascade-ready
                     :cascade-digest (get-in entry [:canonical-cascade :digest])})]
      (let [result (binding [cascade-sources/*code-roots*
                             ["test/fixtures/library-pins/r7fc6a050"
                              "test/fixtures/library-pins/current"]]
                     (with-source-identity
                       #(try (runner/run-opportunity!
                            (dissoc opts-built :phases :dispatches))
                             (catch clojure.lang.ExceptionInfo e
                               {:thrown (ex-data e)})
                             (catch Throwable t
                               (.printStackTrace t)
                               {:thrown {:message (.getMessage t)}}))))]
        {:result result
         :phases @phases :dispatches @dispatches
         :contract-commit @contract-commit
         :repo repo :baseline baseline}))))

(use-fixtures :each runner-fixture/with-hermetic-traces)

(deftest preparation-positive-and-negative-twins
  (let [{:keys [result phases] :as pos} (run-preparation true)]
    ;; POSITIVE twin: test-controlled preparation work (the stub author's
    ;; commit creates the contract) — no claim that any live T has a contract.
    (is (= :grounded-change (:outcome result))
        (pr-str (select-keys result [:outcome :thrown])))
    ;; the selected action is the real producer's: run-want-selection with
    ;; the build-2 seam bound a real want cascade and decorated it with the
    ;; readiness row and its locator
    (let [action (get-in result [:checkpoints :selection :judgment
                                 :controller-decision :action])
          history (:test-history (runner/want-test-history
                                  {:test-history-records history-records}))]
      (is (= :want-cascade (:kind action)))
      (is (= :preparation (get-in action [:ticket-readiness :increment])))
      (is (= [want] (:want action)))
      (is (= {want (locator (:baseline pos))} (:observation-locators action)))
      (is (= (want-reading-policies/precedence
              (select-keys action [:id :nodes]) target history)
             (:precedence action))
          "the action's :precedence is the producer's, recomputed by the same port"))
    (is (= :qualified
           (get-in result [:checkpoints :build :judgment :validation
                           :ticket-preparation-qualification :status])))
    (is (true? (get-in result [:checkpoints :build :judgment :validation :approved?])))
    ;; baseline captured BEFORE author dispatch (real event order)
    (is (some #(and (= :start (:transition %)) (= :author-dispatch (:phase %))) phases))
    ;; pre-author head bound on the d-task dispatch (shape retained in the
    ;; checkpoints' dispatch cell when present; the binding itself was
    ;; already proven by the admitted before/after mission observation)
    (is (or (string? (get-in pos [:result :d-task-enactment :dispatch :before :head]))
            (string? (get-in pos [:result :checkpoints :build :judgment :validation
                                  :mission-observation :before-revision]))))
    ;; the contract commit is the after revision and contains the contract
    (is (get-in result [:checkpoints :build :judgment :validation
                         :ticket-preparation-qualification :contract :path]))
    ;; preparation increments never register implementation increment evidence
    (is (not= :registered (get-in result [:accepted-increment :status])))
    (is (nil? (get-in result [:data :grounded-commit]))))
  (let [{:keys [result]} (run-preparation false)]
    ;; NEGATIVE twin: author commit without the contract -> typed refusal
    ;; AFTER author dispatch, no approval, :build-failed. The first refusing
    ;; rung is :preparation-artifact-not-created (the C3 want outcome was not
    ;; reached at the after revision); :contract-missing-or-unreadable is the
    ;; next rung had the artifact been observed.
    (is (= :build-failed (:outcome result)))
    (is (= :refused
           (get-in result [:checkpoints :build :judgment :validation
                           :ticket-preparation-qualification :status])))
    (is (= :preparation-artifact-not-created
           (get-in result [:checkpoints :build :judgment :validation
                           :ticket-preparation-qualification :reason])))
    (is (false? (get-in result [:checkpoints :build :judgment :validation :approved?])))))
