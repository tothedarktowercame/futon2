(ns futon2.aif.incident-report-test
  (:require [clojure.test :refer [deftest is testing]]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [futon2.aif.incident-report :as report]
            [futon2.aif.load-identity :as load-identity]))

(def input
  {:run-id "2026-11-06-ac25ea50-265f-4370-b9ed-1c2f0be4463e"
   :failure {:kind :abstained :stage :selection
             :error "War Machine selection produced no addressable action"}
   :record-pin {:path "data/wm-runs/run.edn"
                :sha256 "cb89135f797d4b67c8b56550e84965ab913a3265df476c55621bfd563898a241"}
   :record-path "data/wm-runs/run.edn"
   :full-causes-path "data/wm-runs/refusal-causes.edn"
   :needed-outside "repair the observation model or supply an addressable target class"
   :report-path "data/wm-incidents/run.md"})

(deftest abstention-produces-readable-bounded-report
  (let [result (report/produce input)]
    (is (= :ready (:status result)))
    (is (= :selection (get-in result [:receipt :task-station])))
    (is (= :supplied (get-in result [:receipt :stage-source])))
    (is (= report/required-sections (get-in result [:receipt :readable-sections])))
    (is (< (get-in result [:receipt :bytes]) report/max-bytes))
    (is (re-find #"Needed outside:" (:content result)))
    (is (re-find #"Run record: data/wm-runs/run.edn" (:content result)))))

(deftest incident-report-refuses-missing-and-copied-evidence
  (doseq [[reason changed]
          [[:incident/record-pin (dissoc input :record-pin)]
           [:incident/failure-required (dissoc input :failure)]
           [:incident/stage-required (update input :failure dissoc :stage)]
           [:incident/stage-unmapped (assoc-in input [:failure :stage] :future-stage)]
           [:incident/cause-required (assoc input :failure {:stage :selection})]
           [:incident/needed-outside-required (dissoc input :needed-outside)]
           [:incident/paths-required (dissoc input :full-causes-path)]
           [:incident/report-too-large (assoc input :needed-outside
                                              (apply str (repeat 5000 "x")))]]]
    (testing (name reason)
      (is (= reason (:reason (report/produce changed)))))))

(deftest canonical-refusal-is-persisted-with-pinned-source
  (let [dir (.toFile (java.nio.file.Files/createTempDirectory
                      "wm-incident" (make-array java.nio.file.attribute.FileAttribute 0)))
        source (io/file dir "selection.edn")
        _ (spit source "source")
        result (report/persist-refusal!
                {:run-id "run-1" :click-id "click-1" :report-dir (.getPath dir)
                 :reason :no-task
                 :record-ref {:path (.getCanonicalPath source)
                              :sha256 (load-identity/sha256
                                       (java.nio.file.Files/readAllBytes (.toPath source)))}})]
    (is (= :written (:status result)) (pr-str result))
    (is (.isFile (io/file (get-in result [:report :path]))))
    (is (.isFile (io/file (get-in result [:receipt :path]))))
    (let [receipt (edn/read-string (slurp (get-in result [:receipt :path])))]
      (is (= :renderer-default (:stage-source receipt)))
      (is (= report/renderer-default-stage (:runtime-stage receipt)))
      (is (= :selection (:task-station receipt))))
    (is (re-find #"Canonical click refused: no-task" (slurp (get-in result [:report :path]))))
    (is (re-find #"repair the machine externally"
                 (slurp (get-in result [:report :path]))))))

(deftest canonical-refusal-rejects-a-changed-source
  (let [dir (.toFile (java.nio.file.Files/createTempDirectory
                      "wm-incident-bad" (make-array java.nio.file.attribute.FileAttribute 0)))
        source (io/file dir "selection.edn")
        _ (spit source "changed")]
    (is (= :incident/source-pin-invalid
           (:reason (report/persist-refusal!
                     {:run-id "run-1" :click-id "click-1" :report-dir (.getPath dir)
                      :reason :no-task
                      :record-ref {:path (.getCanonicalPath source)
                                   :sha256 (apply str (repeat 64 "a"))}}))))))
