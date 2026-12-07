(ns futon2.aif.want-recruitment-inputs-test
  "PC-R2' b0-3: recruitment's inputs to want-execution/after-selection come
   from named sources: the reader contact the runtime builds, the search
   configuration the general run used, and the manifest and proposal
   directories. A missing one is a typed refusal. The replay tests run
   recorded recruitments from the 2026-12-03 general run
   (storage/cascade-live/concern-graphs/general-run) back through the real
   read-recruitment! with their recorded replies; see the fixture notes below."
  (:require [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.proposed-pattern-resolver :as proposed])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(defn- temp-dir [prefix]
  (str (Files/createTempDirectory prefix (make-array FileAttribute 0))))

(def fixture-dir "test/resources/wm/want-recruitment-replay")

(defn- fixture
  "One recorded run: its manifest and its mission's text at the commit whose
   sha256 equals the record's :mission-sha256."
  [dir target repo]
  {:target target :repo repo
   :mission-text (slurp (io/file fixture-dir dir "mission.md"))
   :recorded (edn/read-string (slurp (io/file fixture-dir dir "recruitment-manifest.edn")))})

;; recruitment-b9e7cf81bb344e68df0f2b0f50701174568d35bbc32a427701ea3a7f2361a7f2.edn,
;; mission at futon3 93ffc0ddb. 3 of its 13 recruited patterns are
;; session-turn-analysis candidates with no :flexiarg text (see below).
(def pattern-inference (fixture "pattern-inference" "M-pattern-inference-engine" "futon3"))

;; recruitment-41553bace2b092e5034e176af8cfea98bfd7d78a68b97d35996e33821a78f29f.edn,
;; mission at futon4 5d6b64f89; one of the 2 of 246 recorded recruitments whose
;; recruited patterns all resolve today.
(def essay-corpus (fixture "essay-corpus" "M-essay-corpus-substrate" "futon4"))

;; The two runs' recruited patterns: library files copied from futon3/library,
;; and each proposed one's candidate (one per file) from the proposal dirs.
(def fixture-library (str (io/file fixture-dir "library")))
(def fixture-proposals (str (io/file fixture-dir "proposals")))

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

(deftest the-search-probe-calls-the-configured-search
  (let [calls (atom [])
        reply (fn [results]
                (fn [argv stdin]
                  (swap! calls conj {:argv argv :stdin stdin})
                  {:exit 0 :err ""
                   :out (json/generate-string {:results [results]})}))
        opts (base-opts)]
    (testing "candidates found"
      (let [out (runner/want-search-probe
                 (assoc-in opts [:search :run]
                           (reply [{:pattern "p/a" :score 0.9 :pool "library" :because "x"}]))
                 "mission text")]
        (is (= :candidates (:status out)))
        (is (= ["p/a"] (:patterns out)))
        (is (= (:library-root opts)
               (second (drop-while #(not= "--library" %) (:argv (first @calls))))))
        (is (= ["mission text"] (:queries (json/parse-string (:stdin (first @calls)) true))))))
    (testing "an empty reply is named, not passed"
      (is (= :no-candidates
             (:status (runner/want-search-probe
                       (assoc-in opts [:search :run] (reply [])) "mission text")))))
    (testing "a refused configuration is refused before any call"
      (reset! calls [])
      (is (= :want-execution/search-config-unavailable
             (:failure-kind (refusal #(runner/want-search-probe
                                       (assoc-in opts [:search :script] "/nonexistent")
                                       "t")))))
      (is (empty? @calls)))))

;; ---------------------------------------------------------------------------
;; Replay through the real path

(def made-at "2026-12-03T23:00:00Z")

(defn- outer-selection [{:keys [target repo mission-text]}]
  (let [base {:cascade-id "outer/c1"
              :cascade-digest "outer-digest"
              :chosen-class {:id "chosen"}
              :selection {:selected {:target target}}}]
    (assoc base
           ;; publish! pins the source file's bytes, so the path must be a
           ;; readable file holding the text
           :selected-source {:path (let [f (io/file (temp-dir repo) (str target ".md"))]
                                     (spit f mission-text) (str f))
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
  [recorded]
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

(defn- replay-opts [{:keys [recorded mission-text]} contact]
  (let [opts (base-opts)]
    (merge opts
           {:run-id "run-A"
            :clock (constantly (java.time.Instant/parse "2026-12-03T23:47:51Z"))
            :read-mission-fn (fn [_ _] {:text mission-text})
            :pattern-library-root fixture-library
            :library-commit-fn (constantly "fixture-library")
            :recruitment {:reader-contact contact
                          :statements-raw-reply (get-in recorded [:statements :raw-reply])
                          :judgement-raw-reply (get-in recorded [:judgement :raw-reply])}
            :search (assoc (:search opts) :python "/usr/bin/env"
                           :proposal-dirs [fixture-proposals]
                           :run (recorded-search-run recorded))
            :author "fixture-author"
            :occurrence-square-answer-fn (fn [_] {:state :not-contacted})
            :target-reading-root (temp-dir "readings")
            :occurrence-square-root (temp-dir "squares")})))

(def no-reader (fn [_] (throw (ex-info "the reader must not be asked" {}))))

(defn- written-manifest [dir]
  (some->> (file-seq (io/file dir))
           (filter #(re-matches #"recruitment-.*\.edn" (.getName ^java.io.File %)))
           first slurp edn/read-string))

(defn- replay! [fx opts]
  (let [f (future (refusal #(runner/run-want-selection opts (outer-selection fx))))]
    (deref f 60000 ::timeout)))

(deftest recorded-recruitments-replay-through-the-real-path
  (doseq [{:keys [recorded target] :as fx} [pattern-inference essay-corpus]]
    (testing target
      (let [opts (replay-opts fx no-reader)
            d (replay! fx opts)
            m (written-manifest (:manifest-dir opts))]
        (is (not= ::timeout d))
        (is (= (get-in recorded [:record :mission-sha256]) (get-in m [:record :mission-sha256])))
        (is (seq (get-in recorded [:record :wants])))
        (is (= (mapv (juxt :row #(mapv :pattern (:recruited %))) (get-in recorded [:record :wants]))
               (mapv (juxt :row #(mapv :pattern (:recruited %))) (get-in m [:record :wants])))
            "the same rows recruit the same patterns as the recorded run")
        (is (= "猴-1" (get-in m [:reader :seat])))))))

(deftest an-unavailable-seat-is-a-typed-refusal-not-a-hang
  ;; designated-agent-answer-fn's answer when the seat is not invoke-ready
  (let [contact (fn [_] {:state :not-contacted :reason :designated-author-unavailable
                         :author "猴-1"})
        opts (update (replay-opts essay-corpus contact) :recruitment
                     dissoc :statements-raw-reply :judgement-raw-reply)
        d (replay! essay-corpus opts)]
    (is (not= ::timeout d))
    (is (keyword? (:failure-kind d)))
    (is (= :not-contacted (get-in (written-manifest (:manifest-dir opts))
                                  [:statements :reason])))))

(deftest recruited-turn-analysis-candidates-without-flexiarg-now-resolve
  ;; b0-6 (claude-27's ruling, option 1): because_search.py recruits
  ;; session-turn-analysis candidates that carry IF/HOWEVER/THEN/BECAUSE but
  ;; no :flexiarg (244 of 246 general-run recruitments, 897 distinct
  ;; patterns). Before b0-6 the resolver returned nil and publish refused
  ;; with :pattern-not-in-library; now the text is rendered from the fields
  ;; and the replay gets past publish to square authoring.
  (let [asked (atom [])
        opts (assoc (replay-opts pattern-inference no-reader)
                    :occurrence-square-answer-fn
                    (fn [req] (swap! asked conj req)
                      {:state :not-contacted :reason :designated-author-unavailable
                       :author "fixture-author"}))
        d (replay! pattern-inference opts)]
    (is (not= ::timeout d))
    (is (not= :want-execution/pattern-not-in-library (:failure-kind d)))
    (is (= :want-execution/occurrence-square-answer-invalid (:failure-kind d))
        "stops at the fixture author, after publish")
    (let [occurrences (mapcat :occurrences @asked)
          rendered (filter #(= :rendered-from-proposal-fields
                               (:text-origin (proposed/source [fixture-library [fixture-proposals]]
                                                              (:pattern %))))
                           occurrences)]
      (is (seq rendered) "some recruited pattern's text was rendered from its fields")
      (doseq [o rendered]
        (is (= (set ["IF" "HOWEVER" "THEN" "BECAUSE"]) (set (keys (:pattern-parts o))))
            (:pattern o))
        (is (= (:sha256 (proposed/source [fixture-library [fixture-proposals]] (:pattern o)))
               (:pattern-sha256 o))
            "the author is pinned to the rendered text's sha")))))

(deftest a-recruited-proposal-missing-a-field-is-refused-by-name
  ;; b0-6: the replay with one recruited proposal's HOWEVER blanked. The
  ;; recorded search still recruits it; the text cannot be rendered, and the
  ;; refusal names the field instead of reading as pattern-not-in-library.
  (let [dir (temp-dir "proposals-gap")
        files (sort (.listFiles (io/file fixture-proposals)))
        blanked (atom nil)]
    (doseq [^java.io.File f files]
      (let [data (json/parse-string (slurp f) true)
            c (first (:candidates data))
            gap? (and (nil? @blanked) (not (:flexiarg c)))]
        (when gap? (reset! blanked (:id c)))
        (spit (io/file dir (.getName f))
              (json/generate-string
               (cond-> data gap? (assoc-in [:candidates 0 :however] "  "))))))
    (let [opts (assoc-in (replay-opts pattern-inference no-reader)
                         [:search :proposal-dirs] [dir])
          d (replay! pattern-inference opts)]
      (is (string? @blanked))
      (is (= :want-execution/proposal-missing-however (:failure-kind d)) (pr-str d))
      (is (= @blanked (get-in d [:refusal :pattern])))
      (is (= [:however] (get-in d [:refusal :missing-fields]))))))

;; ---------------------------------------------------------------------------
;; b0-4: square authoring after the replayed recruitment.
;;
;; No recorded authoring reply exists to replay: Agency's job ledger
;; (/tmp/futon3c-invoke-jobs.edn and its journal, 2026-12-07) holds no
;; occurrence-square-authoring prompt or occurrence-square-maps-v2 answer, and
;; storage/wm-occurrence-squares keeps the published squares, not the raw
;; replies. So this pins only the unavailable-author case; the first real
;; click supplies the reply to pin.

(deftest an-unavailable-author-after-real-recruitment-is-a-typed-refusal
  (let [asked (atom [])
        contact (fn [req] (swap! asked conj req)
                  {:state :not-contacted :reason :designated-author-unavailable
                   :author "fixture-author"})
        d (replay! essay-corpus (assoc (replay-opts essay-corpus no-reader)
                                    :occurrence-square-answer-fn contact))]
    (is (not= ::timeout d))
    ;; repair! reports an unavailable author under :occurrence-square-answer-invalid
    ;; (pre-existing naming); the reason inside says which
    (is (= :want-execution/occurrence-square-answer-invalid (:failure-kind d)))
    (is (= :designated-author-unavailable
           (get-in d [:refusal :detail :answer :reason])))
    (is (seq @asked) "the real repair! reached the author contact")
    (is (= :occurrence-square-authoring (:kind (first @asked))))))
