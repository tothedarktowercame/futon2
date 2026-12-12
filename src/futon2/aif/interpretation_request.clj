(ns futon2.aif.interpretation-request
  "Prepare an intermediate unjudged request. No construction or runner caller yet.
  Snapshots are companions for the later interpretation receipt, not a new ledger."
  (:require [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.string :as str]
            [futon2.aif.interpretation-evidence :as evidence]
            [futon2.aif.mission-registry :as registry]
            [futon2.aif.write-stamp :as write-stamp]
            [futon2.data-paths :as data-paths])
  (:import [java.nio.file Files StandardCopyOption StandardOpenOption]
           [java.time Instant]
           [java.util.concurrent TimeUnit]))

(def retrievers
  [{:kind :embedding
    :implementation (data-paths/local-path "/home/joe/code/futon3a/holes/labs/M-memes-arrows/cascade_construct.py")
    :index (data-paths/local-path "/home/joe/code/futon3a/resources/notions/minilm_pattern_embeddings.json") :k 40}
   {:kind :tier0 :implementation (data-paths/local-path "/home/joe/code/futon6/scripts/cas_select.py")
    :index (data-paths/local-path "/home/joe/code/futon3/resources/sigils/patterns-index.tsv") :k 8}])
(def library-root (data-paths/local-path "/home/joe/code/futon3/library"))
(def timeout-ms 30000)
(defn- refuse! [kind data]
  (throw (ex-info "Interpretation request refused" (assoc data :interpretation/refusal kind))))
(defn- need! [condition kind data] (when-not condition (refuse! kind data)))

;; Write attribution for pinned evidence snapshots. Pins write into the
;; attempt's evidence tree during a click; each one claims its snapshot file
;; in the click's stamp file through futon2.aif.write-stamp. The stamp root
;; is bound by captured-request! (derived from the authorized identity's
;; data-root); pins made without it (preselection proposals) are not stamped
;; and still succeed. Failures are counted, never thrown: pinning is on the
;; run's critical path, stamping is bookkeeping.
(def ^:dynamic *pinned-write-stamp-root* nil)
(def ^:private pinned-stamp-failures (atom 0))
(defn pinned-stamp-failure-count [] @pinned-stamp-failures)

(defn- stamp-pinned-write! [^java.io.File dest]
  (when *pinned-write-stamp-root*
    (try
      (write-stamp/record-in-context!
       {:root *pinned-write-stamp-root*
        :writer "interpretation-request/pin!"
        :path dest})
      (catch Exception _
        (swap! pinned-stamp-failures inc)))))

