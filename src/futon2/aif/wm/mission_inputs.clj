(ns futon2.aif.wm.mission-inputs
  "Assemble the inputs to SelectionLiveInputs.liveRun from field and Giraffe
   readings. The diagnostic run is separate from the entry-choice boundary."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.walk :as walk]
            [futon2.aif.wm.benefit-observations :as observations]
            [futon2.aif.wm.entry-field :as field]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.mission-candidates :as candidates]
            [futon2.aif.wm.mission-files :as files]
            [futon2.aif.wm.mission-menu :as menu])
  (:import [java.nio.charset StandardCharsets]
           [java.nio.file Files]
           [java.sql DriverManager]))

(def live-paths
  "Paths for the read-only diagnostic. All readers take paths as arguments."
  {:code-root files/default-code-root
   :giraffe-root "/home/joe/storage/giraffe"
   :objects "/home/joe/storage/giraffe/objects.sqlite"
   :records "/home/joe/storage/cascade-live/records/giraffe-watcher.jsonl"
   :unread "/home/joe/storage/cascade-live/records/claude-5.jsonl"})

;; Provisional inputs and mappings. The reasons belong with the values.
(def provisional
  {:reference {:reason "No publication pin yet. Hash the sorted ID, path and SHA triples."}
   :in-scope {:reason "Admission stands in for an owner's scope decision."
              :read candidates/in-scope-reading}
   :needs {:reason "Only explicit mission needs are available."
           :read candidates/needs-reading}
   :delivered {:reason "Filled in-scope holes stand in for an owner's delivery report."
               :read candidates/delivered-reading}
   :stated {:reason "no source for benefit realisation; complete is not delivered"
            :value (constantly false)}
   :class-preference {:reason "Use CascadeCoApplyG.classKernel 1 until a live preference is supplied."
                      :value [11/23 7/23 1/23 1/23 3/23]}
   :held {:reason "A held mission cannot start." :value :not-ready}
   :missing-count {:reason "No count is available for a nil unblocks or cone." :value 0}
   :rank {:reason "Priority position stands in for an explicit mission rank."
          :read (fn [position] (inc position))}
   :flags {:reason "No reader for placed work, unmet need, later item or non-work placement."
           :value [false false false false]}
   :reach {:reason "No reach source. The five compiled steps do not inspect reach." :value 1}
   :focus {:reason "The priority file supplies relations directly. The focus argument is unused."
           :value 0}
   :temperature {:reason "No live temperature. SelectionLiveInputs.massOrder preserves the winner."
                 :value 1}
   :budget {:reason "Ruled 2026-12-30 on SelectionSurvivors.work. It does not bound the class trial's time."
            :value 1000000}
   :started {:reason "A start is provisionally a pending report under the 3/4 kernel."}})

(defn- refuse! [cause]
  (throw (ex-info "Mission input refused" {:refusal cause})))

(defn- bytes-of [path]
  (Files/readAllBytes (.toPath (io/file path))))

(defn- parse-edn [bytes label]
  (try
    (edn/read-string (String. bytes StandardCharsets/UTF_8))
    (catch Exception _ (refuse! [:invalid-edn label]))))

