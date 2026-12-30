(ns futon2.aif.choice-facts-test
  "Shot 5, box S1, part 1: the facts of a choice come from one function,
  choice-facts/facts, for the judge's decision and the want decision alike;
  g-term-decomposition/from-result and selection-world's enumerated targets
  read through it.
  read through it."
  (:require [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.choice-facts :as choice-facts]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.g-term-decomposition :as decomposition]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.selection-world :as selection-world]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.test-support.runner-fixture :as fixture]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)

(use-fixtures
 :each
 (fn [f]
   (debugger/detach!)
   (try
     (binding [runner/*wm-status-reporting?* false]
       (with-redefs [tripwire/observe! (fn [& _])
                     runner/refuse-on-runner-source-drift! (fn [] nil)]
         (f)))
     (finally (debugger/detach!)))))

(def ^:private enumerated @#'selection-world/live-enumerated-targets)

(defn- with-decision [result decision]
  (assoc-in result [:checkpoints :selection :judgment :controller-decision] decision))

(deftest t4-a-decision-of-neither-shape-is-a-named-absence
  (doseq [[decision reason] [[{:action {:id :x :target "M-x"}}
                              :decision-is-neither-judge-law-nor-want-selection]
                             [nil :no-decision]]]
    (let [f (choice-facts/facts decision)]
      (println "T4" (pr-str decision) "->" (pr-str f))
      (is (= :absent (:status f)))
      (is (= reason (:reason f)))
      (is (not (contains? f :candidates)) "no empty candidate list")))
  (testing "the two readers keep their old answers for it"
    (is (= :no-recorded-cascade-selection
           (:reason (decomposition/from-result (with-decision {} {:action {:id :x}})))))
    (is (= [] (vec (enumerated {:action {:id :x}}))))))
