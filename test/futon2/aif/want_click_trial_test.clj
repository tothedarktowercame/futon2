(ns futon2.aif.want-click-trial-test
  (:require [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.pattern-belief :as pattern-belief]
            [futon2.aif.pattern-trial-edges :as edges]
            [futon2.aif.pattern-trial-write :as trial-write]
            [futon2.aif.want-cascade-testing :as testing]
            [futon2.aif.want-click-trial :as sut]))

;; A test click's run record (see the header of the file), not a production
;; click: none has run.
(def run-record
  (edn/read-string (slurp "test/resources/wm/want-click-test/run-record.edn")))

(def mission-text (slurp "test/resources/wm/want-click-test/mission.md"))

(def mission-path (get-in run-record [:outer/selection :selected-source :path]))

(def row-id "M-test#48132f908621")

(def evidence-text
  "(defn serve [want] ;; the want is served by running the test sentence\n  (run want))\n")

(def files
  "What the injected read-file finds: the mission (at the click's path) and
   one repository file the reply quotes."
  {mission-path mission-text
   "/fixture-repo/src/serve.clj" evidence-text})

(defn- read-file [path]
  (or (get files (str path)) (throw (ex-info "no such file" {:path path}))))

(def reply
  (json/generate-string
   {:tests [{:row-id row-id :pattern "test/one" :in-effect "yes" :predicted "not-seen"
             :observation "serve runs the test sentence"
             :evidence [{:path "/fixture-repo/src/serve.clj"
                         :quote "the want is served by running the test sentence"}]}
            {:row-id row-id :pattern "test/two" :in-effect "unknown" :predicted "unknown"
             :observation "nothing has run" :reason "no click has reached this row"}
            ;; named by line only: dropped :not-a-node, gives no edge
            {:line 3 :pattern "test/one" :in-effect "yes" :predicted "seen"
             :observation "x" :evidence []}]}))

(def reply-meta
  {:job-id "invoke-1796709885622-48387-9114f09d" :reader-seat "猴-1"
   :raw-sha256 (identity/sha256 reply) :author-seat "wm-author"})

(defn- inputs [] (sut/test-inputs run-record))

(deftest the-chain-from-a-run-record-to-a-history
  (let [in (inputs)
        _ (is (= {:status :ok :run-id "probe-3a" :target "M-test"
                  :cascade-id "M-test#c-882df47f8b1c"
                  :mission {:path mission-path
                            :sha256 "a08d498cc655f58f46cd2a07b405062ef8c5890827e6b8b545e0c5143e60d23f"}}
                 (dissoc in :cascade)))
        _ (is (= (get-in run-record [:want-selection :after-selection :entry :action :nodes])
                 (get-in in [:cascade :nodes])))
        prompt (testing/test-prompt (:target in) (:cascade in) (get-in in [:mission :path]))
        _ (testing "the prompt names each node's row-id and pattern"
            (doseq [{:keys [row-id pattern]} (get-in in [:cascade :nodes])]
              (is (str/includes? prompt (str "\"row-id\" : \"" row-id "\"")) row-id)
              (is (str/includes? prompt (str "\"pattern\" : \"" pattern "\"")) pattern)))
        text (sut/mission-text-at in read-file)
        _ (is (= {:status :ok :text mission-text} text))
        checked (testing/check-test-reply
                 (:cascade in) reply
                 (sut/check-options in (:text text) read-file ["/fixture-repo"]))
        _ (is (= [["test/one" "stood"] ["test/two" "not-testable"]]
                 (mapv (juxt :pattern :outcome) (:kept checked))))
        _ (is (= [:not-a-node] (mapv :reason (:dropped checked))))
        record (sut/trial-record in reply-meta checked)
        _ (is (= {:target "M-test" :cascade-id "M-test#c-882df47f8b1c" :run-id "probe-3a"
                  :job-id "invoke-1796709885622-48387-9114f09d" :reader-seat "猴-1"
                  :raw-sha256 (identity/sha256 reply)
                  :mission-sha256 "a08d498cc655f58f46cd2a07b405062ef8c5890827e6b8b545e0c5143e60d23f"
                  :status :checked}
                 (dissoc record :kept :dropped)))
        es (edges/record->edges record)
        _ (is (= [["test/one" row-id] ["test/two" row-id]] (mapv :endpoints es)))
        out (edges/history-of-edges es)]
    ;; the history counts stood and refuted; test/two's not-testable trial is
    ;; held by the fold (:trials 2) and adds no count
    (is (= {:history {"test/one" {:stood 1 :refuted 0}}
            :trials 2
            :record-hashes #{(pattern-belief/record-id record)}
            ;; changed assertion (3b commit 1): :incomplete [] added
            :incomplete []}
           out))))

