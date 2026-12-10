(ns futon2.aif.chain-epoch-predictions-test
  "R14 piece 2a: a chain predicts one ending per click epoch (Parr 2022
  B.3/B.4: from tau = 2 the policy's states roll forward under its own
  B_pi tau; D enters only at tau = 1)."
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.outer-select-test :as outer-select-test]
            [futon2.aif.selection-canonical-g :as sg]
            [futon2.aif.selection-shared-prediction :as sp]))

(clojure.test/use-fixtures :each menu-fixture/with-fixture-constructor)

(def chain-entry
  ;; Pick 2's units require [T-1 :can-begin], which only pick 1's patterns
  ;; produce: pick 2's acceptance depends on pick 1's produced tokens.
  {:id :chain :patterns ["only-what-can-start-now"]
   :pick "T-1" :picks ["T-1" "T-2"]
   :relation-class :associated :relation-classes [:associated :focus]})

(def facts {"T-1" {:status :ready} "T-2" {:status :ready}})

(defn- chain-row []
  (get-in (sg/score [chain-entry] facts sg/interpretations) [:by-id :chain]))

(defn- chain-qs [] (:ending-predictions (chain-row)))

(defn- piece-one-q
  "Piece 1's value: the row's own horizon class (the whole-chain rollout for
  a chain), read by ending-prediction without the per-epoch vector."
  [row]
  (sp/ending-prediction (dissoc row :ending-predictions)))

