(ns futon2.aif.wm.action-construction-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.action-construction :as sut]
            [futon2.aif.wm.action-unit-roster :as roster]))

(defn- action-roster []
  (roster/produce
   {:selected-cascade-digest "sha256:selected"
    :compiled-cascade-digest "sha256:compiled"
    :occurrence-ids [[:learn 0] [:post 0]]
    :frontier [[:learn 0] [:post 0]]
    :co-application-witness
    {:source-pin "sha256:coherence"
     :members [[:learn 0] [:post 0]]}}))

(defn- input []
  (let [r (action-roster)]
    {:trial-id "click-1/action-1"
     :roster r
     :scores
     (mapv (fn [index {:keys [unit-id]}]
             {:unit-id unit-id
              :authority sut/score-authority
              :source-pin "sha256:action-model"
              :habit (if (= index 1) 4.0 1.0)
              :f 0.0
              :g (double index)})
           (range) (:candidates r))
     :beta 1.0
     :counts {:source-pin "sha256:counts" :observations 3}
     :witness {:source-pin "sha256:observation" :state :observed}
     :diagram-receipt
     {:schema sut/diagram-schema
      :claim-scope :structural-construction-not-G-or-enactment
      :source-pin "sha256:diagram-input"
      :result-digest "sha256:diagram-result"
      :roster-pin (:roster-pin r)
      :candidates (mapv (fn [{:keys [unit-id]}]
                          {:unit-id unit-id :application-count 1
                           :result-digest "sha256:result"})
                        (:candidates r))}}))

(defn- refusal-reason [f]
  (try (f) nil (catch clojure.lang.ExceptionInfo e (:reason (ex-data e)))))

(deftest constructs-one-generated-action-unit
  (let [decision (sut/produce (input))
        selected (:selected-unit decision)]
    (is (= sut/schema (:schema decision)))
    (is (= (:unit-id selected) (get-in decision [:trial :selected])))
    (is (= (:members selected) (:enacted-members decision)))
    (is (= (:members selected)
           (sut/require-enactment! decision (:members selected))))
    (is (= (:members selected)
           (sut/require-bound-decision!
            decision "sha256:selected" "sha256:compiled"
            [[:learn 0] [:post 0]])))))

(deftest refuses-incomplete-or-cross-layer-score-evidence
  (testing "every generated unit must be scored"
    (is (= :action-score-roster-mismatch
           (refusal-reason #(sut/produce (update (input) :scores pop))))))
  (testing "planning scores cannot silently become action G"
    (is (= :action-score-authority-invalid
           (refusal-reason
            #(sut/produce
              (assoc-in (input) [:scores 0 :authority]
                        :wm/cascade-shape-g-score-policy-v1))))))
  (testing "structural construction is independently pinned"
    (is (= :diagram-receipt-unpinned
           (refusal-reason #(sut/produce (dissoc (input) :diagram-receipt)))))))

(deftest diagram-receipt-must-cover-the-exact-roster
  (is (= :diagram-receipt-unpinned
         (refusal-reason
          #(sut/produce
            (update-in (input) [:diagram-receipt :candidates] pop)))))
  (is (= :diagram-receipt-unpinned
         (refusal-reason
          #(sut/produce
            (assoc-in (input) [:diagram-receipt :claim-scope]
                      :also-proves-G))))))

(deftest selected-members-and-enacted-members-cannot-diverge
  (let [decision (sut/produce (input))]
    (is (= :selected-enacted-mismatch
           (refusal-reason
            #(sut/require-enactment! decision [[:forged 0]]))))))

(deftest decision-cannot-cross-cascade-or-frontier-boundaries
  (let [decision (sut/produce (input))]
    (is (= :selected-cascade-mismatch
           (refusal-reason
            #(sut/require-bound-decision!
              decision "sha256:other" "sha256:compiled"
              [[:learn 0] [:post 0]]))))
    (is (= :compiled-cascade-mismatch
           (refusal-reason
            #(sut/require-bound-decision!
              decision "sha256:selected" "sha256:other"
              [[:learn 0] [:post 0]]))))
    (let [changed (-> decision
                      (assoc-in [:selected-unit :members] [[:outside 0]])
                      (assoc :enacted-members [[:outside 0]]))]
      (is (= :selected-unit-outside-frontier
             (refusal-reason
              #(sut/require-bound-decision!
                changed "sha256:selected" "sha256:compiled"
                [[:learn 0] [:post 0]])))))))
