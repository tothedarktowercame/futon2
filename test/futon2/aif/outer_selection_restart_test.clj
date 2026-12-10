(ns futon2.aif.outer-selection-restart-test
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.area-focus :as area-focus]
            [futon2.aif.effective-run-history :as effective-run-history]
            [futon2.aif.focus-receipt :as focus-receipt]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.outer-observation :as outer-observation]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.outer-state :as outer-state]
            [futon2.aif.placement-adapter :as placement-adapter]
            [futon2.aif.previous-run :as previous-run]
            [futon2.aif.trial-click-t-test :as tct]
            [futon2.aif.wm.debugger :as debugger]))

(def ^:private !runs
  "This test's run futures. Each runs inside with-redefs-fn, whose redefs are
  global var roots; a run left stopped in the debugger keeps them installed
  (detach! releases no stopped thread), and they then clobber the next
  namespace's own redefs in the same JVM (trial-outcome-test failed 12
  assertions and 2 errors after this one when a run stayed stopped)."
  (atom []))

(defn- run-future [thunk]
  (let [running (future (thunk))]
    (swap! !runs conj running)
    running))

(defn- release-runs!
  "Abort every run this namespace started that is still stopped, and wait
  until each run future has finished (and so restored its redefs)."
  []
  (let [ours (fn [] (filter #(some-> (:run-id %) (.startsWith "outer-selection-"))
                            (debugger/stopped)))]
    (loop [n 200]
      (doseq [stop (ours)] (debugger/continue! (:run-id stop) :abort))
      (when (and (pos? n) (not-every? realized? @!runs))
        (Thread/sleep 10)
        (recur (dec n))))
    (is (every? realized? @!runs) "every run future finished before the next test")
    (is (empty? (ours)) "no run of this namespace is left stopped")
    (reset! !runs [])))

(use-fixtures
  :each
  menu-fixture/with-fixture-constructor
  (fn [f]
    (debugger/detach!)
    (try (f) (finally (release-runs!) (debugger/detach!)))))

