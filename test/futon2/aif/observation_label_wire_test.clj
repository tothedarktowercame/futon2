(ns futon2.aif.observation-label-wire-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.observation-label-wire :as wire]
            [futon2.data-paths :as data-paths]))

(deftest live-field-run-has-no-declaration-label-input
  (is (= {:status :absent :reason :no-label-store-configured}
         (wire/record-declaration-reads! nil
                                         {:status :not-applicable
                                          :reason :live-field-only}))))

(deftest runner-retains-live-field-declaration-absence
  (let [root (.toFile (java.nio.file.Files/createTempDirectory
                       "live-label-wire-"
                       (make-array java.nio.file.attribute.FileAttribute 0)))]
    (try
      (let [saved (#'runner/persist-run-record!
                   {:run-record-dir (str (io/file root "records"))
                    :scan-render-fn (fn [& _] nil)
                    :observation-labels-path nil
                    :declaration-reads/state (atom [])}
                   "live-label-wire" "2026-12-20T00:00:00Z"
                   {:outcome :offline-no-selection})
            record (edn/read-string (slurp (:run-record saved)))]
        (is (= :not-applicable (get-in record [:declaration-reads :status])))
        (is (= :live-field-only (get-in record [:declaration-reads :reason]))))
      (finally
        (doseq [file (reverse (file-seq root))]
          (io/delete-file file true)))))
  (is (= (data-paths/path "wm-observation-labels" "labels.edn")
         (:observation-labels-path (runner/config {})))))
