(ns futon2.aif.pattern-trial-read-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.pattern-belief :as pattern-belief]
            [futon2.aif.pattern-trial-edges :as trial-edges]
            [futon2.aif.pattern-trial-edges-test :as edges-test]
            [futon2.aif.pattern-trial-read :as sut]))

(def as-of "2026-12-08T05:29:56Z")

;; Pinned from the live store: printed by claude-32 on 2026-12-08 at about
;; 05:30Z from GET :7073/api/alpha/hyperedges?type=wm%2Fpattern-trial
;; &limit=1000&include-total=false&system-as-of=2026-12-08T05:29:56Z
;; (~/notes/claude-32/item7-asof-read-discovery-2026-12-08.md, Q2). Verbatim.
(def live-empty-body "{:hyperedges [], :count 0, :count-exact? false}")

(defn- ok [body] {:status 200 :body body})

(defn- ->row
  "A 2a edge rendered as the store returns it: keyword :hx/type."
  [{:keys [type endpoints id props]}]
  {:hx/id id :hx/type (keyword type) :hx/endpoints endpoints
   :hx/ends (mapv (fn [e] {:entity-id e}) endpoints) :hx/props props})

(defn- page-body [rows cursor]
  (pr-str (cond-> {:hyperedges (vec rows) :count (count rows) :count-exact? false}
            cursor (assoc :next-cursor cursor))))

