(ns futon2.aif.full-loop-runtime
  "Production composition root for the full-loop runner."
  (:require [futon2.data-paths :as data-paths]
            [cheshire.core :as json]
            [futon2.aif.wm.cascade-patch-delivery :as patch-delivery]
            [futon2.aif.wm.delivery-failure-evidence :as delivery-evidence]
            [futon2.aif.wm.cascade-capability-dispatch :as capability-dispatch]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.set :as set]
            [clojure.string :as str]
            [futon2.aif.cascade-feedback :as cascade-feedback]
            [futon2.aif.cascade-sources :as cascade-sources]
            [futon2.aif.area-focus :as area-focus]
            [futon2.aif.operator-focus :as operator-focus]
            [futon2.aif.action-identity :as action-identity]
            [futon2.aif.effective-run-history :as effective-run-history]
            [futon2.aif.c1-exclusion :as c1-exclusion]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.flight-runner :as flight-runner]
            [futon2.aif.load-identity :as load-identity]
            [futon2.aif.incident-report :as incident-report]
            [futon2.aif.kinds.runtime :as kinds-runtime]
            [futon2.aif.runtime-alignment :as runtime-alignment]
            [futon2.aif.meta-pipeline-selector :as meta-pipeline]
            [futon2.aif.meta-field-observation :as meta-field]
            [futon2.aif.meta-injury-store :as injury-store]
            [futon2.aif.meta-medic-authority :as medic-authority]
            [futon2.aif.standing-authority :as standing]
            [futon2.aif.meta-self-heal-production :as meta-self-heal]
            [futon2.aif.outer-learning-manifest :as outer-learning-manifest]
            [futon2.aif.outer-observation :as outer-observation]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.previous-run :as previous-run]
            [futon2.aif.preference-registry :as preference-registry]
            [futon2.aif.refusal-legality :as refusal-legality]
            [futon2.aif.replay-progress :as replay-progress]
            [futon2.aif.selection-record :as selection-record]
            [futon2.aif.task-trial :as task-trial]
            [futon2.aif.task-epoch-choice :as epoch-choice]
            [futon2.aif.task-policy-free-energy :as policy-f]
            [futon2.aif.selection-canonical-g :as selection-g]
            [futon2.aif.selection-remaining-g :as remaining-g]
            [futon2.aif.selection-world :as selection-world]
            [futon2.aif.outer-state :as outer-state]
            [futon2.aif.outer-pending-observation :as pending-observation]
            [futon2.aif.c-vector :as cv]
            [futon2.aif.mission-registry :as mission-registry]
            [futon2.aif.selection-timing :as selection-timing]
            [futon2.aif.selected-target-reading :as selected-target-reading]
            [futon2.aif.placement-adapter :as placement-adapter]
            [futon2.aif.occurrence-square-authoring :as square-authoring]
            [futon2.aif.handoff-contract :as handoff]
            [futon2.aif.answer-evidence :as answer-evidence]
            [futon2.aif.interpretation-request :as interpretation-request]
            [futon2.aif.ticket-readiness :as ticket-readiness]
            [futon2.aif.ticket-readiness-inputs :as readiness-inputs]
            [futon2.aif.seat-call-index :as seat-call-index]
            [futon2.aif.wm.open-cascade-resume :as open-resume]
            [futon2.aif.wm.on-prod-history :as on-prod-history]
            [futon2.aif.wm.action-construction :as action-construction]
            [futon2.aif.wm.cascade-continuation :as cascade-continuation]
            [futon2.aif.wm.cascade-decision :as cascade-decision]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.aif.wm.aligned-carrier :as aligned-carrier]
            [futon2.aif.wm-layer-trial :as wm-layer-trial]
            [futon2.report.war-machine :as wm])
  (:import [java.time Instant]
           [java.nio.file Files StandardCopyOption]
           [java.util UUID]))

(load-identity/register! *ns* *file*)

(def default-pattern-graph-path
  (data-paths/local-path "/home/joe/code/storage/operator-turns/mined-pattern-graph.json"))
(def default-pattern-graph-diff-dir
  (data-paths/path "wm-pattern-graph-diffs"))

(defn select-outer-action
  "The single production selector seam used by both a click and its inert
  preview.  Keeping this call in one Var makes drift mechanically testable."
  [makeup state observation]
  (outer-select/select makeup state observation))

(defn preview-data
  "Remove executable adapters from a live input before content hashing.  The
  selector sees the original value; the receipt binds only its data inputs."
  [x]
  (cond
    (fn? x) :preclick/executable-adapter
    (map? x) (into (empty x) (map (fn [[k v]] [k (preview-data v)])) x)
    (vector? x) (mapv preview-data x)
    (set? x) (set (map preview-data x))
    (sequential? x) (mapv preview-data x)
    :else x))

(defn author-reach-preview-receipt
  "Build the bounded receipt after production outer selection. Targets with a
  cascade-source file retain its strict acceptance contract; targets outside
  that registry record the absence without making it a machine input."
  [{:keys [selection retained-selection makeup state observation focus-pin
           decision-as-of]}]
  (let [target (get-in selection [:selection :selected :target])
        declarations (when target (cascade-sources/acceptances-of target))
        declared? (and target (cascade-sources/target-declared? target))
        ready? (and target (or (not declared?) (seq declarations)))]
    {:schema :wm/preclick-author-reach-preview-v2
     :status (if ready? :ready :refused)
     :boundary (cond ready? :outer-target-selected
                     (and target declared?) :acceptance-declaration-absent
                     :else :outer-selection-refused)
     :reason (when (and target declared? (empty? declarations))
               :target-has-no-mechanical-acceptance-declaration)
     :target target
     :selected-action-digest (outer-select/enactment-selection-sha
                              retained-selection)
     :input-digests
     {:makeup (action-identity/digest makeup)
      :state (action-identity/digest state)
      :observation (action-identity/digest (preview-data observation))
      :focus (action-identity/digest (select-keys focus-pin [:path :sha256]))}
     :later-stages {:recruitment :undetermined
                    :selected-want-acceptance :undetermined
                    :occurrence-decisions :undetermined
                    :implementing-author :undetermined}
     :target-acceptance-declarations
     (if (seq declarations)
       {:status :present
        :declared-want-tokens (mapv :token declarations)
        :declarations (mapv (fn [declaration]
                              {:want (:token declaration)
                               :locator (:locator declaration)
                               :source-pin (:provenance declaration)})
                            declarations)}
       {:status (if declared? :absent :not-declared-in-cascade-sources)
        :target target})
     :click-budget-effect :none
     :created-at decision-as-of
     :expires-at (str (.plusSeconds (Instant/parse decision-as-of) 300))}))

(defn- produce-preselection-carrier!
  [opts observation focus-pin]
  (let [pattern-path (or (:pattern-graph-path opts) default-pattern-graph-path)
        pattern-sha (action-identity/sha256 (slurp pattern-path))]
    (aligned-carrier/produce!
     {:run-id (:run-id opts)
      :click-id (or (:click-id opts) (:run-id opts))
      :authority (:wm/aligned-authority opts)
      :layer-types [:task-selection :cascade-construction :action-selection]
      :sources {:meta-field (str "sha256:" (:giraffe/input-sha256 observation))
                :pattern-corpus (str "sha256:" pattern-sha)
                :operator-turns (str "sha256:" (:sha256 focus-pin))}})))

(defn produce-task-selection-trial!
  "Retain the live outer selector's task posterior against CARRIER.

  The roster pin covers the ordered finite policy inventory handed to the
  selector.  The witness pin is the already-checked preselection carrier, so
  this receipt cannot be detached from the observations and authorities that
  preceded selection."
  [run-id carrier selection]
  (when-not (and (aligned-carrier/bound-to-click? carrier run-id (:click-id carrier))
                 (= (:carrier-digest carrier)
                    (action-identity/digest (dissoc carrier :carrier-digest))))
    (throw (ex-info "Task trial carrier does not belong to this run"
                    {:kind :wm-task-trial/carrier-mismatch
                     :run-id run-id :carrier-run-id (:run-id carrier)})))
  (let [posterior (:policy-posterior selection)
        policy-roster (mapv :id (:candidates posterior))]
    (wm-layer-trial/retain-task-selection
     {:trial-id run-id
      :roster-pin (str "sha256:" (action-identity/digest policy-roster))
      :policy-posterior posterior
      :witness {:source-pin (str "sha256:" (:carrier-digest carrier))
                :carrier-schema (:schema carrier)
                :run-id (:run-id carrier)
                :click-id (:click-id carrier)}})))

(def default-reading-precision-campaign-path
  (data-paths/local-path
   "/home/joe/code/futon2/resources/wm/reading-precision-beta/wm-readiness-2026-10-17-campaign.edn"))
(def default-cascade-continuation-close-root
  (data-paths/path "wm-cascade-continuation-closes"))
(def default-cascade-continuation-failure-root
  (data-paths/path "wm-cascade-continuation-failures"))

(defn resolve-action-decision
  "Resolve the one third-layer decision consumed by production continuation.

  A caller may supply a previously retained decision or the complete pure
  construction input, but never both. Missing evidence and construction
  refusals remain typed and occur before capability dispatch."
  [{:keys [action-decision action-construction-input]}]
  (cond
    (and action-decision action-construction-input)
    {:status :error :kind :action-decision-source-ambiguous}

    action-decision
    {:status :ready :decision action-decision :source :retained}

    action-construction-input
    (try
      {:status :ready
       :decision (action-construction/produce action-construction-input)
       :source :constructed}
      (catch clojure.lang.ExceptionInfo e
        {:status :error :kind :action-construction-refused
         :repair (ex-data e)}))

    :else
    {:status :error :kind :action-decision-absent}))
;; one manifest path for the refresh (here) and the want-path seam (runner)
(def default-ticket-readiness-manifest runner/default-ticket-readiness-manifest)
(def default-ticket-readiness-prompt-budget-chars
  ;; futon3c.agents.zai-api/default-context-policy records 128000 as the
  ;; conservative floor used when the provider publishes no measured limit.
  ;; A character bound at that same floor is stricter for ordinary prose.
  128000)
(def default-ticket-readiness-source-summary-limit 16)
(def default-ticket-readiness-citation-limit 4)
(def default-ticket-readiness-citation-chars 4096)
(def default-ticket-readiness-candidate-limit 16)
(def default-ticket-readiness-candidate-chars 1024)
(def default-giraffe-root
  (or (System/getenv "FUTON_WM_GIRAFFE_ROOT")
      (data-paths/code-path "storage" "giraffe")))
(def self-heal-runtime-config-resource "wm/self-heal-runtime.edn")

(defn self-heal-runtime-config
  "Read the declared production limits for the dedicated self-heal route.
  Missing or malformed declarations remain absent so the consumer returns its
  typed configuration refusal."
  []
  (try
    (let [resource (io/resource self-heal-runtime-config-resource)
          config (when resource (edn/read-string (slurp resource)))]
      (if (and (= :wm/self-heal-runtime-v1 (:schema config))
               (boolean? (:enabled? config))
               (nat-int? (:acceptance-static-correction-limit config))
               (nat-int? (:acceptance-return-limit config))
               (boolean? (:cause-scope-required? config)))
        config
        {}))
    (catch Throwable _ {})))

(defn self-heal-enabled?
  "True only when the source-controlled production declaration enables
  A-self-heal.  The first aligned build keeps this false; changing the one
  declaration is the explicit future re-enablement boundary."
  []
  (true? (:enabled? (self-heal-runtime-config))))

(defn production-self-heal-options
  "Compose declared self-heal runtime limits into the options consumed by
  prepare-acceptance. This is the serving composition boundary."
  [opts]
  (let [config (self-heal-runtime-config)]
    (cond-> opts
      (contains? config :acceptance-static-correction-limit)
      (assoc :meta-acceptance-static-correction-limit
             (:acceptance-static-correction-limit config))
      (contains? config :acceptance-return-limit)
      (assoc :meta-acceptance-return-limit
             (:acceptance-return-limit config))
      (contains? config :cause-scope-required?)
      (assoc :meta-cause-scope-required? (:cause-scope-required? config)))))

(def budget-observation-schema :wm/meta-click-budget-observation-v1)

(defn- resolve-medic-authority [opts]
  (cond
    (contains? opts :meta-medic-authority-resolution)
    (let [resolution (:meta-medic-authority-resolution opts)]
      (if (medic-authority/resolved-context? resolution)
        {:status :ready
         :identity (medic-authority/resolution-identity resolution)
         :verifier (medic-authority/resolution-verifier resolution)}
        {:status :refused :reason :meta-self-heal/medic-authority-unavailable}))

    (contains? opts :meta-medic-authority-context)
    (let [resolved (medic-authority/resolve-context
                    (:meta-medic-authority-context opts))]
      (if (= :ready (:status resolved))
        {:status :ready :identity (:identity resolved)
         :verifier (medic-authority/resolution-verifier (:resolution resolved))}
        resolved))

    :else (standing/standing-resolution)))

