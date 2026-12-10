(ns futon2.aif.absent-ending-discharge-test
  "R14 piece 5h: a pending whose ending can never be read (:run-abandoned,
  :terminal-ending-class-absent) is discharged as an absent observation --
  a typed {:term :none} entry, no F, no learning -- and the click goes on.
  Hermetic: the piece-5g click harness (trial-click-t-test), temp state
  file and run-record dir, select and the runner stubbed, the previous
  run's ending stubbed."
  (:require [clojure.test :refer [deftest is testing use-fixtures]]
            [clojure.walk :as walk]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.outer-state :as outer-state]
            [futon2.aif.task-policy-free-energy :as policy-f]
            [futon2.aif.trial-click-t-test :as tct]))

(use-fixtures :each menu-fixture/with-fixture-constructor)

(def ^:private env @#'tct/env)
(def ^:private click! @#'tct/click!)
(def ^:private read-state @#'tct/read-state)
(def ^:private chain-obs @#'tct/chain-obs)
(def ^:private fixture-selection @#'tct/fixture-selection)

(def ^:private evidence
  {:kind :jvm-restart :jvm-started-at "2026-11-24T09:00:00Z"})

(defn- abandoned [run-id]
  {:status :deferred :reason :run-abandoned :run-id run-id
   :abandonment-evidence evidence})

(defn- has-F? [x]
  (let [found (atom false)]
    (walk/postwalk (fn [v] (when (and (map? v) (contains? v :F)) (reset! found true)) v) x)
    @found))

(deftest the-two-reason-sets-agree
  (is (= outer-state/absent-ending-reasons runtime/trial-ending-unrecoverable-reasons)))

;;; --- trial open: the epoch advances with the typed entry -------------------

(deftest trial-open-abandoned-run-advances-the-epoch-with-the-typed-entry
  (let [e (env)
        obs (chain-obs)
        sel (fixture-selection obs)
        _ (click! e {:obs obs :select-fn (constantly sel)})
        st1 (read-state e)
        run-1 (get-in st1 [:pending :run-id])
        pick (get-in sel [:selection :selected :target])
        ran (atom [])
        r (click! e {:obs obs :ending abandoned
                     :runner (fn [o] (swap! ran conj (:run-id o)) {:ran (:run-id o) :task (:task o)})})
        st2 (read-state e)
        tr (:outer/trial st2)
        entry (first (:observed tr))
        learning (get-in st2 [:pending :selection :outer/learning])]
    (println "piece 5h trial open:" (pr-str {:epoch (:epoch tr) :observed (:observed tr)
                                             :learning (select-keys learning [:status :reason :discharge])
                                             :ran (:ran r)}))
    (is (= 1 (:epoch (:outer/trial st1))))
    (testing "the epoch advances with the typed entry"
      (is (= 2 (:epoch tr)))
      (is (= {:epoch 1 :term :none :reason :run-abandoned :run run-1 :action pick} entry))
      (is (not (has-F? (:observed tr))) "no F for an absent observation")
      (is (= :no-observed-epoch (:status (policy-f/trial-free-energy tr)))))
    (testing "the click goes on as at an advanced epoch: choice 2 made and enacted"
      (is (= 2 (count (:choices tr))))
      (is (= 1 (count @ran)))
      (is (= (first @ran) (get-in st2 [:pending :run-id])))
      (is (not= run-1 (get-in st2 [:pending :run-id]))))
    (testing "no learning: no consumption receipt, click count unchanged"
      (is (nil? (get-in st2 [:outer/consumptions run-1])))
      (is (= (:click-count st1) (:click-count st2))))
    (testing "the discharge is recorded beside the click's outcome"
      (is (= :discharged (:status learning)))
      (is (= :run-abandoned (:reason learning)))
      (is (= evidence (:abandonment-evidence learning)))
      (is (= (assoc entry :trial-id (:trial-id tr)) (:discharge learning))))))

(deftest the-discharge-needs-its-evidence-and-its-run
  (testing "no abandonment evidence: 5g's :trial-ending-unrecoverable, nothing written"
    (let [e (env)
          obs (chain-obs)
          _ (click! e {:obs obs :select-fn (constantly (fixture-selection obs))})
          before (slurp (:state-file e))
          r (click! e {:obs obs :ending (fn [id] {:status :deferred :reason :run-abandoned :run-id id})})]
      (is (= :trial-ending-unrecoverable (:outcome r)))
      (is (= before (slurp (:state-file e))))))
  (testing "a different run id is not this pending's ending"
    (let [st {:pending {:run-id "a"} :outer/trial nil}
          l {:status :deferred :reason :run-abandoned :run-id "b"
             :abandonment-evidence evidence :state st}]
      (is (= l (outer-state/discharge-absent-ending l))))))

;;; --- no trial: the 11-23 pending ---------------------------------------------

(def pending-11-23
  "Shaped like the live 11-23 pending (outer-state.edn read from a /tmp copy
  on 2026-12-10): no :outer/trial in the state, no :policy-posterior on the
  selection; the selection is trimmed to the keys discharge and select read."
  {:run-id "2026-11-23-d72ae3ee-aefa-4094-a078-002e15144b8c"
   :giraffe/run-id "20261124T035643.246Z-dcad8806"
   :selection {:cascade-id :giraffe-order--chain-3
               :selection {:selected {:target "M-interim-director-proxy-metric-inventory"
                                      :reach 3/4
                                      :reach-source :giraffe-status-readiness-prior-v1}}}})

(defn- state-11-23 []
  {:schema outer-state/state-schema
   :makeup/sha256 (:makeup/sha256 tct/makeup)
   :click-count 53
   :pending pending-11-23})

(deftest no-trial-abandoned-pending-is-cleared-and-a-trial-opens
  (let [e (env)
        obs (chain-obs)
        sel (fixture-selection obs)
        _ (outer-state/write-state! (.getPath (:state-file e)) (state-11-23))
        ran (atom 0)
        r (click! e {:obs obs :select-fn (constantly sel) :ending abandoned
                     :runner (fn [o] (swap! ran inc) {:ran (:run-id o) :task (:task o)})})
        st (read-state e)
        learning (get-in st [:pending :selection :outer/learning])]
    (println "piece 5h no trial:" (pr-str {:learning (select-keys learning [:status :reason :run-id :discharge])
                                           :pending (get-in st [:pending :run-id])
                                           :trial (select-keys (:outer/trial st) [:trial-id :epoch :observed])
                                           :ran (:ran r)}))
    (testing "the pending is cleared and replaced by this click's run"
      (is (not= (:run-id pending-11-23) (get-in st [:pending :run-id])))
      (is (= (:ran r) (get-in st [:pending :run-id])))
      (is (= 1 @ran)))
    (testing "no F and no learning are recorded"
      (is (nil? (get-in st [:outer/consumptions (:run-id pending-11-23)])))
      (is (= 53 (:click-count st)))
      (is (not (has-F? (:discharge learning))))
      (is (not (has-F? (:outer/trial st)))))
    (testing "a trial opens as on any click 1"
      (is (= 1 (get-in st [:outer/trial :epoch])))
      (is (= [] (get-in st [:outer/trial :observed]))))
    (testing "the discharge is on the click's record"
      (is (= :discharged (:status learning)))
      (is (= {:term :none :reason :run-abandoned :run (:run-id pending-11-23)
              :action "M-interim-director-proxy-metric-inventory"}
             (:discharge learning))))))

(deftest terminal-class-absent-discharges-too
  (let [e (env)
        obs (chain-obs)
        _ (outer-state/write-state! (.getPath (:state-file e)) (state-11-23))
        _ (click! e {:obs obs :select-fn (constantly (fixture-selection obs))
                     :ending (fn [id] {:status :deferred :reason :terminal-ending-class-absent
                                       :run-id id :classification-absence {:reason :unqualified}})})
        st (read-state e)]
    (is (= :terminal-ending-class-absent
           (get-in st [:pending :selection :outer/learning :discharge :reason])))
    (is (= 1 (get-in st [:outer/trial :epoch])))))

;;; --- a run in flight still waits ---------------------------------------------

(deftest run-in-flight-still-waits
  (testing "trial open: :trial-awaiting-ending, nothing written"
    (let [e (env)
          obs (chain-obs)
          _ (click! e {:obs obs :select-fn (constantly (fixture-selection obs))})
          before (slurp (:state-file e))
          r (click! e {:obs obs :ending (fn [id] {:status :deferred :reason :run-in-flight :run-id id})})]
      (is (= :trial-awaiting-ending (:outcome r)))
      (is (= before (slurp (:state-file e))))))
  (testing "no trial: the pending stays, nothing written"
    (let [e (env)
          obs (chain-obs)
          _ (outer-state/write-state! (.getPath (:state-file e)) (state-11-23))
          before (slurp (:state-file e))
          _ (click! e {:obs obs :select-fn (constantly (fixture-selection obs))
                       :ending (fn [id] {:status :deferred :reason :run-in-flight :run-id id})})]
      (is (= before (slurp (:state-file e))))
      (is (= (:run-id pending-11-23) (get-in (read-state e) [:pending :run-id]))))))
