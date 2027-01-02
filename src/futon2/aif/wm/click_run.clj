(ns futon2.aif.wm.click-run
  "The run and its briefing are outside Lean. The final field reading uses
   WholeClick's inputs and SelectionFeasibility's saved results."
  (:refer-clojure :exclude [run!])
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.wm.click-briefing :as brief]
            [futon2.aif.wm.click-entry :as entry]
            [futon2.aif.wm.cost-store :as ledger]
            [futon2.aif.wm.mission-run-record :as selection]
            [futon2.aif.wm.occasion-store :as occasions]
            [futon2.aif.wm.seat-jobs :as jobs]
            [futon2.aif.wm.selection-naming :as names]
            [futon2.aif.wm.click-readings :as readings]
            [futon2.aif.wm.whole-click :as whole])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]
           [java.time Instant]))

(defn- read-briefing-field
  "Read the field for the briefing alone. With a reader, show the ordinary
   list after saved names and before further readings. No draw, plan or seat."
  [paths saved reader]
  (try
    (let [file-input (readings/read-input! paths saved)
          input (if reader (names/ready file-input) file-input)]
      (if (= :refused (:status input))
        {:refusal (:reason input) :message (str (:reason input))}
        (let [run (selection/run (assoc (:raw (whole/ready input)) :draw nil))]
          (cond-> {:run run :target (selection/selected run)}
            reader (assoc :before-readings true)
            (:refusal run) (assoc :message (if (vector? (:refusal run))
                                             (str/join " " (or (seq (rest (:refusal run))) (:refusal run)))
                                             (str (:refusal run))))))))
    (catch Exception e
      {:refusal :field-read :message (ex-message e)})))


(defn field-choice
  "Read the current ordinary field for the briefing, with saved names when a reader is present."
  ([paths saved] (read-briefing-field paths saved nil))
  ([paths saved reader] (read-briefing-field paths saved reader)))

