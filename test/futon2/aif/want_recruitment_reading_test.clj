(ns futon2.aif.want-recruitment-reading-test
  (:require [cheshire.core :as json]
            [clojure.edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.mission-hole-wants :as mhw]
            [futon2.aif.row-id :as row-id]
            [futon2.aif.want-recruitment :as recruitment]
            [futon2.aif.want-reading-policies :as policies]
            [futon2.aif.want-recruitment-reading :as reading]))

(def ^:private mission-text (slurp "test/resources/concern-graph/M-typed-memories.md"))
(def ^:private sealed (json/parse-string
                       (slurp "test/resources/want-recruitment/stop-3a-abductive-recruitment-M-typed-memories.json") true))
(def ^:private candidate-fixture (json/parse-string
                                  (slurp "test/resources/want-recruitment/stop-3a-candidates.json") true))

(def ^:private statements-reply
  {:wants
   (mapv (fn [[row label]]
           {:row row
            :why-open {:text (str label " why-open") :cite [row row]
                       :quote (nth (str/split-lines mission-text) (dec row))}
            :why-close {:text (str label " why-close") :cite [row row]
                        :quote (nth (str/split-lines mission-text) (dec row))}})
         [[86 "P1b"] [88 "P3"] [89 "P4"]])})

(defn- temp-dir []
  (str (java.nio.file.Files/createTempDirectory
        "want-recruitment-reading" (make-array java.nio.file.attribute.FileAttribute 0))))

