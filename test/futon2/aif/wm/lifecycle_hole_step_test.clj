(ns futon2.aif.wm.lifecycle-hole-step-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.trial :as trial]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-enaction-test :as fixture]
            [futon2.aif.wm.lifecycle-hole-observation :as observation]
            [futon2.aif.wm.lifecycle-hole-observation-test :as copies]
            [futon2.aif.wm.lifecycle-hole-step :as step]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]))

(deftest supported-cells-continue-the-exact-trial
  (copies/with-dispatch
    (fn [table pin dispatch]
      (doseq [[seen index] [[fixture/passing 0] [fixture/mismatch 6]]]
        (testing (str (:value seen) " at " (:tokens seen))
          (let [checked (observation/read-observation table pin dispatch seen)
                fuel (:fuel provisional/settings)
                engine-step trial/step
                engine-finish trial/finish
                calls (atom [])
                finished (atom nil)]
            (with-redefs [trial/step (fn [fuel state received]
                                       (let [result (engine-step fuel state received)]
                                         (swap! calls conj [state received (:state result)])
                                         result))
                          trial/finish (fn [state]
                                         (let [result (engine-finish state)]
                                           (reset! finished [state result])
                                           result))]
              (let [decision (choice/choice table pin (:handed dispatch))
                    {:keys [record enacted]} (step/observe-and-finish decision checked)
                    [[_ first-input active] [continued next-input stopped]] @calls
                    [finish-input result] @finished
                    said {:kind :said :value index}]
                (is (= 2 (count @calls)))
                (is (= {:kind :nothing} first-input))
                (is (= [:active 1] ((juxt :phase :t) active)))
                (is (identical? active (:trial decision)))
                (is (identical? active continued))
                (is (= index (:index checked)))
                (is (= said next-input))
                (is (identical? stopped finish-input))
                (is (identical? (:record result) record))
                (is (= (:unit decision) enacted))
                (is (= :valid (get-in result [:verdict :run])))
                (is (= 1 (:stop record)))
                (is (= [first-input said] (:rcv record)))
                (is (= (assoc (vec (repeat (count (:observations provisional/settings)) 0)) index 1)
                       (get-in record [:step 1 :stateEstimate])))
                (is (some? (:state result)))
                (when-let [finished-state (:state result)]
                  (is (= :trial-not-active (:reason (engine-step fuel finished-state said)))))))))))))

(deftest receipt-follows-the-checked-order
  (copies/with-dispatch
    (fn [table pin dispatch]
      (with-redefs [provisional/settings (update provisional/settings :observations
                                                  #(vec (reverse %)))]
        (let [decision (choice/choice table pin (:handed dispatch))
              checked (observation/read-observation table pin dispatch fixture/passing)
              result (:record (step/observe-and-finish decision checked))]
          (is (= 11 (:index checked)))
          (is (= {:kind :said :value (:index checked)} (get-in result [:rcv 1])))
          (is (= 1 (get-in result [:step 1 :stateEstimate (:index checked)]))))))))

(deftest zero-support-is-the-engines-refusal
  (copies/with-dispatch
    (fn [table pin dispatch]
      (let [decision (choice/choice table pin (:handed dispatch))
            checked (observation/read-observation table pin dispatch
                                                  (assoc fixture/passing :tokens (:medium fixture/tokens-by-cost)))
            index (:index checked)
            stepped (trial/step (:fuel provisional/settings) (:trial decision)
                                {:kind :said :value index})
            refusal (trial/finish (:state stepped))]
        (is (= 1 index))
        (is (zero? (get-in decision [:models (:unit decision) :predicted index])))
        (is (= :ok (:status stepped)))
        (is (= {:status :refused :reason :all-policy-weights-zero} refusal))
        (is (= refusal (step/observe-and-finish decision checked)))))))

(deftest requires-a-single-attempt-and-a-checked-observation
  (copies/with-dispatch
    (fn [table pin dispatch]
      (let [decision (choice/choice table pin fixture/nine)
            tied (choice/choice table pin fixture/both)
            returning (choice/choice table pin fixture/only-return)
            checked (observation/read-observation table pin dispatch fixture/passing)
            refused (observation/read-observation table pin dispatch (dissoc fixture/passing :instrument))]
        (is (= :selected (:status tied)))
        (is (= :stale-decision (:reason (step/observe-and-finish tied checked))))
        (is (= :return (:action returning)))
        (is (= :return-step-unruled (:reason (step/observe-and-finish returning nil))))
        (doseq [ambiguous [{:status :selected-tied :units (:tied tied)} {:status :indeterminate}]]
          (is (= :no-single-selection (:reason (step/observe-and-finish ambiguous checked)))))
        (is (= :invalid-instrument (:reason refused)))
        (is (identical? refused (step/observe-and-finish decision refused)))
        (doseq [unchecked [nil fixture/passing (with-meta checked nil)
                           (assoc checked :index 6) (assoc checked :observation fixture/mismatch)]]
          (is (= :unchecked-observation (:reason (step/observe-and-finish decision unchecked)))))))))

(deftest stale-decisions-are-refused-even-for-the-same-hole
  (copies/with-dispatch
    (fn [table pin dispatch]
      (let [checked (observation/read-observation table pin dispatch fixture/passing)
            decision (choice/choice table pin fixture/nine)
            other-pin (update pin :owner dissoc :two)
            other-table (update-in table [:holes 0 :name] str " changed")
            stale [(choice/choice table other-pin fixture/nine)
                   (choice/choice other-table pin fixture/nine)
                   (choice/choice table pin {#{:nine} 2})
                   (assoc decision :trial (:trial (choice/choice table pin fixture/nine)))]]
        (doseq [old stale]
          (is (= (:unit decision) (:unit old)))
          (is (= :stale-decision (:reason (step/observe-and-finish old checked)))))))))
