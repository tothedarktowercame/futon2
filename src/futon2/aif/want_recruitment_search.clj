(ns futon2.aif.want-recruitment-search
  "The recruitment search function, in Clojure source.

  want-recruitment-reading/read-recruitment! takes a :search-fn called
  as (search-fn text top) (search-statements, want_recruitment_reading.clj
  136-160); until now no function in src/ built one — the only caller of
  scripts/because_search.py was a lab script. This namespace builds it.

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
  or a reply without :results throws ex-info {:reason :search-failed
  :exit ... :stderr (first 500 chars)} — search-statements turns a
  throw into {:status :absent :reason :search-unavailable}.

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
   both streams, so a big reply cannot deadlock."
  [argv stdin]
  (apply shell/sh (concat argv [:in stdin])))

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
  [{:keys [python script library-root proposal-dirs cache run]}]
  (let [argv (vec (concat [python script
                           "--library" (str library-root)
                           "--cache" (str cache)]
                          (mapcat (fn [dir] ["--proposals" (str dir)])
                                  (or proposal-dirs []))))
        run (or run default-run)]
    (fn [text top]
      (let [stdin (json/generate-string {:queries [text] :top top :per-pool true})
            {:keys [exit out err]} (run argv stdin)]
        (when-not (zero? exit)
          (failed "because_search.py failed" exit err))
        (let [reply (try (json/parse-string out true)
                         (catch Exception _
                           (failed "because_search.py reply is not JSON" exit err)))]
          (if-not (vector? (:results reply))
            (failed "because_search.py reply has no results" exit err)
            (vec (or (first (:results reply)) []))))))))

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
