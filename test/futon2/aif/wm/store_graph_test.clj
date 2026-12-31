(ns futon2.aif.wm.store-graph-test
  "The graph read against a small HTTP store that can answer busy."
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.entry-field :as entry]
            [futon2.aif.wm.store-graph :as store])
  (:import (com.sun.net.httpserver HttpExchange HttpHandler HttpServer)
           (java.net InetSocketAddress)
           (java.util.concurrent Executors)))

(def busy [503 {:ok false :error :expensive-read-busy :retry-after-seconds 0}])

(defn- end [role id] {:role role :target {:clusion/id id}})

(def records
  {:cascade/population [{:id "p" :asserted-content {:population/id "P"}}]
   :cascade/capability [{:id "c" :asserted-content {:capability/id "B01"}}]
   :cascade/of [{:id "o" :endpoints [(end :capability "c") (end :of "p")]}]
   :cascade/enlarges []})

(def by-id
  {"b" {:id "b" :endpoints [(end :item "i") (end :capability "c")]}
   "i" {:id "i" :asserted-content {:item/id "M-a"}}})

(defn- good [q]
  [200 (assoc (case (:query/type q)
                :type-census {:types [{:type-revision [:cascade/population 1] :count 1}
                                      {:type-revision [:cascade/capability 1] :count 1}
                                      {:type-revision [:cascade/of 1] :count 1}
                                      {:type-revision [:cascade/enlarges 1] :count 0}
                                      {:type-revision [:cascade/builds 1] :count 1}]}
                :records-by-type {:records (records (first (:type-revision q)))}
                :role-reverse {:edge-ids ["b"] :total 1}
                :records-by-ids {:results (mapv (fn [id] {:record-id id :record (by-id id)})
                                                (:record-ids q))}
                :attestations {:attestation-ids []})
              :status :ok)])

(defn- with-store
  "Serve (answer q n), n being how often q has been asked; call f with the
  asking function and the atom of counts per query."
  [answer f]
  (let [asked (atom {})
        pool (Executors/newFixedThreadPool 4)
        server (HttpServer/create (InetSocketAddress. "127.0.0.1" 0) 0)]
    (.createContext server "/"
                    (reify HttpHandler
                      (^void handle [_ ^HttpExchange x]
                        (let [q (edn/read-string (slurp (.getRequestBody x)))
                              n (get (swap! asked update q (fnil inc 0)) q)
                              [status body] (answer q n)
                              bytes (.getBytes (pr-str body) "UTF-8")]
                          (.sendResponseHeaders x status (alength bytes))
                          (with-open [out (.getResponseBody x)] (.write out bytes))))))
    (.setExecutor server pool)
    (.start server)
    (try (f (partial store/http-ask
                     (str "http://127.0.0.1:" (.getPort (.getAddress server)) "/"))
            asked)
         (finally (.stop server 0) (.shutdownNow pool)))))

(deftest busy-then-good-yields-the-links
  (doseq [busy-answers [1 9]]
    (testing (str busy-answers " busy answers to every query")
      (with-store (fn [q n] (if (<= n busy-answers) busy (good q)))
        (fn [ask asked]
          (let [graph (store/read-graph ask)]
            (is (= :ok (:status graph)))
            (is (= [{:item "M-a" :capability "B01"}] (:builds graph)))
            (is (= #{"B01"} (:targets graph)))
            (is (= #{(inc busy-answers)} (set (vals @asked))))))))))

(deftest ten-busy-answers-are-a-named-reader-error
  (with-store (fn [_ _] busy)
    (fn [ask asked]
      (let [graph (store/read-graph ask)
            field (entry/field-reading {:missions [] :stored [] :p1 {} :graph graph})]
        (is (= [10] (vals @asked)))
        (is (= :store-unread (:status graph)))
        (is (= {:type :store-unread :query :type-census :http 503
                :reason :expensive-read-busy :busy-answers 10}
               (dissoc (:error graph) :body)))
        (is (= [:refused :links-unread] ((juxt :status :reason) field)))
        (is (= graph (:graph field)) "the refusal keeps the reader's error")
        (is (not (contains? field :links)))))))

(deftest another-error-is-not-asked-again
  (with-store (fn [_ _] [503 {:ok false :error :other}])
    (fn [ask asked]
      (let [graph (store/read-graph ask)]
        (is (= [1] (vals @asked)))
        (is (= :error-answer (get-in graph [:error :reason])))))))
