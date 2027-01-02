(ns futon2.aif.wm.mission-inputs
  "Assemble SelectionRunRecord.Raw from field, state records and Giraffe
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
           [java.security SecureRandom]
           [java.sql DriverManager]))

(def live-paths
  "Paths for the read-only diagnostic. All readers take paths as arguments."
  {:code-root files/default-code-root
   :giraffe-root "/home/joe/storage/giraffe"
   :objects "/home/joe/storage/giraffe/objects.sqlite"
   :records "/home/joe/storage/cascade-live/records/giraffe-watcher.jsonl"
   :unread "/home/joe/storage/cascade-live/records/claude-5.jsonl"})

(def provisional
  "Supplied inputs for SelectionRunRecord.Raw. Keep the sources and
   settings as plain data so the run can carry them beside its record."
  {:readiness {:reason "The newest Giraffe order is the readiness source. Held cannot start."
               :source "order.status" :held :not-ready}
   :cone {:reason "The order can lack a cone count." :source "order.cone" :default 0}
   :unblocks {:reason "The order can lack an unblock count." :source "order.unblocks" :default 0}
   :rank {:reason "Priority position stands in for an explicit mission rank."
          :source "One-based priority position"}
   :flags {:reason "No reader for placed work, unmet need, later item or non-work placement."
           :value [false false false false]}
   :reach {:reason "No reach source. The five compiled steps do not inspect reach." :value 1}
   :scope {:reason "The file label supplies scope. Open files are in scope and closed files stay published." :source "File label"}
   :delivery {:reason "no source for mission delivery; closed is not delivered" :value false}
   :needs {:reason "Only explicit mission needs are available." :source "Field needs reading"}
   :benefit-links {:reason "Use distinct benefits, retaining sets." :source "Field edges"}
   :stated {:reason "no source for benefit realisation; closed is not delivered" :value false}
   :slice-source {:reason "The watcher file supplies the state history." :source "Record file path"}
   :slice-cutoff {:reason "No independent cutoff is published. Use the latest time read, or zero for an empty slice."
                  :source "Maximum record time in epoch milliseconds"}
   :unread-count {:reason "Only the companion file exposes a count." :source "Lines in claude-5.jsonl"}
   :store {:reason "No stored belief exists." :value nil}
   :promised {:reason "No marker for a promised belief is available." :value false}
   :channel {:reason "A start provisionally reports pending." :value :pending-reading}
   :calibration {:reason "Use the unit 17 witness until calibrated." :value 3/4}
   :focus {:reason "The priority file supplies relations directly. The focus argument is unused."
           :value 0}
   :relation {:reason "Read each mission’s focus or association by id. Use [:other 0] when absent."
              :source "Priority relation"}
   :preference {:reason "Use CascadeCoApplyG.classKernel 1 until a live preference is supplied."
                :value [11/23 7/23 1/23 1/23 3/23]}
   :temperature {:reason "No live temperature. SelectionLiveInputs.massOrder preserves the winner."
                 :value 1}
   :draw {:reason "A tie needs a sealed draw. The diagnostic reader supplies none."
          :source "The build draws 53 bits of SecureRandom before the field read."
          :value nil}
   :budget {:reason "Ruled 2026-12-30 on SelectionSurvivors.work. It does not bound the class trial's time."
            :value 1000000}
   :class-limit {:reason "a limit of the build, not a Lean refusal" :value 32}})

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
                 :held (get-in provisional [:readiness :held])
                 (refuse! [:unknown-status (mission-id id) status]))
        defaults (fn [key] (get-in provisional [key :default]))]
    {:facts [mapped (or unblocks (defaults :unblocks)) (or cone (defaults :cone))]
     :held? (= status :held)
     :missing-counts (cond-> #{} (nil? unblocks) (conj :unblocks) (nil? cone) (conj :cone))}))

(defn- priority-row [{:keys [relation pass-rank]} position]
  {:rank (inc position)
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

(defn- pin [{:keys [source]}]
  (when (and (not (str/blank? (:path source))) (not (str/blank? (:sha256 source))))
    (select-keys source [:path :sha256])))

(defn publication
  "SelectionMissionField.dispose takes every published ID, including
   missions outside scope. Use a provisional reference over sorted triples."
  [code-root entries]
  (let [ordered (menu/sorted entries)
        triples (mapv (fn [{:keys [id source]}] [id (:path source) (:sha256 source)]) ordered)]
    {:ref {:path code-root :sha256 (host/sha256 (.getBytes (pr-str triples) StandardCharsets/UTF_8))}
     :candidates (mapv :id ordered)
     :sources (vec (for [entry ordered :let [p (pin entry)] :when p] [(:id entry) p]))}))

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
        names (candidates/benefit-names reading)
        order (get-in giraffe [:order id])
        priority (get-in giraffe [:priority id])]
    {:id id :pin (pin entry)
     :kind (kind names) :link (when (= 1 (count names)) (first names))
     :in-scope (candidates/in-scope-reading entry)
     :needs (candidates/needs-reading entry)
     :delivered (get-in provisional [:delivery :value])
     :facts (:facts order) :rank (:rank priority) :pass-rank (:pass-rank priority)
     :extra (get-in provisional [:flags :value]) :reach (get-in provisional [:reach :value])}))

(defn- mission-relations
  "SelectionRunRecord.Raw.rel. Record the default for every published id
   lacking a relation, before any choice or delivery changes the account."
  [entries priority]
  (let [ids (menu/sort-ids (distinct (map :id entries)))
        recorded (fn [id] (get-in priority [id :relation]))
        missing (filterv #(nil? (recorded %)) ids)]
    {:relations (into {} (map (fn [id] [id (or (recorded id) [:other 0])]) ids))
     :relation-defaults {:count (count missing) :ids missing}}))

(def ^:private dispositions
  [:candidate :delivered :out-of-scope :waiting :no-benefit-stated :benefit-realised])

(defn- report-line
  "Assign every ID to its Lean disposition and reason, or flag an unexpected tag."
  [{:keys [tag reason]} {:keys [row status]}]
  (cond
    (= :unpinned status) [:unruled :unpinned]
    reason [:unruled reason]
    (= tag :closed) [:out-of-scope :closed]
    (not= tag :admitted) [:unruled tag]
    (= :candidate status) [:candidate (if (= :none (:kind row)) :none (first (:kind row)))]
    (= :delivered status) [:delivered :filled-in-scope-holes]
    :else [(if (vector? status) (first status) status) status]))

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
                   (zipmap (conj dispositions :unruled) (repeat empty-line))
                   grouped)
            reported (mapcat :ids (mapcat (comp vals :reasons) (vals lines)))]
        (if-let [cause (menu/check published (menu/sort-ids reported))]
          {:refusal cause}
          {:counts (menu/counts account)
           :dispositions (select-keys lines dispositions)
           :unruled (:unruled lines)})))))

