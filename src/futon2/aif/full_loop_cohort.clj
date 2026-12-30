(ns futon2.aif.full-loop-cohort
  "Append-only evidence store for a preregistered full-loop cohort.

  The unit is a scheduler opportunity, not a successful build. Checkpoint
  payloads use the existing flight calculus: a grounded term or a typed sorry.
  State is derived from immutable event files; no summary is authoritative."
  (:require [futon2.data-paths :as data-paths]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.pprint :as pp]
            [clojure.string :as str]
            [futon2.aif.close-retention :as close-retention]
            [futon2.aif.evidence-manifest :as evidence-manifest]
            [futon2.aif.fold :as fold]
            [futon2.aif.interpretation-evidence :as interpretation-evidence]
            [futon2.aif.load-identity :as load-identity])
  (:import [java.nio.channels FileChannel]
           [java.nio.charset StandardCharsets]
           [java.nio.file Files Path StandardOpenOption]
           [java.security MessageDigest]
           [java.time Instant]))

(load-identity/register! *ns* *file*)

(def default-preregistration
  "/home/joe/code/futon2/holes/labs/M-aif-full-loop-46/cohort.edn")

(def default-data-root (data-paths/path "wm-full-loop"))

(def max-checkpoint-bytes
  "Hard durability/readback bound for one cohort event. Historical selection
  payloads have amplified retained evidence into 164 MB and 2.38 GB records;
  neither the writer nor lineage discovery may materialize such a record in
  memory. 32 MiB is above the largest known legitimate checkpoint (< 7 MiB)."
  (* 32 1024 1024))

(def checkpoint-order
  [:time-step :selection :construction :dispatch :build :adjudication :closed])

(def outcome-kinds
  "Valid outcome classifications for full-loop ATTEMPT close checkpoints.
  These are the outcomes that can appear in a cohort attempt's :closed
  checkpoint. :cohort-complete is NOT here — it is a scheduler-level signal
  formerly returned by the runner when the cohort is exhausted, not an attempt
  outcome; it and the R14 trial outcomes are in no-attempt-click-outcomes,
  which tripwire T3 also accepts."
  #{:grounded-change :grounded-progress :already-satisfied :grounded-no-change :artifact-only :abstained :no-selection
    :agent-unavailable :guardrail-refusal :dispatch-failed :build-failed
    :substrate-unavailable :incomplete :cancelled
    :historical-verification-awaiting-validation
    :historical-verification-refused})

(def no-attempt-click-outcomes
  "Click outcomes that open no attempt, so no attempt :closed checkpoint can
  carry them: :cohort-complete (the scheduler's stopping signal) and the
  R14 trial results of a click t (piece 5g, full_loop_runtime.clj), which
  record a choice or refuse before any run starts.

  Kept apart from outcome-kinds on purpose (claude-32, 5g part 2 Q2):
  outcome-kinds is machine C's support (ruled_outcome_c.clj), and every
  member of it becomes a named-zero disposition there. These outcomes are
  not attempt outcomes and must not enter it. Tripwire T3 accepts both
  sets.

  :outer-selection-refused is the outcome of an outer refusal outside the
  trial set (rehearsal defect D5): it refuses before any run starts."
  #{:cohort-complete :outer-selection-refused
    :trial-stopped :trial-awaiting-ending :trial-ending-unrecoverable
    :trial-ending-defect :trial-choice-tie
    :trial-complete-unclosed :trial-open-at-click-1-write
    :trial-scoring-inputs-absent :trial-g-absent})

(defn- refuse-oversized-checkpoint! [path size]
  (throw (ex-info "Cohort checkpoint exceeds the bounded event size"
                  {:failure-kind :cohort-checkpoint-oversized
                   :reason :checkpoint-size-limit-exceeded
                   :path (str path)
                   :size-bytes size
                   :max-bytes max-checkpoint-bytes})))

(defn read-edn [path]
  (let [file (io/file path)
        size (Files/size (.toPath file))]
    (when (> size max-checkpoint-bytes)
      (refuse-oversized-checkpoint! (.getAbsolutePath file) size))
    (edn/read-string (slurp file))))

(defn typed-sorry? [x]
  (and (map? x) (keyword? (get-in x [:sorry :kind]))))

(defn grounded-term? [x]
  (and (map? x) (contains? x :judgment) (contains? x :ground)
       (some? (:ground x))))

(defn cell? [x]
  (or (grounded-term? x) (typed-sorry? x)))

(defn- checkpoint-cell-errors* [p checkpoint cell fold-contract?]
  (cond
    (typed-sorry? cell) []
    (not (grounded-term? cell)) [:not-a-flight-cell]
    :else
    (let [required (set (get-in p [:checkpoint-contract checkpoint]))
          judgment (:judgment cell)
          present (set (keys judgment))
          missing-top (mapv (fn [k] [:missing-judgment-key k])
                            (sort (remove present required)))
          code-required (when (= :time-step checkpoint)
                          (disj (set (get-in p [:machine-evolution
                                               :per-attempt-provenance]))
                                :semantic-epoch))
          code-present (set (keys (:code-state judgment)))
          missing-code (mapv (fn [k] [:missing-code-state-key k])
                             (sort (remove code-present code-required)))
          wiring-errors
          (when (and fold-contract? (= :construction checkpoint))
            (let [wiring (:wiring judgment)
                  fold-output (:fold-output judgment)
                  validation (fold/validate-fold-output-v1 fold-output)
                  refusal? (= :refusal (:fold/schema validation))
                  correspondence (when (and (:ok validation) (not refusal?))
                                   (fold/validate-fold-correspondence
                                    fold-output (:patterns judgment)))]
              (cond-> []
                (not (:ok validation))
                (into (mapv (fn [finding]
                              [:invalid-fold-output (:finding finding)])
                            (:findings validation)))
                (and (:ok validation) refusal? (some? wiring))
                (conj :refusal-cannot-carry-wiring)
                (and (:ok validation) (not refusal?) (not= wiring (:wiring fold-output)))
                (conj :checkpoint-wiring-mismatch)
                (and (:ok validation) (not refusal?)
                     (not= (:sorries judgment) (:policy-holes fold-output)))
                (conj :checkpoint-policy-holes-mismatch)
                (and correspondence (not (:ok correspondence)))
                (into (mapv (fn [finding]
                              [:fold-correspondence (:finding finding)])
                            (:findings correspondence))))))]
      (into (into missing-top missing-code) wiring-errors))))

(defn checkpoint-cell-errors [p checkpoint cell]
  (checkpoint-cell-errors* p checkpoint cell true))

(def ^:private cohort-contracts
  (delay
    (some-> "wm/cohort-contracts.edn" io/resource slurp edn/read-string)))

