(ns futon2.aif.want-click-trial
  "Pure steps between a closed want click and a stored pattern trial (item 7
  step 3a; OPTIONS-wm, \"asking the test after a want click\"): what a click's
  run record gives the test, the mission text the click measured, and the
  record a checked reply becomes. Nothing here asks a seat or writes a store."
  (:require [clojure.string :as str]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.pattern-belief :as pattern-belief]
            [futon2.aif.want-cascade-testing :as testing]))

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
