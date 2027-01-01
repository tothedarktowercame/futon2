(ns futon2.aif.wm.lifecycle-cost
  "LifecycleCostLearning. A table belongs to the machine. Only a whole
   measurement adds a cost observation. The first receipt of an id wins."
  (:require [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]))

(def kinds [:fit-row :type-hole :write-pattern :ask-split :split-by :attempt-fill :stop])
(def levels [:low :medium :high :over-budget])

(defn- kind? [kind]
  {:pre []}
  (contains? (set kinds) kind))

(defn cost-kind
  "LifecycleCostLearning.column. Forget row and pattern names."
  [action]
  {:pre []}
  (let [kind (if (vector? action) (first action) action)]
    (when (kind? kind)
      kind)))

(defn used-for-choice?
  "Only the hole comparison reads a cost column."
  [kind]
  {:pre []}
  (or (= :attempt-fill kind) (= :stop kind)))

(defn- level? [level]
  {:pre []}
  (contains? (set levels) level))

(defn- job-name? [job]
  {:pre []}
  (string? job))

(defn- jobs? [jobs]
  {:pre []}
  (and (vector? jobs) (every? job-name? jobs)))

(defn- mark? [mark]
  {:pre []}
  (and (vector? mark)
       (case (first mark)
         :whole (and (= 2 (count mark)) (level? (second mark)))
         :incomplete (and (= 3 (count mark)) (level? (second mark)) (jobs? (get mark 2)))
         :unknown (and (= 2 (count mark)) (jobs? (second mark)))
         false)))

(defn receipt-error
  "Return a named refusal for a malformed receipt, otherwise nil."
  [receipt]
  {:pre []}
  (when-not (and (map? receipt) (= 3 (count receipt)) (string? (:id receipt))
                 (kind? (:kind receipt))
                 (mark? (:mark receipt)))
    {:status :refused :reason :invalid-receipt}))

(defn receipt-level
  "Receipt.level. A lower bound is not a measured level."
  [receipt]
  {:pre []}
  (let [error (receipt-error receipt)]
    (if error
      error
      (when (= :whole (first (:mark receipt))) (second (:mark receipt))))))

(defn- positive-count? [n]
  {:pre []}
  (and (or (integer? n) (ratio? n)) (pos? n)))

(defn- column? [column]
  {:pre []}
  (and (map? column) (= (count levels) (count column))
       (positive-count? (:low column)) (positive-count? (:medium column))
       (positive-count? (:high column)) (positive-count? (:over-budget column))))

(defn- counts? [counts]
  {:pre []}
  (and (map? counts) (= (count kinds) (count counts))
       (column? (:fit-row counts)) (column? (:type-hole counts))
       (column? (:write-pattern counts)) (column? (:ask-split counts))
       (column? (:split-by counts)) (column? (:attempt-fill counts))
       (column? (:stop counts))))

(defn- natural? [n]
  {:pre []}
  (and (integer? n) (<= 0 n)))

(defn table-error
  "Return a named refusal for a malformed machine table, otherwise nil."
  [table]
  {:pre []}
  (when-not (and (map? table) (= 4 (count table)) (counts? (:counts table))
                 (set? (:seen table)) (every? job-name? (:seen table))
                 (natural? (:unknown table)) (natural? (:partial table)))
    {:status :refused :reason :invalid-cost-table}))

(defn- seed-cell [level]
  {:pre [(level? level)]}
  (let [strength (:start-strength settings/settings)
        floor (:start-floor settings/settings)
        low (get (:cost step/provisional) level)]
    (/ (*' strength (+' (*' strength low) floor))
       (+' strength (*' (count levels) floor)))))

(defn initial-costs
  "LifecycleCostLearning.initial. Floor and rescale the low point to
   the provisional strength in each of the seven columns."
  []
  {:pre []}
  (let [column {:low (seed-cell :low) :medium (seed-cell :medium)
                :high (seed-cell :high) :over-budget (seed-cell :over-budget)}]
    {:counts {:fit-row column :type-hole column :write-pattern column
              :ask-split column :split-by column :attempt-fill column :stop column}
     :seen #{} :unknown 0 :partial 0}))

(defn cost-forecast
  "LifecycleCostLearning.forecast. Normalize one column of counts."
  [counts kind]
  {:pre []}
  (let [column (get counts kind)]
    (if (and (counts? counts) (column? column))
      (let [total (+' (:low column) (:medium column) (:high column) (:over-budget column))]
        {:low (/ (:low column) total) :medium (/ (:medium column) total)
         :high (/ (:high column) total) :over-budget (/ (:over-budget column) total)})
      {:status :refused :reason :invalid-cost-counts})))

(defn- add-reading [table receipt]
  {:pre [(map? table) (map? receipt)]}
  (let [id (:id receipt)
        kind (:kind receipt)
        level (receipt-level receipt)
        counts (:counts table)
        column (get counts kind)
        marked (assoc table :seen (conj (:seen table) id))]
    (cond
      (contains? (:seen table) id) table
      (= :unknown (first (:mark receipt))) (assoc marked :unknown (inc' (:unknown table)))
      (= :incomplete (first (:mark receipt))) (assoc marked :partial (inc' (:partial table)))
      :else (assoc marked :counts (assoc counts kind (assoc column level (inc' (get column level))))))))

(defn update-costs
  "LifecycleCostLearning.update. Even an unmeasured first receipt
   consumes its id. Missing job names have no effect on the table."
  [table receipt]
  {:pre []}
  (or (table-error table) (receipt-error receipt) (add-reading table receipt)))

(defn carry-costs
  "LifecycleCostLearning.carry. Apply receipts in order, stopping at
   the first malformed one."
  [table receipts]
  {:pre []}
  (let [error (table-error table)]
    (cond
      error error
      (not (or (vector? receipts) (list? receipts))) {:status :refused :reason :invalid-receipts}
      :else
      (let [items (vec receipts)
            i 0]
        ^{:decreases (-' (count items) i)}
        (loop [i i current table]
          (if (or (= i (count items)) (= :refused (:status current)))
            current
            (recur (inc' i) (update-costs current (get items i)))))))))

(defn persisted
  "WholeClick.persisted. Machine counts belong to the cost table, not a save."
  [saved]
  {:pre [(map? saved)]}
  (dissoc saved :current))
