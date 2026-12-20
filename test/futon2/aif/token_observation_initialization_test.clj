(ns futon2.aif.token-observation-initialization-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.outer-state :as outer-state]
            [futon2.report.war-machine :as wm]))

(def mission
  {:id "M-live-token-fixture" :path "/tmp/M-live-token-fixture.md"
   :status-class :active
   :text "# Live token fixture\n- [ ] observe the want\n"
   :open-holes [{:id "M-live-token-fixture#one" :kind :unchecked-task
                 :line 2 :text "- [ ] observe the want"}]})

(deftest live-field-does-not-invent-token-initialization
  (let [sources (wm/live-cascade-source-map
                 (outer-state/load-makeup
                  "/home/joe/code/futon2/data/wm-learning/outer-makeup.edn")
                 [mission] [] "/tmp")]
    (is (not (contains? sources :token-initialization-policy)))
    (is (= #{"M-live-token-fixture"} (set (keys (:universes sources)))))
    (is (seq (get-in sources [:wants "M-live-token-fixture"])))
    (is (= :declared (get-in sources [:beta-by-context :WM :status])))))