(deftest test-inputs-refusals
  (let [nodes-path [:want-selection :after-selection :entry :action :nodes]]
    (is (= {:status :refused :reason :not-a-want-click}
           (sut/test-inputs (dissoc run-record :want-selection))))
    (is (= {:status :refused :reason :not-a-want-click} (sut/test-inputs "not a record")))
    (is (= {:status :refused :reason :no-run-id}
           (sut/test-inputs (dissoc run-record :run/id))))
    (is (= {:status :refused :reason :no-nodes}
           (sut/test-inputs (assoc-in run-record nodes-path []))))
    (testing "a node named by its line only"
      (is (= {:status :refused :reason :node-without-row-id :node 1}
             (sut/test-inputs (update-in run-record (conj nodes-path 1) dissoc :row-id)))))
    (is (= {:status :refused :reason :no-mission-source}
           (sut/test-inputs (update run-record :outer/selection dissoc :selected-source))))))

(deftest mission-text-refusals
  (let [in (inputs)
        edited (str mission-text "- [ ] a row added after the click\n")]
    (is (= {:status :refused :reason :mission-changed-since-click
            :recorded (get-in in [:mission :sha256]) :found (identity/sha256 edited)}
           (sut/mission-text-at in (constantly edited))))
    (is (= {:status :refused :reason :mission-unreadable :path mission-path}
           (sut/mission-text-at in (fn [_] (throw (ex-info "gone" {}))))))))

(deftest trial-record-refusals
  (let [in (inputs)
        checked {:kept [] :dropped []}]
    (is (= {:status :refused :reason :record-without-job-time :job-id "job-7"}
           (sut/trial-record in (assoc reply-meta :job-id "job-7") checked)))
    (is (= {:status :refused :reason :reader-is-the-author :reader-seat "wm-author"}
           (sut/trial-record in (assoc reply-meta :reader-seat "wm-author") checked)))
    (testing "no author given: any reader"
      (is (= "猴-1" (:reader-seat (sut/trial-record in (dissoc reply-meta :author-seat) checked))))
      (is (= "wm-author"
             (:reader-seat (sut/trial-record in (-> reply-meta (dissoc :author-seat)
                                                     (assoc :reader-seat "wm-author"))
                                             checked)))))
    (is (= {:status :refused :reason :record-defect :defect {:reason :no-raw-sha256}}
           (sut/trial-record in (dissoc reply-meta :raw-sha256) checked)))))

(deftest a-reply-with-every-entry-dropped-is-a-record-with-no-edge
  (let [in (inputs)
        all-dropped (json/generate-string
                     {:tests [{:line 3 :pattern "test/one" :in-effect "yes" :predicted "seen"
                               :observation "x" :evidence []}]})
        checked (testing/check-test-reply
                 (:cascade in) all-dropped
                 (sut/check-options in mission-text read-file ["/fixture-repo"]))
        record (sut/trial-record in (assoc reply-meta :raw-sha256 (identity/sha256 all-dropped))
                                 checked)]
    (is (= [] (:kept record)))
    (is (= [:not-a-node] (mapv :reason (:dropped record))))
    (is (= :checked (:status record)))
    (is (= [] (edges/record->edges record))))
  (testing "an unparseable reply keeps the checker's status"
    (let [in (inputs)
          checked (testing/check-test-reply (:cascade in) "no json here" {})
          record (sut/trial-record in (assoc reply-meta :raw-sha256 (identity/sha256 "no json here"))
                                   checked)]
      (is (= :unparseable (:status record)))
      (is (= [] (edges/record->edges record))))))

