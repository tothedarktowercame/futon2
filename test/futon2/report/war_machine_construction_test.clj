(ns futon2.report.war-machine-construction-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.outer-state :as outer-state]
            [futon2.aif.wm.construction-inputs :as construction-inputs]
            [futon2.report.war-machine :as wm]))

(def mission
  {:id "M-live-construction-fixture"
   :path "/tmp/M-live-construction-fixture.md"
   :status-class :active
   :text "# Live construction fixture\n- [ ] publish an interpretation\n"
   :open-holes [{:id "M-live-construction-fixture#one"
                 :kind :unchecked-task :line 2
                 :text "- [ ] publish an interpretation"}]})

(def makeup-path "/home/joe/code/futon2/data/wm-learning/outer-makeup.edn")

(deftest live-mission-is-the-construction-source
  (let [makeup (outer-state/load-makeup makeup-path)
        sources (wm/live-cascade-source-map makeup [mission] [] "/tmp")
        assembled (construction-inputs/assemble-cascade-problems
                   {:targets [(:id mission)] :sources sources})]
    (is (= #{(:id mission)} (set (keys (:universes sources)))))
    (is (empty? (:problems assembled))
        "a mission without a published interpretation does not invent a problem")
    (is (= :outer-makeup
           (get-in (construction-inputs/resolve-cascade-horizon
                    sources [(:id mission)])
                   [:authority :source])))))

(deftest absent-published-interpretation-does-not-invent-a-candidate
  (let [sources (wm/live-cascade-source-map (outer-state/load-makeup makeup-path)
                                             [mission] [] "/tmp")
        assembled (construction-inputs/assemble-cascade-problems
                   {:targets [(:id mission)] :sources sources})
        problem (first (:problems assembled))]
    (is (empty? (:constructed-candidates problem)))
    (is (empty? (get-in problem [:cascade-problem :interpretations])))))
