(ns futon2.aif.pattern-trial-write
  "Write one pattern-trial record's edges to futon1b (item 7 step 3b;
  OPTIONS-wm, \"asking the test after a want click\" point 3, and \"a
  pattern-trial record that is in the store only in part\").

  One record is one request to POST /api/alpha/hyperedges/batch. That route is
  not all-or-nothing: an item without a valid time is written alone, in its
  own transaction (futon1b_server.clj write-hyperedges-batch!), and the reply
  is HTTP 200 with one result per item. So a record can be written in part.
  Nothing here retries or deletes: the reader leaves a record with fewer edges
  than its :record-edges out of the fold until it is complete, and the ids are
  derived, so the same record can be written again.

  Every outcome is returned; nothing throws."
  (:require [babashka.http-client :as http]
            [cheshire.core :as json]
            [clojure.edn :as edn]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.pattern-trial-edges :as trial-edges]
            [futon2.aif.substrate :as substrate]))

(def batch-max
  "futon1b's hyperedge-batch-max (futon1b_server.clj): a larger batch is
   refused whole."
  500)

(defn- refused [reason & {:as detail}]
  (merge {:status :refused :reason reason} detail))

(defn- refused? [x] (and (map? x) (= :refused (:status x))))

(defn- timeout-exception?
  "Copy of operator-focus's private predicate (same causes), as
   pattern-trial-read has."
  [e]
  (loop [e e]
    (cond (nil? e) false
          (or (instance? java.net.http.HttpTimeoutException e)
              (instance? java.net.SocketTimeoutException e)) true
          :else (recur (.getCause ^Throwable e)))))

(defn edge->payload
  "An edge as the JSON item futon1b's hyperedge write takes: the derived id,
   the type, the endpoints [pattern row-id] and the six props. No valid time."
  [{:keys [id type endpoints props]}]
  {"hx/id" id
   "hx/type" type
   "hx/endpoints" endpoints
   "hx/props" (into {} (map (fn [k] [(name k) (get props k)])) trial-edges/prop-keys)})

(defn- parse-edn [body]
  (try (edn/read-string body) (catch Exception _ nil)))

(defn- classify
  "The batch reply against the ids sent, in order."
  [ids response]
  (let [status (:status response)
        body (:body response)
        parsed (when (string? body) (parse-edn body))
        results (when (map? parsed) (:results parsed))]
    (cond
      (not= 200 status)
      (cond-> (refused :trial-write-refused :http-status status)
        (map? parsed) (assoc :error parsed))

      (not (and (sequential? results) (every? map? results)))
      (refused :trial-write-unconfirmed :edges (count ids))

      (not= (count ids) (count results))
      (refused :trial-write-unconfirmed :edges (count ids) :results (count results))

      ;; results are one per item, in order; an ok result names its id
      (some (fn [[id r]] (and (true? (:ok r)) (not= id (:hx/id r)))) (map vector ids results))
      (refused :trial-write-unconfirmed :edges (count ids) :id-mismatch true)

      (not-every? #(true? (:ok %)) results)
      (let [pairs (map vector ids results)]
        (refused :trial-write-partial
                 :written (vec (for [[id r] pairs :when (true? (:ok r))] id))
                 :failed (vec (for [[id r] pairs :when (not (true? (:ok r)))]
                                {:id id :error (:error r)}))))

      :else {:response-sha256 (identity/sha256 body)})))

(defn write-record-edges!
  "Write RECORD's edges (pattern-trial-edges/record->edges) in one batch.
  Opts: :http-post (fn [url req], default babashka http/post), :base-url
  (default the configured futon1b URL), :penholder (\"api\", as the existing
  clock writer sends), :timeout-ms (30000).

  Returns {:status :ok :edges 0 :posted? false} for a record with no edge,
  {:status :ok :edges n :posted? true :record-hash :edge-ids :response-sha256}
  when every item is confirmed, or a refusal: record->edges' own, unchanged
  (nothing posted); :record-too-large-for-one-batch (nothing posted; not
  split); :trial-write-refused (non-200, with :http-status and the parsed
  body as :error when it parses to a map, as futon1b's error bodies do); :trial-write-timeout; :trial-write-failed
  (:message); :trial-write-unconfirmed (no parseable :results, a result count
  other than the edges sent, or an ok result naming another id);
  :trial-write-partial (:written ids and :failed [{:id :error}])."
  [record {:keys [http-post base-url penholder timeout-ms]
           :or {penholder "api" timeout-ms 30000}}]
  (let [edges (trial-edges/record->edges record)]
    (cond
      (refused? edges) edges

      (empty? edges) {:status :ok :edges 0 :posted? false}

      (< batch-max (count edges))
      (refused :record-too-large-for-one-batch :edges (count edges) :max batch-max)

      :else
      (let [ids (mapv :id edges)
            url (str (or base-url (substrate/configured-url)) "/api/alpha/hyperedges/batch")
            request {:headers {"Content-Type" "application/json"
                               "X-Penholder" penholder}
                     :body (json/generate-string {"hyperedges" (mapv edge->payload edges)})
                     :timeout timeout-ms
                     :throw false}
            response (try ((or http-post http/post) url request)
                          (catch Exception e {::exception e}))
            e (::exception response)]
        (cond
          (and e (timeout-exception? e)) (refused :trial-write-timeout :edges (count ids))
          e (refused :trial-write-failed :message (.getMessage ^Throwable e))
          :else
          (let [got (classify ids response)]
            (if (refused? got)
              got
              {:status :ok :edges (count ids) :posted? true
               :record-hash (get-in (first edges) [:props :record-hash])
               :edge-ids ids
               :response-sha256 (:response-sha256 got)})))))))
