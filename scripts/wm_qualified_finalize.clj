(ns wm-qualified-finalize
  "Seal the machine-readable evidence for one instrumented click, generate its
  Lean operational certificate, kernel-check it, and commit the certificate
  bundle to the dedicated evidence ledger.  This certifies evidence presence,
  not run success or KindsValid."
  (:require [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.string :as str]
            [futon2.aif.kinds.qualification-evidence :as evidence]
            [wm-operational-certificate :as certificate])
  (:import [java.security MessageDigest]))

(defn sha256-file [path]
  (let [digest (MessageDigest/getInstance "SHA-256")]
    (with-open [in (io/input-stream path)]
      (let [buf (byte-array 65536)]
        (loop []
          (let [n (.read in buf)]
            (when (pos? n)
              (.update digest buf 0 n)
              (recur))))))
    (apply str (map #(format "%02x" (bit-and 255 %)) (.digest digest)))))

(defn evidence-ref [path]
  {:path (.getCanonicalPath (io/file path)) :sha256 (sha256-file path)})

(defn- first-match [re text]
  (second (re-find re text)))

(defn identities [transcript fallback]
  {:run/id (or (first-match #"firing click, run-id ([^\s]+)" transcript)
               (str "not-admitted-" fallback))
   :click/id (or (first-match #"tracking our click: ([^\s]+)" transcript)
                 (str "not-admitted-" fallback))})

(defn- selection-record [root click-id]
  (first (filter #(and (.isFile %)
                       (let [name (.getName %)]
                         (and (str/starts-with? name "selection-record-")
                              (str/includes? name click-id)
                              (str/ends-with? name ".edn")
                              (not (str/ends-with? name ".completion.edn"))
                              (not (str/ends-with? name ".requirements.edn")))))
                 (file-seq (io/file root "data/wm-runs")))))

(defn- absent-artifact! [dir name reason]
  (let [path (io/file dir name)]
    (spit path (pr-str {:status :not-produced :reason reason}) )
    path))

(defn locate-artifacts! [root dir ids]
  (let [run-id (:run/id ids)
        click-id (:click/id ids)
        tick (io/file root "data/wm-runs" (str "tick-run-record-" run-id ".edn"))
        record (cond
                 (.isFile tick) tick
                 :else (or (selection-record root click-id)
                           (absent-artifact! dir "record-not-produced.edn"
                                             :no-authoritative-run-record)))
        verdict-file (io/file (str (.getCanonicalPath record) ".requirements.edn"))
        verdict (if (.isFile verdict-file) verdict-file
                    (absent-artifact! dir "verdict-not-produced.edn"
                                      :requirements-verdict-not-produced))]
    {:record (evidence-ref record) :verdict (evidence-ref verdict)}))

(defn build-manifest
  [{:keys [root dir history-id db command started-at ended-at state exit-code
           git-commit authorization roster fallback]}]
  (let [transcript-path (io/file dir "transcript.log")
        transcript (slurp transcript-path)
        ids (identities transcript fallback)
        artifacts (assoc (locate-artifacts! root dir ids)
                         :transcript (evidence-ref transcript-path))]
    (evidence/seal
     {:schema/id evidence/schema
      :run/id (:run/id ids) :click/id (:click/id ids)
      :model-pin git-commit :roster-pin (sha256-file roster)
      :artifacts artifacts
      :compilation {:history/id history-id :db-ref (evidence-ref db) :command command
                    :started-at started-at :ended-at ended-at :state state
                    :exit-code exit-code :git-commit git-commit}
      :captures []
      :operator-events [{:seq 0 :type :authorize :intent :approve
                         :at started-at :turn-ref (evidence-ref authorization)}]})))

(defn- parse-args [args]
  (loop [m {} [k v & more] args]
    (if-not k m
      (recur (assoc m (keyword (subs k 2)) v) more))))

(defn- required! [m keys]
  (doseq [k keys]
    (when (str/blank? (get m k))
      (throw (ex-info (str "missing --" (name k)) {:key k}))))
  m)

(defn- exec! [& args]
  (let [{:keys [exit out err]} (apply shell/sh args)]
    (when-not (zero? exit)
      (throw (ex-info "command failed" {:args args :exit exit :out out :err err})))
    {:out out :err err}))

(defn lake-command
  "Return a PATH-independent Lake executable for Emacs-launched finalization."
  ([] (lake-command (System/getenv "WM_LAKE")))
  ([override]
   (if (str/blank? override) "/home/joe/.elan/bin/lake" override)))

(defn finalize! [opts]
  (required! opts [:root :dir :history-id :db :command :started-at :ended-at
                   :state :git-commit :authorization :roster :fallback
                   :lean-root :ledger])
  (let [state (keyword (:state opts))
        exit-code (when-not (= state :killed) (parse-long (:exit-code opts)))
        manifest (build-manifest (assoc opts :state state :exit-code exit-code))
        check (evidence/check manifest)
        dir (io/file (:dir opts))
        manifest-path (io/file dir "operational-manifest.edn")
        lean-path (io/file dir "OperationalEvidence.lean")
        check-path (io/file dir "OperationalEvidence.check.txt")]
    (when-not (:qualification-valid? check)
      (throw (ex-info "operational evidence refused" check)))
    (spit manifest-path (str (pr-str manifest) "\n"))
    (spit lean-path (certificate/render manifest-path manifest))
    (let [{:keys [out err]}
          (exec! "/usr/bin/nice" (lake-command) "env" "lean" (.getCanonicalPath lean-path)
                :dir (:lean-root opts))]
      (spit check-path (str out err)))
    (spit (io/file dir "qualification.edn") (str (pr-str check) "\n"))
    (let [safe-id (str/replace (:click/id manifest) #"[^A-Za-z0-9._-]" "_")
          target (io/file (:ledger opts) "runs" safe-id)]
      (.mkdirs target)
      (doseq [source [manifest-path lean-path check-path (io/file dir "qualification.edn")]]
        (io/copy source (io/file target (.getName source))))
      (exec! "git" "-C" (:ledger opts) "add" "--"
            (str "runs/" safe-id "/operational-manifest.edn")
            (str "runs/" safe-id "/OperationalEvidence.lean")
            (str "runs/" safe-id "/OperationalEvidence.check.txt")
            (str "runs/" safe-id "/qualification.edn"))
      (exec! "git" "-C" (:ledger opts) "commit" "-m"
            (str "WM evidence: " (:click/id manifest)))
      (let [commit (str/trim (:out (exec! "git" "-C" (:ledger opts)
                                         "rev-parse" "HEAD")))]
        (spit (io/file dir "ledger-receipt.edn")
              (str (pr-str {:status :committed :commit commit
                            :click/id (:click/id manifest)
                            :run/id (:run/id manifest)}) "\n"))
        {:manifest manifest :qualification check :ledger-commit commit}))))

(defn -main [& args]
  (try
    (let [result (finalize! (parse-args args))]
      (println (pr-str (select-keys result [:ledger-commit]))))
    (finally
      ;; HTTP and other libraries used while reading the roster may create
      ;; agent-pool threads.  This command is a one-shot finalizer; retaining
      ;; those threads leaves one JVM behind after every completed click.
      (shutdown-agents))))
