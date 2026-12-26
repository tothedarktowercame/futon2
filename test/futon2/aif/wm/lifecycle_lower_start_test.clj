(ns futon2.aif.wm.lifecycle-lower-start-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.generic.trial :as trial]
            [futon2.aif.wm.lifecycle-lower-model-input :as p2]))

(defn- start [binding receipt fuel]
  (if (io/resource "futon2/aif/wm/lifecycle_lower_start.clj")
    ((requiring-resolve 'futon2.aif.wm.lifecycle-lower-start/lower-start)
     binding receipt fuel)
    {:status :implementation-missing}))

(def ^:private prepared
  {:authority
   {:order {:states [[:holds :probed] [:holds :not-probed]
                     [:fails :probed] [:fails :not-probed]]
            :observations [[:passing-witness :low] [nil :over-budget]
                           [:recorded-mismatch :medium] [nil :low]
                           [:passing-witness :high] [:recorded-mismatch :over-budget]
                           [:passing-witness :medium] [nil :high]
                           [:recorded-mismatch :low] [:passing-witness :over-budget]
                           [nil :medium] [:recorded-mismatch :high]]
            :actions [:attempt :return-to-operator]}
    :handed-prior 3/4}
   :declaration
   (let [states [[:holds :probed] [:holds :not-probed] [:fails :probed] [:fails :not-probed]]
         observations [[:passing-witness :low] [nil :over-budget]
                       [:recorded-mismatch :medium] [nil :low]
                       [:passing-witness :high] [:recorded-mismatch :over-budget]
                       [:passing-witness :medium] [nil :high]
                       [:recorded-mismatch :low] [:passing-witness :over-budget]
                       [nil :medium] [:recorded-mismatch :high]]]
     {:order {:states states :observations observations :actions [:attempt :return-to-operator]}
      :handed-prior 3/4
      :beta-prior 1
      :rates {:eta-a 1/2 :eta-c 1/3 :eta-e 1/4
              :omega-a 1 :omega-c 1/2 :omega-d 3/4 :omega-e 1}
      :counts {:instrument {:holds {:passing-witness 3 :recorded-mismatch 1}
                            :fails {:passing-witness 1 :recorded-mismatch 2}}
               :attempt-cost {:low 2 :medium 3 :high 5 :over-budget 7}
               :return-cost {:low 1 :medium 2 :high 3 :over-budget 4}
               :leak 1/10
               :preference (zipmap observations [5 1 9 2 7 12 6 3 10 8 4 11])
               :d (zipmap states [5 1 2 8])
               :e {[:attempt] 3 [:return-to-operator] 1}}})})

(deftest fixed-budget-stock-start
  (let [receipt {:kind :nothing}
        fuel 20
        input (:input (p2/lower-model-input prepared))
        expected (trial/step fuel (trial/begin input) receipt)
        {:keys [status stage model-input decision result] :as trace}
        (start prepared receipt fuel)
        state (:state result)]
    (is (= [:selected :trial-step] [status stage]))
    (is (= :ok (:status result)) "stock step status is not the decision")
    (is (= [:selected 0] ((juxt :status :action) decision)))
    (is (= expected result))
    (is (= (get-in result [:state :record :step 0 :engine-action])
           (:action state) decision))
    (is (= input model-input))
    (is (= fuel (:fuel trace)))
    (is (= receipt (:receipt trace) (:received result)))
    (is (= [receipt] (:observations state)))
    (is (= [receipt nil] (get-in state [:record :rcv])))
    (is (= 1 (:t state)))
    (is (= :active (:phase state)))
    (is (nil? (get-in state [:record :step 1])))
    (is (nil? (get-in state [:record :wholeCounts])))
    (is (= (:counts model-input) (:counts-source state)))
    (is (= [5 1 2 8] (get-in state [:record :dBefore])))
    (is (= [0 3/4 0 1/4] (:handed-D model-input)
           (get-in state [:record :dHanded]) (get-in state [:model :D])))
    (is (= 1/4096 (:delta-beta model-input) (:delta-beta state)))))

(deftest receipt-and-fuel-are-explicit
  (doseq [receipt [nil {} {:kind :said :value 0} {:kind :could-not-say}
                   {:kind :nothing :value nil}]]
    (is (= {:status :refused :stage :step-0-input :reason :invalid-step-0-receipt}
           (start prepared receipt 20))))
  (doseq [fuel [nil -1 1/2 1.0 1N]]
    (is (= {:status :refused :stage :step-0-input :reason :invalid-fuel}
           (start prepared {:kind :nothing} fuel)))))

(deftest p2-refusal-is-retained
  (let [mismatch (assoc-in prepared [:authority :handed-prior] 1/2)
        expected (p2/lower-model-input mismatch)
        trace (start mismatch {:kind :nothing} 20)]
    (is (= :declaration-mismatch (:reason expected)))
    (is (= [:refused :p2] ((juxt :status :stage) trace)))
    (is (= expected (:result trace)))
    (is (not (contains? trace :decision)))))

(deftest stock-indeterminacy-is-not-a-selection
  (let [trace (start prepared {:kind :nothing} 0)
        decision (:decision trace)]
    (is (= [:indeterminate :trial-step] ((juxt :status :stage) trace)))
    (is (= :ok (get-in trace [:result :status])))
    (is (= [:indeterminate :action-masses-overlap]
           ((juxt :status :reason) decision)))
    (is (= (get-in trace [:result :state :record :step 0 :engine-action]) decision))
    (is (not (contains? decision :action)))))

(deftest ordinary-sorted-receipt-is-forwarded-unchanged
  (let [receipt (sorted-map :kind :nothing)
        trace (start prepared receipt 20)]
    (is (= :selected (:status trace)))
    (is (identical? receipt (:receipt trace)))
    (is (identical? receipt (get-in trace [:result :received])))
    (is (identical? receipt (get-in trace [:result :state :record :rcv 0])))))

(deftest local-receipt-read-failure-is-a-preflight-refusal
  (let [receipt {:kind :nothing}
        ordinary-keys keys
        calls (atom [])
        read-failure (ex-info "simulated local receipt read failure" {})
        result (with-redefs [clojure.core/keys (fn [x]
                                                 (if (identical? receipt x)
                                                   (throw read-failure)
                                                   (ordinary-keys x)))
                             p2/lower-model-input (fn [_] (swap! calls conj :p2))
                             trial/begin (fn [_] (swap! calls conj :begin))
                             trial/step (fn [_ _ _] (swap! calls conj :step))]
                 (try (start prepared receipt 20)
                      (catch clojure.lang.ExceptionInfo ex ex)))]
    (is (= {:status :refused :stage :step-0-input :reason :invalid-step-0-receipt}
           result))
    (is (empty? @calls))))

(deftest downstream-exception-is-not-a-preflight-refusal
  (let [failure (ex-info "simulated downstream failure" {})]
    (with-redefs [trial/step (fn [_ _ _] (throw failure))]
      (is (identical? failure (try (start prepared {:kind :nothing} 20)
                                   (catch clojure.lang.ExceptionInfo ex ex)))))))
