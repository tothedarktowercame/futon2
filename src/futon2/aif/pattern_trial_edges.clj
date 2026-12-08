(ns futon2.aif.pattern-trial-edges
  "Pattern trials as edges and back (item 7 step 2a; OPTIONS-wm, \"the stored
  form of a pattern trial\"). Pure: no store I/O. An edge is the internal map a
  store adapter will write as a `wm/pattern-trial` hyperedge:

    {:type \"wm/pattern-trial\"
     :endpoints [pattern-id row-id]
     :id <sha256 of the canonical [record-hash pattern-id row-id]>
     :props {:target :job-id :in-effect :predicted :record-hash :record-edges}}

  :record-hash is pattern-belief/record-id of the source record, the same on
  every edge of one record. :record-edges is the number of edges record->edges
  gave that record, an integer: futon1b decodes a JSON body with cheshire
  (futon1b_server.clj parse-payload), which keeps a JSON integer a Long, and
  transform-doc reshapes no scalar prop. A store write is one transaction per
  edge, so a record can be in the store only in part; :record-edges is what
  lets a reader tell (OPTIONS-wm, \"a pattern-trial record that is in the
  store only in part\"). The edge keeps what pattern-belief/advance reads
  (job id, target, row, pattern, the two observations); the evidence stays in
  the source record, so a record rebuilt from edges hashes differently from its
  source (OPTIONS point 11). Every refusal is a returned
  {:status :refused :reason ..}; nothing throws and nothing falls back."
  (:require [futon2.aif.action-identity :as identity]
            [futon2.aif.pattern-belief :as pattern-belief]))

(def edge-type "wm/pattern-trial")

(def prop-keys [:target :job-id :in-effect :predicted :record-hash :record-edges])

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
      (let [record-hash (pattern-belief/record-id record)
            observed (filterv pattern-belief/observed-entry? kept)
            n (count observed)]
        (mapv (fn [{:keys [pattern row-id] :as entry}]
                {:type edge-type
                 :endpoints [pattern row-id]
                 :id (edge-id record-hash pattern row-id)
                 :props {:target (:target record)
                         :job-id (:job-id record)
                         :in-effect (:in-effect entry)
                         :predicted (:predicted entry)
                         :record-hash record-hash
                         :record-edges n}})
              observed)))))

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
      (not (pos-int? (:record-edges props)))
      :edge-incomplete
      (nil? (pattern-belief/job-ms props)) :record-without-job-time
      (not= (:id edge) (edge-id (:record-hash props) (first endpoints) (second endpoints)))
      :edge-id-not-derived)))

(defn edges->records
  "Records rebuilt from EDGES, in the order the fold must see them: by job
  time, then record hash, then edge id (OPTIONS point 5; with equal job times
  the first record seen keeps the trial, so the lower record hash wins). Each
  record is {:target :job-id :kept [{:row-id :pattern :in-effect :predicted}]}.
  An edge given twice with the same content is one edge.

  Returns {:records [...] :incomplete [...]}. A record hash with fewer distinct
  edges than its :record-edges is a record not yet fully written (its edges
  are separate store transactions): it is left out of :records and listed in
  :incomplete as {:record-hash :declared :present}, sorted by hash. Left out
  and recorded, not refused, as Joe ruled for a source in the same position
  (2026-12-04, b2a6019b4).

  Refuses: an edge
  missing a prop or endpoint, or a :record-edges that is not a positive
  integer (:edge-incomplete), not of this type
  (:not-a-pattern-trial-edge), or with an unparseable job id
  (:record-without-job-time); an edge whose :id is not the one derived from
  its record hash and endpoints (:edge-id-not-derived); two edges with one :id and different content
  (:edge-id-conflict); edges of one record hash that disagree on :target,
  :job-id or :record-edges (:edge-record-disagrees); a record hash with more
  distinct edges than it declares (:record-has-more-edges-than-declared; an
  honest writer cannot produce it, ids being derived)."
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
                            (when (< 1 (count (distinct (map #(select-keys (:props %) [:target :job-id :record-edges]) es))))
                              (refused :edge-record-disagrees :record-hash h))))
                        hashes)
                  (some (fn [h]
                          (let [es (grouped h)
                                declared (get-in (first es) [:props :record-edges])]
                            (when (> (count es) declared)
                              (refused :record-has-more-edges-than-declared :record-hash h
                                       :declared declared :present (count es)))))
                        hashes)
                  (let [complete? (fn [h] (= (count (grouped h))
                                             (get-in (first (grouped h)) [:props :record-edges])))]
                    {:records
                     (mapv (fn [h]
                             (let [es (grouped h)
                                   props (:props (first es))]
                               {:target (:target props)
                                :job-id (:job-id props)
                                :kept (mapv (fn [{[pattern row-id] :endpoints p :props}]
                                              {:row-id row-id :pattern pattern
                                               :in-effect (:in-effect p) :predicted (:predicted p)})
                                            es)}))
                           (filter complete? hashes))
                     :incomplete
                     (vec (for [h (sort (remove complete? hashes))]
                            {:record-hash h
                             :declared (get-in (first (grouped h)) [:props :record-edges])
                             :present (count (grouped h))}))})))))))

(defn history-of-edges
  "pattern-belief/history of advance from the empty state over the records
  rebuilt from EDGES, with :trials, the count of trials the fold holds, and
  :record-hashes, the set of hashes of the records folded (for the click
  mark), and :incomplete, the records left out as not yet fully written (see
  edges->records). Any refusal, of the rebuild or of advance, is returned
  unchanged."
  [edges]
  (let [rebuilt (edges->records edges)]
    (if (refused? rebuilt)
      rebuilt
      (let [state (pattern-belief/advance pattern-belief/empty-state (:records rebuilt))
            left-out (set (map :record-hash (:incomplete rebuilt)))]
        (if (refused? state)
          state
          {:history (pattern-belief/history state)
           :trials (count (:trials state))
           :record-hashes (into #{} (comp (map #(get-in % [:props :record-hash]))
                                          (remove left-out))
                                edges)
           :incomplete (:incomplete rebuilt)})))))