(deftest epoch-two-rolls-from-epoch-one-not-from-a-new-d
  (let [row (chain-row)
        qs (:ending-predictions row)
        fresh (binding [sg/*epoch-start* :initial-belief] (chain-qs))]
    (println :r14-2a-epoch1 {:q1-whole-chain-old (piece-one-q row)
                             :q1-pick-1-only-new (first qs)
                             :q2-from-epoch-1 (second qs)
                             :q2-from-fresh-d (second fresh)})
    (is (= 2 (count qs)) "one ending per pick")
    (is (= {:related 1} (first qs)) "epoch 1: pick 1's class, from pick 1 alone")
    (is (= (first qs) (sp/ending-prediction row))
        ":ending-prediction of a chain row is the per-pick q_1")
    (testing "B.4: epoch 2 starts from epoch 1's predicted state, where
    [T-1 :can-begin] holds, applies pick 2, and emits pick 2's class"
      (is (= {:focused 1} (second qs))))
    (testing "the same step from a fresh D: [T-1 :can-begin] is absent, pick 2
    never begins, the channel emits stop-the-line"
      (is (= {:stop-the-line 1} (second fresh)))
      (is (not= (second qs) (second fresh))))))

(deftest epoch-one-of-a-chain-does-not-apply-pick-two
  ;; The literal plant asked for (a pick-2 unit that would change the
  ;; epoch-1 ending if it fired) cannot be built here: tokens are
  ;; target-qualified, so pick 2's units write only [T-2 _] tokens, while
  ;; pick 1's ending reads [T-1 :can-begin] and [T-1 :benefit-below]; and
  ;; every pick-2 unit requires [T-1 :can-begin], so it can only fire once
  ;; pick 1's ending is already its class. What epoch 1 applies is checked
  ;; directly instead: the units it ran, and what they fire from D.
  (let [row (chain-row)
        [e1 e2] (:epoch-units row)
        on (fn [t] (fn [units] (filter #(= t (second %)) units)))]
    (is (seq e1))
    (is (empty? ((on "T-2") e1)) "epoch 1 runs no unit on pick 2")
    (is (= e1 ((on "T-1") e1)))
    (is (= e2 ((on "T-2") e2)) "epoch 2 runs pick 2's units only")
    (testing "from D, epoch 1 fires pick 1 only; the whole chain fires pick 2 too"
      (let [d (into #{} (mapcat #(sg/fact-tokens % (facts %))) ["T-1" "T-2"])
            whole (sg/fired-units (sg/candidate sg/interpretations chain-entry) d 2)
            first-only (sg/fired-units (sg/epoch-candidate sg/interpretations chain-entry 0) d 2)]
        (is (seq ((on "T-2") whole)))
        (is (empty? ((on "T-2") first-only)))))))

(deftest single-pick-and-stopping-record-one-element
  (let [r (sg/score [(-> chain-entry (dissoc :picks :relation-classes) (assoc :id :one))]
                    facts sg/interpretations)]
    (is (= 1 (count (get-in r [:by-id :one :ending-predictions]))))
    ;; H1 (e7cee6e29): the stop model's null outcome is
    ;; :ending/not-yet-evaluated (was {:stop-the-line 1}).
    (is (= [{:ending/not-yet-evaluated 1}] (get-in r [:stopping :ending-predictions])))
    (testing "q_1 is piece 1's value for a single pick and for stopping"
      (is (= [(piece-one-q (get-in r [:by-id :one]))]
             (get-in r [:by-id :one :ending-predictions])))
      (is (= (piece-one-q (get-in r [:by-id :one]))
             (sp/ending-prediction (get-in r [:by-id :one]))))
      (is (= [(:prediction (last (get-in r [:stopping :certificate :steps])))]
             (get-in r [:stopping :ending-predictions]))))))

(deftest missing-pick-relation-class-is-typed
  (let [qs (get-in (sg/score [(dissoc chain-entry :relation-classes)] facts sg/interpretations)
                   [:by-id :chain :ending-predictions])]
    (is (= {:related 1} (first qs)))
    (is (= {:status :no-ending-prediction :epoch 2 :pick "T-2"
            :reason :pick-relation-class-absent}
           (second qs)))))

;; :eta-e :omega-e :e-seed: select reads the learned E from them since
;; E-kimi-task-587 (5bd42d917); there is no default rate.
(def chain-makeup
  {:eta-e 1 :omega-e 9/10 :e-seed 1
   :cascades [{:id :start :patterns ["only-what-can-start-now"] :steps [:ready-gate]}
              {:id :discover :patterns ["find-out-before-building"]
               :steps [{:gate-status :undetermined}]}]})

(def chain-obs
  {:focus "M-focus"
   :relation (fn [_ _] :associated)
   :field [{:target "T-10" :reach 1/2 :reach-source :default-reach}
           {:target "T-08" :reach 1/2 :reach-source :default-reach}]
   :facts {"T-08" {:status :ready :unblocks 0 :cone 0 :rank 1}
           "T-10" {:status :ready :unblocks 0 :cone 0 :rank 3}}})

(deftest first-epoch-is-the-recorded-ending-prediction-for-every-entry
  ;; :ending-prediction is the first element of :ending-predictions for
  ;; every entry; for a single pick or stopping that is piece 1's value
  ;; (single-pick-and-stopping-record-one-element), for a chain it is the
  ;; per-pick q_1.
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
        ;; R14 piece 1: every policy's predictions are padded to the trial
        ;; length T = max-chain-depth with the empty action.
        (is (= outer-select/max-chain-depth (count (:ending-predictions t)))
            (pr-str (:id c)))
        ;; H1 held epoch (7bf98c71f): a padded epoch holds the last real
        ;; epoch's state (B identity) and emits under its model, so every
        ;; padded q equals the last real q (was {:stop-the-line 1}). On these
        ;; fixtures: :first [focused x3], :second (pick M-unknown, whose own
        ;; channel emits stop-the-line) [stop-the-line x3], :start
        ;; [related x3], :start--chain-2 [related related related], and the
        ;; pickless :discover is stopping: [not-yet-evaluated x3].
        (let [k (count (or (get-in c [:chain :picks]) [(:pick c)]))
              qs (:ending-predictions t)]
          (is (every? #{(nth qs (dec k))} (drop k qs)) (pr-str (:id c)))))
      (let [t (get-in r [:abstention :prediction :trajectory])]
        (is (= (vec (repeat outer-select/max-chain-depth (:ending-prediction t)))
               (:ending-predictions t)))))))

(deftest chains-on-the-fixture-menu-carry-k-predictions
  (let [r (outer-select/select chain-makeup outer-select-test/base-state chain-obs)
        chains (filter :chain (:cascades r))]
    (is (seq chains))
    (doseq [c chains
            :let [qs (get-in c [:prediction :trajectory :ending-predictions])]]
      (println :r14-2a-fixture (:id c) (get-in c [:chain :picks]) qs)
      (is (= outer-select/max-chain-depth (count qs)) "padded to T (R14 piece 1)")
      ;; H1 held epoch: padded epochs repeat the last pick's q (here
      ;; :start--chain-2, [related related related]); was {:stop-the-line 1}.
      (is (every? #{(nth qs (dec (get-in c [:chain :depth])))}
                  (drop (get-in c [:chain :depth]) qs)))
      (is (every? map? qs)))))
