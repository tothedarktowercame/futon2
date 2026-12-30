(ns futon2.aif.wm.entry-field
  "Read the entire mission field through eligibility, without selecting a mission."
  (:require [clojure.string :as str]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.mission-files :as missions]
            [futon2.aif.wm.store-graph :as store]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.mission-candidates :as candidates]
            [futon2.aif.wm.mission-field :as field]))

(defn- check-source [{:keys [id source] :as entry} tables]
  (if-let [table (get tables id)]
    (let [digest (get-in table [:reading :content-sha256])]
      (if (= (:sha256 source) digest)
        entry
        (assoc (dissoc entry :work-source :open-holes) :tag :refused
               :reason :p1-source-mismatch :p1-sha256 digest)))
    entry))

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
  "Project a scan and stored registry (sequences or loader maps) with P1
  readings by id and one pinned graph. The graph holds
  :targets, :builds and :enlarges with :sha256, and :of digests by target.
  K31 accounts for the union. K36 partitions admitted ids into rows and
  unread readings. Selectable is a subset of rows, not a second field tag.
  An admitted mission's edge without a digest refuses the whole read by
  name, stating [mission benefit]. This is a reader failure, outside the
  four Lean records. The edge is neither dropped nor taken as a link."
  [inputs]
  (let [{:keys [missions stored p1 graph]} inputs
        projection (field/project-field missions stored p1)]
    (cond
      (or (nil? missions) (nil? stored)) {:status :refused :reason :missing-population}
      (= :refused (:status projection)) projection
      (not= :ok (:status graph))
      {:status :refused :reason :links-unread :graph graph
       :entries (:entries projection)}
      :else
      (let [entries (mapv #(check-source % p1) (:entries projection))
            edges (paths graph)
            links (into {} (for [{:keys [id tag]} entries :when (= :admitted tag)]
                             [id {:edges (get edges (str/lower-case id) [])}]))
            bad (without-digest links)]
        (if (seq bad)
          {:status :refused :reason :edge-without-digest :edges bad :entries entries}
          (-> (candidates/mission-rows entries links p1)
              (assoc :status :ok :entries entries :links links
                     :pins {:sources (into {} (map (juxt :id :source)) entries)
                            :p1 (into {} (map (fn [[id table]]
                                                [id (assoc (:reading table) :status (:status table))])) p1)
                            :graph-counts (:counts graph)})
              (assoc-in [:counts :edges-without-digest] 0)))))))

(defn- read-p1 [path]
  ;; P1 refusals have no :reading. Pin even those bytes, without a second read.
  (let [text (slurp path :encoding "UTF-8")
        table (p1/read-hole-table {:path path :text text})]
    (if (:reading table)
      table
      (assoc table :reading {:path path :content-sha256 (host/sha256 (.getBytes text "UTF-8"))}))))

(defn- capture [ask records]
  (fn [query]
    (let [answer (ask query)
          returned (concat (:records answer) (keep :record (:results answer)))]
      (swap! records into (map (juxt :id identity) returned))
      answer)))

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
             (edge-pins @records host/clusion-id))
      graph)))

(defn read-field!
  "Read the registry and one store graph. No registry refresh, target
  argument, field fallback or selection. Include inconclusive contracts in
  the P1 read because breadcrumbs can supply their missing work.
  The code-root arity also retains the input tables and both populations
  for mission input assembly from the same read."
  ([] (dissoc (read-field! missions/default-code-root) :input-tables :file-ids :stored-ids))
  ([code-root]
   (try
     (let [missions (missions/load-missions-from-files code-root)
           stored (missions/load-missions)
           projected (field/project-field missions stored)]
       (if (= :refused (:status projected))
         projected
         (let [eligible (filter #(or (= :admitted (:tag %))
                                     (= :source-contract-not-conclusive (:reason %)))
                                (:entries projected))
               tables (into {} (for [{:keys [id source]} eligible]
                                 [id (read-p1 (:path source))]))]
           (assoc (field-reading {:missions missions :stored stored :p1 tables
                                  :graph (read-graph)})
                  :input-tables tables
                  :file-ids (set (map :id (:missions missions)))
                  :stored-ids (set (map :id (:missions stored)))))))
     (catch java.io.FileNotFoundException e
       {:status :refused :reason :source-unavailable :message (.getMessage e)})
     (catch clojure.lang.ExceptionInfo e
       {:status :refused :reason (or (:kind (ex-data e)) (:type (ex-data e)))}))))
