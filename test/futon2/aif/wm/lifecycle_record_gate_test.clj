(ns futon2.aif.wm.lifecycle-record-gate-test
  "BUILD-3: prepared action-row admission against stored capped boxes.
   Fixtures are independently prepared projections, not emitted records;
   they show the gate's decision logic, not that the engine emits
   cap-meeting records (D/delta audit: 0/13 emitted records at cap)."
  (:require [clojure.test :refer [deftest is testing]]))

;; Resolution seam: while the implementation namespace does not exist (red
;; stage) every test fails on an explicit unexpected value rather than an
;; unreadable namespace or zero tests.
(def ^:private gate
  (try
    (requiring-resolve 'futon2.aif.wm.lifecycle-record-gate/admit-recorded-action)
    (catch Throwable _ nil)))

(defn- admit [row]
  (if gate
    (gate row)
    {:status :missing-implementation}))

;; Tolerance authority: mathlib4 934c682279,
;; DarkTower/AIF/OutsideKindRecordTol.lean:424-448 —
;; deltaMax = 2^-20, checker tolerance epsilon = 3*delta.
(def ^:private delta-max (/ 1 (bit-shift-left 1 20)))
(def ^:private d21 (/ 1 (bit-shift-left 1 21)))

(defn- box [index mass d]
  {:index index :lo (- mass d) :hi (+ mass d)})

(defn- lower-row []
  {:row-id "row-lower-001"
   :level :lower
   :n-actions 2
   :selected 0
   :boxes-row-id "row-lower-001"
   :delta d21
   :epsilon (* 3 d21)
   :boxes [(box 0 3/4 d21)
           (box 1 1/4 d21)]})

(defn- upper-row []
  {:row-id "row-upper-001"
   :level :upper
   :n-actions 2
   :selected 1
   :enacted 1
   :boxes-row-id "row-upper-001"
   :delta d21
   :epsilon (* 3 d21)
   :boxes [(box 0 1/4 d21)
           (box 1 3/4 d21)]})

(deftest lower-positive-test
  (testing "lower row: exact rationals, masses [3/4 1/4], half-width d21, selected 0"
    (is (= {:status :admitted :action 0 :validity :not-checked}
           (admit (lower-row))))))

(deftest upper-positive-test
  (testing "upper row: permuted masses certify index 1 and retain enacted identity"
    (is (= {:status :admitted :action 1 :validity :not-checked}
           (admit (upper-row))))))

(deftest at-cap-control-test
  (testing "delta exactly at deltaMax = 2^-20 is admitted (cap is delta <= deltaMax)"
    (let [row (assoc (lower-row)
                     :delta delta-max
                     :epsilon (* 3 delta-max)
                     :boxes [(box 0 3/4 delta-max)
                             (box 1 1/4 delta-max)])]
      (is (= {:status :admitted :action 0 :validity :not-checked}
             (admit row))))))

(deftest detached-boxes-test
  (testing "boxes carrying a different row identity are refused even though they enclose"
    (is (= {:status :refused :reason :detached-boxes}
           (admit (assoc (lower-row) :boxes-row-id "row-lower-999")))))
  (testing "a missing box for a non-selected index is refused"
    (is (= {:status :refused :reason :detached-boxes}
           (admit (update (lower-row) :boxes #(vector (first %))))))))

(deftest action-row-mismatch-test
  (testing "claimed selected index differs from the box-certified winner"
    (is (= {:status :refused :reason :action-row-mismatch}
           (admit (assoc (lower-row) :selected 1)))))
  (testing "upper enacted index differs from the certified winner"
    (is (= {:status :refused :reason :action-row-mismatch}
           (admit (assoc (upper-row) :enacted 0))))))

(deftest over-cap-delta-test
  (testing "delta one exact rational increment above 2^-20, epsilon changed consistently"
    (let [d-over (+ delta-max d21)]
      (is (= {:status :refused :reason :over-cap-delta}
             (admit (assoc (lower-row)
                           :delta d-over
                           :epsilon (* 3 d-over)
                           :boxes [(box 0 3/4 d-over)
                                   (box 1 1/4 d-over)])))))))

(deftest nondegenerate-tie-test
  (testing "equal stored top masses with positive-width overlapping boxes: indeterminate, never an action"
    (let [row (assoc (lower-row)
                     :selected 0
                     :boxes [(box 0 1/2 d21)
                             (box 1 1/2 d21)])]
      (is (= {:status :indeterminate :reason :nondegenerate-tie}
             (admit row))))))

(deftest invalid-boxes-test
  (testing "reversed endpoint pair"
    (is (= {:status :refused :reason :invalid-boxes}
           (admit (assoc-in (lower-row) [:boxes 0]
                            {:index 0 :lo (+ 3/4 d21) :hi (- 3/4 d21)})))))
  (testing "all-zero weights claimed with a nonzero interval"
    (is (= {:status :refused :reason :invalid-boxes}
           (admit (assoc (lower-row) :all-weights-zero true))))))

(deftest tolerance-mismatch-test
  (testing "epsilon varied away from exactly 3*delta"
    (is (= {:status :refused :reason :tolerance-mismatch}
           (admit (assoc (lower-row) :epsilon (* 2 d21)))))))

(deftest all-zero-weights-degenerate-test
  (testing "all-zero weights with zero boxes certify the first index (Lean Certified.zero)"
    (let [row (assoc (lower-row)
                     :all-weights-zero true
                     :boxes [{:index 0 :lo 0 :hi 0}
                             {:index 1 :lo 0 :hi 0}])]
      (is (= {:status :admitted :action 0 :validity :not-checked}
             (admit row)))
      (testing "a nonzero selected index mismatches the zero-case winner"
        (is (= {:status :refused :reason :action-row-mismatch}
               (admit (assoc row :selected 1))))))))

(deftest exact-point-tie-test
  (testing "exact equal point boxes tie on index order: first index wins (Lean Certified.tied)"
    (let [row (assoc (lower-row)
                     :selected 0
                     :boxes [{:index 0 :lo 1/2 :hi 1/2}
                             {:index 1 :lo 1/2 :hi 1/2}])]
      (is (= {:status :admitted :action 0 :validity :not-checked}
             (admit row)))
      (testing "claiming the second tied index is a mismatch"
        (is (= {:status :refused :reason :action-row-mismatch}
               (admit (assoc row :selected 1))))))))

;; ---- Review round 1 (claude-72 rulings, 2026-12-23) ----

(deftest absent-identity-test
  (testing "absent :row-id is refused as detached"
    (is (= {:status :refused :reason :detached-boxes}
           (admit (dissoc (lower-row) :row-id)))))
  (testing "absent :boxes-row-id is refused as detached"
    (is (= {:status :refused :reason :detached-boxes}
           (admit (dissoc (lower-row) :boxes-row-id)))))
  (testing "both identities absent is refused as detached (nil = nil is not attachment)"
    (is (= {:status :refused :reason :detached-boxes}
           (admit (dissoc (lower-row) :row-id :boxes-row-id))))))

(deftest missing-enacted-test
  (testing "upper row with :enacted key absent"
    (is (= {:status :refused :reason :missing-enacted}
           (admit (dissoc (upper-row) :enacted)))))
  (testing "upper row with :enacted nil"
    (is (= {:status :refused :reason :missing-enacted}
           (admit (assoc (upper-row) :enacted nil)))))
  (testing "lower rows do not require :enacted"
    (is (= {:status :admitted :action 0 :validity :not-checked}
           (admit (dissoc (lower-row) :enacted))))))

(deftest epsilon-presence-test
  (testing "epsilon key present with nil is a tolerance mismatch"
    (is (= {:status :refused :reason :tolerance-mismatch}
           (admit (assoc (lower-row) :epsilon nil)))))
  (testing "epsilon absent is admitted (control)"
    (is (= {:status :admitted :action 0 :validity :not-checked}
           (admit (dissoc (lower-row) :epsilon))))))

(deftest malformed-row-test
  (testing ":n-actions missing"
    (is (= {:status :refused :reason :malformed-row}
           (admit (dissoc (lower-row) :n-actions)))))
  (testing ":n-actions not a positive integer"
    (is (= {:status :refused :reason :malformed-row}
           (admit (assoc (lower-row) :n-actions 0)))))
  (testing ":level outside #{:lower :upper}"
    (is (= {:status :refused :reason :malformed-row}
           (admit (assoc (lower-row) :level :unknown)))))
  (testing ":boxes not a vector"
    (is (= {:status :refused :reason :malformed-row}
           (admit (assoc (lower-row) :boxes 7)))))
  (testing "box with non-rational endpoint"
    (is (= {:status :refused :reason :malformed-row}
           (admit (assoc-in (lower-row) [:boxes 0 :hi] 0.75)))))
  (testing "box with negative index"
    (is (= {:status :refused :reason :malformed-row}
           (admit (assoc-in (lower-row) [:boxes 0 :index] -1)))))
  (testing "non-rational delta"
    (is (= {:status :refused :reason :malformed-row}
           (admit (assoc (lower-row) :delta 1.0e-6)))))
  (testing "negative delta"
    (is (= {:status :refused :reason :malformed-row}
           (admit (assoc (lower-row) :delta (- d21) :epsilon (* -3 d21)))))))

(deftest zero-delta-test
  (testing "delta = 0 is admitted with epsilon = 0 (cap is an upper bound; RationalCheckTrial.lean:486-496 uses 0 <= delta)"
    (is (= {:status :admitted :action 0 :validity :not-checked}
           (admit (assoc (lower-row)
                         :delta 0 :epsilon 0
                         :boxes [{:index 0 :lo 3/4 :hi 3/4}
                                 {:index 1 :lo 1/4 :hi 1/4}])))))
  (testing "delta = 0 is admitted with epsilon absent"
    (is (= {:status :admitted :action 0 :validity :not-checked}
           (admit (assoc (dissoc (lower-row) :epsilon)
                         :delta 0
                         :boxes [{:index 0 :lo 3/4 :hi 3/4}
                                 {:index 1 :lo 1/4 :hi 1/4}]))))))

(deftest duplicate-box-index-test
  (testing "a duplicated box index with a missing index is detached"
    (is (= {:status :refused :reason :detached-boxes}
           (admit (assoc (lower-row)
                         :boxes [(box 0 3/4 d21)
                                 (box 0 1/4 d21)])))))
  (testing "full coverage plus an identical repeated index is detached (count check, not coverage)"
    (is (= {:status :refused :reason :detached-boxes}
           (admit (assoc (lower-row)
                         :boxes [(box 0 3/4 d21)
                                 (box 1 1/4 d21)
                                 (box 0 3/4 d21)]))))))

(deftest reversed-order-point-tie-test
  (testing "point tie with boxes serialized in reverse order certifies the lowest action index"
    (let [row (assoc (lower-row)
                     :selected 0
                     :boxes [{:index 1 :lo 1/2 :hi 1/2}
                             {:index 0 :lo 1/2 :hi 1/2}])]
      (is (= {:status :admitted :action 0 :validity :not-checked}
             (admit row)))
      (testing "claiming the other tied index is refused"
        (is (= {:status :refused :reason :action-row-mismatch}
               (admit (assoc row :selected 1))))))))
