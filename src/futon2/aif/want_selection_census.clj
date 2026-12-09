(ns futon2.aif.want-selection-census
  "A census of validated want selections, read from the run records in one
  directory, and the certificate of zero history it can give a want action.

  Lean: DarkTower/WarMachine/Proof2/PrefixFreeEnergyPosterior.lean, section
  \"Certified zero history\": `CertifiedZeroHistory complete ledger pi` holds
  when `complete = true` and `historyOf ledger pi = []`.

  The ledger here is the validated selections, not the enactments. A run
  record does not say whether the chosen cascade was executed (R8 step 1,
  premise P1), and every step of a cascade comes from a click that validly
  selected it, so the validated selections of a key are a superset of its
  steps. A complete census with no validated selection of a key therefore
  holds no step of it. The error this definition makes goes the safe way: a
  cascade selected and never executed counts as history and gets no
  certificate.

  The key is the cascade's structure, after the Lean's PolicyKey: the target,
  the arrangement's patterns in order, and its edges. It carries no theta, no
  theta source, no row-id and no row number, so it does not move when test
  history moves theta, and it is not the `:cascade-id` (a hash of row-ids).

  Pure apart from reading the directory it is given. It reads no env var and
  has no default directory. Refusals are data; nothing throws."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.interpretation-evidence :as evidence]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def schema :wm/want-selection-census-v1)
(def key-schema :wm/want-policy-key-v1)

(def record-file-pattern
  "Run-record file names the census reads: `tick-run-record-<run-id>.edn`,
  as full_loop_runner writes them (persist-run-record!; run-record-io), with
  a run id that has no dot. Other names are not read and not listed.

  The run id excludes a dot because three sidecars are written beside a run
  record under its name plus a suffix, and `.*` matched two of them:
  `<record>.learning.edn` (outer-learning-manifest/record!'s projection),
  `<record>.edn.requirements.edn` (scripts/wm_click.sh's requirements
  verdict) and `<record>.scan.md` (scan-report). None is a run record. The
  runner's own ids are `<date>-<uuid>` (full-loop-runner's default run id)
  or a caller's id; flight-runner and registered-run-telemetry read run
  records with this same pattern."
  #"tick-run-record-[^.]+\.edn")

;; ---------------------------------------------------------------------------
;; The key

(defn- refused [reason & {:as data}]
  (merge {:status :refused :reason reason} data))

(defn policy-key-form
  "The canonical form of ACTION's key: `[key-schema {:target :patterns
  :edges}]`, where :patterns are the pattern ids of the arrangement's
  occurrences in its :precedence order and :edges are `[from to kind]` over
  occurrence ids, sorted. Or a refusal: no action, no target, no
  arrangement, no patterns, or an ordered occurrence with no node."
  [action]
  (let [{:keys [target arrangement]} action
        {:keys [nodes edges precedence]} arrangement
        pattern-of (into {} (map (juxt :occurrence-id :pattern)) nodes)]
    (cond
      (not (map? action)) (refused :no-action)
      (not (and (string? target) (not (str/blank? target)))) (refused :no-target)
      (not (map? arrangement)) (refused :no-arrangement)
      (empty? precedence) (refused :no-patterns)
      (not-every? #(string? (pattern-of %)) precedence)
      (refused :arrangement-node-missing
               :occurrences (vec (remove #(string? (pattern-of %)) precedence)))
      :else
      [key-schema {:target target
                   :patterns (mapv pattern-of precedence)
                   :edges (vec (sort-by pr-str (map (juxt :from :to :kind) edges)))}])))

(defn policy-key
  "The hash of ACTION's canonical key form, or the refusal."
  [action]
  (let [form (policy-key-form action)]
    (if (vector? form) (evidence/value-digest form) form)))

(defn- key? [k] (string? k))

;; ---------------------------------------------------------------------------
;; Reading the directory, one file at a time

(def cache-schema :wm/want-selection-census-cache-v1)

(def classifier-version
  "Raise this when `classify` or `policy-key-form` changes what they return
  for the same record. A cache written under another version holds
  classifications this code would not make, so it counts as unreadable and
  every file is read again (review fix, claude-27 2026-12-09)."
  1)

(defn- record-files [^java.io.File dir]
  (->> (.listFiles dir)
       (filter #(and (.isFile ^java.io.File %)
                     (re-matches record-file-pattern (.getName ^java.io.File %))))
       (sort-by #(.getName ^java.io.File %))
       vec))

(defn- file-key
  "What identifies a file's content to the cache without reading it."
  [^java.io.File f]
  [(.getName f) (.length f) (.lastModified f)])

(defn- hex [^bytes bs]
  (apply str (map #(format "%02x" (bit-and 255 %)) bs)))

(defn- drain! [^java.io.InputStream in]
  (let [buf (byte-array 65536)]
    (while (not= -1 (.read in buf)))))

(defn- classify
  "One parsed record: a selection, a not-selection, or unattributed (a
  validated selection whose action has no key)."
  [file record]
  (let [ws (:want-selection record)
        run-id (:run/id record)]
    (cond
      (not (map? ws))
      [:not-selections {:file file :run-id run-id :why :no-want-selection}]

      (not (true? (:validated? ws)))
      [:not-selections {:file file :run-id run-id :why :selection-not-validated}]

      :else
      (let [action (get-in ws [:after-selection :entry :action])
            k (policy-key action)]
        (if (key? k)
          [:selections {:file file :run-id run-id
                        :cascade-id (or (:cascade-id action) (:id action))
                        :policy-key k}]
          [:unattributed {:file file :run-id run-id :why k}])))))

(defn- read-entry
  "Read FILE once: hash its bytes while parsing it as a stream, classify the
  record, and keep only the classification. Returns
  `{:key :sha256 :kind :item}`, :kind one of :selections, :not-selections,
  :unattributed, :unreadable. The hash covers every byte, so it is there for
  a file that does not parse; only a read error leaves it nil."
  [^java.io.File f]
  (let [file (.getName f)
        k (file-key f)]
    (try
      (with-open [raw (java.io.FileInputStream. f)]
        (let [md (java.security.MessageDigest/getInstance "SHA-256")
              din (java.security.DigestInputStream. raw md)
              rdr (java.io.PushbackReader.
                   (java.io.InputStreamReader. din java.nio.charset.StandardCharsets/UTF_8)
                   65536)
              parsed (try
                       (let [value (edn/read {:default tagged-literal :eof ::eof} rdr)]
                         (if (map? value)
                           (classify file value)
                           [:unreadable {:file file :why :not-a-map}]))
                       (catch Throwable t
                         [:unreadable {:file file :why :parse-error :message (ex-message t)}]))]
          (drain! din)
          {:key k :sha256 (hex (.digest md)) :kind (first parsed) :item (second parsed)}))
      (catch Throwable t
        {:key k :sha256 nil :kind :unreadable
         :item {:file file :why :read-error :message (ex-message t)}}))))

;; ---------------------------------------------------------------------------
;; The cache: one entry per file, keyed by [name size last-modified-ms]

(defn- load-cache
  "{:status :absent|:loaded|:unreadable :entries {key entry} ...}. Anything
  that is not a cache of this schema for DIR is treated as empty."
  [cache-file dir-path]
  (let [f (io/file (str cache-file))]
    (if-not (.exists f)
      {:status :absent :entries {}}
      (try
        (let [v (edn/read-string {:default tagged-literal} (slurp f))]
          (cond
            (not (and (map? v) (= cache-schema (:schema v))))
            {:status :unreadable :why :not-a-cache :entries {}}

            (not= classifier-version (:classifier-version v))
            {:status :unreadable :why :other-classifier-version
             :cached-version (:classifier-version v) :entries {}}

            (not= dir-path (:dir v))
            {:status :unreadable :why :other-dir :cached-dir (:dir v) :entries {}}

            (not (and (sequential? (:entries v)) (every? #(vector? (:key %)) (:entries v))))
            {:status :unreadable :why :bad-entries :entries {}}

            :else
            {:status :loaded :entries (into {} (map (juxt :key identity)) (:entries v))}))
        (catch Throwable t
          {:status :unreadable :why :parse-error :message (ex-message t) :entries {}})))))

(defn- write-cache!
  "Write ENTRIES atomically: a temp file in the cache's directory, renamed
  over the cache. Returns nil, or the error as data."
  [cache-file dir-path entries]
  (try
    (let [target (.getAbsoluteFile (io/file (str cache-file)))
          tmp (io/file (.getParentFile target)
                       (str "." (.getName target) "." (java.util.UUID/randomUUID) ".tmp"))]
      (io/make-parents target)
      (binding [*print-namespace-maps* true *print-length* nil *print-level* nil]
        (spit tmp (str (pr-str {:schema cache-schema :classifier-version classifier-version
                              :dir dir-path :entries entries}) "\n")))
      (java.nio.file.Files/move
       (.toPath tmp) (.toPath target)
       (into-array java.nio.file.CopyOption
                   [java.nio.file.StandardCopyOption/ATOMIC_MOVE
                    java.nio.file.StandardCopyOption/REPLACE_EXISTING]))
      nil)
    (catch Throwable t {:why :write-failed :message (ex-message t)})))

(defn- cacheable?
  "A read error may be passing (permissions, a file mid-move); it is read
  again next time. A parse error is cached: the same bytes parse the same way."
  [entry]
  (not (and (= :unreadable (:kind entry)) (= :read-error (get-in entry [:item :why])))))

;; ---------------------------------------------------------------------------
;; The census

(defn- empty-census [dir-path status extra]
  (merge {:schema schema :status status :dir dir-path :records 0 :selections []
          :not-selections [] :unreadable [] :unattributed [] :digest nil}
         extra))

(defn- assemble [dir-path entries]
  (let [part (fn [k] (into [] (comp (filter #(= k (:kind %))) (map :item)) entries))
        unreadable (part :unreadable)
        unattributed (part :unattributed)]
    {:schema schema
     :status (if (and (empty? unreadable) (empty? unattributed)) :complete :incomplete)
     :dir dir-path
     :records (count entries)
     :selections (part :selections)
     :not-selections (part :not-selections)
     :unreadable unreadable
     :unattributed unattributed
     :digest (evidence/value-digest
              [schema (mapv (fn [e] [(first (:key e)) (:sha256 e)]) entries)])}))

(defn census
  "The census of DIR's top-level `tick-run-record-*.edn` files.
  :complete only when every such file was read and parsed and every
  validated selection was given a key. An absent directory is
  `:incomplete :dir-absent`, never an empty complete census.

  Files are read one at a time and only their classification is kept.

  With OPTS `{:cache-file path :max-uncached-bytes n}` a file whose
  [name size last-modified-ms] has a cache entry is not read. Before reading,
  if the files with no entry sum to more than n bytes, nothing is read and the
  census is `:incomplete :cache-cold`. :max-uncached-bytes is required with a
  cache file. The cache is rewritten atomically when its entries change. A
  cache that cannot be read counts as empty and is reported under :cache."
  ([dir] (census dir nil))
  ([dir {:keys [cache-file max-uncached-bytes]}]
   (let [f (when dir (io/file (str dir)))
         dir-path (when (and f (.isDirectory ^java.io.File f)) (.getPath ^java.io.File f))]
     (cond
       (and cache-file (not (and (integer? max-uncached-bytes) (<= 0 max-uncached-bytes))))
       (empty-census (some-> dir str) :refused
                     {:reason :max-uncached-bytes-required
                      :max-uncached-bytes max-uncached-bytes})

       (nil? dir-path)
       (empty-census (some-> dir str) :incomplete {:reason :dir-absent})

       (nil? cache-file)
       (assemble dir-path (mapv read-entry (record-files f)))

       :else
       (let [loaded (load-cache cache-file dir-path)
             cached (:entries loaded)
             files (record-files f)
             misses (remove #(contains? cached (file-key %)) files)
             uncached {:files (count misses) :bytes (reduce + 0 (map #(.length ^java.io.File %) misses))}
             cache-report (fn [extra] (merge (dissoc loaded :entries)
                                             {:file (str cache-file)
                                              :hit (- (count files) (count misses))}
                                             extra))]
         (if (> (:bytes uncached) max-uncached-bytes)
           (empty-census dir-path :incomplete
                         {:reason :cache-cold :records (count files) :uncached uncached
                          :cache (cache-report {:read 0 :written false})})
           (let [entries (mapv #(or (get cached (file-key %)) (read-entry %)) files)
                 kept (filterv cacheable? entries)
                 changed? (not= (set (keys cached)) (set (map :key kept)))
                 write-error (when changed? (write-cache! cache-file dir-path kept))]
             (assoc (assemble dir-path entries)
                    :cache (cache-report (cond-> {:read (count misses)
                                                  :written (and changed? (nil? write-error))}
                                           write-error (assoc :write-error write-error)))))))))))

;; ---------------------------------------------------------------------------
;; History and the certificate

(defn history-count
  "How many validated selections in CENSUS have key K. Nil for an
  incomplete census: its count is only a lower bound."
  [census k]
  (when (= :complete (:status census))
    (count (filter #(= k (:policy-key %)) (:selections census)))))

(defn certified-zero-history
  "The certificate that ACTION's policy has no history, or nil. Given only
  when CENSUS is complete, ACTION has a key, and no validated selection in
  the census has that key."
  [census action]
  (let [k (policy-key action)]
    (when (and (key? k) (= 0 (history-count census k)))
      {:status :not-applicable
       :reason :certified-zero-history
       :basis :no-validated-selection-in-complete-census
       :policy-key k
       :history-count 0
       :ledger {:digest (:digest census) :dir (:dir census) :records (:records census)}})))
