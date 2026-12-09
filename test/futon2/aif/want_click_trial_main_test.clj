(ns futon2.aif.want-click-trial-main-test
  (:require [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.want-click-trial-main :as sut]
            [futon2.data-paths :as data-paths]))

;; Every outside call is stubbed: no seat is asked, nothing is posted.

(def run-record-path "test/resources/wm/want-click-test/run-record.edn")

(def run-record (edn/read-string (slurp run-record-path)))

(def mission-path (get-in run-record [:outer/selection :selected-source :path]))

(def mission-text (slurp "test/resources/wm/want-click-test/mission.md"))

(defn- temp-dir []
  (let [d (io/file (System/getProperty "java.io.tmpdir")
                   (str "want-click-trial-main-" (System/nanoTime)))]
    (.getPath d)))

(def done-job-id "invoke-1796709885622-48387-9114f09d")

(defn- stub-asker
  "An ask-fn over the real wrapper with dispatch!/poll! stubbed; CALLS
   collects each dispatch's arguments."
  [calls poll-result & {:keys [dispatch-result dispatch-throws poll-throws]}]
  (sut/ask-fn
   {:opts {:agency-base "http://stub" :run-id "run-of-the-click" :click-id "wm-click-x"
           :registered-run/job-ledger :closed-ledger :poll-ms 1}
    :dispatch! (fn [opts seat caller target prompt]
                 (swap! calls conj {:opts opts :seat seat :caller caller
                                    :target target :prompt prompt})
                 (when dispatch-throws (throw (ex-info "agency down" {})))
                 (or dispatch-result {:job-id done-job-id}))
    :poll! (fn [_opts job-id]
             (when poll-throws (throw (ex-info "poll broke" {})))
             (assoc poll-result :job-id job-id))}))

(deftest env-unset-does-nothing
  (doseq [v [nil "" "   "]]
    (let [dir (temp-dir)
          asked (atom 0)
          out (sut/run "/no/such/run-record.edn"
                       {:getenv {"FUTON_WM_TEST_READER_AGENT" v}
                        :record-dir dir
                        :ask-fn (fn [& _] (swap! asked inc) {:status :ok})})]
      (is (= 0 (:exit out)) (pr-str v))
      (is (nil? (:result out)))
      (is (str/starts-with? (:line out) "click-test off"))
      (is (= 0 @asked))
      (is (not (.exists (io/file dir))) "nothing written, not even the directory"))))

(deftest a-done-job-with-text-is-the-ok-shape
  (let [calls (atom [])
        ask (stub-asker calls {:state "done" :result "{\"tests\": []}"})
        got (ask "猴-1" "THE PROMPT")]
    (is (= {:status :ok :job-id done-job-id :raw "{\"tests\": []}" :seat "猴-1"} got))
    (testing "what the wrapper sends"
      (is (= 1 (count @calls)))
      (let [{:keys [opts seat caller target prompt]} (first @calls)]
        (is (= "猴-1" seat))
        (is (= "wm-click-test" caller))
        (is (nil? target) "no :target, so no requisition line")
        (is (= "THE PROMPT" prompt) "the prompt is sent whole, nothing put in front")
        (is (= "work" (:invoke-mode opts)))
        (is (not (contains? opts :run-id)))
        (is (not (contains? opts :click-id)))
        (is (not (contains? opts :registered-run/job-ledger)))
        (is (= "http://stub" (:agency-base opts)))))))

(deftest a-non-done-job-is-a-refusal-with-its-state
  (let [ask (stub-asker (atom []) {:state "failed" :terminal-code "provider-429"
                                    :terminal-message "rate limited"})
        got (ask "猴-1" "p")]
    (is (= {:status :refused :reason :reader-job-not-done :state "failed"
            :job-id done-job-id :seat "猴-1"
            :terminal-code "provider-429" :terminal-message "rate limited"}
           got)))
  (testing "done but with no text, or blank text, is not ok"
    (doseq [result [nil "" "  \n"]]
      (let [got ((stub-asker (atom []) {:state "done" :result result}) "猴-1" "p")]
        (is (= :refused (:status got)) (pr-str result))
        (is (= :reader-job-not-done (:reason got)) (pr-str result))))))

(deftest no-job-id-is-not-dispatched
  (let [got ((stub-asker (atom []) {} :dispatch-result {:error "agent-not-found"}) "猴-1" "p")]
    (is (= {:status :refused :reason :reader-not-dispatched :state :not-dispatched
            :job-id nil :seat "猴-1"}
           got))))