(defn assemble
  "SelectionRunRecord.Raw. Preserve the submitted publication and roster
   even when disposal fails. Relations are keyed by mission id. Only successful accounts
   supply a disposition report."
  [code-root field giraffe]
  (cond
    (not= :ok (:status field))
    {:refusal (cond-> [:field (:reason field)]
                (:edges field) (conj (:edges field))
                (:ids field) (conj (:ids field)))}
    (:refusal giraffe) giraffe
    :else
    (let [pub (publication code-root (:entries field))
          roster (mapv #(mission-row % field giraffe) (:entries field))
          value (fn [name] (get-in provisional [name :value]))
          stated (constantly (value :stated))
          account (:account (menu/dispose pub roster stated))
          {:keys [relations relation-defaults]} (mission-relations (:entries field) (:priority giraffe))]
      (cond-> {:inputs {:pub pub :roster roster :stated stated
                        :store (constantly (value :store)) :promised (constantly (value :promised))
                        :pending #{}
                        :focus (value :focus) :relation (fn [id] (get relations id [:other 0]))
                        :preference (value :preference) :temperature (value :temperature)
                        :budget (value :budget) :draw (value :draw) :class-limit (value :class-limit)}
               :relations relations
               :outside-lean-record {:relation-defaults relation-defaults}}
        account (update :outside-lean-record merge
                        (disposition-report (:entries field) account)
                        (select-keys (:counts field) [:files :open :closed])
                        (select-keys field [:skipped :unlabelled]))))))

(def ^:private ^SecureRandom random-source (SecureRandom.))

(defn- random-word []
  (.nextLong random-source))

(defn draw!
  "SelectionDraw.Draw.Valid. Use the high 53 bits of one random word
   as the numerator of an exact rational in [0, 1)."
  []
  (/ (unsigned-bit-shift-right (random-word) 11) (bit-shift-left 1 53)))

(defn read-inputs!
  "SelectionRunRecord.Raw at the reader boundary. Keep the file digest
   beside the source and latest time. Reader failures precede the run.
   Benefit titles and title conflicts are for the seats, outside the Lean
   record. Neither Raw nor its roster rows carry them."
  [{:keys [code-root records unread] :as paths}]
  (try
    (let [field (field/read-field! code-root)
          giraffe (when (= :ok (:status field)) (read-giraffe! paths))
          assembled (assemble code-root field giraffe)
          slice (when-not (:refusal assembled) (observations/read-records records))]
      (cond
        (:refusal assembled) assembled
        (:refusal slice) slice
        :else
        (let [history (:records slice)
              cutoff (reduce max 0 (map :at history))
              count-unread (observations/count-unread-lines unread)]
          (-> assembled
              (merge (select-keys field [:titles :title-conflicts]))
              (assoc :field (dissoc field :titles :title-conflicts)
                     :giraffe giraffe :slice slice :unread-count count-unread)
              (update :inputs assoc :records history :slice [(str records) cutoff]
                      :slice-sha256 (:sha256 slice) :unread-count count-unread)))))
    (catch java.io.IOException e {:refusal [:reader (.getMessage e)]})
    (catch java.sql.SQLException e {:refusal [:giraffe-reader (.getMessage e)]})))

(defn read-inputs-with-draw!
  "SelectionDraw.SelectionInputs. Seal one draw before reading the field.
   Preserve reader refusals and supply the draw only to a successful Raw."
  [paths]
  (let [draw (draw!)
        data (read-inputs! paths)]
    (if (:inputs data)
      (assoc-in data [:inputs :draw] draw)
      data)))
