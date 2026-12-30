(ns futon2.aif.trial-open-close-test
  "R14: grouping receipts and closing complete trials in outer state."
  (:require [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.outer-select-test :as ost]
            [futon2.aif.outer-state :as outer-state]
            [futon2.aif.outer-state-wiring-test :as wiring]
            [futon2.aif.task-learned-model :as learned-model]
            [futon2.aif.task-policy-free-energy :as policy-f]
            [futon2.aif.task-trial :as task-trial]))

(use-fixtures :each menu-fixture/with-fixture-constructor)

;; Select reads learned A and E and deliberately supplies no default rates.
(def chain-makeup
  {:a-kappa 100 :a-seed 1 :eta-a 1 :omega-a 1
   :eta-e 1 :omega-e 9/10 :e-seed 1
   :cascades [{:id :start :patterns ["only-what-can-start-now"] :steps [:ready-gate]}
              {:id :discover :patterns ["find-out-before-building"]
               :steps [{:gate-status :undetermined}]}]})

(defn- chain-obs [rank-08 rank-10]
  {:focus "M-focus"
   :relation (fn [_ _] :associated)
   :field [{:target "T-10" :reach 1/2 :reach-source :default-reach}
           {:target "T-08" :reach 1/2 :reach-source :default-reach}]
   :facts {"T-08" {:status :ready :unblocks 0 :cone 0 :rank rank-08}
           "T-10" {:status :ready :unblocks 0 :cone 0 :rank rank-10}}})

(defn- fixture-selection
  "A real outer-select/select result on the fixture menu, with the pin the
  runtime's selection carries (as task-trial-test builds it)."
  [obs]
  (let [sel (-> (outer-select/select chain-makeup ost/base-state obs)
                (update :cascades (fn [cs] (mapv #(assoc % :enactment-mode :implementation) cs))))]
    (assoc sel :enactment {:mode :implementation :outer-cascade-id (:cascade-id sel)
                           :selection-sha (outer-select/enactment-selection-sha sel)})))


(def sel-1 (delay (fixture-selection (chain-obs 1 3))))
(def sel-2 (delay (fixture-selection (chain-obs 3 1))))

(defn- complete-trial
  "A trial opened from SEL with id TRIAL-ID and all T epochs observed, the
  k-th ending from run (nth RUN-IDS k)."
  [sel trial-id run-ids]
  (reduce (fn [tr run-id]
            (policy-f/trial-observe tr {:run-id run-id :ending-class :related
                                        :action (nth (:actions (first (:policies tr)))
                                                     (dec (:epoch tr)))}))
          (task-trial/open-trial sel {:T outer-select/max-chain-depth :run-id trial-id})
          run-ids))
(deftest learned-model-groups-a-closed-trials-receipts-as-its-receipt-lists-them
  ;; Consumption receipts carry :trial-epoch = the trial's new :observed entry
  ;; plus :trial-id, exactly as outer-state/consume-observation builds them.
  (let [consume (fn [{:keys [state n]} run-id]
                  (let [tr (policy-f/trial-observe
                            (:outer/trial state)
                            {:run-id run-id :ending-class :related
                             :action (nth (:actions (first (:policies (:outer/trial state))))
                                          (dec (:epoch (:outer/trial state))))})
                        receipt {:run-id run-id :click-count-before n :click-count-after (inc n)
                                 :trial-epoch (assoc (peek (:observed tr)) :trial-id (:trial-id tr))}]
                    {:n (inc n)
                     :state (-> state (assoc :outer/trial tr)
                                (assoc-in [:outer/consumptions run-id] receipt))}))
        run-trial (fn [acc trial-id sel run-ids]
                    (let [acc (update acc :state assoc :outer/trial
                                      (task-trial/open-trial sel {:T outer-select/max-chain-depth
                                                                  :run-id trial-id}))
                          acc (reduce consume acc run-ids)
                          closing (outer-state/close-complete-trial (:state acc))]
                      (is (= :closed (:status closing)))
                      (assoc acc :state (:state closing))))
        legacy {:run-id "run-0" :click-count-before 0 :click-count-after 1}
        acc {:n 1 :state (assoc (outer-state/init-state wiring/makeup)
                                :outer/consumptions {"run-0" legacy})}
        acc (run-trial acc "trial-A" @sel-1 ["run-a1" "run-a2" "run-a3"])
        acc (run-trial acc "trial-B" @sel-2 ["run-b1" "run-b2" "run-b3"])
        st (:state acc)
        grouped (mapv #(mapv :run-id %) (#'learned-model/ordered-trials st))
        closed (:outer/closed-trials st)]
    (println "piece 6 grouping: ordered-trials" grouped)
    (println "piece 6 grouping: closed receipts" (into (sorted-map) (map (fn [[k v]] [k (:receipt-run-ids v)])) closed))
    (is (#'outer-state/valid-state? st))
    (is (= [["run-0"] ["run-a1" "run-a2" "run-a3"] ["run-b1" "run-b2" "run-b3"]] grouped))
    (is (= (get-in closed ["trial-A" :receipt-run-ids]) (nth grouped 1)))
    (is (= (get-in closed ["trial-B" :receipt-run-ids]) (nth grouped 2)))
    (is (= #{[:trial "trial-A"]} (set (map learned-model/trial-key-of
                                         (map #(get-in st [:outer/consumptions %])
                                              (get-in closed ["trial-A" :receipt-run-ids]))))))
    (is (not (contains? st :outer/trial)))))

(deftest close-is-a-no-op-on-an-open-trial-and-refuses-a-second-close
  (let [open (task-trial/open-trial @sel-1 {:T outer-select/max-chain-depth :run-id "trial-1"})
        st (assoc (outer-state/init-state wiring/makeup) :outer/trial open)]
    (is (nil? (task-trial/complete-reason open)))
    (is (= {:status :none :state st} (outer-state/close-complete-trial st))))
  (let [old (complete-trial @sel-1 "trial-1" ["run-1" "run-2" "run-3"])
        st (assoc (outer-state/init-state wiring/makeup) :outer/trial old)
        closed (:state (outer-state/close-complete-trial st))]
    (is (= :trial-already-closed
           (try (outer-state/close-complete-trial (assoc closed :outer/trial old)) nil
                (catch clojure.lang.ExceptionInfo x (:kind (ex-data x))))))
    (testing "a tampered closed-trial receipt makes the state invalid"
      (is (not (#'outer-state/valid-state?
                (assoc-in closed [:outer/closed-trials "trial-1" :receipt-run-ids] ["run-9"])))))))
