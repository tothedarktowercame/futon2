(ns futon2.aif.pattern-trial-read
  "Read `wm/pattern-trial` edges from futon1b as of one system-time instant,
  page by page, and fold them (item 7 step 2b-i; OPTIONS-wm, \"reading pattern
  trials from the store on a click\"). No runner wiring here.

  Every page carries the same `system-as-of`; pages advance by `after` on the
  server's `:next-cursor` until a response has none. A 503 is retried exactly
  as operator-focus/read-turns retries it (operator-focus/get-page-with-retry).
  Every failure is a returned {:status :refused :reason ..}: nothing throws,
  and a refused read never carries a partial :edges.

  Known limit (OPTIONS point 10): a transaction indexed between two page reads
  could show only on the later page. Not handled."
  (:require [babashka.http-client :as http]
            [clojure.edn :as edn]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.operator-focus :as operator-focus]
            [futon2.aif.pattern-trial-edges :as trial-edges]
            [futon2.aif.substrate :as substrate])
  (:import [java.net URLEncoder]))

(defn- refused [reason & {:as detail}]
  (merge {:status :refused :reason reason} detail))

(defn- refused? [x] (and (map? x) (= :refused (:status x))))

(defn- enc [x] (URLEncoder/encode (str x) "UTF-8"))

(defn- timeout-exception?
  "Copy of operator-focus's private predicate (same causes)."
  [e]
  (loop [e e]
    (cond (nil? e) false
          (or (instance? java.net.http.HttpTimeoutException e)
              (instance? java.net.SocketTimeoutException e)) true
          :else (recur (.getCause ^Throwable e)))))

(defn row->edge
  "A futon1b hyperedge row as the 2a edge map. Repairs nothing: a row that does
  not map cleanly is passed on as mapped, and pattern-trial-edges refuses it.
  `:hx/type` comes back as a keyword (:wm/pattern-trial); its namespace and name
  become the string 2a compares with. Only the six edge props
  (pattern-trial-edges/prop-keys) are kept."
  [row]
  (let [t (:hx/type row)]
    {:type (if (keyword? t) (subs (str t) 1) t)
     :endpoints (:hx/endpoints row)
     :id (:hx/id row)
     :props (when (map? (:hx/props row)) (select-keys (:hx/props row) trial-edges/prop-keys))}))

(defn- page-url [base-url limit system-as-of after]
  (str base-url "/api/alpha/hyperedges?type=" (enc trial-edges/edge-type)
       "&limit=" limit "&include-total=false&system-as-of=" (enc system-as-of)
       (when after (str "&after=" (enc after)))))

(defn- get-page
  "One page through read-turns' retry. Exceptions become {::exception e}."
  [url {:keys [http-get sleep-fn timeout-ms]}]
  (try (operator-focus/get-page-with-retry
        url (cond-> {:timeout-ms timeout-ms :http-get (or http-get http/get)}
              sleep-fn (assoc :sleep-fn sleep-fn)))
       (catch Exception e {::exception e})))

(defn read-trial-edges
  "All `wm/pattern-trial` edges as of SYSTEM-AS-OF (an instant string,
  required). Opts: :base-url (default the configured futon1b URL), :http-get,
  :sleep-fn, :limit (1000), :timeout-ms per page (30000), :max-pages (20).
  Returns {:status :ok :edges [...] :pages n :response-sha256s [...]
  :system-as-of ...}, one sha per page over the exact response body. Refuses:
  :trial-read-without-instant; :trial-store-busy (503 after the bounded
  retry); :trial-read-failed (other non-200, or another exception);
  :trial-read-timeout; :trial-read-unparseable (body not EDN or no
  :hyperedges vector); :trial-read-page-cap (max-pages read, cursor still
  present); :trial-read-cursor-stuck (a cursor seen before in this read)."
  [{:keys [system-as-of base-url limit timeout-ms max-pages]
    :or {limit 1000 timeout-ms 30000 max-pages 20}
    :as opts}]
  (if-not (and (string? system-as-of) (seq system-as-of))
    (refused :trial-read-without-instant)
    (let [base-url (or base-url (substrate/configured-url))
          page-opts (assoc opts :timeout-ms timeout-ms)]
      (loop [page 1 after nil seen #{} edges [] shas []]
        (let [got (get-page (page-url base-url limit system-as-of after) page-opts)
              e (::exception got)
              resp (:response got)
              status (:status resp)]
          (cond
            (and e (timeout-exception? e)) (refused :trial-read-timeout :page page)
            e (refused :trial-read-failed :page page :message (.getMessage ^Throwable e))
            (= 503 status) (refused :trial-store-busy :page page :attempts (:attempts got))
            (not= 200 status) (refused :trial-read-failed :http-status status :page page)
            :else
            (let [body (:body resp)
                  parsed (try (edn/read-string body) (catch Exception _ nil))]
              (if-not (and (string? body) (map? parsed) (vector? (:hyperedges parsed)))
                (refused :trial-read-unparseable :page page)
                (let [edges (into edges (map row->edge) (:hyperedges parsed))
                      shas (conj shas (identity/sha256 body))
                      cursor (:next-cursor parsed)]
                  (cond
                    (nil? cursor)
                    {:status :ok :edges edges :pages page :response-sha256s shas
                     :system-as-of system-as-of}

                    (contains? seen cursor)
                    (refused :trial-read-cursor-stuck :page page :cursor cursor)

                    (>= page max-pages)
                    (refused :trial-read-page-cap :pages page :max-pages max-pages)

                    :else
                    (recur (inc page) cursor (conj seen cursor) edges shas)))))))))))

(defn history-as-of
  "read-trial-edges, then pattern-trial-edges/history-of-edges. A refusal of
  either is returned unchanged. Zero edges is :ok with history {}, :trials 0 and :edges 0.
  :incomplete lists the records left out as not yet fully written."
  [opts]
  (let [got (read-trial-edges opts)]
    (if (refused? got)
      got
      (let [folded (trial-edges/history-of-edges (:edges got))]
        (if (refused? folded)
          folded
          {:status :ok
           :history (:history folded)
           :trials (:trials folded)
           :record-hashes (:record-hashes folded)
           :incomplete (:incomplete folded)
           :edges (count (:edges got))
           :pages (:pages got)
           :response-sha256s (:response-sha256s got)
           :system-as-of (:system-as-of got)})))))
