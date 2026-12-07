(ns futon2.aif.selected-target-reading-failure-retention-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-runner :as runner]))

(def reading-record
  {:schema :wm/selected-target-reading-request-v1
   :status :published
   :published true
   :target "M-selected"
   :records [{:target "M-a" :status :attempted}
             {:target "M-b" :status :refused}]
   :pending [{:target "M-c" :reason :awaiting-author}]})

(def retained-r28-observation
  ;; Copied from the retained production record below.  The record is live
  ;; evidence and intentionally untracked, so the regression keeps its exact
  ;; discriminating projection rather than depending on the operator checkout.
  ;; data/wm-runs/tick-run-record-2026-10-26-46f8cac7-1541-4f1f-83f5-aa8f6bac2a2a.edn
  {:selected-target-reading
   {:status :not-applicable
    :reason :selected-target-reading-not-required}
   :reading-frontiers
   {:selection-frontier
    {:status :unavailable :reason :target-policy-field-not-retained}
    :preparation-backlog
    {:status :not-applicable
     :reason :selected-target-reading-not-required}}})

(deftest reading-observer-distinguishes-not-started-from-missing-result
  (let [no-checkpoint {:checkpoints {}}]
    (is (= {:status :not-applicable
            :reason :selected-target-reading-not-required}
           (#'runner/retained-selected-target-reading
            (atom {:status :not-started}) no-checkpoint)))
    (is (= {:status :absent
            :reason :selected-target-reading-started-without-result}
           (#'runner/retained-selected-target-reading
            (atom {:status :started}) no-checkpoint)))
    (is (= {:status :absent
            :reason :selection-checkpoint-without-request}
           (#'runner/retained-selected-target-reading nil no-checkpoint)))))
