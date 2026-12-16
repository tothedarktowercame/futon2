(ns futon2.aif.trial-free-energy-test
  "R14 piece 3: F per policy summed over a trial's observed epochs
  (task-policy-free-energy/trial-epoch-term, trial-observe,
  trial-free-energy) and its append at consumption (outer-state)."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.outer-state :as state]
            [futon2.aif.outer-state-test :as state-test]
            [futon2.aif.task-policy-free-energy :as policy-f]
            [futon2.aif.task-policy-free-energy-test :as pf-test]
            [futon2.aif.task-trial :as task-trial]))

(use-fixtures :each menu-fixture/with-fixture-constructor)

(defn- close? [a b] (< (Math/abs (- (double a) (double b))) 1e-12))

(def stop-q {:stop-the-line 1})

(def trial
  "Two task policies and stopping, T 3. On the classes observed below,
  epoch 1 predicts :focused at 4/5 (p-a) and 1/20 (p-b); epoch 2 predicts
  :related at 3/5 (p-a) and 3/10 (p-b). Epoch-1 q puts different mass on
  :related, so scoring epoch 2 against q[0] gives other numbers."
  {:schema task-trial/trial-schema
   :likelihood-contract task-trial/likelihood-contract
   :trial-id "run-1" :T 3 :epoch 1
   :opened-by {:run-id "run-1" :selection-id "sel-1" :selection-sha "abc" :chosen-task "T-1"}
   :precision {} :f-source :trial-epoch-1-common :e-source :uniform
   :policies [{:id "p-a" :cascade-id "p-a" :enactment-mode :implementation
               :row {:id "p-a" :digest "digest-p-a" :enactment-mode :implementation}
               :scoring-entry {:id "p-a" :pick "T-1"}
               :actions ["T-1" "T-2" :stop] :G 1.0
               :q [{:focused 4/5 :related 1/10 :unrelated 1/10}
                   {:focused 1/5 :related 3/5 :unrelated 1/5}
                   stop-q]}
              {:id "p-b" :cascade-id "p-b" :enactment-mode :implementation
               :row {:id "p-b" :digest "digest-p-b" :enactment-mode :implementation}
               :scoring-entry {:id "p-b" :pick "T-9"}
               :actions ["T-9" :stop :stop] :G 2.0
               :q [{:focused 1/20 :related 9/10 :unrelated 1/20}
                   {:focused 1/10 :related 3/10 :unrelated 3/5}
                   stop-q]}
              {:id :stopping :actions [:stop :stop :stop] :G 3.0
               :q [stop-q stop-q stop-q]}]
   :same-as-stopping [] :unscored [] :observed []
   :choices []})

(defn- observe [tr & obs] (reduce policy-f/trial-observe tr obs))

(def two-epochs
  (observe trial
           {:run-id "run-1" :ending-class :focused :action "T-1"}
           {:run-id "run-2" :ending-class :related :action "T-2"}))

(deftest f-is-summed-over-observed-epochs
  (let [f (policy-f/trial-free-energy two-epochs)
        hand-a (+ (- (Math/log 0.8)) (- (Math/log 0.6)))
        hand-b (+ (- (Math/log 0.05)) (- (Math/log 0.3)))]
    (println "hand sum p-a = -ln 0.8 - ln 0.6 =" hand-a
             "; computed" (get-in f [:by-policy "p-a"]))
    (println "hand sum p-b = -ln 0.05 - ln 0.3 =" hand-b
             "; computed" (get-in f [:by-policy "p-b"]))
    (is (= :computed (:status f)))
    (is (= [1 2] (:epochs f)))
    (is (close? hand-a (get-in f [:by-policy "p-a"])))
    (is (close? hand-b (get-in f [:by-policy "p-b"])))
    (testing "each epoch term is scored against q[k-1]"
      (is (close? (- (Math/log 0.8)) (get-in two-epochs [:observed 0 :F "p-a"])))
      (is (close? (- (Math/log 0.6)) (get-in two-epochs [:observed 1 :F "p-a"])))
      (is (close? (- (Math/log 0.3)) (get-in two-epochs [:observed 1 :F "p-b"]))))
    (is (= 3 (:epoch two-epochs)))
    (is (task-trial/valid-trial? two-epochs))))

