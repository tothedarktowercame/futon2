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

(defn- unnamed-node
  "The index of the first node of NODES not named by a string :row-id, or nil."
  [nodes]
  (first (keep-indexed (fn [i node]
                         (when-not (and (map? node) (named? (:row-id node)))
                           i))
                       nodes)))

(defn- node-key [node] [(:row-id node) (:pattern node)])

(defn- distinct-nodes
  "NODES with a repeated [row-id pattern] node removed, first occurrence kept."
  [nodes]
  (second (reduce (fn [[seen out] node]
                    (if (contains? seen (node-key node))
                      [seen out]
                      [(conj seen (node-key node)) (conj out node)]))
                  [#{} []] nodes)))

(defn- tied-inputs
  "The tie branch of test-inputs, for a run record whose after-selection
  refusal is :want-tie-at-minimum (tie then test, slice 2). The tied
  cascades are read from the run record's own copy of the refusal, never
  from the failure record's bounded :want-refusal copy."
  [run-record refusal source]
  (let [cascades (:tied-cascades refusal)
        unnamed (when (sequential? cascades)
                  (first (keep-indexed (fn [i c]
                                         (when-let [n (and (map? c) (sequential? (:nodes c))
                                                           (unnamed-node (:nodes c)))]
                                           [i n]))
                                       cascades)))]
    (cond
      (not (and (sequential? cascades) (seq cascades)
                (every? #(and (map? %) (named? (:cascade-id %))
                              (sequential? (:nodes %)) (seq (:nodes %)))
                        cascades)))
      (refused :tied-without-nodes)

      (not (named? (:target refusal)))
      (refused :not-a-want-click)

      (not (named? (:run/id run-record)))
      (refused :no-run-id)

      unnamed
      (refused :node-without-row-id :cascade (first unnamed) :node (second unnamed))

      (not (and (map? source) (named? (:path source)) (named? (:sha256 source))))
      (refused :no-mission-source)

      :else
      (let [cascades (mapv (fn [c] {:cascade-id (:cascade-id c) :nodes (vec (:nodes c))})
                           cascades)]
        {:status :ok
         :tied? true
         :run-id (:run/id run-record)
         :target (:target refusal)
         :cascades cascades
         :cascade {:nodes (distinct-nodes (mapcat :nodes cascades))}
         :mission (select-keys source [:path :sha256])}))))

(defn test-inputs
  "What RUN-RECORD gives the test of its want click: the run id (:run/id),
  the target, cascade id and nodes of the executed want entry
  ([:want-selection :after-selection :entry :action]), and the mission file
  the outer selection named ([:outer/selection :selected-source]). Refuses,
  as data, a record with no want entry (:not-a-want-click), no run id
  (:no-run-id), no nodes (:no-nodes), a node not named by a string row-id
  (:node-without-row-id; a line number is not a row's name) or no mission
  source (:no-mission-source). Never throws.

  A click that stopped on a tie (after-selection's refusal is
  :want-tie-at-minimum) has no entry; its refusal's :tied-cascades give
  {:status :ok :tied? true :run-id :target :cascades [{:cascade-id :nodes}]
  :cascade {:nodes <their union, a repeated [row-id pattern] once>} :mission}.
  A tie refusal without :tied-cascades (a record from before they were kept)
  is :tied-without-nodes."
  [run-record]
  (let [after (when (map? run-record) (get-in run-record [:want-selection :after-selection]))
        action (when (map? after) (get-in after [:entry :action]))
        refusal (when (map? after) (:refusal after))
        nodes (when (map? action) (:nodes action))
        source (when (map? run-record) (get-in run-record [:outer/selection :selected-source]))
        unnamed (when (sequential? nodes) (unnamed-node nodes))]
    (cond
      (and (not (map? action)) (map? refusal) (= :want-tie-at-minimum (:kind refusal)))
      (tied-inputs run-record refusal source)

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

(defn- answer-tied!
  "The end of run-click-test! for a tied click (tie then test, slice 2): one
  trial record per tied cascade, in :cascades order, each with its own
  :cascade-id and the kept entries whose [row-id pattern] is one of its nodes
  (an entry on a node two cascades share goes into both; the fold counts it
  once, its trial key being [target row pattern]). Each record's :dropped
  holds the dropped entries on its nodes and those on no tied cascade's node
  (:not-a-node). A trial-record refusal for any cascade stops :record-refused
  before any write. Otherwise every record's write is attempted, none skipped
  for an earlier refusal; the file is :answered with :records and :writes in
  the same order. All writes ok: {:status :ok :state :answered :file :edges
  <their sum>}; otherwise :trial-write-partial carrying every write result."
  [in reply-meta checked {:keys [asks write-edges-fn write-opts state! stop path]}]
  (let [keys-of (fn [c] (set (map node-key (:nodes c))))
        all-keys (reduce into #{} (map keys-of (:cascades in)))
        dropped-key (fn [d] (node-key (:entry d)))
        records (mapv (fn [c]
                        (let [ks (keys-of c)]
                          (trial-record
                           (assoc in :cascade-id (:cascade-id c))
                           reply-meta
                           (assoc checked
                                  :kept (filterv #(contains? ks (node-key %)) (:kept checked))
                                  :dropped (filterv #(let [k (dropped-key %)]
                                                       (or (contains? ks k)
                                                           (not (contains? all-keys k))))
                                                    (:dropped checked))))))
                      (:cascades in))
        bad (first (keep-indexed (fn [i r] (when (= :refused (:status r)) [i r])) records))]
    (if bad
      (let [[i refusal] bad]
        (stop :record-refused
              (assoc refusal :cascade-id (:cascade-id (nth (:cascades in) i)))
              {:asks asks}))
      (let [writes (mapv (fn [record]
                           (try (write-edges-fn record write-opts)
                                (catch Throwable e
                                  (refused :trial-write-failed :message (.getMessage e)))))
                         records)
            all-ok? (every? #(not= :refused (:status %)) writes)]
        (try
          (state! :answered {:asks asks :records records :writes writes})
          (if all-ok?
            {:status :ok :state :answered :file path
             :edges (reduce + 0 (keep #(when (number? (:edges %)) (:edges %)) writes))}
            (refused :trial-write-partial :writes writes :state :answered :file path))
          (catch Throwable e
            (refused :click-test-file-failed :file path :state :answered
                     :message (.getMessage e) :writes writes)))))))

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
  For a tied click (test-inputs :tied? true) steps 7 and 8 are answer-tied!:
  one ask over the union of the tied cascades' nodes, then one record per
  tied cascade, the file holding :records and :writes.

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
                      (let [reply-meta {:job-id (:job-id reply) :reader-seat reader-seat
                                        :raw-sha256 (identity/sha256 (:raw reply))
                                        :author-seat author-seat}]
                        (if (:tied? in)
                          (answer-tied! in reply-meta checked
                                        {:asks asks :write-edges-fn write-edges-fn
                                         :write-opts write-opts :state! state!
                                         :stop stop :path path})
                          (let [record (trial-record in reply-meta checked)]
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
                                             :message (.getMessage e) :write written)))))))))))))))))))
