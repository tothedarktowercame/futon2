(ns futon2.aif.pattern-trial-write-test
  "Item 7 step (3b): the trial-edge writer against a stubbed :http-post.
   Nothing here touches futon1b."
  (:require [cheshire.core :as json]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.pattern-belief :as pattern-belief]
            [futon2.aif.pattern-trial-edges :as trial-edges]
            [futon2.aif.pattern-trial-edges-test :as edges-test]
            [futon2.aif.pattern-trial-read :as trial-read]
            [futon2.aif.pattern-trial-write :as sut]
            [futon2.aif.want-cascade-testing :as testing]
            [futon2.aif.want-click-trial :as want-click-trial]
            [futon2.aif.want-click-trial-test :as t3a]))

(def record edges-test/rec-a)

(defn- decode
  "A request body as futon1b decodes it: futon1b_server.clj:515, parse-payload's
   JSON branch, (json/parse-string body keyword)."
  [body]
  (json/parse-string body keyword))

(defn- ->get-row
  "A decoded item as a GET returns it: the type as a keyword (the read side
   pins this, pattern-trial-read/row->edge), the rest as decoded."
  [item]
  {:hx/id (:hx/id item) :hx/type (keyword (:hx/type item))
   :hx/endpoints (:hx/endpoints item) :hx/props (:hx/props item)})

(defn- stub
  "An http-post that records each call in CALLS and answers (RESPOND items)."
  [calls respond]
  (fn [url req]
    (swap! calls conj {:url url :req req})
    (respond (:hyperedges (decode (:body req))))))

(defn- all-ok [items]
  {:status 200 :body (pr-str {:ok true :results (mapv (fn [i] {:ok true :hx/id (:hx/id i)}) items)})})

(defn- write! [calls respond & [rec]]
  (sut/write-record-edges! (or rec record) {:http-post (stub calls respond)
                                            :base-url "http://store"}))