(defn- sha256 [^String value]
  (let [digest (java.security.MessageDigest/getInstance "SHA-256")]
    (apply str (map #(format "%02x" %) (.digest digest (.getBytes value "UTF-8"))))))

(defn- search-stub [calls]
  (fn [text top]
    (swap! calls conj [text top])
    (get-in candidate-fixture [:candidates (keyword text)])))

(defn- search-all-stub
  "A :search-all-fn over the same fixture data as search-stub: one
   batched call, the same results per text."
  [calls]
  (fn [texts top]
    (swap! calls conj [(vec texts) top])
    (into {} (map (fn [text] [text (get-in candidate-fixture [:candidates (keyword text)])]))
          texts)))

(defn- opts [search-calls]
  {:target "M-typed-memories" :mission-text mission-text
   :source {:repo "futon3c" :path "holes/missions/M-typed-memories.md"
            :sha256 (sha256 mission-text)}
   :library-commit (:library-commit candidate-fixture)
   :reader-seat "猴-1" :search-fn (search-stub search-calls)
   :manifest-dir (temp-dir) :as-of "2026-12-03T00:00:00Z"})

(deftest two-contact-stages-pin-an-agreeing-replay
  (let [contacts (atom []) search-calls (atom [])
        replies [(json/generate-string statements-reply) (json/generate-string {:wants (:wants sealed)})]
        contact (fn [request]
                  (swap! contacts conj request)
                  {:seat "猴-1" :job-id (str "job-" (count @contacts)) :state "done"
                   :text (nth replies (dec (count @contacts)))})
        result (reading/read-recruitment! (assoc (opts search-calls) :reader-contact contact))
        record (get-in result [:manifest :record])
        contact-count (count @contacts) search-count (count @search-calls)]
    (is (:agrees? (recruitment/agrees-with-seal? record sealed)))
    (is (= 2 contact-count))
    (is (= 6 search-count))
    (is (= record (reading/replay (:path result))))
    (is (= contact-count (count @contacts)))
    (is (= search-count (count @search-calls)))
    (is (every? #(= "M-typed-memories" (:target %)) @contacts))
    (is (every? #(str/starts-with? (:prompt %) "Target: M-typed-memories") @contacts))
    (is (every? #(not (str/includes? (:prompt %) "Requisition:")) @contacts))))

(deftest raw-replies-use-the-same-route
  (let [search-calls (atom [])
        result (reading/read-recruitment!
                (assoc (opts search-calls)
                       :statements-raw-reply (json/generate-string statements-reply)
                       :judgement-raw-reply (json/generate-string {:wants (:wants sealed)})))
        record (get-in result [:manifest :record])]
    (is (:agrees? (recruitment/agrees-with-seal? record sealed)))
    (is (= 6 (count @search-calls)))
    (is (= record (reading/replay (:path result))))))

(deftest reader-and-search-failures-pin-partial-evidence
  (testing "no contact stops before search and judgement"
    (let [search-calls (atom []) result (reading/read-recruitment! (opts search-calls))]
      (is (= :not-contacted (get-in result [:manifest :statements :reason])))
      (is (empty? @search-calls))
      (is (false? (:agrees? (recruitment/agrees-with-seal?
                             (get-in result [:manifest :record]) sealed))))))
  (testing "missing search retains statements and skips judgement"
    (let [contacts (atom 0)
          contact (fn [_] (swap! contacts inc)
                    {:seat "猴-1" :job-id "statements" :state "done"
                     :text (json/generate-string statements-reply)})
          result (reading/read-recruitment!
                  (assoc (opts (atom [])) :reader-contact contact :search-fn nil))]
      (is (= 1 @contacts))
      (is (= :search-unavailable (get-in result [:manifest :candidates :reason])))
      (is (= 3 (count (get-in result [:manifest :statements :kept]))))))
  (testing "prose judgement retains statements and candidates"
    (let [contacts (atom 0) search-calls (atom [])
          contact (fn [_]
                    (swap! contacts inc)
                    {:seat "猴-1" :job-id (str @contacts) :state "done"
                     :text (if (= 1 @contacts) (json/generate-string statements-reply) "prose")})
          result (reading/read-recruitment! (assoc (opts search-calls) :reader-contact contact))]
      (is (= :reply-unparseable (get-in result [:manifest :judgement :reason])))
      (is (= 3 (count (get-in result [:manifest :statements :kept]))))
      (is (map? (get-in result [:manifest :candidates]))))))

(deftest bad-statement-is-dropped-but-its-sibling-still-searches
  (let [bad (assoc-in statements-reply [:wants 1 :why-open :quote] "one changed word")
        search-calls (atom [])
        result (reading/read-recruitment!
                (assoc (opts search-calls)
                       :statements-raw-reply (json/generate-string bad)
                       :judgement-raw-reply (json/generate-string {:wants []})))]
    (is (= 1 (count (get-in result [:manifest :statements :dropped]))))
    (is (= 5 (count @search-calls)))
    (is (some #(= "P3 why-close" (first %)) @search-calls))))

(deftest judgement-prompt-inlines-the-row-statements-and-regularity
  (let [rows [{:line 89 :text (nth (str/split-lines mission-text) 88)}]
        candidates {89 (get-in candidate-fixture [:candidates (keyword "P4 why-open")])}
        prompt (reading/judgement-prompt "M-typed-memories" rows
                                         (filterv #(= 89 (:row %)) (:wants statements-reply))
                                         candidates)
        prompt-1 (reading/statements-prompt "M-typed-memories" mission-text rows)]
    (is (str/starts-with? prompt "Target: M-typed-memories"))
    (is (str/starts-with? prompt-1 "Target: M-typed-memories"))
    (is (not (str/includes? prompt "Requisition:")))
    (is (not (str/includes? prompt-1 "Requisition:")))
    (is (str/includes? prompt "P4 records a real declare"))
    (is (str/includes? prompt "P4 why-open"))
    (is (str/includes? prompt "P4 why-close"))
    (is (str/includes? prompt "Declaration is what makes an edge witnessable"))))

(deftest prompts-carry-real-row-identities-instead-of-a-literal-example
  (let [rows [{:line 9 :text "- [ ] first"}
              {:line 11 :text "- [ ] second"}]
        statements (reading/statements-prompt "M-x" "one\ntwo" rows)
        judgement (reading/judgement-prompt "M-x" rows [] {})]
    (doseq [prompt [statements judgement]]
      (is (str/includes? prompt "OUTPUT ROW SKELETON"))
      (is (re-find #"\"row\"\s*:\s*9" prompt))
      (is (re-find #"\"row\"\s*:\s*11" prompt))
      (is (not (re-find #"\"row\"\s*:\s*86" prompt))))))

(deftest general-phrasing-is-searched-and-a-thin-draft-becomes-a-proposal-record
  (let [search-calls (atom []) proposals-dir (temp-dir)
        statements (update-in statements-reply [:wants 0 :why-open] assoc :general "P1b as a general rule")
        draft-text (str "@flexiarg m-typed-memories/facet-split-moves-edges\n"
                        "@title Facet refinement moves edges\n"
                        "+ IF: the corpus is append-only\n"
                        "+ HOWEVER: a split by editing bodies destroys provenance\n"
                        "+ THEN: split as a graph operation\n"
                        "+ BECAUSE: membership in revisable edges leaves bodies immutable\n"
                        "! conclusion: keep the row open until a split rewrites no memory\n")
        judgement {:wants [{:row 88 :recruited [] :thin true
                            :drafted {:id "m-typed-memories/facet-split-moves-edges" :text draft-text}}
                           {:row 86 :recruited [] :thin true :drafted {:id "x/y" :text "@flexiarg x/y\n+ IF: only this"}}]}
        result (reading/read-recruitment!
                (assoc (opts search-calls) :proposals-dir proposals-dir
                       :statements-raw-reply (json/generate-string statements)
                       :judgement-raw-reply (json/generate-string judgement)))
        written (get-in result [:manifest :proposals-written])
        record (json/parse-string (slurp (:path (first written))) true)
        candidate (first (:candidates record))]
    (testing "the general wording of a statement is searched beside its own wording"
      (is (= 7 (count @search-calls)))
      (is (some #(= "P1b as a general rule" (first %)) @search-calls)))
    (testing "only the complete draft is written, in the shape of a turn proposal"
      (is (= ["m-typed-memories/facet-split-moves-edges"] (mapv :id written)))
      (is (= (row-id/row-id "M-typed-memories" (nth (str/split-lines mission-text) 87))
             (:for record)))
      (is (not (str/includes? (:for record) "#row-")))
      (is (= "war-machine/猴-1" (:by record)))
      (is (= "Facet refinement moves edges" (:title candidate)))
      (is (= "membership in revisable edges leaves bodies immutable" (:because candidate)))
      (is (every? #(not (str/blank? (get candidate %))) [:if :however :then :because])))
    (testing "reading the same replies again later writes no second copy"
      (let [again (reading/read-recruitment!
                   (assoc (opts (atom [])) :proposals-dir proposals-dir
                          :as-of "2026-12-04T09:00:00Z"
                          :statements-raw-reply (json/generate-string statements)
                          :judgement-raw-reply (json/generate-string judgement)))]
        (is (= (mapv :path written)
               (mapv :path (get-in again [:manifest :proposals-written]))))
        (is (= 1 (count (.listFiles (io/file proposals-dir)))))
        (is (= "2026-12-03T00:00:00Z"
               (:at (json/parse-string (slurp (:path (first written))) true)))
            "the first writing stands")))
    (testing "without a proposals directory nothing is written"
      (is (= [] (get-in (reading/read-recruitment!
                         (assoc (opts (atom []))
                                :statements-raw-reply (json/generate-string statements)
                                :judgement-raw-reply (json/generate-string judgement)))
                        [:manifest :proposals-written]))))))

(deftest several-statement-readings-pool-their-candidates
  (let [search-calls (atom [])
        second-reading (update statements-reply :wants
                               (fn [wants] (mapv #(assoc-in % [:why-open :text] (str "second " (:row %))) wants)))
        result (reading/read-recruitment!
                (assoc (opts search-calls)
                       :statements-raw-replies [(json/generate-string statements-reply)
                                                (json/generate-string second-reading)
                                                "not json"]
                       :statements-job-ids ["job-a" "job-b" "job-c"]
                       :judgement-raw-reply (json/generate-string {:wants (:wants sealed)})))
        manifest (:manifest result)]
    (is (= 9 (count @search-calls)) "six statements from the first reading, three new wordings from the second")
    (is (= 6 (count (get-in manifest [:statements :kept]))))
    (is (= [nil nil :absent] (mapv :status (get-in manifest [:statements :readings]))))
    (is (= ["job-a" "job-b" "job-c"] (get-in manifest [:reader :job-ids])))
    (is (:agrees? (recruitment/agrees-with-seal? (:record manifest) sealed)))
    (testing "coverage separates what the run was shown from what it recruited"
      (let [coverage (recruitment/seal-coverage (:candidates manifest) (:record manifest) sealed)
            ;; the same three rows with nothing listed, keyed by the record
            ;; wants' row-ids (item 21 slice 3)
            hidden (recruitment/seal-coverage
                    (into {} (map (fn [w] [(:row-id w) []])) (:wants (:record manifest)))
                    (:record manifest) sealed)
            unjudged (recruitment/seal-coverage
                      (:candidates manifest)
                      (update (:record manifest) :wants #(vec (remove (comp #{86} :row) %)))
                      sealed)]
        (is (every? #(= (:sealed-strong %) (:shown %) (:recruited-of-shown %)) coverage))
        (is (every? #(and (empty? (:shown %)) (= (:sealed-strong %) (:not-shown %))) hidden))
        (is (= {:row 86 :sealed-strong (:sealed-strong (first (filter (comp #{86} :row) coverage)))
                :status :not-judged}
               (first (filter (comp #{86} :row) unjudged)))
            "a sealed row the record has no want for is not judged, not hidden")
        (is (= :row-id-absent
               (:status (first (recruitment/seal-coverage
                                (:candidates manifest)
                                (update (:record manifest) :wants
                                        #(mapv (fn [w] (dissoc w :row-id)) %))
                                sealed))))
            "a record written before row-ids says so, not an empty :shown")))))

(deftest manifest-records-what-was-searched
  (let [replies [(json/generate-string statements-reply)
                 (json/generate-string {:wants (:wants sealed)})]
        run (fn [extra]
              (let [n (atom 0)
                    contact (fn [_] (swap! n inc)
                              {:seat "猴-1" :job-id (str "job-" @n) :state "done"
                               :text (nth replies (dec @n))})]
                (reading/read-recruitment! (merge (opts (atom [])) {:reader-contact contact} extra))))
        described {:schema :wm/want-recruitment-searched-v1
                   :script-sha256 (sha256 "script") :library-root "/lib"
                   :proposal-dirs ["/p1" "/p2"]}
        with (run {:searched described})
        without (run {})]
    (is (= described (get-in with [:manifest :searched])))
    (is (= described (:searched (clojure.edn/read-string (slurp (:path with)))))
        "the description is in the file on disk")
    (is (= {:status :absent :reason :not-described}
           (get-in without [:manifest :searched])))))

;;; ------------------------------------------------------------------
;;; PC-C1h: the optional :search-all-fn batches one search call per
;;; recruitment without changing what the manifest records.

(deftest search-all-fn-one-call-same-record-and-candidates
  ;; (d): with a :search-all-fn over the same fixture data, the
  ;; manifest's :record and :candidates equal the per-text path's on
  ;; the same replies, and the all-fn was called exactly once.
  (let [per-text-calls (atom [])
        per-text (reading/read-recruitment!
                  (assoc (opts per-text-calls)
                         :statements-raw-reply (json/generate-string statements-reply)
                         :judgement-raw-reply (json/generate-string {:wants (:wants sealed)})))
        per-text-stub-calls (atom [])
        all-calls (atom [])
        batched (reading/read-recruitment!
                 (assoc (opts per-text-stub-calls)
                        :statements-raw-reply (json/generate-string statements-reply)
                        :judgement-raw-reply (json/generate-string {:wants (:wants sealed)})
                        :search-all-fn (search-all-stub all-calls)))]
    (is (= (get-in per-text [:manifest :record])
           (get-in batched [:manifest :record])))
    (is (= (get-in per-text [:manifest :candidates])
           (get-in batched [:manifest :candidates])))
    (is (= 1 (count @all-calls)) "one batched call for the whole recruitment")
    (is (= 6 (count (first (first @all-calls))))
        "the six distinct statement texts travelled in that one call")
    (is (empty? @per-text-stub-calls)
        "when both are given, :search-all-fn is used and :search-fn is not called")))

(deftest search-all-fn-throw-pins-search-unavailable
  ;; (e)
  (let [result (reading/read-recruitment!
                (assoc (opts (atom []))
                       :statements-raw-reply (json/generate-string statements-reply)
                       :judgement-raw-reply (json/generate-string {:wants (:wants sealed)})
                       :search-all-fn (fn [_ _] (throw (ex-info "search down"
                                                                {:reason :search-failed})))))]
    (is (= :search-unavailable (get-in result [:manifest :candidates :reason])))
    (is (= 3 (count (get-in result [:manifest :statements :kept])))
        "statements are retained, as on the per-text failure path")))

;;; ------------------------------------------------------------------
;;; Item 21 slice 1: two open rows with the same text share one row-id,
;;; and every want-row site keys by row-id (OPTIONS-wm.md, "what names a
;;; want row", option (a)), so recruitment refuses the mission.

(defn- dup-test-statements
  "A statements reply naming each of ROWS, quoting its own line."
  [text rows]
  (let [lines (vec (str/split-lines text))]
    {:wants (mapv (fn [row]
                    {:row row
                     :why-open {:text (str "row " row " why-open") :cite [row row]
                                :quote (nth lines (dec row))}
                     :why-close {:text (str "row " row " why-close") :cite [row row]
                                 :quote (nth lines (dec row))}})
                  rows)}))

(defn- dup-test-opts [text statements]
  {:target "M-dup" :mission-text text
   :source {:repo "futon2" :path "holes/missions/M-dup.md"
            :sha256 (sha256 text)}
   :reader-seat "猴-1" :search-fn (fn [_ _] [])
   :manifest-dir (temp-dir)
   :statements-raw-reply (json/generate-string statements)})

(deftest two-open-rows-with-the-same-text-are-refused
  (let [text (str "# M-dup\n\n"
                  "- [ ] the same want\n"
                  "- [ ] another want\n"
                  "- [ ] the same want\n")
        thrown (try
                 (reading/read-recruitment! (dup-test-opts text {:wants []}))
                 nil
                 (catch clojure.lang.ExceptionInfo e e))
        data (ex-data thrown)]
    (is (some? thrown) "the duplicate refuses before any reader contact")
    (is (= :duplicate-want-row-text (:kind data)))
    (is (= "M-dup" (:target data)))
    (is (= (row-id/row-id "M-dup" "- [ ] the same want") (:row-id data)))
    (is (= [3 5] (:lines data)) "the colliding lines are named as locators only")))

(deftest open-and-ticked-rows-with-the-same-text-are-not-refused
  ;; row-id/row-id strips the checkbox, so the open row at line 3 and the
  ;; ticked row at line 4 share one row-id; only open rows collide, so this
  ;; mission recruits the open row unchanged.
  (let [text (str "# M-dup\n\n"
                  "- [ ] the same want\n"
                  "- [x] the same want\n")
        result (reading/read-recruitment!
                (assoc (dup-test-opts text (dup-test-statements text [3]))
                       :judgement-raw-reply (json/generate-string
                                             {:wants [{:row 3 :recruited []}]})))
        record (get-in result [:manifest :record])]
    (is (= [3] (mapv :row (:wants record)))
        "only the open row becomes a want row")
    (is (= (row-id/row-id "M-dup" "- [ ] the same want")
           (get-in record [:wants 0 :row-id]))
        "the open row carries the row-id the ticked row's text would also hash to")))

(deftest distinct-open-rows-are-unchanged
  (let [text (str "# M-dup\n\n"
                  "- [ ] first want\n"
                  "- [x] done already\n"
                  "- [ ] second want\n")
        result (reading/read-recruitment!
                (assoc (dup-test-opts text (dup-test-statements text [3 5]))
                       :judgement-raw-reply (json/generate-string
                                             {:wants [{:row 3 :recruited []}
                                                      {:row 5 :recruited []}]})))
        record (get-in result [:manifest :record])]
    (is (= [3 5] (mapv :row (:wants record))))))

(deftest each-want-carries-its-rows-hole-id
  ;; item 21 slice 2: close joins a want on [target :hole/h…], so the record
  ;; carries the hole id checkbox-rows gives each open row, keyed by line
  (let [text (str "# M-dup\n\n"
                  "- [ ] first want\n"
                  "- [x] done already\n"
                  "- [ ] second want\n")
        ids (into {} (map (juxt :line :id)) (mhw/checkbox-rows "M-dup" text))
        result (reading/read-recruitment!
                (assoc (dup-test-opts text (dup-test-statements text [3 5]))
                       :judgement-raw-reply (json/generate-string
                                             {:wants [{:row 3 :recruited []}
                                                      {:row 5 :recruited []}]})))
        wants (get-in result [:manifest :record :wants])]
    (is (= [3 5] (mapv :row wants)))
    (is (= [(get ids 3) (get ids 5)] (mapv :hole-id wants))
        (pr-str (mapv #(select-keys % [:row :hole-id]) wants)))
    (is (every? string? (mapv :hole-id wants)))
    (is (not= (get ids 3) (get ids 5)))))

(deftest a-record-without-hole-ids-has-no-hole-id-key
  (let [checked (recruitment/check {:open-rows #{3} :candidates {}}
                                   {:wants [{:row 3 :recruited []}]})
        base {:target "M-x" :reader "r" :library-commit "l" :mission-sha256 "m"
              :checked checked :row-texts {3 "- [ ] a want"}}]
    (is (not (contains? (first (:wants (recruitment/record base))) :hole-id))
        "no supplied hole id: the key is absent, not nil")
    (is (not (contains? (first (:wants (recruitment/record
                                        (assoc base :hole-ids {4 "M-x#000000000000"}))))
                        :hole-id))
        "a hole id for another line is not attached")
    (is (= "M-x#abcdefabcdef"
           (:hole-id (first (:wants (recruitment/record
                                     (assoc base :hole-ids {3 "M-x#abcdefabcdef"})))))))))

(deftest manifest-candidates-are-keyed-by-row-id
  ;; item 21 slice 3: the manifest keys candidates by each want's row-id, no
  ;; key is a line number, and the policy step finds each row's pool by it
  (let [text (str "# M-dup\n\n"
                  "- [ ] first want\n"
                  "- [x] done already\n"
                  "- [ ] second want\n")
        found {"row 3" {:pattern "p/three" :score 1.0 :pool "library" :because "b3"}
               "row 5" {:pattern "p/five" :score 1.0 :pool "proposed" :because "b5"}}
        search (fn [t _] (vec (keep (fn [[k v]] (when (str/includes? t k) v)) found)))
        recruit (fn [row p b] {:row row :recruited [{:pattern p :relation "explains-why-open"
                                                     :judgement "strong" :because b
                                                     :why "w" :test "t"}]})
        result (reading/read-recruitment!
                (assoc (dup-test-opts text (dup-test-statements text [3 5]))
                       :search-fn search
                       :judgement-raw-reply (json/generate-string
                                             {:wants [(recruit 3 "p/three" "b3")
                                                      (recruit 5 "p/five" "b5")]})))
        {:keys [record candidates]} (:manifest result)
        row-ids (mapv :row-id (:wants record))]
    (is (= [3 5] (mapv :row (:wants record))))
    (is (= (set row-ids) (set (keys candidates))) (pr-str (keys candidates)))
    (is (not-any? integer? (keys candidates)))
    (is (= [(row-id/row-id "M-dup" "- [ ] first want")
            (row-id/row-id "M-dup" "- [ ] second want")]
           row-ids))
    (let [nodes (mapcat :nodes (:policies (policies/policies {:record record
                                                               :candidates candidates})))]
      (is (= {3 {:status :known :value "library"} 5 {:status :known :value "proposed"}}
             (into {} (map (juxt :row :pool)) nodes))
          "each row's pool is found by its row-id"))))

;; Item 21 slice 4: a proposal record's :for is its row's row-id, and an
;; earlier writing of the same draft for the same mission is not written again.

(def ^:private draft
  {:id "m-x/same-draft"
   :text (str "@flexiarg m-x/same-draft\n@title Same draft\n"
              "+ IF: a\n+ HOWEVER: b\n+ THEN: c\n+ BECAUSE: d\n! conclusion: e\n")})

(defn- proposals-for
  "Proposal records for thin wants drafted with DRAFT, through
  recruitment/record with ROW-TEXTS (line -> text) as read-recruitment! passes."
  [target row-texts]
  (let [record (recruitment/record
                {:target target :reader "猴-1" :library-commit "c" :mission-sha256 "s"
                 :checked {:wants (mapv (fn [row] {:row row :kept [] :thin true :drafted draft})
                                        (sort (keys row-texts)))}
                 :row-texts row-texts})]
    (reading/proposal-records {:target target :reader "猴-1" :as-of "2026-12-08T00:00:00Z"}
                              (:wants record))))

(defn- write! [dir records] (#'reading/write-proposals! dir records))

(defn- old-form-file! [dir name for-value]
  (spit (io/file dir name)
        (json/generate-string
         {:for for-value :by "war-machine/猴-1" :at "2026-12-03T00:00:00Z"
          :candidates [{:id (:id draft) :flexiarg (:text draft)}]})))

(defn- files [dir] (sort (map #(.getName ^java.io.File %) (.listFiles (io/file dir)))))

(deftest a-proposal-names-its-row-by-row-id-wherever-the-row-sits
  (let [text "- [ ] serve this want"
        [at-7] (proposals-for "M-x" {7 text})
        [at-8] (proposals-for "M-x" {8 text})]
    (is (= (row-id/row-id "M-x" text) (:for at-7)))
    (is (not (str/includes? (:for at-7) "#row-")))
    (is (= (:for at-7) (:for at-8)) "a line inserted above the row moves it, not its :for")
    (is (= (reading/proposal-file-name at-7) (reading/proposal-file-name at-8)))
    (is (str/includes? (get-in at-8 [:candidates 0 :context]) "acceptance row 8")
        "the line stays in :context as a locator")))

(deftest a-drafted-want-with-no-row-id-is-refused-not-named-by-line
  (let [out (reading/proposal-records {:target "M-x" :reader "猴-1" :as-of "t"}
                                      [{:row 9 :thin true :drafted draft}])]
    (is (= [{:refusal {:kind :proposal-row-id-absent :target "M-x" :row 9 :id (:id draft)}}] out))))

(deftest an-old-form-file-for-the-same-draft-and-mission-is-not-written-again
  (let [dir (temp-dir)
        _ (old-form-file! dir "turn-wm-000000000old.candidates.json" "M-x#row-5")
        {:keys [written unreadable]} (write! dir (proposals-for "M-x" {7 "- [ ] serve this want"}))]
    (is (= ["turn-wm-000000000old.candidates.json"] (files dir)) "no second file")
    (is (= [(.getCanonicalPath (io/file dir "turn-wm-000000000old.candidates.json"))]
           (mapv :path written)) "the returned path is the old file")
    (is (= [] unreadable))))

(deftest an-old-form-file-for-another-mission-does-not-hide-a-new-proposal
  (let [dir (temp-dir)
        _ (old-form-file! dir "turn-wm-000000000old.candidates.json" "M-other#row-5")
        records (proposals-for "M-x" {7 "- [ ] serve this want"})
        {:keys [written]} (write! dir records)]
    (is (= 2 (count (files dir))))
    (is (= [(.getCanonicalPath (io/file dir (reading/proposal-file-name (first records))))]
           (mapv :path written)))))

(deftest the-same-draft-for-two-rows-of-one-mission-is-two-proposals
  (let [dir (temp-dir)
        records (proposals-for "M-x" {7 "- [ ] one want" 9 "- [ ] another want"})
        first-write (write! dir records)
        again (write! dir records)]
    (is (= 2 (count records)))
    (is (= 2 (count (distinct (map :for records)))))
    (is (= 2 (count (files dir))))
    (is (= (:written first-write) (:written again)) "a rerun finds both and writes neither again")
    (is (= 2 (count (files dir))))))

(deftest an-unreadable-file-is-named-and-does-not-stop-the-write
  (let [dir (temp-dir)
        _ (spit (io/file dir "turn-wm-0000000000bad.candidates.json") "{not json")
        records (proposals-for "M-x" {7 "- [ ] serve this want"})
        {:keys [written unreadable]} (write! dir records)]
    (is (= [(.getCanonicalPath (io/file dir "turn-wm-0000000000bad.candidates.json"))] unreadable))
    (is (.isFile (io/file (:path (first written)))))
    (is (= 2 (count (files dir))))))
