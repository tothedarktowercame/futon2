(ns futon2.test-support.runner-fixture
  "Report-free fixtures shared by full-loop runner tests."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [is]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.learning-trial-ledger :as learning-ledger]
            [futon2.aif.meta-injury-store :as meta-injury-store]
            [futon2.aif.morning-brief :as morning-brief]
            [futon2.aif.cascade-policy :as cascade-policy]
            [futon2.aif.policy :as policy]
            [futon2.aif.enactment-fold-source :as fold-source]
            [futon2.aif.policy-prefix-admission :as prefix-admission]
            [futon2.aif.policy-prefix-evidence :as prefix-evidence]
            [futon2.aif.seat-call-index :as seat-call-index]
            [futon2.aif.trace :as trace])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(defn complete-occurrence-bound-task!
  "Use the runner's real D-task producer with its captured occurrence and
  artifact binding. Synthetic author jobs have no independent Agency records:
  keep that absence explicit and never contact the live service."
  [complete root captured expected data]
  (complete root captured expected data
            (fn [job-id]
              (throw (ex-info "Synthetic job has no independent Agency record"
                              {:fixture/job-id job-id
                               :fixture/independent-job-unavailable true})))))

(defn declared-effective-configuration [opts]
  {:schema :wm/effective-run-configuration-v1
   :run/id (:run-id opts)
   :loaded-code-identity (or (:loaded-code-identity opts) {:status :unavailable})
   :evaluation :not-reached
   :policy-details? false
   :fpi-dark? false
   :fpi-posterior? false})