(defn resolve-target [action]
  (if (= :advance-ticket (:type action))
    (registry/ticket-entry (:target action))
    (some #(when (= (:target action) (:id %)) %) (:missions (registry/load-missions-cached)))))

(defn tension-selection
  "Ruled lifecycle sections, otherwise mission body; tickets always use body.
  Citations are contiguous retained lines, never reconstructed or paraphrased."
  [kind source text]
  (let [lines (vec (str/split-lines text))
        headings (keep-indexed (fn [i line]
                                (when-let [[_ hashes title] (re-matches #"^(#{1,6})\s+(.+)$" line)]
                                  {:i i :level (count hashes) :title title})) lines)
        title (or (:i (first (filter #(= 1 (:level %)) headings))) -1)
        lifecycle (when (= kind :mission)
                    (filter #(re-find #"(?i)\b(IDENTIFY|MAP|DERIVE)\b" (:title %)) headings))
        rule (cond (seq lifecycle) :lifecycle-sections (= kind :ticket) :ticket-body :else :mission-body)
        eligible (if (seq lifecycle)
                   (set (mapcat (fn [{:keys [i level]}]
                                  (range (inc i) (or (:i (first (filter #(and (> (:i %) i) (<= (:level %) level)) headings)))
                                                    (count lines)))) lifecycle))
                   (set (range (inc title) (count lines))))
        metadata? #(re-find #"(?i)^\s*(?:[-*]\s+)?(?:\*\*)?(?:parent|date|owner|driver|home|lifecycle|reviewer|opened|closed|cross-references|priority|severity|created|updated|status(?:\s*\([^)]*\))?)\s*(?:\*\*)?:|(?i)^\s*(?:\*\*)?dispatched by\b" %)
        front-end (or (:i (first (filter #(> (:i %) title) headings))) (count lines))
        metadata-lines (:excluded
                        (reduce (fn [{:keys [active excluded]} [i line]]
                                  (let [marker (boolean (metadata? line))
                                        continuation (and active (< i front-end) (not (str/blank? line)))
                                        omit (or marker continuation)]
                                    {:active (and (< i front-end) omit)
                                     :excluded (cond-> excluded omit (conj i))}))
                                {:active false :excluded #{}} (map-indexed vector lines)))
        kept (filter #(and (not= % title) (not (contains? metadata-lines %))) (sort eligible))
        groups (reduce (fn [groups i]
                         (if (= i (some-> groups peek peek inc))
                           (conj (pop groups) (conj (peek groups) i))
                           (conj groups [i]))) [] kept)
        citations (keep (fn [indices]
                          (let [a (first indices) b (inc (last indices)) body (subvec lines a b)]
                            (when (some #(and (not (str/blank? %)) (not (re-matches #"#+.*|---+" %))) body)
                              {:source source :lines [(inc a) b] :quote (str/join "\n" body)}))) groups)]
    {:tension-rule rule :citations (vec citations)}))

(defn tension-citations [kind source text]
  (:citations (tension-selection kind source text)))

(defn- read-bytes [path]
  (try (Files/readAllBytes (.toPath (io/file path)))
       (catch Exception e
         (refuse! :interpretation/source-unavailable {:path (str path) :reason (.getMessage e)}))))

(defn- revision [path]
  (let [dir (str (.getParentFile (io/file path)))
        inside (shell/sh "git" "-C" dir "rev-parse" "--is-inside-work-tree")]
    (if (and (not (zero? (:exit inside)))
             (str/includes? (:err inside) "not a git repository"))
      "untracked:not-in-git-work-tree"
      (let [r (shell/sh "git" "-C" dir "rev-parse" "HEAD")]
        (need! (zero? (:exit r)) :interpretation/source-revision-unavailable {:path path :stderr (:err r)})
        (str/trim (:out r))))))
(defn- pin! [dir path revision-fn]
  (let [file (io/file path)
        path (.getCanonicalPath file)
        bs (read-bytes file)
        digest (evidence/sha256 bs)
        version (revision-fn path)
        name (str (evidence/value-digest path) "-" digest ".source")
        dest (io/file dir name)]
    (if (.exists dest)
      (need! (= digest (evidence/sha256 (Files/readAllBytes (.toPath dest))))
             :interpretation/source-changed {:path path})
      ;; write the snapshot to a TEMP file and ATOMICALLY MOVE it into
      ;; place: a snapshot that is visible at DEST is therefore always
      ;; COMPLETE, so a thread losing the race (the move finds DEST
      ;; already present, or on POSIX replaces it with identical bytes)
      ;; can compare digests on a single read and never sees the winner's
      ;; half-written file. This replaces a time-bounded re-read, which
      ;; under load gave up while the winner was still writing and
      ;; refused :interpretation/source-changed for bytes that matched
      ;; (2026-09-30 flake: flight-ask-test saw :request-refused needs;
      ;; in production that silently loses an ask).
      ;; `nanoTime` is not a unique-name allocator: concurrent callers can
      ;; observe the same clock tick, share one temp path, and one move then
      ;; removes the other's source.  Let the filesystem create the temp name
      ;; exclusively before any bytes are written.
      (let [tmp-path (Files/createTempFile (.toPath (io/file dir))
                                           (str "." (.getName dest) ".")
                                           ".tmp"
                                           (make-array java.nio.file.attribute.FileAttribute 0))]
        (try
          (Files/write tmp-path bs (into-array StandardOpenOption
                                               [StandardOpenOption/TRUNCATE_EXISTING
                                                StandardOpenOption/WRITE]))
          (Files/move tmp-path (.toPath dest)
                      (into-array StandardCopyOption [StandardCopyOption/ATOMIC_MOVE]))
          (stamp-pinned-write! dest)
          (catch java.nio.file.FileAlreadyExistsException _
            ;; another request moved the same snapshot in first
            (need! (= digest (evidence/sha256 (Files/readAllBytes (.toPath dest))))
                   :interpretation/source-changed {:path path}))
          (finally
            (Files/deleteIfExists tmp-path)))))
    {:requested-path (.getAbsolutePath file) :canonical-path path :byte-count (alength bs)
     :source {:id (str path "#" digest) :path path :file name :sha256 digest :revision version}
     :bytes bs :snapshot (.getAbsolutePath dest)}))

(defn python-retrieve!
  "Bounded subprocess; executable code and indices are checked by prepare! around this call."
  [request]
  (let [proc (.start (ProcessBuilder.
                     ^java.util.List [(data-paths/local-path
                                       "/home/joe/code/futon3a/.venv/bin/python3") "-B"
                                      (data-paths/local-path
                                       "/home/joe/code/futon2/scripts/interpretation_retrieve.py")]))
        out (future (slurp (.getInputStream proc))) err (future (slurp (.getErrorStream proc)))]
    (with-open [w (io/writer (.getOutputStream proc))] (.write w (json/generate-string request)))
    (if (.waitFor proc timeout-ms TimeUnit/MILLISECONDS)
      (do (need! (zero? (.exitValue proc)) :interpretation/retriever-failed
                 {:exit (.exitValue proc) :stderr @err})
          (let [rows (json/parse-string @out true)]
            (need! (sequential? rows) :interpretation/retriever-response-invalid {:stdout @out})
            (vec rows)))
      (do (.destroyForcibly proc)
          (refuse! :interpretation/retriever-timeout {:timeout-ms timeout-ms})))))

(defn- library-paths []
  (->> (.listFiles (io/file library-root)) (filter #(.isDirectory %))
       (mapcat #(or (.listFiles %) []))
       (filter #(and (.isFile %) (str/ends-with? (.getName %) ".flexiarg")))
       (map #(.getCanonicalPath %)) sort vec))

(defn normalize-rows
  "Preserve qualified IDs; resolve bare IDs only against the captured library.
  Ambiguous/unresolved rows retain the raw response and do not become candidates."
  [rows library]
  (let [qualified (map #(str/replace (:relative %) #"\.flexiarg$" "") library)
        by-stem (group-by #(last (str/split % #"/")) qualified)]
    (reduce (fn [result [i row]]
              (let [id (or (:pattern_id row) (:pattern row))
                    matches (if (and (string? id) (str/includes? id "/")) [id] (distinct (get by-stem id)))
                    failure (cond (not (and (string? id) (not (str/blank? id)))) :interpretation/retriever-response-invalid
                                  (> (count matches) 1) :interpretation/ambiguous-pattern-id
                                  (empty? matches) :interpretation/unresolved-pattern-id)]
                (if failure
                  (update result :failures conj {:kind failure :rank (inc i) :raw row :matches (vec matches)})
                  (update result :candidates conj {:pattern (first matches) :rank (inc (count (:candidates result)))
                                                   :retriever-rank (inc i) :raw row :judgment :unjudged}))))
            {:candidates [] :failures []} (map-indexed vector rows))))

(defn query-time-slice
  "Pure projection of one captured retrieval into the query-time library slice.
   Candidates retain both their normalized rank and retriever rank. Retrieval
   failures are typed and never become candidates. Pins and source revisions
   make the result independently auditable by request preparation and, later,
   selection."
  [request]
  (let [runs (get-in request [:retrieval :runs])
        sources-by-id (into {} (map (juxt :id identity)) (:sources request))
        library-source-ids (->> runs
                                (mapcat #(get-in % [:parameters :library-sources] []))
                                distinct
                                vec)
        candidates (->> runs
                        (mapcat (fn [run]
                                  (map #(assoc % :retriever (:retriever run))
                                       (:candidates run))))
                        (map-indexed (fn [i candidate]
                                       (assoc candidate :slice-rank (inc i))))
                        vec)
        failures (->> runs
                      (mapcat (fn [run]
                                (concat
                                 (map #(assoc % :retriever (:retriever run))
                                      (:row-failures run))
                                 (map #(assoc % :retriever (:retriever run))
                                      (:failures run)))))
                      vec)]
    {:schema :wm/query-time-library-slice-v1
     :target (get-in request [:target :id])
     :query (get-in request [:retrieval :query])
     :candidates candidates
     :failures failures
     :slice-size (count candidates)
     :library-size (count library-source-ids)
     :retriever-runs runs
     :source-revisions (mapv #(select-keys % [:id :path :sha256 :revision])
                             (:sources request))
     :library-pins (mapv sources-by-id library-source-ids)}))

(defonce ^:private !library-pins-memo
  ;; Pinned library listings, keyed on [evidence-dir library-revision]: the
  ;; whole-library pin (sha256 + git rev-parse per file, ~1415 files) is
  ;; computed once per library HEAD and reused across wants of a click. A
  ;; library commit changes the revision, hence the key, hence re-pins; the
  ;; key is never time. Bounded: old revisions are dropped past 32 entries.
  (atom {}))

(defn- pinned-library
  "Pin each of PATHS into DIR, once per (DIR, library revision). REVISION-FN
   pins the key: it is called on the first library path (all library files
   share one repo HEAD). REGISTER! performs the per-request registration
   (on-capture, sources/pins) for each pin, memo hit or miss, with the pin's
   index in PATHS so registration order stays deterministic when the
   retriever runs execute concurrently. Cached pins
   drop :bytes: library pins are read for :snapshot/:source-id/:byte-count
   only, and retaining ~1415 files' bytes per revision serves nothing."
  [dir paths revision-fn register!]
  (if (empty? paths)
    []
    (let [rev (revision-fn (first paths))
          key [(str (.getCanonicalFile (io/file dir))) rev]
          cached (get @!library-pins-memo key)]
      (if cached
        (vec (map-indexed (fn [i p] (register! i p)) cached))
        (let [fresh (mapv (fn [path] (dissoc (pin! dir path revision-fn) :bytes)) paths)]
          (swap! !library-pins-memo
                 (fn [m] (assoc (if (< (count m) 32) m {}) key fresh)))
          (vec (map-indexed (fn [i p] (register! i p)) fresh)))))))

(defn- captured-request!
  "Pin target and retrieval inputs; return unjudged candidates only.
   Shared by authorized interpretation requests and preselection proposals."
  [action identity root entry {:keys [revision-fn retrieve-fn retriever-specs library-fn now on-capture
                                     citations-fn]
                         :or {revision-fn revision retrieve-fn python-retrieve!
                              retriever-specs retrievers library-fn library-paths
                              on-capture (fn [_]) now #(str (Instant/now))}}]
  (need! (and (= 2 (count retriever-specs))
              (= #{:embedding :tier0} (set (map :kind retriever-specs))))
         :interpretation/retriever-set-invalid {})
  (let [dir (io/file root "evidence")
         ;; ROOT is where this request WRITES (pins here, the retriever's
         ;; temp dir beside them).  An evidence root that cannot be created
         ;; or written refuses here, naming the path, instead of failing later
         ;; inside pin!.
         _ (need! (and (or (.isDirectory dir) (.mkdirs dir)) (.canWrite dir))
                  :interpretation/evidence-root-unwritable
                  {:path (.getAbsolutePath dir)})
         ;; Stamp root follows the write-stamp convention used by the other
         ;; WM writers: the stamp directory sits beside the cohort data-root.
         ;; Only an authorized identity names that root; preselection
         ;; proposals (identity nil) pin without stamps.
         stamp-root (when (map? identity)
                      (io/file (.getParentFile (io/file (.getCanonicalPath
                                                          (io/file (:data-root identity)))))
                              "wm-write-stamps"))
         click-context write-stamp/*click-context*
         stamp-click-context! (fn [f]
                                (fn [& args]
                                  ;; pmap workers run on other threads and
                                  ;; would otherwise pin without the click
                                  ;; identity of this request's run
                                  (binding [*pinned-write-stamp-root* stamp-root
                                            write-stamp/*click-context* click-context]
                                    (apply f args))))
         target-pin (binding [*pinned-write-stamp-root* stamp-root]
                       (pin! dir (:path entry) revision-fn))
         _ (on-capture (:source target-pin))
         pinned-at (now)
         kind (if (= :advance-ticket (:type action)) :ticket :mission)
         ;; CITATIONS-FN (source-id text -> citations) replaces the tension
         ;; rule when the request is for one want: the query is then the
         ;; criterion that want was read from (futon2.aif.want-interpretation).
         tension (let [src (get-in target-pin [:source :id])
                       text (String. ^bytes (:bytes target-pin) "UTF-8")]
                   (if citations-fn
                     {:tension-rule :want-criterion :citations (vec (citations-fn src text))}
                     (tension-selection kind src text)))
         citations (:citations tension)
         _ (need! (seq citations) :interpretation/no-citable-tension
                  {:identity identity :action action :sources [(:source target-pin)]})
         query (str/join "\n\n" (map :quote citations))
         sources (atom [(:source target-pin)])
         ;; pins carry a sort key ([0]=target, [1 run 0/1]=run code/index,
         ;; [2 i]=library i): the retriever runs capture concurrently, so the
         ;; request's observable pin order is sorted, not arrival order
         pins (atom [[[0] target-pin]])
         register! (fn [k p] (on-capture (:source p)) (swap! sources conj (:source p)) (swap! pins conj [k p]) p)
         ;; both retriever runs name the same implementation/index files;
         ;; under concurrency each path is pinned once (a shared delay), and
         ;; each run still registers its own pin and records its own failure
         pin-delays (atom {})
         capture! (fn [k path]
                    (let [d (or (get @pin-delays path)
                                (get (swap! pin-delays
                                            #(if (contains? % path) %
                                                 (assoc % path (delay (pin! dir path revision-fn)))))
                                     path))]
                      (register! k @d)))
         library-pins (delay
                        (mapv (fn [p]
                                (let [f (io/file (:canonical-path p))]
                                  {:snapshot (:snapshot p) :source-id (get-in p [:source :id])
                                   :relative (str (.getName (.getParentFile f)) "/" (.getName f))}))
                              (pinned-library dir (library-fn) revision-fn
                                              (fn [i p] (register! [2 i] p)))))
         ;; the retriever subprocesses (~3.8s cold start each) run
         ;; concurrently; pmap preserves configured order, and each run keeps
         ;; its own partial/failure accounting and per-subprocess timeout
         runs (vec (pmap
                    (stamp-click-context!
                     (fn [[r {:keys [kind implementation index k]}]]
                      (let [partial (atom {:retriever (name kind) :version "unavailable"
                                           :index-source {:status :none :reason :capture-failed}
                                           :parameters {:k k :scope (if (= kind :tier0) :whole-index :embedding-index)}
                                           :candidates [] :failures []})]
                        (try
                          (let [code (capture! [1 r 0] implementation) idx (capture! [1 r 1] index)
                           _ (swap! partial assoc :version (get-in code [:source :sha256])
                                    :index-source (get-in idx [:source :id])
                                    :parameters (assoc (:parameters @partial)
                                                       :implementation-source (get-in code [:source :id])))
                           library @library-pins
                           _ (when (= kind :tier0)
                               (swap! partial update :parameters assoc
                                      :library-sources (mapv :source-id library) :extra-library-dirs []))
                           rows (retrieve-fn {:kind (name kind) :implementation implementation
                                              :implementation_snapshot (:snapshot code)
                                              :index (:snapshot idx) :query query :k k
                                              :library library :attempt_dir (.getAbsolutePath root)})]
                       (need! (= (get-in code [:source :sha256])
                                 (evidence/sha256 (Files/readAllBytes (.toPath (io/file implementation)))))
                              :interpretation/source-changed {:path implementation})
                       (need! (sequential? rows) :interpretation/retriever-response-invalid {:retriever kind})
                       (let [normalized (normalize-rows (vec rows) library)]
                         (assoc @partial :candidates (:candidates normalized)
                                :row-failures (:failures normalized))))
                          (catch Exception e
                            (assoc @partial :failures [{:kind (or (:interpretation/refusal (ex-data e))
                                                                                :interpretation/retriever-failed)
                                                        :reason (.getMessage e) :details (ex-data e)}]))))))
                    (map-indexed vector retriever-specs)))
         request {:schema :wm/interpretation-request-v1 :identity identity
                  :target {:id (:target action) :kind kind :action action
                           :source (get-in target-pin [:source :id]) :citations citations :pinned-at pinned-at :tension-rule (:tension-rule tension)}
                  :sources (vec (vals (into (sorted-map) (map (juxt :id clojure.core/identity)) @sources)))
                  :captured-bytes (reduce + (map :byte-count (vals (into {} (map (fn [[_ p]] [(:snapshot p) p])) @pins))))
                  :source-paths (mapv #(assoc (select-keys % [:requested-path :canonical-path])
                                             :source-id (get-in % [:source :id]))
                                      (mapv second (sort-by first @pins)))
                  :retrieval {:query query :citations citations :runs runs}}]
     (need! (= #{:embedding :tier0} (set (map :kind retriever-specs)))
            :interpretation/retriever-set-invalid {:request request})
     (need! (some #(empty? (:failures %)) runs) :interpretation/retrieval-unavailable {:request request})
     (assoc-in request [:retrieval :slice] (query-time-slice request))))

(defn prepare!
  "ACTION is the authorized input, not a selection proposal. Ports allow hermetic tests.
  On double retrieval failure, ex-data retains the full partial request and source list."
  ([action identity] (prepare! action identity {}))
  ([action identity {:keys [resolve-fn] :or {resolve-fn resolve-target} :as options}]
   (evidence/validate-identity identity)
   (need! (= action (get-in identity [:occurrence :action/value]))
          :interpretation/action-mismatch {:identity identity})
   (need! (#{:advance-mission :open-mission :advance-ticket} (:type action))
          :interpretation/action-type-unsupported {:action action})
   (need! (= (:data-root identity) (.getCanonicalPath (io/file (:data-root identity))))
          :interpretation/attempt-path-invalid {:identity identity})
   (let [cohort (str/replace-first (get-in identity [:occurrence :cohort/id]) #"^:" "")
         attempt (get-in identity [:occurrence :attempt/id])
         _ (doseq [s [cohort attempt]]
             (need! (and (string? s) (re-matches #"[A-Za-z0-9_-]+" s))
                    :interpretation/attempt-path-invalid {:identity identity}))
         root (io/file (:data-root identity) cohort attempt)
         start (read-bytes (io/file root "001-time-step.edn"))
         _ (need! (= (:start-event-sha256 identity) (evidence/sha256 start))
                  :interpretation/attempt-identity-mismatch {:identity identity})
         event (edn/read-string (String. start "UTF-8"))
         _ (need! (and (= attempt (:attempt/id event))
                        (= cohort (str/replace-first (str (:cohort/id event)) #"^:" "")))
                  :interpretation/attempt-identity-mismatch {:identity identity})
         _ (need! (= (:semantic-epoch identity) (get-in event [:payload :judgment :semantic-epoch]))
                  :interpretation/attempt-identity-mismatch {:identity identity})
         entry (resolve-fn action)
         _ (need! (and (= (:target action) (:id entry)) (:path entry))
                  :interpretation/target-unresolved {:action action})]
     (captured-request! action identity root entry options))))

(defn- proposal-shape [r]
  (-> r
      (assoc :schema :wm/cascade-proposal-request-v1 :status :proposed
             :origin :retrieval-proposed)
      (dissoc :identity)
      (update :target dissoc :action)))

(defn prepare-proposal!
  "Preselection evidence capture, not an authorized action or interpretation.
   Reuses the pinned retrieval path without minting execution identity. Never
   infer applicability or token production from signature prose."
  ([target kind root] (prepare-proposal! target kind root {}))
  ([target kind root {:keys [resolve-fn] :or {resolve-fn resolve-target} :as options}]
   (need! (and (string? target) (not (str/blank? target)) (#{:mission :ticket} kind))
          :interpretation/proposal-target-invalid {:target target :kind kind})
   (let [lookup {:type (if (= kind :ticket) :advance-ticket :open-mission) :target target}
         entry (resolve-fn lookup)]
     (need! (and (= target (:id entry)) (:path entry))
            :interpretation/target-unresolved {:target target})
     (try
       (proposal-shape (captured-request! lookup nil (io/file root) entry options))
       (catch clojure.lang.ExceptionInfo e
         (let [data (dissoc (ex-data e) :identity :action)]
           (throw (ex-info (.getMessage e)
                           (cond-> data (:request data) (update :request proposal-shape))
                           e))))))))

(defn prepare-want-proposal!
  "Preselection retrieval for ONE want of TARGET: the same pinned retrieval
  as prepare-proposal!, with the query taken from CITATIONS-FN (source-id
  text -> [{:source :lines [a b] :quote}]) instead of the mission's tension
  sections. Unjudged candidates only; nothing is interpreted here."
  [target kind root citations-fn options]
  (prepare-proposal! target kind root (assoc options :citations-fn citations-fn)))