(defn merge-status
  "Check only delivered work, once per repository and commit. A failed
   check overrides the earlier status with an explicit unknown."
  [clicks]
  (let [artifacts (->> clicks
                       (remove :old?)
                       (mapcat (comp :work brief/changes))
                       (map #(select-keys % [:repo :commit]))
                       distinct)]
    (into {}
          (for [{:keys [repo commit] :as work} artifacts]
            [[repo commit]
             (case (:merged (jobs/read-commit work))
               true :merged
               false :not-merged
               :unknown)]))))

(defn- run-file [root start]
  (io/file root "runs" start "run.edn"))

(defn- checkpoint! [root {:keys [start] :as run}]
  (let [text (binding [*print-length* nil *print-level* nil *print-readably* true
                       *print-namespace-maps* false *print-meta* false *print-dup* false]
               (pr-str run))]
    (entry/replace-text! (run-file root start) text)
    run))

(defn- begin! [root count]
  (let [start (str (Instant/now))
        dir (.getParentFile (run-file root start))
        attrs (make-array FileAttribute 0)]
    (Files/createDirectories (.toPath (.getParentFile dir)) attrs)
    (Files/createDirectory (.toPath dir) attrs)
    (checkpoint! root {:start start :count count :clicks []})))

(defn- finish [run reason]
  (assoc run :end (str (Instant/now)) :reason reason))

(defn- click-once! [{:keys [root on-start] :as options} run]
  (let [started (volatile! run)
        start! (fn [directory]
                 (let [click {:directory directory :start (.getName (io/file directory))}]
                   (vreset! started (checkpoint! root (update run :clicks conj click)))
                   (when on-start (on-start directory))))
        complete (fn [ending]
                   (let [i (dec (count (:clicks @started)))]
                     (if (neg? i)
                       @started
                       (update-in @started [:clicks i] merge
                                  (assoc ending :end (str (Instant/now)))))))]
    (try
      (complete (select-keys (entry/click! (assoc options :on-start start!)) [:kind]))
      (catch Throwable e
        (let [failure {:kind :exception :class (.getName (class e)) :message (ex-message e)}
              stopped (-> (complete failure) (merge failure) (finish :exception))]
          (if (instance? Error e)
            (do (try (checkpoint! root stopped)
                     (catch Throwable secondary (.addSuppressed e secondary)))
                (throw e))
            stopped))))))

(defn- drive! [{:keys [root] limit :count :as options}]
  (loop [run (begin! root limit)
         before (entry/read-saves root)]
    (let [next (checkpoint! root (click-once! options run))]
      (if (:end next)
        next
        (let [after (entry/read-saves root)
              reason (cond
                       (:refusal after) :unreadable-saves
                       (= (select-keys before [:saved :patterns])
                          (select-keys after [:saved :patterns])) :no-save
                       (= limit (count (:clicks next))) :count)]
          (if reason
            (checkpoint! root (finish next reason))
            (recur next after)))))))

(defn- read-machine [root]
  ;; A briefing is a read of the tables as published. Any pending receipt
  ;; is left for the next click or operator answer to carry.
  (let [costs (ledger/read-costs root)
        preferences (ledger/read-preferences root)]
    (cond
      (:refusal costs) {:refusal :costs :reason (:refusal costs)}
      (:missing costs) {:refusal :costs :reason :missing}
      (:refusal preferences) {:refusal :preferences :reason (:refusal preferences)}
      (:missing preferences) {:refusal :preferences :reason :missing}
      :else {:costs (:value costs) :preferences (:value preferences)})))

(defn- briefing-mission [click]
  (let [decision (get click :decision)]
    (when (and (not (get click :old?)) (= :work (get decision :kind)))
      (get-in decision [:row :id]))))

(defn- read-occasions [root clicks]
  (let [ids (distinct (keep briefing-mission clicks))
        items (mapv (fn [id] (assoc (occasions/read-occasion root id) :mission id)) ids)
        now (Instant/now)]
    {:date (+' (*' (.getEpochSecond now) 1000000000) (.getNano now))
     :missions (filterv (fn [item] (not (get item :missing))) items)}))

(defn- write-briefing! [root run options]
  (let [input (brief/read-clicks (mapv :directory (:clicks run)))
        saves (entry/read-saves root)
        field (if (:refusal saves)
                {:message (str "Could not read the saves in " (io/file root "saved"))}
                (if (:reader options)
                  (field-choice (:paths options) (:saved saves) (:reader options))
                  (field-choice (:paths options) (:saved saves))))
        text (brief/page (assoc input :run run :field field :machine (read-machine root)
                                :merge-status (merge-status (:clicks input))
                                :occasions (read-occasions root (:clicks input))))
        file (io/file root "briefings" (str (:start run) ".md"))]
    (Files/createDirectories (.toPath (.getParentFile file)) (make-array FileAttribute 0))
    (entry/replace-text! file text)
    {:run run :path (str file) :text text}))

(defn run!
  "Run up to :count clicks in sequence, then write one briefing. The run
   and page are outside Lean. Stop when the saves do not change because
   the next click would read the same saves and choose the same mission
   again. Return the run record, briefing path and text."
  [{:keys [root] limit :count :as options}]
  (or (entry/argument-refusal options)
      (cond
        (nil? limit) {:kind :refused :refusal :missing-argument :key :count}
        (not (and (integer? limit) (pos? limit))) {:kind :refused :refusal :invalid-count}
        :else (write-briefing! root (drive! options) options))))

(defn briefing!
  "Make the page again from this run's own checkpoint, even if the process
   died. Outside Lean. No clicks are started and the checkpoint is untouched."
  [root start options]
  (let [start (str start)
        _ (Instant/parse start)
        run (edn/read-string (slurp (run-file root start) :encoding "UTF-8"))]
    (when-not (= start (:start run))
      (throw (ex-info "Run start does not match the directory" {:start start})))
    (write-briefing! root run options)))
