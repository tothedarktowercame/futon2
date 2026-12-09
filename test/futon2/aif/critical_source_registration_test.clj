(ns futon2.aif.critical-source-registration-test
  "The production composition root's producers register their own canonical
  source bytes, and a substituted critical namespace makes the runner's
  source-drift guard refuse with :stale-outer-selection-composition.

  Moved whole from judge-refusal-abstention-test and
  gate-refusal-abstention-test (S6), which carried the same deftest; the rest
  of those files tested the removed judge."
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-runtime]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.load-identity :as load-identity]))

(def ^:private critical-source-namespaces
  ['futon2.aif.full-loop-runtime
   'futon2.report.war-machine
   'futon2.aif.wm.family-selection
   'futon2.aif.meta-pipeline-selector])

(deftest critical-source-registration-is-exact-and-substitution-refuses
  ;; Load the production composition root above so its producers register
  ;; their own canonical bytes; no test registration is synthesized.
  (doseq [n critical-source-namespaces]
    (let [entry (get @load-identity/registry n)
          canonical (get load-identity/required-sources n)]
      (is (= :captured (:status entry)) (str n " is registered by its producer"))
      (is (= (load-identity/sha256 (load-identity/read-bytes canonical))
             (:sha256 entry))
          (str n " is bound to the canonical bytes"))))
  (let [poisoned 'futon2.aif.meta-pipeline-selector
        registry (assoc-in @load-identity/registry [poisoned :sha256]
                           (load-identity/sha256 (.getBytes "substituted" "UTF-8")))
        failure (try
                  (with-redefs [load-identity/registry (atom registry)]
                    (#'runner/refuse-on-runner-source-drift!))
                  nil
                  (catch clojure.lang.ExceptionInfo e (ex-data e)))]
    (is (= :stale-outer-selection-composition (:failure-kind failure)))
    (is (= [poisoned] (keys (:critical-namespaces failure))))
    (is (= :stale (get-in failure [:critical-namespaces poisoned :status])))))
