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
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.outer-observation :as outer-observation]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.outer-select-test :as ost]
            [futon2.aif.outer-state :as outer-state]
            [futon2.aif.outer-state-wiring-test :as wiring]
            [futon2.aif.placement-adapter :as placement-adapter]
            [futon2.aif.previous-run :as previous-run]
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
     {#'runtime/find-giraffe-run (constantly giraffe-dir)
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

(defn- read-state [e] (outer-state/read-state makeup (:state-file e)))

(defn- ready [ending-class]
  (fn [run-id] {:status :ready :run-id run-id :ending-class ending-class
                :record-pin (str "pin-" run-id)}))

(defn- close? [a b] (and (number? a) (number? b) (< (Math/abs (- (double a) (double b))) 1e-12)))

;;; --- 1. two clicks end to end -------------------------------------------------

(deftest two-clicks-end-to-end
  (let [e (env)
        obs (chain-obs)
        sel (fixture-selection obs)
        r1 (click! e {:obs obs :select-fn (constantly sel)})
        st1 (read-state e)
        tr1 (:outer/trial st1)
        run-1 (get-in st1 [:pending :run-id])]
    (println "piece 5g click 1:" {:ran (:ran r1) :trial-id (:trial-id tr1) :epoch (:epoch tr1)
                                  :actions (into {} (map (juxt :id :actions)) (:policies tr1))
                                  :scoring-inputs (into {} (keep #(when (:scoring-inputs %) [(:id %) (:scoring-inputs %)]))
                                                        (:policies tr1))})
    (is (= 1 (:epoch tr1)))
    (is (every? :scoring-inputs (remove #(= policy-f/stopping-id (:id %)) (:policies tr1))))
    (let [r2 (click! e {:obs obs :ending (ready :related)})
          st2 (read-state e)
          tr2 (:outer/trial st2)
          pending (:pending st2)
          psel (:selection pending)
          choice (:trial-choice psel)
          tr-at-2 (assoc (policy-f/trial-observe tr1 {:run-id run-1 :ending-class :related
                                                      :action (get-in sel [:selection :selected :target])})
                         :choices (:choices tr1))
          g (#'runtime/trial-g-at-t makeup tr-at-2)
          f (:by-policy (policy-f/trial-free-energy tr-at-2))]
      (println "piece 5g click 2:" {:ran (:ran r2) :task (:task r2) :epoch (:epoch choice) :action (:action choice)
                                    :masses (:masses choice)
                                    :terms (into {} (map (fn [[id t]] [id (select-keys t [:G :F :pi :epoch-action])]))
                                                 (:terms choice))})
      (is (= :applied (get-in psel [:outer/learning :status])) "click 1's ending was consumed")
      (testing "the choice is made at epoch 2 from G at t and the trial's F"
        (is (= 2 (:epoch choice)))
        (is (= :chosen (:status choice)))
        (doseq [[id tm] (:terms choice)]
          (is (close? (get-in g [:g-at-t id]) (:G tm)) (str "G at t for " id))
          (is (= (let [x (get f id)] (if (= :infinite x) :infinite (double x))) (:F tm)) (str "F for " id)))
        (testing "each policy's rebuilt context reproduces its pinned click-1 prediction at epoch 1"
          (doseq [p (:policies tr1)]
            (is (= (first (:q p)) (get-in g [:by-policy (:id p) :epochs 0 :q])) (str (:id p))))))
      (testing "one write: the trial holds click 2's choice, :pending the click-t selection"
        (is (= 2 (:epoch tr2)))
        (is (= [1 2] (mapv :epoch (:choices tr2))))
        (is (= (:action choice) (get-in tr2 [:choices 1 :action])))
        (is (= (:ran r2) (:run-id pending)))
        (is (= (:action choice) (get-in psel [:selection :selected :target])))
        (is (= (get-in r2 [:task :id]) (:action choice)))
        (is (= (:makeup/sha256 makeup) (:makeup/sha256 psel)))
        (is (string? (get-in psel [:choice-input-digest :sha256]))))
      (testing "the click-2 record passes the runner's pin checks"
        (let [pin (outer-select/validate-enactment-pin! psel)
              advanced (outer-state/next-state makeup st2 psel nil {:ending-class :related})]
          (println "piece 5g click-2 pin:" (pr-str pin) "next-state click-count"
                   (:click-count st2) "->" (:click-count advanced))
          (is (= (:enactment psel) pin))
          (is (= (inc (:click-count st2)) (:click-count advanced)))))
      (testing "click 3 consumes the click-t pending through consume-observation and chooses at epoch 3"
        (let [r3 (click! e {:obs obs :ending (ready :related)})
              st3 (read-state e)
              tr3 (:outer/trial st3)
              receipt (get-in st3 [:outer/consumptions (:run-id pending)])]
          (println "piece 5g click 3:" (pr-str (select-keys r3 [:absent :reason :epoch :action]))
                   "trial epoch" (:epoch tr3) "receipt trial-epoch" (pr-str (:trial-epoch receipt)))
          (is (= {:epoch 2 :trial-id (:trial-id tr1)} (select-keys (:trial-epoch receipt) [:epoch :trial-id])))
          (is (= (:action choice) (get-in receipt [:trial-epoch :action])))
          (is (= [1 2 3] (mapv :epoch (:choices tr3))))
          (is (= :trial-empty-action (:absent r3)) "every policy's third action is :stop")
          (is (= :all-epochs-observed (task-trial/complete-reason tr3)) "stop at epoch T: epoch T+1, checked first"))))))

;;; --- 2. stop at click 2, close at click 3 -----------------------------------------

(deftest stop-at-click-2-advances-with-no-run-and-the-next-click-closes
  (let [e (env)
        obs (chain-obs)
        sel (fixture-selection obs)
        _ (click! e {:obs obs :select-fn (constantly sel)})
        run-1 (get-in (read-state e) [:pending :run-id])
        ran (atom 0)
        ;; T-10 (the chain's second pick) has left the field: only :stop is enactable
        obs-2 (chain-obs ["T-08"])
        r2 (click! e {:obs obs-2 :ending (ready :related) :runner (fn [_] (swap! ran inc) {:ran true})})
        st2 (read-state e)
        tr2 (:outer/trial st2)]
    (println "piece 5g stop:" (pr-str (select-keys r2 [:absent :reason :details :trial-id :epoch :action]))
             "trial epoch" (:epoch tr2) "observed" (pr-str (peek (:observed tr2)))
             "complete" (task-trial/complete-reason tr2) "runner calls" @ran)
    (is (= :trial-empty-action (:absent r2)))
    (is (string? (:run/id r2)) "the nonacting click retains its run identity")
    (is (= :closed (get-in r2 [:nonacting-trial-checkpoint :status])))
    (is (= :nonacting-trial-has-no-ordinary-run-record
           (:run-record-absence r2)))
    (let [events (:events (previous-run/read-stream (.getPath (:records e))))
          this-run (filter #(= (:run/id r2) (:run/id %)) events)]
      (is (= [:started :closed] (mapv :event this-run))
          "the no-work observation still has one durable start/close pair"))
    (is (= 0 @ran) "no run")
    (is (not (contains? st2 :pending)) "no pending: nothing was enacted")
    (is (= 3 (:epoch tr2)))
    (is (= {:epoch 2 :action :stop :term :none :reason :empty-action-no-ending} (peek (:observed tr2))))
    (is (= :stop (get-in tr2 [:choices 1 :action])))
    (is (= :stop-chosen (task-trial/complete-reason tr2)))
    (let [sel-3 (fixture-selection (chain-obs ["T-08" "T-10"]))
          r3 (click! e {:obs obs :select-fn (constantly sel-3)})
          st3 (read-state e)
          closed (get-in st3 [:outer/closed-trials (:trial-id tr2)])]
      (println "piece 5g close after stop:" (pr-str (select-keys closed [:trial-id :reason :epoch :receipt-run-ids]))
               "new trial" (get-in st3 [:outer/trial :trial-id]) "epoch" (get-in st3 [:outer/trial :epoch]))
      (is (= :stop-chosen (:reason closed)))
      (is (= [run-1] (:receipt-run-ids closed)))
      (is (= (:ran r3) (get-in st3 [:outer/trial :trial-id]) (get-in st3 [:pending :run-id])))
      (is (= 1 (get-in st3 [:outer/trial :epoch]))))))

;;; --- 3. a deferred ending holds ---------------------------------------------------

(deftest a-deferred-ending-holds-and-writes-nothing
  (let [e (env)
        obs (chain-obs)
        _ (click! e {:obs obs :select-fn (constantly (fixture-selection obs))})
        before (slurp (:state-file e))
        ran (atom 0)
        r (click! e {:obs obs :ending (fn [run-id] {:status :deferred :reason :run-in-flight :run-id run-id})
                     :runner (fn [_] (swap! ran inc) {:ran true})})]
    (println "piece 5g deferred:" (pr-str (select-keys r [:absent :epoch :outer/learning])) "runner calls" @ran)
    (is (= :trial-awaiting-ending (:absent r)))
    (is (= 1 (:epoch r)))
    (is (= 0 @ran))
    (is (= before (slurp (:state-file e))) "state file byte-identical")))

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

(deftest equal-pi-on-different-t-th-actions-is-a-debugger-error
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
    (println "piece 5g tie (different actions):" (pr-str (select-keys r [:absent :epoch :refusal/disposition]))
             "pi" (into {} (map (fn [[id t]] [id (:pi t)])) (get-in r [:outer/selection :trial-choice :terms])))
    (is (= :trial-choice-tie (:absent r)))
    (is (= :debugger-error (get-in r [:refusal/disposition :disposition])))
    (is (= #{"T-2" "T-3"} (set (get-in r [:refusal/disposition :evidence :tasks]))))
    (is (= 0 @ran))
    (is (= before (slurp (:state-file e))))))

(deftest equal-pi-on-the-same-t-th-action-is-not-a-tie
  (let [e (env)
        tr (hand-trial [{:id "A" :actions ["T-1" "T-2" :stop] :q q-point :picks ["T-1" "T-2"]
                         :relation-classes [:associated :associated]}
                        {:id "B" :actions ["T-1" "T-2" :stop] :q q-point :picks ["T-1" "T-2"]
                         :relation-classes [:associated :associated]}
                        {:id "C" :actions ["T-1" "T-3" :stop] :q q-point :picks ["T-1" "T-3"]
                         :relation-classes [:associated :associated]}]
                       [["run-1" :related "T-1"]])
        _ (with-trial e tr)
        r (click! e {:obs (hand-obs ["T-1" "T-2" "T-3"])})
        st (read-state e)
        psel (get-in st [:pending :selection])
        terms (get-in psel [:trial-choice :terms])]
    (println "piece 5g same action, equal pi:" {:pi (into {} (map (fn [[id t]] [id (:pi t)])) terms)
                                                :masses (get-in psel [:trial-choice :masses])
                                                :action (get-in psel [:trial-choice :action])
                                                :trial (select-keys (:trial psel) [:policy :tied-policies :representative-rule])})
    (is (= (get-in terms ["A" :pi]) (get-in terms ["B" :pi])) "A and B have equal pi")
    (is (= (get-in terms ["A" :pi]) (get-in terms ["C" :pi])) "and so does C, on another action")
    (is (= "T-2" (get-in r [:task :id])) "a choice is made: T-2 holds twice C's mass")
    (is (= :chosen (get-in psel [:trial-choice :status])))
    (is (= "A" (get-in psel [:trial :policy])))
    (is (= ["A" "B"] (get-in psel [:trial :tied-policies])))))

;;; --- G at t is scored from the conditioned belief ----------------------------------

(deftest g-at-t-is-scored-from-the-conditioned-belief
  ;; 5c's fixture through the runtime: :back picks T-1 again at epoch 3; T-1
  ;; is linked with :below 1/2, so D is a two-point mixture and the epoch-1
  ;; ending decides which half survives. :related keeps the half that emits
  ;; :related at epoch 3 (-ln 7/23 under the terminal C since E-kimi-task-592,
  ;; was -ln .35 under 55/35/5/5); from D it would be -ln 4/23 (was -ln .20).
  (let [e (env)
        tr (hand-trial [{:id "back" :actions ["T-1" "T-2" "T-1"]
                         :q [{:related 1/2 :unrelated 1/2} {:focused 1} {:related 1/2 :unrelated 1/2}]
                         :picks ["T-1" "T-2" "T-1"] :relation-classes [:associated :focus :associated]
                         :r1 {"T-1" {:status :linked :below 1/2}}}]
                       [["run-1" :related "T-1"] ["run-2" :focused "T-2"]])
        _ (with-trial e tr)
        _ (click! e {:obs (hand-obs ["T-1"])})
        st (read-state e)
        g (get-in st [:outer/trial :choices 2 :G-at-t "back"])]
    ;; Q9 build 3: the seeds' joint mass for :related is 6/61 (was 7/23);
    ;; from D the related/unrelated mixture is 5/61 (was 4/23).
    (println "piece 5g G at t=3 for :back:" g "(conditioned -ln 6/61 =" (- (Math/log 6/61)) ", from D -ln 5/61 ="
             (- (Math/log 5/61)) ")")
    (is (= 3 (get-in st [:outer/trial :choices 2 :epoch])))
    (is (close? (- (Math/log 6/61)) g))))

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
        (println "piece 5g open trial at click-1 write:" (pr-str (select-keys r [:absent :reason])))
        (is (= :trial-open-at-click-1-write (:reason r)))
        (is (= before (slurp (:state-file e))))))))
