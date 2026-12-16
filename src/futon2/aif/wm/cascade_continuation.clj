(ns futon2.aif.wm.cascade-continuation
  "Digest-bound continuation from :cascade-ready through verified frontier
  effects to the existing close port.  This function never selects and never
  spends a click; every effect must be supplied by a registered capability
  executor and survive journal validation before close is callable."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [clojure.java.io :as io]
            [futon2.aif.interpretation-evidence :as evidence]
            [futon2.aif.wm.action-construction :as action-construction]
            [futon2.aif.wm.cascade-capability-dispatch :as dispatch]
            [futon2.aif.wm.executable-cascade :as cascade]
            [futon2.aif.wm.execution-journal :as journal])
  (:import [java.time Instant]))

(def schema :wm/cascade-continuation-v1)
(def close-schema :wm/cascade-continuation-close-v1)
(def failure-schema :wm/cascade-continuation-failure-v1)

(defn- hex64? [x]
  (and (string? x) (re-matches #"[0-9a-f]{64}" x)))

(defn- revision-valid? [grounding]
  ;; JSON keys have already been keywordised. Revision/repo are strings, not
  ;; enum keywords; absence remains valid for content-addressed effects.
  (or (not (contains? grounding :revision))
      (and (string? (:revision grounding))
           (re-matches #"[0-9a-f]{40}" (:revision grounding))
           (string? (:repo grounding))
           (not (str/blank? (:repo grounding))))))

(defn- fail [kind data]
  {:status :error :kind kind :repair data})

(defn effect-request
  ([cascade-digest node author reviewer]
  (let [body {:cascade-digest cascade-digest
              :occurrence-id (:occurrence-id node)
              :pattern (or (:pattern node) (get-in node [:structural-node :pattern]))
              :clause (:clause node)
              :author author :reviewer reviewer}]
    (assoc body :schema :wm/cascade-effect-request-v1
           :request-id (evidence/value-digest body))))
  ([cascade-digest node author reviewer target]
   (let [body (-> (effect-request cascade-digest node author reviewer)
                  (dissoc :schema :request-id)
                  (assoc :target (if (and (string? target) (not (str/blank? target)))
                                   target
                                   {:status :absent :reason :selected-target-unavailable})))]
     (assoc body :schema :wm/cascade-effect-request-v1
                 :request-id (evidence/value-digest body)))))

(defn reviewed-build-review-close-executor
  "Create the production :wm/pattern-apply executor. AUTHOR-CONTACT performs
  the occurrence work; REVIEWER-CONTACT independently checks its grounded
  artifacts. Only an exact, distinct-reviewer acceptance becomes a sealed
  verified-effect receipt."
  [{:keys [author reviewer author-contact reviewer-contact target]}]
  (fn [{:keys [cascade-digest node]}]
    (let [request (effect-request cascade-digest node author reviewer target)
          answer (author-contact request)
          reviewed (reviewer-contact {:request request :author-answer answer})
          effect (:effect reviewed)]
      (if (and (not= author reviewer)
               (= (:request-id request) (:request-id reviewed))
               (= cascade-digest (:cascade-digest reviewed))
               (= (:occurrence-id node) (:occurrence-id reviewed))
               (= author (:by reviewed))
               (= reviewer (:accepted-by reviewed))
               (contains? #{:verified "verified"} (:status effect))
               (map? (:grounding effect))
               (revision-valid? (:grounding effect))
               (hex64? (:digest (:grounding effect))))
        (dispatch/seal-receipt
         {:schema dispatch/receipt-schema
          :cascade-digest cascade-digest
          :occurrence-id (:occurrence-id node)
          :operation (get-in node [:clause :operation])
          :capability (get-in node [:clause :capability])
          :evidence-kind :verified-effect
          :effect effect})
        {:status :error :kind :reviewed-effect-invalid
         :request request :author-answer answer :review-answer reviewed}))))

(defn- load-compiled [root digest]
  (let [path (io/file root (str digest ".edn"))]
    (when (.isFile path) (cascade/load-record path))))

(defn production-close-adapter
  "Return an append-only close port. The durable close record is bound to the
  source run/attempt and the complete certified continuation packet. It closes
  this cascade execution only; callers must not reinterpret it as a spent or
  carried click."
  [{:keys [root source-run-id source-attempt-id]}]
  (fn [packet]
    (let [record {:schema close-schema
                  :source-run-id source-run-id
                  :source-attempt-id source-attempt-id
                  :selected-cascade-digest (:selected-cascade-digest packet)
                  :cascade-digest (:cascade-digest packet)
                  :frontier (:frontier packet)
                  :available-frontier (:available-frontier packet)
                  :selected-action-unit (get-in packet [:action-decision
                                                        :selected-unit])
                  :action-decision-digest (get-in packet [:action-decision
                                                          :decision-digest])
                  :effect-receipt-digests (mapv :digest
                                                (:effect-receipts packet))
                  :effect-receipts (:effect-receipts packet)
                  :journal-certificate (:journal-certificate packet)}
          digest (evidence/value-digest record)
          sealed (assoc record :digest digest)
          file (io/file root (str digest ".edn"))]
      (io/make-parents file)
      (if (.exists file)
        (when-not (= sealed (edn/read-string (slurp file)))
          (throw (ex-info "cascade continuation close collision"
                          {:kind :continuation-close-collision
                           :path (.getPath file)})))
        (spit file (pr-str sealed)))
      {:status :closed
       :cascade-digest (:cascade-digest packet)
       :close-receipt {:evidence-kind :verified-effect
                       :digest digest
                       :path (.getPath file)
                       :source-run-id source-run-id
                       :source-attempt-id source-attempt-id}})))

(defn production-failure-adapter
  "Return an append-only failure port. It records a failed certified-frontier
  dispatch without relabelling that failure as a close or a spent click."
  [{:keys [root source-run-id source-attempt-id]}]
  (fn [packet]
    (let [record {:schema failure-schema
                  :source-run-id source-run-id
                  :source-attempt-id source-attempt-id
                  :selected-cascade-digest (:selected-cascade-digest packet)
                  :cascade-digest (:cascade-digest packet)
                  :frontier (:frontier packet)
                  :available-frontier (:available-frontier packet)
                  :action-decision-digest (:action-decision-digest packet)
                  :failed-occurrence-id (:failed-occurrence-id packet)
                  :failed-pattern (:failed-pattern packet)
                  :kind (:kind packet)
                  :failure (:failure packet)
                  :completed-receipts (:completed-receipts packet)
                  :completed-receipt-digests
                  (mapv :digest (:completed-receipts packet))}
          digest (evidence/value-digest record)
          sealed (assoc record :digest digest)
          file (io/file root (str digest ".edn"))]
      (io/make-parents file)
      (if (.exists file)
        (when-not (= sealed (edn/read-string (slurp file)))
          (throw (ex-info "cascade continuation failure collision"
                          {:kind :continuation-failure-collision
                           :path (.getPath file)})))
        (spit file (pr-str sealed)))
      {:status :recorded
       :failure-receipt {:digest digest
                         :path (.getPath file)
                         :source-run-id source-run-id
                         :source-attempt-id source-attempt-id}})))

(defn- verified-failure-record? [result]
  (and (= :recorded (:status result))
       (hex64? (get-in result [:failure-receipt :digest]))))

(defn- record-failure [failure-fn packet]
  (try
    (let [result (failure-fn packet)]
      (if (verified-failure-record? result)
        result
        {:status :error :kind :failure-record-unverified
         :failure-record-result result}))
    (catch Throwable t
      {:status :error :kind :failure-record-unverified
       :message (.getMessage t)})))

(defn- bound-action-members [decision selected compiled frontier]
  (try
    {:status :ok
     :members (action-construction/require-bound-decision!
               decision selected compiled frontier)}
    (catch clojure.lang.ExceptionInfo e
      {:status :error
       :kind :continuation-action-decision-invalid
       :repair (ex-data e)})))

(defn continue-certified-cascade!
  "Consume one certified :cascade-ready carrier.

  ACTION-DECISION is the already-scored third-layer result. EXECUTORS maps a
  capability to an executor returning a sealed verified effect receipt.
  CLOSE-FN is called only after every member of the one selected action unit
  has such a receipt and the append-only execution journal certifies. The
  complete enabled frontier remains recorded as construction context. Missing
  ports and malformed evidence are typed errors, never abstentions."
  [{:keys [ready action-decision executable-cascade-root execution-journal-root executors
           close-fn failure-fn instant-fn]
    :or {instant-fn #(Instant/now)}}]
  (let [selected (:cascade-digest ready)
        compiled (:compiled-digest ready)
        routed (get-in ready [:capability-routing :steps])]
    (cond
      (not= :cascade-ready (:status ready))
      (fail :continuation-not-ready {:status (:status ready)})
      (not (and (hex64? selected) (hex64? compiled)))
      (fail :continuation-digest-invalid
            {:selected selected :compiled compiled})
      (not (sequential? routed))
      (fail :continuation-routing-absent {})
      (not (map? executors))
      (fail :continuation-executors-absent {})
      (not (ifn? close-fn))
      (fail :continuation-close-port-absent {})
      :else
      (let [record (load-compiled executable-cascade-root compiled)]
        (cond
          (nil? record)
          (fail :continuation-cascade-absent {:digest compiled})
          (not= compiled (:digest record))
          (fail :continuation-cascade-digest-mismatch
                {:expected compiled :found (:digest record)})
          :else
          (let [validation (cascade/validate-cascade record)
                frontier (:frontier record)
                available (mapv :occurrence-id frontier)
                offered (mapv :occurrence-id routed)]
            (cond
              (not (cascade/certified? validation))
              (fail :continuation-cascade-not-certified
                    {:validation validation})
              (not= available offered)
              (fail :continuation-routing-mismatch
                    {:expected available :offered offered})
              :else
              (let [binding (bound-action-members action-decision selected compiled available)]
                (if (= :error (:status binding))
                  binding
                  (let [expected (:members binding)
                        expected-set (set expected)
                        selected-nodes (filterv #(contains? expected-set
                                                            (:occurrence-id %))
                                                frontier)
                        journal-store (io/file execution-journal-root compiled)]
              (loop [nodes selected-nodes receipts [] appends [] n 0]
                (if-let [node (first nodes)]
                  (let [effect (dispatch/dispatch-node executors compiled node)]
                    (if-not (= :enacted (:status effect))
                      (let [kind (or (:kind effect)
                                     :continuation-effect-failed)
                            result (assoc effect :status :error
                                          :kind kind
                                          :completed receipts)]
                        (cond-> result
                          failure-fn
                          (assoc :failure-record
                                 (record-failure
                                  failure-fn
                                  {:selected-cascade-digest selected
                                   :cascade-digest compiled
                                   :frontier expected
                                   :available-frontier available
                                   :action-decision-digest
                                   (:decision-digest action-decision)
                                   :failed-occurrence-id (:occurrence-id node)
                                   :failed-pattern (or (:pattern node)
                                                       (get-in node [:structural-node :pattern]))
                                   :kind kind
                                   :failure effect
                                   :completed-receipts receipts}))))
                      (let [receipt (:receipt effect)
                            now (instant-fn)
                            entry (journal/entry
                                   {:journal-id compiled
                                    :node-or-group (:occurrence-id node)
                                    :phase :enacted
                                    :evidence
                                    {:kind :verified-effect
                                     :digest (:digest receipt)}
                                    :valid-time (str now)
                                    :recorded-time
                                    (str (.plusNanos ^Instant now (inc n)))})]
                        (if (:refusal entry)
                          (fail :continuation-journal-entry-invalid
                                (:refusal entry))
                          (recur (next nodes)
                                 (conj receipts receipt)
                                 (conj appends
                                       (journal/append!
                                        journal-store entry))
                                 (inc n))))))
                  (let [entries (journal/load-journal journal-store)
                        idx (journal/cascade-index record)
                        certificate (journal/validate-journal entries idx)
                        replay (when (journal/certified? certificate)
                                 (journal/replay entries))]
                    (cond
                      (not (journal/certified? certificate))
                      (fail :continuation-journal-invalid
                            {:validation certificate})
                      (not (every? (:enacted replay) expected))
                      (fail :continuation-frontier-not-enacted
                            {:expected expected
                             :enacted (vec (:enacted replay))})
                      :else
                      (let [closed (close-fn
                                    {:schema schema
                                     :selected-cascade-digest selected
                                     :cascade-digest compiled
                                     :frontier expected
                                     :available-frontier available
                                     :action-decision action-decision
                                     :effect-receipts receipts
                                     :journal-certificate certificate
                                     :journal-replay replay})]
                        (if (and (= :closed (:status closed))
                                 (= compiled (:cascade-digest closed))
                                 (= :verified-effect
                                    (get-in closed [:close-receipt
                                                    :evidence-kind]))
                                 (hex64? (get-in closed [:close-receipt
                                                        :digest])))
                          {:status :closed
                           :schema schema
                           :selected-cascade-digest selected
                           :cascade-digest compiled
                           :selected-action-unit (:selected-unit action-decision)
                           :enacted-members expected
                           :effect-receipts receipts
                           :journal-append appends
                           :journal-certificate certificate
                           :close-result closed
                           :selection-ran false
                           :clicks-spent 0}
                          (fail :continuation-close-unverified
                                {:close-result closed})))))))))))))))))
