(ns futon2.aif.chain-epoch-predictions-test
  "R14 piece 2a: a chain predicts one ending per click epoch (Parr 2022
  B.3/B.4: from tau = 2 the policy's states roll forward under its own
  B_pi tau; D enters only at tau = 1)."
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.outer-select-test :as outer-select-test]
            [futon2.aif.selection-canonical-g :as sg]))

(clojure.test/use-fixtures :each menu-fixture/with-fixture-constructor)

(def chain-entry
  ;; Pick 2's units require [T-1 :can-begin], which only pick 1's patterns
  ;; produce: pick 2's acceptance depends on pick 1's produced tokens.
  {:id :chain :patterns ["only-what-can-start-now"]
   :pick "T-1" :picks ["T-1" "T-2"]
   :relation-class :associated :relation-classes [:associated :focus]})

(def facts {"T-1" {:status :ready} "T-2" {:status :ready}})

(defn- chain-qs []
  (get-in (sg/score [chain-entry] facts sg/interpretations)
          [:by-id :chain :ending-predictions]))

(deftest epoch-two-rolls-from-epoch-one-not-from-a-new-d
  (let [qs (chain-qs)
        fresh (binding [sg/*epoch-start* :initial-belief] (chain-qs))]
    (println :r14-2a {:epoch-1 (first qs) :epoch-2-from-epoch-1 (second qs)
                      :epoch-2-from-fresh-d (second fresh)})
    (is (= 2 (count qs)) "one ending per pick")
    (is (= {:related 1} (first qs)) "epoch 1: pick 1's class, as piece 1")
    (testing "B.4: epoch 2 starts from epoch 1's predicted state, where
    [T-1 :can-begin] holds, so pick 2 can begin and emits its class"
      (is (= {:focused 1} (second qs))))
    (testing "the same step from a fresh D: [T-1 :can-begin] is absent, pick 2
    never begins, the channel emits stop-the-line"
      (is (= {:stop-the-line 1} (second fresh)))
      (is (not= (second qs) (second fresh))))))

(deftest single-pick-and-stopping-record-one-element
  (let [r (sg/score [(-> chain-entry (dissoc :picks :relation-classes) (assoc :id :one))]
                    facts sg/interpretations)]
    (is (= 1 (count (get-in r [:by-id :one :ending-predictions]))))
    (is (= [{:stop-the-line 1}] (get-in r [:stopping :ending-predictions])))))

(deftest missing-pick-relation-class-is-typed
  (let [qs (get-in (sg/score [(dissoc chain-entry :relation-classes)] facts sg/interpretations)
                   [:by-id :chain :ending-predictions])]
    (is (= {:related 1} (first qs)))
    (is (= {:status :no-ending-prediction :epoch 2 :pick "T-2"
            :reason :pick-relation-class-absent}
           (second qs)))))

(def chain-makeup
  {:cascades [{:id :start :patterns ["only-what-can-start-now"] :steps [:ready-gate]}
              {:id :discover :patterns ["find-out-before-building"]
               :steps [{:gate-status :undetermined}]}]})

(def chain-obs
  {:focus "M-focus"
   :relation (fn [_ _] :associated)
   :field [{:target "T-10" :reach 1/2 :reach-source :default-reach}
           {:target "T-08" :reach 1/2 :reach-source :default-reach}]
   :facts {"T-08" {:status :ready :unblocks 0 :cone 0 :rank 1}
           "T-10" {:status :ready :unblocks 0 :cone 0 :rank 3}}})

(deftest first-epoch-is-piece-one-ending-prediction-for-every-entry
  (doseq [[label r] [["single-pick" (outer-select/select outer-select-test/base-makeup
                                                         outer-select-test/base-state
                                                         outer-select-test/base-observation)]
                     ["chain" (outer-select/select chain-makeup outer-select-test/base-state chain-obs)]]]
    (testing label
      (is (seq (:benefit-entries r)))
      (doseq [e (:benefit-entries r)]
        (is (vector? (:ending-predictions e)) (pr-str (:entry-id e)))
        (is (= (:ending-prediction e) (first (:ending-predictions e))) (pr-str (:entry-id e))))
      (doseq [c (:cascades r)
              :let [t (get-in c [:prediction :trajectory])]]
        (is (= (:ending-prediction t) (first (:ending-predictions t))) (pr-str (:id c)))
        (is (= (count (or (get-in c [:chain :picks]) [(:pick c)]))
               (count (:ending-predictions t)))
            (pr-str (:id c))))
      (let [t (get-in r [:abstention :prediction :trajectory])]
        (is (= [(:ending-prediction t)] (:ending-predictions t)))))))

(deftest chains-on-the-fixture-menu-carry-k-predictions
  (let [r (outer-select/select chain-makeup outer-select-test/base-state chain-obs)
        chains (filter :chain (:cascades r))]
    (is (seq chains))
    (doseq [c chains
            :let [qs (get-in c [:prediction :trajectory :ending-predictions])]]
      (println :r14-2a-fixture (:id c) (get-in c [:chain :picks]) qs)
      (is (= (get-in c [:chain :depth]) (count qs)))
      (is (every? map? qs)))))
