(ns futon2.aif.history-admission-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.full-loop-cohort :as cohort]
            [futon2.aif.full-loop-cohort-test :as cohort-test]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.full-loop-runner-test :as runner-test]
            [futon2.aif.hermetic-repair-fixture :as hermetic]))

(use-fixtures :once hermetic/with-hermetic-stores runner-test/with-hermetic-traces)
(use-fixtures :each
  (fn [f] (binding [runner/*wm-status-reporting?* false] (f))))

(defn history-context []
  (let [root (cohort-test/tmp-root)
        path cohort-test/prereg-path
        _ (cohort/activate! path root)
        event (cohort-test/open! root "history/same-opportunity")]
    {:root root :event event
     :directory (io/file root (name (:cohort/id event)) (:attempt/id event))
     :binding {:preregistration path :data-root root :cohort-id (:cohort/id event)
               :sha256 (#'cohort/sha256 (slurp path))}}))

(deftest identity-refusal-is-recomputed-without-lineage-metadata
  (doseq [bad-content [nil "{}" "{:invalid :hole/2f9b03b16170}"]]
    (let [{:keys [directory binding root]} (history-context)
          path (io/file directory "001-time-step.edn")]
      (if bad-content (spit path bad-content) (io/delete-file path))
      (let [error (try (cohort/execution-preflight binding)
                       nil (catch Exception e (ex-data e)))]
        (is (= :history-identity-unavailable (:failure-kind error)))
        (is (= (.getAbsolutePath path) (:path error)))
        (is (= 1 (:recorded-attempt-count (cohort/ledger cohort-test/prereg-path root))))))))
