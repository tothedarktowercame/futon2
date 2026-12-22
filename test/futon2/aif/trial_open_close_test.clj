(ns futon2.aif.trial-open-close-test
  "R14 pieces 5f and 6: the runtime opens the trial at click 1 (and on a
  reselection, from the replacement) and closes a complete trial before the
  next selection; a complete trial never falls through to select."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.area-focus :as area-focus]
            [futon2.aif.focus-receipt :as focus-receipt]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.outer-observation :as outer-observation]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.outer-select-test :as ost]
            [futon2.aif.outer-state :as outer-state]
            [futon2.aif.outer-state-wiring-test :as wiring]
            [futon2.aif.placement-adapter :as placement-adapter]
            [futon2.aif.task-learned-model :as learned-model]
            [futon2.aif.task-policy-free-energy :as policy-f]
            [futon2.aif.task-trial :as task-trial]
            [futon2.aif.selection-world :as selection-world]
            [futon2.aif.wm.aligned-carrier :as aligned-carrier]))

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

(defn- click!
  "One click through the runtime's outer path with outer-select/select
  stubbed by SELECT-FN and the runner by RUNNER; the state file is a
  hermetic temp copy."
  [{:keys [state-file records giraffe-dir]} select-fn runner]
  (with-redefs-fn
    {#'runtime/find-giraffe-run (constantly giraffe-dir)
     #'outer-state/load-makeup (constantly wiring/makeup)
     #'outer-observation/outer-observation (constantly wiring/current-observation)
     #'focus-receipt/read-inputs (constantly {})
     #'focus-receipt/relation-context (constantly {})
     ;; hermetic: no seat contact, no live placement or world reads/writes
     #'area-focus/acquire-focus! (constantly nil)
     #'area-focus/load-corpus (constantly {})
     #'placement-adapter/load-placements (constantly {:status :absent :rows {} :source {}
                                                      :reason :no-pinned-source})
     #'placement-adapter/retain-sources! (fn [p _] p)
     #'selection-world/capture-census (constantly {:fixture true})
     #'runtime/produce-preselection-carrier!
     (fn [opts _ _]
       (aligned-carrier/produce!
        {:run-id (:run-id opts) :click-id (or (:click-id opts) (:run-id opts))
         :authority {:lean-revision "fixture-lean" :hazel-engine-revision "fixture-hazel" :hazel-rooms-revision "fixture-hazel-rooms"}
         :layer-types [:task-selection :cascade-construction :action-selection]
         :sources {:meta-field (str "sha256:" (apply str (repeat 64 "a")))
                   :pattern-corpus (str "sha256:" (apply str (repeat 64 "b")))
                   :operator-turns (str "sha256:" (apply str (repeat 64 "c")))}}))
     #'outer-select/select select-fn
     #'runtime/run-ordinary-opportunity-with-task! runner}
    (fn []
      (#'runtime/run-ordinary-opportunity!
       {:outer/state-path (.getPath state-file)
        :run-record-dir (.getPath records)}))))

(defn- env []
  (let [root (wiring/temp-dir)]
    {:state-file (io/file root "state.edn")
     :records (doto (io/file root "records") .mkdirs)
     :giraffe-dir (doto (io/file root "giraffe") .mkdirs)}))

(defn- read-state [e] (outer-state/read-state wiring/makeup (:state-file e)))

(defn- sha-of [sel] (get-in sel [:enactment :selection-sha]))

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

(defn- write! [e state] (outer-state/write-state! (.getPath (:state-file e)) state))

(defn- pending-of [sel run-id]
  {:run-id run-id :giraffe/run-id "old-run"
   :selection (assoc sel :makeup/sha256 (:makeup/sha256 wiring/makeup))})

(deftest a-chosen-click-1-opens-the-trial-beside-pending
  (let [e (env)
        r (click! e (constantly @sel-1) (fn [opts] {:ran (:run-id opts)}))
        st (read-state e)
        tr (:outer/trial st)]
    (println "piece 5f click 1:" {:pending-run (get-in st [:pending :run-id])
                                  :trial-id (:trial-id tr) :epoch (:epoch tr)
                                  :opened-by (:opened-by tr)
                                  :policies (mapv :id (:policies tr))})
    (is (= (:ran r) (get-in st [:pending :run-id])))
    (is (task-trial/valid-trial? tr outer-select/max-chain-depth))
    (is (= 1 (:epoch tr)))
    (is (= (get-in st [:pending :run-id]) (:trial-id tr)))
    (is (= (sha-of @sel-1) (get-in tr [:opened-by :selection-sha])))
    (is (= (sha-of (get-in st [:pending :selection])) (get-in tr [:opened-by :selection-sha])))))