(defn- valid-click-availability? [availability]
  (and (= :wm/ordinary-click-availability-v1 (:schema availability))
       (= :ordinary-click (:unit availability))
       (map? (:ledger-source availability))
       (string? (get-in availability [:ledger-source :path]))
       (seq (get-in availability [:ledger-source :path]))
       (string? (get-in availability [:ledger-source :sha256]))
       (boolean (re-matches #"[0-9a-f]{64}" (get-in availability [:ledger-source :sha256])))
       (every? integer? [(:allocated availability) (:consumed availability)
                         (:available availability)])
       (<= 0 (:consumed availability) (:allocated availability))
       (= (:available availability) (- (:allocated availability) (:consumed availability)))))

(defn- observation-time [opts]
  (try
    (let [provided (:budget-observed-at opts)
          instant (cond
                    (nil? provided) (Instant/now)
                    (string? provided) (Instant/parse provided)
                    :else nil)]
      (when instant (.toString instant)))
    (catch Throwable _ nil)))

(defn observe-ordinary-click-budget
  "Read one pre-admission ordinary-click snapshot without changing its ledger.
  Reader failure and malformed material are unavailable observations, never a
  synthetic zero."
  [opts]
  (let [read (cond
               (contains? opts :ordinary-click-availability) (constantly (:ordinary-click-availability opts))
               (:ordinary-click-availability-fn opts) (:ordinary-click-availability-fn opts)
               :else (try (requiring-resolve 'futon3c.wm.ordinary-click-budget/availability)
                          (catch Throwable _ nil)))]
    (if-not read
      {:schema budget-observation-schema :status :unavailable
       :reason :ordinary-click-budget-reader-unavailable
       :provenance {:status :absent} :observation-time {:status :absent}
       :phase :pre-admission}
      (try
        (let [availability (read)
              observed-at (observation-time opts)]
          (if-not (valid-click-availability? availability)
            {:schema budget-observation-schema :status :unavailable
             :reason :ordinary-click-budget-observation-malformed
             :provenance {:status :absent} :observation-time {:status :absent}
             :phase :pre-admission}
            (if-not observed-at
              {:schema budget-observation-schema :status :unavailable
               :reason :ordinary-click-budget-observation-time-malformed
               :provenance {:status :present :ledger-source (:ledger-source availability)}
               :observation-time {:status :absent} :phase :pre-admission}
              {:schema budget-observation-schema
               :status (if (pos? (:available availability)) :available :exhausted)
               :availability availability :ledger-source (:ledger-source availability)
               :provenance {:status :present :ledger-source (:ledger-source availability)}
               :observation-time {:status :present :value observed-at}
               :phase :pre-admission})))
        (catch Throwable _
          {:schema budget-observation-schema :status :unavailable
           :reason :ordinary-click-budget-reader-failed
           :provenance {:status :absent} :observation-time {:status :absent}
           :phase :pre-admission})))))

(defn- designated-agent-answer-fn
  "Agency answer port for machine requests.  It contacts exactly the
  configured author and returns a typed no-contact when that seat is not
  currently invoke-ready; it never consults a fallback roster seat."
  [opts seat prompt-fn invoke-mode]
  (let [author seat
        agency-base (or (:agency-base opts) runner/default-agency-base)
        answer (flight-runner/agency-answer-fn
                {:seat author :caller "wm-full-loop"
                 :opts (assoc opts :agency-base agency-base
                                   :invoke-mode (or invoke-mode "brief"))
                 :prompt-fn prompt-fn})]
    (fn [issued]
      (let [roster (try (runner/agent-roster agency-base)
                        (catch Throwable _ {}))
            record (or (get roster author) (get roster (keyword (str author))))
            status (some-> (:status record) name)]
        (if (and (string? author)
                 (true? (:invoke-ready? record))
                 (contains? #{"idle" "restored"} status))
          (answer issued)
          {:state :not-contacted :reason :designated-author-unavailable
           :author author})))))

(defn- designated-author-answer-fn [opts prompt-fn]
  (designated-agent-answer-fn opts (:author opts) prompt-fn "brief"))

(defn- readiness-source-pin [source]
  (if (map? source)
    (select-keys source [:id :path :sha256 :revision])
    {:id (str source)}))

(defn- bounded-prefix [value limit]
  (let [value (str value)]
    (subs value 0 (min (count value) limit))))

(defn- candidate-library-pin [library-pins pattern]
  (let [suffix (str "/" pattern ".flexiarg")]
    (some (fn [pin]
            (when (str/ends-with? (:path pin) suffix)
              (readiness-source-pin pin)))
          library-pins)))

(defn- target-source-pin [proposal sources]
  (let [source-id (get-in proposal [:target :source])]
    (some (fn [source]
            (when (= source-id (:id source))
              (select-keys source [:path :sha256])))
          sources)))

(defn- ticket-readiness-prompt [opts proposal]
  (let [budget (:ticket-readiness-prompt-budget-chars opts)
        source-limit (:ticket-readiness-source-summary-limit opts)
        sources (vec (:sources proposal))
        citations (vec (get-in proposal [:retrieval :citations]))
        candidates (vec (get-in proposal [:retrieval :slice :candidates]))
        library-pins (get-in proposal [:retrieval :slice :library-pins])
        citation-limit (:ticket-readiness-citation-limit opts)
        citation-chars (:ticket-readiness-citation-chars opts)
        candidate-limit (:ticket-readiness-candidate-limit opts)
        candidate-chars (:ticket-readiness-candidate-chars opts)
        ticket-source-pin (target-source-pin proposal sources)
        summary {:schema (:schema proposal)
                 :status (:status proposal)
                 :origin (:origin proposal)
                 :proposal-pin (ticket-readiness/value-digest proposal)
                 :target (if (map? (:target proposal))
                           (select-keys (:target proposal)
                                        [:id :path :sha256 :revision])
                           {:id (str (:target proposal))})
                 :ticket-source-pin ticket-source-pin
                 :citations
                 (mapv (fn [citation]
                         (-> (select-keys citation [:source :lines])
                             (assoc :quote-prefix
                                    (bounded-prefix (:quote citation) citation-chars))))
                       (take citation-limit citations))
                 :citations-truncated? (> (count citations) citation-limit)
                 :candidates
                 (mapv (fn [candidate]
                         {:pattern (:pattern candidate)
                          :rank (:rank candidate)
                          :retriever (:retriever candidate)
                          :source-pin (candidate-library-pin library-pins
                                                            (:pattern candidate))
                          :summary-prefix (bounded-prefix (pr-str candidate)
                                                          candidate-chars)})
                       (take candidate-limit candidates))
                 :candidates-truncated? (> (count candidates) candidate-limit)
                 :source-count (count sources)
                 :source-pins (mapv readiness-source-pin
                                    (take source-limit sources))
                 :source-pins-truncated? (> (count sources) source-limit)}
        prompt
        (str "Assess exactly one bounded ticket preparation increment. Return one JSON object: "
             "{schema:'wm/ticket-readiness-response-v1', increment:'preparation', "
             "ticket-id, source-pin, proposal-pin, increment-id, increment-want, "
             "increment-locator, "
             "preparation-dependencies:'satisfied'|'blocked'}. "
             "Do not claim implementation completion or global dependency coverage. "
             "The proposal is identified by its full-value pin; source bodies are not "
             "part of this contact. Proposal summary: " (pr-str summary))
        prompt-chars (count prompt)]
    (if (<= prompt-chars budget)
      {:status :ready :prompt prompt :prompt-chars prompt-chars
       :prompt-budget-chars budget :proposal-pin (:proposal-pin summary)
       :proposal-summary summary}
      {:state :not-contacted :status :refused
       :reason :readiness/prompt-over-budget
       :prompt-chars prompt-chars :prompt-budget-chars budget
       :proposal-pin (:proposal-pin summary)})))

(declare find-giraffe-run)

(defn- readiness-priority-source [opts]
  (if-let [dir (find-giraffe-run opts)]
    (try
      (let [manifest (edn/read-string (slurp (io/file dir "manifest.edn")))
            entry (:priority-projection manifest)
            path (io/file dir (:file entry))
            pin (when (.isFile path) (ticket-readiness/file-pin path))]
        (cond
          (not= :present (:status entry))
          {:status :absent :reason (or (:reason entry) :priority-projection-absent)}
          (not= (:sha256 entry) (:sha256 pin))
          {:status :absent :reason :priority-projection-sha-mismatch}
          :else {:status :present :pin pin :rows (edn/read-string (slurp path))}))
      (catch Exception _ {:status :absent :reason :priority-projection-unreadable}))
    {:status :absent :reason :giraffe-run-unavailable}))

(defn ticket-readiness-evidence-root
  "Where a readiness proposal WRITES its evidence pins (<root>/evidence) and
  its retriever temp dir: a directory under the futon2 data root.  Sources are
  READ through the mission registry, not from this root; the code root is
  never a write root (~/code is read-only, Joe 2026-11-13)."
  []
  (data-paths/path "wm-ticket-readiness"))

(defn ticket-readiness-refresh-config
  "Production preparation-only composition from existing canonical readers.
  The Agency response is retained beside the manifest before validation."
  [opts]
  (let [opts (merge {:ticket-readiness-prompt-budget-chars
                     default-ticket-readiness-prompt-budget-chars
                     :ticket-readiness-source-summary-limit
                     default-ticket-readiness-source-summary-limit
                     :ticket-readiness-citation-limit
                     default-ticket-readiness-citation-limit
                     :ticket-readiness-citation-chars
                     default-ticket-readiness-citation-chars
                     :ticket-readiness-candidate-limit
                     default-ticket-readiness-candidate-limit
                     :ticket-readiness-candidate-chars
                     default-ticket-readiness-candidate-chars}
                    opts)
        manifest-path (or (:ticket-readiness-manifest-path opts)
                          default-ticket-readiness-manifest)
        tickets (->> (:tickets (mission-registry/load-tickets))
                     (filter mission-registry/live-ticket?) vec)
        snapshot-fn readiness-inputs/fetch-pipeline-snapshot
        input-fn (fn inputs
                   ([ticket] (inputs ticket (snapshot-fn)))
                   ([ticket snapshot]
                    (readiness-inputs/ticket-readiness-input
                     ticket snapshot (meta-pipeline/pipeline-membership snapshot))))
        contact-resolver #(runner/read-job! opts %)
        contact (designated-agent-answer-fn opts (:author opts) :prompt "brief")]
    {:tickets tickets :manifest-path manifest-path :snapshot-fn snapshot-fn :input-fn input-fn
     :priority-source (readiness-priority-source opts)
     :contact-resolver contact-resolver
     :prepare-fn (fn [ticket]
                   (interpretation-request/prepare-proposal!
                    (:id ticket) :ticket (ticket-readiness-evidence-root)))
     :answer-fn (fn [proposal]
                  (let [prompt-result (ticket-readiness-prompt opts proposal)
                        response (if (= :ready (:status prompt-result))
                                   (let [contact-response (contact prompt-result)]
                                     (when-not (= :not-contacted (:state contact-response))
                                       (seat-call-index/append!
                                        {:click-id (:click-id opts)
                                         :parent-click-id (:parent-click-id opts)
                                         :run-id (:run-id opts)
                                         :role :readiness-author
                                         :phase :ticket-readiness
                                         :job-id (seat-call-index/job-id contact-response)
                                         :seat (:author opts)
                                         :session-id (:session-id contact-response)}))
                                     (merge contact-response
                                          (select-keys prompt-result
                                                       [:prompt-chars
                                                        :prompt-budget-chars
                                                        :proposal-pin])))
                                   prompt-result)
                        answer (handoff/response-map response)
                        result-pin (ticket-readiness/retain-contact-result!
                                    manifest-path response)]
                    (assoc response :answer answer :result-pin result-pin
                                    :contact-resolver contact-resolver)))
     :validate-fn (fn [ticket proposal response]
                    (ticket-readiness/validate-assessment-response
                     ticket proposal response (input-fn ticket)))}))

(defn- open-cascade-author-prompt [req]
  (str "Repair the held executable cascade phase without selecting again. "
       "Implement resolutions for exactly the listed holes. Commit the source in "
       data-paths/production-repo-root ", the canonical absolute repository on the serving "
       "classpath. Before reading or writing a candidate patch, run `git -C "
       data-paths/production-repo-root " rev-parse --show-toplevel` and require its output "
       "to equal that exact path. Work only in that checkout. Do not inspect, reuse, or cite "
       "an existing patch commit from another checkout merely because it names the same "
       "requisition; create the delivered commit in the serving checkout. A sibling "
       "worktree is not delivery. Return the full commit SHA "
       "in patch.commit — exactly 40 lowercase hex characters; an abbreviated or "
       "otherwise malformed object id is refused with "
       ":author-delivery-invalid-descriptor and does not fall back to file "
       "history. Its source must be reachable from canonical HEAD. "
       "Reply with one JSON object containing requisition-id, cascade-digest, "
       "by, decisions, and patch {namespace,var,source-digest,commit}. "
       "Encode decisions as a JSON array of objects, each with hole: [pattern-id, index] "
       "and operation, capability, completion-check (plus optional consumes/produces). "
       "Example: {\"hole\":[\"pattern/id\",0],\"operation\":\"apply\","
       "\"capability\":\"wm/pattern-apply\",\"completion-check\":[\"checked\"]}. "
       "Never use vectors as JSON object keys. JSON decisions are only a claim compared "
       "against the verified function's output; the function supplies the answers. The patch var "
       "must name a function (defn) of one context map {:cascade-digest :phase} "
       "that returns the decision map keyed by hole id; a bare data var (a def'd "
       "map, set or keyword) is refused at hot-load as "
       ":patch-var-not-a-function. Each decision value is an operational "
       "clause and must contain :operation, :capability, and "
       ":completion-check. Routable :capability values are "
       (pr-str (:routable-capabilities req))
       "; use only these keys, not hole-owner names. :consumes and :produces are optional. A previous "
       ":resume-incomplete cause in the requisition names the missing fields "
       "that this fresh patch must supply. The patch namespace must require "
       "futon2.aif.load-identity and call (load-identity/register! *ns* *file*) "
       "at top level; the trusted loader refuses an unregistered namespace as "
       ":patch-namespace-not-registered.\n\n"
       (when-let [correction (:format-correction req)]
         (str "FORMAT CORRECTION (one round only): the previous response did not parse: "
              (:parser-error correction)
              ". Return one valid JSON object with decisions encoded as the array above. "
              "Keep this requisition and committed patch; no new selection.\n"))
       (pr-str req)))

(defn- open-cascade-review-prompt
  [{:keys [requisition author-answer claim-defects]}]
  (str "Independently review this held-cascade repair. Verify the committed "
       "source and every hole decision. Confirm that patch.var names a function "
       "of the context map {:cascade-digest :phase}, not a data var; a data var "
       "is refused at hot-load as :patch-var-not-a-function. Reply with one "
       "JSON object containing "
       "the author's requisition-id, cascade-digest, patch {source-digest} "
       "naming the committed source you verified, and accepted-by set to your "
       "own seat id. Do not restate decisions; acceptance binds the author's "
       "decisions to that verified source digest."
       (when (seq claim-defects)
         (str "\n\nCLAIM/SOURCE DEFECTS THE REVIEWER MUST ACKNOWLEDGE: this "
              "author's JSON decisions claim already diverged from the "
              "verified function output — the author had one correction "
              "round and did not resolve it. The defects are: "
              (json/generate-string (mapv :kind claim-defects))
              ". Your reply must additionally include acknowledged-defects: "
              "an array naming every defect kind above (as strings); an "
              "acceptance that does not name every kind is not a valid "
              "acceptance."))
       "\n\nREQUISITION:\n"
       (json/generate-string requisition)
       "\n\nAUTHOR ANSWER:\n"
       (json/generate-string author-answer)))

(defn- open-cascade-claim-correction-prompt
  "One bounded claim-correction round BEFORE any reviewer contact (row
  CLAIM-MATCHES-FALSE-UNCONSUMED): on run ebbbe42a a retained
  :author-response/decisions-mismatch grounded because nothing read
  validate-product's :author-response-defects, and on run adc46631 the same
  divergence cost a full reviewer turn before the reviewer refused it by
  hand. The author gets one round to make the JSON claim match what the
  committed function verifiably returns."
  [{:keys [requisition defects delivered-decisions]}]
  (str "Your previous answer's decisions claim diverged from what your "
       "committed patch function actually returns. Amend your answer so the "
       "JSON decisions claim matches the verified function output exactly: "
       "same requisition-id, same cascade-digest, same patch contract, one "
       "correction round only. An unchanged or still-diverging resubmission "
       "is not corrected; the defect then reaches the reviewer as a defect "
       "the reviewer must acknowledge.\n\n"
       "DEFECTS (CLAIMED-THEN-FOUND):\n"
       (json/generate-string defects)
       "\n\nTHE FUNCTION'S VERIFIED DECISIONS (match this):\n"
       (json/generate-string delivered-decisions)
       "\n\nREQUISITION:\n"
       (json/generate-string requisition)))

(defn- open-cascade-objection-revision-prompt
  "One bounded revision round after an explicit reviewer refusal; the objection returns to the author verbatim."
  [{:keys [requisition objection]}]
  (str "The reviewer REFUSED your previous answer for this held-cascade "
       "repair. Their objection is quoted VERBATIM below. Amend your answer "
       "(or the committed source) so this objection is resolved: same "
       "requisition-id, same cascade-digest, same patch contract, one "
       "revision only. An unchanged resubmission is refused without review. "
       "Reply with one valid JSON object in the same answer shape.\n\n"
       "OBJECTION (VERBATIM):\n" objection
       "\n\nREQUISITION:\n"
       (json/generate-string requisition)))

(defn- open-cascade-revision-review-prompt
  "Second review of an objection round; the reviewer checks only that its own first-review findings are resolved."
  [{:keys [requisition author-answer first-review]}]
  (str "You are the same independent reviewer who previously REFUSED this "
       "held-cascade repair; your first review is quoted VERBATIM below. "
       "Review only whether the REVISED author answer resolves every "
       "objection you raised, without regression. For each original finding, "
       "state its resolution. Do not give a fresh opinion on unchanged "
       "aspects. Reply with one JSON object containing the author's "
       "requisition-id, cascade-digest, patch {source-digest} naming the "
       "source you verified, and accepted-by set to your own seat id if and "
       "only if every original finding is resolved; otherwise accepted false "
       "with a reason naming the finding that remains.\n\n"
       "FIRST REVIEW (VERBATIM):\n" first-review
       "\n\nREQUISITION:\n"
       (json/generate-string requisition)
       "\n\nREVISED AUTHOR ANSWER:\n"
       (json/generate-string author-answer)))

(defn- cascade-effect-author-prompt [request]
  (str "Execute exactly this certified cascade occurrence through the ordinary "
       "build/review/close work discipline. Ground any claimed effect in durable "
       "artifacts (commit or content-addressed evidence). Reply with one JSON "
       "object naming request-id, cascade-digest, occurrence-id, by, and effect. "
       "The request's :target is the mission to work in; do not contact the reviewer, "
       "the runner sends your answer to the named reviewer.\n\n"
       (pr-str request)))

(defn- cascade-effect-review-prompt [{:keys [request author-answer]}]
  (str "Independently verify this occurrence-level build/review/close result. "
       "Inspect the durable artifacts. Reply with one JSON object containing "
       "the exact request-id, cascade-digest, occurrence-id, author's by, your "
       "accepted-by, and effect {status:'verified', grounding:{kind,digest,revision,repo}}. "
       "For a commit effect, revision is the full 40-hex git commit sha you "
       "inspected and repo is its non-blank repository name or path. Keep digest "
       "as the 64-hex content grounding digest, not the commit sha. For a "
       "content-addressed effect without a commit, omit revision. "
       "Do not accept an ungrounded success label. Do not contact the author "
       "or any other seat; the runner receives this reply.\n\nREQUEST:\n"
       (pr-str request) "\n\nAUTHOR ANSWER:\n" (pr-str author-answer)))

(defn- cascade-effect-contact-answer
  "Decode one cascade-effect Agency response without erasing why it supplied
  no answer. Successful decoding is exactly handoff/response-map's existing
  value; only nil becomes a typed absence."
  [seat response]
  (if-some [answer (handoff/response-map response)]
    answer
    (let [state (:state response)
          state (if (string? state) (keyword state) state)
          reason (cond
                   (= :done state) :unparseable-answer
                   (some? state) state
                   :else :unparseable-answer)]
      (cond-> {:status :absent :reason reason :seat seat}
        (:job-id response) (assoc :job-id (:job-id response))))))

(defn production-cascade-executors
  "The live capability registry for certified cascade continuation."
  [opts]
  (let [author (:author opts)
        reviewer (:reviewer opts)
        author-contact (designated-agent-answer-fn
                        opts author cascade-effect-author-prompt "work")
        reviewer-contact (designated-agent-answer-fn
                          opts reviewer cascade-effect-review-prompt "work")]
    {:wm/pattern-apply
     (cascade-continuation/reviewed-build-review-close-executor
      {:author author :reviewer reviewer :target (:target opts)
       :author-contact #(cascade-effect-contact-answer author (author-contact %))
       :reviewer-contact #(cascade-effect-contact-answer reviewer (reviewer-contact %))})}))

(defn- patch-loader
  "Resolve a reviewed patch only after reloading its named namespace and
  checking the loaded source digest against the reviewed descriptor.  The
  var must hold a FUNCTION of the resume context: a data value that is
  merely `ifn?` (a map, a set or a keyword answers a one-argument lookup) is
  refused as :patch-var-not-a-function, distinct from a var that does not
  resolve (:patch-var-unavailable).  Injury 41a00c62: the author named the
  bare decision map `clauses` instead of the function `decisions`."
  [{:keys [namespace var source-digest]}]
  (let [n (symbol namespace)
        v (symbol var)]
    (require n :reload)
    (let [loaded (get @load-identity/registry n)
          resolved (ns-resolve n v)]
      (when-not loaded
        (throw (ex-info "reviewed patch namespace did not register its load identity"
                        {:kind :patch-namespace-not-registered
                         :namespace namespace})))
      (when-not (= source-digest (:sha256 loaded))
        (throw (ex-info "reviewed patch source digest does not match loaded source"
                        {:kind :patch-source-digest-mismatch
                         :expected source-digest :loaded (:sha256 loaded)})))
      (when-not (var? resolved)
        (throw (ex-info "reviewed patch var does not resolve"
                        {:kind :patch-var-unavailable :namespace namespace :var var})))
      (let [value @resolved]
        (when-not (fn? value)
          (throw (ex-info "reviewed patch var is not a function of the context"
                          {:kind :patch-var-not-a-function
                           :namespace namespace :var var
                           :value-type (if (nil? value) "nil" (.getName (class value)))})))
        value))))

(defn- contact-job
  "The Agency job id a contact's response carries (`agency-answer-fn` returns
  `{:seat :job-id :state :text}`), else a typed absence naming why there is
  none: the designated seat was not invoke-ready (`designated-agent-answer-fn`
  answers `:state :not-contacted`), the dispatch produced no job
  (`:not-dispatched`), or the answer was injected directly."
  [response]
  (or (:job-id response)
      (let [state (:state response)]
        (cond-> {:status :absent
                 :reason (if (#{:not-contacted :not-dispatched} state)
                           state
                           :direct-answer)}
          (:reason response) (assoc :contact-reason (:reason response))))))

(defn- contact-failed-defect
  "PROVIDER-FAIL-2: the answer-evidence defect for a contact whose job
  reached a non-done terminal state. Built here (not inline in the refusal
  maps) so the defect kind stays a DEFECT kind, not a terminal kind: the
  terminal-kind scanner reads :kind/:reason literals near a terminal
  :status literal, and an inline defect map would be read as an
  unclassified terminal kind."
  [response]
  {:kind :contact-failed
   :job-state (:state response)
   :message (handoff/response-parse-error response)})

(defn- contact-refusal
  "The typed failed-contact refusal map (minus its terminal :kind, which the
  branches attach explicitly) for a nil answer whose job reached a non-done
  terminal state: there is no answer to parse, so this is a failed contact,
  not an unparseable answer (PROVIDER-FAIL-2; the typing discipline of
  cascade-effect-contact-answer: nil + job state => a typed refusal naming
  the state). Labels only: no retry, no injury-policy or routing change."
  [who who-key job-key response payload]
  {:status :error
   :job-state (:state response)
   ;; PROVIDER-FAIL-3: classify the provider signal the answer fn carried
   ;; (terminal-code/terminal-message; absent for a not-contacted seat, in
   ;; which case the class is honestly :not-a-provider-failure). Labels and
   ;; data only: retry/stop behaviour is PROVIDER-FAIL-4.
   :provider-failure
   (runner/provider-failure-class
    (select-keys response [:state :terminal-code :terminal-message :events]))
   who-key who
   job-key (contact-job response)
   :answer-evidence
   (answer-evidence/retain
    {:raw payload
     :agent who
     :job-id (contact-job response)
     :defect (contact-failed-defect response)})})

(defn- contact-provider-failure
  "PROVIDER-FAIL-3's classification of one contact RESPONSE (nil unless the
  response names a non-done terminal state): the provider-failure class map,
  or nil when the response never reached a terminal non-done state."
  [response]
  (when (and (map? response) (contains? response :state)
             (not= "done" (some-> (:state response) name)))
    (runner/provider-failure-class
     (select-keys response [:state :terminal-code :terminal-message :events]))))

(defn- with-provider-retry
  "PROVIDER-FAIL-4a: Joe's ruling 2026-11-07 -- a PROVIDER failure on a seat
  contact retries once, then ends with a typed provider stop naming the class
  (usage issue, overloaded model, or something else). CONTACT! is a thunk that
  performs the contact and returns {:response .. :answer .. :format-correction
  ..}; the same thunk runs again for the retry, so the request is identical.
  Returns
    {:result <the attempt to proceed with, first or retry>}
    {:retry-note {:seat :first-failure :first-job}} when a retry was made
    {:provider-stop {:provider-failure <retry's class map>
                     :retry-job ..}} when the retry also failed with a
  provider class. A first failure that is NOT a provider failure
  (:not-contacted, bare cancelled) returns the first attempt unchanged: no
  retry, PROVIDER-FAIL-2's contact-failed refusal applies. Labels and data
  only here; what the loop does with the typed stop is PROVIDER-FAIL-4b."
  [who contact!]
  (let [{first-response :response :as first} (contact!)
        first-pf (contact-provider-failure first-response)]
    (if (or (nil? first-pf) (= :not-a-provider-failure (:class first-pf)))
      {:result first}
      (let [{retry-response :response :as retry} (contact!)
            retry-pf (contact-provider-failure retry-response)
            note {:seat who
                  :first-failure first-pf
                  :first-job (contact-job first-response)}]
        (cond-> {:result retry :retry-note note}
          (and retry-pf (not= :not-a-provider-failure (:class retry-pf)))
          (assoc :provider-stop {:provider-failure retry-pf
                                 :retry-job (contact-job retry-response)}))))))

(defn- provider-unavailable-refusal
  "The PROVIDER-FAIL-4a typed stop: the seat was contacted, the provider
  failed with a class, one retry was made with the same request, and the
  retry failed with a provider class too. One kind for author and reviewer;
  :seat names which."
  [who attempt]
  {:status :error
   :kind :open-cascade-provider-unavailable
   :seat who
   :provider-failure (get-in attempt [:provider-stop :provider-failure])
   :provider-retry (:retry-note attempt)
   :retry-job (get-in attempt [:provider-stop :retry-job])})

(defn open-cascade-resume-handler
  "Production D4 composition. Contact the designated author and distinct
  reviewer through Agency, validate the reviewed answer, hot-load the exact
  reviewed source, and retry D3's held phase in the same click."
  [base-opts]
  (fn handler
    ([error] (handler error {}))
    ([error live-opts]
      (let [opts (merge base-opts live-opts)
            author (:author opts)
            reviewer (:reviewer opts)
            author-contact (or (:open-cascade-author-answer-fn opts)
                               (designated-agent-answer-fn
                                opts author open-cascade-author-prompt "work"))
            reviewer-contact (or (:open-cascade-reviewer-answer-fn opts)
                                 (designated-agent-answer-fn
                                  opts reviewer open-cascade-review-prompt "work"))
            revision-author-contact (or (:open-cascade-author-answer-fn opts)
                                        (designated-agent-answer-fn
                                         opts author
                                         open-cascade-objection-revision-prompt "work"))
            revision-reviewer-contact (or (:open-cascade-reviewer-answer-fn opts)
                                          (designated-agent-answer-fn
                                           opts reviewer
                                           open-cascade-revision-review-prompt "work"))
            ctx (open-resume/recognize error)
            req (when (= :held (:status ctx))
                  (assoc (open-resume/authoring-requisition ctx author reviewer)
                         :routable-capabilities
                         (vec (sort (keys (capability-dispatch/routes opts))))))]
        (if-not (= :dispatched (:status req))
          (or req ctx)
          (let [author-attempt
                (with-provider-retry
                 author
                 #(handoff/contact-with-format-correction
                   {:contact author-contact :request req :job-ref contact-job}))
                {author-response :response author-answer :answer
                 correction :format-correction}
                (:result author-attempt)
                author-binding (open-resume/validate-author-binding req author-answer)
                delivery (when (= :bound (:status author-binding))
                           (patch-delivery/check-delivery author-answer))
                ledger (open-resume/new-ledger (or (:run-id opts) "held-click"))
                ;; Check the canonical, digest-validated function's product before
                ;; spending a reviewer contact. Review still binds this source.
                loaded (when (= :delivered (:status delivery))
                         (open-resume/hot-load! ledger req author-answer
                           (or (:open-cascade-patch-loader opts) patch-loader)))
                product-check (when loaded
                                (if (= :error (:status loaded)) loaded
                                  (open-resume/validate-product req author-answer
                                                               (:product loaded) opts)))
                ;; CLAIM-MATCHES-FALSE-UNCONSUMED: a claim/source divergence
                ;; computed by validate-product is consumed HERE, before any
                ;; reviewer is contacted. One correction round goes back to
                ;; the author; if it does not resolve, the defect reaches the
                ;; reviewer stated as a defect the reviewer must acknowledge.
                claim-defects (when (= :accepted (:status product-check))
                                (seq (get-in product-check
                                             [:answer-delivery
                                              :author-response-defects])))
                claim-correction-contact
                (or (:open-cascade-claim-correction-answer-fn opts)
                    (:open-cascade-author-answer-fn opts)
                    (designated-agent-answer-fn
                     opts author open-cascade-claim-correction-prompt "work"))
                claim-round
                (when claim-defects
                  (let [response (claim-correction-contact
                                  {:requisition req :defects (vec claim-defects)
                                   :delivered-decisions (:decisions product-check)
                                   :round 1 :limit 1})
                        answer (handoff/response-map response)
                        binding (when answer
                                  (open-resume/validate-author-binding req answer))
                        delivery* (when (= :bound (:status binding))
                                    (patch-delivery/check-delivery answer))
                        loaded* (when (= :delivered (:status delivery*))
                                  (open-resume/hot-load!
                                   ledger req answer
                                   (or (:open-cascade-patch-loader opts) patch-loader)))
                        check (when loaded*
                                (if (= :error (:status loaded*)) loaded*
                                  (open-resume/validate-product req answer
                                                               (:product loaded*) opts)))
                        resolved? (and (map? answer)
                                       (= :accepted (:status check))
                                       (empty? (get-in check
                                               [:answer-delivery
                                                :author-response-defects]))
                                       ;; an unchanged resubmission is not a
                                       ;; correction
                                       (not= (dissoc answer :format-correction)
                                             (dissoc author-answer
                                                     :format-correction)))
                        usable? (and (map? answer)
                                     (= :accepted (:status check)))]
                    {:response response :author-job (contact-job response)
                     :answer answer :check check
                     :resolved? resolved? :usable? usable?}))
                ;; The answer under review: the correction when it resolved
                ;; (or at least produced a valid alternative), else the
                ;; original, whose product-check already accepted.
                review-answer
                (cond
                  (and claim-round (:resolved? claim-round))
                  (:answer claim-round)
                  (and claim-round (:usable? claim-round))
                  (:answer claim-round)
                  :else author-answer)
                review-product-check
                (cond
                  (and claim-round (or (:resolved? claim-round)
                                       (:usable? claim-round)))
                  (:check claim-round)
                  :else product-check)
                review-claim-defects
                (if (and claim-round (:resolved? claim-round))
                  nil
                  (or (and claim-round (:usable? claim-round)
                           (seq (get-in (:check claim-round)
                                        [:answer-delivery
                                         :author-response-defects])))
                      claim-defects))
                reviewer-attempt
                (when (= :accepted (:status review-product-check))
                  (with-provider-retry
                   reviewer
                   (fn []
                     (let [r (reviewer-contact
                              (cond-> {:requisition req
                                       :author-answer review-answer}
                                (seq review-claim-defects)
                                (assoc :claim-defects
                                       (vec review-claim-defects))))]
                       {:response r :answer (handoff/response-map r)}))))
                reviewer-response (some-> reviewer-attempt :result :response)
                reviewed (when reviewer-response
                           (handoff/response-map reviewer-response))
                review-format-normalization
                (handoff/response-normalization reviewed)
                author-format-normalization
                (handoff/response-normalization author-answer)
                ;; An explicit reviewer refusal is a review outcome, not a
                ;; format defect: run adc46631 (2026-10-31) replied with
                ;; {"accepted": false, "accepted-by": null, ...reason}, the
                ;; pin merge copied the nil accepted-by onto the author answer,
                ;; and validate-answer closed it as :answer-reviewer-mismatch.
                ;; The refusal reaches the ledger typed as a review refusal
                ;; with the reviewer's reason preserved.
                review-refusal (when (and (map? reviewed)
                                          (contains? reviewed :accepted)
                                          (not (:accepted reviewed)))
                                 {:status :error
                                  :kind :open-cascade-review-refused
                                  :reviewer reviewer
                                  :reviewer-job (contact-job reviewer-response)
                                  :reason (:reason reviewed)
                                  :requisition-id (:requisition-id req)
                                  :cascade-digest (:cascade-digest req)
                                  :reviewed-reply reviewed})
                ;; Review accepts the author's decisions; it does not author
                ;; a second copy. Mismatched pins retain the original validator
                ;; path, and reviewer identity is still checked there.
                accepted-answer
                (if (and (= (:requisition-id review-answer) (:requisition-id reviewed))
                         (= (:cascade-digest review-answer) (:cascade-digest reviewed))
                         (= (get-in review-answer [:patch :source-digest])
                            (get-in reviewed [:patch :source-digest])))
                  (assoc review-answer :accepted-by (:accepted-by reviewed))
                  reviewed)
                ;; The reviewer of record must acknowledge every stated
                ;; claim defect kind before acceptance counts (row
                ;; CLAIM-MATCHES-FALSE-UNCONSUMED). The acknowledgment is
                ;; retained on the accepted answer and in the delivery
                ;; record; an accepting reply that does not name every kind
                ;; is a typed close, not a ground.
                defect-kinds (vec (distinct (map :kind review-claim-defects)))
                acknowledged
                (when (seq defect-kinds)
                  (vec (distinct
                        (keep (fn [v] (cond (keyword? v) v
                                            (string? v) (keyword v)))
                              (:acknowledged-defects reviewed)))))
                unacknowledged (vec (remove (set acknowledged) defect-kinds))
                defect-acknowledgment
                (when (and (seq defect-kinds)
                           (nil? review-refusal)
                           (map? reviewed)
                           (empty? unacknowledged))
                  {:defects (vec review-claim-defects)
                   :acknowledged-by (:accepted-by reviewed)
                   :acknowledged defect-kinds
                   :claim-correction
                   (when claim-round
                     {:round 1 :limit 1
                      :outcome (if (:resolved? claim-round) :resolved :unresolved)
                      :author-job (:author-job claim-round)})})
                unacknowledged-refusal
                (when (and (seq defect-kinds)
                           (nil? review-refusal)
                           (map? reviewed)
                           (seq unacknowledged))
                  {:status :error
                   :kind :open-cascade-review-defect-unacknowledged
                   :reviewer reviewer
                   :reviewer-job (contact-job reviewer-response)
                   :defects (vec review-claim-defects)
                   :unacknowledged unacknowledged
                   :requisition-id (:requisition-id req)
                   :cascade-digest (:cascade-digest req)
                   :claim-correction
                   (when claim-round
                     {:round 1 :limit 1 :outcome :unresolved
                      :author-job (:author-job claim-round)})})
                ;; One bounded objection round (REVIEW-REFUSAL-NO-FORMATIVE-
                ;; LOOP): when the reviewer's explicit refusal carries a
                ;; nonblank reason, the same author gets the same requisition
                ;; back with the objection verbatim, then the same reviewer
                ;; re-reviews with its first review verbatim — checking only
                ;; that the objection is answered, not a fresh opinion. One
                ;; round at zero click credit (the resume protocol asserts the
                ;; click budget and selection counter are unchanged); a second
                ;; refusal closes the existing typed :open-cascade-review-
                ;; refused carrying {:objection :revision :verdict}. No third
                ;; contact. An explicit refusal WITHOUT a reason keeps the
                ;; direct typed close above.
                objection-round
                (when (and review-refusal (:reason reviewed)
                           (seq (str/trim (str (:reason reviewed)))))
                  (let [objection (:reason reviewed)
                        loader (or (:open-cascade-patch-loader opts) patch-loader)
                        revision-response
                        (revision-author-contact
                         {:requisition req :objection objection :round 1})
                        revision-answer (handoff/response-map revision-response)
                        revision-binding (when revision-answer
                                           (open-resume/validate-author-binding
                                            req revision-answer))
                        revision-delivery (when (= :bound (:status revision-binding))
                                            (patch-delivery/check-delivery
                                             revision-answer))
                        revision-loaded (when (= :delivered (:status revision-delivery))
                                          (open-resume/hot-load! ledger req
                                                                 revision-answer loader))
                        revision-product
                        (when revision-loaded
                          (if (= :error (:status revision-loaded)) revision-loaded
                            (open-resume/validate-product req revision-answer
                                                          (:product revision-loaded) opts)))
                        unchanged? (and (map? revision-answer)
                                        (= (dissoc author-answer :format-correction)
                                           (dissoc revision-answer :format-correction)))
                        revision-ready? (and (not unchanged?)
                                             (= :accepted (:status revision-product)))
                        verdict-response
                        (when revision-ready?
                          (revision-reviewer-contact
                           {:requisition req
                            :author-answer revision-answer
                            :first-review (json/generate-string reviewed)}))
                        verdict (when verdict-response
                                  (handoff/response-map verdict-response))
                        verdict-refusal? (and (map? verdict)
                                              (contains? verdict :accepted)
                                              (not (:accepted verdict)))
                        pins-match? (fn [answer review]
                                      (and (= (:requisition-id answer)
                                              (:requisition-id review))
                                           (= (:cascade-digest answer)
                                              (:cascade-digest review))
                                           (= (get-in answer [:patch :source-digest])
                                              (get-in review [:patch :source-digest]))))
                        verdict-accepts? (and (map? verdict) (:accepted verdict)
                                              (string? (:accepted-by verdict))
                                              (pins-match? revision-answer verdict))
                        refused
                        {:status :error
                         :kind :open-cascade-review-refused
                         :reviewer reviewer
                         :reviewer-job (contact-job (or verdict-response
                                                        reviewer-response))
                         :reason (or (:reason verdict) objection)
                         :requisition-id (:requisition-id req)
                         :cascade-digest (:cascade-digest req)
                         :objection {:reason objection
                                     :review (dissoc reviewed :reason)}
                         :revision (cond
                                     unchanged?
                                     {:status :unchanged
                                      :reason :revision-unchanged
                                      :author-job (contact-job revision-response)}
                                     (= :accepted (:status revision-product))
                                     {:status :submitted
                                      :answer revision-answer
                                      :author-job (contact-job revision-response)}
                                     :else
                                     {:status :invalid
                                      :reason (or (:kind revision-product) :no-answer)
                                      :author-job (contact-job revision-response)})
                         :verdict (cond
                                    unchanged?
                                    {:status :absent :reason :revision-unchanged}
                                    (nil? verdict)
                                    {:status :absent :reason :unparseable-second-review}
                                    :else verdict)
                         :verdict-refused? verdict-refusal?}]
                    {:accepted? verdict-accepts?
                     :objection objection
                     :revision-answer revision-answer
                     :verdict verdict
                     :first-refusal review-refusal
                     :result (if verdict-accepts?
                               (open-resume/handle-error!
                                ledger error author reviewer
                                (assoc revision-answer :accepted-by (:accepted-by verdict))
                                {:cascade-capability-routes (capability-dispatch/routes opts)
                                 :click-budget (:click-budget opts)
                                 :selection-counter (:selection-counter opts)
                                 :patch-loader loader})
                               refused)}))
              ;; One cascade-feedback event for the objection round's
              ;; outcome, through the existing event path (cascade-feedback/
              ;; record!), so the existing pattern-evidence prior readers see
              ;; it: cascade-feedback/pattern-evidence-prior (used by
              ;; cascade-revision's revision scoring and policy's
              ;; attach-pattern-evidence-menu on the selection menu, both via
              ;; construction-metadata's counts). On a second refusal the
              ;; patterns of the held requisition's holes each record one
              ;; :incomplete application. Retention trouble
              ;; is reported on the result, never thrown.
              feedback-event
              (when (and objection-round (:cascade-feedback-path opts))
                (try
                  (let [accepted? (:accepted? objection-round)
                        outcome (if accepted? :objection-resolved
                                    :open-cascade-review-refused)
                        ;; A resolved objection penalises no pattern: the
                        ;; work continues to its own close, which reports it.
                        applications
                        (if accepted?
                          []
                          (mapv (fn [h]
                                  {:pattern (:hole-id h)
                                   :status :incomplete
                                   :evidence {:objection-round {:round 1 :outcome outcome}}
                                   :reinforcement :none})
                                (:holes req)))
                        base {:schema cascade-feedback/receipt-schema
                              :status (if accepted? :verified :refused)
                              :reason (when-not accepted? :open-cascade-review-refused)
                              :run/id (or (:run-id opts) "held-click")
                              :target (:target opts)
                              :cascade-status :provisional-per-run
                              :mission-state {:terminal-outcome outcome}
                              :patterns {:selected (mapv :pattern applications)
                                         :applications applications
                                         :selected-only []
                                         :positive-reinforcement []}
                              :objection-round
                              {:schema :wm/open-cascade-objection-round-v1
                               :round 1 :limit 1 :outcome outcome
                               :objection (:objection objection-round)}
                              :cascade-revision {:status :absent
                                                 :reason :no-mid-run-cascade-revision}
                              :blocker (if accepted?
                                         {:status :absent :reason :objection-resolved}
                                         {:status :present
                                          :kind :open-cascade-review-refused
                                          :stage :cascade-resume
                                          :repair-evidence applications})
                              :artifact {:status :absent
                                         :reason :no-grounded-artifact}}
                        written (cascade-feedback/record!
                                 (:cascade-feedback-path opts)
                                 (assoc base :receipt/id (action-identity/digest base)))]
                    {:status (:status written) :path (:path written)
                     :receipt/id (:receipt/id written) :outcome outcome})
                  (catch Throwable t
                    {:status :retention-failed :error (ex-message t)})))
                result (cond
              (:provider-stop author-attempt)
              ;; PROVIDER-FAIL-4a: the author's contact failed with a
              ;; provider class, one retry with the same request failed with
              ;; a provider class too: the typed provider stop.
              (provider-unavailable-refusal author author-attempt)

              (nil? author-answer)
              (if (and (map? author-response) (contains? author-response :state)
                       (not= "done" (some-> (:state author-response) name)))
                ;; PROVIDER-FAIL-2: the seat was contacted and its job reached
                ;; a non-done terminal state (a provider 429/500, a timeout, a
                ;; cancellation, or a not-contacted designated seat): a failed
                ;; contact, typed apart from an unparseable answer.
                (assoc (contact-refusal author :author :author-job
                                        author-response
                                        (handoff/response-payload author-response))
                       :kind :open-cascade-author-contact-failed)
                {:status :error
                 :kind (if (and correction (= "done" (:state author-response)))
                         :author-response-unparseable
                         :open-cascade-author-answer-invalid)
                 :author author
                 :format-correction correction
                 :parser-error (handoff/response-parse-error author-response)
                 :author-job (contact-job author-response)
                 :answer-evidence
                 (answer-evidence/retain
                  {:raw (handoff/response-payload author-response)
                   :agent author
                   :job-id (contact-job author-response)
                   :defect {:kind :response-unparseable
                            :message (handoff/response-parse-error author-response)}})})

              (not= :bound (:status author-binding))
              (assoc author-binding :author-job (contact-job author-response))

              (not= :delivered (:status delivery))
              (assoc delivery :author-job (contact-job author-response)
                    ;; Injury adf04df0 (2026-10-31): the exact check input
                    ;; (an abbreviated commit descriptor) was consumed by
                    ;; check-delivery and not reachable from the pinned source
                    ;; record, so the later diagnosis refused :cause-scope-unretained. Retain the
                    ;; exact input, typed result and linkage durably at this
                    ;; boundary, content-addressed and append-only. Retention
                    ;; trouble is reported, never thrown into the failure.
                    ;; The canonical store is used only outside test JVMs
                    ;; (-Dfuton2.test-run=true, set by the :test alias); a
                    ;; test passes its own :delivery-failure-evidence-root.
                    :delivery-evidence
                    (delivery-evidence/retain-delivery-failure!
                      (or (:delivery-failure-evidence-root opts)
                          (when-not (= "true" (System/getProperty "futon2.test-run"))
                            delivery-evidence/default-store-root))
                      {:requisition-id (:requisition-id req)
                       :cascade-digest (:cascade-digest req)
                       :author-job (contact-job author-response)
                       :answer author-answer
                       :check delivery}))

              (not= :accepted (:status product-check))
              (assoc product-check :author-job (contact-job author-response))

              (and reviewer-attempt (:provider-stop reviewer-attempt))
              ;; PROVIDER-FAIL-4a: the reviewer's contact failed with a
              ;; provider class twice (see the author branch above).
              (provider-unavailable-refusal reviewer reviewer-attempt)

              (nil? reviewed)
              (if (and (map? reviewer-response) (contains? reviewer-response :state)
                       (not= "done" (some-> (:state reviewer-response) name)))
                ;; PROVIDER-FAIL-2: the reviewer's job reached a non-done
                ;; terminal state -- a failed contact, not an unparseable
                ;; answer (see the author branch above).
                (assoc (contact-refusal reviewer :reviewer :reviewer-job
                                        reviewer-response
                                        (handoff/response-payload reviewer-response))
                       :kind :open-cascade-review-contact-failed)
                {:status :error
                 :kind :open-cascade-review-answer-invalid
                 :reviewer reviewer
                 :reviewer-job (contact-job reviewer-response)
                 :answer-evidence
                 (answer-evidence/retain
                  {:raw (handoff/response-payload reviewer-response)
                   :agent reviewer
                   :job-id (contact-job reviewer-response)
                   :defect {:kind :response-unparseable
                            :message (handoff/response-parse-error reviewer-response)}})})

              (some? review-refusal)
              (if-let [round objection-round]
                (:result round)
                review-refusal)

              (some? unacknowledged-refusal)
              unacknowledged-refusal

              :else
              (open-resume/handle-error!
               ledger error author reviewer
               (cond-> accepted-answer
                 defect-acknowledgment
                 (assoc :claim-defects-acknowledgment defect-acknowledgment))
               {:cascade-capability-routes (capability-dispatch/routes opts)
                :click-budget (:click-budget opts)
                :selection-counter (:selection-counter opts)
                :patch-loader (or (:open-cascade-patch-loader opts)
                                  patch-loader)}))]
              (cond-> result
                (:retry-note author-attempt)
                (assoc :provider-retry (:retry-note author-attempt))
                (and (nil? (:retry-note author-attempt))
                     (:retry-note reviewer-attempt))
                (assoc :provider-retry (:retry-note reviewer-attempt))
                (and objection-round (:accepted? objection-round))
                (assoc :objection-round
                       {:round 1
                        :objection (:objection objection-round)
                        :verdict (:verdict objection-round)})
                feedback-event (assoc :cascade-feedback-event feedback-event)
                correction (assoc :author-format-correction correction)
                author-format-normalization
                (assoc :author-format-normalization author-format-normalization)
                review-format-normalization
                (assoc :review-format-normalization review-format-normalization)
                (and correction (:answer-delivery result))
                (assoc-in [:answer-delivery :format-correction] correction)
                (and correction (get-in result [:result :answer-delivery]))
                (assoc-in [:result :answer-delivery :format-correction] correction)
                (and claim-round (:answer-delivery result))
                (assoc-in [:answer-delivery :claim-correction]
                          {:round 1 :limit 1
                           :outcome (if (:resolved? claim-round) :resolved :unresolved)
                           :author-job (:author-job claim-round)})
                (and claim-round (get-in result [:result :answer-delivery]))
                (assoc-in [:result :answer-delivery :claim-correction]
                          {:round 1 :limit 1
                           :outcome (if (:resolved? claim-round) :resolved :unresolved)
                           :author-job (:author-job claim-round)})
                (and defect-acknowledgment (:answer-delivery result))
                (assoc-in [:answer-delivery :claim-defects-acknowledgment]
                          defect-acknowledgment)
                (and defect-acknowledgment (get-in result [:result :answer-delivery]))
                (assoc-in [:result :answer-delivery :claim-defects-acknowledgment]
                          defect-acknowledgment))))))))

(defn production-defaults
  "Build the report-backed functions for one production invocation."
  [opts]
  (let [injury-authority (or (:meta-injury-authority opts)
                             (injury-store/load-authority
                              (or (:meta-injury-root opts)
                                  injury-store/default-root)))
        click-availability (observe-ordinary-click-budget opts)
        meta-observation (or (:meta-field-observation opts)
                             (when injury-authority
                               (meta-field/observe
                                {:catalog-path meta-field/default-algorithm-catalog
                                 :click-availability click-availability
                                 :injury-authority injury-authority})))
        opts (cond-> opts
               meta-observation
               (assoc :meta-field-observation meta-observation
                      :meta-field-source-pin (:source-pin meta-observation)))]
    {:factorized-preference (or (:factorized-preference opts)
                                (preference-registry/load!))
     :ticket-readiness-refresh
     (or (:ticket-readiness-refresh opts)
         (fn [runner-opts]
           (ticket-readiness-refresh-config (merge opts runner-opts))))
     :refresh-required? true
     ;; Stop before dispatch when a selection merely names machinery that this
     ;; click did not exercise. The stop is inside the restartable selection
     ;; phase, so a hot repair followed by :retry reruns the decision.
     :require-loop-node-exercise? true
     :refresh-fn (fn []
                   (let [mission-freshness (mission-registry/refresh-mission-substrate!)]
                     (cv/maybe-refresh!)
                     {:freshness mission-freshness}))
     :selected-target-reading-fn
     (fn [runner-opts judgement]
       ;; The runner mints :registered-run/job-ledger after production-defaults
       ;; is built. Construct the Agency answer port here, from the merged live
       ;; options, or dispatch! refuses before it can create the author job.
       (let [live-opts (merge opts runner-opts)
             answer-fn (or (:selected-target-reading-answer-fn live-opts)
                           (designated-author-answer-fn
                            live-opts selected-target-reading/prompt))
             chosen-need (selected-target-reading/selected-need judgement)]
         (when chosen-need
           (selected-target-reading/repair!
            (assoc live-opts :answer-fn answer-fn
                   :run-record-dir (or (:run-record-dir live-opts) runner/default-run-record-dir)) judgement))))
     :occurrence-square-authoring-fn
     (fn [runner-opts judgement]
       (let [live-opts (merge opts runner-opts)
             answer-fn (or (:occurrence-square-answer-fn live-opts)
                           (designated-agent-answer-fn
                            live-opts (:author live-opts)
                            square-authoring/prompt "brief"))]
         (square-authoring/repair!
          (assoc live-opts :answer-fn answer-fn)
          judgement)))
     ;; Unlike the target-reading phase, this phase receives only REQUEST.
     ;; Delay construction of its contact port until the runner has added its
     ;; run-local ledgers, and make that late binding explicit.
     ;; PC-R2' b0-3: the want-recruitment reader, contacted the way the
     ;; operator-focus reader is (designated seat, brief, no fallback seat).
     ;; operator-focus/reader-prompt is the plain prompt + format-correction
     ;; text that read-recruitment!'s request needs.
     ;; PC-R2' b0-4: the want path's square author, built as
     ;; :occurrence-square-authoring-fn builds it.
     :want-square-author-builder
     (fn [runner-opts]
       (let [live-opts (merge opts runner-opts)]
         (designated-agent-answer-fn live-opts (:author live-opts)
                                     square-authoring/prompt "brief")))
     :cascade-test-reader-builder
     (fn [runner-opts]
       (let [live-opts (merge opts runner-opts)
             contact (designated-agent-answer-fn
                      live-opts (:reviewer live-opts)
                      (fn [issued] (:prompt issued)) "brief")]
         (fn [prompt]
           (let [issued {:target "war-machine/cascade-tie-observation"
                         :kind :cascade-discriminating-observation
                         :request-id (action-identity/digest prompt)
                         :prompt prompt}
                 answer (contact issued)]
             (if (= "done" (some-> (:state answer) name))
               {:status :ok :raw (:text answer) :job-id (:job-id answer)
                :reader-seat (:seat answer)}
               {:status :refused :reason :designated-reader-unavailable
                :answer answer})))))
     :cascade-observation-intent-builder
     (fn [runner-opts]
       (let [live-opts (merge opts runner-opts)]
         (fn [intent]
           (let [prior (some (fn [event]
                               (when (= (:dispatch/id intent)
                                        (get-in event [:payload :intent :dispatch/id]))
                                 event))
                             (replay-progress/read-events live-opts))]
             (if prior
               {:path (.getCanonicalPath (replay-progress/progress-file live-opts))
                :sequence (:sequence prior) :sha256 (:sha256 prior)
                :already-persisted? true}
               (some-> (replay-progress/record!
                        live-opts
                        {:kind :persisted-intent
                         :milestone :cascade-discriminating-observation
                         :intent intent})
                       (assoc :already-persisted? false)))))))
     :want-recruitment-contact-builder
     (fn [runner-opts seat]
       (designated-agent-answer-fn (merge opts runner-opts) seat
                                   operator-focus/reader-prompt "brief"))
     :scan-render-fn wm/render-war-machine
     :effective-run-configuration-fn wm/effective-run-configuration
     :mode-flags-fn wm/arena-mode-flags}))

(declare run-ordinary-opportunity-with-task!)
(declare run-ordinary-opportunity-impl!)

(def ^:private stopping-no-task-cases
  "Outcome cases whose cause is work exhausted (RefusalLegality.NoTask
  stopping): the field is empty, every policy predicts stopping, or eq. 11's
  posterior mass falls on stopping. Each is a legal loop stop iff the
  retained scored field is empty (stoppingWins_loopStop_iff), else a
  debugger error (stoppingWins_with_work_is_debuggerError)."
  #{:empty-field :all-policies-predict-stopping :eq11-stopping})

(defn- no-task-cause
  "The cause of a no-task selection, read from OUTCOME's :case and checked
  against the eq. 11 action the selection recorded
  ([:policy-posterior :action]). An eq. 11 case whose recorded action is
  missing or disagrees with it, or a case this runtime does not know, is returned as
  :no-task-cause-conflict / :no-task-cause-unknown (debugger errors)."
  [selection outcome]
  (let [case-k (:case outcome)
        action (get-in selection [:policy-posterior :action])
        tie? (= :tie (:abstain action))
        stop? (and (map? action) (not (:abstain action)) (= :stop (:task action)))]
    (cond
      ;; An eq. 11 case must carry its recorded action: a nil carrier is
      ;; absent, not agreement (claude-32 review of 78bbfb6c8).
      (and (= :eq11-tie case-k) (not tie?))
      {:case :no-task-cause-conflict :outcome-case case-k :action action}
      (and (= :eq11-stopping case-k) (not stop?))
      {:case :no-task-cause-conflict :outcome-case case-k :action action}
      (or (= :eq11-tie case-k) (contains? stopping-no-task-cases case-k))
      {:case case-k}
      :else
      {:case :no-task-cause-unknown :outcome-case case-k})))

(defn- work-exhausted-refusal
  "The refusal disposition for a selection that returned no task, by cause
  (mathlib4 RefusalLegality.noTaskRefusal). A stopping cause is checked as
  work exhausted through refusal-legality/loop-stop-legal? and :case names
  the real cause; the evidence kind stays :work-exhausted, the kind
  loop-stop-legal? and the Lean read. An eq. 11 tie is a debugger error on
  any field and never goes through loop-stop legality (tie_is_debuggerError).
  OUTCOME defaults to the selection's own :outcome, else :empty-field (the
  runtime's default when select recorded none)."
  ([selection]
   (work-exhausted-refusal selection
                           (or (:outcome selection) {:status :abstained :case :empty-field})))
  ([selection outcome]
   ;; Present means a retained vector: the runtime copies
   ;; (:outer-score/admitted selection), so a missing scorer list arrives as
   ;; the key with nil, which is "carrier absent", not an empty field.
   (let [present? (vector? (:outer-field/admitted selection))
         scored-field (:outer-field/admitted selection)
         {case-k :case :as cause} (no-task-cause selection outcome)]
     (if (contains? stopping-no-task-cases case-k)
       (let [evidence {:kind :work-exhausted :scoredField scored-field}]
         {:disposition (if (and present? (refusal-legality/loop-stop-legal? evidence))
                         :loop-stop
                         :debugger-error)
          :case case-k
          :evidence evidence})
       {:disposition :debugger-error
        :case case-k
        :evidence (cond-> {:kind case-k :scoredField scored-field}
                    (= :eq11-tie case-k) (assoc :tasks (:tasks outcome) :mass (:mass outcome))
                    (not= :eq11-tie case-k) (merge (dissoc cause :case)))}))))

(def legal-terminal-exclusion-reasons
  "Reasons whose removal is a legal terminal under RefusalLegality.nextField.
  Requiring every emptying exclusion to be in this set is stricter than
  loopStopLegal: missing ingest or relation evidence remains a debugger error."
  #{:c1-already-satisfied :c3-harm-declined})

(def exhausted-registry-status-classes
  "Registry status-classes that make a non-open member DONE or gated on the
  operator (H-wm-ladder-lucy-handoff-2026-11-13 package 2): the pinned scope
  holds no machine-selectable work. :draft is deliberately absent: a WATCH or
  FINDING mission is neither done nor operator-gated, and an empty field
  explained only by drafts stays a debugger question."
  #{:complete :inactive :operator-gated})

(defn- registry-exhausted-empty-field? [observation]
  ;; Click 5 of the Lucy loop run: 09 and 10 DONE, 08 gated on Joe. Giraffe
  ;; and the registry enumerate nothing, so no exclusion row exists to carry
  ;; the legality; the exhaustion is legible only in :registry/non-open.
  (let [non-open (:registry/non-open observation)]
    (and (vector? non-open)
         (seq non-open)
         (every? #(contains? exhausted-registry-status-classes
                             (:status-class %))
                 non-open))))

(defn- legal-terminal-empty-field? [observation failure-data]
  (let [excluded (into (vec (:outer-field/excluded observation))
                       (:outer-score/excluded failure-data))]
    (and (= [] (:outer-score/admitted failure-data))
         (or (and (seq excluded)
                  (every? #(contains? legal-terminal-exclusion-reasons (:reason %))
                          excluded))
             ;; No exclusion row at all is legal only when the whole
             ;; non-open population is DONE or gated on the operator; an
             ;; empty pass over an unexplained population stays a fault.
             (and (= [] excluded)
                  (registry-exhausted-empty-field? observation))))))

(defn- missions-giraffe-manifest? [manifest]
  (let [edge-path (get-in manifest [:sources :edges :path])]
    (and (string? edge-path)
         (boolean (re-find #"(^|/)holes/missions/" edge-path))
         (not (contains? (:sources manifest) :tickets-index)))))

(defn- giraffe-verifier [opts]
  (try
    (requiring-resolve 'futon3c.giraffe.run/verify-run)
    (catch Exception e
      (if (:preclick/preview? opts)
        (throw (ex-info "Preview cannot resolve the production Giraffe verifier"
                        {:kind :preview-environment
                         :component :futon3c.giraffe.run/verify-run
                         :exception-class (.getName (class e))}
                        e))
        nil))))

(defn- verified-giraffe-run? [opts dir]
  (try
    (let [manifest-file (io/file dir "manifest.edn")
          manifest (when (.isFile manifest-file)
                     (edn/read-string (slurp manifest-file)))
          verify-run (giraffe-verifier opts)]
      (and verify-run (missions-giraffe-manifest? manifest)
           (:ok? (verify-run dir))))
    (catch clojure.lang.ExceptionInfo e
      (if (= :preview-environment (:kind (ex-data e))) (throw e) false))
    (catch Exception _ false)))

(defn- find-unpinned-giraffe-run [opts]
  (if-let [explicit (:outer/giraffe-run-dir opts)]
    (when (verified-giraffe-run? opts (io/file explicit)) (io/file explicit))
    (let [root (io/file (or (:outer/giraffe-root opts) default-giraffe-root))]
      (when (.isDirectory root)
        (->> (.listFiles root)
             (filter #(.isDirectory ^java.io.File %))
             (sort-by #(.getName ^java.io.File %) (fn [a b] (compare b a)))
             (some #(when (verified-giraffe-run? opts %) %)))))))

(defn- giraffe-run-pin
  "The Giraffe run a loop run is pinned to, if any.  A loop launch records
  the run id and, for a scoped run, its `--only` member list in the loop's
  state tree (data/wm-click-loop/giraffe-pin.edn) — outside the source
  tree, so a repair commit to the code cannot change it.  Explicit opts win
  for direct callers and tests; a missing or unreadable pin file means no
  pin, and behaviour is exactly the unpinned one."
  [opts]
  (or (:outer/giraffe-pin opts)
      (let [f (io/file (or (:outer/giraffe-pin-path opts)
                           (data-paths/path "wm-click-loop" "giraffe-pin.edn")))]
        (when (.isFile f)
          (try (edn/read-string (slurp f))
               (catch Exception _ nil))))))

(defn- find-giraffe-run [opts]
  (if-let [pin (giraffe-run-pin opts)]
    (let [found (find-unpinned-giraffe-run opts)]
      (when-let [state (:preclick/giraffe-pin-state opts)]
        (reset! state {:pinned-run (:run-id pin)
                       :newest-verified-run (some-> found .getName)
                       :status (cond (nil? found) :no-verified-run
                                     (= (:run-id pin) (some-> found .getName)) :match
                                     :else :stale)}))
      (cond
        (nil? found) nil
        ;; The pinned run is never silently swapped in for the found one and
        ;; no fallback past this refusal exists, so a repair that widens the
        ;; lookup (the 8a0cb58c2 move: reject the scoped run, fall back to a
        ;; full-population pass) is stopped here, before the run is read.
        (not= (:run-id pin) (.getName ^java.io.File found))
        (throw (ex-info (str "giraffe run not pinned: pinned " (:run-id pin)
                             ", found " (.getName ^java.io.File found))
                        {:kind :giraffe-run-not-pinned
                         :pinned-id (:run-id pin)
                         :found-id (.getName ^java.io.File found)
                         :pinned-only-ids (:only-ids pin)}))
        :else found))
    (let [found (find-unpinned-giraffe-run opts)]
      (when-let [state (:preclick/giraffe-pin-state opts)]
        (reset! state {:pinned-run nil
                       :newest-verified-run (some-> found .getName)
                       :status :unpinned}))
      found)))

(defn refresh-giraffe-pin!
  "Admission operation: pin the WM client to Giraffe's newest verified
  missions-field publication. This does not drive Giraffe and is deliberately
  separate from preview-author-reach, which remains write-free."
  [opts]
  (let [found (find-unpinned-giraffe-run (dissoc opts :outer/giraffe-pin))]
    (when-not found
      (throw (ex-info "No verified Giraffe publication to pin"
                      {:kind :no-verified-giraffe-run})))
    (let [manifest (edn/read-string (slurp (io/file found "manifest.edn")))
          target (io/file (or (:outer/giraffe-pin-path opts)
                              (data-paths/path "wm-click-loop" "giraffe-pin.edn")))
          tmp (io/file (.getParentFile target)
                       (str "." (.getName target) "." (UUID/randomUUID) ".tmp"))
          pin {:run-id (.getName ^java.io.File found)
               :only-ids (vec (or (get-in manifest [:invocation :only-ids]) []))
               :recorded-at (str (Instant/now))
               :chosen-by :qualified-click-admission}]
      (io/make-parents target)
      (spit tmp (str (pr-str pin) "\n"))
      (Files/move (.toPath tmp) (.toPath target)
                  (into-array StandardCopyOption
                              [StandardCopyOption/ATOMIC_MOVE
                               StandardCopyOption/REPLACE_EXISTING]))
      {:schema :wm/giraffe-pin-refresh-v1
       :status :recorded :pin pin :path (.getCanonicalPath target)})))

(def trial-refusal-outcomes
  "R14 piece 5g: the outer-selection refusals a trial raises. For these the
  refusal result's :outcome is the reason keyword; every other refusal's
  :outcome is :outer-selection-refused (outer-selection-refusal)."
  #{:trial-complete-unclosed :trial-open-at-click-1-write
    :trial-scoring-inputs-absent :trial-g-absent})

(defn- outer-selection-refusal
  "Every outer refusal carries an :outcome, so the serving runner never
  records :unknown for it (rehearsal defect D5): a trial refusal's outcome is
  its reason, any other refusal's is :outer-selection-refused.  A plain
  exception has no typed ex-data, so retain its class and message as incident
  evidence instead of replacing the only diagnosis with an empty map."
  [e]
  (let [data (ex-data e)
        reason (or (:kind data) :outer-selection-failed)
        details (if data
                  (dissoc data :kind)
                  {:exception/class (.getName (class e))
                   :exception/message (or (ex-message e) (str e))})]
    {:absent :outer-selection-refused
     :reason reason
     :details details
     :outcome (if (contains? trial-refusal-outcomes reason)
                reason
                :outer-selection-refused)}))

(def trial-awaiting-ending-reasons
  "Deferral reasons (outer_pending_observation `defer`) that waiting clears:
  click t-1's run is still running, or its completion or record is not
  yet written."
  #{:run-in-flight :run-completion-absent :run-record-absent})

(def trial-ending-unrecoverable-reasons
  "Deferral reasons that cannot clear by waiting. Piece 5h discharges them
  before this outcome is reached (outer-state/discharge-absent-ending,
  whose absent-ending-reasons is this set); :trial-ending-unrecoverable
  remains for a pending 5h refuses to discharge (run id mismatch, missing
  abandonment or classification evidence)."
  #{:run-abandoned :terminal-ending-class-absent})

(defn trial-deferred-outcome
  "R14 piece 5g (claude-32 Q1): the outcome of a click t whose learning is
  deferred, a closed case on the learning :reason. Waiting clears
  :trial-awaiting-ending; :trial-ending-unrecoverable is what is left of
  these two reasons after 5h's discharge refuses; every other reason -- ambiguous, tampered, unreadable,
  identity-mismatch, pin-unavailable, classification-invalid,
  stream-unreadable, :previous-giraffe-run-absent, and any reason not
  listed -- is :trial-ending-defect."
  [reason]
  (cond
    (contains? trial-awaiting-ending-reasons reason) :trial-awaiting-ending
    (contains? trial-ending-unrecoverable-reasons reason) :trial-ending-unrecoverable
    :else :trial-ending-defect))

(defn- outer-selection-failure
  "Stop an attached outer-selection refusal before projecting it to absence.
  Retry resolves the implementation Var again, so a namespace reload made
  while stopped supplies the next attempt rather than a stale closure."
  [opts throwable]
  (if-not (and (not (:preclick/preview? opts))
               (debugger/attached?)
               (debugger/stoppable-failure? throwable)
               (nil? (some-> opts :selection-record/decided deref)))
    (outer-selection-refusal throwable)
    (let [{:keys [action value]}
          (debugger/await-restart!
           (assoc (select-keys opts [:attempt-id :opportunity-id])
                  :run-id (:run-id opts)
                  :phase :outer-selection
                  :nano-time-fn (:nano-time-fn opts)
                  :debugger-dwell-ledger (:debugger-dwell/state opts))
           throwable)]
      (case action
        :retry ((var-get #'run-ordinary-opportunity-impl!) opts)
        (:continue :use-value) value
        :abort (do
                 (debugger/discharge! throwable)
                 (outer-selection-refusal throwable))))))

(defn- pending-run-ending [opts run-id]
  (pending-observation/observe
   (or (:run-record-dir opts) runner/default-run-record-dir) run-id))

(defn- placement-store-dir [opts]
  (or (:placement/source-store-dir opts) (str (data-paths/path "wm-runs"))))

(defn- file-sha256 [file]
  (when (.isFile (io/file file))
    (action-identity/sha256 (slurp (io/file file)))))

(defn- git-placement-source
  "Find EXPECTED in the last 200 versions of PATH and materialize those exact
   bytes in the content-addressed placement store."
  [path expected store-dir]
  (try
    (let [parent (.getParentFile (io/file path))
          root (str/trim (:out (shell/sh "git" "-C" (.getPath parent)
                                        "rev-parse" "--show-toplevel")))
          rel (.toString (.relativize (.toPath (io/file root)) (.toPath (io/file path))))
          commits (str/split-lines
                   (:out (shell/sh "git" "-C" root "log" "-n" "200" "--format=%H" "--" rel)))]
      (some (fn [commit]
              (let [shown (shell/sh "git" "-C" root "show" (str commit ":" rel))]
                (when (and (zero? (:exit shown))
                           (= expected (action-identity/sha256 (:out shown))))
                  (let [retained (io/file (doto (io/file store-dir) .mkdirs)
                                          (str expected ".placement-source"))]
                    (spit retained (:out shown))
                    {:path (.getCanonicalPath retained) :resolution :git-history
                     :commit commit}))))
            commits))
    (catch Exception _ nil)))

(defn- resolve-placement-source [opts source]
  (when-let [expected (:sha256 source)]
    (let [store-dir (placement-store-dir opts)
          retained (or (:retained-path source)
                       (.getPath (io/file store-dir (str expected ".placement-source"))))]
      (cond
        (= expected (file-sha256 retained))
        {:path retained :resolution :retained-store}

        (= expected (file-sha256 (:path source)))
        {:path (:path source) :resolution :current-path}

        :else (git-placement-source (:path source) expected store-dir)))))

(defn- replay-placements [opts pinned]
  (let [pinned-sources (select-keys pinned [:tsv :classes])
        resolved (into {} (keep (fn [[kind source]]
                                  (when-let [r (resolve-placement-source opts source)]
                                    [kind r]))) pinned-sources)
        required (into #{} (keep (fn [[kind source]] (when (:sha256 source) kind))) pinned-sources)]
    (if-not (= required (set (keys resolved)))
      ;; PlacementReplay.scored_means_pinned_or_absent: after bounded recovery
      ;; exhausts, score the explicit absence branch rather than substituting
      ;; current bytes or preserving an immortal pending.
      {:status :absent :reason :placement-source-unavailable :rows {}
       :source (merge pinned-sources {:resolution :typed-absence})}
      (let [paths (merge (assoc placement-adapter/default-paths :classes nil)
                         (into {} (map (fn [[kind r]] [kind (:path r)])) resolved))
            loaded (placement-adapter/load-placements paths)]
        (assoc loaded :source (merge (:source loaded)
                                     {:resolution (into {} (map (fn [[k r]] [k (dissoc r :path)]) resolved))}))))))

(def ^:dynamic *placement-replay-opts* {})

(defn- previous-giraffe-observation [current-dir makeup pending]
  (let [run-id (:giraffe/run-id pending)
        previous-dir (when run-id (io/file (.getParentFile (io/file current-dir)) run-id))]
    (when (and previous-dir (.isDirectory previous-dir))
      (let [observation (outer-observation/giraffe-field previous-dir makeup)]
        (when (= run-id (:giraffe/run-id observation))
          (let [focus-check (when-let [pin (get-in pending [:selection :focus/source :manifest])]
                              (area-focus/verify-pin pin))]
            (if (:deferred focus-check)
              focus-check
          ;; R32 / DarkTower.WarMachine.PlacementReplay / R32-b: replay is a
          ;; second observation site. It must use the placement bytes pinned by
          ;; the selection, never silently substitute today's default source.
          (if-let [pinned (get-in pending [:selection :placement/source])]
            (if (not= :pinned (:status pinned))
              (placement-adapter/annotate
               observation
               {:status :absent :rows {}
                :source (select-keys pinned [:tsv :classes])
                :reason (or (:reason pinned) :no-pinned-source)})
              (placement-adapter/annotate observation (replay-placements *placement-replay-opts* pinned)))
            (placement-adapter/annotate
             observation
             {:status :absent :rows {} :source {}
              :reason :no-pinned-source})))))))))

(defn- ready-targets [observation]
  (into #{} (comp (filter #(= :ready (get-in observation [:facts (:target %) :status])))
                   (map :target))
        (:field observation)))

(defn- ready-gain [before current selected-target]
  ;; Joe, 2026-10-28: gain is observed only after the selected item closes in
  ;; a later Giraffe run.  While it remains open the observation is :none.
  (if (some #(= selected-target (:target %)) (:field current))
    :none
    (case (count (set/difference (ready-targets current)
                                 (ready-targets before)))
      0 :none
      1 :one
      :several)))

(defn- learning-observation [pending previous]
  (let [selection (:selection pending)
        selected-target (get-in selection [:selection :selected :target])
        selected-relation (:selected-relation selection)]
    (assoc previous
           :focus (:focus selection)
           :relation (fn [_ target]
                       (when (= selected-target target) selected-relation)))))

(defn- resolve-pending-learning [opts makeup state current-dir current-observation]
  (if-let [pending (:pending state)]
    (let [ending (pending-run-ending opts (:run-id pending))]
      (if-not (= :ready (:status ending))
        (merge {:status :deferred :state state :reason (:reason ending)}
               (select-keys ending [:run-id :classification-absence
                                    :classification-provenance
                                    :abandonment-evidence]))
        (if-let [previous (binding [*placement-replay-opts* opts]
                            (previous-giraffe-observation current-dir makeup pending))]
          (if-let [reason (:deferred previous)]
            {:status :deferred :state state :reason reason
             :placement-source (select-keys previous [:pinned :loaded])}
            (let [selected-target (get-in pending [:selection :selection :selected :target])
                  gain (ready-gain previous current-observation selected-target)
                  consumed (outer-state/consume-observation
                            makeup state pending
                            (learning-observation pending previous)
                            (assoc ending :observed-gain gain))]
              (assoc consumed :ending-class (:ending-class ending) :observed-gain gain
                     :placement-source (:placement/source previous))))
          {:status :deferred :state state :reason :previous-giraffe-run-absent})))
    {:status :none :state state}))

(defn- with-opened-trial
  "R14 piece 5f: STATE with the trial SELECTION opens (task-trial/open-trial,
  T = outer-select/max-chain-depth, trial id RUN-ID) as :outer/trial, for
  the click-1 write and the reselection write. The selection is the one
  that write pins as :pending, so after a reselection the trial's
  :opened-by :selection-sha is the replacement's. Each task policy also
  pins its scoring inputs (piece 5g): the facts and the per-benefit R1 view
  its click-1 score call read, as select returned them on the selection
  (:policy-scoring-inputs, claude-32 Q4) -- R1 is not resolved again here.
  A selection that enacts no task opens none.

  A click-1 write never meets an open trial: a click at an open trial takes
  the click-t branch (piece 5g) before select, and a complete one is closed
  first (piece 6). A state that still holds one here throws typed
  :trial-open-at-click-1-write (claude-32), never replaces or keeps it."
  [state selection run-id]
  (when (contains? state :outer/trial)
    (throw (ex-info "Outer selection refused: trial-open-at-click-1-write"
                    {:kind :trial-open-at-click-1-write
                     :trial-id (get-in state [:outer/trial :trial-id])
                     :epoch (get-in state [:outer/trial :epoch])
                     :run-id run-id})))
  (if-let [trial (task-trial/open-trial selection {:T outer-select/max-chain-depth
                                                   :run-id run-id})]
    (assoc state :outer/trial
           (update trial :policies
                   (fn [ps] (mapv (fn [p]
                                    (let [inputs (get-in selection [:policy-scoring-inputs (:id p)])]
                                      (cond-> p
                                        (and inputs (not= policy-f/stopping-id (:id p)))
                                        (assoc :scoring-inputs inputs))))
                                  ps))))
    state))

(defn- open-incomplete-trial
  "The state's :outer/trial when it is open and not complete: the click is
  a click t >= 2 of it (piece 5g)."
  [state]
  (let [tr (:outer/trial state)]
    (when (and (map? tr) (nil? (task-trial/complete-reason tr)))
      tr)))

(defn- trial-refuse! [kind data]
  (throw (ex-info (str "Trial click refused: " (name kind)) (assoc data :kind kind))))

(defn- trial-g-at-t
  "R14 piece 5g: G at click t = (:epoch TRIAL) for every policy, over the
  epochs t..T from the belief conditioned on the endings observed at 1..t-1
  (selection-remaining-g/remaining-g). Each task policy is scored in its own
  context, rebuilt from its pinned :scoring-entry and :scoring-inputs with
  the makeup's interpretations: live select scores once per benefit, and an
  entry's G does not depend on which entries share its call
  (outer-select/one-benefit-score). Stopping is scored in the first task
  policy's context, as select's abstention is the first call's stopping.
  Returns {:g-at-t {id G} :by-policy {id remaining-g result}}; refuses
  :trial-scoring-inputs-absent (a policy without pinned inputs, or a pick
  its scoring context reads that has no pinned R1, with :policy and :pick)
  and :trial-g-absent."
  [makeup trial]
  (let [t (:epoch trial)
        interps (merge selection-g/interpretations (:task-selection-interpretations makeup))
        stopping? #(= policy-f/stopping-id (:id %))
        tasks (vec (remove stopping? (:policies trial)))
        ctx-of (fn [p]
                 (let [{:keys [facts r1]} (:scoring-inputs p)]
                   (when-not (and (map? (:scoring-entry p)) (map? facts) (map? r1))
                     (trial-refuse! :trial-scoring-inputs-absent {:policy (:id p)}))
                   ;; A pick with no pinned R1 refuses typed, naming the
                   ;; policy and the pick (claude-32): score is never handed
                   ;; a nil reading.
                   (selection-g/scoring-context
                    [(:scoring-entry p)] facts interps
                    (fn [pick]
                      (if (contains? r1 pick)
                        (get r1 pick)
                        (trial-refuse! :trial-scoring-inputs-absent
                                       {:policy (:id p) :pick pick})))
                    (:a-counts trial))))
        _ (when (empty? tasks) (trial-refuse! :trial-scoring-inputs-absent {:policy nil}))
        first-ctx (ctx-of (first tasks))
        g-of (fn [ctx p]
               (get-in (remaining-g/remaining-g ctx (assoc trial :policies [p]) t)
                       [:by-policy (:id p)]))
        by-policy (into {} (map (fn [p] [(:id p) (g-of (if (stopping? p) first-ctx (ctx-of p)) p)]))
                        (:policies trial))]
    (when-let [bad (seq (remove #(= :scored (:status (val %))) by-policy))]
      (trial-refuse! :trial-g-absent {:epoch t :policies (mapv key bad)}))
    {:g-at-t (into {} (map (fn [[id r]] [id (:G r)])) by-policy)
     :by-policy by-policy}))

(defn- recordable-choice
  "CHOICE with each policy's F written as the trial writes it: an infinite F
  (a policy under which an observed ending had probability 0) is :infinite,
  not ##Inf, which action-identity digests refuse (the pending selection is
  digested at consumption)."
  [choice]
  (update choice :terms
          (fn [ts] (into {} (map (fn [[id tm]]
                                   [id (update tm :F #(if (and (double? %) (Double/isInfinite %))
                                                        :infinite %))]))
                         ts))))

(defn- trial-choice-input-digest
  "The click-t choice situation (previous-run/selection-predecessor reads
  :sha256): trial, epoch, F, G at t, the enactable actions and the focus."
  [trial choice focus]
  (let [covers {:trial-id (:trial-id trial) :epoch (:epoch choice)
                :F (into (sorted-map-by #(compare (pr-str %1) (pr-str %2)))
                         (map (fn [[id tm]] [id (:F tm)])) (:terms choice))
                :G-at-t (into (sorted-map-by #(compare (pr-str %1) (pr-str %2)))
                              (map (fn [[id tm]] [id (:G tm)])) (:terms choice))
                :enactable (:enactable-actions choice)
                :focus focus}]
    {:sha256 (action-identity/digest covers) :covers covers}))

(defn- close-or-refuse-trial
  "R14 piece 6, before select: with learning not deferred, a complete
  :outer/trial is closed (outer-state/close-complete-trial; the state the
  click writes carries the closed-trial receipt). A complete trial still
  open after that (deferred learning: this click writes no state) refuses
  :trial-complete-unclosed, so a complete trial never falls through to
  select. Returns the close result {:status :closed|:none :state ...}."
  [state learning]
  (let [closing (if (= :deferred (:status learning))
                  {:status :none :state state}
                  (outer-state/close-complete-trial state))]
    (when-let [reason (task-trial/complete-reason (:outer/trial (:state closing)))]
      (throw (ex-info "Outer selection refused: trial-complete-unclosed"
                      {:kind :trial-complete-unclosed
                       :trial-id (get-in state [:outer/trial :trial-id])
                       :complete-reason reason
                       :learning-status (:status learning)})))
    closing))

(defn- new-run-id []
  (str (subs (str (Instant/now)) 0 10) "-" (UUID/randomUUID)))

(defn reading-reselection-port
  "One click-local reselection: score the unchanged field, forbidding the
  refused target only at the minimum. Retain the refusal and its digest; never
  turn a reading refusal into a task exclusion or an altered field partition."
  ([makeup state observation initial-selection selection-state persist-pending!]
   (reading-reselection-port makeup state observation initial-selection selection-state persist-pending!
                             (fn [& _] nil)))
  ([makeup state observation initial-selection selection-state persist-pending! retain-decision!]
  (let [used? (atom false)]
    (fn [refusal]
      (when (compare-and-set! used? false true)
        (let [row {:target (:target refusal) :reason (:kind refusal)
                   :pin (action-identity/digest refusal) :receipt refusal}
              forbidden (conj (vec (:forbidden initial-selection)) row)
              observation (assoc observation :forbidden (set (map :target forbidden))
                                             :forbidden-evidence forbidden)
              reselection {:limit 1 :used 1 :previous-selection initial-selection
                           :refusals [refusal]}]
          (try
            (let [result (outer-select/select makeup state observation)
                  target (get-in result [:selection :selected :target])
                  retained (-> (merge initial-selection result)
                               (update :selection #(some-> % (dissoc :candidates)))
                               (assoc :reading-reselection reselection
                                      ;; Reselection changes the target after
                                      ;; the initial selection was annotated.
                                      ;; Rebind provenance to the replacement;
                                      ;; never retain the old target's source
                                      ;; or silently drop the new one.
                                      :selected-source
                                      (get-in observation [:source-by-target target])
                                      :selected-relation ((:relation observation) (:focus observation) target)))]
              (let [ref (retain-decision! retained {:status :chosen :class (:chosen-class retained) :pick target}
                                          {:kind :reader-refusal :target (:target row) :pin (:pin row)})]
                (persist-pending! retained)
                (reset! selection-state (cond-> {:task {:id target} :outer/selection retained}
                                          ref (assoc :selection-record ref))))
              {:target target :selection retained})
            (catch clojure.lang.ExceptionInfo e
              (let [data (ex-data e)
                    retained (-> (merge (dissoc initial-selection :selection :cascade-id :cascade-index :cascade-digest :chosen-class :prediction)
                                         (:selection-evidence data))
                                 (assoc :forbidden forbidden :status :refused :reason (:kind data)
                                        :reading-reselection (assoc reselection :status :refused :reason (:kind data))))]
                (let [ref (retain-decision! retained {:status :refused :kind (:kind data) :detail data}
                                          {:kind :reader-refusal :target (:target row) :pin (:pin row)})]
                  (reset! selection-state (cond-> {:task nil :outer/selection retained}
                                            ref (assoc :selection-record ref))))
                (throw e))))))))))

(defn- selection-context [opts]
  (let [opts (cond-> opts
               (not (:run-id opts)) (assoc :run-id (new-run-id))
               (not (:startedAt opts)) (assoc :startedAt (str (Instant/now)))
               (not (:selection-record/state opts))
               (assoc :selection-record/state (atom nil))
               (not (:selection-record/decided opts))
               (assoc :selection-record/decided (atom nil))
               ;; a caller-supplied census is fixed: nothing to bracket
               (not (or (:selection-record/census opts)
                        (:selection-record/census-bracket opts)))
               (assoc :selection-record/census-bracket (atom nil)))]
    ;; Q1: the census bracketing the selector's registry read
    ;; (observe-bracketed!) is the world census when there is one; a click
    ;; refused before its observation still takes one lazily.
    (assoc opts :selection-record/census
           (or (:selection-record/census opts)
               (delay (or (some-> (:selection-record/census-bracket opts) deref)
                          (selection-world/capture-census opts))))
           :selection-record/execution-identity
           {:kind :selection-execution
            :id (str "selection--" (or (:click-id opts) (:run-id opts)))})))

(defn- census-moves
  "Ids only: per task kind, what AFTER opened and closed relative to BEFORE."
  [before after]
  (into {}
        (keep (fn [kind]
                (let [b (set (get-in before [:open-tasks kind]))
                      a (set (get-in after [:open-tasks kind]))]
                  (when (not= a b)
                    [kind {:opened (vec (sort (remove b a))) :closed (vec (sort (remove a b)))}]))))
        [:missions :excursions :tickets]))

(defn- observe-bracketed!
  "Q1 (enumeratedTasks = openTasks): the selector's roster and the world
  census stay two reads -- the census is a file read independent of the
  selector's (missions from the substrate), so Q1 cannot hold by
  construction (L5-8c) -- but the census is taken immediately before and
  after OBSERVE, the selector's registry read. Equal: the registry did not
  move while the selector read it, and that census is the click's
  :world-census (selection-context's delay returns it; no third read).
  Different: OBSERVE and both census reads run once more; still different:
  typed refusal :registry-moved-during-observation with the ids that moved.
  ROOT is the code root this click resolved for the selector's side.
  The selector's loaders read mission-registry/default-code-root
  (FUTON_WM_CODE_ROOT), the census defaulted to FUTON_CODE_ROOT; the env
  vars are not unified here."
  [opts root observe]
  (if-not (:selection-record/census-bracket opts)
    (observe)
  (let [census #(selection-world/capture-census (assoc opts :code-root root))
        attempt (fn [] (let [before (census) observation (observe) after (census)]
                         {:before before :observation observation :after after
                          :moves (census-moves before after)}))
        first-attempt (attempt)
        {:keys [before observation moves] :as final}
        (if (seq (:moves first-attempt)) (attempt) first-attempt)]
    (when (seq moves)
      (throw (ex-info "registry moved during the selector's read, twice"
                      {:kind :registry-moved-during-observation
                       :moves [(:moves first-attempt) (:moves final)]})))
    (reset! (:selection-record/census-bracket opts) before)
    observation)))

(defn- selection-refusal-history
  "The Q6 history visible at the click's declared start, before its work run is
  appended to the stream. This carrier belongs to the outer decision even when
  scoring later refuses."
  [opts]
  (let [p (previous-run/predecessor
           (or (:run-record-dir opts) runner/default-run-record-dir)
           (:run-id opts) (:startedAt opts))
        h (:refusal-history p)]
    (when (map? h)
      {:refusal-history (vec (:entries h))
       :refusal-history-unsealed (:unsealed h)
       :refusal-history-sealed-before-r18 (:sealed-before-r18 h)})))

(defn- retain-selection! [opts section outcome]
  (let [state (:selection-record/state opts)]
    (or @state
        (let [write-opts (cond-> opts
                           (not (:runner-execution/identity opts))
                           (assoc :runner-execution/identity
                                  (:selection-record/execution-identity opts)))
              ref (selection-record/write-decision!
                   (or (:run-record-dir opts) runner/default-run-record-dir)
                   write-opts (cond-> (assoc section :world-census @(:selection-record/census opts))
                          (and (:selection/q6 opts) (not (contains? section :q6)))
                          (assoc :q6 (:selection/q6 opts)))
                   outcome)]
          (reset! state ref)
          ;; The outer loop may legitimately stop before full-loop-runner is
          ;; entered. Index its immutable selection record here so replay
          ;; still says how far the click got; retain only the pin and compact
          ;; outcome identity, never the large scored field.
          (replay-progress/artifact-event!
           opts :task-selected
           {:selection-record ref
            :outcome (select-keys outcome [:status :trial-id :epoch :action])})
          ref))))

(defn- direct-task-entry
  "Where a caller-supplied task came from. The HTTP boundary's issuer provenance
  is the only retained source; a session id is typed absent unless supplied."
  [opts]
  (let [issuer (:issuer-provenance opts)]
    {:kind (if (= :wm-click-http-boundary (:source issuer)) :api :in-process)
     :caller (or (:identity issuer) {:status :absent :reason :issuer-not-supplied})
     :trigger (or (:trigger opts) {:status :absent :reason :trigger-not-supplied})
     :session-id (or (:session-id opts) {:status :absent :reason :session-id-not-supplied})}))

(defn- trial-click!
  "R14 piece 5g: click t >= 2 of the open, incomplete TRIAL, taken before
  select. STATE is the state after this click's learning (and piece 6's
  close); OBSERVATION the click's full observation, read only for admission.

  - Learning deferred (the ending of action t-1 is not yet evaluated):
    {:absent k :outcome k}, k = (trial-deferred-outcome reason) --
    :trial-awaiting-ending, :trial-ending-unrecoverable or
    :trial-ending-defect; nothing written, nothing enacted.
  - Otherwise: admission (outer-select/admitted-partition, minus :forbidden),
    G at t (trial-g-at-t), F from the trial, then
    task-epoch-choice/choose-at-epoch over the enactable t-th actions:
    * a tie on the epoch-t action marginal: {:absent :trial-choice-tie} with
      a :debugger-error disposition and :outcome :trial-choice-tie; nothing
      written;
    * :stop: the trial records the choice and advances the epoch with no run
      (:term :none :empty-action-no-ending); one write; {:absent
      :trial-empty-action :outcome :trial-stopped}. The next click closes the trial (:stop-chosen);
    * a task: task-epoch-choice/trial-click-selection (with :makeup/sha256,
      as click 1's) as :pending, and the choice recorded on the trial, in one
      write-state!; then the run, as click 1 runs it."
  [opts makeup state observation learning decision-as-of trial]
  (let [t (:epoch trial)
        state-path (or (:outer/state-path opts) outer-state/default-state-path)
        learning-record (select-keys learning [:status :reason :run-id :classification-absence
                                               :classification-provenance :ending-class
                                               :observed-gain :receipt :discharge :abandonment-evidence])]
    (if (= :deferred (:status learning))
      (let [absent (trial-deferred-outcome (:reason learning))]
        {:absent absent :outcome absent :trial-id (:trial-id trial) :epoch t
         :outer/learning learning-record})
      (let [partition (outer-select/admitted-partition makeup observation)
            forbidden (set (or (:forbidden observation) #{}))
            field-by-target (into {} (map (juxt :target identity)) (:field partition))
            enactable? (fn [u] (and (contains? field-by-target u) (not (contains? forbidden u))))
            {:keys [g-at-t by-policy]} (trial-g-at-t makeup trial)
            choice (epoch-choice/choose-at-epoch trial g-at-t enactable?)
            recorded (recordable-choice choice)
            ;; D2 piece 1 (claude-11, 8ec37cb2f): the click-t section keeps
            ;; what this click already holds, as click 1's does
            ;; (outer_select.clj, :field-facts and :previous): the field
            ;; facts and the predecessor read onto the observation above
            ;; (:previous-selection), copied, not recomputed.
            section (cond-> {:trial-click {:trial-id (:trial-id trial) :epoch t}
                     :trial-choice recorded
                     :trial-g by-policy
                     :choice-input-digest (trial-choice-input-digest trial recorded (:focus observation))
                     :outer-field/admitted (mapv :target (:field partition))
                     :outer-field/excluded (into (vec (:outer-field/excluded observation))
                                                 (:excluded partition))
                     :forbidden (vec (:forbidden-evidence observation))
                     :focus (:focus observation)
                     :focus/source (:focus/source observation)
                     :placement/source (:placement/source observation)
                     :giraffe/run-id (:giraffe/run-id observation)
                     :giraffe/manifest-sha256 (:giraffe/manifest-sha256 observation)
                     :makeup/sha256 (:makeup/sha256 makeup)
                     :decision-as-of decision-as-of
                     :completed-at (str (Instant/now))
                     :outer/learning learning-record
                     :previous (or (:previous-selection observation)
                                   {:status :absent :reason :previous-selection-not-supplied})}
                      (:field-facts observation)
                      (assoc :field-facts (:field-facts observation)))]
        (cond
          (= :abstained (:status choice))
          (let [outcome {:status :abstained :case :trial-eq11-tie :trial-id (:trial-id trial)
                         :epoch t :tasks (get-in choice [:abstain :tasks])
                         :mass (get-in choice [:abstain :mass])}
                disposition {:disposition :debugger-error :case :trial-eq11-tie
                             :evidence {:kind :trial-eq11-tie :epoch t
                                        :tasks (get-in choice [:abstain :tasks])
                                        :mass (get-in choice [:abstain :mass])
                                        :scoredField (:outer-field/admitted section)}}
                section (assoc section :refusal/disposition disposition)]
            (retain-selection! opts section outcome)
            ;; :outcome is never :abstained: an :abstained outcome is read
            ;; as an abstention record (outer_refusal_history.clj,
            ;; abstention_digest.clj) and would feed the C1-C3 exclusions.
            {:absent :trial-choice-tie :outcome :trial-choice-tie :trial-id (:trial-id trial)
             :epoch t :outer/selection section :refusal/disposition disposition})

          (= task-trial/stop-action (:action choice))
          (let [trial' (-> (epoch-choice/record-choice trial choice)
                           (policy-f/trial-observe {:action task-trial/stop-action}))
                outcome {:status :trial-empty-action :trial-id (:trial-id trial) :epoch t
                         :action task-trial/stop-action}]
            (outer-state/write-state! state-path (assoc state :outer/trial trial'))
            (retain-selection! opts section outcome)
            {:absent :trial-empty-action :outcome :trial-stopped :trial-id (:trial-id trial)
             :epoch t :action task-trial/stop-action :outer/selection section})

          :else
          (let [u (:action choice)
                run-id (or (:run-id opts) (new-run-id))
                sel (epoch-choice/trial-click-selection trial choice (get field-by-target u))
                facts (:facts observation)
                receipt (get-in (if (fn? facts) (facts u) (get facts u)) [:relation :receipt])
                retained (merge section sel
                                {:selected-source (get-in observation [:source-by-target u])
                                 :selected-relation ((:relation observation) (:focus observation) u)
                                 ;; the chosen task's relation receipt, as the
                                 ;; observation holds it (click 1 digests the
                                 ;; same receipt, outer_select.clj cascade-record)
                                 :selected-relation-receipt
                                 (or receipt {:status :absent :reason :receipt-unavailable})})
                trial' (epoch-choice/record-choice trial choice)
                _ (outer-state/write-state!
                   state-path
                   (-> state
                       (assoc :outer/trial trial')
                       (outer-state/replace-pending {:selection retained :run-id run-id
                                                     :giraffe/run-id (:giraffe/run-id observation)})))
                retained (assoc retained :run-id run-id)
                outcome {:status :chosen :trial-id (:trial-id trial) :epoch t :pick u
                         :policy (get-in sel [:trial :policy])}
                ;; HANDOFF-SITE :selection/task-trial-to-runner
                ;; The task-layer choice crosses into planning through runner
                ;; options.  Keep this declaration adjacent to the producer;
                ;; handoff-site-index reconciles it with the registry.
                task-selection-trial
                (wm-layer-trial/retain-task-epoch-selection
                 {:trial-id run-id :trial trial :choice choice})
                execution-identity-state (atom nil)
                retain-for-execution!
                (fn [identity]
                  (reset! execution-identity-state identity)
                  (retain-selection! (cond-> opts identity
                                       (assoc :runner-execution/identity identity))
                                     retained outcome))]
            (reset! (:selection-record/decided opts) {:section retained :outcome outcome})
            (run-ordinary-opportunity-with-task!
             (assoc opts :run-id run-id :task {:id u}
                    :wm/task-selection-trial task-selection-trial
                    :outer/selection retained
                    :selection-record/retain-fn retain-for-execution!
                    :reading-reselection/state (atom {:task {:id u} :outer/selection retained})))))))))

(defn- run-ordinary-opportunity-impl!
  "Run one production opportunity with the report-backed defaults installed.
  A caller-supplied task enters the existing task path unchanged.  Otherwise
  the R20 outer loop selects from the newest verified missions Giraffe run.
  Learning from click n is applied at selection n+1, when its terminal class
  and a later Giraffe pass exist.  Items made ready are counted only after the
  chosen task has closed; while it remains open observed gain is `:none`.
  META injuries are arbitrated before this function."
  [opts]
  ;; Outer selection contacts a seat (the operator-focus reader) before the
  ;; runner starts, and dispatch! refuses a WM-run contact that has no run-local
  ;; job ledger (held run 2026-11-13-dc01c06b, click wm-click-0d1dca09). Mint
  ;; the ledger here and pass the same atom on, as :selection-timing/state is,
  ;; so the runner records the reader's job with the rest of this click's jobs.
  (let [opts (-> (assoc opts :wm/discovery-enactment :off)
                 (update :registered-run/job-ledger
                         #(or % (atom {:order [] :jobs {}}))))]
   (if (get-in opts [:task :id])
    (run-ordinary-opportunity-with-task!
     (let [named {:task (get-in opts [:task :id]) :entry (direct-task-entry opts)}
           retained (assoc named :status :not-exercised :reason :direct-task-entry)]
       (assoc opts
              ;; The reading-family scorer consumes :outer/selection for its
              ;; target-class evidence. A direct task has no comparative
              ;; selector result, but the caller's pin is itself the retained
              ;; focus decision and must reach that same carrier.
              :outer/selection retained
              :selection-record
              (retain-selection! opts retained
                                 (assoc named :status :not-exercised :path :direct-task
                                        :reason :task-supplied)))))
    (if-let [giraffe-dir (find-giraffe-run opts)]
      (try
        (let [makeup (outer-state/load-makeup
                      (or (:outer/makeup-path opts) outer-state/default-makeup-path))
              state (outer-state/read-state
                     makeup (or (:outer/state-path opts) outer-state/default-state-path))
              decision-as-of (or (:decision-as-of opts) (str (Instant/now)))
              area-corpus (area-focus/load-corpus)
              ;; one code root for the focus read and the census bracket
              census-root (or (:code-root opts) (System/getenv "FUTON_CODE_ROOT")
                              mission-registry/default-code-root)
              focus-pin ((if (:preclick/preview? opts)
                           (fn [{:keys [decision-as-of manifest-dir]}]
                             (or (area-focus/newest-retained manifest-dir decision-as-of 60)
                                 (throw (ex-info "No current retained focus"
                                                 {:kind :preclick/focus-absent}))))
                           area-focus/acquire-focus!)
                         {:reader-contact (designated-agent-answer-fn
                                           opts (or (:operator-focus/reader-seat opts) "猴-1")
                                           operator-focus/reader-prompt "brief")
                          :decision-as-of decision-as-of
                          :manifest-dir (or (:operator-focus/manifest-dir opts)
                                            (str (data-paths/path "wm-runs")))
                          :code-root census-root})
              observation (observe-bracketed!
                           opts census-root
                           #(outer-observation/outer-observation
                           {:run-dir giraffe-dir
                            :makeup makeup
                            :decision-as-of decision-as-of
                            :area-corpus area-corpus
                            :focus-manifest (or (:manifest focus-pin)
                                                {:result {:status :absent
                                                          :reason :no-recent-operator-turns}})
                            :focus-manifest-sha256 (:sha256 focus-pin)
                            :focus-manifest-source (select-keys focus-pin [:path :as-of :age-minutes])}))
              ;; Ant placements as a per-target fact (SPEC-placement-adapter-2026-11-02).
              ;; A missing file is a typed absence on every fact; :placed-gate then
              ;; keeps nothing, and a menu without the fact refuses, never passes.
              placements (placement-adapter/load-placements
                          (if-let [tsv (:outer/placements-path opts)]
                            (assoc placement-adapter/default-paths :tsv tsv)
                            placement-adapter/default-paths))
              placements (if (:preclick/preview? opts) placements
                           (placement-adapter/retain-sources!
                            placements (placement-store-dir opts)))
              observation (placement-adapter/annotate observation placements)
              ;; R14 piece 5h: an unrecoverable ending (:run-abandoned,
              ;; :terminal-ending-class-absent) is an absent observation; the
              ;; pending is discharged and the click goes on, the typed entry
              ;; recorded in :outer/learning :discharge (and on the open trial)
              learning (outer-state/discharge-absent-ending
                        (resolve-pending-learning opts makeup state giraffe-dir observation))
              _ (swap! (:selection-record/evidence opts) assoc :outer/learning
                       (select-keys learning [:status :reason :run-id
                                              :classification-absence
                                              :classification-provenance
                                              :ending-class :observed-gain :receipt :discharge :abandonment-evidence]))
              state (:state learning)
              ;; WM adapter recency boundary: trial likelihoods are frozen
              ;; within a trial, but a trial opened under a superseded
              ;; likelihood CONTRACT may not cross that contract change.
              ;; Retain it whole as a retirement receipt before selecting
              ;; under the current contract.  This is wiring/model recency,
              ;; not an AIF state update.
              trial-retirement (outer-state/retire-stale-trial state)
              _ (when (and (not (:preclick/preview? opts))
                           (= :retired (:status trial-retirement)))
                  (outer-state/write-state!
                   (or (:outer/state-path opts) outer-state/default-state-path)
                   (:state trial-retirement)))
              state (:state trial-retirement)
              ;; R14 piece 6: close a complete trial, or refuse before select
              trial-closing (close-or-refuse-trial state learning)
              state (:state trial-closing)
              ;; Pre-selection duplicate view (DUPLICATE-TARGET-STILL-SELECTED):
              ;; the same index rows the post-construction guard reads, given
              ;; to admission so a target the guard would refuse is excluded
              ;; before scoring. Absent index = no rows = no exclusions.
              effective-index-rows (effective-run-history/index-rows
                                    (or (:run-record-dir opts)
                                        runner/default-run-record-dir))
              observation (if (nil? effective-index-rows)
                           observation
                           (assoc observation
                                  :effective-run-index-rows effective-index-rows))
              ;; Preserve durable index order. Within one index line C1 is
              ;; considered before C3; field-exclusions then keeps the first
              ;; current row for a target, preventing duplicate evidence.
              legal-terminal-rows
              (mapcat (fn [index-row]
                        (keep identity
                              [(some-> (:c1-exclusion index-row)
                                       (assoc :exclusion-reason
                                              :c1-already-satisfied))
                               (some-> (:c2-exclusion index-row)
                                       (assoc :exclusion-reason
                                              :c2-legitimate-question))
                               (some-> (:c3-exclusion index-row)
                                       (assoc :exclusion-reason
                                              :c3-harm-declined))]))
                      effective-index-rows)
              legal-terminal-exclusions
              (c1-exclusion/field-exclusions
               legal-terminal-rows
               #(get-in observation [:mission-source-sha256-by-target %])
               (mapv :target (:field observation)))
              observation (assoc observation :c1-exclusions
                                 legal-terminal-exclusions)
              observation (assoc observation :previous-selection
                                 (previous-run/selection-predecessor
                                  (or (:run-record-dir opts) runner/default-run-record-dir)
                                  (:run-id opts) (or (:startedAt opts) (str (Instant/now)))))
              preselection-carrier (if (:preclick/preview? opts)
                                     {:schema :wm/preclick-carrier-v1
                                      :carrier-digest (action-identity/digest
                                      {:observation (preview-data observation)
                                                        :focus (select-keys focus-pin [:path :sha256])})}
                                     (produce-preselection-carrier! opts observation focus-pin))
              opts (assoc opts :aligned-preselection-carrier preselection-carrier)
              _ (swap! (:selection-record/evidence opts) merge
                        (assoc (select-keys observation [:giraffe/run-id :giraffe/manifest-sha256
                                                         :focus :focus/source :field-facts :placement/source])
                               :aligned-preselection-carrier preselection-carrier
                               :makeup/sha256 (:makeup/sha256 makeup)
                               :previous (:previous-selection observation)))
              ]
          (if (and (:preclick/preview? opts) (open-incomplete-trial state))
            {:schema :wm/preclick-author-reach-preview-v2
             :status :refused
             :boundary :open-trial
             :reason :open-trial-requires-stateful-click
             :click-budget-effect :none
             :created-at decision-as-of
             :expires-at (str (.plusSeconds (Instant/parse decision-as-of) 300))}
            (if-let [open-trial (open-incomplete-trial state)]
            ;; R14 piece 5g: click t of an open trial never reaches select
            (let [result (trial-click! opts makeup state observation learning
                                       decision-as-of open-trial)]
              ;; A deliberate empty action is a terminal click observation,
              ;; even though it intentionally has no ordinary work record.
              ;; Mint and close the Q6 stream entry here: this branch returns
              ;; before full-loop-runner/run-opportunity!, so doing it in the
              ;; runner leaves the service with neither run identity nor a
              ;; closure (live witness wm-click-1cf6744a, 2026-12-20).
              (if (= :trial-stopped (:outcome result))
                (let [dir (or (:run-record-dir opts)
                              runner/default-run-record-dir)
                      run-id (:run-id opts)
                      started-at (:startedAt opts)
                      predecessor (previous-run/start! dir run-id started-at)
                      checkpoint (runner/close-nonacting-trial!
                                  dir run-id started-at predecessor)]
                  (assoc result
                         :run/id run-id
                         :nonacting-trial-checkpoint checkpoint
                         :run-record-absence
                         :nonacting-trial-has-no-ordinary-run-record))
                result))
          (let [
              selection (try
                          (select-outer-action makeup state observation)
                          (catch clojure.lang.ExceptionInfo e
                            (let [data (ex-data e)]
                              (if (and (= :outer-score/no-admitted-tasks (:kind data))
                                       (legal-terminal-empty-field? observation data))
                                {:outer-score/admitted []
                                 :outer-score/excluded (:outer-score/excluded data)
                                 :outcome {:status :abstained :case :empty-field}}
                                (throw e)))))
              ;; HANDOFF-SITE :selection/task-trial-to-runner
              task-selection-trial
              (when (and (not (:preclick/preview? opts))
                         (get-in selection [:selection :selected :target]))
                (produce-task-selection-trial! (:run-id opts)
                                               preselection-carrier selection))
              selection (cond-> selection
                          task-selection-trial
                          (assoc :wm/task-selection-trial task-selection-trial))
              ;; Wall-clock time the outer choice was made. Want execution
              ;; refuses recruitment that starts before it (PC-R2' b0-1).
              selection-completed-at (str (Instant/now))
              retained-selection (-> selection
                                     (assoc :completed-at selection-completed-at)
                                     (assoc :selected-source
                                            (when-let [target (get-in selection
                                                                      [:selection :selected :target])]
                                              (get-in observation [:source-by-target target])))
                                     (assoc :world-census @(:selection-record/census opts))
                                     (assoc :outer-field/admitted
                                            (:outer-score/admitted selection))
                                     (update :selection #(some-> % (dissoc :candidates)))
                                     ;; The instant the focus read and the
                                     ;; observation were given; the want path
                                     ;; reads the pattern-trial store as of it
                                     ;; (item 7 step 2b-ii). Always present.
                                     ;; Retained with the selection record and
                                     ;; the run record, and NOT covered by the
                                     ;; enactment pin: enactment-selection-sha
                                     ;; digests four fields, and this is a later
                                     ;; runtime annotation outside it.
                                     (assoc :decision-as-of decision-as-of)
                                     (assoc :giraffe/run-id (:giraffe/run-id observation)
                                            :focus/source (:focus/source observation)
                                            :placement/source (:placement/source observation)
                                            :giraffe/manifest-sha256
                                            (:giraffe/manifest-sha256 observation)
                                            :makeup/sha256 (:makeup/sha256 makeup)
                                            :outer-field/excluded
                                            (into (vec (:outer-field/excluded observation))
                                                  (:outer-score/excluded selection))
                                            :focus (:focus observation)
                                            :selected-relation
                                            (when-let [target (get-in selection
                                                                      [:selection :selected :target])]
                                              ((:relation observation)
                                               (:focus observation) target)))
                                     ;; Always written: :none is "nothing was pending",
                                     ;; a typed status Lean reads, not an absence
                                     ;; (click 5 of 2026-11-01: Q7 unverifiable).
                                     (assoc :outer/learning
                                            (select-keys learning
                                                         [:status :reason :run-id
                                                          :classification-absence
                                                          :classification-provenance :ending-class
                                                          :observed-gain :receipt :discharge :abandonment-evidence]))
                                     (cond-> (:selection/q6 opts)
                                       (assoc :q6 (:selection/q6 opts))))
              state-path (or (:outer/state-path opts) outer-state/default-state-path)
              selection-outcome
              (if-let [pick (get-in selection [:selection :selected :target])]
                {:status :chosen :class (:chosen-class selection) :pick pick}
                (or (:outcome selection) {:status :abstained :case :empty-field}))
              refusal-disposition
              (when-not (get-in selection [:selection :selected :target])
                (work-exhausted-refusal retained-selection selection-outcome))
              retained-selection (cond-> retained-selection
                                   refusal-disposition
                                   (assoc :refusal/disposition refusal-disposition))]
          (if (:preclick/preview? opts)
            (author-reach-preview-receipt
             {:selection selection :retained-selection retained-selection
              :makeup makeup :state state :observation observation
              :focus-pin focus-pin :decision-as-of decision-as-of})
            (if-let [target (get-in selection [:selection :selected :target])]
            (let [run-id (or (:run-id opts) (new-run-id))]
              (when-not (= :deferred (:status learning))
                (outer-state/write-state!
                 state-path
                 (outer-state/replace-pending (with-opened-trial state retained-selection run-id)
                        {:selection retained-selection
                         :run-id run-id
                         :giraffe/run-id (:giraffe/run-id observation)})))
              (let [;; the run this choice belongs to; want execution refuses a
                    ;; selection carried from another run (PC-R2' b0-1)
                    retained-selection (assoc retained-selection :run-id run-id)
                    selection-state (atom {:task {:id target} :outer/selection retained-selection})
                    execution-identity-state (atom nil)
                    retain-for-execution!
                    (fn [identity]
                      (reset! execution-identity-state identity)
                      (retain-selection! (cond-> opts identity
                                           (assoc :runner-execution/identity identity))
                                         retained-selection selection-outcome))
                    _ (reset! (:selection-record/decided opts)
                              {:section retained-selection :outcome selection-outcome})
                    live-opts (assoc opts :run-id run-id :task {:id target}
                                    ;; Preserve the exact finite-layer receipt
                                    ;; across the runner composition boundary.
                                    ;; :outer/selection is also carried, but
                                    ;; selected-target option projection may
                                    ;; replace that map during a reading pass.
                                    :wm/task-selection-trial task-selection-trial
                                    :outer/selection retained-selection
                                    :selection-record/retain-fn retain-for-execution!
                                    :reading-reselection/state selection-state)
                    reselect (reading-reselection-port
                              makeup state observation retained-selection selection-state
                              (fn [replacement]
                                (when-not (= :deferred (:status learning))
                                  (outer-state/write-state!
                                   state-path (outer-state/replace-pending
                                               (with-opened-trial state replacement run-id)
                                                     {:selection replacement :run-id run-id
                                                      :giraffe/run-id (:giraffe/run-id observation)}))))
                              (fn [section outcome cause]
                                (let [record-state (:selection-record/state opts)
                                      ref (selection-record/write-decision!
                                            (or (:run-record-dir opts) runner/default-run-record-dir)
                                            (cond-> (assoc opts :selection-predecessor @record-state
                                                          :selection-cause cause)
                                              @execution-identity-state
                                              (assoc :runner-execution/identity
                                                     @execution-identity-state))
                                            section outcome)]
                                  (reset! record-state ref)
                                  ref)))]
                (run-ordinary-opportunity-with-task!
                 (assoc live-opts :selected-target-reading-reselect-fn reselect))))
            (do
              (retain-selection! opts retained-selection selection-outcome)
              (when (or (#{:applied :discharged} (:status learning))
                        (= :closed (:status trial-closing)))
                (outer-state/write-state! state-path state))
              (cond-> {:absent :no-task-selected :outer/selection retained-selection}
                refusal-disposition
                (assoc :refusal/disposition refusal-disposition)))))))))
        (catch clojure.lang.ExceptionInfo e
          (outer-selection-failure opts e))
        (catch Exception e
          (outer-selection-failure opts e)))
      {:absent :no-verified-giraffe-run}))))

(defn- run-ordinary-opportunity! [opts]
  (let [opts (selection-context opts)
        q6 (selection-refusal-history opts)
        opts (assoc opts :selection/q6 q6
                         :selection-record/evidence (atom (cond-> {} q6 (assoc :q6 q6))))
        result (try (run-ordinary-opportunity-impl! opts)
                    (catch Exception e (outer-selection-refusal e)))
        ;; A selection that scored and chose is recorded as chosen even when the
        ;; runner fails before its cohort-allocation retain point (L5-9 review):
        ;; the decision was made; only the work did not start.
        decided @(:selection-record/decided opts)
        ref (or @(:selection-record/state opts)
                (if decided
                  (retain-selection! opts (:section decided) (:outcome decided))
                  (retain-selection! opts
                    (merge @(:selection-record/evidence opts)
                           (or (get-in result [:details :selection-evidence])
                               {:status :absent :reason :selection-failed-before-scoring
                                :failure-evidence (:details result)}))
                    {:status :refused :kind (or (:reason result) (:absent result))
                     :detail (:details result)})))]
    (assoc result :selection-record ref)))

(defn preview-author-reach
  "Replay the current production outer selector without contact or writes.
  The honest boundary is before agent-backed recruitment."
  [opts]
  (let [pin-state (atom {:status :not-read})
        opts (-> opts selection-context
                 (assoc :preclick/preview? true
                        :preclick/giraffe-pin-state pin-state
                        :selection-record/evidence (atom {})
                        :decision-as-of (or (:decision-as-of opts) (str (Instant/now)))))
        result (run-ordinary-opportunity-impl! opts)]
    (assoc
     (if (= :wm/preclick-author-reach-preview-v2 (:schema result))
       result
       {:schema :wm/preclick-author-reach-preview-v2
        :status :refused
        :boundary (if (= :preview-environment (:reason result))
                    :preview-environment :preselection)
        :reason (or (:reason result) (:absent result) :preview-refused)
        :details (:details result)
        :later-stages {:outer-target-selection :undetermined
                       :recruitment :undetermined
                       :selected-want-acceptance :undetermined
                       :occurrence-decisions :undetermined
                       :implementing-author :undetermined}
        :click-budget-effect :none
        :created-at (:decision-as-of opts)
        :expires-at (str (.plusSeconds (Instant/parse (:decision-as-of opts)) 300))})
     :giraffe-pin-state @pin-state)))

(defn- run-ordinary-opportunity-with-task!
  [opts]
  ;; Mint before building the composition root.  The runner historically
  ;; minted later, after `production-defaults` had closed over OPTS; the judge
  ;; therefore saw no tick identity and accumulation refused even though the
  ;; eventual run record had one.
  (let [opts (cond-> opts
               (not (:run-id opts))
               (assoc :run-id (str (subs (str (Instant/now)) 0 10)
                                   "-" (UUID/randomUUID))))
        opts (update opts :cascade-feedback-path
                     #(or % cascade-feedback/default-path))
        opts (update opts :cascade-feedback-metadata
                     #(or % (cascade-feedback/load-construction-metadata
                             (:cascade-feedback-path opts))))
        opts (update opts :pattern-graph-path #(or % default-pattern-graph-path))
        opts (update opts :pattern-graph-diff-dir #(or % default-pattern-graph-diff-dir))
        opts (assoc opts :require-occurrence-squares? true)
        opts (update opts :outer-learning-manifest-path
                     #(or % outer-learning-manifest/default-path))
        ;; The production judge closes over OPTS before the runner adds its
        ;; other ledgers. Mint this collector here and pass the same identity
        ;; through, rather than timing into a disconnected atom.
        opts (update opts :selection-timing/state
                     #(or % (selection-timing/new-state)))
        defaults (production-defaults opts)
        ;; Pass production ports on the actual runner option map as well as
        ;; binding the compatibility lookup.  The serving runner must not
        ;; depend on a dynamic binding surviving namespace reload or an
        ;; execution boundary before it decides whether selection is
        ;; terminal.
        runner-opts0 (assoc opts
                           ;; FOBB-B is retained but deliberately not live
                           ;; until review and close contracts exist.
                           :wm/discovery-enactment :off
                           :ticket-readiness-refresh
                           (:ticket-readiness-refresh defaults)
                           :click-budget (or (:click-budget opts) (atom 0))
                           :selection-counter (or (:selection-counter opts)
                                                  (atom 0))
                           :selected-target-reading-fn
                           (:selected-target-reading-fn defaults)
                           :occurrence-square-authoring-fn
                           (:occurrence-square-authoring-fn defaults)
                           :want-recruitment-contact-builder
                           (:want-recruitment-contact-builder defaults)
                           :want-square-author-builder
                           (:want-square-author-builder defaults)
                           :cascade-test-reader-builder
                           (:cascade-test-reader-builder defaults)
                           :cascade-observation-intent-builder
                           (:cascade-observation-intent-builder defaults))
        ;; Construct D4 only now: RUNNER-OPTS carries the live job ledger and
        ;; exact cast.  Closing over the earlier OPTS recreated the stale
        ;; handoff bug this composition root exists to prevent.
        runner-opts (assoc runner-opts0 :open-cascade-resume-fn
                           (or (:open-cascade-resume-fn runner-opts0)
                               (open-cascade-resume-handler runner-opts0)))]
    (binding [runner/*runtime-defaults* defaults]
      (runner/run-opportunity! runner-opts))))

(defn self-heal-acceptance-intake
  "Suppress a stale admitted acceptance only when the durable ledger records an
  unsatisfiable-acceptance claim for the carried transaction. The pinned prior
  diagnosis becomes available input to a fresh proposal; ordinary resumes keep
  both carried bindings and the normal :present diagnosis observation."
  [opts carried-bindings diagnosis-context]
  (let [reconsideration (:acceptance-unsatisfiable-claim carried-bindings)
        opts (if (= :carried-transaction (:source carried-bindings))
               (reduce (fn [options key]
                         (if (contains? options key)
                           options
                           (assoc options key (get carried-bindings key))))
                       opts
                       (if reconsideration
                         [:diagnosis-evidence-pin]
                         [:diagnosis-evidence-pin :acceptance-test]))
               opts)
        opts (cond-> opts
               reconsideration (dissoc :acceptance-test)
               reconsideration (assoc :meta-acceptance-unsatisfiable-claim
                                      reconsideration))
        diagnosis-observation
        (if reconsideration
          {:status :available
           :injury-id (:injury-id carried-bindings)
           :source-record-pin (:source-record-pin carried-bindings)
           :diagnosis-evidence-pin (:diagnosis-evidence-pin carried-bindings)
           :repair-claimed? false
           :source :acceptance-reconsideration}
          (meta-self-heal/prepare-diagnosis opts diagnosis-context))]
    {:opts opts :diagnosis-observation diagnosis-observation
     :acceptance-reconsideration reconsideration}))

(defn acceptance-pipeline-refusal
  "A refusal from the acceptance pipeline itself is the click's refusal, with
  its own typed reason — not a production-config absence. Click 11
  (wm-click-8d7a38d9, injury 7d5e374e, 2026-11-01): the pipeline produced a
  diagnosis and a concrete proposal, admission refused
  :cause-scope/designated-call-required, and route! relabelled that as
  :meta-self-heal/production-config-required with :absent-terms
  [:acceptance-test] — hiding the real reason and describing a refused
  admission as missing configuration. Returns nil when there is nothing to
  surface (no refusal, or a supplied/accepted test for route! to check)."
  [acceptance-observation effective-opts]
  (when (and (map? acceptance-observation)
             (= :refused (:status acceptance-observation))
             (not (contains? effective-opts :acceptance-test)))
    {:status :refused
     :reason (:reason acceptance-observation)
     :route :dedicated-meta-self-heal
     :ordinary-selection-called? false
     :acceptance-observation acceptance-observation}))

(defn- run-meta-self-heal-route!
  "Run the potentially long META repair route with start/end phase telemetry
  only. Deliberately not `runner/run-phase!`: that would also put a failure
  under the debugger, and a :retry would rerun the whole repair route, which
  writes ledger transitions and dispatches seats. A throw propagates exactly as
  before."
  [opts]
  (let [started (System/nanoTime)
        elapsed #(quot (- (System/nanoTime) started) 1000000)]
    (runner/emit-phase! opts {} {:phase :meta-self-heal :transition :start})
    (try
      (let [result (meta-self-heal/route! opts)]
        (runner/emit-phase! opts {} {:phase :meta-self-heal :transition :end
                                     :outcome :ok :duration-ms (elapsed)})
        result)
      (catch Throwable t
        (runner/emit-phase! opts {} {:phase :meta-self-heal :transition :end
                                     :outcome :error :duration-ms (elapsed)
                                     :error-class (.getName (class t))
                                     :error (.getMessage t)})
        (throw t)))))

(defn- run-opportunity-with-authority!
  "Arbitrate durable META injuries before constructing any ordinary policy
  field. An active injury consumes the opportunity without fallback."
  [opts authority]
  (let [opts (production-self-heal-options opts)
        ;; Never honor a caller-supplied derived verifier. Only a validated
        ;; explicit context may create this process-local function.
        opts (cond-> (dissoc opts :meta-medic-authority-verifier)
               (and (not= :refused (:status authority))
                    (ifn? (:verifier authority)))
               (assoc :meta-medic-authority-verifier (:verifier authority)))
        opts (assoc opts
                    :meta-injury-ledger-path
                    (or (:meta-injury-ledger-path opts)
                        meta-self-heal/default-ledger-path)
                    :meta-repair-transaction-path
                    (or (:meta-repair-transaction-path opts)
                        meta-self-heal/default-transaction-path))
        retry (:meta-repair-retry opts)
        diagnosis-context (when (and (not retry) (not= :refused (:status authority)))
                            (meta-self-heal/diagnosis-context opts))
        open-out-of-band (when (and diagnosis-context (not retry))
                           (meta-self-heal/open-out-of-band-route!
                            opts diagnosis-context))
        carried-bindings (if (or open-out-of-band retry
                                 (= :refused (:status authority)))
                           {:status :absent :reason :retry}
                           (meta-self-heal/carried-bindings-observation
                            opts diagnosis-context))
        intake (when (and (not open-out-of-band) (not retry)
                          (not= :refused (:status authority)))
                 (self-heal-acceptance-intake opts carried-bindings diagnosis-context))
        opts (or (:opts intake) opts)
        diagnosis-observation
        (when (and (not retry) (not= :refused (:status authority)))
          (:diagnosis-observation intake))
        environmental? (meta-self-heal/environmental-diagnosis? diagnosis-observation)
        acceptance-observation (if environmental?
                                 {:status :not-required
                                  :reason :meta-self-heal/environmental-probe-required}
                                 (if open-out-of-band
                                 {:status :not-required
                                  :reason :meta-self-heal/open-out-of-band-routed}
                                 (if (= :refused (:status authority))
                                 {:status :not-required
                                  :reason :meta-self-heal/medic-authority-unavailable}
                                 (if (= :meta-self-heal/diagnosis-active-set-unavailable
                                     (:reason diagnosis-observation))
                                {:status :not-required :reason :meta-self-heal/acceptance-not-prepared
                                 :diagnosis-reason :meta-self-heal/diagnosis-active-set-unavailable}
                                (if retry
                                {:status :not-required
                                 :reason :meta-self-heal/acceptance-retry-not-prepared}
                                (meta-self-heal/prepare-acceptance opts diagnosis-observation))))))
        effective-opts (cond-> opts
                         diagnosis-context (assoc :meta-diagnosis-context diagnosis-context)
                         diagnosis-observation
                         (assoc :meta-diagnosis-observation diagnosis-observation)
                         acceptance-observation
                         (assoc :meta-acceptance-observation acceptance-observation)
                         (= :available (:status diagnosis-observation))
                         (assoc :diagnosis-evidence-pin
                                (:diagnosis-evidence-pin diagnosis-observation))
                         (#{:accepted :present} (:status acceptance-observation))
                         (assoc :acceptance-test
                                (:acceptance-test acceptance-observation)))
        readiness (if environmental?
                    {:status :ready :route :environmental-probe}
                    (if (= :meta-self-heal/diagnosis-active-set-unavailable (:reason diagnosis-observation))
                    {:status :not-required}
                    (if retry
                    (meta-self-heal/attributable-retry-readiness effective-opts retry)
                    (meta-self-heal/production-readiness effective-opts diagnosis-context))))]
    (cond
      open-out-of-band open-out-of-band
      (= :meta-self-heal/diagnosis-active-set-unavailable (:reason diagnosis-observation))
      {:status :refused :reason :meta-self-heal/active-set-unavailable
       :route :dedicated-meta-self-heal :ordinary-selection-called? false
       :active-injuries (select-keys (:active-injuries diagnosis-context) [:status :reason :defects])
       :diagnosis-observation diagnosis-observation :acceptance-observation acceptance-observation
       :carried-bindings carried-bindings}
      (= :refused (:status readiness))
      (assoc readiness :diagnosis-observation diagnosis-observation
             :acceptance-observation acceptance-observation
             :carried-bindings carried-bindings)
      (acceptance-pipeline-refusal acceptance-observation effective-opts)
      (assoc (acceptance-pipeline-refusal acceptance-observation effective-opts)
             :diagnosis-observation diagnosis-observation
             :carried-bindings carried-bindings)
      retry (assoc (run-ordinary-opportunity! effective-opts)
                   :diagnosis-observation diagnosis-observation
                   :acceptance-observation acceptance-observation
                   :carried-bindings carried-bindings)
      :else (let [routed (run-meta-self-heal-route! effective-opts)]
              (assoc (or routed (run-ordinary-opportunity! effective-opts))
                     :diagnosis-observation diagnosis-observation
                     :acceptance-observation acceptance-observation
                     :carried-bindings carried-bindings)))))

(defn run-opportunity!
  "Resolve authority and arbitrate. Each invocation retains one immutable outer
  decision chain (or a typed bypass), then a separate completion receipt."
  [opts]
  (let [opts (selection-context (dissoc opts :selection-record/state :selection-record/evidence
                                             :selection-record/census :selection-record/census-bracket
                                             :selection-record))
        self-heal? (self-heal-enabled?)
        attempt (try
                  (if-not self-heal?
                    {:bypass :self-heal-disabled
                     ;; A caller may retain a narrow verifier for an approved
                     ;; medic operation.  With self-heal disabled that
                     ;; authority must not leak into ordinary terminal
                     ;; ingestion: the durable ledger contains observations
                     ;; from every standing scope, so a narrow verifier makes
                     ;; valid history look tampered.  Supply the read-only
                     ;; standing union explicitly: the store's verifier-free
                     ;; arity is deliberately fail-closed, not a standing
                     ;; default.  This verifies prior transitions; it does not
                     ;; enable the disabled self-heal route.
                     :result (run-ordinary-opportunity!
                              (-> opts
                                  (dissoc :meta-medic-authority-verifier
                                          :meta-medic-authority-resolution
                                          :meta-medic-authority-context)
                                  (assoc :meta-medic-authority-verifier
                                         (standing/standing-verifier))))}
                    (let [authority (resolve-medic-authority opts)]
                      (if (= :refused (:status authority))
                        {:bypass :authority-refusal
                         :result {:status :refused :reason (:reason authority)
                                  :route :dedicated-meta-self-heal :ordinary-selection-called? false}}
                        {:result (run-opportunity-with-authority! opts authority)})))
                  (catch Exception e {:exception e :bypass :arbitration-exception
                                      :result {:status :threw :reason :opportunity-exception}}))
        result (:result attempt)
        bypass (or (:bypass attempt) (if self-heal? :meta-self-heal :self-heal-disabled))
        ref (or @(:selection-record/state opts)
                (retain-selection! opts {:status :not-exercised
                                         :reason (if (= :meta-self-heal bypass) :meta-self-heal-route bypass)}
                                   {:status :not-exercised :path bypass
                                    :reason (or (:reason result) :dedicated-meta-self-heal)}))
        click-id (or (:click-id opts) (:run-id opts))
        aligned-hook (kinds-runtime/observe-live opts)
        refused? (or (= :refused (:status result))
                     (= :threw (:status result))
                     (contains? result :absent))
        incident (if refused?
                   (incident-report/persist-refusal!
                    {:run-id (:run-id opts) :click-id click-id
                     :record-ref ref
                     :report-dir (or (:run-record-dir opts) runner/default-run-record-dir)
                     :reason (or (:reason result) (:absent result) :click-refused)})
                   {:status :not-required})
        alignment (runtime-alignment/assess
                   {:run-id (:run-id opts) :click-id click-id
                    :self-heal-enabled? self-heal?
                    :aligned-hook aligned-hook
                    :incident-hook {:installed? true :status (:status incident)}})
        result (assoc result :aligned-runtime aligned-hook
                      :incident-report incident :runtime-alignment alignment)
        completion (selection-record/complete! ref result)]
    (if-let [e (:exception attempt)]
      (throw e)
      (assoc result :selection-record ref :selection-completion completion))))

(defn resume-on-prod-cascade!
  "Resume the production cascade-execution boundary from a sealed checkpoint.

  This deliberately does not call selection, spend a click, or claim a tick.
  It runs the same production execution function under run-phase! so telemetry,
  debugger stops, stores, validation and journal behaviour remain live."
  [{:keys [source-run-id source-attempt-id] :as opts}]
  (let [checkpoint (on-prod-history/load-checkpoint source-run-id
                                                    source-attempt-id)
        entry (:selected-entry checkpoint)
        run-id (or (:run-id opts)
                   (str "on-prod-history-" (UUID/randomUUID)))
        phase-opts (assoc opts :run-id run-id)
        context {:run-id run-id
                 :attempt-id (str "resume-" source-attempt-id)
                 :trigger :on-prod-potted-history
                 :source-run-id source-run-id
                 :source-attempt-id source-attempt-id}
        result (runner/run-phase!
                phase-opts context :cascade-execution
                #(cascade-decision/execute-selected-cascade! entry phase-opts)
                #(select-keys % [:status :kind :cascade-digest
                                 :compiled-digest]))]
    {:schema :wm/on-prod-history-result-v1
     :target (get-in entry [:action :target])
     :run-id run-id
     :source-run-id source-run-id
     :source-attempt-id source-attempt-id
     :selection-ran false
     :clicks-spent 0
     :result (cascade-decision/persistable-cascade-execution result)}))

(defn continue-on-prod-cascade!
  "Resume a sealed production selection through cascade compilation and then
  consume its certified frontier through the verified continuation bridge.
  This runs in the serving JVM, never selects, and never spends a click.

  Production callers must supply :cascade-capability-executors and
  :cascade-close-fn. Their absence is a typed frontier, never synthetic
  success."
  [{:keys [cascade-capability-executors cascade-close-fn cascade-failure-fn] :as opts}]
  (let [;; Ordinary run-opportunity! installs this context before any Agency
        ;; contact. A selection-free production continuation must do the same,
        ;; otherwise the first capability dispatch fails outside the ledger.
        ;; The run id is fixed here, not inside resume, so the dispatches the
        ;; executors make register under the same run as the resume phase.
        opts (cond-> opts
               (nil? (:run-id opts))
               (assoc :run-id (str "on-prod-history-" (UUID/randomUUID)))
               (nil? (:click-id opts))
               (assoc :click-id
                      (str "potted-history:" (:source-run-id opts) "/"
                           (:source-attempt-id opts)))
               (nil? (:registered-run/job-ledger opts))
               (assoc :registered-run/job-ledger
                      (atom {:order [] :jobs {}}))
               (nil? (:job-liveness/state opts))
               (assoc :job-liveness/state (atom [])))
        resumed (resume-on-prod-cascade! opts)
        ready (:result resumed)
        action-resolution (resolve-action-decision opts)]
    (if-not (= :cascade-ready (:status ready))
      (assoc resumed :continuation
             {:status :error :kind :continuation-cascade-not-ready
              :repair {:result ready}})
      (assoc resumed :continuation
             (if-not (= :ready (:status action-resolution))
               action-resolution
               (cascade-continuation/continue-certified-cascade!
              {:ready ready
               :action-decision (:decision action-resolution)
               :executable-cascade-root
               (or (:executable-cascade-root opts)
                   cascade-decision/default-executable-cascade-root)
               :execution-journal-root
               (or (:execution-journal-root opts)
                   cascade-decision/default-execution-journal-root)
               :executors (or cascade-capability-executors
                              (production-cascade-executors (assoc opts :target (:target resumed))))
               :close-fn
               (or cascade-close-fn
                   (cascade-continuation/production-close-adapter
                    {:root (or (:cascade-continuation-close-root opts)
                               default-cascade-continuation-close-root)
                     :source-run-id (:source-run-id opts)
                     :source-attempt-id (:source-attempt-id opts)}))
               :failure-fn
               (or cascade-failure-fn
                   (cascade-continuation/production-failure-adapter
                    {:root (or (:cascade-continuation-failure-root opts)
                               default-cascade-continuation-failure-root)
                     :source-run-id (:source-run-id opts)
                     :source-attempt-id (:source-attempt-id opts)}))}))))))
