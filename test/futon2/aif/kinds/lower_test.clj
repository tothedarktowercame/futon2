(ns futon2.aif.kinds.lower-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.kinds.lower :as lower]))

(defn- pin [d p] {:path p :sha256 (apply str (repeat 64 d))})
(def source
  {:run/id "lower-1"
   :model-pin (pin "1" "model.edn")
   :record-pin (pin "2" "run.edn")
   :outcomes [:open :eased]
   :recorded-vector [1/4 3/4]
   :recomputed-vector [1/4 3/4]
   :stop 2 :temperature 5/4})
(def checker-pin (pin "3" "check.edn"))

(deftest recomputed-stopped-estimate-is-receipted
  (let [result (lower/produce source checker-pin)]
    (is (= :ready (:status result)))
    (is (= [1/4 3/4] (get-in result [:receipt :vector])))
    (is (= {:kind :smoothed-at-stop :stop 2 :temperature 5/4}
           (get-in result [:receipt :estimate])))
    (is (string? (get-in result [:receipt :evidence-digest])))))

(deftest lower-producer-refuses-untrusted-boundaries
  (doseq [[reason changed]
          [[:lower/source-pins (dissoc source :record-pin)]
           [:lower/checker-receipt source]
           [:lower/dimension (assoc source :recomputed-vector [1])]
           [:lower/nonnegative (assoc source :recorded-vector [-1 2]
                                      :recomputed-vector [-1 2])]
           [:lower/recomputation-mismatch (assoc source :recomputed-vector [1/2 1/2])]
           [:lower/stop (assoc source :stop -1)]
           [:lower/temperature (assoc source :temperature 0)]]]
    (testing (name reason)
      (is (= reason (:reason (lower/produce changed
                                            (if (= reason :lower/checker-receipt)
                                              nil checker-pin))))))))
