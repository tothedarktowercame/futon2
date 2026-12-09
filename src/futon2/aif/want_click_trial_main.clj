(ns futon2.aif.want-click-trial-main
  "The process entry that runs one closed want click's test (item 7 step
  3c-ii). futon3c's runner service launches it after a click closes, beside
  the route check, only when FUTON_WM_TEST_READER_AGENT is set in the serving
  JVM; it never runs inside the serving JVM.

    clojure -M -m futon2.aif.want-click-trial-main <run-record-path>

  Env: FUTON_WM_TEST_READER_AGENT (the reader seat; unset or blank = off:
  nothing is read, asked or written, exit 0), FUTON_WM_AUTHOR_AGENT (the
  click's author, via full-loop-runner/config), FUTON_WM_AGENCY_BASE and
  FUTON_SUBSTRATE_URL / FUTON1B_URL (as the runner reads them).

  Exit 0 for every outcome run-click-test! returns as data (the per-click
  file says what happened); 2 when the run record cannot be read; 3 when the
  per-click file cannot be written. One line on stdout names the state and
  the file."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [futon2.aif.flight-runner :as flight-runner]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.want-click-trial :as click-trial]
            [futon2.data-paths :as data-paths]))

(def reader-env "FUTON_WM_TEST_READER_AGENT")

(def caller "wm-click-test")

(def invoke-mode
  "The reader opens files in the repositories, so it runs in work mode, as
  the lab's test step did (general-run/run.py, n = 3)."
  "work")

(def acceptance-contract
  "Any non-nil value stops agency-answer-fn building the interpretation
  contract; the test prompt carries its own reply format."
  :wm/click-test-v1)

(defn- refused [reason & {:as detail}]
  (merge {:status :refused :reason reason} detail))

(defn- named? [x] (and (string? x) (not (str/blank? x))))

(defn ask-fn
  "run-click-test!'s :ask-fn over flight-runner/agency-answer-fn: one bell to
  SEAT in work mode with PROMPT as the whole prompt (no :target, so no second
  requisition line), polled to a terminal state. OPTS are the runner's
  config; :run-id and :click-id are removed (the click's job ledger is closed,
  and dispatch! refuses a :run-id without it). :dispatch! and :poll! may be
  injected. A \"done\" job with non-blank text is {:status :ok :job-id :raw :seat};
  anything else is a refusal carrying the state, job id and terminal code;
  an exception is :ask-failed. Agency's own stdout lines go to stderr."
  [{:keys [opts dispatch! poll!]}]
  (let [opts (-> opts
                 (dissoc :run-id :click-id :registered-run/job-ledger)
                 (assoc :invoke-mode invoke-mode))]
    (fn [seat prompt]
      (try
        (let [;; agency-answer-fn closes over its seat, so one is built per ask
              answer (flight-runner/agency-answer-fn
                      (cond-> {:seat seat :caller caller :prompt-fn :prompt :opts opts}
                        dispatch! (assoc :dispatch! dispatch!)
                        poll! (assoc :poll! poll!)))
              got (binding [*out* *err*]
                    (answer {:prompt prompt :acceptance-contract acceptance-contract}))
              state (some-> (:state got) name)]
          (if (and (= "done" state) (named? (:job-id got)) (named? (:text got)))
            {:status :ok :job-id (:job-id got) :raw (:text got) :seat seat}
            (cond-> (refused (if (:job-id got) :reader-job-not-done :reader-not-dispatched)
                             :state (:state got) :job-id (:job-id got) :seat seat)
              (contains? got :terminal-code) (assoc :terminal-code (:terminal-code got))
              (contains? got :terminal-message) (assoc :terminal-message (:terminal-message got)))))
        (catch Throwable e
          (refused :ask-failed :seat seat :message (or (ex-message e) (.getName (class e)))))))))

(defn read-run-record
  "The run record at PATH (tagged literals kept as data), or nil."
  [path]
  (try
    (let [value (edn/read-string {:default tagged-literal} (slurp (str path)))]
      (when (map? value) value))
    (catch Throwable _ nil)))

(defn record-dir
  "Where the per-click files live: wm-click-tests under the storage root, not
  under the futon2 data root. A click-test file holds the first reader's
  verdicts, and a later reader searches the repositories under the code root;
  outside that tree the file cannot be found by searching, so a second reader
  is blind to it by where it is kept."
  []
  (data-paths/storage-path "wm-click-tests"))

(defn run
  "Run the test of the closed click whose run record is at PATH. Returns
  {:exit n :line s :result r}. OVERRIDES (for tests) may carry :getenv,
  :config, :ask-fn, :record-dir, :write-edges-fn, :read-file and :now-fn."
  [path {:keys [getenv config] :as overrides}]
  (let [getenv (or getenv #(System/getenv %))
        reader (getenv reader-env)]
    (if-not (named? reader)
      {:exit 0 :line (str "click-test off: " reader-env " is not set")}
      (if-let [run-record (read-run-record path)]
        (let [config (or config (runner/config))
              opts (merge {:reader-seat (str/trim reader)
                           :author-seat (:author config)
                           :ask-fn (ask-fn {:opts config})
                           :record-dir (record-dir)
                           :allowed-roots [data-paths/production-code-root]
                           :write-opts {:base-url (:substrate-url config)}}
                          (select-keys overrides [:ask-fn :record-dir :write-edges-fn
                                                  :read-file :now-fn :allowed-roots]))
              result (click-trial/run-click-test! run-record opts)
              file-failed? (= :click-test-file-failed (:reason result))]
          {:exit (if file-failed? 3 0)
           :result result
           :line (str "click-test " (or (some-> (:state result) name) "no-state")
                      " " (name (:status result))
                      (when (:reason result) (str " " (:reason result)))
                      " file=" (or (:file result) "none")
                      " run-record=" path)})
        {:exit 2 :line (str "click-test unreadable run record " path)}))))

(defn -main [& [path]]
  (let [{:keys [exit line]} (if (named? path)
                              (run path {})
                              {:exit 2 :line "usage: want-click-trial-main <run-record-path>"})]
    (println line)
    (flush)
    (shutdown-agents)
    (System/exit exit)))
