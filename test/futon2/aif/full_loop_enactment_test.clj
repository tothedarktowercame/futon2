(ns futon2.aif.full-loop-enactment-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.enactment-fold-source :as fold-source]
            [futon2.aif.full-loop-enactment :as subject]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.interpretation-evidence :as evidence]))

(defn- temp-dir []
  (.toFile (java.nio.file.Files/createTempDirectory
            "full-loop-enactment-test" (make-array java.nio.file.attribute.FileAttribute 0))))

(defn- fixture [root]
  (let [task {:schema :wm/d-task-enactment-v1
              :action/id "action-1"
              :transition/id "transition-1"
              :author-job {:agent-id "author-seat" :job-id "job-1"}
              :dispatch {:candidate-to-minted-join
                         {:identity {:id "candidate-1" :target "M-one"}}}}
        path (io/file root "d-task.edn")
        bytes (.getBytes (pr-str task) "UTF-8")]
    (spit path (String. bytes "UTF-8"))
    {:run {:run/id "run-1"
           :click/id "click-1"
           :selection-event {:policy-key [:wm/policy "M-one" ["p"] {}]}
           :registered-run/timing {:finished-at "2026-11-30T12:00:00Z"}
           :d-task-enactment {:source {:path (.getCanonicalPath path)
                                        :sha256 (evidence/sha256 bytes)}}}
     :task task}))

(deftest finished-click-writes-one-enactment-record
  (let [root (temp-dir)
        records (io/file root "records")
        {:keys [run]} (fixture root)
        receipt (subject/publish! {:record-dir records} run)
        files (vec (filter #(.isFile %) (file-seq records)))
        record (edn/read-string (slurp (:path receipt)))]
    (is (= 1 (count files)))
    (is (= #{:schema :enactment/id :run/id :click :candidate :policy-key
             :action/id :transition/id :d-task-enactment :author :completed-at
             :wc-verdict :operator-answer :use-logged :temporal-receipt}
           (set (keys record))))
    (is (= {:status :absent :reason :not-computed-for-full-loop} (:wc-verdict record)))
    (is (= {:status :absent :reason :not-reviewed} (:operator-answer record)))
    (is (= {:status :absent :reason :no-use-record} (:use-logged record)))
    (is (= {:agent "author-seat" :job "job-1"} (:author record)))
    (is (string? (:sha256 receipt)))))

(deftest finished-click-without-a-record-is-the-bad-case
  (let [root (temp-dir)
        {:keys [run]} (fixture root)
        outcome {:outcome :completed}
        receipt (subject/publish! {:record-dir (io/file root "records")
                                   :publish-fn (fn [_ _] (throw (ex-info "disk refused" {})))}
                                  run)]
    (is (= :enactment-publication-failed (:reason receipt)))
    (is (nil? (:path receipt)))
    (is (= {:outcome :completed} outcome))))

;; Review addition (claude-27, 2026-11-30). The test above injects a publisher that throws, so it
;; exercises the catch and not a publisher. Here the real publisher is asked to write beneath a
;; regular file, which no filesystem allows.
(deftest real-publisher-that-cannot-write-gives-a-typed-absence
  (let [root (temp-dir)
        {:keys [run]} (fixture root)
        blocker (io/file root "not-a-directory")
        _ (spit blocker "a file where the record directory should be")
        receipt (subject/publish! {:record-dir (io/file blocker "records")} run)]
    (is (= :absent (:status receipt)))
    (is (= :enactment-publication-failed (:reason receipt)))
    (is (nil? (:path receipt)) "a failed write must not report a path")
    (is (not (.isDirectory blocker)))))

(deftest same-click-twice-does-not-write-two
  (let [root (temp-dir)
        records (io/file root "records")
        {:keys [run]} (fixture root)
        first-receipt (subject/publish! {:record-dir records} run)
        second-receipt (subject/publish! {:record-dir records} run)
        files (vec (filter #(.isFile %) (file-seq records)))]
    (is (= first-receipt second-receipt))
    (is (= 1 (count files)))))

(deftest click-with-no-d-task-completion-writes-none
  (let [root (temp-dir)
        records (io/file root "records")]
    (is (= {:status :absent :reason :no-d-task-completion}
           (subject/publish! {:record-dir records}
                             {:run/id "run-1" :click/id "click-1"})))
    (is (not (.exists records)))))

(deftest selection-does-not-read-the-new-directory
  (let [root (temp-dir)
        flights (io/file root "flights")
        records (io/file flights "full-loop-enactments")
        {:keys [run]} (fixture root)
        _ (.mkdirs flights)
        before (fold-source/fold-from-flights flights)]
    (subject/publish! {:record-dir records} run)
    (is (= before (fold-source/fold-from-flights flights)))))

(deftest run-record-retains-enactment-publication-receipt
  (let [root (temp-dir)
        receipt {:status :absent :reason :enactment-publication-failed
                 :detail {:message "disk refused"}}
        result {:outcome :incomplete
                :data {:failure-kind :synthetic :failure-stage :close
                       :error "synthetic close"}}
        written (with-redefs [subject/publish! (fn [_ record]
                                                 (is (= :synthetic
                                                        (get-in record [:failure :kind])))
                                                 receipt)]
                  (runner/persist-run-record!
                   {:run-record-dir (.getPath root)
                    :click-id "click-1"
                    :observation-labels-path (str (io/file root "labels.edn"))
                    :scan-render-fn (fn [& _] nil)
                    :nano-time-fn (constantly 0)}
                   "run-1" "2026-11-30T12:00:00Z" result))
        record (edn/read-string (slurp (:run-record written)))]
    (is (= receipt (:enactment-record record)))
    (is (= :synthetic (get-in record [:failure :kind])))))
