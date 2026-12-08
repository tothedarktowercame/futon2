(ns futon2.aif.want-trial-store-test
  "Item 7 step (2b-ii): want-test-history's pattern-trial store branch, off
   unless opts :pattern-trial-store is :read. Every read goes through an
   injected :http-get; nothing here touches futon1b."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.pattern-belief :as pattern-belief]
            [futon2.aif.pattern-trial-edges :as trial-edges]
            [futon2.aif.pattern-trial-edges-test :as edges-test]))

(def as-of "2026-12-08T05:29:56Z")
(def instant
  "What run-want-selection adds from the retained selection."
  {:selection/decision-as-of as-of})

;; Verbatim from the live store (see pattern-trial-read-test/live-empty-body).
(def live-empty-body "{:hyperedges [], :count 0, :count-exact? false}")

(def history-records
  (edn/read-string (slurp "test/resources/wm/want-test-history/records.edn")))

(def edges (vec (mapcat trial-edges/record->edges edges-test/records)))

(defn- ->row [{:keys [type endpoints id props]}]
  {:hx/id id :hx/type (keyword type) :hx/endpoints endpoints
   :hx/ends (mapv (fn [e] {:entity-id e}) endpoints) :hx/props props})

(defn- page-body [rows cursor]
  (pr-str (cond-> {:hyperedges (vec rows) :count (count rows) :count-exact? false}
            cursor (assoc :next-cursor cursor))))

(defn- stub
  "An http-get answering RESPONSES in call order (a string is a 200 body, a
   map is the response, a Throwable is thrown); records each URL in URLS."
  [urls responses]
  (let [n (atom -1)]
    (fn [url _]
      (swap! urls conj url)
      (let [r (nth responses (swap! n inc))]
        (cond (instance? Throwable r) (throw r)
              (map? r) r
              :else {:status 200 :body r})))))

(defn- store-opts [urls responses]
  {:selection/decision-as-of as-of
   :pattern-trial-store :read
   :substrate-url "http://store"
   :pattern-trial-store/http-get (stub urls responses)
   :pattern-trial-store/sleep-fn (fn [_])})

(defn- thrown [f]
  (try (f) nil (catch clojure.lang.ExceptionInfo e (ex-data e))))

