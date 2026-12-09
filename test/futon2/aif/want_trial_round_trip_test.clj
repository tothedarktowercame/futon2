(ns futon2.aif.want-trial-round-trip-test
  "R12: one closed click's test result, written as trial edges and read back
  through the store branch of the REAL runner/want-test-history, changes the G
  the scorer gives the cascade on the next click.

  Real code on the path: want-click-trial/run-click-test! (reply stubbed via
  :ask-fn), pattern-trial-write/write-record-edges! (its :http-post stubbed),
  runner/run-want-selection, runner/want-test-history with
  :pattern-trial-store :read, pattern-trial-read/history-as-of (its :http-get
  stubbed through opts :pattern-trial-store/http-get), the edge fold, and
  want-reading-policies/policies with want-cascade-acceptance/score. The
  :want-execution-fn seam of run-want-selection does what after-selection
  does with the history (policies with (:test-history opts)) and stops the
  click there by throwing ::reached. The mission, recruitment and authoring
  input builders are stubbed; want-test-history is not.

  What stands in for futon1b: an atom of rows. The stubbed POST decodes the
  batch body as futon1b's parse-payload does and appends each item as a GET
  row (pattern-trial-write-test's private decode and ->get-row, reached by
  var), stamped with the stand-in's clock. The stubbed GET answers one page
  of the rows stamped at or before the URL's system-as-of, with no cursor.
  It does not check: futon1b's server-side id derivation or the penholder;
  batch semantics (each item its own transaction, per-item results; here
  every item is accepted and none is deduplicated, so a re-write is appended
  twice and the reader's own dedupe is what is tested); the real as-of index
  (here a string comparison of instants in one fixed format); paging and the
  page cap; type filtering (the atom holds only trial rows)."
  (:require [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.pattern-trial-write :as trial-write]
            [futon2.aif.pattern-trial-write-test]
            [futon2.aif.row-id :as row-id]
            [futon2.aif.want-click-trial :as click-trial]
            [futon2.aif.want-click-trial-test :as t3a]
            [futon2.aif.want-reading-policies :as reading-policies]
            [futon2.test-support.want-selection :as want-selection])
  (:import [java.net URLDecoder]
           [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(def decode @#'futon2.aif.pattern-trial-write-test/decode)
(def ->get-row @#'futon2.aif.pattern-trial-write-test/->get-row)

(def t-before "2026-12-09T00:30:00Z")
(def t-write "2026-12-09T01:00:00Z")
(def t-read "2026-12-09T02:00:00Z")

(defn- store []
  (atom {:clock t-write :rows []}))

(defn- http-post
  "The stand-in's POST: every item appended, stamped with the clock; every
  item answered ok."
  [store]
  (fn [_url req]
    (let [items (:hyperedges (decode (:body req)))
          at (:clock @store)]
      (swap! store update :rows into (map #(assoc (->get-row %) ::at at)) items)
      {:status 200
       :body (pr-str {:ok true :results (mapv (fn [i] {:ok true :hx/id (:hx/id i)}) items)})})))

(defn- as-of-of [url]
  (some-> (re-find #"system-as-of=([^&]+)" url) second (URLDecoder/decode "UTF-8")))

(defn- http-get
  "The stand-in's GET: one page, the rows stamped at or before system-as-of."
  [store urls]
  (fn [url _]
    (swap! urls conj url)
    (let [as-of (as-of-of url)
          rows (filterv #(<= (compare (::at %) as-of) 0) (:rows @store))]
      {:status 200
       :body (pr-str {:hyperedges (mapv #(dissoc % ::at) rows)
                      :count (count rows) :count-exact? false})})))

;; --- click 1: the test of the closed click (t3a's fixture run record) -----

(def row "M-test#48132f908621")

(def reply
  "test/one refuted on its row; test/two observed as unknown (an edge, no
  count), so the record has two edges."
  (json/generate-string
   {:tests [{:row-id row :pattern "test/one" :in-effect "yes" :predicted "seen"
             :observation "serve runs and the trouble is still there"
             :evidence [{:path "/fixture-repo/src/serve.clj"
                         :quote "the want is served by running the test sentence"}]}
            {:row-id row :pattern "test/two" :in-effect "unknown" :predicted "unknown"
             :observation "nothing has run" :reason "no click has reached this row"}]}))

(defn- click-test! [store]
  (let [dir (str (Files/createTempDirectory "round-trip-" (make-array FileAttribute 0)))]
    (click-trial/run-click-test!
     t3a/run-record
     {:reader-seat "猴-1" :author-seat "wm-author"
      :ask-fn (fn [_ _] {:status :ok :job-id "invoke-1796790000000-1-r0" :raw reply})
      :read-file (fn [p] (or (get t3a/files (str p)) (throw (ex-info "no such file" {:path p}))))
      :allowed-roots ["/fixture-repo"] :record-dir dir
      :write-opts {:http-post (http-post store) :base-url "http://store"}
      :now-fn (constantly t-write)})))

(defn- click-record [out]
  (:record (edn/read-string (slurp (:file out)))))

;; --- click 2: selection, scored through the real store branch -------------

(def text "# M-test\n\n- [ ] serve this want\n")

(def recruitment
  {:schema :wm/want-recruitment-v1 :target "M-test"
   :mission-sha256 (identity/sha256 (.getBytes ^String text "UTF-8"))
   :library-commit "fixture"
   :wants [{:row 3 :row-id row
            :recruited (mapv (fn [p] {:pattern p :relation "explains-why-open" :judgement "strong"
                                      :because "testing resolves it" :why "open" :test "run it"})
                             ["test/one" "test/two"])}]})

(def candidates {row [{:pattern "test/one" :pool "library"} {:pattern "test/two" :pool "library"}]})

(def cascade-a (row-id/cascade-id "M-test" [row]))

(defn- next-click
  "run-want-selection with the store read on, as of AS-OF. Returns
  {:history-out want-test-history's return, :G cascade A's G, :urls}."
  [store as-of]
  (let [urls (atom [])
        history-out (atom nil)
        real-history runner/want-test-history
        execution (fn [opts _]
                    (let [result (reading-policies/policies
                                  {:record recruitment :candidates candidates
                                   :test-history (:test-history opts)})]
                      (throw (ex-info "reached" {::reached result}))))
        opts (want-selection/opts {:run-id "round-trip" :want-execution-fn execution
                                   :pattern-trial-store :read
                                   :substrate-url "http://store"
                                   :pattern-trial-store/http-get (http-get store urls)
                                   :pattern-trial-store/sleep-fn (fn [_])})
        selection (assoc (:outer/selection opts) :decision-as-of as-of)]
    (with-redefs [runner/want-mission-inputs (fn [_ _] {})
                  runner/want-recruitment-inputs (fn [_] {})
                  runner/want-authoring-inputs (fn [_] {})
                  runner/want-test-history (fn [o] (let [r (real-history o)] (reset! history-out r) r))]
      (try (runner/run-want-selection opts selection)
           {:returned true}
           (catch clojure.lang.ExceptionInfo e
             (let [result (::reached (ex-data e))]
               (when-not result (throw e))
               {:history-out @history-out :urls @urls
                :G (some #(when (= cascade-a (:cascade-id %)) (get-in % [:score :G]))
                         (:policies result))}))))))

(def empty-g (delay (:G (next-click (store) t-read))))

(defn- show [label out]
  (println "want-trial-round-trip" label {:G (:G out) :empty-store-G @empty-g
                                           :history (get-in out [:history-out :test-history])}))

(deftest one-click-refutation-raises-the-next-click-G
  (let [s (store)
        out1 (click-test! s)
        out2 (next-click s t-read)
        source (get-in out2 [:history-out :test-history-source])]
    (show "after-click-1" out2)
    (testing "click 1 closes: answered, two edges in the store"
      (is (= :answered (:state out1)))
      (is (= 2 (:edges out1)))
      (is (= 2 (count (:rows @s)))))
    (testing "click 2 reads them as of a later instant through the store branch"
      (is (= :present (:status source)))
      (is (= :pattern-trial-store (:source source)))
      (is (= t-read (:system-as-of source)))
      (is (= 2 (:edges source)))
      (is (= [] (:incomplete-records source)))
      (is (every? #(str/includes? % "system-as-of=2026-12-09T02%3A00%3A00Z") (:urls out2)))
      (is (= {"test/one" {:stood 0 :refuted 1}} (get-in out2 [:history-out :test-history]))))
    (testing "the scorer's G for the cascade rises above its empty-store G"
      (is (= :present (get-in (next-click (store) t-read) [:history-out :test-history-source :status]))
          "an empty store is :present with zero edges")
      (is (> (:G out2) @empty-g)))))

(deftest bad-case-1-the-same-record-written-twice-counts-once
  (let [s (store)
        out1 (click-test! s)
        again (trial-write/write-record-edges! (click-record out1)
                                               {:http-post (http-post s) :base-url "http://store"})
        out2 (next-click s t-read)]
    (show "written-twice" out2)
    (is (= :ok (:status again)))
    (is (= 4 (count (:rows @s))) "the stand-in keeps both copies")
    (is (= 2 (count (set (map :hx/id (:rows @s))))) "same derived ids")
    (is (= {"test/one" {:stood 0 :refuted 1}} (get-in out2 [:history-out :test-history])))
    ;; two trials, as after one write: test/one refuted and test/two
    ;; not-testable (a trial with no count)
    (is (= 2 (get-in out2 [:history-out :test-history-source :trials])))
    (is (= (:G (next-click (doto (store) click-test!) t-read)) (:G out2))
        "the same G as after one write")))

(deftest bad-case-2-a-record-only-partly-in-the-store-is-left-out
  (let [s (store)
        out1 (click-test! s)
        _ (swap! s update :rows #(vec (take 1 %)))
        out2 (next-click s t-read)
        source (get-in out2 [:history-out :test-history-source])]
    (show "partial" out2)
    (is (= :present (:status source)))
    (is (= {} (get-in out2 [:history-out :test-history])))
    (is (= [{:record-hash (:record-hash (:write (edn/read-string (slurp (:file out1)))))
             :declared 2 :present 1}]
           (mapv #(select-keys % [:record-hash :declared :present]) (:incomplete-records source))))
    (is (= @empty-g (:G out2)))))

(deftest bad-case-3-an-instant-before-the-write-reads-nothing
  (let [s (store)
        _ (click-test! s)
        out2 (next-click s t-before)]
    (show "as-of-before-write" out2)
    (is (= t-before (get-in out2 [:history-out :test-history-source :system-as-of])))
    (is (= 0 (get-in out2 [:history-out :test-history-source :edges])))
    (is (= {} (get-in out2 [:history-out :test-history])))
    (is (= @empty-g (:G out2)))))
