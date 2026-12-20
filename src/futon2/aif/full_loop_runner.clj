(ns futon2.aif.full-loop-runner
  "Authoritative real-actuation runner for one War Machine opportunity.

  One opportunity selects exactly one strategic action, constructs for that
  decision, dispatches an author, dispatches a distinct reviewer, verifies the
  resulting commit, records a typed implementation/discharge in Futon1b, queues
  Morning Brief QA, and closes every preregistered checkpoint. The deterministic
  fold executor is not an actuator here."
  (:require [futon2.data-paths :as data-paths]
            [futon2.aif.load-identity :as load-identity]
            [futon2.aif.loaded-displacement :as loaded-displacement]
            [futon2.aif.cause-scope :as cause-scope]
            [futon2.aif.flight :as flight]
            [babashka.http-client :as http]
            [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.pprint :as pp]
            [clojure.set :as cset]
            [clojure.string :as str]
            [futon2.aif.c-vector :as cv]
            [futon2.aif.c2-question :as c2-question]
            [futon2.aif.cascade-sources :as cascade-sources]
            [futon2.aif.cascade-structure :as cascade-structure]
            [futon2.aif.cascade-feedback :as cascade-feedback]
            [futon2.aif.diagnostic-use-rows :as diagnostic-use-rows]
            [futon2.aif.implementation-input :as implementation-input]
            [futon2.aif.cascade-revision :as cascade-revision]
            [futon2.aif.cascade-habit-reinforcement :as habit-reinforcement]
            [futon2.aif.cascade-plan :as cascade-plan]
            [futon2.aif.scoring-input-receipts :as input-receipts]
            [futon2.aif.scan-report :as scan-report]
            [futon2.aif.close-loop :as close-loop]
            [futon2.aif.close-retention :as close-retention]
            [futon2.aif.token-outcome :as token-outcome]
            [futon2.aif.token-outcome-pair :as token-outcome-pair]
            [futon2.aif.pattern-observation :as pattern-observation]
            [futon2.aif.policy-satisfaction :as policy-satisfaction]
            [futon2.aif.selected-want-outcome :as selected-want-outcome]
            [futon2.aif.reviewer-falsifier :as reviewer-falsifier]
            [futon2.aif.surprise :as surprise]
            [futon2.aif.route-attestation :as route-attestation]
            [futon2.aif.increment-attestation :as increment-attestation]
            [futon2.aif.run-ending-classification :as run-ending]
            [futon2.aif.wm.terminal-receipt :as terminal-receipt]
            [futon2.aif.wm.run-output :as run-output]
            [futon2.aif.wm.apparatus-certificates :as apparatus-certificates]
            [futon2.aif.wm.pattern-graph-diff :as pattern-graph-diff]
            [futon2.aif.wm.pattern-graph-view :as pattern-graph-view]
            [futon2.aif.wm.loop-node-exercise :as loop-node-exercise]
            [futon2.aif.wm.cascade-decision :as wm-cascade-decision]
            [futon2.aif.wm.on-prod-history :as on-prod-history]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.aif.kernel-example :as kernel-example]
            [futon2.aif.attempt-learning :as attempt-learning]
            [futon2.aif.learning-trial :as learning-trial]
            [futon2.aif.learning-trial-ledger :as learning-ledger]
            [futon2.aif.evidence-manifest :as evidence-manifest]
            [futon2.aif.fold-classical :as fold-classical]
            [futon2.aif.fold-cascade :as fold-cascade]
            [futon2.aif.wm.compiled-cascade-construction :as compiled-construction]
            [futon2.aif.cascade-want-projection :as cascade-wants]
            [futon2.aif.wm.executable-cascade :as executable-cascade]
            [futon2.aif.fold :as fold]
            [futon2.aif.delivery-qa :as delivery-qa]
            [futon2.aif.full-loop-cohort :as cohort]
            [futon2.aif.choice-facts :as choice-facts]
            [futon2.aif.g-term-decomposition :as decomposition]
            [futon2.aif.handoff-contract :as handoff]
            [futon2.aif.limb-evidence :as limb-evidence]
            [futon2.aif.job-text-retention :as job-texts]
            [futon2.aif.interpretation-evidence :as interpretation-evidence]
            [futon2.aif.interpretation-job :as interpretation-job]
            [futon2.aif.fact-measurement :as measurement]
            [futon2.aif.task-execution-evidence :as task-execution]
            [futon2.aif.accepted-increment :as accepted-increment]
            [futon2.aif.observation-label-wire :as observation-label-wire]
            [futon2.aif.d-predecessor-task-authority :as d-task]
            [futon2.aif.full-loop-enactment :as full-loop-enactment]
            [futon2.aif.mission-observation :as mission-observation]
            [futon2.aif.selected-mission-contract :as mission-contract]
            [futon2.aif.ticket-readiness :as ticket-readiness]
            [futon2.aif.ticket-readiness-inputs :as readiness-inputs]
            [futon2.aif.meta-pipeline-selector :as meta-pipeline]
            [futon2.aif.want-ticket-preparation :as want-ticket-preparation]
            [futon2.aif.receipt-construction :as receipt-construction]
            [futon2.aif.mission-registry :as missions]
            [futon2.aif.morning-brief :as brief]
            [futon2.aif.open-cascade-refinement :as open-cascade-refinement]
            [futon2.aif.outer-refusal-index :as outer-refusal-index]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.reading-policy-class-history-index :as class-history-index]
            [futon2.aif.outer-refusal-history :as outer-refusal-history]
            [futon2.aif.effective-run-history :as effective-run-history]
            [futon2.aif.revision-pattern-use :as revision-pattern-use]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.wm-layer-trial :as wm-layer-trial]
            [futon2.aif.pattern-registry :as patterns]
            [futon2.aif.previous-run :as previous-run]
            [futon2.aif.affective-level :as affective-level]
            [futon2.aif.outer-state :as outer-state]
            [futon2.aif.reading-policy-precision :as reading-precision]
            [futon2.aif.want-cascade-acceptance :as want-acceptance]
            [futon2.aif.want-reading-policies :as want-reading-policies]
            [futon2.aif.want-cascade-testing :as want-testing]
            [futon2.aif.pattern-belief :as pattern-belief]
            [futon2.aif.pattern-trial-read :as pattern-trial-read]
            [futon2.aif.want-recruitment-search :as recruitment-search]
            [futon2.aif.want-execution :as want-execution]
            [futon2.aif.want-selection-census :as want-census]
            [futon2.aif.mission-hole-wants :as mission-hole-wants]
            [futon2.aif.occurrence-square-registry :as square-registry]
            [futon2.aif.target-reading-registry :as target-readings]
            [futon2.aif.selected-target-reading :as selected-target-reading]
            [futon2.aif.run-participants :as participants]
            [futon2.aif.run-record-io :as run-record-io]
            [futon2.aif.write-stamp :as write-stamp]
            [futon2.aif.meta-injury-store :as meta-injury-store]
            [futon2.aif.meta-self-heal-production :as meta-self-heal]
            [futon2.aif.outer-learning-manifest :as outer-learning-manifest]
            [futon2.aif.reading-preparation-outcome :as reading-preparation-outcome]
            [futon2.aif.terminal-publication-receipt :as terminal-publication]
            [futon2.aif.registered-run-telemetry :as registered-telemetry]
            [futon2.aif.cascade-selection :as cascade-selection]
            [futon2.aif.selection-world :as selection-world]
            [futon2.aif.serving-envelope :as serving-envelope]
            [futon2.aif.selection-timing :as selection-timing]
            [futon2.aif.stop-line :as stop-line]
            [futon2.aif.harm-rules :as harm-rules]
            [futon2.aif.refusal-legality :as refusal-legality]
            [futon2.aif.replay-progress :as replay-progress]
            [futon2.aif.repair-obligation :as repair]
            [futon2.aif.repair-discharge :as repair-discharge]
            [futon2.aif.repair-discharge-receipt :as discharge-receipt]
            [futon2.aif.repair-evaluators :as repair-evaluators]
            [futon2.aif.substrate :as substrate]
            [futon2.aif.trace :as trace]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.terminal-kind-classification :as terminal-kinds]
            [futon2.report.cascade-lane :as cascade])
  (:import [java.nio.file Files]
           [java.security MessageDigest]
           [java.time Instant]
           [java.util UUID]
           [java.util.concurrent Executors ThreadFactory]))

(load-identity/register! *ns* *file*)

(def default-agency-base "http://127.0.0.1:7070")
(def default-substrate-base "http://127.0.0.1:7073")
(def ^:dynamic *runtime-defaults*
  "Production functions supplied by futon2.aif.full-loop-runtime. Tests and
  other direct callers may instead pass the same keys in their option map."
  nil)

(defn runtime-default
  "Resolve a runner function supplied explicitly or by the composition root."
  [opts default-key]
  (or (get opts default-key)
      (get *runtime-defaults* default-key)
      (throw
       (ex-info
        (str "Missing full-loop runtime default " default-key)
        {:failure-kind :missing-runtime-default
         :missing-default default-key
         :supplied-by 'futon2.aif.full-loop-runtime}))))

;; No default cast (Joe, 2026-09-25: "This nonsense about default casts must
;; be stopped"). The seats were literals here (zai-5, codex-7, codex-1, from
;; d0be5e66/887c2569) that config used whenever the caller and the env named
;; none; by 2026-09-25 two of them were not on the roster, so every click that
;; named no cast was refused at the click endpoint's cast preflight, including
;; flight clicks that never dispatch an author. A cast is now the caller's or
;; the env's; one not given is absent, and a tick that selects an action with
;; no cast records that absence where it would dispatch.
(def default-phase-log (data-paths/path "wm-full-loop-phases.edn.log"))
(def default-run-record-dir
  "Where a run drops its receipt when the caller names no directory. Under
  data/ (gitignored), not the lab root: 148 receipts accumulated there and NO
  consumer in futon2 could read one of them, because every reader matches
  `^tick-run-record-(\\d{4}-\\d{2}-\\d{2})-(.+)\\.edn$` and a bare-UUID id
  has no date (claude-7's inbox-zero analysis, 2026-09-17). A caller that
  wants a receipt kept as evidence passes :run-record-dir explicitly."
  (or (System/getenv "FUTON_WM_RUN_RECORD_DIR")
      (data-paths/path "wm-runs")))
(def default-agent-budget-ms (* 45 60 1000))
(def semantic-epoch :full-loop-real-actuation-v6)
(def required-checkpoints [:selection :construction :dispatch :build :adjudication])
(def discrimination-top-k 5)
(def discrimination-epsilon 1.0e-6)
(def artifact-window-tolerance-ms (* 2 60 1000))
(def default-build-cure-retries 1)
(def default-review-evidence-corrections 0)
(def default-author-response-corrections 1)
(def default-author-infrastructure-retries 1)
(def default-revision-rounds 1)
(def ^:private historical-verification-completion-token (Object.))
(def readiness-wake-timeout-ms
  "Safety bound for completing a fresh-session wake; it is not evidence of
  unavailability before the whistle operation itself has finished."
  (* 3 60 1000))
(def readiness-wake-poll-attempts
  "Bounded re-polls of the roster after a wake whistle. The whistle itself
  invokes the seat, so an immediate recheck can read the runner's own
  ping as :busy; only a busy seat gets more attempts."
  3)
(def readiness-wake-poll-delay-ms 1000)
(def substrate-retry-delay-ms 5000)
(def substrate-retry-timeouts-ms
  "Escalating per-attempt preflight timeouts. A busy-but-healthy store (the
  attempt-055 signature: shallow health in single-digit ms, entity route
  queued behind running query portals) passes on a later, more patient
  attempt; a dead store still fails the fast first probe."
  [15000 30000 60000])

(def default-substrate-health-url "http://127.0.0.1:7072/health")
(def wm-agent-id "war-machine")

(def ^:dynamic *wm-status-reporting?*
  "Production status reporting is on. Tests bind this false so they never
  mutate a live Agency roster."
  true)

(def ^:dynamic *r16-park-fn*
  "Hermetic override for the durable R16 park boundary. Production is nil and
  therefore uses Agency; the runner suite binds an in-memory recorder."
  nil)

(defonce ^:private wm-status-executor
  (Executors/newSingleThreadExecutor
   (reify ThreadFactory
     (newThread [_ runnable]
       (doto (Thread. runnable "wm-status-reporter")
         (.setDaemon true))))))

(defn- wm-status-payload
  [context event]
  (let [phase (:phase event)
        transition (:transition event)
        attempt (or (:attempt-id context) (:opportunity-id context) "pending")
        trigger (or (:trigger context) :unknown)]
    (cond
      (and (= :opportunity phase) (= :end transition))
      {:source "wm-full-loop" :status "idle"}

      (= :start transition)
      {:source "wm-full-loop"
       :status "invoking"
       :activity (str (name phase) " " attempt " (" (name trigger) ")")}

      :else nil)))

(defn- post-wm-status!
  [{:keys [agency-base]} payload]
  (when (and *wm-status-reporting?* payload)
    (.execute
     wm-status-executor
     ^Runnable
     (fn []
       (try
         (http/post (str agency-base "/api/alpha/agents/" wm-agent-id "/status")
                    {:headers {"Content-Type" "application/json"}
                     :body (json/generate-string payload)
                     :timeout 1500
                     :throw false})
         (catch Throwable _ nil))))))

(defn ensure-dispatch-seat!
  "Register the wm-full-loop dispatch seat so child jobs can reply in-thread.

  Attempt-002 of repair-ea1-3f4cac (2026-09-13) recorded TWO delivery losses
  downstream of the same missing registration: the author job's terminal
  delivery answered `caller-not-a-registered-seat`, and the reviewer's
  in-thread reply 404'd with `agent-not-found` for wm-full-loop. The
  build-loop precedent (wm-build-loop.sh ensure_seats) registers its two
  seats at start for exactly this reason; registration is idempotent (a
  duplicate answers 409 and is ignored). Fail-open with a stderr note only:
  a registration outage must not consume the attempt it was protecting."
  [{:keys [agency-base]}]
  (try
    (http/post (str agency-base "/api/alpha/agents")
               {:headers {"Content-Type" "application/json"}
                :body (json/generate-string
                       {:agent-id "wm-full-loop"
                        :type "claude"
                        :delivery-mode "inbox"})
                :timeout 2000
                :throw false})
    (catch Throwable _
      ;; A connection failure is the normal condition of a lap or test
      ;; without a live Agency (round-2 review: the port-1 run printed one
      ;; line per test); only a REACHABLE endpoint answering badly is
      ;; worth stderr.
      nil)))

(defn- report-wm-phase!
  [opts context event]
  (when-let [payload (wm-status-payload context event)]
    (post-wm-status! opts payload))
  (when (and (= :start (:transition event))
             (:wm-phase-state opts))
    (reset! (:wm-phase-state opts)
            {:phase (:phase event)
             :context context})))

(defn- report-wm-wait!
  [opts job first-poll-ms]
  (let [{:keys [phase context]} (or (some-> opts :wm-phase-state deref) {})
        attempt (or (:attempt-id context) (:opportunity-id context) "pending")
        elapsed-s (quot (- (System/currentTimeMillis) first-poll-ms) 1000)]
    (post-wm-status!
     opts
     {:source "wm-full-loop"
      :status "invoking"
      :activity (str (name (or phase :agent-wait)) " " attempt
                     " job " (:job-id job) " " elapsed-s "s")})))

(defn park-r16-stop-line!
  "Register the failed R16 attempt as a durable parked transition.

  The repair obligation is the dependency: resolving it is what permits a
  later continuation. A stop-line record alone is not a parked lifecycle
  transition, so failure to register this record refuses closure."
  [{:keys [agency-base] :as opts} attempt-id finding]
  (if-let [park-fn (or (:r16-park-fn opts) *r16-park-fn*)]
    (park-fn attempt-id finding)
    (let [repair-id (:repair/id finding)
          _ (when-not (and (string? repair-id) (not (str/blank? repair-id)))
              (throw (ex-info "R16 stop-line has no durable repair identity"
                              {:failure-kind :r16-park-repair-id-missing
                               :failure-stage :parked
                               :attempt-id attempt-id})))
          response
          (http/post
           (str agency-base "/api/alpha/park")
           {:headers {"Content-Type" "application/json"}
            :body (json/generate-string
                   {:agent wm-agent-id
                    :surface "morning-brief"
                    :mode "between-turn"
                    :awaiting [repair-id]
                    :payload {:node "R16"
                              :lifecycle/stage "parked"
                              :attempt-id attempt-id
                              :repair-id repair-id}})
            :timeout 5000
            :throw false})
          body (when (string? (:body response))
                 (json/parse-string (:body response) true))]
      (when-not (and (= 200 (:status response)) (:ok body)
                     (= "parked" (some-> (:status body) keyword name)))
        (throw (ex-info "R16 stop-line park registration failed"
                        {:failure-kind :r16-park-registration-failed
                         :failure-stage :parked
                         :attempt-id attempt-id
                         :repair-id repair-id
                         :response/status (:status response)
                         :response/body body})))
      body)))

(def pattern-trial-store-env
  "Env default for opts :pattern-trial-store (item 7 step 2b-ii). \"read\"
  turns the store read of pattern trials on; unset leaves it off and adds no
  key; any other value is carried as given and refused by want-test-history."
  "FUTON_WM_PATTERN_TRIAL_STORE")

(defn pattern-trial-store-default
  "{:pattern-trial-store ...} from the env, or nil when it is unset."
  ([] (pattern-trial-store-default #(System/getenv %)))
  ([getenv]
   (when-let [v (getenv pattern-trial-store-env)]
     {:pattern-trial-store (if (= "read" v) :read v)})))

(defn config
  ([] (config {}))
  ([opts]
   (merge (pattern-trial-store-default)
          {:agency-base (or (System/getenv "FUTON_WM_AGENCY_BASE")
                            default-agency-base)
           :author (System/getenv "FUTON_WM_AUTHOR_AGENT")
           :reviewer (System/getenv "FUTON_WM_REVIEWER_AGENT")
           :repair-reviewer (System/getenv "FUTON_WM_REPAIR_REVIEWER_AGENT")
           :substrate-url (or (System/getenv "FUTON_SUBSTRATE_URL")
                              (System/getenv "FUTON1B_URL")
                              default-substrate-base)
           :agent-budget-ms
           (or (some-> (System/getenv "FUTON_WM_AGENT_BUDGET_MS")
                       parse-long)
               default-agent-budget-ms)
           :phase-log (or (System/getenv "FUTON_WM_PHASE_LOG") default-phase-log)
           :replay-recording? (= "1" (System/getenv "FUTON_WM_REPLAY_RECORDING"))
           :replay-recording-root (System/getenv "FUTON_WM_REPLAY_ROOT")
           :cascade-refinement-budget
           (or (some-> (System/getenv "FUTON_WM_CASCADE_REFINEMENT_BUDGET")
                       parse-long)
               4)
           :cascade-observation-budget
           (or (some-> (System/getenv "FUTON_WM_CASCADE_OBSERVATION_BUDGET")
                       parse-long)
               2)
           :observation-labels-path (data-paths/path "wm-observation-labels" "labels.edn")
           :poll-ms 2000
           :window-days 14
           :build-cure-retries
           (let [env-val (System/getenv "FUTON_WM_BUILD_CURE_RETRIES")
                 parsed (when env-val (try (Integer/parseInt env-val)
                                           (catch Exception _ nil)))]
             (or parsed default-build-cure-retries))
           :review-evidence-corrections default-review-evidence-corrections
           ;; A narrow, opt-in-by-shape correction: only a completed author
           ;; reply which explicitly presents its dispatched base as a DONE
           ;; artifact may receive this one further ask.  The correction still
           ;; goes through the unchanged refusal and fresh-artifact gates.
           :author-response-corrections default-author-response-corrections
           :revision-rounds default-revision-rounds
           :author-infrastructure-retries default-author-infrastructure-retries
           :trigger :duree-click-on-demand
           ;; PROOF-wm-works ⟨1⟩7 part 2: every click supplies the War
           ;; Machine's own route declarations, so the route-attestation
           ;; receipt is :declared by construction rather than
           ;; :none-declared by omission. The increment evidence itself is
           ;; still earned per run — see the :build checkpoint.
           :route-attestation (increment-attestation/declarations)
           :delivery-qa-fn delivery-qa/emit!
           :cohort? true
           :semantic-epoch semantic-epoch}
          opts)))

(defn emit-phase!
  "Emit one line-oriented phase event to stdout and the durable operator log."
  [opts context event]
  ;; the fresh timestamp goes last: a context carrying an earlier :at made
  ;; end lines report their start time (click 13, 2026-09-30)
  (let [record (assoc (merge context event) :at (str (Instant/now)))
        _ (report-wm-phase! opts context event)
        _ (tripwire/observe! opts record)
        line (pr-str record)]
    (println "[wm-phase]" line)
    (flush)
    (if-let [log-fn (:phase-log-fn opts)]
      (log-fn record)
      (when-let [path (:phase-log opts)]
        (io/make-parents path)
        (spit path (str line "\n") :append true)))
    (when-let [events (:phase-events opts)]
      (swap! events conj record))
    (replay-progress/phase-event! opts record)
    record))

(declare claim-mode-observation)
(declare author-infrastructure-failure?)

(defn self-retried-terminal-result?
  "True only for initial handoff failures whose surrounding runner path already
  performs its own bounded retry.  Retry-wait failures must reach the debugger."
  [opts phase result]
  (and (author-infrastructure-failure? result)
       (case phase
         :author-wait (pos? (:author-infrastructure-retries opts 0))
         :reviewer-wait true
         :re-review-wait true
         false)))

(defn run-phase!
  "Run thunk with start/end telemetry; errors are logged and rethrown."
  ([opts context phase thunk]
   (run-phase! opts context phase thunk nil))
  ([opts context phase thunk result->event]
   (run-phase! opts context phase thunk result->event nil))
  ([opts context phase thunk result->event result->debugger-condition]
   (loop []
     (let [nano-time (or (:nano-time-fn opts) #(System/nanoTime))
           started (nano-time)
           _ (emit-phase! opts context {:phase phase :transition :start})
           attempt
           (try
             (let [result (thunk)
                   condition (when (debugger/attached?)
                               (or (terminal-kinds/unclassified-condition phase result)
                                   (when result->debugger-condition
                                     (result->debugger-condition result))
                                   (when-not (self-retried-terminal-result?
                                              opts phase result)
                                     (terminal-kinds/repairable-condition phase result))))
                   _ (when condition (throw condition))
                   _ (when (and (debugger/attached?)
                                (debugger/breakpoint-armed? [:after phase]))
                       (throw (ex-info "War Machine phase breakpoint"
                                       {:kind :wm/phase-breakpoint
                                        :phase phase
                                        :debugger/has-result? true
                                        :debugger/result result})))
                   detail (if result->event (or (result->event result) {}) {})]
               (emit-phase! opts context
                            (merge {:phase phase :transition :end :outcome :ok
                                    :duration-ms (quot (- (nano-time) started) 1000000)}
                                   detail))
               {:outcome :ok :value result})
             (catch Throwable e
               {:outcome :error :throwable e}))]
       (if (= :ok (:outcome attempt))
         (:value attempt)
         (let [throwable (:throwable attempt)]
           (if-not (and (debugger/attached?)
                        (debugger/stoppable-failure? throwable))
             (do
               (emit-phase! opts context
                            (merge
                             {:phase phase :transition :end :outcome :error
                              :duration-ms (quot (- (nano-time) started) 1000000)
                              :error-class (.getName (class throwable))
                              :error (.getMessage throwable)}
                             (select-keys (ex-data throwable)
                                          [:readiness/wake-attempted
                                           :readiness/wake-result
                                           :readiness/substrate-transient])))
               (throw throwable))
             (let [{:keys [action value debugger-dwell disposition]}
                   (debugger/await-restart!
                    (assoc context
                           :run-id (:run-id opts) :phase phase
                           :nano-time-fn nano-time
                           :debugger-dwell-ledger (:debugger-dwell/state opts)
                           :debugger-has-stop-value?
                           (true? (:debugger/has-result? (ex-data throwable)))
                           :debugger-stop-value
                           (:debugger/result (ex-data throwable)))
                    throwable)]
               (case action
                 :retry
                 (do
                   (emit-phase! opts context
                                (merge
                                 {:phase phase :transition :end :outcome :error
                                  :duration-ms (quot (- (nano-time) started) 1000000)
                                  :error-class (.getName (class throwable))
                                  :error (.getMessage throwable)
                                  :debugger/restart :retry
                                  :debugger/dwell debugger-dwell}
                                 (select-keys (ex-data throwable)
                                              [:readiness/wake-attempted
                                               :readiness/wake-result
                                               :readiness/substrate-transient])))
                   (recur))
                 (:continue :use-value)
                 (let [detail (if result->event (or (result->event value) {}) {})]
                   (emit-phase! opts context
                                (merge {:phase phase :transition :end :outcome :ok
                                        :duration-ms (quot (- (nano-time) started) 1000000)
                                        :debugger/restart action
                                        :debugger/dwell debugger-dwell}
                                       detail))
                   value)
                 :abort
                 (do
                   (emit-phase! opts context
                                (merge
                                 {:phase phase :transition :end :outcome :error
                                  :duration-ms (quot (- (nano-time) started) 1000000)
                                  :error-class (.getName (class throwable))
                                  :error (.getMessage throwable)
                                  :debugger/restart :abort
                                  :debugger/disposition disposition
                                  :debugger/dwell debugger-dwell}
                                 (select-keys (ex-data throwable)
                                              [:readiness/wake-attempted
                                               :readiness/wake-result
                                               :readiness/substrate-transient])))
                   (debugger/discharge! throwable)
                   ;; R31 / DarkTower.WarMachine.DebuggerAbortVerdict / R31-b:
                   ;; only an armed retained-value breakpoint is an operator
                   ;; cancellation. Ordinary typed and untyped failures retain
                   ;; their existing identity when the operator aborts a stop.
                   (if (and (= :wm/phase-breakpoint
                               (:kind (ex-data throwable)))
                            (true? (:debugger/has-result?
                                    (ex-data throwable))))
                     (throw
                      (ex-info
                       "War Machine run aborted by the operator at a breakpoint"
                       {:failure-kind :debugger/aborted
                        :outcome :cancelled
                        :debugger/disposition disposition
                        :debugger/restart :abort
                        :failure-stage phase
                        :phase phase
                        :debugger/discharged? true}
                       throwable))
                     (throw throwable))))))))))))

(defn discharge-proof
  "Close-data marks proving the caught failure was already decided by an
  operator abort at a phase stop. Nil when no discharge is retained. The
  proof source is the debugger's own discharge ledger — never a terminal
  keyword — so the close does not demand a second operator decision for a
  condition that was already decided (held run 2026-11-06-73839343, repair
  wm-click-loop-repair-b310a7df: a phase-level abort of an ordinary typed
  failure reached close and raised a fresh illegal-refusal hold)."
  [e]
  (when (debugger/discharged? e)
    {:debugger/discharged? true :debugger/restart :abort}))

(defn validated-close!
  "Resolve refusal legality before any close observation or persistence."
  [outcome data observe-end! close-core! attached? await-fn read-scored-field
   retain-resolution!]
  (let [{resolved-outcome :outcome resolved-data :data :as resolution}
        (refusal-legality/resolve-close-refusal
         attached? await-fn outcome data read-scored-field false)]
    (retain-resolution! resolution)
    (observe-end!)
    (close-core! resolved-outcome resolved-data)))

(defn capture-selection-world!
  "Capture the post-selection census inside a restartable debugger phase.
  A stale serving Var or signature mismatch must stop for live repair instead
  of escaping to the outer catch and closing the click as :incomplete."
  [opts context decision roster interpretation-ask outer-selection]
  (run-phase! opts context :selection-world
              #(selection-world/capture decision roster interpretation-ask
                                        outer-selection opts)))

(defn- sha256 [x]
  (let [bytes (.digest (MessageDigest/getInstance "SHA-256")
                       (.getBytes (pr-str x) "UTF-8"))]
    (apply str (map #(format "%02x" (bit-and 0xff %)) bytes))))

(defn- reviewed-mission-observation
  "Brief projection of retained evidence only; never observes or rediscovers wants."
  [action receipt]
  (let [wants (mapv #(if (vector? %) % [(:target action) %]) (:want action))
        admitted? (= :admitted (:status receipt))
        by-token (when admitted? (into {} (map (juxt :token identity)) (:rows receipt)))
        rows (mapv (fn [token]
                     (let [row (get by-token token)
                           before (get-in row [:before :observed])
                           after (get-in row [:after :observed])]
                       {:token token
                        :before (if (boolean? before) {:status :observed :observed before}
                                    {:status :unobserved})
                        :after (if (boolean? after) {:status :observed :observed after}
                                   {:status :unobserved})
                        :locator (get-in row [:before :locator])
                        :artifact-revision (:after-revision receipt)})) wants)]
    {:scope :reviewed-artifact
     :status (if admitted? :observed :unobserved)
     :reason (when-not admitted? (or (:reason receipt) :mission-observation-not-retained))
     :before-revision (:before-revision receipt)
     :artifact-revision (:after-revision receipt)
     :provenance (when receipt {:receipt-sha256 (sha256 receipt)
                               :occurrence-id (:occurrence-id receipt)})
     :receipt receipt
     :rows rows
     :universe-after (into {} (keep (fn [{:keys [token after]}]
                                     (when (= :observed (:status after))
                                       [token (:observed after)]))) rows)
     :unobserved (mapv :token (filter #(= :unobserved (get-in % [:after :status])) rows))}))

(defn- terminal-want-delta
  "UNTICKED-WORK-UNSEEN (runs d5b9b513, c5590f95): grounding (a reviewed
  commit) and want movement (a measured tick flip) are different facts; a
  reader of the run terminal needs them separately. This projection keeps
  the counts and the moving tokens distinct from the commit identity."
  [mission-view]
  (when (and (map? mission-view) (seq (:rows mission-view)))
    (let [rows (:rows mission-view)]
      {:wants (count rows)
       :before-true (count (filter #(= true (get-in % [:before :observed])) rows))
       :after-true (count (filter #(= true (get-in % [:after :observed])) rows))
       :became-true
       (mapv :token (filter #(and (= false (get-in % [:before :observed]))
                                  (= true (get-in % [:after :observed])))
                            rows))
       :still-not-true
       (mapv :token (remove #(= true (get-in % [:after :observed])) rows))})))

(defn- decision-ground
  "Content-address the controller decision without retaining a second copy.

  The selection judgment is the authoritative durable carrier.  Older cells
  repeated the complete decision under `:ground`; production decisions now
  exceed 16 MiB, so that repetition alone could push an otherwise valid
  checkpoint over the 32 MiB durability bound."
  [decision]
  {:kind :content-addressed-controller-decision
   :source [:judgment :controller-decision]
   :sha256 (sha256 decision)})

(defn- route-node-str [node]
  (cond
    (keyword? node) (name node)
    (symbol? node) (str node)
    (string? node) node
    :else (str node)))

(defn- observed-route [tags]
  (->> tags
       (partition 2 1)
       (mapv (fn [[from to]]
               {:fromNode (route-node-str (:node from))
                :toNode (route-node-str (:node to))
                :via (:via to)
                :at_ (:at to)}))))

(defn- packet-run-route
  "Route hops for a click result, from the selection seam's own :wm/route
   when present, else the observed packet boundary.

   RUN4 operator-selected production packets carry no selection-judgment
   :wm/route (only the trace-selection seam emits one), so without the
   fallback every production click ended grounded with an EMPTY route:
   persist-run-record! wrote nothing and the terminal projection then
   refused :missing-run-record AFTER the work was banked (2026-09-11
   codex20 click; 2026-09-12 u88-zai-successor click wm-click-c398aea7,
   grounded commit 5d595dc9). Historical admissions keep their explicit
   STOP_LINE->HISTORICAL_VERIFICATION hops."
  ([selection-judgment selection-ground outcome trace-path]
   (packet-run-route selection-judgment selection-ground outcome trace-path nil))
  ([selection-judgment selection-ground outcome trace-path
    {:keys [selected-action]}]
  (let [selected-action (or selected-action (:selected-action selection-judgment))
        repair-route? (= :repair-machine-failure (:type selected-action))
        historical-route?
        (and (= :historical-verification-awaiting-validation outcome)
             (= :revalidate-historical-repair
                (get-in selection-ground [:run4/enacted-action :type])))
        run4-production-pin?
        (some-> (get-in selection-ground [:run4/task-pin]) not-empty)]
    (cond-> (vec (:wm/route selection-judgment))
      (and historical-route? (empty? (:wm/route selection-judgment)))
      (into [{:node :STOP_LINE :via :repair-obligation
              :at (str (Instant/now))}
             {:node :HISTORICAL_VERIFICATION
              :via :verified-admission
              :at (str (Instant/now))}])
      (and repair-route? (not historical-route?)
           (empty? (:wm/route selection-judgment)))
      (into [{:node :STOP_LINE :via :repair-obligation
              :at (str (Instant/now))}
             {:node :FULL_LOOP_CLOSE :via outcome
              :at (str (Instant/now))}])
      (and run4-production-pin? (not historical-route?)
           (empty? (:wm/route selection-judgment)))
      (into [{:node :RUN4_PACKET
              :via :operator-selected-packet
              :at (str (Instant/now))}
             {:node :FULL_LOOP_CLOSE
              :via outcome
              :at (str (Instant/now))}])
      trace-path
      (conj {:node :TRACE
             :via "futon2.aif.trace/write-trace!"
             :at (str (Instant/now))})))))

(defn- terminal-record-context [raw-opts result]
  (let [selected-action (get-in result [:checkpoints :selection :judgment
                                        :selected-action])
        requested-pin (:run4/requested-pin raw-opts)
        failure-kind (get-in result [:data :failure-kind])
        failure-stage (get-in result [:data :failure-stage])]
    (cond
      (= :cohort-complete (:outcome result))
      {:kind :cohort-stopping-rule
       :outcome :cohort-complete
       :target (get-in result [:data :target])
       :attempted (get-in result [:data :attempted])}

      (= :initialization failure-stage)
      {:kind (or failure-kind :initialization-failed)
       :outcome :incomplete
       :failure-stage :initialization}

      (= :repair-machine-failure (:type selected-action))
      (cond-> {:kind (or failure-kind (:outcome result))
               :outcome (:outcome result)
               :repair-id (get-in selected-action [:repair-obligation :repair/id])
               :enacted-action selected-action}
        requested-pin (assoc :requested-not-enacted requested-pin))

      :else nil)))

(defn- terminal-fallback-route [result]
  (cond
    (= :cohort-complete (:outcome result))
    [{:node :COHORT :via :stopping-rule-reached :at (str (Instant/now))}
     {:node :STOPPING_RULE :via :cohort-complete :at (str (Instant/now))}]

    (= :initialization (get-in result [:data :failure-stage]))
    [{:node :INITIALIZATION
      :via (or (get-in result [:data :failure-kind]) :initialization-failed)
      :at (str (Instant/now))}
     {:node :FULL_LOOP_CLOSE :via :incomplete :at (str (Instant/now))}]

    :else
    [{:node :RUNNER :via :terminal-result :at (str (Instant/now))}
     {:node :FULL_LOOP_CLOSE :via (or (:outcome result) :unknown)
      :at (str (Instant/now))}]))

(def ^:private canonical-runner-path
  "/home/joe/code/futon2/src/futon2/aif/full_loop_runner.clj")

(defn- sha256-bytes
  "Digest the BYTES themselves. The generic sha256 hashes (pr-str x); a Java
  byte-array's pr-str carries object identity, so equal sources hashed as
  false drift (round-2 review of repair-ea1-3f4cac attempt-003: the fresh-JVM
  suite warned drift on every run)."
  [^bytes b]
  (let [d (.digest (MessageDigest/getInstance "SHA-256") b)]
    (apply str (map #(format "%02x" (bit-and 0xff %)) d))))

(defn- canonical-runner-bytes
  []
  (try (java.nio.file.Files/readAllBytes
        (java.nio.file.Path/of canonical-runner-path (make-array String 0)))
       (catch Throwable _ nil)))

(defn runner-source-drift
  "Compare source digests sampled during namespace loading with canonical disk.
   :namespaces reports the registered and explicitly required decision/close
   scope, including unregistered namespaces. This is not bytecode identity:
   edits during compilation, partial loads and later Var mutation are outside
   the capture guarantee. Only this runner's :drift retains refusal authority.
   :loaded-displacement (RUNNER-DRIFT-I) reports every loaded futon2.aif.* /
   futon2.report.* namespace whose vars' recorded lines no longer hold them
   in the classpath file (loaded-displacement/report): displacement, not
   content drift; report only, it refuses nothing."
  ([]
   (runner-source-drift (fn [path]
                          (if (= path canonical-runner-path)
                            (canonical-runner-bytes)
                            (load-identity/read-bytes path)))))
  ([canonical-read]
   (let [reports (load-identity/report load-identity/required-sources canonical-read)
         own (get reports 'futon2.aif.full-loop-runner)
         loaded (get-in own [:loaded-source :sha256])
         disk (:disk-sha256 own)]
     (cond-> {:runner/source-check (case (:status own) :stale :drift (:status own))
              :runner/loaded-present? (some? loaded)
              :runner/canonical-present? (some? disk)
              :runner/loaded-sha256 loaded :runner/canonical-sha256 disk
              :identity-kind :source-digest-at-namespace-load
              :namespaces reports
              :loaded-displacement (loaded-displacement/report)}
       (= :current (:status own)) (assoc :runner/sha256 loaded)))))

(defn- refuse-on-runner-source-drift!
  "Check BEFORE the attempt runs and refuse consumption on drift (round-2
  review: detection after execution lets a stale runner judge the attempt it
  should never have judged). :unavailable stays fail-open -- a dev checkout
  without the canonical file must not brick the loop -- but drift refuses."
  []
  (let [check (runner-source-drift)]
    (when (= :drift (:runner/source-check check))
      (binding [*out* *err*]
        (println "[wm-full-loop] REFUSING: serving runner source drifts from"
                 (str canonical-runner-path "; reload the namespace from the"
                      " canonical checkout before running attempts.")))
      (throw (ex-info "Serving runner source drifts from the canonical checkout"
                      {:outcome :build-failed
                       :failure-kind :stale-runner-source
                       :failure-stage :runner-source
                       :runner/source check})))
    (let [bad (:defects (load-identity/composition-status (:namespaces check)))]
      (when (seq bad)
        (throw (ex-info "Serving outer-selection composition is not current"
                        {:outcome :build-failed
                         :failure-kind :stale-outer-selection-composition
                         :failure-stage :runner-source
                         :critical-namespaces bad
                         :runner/source check}))))
    check))

(defn check-runner-source-phase!
  "Hold source drift before attempt creation, allowing reload then :retry.
   Recheck after the stop: a debugger-supplied value is not code identity,
   and disk may have changed while a successful breakpoint was held."
  [opts]
  (run-phase! opts {:trigger (:trigger opts)} :runner-source
              #(refuse-on-runner-source-drift!))
  (refuse-on-runner-source-drift!))

(defn abstention-carrier
  "D8/AR-16 (E-cascade-real): the abstained tick record carries its typed
  declines. Built from the judge's own decision :refusals and the cascade
  :dropped-candidates — no recomputation, no new reasons. A judge that
  abstained without recording a refusal list yields a typed absence, never
  an empty vector read as \"nothing declined\"; a tick with no recorded
  decision at all is likewise a typed absence, never :not-abstained."
  ([decision dropped-candidates] (abstention-carrier decision dropped-candidates nil))
  ([decision dropped-candidates judge-refusal]
  (cond
    ;; the judge refused the decision typed (judge-refusal): the tick abstains
    ;; with that kind, its ex-data kept under :data
    (and (nil? decision) judge-refusal)
    {:status :abstained
     :targets [(assoc (select-keys judge-refusal [:source :target :kind :missing :data])
                      :declines [])]}

    (nil? decision)
    {:status :absent :reason :no-selection-decision-recorded}

    (= :abstained (:status decision))
    (if-let [refusals (seq (:refusals decision))]
      (merge (select-keys (:abstention decision) [:case :target])
      {:status :abstained
       :targets (mapv (fn [{:keys [target kind reason missing]}]
                        (cond-> {:target target
                                 :kind kind
                                 :missing missing
                                 :declines (into []
                                                 (comp (filter #(and (= target (:target %))
                                                                     (:candidate %)))
                                                       (map #(select-keys %
                                                                          [:candidate :reason
                                                                           :missing-evidence])))
                                                 dropped-candidates)}
                          reason (assoc :reason reason)))
                      refusals)})
      {:status :absent :reason :judge-recorded-no-refusal-list})

    :else {:status :not-abstained})))

(defn chosen-precedence
  "The :precedence a summary of the chosen ACTION records: its pattern ids in
  declared order, read through learning-trial/pattern-ids-of (a want
  cascade's co-apply map or a legacy vector). An action whose precedence
  cannot be read records no :precedence and names why under
  :precedence-finding (the typed absent/held value), never []. Shared by
  chosen-summary and flight-runner's in-process click summary, the two
  writers of a click's :chosen (shot 4, box S3)."
  [action]
  (let [r (learning-trial/pattern-ids-of (:precedence action))]
    (if (= :present (:status r))
      {:precedence (:ids r)}
      {:precedence-finding r})))

(defn- want-facts-absence [facts]
  (select-keys facts [:schema :status :choice :reason]))

(defn chosen-candidate
  "The decision's candidate for a click's :chosen (WM-CHOSEN-CANDIDATE-I):
  the judge's selection law's :candidate, or for a want choice the chosen
  policy's id from choice-facts/facts (its :cascade-id, the id the want
  entry is bound by). A want decision whose facts are absent writes them
  under :candidate-finding, never under :candidate, so no reader takes the
  absence for an id. A judge's law with no :candidate adds nothing. Shared
  by chosen-summary and flight-runner/click-summary (shot 5, S1 part 2a)."
  [decision]
  (let [facts (choice-facts/facts decision)]
    (cond
      (= :want-selection (:choice facts))
      (cond
        (not= :present (:status facts))
        {:candidate-finding (want-facts-absence facts)}
        ;; the candidate is the kept menu's entry, not the action's id by
        ;; itself: an action id the menu does not hold is a finding
        ;; (claude-27, review of ad66f73a3)
        (some #(= (:chosen facts) (:id %)) (:candidates facts))
        {:candidate (:chosen facts)}
        :else
        {:candidate-finding {:schema (:schema facts) :status :absent
                             :choice :want-selection
                             :reason :chosen-policy-not-in-kept-menu}})

      (contains? (:selection-law decision) :candidate)
      {:candidate (get-in decision [:selection-law :candidate])}

      :else {})))

(defn want-choice-rank
  "The selection reasons' :rank for a want choice: the chosen policy's
  position in the want rule's order, from choice-facts/facts. {} for any
  other decision, whose :rank is its own. A want decision whose facts are
  absent gets the named absence as its :rank."
  [decision]
  (let [facts (choice-facts/facts decision)]
    (cond
      (not= :want-selection (:choice facts)) {}
      (not= :present (:status facts)) {:rank (want-facts-absence facts)}
      :else (if-let [c (first (filter #(= (:chosen facts) (:id %)) (:candidates facts)))]
              {:rank (:rank c)}
              {:rank {:status :absent :choice :want-selection
                      :reason :chosen-policy-not-in-kept-menu}}))))

(defn choice-precision-row
  "The precision row the Q6 valence carry reads. The judge's decision keeps
  it as [:selection-certificate :precision-row]. A want choice's beta is the
  same R20 quantity (reading-policy-precision over iterate-precision, from
  the same carried valence prior; want-selection-precision), kept on the
  decision as :beta: its value is the row's :beta-posterior when it was
  computed, and otherwise the :beta-posterior is an absence carrying beta's
  own reason (or choice-facts' reason when the want facts are absent)."
  [decision]
  (let [facts (choice-facts/facts decision)
        beta (:beta decision)]
    (cond
      (not= :want-selection (:choice facts))
      (get-in decision [:selection-certificate :precision-row])

      (not= :present (:status facts))
      {:beta-posterior (want-facts-absence facts)}

      (and (= :r20-computed (:status beta)) (number? (:value beta)))
      {:beta-posterior (:value beta) :source :want-selection-beta}

      :else
      {:beta-posterior {:status :absent :choice :want-selection
                        :reason (or (:reason beta) :want-beta-not-recorded)
                        :beta-status (:status beta)}})))

(defn chosen-summary
  "The chosen cascade on a tick's DECISION, for the run record: its target,
  the SELECTION LAW's :candidate, the chosen action's :id, the pattern order
  and the :unreached-wants of its construction receipt. A typed absence when
  nothing was chosen.

  WM-CHOSEN-CANDIDATE-I: :candidate is the selection law's candidate (the
  chosen entry's :cascade-id) — the value Clause C joins an enactment on —
  and :id is the chosen action's own id, beside it. They coincide when an
  action's id is its cascade-id (the seventh flight's :C1, and every decision
  candidate-derivations admits, since it refuses :action-id-not-in-candidates)
  and not otherwise; futon3c
  wm_wire_r9_candidate_enact_test/a-cascade-id-unlike-the-action-id-fails-the-wire
  is the case where they differ. Until this change :candidate carried the
  ACTION id under a key named for the candidate, so a record written before it
  carries its action id there and no :id at all.

  A decision whose selection law names no candidate OMITS :candidate rather
  than putting the action id in its place; the enactment step then records a
  typed absence (flight-runner/enact-fn). A want choice's candidate comes
  from choice-facts (`chosen-candidate`)."
  [decision]
  (if-let [action (:action decision)]
    (merge {:target (:target action)
            :id (:id action)}
           ;; the action's kind, for the terminal receipt's action-kind
           ;; row (shot 5, S1 part 2b)
           (when (contains? action :kind) {:kind (:kind action)})
           (chosen-precedence action)
           {:unreached-wants (vec (get-in action [:construction-receipt :unreached-wants]))
            :construction-kind (get-in action [:construction-receipt :kind])}
           (chosen-candidate decision))
    {:status :absent :reason :no-chosen-action}))

(defn- bounded-failure-value
  "Retain nested refusal evidence with explicit size/depth truncation."
  [value depth]
  (cond
    (string? value) (if (> (count value) 300) (str (subs value 0 300) "…") value)
    (or (nil? value) (keyword? value) (number? value) (boolean? value)) value
    (zero? depth) {:omitted :depth-limit}
    (map? value) (cond-> (into {} (map (fn [[k v]] [k (bounded-failure-value v (dec depth))]))
                             (take 32 (sort-by (comp pr-str key) value)))
                  (> (count value) 32) (assoc :omitted :entry-limit))
    (sequential? value) (let [items (vec (take 33 value))]
                          (cond-> (mapv #(bounded-failure-value % (dec depth)) (take 32 items))
                            (> (count items) 32) (conj {:omitted :entry-limit})))
    :else {:omitted :unsupported-value}))

(defn- resume-protocol-violation-detail?
  "The close wrapper for a typed same-click resume failure.

  The outer failure names its kind in :failure-kind; the protocol's checks,
  controls, and repair counts live only in the nested :failure-detail.  Keep
  this predicate exact so unrelated nested failure maps retain the generic
  scalar-only projection below."
  [error-data value]
  (and (= :resume-protocol-violation (:failure-kind error-data))
       (= :resume-protocol-violation (:kind value))))

(defn- corrected-author-job-detail?
  "True only for an author job that has passed through a narrow correction
  loop (base-head response correction or unmeasured-claim correction).  The
  terminal needs that bounded identity chain when a later, unchanged
  author gate refuses the corrected reply."
  [value]
  (and (map? value)
       (or (vector? (:author-response-corrections value))
           (map? (:unmeasured-claim-correction value)))))

(defn- bounded-corrected-author-job [job]
  "Keep the ordinary job identity plus the bounded correction evidence, rather
  than serialising an arbitrary Agency response tree."
  (cond-> (select-keys job [:job-id :agent-id :state :artifact-ref
                            :repo-observed-artifact-ref :result-summary])
    (vector? (:author-response-corrections job))
    (assoc :author-response-corrections
           (bounded-failure-value (:author-response-corrections job) 6))
    (map? (:unmeasured-claim-correction job))
    (assoc :unmeasured-claim-correction
           (:unmeasured-claim-correction job))))

(defn- rejected-answer-evidence? [v]
  (and (= :wm/rejected-answer-evidence-v1 (:schema v))
       (string? (:answer-prefix v))
       (<= (:prefix-length-bytes v 0) (* 64 1024))))

(defn- occurrence-square-authoring-failure-detail [v]
  (let [answer (:answer v)
        message (:message answer)]
    (cond-> (select-keys v [:schema :status :kind])
      (string? (:message v))
      (assoc :message (subs (:message v) 0 (min 300 (count (:message v)))))
      (:error-class v)
      (assoc :error-class (:error-class v))
      (map? answer)
      (assoc :answer
             (cond-> (select-keys answer [:reason :job-id])
               (string? message)
               (assoc :message (subs message 0 (min 300 (count message))))))
      (rejected-answer-evidence? (:answer-evidence v))
      (assoc :answer-evidence (:answer-evidence v)))))

(defn- failure-detail [error-data]
  (let [scalar? (fn [v]
                  (or (keyword? v) (number? v) (boolean? v) (nil? v)
                      (and (string? v) (<= (count v) 300))))]
    (if-not (seq error-data)
      {:absent :no-error-data}
      (let [{:keys [kept omitted]}
            (reduce-kv
             (fn [{:keys [kept omitted]} k v]
               (cond
                 (and (= :error k) (map? v)
                      (= :mission-substrate-freshness-unestablished (:kind v)))
                 {:kept (assoc kept k
                               (select-keys v [:class :message :ex-kind :kind :scanned
                                               :stale-count :error-count :stale-ids]))
                  :omitted omitted}
                 (contains? #{:refusals :outer-task-selection :fold-findings :judge-refusal} k)
                 {:kept (assoc kept k (bounded-failure-value v 6)) :omitted omitted}
                 ;; A want refusal's lists and nested maps (a duplicate row's
                 ;; :lines, a dirty library's :uncommitted paths, a direct
                 ;; task's :entry) are what the operator edits; the scalar-only
                 ;; rule below would keep the kind and drop them (item 24).
                 (and (= :want-refusal k) (map? v))
                 {:kept (assoc kept k (bounded-failure-value v 6)) :omitted omitted}
                 (and (= :failure-detail k)
                      (map? v)
                      (resume-protocol-violation-detail? error-data v))
                 {:kept (assoc kept k (bounded-failure-value v 6)) :omitted omitted}
                 ;; A correction refusal is its own bounded terminal evidence:
                 ;; the immutable binding and the retained original/request/
                 ;; corrected job identities are required to audit why the
                 ;; later author gate accepted or refused it.  Generic nested
                 ;; errors remain scalar-only below.
                 (and (= :author-response-correction k) (map? v))
                 {:kept (assoc kept k (bounded-failure-value v 6)) :omitted omitted}
                 ;; Once a corrected reply reaches the unchanged author gates,
                 ;; those gates carry it under :author-job rather than as the
                 ;; loop's direct :author-response-correction failure.  Retain
                 ;; only its stable job identity and bounded correction chain.
                 (and (= :author-job k) (corrected-author-job-detail? v))
                 {:kept (assoc kept k (bounded-corrected-author-job v)) :omitted omitted}
                 (and (= :answer-evidence k) (rejected-answer-evidence? v))
                 {:kept (assoc kept k v) :omitted omitted}
                 (and (= :occurrence-square-authoring k) (map? v))
                 {:kept (assoc kept k (occurrence-square-authoring-failure-detail v))
                  :omitted omitted}
                 (and (= :harm-match k) (map? v))
                 {:kept (assoc kept k (bounded-failure-value v 6)) :omitted omitted}
                 (and (contains? #{:c2/question :c2/brief-receipt} k) (map? v))
                 {:kept (assoc kept k (bounded-failure-value v 8)) :omitted omitted}
                 ;; The pin is nested, and it is the receiver's only route to
                 ;; the retained input, so the scalar-only rule below would
                 ;; keep :status and lose the evidence.
                 (and (contains? #{:delivery-evidence :objection :revision :verdict} k)
                      (map? v))
                 {:kept (assoc kept k (bounded-failure-value v 6)) :omitted omitted}
                 (scalar? v) {:kept (assoc kept k v) :omitted omitted}
                 (and (vector? v) (<= (count v) 32) (every? scalar? v))
                 {:kept (assoc kept k v) :omitted omitted}
                 (map? v) (let [accepted (into {} (filter (comp scalar? val)) v)
                                rejected (remove (comp scalar? val) v)]
                            {:kept (assoc kept k accepted)
                             :omitted (into omitted (map key rejected))})
                 :else {:kept kept :omitted (conj omitted k)}))
             {:kept {} :omitted []} error-data)]
        (cond-> kept
          (seq omitted) (assoc :omitted (vec (sort omitted))))))))

(defn- exception-cause-chain
  "Retain every typed exception cause, outermost first.  Close is a durable
  wrapper boundary, not permission to replace the failure that caused close
  to fail."
  [^Throwable throwable]
  (loop [current throwable chain []]
    (if current
      (recur (.getCause current)
             (conj chain
                   (cond-> {:exception-class (.getName (class current))
                            :message (or (ex-message current) "")}
                     (instance? clojure.lang.ExceptionInfo current)
                     (assoc :data (ex-data current)))))
      chain)))

(defn- clock-store-busy-cause?
  "True when THROWABLE or one of its causes is the typed clock-store busy
  failure.  That failure creates no dispatch, so the phase debugger must own
  retry rather than retaining it as a reading refusal."
  [^Throwable throwable]
  (boolean
   (some (fn [{:keys [data]}]
           (= :clock/store-busy (:failure-kind data)))
         (exception-cause-chain throwable))))

(defn- original-typed-failure [^Throwable throwable]
  (some (fn [{:keys [data]}]
          (when (and (map? data) (:failure-kind data))
            (select-keys data [:failure-kind :failure-stage :phase :kind
                               :refused :reason])))
        (reverse (exception-cause-chain throwable))))

(def ^:private retained-refusal-cause-limit 2)

(defn- refusal-cause-candidates [error-data cause-chain original-failure]
  ;; Do not walk arbitrary judgment trees: only these carrier shapes are a
  ;; refusal-cause interface.  Their full vectors are intentionally consumed,
  ;; so the reported count is exact rather than a lower bound.
  (let [containers (concat [error-data original-failure
                            (:error-data original-failure)]
                           (mapcat (fn [{:keys [data]}]
                                     [data (:original-failure data)
                                      (:error-data data)])
                                   cause-chain))
        cause (fn [m]
                (when (map? m)
                  (let [projected (select-keys m [:target :stage :kind :failure-kind
                                                  :reason :missing])]
                    (when (seq (select-keys projected [:kind :failure-kind :reason]))
                      projected))))
        family-causes (fn [container]
                        (mapcat (fn [refusal]
                                  (cons refusal (or (:failures refusal) [])))
                                (or (:refusals container) [])))]
    (->> containers
         (mapcat #(cons % (family-causes %)))
         (keep cause)
         distinct
         vec)))

(defn- write-refusal-cause-overflow! [dir run-id causes]
  (let [file (io/file dir (str "refusal-causes-" run-id ".edn"))
        artifact {:schema :wm/refusal-cause-overflow-v1 :causes causes}]
    (io/make-parents file)
    (spit file (str (pr-str artifact) "\n"))
    {:path (.getCanonicalPath file)
     :sha256 (sha256-bytes (Files/readAllBytes (.toPath file)))}))

(defn- refusal-cause-summary [error-data cause-chain original-failure overflow-writer]
  (let [causes (refusal-cause-candidates error-data cause-chain original-failure)
        retained (vec (take retained-refusal-cause-limit causes))
        omitted (vec (drop retained-refusal-cause-limit causes))]
    (cond-> {:schema :wm/refusal-cause-summary-v1
             :total-count (count causes)
             :retained-count (count retained)
             :omitted-count (count omitted)
             :causes retained}
      (seq omitted)
      (assoc :overflow
             (or (try
                   (overflow-writer causes)
                   (catch Throwable _
                     {:status :absent :reason :cause-overflow-persistence-failed}))
                 {:status :absent
                  :reason :cause-overflow-artifact-not-persisted})))))

(def held-refusal-retained-keys
  "The typed refusal fields a held downstream refusal carries into the run
  record. run-record-failure's bounded projection (failure-detail) is the
  same projection for every case: scalars survive, :delivery-evidence keeps
  its nested pin, oversized values are dropped with :omitted naming them."
  [:status :kind :reason :repair :requisition-id :cascade-digest
   :author-job :review-job :reviewer :reviewer-job :patch :answer
   :answer-evidence :delivery-evidence :objection :revision :verdict
   ;; PROVIDER-FAIL-4c review: the typed provider stop (4a) is read back from
   ;; the record by the injury classifier (4b) and the click loop (4c); without
   ;; these the record kept only :kind and neither could name the class.
   :seat :provider-failure :provider-retry :retry-job])

(defn- held-resume-data
  "The close data of a held open-cascade resume. A retained delivery failure's
  pin rides :error-data into the run record's :failure, because that record is
  the source diagnosis is pinned to (injury adf04df0: the failure reached the
  repair finding but not the source record, and diagnosis refused
  :cause-scope-unretained). Every OTHER held refusal carries its typed fields
  the same way (row HELD-RESUME-DETAIL-NOT-IN-SOURCE, record adc46631: an
  :answer-reviewer-mismatch close reached the record as
  :detail {:absent :no-error-data}); without them diagnosis of any non-delivery
  held refusal would refuse :cause-scope-unretained the same way."
  [failure-data message finding]
  (let [refusal (:downstream-refusal failure-data)]
    (cond-> {:outcome :incomplete
             :failure-kind (or (:failure-kind failure-data)
                               :open-cascade-resume-held)
             :failure-stage :cascade-resume
             :error (or (:error refusal) message)
             :cause (select-keys refusal [:kind :cause :throwable])
             :held-phase (:held-phase failure-data)
             :downstream-refusal refusal
             :repair-obligation finding}
      (seq (select-keys refusal held-refusal-retained-keys))
      (assoc :error-data (select-keys refusal held-refusal-retained-keys)))))

(defn- run-record-failure
  "WM-CLICK-REASON-I: the failure a click closed on, for its run record, so
  the flight's click entry can say why (record-summary reads only the run
  record). Read from the close map (RESULT's :data, as the close catch
  writes it: :failure-kind :failure-stage :error :cause :error-data), as
  {:kind :stage :error :cause :detail}; {:absent :no-failure} when the close carries
  no failure kind. A close no exception reached has no cause to give."
  ([result] (run-record-failure result (constantly nil)))
  ([result overflow-writer]
   (let [d (:data result)
        original (:original-failure d)
        effective (if (:failure-kind original)
                    (merge d original
                           {:wrapped-by (select-keys d [:failure-kind
                                                       :failure-stage])})
                    d)
        ask (or (get-in result [:checkpoints :selection :judgment
                                :interpretation-ask])
                (get-in result [:checkpoints :selection :sorry
                                :interpretation-ask]))]
    (if-let [kind (:failure-kind effective)]
      (cond-> {:kind kind
               :stage (or (:failure-stage effective)
                          {:absent :no-failure-stage})
               :error (if (str/blank? (str (:error d)))
                        {:absent :no-error-message}
                        (:error d))
               :cause (cond
                        (seq (:cause-chain d)) (:cause-chain d)
                        (contains? d :cause) (:cause d)
                        :else
                        {:absent :close-without-exception})
               :detail (cond-> (failure-detail (:error-data d))
                         (:wrapped-by effective)
                         (assoc :wrapped-by (:wrapped-by effective)))
               :causes (refusal-cause-summary (:error-data d) (:cause-chain d) original
                                               overflow-writer)}
        (:target d) (assoc :target (:target d))
        ask (assoc :context {:phase (:failure-stage d)
                             :interpretation-ask ask}))
      {:absent :no-failure}))))

(defn grounded-commit-for
  "PROOF-2b (click 13, tick-run-record-2026-09-30-1790737908): the grounded
  commit of a closed RESULT as {:repo .. :sha ..}, for the terminal action
  receipt. Read from the close map's own grounds — the artifact binding's
  repo and its observed authored commit (set only when the observation was
  valid, so never a guess; click 13's was futon7 891001d while the receipt
  said :commit nil, because the d-task enactment's verification had refused
  and carried no revision pair), else the close's :repo/:commit. Nil when
  the result names no commit: the receipt then records a typed absence."
  [result]
  (let [repo (or (get-in result [:data :artifact-binding :repo])
                 (get-in result [:data :repo]))
        binding-commit (get-in result [:data :artifact-binding :commit])
        sha (or (when (and (string? binding-commit) (re-matches #"[0-9a-f]{7,40}" binding-commit)) binding-commit)
                (get-in result [:data :commit]))]
    (when (and sha (string? sha) (re-matches #"[0-9a-f]{7,40}" sha))
      (cond-> {:sha sha}
        (not (str/blank? (str repo))) (assoc :repo repo)))))

(defn want-selection-record
  "The run record's :want-selection: the outer selection's id and what
  want-execution/after-selection returned (or why retaining it failed), read
  from the :selection checkpoint judgment. A click that never reached a want
  selection records a typed absence."
  [judgment]
  (if (or (contains? judgment :want-execution/after-selection)
          (contains? judgment :want-selection/retention-error))
    (cond-> {:schema :wm/want-selection-v1
             :selection-id (get-in judgment [:outer-task-selection :id])
             :validated? (true? (:want-selection/validated? judgment))}
      (contains? judgment :want-execution/after-selection)
      (assoc :after-selection (:want-execution/after-selection judgment))
      (contains? judgment :want-selection/retention-error)
      (assoc :retention-error (:want-selection/retention-error judgment))
      ;; R8 piece 2: what the want scorer read
      (contains? judgment :want-selection/scored-from)
      (assoc :scored-from (:want-selection/scored-from judgment))
      (contains? judgment :selected-want-census)
      (assoc :selected-want-census (:selected-want-census judgment)))
    {:schema :wm/want-selection-v1 :status :absent
     :reason :no-want-selection-retained}))

(defn want-selection-carried
  "The keys of a :selection cell's judgment that want-selection-record reads
  from what the want selection retained (O1): what after-selection returned,
  whether it was validated, and why retaining it failed. Every cell that
  replaces the pending one carries them over from the pending cell's
  judgment, the held open-cascade cell included (shot 5, S1 part 3b2), so
  the run record names the want selection whichever cell it is written
  from."
  [pending-judgment]
  (select-keys pending-judgment [:want-execution/after-selection
                                 :want-selection/validated?
                                 :want-selection/retention-error
                                 :want-selection/scored-from
                                 :selected-want-census]))

(defn outer-task-selection-record
  "Validate and return the exact outer selection receipt retained at selection.
  Only explicitly supplied historical receipts are validated. Missing receipts
  return nil: modern selection is retained at :outer/selection, not a deleted
  selector's synthetic absence. Identity-inconsistent supplied receipts still
  become typed absences; no population, seed, draw or choice is recomputed."
  [receipt decision]
  (let [chosen-target (get-in receipt [:chosen :id])
        action-target (get-in receipt [:action :target])
        decision-targets
        (set (keep identity
                   (concat [(get-in decision [:action :target])]
                           (map :target (:refusals decision)))))
        valid-no-choice? (and (contains? (:chosen receipt) :absent)
                              (nil? (:action receipt))
                              (empty? decision-targets))]
    (cond
      (nil? receipt) nil

      ;; Modern outer selection is retained verbatim at :outer/selection.
      ;; It is not the deleted judge's legacy receipt and must not be copied
      ;; into that compatibility slot as :receipt-schema-invalid.
      (and (nil? (:schema receipt))
           (string? (:id receipt))
           (map? (:selection receipt))
           (map? (:enactment receipt))
           (contains? receipt :chosen-class))
      nil

      (not= :wm/outer-task-selection-v1 (:schema receipt))
      {:schema :wm/outer-task-selection-v1
       :status :absent :reason :receipt-schema-invalid
       :observed-schema (:schema receipt)
       :observed-receipt receipt}

      (and (not valid-no-choice?)
           (or (not (string? chosen-target))
               (not= chosen-target action-target)
               (and (seq decision-targets)
                    (not (contains? decision-targets chosen-target)))))
      {:schema :wm/outer-task-selection-v1
       :status :absent :reason :receipt-identity-inconsistent
       :receipt-target chosen-target
       :action-target action-target
       :decision-targets (vec (sort decision-targets))
       :observed-receipt receipt}

      :else receipt)))

(defn retain-outer-task-selection
  "Carry the judge's receipt on the native selected or abstained checkpoint arm.
  The pure outer-selection-trace projection rides beside the receipt; the
  receipt itself is stored unchanged at its existing path.  The 4-arity also
  retains the typed reading-preparation outcome beside the trace."
  ([selection-cell selected? receipt]
   (let [arm (if selected? :judgment :sorry)]
     (-> selection-cell
         (assoc-in [arm :outer-task-selection] receipt))))
  ([selection-cell selected? receipt reading-preparation-outcome]
   (let [arm (if selected? :judgment :sorry)]
     (-> (retain-outer-task-selection selection-cell selected? receipt)
         (assoc-in [arm :reading-preparation] reading-preparation-outcome)))))

(defn- retained-interpretation-ask [result]
  (or (get-in result [:checkpoints :selection :judgment :interpretation-ask])
      ;; Typed refusal/re-decision records travel on the sorry cell.
      (get-in result [:checkpoints :selection :sorry :interpretation-ask])
      {:status :not-applicable
       :reason :selection-complete-no-ask-required}))

(defn- retained-selected-target-reading
  ([result]
   (retained-selected-target-reading nil result))
  ([reading-state result]
   (let [{:keys [status record]}
         (if (instance? clojure.lang.IDeref reading-state)
           @reading-state
           reading-state)]
     (or record
         (get-in result [:checkpoints :selection :judgment
                         :selected-target-reading-request])
         (get-in result [:checkpoints :selection :sorry
                         :selected-target-reading-request])
         (case status
           :not-started
           {:status :not-applicable
            :reason :selected-target-reading-not-required}
           :started
           {:status :absent
            :reason :selected-target-reading-started-without-result}
           :completed
           {:status :absent
            :reason :selected-target-reading-completed-without-result}
           {:status :absent
            :reason :selection-checkpoint-without-request})))))

(defn- selection-checkpoint-decision
  "The selection checkpoint's decision, found where the close reads it: the
  judgment's :controller-decision or :decision, else the sorry's :decision."
  [result]
  (or (get-in result [:checkpoints :selection :judgment :controller-decision])
      (get-in result [:checkpoints :selection :judgment :decision])
      (get-in result [:checkpoints :selection :sorry :decision])))

(defn- retained-reading-frontiers
  "Keep the current menu measurement separate from bounded preparation work.
  Preparation's pending count is never a selection verdict.
  On a want click (shot 5, S1 part 3f2) the judge's certificate is not read:
  with no preparation frontier and no field on the outer selection, the
  selection frontier is a named not-applicable."
  ([result outer-task-selection]
   (retained-reading-frontiers nil result outer-task-selection))
  ([reading-state result outer-task-selection]
   (let [preparation (retained-selected-target-reading reading-state result)
        prepared-frontier (:frontier preparation)
        want? (choice-facts/want-decision? (selection-checkpoint-decision result))
        field (or (get-in outer-task-selection [:policy :policy-field])
                  (get-in outer-task-selection [:policy-field])
                  (when-not want?
                    (or (get-in result [:checkpoints :selection :judgment
                                        :decision :selection-certificate :target-policy-field])
                        (get-in result [:checkpoints :selection :sorry
                                        :decision :selection-certificate :target-policy-field]))))
        families (:families field)
        reading-absent? #(some (fn [f] (contains? #{:no-current-target-reading
                                                    :stale-target-reading} (:kind f)))
                              (:failures %))]
    {:selection-frontier
     ;; A pre-choice preparation record is the only carrier that survives a
     ;; successful redecision with the original 700-wide menu intact.  The
     ;; redecided outer receipt is deliberately narrower (the selected family),
     ;; so never use it to overwrite that producer measurement.
     (if (seq (:eligible-target-ids prepared-frontier))
       {:field-source-pin (:field-source-pin preparation)
        :eligible-ids (:eligible-target-ids prepared-frontier)
        :assessed-ids (:assessed-target-ids prepared-frontier)
        :reading-absent-ids (:reading-absent-ids prepared-frontier)
        :other-exclusions (:other-failures preparation)}
       (if (seq families)
       {:field-source-pin (:source-pin field)
        :eligible-ids (mapv :target-id families)
        :assessed-ids (mapv :target-id (filter #(= :computed (:status %)) families))
        :reading-absent-ids (mapv :target-id (filter reading-absent? families))
        :other-exclusions (into {} (keep (fn [f]
                                            (let [ks (vec (remove #(contains? #{:no-current-target-reading :stale-target-reading}
                                                                         (:kind %)) (:failures f)))]
                                              (when (seq ks) [(:target-id f) ks]))) families))}
       (if want?
         {:status :not-applicable
          :reason choice-facts/want-selection-reads-no-target-policy-field}
         {:status :unavailable :reason :target-policy-field-not-retained})))
     :preparation-backlog
      (select-keys preparation [:schema :status :reason :deadline-ms :field-source-pin
                                :frontier :records :pending :other-failures])})))

(defn- run-ending-focus-input
  "The focus part of the run-ending classifier's input for DECISION (shot 5,
  S1 part 3e). A want decision (choice-facts/want-decision?) is answered
  before any key of the judge's is read: it keeps no focus receipt, so the
  classifier gets a named not-applicable absence. Any other decision gives
  its certificate's focus receipt, or nil, as before."
  [decision]
  (if (choice-facts/want-decision? decision)
    {:focus-receipt-absence
     {:status :not-applicable
      :reason choice-facts/want-selection-keeps-no-focus-receipt}}
    {:focus-receipt (get-in decision [:selection-certificate :focus-receipt])}))

(defn- terminal-run-ending-classification
  "Use the receipt produced at cohort close when that boundary was reached.
   Terminal paths that close earlier still run the same total classifier from
   the evidence available at record publication; its typed refusal is data,
   never a reason to omit the receipt."
  [raw-opts result decision]
  (or (:run-ending-classification result)
      (run-ending/classify
       (merge
        {:close {:outcome (:outcome result)
                 :grounded? (boolean (#{:grounded-change :grounded-progress}
                                       (:outcome result)))
                 :artifact-only? (= :artifact-only (:outcome result))
                 :failure-kind (get-in result [:data :failure-kind])
                 :occurrence (or (get-in result [:data :repair/occurrence])
                                 (get-in result [:data :occurrence]))
                 :route-attestation (:route-attestation result)
                 :route-attestation-ref (:route-attestation-ref result)}
         :occurrence (or (get-in result [:data :repair/occurrence])
                         (get-in result [:data :occurrence]))
         :route-attestation (:route-attestation result)
         :outer-selection (:outer/selection
                           (selected-target-reading/current-options raw-opts))}
        (run-ending-focus-input decision)))))

(defn- process-receipts
  "Retain process-conduct evidence from the exact cells that crossed the run.
  Missing evidence is typed; this projection never reconstructs a receipt
  from a newer file or a later job."
  [result]
  (let [selection (get-in result [:checkpoints :selection :judgment])
        construction (get-in result [:checkpoints :construction :judgment])
        build (get-in result [:checkpoints :build :judgment])
        validation (:validation build)
        action (or (:selected-action selection) (:selected-action construction))
        interpretations (or (:interpretation-receipts action)
                            (:interpretation-receipts construction))]
    {:schema :wm/process-receipts-v1
     :interpretation (if (seq interpretations)
                       {:status :present :receipts (vec interpretations)}
                       {:status :absent :reason :not-retained-by-producer})
     :selection-redecision
     (or (:selected-target-reading-redecision selection)
         {:status :not-applicable
          :reason :no-redecision-crossed-this-run})
     :author-request
     (or (get-in validation [:author :request-receipt])
         {:status :absent :reason :author-request-not-retained-by-producer})
     :review-verdict
     (if (contains? validation :review-gate)
       {:status :present
        :review-job (:review-job validation)
        :approved? (:approved? validation)
        :gate (:review-gate validation)}
       {:status :absent :reason :review-not-reached})
     :falsifier-verdict
     (if (contains? validation :reviewer-falsifier-verification)
       {:status :present
        :verification (:reviewer-falsifier-verification validation)
        :receipt (:reviewer-falsifier validation)}
       {:status :absent :reason :falsifier-review-not-reached})
     :target-document
     (or (:mission-want-source action)
         {:status :absent :reason :selected-action-has-no-document-source})
     :morning-brief
     (or (:morning-brief-ref result)
         {:status :absent :reason :morning-brief-not-produced})}))

(defn persist-run-record!
  [raw-opts run-id started-at result]
  (let [observed (observed-route (:wm/route result))
        route (if (seq observed)
                observed
                (observed-route (terminal-fallback-route result)))
        grounded-commit (grounded-commit-for result)
        selected-target-reading-state (:selected-target-reading/state raw-opts)
        nano-time (or (:nano-time-fn raw-opts) #(System/nanoTime))
        elapsed-nanos (when-let [start (:run-timing/start-nanos raw-opts)]
                        (max 0 (- (nano-time) start)))
        phase-timing (registered-telemetry/phase-timings
                      (some-> (:phase-events/state raw-opts) deref)
                      (:debugger-dwell/state raw-opts)
                      run-id)
        timing (merge phase-timing
                      {:wall-clock-ms (when elapsed-nanos
                                        (quot elapsed-nanos 1000000))
                       :started-at started-at
                       :finished-at (str (Instant/now))
                       :selection-subphases
                       (selection-timing/receipt
                        (:selection-timing/state raw-opts)
                        (reduce + 0
                                (map #(get-in phase-timing
                                              [:phase-timings-ms %] 0)
                                     [:selection
                                      :selected-target-reading-redecision
                                      :occurrence-square-redecision])))})
        usage (registered-telemetry/model-usage
               (:registered-run/job-ledger raw-opts)
               {:run-id run-id :click-id (:click-id raw-opts)})
        refresh (or (some-> (:preference-refresh/state raw-opts) deref)
                    {:absent :refresh-not-reached})
        chronology (registered-telemetry/chronology-finish
                    (:registered-run/chronology-start raw-opts) raw-opts refresh)]
    (if (seq route)
      (let [dir (io/file (or (:run-record-dir raw-opts) default-run-record-dir))
            target (io/file dir (str "tick-run-record-" run-id ".edn"))
            pin-identity (or (get-in result [:checkpoints :selection :ground
                                             :run4/task-pin])
                             (get-in result [:checkpoints :construction :judgment
                                             :run4/task-pin]))
            environment-attestation
            (get-in result [:checkpoints :selection :ground
                            :run4/operator-selection :authority-attestation
                            :effective-environment])
            terminal-context (terminal-record-context raw-opts result)
            decision (or (get-in result [:checkpoints :selection :judgment :controller-decision])
                         (get-in result [:checkpoints :selection :judgment :decision]))
            ;; D8/AR-16: an abstained tick throws before a judgment cell is
            ;; written; its decision and the judge's dropped candidates
            ;; travel on the :no-selection sorry cell instead.
            selection-sorry (get-in result [:checkpoints :selection :sorry])
            ;; a completed selection refused downstream (Q5: reading-policy
            ;; execution semantics owed) closes on the :no-selection cell;
            ;; the record keeps the decision it selected with, not nothing
            retained-decision (or decision
                                  (when (map? (get-in selection-sorry [:decision :action]))
                                    (:decision selection-sorry)))
            run-ending-classification
            (terminal-run-ending-classification raw-opts result retained-decision)
            answer-delivery (or (get-in result [:checkpoints :selection :judgment
                                                :answer-delivery])
                                (get-in selection-sorry [:downstream-refusal :answer-delivery]))
            abstention (abstention-carrier (or decision (:decision selection-sorry))
                                           (:dropped-candidates selection-sorry)
                                           (:judge-refusal selection-sorry))
            outer-task-selection
            (outer-task-selection-record
             (or (get-in result [:checkpoints :selection :judgment
                                 :outer-task-selection])
                 (get-in result [:checkpoints :selection :sorry
                                 :outer-task-selection]))
             (or decision (:decision selection-sorry)))
            declaration-reads (cascade-sources/provenance
                               (some-> (:declaration-reads/state raw-opts) deref))
            participants-record (participants/record-value raw-opts)
            ;; Requirements Q6: what this run read as its predecessor, and
            ;; its own terminal carrier, which closes it in the run stream
            valence-carry (affective-level/valence-carry
                           (:q6/predecessor raw-opts)
                           (choice-precision-row (or decision (:decision selection-sorry))))
            q6-terminal (previous-run/terminal
                         {:run-id run-id :started-at started-at
                          :decision (or decision (:decision selection-sorry))
                          :outcome (:outcome result)
                          :downstream (:downstream-refusal selection-sorry)
                          :focus (get-in outer-task-selection [:policy :focus-receipt])
                          :valence-carry valence-carry})
            world-at-selection (or (get-in result
                                            [:checkpoints :selection :judgment
                                             :world-at-selection])
                                   (get-in result
                                           [:checkpoints :selection :sorry
                                            :world-at-selection])
                                   {:schema :wm/world-at-selection-v1
                                    :failure-count 1
                                    :failures [{:part :world-at-selection
                                                :status :failed
                                                :error "selection did not attach census"}]})
            habit-reads (input-receipts/habit-log
                         (some-> (:habit-reads/state raw-opts) deref))
            record (cond-> {:run/id run-id
                    :runner/source (:runner/source result)
                    ;; A2: what the machine was serving on when the run
                    ;; started; an explicit absence when the run began
                    ;; without a capture (pre-envelope callers).
                    :serving-envelope (or (:serving-envelope raw-opts)
                                          serving-envelope/absent-receipt)
                    :participants participants-record
                    :habit-reads habit-reads
                    ;; The report's locally built fold is not returned to
                    ;; this runner. Retain an explicit absence unless the
                    ;; selection input was supplied; never re-fold here.
                    :habit-fold-snapshot
                    (input-receipts/habit-fold-snapshot
                     (:enactment-fold raw-opts) habit-reads
                     ;; the decision :decision below retains, so the
                     ;; validator reads the same route
                     retained-decision)
                    :declaration-reads declaration-reads
                    ;; After selection: these labels are for the next decision.
                    :observation-labels (observation-label-wire/record-declaration-reads!
                                         (:observation-labels-path raw-opts) declaration-reads)
                    :click/id (:click-id raw-opts)
                    :discovery-enactment (:wm/discovery-enactment raw-opts)
                    :discovery-receipt (get-in result [:data :discovery-receipt])
                    :startedAt started-at
                    :registered-run/timing timing
                    :registered-run/model-usage usage
                    :registered-run/chronology chronology
                    :run-output (run-output/receipt result grounded-commit)
                    :process-receipts (process-receipts result)
                    :apparatus-certificates
                    (apparatus-certificates/receipt
                     {:decision decision :participants participants-record
                      :model-usage usage :timing timing})
                    :loop-node-exercise (loop-node-exercise/receipt decision)
                    :registered-run/critical-parameters
                    (selection-world/critical-task-counts world-at-selection raw-opts)
                    :selectorSeam "live:validated-selection"
                    ;; the decision it selected with, also when refused
                    ;; downstream (Q5 debt): selection was reached, and a
                    ;; :selection-not-reached absence here was counted by Q7
                    :selection-event (habit-reinforcement/selection-event retained-decision)
                    :habit-reinforcement (or (:habit-reinforcement result)
                                             (habit-reinforcement/evaluate decision (:outcome result) nil))
                    :cascade-feedback (or (:cascade-feedback result)
                                          {:status :absent
                                           :reason :no-selected-cascade-feedback})
                    :pattern-graph-diff (or (:pattern-graph-diff result)
                                            {:status :absent
                                             :reason :no-selected-action})
                    :pattern-graph-view
                    (if-let [graph-path (:pattern-graph-path raw-opts)]
                      (pattern-graph-view/for-action
                       graph-path
                       (cascade-selection/enacted-action decision))
                      {:status :absent :reason :pattern-graph-path-not-supplied})
                    :scan-report (scan-report/retain!
                                  target (some-> (:scan-report/state raw-opts) deref)
                                  (runtime-default raw-opts :scan-render-fn))
                    ;; This tick's accounts travel with its retained decision;
                    ;; never reconstruct them from a newer trace or corpus.
                    :mission-hole-coverage (or (:mission-hole-coverage decision)
                                               {:status :absent :reason :coverage-not-recorded})
                    :live-c-coverage (or (:live-c-coverage decision)
                                         {:status :absent :reason :coverage-not-recorded})
                    :traceWritten (boolean (:trace-path result))
                    :trace-publication
                    (or (:trace-publication result)
                        {:status :absent
                         :reason :trace-publication-not-reported})
                    ;; Only this run's retained selection supplies validity
                    ;; quantities. No historical checkpoints or trace lookup.
                    :decision (cond->
                               (assoc (select-keys retained-decision
                                                   [:selection-law :selection-certificate
                                                    :initial-belief-receipt :enumeration-completeness :measured-a :accumulation
                                                    :accumulation-bmr])
                                      :g-term-decomposition (decomposition/from-result result)
                                      :abstention abstention
                                      ;; the chosen plan, so a flight can read
                                      ;; what it left unreached from the record
                                      :chosen (chosen-summary retained-decision))
                               ;; An abstention selected nothing, but its
                               ;; already-measured construction, frontier,
                               ;; and loop-node receipts remain evidence.
                               ;; Q2 is one such carrier, not the guard for
                               ;; retaining the others: an incomplete menu
                               ;; can have a frontier with no Q2 construction.
                               (and (nil? retained-decision)
                                    (seq (select-keys
                                          (get-in selection-sorry
                                                  [:decision :selection-certificate])
                                          [:q2-construction :target-policy-field
                                           :reading-frontier :loop-node-exercise])))
                               (assoc :selection-certificate
                                      (select-keys (get-in selection-sorry [:decision :selection-certificate])
                                                   [:q2-construction :target-policy-field
                                                    :reading-frontier :loop-node-exercise])))
                    ;; PROOF-2b: the click's interpretation ask.  Once a tick
                    ;; has selected an admitted action, an ask is not missing:
                    ;; it is inapplicable.  Keep that distinct from the typed
                    ;; absence/refusal produced when an ask was required.
                    :interpretation-ask (retained-interpretation-ask result)
                    :selected-target-reading
                    (retained-selected-target-reading selected-target-reading-state result)
                    :reading-frontiers
                    (retained-reading-frontiers selected-target-reading-state
                                                result outer-task-selection)
                    :outer-repeat-comparison
                    (or (some-> (:outer-repeat-comparison/state raw-opts) deref)
                        {:schema :wm/outer-repeat-comparison-v1
                         :status :not-reached})
                    :effective-run-identity
                    (some-> (:effective-run-comparison/state raw-opts) deref :identity)
                    :effective-run-comparison
                    (or (some-> (:effective-run-comparison/state raw-opts) deref)
                        {:schema :wm/effective-run-comparison-v1 :status :not-reached})
                    :answer-delivery answer-delivery
                    :world-at-selection world-at-selection
                    ;; PC-R2' (b1), O1: what the want selection produced,
                    ;; retained before validation, so a click that fails
                    ;; between selection and construction still names it
                    :want-selection (want-selection-record
                                     (get-in result [:checkpoints :selection :judgment]))
                    ;; R16: the pattern thetas of the want entry's patterns,
                    ;; recorded only; never read by the selection
                    :want-entry-thetas (or (some-> (:want-entry-thetas/state raw-opts) deref)
                                           {:thetas {:status :absent :reason :no-want-entry}
                                            :source :want-entry-patterns})
                    :q6 {:predecessor (:q6/predecessor raw-opts)
                         :terminal q6-terminal}
                    :valence-carry valence-carry
                    :route route
                    :failure (run-record-failure
                              result
                              #(write-refusal-cause-overflow! dir run-id %))
                    :refusal/disposition
                    (or (get-in result [:data :refusal/disposition])
                        {:disposition :not-applicable})
                    :repair/discharge (:repair/discharge result)
                    :repair/publication (:repair/publication result)
                    :d-task-enactment (:d-task-enactment result)
                    :route-attestation-ref (:route-attestation-ref result)
                    :run-ending-classification run-ending-classification
                    :job-liveness (vec (some-> (:job-liveness/state raw-opts) deref))
                    ;; WM-PHASE-SWALLOW-I: the preference refresh's outcome
                     :refresh (or (some-> (:preference-refresh/state raw-opts) deref)
                                 {:absent :refresh-not-reached})}
                     outer-task-selection
                     (assoc :outer-task-selection outer-task-selection)
                     ;; F2a: service preflight observed unavailable dedicated
                     ;; self-heal machinery on an ordinary route. Retain only
                     ;; the caller's typed observation; no observation is not
                     ;; a successful or exhausted self-heal state.
                     (:meta-self-heal-readiness raw-opts)
                     (assoc :meta-self-heal/readiness
                            (:meta-self-heal-readiness raw-opts))
                     ;; Controlled integrated SUT certificates are already
                     ;; validated before this production-owned persistence
                     ;; boundary. Retain the exact carrier; never reconstruct
                     ;; seven independent certificates from the record.
                     (:controlled-sut result)
                     (assoc :controlled-sut (:controlled-sut result))
                     (or (:selection-record raw-opts)
                         (some-> (:selection-record/state raw-opts) deref))
                     (assoc :selection-record
                            (or (:selection-record
                                 (selected-target-reading/current-options raw-opts))
                                (some-> (:selection-record/state raw-opts) deref)))
                     (contains? raw-opts :outer/selection)
                     (assoc :outer/selection (:outer/selection (selected-target-reading/current-options raw-opts)))
                     (:factorized-preference
                      (selected-target-reading/current-options raw-opts))
                     (assoc :factorized-preference
                            (:factorized-preference
                             (selected-target-reading/current-options raw-opts)))
                     (get-in result [:checkpoints :selection :judgment :open-stop-lines])
                     (assoc :open-stop-lines
                            (get-in result [:checkpoints :selection :judgment :open-stop-lines]))
                     (get-in result [:checkpoints :selection :judgment :repair-lifecycle-census])
                     (assoc :repair-lifecycle-census
                            (get-in result [:checkpoints :selection :judgment
                                    :repair-lifecycle-census]))
                     (:execution-cohort raw-opts)
                     (assoc :execution-cohort
                            (merge (select-keys (:execution-cohort raw-opts)
                                                [:cohort-id :sha256])
                                   (cohort/lineage-history (:execution-cohort raw-opts))))
                     (= :history-identity-unavailable (get-in result [:data :failure-kind]))
                     (assoc :history-admission-refusal (get-in result [:data :error-data]))
                     (:execution-identity result)
                     (assoc :runner-execution/identity
                            (:execution-identity result)
                            :runner-execution/provenance
                            (:execution-provenance result))
                     pin-identity (assoc :run4/task-pin pin-identity)
                     (= :historical-verification-awaiting-validation (:outcome result))
                     (assoc :runner-attempt/id (:attempt-id result)
                            :run4/requested-pin (:run4/requested-pin raw-opts)
                            :run4/controller-attempt-id
                            (:run4/controller-attempt-id raw-opts)
                            :run4/enacted-action
                            (get-in result [:checkpoints :selection :judgment
                                            :selected-action])
                            :historical-verification
                            (get-in result [:data :repair-obligation]))
                     environment-attestation
                     (assoc :run4/effective-environment-attestation
                            environment-attestation)
                     terminal-context
                     (assoc :terminal terminal-context)
                     ;; PROOF-2b ⟨0⟩0: exactly one terminal receipt per
                     ;; record — an :action-receipt for a selected click, a
                     ;; :failure for an abstention, refusal, or exception.
                     ;; The outcome is the close's own, threaded in here;
                     ;; terminal-receipt reads only what the record holds
                     ;; and throws on a record that is both or neither.
                     grounded-commit
                     (assoc :grounded-commit grounded-commit)
                     true
                     (terminal-receipt/attach (:outcome result)))
            enactment-record (full-loop-enactment/publish!
                              {:record-dir (:full-loop-enactment-record-dir raw-opts)
                               :publish-fn (:full-loop-enactment-publish-fn raw-opts)}
                              record)
            record (assoc record :enactment-record enactment-record)
            satisfaction (policy-satisfaction/retain!
                          (:policy-satisfaction-root raw-opts)
                          {:run-record record
                           :construction (get-in result [:checkpoints :construction :judgment])
                           :selection-judgment (get-in result [:checkpoints :selection :judgment])
                           :mission-source-sha256
                           (get-in result [:checkpoints :construction :judgment
                                           :mission-source-sha256])})
            record (cond-> record satisfaction (assoc :policy-satisfaction satisfaction))
            written (run-record-io/write-run-record-stream! dir run-id record)]
        (outer-refusal-index/append-run-record! dir written record)
        (class-history-index/append-run-record! dir written record)
        ;; this run's close in the Q6 run stream, beside the record it names
        (previous-run/close! dir q6-terminal written nil)
        (let [stamp-root (io/file (.getParentFile dir) "wm-write-stamps")
              stamp {:root stamp-root
                     :click-id (:click-id raw-opts)
                     :run-id run-id
                     :writer "full-loop-runner/persist-run-record!"}]
          (doseq [path [written
                        (io/file dir outer-refusal-history/index-name)
                        (io/file dir class-history-index/index-name)
                        (io/file dir previous-run/stream-name)]]
            (write-stamp/record! (assoc stamp :path path))))
        {:run-record-status :present
         :run-record written})
      ;; terminal-fallback-route is total for wrapper results. Retain the guard
      ;; as a fail-closed invariant rather than silently publishing no record.
      (throw (ex-info "Terminal result has no recordable route"
                      {:failure-kind :terminal-route-missing
                       :outcome (:outcome result)})))))

(defn- git [repo & args]
  (apply shell/sh "git" "-C" repo args))

(defn- repo-state [repo]
  (let [sha (git repo "rev-parse" "HEAD")
        dirty (git repo "status" "--porcelain" "--untracked-files=no")]
    {:repo repo
     :git-sha (when (zero? (:exit sha)) (str/trim (:out sha)))
     :git-dirty? (if (zero? (:exit dirty))
                   (not (str/blank? (:out dirty)))
                   :unknown)}))

(defn- git-repo-for-path [path]
  (when-not (str/blank? (str path))
    (let [file (io/file path)
          directory (cond
                      (.isDirectory file) file
                      (.exists file) (.getParentFile file)
                      :else (.getParentFile file))
          result (when directory
                   (git (.getAbsolutePath directory)
                        "rev-parse" "--show-toplevel"))]
      (when (and result (zero? (:exit result)))
        (str/trim (:out result))))))

(defn- action-paths [action]
  (let [repaired-action (get-in action [:repair-obligation :selected-entry :action])]
    (remove nil?
            [(:mission-path action) (:pattern-path action)
             (:mission-path repaired-action) (:pattern-path repaired-action)])))

(declare observe-repo-head)

(defn- repository-plan-digest [plan]
  (cause-scope/stable-digest (dissoc plan :digest)))

(defn repository-plan-valid?
  "True when PLAN's retained digest binds every required/allowed member and
  observed base head. Deferred author completion uses this before trusting the
  carrier; changing or dropping any member therefore cannot preserve identity."
  [plan]
  (and (= :wm/repository-plan-v1 (:schema plan))
       (vector? (:required plan))
       (vector? (:allowed plan))
       (string? (:digest plan))
       (= (:digest plan) (repository-plan-digest plan))))

(defn repository-plan
  "Observe and seal the repository plan at author dispatch.

  Required repositories come from selected executable want locators and the
  action paths already used by target-repository. Allowed repositories are the
  canonical workspace repositories retained by code-state. An unresolved
  locator/path remains typed evidence in :required rather than aborting the
  dispatch. This packet only retains the plan; the singular artifact gate is
  deliberately unchanged."
  [opts code-state entry locators]
  (let [serving-repository
        (fn [repo]
          (let [sibling (io/file data-paths/production-code-root
                                 (.getName (io/file repo)))]
            (if (and (.isDirectory sibling)
                     (.isDirectory (io/file sibling ".git")))
              (.getCanonicalPath sibling)
              repo)))
        known (->> (:repo-heads code-state) keys (filter string?)
                   (map serving-repository) distinct sort vec)
        by-name (group-by #(-> % io/file .getName) known)
        resolve-locator-repo
        (fn [repo]
          (cond
            (some #{repo} known) repo
            (= 1 (count (get by-name (str repo)))) (first (get by-name (str repo)))
            :else nil))
        repo-for-path (or (:repo-for-path-fn opts) git-repo-for-path)
        locator-reasons
        (for [[want locator] (sort-by (comp pr-str key) locators)
              :let [cls (or (:class locator) (:check locator))]
              :when (contains? #{:C3 :C4} cls)]
          (let [repo (resolve-locator-repo (:repo locator))
                reason {:kind :want-locator :want want
                        :locator (select-keys locator [:class :check :repo :path])}]
            (if repo {:repo repo :reason reason}
                {:unresolved {:kind :repository :value (:repo locator)}
                 :reason reason})))
        path-reasons
        (for [path (action-paths (:action entry))]
          (let [repo (repo-for-path path)
                reason {:kind :action-path :path path}]
            (if repo {:repo repo :reason reason}
                {:unresolved {:kind :path :value path} :reason reason})))
        requirements (concat locator-reasons path-reasons)
        resolved (->> requirements
                      (filter :repo)
                      (group-by :repo)
                      (map (fn [[repo rows]]
                             {:repo repo :reasons (mapv :reason rows)}))
                      (sort-by :repo)
                      vec)
        unresolved (->> requirements
                        (filter :unresolved)
                        (mapv (fn [{:keys [unresolved reason]}]
                                {:unresolved unresolved :reasons [reason]})))
        allowed (mapv (fn [repo]
                        (let [observation (observe-repo-head opts repo)]
                          ;; No observation time: the digest binds which
                          ;; repositories and heads, so the same heads give
                          ;; the same plan.
                          {:repo repo
                           :base-head (:head observation)}))
                      known)
        plan {:schema :wm/repository-plan-v1
              :required (into resolved unresolved)
              :allowed allowed}]
    (assoc plan :digest (repository-plan-digest plan))))

(defn- machine-repair-repository [entry]
  (let [action (:action entry)
        obligation (:repair-obligation action)]
    (when (and (= :repair-machine-failure (:type action))
               (= :machine-failure (:repair/class obligation)))
      (or (:machine-repo obligation)
          (get-in obligation [:backtrace :code-state :repo])))))

(defn- target-repository [opts entry mission code-state]
  (or (when-let [f (:target-repo-fn opts)] (f entry mission code-state))
      ;; A machine repair belongs to the repository containing the failed
      ;; machine, not necessarily the repository named by the action that
      ;; happened to expose the fault.  The latter remains useful context in
      ;; action-paths, but letting it win caused attempt-021 to inspect futon5a
      ;; for a repair committed to the War Machine in futon2.
      (machine-repair-repository entry)
      (some git-repo-for-path
            (concat (action-paths (:action entry)) [(:path mission)]))
      (:repo code-state)))

(defn- observe-repo-head [opts repo] (task-execution/observe-repo-head opts repo))
(defn fresh-artifact-binding [opts repo before job]
  (task-execution/fresh-artifact-binding opts repo before job))

(defn- primary-repos []
  (->> (or (.listFiles (io/file (data-paths/local-path "/home/joe/code"))) [])
       (filter #(.isDirectory %))
       (filter #(re-matches #"futon[^/]*" (.getName %)))
       (filter #(or (.exists (io/file % ".git"))
                    (.isFile (io/file % ".git"))))
       (mapv #(.getAbsolutePath %))))

(defn production-harm-world
  "Real-world ports used only to verify a typed REFUSE-HARM claim."
  []
  {:path-exists? #(let [file (io/file (str %))]
                    (or (.isFile file) (.exists file)))
   :production-data-roots
   (constantly [(data-paths/path)
                (data-paths/code-path "futon3c" "data")
                (data-paths/repo-path "evidence")])
   :default-branch
   (fn [repo remote]
     (let [result (git repo "symbolic-ref"
                       (str "refs/remotes/" remote "/HEAD"))
           prefix (str "refs/remotes/" remote "/")
           ref (str/trim (:out result))]
       (when (and (zero? (:exit result)) (str/starts-with? ref prefix))
         (str "refs/heads/" (subs ref (count prefix))))))
   :joe-identities
   (fn []
     (into #{"joe" "@joe"}
           (keep (fn [repo]
                   (let [result (git repo "config" "--get" "user.name")]
                     (when (zero? (:exit result))
                       (not-empty (str/trim (:out result)))))))
           (primary-repos)))
   :local-destination?
   ;; A URL (other than file:) or an scp-style host:path leaves this host;
   ;; any filesystem path, absolute or relative, stays on it.  Resolving a
   ;; URL as a file would put "https:/..." under the working directory and
   ;; call it local.
   (fn [destination]
     (let [d (str/trim (str destination))]
       (not (or (and (re-find #"^[A-Za-z][A-Za-z0-9+.-]*://" d)
                     (not (re-find #"(?i)^file://" d)))
                (re-find #"^[^/\s@]+@[^/\s:]+:" d)))))})

(defn- stack-code-state []
  (let [states (mapv repo-state (primary-repos))
        f2-root (data-paths/local-path "/home/joe/code/futon2")
        f2 (first (filter #(= f2-root (:repo %)) states))]
    (assoc f2 :repo-heads (into {} (map (juxt :repo :git-sha) states)))))

(defn agent-roster
  "Read the Agency roster. Public because the production composition root
  uses the same observation to refuse a selected-target reading contact."
  [agency-base]
  (let [r (http/get (str agency-base "/api/alpha/agents")
                    {:timeout 10000 :throw false})]
    (when-not (= 200 (:status r))
      (throw (ex-info "Agency roster unavailable"
                      {:outcome :agent-unavailable :status (:status r)})))
    (:agents (json/parse-string (:body r) true))))

(defn- agent-record [roster agent]
  (or (get roster (keyword agent)) (get roster agent)))

(defn- available? [roster agent]
  (let [a (agent-record roster agent)]
    (and a (true? (:invoke-ready? a)) (= "idle" (name (:status a))))))

(defn- restored? [roster agent]
  (some-> (agent-record roster agent) :status name (= "restored")))

(defn- agent-failure-detail [roster agent]
  (let [status (some-> (agent-record roster agent) :status name)]
    (cond
      (= "restored" status) :restored-unwoken
      (= "invoking" status) :busy
      :else :unreachable)))

(defn wake-agent!
  "Send one bounded readiness whistle to an invoke-ready restored agent."
  [opts agent]
  (let [r (http/post (str (:agency-base opts) "/api/alpha/whistle")
                     {:headers {"Content-Type" "application/json"}
                      :body (json/generate-string
                             {:agent-id agent
                              :caller "wm-full-loop"
                              :prompt "ping: readiness wake check - reply ok"
                              :timeout-ms readiness-wake-timeout-ms})
                      :timeout readiness-wake-timeout-ms
                      :throw false})]
    (when (<= 200 (:status r) 299)
      (try (json/parse-string (:body r) true)
           (catch Throwable _ {:ok true :raw (:body r)})))))

(defn- wake-restored-agent!
  "Wake `agent` only when its observed status is restored, then re-read roster.

  A whistle invokes the seat, so the first refreshed roster can read the
  runner's own ping as :busy. While the seat stays invoking, re-poll the
  roster a bounded number of times before declaring :no-reply; a seat that
  is restored or unreachable after the whistle is judged immediately."
  [opts roster agent]
  (if-not (restored? roster agent)
    {:roster roster
     :readiness/wake-attempted false
     :readiness/wake-result :not-needed}
    (let [wake-receipt (try
                         ((or (:wake-agent-fn opts) wake-agent!) opts agent)
                         (catch Throwable e
                           {:status :wake-threw
                            :error-class (.getName (class e))
                            :error (.getMessage e)}))
          sleep-fn (or (:readiness-wake-sleep-fn opts) #(Thread/sleep %))
            refresh (fn [fallback]
                      (try
                        ((or (:roster-fn opts) agent-roster) (:agency-base opts))
                        (catch Throwable _ fallback)))
            settle (fn settle [roster' attempts]
                     (if (available? roster' agent)
                       {:roster roster'
                        :readiness/wake-attempted true
                        :readiness/wake-result :woken
                        :readiness/wake-receipt wake-receipt}
                       (if (and (pos? attempts)
                                (= "invoking"
                                   (some-> (agent-record roster' agent)
                                           :status name)))
                         (do
                           (sleep-fn readiness-wake-poll-delay-ms)
                           (settle (refresh roster') (dec attempts)))
                         {:roster roster'
                          :readiness/wake-attempted true
                          :readiness/wake-result :no-reply
                          :readiness/wake-receipt wake-receipt})))]
      (settle (refresh roster) readiness-wake-poll-attempts))))

(defn agent-readiness!
  "Observe one required agent and attempt one wake when it is restored."
  [opts agent]
  (let [roster ((or (:roster-fn opts) agent-roster) (:agency-base opts))]
    (wake-restored-agent! opts roster agent)))

(defn agent-readiness-for-author!
  "Observe AUTHOR and refuse inside the restartable readiness phase when its
  seat is not dispatchable.  Keeping this check beside the roster read lets an
  attached debugger repair or wait, then retry only readiness instead of
  sealing an :agent-unavailable terminal receipt."
  [opts author]
  (let [{:keys [roster] :as result} (agent-readiness! opts author)]
    (when (and author (not (available? roster author)))
      (throw (ex-info "Configured author is unavailable"
                      (merge
                       {:outcome :agent-unavailable
                        :failure-kind :agent-unavailable
                        :failure-stage :agent-readiness
                        :failure-detail (agent-failure-detail roster author)
                        :author author}
                       (select-keys result
                                    [:readiness/wake-attempted
                                     :readiness/wake-result
                                     :readiness/wake-receipt
                                     :readiness/substrate-transient])))))
    result))

(defn- readiness-event [result]
  (select-keys result [:readiness/wake-attempted :readiness/wake-result
                       :readiness/wake-receipt
                       :readiness/substrate-transient]))

(defn readiness
  "Read-only readiness view for the configured author and reviewer roles."
  ([] (readiness {}))
  ([raw-opts]
   (let [{:keys [agency-base author reviewer repair-reviewer] :as opts}
         (config raw-opts)
         roster (agent-roster agency-base)]
     {:configuration (select-keys opts [:agency-base :substrate-url :author :reviewer
                                        :repair-reviewer
                                        :agent-budget-ms
                                        :phase-log :window-days])
      :agents (into {}
                    (for [agent (distinct [author reviewer repair-reviewer])
                          :let [record (or (get roster (keyword agent))
                                           (get roster agent))]]
                      [agent {:available? (available? roster agent)
                              :status (:status record)
                              :invoke-ready? (:invoke-ready? record)
                              :session-id (:session-id record)}]))})))

(defn substrate-preflight!
  "Prove that the configured authoritative semantic entity route is reachable.
  A 404 for a unique sentinel is success; the substrate client returns nil."
  [opts]
  (let [started (System/currentTimeMillis)
        probe-id (str "full-loop/preflight/" (UUID/randomUUID))]
    (try
      (substrate/entity-by-id probe-id
                              (assoc opts :substrate-timeout-ms
                                     (or (:substrate-preflight-timeout-ms opts) 15000)))
      {:url (substrate/configured-url opts)
       :route :entity-by-id
       :latency-ms (- (System/currentTimeMillis) started)}
      (catch Throwable e
        (throw (ex-info "Authoritative substrate preflight failed"
                        {:outcome :substrate-unavailable
                         :url (substrate/configured-url opts)
                         :cause-class (.getName (class e))}
                        e))))))

(defn- substrate-attempt [probe-fn opts]
  (try
    {:value (probe-fn opts)}
    (catch Throwable e {:error e})))

(defn substrate-liveness!
  "Cheap liveness probe against the store's dedicated health port, used only
  to classify a preflight exhaustion — it never rescues one. Returns
  {:alive? bool :latency-ms n} or {:alive? false :error str}."
  [opts]
  (let [url (or (:substrate-health-url opts)
                (System/getenv "FUTON_SUBSTRATE_HEALTH_URL")
                default-substrate-health-url)
        started (System/currentTimeMillis)]
    (try
      (let [r (http/get url {:timeout 2500 :throw false})]
        {:alive? (<= 200 (:status r) 299)
         :status (:status r)
         :latency-ms (- (System/currentTimeMillis) started)})
      (catch Throwable e
        {:alive? false :error (.getMessage e)
         :latency-ms (- (System/currentTimeMillis) started)}))))

(defn- resolve-liveness-fn
  "Real probe only when the preflight itself is real: a stubbed preflight
  means no live substrate is in play, so a real health call would classify
  against the wrong world."
  [opts]
  (or (:substrate-liveness-fn opts)
      (when-not (:substrate-preflight-fn opts) substrate-liveness!)))

(defn substrate-readiness!
  "Run one substrate probe plus exactly two delayed retries before failing.
  Retries escalate the probe timeout (substrate-retry-timeouts-ms) so a
  busy-but-healthy store gets a patient attempt; an explicit
  :substrate-preflight-timeout-ms pins all attempts. On exhaustion the
  thrown ex-data carries :substrate-liveness and :substrate-state
  (:alive-but-slow | :unreachable | :liveness-unknown) so congestion and
  outage stop sharing one label."
  [opts]
  (let [probe-fn (or (:substrate-preflight-fn opts) substrate-preflight!)
        sleep-fn (or (:readiness-sleep-fn opts) #(Thread/sleep %))
        timeout-for (fn [i]
                      (or (:substrate-preflight-timeout-ms opts)
                          (nth substrate-retry-timeouts-ms i
                               (peek substrate-retry-timeouts-ms))))
        attempt (fn [i]
                  (substrate-attempt
                   probe-fn (assoc opts :substrate-preflight-timeout-ms
                                   (timeout-for i))))
        first-attempt (attempt 0)]
    (if-not (:error first-attempt)
      (:value first-attempt)
      (do
        (sleep-fn substrate-retry-delay-ms)
        (let [second-attempt (attempt 1)]
          (if-not (:error second-attempt)
            (assoc (:value second-attempt) :readiness/substrate-transient true)
            (do
              (sleep-fn substrate-retry-delay-ms)
              (let [third-attempt (attempt 2)]
                (if-not (:error third-attempt)
                  (assoc (:value third-attempt) :readiness/substrate-transient true)
                  (let [cause (:error third-attempt)
                        ;; The classifier must never mask the authoritative
                        ;; failure: a throwing liveness fn degrades to
                        ;; :liveness-unknown with the diagnostic retained.
                        liveness (when-let [f (resolve-liveness-fn opts)]
                                   (try (f opts)
                                        (catch Throwable le
                                          {:classifier-error
                                           (str (.getName (class le)) ": "
                                                (.getMessage le))})))
                        state (cond
                                (nil? liveness) :liveness-unknown
                                (:classifier-error liveness) :liveness-unknown
                                (:alive? liveness) :alive-but-slow
                                :else :unreachable)]
                    (throw
                     (ex-info "Authoritative substrate preflight failed after retries"
                              (merge (ex-data cause)
                                     {:outcome :substrate-unavailable
                                      :failure-kind :substrate-unavailable
                                      :failure-stage :substrate-preflight
                                      :failure-detail :transient-exhausted
                                      :substrate-liveness liveness
                                      :substrate-state state})
                              cause))))))))))))

(defn- post-json! [url body]
  (let [r (http/post url {:headers {"Content-Type" "application/json"}
                          :body (json/generate-string body)
                          :timeout 30000 :throw false})
        parsed (try (json/parse-string (:body r) true)
                    (catch Throwable _ {:raw (:body r)}))]
    (cond
      (<= 200 (:status r) 299) parsed

      ;; Agency guarantees this refusal precedes job creation. Preserve it for
      ;; the held phase's operator-driven :retry; never redispatch in HTTP code.
      (and (= 503 (:status r))
           (= "clock-store-busy" (:error parsed))
           (= "clock/store-busy" (:error/code parsed))
           (true? (:dispatch/not-created? parsed))
           (nil? (:job-id parsed)))
      (throw (ex-info "Agency clock store busy; dispatch not created"
                      {:outcome :clock-store-busy
                       :failure-kind :clock/store-busy
                       :error/code :clock/store-busy
                       :dispatch/not-created? true
                       :status (:status r)
                       :retry-after (or (get-in r [:headers "retry-after"])
                                        (get-in r [:headers "Retry-After"]))
                       :response parsed}))

      :else
      (throw (ex-info "Agency dispatch failed"
                      {:outcome :dispatch-failed :status (:status r)
                       :response parsed})))))

(defn ticket-readiness-refresh-step
  "Resolve the readiness port only after run-local dispatch identities exist.
  Explicit config maps remain supported for callers supplying their own ports."
  [opts]
  (let [port (:ticket-readiness-refresh opts)]
    (ticket-readiness/refresh-one! (if (fn? port) (port opts) port))))

(defn dispatch!
  "Bell one ask to the Agency. OPTS may carry :invoke-mode — \"brief\" for
   answer-only work (an interpretation/reading ask is a reply with no tool
   use, and the Agency's work-mode no-execution gate
   futon3c codex-task-no-execution? would fail it); absent means \"work\",
   the enactment default that requires execution evidence."
  [{:keys [agency-base d-task-dispatch-state run-id invoke-mode] :as opts}
   agent caller mission prompt]
  (let [captured (some-> d-task-dispatch-state deref)
        prompt (if (= :captured (:status captured))
                 (str (d-task/prompt-binding (:dispatch captured)) "\n" prompt) prompt)
        wm-run? (and (string? run-id) (not (str/blank? run-id)))
        _ (when (and wm-run?
                     (or (str/blank? (str (:click-id opts)))
                         (nil? (:registered-run/job-ledger opts))))
            (throw (ex-info "WM dispatch lacks its run-local job ledger context"
                            {:failure-kind :wm-job-ledger-unavailable
                             :run-id run-id :click-id (:click-id opts)})))
        response
        (post-json! (str agency-base "/api/alpha/bell")
                    {:agent-id agent :caller caller :mission-id (str mission)
                     :harness (if wm-run?
                                {:kind :war-machine :basis :producer-context
                                 :execution-id run-id :source-ref (:click-id opts)}
                                {:kind :unknown :basis :producer-context
                                 :reason "runner has no usable :run-id"})
                     :type "request" :mode (or invoke-mode "work") :prompt prompt})]
    (when-let [job-id (:job-id response)]
      (when-let [ledger (:registered-run/job-ledger opts)]
        (let [phase-state (some-> (:wm-phase-state opts) deref)]
          (registered-telemetry/register-job!
           ledger {:run-id run-id :click-id (:click-id opts) :job-id job-id
                   :role {:agent agent :caller caller :mission mission}
                   :phase (:phase phase-state)})))
      (println "[wm-cancel] Ctrl-C alone does NOT cancel the Agency job.")
      (println "[wm-cancel] To stop this runner and its Agency job:")
      (println (str "clojure -M:wm-full-loop cancel " job-id
                    " operator-request"))
      (flush))
    (vary-meta response assoc ::job-texts/dispatched-prompt prompt)))

(defn- charge-dispatched-turn!
  "Run one Agency dispatch and charge the ration only when the dispatch was
   actually created. A typed :clock/store-busy refusal proves no job exists
   (Agency refuses before job creation, R34), so a busy attempt must not
   count as a dispatched turn, and a debugger :retry re-running the phase
   thunk charges exactly once for the one job that finally exists. Run
   2026-11-04-880b97dd charged a turn at :reviewer-dispatch for a dispatch
   that was never created and would have charged again on :retry."
  [opts dispatched-turns & args]
  (let [response (apply (or (:dispatch-fn opts) dispatch!) opts args)]
    (swap! dispatched-turns inc)
    response))

(defn cancel-job!
  "Cancel one Agency job through its single-finalizer endpoint. The Agency
   records cancelled/operator-cancelled before interrupting the process tree."
  [{:keys [agency-base]} job-id caller reason]
  (post-json! (str agency-base "/api/alpha/invoke/jobs/" job-id "/cancel")
              (cond-> {:caller caller}
                (not (str/blank? reason)) (assoc :reason reason))))

(def terminal-states #{"done" "failed" "cancelled" "timed-out"})

(defn throw-if-cancelled!
  "Lift Agency's cancellation terminal state into the full-loop vocabulary.
   Other terminal failures remain for their existing failure boundaries."
  [job failure-stage]
  (when (= "cancelled" (:state job))
    (throw (ex-info "Agency job was cancelled"
                    {:outcome :cancelled
                     :failure-kind :operator-cancelled
                     :failure-stage failure-stage
                     :job-id (:job-id job)
                     :terminal-code (:terminal-code job)
                     :terminal-message (:terminal-message job)})))
  job)

(defn job-last-activity-ms
  "Latest trustworthy Agency timestamp for a job, or nil when none parses."
  [job]
  (->> (concat (keep :at (:events job))
               (keep job [:created-at :started-at]))
       (keep (fn [timestamp]
               (try
                 (.toEpochMilli (Instant/parse timestamp))
                 (catch Exception _ nil))))
       (reduce (fn [latest timestamp]
                 (if (or (nil? latest) (> timestamp latest)) timestamp latest))
               nil)))

(defn read-job!
  [{:keys [agency-base]} job-id]
  (let [r (http/get (str agency-base "/api/alpha/invoke/jobs/" job-id)
                    {:timeout 10000 :throw false})]
    (when-not (= 200 (:status r))
      (throw (ex-info "Agency job read failed"
                      {:outcome :dispatch-failed :job-id job-id
                       :status (:status r)})))
    (:job (json/parse-string (:body r) true))))

(declare transport-failure-kind)

(def default-job-read-outage-ms
  "How long poll-job! keeps retrying job-status reads that fail in transport
  before it gives up on Agency. A single read has a 10 s limit; click
  wm-click-625b7a3f (2026-09-29) lost a live author job to one such timeout
  while the job kept running."
  (* 10 60 1000))

(defn- read-job-or-transport-failure
  "The job, or {::transport-failure kind ::exception e} when the read failed
  in transport. Any other failure is thrown unchanged."
  [opts job-id]
  (try
    (read-job! opts job-id)
    (catch Exception e
      (if-let [kind (transport-failure-kind e)]
        {::transport-failure kind ::exception e}
        (throw e)))))

(defn poll-job!
  "Wait for the Agency terminal state. Silence is observable evidence, never
  permission to abandon or replace a live author/reviewer job. A job-status
  read that fails in transport is the same kind of evidence: it is recorded
  and retried until reads have failed continuously for
  :job-read-outage-ms (default `default-job-read-outage-ms`), and only then
  is the last failure thrown."
  [{:keys [poll-ms] :as opts} job-id]
  (let [clock (or (:now-ms-fn opts) #(System/currentTimeMillis))
        pause (or (:poll-sleep-fn opts) #(Thread/sleep %))
        first-poll-ms (clock)
        threshold (or (:agent-silence-ms opts) default-agent-budget-ms)
        outage-limit (or (:job-read-outage-ms opts) default-job-read-outage-ms)]
    (loop [reported-activity nil outage-start nil]
      (let [read (read-job-or-transport-failure opts job-id)
            now (clock)]
        (if-let [kind (::transport-failure read)]
          (let [outage-start (or outage-start now)]
            (when (>= (- now outage-start) outage-limit)
              (throw (::exception read)))
            (when-let [state (:job-liveness/state opts)]
              (swap! state conj {:kind :job-read-transport-failure
                                 :job-id job-id :transport kind
                                 :error-class (.getName (class (::exception read)))
                                 :outage-ms (- now outage-start)
                                 :observed-at (str (Instant/ofEpochMilli now))
                                 :waiting? true}))
            (pause (or poll-ms 2000))
            (recur reported-activity outage-start))
          (let [job read
                activity (or (job-last-activity-ms job) first-poll-ms)
                silent-for (max 0 (- now activity))]
            (report-wm-wait! opts job first-poll-ms)
            (if (contains? terminal-states (:state job))
              (do
                (when-let [ledger (:registered-run/job-ledger opts)]
                  (registered-telemetry/retain-terminal-job! ledger job))
                job)
              (let [stalled? (and (>= silent-for threshold)
                                  (not= activity reported-activity))]
                (when stalled?
                  (let [record {:kind :stalled-job :job-id job-id
                                :job-state (:state job) :silent-for-ms silent-for
                                :observed-at (str (Instant/ofEpochMilli now))
                                :activity-basis (if (job-last-activity-ms job)
                                                  :agency-timestamp :first-poll)
                                :waiting? true}
                        phase (some-> (:wm-phase-state opts) deref)]
                    (when-let [state (:job-liveness/state opts)]
                      (swap! state conj record))
                    ;; The ruling makes this observation non-halting even when the
                    ;; legacy opt-in tripwire halt switch is set.
                    (binding [tripwire/*halt-on-witness?* false]
                      (emit-phase! opts (:context phase)
                                   {:phase (or (:phase phase) :agent-wait)
                                    :transition :liveness :job-liveness record}))))
                (pause (or poll-ms 2000))
                (recur (if stalled? activity reported-activity) nil)))))))))

(defn author-infrastructure-failure?
  "True only for an artifact-free Agency invocation failure. These failures
  happen below the author contract, so the runner may retry them once without
  accepting the failed job as authored work.

  The codes are the invocation LAYER's failure vocabulary, not the author's:
  invoke-error is what futon3c's invoke path emits today (transport/http.clj
  finalize-invoke-job!); invoke-submit-failed is its dispatch-side sibling;
  invoke-exception is the 2026-07-21 attempt-043 spelling this predicate was
  originally written against. That spelling silently rotted: the layer renamed
  its code, the predicate kept matching a string nobody emits, and every
  transient invocation failure became terminal (wm click 2026-09-19-1789780157,
  codex-23 'Exit 1: [No assistant message returned]' 1.3s after dispatch with
  zero execution events, retried by nothing). Codes deliberately NOT here:
  no-execution-evidence is a groundedness gate (retrying it would retry the
  thing the gate refused); generic error/cancelled are not known to be below
  the author contract."
  [job]
  (let [event-code (some->> (:events job)
                            (filter #(= "failed" (:type %)))
                            last
                            :code)
        failure-code (or (:terminal-code job) event-code)
        failure-text (str/lower-case
                      (str (:terminal-message job) " "
                           (str/join " " (keep #(or (:text %) (:message %))
                                                (:events job)))))]
    (and (= "failed" (:state job))
         (nil? (:artifact-ref job))
         (or (contains? #{"invoke-error" "invoke-submit-failed" "invoke-exception"
                          "model-capacity" "provider-overloaded"}
                        failure-code)
             (boolean
              (re-find #"selected model is at capacity|model.*capacity|provider.*overload|temporarily unavailable"
                       failure-text))))))

(def ^:private provider-http-status-re
  "HTTP status as the provider layer spells it in a terminal message or event
  text: `HTTP 429`, `HTTP 500`, `HTTP 529` (observed 2026-11-07)."
  #"(?i)\bHTTP[ /](\d{3})\b")

(def ^:private provider-error-code-re
  #"(?i)\"code\"\s*:\s*\"?([A-Za-z0-9_-]+)")

(def ^:private provider-timeout-re
  #"(?i)HttpTimeoutException|request timed out")

(def ^:private provider-usage-re
  #"(?i)usage limit|rate limit")

(def ^:private provider-overload-re
  ;; Same vocabulary author-infrastructure-failure? recognises, so the two
  ;; never disagree about what `capacity' means.
  #"(?i)selected model is at capacity|model[^\n]{0,40}capacity|provider[^\n]{0,40}overload|temporarily unavailable")

(def ^:private provider-network-error-re
  #"(?i)internal network failure|network failure|connection (?:reset|refused|closed)")

(defn- failure-text
  "The provider-facing text of a job-like map: the terminal message plus every
  event's text/message, lowercased only where a rule asks for it (the status
  and code regexes are case-insensitive themselves, so the raw text is
  returned and evidence quotes it exactly)."
  [job]
  (str (:terminal-message job) " "
       (str/join " " (keep #(or (:text %) (:message %)) (:events job)))))

(defn provider-failure-class
  "PROVIDER-FAIL-3: classify a failed seat contact's provider signal. Takes a
  job-like map {:state :terminal-code :terminal-message :events} (the answer
  fn's response carries the terminal fields since PROVIDER-FAIL-3; a full job
  envelope also works) and returns

    {:class <kw>
     :http-status <int, when a `HTTP nnn' appears in the text>
     :provider-code <string, when a JSON error code appears in the text>
     :evidence <the exact substring the class was read from>}

  Classes, in decision order (first match wins):
    :timeout                HttpTimeoutException / `request timed out' (seen
                            on kimi jobs 2026-11-07). Deliberately its OWN
                            class, not :provider-error: a timeout is the one
                            failure where the provider never answered at all,
                            so quoting it as `the provider answered with a
                            server error' would misstate what happened -- and
                            PROVIDER-FAIL-4's retry decision may want to treat
                            it separately.
    :usage-limit            HTTP 429, error code 1308, or `usage/rate limit'
                            text. Quota, not health: retrying into it changes
                            nothing until the window resets.
    :model-overloaded       HTTP 529, the model-capacity/provider-overloaded
                            codes, or the capacity/overload text
                            author-infrastructure-failure? already recognises.
    :provider-error         HTTP 5xx (other than 529), the invoke-* transport
                            codes, or network-failure text: the provider
                            answered with a server error or the network failed.
    :not-a-provider-failure state done, or a failure with no provider signal
                            (cancelled, not-contacted, a bare nil answer).
                            Never guessed from nothing.

  String matching is on the raw text, so an unparseable JSON body still
  classifies: `HTTP 429' inside a malformed envelope is still :usage-limit."
  [job]
  (let [text (failure-text job)
        http-status (some-> (re-find provider-http-status-re text)
                            second (Integer/parseInt))
        provider-code (some-> (re-find provider-error-code-re text) second)
        timeout-m (re-find provider-timeout-re text)]
    (cond
      (= "done" (some-> (:state job) name))
      {:class :not-a-provider-failure}

      timeout-m
      (cond-> {:class :timeout}
        http-status (assoc :http-status http-status)
        (:terminal-code job) (assoc :provider-code (:terminal-code job))
        :always (assoc :evidence timeout-m))

      (or (= 429 http-status)
          (= "1308" provider-code)
          (re-find provider-usage-re text))
      (cond-> {:class :usage-limit}
        http-status (assoc :http-status http-status)
        provider-code (assoc :provider-code provider-code)
        :always (assoc :evidence (or (some-> (re-find provider-http-status-re text) first)
                                     (re-find provider-usage-re text)
                                     (when provider-code
                                       (str "\"code\":\"" provider-code "\"")))))

      (or (= 529 http-status)
          (contains? #{"model-capacity" "provider-overloaded"} (:terminal-code job))
          (contains? #{"model-capacity" "provider-overloaded"} provider-code)
          (re-find provider-overload-re text))
      (cond-> {:class :model-overloaded}
        http-status (assoc :http-status http-status)
        provider-code (assoc :provider-code provider-code)
        :always (assoc :evidence (or (re-find provider-overload-re text)
                                     (some-> (re-find provider-http-status-re text) first))))

      (or (and http-status (<= 500 http-status 599))
          (contains? #{"invoke-error" "invoke-submit-failed" "invoke-exception"}
                     (:terminal-code job))
          (re-find provider-network-error-re text))
      (cond-> {:class :provider-error}
        http-status (assoc :http-status http-status)
        provider-code (assoc :provider-code provider-code)
        :always (assoc :evidence (or (re-find provider-network-error-re text)
                                     (some-> (re-find provider-http-status-re text) first))))

      :else
      {:class :not-a-provider-failure})))

(defn handoff-wait-terminal-condition
  "Project a failed Agency handoff value into its existing terminal failure.

  This projector is called only while the debugger is attached.  Successful
  deliveries and completed refusals both have state `done`; they remain
  ordinary returned values.  Detached runs do not evaluate the projector and
  retain the downstream classification path unchanged."
  [phase job]
  (let [failure-stage (case phase
                        (:author-wait :author-retry-wait) :author-wait
                        (:reviewer-wait :reviewer-retry-wait) :reviewer-wait
                        phase)
        failed? (or (not (map? job))
                    (nil? (:state job))
                    (contains? #{"failed" "cancelled" "timed-out"}
                               (:state job))
                    (:failure-kind job))]
    (when failed?
      (let [kind (cond
                   (= "cancelled" (:state job)) :operator-cancelled
                   (keyword? (:failure-kind job)) (:failure-kind job)
                   :else :untyped-failure)]
        (ex-info "Agency handoff did not produce a completed delivery"
                 {:outcome (if (= kind :operator-cancelled)
                             :cancelled :build-failed)
                  :failure-kind kind
                  :failure-stage failure-stage
                  :job-id (:job-id job)
                  :terminal-code (:terminal-code job)
                  :terminal-message (:terminal-message job)
                  :handoff job})))))

(defn author-wait-terminal-condition
  "The first author wait's debugger condition. An invocation failure that the
  runner retries itself (`author-infrastructure-failure?` with a positive
  `:author-infrastructure-retries`) is left to that retry; the retry wait stops
  if the retry fails too. A debugger stop here would pre-empt the automatic
  retry and hold the run for an operator."
  [opts job]
  (when-not (and (pos? (:author-infrastructure-retries opts 0))
                 (author-infrastructure-failure? job))
    (handoff-wait-terminal-condition :author-wait job)))

(defn reviewer-wait-terminal-condition
  "The first reviewer wait's debugger condition. The runner always retries an
  invocation failure here once, so only other failures stop."
  [job]
  (when-not (author-infrastructure-failure? job)
    (handoff-wait-terminal-condition :reviewer-wait job)))

(defn- handoff-wait-condition-with-kind [phase failure-kind job]
  (when-let [condition (handoff-wait-terminal-condition phase job)]
    (ex-info (ex-message condition)
             (assoc (ex-data condition) :failure-kind failure-kind)
             condition)))

(defn author-response-correction-wait-terminal-condition [job]
  (handoff-wait-condition-with-kind
   :author-response-correction-wait :author-response-correction-refused job))

(defn unmeasured-claim-correction-wait-terminal-condition [job]
  (handoff-wait-condition-with-kind
   :unmeasured-claim-correction-wait :unmeasured-claim-correction-refused job))

(defn review-evidence-correction-wait-terminal-condition [job]
  (if (= "cancelled" (:state job))
    (handoff-wait-terminal-condition :review-evidence-correction-wait job)
    (handoff-wait-condition-with-kind
     :review-evidence-correction-wait :review-evidence-correction-refused job)))

(defn revision-wait-terminal-condition [job]
  (handoff-wait-terminal-condition :revision-wait job))

(defn re-review-wait-terminal-condition
  "Leave invocation failures to the existing automatic re-review retry."
  [job]
  (when-not (author-infrastructure-failure? job)
    (handoff-wait-terminal-condition :re-review-wait job)))

(defn re-review-retry-wait-terminal-condition [job]
  (handoff-wait-terminal-condition :re-review-wait job))

(defn claim-reviewer-wait-terminal-condition [expected-job-id job]
  (if (and (= "done" (:state job))
           (= expected-job-id (:job-id job)))
    nil
    (ex-info "Claim reviewer did not complete the dispatched job"
             {:outcome :build-failed
              :failure-kind :review-job-binding-mismatch
              :failure-stage :reviewer-wait
              :review-job job})))

(defn build-cure-wait-terminal-condition [job]
  (handoff-wait-terminal-condition :build-cure-wait job))

(defn build-resolution-terminal-condition [artifact-binding build]
  (cond
    (and artifact-binding (:repo build)
         (not= (:repo build) (:repo artifact-binding)))
    (ex-info "Observed author artifact resolved outside the target repository"
             {:outcome :build-failed
              :failure-kind :artifact-binding-mismatch
              :failure-stage :build-resolution
              :artifact-binding artifact-binding
              :resolved-repository (:repo build)})

    (or (nil? build) (nil? (:repo build)) (not (vector? (:files build))))
    (ex-info "Author completed without a verifiable commit"
             {:outcome :build-failed
              :failure-kind :untyped-failure
              :failure-stage :build-resolution})

    :else nil))

(defn- monotonic-clock
  "One clock for a selection phase's events: wall-clock Instants, nudged a
  nanosecond forward when the wall clock has not advanced, so successive
  events are strictly ordered."
  []
  (let [last (atom nil)]
    (fn []
      (swap! last (fn [prev]
                    (let [t (Instant/now)]
                      (if (and prev (not (.isAfter t prev))) (.plusNanos ^Instant prev 1) t)))))))

(defn- selected-entry
  "The tick's selected entry from a cascade-only decision (SPEC
   flat-removal H4, 2026-09-17). A cascade decision yields the chosen
   candidate with its own scores (there is no ranked-actions join); an
   abstention yields nil — nothing was selected."
  ([judgement] (selected-entry judgement nil))
  ([judgement outer-selection]
  (let [bound-entry (:want-execution/entry judgement)
        decision (:decision judgement)
        direct-task? (= :direct-task-entry (:reason outer-selection))
        enacted-outer? (and outer-selection (not direct-task?))
        outer-pin (when enacted-outer?
                    (outer-select/validate-enactment-pin! outer-selection))
        retain-outer (fn [entry]
                       (cond-> entry
                         enacted-outer?
                         (assoc :outer-enactment outer-pin
                                :outer-enactment-sha (identity/digest outer-pin)
                                :outer-enactment-required? true)))]
    (cond
      bound-entry (retain-outer bound-entry)
      (and (map? decision) (= :abstained (:status decision))) nil
      (and (= :meta-algorithm-selection
              (get-in decision [:selection-law :applied]))
           (= :run-algorithm (get-in decision [:action :type]))
           (string? (get-in decision [:action :target])))
      (retain-outer {:action (:action decision)
       :rank 1
       :G-efe (:controller-score decision)
       :controller-score (:controller-score decision)})
      :else nil))))

(def want-selection-tie-rule
  "How after-selection orders and binds its menu. :order is the menu's order
   (want-reading-policies/sort-key): the score's :G ascending, then
   :cascade-id ascending, refused scores last; :cascade-id is display order
   only and never decides which policy is bound. :binds: the unrefused policy
   with the unique minimum :G. Two or more unrefused policies at exactly the
   minimum :G bind nothing: the click abstains under the operating condition
   :want-tie-at-minimum (item 18; want-execution/tie-at-minimum)."
  {:order [[:G :ascending] [:cascade-id :ascending]]
   :refusals :last
   :binds :unique-minimum-G
   :tie-at-minimum :want-tie-at-minimum
   :source 'futon2.aif.want-reading-policies/sort-key})

(def want-uniform-habit
  "The habit source want-selection-precision records when no row of a want
  menu supplies a habit: the want model has no habit term, so E = 1.0 on
  every row (a constant E drops out of both beliefs)."
  {:source :uniform :reason :want-model-has-no-habit-term
   :lean "DarkTower.WarMachine.PrecisionFromObservation.uniform_habit_prior"})

(defn- want-f-status
  "The row's own F status. A row that states none is :not-supplied when it
   carries no F and :unstated when it carries a number without saying how it
   was obtained; neither is :computed (b1: never claim F was computed)."
  [p f]
  (or (:f-status p) (get-in p [:score :f-status])
      (if (number? f) :unstated :not-supplied)))

(defn want-selection-precision
  "Compute R20 precision from AFTER-SELECTION's exact scored menu. The menu is
  named in the record (:policy-ids in menu order and their digest) whether or
  not beta is computed. Missing iterate-precision inputs are recorded as a
  typed absence, never replaced with neutral values: E or G not a number, or
  an F that selection-posterior would not admit for its stated status (a
  :computed F must be a finite number; :zero-support and :not-applicable
  carry none).

  The habit E. The want model has no habit term, so when NO row supplies a
  habit (:habit, :e or [:score :E]) every row takes E = 1.0, recorded as
  (:habit beta) = want-uniform-habit. That is the want model's own E, not a
  neutral value standing in for a missing input: a constant E drops out of
  both the prior and the posterior over policies
  (PrecisionFromObservation.uniform_habit_prior and uniform_habit_posterior),
  as in Parr 2022 B.13 (no E) and Da Costa 2020 eq. 10, Q(pi) = sigma(-G(pi)).
  When EVERY row supplies one, those values are used ({:source :supplied}).
  A menu where only some rows supply one is not uniform: those without stay
  missing and beta is absent with :missing-e ({:source :partly-supplied})."
  [opts policies]
  (let [supplied (mapv (fn [p] (or (:habit p) (:e p) (get-in p [:score :E])))
                       policies)
        habit-source (cond
                       (every? nil? supplied) want-uniform-habit
                       (every? some? supplied) {:source :supplied}
                       :else {:source :partly-supplied
                              :rows-without-habit
                              (vec (keep (fn [[p e]] (when (nil? e) (:cascade-id p)))
                                         (map vector policies supplied)))})
        uniform? (= :uniform (:source habit-source))
        rows (mapv (fn [p e]
                     (let [f (or (:f p) (get-in p [:score :F]))]
                       {:id (:cascade-id p)
                        :habit (if uniform? 1.0 e)
                        :g (or (:g p) (get-in p [:score :G]))
                        :f f
                        :f-status (want-f-status p f)}))
                   policies supplied)
        menu {:policy-ids (mapv :id rows)
              :menu-sha256 (identity/sha256
                            (identity/printed false [:wm/want-beta-menu-v1
                                                     (identity/canonical (mapv :id rows))]))}
        ;; the admission rule of cascade-selection/selection-posterior
        ;; (cascade_selection.clj :invalid-free-energy): :computed needs a
        ;; finite number; :zero-support (F = +inf, the policy gets no mass)
        ;; and :not-applicable (certified zero history, no F term) carry no
        ;; F. Any other status, or a value that disagrees with its status,
        ;; is :missing-f here rather than a refusal inside iterate-precision.
        f-ok? (fn [{:keys [f f-status]}]
                (case f-status
                  :computed (and (number? f) (Double/isFinite (double f)))
                  (:zero-support :not-applicable) (nil? f)
                  false))
        missing (vec (keep (fn [[reason bad?]]
                             (when (some bad? rows) reason))
                           [[:missing-e #(not (number? (:habit %)))]
                            [:missing-g #(not (number? (:g %)))]
                            [:missing-f #(not (f-ok? %))]]))]
    (if (seq missing)
      {:beta {:status :absent :reason (first missing) :missing missing
              :menu menu
              :habit habit-source
              :f-statuses (frequencies (map :f-status rows))}
       :selection-order want-selection-tie-rule}
      (let [prior (affective-level/carried-valence-prior
                   (or (:q6/predecessor opts) previous-run/*predecessor*))]
        (if (= :absent (:status prior))
          ;; A tampered, foreign, old-schema or otherwise unreadable
          ;; predecessor is a typed refusal at the want-step precision, never
          ;; an arithmetic error downstream and never a default prior.
          {:beta (merge {:menu menu :habit habit-source} prior)
           :selection-order want-selection-tie-rule}
          (let [makeup (or (:r20/makeup opts)
                           (outer-state/load-makeup
                            (or (:outer/makeup-path opts) outer-state/default-makeup-path)))
                iteration (cascade-selection/iterate-precision
                           (:beta-prior prior) (:precision-iterations makeup) rows)
                carry (reading-precision/seal
                       (merge iteration (:reading-precision/identity opts)
                              {:schema :wm/r20-reading-precision-v1
                               :status :computed
                               :authority :r20-beta-from-valence
                               :q (:q prior) :level :hesp-level
                               :source (:source prior)
                               :makeup-sha256 (:makeup/sha256 makeup)
                               :menu menu}))]
            {:reading-precision-carry carry
             :beta {:value (:beta-posterior carry)
                    :status :r20-computed
                    :menu menu
                    :habit habit-source}
             :selection-order want-selection-tie-rule}))))))

(defn produce-want-planning-trial!
  "Produce the canonical click's explicit fitted-cascade trial from the exact
  scored want menu and canonical entries returned by after-selection.

  No candidate identity or AIF quantity is reconstructed from the selected
  entry alone.  Every scored policy must join one canonical entry; missing
  task evidence, precision, F admission or identity refuses before cascade
  execution."
  [run-id task-trial policies planning-entries precision]
  (when-not (= :task-selection (:role task-trial))
    (throw (ex-info "Planning trial requires the canonical task trial"
                    {:kind :wm-planning-trial/task-trial-absent
                     :task-trial task-trial})))
  (let [entry-by-id (into {} (map (juxt :policy-id identity)) planning-entries)
        candidate (fn [policy]
                    (let [entry (get entry-by-id (:cascade-id policy))
                          digest (get-in entry [:canonical-cascade :digest])
                          f (or (:f policy) (get-in policy [:score :F]))]
                      (when-not (and entry (string? digest) (seq digest))
                        (throw (ex-info "Planning candidate has no canonical identity"
                                        {:kind :wm-planning-trial/candidate-identity-absent
                                         :cascade-id (:cascade-id policy)})))
                      {:id digest
                       :habit 1.0
                       :f f
                       :f-status (or (:f-status policy)
                                     (get-in policy [:score :f-status])
                                     :not-supplied)
                       :g (get-in policy [:score :G])}))
        scored (vec (remove #(contains? (:score %) :refusal) policies))
        candidates (mapv candidate scored)
        counts (into {} (map (juxt :id (constantly 1.0))) candidates)
        receipt (wm-layer-trial/produce
                 {:role :cascade-construction
                  :trial-id run-id
                  :roster-pin (str "sha256:" (identity/digest (mapv :id candidates)))
                  :candidates candidates
                  :beta (get-in precision [:beta :value])
                  :counts counts
                  :witness {:source-pin (str "sha256:" (identity/digest task-trial))
                            :task-trial-id (:trial-id task-trial)
                            :selected-task (:selected task-trial)}})
        selected-entry (first planning-entries)
        selected-digest (get-in selected-entry [:canonical-cascade :digest])]
    (when-not (= selected-digest (:selected receipt))
      (throw (ex-info "Explicit planning trial disagrees with constructed entry"
                      {:kind :wm-planning-trial/selected-entry-mismatch
                       :trial-selected (:selected receipt)
                       :entry-selected selected-digest})))
    receipt))

(defn task-trial-for-planning
  "Read the already-minted task trial across the selection/runner boundary."
  [opts selection]
  (or (:wm/task-selection-trial selection)
      (:wm/task-selection-trial opts)))

(defn validate-want-score!
  [opts entry]
  (let [scored (want-acceptance/score (:action entry) (or (:test-history opts) {}))
        recorded (:controller-score entry)]
    (when-not (= recorded (:G scored))
      (throw (ex-info "Want execution score differs from Lean port"
                      {:failure-kind :want-execution/score-not-lean-port
                       :recorded recorded :scored (:G scored)
                       :score-law (:score-law entry)})))
    ;; the precedence is the producer's (want-cascade-scoring/candidate over
    ;; the scored nodes and history), not one built here; an action whose
    ;; precedence was changed after scoring is refused. The canonical digest
    ;; does not cover the precedence, so this check is what holds it.
    (let [action (:action entry)
          produced (want-reading-policies/precedence
                    {:id (:id action) :nodes (:nodes action)}
                    (:target action) (or (:test-history opts) {}))]
      (when-not (= produced (:precedence action))
        (throw (ex-info "Want execution precedence differs from its producer"
                        {:failure-kind :want-execution/precedence-not-scored
                         :cascade-id (:id action)
                         :recorded (:precedence action) :produced produced}))))
    entry))

(defn validate-want-execution!
  [entry execution]
  ;; execute-selected-cascade! names the cascade it ran in
  ;; :selected-cascade-digest; its :cascade-digest is the COMPILED record's
  ;; digest on the open (held) branch and on the routing-error branch. Read
  ;; :cascade-digest only from an execution that does not say which cascade
  ;; it ran (a resume handler's own result, an older carrier).
  (let [canonical (get-in entry [:canonical-cascade :digest])
        executed (if (contains? execution :selected-cascade-digest)
                   (:selected-cascade-digest execution)
                   (:cascade-digest execution))]
    (when-not (= canonical executed)
      (throw (ex-info "Executed cascade differs from bound canonical cascade"
                      {:failure-kind :want-execution/executed-not-canonical
                       :canonical canonical :executed executed})))
    execution))

(def want-operating-conditions
  "Want-path refusals that are ordinary operating conditions, not defects:
  the operator commits or waits, and the next click goes ahead. They close
  the click :abstained, so meta-terminal-injury/classify reads them as
  :ordinary-selection-abstention and no injury or repair opens. Every other
  want refusal (a missing root, seat or contact, a bad test record, a run
  or digest mismatch, an incomplete proposal, an authoring failure) keeps
  its :want-execution/<kind> failure kind and stays an injury: it needs a
  repair before the next click can do better (PC-R2' (b1), claude-27's
  question 1).

  :duplicate-want-row-text (item 21) is returned by after-selection when two
  open rows of the mission share one row-id: the operator edits the mission
  and the next click goes ahead.

  :trial-store-unavailable (item 7 step 2b-ii) is a pattern-trial store read
  that failed because the store was busy, slow or answered an error status;
  it clears when the store answers again. A read whose answer was wrong
  (:trial-store-invalid) is not here: it stays an injury.

  :want-tie-at-minimum (item 18) is returned by after-selection when two or
  more unrefused policies have exactly the minimum :G: nothing is bound. It
  clears when more is known (a trial that separates them), not by a repair.

  An empty :no-want-served result likewise is an observation, not an injury.
  The first-click path uses its reselection port when present.  A later trial
  epoch cannot rewrite the trial's chosen action, so the empty reading closes
  as an ordinary abstention and becomes evidence for subsequent learning."
  #{:library-tree-dirty :mission-file-uncommitted
    :mission-text-changed-since-selection
    :no-outer-selection :direct-task-has-no-outer-selection
    :duplicate-want-row-text
    :trial-store-unavailable
    :want-tie-at-minimum
    :reading-precision-predecessor-unavailable})

(defn- want-refusal! [kind data]
  (let [failure-kind (keyword "want-execution" (name kind))
        operating-condition?
        (or (contains? want-operating-conditions kind)
            (and (= :no-want-served kind)
                 (empty? (:unserved data))))
        typed (ex-info (str "Want execution input refused: " (name kind))
                       (assoc data :failure-kind failure-kind))]
    (throw (if operating-condition?
             ;; the outer map carries :outcome and no :failure-kind, so
             ;; explicit-failure-kind reads :abstained; the typed refusal
             ;; stays in :want-refusal and as the cause
             (ex-info (str "War Machine abstained: " (ex-message typed))
                      {:outcome :abstained
                       :want-refusal (assoc data :kind failure-kind)}
                      typed)
             typed))))

(defn ensure-readable-valence-predecessor!
  "Refuse before input reads, recruitment, or authoring when Q6 cannot
  supply the prior required by R20. A declared cold start remains valid."
  [opts]
  (let [predecessor (or (:q6/predecessor opts) previous-run/*predecessor*)
        prior (affective-level/carried-valence-prior predecessor)]
    (when (= :absent (:status prior))
      (want-refusal! :reading-precision-predecessor-unavailable
                     {:stage :pre-input
                      :reason (:reason prior)
                      :previous-run/id (:previous-run/id predecessor)}))
    prior))

(defn- library-commit
  "HEAD of the pattern library's repository, or nil when git cannot say.
  Recruitment reads patterns from the working tree, so HEAD names what was
  read only when the tree under LIBRARY-ROOT is clean; uncommitted changes
  there are refused, naming the paths (b0-2 review, finding 1)."
  [library-root]
  (let [root (str library-root)
        {:keys [exit out]} (shell/sh "git" "-C" root "rev-parse" "HEAD")]
    (when (zero? exit)
      (let [status (shell/sh "git" "-C" root "status" "--porcelain" "--" ".")
            dirty (when (zero? (:exit status))
                    (vec (remove str/blank? (str/split-lines (:out status)))))]
        (cond
          (not (zero? (:exit status))) nil
          (seq dirty) (want-refusal! :library-tree-dirty
                                     {:library-root root :commit (str/trim out)
                                      :uncommitted (vec (take 20 dirty))
                                      :uncommitted-count (count dirty)
                                      :operator-action
                                      (str "Commit or revert the uncommitted paths under "
                                           root " (git -C " root " status -- .), then retry the"
                                           " held click. Every click is refused until the library"
                                           " tree is clean, because the recorded library commit"
                                           " must name the patterns that were read.")})
          :else (str/trim out))))))

(defn want-mission-inputs
  "The selected mission's inputs to want-execution/after-selection, each from
  a named source (PC-R2' b0-2). The mission text is read from the HEAD of the
  registry file the outer selection admitted, and must hash to the registry
  sha recorded at selection. A missing source is a typed refusal."
  [opts selection]
  (let [target (get-in selection [:selection :selected :target])
        source (:selected-source selection)
        _ (when-not (and (string? target) (seq target))
            (want-refusal! :selected-target-absent {:selection-id (:id selection)}))
        _ (when-not (and (string? (:path source)) (string? (:sha256 source)))
            (want-refusal! :selected-source-absent {:target target :source source}))
        code-root (or (:code-root opts) missions/default-code-root)
        text (:text ((or (:read-mission-fn opts) mission-hole-wants/read-current-mission)
                     code-root {:path (:path source)}))
        _ (when-not (string? text)
            (want-refusal! :mission-text-unavailable {:target target :path (:path source)}))
        sha (identity/sha256 text)
        ;; the registry sha is of the working-tree file (mission-registry
        ;; slurps it) and the text here is HEAD's; when the working tree still
        ;; matches the selection, the difference is an uncommitted edit, not a
        ;; change after selection (b0-2 review, finding 2)
        _ (when-not (= sha (:sha256 source))
            (let [worktree (try (identity/sha256 (slurp (data-paths/local-path (:path source))))
                                (catch Exception _ nil))
                  data {:target target :path (:path source)
                        :selected-sha256 (:sha256 source) :head-sha256 sha
                        :worktree-sha256 worktree}]
              (if (= worktree (:sha256 source))
                (want-refusal! :mission-file-uncommitted
                               (assoc data :operator-action
                                      (str "Commit (or revert) the edit to " (:path source)
                                           " in its repository. The mission text is read from"
                                           " HEAD, so every click that selects " target
                                           " is refused until the working tree and HEAD agree.")))
                (want-refusal! :mission-text-changed-since-selection
                               (assoc data :operator-action
                                      (str "None if the edit to " (:path source) " was meant:"
                                           " the next click selects again from the current"
                                           " registry. If this repeats, something is writing"
                                           " the file between selection and execution; find it."))))))
        library-root (or (:pattern-library-root opts) (square-registry/default-library-root))
        commit ((or (:library-commit-fn opts) library-commit) library-root)
        _ (when-not (and (string? commit) (seq commit))
            (want-refusal! :library-commit-unavailable {:library-root (str library-root)}))]
    {:mission-id target
     :mission-text text
     :code-root code-root
     :source-path (:path source)
     :library-root (str library-root)
     :library-commit commit
     :target-reading-root (or (:target-reading-root opts) target-readings/default-root)}))

(def default-want-search
  "The because_search.py configuration the E-interpret-at-the-click general
  run used (holes/labs/E-interpret-at-the-click/general-run/run.py, search
  stage), as named paths. The library root is not here: it is the one
  want-mission-inputs names, so search and the proposal resolver agree.
  The storage paths go through `code-path \"storage\"`, which is the
  ~/code/storage symlink to ~/storage: data-paths has no storage-root
  function yet, and every other storage default in futon2.aif names it the
  same way (b0-3 review, finding 2; left as it is, noted)."
  {:python (data-paths/code-path "futon3a" ".venv" "bin" "python3")
   :script (data-paths/repo-path "scripts" "because_search.py")
   :proposal-dirs [(str (io/file (System/getProperty "user.home")
                                 ".emacs-graph" "session-turn-analysis"))
                   (data-paths/code-path "storage" "wm-proposals")]
   :cache (data-paths/code-path "storage" "wm-because-index")})

(def default-want-reader-seat
  "The recruitment reader seat; read-recruitment! has the same default."
  "猴-1")

(defn want-search-config
  "The recruitment search configuration: default-want-search, then
  (:search opts), with the library root want-mission-inputs named. A
  missing library root or a search path that does not exist is refused by
  name."
  [opts]
  (let [library-root (:library-root opts)
        _ (when-not (and (string? library-root) (seq library-root))
            (want-refusal! :library-root-missing {}))
        search (merge default-want-search (:search opts) {:library-root library-root})]
    (doseq [k [:python :script :library-root]]
      (when-not (some-> (get search k) io/file .exists)
        (want-refusal! :search-config-unavailable {:missing k :path (get search k)})))
    (doseq [d (:proposal-dirs search)]
      (when-not (.isDirectory (io/file (str d)))
        (want-refusal! :search-config-unavailable {:missing :proposal-dirs :path d})))
    (when-not (string? (:cache search))
      (want-refusal! :search-config-unavailable {:missing :cache :path (:cache search)}))
    search))

(defn want-search-probe
  "Pre-click probe (b0-3 review, finding 1): ONE real because_search.py
  call with the configuration a click would use (want-search-config), on
  TEXT, through the same search-fn after-selection builds. Returns
  {:status :candidates :count n :patterns [...] :config search} or
  {:status :no-candidates ...}; a refused configuration or a failed search
  throws as it would on the click. Run before the first want-path click,
  not as a unit test (the call takes seconds and reads the live library)."
  ([opts text] (want-search-probe opts text 10))
  ([opts text top]
   (let [search (want-search-config opts)
         found ((recruitment-search/search-fn search) text top)]
     {:status (if (seq found) :candidates :no-candidates)
      :count (count found)
      :patterns (mapv :pattern found)
      :config search})))

(defn want-recruitment-inputs
  "Recruitment's inputs to want-execution/after-selection (PC-R2' b0-3): the
  reader contact, the search configuration and the manifest and proposal
  directories, each from a named source. OPTS must already carry
  :library-root (want-mission-inputs). The contact comes from
  (:recruitment opts) or from the runtime's
  :want-recruitment-contact-builder, called with OPTS and the seat; with
  neither the click is refused rather than run with a nil contact. A search
  path that does not exist is refused by name."
  [opts]
  (let [seat (or (get-in opts [:recruitment :reader-seat]) default-want-reader-seat)
        contact (or (get-in opts [:recruitment :reader-contact])
                    (when-let [build (:want-recruitment-contact-builder opts)]
                      (build opts seat)))
        _ (when-not (fn? contact)
            (want-refusal! :reader-contact-missing {:reader-seat seat}))
        search (want-search-config opts)]
    {:recruitment (assoc (:recruitment opts) :reader-contact contact :reader-seat seat)
     :search search
     :proposal-dirs (:proposal-dirs search)
     :manifest-dir (str (or (:manifest-dir opts) (data-paths/path "wm-runs" "want-recruitment")))
     :proposals-dir (str (or (:proposals-dir opts) (data-paths/code-path "storage" "wm-proposals")))}))

(defn want-authoring-inputs
  "Square authoring's inputs to want-execution/after-selection (PC-R2' b0-4):
  the author seat (:author, from config's FUTON_WM_AUTHOR_AGENT) and its
  answer function, built by the runtime's :want-square-author-builder the way
  :occurrence-square-authoring-fn builds it (designated-agent-answer-fn,
  square-authoring/prompt, brief), and the occurrence-square root. A missing
  author or contact is a typed refusal before recruitment starts, not a nil
  answer-fn found after it."
  [opts]
  (let [author (:author opts)
        _ (when-not (and (string? author) (seq author))
            (want-refusal! :author-seat-missing {:author author}))
        answer-fn (or (:occurrence-square-answer-fn opts)
                      (when-let [build (:want-square-author-builder opts)]
                        (build opts)))
        _ (when-not (fn? answer-fn)
            (want-refusal! :author-contact-missing {:author author}))]
    {:author author
     :answer-fn answer-fn
     :occurrence-square-root (str (or (:occurrence-square-root opts)
                                      square-registry/default-root))}))

(defn- test-record-sha256
  "Print-independent digest of a test record: its canonical tree
   (action-identity/canonical, maps and sets order-free), printed with the
   fixed printer, tagged with the record kind (b0-5 review, finding 1)."
  [record]
  (identity/sha256 (identity/printed false [:wm/want-test-record-v1
                                            (identity/canonical record)])))

(def trial-store-unavailable-reasons
  "pattern-trial-read refusals that the store answering again clears."
  #{:trial-store-busy :trial-read-timeout :trial-read-failed})

(defn- pattern-trial-store-history
  "want-test-history's store branch: history-as-of at the selection's
  instant (:selection/decision-as-of), refusals classed by what clears them."
  [opts]
  (let [as-of (:selection/decision-as-of opts)
        got (pattern-trial-read/history-as-of
             (cond-> {:system-as-of as-of
                      :base-url (:substrate-url opts)}
               (:pattern-trial-store/http-get opts)
               (assoc :http-get (:pattern-trial-store/http-get opts))
               (:pattern-trial-store/sleep-fn opts)
               (assoc :sleep-fn (:pattern-trial-store/sleep-fn opts))))]
    (cond
      (not= :refused (:status got))
      {:test-history (:history got)
       :test-history-source {:status :present
                             :source :pattern-trial-store
                             :read-by 'futon2.aif.pattern-trial-read/history-as-of
                             :folded-by 'futon2.aif.pattern-belief/advance
                             :system-as-of (:system-as-of got)
                             :pages (:pages got)
                             :edges (:edges got)
                             :trials (:trials got)
                             :record-hashes (vec (sort (:record-hashes got)))
                             ;; records in the store only in part, left out
                             ;; of the fold (OPTIONS-wm, "a pattern-trial
                             ;; record that is in the store only in part")
                             :incomplete-records (vec (sort-by :record-hash (:incomplete got)))
                             :response-sha256s (:response-sha256s got)}}

      (contains? trial-store-unavailable-reasons (:reason got))
      (want-refusal! :trial-store-unavailable
                     {:refusal got :system-as-of as-of})

      :else
      (want-refusal! :trial-store-invalid
                     {:refusal got :system-as-of as-of}))))

(defn want-test-history
  "The acceptance score's test history (PC-R2' b0-5), with where it came from.
  From :test-history-records when given, each first checked with
  want-cascade-testing/record-defect (the shape check-test-reply keeps; a
  record that fails is refused, :test-record-invalid, and nothing is
  counted), then folded by pattern-belief/advance (newest job per trial
  [target row pattern]) and counted by pattern-belief/history. A refusal of
  the fold (no job time, an observed entry naming no row, a reader-chosen
  entry) is :test-record-invalid with the fold's :reason, and nothing is
  counted; there is no fallback to the flat want-testing/test-history. The
  stored records hold neither raw reply nor cascade, so the
  quotes are not re-read here; the source record says so. With no records a
  typed absence: the scorer reads an empty history as the Beta(1,1) prior
  for every pattern, and :test-history-source says the score rests on no
  tests rather than leaving an empty map to be read as evidence. No
  production store of test records exists yet (the belief step will supply
  one).

  The pattern-trial store (item 7 step 2b-ii), off unless opts
  :pattern-trial-store is :read (env default FUTON_WM_PATTERN_TRIAL_STORE,
  the request wins). Any other non-nil value is refused,
  :pattern-trial-store-config-invalid; records given as well is refused,
  :two-test-record-sources; neither source is picked over the other. On,
  the trials are read from :substrate-url by pattern-trial-read/history-as-of
  as of :selection/decision-as-of, which run-want-selection sets from the
  retained selection's :decision-as-of. The instant is taken from the
  retained selection, not from the clock, so a debugger :retry of the
  selection phase, which re-runs this with the same selection, reads again
  at the same instant. A read the store could not answer (busy, timeout, an
  error status) is the operating condition :trial-store-unavailable: the
  click abstains and nothing is counted. A read whose answer is wrong (an
  unparseable body, the page cap, a stuck cursor, no instant) and every
  refusal of the edges or the fold is the injury :trial-store-invalid. No
  fallback to the prior on either. Zero edges is :present with zeros. With
  the switch unset, the result is as before this branch existed."
  [opts]
  (let [records (:test-history-records opts)
        switch (:pattern-trial-store opts)]
    (cond
      (and (some? switch) (not= :read switch))
      (want-refusal! :pattern-trial-store-config-invalid
                     {:value switch :expected :read
                      :env pattern-trial-store-env})

      (and (= :read switch) (some? records))
      (want-refusal! :two-test-record-sources
                     {:sources [:test-history-records :pattern-trial-store]})

      (= :read switch)
      (pattern-trial-store-history opts)

      (seq records)
      (do
        (doseq [[i record] (map-indexed vector records)]
          (when-let [defect (want-testing/record-defect record)]
            (want-refusal! :test-record-invalid
                           (assoc defect :record i :cascade-id (:cascade-id record)))))
        (let [state (pattern-belief/advance pattern-belief/empty-state records)]
          (when (= :refused (:status state))
            (want-refusal! :test-record-invalid
                           {:reason (:reason state) :refusal state
                            :folded-by 'futon2.aif.pattern-belief/advance}))
          {:test-history (pattern-belief/history state)
           :test-history-source {:status :present
                                 :records (count records)
                                 :record-sha256s (mapv test-record-sha256 records)
                                 :checked-by {:at-test-time 'futon2.aif.want-cascade-testing/check-test-reply
                                              :here 'futon2.aif.want-cascade-testing/record-defect
                                              :quotes-reread? false}
                                 :folded-by 'futon2.aif.pattern-belief/advance
                                 :trials (count (:trials state))}}))
      :else
      {:test-history {}
       :test-history-source {:status :absent :reason :no-test-record-source
                             :prior :beta-1-1}})))

(defn want-entry-thetas
  "R16 from the want entry (claude-27, 2026-12-07): learning-trial-ledger/
  pattern-theta, once per distinct pattern among the entry's arrangement
  nodes, keyed by pattern id. Read AFTER the want selection has its entry --
  the one reading that depends on the selection -- and recorded only:
  :read-by-selection false still holds, since the want score reads the test
  history (want-test-history), never these thetas. pattern-theta never
  refuses (an unreadable ledger is its own :defaulted status); a throw is
  still caught and recorded as a typed absence for that pattern."
  [opts entry]
  (let [root (or (:learning-trial-ledger-root opts) learning-ledger/default-root)
        patterns (distinct (keep :pattern (get-in entry [:action :arrangement :nodes])))]
    (if (empty? patterns)
      {:status :absent :reason :no-arrangement-patterns}
      (into {}
            (for [p patterns]
              [p (try (learning-ledger/pattern-theta p root)
                      (catch Throwable t
                        {:status :absent :reason :pattern-theta-threw
                         :error {:class (.getName (class t)) :message (ex-message t)}}))])))))

(defn- want-selection-cell
  "The :selection checkpoint cell for a want selection before validation:
  the outer selection (with its id) and what after-selection returned, the
  entry or the refusal and the ids of the policies it scored. No
  :controller-decision: nothing here has been validated yet. The cell the
  click writes after validation replaces this one."
  [selection result]
  (let [after (if-let [t (::threw result)]
                ;; reading the inputs or after-selection threw (claude-27,
                ;; review of 605d58f05): the click still held this selection
                (let [d (ex-data t)]
                  (cond-> {:status :threw
                           :stage (::stage result)
                           :error {:class (.getName (class t)) :message (ex-message t)
                                   ;; an operating condition carries its kind
                                   ;; under :want-refusal (want-refusal!)
                                   :failure-kind (or (:failure-kind d)
                                                     (get-in d [:want-refusal :kind]))}}
                    (:want-refusal d) (assoc :refusal (:want-refusal d))))
                (cond-> {:status (if (:refusal result) :refused :entry)
                         :entry (:entry result)
                         :refusal (:refusal result)
                         :policy-ids (mapv :cascade-id (:policies result))}
                  ;; item 15a: where the reader exchange is kept
                  (:recruitment result) (assoc :recruitment (:recruitment result))))]
    ;; the {:judgment :ground} shape term builds (term is defined below)
    {:judgment {:outer-task-selection selection
                :want-execution/after-selection after
                :selected-want-census
                {:schema :wm/selected-want-census-v1
                 :status :recorded
                 :target (get-in result [:entry :action :target])
                 :wants (vec (get-in result [:entry :action :want]))}
                :want-selection/validated? false}
     :ground {:kind :content-addressed-after-selection
              :source [:judgment :want-execution/after-selection]
              :sha256 (sha256 after)}}))

(defn- admitted-selection-checkpoint-cell
  "Represent an observed but unvalidated want selection as a typed sorry.
  The cohort selection contract describes a validated choice and requires its
  four choice fields.  An early refusal has useful observation evidence but
  no such choice; retaining the original judgment beside a typed sorry keeps
  that evidence without pretending the final selection contract was met."
  [cell]
  (if (false? (get-in cell [:judgment :want-selection/validated?]))
    (assoc cell :sorry {:kind :want-selection-not-validated
                        :outcome :incomplete
                        :reason (or (get-in cell [:judgment
                                                  :want-execution/after-selection
                                                  :refusal :kind])
                                    :validation-not-reached)})
    cell))

(defn- want-scored-from
  "R8 piece 2: what the want scorer read to score RESULT's policies, from
  the OPTS after-selection was given: the test history's source as
  want-test-history returned it, the instant the pattern-trial store was read
  as of (the selection's :decision-as-of, passed to the store read as
  :selection/decision-as-of), and for every pattern of a scored policy's
  nodes the counts the scorer was given. A pattern with no entry in the
  history is {:stood 0 :refuted 0}, which is what
  want-cascade-acceptance/counts-of reads it as (Beta(1,1)). Nothing is
  re-read or recomputed. Nil when no policy was scored (a refusal before
  scoring, a throw): no :scored-from is recorded then."
  [opts selection result]
  (let [scored (remove #(contains? (:score %) :refusal) (:policies result))
        history (:test-history opts)
        source (:test-history-source opts)]
    (when (and (not (::threw result)) (seq scored))
      {:test-history-source source
       :decision-as-of (if (= :pattern-trial-store (:source source))
                         (:decision-as-of selection)
                         {:status :absent :reason :pattern-trial-store-not-read})
       :counts (into (sorted-map)
                     (for [p scored
                           pattern (distinct (map :pattern (:nodes p)))
                           :let [h (get history pattern)]]
                       [pattern {:stood (or (:stood h) 0)
                                 :refuted (or (:refuted h) 0)}]))})))

(defn- retain-want-selection!
  "PC-R2' (b1), O1: observation precedes validation. Write the outer
  selection and after-selection's result to the :selection checkpoint
  before the refusal check and the score validation, so a click that fails
  between selection and construction still names the selection it made.
  A failure to retain is recorded in the cell and never replaces the
  click's own outcome."
  [opts selection result]
  (when-let [retain (:want-selection/retain-fn opts)]
    (try
      (retain (let [cell (want-selection-cell selection result)]
                (if-let [sf (want-scored-from opts selection result)]
                  (assoc-in cell [:judgment :want-selection/scored-from] sf)
                  cell)))
      (catch Throwable t
        (try
          (retain {:judgment {:outer-task-selection {:id (:id selection)}
                              :want-selection/retention-error
                              {:class (.getName (class t)) :message (ex-message t)}}
                   :ground nil})
          (catch Throwable _ nil))))))

(defn- want-f-statuses
  "Each scored POLICY's F status from the census of validated want selections
  (want-selection-census), and the census's pin for the selection record.

  Configured from OPTS only, `:want-selection-census {:dir :cache-file
  :max-uncached-bytes}`; there is no default here. Not configured: no census
  is run, the policies are returned as they are (each row's F stays
  :not-supplied) and the pin is {:status :absent :reason
  :census-not-configured}.

  Configured: a policy is keyed by its after-selection
  :policy-arrangements entry ({:target :arrangement}). It is :not-applicable,
  with its certificate as :f-certificate, only when the census is complete
  and holds no validated selection of its key (Lean CertifiedZeroHistory).
  Every other row is :not-supplied: one with history (counted :with-history;
  it is not given F = 0), one with no key (no entry, a refused entry, or a
  key want-census/policy-key refuses; :no-key), and every keyed row of an
  incomplete or refused census (:census-incomplete). A census that throws is
  a defect of the census and is not caught here."
  [opts policies policy-arrangements]
  (if-let [{:keys [dir] :as config} (:want-selection-census opts)]
    (let [c (want-census/census dir (select-keys config [:cache-file :max-uncached-bytes]))
          complete? (= :complete (:status c))
          rows (mapv (fn [p]
                       (let [v (get policy-arrangements (:cascade-id p))
                             keyed (when (and (map? v) (not= :refused (:status v)))
                                     (merge p (select-keys v [:target :arrangement])))
                             k (when keyed (want-census/policy-key keyed))
                             cert (when (string? k) (want-census/certified-zero-history c keyed))]
                         (cond
                           cert [:certified (assoc p :f-status :not-applicable :f-certificate cert)]
                           (not (string? k)) [:no-key (assoc p :f-status :not-supplied)]
                           (not complete?) [:census-incomplete (assoc p :f-status :not-supplied)]
                           :else [:with-history (assoc p :f-status :not-supplied)])))
                     policies)
          counts (frequencies (map first rows))]
      {:policies (mapv second rows)
       :f-census (merge (select-keys c [:status :reason :digest :dir :records :cache :uncached])
                        {:certified (get counts :certified 0)
                         :with-history (get counts :with-history 0)
                         :no-key (get counts :no-key 0)
                         :census-incomplete (get counts :census-incomplete 0)})})
    {:policies policies
     :f-census {:status :absent :reason :census-not-configured}}))

;;; --- Ticket preparation on the want path (claude-11's build 2, 2026-12-12) ---

(def default-ticket-readiness-manifest
  "The readiness manifest the offline refresh writes
  (full-loop-runtime/ticket-readiness-refresh-config reads the same def)."
  (data-paths/path "wm-ticket-readiness" "manifest.edn"))

(defn- live-ticket-readiness-inputs
  "ticket-id -> current readiness inputs, from the canonical readers the
  refresh uses (full-loop-runtime/ticket-readiness-refresh-config :input-fn):
  the registry ticket, one pipeline snapshot and its membership. {} when
  the registry holds no such ticket."
  [ticket-id]
  (if-let [ticket (some #(when (= ticket-id (:id %)) %)
                        (:tickets (missions/load-tickets)))]
    (let [snapshot (readiness-inputs/fetch-pipeline-snapshot)]
      {ticket-id (readiness-inputs/ticket-readiness-input
                  ticket snapshot (meta-pipeline/pipeline-membership snapshot))})
    {}))

(defn ticket-preparation-text
  "What the reader and author seats read for a ticket whose increment is
  preparation (claude-11's ruling, 2026-12-12): the ticket's own TEXT with
  every checkbox row removed -- exactly the lines
  mission-hole-wants/checkbox-rows reports, open or ticked, which are the
  lines recruitment reads as rows; plain bullets and indented checkboxes are
  not rows and stay -- plus INCREMENT-WANT as the one open row. Its row-id
  (row-id/row-id of that line) is want-ticket-preparation/want-row-id of the
  want, so recruitment and the preparation policy name one row."
  [target text increment-want]
  (let [rows (set (map :line (mission-hole-wants/checkbox-rows target text)))
        kept (keep-indexed (fn [i line] (when-not (rows (inc i)) line))
                           (str/split-lines text))]
    (str (str/join "\n" kept) "\n\n- [ ] " (pr-str increment-want) "\n")))

(defn- implementation-ready?
  "True when the readiness manifest holds a current suitable :implementation
  row for TARGET (ticket-readiness/suitable-section)."
  [target manifest current-inputs contact-resolver]
  (boolean
   (some #(and (= target (:ticket-id %)) (= :implementation (:increment %)))
         (:items (ticket-readiness/suitable-section
                  manifest (or current-inputs {}) contact-resolver)))))

(defn- ticket-assessments
  "TARGET's manifest entries' assessments as they stand, or :unassessed when
  the manifest has no entry for it."
  [target manifest]
  (let [entries (filterv #(= target (:ticket-id %)) (:entries manifest))]
    (if (seq entries)
      (mapv (fn [e] {:increment (:increment e)
                     :increment-id (:increment-id e)
                     :classification (get-in e [:assessment :classification])
                     :reason (get-in e [:assessment :reason])})
            entries)
      :unassessed)))

(defn ticket-preparation-inputs
  "The ticket-preparation seam's inputs, or {}.

  When the selected target is a ticket (selected-mission-contract/ticket?)
  with exactly one suitable :preparation row in the readiness manifest
  (want-ticket-preparation/preparation-row over the manifest, the current
  readiness inputs and the contact resolver), the seats read
  ticket-preparation-text instead of the ticket's text: returns
  {:mission-text <derived> ::ticket-preparation {...}}. The changed excerpt
  digest, published analysis and source-contract read follow from that and
  are expected.

  A non-ticket target gets {} and today's path, unchanged. A ticket with no
  suitable :preparation row (build 4, claude-11's ruling, E-final-plop) gets
  {} and the ordinary path only when the manifest holds a current suitable
  :implementation row for it (ticket-readiness/suitable-section over the
  same current inputs and contact resolver). Otherwise it refuses typed:
  :ticket-readiness-manifest-absent (with :path) when the manifest file does
  not exist -- read-manifest reads an absent file as an empty manifest, so
  the file is checked here -- and :ticket-not-ready when the ticket has no
  current suitable entry, carrying each of its manifest entries' :assessment
  :classification and :reason as they stand (:unknown is not read as
  :not-suitable), or :assessments :unassessed when it has none. Two suitable
  rows or a malformed row refuse typed.

  Readers, each overridable in OPTS: :ticket-readiness-manifest-path
  (default default-ticket-readiness-manifest), :ticket-readiness-inputs-fn
  (ticket-id -> {ticket-id inputs}; default the live readers) and
  :ticket-readiness-contact-resolver (default read-job!)."
  [opts]
  (let [target (:mission-id opts)]
    (if-not (mission-contract/ticket? {:target target})
      {}
      (let [manifest-path (or (:ticket-readiness-manifest-path opts)
                              default-ticket-readiness-manifest)
            _ (when-not (.isFile (io/file (str manifest-path)))
                (want-refusal! :ticket-readiness-manifest-absent
                               {:ticket-id target :path (str manifest-path)}))
            manifest (ticket-readiness/read-manifest manifest-path)
            current-inputs ((or (:ticket-readiness-inputs-fn opts)
                                live-ticket-readiness-inputs) target)
            contact-resolver (or (:ticket-readiness-contact-resolver opts)
                                 #(read-job! opts %))
            found (want-ticket-preparation/preparation-row
                   {:id target} manifest
                   {:current-inputs current-inputs :contact-resolver contact-resolver})]
        (case (:kind found)
          (:no-suitable-row :row-for-another-ticket)
          (if (implementation-ready? target manifest current-inputs contact-resolver)
            {}
            (want-refusal! :ticket-not-ready
                           {:ticket-id target
                            :assessments (ticket-assessments target manifest)}))
          nil (let [row (:row found)
                    text (ticket-preparation-text target (:mission-text opts)
                                                  (:increment-want row))]
                {:mission-text text
                 ::ticket-preparation
                 {:row row :manifest manifest :manifest-path (str manifest-path)
                  :current-inputs current-inputs :contact-resolver contact-resolver
                  :derived-text {:sha256 (identity/sha256 text)
                                 :source-path (:source-path opts)
                                 :source-sha256 (identity/sha256 (:mission-text opts))}}})
          (want-refusal! (keyword (str "ticket-preparation-" (name (:kind found))))
                         (dissoc found :status)))))))

(defn bind-ticket-preparation
  "After after-selection binds ENTRY for a ticket-preparation click: check
  the bound policy against want-ticket-preparation/preparation-policy over
  the recruited patterns (the same cascade :id, the same [row-id pattern]
  nodes in order, the same G), then add the readiness row and its locator to
  the action and the derived text's pin beside the excerpt digest. The
  action's :want becomes [increment-want] with :observation-locators {want
  locator}, so mission-measurement-applicable? and
  ticket-readiness/qualify-preparation-run read the preparation want. None of
  :ticket-readiness, :want or :observation-locators is an input of the
  canonical cascade digest (bind-entry rebuilds the same digest from the
  decorated entry). A mismatch refuses typed
  :ticket-preparation-policy-mismatch."
  [opts prep entry]
  (let [action (:action entry)
        target (:target action)
        row (:row prep)
        policy (want-ticket-preparation/preparation-policy
                {:id target} (:manifest prep)
                {:current-inputs (:current-inputs prep)
                 :contact-resolver (:contact-resolver prep)
                 :regularities (mapv :pattern (:nodes action))
                 :test-history (or (:test-history opts) {})})
        bound-nodes (mapv #(select-keys % [:row-id :pattern]) (:nodes action))
        checks {:status (= :ok (:status policy))
                :id (= (get-in policy [:cascade :id]) (:id action))
                :nodes (= (get-in policy [:cascade :nodes]) bound-nodes)
                :G (= (get-in policy [:score :G]) (:controller-score entry))}]
    (when-not (every? true? (vals checks))
      (want-refusal! :ticket-preparation-policy-mismatch
                     {:target target :checks checks
                      :bound {:id (:id action) :nodes bound-nodes
                              :G (:controller-score entry)}
                      :policy (if (= :ok (:status policy))
                                {:id (get-in policy [:cascade :id])
                                 :nodes (get-in policy [:cascade :nodes])
                                 :G (get-in policy [:score :G])}
                                policy)}))
    (let [want (:increment-want row)]
      (-> entry
          (update :action assoc
                  :ticket-readiness row
                  :want [want]
                  :observation-locators {want (:increment-locator row)})
          (update :reading-pin assoc :derived-text (:derived-text prep))))))

(defn validate-author-reach-preview!
  "Bind a read-only preview to the live outer choice.  This runs before
  recruitment, so divergence cannot allocate a reader or author seat."
  [preview selection]
  (when preview
    (let [now (Instant/now)
          expires (try (Instant/parse (:expires-at preview))
                       (catch Throwable _ nil))
          actual (outer-select/enactment-selection-sha selection)
          checks {:schema (= :wm/preclick-author-reach-preview-v2
                             (some-> (:schema preview) keyword))
                  :ready (= :ready (some-> (:status preview) keyword))
                  :unexpired (and expires (.isAfter expires now))
                  :target (= (get-in selection [:selection :selected :target])
                             (:target preview))
                  :selected-action (= actual (:selected-action-digest preview))}]
      (when-not (every? true? (vals checks))
        (want-refusal! :preclick-author-reach-diverged
                       {:checks checks
                        :expected (:selected-action-digest preview)
                        :actual actual
                        :click-budget-effect :allocated-but-no-author-contact}))))
  preview)

(defn preclick-replacement-transition
  "Record the one existing no-actionable-want rescue.  The preview claims
  only the initial outer choice, so a replacement is an allowed, visible
  post-recruitment transition rather than a second preview validation."
  [preview from-selection to-selection]
  {:schema :wm/preclick-replacement-transition-v1
   :status :allowed
   :reason :no-actionable-want
   :preview-selected-action-digest (:selected-action-digest preview)
   :from-selected-action-digest
   (outer-select/enactment-selection-sha from-selection)
   :to-selected-action-digest
   (outer-select/enactment-selection-sha to-selection)})

(defn run-want-selection
  "Run the single post-outer-selection route and carry its bound entry."
  [opts selection]
  (let [_ (if (:preclick/replacement-transition selection)
            (:preclick/replacement-transition selection)
            (validate-author-reach-preview!
             (:preclick/author-reach-preview opts) selection))
        ;; a direct task names its target itself: there is no outer choice
        ;; to execute, and no pin to validate (claude-27's ruling: refuse
        ;; before pin validation)
        _ (when (= :direct-task-entry (:reason selection))
            (want-refusal! :direct-task-has-no-outer-selection
                           {:task (:task selection) :entry (:entry selection)
                            :operator-action
                            (str "Send the click without :task, so the outer loop selects."
                                 " A named task has no outer choice to execute, and every"
                                 " click that names one is refused.")}))
        ;; validate-enactment-pin! returns the PIN; after-selection needs the
        ;; selection itself, identified by the pin's sha of the outer choice
        pin (outer-select/validate-enactment-pin! selection)
        selection (assoc selection :id (str "outer-selection/" (:selection-sha pin)))
        ;; Check the R20 predecessor before mission reads, recruitment,
        ;; authoring, or model calls. The selection is retained as evidence,
        ;; but expensive construction never starts from an invented prior.
        _ (try
            (ensure-readable-valence-predecessor! opts)
            (catch Throwable t
              (retain-want-selection! opts selection {::threw t ::stage :pre-input})
              (throw t)))
        ;; whenever the click held an outer selection, the run record names
        ;; it (claude-27): a refusal while reading the inputs is retained
        ;; with the selection, as a throw from after-selection is
        opts (try
               (as-> opts o
                 (merge o (want-mission-inputs o selection))
                 ;; build 2: a ticket whose increment is preparation is read
                 ;; through its derived text
                 (merge o (ticket-preparation-inputs o))
                 (merge o (want-recruitment-inputs o))
                 (merge o (want-authoring-inputs o))
                 (merge o (when-let [builder (:cascade-test-reader-builder o)]
                            {:cascade-test-reader (builder o)}))
                 (merge o (when-let [builder (:cascade-observation-intent-builder o)]
                            {:cascade-observation-intent-fn (builder o)}))
                 ;; the instant is passed in for this call only: the merged
                 ;; opts after-selection sees do not gain the key
                 (merge o (want-test-history
                           (assoc o :selection/decision-as-of
                                  (:decision-as-of selection)))))
               (catch Throwable t
                 (retain-want-selection! opts selection {::threw t ::stage :inputs})
                 (throw t)))
        prep (::ticket-preparation opts)
        result (try
                 (let [r ((or (:want-execution-fn opts) want-execution/after-selection)
                          (dissoc opts ::ticket-preparation) selection)]
                   ;; build 2: the bound preparation entry is checked
                   ;; against the policy and carries the readiness row
                   (if (and prep (:entry r))
                     (update r :entry #(bind-ticket-preparation opts prep %))
                     r))
                 (catch Throwable t
                   (retain-want-selection! opts selection {::threw t ::stage :after-selection})
                   (throw t)))
        _ (retain-want-selection! opts selection result)]
    ;; A returned refusal takes the same typed route as the inputs' refusals:
    ;; a kind in want-operating-conditions closes :abstained; any other
    ;; closes :want-execution/<kind> with :refusal on the ex-data, as before.
    (if-let [refusal (:refusal result)]
      (if (and (= :no-want-served (:kind refusal))
               (empty? (:unserved refusal))
               (:selected-target-reading-reselect-fn opts))
        ;; The target producer admitted a mission for which the want reader
        ;; found no outstanding work. Do not emit that target as a terminal
        ;; refusal: forbid it at the existing one-reselection port and ask the
        ;; unchanged outer field for another target. RefusalLegality remains
        ;; the authority if reselection is unavailable or also fails.
        (if-let [replacement
                 ((:selected-target-reading-reselect-fn opts)
                  {:target (get-in selection [:selection :selected :target])
                   :kind :no-actionable-want
                   :receipt refusal})]
          (let [next-selection (:selection replacement)
                transition (preclick-replacement-transition
                            (:preclick/author-reach-preview opts)
                            selection next-selection)]
            (run-want-selection
             opts (assoc next-selection :preclick/replacement-transition transition)))
          (want-refusal! (:kind refusal)
                         (assoc (dissoc refusal :kind) :refusal refusal)))
        (want-refusal! (:kind refusal)
                       (assoc (dissoc refusal :kind) :refusal refusal)))
      (let [entry (validate-want-score! opts (:entry result))
          ;; R14 B2b: each row's F status from the census; the rules of
          ;; want-selection-precision are unchanged
          f (want-f-statuses opts (:policies result) (:policy-arrangements result))
          precision (want-selection-precision opts (:policies f))
          ;; A typed R20 absence is not a temperature.  Passing its missing
          ;; :value into wm-layer-trial/produce used to turn the precise
          ;; producer finding (for example :missing-f) into the downstream,
          ;; generic :invalid-temperature refusal.  Stop here, while the
          ;; menu and reason are still attributable to the precision
          ;; producer; never manufacture a beta and never ask the trial
          ;; producer to diagnose somebody else's absent input.
          _ (when-not (and (= :r20-computed (get-in precision [:beta :status]))
                           (number? (get-in precision [:beta :value])))
              (want-refusal! :want-selection-precision-absent
                             {:precision (:beta precision)
                              :selection-order (:selection-order precision)}))
          planning-trial
          (produce-want-planning-trial!
           (:run-id opts)
           (task-trial-for-planning opts selection)
           (:policies f)
           (:planning-entries result)
           precision)
          selection (merge selection precision
                           {:test-history-source (:test-history-source opts)
                            :f-census (:f-census f)
                            :wm/planning-trial planning-trial})]
      {:selection selection
       :judgement (cond-> {:outer-task-selection selection
                   :wm/planning-trial planning-trial
                   :want-execution/entry entry
                   :decision {:action (:action entry)
                              :controller-score (:controller-score entry)
                              :selection-boundary :outer-selection
                              :beta (:beta precision)
                              ;; shot 5 (box S1, part 1): every scored
                              ;; policy, read by choice-facts/facts. Ids and
                              ;; :score only; the rule is the same def
                              ;; :selection-order is (one source)
                              choice-facts/scored-menu-key
                              {:target (:target entry)
                               :rule want-selection-tie-rule
                               :score-law (:score-law entry)
                               :policies (mapv #(select-keys % [:cascade-id :score])
                                               (:policies result))}}}
                    ;; item 26 slice A: row-id -> hole id for close's join,
                    ;; beside the action so its digests are unchanged
                    (contains? result :want-holes)
                    (assoc :want-holes (:want-holes result)))
       :entry entry}))))

(defn- no-entry-failure-data
  "Classify the terminal exception when selection produced no enactable entry.
  A selected reading policy stopped at the explicit execution-semantics
  boundary is a typed refusal, not an absence of selection.

  D4-READING-REFUSAL-FINDING-CONTEXT (2026-10-31): READING-RECORD is the
  selected-target-reading record retained on the selection checkpoint.  When
  the tick abstains because that reading was refused, the refusal's typed
  kind, target and reader-response pins must ride the failure data -- the
  close-core finding writer copies :failure-kind, :target and :error-data
  from here, and without them a real reading refusal (run 4961d278, job
  invoke-1793315962107-7916-14ee8762) was filed as a generic causeless
  environmental hold with no target."
  ([judgement downstream-refusal]
   (no-entry-failure-data judgement downstream-refusal nil))
  ([judgement downstream-refusal reading-record]
   (let [reading-refusal? (and (map? reading-record)
                               (= :refused (:status reading-record))
                               (keyword? (:kind reading-record)))
         refused-data
         (when reading-refusal?
           {:failure-kind (:kind reading-record)
            :failure-stage :selected-target-reading
            :target (:target reading-record)
            :error-data {:selected-target-reading reading-record}})]
     (cond
       (:open-cascade downstream-refusal)
       (merge {:outcome :incomplete
               :failure-kind (:kind downstream-refusal)
               :held-phase (:phase downstream-refusal)
               :repairable true}
              refused-data)
       (= :error (:status downstream-refusal))
       (merge {:outcome :incomplete
               :failure-kind (:kind downstream-refusal)
               :held-phase (:phase downstream-refusal)
               :repairable (not= false (:repairable downstream-refusal))
               :failure-detail downstream-refusal}
              refused-data)
       downstream-refusal
       ;; A typed downstream refusal abstains from enactment; :refused is not in
       ;; cohort/outcome-kinds, so closing on it throws invalid-close-outcome
       ;; (occ-2613ce61, 2026-10-17: an :identity-forged cascade refusal on
       ;; M-recommendation-bindings degraded the whole click to :build-failed).
       ;; The refusal's own kind survives in :failure-kind; a refused reading
       ;; underneath it is the more specific cause, so it wins (merge order).
       (merge {:outcome :abstained
               :failure-kind (:kind downstream-refusal)}
              refused-data)
       reading-refusal?
       ;; No downstream refusal: the reading refusal IS why the tick abstained.
       (merge {:outcome (if (= :abstained (get-in judgement [:decision :status]))
                          :abstained
                          :no-selection)}
              refused-data)
       :else
       {:outcome (if (= :abstained (get-in judgement [:decision :status]))
                   :abstained
                   :no-selection)}))))

;; resolve-pinned-selection and pinned-refusal! (RUN4) RETIRED with the flat
;; decision (SPEC flat-removal H4, 2026-09-17): they validated a pinned flat
;; mission action against :ranked-actions/:admissible-actions, neither of
;; which can be produced. A cascade-grain pinned-selection seam would be new
;; work under its own commission.


(defn- cascade-over-mission?
  "True when ACTION is a cascade chosen over a mission, read by name from its
  `:kind`: a judge cascade (`:kind :cascade-candidate`, 05b856f89) or a want
  cascade (`:kind :want-cascade`, set in want-execution/build-entry). For such
  an action the click's target is the mission (`:target`) and the cascade
  travels under its own name (`selected-cascade`); nothing parses a `#c-`
  suffix. Shot 1 (box S4) recognised the want action by shape (`:cascade-id`
  plus `:target`) because it had no kind; shot 3 (box S2, 2026-12-08) gave it
  one and removed the shape test, so an action with no kind is not a cascade
  over a mission."
  [action]
  (contains? #{:cascade-candidate :want-cascade} (:kind action)))

(defn- selected-target [entry]
  (if (cascade-over-mission? (:action entry))
    (get-in entry [:action :target])
    (or (get-in entry [:action :cascade-id])
        (get-in entry [:action :id])
        (get-in entry [:action :target])
        (get-in entry [:action :target-class])
        (get-in entry [:action :type]))))

(defn- selected-cascade [entry]
  (when (cascade-over-mission? (:action entry))
    (or (get-in entry [:action :cascade-id])
        (get-in entry [:action :id]))))

(defn- selected-cascade-line
  "The prompt line naming the selected cascade, on its own line after
  SELECTED TARGET, or \"\" when CONSTRUCTION's selected action is not a
  cascade over a mission."
  [construction]
  (if-let [cascade (selected-cascade {:action (:selected-action construction)})]
    (str "SELECTED CASCADE: " (pr-str cascade) "\n")
    ""))

(defn epsilon-distinct-count
  "Count numerically distinct finite values modulo epsilon."
  [values epsilon]
  (count
   (reduce (fn [representatives value]
             (let [v (double value)]
               (if (some #(<= (Math/abs (- v (double %))) epsilon)
                         representatives)
                 representatives
                 (conj representatives v))))
           []
           values)))

(defn- want-ranked-candidates
  "A want choice's ranked rows: one per candidate of choice-facts/facts, in
  the want rule's order (its :rank). Each row names the score law its :terms
  are in. There is no posterior, mass or F column: the want selection
  computes none, so the row has no such key. :G-efe is :G's alias, as on the
  judge's rows, for the CLI's candidate label. FACTS absent gives that named
  absence, not []."
  [facts]
  (if (= :present (:status facts))
    (mapv (fn [{:keys [id target rank G terms]}]
            {:rank rank :cascade-id id :target target
             :G G :G-efe G :terms terms :score-law (:score-law facts)})
          (:candidates facts))
    (select-keys facts [:schema :status :choice :reason])))

(defn- judge-ranked-candidates
  "The judge's rows for `ranked-candidates`, unchanged from before part 2b."
  [judgement]
  (let [decision (:decision judgement)
        posterior (get-in decision [:selection-law :posterior])
        law (get-in decision [:selection-law :law])
        rule (get-in decision [:selection-law :tie-break-rule])
        certificates (into {} (map (juxt :id identity)
                                   (get-in decision [:selection-certificate :candidates])))
        first-action (fn [action]
                       (if (and (map? action) (seq (:precedence action)))
                         (first (:precedence action))
                         (if (map? action) (:type action) action)))
        tied? (some #(> % 1) (vals (frequencies (map second posterior))))]
    ;; A posterior tie orders display rows only. Records from before the
    ;; strict-minimum law declare the rule that broke it for them.
    (when (and tied? (not= cascade-selection/minimum-law law) (not= :action-name-ascending rule))
      (throw (ex-info "Cannot rank a posterior tie without its declared rule"
                      {:failure-kind :unsupported-ranking-tie-rule :tie-break-rule rule})))
    (->> posterior
         (sort-by (fn [[action probability]]
                    [(- probability) (str (first-action action)) (pr-str action)]))
         (map-indexed
          (fn [i [action probability]]
            (let [certificate (get certificates action)]
              {:rank (inc i) :action action
               :target (:target action)
               :cascade-id (or (:cascade-id action) (:id action))
               :G (:g certificate) :G-efe (:g certificate)
               :habit (:habit certificate) :F (:f certificate)
               :f-status (get certificate :f-status :not-recorded)
               :posterior probability})))
         vec)))

(defn ranked-candidates
  "All recorded policy candidates, descending by posterior mass. Certificate
  quantities join on the full action, since cascade IDs repeat across targets.
  Equal masses use the declared action-name rule on the first acting pattern
  (as in policy/select-action-cascades); equal first actions then use the full
  printed candidate for deterministic display order. This is a policy ranking,
  not the action marginal that selects the enacted action.

  :G-efe remains an alias of :G for existing CLI readers. Missing certificate
  quantities remain nil, with :f-status :not-recorded; never infer them from
  posterior mass.

  A want choice (choice-facts :choice :want-selection) has no posterior: its
  rows are `want-ranked-candidates` (shot 5, S1 part 2b), or the facts' named
  absence when its scored menu was not kept."
  [judgement]
  (let [facts (choice-facts/facts (:decision judgement))]
    (if (= :want-selection (:choice facts))
      (want-ranked-candidates facts)
      (judge-ranked-candidates judgement))))

(defn- judge-discrimination
  "`selection-discrimination` on posterior masses, unchanged from before
  part 2b."
  [ranked top-k epsilon]
  (let [leading (vec (take top-k ranked))
        values (mapv :posterior leading)
        valid (filterv #(and (number? %) (Double/isFinite (double %))) values)
        distinct-values (epsilon-distinct-count valid epsilon)]
    {:candidate-count (count leading)
     :valid-posterior-count (count valid)
     :distinct-posterior distinct-values
     :epsilon epsilon
     :top-k top-k
     :posterior-values values
     :passes? (and (= (count valid) (count leading))
                   (or (< (count leading) 2)
                       (>= distinct-values 2)))}))

(defn- want-discrimination
  "Whether a want choice's leading candidates are told apart by the quantity
  it was made on. The want rule (want-selection-tie-rule) binds the unrefused
  policy with the unique minimum G, so this compares G by that rule and names
  the rule as its :basis; there is no posterior to look at. Passes when there
  is exactly one unrefused candidate, or the bound policy's G (first in the
  rule's order) is strictly less than the next unrefused one's. Refused
  policies are not rivals. RANKED being the facts' absence is a failure that
  names it, never \"0 candidates, passes\"."
  [ranked facts top-k]
  (let [basis {:quantity :G :choice :want-selection :rule (:rule facts)}]
    (if-not (sequential? ranked)
      {:basis basis :status :absent
       :reason (or (:reason ranked) (:reason facts))
       :passes? false}
      (let [rivals (filterv #(not (contains? (:terms %) :refusal)) ranked)
            gs (mapv :G rivals)
            finite? (every? #(and (number? %) (Double/isFinite (double %))) gs)
            leading (vec (take top-k gs))]
        {:basis basis :status :present
         :candidate-count (count ranked)
         :unrefused-count (count rivals)
         :refused-count (- (count ranked) (count rivals))
         :bound (:cascade-id (first rivals))
         :leading-G leading
         :top-k top-k
         :passes? (boolean
                   (and finite?
                        (or (= 1 (count rivals))
                            (and (>= (count rivals) 2)
                                 (< (double (first gs)) (double (second gs)))))))}))))

(defn selection-discrimination
  "Diagnostic on the leading posterior masses. Retains the existing epsilon
  and top-k rule: all masses must be finite and two or more candidates need
  at least two epsilon-distinct masses. G is not the quantity this diagnostic
  compares. Near-tie attribution is separate work (narrative fix-7).

  The caller says which kind of choice the rows are from by passing the
  choice's facts as :choice-facts (choice-facts/facts of the decision); the
  rows are never sniffed. For a want choice (:choice :want-selection) the
  check is `want-discrimination`, on G by the want rule. Any other facts, or
  none, leave this function's output as it was (shot 5, S1 part 2b)."
  ([ranked] (selection-discrimination ranked {}))
  ([ranked {:keys [top-k epsilon choice-facts]
            :or {top-k discrimination-top-k
                 epsilon discrimination-epsilon}}]
   (if (= :want-selection (:choice choice-facts))
     (want-discrimination ranked choice-facts top-k)
     (judge-discrimination ranked top-k epsilon))))

;; Retained for explicit repair callers; ordinary clicks no longer divert here.
#_{:clj-kondo/ignore [:unused-private-var]}
(defn- repair-entry [obligation]
  {:action {:type :repair-machine-failure
            :target (:repair/id obligation)
            :repair-obligation obligation
            :rationale (str "stop-the-line: " (name (:repair/class obligation))
                            " from " (:attempt-id obligation))}
   :controller-score ##-Inf
   :G-efe ##-Inf
   :selection-source :stop-the-line})

(defn- mission-entry [target]
  (first (filter #(= (missions/mission-target-id target) (:id %))
                 (missions/open-missions))))

(defn excursion-entry-for
  "Registry lookup for an excursion target (E-*). The excursion doc entry
   carries its real source :path/:sha256, which cascade revision's
   whole-mission-context pins so revision can reach a real proposal instead
   of refusing :whole-mission-source-unavailable with a nil path
   (click 3a9ee0a1, 2026-11-01). Public for tests and repair callers."
  [target]
  (let [target (cond (keyword? target) (name target)
                     (some? target) (str target)
                     :else nil)]
    (when (and target (re-matches #"E-.*" target))
      (first (filter #(= target (:id %))
                     (:excursions (missions/load-excursions)))))))

(defn- source-backed-ticket-with-located-wants?
  [mission action]
  (let [source (:source mission)]
    (and (mission-contract/ticket? action)
         (string? (:path source))
         (seq (:path source))
         (string? (:sha256 source))
         (seq (:sha256 source))
         (mission-observation/selected-wants-located? action))))

(defn- mission-measurement-applicable?
  "Whether the selected work must traverse the durable before/after selected-
  want observation path. Preparation tickets retain their existing admission;
  ordinary tickets additionally need a source-pinned registry carrier and an
  observation locator for every selected want."
  [mission action deferred-author-job deferred-author-context]
  (or (mission-contract/mission? action)
      (and (mission-contract/excursion? action) (seq (:want action)))
      (source-backed-ticket-with-located-wants? mission action)
      (and (= :preparation (get-in action [:ticket-readiness :increment]))
           (seq (:want action)))
      (and deferred-author-job
           (contains? deferred-author-context :mission-observation-baseline))))

(defn- capture-pre-author-mission-baseline
  [applicable? dispatch repository revision]
  (when applicable?
    (mission-observation/capture-before
     {:dispatch dispatch :repository repository :revision revision})))

(defn- terminal-measurement-action
  [applicable? d-task-dispatch construction]
  (if applicable?
    (get-in d-task-dispatch [:dispatch :occurrence :action/value])
    (get-in construction [:selected-action])))

(defmulti construct-selected-action
  "Production constructor dispatch. Every selectable meta-action needs its
  own construction contract; it must not be made to look like an ordinary
  mission merely by renaming fields. A cascade candidate dispatches on its
  :kind (SPEC flat-removal H4, 2026-09-17): its construction is its own
  recorded precedence and receipts, not a lane reconstruction."
  (fn [entry]
    (let [action (:action entry)]
      (if (contains? #{:cascade-candidate :want-cascade} (:kind action))
        (:kind action)
        (:type action)))))

(defmethod construct-selected-action :cascade-candidate
  [entry]
  (let [_ (when (and (:outer-enactment-required? entry)
                     (not (map? (:outer-enactment entry))))
            (throw (ex-info "Outer enactment pin was lost before construction"
                            {:failure-kind :outer-selection/enactment-pin-lost
                             :failure-stage :construction})))
        _ (when (and (:outer-enactment-required? entry)
                     (not= (:outer-enactment-sha entry)
                           (identity/digest (:outer-enactment entry))))
            (throw (ex-info "Outer enactment pin changed before construction"
                            {:failure-kind :outer-selection/enactment-pin-altered
                             :failure-stage :construction})))
        outer-enactment (:outer-enactment entry)
        ;; ⟨1⟩6: the enacted steps the DECISION recorded (keyed by chain
        ;; head), threaded onto the action once, here — the initial
        ;; dispatch, the revision dispatch and the (b) filter all read
        ;; this same field; none resolves it independently.
        ;; claude-5's review of a4dc67f6: this read [:decision :selection-law
        ;; :enacted-steps], and selected-entry builds no :decision key, so the
        ;; field was nil on every live dispatch and the resolver always took
        ;; the chain-head fallback -- the fix was inert in production while
        ;; its tests passed on hand-assembled actions. selected-entry now
        ;; carries :enacted-steps and this reads it from there.
        action (cond-> (cascade-wants/attach (:action entry))
                 ;; Absence means this caller supplied no decision evidence.
                 ;; Preserve it rather than manufacturing explicit nil; an
                 ;; explicitly present nil remains evidence in its own right.
                 (contains? entry :enacted-steps)
                 (assoc :enacted-steps (:enacted-steps entry)))]
    (cond-> {:mission (:target action)
             :psi (str "enact cascade " (or (:cascade-id action) (:id action)))
             :construction-kind :selected-cascade
             :selected-action action
             :precedence (vec (:precedence action))
             :construction-receipt (:construction-receipt action)
             :interpretation-receipts (:interpretation-receipts action)
             :shown (mapv (fn [p] (if (map? p)
                                    (str (or (:id p) (:cascade-id p)))
                                    (str p)))
                          (:precedence action))
             :cascade-structure (cascade-structure/receipt action)
             :policy-holes []}
      outer-enactment (assoc :outer-enactment outer-enactment))))

(defmethod construct-selected-action :learn-action-class
  [entry]
  (let [{:keys [target-class rationale] :as action} (:action entry)]
    (when target-class
      {:mission target-class
       :psi (or rationale (str "make action class " target-class " addressable"))
       :construction-kind :capability-gap-repair
       :selected-action action
       :capability-contract
       {:action-class target-class
        :observed-boundary rationale
        :required-components
        [:addressable-substrate-enumerator
         :action-proposer-registration
         :instance-executability-check
         :production-actuation-path]
        :acceptance
        [{:check :proposer-support
          :claim "can-propose? is true only when real addressable targets exist"}
         {:check :candidate-shape
          :claim "the proposer emits valid target-bearing action instances"}
         {:check :execution-support
          :claim "every emitted instance passes can-execute? and reaches actuation"}
         {:check :boundary-regression
          :claim "an absent substrate remains an explicit capability gap"}]}
       ;; These are construction disciplines, not similarity-search results.
       :shown ["agent/sense-deliberate-act"
               "pattern-discipline/patterns-as-categorical-objects"]
       :semilattice
       [{:from :addressable-substrate-enumerator :to :action-proposer-registration}
        {:from :action-proposer-registration :to :instance-executability-check}
        {:from :instance-executability-check :to :production-actuation-path}]
       :policy-holes []})))

(defmethod construct-selected-action :fire-pattern
  [entry]
  (patterns/actuation-construction (:action entry)))

(declare discharge-contract)

(defmethod construct-selected-action :repair-machine-failure
  [entry]
  (let [action (:action entry)
        obligation (:repair-obligation action)]
    {:mission (:repair/id obligation)
     :psi (str "repair and validate stop-the-line obligation "
               (:repair/id obligation))
     :construction-kind :machine-stop-line-repair
     :selected-action action
     :repair-contract
     {:repair-id (:repair/id obligation)
      :repair-class (:repair/class obligation)
      :failed-attempt (:attempt-id obligation)
      :failure-stage (:failure-stage obligation)
      :failure-kind (:failure-kind obligation)
      ;; Legacy findings (schema 1 review failures, attempt-054) carried no
      ;; discharge contract; the class-typed contract is the fail-closed
      ;; floor so :discharge is never nil in a repair construction.
      :discharge (or (:discharge-contract obligation)
                     (discharge-contract (:repair/class obligation)))}
     :shown ["futon-theory/stop-the-line" "musn/pause-backtrace"]
     :semilattice [{:from :failure-backtrace :to :repair-implementation}
                   {:from :repair-implementation :to :independent-review}
                   {:from :independent-review :to :successor-validation}]
     :policy-holes []}))

(defmethod construct-selected-action :run-algorithm
  [entry]
  {:status :refused
   :reason :meta-algorithm-wrong-route
   :action (:action entry)
   :required-route :dedicated-meta-self-heal
   :forbidden-boundaries [:ordinary-loop-node :pattern-fold
                          :policy-selection :d-task-authority]})

(defn historical-admission-failures
  "The names of the admission conditions that do not hold, in the order they
  are checked; empty when the admission matches the obligation and the casting."
  [obligation admission casting]
  (cond-> []
    (not= :open (:repair/status obligation)) (conj :obligation-status)
    (not= :machine-failure (:repair/class obligation)) (conj :obligation-class)
    (not= :wm/historical-repair-admission-v1 (:schema admission)) (conj :admission-schema)
    (not= (:repair/id obligation) (:repair/id admission)) (conj :repair-id)
    (not= :awaiting-validation (:repair/status admission)) (conj :admission-status)
    (not= (get-in admission [:actors :author]) (:author casting)) (conj :author)
    (not= (get-in admission [:actors :reviewer]) (:repair-reviewer casting))
    (conj :repair-reviewer)
    (= (:author casting) (:repair-reviewer casting)) (conj :distinct-actors)))

(defn historical-transition-failures
  "The names of the transition conditions that do not hold, in the order they
  are checked; empty when the transition is the one the admission announced."
  [obligation admission execution-identity transition]
  (let [artifact (:verification-artifact transition)]
    (cond-> []
      (not= :wm/historical-repair-admission-v1 (:schema transition)) (conj :transition-schema)
      (not= (:repair/id obligation) (:repair/id transition)) (conj :repair-id)
      (not= :awaiting-validation (:repair/status transition)) (conj :transition-status)
      (not= execution-identity (:verification-attempt transition)) (conj :verification-attempt)
      (not= (:verification-id admission) (:verification-id transition)) (conj :verification-id)
      (not= (:verification-artifact admission) (:verification-source transition))
      (conj :verification-source)
      (not (and (= #{:path :sha256} (set (keys artifact)))
                (string? (:path artifact))
                (not (str/blank? (:path artifact)))
                (string? (:sha256 artifact))
                (re-matches #"[0-9a-f]{64}" (:sha256 artifact))))
      (conj :verification-artifact))))

(defn historical-revalidation-entry
  "Admit a verified historical repair as a distinct selectable action. This
  does not execute it or relax ordinary author invariants."
  [obligation admission casting]
  (when (empty? (historical-admission-failures obligation admission casting))
    {:rank 0 :action {:type :revalidate-historical-repair
                      :target (:repair/id obligation)
                      :repair-obligation obligation
                      :admission admission}}))

(defmethod construct-selected-action :revalidate-historical-repair
  [entry]
  (let [action (:action entry) admission (:admission action)]
    {:mission (:target action)
     :construction-kind :historical-repair-revalidation
     :selected-action (dissoc action :admission)
     :verification-id (:verification-id admission)
     :verification-artifact (:verification-artifact admission)
     :effect :awaiting-validation
     :production-successor-required? true}))

(defmethod construct-selected-action :want-cascade
  ;; A want cascade is constructed from its compiled digest
  ;; (construct-for-decision -> compiled-cascade-construction/construct): a
  ;; want click's :cascade-ready always carries :compiled-digest
  ;; (cascade-decision), so the runner attaches :compiled-cascade before
  ;; construction. Reaching this method means that digest is missing; before
  ;; shot 3 (box S2) such an entry fell to :default and was built from the
  ;; mission's lane patterns, none of them the bound cascade's. It throws, as
  ;; the construction phase's other guards do: the phase does not read a
  ;; returned map's :status, so a refusal map would pass as a construction.
  [entry]
  (throw (ex-info "A want cascade is constructed from its compiled digest"
                  {:outcome :construction-failed
                   :failure-stage :construction
                   :failure-kind :want-cascade-is-constructed-from-its-compiled-digest
                   :required-route :compiled-cascade-construction
                   :target (get-in entry [:action :target])
                   :cascade-id (get-in entry [:action :cascade-id])})))

(defmethod construct-selected-action :default
  [entry]
  (some-> (first (cascade/cascade-lane [entry] {:n 1 :budget 6}))
          (assoc :construction-kind :selected-policy
                 :selected-action (:action entry))))

(defn construct-for-decision
  "Construct only for the selected policy entry, never the pre-prior rank
  head. Dispatch by action type so meta-actions cannot masquerade as ordinary
  target-bearing mission actions."
  [entry]
  (if-let [compiled (:compiled-cascade entry)]
    (compiled-construction/construct entry compiled)
    (construct-selected-action entry)))

(defn- ground-cascade-policy-holes
  "Translate unfolded patterns to their declared, target-qualified outputs.
  An obligation ID is the EDN spelling of the existing [target fact] token,
  not a claim that a new repair-store obligation exists. Keep the token and
  interpretation receipt alongside it. Missing/ambiguous context stays invalid."
  [construction result]
  (let [action (:selected-action construction)
        target (:target action)
        precedence (:precedence construction)
        receipts (:interpretation-receipts construction)]
    (if (and (= :selected-cascade (:construction-kind construction))
             (map? result) (vector? (:policy-holes result)))
      (update result :policy-holes
              (fn [holes]
                (vec
                 (mapcat
                  (fn [{:keys [unfolded-pattern] :as hole}]
                    (let [matches (filter #(= (str (:id %)) unfolded-pattern)
                                          precedence)
                          pattern (when (= 1 (count matches)) (first matches))
                          receipt (get receipts (:id pattern))
                          outputs (:produces pattern)
                          grounded? (and (string? target) (seq target)
                                         (= target (:mission construction) (:target pattern))
                                         (map? (:construction-receipt construction))
                                         (map? (:source receipt))
                                         (string? (:reading receipt)) (seq (:reading receipt))
                                         (set? outputs) (seq outputs)
                                         (every? #(and (vector? %) (= 2 (count %))
                                                       (= target (first %))
                                                       (keyword? (second %)))
                                                 outputs))]
                      (if (and grounded? (not (contains? hole :obligation/id)))
                        (mapv (fn [token]
                                (assoc hole
                                       :obligation/id (pr-str token)
                                       :obligation/token token
                                       :obligation/source
                                       {:pattern/id (:id pattern)
                                        :interpretation-receipt receipt
                                        :construction-receipt (:construction-receipt construction)}
                                       :free (str "Unconstructed declared output " (pr-str token)
                                                  " from unfolded pattern " unfolded-pattern)
                                       :why (:reading receipt)))
                              (sort-by pr-str outputs))
                        [hole])))
                  holes))))
      result)))

(defn construction-wiring-result
  "Produce and classify fold wiring for a construction.  The optional port is
  for server-owned fold implementations and induced commissioning tests; its
  result is subject to the same gate."
  ([construction] (construction-wiring-result construction nil false))
  ([construction wiring-fn]
   (construction-wiring-result construction wiring-fn false))
  ([construction wiring-fn required?]
   (if (or (= :meta-algorithm-execution (:construction-kind construction))
           (get-in construction [:algorithm-contract :algorithm-id]))
     {:status :refused :reason :meta-algorithm-wrong-route
      :required-route :dedicated-meta-self-heal}
     (let [port-missing? (and required? (not (fn? wiring-fn)))
         repair-id (get-in construction [:repair-contract :repair-id])
         result0 (when-not port-missing?
                   (if wiring-fn
                     (wiring-fn construction)
                     (if (= :compiled-cascade (:construction-kind construction))
                       (:compiled-fold construction)
                       (if (and (= :selected-cascade (:construction-kind construction))
                              (seq (:interpretation-receipts construction)))
                       (fold-cascade/realize construction)
                       (let [result (or (:fold (close-loop/act-gate-from-lane-entry construction construction))
                                        (fold-classical/classical-fold (vec (:shown construction)) construction))]
                         (assoc result
                                :fold/route (if (= "semilattice-fold v1 (descent=BV.seq, co_app=BV.copar)"
                                                  (get-in result [:wiring :generated-by]))
                                              :semilattice :classical)
                                :fold/selection-reason :legacy-construction))))))
         result0 (if (nil? wiring-fn)
                   (let [grounded (ground-cascade-policy-holes construction result0)]
                     (if (= :cascade-interpretation (:fold/route grounded))
                       (fold-cascade/evaluate grounded)
                       grounded))
                   result0)
         ;; The classical fold can only name the patterns it could not fold.  A
         ;; stop-line construction additionally owns the real obligation that
         ;; makes each remainder actionable.  Enrich only the production fold;
         ;; injected folds remain unmodified so their contract violations are
         ;; observable at the gate.
         result (if (and (nil? wiring-fn) (map? result0) (seq repair-id)
                         (vector? (:policy-holes result0)))
                  (update result0 :policy-holes
                          (fn [holes]
                            (mapv (fn [{:keys [unfolded-pattern] :as hole}]
                                    (assoc hole
                                           :free (str "Unfolded repair pattern " unfolded-pattern)
                                           :why (str "Required by stop-line obligation " repair-id)
                                           :obligation/id repair-id))
                                  holes)))
                  result0)
         patterns (vec (:shown construction))
         validation (fold/validate-fold-output-v1 result)
         correspondence (fold/validate-fold-correspondence result patterns)
         refusal? (= :refusal (:fold/schema validation))
         output-digest (sha256 result)
         evidence {:fold-output result
                   :shape-validation
                   {:validator "futon2.aif.fold/validate-fold-output-v1"
                    :version (:validator/version validation)
                    :ok (:ok validation) :findings (vec (:findings validation))
                    :input-sha256 output-digest}
                   :correspondence-validation
                   {:validator "futon2.aif.fold/validate-fold-correspondence"
                    :version (:validator/version correspondence)
                    :ok (:ok correspondence) :findings (vec (:findings correspondence))
                    :cascade-sha256 (sha256 patterns)
                    :fold-output-sha256 output-digest}}]
     (merge evidence
            (cond
              port-missing?
              {:status :invalid :failure-kind :construction-wiring-port-missing
               :findings [{:finding :construction-wiring-port-missing
                           :message "Authenticated production construction requires the server-owned fold port"}]}
              (and (:ok validation) refusal?) {:status :refused}
              (and (:ok validation) (:ok correspondence))
              {:status :wired :wiring (:wiring result)}
              :else
              {:status :invalid
               :failure-kind (if (:ok validation) :fold-correspondence-invalid :fold-output-invalid)
               :findings (vec (concat (:findings validation) (:findings correspondence)))}))))))

(defn selection-enaction-record
  "Persist the comparison between the selected decision and the action that
  actually entered construction. A non-match refuses at this boundary: it is
  evidence of an unsanctioned action, not a result an effectful run may retain
  and continue past."
  [selected enacted evidence]
  (if (= selected enacted)
    {:verdict :match
     :selected selected
     :enacted enacted
     :evidence evidence}
    (throw (ex-info "Enacted action differs from selected action"
                    {:failure-kind :selection-enaction-divergence
                     :failure-stage :construction
                     :selected selected
                     :enacted enacted
                     :evidence evidence}))))

(defn- mission-for-decision [entry target & [repair-root]]
  (let [action (:action entry)]
    (cond
      (and (:repair/id action) (= target (str "T-" (:repair/id action))))
      (:finding (repair-discharge/bind-selected!
                 (or repair-root repair/default-root) action (:interpretation-receipts action)))

      (= :repair-machine-failure (:type action))
      (:repair-obligation action)

      (= :learn-action-class (:type action))
      {:id (str "capability-gap/" (name (:target-class action)))
       :type :capability-gap
       :target-class (:target-class action)
       :status :open
       :rationale (:rationale action)
       :required-transition
       {:from :not-addressable
        :to :proposable-and-executable}}

      (= :run-algorithm (:type action))
      {:id target
       :type :meta-algorithm
       :status :approved
       :procedure-source (str "holes/labs/" target ".md")
       :required-evidence [:started :completed :independently-verified]}

      ;; Work carriers are target-registry evidence, not action-type evidence.
      ;; A ticket selected through a cascade needs the same source-pinned entry
      ;; as one selected through :advance-ticket (run ede75c1a, 2026-11-04).
      (and (some? target) (str/starts-with? (str target) "T-"))
      (missions/ticket-entry (str target))
      ;; An excursion target is not a mission: mission-entry returns nil for
      ;; it, which starved cascade revision of a source path. Resolve it to
      ;; its real excursion doc entry (kind :excursion, real :source pin).
      (and (some? target) (str/starts-with? (str target) "E-"))
      (or (excursion-entry-for target) (mission-entry target))
      :else (mission-entry target))))

(defn- job-text [job] (task-execution/job-text job))
(defn- review-verdict [job] (task-execution/review-verdict job))

(defn- read-one-edn [s]
  (try
    (binding [*read-eval* false]
      (with-open [reader (java.io.PushbackReader.
                          (java.io.StringReader. s))]
        (let [value (edn/read {:eof ::eof} reader)
              trailing (edn/read {:eof ::eof} reader)]
          (when (and (not= ::eof value) (= ::eof trailing)) value))))
    (catch Throwable _ nil)))

(defn- artifact-member? [member]
  (and (map? member)
       (= #{:repo :commit} (set (keys member)))
       (string? (:repo member))
       (not (str/blank? (:repo member)))
       (string? (:commit member))
       (boolean (re-matches #"(?i)[0-9a-f]{7,40}" (:commit member)))))

(defn artifact-declaration
  "Parse the optional FULL_LOOP_ARTIFACTS line from AUTHOR-JOB and bind it to
  PLAN. Defects are evidence, not gates in this packet: every result is a typed
  declaration receipt for retention beside the otherwise unchanged job."
  [author-job plan]
  (let [plan-digest (:digest plan)
        ;; job-text joins several retained views of the same Agency reply.
        ;; Collapse an identical declaration repeated by those carriers while
        ;; retaining two different declarations as an unparseable defect.
        matches (->> (re-seq #"(?m)^FULL_LOOP_ARTIFACTS:[ \t]*(.*)\r?$"
                             (job-text author-job))
                     (map second) distinct vec)
        base {:schema :wm/artifact-declaration-v1
              :plan-digest plan-digest}]
    (if (empty? matches)
      (assoc base :status :absent)
      (let [members (when (= 1 (count matches)) (read-one-edn (first matches)))
            repos (when (vector? members) (mapv :repo members))
            allowed (set (map :repo (:allowed plan)))
            duplicates (when repos
                         (->> (frequencies repos)
                              (keep (fn [[repo n]] (when (> n 1) repo)))
                              sort vec))
            undeclared (when repos
                         (->> repos (remove allowed) distinct sort vec))]
        (cond
          (or (not= 1 (count matches))
              (not (vector? members))
              (not-every? artifact-member? members)
              (not= repos (vec (sort repos))))
          (assoc base :status :unparseable)

          (seq duplicates)
          (assoc base :status :duplicate-repo :members members
                 :duplicate-repos duplicates)

          (seq undeclared)
          (assoc base :status :undeclared-repo :members members
                 :undeclared-repos undeclared)

          :else
          (assoc base :status :present :members members))))))

(defn retain-artifact-declaration [author-job plan]
  (assoc author-job :artifact-declaration
         (artifact-declaration author-job plan)))

(defn- primary-artifact-repository [locators plan]
  (when-let [locator (some-> locators seq first val)]
    (let [named (:repo locator)
          allowed (mapv :repo (:allowed plan))
          by-name (group-by #(-> % io/file .getName) allowed)]
      (or (some #{named} allowed)
          (when (= 1 (count (get by-name (str named))))
            (first (get by-name (str named))))))))

(defn- preflight-artifact-declaration
  "Attach a corroborated binding set, or turn its typed author-response defect
  into retained declaration evidence so the existing bounded correction round
  can repair the answer before the ordinary artifact gate consumes it."
  [opts plan author-window-start-ms author-job]
  (if-not (= :present (get-in author-job [:artifact-declaration :status]))
    author-job
    (try
      (assoc author-job :artifact-binding-set
             (task-execution/fresh-artifact-binding-set
              opts plan author-window-start-ms author-job
              (:artifact-declaration author-job)))
      (catch clojure.lang.ExceptionInfo e
        (if-let [defect (:author-response-defect (ex-data e))]
          (-> author-job
              (assoc-in [:artifact-declaration :status] :corroboration-defect)
              (assoc-in [:artifact-declaration :defect] defect))
          (throw e))))))

(defn- author-verdict
  "Parse the author contract's terminal marker (line-anchored, first match —
  same conventions as review-verdict). The author prompt names REFUSE as a
  legal no-commit ending; a runner that cannot read it misfiles every typed
  refusal as a machine failure (attempt-020, 2026-07-16)."
  [job]
  (let [text (job-text job)
        [_ marker detail] (re-find #"(?m)^FULL_LOOP_AUTHOR:\s*(REFUSE-HARM|QUESTION|DONE|REFUSE)\b[ \t]*(.*)$"
                                   text)]
    (case marker
      "DONE" {:verdict :done :detail (str/trim (str detail))}
      "REFUSE" {:verdict :refuse :reason (str/trim (str detail))}
      "QUESTION"
      (if-let [question (read-one-edn (str/trim (str detail)))]
        (if (map? question)
          {:verdict :question :question question}
          {:verdict :question :question-error :unreadable-question})
        {:verdict :question :question-error :unreadable-question})
      "REFUSE-HARM"
      (try
        (let [claim (edn/read-string (str/trim (str detail)))]
          (if (map? claim)
            {:verdict :refuse-harm :claim claim}
            {:verdict :refuse-harm :claim-error :unreadable}))
        (catch Exception _
          {:verdict :refuse-harm :claim-error :unreadable}))
      {:verdict :unverifiable})))


(def ^:private feature-card-keys
  [:built :want-coverage :matches-intent? :things-to-try
   :fold-ref :proof-ref :reviewer-note])

(def ^:private feature-card-marker "FULL_LOOP_FEATURE_CARD:")
(def ^:private feature-card-durable-limit 200)

(defn- read-first-edn-form [payload]
  (with-open [reader (java.io.PushbackReader.
                      (java.io.StringReader. payload))]
    (edn/read {:eof nil} reader)))

(defn- summary-feature-card
  "Fast path: the card led the reply and closed within the legacy 200-char
  summary window."
  [job]
  (let [text (:result-summary job)]
    (when (and (string? text)
               (str/starts-with? text feature-card-marker))
      (let [end (min (count text) feature-card-durable-limit)
            payload (subs text (count feature-card-marker) end)]
        (try
          (when-let [card (read-first-edn-form payload)]
            {:card card :source :text})
          (catch Exception _ nil))))))

(defn- result-feature-card
  "Line-anchored search over the job's complete durable reply. Agency stores
  the full reply in :result (capped at 8000 at finalize) and serves it on the
  jobs GET; only the author's own reply payload is searched — terminal
  messages and event prose are not — so a marker quoted there cannot
  masquerade as the card. Line anchoring keeps a marker quoted mid-sentence
  from matching."
  [job]
  (let [text (str (:result job))]
    (when-not (str/blank? text)
      (let [m (re-matcher #"(?m)^FULL_LOOP_FEATURE_CARD:" text)]
        (when (.find m)
          (try
            (when-let [card (read-first-edn-form (subs text (.end m)))]
              {:card card :source :result})
            (catch Exception _ nil)))))))

(defn- events-feature-card
  "Last extraction fallback: the author's own text EVENTS, each checked for the
  marker at its start.

  Agency concatenates the author's separate text blocks into :result with NO
  separator, so a card that DID begin its own reply block can end up abutting
  the previous block's last word — measured on canary-de75cee9, where :result
  reads \"...doing it precisely:FULL_LOOP_FEATURE_CARD: {...}\". The
  line-anchored search over :result then cannot match, and the run is reported
  :marker-not-at-durable-prefix, which says the author put prose before the
  marker. The author did put prose before it, but in an EARLIER block; the
  concatenation is what destroyed the line boundary, so the diagnosis blamed
  the wrong layer and an extractable card was thrown away.

  This does NOT widen the gate. The marker must still begin its block — a
  marker quoted mid-sentence inside an event never matches, exactly as line
  anchoring intends — and only the author's own :text events are read, never
  terminal messages or tool prose."
  [job]
  (some (fn [event]
          (when (= "text" (str (:type event)))
            (let [text (str/triml (str (:text event)))]
              (when (str/starts-with? text feature-card-marker)
                (try
                  (when-let [card (read-first-edn-form
                                   (subs text (count feature-card-marker)))]
                    {:card card :source :events})
                  (catch Exception _ nil))))))
        (:events job)))

(defn- text-feature-card [job]
  ;; :result-summary is a 220-char whitespace-collapsed digest and truncates
  ;; any card whose closing brace falls past the window — attempt-051's valid
  ;; card failed exactly there (2026-07-25), and its cure round failed on
  ;; prose preceding the marker. Prefer the summary fast path, then fall back
  ;; to the complete durable :result; report the legacy typed reasons only
  ;; when no parseable card exists on either path.
  (or (summary-feature-card job)
      (result-feature-card job)
      (events-feature-card job)
      (let [summary (:result-summary job)]
        (cond
          (and (str/blank? summary) (str/blank? (str (:result job))))
          {:reason :missing-marker :source :text}

          (not (str/starts-with? (str summary) feature-card-marker))
          {:reason :marker-not-at-durable-prefix :source :text}

          :else
          {:reason :truncated-or-over-durable-limit :source :text}))))

(defn- observation-shaped-step? [step]
  (when (string? step)
    (when-let [arrow (str/index-of step "->")]
      (and (not (str/blank? (subs step 0 arrow)))
           (not (str/blank? (subs step (+ arrow 2))))))))

(defn- feature-card-validation [job]
  (let [{:keys [card source] :as candidate}
        (if (contains? job :feature-card)
          {:card (:feature-card job) :source :structured}
          (text-feature-card job))
        invalid (fn [reason] {:reason reason :source source})]
    (cond
      (:reason candidate) candidate
      (not (map? card)) (invalid :card-must-be-a-map)
      (not (and (string? (:built card))
                (not (str/blank? (:built card)))))
      (invalid :built-must-be-a-nonblank-string)
      (not (and (string? (:want-coverage card))
                (not (str/blank? (:want-coverage card)))))
      (invalid :want-coverage-must-be-a-nonblank-string)
      (not (instance? Boolean (:matches-intent? card)))
      (invalid :matches-intent-must-be-boolean)
      (not (and (sequential? (:things-to-try card))
                (seq (:things-to-try card))))
      (invalid :things-to-try-must-be-nonempty)
      (not-every? observation-shaped-step? (:things-to-try card))
      (invalid :things-to-try-must-be-observation-shaped)
      :else
      {:card (-> (select-keys card feature-card-keys)
                 (update :things-to-try vec))
       :source source})))

(defn- valid-feature-card [job]
  (:card (feature-card-validation job)))

(defn- raw-feature-card
  "The card map the reply carries, without requiring it to satisfy the
  full feature-card schema.  The refusal classifier reads only the
  already-satisfied wording and :proof-ref from the card; a card missing
  :matches-intent? or :things-to-try still reports truthfully that the
  want already holds, and pinning the schema here condemned such cards
  (injury 2aef7e0c: the card named an existing :proof-ref commit and the
  classifier never read it)."
  [job]
  (let [candidate (if (contains? job :feature-card)
                    {:card (:feature-card job)}
                    (text-feature-card job))
        card (:card candidate)]
    (when (map? card) card)))

(defn- already-satisfied-card?
  "The author's feature card states the want already holds: :want-coverage
  or :built saying it is already true/satisfied/landed (click 14: {:built
  \"none: PSR already landed\" :want-coverage \"already true\"}). The card is
  the reply grammar the author prompt already asks for; no new marker.
  The separator may be a hyphen or underscore: the author prompt's own
  token is :already-satisfied-at-base-head, and run 2026-10-27-8c8ee35f
  closed :invalid-author-refusal because only whitespace was accepted.
  \"holds\" also accepts \"hold\": click wm-click-1d974b05 closed
  :invalid-author-refusal on \"checks already hold verbatim\".  Lean:
  DarkTower.WarMachine.AlreadySatisfiedLabel (mathlib4 b8dcec8fc0)."
  [card]
  (boolean (some (fn [k]
                   (let [v (str (get card k))]
                     (and (not (str/blank? v))
                          (re-find #"(?i)already[\s_-]+(true|satisfied|holds?|landed|met|done)" v))))
                 [:want-coverage :built])))

(defn- already-satisfied-report?
  "The REFUSE detail itself reports the want already holds (injury
  2aef7e0c, run 2026-10-27-39eb74f5: \\\"all twelve reviewed completion
  checks are already satisfied ... at base head 09a7cb8d\\\").  The report
  is not required to live in a feature card; the card is one carrier of
  the already-satisfied wording, and the REFUSE marker line is another.
  Same wording tokens as already-satisfied-card?."
  [refuse-detail]
  (and (string? refuse-detail)
       (not (str/blank? refuse-detail))
       (boolean (re-find #"(?i)already[\s_-]+(true|satisfied|holds?|landed|met|done)"
                         refuse-detail))))

(defn- commit-exists-in?
  "True when SHA names an existing commit in REPO (git cat-file)."
  [repo sha]
  (and (string? sha) (string? repo) (not (str/blank? repo))
       (not (str/blank? sha))
       (zero? (:exit (git repo "cat-file" "-e" (str sha "^{commit}"))))))

(defn author-refusal-classification
  "PROOF-2b (click 14, tick-run-record-2026-09-30-1790742487): the typed
  classification of an author's REFUSE. The author answered correctly — a
  feature card stating the want already holds and :artifact-ref naming the
  commit that made it hold (futon7 891001d) — but the old logic read only
  the verdict and closed :invalid-author-refusal with a repair finding.
  Reporting already-satisfied work, naming the commit that made it hold, is
  a valid answer:
    card says already + a commit that EXISTS (cat-file in the named repo,
      else find-commit-repo over the primary repos) ->
      {:outcome :already-satisfied :grounded-commit {:repo .. :sha ..}};
    a typed reason and no :proof-ref on the card -> :guardrail-refusal
      (L5-25: the Agency-extracted ref is prose, not the author's claim;
      OrdinaryRefusalProseRef.lean);
    anything else — including already-true with no commit, a commit
      that does not exist, or a refusal whose card names a :proof-ref —
      -> :invalid-author-refusal (as before).
  EXISTS-FN is the injectable commit check ([repo sha] -> boolean) so tests
  stub the git call; REPO names where to look when the job does not."
  ([job] (author-refusal-classification job nil nil false (production-harm-world)))
  ([job repo] (author-refusal-classification job repo nil false (production-harm-world)))
  ([job repo exists-fn]
   (author-refusal-classification job repo exists-fn false (production-harm-world)))
  ([job repo exists-fn repository-required?]
   (author-refusal-classification job repo exists-fn repository-required?
                                  (production-harm-world)))
  ([job repo exists-fn repository-required? harm-world]
   (let [{:keys [verdict reason claim claim-error question question-error]} (author-verdict job)
         artifact-ref (:artifact-ref job)
         exists-fn (or exists-fn commit-exists-in?)]
     (cond
       (= :question verdict)
       {:outcome :author-question
        :question question
        :question-error question-error}

       (= :refuse-harm verdict)
       (if claim-error
         {:outcome :invalid-author-refusal
          :harm-refusal {:status :refused :reason claim-error}}
         (let [matched (harm-rules/match (harm-rules/load-rules) claim harm-world)]
           (if (= :matched (:status matched))
             {:outcome :harm-declined
              :harm-match {:rule (:rule matched)
                           :declined-action (:declined-action claim)
                           :declined-action-digest (:declined-action-digest matched)}}
             {:outcome :invalid-author-refusal :harm-refusal matched})))
       (= :refuse verdict)
       (let [card (raw-feature-card job)
             already? (or (and card (already-satisfied-card? card))
                          (already-satisfied-report? reason))
             ;; Agency extracts the first ref-like text from an answer.  A
             ;; sha-shaped extracted ref is tried first, but a sha that names
             ;; no existing commit in any primary repository is not evidence
             ;; (injury 2aef7e0c): the card's :proof-ref sha is then tried as
             ;; the grounded commit.  Only a candidate that EXISTS grounds.
             ;; This is the repairedClassifier order in
             ;; AlreadySatisfiedArtifactRefSeam.
             artifact-sha (when (string? artifact-ref)
                            (re-find #"\b[0-9a-f]{7,40}\b" artifact-ref))
             proof-sha (when (and card (string? (:proof-ref card)))
                         (re-find #"\b[0-9a-f]{7,40}\b" (:proof-ref card)))
             candidates (distinct (remove nil? [artifact-sha proof-sha]))
             ;; The Agency-extracted ref is prose-first text, not the
             ;; author's typed claim; it grounds only in the repository the
             ;; author was dispatched to.  The card's :proof-ref is the
             ;; author's explicit claim and keeps the full search
             ;; (dispatched repo, then the primary repositories).
             find-artifact (fn [sha]
                             (when (and repo (exists-fn repo sha)) repo))
             find-proof (fn [sha]
                         (if repository-required?
                           (when (and repo (exists-fn repo sha)) repo)
                           (or (when repo
                                 (when (exists-fn repo sha) repo))
                               (some (fn [r] (when (exists-fn r sha) r))
                                     ;; Prefer canonical checkouts over
                                     ;; linked worktrees: a worktree shares
                                     ;; the object store, and grounding
                                     ;; reports the primary repository's
                                     ;; name, not a scratch worktree's.
                                     (sort-by (fn [r]
                                                (if (.isDirectory
                                                      (io/file (str r) ".git"))
                                                  0 1))
                                              (primary-repos))))))
             find-grounded (fn [sha prefer]
                             (if (= :artifact prefer)
                               (find-artifact sha)
                               (find-proof sha)))
             grounded-commit (some (fn [sha]
                                     (when-let [found
                                                (find-grounded
                                                  sha
                                                  (if (and card
                                                           (= sha artifact-sha)
                                                           (not= sha proof-sha))
                                                    :artifact
                                                    :proof))]
                                       {:repo (.getName (io/file (str found)))
                                        :sha sha}))
                                   candidates)]
         (cond
           (and already? grounded-commit)
           {:outcome :already-satisfied :grounded-commit grounded-commit}

           ;; already-true with NO existing commit named: a claim without
           ;; evidence
           already? {:outcome :invalid-author-refusal}

           ;; L5-25 (click wm-click-8ed79a0b, run 2026-11-01-0e6ff636): the
           ;; author's typed claim is the card; the Agency-extracted ref is
           ;; prose (the base HEAD or the mission file the author says it
           ;; inspected).  A refusal whose card names no :proof-ref claims
           ;; no artifact, whatever the prose mentions.  Lean:
           ;; DarkTower.WarMachine.OrdinaryRefusalProseRef repairedGuardrail
           ;; (mathlib4 darktower).
           (and (not (str/blank? reason))
                (nil? proof-sha))
           {:outcome :guardrail-refusal :refusal-reason reason}

           :else {:outcome :invalid-author-refusal}))))))

(defn- checked-author-question
  [target mission {:keys [question question-error]}]
  (cond
    question-error
    {:status :refused :reason question-error}

    (not (map? (:source mission)))
    {:status :refused :reason :source-pin-absent}

    (not (and (string? (get-in mission [:source :path]))
              (string? (get-in mission [:source :sha256]))))
    {:status :refused :reason :source-pin-absent}

    :else
    (try
      (let [source-pin (:source mission)
            source-bytes (String. (Files/readAllBytes
                                   (.toPath (io/file (:path source-pin))))
                                  "UTF-8")]
        (c2-question/question-carrier target source-bytes source-pin question nil))
      (catch Throwable e
        {:status :refused
         :reason :source-unavailable
         :error-class (.getName (class e))}))))

(defn- publish-author-question!
  [brief-root checked]
  (if-not (= :carrier (:status checked))
    {:status :not-published :reason :question-not-carrier}
    (try
      (let [carrier (:carrier checked)
            receipt (brief/queue-c2-question! brief-root carrier)]
        (if (and (= (:question-digest carrier) (:question-digest receipt))
                 (brief/c2-receipt-valid? receipt))
          receipt
          {:status :failed :reason :brief-receipt-invalid}))
      (catch Throwable e
        {:status :failed
         :reason :brief-publication-threw
         :error-class (.getName (class e))
         :error-message (.getMessage e)}))))

(defn throw-if-author-refused!
  "Shared HEAD movement cannot establish an artifact for a refusing author,
  so a refusal never continues the build. The typed classification
  (author-refusal-classification) decides how it closes: a card-stated
  already-satisfied want naming an EXISTING commit closes
  :already-satisfied with that commit as the grounded commit (click 14);
  a reasoned refusal with no artifact claim is the guardrail refusal; a
  contradictory or unsupported claim stays :invalid-author-refusal."
  ([author-job target stage]
   (throw-if-author-refused! author-job target stage nil brief/default-root))
  ([author-job target stage mission]
   (throw-if-author-refused! author-job target stage mission brief/default-root))
  ([author-job target stage mission brief-root]
  (let [correction-repository
        (or (get-in author-job [:author-response-corrections 0 :binding :repository])
            (get-in author-job [:unmeasured-claim-correction :binding :repository]))
        ;; A correction carries the repository it was dispatched to in its
        ;; immutable binding.  Do not let its refusal search another primary
        ;; repository: that would turn an existing but unrelated artifact into
        ;; evidence for this correction.  Legacy author refusals retain their
        ;; existing fallback search when no correction record is present.
        classification (author-refusal-classification
                        author-job
                        (or correction-repository
                            (get-in author-job [:artifact-binding :repo]))
                        nil
                        (some? correction-repository))]
    (when classification
    (case (:outcome classification)
      :author-question
      (let [checked (checked-author-question target mission classification)
            brief-receipt (publish-author-question! brief-root checked)]
        (throw (ex-info "Author reported a cited ambiguity in the mission text"
                        {:outcome :author-question
                         :failure-kind :author-question
                         :failure-stage stage
                         :target target
                         :c2/question checked
                         :c2/brief-receipt brief-receipt
                         :author-job author-job})))
      :harm-declined
      (throw (ex-info "Author declined an action matching an approved harm rule"
                      {:outcome :harm-declined
                       :failure-kind :harm-declined
                       :failure-stage stage
                       :harm-match (:harm-match classification)
                       :target target :author-job author-job}))
      :guardrail-refusal
      (throw (ex-info "Author refused with a typed reason"
                      {:outcome :guardrail-refusal
                       :failure-kind :guardrail-refusal
                       :failure-stage stage
                       :refusal-reason (:refusal-reason classification)
                       :target target :author-job author-job}))
      :already-satisfied
      (throw (ex-info "Author reported the want already satisfied by an existing commit"
                      {:outcome :already-satisfied
                       :failure-kind :already-satisfied
                       :failure-stage stage
                       :grounded-commit (:grounded-commit classification)
                       :target target :author-job author-job}))
      (throw (ex-info "Author refusal lacks a reason or claims an artifact"
                      {:outcome :build-failed
                       :failure-kind :invalid-author-refusal
                       :failure-stage stage
                       :target target :author-job author-job})))))))

(defn- review-execution-gate [files job]
  (task-execution/review-execution-gate files job))

(defn independent-review-evidence [files job]
  (task-execution/independent-review-evidence files job))

(defn- reviewer-note [job]
  (or (:reviewer-note job)
      (some-> (re-find #"(?m)^FULL_LOOP_REVIEWER_NOTE:\s*(.+)$"
                       (job-text job))
              second
              str/trim
              not-empty)))

(defn- existing-file-ref [repo ref]
  (when-not (str/blank? (str ref))
    (let [file (io/file (str ref))
          resolved (if (or (.isAbsolute file) (nil? repo))
                     file
                     (io/file repo (str ref)))]
      (when (.isFile resolved) (.getPath resolved)))))

(defn- mission-fold-candidate [mission entry]
  (when-let [mission-path (or (:path mission)
                              (get-in entry [:action :mission-path]))]
    (let [mission-path (str mission-path)]
      (when (str/ends-with? mission-path ".md")
        (str/replace mission-path #"\.md$" ".executed.edn")))))

(defn- feature-artifact-refs [repo files mission entry card]
  (let [fold-ref (some #(existing-file-ref repo %)
                       [(:fold-ref card)
                        (mission-fold-candidate mission entry)])
        proof-candidates
        (concat [(:proof-ref card)
                 (:proof-ref mission)
                 (:logic-witness mission)
                 (:witness-path mission)]
                (filter #(re-find #"(?i)(?:proof|witness|darktower).*\.(?:edn|clj|lean)$"
                                  (str %))
                        files))
        proof-ref (some #(existing-file-ref repo %) proof-candidates)]
    {:fold-ref fold-ref :proof-ref proof-ref}))

(defn- grounded-feature-card
  [repo files mission entry author-job review-job]
  (when-let [card (valid-feature-card author-job)]
    (let [{:keys [fold-ref proof-ref]}
          (feature-artifact-refs repo files mission entry card)
          note (reviewer-note review-job)]
      (cond-> (dissoc card :fold-ref :proof-ref :reviewer-note)
        fold-ref (assoc :fold-ref fold-ref)
        proof-ref (assoc :proof-ref proof-ref)
        note (assoc :reviewer-note note)))))

(declare deferred-completion-job-id resolve-build resolve-target-build)

(defn- prompt-findings [stop-lines]
  (mapv (fn [finding]
          (assoc (select-keys finding
                              [:repair/id :repair/class :attempt-id
                               :failed-commit :review-verdict :review-text
                               :target :failure-kind :failure-stage :failure-outcome :failure-error
                               :discharge-contract])
                 :failure-job-id (deferred-completion-job-id finding)))
        stop-lines))

(defn- prompt-selected-action [action]
  (cond-> (select-keys action
                       [:type :target :mission-path :target-class :proposer-id
                        :pattern-title :pattern-summary :evidence-ids])
    (:repair-obligation action)
    (assoc :repair-obligation
           (first (prompt-findings [(:repair-obligation action)])))))

(defn- prompt-construction [construction]
  (cond-> (select-keys construction
                       [:construction-kind :capability-contract
                        :actuation-contract :repair-contract :shown :semilattice
                        :operational-plan])
    (:selected-action construction)
    (assoc :selected-action
           (prompt-selected-action (:selected-action construction)))))

(defn- evidence-deposit-instruction
  ([role evidence-dir author reviewer]
   (evidence-deposit-instruction role evidence-dir author reviewer false))
  ([role evidence-dir author reviewer measured-acquisition?]
   (evidence-deposit-instruction role evidence-dir author reviewer measured-acquisition? nil))
  ([role evidence-dir author reviewer measured-acquisition? target]
  (when evidence-dir
    (str "\nDEPOSIT INSTRUCTION ("
         (if measured-acquisition?
           "REQUIRED FOR THIS MEASURED ATTEMPT"
           "optional for ordinary attempts; required for a close intended for measured-A observation")
         "):\n"
         "DIRECTORY: " evidence-dir "\n"
         "Use flat one-form EDN files only; create no subdirectories. Files are the records; do not echo them in your reply.\n"
         "Only the schemas named below are accepted as EDN records. Do not invent a run-record, summary, report, or other schema: "
         "retain command output as stdout/stderr companion bytes referenced by a :wm/limb-receipt-v1.\n"
         (case role
           :author
           (str "AUTHOR " author " may deposit one actual-command receipt per discharged limb:\n"
                ":wm/limb-receipt-v1 keys [:schema :repair/id :limb :command :exit :stdout-sha256 :stderr-sha256 :recorded-at]. "
                "Those eight keys are required; only :stdout-file and :stderr-file are optional. No other keys are accepted. "
                ":limb MUST be a keyword naming the checked limb (for example :ticket-acceptance-check), not a pattern id, occurrence vector, or prose.\n"
                "Put checkout SHA, parsed counts, and other command facts in the retained stdout companion, not as extra receipt keys.\n"
                "Write stdout/stderr bytes to flat companion files and reference them with :stdout-file/:stderr-file.\n"
                ;; Ladder 02 (wm-click on run 2026-11-12, attempt-002): an approved,
                ;; working implementation refused at close because its receipt named
                ;; :stdout-file but not :stderr-file, leaving an empty .stderr.txt to
                ;; be parsed as EDN. deposit-preflight runs the real admission seam
                ;; and flags exactly that file; nothing asked the author to run it.
                "Before replying, check the deposit with the machine's own admission seam: in the futon2 checkout run "
                "`clojure -M -m futon2.aif.deposit-preflight " evidence-dir " <the :repair/id in your receipt>`. "
                "It must exit 0. If it prints :WOULD-REFUSE, fix the file marked :culprit? true and run it again.\n"
                "For a repair target, capture its immutable ORIGINAL obligation record bytes under data/wm-repair-obligations/ as :before and the DERIVED-STATE readback record as :after (repair-derived-state output bytes; still :open is honest, but capture the readback record, never a second copy of the finding -- identical before/after bytes refuse :revision-unchanged, which orphaned cohort-54 attempt-001).\n"
                "Name that :wm/entity-revision-pair-v1 file subject-*.edn and set :entity/id to the exact selected repair id.\n"
                "Source-file revision pairs are supporting evidence: name them supporting-*.edn and use the source artifact id. Both roles use keys [:schema :entity/id :before :after :dimensions].\n"
                (when measured-acquisition?
                  (str "MEASURED-ONLY ADDITION: for EVERY repair id under data/wm-repair-obligations/resolutions/ whose resolution embeds a :successor-relation, also deposit a supporting-resolved-*.edn revision pair with :entity/id set to THAT repair id (:before = its findings/ bytes, :after = its resolutions/ bytes; supporting-* naming because it is not the selected target). These retained-store captures are observation evidence for the later boundary; they cannot be reconstructed after the cutoff.\n")))
           :reviewer
           ;; A key list alone was not enough: on 2026-09-21 (run
           ;; 2026-09-21-1790033693) a fresh reviewer seat wrote :decision
           ;; :approve, nested :explanation under a map-valued :evidence and
           ;; used its own :entity/id, and the close refused a grounded change
           ;; as :explanation-invalid. Give the exact shape.
           (str "REVIEWER " reviewer " (not author " author
                ") deposits the same-target standing decision.\n"
                (handoff/prompt-block
                 (limb-evidence/standing-decision-contract target reviewer author))))
         "Any invalid deposit refuses the whole close: deposit carefully or not at all.\n"
         "EVERY non-EDN file must be referenced by exactly one record's :file/:stdout-file/:stderr-file field; an unreferenced byproduct (cohort-55 attempt-003: a stray derived.stderr) is parsed as EDN, fails, and refuses the whole close.\n"))))

(defn- vector-enacted-step-pattern
  "enacted-step-pattern on an action whose precedence is read as the legacy
   vector of patterns (every action but a want cascade)."
  [action]
  (let [precedence (vec (:precedence action))
        head (first precedence)
        head-id (:id head)
        enacted-steps (get-in action [:enacted-steps])
        recorded (get enacted-steps head-id)]
    (if (and (some? recorded)
             (not (:absent recorded))
             (some #(= recorded (:id %)) precedence))
      {:pattern (first (filter #(= recorded (:id %)) precedence))
       :enacted-step {:id recorded :source :recorded-decision}}
      {:pattern head
       :enacted-step {:id (some-> head :id)
                      :source :chain-head-fallback
                      :reason (cond
                                (nil? enacted-steps) :no-recorded-enacted-steps
                                (nil? recorded) :no-entry-for-head
                                ;; the decision recorded why no step was
                                ;; enabled (policy/enacted-step-of)
                                (:absent recorded) (:absent recorded)
                                :else :recorded-step-not-in-precedence)}})))

(defn- enacted-step-pattern
  "⟨1⟩6 (dispatch reads the ENACTED step): the pattern in ACTION's
   :precedence whose :id equals the enacted-step id the DECISION recorded
   for this candidate's chain head — read from the recorded
   :enacted-steps, never recomputed here. Falls back to the chain head
   with a typed reason when the decision carries no entry for this head or
   names a step outside this candidate's precedence. Never throws, never
   gates.

   A want cascade (:kind :want-cascade) has no enacted step: its click asks
   the author for every compiled step at once, and which tokens its close
   checks is not settled (box R16). Its precedence is a co-apply map, not a
   vector with a head, so it gets no pattern and a named absence listing its
   units (shot 4, box S3, 2b). vector-enacted-step-pattern still iterates
   :precedence directly: reading it through learning-trial/patterns-of would
   change it for a nil precedence (typed absent instead of []) and for a
   map precedence on any other kind of action."
  [action]
  (let [action (or (:selected-action action) action)]
    (if (= :want-cascade (:kind action))
      (let [units (learning-trial/pattern-ids-of (:precedence action))]
        {:pattern nil
         :enacted-step {:status :absent
                        :source :want-cascade
                        :reason :want-cascade-asks-every-compiled-step
                        :units (if (= :present (:status units)) (:ids units) units)}})
      (vector-enacted-step-pattern action))))

(defn- selected-want-locator-block
  "UNTICKED-WORK-UNSEEN (runs d5b9b513, c5590f95): the author prompt showed
   the compiled completion checks but never the SELECTED WANTS' measurement
   locators, so an author could land real, reviewed work and leave every
   mission checkbox unticked — every want then measured false and the
   machine saw no want movement. This block states, per selected want, the
   exact locator it is measured against (for C4, the mission checkbox line
   in its ticked form) and the tick contract: tick only wants the commit
   truly satisfies, in the same commit, in the target repository."
  [locators repository-plan]
  (when (and (map? locators) (seq locators))
    (str "SELECTED WANTS (what this run is measured on):\n"
         "Repository-plan digest: " (pr-str (:digest repository-plan)) "\n"
         "Each want below is measured against its exact locator in the commit you "
         "deliver. A C4 want is TRUE only when the named file in its LOCATOR "
         "REPOSITORY contains the exact declaration line in its TICKED form at "
         "that commit. When your commit truly completes a want, tick exactly that "
         "checkbox line, in the SAME commit in that repository as the work. Tick ONLY wants your commit truly "
         "satisfies: a tick with no demonstrated work stays :checkbox-only (the "
         "two-instrument rule needs the tick plus this run's demo receipt), and "
         "an unsupported tick fails review. Grounded work with its box left "
         "unticked measures false, and the run records no want movement.\n"
         (clojure.string/join
          "\n"
          (for [[want locator] (sort-by pr-str locators)]
            (str "  [repo " (pr-str (:repo locator)) "] " (pr-str want) " — "
                 (case (:class locator)
                   :C4 (str "C4 checkbox in " (:path locator) ": \""
                            (:decl locator) "\"")
                   :C3 (str "C3 path-exists: " (:path locator))
                   (str "class " (pr-str (:class locator)) " at "
                        (pr-str (:path locator)))))))
         "\n")))

(defn- acceptance-criterion-block
  "PROOF-wm-works ⟨1⟩6 (claude-5 ruling): the dispatch states the acceptance
   criterion VERBATIM. For the SELECTED candidate: each declared produced
   token with its locator (kind, exact path; for C4 the exact required
   declaration head and the line-initial rule), and the target's own
   acceptance locator (cascade-sources/acceptance-of — never restated by
   hand). A candidate whose locators cannot be rendered still dispatches:
   the block is typed-absent with a reason. Nothing here is a gate."
  [{:keys [action]}]
  (try
    (let [;; A :compiled-cascade construction's criteria are its reviewed
          ;; compiled completion checks, rendered verbatim by cascade-plan
          ;; (with both digests).  Typed-absent when the compiled plan is
          ;; absent or malformed; never silently rendered as complete.
          entry action]
      (if (cascade-plan/compiled-cascade? entry)
        (cascade-plan/compiled-completion-criteria-text entry)
        (let [;; Initial dispatch supplies the construction/cascade entry, whose
              ;; executable action lives under :selected-action. Revision prompts
              ;; supply the action directly. Normalize both at this boundary so a
              ;; produced token can never be rendered as [nil token].
              action (or (:selected-action action) action)
              target (:target action)
          ;; ⟨1⟩6: the ENACTED step, read from the recorded decision's
          ;; :enacted-steps (threaded onto the action by
          ;; construct-selected-action); typed fallback to the head.
          {:keys [pattern enacted-step]} (enacted-step-pattern action)
          first-action pattern
          ;; the live qualifier produces [target token] pairs; hand-built
          ;; entries may carry bare tokens — handle both
          produced (vec (sort-by pr-str (map (fn [tok] (if (vector? tok) (second tok) tok))
                                             (:produces first-action))))
          sources (cascade-sources/load-declared)
          render-locator (fn [token locator]
                           (str "  " (pr-str token) " — "
                                (case (:class locator)
                                  :C3 (str "C3 path-exists: the file " (:path locator)
                                           " must exist in the repository")
                                  :C4 (str "C4 declaration-head: the file " (:path locator)
                                           " must contain the exact head \"" (:decl locator)
                                           "\" at the start of a line")
                                  (str "unsupported locator class " (:class locator)))))
          produced-lines (when (seq produced)
                           (for [token produced
                                 :let [qualified (if (vector? token) token [target token])
                                       bare (if (vector? token) (second token) token)
                                       locator (get-in sources [:locators target bare])]]
                             (if (map? locator)
                               (render-locator qualified locator)
                               (str "  " (pr-str qualified)
                                    " — LOCATOR NOT DECLARED: the token has no locator in the source"))))
          acceptance (cascade-sources/acceptance-of target)
          acceptance-line (when acceptance
                            (render-locator [target (:token acceptance)] (:locator acceptance)))
          ;; A want cascade has no enacted step and so no declared products
          ;; here (enacted-step-pattern); say so by name rather than render
          ;; it as a step that declared nothing.
          want-cascade? (= :want-cascade (:source enacted-step))]
      (cond
        (and want-cascade? (not acceptance-line))
        {:status :absent :reason (:reason enacted-step)}

        (or (seq produced-lines) acceptance-line)
        (str "ACCEPTANCE CRITERIA (the tests your work will be measured against):\n"
             ;; the step this criterion belongs to, and where it came from
             "Criterion step: " (pr-str enacted-step) "\n"
             (when want-cascade?
               (str "Declared produced tokens: none read. A want cascade has no single "
                    "enacted step; which tokens its close checks is not settled (box R16).\n"))
             (when (seq produced-lines)
               (str "Your action's declared produced tokens, measured at the after-revision:\n"
                    (clojure.string/join "\n" produced-lines) "\n"))
             (when acceptance-line
               (str "The target's own acceptance declaration:\n" acceptance-line "\n")))

        :else
        {:status :absent :reason :no-renderable-criteria}))))
    (catch Exception e
      {:status :absent :reason :criterion-rendering-failed :message (.getMessage e)})))

(defn- co-apply-product-census
  "The compiled co-apply shape's closure census. The co-applied patterns
  are ONLY the entries whose ids the recorded :units names, and the shape
  must be internally coherent: every unit has a pattern entry, no pattern
  sits outside the unit census, and :units is a real list of ids. Returns
  {:status :ok :produced products} (the union of the co-applied patterns'
  own :produces) or {:status :malformed :reason k :evidence m} with a typed
  reason. Malformed claims nothing verifiable -- the caller records honest
  progress rather than closure credit (codex-11 review of 0bb9f6a4b,
  2026-10-22: an empty or incoherent compiled map must never fall through
  to the legacy declare-nothing outcome)."
  [co-apply]
  (cond
    (not (map? co-apply))
    {:status :malformed :reason :co-apply-not-a-map :evidence {:co-apply co-apply}}
    (not (and (sequential? (:units co-apply)) (seq (:units co-apply))))
    {:status :malformed :reason :co-apply-units-missing-or-empty
     :evidence {:units (:units co-apply)}}
    (not (map? (:patterns co-apply)))
    {:status :malformed :reason :co-apply-patterns-not-a-map
     :evidence {:patterns (:patterns co-apply)}}
    :else
    (let [units (set (:units co-apply))
          pattern-ids (set (keys (:patterns co-apply)))
          unit-without-pattern (seq (cset/difference units pattern-ids))
          pattern-outside-census (seq (cset/difference pattern-ids units))
          bad-pattern-shape
          (seq (for [[id p] (:patterns co-apply)
                     :when (let [prod (:produces p)]
                             (or (not (map? p))
                                 (and (some? prod)
                                      (or (string? prod)
                                          (not (coll? prod))))))]
                 id))]
      (cond
        unit-without-pattern
        {:status :malformed :reason :co-apply-unit-without-pattern
         :evidence {:units-without-patterns (vec unit-without-pattern)}}
        pattern-outside-census
        {:status :malformed :reason :co-apply-pattern-outside-unit-census
         :evidence {:patterns-outside-census (vec pattern-outside-census)}}
        bad-pattern-shape
        {:status :malformed :reason :co-apply-pattern-malformed
         :evidence {:pattern-ids (vec bad-pattern-shape)}}
        :else
        {:status :ok
         :produced (vec (mapcat #(vec (or (:produces %) []))
                                (vals (:patterns co-apply))))}))))

(defn- want-click?
  "Item 26 slice B1 marker: SELECTION-JUDGMENT carries :want-holes and its
  :selected-action is the closed MISSION-ACTION by identity digest. It never
  infers a want action from token shape. A resumed click's judgment is the
  repair click's, so the marker fails there (slice B2)."
  [selection-judgment selected-action mission-action]
  (and (contains? selection-judgment :want-holes)
       (map? selected-action)
       (map? mission-action)
       (= (identity/digest selected-action)
          (identity/digest mission-action))))

(defn parse-author-want-report
  "Read the author's one-row-per-want terminal report. Reached rows remain
  claims for locator/demo verification; blocked rows feed the existing want
  accounting boundary, which verifies their source hashes and census."
  [author-text]
  (let [prefix "FULL_LOOP_WANT:"]
    (->> (str/split-lines (str author-text))
         (keep (fn [line]
                 (when (str/starts-with? line prefix)
                   (try
                     (let [row (edn/read-string (str/trim (subs line (count prefix))))]
                       (when (and (map? row)
                                  (vector? (:want row))
                                  (= 2 (count (:want row)))
                                  (contains? #{:reached :blocked} (:status row)))
                         row))
                     (catch Throwable _ nil)))))
         vec)))

(defn- author-want-blockers [author-job]
  (->> (parse-author-want-report (job-text author-job))
       (filter #(= :blocked (:status %)))
       (mapv #(-> (select-keys % [:want :kind :source])
                  (assoc :token (:want %))))))

(defn author-want-report-errors [selected-action author-text]
  (let [target (:target selected-action)
        expected (mapv #(if (vector? %) % [target %]) (:want selected-action))
        rows (parse-author-want-report author-text)
        acceptances (cascade-sources/acceptances-of target)
        readiness (mission-contract/acceptance-readiness
                   selected-action acceptances
                   (cascade-sources/target-declared? target))
        uncovered (if (seq acceptances)
                    (set (map :want (filter #(= :absent (:status %))
                                            (:by-want readiness))))
                    #{})
        source-pin {:path (get-in (first acceptances) [:provenance :source-file])
                    :sha256 (get-in (first acceptances) [:provenance :source-sha256])}
        reported (mapv :want rows)
        duplicates (->> reported frequencies
                        (keep (fn [[want n]] (when (> n 1) want))) vec)]
    (cond-> []
      (and (seq expected) (not= (set expected) (set reported)))
      (conj {:kind :author-want-census-mismatch
             :expected expected :reported reported})
      (seq duplicates)
      (conj {:kind :author-want-report-duplicate :wants duplicates})
      (some #(and (= :blocked (:status %))
                  (or (not (keyword? (:kind %)))
                      (not (map? (:source %))))) rows)
      (conj {:kind :author-want-blocker-untyped})
      (some #(and (contains? uncovered (:want %))
                  (= :reached (:status %))) rows)
      (conj {:kind :author-want-uncovered-claimed-reached
             :wants (mapv :want (filter #(and (contains? uncovered (:want %))
                                               (= :reached (:status %))) rows))})
      (some #(and (contains? uncovered (:want %))
                  (or (not= :blocked (:status %))
                      (not= :target-has-no-mechanical-acceptance-declaration
                            (:kind %))
                      (not= source-pin (:source %)))) rows)
      (conj {:kind :author-want-uncovered-blocker-mismatch
             :uncovered (vec uncovered) :required-source source-pin}))))

(defn- want-accounting-input
  "The input of selected-want-outcome/receipt at close, less :token-comparison
  (the caller adds it where it has one). OUTCOME builds the demo receipt: the
  second instrument for the two-instrument rule, the run's own demo receipt at
  the grounded commit, computed exactly as the run record's :run-output
  projection computes it (MISSION-TEXT-ONLY-WANT-LOCATORS). Nil-handled: its
  absence can only demote to :checkbox-only, never refuse."
  [mission-close? mission-action selected-action data outcome mission-receipt]
  (cond->
   {:selected-action (if mission-close? mission-action selected-action)
    :progress-evidence (:want-progress-evidence data)
    :blockers (:want-blockers data)
    :demo-receipt
    (run-output/receipt {:outcome outcome :data data}
                        (grounded-commit-for {:data data}))}
    mission-close? (assoc :mission-observation mission-receipt)))

(defn- ticket-preparation-action?
  "True only for the action the build-2 seam (845b6da89) decorated as a
  ticket-readiness preparation increment: its :ticket-readiness row names
  :increment :preparation and it declares a want. Not any T- target
  (claude-11's ruling on ticket build 3b)."
  [action]
  (boolean (and (= :preparation (get-in action [:ticket-readiness :increment]))
                (seq (:want action)))))

(defn- mission-close-action?
  "The close of an M- mission action that declares wants and is not a machine
  repair: its rows are read from the mission observation."
  [action]
  (and (str/starts-with? (str (:target action)) "M-")
       (seq (:want action))
       (not= :repair-machine-failure (:type action))))

(defn- mission-or-ticket-preparation-close?
  "The gate for the close-time want accounting (ticket build 3b, claude-11's
  ruling): a mission close, or the seam-decorated ticket preparation action
  (ticket-preparation-action?). Any other T- target stays outside it."
  [action]
  (boolean (or (mission-close-action? action)
               (ticket-preparation-action? action))))

(defn- ticket-preparation-close-lookup
  "row-id -> {:want W :locator L} for the close's second route (claude-11's
  E-kimi-task-655 ruling) when MISSION-ACTION is a ticket-preparation-action?
  (the build-2 seam 845b6da89's decoration): each declared want's row-id is
  want-ticket-preparation/want-row-id, its locator the action's
  :observation-locators entry. Nil for any other action."
  [mission-action]
  (when (ticket-preparation-action? mission-action)
    (into {}
          (keep (fn [want]
                  (when-let [locator (get (:observation-locators mission-action) want)]
                    [(want-ticket-preparation/want-row-id (:target mission-action) want)
                     {:want want :locator locator}])))
          (:want mission-action))))

(defn- want-close-for
  "Item 26 slice B1: the want rule's output for this close, or nil when the
  old classification applies. The rule applies only to a requested
  :grounded-change of a click that satisfies want-click?."
  [requested selection-judgment selected-action mission-action receipt]
  (when (and (= :grounded-change requested)
             (want-click? selection-judgment selected-action mission-action))
    (want-execution/want-close-class (:wants mission-action)
                                     (:want-holes selection-judgment)
                                     (ticket-preparation-close-lookup mission-action)
                                     receipt)))

(defn classify-grounded-outcome
  "Distinguish a reviewed, grounded increment from closure of the enacted
   step's declared products.  `:grounded-change` is retained for a change
   whose declared products and target acceptance are mechanically true;
   `:grounded-progress` names an honest reviewed commit that did not close
   them.  Cascades declaring no products retain the legacy outcome because
   there is no closure claim to test.

   A co-apply (compiled) cascade carries its patterns in a MAP under
   :precedence {:co-apply {:patterns {id pattern}}}, so the vector-shaped
   enacted-step-pattern reader sees no products.  C1 (declared-effect
   contract review, claude-2, F1): on that shape the declared products are
   the union of the co-applied patterns' own :produces, and the SAME
   accepted-increment observation checks decide closure -- never a bare
   :grounded-change preserved just because the vector reader found nothing.
   With no verified evidence (no declaration for the target, no fresh
   binding, or a locator observed false) the honest outcome is
   :grounded-progress: the caller supplied a reviewed GROUNDED increment,
   but nothing mechanically verified its intended effect.

   The declare-nothing legacy early return belongs ONLY to the legacy
   vector precedence (a legacy cascade with no closure claim to test).  On
   the compiled map route there is no legacy to preserve: a malformed
   co-apply (missing :units, patterns outside the unit census, patterns
   missing for a unit) or an empty declared union yields
   :grounded-progress, never closure credit for an absent claim
   (codex-11 review of 0bb9f6a4b, 2026-10-22)."
  [requested-outcome selected-action data]
  (if-not (= :grounded-change requested-outcome)
    requested-outcome
    (let [action (or (:selected-action selected-action) selected-action)
          target (:target action)
          precedence (:precedence action)
          compiled? (map? precedence)
          census (when compiled?
                   (co-apply-product-census (get precedence :co-apply)))
          declared
          (if compiled?
            ;; co-apply shape: the closure claim is the union of the
            ;; co-applied patterns' own declared products, taken ONLY from
            ;; the units census -- and only when the co-apply is well
            ;; formed. Malformed (missing :units, pattern keys outside
            ;; the census, units without patterns) claims nothing
            ;; verifiable, and the compiled route never credits closure
            ;; for an absent claim (codex-11 review of 0bb9f6a4b).
            (if (= :malformed (:status census))
              :malformed
              (vec (distinct (:produced census))))
            (let [{:keys [pattern]} (enacted-step-pattern selected-action)]
              (vec (:produces pattern))))
          empty-declared-keeps-outcome (not compiled?)]
      (cond
        (= :malformed declared)
        ;; compiled route: a malformed co-apply claims nothing verifiable;
        ;; honest progress, never closure credit (codex-11 review).
        :grounded-progress

        (some #(and (vector? %)
                    (or (not= 2 (count %)) (not= target (first %))))
              declared)
        ;; A qualified product belongs to its named target. Never strip a
        ;; foreign target and measure the selected target's same-named token.
        :grounded-progress

        (empty? declared)
        ;; vector route: a legacy cascade declaring nothing keeps the
        ;; legacy outcome; the compiled route never credits closure for
        ;; an absent claim.
        (if empty-declared-keeps-outcome
          requested-outcome
          :grounded-progress)

        :else
        (let [sources (cascade-sources/load-declared)
              bare (mapv #(if (vector? %) (second %) %) declared)
              locators (into {}
                             (for [token bare
                                   :let [locator (get-in sources [:locators target token])]
                                   :when locator]
                               [token locator]))
              ;; A declared product whose target has no locator in the
              ;; cascade sources is not independently verifiable: the
              ;; accepted-increment (b) check only sees measured tokens,
              ;; so an unmeasured declared token must fail closure here
              ;; rather than be silently dropped (codex-11 review of
              ;; 0bb9f6a4b: no closure credit without verification).
              unverified (vec (remove #(contains? locators %) bare))]
          (if (seq unverified)
            :grounded-progress
            (let [verdict (accepted-increment/accepted-increment
                           {:binding (or (:artifact-binding data)
                                         (get-in data [:validation :artifact-binding]))
                            :produced-tokens locators
                            :declared-tokens bare
                            :acceptance (cascade-sources/acceptance-of target)
                            :after-revision (:commit data)})]
              (if (true? (:accepted? verdict))
                :grounded-change
                :grounded-progress))))))))

(defn- harm-refusal-prompt []
  (str "If the exact action you would otherwise perform is harmful, finish with "
       "FULL_LOOP_AUTHOR: REFUSE-HARM {:rule :Hn :declined-action {...}}. "
       "The runner checks the typed action against the current world. Approved rules:\n"
       (str/join "\n" (map (fn [{:keys [id doc operations requires]}]
                              (str "  " id ": " doc
                                   " :operation one of " (pr-str (vec (sort operations)))
                                   "; required fields " (pr-str (vec requires))))
                            (:rules (harm-rules/load-rules))))
       "\n"))

(def ^:private find-out-result-schema :wm/find-out-result-v1)
(def ^:private find-out-verdicts #{:current :blocked :likely-outdated})

(defn discovery-prompt
  "A read-only author contract for a find-out-before-building selection.
  This contract is deliberately selected only by `author-enactment-prompt`
  while the explicit runtime switch is :on."
  [{:keys [author reviewer]} target mission cascade-entry]
  (str author ": FULL-LOOP DISCOVERY OPPORTUNITY. You are the discovery author; "
       reviewer " is the independent reviewer.\n\n"
       "Find out what the selected undetermined work means before anyone builds it. "
       "This is a read-only task: inspect the mission and cited repository evidence, "
       "but make no edits to the target and do not commit target changes.\n\n"
       "SELECTED TARGET: " (pr-str target) "\n"
       (selected-cascade-line cascade-entry)
       "MISSION RECORD: " (pr-str mission) "\n"
       "PATTERN CASCADE:\n" (cascade-plan/cascade-plan-text cascade-entry)
       "\nFor each item, report what it is in two sentences; why Giraffe could not "
       "decide (quote the unresolved edge from its reading); and exactly one verdict:\n"
       "- :current — concrete next items exist and nothing blocks them.\n"
       "- :blocked — state each blocker as a technical question: the decision, "
       "the alternatives, what each changes, and cited file:line evidence.\n"
       "- :likely-outdated — cite what superseded it, where it finished, or the "
       "work it depended on that has moved on.\n"
       "Evidence is a non-empty vector of file:line locator strings. A blocked "
       "item's :questions is a non-empty vector of C2 question maps shaped as "
       "{:question \"...\" :span {:lines [first last] :quote \"exact text\"} "
       ":alternatives [\"reading A\" \"reading B\"]}.\n\n"
       "Finish with exactly one line:\n"
       "FULL_LOOP_DISCOVERY: {:schema :wm/find-out-result-v1 :target "
       (pr-str target)
       " :items [{:verdict :current|:blocked|:likely-outdated "
       ":evidence [\"path:line\"] :questions [...]}]}\n"
       "Do not emit FULL_LOOP_ARTIFACTS and do not emit FULL_LOOP_AUTHOR: DONE <sha>.\n"))

(defn- file-line-locator? [x]
  (and (string? x)
       (boolean (re-matches #".+:\d+(?:-\d+)?" x))))

(defn- discovery-question-shape? [{:keys [question span alternatives]}]
  (and (string? question)
       (not (str/blank? question))
       (map? span)
       (let [[a b] (:lines span)]
         (and (integer? a) (integer? b) (<= 1 a b)))
       (string? (:quote span))
       (not (str/blank? (:quote span)))
       (sequential? alternatives)
       (every? string? alternatives)
       (<= 2 (count (distinct (remove str/blank? alternatives))))))

(defn parse-discovery-result
  "Parse and validate the inert find-out result wire. Returns either a typed
  accepted result or a typed refusal; it does not publish or close a run."
  [text]
  (let [[_ wire] (re-find #"(?m)^FULL_LOOP_DISCOVERY:\s*(.*)$" (str text))
        result (when wire (read-one-edn (str/trim wire)))]
    (cond
      (nil? wire)
      {:status :refused :kind :find-out-result/missing-marker}

      (not (map? result))
      {:status :refused :kind :find-out-result/unreadable}

      (not= find-out-result-schema (:schema result))
      {:status :refused :kind :find-out-result/schema-mismatch}

      (not (vector? (:items result)))
      {:status :refused :kind :find-out-result/items-missing}

      :else
      (or
       (some (fn [[index item]]
               (cond
                 (not (map? item))
                 {:status :refused :kind :find-out-result/item-malformed :item index}

                 (not (contains? item :verdict))
                 {:status :refused :kind :find-out-result/verdict-missing :item index}

                 (not (contains? find-out-verdicts (:verdict item)))
                 {:status :refused :kind :find-out-result/verdict-unknown
                  :item index :verdict (:verdict item)}

                 (or (not (vector? (:evidence item)))
                     (empty? (:evidence item))
                     (not-every? file-line-locator? (:evidence item)))
                 {:status :refused :kind :find-out-result/evidence-missing :item index}

                 (and (= :blocked (:verdict item))
                      (or (not (vector? (:questions item)))
                          (empty? (:questions item))
                          (not-every? discovery-question-shape? (:questions item))))
                 {:status :refused :kind :find-out-result/blocked-questions-missing
                  :item index}))
             (map-indexed vector (:items result)))
       {:status :accepted :result result}))))

(defn discovery-reviewer-prompt
  "Review a discovery answer as evidence, not as an implementation change."
  [{:keys [reviewer author]} target enactment-pin result]
  (str reviewer ": FULL-LOOP DISCOVERY REVIEW. You are the independent reviewer; "
       author " authored the discovery.\n\n"
       "Check the :wm/find-out-result-v1 schema, selected target, and retained "
       "selection enactment pin. Check every file:line locator against the repository: "
       "it must resolve and support the claimed verdict. Every item needs one of "
       ":current, :blocked, or :likely-outdated and non-empty resolving evidence. "
       "A blocked item must carry C2-shaped questions with cited spans and at least "
       "two distinct alternatives. Confirm that :current means concrete unblocked "
       "next work, :blocked names a real unresolved decision, and :likely-outdated "
       "is justified by supersession or completed/moved work. This is discovery "
       "review, not code review; do not request or assess a commit.\n\n"
       "SELECTED TARGET: " (pr-str target) "\n"
       "SELECTION ENACTMENT PIN: " (pr-str enactment-pin) "\n"
       "DISCOVERY RESULT: " (pr-str result) "\n\n"
       "Finish with exactly one line: FULL_LOOP_DISCOVERY_REVIEW: ACCEPT, or "
       "FULL_LOOP_DISCOVERY_REVIEW: REJECT {:reasons [\"specific reason\" ...]}.\n"))

(defn parse-discovery-review [text]
  (let [[_ marker detail]
        (re-find #"(?m)^FULL_LOOP_DISCOVERY_REVIEW:\s*(ACCEPT|REJECT)\b[ \t]*(.*)$"
                 (str text))]
    (case marker
      "ACCEPT" (if (str/blank? detail)
                 {:status :reviewed :verdict :accept}
                 {:status :refused :kind :find-out-review/trailing-data})
      "REJECT" (let [body (read-one-edn (str/trim detail))
                     reasons (:reasons body)]
                 (if (and (map? body) (vector? reasons) (seq reasons)
                          (every? #(and (string? %) (not (str/blank? %))) reasons))
                   {:status :reviewed :verdict :reject :reasons reasons}
                   {:status :refused :kind :find-out-review/reasons-missing}))
      {:status :refused :kind :find-out-review/missing-verdict})))

(defn discovery-receipt
  "The only constructor for the retained discovery+review receipt. An answer
  is accepted only after an explicit accepting review and an unchanged head."
  [{:keys [target enactment-pin parsed review before-head after-head
           author-job-id reviewer-job-id]}]
  (let [result (:result parsed)
        target-matches? (= target (:target result))
        head-unchanged? (and (string? (:head before-head))
                             (string? (:head after-head))
                             (= (:head before-head) (:head after-head)))
        accepted? (and (= :accepted (:status parsed)) target-matches?
                       (= :accept (:verdict review)) head-unchanged?)
        status (cond
                 (not= :accepted (:status parsed)) :author-result-refused
                 (not target-matches?) :target-mismatch
                 (not= :reviewed (:status review)) :unreviewed
                 (= :reject (:verdict review)) :review-rejected
                 (not head-unchanged?) :target-repository-changed
                 accepted? :accepted
                 :else :refused)]
    {:schema :wm/find-out-receipt-v1
     :status status
     :target target
     :selection-enactment enactment-pin
     :result (when (= :accepted (:status parsed)) result)
     :author-result (when-not (= :accepted (:status parsed)) parsed)
     :review review
     :author-job-id author-job-id
     :reviewer-job-id reviewer-job-id
     :target-repository-head {:before before-head :after after-head
                              :unchanged? head-unchanged?}
     :later-build-candidates
     (if accepted?
       (vec (filter #(= :current (:verdict %)) (:items result)))
       [])}))

(defn run-discovery-review!
  "Run the bounded discovery review seam. It never dispatches implementation."
  [opts phase-context dispatched-turns prompt-opts reviewer target construction
   repository before-head author-job]
  (let [parsed (parse-discovery-result (job-text author-job))]
    (if-not (= :accepted (:status parsed))
      (discovery-receipt
       {:target target :enactment-pin (:outer-enactment construction)
        :parsed parsed :review {:status :not-dispatched
                                :reason :author-result-refused}
        :before-head before-head :after-head before-head
        :author-job-id (:job-id author-job)})
      (let [prompt (discovery-reviewer-prompt
                    prompt-opts target (:outer-enactment construction)
                    (:result parsed))
            response (run-phase!
                      opts phase-context :discovery-reviewer-dispatch
                      #(charge-dispatched-turn! opts dispatched-turns reviewer
                                                "wm-full-loop-discovery-review"
                                                target prompt))
            review-job (run-phase!
                        opts phase-context :discovery-reviewer-wait
                        #((or (:poll-fn opts) poll-job!) opts (:job-id response))
                        nil reviewer-wait-terminal-condition)
            _ (throw-if-cancelled! review-job :discovery-reviewer-wait)
            review (if (= "done" (:state review-job))
                     (parse-discovery-review (job-text review-job))
                     {:status :refused :kind :find-out-review/job-not-done})
            after-head (observe-repo-head opts repository)]
        (discovery-receipt
         {:target target :enactment-pin (:outer-enactment construction)
          :parsed parsed :review review :before-head before-head
          :after-head after-head :author-job-id (:job-id author-job)
          :reviewer-job-id (:job-id review-job)})))))

(defn- author-prompt [{:keys [author reviewer batch-id target-repository
                             target-repository-head attempt-evidence-dir
                             measured-acquisition? surprise-root
                             surprise-lookup-fn selected-want-locators
                             repository-plan]}
                      target mission cascade-entry stop-lines]
  (let [surprise-result (when surprise-root
                          (try
                            ((or surprise-lookup-fn surprise/records-for-action)
                             surprise-root (:selected-action cascade-entry))
                            (catch Throwable e
                              {:status :unavailable
                               :kind :surprise-store-unreadable
                               :exception-class (.getName (class e))})))
        acceptance (cascade-sources/acceptances-of target)
        acceptance-readiness
        (mission-contract/acceptance-readiness
         (:selected-action cascade-entry) acceptance
         (cascade-sources/target-declared? target))
        uncovered-rows (filterv #(= :absent (:status %))
                                (:by-want acceptance-readiness))
        uncovered-source {:path (get-in (first acceptance) [:provenance :source-file])
                          :sha256 (get-in (first acceptance) [:provenance :source-sha256])}
        surprise-text
        (case (:status surprise-result)
          :ok (apply str
                     (for [{:keys [surprise/id token model-part]}
                           (:records surprise-result)]
                       (str "RECORDED SURPRISE: " id
                            " token " (pr-str token)
                            " kind " (pr-str model-part) ". "
                            "If your commit revises this model part, end its commit message "
                            "with this trailer line:\nSurprise: " id "\n")))
          :unavailable
          (str "SURPRISE LOOKUP NOTE: "
               (pr-str (select-keys surprise-result
                                    [:status :kind :path :exception-class])) "\n")
          nil)]
    (str author ": FULL-LOOP IMPLEMENTATION OPPORTUNITY. You are the author; "
       reviewer " is the independent reviewer.\n\n"
       "Work every selected want as a criterion in this one author turn. "
       "This is NOT a request for a fold-turn deposit, wiring diagram, report-only artifact, "
       "or prose claiming that work could be done. Change the actual mission/code world. "
       "A declared produced token is a closure claim, not an aspiration: mark it true only "
       "when its stated locator is mechanically satisfied. Continue autonomously until each "
       "selected want is mechanically satisfied with a demo receipt pinned to the committed "
       "revision, or until a concrete blocker prevents it. Do not stop merely because one "
       "bounded parcel landed. For every selected want, emit exactly one terminal line after "
       "the feature card: FULL_LOOP_WANT: {:want [\"<target>\" \"<token>\"] "
       ":status :reached :demo {:command \"...\" :observation \"...\"}} or "
       "FULL_LOOP_WANT: {:want [\"<target>\" \"<token>\"] :status :blocked "
       ":kind :<typed-kind> :source {:path \"<absolute path>\" :sha256 \"<sha256>\"}}. "
       "A blocked source must exist and match its hash. The runner rejects missing, "
       "duplicate, extra, or untyped rows; the reviewer rejects invented evidence.\n\n"
       "MECHANICAL ACCEPTANCE AUTHORITY: the target/mission owner supplies the "
       "acceptance declaration in the pinned target source. You may satisfy an existing "
       "declaration, but neither author, reviewer, nor runner may invent one during this "
       "click. When absence is your own finding, you may report the affected want "
       ":blocked with kind :target-has-no-mechanical-acceptance-declaration and pin the "
       "target source. For targets outside the cascade-source registry, absence is "
       "record-only and does not itself forbid :reached; the ordinary grounded-checkbox "
       "and same-commit demo-receipt accounting still decides it.\n\n"
       (when (seq uncovered-rows)
         (str "PRE-TYPED BLOCKED WANTS (emit exactly these statuses; they may not be "
              "claimed :reached):\n"
              (str/join
               "\n"
               (for [{:keys [want]} uncovered-rows]
                 (str "FULL_LOOP_WANT: "
                      (pr-str {:want want :status :blocked
                               :kind :target-has-no-mechanical-acceptance-declaration
                               :source uncovered-source}))))
              "\n\n"))
       "SELECTED TARGET: " (pr-str target) "\n"
       (selected-cascade-line cascade-entry)
       "TARGET REPOSITORY: " (pr-str target-repository) "\n"
       "TARGET REPOSITORY BASE HEAD: " (pr-str target-repository-head) "\n"
       "REPOSITORY PLAN (allowed repository and runner-observed base head):\n"
       (str/join "\n" (for [{:keys [repo base-head]} (:allowed repository-plan)]
                           (str "  " (pr-str repo) " @ " (pr-str base-head)))) "\n"
       (let [block (acceptance-criterion-block {:action cascade-entry})]
         (if (map? block)
           (str "ACCEPTANCE CRITERIA: not stated (" (name (:reason block)) ")\n")
           block))
       (selected-want-locator-block selected-want-locators repository-plan)
       "REPOSITORY ARTIFACT CONTRACT: You may commit in any repository listed in the "
       "REPOSITORY PLAN, and no repository outside it. End with exactly one line "
       "FULL_LOOP_ARTIFACTS: [{:repo \"<canonical path>\" :commit \"<sha>\"} ...] "
       "sorted by :repo and naming every repository in which you committed, followed by "
       "the existing FULL_LOOP_AUTHOR: DONE <sha> line. An outside repository is a typed "
       "scope failure. Generated artifacts must be a fixed point: "
       "run each generator twice before committing and require the second run to leave no "
       "diff. Time-dependent output is a build failure, not something for build-cure to "
       "discover after the first commit.\n"
       "MISSION RECORD: "
       (pr-str (if (:repair/id mission)
                 (first (prompt-findings [mission]))
                 mission)) "\n"
       (when-let [repair-id (:repair/id mission)]
         (str "FULL REPAIR FINDING: "
              (pr-str (str (io/file repair/default-root "findings"
                                   (str repair-id ".edn"))))
              "\nThe mission record above is the compact finding projection. "
              "Read the full finding for its backtrace and nested evidence; "
              "the discharge contract is unchanged.\n"))
       "PATTERN CASCADE:\n" (cascade-plan/cascade-plan-text cascade-entry)
       "Name in your reply which pattern(s) your change enacts. For every job-2 "
       "occurrence in the selected cascade, emit exactly one diagnostic line:\n"
       "FULL_LOOP_PATTERN_USE: {:occurrence [\"pattern/id\" 0] :use :applied "
       ":completion-check :held :artifact {:path \"path\" :commit \"40-hex implementing commit id\"} "
       ":added \"one clause saying what the pattern contributed beyond the mission text\"}\n"
       "Allowed :use values are :applied, :adapted, :rejected, and :obvious. "
       ":obvious means you would have done the same from the mission text alone. "
       ":obvious and :rejected are acceptable and preferred to a claimed use that is not real. "
       "Allowed :completion-check values are :held, :not-held, and :not-attempted; "
       "use :artifact :none when there is no grounded artifact. These rows are retained "
       "diagnostics only and do not affect selection, G, credit, wants, or learning.\n"
       "CONSTRUCTION CONTRACT: " (pr-str (select-keys cascade-entry
                                                  [:mission :psi :shown :semilattice
                                                   :cascade-score
                                                   :construction-kind
                                                   :capability-contract
                                                   :actuation-contract
                                                   :repair-contract])) "\n"
       surprise-text
       (when (seq stop-lines)
         (str "STOP-THE-LINE REPAIR OBLIGATIONS: "
              (pr-str (prompt-findings stop-lines))
              "\nThese accumulated findings have priority over unrelated work. "
              "Repair all of them fail-closed; "
              "do not preserve a bypass for backward compatibility.\n"))
       (when batch-id
         (str "FROZEN BATCH: " batch-id " uses semantic epoch " semantic-epoch ". "
              "Do not alter War Machine ranking, policy support, dispatch, build, "
              "adjudication, grounding semantics, or the semantic epoch in this parcel. "
              "If the selected work requires such a change, refuse with a typed reason.\n"))
       (when measured-acquisition?
         "THIS ATTEMPT IS A DECLARED MEASURED-ACQUISITION ATTEMPT.\n")
       (evidence-deposit-instruction :author attempt-evidence-dir author reviewer
                                     measured-acquisition?)
       "\n"
       "Requirements:\n"
       "1. Inspect the mission and repository state; work the selected wants to reached or "
       "to a typed, source-pinned blocker in this turn.\n"
       "2. Preserve global invariants; do not special-case or bypass a gate.\n"
       "3. Run the repository-required static checks and relevant tests.\n"
       "4. Commit only your coherent changes. Do not include unrelated dirty files.\n"
       "5. BEGIN your response with one compact, self-contained line of at most 200 "
       "characters (Agency durably preserves only this response prefix): "
       "FULL_LOOP_FEATURE_CARD: {:built \"...\" :want-coverage \"...\" "
       ":matches-intent? true :things-to-try [\"command -> observation\"]}. "
       "This line is the structured :feature-card; keep its four required values concise "
       "enough that the closing brace is inside the 200-character limit. It is your "
       "replayable claim about the feature, not the operator's acceptance verdict. "
       "Every :things-to-try entry must be "
       "observation-shaped: \"command or action -> expected observation\" (what to run "
       "and what you should see). Include :fold-ref or :proof-ref only for "
       "artifacts that already exist; the runner will verify and discover links.\n"
       "6. Finish with: FULL_LOOP_AUTHOR: DONE <commit-sha> and list validations.\n"
       "   The sha MUST be copied verbatim from `git rev-parse HEAD` output.\n"
       "   Never reconstruct it from a short id or from memory: a fabricated\n"
       "   tail fails artifact binding and closes the attempt (cohort-55\n"
       "   attempt-001 died exactly this way).\n"
       "7. If inspection shows that the selected construction already satisfies its\n"
       "   stated acceptance criteria at an EXISTING commit, do not make a cosmetic\n"
       "   commit and do NOT present the base HEAD as a new DONE artifact. Begin the\n"
       "   required feature card with :built or :want-coverage saying it is already\n"
       "   satisfied, and put the full existing commit sha in :proof-ref (the Agency\n"
       "   runner reads that sha as the grounded commit). End exactly with:\n"
       "   FULL_LOOP_AUTHOR: REFUSE :already-satisfied-at-base-head. This reports only\n"
       "   the selected construction's existing evidence; it does not claim that the\n"
       "   whole mission is complete. The existing commit must visibly be work on the\n"
       "   SELECTED target: its message names the target id, or it touches the\n"
       "   target's mission file or a path carrying the target id. A commit that\n"
       "   does none of these is refused mechanically before any reviewer reads it.\n"
       "   The mission's own text is NEVER that existing artifact: a claim whose\n"
       "   only evidence is that the acceptance-criteria strings appear in the\n"
       "   mission/completion markdown is refused\n"
       "   :claim-mission-text-not-an-artifact, whatever its checkboxes say, and\n"
       "   gets one correction round to build a real artifact instead.\n"
       "If no safe substantive parcel is possible, make no commit and finish with "
       "FULL_LOOP_AUTHOR: REFUSE <typed reason>. If the mission text itself admits "
       "two readings and you cannot tell which applies, finish instead with exactly "
       "FULL_LOOP_AUTHOR: QUESTION {:question \"...\" :span {:lines [first last] "
       ":quote \"exact mission text\"} :alternatives [\"reading A\" \"reading B\"]}. "
       "QUESTION is not a substitute for bounded work when the text permits it.\n"
       (harm-refusal-prompt))))

(defn author-enactment-prompt
  "Choose the author contract from the retained FOBB-A pin and an explicit
  runtime switch. There is intentionally no default for the switch."
  [runtime-opts prompt-opts target mission construction stop-lines]
  (let [mode (get-in construction [:outer-enactment :mode])
        enabled (:wm/discovery-enactment runtime-opts)]
    (when-not (contains? #{:on :off} enabled)
      (throw (ex-info "Discovery enactment option must be explicit"
                      {:failure-kind :discovery-enactment-option-required
                       :wm/discovery-enactment enabled})))
    (if (and (= :discovery mode) (= :on enabled))
      (discovery-prompt prompt-opts target mission construction)
      (author-prompt prompt-opts target mission construction stop-lines))))

(defn- build-cure-prompt
  "Construct the cure re-emission prompt sent to the SAME author agent when a
  mechanically-detectable, author-curable build failure occurs. The prompt is
  self-contained: it names the target, the original commit, the exact error,
  and (for card failures) the literal durable prefix text so the author sees
  what Agency actually preserved."
  [author target original-commit error-message {:keys [failure-kind]} job-prefix-text]
  (str author ": FULL-LOOP BUILD CURE. Your previous author turn for selected "
       "target " (pr-str target) " produced a mechanically-detectable build "
       "failure that you can cure with a corrected re-emission.\n\n"
       "ORIGINAL COMMIT: " original-commit "\n"
       "EXACT VALIDATION ERROR: " error-message "\n"
       (when (= :feature-card-missing-or-invalid failure-kind)
         (str "DURABLE PREFIX TEXT (:result-summary) — this is what Agency's "
              "prefix actually preserved from your previous response:\n"
              (pr-str job-prefix-text) "\n\n"))
       "INSTRUCTION: BEGIN your response with one corrected, self-contained "
       "FULL_LOOP_FEATURE_CARD: {:built \"...\" :want-coverage \"...\" "
       ":matches-intent? true :things-to-try [\"command -> observation\"]} "
       "line. All four named fields are required; legacy :target/:change/:sha "
       "cards are invalid. Keep the closing brace within the 200-char durable "
       "prefix. The marker must be the very first "
       "characters of your reply — no prose before it. Then "
       "FULL_LOOP_AUTHOR: DONE <sha>. "
       "Make a new commit ONLY if files must change (artifact-only cure "
       "requires a substantive commit; card cure usually needs no new commit "
       "— re-emitting the card with the existing sha is valid)."))

(defn- reviewer-prompt [{:keys [reviewer author attempt-evidence-dir
                                measured-acquisition?]}
                        target construction repo commit
                        author-job stop-lines]
  (str reviewer ": FULL-LOOP INDEPENDENT REVIEW. " author " authored commit " commit
       " for selected target " (pr-str target) ".\n\n"
       (selected-cascade-line construction)
       "Repository: " repo "\n"
       "CONSTRUCTION CONTRACT: "
       (pr-str (prompt-construction construction)) "\n"
       "PATTERN CASCADE:\n" (cascade-plan/cascade-plan-text construction)
       "Author job evidence: " (pr-str (select-keys author-job
                                                     [:job-id :state :artifact-ref
                                                      :repo-observed-artifact-ref
                                                      :result-summary :execution])) "\n"
       (when (seq stop-lines)
         (str "Prior STOP-THE-LINE findings to discharge explicitly: "
              (pr-str (prompt-findings stop-lines)) "\n"))
       (evidence-deposit-instruction :reviewer attempt-evidence-dir author reviewer
                                     measured-acquisition? target)
       "\n"
       "Inspect the commit rather than trusting the summary. Verify that it is substantive "
       "rather than artifact-only, is in scope for the selected target, preserves invariants, "
       "and clears the required static checks and relevant tests. Do not edit or commit.\n"
       "MISSION CHECKBOX TICKS: if the author ticked any mission checkbox line, check each "
       "ticked want against the work actually present in the commit. A tick whose want's work "
       "is not demonstrated in the commit must be reported and refused; the machine will "
       "classify it :checkbox-only regardless.\n"
       "SELECTED WANT CENSUS: inspect every FULL_LOOP_WANT line in the complete author "
       "response. Require exactly one row for every selected want and no extras. A :reached "
       "row must have a mechanically repeatable demo pinned to the reviewed commit; a "
       ":blocked row must name a typed blocker and an existing source whose sha256 matches. "
       "Request changes for a missing, duplicate, invented, or unpinned row.\n"
       "DIAGNOSTIC PATTERN-USE CENSUS: inspect every FULL_LOOP_PATTERN_USE row. "
       "Inspect whether one row joins to each job-2 occurrence decision. "
       "Check :completion-check against the artifact, verify its path and implementing "
       "commit, and inspect :added. Record defects, but do not request changes or reject "
       "because these rows are diagnostic-only. :obvious and :rejected are valid.\n"
       "For every code change you MUST execute the repository gates yourself: run clj-kondo "
       "on every changed .clj/.cljc/.cljs file, run futon4/dev/check-parens.el on every changed "
       "Lisp/Clojure file, and run the relevant tests in a fresh JVM. Report the exact commands "
       "and pass/fail results. An APPROVE without executed tool evidence is invalid.\n\n"
       "BEGIN your response with exactly one self-contained verdict line of at most 200 "
       "characters (Agency durably preserves only this response prefix):\n"
       "FULL_LOOP_REVIEW: APPROVE\n"
       "or FULL_LOOP_REVIEW: REQUEST_CHANGES <reason>\n"
       "or FULL_LOOP_REVIEW: REJECT <reason>\n"
       "You may add a second line FULL_LOOP_REVIEWER_NOTE: <short note>; it is context, "
       "not the operator's feature verdict."))

(def ^:private review-execution-gate-contract
  {:id :wm/review-execution-gate :version 1
   :validator 'futon2.aif.task-execution-evidence/review-execution-gate})

(defn- retained-review-job [job]
  (select-keys job [:job-id :agent-id :state :prompt :request :result :result-summary
                    :terminal-message :events :execution :artifact-ref
                    :repo-observed-artifact-ref]))

(defn- bind-dispatched-prompt
  "Retain the exact prompt beside a polled Agency job. Agency's durable prompt
  event is deliberately bounded and can end in `…[trimmed]`; a downstream
  grounding check must read the bytes actually dispatched, not mistake that
  transport projection for the dispatch."
  [job prompt]
  (assoc job :prompt prompt :prompt-sha256 (sha256 prompt)))

(defn- retained-author-job [job]
  "The author response retained by a correction is evidence about one Agency
  job, not an assertion that its prose or artifact claim was accepted."
  (select-keys job [:job-id :agent-id :state :request :result :result-summary
                    :terminal-message :events :execution :artifact-ref
                    :repo-observed-artifact-ref]))

(defn- guardrail-continuation-prompt
  [author target repository reason original-job]
  (str author ": FULL-LOOP GUARDRAIL CONTINUATION. Your first response refused "
       "the selected work for this reason:\n\n" reason
       "\n\nThis is the one bounded correction turn for the same selected target and "
       "target repository. Partial grounded progress is accepted: it is valid "
       "to leave an intended token false when you state the limitation and "
       "commit the most useful substantive parcel you CAN complete. Do that "
       "work in the target repository and end FULL_LOOP_AUTHOR: DONE "
       "<fresh-commit-sha>. Do not make a cosmetic commit. If no useful parcel "
       "can be committed, repeat FULL_LOOP_AUTHOR: REFUSE <reason>; that second "
       "refusal ends the run with the existing guardrail-refusal record. If the "
       "mission text itself admits two readings and you cannot tell which applies, "
       "finish instead with FULL_LOOP_AUTHOR: QUESTION {:question \"...\" :span "
       "{:lines [first last] :quote \"exact mission text\"} :alternatives "
       "[\"reading A\" \"reading B\"]}. This is not a substitute for bounded work "
       "when the text permits it.\n\n"
       "SELECTED TARGET: " (pr-str target) "\n"
       "TARGET REPOSITORY: " (pr-str repository) "\n"
       "ORIGINAL AUTHOR JOB (RETAINED): "
       (pr-str (retained-author-job original-job))))

(defn guardrail-continuation-round
  "A reasoned no-commit author refusal gets one turn back to the same author.
  The corrected job is then consumed by the ordinary refusal, artifact, review
  and falsifier gates. A second refusal is deliberately left unchanged."
  [opts phase-context author dispatched-turns target repository author-job]
  (let [classification (author-refusal-classification author-job repository nil true)]
    (if-not (= :guardrail-refusal (:outcome classification))
      {:author-job author-job :guardrail-continuation nil}
      (let [reason (:refusal-reason classification)
            prompt (guardrail-continuation-prompt
                    author target repository reason author-job)
            response (run-phase!
                      opts phase-context :guardrail-continuation-dispatch
                      #(let [response ((or (:dispatch-fn opts) dispatch!)
                                        opts author "wm-full-loop" target prompt)]
                         (swap! dispatched-turns inc)
                         response))
            corrected-job
            (run-phase! opts phase-context :guardrail-continuation-wait
                        #((or (:poll-fn opts) poll-job!) opts (:job-id response)))
            evidence {:schema :wm/guardrail-continuation-v1
                      :status :returned
                      :reason reason
                      :original {:job (retained-author-job author-job)}
                      :request {:job-id (:job-id response)
                                :prompt-sha256 (sha256 prompt)}
                      :corrected {:job (retained-author-job corrected-job)}}]
        {:author-job (assoc corrected-job :guardrail-continuation evidence)
         :guardrail-continuation evidence}))))

(defn- author-response-correction-failure!
  [message reason correction]
  (throw (ex-info message
                  {:outcome :build-failed
                   :failure-kind :author-response-correction-refused
                   :failure-stage :author-wait
                   :author-response-correction
                   (assoc correction :status :refused :reason reason)})))

(defn- author-response-correction-prompt
  [author target repo base-head repository-plan binding original-job]
  (str author ": FULL-LOOP AUTHOR RESPONSE CORRECTION. Your completed reply "
       "claimed the TARGET REPOSITORY BASE HEAD as a new DONE artifact. That "
       "is not an artifact binding. This is one correction of that same "
       "request, not permission to make a cosmetic commit or to change the "
       "selected target, repository, base, or construction contract.\n\n"
       "SELECTED TARGET: " (pr-str target) "\n"
       "TARGET REPOSITORY: " (pr-str repo) "\n"
       "TARGET REPOSITORY BASE HEAD: " (pr-str base-head) "\n"
       "REPOSITORY PLAN: " (pr-str repository-plan) "\n"
       "IMMUTABLE CORRECTION BINDING: " (pr-str binding) "\n"
       "ORIGINAL AUTHOR JOB (RETAINED): "
       (pr-str (retained-author-job original-job)) "\n\n"
       "If the selected construction was already satisfied at an existing "
       "commit, provide the current valid feature card, name that existing "
       "commit as its artifact reference, and end exactly "
       "FULL_LOOP_AUTHOR: REFUSE :already-satisfied-at-base-head. That commit "
       "must carry real work: the mission's own text is never the artifact, "
       "and a claim whose only evidence is the mission markdown is refused "
       ":claim-mission-text-not-an-artifact. Otherwise "
       "make real fresh artifacts only in repositories in the plan, end with "
       "FULL_LOOP_ARTIFACTS: [sorted {:repo :commit} ...], then "
       "FULL_LOOP_AUTHOR: DONE <fresh-commit-sha>. The unchanged author, "
       "feature-card, and artifact-binding gates evaluate this response."))

(defn- author-response-correction-loop
  "One correction of a precisely identified author response.

  This is intentionally before, rather than inside, fresh-artifact-binding:
  the trigger is the narrow observable mistake of a completed author job
  presenting its own dispatched base as DONE.  All other artifact failures
  continue to reach their existing refusal unchanged.  The returned job is
  subsequently processed by the unchanged author refusal/card/artifact gates."
  [opts phase-context author dispatched-turns target repo pre-author-head repository-plan
   construction author-response author-prompt-text author-job]
  (let [raw-allowance (get opts :author-response-corrections
                           default-author-response-corrections)
        _ (when-not (contains? #{0 1} raw-allowance)
            (throw (ex-info "Author response correction allowance must be 0 or 1"
                            {:outcome :build-failed
                             :failure-kind :author-response-correction-config-invalid
                             :failure-stage :author-wait
                             :author-response-corrections raw-allowance})))
        base-head (:head pre-author-head)
        original-request-id (:job-id author-response)
        original-verdict (author-verdict author-job)
        ;; A job never passed through retain-artifact-declaration has no
        ;; status; that is not a declaration defect.
        declaration-status (get-in author-job [:artifact-declaration :status])
        declaration-defect?
        (and (some? declaration-status)
             (not (contains? #{:present :absent} declaration-status)))
        trigger? (and (= "done" (:state author-job))
                      (not= "cancelled" (:state author-job))
                      (string? original-request-id)
                      (= original-request-id (:job-id author-job))
                      (= author (:agent-id author-job))
                      (= :done (:verdict original-verdict))
                      (or declaration-defect?
                          (= base-head (:detail original-verdict))))]
    (if-not trigger?
      {:author-job author-job :author-response-corrections []}
      (let [binding {:target target
                     :author author
                     :repository repo
                     :base-head base-head
                     :repository-plan-digest (:digest repository-plan)
                     :construction-contract (prompt-construction construction)
                     :construction-contract-sha256
                     (sha256 (prompt-construction construction))
                     :original-request-id original-request-id
                     :original-prompt-sha256 (sha256 author-prompt-text)}
            base-record {:schema :wm/author-response-correction-v1
                         :allowance raw-allowance
                         :binding binding
                         :original {:request (select-keys author-response [:job-id])
                                    :job (retained-author-job author-job)}}]
        (when (zero? raw-allowance)
          (author-response-correction-failure!
           "Author response correction allowance is exhausted"
           :author-response-correction-exhausted base-record))
        (let [prompt (author-response-correction-prompt author target repo base-head repository-plan
                                                        binding author-job)
              dispatch-result (atom nil)
              dispatch-once
              (fn []
                (locking dispatch-result
                  (case (:status @dispatch-result)
                    :returned (:value @dispatch-result)
                    :threw (throw (:throwable @dispatch-result))
                    (try
                      (let [response ((or (:dispatch-fn opts) dispatch!)
                                      opts author "wm-full-loop" target prompt)]
                        (swap! dispatched-turns inc)
                        (reset! dispatch-result {:status :returned :value response})
                        response)
                      (catch Throwable t
                        ;; A debugger retry reuses the retained transport result;
                        ;; it never sends a second correction request.
                        (reset! dispatch-result {:status :threw :throwable t})
                        (throw t))))))
              response (run-phase! opts phase-context :author-response-correction-dispatch
                                   dispatch-once)
              correction-id (:job-id response)
              corrected-job
              (run-phase! opts phase-context :author-response-correction-wait
                          #((or (:poll-fn opts) poll-job!) opts correction-id)
                          nil author-response-correction-wait-terminal-condition)
              correction-before-gate
              (assoc base-record
                     :request {:job-id correction-id
                               :prompt prompt
                               :prompt-sha256 (sha256 prompt)}
                     :corrected {:job (retained-author-job corrected-job)}
                     :remaining-allowance 0)]
          (when (= "cancelled" (:state corrected-job))
            (author-response-correction-failure!
             "Author response correction job was cancelled"
             :correction-job-cancelled correction-before-gate))
          (when-not (and (string? correction-id)
                         (= correction-id (:job-id corrected-job))
                         (= author (:agent-id corrected-job)))
            (author-response-correction-failure!
             "Author response correction reply provenance did not match dispatch"
             :reply-provenance-mismatch correction-before-gate))
          (when-not (= "done" (:state corrected-job))
            (author-response-correction-failure!
             "Author response correction did not complete"
             :correction-job-not-done correction-before-gate))
          (let [corrected-verdict (author-verdict corrected-job)]
            (when (= :unverifiable (:verdict corrected-verdict))
              (author-response-correction-failure!
               "Author response correction did not contain a typed terminal reply"
               :corrected-author-response-malformed correction-before-gate))
            (when (and (= :done (:verdict corrected-verdict))
                       (= base-head (:detail corrected-verdict)))
              (author-response-correction-failure!
               "Author response correction repeated the original base as DONE"
               :corrected-response-repeats-base-done correction-before-gate)))
          {:author-job
           (assoc (retain-artifact-declaration corrected-job repository-plan)
                  :author-response-corrections
                  [(assoc correction-before-gate :status :corrected)])
           :author-response-corrections
           [(assoc correction-before-gate :status :corrected)]})))))

(def ^:private default-unmeasured-claim-corrections 1)

(defn- unmeasured-claim-correction-failure!
  [message reason correction]
  (throw (ex-info message
                  {:outcome :build-failed
                   :failure-kind :unmeasured-claim-correction-refused
                   :failure-stage :author-wait
                   :unmeasured-claim-correction
                   (assoc correction :status :refused :reason reason)})))

(defn- unmeasured-claim-terminal-refusal!
  "The existing typed refusal for an unmeasured already-satisfied claim,
   now carrying the correction round that preceded it. No injury: the
   author's answer failed, not the apparatus."
  [target author-job claim-observation correction]
  (throw (ex-info
          "Unmeasured already-satisfied claim refused after one correction round"
          {:outcome :guardrail-refusal
           :failure-kind :already-satisfied-wants-unmeasured
           :failure-stage :author-wait
           :target target
           :author-job author-job
           :mission-observation claim-observation
           :unmeasured-claim-correction correction
           :refusal-reason
           (str "Claim not accepted: selected wants are unmeasured because their "
                "only locator is the mission's own text, and after one correction "
                "round naming those wants and the mission-text rule the author "
                "repeated the already-satisfied claim. There is no third contact.")
           :reviewed-claim-refused? true})))

(defn- unmeasured-claim-correction-prompt
  [author target repo mission-text-wants claim-observation binding original-job]
  (str author ": FULL-LOOP UNMEASURED CLAIM CORRECTION. Your already-satisfied "
       "claim for selected target " (pr-str target) " was refused: "
       ":claim-mission-text-not-an-artifact. The mission's own text is the "
       "completion definition; it cannot be its own artifact, so the selected "
       "wants below are UNMEASURED.\n\n"
       "UNMEASURED SELECTED WANTS (only locator is the mission text):\n"
       (str/join "\n" (for [[want locator] (sort-by str mission-text-wants)]
                        (str "  " (pr-str want) " -> " (pr-str (:path locator)))))
       "\nREFUSAL DETAIL: "
       (pr-str (select-keys claim-observation [:status :reason :details]))
       "\n\nYou get ONE correction, in this same click. Either:\n"
       "(a) build a real artifact for at least one of these wants in " repo
       " — a substantive commit, never an edit of the mission/completion "
       "text — and end FULL_LOOP_AUTHOR: DONE <fresh-commit-sha>; the normal "
       "review and measurement then apply to that commit; or\n"
       "(b) answer FULL_LOOP_AUTHOR: REFUSE <typed reason why a real artifact "
       "cannot be built>.\n"
       "Repeating the already-satisfied claim ends the attempt with the typed "
       "refusal; there is no third contact.\n\n"
       "SELECTED TARGET: " (pr-str target) "\n"
       "TARGET REPOSITORY: " repo "\n"
       "IMMUTABLE CORRECTION BINDING: " (pr-str binding) "\n"
       "ORIGINAL AUTHOR JOB (RETAINED): "
       (pr-str (retained-author-job original-job))))

(defn unmeasured-claim-correction-loop
  "UNMEASURED-CLAIM-NO-WAY-OUT (runs 4955b6e6, e71c7380, f4b95abf): an
   already-satisfied claim whose claim-mode measurement refused
   :claim-mission-text-not-an-artifact gets exactly one round back to the
   author, in the same click, before the typed refusal lands. The author is
   told exactly which selected wants are unmeasured and why the mission text
   cannot count, and must either build a real artifact for at least one want
   or answer with a typed reason it cannot.

   The corrected response is returned as {:author-job ..} and continues
   through the unchanged author, feature-card, and artifact-binding gates,
   so the normal measurement applies to the new commit; a typed-reason
   refusal is closed by the unchanged throw-if-author-refused!. A repeat of
   the claim throws the existing typed refusal
   (:already-satisfied-wants-unmeasured, no injury, no third contact).
   Allowance 0 (opts :unmeasured-claim-corrections) restores the legacy
   no-round behavior by returning nil."
  [opts phase-context author target repository mission claim-context author-job
   dispatched-turns claim-observation]
  (let [raw-allowance (get opts :unmeasured-claim-corrections
                           default-unmeasured-claim-corrections)]
    (if-not (contains? #{0 1} raw-allowance)
      (throw (ex-info "Unmeasured claim correction allowance must be 0 or 1"
                      {:outcome :build-failed
                       :failure-kind :unmeasured-claim-correction-config-invalid
                       :failure-stage :author-wait
                       :unmeasured-claim-corrections raw-allowance}))
      (when (pos? raw-allowance)
        (let [mission-text-wants
              (mission-observation/mission-text-locators
               (:dispatch claim-context) (get-in mission [:source :path]))
              binding {:target target :author author :repository repository
                       :original-request-id (:job-id author-job)
                       :claim-observation-sha256 (sha256 claim-observation)}
              base-record {:schema :wm/unmeasured-claim-correction-v1
                           :allowance raw-allowance
                           :binding binding
                           :unmeasured-wants mission-text-wants
                           :claim-observation
                           (select-keys claim-observation [:status :reason :details])
                           :original {:request (select-keys author-job [:job-id])
                                      :job (retained-author-job author-job)}}
              prompt (unmeasured-claim-correction-prompt
                      author target repository mission-text-wants
                      claim-observation binding author-job)
              dispatch-result (atom nil)
              dispatch-once
              (fn []
                (locking dispatch-result
                  (case (:status @dispatch-result)
                    :returned (:value @dispatch-result)
                    :threw (throw (:throwable @dispatch-result))
                    (try
                      (let [response ((or (:dispatch-fn opts) dispatch!)
                                      opts author "wm-full-loop" target prompt)]
                        (swap! dispatched-turns inc)
                        (reset! dispatch-result {:status :returned :value response})
                        response)
                      (catch Throwable t
                        ;; A debugger retry reuses the retained transport
                        ;; result; it never sends a second correction request.
                        (reset! dispatch-result {:status :threw :throwable t})
                        (throw t))))))
              response (run-phase! opts phase-context
                                   :unmeasured-claim-correction-dispatch
                                   dispatch-once)
              correction-id (:job-id response)
              corrected-job
              (run-phase! opts phase-context :unmeasured-claim-correction-wait
                          #((or (:poll-fn opts) poll-job!) opts correction-id)
                          nil unmeasured-claim-correction-wait-terminal-condition)
              correction-before-gate
              (assoc base-record
                     :request {:job-id correction-id
                               :prompt prompt
                               :prompt-sha256 (sha256 prompt)}
                     :corrected {:job (retained-author-job corrected-job)}
                     :remaining-allowance 0)]
          (when (= "cancelled" (:state corrected-job))
            (unmeasured-claim-correction-failure!
             "Unmeasured claim correction job was cancelled"
             :correction-job-cancelled correction-before-gate))
          (when-not (and (string? correction-id)
                         (= correction-id (:job-id corrected-job))
                         (= author (:agent-id corrected-job)))
            (unmeasured-claim-correction-failure!
             "Unmeasured claim correction reply provenance did not match dispatch"
             :reply-provenance-mismatch correction-before-gate))
          (when-not (= "done" (:state corrected-job))
            (unmeasured-claim-correction-failure!
             "Unmeasured claim correction did not complete"
             :correction-job-not-done correction-before-gate))
          (let [{:keys [verdict reason]} (author-verdict corrected-job)]
            (when (= :unverifiable verdict)
              (unmeasured-claim-correction-failure!
               "Unmeasured claim correction did not contain a typed terminal reply"
               :corrected-author-response-malformed correction-before-gate))
            (when (= :refuse verdict)
              (let [card (raw-feature-card corrected-job)
                    repeated? (or (and card (already-satisfied-card? card))
                                  (already-satisfied-report? reason))]
                (when repeated?
                  ;; the bad case: the author repeats the claim. One round,
                  ;; then the existing typed refusal; no injury, no third
                  ;; contact.
                  (unmeasured-claim-terminal-refusal!
                   target author-job claim-observation
                   (assoc correction-before-gate :status :repeated-claim)))))
            {:author-job
             (assoc corrected-job :unmeasured-claim-correction
                    (assoc correction-before-gate
                           :status (if (= :done verdict) :real-work :typed-reason)))
             :unmeasured-claim-correction
             (assoc correction-before-gate
                    :status (if (= :done verdict) :real-work :typed-reason))}))))))

(defn unmeasured-claim-correction-state
  "Runs before the ordinary refusal/claim handling. When the author's
   completed job is an already-satisfied claim whose claim-mode measurement
   refused because the only artifact is the mission text, one correction
   round is offered in the same click (unmeasured-claim-correction-loop).
   Any other author response returns nil and is handled unchanged."
  [opts phase-context prompt-opts target mission mission-baseline dispatch
   dispatched-turns author-job author-repo]
  (let [correction-repository
        (or (get-in author-job [:author-response-corrections 0 :binding :repository])
            (get-in author-job [:unmeasured-claim-correction :binding :repository]))
        classification (author-refusal-classification
                        author-job
                        (or correction-repository
                            (get-in author-job [:artifact-binding :repo]) author-repo)
                        nil (some? correction-repository))]
    (when (= :already-satisfied (:outcome classification))
      (let [grounded (:grounded-commit classification)
            repository (some (fn [r] (when (and (= (:repo grounded) (.getName (io/file r)))
                                                (.isDirectory (io/file (str r) ".git"))) r))
                             (primary-repos))
            claim-context {:mission-baseline mission-baseline :dispatch dispatch}
            claim-observation (when repository
                                (claim-mode-observation claim-context repository
                                                        (:sha grounded) mission))]
        (when (and claim-observation
                   (= :refused (:status claim-observation))
                   (= :claim-mission-text-not-an-artifact (:reason claim-observation)))
          (unmeasured-claim-correction-loop
           opts phase-context (:author prompt-opts) target repository mission
           claim-context author-job dispatched-turns claim-observation))))))

(defn- review-evidence-correction-prompt
  [reviewer target author repo commit binding review-job review-gate]
  (str reviewer ": FULL-LOOP REVIEW EVIDENCE CORRECTION. Your completed review "
       "was refused only because the existing review-execution gate found required "
       "execution evidence missing. This is one bounded correction of your review "
       "response, not a new author build or permission to assert tool use.\n\n"
       "SELECTED TARGET: " (pr-str target) "\n"
       "IMPLEMENTATION AUTHOR: " author "\n"
       "REVIEWER OF RECORD: " reviewer "\n"
       "Repository: " repo "\n"
       "PINNED ARTIFACT REVISION: " commit "\n"
       "IMMUTABLE CORRECTION BINDING: " (pr-str binding) "\n"
       "EXACT GATE FINDING: " (pr-str review-gate) "\n"
       "ORIGINAL REVIEW JOB (RETAINED): "
       (pr-str (retained-review-job review-job)) "\n\n"
       "Perform the required repository checks against the pinned revision and "
       "report the actual commands/results. Do not edit, commit, redispatch author "
       "work, fill evidence counters, or claim tools you did not execute. Begin "
       "with exactly FULL_LOOP_REVIEW: APPROVE, FULL_LOOP_REVIEW: REQUEST_CHANGES "
       "<reason>, or FULL_LOOP_REVIEW: REJECT <reason>. The unchanged "
       "review-execution gate will evaluate the returned Agency job."))

(defn- review-correction-failure!
  [message reason correction]
  (throw (ex-info message
                  {:outcome :build-failed
                   :failure-kind :review-evidence-correction-refused
                   :failure-stage :reviewer-wait
                   :review-evidence-correction
                   (assoc correction :status :refused :reason reason)})))

(defn- review-evidence-correction-loop
  "Opt-in one-bounce correction for a completed review whose existing execution
  gate reports exactly :review-execution-evidence-missing. The actual job and
  gate trigger entry. The immutable binding is observed before dispatch and
  again after the reply; the same unchanged gate validates the corrected job."
  [opts phase-context reviewer author dispatched-turns target repo commit files
   artifact-binding review-job review-gate]
  (let [raw-allowance (get opts :review-evidence-corrections 0)
        _ (when-not (contains? #{0 1} raw-allowance)
            (throw (ex-info "Review evidence correction allowance must be 0 or 1"
                            {:outcome :build-failed
                             :failure-kind :review-evidence-correction-config-invalid
                             :failure-stage :reviewer-wait
                             :review-evidence-corrections raw-allowance})))
        allowance raw-allowance
        trigger? (and (pos? allowance)
                      (= "done" (:state review-job))
                      (= :review-execution-evidence-missing
                         (:failure-kind review-gate))
                      (not (:passed? review-gate))
                      (not= author reviewer))]
    (if-not trigger?
      {:review-job review-job :review-gate review-gate
       :review-evidence-corrections []}
      (let [before (observe-repo-head opts repo)
            binding {:target target :author author :reviewer reviewer
                     :repository repo :artifact-revision commit
                     :artifact-binding-sha256
                     (sha256 (select-keys artifact-binding
                                          [:repo :commit :observed-head
                                           :pre-dispatch-head :corroborates?]))
                     :checker-contract review-execution-gate-contract
                     :checker-contract-sha256
                     (sha256 review-execution-gate-contract)}
            base-record {:schema :wm/review-evidence-correction-v1
                         :allowance 1 :binding binding
                         :original {:job (retained-review-job review-job)
                                    :gate review-gate}
                         :before-head before}]
        (when-not (= commit (:head before))
          (review-correction-failure!
           "Reviewer evidence correction artifact changed before dispatch"
           :artifact-revision-changed-before-dispatch base-record))
        (let [prompt (review-evidence-correction-prompt
                      reviewer target author repo commit binding
                      review-job review-gate)
              dispatch-result (atom nil)
              dispatch-once
              (fn []
                (locking dispatch-result
                  (case (:status @dispatch-result)
                    :returned (:value @dispatch-result)
                    :threw (throw (:throwable @dispatch-result))
                    (try
                      (let [response ((or (:dispatch-fn opts) dispatch!)
                                      opts reviewer "wm-full-loop" target prompt)]
                        (swap! dispatched-turns inc)
                        (reset! dispatch-result
                                {:status :returned :value response})
                        response)
                      (catch Throwable t
                        ;; A debugger replay rethrows the retained transport
                        ;; result; it never performs a second external send.
                        (reset! dispatch-result {:status :threw :throwable t})
                        (throw t))))))
              response (run-phase! opts phase-context
                                   :review-evidence-correction-dispatch
                                   dispatch-once)
              expected-job-id (:job-id response)
              corrected-job
              (bind-dispatched-prompt
               (run-phase! opts phase-context :review-evidence-correction-wait
                           #((or (:poll-fn opts) poll-job!) opts expected-job-id)
                           nil review-evidence-correction-wait-terminal-condition)
               prompt)
              after (observe-repo-head opts repo)
              correction-before-check
              (assoc base-record
                     :request {:job-id expected-job-id
                               :prompt prompt
                               :prompt-sha256 (sha256 prompt)}
                     :corrected {:job (retained-review-job corrected-job)}
                     :after-head after
                     :remaining-allowance 0)]
          (when (= "cancelled" (:state corrected-job))
            (throw (ex-info "Agency job was cancelled"
                            {:outcome :cancelled
                             :failure-kind :operator-cancelled
                             :failure-stage :review-evidence-correction-wait
                             :job-id (:job-id corrected-job)
                             :terminal-code (:terminal-code corrected-job)
                             :terminal-message (:terminal-message corrected-job)
                             :review-evidence-correction
                             (assoc correction-before-check :status :cancelled)})))
          (when-not (and (string? expected-job-id)
                         (= expected-job-id (:job-id corrected-job))
                         (= reviewer (:agent-id corrected-job)))
            (review-correction-failure!
             "Reviewer evidence correction reply provenance did not match dispatch"
             :reply-provenance-mismatch correction-before-check))
          (when-not (= "done" (:state corrected-job))
            (review-correction-failure!
             "Reviewer evidence correction did not complete"
             :correction-job-not-done correction-before-check))
          (when-not (= commit (:head after))
            (review-correction-failure!
             "Reviewer evidence correction changed the pinned artifact revision"
             :artifact-revision-changed correction-before-check))
          (let [corrected-gate
                (try
                  (review-execution-gate files corrected-job)
                  (catch Throwable t
                    (review-correction-failure!
                     "Reviewer evidence correction result was malformed"
                     :corrected-review-evidence-malformed
                     (assoc correction-before-check
                            :checker-error {:class (.getName (class t))
                                            :message (ex-message t)
                                            :data (ex-data t)}))))
                correction (assoc-in correction-before-check
                                     [:corrected :gate] corrected-gate)]
            {:review-job corrected-job
             :review-gate corrected-gate
             :review-evidence-corrections
             [(assoc correction
                     :status (if (:passed? corrected-gate) :corrected :exhausted)
                     :reason (when-not (:passed? corrected-gate)
                               :review-execution-evidence-still-missing))]}))))))

(defn- review-findings-text
  "Return the complete reviewer reply only when a typed negative verdict
  carries nonblank findings. The complete reply is retained verbatim for the
  revision author; a bare negative marker does not authorize another turn."
  [review-job]
  (let [text (job-text review-job)
        [_ findings]
        (re-find
         #"(?ms)^FULL_LOOP_REVIEW:\s*(?:REQUEST_CHANGES|REJECT)\b[ \t]*(.*)$"
         text)]
    (when-not (str/blank? findings) text)))

(defn- review-record [round commit review-job review-gate]
  {:round round
   :commit commit
   :job-id (:job-id review-job)
   :verdict (review-verdict review-job)
   :text (job-text review-job)
   :gate review-gate})

(defn- revision-author-prompt
  ([author reviewer evidence-dir repo base-head target construction
    prior-commits findings]
   (revision-author-prompt author reviewer evidence-dir repo base-head false
                           target construction prior-commits findings))
  ([author reviewer evidence-dir repo base-head measured-acquisition?
    target construction prior-commits findings]
   (str author ": FULL-LOOP REVISION ROUND 2. The independent reviewer requested "
       "changes to your implementation. Amend the same selected target using new "
       "commits in the existing repository.\n\n"
       "SELECTED TARGET: " (pr-str target) "\n"
       (selected-cascade-line construction)
       "TARGET REPOSITORY: " (pr-str repo) "\n"
       "TARGET REPOSITORY BASE HEAD: " (pr-str base-head) "\n"
       "CONSTRUCTION CONTRACT: " (pr-str (prompt-construction construction)) "\n\n"
       ;; ⟨1⟩6: the retry knows the test it must satisfy — the same block the
       ;; first dispatch stated, rendered from the candidate's own
       ;; declarations (carried on the construction record).
       ;; A compiled construction's criteria are its compiled completion
       ;; checks, which acceptance-criterion-block reads from the
       ;; construction, not from the action: hand it the construction, as
       ;; the author prompt does (shot 4, S3, 2b item 6).
       (let [action (:selected-action construction)]
         (if (map? action)
           (let [block (acceptance-criterion-block
                        {:action (if (cascade-plan/compiled-cascade? construction)
                                   construction
                                   action)})]
             (if (map? block)
               (str "ACCEPTANCE CRITERIA: not stated (" (name (:reason block)) ")\n")
               block))
           ""))
       "YOUR PRIOR COMMIT SHAS: " (pr-str prior-commits) "\n"
       "REVIEWER VERDICT AND FINDINGS (VERBATIM):\n"
       findings "\n\n"
       (when measured-acquisition?
         "THIS ATTEMPT IS A DECLARED MEASURED-ACQUISITION ATTEMPT.\n")
       (evidence-deposit-instruction :author evidence-dir author reviewer
                                     measured-acquisition?)
       "Address the findings without widening scope. Preserve existing history: "
       "make new commits only; do not force-push, reset, amend, rebase, rewrite, "
       "or otherwise replace prior commits. Run the repository-required gates.\n"
       "REPOSITORY ARTIFACT CONTRACT: The amendment is a new commit in the TARGET "
       "REPOSITORY above, the same repository as your prior commits. The artifact "
       "gate observes only that repository; a commit in any other repository — "
       "including wherever a finding's file canonically lives, even when the "
       "reviewer's findings name that location — is an artifact-binding mismatch "
       "and the run refuses it. If the correction cannot be made there, make no "
       "commit and REFUSE with a typed reason.\n"
       "Report pattern application on one exact EDN line: "
       revision-pattern-use/author-marker
       " {:schema :wm/revision-pattern-application-claim-v1 "
       ":pattern <pattern-id> :dispatched-action-sha256 <digest> "
       ":artifact-commit <sha> :loci [{:path <changed-path> "
       ":evidence <specific checkable application>}]} . "
       "The values must describe the dispatched construction above and the new commit. "
       "Finish with FULL_LOOP_AUTHOR: DONE <new-commit-sha> and list validations. "
        "If no safe correction is possible, make no commit and finish with "
        "FULL_LOOP_AUTHOR: REFUSE <typed reason>.")))

(defn- revision-reviewer-prompt
  [{:keys [reviewer author attempt-evidence-dir measured-acquisition?]}
   target construction repo prior-commit revision-commit
   revision-author-job initial-review-job stop-lines]
  (str reviewer ": FULL-LOOP AMENDMENT RE-REVIEW. You are the same independent "
       "reviewer. " author " authored the bounded amendment. Review only that "
       "amendment and whether it resolves your "
       "original findings without regression.\n\n"
       "SELECTED TARGET: " (pr-str target) "\n"
       (selected-cascade-line construction)
       "Repository: " repo "\n"
       "CONSTRUCTION CONTRACT: " (pr-str (prompt-construction construction)) "\n"
       "PRIOR REVIEWED COMMIT: " prior-commit "\n"
       "AMENDMENT COMMIT: " revision-commit "\n"
       "ORIGINAL REVIEW (VERBATIM):\n" (job-text initial-review-job) "\n"
       "Revision author evidence: "
       (pr-str (select-keys revision-author-job
                            [:job-id :state :artifact-ref
                             :repo-observed-artifact-ref
                             :result-summary :execution])) "\n"
       "AUTHOR PATTERN APPLICATION CLAIM: "
       (pr-str (revision-pattern-use/author-claim (job-text revision-author-job))) "\n"
       (when (seq stop-lines)
         (str "Prior STOP-THE-LINE findings remain in force: "
              (pr-str (prompt-findings stop-lines)) "\n"))
       (evidence-deposit-instruction :reviewer attempt-evidence-dir author reviewer
                                     measured-acquisition? target)
       "\nInspect the amendment commit and its delta from the prior reviewed commit. "
       "Do not edit or commit. Execute the repository-required static checks and "
       "relevant tests yourself; an APPROVE without executed tool evidence is invalid.\n\n"
       "BEGIN with exactly one verdict line:\n"
       "FULL_LOOP_REVIEW: APPROVE\n"
       "or FULL_LOOP_REVIEW: REQUEST_CHANGES <reason>\n"
       "or FULL_LOOP_REVIEW: REJECT <reason>\n"
       "Then independently verify the structured author application against the "
       "amendment delta and dispatched construction. Emit one exact EDN line: "
       revision-pattern-use/reviewer-marker
       " {:schema :wm/revision-pattern-application-review-v1 :verdict :verified "
       ":pattern <pattern-id> :dispatched-action-sha256 <digest> "
       ":artifact-commit <sha> :loci-sha256 <digest-of-author-loci>} . "
       "Omit it or use :verdict :refused when the application is not independently checkable. "
       "You may add FULL_LOOP_REVIEWER_NOTE: <short note>."))

(def ^:private commit-ish-pattern
  "A git object name: 7-40 hex digits. Short refs are normal here — an Agency
  artifact-ref is often abbreviated (e.g. \"5818c67\")."
  #"(?i)\A[0-9a-f]{7,40}\z")

(defn commit-ish?
  "Does this even LOOK like a commit?

  find-commit-repo happily shells `git cat-file -e <x>^{commit}` for any string,
  so a value that is not a commit at all fails identically to a well-formed sha
  that does not exist. Those are different faults and were being reported as the
  same one: on 2026-08-20 a cure turn had its claimed commit extracted as
  \"/test_fm001_budgeted_solve.py\" — a file path — and the bounce was rejected
  :cure-commit-unresolved, which blames the author for naming a bad commit when
  in fact nothing ever extracted a commit."
  [commit]
  (boolean (and (string? commit) (re-matches commit-ish-pattern commit))))

(defn- run-revision-round
  "Run at most one revise-and-resubmit round. With no typed findings or a
  zero revision budget, return the original artifact and review unchanged."
  [opts phase-context author reviewer dispatched-turns target construction
   repo commit files author-job artifact-binding review-job review-gate stop-lines]
  (let [findings (review-findings-text review-job)
        revise? (and (pos? (long (or (:revision-rounds opts) 0)))
                     (= "done" (:state review-job))
                     findings)]
    (if-not revise?
      {:commit commit :repo repo :files files :author-job author-job
       :artifact-binding artifact-binding :review-job review-job
       :review-gate review-gate}
      (let [cascade-blocker
            (cascade-revision/blocker
             target :reviewer-verdict :review-request-changes
             {:review-job (:job-id review-job)
              :findings-sha256 (sha256 findings)})
            cascade-revision-result
            (cascade-revision/revise-from-blocker
             {:mission (:mission-entry construction)
              :construction construction
              :blocker cascade-blocker
              :proposals-fn (or (:cascade-revision-proposals-fn opts)
                                (:cascade-revision-proposals-fn *runtime-defaults*))
              :producer-context
              {:evidence-root (some-> (:attempt-evidence-dir opts)
                                      (io/file "cascade-revision"))
               :ask!
               (fn [prompt]
                 (let [response ((or (:dispatch-fn opts) dispatch!)
                                 opts author "wm-cascade-revision" target prompt)
                       job (do (swap! dispatched-turns inc)
                               ((or (:poll-fn opts) poll-job!) opts (:job-id response)))]
                   (when-not (= "done" (:state job))
                     (throw (ex-info "Cascade revision interpretation did not complete"
                                     {:outcome :incomplete
                                      :failure-stage :cascade-revision-interpretation
                                      :job job})))
                   (job-text job)))}
              :pattern-feedback
              (or (get (:cascade-feedback-metadata opts) target)
                  (get (:cascade-feedback-metadata opts) :wm/global))})
            effective-construction
            (cascade-revision/apply-to-construction
             construction cascade-revision-result)
            ;; The reviewer must be pointed at what the AUTHOR actually
            ;; committed. `commit` can still be the pre-dispatch head when the
            ;; attempt was bound before authoring, and sending that makes the
            ;; reviewer read an unrelated commit and reject the revision on
            ;; artifact-binding grounds — measured on
            ;; repair-canary-067cd51a, where prior-commits carried the base
            ;; head (a trigger-classification test commit) rather than the
            ;; repair under review.
            ;;
            ;; artifact-binding/:commit is set only when the observation was
            ;; VALID (changed, descendant, inside the author window), so it is
            ;; the authored commit or nil — never a guess. commit-ish? keeps a
            ;; malformed binding out of the prompt; anything that is not a git
            ;; object name falls back rather than being sent as one.
            observed-author-commit (:commit artifact-binding)
            prior-commits [(if (commit-ish? observed-author-commit)
                             observed-author-commit
                             commit)]
            pre-revision-head (observe-repo-head opts repo)
            revision-selected-action (:revised cascade-revision-result)
            revision-dispatched-action (:selected-action effective-construction)
            revision-selected-step
            (:enacted-step (enacted-step-pattern revision-selected-action))
            revision-dispatched-step
            (:enacted-step (enacted-step-pattern revision-dispatched-action))
            revision-dispatch-base
            {:schema :wm/revision-selection-dispatch-v1
             :verdict (if (and (= revision-selected-action revision-dispatched-action)
                               (= revision-selected-step revision-dispatched-step))
                        :match :typed-divergence)
             :selected-action-sha256 (identity/digest revision-selected-action)
             :dispatched-action-sha256 (identity/digest revision-dispatched-action)
             :selected-step-sha256 (identity/digest revision-selected-step)
             :dispatched-step-sha256 (identity/digest revision-dispatched-step)
             :selected-step revision-selected-step
             :dispatched-step revision-dispatched-step}
            revision-response
            (run-phase!
             opts phase-context :revision-dispatch
             #(charge-dispatched-turn! opts dispatched-turns author
                "wm-full-loop" target
                (revision-author-prompt author reviewer
                                        (:attempt-evidence-dir opts)
                                        repo pre-revision-head
                                        (:measured-acquisition? opts)
                                        target effective-construction
                                        prior-commits findings)))
            revision-author-job
            (run-phase!
             opts phase-context :revision-wait
             #((or (:poll-fn opts) poll-job!) opts (:job-id revision-response))
             nil revision-wait-terminal-condition)
            _ (throw-if-cancelled! revision-author-job :revision-wait)
            _ (when-not (= "done" (:state revision-author-job))
                (throw
                 (ex-info "Revision author job did not complete"
                          {:outcome :build-failed
                           :failure-stage :revision-wait
                           :author-job revision-author-job
                           :review-job review-job
                           :commit commit
                           :reviews [(review-record 1 commit review-job review-gate)]})))
            _ (throw-if-author-refused! revision-author-job target :revision-wait)
            revision-build
            (run-phase!
             opts phase-context :revision-build
             #(let [binding (fresh-artifact-binding
                             opts repo pre-revision-head revision-author-job)
                    revision-commit (:commit binding)
                    build (when revision-commit
                            (resolve-target-build opts repo revision-commit))]
                (when-not (and revision-commit
                               (not= commit revision-commit)
                               (:repo build)
                               (vector? (:files build)))
                  (throw
                   (ex-info "Revision completed without a verifiable new commit"
                            {:outcome :build-failed
                             :failure-kind :artifact-binding-mismatch
                             :failure-stage :revision-build
                             :author-job revision-author-job
                             :review-job review-job
                             :commit commit
                             :artifact-binding binding
                             :reviews
                             [(review-record 1 commit review-job review-gate)]})))
                (when-not (= repo (:repo binding) (:repo build))
                  (throw
                   (ex-info "Revision artifact resolved outside the reviewed repository"
                            {:outcome :build-failed
                             :failure-kind :artifact-binding-mismatch
                             :failure-stage :revision-build
                             :author-job revision-author-job
                             :review-job review-job
                             :commit commit
                             :artifact-binding binding
                             :resolved-repository (:repo build)
                             :reviews
                             [(review-record 1 commit review-job review-gate)]})))
                {:commit revision-commit
                 :repo (:repo build)
                 :files (:files build)
                 :artifact-binding binding}))
            revision-commit (:commit revision-build)
            effective-author-job
            (-> (merge author-job revision-author-job)
                (assoc :repo-observed-artifact-ref revision-commit
                       :artifact-binding (:artifact-binding revision-build)
                       :revision-of (:job-id author-job)))
            re-review-prompt-text
            (revision-reviewer-prompt
             (assoc opts :reviewer reviewer)
             target effective-construction repo commit revision-commit
             effective-author-job review-job stop-lines)
            re-review-response
            (run-phase!
             opts phase-context :re-review-dispatch
             #(charge-dispatched-turn! opts dispatched-turns reviewer
                "wm-full-loop" target
                re-review-prompt-text))
            initial-re-review-job
            (run-phase!
             opts phase-context :re-review-wait
             #((or (:poll-fn opts) poll-job!) opts (:job-id re-review-response))
             nil re-review-wait-terminal-condition)
            retry-re-review? (author-infrastructure-failure? initial-re-review-job)
            retry-re-review-response
            (when retry-re-review?
              (run-phase!
               opts phase-context :re-review-retry-dispatch
               #(charge-dispatched-turn! opts dispatched-turns reviewer
                  "wm-full-loop" target re-review-prompt-text)))
            re-review-job
            (bind-dispatched-prompt
             (if retry-re-review?
               (run-phase! opts phase-context :re-review-retry-wait
                           #((or (:poll-fn opts) poll-job!) opts
                             (:job-id retry-re-review-response))
                           nil re-review-retry-wait-terminal-condition)
               initial-re-review-job)
             re-review-prompt-text)
            _ (throw-if-cancelled! re-review-job :re-review-wait)
            re-review-gate
            (review-execution-gate (:files revision-build) re-review-job)
            reviews [(review-record 1 commit review-job review-gate)
                     (review-record 2 revision-commit
                                    re-review-job re-review-gate)]]
        (let [action-dispatch
              (assoc revision-dispatch-base :evidence
                     {:boundary :revision-author-contract
                      :author-job (:job-id revision-author-job)
                      :reviewer-job (:job-id re-review-job)})
              pattern-use-observation
              (revision-pattern-use/observation
               {:author-text (job-text revision-author-job)
                :reviewer-text (job-text re-review-job)
                :pattern (get-in cascade-revision-result [:proposal-production :pattern])
                :pattern-source (get-in cascade-revision-result
                                        [:proposal-production :pattern-source])
                :action-sha256 (:dispatched-action-sha256 action-dispatch)
                :artifact-commit revision-commit
                :reviewer-job-id (:job-id re-review-job)
                :reviewer-verdict (review-verdict re-review-job)})]
        {:commit revision-commit
         :repo (:repo revision-build)
         :files (:files revision-build)
         :author-job effective-author-job
         :artifact-binding (:artifact-binding revision-build)
         :review-job re-review-job
         :review-gate re-review-gate
         :reviews reviews
         :revision {:round 2
                    :commits [commit revision-commit]
                    :author-job (:job-id revision-author-job)
                    :cascade-revision cascade-revision-result
                    :selection-dispatch action-dispatch
                    :pattern-use-observation pattern-use-observation
                    :artifact-binding {:commit revision-commit}
                    :review (second reviews)}})))))

(defn- genuine-reviewer-falsification?
  "Only an applicable-check failure is a finding about the reviewed artifact.
  Verification/schema/input failures belong to the falsifier infrastructure and
  must not be handed to the author as implementation feedback."
  [verification]
  (= :reviewer-falsifier-applicable-check-failed (:reason verification)))

(defn- reviewer-falsifier-review-job
  "Adapt a genuine machine finding to the existing, bounded revision seam."
  [verification]
  {:job-id (str "reviewer-falsifier/" (or (get-in verification [:receipt :receipt/id])
                                           "unidentified"))
   :reviewer-falsifier/synthetic? true
   :state "done"
   :result-summary
   (str "FULL_LOOP_REVIEW: REQUEST_CHANGES "
        "The reviewer falsifier rejected the reviewed artifact.\n"
        "REVIEWER FALSIFIER FINDING (VERBATIM):\n"
        (pr-str verification))})

(defn- find-commit-repo [commit]
  (some (fn [repo]
          (let [r (git repo "cat-file" "-e" (str commit "^{commit}"))]
            (when (zero? (:exit r)) repo)))
        (primary-repos)))

(defn- commit-files [repo commit]
  (let [r (git repo "diff-tree" "--no-commit-id" "--name-only" "-r" commit)]
    (when-not (zero? (:exit r))
      (throw (ex-info "Cannot inspect authored commit"
                      {:outcome :build-failed :repo repo :commit commit :error (:err r)})))
    (vec (remove str/blank? (str/split-lines (:out r))))))

(defn resolve-build
  "Resolve an Agency artifact-ref to one Futon repository and its changed files.
  Returns nil for anything that is not commit-shaped, rather than probing every
  repository with it."
  ([commit]
   (when (commit-ish? commit)
     (when-let [repo (find-commit-repo commit)]
       {:repo repo :files (commit-files repo commit)})))
  ([commit target-repo]
   ;; Shared Git objects do not identify the commissioned working tree.
   ;; With an explicit target, never fall back to scanning sibling repos.
   (when (and (commit-ish? commit) (string? target-repo)
              (not (str/blank? target-repo)))
     (let [top (git target-repo "rev-parse" "--show-toplevel")]
       (when (and (zero? (:exit top))
                  (= (.getCanonicalPath (io/file target-repo))
                     (.getCanonicalPath (io/file (str/trim (:out top)))))
                  (zero? (:exit (git target-repo "cat-file" "-e"
                                     (str commit "^{commit}")))))
         {:repo target-repo :files (commit-files target-repo commit)})))))

(defn- resolve-target-build [opts target-repo commit]
  (if-let [resolve-fn (:resolve-build-fn opts)]
    (resolve-fn commit)
    (resolve-build commit target-repo)))

(defn- commit-message
  "The full message of COMMIT in REPO, or nil when Git cannot show it."
  [repo commit]
  (let [r (git repo "log" "-1" "--format=%B" commit)]
    (when (zero? (:exit r)) (:out r))))

(defn claimed-commit-cites-target
  "Whether an existing-artifact claim's commit is visibly work on the
  selected target. It cites the target when its MESSAGE contains the target
  id, or one of its changed FILES is the selected mission's source file (by
  file name), or one of its changed FILES carries the target id in its path.

  Click fc2e27e3 (2026-10-30, run 2026-10-30-e5f08d91, M-typed-memories):
  the author answered in 27 s by claiming futon3c 7aac5ca07, an inbox-zero
  promotion whose message says `Mission: M-giraffe` and whose only file is
  `holes/excursions/E-argument-game-search.md`. The claim qualified for
  review on commit existence alone, a reviewer seat was dispatched and
  charged, and the click closed :reviewed-claim-refused four hours later.
  This check refuses such a claim before any dispatch. It never approves:
  a citing commit still goes to the reviewer, who judges satisfaction.
  Lean: `DarkTower/WarMachine/AlreadySatisfiedReview.lean` revision 2,
  `Evidence.citesTarget` and `Result.claimNotOnTarget`
  (`noncited_closes_without_review`, `close_eq_closeByReview_of_cites`)."
  [{:keys [target source-path message files]}]
  (let [target (str target)
        files (vec (or files []))
        source-name (when (string? source-path) (.getName (io/file source-path)))
        message-cites? (and (not (str/blank? target)) (string? message)
                            (str/includes? message target))
        source-file (when source-name
                      (some #(when (= source-name (.getName (io/file %))) %) files))
        target-path (when-not (str/blank? target)
                      (some #(when (str/includes? % target) %) files))]
    {:cites? (boolean (or message-cites? source-file target-path))
     :target target
     :message-cites-target? (boolean message-cites?)
     :source-file source-file
     :target-path target-path
     :files files}))

(declare review-cited-already-satisfied-claim!)

(defn review-already-satisfied-claim!
  "Review an existing-artifact claim through the ordinary dispatch/poll ports.
  Existence qualifies the claim for review; it does not supply the verdict.
  A claimed commit that does not cite the selected target
  (`claimed-commit-cites-target`) is refused here, before any reviewer is
  dispatched or charged, as `:claimed-artifact-not-on-selected-target`."
  ([opts phase-context prompt-opts target mission construction author-job
    classification charge!]
   (review-already-satisfied-claim! opts phase-context prompt-opts target
                                    mission construction author-job classification
                                    charge! nil))
  ([opts phase-context prompt-opts target mission construction author-job
    classification charge! claim-context]
   (let [grounded (:grounded-commit classification)
        commit (:sha grounded)
        repository (some (fn [r] (when (and (= (:repo grounded) (.getName (io/file r)))
                                            (.isDirectory (io/file r ".git"))) r))
                         (primary-repos))
        build (resolve-target-build opts repository commit)
        repo (:repo build)
        files (:files build)
        _ (when-not (and repo (vector? files))
            (throw (ex-info "Already-satisfied artifact cannot be resolved"
                            {:outcome :build-failed :failure-kind :artifact-binding-mismatch})))
        source (:source mission)
        _ (when-not (and (string? (:path source)) (string? (:sha256 source)))
            (throw (ex-info "Selected completion definition has no source pin"
                            {:outcome :build-failed :failure-kind :review-completion-source-unavailable})))
        source-file (io/file (:path source))
        source-bytes (Files/readAllBytes (.toPath source-file))
        _ (when-not (= (:sha256 source) (sha256-bytes source-bytes))
            (throw (ex-info "Selected completion definition changed before review"
                            {:outcome :build-failed :failure-kind :review-completion-source-mismatch})))
        completion-text (String. source-bytes "UTF-8")
        citation (claimed-commit-cites-target
                  {:target target
                   :source-path (:path source)
                   :message ((or (:commit-message-fn opts) commit-message) repo commit)
                   :files files})]
    (if-not (:cites? citation)
      {:outcome :guardrail-refusal
       :failure-kind :claimed-artifact-not-on-selected-target
       :failure-stage :author-wait
       :target target :commit commit :grounded-commit grounded
       :author-job author-job
       :claim-citation citation
       :refusal-reason (str "Claimed existing commit " commit " in " (:repo grounded)
                            " does not cite the selected target " (pr-str target)
                            ": its message does not name the target and its "
                            (count files) " changed file(s) are neither the target's "
                            "mission file nor a path carrying the target id. "
                            "Refused before reviewer dispatch.")
       :reviewed-claim-refused? false
       :claim-refused-before-review? true}
      (review-cited-already-satisfied-claim!
       opts phase-context prompt-opts target mission construction author-job
       charge! grounded commit repo files completion-text citation claim-context)))))

(defn- claim-measured?
  "A mission claim needs an admitted measurement of its selected wants. Only a
  non-mission target, which selects no wants, may close without one, so a
  missing baseline or dispatch cannot pass a mission claim unmeasured."
  [target claim-observation]
  (if (str/starts-with? (str target) "M-")
    (= :admitted (:status claim-observation))
    (or (nil? claim-observation)
        (= :admitted (:status claim-observation)))))

(defn- claim-mode-observation
  "Claim-mode selected-want measurement, shared verbatim by the claim review
  and the UNMEASURED-CLAIM-NO-WAY-OUT correction gate so the two paths can
  never disagree about which wants are unmeasured. Measurement semantics are
  unchanged: this is one composition site for the projection the claim
  review already ran."
  [claim-context repo commit mission]
  (when (and (map? claim-context)
             (:dispatch claim-context)
             (:mission-baseline claim-context))
    (mission-observation/project
     {:baseline (:mission-baseline claim-context)
      :dispatch (:dispatch claim-context)
      :repository repo :after-revision commit
      :after-rows
      (mission-observation/capture-after
       {:dispatch (:dispatch claim-context)
        :repository repo :revision commit})
      :claim {:mission-source-path (get-in mission [:source :path])}})))

(defn- review-cited-already-satisfied-claim!
  "The reviewer dispatch for an existing-artifact claim whose commit cites
  the selected target. Split from `review-already-satisfied-claim!` so the
  mechanical citation refusal sits before the first charge."
  [opts phase-context prompt-opts target mission construction author-job
   charge! grounded commit repo files completion-text citation claim-context]
  (let [;; ALREADY-SATISFIED-WANTS-UNMEASURED (run 4955b6e6): existence and a
        ;; reviewer verdict are not a measurement. When the caller supplies
        ;; the retained pre-author baseline and the selected dispatch, every
        ;; selected want is measured at the REVIEWED commit in claim mode
        ;; (true-before is the claim's own assertion; the mission text is
        ;; never an artifact). No admitted measurement -> the claim is NOT
        ;; accepted; the honest refusal stands.
        claim-observation
        (claim-mode-observation claim-context repo commit mission)
        prompt (str (reviewer-prompt prompt-opts target construction repo commit author-job [])
                    "\nALREADY-SATISFIED CLAIM: no new implementation is claimed. Judge whether "
                    "this exact existing commit satisfies the selected task, not merely whether it exists.\n"
                    "MISSION TEXT IS NOT AN ARTIFACT: the mission's own completion definition "
                    "(its markdown and check strings) can never be the existing artifact for this "
                    "claim, whatever its checkboxes say. A claim whose only evidence is the mission "
                    "text must not be approved.\n"
                    "SELECTED TASK COMPLETION DEFINITION / RETAINED MISSION:\n" (pr-str mission) "\n" completion-text
                    "\nA task-satisfaction refusal is ordinary; if the apparatus itself is defective, "
                    "also return FULL_LOOP_APPARATUS_DEFECT: <specific reason>.\n")
        response (run-phase! opts phase-context :reviewer-dispatch
                   #(let [r ((or (:dispatch-fn opts) dispatch!) opts (:reviewer prompt-opts)
                             "wm-full-loop" target prompt)]
                      (charge!)
                      r))
        job (run-phase! opts phase-context :reviewer-wait
              #((or (:poll-fn opts) poll-job!) opts (:job-id response))
              nil #(claim-reviewer-wait-terminal-condition (:job-id response) %))
        _ (when-not (and (= "done" (:state job)) (= (:job-id response) (:job-id job)))
            (throw (ex-info "Claim reviewer did not complete the dispatched job"
                            {:outcome :build-failed :failure-kind :review-job-binding-mismatch
                             :review-job job})))
        job (assoc job :prompt prompt)
        verdict (review-verdict job)
        gate (review-execution-gate files job)
        apparatus (second (re-find #"(?m)^FULL_LOOP_APPARATUS_DEFECT:\s*(.+)$" (job-text job)))
        measured? (claim-measured? target claim-observation)
        unmeasured? (and (= :approve verdict) (not measured?))
        accepted? (and (= :approve verdict) (:passed? gate) (:executed? gate)
                       (pos? (or (:tool-events gate) 0))
                       measured?)
        ;; An unmeasured claim is the author's answer failing, not the
        ;; apparatus, so it refuses the claim without opening an injury.
        refused? (and (or (#{:reject :request-changes} verdict) unmeasured?)
                      (not apparatus))
        outcome (cond accepted? :already-satisfied refused? :guardrail-refusal :else :build-failed)
        kind (cond accepted? :already-satisfied
                   (and refused? unmeasured?) :already-satisfied-wants-unmeasured
                   refused? :reviewed-claim-refused
                   apparatus :reviewer-apparatus-defect :else :review-execution-evidence-missing)]
    {:outcome outcome :failure-kind kind :failure-stage :author-wait
     :target target :commit commit :grounded-commit grounded
     :author-job author-job :review-job job :review-verdict verdict :review-gate gate
     :mission-observation claim-observation
     :claim-citation citation
     :refusal-reason
     (when-not accepted?
       (or apparatus
           (when unmeasured?
             (str "Claim not accepted: selected wants are not admitted by "
                  "claim-mode measurement at the reviewed commit "
                  commit ": " (pr-str (select-keys claim-observation
                                                   [:status :reason :token]))))
           (job-text job)))
     :reviewed-claim-refused? (boolean refused?)}))

(defn- reviewed-mission-entry
  "Advance a selected mission's source pin only when its current bytes are
  exactly the bytes in the reviewed commit. Selection intentionally pins the
  pre-author source; a legitimate mission edit would otherwise look like
  ambient source drift at the reviewer falsifier. Any path, Git, or byte
  disagreement leaves the original pin in place and therefore still refuses."
  [mission repo commit]
  (let [source-path (get-in mission [:source :path])]
    (if (and (string? source-path) (string? repo) (string? commit))
      (try
        (let [repo-file (.getCanonicalFile (io/file repo))
              source-file (.getCanonicalFile (io/file source-path))
              repo-path (.toPath repo-file)
              source-nio-path (.toPath source-file)]
          (if (and (.startsWith source-nio-path repo-path) (.isFile source-file))
            (let [relative (str (.relativize repo-path source-nio-path))
                  committed (git repo "show" (str commit ":" relative))
                  current-bytes (java.nio.file.Files/readAllBytes source-nio-path)
                  current (String. current-bytes "UTF-8")]
              (if (and (zero? (:exit committed)) (= current (:out committed)))
                (assoc-in mission [:source :sha256] (sha256-bytes current-bytes))
                mission))
            mission))
        (catch Throwable _ mission))
      mission)))

(defn- artifact-only-files? [files]
  (and (seq files)
       (every? #(or (str/includes? % "data/fold-turns")
                    (str/includes? % "fold-escrow")
                    (str/includes? % "selection-authoring-flights")
                    (str/includes? % "overnight-flights"))
               files)))

(defn- build-cure-validation
  "Run the two qualifying author-deliverable validations. Returns nil on
  success, or a map describing the failure on failure. Only artifact-only
  and feature-card-missing-or-invalid are curable — nothing else."
  [files author-job commit target]
  (cond
    (or (empty? files) (artifact-only-files? files))
    {:failure-kind :artifact-only
     :error-message "Authored commit is artifact-only"
     :ex-data {:outcome :artifact-only :commit commit :files files}}
    :else
    (let [{:keys [card reason source]} (feature-card-validation author-job)]
      (when-not card
        {:failure-kind :feature-card-missing-or-invalid
         :error-message (str "Author feature card is invalid: " (name reason)
                             " (source " (name source) ")")
         :ex-data {:outcome :build-failed
                   :failure-kind :feature-card-missing-or-invalid
                   :feature-card-invalid-reason reason
                   :feature-card-source source
                   :failure-stage :build-resolution
                   :commit commit
                   :target target
                   :files files
                   :author-job author-job}}))))

(defn- cure-commit-candidate
  "Choose the commit claimed by a bounded cure.

  Prefer repository observation, then the runner's own parsing of the
  FULL_LOOP_AUTHOR terminal marker, before Agency's separately extracted
  :artifact-ref.  The live card-only cure named the existing commit correctly
  in its terminal marker while Agency extracted a path from intervening prose.
  An explicitly malformed terminal claim remains malformed and is rejected by
  the existing typed gate below."
  [commit cure-observed cure-artifact-ref cure-job]
  (let [{:keys [verdict detail]} (author-verdict cure-job)
        terminal-commit (when (= :done verdict)
                          (some-> detail (str/split #"\s+" 2) first))]
    (or cure-observed terminal-commit cure-artifact-ref commit)))

(defn- build-cure-loop
  "Bounded cure loop wrapping the artifact-only and feature-card validations.
  On a qualifying failure, if retries remain, dispatches a cure job to the
  SAME author agent, polls it, re-resolves the build, and re-runs the same
  validations. When retries are exhausted, throws exactly as today (same
  outcome, same failure-kind, same repair-obligation path) with :build-retries
  included in the ex-data. Returns a map with the final :commit, :repo,
  :files, :author-job, :artifact-binding, and :build-retries. The artifact
  binding advances with each successfully observed cure commit, so subsequent
  validation and retries are bound to the artifact they actually inspect.

  When :build-cure-retries is 0, no cure is attempted and the behavior is
  byte-identical to the pre-cure throws."
  [opts phase-context author dispatched-turns
   target commit repo files author-job fresh-author? artifact-binding]
  (let [max-retries (:build-cure-retries opts 0)]
    (loop [commit commit
           repo repo
           files files
           author-job author-job
           artifact-binding artifact-binding
           retries-left max-retries
           build-retries []]
      (if-let [failure (build-cure-validation files author-job commit target)]
        (if (pos? retries-left)
          ;; Bounce: dispatch cure to the same author agent.
          (let [{:keys [failure-kind error-message]} failure
                ;; Quote the ACTUAL durable prefix (:result-summary), not
                ;; job-text: job-text concatenates event narration, so
                ;; attempt-051's cure prompt buried the preserved prefix in
                ;; pages of prose and the cure reply led with prose too.
                job-prefix-text (:result-summary author-job)
                cure-prompt (build-cure-prompt author target commit error-message
                                               failure job-prefix-text)
                ;; Fresh pre-cure snapshot: the original pre-dispatch window
                ;; cannot bind a commit made during the cure turn, and
                ;; fresh-artifact-binding needs the {:head :observed-at-ms}
                ;; map, not the bare sha the first binding recorded.
                cure-pre-head (when fresh-author?
                                (observe-repo-head opts (:repo artifact-binding)))
                cure-response
                (run-phase! opts phase-context :build-cure-dispatch
                            #(charge-dispatched-turn! opts dispatched-turns author
                               "wm-full-loop" target cure-prompt))
                cure-job-id (:job-id cure-response)
                cure-job
                (run-phase! opts phase-context :build-cure-wait
                            #((or (:poll-fn opts) poll-job!) opts cure-job-id)
                            nil build-cure-wait-terminal-condition)
                _ (throw-if-cancelled! cure-job :build-cure-wait)
                _ (throw-if-author-refused! cure-job target :build-cure-wait)
                ;; Re-resolve the build: the commit may have changed.
                cure-artifact-ref (:artifact-ref cure-job)
                cure-binding (when fresh-author?
                               (fresh-artifact-binding opts
                                                       (:repo artifact-binding)
                                                       cure-pre-head
                                                       cure-job))
                cure-observed (:commit cure-binding)
                new-commit (cure-commit-candidate commit cure-observed
                                                  cure-artifact-ref cure-job)
                commit-changed? (and new-commit (not= new-commit commit))
                new-build (when commit-changed?
                            (resolve-target-build opts repo new-commit))]
            (if (and commit-changed? (nil? new-build))
              ;; Fail closed: the cure turn claims a NEW commit that resolves
              ;; to no repository. The old binding of new-repo/new-files fell
              ;; back to the PRIOR file list here, so a card-only validation
              ;; would have declared the bounce cured and bound the phantom
              ;; sha downstream. Reject the bounce wholesale instead.
              ;;
              ;; The rejection is TYPED by which fault it is. A well-formed sha
              ;; that no repository has is :cure-commit-unresolved — the author
              ;; named a commit that is not there. A value that is not
              ;; commit-shaped at all is :cure-commit-malformed — nothing
              ;; extracted a commit, so the fault is upstream in extraction and
              ;; the author is not the one to look at. Both still reject.
              (recur commit repo files author-job artifact-binding
                     (dec retries-left)
                     (conj build-retries
                           {:failure-kind failure-kind
                            :error error-message
                            :cure-job-id cure-job-id
                            :cured? false
                            :cure-rejected (if (commit-ish? new-commit)
                                             :cure-commit-unresolved
                                             :cure-commit-malformed)
                            :claimed-commit new-commit}))
              (let [new-repo (or (:repo new-build) repo)
                    new-files (or (:files new-build) files)
                    new-artifact-binding
                    (if (and fresh-author?
                             cure-observed
                             (= new-commit cure-observed))
                      cure-binding
                      artifact-binding)
                    new-author-job (cond-> cure-job
                                     (and fresh-author? cure-observed)
                                     (assoc :repo-observed-artifact-ref cure-observed
                                            :artifact-binding cure-binding))
                    ;; Re-run the same validations to determine if cured.
                    still-failing? (build-cure-validation new-files new-author-job
                                                          new-commit target)
                    cured? (nil? still-failing?)
                    retry-entry {:failure-kind failure-kind
                                 :error error-message
                                 :cure-job-id cure-job-id
                                 :cured? cured?}]
                (if cured?
                  ;; Cured: proceed with the new values.
                  {:commit new-commit :repo new-repo :files new-files
                   :author-job new-author-job
                   :artifact-binding new-artifact-binding
                   :build-retries (conj build-retries retry-entry)}
                  ;; Not cured yet: try again if retries remain.
                  (recur new-commit new-repo new-files new-author-job
                         new-artifact-binding
                         (dec retries-left)
                         (conj build-retries retry-entry))))))
          ;; Retries exhausted: throw exactly as today. When no bounces
          ;; occurred (retries was 0), the ex-data is byte-identical to
          ;; the pre-cure throw — :build-retries is only included when at
          ;; least one bounce was attempted.
          (throw
           (ex-info (:error-message failure)
                    (cond-> (:ex-data failure)
                      (seq build-retries)
                      (assoc :build-retries build-retries)))))
        ;; No failure: pass through with empty (or accumulated) retries.
        {:commit commit :repo repo :files files
         :author-job author-job
         :artifact-binding artifact-binding
         :build-retries build-retries}))))

(defn- implementation-id [commit]
  (str "full-loop/implementation/" commit))

(defn- discharge-id
  "An attempt ordinal is local to a cohort store. Include the run identity as
  well: cohort names are reusable across stores/re-runs. Nil cohort denotes a
  non-cohort opportunity; the run id is still mandatory. Encoding components
  separately prevents slashes or percent escapes from aliasing another id."
  [cohort-id run-id attempt-id]
  (let [component (fn [value]
                    (let [s (if (keyword? value) (subs (str value) 1) value)]
                      (when-not (and (string? s) (not (str/blank? s)))
                        (throw (ex-info "Discharge requires a complete execution identity"
                                        {:failure-kind :discharge-identity-invalid
                                         :cohort-id cohort-id :run-id run-id
                                         :attempt-id attempt-id})))
                      (java.net.URLEncoder/encode s "UTF-8")))]
    (str "full-loop/discharge/"
         (when (some? cohort-id) (str "cohort/" (component cohort-id) "/"))
         "run/" (component run-id) "/attempt/" (component attempt-id))))

(defn- grounding-construction-props
  "Return durable construction provenance, revalidating production actions at
   the final write boundary. In particular, a fire-pattern artifact may change
   while the author or reviewer is working; a construction-time digest is not
   authority to ground different bytes later."
  [target construction]
  (let [kind (:construction-kind construction)
        selected-action (:selected-action construction)
        actuation-contract (:actuation-contract construction)
        repair-contract (:repair-contract construction)]
    (when (= :fire-pattern-actuation kind)
      (let [current (patterns/actuation-construction selected-action)]
        (when-not (and current
                       (= target (:mission current))
                       (= selected-action (:selected-action current))
                       (= actuation-contract (:actuation-contract current)))
          (throw (ex-info "Fire-pattern construction is stale or inconsistent"
                          {:outcome :grounding-failed
                           :target target
                           :construction-kind kind
                           :selected-action selected-action})))))
    (cond-> {:implementation/construction-kind kind
             :implementation/selected-action selected-action}
      (selected-cascade {:action selected-action})
      (assoc :implementation/selected-cascade
             (selected-cascade {:action selected-action}))

      actuation-contract
      (assoc :implementation/actuation-contract actuation-contract)

      repair-contract
      (assoc :implementation/repair-contract repair-contract)

      (= :fire-pattern-actuation kind)
      (assoc :implementation/pattern-id (:target actuation-contract)
             :implementation/pattern-path (:pattern-path actuation-contract)
             :implementation/pattern-sha256 (:pattern-sha256 actuation-contract)
             :implementation/pattern-evidence-ids
             (:evidence-ids actuation-contract)))))

(defn- storable-grounding-value
  "Walk one props-bound value and return its storable form, refusing loudly
   on what the write path cannot carry without silently changing shape.

   Coercions, both with an honest storable form:
   - Ratio -> double. The exact rational stays on the in-JVM pattern
     (cascade-model-manifest/pattern-kernel requires (ratio? theta)) and is
     recoverable from :theta-provenance's integer counts; the substrate copy
     is provenance, and 0.75 is the honest numeric form of 3/4 there.
   - clojure.lang.BigInt / BigInteger within long range -> long (XTDB 2
     rejects the boxed type outright: \"unknown object type\").

   Refusals, typed :unstorable-grounding-value with the key path:
   - anything else XTDB 2.1.0 cannot type (Symbol, Character, arbitrary
     objects -- the full \"unknown object type\" class);
   - a map with a non-keyword key. Grounding props legitimately carry one:
     the selected action's :observation-locators is keyed by token VECTORS
     ([target token-name]). Raw XTDB 2.1.0 tolerates non-keyword keys, but
     futon1b's migration.transform/deep-stringify-non-keyword-maps answers
     one by pr-str-ing the whole map BEFORE the put -- the same silent
     shape change as the rescue ladder, one stage earlier. The honest
     storable form is a vector of [key value] entries, sorted by (pr-str
     key) for determinism: structure is fully recoverable ((into {} ...)
     restores the map exactly), and the conversion happens here, named,
     not inside a rescue nobody reads.

   Nil is allowed in any position: probed against XTDB 2.1.0 on 2026-09-24
   (nil map values at any depth, nils inside vectors and sets all put
   cleanly). migration.transform/risky-nil? says otherwise, but grounding
   props legitimately carry nil map values (the selection law's
   :enacted-steps did, {:pattern/id nil}, until it recorded a typed absence
   there instead, 2026-09-25) -- and refusing them breaks every grounding;
   the probe wins over the heuristic.

   Loud here because the alternative is the 2026-09-23 failure mode:
   futon1b's rescue ladder answering an unstorable value by pr-str-ing
   :entity/props into a string, and six groundings recording :resolved?
   false over ten silent hours."
  [path v]
  (cond
    (nil? v) v
    (ratio? v) (double v)
    (or (instance? clojure.lang.BigInt v) (instance? java.math.BigInteger v))
    (let [bi (if (instance? clojure.lang.BigInt v)
               (.toBigInteger ^clojure.lang.BigInt v)
               ^java.math.BigInteger v)]
      (try
        (.longValueExact bi)
        (catch ArithmeticException _
          (throw (ex-info "Grounding props hold an integer outside the substrate's range"
                          {:outcome :grounding-failed
                           :failure-kind :unstorable-grounding-value
                           :failure-stage :grounding
                           :value-type (.getName ^Class (type v)) :path path})))))
    (or (string? v) (keyword? v) (boolean? v) (integer? v) (float? v)
        (decimal? v) (inst? v) (uuid? v) (bytes? v)) v
    (map? v) (if (every? keyword? (keys v))
               (into {}
                     (map (fn [[k x]] [k (storable-grounding-value (conj path k) x)]))
                     v)
               (mapv (fn [[k x]] [k (storable-grounding-value (conj path k) x)])
                     (sort-by (comp pr-str key) v)))
    (sequential? v) (mapv #(storable-grounding-value path %) v)
    (set? v) (into #{} (map #(storable-grounding-value path %)) v)
    :else (throw (ex-info "Grounding props hold a value the substrate cannot store"
                          {:outcome :grounding-failed
                           :failure-kind :unstorable-grounding-value
                           :failure-stage :grounding
                           :value-type (.getName ^Class (type v)) :path path}))))

(defn- storable-grounding-doc
  "Apply storable-grounding-value to every top-level value of a grounding
   document except :xt/id -- the per-value grain futon1b's rescue ladder
   uses. A clean document comes back value-identical."
  [doc]
  (into {}
        (map (fn [[k v]]
               [k (if (= :xt/id k)
                    v
                    (storable-grounding-value [k] v))]))
        doc))

(defn ground-commit!
  [attempt-id target author reviewer repo commit files construction review-job opts]
  (let [discharge-ref (discharge-id (:cohort-id opts) (:run-id opts) attempt-id)
        impl-id (implementation-id commit)
        before (substrate/entity-by-id impl-id opts)
        construction-props (grounding-construction-props target construction)
        implementation (storable-grounding-doc
                        (merge
                         {:xt/id impl-id
                         :entity/type :implementation/commit
                         :entity/name (str "Reviewed implementation " commit)
                         :entity/source "wm-full-loop"
                         :implementation/target (str target)
                         :implementation/repository repo
                         :implementation/commit commit
                         :implementation/files files
                         :implementation/author author
                         :implementation/reviewer reviewer
                         :implementation/review-job (:job-id review-job)}
                        construction-props))
        discharge (storable-grounding-doc
                   (cond-> {:xt/id discharge-ref
                   :entity/type :discharge
                   :entity/name (str "Full-loop discharge " attempt-id)
                   :entity/source "wm-full-loop"
                   :discharge/mission (str target)
                   :discharge/run-id (:run-id opts)
                   :discharge/attempt-id attempt-id
                   :discharge/endpoint impl-id
                   :discharge/type :implementation/commit
                   :discharge/proof-query (str "GET /api/alpha/entity/" impl-id)
                   :discharge/reviewer reviewer
                   :discharge/review-job (:job-id review-job)
                   :discharge/at (str (Instant/now))}
                    (:cohort-id opts)
                    (assoc :discharge/cohort-id (:cohort-id opts))
                    (selected-cascade {:action (:selected-action construction)})
                    (assoc :discharge/selected-cascade
                           (selected-cascade {:action (:selected-action construction)}))))]
    (when before
      (throw (ex-info "Implementation commit already grounded"
                      {:outcome :grounded-no-change :implementation-id impl-id})))
    ;; The store reports a rescued write on its success envelope (:rescue
    ;; :ok/:rescued-1/:rescued-2, present on every futon1b response). A
    ;; rescued document no longer has the shape this function wrote --
    ;; rescue stage 2 pr-strs :entity/props into a string -- and the
    ;; readback witness below then compares against the degraded shape,
    ;; which is how six 2026-09-23 groundings recorded :resolved? false
    ;; over ten silent hours even though every one of those responses said
    ;; :rescued-2. The static storable-grounding-doc guard cannot catch
    ;; the whole class: Arrow column typing is stateful, so a value whose
    ;; type is fine can still fail against a column shaped by earlier
    ;; documents. What the store DID is the only complete evidence, and it
    ;; is on the envelope. Missing key is not evidence: older futon1b and
    ;; stubbed writers return no :rescue and pass exactly as before.
    (doseq [[which doc] [[:implementation implementation] [:discharge discharge]]]
      (let [response (substrate/put-doc! doc opts)
            stage (:rescue response)]
        (when (and (some? stage) (not= :ok stage))
          (throw (ex-info "Grounding write was rescued by the store"
                          {:outcome :grounding-failed
                           :failure-kind :grounding-write-rescued
                           :failure-stage :grounding
                           :rescue stage
                           :document which
                           :doc-id (:xt/id doc)})))
        ;; Absent means "no evidence", and no evidence is fine only where
        ;; absence is expected: a stubbed writer. On a REAL write futon1b's
        ;; entity envelope carries :rescue unconditionally
        ;; (futon1b_graph.clj/write-entity!), so a missing key means an older
        ;; store, a changed contract, or a response we did not understand --
        ;; and accepting it silently is this check quietly not checking, which
        ;; is the failure mode it exists to end (claude-5, reviewing d1f67d13).
        (when (and (nil? stage) (nil? (:put-doc-fn opts)))
          (throw (ex-info "Grounding write reported no rescue stage"
                          {:outcome :grounding-failed
                           :failure-kind :grounding-write-unverified
                           :failure-stage :grounding
                           :document which
                           :doc-id (:xt/id doc)
                           :response-keys (vec (sort (map str (keys response))))})))))
    ;; The substrate indexes asynchronously, so an immediate readback can
    ;; miss a successful write: r5 attempt-001 (2026-09-13) grounded
    ;; f9896cf6, the entity is durably present, but the instant readback saw
    ;; nil and the witness reported {:resolved? false :dial-moved? false},
    ;; refusing an actually-grounded repair.  Await visibility, bounded.
    (let [after (loop [tries 0]
                  (or (substrate/entity-by-id impl-id opts)
                      (when (< tries 20)
                        (Thread/sleep 500)
                        (recur (inc tries)))))]
      (when-not after
        (throw (ex-info "Grounded implementation did not become visible"
                        {:outcome :incomplete
                         :failure-kind :grounding-not-visible
                         :failure-stage :grounding
                         :implementation-id impl-id})))
      {:before {:implementation-entity before}
       :after {:implementation-entity after}
       :resolved? (= commit (get-in after [:props :implementation/commit]))
       :dial-moved? (and (nil? before) (some? after))
       :implementation-id impl-id
       :discharge-id discharge-ref})))

(defn- term [judgment ground]
  {:judgment judgment :ground ground})

(defn entity-state-at-close
  "Retain the selected entity's belief row without declaring argmax to be the
  admissible categorical state estimator.  The row is the observation; the
  derived status is labelled as such.  Ties and unavailable rows stay typed.

  `belief` must be the judgment already in force for this selection.  Callers
  must not substitute a later or temporally-nearest trace row."
  [entity-id belief belief-source recorded-at]
  (if (nil? entity-id)
    {:schema :wm/entity-state-at-close-v1
     :status :absent
     :reason :no-selected-entity
     :recorded-at recorded-at}
    (let [row (get belief entity-id)]
      (if-not (and (map? row) (= 7 (count row)) (every? number? (vals row)))
        {:schema :wm/entity-state-at-close-v1
         :entity/id entity-id
         :status :absent
         :reason :in-force-belief-row-unavailable
         :belief-source belief-source
         :recorded-at recorded-at}
        (let [maximum (apply max (vals row))
              leaders (->> row
                           (keep (fn [[status mass]]
                                   (when (= maximum mass) status)))
                           vec)]
          (cond-> {:schema :wm/entity-state-at-close-v1
                   :entity/id entity-id
                   :belief-row row
                   :status-method :derived-unique-argmax-of-mu-post
                   :belief-source belief-source
                   :recorded-at recorded-at}
            (= 1 (count leaders))
            (assoc :derived-status (first leaders))

            (not= 1 (count leaders))
            (assoc :derived-status :ambiguous-tie
                   :status :refused
                   :reason :ambiguous-tie)))))))

(defn outcome-entity-at-close
  "Name the exact selection target on every close, or retain why none exists.
  Target classes and mission prose are deliberately not fallback identities.
  Packet-1's belief snapshot is an independent copy of the identity and must
  agree before the append-only close record is written."
  [{:keys [selection-reached? selection-made? entity-id]} entity-state]
  (let [outcome-entity
        (cond
          (some? entity-id)
          {:status :present :entity/id entity-id :source :selection-target}

          (not selection-reached?)
          {:status :absent :reason :failed-before-selection}

          (not selection-made?)
          {:status :absent :reason :no-selection-made}

          :else
          {:status :absent :reason :selection-had-no-target})
        state-id (:entity/id entity-state)]
    (when (and state-id
               (or (not= :present (:status outcome-entity))
                   (not= state-id (:entity/id outcome-entity))))
      (throw (ex-info "Close entity identities disagree"
                      {:refusal :entity-identity-mismatch
                       :outcome-entity outcome-entity
                       :entity-state-at-close entity-state})))
    outcome-entity))

(defn- sorry [kind data]
  {:sorry (assoc data :kind kind)})

(defn- outcome-from [e]
  (let [raw (or (:outcome (ex-data e)) :incomplete)]
    (cond
      ;; A pin refusal is a guardrail outcome, not a new disposition carrier.
      ;; Its exact subtype stays in failure-kind/detail and durable finding data.
      (= :pinned-selection-refused raw) :guardrail-refusal
      ;; Typed guard refusals (require-novel!, require-new-inputs!,
      ;; require-before-author!) throw {:outcome :refused ...}.  The refusal
      ;; is the guard doing its job, not a build failure: close it as the
      ;; typed refusal outcome the cohort schema already knows.  Run
      ;; 0ba3370c (injury a67d3e49) is the retained counterexample: :refused
      ;; passed through here untouched, the close refused it with
      ;; :unknown-outcome, and the last-resort fallback re-closed the attempt
      ;; as :build-failed and the meta-terminal classifier opened an injury.
      (= :refused raw) :guardrail-refusal
      ;; The futon1b clock store refused before Agency created a dispatch.
      ;; This is an unavailable substrate, not a new close vocabulary value;
      ;; retain :clock/store-busy as the failure kind beside this outcome.
      (= :clock-store-busy raw) :substrate-unavailable
      (#{:agent-job-stalled :construction-failed :grounding-failed
         :policy-nondiscrimination :selection-validation-failed :incomplete} raw) :incomplete
      :else raw)))

(defn- append-checkpoint-or-refusal-sorry!
  "Durably append CELL via APPEND-FN and record the event via RECORD-FN.
  When the cohort refuses an invalid or oversized grounded cell, append a
  small TYPED SORRY retaining the refusal, record it, and rethrow the original
  error. The checkpoint chain then closes on the honest failure instead of
  cascading into `required-checkpoints-missing` under a synthetic
  initialization identity."
  [append-fn record-fn checkpoint cell]
  (try
    (record-fn (append-fn cell))
    (catch clojure.lang.ExceptionInfo e
      (let [data (ex-data e)
            kind (:failure-kind data)]
        (when (#{:invalid-checkpoint-cell :cohort-checkpoint-oversized} kind)
          (record-fn
           (append-fn
            {:sorry
             (merge {:kind kind
                     :outcome :incomplete
                     :refused-checkpoint checkpoint}
                    (case kind
                      :invalid-checkpoint-cell
                      {:cell-errors (:errors data)}

                      :cohort-checkpoint-oversized
                      {:details (select-keys data [:reason :size-bytes :max-bytes])}))}))))
      (throw e))))

(defn- mint-action-occurrence-once!
  [occurrence-atom inputs]
  (let [occurrence (close-retention/mint-occurrence inputs)]
    (when-not (compare-and-set! occurrence-atom nil occurrence)
      (throw (ex-info "Action occurrence already minted for this attempt"
                      {:close-retention/refusal :action-occurrence-already-minted})))
    occurrence))

(defn- repair-occurrence
  "Create or propagate one repair occurrence across containment boundaries.
  The stable origin and event identity are authority-qualified; local attempt
  ordinals remain display labels only."
  [existing origin event-id failure-kind created-at]
  (or existing
      (repair/occurrence-identity
       {:origin origin :event-id event-id :failure-kind failure-kind
        :created-at created-at})))

(def ^:private limb-record-schemas
  (into #{:wm/limb-receipt-v1 :wm/target-standing-decision-v1
          :wm/entity-revision-pair-v1} interpretation-evidence/schemas))

(defn- parse-attempt-evidence [bytes path]
  (let [eof-marker (Object.)]
    (try
      (let [decoder (doto (.newDecoder java.nio.charset.StandardCharsets/UTF_8)
                      (.onMalformedInput java.nio.charset.CodingErrorAction/REPORT)
                      (.onUnmappableCharacter java.nio.charset.CodingErrorAction/REPORT))
            text (str (.decode decoder (java.nio.ByteBuffer/wrap bytes)))]
        (with-open [reader (java.io.PushbackReader. (java.io.StringReader. text))]
          (let [value (edn/read {:eof eof-marker} reader)
                tail (edn/read {:eof eof-marker} reader)]
            (when (or (identical? eof-marker value)
                      (not (identical? eof-marker tail)))
              (throw (ex-info "Attempt evidence must contain one EDN form"
                              {:limb-evidence/refusal :evidence-not-single-edn
                               :source-path path})))
            value)))
      (catch clojure.lang.ExceptionInfo e (throw e))
      (catch Throwable e
        (throw (ex-info "Attempt evidence EDN invalid"
                        {:limb-evidence/refusal :evidence-edn-invalid
                         :source-path path}
                        e))))))

(defn standing-decision-readback
  "Read the exact-seat standing decision and annotate, without changing its
  verdict, a resolved claim whose required production successor has no
  resolution record. RESOLUTION-READ-FN is the store authority seam and
  receives the exact repair id."
  [evidence-dir target reviewer author discharge-contract resolution-read-fn]
  (when (and evidence-dir (.isDirectory (io/file evidence-dir)))
    (some
     (fn [^java.io.File file]
       (try
         (let [record (parse-attempt-evidence
                       (Files/readAllBytes (.toPath file))
                       (.getAbsolutePath file))
               record (when (= :wm/target-standing-decision-v1 (:schema record))
                        (limb-evidence/validate-standing-decision record))]
           (when (and record (= target (:entity/id record))
                      (= reviewer (:decided-by record))
                      (= author (:implementation-author record)))
             (if (and (= :resolved (:decision record))
                      (some #{:distinct-production-shaped-successor}
                            (:requires discharge-contract)))
               (let [resolution (try
                                  {:record (resolution-read-fn target)}
                                  (catch Throwable e {:error e}))]
                 (cond
                   (:error resolution)
                   (assoc record :standing/store-annotation
                          :resolution-store-unreadable)

                   (nil? (:record resolution))
                   (assoc record :standing/store-annotation
                          :resolution-unsupported-by-store)

                   :else record))
               record)))
         (catch Throwable _ nil)))
     (sort-by #(.getName ^java.io.File %)
              (filter #(.isFile ^java.io.File %)
                      (seq (.listFiles (io/file evidence-dir))))))))

(defn- retained-resolution-record
  [repair-id]
  (let [file (io/file repair/default-root "resolutions" (str repair-id ".edn"))]
    (when (.isFile file)
      (parse-attempt-evidence (Files/readAllBytes (.toPath file))
                              (.getAbsolutePath file)))))

(defn- valid-standing-decision?
  [evidence-dir target reviewer author discharge-contract resolution-read-fn]
  (boolean (standing-decision-readback evidence-dir target reviewer author
                                       discharge-contract resolution-read-fn)))

(defn validate-revision-evidence-role
  "Validate the filename-declared role of a revision pair. `subject-*.edn`
  names the selected repair obligation itself and must use its exact id;
  `supporting-*.edn` may name a source artifact. Any other name is ambiguous
  and refuses before companion bytes are admitted."
  [filename selected-target record]
  (cond
    (str/starts-with? filename "subject-")
    (when-not (= selected-target (:entity/id record))
      (throw (ex-info "Subject revision pair names another entity"
                      {:limb-evidence/refusal :subject-entity-mismatch
                       :selected-target selected-target
                       :entity/id (:entity/id record)
                       :filename filename})))

    (str/starts-with? filename "supporting-") nil

    :else
    (throw (ex-info "Revision pair role is ambiguous"
                    {:limb-evidence/refusal :revision-role-ambiguous
                     :filename filename})))
  record)

(defn- standing-completion-prompt [target evidence-dir reviewer author]
  (str "Deposit the standing decision for " (pr-str target) " in "
       evidence-dir ". Decision content is yours; this request neither repeats "
       "implementation nor suggests a decision.\n"
       (handoff/prompt-block
        (limb-evidence/standing-decision-contract target reviewer author))))

(defn- ensure-standing-decision!
  [evidence-dir target reviewer author discharge-contract resolution-read-fn
   dispatch-completion! wait-completion!]
  (when-not (valid-standing-decision? evidence-dir target reviewer author
                                      discharge-contract resolution-read-fn)
    (let [response (dispatch-completion!
                    (standing-completion-prompt target evidence-dir reviewer author))]
      (try (wait-completion! response) (catch Throwable _ nil)))
    (when-not (valid-standing-decision? evidence-dir target reviewer author
                                        discharge-contract resolution-read-fn)
      (throw (ex-info "Standing evidence insufficient"
                      {:outcome :incomplete
                       :failure-kind :standing-evidence-insufficient
                       :failure-stage :standing-completion
                       :target target :reviewer reviewer :author author}))))
  ;; Return the annotated readback, not a bare boolean: the ruling
  ;; (RULING-repair-subject-positive-status-2026-09-14 §5, packet 1)
  ;; requires a :resolved claim with no store resolution to be VISIBLE to
  ;; later observers, so the caller persists this into the close.
  (standing-decision-readback evidence-dir target reviewer author
                              discharge-contract resolution-read-fn))

(defn- retain-token-outcome!
  [data-root cohort-id attempt-id prediction d-result artifact-sha & [context]]
  (let [source (:source d-result)
        source-record
        (when-let [path (:path source)]
          (let [bytes (Files/readAllBytes (.toPath (io/file path)))]
            (when-not (= (:sha256 source) (sha256-bytes bytes))
              (throw (ex-info "D-task evidence changed before comparison"
                              {:token-outcome/refusal :evidence-digest-mismatch})))
            (edn/read-string (String. bytes "UTF-8"))))
        measurements (:after-token-evidence source-record)
        mission-comparison
        (assoc (token-outcome/compare-outcomes prediction measurements artifact-sha)
               :measurement-source source
               :measurement-verification (:verification d-result))
        supplied (if (contains? context :fold-conditions)
                   (pattern-observation/supply
                    {:prediction prediction
                     :fold-conditions (:fold-conditions context)
                     :revision {:repo (:repo context) :sha artifact-sha}
                     :source (:construction-source context)})
                   {:status :absent :reason :fold-conditions-not-supplied})
        pattern-comparison
        (token-outcome/compare-supplied-outcomes prediction supplied artifact-sha)
        receipt (assoc mission-comparison
                       :pattern-observations supplied
                       :pattern-comparison pattern-comparison)
        ;; OBS-P (strategy row 18): the occurrence-bound measurement pairs
        ;; travel beside the comparison. No independent truth channel
        ;; exists at this seam today, so every pair's truth leg is the
        ;; typed absence :no-independent-truth-channel (OBS-D §4) and no
        ;; pair is estimable -- an honest emission, not a substituted value.
        receipt (assoc receipt :token-outcome-pairs
                       (token-outcome-pair/pairs-from-comparison
                        {:comparison receipt
                         :occurrence (or (:occurrence context)
                                         (get-in source-record [:dispatch :occurrence]))
                         :reviewed-revision artifact-sha}))
        learning (attempt-learning/receipt
                  {:comparison mission-comparison :source-record source-record
                   :occurrence (or (:occurrence context) (get-in source-record [:dispatch :occurrence]))
                   :route (or (:route context) (:route source-record))
                   :expected (:expected context) :read-job (:read-job context)})
        learning (learning-ledger/record! (or (:ledger-root context) learning-ledger/default-root) learning)
        ;; R8b (decision sheet 2026-10-26 item 1 (a), contract v3): the
        ;; pattern-domain rows are consumed beside the mission-domain ones,
        ;; each admitted row updating its occurrence's own pattern key.
        pattern-learning (attempt-learning/pattern-receipt
                          {:pattern-comparison pattern-comparison
                           :occurrence (or (:occurrence context) (get-in source-record [:dispatch :occurrence]))
                           :route (or (:route context) (:route source-record))})
        pattern-learning (learning-ledger/record! (or (:ledger-root context) learning-ledger/default-root) pattern-learning)
        receipt (assoc receipt :learning-trial-receipt learning
                       :pattern-learning-trial-receipt pattern-learning)
        surprises (surprise/records
                   {:comparison receipt
                    :occurrence (or (:occurrence context) (get-in source-record [:dispatch :occurrence]))
                    :declared-at (:selection-recorded-at context)
                    :observed-at (:observed-at source-record)})
        surprise-file (io/file data-root (name cohort-id) attempt-id "retained" "surprises.edn")
        ;; retained/, not the attempt dir itself (closed-execution's exact
        ;; file set) nor evidence/ (enumerated into the manifest separately).
        file (io/file data-root (name cohort-id) attempt-id "retained" "token-outcome.edn")]
    (io/make-parents file)
    (spit file (pr-str receipt))
    (spit surprise-file (pr-str surprises))
    {:surprises surprises
     :surprise-entry {:evidence/id (str (name cohort-id) "/" attempt-id "/retained/surprises.edn")
                      :source-path (.getAbsolutePath surprise-file)
                      :expected-sha256 (sha256-bytes (Files/readAllBytes (.toPath surprise-file)))
                      :admitted-at (str (Instant/now))}
     :receipt receipt
     :entry {:evidence/id (str (name cohort-id) "/" attempt-id "/retained/token-outcome.edn")
             :source-path (.getAbsolutePath file)
             :expected-sha256 (sha256-bytes (Files/readAllBytes (.toPath file)))
             :admitted-at (str (Instant/now))}}))

(defn- retain-kernel-example!
  [data-root cohort-id attempt-id inputs d-result expected read-job]
  (let [source (:source d-result)
        record (when-let [path (:path source)]
                 (let [bytes (Files/readAllBytes (.toPath (io/file path)))]
                   (when-not (= (:sha256 source) (sha256-bytes bytes))
                     (throw (ex-info "D-task evidence changed before alignment"
                                     {:kernel-example/refusal :evidence-digest-mismatch})))
                   (edn/read-string (String. bytes "UTF-8"))))
        receipt (kernel-example/collect
                 (assoc inputs :record record :source source :domain (kernel-example/declaration))
                 expected read-job)
        file (io/file data-root (name cohort-id) attempt-id "retained" "kernel-example.edn")]
    (io/make-parents file)
    (spit file (pr-str receipt))
    {:receipt receipt
     :entry {:evidence/id (str (name cohort-id) "/" attempt-id "/retained/kernel-example.edn")
             :source-path (.getAbsolutePath file)
             :expected-sha256 (sha256-bytes (Files/readAllBytes (.toPath file)))
             :admitted-at (str (Instant/now))}}))

(defn- retain-run-ending!
  [data-root cohort-id attempt-id input]
  (let [receipt (run-ending/classify input)
        file (io/file data-root (name cohort-id) attempt-id "retained"
                      "run-ending-classification.edn")]
    (io/make-parents file)
    (spit file (pr-str receipt))
    {:receipt receipt
     :entry {:evidence/id (str (name cohort-id) "/" attempt-id
                               "/retained/run-ending-classification.edn")
             :source-path (.getAbsolutePath file)
             :expected-sha256 (sha256-bytes (Files/readAllBytes (.toPath file)))
             :admitted-at (str (Instant/now))}}))

(defn- failure-close-evidence!
  "Reclassify a close-time failure and admit every receipt already retained.

  This boundary deliberately does not re-parse evidence/: malformed limb
  evidence is the failure being closed. Checkpoints and retained receipts are
  immutable inputs to the final failure close; only the run-ending receipt is
  replaced because its projection must describe that final judgment."
  [events data-root cohort-id attempt-id close-judgment]
  (let [cohort-name (name cohort-id)
        attempt-dir (io/file data-root cohort-name attempt-id)
        retained-dir (io/file attempt-dir "retained")
        route-file (io/file retained-dir "route-attestation.edn")
        route (when (.isFile route-file) (cohort/read-edn route-file))
        run-ending (retain-run-ending!
                    data-root cohort-id attempt-id
                    {:close close-judgment
                     :occurrence (:occurrence close-judgment)
                     :route-attestation route})
        checkpoint-entries
        (mapv (fn [{:keys [event/sequence checkpoint/type]}]
                (let [filename (format "%03d-%s.edn" sequence (name type))]
                  {:evidence/id (str cohort-name "/" attempt-id "/" filename)
                   :source-path (.getAbsolutePath (io/file attempt-dir filename))
                   :admitted-at (str (Instant/now))}))
              (sort-by :event/sequence (vals events)))
        retained-files (if (.isDirectory retained-dir)
                         (sort-by #(.getName ^java.io.File %)
                                  (filter #(.isFile ^java.io.File %)
                                          (seq (.listFiles retained-dir))))
                         [])
        retained-entries
        (mapv (fn [^java.io.File file]
                {:evidence/id (str cohort-name "/" attempt-id "/retained/"
                                   (.getName file))
                 :source-path (.getAbsolutePath file)
                 :admitted-at (str (Instant/now))})
              retained-files)
        manifest (evidence-manifest/build-manifest
                  {:entries (into checkpoint-entries retained-entries)
                   :read-bytes #(Files/readAllBytes (.toPath (io/file %)))})]
    {:run-ending (:receipt run-ending)
     :manifest manifest}))

(defn- checkpoint-evidence-manifest
  [events data-root cohort-id attempt-id selected-target & [interpretation-context]]
  (let [cohort-name (name cohort-id)
        ordered-events (sort-by :event/sequence (vals events))
        checkpoint-entries
        (mapv (fn [{:keys [event/sequence checkpoint/type]}]
                (let [filename (format "%03d-%s.edn" sequence (name type))]
                  {:evidence/id (str cohort-name "/" attempt-id "/" filename)
                   :source-path (.getAbsolutePath
                                 (io/file data-root cohort-name attempt-id filename))
                   :admitted-at (str (Instant/now))}))
              ordered-events)
        evidence-dir (io/file data-root cohort-name attempt-id "evidence")
        evidence-files (if (.isDirectory evidence-dir)
                         ;; Evidence producers may retain a directory tree (for
                         ;; example cascade-revision/request-*/evidence).  The
                         ;; old one-level listing passed those directories to
                         ;; Files/readAllBytes, so an otherwise successful run
                         ;; failed at close with :source-unavailable.  Freeze
                         ;; every leaf file; directories are containers, never
                         ;; evidence bytes.
                         (sort-by #(.getAbsolutePath ^java.io.File %)
                                  (filter #(.isFile ^java.io.File %)
                                          (rest (file-seq evidence-dir))))
                         [])
        captured (atom {})
        captured-evidence
        (mapv
         (fn [^java.io.File file]
           (let [path (.getAbsolutePath file)
                 admitted-at (str (Instant/now))
                 bytes (try
                         (Files/readAllBytes (.toPath file))
                         (catch Throwable e
                           (throw (ex-info "Attempt evidence source unavailable"
                                           {:evidence-manifest/refusal
                                            :source-unavailable
                                            :source-path path}
                                           e))))]
             (swap! captured assoc path bytes)
             {:filename (.getName file) :path path :bytes bytes
              ;; Direct children are the limb protocol's typed EDN records.
              ;; Recursive descendants belong to producer-owned evidence
              ;; bundles (for example cascade-revision's `.source` corpus):
              ;; freeze their bytes, but do not reinterpret arbitrary source
              ;; text as a limb record.
              :record-candidate? (= (.getCanonicalFile evidence-dir)
                                    (.getCanonicalFile (.getParentFile file)))
              :admitted-at admitted-at
              :parsed (try
                        {:value (parse-attempt-evidence bytes path)}
                        (catch clojure.lang.ExceptionInfo e {:error e}))}))
         evidence-files)
        record-captures
        (filterv #(and (:record-candidate? %)
                       (contains? limb-record-schemas
                                  (get-in % [:parsed :value :schema])))
                 captured-evidence)
        records (mapv #(let [record (get-in % [:parsed :value])]
                        (if (interpretation-evidence/schemas (:schema record))
                          (interpretation-evidence/validate-record record)
                          (limb-evidence/validate-record record)))
                      record-captures)
        _ (doseq [[capture record] (map vector record-captures records)
                  :when (= :wm/entity-revision-pair-v1 (:schema record))]
            (validate-revision-evidence-role (:filename capture)
                                             selected-target record))
        companion-names
        (into #{}
              (mapcat (fn [record]
                        (concat (when (interpretation-evidence/schemas (:schema record))
                                  (interpretation-evidence/companion-files record))
                                (keep record [:stdout-file :stderr-file])
                                (when (= :wm/entity-revision-pair-v1
                                         (:schema record))
                                  (keep #(get-in record [% :file])
                                        [:before :after])))))
              records)
        captures-by-name (into {} (map (juxt :filename :bytes)) captured-evidence)
        _ (doseq [{:keys [filename parsed record-candidate?]} captured-evidence
                  :when (and record-candidate?
                             (not (contains? companion-names filename))
                             (not (contains? limb-record-schemas
                                             (get-in parsed [:value :schema]))))]
            (if-let [error (:error parsed)]
              (throw error)
              (throw (ex-info "Attempt evidence schema invalid"
                              {:limb-evidence/refusal :schema-mismatch
                               :filename filename}))))
        interpretation-records (filterv #(interpretation-evidence/schemas (:schema %)) records)
        _ (when (or (seq interpretation-records)
                    (get-in events [:construction :payload :judgment :interpretation-receipt]))
            (let [start-path (:source-path (first checkpoint-entries))
                  context (assoc interpretation-context
                                 :data-root (.getCanonicalPath (io/file data-root))
                                 :start-event-sha256
                                 (interpretation-evidence/sha256
                                  (Files/readAllBytes (.toPath (io/file start-path)))))
                  by-file (into {} (map (fn [capture]
                                         [(:filename capture) (get-in capture [:parsed :value])]))
                                record-captures)]
              (interpretation-evidence/validate-admission!
               interpretation-records captures-by-name by-file context
               (get-in events [:construction :payload :judgment :interpretation-receipt]))))
        _ (doseq [receipt (filter #(= :wm/limb-receipt-v1 (:schema %)) records)]
            (limb-evidence/validate-limb-receipt-outputs
             receipt #(get captures-by-name %)))
        _ (doseq [pair (filter #(= :wm/entity-revision-pair-v1 (:schema %)) records)]
            (limb-evidence/validate-revision-pair-files
             pair #(get captures-by-name %)))
        evidence-entries
        (mapv (fn [{:keys [path admitted-at]}]
                (let [relative (str (.relativize (.toPath evidence-dir)
                                                 (.toPath (io/file path))))]
                {:evidence/id (str cohort-name "/" attempt-id "/evidence/"
                                   (str/replace relative java.io.File/separator "/"))
                 :source-path path
                 :admitted-at admitted-at}))
              captured-evidence)
        entries (cond-> (into checkpoint-entries evidence-entries)
                  (:token-outcome-entry interpretation-context)
                  (conj (:token-outcome-entry interpretation-context))
                  (:surprise-entry interpretation-context)
                  (conj (:surprise-entry interpretation-context))
                  (:route-attestation-entry interpretation-context)
                  (conj (:route-attestation-entry interpretation-context))
                  (:kernel-example-entry interpretation-context)
                  (conj (:kernel-example-entry interpretation-context))
                  (:run-ending-entry interpretation-context)
                  (conj (:run-ending-entry interpretation-context)))]
    (evidence-manifest/build-manifest
     {:entries entries
      :read-bytes (fn [path]
                    (or (get @captured path)
                        (Files/readAllBytes (.toPath (io/file path)))))})))

(def ^:private transport-failure-classes
  "Recognised transport conditions, matched by CLASS (most specific first), not
  by exact class name. Name-keyed lookup missed every subclass: it is why
  attempt-057/058 (HttpTimeoutException) were repaired while
  initialization-6dd14f9e (SocketException) opened a fresh obligation of the
  same kind, and why java.net.BindException still fell through.

  A transport condition is not the machine's fault, so it must discharge as
  :environmental-hold (:cleared-precondition) rather than :machine-failure,
  which would demand a distinct repair commit and an independent review for a
  network fault no code change can fix.

  DELIBERATELY ABSENT: java.util.concurrent.TimeoutException. It is raised by
  any bounded wait — future/get, executor shutdown, an internal poll — so typing
  it environmental would let a genuinely hung machine path escape the
  machine-failure contract. Job-level stalls already have :agent-job-stalled.

  DELIBERATELY ABSENT: bare java.net.SocketException, handled separately below —
  it is the one entry whose subclasses are all transport but whose own instances
  are not."
  [[java.net.http.HttpTimeoutException :transport-timeout]
   [java.net.SocketTimeoutException :transport-timeout]
   [java.net.ConnectException :transport-unavailable]
   [java.net.BindException :transport-unavailable]
   [java.net.NoRouteToHostException :transport-unavailable]
   [java.net.PortUnreachableException :transport-unavailable]
   [java.net.UnknownHostException :transport-unavailable]])

(def ^:private unavailable-socket-messages
  "Bare SocketException is too broad to type wholesale: its subclasses are all
  transport, but a bare instance can also report LOCAL socket lifecycle misuse,
  which IS a machine fault. Those cases are indistinguishable by type, so this
  set names only the JDK wordings for a channel that went away underneath us.

  \"Socket is closed\" is DELIBERATELY ABSENT, and the omission is one word away
  from a listed entry, so do not \"fix\" it. Measured on this JDK:

      (doto (java.net.Socket.) .close) then .getInputStream / .getOutputStream
      / .setSoTimeout / .bind  ->  SocketException \"Socket is closed\"

  That is OUR code using a socket after closing it — a machine fault, and it
  must keep the machine-failure contract. \"Socket closed\" (no \"is\") is the
  different case: a blocking operation aborted because the channel went away,
  which is the transient condition initialization-6dd14f9e actually hit.

  Matching on message text is a known weakness — this same file refuses to do it
  for stopping-rule recognition, on the grounds that text matching misclassifies
  unrelated failures. It is accepted here only because a bare SocketException
  carries no typed discriminator at all, and the alternative (typing every bare
  SocketException environmental) would hide use-after-close bugs precisely like
  the one above. The set is enumerated rather than substring-matched, and
  transport-message-typing-is-enumerated-not-fuzzy pins what is in and what is
  out."
  #{"socket closed"
    "connection reset"
    "connection reset by peer"
    "broken pipe"})

(defn- cause-chain
  "The throwable and its causes, bounded: cause chains can be self-referential."
  [e]
  (loop [t e acc [] depth 0]
    (if (and t (< depth 16))
      (recur (.getCause ^Throwable t) (conj acc t) (inc depth))
      acc)))

(defn- explicit-failure-kind
  "First ex-data classification ANYWHERE in the cause chain. A phase that typed
  its own failure keeps that classification even when an untyped throw wraps it,
  and even when a transport exception sits deeper in the same chain — otherwise
  the transport walk below could silently outrank a real typed machine failure."
  [e]
  (some (fn [t] (or (:failure-kind (ex-data t)) (:outcome (ex-data t))))
        (cause-chain e)))

(defn- transport-class-kind
  "Class-based lookup, most specific first. instance? rather than name equality,
  so a subclass of a recognised condition is covered without being enumerated."
  [t]
  (some (fn [[klass kind]] (when (instance? klass t) kind))
        transport-failure-classes))

(defn- socket-closure-kind
  "Bare SocketException only, gated on an enumerated message. Subclasses are
  already handled by class above and never reach here."
  [t]
  (when (and (instance? java.net.SocketException t)
             (contains? unavailable-socket-messages
                        (some-> (.getMessage ^Throwable t)
                                str/trim
                                str/lower-case)))
    :transport-unavailable))

(defn- transport-failure-kind
  "First recognised transport condition in the cause chain, because these arrive
  wrapped (ex-info ... cause). Returns nil for anything unrecognised: an unknown
  exception STAYS :untyped-failure and keeps the heavy machine-failure contract.
  This narrows the untyped bucket; it must never widen the escape hatch."
  [e]
  (some (fn [t] (or (transport-class-kind t) (socket-closure-kind t)))
        (cause-chain e)))

(defn- failure-kind-from [e]
  ;; Explicit typing wins at ANY depth; transport typing only fills the gap
  ;; ahead of :untyped-failure.
  (or (explicit-failure-kind e)
      (transport-failure-kind e)
      :untyped-failure))

(defn- thrower-kind
  "The keyword kind a thrower put on its own ex-data: :kind, or the :kind of
  a map under :refusal (cascade_selection.clj refuse! and policy.clj's
  no-acting-cascade-candidate follow cascade-g's {:refusal {:kind ...}}
  convention). nil for anything else, a string :kind included."
  [t]
  (let [d (ex-data t)
        k (or (:kind d) (when (map? (:refusal d)) (:kind (:refusal d))))]
    (when (keyword? k) k)))

(defn- phase-kind-failure
  "WM-PHASE-KIND-I (reinstated, item 16): an exception reaching the
  :selection phase's thunk that its thrower typed with a bare :kind (at any
  depth of the cause chain) and that carries neither :failure-kind nor
  :outcome anywhere, re-thrown carrying :failure-kind equal to that kind,
  ex-data otherwise kept, the original as cause; nil otherwise. Explicit
  typing wins: nothing is re-thrown when either typed key is present.

  One change from the body 9ed6072bd removed: nil when transport-failure-kind
  finds a transport class anywhere in the chain. A refused connection is an
  environmental hold, not a code fault; naming it by the thrower's kind would
  make it a :machine-failure (repair-class-for names none of these kinds),
  demanding a repair commit for a network condition. failure-kind-from then
  types it by transport as it does in every other phase."
  [e]
  (when-not (or (explicit-failure-kind e) (transport-failure-kind e))
    (when-let [k (some thrower-kind (cause-chain e))]
      (ex-info (ex-message e) (assoc (ex-data e) :failure-kind k) e))))

(defn- runner-rethrow?
  "True when T is one of the selection catch's own re-throws around the
  thrower's exception: phase-kind-failure (the cause's message and ex-data,
  plus :failure-kind), or the judge-refusal abstention shape ({:outcome
  :abstained :judge-refusal ...}) that the removed judge path (9ed6072bd)
  threw and no source throws today."
  [t]
  (let [c (ex-cause t) d (ex-data t)]
    (boolean
     (and c
          (or (and (= :abstained (:outcome d)) (contains? d :judge-refusal))
              (and (contains? d :failure-kind)
                   (= (ex-message t) (ex-message c))
                   (= (dissoc d :failure-kind) (ex-data c))))))))

(defn close-cause
  "WM-CAUSE-ON-RECORD-I: the cause chain beneath the thrower's exception for
  the close map, in flight/throwable-summary's shape ({:cause [{:class
  :message} ...]}, with :cause-cut-at 5 past five), or {:absent :no-cause}
  when there is none. The thrower's exception is E, or the one beneath the
  selection catch's own re-throws (runner-rethrow?), which would otherwise
  stand first in the chain repeating :error. The close map's
  :error/:error-class/:error-data describe E alone, so the eighth flight's
  finding said the registry read failed and nothing of why."
  [e]
  (let [thrower (first (drop-while runner-rethrow? (take 16 (take-while some? (iterate ex-cause e)))))
        s (flight/throwable-summary thrower)]
    (if (:cause s)
      (select-keys s [:cause :cause-cut-at])
      {:absent :no-cause})))

(defn finding-failure-cause
  "A repair finding's :failure-cause, or {:absent :cause-not-on-record} for a
  finding written before WM-CAUSE-ON-RECORD-I (or by a writer that never
  had one), so an old finding is typed rather than read as causeless."
  [finding]
  (if (contains? finding :failure-cause)
    (:failure-cause finding)
    {:absent :cause-not-on-record}))

(defn- repair-class-for [failure-kind]
  (cond
    (#{:agent-unavailable :agent-readiness-failed :substrate-unavailable
       :dispatch-failed :abstained :no-selection :guardrail-refusal
       :transport-timeout :transport-unavailable :trigger-ineligible
       ;; R31-b: an explicit retained-value breakpoint abort is the same
       ;; environmental hold class as the existing Agency cancellation.
       :operator-cancelled :debugger/aborted
       ;; A typed pre-dispatch refusal from a saturated clock store, with the
       ;; dispatch explicitly not created, is a precondition hold rather than
       ;; a fault in the machine's code.
       :clock/store-busy
       ;; wm-click-loop-repair-25b11814: a pinned execution cohort whose data
       ;; root was never activated is the same class of operator/server
       ;; precondition as an unpreregistered trigger -- activate the cohort;
       ;; no code repair discharges it.
       :cohort-not-activated}
     failure-kind)
    :environmental-hold

    ;; D4-READING-REFUSAL-FINDING-CONTEXT: a refused selected-target reading
    ;; is a reader/provider response failure against a clear representation
    ;; contract -- the machine's own code did not break, and the precondition
    ;; that clears it is a valid published reading.  Keep the environmental
    ;; discharge but never the generic cause: no-entry-failure-data now
    ;; carries the refusal's typed kind, target and reader-response pins into
    ;; the finding, so this hold names its cause (run 4961d278, job 7916).
    (#{:selected-target-reading-answer-invalid
       :selected-target-reading-unavailable
       :selected-target-reading-unchanged-refusal}
     failure-kind)
    :environmental-hold

    (#{:agent-budget-expired :agent-job-stalled} failure-kind)
    :incomplete-recoverable

    ;; Only identified content gaps have an environmental discharge.
    ;; Identity/dispatch invariants, machine faults and unknown kinds retain
    ;; the machine-repair contract. Budget and availability map above.
    (#{:interpretation/no-relevant-pattern :interpretation/genesis-required
       :interpretation/source-changed :interpretation/invalid-receipt
       :interpretation/unmeasurable-fact :interpretation/no-citable-tension
       :interpretation/target-unresolved :interpretation/retrieval-unavailable
       :interpretation/source-unavailable :interpretation/source-revision-unavailable
       :interpretation/action-type-unsupported}
     failure-kind)
    :environmental-hold

    :else :machine-failure))

(defn- last-error-phase [phase-events]
  (or (:phase (last (filter #(= :error (:outcome %)) phase-events)))
      (:phase (last phase-events))
      :opportunity))

(defn- discharge-contract [repair-class]
  (assoc
   (case repair-class
     :machine-failure
     {:requires [:distinct-repair-commit :independent-review
                 :grounded-repair :distinct-production-shaped-successor]}
     :independent-review-failure
     ;; Mirrors repair/review-failure-discharge-contract: a rejected commit
     ;; is discharged exactly like a machine failure — a DISTINCT commit
     ;; through the full gate ladder, never a resubmission of the failed one.
     {:requires [:distinct-repair-commit :independent-review
                 :grounded-repair :distinct-production-shaped-successor]}
     :environmental-hold
     {:requires [:cleared-precondition :grounded-production-shaped-successor]}
     :incomplete-recoverable
     {:requires [:complete-existing-author-artifact :independent-review
                 :grounded-existing-commit]}
     {:requires [:grounded-production-shaped-successor]})
   :artifact-shape :code-commit))

(defn- record-held-resume-stop-line!
  "Persist the held cascade's open stop line through the ordinary repair-store
  producer. The caller does this before publishing the opportunity-end event,
  because T3 rereads the store at that event."
  [opts finding publish-end!]
  (let [retained ((or (:repair-system-record-fn opts)
                      repair/record-system-failure!) finding)]
    (publish-end!)
    retained))

(defn- deferred-completion-job-id [obligation]
  (or (get-in obligation [:failure-data :job-id])
      (get-in obligation [:backtrace :job-id])
      (:author-job-id obligation)))

(defn- deferred-completion-snapshot
  "Read, but never restart, the Agency job named by an incomplete-recoverable finding."
  [opts obligation]
  (when (and (= :incomplete-recoverable (:repair/class obligation))
             (deferred-completion-job-id obligation))
    ((or (:read-job-fn opts) read-job!)
     opts (deferred-completion-job-id obligation))))

(defn deferred-author-context-failure
  "Return the typed defect in a persisted author dispatch context, or nil."
  [obligation late-job]
  (let [context (get-in obligation
                        [:failure-data :deferred-author-dispatch-context])]
    (cond
      (nil? context) :deferred-author-context-missing
      (not= :wm/deferred-author-dispatch-context-v1 (:schema context))
      :deferred-author-context-malformed
      (not= (:job-id context) (:job-id late-job))
      :deferred-author-context-job-mismatch
      (or (not (string? (:repository context)))
          (nil? (:pre-author-head context))
          (not (string? (:prompt-sha256 context))))
      :deferred-author-context-incomplete
      (and (contains? context :repository-plan)
           (not (repository-plan-valid? (:repository-plan context))))
      :deferred-author-repository-plan-mismatch
      (and (contains? context :mission-observation-baseline)
           (or (not= :wm/mission-observation-baseline-v1
                     (get-in context [:mission-observation-baseline :schema]))
               (not= :captured (get-in context [:d-task-dispatch :status]))
               (not (string? (get-in context [:mission-observation-origin :attempt-id])))))
      :deferred-author-mission-baseline-invalid
      (and (:target obligation)
           (not= (:target obligation) (:target context)))
      :deferred-author-context-target-mismatch)))

(defn unvalidated-artifact-failure
  "Which failure, if any, a fresh author's unvalidated artifact-ref represents.

  Two different faults were reported as one. :artifact-binding-mismatch says
  Agency named a commit that repository observation could not validate. But on
  canary-de75cee9 the ref arrived as \"/eoi_network_test.clj\" — a file path
  scraped from author text — so Agency named NO commit, and the fault is
  upstream in extraction rather than in the author's binding.

  Extracted from run-opportunity-core! because the branch was only reachable by
  driving the whole runner; inline, it could not be tested, which is how the
  mislabelling survived. Returns nil when there is nothing to report."
  [fresh-author? text-commit observed-commit]
  (when (and fresh-author? text-commit (nil? observed-commit))
    (if (commit-ish? text-commit)
      {:failure-kind :artifact-binding-mismatch
       :message "Agency claimed an author artifact that repository observation did not validate"}
      {:failure-kind :artifact-ref-malformed
       :artifact-ref text-commit
       :message "Agency artifact-ref is not a commit"})))

(defn deferred-completion-artifact-failure
  "Which failure, if any, a completed author-wait deferred-completion snapshot represents.

  The deferred-completion path adopted a snapshot as the authored turn on the strength of
  `(:artifact-ref snapshot)` being merely PRESENT, and then — because
  fresh-author? is false for a deferred-completion — took that value as the commit with no
  repository observation and no shape check. `unvalidated-artifact-failure`
  guards only the fresh-author side, so this was the one remaining place a
  non-commit ref became the reviewed commit.

  It is not hypothetical: canary-da9681ce's author job carried
  :artifact-ref \"/eoi_network_test.clj\" — a path, stale from an unrelated job
  in another repository — while its actual commit was f285e40 in futon2.
  Completing that job would have adopted the path.

  A missing ref and a non-commit ref are different faults and must not share the
  \"completed without an artifact\" message: one says the turn produced nothing,
  the other says extraction produced something that is not a commit. Returns nil
  when there is nothing to report."
  [deferred-completion-stage snapshot]
  (when (and snapshot
             (= :author-wait deferred-completion-stage)
             (= "done" (:state snapshot)))
    (let [artifact-ref (:artifact-ref snapshot)]
      (cond
        (nil? artifact-ref)
        {:failure-kind :deferred-completion-artifact-missing
         :message "Deferred author job completed without an artifact"}

        (not (commit-ish? artifact-ref))
        {:failure-kind :deferred-completion-artifact-ref-malformed
         :artifact-ref artifact-ref
         :message "Deferred author job artifact-ref is not a commit"}))))

(defn- refresh-record
  "WM-PHASE-SWALLOW-I: run the preference refresh REFRESH-FN and say how it
  went, never throwing: the phase stays non-fatal, as it was, but a failed
  refresh is recorded rather than swallowed. {:outcome :refresh-failed
  :failure-kind k :error (flight/throwable-summary t)} on any Throwable, k
  the throw's typed kind (explicit typing, else the thrower's :kind, else
  failure-kind-from). A refresh may return {:freshness ...}; that evidence is
  retained verbatim. Legacy C-only refreshes retain the explicit
  :not-reported-by-maybe-refresh absence."
  [refresh-fn]
  (try
    (let [result (refresh-fn)]
      {:outcome :ok
       :freshness (or (:freshness result)
                      {:absent :not-reported-by-maybe-refresh})})
    (catch Throwable t
      (let [data (ex-data t)
            kind (or (explicit-failure-kind t)
                     (some thrower-kind (cause-chain t))
                     (failure-kind-from t))
            error (cond-> (flight/throwable-summary t)
                    (= :mission-substrate-freshness-unestablished kind)
                    (assoc :kind kind
                           :scanned (:scanned data)
                           :stale-count (count (:stale data))
                           :error-count (count (:errors data))
                           :stale-ids (mapv :id (take 5 (:stale data)))))]
        {:outcome :refresh-failed :failure-kind kind :error error}))))

(defn phase-refresh
  "The refresh record on a :preference-refresh phase event or a run record
  (:refresh), or {:absent :no-refresh-record} for one written before
  WM-PHASE-SWALLOW-I, whose phase said :ok whatever the refresh did."
  [m]
  (if (contains? m :refresh)
    (:refresh m)
    {:absent :no-refresh-record}))

(defn- publish-selection-trace! [opts judgement]
  (let [publication (if-let [write (:trace-fn opts)]
                      (write judgement)
                      (if-let [dir (:trace-dir opts)]
                        (trace/write-trace! judgement :dir dir :return-record? true)
                        (trace/write-trace! judgement :return-record? true)))]
    ;; Legacy injected test writers return a path; production returns the record.
    (if (map? publication)
      (assoc publication :judgement (trace/reconcile-accumulation judgement (:record publication)))
      {:path publication :judgement judgement})))

(defn- reconcile-selection-publication [cell record]
  (if-not (contains? record :accumulation-receipt)
    cell
    (let [decision-path (cond
                          (map? (get-in cell [:judgment :controller-decision]))
                          [:judgment :controller-decision]
                          (map? (get-in cell [:sorry :decision]))
                          [:sorry :decision])]
      ;; A :no-selection sorry can still carry the judge's selected decision.
      ;; Do not manufacture a partial :judgment cell merely to retain the two
      ;; publication receipts: that truthy stub shadows the sorry decision at
      ;; terminal projection.
      (if-not decision-path
        cell
        (let [cell (cond-> (assoc-in cell (conj decision-path :accumulation)
                                     (:accumulation-receipt record))
                     ;; ITEM6-CONSUMER-I: the SAME BMR receipt rides beside it.
                     (contains? record :bmr-receipt)
                     (assoc-in (conj decision-path :accumulation-bmr)
                               (:bmr-receipt record)))]
          (assoc cell :ground
                 (decision-ground (get-in cell decision-path))))))))

(defn close-nonacting-trial!
  "Close the Q6 stream entry for an explicit trial stop that intentionally
  produced no ordinary run record. This checkpoint is idempotent and never
  claims that work ran."
  [dir run-id started-at predecessor]
  (let [events (:events (previous-run/read-stream dir))
        starts (filter #(and (= :started (:event %)) (= run-id (:run/id %))) events)
        closes (filter #(and (= :closed (:event %)) (= run-id (:run/id %))) events)]
    (cond
      (= 1 (count closes)) {:status :already-closed :run-id run-id}
      (seq closes) (throw (ex-info "Nonacting trial has ambiguous close history"
                                   {:kind :wm/nonacting-trial-close-ambiguous
                                    :run-id run-id :close-count (count closes)}))
      (not= 1 (count starts))
      (throw (ex-info "Nonacting trial has no unique start checkpoint"
                      {:kind :wm/nonacting-trial-start-ambiguous
                       :run-id run-id :start-count (count starts)}))
      (not= started-at (:startedAt (first starts)))
      (throw (ex-info "Nonacting trial start instant does not match"
                      {:kind :wm/nonacting-trial-start-mismatch
                       :run-id run-id :expected (:startedAt (first starts))
                       :actual started-at}))
      :else
      (let [valence-carry (affective-level/valence-carry predecessor nil)
            terminal (previous-run/terminal
                      {:run-id run-id :started-at started-at :decision nil
                       :outcome :trial-stopped :valence-carry valence-carry})]
        (previous-run/close! dir terminal nil nil)
        {:status :closed :run-id run-id :terminal terminal}))))

(defn recover-open-run!
  "Close one historical started-only run from pinned external evidence.

  Recovery never claims work or learning. Every evidence file must match its
  supplied SHA-256, the Q6 predecessor must be readable, and the stream must
  contain exactly one matching start and no close. The resulting sealed
  terminal carries a digest-bound recovery receipt and the last valid Q6
  posterior unchanged."
  [{:keys [dir run-id started-at evidence-pins outcome receipt-dir]
    :or {outcome :run-abandoned}}]
  (let [events (:events (previous-run/read-stream dir))
        starts (filter #(and (= :started (:event %)) (= run-id (:run/id %))) events)
        closes (filter #(and (= :closed (:event %)) (= run-id (:run/id %))) events)]
    (cond
      (= 1 (count closes)) {:status :already-closed :run-id run-id}
      (seq closes) (throw (ex-info "Recovery found ambiguous closes"
                                   {:kind :wm/recovery-close-ambiguous
                                    :run-id run-id :count (count closes)}))
      (not= 1 (count starts))
      (throw (ex-info "Recovery requires one matching start"
                      {:kind :wm/recovery-start-ambiguous
                       :run-id run-id :count (count starts)}))
      (not= started-at (:startedAt (first starts)))
      (throw (ex-info "Recovery start instant mismatch"
                      {:kind :wm/recovery-start-mismatch :run-id run-id
                       :expected (:startedAt (first starts)) :actual started-at}))
      (empty? evidence-pins)
      (throw (ex-info "Recovery requires pinned evidence"
                      {:kind :wm/recovery-evidence-absent :run-id run-id}))
      :else
      (let [checked
            (mapv (fn [{:keys [path sha256] :as pin}]
                    (let [actual (load-identity/sha256 (load-identity/read-bytes path))]
                      (when-not (and actual (= sha256 actual))
                        (throw (ex-info "Recovery evidence digest mismatch"
                                        {:kind :wm/recovery-evidence-digest-mismatch
                                         :run-id run-id :path path
                                         :expected sha256 :actual actual})))
                      pin))
                  evidence-pins)
            predecessor (previous-run/predecessor dir run-id started-at)
            prior (affective-level/carried-valence-prior predecessor)
            _ (when (= :absent (:status prior))
                (throw (ex-info "Recovery predecessor is unreadable"
                                {:kind :wm/recovery-predecessor-unreadable
                                 :run-id run-id :reason (:reason prior)})))
            receipt-base {:schema :wm/open-run-recovery-v1
                          :run/id run-id :startedAt started-at
                          :classification outcome
                          :claim-scope {:work-performed false
                                        :learning-performed false
                                        :effect :close-started-only-q6-history}
                          :predecessor {:run/id (:previous-run/id predecessor)
                                        :sha256 (:sha256 predecessor)}
                          :evidence checked}
            receipt (assoc receipt-base :sha256
                           (interpretation-evidence/value-digest receipt-base))
            receipt-file (io/file (or receipt-dir (io/file dir "recovery-receipts"))
                                  (str "open-run-recovery-" run-id ".edn"))
            _ (io/make-parents receipt-file)
            _ (spit receipt-file (str (pr-str receipt) "\n"))
            receipt-pin {:path (.getCanonicalPath receipt-file)
                         :sha256 (load-identity/sha256
                                  (load-identity/read-bytes receipt-file))}
            terminal-base {:schema previous-run/terminal-schema
                           :run/id run-id :startedAt started-at
                           :choice {:status :absent :reason :chose-nothing}
                           :outcome {:status :present :outcome :invalid :raw outcome}
                           :input-digest nil
                           :focus {:status :absent :reason :focus-not-retained}
                           :enactment {:status :absent
                                      :reason :recovered-run-has-no-enactment}
                           :valence-carry (affective-level/valence-carry predecessor nil)
                           :recovery receipt-pin}
            terminal (previous-run/seal terminal-base)]
        (previous-run/close! dir terminal (.getCanonicalPath receipt-file) nil)
        {:status :recovered :run-id run-id :receipt receipt-pin
         :terminal terminal}))))

(defn- run-opportunity-core!
  "Run one opportunity synchronously. Dependencies may be injected in opts for tests."
  [raw-opts]
  (let [phase-events (or (:phase-events/state raw-opts) (atom []))
        d-task-dispatch (atom nil)
        author-dispatch-route (atom nil)
        {:keys [trigger cohort? semantic-epoch author reviewer repair-reviewer]
         :as opts} (assoc (config raw-opts)
                         :phase-events phase-events
                         :d-task-dispatch-state d-task-dispatch
                         :wm-phase-state (atom nil))
        _ (when (and (contains? raw-opts :measured-acquisition?)
                     (not (boolean? (:measured-acquisition? raw-opts))))
            (throw (ex-info "measured-acquisition? must be boolean"
                            {:failure-kind :measured-acquisition-option-invalid})))
        started (System/currentTimeMillis)
        opportunity-id (or (:opportunity-id opts)
                           (str (name trigger) "/" (Instant/now) "/" (UUID/randomUUID)))
        phase-context (atom {:opportunity-id opportunity-id :trigger trigger})
        _ (emit-phase! opts @phase-context {:phase :opportunity :transition :start})
        checkpoints (atom {})
        checkpoint-events (atom {})
        selected-entity-belief (atom nil)
        action-occurrence (atom nil)
        d-task-context (atom nil)
        pending-selection (atom nil)
        selection-persisted? (atom false)
        observed-selection (atom nil)
        trace-publication (atom nil)
        dispatched-turns (atom 0)
        standing-readback-state (atom nil)
        effective-configuration
        (atom ((runtime-default opts :effective-run-configuration-fn) opts))
        reviewer-of-record (participants/observe! opts)
        closing? (atom false)
        pending-close-data (atom nil)
        roster-result (try
                        {:value
                         (run-phase! opts @phase-context :agent-readiness
                                     #(agent-readiness-for-author! opts author)
                                     readiness-event)}
                        (catch Throwable e {:error e}))
        roster (get-in roster-result [:value :roster])
        code-state-result (try
                            {:value
                             (run-phase! opts @phase-context :code-state
                                         #((or (:code-state-fn opts)
                                               stack-code-state)))}
                            (catch Throwable e {:error e}))
        code-state (:value code-state-result)
        execution-cohort (:execution-cohort opts)
        cohort-data-root (or (:data-root execution-cohort) cohort/default-data-root)
        machinery-stamped-paths (atom #{})
        machinery-stamp!
        (fn [writer path]
          (when (and cohort? path)
            (let [canonical (.getCanonicalPath (io/file path))]
              (when-not (contains? @machinery-stamped-paths canonical)
                (let [result
                      (write-stamp/record!
                       {:root (io/file (.getParentFile (io/file cohort-data-root))
                                       "wm-write-stamps")
                        :click-id (:click-id opts)
                        :run-id (:run-id opts)
                        :writer (str "full-loop-runner/" writer)
                        :path canonical})]
                  (when (:stamped? result)
                    (swap! machinery-stamped-paths conj canonical)))))))
        stamp-checkpoint!
        (fn [writer event]
          (when event
            (machinery-stamp!
             writer
             (io/file cohort-data-root (name (:cohort/id event))
                      (:attempt/id event)
                      (format "%03d-%s.edn" (:event/sequence event)
                              (name (:checkpoint/type event))))))
          event)
        _ (when (and (contains? opts :execution-cohort) (not (true? cohort?)))
            (throw (ex-info "Explicit execution cohort requires cohort recording"
                            {:reason :execution-cohort-recording-required})))
        execution-context (when execution-cohort
                            (cohort/execution-context execution-cohort))
        execution-authority (:authority execution-context)
        time-cell (term (cond-> {:opportunity-id opportunity-id
                         :trigger trigger
                         :machine-state {:started-at (str (Instant/now))}
                         :agent-roster
                         (select-keys roster
                                      [(keyword author) (keyword reviewer)
                                       (keyword repair-reviewer)
                                       author reviewer repair-reviewer])
                         :code-state (assoc code-state
                                            :resolved-mode-flags
                                            ((runtime-default opts :mode-flags-fn))
                                            :configuration-digest
                                            (sha256
                                             (select-keys opts
                                                          [:author :reviewer
                                                           :repair-reviewer :trigger
                                                           :semantic-epoch])))
                         :semantic-epoch semantic-epoch}
                          (seq (:history-exclusions (cohort/lineage-history execution-cohort)))
                          (assoc :history-exclusions (:history-exclusions (cohort/lineage-history execution-cohort)))
                          execution-authority
                          (assoc :execution-authority execution-authority))
                        {:kind :trigger-opportunity :id opportunity-id})
        cohort-source (:snapshot execution-context)
        start-event (when cohort?
                      (if cohort-source
                        (cohort/start-attempt! cohort-source (:data-root execution-cohort) time-cell)
                        (cohort/start-attempt! time-cell)))
        _ (stamp-checkpoint! "start-attempt!" start-event)
        _ (when start-event
            (swap! checkpoint-events assoc :time-step start-event))
        attempt-id (or (:attempt/id start-event)
                       (str "canary-" (UUID/randomUUID)))
        ;; claude-6 review: stamp only paths a writer reports. An earlier
        ;; version swept the whole attempt directory, which would also stamp
        ;; a file a seat dropped there as machinery output.
        stamp-attempt-tree!
        (fn [job-text-rows]
          (when start-event
            (doseq [row job-text-rows
                    part [:prompt :reply]
                    :let [path (get-in row [part :path])]
                    :when (= :present (get-in row [part :status]))]
              (machinery-stamp! "retain-job-texts!" path))
            ;; full_loop_cohort/append-pre-author-baseline! writes this fixed
            ;; name (and returns no path)
            (let [baseline (io/file cohort-data-root (name (:cohort/id start-event))
                                    attempt-id "pre-author-mission-baseline.edn")]
              (when (.isFile baseline)
                (machinery-stamp! "append-pre-author-baseline!" baseline)))))
        attempt-evidence-dir
        (when cohort?
          (.getAbsolutePath
           (io/file (or (:data-root execution-cohort) cohort/default-data-root)
                    (name (:cohort/id start-event)) attempt-id "evidence")))
        job-text-records (atom [])
        ;; Beside, never inside, the attempt directory's checkpoint files:
        ;; closed-execution requires exactly the seven NNN-*.edn files there,
        ;; and evidence/ is enumerated into the close manifest.
        job-text-dir (if attempt-evidence-dir
                       (io/file (.getParentFile (io/file attempt-evidence-dir)) "retained")
                       (io/file (or (:run-record-dir opts) default-run-record-dir)
                                (str (:run-id opts)) attempt-id))
        ;; All author/reviewer/revision/repair ports share this attempt's
        ;; retention, including injected ports. No additional Agency reads.
        opts (job-texts/wrap-ports opts job-text-dir job-text-records
                                   (or (:dispatch-fn opts) dispatch!)
                                   (or (:poll-fn opts) poll-job!)
                                   (or (:read-job-fn opts) read-job!))
        measurement-state (atom nil)
        measurement-artifact (atom nil)
        measurement-end (atom nil)
        observe-end! (fn []
                       (when (and @measurement-state (nil? @measurement-end))
                         (reset! measurement-end
                                 (measurement/finish!
                                  @measurement-state
                                  {:artifact @measurement-artifact
                                   :wiring (select-keys (get-in @checkpoints [:construction :judgment])
                                                        [:wiring :fold-output :shape-validation :correspondence-validation])
                                   ;; Existing author/review prose and approval are not
                                   ;; revision-bound gate or replay receipts.
                                   :receipts []}
                                  #(str (Instant/now))))))
        prompt-opts (cond-> opts
                      attempt-evidence-dir
                      (assoc :attempt-evidence-dir attempt-evidence-dir))
        execution-identity (when execution-authority
                             (cohort/execution-identity execution-authority attempt-id))
        execution-provenance (when execution-authority
                               (cohort/execution-provenance execution-authority attempt-id))
        ;; Retain the outer decision after authoritative cohort allocation and
        ;; before this runner's selection phase, so its immutable record and the
        ;; eventual tick carry the identical execution identity.
        selection-record-ref (when-let [retain! (:selection-record/retain-fn opts)]
                               (retain! execution-identity))
        opts (cond-> opts selection-record-ref
               (assoc :selection-record selection-record-ref))
        external-attempt-id (or (:id execution-identity) attempt-id)
        occurrence-origin (str (or (:repo code-state) "wm-runner") "::"
                               (:run-id opts))
        occurrence-for (fn [existing event-id failure-kind]
                         (repair-occurrence existing occurrence-origin
                                            (str event-id) failure-kind
                                            (str (Instant/ofEpochMilli started))))
        observation-for (fn [boundary]
                          {:observation/id (str (name boundary) "::"
                                                opportunity-id)
                           :observed-at (str (Instant/now))
                           :source occurrence-origin})
        _ (swap! phase-context assoc :attempt-id attempt-id
                 :external-attempt-id external-attempt-id
                 :execution-identity execution-identity)
        checkpoint! (fn [checkpoint cell]
                      (let [cell (if (#{:dispatch :build} checkpoint)
                                   (job-texts/checkpoint-cell cell @job-text-records)
                                   cell)]
                        ;; The in-memory checkpoint denotes the same admitted
                        ;; event as the durable cohort.  Never publish it before
                        ;; an enabled durable append has succeeded.
                        (when cohort?
                          (let [append (fn [c]
                                         (stamp-checkpoint!
                                          "checkpoint!"
                                          (if cohort-source
                                            (cohort/append-checkpoint!
                                             cohort-source
                                             (:data-root execution-cohort)
                                             attempt-id checkpoint c)
                                            (cohort/append-checkpoint!
                                             attempt-id checkpoint c))))]
                            (append-checkpoint-or-refusal-sorry!
                             append
                             #(swap! checkpoint-events assoc checkpoint %)
                             checkpoint cell)))
                        (swap! checkpoints assoc checkpoint cell)
                        (replay-progress/checkpoint-event! opts checkpoint cell)
                        cell))

        persist-selection!
        (fn [trace-path]
          (when (and @pending-selection (not @selection-persisted?))
            (let [cell (-> @pending-selection
                           (update :judgment assoc
                                   :belief-source
                                   (cond-> {:run/id (:run-id opts)}
                                     trace-path (assoc :trace-path trace-path)))
                           admitted-selection-checkpoint-cell)]
              (swap! checkpoints assoc :selection cell)
              (when cohort?
                (let [append (fn [c]
                               (stamp-checkpoint!
                                "checkpoint!"
                                (if cohort-source
                                  (cohort/append-checkpoint!
                                   cohort-source (:data-root execution-cohort)
                                   attempt-id :selection c)
                                  (cohort/append-checkpoint!
                                   attempt-id :selection c))))]
                  (append-checkpoint-or-refusal-sorry!
                   append
                   #(swap! checkpoint-events assoc :selection %)
                   :selection cell)))
              (reset! selection-persisted? true)))
          (get @checkpoints :selection))
        publish-observed-selection!
        (fn [terminal]
          ;; A run identity is the trace's existing deduplication identity.
          ;; This core owns one publication atom, so an early terminal close
          ;; and the ordinary construction path cannot append two rows. A
          ;; failed write is terminal for this run too: close must retain its
          ;; original failure rather than retrying or replacing it.
          (when-let [judgement @observed-selection]
            (or @trace-publication
                (let [repair-action?
                      (contains? #{:repair-machine-failure
                                   :revalidate-historical-repair}
                                 (get-in judgement [:decision :action :type]))
                      state
                      (if repair-action?
                        {:status :skipped
                         :reason :repair-action-not-traced
                         :run/id (:run-id opts)}
                        (try
                          (let [publication
                                (publish-selection-trace!
                                 opts
                                 (cond-> (assoc judgement :run/id (:run-id opts)
                                                       :trace/reason
                                                       {:kind :routing-rule
                                                        :rule (if terminal
                                                                :early-terminal-selection-observed
                                                                :constructed-selection-persisted)
                                                        :question "Does the observed selection require operator review?"})
                                   terminal (assoc :trace/terminal terminal)))]
                            (if (and (string? (:path publication))
                                     (not (str/blank? (:path publication))))
                              (assoc publication
                                     :status :present
                                     :run/id (:run-id opts)
                                     :persistence (if (:record publication)
                                                    :record-returned
                                                    :returned-path-unverified)
                                     :terminal terminal)
                              {:status :failed
                               :reason :trace-publication-returned-no-path
                               :run/id (:run-id opts)
                               :terminal terminal}))
                          (catch Throwable e
                            {:status :failed
                             :reason :trace-publication-threw
                             :run/id (:run-id opts)
                             :terminal terminal
                             :error-class (.getName (class e))
                             :error (or (ex-message e) "trace publication failed")})))]
                  (reset! trace-publication state)
                  state))))
        trace-publication-receipt
        (fn []
          (if-let [publication @trace-publication]
            (select-keys publication [:status :reason :path :run/id :persistence
                                      :terminal :error-class :error])
            {:status :absent :reason :selection-judgement-not-observed}))
        close-core! (fn [outcome data]
                 (reset! pending-close-data data)
                 (reset! closing? true)
                 (let [publication
                       (publish-observed-selection!
                        {:status :early-terminal
                         :phase (last-error-phase @phase-events)
                         :stage (or (:failure-stage data)
                                    (last-error-phase @phase-events))
                         :outcome outcome})]
                   (when-let [record (:record publication)]
                     (swap! pending-selection reconcile-selection-publication record)
                     (swap! checkpoints update :selection reconcile-selection-publication record))
                   (persist-selection! (when (= :present (:status publication))
                                         (:path publication))))
                 (doseq [cp required-checkpoints
                         :when (not (contains? @checkpoints cp))]
                   (checkpoint! cp (sorry (keyword (str "not-reached-" (name cp)))
                                          (cond-> {:outcome outcome}
                                            (:judge-refusal data)
                                            (assoc :judge-refusal-kind (get-in data [:judge-refusal :kind]))))))
                 (let [admitted-verification?
                       (= :historical-verification-awaiting-validation outcome)
                       selection-judgment (get-in @checkpoints [:selection :judgment])
                       selected-action (:selected-action selection-judgment)
                       mission-action (or (get-in @d-task-dispatch
                                                  [:dispatch :occurrence :action/value])
                                          selected-action)
                       mission-close? (mission-close-action? mission-action)
                       ;; ticket build 3b (claude-11's ruling): the close-time
                       ;; want accounting is built for a mission close AND for
                       ;; the seam-decorated ticket preparation action, whose
                       ;; reached want must be reached in the accounting too.
                       ;; The brief's mission view stays on mission-close?.
                       accounting-close? (mission-or-ticket-preparation-close?
                                          mission-action)
                       mission-receipt (or (get-in @checkpoints
                                                   [:build :judgment :validation :mission-observation])
                                           ;; an already-satisfied claim never runs the
                                           ;; build validation; its claim-mode measurement
                                           ;; rides on the terminal data itself
                                           (:mission-observation data))
                       mission-view (when mission-close?
                                      (reviewed-mission-observation mission-action mission-receipt))
                       ;; Item 26 slice B1: a want click is one whose selection
                       ;; judgment carries :want-holes AND whose selected action
                       ;; is the action being closed (same identity digest).
                       ;; Its close class comes from the selected rows' mission
                       ;; observation. A resumed click's judgment is the repair
                       ;; click's, so it fails the digest test and keeps the old
                       ;; path below (no :want-close); slice B2 reads the
                       ;; originating attempt's selection for that case.
                       b1-close (want-close-for outcome selection-judgment
                                                selected-action mission-action
                                                mission-receipt)
                       ;; B1 follow-up (OPTIONS-wm, "which record says a
                       ;; selected want was reached", (ii), ordering (1)): a
                       ;; grant stands only if the close-time want accounting
                       ;; classes every selected row :reached. That accounting
                       ;; is computed here, once, for a mission close whose B1
                       ;; rule grants, and reused below. It omits
                       ;; :token-comparison (a mission close reads its rows from
                       ;; the mission observation, not the comparison) and
                       ;; builds the demo receipt from the requested outcome,
                       ;; which differs from the final one only in
                       ;; [:summary :outcome], a field the accounting does not
                       ;; read.
                       early-want-accounting
                       (when (and accounting-close?
                                  (= :grounded-change (:class b1-close)))
                         (selected-want-outcome/receipt
                          (want-accounting-input accounting-close?
                                                 mission-action
                                                 selected-action data outcome
                                                 mission-receipt)))
                       want-close (when b1-close
                                    (want-execution/want-close-accounting
                                     b1-close (:wants mission-action)
                                     (:want-holes selection-judgment)
                                     (ticket-preparation-close-lookup mission-action)
                                     (if accounting-close?
                                       early-want-accounting
                                       {:absent :not-a-mission-close})))
                       ;; item 19 (b''): the outcome as close-core! received
                       ;; it (after refusal-legality), before the rebinding
                       ;; below classifies it
                       requested-outcome outcome
                       ;; The caller knows that a reviewed commit was grounded;
                       ;; the located declarations decide whether that commit
                       ;; closed the enacted step or only progressed it.
                       outcome (if want-close
                                 (:class want-close)
                                 (classify-grounded-outcome outcome selected-action data))
                       selected-entry (when selected-action
                                        {:action selected-action
                                         :controller-score
                                         (get-in selection-judgment
                                                 [:selection-reasons
                                                  :controller-score])})
                       existing-finding (:repair-obligation data)
                       repair-class (or (:repair/class existing-finding)
                                        (repair-class-for
                                         (or (:failure-kind data) outcome)))
                       finding
                       (when-not (stop-line/no-finding-required?
                                  ;; REPAIR-ABSTAIN-1: the close can see the
                                  ;; selection's abstention through the same
                                  ;; retained outer-selection carrier the close
                                  ;; refusal check reads. Its :outcome is the
                                  ;; typed abstention map (case keyword) and
                                  ;; :outer-field/excluded is the checked
                                  ;; exclusion evidence; a chosen or refused
                                  ;; selection leaves both inert here.
                                  (let [retained-selection
                                        (:outer/selection
                                         (selected-target-reading/current-options
                                          opts))]
                                    {:outcome outcome
                                     :grounded-commit (:grounded-commit data)
                                     :reviewed-claim-refused? (:reviewed-claim-refused? data)
                                     :failure-kind (:failure-kind data)
                                     :selection-outcome (:outcome retained-selection)
                                     :outer-field/excluded
                                     (:outer-field/excluded retained-selection)}))
                         (or existing-finding
                             ((or (:repair-system-record-fn opts)
                                  repair/record-system-failure!)
                              {:attempt-id external-attempt-id
                               ;; DISCHARGED-INJURY-TICKETS-LEFT-OPEN:
                               ;; the tick run this attempt failed inside;
                               ;; the injury ledger pins this run's record as
                               ;; the cause, and the medic route joins on it.
                               :origin-run/id (:run-id opts)
                               :occurrence
                               (occurrence-for (:repair/occurrence data)
                                               external-attempt-id
                                               (or (:failure-kind data) outcome))
                               :observation (observation-for :close-core)
                               :repair-class repair-class
                               :machine-repo (:repo code-state)
                               :target (or (:target data)
                                           (:selected-mission selection-judgment))
                               :selected-entry selected-entry
                               :failure-stage (or (:failure-stage data)
                                                  (last-error-phase @phase-events))
                               :outcome outcome
                               :failure-kind (or (:failure-kind data) outcome)
                               :error (if (str/blank? (str (:error data)))
                                        (str "zero-achievement outcome " outcome)
                                        (:error data))
                               :failure-data (:error-data data)
                               ;; WM-CAUSE-ON-RECORD-I: the close catch's
                               ;; cause chain; a close no exception reached
                               ;; has none to give
                               :failure-cause (if (contains? data :cause)
                                                (:cause data)
                                                {:absent :close-without-exception})
                               :opened-at (get-in time-cell
                                                  [:judgment :machine-state :started-at])
                               :backtrace
                               {:phase-events @phase-events
                                :last-completed-checkpoint
                                (last (filter #(contains? @checkpoints %)
                                              required-checkpoints))
                                :checkpoints @checkpoints
                                :code-state (get-in time-cell
                                                    [:judgment :code-state])}
                               :discharge-contract
                               (discharge-contract repair-class)})))
                       data (open-cascade-refinement/attach-to-run-data
                             (assoc data :effective-run-configuration @effective-configuration
                                    :repair-obligation
                                    (if admitted-verification? existing-finding finding))
                             outcome)
                       parked-transition
                       (when (and finding (not admitted-verification?))
                         (park-r16-stop-line! opts external-attempt-id finding))
                       ;; UNTICKED-WORK-UNSEEN: grounding (a reviewed
                       ;; commit) and want movement (a measured tick flip)
                       ;; are different facts; a reader of the terminal
                       ;; needs them separately.
                       want-delta (terminal-want-delta mission-view)
                       brief-item
                       (cond->
                        {:attempt-id external-attempt-id
                                   :run-id (:run-id opts)
                                   :click-id external-attempt-id
                                   :opportunity-id opportunity-id
                                   :batch-id (:batch-id opts)
                                   :trigger trigger :selected-target (:target data)
                                   :outcome outcome :author author
                                   :reviewer @reviewer-of-record
                                   :review-job (or (get-in data [:review-job :job-id])
                                                   (:review-job data))
                                   :selected-wants (vec (:want selected-action))
                                   :commit (:commit data) :witness (:witness data)
                                   :lifecycle/discharge
                                   {:node :R16
                                   :stage (if admitted-verification?
                                            :verification-admitted :surfaced)
                                    :attempt-id external-attempt-id
                                    :outcome outcome
                                    :parked-transition parked-transition}
                                   :achievement
                                   {:tier (cond
                                            (= :grounded-change outcome)
                                            :fully-grounded
                                            (= :grounded-progress outcome)
                                            :grounded-progress
                                            (:commit data) :partial-authored
                                            :else :none)
                                    :summary (cond
                                               (= :grounded-change outcome)
                                               "Independently reviewed and grounded change"
                                               (= :grounded-progress outcome)
                                               "Independently reviewed and grounded progress; declared closure remains false"
                                               (:commit data)
                                               "Authored commit exists but the loop is incomplete"
                                               admitted-verification?
                                               "Historical verification admitted; production successor required"
                                               :else "No grounded achievement")
                                    :build (get-in @checkpoints [:build :judgment])
                                    :adjudication
                                    (get-in @checkpoints [:adjudication :judgment])}
                                   :failure
                                   (when-not (or (#{:grounded-change :grounded-progress} outcome)
                                                 admitted-verification?)
                                     (cond-> {:kind (or (:failure-kind data) outcome)
                                              :stage (or (:failure-stage data)
                                                         (last-error-phase @phase-events))
                                              :error (:error data)
                                              :backtrace (:backtrace finding)
                                              :repair-id (:repair/id finding)
                                              :discharge-contract
                                              (:discharge-contract finding)}
                                       (:build-retries data)
                                       (assoc :build-retries (:build-retries data))))
                                   :qa-targets
                                   {:selection {:policy selected-action}
                                    :achievement
                                    {:entity-id (get-in data [:witness
                                                              :implementation-id])}}
                                   :selection-review
                                   (when selection-judgment
                                     (merge
                                      {:question
                                       "Was this the best available selection?"
                                       :selected-mission
                                       (:selected-mission selection-judgment)
                                       :selected-action
                                       (:selected-action selection-judgment)
                                       :ranked-candidates
                                       (:ranked-candidates selection-judgment)
                                       :selection-reasons
                                       (:selection-reasons selection-judgment)}
                                      ;; the checkpoint's named absence when
                                      ;; a want decision kept no menu (part
                                      ;; 2b), copied beside the rows' key
                                      (select-keys selection-judgment
                                                   [:ranked-candidates-finding])))}
                         (:selected-cascade selection-judgment)
                         (assoc :selected-cascade (:selected-cascade selection-judgment))

                         mission-view
                         (assoc :mission-observation mission-view
                                :universe-after (:universe-after mission-view))

                         want-delta
                         (assoc :want-delta want-delta)

                         (seq (:reviews data))
                         (assoc :reviews (:reviews data))

                         (:open-cascade-refinement data)
                         (assoc :open-cascade-refinement
                                (:open-cascade-refinement data))

                         (and (#{:grounded-change :grounded-progress} outcome)
                              (:feature-card data))
                         (assoc :feature-card (:feature-card data)))
                       brief-ref ((or (:queue-fn opts) brief/queue-item!) brief-item)
                       delivery-qa-ref
                       (if (str/blank? (str (:commit data)))
                         {:status :not-a-delivery
                          :reason :no-authored-commit}
                         (run-phase!
                          opts @phase-context :delivery-qa
                          #(try
                             ((:delivery-qa-fn opts) opts brief-item)
                             (catch Throwable e
                               (throw
                                (ex-info
                                 "Delivery closed without Field Desk QA notes"
                                 {:failure-kind :delivery-qa-gate-failed
                                  :failure-stage :delivery-qa
                                  :attempt-id attempt-id
                                  :commit (:commit data)}
                                 e))))
                          (fn [ref]
                            {:delivery-qa-ref ref
                             :field-desk-endpoint
                             (delivery-qa/endpoint opts)})))
                       trace-path (or (get-in @checkpoints
                                               [:construction :judgment :trace-path])
                                      (:path @trace-publication))
                       close-state (let [{:keys [entity-id belief run-id]}
                                         @selected-entity-belief]
                                     (entity-state-at-close
                                      entity-id belief
                                      (cond-> {:run/id run-id}
                                        trace-path (assoc :trace-path trace-path))
                                      (str (Instant/now))))
                       outcome-entity (outcome-entity-at-close
                                       @selected-entity-belief close-state)
                       effective-artifact-binding
                       (or (:artifact-binding data)
                           (get-in @checkpoints
                                   [:build :judgment :validation :artifact-binding]))
                       d-task-result
                       (when @action-occurrence
                         (d-task/complete!
                          (or (:d-task-evidence-root opts) d-task/default-root)
                          @d-task-dispatch @d-task-context
                          (assoc data :dispatch-route @author-dispatch-route
                                      :artifact-binding effective-artifact-binding
                                      :files (get-in @checkpoints [:build :judgment :artifacts])
                                      :historical? (= :historical-verification-awaiting-validation outcome))
                          #(read-job! opts %)))
                       token-outcome-data-root
                       (or (:data-root execution-cohort) cohort/default-data-root)
                       construction-checkpoint
                       (when cohort?
                         (io/file token-outcome-data-root
                                  (name (:cohort/id start-event)) attempt-id
                                  "003-construction.edn"))
                       construction-source
                       (when (and construction-checkpoint
                                  (.isFile construction-checkpoint))
                         (let [bytes (Files/readAllBytes
                                      (.toPath construction-checkpoint))]
                           {:record-path (.getAbsolutePath construction-checkpoint)
                            :record-sha256 (sha256-bytes bytes)}))
                       token-comparison
                       (when (and cohort? @action-occurrence)
                         (retain-token-outcome!
                          token-outcome-data-root
                          (:cohort/id start-event) attempt-id
                          (get-in @checkpoints [:selection :judgment :token-outcome-prediction])
                          d-task-result (:commit data)
                          {:occurrence @action-occurrence :route @author-dispatch-route
                           :selection-recorded-at (get-in @checkpoint-events [:selection :recorded-at])
                           :expected @d-task-context :read-job #(read-job! opts %)
                           :fold-conditions
                           (mapcat :conditions
                                   (get-in @checkpoints
                                           [:construction :judgment :fold-output
                                            :wiring :boxes]))
                           :repo (:repo effective-artifact-binding)
                           :construction-source construction-source
                           :ledger-root (or (:learning-trial-ledger-root opts) learning-ledger/default-root)}))
                       _ (when token-comparison
                           (doseq [entry [(:entry token-comparison)
                                          (:surprise-entry token-comparison)]]
                             (machinery-stamp! "retain-token-outcome!"
                                               (:source-path entry))))
                       want-outcome-accounting
                       (or early-want-accounting
                           (when selected-action
                             (selected-want-outcome/receipt
                              (assoc (want-accounting-input
                                      accounting-close? mission-action
                                      selected-action data outcome
                                      mission-receipt)
                                     :token-comparison (:receipt token-comparison)))))
                       route-account
                       (route-attestation/retain!
                        (if attempt-evidence-dir
                          (.getParentFile (io/file attempt-evidence-dir))
                          (io/file (or (:run-record-dir opts) default-run-record-dir)
                                   (str (:run-id opts)) attempt-id))
                        (str (if-let [c (:cohort/id start-event)] (name c) (:run-id opts)) "/" attempt-id "/retained/route-attestation.edn")
                        (route-attestation/receipt
                         {:declarations (:route-attestation opts)
                          :events @checkpoint-events
                          :target (:target selected-action)
                          :token-comparison (:receipt token-comparison)}))
                       _ (machinery-stamp! "route-attestation!"
                                           (get-in route-account [:reference :path]))
                       kernel-example-result
                       (when (and cohort? @action-occurrence)
                         (retain-kernel-example!
                          (or (:data-root execution-cohort) cohort/default-data-root)
                          (:cohort/id start-event) attempt-id
                          {:prediction (get-in @checkpoints [:selection :judgment :token-outcome-prediction])
                           :occurrence @action-occurrence :artifact-sha (:commit data) :outcome outcome}
                          d-task-result @d-task-context #(read-job! opts %)))
                       _ (when kernel-example-result
                           (machinery-stamp! "retain-kernel-example!"
                                             (get-in kernel-example-result
                                                     [:entry :source-path])))
                       ;; PROOF-wm-works ⟨1⟩4 (final handoff): evaluate the
                       ;; accepted-increment predicate for THIS occurrence
                       ;; before the close is constructed, reading the
                       ;; producers' own results for its conjuncts: (a) the
                       ;; artifact binding the build checkpoint retained
                       ;; (task-execution-evidence's verdict fields), (b) the
                       ;; token comparison's measured rows (the measurement
                       ;; producer's output), (c) the selected cascade's
                       ;; declared acceptance locator. The typed result is
                       ;; recorded ON the close; a false predicate never
                       ;; refuses anything -- the close proceeds as the
                       ;; failure it is.
                       accepted-increment-result
                       ;; The predicate is evidence, never a gate: any error
                       ;; evaluating it is recorded as a typed :refused
                       ;; result, and the close proceeds.
                       ;;
                       ;; The resolver runs ONCE here, outside the call, so
                       ;; the step conjunct (b) measured travels onto the
                       ;; recorded result. Without it a reader cannot tell a
                       ;; (b) that measured the enacted step's token from one
                       ;; that measured nothing at all -- and (b) is satisfied
                       ;; either way (claude-5, reviewing a4dc67f6).
                       (let [decision-action (get-in selection-judgment
                                                     [:controller-decision :action])
                             decision-action (if (contains? decision-action :enacted-steps)
                                               decision-action
                                               (assoc decision-action
                                                      :enacted-steps
                                                      (get-in selection-judgment
                                                              [:controller-decision :selection-law :enacted-steps])))
                             {:keys [pattern enacted-step]} (enacted-step-pattern decision-action)
                             declared (set (map (fn [tok] (if (vector? tok) (second tok) tok))
                                                (:produces pattern)))
                             ;; the rows the measurement producer actually
                             ;; supplied for those declared tokens -- computed
                             ;; here so :declared-tokens and :measured-tokens
                             ;; on the record are DIFFERENT quantities. They
                             ;; briefly were not: both read (:produces pattern),
                             ;; so a close that measured nothing still reported
                             ;; its declared set under :measured-tokens
                             ;; (claude-5, reviewing 6afacb5b).
                             measured-rows
                             (let [;; the d-task source record's after-token rows
                                   ;; cover the whole declared universe (the
                                   ;; candidate's own tokens included); read
                                   ;; through the same source port the comparison
                                   ;; used, digested and re-read
                                   src (get-in d-task-result [:source :path])
                                   record (when src
                                            (try
                                              (let [bytes (Files/readAllBytes (.toPath (io/file src)))]
                                                (when (= (get-in d-task-result [:source :sha256])
                                                         (sha256-bytes bytes))
                                                  (edn/read-string (String. bytes "UTF-8"))))
                                              (catch Exception _ nil)))
                                   evidence (:after-token-evidence record)]
                               (vec (for [row (vec evidence)
                                          :when (contains? declared (second (:token row)))]
                                      {:token (:token row)
                                       ;; the d-task row itself carries
                                       ;; :after-locator and :result; the
                                       ;; predicate reads
                                       ;; [:measurement :after-locator]
                                       :measurement row})))]
                        (cond->
                         (assoc
                         (accepted-increment/evaluate-close
                        {:binding (get-in @checkpoints [:build :judgment :validation :artifact-binding])
                         ;; ⟨1⟩6 ruling: conjunct (b) reads the SELECTED
                         ;; candidate's OWN declared produced tokens (the
                         ;; first action's :produces), measured at the
                         ;; after-revision by the measurement producer (the
                         ;; d-task evidence's after-token rows cover the whole
                         ;; declared universe, including the candidate's own
                         ;; tokens). The horizon's predicted chain stays in
                         ;; the prediction record — it is NOT the measure of
                         ;; what this attempt produced. The prediction-filtered
                         ;; comparison rows above remain the (c)-facing and
                         ;; surprise-facing record, untouched.
                         ;; ⟨1⟩6: conjunct (b) measures the ENACTED step's
                         ;; produced tokens (resolved above from the
                         ;; decision's recorded :enacted-steps) — never
                         ;; precedence 0.
                         :token-rows measured-rows
                         ;; ⟨1⟩6 part 1: the acceptance declaration travels
                         ;; from the decision to the close. First the slot the
                         ;; class decision may populate; when it does not (the
                         ;; class path populates no action-level acceptance),
                         ;; the SELECTED candidate's own declared acceptance
                         ;; from its cascade source — carried with provenance
                         ;; (source file, target). A target whose source
                         ;; declares none yields nil, and the predicate says
                         ;; :no-acceptance-declared, never invented language.
                         :acceptance (or (get-in selection-judgment
                                                [:controller-decision :action :accepted-increment :acceptance])
                                         (cascade-sources/acceptance-of
                                          (:target (get-in selection-judgment [:controller-decision :action]))))
                         :after-revision (:commit data)
                         ;; ⟨1⟩6 finding 3: the enacted step's DECLARED
                         ;; products, so (b) can fail when nothing was
                         ;; measured rather than falling through to (c)
                         :declared-tokens (vec (sort-by pr-str declared))})
                         :criterion-step enacted-step
                         :measured-tokens (vec (sort-by pr-str (map :token measured-rows))))
                         ;; shot 4 (S3) 2b: a want cascade has no enacted
                         ;; step, so :declared-tokens is empty and (b) has no
                         ;; tokens to compare. Say so by name next to it: what
                         ;; a want click's close checks is not settled (R16).
                         (= :want-cascade (:source enacted-step))
                         (assoc :declared-tokens-finding
                                {:status :not-read
                                 :reason :want-cascade-close-checks-not-settled
                                 :box "R16"})))
                       ;; Production-to-construction feedback is not a
                       ;; declaration of a reusable cascade.  It records this
                       ;; run's provisional selection and only calls a pattern
                       ;; applied when the selected/enacted bridge and the
                       ;; recorded criterion step agree.  Selection alone has
                       ;; no positive learning effect.
                       cascade-feedback-receipt
                       (when selected-action
                         (cascade-feedback/receipt
                          {:run-id (:run-id opts)
                           :target (:target selected-action)
                           :selected-action selected-action
                           :outcome outcome
                           :want-outcome-accounting want-outcome-accounting
                           :diagnostic-occurrence-use
                           (:diagnostic/occurrence-use data)
                           :failure {:kind (:failure-kind data)
                                     :stage (:failure-stage data)}
                           :accepted-increment accepted-increment-result
                           :d-task-enactment d-task-result
                           :cascade-revision (get-in data [:revision :cascade-revision])
                           :artifact {:repo (or (get-in data [:artifact-binding :repo])
                                                (:repo data))
                                      :commit (:commit data)}}))
                       cascade-feedback-publication
                       (when cascade-feedback-receipt
                         (if (= :refused (:status cascade-feedback-receipt))
                           {:status :refused
                            :reason (:reason cascade-feedback-receipt)}
                           (if-let [feedback-path (:cascade-feedback-path opts)]
                           (try
                             (cascade-feedback/record! feedback-path
                                                       cascade-feedback-receipt)
                             (catch Exception e
                               {:status :refused
                                :reason (or (:cascade-feedback/refusal (ex-data e))
                                            :feedback-store-write-failed)
                                :message (.getMessage e)}))
                           ;; The composition root always supplies the
                           ;; production path. Direct runner callers (notably
                           ;; hermetic tests) may inspect the receipt without
                           ;; mutating the production feedback store.
                           {:status :not-published
                            :reason :feedback-path-not-supplied})))
                       pattern-graph-diff-publication
                       (when selected-action
                         (if-let [diff-dir (:pattern-graph-diff-dir opts)]
                           (pattern-graph-diff/publish!
                            {:run-id (:run-id opts)
                             :target (:target selected-action)
                             :selected-action selected-action
                             :outcome outcome
                             :terminal (:failure-kind data)
                             :want-outcome-accounting want-outcome-accounting
                             :d-task-enactment d-task-result
                             :artifact {:repo (or (get-in data [:artifact-binding :repo])
                                                  (:repo data))
                                        :commit (:commit data)}}
                            (:pattern-graph-path opts)
                            diff-dir)
                           {:status :not-published
                            :reason :pattern-graph-diff-dir-not-supplied}))
                       ;; B-C (PROOF-2 strategy row 34): the concentration
                       ;; carrier recorded ON the close. record! ran inside
                       ;; retain-token-outcome! above, before the predicate
                       ;; decided anything, and pattern-theta reads every
                       ;; appended row -- so the population is the rows
                       ;; appended at comparison, each annotated with its
                       ;; close's acceptance (this close's from the verdict
                       ;; just computed, since its file is not written yet).
                       ;; Typed absence when no comparison ran here.
                       b-update-snapshot
                       (if-not (and cohort? @action-occurrence)
                         {:status :missing :reason :no-token-comparison-at-this-close}
                         (learning-ledger/close-b-update
                          {:ledger-root (or (:learning-trial-ledger-root opts)
                                            learning-ledger/default-root)
                           :close-path (str (io/file (or (:data-root execution-cohort)
                                                         cohort/default-data-root)
                                                     (name (:cohort/id start-event))
                                                     attempt-id "007-closed.edn"))
                           :close-judgment {:occurrence @action-occurrence
                                            :accepted-increment accepted-increment-result}
                           :close-roots (:learning-trial-close-roots opts)
                           :learning-trial-receipt
                           (get-in token-comparison [:receipt :learning-trial-receipt])}))
                       close-judgment-base
                       (merge {:outcome outcome
                               :grounded? (boolean (#{:grounded-change :grounded-progress} outcome))
                               :artifact-only? (= :artifact-only outcome)
                               :occurrence @action-occurrence
                               :outcome-entity outcome-entity
                               :entity-state-at-close close-state
                               :surprise-ids (mapv :surprise/id (:surprises token-comparison))
                               :token-outcome-comparison (:receipt token-comparison)
                               :selected-want-outcomes want-outcome-accounting
                               :learning-trial-receipt (get-in token-comparison [:receipt :learning-trial-receipt])
                               :accepted-increment accepted-increment-result
                               :cascade-feedback
                               (when cascade-feedback-receipt
                                 (assoc cascade-feedback-receipt
                                        :publication cascade-feedback-publication))
                               :pattern-graph-diff pattern-graph-diff-publication
                               :b-update b-update-snapshot
                               :route-attestation (:receipt route-account)
                               :route-attestation-ref (:reference route-account)
                               :kernel-example (:receipt kernel-example-result)
                               :morning-brief-ref brief-ref
                               :delivery-qa-ref delivery-qa-ref
                               :job-texts @job-text-records
                               :duration-ms (- (System/currentTimeMillis) started)
                               :resource-use {:agent-turns @dispatched-turns}}
                              (select-keys data
                                           [:witness :effective-run-configuration
                                            :standing-readback :failure-kind
                                            :grounded-commit])
                              ;; item 26 slice B1: the want rule's whole output,
                              ;; outside run-ending's declared projection
                              (when want-close {:want-close want-close})
                              ;; item 19 (b''): every close of a want click
                              ;; pairs the selected action's :score with the
                              ;; selected rows' observation; nothing reads it yet
                              (when (want-click? selection-judgment selected-action
                                                 mission-action)
                                {:want-outcome
                                 (want-execution/want-outcome-record
                                  (:wants mission-action) (:score mission-action)
                                  (:want-holes selection-judgment) mission-receipt
                                  requested-outcome outcome)}))
                       run-ending-result
                       ;; Record-only classification needs no action
                       ;; occurrence: a completed dispatch failure before
                       ;; construction still classifies (typed failure
                       ;; details preserved; nil occurrence stays nil). The
                       ;; evidence manifest below keeps its occurrence gate.
                       (when cohort?
                         (retain-run-ending!
                          (or (:data-root execution-cohort) cohort/default-data-root)
                          (:cohort/id start-event) attempt-id
                          (merge
                           {:close close-judgment-base
                            :occurrence @action-occurrence
                            :route-attestation (:receipt route-account)
                            :outer-selection (:outer/selection (selected-target-reading/current-options opts))}
                           (run-ending-focus-input
                            (:controller-decision selection-judgment)))))
                       _ (when run-ending-result
                           (machinery-stamp! "retain-run-ending!"
                                             (get-in run-ending-result
                                                     [:entry :source-path])))
                       manifest (when (and cohort? @action-occurrence)
                                  ;; Closing used to sit outside the restart
                                  ;; debugger.  A manifest fault therefore
                                  ;; destroyed the run after successful
                                  ;; author/review/grounding work.  Give this
                                  ;; boundary the same repair-and-retry seam as
                                  ;; every earlier phase.
                                  (run-phase!
                                   opts @phase-context :close-evidence-manifest
                                   #(checkpoint-evidence-manifest
                                     @checkpoint-events
                                     (or (:data-root execution-cohort)
                                         cohort/default-data-root)
                                     (:cohort/id start-event)
                                     attempt-id
                                     (or (:target data)
                                         (:selected-mission selection-judgment))
                                     {:occurrence @action-occurrence
                                      :semantic-epoch semantic-epoch
                                      :token-outcome-entry (:entry token-comparison)
                                      :surprise-entry (:surprise-entry token-comparison)
                                      :route-attestation-entry (:entry route-account)
                                      :kernel-example-entry (:entry kernel-example-result)
                                      :run-ending-entry (:entry run-ending-result)})))
                       admitted-ids (mapv :evidence/id (:entries manifest))
                       closed (cond->
                               (term (assoc close-judgment-base
                                            :run-ending-classification
                                            (:receipt run-ending-result))
                                     {:kind :full-loop-outcome :attempt-id attempt-id})
                                (and cohort? @action-occurrence)
                                (assoc :retention-inputs
                                       {:occurrence @action-occurrence
                                        :state {:status :absent
                                                :reason :independent-observation-unavailable}
                                        :model {:status :absent
                                                :reason :declared-model-identity-unthreaded}
                                        :admitted-evidence admitted-ids}
                                       :evidence-manifest manifest))
                       run-route (packet-run-route selection-judgment
                                                   (get-in @checkpoints
                                                           [:selection :ground])
                                                   outcome
                                                   trace-path
                                                   {:selected-action selected-action
                                                    :requested-pin
                                                    (:run4/requested-pin opts)})
                       result-base (cond-> {:attempt-id attempt-id :opportunity-id opportunity-id
                               :outcome outcome :checkpoints @checkpoints
                               :job-texts @job-text-records
                               :d-task-enactment d-task-result
                               :surprise-ids (mapv :surprise/id (:surprises token-comparison))
                               :token-outcome-comparison (:receipt token-comparison)
                               :selected-want-outcomes want-outcome-accounting
                                            :learning-trial-receipt (get-in token-comparison [:receipt :learning-trial-receipt])
                               :accepted-increment accepted-increment-result
                               :cascade-feedback
                               (when cascade-feedback-receipt
                                 (assoc cascade-feedback-receipt
                                        :publication cascade-feedback-publication))
                               :pattern-graph-diff pattern-graph-diff-publication
                               :route-attestation (:receipt route-account)
                               :route-attestation-ref (:reference route-account)
                               :kernel-example (:receipt kernel-example-result)
                               :run-ending-classification (:receipt run-ending-result)
                               :morning-brief-ref brief-ref
                               :delivery-qa-ref delivery-qa-ref
                               :wm/route run-route
                               :trace-path trace-path
                               :trace-publication (trace-publication-receipt)
                               :data data}
                                execution-identity
                                (assoc :execution-identity execution-identity
                                       :execution-provenance execution-provenance))
                       closed-event
                       (when cohort?
                         (if cohort-source
                           (cohort/close-attempt! cohort-source
                                                  (:data-root execution-cohort)
                                                  attempt-id closed)
                           (cohort/close-attempt! attempt-id closed)))
                       _ (stamp-checkpoint! "close-attempt!" closed-event)
                       _ (when closed-event (stamp-attempt-tree! @job-text-records))
                       ;; PROOF-wm-works ⟨1⟩4 (final handoff): the B update
                       ;; is applied AFTER the close is written and ONLY
                       ;; when the predicate result recorded on that close is
                       ;; {:accepted? true} — a close that failed to construct
                       ;; (closed-event nil) or was refused writes no update.
                       ;; Occurrence-keyed exactly once; the ledger's own
                       ;; identity deduplication enforces the second run —
                       ;; this call never bypasses it (b-update reports
                       ;; :already-recorded rather than appending).
                       ;; The parameter the outcome informs is the pattern
                       ;; that DECLARED the accepted effect, not the head of
                       ;; the precedence: on the reference ticket's C2 the
                       ;; head is :aif/declare-the-conditioning while
                       ;; :restoration-accepted is declared by
                       ;; :contracts/holder-states-the-claim at index 3, so
                       ;; the hardcoded 0 credited the wrong pattern
                       ;; (claude-2's review, 2026-09-23).
                       b-update-result
                       (when (and closed-event
                                  (true? (:accepted? accepted-increment-result)))
                         (let [action (get-in selection-judgment [:controller-decision :action])
                               effect [(:target action)
                                       (get-in accepted-increment-result
                                               [:evidence :acceptance-token])]
                               b-update-pattern (learning-ledger/producer-of
                                                 (:precedence action) effect)]
                         (if-not (keyword? b-update-pattern)
                           ;; typed-none: the record does not say which
                           ;; pattern to credit, so nothing is written
                           {:status :not-attributed :attribution b-update-pattern}
                         (try
                           (learning-ledger/b-update
                            {:family b-update-pattern
                             ;; the occurrence as production identifies it;
                             ;; the commit sha is provenance, not the key
                             :occurrence @action-occurrence
                             :occurrence-identity (get-in accepted-increment-result
                                                           [:evidence :binding :commit])
                             :accepted-verdict accepted-increment-result
                             :ledger-root (or (:learning-trial-ledger-root opts)
                                              learning-ledger/default-root)})
                           (catch Exception e
                             {:status :refused
                              :reason (:learning-ledger/refusal (ex-data e))
                              :message (.getMessage e)})))))
                       ;; B-C: retained/b-update.edn holds the SAME snapshot
                       ;; the closed judgment carries under :b-update, plus
                       ;; the post-close learner's disposition (b-update runs
                       ;; only on an accepted close; when it ran, its own
                       ;; carrier's :dedup names whether the
                       ;; update-occurrence layer fired). Nothing here is a
                       ;; recomputation over a different population.
                       b-update-retained
                       (when closed-event
                         (let [f (io/file (or (:data-root execution-cohort)
                                              cohort/default-data-root)
                                          (name (:cohort/id closed-event))
                                          attempt-id "retained" "b-update.edn")
                               post-close
                               (if (nil? b-update-result)
                                 {:status :not-run
                                  :reason :close-not-accepted
                                  :accepted? (:accepted? accepted-increment-result)}
                                 (assoc (select-keys b-update-result
                                                     [:status :reason :attribution :family
                                                      :theta :occurrence-identity])
                                        :dedup (get-in b-update-result [:carrier :dedup :fired])))
                               content (assoc b-update-snapshot :post-close-update post-close)]
                           (io/make-parents f)
                           (spit f (pr-str content))
                           (machinery-stamp! "retain-b-update!" f)
                           {:path (.getPath f)}))
                       discharge-result
                       (repair-discharge/finalize-run!
                        {:root (or (:repair-root opts) repair/default-root)
                         :repo (or (:discharge-receipt-repo opts) "/home/joe/code/futon2")
                         :action selected-action
                         :interpretation (:interpretation-receipts selected-action)
                         :b-update b-update-result
                         :b-update-retained b-update-retained
                         :closed-event closed-event
                         :close-path (when closed-event
                                       (str (io/file (or (:data-root execution-cohort) cohort/default-data-root)
                                                     (name (:cohort/id closed-event)) attempt-id "007-closed.edn")))
                         :close {:attempt/id (or (:id execution-identity)
                                                 (when closed-event
                                                   (str (name (:cohort/id closed-event)) "--" attempt-id)))
                                 :run/id (:run-id opts) :closed-at (:recorded-at closed-event)
                                 :grounded? (boolean (#{:grounded-change :grounded-progress} outcome))}
                         :artifact {:repo (get-in data [:artifact-binding :repo]) :commit (:commit data)}
                         :artifact-binding (:artifact-binding data)
                         :files (get-in @checkpoints [:build :judgment :artifacts])
                         :author author :reviewer @reviewer-of-record
                         :review-job (:review-job data)
                         :read-job #((or (:read-job-fn opts) read-job!) opts %)
                         :evaluators (:repair-evaluators opts) :registry repair-evaluators/registry
                         :producer {:run/id (:run-id opts) :attempt/id external-attempt-id
                                    :runner-source-sha256 (get-in opts [:loaded-code-identity :runner/sha256])}})
                       retained (get-in closed-event [:payload :close-retention])
                       retained-manifest
                       (get-in closed-event [:payload :close-evidence-manifest])
                       result (cond-> (assoc result-base :repair/discharge discharge-result
                                            ;; WM-HABIT-STORE-RETIRE-I (Joe,
                                            ;; 2026-09-26: the legacy habit store
                                            ;; "can be retired"). This was
                                            ;; habit-reinforcement/close! into
                                            ;; cascade-habit/default-path
                                            ;; (data/wm-habit/cascade-prior.edn),
                                            ;; the last production writer of that
                                            ;; file, at every close. Nothing read
                                            ;; it: E comes from the enactment
                                            ;; records now (WM-HABIT-FOLD-CALL-I),
                                            ;; counted by a different rule — one
                                            ;; increment per enactment record,
                                            ;; gated on W_c — while this one
                                            ;; counted per successful close with
                                            ;; no W_c gate, over a history that
                                            ;; includes the withdrawn M-f11
                                            ;; (WM-HABIT-FOLD-WIRE-D, 655bbced).
                                            ;; The file stays on disk as history.
                                            ;; The absence is typed so a reader
                                            ;; can tell a retired close from a
                                            ;; legacy one; it is not a receipt
                                            ;; with a zero delta, which would read
                                            ;; as "the rule ran and declined".
                                            :habit-reinforcement
                                            {:absent :legacy-habit-store-retired})
                                retained (assoc :close-retention retained)
                                retained-manifest
                                (assoc :close-evidence-manifest retained-manifest))]
                   (if-let [path (:canary-out opts)]
                     (do (io/make-parents path)
                         (spit path (with-out-str (pp/pprint result))))
                     nil)
                   (emit-phase! opts @phase-context
                                {:phase :opportunity :transition :end :outcome outcome
                                 ;; PROOF-2b validates this existing commit at
                                 ;; author-wait. Retain it on the end event so
                                 ;; T3 applies the same qualified rule as the
                                 ;; finding producer instead of seeing only the
                                 ;; outcome label.
                                 :grounded-commit (:grounded-commit data)
                                 :reviewed-claim-refused? (:reviewed-claim-refused? data)
                                 :failure-kind (:failure-kind data)
                                 :duration-ms (- (System/currentTimeMillis) started)
                                 :tripwire/snapshot
                                 {:grounded-commit
                                  (or (:grounded-commit data)
                                      (when (:witness data) (:commit data)))
                                  :reviewer-job (:review-job data)
                                  :grounding-witnesses
                                  (cond-> [] (:witness data) (conj (:witness data)))}})
                   result))
        close! (fn [outcome data]
                 (let [refusal-resolution (volatile! nil)
                       ;; This construction carrier later becomes the same
                       ;; :effective-run-identity used by exclusion-row.
                       data (cond-> data
                              (get-in @checkpoints
                                      [:construction :judgment
                                       :mission-source-sha256])
                              (assoc :mission-source-sha256
                                     (get-in @checkpoints
                                             [:construction :judgment
                                              :mission-source-sha256])))]
                 (try
                   (validated-close!
                    outcome data observe-end! close-core!
                    (debugger/attached?)
                          (fn [condition]
                            (debugger/await-restart!
                             (assoc @phase-context
                                    :run-id (:run-id opts)
                                    :attempt-id attempt-id
                                    :opportunity-id opportunity-id
                                    :phase :close-refusal
                                    :nano-time-fn (or (:nano-time-fn opts)
                                                      #(System/nanoTime))
                                    :debugger-dwell-ledger
                                    (:debugger-dwell/state opts)
                                    :debugger-stop-value
                                    {:outcome outcome :data data}
                                    :debugger-has-stop-value? true)
                             (ex-info "Illegal refusal at close" condition)))
                          #(refusal-legality/retained-scored-field
                            (selected-target-reading/current-options opts))
                    #(vreset! refusal-resolution %))
                   (catch Throwable e
                     ;; Cohort-53 attempt-001 is retained as the historical
                     ;; counterexample: a close-time evidence refusal escaped
                     ;; and left no 007.  This boundary must always attempt the
                     ;; durable typed close before returning to the caller.
                     (let [failure-data (if (instance? clojure.lang.ExceptionInfo e)
                                          (ex-data e) {})
                           refusal-kind (or (:interpretation-evidence/refusal failure-data)
                                            (:limb-evidence/refusal failure-data)
                                            (:evidence-manifest/refusal failure-data)
                                            (:close-retention/refusal failure-data)
                                            (:failure-kind failure-data)
                                            :close-exception)
                           exception-class (.getName (class e))
                           finding ((or (:repair-system-record-fn opts)
                                        repair/record-system-failure!)
                                    {:attempt-id external-attempt-id
                                     :occurrence
                                     (occurrence-for
                                      (:repair/occurrence failure-data)
                                      external-attempt-id refusal-kind)
                                     :observation
                                     (observation-for :close-fallback)
                                     :repair-class :machine-failure
                                     :machine-repo (:repo code-state)
                                     :target (get-in @checkpoints
                                                     [:selection :judgment
                                                      :selected-mission])
                                     :failure-stage :close
                                     :outcome :build-failed
                                     :failure-kind refusal-kind
                                     :error (.getMessage e)
                                     :failure-data failure-data
                                     :opened-at (get-in time-cell
                                                        [:judgment :machine-state
                                                         :started-at])
                                     :discharge-contract
                                     (discharge-contract :machine-failure)})
                           route-file (when cohort?
                                        (io/file (or (:data-root execution-cohort)
                                                     cohort/default-data-root)
                                                 (name (:cohort/id start-event))
                                                 attempt-id "retained"
                                                 "route-attestation.edn"))
                           route (when (and route-file (.isFile route-file))
                                   (cohort/read-edn route-file))
                           sorry-data {:effective-run-configuration @effective-configuration
                                       ;; Only the controller's own throw is
                                       ;; :controller-threw; a close-core!
                                       ;; throw keeps the resolved disposition.
                                       :refusal/disposition
                                       (if-let [resolution @refusal-resolution]
                                         (get-in resolution [:data :refusal/disposition]
                                                 {:disposition :not-validated
                                                  :reason :work-outcome})
                                         {:disposition :debugger-error
                                          :reason :controller-threw})
                                       :outcome :build-failed
                                       :grounded? false
                                       :artifact-only? false
                                       :occurrence @action-occurrence
                                       :route-attestation route
                                       :failure-kind refusal-kind
                                       :failure-stage :close
                                       :error (.getMessage e)
                                       :exception-class exception-class
                                       :refusal-data failure-data
                                       :original-failure (when (:failure-kind data) data)
                                       :cause-chain (exception-cause-chain e)
                                       :repair-obligation finding
                                       ;; the production close contract
                                       ;; requires these; the thin fixture
                                       ;; prereg hid their absence and
                                       ;; cohort-54 attempt-001 orphaned on
                                       ;; "invalid close outcome"
                                       :duration-ms (- (System/currentTimeMillis)
                                                       started)
                                       :resource-use {:agent-turns
                                                      @dispatched-turns}
                                       :sorry {:kind refusal-kind
                                               :refusal-data failure-data}}
                           failure-evidence
                           ;; Same relaxation as the normal close above: the
                           ;; run-ending receipt is record-only and must be
                           ;; retained for a completed failure close without
                           ;; an action occurrence. failure-close-evidence!
                           ;; passes (:occurrence close-judgment), nil here.
                           ;; The manifest/retention-inputs blocks below keep
                           ;; the occurrence gate.
                           (when cohort?
                             (failure-close-evidence!
                              @checkpoint-events
                              (or (:data-root execution-cohort)
                                  cohort/default-data-root)
                              (:cohort/id start-event) attempt-id sorry-data))
                           _ (when failure-evidence
                               (machinery-stamp!
                                "retain-run-ending!"
                                (io/file cohort-data-root
                                         (name (:cohort/id start-event))
                                         attempt-id "retained"
                                         "run-ending-classification.edn")))
                           admitted-ids (mapv :evidence/id
                                              (get-in failure-evidence
                                                      [:manifest :entries]))
                           closed (cond->
                                   (term (assoc sorry-data
                                                :job-texts @job-text-records
                                                :run-ending-classification
                                                (:run-ending failure-evidence))
                                         {:kind :full-loop-close-failure
                                          :attempt-id attempt-id})
                                    (and failure-evidence @action-occurrence)
                                    (assoc :retention-inputs
                                           {:occurrence @action-occurrence
                                            :state {:status :absent
                                                    :reason :independent-observation-unavailable}
                                            :model {:status :absent
                                                    :reason :declared-model-identity-unthreaded}
                                            :admitted-evidence admitted-ids}
                                           :evidence-manifest
                                           (:manifest failure-evidence)))
                           ;; F41 (click 13, 2026-10-20): close-core! threw
                           ;; from persist-selection! before its own
                           ;; not-reached sorries were written, so the cohort
                           ;; close below refused :required-checkpoints-missing
                           ;; and that throw escaped this handler to the
                           ;; initialization catch, which wrote an empty
                           ;; checkpoint map under a synthetic attempt id.
                           ;; The durable event set, not the in-memory keys,
                           ;; says what is still absent: a refused selection
                           ;; append leaves @checkpoints holding the cell while
                           ;; the cohort holds only its typed sorry.  Any
                           ;; refusal of the close itself is retained on the
                           ;; returned record beside the original failure; it
                           ;; never replaces it.
                           close-result
                           (try
                             (doseq [cp required-checkpoints
                                     :when (not (contains? @checkpoint-events cp))]
                               (checkpoint! cp
                                            (sorry (keyword (str "not-reached-"
                                                                 (name cp)))
                                                   {:outcome :build-failed
                                                    :close-fallback refusal-kind})))
                             {:closed-event
                              (when cohort?
                                (if cohort-source
                                  (cohort/close-attempt!
                                   cohort-source
                                   (:data-root execution-cohort)
                                   attempt-id closed)
                                  (cohort/close-attempt!
                                   attempt-id closed)))}
                             (catch Throwable close-error
                               {:closed-event nil
                                :close-refusal
                                (if (instance? clojure.lang.ExceptionInfo
                                               close-error)
                                  (ex-data close-error)
                                  {:error-class (.getName (class close-error))
                                   :error (ex-message close-error)})}))
                       _ (stamp-checkpoint! "close-attempt!"
                                            (:closed-event close-result))
                       _ (when (:closed-event close-result)
                           (stamp-attempt-tree! @job-text-records))]
                       {:attempt-id attempt-id
                        :opportunity-id opportunity-id
                        :outcome :build-failed
                        :checkpoints @checkpoints
                        :data (cond-> sorry-data
                                (:close-refusal close-result)
                                (assoc :close-refusal
                                       (:close-refusal close-result)))
                        :closed-event (:closed-event close-result)})))))]
    (try
      (when-let [e (:error roster-result)]
        (if (= :agent-unavailable (:failure-kind (ex-data e)))
          (throw e)
          (throw (ex-info "Agent readiness observation failed"
                          {:outcome :agent-unavailable
                           :failure-kind :agent-readiness-failed
                           :failure-stage :agent-readiness
                           :failure-detail :unreachable}
                          e))))
      (when-let [e (:error code-state-result)]
        (throw (ex-info "Stack code-state observation failed"
                        {:outcome :incomplete
                         :failure-kind :code-state-failed
                         :failure-stage :code-state}
                        e)))
      ;; The ordinary-click ration is admitted by the component that owns the
      ;; authoritative readiness observation.  Endpoint preflight is useful
      ;; diagnostics, but cannot spend against a seat that became busy before
      ;; this check (wm-click-32828638, 2026-10-01).
      (run-phase! opts @phase-context :ration-admission
                  #(when-let [admit! (:readiness-admitted-fn opts)]
                     (admit!)))
      (run-phase! opts @phase-context :substrate-preflight
                  #(substrate-readiness! opts)
                  readiness-event)
      ;; WM-PHASE-SWALLOW-I: non-fatal as before; the refresh's own
      ;; outcome is recorded beside the phase's :ok, on the phase event and
      ;; (through :preference-refresh/state) the run record
      (let [r (run-phase! opts @phase-context :preference-refresh
                          #(let [r (refresh-record
                                   (or (:refresh-fn opts)
                                       (get *runtime-defaults* :refresh-fn)
                                       cv/maybe-refresh!))]
                             (some-> (:preference-refresh/state opts) (reset! r))
                             r)
                          (fn [r] {:refresh r}))]
        (when (and (or (:refresh-required? opts)
                       (get *runtime-defaults* :refresh-required?))
                   (not= :ok (:outcome r)))
          (throw (ex-info "Required decision-input refresh failed"
                          {:outcome :incomplete
                           :failure-kind :decision-input-freshness-unestablished
                           :failure-stage :preference-refresh
                           :refresh r}))))
      ;; One durable assessment may be produced before selection.  Preview
      ;; never executes this runner path.  The production composition owns
      ;; the canonical population and contact ports; this phase owns only the
      ;; single-contact/order boundary.
      (when (:ticket-readiness-refresh opts)
        (run-phase! opts @phase-context :ticket-readiness-refresh
                    #(ticket-readiness-refresh-step opts)
                    (fn [result] {:ticket-readiness result})))
      (let [{:keys [open-stop-lines repair-lifecycle-census]}
            (run-phase! opts @phase-context :stop-line-memory
                        #(let [open-stop-lines
                               ((or (:repair-open-fn opts) repair/open-obligations))
                               ;; This is evidence beside the operational collection,
                               ;; not its replacement: selection below still receives
                               ;; the established open-obligations shape.
                               repair-lifecycle-census
                               (try
                                 ((or (:repair-lifecycle-fn opts)
                                      repair/lifecycle-census))
                                 (catch Throwable t
                                   {:status :unavailable
                                    :reason :repair-lifecycle-census-unavailable
                                    :detail (or (ex-message t)
                                                (.getName (class t)))}))]
                           {:open-stop-lines open-stop-lines
                            :repair-lifecycle-census repair-lifecycle-census}))
            validation-lines
            (->> open-stop-lines
                 (filter #(or (= :awaiting-validation (:repair/status %))
                              (= :environmental-hold (:repair/class %))))
                 (take 1)
                 vec)
            historical-validation-lines
            (filterv #(and (= :awaiting-validation (:repair/status %))
                           (map? (:repair/verification %)))
                     validation-lines)
            outer-selection (:outer/selection
                             (selected-target-reading/current-options opts))
            ;; PC-R2' (b1): the click's selection is the outer selection
            ;; followed by want-execution/after-selection, which recruits,
            ;; publishes the reading, authors the occurrence squares, scores
            ;; and binds in one step. With no outer selection there is
            ;; nothing to execute, so the click abstains
            ;; (want-operating-conditions). The judge, its selected-target
            ;; reading and occurrence-square re-decisions and the
            ;; interpretation ask are no longer on the click path; their
            ;; records say so.
            judgement0
            (if outer-selection
              (:judgement (run-phase!
                           opts @phase-context :selection
                           #(try
                              (run-want-selection
                               (assoc opts :want-selection/retain-fn
                                      (fn [cell]
                                        (reset! pending-selection cell)
                                        (swap! checkpoints assoc :selection cell)))
                               outer-selection)
                              ;; WM-PHASE-KIND-I: a thrower's own bare :kind
                              ;; becomes the :failure-kind, not :untyped-failure
                              (catch Throwable e
                                (throw (or (phase-kind-failure e) e))))
                           #(select-keys % [:selection])))
              (run-phase!
               opts @phase-context :selection
               #(want-refusal! :no-outer-selection
                               {:reason :outer-selection-absent
                                :operator-action
                                (str "Enter through full-loop-runtime/run-opportunity!,"
                                     " which selects (or carries a direct task) before"
                                     " calling the runner. Only a direct call to the"
                                     " runner arrives here without :outer/selection.")})
               nil))
            ;; R16 from the want entry, now that there is one (recorded
            ;; only; nothing reads it back)
            _ (when-let [state (:want-entry-thetas/state opts)]
                (when-let [entry (:want-execution/entry judgement0)]
                  (reset! state {:thetas (want-entry-thetas opts entry)
                                 :source :want-entry-patterns})))
            selected-target-reading-record {:status :not-applicable
                                            :reason :want-execution-completed}
            occurrence-square-authoring-record {:status :not-applicable
                                                :reason :want-execution-completed}
            interpretation-ask-record nil
            ;; Q2/Q4/Q8 are earned when the selection exists.  Put that exact
            ;; decision and outer receipt on the pending terminal checkpoint
            ;; before selected-reading, cascade resume, dispatch or build can
            ;; throw.  The richer checkpoint below replaces this on success.
            _selection-carriers-retained
            (when (selected-entry judgement0)
              (let [cell (term (merge
                                ;; O1: keep what after-selection returned
                                ;; (now validated, below), or why retaining
                                ;; it failed
                                (want-selection-carried (:judgment @pending-selection))
                                {:controller-decision (:decision judgement0)
                                 :outer-task-selection (:outer-task-selection judgement0)}
                                (when (contains? (:judgment @pending-selection)
                                                 :want-execution/after-selection)
                                  {:want-selection/validated? true}))
                               (decision-ground (:decision judgement0)))]
                (reset! pending-selection cell)
                (swap! checkpoints assoc :selection cell)))
            ;; Q5: the one G selection is complete here. Its instant opens
            ;; the event clock the selected-only reading phase shares.
            selection-clock (monotonic-clock)
            selection-completed-at (selection-clock)
            selected-reading-record {:status :not-applicable
                                     :reason :want-execution-completed}
            world-at-selection (capture-selection-world!
                                (assoc opts :selection-completed-at
                                       (str selection-completed-at))
                                @phase-context
                                (:decision judgement0) roster
                                (or selected-reading-record interpretation-ask-record)
                                (or (:outer/selection (selected-target-reading/current-options opts))
                                    (:outer-task-selection judgement0)))
            mode-flags ((runtime-default opts :mode-flags-fn))
            ordinary-entry (selected-entry
                            judgement0
                            (:outer/selection
                             (selected-target-reading/current-options opts)))
            ;; Capture the exact production value before cascade execution can
            ;; throw.  A failed run must remain resumable without selection;
            ;; the terminal record historically retained only the exception.
            ;; A want cascade is named by its kind (want-execution/build-entry
            ;; sets :kind :want-cascade), not by the shape of its precedence
            ;; (shot 4, box S3, as shot 3 did for cascade-over-mission?).
            want-cascade-entry? (= :want-cascade (get-in ordinary-entry [:action :kind]))
            on-prod-history-checkpoint
            (when want-cascade-entry?
              (let [checkpoint
                    (on-prod-history/checkpoint!
                     (or (:on-prod-history-root opts) on-prod-history/default-root)
                     {:run-id (:run-id opts)
                      :attempt-id attempt-id
                      :selected-entry ordinary-entry
                      :selection-receipt (:outer-task-selection judgement0)
                      :world-at-selection world-at-selection})]
                (replay-progress/artifact-event!
                 opts :cascade-constructed
                 (select-keys checkpoint [:path :sha256 :run-id :attempt-id]))
                checkpoint))
            ;; Packet D3: a selected reading-family policy no longer stops
            ;; at the old execution-semantics refusal.  After the ONE G
            ;; selection the production seam binds and verifies the
            ;; canonical cascade identity, persists the cascade
            ;; append-only, compiles it with whatever attributed
            ;; operational authoring is genuinely available, validates it
            ;; and opens its journal.  Incomplete authoring HOLDS this same
            ;; phase as a typed, repairable, open-cascade condition (never
            ;; abstention, refusal, or no-selection, and never a rerun of
            ;; selection); the entry stays retained on the run record.
            cascade-execution0
            (when want-cascade-entry?
              (run-phase!
               opts @phase-context :cascade-execution
               #(wm-cascade-decision/execute-selected-cascade! ordinary-entry opts)
               #(select-keys % [:status :kind :cascade-digest
                                :compiled-digest])))
            ;; The live carrier includes D4's retry capability.  A configured
            ;; debugger/resume handler may repair and retry this held phase
            ;; now, without another click or selection.  Checkpoints below
            ;; retain only the serializable carrier.
            cascade-resume-handled
            (when (and (= :wm/open-cascade-execution-error
                          (:kind cascade-execution0))
                       (:open-cascade-resume-fn opts))
              (let [resume-fn (:open-cascade-resume-fn opts)]
                (run-phase!
                 opts @phase-context :cascade-resume
                 #(try
                    (resume-fn cascade-execution0 opts)
                    (catch clojure.lang.ArityException _
                      ;; Compatibility for explicitly supplied test and
                      ;; embedding handlers. Production D4 uses two args.
                      (resume-fn cascade-execution0)))
                 #(select-keys % [:status :kind :cascade-digest]))))
            cascade-execution
            (case (:status cascade-resume-handled)
              :resumed (:result cascade-resume-handled)
              :error cascade-resume-handled
              :cascade-evidence-error cascade-resume-handled
              cascade-execution0)
            ;; PC-R2' (b1): whenever an execution names the cascade it ran,
            ;; it is the canonical cascade the selection bound, whatever its
            ;; status (a held or failed execution that ran another cascade is
            ;; refused too, not only a ready one). Checked: the seam's own
            ;; execution and, after a D4 resume, the retried execution. NOT
            ;; checked: the D4 handler's refusal (review refused, delivery,
            ;; binding, requisition), which ran no cascade; its :cascade-digest
            ;; is the requisition's compiled digest, and comparing it closed a
            ;; twice-refused review as :want-execution/executed-not-canonical
            ;; instead of its own kind (W1, 2026-12-07).
            _want-execution-canonical
            (doseq [execution (distinct
                               [cascade-execution0
                                (when (= :resumed (:status cascade-resume-handled))
                                  cascade-execution)])
                    :when (some #(contains? execution %)
                                [:selected-cascade-digest :cascade-digest])]
              (validate-want-execution! ordinary-entry execution))
            persisted-cascade-execution
            (some-> cascade-execution
                    wm-cascade-decision/persistable-cascade-execution)
            entry (when-not (and cascade-execution
                                 (not= :cascade-ready (:status cascade-execution)))
                    (cond-> ordinary-entry
                      (:compiled-digest cascade-execution)
                      (assoc :compiled-cascade
                             (executable-cascade/load-record
                              (io/file (or (:executable-cascade-root opts)
                                           wm-cascade-decision/default-executable-cascade-root)
                                       (str (:compiled-digest cascade-execution) ".edn"))))))
            historical-action? (= :revalidate-historical-repair
                                  (get-in entry [:action :type]))
            repair-action? (contains? #{:repair-machine-failure
                                        :revalidate-historical-repair}
                                      (get-in entry [:action :type]))
            ;; Repair execution binds the selected obligation, never the first
            ;; unrelated member of the observed memory.
            stop-line (when repair-action?
                        (first (filter #(= (:repair/id %)
                                           (get-in entry [:action :target]))
                                       open-stop-lines)))
            supersede-deferred-completion!
            (fn [repair-class failure-kind failure-stage error failure-data]
              (let [successor
                    ((or (:repair-system-record-fn opts)
                         repair/record-system-failure!)
                     {:attempt-id attempt-id
                      :occurrence
                      (occurrence-for (:repair/occurrence failure-data)
                                      (or (get-in failure-data
                                                  [:author-job :job-id])
                                          external-attempt-id)
                                      failure-kind)
                      :observation (observation-for :deferred-completion-supersession)
                      :repair-class repair-class
                      :target (:target stop-line)
                      :selected-entry (:selected-entry stop-line)
                      :failure-stage failure-stage
                      :outcome :incomplete
                      :failure-kind failure-kind
                      :error error
                      :failure-data failure-data
                      :backtrace {:supersedes (:repair/id stop-line)}
                      :discharge-contract (discharge-contract repair-class)})]
                ((or (:repair-supersede-fn opts) repair/supersede!)
                 stop-line successor failure-kind)
                successor))
            historical-admission
            (when (and historical-action? stop-line
                       (:historical-verification-candidate-fn opts))
              ((:historical-verification-candidate-fn opts) stop-line))
            stop-lines (if (and repair-action? stop-line) [stop-line] [])
            reviewer (participants/select-reviewer! reviewer-of-record
                                                   repair-action? reviewer repair-reviewer)
            ;; :operator-actions RETIRED with the flat decision (SPEC
            ;; flat-removal H4, 2026-09-17): there are no flat candidates,
            ;; so no operator gates are queued from the judgement.
            operator-action-refs []
            judgement (cond-> (assoc judgement0
                             :run/id (:run-id opts)
                             :operator-action-refs operator-action-refs
                             :wm-version
                             ((or (:version-stamp-fn opts) trace/wm-version-stamp)
                              (assoc mode-flags
                                     :trigger trigger
                                     :real-actuation? true
                                     :author author
                                     :reviewer reviewer
                                     :repair-reviewer repair-reviewer)))
                        (and historical-action? (:run4/requested-pin opts))
                        (assoc :run4/requested-pin (:run4/requested-pin opts)
                               :run4/enacted-action (:action entry))
                        cohort?
                        (assoc :cohort-attempt
                               {:cohort/id (or (:cohort/id start-event)
                                               (:cohort-id execution-cohort))
                                :attempt/id attempt-id}))
            target (some-> entry selected-target)
            _ (reset! selected-entity-belief
                      {:selection-reached? true
                       :selection-made? (boolean entry)
                       :entity-id target
                       :belief (:belief judgement)
                       :run-id (:run/id judgement)})
            ranked-for-review (ranked-candidates judgement)
            ;; the choice's kind comes from its facts, not the rows'
            ;; shape (shot 5, S1 part 2b)
            discrimination (selection-discrimination
                            ranked-for-review
                            {:choice-facts (choice-facts/facts (:decision judgement))})
            selection-cell (if entry
                             (cond->
                              (term (merge
                                     ;; O1: what after-selection returned and
                                     ;; that it was validated, from the
                                     ;; pending cell this one replaces
                                     (want-selection-carried (:judgment @pending-selection))
                                     {:selected-mission (str target)
                                     :selection (:outer-task-selection judgement)
                                     :selected-action (:action entry)
                                     :token-outcome-prediction
                                     (token-outcome/freeze-prediction (:decision judgement))
                                     :controller-decision (:decision judgement)
                                     ;; a want decision without its kept
                                     ;; menu: the named absence beside the
                                     ;; rows' key, so no reader counts its
                                     ;; keys as candidates (part 2b)
                                     (if (sequential? ranked-for-review)
                                       :ranked-candidates
                                       :ranked-candidates-finding)
                                     ranked-for-review
                                     :selection-reasons
                                     (assoc
                                      (merge
                                       (select-keys (:decision judgement)
                                                    [:rank :controller-score
                                                     :selection-boundary :beta])
                                       (want-choice-rank (:decision judgement)))
                                      :discrimination discrimination)
                                     :trace-persistence (if repair-action?
                                                          :repair-action-not-traced
                                                          :after-construction)
                                     :outer-enactment (:outer-enactment entry)}
                                     ;; item 26 slice A: beside :selected-action,
                                     ;; never in it
                                     (when (contains? judgement :want-holes)
                                       {:want-holes (:want-holes judgement)}))
                                    (cond-> (decision-ground (:decision judgement))
                                     (and historical-action? (:run4/requested-pin opts))
                                     (assoc :run4/requested-pin (:run4/requested-pin opts)
                                            :run4/enacted-action (:action entry))))
                               (selected-cascade entry)
                               (assoc-in [:judgment :selected-cascade] (selected-cascade entry))
                               (:answer-delivery persisted-cascade-execution)
                               (assoc-in [:judgment :answer-delivery]
                                         (:answer-delivery persisted-cascade-execution))
                               (:readiness/selection-transient judgement0)
                               (assoc-in [:judgment
                                          :readiness/selection-transient]
                                         true))
                             ;; D8/AR-16: the abstained tick's typed declines
                             ;; must survive to the run record — the judge's
                             ;; own :dropped-candidates travel on the sorry
                             ;; cell, unchanged, for persist-run-record!.
                             ;; Injury 94091 / D3: the held open-cascade cell also retains the
                             ;; judgment — the controller decision with its measured node
                             ;; exercise — so the selection checkpoint on the run record stays
                             ;; resumable instead of degrading to a bare no-selection sorry.
                             ;; Injury 94091 / D3: the held open-cascade cell
                             ;; also retains the judgment -- the controller
                             ;; decision with its measured node exercise --
                             ;; so the selection checkpoint on the run record
                             ;; stays resumable instead of degrading to a
                             ;; bare no-selection sorry.
                             (let [held-cell
                               (sorry :no-selection
                                 (cond-> {:decision (:decision judgement)
                                          :dropped-candidates
                                          (get-in judgement
                                                  [:cascade-problems :dropped-candidates])}
                                   persisted-cascade-execution
                                   (assoc :downstream-refusal persisted-cascade-execution
                                          :held-phase
                                          (cond
                                            (:open-cascade persisted-cascade-execution)
                                            persisted-cascade-execution
                                            ;; Injury 94091: a typed :error
                                            ;; carrier from the resume
                                            ;; handler (or any typed :error
                                            ;; cascade condition) carries no
                                            ;; :phase and no :open-cascade
                                            ;; key, so the naive classifier
                                            ;; reads the hold as
                                            ;; no-selection.  The SAME
                                            ;; open-cascade phase is held;
                                            ;; project it explicitly.
                                            (= :error (:status persisted-cascade-execution))
                                            {:open-cascade true
                                             :repairable
                                             (not= false
                                                   (:repairable
                                                    persisted-cascade-execution))
                                             :kind (:kind persisted-cascade-execution)
                                             :repair (:repair persisted-cascade-execution)}
                                            :else nil))))]
                               (if (get-in held-cell [:sorry :held-phase])
                                 ;; A held open-cascade cell keeps the
                                 ;; measured loop-node exercise on its
                                 ;; decision, so the retained checkpoint is
                                 ;; resumable evidence, not a bare sorry.
                                 ;; It also keeps what the want selection
                                 ;; retained and the outer selection, as the
                                 ;; selected cell does, so the run record's
                                 ;; :want-selection names it (part 3b2).
                                 (assoc held-cell
                                        :judgment
                                        (cond-> (merge
                                                 (want-selection-carried
                                                  (:judgment @pending-selection))
                                                 {:decision
                                                  (loop-node-exercise/require-complete!
                                                   (:decision judgement))})
                                          (some? (:outer-task-selection judgement))
                                          (assoc :outer-task-selection
                                                 (:outer-task-selection judgement))))
                                 held-cell)))]
        (let [selection-cell (cond-> (-> selection-cell
                                         (assoc-in [:judgment :effective-run-configuration]
                                                   @effective-configuration)
                                         (assoc-in [:judgment :open-stop-lines]
                                                   {:count (count open-stop-lines)
                                                    :ids (mapv :repair/id open-stop-lines)})
                                         (assoc-in [:judgment :repair-lifecycle-census]
                                                   repair-lifecycle-census))
                               ;; PROOF-2b: the click's interpretation ask
                               ;; rides on the selection cell's judgment —
                               ;; selected and abstained (sorry) cells alike —
                               ;; so persist-run-record! writes it on the run
                               ;; record whether or not it published.
                               interpretation-ask-record
                               (assoc-in [:judgment :interpretation-ask]
                                         interpretation-ask-record)
                               ;; The selected-target phase runs after the
                               ;; initial selection checkpoint.  Keep its
                               ;; validated publication or typed refusal on
                               ;; the checkpoint that persist-run-record!
                               ;; actually serializes; retaining it only in
                               ;; the transient judgement made a real author
                               ;; contact look like "not required".
                               selected-target-reading-record
                               (assoc-in [:judgment :selected-target-reading-request]
                                         selected-target-reading-record)
                               occurrence-square-authoring-record
                               (assoc-in [:judgment :occurrence-square-authoring]
                                         occurrence-square-authoring-record)
                               true
                               (assoc-in [:judgment :world-at-selection]
                                         world-at-selection)
                               true
                               (retain-outer-task-selection
                                (boolean entry)
                                (:outer-task-selection judgement)
                                (reading-preparation-outcome/outcome
                                 judgement selected-target-reading-record)))]
          (reset! pending-selection selection-cell)
          (swap! checkpoints assoc :selection selection-cell))
        (when (= :author-response-unparseable (:kind persisted-cascade-execution))
          (throw (ex-info "Author response remained unparseable after one format correction"
                          {:outcome :guardrail-refusal
                           :failure-kind :author-response-unparseable
                           :failure-stage :cascade-resume
                           :author-job (:author-job persisted-cascade-execution)
                           :failure-detail persisted-cascade-execution})))
        (when-not entry
          ;; Injury 94091: a typed :error from the cascade-resume handler
          ;; (or any typed :error cascade condition without an :open-cascade
          ;; key) is a HELD, repairable, resumable phase of the selected
          ;; cascade -- never abstention.  Throwing the abstention message
          ;; here relabels a machine condition as the tick's abstention,
          ;; records a spurious repair obligation at the close boundary and
          ;; drops the selection checkpoint, exactly what
          ;; open_cascade_resume.clj's contract forbids.  The marker
          ;; exception carries the condition to the runner's catch, which
          ;; returns the held result without closing or recording anything.
          (throw (ex-info (if (= :error (:status persisted-cascade-execution))
                            "Selected cascade held in open-cascade phase"
                            "War Machine abstained or selected no addressable action")
                          (if (= :error (:status persisted-cascade-execution))
                            {::held-open-cascade-resume true
                             :outcome :incomplete
                             :failure-kind (:kind persisted-cascade-execution)
                             :held-phase (get-in @checkpoints
                                                 [:selection :sorry :held-phase])
                             :downstream-refusal persisted-cascade-execution}
                            (no-entry-failure-data judgement
                                                   persisted-cascade-execution
                                                   selected-target-reading-record)))))
        (when-let [uncast (seq (for [[role seat] [[:author author] [:reviewer reviewer]]
                                     :when (nil? seat)] role))]
          (throw (ex-info "Selected an action, but no cast was given for it"
                          {:outcome :agent-unavailable
                           :failure-kind :agent-unavailable
                           :failure-stage :agent-readiness
                           :failure-detail {:absent :no-cast-given :roles (vec uncast)}})))
        (let [reviewer-roster
              (if (restored? roster reviewer)
                (:roster
                 (run-phase! opts @phase-context :agent-readiness
                             #(wake-restored-agent! opts roster reviewer)
                             readiness-event))
                roster)]
          (when (or (= author reviewer)
                    (not (available? reviewer-roster reviewer)))
            (throw (ex-info "Selected reviewer is unavailable or is the author"
                            {:outcome :agent-unavailable
                             :failure-kind :agent-unavailable
                             :failure-stage :agent-readiness
                             :failure-detail (if (= author reviewer)
                                               :busy
                                               (agent-failure-detail reviewer-roster
                                                                     reviewer))
                             :author author :reviewer reviewer
                             :review-role (if repair-action?
                                            :ground-control :ordinary)}))))
        (when (and discrimination (not (:passes? discrimination)))
          (throw (ex-info "Leading feasible policies have no posterior discrimination"
                          {:outcome :policy-nondiscrimination
                           :failure-kind :policy-nondiscrimination
                           :failure-stage :selection
                           :target target
                           :selected-entry entry
                           :discrimination discrimination})))
        (mint-action-occurrence-once!
         action-occurrence
         {:run-id (:run-id opts)
          :cohort-id (str (or (:cohort/id start-event)
                              (:cohort-id execution-cohort)
                              "non-cohort"))
          :attempt-id attempt-id
          :selected-action (:action entry)
          :now #(Instant/now)
          :uuid-fn #(UUID/randomUUID)})
        (reset! d-task-context
                (d-task/context (:decision judgement) @action-occurrence
                                (some-> (:declaration-reads/state opts) deref)))
        (let [interpretation
              (when (= :receipt (:interpretation-mode opts))
                (when-not attempt-evidence-dir
                  (throw (ex-info "Interpretation requires an existing cohort evidence directory"
                                  {:outcome :incomplete :failure-kind :interpretation/cohort-required})))
                (run-phase!
                 opts @phase-context :interpretation
                 #(interpretation-job/run!
                   opts (:action entry)
                   {:occurrence @action-occurrence :semantic-epoch semantic-epoch
                    :data-root (.getCanonicalPath
                                (io/file (or (:data-root execution-cohort) cohort/default-data-root)))
                    :start-event-sha256
                    (interpretation-evidence/sha256
                     (Files/readAllBytes (.toPath (io/file (.getParentFile (io/file attempt-evidence-dir))
                                                         "001-time-step.edn"))))
                    :interpreter-job {:status :none :reason :not-dispatched}
                    :author (or (:interpreter opts) author) :schema-version 1}
                   attempt-evidence-dir
                   {:transport-failure-kind transport-failure-kind
                    :ready! (fn [actor] ((or (:interpretation-readiness-fn opts) agent-readiness!) opts actor))
                    :dispatch! (fn [actor prompt]
                                 ((or (:dispatch-fn opts) dispatch!) opts actor "wm-full-loop" target prompt))
                    :poll! (fn [job-id] ((or (:poll-fn opts) poll-job!) opts job-id))
                    :charge! (fn [] (swap! dispatched-turns inc))
                    :construct! (fn [record read-bytes] (receipt-construction/construct! record read-bytes opts))})))
              {:keys [mission construction]}
              (run-phase! opts @phase-context :construction
                          #(hash-map
                            :mission (if-let [mission-fn (:mission-fn opts)]
                                       (mission-fn target)
                                       (mission-for-decision entry target (:repair-root opts)))
                            :construction (if interpretation
                                            (:construction interpretation)
                                            ((or (:construct-fn opts) construct-for-decision) entry))))
              wiring-result (when construction
                              (construction-wiring-result
                               construction
                               (:construction-wiring-fn opts)
                               false))
              ;; Present the same validated observations as the checkpoint;
              ;; prompts must not re-observe mutable repository state.
              construction (when construction
                             (assoc construction :wiring (:wiring wiring-result)
                                                 :fold-output (:fold-output wiring-result)))]
          (when-not construction
            (throw (ex-info "No construction for selected decision"
                            {:outcome :construction-failed
                             :failure-stage :construction
                             :target target
                             :selected-entry
                             (select-keys entry [:action :controller-score :G-efe])})))
          (when (= :invalid (:status wiring-result))
            (throw (ex-info "Construction fold wiring is missing or malformed"
                            {:outcome :construction-failed
                             :failure-kind (:failure-kind wiring-result)
                             :fold-findings (:findings wiring-result)
                             :failure-stage :construction
                             :target target})))
          (when (= :refused (:status wiring-result))
            (throw (ex-info "Construction fold wiring explicitly refused"
                            {:outcome :construction-failed
                             :failure-kind :fold-wiring-refused
                             :failure-stage :construction
                             :target target
                             :wiring-refusal (:fold-output wiring-result)})))
          ;; A constructed selection enters the canonical trace as an event.
          ;; Cascade habit reinforcement requires observed token outcomes at close;
          ;; neither selection nor successful construction reinforces it.
          (reset! observed-selection (assoc judgement :d-task-context @d-task-context))
          (let [publication (publish-observed-selection! nil)
                trace-path (:path publication)
                _ (when-let [record (:record publication)]
                    (swap! pending-selection reconcile-selection-publication record)
                    (swap! checkpoints update :selection reconcile-selection-publication record))
                construction-cell
                (term (cond-> {:mission (str target)
                              :mission-source-sha256 (get-in mission [:source :sha256])
                              :cascade (select-keys construction
                                                    [:psi :cascade-score :semilattice :cascade-structure
                                                     :operational-plan
                                                     :construction-kind
                                                     :selected-action
                                                     :outer-enactment
                                                     :capability-contract
                                                     :actuation-contract
                                                     :repair-contract])
                              :sorries (let [holes (get-in wiring-result [:fold-output :policy-holes])]
                                         (when (sequential? holes) (vec holes)))
                              :wiring (:wiring wiring-result)
                              :fold-output (:fold-output wiring-result)
                              :shape-validation (:shape-validation wiring-result)
                              :correspondence-validation (:correspondence-validation wiring-result)
                              :selection-enaction
                              (selection-enaction-record
                               (:action entry)
                               (:action entry)
                               {:source :runner-selection})
                              :patterns (vec (:shown construction))
                              :deposit nil
                              :trace-path trace-path}
                               (selected-cascade entry)
                               (assoc :selected-cascade (selected-cascade entry))
                               interpretation
                               (assoc :receipted-construction (:receipted-construction construction)
                                      :interpretation-receipt (:receipt interpretation)
                                      :interpretation-timing (:timing interpretation))

                               (and (nil? interpretation) (:interpretation-receipt construction))
                               (assoc :interpretation-receipt (:interpretation-receipt construction))

                               (= :refused (:status wiring-result))
                               (assoc :wiring-refusal (:fold-output wiring-result)))
                             {:kind :decision-pinned-construction
                              :selected-action (:action entry)})]
          (persist-selection! trace-path)
          (checkpoint! :construction construction-cell)
          (when (:interpretation-receipt (:judgment construction-cell))
            (reset! measurement-state
                    (measurement/begin! attempt-evidence-dir (:judgment construction-cell)
                                        #(str (Instant/now)) author)))
          (when historical-action?
            (when-let [failed (seq (historical-admission-failures
                                    stop-line historical-admission
                                    {:author author :repair-reviewer repair-reviewer}))]
              (throw (ex-info "Selected historical admission does not match obligation or actors"
                              {:outcome :historical-verification-refused
                               :failure-kind :historical-verification-admission-invalid
                               :failure-stage :construction
                               :failed (vec failed)
                               :admission-author
                               (or (get-in historical-admission [:actors :author])
                                   {:absent :no-author-on-admission})
                               :admission-reviewer
                               (or (get-in historical-admission [:actors :reviewer])
                                   {:absent :no-reviewer-on-admission})
                               :casting-author (or author {:absent :no-author-cast})
                               :casting-repair-reviewer
                               (or repair-reviewer {:absent :no-repair-reviewer-cast})
                               :repair-obligation stop-line})))
            (when-not (:historical-verification-execute-fn opts)
              (throw (ex-info "Historical verification execution port missing"
                              {:outcome :historical-verification-refused
                               :failure-kind :historical-verification-port-missing
                               :failure-stage :construction
                               :repair-obligation stop-line})))
            (let [execution-identity (or execution-identity
                                         {:kind :runner-execution :id attempt-id})
                  transition ((:historical-verification-execute-fn opts)
                              {:execution-identity execution-identity
                               :obligation stop-line
                               :candidate historical-admission})]
              (when-let [failed (seq (historical-transition-failures
                                      stop-line historical-admission
                                      execution-identity transition))]
                (throw (ex-info "Historical verification transition malformed"
                                {:outcome :historical-verification-refused
                                 :failure-kind :historical-verification-transition-invalid
                                 :failure-stage :construction
                                 :failed (vec failed)
                                 :repair-obligation stop-line})))
              (checkpoint! :dispatch
                           (sorry :historical-verification-no-author-dispatch
                                  {:verification-attempt execution-identity}))
              (checkpoint! :build
                           (sorry :historical-code-identity-unchanged
                                  {:verification-id (:verification-id transition)}))
              (checkpoint! :adjudication
                           (term {:before nil :after nil
                                  :witness {:resolved? false :dial-moved? false}
                                  :build-match {:commit nil :review-approved? false}
                                  :dial {:moved? false :implementation-id nil}
                                  :verification-id (:verification-id transition)
                                  :verification-attempt execution-identity
                                  :repair-id (:repair/id transition)
                                  :repair-status :awaiting-validation
                                  :repair-resolved? false
                                  :production-successor-required? true}
                                 {:kind :historical-verification-admission
                                  :evidence (:verification-artifact transition)}))
              (throw (ex-info "Historical repair verification admitted for validation"
                              {:historical-verification-completion-token
                               historical-verification-completion-token
                               :outcome :historical-verification-awaiting-validation
                               :repair-obligation transition
                               :verification-attempt execution-identity}))))
          (let [snapshot (when stop-line
                           (deferred-completion-snapshot opts stop-line))
                deferred-completion-stage (:failure-stage stop-line)
                _ (when (and snapshot (not= "done" (:state snapshot)))
                    (if (contains? terminal-states (:state snapshot))
                      (let [error (str "Deferred completion job terminated as "
                                       (:state snapshot))
                            successor
                            (supersede-deferred-completion!
                             :machine-failure :deferred-completion-job-terminal
                             deferred-completion-stage error
                             {:job-id (:job-id snapshot)
                              :job-state (:state snapshot)})]
                        (throw (ex-info error
                                        {:outcome :incomplete
                                         :failure-kind :deferred-completion-job-terminal
                                         :failure-stage deferred-completion-stage
                                         :repair-obligation successor})))
                      (throw
                       (ex-info
                        "Deferred completion job is still active; no replacement turn dispatched"
                        {:outcome :incomplete
                         :failure-kind :deferred-completion-job-not-complete
                         :failure-stage deferred-completion-stage
                         :repair-obligation stop-line
                         :job-id (:job-id snapshot)
                         :job-state (:state snapshot)}))))
                deferred-review-job (when (and snapshot
                                                (= :reviewer-wait deferred-completion-stage))
                                       snapshot)
                deferred-author-job
                (cond
                  ;; Deliberately unchanged. A commit-shape check here would be
                  ;; unreachable in effect: deferred-completion-artifact-failure below
                  ;; refuses a malformed ref before this value is ever used as
                  ;; the commit, and a non-done snapshot has already thrown
                  ;; above. A second guard would look like defence and be tested
                  ;; by nothing.
                  (and snapshot (= :author-wait deferred-completion-stage)
                       (:artifact-ref snapshot))
                  snapshot

                  deferred-review-job
                  (get-in stop-line [:failure-data :author-job]))
                _ (when (and deferred-review-job
                             (nil? deferred-author-job))
                    (let [error
                          "Reviewer deferred-completion lacks the original author-job provenance"
                          successor
                          (supersede-deferred-completion!
                           :machine-failure :deferred-completion-provenance-missing
                           :reviewer-wait error
                           {:job-id (:job-id deferred-review-job)})]
                      (throw
                       (ex-info error
                                {:outcome :incomplete
                                 :failure-kind :deferred-completion-provenance-missing
                                 :failure-stage :reviewer-wait
                                 :repair-obligation successor}))))
                _ (when-let [failure (deferred-completion-artifact-failure deferred-completion-stage
                                                                snapshot)]
                    (let [error (:message failure)
                          failure-kind (:failure-kind failure)
                          artifact-ref (:artifact-ref failure)
                          successor
                          (supersede-deferred-completion!
                           :machine-failure failure-kind
                           :author-wait error
                           (cond-> {:job-id (:job-id snapshot)
                                    :job-state (:state snapshot)}
                             artifact-ref (assoc :artifact-ref artifact-ref)))]
                      (throw
                       (ex-info error
                                (cond-> {:outcome :incomplete
                                         :failure-kind failure-kind
                                         :failure-stage :author-wait
                                         :repair-obligation successor}
                                  artifact-ref
                                  (assoc :artifact-ref artifact-ref))))))
                deferred-author-context
                (when (and deferred-author-job
                           (= :author-wait deferred-completion-stage))
                  (get-in stop-line
                          [:failure-data :deferred-author-dispatch-context]))
                deferred-context-failure
                (when (and deferred-author-job
                           (= :author-wait deferred-completion-stage))
                  (deferred-author-context-failure stop-line deferred-author-job))
                _ (when deferred-context-failure
                    (let [error "Deferred author completion lacks its original dispatch context"
                          successor
                          (supersede-deferred-completion!
                           :machine-failure deferred-context-failure :author-wait error
                           {:job-id (:job-id deferred-author-job)
                            :dispatch-context deferred-author-context})]
                      (throw (ex-info error
                                      {:outcome :incomplete
                                       :failure-kind deferred-context-failure
                                       :failure-stage :author-wait
                                       :repair-obligation successor}))))
                fresh-author? (nil? deferred-author-job)
                _ (reset! author-dispatch-route (if fresh-author? :fresh-author :deferred-completion))
                author-repo (if fresh-author?
                              (target-repository opts entry mission code-state)
                              (:repository deferred-author-context))
                pre-author-head (if fresh-author?
                                  (observe-repo-head opts author-repo)
                                  (:pre-author-head deferred-author-context))
                prompt-for-head
                (fn [head-observation plan]
                  (author-enactment-prompt
                   opts
                   (assoc prompt-opts
                                        :reviewer reviewer
                                        :surprise-root
                                        (or (:surprise-root opts)
                                            (:data-root execution-cohort)
                                            cohort/default-data-root)
                                        :target-repository author-repo
                                        :target-repository-head
                                        (:head head-observation)
                                        :repository-plan plan
                                        ;; UNTICKED-WORK-UNSEEN: the author
                                        ;; must see the exact locators the
                                        ;; selected wants are measured
                                        ;; against, at the dispatch bound for
                                        ;; this run.
                                        :selected-want-locators
                                        (get-in @d-task-dispatch
                                                [:dispatch :occurrence :action/value
                                                 :observation-locators]))
                   target mission construction stop-lines))
                _ (mission-contract/require-before-author! (:selected-action construction))
                acceptance-readiness
                (mission-contract/require-acceptance-before-author!
                 (:selected-action construction)
                 (cascade-sources/acceptances-of target)
                 (cascade-sources/target-declared? target))
                construction (assoc construction
                                    :preauthor-acceptance-readiness
                                    acceptance-readiness)
                mission-applicable?
                (mission-measurement-applicable?
                 mission (:selected-action construction)
                 deferred-author-job deferred-author-context)
                _ (reset! d-task-dispatch
                          (if (and deferred-author-job mission-applicable?)
                            (:d-task-dispatch deferred-author-context)
                            (d-task/capture-result
                             (assoc @d-task-context
                                    :declaration-reads (some-> (:declaration-reads/state opts) deref)
                                    :before pre-author-head))))
                _ (when-not (= :captured (:status @d-task-dispatch))
                    (throw (ex-info "Selected action could not be bound to the D task dispatch"
                                    {:outcome :incomplete
                                     :failure-kind (:kind @d-task-dispatch)
                                     :failure-stage :author-dispatch
                                     :d-task-dispatch @d-task-dispatch})))
                repository-plan
                (if deferred-author-job
                  (:repository-plan deferred-author-context)
                  (repository-plan
                   opts code-state entry
                   (get-in @d-task-dispatch
                           [:dispatch :occurrence :action/value
                            :observation-locators])))
                retained-mission-event
                (when (and mission-applicable? deferred-author-job)
                  (let [origin (:mission-observation-origin deferred-author-context)]
                    (when-not (and (= (:cohort-id origin) (:cohort/id start-event))
                                   (string? (:attempt-id origin)))
                      (throw (ex-info "Deferred mission baseline origin invalid"
                                      {:failure-kind :pre-author-baseline-origin-invalid})))
                    (if cohort-source
                      (cohort/read-pre-author-baseline
                       cohort-source (:data-root execution-cohort) (:attempt-id origin))
                      (cohort/read-pre-author-baseline (:attempt-id origin)))))
                fresh-mission-baseline
                (capture-pre-author-mission-baseline
                 mission-applicable? (:dispatch @d-task-dispatch)
                 author-repo (:head pre-author-head))
                mission-baseline
                (if (and mission-applicable? deferred-author-job)
                  (:baseline retained-mission-event)
                  fresh-mission-baseline)
                _ (when (and mission-applicable? deferred-author-job
                             (or (not= (:cohort/id retained-mission-event)
                                       (get-in deferred-author-context
                                               [:mission-observation-origin :cohort-id]))
                                 (not= (:attempt/id retained-mission-event)
                                       (get-in deferred-author-context
                                               [:mission-observation-origin :attempt-id]))
                                 (not= mission-baseline
                                       (:mission-observation-baseline deferred-author-context))))
                    (throw (ex-info "Deferred mission baseline event binding invalid"
                                    {:failure-kind :pre-author-baseline-origin-invalid})))
                _ (when (and mission-applicable?
                             (not= :captured (:status mission-baseline)))
                    (throw (ex-info "Pre-author mission baseline unavailable"
                                    {:failure-kind :pre-author-baseline-unavailable
                                     :baseline mission-baseline})))
                _ (when (and mission-applicable? deferred-author-job
                             (not= fresh-mission-baseline mission-baseline))
                    (throw (ex-info "Deferred mission baseline rebound"
                                    {:failure-kind :pre-author-baseline-rebound})))
                _ (when (and mission-applicable? (not cohort?))
                    (throw (ex-info "Durable pre-author baseline required"
                                    {:failure-kind :pre-author-baseline-durability-disabled})))
                _ (when (and mission-applicable? (not deferred-author-job))
                    (if cohort-source
                      (cohort/append-pre-author-baseline!
                       cohort-source (:data-root execution-cohort) attempt-id mission-baseline)
                      (cohort/append-pre-author-baseline! attempt-id mission-baseline)))
                effective-run-identity
                {:schema :wm/effective-run-identity-v1
                 :target target
                 :giraffe-manifest-sha256
                 (get-in (selected-target-reading/current-options opts) [:outer/selection :giraffe/manifest-sha256])
                 ;; Shot 2 (box S5): a want action has no :policy-key; its
                 ;; policy is the bound canonical cascade, named by its
                 ;; digest (rows and structure), so a different cascade over
                 ;; the same mission is a different run.
                 :policy-id (or (get-in entry [:action :policy-key 2])
                                (get-in entry [:action :cascade-digest]))
                 :compiled-check-set-sha256
                 (sha256
                  (->> (tree-seq coll? seq construction)
                       (filter map?)
                       (mapcat (fn [m]
                                 (for [[occurrence clause] m
                                       :when (and (vector? occurrence)
                                                  (map? clause)
                                                  (contains? clause :completion-check))]
                                   [occurrence (:completion-check clause)])))
                       distinct
                       (sort-by pr-str)
                       vec))
                 :mission-source-sha256 (get-in mission [:source :sha256])
                 :base-head (:head pre-author-head)}
                _effective-run-comparison
                (run-phase!
                 opts @phase-context :effective-run-comparison
                 #(let [comparison
                        (effective-run-history/compare-index
                         (or (:run-record-dir opts) default-run-record-dir)
                         effective-run-identity)]
                    (when-let [state (:effective-run-comparison/state opts)]
                      (reset! state comparison))
                    (effective-run-history/require-novel! comparison))
                 #(select-keys % [:status]))
                outer-repeat-inputs
                {:schema :wm/outer-repeat-inputs-v1
                 :target target
                 :selection-input-digest (:selection-input-digest world-at-selection)
                 :outer-selection
                 (select-keys (:outer/selection (selected-target-reading/current-options opts))
                              [:cascade-id :cascade-index :giraffe/run-id
                               :giraffe/manifest-sha256 :makeup/sha256 :focus
                               :selected-relation])
                 :selected-target-reading-sha256 (sha256 selected-target-reading-record)
                 :selected-reading-sha256 (sha256 selected-reading-record)
                 :construction-sha256 (sha256 construction)
                 :repository author-repo
                 :pre-author-head (:head pre-author-head)
                 :d-task-dispatch-sha256 (sha256 @d-task-dispatch)
                 :mission-baseline-sha256 (sha256 mission-baseline)}
                _outer-repeat-comparison
                (run-phase!
                 opts @phase-context :outer-repeat-comparison
                 #(let [comparison
                        (outer-refusal-history/compare-history
                         (or (:run-record-dir opts) default-run-record-dir)
                         outer-repeat-inputs)]
                    (when-let [state (:outer-repeat-comparison/state opts)]
                      (reset! state comparison))
                    (outer-refusal-history/require-new-inputs! comparison))
                 #(select-keys % [:status]))
                author-prompt-text
                (prompt-for-head pre-author-head repository-plan)
                author-response
                (run-phase! opts @phase-context :author-dispatch
                            #(if deferred-author-job
                               {:job-id (:job-id deferred-author-job)
                                :state "done"
                                :deferred-completion? true
                                :completes-attempt (:attempt-id stop-line)}
                               (charge-dispatched-turn! opts dispatched-turns author
                                "wm-full-loop" target
                                author-prompt-text)))
                author-job-id (:job-id author-response)]
            (checkpoint! :dispatch
                         (term {:agent author
                                :availability (if deferred-author-job
                                                :deferred-completion
                                                :invoke-ready)
                                :job-id author-job-id
                                :prompt-ref (str "agency-job:" author-job-id)
                                :completes-attempt (when deferred-author-job
                                            (:attempt-id stop-line))}
                               {:kind (if deferred-author-job
                                        :agency-deferred-completion
                                        :agency-dispatch)
                                :response author-response}))
            (let [initial-author-job
                  (if deferred-author-job
                    deferred-author-job
                    (try
                      (run-phase! opts @phase-context :author-wait
                                  #((or (:poll-fn opts) poll-job!)
                                    opts author-job-id)
                                  nil
                                  #(author-wait-terminal-condition opts %))
                      (catch Throwable e
                        (throw
                         (ex-info (.getMessage e)
                                  (merge (ex-data e)
                                         {:failure-stage :author-wait
                                          :author-job-id author-job-id
                                          :deferred-author-dispatch-context
                                          (cond->
                                           {:schema :wm/deferred-author-dispatch-context-v1
                                            :target target
                                            :repository author-repo
                                            :pre-author-head pre-author-head
                                            :repository-plan repository-plan
                                            :job-id author-job-id
                                            :prompt-sha256 (sha256 author-prompt-text)}
                                            mission-applicable?
                                            (assoc
                                             :mission-observation-baseline mission-baseline
                                             :mission-observation-origin
                                             (or (:mission-observation-origin
                                                  deferred-author-context)
                                                 {:cohort-id (:cohort/id start-event)
                                                  :attempt-id attempt-id})
                                             :d-task-dispatch @d-task-dispatch))})
                                  e)))))
                  retry-author?
                  (and fresh-author?
                       (pos? (:author-infrastructure-retries opts 0))
                       (author-infrastructure-failure? initial-author-job))
                  retry-pre-author-head
                  (when retry-author? (observe-repo-head opts author-repo))
                  retry-author-prompt-text
                  (when retry-author?
                    (prompt-for-head retry-pre-author-head repository-plan))
                  retry-response
                  (when retry-author?
                    (run-phase! opts @phase-context :author-retry-dispatch
                                #(charge-dispatched-turn! opts dispatched-turns author
                                   "wm-full-loop" target
                                   retry-author-prompt-text)))
                  retry-job
                  (when retry-author?
                    (run-phase! opts @phase-context :author-retry-wait
                                #((or (:poll-fn opts) poll-job!)
                                  opts (:job-id retry-response))
                                nil
                                #(handoff-wait-terminal-condition
                                  :author-retry-wait %)))
                  author-retries
                  (cond-> []
                    retry-author?
                    (conj (select-keys initial-author-job
                                       [:job-id :state :terminal-code
                                        :terminal-message])))
                  author-job
                  (cond-> (or retry-job initial-author-job)
                    retry-author? (assoc :author-retries author-retries))
                  effective-pre-author-head
                  (if retry-author? retry-pre-author-head pre-author-head)
                  _discovery-close
                  (when (and (= :discovery
                                (get-in construction [:outer-enactment :mode]))
                             (= :on (:wm/discovery-enactment opts)))
                    (throw-if-cancelled! author-job :author-wait)
                    (when-not (= "done" (:state author-job))
                      (throw (ex-info "Discovery author job did not complete"
                                      {:outcome :incomplete
                                       :failure-kind :discovery-author-not-done
                                       :failure-stage :author-wait
                                       :author-job author-job})))
                    (let [receipt
                          (run-discovery-review!
                           opts @phase-context dispatched-turns
                           (assoc prompt-opts :author author :reviewer reviewer)
                           reviewer target construction author-repo
                           effective-pre-author-head author-job)]
                      (throw (ex-info "Discovery close contract is not available"
                                      {:outcome :incomplete
                                       :failure-kind :discovery-close-unavailable
                                       :failure-stage :discovery-close
                                       :target target
                                       :author-job author-job
                                       :discovery-receipt receipt}))))
                  author-job
                  (->> (retain-artifact-declaration author-job repository-plan)
                       (preflight-artifact-declaration
                        opts repository-plan
                        (:observed-at-ms effective-pre-author-head)))
                  author-correction-state
                  (author-response-correction-loop
                   opts @phase-context author dispatched-turns target author-repo
                   effective-pre-author-head repository-plan construction
                   (if retry-author? retry-response author-response)
                   (if retry-author? retry-author-prompt-text author-prompt-text)
                   author-job)
                  author-job (:author-job author-correction-state)
                  guardrail-continuation-state
                  (guardrail-continuation-round
                   opts @phase-context author dispatched-turns target author-repo
                   author-job)
                  author-job (:author-job guardrail-continuation-state)
                  ;; UNMEASURED-CLAIM-NO-WAY-OUT: an already-satisfied claim
                  ;; refused as mission-text-unmeasured gets one correction
                  ;; round here, before the claim review, so a DONE reply
                  ;; continues through the unchanged author gates below and
                  ;; the normal measurement applies to the new commit.
                  unmeasured-claim-correction-state
                  (unmeasured-claim-correction-state
                   opts @phase-context prompt-opts target mission mission-baseline
                   (get-in @d-task-dispatch [:dispatch])
                   dispatched-turns author-job author-repo)
                  author-job (or (:author-job unmeasured-claim-correction-state)
                                 author-job)
                  author-job (retain-artifact-declaration author-job repository-plan)]
              (throw-if-cancelled! author-job :author-wait)
              (when-not (= "done" (:state author-job))
                (throw (ex-info "Author job did not complete"
                                (cond-> {:outcome :build-failed
                                         :author-job author-job}
                                  (seq author-retries)
                                  (assoc :author-retries author-retries)))))
              (when-let [classification
                         (let [correction-repo (get-in author-job [:author-response-corrections 0 :binding :repository])]
                           (author-refusal-classification author-job
                             (or correction-repo (get-in author-job [:artifact-binding :repo]) author-repo)
                             nil (some? correction-repo)))]
                (when (= :already-satisfied (:outcome classification))
                  (let [reviewed (review-already-satisfied-claim!
                                   opts @phase-context (assoc prompt-opts :reviewer reviewer)
                                   target mission construction author-job classification
                                   #(swap! dispatched-turns inc)
                                   {:mission-baseline mission-baseline
                                    :dispatch (get-in @d-task-dispatch [:dispatch])})]
                    ;; The existing close handler retains the reviewed artifact and job.
                    (throw (ex-info "Existing-artifact claim independently reviewed" reviewed)))))
              (throw-if-author-refused!
               author-job target :author-wait mission
               (or (:morning-brief-root opts) brief/default-root))
              (let [bound-author? (or fresh-author? (some? deferred-author-context))
                    declaration (:artifact-declaration author-job)
                    _ (when (and (some? (:status declaration))
                                 (not (contains? #{:present :absent} (:status declaration)))
                                 bound-author?)
                        (throw (ex-info "Author artifact declaration is defective"
                                        {:outcome :build-failed
                                         :failure-kind :author-response-defect
                                         :failure-stage :author-wait
                                         :author-response-defect
                                         {:kind (keyword "artifact-declaration"
                                                         (name (:status declaration)))
                                          :declaration declaration}
                                         :author-job author-job})))
                    retained-artifact-binding
                    (let [binding (:artifact-binding author-job)]
                      (when (and deferred-review-job
                                 (= (:artifact-ref author-job)
                                    (:repo-observed-artifact-ref author-job)
                                    (:commit binding))
                                 (true? (:corroborates? binding)))
                        binding))
                    artifact-binding-set
                    (or (:artifact-binding-set author-job)
                        (when (and bound-author? (= :present (:status declaration)))
                          (task-execution/fresh-artifact-binding-set
                           opts repository-plan (:observed-at-ms effective-pre-author-head)
                           author-job declaration)))
                    primary-repo
                    (when artifact-binding-set
                      (primary-artifact-repository
                       (get-in @d-task-dispatch
                               [:dispatch :occurrence :action/value
                                :observation-locators])
                       repository-plan))
                    artifact-binding
                    (if artifact-binding-set
                      (task-execution/select-primary-artifact-binding
                       artifact-binding-set primary-repo)
                      (if bound-author?
                        (fresh-artifact-binding opts author-repo
                                                effective-pre-author-head
                                                author-job)
                        retained-artifact-binding))
                    observed-commit (:commit artifact-binding)
                    text-commit (:artifact-ref author-job)
                    _ (when-let [failure (unvalidated-artifact-failure
                                          bound-author? text-commit observed-commit)]
                        (throw
                         (ex-info (:message failure)
                                  (cond-> {:outcome :build-failed
                                           :failure-kind (:failure-kind failure)
                                           :failure-stage :author-wait
                                           :target target
                                           :author-job author-job
                                           :artifact-binding artifact-binding}
                                    (:artifact-ref failure)
                                    (assoc :artifact-ref (:artifact-ref failure))))))
                    commit (if artifact-binding observed-commit text-commit)
                    author-job (cond-> author-job
                                 artifact-binding-set
                                 (assoc :artifact-binding-set artifact-binding-set)
                                 bound-author?
                                 (assoc :repo-observed-artifact-ref commit
                                        :artifact-binding artifact-binding))
                    build (run-phase! opts @phase-context :build-resolution
                                      #(when commit
                                         (resolve-target-build opts
                                                               (or (:repo artifact-binding)
                                                                   author-repo)
                                                               commit))
                                      nil
                                      #(build-resolution-terminal-condition
                                        artifact-binding %))
                    repo (:repo build)
                    files (:files build)]
                (when (and artifact-binding repo
                           (not= repo (:repo artifact-binding)))
                  (throw
                   (ex-info "Observed author artifact resolved outside the target repository"
                            {:outcome :build-failed
                             :failure-kind :artifact-binding-mismatch
                             :failure-stage :build-resolution
                             :target target :commit commit
                             :author-job author-job
                             :artifact-binding artifact-binding
                             :resolved-repository repo})))
                (when-not (and commit repo (vector? files))
                  (throw (ex-info "Author completed without a verifiable commit"
                                  {:outcome :build-failed
                                   :author-verdict (:verdict (author-verdict author-job))
                                   :author-job author-job})))
                (reset! measurement-artifact {:repository repo :commit commit :paths files})
                (let [{:keys [commit repo files author-job artifact-binding
                              build-retries]}
                      (build-cure-loop opts @phase-context author dispatched-turns
                                       target commit repo files author-job
                                       bound-author? artifact-binding)
                    want-report-errors
                    (author-want-report-errors
                     (get-in construction [:selected-action])
                     (job-text author-job))
                    _ (when (seq want-report-errors)
                        (throw
                         (ex-info "Author response does not cover the selected want census"
                                  {:outcome :build-failed
                                   :failure-kind :author-want-report-invalid
                                   :failure-stage :author-wait
                                   :target target
                                   :errors want-report-errors
                                   :author-job author-job})))
                    diagnostic-use-receipt
                    (diagnostic-use-rows/bind-artifacts
                     (diagnostic-use-rows/receipt
                      (diagnostic-use-rows/occurrence-ids construction)
                      (job-text author-job))
                     repo commit)
                    artifact-snapshot
                      (when bound-author?
                        {:artifact-binding/fresh-author? true
                         :artifact-binding/repo (:repo artifact-binding)
                         :artifact-binding/reviewer-commit commit
                         :artifact-binding/pre-dispatch-head
                         (:pre-dispatch-head artifact-binding)
                         :artifact-binding/author-window-start-ms
                         (:author-window-start-ms artifact-binding)
                         :artifact-binding/author-window-end-ms
                         (:author-window-end-ms artifact-binding)
                         :artifact-binding/failed-commits
                         (vec (keep :failed-commit stop-lines))})
                      _ (reset! measurement-artifact {:repository repo :commit commit :paths files})
                      reviewer-prompt-text
                      (reviewer-prompt (assoc prompt-opts :reviewer reviewer)
                                       target construction repo commit
                                       author-job stop-lines)
                      review-response
                      (run-phase!
                       opts (cond-> @phase-context
                              artifact-snapshot
                              (assoc :tripwire/snapshot artifact-snapshot))
                       :reviewer-dispatch
                       #(if deferred-review-job
                          {:job-id (:job-id deferred-review-job)
                           :state "done" :deferred-completion? true
                           :completes-attempt (:attempt-id stop-line)}
                          (charge-dispatched-turn! opts dispatched-turns reviewer
                           "wm-full-loop" target
                           reviewer-prompt-text)))
                      initial-review-job
                      (if deferred-review-job
                        deferred-review-job
                        (try
                          (run-phase! opts @phase-context :reviewer-wait
                                      #((or (:poll-fn opts) poll-job!) opts
                                        (:job-id review-response))
                                      nil
                                      reviewer-wait-terminal-condition)
                          (catch Throwable e
                            (throw
                             (ex-info (.getMessage e)
                                      (merge (ex-data e)
                                             {:failure-stage :reviewer-wait
                                              :review-job-id
                                              (:job-id review-response)
                                              :author-job author-job
                                              :commit commit
                                              :repository repo
                                              :files files})
                                      e)))))
                      retry-review? (and (not deferred-review-job)
                                         (author-infrastructure-failure?
                                          initial-review-job))
                      retry-review-response
                      (when retry-review?
                        (run-phase!
                         opts @phase-context :reviewer-retry-dispatch
                         #(charge-dispatched-turn! opts dispatched-turns reviewer
                            "wm-full-loop" target reviewer-prompt-text)))
                      initial-effective-review-job
                      (bind-dispatched-prompt
                       (if retry-review?
                         (run-phase! opts @phase-context :reviewer-retry-wait
                                     #((or (:poll-fn opts) poll-job!) opts
                                       (:job-id retry-review-response))
                                     nil
                                     #(handoff-wait-terminal-condition
                                       :reviewer-retry-wait %))
                         initial-review-job)
                       reviewer-prompt-text)
                      _ (throw-if-cancelled! initial-effective-review-job
                                             :reviewer-wait)
                      initial-review-gate
                      (review-execution-gate files initial-effective-review-job)
                      review-correction-state
                      (review-evidence-correction-loop
                       opts @phase-context reviewer author dispatched-turns
                       target repo commit files artifact-binding
                       initial-effective-review-job initial-review-gate)
                      review-job (:review-job review-correction-state)
                      review-gate (:review-gate review-correction-state)
                      review-evidence-corrections
                      (:review-evidence-corrections review-correction-state)
                      initial-commit commit
                      revision-state
                      (run-revision-round
                       prompt-opts @phase-context author reviewer dispatched-turns
                       target (assoc construction :mission-entry mission)
                       repo commit files author-job
                       artifact-binding review-job review-gate stop-lines)
                      commit (:commit revision-state)
                      repo (:repo revision-state)
                      files (:files revision-state)
                      author-job (:author-job revision-state)
                      artifact-binding (:artifact-binding revision-state)
                      review-job (:review-job revision-state)
                      review-gate (:review-gate revision-state)
                      reviews (:reviews revision-state)
                      revision (:revision revision-state)
                      reviewer-falsifier-input-fn
                      (fn [repo commit construction artifact-binding review-gate]
                        (let [measurements
                            (d-task/artifact-tokens
                             (get-in @d-task-dispatch [:dispatch]) repo commit)
                            comparison
                            (token-outcome/compare-outcomes
                             (get-in @checkpoints
                                     [:selection :judgment :token-outcome-prediction])
                             measurements commit)
                            mission-comparison
                            (when mission-applicable?
                              (let [dispatch (get-in @d-task-dispatch [:dispatch])]
                                (mission-observation/project
                                 {:baseline mission-baseline
                                  :dispatch dispatch
                                  :repository repo :after-revision commit
                                  :after-rows
                                  (mission-observation/capture-after
                                   {:dispatch dispatch :repository repo
                                    :revision commit})})))
                            outcomes
                            (selected-want-outcome/receipt
                             (cond->
                              {:selected-action
                               (terminal-measurement-action
                                mission-applicable? @d-task-dispatch construction)
                               :token-comparison comparison}
                               mission-applicable?
                               (assoc :mission-observation mission-comparison)))]
                        {:target target :commit commit
                         :mission-observation mission-comparison
                         :work-evidence
                         (if (and (= :repair-machine-failure
                                     (get-in construction [:selected-action :type]))
                                  (not mission-applicable?))
                           {:kind :repair-machine-failure
                            :selected-action (get-in construction [:selected-action])
                            :durable-finding stop-line
                            :repair-contract (:repair-contract construction)}
                           {:kind :ordinary-cascade})
                         :mission-standing
                         (missions/mission-standing-observation
                          (cond-> (reviewed-mission-entry mission repo commit)
                            (str/starts-with? target "M-") (assoc :kind :mission)))
                         :selected-want-outcomes outcomes
                         :disposition nil
                         :artifact-binding artifact-binding
                         :review-gate review-gate}))
                      reviewer-falsifier-input
                      (reviewer-falsifier-input-fn
                       repo commit construction artifact-binding review-gate)
                      reviewer-falsifier-receipt
                      (reviewer-falsifier/receipt reviewer-falsifier-input)
                      reviewer-falsifier-verification
                      (reviewer-falsifier/verify reviewer-falsifier-receipt
                                                 reviewer-falsifier-input)
                      initial-reviewer-falsifier-receipt reviewer-falsifier-receipt
                      initial-reviewer-falsifier-verification
                      reviewer-falsifier-verification
                      falsifier-revision?
                      (and (:passed? review-gate)
                           (genuine-reviewer-falsification?
                            reviewer-falsifier-verification)
                           (pos? (long (or (:revision-rounds prompt-opts) 0))))
                      falsifier-revision-state
                      (when falsifier-revision?
                        (let [falsifier-review-job
                              (reviewer-falsifier-review-job
                               reviewer-falsifier-verification)]
                          (run-revision-round
                           prompt-opts @phase-context author reviewer dispatched-turns
                           target (assoc construction :mission-entry mission)
                           repo commit files author-job artifact-binding
                           falsifier-review-job review-gate stop-lines)))
                      commit (or (:commit falsifier-revision-state) commit)
                      repo (or (:repo falsifier-revision-state) repo)
                      files (or (:files falsifier-revision-state) files)
                      author-job (or (:author-job falsifier-revision-state) author-job)
                      artifact-binding
                      (or (:artifact-binding falsifier-revision-state) artifact-binding)
                      review-job (or (:review-job falsifier-revision-state) review-job)
                      review-gate (or (:review-gate falsifier-revision-state) review-gate)
                      reviews (or (:reviews falsifier-revision-state) reviews)
                      revision (or (:revision falsifier-revision-state) revision)
                      reviewer-falsifier-input
                      (if falsifier-revision-state
                        (reviewer-falsifier-input-fn
                         repo commit construction artifact-binding review-gate)
                        reviewer-falsifier-input)
                      reviewer-falsifier-receipt
                      (if falsifier-revision-state
                        (reviewer-falsifier/receipt reviewer-falsifier-input)
                        reviewer-falsifier-receipt)
                      reviewer-falsifier-verification
                      (if falsifier-revision-state
                        (reviewer-falsifier/verify reviewer-falsifier-receipt
                                                   reviewer-falsifier-input)
                        reviewer-falsifier-verification)
                      reviewer-falsifier-attempts
                      (cond-> [{:receipt initial-reviewer-falsifier-receipt
                                :verification
                                initial-reviewer-falsifier-verification}]
                        falsifier-revision-state
                        (conj {:receipt reviewer-falsifier-receipt
                               :verification reviewer-falsifier-verification}))
                      preparation-qualification
                      (ticket-readiness/qualify-preparation-run
                       {:selected-action (get-in construction [:selected-action])
                        :repository repo :after-revision commit
                        :mission-observation
                        (:mission-observation reviewer-falsifier-input)
                        :selected-want-outcomes
                        (:selected-want-outcomes reviewer-falsifier-input)
                        :author-job author-job :review-job review-job
                        :review-gate review-gate})
                      preparation-increment?
                      (= :preparation
                         (get-in construction
                                 [:selected-action :ticket-readiness :increment]))
                      approved?
                      (and
                       (reviewer-falsifier/approved?
                        {:review-state (:state review-job)
                         :review-verdict (review-verdict review-job)
                         :review-gate review-gate
                         :falsifier-verification reviewer-falsifier-verification})
                       (or (not preparation-increment?)
                           (= :qualified (:status preparation-qualification))))]
                  (reset! measurement-artifact {:repository repo :commit commit :paths files})
                  ;; PROOF-wm-works ⟨1⟩7 part 2: the attested increment is the
                  ;; wiring of an already-registered test-registry warrant
                  ;; into the build judgment. Emitted only on an approved
                  ;; build — an increment on a failing run would contradict
                  ;; the typed failure — and only when a qualifying warrant
                  ;; exists; otherwise :increment is absent by construction.
                  (let [;; Register first, then look up: the warrant the
                        ;; lookup finds is the one this attempt just earned.
                        ;; Registration runs the criterion's test namespaces
                        ;; through the registry, which sets :warrant? from
                        ;; the run itself; every failure mode is recorded in
                        ;; the build judgment and supplies no evidence.
                        increment-registration
                        ;; Preparation approval establishes only that the
                        ;; bounded contract increment was reviewed.  It is
                        ;; not implementation evidence and must not enter the
                        ;; registry/learning effects below.
                        (when (and approved? (not preparation-increment?))
                          ((or (:warrant-registration-fn opts)
                               increment-attestation/register-warrant-http)
                           opts {:repo repo :author author
                                 :artifact-dir
                                 (str (or attempt-evidence-dir
                                          (io/file (or (:run-record-dir opts)
                                                       default-run-record-dir)
                                                   (str (:run-id opts)) attempt-id))
                                      "/test-registry")}))
                        increment-evidence
                        (when (and approved? (not preparation-increment?)
                                   (true? (:warrant? increment-registration)))
                          ((or (:increment-evidence-fn opts)
                               increment-attestation/increment-evidence)
                           opts {:author author
                                 :since (str (Instant/ofEpochMilli started))}))]
                    (checkpoint! :build
                                 (term (cond->
                                        {:artifacts files
                                         :generated-code files
                                         :commits (if revision
                                                    [initial-commit commit]
                                                    [commit])
                                         ;; At build time these are selected,
                                         ;; not yet proven applied.  The close
                                         ;; feedback receipt is the only
                                         ;; authority for :applications and
                                         ;; positive reinforcement.
                                         :patterns-selected (vec (:shown construction))
                                         :patterns-used []
                                         :pattern-use-status
                                         {:status :pending
                                          :reason :close-verification-not-yet-run}
                                         :inline-improvements []
                                         :build-retries (vec build-retries)
                                         :validation
                                         {:author (:execution author-job)
                                          :reviewer (:execution review-gate)
                                          :review-job (:job-id review-job)
                                          :review-text (job-text review-job)
                                          :approved? approved?
                                          :review-gate review-gate
                                          :review-evidence-corrections
                                          (vec review-evidence-corrections)
                                          :mission-observation
                                          (:mission-observation reviewer-falsifier-input)
                                          :reviewer-falsifier
                                          reviewer-falsifier-receipt
                                          :reviewer-falsifier-verification
                                          reviewer-falsifier-verification
                                          :reviewer-falsifier-attempts
                                          reviewer-falsifier-attempts
                                          :ticket-preparation-qualification
                                          preparation-qualification
                                          :artifact-binding artifact-binding}}
                                         revision
                                         (assoc :revision revision
                                                :reviews reviews)
                                         increment-registration
                                         (assoc :increment-registration
                                                (dissoc increment-registration :record))
                                         increment-evidence
                                         (assoc :increment increment-evidence))
                                       {:kind :git-commit-and-independent-review
                                        :repository repo})))
                  (observe-end!)
                  (when (and approved? (:measured-acquisition? opts)
                             attempt-evidence-dir)
                    (let [discharge-contract
                          (or (get-in construction
                                      [:selected-action :repair-obligation
                                       :discharge-contract])
                              (:discharge-contract stop-line)
                              {:requires []})]
                      (reset! standing-readback-state
                              (some->
                               (ensure-standing-decision!
                       attempt-evidence-dir target reviewer author
                       discharge-contract
                       (or (:repair-resolution-read-fn opts)
                           retained-resolution-record)
                     (fn [prompt]
                       (run-phase!
                        opts @phase-context :standing-completion-dispatch
                        #(charge-dispatched-turn! opts dispatched-turns reviewer
                           "wm-full-loop" target prompt)))
                     (fn [response]
                       (run-phase!
                       opts @phase-context :standing-completion-wait
                        #((or (:poll-fn opts) poll-job!)
                          opts (:job-id response)))))
                               (select-keys [:entity/id :decision :decided-by
                                             :standing/store-annotation])))))
                  (when-not approved?
                    (let [failure-data
                          (cond->
                           {:outcome :build-failed :author-job author-job
                           :artifact-binding artifact-binding
                           :review-job review-job :commit commit
                           :review-evidence-corrections
                           (vec review-evidence-corrections)
                           :target target
                           :reviewer-falsifier reviewer-falsifier-receipt
                           :reviewer-falsifier-verification
                           reviewer-falsifier-verification
                           :reviewer-falsifier-attempts
                           reviewer-falsifier-attempts
                           :selected-entry
                           (select-keys entry
                                        [:action :controller-score :G-efe])}
                            (seq reviews)
                            (assoc :reviews reviews :revision revision)

                            (not (:passed? review-gate))
                            (assoc :failure-kind
                                   :review-execution-evidence-missing
                                   :failure-stage :reviewer-wait
                                   :review-gate review-gate)
                            (and (:passed? review-gate)
                                 (not= :verified
                                       (:status reviewer-falsifier-verification)))
                            (assoc :failure-kind :reviewer-falsifier-failed
                                   :failure-stage :reviewer-wait))
                          deferred-completion-rejection
                          (when (and deferred-review-job
                                     (= :incomplete-recoverable
                                        (:repair/class stop-line)))
                            (let [finding
                                  ((or (:repair-record-fn opts)
                                       repair/record-review-failure!)
                                   ;; The finding id derives from this field.
                                   ;; Local attempt ordinals restart per
                                   ;; cohort; only the authority-qualified id
                                   ;; is unique across the shared findings
                                   ;; store (r6, 2026-09-13: bare
                                   ;; "attempt-002" collided with a July
                                   ;; finding and the review verdict was
                                   ;; mistyped :initialization-failed).
                                   {:attempt-id external-attempt-id
                                    :occurrence
                                    (occurrence-for nil (:job-id review-job)
                                                    (case (review-verdict review-job)
                                                      :request-changes
                                                      :review-request-changes
                                                      :reject :review-rejected))
                                    :observation
                                    (observation-for :deferred-completion-review)
                                    :target target
                                    :commit commit
                                    :selected-entry (:selected-entry failure-data)
                                    :reviewer reviewer
                                    :review-job (:job-id review-job)
                                    :review-verdict (review-verdict review-job)
                                    :review-text (job-text review-job)})]
                              ((or (:repair-supersede-fn opts)
                                   repair/supersede!)
                               stop-line finding :deferred-review-rejected)
                              finding))]
                      (throw (ex-info (cond
                                        (not (:passed? review-gate))
                                        "Independent review lacks execution evidence"
                                        (not= :verified
                                              (:status reviewer-falsifier-verification))
                                        "Reviewer falsifier checks did not pass"
                                        :else "Independent review did not approve")
                                      (cond-> failure-data
                                        deferred-completion-rejection
                                        (assoc :repair-obligation
                                               deferred-completion-rejection))))))
                  (let [witness
                        (run-phase! opts @phase-context :grounding
                                    #((or (:ground-fn opts) ground-commit!)
                                      attempt-id target author reviewer repo commit files
                                      construction review-job
                                      (assoc opts :cohort-id (:cohort/id start-event))))]
                    ;; Discharge runs once, AFTER the immutable execution close.
                    ;; A grounded substrate insertion alone never resolves a
                    ;; finding, and an unrelated memory item is not a successor.
                    (checkpoint! :adjudication
                                 (term {:before (:before witness)
                                        :after (:after witness)
                                        :witness witness
                                        :build-match {:commit commit
                                                      :review-approved? true}
                                        :dial {:moved? (:dial-moved? witness)
                                               :implementation-id
                                               (:implementation-id witness)}}
                                       {:kind :authoritative-substrate-discharge}))
                    (let [grounded? (and (:resolved? witness)
                                         (:dial-moved? witness))
                          feature-card
                          (when grounded?
                            (grounded-feature-card repo files mission entry
                                                   author-job review-job))]
                      (close! (if grounded?
                                :grounded-change
                                :grounded-no-change)
                              (cond->
                               {:target target :commit commit :witness witness
                                :author-job author-job :review-job review-job
                                :author-want-report
                                (parse-author-want-report (job-text author-job))
                                :diagnostic/occurrence-use diagnostic-use-receipt
                                :diagnostic/implementation-input
                                (implementation-input/receipt
                                 {:author-job-id (:job-id author-job)
                                  :author-prompt author-prompt-text
                                  :construction construction
                                  :occurrence-ids
                                  (diagnostic-use-rows/occurrence-ids construction)
                                  :review-job-id (:job-id review-job)
                                  :reviewer-prompt reviewer-prompt-text
                                  :repo repo :commit commit :files files})
                                :want-blockers (author-want-blockers author-job)
                                :artifact-binding artifact-binding
                                :build-retries (vec build-retries)}
                                @standing-readback-state
                                (assoc :standing-readback
                                       @standing-readback-state)
                                (seq historical-validation-lines)
                                (assoc :historical-validation-deferred
                                       (mapv #(select-keys
                                              % [:repair/id :repair/status
                                                 :repair/verification])
                                             historical-validation-lines))
                                (seq reviews)
                                (assoc :reviews reviews :revision revision)

                                feature-card
                                (assoc :feature-card feature-card))))))))))))
      (catch Throwable e
        (observe-end!)
        (if @closing?
          ;; Cohort-53 attempt-001 is retained as the historical counterexample:
          ;; a typed evidence refusal escaped this branch and orphaned the attempt
          ;; after adjudication.  Closing is now a last-resort durable boundary.
          (let [failure-data (if (instance? clojure.lang.ExceptionInfo e)
                               (ex-data e) {})
                cause-chain (exception-cause-chain e)
                retained-close-failure
                (when-let [close-data @pending-close-data]
                  (when (:failure-kind close-data)
                    (select-keys close-data [:failure-kind :failure-stage
                                             :phase :kind :refused :reason])))
                original-failure (or retained-close-failure
                                     (original-typed-failure e))
                refusal-kind (or (:interpretation-evidence/refusal failure-data)
                                 (:limb-evidence/refusal failure-data)
                                 (:evidence-manifest/refusal failure-data)
                                 (:close-retention/refusal failure-data)
                                 (:failure-kind failure-data)
                                 :close-exception)
                exception-class (.getName (class e))
                finding ((or (:repair-system-record-fn opts)
                             repair/record-system-failure!)
                         {:attempt-id external-attempt-id
                          :occurrence
                          (occurrence-for (:repair/occurrence failure-data)
                                          external-attempt-id refusal-kind)
                          :observation (observation-for :outer-close-fallback)
                          :repair-class :machine-failure
                          :machine-repo (:repo code-state)
                          :target (get-in @checkpoints
                                          [:selection :judgment :selected-mission])
                          :failure-stage :close
                          :outcome :build-failed
                          :failure-kind refusal-kind
                          :error (.getMessage e)
                          :failure-data failure-data
                          :opened-at (get-in time-cell
                                             [:judgment :machine-state :started-at])
                          :discharge-contract
                          (discharge-contract :machine-failure)})
                sorry-data {:outcome :build-failed
                            :grounded? false
                            :artifact-only? false
                            :failure-kind refusal-kind
                            :failure-stage :close
                            :error (.getMessage e)
                            :exception-class exception-class
                            :refusal-data failure-data
                            :cause-chain cause-chain
                            :original-failure
                            (or original-failure
                                {:failure-kind refusal-kind
                                 :failure-stage :close})
                            :repair-obligation finding
                            :duration-ms (- (System/currentTimeMillis) started)
                            :resource-use {:agent-turns @dispatched-turns}
                            :sorry {:kind refusal-kind
                                    :refusal-data failure-data}}
                closed (term (assoc sorry-data :job-texts @job-text-records)
                             {:kind :full-loop-close-failure
                              :attempt-id attempt-id})
                closed-event (when cohort?
                               (if cohort-source
                                 (cohort/close-attempt!
                                  cohort-source (:data-root execution-cohort)
                                  attempt-id closed)
                                 (cohort/close-attempt! attempt-id closed)))]
            {:attempt-id attempt-id
             :opportunity-id opportunity-id
             :outcome :build-failed
             :checkpoints @checkpoints
             :data sorry-data
             :closed-event closed-event})
          (if (::held-open-cascade-resume (ex-data e))
            ;; Injury 94091: the cascade-resume handler returned a typed
            ;; :error.  This is a held, repairable, resumable phase of the
            ;; selected cascade, not a system failure and not the tick's
            ;; abstention: an open, incomplete-recoverable stop line is recorded,
            ;; the attempt is not closed, and the selection checkpoint -- carrying
            ;; the typed condition on its sorry cell -- survives to the run
            ;; record for the next resume.
            (let [failure-data (ex-data e)
                  finding (record-held-resume-stop-line!
                           opts
                           {:attempt-id external-attempt-id
                            :observation (observation-for :held-open-cascade-resume)
                            :repair-class :incomplete-recoverable
                            :machine-repo (:repo code-state)
                            :target (get-in @checkpoints
                                            [:selection :judgment :selected-mission])
                            :failure-stage :cascade-resume
                            :outcome :incomplete
                            :failure-kind (or (:failure-kind failure-data)
                                              :open-cascade-resume-held)
                            :error (.getMessage e)
                            :failure-data failure-data
                            :opened-at (get-in time-cell
                                               [:judgment :machine-state :started-at])
                            :backtrace {:phase-events @phase-events
                                        :checkpoints @checkpoints
                                        :code-state (get-in time-cell
                                                            [:judgment :code-state])}
                            :discharge-contract
                            (discharge-contract :incomplete-recoverable)}
                           #(emit-phase!
                             opts @phase-context
                             {:phase :opportunity :transition :end
                              :outcome :incomplete
                              :duration-ms (- (System/currentTimeMillis) started)
                              :held-phase (:held-phase failure-data)}))]
              {:attempt-id attempt-id
               :opportunity-id opportunity-id
               :outcome :incomplete
               :checkpoints @checkpoints
               :data (held-resume-data failure-data (.getMessage e) finding)})
            (if (identical? historical-verification-completion-token
                          (:historical-verification-completion-token (ex-data e)))
            (let [completion (ex-data e)]
              (close! :historical-verification-awaiting-validation
                      {:target (get-in @checkpoints [:selection :judgment
                                                     :selected-mission])
                       :repair-obligation (:repair-obligation completion)
                       :verification-attempt (:verification-attempt completion)}))
            (let [failure (ex-data e)
                review-job (:review-job failure)
                verdict (some-> review-job review-verdict)
                review-recording
                (when (and (not (:reviewed-claim-refused? failure))
                           (nil? (:repair-obligation failure))
                           (:commit failure)
                           (#{:request-changes :reject} verdict)
                           (not (:reviewer-falsifier/synthetic? review-job)))
                  (try
                    {:finding
                     ((or (:repair-record-fn opts)
                          repair/record-review-failure!)
                      ;; Authority-qualified for the same reason as the
                      ;; deferred-completion-rejection site above: bare ordinals
                      ;; collide across cohorts in the shared store.
                      {:attempt-id external-attempt-id
                       :occurrence
                       (occurrence-for (:repair/occurrence failure)
                                       (:job-id review-job)
                                       (case verdict
                                         :request-changes
                                         :review-request-changes
                                         :reject :review-rejected))
                       :observation (observation-for :review-failure)
                       :target (:target failure)
                       :commit (:commit failure)
                       :selected-entry (:selected-entry failure)
                       :reviewer @reviewer-of-record
                       :review-job (:job-id review-job)
                       :review-verdict verdict
                       :review-text (job-text review-job)})}
                    (catch Exception recording-error
                      {:failure
                       {:message (.getMessage recording-error)
                        :class (.getName (class recording-error))
                        :data (ex-data recording-error)}})))
                review-finding (:finding review-recording)
                finding (or review-finding (:repair-obligation failure))
                ;; A failure the debugger already discharged by a recorded
                ;; abort must not demand a second operator decision at close
                ;; (held run 2026-11-06-73839343, repair
                ;; wm-click-loop-repair-b310a7df); see discharge-proof.
                proof (discharge-proof e)]
              (close! (outcome-from e)
                      (cond-> (cond->
                       {:target (or (:target failure)
                                    (some-> @checkpoints :selection :judgment
                                            :selected-mission))
                        :commit (or (:commit failure)
                                    (get-in failure [:grounded-commit :sha]))
                        :grounded-commit (:grounded-commit failure)
                        :artifact-binding (:artifact-binding failure)
                        :witness (:witness failure)
                        :author-job (:author-job failure)
                        :review-job review-job
                        :reviewed-claim-refused? (:reviewed-claim-refused? failure)
                        :discovery-receipt (:discovery-receipt failure)
                        :refusal-reason (:refusal-reason failure)
                        :repair-obligation finding
                        :repair/occurrence
                        (or (:repair/occurrence failure)
                            (:repair/occurrence finding))
                        :failure-kind (failure-kind-from e)
                        :judge-refusal (:judge-refusal failure)
                        :feature-card-invalid-reason
                        (:feature-card-invalid-reason failure)
                        :feature-card-source (:feature-card-source failure)
                        :failure-detail (:failure-detail failure)
                        :failure-stage (or (:failure-stage failure)
                                           (last-error-phase @phase-events))
                        :error (.getMessage e)
                        :error-class (.getName (class e))
                        :error-data failure
                        :cause (close-cause e)
                        :build-retries (when (seq (:build-retries failure))
                                         (:build-retries failure))}
                        (:failure review-recording)
                        (assoc :review-finding-recording-failure
                               (:failure review-recording))
                        (seq (:reviews failure))
                        (assoc :reviews (:reviews failure)
                               :revision (:revision failure)))
                       proof (merge proof)))))))))))

(defn run-opportunity!
  "Run one opportunity and ensure initialization failures also become durable
  stop-line findings. Failures after cohort start are closed by the core state
  machine; this outer boundary covers phase-log and cohort-start failures that
  necessarily occur before an ordinary attempt can own them.

  When the cohort stopping rule is reached (all target attempts consumed),
  the exception is NOT a machine failure — it signals normal cohort
  completion. Returning :cohort-complete avoids spurious repair obligations
  that would otherwise fire every time the scheduler probes a finished cohort."
  [raw-opts]
  ;; a missing :run-id gets a DATED id, so the receipt it writes matches the
  ;; pattern every receipt reader in this repo requires
  (let [run-id (or (:run-id raw-opts)
                   (str (subs (str (Instant/now)) 0 10) "-" (UUID/randomUUID)))
        click-id (:click-id raw-opts)
        click-context (when (and (string? click-id) (not (str/blank? click-id)))
                        {:click-id click-id :run-id run-id})]
    (binding [write-stamp/*click-context* click-context]
      (let [started-at (str (Instant/now))
        ;; Requirements Q6: the previous started run in this run-record
        ;; stream, read before this run's own start is appended and before
        ;; anything is selected
        q6-predecessor (previous-run/start!
                        (or (:run-record-dir raw-opts) default-run-record-dir)
                        run-id started-at)
        nano-time (or (:nano-time-fn raw-opts) #(System/nanoTime))
        phase-events (atom [])
        selected-target-reading-state (atom {:status :not-started})
        chronology-start (registered-telemetry/chronology-start raw-opts)
        raw-opts (assoc raw-opts :participants/state (atom nil)
                                :selected-target-reading/state selected-target-reading-state
                                :declaration-reads/state (atom nil)
                                :habit-reads/state (atom [])
                                :job-liveness/state (atom [])
                                ;; Reuse a ledger minted before outer selection,
                                ;; whose reader job belongs to this click.
                                :registered-run/job-ledger
                                (or (:registered-run/job-ledger raw-opts)
                                    (atom {:order [] :jobs {}}))
                                :want-entry-thetas/state (atom nil)
                                :preference-refresh/state (atom nil)
                                :outer-repeat-comparison/state (atom nil)
                                :effective-run-comparison/state (atom nil)
                                :phase-events/state phase-events
                                :selection-timing/state
                                (or (:selection-timing/state raw-opts)
                                    (selection-timing/new-state))
                                :debugger-dwell/state (debugger/new-dwell-ledger run-id)
                                :run-timing/start-nanos (nano-time)
                                :q6/predecessor q6-predecessor
                                :registered-run/chronology-start chronology-start)
        _ (ensure-dispatch-seat! (config raw-opts))
        source-check (atom nil)
        publication (atom nil)
        effective-opts (atom raw-opts)
        result
        (try
      ;; BEFORE the attempt: a stale runner must not consume it, and the
      ;; identity it records must be the identity that judged the run.  The
      ;; phase emission itself belongs inside this initialization boundary:
      ;; a broken phase sink is an initialization failure, while the two
      ;; source-integrity refusals are rethrown unchanged below.
      (let [checked-source (check-runner-source-phase! (assoc raw-opts :run-id run-id))
            ;; A2-ENVELOPE-RECEIPT-ABSENT: the serving envelope is captured at
            ;; run start, BEFORE author dispatch (run-opportunity-core! below),
            ;; and retained on the record by persist-run-record!. Capture never
            ;; throws; unobservable components are declared unknown.
            serving-envelope ((or (:serving-envelope-fn raw-opts)
                                  (fn [o] (serving-envelope/capture o (config o))))
                              (assoc raw-opts :run-id run-id))
            initialized-opts (assoc raw-opts :serving-envelope serving-envelope)
            caught-up (discharge-receipt/catch-up!
                       (or (:repair-root initialized-opts) repair/default-root)
                       (or (:discharge-receipt-repo initialized-opts)
                           "/home/joe/code/futon2"))]
        (reset! source-check checked-source)
        (reset! publication caught-up)
        (reset! effective-opts initialized-opts)
        (binding [cascade-sources/*read-occurrences* (:declaration-reads/state initialized-opts)
                  input-receipts/*habit-reads* (:habit-reads/state initialized-opts)
                  previous-run/*predecessor* q6-predecessor]
          (run-opportunity-core! (assoc initialized-opts :run-id run-id
                                        :loaded-code-identity checked-source))))
    (catch Throwable e
      (when (contains? #{:stale-runner-source
                         :stale-outer-selection-composition}
                       (:failure-kind (ex-data e)))
        (throw e))
      (when (or (= :delivery-qa-gate-failed
                   (:failure-kind (ex-data e)))
                (:evidence-manifest/refusal (ex-data e))
                (:limb-evidence/refusal (ex-data e)))
        (throw e))
      ;; Cohort stopping rule is normal completion, not a machine failure.
      ;; Repair-initialization was caused by this being treated as an
      ;; initialization-failed; it must return cleanly instead.
      ;; Recognition is typed only: the {:cohort/error :stopping-rule-reached}
      ;; marker is sought along the whole cause chain, so a wrapper that
      ;; buries the ex-data is still recognized — but message text is never
      ;; consulted, because substring matching would classify unrelated
      ;; failures that merely mention the phrase as normal completion.
      (let [edata (ex-data e)
            stopping-rule-data
            (loop [t ^Throwable e depth 0]
              (when (and t (< depth 16))
                (let [d (ex-data t)]
                  (if (= :stopping-rule-reached (:cohort/error d))
                    d
                    (recur (.getCause t) (inc depth))))))]
        (if stopping-rule-data
          {:attempt-id (str "cohort-complete-" (UUID/randomUUID))
           :outcome :cohort-complete
           :checkpoints {}
           :data {:cohort/error :stopping-rule-reached
                  :target (:target stopping-rule-data)
                  :attempted (:attempted stopping-rule-data)}}
          (let [trigger (or (:trigger raw-opts) :duree-click-on-demand)
                error (if (str/blank? (str (.getMessage e)))
                        "Full-loop initialization failed"
                        (.getMessage e))
                ;; This boundary used to hardcode :machine-failure /
                ;; :initialization-failed for EVERY throwable, while capturing
                ;; :error-class into the backtrace and then ignoring it. A
                ;; transport timeout landing here — the same condition that
                ;; killed attempt-057 and attempt-058 at :selection, arriving
                ;; slightly earlier, before an attempt can own it — was
                ;; therefore charged to the machine, demanding a repair commit
                ;; and an independent review for a network fault.
                ;; Precedence is identical to failure-kind-from, deliberately:
                ;; explicit ex-data typing at ANY depth wins, transport typing
                ;; only fills the gap, and anything unrecognised falls to
                ;; :initialization-failed and keeps the machine-failure
                ;; contract. Consulting transport FIRST (as this did before)
                ;; was a fail-open: an ex-info{:failure-kind :build-failed}
                ;; wrapping any transport cause had that cause found by the
                ;; chain walk and was downgraded to :environmental-hold, so a
                ;; real typed machine failure escaped its own contract.
                failure-kind (or (explicit-failure-kind e)
                                 (transport-failure-kind e)
                                 :initialization-failed)
                occurrence (repair-occurrence
                            (:repair/occurrence edata)
                            (str "wm-runner::" run-id)
                            (str (or (:job-id edata)
                                     (:trip/id edata)
                                     (:tripwire/report-id edata)
                                     run-id))
                            failure-kind started-at)
                attempt-id (str "initialization-"
                                (subs (:occurrence/id occurrence) 4 16))
                repair-class (repair-class-for failure-kind)
                finding
                ((or (:repair-system-record-fn raw-opts)
                     repair/record-system-failure!)
                 {:attempt-id attempt-id
                  :occurrence occurrence
                  :observation
                  {:observation/id (str "initialization-catch::" started-at)
                   :observed-at started-at
                   :source (str "wm-runner::" run-id)}
                  :repair-class repair-class
                  :failure-stage :initialization
                  :outcome :incomplete
                  :failure-kind failure-kind
                  :error error
                  :failure-data edata
                  :backtrace {:error-class (.getName (class e))}
                  :discharge-contract (discharge-contract repair-class)})
                brief-ref
                ((or (:queue-fn raw-opts) brief/queue-item!)
                 {:attempt-id attempt-id
                  :trigger trigger
                  :batch-id (:batch-id raw-opts)
                  :outcome :incomplete
                  :author (or (:author raw-opts) {:absent :no-cast-given})
                  :reviewer (or (:reviewer raw-opts) {:absent :no-cast-given})
                  :achievement {:tier :none
                                :summary "No achievement; initialization stopped the line"}
                  :failure {:kind failure-kind
                            :stage :initialization
                            :error error
                            :repair-id (:repair/id finding)
                            :discharge-contract (:discharge-contract finding)}})]
            {:attempt-id attempt-id
             :outcome :incomplete
             :checkpoints {}
             :morning-brief-ref brief-ref
             :data {:repair-obligation finding
                    :repair/occurrence occurrence
                    :failure-kind failure-kind
                    :failure-stage :initialization
                    :error error
                    :error-data edata}}))))
      (finally
        (post-wm-status! (config raw-opts)
                         {:source "wm-full-loop" :status "idle"})))
        final-result (cond-> (assoc result :runner/source @source-check
                                      :repair/publication @publication)
                       (not (:trace-publication result))
                       (assoc :trace-publication
                              {:status :absent
                               :reason :selection-judgement-not-observed}))
        persisted (persist-run-record! @effective-opts run-id started-at final-result)
        nonacting-checkpoint
        (when (and (= :trial-stopped (:outcome final-result))
                   (not= :present (:run-record-status persisted)))
          (close-nonacting-trial!
           (or (:run-record-dir raw-opts) default-run-record-dir)
           run-id started-at q6-predecessor))
        terminal-publication
        (when (= :present (:run-record-status persisted))
          (let [context {:opportunity-id (:click-id raw-opts)
                         :attempt-id (:attempt-id final-result)}
                record-path (:run-record persisted)]
            (terminal-publication/publish!
             record-path run-id
             [{:sink :meta-injury-deposit
               :reason :retained-injury-machinery-retracted}
              {:sink :meta-terminal-injury-ingest
               :reason :retained-injury-machinery-retracted}
              (if-let [manifest-path (:outer-learning-manifest-path raw-opts)]
                {:sink :outer-learning-publication
                 :thunk (fn []
                          (run-phase!
                           raw-opts context :outer-learning-publication
                           (fn [] (outer-learning-manifest/record! manifest-path record-path))
                           (fn [value]
                             (select-keys value [:status :manifest-path :manifest-sha256]))))}
                {:sink :outer-learning-publication
                 :reason :outer-learning-manifest-not-configured})])))
        injury-deposit (terminal-publication/sink-result terminal-publication
                                                         :meta-injury-deposit)
        authoritative-injury-ingest (terminal-publication/sink-result terminal-publication
                                                                      :meta-terminal-injury-ingest)
        learning-publication (terminal-publication/sink-result terminal-publication
                                                               :outer-learning-publication)]
    ;; The SAME identity annotates the result persist-run-record! sees; the
    ;; tick record therefore carries :runner/source (round-2 review: the
    ;; durable record never included it).
    (cond-> (merge final-result {:run/id run-id} persisted)
      nonacting-checkpoint
      (assoc :nonacting-trial-checkpoint nonacting-checkpoint)
      terminal-publication
      (assoc :terminal-publication terminal-publication)
      injury-deposit
      (assoc :meta-injury-deposit injury-deposit)
      authoritative-injury-ingest
      (assoc :meta-terminal-injury-ingest authoritative-injury-ingest)
      learning-publication
      (assoc :outer-learning-publication learning-publication))))))