(defn- after-of [url]
  (some->> (re-find #"[&?]after=([^&]*)" url) second
           (#(java.net.URLDecoder/decode ^String % "UTF-8"))))

(defn- paged-stub
  "An http-get serving BODIES in turn, keyed by call order; captures URLs."
  [urls bodies]
  (let [n (atom -1)]
    (fn [url _]
      (swap! urls conj url)
      (let [b (nth bodies (swap! n inc))]
        (if (map? b) b (ok b))))))

(defn- read-pages [urls bodies & {:as more}]
  (sut/read-trial-edges (merge {:system-as-of as-of :base-url "http://store"
                                :http-get (paged-stub urls bodies) :sleep-fn (fn [_])}
                               more)))

(def edges (vec (mapcat trial-edges/record->edges edges-test/records)))

(deftest two-pages-then-end
  (let [urls (atom [])
        [a b c d] (map ->row edges)
        body1 (page-body [a b] (:hx/id b))
        body2 (page-body [c d] nil)
        r (read-pages urls [body1 body2] :limit 2)]
    (is (= :ok (:status r)))
    (is (= edges (:edges r)))
    (is (= 2 (:pages r)))
    (is (= [(identity/sha256 body1) (identity/sha256 body2)] (:response-sha256s r)))
    (is (= as-of (:system-as-of r)))
    (testing "every page carries the same instant; the second resumes after page 1's cursor"
      (is (= 2 (count @urls)))
      (is (every? #(str/includes? % "system-as-of=2026-12-08T05%3A29%3A56Z") @urls))
      (is (every? #(str/includes? % "type=wm%2Fpattern-trial") @urls))
      (is (every? #(str/includes? % "include-total=false") @urls))
      (is (nil? (after-of (first @urls))))
      (is (= (:hx/id b) (after-of (second @urls)))))))

(deftest zero-edges-is-ok-with-the-live-envelope
  (let [urls (atom [])
        r (sut/history-as-of {:system-as-of as-of :base-url "http://store"
                              :http-get (paged-stub urls [live-empty-body])})]
    ;; changed assertion (2b-ii): :trials 0 added
    ;; changed assertion (3b commit 1): :incomplete [] added
    (is (= {:status :ok :history {} :trials 0 :record-hashes #{} :incomplete [] :edges 0 :pages 1
            :response-sha256s [(identity/sha256 live-empty-body)]
            :system-as-of as-of}
           r))
    (is (= 1 (count @urls)))))

(deftest refusals
  (let [[a b] (map ->row edges)
        page1 (page-body [a b] (:hx/id b))]
    (testing "no instant: no request is made"
      (let [urls (atom [])]
        (is (= {:status :refused :reason :trial-read-without-instant}
               (sut/read-trial-edges {:base-url "http://store" :http-get (paged-stub urls [])})))
        (is (= {:status :refused :reason :trial-read-without-instant}
               (sut/history-as-of {:system-as-of "" :http-get (paged-stub urls [])})))
        (is (empty? @urls))))
    (testing "503 on page 2 after read-turns' bounded retry"
      (let [urls (atom [])
            busy {:status 503 :body "{:ok false :error :expensive-read-busy :retry-after-seconds 1}"}
            r (read-pages urls (into [page1] (repeat 6 busy)))]
        (is (= {:status :refused :reason :trial-store-busy :page 2 :attempts 6} r))
        (is (not (contains? r :edges)))
        (is (= 7 (count @urls)))))
    (testing "503 then 200 on page 2 is retried and read"
      (let [urls (atom [])
            busy {:status 503 :body "{:ok false :error :expensive-read-busy :retry-after-seconds 1}"}
            r (read-pages urls [page1 busy (page-body [] nil)])]
        (is (= :ok (:status r)))
        (is (= 2 (:pages r)))))
    (testing "other non-200 on page 2"
      (let [r (read-pages (atom []) [page1 {:status 500 :body "boom"}])]
        (is (= {:status :refused :reason :trial-read-failed :http-status 500 :page 2} r))))
    (testing "timeout on page 2"
      (let [n (atom 0)
            r (sut/read-trial-edges
               {:system-as-of as-of :base-url "http://store"
                :http-get (fn [_ _]
                            (if (= 1 (swap! n inc))
                              (ok page1)
                              (throw (java.net.http.HttpTimeoutException. "request timed out"))))})]
        (is (= {:status :refused :reason :trial-read-timeout :page 2} r))))
    (testing "another exception on page 2"
      (let [n (atom 0)
            r (sut/read-trial-edges
               {:system-as-of as-of :base-url "http://store"
                :http-get (fn [_ _]
                            (if (= 1 (swap! n inc))
                              (ok page1)
                              (throw (java.net.ConnectException. "refused"))))})]
        (is (= {:status :refused :reason :trial-read-failed :page 2 :message "refused"} r))))
    (testing "unparseable bodies on page 2"
      (doseq [bad ["{:hyperedges [" "{:count 0}" "[1 2]" "{:hyperedges ()}"]]
        (let [r (read-pages (atom []) [page1 bad])]
          (is (= {:status :refused :reason :trial-read-unparseable :page 2} r) bad))))
    (testing "page cap: max-pages read and a cursor still present"
      (let [r (read-pages (atom []) [(page-body [a] "c1") (page-body [b] "c2")] :max-pages 2)]
        (is (= {:status :refused :reason :trial-read-page-cap :pages 2 :max-pages 2} r))
        (is (not (contains? r :edges)))))
    (testing "a cursor that does not advance"
      (let [r (read-pages (atom []) [(page-body [a] "c1") (page-body [b] "c1")])]
        (is (= {:status :refused :reason :trial-read-cursor-stuck :page 2 :cursor "c1"} r))
        (is (not (contains? r :edges)))))))

(deftest round-trip-through-pages-of-three
  (let [rows (mapv ->row edges)
        pages (partition-all 3 rows)
        bodies (vec (map-indexed (fn [i p]
                                   (page-body p (when (< (inc i) (count pages))
                                                  (:hx/id (last p)))))
                                 pages))
        ;; a server window is full exactly when it carries a cursor
        _ (is (= [3 1] (map count pages)))
        r (sut/history-as-of {:system-as-of as-of :base-url "http://store"
                              :http-get (paged-stub (atom []) bodies)})]
    (is (= :ok (:status r)))
    (is (= (pattern-belief/history
            (pattern-belief/advance pattern-belief/empty-state edges-test/records))
           (:history r)))
    (is (= (set (map pattern-belief/record-id edges-test/records)) (:record-hashes r)))
    (is (= [] (:incomplete r)))
    (is (= 4 (:edges r)))
    (is (= (count (:trials (pattern-belief/advance pattern-belief/empty-state
                                                   edges-test/records)))
           (:trials r)))
    (is (= 2 (:pages r)))))

(deftest a-page-holding-a-record-in-part-leaves-it-out
  (let [[a b c d] (map ->row edges)
        dropped (sut/row->edge a)
        h (get-in dropped [:props :record-hash])
        r (sut/history-as-of {:system-as-of as-of :base-url "http://store"
                              :http-get (paged-stub (atom []) [(page-body [b c d] nil)])})]
    (is (= :ok (:status r)))
    (is (= [{:record-hash h
             :declared (get-in dropped [:props :record-edges])
             :present (dec (get-in dropped [:props :record-edges]))}]
           (:incomplete r)))
    (is (not (contains? (:record-hashes r) h)))
    (is (= 3 (:edges r)))))

(deftest a-non-derived-store-id-is-refused-by-2a
  (let [[a b c d] (map ->row edges)
        bad (assoc a :hx/id "hx:wm/pattern-trial:somepattern.somerow")
        r (sut/history-as-of {:system-as-of as-of :base-url "http://store"
                              :http-get (paged-stub (atom []) [(page-body [bad b c d] nil)])})]
    (is (= {:status :refused :reason :edge-id-not-derived
            :id "hx:wm/pattern-trial:somepattern.somerow"}
           r))))

(deftest row-mapping-repairs-nothing
  (testing "extra props are dropped, the keyword type becomes the 2a string"
    (let [e (first edges)
          row (assoc-in (->row e) [:hx/props :extra] 1)]
      (is (= e (sut/row->edge row)))))
  (testing "a row of another type maps as it is and 2a refuses it"
    (let [row (assoc (->row (first edges)) :hx/type :clock/clocked-on)]
      (is (= "clock/clocked-on" (:type (sut/row->edge row))))
      (is (= :not-a-pattern-trial-edge
             (:reason (trial-edges/edges->records [(sut/row->edge row)]))))))
  (testing "a row without props maps to nil props and 2a refuses it"
    (let [row (dissoc (->row (first edges)) :hx/props)]
      (is (= :edge-incomplete
             (:reason (trial-edges/edges->records [(sut/row->edge row)])))))))
