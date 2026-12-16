(ns futon2.aif.action-decision-resolution-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.wm.action-construction :as construction]
            [futon2.aif.wm.action-unit-roster :as roster]))

(defn- construction-input []
  (let [r (roster/produce
           {:selected-cascade-digest "sha256:selected"
            :compiled-cascade-digest "sha256:compiled"
            :occurrence-ids [[:learn 0]]
            :frontier [[:learn 0]]})]
    {:trial-id "click/action"
     :roster r
     :scores (mapv (fn [{:keys [unit-id]}]
                     {:unit-id unit-id
                      :authority construction/score-authority
                      :source-pin "sha256:model"
                      :habit (if (empty? (:members (first
                                                   (filter #(= unit-id (:unit-id %))
                                                           (:candidates r)))))
                               1.0 2.0)
                      :f 0.0 :g 0.0})
                   (:candidates r))
     :beta 1.0
     :counts {:source-pin "sha256:counts" :n 1}
     :witness {:source-pin "sha256:world"}
     :diagram-receipt
     {:schema construction/diagram-schema
      :claim-scope :structural-construction-not-G-or-enactment
      :source-pin "sha256:host"
      :result-digest "sha256:result"
      :roster-pin (:roster-pin r)
      :candidates (mapv (fn [{:keys [unit-id]}]
                          {:unit-id unit-id :application-count 1
                           :result-digest "sha256:application"})
                        (:candidates r))}}))

(deftest construction-input-is-the-production-decision-producer
  (let [resolved (runtime/resolve-action-decision
                  {:action-construction-input (construction-input)})]
    (is (= :ready (:status resolved)))
    (is (= :constructed (:source resolved)))
    (is (= construction/schema (get-in resolved [:decision :schema])))))

(deftest decision-source-is-fail-closed
  (testing "absence is not an implicit whole-frontier policy"
    (is (= :action-decision-absent
           (:kind (runtime/resolve-action-decision {})))))
  (testing "two sources cannot race"
    (is (= :action-decision-source-ambiguous
           (:kind (runtime/resolve-action-decision
                   {:action-decision {:schema construction/schema}
                    :action-construction-input (construction-input)})))))
  (testing "malformed evidence stays typed"
    (is (= :action-construction-refused
           (:kind (runtime/resolve-action-decision
                   {:action-construction-input
                    (dissoc (construction-input) :diagram-receipt)}))))))
