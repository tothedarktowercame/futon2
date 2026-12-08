(ns futon2.aif.want-click-trial-test
  (:require [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.pattern-belief :as pattern-belief]
            [futon2.aif.pattern-trial-edges :as edges]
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
