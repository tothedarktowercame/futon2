(ns futon2.aif.wm.entry-field
  "Read the entire mission field through eligibility, without selecting a mission."
  (:require [clojure.string :as str]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.mission-files :as missions]
            [futon2.aif.wm.store-graph :as store]
            [futon2.aif.wm.mission-candidates :as candidates]
            [futon2.aif.wm.mission-field :as field])
  (:import [java.nio.file Files NoSuchFileException Path]))

(defn- source-digest [path]
  (try
    (host/sha256 (Files/readAllBytes (Path/of path (make-array String 0))))
    (catch NoSuchFileException _ nil)))

(defn- changed-sources [entries]
  (vec (for [{:keys [id source tag]} entries
             :when (and (= :admitted tag)
                        (not= (:sha256 source) (source-digest (:path source))))]
         id)))

(defn- paths
  "Direct targets take precedence over a
  single positive enlargement. Retain every population edge for the target."
  [{:keys [builds targets enlarges of]}]
  (let [up (group-by :from (filter #(and (= :plus (keyword (:sign %)))
                                         (contains? targets (:to %))) enlarges))]
    (reduce
     (fn [by-item {:keys [item capability sha256]}]
       (let [direct? (contains? targets capability)
             routes (if direct? [{:to capability}] (get up capability))
             edges (for [{:keys [to] :as route} routes
                         pin (get of to)]
                     (cond-> {:benefit to :builds sha256 :of pin}
                       (not direct?) (assoc :enlarges (:sha256 route))))]
         (update by-item (str/lower-case item) (fnil into []) edges)))
     {} builds)))

(defn- without-digest
  "The [mission benefit] pairs whose graph path lacks a digest, sorted."
  [links]
  (vec (sort (distinct (for [[id {:keys [edges]}] links
                             edge edges :when (not (candidates/digests? edge))]
                         [id (:benefit edge)])))))

(defn field-reading
  "Project a file scan (sequence or loader map) with one
  pinned graph. The graph holds
  :targets, :builds and :enlarges with :sha256, and :of digests by target.
  K31 accounts for every file. K36 partitions admitted ids into rows and
  unread readings. Selectable is a subset of rows, not a second field tag.
  An admitted mission's edge without a digest refuses the whole read by
  name, stating [mission benefit]. This is a reader failure, outside the
  four Lean records. The edge is neither dropped nor taken as a link."
  [inputs]
  (let [{:keys [missions graph]} inputs
        projection (field/project-field missions)
        entries (:entries projection)]
    (cond
      (nil? missions) {:status :refused :reason :missing-population}
      (= :refused (:status projection)) projection
      (not= :ok (:status graph))
      (assoc projection :status :refused :reason :links-unread :graph graph)
      :else
      (let [edges (paths graph)
            links (into {} (for [{:keys [id tag]} entries :when (= :admitted tag)]
                             [id {:edges (get edges (str/lower-case id) [])}]))
            bad (without-digest links)]
        (if (seq bad)
          {:status :refused :reason :edge-without-digest :edges bad :entries entries}
          (-> (merge-with merge projection (candidates/mission-rows entries links))
              (assoc :links links
                     :pins {:sources (into {} (map (juxt :id :source)) entries)
                            :graph-counts (:counts graph)})
              (assoc-in [:counts :edges-without-digest] 0)))))))

(defn- capture [ask records]
  (fn [query]
    (let [answer (ask query)
          returned (concat (:records answer) (keep :record (:results answer)))]
      (swap! records into (map (juxt :id identity) returned))
      answer)))

(defn- newest-titles [cards]
  ;; Store event times are fixed-width UTC strings with milliseconds.
  (let [latest (:event-time (last (sort-by :event-time cards)))]
    (->> cards
         (filter #(= latest (:event-time %)))
         (map #(get-in % [:content :title]))
         (remove str/blank?)
         distinct
         sort
         vec)))

(defn- benefit-titles
  "Group by code, not by subject: two subjects may carry one code."
  [records]
  (let [code #(get-in records [(:subject-clusion-id %) :asserted-content :capability/id])
        cards (filter #(and (= "cascade/capability-card" (get-in % [:method :id])) (code %))
                      (vals records))]
    (reduce-kv
     (fn [result code versions]
       (let [titles (newest-titles versions)]
         (case (count titles)
           0 result
           1 (assoc-in result [:titles code] (first titles))
           (assoc-in result [:title-conflicts code] titles))))
     {:titles {} :title-conflicts {}}
     (group-by code cards))))

(defn- endpoint [record role]
  (some #(when (= role (:role %)) (get-in % [:target :clusion/id])) (:endpoints record)))

(defn- edge-pins
  "Resolve endpoints from the records returned during this graph read.
  Verify each edge's content identity before exposing its digest to K36."
  [records clusion-id]
  (let [typed (group-by (comp first :type-revision) (vals records))
        name-of (fn [id] (let [content (:asserted-content (get records id))]
                           (or (:capability/id content) (:item/id content) (:population/id content))))
        label (fn [r role] (name-of (endpoint r role)))
        pin (fn [r] (let [id (clusion-id r)]
                      (when (= id (:id r)) (last (str/split id #":")))))]
    {:builds (mapv (fn [r] {:item (label r :item) :capability (label r :capability)
                            :sha256 (pin r)}) (:cascade/builds typed))
     :enlarges (mapv (fn [r] {:from (label r :from) :to (label r :to)
                              :sign (get-in r [:asserted-content :sign]) :sha256 (pin r)})
                     (:cascade/enlarges typed))
     :of (reduce (fn [m r]
                   (if (label r :of)
                     (update m (label r :capability) (fnil conj []) (pin r))
                     m))
                 {} (:cascade/of typed))}))

(defn- read-graph []
  (let [records (atom {})
        graph (store/read-graph (capture store/http-ask records))]
    (if (= :ok (:status graph))
      (merge (select-keys graph [:status :counts :targets])
             (benefit-titles @records)
             (edge-pins @records host/clusion-id))
      graph)))

(defn read-field!
  "Read the mission files and one store graph. No target
  argument, field fallback or selection. Check each open file digest after
  the graph read. A changed or removed source refuses the entire field."
  ([] (dissoc (read-field! missions/default-code-root) :file-ids))
  ([code-root]
   (try
     (let [missions (missions/load-missions-from-files code-root)
           projected (field/project-field missions)]
       (if (= :refused (:status projected))
         projected
         (let [graph (read-graph)
               changed (changed-sources (:entries projected))]
           (if (seq changed)
             {:status :refused :reason :source-changed-during-read :ids changed}
             (-> (field-reading {:missions missions :graph graph})
                 (merge (select-keys graph [:titles :title-conflicts]))
                 (assoc :file-ids (set (map :id (:missions missions)))))))))
     (catch java.io.FileNotFoundException e
       {:status :refused :reason :source-unavailable :message (.getMessage e)})
     (catch clojure.lang.ExceptionInfo e
       {:status :refused :reason (or (:kind (ex-data e)) (:type (ex-data e)))}))))
