(ns futon2.aif.want-cascade
  "Join 1 of E-interpret-at-the-click: a pinned recruitment becomes cascades.

  A recruited regularity is a node. Two things paste nodes together, and both
  are read off the recruitment, not supplied by an author:

  - a want: every regularity recruited for one open row bears on that row's
    openness, so those regularities meet at the row;
  - a regularity: one recruited for two rows joins those rows.

  A cascade is a connected piece of that want/regularity graph. It is a
  candidate policy: 'work on these wants, on the supposition that these
  regularities are in effect'. Pure; no reader call, nothing written."
  (:require [clojure.set :as set]
            [futon2.aif.row-id :as row-id]))

(def schema :wm/want-cascades-v1)

(defn- node
  "POOLS is keyed by [row-id pattern] (the manifest keys candidates by row-id,
  item 21 slice 3). The node names its want by :row-id, the edge key since
  item 21 slice 6e and the one want-execution matches to the analysis
  sentence id (slice 5), and keeps :row, the line where the row sits now, as
  a locator."
  [pools want entry]
  (let [pool (get pools [(:row-id want) (:pattern entry)])]
    {:pattern (:pattern entry)
     :row (:row want)
     :row-id (:row-id want)
     :relation (:relation entry)
     :judgement (:judgement entry)
     :because (:because entry)
     :why (:why entry)
     :test (:test entry)
     ;; where the regularity came from; absent when the manifest predates pools
     :pool (if pool {:status :known :value pool} {:status :absent :reason :pool-not-recorded})}))

(defn- pools-by-row-pattern [candidates]
  (into {}
        (for [[row-id entries] candidates
              :when (sequential? entries)
              entry entries
              :when (:pool entry)]
          [[row-id (:pattern entry)] (:pool entry)])))

(defn- components
  "Connected pieces of the graph whose vertices are rows (by row-id) and
  patterns and whose edges are recruitments."
  [nodes]
  (let [edges (map (fn [n] #{[:row (:row-id n)] [:pattern (:pattern n)]}) nodes)]
    (reduce (fn [groups edge]
              (let [{touching true apart false} (group-by #(boolean (seq (set/intersection % edge))) groups)]
                (conj (vec apart) (apply set/union edge touching))))
            []
            edges)))

(defn- joins
  "Where nodes meet: at a want (two regularities on one row) or at a
  regularity (one regularity on two rows). Rows are named by row-id (item 21
  slice 6a); want-reading-policies/policies refuses a record want without one
  before any cascade is built."
  [nodes]
  (let [at-row (for [[row-id ns] (group-by :row-id nodes)
                     :when (< 1 (count ns))]
                 {:at {:want row-id} :between (vec (sort (map :pattern ns)))})
        at-pattern (for [[pattern ns] (group-by :pattern nodes)
                         :when (< 1 (count ns))]
                     {:at {:regularity pattern} :between (vec (sort (map :row-id ns)))})]
    (vec (concat (sort-by (comp :want :at) at-row)
                 (sort-by (comp :regularity :at) at-pattern)))))

(defn cascades
  "RECORD is a :wm/want-recruitment-v1 record; CANDIDATES the manifest's map of
  row-id to candidate entries (for the pool each regularity came from). Wants
  with nothing recruited are listed apart as :unserved: they are not a cascade,
  and whether one carries a drafted flexiarg is said. A cascade's :id is
  row-id/cascade-id of its rows' row-ids (item 21 slice 6d), and cascades are
  listed sorted by it. Its :wants is the sorted vector of those row-ids
  (slice 6e; before, the lines)."
  [record candidates]
  (let [pools (pools-by-row-pattern candidates)
        nodes (vec (for [want (:wants record) entry (:recruited want)]
                     (node pools want entry)))
        pieces (components nodes)
        cascade (fn [piece]
                  (let [rows (into (sorted-set) (comp (filter #(= :row (first %))) (map second)) piece)
                        mine (filterv #(contains? rows (:row-id %)) nodes)]
                    {:id (row-id/cascade-id (:target record) (vec rows))
                     :wants (vec rows)
                     :nodes (vec (sort-by (juxt :row :pattern) mine))
                     :joins (joins mine)}))]
    {:schema schema
     :mode :record-only
     :target (:target record)
     :mission-sha256 (:mission-sha256 record)
     :library-commit (:library-commit record)
     :cascades (vec (sort-by :id (map cascade pieces)))
     :unserved (vec (for [want (:wants record) :when (empty? (:recruited want))]
                      {:row (:row want)
                       :row-id (:row-id want)
                       :thin (boolean (:thin want))
                       :drafted (when (map? (:drafted want)) (:id (:drafted want)))}))}))

(defn scoring-inputs
  "What a scorer may read for one cascade before any pattern is interpreted
  (Joe's Q5: selection is not gated on an interpretation). Counts only; no
  number here is a score.

  :explains  — wants with a strong regularity that explains their openness or
               says why they should close;
  :doubts    — regularities that bear against the mission's stated plan;
  :untested  — every node: a regularity is supposed, not shown, until its test
               is run on the target (none has been);
  :proposed  — nodes from the proposed pool, which have not passed the
               library's admission."
  [cascade]
  (let [nodes (:nodes cascade)
        strong? #(= "strong" (:judgement %))]
    {:id (:id cascade)
     :wants (count (:wants cascade))
     :nodes (count nodes)
     :explains (count (into #{} (comp (filter strong?)
                                      (remove #(= "bears-against-the-plan" (:relation %)))
                                      (map :row-id))
                            nodes))
     :doubts (count (filter #(= "bears-against-the-plan" (:relation %)) nodes))
     :untested (count nodes)
     :proposed (count (filter #(= "proposed" (get-in % [:pool :value])) nodes))
     :pool-unknown (count (filter #(= :absent (get-in % [:pool :status])) nodes))}))
