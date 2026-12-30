(ns futon2.aif.selection-failure-retention-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-runner :as runner]))
;; Live pin: measured-frontier-click-stop.edn, run
;; 2026-10-19-f9abc990-b43a-491b-8f2b-d8b14c7fa796. Counts below are
;; deliberately synthetic: that failed live run LOST its frontier counts.
(def action {:kind :cascade-candidate :target "M-custom-harness"
             :id "M-custom-harness/policy-e22941ff9f6a8f30c06a"})
(def frontier {:eligible 2 :assessed 1 :reading-absent 1
               :reading-absent-ids ["M-not-read"]})
(def judgement
  {:decision {:status :selected :action action
              :selection-certificate {:reading-frontier frontier}}
   :outer-task-selection {:schema :wm/outer-task-selection-v1
                          :status :selected :action action
                          :chosen {:id "M-custom-harness"}}})

(deftest original-failure-survives-close-wrapper
  (let [record (#'runner/run-record-failure
                {:data {:failure-kind :invalid-close-outcome :failure-stage :close
                        :original-failure {:failure-kind :required-loop-node-unexercised
                                           :failure-stage :selection}}})]
    (is (= :required-loop-node-unexercised (:kind record)))
    (is (= :selection (:stage record)))
    (is (= :invalid-close-outcome (get-in record [:detail :wrapped-by :failure-kind])))))
