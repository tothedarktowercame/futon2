(ns futon2.aif.kinds.operation
  "Measured byte/latency gates and compact inspectable output for advisory
  operation.  Measurements are evidence, not forecasts."
  (:require [futon2.aif.action-identity :as identity]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(defn byte-count [value]
  (alength (.getBytes (pr-str value) java.nio.charset.StandardCharsets/UTF_8)))

(defn timed
  "Run thunk F and return its measured monotonic elapsed time."
  [label f]
  (let [started (System/nanoTime)
        value (f)
        done (System/nanoTime)]
    {:label label :value value :elapsed-ns (- done started)}))

(defn assess
  [{:keys [record evidence-refs measurement max-record-bytes max-latency-ms]}]
  (let [bytes (byte-count record)
        elapsed-ms (/ (double (:elapsed-ns measurement)) 1000000.0)
        clauses {:references-only
                 (and (map? evidence-refs) (seq evidence-refs)
                      (every? (fn [[_ r]]
                                (and (= #{:path :sha256} (set (keys r)))
                                     (string? (:path r)) (string? (:sha256 r)))) evidence-refs))
                 :record-byte-budget (and (integer? max-record-bytes)
                                          (<= bytes max-record-bytes))
                 :latency-budget (and (number? max-latency-ms)
                                      (<= elapsed-ms max-latency-ms))}]
    {:valid? (every? true? (vals clauses)) :clauses clauses
     :measurement {:record-bytes bytes :elapsed-ms elapsed-ms
                   :max-record-bytes max-record-bytes :max-latency-ms max-latency-ms}
     :receipt {:schema/id :wm/operation-budget-v1
               :record-digest (identity/digest record)
               :reference-digest (identity/digest evidence-refs)
               :record-bytes bytes :elapsed-ns (:elapsed-ns measurement)}}))

(defn inspection-summary
  [{:keys [run-id status selected-action record-ref incident-ref residuals]}]
  (if (and (string? run-id) (keyword? status) (map? record-ref)
           (vector? residuals))
    {:status :ready
     :summary {:schema/id :wm/inspection-summary-v1 :run/id run-id
               :run-status status :selected-action selected-action
               :record-ref record-ref :incident-ref incident-ref
               :residuals residuals}}
    {:status :refused :reason :inspection/incomplete}))