(deftest epochs-without-an-observation-add-no-term
  (testing "no observed epoch: no summed F number, never 0"
    (let [f (policy-f/trial-free-energy trial)]
      (is (= {:status :no-observed-epoch :f-source :trial-epoch-1-common} f))
      (is (not (contains? f :by-policy)))))
  (testing "an enacted stop advances the epoch and adds no term"
    (let [tr (observe trial {:action :stop})]
      (is (= 2 (:epoch tr)))
      (is (= {:epoch 1 :action :stop :term :none :reason :empty-action-no-ending}
             (first (:observed tr))))
      (is (= :no-observed-epoch (:status (policy-f/trial-free-energy tr))))
      (is (task-trial/valid-trial? tr))))
  (testing "not-yet-evaluated is not an observation: typed, recorded, no term"
    (let [tr (observe trial {:run-id "run-1" :ending-class :ending/not-yet-evaluated :action "T-1"})]
      (is (= {:epoch 1 :action "T-1" :run-id "run-1" :ending-class :ending/not-yet-evaluated
              :term :none :reason :not-an-observation}
             (first (:observed tr))))
      (is (not (contains? (first (:observed tr)) :F)))
      (is (= :no-observed-epoch (:status (policy-f/trial-free-energy tr))))))
  (testing "a stop between observations leaves the sum to the observed epochs"
    (let [tr (observe trial
                      {:run-id "run-1" :ending-class :focused :action "T-1"}
                      {:action :stop})
          f (policy-f/trial-free-energy tr)]
      (is (= [1] (:epochs f)))
      (is (close? (- (Math/log 0.8)) (get-in f [:by-policy "p-a"]))))))

(deftest a-policy-whose-past-action-differed-stays-and-its-f-grows
  ;; p-b's first action is T-9; T-1 was enacted. p-b is still scored.
  (let [one (observe trial {:run-id "run-1" :ending-class :focused :action "T-1"})
        f1 (get-in (policy-f/trial-free-energy one) [:by-policy "p-b"])
        f2 (get-in (policy-f/trial-free-energy two-epochs) [:by-policy "p-b"])]
    (is (= ["p-a" "p-b" :stopping] (mapv :id (:policies two-epochs))))
    (is (= "T-1" (get-in two-epochs [:observed 0 :action])))
    (is (close? (- (Math/log 0.05)) f1))
    (is (> f2 f1))))

(deftest zero-probability-is-infinite-and-stays-infinite
  (let [f (policy-f/trial-free-energy two-epochs)]
    (is (= :infinite (get-in two-epochs [:observed 0 :F :stopping])))
    (is (= :infinite (get-in f [:by-policy :stopping])))
    (testing "an :infinite term followed by finite ones stays :infinite"
      (let [tr (observe trial
                        {:run-id "run-1" :ending-class :stop-the-line :action "T-1"}
                        {:run-id "run-2" :ending-class :related :action "T-2"})
            g (policy-f/trial-free-energy tr)]
        (is (= :infinite (get-in g [:by-policy "p-a"])))
        (is (= :infinite (get-in g [:by-policy "p-b"])))
        (is (close? 0.0 (get-in tr [:observed 0 :F :stopping])))
        (is (= :infinite (get-in g [:by-policy :stopping])))))))

(deftest a-complete-trial-refuses-a-further-epoch
  (let [full (observe two-epochs {:action :stop})]
    (is (= 4 (:epoch full)))
    (is (task-trial/valid-trial? full))
    (is (= :trial-complete
           (:kind (try (policy-f/trial-observe full {:action :stop}) nil
                       (catch clojure.lang.ExceptionInfo e (ex-data e))))))))

