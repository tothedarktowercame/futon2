(ns futon2.aif.kinds.transitions-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.kinds.transitions :as transitions]))

(def before [[[2 1] [1 2]]
             [[3 1] [1 3]]])
(def steps [{:smoothed [3/4 1/4] :action-index 1
             :enactment-receipt-pin "enacted-cascade-a"}
            {:smoothed [1/4 3/4] :action-index 0
             :enactment-receipt-pin "enacted-cascade-b"}
            {:smoothed [1/10 9/10]}])
(def rates {:omega 1/2 :eta 2 :enacted-binding-count 2})

(deftest learned-b-is-indexed-by-enacted-binding
  (let [r (transitions/advance before steps rates)]
    (is (= :ready (:status r)))
    (is (= :learned (get-in r [:receipt :scope])))
    (is (= ["enacted-cascade-a" "enacted-cascade-b"]
           (get-in r [:receipt :enactment-receipts])))
    (is (< (Math/abs (- 15/8 (get-in r [:after 1 0 0]))) 1.0e-12))
    (is (< (Math/abs (- 21/20 (get-in r [:after 0 0 0]))) 1.0e-12))))

(deftest normalized-b-moves-the-state-belief
  (let [r (transitions/advance before steps rates)
        b (transitions/kernel (:after r))
        predicted (transitions/predict b 1 [1 0])]
    (is (< 0 (first predicted) 1))
    (is (< 0 (second predicted) 1))
    (is (< (Math/abs (- 1.0 (reduce + predicted))) 1.0e-12))))

(deftest transition-learning-refuses-ornamental-pattern-labels
  (is (= :transition/enacted-binding
         (:reason (transitions/advance before
                                       (assoc-in steps [0 :enactment-receipt-pin] nil)
                                       rates))))
  (is (= :transition/enacted-binding
         (:reason (transitions/advance before
                                       (assoc-in steps [0 :action-index] 9)
                                       rates))))
  (is (= :transition/omega
         (:reason (transitions/advance before steps (assoc rates :omega 0)))))
  (is (= :transition/recomputed-smoothing
         (:reason (transitions/advance before
                                       (assoc-in steps [1 :smoothed] [2 -1])
                                       rates)))))
