(ns futon2.aif.want-recruitment-inputs-test
  "PC-R2' b0-3: recruitment's inputs to want-execution/after-selection come
   from named sources: the reader contact the runtime builds, the search
   configuration the general run used, and the manifest and proposal
   directories. A missing one is a typed refusal. The replay test runs a
   recorded recruitment (general run, 2026-12-03, M-pattern-inference-engine)
   back through the real read-recruitment! with its recorded replies."
  (:require [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.want-recruitment-reading :as recruitment])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(defn- temp-dir [prefix]
  (str (Files/createTempDirectory prefix (make-array FileAttribute 0))))

(def fixture-dir "test/resources/wm/want-recruitment-replay")
(def mission-text (slurp (io/file fixture-dir "M-pattern-inference-engine.md")))
(def recorded (edn/read-string (slurp (io/file fixture-dir "recruitment-manifest.edn"))))

(defn- base-opts []
  {:library-root (temp-dir "lib")
   :search {:python (str (io/file "scripts" "because_search.py"))
            :script (str (io/file "scripts" "because_search.py"))
            :proposal-dirs []
            :cache (temp-dir "cache")}
   :manifest-dir (temp-dir "manifests")
   :proposals-dir (temp-dir "proposals")})

(defn- refusal [f]
  (try (f) nil
       (catch clojure.lang.ExceptionInfo e (ex-data e))))

(deftest no-contact-and-no-builder-is-refused
  (is (= :want-execution/reader-contact-missing
         (:failure-kind (refusal #(runner/want-recruitment-inputs (base-opts)))))))

(deftest the-runtime-builder-is-called-with-the-reader-seat
  (let [asked (atom nil)
        contact (fn [_] {:state :not-contacted})
        out (runner/want-recruitment-inputs
             (assoc (base-opts) :want-recruitment-contact-builder
                    (fn [_ seat] (reset! asked seat) contact)))]
    (is (= "猴-1" @asked))
    (is (identical? contact (get-in out [:recruitment :reader-contact])))
    (is (= "猴-1" (get-in out [:recruitment :reader-seat])))))

(deftest search-uses-the-mission-inputs-library-root
  (let [opts (assoc (base-opts) :recruitment {:reader-contact (fn [_] nil)})
        out (runner/want-recruitment-inputs opts)]
    (is (= (:library-root opts) (get-in out [:search :library-root])))
    (is (= (:proposal-dirs out) (get-in out [:search :proposal-dirs])))))

(deftest a-missing-search-path-is-refused-by-name
  (let [opts (assoc (base-opts) :recruitment {:reader-contact (fn [_] nil)})]
    (testing "script"
      (let [d (refusal #(runner/want-recruitment-inputs
                         (assoc-in opts [:search :script] "/nonexistent/because_search.py")))]
        (is (= :want-execution/search-config-unavailable (:failure-kind d)))
        (is (= :script (:missing d)))))
    (testing "proposal directory"
      (let [d (refusal #(runner/want-recruitment-inputs
                         (assoc-in opts [:search :proposal-dirs] ["/nonexistent/proposals"])))]
        (is (= :proposal-dirs (:missing d)))))
    (testing "library root"
      (is (= :want-execution/library-root-missing
             (:failure-kind (refusal #(runner/want-recruitment-inputs
                                       (dissoc opts :library-root)))))))))

(deftest the-defaults-name-real-paths
  (doseq [k [:python :script]]
    (is (.exists (io/file (get runner/default-want-search k))) (str k)))
  (is (every? #(.isDirectory (io/file %)) (:proposal-dirs runner/default-want-search))))

;; ---------------------------------------------------------------------------
;; Replay through the real path

(def made-at "2026-12-03T23:00:00Z")

(defn- outer-selection []
  (let [base {:cascade-id "outer/c1"
              :cascade-digest "outer-digest"
              :chosen-class {:id "chosen"}
              :selection {:selected {:target "M-pattern-inference-engine"}}}]
    (assoc base
           :selected-source {:path "/code/futon3/holes/missions/M-pattern-inference-engine.md"
                             :sha256 (identity/sha256 mission-text)}
           :run-id "run-A"
           :completed-at made-at
           :enactment {:mode :implementation
                       :outer-cascade-id "outer/c1"
                       :selection-sha (outer-select/enactment-selection-sha base)})))

(defn- recorded-search-run
  "because_search.py replaced by the recorded candidates: a query is one of a
   kept statement's texts, answered with its row's recorded candidates. The
   recorded manifest keeps only a sha of each BECAUSE; the recruited ones'
   text is in the record, and check-want compares only those."
  []
  (let [row-of (into {} (for [s (get-in recorded [:statements :kept])
                              k [:why-open :why-close]
                              t ((juxt :text :general) (get s k))
                              :when t]
                          [t (:row s)]))
        because (into {} (for [w (get-in recorded [:record :wants])
                               r (:recruited w)]
                           [(:pattern r) (:because r)]))]
    (fn [_argv stdin]
      (let [q (first (get (json/parse-string stdin) "queries"))
            rows (get (:candidates recorded) (row-of q) [])]
        {:exit 0 :err ""
         :out (json/generate-string
               {:results [(mapv (fn [c] {:pattern (:pattern c) :score (:score c) :pool (:pool c)
                                         :because (get because (:pattern c)
                                                       (str "recorded sha " (:because-sha256 c)))})
                                rows)]})}))))

(defn- replay-opts [contact]
  (let [opts (base-opts)]
    (merge opts
           {:run-id "run-A"
            :clock (constantly (java.time.Instant/parse "2026-12-03T23:47:51Z"))
            :read-mission-fn (fn [_ _] {:text mission-text})
            :library-commit-fn (constantly "futon3 87489bc")
            :recruitment {:reader-contact contact
                          :statements-raw-reply (get-in recorded [:statements :raw-reply])
                          :judgement-raw-reply (get-in recorded [:judgement :raw-reply])}
            :search (assoc (:search opts) :python "/usr/bin/env"
                           :run (recorded-search-run))})))

(defn- written-manifest [dir]
  (some->> (file-seq (io/file dir))
           (filter #(re-matches #"recruitment-.*\.edn" (.getName ^java.io.File %)))
           first slurp edn/read-string))

(deftest a-recorded-recruitment-replays-through-the-real-path
  (let [opts (replay-opts (fn [_] (throw (ex-info "the reader must not be asked" {}))))
        captured (atom nil)
        real recruitment/read-recruitment!]
    (with-redefs [recruitment/read-recruitment! (fn [o] (let [r (real o)] (reset! captured r) r))]
      (try (runner/run-want-selection opts (outer-selection))
           (catch clojure.lang.ExceptionInfo _ nil)))
    (let [m (written-manifest (:manifest-dir opts))]
      (is (some? @captured) "read-recruitment! ran")
      (is (= (get-in recorded [:record :mission-sha256]) (get-in m [:record :mission-sha256])))
      (is (= (mapv (juxt :row #(mapv :pattern (:recruited %))) (get-in recorded [:record :wants]))
             (mapv (juxt :row #(mapv :pattern (:recruited %))) (get-in m [:record :wants])))
          "the same rows recruit the same patterns as the recorded run")
      (is (= "猴-1" (get-in m [:reader :seat]))))))

(deftest an-unavailable-seat-is-a-typed-refusal-not-a-hang
  ;; designated-agent-answer-fn's answer when the seat is not invoke-ready
  (let [contact (fn [_] {:state :not-contacted :reason :designated-author-unavailable
                         :author "猴-1"})
        opts (update (replay-opts contact) :recruitment
                     dissoc :statements-raw-reply :judgement-raw-reply)
        f (future (refusal #(runner/run-want-selection opts (outer-selection))))
        d (deref f 60000 ::timeout)]
    (is (not= ::timeout d))
    (is (keyword? (:failure-kind d)))
    (is (= :not-contacted (get-in (written-manifest (:manifest-dir opts))
                                  [:statements :reason])))))
