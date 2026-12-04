(ns futon2.aif.proposed-pattern-resolver
  "Resolve pattern text from the library pool first, then the proposed pool.

  A cascade can cite a pattern from either pool, but
  `occurrence-square-registry/library-resolver` resolves library
  `.flexiarg` files only (occurrence_square_registry.clj:31-42), so a
  proposed pattern had no text source and occurrence-square authoring
  refused with `:occurrence-pattern-source-unavailable`. This resolver
  adds the second pool without changing the first: library bytes win.

  The proposed pool is 象's per-turn pattern proposals
  (`turn-*.candidates.json` records, each
  `{:for :by :at :candidates [{:id :title :context :if :however :then
  :because :flexiarg}]}`, written by want-recruitment-reading's
  write-proposals!). The selection rule is the one
  `futon2/scripts/because_search.py` `proposals()` (lines 65-85) applies:
  among the direct-child `turn-*.candidates.json` files of each proposal
  directory (in the order the directories are given), the candidates
  whose `id` is a string and whose IF/HOWEVER/THEN/BECAUSE are all
  non-blank after trimming and whose id has no library `.flexiarg`; the
  winning wording for an id is the one from the file with the GREATEST
  mtime, ties (and equal mtimes within one file) broken by the candidate
  seen later in traversal order. `resolver` returns that candidate's
  `flexiarg` text (nil when the winner has none). Pure file reads; no
  network, no seat."
  (:require [cheshire.core :as json]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.occurrence-square-registry :as registry])
  (:import [java.nio.charset StandardCharsets]
           [java.security MessageDigest]))

(defn- pattern-id-str
  "Same id reading as registry/library-resolver: keywords lose the colon."
  [pattern]
  (if (keyword? pattern)
    (subs (str pattern) 1)
    (str pattern)))

(defn- library-file [library-root pattern]
  (io/file library-root (str (pattern-id-str pattern) ".flexiarg")))

(defn- sha256
  "Hex64 SHA-256 of TEXT's UTF-8 bytes."
  ^String [^String text]
  (let [digest (.digest (MessageDigest/getInstance "SHA-256")
                        (.getBytes text StandardCharsets/UTF_8))]
    (apply str (map #(format "%02x" %) digest))))

(defn- non-blank-string [x]
  (and (string? x) (seq (str/trim x))))

(defn- complete?*
  "because_search.py: id must be a string and IF/HOWEVER/THEN/BECAUSE all
   non-blank after trimming."
  [candidate]
  (and (map? candidate)
       (string? (:id candidate))
       (every? (fn [k] (non-blank-string (get candidate k)))
               [:if :however :then :because])))

(defn- proposal-files
  "The turn-*.candidates.json direct children of each dir, in the order
   the dirs were given, name-sorted within a dir for deterministic
   traversal (glob order in because_search.py is filesystem-dependent;
   ties in mtime are broken by the later file in this order)."
  [proposal-dirs]
  (for [dir (if (string? proposal-dirs) [proposal-dirs] proposal-dirs)
        ^java.io.File file (sort-by #(.getName ^java.io.File %)
                                    (filter #(.isFile ^java.io.File %)
                                            (vec (.listFiles (io/file dir)))))
        :when (and (.startsWith (.getName file) "turn-")
                   (.endsWith (.getName file) ".candidates.json"))]
    file))

(defn- candidates-of
  "The candidates list of one proposal file; a malformed file is skipped
   exactly as because_search.py skips it (OSError/ValueError -> continue),
   never thrown. A top-level list is read as the candidates themselves."
  [^java.io.File file]
  (try
    (let [data (json/parse-string (slurp file :encoding "UTF-8") true)]
      (let [items (if (map? data) (get data :candidates) data)]
        (if (sequential? items) items [])))
    (catch Exception _ [])))

(defn- scan-proposals
  "The winning proposal per id: {id {:text flexiarg-text :file File
   :mtime mtime}}. Most-recent rule of because_search.py proposals():
   a candidate replaces the current winner when its file's mtime is >=
   the winner's (>=, so a later candidate inside one file also wins)."
  [library-root proposal-dirs]
  (reduce
   (fn [by file]
     (let [mtime (.lastModified file)]
       (reduce
        (fn [by candidate]
          (if-not (and (complete?* candidate)
                       (not (.isFile (library-file library-root (:id candidate)))))
            by
            (let [current (get by (:id candidate))]
              (if (or (nil? current) (>= mtime (:mtime current)))
                (assoc by (:id candidate)
                       {:text (:flexiarg candidate) :file file :mtime mtime})
                by))))
        by
        (candidates-of file))))
   {}
   (proposal-files proposal-dirs)))

(defn resolver
  "Return a pure pattern-text resolver: PATTERN-ID -> text or nil, the
   same return shape as registry/library-resolver (library bytes as a
   string, nil when absent). Library first; if the library has no
   `.flexiarg` for the id, the proposed pool's winning flexiarg text;
   nil when neither pool has one."
  [library-root proposal-dirs]
  (let [library (registry/library-resolver library-root)
        proposed (scan-proposals library-root proposal-dirs)]
    (fn [pattern]
      (or (library pattern)
          (some-> (get-in proposed [(pattern-id-str pattern) :text])
                  (as-> t (when (non-blank-string t) t)))))))

(defn source
  "Where RESOLVER-INPUTS (a [library-root proposal-dirs] pair) got
   PATTERN-ID's text: {:pool :library|:proposed :path FILE (the .flexiarg
   file, or the turn-*.candidates.json whose candidate won)
   :sha256 hex64 of the returned text}, or nil when no pool has it."
  [[library-root proposal-dirs] pattern]
  (let [lib-file (library-file library-root pattern)]
    (if (.isFile lib-file)
      (let [text (slurp lib-file)]
        {:pool :library :path lib-file :sha256 (sha256 text)})
      (when-let [entry (get (scan-proposals library-root proposal-dirs)
                            (pattern-id-str pattern))]
        (when (non-blank-string (:text entry))
          {:pool :proposed :path (:file entry) :sha256 (sha256 (:text entry))})))))