;; ---------------------------------------------------------------------------
;; run-click-test! (step 3c-i): the seat call and the store write injected.

(defn- temp-dir []
  (str (java.nio.file.Files/createTempDirectory
        "click-test-" (make-array java.nio.file.attribute.FileAttribute 0))))

(defn- answers
  "An ask-fn answering REPLIES in turn (a string is a reply with job id
   invoke-<1000+i>-r<i>, a map is returned as it is); records each call."
  [calls replies]
  (fn [seat prompt]
    (let [i (count @calls)]
      (swap! calls conj {:seat seat :prompt prompt})
      (let [r (nth replies i)]
        (if (string? r)
          {:status :ok :job-id (str "invoke-" (+ 1000 i) "-r" i) :raw r}
          r)))))

(defn- writes [calls result]
  (fn [record opts] (swap! calls conj {:record record :opts opts}) (result record)))

(defn- click-test! [dir asks writes* & {:as more}]
  (sut/run-click-test! run-record (merge {:reader-seat "猴-1" :author-seat "wm-author"
                                          :ask-fn asks :read-file read-file
                                          :allowed-roots ["/fixture-repo"] :record-dir dir
                                          :write-edges-fn writes* :write-opts {:base-url "http://store"}
                                          :now-fn (constantly "2026-12-08T07:00:00Z")}
                                         more)))

(defn- click-file [dir] (java.io.File. ^String dir "probe-3a.edn"))
(defn- read-click-file [dir] (edn/read-string (slurp (click-file dir))))

(defn- ok-write [record] {:status :ok :edges (count (edges/record->edges record)) :posted? true})

(defn- expected-record [reply job-id]
  (let [in (inputs)]
    (sut/trial-record in {:job-id job-id :reader-seat "猴-1" :raw-sha256 (identity/sha256 reply)
                          :author-seat "wm-author"}
                      (testing/check-test-reply
                       (:cascade in) reply (sut/check-options in mission-text read-file ["/fixture-repo"])))))

(deftest the-whole-path-ends-answered
  (let [dir (temp-dir) asked (atom []) wrote (atom [])
        out (click-test! dir (answers asked [reply]) (writes wrote ok-write))
        file (read-click-file dir)
        record (expected-record reply "invoke-1000-r0")]
    (is (= {:status :ok :state :answered :file (.getPath (click-file dir)) :edges 2} out))
    (is (= 1 (count @asked)))
    (is (= "猴-1" (:seat (first @asked))))
    (is (= (testing/test-prompt "M-test" (:cascade (inputs)) mission-path) (:prompt (first @asked))))
    (is (= [{:record record :opts {:base-url "http://store"}}] @wrote))
    (is (= {:schema :wm/click-test-v1 :run-id "probe-3a" :reader-seat "猴-1"
            :at "2026-12-08T07:00:00Z" :state :answered :state-at "2026-12-08T07:00:00Z"
            :asks [{:job-id "invoke-1000-r0" :raw reply :raw-sha256 (identity/sha256 reply)}]
            :record record
            :write {:status :ok :edges 2 :posted? true}}
           file))))

(deftest a-second-run-asks-nothing-and-leaves-the-file
  (let [dir (temp-dir) asked (atom []) wrote (atom [])
        _ (click-test! dir (answers asked [reply]) (writes wrote ok-write))
        before (java.nio.file.Files/readAllBytes (.toPath (click-file dir)))
        out (click-test! dir (answers asked [reply reply]) (writes wrote ok-write))]
    (is (= {:status :refused :reason :click-test-already-started
            :file (.getPath (click-file dir)) :state :answered}
           out))
    (is (= 1 (count @asked)))
    (is (= 1 (count @wrote)))
    (is (java.util.Arrays/equals before (java.nio.file.Files/readAllBytes (.toPath (click-file dir)))))))

