(ns futon2.aif.wm.lifecycle-stack-test
  "BUILD-4: derive the exact lower handed-D vector from the retained upper
  linked row of the bound slot.  Offline fixtures only; no live evidence.

  Lean authority (mathlib4 darktower 934c6822794404e08aad04f1901595f67e1cf626):
  - LifecycleUpper.lean:159-164 (toLowerState: weight 1 at (truth, notProbed),
    leak at each other slice state, divided by 1+3*leak)
  - LifecycleUpper.lean:227-248 (linkRowsSum, toLowerState_pos)
  - LifecycleUpper.lean:370-377 (upperLink, indexed one-kind descent)
  - OutsideKindRecordTol.lean:160-169 (Record.ValidWithin: lower records at
    exactly the active slots t <= stop; handed rows at active slots)
  - LifecycleAnswerRuleRec.lean:34-43 (TypedStepsRec: chosen binds slot 1
    only), 65-96 (handed_descent, incoming_matches_trial,
    before_of_exact_descent)
  - OutsideKindRecordOfRun.lean:563-568 (assemble_b_stop_zero: no enacted
    action at stop zero; lower slot zero still active)

  Review ruling (claude-67, 2026-12-23, option (b)): the slot-0 focus is a
  recorded input with no acceptance or refusal attached; :reselected-focus
  applies only to slot 1.  The fixture where slot 0's recorded focus differs
  from the previous trial's choice must NOT be refused."
  (:require [clojure.test :refer [deftest is testing]]))

;;; Resolution seam: a missing implementation is an explicit failing
;;; assertion, not an unreadable namespace.

