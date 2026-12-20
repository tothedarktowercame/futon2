(ns futon2.aif.outer-selection-wiring-test
  (:require [futon2.aif.outer-menu-fixture :as menu-fixture]
            [clojure.edn :as edn]
            [babashka.http-client :as http]
            [futon2.aif.area-focus :as area-focus]
            [futon2.aif.operator-focus :as operator-focus]
            [futon2.aif.mission-registry :as registry]
            [futon2.aif.placement-adapter :as placement]
            [futon2.aif.serving-envelope :as serving-envelope]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [wm-run-facts :as run-facts]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.load-identity :as load-identity]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.outer-observation :as outer-observation]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.outer-select-test :as fixtures]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.effective-run-history :as effective-run-history]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.aif.outer-state :as outer-state]
            [futon2.aif.refusal-legality :as refusal-legality]
            [futon2.test-support.runner-fixture :as runner-fixture]))

(use-fixtures :once hermetic/with-hermetic-stores
              runner-fixture/with-hermetic-traces)

(defonce ^:private giraffe-loader
  (doto (clojure.lang.DynamicClassLoader.
         (.getContextClassLoader (Thread/currentThread)))
    (.addURL (.toURL (.toURI (io/file "/home/joe/code/futon3c/src"))))))

(defn actual-var [symbol]
  (with-bindings {clojure.lang.Compiler/LOADER giraffe-loader}
    (requiring-resolve symbol)))

(defn temp-dir []
  (.toFile (java.nio.file.Files/createTempDirectory
            "outer-selection-wiring-test"
            (make-array java.nio.file.attribute.FileAttribute 0))))

(def fixture-missions
  {:missions (mapv (fn [id]
                     {:id id :path (str "/fixture/" id ".md") :status-class :open
                      :source {:path (str "/fixture/" id ".md") :sha256 "fixture-sha"}})
                   ["M-selected" "M-unknown"])})