(deftest nothing-is-asked-before-the-mission-or-the-reader-is-right
  (testing "the mission changed since the click"
    (let [dir (temp-dir) asked (atom []) wrote (atom [])
          edited (str mission-text "- [ ] a row added after the click\n")
          out (click-test! dir (answers asked [reply]) (writes wrote ok-write)
                    :read-file (fn [p] (if (= p mission-path) edited (read-file p))))
          file (read-click-file dir)]
      (is (= :not-asked (:state file) (:state out)))
      (is (= :mission-changed-since-click (:reason out) (get-in file [:refusal :reason])))
      (is (= [] @asked))
      (is (= [] @wrote))))
  (testing "the reader is the click's author"
    (let [dir (temp-dir) asked (atom []) wrote (atom [])
          out (click-test! dir (answers asked [reply]) (writes wrote ok-write) :author-seat "猴-1")]
      (is (= {:status :refused :reason :reader-is-the-author :reader-seat "猴-1"
              :state :not-asked :file (.getPath (click-file dir))}
             out))
      (is (= :not-asked (:state (read-click-file dir))))
      (is (= [] @asked))
      (is (= [] @wrote)))))

(deftest an-ask-that-gets-no-reply
  (let [dir (temp-dir) asked (atom []) wrote (atom [])
        out (click-test! dir (answers asked [{:status :refused :reason :seat-job-timeout}])
                  (writes wrote ok-write))
        file (read-click-file dir)]
    (is (= {:status :refused :reason :seat-job-timeout :state :no-reply
            :file (.getPath (click-file dir))}
           out))
    (is (= :no-reply (:state file)))
    (is (= {:status :refused :reason :seat-job-timeout} (:refusal file)))
    (is (= 1 (count @asked)))
    (is (= [] @wrote)))
  (testing "an ask-fn that throws is a refusal, not a throw"
    (let [dir (temp-dir) wrote (atom [])
          out (click-test! dir (fn [_ _] (throw (ex-info "agency down" {}))) (writes wrote ok-write))]
      (is (= {:status :refused :reason :ask-failed :message "agency down"
              :state :no-reply :file (.getPath (click-file dir))}
             out))
      (is (= [] @wrote)))))

(deftest one-format-correction-round
  (testing "unparseable, then parseable: the record is the second reply's"
    (let [dir (temp-dir) asked (atom []) wrote (atom [])
          out (click-test! dir (answers asked ["no json here" reply]) (writes wrote ok-write))
          file (read-click-file dir)]
      (is (= :ok (:status out)))
      (is (= 2 (count @asked)))
      (is (str/ends-with? (:prompt (second @asked)) sut/format-correction))
      (is (= [{:job-id "invoke-1000-r0" :raw "no json here" :raw-sha256 (identity/sha256 "no json here")}
              {:job-id "invoke-1001-r1" :raw reply :raw-sha256 (identity/sha256 reply) :format-correction true}]
             (:asks file)))
      (is (= (expected-record reply "invoke-1001-r1") (:record file)))
      (is (= "invoke-1001-r1" (get-in (first @wrote) [:record :job-id])))))
  (testing "unparseable twice: a record with :status :unparseable and no edge"
    (let [dir (temp-dir) asked (atom []) posted (atom [])
          out (click-test! dir (answers asked ["no json here" "still none"])
                    trial-write/write-record-edges!
                    :write-opts {:http-post (fn [& args] (swap! posted conj args) {:status 500})})
          file (read-click-file dir)]
      (is (= {:status :ok :state :answered :file (.getPath (click-file dir)) :edges 0} out))
      (is (= 2 (count @asked)))
      (is (= :unparseable (get-in file [:record :status])))
      (is (= "invoke-1001-r1" (get-in file [:record :job-id])))
      (is (= {:status :ok :edges 0 :posted? false} (:write file)))
      (is (= [] @posted)))))

(deftest a-partial-write-is-kept-in-the-file
  (let [dir (temp-dir) asked (atom []) wrote (atom [])
        partial {:status :refused :reason :trial-write-partial :written ["a"] :failed [{:id "b" :error "x"}]}
        out (click-test! dir (answers asked [reply]) (writes wrote (constantly partial)))
        file (read-click-file dir)]
    (is (= (assoc partial :state :answered :file (.getPath (click-file dir))) out))
    (is (= :answered (:state file)))
    (is (= (expected-record reply "invoke-1000-r0") (:record file)))
    (is (= partial (:write file)))))