(def ^:private impl
  (delay (try (requiring-resolve 'futon2.aif.wm.lifecycle-stack/derive-lower-handoff)
              (catch java.io.FileNotFoundException _ nil))))

(defn- derive* [request]
  (if-let [f @impl]
    (f request)
    {:status :refused :reason :unimplemented}))

;;; Fixture pins: literals built independently of the method under test.
;;; Candidates: index 0 -> residual "r-alpha", index 1 -> residual "r-beta".
;;; The retained upper action at slot 1 selected candidate 1.

(def ^:private row-pin-0 "sha256:build4-row-slot0-independent")
(def ^:private row-pin-1 "sha256:build4-row-slot1-independent")

(def ^:private base-request
  {:schema/id :wm/lower-handoff-request-v1
   :stop 1
   :leak 1/256
   :candidates [{:index 0 :residual "r-alpha"}
                {:index 1 :residual "r-beta"}]
   :enacted {:slot 1 :candidate 1 :pin "sha256:build4-enacted-slot1"}
   :slots [{:slot 0 :focus 0
            :row {:pin row-pin-0 :masses {:holds 1/2 :fails 1/2}}}
           {:slot 1 :focus 1
            :row {:pin row-pin-1 :masses {:holds 3/4 :fails 1/4}}}]
   :expected-row-pins {0 row-pin-0 1 row-pin-1}
   :retained-lower-d {0 [1/259 257/518 1/259 257/518]
                      1 [1/259 769/1036 1/259 1/4]}})

;;; Literal controls, computed by hand from toLowerState with leak 1/256:
;;; each row is weight 256/259 at (truth, notProbed) and 1/259 elsewhere;
;;; state order [holds/probed, holds/not-probed, fails/probed, fails/not-probed].
;;; Slot 1: (3/4)*holds-row + (1/4)*fails-row = [4,769,4,259]/1036.

(def ^:private expected-d-0 [1/259 257/518 1/259 257/518])
(def ^:private expected-d-1 [4/1036 769/1036 4/1036 259/1036])

(deftest exact-lower-handoff-at-slot-one
  (testing "slot 1 descends the retained linked row exactly, with identity"
    (let [result (derive* base-request)]
      (is (= :derived (:status result)))
      (is (= expected-d-1 (get-in result [:handoffs 1 :d])))
      (is (every? ratio? (get-in result [:handoffs 1 :d])))
      (is (= 773/1036 (+ (nth (get-in result [:handoffs 1 :d]) 0)
                         (nth (get-in result [:handoffs 1 :d]) 1)))
          "lower holds marginal is 773/1036, not the upper 3/4")
      (is (pos? (nth (get-in result [:handoffs 1 :d]) 0)))
      (is (pos? (nth (get-in result [:handoffs 1 :d]) 2)))
      (is (= "r-beta" (get-in result [:handoffs 1 :residual])))
      (is (= 1 (get-in result [:handoffs 1 :focus])))
      (is (= row-pin-1 (get-in result [:handoffs 1 :row-pin])))))
  (testing "slot 0 descends its own supplied row from the recorded prior focus"
    (let [result (derive* base-request)]
      (is (= expected-d-0 (get-in result [:handoffs 0 :d])))
      (is (= "r-alpha" (get-in result [:handoffs 0 :residual])))))
  (testing "no upper publication claim is attached"
    (let [result (derive* base-request)]
      (is (not (contains? result :upper-publication)))
      (is (= false (:publishes-upper? result))))))

(deftest slot-zero-focus-is-a-recorded-input
  (testing "slot 0 focus differing from the previous trial's choice is accepted"
    (let [request (-> base-request
                      (assoc-in [:slots 0 :focus] 1)
                      (dissoc :retained-lower-d))
          result (derive* request)]
      (is (= :derived (:status result)))
      (is (= 1 (get-in result [:handoffs 0 :focus])))
      (is (= "r-beta" (get-in result [:handoffs 0 :residual]))))))

(deftest stop-zero-control
  (testing "stop zero: slot 0 works on the supplied prior focus, slot 1 absent"
    (let [request {:schema/id :wm/lower-handoff-request-v1
                   :stop 0
                   :leak 1/256
                   :candidates [{:index 0 :residual "r-alpha"}
                                {:index 1 :residual "r-beta"}]
                   :slots [{:slot 0 :focus 0
                            :row {:pin row-pin-0 :masses {:holds 1/2 :fails 1/2}}}]
                   :expected-row-pins {0 row-pin-0}}
          result (derive* request)]
      (is (= :derived (:status result)))
      (is (= expected-d-0 (get-in result [:handoffs 0 :d])))
      (is (nil? (get-in result [:handoffs 1]))))))

(deftest refuses-normalized-only-handoff
  (testing "a retained D that drops the positive probe cells is refused"
    (let [request (assoc-in base-request [:retained-lower-d 1]
                            [0 773/1036 0 263/1036])
          result (derive* request)]
      (is (= :refused (:status result)))
      (is (= :normalized-only-handoff (:reason result))))))

(deftest refuses-reselected-focus
  (testing "slot 1 focus other than the retained upper action is refused"
    (let [request (assoc-in base-request [:slots 1 :focus] 0)
          result (derive* request)]
      (is (= :refused (:status result)))
      (is (= :reselected-focus (:reason result)))))
  (testing "slot 1 present without a retained enacted action is refused"
    (let [request (dissoc base-request :enacted)
          result (derive* request)]
      (is (= :refused (:status result)))
      (is (= :reselected-focus (:reason result))))))

(deftest refuses-stale-row-pin
  (testing "a transplanted row with equal numbers but the wrong pin is refused"
    (let [request (assoc-in base-request [:slots 1 :row :pin]
                            "sha256:transplanted-equal-numbers")
          result (derive* request)]
      (is (= :refused (:status result)))
      (is (= :stale-row-pin (:reason result))))))

(deftest refuses-missing-active-slot
  (testing "stop 1 with slot 1 missing is refused, not silently skipped"
    (let [request (-> base-request
                      (update :slots #(vec (remove (fn [s] (= 1 (:slot s))) %)))
                      (update :expected-row-pins dissoc 1)
                      (update :retained-lower-d dissoc 1))
          result (derive* request)]
      (is (= :refused (:status result)))
      (is (= :missing-active-slot (:reason result))))))

(deftest refuses-surplus-poststop-slot
  (testing "stop 0 with a well-formed slot 1 present is refused, not filtered"
    (let [request (-> base-request
                      (assoc :stop 0)
                      (dissoc :enacted))
          result (derive* request)]
      (is (= :refused (:status result)))
      (is (= :surplus-poststop-slot (:reason result))))))
