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

  Trusted input boundary (claude-72 ruling, review round 1 item 4): the gate
  takes the already-projected truth masses of each active slot's linked row,
  bound by its row pin.  The projection from the raw candidate/outcome
  indexing is supplied by the caller (a later composition step, not this
  gate); the gate does NOT validate raw indexing.  The output schema
  :wm/lower-handoff-v1 is the version of the output only.

  Review ruling (claude-67, 2026-12-23, option (b)): the slot-0 focus is a
  recorded input with no acceptance or refusal attached; :reselected-focus
  applies only to slot 1.  The fixture where slot 0's recorded focus differs
  from the previous trial's choice must NOT be refused.  The slot-0 ROW PIN
  is a different obligation and IS checked (review round 1, M07)."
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
(def ^:private enacted-pin "sha256:build4-enacted-slot1")

(def ^:private base-request
  {:schema/id :wm/lower-handoff-request-v1
   :stop 1
   :leak 1/256
   :candidates [{:index 0 :residual "r-alpha"}
                {:index 1 :residual "r-beta"}]
   :enacted {:slot 1 :candidate 1 :pin enacted-pin}
   :expected-enacted-pin enacted-pin
   :slots [{:slot 0 :focus 0
            :row {:pin row-pin-0 :masses {:holds 1/2 :fails 1/2}}}
           {:slot 1 :focus 1
            :row {:pin row-pin-1 :masses {:holds 3/4 :fails 1/4}}}]
   :expected-row-pins {0 row-pin-0 1 row-pin-1}
   :retained-lower-d {0 [1/259 257/518 1/259 257/518]
                      1 [1/259 769/1036 1/259 1/4]}})

;;; Literal controls, computed by hand from toLowerState with leak 1/256:
;;; each row is weight 256/259 at (truth, notProbed) and 1/259 elsewhere;
;;; the packet's declared state encoding is
;;; [holds/probed, holds/not-probed, fails/probed, fails/not-probed].
;;; Slot 1: (3/4)*holds-row + (1/4)*fails-row = [4,769,4,259]/1036.

(def ^:private expected-encoding
  [:holds-probed :holds-not-probed :fails-probed :fails-not-probed])
(def ^:private expected-d-0 [1/259 257/518 1/259 257/518])
(def ^:private expected-d-1 [4/1036 769/1036 4/1036 259/1036])

(deftest exact-lower-handoff-at-slot-one
  (testing "slot 1 descends the retained linked row exactly, with identity"
    (let [result (derive* base-request)
          d (get-in result [:handoffs 1 :d])]
      (is (= :derived (:status result)))
      (is (= expected-encoding (:state-order result))
          "the returned encoding is the packet's declared state order")
      (is (= expected-d-1 d))
      (when (is (vector? d) "D present before arithmetic")
        (is (every? ratio? d))
        (is (= 773/1036 (+ (nth d 0) (nth d 1)))
            "lower holds marginal is 773/1036, not the upper 3/4")
        (is (pos? (nth d 0)))
        (is (pos? (nth d 2))))
      (is (= "r-beta" (get-in result [:handoffs 1 :residual])))
      (is (= 1 (get-in result [:handoffs 1 :focus])))
      (is (= row-pin-1 (get-in result [:handoffs 1 :row-pin])))))
  (testing "slot 0 descends its own supplied row from the recorded prior focus"
    (let [result (derive* base-request)
          d (get-in result [:handoffs 0 :d])]
      (is (= expected-d-0 d))
      (is (= "r-alpha" (get-in result [:handoffs 0 :residual])))))
  (testing "no upper publication claim is attached"
    (let [result (derive* base-request)]
      (is (not (contains? result :upper-publication)))
      (is (= false (:publishes-upper? result))))))

