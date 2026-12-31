(ns futon2.aif.wm.mission-live-labels-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.mission-files :as files]))

(deftest live-labels
  (let [missions (:missions (files/load-missions-from-files files/default-code-root))
        bad (sort (map #(get-in % [:source :path]) (filter :unlabelled? missions)))]
    (is (seq missions) (str "No mission files read under " files/default-code-root))
    (is (empty? bad) (str "Expected OPEN or CLOSED in " (pr-str bad)))))
