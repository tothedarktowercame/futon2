(ns futon2.aif.pattern-application-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.pattern-application :as sut]
            [futon2.aif.row-id :as row-id])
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
