(ns futon2.aif.kinds.campaign-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.kinds.campaign :as campaign]))

(def config {:campaign-id "shadow-1" :model-pin "model-v1" :roster-pin "roster-v1"
             :gates {:min-runs 2 :required-kinds #{:completion-station :linked}
                     :max-residual 1/20 :max-latency-ms 100 :max-record-bytes 4096}})
(def event-a {:run/id "run-a" :model-pin "model-v1" :roster-pin "roster-v1"
              :record-valid? true :observed-kinds [:completion-station :linked]
              :falsifiers-passed? true :max-check-residual 1/100
              :elapsed-ms 10 :record-bytes 1000 :mode :shadow})
(def event-b (assoc event-a :run/id "run-b" :elapsed-ms 12))

(defn completed-campaign []
  (let [c (:campaign (campaign/start config))
        c (:campaign (campaign/observe c event-a))]
    (:campaign (campaign/observe c event-b))))

(deftest campaign-gate-needs-measured-coverage-not-sayso
  (let [c (:campaign (campaign/start config))
        early (campaign/evaluate (:campaign (campaign/observe c event-a)))
        passed (campaign/evaluate (completed-campaign))]
    (is (= :not-ready (:status early)))
    (is (false? (get-in early [:clauses :sample-size])))
    (is (= :passed (:status passed)))
    (is (every? true? (vals (:clauses passed))))))

(deftest campaign-refuses-invalid-and-nonshadow-events
  (let [c (:campaign (campaign/start config))]
    (is (= :campaign/record-invalid
           (:reason (campaign/observe c (assoc event-a :record-valid? false)))))
    (let [c1 (:campaign (campaign/observe c (assoc event-a :mode :advisory)))
          c2 (:campaign (campaign/observe c1 event-b))]
      (is (false? (get-in (campaign/evaluate c2) [:clauses :shadow-only]))))))

(deftest guarded-enactment-is-bound-to-the-scored-dispatch
  (let [gate (:receipt (campaign/evaluate (completed-campaign)))
        request {:operator-authorized? true :selected-roster-pin "roster-v1"
                 :selected-candidate-index 1 :fitted-unit-pin "cascade-1"
                 :dispatch-pin "dispatch-1"}
        guard (:guard (campaign/authorize gate request))
        actual {:roster-pin "roster-v1" :candidate-index 1
                :fitted-unit-pin "cascade-1" :dispatch-pin "dispatch-1"}]
    (is (= :authorized (:status (campaign/authorize gate request))))
    (is (:valid? (campaign/validate-dispatch guard actual)))
    (is (false? (get-in (campaign/validate-dispatch
                         guard (assoc actual :candidate-index 0))
                        [:clauses :candidate])))
    (is (= :enactment/operator
           (:reason (campaign/authorize gate (assoc request :operator-authorized? false)))))))
