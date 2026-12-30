(ns futon2.aif.trial-click-t-test
  "R14 piece 5g (part 1): the runtime branch for click t >= 2 of an open
  trial (full-loop-runtime/trial-click!), taken before select. Hermetic:
  temp state file and run-record dir, select and the runner stubbed, the
  previous run's ending stubbed, no seat contact, no live placement or
  census read or write."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.area-focus :as area-focus]
            [futon2.aif.focus-receipt :as focus-receipt]
            [futon2.aif.wm.entry-field :as field]
            [futon2.aif.mission-registry :as registry]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.outer-observation :as outer-observation]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.outer-select-test :as ost]
            [futon2.aif.outer-state :as outer-state]
            [futon2.aif.outer-state-wiring-test :as wiring]
            [futon2.aif.placement-adapter :as placement-adapter]
            [futon2.aif.selection-world :as selection-world]
            [futon2.aif.task-policy-free-energy :as policy-f]
            [futon2.aif.task-trial :as task-trial]
            [futon2.aif.wm.aligned-carrier :as aligned-carrier]))

(use-fixtures :each menu-fixture/with-fixture-constructor)

(def makeup wiring/makeup)

;;; --- fixture selections (as trial-open-close-test builds them) -------------

;; Select reads learned A and E and deliberately supplies no default rates.
(def chain-makeup
  {:a-kappa 100 :a-seed 1 :eta-a 1 :omega-a 1
   :eta-e 1 :omega-e 9/10 :e-seed 1
   :cascades [{:id :start :patterns ["only-what-can-start-now"] :steps [:ready-gate]}
              {:id :discover :patterns ["find-out-before-building"]
               :steps [{:gate-status :undetermined}]}]})

(def giraffe {:giraffe/run-id "giraffe-1"
              :giraffe/manifest-sha256 (apply str (repeat 64 "c"))})

(defn- chain-obs
  ([] (chain-obs ["T-10" "T-08"]))
  ([field]
   (merge giraffe
          {:focus "M-focus"
           :relation (fn [_ _] :associated)
           :field (mapv (fn [t] {:target t :reach 1/2 :reach-source :default-reach}) field)
           :facts {"T-08" {:status :ready :unblocks 0 :cone 0 :rank 1}
                   "T-10" {:status :ready :unblocks 0 :cone 0 :rank 3}}})))

