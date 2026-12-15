(ns futon2.aif.kinds.outer-installation-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.outer-state :as outer]))

(def outer-receipt {:schema :wm/outer-consumption-v1 :run-id "run-1"})
(def install-receipt {:schema/id :wm/adapter-installation-receipt-v1
                      :run/id "run-1" :input-digest "input-sha"
                      :output-digest "output-sha"})
(def state {:outer/consumptions {"run-1" outer-receipt}})
(def result {:status :consumed :receipt install-receipt})

(defn refusal-kind [f]
  (try (f) nil (catch clojure.lang.ExceptionInfo e (:kind (ex-data e)))))

(deftest checked-kinds-output-attaches-to-real-consumption-once
  (let [attached (outer/attach-kinds-shadow state result)
        replay (outer/attach-kinds-shadow (:state attached)
                                          {:status :duplicate :receipt install-receipt})]
    (is (= :attached (:status attached)))
    (is (= install-receipt (get-in attached [:state :outer/kinds-shadow "run-1"])))
    (is (= :already-attached (:status replay)))))

(deftest attachment-refuses-facades-and-conflicts
  (is (= :kinds-shadow-outer-not-consumed
         (refusal-kind #(outer/attach-kinds-shadow {} result))))
  (let [attached (:state (outer/attach-kinds-shadow state result))]
    (is (= :kinds-shadow-changed-duplicate
           (refusal-kind #(outer/attach-kinds-shadow
                           attached (assoc-in result [:receipt :output-digest] "other")))))))