(defn newest-run
  "Last directory by name with a manifest."
  [root]
  (->> (.listFiles (io/file root))
       (filter #(.isDirectory (io/file %)))
       (filter #(.isFile (io/file % "manifest.edn")))
       (sort-by #(.getName (io/file %)))
       last))

(defn- checked-file [directory manifest filename]
  (let [file (io/file directory filename)
        expected (:sha256 (first (filter #(= filename (:file %)) (:files manifest))))]
    (when-not (.isFile file) (refuse! [:missing-file filename]))
    (let [bytes (bytes-of file)]
      (when-not (= expected (host/sha256 bytes))
        (refuse! [:manifest-mismatch filename]))
      (parse-edn bytes filename))))

(defn- resolve-objects
  "Resolve content-addressed EDN recursively. The object key is the SHA-256
   of the stored bytes. Repeated references share one verified reading."
  [data lookup]
  (let [cache (atom {})]
    (letfn [(expand [node]
              (if-let [sha (and (map? node) (:giraffe/object-ref node))]
                (or (get @cache sha)
                    (let [body (lookup sha)]
                      (when-not body (refuse! [:missing-object sha]))
                      (when-not (= sha (host/sha256 body)) (refuse! [:object-mismatch sha]))
                      (let [value (walk/postwalk expand (parse-edn body sha))]
                        (swap! cache assoc sha value)
                        value)))
                node))]
      {:data (walk/postwalk expand data) :object-count (count @cache)})))

(defn- mission-id [value]
  (cond
    (keyword? value) (name value)
    (string? value) value
    :else (refuse! [:invalid-id value])))

(defn- index-rows [rows key-fn transform]
  (reduce-kv (fn [index position row]
               (let [id (mission-id (key-fn row))]
                 (when (contains? index id) (refuse! [:duplicate-id id]))
                 (assoc index id (transform row position))))
             {} rows))

(defn- field-facts [{:keys [status unblocks cone id]} _]
  (let [mapped (case status
                 :ready :ready
                 :not-ready :not-ready
                 :undetermined :undetermined
                 :held (get-in provisional [:held :value])
                 (refuse! [:unknown-status (mission-id id) status]))
        zero (get-in provisional [:missing-count :value])]
    {:facts [mapped (or unblocks zero) (or cone zero)]
     :held? (= status :held)
     :missing-counts (cond-> #{} (nil? unblocks) (conj :unblocks) (nil? cone) (conj :cone))}))

(defn- priority-row [{:keys [relation pass-rank]} position]
  {:rank ((get-in provisional [:rank :read]) position)
   :pass-rank pass-rank
   :relation (when (#{:focus :associated} relation) relation)})

(defn giraffe-inputs
  "Read the order and priority by mission ID. SelectionMissionField.facts
   supplies the marked default for a mission absent from the order."
  [order priority]
  (try
    {:order (index-rows order :id field-facts)
     :priority (index-rows priority :target priority-row)}
    (catch clojure.lang.ExceptionInfo e (ex-data e))))

(defn read-giraffe
  "Verify the manifest and object bodies before using :content :order.
   The lookup argument returns bytes or nil, allowing an in-memory fixture."
  [directory lookup]
  (try
    (let [bytes (bytes-of (io/file directory "manifest.edn"))
          manifest (parse-edn bytes "manifest.edn")
          pass (checked-file directory manifest "pass.edn")
          priority (checked-file directory manifest "priority.edn")
          {:keys [data object-count]} (resolve-objects [pass priority] lookup)
          order (get-in data [0 :content :order])]
      (when-not (vector? order) (refuse! [:missing-order]))
      (when-not (vector? (second data)) (refuse! [:invalid-priority]))
      (assoc (giraffe-inputs order (second data))
             :run-id (:run-id manifest) :object-count object-count
             :digests (assoc (into {} (map (juxt :file :sha256)) (:files manifest))
                             "manifest.edn" (host/sha256 bytes))))
    (catch clojure.lang.ExceptionInfo e (ex-data e))))

(defn read-giraffe!
  "Open SQLite in read-only URI mode, then close the statement and connection."
  [{:keys [giraffe-root objects]}]
  (if-let [directory (newest-run giraffe-root)]
    (with-open [db (DriverManager/getConnection (str "jdbc:sqlite:" (.toURI (io/file objects)) "?mode=ro"))
                query (.prepareStatement db "SELECT body FROM objects WHERE sha = ?")]
      (read-giraffe directory
                    (fn [sha]
                      (.setString query 1 sha)
                      (with-open [result (.executeQuery query)]
                        (when (.next result) (.getBytes result 1))))))
    {:refusal [:missing-run giraffe-root]}))

(defn- pin [{:keys [tag source]}]
  (when (and (not= :missing-source tag)
             (not (str/blank? (:path source))) (not (str/blank? (:sha256 source))))
    (select-keys source [:path :sha256])))

(defn publication
  "SelectionMissionField.dispose takes every published ID, including
   missions outside scope. Use a provisional reference over sorted triples."
  [code-root entries]
  (let [ordered (menu/sorted entries)
        triples (mapv (fn [{:keys [id tag source]}]
                        (if (= :missing-source tag)
                          [id nil nil]
                          [id (:path source) (:sha256 source)]))
                      ordered)]
    {:ref {:path code-root :sha256 (host/sha256 (.getBytes (pr-str triples) StandardCharsets/UTF_8))}
     :candidates (mapv :id ordered)
     :sources (vec (for [entry ordered :let [p (pin entry)] :when p] [(:id entry) p]))}))

(defn- benefits [reading]
  (vec (menu/sort-ids (distinct (map :benefit (:edges reading))))))

(defn- kind [names]
  (case (count names)
    0 :none
    1 [:single (first names)]
    [:set names]))

(defn- mission-row
  "SelectionMissionNeeds.MissionRow and SelectionMissionField.Row.
   Only a single benefit supplies a mission link. A set retains every name."
  [entry field giraffe]
  (let [id (:id entry)
        reading (get-in field [:links id])
        names (benefits reading)
        order (get-in giraffe [:order id])
        priority (get-in giraffe [:priority id])]
    {:id id :pin (pin entry)
     :kind (kind names) :link (when (= 1 (count names)) (first names))
     :in-scope ((get-in provisional [:in-scope :read]) entry)
     :needs ((get-in provisional [:needs :read]) entry)
     :delivered (and (not= :complete (:disposition entry))
                     ((get-in provisional [:delivered :read]) (get-in field [:input-tables id])))
     :facts (:facts order) :rank (:rank priority) :pass-rank (:pass-rank priority)
     :extra (get-in provisional [:flags :value]) :reach (get-in provisional [:reach :value])}))

(defn- benefit-differences [field]
  (vec (for [{:keys [id]} (:entries field)
             :let [reading (get-in field [:links id])
                   edges (benefits reading)
                   named (vec (menu/sort-ids (distinct (:benefits reading))))]
             :when (not= edges named)]
         {:id id :edges edges :reading named})))

(defn- target-relations
  "SelectionBenefitUnrealised.intake and SelectionMissionField.target.
   Priority is keyed by mission ID, while the scorer receives numbered targets."
  [account priority]
  (let [rows (menu/candidates (menu/intake account))]
    (into {} (map-indexed (fn [index row]
                            [(menu/target index) (get-in priority [(:id row) :relation])])
                          rows))))

(def ^:private dispositions
  [:candidate :delivered :out-of-scope :unpinned :waiting :no-benefit-stated :benefit-realised])

(defn- report-line
  "Keep the Lean disposition, with reader failures and unruled cases
   assigned their own reporting lines. Each entry has exactly one home."
  [{:keys [tag reason disposition]} {:keys [row status]}]
  (let [line (nth dispositions (menu/tag status))]
    (cond
      (= tag :missing-source) [line :missing-source]
      (and (= tag :unread) (#{:unknown-status :source-contract-not-conclusive} reason))
      [:reader-failures reason]
      (and (= tag :refused)
           (#{:complete :inactive :draft :open-mission-without-wants :operator-gated} disposition))
      [line disposition]
      (or (not= tag :admitted) reason) [:unruled (or reason disposition tag)]
      :else
      [line (case line
              :candidate (first (:kind row))
              :delivered :filled-in-scope-holes
              :unpinned :missing-pin
              :out-of-scope :unruled
              status)])))

(defn disposition-report
  "SelectionBenefitUnrealised.tag and total supply the seven counts.
   The reporting lines partition the published IDs by reason. Check
   conservation before indexing either input or returning a report."
  [entries account]
  (let [published (menu/sort-ids (map :id entries))
        accounted (menu/sort-ids (map #(get-in % [:row :id]) account))]
    (if-let [cause (menu/check published accounted)]
      {:refusal cause}
      (let [by-id (into {} (map (juxt :id identity)) entries)
            grouped (group-by #(report-line (by-id (get-in % [:row :id])) %) account)
            empty-line {:count 0 :reasons {}}
            lines (reduce-kv
                   (fn [lines [line reason] members]
                     (let [ids (vec (menu/sort-ids (map #(get-in % [:row :id]) members)))]
                       (-> lines
                           (update-in [line :count] + (count ids))
                           (assoc-in [line :reasons reason] {:count (count ids) :ids ids}))))
                   (zipmap (conj dispositions :reader-failures :unruled) (repeat empty-line))
                   grouped)
            reported (mapcat :ids (mapcat (comp vals :reasons) (vals lines)))]
        (if-let [cause (menu/check published (menu/sort-ids reported))]
          {:refusal cause}
          {:counts (menu/counts account)
           :dispositions (select-keys lines dispositions)
           :reader-failures (:reader-failures lines)
           :unruled (:unruled lines)})))))

(defn assemble
  "Assemble the live input without scoring. The stated predicate and the
   empty belief store are supplied independently of the edge readings.
   SelectionLiveInputs computes its own stop and habit."
  [code-root field giraffe]
  (cond
    (:refusal giraffe) giraffe
    (not= :ok (:status field)) {:refusal [:field (:reason field)]}
    :else
    (let [pub (publication code-root (:entries field))
          roster (mapv #(mission-row % field giraffe) (:entries field))
          stated (get-in provisional [:stated :value])
          disposed (menu/dispose pub roster stated)
          report (or (:refusal disposed)
                     (disposition-report (:entries field) (:account disposed)))]
      (if-let [cause (or (:refusal disposed) (:refusal report))]
        {:refusal cause}
        (let [relations (target-relations (:account disposed) (:priority giraffe))]
          {:inputs {:pub pub :roster roster :stated stated
                    :store (constantly nil) :promised (constantly false)
                    :focus (get-in provisional [:focus :value])
                    :relation (fn [_ target] (relations target))
                    :preference (get-in provisional [:class-preference :value])
                    :temperature (get-in provisional [:temperature :value])
                    :budget (get-in provisional [:budget :value]) :draw nil}
           :outside-lean-record report
           :benefit-differences (benefit-differences field)
           :relations relations})))))

(defn read-inputs!
  "Read the field, newest Giraffe run and all state records. The companion
   line count is the known unread count. No graph attestation total is exposed."
  [{:keys [code-root records unread] :as paths}]
  (let [field (field/read-field! code-root)
        giraffe (read-giraffe! paths)
        assembled (assemble code-root field giraffe)
        slice (observations/read-records records)]
    (cond
      (:refusal assembled) assembled
      (:refusal slice) slice
      :else (assoc assembled :field field :giraffe giraffe :slice slice
                   :unread-count (observations/count-unread-lines unread)))))

(defn run
  "Run the assembled inputs through SelectionBenefitObservations and
   SelectionLiveInputs. This is a diagnostic, outside entry-choice."
  [{:keys [inputs slice unread-count] :as assembled}]
  (if (:refusal assembled)
    assembled
    (observations/live-run inputs (:records slice) unread-count)))
