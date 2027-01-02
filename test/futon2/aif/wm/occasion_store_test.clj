(ns futon2.aif.wm.occasion-store-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.occasion-log-test :as fixture]
            [futon2.aif.wm.occasion-store :as store]
            [futon2.aif.wm.saved-store-test :as disk]))

(def id "a")
(def opening {:id "first/0/0"
              :need {:mission id :scope [:row "initial"] :kind :work :version [:statement "hash" "statement"]}
              :at-boundary {:date 1 :place {:click "first" :move nil :trail 0}}
              :trigger "The first boundary."})

(def envelope {:form 1 :mission-id id :log [[:opened opening]] :pending []
               :trail 0 :through {:click "first" :move nil}})

(deftest an-eventless-boundary-is-persisted
  (#'disk/with-directory
    (fn [root]
      (let [next (assoc envelope :trail 1 :through {:click "first" :move 0})]
        (is (= {:missing true} (store/read-occasion root id)))
        (is (= :written (:status (store/write-occasion! root id nil envelope))))
        (is (= envelope (:value (store/read-occasion root id))))
        (is (= :written (:status (store/write-occasion! root id envelope next))))
        (is (= next (:value (store/read-occasion root id))))
        (is (= :stale (:refusal (store/write-occasion! root id envelope envelope))))
        (is (= next (:value (store/read-occasion root id))))
        (is (= :unchanged (:status (store/write-occasion! root id next next))))))))

(deftest a-pending-read-round-trips
  (let [result (get-in (fixture/two-facts :unknown) [:s1 :pending 0])
        value (assoc envelope :pending [(assoc-in result [:need :mission] id)])]
    (#'disk/with-directory
      (fn [root]
        (is (= :written (:status (store/write-occasion! root id nil value))))
        (is (= value (:value (store/read-occasion root id))))))))

(deftest a-malformed-file-is-refused-by-name
  (#'disk/with-directory
    (fn [root]
      (let [file (io/file (str root) "occasions" "a.edn")]
        (is (= :written (:status (store/write-occasion! root id nil envelope))))
        (doseq [[value reason] [[(assoc envelope :form 2) :occasion-form]
                                [(assoc envelope :mission-id "other") :mission-id]
                                [(assoc envelope :log [[:unknown {}]]) :malformed-event]
                                [(assoc envelope :pending [{}]) :occasion-pending]
                                [(assoc envelope :trail -1) :occasion-trail]
                                [(assoc envelope :through {:click "first" :move 1/2}) :occasion-through]]]
          (is (= reason (:refusal (store/write-occasion! root id envelope value))))
          (spit file (pr-str value))
          (is (= reason (:refusal (store/read-occasion root id))))
          (spit file (pr-str envelope)))
        (spit file "{")
        (is (= :edn (:refusal (store/read-occasion root id))))
        (is (= :mission-id (:refusal (store/read-occasion root "../a"))))
        (is (= :mission-id (:refusal (store/write-occasion! root "../a" nil envelope))))))))
