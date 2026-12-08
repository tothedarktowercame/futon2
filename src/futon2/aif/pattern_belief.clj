(ns futon2.aif.pattern-belief
  "Pure carried test trials for pattern subjects."
  (:require [futon2.aif.action-identity :as identity]
            [futon2.aif.want-cascade-testing :as testing]))

(def empty-state
  {:schema :wm/pattern-belief-v1 :trials {} :consumed #{}})

(defn- record-id [record]
  (identity/sha256 (identity/printed false (identity/canonical record))))

(defn- job-ms [record]
  (some->> (:job-id record)
           (re-matches #"invoke-(\d+)-.+") second parse-long))

(defn- observed-entry? [entry]
  (and (contains? entry :in-effect) (contains? entry :predicted)))

(defn- row-name
  "What names the row of a kept entry: its string :row-id (item 21), or, for an
   old-form entry kept before rows had row-ids, its integer :row. Old-form
   entries stay counted (OPTIONS-wm, \"old test records after rows are named by
   row-id\"); an old line cannot be turned into a row-id, so the same row seen
   in both forms is two trials. nil when the entry has neither."
  [entry]
  (cond
    (string? (:row-id entry)) (:row-id entry)
    (and (not (contains? entry :row-id)) (integer? (:row entry))) (:row entry)))

(defn- add-record [state record]
  (let [id (record-id record)
        ms (job-ms record)
        target (:target record)
        trials (reduce
                (fn [current entry]
                  (if-not (observed-entry? entry)
                    current
                    (let [key [target (row-name entry) (:pattern entry)]
                          outcome (some-> (testing/outcome-of entry) keyword)
                          prior (get current key)]
                      (if (or (nil? prior) (> ms (:job-ms prior)))
                        (assoc current key {:outcome outcome :job-ms ms})
                        current))))
                (:trials state) (:kept record))]
    (assoc state :trials trials :consumed (conj (:consumed state) id))))

(defn advance
  "Consume unseen checked test RECORDS, retaining the newest job per trial.

  An unseen record without a parseable invoke epoch refuses the whole update.
  So does an unseen record with an observed entry that names no row: keyed
  under nil, every row of one pattern would count as a single trial."
  [state records]
  (let [unseen (remove #(contains? (:consumed state) (record-id %)) records)]
    (cond
      (some #(nil? (job-ms %)) unseen)
      {:status :refused :reason :record-without-job-time}
      (some #(and (observed-entry? %) (nil? (row-name %))) (mapcat :kept unseen))
      {:status :refused :reason :entry-without-row-name}
      :else (reduce add-record state unseen))))

(defn history
  "Derive stood/refuted counts in want-cascade-testing/test-history shape."
  [state]
  (reduce
   (fn [counts [[_ _ pattern] {:keys [outcome]}]]
     (if (contains? #{:stood :refuted} outcome)
       (update counts pattern
               #(update (merge {:stood 0 :refuted 0} %) outcome inc))
       counts))
   {} (:trials state)))

(defn carry
  "Admit a previous tick's pattern belief without treating malformed data as absence."
  [previous]
  (cond
    (nil? previous) empty-state
    (and (map? previous) (= (:schema empty-state) (:schema previous))) previous
    :else {:status :refused :reason :malformed-pattern-belief}))
