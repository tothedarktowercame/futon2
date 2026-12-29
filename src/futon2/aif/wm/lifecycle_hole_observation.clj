(ns futon2.aif.wm.lifecycle-hole-observation
  "Check a supplied observation, no-verdict receipt or plan return against a dispatch.
  The caller supplies the original handed habit on the dispatch record."
  (:require [clojure.string :as str]
            [futon2.aif.wm.lifecycle-hole-candidates :as candidates]
            [futon2.aif.wm.lifecycle-hole-dispatch :as dispatch]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]))

(defn- classify-total [total]
  (let [{:keys [low medium high]} (:cost-thresholds provisional/settings)]
    (cond
      (<= total low) :low
      (<= total medium) :medium
      (<= total high) :high
      :else :over-budget)))

(defn cost-class
  "Classify the measured author, judge and instrument totals using K4's
  inclusive ceilings. Missing or invalid measurements have no class."
  [tokens]
  (when (and (map? tokens)
             (= #{:author :judge :instrument} (set (keys tokens)))
             (every? #(and (integer? %) (not (neg? %))) (vals tokens)))
    (classify-total (+' (:author tokens) (:judge tokens) (:instrument tokens)))))

(defn- return-cost [tokens]
  (if (and (map? tokens) (= #{:total} (set (keys tokens))))
    (let [total (:total tokens)]
      (when (and (integer? total) (not (neg? total)))
        (classify-total total)))
    (cost-class tokens)))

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

(defn- receipt-error [receipt cost kind]
  (cond
    (contains? receipt :cost) :supplied-cost
    (and (= kind :return) (seq (dissoc receipt :tokens))) :return-has-verdict-fields
    (and (= kind :no-verdict) (some #(contains? receipt %) [:value :evidence :instrument]))
    :no-verdict-has-verdict-fields
    (nil? cost) :invalid-tokens
    :else (provisional/cost-mass-error (:cost-mass provisional/settings))))

(defn- observation-error [table pin record observation cost]
  (let [{:keys [hole-id author judge evidence instrument value artifact-revision]} observation
        problem (when (map? observation) (receipt-error observation cost :observation))
        instrument-problem (instrument-error instrument)]
    (cond
      (not (map? observation)) :invalid-observation
      problem problem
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

(defn- checked-cell [table pin record field receipt cell]
  (with-meta
    {:status :ok field receipt :tokens (:tokens receipt) :cell cell :index (cell-index cell)}
    {::source {:table table :pin pin :dispatch record}}))

(defn read-observation
  "Read a returned observation under a K5 dispatch extended with :handed.
  Derive the cost from measured tokens and keep the raw totals. The empty
  unit has no judged observation. Successful reads retain the source in
  metadata so a later step can check the same table and pin."
  [table pin record observation]
  (let [tokens (:tokens observation)
        cost (cost-class tokens)]
    (if-let [reason (observation-error table pin record observation cost)]
      {:status :refused :reason reason}
      (checked-cell table pin record :observation observation [(:value observation) cost]))))

(defn read-return
  "Read the empty unit's own measured tokens. A return has no hole, worker,
  judgment or instrument. Accept a measured total from a Return line or
  the three in-memory totals. Zero measured tokens is a low-cost receipt."
  [table pin record receipt]
  (let [cost (return-cost (:tokens receipt))
        problem (when (map? receipt) (receipt-error receipt cost :return))
        reason (cond
                 (nil? (:handed record)) :no-handed-habit
                 (and (set? (:unit record)) (seq (:unit record))) :not-a-return
                 (not (valid-dispatch? table pin record)) :invalid-dispatch
                 (not (map? receipt)) :invalid-tokens
                 problem problem
                 (nil? (cell-index [nil cost])) :invalid-cost)]
    (if reason
      {:status :refused :reason reason}
      (checked-cell table pin record :receipt receipt [nil cost]))))

(defn- job-error [job-id state]
  ;; futon3c.transport.http public job states. Accepted is the queued event.
  (cond
    (not (named? job-id)) :invalid-job-id
    (#{"failed" "error" "timeout" "cancelled"} state) nil
    (#{"done" "succeeded" "deduped"} state) :not-a-no-verdict
    (#{"queued" "accepted" "activating" "running" "overrun" "delivered" "delivering"} state)
    :job-not-final
    :else :unknown-job-state))

(defn read-no-verdict
  "Check the supplied public job id and state for a dispatched attempt.
  A final failure supplies a cost cell and a hole, with no judged observation."
  [table pin record receipt]
  (let [{:keys [hole-id author judge job-id state tokens]} receipt
        cost (cost-class tokens)
        problem (when (map? receipt) (receipt-error receipt cost :no-verdict))
        reason (cond
                 (nil? (:handed record)) :no-handed-habit
                 (not (valid-dispatch? table pin record)) :invalid-dispatch
                 (empty? (:unit record)) :not-an-attempt
                 (not (map? receipt)) :invalid-tokens
                 problem problem
                 (not= hole-id (:id (candidates/target table pin (first (:unit record))))) :wrong-hole
                 (not= author (:worker record)) :wrong-author
                 (not= judge (:judge record)) :wrong-judge
                 (nil? (cell-index [nil cost])) :invalid-cost
                 :else (job-error job-id state))]
    (if reason
      {:status :refused :reason reason}
      (assoc (checked-cell table pin record :receipt receipt [nil cost]) :hole-id hole-id))))

(defn checked?
  "Re-read the original input under its source and compare the entire cell."
  [checked]
  (let [{:keys [table pin dispatch] :as source} (::source (meta checked))]
    (and (= :ok (:status checked))
         source
         (= checked (cond
                      (contains? checked :observation)
                      (read-observation table pin dispatch (:observation checked))
                      (= #{} (:unit dispatch))
                      (read-return table pin dispatch (:receipt checked))
                      :else (read-no-verdict table pin dispatch (:receipt checked)))))))
