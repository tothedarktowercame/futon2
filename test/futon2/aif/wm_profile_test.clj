(ns futon2.aif.wm-profile-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm-layer-trial :as layer-trial]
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
   :authority {:lean-revision "lean-sha" :hazel-engine-revision "hazel-sha" :hazel-rooms-revision "hazel-sha-rooms"}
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

(deftest assembler-preserves-three-receipts-without-defaults
  (let [assembled
        (profile/assemble!
         {:task-trial (:task conforming)
          :planning-trial (:planning conforming)
          :action-trial (:action conforming)
          :authority (:authority conforming)
          :provenance (:provenance conforming)})]
    (is (= conforming assembled))
    (is (:valid? (profile/check assembled)))
    (doseq [[missing clause]
            [[:task-trial :task-to-planning]
             [:planning-trial :task-to-planning]
             [:action-trial :planning-to-action-task]
             [:authority :authority-pinned]
             [:provenance :provenance-pinned]]]
      (let [failure (try
                      (profile/assemble!
                       (dissoc {:task-trial (:task conforming)
                                :planning-trial (:planning conforming)
                                :action-trial (:action conforming)
                                :authority (:authority conforming)
                                :provenance (:provenance conforming)}
                               missing))
                      nil
                      (catch clojure.lang.ExceptionInfo e e))
            data (ex-data failure)]
        (if (= missing :provenance)
          (do (is (= :wm-profile/invalid-carrier (:kind data)))
              (is (false? (get-in data [:check :clauses clause]))))
          (do (is (= :wm-profile/incomplete-receipts (:kind data)))
              (is (seq (:gaps data)))))))))

(deftest producer-diagnostic-names-the-unbuilt-trials
  (let [partial {:task-trial (:task conforming)
                 :planning-trial {:task "T-1" :selected-cascade "cascade-1"}
                 :action-trial {:task "T-1" :cascade "cascade-1"}
                 :authority (:authority conforming)}]
    (is (= [[:planning-trial :counts-pin]
            [:planning-trial :temperature-pin]
            [:planning-trial :witness-pin]
            [:action-trial :selected-policy]
            [:action-trial :generated-policies]
            [:action-trial :process-pin]]
           (profile/receipt-gaps partial)))
    (let [failure (try
                    (profile/assemble! partial)
                    nil
                    (catch clojure.lang.ExceptionInfo e e))]
      (is (= :wm-profile/incomplete-receipts (:kind (ex-data failure))))
      (is (= (profile/receipt-gaps partial) (:gaps (ex-data failure)))))))

(defn- layer [role id candidates]
  (layer-trial/produce
   {:role role :trial-id id :roster-pin (str "sha256:" id)
    :beta 1.0 :counts (zipmap (map :id candidates) (repeat 1))
    :witness {:source-pin (str "sha256:witness-" id)}
    :candidates candidates}))

(deftest three-finite-trials-join-without-parallel-identities
  (let [candidate (fn [id g] {:id id :habit 1 :f 0 :g g})
        task (layer :task-selection "task/run-1"
                    [(candidate "T-1" 0.1) (candidate "T-2" 0.9)])
        planning (layer :cascade-construction "planning/run-1"
                        [(candidate "cascade-1" 0.1) (candidate "cascade-2" 0.9)])
        action (layer :action-selection "action/run-1"
                      [(candidate "square-a" 0.1) (candidate "square-b" 0.9)])
        joined (profile/assemble-from-layer-trials!
                {:task-trial task :planning-trial planning :action-trial action
                 :authority (:authority conforming)
                 :provenance (:provenance conforming)})]
    (is (:valid? (profile/check joined)))
    (is (= ["T-1" "T-1" "T-1"]
           [(get-in joined [:task :selected])
            (get-in joined [:planning :task])
            (get-in joined [:action :task])]))
    (is (= ["cascade-1" "cascade-1"]
           [(get-in joined [:planning :selected-cascade])
            (get-in joined [:action :cascade])]))
    (is (= #{"square-a" "square-b"}
           (get-in joined [:action :generated-policies])))
    (let [failure (try
                    (profile/assemble-from-layer-trials!
                     {:task-trial task :planning-trial planning
                      :action-trial (assoc action :role :cascade-construction)
                      :authority (:authority conforming)
                      :provenance (:provenance conforming)})
                    nil
                    (catch clojure.lang.ExceptionInfo e e))]
      (is (= :wm-profile/layer-trial-role-mismatch (:kind (ex-data failure)))))))

(deftest effect-boundary-is-fail-closed
  (let [calls (atom [])
        effect #(swap! calls conj :called)]
    (is (= [:called] (profile/authorize-effect! conforming effect)))
    (is (= [:called] @calls))
    (doseq [[carrier kind]
            [[nil :wm-profile/carrier-absent-before-effect]
             [(assoc-in conforming [:action :selected-policy] "outside")
              :wm-profile/carrier-invalid-before-effect]]]
      (let [failure (try
                      (profile/authorize-effect! carrier effect)
                      nil
                      (catch clojure.lang.ExceptionInfo e e))]
        (is (= kind (:kind (ex-data failure))))
        (is (= [:called] @calls)
            "a refused profile must not invoke the external effect")))
    (let [failure (try
                    (profile/authorize-effect! conforming :not-a-function)
                    nil
                    (catch clojure.lang.ExceptionInfo e e))]
      (is (= :wm-profile/effect-port-invalid (:kind (ex-data failure))))
      (is (= [:called] @calls)))))