(deftest one-request-per-record-and-the-round-trip
  (let [calls (atom [])
        out (write! calls all-ok)
        [{:keys [url req]} :as cs] @calls
        items (:hyperedges (decode (:body req)))
        h (pattern-belief/record-id record)
        body (:body (all-ok items))]
    (is (= 1 (count cs)))
    (is (= "http://store/api/alpha/hyperedges/batch" url))
    (is (= {"Content-Type" "application/json" "X-Penholder" "api"} (:headers req)))
    (is (= {:status :ok :edges 2 :posted? true :record-hash h
            :edge-ids (mapv :id (trial-edges/record->edges record))
            :response-sha256 (identity/sha256 body)}
           out))
    (testing "every hx/id is the derived id of its content; no valid time"
      (doseq [{[p r] :hx/endpoints :as item} items]
        (is (= (trial-edges/edge-id (get-in item [:hx/props :record-hash]) p r) (:hx/id item)))
        (is (= "wm/pattern-trial" (:hx/type item)))
        (is (not (contains? item :hx/valid-time)))
        (is (= 2 (get-in item [:hx/props :record-edges])) "an integer after the JSON decode")))
    (testing "decoded, read back as rows, rebuilt and folded: the source record's history"
      (let [edges (mapv (comp trial-read/row->edge ->get-row) items)]
        (is (= (trial-edges/record->edges record) edges))
        (is (= {:records [(update record :kept (fn [k] (vec (sort-by :pattern k))))]
                :incomplete []}
               (update (trial-edges/edges->records edges) :records
                       (fn [rs] (mapv #(update % :kept (fn [k] (vec (sort-by :pattern k)))) rs)))))
        (is (= (pattern-belief/history (pattern-belief/advance pattern-belief/empty-state [record]))
               (:history (trial-edges/history-of-edges edges))))))))

(defn- partial-reply [items]
  {:status 200
   :body (pr-str {:ok false
                  :results [{:ok true :hx/id (:hx/id (first items))}
                            {:ok false :error "verified put: doc absent after rescue ladder"}]})})

(deftest refusals
  (let [ids (mapv :id (trial-edges/record->edges record))]
    (doseq [[label respond expected]
            [["non-200 with a parseable body"
              (fn [_] {:status 403 :body "{:ok false :error :penholder-not-authorized}"})
              {:status :refused :reason :trial-write-refused :http-status 403
               :error {:ok false :error :penholder-not-authorized}}]
             ["non-200, body not EDN"
              (fn [_] {:status 502 :body "<html>bad gateway"})
              {:status :refused :reason :trial-write-refused :http-status 502}]
             ["timeout"
              (fn [_] (throw (ex-info "t" {} (java.net.http.HttpTimeoutException. "slow"))))
              {:status :refused :reason :trial-write-timeout :edges 2}]
             ["other exception"
              (fn [_] (throw (java.io.IOException. "connection refused")))
              {:status :refused :reason :trial-write-failed :message "connection refused"}]
             ["200, body does not parse"
              (fn [_] {:status 200 :body "{:ok"})
              {:status :refused :reason :trial-write-unconfirmed :edges 2}]
             ["200 without :results"
              (fn [_] {:status 200 :body "{:ok true}"})
              {:status :refused :reason :trial-write-unconfirmed :edges 2}]
             ["200, fewer results than edges sent"
              (fn [items] {:status 200 :body (pr-str {:ok true :results [{:ok true :hx/id (:hx/id (first items))}]})})
              {:status :refused :reason :trial-write-unconfirmed :edges 2 :results 1}]
             ["200, an ok result naming another id"
              (fn [items] {:status 200 :body (pr-str {:ok true :results [{:ok true :hx/id (:hx/id (first items))}
                                                                          {:ok true :hx/id "other"}]})})
              {:status :refused :reason :trial-write-unconfirmed :edges 2 :id-mismatch true}]
             ["one item not written"
              partial-reply
              {:status :refused :reason :trial-write-partial
               :written [(first ids)]
               :failed [{:id (second ids) :error "verified put: doc absent after rescue ladder"}]}]]]
      (testing label
        (let [calls (atom [])]
          (is (= expected (write! calls respond)))
          (is (= 1 (count @calls)) "one request, no retry"))))))

(deftest a-partial-write-reads-back-as-incomplete
  (let [calls (atom [])
        out (write! calls partial-reply)
        items (:hyperedges (decode (get-in (first @calls) [:req :body])))
        written (filter #(contains? (set (:written out)) (:hx/id %)) items)
        edges (mapv (comp trial-read/row->edge ->get-row) written)]
    (is (= 1 (count edges)))
    (is (= {:records []
            :incomplete [{:record-hash (pattern-belief/record-id record) :declared 2 :present 1}]}
           (trial-edges/edges->records edges)))))

(deftest nothing-is-posted-without-edges-to-write
  (testing "a record record->edges refuses (an integer row)"
    (let [calls (atom [])
          bad (update-in record [:kept 0] #(-> % (dissoc :row-id) (assoc :row 76)))]
      (is (= {:status :refused :reason :entry-without-row-id} (write! calls all-ok bad)))
      (is (= [] @calls))))
  (testing "the all-dropped record from (3a)"
    (let [calls (atom [])
          in (want-click-trial/test-inputs t3a/run-record)
          reply (json/generate-string {:tests [{:line 3 :pattern "test/one" :in-effect "yes"
                                                :predicted "seen" :observation "x" :evidence []}]})
          checked (testing/check-test-reply
                   (:cascade in) reply
                   (want-click-trial/check-options in t3a/mission-text t3a/files ["/fixture-repo"]))
          rec (want-click-trial/trial-record in (assoc t3a/reply-meta :raw-sha256 (identity/sha256 reply))
                                             checked)]
      (is (= [] (:kept rec)))
      (is (= {:status :ok :edges 0 :posted? false} (write! calls all-ok rec)))
      (is (= [] @calls))))
  (testing "more edges than one batch holds: refused whole, not split"
    (let [calls (atom [])
          big {:target "M-a" :job-id "invoke-1000-big"
               :kept (vec (for [i (range 501)]
                            {:row-id "M-a#r1" :pattern (str "p/" i) :in-effect "yes" :predicted "seen"}))}]
      (is (= {:status :refused :reason :record-too-large-for-one-batch :edges 501 :max 500}
             (write! calls all-ok big)))
      (is (= [] @calls)))))
