(ns futon2.aif.generic.belief-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.belief-reuse :as reuse]
            [futon2.aif.generic.free-energy :as free-energy]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.test-source :as source]))

(def arithmetic-model
  {:states [:s0 :s1] :observations [:o0 :o1] :actions [:u0 :u1]
   :A [[9/10 1/10] [1/5 4/5]]
   :B [[[4/5 1/5] [1/10 9/10]]
       [[1/5 4/5] [9/10 1/10]]]
   :D [3/4 1/4]
   :C [[1/2 1/2] [1/2 1/2] [1/2 1/2]]
   :preference-extension :repeat-last
   :E {:policies [[0 0] [0 1] [1 0] [1 1]] :weights [1 1 1 1]}
   :beta-prior 1 :horizon 2})

(deftest soft-update-by-hand
  ;; Prior [1/2 1/3 1/6] times [1/2 1/4 1] gives [1/4 1/12 1/6].
  ;; Evidence 1/2 gives [1/2 1/6 1/3]. The transition rotates the
  ;; prediction to [1/3 1/2 1/6]. The second joint [0 1/4 1/6]
  ;; sums to 5/12, so the posterior is [0 3/5 2/5].
  (let [m {:D [1/2 1/3 1/6] :B [[[0 1 0] [0 0 1] [1 0 0]]]}
        messages [(model/received :soft (source/point-receipt [1/2 1/4 1] 2)) (model/received :soft (source/point-receipt [0 1/2 1] 2))]]
    (is (= [1/2 1/6 1/3] (belief/belief-under m [0 0] messages 0)))
    (is (= [0 3/5 2/5] (belief/belief-under m [0 0] messages 1)))))

(deftest situated-plan-scores-finish-marginal
  (let [m {:D [1/4 1/4 1/4 1/4]}
        messages [(model/received :soft (source/point-receipt [1 1/10 1/10 1/10] 2))]]
    (is (= [10/13 1/13 1/13 1/13] (belief/belief-under m [0] messages 0)))))

(deftest soft-zero-evidence-stays-nil
  (let [m (assoc arithmetic-model :D [1 0])
        messages [(model/received :soft (source/point-receipt [0 1] 2)) (model/received :soft (source/point-receipt [1 1] 2))]]
    (is (nil? (belief/belief-under m [0 0] messages 0)))
    (is (nil? (belief/belief-under m [0 0] messages 1)))
    (is (= :invalid-soft-likelihood
           (:reason (belief/belief-under m [0 0] [{:kind :soft :likelihood [1]}] 0))))))

