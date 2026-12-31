(ns futon2.aif.wm.store-graph
  "Read the complete cascade graph, checking each type against the store census."
  (:require [clojure.edn :as edn]
            [clojure.string :as str])
  (:import (java.net URI)
           (java.net.http HttpClient HttpRequest HttpRequest$BodyPublishers
                          HttpResponse$BodyHandlers)
           (java.time Duration)))

(defn configured-base-url
  "Resolve the futon1b base URL from ENV. Blank values are unset."
  ([] (configured-base-url (System/getenv)))
  ([env]
   (str/replace (or (some-> (get env "FUTON_SUBSTRATE_URL") str/trim not-empty)
                    (some-> (get env "FUTON1B_URL") str/trim not-empty)
                    "http://localhost:7073")
                #"/+$" "")))

(defn configured-url
  "Resolve the Arxana query URL from an environment map."
  [env]
  (str (configured-base-url env)
       "/api/alpha/arxana/query"))

(def default-url (configured-url (System/getenv)))
(def principal "arxana-service")
(def page 200)

(def link-types
  [:cascade/population :cascade/capability :cascade/of :cascade/enlarges :cascade/builds])

(defonce ^:private client
  (delay (-> (HttpClient/newBuilder) (.connectTimeout (Duration/ofSeconds 5)) (.build))))

(def busy-tries
  "How often one query is asked while the store answers that it is busy."
  10)

(defn- busy? [^java.net.http.HttpResponse resp body]
  (and (= 503 (.statusCode resp)) (= :expensive-read-busy (:error body))))

(defn http-ask
  "One query to the store; the answer as EDN data. Retries a :stale-index
  answer (the sidecar catching up) a few times. A 503 :expensive-read-busy
  answer is asked again after the store's own :retry-after-seconds, up to
  `busy-tries` in all. Any other failure, or a store still busy at the last
  try, throws ex-info {:type :store-unread}."
  ([q] (http-ask default-url q))
  ([url q]
   (loop [i 0 busy 1]
     (let [req (-> (HttpRequest/newBuilder (URI/create url))
                   (.timeout (Duration/ofSeconds 30))
                   (.header "Content-Type" "application/edn")
                   (.header "x-arxana-principal" principal)
                   (.POST (HttpRequest$BodyPublishers/ofString (pr-str q)))
                   (.build))
           resp (try (.send @client req (HttpResponse$BodyHandlers/ofString))
                     (catch Exception e
                       (throw (ex-info "store did not answer" {:type :store-unread :query (:query/type q)} e))))
           body (try (edn/read-string {:default (fn [_ v] v)} (.body resp))
                     (catch Exception _ nil))]
       (cond
         (and (= 200 (.statusCode resp)) (= :ok (:status body))) body
         (and (= :stale-index (:status body)) (< i 5)) (do (Thread/sleep 300) (recur (inc i) busy))
         (and (busy? resp body) (< busy busy-tries))
         (do (Thread/sleep (long (* 1000 (or (:retry-after-seconds body) 1))))
             (recur i (inc busy)))
         :else (throw (ex-info "store answered with an error"
                               {:type :store-unread :query (:query/type q)
                                :http (.statusCode resp)
                                :reason (if (busy? resp body) :expensive-read-busy :error-answer)
                                :busy-answers (if (busy? resp body) busy (dec busy))
                                :body (subs (str (.body resp)) 0 (min 200 (count (str (.body resp)))))})))))))

;; ---------------------------------------------------------------- reads

(def ^:private parallel
  "Queries in flight at once. Each query costs ~0.7 s on 2026-11-30 whatever its size
  (records-by-ids: 10 ids 0.79 s, 40 ids 0.74 s), so a few at once is the lever; kept
  below futon1b's expensive-read permits."
  4)

(defn- pmap-bounded
  "mapv f over xs with at most `parallel` calls in flight; an exception in f is
  rethrown as itself (not wrapped), so ex-info {:type :store-unread} still reads."
  [f xs]
  (into []
        (mapcat (fn [group]
                  (mapv (fn [fut]
                          (try @fut
                               (catch java.util.concurrent.ExecutionException e
                                 (throw (or (.getCause e) e)))))
                        (mapv #(future (f %)) group))))
        (partition-all parallel xs)))

(defn census-counts
  "{:cascade/builds 249 ...} for the link types, from :type-census."
  [ask]
  (let [ans (ask {:query/type :type-census})
        rows (or (:types ans) (:census ans) (:counts ans) [])]
    (into {} (keep (fn [row]
                     (let [[t rev] (:type-revision row)]
                       (when (and (some #{t} link-types) (= 1 rev)) [t (:count row)]))))
          rows)))

(defn- by-type
  "Every record of a type, or {:incomplete ...} when the store held back a page."
  [ask t]
  (let [ans (ask {:query/type :records-by-type :type-revision [t 1] :limit page})]
    (if (:truncated? ans)
      {:incomplete {:type t :reason :more-than-one-page}}
      {:records (vec (:records ans))})))

(defn- by-ids [ask ids]
  (into {}
        (mapcat (fn [results]
                  (keep (fn [r] (when-let [rec (:record r)] [(:record-id r) rec])) results)))
        (pmap-bounded (fn [chunk] (:results (ask {:query/type :records-by-ids :record-ids (vec chunk)})))
                      (partition-all 40 (distinct ids)))))

(defn- ends [rec]
  (into {} (map (fn [e] [(:role e) (get-in e [:target :clusion/id])])) (:endpoints rec)))

(defn- witnesses
  "{capability-name [{:id att-id :event-time .. :content ..}]} for attestations
  with method cascade/witness on the given capabilities."
  [ask cap-ids]
  (let [att-ids (into {} (pmap-bounded (fn [[cid nm]]
                                         [nm (vec (:attestation-ids
                                                   (ask {:query/type :attestations :subject-id cid :limit page})))])
                                       (vec cap-ids)))
        recs (by-ids ask (mapcat val att-ids))]
    (into {}
          (keep (fn [[nm ids]]
                  (let [ws (->> ids (keep recs)
                                (filter #(= "cascade/witness" (str (get-in % [:method :id]))))
                                (map (fn [a] {:id (:id a) :event-time (str (:event-time a))
                                              :content (:content a)}))
                                (sort-by :event-time) vec)]
                    (when (seq ws) [nm ws]))))
          att-ids)))

(defn read-graph
  "The cascade graph from the store, names resolved:
  {:status :ok
   :counts {type n}                ; the census counts the read was checked against
   :capabilities #{\"B01\" ...}
   :of {\"B01\" {:populations [..] :entities n}}
   :targets #{..}                  ; capabilities with an :of link to a population
   :enlarges [{:from :to :sign}]
   :builds [{:item :capability}]
   :witnesses {cap [{:id :event-time :content}]}}
  or {:status :incomplete :why [...]} or {:status :store-unread :error ...}.
  CENSUS, when given, is the census-counts the caller already asked for."
  ([ask] (read-graph ask nil))
  ([ask census]
  (try
    (let [counts (or census (census-counts ask))
          reads (into {} (map (fn [t] [t (by-type ask t)])) [:cascade/population :cascade/capability
                                                            :cascade/of :cascade/enlarges])
          caps (get-in reads [:cascade/capability :records])
          cap-name (into {} (map (fn [r] [(:id r) (get-in r [:asserted-content :capability/id])])) caps)
          pops (into {} (map (fn [r] [(:id r) (get-in r [:asserted-content :population/id])]))
                     (get-in reads [:cascade/population :records]))
          ;; builds, per capability: :role-reverse gives the exact total for each
          per-cap (into {} (pmap-bounded (fn [cid]
                                           [cid (ask {:query/type :role-reverse :edge-type [:cascade/builds 1]
                                                      :endpoint-role :capability :endpoint-id cid :limit page})])
                                         (vec (keys cap-name))))
          build-ids (mapcat :edge-ids (vals per-cap))
          build-recs (by-ids ask build-ids)
          item-ids (keep #(:item (ends %)) (vals build-recs))
          items (into {} (map (fn [[id r]] [id (get-in r [:asserted-content :item/id])]))
                      (by-ids ask item-ids))
          held {:cascade/population (count pops)
                :cascade/capability (count cap-name)
                :cascade/of (count (get-in reads [:cascade/of :records]))
                :cascade/enlarges (count (get-in reads [:cascade/enlarges :records]))
                :cascade/builds (count build-recs)}
          why (concat (keep :incomplete (vals reads))
                      (keep (fn [[cid a]] (when (:truncated? a)
                                            {:type :cascade/builds :capability (cap-name cid)
                                             :total (:total a) :reason :more-than-one-page}))
                            per-cap)
                      (keep (fn [t] (when (not= (get counts t) (get held t))
                                      {:type t :census (get counts t) :held (get held t)}))
                            link-types)
                      (keep (fn [[_ r]] (let [i (:item (ends r))]
                                          (when-not (get items i) {:type :workplan/item :unresolved i})))
                            build-recs))]
      (if (seq why)
        {:status :incomplete :why (vec why) :counts counts}
        (let [of (reduce (fn [m r]
                           (let [{c :capability o :of} (ends r) nm (cap-name c)]
                             (if-let [p (pops o)]
                               (update-in m [nm :populations] (fnil #(vec (sort (conj % p))) []))
                               (update-in m [nm :entities] (fnil inc 0)))))
                         {} (get-in reads [:cascade/of :records]))
              targets (into (sorted-set) (keep (fn [[nm v]] (when (seq (:populations v)) nm))) of)]
          {:status :ok
           :counts counts
           :capabilities (into (sorted-set) (vals cap-name))
           :of of
           :targets targets
           :enlarges (vec (sort-by (juxt :from :to)
                                   (map (fn [r] (let [{f :from t :to} (ends r)]
                                                  {:from (cap-name f) :to (cap-name t)
                                                   :sign (get-in r [:asserted-content :sign])}))
                                        (get-in reads [:cascade/enlarges :records]))))
           :builds (vec (sort-by (juxt :item :capability)
                                 (map (fn [r] (let [{i :item c :capability} (ends r)]
                                                {:item (items i) :capability (cap-name c)}))
                                      (vals build-recs))))
           :witnesses (witnesses ask (filter (comp targets val) cap-name))})))
    (catch clojure.lang.ExceptionInfo e
      (if (= :store-unread (:type (ex-data e)))
        {:status :store-unread :error (ex-data e)}
        (throw e))))))
