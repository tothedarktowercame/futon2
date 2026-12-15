(ns futon2.aif.kinds.observe-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.kinds.observe :as observe]))

(defn- pin [d p] {:path p :sha256 (apply str (repeat 64 d))})
(def input
  {:ending {:status :ready :run-id "run-1" :ending-class :related
            :record-pin (pin "1" "run.edn")
            :completion-pin (apply str (repeat 64 "2"))}
   :record-facts {:run/id "run-1" :observed-gain :one
                  :failure {:absent :no-failure}}
   :lower {:schema/id :wm/lower-producer-receipt-v1
           :model-pin (pin "3" "model.edn") :record-pin (pin "4" "lower.edn")
           :checker-receipt-pin (pin "5" "check.edn")
           :outcomes [:open :eased] :received? true :vector [1/4 3/4]}})
(def installation
  {:schema/id :wm/adapter-installation-receipt-v1
   :adapter/id :wm/run-to-carrier-v1
   :code-pin (pin "6" "src/futon2/aif/first_model_carrier.clj")
   :test-receipt-pin (pin "7" "checks/first-model.edn")})

(deftest consumption-is-exactly-once-and-replayable
  (let [first (observe/adapt-and-consume (observe/empty-state) input installation)
        replay (observe/adapt-and-consume (:state first) input installation)]
    (is (= :consumed (:status first)))
    (is (= 1 (get-in first [:receipt :consumption :count])))
    (is (= (get-in first [:receipt :output-digest])
           (get-in first [:receipt :consumption :observation-digest])))
    (is (= :duplicate (:status replay)))
    (is (= (:state first) (:state replay)))))

(deftest installation-refuses-unproved-and-changed-inputs
  (let [first (observe/adapt-and-consume (observe/empty-state) input installation)
        changed (assoc-in input [:record-facts :observed-gain] :several)
        cases
        [[:installation/state-schema [{} input installation]]
         [:installation/schema [(observe/empty-state) input (dissoc installation :schema/id)]]
         [:installation/adapter-identity [(observe/empty-state) input
                                          (assoc installation :adapter/id :other)]]
         [:installation/pins [(observe/empty-state) input
                              (dissoc installation :test-receipt-pin)]]
         [:installation/changed-duplicate [(:state first) changed installation]]]]
    (doseq [[reason args] cases]
      (testing (name reason)
        (is (= reason (:reason (apply observe/adapt-and-consume args))))))))
