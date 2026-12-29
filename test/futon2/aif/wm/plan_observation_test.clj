(ns futon2.aif.wm.plan-observation-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.plan-observation :as plan]))

(deftest build-transitions
  (let [initial {:squares #{} :joinings #{} :phase :building :last nil}
        added (plan/step [:add-square 0] plan/partial-start)
        joined (plan/step [:add-joining 1] added)
        handed (plan/step [:hand-over] joined)
        done (assoc handed :phase :done)]
    (is (= initial plan/partial-start))
    (testing "CascadeBuild.step_addSquare, line 196"
      (is (= (assoc initial :squares #{0} :last 0) added))
      (is (= added (plan/step [:add-square 0] added)))
      (is (= #{0 1} (:squares (plan/step [:add-square 1] added)))))
    (testing "step_addJoining, line 200"
      (is (= (assoc added :joinings #{1} :last nil) joined))
      (is (not (plan/fit-due? joined))))
    (testing "step_handOver, line 204"
      (is (= (assoc joined :phase :just-handed) handed))
      (is (= (assoc added :phase :just-handed :last nil)
             (plan/step [:hand-over] added))))
    (testing "step_of_not_building, line 208"
      (doseq [move [[:add-square 1] [:add-joining 0] [:hand-over]]]
        (is (= done (plan/step move handed)))
        (is (= done (plan/step move done)))))))

(deftest verdict-timing
  (let [initial plan/partial-start
        added (plan/step [:add-square 0] initial)
        handed (plan/step [:hand-over] added)
        done (plan/step [:hand-over] handed)]
    (is (plan/fit-due? added))
    (is (plan/review-due? handed))
    (doseq [partial [initial handed done]]
      (is (not (plan/fit-due? partial))))
    (doseq [partial [initial added done]]
      (is (not (plan/review-due? partial))))
    (doseq [v [:fits :does-not :could-not-say]]
      (is (= {:snapshot [#{:fact} added] :fit v :review nil}
             (plan/observation #{:fact} added v nil)))
      (is (= {:snapshot [#{:fact} handed] :fit nil :review v}
             (plan/observation #{:fact} handed nil v))))))

(deftest verdict-refusals
  (let [initial plan/partial-start
        added (plan/step [:add-square 0] initial)
        handed (plan/step [:hand-over] added)]
    (doseq [[partial fit review reason]
            [[added nil nil :missing-fit]
             [handed nil nil :missing-review]
             [initial :fits nil :unexpected-fit]
             [initial nil :does-not :unexpected-review]
             [added :unknown nil :invalid-fit]
             [handed nil :unknown :invalid-review]]]
      (is (= {:status :refused :reason reason}
             (plan/observation #{} partial fit review))))))

(deftest situated-outcome-fixture
  (let [uniform (constantly {:fits 1/3 :does-not 1/3 :could-not-say 1/3})
        readers {:fit uniform :review uniform}
        state {:start #{} :finish #{true} :partial plan/partial-start
               :hidden [{0 false 1 false} false]}
        matching (plan/observation #{} plan/partial-start nil nil)
        wrong-start (plan/observation #{false} plan/partial-start nil nil)]
    (is (= {:snapshot [#{} plan/partial-start] :fit nil :review nil} matching))
    (is (= 1 (plan/situated-open-a readers state matching)))
    (is (= 0 (plan/situated-open-a readers state wrong-start)))
    (is (= 1 (plan/situated-open-a readers (assoc state :finish #{}) matching)))
    (is (= 0 (plan/situated-open-a readers state
                                   (assoc matching :snapshot [#{} (plan/step [:add-joining 0]
                                                                            plan/partial-start)]))))))

(deftest supplied-reader-masses
  (let [added (plan/step [:add-square 0] plan/partial-start)
        handed (plan/step [:hand-over] added)
        readers {:fit (fn [s] (get-in s [:hidden :fit]))
                 :review (fn [s] (get-in s [:hidden :review]))}
        state {:start #{:fact} :partial added
               :hidden {:fit {:fits 1/4 :does-not 1/2 :could-not-say 1/4}
                        :review {:fits 1/2 :does-not 1/6 :could-not-say 1/3}}}
        fit (plan/observation #{:fact} added :does-not nil)
        review (plan/observation #{:fact} handed nil :could-not-say)
        after (assoc state :partial handed)]
    (is (= 1/2 (plan/situated-open-a readers state fit)))
    (is (= 1/3 (plan/situated-open-a readers after review)))
    (is (= 0 (plan/situated-open-a readers state (assoc fit :fit nil))))
    (is (= 0 (plan/situated-open-a readers state (assoc fit :review :fits))))
    (is (= 0 (plan/situated-open-a readers after (assoc review :review nil))))
    (is (= 0 (plan/situated-open-a readers after (assoc review :fit :fits))))
    (doseq [s [state after]]
      (is (= 1 (reduce + (for [f [nil :fits :does-not :could-not-say]
                                r [nil :fits :does-not :could-not-say]]
                            (plan/situated-open-a readers s
                                                  {:snapshot [(:start s) (:partial s)]
                                                   :fit f :review r}))))))))