(deftest not-a-want-click-writes-no-file
  (let [dir (temp-dir) asked (atom [])]
    (is (= {:status :refused :reason :not-a-want-click}
           (sut/run-click-test! (dissoc run-record :want-selection)
                                {:reader-seat "猴-1" :ask-fn (answers asked [reply]) :record-dir dir})))
    (is (= [] (vec (.list (java.io.File. ^String dir)))))
    (is (= [] @asked))))

;; ---------------------------------------------------------------------------
;; Tie then test, slice 2: a click that stopped :want-tie-at-minimum is asked
;; once over the union of its tied cascades' nodes, and its kept entries
;; become one trial record per tied cascade.

(def ^:private row-two "M-test#9a1c0e2b5d77")

(defn- tie-node [row-id row pattern]
  {:pool {:status :known :value "library"} :why "open" :judgement "strong"
   :row-id row-id :relation "explains-why-open" :because "testing resolves it"
   :test "run it" :row row :pattern pattern})

(def ^:private cascade-a "M-test#c-aaaaaaaaaaaa")
(def ^:private cascade-b "M-test#c-bbbbbbbbbbbb")

(def ^:private tied-cascades
  "Two tied cascades that share the node [row-two test/shared]."
  [{:cascade-id cascade-a :nodes [(tie-node row-id 3 "test/one") (tie-node row-two 4 "test/shared")]}
   {:cascade-id cascade-b :nodes [(tie-node row-id 3 "test/two") (tie-node row-two 4 "test/shared")]}])

(def ^:private tied-run-record
  (assoc run-record :want-selection
         {:schema :wm/want-selection-v1 :selection-id "outer-selection/x" :validated? false
          :after-selection {:status :refused :entry nil
                            :refusal {:kind :want-tie-at-minimum
                                      :tied-cascade-ids [cascade-a cascade-b]
                                      :G 0.95 :unrefused 2 :target "M-test"
                                      :tied-cascades tied-cascades
                                      :test-history-source {:status :absent}}
                            :policy-ids [cascade-a cascade-b]}}))

(def ^:private tied-reply
  (json/generate-string
   {:tests [{:row-id row-id :pattern "test/one" :in-effect "yes" :predicted "not-seen"
             :observation "serve runs the test sentence"
             :evidence [{:path "/fixture-repo/src/serve.clj"
                         :quote "the want is served by running the test sentence"}]}
            {:row-id row-id :pattern "test/two" :in-effect "unknown" :predicted "unknown"
             :observation "nothing has run" :reason "no click has reached this row"}
            {:row-id row-two :pattern "test/shared" :in-effect "yes" :predicted "seen"
             :observation "the trouble remains"
             :evidence [{:path "/fixture-repo/src/serve.clj"
                         :quote "the want is served by running the test sentence"}]}
            ;; a row of neither cascade: dropped :not-a-node, as today
            {:row-id "M-test#000000000000" :pattern "test/one" :in-effect "yes" :predicted "seen"
             :observation "x" :evidence []}]}))

(defn- tied-click! [dir asks writes* & {:as more}]
  (sut/run-click-test! tied-run-record
                       (merge {:reader-seat "猴-1" :author-seat "wm-author"
                               :ask-fn asks :read-file read-file
                               :allowed-roots ["/fixture-repo"] :record-dir dir
                               :write-edges-fn writes* :write-opts {:base-url "http://store"}
                               :now-fn (constantly "2026-12-08T07:00:00Z")}
                              more)))

(deftest a-tied-record-gives-test-inputs-over-the-union
  (let [in (sut/test-inputs tied-run-record)]
    (is (= {:status :ok :tied? true :run-id "probe-3a" :target "M-test"
            :cascades tied-cascades
            :cascade {:nodes [(tie-node row-id 3 "test/one") (tie-node row-two 4 "test/shared")
                              (tie-node row-id 3 "test/two")]}
            :mission (select-keys (get-in run-record [:outer/selection :selected-source])
                                  [:path :sha256])}
           in)
        "the shared [row-id pattern] node is in the union once"))
  (testing "a tie refusal from before :tied-cascades were kept"
    (is (= {:status :refused :reason :tied-without-nodes}
           (sut/test-inputs (update-in tied-run-record [:want-selection :after-selection :refusal]
                                       dissoc :tied-cascades :target))))
    (is (= {:status :refused :reason :tied-without-nodes}
           (sut/test-inputs (assoc-in tied-run-record
                                      [:want-selection :after-selection :refusal :tied-cascades] [])))))
  (testing "a tied node without a row-id"
    (is (= {:status :refused :reason :node-without-row-id :cascade 1 :node 0}
           (sut/test-inputs (update-in tied-run-record
                                       [:want-selection :after-selection :refusal :tied-cascades 1 :nodes 0]
                                       dissoc :row-id)))))
  (testing "any other refusal is still not a want click"
    (is (= {:status :refused :reason :not-a-want-click}
           (sut/test-inputs (assoc-in tied-run-record [:want-selection :after-selection :refusal :kind]
                                      :no-want-served))))))