(defn- enactable-selection
  "A selection the R14 trial can open: trial-click-t-test's
  fixture-selection (outer-select/select on chain-makeup, enactment pinned),
  as trial-outcome-test's enactable builds it. A bare
  {:selection {:selected ...}} map carries no :policy-posterior, so
  task-trial/open-trial refuses :trial-policy-posterior-absent before the
  path these tests name is reached."
  []
  (@#'tct/fixture-selection (@#'tct/chain-obs)))

(defn- wait-for-stop [run-id running]
  (loop [remaining 400]
    (if-let [stop (first (filter #(= run-id (:run-id %)) (debugger/stopped)))]
      stop
      (cond
        (realized? running) nil
        (pos? remaining) (do (Thread/sleep 5) (recur (dec remaining)))
        :else nil))))

(defn- opts [run-id]
  {:run-id run-id
   :selection-record/evidence (atom {})
   :selection-record/census (delay {})
   :selection-record/decided (atom nil)
   :selection-record/state (atom nil)})

(defn- with-outer-selection-fixture
  ([select-fn f]
   (with-outer-selection-fixture select-fn (fn [& _]) f))
  ([select-fn write-state-fn f]
   (with-redefs-fn
    {#'runtime/find-giraffe-run (constantly (java.io.File. "."))
     #'outer-state/load-makeup (constantly {})
     ;; No focus manifest under the test data root, so the real call would
     ;; dispatch a reader; nil is the runtime's typed focus absence.
     #'area-focus/acquire-focus! (constantly nil)
     #'outer-state/read-state (constantly {})
     #'outer-state/write-state! write-state-fn
     #'focus-receipt/read-inputs (constantly {})
     #'outer-observation/outer-observation
     (constantly {:relation (fn [& _] :fixture-relation)})
     #'focus-receipt/relation-context (constantly {})
     #'placement-adapter/load-placements (constantly {})
     #'placement-adapter/annotate (fn [observation _] observation)
     #'runtime/resolve-pending-learning
     (fn [_ _ state _ _] {:status :none :state state})
     #'effective-run-history/index-rows (constantly nil)
     #'previous-run/selection-predecessor (constantly nil)
     #'outer-select/select select-fn
     #'runtime/retain-selection! (fn [_ section outcome]
                                  {:section section :outcome outcome})
     #'runtime/run-ordinary-opportunity-with-task!
     (constantly {:selection-result :success})}
    f)))

(deftest attached-refusal-retry-reruns-outer-selection
  (debugger/attach!)
  (let [run-id "outer-selection-retry"
        calls (atom 0)
        writes (atom 0)
        selection (enactable-selection)
        running
        (run-future
         (fn []
          (with-outer-selection-fixture
            (fn [& _]
              (if (= 1 (swap! calls inc))
                (throw (ex-info "selection broke" {:kind :test/outer-selection}))
                selection))
            (fn [& _] (swap! writes inc))
            #(#'runtime/run-ordinary-opportunity-impl! (opts run-id)))))
        stop (wait-for-stop run-id running)]
    (is (= :outer-selection (:phase stop)))
    (debugger/continue! run-id :retry)
    (let [result (deref running 2000 ::timeout)]
      (is (= 2 @calls))
      (is (= 1 @writes))
      (is (= {:selection-result :success} result))
      (is (not= :outer-selection-refused (:absent result))))))

(deftest attached-refusal-abort-preserves-the-ordinary-result
  (debugger/attach!)
  (let [run-id "outer-selection-abort"
        running
        (run-future
         (fn []
          (with-outer-selection-fixture
            (fn [& _]
              (throw (ex-info "selection broke"
                              {:kind :test/outer-selection :detail :bad-wire})))
            #(#'runtime/run-ordinary-opportunity-impl! (opts run-id)))))
        stop (wait-for-stop run-id running)]
    (is (= :outer-selection (:phase stop)))
    (debugger/continue! run-id :abort)
    (is (= {:absent :outer-selection-refused
            :reason :test/outer-selection
            :details {:detail :bad-wire}
            :outcome :outer-selection-refused}
           (deref running 2000 ::timeout)))))

(deftest detached-refusal-preserves-the-ordinary-result-without-a-stop
  (let [run-id "outer-selection-detached"
        result
        (with-outer-selection-fixture
          (fn [& _]
            (throw (ex-info "selection broke"
                            {:kind :test/outer-selection :detail :bad-wire})))
          #(#'runtime/run-ordinary-opportunity-impl! (opts run-id)))]
    (is (= {:absent :outer-selection-refused
            :reason :test/outer-selection
            :details {:detail :bad-wire}
            :outcome :outer-selection-refused}
           result))
    (is (empty? (debugger/stopped)))))

(deftest attached-work-failure-after-decision-does-not-stop-as-selection
  (debugger/attach!)
  (let [run-id "outer-selection-work-failure"
        work-calls (atom 0)
        run-opts (opts run-id)
        selection (enactable-selection)
        running
        (run-future
         (fn []
          (with-outer-selection-fixture
            (constantly selection)
            (fn []
              (with-redefs-fn
                {#'runtime/run-ordinary-opportunity-with-task!
                 (fn [_]
                   (swap! work-calls inc)
                   (throw (ex-info "work broke"
                                   {:kind :test/work-failure
                                    :detail :outside-phase})))}
                #(#'runtime/run-ordinary-opportunity-impl! run-opts))))))
        erroneous-stop (wait-for-stop run-id running)]
    (is (empty? (debugger/stopped)))
    (when erroneous-stop
      (debugger/continue! run-id :abort))
    (is (= {:absent :outer-selection-refused
            :reason :test/work-failure
            :details {:detail :outside-phase}
            :outcome :outer-selection-refused}
           (deref running 2000 ::timeout)))
    (is (= 1 @work-calls))))
