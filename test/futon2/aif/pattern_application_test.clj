(ns futon2.aif.pattern-application-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.pattern-application :as sut]
            [futon2.aif.row-id :as row-id]
            [futon2.aif.pattern-use :as pattern-use])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(def open-row "- [ ] Ship the checked adapter")
(def ticked-row "- [x] Ship the checked adapter")
(def manifest
  {:schema :wm/want-recruitment-manifest-v1
   :record {:schema :wm/want-recruitment-v1
            :target "M-a"
            :wants [{:row 20 :text open-row
                     :recruited [{:pattern "operator/checked-adapter"}]}
                    {:row 30 :text "- [ ] A different row"
                     :recruited [{:pattern "operator/other"}]}]}})

(defn application [& [overrides]]
  (sut/event (merge {:mission "M-a" :row-text open-row
                     :pattern "operator/checked-adapter"
                     :manifest-sha "abc" :outcome :applied
                     :witness "commit deadbeef shows the adapter call"
                     :by "reader-1" :at "2026-12-04T01:00:00Z"}
                    overrides)))

(defn refusal [f]
  (try (f) nil (catch clojure.lang.ExceptionInfo e (:refusal (ex-data e)))))

(deftest event-validates-xiang-vocabulary-and-witness
  (is (= #{:applied :adapted :rejected :obvious} sut/outcomes))
  (is (= :witness-missing
         (refusal #(application {:witness "  "}))))
  (is (= :unknown-outcome
         (refusal #(application {:outcome :caused}))))
  (is (= :wm/pattern-application-v1 (:schema (application)))))

(deftest prediction-errors-are-optional-validated-and-identity-bearing
  (let [without (application)
        with-errors (application {:prediction-errors ["The adapter needed an extra guard."]})]
    (is (not (contains? without :prediction-errors)))
    (is (= ["The adapter needed an extra guard."] (:prediction-errors with-errors)))
    (is (= :prediction-error-blank
           (refusal #(application {:prediction-errors ["okay" " "]}))))
    (is (= :rejected-without-reason (refusal #(application {:outcome :rejected}))))
    (is (= :rejected (:outcome (application {:outcome :rejected
                                             :prediction-errors ["The row has no adapter."]}))))
    ;; Basename captured on main before prediction-errors was added.
    (let [dir (.toFile (Files/createTempDirectory "pattern-application-identity"
                                                   (make-array FileAttribute 0)))
          result (sut/record! dir manifest without)]
      (try
        (is (= "pattern-application-5ee8441e28712527494a5ce1ec36c5af08b3e6e6f468c5aa5f6f859c880ad3b2.edn"
               (.getName (io/file (:path result)))))
        (finally
          (doseq [f (reverse (file-seq dir))] (io/delete-file f true)))))))

(deftest command-records-repeats-and-explains-not-recruited
  (let [dir (.toFile (Files/createTempDirectory "pattern-use-command"
                                                 (make-array FileAttribute 0)))
        manifest-file (io/file dir "manifest.edn")
        args ["--manifest" (.getPath manifest-file) "--row" open-row
              "--pattern" "operator/checked-adapter" "--outcome" "adapted"
              "--witness" "src/adapter.clj:20" "--by" "codex-29"
              "--prediction-error" "The guard was not predicted." "--dir" (.getPath dir)]]
    (try
      (spit manifest-file (pr-str manifest))
      (let [first-result (pattern-use/command args (constantly "2026-12-04T02:00:00Z"))
            second-result (pattern-use/command args (constantly "2026-12-04T03:00:00Z"))
            refused (pattern-use/command (assoc (vec args) 5 "operator/not-recruited")
                                          (constantly "2026-12-04T04:00:00Z"))]
        (is (= :recorded (get-in first-result [:result :status])))
        (is (= :already-recorded (get-in second-result [:result :status])))
        (is (= :not-recruited (get-in refused [:result :refusal])))
        (is (= ["operator/checked-adapter"]
               (get-in refused [:result :recruited-for-row]))))
      (finally
        (doseq [f (reverse (file-seq dir))] (io/delete-file f true))))))

(deftest recruitment-join-is-row-specific-and-survives-tick
  (is (sut/recruited? manifest (application)))
  (is (sut/recruited? manifest (application {:row-text ticked-row})))
  (is (= (row-id/row-id "M-a" open-row) (row-id/row-id "M-a" ticked-row)))
  (is (not (sut/recruited? manifest (application {:pattern "operator/not-recruited"}))))
  (is (not (sut/recruited? manifest
                           (application {:row-text "- [ ] A different row"})))))

(deftest record-is-append-only-and-events-are-ordered
  (let [dir (.toFile (Files/createTempDirectory "pattern-application-test"
                                                 (make-array FileAttribute 0)))
        later (application {:at "2026-12-04T02:00:00Z"})
        earlier (application {:pattern "operator/other"
                              :row-text "- [ ] A different row"
                              :at "2026-12-04T00:00:00Z"})]
    (try
      (let [first-result (sut/record! dir manifest later)
            before (slurp (:path first-result))
            second-result (sut/record! dir manifest (assoc later :at "2099-01-01T00:00:00Z"))]
        (is (= :recorded (:status first-result)))
        (is (= :already-recorded (:status second-result)))
        (is (= before (slurp (:path first-result))) "first bytes stand")
        (is (= :not-recruited
               (refusal #(sut/record! dir manifest
                                      (application {:pattern "operator/nope"})))))
        (sut/record! dir manifest earlier)
        (is (= ["2026-12-04T00:00:00Z" "2026-12-04T02:00:00Z"]
               (mapv :at (sut/events dir)))))
      (finally
        (doseq [f (reverse (file-seq dir))] (io/delete-file f true))))))

(deftest retained-real-manifest-fails-closed-without-row-text
  (let [path "/home/joe/storage/cascade-live/concern-graphs/general-run/recruitment-2e7cb7e8103ac149a3466b0634820c44ebf5bdf6ca8ee04ff65d117c3b8186a9.edn"
        file (io/file path)]
    (when (.exists file)
      (let [real (edn/read-string (slurp file))
            want (first (get-in real [:record :wants]))
            pattern (get-in want [:recruited 0 :pattern])]
        (is (integer? (:row want)))
        (is (nil? (:text want)) "retained manifests do not contain the claimed row text")
        (is (not (sut/recruited? real
                                 (application {:mission (get-in real [:record :target])
                                               :pattern pattern}))))))))
