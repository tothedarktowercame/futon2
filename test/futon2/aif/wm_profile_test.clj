(ns futon2.aif.wm-profile-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm-profile :as profile]))

(def conforming
  {:schema/id profile/schema
   :layers profile/layers
   :direct-edges profile/edges
   :task {:selected "T-1" :counts-pin "task-counts"
          :temperature-pin "task-beta" :witness-pin "task-witness"}
   :planning {:task "T-1" :selected-cascade "cascade-1"
              :counts-pin "planning-counts" :temperature-pin "planning-beta"
              :witness-pin "planning-witness"}
   :action {:task "T-1" :cascade "cascade-1" :selected-policy "square-a"
            :generated-policies #{"square-a" "square-b"}
            :process-pin "action-process"}
   :authority {:lean-revision "lean-sha" :hazel-revision "hazel-sha"}
   :provenance {:task-roster "task-roster-sha"
                :cascade-roster "cascade-roster-sha"
                :action-roster "action-roster-sha"}})

(deftest conforming-three-layer-profile-passes
  (let [r (profile/check conforming)]
    (is (:valid? r) (pr-str r))
    (is (every? true? (vals (:clauses r))))))

(deftest lean-structural-falsifiers-refuse
  (doseq [[label bad clause]
          [[:missing-construction
            (assoc conforming :layers [:task-selection :action-selection])
            :exact-layer-inventory]
           [:direct-task-to-action
            (assoc conforming :direct-edges [[:task-selection :action-selection]
                                              [:cascade-construction :action-selection]])
            :exact-conditioning-edges]
           [:swapped-layers
            (assoc conforming :layers [:cascade-construction :task-selection
                                       :action-selection])
            :exact-layer-inventory]
           [:fourth-layer
            (update conforming :layers conj :action-selection)
            :exact-layer-inventory]]]
    (testing (name label)
      (let [r (profile/check bad)]
        (is (false? (:valid? r)))
        (is (false? (get-in r [:clauses clause])))))))

(deftest coupling-and-provenance-falsifiers-refuse
  (doseq [[bad clause]
          [[(assoc-in conforming [:action :cascade] "unrelated")
            :selected-cascade-enacted]
           [(assoc-in conforming [:action :selected-policy] "outside")
            :action-policy-generated]
           [(assoc-in conforming [:planning :counts-pin] "")
            :aif-projections-pinned]
           [(assoc conforming :provenance {}) :provenance-pinned]]]
    (let [r (profile/check bad)]
      (is (false? (:valid? r)))
      (is (false? (get-in r [:clauses clause]))))))