(deftest a-tied-click-is-asked-once-and-gives-one-record-per-cascade
  (let [dir (temp-dir) asked (atom []) wrote (atom [])
        out (tied-click! dir (answers asked [tied-reply]) (writes wrote ok-write))
        file (read-click-file dir)
        in (sut/test-inputs tied-run-record)
        [ra rb] (:records file)]
    (is (= 1 (count @asked)) "one ask for the tie")
    (is (= (testing/test-prompt "M-test" (:cascade in) mission-path) (:prompt (first @asked))))
    (is (= {:status :ok :state :answered :file (.getPath (click-file dir)) :edges 4} out))
    (is (= :answered (:state file)))
    (is (not (contains? file :record)))
    (is (not (contains? file :write)))
    (is (= [cascade-a cascade-b] (mapv :cascade-id (:records file))) "the :tied-cascades order")
    (is (= [[row-id "test/one"] [row-two "test/shared"]] (mapv (juxt :row-id :pattern) (:kept ra))))
    (is (= [[row-id "test/two"] [row-two "test/shared"]] (mapv (juxt :row-id :pattern) (:kept rb))))
    (is (= [:not-a-node :not-a-node] (mapv (comp :reason first :dropped) [ra rb]))
        "a row of neither cascade is dropped as today, and kept in view on each record")
    (is (every? #(= "invoke-1000-r0" (:job-id %)) (:records file)))
    (is (= (mapv :record @wrote) (:records file)) "every record written, in order")
    (is (= [{:status :ok :edges 2 :posted? true} {:status :ok :edges 2 :posted? true}] (:writes file)))
    (testing "the shared node is in both records and the fold counts it once"
      (let [h (edges/history-of-edges (vec (mapcat edges/record->edges (:records file))))]
        (is (= {"test/one" {:stood 1 :refuted 0} "test/shared" {:stood 0 :refuted 1}} (:history h)))
        (is (= 3 (:trials h)))))))

(deftest one-of-two-tied-writes-refusing-keeps-both-results
  (let [dir (temp-dir) asked (atom []) wrote (atom [])
        refusal {:status :refused :reason :trial-write-timeout :edges 2}
        out (tied-click! dir (answers asked [tied-reply])
                         (writes wrote (fn [record] (if (= cascade-a (:cascade-id record))
                                                      refusal
                                                      (ok-write record)))))
        file (read-click-file dir)
        results [refusal {:status :ok :edges 2 :posted? true}]]
    (is (= 2 (count @wrote)) "the second write is attempted after the first refused")
    (is (= {:status :refused :reason :tied-writes-refused :writes results
            :state :answered :file (.getPath (click-file dir))}
           out))
    (is (= :answered (:state file)))
    (is (= results (:writes file)))
    (is (= 2 (count (:records file))))))

(deftest a-tied-trial-record-refusal-stops-before-any-write
  (let [dir (temp-dir) asked (atom []) wrote (atom [])
        out (tied-click! dir (answers asked [tied-reply]) (writes wrote ok-write)
                         :author-seat "猴-1" :reader-seat "猴-2"
                         :ask-fn (fn [_ _] {:status :ok :job-id "job-without-time" :raw tied-reply}))]
    (is (= :record-refused (:state out)))
    (is (= :record-without-job-time (:reason out)))
    (is (= cascade-a (:cascade-id out)))
    (is (= [] @wrote))))
