(ns futon2.aif.generic.kind-carry-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.carry :as carry]
            [futon2.aif.generic.kind-trial-test :as fixture]
            [futon2.aif.generic.trial :as trial]))

(def uniform
  {:states [:s] :observations [0 1] :actions [:stay] :horizon 1
   :B [[[1]]] :beta-prior 1 :delta-beta 1/8
   :record-options {:n 4096 :fuel 8}
   :counts {:a [[1/3 1/3]] :c [1/3 1/3] :d [1] :e [1]}
   :rates {:eta-a 1 :eta-c 1 :eta-e 1 :omega-a 1 :omega-c 1 :omega-d 1/3 :omega-e 1/3}
   :likelihood-precision {:rate0 4/3 :floor 1/2 :omega 1 :muted false :options fixture/options}})

(defn transfer [finished mode]
  (let [state (:state finished)
        model (:model state)
        settings (assoc (select-keys model [:states :observations :actions :horizon :policy-order])
                        :epoch nil :rates (:rates-source state) :stop-test (:stop-test state)
                        :precision-options fixture/options :carry mode)]
    (carry/successor-input finished settings)))

(def expected {:mode :learned :options fixture/options})
(def exact {:mode :exact})
(def counts-only {:mode :rounded :grid-exponent 1 :round-rate false})
(def both (assoc counts-only :round-rate true))

(deftest lean-seams-through-the-engine
  ;; QKindsCarryExample.starts and reads. Two opposite point readings.
  (let [first-run (fixture/run-trial uniform [0 1])
        entry (carry/chain-entry first-run)]
    (is (:valid (:verdict first-run)))
    (is (= 4/3 (get-in entry [:kinds :initial :rate0])))
    (is (= 3/4 (get-in entry [:kinds :initial :zeta])))
    (is (= [[4/3 4/3]] (get-in entry [:kinds :counts :aAfter])))
    (is (= [4/3 4/3] (get-in entry [:kinds :counts :cAfter])))
    (is (= [4/3] (get-in entry [:record :dAfter]) (get-in entry [:record :eAfter])))
    (is (= {:status :ok :seams 0} (carry/check-chain [entry] nil expected)))
    (is (= :first-rate (:part (carry/check-chain [(assoc-in entry [:kinds :precision :rate1] 1)]
                                                 nil expected))))
    (is (= :kinds (:part (carry/check-chain [(dissoc entry :kinds)] nil expected))))
    (is (= :precision-mode (:part (carry/check-chain [entry] nil {:mode :fixed}))))
    (is (= :precision-options (:part (carry/check-chain [entry]))))
    (is (= :precision-options (:part (carry/check-chain [entry] nil (assoc-in expected [:options :fuel] 3)))))
    (is (= :precision-mode (:part (carry/check-chain [(dissoc (update entry :adapter dissoc :carry/precision)
                                                            :kinds)] nil expected))))
    (is (= :precision-options (:reason (carry/successor-input first-run {}))))
    (is (= :invalid-verdict (:reason (transfer (dissoc first-run :kinds) exact))))
    (is (= :invalid-settings (:reason (transfer first-run (dissoc both :round-rate)))))
    (doseq [[mode value rate zeta] [[exact 4/3 4/3 3/4]       ; exactCarry
                                   [counts-only 3/2 4/3 3/4] ; roundedCounts
                                   [both 3/2 3/2 2/3]]]      ; roundedRate
      (let [next (:input (transfer first-run mode))
            second-run (fixture/run-trial next [0 1])
            entries [entry (carry/chain-entry second-run)]
            checked (if (= mode exact)
                      (carry/check-chain entries nil expected)
                      (carry/check-chain-rounded 1 entries nil (assoc expected :round-rate (:round-rate mode))))]
        (is (= {:a [[value value]] :c [value value] :d [value] :e [value]} (:counts next)))
        (is (= rate (get-in next [:likelihood-precision :rate0])))
        (is (= 4/3 (get-in next [:likelihood-precision :rate1])))
        (is (:valid (:verdict second-run)))
        (is (= zeta (get-in second-run [:kinds :initial :zeta])))
        (is (= {:status :ok :seams 1} checked))
        (when (= mode both)
          ;; roundedDiffers and mixedRefused
          (is (= :a (:part (carry/check-chain entries nil expected))))
          (is (= :precision (:part (carry/check-chain-rounded 1 entries nil
                                                               (assoc expected :round-rate false)))))
          (is (= :precision-mode (:part (carry/check-chain-rounded 1
                                                                   (assoc-in entries [1 :adapter :carry/precision] nil)
                                                                   nil (assoc expected :round-rate true))))))))))

(deftest muted-rates-never-round
  (let [first-run (fixture/run-trial (assoc-in uniform [:likelihood-precision :muted] true) [0 1])
        next (:input (transfer first-run both))]
    (is (= 4/3 (get-in next [:likelihood-precision :rate0])))
    (is (= 0 (get-in (trial/begin next) [:model :kind-prior :initial :zeta])))))

(defn constructed [weight]
  (-> fixture/input
      (assoc :actions [0 1] :B [[[1 0] [1 0]] [[0 1] [0 1]]])
      (assoc-in [:counts :d] [9 1])
      (assoc-in [:counts :e] [1 weight])
      (assoc-in [:counts :c] [3 1])
      (assoc-in [:rates :eta-a] 0)
      (assoc-in [:rates :eta-c] 0)
      (assoc-in [:rates :eta-e] 0)))

(deftest constructed-next-trial-trust-and-first-choice
  ;; Keep all carried counts and the same new observation in each control.
  (doseq [[weight reading before after] [[9/5 0 1 0] [2 0 1 1] [1 1 0 0]]]
    (let [first-run (fixture/run-trial (constructed weight) [reading nil])
          input (:input (transfer first-run exact))
          control (assoc-in input [:likelihood-precision :rate0] 1)
          second-run (fixture/run-trial input [0 nil])
          fixed-rate (fixture/run-trial control [0 nil])
          entries (mapv carry/chain-entry [first-run second-run])
          zeta (get-in second-run [:kinds :initial :zeta])
          belief (get-in second-run [:record :step 0 :belief 0 0])
          held (get-in fixed-rate [:record :step 0 :belief 0 0])]
      (is (every? #(get-in % [:verdict :valid]) [first-run second-run fixed-rate]))
      (is (= {:status :ok :seams 1} (carry/check-chain entries nil expected)))
      (is (= 1 (get-in first-run [:kinds :initial :zeta])))
      (is (= (/ 1 (get-in first-run [:kinds :precision :next])) zeta))
      (is (if (= reading 0) (> zeta 1) (< zeta 1)))
      (is (if (= reading 0) (> belief held) (< belief held)))
      (is (= before (get-in fixed-rate [:record :step 0 :action])))
      (is (= after (get-in second-run [:record :step 0 :action])))
      (is (= (get-in second-run [:record :step 0 :W]) (get-in fixed-rate [:record :step 0 :W])))
      (is (not= (get-in second-run [:record :step 0 :A]) (get-in fixed-rate [:record :step 0 :A]))))))