(defn- production-file-set [dir]
  (let [d (io/file dir)]
    (if (.isDirectory d)
      ;; path -> length: an append to an existing daily trace changes a length
      (into (sorted-map) (map (fn [^java.io.File x] [(.getPath x) (.length x)]))
            (filter #(.isFile ^java.io.File %) (file-seq d)))
      (sorted-map))))

(defn- file-state [path]
  (let [f (io/file path)]
    (when (.exists f) [(.length f) (.lastModified f)])))

(defn with-temp-seat-call-index*
  "Send seat-call-index rows to a temporary file for the run of F, and fail a
  test if PRODUCTION-PATH changed meanwhile. A full-loop-runtime readiness
  test appended to the production data/wm-click-loop/seat-calls.jsonl on
  every run (rows at 2026-11-25 and 2026-12-07 with job-id
  job-readiness-bounded): index-path fell through to the hard-coded default."
  [production-path f]
  (let [tmp (java.io.File/createTempFile "seat-calls-" ".jsonl")
        before (file-state production-path)]
    (try
      (with-redefs-fn {#'seat-call-index/index-path
                       (fn [] (or seat-call-index/*path* (.getPath tmp)))}
        f)
      (is (= before (file-state production-path))
          (str "the suite must not write the production seat-call index "
               production-path))
      (finally (io/delete-file tmp true)))))

(defn with-temp-seat-call-index
  "use-fixtures form of with-temp-seat-call-index* on the production path."
  [f]
  (with-temp-seat-call-index* seat-call-index/default-path f))

(defn with-hermetic-traces
  "Temporary trace, run-record, phase-replay-input, learning-ledger,
  morning-brief and meta-injury roots for a runner test namespace, and a check
  that the corresponding production file sets did not change. The run-record
  root also owns the reading-policy class history index. A futon3c test that
  drove the runner without this fixture wrote two fixture ticks into the live trace on
  2026-09-28; on 2026-10-19 four fixture runs wrote injury records and HEAD.edn
  into data/wm-meta-injuries because this fixture left the injury root live."
  [f]
  (let [root (.toFile (Files/createTempDirectory "wm-runner-trace-suite-"
                                                (make-array FileAttribute 0)))
        run-record-root (.toFile (Files/createTempDirectory
                                  "wm-runner-record-suite-"
                                  (make-array FileAttribute 0)))
        live-trace @#'trace/default-trace-dir
        live-run-records runner/default-run-record-dir
        live-brief morning-brief/default-root
        live-injuries meta-injury-store/default-root
        before [(production-file-set live-trace)
                (production-file-set live-run-records)
                (production-file-set live-brief)
                (production-file-set live-injuries)]]
    (try
      (with-redefs-fn {#'trace/default-trace-dir (.getPath root)
                       #'runner/default-run-record-dir (.getPath run-record-root)
                       #'learning-ledger/default-root
                       (str (io/file root "learning-ledger"))
                       #'morning-brief/default-root
                       (str (io/file root "morning-brief"))
                       #'meta-injury-store/default-root
                       (str (io/file root "meta-injuries"))}
        #(with-temp-seat-call-index f))
      (is (= before [(production-file-set live-trace)
                      (production-file-set live-run-records)
                      (production-file-set live-brief)
                      (production-file-set live-injuries)])
          (str "the suite must not change production trace, run-record, "
               "morning-brief or meta-injury files"))
      (finally
        (doseq [file (reverse (file-seq root))] (io/delete-file file true))
        (doseq [file (reverse (file-seq run-record-root))]
          (io/delete-file file true))))))

(defn loop-exercised-ranked-entry
  "Build a selector entry with the retained evidence required at the real
  full-loop launch gate. Tests may vary the malformed evidence downstream,
  but must not accidentally omit upstream rollout/class-scoring evidence."
  [action controller-score rank]
  {:action action
   :controller-score controller-score
   :rank rank
   :class-emission
   {:status :computed
    :consumed-in-g? true
    :risk 0.5978370007556204
    :ambiguity 0.0
    :composition :add-class-risk-and-ambiguity-once
    :model {:kind :class-emission
            :horizon 2
            :class-preference {2 {:focused 1.0}}}}
   :certificate
   {:f {:model {:kind :class-emission
                :horizon 2
                :class-preference {2 {:focused 1.0}}}}}})

(defn with-loop-exercise-evidence
  "Augment an existing selector entry at the real loop-evidence field without
  reconstructing its certificate. In particular, parameter-novelty and other
  independently produced certificate fields remain byte/field-identical."
  [ranked-entry]
  (let [action (:action ranked-entry)
        target (:target action)
        wants (->> (:observation-locators action)
                   keys
                   (remove #(= :admission/task-stated (second %)))
                   (mapv second))
        followup (cascade-policy/token-interpretation
                  :test/loop-evidence-followup
                  {:guard {:needs #{[target :test/loop-evidence-input]}
                           :forbids #{}}
                   :produces #{}})]
    (-> ranked-entry
      (assoc-in [:action :want] wants)
      (update-in [:action :precedence] conj followup)
      (assoc :class-emission
             {:status :computed
              :consumed-in-g? true
              :risk 0.5978370007556204
              :ambiguity 0.0
              :composition :add-class-risk-and-ambiguity-once
              :model {:kind :class-emission
                      :horizon 2
                      :class-preference {2 {:focused 1.0}}}}))))

(defn select-with-prefix-history
  "Select with canonical evidence from a private flight census. The retained
  explicit-absence flight is real fixture data; no policy history is invented.
  All ranked fields (including novelty and class evidence) remain intact."
  [ranked opts]
  (let [root (.toFile (Files/createTempDirectory
                       "runner-prefix-history-" (make-array FileAttribute 0)))]
    (try
      (io/copy (io/file "test/fixtures/prefix-history/flight-278b6988.edn")
               (io/file root "flight-278b6988.edn"))
      (let [steps (fold-source/conditioning-steps (.getPath root))
            census (prefix-admission/history-census steps)
            prefixes (prefix-admission/prefixes (mapv :action ranked) steps)]
        (policy/select-action-cascades
         (prefix-evidence/production-ranked ranked nil prefixes census)
         (assoc opts :policy-history-pin (prefix-admission/census-pin census))))
      (finally
        (doseq [f (reverse (file-seq root))] (io/delete-file f true))))))

(defn- synthetic-artifact-binding [_repo before author-job]
  {:fresh-author? true
   :repo "/repo"
   :pre-dispatch-head (:head before)
   :observed-head (:artifact-ref author-job)
   :author-window-start-ms 1000
   :author-window-end-ms 2000
   :corroborates? true
   :disagreement? false
   :commit (:artifact-ref author-job)})

(defn- enriched-test-fold [{:keys [shown]}]
  {:wiring {:boxes [] :wires [] :terminals []}
   :coverage-score-delta nil
   :policy-holes
   (mapv (fn [pattern-id]
           {:free (str "test construction for " pattern-id)
            :why "Production fold is isolated by this runner test"
            :unfolded-pattern pattern-id
            :obligation/id (str "test/" pattern-id)})
         shown)})

(defn isolated-runner-opts
  ([] (isolated-runner-opts {}))
  ([{:keys [mission-source-text]
     :or {mission-source-text
          "# Test mission\n\n- [ ] the selected feature card is persisted\n"}}]
   (let [repair-opts (hermetic/runner-repair-options)
         code-root (:repair-root repair-opts)
         mission-file (io/file code-root "futon2/holes/missions/M-selected.md")
         _ (io/make-parents mission-file)
         _ (spit mission-file mission-source-text)]
     (merge
      repair-opts
      {:cohort? false
       :author "zai-5" :reviewer "codex-7" :repair-reviewer "codex-1"
       :phase-log-fn (fn [_])
       :roster-fn (fn [_] {:zai-5 {:status "idle" :invoke-ready? true}
                           :codex-7 {:status "idle" :invoke-ready? true}
                           :codex-1 {:status "idle" :invoke-ready? true}})
       :refresh-fn (fn [])
       :substrate-preflight-fn (fn [_] {:route :test})
       :code-state-fn (fn [] {:repo "/futon2" :git-sha "head"
                              :git-dirty? false :repo-heads {}})
       :mode-flags-fn (fn [] {})
       :scan-render-fn (fn [& _] nil)
       :effective-run-configuration-fn declared-effective-configuration
       :version-stamp-fn identity
       :mission-fn (fn [target] {:id target :path (.getPath mission-file)})
       :construct-fn runner/construct-for-decision
       :construction-wiring-fn enriched-test-fold
       :author-artifact-observer-fn synthetic-artifact-binding
       :r16-park-fn (fn [_ finding]
                      {:ok true :id (str "test-park/" (:repair/id finding))
                       :status :parked})
       :delivery-qa-fn
       (fn [_ item]
         {:morning-brief/addendum-id (str "qa-" (:attempt-id item))})
       :queue-fn identity
       ;; bb0a6a9d0 (2026-11-06): author-enactment-prompt refuses
       ;; :discovery-enactment-option-required unless this is :on or :off.
       ;; Production sets :off (full_loop_runtime.clj :1816, :2098).
       :wm/discovery-enactment :off}))))

(defn tiny-target-prereg
  "Write a minimal preregistration with stopping-rule target 1."
  [path]
  (let [prereg {:cohort/id :test-cohort-exhaustion
                :protocol/version 4
                :status :preregistered
                :registered-on "2026-07-25"
                :purpose "Test fixture: target 1 cohort for stopping-rule verification."
                :activation :separate-append-only-marker
                :population "Test"
                :stopping-rule
                {:unit :trigger-opportunity
                 :target 1
                 :rule "Count 1 distinct eligible trigger opportunity."
                 :counts-as-attempt
                 [:selected-and-dispatched :abstained :no-selection
                  :agent-unavailable :substrate-unavailable :guardrail-refusal
                  :dispatch-failed :build-failed :grounded-no-change
                  :grounded-change]
                 :excluded [:manual-test :replay :duplicate-opportunity :pre-activation]
                 :replacement "None."}
                :allowed-triggers #{:duree-click-on-demand :duree-click-continuous
                                    :test-trigger}
                :checkpoint-order [:time-step :selection :construction :dispatch
                                   :build :adjudication :closed]
                :required-before-close #{:selection :construction :dispatch :build
                                         :adjudication}
                ;; production preregs validate close cells against this
                ;; contract; an empty map here let an invalid containment
                ;; cell pass tests while orphaning cohort-54 attempt-001
                :checkpoint-contract
                {:closed [:outcome :grounded? :artifact-only?
                          :duration-ms :resource-use]}
                :grounded-success {:outcome :grounded-change
                                   :requires []
                                   :artifact-only-counts? false}
                :machine-evolution {:allowed? true :rule "" :per-attempt-provenance []
                                    :epoch-boundary "" :analysis ""}
                :analysis {:primary [] :secondary [] :reporting ""}}]
    (io/make-parents path)
    (spit path (pr-str prereg))
    path))
