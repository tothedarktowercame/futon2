(ns futon2.aif.want-click-trial
  "Pure steps between a closed want click and a stored pattern trial (item 7
  step 3a; OPTIONS-wm, \"asking the test after a want click\"): what a click's
  run record gives the test, the mission text the click measured, and the
  record a checked reply becomes. The pure steps ask no seat and write no
  store; run-click-test! (step 3c-i) runs them in order with the seat call and
  the store write injected, keeping a per-click file as the marker."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.pattern-belief :as pattern-belief]
            [futon2.aif.pattern-trial-write :as trial-write]
            [futon2.aif.want-cascade-testing :as testing])
  (:import [java.nio.file Files StandardCopyOption StandardOpenOption
            FileAlreadyExistsException]
           [java.time Instant]
           [java.util UUID]))

(defn- refused [reason & {:as detail}]
  (merge {:status :refused :reason reason} detail))

(defn- named? [x] (and (string? x) (not (str/blank? x))))

(defn test-inputs
  "What RUN-RECORD gives the test of its want click: the run id (:run/id),
  the target, cascade id and nodes of the executed want entry
  ([:want-selection :after-selection :entry :action]), and the mission file
  the outer selection named ([:outer/selection :selected-source]). Refuses,
  as data, a record with no want entry (:not-a-want-click), no run id
  (:no-run-id), no nodes (:no-nodes), a node not named by a string row-id
  (:node-without-row-id; a line number is not a row's name) or no mission
  source (:no-mission-source). Never throws."
  [run-record]
  (let [action (when (map? run-record)
                 (get-in run-record [:want-selection :after-selection :entry :action]))
        nodes (when (map? action) (:nodes action))
        source (when (map? run-record) (get-in run-record [:outer/selection :selected-source]))
        unnamed (when (sequential? nodes)
                  (first (keep-indexed (fn [i node]
                                         (when-not (and (map? node) (named? (:row-id node)))
                                           i))
                                       nodes)))]
    (cond
      (not (and (map? action) (named? (:target action)) (named? (:cascade-id action))))
      (refused :not-a-want-click)

      (not (named? (:run/id run-record)))
      (refused :no-run-id)

      (not (and (sequential? nodes) (seq nodes)))
      (refused :no-nodes)

      unnamed
      (refused :node-without-row-id :node unnamed)

      (not (and (map? source) (named? (:path source)) (named? (:sha256 source))))
      (refused :no-mission-source)

      :else
      {:status :ok
       :run-id (:run/id run-record)
       :target (:target action)
       :cascade-id (:cascade-id action)
       :cascade {:nodes (vec nodes)}
       :mission (select-keys source [:path :sha256])})))

(defn mission-text-at
  "The text of the mission file INPUTS name, read with READ-FILE, when its
  sha256 (the hash want-mission-inputs checks the selection's sha with) is the
  one the click recorded: {:status :ok :text ...}. Otherwise
  :mission-changed-since-click with both shas, or :mission-unreadable. The
  reply is checked against the text the click measured (OPTIONS point 2)."
  [inputs read-file]
  (let [{:keys [path sha256]} (:mission inputs)
        text (try (read-file path) (catch Throwable _ nil))]
    (cond
      (not (string? text))
      (refused :mission-unreadable :path path)

      (not= sha256 (identity/sha256 text))
      (refused :mission-changed-since-click :recorded sha256 :found (identity/sha256 text))

      :else {:status :ok :text text})))

(defn check-options
  "check-test-reply's options for INPUTS: the mission path, and a read-file
  that answers the mission path with MISSION-TEXT (the measured revision from
  mission-text-at) and every other path with READ-FILE."
  [inputs mission-text read-file allowed-roots]
  (let [path (get-in inputs [:mission :path])]
    {:mission-path path
     :allowed-roots allowed-roots
     :read-file (fn [p] (if (= (str p) path) mission-text (read-file p)))}))

(defn trial-record
  "The record pattern-trial-edges/record->edges takes, from INPUTS, REPLY-META
  ({:job-id :reader-seat :raw-sha256}, and :author-seat when the click's author
  is known) and CHECKED (check-test-reply's result). The record is written
  whatever was kept, with check-test-reply's :status (:checked when it gives
  none): no kept entry is a record with no edge, not a refusal (OPTIONS point
  8). Refuses a job id without a parseable time (:record-without-job-time), a
  reader that is the click's author (:reader-is-the-author), and a record the
  stored-record check rejects (:record-defect, with its reason)."
  [inputs {:keys [job-id reader-seat raw-sha256 author-seat]} checked]
  (let [record {:target (:target inputs)
                :cascade-id (:cascade-id inputs)
                :run-id (:run-id inputs)
                :job-id job-id
                :reader-seat reader-seat
                :raw-sha256 raw-sha256
                :mission-sha256 (get-in inputs [:mission :sha256])
                :status (or (:status checked) :checked)
                :kept (vec (:kept checked))
                :dropped (vec (:dropped checked))}]
    (cond
      (nil? (pattern-belief/job-ms record))
      (refused :record-without-job-time :job-id job-id)

      (and (some? author-seat) (= author-seat reader-seat))
      (refused :reader-is-the-author :reader-seat reader-seat)

      :else
      (if-let [defect (testing/record-defect record)]
        (refused :record-defect :defect defect)
        record))))

;; ---------------------------------------------------------------------------
;; Step 3c-i: run one closed click's test (OPTIONS-wm, "asking the test after
;; a want click", points 5 to 8). The per-click file <record-dir>/<run-id>.edn
;; is the marker: created once, before anything is asked; a second run that
;; finds it asks nothing. Every later state replaces the whole file.

(def click-test-schema :wm/click-test-v1)

(def format-correction
  "Appended to the prompt for the one correction round (step 1b's simple
   rule: the reply did not parse; send it once more with the format restated)."
  (str "\n\nFORMAT CORRECTION (one round only): the previous response did not parse as "
       "one JSON object with a \"tests\" array. Return one valid JSON object with the "
       "same content, in the format given above, as the whole of your reply.\n"))

(defn- utf8 ^bytes [^String s] (.getBytes s "UTF-8"))

(defn- create-file!
  "Write TEXT to FILE only if FILE does not exist. true when created."
  [^java.io.File file text]
  (io/make-parents file)
  (try (Files/write (.toPath file) (utf8 text)
                    ^"[Ljava.nio.file.OpenOption;"
                    (into-array java.nio.file.OpenOption
                                [StandardOpenOption/CREATE_NEW StandardOpenOption/WRITE]))
       true
       (catch FileAlreadyExistsException _ false)))

(defn- replace-file!
  "Replace FILE whole: write a temporary file beside it, then move it over."
  [^java.io.File file text]
  (let [tmp (io/file (.getParentFile file) (str "." (.getName file) "." (UUID/randomUUID) ".tmp"))]
    (spit tmp text)
    (Files/move (.toPath tmp) (.toPath file)
                (into-array java.nio.file.CopyOption
                            [StandardCopyOption/ATOMIC_MOVE StandardCopyOption/REPLACE_EXISTING]))))

(defn- edn-text [value] (str (pr-str value) "\n"))

(defn- ask
  "ASK-FN's answer, or a refusal: a thrown exception is :ask-failed, an ok
   answer without a string :raw and a :job-id is :ask-reply-malformed."
  [ask-fn seat prompt]
  (let [got (try (ask-fn seat prompt)
                 (catch Throwable e (refused :ask-failed :message (.getMessage e))))]
    (cond
      (not (map? got)) (refused :ask-reply-malformed)
      (not= :ok (:status got)) got
      (not (and (string? (:raw got)) (named? (:job-id got)))) (refused :ask-reply-malformed)
      :else got)))

(defn run-click-test!
  "Run the test of one closed want click (RUN-RECORD), with the seat call and
  the store write injected. Opts: :reader-seat (required), :author-seat,
  :ask-fn (fn [seat prompt] -> {:status :ok :job-id :raw} or a refusal),
  :read-file (default slurp), :allowed-roots, :record-dir (required),
  :write-edges-fn (default pattern-trial-write/write-record-edges!),
  :write-opts, :now-fn (instant string; default now).

  1. test-inputs; a refusal is returned and no file is written.
  2. The marker <record-dir>/<run-id>.edn is created only if absent, state
     :asked-pending; if present: :click-test-already-started, nothing asked.
  3. mission-text-at before asking; a refusal: state :not-asked.
  4. A reader that is the author: state :not-asked, :reader-is-the-author.
  5. test-prompt, then ask; a refusal: state :no-reply.
  6. check-test-reply against the measured mission text; an :unparseable
     reply gets one correction round (a refusal there: :no-reply). Every raw
     reply and its sha are kept in the file; the record takes the last reply's
     sha.
  7. trial-record; a refusal: state :record-refused.
  8. write-edges-fn; state :answered with the record and the write result.
     A write refusal leaves the record as it is: the file shows it is not, or
     not wholly, in the store, and it can be written again from the file.

  Returns {:status :ok :state :answered :file :edges} or a refusal carrying
  :state and :file when a file exists. Nothing throws."
  [run-record {:keys [reader-seat author-seat ask-fn read-file allowed-roots record-dir
                      write-edges-fn write-opts now-fn]
               :or {read-file slurp allowed-roots []
                    write-edges-fn trial-write/write-record-edges!
                    now-fn #(str (Instant/now))}}]
  (let [in (test-inputs run-record)]
    (cond
      (= :refused (:status in)) in
      (not (named? reader-seat)) (refused :no-reader-seat)
      (not (fn? ask-fn)) (refused :no-ask-fn)
      (not (named? (some-> record-dir str))) (refused :no-record-dir)
      :else
      (let [file (io/file (str record-dir) (str (:run-id in) ".edn"))
            path (.getPath file)
            base {:schema click-test-schema :run-id (:run-id in)
                  :reader-seat reader-seat :at (now-fn)}
            created? (try (create-file! file (edn-text (assoc base :state :asked-pending)))
                          (catch Throwable e e))]
        (cond
          (instance? Throwable created?)
          (refused :click-test-file-failed :file path :message (.getMessage ^Throwable created?))

          (not created?)
          (refused :click-test-already-started :file path
                   :state (try (:state (edn/read-string (slurp file))) (catch Throwable _ nil)))

          :else
          (let [state! (fn [state m]
                         (replace-file! file (edn-text (merge base {:state state :state-at (now-fn)} m))))
                stop (fn [state refusal m]
                       (try (state! state (assoc m :refusal refusal))
                            (catch Throwable _ nil))
                       (assoc refusal :state state :file path))
                mission (mission-text-at in read-file)]
            (cond
              (= :refused (:status mission)) (stop :not-asked mission {})

              (and (some? author-seat) (= author-seat reader-seat))
              (stop :not-asked (refused :reader-is-the-author :reader-seat reader-seat) {})

              :else
              (let [prompt (testing/test-prompt (:target in) (:cascade in) (get-in in [:mission :path]))
                    options (check-options in (:text mission) read-file allowed-roots)
                    check #(testing/check-test-reply (:cascade in) % options)
                    first-reply (ask ask-fn reader-seat prompt)]
                (if (= :refused (:status first-reply))
                  (stop :no-reply first-reply {})
                  (let [first-checked (check (:raw first-reply))
                        ;; the raw reply is kept, not only its sha: the record
                        ;; can then be checked again from the file alone
                        asks [(-> (select-keys first-reply [:job-id :raw])
                                  (assoc :raw-sha256 (identity/sha256 (:raw first-reply))))]
                        [reply checked asks]
                        (if (= :unparseable (:status first-checked))
                          (let [second-reply (ask ask-fn reader-seat (str prompt format-correction))]
                            (if (= :refused (:status second-reply))
                              [second-reply nil asks]
                              [second-reply (check (:raw second-reply))
                               (conj asks (-> (select-keys second-reply [:job-id :raw])
                                              (assoc :raw-sha256 (identity/sha256 (:raw second-reply))
                                                     :format-correction true)))]))
                          [first-reply first-checked asks])]
                    (if (= :refused (:status reply))
                      (stop :no-reply reply {:asks asks})
                      (let [record (trial-record in {:job-id (:job-id reply) :reader-seat reader-seat
                                                     :raw-sha256 (identity/sha256 (:raw reply))
                                                     :author-seat author-seat}
                                                 checked)]
                        (if (= :refused (:status record))
                          (stop :record-refused record {:asks asks})
                          (let [written (try (write-edges-fn record write-opts)
                                             (catch Throwable e
                                               (refused :trial-write-failed :message (.getMessage e))))]
                            (try
                              (state! :answered {:asks asks :record record :write written})
                              (if (= :refused (:status written))
                                (assoc written :state :answered :file path)
                                {:status :ok :state :answered :file path :edges (:edges written)})
                              (catch Throwable e
                                (refused :click-test-file-failed :file path :state :answered
                                         :message (.getMessage e) :write written)))))))))))))))))
