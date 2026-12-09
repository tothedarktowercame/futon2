(ns futon2.aif.want-reference-read-main
  "R8 piece 4b, part 2, off the click: ask a reference reader of another
  model family the test of every answered want click, blind to the first
  reader, and write the pairs want-reader-rates takes.

    clojure -M -m futon2.aif.want-reference-read-main <run-dir> <click-test-dir> <first-family> <reference-seat> <reference-family> <out-dir>

  Before any ask, refused as data (exit 2): a blank argument, a reference
  family equal to FIRST-FAMILY, and an existing <out-dir>/pairs-<date>.edn
  or its .summary.edn (never replaced).

  For each <click-test-dir>/*.edn, in sorted order, in state :answered:
  its run record <run-dir>/tick-run-record-<run-id>.edn; the prompt rebuilt
  from that record alone (want-reference-read/reference-prompt); a refusal
  when the reference seat is the click test's reader or the click's author;
  the marker <out-dir>/reads/<run-id>.edn, created only if absent (state
  :asked-pending) before the ask; the ask, with one format-correction round
  as the click test has; want-reference-read/reference-record, which
  replaces the marker whole; then want-reference-read/pairs against the
  click test. An existing marker is :reference-already-read: nothing is
  asked, and a completed read in it is paired again. Click tests in any
  other state are counted by state and not asked.

  Writes <out-dir>/pairs-<date>.edn (a vector of pairs: want-history-f-main's
  [pairs.edn]) and <out-dir>/pairs-<date>.summary.edn (per-run status,
  unpaired whys, the time of each read), and prints a one-line summary. An
  absent click-test directory is :no-click-tests: the summary is written and
  no pairs file is. Production asks through want-click-trial-main/ask-fn
  (one bell in work mode to the reference seat). No store is written."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.want-click-trial :as click-trial]
            [futon2.aif.want-click-trial-main :as click-trial-main]
            [futon2.aif.want-reference-read :as reference]
            [futon2.data-paths :as data-paths])
  (:import [java.nio.file Files FileAlreadyExistsException StandardCopyOption
            StandardOpenOption]
           [java.time Instant]
           [java.util UUID]))

(def summary-schema :wm/want-reference-pairs-summary-v1)

(defn- refused [reason & {:as detail}]
  (merge {:status :refused :reason reason} detail))

(defn- refused? [x] (and (map? x) (= :refused (:status x))))

(defn- named? [x] (and (string? x) (not (str/blank? x))))

(defn- edn-text [value] (str (pr-str value) "\n"))

(defn- create-new!
  "Write VALUE to FILE only if FILE does not exist. true when created."
  [^java.io.File file value]
  (io/make-parents file)
  (try (Files/write (.toPath file) (.getBytes ^String (edn-text value) "UTF-8")
                    ^"[Ljava.nio.file.OpenOption;"
                    (into-array java.nio.file.OpenOption
                                [StandardOpenOption/CREATE_NEW StandardOpenOption/WRITE]))
       true
       (catch FileAlreadyExistsException _ false)))

(defn- replace-file!
  "Replace FILE whole: a temporary file beside it, moved over it."
  [^java.io.File file value]
  (let [tmp (io/file (.getParentFile file) (str "." (.getName file) "." (UUID/randomUUID) ".tmp"))]
    (spit tmp (edn-text value))
    (Files/move (.toPath tmp) (.toPath file)
                (into-array java.nio.file.CopyOption
                            [StandardCopyOption/ATOMIC_MOVE StandardCopyOption/REPLACE_EXISTING]))))

(defn out-files
  "The pairs file and its summary for DATE (YYYY-MM-DD) under OUT-DIR."
  [out-dir date]
  {:pairs (io/file (str out-dir) (str "pairs-" date ".edn"))
   :summary (io/file (str out-dir) (str "pairs-" date ".summary.edn"))})

(defn author-of
  "The click's author seat as the run record names it, or nil."
  [run-record]
  (let [role (get-in run-record [:participants :roles :author])]
    (when (and (= :present (:status role)) (named? (:identity role)))
      (:identity role))))

(defn- ask
  "ASK-FN's answer, or a refusal: a throw is :ask-failed, an ok answer
  without a string :raw and a named :job-id is :ask-reply-malformed."
  [ask-fn seat prompt]
  (let [got (try (ask-fn seat prompt)
                 (catch Throwable e (refused :ask-failed :message (or (ex-message e) (str e)))))]
    (cond
      (not (map? got)) (refused :ask-reply-malformed)
      (not= :ok (:status got)) got
      (not (and (string? (:raw got)) (named? (:job-id got)))) (refused :ask-reply-malformed)
      :else got)))

(defn- asked [reply & {:as more}]
  (merge (-> (select-keys reply [:job-id :raw])
             (assoc :raw-sha256 (identity/sha256 (:raw reply))))
         more))

(defn- read-reference!
  "Ask SEAT the PROMPT of P (reference-prompt's result), with one
  format-correction round for an unparseable reply, and return
  [reference-record-or-refusal asks]."
  [p {:keys [ask-fn seat family read-file allowed-roots now-fn]}]
  (let [in (:inputs p)
        options (click-trial/check-options in (:mission-text p) read-file allowed-roots)
        record (fn [reply] (reference/reference-record in (:raw reply) options seat family
                                                       (:job-id reply) (now-fn)))
        first-reply (ask ask-fn seat (:prompt p))]
    (if (refused? first-reply)
      [(refused :no-reply :refusal first-reply) []]
      (let [first-record (record first-reply)
            asks [(asked first-reply)]]
        (if (not= :unparseable (:reason first-record))
          [first-record asks]
          (let [second-reply (ask ask-fn seat (str (:prompt p) click-trial/format-correction))]
            (if (refused? second-reply)
              [(refused :no-reply :refusal second-reply :after :format-correction) asks]
              [(record second-reply)
               (conj asks (asked second-reply :format-correction true))])))))))

(defn- run-one
  "The per-run result for one answered CLICK-TEST."
  [click-test {:keys [run-dir out-dir first-family seat family read-file now-fn] :as opts}]
  (let [run-id (:run-id click-test)
        base {:run-id run-id}
        record-file (io/file (str run-dir) (str "tick-run-record-" run-id ".edn"))
        run-record (when (named? run-id) (click-trial-main/read-run-record record-file))]
    (if-not run-record
      (merge base (refused :no-run-record :file (str record-file)))
      (let [p (reference/reference-prompt run-record read-file)
            author (author-of run-record)]
        (cond
          (refused? p) (merge base p)

          (= seat (:reader-seat click-test))
          (merge base (refused :reference-is-first-reader :reader-seat seat))

          (and author (= seat author))
          (merge base (refused :reference-is-author :author author))

          :else
          (let [marker (io/file (str out-dir) "reads" (str run-id ".edn"))
                pending {:run-id run-id :reader-seat seat :reader-family family
                         :at (now-fn) :state :asked-pending}
                created? (try (create-new! marker pending) (catch Throwable e e))]
            (cond
              (instance? Throwable created?)
              (merge base (refused :marker-failed :file (str marker)
                                   :message (ex-message ^Throwable created?)))

              (not created?)
              (let [existing (try (edn/read-string (slurp marker)) (catch Throwable _ nil))
                    joined (when (= reference/schema (:schema existing))
                             (reference/pairs click-test existing first-family))]
                (cond-> (merge base (refused :reference-already-read :file (str marker)
                                             :marker-state (:state existing)))
                  (= :ok (:status joined))
                  (assoc :pairs (:pairs joined) :unpaired (:unpaired joined)
                         :reads (:reads joined))))

              :else
              (let [[result asks] (read-reference! p opts)
                    file-value (if (refused? result)
                                 (assoc pending :state :refused :refusal result
                                        :asks asks :state-at (now-fn))
                                 (assoc result :state :read :asks asks))
                    written (try (replace-file! marker file-value) nil
                                 (catch Throwable e (refused :marker-failed :file (str marker)
                                                             :message (ex-message e))))]
                (cond
                  written (merge base written)
                  (refused? result) (merge base result {:file (str marker)})
                  :else
                  (let [joined (reference/pairs click-test result first-family)]
                    (if (refused? joined)
                      (merge base joined {:file (str marker)})
                      (merge base {:status :paired :file (str marker)
                                   :pairs (:pairs joined) :unpaired (:unpaired joined)
                                   :reads (:reads joined)}))))))))))))

(defn- click-test-files [dir]
  (->> (.listFiles (io/file (str dir)))
       (filter #(and (.isFile ^java.io.File %) (str/ends-with? (.getName ^java.io.File %) ".edn")
                     (not (str/starts-with? (.getName ^java.io.File %) "."))))
       (sort-by #(.getName ^java.io.File %))))

(defn preflight
  "A refusal for ARGS before anything is read or asked, or nil."
  [{:keys [run-dir click-test-dir first-family seat family out-dir date]}]
  (let [blank (first (for [[k v] [[:run-dir run-dir] [:click-test-dir click-test-dir]
                                  [:first-family first-family] [:reference-seat seat]
                                  [:reference-family family] [:out-dir out-dir]]
                           :when (not (named? (some-> v str)))]
                       k))
        {:keys [pairs summary]} (when-not blank (out-files out-dir date))]
    (cond
      blank (refused :blank-argument :argument blank)
      (= first-family family) (refused :same-family-as-first-reader :family family)
      (.exists ^java.io.File pairs) (refused :pairs-file-exists :file (str pairs))
      (.exists ^java.io.File summary) (refused :pairs-file-exists :file (str summary)))))

(defn run
  "Read, ask, pair and write for the arguments in OPTS:
  {:run-dir :click-test-dir :first-family :seat :family :out-dir} with
  :ask-fn, :now-fn (instant string), :read-file (default slurp) and
  :allowed-roots (default the production code root). Returns the summary
  written, or a refusal; nothing is asked after a preflight refusal."
  [opts]
  (let [opts (merge {:read-file slurp :allowed-roots [data-paths/production-code-root]
                     :now-fn #(str (Instant/now))}
                    opts)
        date (subs ((:now-fn opts)) 0 10)
        opts (assoc opts :date date)]
    (or (preflight opts)
        (let [{:keys [click-test-dir out-dir first-family seat family]} opts
              {:keys [pairs summary]} (out-files out-dir date)
              base {:schema summary-schema :date date
                    :click-test-dir (str click-test-dir) :run-dir (str (:run-dir opts))
                    :first-family first-family :reference-seat seat :reference-family family}]
          (if-not (.isDirectory (io/file (str click-test-dir)))
            (let [s (assoc base :status :not-applicable :reason :no-click-tests
                           :click-test-dir-exists? false :runs [] :pairs 0)]
              (if (create-new! summary s)
                (assoc s :summary-file (str summary))
                (refused :pairs-file-exists :file (str summary))))
            (let [read (map (fn [f] [f (click-trial-main/read-run-record f)])
                            (click-test-files click-test-dir))
                  unreadable (vec (for [[f v] read
                                        :when (not (and (map? v)
                                                        (= click-trial/click-test-schema (:schema v))))]
                                    (str f)))
                  tests (keep (fn [[_ v]] (when (and (map? v)
                                                     (= click-trial/click-test-schema (:schema v)))
                                            v))
                              read)
                  by-state (frequencies (map :state tests))
                  runs (mapv #(run-one % opts) (filter #(= :answered (:state %)) tests))
                  all-pairs (vec (mapcat :pairs runs))
                  s (assoc base :status :ok :click-test-dir-exists? true
                           :click-tests-by-state by-state
                           :click-tests-unreadable unreadable
                           :runs (mapv #(dissoc % :pairs) runs)
                           :pairs (count all-pairs)
                           :unpaired (apply merge-with + {} (keep :unpaired runs)))]
              (cond
                (not (create-new! pairs all-pairs))
                (refused :pairs-file-exists :file (str pairs))

                (not (create-new! summary (assoc s :pairs-file (str pairs))))
                (refused :pairs-file-exists :file (str summary))

                :else
                (assoc s :pairs-file (str pairs) :summary-file (str summary)))))))))

(defn summary-line [result]
  (pr-str (select-keys result [:status :reason :date :click-tests-by-state :pairs :unpaired
                               :pairs-file :summary-file :file :argument :family])))

(defn -main [& args]
  (if-not (= 6 (count args))
    (do (binding [*out* *err*]
          (println "usage: want-reference-read-main <run-dir> <click-test-dir> <first-family> <reference-seat> <reference-family> <out-dir>"))
        (System/exit 2))
    (let [[run-dir click-test-dir first-family seat family out-dir] args
          result (run {:run-dir run-dir :click-test-dir click-test-dir
                       :first-family first-family :seat seat :family family :out-dir out-dir
                       :ask-fn (click-trial-main/ask-fn {:opts (runner/config)})})]
      (println (summary-line result))
      (flush)
      (shutdown-agents)
      (System/exit (if (refused? result) 2 0)))))