(deftest switch-unset-is-as-today
  (testing "no records: the typed absence, exact"
    (is (= {:test-history {}
            :test-history-source {:status :absent :reason :no-test-record-source
                                  :prior :beta-1-1}}
           (runner/want-test-history {})
           (runner/want-test-history instant))))
  (testing "records: the fold and its source record, exact"
    (let [state (pattern-belief/advance pattern-belief/empty-state history-records)]
      (is (= {:test-history (pattern-belief/history state)
              :test-history-source
              {:status :present
               :records 2
               :record-sha256s (mapv @#'runner/test-record-sha256 history-records)
               :checked-by {:at-test-time 'futon2.aif.want-cascade-testing/check-test-reply
                            :here 'futon2.aif.want-cascade-testing/record-defect
                            :quotes-reread? false}
               :folded-by 'futon2.aif.pattern-belief/advance
               :trials (count (:trials state))}}
             (runner/want-test-history {:test-history-records history-records})
             (runner/want-test-history (merge instant {:test-history-records history-records}))))))
  (testing "the env unset adds no key; \"read\" gives :read; the request wins"
    (is (nil? (runner/pattern-trial-store-default {})))
    (is (= {:pattern-trial-store :read}
           (runner/pattern-trial-store-default {runner/pattern-trial-store-env "read"})))
    (is (= {:pattern-trial-store "yes"}
           (runner/pattern-trial-store-default {runner/pattern-trial-store-env "yes"})))
    (is (= :read (:pattern-trial-store (runner/config {:pattern-trial-store :read}))))))

(deftest zero-edges-is-present-with-zeros
  (let [urls (atom [])
        out (runner/want-test-history (store-opts urls [live-empty-body]))]
    (is (= {:test-history {}
            :test-history-source {:status :present
                                  :source :pattern-trial-store
                                  :read-by 'futon2.aif.pattern-trial-read/history-as-of
                                  :folded-by 'futon2.aif.pattern-belief/advance
                                  :system-as-of as-of
                                  :pages 1
                                  :edges 0
                                  :trials 0
                                  :record-hashes []
                                  ;; changed assertion (3b commit 1): added
                                  :incomplete-records []
                                  :response-sha256s [(identity/sha256 live-empty-body)]}}
           out))
    (is (= 1 (count @urls)))
    (is (str/starts-with? (first @urls) "http://store/api/alpha/hyperedges?"))
    (is (str/includes? (first @urls) "system-as-of=2026-12-08T05%3A29%3A56Z")
        "read as of the selection's instant")))

(deftest two-pages-fold-equal-to-the-direct-fold
  (let [[a b c d] (map ->row edges)
        body1 (page-body [a b] (:hx/id b))
        body2 (page-body [c d] nil)
        state (pattern-belief/advance pattern-belief/empty-state edges-test/records)
        out (runner/want-test-history (store-opts (atom []) [body1 body2]))
        source (:test-history-source out)]
    (is (= (pattern-belief/history state) (:test-history out)))
    (is (pos? (count (:trials state))))
    (is (= (count (:trials state)) (:trials source)))
    (is (= 2 (:pages source)))
    (is (= 4 (:edges source)))
    (is (= (vec (sort (set (map pattern-belief/record-id edges-test/records))))
           (:record-hashes source)))
    (is (= [(identity/sha256 body1) (identity/sha256 body2)] (:response-sha256s source)))
    (is (= [] (:incomplete-records source)))
    (is (= as-of (:system-as-of source)))))

(deftest a-partial-record-is-listed-on-the-source
  (let [[a b c d] (map ->row edges)
        h (get-in a [:hx/props :record-hash])
        n (get-in a [:hx/props :record-edges])
        kept (remove #(= h (get-in % [:props :record-hash])) edges)
        out (runner/want-test-history (store-opts (atom []) [(page-body [b c d] nil)]))
        source (:test-history-source out)]
    (is (= [{:record-hash h :declared n :present (dec n)}] (:incomplete-records source)))
    (is (= (vec (sort (set (map #(get-in % [:props :record-hash]) kept))))
           (:record-hashes source)))
    (is (= (:history (trial-edges/history-of-edges (vec kept))) (:test-history out)))))

(def busy {:status 503 :body "{:ok false :error :expensive-read-busy :retry-after-seconds 1}"})

(deftest a-store-that-cannot-answer-is-the-operating-condition
  (is (contains? runner/want-operating-conditions :trial-store-unavailable))
  (doseq [[label responses reason]
          [["busy after the bounded retry" (repeat 6 busy) :trial-store-busy]
           ["timeout" [(ex-info "t" {} (java.net.http.HttpTimeoutException. "slow"))]
            :trial-read-timeout]
           ["error status" [{:status 500 :body "x"}] :trial-read-failed]]]
    (testing label
      (let [d (thrown #(runner/want-test-history (store-opts (atom []) responses)))]
        ;; want-refusal!, the function the runner closes every want refusal
        ;; through, classes it: :outcome :abstained and no :failure-kind
        (is (= :abstained (:outcome d)) (pr-str d))
        (is (not (contains? d :failure-kind)))
        (is (= :want-execution/trial-store-unavailable (get-in d [:want-refusal :kind])))
        (is (= reason (get-in d [:want-refusal :refusal :reason])))
        (is (= as-of (get-in d [:want-refusal :system-as-of])))))))

(deftest a-wrong-answer-is-the-injury
  (testing "unparseable body"
    (let [d (thrown #(runner/want-test-history (store-opts (atom []) ["<html>"])))]
      (is (= :want-execution/trial-store-invalid (:failure-kind d)) (pr-str d))
      (is (not (contains? d :outcome)) "an injury, not an abstention")
      (is (= {:status :refused :reason :trial-read-unparseable :page 1} (:refusal d)))))
  (testing "a stuck cursor"
    (let [[a b] (map ->row edges)
          body (page-body [a b] "c1")
          d (thrown #(runner/want-test-history (store-opts (atom []) [body body])))]
      (is (= :want-execution/trial-store-invalid (:failure-kind d)))
      (is (= :trial-read-cursor-stuck (get-in d [:refusal :reason])))))
  (testing "a row whose id futon1b derived (2a refuses it)"
    (let [[a b c d] (map ->row edges)
          bad (assoc a :hx/id "hx:wm/pattern-trial:somepattern.somerow")
          data (thrown #(runner/want-test-history
                         (store-opts (atom []) [(page-body [bad b c d] nil)])))]
      (is (= :want-execution/trial-store-invalid (:failure-kind data)))
      (is (= {:status :refused :reason :edge-id-not-derived
              :id "hx:wm/pattern-trial:somepattern.somerow"}
             (:refusal data))))))

(deftest no-instant-on-the-selection-is-the-injury
  (let [urls (atom [])
        d (thrown #(runner/want-test-history
                    (dissoc (store-opts urls [live-empty-body]) :selection/decision-as-of)))]
    (is (= :want-execution/trial-store-invalid (:failure-kind d)))
    (is (= {:status :refused :reason :trial-read-without-instant} (:refusal d)))
    (is (empty? @urls) "nothing is read")))

(deftest both-sources-refuse
  (doseq [records [history-records []]]
    (let [urls (atom [])
          d (thrown #(runner/want-test-history
                      (assoc (store-opts urls [live-empty-body]) :test-history-records records)
                     ))]
      (is (= :want-execution/two-test-record-sources (:failure-kind d)) (pr-str d))
      (is (not (contains? d :outcome)))
      (is (empty? @urls)))))

(deftest an-invalid-switch-refuses
  (doseq [v [:yes "yes" "READ" true]]
    (let [d (thrown #(runner/want-test-history
                      (assoc (store-opts (atom []) [live-empty-body]) :pattern-trial-store v)
                     ))]
      (is (= :want-execution/pattern-trial-store-config-invalid (:failure-kind d)) (pr-str v))
      (is (= v (:value d)))
      (is (not (contains? d :outcome)))))
  (testing "from the env default"
    (let [opts (merge (store-opts (atom []) [live-empty-body])
                      (runner/pattern-trial-store-default
                       {runner/pattern-trial-store-env "yes"}))]
      (is (= :want-execution/pattern-trial-store-config-invalid
             (:failure-kind (thrown #(runner/want-test-history opts))))))))

(deftest run-want-selection-reads-at-the-retained-selections-instant
  ;; the wiring: the instant reaches the store read from the selection passed
  ;; to run-want-selection, and after-selection's opts do not gain the key
  (let [urls (atom [])
        seen (atom nil)
        selection {:decision-as-of "2026-12-08T06:00:00Z" :cascade-id :c}]
    (with-redefs [outer-select/validate-enactment-pin! (fn [_] {:selection-sha "fixture"})
                  runner/want-mission-inputs (fn [_ _] {})
                  runner/want-recruitment-inputs (fn [_] {})
                  runner/want-authoring-inputs (fn [_] {})]
      (let [d (thrown #(runner/run-want-selection
                        (-> (store-opts urls [live-empty-body])
                            (dissoc :selection/decision-as-of)
                            (assoc :want-execution-fn
                                   (fn [opts _]
                                     (reset! seen opts)
                                     (throw (ex-info "stop here" {::stop true})))))
                        selection))]
        (is (::stop d) (pr-str d))
        (is (= 1 (count @urls)))
        (is (str/includes? (first @urls) "system-as-of=2026-12-08T06%3A00%3A00Z"))
        (is (= "2026-12-08T06:00:00Z"
               (get-in @seen [:test-history-source :system-as-of])))
        (is (not (contains? @seen :selection/decision-as-of)))))))
