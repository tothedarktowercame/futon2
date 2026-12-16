(ns futon2.aif.wm-layer-trial-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm-layer-trial :as trial]))

(def input
  {:role :cascade-construction
   :trial-id "planning/run-1"
   :roster-pin "sha256:planning-roster"
   :beta 1.0
   :counts {:cascade-a 3 :cascade-b 1}
   :witness {:source-pin "sha256:planning-observation" :observation :ready}
   :candidates [{:id :cascade-a :habit 3 :f 0.1 :g 0.2}
                {:id :cascade-b :habit 1 :f 0.4 :g 0.8}]})

(deftest finite-trial-computes-and-pins-the-selection
  (let [receipt (trial/produce input)]
    (is (= trial/schema (:schema receipt)))
    (is (= :cascade-construction (:role receipt)))
    (is (= [:cascade-a :cascade-b] (:candidate-ids receipt)))
    (is (= :cascade-a (:selected receipt)))
    (is (> (get-in receipt [:posterior :cascade-a])
           (get-in receipt [:posterior :cascade-b])))
    (doseq [k [:counts-pin :temperature-pin :witness-pin]]
      (is (re-matches #"[0-9a-f]{64}" (get receipt k))))))

(deftest missing-source-fields-refuse-instead-of-defaulting
  (doseq [[label bad reason]
          [[:roster (dissoc input :roster-pin) :roster-pin-absent]
           [:counts (dissoc input :counts) :counts-absent]
           [:witness (assoc input :witness {:observation :ready}) :witness-unpinned]
           [:temperature (dissoc input :beta) :invalid-temperature]
           [:score (update input :candidates #(update-in % [0] dissoc :g))
            :score-field-absent]]]
    (testing (name label)
      (let [failure (try (trial/produce bad) nil
                         (catch clojure.lang.ExceptionInfo e e))
            data (ex-data failure)]
        (is failure)
        (if (= :wm-layer-trial/refused (:kind data))
          (is (= reason (:reason data)))
          (is (= reason (get-in data [:refusal :kind]))))))))

(deftest tied-posterior-refuses
  (let [tied (assoc input
                    :counts {:cascade-a 1 :cascade-b 1}
                    :candidates [{:id :cascade-a :habit 1 :f 0 :g 0}
                                 {:id :cascade-b :habit 1 :f 0 :g 0}])
        failure (try (trial/produce tied) nil
                     (catch clojure.lang.ExceptionInfo e e))]
    (is (= :posterior-tie (:reason (ex-data failure))))))