(deftest observation-index-guards-malformed-model
  (let [valid (belief/belief-under arithmetic-model [0 0]
                                  [(model/received :said 0)] 0)
        malformed (belief/belief-under (assoc arithmetic-model
                                               :observations '(:o0 :o1))
                                      [0 0] [(model/received :said 0)] 0)]
    (is (vector? valid))
    (is (= {:status :refused :reason :unknown-observation :value 0}
           malformed))))

(deftest predicted-state-requires-distributions
  (is (thrown-with-msg? AssertionError #"stochastic\?|validated-transition\?"
                        (belief/predicted-state [[2]] [1])))
  (is (thrown-with-msg? AssertionError #"stochastic\?|validated-transition\?"
                        (belief/predicted-state [[2 -1] [0 1]] [1 0])))
  (is (thrown-with-msg? AssertionError #"distribution\? p"
                        (belief/predicted-state [[1]] [2])))
  (is (thrown-with-msg? AssertionError #"distribution\? p"
                        (belief/predicted-state [[1 0] [0 1]] [-1 2])))
  (is (thrown-with-msg? AssertionError #"count B-u"
                        (belief/predicted-state [[1] [1]] [1])))
  (is (= [1/3 2/3] (belief/predicted-state [[1/3 2/3] [1 0]] [1 0]))))

(deftest predicted-state-multiplies-by-transition
  ;; [3/4 1/4] pushed through [[4/5 1/5] [1/10 9/10]] = [5/8 3/8].
  ;; Lean: row1_predictedState, mathlib4 DarkTower/WarMachine/GenericFixtures.lean (darktower 776272e79e).
  (is (= [5/8 3/8]
         (belief/predicted-state [[4/5 1/5] [1/10 9/10]] [3/4 1/4]))))

(deftest observation-and-exact-update-are-hand-computed
  ;; P(o0)=9/10*5/8 + 1/5*3/8 = 51/80; posterior=[45/51 6/51].
  ;; Lean: row2_evidence, row2_bayesUpdate, mathlib4 DarkTower/WarMachine/GenericFixtures.lean (darktower 776272e79e).
  (is (= 51/80 (belief/observation-probability
                (:A arithmetic-model) (get (:B arithmetic-model) 0) 0 (:D arithmetic-model))))
  (is (= [15/17 2/17] (belief/exact-belief-update
                        (:A arithmetic-model) (get (:B arithmetic-model) 0)
                        0 (:D arithmetic-model)))))

(deftest rollout-and-outcome-follow-policy-actions
  (is (= [5/8 3/8] (belief/rollout-state arithmetic-model [0 1] 1)))
  (is (= 51/80 (belief/predicted-outcome arithmetic-model [0 1] 1 0))))

(deftest predicted-outcomes-agree-with-single-outcome-projection
  (let [policy [0 1]
        outcomes (range (count (:observations arithmetic-model)))]
    (doseq [n [0 1 2]]
      (let [expected (mapv #(belief/predicted-outcome arithmetic-model policy n %) outcomes)]
        (is (= expected (belief/predicted-outcomes arithmetic-model policy n)))
        (is (= expected (belief/predicted-outcomes
                         arithmetic-model (belief/rollout-state arithmetic-model policy n))))))))

(deftest zero-probability-becomes-and-stays-nil
  ;; Lean: the single update is row3_zero_evidence / row3_bayesUpdate_none
  ;; (darktower 776272e79e). The two beliefUnder lines over [said 1, nothing] are
  ;; row3_received_belief_zero / row3_received_belief_one (beliefUnderReceived = none),
  ;; mathlib4 DarkTower/WarMachine/GenericFixtures.lean (darktower cfffcf8e74).
  ;; Lean also states row3_received_stepFreeEnergy_one (step F at 1 = top).
  (let [m (assoc arithmetic-model :A [[1 0] [1 0]])
        observations [(model/received :said 1) (model/received :nothing)]]
    (is (nil? (belief/exact-belief-update (:A m) (get (:B m) 0) 1 (:D m))))
    (is (nil? (belief/belief-under m [0 1] observations 0)))
    (is (nil? (belief/belief-under m [0 1] observations 1)))
    ;; row3_received_stepFreeEnergy_one: no belief before the nothing step, so F is top.
    (is (= true (:top (free-energy/step-free-energy 8 m [0 1] observations 1))))))

(deftest nothing-keeps-prediction-and-policies-diverge-through-b
  ;; Lean, whole row over [nothing, nothing], policy [0 0]: row4_received_belief_zero
  ;; (point mass [1 0]) and row4_received_belief_one ([4/5 1/5]),
  ;; mathlib4 DarkTower/WarMachine/GenericFixtures.lean (darktower cfffcf8e74).
  ;; Lean also states row4_received_stepFreeEnergy_zero / _one (step F = 0).
  (let [m (assoc arithmetic-model :D [1 0])
        nothing [(model/received :nothing) (model/received :nothing)]
        said [(model/received :nothing) (model/received :said 0)]]
    (is (= [1 0] (belief/belief-under m [0 0] nothing 0)))
    (is (= [4/5 1/5] (belief/belief-under m [0 0] nothing 1)))
    ;; row4_received_stepFreeEnergy_zero / _one: F is exactly 0 at both steps.
    (doseq [t [0 1]]
      (let [f (free-energy/step-free-energy 8 m [0 0] nothing t)]
        (is (= [false 0 0] [(:top f) (:lo f) (:hi f)]))))
    (is (not= (belief/belief-under m [0 0] nothing 1)
              (belief/belief-under m [0 0] said 1)))
    (is (not= (belief/belief-under m [0 0] nothing 1)
              (belief/belief-under m [1 0] nothing 1)))))

(deftest received-said-is-an-index-never-a-label
  (let [m (assoc arithmetic-model :observations [1 0])]
    ;; 0 means Fin nO index 0, whose display label happens to be 1.
    (is (= (belief/belief-under arithmetic-model [0 0] [(model/received :said 0)] 0)
           (belief/belief-under m [0 0] [(model/received :said 0)] 0)))
    (is (= :unknown-observation
           (:reason (belief/belief-under m [0 0] [(model/received :said 2)] 0))))))

(deftest sparse-products-preserve-dense-definition
  ;; PolicyRollout.rolloutState and predictedOutcome, including the
  ;; numeric representation of zeros and integral results.
  (let [dense (fn [matrix p]
                (mapv (fn [j]
                        (reduce + 0 (map-indexed (fn [i mass] (* mass (get-in matrix [i j]))) p)))
                      (range (count (first matrix)))))
        rows [[0 1/3 2/3] [1 0 0] [0 0N 1]]
        a [[0 1 0 0] [1/2 0 1/2 0] [0 0 1 0]]
        m {:A a :observations [0 1 2 3]}]
    (doseq [p [[1 0 0] [0 1 0] [0 0 1] [1/3 0 2/3] [0N 1 0]]]
      (is (= (pr-str (dense rows p)) (pr-str (belief/predicted-state rows p))))
      (is (= (pr-str (dense a p)) (pr-str (belief/predicted-outcomes m p)))))
    (let [p [0.0 0.0 1.0]]
      (is (thrown? AssertionError (belief/predicted-state rows p)))
      (is (= (pr-str (dense a p)) (pr-str (belief/predicted-outcomes m p)))))))

(deftest zero-mass-does-not-excuse-bad-rows
  (doseq [bad [[0 0] [-1 2] [1 "bad"] [1]]]
    (is (thrown? AssertionError (belief/predicted-state [[1 0] bad] [1 0]))))
  (is (thrown? ClassCastException
               (belief/predicted-outcomes {:A [[1 0] ["bad" 0]] :observations [0 1]} [1 0]))))

(deftest rational-rollout-retains-model-residuals
  ;; qpredState and qpredOutcome, RationalCheckRollout.lean:80–89.
  (let [m {:D [1 1/100] :B [[[1 1/100] [0 1]]]
           :observations [:a :b] :A [[1 1/100] [0 1]]}
        expected [1 3/100]]
    (is (= [1 2/100] (reuse/q-predicted-state (first (:B m)) (:D m))))
    (is (= expected (reuse/q-rollout-state m [0 0] 2)))
    (is (= [1 4/100] (reuse/q-predicted-outcomes m expected)))
    (is (= expected (reuse/with-rollouts m true #(reuse/q-rollout-state m [0 0] 2))))
    (is (thrown? AssertionError (reuse/predicted-state (first (:B m)) (:D m))))))

(def ^:private residual-model
  {:D [1 0] :B [[[1 0] [0 101/100]]]})

(deftest preparing-a-transition-does-not-validate-it
  (let [matrix (first (:B residual-model))]
    (is (thrown-with-msg? AssertionError #"stochastic\?|validated-transition\?"
                          (reuse/predicted-state matrix [1 0])))
    (reuse/with-rollouts residual-model true
      (fn []
        (is (= [0 101/100] (reuse/q-predicted-state matrix [0 1])))
        (is (thrown-with-msg? AssertionError #"stochastic\?|validated-transition\?"
                              (reuse/predicted-state matrix [1 0])))))))

(deftest rational-prefix-cannot-satisfy-an-exact-rollout
  ;; Both residuals fit QDist at 1/100 and cancel in the product. The
  ;; exact push must reject the prior before testing matrix validation.
  (let [m {:D [1 1/100] :B [[[100/101 0] [0 100/101]]]}
        push reuse/predicted-state
        calls (atom 0)]
    (is (thrown-with-msg? AssertionError #"distribution\? p"
                          (reuse/rollout-state m [0] 1)))
    (with-redefs [reuse/predicted-state (fn [matrix prior]
                                          (swap! calls inc)
                                          (push matrix prior))]
      (reuse/with-rollouts m true
        (fn []
          (is (= [100/101 1/101] (reuse/q-rollout-state m [0] 1)))
          (is (thrown-with-msg? AssertionError #"distribution\? p"
                                (reuse/rollout-state m [0] 1)))
          (is (= 1 @calls)))))))

(deftest exact-and-rational-rollouts-agree-in-both-orders
  (doseq [prior [[1 0] [1N 0N] [1/3 2/3]]
          matrix [[[1 0] [0 1]] [[1/2 1/2] [1 0]]]
          order [[reuse/rollout-state reuse/q-rollout-state]
                 [reuse/q-rollout-state reuse/rollout-state]]]
    (let [m {:D prior :B [matrix]}
          run (fn [roll] (roll m [0 0] 2))
          separate (mapv #(reuse/with-rollouts m true (fn [] (run %))) order)
          together (reuse/with-rollouts m true #(mapv run order))]
      (is (= separate together))
      (is (= (pr-str separate) (pr-str together)))
      (is (= (first together) (second together))))))

(deftest memoized-rows-require-the-same-dimensions
  (let [a [[1 0] [0 1]]
        model {:states [0 1] :observations [0 1] :A a :B [a] :D [1 0]}
        wider (assoc model :observations [0 1 2])]
    (reuse/with-rollouts model true
      (fn []
        (is (= [1 0] (reuse/q-predicted-outcomes model [1 0])))
        (is (= [1 1] (reuse/novelty-rows model a)))
        (is (thrown? NullPointerException (reuse/predicted-outcomes wider [1 0])))
        (is (thrown? AssertionError (reuse/novelty-rows wider a)))
        (is (thrown? AssertionError (reuse/predicted-state a [1])))))))

(deftest novelty-rows-require-exact-rectangles-and-promote
  (let [model {:states [:s] :observations [:o] :A [[1]]}
        large (assoc model :A [[2]])]
    (is (thrown? AssertionError (belief/compute-novelty-rows model [[1.0]])))
    (is (= [18446744073709551614N]
           (belief/compute-novelty-rows large [[9223372036854775807]])))
    (is (thrown? AssertionError (belief/compute-novelty-rows (assoc model :A [[1.0]]) [[1]])))
    (is (thrown? AssertionError (belief/compute-novelty-rows (assoc model :A [[]]) [[1]])))
    (is (thrown? AssertionError (belief/compute-novelty-rows model [[1 2]])))
    (is (thrown? AssertionError (belief/compute-novelty-rows model [])))
    (is (= [18446744073709551614N]
           (belief/compute-novelty-rows
            (assoc model :observations [:o :p] :A [[1 1]])
            [[9223372036854775807] [9223372036854775807]])))))

(deftest wrappers-match-plain-on-misses-and-hits
  (let [m arithmetic-model
        copy (assoc m :B (mapv #(mapv vec %) (:B m))
                      :A (mapv vec (:A m)))
        w [[0 1] [1 0]]
        check (fn [model]
                (let [matrix (first (:B model))
                      p (:D model)
                      policy [0 1]]
                  (doseq [[plain cached]
                          [[(belief/predicted-state matrix p) (reuse/predicted-state matrix p)]
                           [(belief/q-predicted-state matrix p) (reuse/q-predicted-state matrix p)]
                           [(belief/rollout-state model policy 2) (reuse/rollout-state model policy 2)]
                           [(belief/q-rollout-state model policy 2) (reuse/q-rollout-state model policy 2)]
                           [(belief/novelty-rows model w) (reuse/novelty-rows model w)]
                           [(belief/predicted-outcomes model p) (reuse/predicted-outcomes model p)]
                           [(belief/predicted-outcomes model policy 2)
                            (reuse/predicted-outcomes model policy 2)]
                           [(belief/q-predicted-outcomes model p) (reuse/q-predicted-outcomes model p)]]]
                    (is (= (pr-str plain) (pr-str cached))))))]
    (is (= copy m))
    (is (not (identical? (:B m) (:B copy))))
    (is (not (identical? (:A m) (:A copy))))
    (check m)
    (reuse/with-rollouts m true
      (fn []
        (check m)
        (let [scope (var-get #'reuse/*rollouts*)
              prefixes @(:prefixes scope)]
          (check m)
          (is (identical? prefixes @(:prefixes scope)))
          (check copy)
          (is (= 3 (.size (:transitions scope))))
          (is (= 2 (.size (:projections scope))))
          (is (= 2 (.size (:novelty scope)))))
        (reuse/with-rollouts copy false #(check copy))))))

(deftest weighted-sum-accepts-primitive-array
  (is (= 6 (belief/weighted-sum (long-array [2]) [3]))))
