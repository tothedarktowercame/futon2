(ns wm-runtime-preflight-test
  (:require [clojure.test :refer [deftest is testing]]
            [clojure.java.io :as io]
            [futon2.aif.outer-state :as outer-state]
            [wm-runtime-preflight :as preflight]))

(defn temp-file [prefix]
  (doto (java.io.File/createTempFile prefix ".edn") .deleteOnExit))

(deftest admission-check-has-positive-and-single-defect-falsifiers
  (let [makeup-file (temp-file "wm-makeup")
        state-file (temp-file "wm-state")
        makeup (dissoc (outer-state/load-makeup
                        "/home/joe/code/futon2/data/wm-learning/outer-makeup.edn")
                       :makeup/sha256 :makeup/path)]
    (spit makeup-file (pr-str makeup))
    (let [loaded (outer-state/load-makeup makeup-file)]
      (spit state-file (pr-str (outer-state/init-state loaded)))
      (testing "matching durable state and disabled self-heal pass"
        (is (= :ready (:status (preflight/check
                                {:makeup-path makeup-file :state-path state-file
                                 :self-heal-config {:schema :wm/self-heal-runtime-v1
                                                    :enabled? false}})))))
      (testing "a changed makeup is refused before a click"
        (spit makeup-file (pr-str (update makeup :kappa inc)))
        (is (= :makeup-changed (:reason (preflight/check
                                         {:makeup-path makeup-file :state-path state-file
                                          :self-heal-config {:schema :wm/self-heal-runtime-v1
                                                             :enabled? false}})))))
      (testing "self-heal cannot silently become an ordinary-click behavior"
        (spit makeup-file (pr-str makeup))
        (is (= :refused (:status (preflight/check
                                  {:makeup-path makeup-file :state-path state-file
                                   :self-heal-config {:schema :wm/self-heal-runtime-v1
                                                      :enabled? true}}))))))))
