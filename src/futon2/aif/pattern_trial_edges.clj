(ns futon2.aif.pattern-trial-edges
  "Pattern trials as edges and back (item 7 step 2a; OPTIONS-wm, \"the stored
  form of a pattern trial\"). Pure: no store I/O. An edge is the internal map a
  store adapter will write as a `wm/pattern-trial` hyperedge:

    {:type \"wm/pattern-trial\"
     :endpoints [pattern-id row-id]
     :id <sha256 of the canonical [record-hash pattern-id row-id]>
     :props {:target :job-id :in-effect :predicted :record-hash}}

  :record-hash is pattern-belief/record-id of the source record, the same on
  every edge of one record. The edge keeps what pattern-belief/advance reads
  (job id, target, row, pattern, the two observations); the evidence stays in
  the source record, so a record rebuilt from edges hashes differently from its
  source (OPTIONS point 11). Every refusal is a returned
  {:status :refused :reason ..}; nothing throws and nothing falls back."
  (:require [futon2.aif.action-identity :as identity]
            [futon2.aif.pattern-belief :as pattern-belief]))

(def edge-type "wm/pattern-trial")

(def ^:private prop-keys [:target :job-id :in-effect :predicted :record-hash])

(defn- refused [reason & {:as detail}]
  (merge {:status :refused :reason reason} detail))

(defn- refused? [x] (and (map? x) (= :refused (:status x))))

(defn edge-id
  "The edge id: sha256 over the canonical [record-hash pattern-id row-id]. Not
  the store's default id from type and endpoints, which would make every trial
  of one pattern on one row a single edge (OPTIONS point 8)."
  [record-hash pattern-id row-id]
  (identity/sha256 (identity/printed false (identity/canonical [record-hash pattern-id row-id]))))

(defn record->edges
  "One edge per kept entry of RECORD that has both observations. An entry with
  neither the observations nor an outcome claim gives no edge. Refuses: a
  record without a parseable job time (:record-without-job-time); a
  reader-chosen entry (:entry-outcome-without-observation, the fold's own
  reason); an observed entry named only by an integer :row
  (:entry-without-row-id: a line number is not a key); a record with two
  observed entries for one pattern on one row (:record-repeats-a-trial: they
  would be one edge id, and the reader would refuse it)."
  [record]
  (let [kept (:kept record)]
    (cond
      (nil? (pattern-belief/job-ms record))
      (refused :record-without-job-time)

      (some pattern-belief/reader-chosen-entry? kept)
      (refused :entry-outcome-without-observation)

      (some #(and (pattern-belief/observed-entry? %) (not (string? (:row-id %)))) kept)
      (refused :entry-without-row-id)

      (let [trials (map (juxt :pattern :row-id) (filter pattern-belief/observed-entry? kept))]
        (not= (count trials) (count (distinct trials))))
      (refused :record-repeats-a-trial)

      :else
      (let [record-hash (pattern-belief/record-id record)]
        (vec (for [entry kept
                   :when (pattern-belief/observed-entry? entry)
                   :let [{:keys [pattern row-id]} entry]]
               {:type edge-type
                :endpoints [pattern row-id]
                :id (edge-id record-hash pattern row-id)
                :props {:target (:target record)
                        :job-id (:job-id record)
                        :in-effect (:in-effect entry)
                        :predicted (:predicted entry)
                        :record-hash record-hash}}))))))

(defn- edge-defect [edge]
  (let [{:keys [type endpoints props]} edge]
    (cond
      (not= edge-type type) :not-a-pattern-trial-edge
      (not (and (vector? endpoints) (= 2 (count endpoints))
                (every? string? endpoints)
                (string? (:id edge))))
      :edge-incomplete
      (not (and (map? props) (every? #(some? (get props %)) prop-keys)))
      :edge-incomplete
      (nil? (pattern-belief/job-ms props)) :record-without-job-time
      (not= (:id edge) (edge-id (:record-hash props) (first endpoints) (second endpoints)))
      :edge-id-not-derived)))

(defn edges->records
  "Records rebuilt from EDGES, in the order the fold must see them: by job
  time, then record hash, then edge id (OPTIONS point 5; with equal job times
  the first record seen keeps the trial, so the lower record hash wins). Each
  record is {:target :job-id :kept [{:row-id :pattern :in-effect :predicted}]}.
  An edge given twice with the same content is one edge. Refuses: an edge
  missing a prop or endpoint (:edge-incomplete), not of this type
  (:not-a-pattern-trial-edge), or with an unparseable job id
  (:record-without-job-time); an edge whose :id is not the one derived from
  its record hash and endpoints (:edge-id-not-derived); two edges with one :id and different content
  (:edge-id-conflict); edges of one record hash that disagree on :target or
  :job-id (:edge-record-disagrees)."
  [edges]
  (or (some (fn [e] (when-let [d (edge-defect e)] (refused d :id (:id e)))) edges)
      (let [by-id (group-by :id edges)]
        (or (some (fn [[id es]] (when (< 1 (count (distinct es))) (refused :edge-id-conflict :id id)))
                  by-id)
            (let [unique (map (comp first val) by-id)
                  sorted (sort-by (fn [e] [(pattern-belief/job-ms (:props e))
                                           (get-in e [:props :record-hash])
                                           (:id e)])
                                  unique)
                  hashes (distinct (map #(get-in % [:props :record-hash]) sorted))
                  grouped (group-by #(get-in % [:props :record-hash]) sorted)]
              (or (some (fn [h]
                          (let [es (grouped h)]
                            (when (< 1 (count (distinct (map #(select-keys (:props %) [:target :job-id]) es))))
                              (refused :edge-record-disagrees :record-hash h))))
                        hashes)
                  (mapv (fn [h]
                          (let [es (grouped h)
                                props (:props (first es))]
                            {:target (:target props)
                             :job-id (:job-id props)
                             :kept (mapv (fn [{[pattern row-id] :endpoints p :props}]
                                           {:row-id row-id :pattern pattern
                                            :in-effect (:in-effect p) :predicted (:predicted p)})
                                         es)}))
                        hashes)))))))

(defn history-of-edges
  "pattern-belief/history of advance from the empty state over the records
  rebuilt from EDGES, with :trials, the count of trials the fold holds, and
  :record-hashes, the set of source record hashes read (for the click mark). Any refusal, of the rebuild or of advance, is
  returned unchanged."
  [edges]
  (let [records (edges->records edges)]
    (if (refused? records)
      records
      (let [state (pattern-belief/advance pattern-belief/empty-state records)]
        (if (refused? state)
          state
          {:history (pattern-belief/history state)
           :trials (count (:trials state))
           :record-hashes (set (map #(get-in % [:props :record-hash]) edges))})))))