(deftest an-exception-is-a-refusal
  (testing "from dispatch"
    (let [got ((stub-asker (atom []) {} :dispatch-throws true) "猴-1" "p")]
      (is (= :ask-failed (:reason got)))
      (is (= "agency down" (:message got)))))
  (testing "from poll"
    (let [got ((stub-asker (atom []) {} :poll-throws true) "猴-1" "p")]
      (is (= :ask-failed (:reason got)))
      (is (str/includes? (:message got) "poll broke")))))

(deftest an-unreadable-run-record-exits-non-zero-and-writes-nothing
  (doseq [[label path] [["missing" "/no/such/run-record.edn"]
                        ["not edn" "test/resources/wm/want-click-test/mission.md"]]]
    (let [dir (temp-dir)
          out (sut/run path {:getenv {"FUTON_WM_TEST_READER_AGENT" "猴-1"}
                             :config {:author "wm-author" :substrate-url "http://stub"}
                             :record-dir dir
                             :ask-fn (fn [& _] (throw (ex-info "must not ask" {})))})]
      (is (= 2 (:exit out)) label)
      (is (str/includes? (:line out) "unreadable run record") label)
      (is (not (.exists (io/file dir))) label))))

(deftest the-whole-entry-with-every-call-stubbed
  (let [dir (temp-dir)
        calls (atom [])
        writes (atom [])
        reply (json/generate-string {:tests []})
        out (sut/run run-record-path
                     {:getenv {"FUTON_WM_TEST_READER_AGENT" " 猴-1 "}
                      :config {:author "wm-author" :substrate-url "http://stub"}
                      :ask-fn (stub-asker calls {:state "done" :result reply})
                      :read-file (fn [p] (if (= (str p) mission-path)
                                           mission-text
                                           (throw (ex-info "no file" {}))))
                      :record-dir dir
                      :now-fn (constantly "2026-12-08T00:00:00Z")
                      :write-edges-fn (fn [record opts]
                                        (swap! writes conj [record opts])
                                        {:status :ok :edges 0 :posted? false})})
        file (str (io/file dir "probe-3a.edn"))]
    (is (= 0 (:exit out)))
    (is (= {:status :ok :state :answered :file file :edges 0} (:result out)))
    (is (= (str "click-test answered ok file=" file " run-record=" run-record-path)
           (:line out)))
    (is (= ["猴-1"] (mapv :seat @calls)) "the reader seat is trimmed")
    (is (= 1 (count @writes)))
    (is (= :answered (:state (edn/read-string (slurp file)))))))

(deftest a-file-failure-exits-non-zero
  (let [blocker (io/file (temp-dir))
        _ (io/make-parents (io/file blocker "x"))
        _ (spit (io/file blocker "plain-file") "not a directory")
        out (sut/run run-record-path
                     {:getenv {"FUTON_WM_TEST_READER_AGENT" "猴-1"}
                      :config {:author "wm-author" :substrate-url "http://stub"}
                      :ask-fn (fn [& _] (throw (ex-info "must not ask" {})))
                      :record-dir (str (io/file blocker "plain-file"))})]
    (is (= 3 (:exit out)))
    (is (= :click-test-file-failed (get-in out [:result :reason])))))

;; Click-test files live outside the tree the reader searches.

(deftest d1-in-a-test-record-dir-is-under-the-bound-temp-root
  (let [dir (sut/record-dir)]
    (is (some? data-paths/test-data-root) "this JVM runs in test mode")
    (is (str/starts-with? dir (str data-paths/test-data-root "/"))
        "under this test JVM's fresh data root")
    (is (= (str (io/file data-paths/test-data-root "storage" "wm-click-tests")) dir))
    ;; The :test alias puts java.io.tmpdir at
    ;; /home/joe/storage/test-fixtures, so the temp root is itself under
    ;; the production storage root; what must hold is that it is not the
    ;; production click-test directory, data root or code root.
    (doseq [home [(str (io/file data-paths/production-storage-root "wm-click-tests") "/")
                  (str data-paths/production-data-root "/")
                  (str data-paths/production-code-root "/")]]
      (is (not (str/starts-with? (str dir "/") home)) (str dir " is under " home))))
  (let [root (str (temp-dir) "-bound")]
    (binding [data-paths/*storage-root* root]
      (is (= (str (io/file root "wm-click-tests")) (sut/record-dir))
          "follows a binding of the storage root"))))

(deftest d2-with-production-bindings-record-dir-is-in-storage
  ;; Asserted as a string; the directory is not created.
  (binding [data-paths/*data-root* data-paths/production-data-root
            data-paths/*storage-root* data-paths/production-storage-root]
    (is (= "/home/joe/storage/wm-click-tests" (sut/record-dir)))
    (is (not (str/starts-with? (sut/record-dir) "/home/joe/code/"))
        "outside the repositories the reader searches")))
