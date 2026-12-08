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

(defn- reader-chosen-entry?
  "An entry that claims stood or refuted but lacks the two observations the
   outcome is derived from (want-cascade-testing/outcome-of). This is the form
   kept before the reader reported in-effect and predicted separately, when the
   reader chose the outcome itself (see outcome-of's docstring). Its :outcome
   is never read by this fold, so skipping it would drop a claimed result in
   silence."
  [entry]
  (and (contains? #{"stood" "refuted"} (:outcome entry))
       (not (observed-entry? entry))))

(defn advance
  "Consume unseen checked test RECORDS, retaining the newest job per trial.

  An unseen record without a parseable invoke epoch refuses the whole update.
  So does an unseen record with an observed entry that names no row: keyed
  under nil, every row of one pattern would count as a single trial. So does
  an unseen record with a reader-chosen entry (an :outcome of stood or
  refuted without :in-effect and :predicted): its outcome is the reader's
  choice, not one derived from the observations, and the fold counts only
  derived outcomes. An entry with neither an outcome claim nor the
  observations is skipped."
  [state records]
  (let [unseen (remove #(contains? (:consumed state) (record-id %)) records)]
    (cond
      (some #(nil? (job-ms %)) unseen)
      {:status :refused :reason :record-without-job-time}
      (some #(and (observed-entry? %) (nil? (row-name %))) (mapcat :kept unseen))
      {:status :refused :reason :entry-without-row-name}
      (some reader-chosen-entry? (mapcat :kept unseen))
      {:status :refused :reason :entry-outcome-without-observation}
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
