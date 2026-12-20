(ns futon2.aif.prose-hole-admission
  "WM-owned admission boundary for immutable prose-to-hole proposals.

  Hazel proposes holes.  This namespace never edits those proposals: it
  classifies each residual, emits IDENTIFY preparation work where warranted,
  and appends independently reviewed admission decisions to an immutable
  JSONL ledger keyed by proposal receipt and residual key."
  (:require [cheshire.core :as json]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.data-paths :as data-paths])
  (:import [java.nio ByteBuffer]
           [java.nio.channels FileChannel]
           [java.nio.file StandardOpenOption]
           [java.security MessageDigest]
           [java.time Instant]))

(def admission-schema "wm/prose-hole-admission/1")

(def default-ledger-path
  (or (System/getenv "FUTON_WM_PROSE_HOLE_ADMISSION_LEDGER")
      (data-paths/path "wm-prose-hole-admissions" "ledger.jsonl")))

(defn- nonblank? [x]
  (and (string? x) (not (str/blank? x))))

(defn- sha256 [s]
  (format "%064x"
          (BigInteger. 1 (.digest (doto (MessageDigest/getInstance "SHA-256")
                                    (.update (.getBytes (str s) "UTF-8")))))))

(defn read-proposal [path]
  (json/parse-string (slurp path) true))

(defn proposal-errors [proposal]
  (cond-> []
    (not= "prose-to-hole/2" (:schema proposal))
    (conj :wrong-schema)
    (not= "proposed" (:standing proposal))
    (conj :not-proposed)
    (not= "proposal-valid" (get-in proposal [:checker :verdict]))
    (conj :proposal-gate-failed)
    (not (nonblank? (:receipt_digest proposal)))
    (conj :missing-receipt-digest)))

(defn residual-decision
  "Return the WM decision for one proposed residual. Defaulted judgments are
  held until Hazel produces a freshly judged successor. A concrete operation
  and completion predicate are both required for autonomous advanceability."
  [proposal residual]
  (let [key [(:receipt_digest proposal) (:residual_key residual)]
        defaults (vec (:defaulted residual))
        op (:next_operation residual)
        done (:completion_predicate residual)
        base {:proposal-key key
              :subject-id (:subject_id proposal)
              :residual-id (:id residual)
              :question (:question residual)}]
    (cond
      (seq (proposal-errors proposal))
      (assoc base :verdict :refused
             :reason :invalid-proposal
             :errors (proposal-errors proposal))

      (seq defaults)
      (assoc base :verdict :held
             :reason :defaulted-judgment
             :defaulted defaults
             :rearm {:condition :fresh-residual-judgment
                     :lineage-id (:lineage_id residual)})

      (= "required-operator" (:actionability residual))
      (assoc base :verdict :preparation
             :reason :operator-clarification-required
             :task {:kind :identify/clarify-want
                    :resolver :operator
                    :question (:question residual)})

      (= "preparation" (:actionability residual))
      (assoc base :verdict :preparation
             :reason :identify-preparation-required
             :task {:kind :identify/prepare-hole
                    :resolver (:resolver residual)
                    :operation op
                    :completion-predicate done
                    :question (:question residual)})

      (and (= "advanceable" (:actionability residual))
           (nonblank? op) (nonblank? done))
      (assoc base :verdict :admissible
             :operation op
             :completion-predicate done)

      (= "advanceable" (:actionability residual))
      (assoc base :verdict :refused
             :reason :incomplete-advanceability
             :missing (cond-> []
                        (not (nonblank? op)) (conj :next-operation)
                        (not (nonblank? done)) (conj :completion-predicate)))

      :else
      (assoc base :verdict :refused :reason :unknown-actionability))))

(defn identify-decisions [proposal]
  (mapv #(residual-decision proposal %)
        (get-in proposal [:entry :residuals])))

