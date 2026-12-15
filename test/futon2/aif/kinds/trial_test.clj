(ns futon2.aif.kinds.trial-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.kinds.trial :as trial]))

(def opening {:trial-id "trial-17" :horizon 2 :model-pin "model-a"
              :roster-pin "roster-a" :policy-pin "policy-a"
              :stop-test {:kind :completion-residual :state-index 1 :bound 1/10}})
(def step0 {:epoch 0 :model-pin "model-a" :roster-pin "roster-a"
            :policy-pin "policy-a" :smoothed [3/4 1/4] :test-value 3/4})
(def step1 {:epoch 1 :model-pin "model-a" :roster-pin "roster-a"
            :policy-pin "policy-a" :smoothed [1/20 19/20] :test-value 1/20})
(def closing {:learning-receipt {:after "counts-b"}
              :carry-receipt {:next "rate-b"}})

(deftest stopped-trial-replays-identically
  (let [a (trial/replay opening [step0 step1] closing)
        b (trial/replay opening [step0 step1] closing)]
    (is (= :closed (:status a)))
    (is (= :test (get-in a [:trial :stop-reason])))
    (is (= 1 (get-in a [:trial :stop-epoch])))
    (is (= (get-in a [:trial :trial-digest])
           (get-in b [:trial :trial-digest])))
    (is (< (Math/abs (- 0.05 (get-in a [:trial :steps 1 :computed-test-value])))
           1.0e-12))))

(deftest lifecycle-refuses-untrusted-or-drifting-events
  (let [t (:trial (trial/open opening))
        after0 (:trial (trial/append-step t step0))]
    (is (= :trial/stop-evidence
           (:reason (trial/append-step t (assoc step0 :test-value 0)))))
    (is (= :trial/policy-drift
           (:reason (trial/append-step t (assoc step0 :policy-pin "other")))))
    (is (= :trial/epoch
           (:reason (trial/append-step t (assoc step0 :epoch 1)))))
    (is (= :trial/changed-duplicate
           (:reason (trial/append-step after0 (assoc step0 :smoothed [1/2 1/2]
                                                       :test-value 1/2)))))
    (is (= :duplicate (:status (trial/append-step after0 step0))))
    (is (= :trial/not-stopped (:reason (trial/close after0 closing))))))

(deftest horizon-stop-requires-readable-incident
  (let [short (assoc opening :horizon 1)
        stopped (:trial (trial/append-step (:trial (trial/open short)) step0))]
    (is (= :horizon (:stop-reason stopped)))
    (is (= :trial/incident-required (:reason (trial/close stopped closing))))
    (is (= :closed (:status (trial/close stopped
                                         (assoc closing :incident-receipt
                                                {:report-path "incidents/t17.txt"})))))))