(defn- fixture-selection [obs]
  (let [sel (-> (outer-select/select chain-makeup ost/base-state obs)
                (update :cascades (fn [cs] (mapv #(assoc % :enactment-mode :implementation) cs))))]
    (assoc sel :enactment {:mode :implementation :outer-cascade-id (:cascade-id sel)
                           :selection-sha (outer-select/enactment-selection-sha sel)})))

;;; --- the runtime harness ----------------------------------------------------

(defn- env []
  (let [root (wiring/temp-dir)]
    {:state-file (io/file root "state.edn")
     :records (doto (io/file root "records") .mkdirs)
     :giraffe-dir (doto (io/file root "giraffe") .mkdirs)}))

(def select-never
  (fn [& _] (throw (ex-info "select must not run at click t" {:kind :select-called}))))

(defn- click!
  "One click through run-ordinary-opportunity!. OBS is the click's
  observation; ENDING (fn [run-id]) the previous run's ending (nil: no
  stub, the real reader runs against the temp record dir)."
  [{:keys [state-file records giraffe-dir]} {:keys [obs select-fn runner ending previous-obs redefs]}]
  (with-redefs-fn
    (merge
     {#'field/read-field! (constantly {:status :ok :entries [] :counts {:admitted 0}})
      #'registry/refresh-mission-substrate! (constantly {:status :established})
      #'runner/emit-phase! (constantly nil)
      #'runtime/find-giraffe-run (constantly giraffe-dir)
      #'outer-state/load-makeup (constantly makeup)
      #'outer-observation/outer-observation (constantly obs)
      #'focus-receipt/read-inputs (constantly {})
      #'focus-receipt/relation-context (constantly {})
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
      #'outer-select/select (or select-fn select-never)
      #'runtime/run-ordinary-opportunity-with-task! (or runner (fn [o] {:ran (:run-id o) :task (:task o)}))}
     (when ending
       {#'runtime/pending-run-ending (fn [_ run-id] (ending run-id))
        #'runtime/previous-giraffe-observation (fn [_ _ _] (or previous-obs obs))})
     redefs)
    (fn []
      (#'runtime/run-ordinary-opportunity!
       {:outer/state-path (.getPath state-file)
        :run-record-dir (.getPath records)}))))

(defn- assert-ingress-refusal [result]
  ;; DIR-1: refusal precedes opening, continuation, scoring and closing.
  (is (= :refused (:status result)))
  (is (= :no-entry-field-choice (:reason result)))
  (is (= :no-layer-1-chooser (get-in result [:details :detail])))
  (is (nil? (:outer/selection result))))

(defn- ready [ending-class]
  (fn [run-id] {:status :ready :run-id run-id :ending-class ending-class
                :record-pin (str "pin-" run-id)}))

(deftest repeated-attempts-do-not-open-a-trial
  (let [e (env)
        obs (chain-obs)
        sel (fixture-selection obs)]
    (doseq [opts [{:obs obs :select-fn (constantly sel)}
                  {:obs obs :ending (ready :related)}
                  {:obs obs :ending (ready :related)}]]
      (assert-ingress-refusal (click! e opts))
      (is (not (.exists (:state-file e)))))))

(deftest refusal-precedes-stop-and-close
  (let [e (env)
        obs (chain-obs)
        sel (fixture-selection obs)
        ran (atom 0)
        obs-2 (chain-obs ["T-08"])]
    (doseq [opts [{:obs obs :select-fn (constantly sel)}
                  {:obs obs-2 :ending (ready :related) :runner (fn [_] (swap! ran inc) {:ran true})}
                  {:obs obs :select-fn (constantly sel)}]]
      (assert-ingress-refusal (click! e opts))
      (is (not (.exists (:state-file e)))))
    (is (zero? @ran))))

;;; --- 3. a deferred ending holds ---------------------------------------------------

(deftest a-deferred-ending-holds-and-writes-nothing
  (let [e (env)
        obs (chain-obs)
        initial (click! e {:obs obs :select-fn (constantly (fixture-selection obs))})
        ran (atom 0)
        r (click! e {:obs obs :ending (fn [run-id] {:status :deferred :reason :run-in-flight :run-id run-id})
                     :runner (fn [_] (swap! ran inc) {:ran true})})]
    (assert-ingress-refusal initial)
    (assert-ingress-refusal r)
    (is (= 0 @ran))
    (is (not (.exists (:state-file e))))))

;;; --- hand-pinned trials --------------------------------------------------------------

(def ready-facts {"T-1" {:status :ready} "T-2" {:status :ready} "T-3" {:status :ready}})

(defn- row [cid]
  (let [r {:id cid :readme-cascade (str "readme " (name cid))
           :units [{:pattern "only-what-can-start-now" :sha256 "x" :index 0}]
           :edges [] :steps [:ready-gate] :enactment-mode :implementation}]
    (assoc r :digest (outer-state/replayed-cascade-digest r))))

(defn- hand-trial
  "A T-3 trial over POLICIES [{:id :actions :q :picks :relation-classes :r1}
  ...] plus stopping, with OBSERVED [[run-id ending-class] ...] consumed and
  one recorded choice per enacted epoch."
  [policies observed]
  (let [n (inc (count policies))
        ln-e (Math/log (/ 1.0 n))
        ps (conj (mapv (fn [{:keys [id actions q picks relation-classes r1]}]
                         (let [cid (keyword (str "c-" id))]
                           {:id id :actions actions :q q :G 1.0 :ln-E ln-e
                            :cascade-id cid :enactment-mode :implementation :row (row cid)
                            :scoring-entry {:id cid :patterns ["only-what-can-start-now"]
                                            :pick (first picks) :relation-class (first relation-classes)
                                            :picks picks :relation-classes relation-classes}
                            :scoring-inputs {:facts (select-keys ready-facts picks)
                                             :r1 (merge (zipmap picks (repeat {:status :unlinked})) r1)}}))
                       policies)
                 {:id :stopping :actions [:stop :stop :stop] :G 1.0 :ln-E ln-e
                  :q [{:stop-the-line 1} {:stop-the-line 1} {:stop-the-line 1}]})
        choice (fn [k a] {:epoch k :beta 0.9 :gamma (/ 1.0 0.9) :masses {a 0.9 :stop 0.1} :action a
                          :G-at-t (zipmap (map :id ps) (repeat 1.0))})
        tr {:schema task-trial/trial-schema
            :likelihood-contract task-trial/likelihood-contract
            :trial-id "trial-h" :T 3 :epoch 1
            :opened-by {:run-id "trial-h" :selection-id "s" :selection-sha "sha-h" :chosen-task "T-1"}
            :precision {:beta-prior 1.0 :beta 0.9 :gamma (/ 1.0 0.9)}
            :f-source :trial-epoch-1-common :e-source :uniform-start
            :policies ps :same-as-stopping [] :unscored [] :observed [] :choices []}]
    (reduce (fn [tr [k [run-id cls action]]]
              (-> tr
                  (update :choices conj (choice k action))
                  (policy-f/trial-observe {:run-id run-id :ending-class cls :action action})))
            tr
            (map-indexed (fn [i o] [(inc i) o]) observed))))

(defn- hand-obs [targets]
  (merge giraffe {:focus "M-focus" :relation (fn [_ _] :associated)
                  :field (mapv (fn [t] {:target t :reach 1/2 :reach-source :default-reach}) targets)
                  :facts ready-facts}))

(defn- with-trial [e tr]
  (outer-state/write-state! (.getPath (:state-file e)) (assoc (outer-state/init-state makeup) :outer/trial tr)))

(def q-point [{:related 1} {:related 1} {:stop-the-line 1}])

;;; --- 4. ties on the epoch-t action marginal ---------------------------------------

(deftest refusal-precedes-different-action-tie
  (let [e (env)
        tr (hand-trial [{:id "A" :actions ["T-1" "T-2" :stop] :q q-point :picks ["T-1" "T-2"]
                         :relation-classes [:associated :associated]}
                        {:id "B" :actions ["T-1" "T-3" :stop] :q q-point :picks ["T-1" "T-3"]
                         :relation-classes [:associated :associated]}]
                       [["run-1" :related "T-1"]])
        _ (with-trial e tr)
        before (slurp (:state-file e))
        ran (atom 0)
        r (click! e {:obs (hand-obs ["T-1" "T-2" "T-3"]) :runner (fn [_] (swap! ran inc) {:ran true})})]
    (assert-ingress-refusal r)
    (is (= 0 @ran))
    (is (= before (slurp (:state-file e))))))

(deftest refusal-precedes-same-action-tie
  (let [e (env)
        tr (hand-trial [{:id "A" :actions ["T-1" "T-2" :stop] :q q-point :picks ["T-1" "T-2"]
                         :relation-classes [:associated :associated]}
                        {:id "B" :actions ["T-1" "T-2" :stop] :q q-point :picks ["T-1" "T-2"]
                         :relation-classes [:associated :associated]}
                        {:id "C" :actions ["T-1" "T-3" :stop] :q q-point :picks ["T-1" "T-3"]
                         :relation-classes [:associated :associated]}]
                       [["run-1" :related "T-1"]])
        _ (with-trial e tr)
        before (slurp (:state-file e))
        r (click! e {:obs (hand-obs ["T-1" "T-2" "T-3"])})]
    (assert-ingress-refusal r)
    (is (= before (slurp (:state-file e))))))

(deftest refusal-precedes-conditioned-g
  (let [e (env)
        tr (hand-trial [{:id "back" :actions ["T-1" "T-2" "T-1"]
                         :q [{:related 1/2 :unrelated 1/2} {:focused 1} {:related 1/2 :unrelated 1/2}]
                         :picks ["T-1" "T-2" "T-1"] :relation-classes [:associated :focus :associated]
                         :r1 {"T-1" {:status :linked :below 1/2}}}]
                       [["run-1" :related "T-1"] ["run-2" :focused "T-2"]])
        _ (with-trial e tr)
        before (slurp (:state-file e))
        result (click! e {:obs (hand-obs ["T-1"])})]
    (assert-ingress-refusal result)
    (is (= before (slurp (:state-file e))))))

;;; --- 5. an open trial never reaches a click-1 write ---------------------------------

(deftest an-open-trial-at-a-click-1-write-throws
  (let [tr (hand-trial [{:id "A" :actions ["T-1" "T-2" :stop] :q q-point :picks ["T-1" "T-2"]
                         :relation-classes [:associated :associated]}]
                       [["run-1" :related "T-1"]])
        sel (fixture-selection (chain-obs))]
    (testing "the write itself"
      (is (= :trial-open-at-click-1-write
             (try (#'runtime/with-opened-trial {:outer/trial tr} sel "run-x") nil
                  (catch clojure.lang.ExceptionInfo x (:kind (ex-data x)))))))
    (testing "an open-trial click routed past the click-t branch"
      (let [e (env)
            _ (with-trial e tr)
            before (slurp (:state-file e))
            r (click! e {:obs (chain-obs) :select-fn (constantly sel)
                         :redefs {#'runtime/open-incomplete-trial (constantly nil)}})]
        (assert-ingress-refusal r)
        (is (= before (slurp (:state-file e))))))))