(defn gate-loaded-missions
  "Apply admitted IDENTIFY decisions to a loaded mission population.

  DECISIONS-BY-SUBJECT is explicit replay input, never a hidden live read.
  A mission with only held/preparation/refused residuals is marked
  unselectable and its preparation tasks are returned separately. A mission
  is left selectable only when at least one residual is :admissible."
  [loaded decisions-by-subject]
  (reduce
   (fn [out mission]
     (let [subject (str "mission:" (:id mission))
           subject-known? (contains? decisions-by-subject subject)
           decisions (vec (get decisions-by-subject subject))
           admitted (filterv #(= :admissible (:verdict %)) decisions)
           admitted? (= 1 (count admitted))
           tasks (keep :task decisions)]
       (cond-> out
         subject-known?
         (update :missions conj
                 (cond-> (assoc mission :prose-hole/decisions decisions)
                   (not admitted?)
                   (assoc :mission/unselectable-reason
                          (if (> (count admitted) 1)
                            :multiple-prose-holes-require-construction
                            :identify-preparation-not-admitted))))
         (not subject-known?) (update :missions conj mission)
         (seq tasks) (update :preparation-tasks into
                             (map #(assoc % :subject-id subject) tasks)))))
   {:missions [] :preparation-tasks []}
   (:missions loaded)))

(defn admission-record
  "Build an immutable decision record. The reviewer must be independent of the
  proposal author/seat and the admission author."
  [proposal residual decision {:keys [author reviewer admitted-at checker-revision
                                      index-digest]}]
  (let [proposal-seat (get-in proposal [:adapter :seat])]
    (when-not (nonblank? index-digest)
      (throw (ex-info "Admission requires the exact proposal-index digest"
                      {:kind :missing-index-digest})))
    (when (or (not (nonblank? author)) (not (nonblank? reviewer))
              (= author reviewer) (= proposal-seat reviewer))
      (throw (ex-info "Admission requires an independent named reviewer"
                      {:kind :non-independent-review})))
    (let [body {:schema admission-schema
                :proposal-receipt (:receipt_digest proposal)
                :residual-key (:residual_key residual)
                :subject-id (:subject_id proposal)
                :verdict (:verdict decision)
                :reason (:reason decision)
                :operation (:operation decision)
                :completion-predicate (:completion-predicate decision)
                :task (:task decision)
                :rearm (:rearm decision)
                :defaulted (:defaulted decision)
                :errors (:errors decision)
                :missing (:missing decision)
                :proposal-source (:source proposal)
                :proposal-index-digest index-digest
                :checker-revision checker-revision
                :author author :reviewer reviewer
                :admitted-at (or admitted-at (str (Instant/now)))}]
      (assoc body :admission-id (sha256 (json/generate-string body {:pretty false}))))))

(defn append-admission!
  "Append RECORD once. An exact replay is idempotent; another decision for the
  same proposal/residual key is refused rather than overwriting history."
  [ledger-path record]
  (let [file (io/file ledger-path)]
    (io/make-parents file)
    (with-open [channel (FileChannel/open (.toPath file)
                                          (into-array StandardOpenOption
                                                      [StandardOpenOption/CREATE
                                                       StandardOpenOption/READ
                                                       StandardOpenOption/WRITE]))
                lock (.lock channel)]
      (let [bytes (byte-array (.size channel))]
        (.position channel 0)
        (.read channel (ByteBuffer/wrap bytes))
        (let [prior (->> (str/split-lines (String. bytes "UTF-8"))
                         (remove str/blank?)
                         (map #(json/parse-string % true)))
              key (juxt :proposal-receipt :residual-key)
              existing (some #(when (= (key %) (key record)) %) prior)]
          (cond
            (or (= (:admission-id existing) (:admission-id record))
                (= (dissoc existing :admission-id :admitted-at)
                   (json/parse-string
                    (json/generate-string
                     (dissoc record :admission-id :admitted-at)) true)))
            {:status :already-recorded :record existing}
            existing (throw (ex-info "Admission key already has a decision"
                                     {:kind :admission-conflict :existing existing}))
            :else
            (let [line (.getBytes (str (json/generate-string record) "\n") "UTF-8")]
              (.position channel (.size channel))
              (.write channel (ByteBuffer/wrap line))
              (.force channel true)
              {:status :appended :record record})))))))

(defn append-event!
  "Append one provenance-bearing operational event and fsync it. Population
  attempts use this separate log so refusals outlive the invoking process."
  [event-path event]
  (let [file (io/file event-path)
        line (.getBytes (str (json/generate-string event) "\n") "UTF-8")]
    (io/make-parents file)
    (with-open [channel (FileChannel/open (.toPath file)
                                          (into-array StandardOpenOption
                                                      [StandardOpenOption/CREATE
                                                       StandardOpenOption/WRITE]))
                lock (.lock channel)]
      (.position channel (.size channel))
      (.write channel (ByteBuffer/wrap line))
      (.force channel true))
    event))

(defn populate-proposal!
  "Classify and append every residual in PROPOSAL. Each attempted append emits
  a durable event, including typed refusals. Intended for reviewed population
  jobs; it does not manufacture reviewer identity."
  [proposal {:keys [ledger-path event-path author reviewer checker-revision observed-at
                    index-digest]}]
  (mapv
   (fn [[residual decision]]
     (let [base {:schema "wm/prose-hole-population-event/1"
                 :proposal-receipt (:receipt_digest proposal)
                 :residual-key (:residual_key residual)
                 :subject-id (:subject_id proposal)
                 :observed-at (or observed-at (str (Instant/now)))}
           event (try
                   (let [record (admission-record
                                 proposal residual decision
                                 {:author author :reviewer reviewer
                                  :admitted-at observed-at
                                  :index-digest index-digest
                                  :checker-revision checker-revision})
                         result (append-admission! ledger-path record)]
                     (assoc base :outcome (:status result)
                            :admission-id (:admission-id record)))
                   (catch clojure.lang.ExceptionInfo e
                     (assoc base :outcome :refused
                            :refusal (merge {:message (.getMessage e)}
                                            (ex-data e)))))]
       (append-event! event-path event)))
   (map vector (get-in proposal [:entry :residuals])
        (identify-decisions proposal))))

(defn- record->decision [record]
  (let [task (cond-> (:task record)
               (get-in record [:task :kind])
               (update :kind keyword)
               (get-in record [:task :resolver])
               (update :resolver keyword))
        rearm (cond-> (:rearm record)
                (get-in record [:rearm :condition])
                (update :condition keyword))]
    (-> (select-keys record [:reason :operation :completion-predicate
                             :defaulted :errors :missing])
        (assoc :task task :rearm rearm
               :verdict (some-> (:verdict record) keyword)
               :proposal-key [(:proposal-receipt record) (:residual-key record)]
               :subject-id (:subject-id record)))))

(defn read-admission-ledger
  "Replay the immutable admission ledger as selection input. Missing is an
  empty established ledger. Malformed lines, digest damage, duplicate keys,
  and conflicting decisions are typed refusals; callers must not fall back to
  selecting from prose alone."
  ([] (read-admission-ledger default-ledger-path))
  ([ledger-path]
   (let [file (io/file ledger-path)]
     (if-not (.exists file)
       {:status :read :path ledger-path :records 0 :decisions-by-subject {}}
       (try
         (let [records (->> (str/split-lines (slurp file))
                            (remove str/blank?)
                            (mapv #(json/parse-string % true)))
               keys (mapv (juxt :proposal-receipt :residual-key) records)
               invalid (some (fn [record]
                               (let [body (dissoc record :admission-id)]
                                 (when (or (not= admission-schema (:schema record))
                                           (not= (:admission-id record)
                                                 (sha256 (json/generate-string body
                                                                               {:pretty false}))))
                                   record)))
                             records)]
           (cond
             invalid {:status :refused :reason :admission-integrity-failed
                      :path ledger-path :admission-id (:admission-id invalid)}
             (not= (count keys) (count (set keys)))
             {:status :refused :reason :duplicate-admission-key :path ledger-path}
             :else
             {:status :read :path ledger-path :records (count records)
              :decisions-by-subject
              (->> records
                   (group-by :subject-id)
                   (reduce-kv (fn [m subject rs]
                                (assoc m subject (mapv record->decision rs))) {}))}))
         (catch Throwable t
           {:status :refused :reason :admission-ledger-unreadable
            :path ledger-path :message (.getMessage t)}))))))
