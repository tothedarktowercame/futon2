(ns futon2.aif.want-recruitment-search
  "The recruitment search function, in Clojure source.

  want-recruitment-reading/read-recruitment! takes a :search-fn called
  as (search-fn text top) (search-statements, want_recruitment_reading.clj)
  and, since PC-C1h, an optional :search-all-fn called as
  (search-all-fn texts top): ONE because_search.py subprocess for a
  whole recruitment (the script batches every query in one model call —
  one process per statement cost ~9.5 s each, measured PC-C1g).

  The script is sent {\"queries\" [text] \"top\" top \"per-pool\" true} on
  stdin, with --library, --cache and one --proposals per directory, and
  the reply's results[0] is returned as a vector of
  {:pattern :score :pool :because} maps — the shape search-statements'
  candidate-union (sort-by :score, dedupe on :pattern),
  candidate-map (juxt :pattern :because) and candidate-manifest
  (select-keys [:pattern :score :pool], :because-sha256 from the text)
  consume. The script also emits \"proposed-in-turns\" on proposed rows;
  it is kept as :proposed-in-turns and ignored by those consumers.

  Failures are NOT swallowed here: a non-zero exit, unparseable output
  or a reply without :results (search-all-fn also refuses a results
  count that differs from the query count) throws ex-info
  {:reason :search-failed :exit ... :stderr (first 500 chars)} —
  search-statements turns a throw into {:status :absent :reason
  :search-unavailable}.

  No defaults for the directories: the caller names them."
  (:require [cheshire.core :as json]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell])
  (:import [java.nio.file Files]
           [java.security MessageDigest]))

(defn- sha256
  "Hex64 SHA-256 of the bytes of FILE."
  ^String [^java.io.File file]
  (let [digest (.digest (MessageDigest/getInstance "SHA-256")
                        (Files/readAllBytes (.toPath file)))]
    (apply str (map #(format "%02x" %) digest))))

(defn- default-run
  "A real subprocess: (fn [argv stdin]) -> {:exit :out :err}. sh buffers
   both streams, so a big reply cannot deadlock.  The external search is a
   fallible observation producer, not an authority allowed to hold the whole
   click indefinitely: GNU timeout terminates it after two minutes (and sends
   KILL five seconds later if it ignores TERM).  Exit 124 is reported through
   the ordinary typed :search-failed path below."
  [argv stdin]
  (apply shell/sh (concat ["timeout" "--kill-after=5s" "120s"]
                          argv [:in stdin])))

(defn- clip
  "The first 500 characters of stderr, as the search-failed ex-info
   carries it."
  [err]
  (let [s (str err)]
    (subs s 0 (min 500 (count s)))))

(defn- failed
  ([message err] (failed message nil err))
  ([message exit err]
   (throw (ex-info message {:reason :search-failed :exit exit :stderr (clip err)}))))

(defn- script-argv
  [{:keys [python script library-root proposal-dirs cache]}]
  (vec (concat [python script
                "--library" (str library-root)
                "--cache" (str cache)]
               (mapcat (fn [dir] ["--proposals" (str dir)])
                       (or proposal-dirs [])))))

(defn- request
  "OPTS -> (fn [stdin]) -> the parsed reply map, throwing
   :search-failed on a non-zero exit or unparseable output. Shared by
   search-fn and search-all-fn; nothing is copied."
  [opts]
  (let [argv (script-argv opts)
        run (or (:run opts) default-run)]
    (fn [stdin]
      (let [{:keys [exit out err]} (run argv stdin)]
        (when-not (zero? exit)
          (failed "because_search.py failed" exit err))
        (let [reply (try (json/parse-string out true)
                         (catch Exception _
                           (failed "because_search.py reply is not JSON" exit err)))]
          (if (map? reply)
            reply
            (failed "because_search.py reply is not an object" exit err)))))))

(defn search-fn
  "Return the (fn [text top]) that search-statements calls: one
  because_search.py subprocess per statement, its reply's results[0] as
  a vector of {:pattern :score :pool :because} maps (keyword keys,
  :pool \"library\" or \"proposed\" as the script prints it).

  OPTS: :python (executable), :script (because_search.py path),
  :library-root, :cache, :proposal-dirs (seq of dirs, in order, one
  --proposals each; empty/absent means library only), :run — the
  process runner (fn [argv stdin-string]) -> {:exit :out :err},
  defaulting to a real subprocess.

  A non-zero exit, unparseable output, or a reply without :results
  throws ex-info with :reason :search-failed, :exit, and :stderr
  truncated to 500 characters."
  [opts]
  (let [send (request opts)]
    (fn [text top]
      (let [reply (send (json/generate-string
                         {:queries [text] :top top :per-pool true}))]
        (if-not (vector? (:results reply))
          (failed "because_search.py reply has no results" nil nil)
          (vec (or (first (:results reply)) [])))))))

(defn search-all-fn
  "Return the (fn [texts top]) that batched recruitment search calls:
  ONE because_search.py subprocess for all TEXTS (duplicates sent
  once), the reply's results[i] — in query order — as a vector of
  {:pattern :score :pool :because} maps, and the map
  text -> that vector. Same opts as search-fn, same failure rule
  (:search-failed with :exit and 500-char :stderr); additionally a
  reply whose :results count differs from the number of distinct
  queries throws :search-failed. An empty TEXTS makes no process call
  and returns {}."
  [opts]
  (let [send (request opts)]
    (fn [texts top]
      (let [queries (vec (distinct texts))]
        (if (empty? queries)
          {}
          (let [reply (send (json/generate-string
                             {:queries queries :top top :per-pool true}))]
            (if-not (vector? (:results reply))
              (failed "because_search.py reply has no results" nil nil)
              (let [results (:results reply)]
                (when-not (= (count queries) (count results))
                  (failed "because_search.py reply results count differs from the query count"
                          nil nil))
                (zipmap queries (map vec results))))))))))

(defn searched
  "What the recruitment manifest will record about the search: the
  script file's sha256 (of its bytes) and the canonical paths of the
  library root and each proposal directory, in the order given. Pure
  file reads. The caller names the directories; there are no defaults."
  [{:keys [script library-root proposal-dirs]}]
  {:schema :wm/want-recruitment-searched-v1
   :script-sha256 (sha256 (io/file script))
   :library-root (.getCanonicalPath (io/file library-root))
   :proposal-dirs (mapv #(.getCanonicalPath (io/file %))
                        (or proposal-dirs []))})
