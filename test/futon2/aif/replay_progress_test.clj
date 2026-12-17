(ns futon2.aif.replay-progress-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.replay-progress :as replay])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(defn- temp-dir []
  (str (.toFile (Files/createTempDirectory
                 "wm-replay-progress-" (make-array FileAttribute 0)))))

(deftest replay-recording-is-off-by-default
  (let [opts {:run-id "off" :run-record-dir (temp-dir)}]
    (is (nil? (replay/phase-event! opts
                                   {:phase :selection :transition :end :at "t"})))
    (is (not (.exists (replay/progress-file opts))))))

(deftest enabled-recording-is-compact-ordered-and-digest-chained
  (let [opts {:run-id "on" :run-record-dir (temp-dir)
              :replay-recording? true}
        first-result (replay/phase-event! opts
                                          {:phase :selection :transition :end :at "t1"})
        second-result (replay/checkpoint-event! opts :construction {:judgment {:x 1}})
        events (replay/read-events opts)]
    (is (= 2 (count events)))
    (is (= :task-selected (get-in events [0 :payload :milestone])))
    (is (= :action-constructed (get-in events [1 :payload :milestone])))
    (is (= (:sha256 (first events)) (:previous-sha256 (second events))))
    (is (= (:sha256 first-result) (:sha256 (first events))))
    (is (= (:sha256 second-result) (:sha256 (second events))))
    (is (nil? (get-in events [1 :payload :cell])))))