(deftest slot-zero-focus-is-a-recorded-input
  (testing "slot 0 focus differing from the previous trial's choice is accepted"
    (let [previous-choice 0
          request (-> base-request
                      (assoc-in [:slots 0 :focus] 1)
                      (dissoc :retained-lower-d))
          result (derive* request)]
      (is (not= previous-choice (get-in request [:slots 0 :focus]))
          "fixture records the previous choice separately and differs from it")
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
  (testing "a transplanted slot-1 row with equal numbers but the wrong pin"
    (let [request (assoc-in base-request [:slots 1 :row :pin]
                            "sha256:transplanted-equal-numbers")
          result (derive* request)]
      (is (= :refused (:status result)))
      (is (= :stale-row-pin (:reason result)))))
  (testing "M07: a transplanted slot-0 row with equal masses but the wrong pin"
    (let [request (assoc-in base-request [:slots 0 :row :pin]
                            "sha256:foreign-slot0-row")
          result (derive* request)]
      (is (= :refused (:status result)))
      (is (= :stale-row-pin (:reason result))))))

(deftest refuses-missing-row-pin-authority
  (testing "no expected pin map at all is refused, not silently derived"
    (let [request (dissoc base-request :expected-row-pins)
          result (derive* request)]
      (is (= :refused (:status result)))
      (is (= :missing-row-pin-authority (:reason result)))))
  (testing "a missing slot-0 expectation with a changed slot-0 pin is refused"
    (let [request (-> base-request
                      (update :expected-row-pins dissoc 0)
                      (assoc-in [:slots 0 :row :pin] "sha256:foreign"))
          result (derive* request)]
      (is (= :refused (:status result)))
      (is (= :missing-row-pin-authority (:reason result))))))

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

(deftest refuses-unsupported-stop
  (testing "stop 2 with fully prepared rows and pins is refused (Fin 2 shape)"
    (let [request (-> base-request
                      (assoc :stop 2)
                      (update :slots conj {:slot 2 :focus 1
                                           :row {:pin "sha256:row-slot2"
                                                 :masses {:holds 1/2 :fails 1/2}}})
                      (assoc-in [:expected-row-pins 2] "sha256:row-slot2"))
          result (derive* request)]
      (is (= :refused (:status result)))
      (is (= :unsupported-stop (:reason result)))))
  (testing "a missing stop is a typed refusal, not an exception"
    (let [result (derive* (dissoc base-request :stop))]
      (is (= :refused (:status result)))
      (is (= :unsupported-stop (:reason result))))))

(deftest refuses-slot-out-of-domain
  (testing "a negative slot key is rejected before comparison"
    (let [request (update base-request :slots conj
                          {:slot -1 :focus 0
                           :row {:pin "sha256:row-negative"
                                 :masses {:holds 1/2 :fails 1/2}}})
          result (derive* request)]
      (is (= :refused (:status result)))
      (is (= :slot-out-of-domain (:reason result))))))

(deftest refuses-enacted-at-stop-zero
  (testing "stop 0 with a leftover enacted action is refused"
    (let [request {:schema/id :wm/lower-handoff-request-v1
                   :stop 0
                   :leak 1/256
                   :candidates [{:index 0 :residual "r-alpha"}
                                {:index 1 :residual "r-beta"}]
                   :enacted {:slot 1 :candidate 1 :pin enacted-pin}
                   :expected-enacted-pin enacted-pin
                   :slots [{:slot 0 :focus 0
                            :row {:pin row-pin-0 :masses {:holds 1/2 :fails 1/2}}}]
                   :expected-row-pins {0 row-pin-0}}
          result (derive* request)]
      (is (= :refused (:status result)))
      (is (= :enacted-at-stop-zero (:reason result))))))

(deftest refuses-undeclared-leak
  (testing "an alternate positive ratio leak is refused at the gate"
    (let [result (derive* (assoc base-request :leak 1/128))]
      (is (= :refused (:status result)))
      (is (= :undeclared-leak (:reason result)))))
  (testing "the decimal expansion of the declared leak is refused"
    (let [result (derive* (assoc base-request :leak 0.00390625M))]
      (is (= :refused (:status result)))
      (is (= :undeclared-leak (:reason result))))))

(deftest refuses-inexact-masses
  (testing "decimal masses are refused despite summing to 1"
    (let [request (assoc-in base-request [:slots 1 :row :masses]
                            {:holds 0.75M :fails 0.25M})
          result (derive* request)]
      (is (= :refused (:status result)))
      (is (= :malformed-row (:reason result))))))

(deftest refuses-unknown-candidate
  (testing "a slot-1 focus/enacted index outside the candidates fails closed"
    (let [request (-> base-request
                      (assoc-in [:slots 1 :focus] 9)
                      (assoc-in [:enacted :candidate] 9))
          result (derive* request)]
      (is (= :refused (:status result)))
      (is (= :unknown-candidate (:reason result)))
      (is (nil? (get-in result [:handoffs 1 :residual]))))))

(deftest refuses-stale-enacted-pin
  (testing "an enacted action whose pin differs from the expected pin"
    (let [request (assoc-in base-request [:enacted :pin]
                            "sha256:transplanted-enacted")
          result (derive* request)]
      (is (= :refused (:status result)))
      (is (= :stale-enacted-pin (:reason result)))))
  (testing "a present expectation against an absent enacted pin is stale, not derived"
    (let [request (update base-request :enacted dissoc :pin)
          result (derive* request)]
      (is (= :refused (:status result)))
      (is (= :stale-enacted-pin (:reason result))))))

(deftest refuses-missing-enacted-pin-authority
  (testing "both expected-enacted-pin and the enacted pin absent is refused"
    (let [request (-> base-request
                      (dissoc :expected-enacted-pin)
                      (update :enacted dissoc :pin))
          result (derive* request)]
      (is (= :refused (:status result)))
      (is (= :missing-enacted-pin-authority (:reason result)))))
  (testing "expectation absent with an enacted pin present is refused"
    (let [request (dissoc base-request :expected-enacted-pin)
          result (derive* request)]
      (is (= :refused (:status result)))
      (is (= :missing-enacted-pin-authority (:reason result))))))

(deftest refuses-unexpected-schema
  (testing "an input :schema/id other than the request schema is refused"
    (let [result (derive* (assoc base-request :schema/id :wm/something-else))]
      (is (= :refused (:status result)))
      (is (= :unexpected-schema (:reason result))))))
