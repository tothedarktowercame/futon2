(ns futon2.aif.task-choice-eq11-test
  "R14 piece 0: the task choice reads the policy posterior and Da Costa 2020
  eq. 11 (R6; futon2 CLAUDE.md I-AIF), not the least G alone."
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.outer-select-test :as outer-select-test]
            [futon2.aif.task-policy-free-energy :as policy-f]))

(clojure.test/use-fixtures :each menu-fixture/with-fixture-constructor)

(def two-chains-and-a-single
  ;; :single has the least G. :c--chain-2 and :c--chain-3 both start with
  ;; T-b, each with a higher G than :single, so argmin-G takes T-a while the
  ;; summed posterior mass of T-b is larger.
  [{:id :single :cascade-id :single :pick "T-a" :G 1.0}
   {:id :c--chain-2 :cascade-id :c--chain-2 :pick "T-b" :G 1.2}
   {:id :c--chain-3 :cascade-id :c--chain-3 :pick "T-b" :G 1.2}])

(def all-enactable (constantly true))

(deftest two-chains-sharing-a-first-task-beat-a-single-lower-g-cascade
  (let [r (outer-select/policy-posterior-choice two-chains-and-a-single 3.0 all-enactable)
        pi (into {} (map (fn [[id t]] [id (:pi t)])) (:terms r))]
    (println :r14-p0-fixture {:pi pi :masses (:masses r) :action (:action r)
                              :beta (:beta r) :gamma (:gamma r)})
    (testing "the single cascade is the mode of pi and the least G"
      (is (> (pi :single) (pi :c--chain-2)))
      (is (= (pi :c--chain-2) (pi :c--chain-3))))
    (testing "eq. 11: the summed mass of T-b exceeds T-a's, so T-b is taken"
      (is (> (get-in r [:masses "T-b"]) (get-in r [:masses "T-a"])))
      (is (= "T-b" (get-in r [:action :task]))))))

(deftest posterior-terms-and-sources-are-recorded
  (let [r (outer-select/policy-posterior-choice two-chains-and-a-single 3.0 all-enactable)]
    (is (= #{:single :c--chain-2 :c--chain-3 policy-f/stopping-id} (set (keys (:terms r)))))
    (is (= :stop (get-in r [:terms policy-f/stopping-id :first-task])))
    (is (every? #(= 0.0 (:F %)) (vals (:terms r))) "click 1: F common, recorded as 0.0")
    (is (= :trial-epoch-1-common (:f-source r)))
    (is (= :uniform-start (:e-source r)))
    (is (apply = (map :ln-E (vals (:terms r)))) "uniform E")
    (is (= 1.0 (:beta-prior r)))
    (is (< (Math/abs (- 1.0 (reduce + (map :pi (vals (:terms r)))))) 1e-9))
    (testing "F common: pi equals pi-0"
      (doseq [t (vals (:terms r))]
        (is (< (Math/abs (- (:pi t) (:pi-0 t))) 1e-12))))))

(deftest argmax-runs-over-enactable-tasks-only
  (let [r (outer-select/policy-posterior-choice two-chains-and-a-single 3.0 #(= "T-a" %))]
    (testing "T-b is not enactable: T-a is taken; pi and the masses are unchanged"
      (is (= "T-a" (get-in r [:action :task])))
      (is (> (get-in r [:masses "T-b"]) (get-in r [:masses "T-a"]))))))

(deftest stopping-can-win-and-ties-abstain
  (let [r (outer-select/policy-posterior-choice
           [{:id :a :pick "T-a" :G 5.0}] 1.0 all-enactable)]
    (is (= :stop (get-in r [:action :task]))))
  (let [r (outer-select/policy-posterior-choice
           [{:id :a :pick "T-a" :G 2.0} {:id :b :pick "T-b" :G 2.0}] 9.0 all-enactable)]
    (is (= :tie (get-in r [:action :abstain])))))

(deftest select-enacts-the-eq11-choice-and-records-argmin-g-beside-it
  (let [r (outer-select/select outer-select-test/base-makeup outer-select-test/base-state
                               outer-select-test/base-observation)
        post (:policy-posterior r)]
    (println :r14-p0-select {:outcome (:outcome r) :pick (get-in r [:selection :selected :target])
                             :masses (:masses post) :action (:action post)
                             :argmin-g-choice (:argmin-g-choice r)})
    (is (map? post))
    (is (contains? r :argmin-g-choice))
    (is (= (get-in post [:action :task]) (get-in r [:selection :selected :target])))
    (is (= (:chosen-policy r) (some #(when (= (:id %) (:chosen-policy r)) (:id %))
                                    (:candidates post))))
    (is (contains? (get-in r [:choice-input-digest :covers]) :policy-posterior))))

(deftest a-pickless-entry-is-stopping-not-a-second-stop-policy
  ;; A cascade whose pick left the field scores as the empty policy; it must
  ;; not add a second share of mass to :stop.
  (let [r (outer-select/policy-posterior-choice
           [{:id :a :pick nil :G 3.0} {:id :b :pick "T-b" :G 2.0}] 3.0 all-enactable)]
    (is (= [:a] (:same-as-stopping r)))
    (is (= #{:b policy-f/stopping-id} (set (keys (:terms r)))))
    (is (= "T-b" (get-in r [:action :task])))))