(deftest a-reselection-opens-the-trial-from-the-replacement
  (let [e (env)
        calls (atom 0)
        select-fn (fn [& _] (if (= 1 (swap! calls inc)) @sel-1 @sel-2))
        runner (fn [opts]
                 ((:selected-target-reading-reselect-fn opts)
                  {:target (get-in @sel-1 [:selection :selected :target])
                   :kind :reading-refused})
                 {:ran (:run-id opts)})
        _ (click! e select-fn runner)
        st (read-state e)
        tr (:outer/trial st)
        replacement (get-in st [:pending :selection])]
    (println "piece 5f reselection:" {:initial-sha (sha-of @sel-1) :replacement-sha (sha-of replacement)
                                      :trial-opened-by-sha (get-in tr [:opened-by :selection-sha])
                                      :selected [(get-in @sel-1 [:selection :selected :target])
                                                 (get-in replacement [:selection :selected :target])]})
    (is (= 2 @calls) "select ran for the click and for the reselection")
    (is (not= (sha-of @sel-1) (sha-of replacement)) "the fixture can tell the two selections apart")
    (is (= (sha-of replacement) (get-in tr [:opened-by :selection-sha])))
    (is (= (get-in replacement [:selection :selected :target]) (get-in tr [:opened-by :chosen-task])))))

(deftest deferred-learning-opens-no-trial
  (let [e (env)
        _ (write! e (assoc (outer-state/init-state wiring/makeup)
                           :pending (pending-of @sel-1 "run-unfinished")))
        before (slurp (:state-file e))
        r (click! e (constantly @sel-2) (fn [opts] {:ran (:run-id opts)}))]
    (println "piece 5f deferred:" {:ran (some? (:ran r))
                                   :trial? (contains? (read-state e) :outer/trial)})
    (is (some? (:ran r)) "the click still ran its task")
    (is (= before (slurp (:state-file e))) "deferred learning writes no state")
    (is (not (contains? (read-state e) :outer/trial)))))

(deftest a-complete-trial-closes-and-the-next-click-opens-a-new-one
  (let [e (env)
        old (complete-trial @sel-1 "trial-1" ["run-1" "run-2" "run-3"])
        _ (write! e (assoc (outer-state/init-state wiring/makeup) :outer/trial old))
        r (click! e (constantly @sel-2) (fn [opts] {:ran (:run-id opts)}))
        st (read-state e)
        closed (get-in st [:outer/closed-trials "trial-1"])]
    (println "piece 6 close:" (pr-str (dissoc closed :choices :opened-by))
             "new trial" (get-in st [:outer/trial :trial-id]) "epoch" (get-in st [:outer/trial :epoch]))
    (is (= :all-epochs-observed (task-trial/complete-reason old)))
    (is (= ["run-1" "run-2" "run-3"] (:receipt-run-ids closed)))
    (is (= (:choices old) (:choices closed)))
    (is (= :all-epochs-observed (:reason closed)))
    (is (= (:ran r) (get-in st [:outer/trial :trial-id]) (get-in st [:pending :run-id])))
    (is (= 1 (get-in st [:outer/trial :epoch])))
    (is (= (sha-of @sel-2) (get-in st [:outer/trial :opened-by :selection-sha])))))

(deftest a-complete-unclosed-trial-refuses-and-never-reaches-select
  (let [e (env)
        old (complete-trial @sel-1 "trial-1" ["run-1" "run-2" "run-3"])
        ;; deferred learning (the pending run has no record): this click
        ;; writes no state, so it cannot close the trial
        _ (write! e (assoc (outer-state/init-state wiring/makeup)
                           :outer/trial old :pending (pending-of @sel-1 "run-unfinished")))
        before (slurp (:state-file e))
        selected (atom 0)
        ran (atom 0)
        r (click! e (fn [& _] (swap! selected inc) (throw (ex-info "select must not run" {})))
                  (fn [_] (swap! ran inc) {:ran true}))]
    (println "piece 6 unclosed:" (pr-str (select-keys r [:absent :reason]))
             "select calls" @selected "runner calls" @ran)
    (is (= :trial-complete-unclosed (:reason r)))
    (is (= 0 @selected))
    (is (= 0 @ran))
    (is (= before (slurp (:state-file e))))))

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
