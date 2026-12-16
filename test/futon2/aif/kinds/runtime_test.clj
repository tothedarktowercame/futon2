(ns futon2.aif.kinds.runtime-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.kinds.campaign :as campaign]
            [futon2.aif.kinds.observe :as observe]
            [futon2.aif.kinds.observe-test :as adapter-fixture]
            [futon2.aif.kinds.record-test :as record-fixture]
            [futon2.aif.kinds.runtime :as runtime]
            [futon2.aif.kinds.store :as store]
            [futon2.aif.wm-profile-test :as profile-fixture]))

(def campaign-config
  {:campaign-id "runtime-shadow" :model-pin "model-pin" :roster-pin "roster-pin"
   :gates {:min-runs 1
           :required-kinds #{:lower/eased-tension :task/completion-station
                             :task/relevance :task/ready-gain}
           :max-residual 1/20 :max-latency-ms 1000 :max-record-bytes 100000}})

(def states
  {:adapter-state (observe/empty-state)
   :outer-state {:outer/consumptions {"run-1" {:schema :wm/outer-consumption-v1
                                                :run-id "run-1"}}}
   :campaign (:campaign (campaign/start campaign-config))
   :store-state (store/initial-state)})

(def input
  {:adapter-input adapter-fixture/input :installation adapter-fixture/installation
   :record (assoc record-fixture/good-record :run/id "run-1") :epsilon 1.0e-9
   :measurement {:max-check-residual 1.0e-10 :elapsed-ms 10 :record-bytes 5000}})

(deftest whole-shadow-transaction-crosses-every-boundary
  (let [r (runtime/process-shadow states input)]
    (is (= :ready (:status r)) (pr-str r))
    (is (contains? (get-in r [:states :adapter :consumptions]) "run-1"))
    (is (contains? (get-in r [:states :outer :outer/kinds-shadow]) "run-1"))
    (is (contains? (get-in r [:states :campaign :events]) "run-1"))
    (is (contains? (get-in r [:states :store :closed-trials]) "run-1"))))

(deftest no-partial-transaction-is-returned-on-a-bad-join
  (let [r (runtime/process-shadow states (assoc-in input [:record :run/id] "other"))]
    (is (= :refused (:status r)))
    (is (= :runtime/run-join (:reason r)))
    (is (nil? (:states r)))))

(deftest live-seam-requires-profile-and-shadow-together
  (let [shadow {:states states :input input}]
    (is (= :runtime/wm-profile-input-absent
           (:reason (runtime/observe-live {:aligned-shadow shadow}))))
    (is (= :runtime/aligned-shadow-input-absent
           (:reason (runtime/observe-live {:wm-profile profile-fixture/conforming}))))
    (is (= :runtime/wm-profile-invalid
           (:reason (runtime/observe-live
                     {:wm-profile (assoc profile-fixture/conforming :layers [:task-selection])
                      :aligned-shadow shadow}))))
    (let [r (runtime/observe-live {:wm-profile profile-fixture/conforming
                                   :aligned-shadow shadow})]
      (is (= :ready (:status r)) (pr-str r))
      (is (true? (get-in r [:profile-check :valid?]))))))