(defn recorded-contract
  "The contract a recorded attempt is read under. Only a full revision in the
  declared set selects the earlier contract; any other record, including one
  with no full revision, is read under the current contract, as it was before
  the earlier contract could be selected at all."
  [first-event]
  (let [contracts @cohort-contracts
        revision (get-in first-event [:payload :judgment :code-state :git-sha])
        full? (and (string? revision) (some? (re-matches #"[0-9a-f]{40}" revision)))]
    {:kind (if (and full? (contains? (:pre-enriched-fold contracts) revision))
             :pre-enriched-fold
             :enriched-fold-v1)
     :source-revision (if full? revision {:absent :no-full-revision-recorded})
     :boundary (get-in contracts [:boundary :commit])}))

(defn recorded-checkpoint-cell-errors [p contract checkpoint cell]
  (checkpoint-cell-errors* p checkpoint cell
                           (not= :pre-enriched-fold (:kind contract))))

(defn preregistration-errors [p]
  (cond-> []
    (not (keyword? (:cohort/id p)))
    (conj :cohort-id-must-be-keyword)

    ;; The protocol invariant is a definite preregistered stopping target;
    ;; its magnitude belongs to each cohort's document (was pinned to the
    ;; first cohort's 40 before wm-outer-loop-41-v1).
    (not (pos-int? (get-in p [:stopping-rule :target])))
    (conj :target-must-be-positive-integer)

    (not= checkpoint-order (:checkpoint-order p))
    (conj :checkpoint-order-mismatch)

    (not= (set (butlast checkpoint-order))
          (conj (:required-before-close p) :time-step))
    (conj :required-checkpoints-mismatch)

    (true? (get-in p [:grounded-success :artifact-only-counts?]))
    (conj :artifact-only-cannot-count)

    (not (true? (get-in p [:machine-evolution :allowed?])))
    (conj :machine-evolution-contract-required)))

(defn valid-preregistration? [p]
  (empty? (preregistration-errors p)))

(defn- cohort-name [p]
  (name (:cohort/id p)))

(defn cohort-dir
  ([p] (cohort-dir p default-data-root))
  ([p data-root] (io/file data-root (cohort-name p))))

(defn- sha256 [s]
  (let [digest (.digest (MessageDigest/getInstance "SHA-256")
                        (.getBytes ^String s StandardCharsets/UTF_8))]
    (apply str (map #(format "%02x" (bit-and 0xff %)) digest))))

(declare pin-preregistration execution-preflight)

(defn- execution-authority-value [binding]
  (let [material {:schema :wm/cohort-execution-authority-v1
                  :cohort-id (:cohort-id binding)
                  :preregistration-sha256 (:sha256 binding)
                  :data-root-sha256
                  (sha256 (.getCanonicalPath (io/file (:data-root binding))))}]
    (assoc material :authority-id
           (sha256 (pr-str (into (sorted-map) material))))))

(defn execution-context
  "Capture one validated preregistration snapshot and its deterministic
  authority namespace for a newly recorded execution.

  The declared cohort id and local attempt ordinal are not globally unique.
  This namespace additionally binds the captured preregistration bytes and the
  canonical cohort data root.  It deliberately contains no timestamp or random
  value, so every consumer can independently recompute it from server-owned
  cohort authority."
  [binding]
  (let [snapshot (:snapshot (execution-preflight binding false))]
    ;; Authority is meaningful only for the exact activated binding. The
    ;; preflight above captures the preregistration once; capacity is
    ;; deliberately irrelevant.
    {:snapshot snapshot :authority (execution-authority-value binding)}))

(defn execution-authority
  "Return the authority portion of a freshly validated execution context."
  [binding]
  (:authority (execution-context binding)))

(defn execution-identity
  "Qualify one cohort-local attempt using a validated execution authority."
  [authority attempt-id]
  (when-not (and (= :wm/cohort-execution-authority-v1 (:schema authority))
                 (keyword? (:cohort-id authority))
                 (every? #(and (string? %) (re-matches #"[0-9a-f]{64}" %))
                         [(:preregistration-sha256 authority)
                          (:data-root-sha256 authority)
                          (:authority-id authority)])
                 (string? attempt-id) (re-matches #"attempt-\d{3}" attempt-id))
    (throw (ex-info "Invalid cohort execution authority"
                    {:reason :invalid-execution-authority})))
  {:kind :runner-execution
   ;; The authority digest already commits to cohort id, preregistration bytes,
   ;; and canonical data root. Repeating an unbounded cohort name made the
   ;; otherwise valid identity exceed durable repair-store ID limits.
   :id (str "ea1-" (:authority-id authority) "--" attempt-id)})

(defn execution-provenance
  "Return the versioned authority association behind an execution identity."
  [authority attempt-id]
  (merge (execution-identity authority attempt-id)
         {:identity-version 1
          :cohort-id (:cohort-id authority)
          :cohort-sha256 (:preregistration-sha256 authority)
          :data-root-sha256 (:data-root-sha256 authority)
          :authority-id (:authority-id authority)
          :attempt-id attempt-id}))

(defrecord PinnedPreregistration [value sha256])

(defn pin-preregistration
  "Capture and validate exact preregistration bytes for one operation."
  [{:keys [preregistration cohort-id sha256] :as binding}]
  (when-not (and (= #{:preregistration :data-root :cohort-id :sha256} (set (keys binding)))
                (string? preregistration) (.isAbsolute (io/file preregistration))
                (string? (:data-root binding)) (.isAbsolute (io/file (:data-root binding)))
                (keyword? cohort-id) (nil? (namespace cohort-id))
                (string? sha256) (re-matches #"[0-9a-f]{64}" sha256))
    (throw (ex-info "Invalid execution cohort binding" {:reason :invalid-execution-cohort})))
  (let [raw (slurp preregistration)
        p (with-open [r (java.io.PushbackReader. (java.io.StringReader. raw))]
            (let [p (edn/read {:eof ::eof} r)]
              (when-not (= ::eof (edn/read {:eof ::eof} r))
                (throw (ex-info "Trailing preregistration data" {:reason :invalid-preregistration})))
              p))]
    (when-not (and (map? p) (valid-preregistration? p)
                   (= cohort-id (:cohort/id p))
                   (= sha256 (futon2.aif.full-loop-cohort/sha256 raw)))
      (throw (ex-info "Execution cohort pin mismatch" {:reason :execution-cohort-pin-mismatch})))
    (->PinnedPreregistration p sha256)))

(defn- read-preregistration [source]
  (if (instance? PinnedPreregistration source) (:value source) (read-edn source)))

(defn- printed-edn [value]
  ;; Validate the exact emitted string with the production reader. EDN types
  ;; cannot be inferred from Java classes (including custom print methods).
  (try
    (let [text (pr-str value)]
      (try
        (edn/read-string text)
        {:text text :readable? true}
        (catch Exception _ {:text text :readable? false})))
    (catch Exception _ {:text "<printing failed>" :readable? false})
    (catch StackOverflowError _ {:text "<printing overflowed>" :readable? false})))

(defn- non-edn-placeholder [text]
  (let [prefix (-> (subs text 0 (min 256 (count text)))
                   (str/replace #"[\p{Cc}\p{Cf}]" " ")
                   (str/replace #"0x[0-9a-fA-F]+" "<address>"))]
    {:payload/status :non-edn-payload
     :reason :not-round-trippable
     :summary (subs prefix 0 (min 256 (count prefix)))}))

(defn- writable-edn [value]
  (let [{:keys [text readable?]} (printed-edn value)]
    (if readable?
      {:value value :text text :changed? false}
      ;; Preserve event identity and readable sibling fields. A bad collection
      ;; value (e.g. captured dispatch args) becomes one visible placeholder;
      ;; unreadable map keys replace the map, avoiding repaired-key collisions.
      (let [replacement
            (if (and (map? value)
                     (every? (comp :readable? printed-edn) (keys value)))
              (let [fields (mapv (fn [[k v]] [k (writable-edn v)]) value)]
                (if (some (comp :changed? second) fields)
                  (into {} (map (fn [[k result]] [k (:value result)])) fields)
                  ;; A record/custom map printer can be unreadable even when
                  ;; all fields are EDN. Do not silently erase that defect.
                  (non-edn-placeholder text)))
              (non-edn-placeholder text))
            emitted (printed-edn replacement)]
        (if (:readable? emitted)
          {:value replacement :text (:text emitted) :changed? true}
          (let [placeholder (non-edn-placeholder text)]
            {:value placeholder :text (pr-str placeholder) :changed? true}))))))

(defn- assert-bounded-print! [value]
  ;; Check before `writable-edn` calls pr-str. The writer retains at most the
  ;; configured number of characters, so an explosive value cannot first
  ;; allocate a multi-gigabyte StringBuilder merely in order to be refused.
  (let [n (volatile! 0)
        count! (fn [amount]
                 (let [next (+ (long @n) (long amount))]
                   (when (> next max-checkpoint-bytes)
                     (refuse-oversized-checkpoint! :pending-write next))
                   (vreset! n next)))
        writer (proxy [java.io.Writer] []
                 (write
                   ([x]
                    (count! (if (number? x) 1 (count x))))
                   ([x offset length]
                    (count! length)))
                 (flush [])
                 (close []))]
    (binding [*out* writer]
      (pr value)
      (.flush ^java.io.Writer writer))))

(defn- write-new! [path value]
  ;; Keep the original pr-str bytes for readable values, including map order.
  ;; Non-EDN data is evidence of a payload defect, not a reason to halt the run.
  (assert-bounded-print! value)
  (let [^Path p (if (instance? Path path) path (.toPath (io/file path)))
        bytes (.getBytes (str (:text (writable-edn value)) "\n") StandardCharsets/UTF_8)]
    (when (> (alength bytes) max-checkpoint-bytes)
      (refuse-oversized-checkpoint! (str p) (alength bytes)))
    (when-let [parent (.getParent p)] (Files/createDirectories parent (make-array java.nio.file.attribute.FileAttribute 0)))
    (Files/write p bytes (into-array StandardOpenOption [StandardOpenOption/CREATE_NEW
                                                         StandardOpenOption/WRITE]))
    (str p)))

(defn- with-cohort-lock [dir f]
  (.mkdirs (io/file dir))
  (let [path (.toPath (io/file dir ".cohort.lock"))]
    (with-open [channel (FileChannel/open path
                                         (into-array StandardOpenOption
                                                     [StandardOpenOption/CREATE
                                                      StandardOpenOption/WRITE]))
                _lock (.lock channel)]
      (f))))

(defn activation-path [dir]
  (io/file dir "activation.edn"))

(defn activate!
  ([] (activate! default-preregistration default-data-root))
  ([prereg-path data-root]
   (let [raw (slurp prereg-path)
         p (edn/read-string raw)
         errors (preregistration-errors p)
         dir (cohort-dir p data-root)]
     (when (seq errors)
       (throw (ex-info "invalid full-loop preregistration" {:errors errors})))
     (with-cohort-lock dir
       #(write-new! (activation-path dir)
                    {:cohort/id (:cohort/id p)
                     :activated-at (str (Instant/now))
                     :preregistration-path prereg-path
                     :preregistration-sha256 (sha256 raw)
                     :stopping-target (get-in p [:stopping-rule :target])})))))

(defn- attempt-dirs [dir]
  (->> (or (.listFiles (io/file dir)) [])
       (filter #(.isDirectory %))
       (filter #(re-matches #"attempt-\d{3}" (.getName %)))
       (sort-by #(.getName %))
       vec))

(defn- attempt-files [attempt-dir]
  (->> (or (.listFiles (io/file attempt-dir)) [])
       (filter #(re-matches #"\d{3}-[a-z-]+\.edn" (.getName %)))
       (sort-by #(.getName %))))

(def ^:dynamic *attempt-history-read-observer*
  "Test/diagnostic observer invoked with each historical checkpoint file read."
  (fn [_] nil))

(defn attempt-events [attempt-dir]
  ;; Mutation checks remain strict: never append to a partially read attempt.
  (mapv #(read-edn (.getPath %)) (attempt-files attempt-dir)))

(defn attempt-history
  "Read historical checkpoints independently, retaining typed exclusions.
  The target of an unreadable record cannot be recovered from its bytes;
  the attempt directory identifies the excluded evidence, without guessing
  a mission. This reader is not used to authorize checkpoint appends."
  [attempt-dir]
  (reduce (fn [result file]
            (*attempt-history-read-observer* file)
            (let [read-result
                  (try {:event (read-edn file)}
                       (catch Exception e
                         {:exclusion
                          {:history/status (if (= "001-time-step.edn" (.getName file))
                                             :admission-refused :excluded)
                           :history/refusal :history-discovery-invalid
                           :target (.getName (io/file attempt-dir))
                           :target-kind :attempt
                           :path (.getAbsolutePath file)
                           :reason :unreadable-or-malformed-record
                           :error-class (.getName (class e))
                           :error-message (.getMessage e)}}))]
              (if-let [exclusion (:exclusion read-result)]
                (update result :exclusions conj exclusion)
                (update result :events conj (:event read-result)))))
          {:events [] :exclusions []} (attempt-files attempt-dir)))

(defn- identity-refusal [attempt-dir]
  (let [file (io/file attempt-dir "001-time-step.edn")]
    (try
      (let [event (read-edn file)]
        (when-not (and (= :time-step (:checkpoint/type event))
                       (string? (get-in event [:payload :judgment :opportunity-id]))
                       (not (str/blank? (get-in event [:payload :judgment :opportunity-id]))))
          (throw (ex-info "Missing scheduler opportunity identity" {})))
        nil)
      (catch Exception e
        {:failure-kind :history-identity-unavailable
         :history/status :admission-refused
         :reason :cannot-prove-not-duplicate
         :target (.getName (io/file attempt-dir))
         :target-kind :attempt
         :path (.getAbsolutePath file)
         :error-class (.getName (class e))
         :error-message (.getMessage e)}))))

(defn- refuse-unknown-identities! [dir]
  (when-let [refusal (some identity-refusal (attempt-dirs dir))]
    (throw (ex-info "Cannot admit opportunity without historical identity" refusal))))

(defn- attempt-outcome [attempt-dir]
  (->> (:events (attempt-history attempt-dir))
       (filter #(= :closed (:checkpoint/type %)))
       last
       :payload
       :judgment
       :outcome))

(defn beyond-window-attempt?
  "True when this attempt was opened after the stopping target was already met."
  [attempt-dir]
  (boolean (some #(and (= :time-step (:checkpoint/type %))
                       (true? (:cohort/beyond-window? %)))
                 (:events (attempt-history attempt-dir)))))

(defn- cohort-attempt-dir? [attempt-dir]
  ;; Two kinds of attempt keep their immutable dossier without consuming the
  ;; preregistered denominator or the stopping window.
  ;;
  ;; Cancellation was introduced after cohort 46's outcome taxonomy was
  ;; preregistered.
  ;;
  ;; Beyond-window attempts are runs asked for after the target was met. A
  ;; preregistered stopping rule fixes what a cohort MEASURES; it was never
  ;; meant to decide whether the machine may work at all, and conflating the
  ;; two turned a finished cohort into a standing refusal to run — an
  ;; operator-facing bookkeeping obstacle in front of ordinary research (Joe,
  ;; 2026-09-19). The rule keeps its whole measuring force: nothing opened
  ;; after the target enters the denominator, so a closed cohort's reported
  ;; rates cannot be moved by any later run.
  (and (not= :cancelled (attempt-outcome attempt-dir))
       (not (beyond-window-attempt? attempt-dir))))

(defn- opened-opportunity-ids [dir]
  (->> (attempt-dirs dir)
       (map #(read-edn (io/file % "001-time-step.edn")))
       (keep #(get-in % [:payload :judgment :opportunity-id]))
       set))

(defn- format-attempt-id [n]
  (format "attempt-%03d" n))

(defn- next-global-attempt-number
  "Attempt ids must be unique across cohorts: every attempt-id-keyed store
  (morning-brief items, reviews, repair obligations) is global, so a second
  cohort reusing attempt-001 collides (observed 2026-07-21, cohort 41,
  FileAlreadyExistsException on the brief item). Ordinals stay per-cohort;
  only the id number is global."
  [data-root]
  (->> (or (.listFiles (io/file data-root)) [])
       (filter #(.isDirectory %))
       (mapcat #(attempt-dirs %))
       (keep #(second (re-matches #"attempt-(\d+)" (.getName %))))
       (map parse-long)
       (reduce max 0)
       inc))

(defn- event-record [p attempt-id ordinal sequence checkpoint payload]
  (let [recorded-at (str (Instant/now))
        _ (when (and (not= :closed checkpoint) (map? payload)
                     (or (contains? payload :retention-inputs)
                         (contains? payload :evidence-manifest)))
            (if (contains? payload :evidence-manifest)
              (throw (ex-info "Evidence manifest marker on non-close checkpoint"
                              {:evidence-manifest/refusal :retention-marker-misplaced
                               :checkpoint/type checkpoint}))
              (throw (ex-info "Close retention marker on non-close checkpoint"
                              {:close-retention/refusal :retention-marker-misplaced
                               :checkpoint/type checkpoint}))))
        _ (when (and (= :closed checkpoint)
                     (map? payload)
                     (contains? payload :evidence-manifest)
                     (not (contains? payload :retention-inputs)))
            (throw (ex-info "Evidence manifest requires close retention inputs"
                            {:evidence-manifest/refusal :manifest-without-retention
                             :checkpoint/type checkpoint})))
        payload (if (and (= :closed checkpoint)
                         (contains? payload :retention-inputs))
                  (let [inputs (:retention-inputs payload)
                        _ (when-not (and (map? inputs)
                                         (= #{:occurrence :state :model
                                              :admitted-evidence}
                                            (set (keys inputs))))
                            (throw
                             (ex-info "Invalid close retention input marker"
                                      {:close-retention/refusal
                                       :retention-input-shape-invalid
                                       :expected #{:occurrence :state :model
                                                   :admitted-evidence}
                                       :actual (some-> inputs keys set)})))
                        retention (close-retention/build-retention-block
                                   (assoc inputs
                                          :closed-at recorded-at
                                          :evidence-cutoff recorded-at))
                        manifest (when (contains? payload :evidence-manifest)
                                   (evidence-manifest/validate-manifest
                                    (:evidence-manifest payload)))
                        _ (when manifest
                            (evidence-manifest/verify-retention-agreement
                             manifest retention))
                        closed-instant (Instant/parse recorded-at)
                        _ (doseq [[i entry] (map-indexed vector (:entries manifest))]
                            (let [admitted-at (Instant/parse (:admitted-at entry))]
                              (when (.isAfter admitted-at closed-instant)
                                (throw
                                 (ex-info "Evidence admitted after close"
                                          {:evidence-manifest/refusal
                                           :evidence-admitted-after-close
                                           :path [:entries i :admitted-at]
                                           :admitted-at (:admitted-at entry)
                                           :closed-at recorded-at})))))
                        completed (-> payload
                                      (dissoc :retention-inputs :evidence-manifest)
                                      (assoc :close-retention retention))]
                    (cond-> completed
                      manifest (assoc :close-evidence-manifest manifest)))
                  payload)]
    {:event/schema-version 1
     :cohort/id (:cohort/id p)
     :attempt/id attempt-id
     :attempt/ordinal ordinal
     :event/sequence sequence
     :checkpoint/type checkpoint
     :recorded-at recorded-at
     :payload payload}))

(defn start-attempt!
  "Claim one natural scheduler opportunity. `cell` must ground the recorded
  opportunity and include :opportunity-id and :trigger in its judgment."
  ([cell] (start-attempt! default-preregistration default-data-root cell))
  ([prereg-path data-root cell]
   (let [p (read-preregistration prereg-path)
         dir (cohort-dir p data-root)
         judgment (:judgment cell)
         opportunity-id (:opportunity-id judgment)
         trigger (:trigger judgment)
         semantic-epoch (:semantic-epoch judgment)]
     (when-not (valid-preregistration? p)
       (throw (ex-info "invalid full-loop preregistration"
                       {:errors (preregistration-errors p)})))
     (when-not (grounded-term? cell)
       (throw (ex-info "time-step must be a grounded term" {:cell cell})))
     (when-let [errors (seq (checkpoint-cell-errors p :time-step cell))]
       (throw (ex-info "incomplete time-step checkpoint" {:errors errors})))
     (when-not (and (string? opportunity-id) (not (str/blank? opportunity-id)))
       (throw (ex-info "missing opportunity-id" {:cell cell})))
     (when-not (contains? (:allowed-triggers p) trigger)
       ;; The refusal is CORRECT and stays fail-closed: a cohort preregisters
       ;; which triggers count, so admitting an unlisted one would contaminate
       ;; the sample it is running. What was wrong is the discharge. Untyped,
       ;; this reached the runner's outer boundary as :initialization-failed and
       ;; was charged :machine-failure — a distinct repair commit plus an
       ;; independent review for a caller using an unpreregistered trigger, which
       ;; no code change fixes. Typed here so it discharges as
       ;; :cleared-precondition: preregister the trigger, or use an eligible one.
       ;; :allowed carries the eligible set so the obligation names the
       ;; precondition instead of leaving it to be guessed.
       (throw (ex-info "ineligible trigger"
                       {:trigger trigger
                        :allowed (:allowed-triggers p)
                        :outcome :incomplete
                        :failure-kind :trigger-ineligible})))
     (when-not (or (keyword? semantic-epoch)
                   (and (string? semantic-epoch) (not (str/blank? semantic-epoch))))
       (throw (ex-info "missing semantic epoch" {:cell cell})))
     (with-cohort-lock dir
       (fn []
         (when-not (.exists (activation-path dir))
           (throw (ex-info "cohort is not activated" {:cohort (:cohort/id p)})))
         (refuse-unknown-identities! dir)
         (when (contains? (opened-opportunity-ids dir) opportunity-id)
           (throw (ex-info "duplicate scheduler opportunity"
                           {:opportunity-id opportunity-id})))
         (let [all-attempt-dirs (attempt-dirs dir)
               cohort-attempt-count (count (filter cohort-attempt-dir?
                                                   all-attempt-dirs))
               ordinal (inc (count all-attempt-dirs))
               target (get-in p [:stopping-rule :target])
               ;; Past the target the attempt still runs; it is recorded
               ;; outside the preregistered window rather than refused. See
               ;; cohort-attempt-dir? for why measuring and permitting are not
               ;; the same question.
               beyond-window? (>= cohort-attempt-count target)
               attempt-id (format-attempt-id
                           (max (next-global-attempt-number data-root)
                                (inc (count all-attempt-dirs))))
               attempt-dir (io/file dir attempt-id)
               exclusions (vec (mapcat #(-> % attempt-history :exclusions)
                                       all-attempt-dirs))
               cell (if (seq exclusions)
                      (update-in cell [:judgment :history-exclusions]
                                 #(vec (distinct (concat % exclusions))))
                      cell)
               event (cond-> (event-record p attempt-id ordinal 1 :time-step cell)
                       beyond-window?
                       (assoc :cohort/beyond-window? true
                              :cohort/window {:target target
                                              :attempted cohort-attempt-count}))]
           (Files/createDirectory (.toPath attempt-dir)
                                  (make-array java.nio.file.attribute.FileAttribute 0))
           (write-new! (io/file attempt-dir "001-time-step.edn") event)
           event))))))

(defn- checkpoint-index [k]
  (.indexOf checkpoint-order k))

(def pre-author-baseline-schema :wm/pre-author-mission-baseline-event-v1)

(defn append-pre-author-baseline!
  "Durably retain the exact mission baseline after construction and before
   dispatch. This sidecar does not reinterpret or renumber checkpoint events."
  ([attempt-id cell]
   (append-pre-author-baseline! default-preregistration default-data-root attempt-id cell))
  ([prereg-path data-root attempt-id cell]
   (let [p (read-preregistration prereg-path)
         dir (cohort-dir p data-root)
         attempt-dir (io/file dir attempt-id)
         target (io/file attempt-dir "pre-author-mission-baseline.edn")]
     (when-not (and (= :wm/mission-observation-baseline-v1 (:schema cell))
                    (= :captured (:status cell))
                    (string? (:baseline-sha256 cell)))
       (throw (ex-info "invalid pre-author mission baseline"
                       {:failure-kind :invalid-pre-author-baseline :cell cell})))
     (with-cohort-lock dir
       (fn []
         (let [events (attempt-events attempt-dir)
               types (set (map :checkpoint/type events))]
           (when-not (contains? types :construction)
             (throw (ex-info "construction must precede mission baseline"
                             {:failure-kind :pre-author-baseline-too-early})))
           (when (contains? types :dispatch)
             (throw (ex-info "mission baseline must precede dispatch"
                             {:failure-kind :pre-author-baseline-too-late})))
           (let [record {:schema pre-author-baseline-schema
                         :cohort/id (:cohort/id p) :attempt/id attempt-id
                         :baseline cell}]
             (if (.isFile target)
               (let [old (read-edn target)]
                 (if (= old record) old
                   (throw (ex-info "conflicting pre-author mission baseline"
                                   {:failure-kind :pre-author-baseline-conflict}))))
               (do (write-new! target record) record)))))))))

(defn read-pre-author-baseline
  ([attempt-id]
   (read-pre-author-baseline default-preregistration default-data-root attempt-id))
  ([prereg-path data-root attempt-id]
   (let [p (read-preregistration prereg-path)
         file (io/file (cohort-dir p data-root) attempt-id
                       "pre-author-mission-baseline.edn")]
     (when (.isFile file)
       (let [record (read-edn file)]
         (when-not (= pre-author-baseline-schema (:schema record))
           (throw (ex-info "invalid retained pre-author baseline"
                           {:failure-kind :pre-author-baseline-malformed})))
         record)))))

(defn append-checkpoint!
  ([attempt-id checkpoint cell]
   (append-checkpoint! default-preregistration default-data-root attempt-id checkpoint cell))
  ([prereg-path data-root attempt-id checkpoint cell]
   (let [p (read-preregistration prereg-path)
         dir (cohort-dir p data-root)
         attempt-dir (io/file dir attempt-id)]
     (when-not (contains? (set checkpoint-order) checkpoint)
       (throw (ex-info "unknown checkpoint" {:checkpoint checkpoint})))
     (when (= :time-step checkpoint)
       (throw (ex-info "time-step is created only by start-attempt!" {})))
     (when-let [errors (seq (checkpoint-cell-errors p checkpoint cell))]
       ;; :failure-kind types this refusal for the runner's classifier;
       ;; repair-class-for keeps it :machine-failure (the 2026-09-13
       ;; fold policy-hole failure landed here as :untyped-failure).
       (throw (ex-info "invalid checkpoint cell"
                       {:failure-kind :invalid-checkpoint-cell
                        :checkpoint checkpoint :errors errors :cell cell})))
     (with-cohort-lock dir
       (fn []
         (when-not (.isDirectory attempt-dir)
           (throw (ex-info "unknown attempt" {:attempt-id attempt-id})))
         (let [events (attempt-events attempt-dir)
               last-event (last events)
               last-type (:checkpoint/type last-event)]
           (when (= :closed last-type)
             (throw (ex-info "attempt is already closed" {:attempt-id attempt-id})))
           (when (< (checkpoint-index checkpoint) (checkpoint-index last-type))
             (throw (ex-info "checkpoint order regression"
                             {:previous last-type :checkpoint checkpoint})))
           (let [sequence (inc (count events))
                 event (event-record p attempt-id (:attempt/ordinal last-event)
                                     sequence checkpoint cell)
                 filename (format "%03d-%s.edn" sequence (name checkpoint))]
             (write-new! (io/file attempt-dir filename) event)
             event)))))))

(defn- grounded-close-errors [cell]
  (let [j (:judgment cell)
        witness (:witness j)]
    (cond-> []
      (not (contains? outcome-kinds (:outcome j))) (conj :unknown-outcome)
      (and (= :grounded-progress (:outcome j)) (not (true? (:grounded? j))))
      (conj :grounded-progress-must-be-grounded)
      (and (= :grounded-progress (:outcome j)) (not (false? (:artifact-only? j))))
      (conj :grounded-progress-cannot-be-artifact-only)
      (and (= :grounded-change (:outcome j)) (not (true? (:grounded? j))))
      (conj :grounded-change-must-be-grounded)
      (and (= :grounded-change (:outcome j)) (not (false? (:artifact-only? j))))
      (conj :grounded-change-cannot-be-artifact-only)
      (and (= :grounded-change (:outcome j))
           (not (and (map? witness) (:before witness) (:after witness)
                     (true? (:resolved? witness)) (true? (:dial-moved? witness)))))
      (conj :grounded-change-requires-resolved-before-after-dial))))

(defn close-attempt!
  ([attempt-id cell]
   (close-attempt! default-preregistration default-data-root attempt-id cell))
  ([prereg-path data-root attempt-id cell]
   (let [p (read-preregistration prereg-path)
         dir (cohort-dir p data-root)
         events (attempt-events (io/file dir attempt-id))
         present (set (map :checkpoint/type events))
         missing (remove present (:required-before-close p))
         errors (when (grounded-term? cell)
                  (into (checkpoint-cell-errors p :closed cell)
                        (grounded-close-errors cell)))]
     (when-not (grounded-term? cell)
       (throw (ex-info "close must be a grounded outcome term"
                       {:failure-kind :invalid-close-cell :cell cell})))
     (when (seq missing)
       (throw (ex-info "required checkpoints missing"
                       {:failure-kind :required-checkpoints-missing
                        :missing (vec missing)})))
     (when (seq errors)
       (throw (ex-info "invalid close outcome"
                       {:failure-kind :invalid-close-outcome
                        :failure-stage :close
                        :outcome :build-failed
                        :errors errors})))
     (append-checkpoint! prereg-path data-root attempt-id :closed cell))))

(defn attempt-summary [attempt-dir]
  (let [{:keys [events exclusions]} (attempt-history attempt-dir)
        close (last (filter #(= :closed (:checkpoint/type %)) events))
        selection (last (filter #(= :selection (:checkpoint/type %)) events))
        build (last (filter #(= :build (:checkpoint/type %)) events))
        artifact-binding
        (get-in build [:payload :judgment :validation :artifact-binding])]
    {:attempt/id (:attempt/id (first events))
     :attempt/ordinal (:attempt/ordinal (first events))
     :opportunity-id (get-in (first events) [:payload :judgment :opportunity-id])
     :selected-mission (get-in selection [:payload :judgment :selected-mission])
     :closed? (boolean close)
     :outcome (get-in close [:payload :judgment :outcome])
     :grounded? (true? (get-in close [:payload :judgment :grounded?]))
     :artifact-only? (true? (get-in close [:payload :judgment :artifact-only?]))
     :artifact-binding artifact-binding
     :fresh-commit (when (and (:fresh-author? artifact-binding)
                              (:commit artifact-binding)
                              (not= (:pre-dispatch-head artifact-binding)
                                    (:commit artifact-binding)))
                     (:commit artifact-binding))
     :typed-sorries (count (filter #(typed-sorry? (:payload %)) events))
     :checkpoints (mapv :checkpoint/type events)
     :history-exclusions exclusions}))

(def ^:private max-lineage-ledger-cache-entries 384)

(defonce ^:private !lineage-ledger-cache
  (atom {:entries {} :order []}))

(defn reset-lineage-cache!
  "Clear the bounded memo of lineage ledger snapshots. Intended for tests."
  []
  (reset! !lineage-ledger-cache {:entries {} :order []})
  nil)

(defn- file-fingerprint [^java.io.File file]
  [(.getName file) (.length file) (.lastModified file)])

(defn- ledger-input-fingerprint [prereg-path p data-root]
  (let [dir (cohort-dir p data-root)
        activation (activation-path dir)]
    {:preregistration-sha256 (if (instance? PinnedPreregistration prereg-path)
                               (:sha256 prereg-path)
                               (sha256 (slurp prereg-path)))
     :attempts (mapv (fn [attempt-dir]
                       [(.getName ^java.io.File attempt-dir)
                        (mapv file-fingerprint (attempt-files attempt-dir))])
                     (attempt-dirs dir))
     :activation (when (.exists activation)
                   (file-fingerprint activation))}))

(defn- cache-ledger! [cache-key value]
  (swap! !lineage-ledger-cache
         (fn [{:keys [entries order]}]
           (let [present? (contains? entries cache-key)
                 order (cond-> order (not present?) (conj cache-key))
                 entries (assoc entries cache-key value)
                 overflow (- (count order) max-lineage-ledger-cache-entries)
                 evicted (if (pos? overflow) (subvec order 0 overflow) [])
                 order (if (pos? overflow) (subvec order overflow) order)]
             {:entries (apply dissoc entries evicted) :order order})))
  value)

(defn- ledger-uncached [p data-root]
  (let [dir (cohort-dir p data-root)
        beyond-window-ids (into #{} (comp (filter beyond-window-attempt?)
                                          (map #(:attempt/id (attempt-summary %))))
                                (attempt-dirs dir))
        recorded-attempts (mapv attempt-summary (attempt-dirs dir))
        cancelled-attempts (filterv #(= :cancelled (:outcome %))
                                    recorded-attempts)
        beyond-window-attempts (filterv #(contains? beyond-window-ids
                                                    (:attempt/id %))
                                        recorded-attempts)
        attempts (filterv #(and (not= :cancelled (:outcome %))
                                (not (contains? beyond-window-ids
                                                (:attempt/id %))))
                          recorded-attempts)
        outcomes (frequencies (keep :outcome attempts))]
    {:cohort/id (:cohort/id p)
     :protocol/version (:protocol/version p)
     :activation (when (.exists (activation-path dir))
                   (read-edn (activation-path dir)))
     :target (get-in p [:stopping-rule :target])
     :attempt-count (count attempts)
     :remaining (- (get-in p [:stopping-rule :target]) (count attempts))
     :closed-count (count (filter :closed? attempts))
     :grounded-change-count (get outcomes :grounded-change 0)
     :grounded-no-change-count (get outcomes :grounded-no-change 0)
     :artifact-only-count (get outcomes :artifact-only 0)
     :outcomes outcomes
     :attempts attempts
     :recorded-attempt-count (count recorded-attempts)
     :recorded-attempts recorded-attempts
     :history-exclusions (vec (mapcat :history-exclusions recorded-attempts))
     :semantic-strata
     [{:stratum/id :post-preregistration/cancelled
       :reason :outcome-not-in-preregistered-cohort-taxonomy
       :attempt-count (count cancelled-attempts)
       :attempts cancelled-attempts}
      {:stratum/id :post-preregistration/beyond-window
       :reason :opened-after-the-preregistered-stopping-target-was-met
       :attempt-count (count beyond-window-attempts)
       :attempts beyond-window-attempts}]}))

(defn ledger
  ([] (ledger default-preregistration default-data-root))
  ([prereg-path data-root]
   (let [p (read-preregistration prereg-path)
         before (ledger-input-fingerprint prereg-path p data-root)
         cache-key [(if (instance? PinnedPreregistration prereg-path)
                      [:pinned (:sha256 prereg-path)]
                      [:path (.getCanonicalPath (io/file prereg-path))])
                    (.getCanonicalPath (io/file data-root))
                    before]]
     (if-some [cached (get-in @!lineage-ledger-cache [:entries cache-key])]
       cached
       (let [value (ledger-uncached p data-root)
             after (ledger-input-fingerprint prereg-path p data-root)]
         ;; A concurrent mutation must never make a mixed snapshot reusable.
         (if (= before after)
           (cache-ledger! cache-key value)
           value))))))

(defn write-ledger!
  ([out-path] (write-ledger! default-preregistration default-data-root out-path))
  ([prereg-path data-root out-path]
   (let [value (ledger prereg-path data-root)]
     (io/make-parents out-path)
     (spit out-path (with-out-str (pp/pprint value)))
     out-path)))

(defn- html-escape [x]
  (-> (str x)
      (str/replace "&" "&amp;")
      (str/replace "<" "&lt;")
      (str/replace ">" "&gt;")
      (str/replace "\"" "&quot;")))

(defn render-html [value]
  (let [attempts (or (:recorded-attempts value) (:attempts value))
        activated (get-in value [:activation :activated-at])]
    (str "<!doctype html><html><head><meta charset=\"utf-8\">"
         "<title>WM full-loop cohort</title>"
         "<style>body{font:14px/1.5 system-ui,sans-serif;max-width:1100px;margin:28px;color:#202020}"
         "h1{font-size:22px}.tiles{display:flex;gap:12px;flex-wrap:wrap}.tile{padding:10px 14px;border:1px solid #d7d2c7;border-radius:7px;background:#faf8f2}.v{font-size:24px;font-weight:700}"
         "table{border-collapse:collapse;width:100%;margin-top:20px}th,td{border:1px solid #ddd;padding:5px 8px;text-align:left}th{background:#f3efe6}.muted{color:#666}</style></head><body>"
         "<h1>WM outer/full-loop cohort <span class=\"muted\">fresh evidence epoch</span></h1>"
         "<p>Protocol <code>" (html-escape (:cohort/id value)) "</code>. "
         (if activated
           (str "Activated " (html-escape activated) ".")
           "Not activated; no opportunity can yet enter the cohort.")
         " Historical artifact-only ticks are excluded.</p><div class=\"tiles\">"
         (apply str
                (for [[label n] [["attempts" (:attempt-count value)]
                                 ["remaining" (:remaining value)]
                                 ["closed" (:closed-count value)]
                                 ["outside cohort" (- (or (:recorded-attempt-count value)
                                                           (:attempt-count value))
                                                        (:attempt-count value))]
                                 ["grounded change" (:grounded-change-count value)]
                                 ["grounded no-change" (:grounded-no-change-count value)]
                                 ["artifact only" (:artifact-only-count value)]]]
                  (str "<div class=\"tile\"><div class=\"v\">" (html-escape n)
                       "</div><div>" label "</div></div>")))
         "</div><table><tr><th>#</th><th>opportunity</th><th>mission</th><th>outcome</th><th>typed sorries</th><th>checkpoints</th></tr>"
         (if (seq attempts)
           (apply str
                  (for [a attempts]
                    (str "<tr><td>" (html-escape (:attempt/ordinal a))
                         "</td><td>" (html-escape (:opportunity-id a))
                         "</td><td>" (html-escape (or (:selected-mission a) "—"))
                         "</td><td>" (html-escape (or (:outcome a) :open))
                         "</td><td>" (html-escape (:typed-sorries a))
                         "</td><td>" (html-escape (str/join " → " (map name (:checkpoints a))))
                         "</td></tr>")))
           "<tr><td colspan=\"6\" class=\"muted\">No attempts recorded.</td></tr>")
         "</table></body></html>")))

(defn write-ledgers!
  ([out-edn out-html]
   (write-ledgers! default-preregistration default-data-root out-edn out-html))
  ([prereg-path data-root out-edn out-html]
   (let [value (ledger prereg-path data-root)]
     (io/make-parents out-edn)
     (io/make-parents out-html)
     (spit out-edn (with-out-str (pp/pprint value)))
     (spit out-html (render-html value))
     {:edn out-edn :html out-html})))

(def ^:private trailing-number #"^(.*?)(\d+)(\D*)$")
(def ^:private version-suffix #"^(.*?)(-v\d+)$")

(defn- bump-last-number
  "Increment the last run of digits in S, or nil when it has none."
  [s]
  (let [[_ head n tail] (re-matches trailing-number s)]
    (when head (str head (inc (parse-long n)) tail))))

(defn successor-id
  "Bump the COHORT number of a cohort id: :wm-...-57-v1 -> :wm-...-58-v1.

  The trailing -v1 is a schema version, not the cohort number, so it is split
  off before bumping and restored afterwards. Bumping the last number outright
  produced :wm-contract-machinery-57-v2 -- a second version of the same
  exhausted cohort rather than its successor."
  [cohort-id]
  (let [s (name cohort-id)
        [_ stem vsuf] (re-matches version-suffix s)]
    (some-> (bump-last-number (or stem s))
            (str (or vsuf ""))
            keyword)))

(defn successor-preregistration
  "Derive the successor charter from an exhausted one.

  EVERYTHING EXCEPT IDENTITY IS CARRIED OVER VERBATIM. That is the whole
  safety argument for doing this without a human: the stopping rule, the
  target, :counts-as-attempt, :replacement, the casting and the population are
  the fields that could be tuned after seeing results, and none of them is
  reachable from here. Checked against the hand-made charters: cohorts 56 and
  57 differ in :cohort/id and in narrative prose only -- every machine-read
  field is byte-identical, which is what eight hand-minted cohorts were
  spending a person on.

  :succeeds and :succeeds-sha256 record the exact parent bytes this was
  derived from, so a successor can always be checked against its origin."
  [parent parent-raw now-date]
  (let [id (successor-id (:cohort/id parent))]
    (when-not id
      (throw (ex-info "Cohort id has no numeric component to succeed"
                      {:reason :cohort-id-not-successable
                       :cohort/id (:cohort/id parent)})))
    (assoc parent
           :cohort/id id
           :status :preregistered
           :registered-on now-date
           :succeeds (:cohort/id parent)
           :succeeds-sha256 (sha256 parent-raw))))

(defn- sibling-path
  "Bump the last number in PATH: .../M-aif-full-loop-57/cohort.edn -> -58/.
  cohort.edn carries no digits, so the last run is the cohort number."
  [path]
  (bump-last-number (str path)))

(defn succeed!
  "Mint and activate the successor to an exhausted cohort. Returns its binding
  shape, or nil when PARENT-PATH's cohort is not yet exhausted.

  Refuses to overwrite: if the successor charter already exists it is reused
  only when its bytes are exactly what this would have written, so two racing
  callers cannot end up with divergent charters under one id."
  ([parent-path parent-data-root]
   (succeed! parent-path parent-data-root #(subs (str (Instant/now)) 0 10)))
  ([parent-path parent-data-root now-date-fn]
   (let [parent-raw (slurp parent-path)
         parent (edn/read-string parent-raw)
         state (ledger parent-path parent-data-root)]
     (when-not (pos? (:remaining state))
       (let [succ (successor-preregistration parent parent-raw (now-date-fn))
             succ-path (sibling-path parent-path)
             succ-root (sibling-path parent-data-root)
             succ-raw (with-out-str (pp/pprint succ))]
         (when-not (and succ-path succ-root)
           (throw (ex-info "Cannot derive successor paths"
                           {:reason :cohort-paths-not-successable
                            :parent-path parent-path
                            :parent-data-root parent-data-root})))
         (io/make-parents (io/file succ-path))
         (if (.exists (io/file succ-path))
           (when-not (= (slurp succ-path) succ-raw)
             (throw (ex-info "Successor charter exists with different bytes"
                             {:reason :successor-charter-conflict
                              :path succ-path})))
           (spit succ-path succ-raw))
         (.mkdirs (io/file succ-root))
         (when-not (.exists (activation-path (cohort-dir succ succ-root)))
           (activate! succ-path succ-root))
         {:preregistration succ-path
          :data-root succ-root
          :cohort-id (:cohort/id succ)
          :sha256 (sha256 (slurp succ-path))})))))

(def ^:private max-lineage
  "A cohort chain longer than this is a loop, not a lineage."
  256)

(def ^:private lineage-identity-keys
  [:cohort/id :status :registered-on :succeeds :succeeds-sha256])

(defn verified-successor?
  "True when SUCC is THE successor of PARENT and nothing else.

  Every field outside `lineage-identity-keys` must be identical to the
  parent's, the id must be exactly what `successor-id` produces, and
  :succeeds/:succeeds-sha256 must name the parent's exact bytes. There is no
  degree of freedom here, which is the point: it is what lets a successor be
  admitted without a human re-pinning anything."
  [parent parent-raw succ]
  (and (map? succ)
       (= (:cohort/id succ) (successor-id (:cohort/id parent)))
       (= (:succeeds succ) (:cohort/id parent))
       (= (:succeeds-sha256 succ) (sha256 parent-raw))
       (= :preregistered (:status succ))
       (= (apply dissoc parent lineage-identity-keys)
          (apply dissoc succ lineage-identity-keys))))

(defn lineage-history
  "Discovery diagnostics carried alongside the four-field authority binding.
  These metadata are copied explicitly into run records; they never alter
  the pinned charter identity or authorize admission. Admission re-reads it."
  [binding]
  (::lineage-history (meta binding)))

(defn resolve-lineage!
  "Return the binding for the cohort that should take the next attempt.

  Walks the succession chain from the server-owned pinned charter, verifying
  every link against its predecessor's exact bytes, and mints the next link
  when the last one is exhausted.

  THE BINDING'S GUARANTEE IS UNCHANGED. `cohort-execution-binding.edn` and the
  source constant pinning its digest are untouched; this only follows a chain
  that is a pure function of the bytes they pin. A successor is admitted only
  when its id is exactly `successor-id` of its parent, its :succeeds and
  :succeeds-sha256 name the parent's exact bytes, and every other field is
  identical. So HTTP request data still cannot select this file, its digest or
  its paths -- it simply no longer takes a person to advance the lineage past
  an exhausted cohort (Joe, 2026-09-19)."
  [binding]
  (loop [b binding n 0]
    (when (> n max-lineage)
      (throw (ex-info "Cohort lineage exceeds its bound"
                      {:reason :cohort-lineage-runaway :from (:cohort-id binding)})))
    (let [raw (slurp (:preregistration b))
          parent (edn/read-string raw)
          refusal (some identity-refusal (attempt-dirs (cohort-dir parent (:data-root b))))
          state (when-not refusal (ledger (:preregistration b) (:data-root b)))
          exclusions (vec (distinct (concat (:history-exclusions (lineage-history b))
                                            (:history-exclusions state))))
          b (with-meta b (assoc (meta b) ::lineage-history
                               {:history-exclusions exclusions}))]
      (cond
        refusal (vary-meta b update ::lineage-history
                           assoc :history-admission-refusal refusal)
        (pos? (:remaining state)) b
        :else
        (let [succ-path (sibling-path (:preregistration b))]
          (if (.exists (io/file succ-path))
            (let [sraw (slurp succ-path)
                  succ (edn/read-string sraw)]
              (when-not (verified-successor? parent raw succ)
                (throw (ex-info "Cohort successor is not derivable from its parent"
                                {:reason :cohort-successor-not-derivable
                                 :parent (:cohort/id parent)
                                 :claimed (:cohort/id succ)
                                 :path succ-path})))
              ;; A verified successor charter can exist without its activation:
              ;; an isolated serving tree (Lucy's wm-sandbox) carries zone's
              ;; charters 58-99 but none of zone's data roots, so every
              ;; succession there stopped :cohort-not-activated after the
              ;; two attempts of a cohort. Activate it exactly as succeed!
              ;; activates a successor it mints.
              (let [succ-root (sibling-path (:data-root b))]
                (.mkdirs (io/file succ-root))
                (when-not (.exists (activation-path (cohort-dir succ succ-root)))
                  (activate! succ-path succ-root)))
              (recur (with-meta {:preregistration succ-path
                                 :data-root (sibling-path (:data-root b))
                                 :cohort-id (:cohort/id succ)
                                 :sha256 (sha256 sraw)} (meta b))
                     (inc n)))
            (recur (with-meta (succeed! (:preregistration b) (:data-root b))
                     (meta b)) (inc n))))))))

(defn execution-preflight
  "Read-only pinned cohort identity, activation and capacity validation.
  The locked start-attempt! remains authoritative for concurrent admission."
  ([binding] (execution-preflight binding true))
  ([binding require-capacity?]
   (let [snapshot (pin-preregistration binding)
         _ (refuse-unknown-identities! (cohort-dir (:value snapshot) (:data-root binding)))
         state (ledger snapshot (:data-root binding))
         activation (:activation state)]
     (when (nil? activation)
       ;; wm-click-loop-repair-25b11814: the pinned server binding named
       ;; cohort wm-contract-machinery-57-v1, whose data root had never been
       ;; activated (no activation.edn, root absent). This precondition is
       ;; what start-attempt! already types as "cohort is not activated";
       ;; folding it into the mismatch below erased the distinction and the
       ;; runner boundary charged it :machine-failure/:initialization-failed
       ;; for an operator/server precondition. Typed here so it discharges as
       ;; :cleared-precondition, like :trigger-ineligible.
       (throw (ex-info "Execution cohort is not activated"
                       {:reason :execution-cohort-activation-missing
                        :failure-kind :cohort-not-activated
                        :cohort/id (:cohort-id binding)
                        :preregistration-sha256 (:sha256 binding)
                        :data-root (:data-root binding)})))
     (when-not (and (= (:cohort-id binding) (:cohort/id activation))
                    (= (:sha256 binding) (:preregistration-sha256 activation))
                    (= (:target state) (:stopping-target activation)))
       (throw (ex-info "Execution cohort activation mismatch"
                       {:reason :execution-cohort-activation-mismatch
                        :expected {:cohort/id (:cohort-id binding)
                                   :preregistration-sha256 (:sha256 binding)
                                   :stopping-target (:target state)}
                        :actual (select-keys activation
                                             [:cohort/id :preregistration-sha256
                                              :stopping-target])})))
     (when (and require-capacity? (not (pos? (:remaining state))))
       (throw (ex-info "Execution cohort is exhausted"
                       {:reason :execution-cohort-exhausted})))
     {:cohort-id (:cohort-id binding) :target (:target state)
      :remaining (:remaining state) :snapshot snapshot})))

(defn- read-one-file [file reason]
  (try
    (with-open [r (java.io.PushbackReader. (io/reader file))]
      (let [value (edn/read {:eof ::empty} r)]
        (when (or (= ::empty value) (not= ::end (edn/read {:eof ::end} r)))
          (throw (ex-info "Invalid cohort evidence" {:reason reason})))
        value))
    (catch clojure.lang.ExceptionInfo e (throw e))
    (catch Throwable _ (throw (ex-info "Invalid cohort evidence" {:reason reason})))))

(defn- validate-closed-baseline!
  "Validate the optional durable baseline as a sidecar, never a checkpoint.
  This is integrity/occurrence validation, not new observation authority."
  [file cohort-id attempt-id]
  (let [record (read-one-file file :invalid-pre-author-baseline)
        baseline (:baseline record)]
    (when-not (and (= #{:schema :cohort/id :attempt/id :baseline} (set (keys record)))
                   (= pre-author-baseline-schema (:schema record))
                   (= cohort-id (:cohort/id record))
                   (= attempt-id (:attempt/id record))
                   (= :wm/mission-observation-baseline-v1 (:schema baseline))
                   (= :captured (:status baseline))
                   (string? (:baseline-sha256 baseline))
                   (= (:baseline-sha256 baseline)
                      (interpretation-evidence/value-digest
                       (dissoc baseline :baseline-sha256))))
      (throw (ex-info "Closed mission baseline invalid"
                      {:reason :closed-execution-unavailable
                       :failed [:pre-author-baseline]})))))

(defn- validate-closed-execution
  "Validate BINDING against its immutable preregistration, activation, and
  ledger, then return the qualified identity of one exact closed attempt.
  This is read-only and deliberately does not require remaining capacity."
  [binding attempt-id]
  (let [snapshot (pin-preregistration binding)
        p (:value snapshot)
        dir (cohort-dir p (:data-root binding))
        activation (read-one-file (activation-path dir) :invalid-cohort-activation)
        attempt-dir (io/file dir attempt-id)
        all-files (->> (or (.listFiles attempt-dir) []) (filter #(.isFile %))
                       (sort-by #(.getName %)) vec)
        baseline-file (first (filter #(= "pre-author-mission-baseline.edn"
                                         (.getName %)) all-files))
        _ (when baseline-file
            (validate-closed-baseline! baseline-file (:cohort-id binding) attempt-id))
        ;; Only this validated sidecar is exempt. Every other extra file
        ;; still participates in the strict checkpoint filename/envelope gate.
        files (filterv #(not= baseline-file %) all-files)
        events (mapv #(read-one-file % :invalid-cohort-event) files)
        first-event (first events)
        contract (recorded-contract first-event)
        authority-judgment (get-in first-event [:payload :judgment])
        authority-present? (contains? authority-judgment :execution-authority)
        stored-authority (:execution-authority authority-judgment)
        expected-authority (when authority-present?
                             (execution-authority-value binding))
        ordinal (:attempt/ordinal (first events))
        types (mapv :checkpoint/type events)
        expected-files (mapv (fn [sequence checkpoint]
                               (format "%03d-%s.edn" sequence (name checkpoint)))
                             (range 1 (inc (count checkpoint-order))) checkpoint-order)
        event-errors
        (->> events
             (map-indexed
              (fn [index event]
                (let [sequence (inc index)
                      checkpoint (nth checkpoint-order index nil)
                      envelope?
                      (and (= #{:event/schema-version :cohort/id :attempt/id
                                :attempt/ordinal :event/sequence :checkpoint/type
                                :recorded-at :payload}
                              (set (keys event)))
                           (= 1 (:event/schema-version event))
                           (= (:cohort-id binding) (:cohort/id event))
                           (= attempt-id (:attempt/id event))
                           (= ordinal (:attempt/ordinal event))
                           (= sequence (:event/sequence event))
                           (= checkpoint (:checkpoint/type event)))
                      errors (if envelope?
                               (recorded-checkpoint-cell-errors
                                p contract checkpoint (:payload event))
                               [:event-envelope])]
                  (when (seq errors)
                    {:sequence sequence :checkpoint checkpoint :errors errors}))))
             (remove nil?) vec)
        close (:payload (last events))
        failed
        (cond-> []
          (not (and (string? attempt-id) (re-matches #"attempt-\d{3}" attempt-id)))
          (conj :attempt-id-syntax)
          (not= #{:cohort/id :activated-at :preregistration-path
                  :preregistration-sha256 :stopping-target}
                (set (keys activation)))
          (conj :activation-keys)
          (not= (:cohort-id binding) (:cohort/id activation))
          (conj :cohort-id)
          (not= (:sha256 binding) (:preregistration-sha256 activation))
          (conj :preregistration-sha256)
          (not= (get-in p [:stopping-rule :target]) (:stopping-target activation))
          (conj :stopping-target)
          (not (.isDirectory attempt-dir)) (conj :attempt-directory)
          (not (pos-int? ordinal)) (conj :ordinal)
          (not= checkpoint-order types) (conj :checkpoint-order)
          (not= expected-files (mapv #(.getName %) files)) (conj :checkpoint-files)
          (seq event-errors) (conj :events)
          (not (or (not authority-present?)
                   (= expected-authority stored-authority)))
          (conj :execution-authority)
          (not (and (grounded-term? close)
                    (empty? (grounded-close-errors close))))
          (conj :grounded-close))]
    (when (seq failed)
      (throw (ex-info "Closed cohort execution unavailable"
                      (cond-> {:reason :closed-execution-unavailable
                               :failed (vec failed)}
                        (seq event-errors) (assoc :event-errors event-errors)))))
    (let [execution
          (merge
           (if authority-present?
             (execution-provenance stored-authority attempt-id)
             {:kind :runner-execution
              :identity-version 0
              :id (str (name (:cohort-id binding)) "--" attempt-id)
              :legacy-id (str (name (:cohort-id binding)) "--" attempt-id)
              :cohort-id (:cohort-id binding)
              :cohort-sha256 (:sha256 binding)
              :attempt-id attempt-id})
           {:outcome (get-in close [:judgment :outcome])})
          fold-output (get-in (nth events 2) [:payload :judgment :fold-output])]
      {:execution execution
       :recorded-contract contract
       ;; A construction checkpoint that is a typed sorry carries no fold
       ;; output under either contract; that is an absence, not a value to hash.
       :fold-output (cond
                      (= :pre-enriched-fold (:kind contract))
                      {:absent :recorded-before-fold-contract}
                      (nil? fold-output)
                      {:absent :construction-not-reached}
                      :else
                      {:status :validated :sha256 (sha256 (pr-str fold-output))})})))

(defn closed-execution
  "Validate one exact closed attempt under its recorded contract and return
  its stable execution identity/provenance map."
  [binding attempt-id]
  (:execution (validate-closed-execution binding attempt-id)))

(defn closed-execution-qualified
  "Return stable execution identity plus the recorded contract and the typed
  fold-output qualification, from the same single validation and read."
  [binding attempt-id]
  (validate-closed-execution binding attempt-id))
