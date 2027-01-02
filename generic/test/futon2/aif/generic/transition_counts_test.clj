(ns futon2.aif.generic.transition-counts-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.transition-counts :as b]))

(def diagonal [[3 1] [1 3]])
(def law [[3/4 1/4] [1/4 3/4]])
(def flat [1/2 1/2])

(defn one-move [stop]
  {:stop stop
   :step (mapv (fn [t]
                 (when (<= t stop)
                   {:step t :B [law] :D flat :policy [[0 0]] :posterior [1]
                    :action (when (< t stop) 0)
                    :priorUnder [(get [flat [5/8 3/8] [2/3 1/3]] t)]
                    :belief [(get [[3/4 1/4] [5/6 1/6] [6/7 1/7]] t)]}))
               (range 3))})

(defn table [after]
  {:bBefore [diagonal] :bAfter [after] :etaB 1/2 :omegaB 1/2})

(def full (table [[888/392 239/392] [239/392 594/392]]))
(def early (table [[133/72 41/72] [41/72 109/72]]))
(def zero (table [[3/2 1/2] [1/2 3/2]]))

(def two-moves
  {:stop 1
   :step [{:step 0 :B [law law] :D flat :policy [[0] [1]] :posterior flat
           :action 0 :priorUnder [flat flat] :belief [flat flat]}
          {:step 1 :B [law law] :D flat :policy [[0] [1]] :posterior flat
           :action nil :priorUnder [flat flat] :belief [flat flat]}]})

(def both
  {:bBefore [diagonal diagonal] :bAfter (vec (repeat 2 [[25/8 9/8] [9/8 25/8]]))
   :etaB 1 :omegaB 1})

(deftest lean-transition-examples
  (testing "TransitionExample.smoothed"
    (is (= [[6/7 1/7] [25/28 3/28] [6/7 1/7]]
           (b/smoothed-path (:step (one-move 2)) 2 0 2)))
    (is (= [[5/6 1/6] [5/6 1/6]]
           (b/smoothed-path (:step (one-move 1)) 1 0 2))))
  (doseq [[stop expected label] [[2 full "atTwo"] [1 early "atOne"] [0 zero "atZero"]]]
    (testing label
      (is (= expected (b/make-table (one-move stop) [diagonal] 1/2 1/2)))
      (is (= {:valid true :errors []} (b/check-table (one-move stop) expected 0)))))
  (testing "TransitionExample.twoPolicies"
    (is (= both (b/make-table two-moves [diagonal diagonal] 1 1)))
    (is (:valid (b/check-table two-moves both 0))))
  (testing "TransitionExample.wrongCount and enactedRefused"
    (is (= {:part :b_after :move 0 :source 0 :successor 0
            :recorded 889/392 :expected 888/392}
           (first (:errors (b/check-table (one-move 2) (assoc-in full [:bAfter 0 0 0] 889/392) 0)))))
    (let [enacted (assoc both :bAfter [[[13/4 5/4] [5/4 13/4]] diagonal])]
      (is (= :b_after (:part (first (:errors (b/check-table two-moves enacted 0))))))))
  (testing "TransitionExample.missingRefused and failedRefused"
    (let [missing (assoc-in (one-move 2) [:step 2 :belief 0] nil)
          failed (assoc-in (one-move 2) [:step 2 :priorUnder 0] [0 0])]
      (is (= [nil nil nil] (b/smoothed-path (:step missing) 2 0 2)))
      (is (= [nil nil [6/7 1/7]] (b/smoothed-path (:step failed) 2 0 2)))
      (is (= [{:part :paths :t 2 :policy 0}] (:errors (b/check-table missing full 0))))
      (is (= [{:part :paths :t 1 :policy 0}] (:errors (b/check-table failed full 0)))))))

(deftest each-transition-clause-names-its-fault
  (let [r (one-move 2)]
    (doseq [[part run side delta]
            [[:delta_nonneg r full -1]
             [:step_iff (assoc-in r [:step 1] nil) full 0]
             [:bBefore_pos r (assoc-in full [:bBefore 0 0 0] 0) 0]
             [:bAfter_pos r (assoc-in full [:bAfter 0 1 0] 0) 0]
             [:bAfter_pos r (assoc-in full [:bAfter 0 1 0] 0.5) 1]
             [:etaB r (assoc full :etaB -1) 0]
             [:omegaB r (assoc full :omegaB 0) 0]
             [:omegaB r (assoc full :omegaB 2) 0]
             [:model_B (assoc-in r [:step 1 :B 0 1] [1/2 1/2]) full 0]
             [:paths (assoc-in r [:step 2 :posterior 0] -1) full 0]
             [:transition-table r nil 0]]]
      (let [result (b/check-table run side delta)]
        (is (false? (:valid result)))
        (is (= part (:part (first (:errors result)))))))
    (is (:valid (b/check-table r (assoc-in full [:bAfter 0 0 0] 889/392) 1/392)))
    ;; At the terminal step this cell is checked but does not enter a rewind.
    (is (:valid (b/check-table (assoc-in r [:step 2 :B 0 0 0] 751/1000) full 1/1000)))
    (is (= {:part :model_B :move 0 :source 1 :successor 0 :t 1
            :recorded 1/2 :expected 1/4}
           (first (:errors (b/check-table (assoc-in r [:step 1 :B 0 1] [1/2 1/2]) full 0)))))))

(deftest exact-and-rounded-seams
  (testing "TransitionExample.mixedRefused"
    (doseq [p [nil 8]]
      (is (nil? (b/seam-error nil nil p)))
      (is (= {:part :transition-mode} (b/seam-error full nil p)))
      (is (= {:part :transition-mode} (b/seam-error nil full p)))))
  (let [exact (assoc full :bBefore (:bAfter full))
        rounded (assoc full :bBefore [[[145/64 157/256] [157/256 97/64]]])]
    (is (nil? (b/seam-error full exact nil)))
    (is (nil? (b/seam-error full rounded 8)))
    (is (= :bBefore (:part (b/seam-error full rounded nil))))
    (is (= :bBefore (:part (b/seam-error full exact 8))))
    (is (= :etaB (:part (b/seam-error full (assoc exact :etaB 1) nil))))
    (is (= :omegaB (:part (b/seam-error full (assoc exact :omegaB 1) 8))))))

(deftest zero-weight-missing-path-is-irrelevant
  (let [run (-> two-moves
                (assoc-in [:step 1 :posterior] [1 0])
                (assoc-in [:step 1 :belief 1] nil))
        expected (assoc both :bAfter [[[13/4 5/4] [5/4 13/4]] diagonal])]
    (is (= expected (b/make-table run [diagonal diagonal] 1 1)))
    (is (:valid (b/check-table run expected 0)))))

(deftest transition-check-requires-the-terminal-policy-move
  (let [damaged (assoc-in two-moves [:step 1 :policy 0] [2])]
    (is (= [{:part :policy :t 1 :policy 0}]
           (:errors (b/check-table damaged both 0))))))

(deftest transition-residual-promotes-a-minimum-long-gap
  (let [cell (inc' Long/MIN_VALUE)
        record {:stop 0 :step [{:D [1] :B [[[cell]]] :policy [[]]
                               :belief [[1]] :posterior [1]}]}
        table {:bBefore [[[1]]] :bAfter [[[1]]] :etaB 0 :omegaB 1}]
    (is (= [{:part :model_B :move 0 :source 0 :successor 0 :t 0
             :recorded cell :expected 1}]
           (:errors (b/check-table record table 0))))))
