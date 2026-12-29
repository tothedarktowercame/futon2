(ns futon2.aif.wm.lifecycle-hole-observation
  "Check a supplied HoleObservation against a dispatch and project its cell.
  The caller supplies the original handed habit on the dispatch record."
  (:require [clojure.string :as str]
            [futon2.aif.wm.lifecycle-hole-candidates :as candidates]
            [futon2.aif.wm.lifecycle-hole-dispatch :as dispatch]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]))

(defn cost-class
  "Classify the measured author, judge and instrument totals using K4's
  inclusive ceilings. Missing or invalid measurements have no class."
  [tokens]
  (when (and (map? tokens)
             (= #{:author :judge :instrument} (set (keys tokens)))
             (every? #(and (integer? %) (not (neg? %))) (vals tokens)))
    (let [{:keys [low medium high]} (:cost-thresholds provisional/settings)
          total (+' (:author tokens) (:judge tokens) (:instrument tokens))]
      (cond
        (<= total low) :low
        (<= total medium) :medium
        (<= total high) :high
        :else :over-budget))))

(defn cell-index
  "Index a verdict/cost pair in K4 order, including the no-verdict cells."
  [cell]
  (first (keep-indexed (fn [i candidate] (when (= cell candidate) i))
                       (:observations provisional/settings))))

(defn- named? [x]
  (and (string? x) (not (str/blank? x))))

(defn- valid-dispatch? [table pin record]
  (and (= :ok (:status table))
       (ifn? (:owner pin))
       (map? (:handed record))
       (try
         (dispatch/dispatch-ok? table pin (:handed record) record)
         (catch clojure.lang.ExceptionInfo _ false))))

(defn- instrument-error [instrument]
  (let [{:keys [modality revision code-hash reliability]} instrument]
    (cond
      (not (map? instrument)) :invalid-instrument
      (not (named? modality)) :invalid-modality
      (not (named? revision)) :invalid-instrument-revision
      (not (named? code-hash)) :invalid-code-hash
      (not (and (or (integer? reliability) (ratio? reliability))
                (< 1/2 reliability) (<= reliability 1))) :invalid-reliability)))

(defn- observation-error [table pin record observation cost]
  (let [{:keys [hole-id author judge evidence instrument value artifact-revision]} observation
        instrument-problem (instrument-error instrument)]
    (cond
      (not (map? observation)) :invalid-observation
      (contains? observation :cost) :supplied-cost
      (nil? cost) :invalid-tokens
      (nil? (:handed record)) :no-handed-habit
      (not (valid-dispatch? table pin record)) :invalid-dispatch
      (empty? (:unit record)) :return-has-no-observation
      (not= hole-id (:id (candidates/target table pin (first (:unit record))))) :wrong-hole
      (and (some? author) (= author judge)) :self-judgment
      (not= author (:worker record)) :wrong-author
      (not= judge (:judge record)) :wrong-judge
      (not (and (map? evidence)
                (#{:independent-replay :external-judgment} (:tag evidence))
                (named? (:receipt evidence)))) :invalid-evidence
      instrument-problem instrument-problem
      (not (#{:passing-witness :recorded-mismatch} value)) :invalid-value
      (nil? (cell-index [value cost])) :invalid-cost
      (not (named? artifact-revision)) :invalid-artifact-revision)))

(defn read-observation
  "Read a returned observation under a K5 dispatch extended with :handed.
  Derive the cost from measured tokens and keep the raw totals. The empty
  unit has no observation, even though K4 includes no-verdict cells in
  the model's support. Successful reads retain
  the source in metadata so a later step can check the same table and pin."
  [table pin record observation]
  (let [tokens (:tokens observation)
        cost (cost-class tokens)]
    (if-let [reason (observation-error table pin record observation cost)]
      {:status :refused :reason reason}
      (let [cell [(:value observation) cost]]
        (with-meta
          {:status :ok :observation observation :tokens tokens :cell cell :index (cell-index cell)}
          {::source {:table table :pin pin :dispatch record}})))))