(deftest the-validator-checks-observed-entries
  (let [kind #(:kind (task-trial/trial-refusal %))]
    (is (= :trial-epoch-invalid (kind (assoc two-epochs :epoch 2))) "epoch must be observed + 1")
    (is (= :trial-observed-entry-invalid
           (kind (update-in two-epochs [:observed 1 :F] dissoc "p-b"))))
    (is (nil? (kind (assoc-in two-epochs [:observed 1 :F "p-a"] 0.0))) "0.0 is a valid F")
    (is (= :trial-observed-entry-invalid
           (kind (assoc-in two-epochs [:observed 1 :F "p-a"] -1.0))))
    (is (= :trial-observed-entry-invalid
           (kind (assoc-in two-epochs [:observed 1 :F "p-a"] nil))))
    (is (= :trial-observed-entry-invalid
           (kind (assoc-in two-epochs [:observed 1 :epoch] 5))))))

(def consume-selection
  (assoc pf-test/two-candidate-selection :selection {:selected {:target "T-1"}}))

(defn- consume [s run-id ending-class]
  (let [pending {:run-id run-id :selection consume-selection}]
    (state/consume-observation
     {:makeup/sha256 pf-test/makeup-sha} (assoc s :pending pending) pending {:observed :fixture}
     {:status :ready :run-id run-id :record-pin "pin" :ending-class ending-class})))

(def base-state
  {:schema state/state-schema :makeup/sha256 pf-test/makeup-sha :click-count 3})

(deftest consumption-appends-the-epoch-term-when-a-trial-is-open
  (let [{:keys [status receipt] :as r} (consume (assoc base-state :outer/trial trial) "run-1" :focused)
        tr (get-in r [:state :outer/trial])]
    (is (= :applied status))
    (is (= 2 (:epoch tr)))
    (is (= (assoc (first (:observed tr)) :trial-id "run-1") (:trial-epoch receipt))
        "the receipt's epoch copy is the trial's entry plus :trial-id (E-kimi-task-585)")
    (is (= {:epoch 1 :action "T-1" :run-id "run-1" :ending-class :focused}
           (dissoc (first (:observed tr)) :F)))
    (is (close? (- (Math/log 0.8)) (get-in tr [:observed 0 :F "p-a"])))
    (testing "the single-click F receipt is still written"
      (is (= :computed (get-in receipt [:policy-free-energy :status]))))
    (testing "a second consumption scores against q[1]"
      (let [tr2 (get-in (consume (:state r) "run-2" :related) [:state :outer/trial])]
        (is (= 3 (:epoch tr2)))
        (is (close? (- (Math/log 0.6)) (get-in tr2 [:observed 1 :F "p-a"]))))))
  (testing "no trial open: the state carries no trial and the receipt no epoch"
    (let [r (consume base-state "run-1" :focused)]
      (is (not (contains? (:state r) :outer/trial)))
      (is (not (contains? (:receipt r) :trial-epoch)))))
  (testing "a complete trial refuses the consumption, typed"
    (let [full (observe two-epochs {:action :stop})]
      (is (= :trial-complete
             (:kind (try (consume (assoc base-state :outer/trial full) "run-4" :focused) nil
                         (catch clojure.lang.ExceptionInfo e (ex-data e)))))))))

(deftest the-receipt-trial-epoch-carries-the-trial-id
  ;; E-kimi-task-585: the receipt's :trial-epoch copy carries the open
  ;; trial's :trial-id (the receipt is the trial grouping's source for
  ;; task-learned-model), and it round-trips through write-state!/read-state.
  (let [dir (state-test/temp-dir)
        makeup (state/load-makeup (state-test/write-edn! (io/file dir "makeup.edn")
                                                         state-test/valid-makeup))
        path (io/file dir "state.edn")
        pending {:run-id "run-2"
                 :selection (assoc consume-selection
                                   :makeup/sha256 (:makeup/sha256 makeup))}
        s (assoc (state/init-state makeup) :outer/trial trial :pending pending)
        {:keys [status receipt] :as r}
        (state/consume-observation makeup s pending {:observed :fixture}
                                   {:status :ready :run-id "run-2" :record-pin "pin"
                                    :ending-class :focused})]
    (is (= :applied status))
    (testing "the receipt copy carries the trial's id; the trial's own entry does not"
      (is (= "run-1" (get-in receipt [:trial-epoch :trial-id])))
      (is (not (contains? (first (get-in r [:state :outer/trial :observed])) :trial-id)))
      (is (= (assoc (first (get-in r [:state :outer/trial :observed])) :trial-id "run-1")
             (:trial-epoch receipt))))
    (testing "write-state!/read-state accept it"
      (state/write-state! path (:state r))
      (let [back (state/read-state makeup path)]
        (is (= "run-1" (get-in back [:outer/consumptions "run-2" :trial-epoch :trial-id])))
        (is (= (assoc (:state r) :source :durable) back))))))

(deftest the-observed-trial-round-trips-through-the-outer-state  (let [dir (state-test/temp-dir)
        makeup (state/load-makeup (state-test/write-edn! (io/file dir "makeup.edn")
                                                         state-test/valid-makeup))
        path (io/file dir "state.edn")
        tr (observe two-epochs {:action :stop})
        s (assoc (state/init-state makeup) :outer/trial tr)]
    (state/write-state! path s)
    (let [back (state/read-state makeup path)]
      (is (= tr (:outer/trial back)))
      (is (= (policy-f/trial-free-energy tr) (policy-f/trial-free-energy (:outer/trial back)))))
    (testing "a malformed observed entry refuses on write"
      (is (= :invalid-state
             (:kind (try (state/write-state! path (update-in s [:outer/trial :observed 0 :F] dissoc "p-a")) nil
                         (catch clojure.lang.ExceptionInfo e (ex-data e)))))))))
