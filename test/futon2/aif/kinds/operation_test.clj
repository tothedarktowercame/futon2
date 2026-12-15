(ns futon2.aif.kinds.operation-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.kinds.operation :as operation]))

(def refs {:run {:path "data/run-1.edn" :sha256 "sha-run"}
           :lower {:path "data/lower-1.edn" :sha256 "sha-lower"}})

(deftest budgets-use-measurements-and-references
  (let [measurement (operation/timed :identity #(reduce + (range 100)))
        r (operation/assess {:record {:small true} :evidence-refs refs
                             :measurement measurement :max-record-bytes 1000
                             :max-latency-ms 1000})]
    (is (:valid? r))
    (is (pos? (get-in r [:receipt :elapsed-ns])))
    (is (pos? (get-in r [:measurement :record-bytes])))))

(deftest copies-and-exceeded-gates-are-visible-refusals
  (let [measurement {:elapsed-ns 2000000000}]
    (is (false? (:valid? (operation/assess
                          {:record (vec (range 100))
                           :evidence-refs {:run {:path "x" :sha256 "y" :copied-data "bad"}}
                           :measurement measurement :max-record-bytes 10
                           :max-latency-ms 1}))))))

(deftest inspection-summary-points-rather-than-copies
  (let [r (operation/inspection-summary
           {:run-id "run-1" :status :stopped :selected-action :pattern/a
            :record-ref (:run refs) :incident-ref {:path "incidents/run-1.txt" :sha256 "inc"}
            :residuals [:prospective-claims]})]
    (is (= :ready (:status r)))
    (is (= #{:schema/id :run/id :run-status :selected-action :record-ref
             :incident-ref :residuals}
           (set (keys (:summary r)))))))