(defn with-selection-inputs [f]
  (let [root (temp-dir)
        corpus {:rows {"M-selected" {:target "M-selected" :area "WM"}
                       "M-unknown" {:target "M-unknown" :area "WM"}}
                :sha256 (identity/sha256 "fixture task areas")}
        live-calls (atom [])
        forbidden (fn [& _]
                    (swap! live-calls conj :http-request)
                    (throw (AssertionError. "Live I/O forbidden in wiring tests")))]
    (with-redefs [operator-focus/dispatch-reader!
                  (fn [& _]
                    (swap! live-calls conj :dispatch-reader)
                    (throw (AssertionError. "dispatch-reader! forbidden in wiring tests")))
                  http/request forbidden
                  runner/*wm-status-reporting?* false
                  runner/ensure-dispatch-seat! (fn [_] nil)
                  registry/load-missions (fn [& _] fixture-missions)
                  registry/load-excursions (fn [& _] {:excursions []})
                  registry/load-tickets (fn [& _] {:tickets []})
                  area-focus/load-corpus (fn [& _] corpus)
                  placement/default-paths {:tsv (str (io/file root "placements.tsv"))
                                           :classes (str (io/file root "classes.tsv"))}]
      (f)
      ;; Also detect a caller swallowing the guard's exception.
      (is (empty? @live-calls) (str "Unexpected live calls: " @live-calls)))))

(use-fixtures :each menu-fixture/with-fixture-constructor with-selection-inputs)

(defn fixture-focus-options [opts]
  (let [root (temp-dir)
        as-of (or (:decision-as-of opts) "2026-10-28T12:00:00Z")]
    (operator-focus/write-manifest!
     root {:as-of as-of :result {:status :present :ranked [{:area "WM"}]}})
    (merge {:decision-as-of as-of :operator-focus/manifest-dir (str root)} opts)))

(defn fixture-run! []
  (let [root (temp-dir)
        pass {:as-of "2026-10-28"
              :counts {:open 2 :ready 1 :ready-ignoring-externals 1}
              :order [{:id :M-selected :status :ready
                       :reason :order/ready-by-unblocks
                       :unblocks 2 :cone 3 :source-order 0}
                      {:id :M-unknown :status :undetermined
                       :reason :order/not-ready-by-source-order
                       :unblocks 0 :cone 1 :source-order 1}]
              :readiness {:M-selected {:status :ready}
                          :M-unknown {:status :undetermined}}
              :cones {:M-selected [:a :b :c] :M-unknown [:x]}
              :unblocks {:M-selected [:a :b] :M-unknown []}
              :cycles [] :anomalies []}
        write-run! (actual-var 'futon3c.giraffe.run/write-run!)
        result (write-run! {:root (.getPath root) :run-id "fixture-missions-run"
                            :git-sha "fixture"
                            :adapter-result {:input {:as-of "2026-10-28"
                                                     :items [] :edges []}
                                             :rejected []}
                            :pass-output (update pass :order
                                                 #(mapv (fn [row]
                                                          (assoc row :dependency-reading
                                                                 {:record-pin {:sha256 (identity/sha256 (pr-str row))}}))
                                                        %))})]
    (io/file (:dir result))))

(def makeup
  {:makeup/sha256 (apply str (repeat 64 "a"))
   :default-reach 1/2
   :cascades [{:id :ready :patterns ["test"] :steps [:ready-gate]}
              {:id :undetermined :patterns ["test"]
               :steps [{:status-gate :undetermined}]}]
   :enactment-modes {:ready :implementation :undetermined :implementation}
   :c-kit {:focused 55/100 :related 35/100 :unrelated 5/100
           :stop-the-line 5/100 :not-yet-evaluated 0}
   :kappa 100
   :state-kit {:ready {:doable 3 :blocked 1}
               :not-ready {:doable 1 :blocked 3}
               :undetermined {:doable 1 :blocked 1}}
   :gain-kit {:none 1 :one 2 :several 3}
   :eta-e 1 :omega-e 1 :e-seed 1})

(defn call-ordinary [opts redefs]
  (binding [outer-observation/*resolve-var* actual-var]
    (with-redefs-fn
      (merge {#'runtime/find-giraffe-run (fn [_] (fixture-run!))
              #'outer-state/load-makeup (fn [_] makeup)
              #'outer-state/read-state (fn [m _] (outer-state/init-state m))
              #'outer-state/write-state! (fn [& _] {:status :written})}
             redefs)
      (fn [] (#'runtime/run-ordinary-opportunity! (fixture-focus-options opts))))))

(deftest missing-task-selects-and-enters-existing-path
  (let [received (atom nil)
        result (call-ordinary
                {:decision-as-of "2026-10-28T12:00:00Z"}
                {#'runtime/run-ordinary-opportunity-with-task!
                 (fn [opts] (reset! received opts) {:ran true})})]
    ;; Ordinary selection now always retains its decision. Check that additional
    ;; result field as well as the unchanged runner payload.
    (is (= {:ran true :selection-record (:selection-record result)} result))
    (let [pin (:selection-record result)
          text (slurp (:path pin))
          record (edn/read-string text)]
      (is (= (:sha256 pin) (identity/sha256 text)))
      (is (= :chosen (get-in record [:selection-outcome :status]))))
    (is (= {:id "M-selected"} (:task @received)))
    (is (= :ready (get-in @received [:outer/selection :cascade-id])))
    (is (= :implementation (get-in @received [:outer/selection :enactment :mode])))
    (is (vector? (get-in @received [:outer/selection :cascade-scores])))
    (is (= "fixture-missions-run"
           (get-in @received [:outer/selection :giraffe/run-id])))
    (is (nil? (get-in @received [:outer/selection :selection :candidates])))
    ;; PC-R2' b0-1: want execution checks these against its own run and clock
    (is (= (:run-id @received) (get-in @received [:outer/selection :run-id])))
    (is (string? (:run-id @received)))
    (is (inst? (java.time.Instant/parse (get-in @received [:outer/selection :completed-at]))))
    ;; PC-R2' b0-2: the registry file the selected target was admitted from
    (is (string? (get-in @received [:outer/selection :selected-source :path])))
    (is (string? (get-in @received [:outer/selection :selected-source :sha256])))))

(deftest retained-selection-carries-the-decision-instant
  ;; item 7 step (2b-ii), commit 1: the retained selection carries the same
  ;; string the focus read and the observation were given; it is retained in
  ;; the selection record and is not covered by the enactment pin
  (let [as-of "2026-10-28T12:34:56Z"
        received (atom nil)
        focus-as-of (atom ::unset)
        observation-as-of (atom ::unset)
        acquire area-focus/acquire-focus!
        observe outer-observation/outer-observation
        result (call-ordinary
                {:decision-as-of as-of}
                {#'area-focus/acquire-focus!
                 (fn [o] (reset! focus-as-of (:decision-as-of o)) (acquire o))
                 #'outer-observation/outer-observation
                 (fn [o] (reset! observation-as-of (:decision-as-of o)) (observe o))
                 #'runtime/run-ordinary-opportunity-with-task!
                 (fn [opts] (reset! received opts) {:ran true})})
        retained (:outer/selection @received)
        record (edn/read-string (slurp (get-in result [:selection-record :path])))]
    (is (= as-of @focus-as-of))
    (is (= as-of @observation-as-of))
    (is (= as-of (:decision-as-of retained)))
    (is (= as-of (get-in record [:outer/selection :decision-as-of]))
        "the selection record retains the instant")
    (is (= (outer-select/enactment-selection-sha retained)
           (outer-select/enactment-selection-sha (dissoc retained :decision-as-of)))
        "the enactment pin does not digest the instant")))

(deftest find-out-selection-retains-discovery-mode-at-runner-seam
  (let [received (atom nil)
        discovery (assoc makeup
                         :cascades [{:id :find-out-before-building
                                     :patterns ["test"] :steps [:ready-gate]}
                                    {:id :discovery-companion
                                     :patterns ["test"]
                                     :steps [{:status-gate :undetermined}]}]
                         :enactment-modes {:find-out-before-building :discovery
                                           :discovery-companion :discovery})]
    (call-ordinary
     {:decision-as-of "2026-10-28T12:00:00Z"}
     {#'outer-state/load-makeup (fn [_] discovery)
      #'runtime/run-ordinary-opportunity-with-task!
      (fn [opts] (reset! received opts) {:ran true})})
    (is (= {:mode :discovery
            :outer-cascade-id :find-out-before-building}
           (select-keys (get-in @received [:outer/selection :enactment])
                        [:mode :outer-cascade-id])))
    (is (= :off (:wm/discovery-enactment @received)))
    (is (= "M-selected"
           (get-in @received [:outer/selection :selection :selected :target])))))

(deftest supplied-task-bypasses-selection
  (let [received (atom nil)
        opts {:task {:id "M-caller"}}
        result (with-redefs-fn
                 {#'outer-select/select (fn [& _] (throw (ex-info "must not select" {})))
                  #'runtime/run-ordinary-opportunity-with-task!
                  (fn [x] (reset! received x) {:ran true})}
                 (fn [] (#'runtime/run-ordinary-opportunity! opts)))]
    (is (= {:ran true} (dissoc result :selection-record)))
    (is (= opts (select-keys @received (keys opts))))))

(deftest no-verified-run-is-typed-absent
  (let [called? (atom false)
        result (with-redefs-fn
                 {#'runtime/find-giraffe-run (constantly nil)
                  #'runtime/run-ordinary-opportunity-with-task!
                  (fn [_] (reset! called? true))}
                 (fn [] (#'runtime/run-ordinary-opportunity! {})))]
    (is (= {:absent :no-verified-giraffe-run} (dissoc result :selection-record)))
    (is (false? @called?))))

(deftest empty-chosen-cascade-retains-typed-abstention
  (let [called? (atom false)
        gates-out (assoc makeup :cascades
                         [{:id :none :patterns ["test"]
                           :steps [{:gate-status :not-ready}]}])
        result (call-ordinary
                {:decision-as-of "2026-10-28T12:00:00Z"}
                {#'outer-state/load-makeup (fn [_] gates-out)
                 #'outer-observation/outer-observation
                 (fn [_] {:field [{:target "M-selected" :reach 1/2 :reach-source :default-reach}]
                          :facts {"M-selected" {:status :ready :cone 1 :unblocks 1}}
                          :focus "WM" :relation (fn [_ _] :associated)})
                 #'runtime/run-ordinary-opportunity-with-task!
                 (fn [_] (reset! called? true))})]
    (is (= :no-task-selected (:absent result)))
    (is (= {:status :abstained :case :all-policies-predict-stopping}
           (get-in result [:outer/selection :outcome])))
    (is (= :debugger-error (get-in result [:refusal/disposition :disposition])))
    ;; The case names the real cause (was :work-exhausted for every no-task
    ;; outcome); the evidence kind stays :work-exhausted.
    (is (= :all-policies-predict-stopping (get-in result [:refusal/disposition :case])))
    (is (= :work-exhausted (get-in result [:refusal/disposition :evidence :kind])))
    (is (= :debugger-error
           (get-in result [:outer/selection :refusal/disposition :disposition])))
    (is (= :debugger-error
           (get-in (edn/read-string (slurp (get-in result [:selection-record :path])))
                   [:outer/selection :refusal/disposition :disposition])))
    (is (= [:none] (get-in result [:outer/selection :stopping-equivalent 0 :members])))
    (is (false? @called?))))

(deftest no-target-disposition-is-checked-against-the-retained-admitted-field
  (let [empty-field (#'runtime/work-exhausted-refusal {:outer-field/admitted []})
        live-field (#'runtime/work-exhausted-refusal
                    {:outer-field/admitted ["M-still-selectable"]})
        missing-field (#'runtime/work-exhausted-refusal {})
        ;; bad case: the runtime copies (:outer-score/admitted selection), so
        ;; a scorer that produced no admitted list retains the key with nil.
        ;; nil is "carrier absent", never an empty field.
        nil-field (#'runtime/work-exhausted-refusal {:outer-field/admitted nil})]
    (is (= :loop-stop (:disposition empty-field)))
    (is (= :empty-field (:case empty-field)) "no recorded outcome: the runtime's default cause")
    (is (= [] (get-in empty-field [:evidence :scoredField])))
    (is (= :debugger-error (:disposition live-field)))
    (is (= ["M-still-selectable"]
           (get-in live-field [:evidence :scoredField])))
    (is (= :debugger-error (:disposition missing-field)))
    (is (nil? (get-in missing-field [:evidence :scoredField])))
    (is (= :debugger-error (:disposition nil-field)))))

;; Runtime no-task cases after eq. 11 (R14 piece 0 lets select return no
;; task as :eq11-tie or :eq11-stopping). mathlib4 RefusalLegality.lean:
;; noTaskRefusal, tie_is_debuggerError, stoppingWins_loopStop_iff,
;; stoppingWins_with_work_is_debuggerError.

(defn- no-task-call
  "Drive select's real no-task outcome for MAKEUP-CASCADES and OBSERVATION
  through run-ordinary-opportunity!."
  [extra-makeup observation]
  (let [called? (atom false)
        result (call-ordinary
                {:decision-as-of "2026-10-28T12:00:00Z"}
                {#'outer-state/load-makeup (fn [_] (merge makeup extra-makeup))
                 #'outer-observation/outer-observation (fn [_] observation)
                 #'runtime/run-ordinary-opportunity-with-task!
                 (fn [_] (reset! called? true) {})})]
    [result @called?]))

(def ^:private tie-observation
  ;; Symmetric facts and patterns on two targets (outer-select-test
  ;; distinct-predictions-at-equal-g-abstain): equal G, equal eq. 11 mass.
  {:field [{:target "M-selected" :reach 1/2 :reach-source :default-reach}
           {:target "M-unknown" :reach 1/2 :reach-source :default-reach}]
   :facts {"M-selected" {:status :ready :unblocks 0 :cone 0}
           "M-unknown" {:status :ready :unblocks 0 :cone 0}}
   :focus "WM" :relation (fn [_ _] :focus)})

(deftest eq11-tie-on-a-populated-field-is-a-debugger-error-not-work-exhausted
  (let [[result called?]
        (no-task-call {:cascades [{:id :a :patterns ["test"]
                                   :steps [{:gate #(= "M-selected" (:target %))}]}
                                  {:id :b :patterns ["test"]
                                   :steps [{:gate #(= "M-unknown" (:target %))}]}]
                       :enactment-modes {:a :implementation :b :implementation}}
                      tie-observation)
        disposition (:refusal/disposition result)]
    (is (= :no-task-selected (:absent result)))
    (is (= :eq11-tie (get-in result [:outer/selection :outcome :case])))
    (is (= :tie (get-in result [:outer/selection :policy-posterior :action :abstain])))
    (is (seq (get-in result [:outer/selection :outer-field/admitted])) "populated field")
    (is (= :debugger-error (:disposition disposition)))
    (is (= :eq11-tie (:case disposition)))
    (is (not= :work-exhausted (:case disposition)))
    (is (not= :work-exhausted (get-in disposition [:evidence :kind])))
    (is (= #{"M-selected" "M-unknown"} (set (get-in disposition [:evidence :tasks]))))
    (is (= :eq11-tie
           (get-in (edn/read-string {:default tagged-literal}
                                    (slurp (get-in result [:selection-record :path])))
                   [:outer/selection :refusal/disposition :case])))
    (is (false? called?))))

(deftest eq11-stopping-on-a-populated-field-is-a-debugger-error
  ;; Under the scorer's fixed C (stop-the-line tied lowest with :unrelated,
  ;; cascade-shape-g/terminal-class-preference) and a one-hot A, no task's G
  ;; exceeds stopping's, so no fixture menu puts eq. 11's mass on stopping.
  ;; The seam: the real policy-posterior-choice, handed a stopping G far
  ;; below the task's; select's own :eq11-stopping branch and the runtime
  ;; then run unchanged.
  (let [real-choice outer-select/policy-posterior-choice
        [result called?]
        (with-redefs [outer-select/policy-posterior-choice
                      (fn [entries _abstention-g enactable makeup learned-e]
                        (real-choice entries -10.0 enactable makeup learned-e))]
          (no-task-call {:cascades [{:id :a :patterns ["test"]
                                     :steps [{:gate #(= "M-selected" (:target %))}]}]
                         :enactment-modes {:a :implementation}}
                        (assoc tie-observation
                               :field [{:target "M-selected" :reach 1/2 :reach-source :default-reach}]
                               :facts {"M-selected" {:status :ready :unblocks 0 :cone 0}})))
        disposition (:refusal/disposition result)]
    (is (= :no-task-selected (:absent result)))
    (is (= :eq11-stopping (get-in result [:outer/selection :outcome :case])))
    (is (= :stop (get-in result [:outer/selection :policy-posterior :action :task])))
    (is (seq (get-in result [:outer/selection :outer-field/admitted])) "populated field")
    (is (= :debugger-error (:disposition disposition)))
    (is (= :eq11-stopping (:case disposition)))
    (is (= :work-exhausted (get-in disposition [:evidence :kind])))
    (is (false? called?))))

(deftest no-task-disposition-by-cause
  (let [tie {:status :abstained :case :eq11-tie :tasks ["T-a" "T-b"] :mass 1/2}
        stop {:status :abstained :case :eq11-stopping :mass 0.9}
        sel (fn [field action] (cond-> {:outer-field/admitted field}
                                 action (assoc :policy-posterior {:action action})))]
     ;; a tie is a debugger error on ANY field, the empty one included, and
     ;; never goes through loop-stop legality
     (let [called (atom 0)
           r (with-redefs [refusal-legality/loop-stop-legal?
                           (fn [_] (swap! called inc) true)]
               (#'runtime/work-exhausted-refusal (sel [] {:abstain :tie :tasks ["T-a" "T-b"]}) tie))]
       (is (= :debugger-error (:disposition r)))
       (is (= :eq11-tie (:case r)))
       (is (zero? @called) "loop-stop-legal? is not consulted for a tie"))
     (let [r (#'runtime/work-exhausted-refusal (sel ["T-a"] {:abstain :tie}) tie)]
       (is (= [:debugger-error :eq11-tie] [(:disposition r) (:case r)])))
     ;; stopping wins: work exhausted, legal stop iff the field is empty
     (let [r (#'runtime/work-exhausted-refusal (sel [] {:task :stop}) stop)]
       (is (= [:loop-stop :eq11-stopping :work-exhausted]
              [(:disposition r) (:case r) (get-in r [:evidence :kind])])))
     (let [r (#'runtime/work-exhausted-refusal (sel ["T-a"] {:task :stop}) stop)]
       (is (= [:debugger-error :eq11-stopping] [(:disposition r) (:case r)])))
     (let [r (#'runtime/work-exhausted-refusal (sel nil {:task :stop}) stop)]
       (is (= :debugger-error (:disposition r)) "absent field carrier"))
     ;; the recorded eq. 11 action must agree with the outcome case
     (let [r (#'runtime/work-exhausted-refusal (sel [] {:task "T-a"}) stop)]
       (is (= [:debugger-error :no-task-cause-conflict] [(:disposition r) (:case r)])))
     (let [r (#'runtime/work-exhausted-refusal (sel [] {:task :stop}) tie)]
       (is (= [:debugger-error :no-task-cause-conflict] [(:disposition r) (:case r)])))
     ;; an eq. 11 case with no recorded action is a conflict, never a legal stop
     (let [r (#'runtime/work-exhausted-refusal (sel [] nil) stop)]
       (is (= [:debugger-error :no-task-cause-conflict] [(:disposition r) (:case r)])))
     (let [r (#'runtime/work-exhausted-refusal (sel [] nil) tie)]
       (is (= [:debugger-error :no-task-cause-conflict] [(:disposition r) (:case r)])))
     ;; a cause this runtime does not know is not work exhausted
     (let [r (#'runtime/work-exhausted-refusal (sel [] nil) {:status :abstained :case :something-new})]
       (is (= [:debugger-error :no-task-cause-unknown] [(:disposition r) (:case r)])))
     (let [r (#'runtime/work-exhausted-refusal (sel [] nil)
                                               {:status :abstained :case :all-policies-predict-stopping})]
       (is (= [:loop-stop :all-policies-predict-stopping] [(:disposition r) (:case r)])))))

(defn- supervisor-predicate
  "Run the supervisor's own bb predicate (read from
  scripts/wm_click_repair_loop.py, not a copy) on PATH."
  [constant path]
  (let [form (:out (shell/sh "python3" "-c"
                             (str "import sys; sys.path.insert(0, 'scripts'); "
                                  "import wm_click_repair_loop as m; "
                                  "sys.stdout.write(m." constant ")")))]
    (assert (seq form) (str constant " not readable from the supervisor"))
    (shell/sh "bb" "-e" form path)))

(deftest legal-terminal-exclusions-make-work-exhaustion-reachable
  ;; RefusalLegality.legal_terminals_bounded: once every member of the scored
  ;; field has a recorded legal-terminal exclusion, selection reaches L1.
  (let [sha "fixture-sha"
        digest (identity/digest {:mission-source-sha256 sha})
        rows (mapv (fn [target]
                     {:c1-exclusion
                      {:status :row
                       :row {:schema :wm/c1-exclusion-v1
                             :target target
                             :evidence-digest digest
                             :run-id (str "satisfied-" target)}}})
                   ["M-ready" "M-unknown"])
        result (call-ordinary
                {:decision-as-of "2026-10-28T12:00:00Z"}
                {#'outer-observation/outer-observation
                 (fn [_]
                   (assoc fixtures/base-observation
                          :mission-source-sha256-by-target
                          {"M-ready" sha "M-unknown" sha}
                          :giraffe/run-id "fixture-missions-run"))
                 #'effective-run-history/index-rows (fn [_] rows)
                 #'runtime/run-ordinary-opportunity-with-task!
                 (fn [_] (throw (AssertionError. "empty field must not run a task")))})
        retained (:outer/selection result)
        record-path (get-in result [:selection-record :path])
        record (edn/read-string (slurp record-path))
        supervisor-check (supervisor-predicate "_WORK_EXHAUSTED_EDN" record-path)
        supervisor-claim (supervisor-predicate "_CLAIMS_WORK_EXHAUSTED_EDN" record-path)]
    (is (= :no-task-selected (:absent result)))
    (is (= [] (:outer-field/admitted retained)))
    (is (= #{"M-ready" "M-unknown"}
           (set (map :target (:outer-field/excluded retained)))))
    (is (every? #(= :c1-already-satisfied (:reason %))
                (:outer-field/excluded retained)))
    (is (= :loop-stop (get-in result [:refusal/disposition :disposition])))
    (is (= {:status :abstained :case :empty-field}
           (:selection-outcome record)))
    (is (= :loop-stop
           (get-in record [:outer/selection :refusal/disposition :disposition])))
    (is (= 0 (:exit supervisor-check)))
    (is (= "true\n" (:out supervisor-check)))
    (is (= "true\n" (:out supervisor-claim)))))

(deftest exhausted-registry-empty-field-reaches-work-exhaustion
  ;; H-wm-ladder-lucy-handoff-2026-11-13 package 2 (click 5): every member of
  ;; the pinned scope is DONE or gated on the operator, so the registry
  ;; enumerates nothing and selection refuses :outer-score/no-admitted-tasks
  ;; with no exclusion rows at all. That arrival must reach the typed
  ;; :work-exhausted loop stop, not a debugger fault the repair seat is asked
  ;; to make go away.
  (let [result (call-ordinary
                {:decision-as-of "2026-10-28T12:00:00Z"}
                {#'outer-observation/outer-observation
                 (fn [_]
                   (assoc fixtures/base-observation
                          :field [] :facts {}
                          :outer-field/excluded []
                          :mission-source-sha256-by-target {}
                          :registry/non-open
                          [{:id "T-08" :status-class :operator-gated}
                           {:id "T-09" :status-class :complete}
                           {:id "T-10" :status-class :complete}]
                          :giraffe/run-id "fixture-missions-run"))
                 #'effective-run-history/index-rows (fn [_] [])
                 #'runtime/run-ordinary-opportunity-with-task!
                 (fn [_] (throw (AssertionError. "empty field must not run a task")))})
        retained (:outer/selection result)]
    (is (= :no-task-selected (:absent result)))
    (is (= [] (:outer-field/admitted retained)))
    ;; The case names the cause (the empty field); the evidence kind is
    ;; still :work-exhausted, the kind loop-stop-legal? checks.
    (is (= :empty-field (get-in result [:refusal/disposition :case])))
    (is (= :work-exhausted (get-in result [:refusal/disposition :evidence :kind])))
    (is (= :loop-stop (get-in result [:refusal/disposition :disposition])))))

(deftest c3-legal-terminal-exclusion-makes-work-exhaustion-reachable
  ;; RefusalLegality.legal_terminal_excludes / legal_terminals_bounded: a
  ;; current C3 exclusion removes the last scored target and reaches L1.
  (let [sha "fixture-sha"
        digest (identity/digest {:mission-source-sha256 sha})
        rows (mapv (fn [target]
                     {:c3-exclusion
                      {:status :row
                       :row {:schema :wm/c3-exclusion-v1
                             :target target
                             :evidence-digest digest
                             :rule :H1
                             :declined-action-digest (str "action-" target)
                             :run-id (str "harm-" target)}}})
                   ["M-ready" "M-unknown"])
        result (call-ordinary
                {:decision-as-of "2026-10-28T12:00:00Z"}
                {#'outer-observation/outer-observation
                 (fn [_]
                   (assoc fixtures/base-observation
                          :mission-source-sha256-by-target
                          {"M-ready" sha "M-unknown" sha}
                          :giraffe/run-id "fixture-missions-run"))
                 #'effective-run-history/index-rows (fn [_] rows)
                 #'runtime/run-ordinary-opportunity-with-task!
                 (fn [_] (throw (AssertionError. "empty field must not run a task")))})
        retained (:outer/selection result)]
    (is (= :no-task-selected (:absent result)))
    (is (= [] (:outer-field/admitted retained)))
    (is (= #{{:target "M-ready" :reason :c3-harm-declined}
             {:target "M-unknown" :reason :c3-harm-declined}}
           (set (map #(select-keys % [:target :reason])
                     (:outer-field/excluded retained)))))
    (is (= :loop-stop (get-in result [:refusal/disposition :disposition])))))

(deftest legal-empty-field-does-not-hold-an-attached-debugger
  (let [awaited (atom 0)
        sha "fixture-sha"
        digest (identity/digest {:mission-source-sha256 sha})
        rows (mapv (fn [target]
                     {:c1-exclusion {:status :row
                                     :row {:target target :evidence-digest digest
                                           :run-id (str "satisfied-" target)}}})
                   ["M-ready" "M-unknown"])
        result (call-ordinary
                {:decision-as-of "2026-10-28T12:00:00Z"}
                {#'outer-observation/outer-observation
                 (fn [_]
                   (assoc fixtures/base-observation
                          :mission-source-sha256-by-target {"M-ready" sha "M-unknown" sha}
                          :giraffe/run-id "fixture-missions-run"))
                 #'effective-run-history/index-rows (fn [_] rows)
                 #'debugger/attached? (constantly true)
                 #'debugger/await-restart! (fn [& _] (swap! awaited inc) {:action :abort})})]
    (is (zero? @awaited))
    (is (= :loop-stop (get-in result [:refusal/disposition :disposition])))))

(deftest defect-exclusion-does-not-become-work-exhaustion
  (let [sha "fixture-sha"
        row {:c1-exclusion
             {:status :row
              :row {:schema :wm/c1-exclusion-v1
                    :target "M-ready"
                    :evidence-digest (identity/digest {:mission-source-sha256 sha})
                    :run-id "satisfied-ready"}}}
        result (call-ordinary
                {:decision-as-of "2026-10-28T12:00:00Z"}
                {#'outer-observation/outer-observation
                 (fn [_]
                   (assoc fixtures/base-observation
                          :relation (fn [_ _] :unknown)
                          :mission-source-sha256-by-target {"M-ready" sha}
                          :giraffe/run-id "fixture-missions-run"))
                 #'effective-run-history/index-rows (fn [_] [row])})]
    (is (= :outer-selection-refused (:absent result)) (pr-str result))
    (is (= :outer-score/no-admitted-tasks (:reason result)) (pr-str result))
    (is (not= :loop-stop (get-in result [:refusal/disposition :disposition])))))

(defn- record-files [dir]
  (filter #(and (.isFile %)
                (.startsWith (.getName %) "tick-run-record-")
                (not (.endsWith (.getName %) ".learning.edn")))
          (file-seq dir)))

(deftest runner-persists-only-supplied-outer-selection
  (let [root (temp-dir)
        record-dir (io/file root "records")
        selection {:cascade-id :ready
                   :cascade-scores [{:cascade-id :ready :g 17/10}]
                   :tie? false
                   :tied-cascades [:ready]
                   :giraffe/run-id "fixture-run"
                   :giraffe/manifest-sha256 (apply str (repeat 64 "b"))
                   :makeup/sha256 (apply str (repeat 64 "a"))
                   :prediction {:ending-class {:grounded-change 3/4}
                                :gain {:several 2/3}}}
        factorized-preference {:schema :wm/factorized-preference-v1
                               :terminal-distribution
                               {:completion {:completed 9/10 :stopped 1/10}
                                :relevance {:related 1/2 :unrelated 1/4
                                            :focused 1/8 :stop-the-line 1/16
                                            :not-observed 1/16}}
                               :authorization {:id "AUTH-test"}}
        base-opts (merge (hermetic/runner-repair-options)
                         {:run-record-dir (.getPath record-dir)
                          :factorized-preference factorized-preference
                          :serving-envelope-fn (constantly serving-envelope/absent-receipt)
                          :scan-render-fn (fn [& _] nil)
                          :meta-injury-root (.getPath (io/file root "injuries"))
                          :meta-injury-ledger-path (.getPath (io/file root "injuries/ledger.edn"))})]
    (is (empty? (record-files record-dir)))
    ;; The persistence witness runs from an isolated worktree. Compare the
    ;; actually loaded runtime to that checkout, not unrelated canonical bytes.
    ;; The source checker still hashes and compares the files; it is not stubbed.
    (with-redefs [load-identity/required-sources
                  (assoc load-identity/required-sources 'futon2.aif.full-loop-runtime
                         (.getCanonicalPath (io/file "src/futon2/aif/full_loop_runtime.clj"))
                         'futon2.aif.full-loop-runner
                         (.getCanonicalPath (io/file "src/futon2/aif/full_loop_runner.clj")))
                  runner/run-opportunity-core!
                  (fn [_]
                    {:attempt-id "outer-selection-persistence"
                     :outcome :grounded-change
                     :wm/route [{:node :R20 :via "fixture"
                                 :at "2026-10-28T00:00:00Z"}]})]
      (let [with-selection (runner/run-opportunity!
                            (assoc base-opts
                                   :run-id "outer-selection-present"
                                   :click-id "outer-selection-present"
                                   :outer/selection selection))
            present-record (edn/read-string (slurp (:run-record with-selection)))
            without-selection (runner/run-opportunity!
                               (assoc base-opts
                                      :run-id "outer-selection-absent"
                                      :click-id "outer-selection-absent"))
            absent-record (edn/read-string (slurp (:run-record without-selection)))]
        (is (= selection (:outer/selection present-record)))
        (is (= factorized-preference (:factorized-preference present-record)))
        (is (not (contains? present-record :outer-task-selection)))
        (is (not (contains? absent-record :outer-task-selection)))
        (let [project (fn [r] (get-in (run-facts/selection-facts-for-record r "fresh-record" {} {})
                                     [:facts "pathAbsenceCount"]))
              with-old-stub (assoc present-record :outer-task-selection
                                   {:status :absent :reason :receipt-not-retained})]
          (is (= (inc (project present-record)) (project with-old-stub))))
        (is (not (contains? absent-record :outer/selection)))
        (is (= 2 (count (record-files record-dir))))))))

(deftest modern-outer-selection-is-not-a-malformed-legacy-receipt
  (let [modern {:id "outer-selection/abc"
                :chosen-class :policy-1
                :selection {:selected {:target "M-modern"}}
                :enactment {:mode :implementation
                            :outer-cascade-id :cascade-1
                            :selection-sha "abc"}}]
    (is (nil? (runner/outer-task-selection-record
               modern {:action {:target "M-modern"}})))))

(deftest reading-refusal-forbids-without-changing-the-field
  ;; First two ready rows extracted unchanged from pass
  ;; 20261101T044121.422Z-730407c5 (original SHA256
  ;; a9ad27a8cb6fd0c808413ce639019b117aed746fbcb6b2945560cfc71423ff91).
  ;; Keep these retained facts in the test classpath, independent of live storage.
  (let [text (slurp (io/resource "futon2/fixtures/outer-selection-ready-rows.edn"))
        _ (is (= "7cd3197af9549f7b7dbe10ec397590511a54605aa7edfdaa58d936f247a91d49"
                 (identity/sha256 text)))
        rows (edn/read-string text)
        targets (mapv (comp name :id) rows)
        facts (into {} (map (fn [row] [(name (:id row))
                                       (assoc row :pin (get-in row [:dependency-reading :record-pin :sha256]))]) rows))
        field (mapv #(hash-map :target % :reach 3/4) targets)
        observation {:field field :facts facts :focus (first targets)
                     :source-by-target
                     (into {} (map (fn [target]
                                     [target {:path (str "/fixture/" target ".md")
                                              :sha256 (str "sha-" target)}])
                                   targets))
                     :relation (fn [_ t] (if (= t (first targets)) :focus :associated))
                     :field-facts {:enumerated targets :admitted facts :excluded []}}
        ;; Each cascade enacts only-what-can-start-now (the rows are ready); under
        ;; G over cascades a cascade with no pattern is the empty policy and
        ;; cannot reach its pick's class (Joe, 2026-11-13).
        makeup (merge fixtures/e-rates
                      {:cascades (mapv (fn [t] {:id t :patterns ["only-what-can-start-now"]
                                         :steps [{:gate #(= t (:target %))}]}) targets)})
        selection (outer-select/select makeup fixtures/base-state observation)
        carrier (atom {:task {:id (first targets)} :outer/selection selection})
        persisted (atom [])
        port (runtime/reading-reselection-port makeup fixtures/base-state observation selection carrier
                                               #(swap! persisted conj %))
        refusal {:target (first targets) :kind :repeat-choice-after-refusal :digest "retained-input"}
        result (port refusal)
        retained (:selection result)]
    (is (= (second targets) (:target result)))
    (is (= (:field-facts selection) (:field-facts retained)))
    (is (= (set targets) (set (map :pick (:cascades retained)))))
    (is (= {:target (first targets) :reason :repeat-choice-after-refusal
            :pin (identity/digest refusal) :receipt refusal} (first (:forbidden retained))))
    (is (= [retained] @persisted))
    (is (= (second targets) (get-in @carrier [:task :id])))
    (is (= (get-in observation [:source-by-target (second targets)])
           (:selected-source retained)))
    (is (nil? (port refusal)))
    (is (= 1 (count @persisted)))))

(deftest exhausted-forbidden-menu-retains-refusal-without-pending-write
  (let [observation fixtures/base-observation
        makeup (merge fixtures/e-rates
                      {:cascades [(first (:cascades fixtures/base-makeup))]})
        selection (outer-select/select makeup fixtures/base-state observation)
        carrier (atom {:task {:id "M-ready"} :outer/selection selection})
        writes (atom 0)
        port (runtime/reading-reselection-port makeup fixtures/base-state observation selection carrier
                                               (fn [_] (swap! writes inc)))
        error (try (port {:target "M-ready" :kind :repeat-choice-after-refusal})
                   (catch clojure.lang.ExceptionInfo e (ex-data e)))]
    (is (= :no-admissible-pick (:kind error)))
    (is (= :no-admissible-pick (get-in @carrier [:outer/selection :reason])))
    (is (= (:cascades selection) (get-in @carrier [:outer/selection :cascades])))
    (is (nil? (:task @carrier)))
    (is (zero? @writes))))

(deftest scoring-refusal-retains-the-computed-learning-status
  (doseq [status [:none :applied :deferred]]
    (let [dir (temp-dir)
          learning {:status status :reason :fixture :receipt {:run-id "previous"}
                    :state (outer-state/init-state makeup)}
          result (call-ordinary
                  {:run-record-dir (str dir)
                   :world-task-sets-fn (fn [_] {:missions [] :excursions [] :tickets []})}
                  {#'outer-observation/outer-observation (fn [_] {:field [] :facts {} :focus "WM"})
                   #'runtime/resolve-pending-learning (fn [& _] learning)
                   #'outer-select/select (fn [& _]
                                          (throw (ex-info "fixture scoring refusal"
                                                   {:kind :pick-not-below-abstention
                                                    :selection-evidence {:classes []}})))})
          retained (edn/read-string (slurp (get-in result [:selection-record :path])))]
      (is (= :refused (get-in retained [:selection-outcome :status])))
      (is (= (dissoc learning :state) (get-in retained [:outer/selection :outer/learning]))))))

(deftest the-registry-throw-ends-in-the-outer-selection
  ;; item 16: where the eighth flight's throw lands today. The registry load
  ;; (mission_registry.clj, load-missions-from-substrate) runs inside
  ;; outer-observation, before the runner; its bare :kind names the absence.
  (let [result (call-ordinary
                {:decision-as-of "2026-10-28T12:00:00Z"}
                {#'outer-observation/outer-observation
                 (fn [_]
                   (throw (ex-info "substrate-2 mission registry unreachable"
                                   {:kind :substrate-unreachable}
                                   (java.net.ConnectException. "Connection refused"))))
                 #'runtime/run-ordinary-opportunity-with-task!
                 (fn [_] (throw (ex-info "the runner must not run" {})))})]
    (is (= :outer-selection-refused (:absent result)) (pr-str result))
    (is (= :substrate-unreachable (:reason result)))
    (is (= {} (:details result)) "outer-selection-refusal reads only the ex-data")))

(deftest plain-outer-selection-exception-retains-incident-evidence
  (let [result (#'runtime/outer-selection-refusal
                (IllegalStateException. "selection implementation broke"))]
    (is (= :outer-selection-failed (:reason result)))
    (is (= :outer-selection-refused (:outcome result)))
    (is (= {:exception/class "java.lang.IllegalStateException"
            :exception/message "selection implementation broke"}
           (:details result)))))
