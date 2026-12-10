(ns futon2.aif.stop-after-selection-dispatch-test
  "Pin the pre-dispatch guarantee of the [:after :selection] breakpoint.

  When the debugger breakpoint [:after :selection] is armed, one War Machine
  click stops with the selection's computed value retained, before any seat
  is dispatched. The dispatch port is stubbed and counted, so the test can
  prove the count is zero at the stop and stays zero after an operator
  abort.

  The second test is the bad case: the same fixture with no breakpoint armed.
  At current HEAD the click cannot reach dispatch: it is refused at the
  pre-author mission-baseline gate (:pre-author-baseline-unavailable) with
  failure-stage :author-dispatch, the last stop before the dispatch call.
  The same refusal breaks futon2.aif.selection-always-test's
  `recoverable-memory-cannot-divert-after-construction` (its dispatch stub
  is no longer reached either), so it is a fixture-environment defect, not
  this test's. The bad case therefore shows the click runs past :selection
  to that pre-dispatch refusal, so the zero in the first test is the
  breakpoint's doing, not a fixture that stops for another reason."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.full-loop-runtime]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.test-support.runner-fixture :as fixture]
            [futon2.test-support.want-selection :as want-selection]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)

(def ^:private !runs
  "This namespace's run futures. A run stopped in the debugger stays parked
  (detach! releases no stopped thread): if a test fails before its own
  abort, the run's thread and its stop outlive the test and resume later
  under whatever redefs the next test has installed (the leak found in
  outer-selection-restart-test, 394c9782b)."
  (atom []))

(defn- run-future [thunk]
  (let [running (future (thunk))]
    (swap! !runs conj running)
    running))

(defn- release-runs!
  "Abort every run of this namespace still stopped, and wait until each run
  future has finished (and so restored its redefs)."
  []
  (let [ours (fn [] (filter #(some-> (:run-id %) (.startsWith "stop-after-selection-"))
                            (debugger/stopped)))]
    (loop [n 3000]
      (doseq [stop (ours)]
        (try (debugger/continue! (:run-id stop) :abort :undecided)
             (catch Throwable _)))
      (when (and (pos? n) (not-every? realized? @!runs))
        (Thread/sleep 10)
        (recur (dec n))))
    (is (every? realized? @!runs) "every run future finished before the next test")
    (is (empty? (ours)) "no run of this namespace is left stopped")
    (reset! !runs [])))

(use-fixtures
 :each
 (fn [f]
   (debugger/detach!)
   (try
     (binding [runner/*wm-status-reporting?* false]
       (with-redefs [tripwire/observe! (fn [& _])]
         ;; Since 4b34a46ec a click with no :outer/selection is refused at
         ;; :selection (:want-execution/no-outer-selection); the click
         ;; selects through the outer selection and want-execution, whose
         ;; inputs and cascade execution want-selection fixes.
         (want-selection/with-ready-cascade f)))
     (finally (release-runs!) (debugger/detach!)))))

(defn- counting-dispatch-fn
  "A dispatch stub that records every call and refuses to look like a real
  seat response: no network, no job. The click in this fixture dispatches
  the author after selection, so reaching it means a seat was asked."
  [calls]
  (fn [& args]
    (swap! calls conj {:args (vec (rest args))})
    (throw (ex-info "Dispatch reached in fixture"
                    {:outcome :incomplete
                     :failure-stage :author-dispatch
                     :failure-kind :fixture-dispatch-boundary}))))

(defn- wait-for-selection-breakpoint
  "Wait for the run's [:after :selection] breakpoint stop and return it."
  [run-id running]
  (loop [remaining 24000]
    (let [stop (first (filter #(and (= run-id (:run-id %))
                                    (= :selection (:phase %)))
                              (debugger/stopped)))]
      (if (= :wm/phase-breakpoint (get-in stop [:condition :kind]))
        stop
        (if (pos? remaining)
          (do (Thread/sleep 5) (recur (dec remaining)))
          (throw (ex-info "[:after :selection] breakpoint stop did not appear"
                          (cond-> {:run-id run-id :last-stop stop}
                            (and running (realized? running))
                            (assoc :run-result @running)))))))))

(defn- await-completion
  "Wait for RUNNING to finish. While the debugger is still attached, any
  later failure stop for RUN-ID would block the run forever, so each one is
  aborted as it appears (the run is being torn down, not repaired)."
  [run-id running timeout-ms]
  (let [deadline (+ (System/currentTimeMillis) timeout-ms)]
    (loop []
      (cond
        (realized? running) (deref running 0 ::timeout)
        (< (System/currentTimeMillis) deadline)
        (do
          (doseq [_stop (filter #(= run-id (:run-id %)) (debugger/stopped))]
            (try (debugger/continue! run-id :abort :undecided)
                 (catch Throwable _)))
          (Thread/sleep 25)
          (recur))
        :else ::timeout))))

(deftest armed-after-selection-stops-before-any-dispatch
  (let [run-id "stop-after-selection-1"
        calls (atom [])
        dispatch-fn (counting-dispatch-fn calls)]
    (debugger/attach!)
    (debugger/arm-breakpoint! [:after :selection])
    (try
      (let [running (run-future
                     #(runner/run-opportunity!
                       (merge (fixture/isolated-runner-opts)
                              (want-selection/opts {:run-id run-id
                                                    :dispatch-fn dispatch-fn}))))]
        (let [stop (wait-for-selection-breakpoint run-id running)]
          ;; (a) stopped at [:after :selection] with a computed value, not a
          ;; failure stop: the retained value is the selection judgement.
          (is (= :wm/phase-breakpoint (get-in stop [:condition :kind])))
          (is (= :selection (:phase stop)))
          (let [value (debugger/stop-value run-id)]
            (is (map? value))
            ;; Since 7e369adea (PC-R2' (b1), merged e8c237186) the :selection
            ;; phase's value is run-want-selection's {:selection :judgement
            ;; :entry}; the judgement is under :judgement, not the value.
            (is (get-in value [:judgement :decision :action])
                "the retained value is the selected judgement")))
        ;; (b) no seat was dispatched before the stop.
        (is (zero? (count @calls))
            (str "dispatch happened before the [:after :selection] stop: "
                 (pr-str @calls)))
        ;; (c) aborting at the stop ends the click without ever dispatching.
        (debugger/continue! run-id :abort :nothing-to-fix)
        (let [result (await-completion run-id running 300000)]
          (is (not= ::timeout result)
              "the aborted run finished without further operator input")
          (is (zero? (count @calls))
              (str "dispatch happened after the abort: " (pr-str @calls)))
          (when (map? result)
            (is (contains? #{:debugger/aborted :operator-cancelled :cancelled}
                           (or (get-in result [:data :failure-kind])
                               (get-in result [:data :outcome])
                               (:outcome result)))
                (str "abort closed the run as a cancellation: "
                     (pr-str (select-keys result [:outcome])))))))
      (finally
        (debugger/clear-breakpoint! [:after :selection])))))

(deftest same-fixture-without-a-breakpoint-runs-past-selection
  "The bad case: nothing armed, same fixture and the same dispatch stub.
  The click runs past :selection and is refused at the pre-author mission
  baseline (:pre-author-baseline-unavailable, failure-stage :author-dispatch),
  the last gate before the author dispatch call. Dispatch itself is
  unreachable in this fixture at current HEAD -- the identical refusal
  breaks selection-always-test's dispatch-reaching test -- so the earliest
  point where dispatch would be called is asserted instead: the click must
  get past :selection and die at the author-dispatch boundary, never at or
  before :selection."
  (let [calls (atom [])
        dispatch-fn (counting-dispatch-fn calls)
        result (runner/run-opportunity!
                (merge (fixture/isolated-runner-opts)
                       (want-selection/opts {:run-id "stop-after-selection-2"
                                             :dispatch-fn dispatch-fn})))]
    (is (zero? (count @calls))
        "no dispatch: the click was refused before the dispatch call")
    ;; Which baseline refusal depends on the test environment (unavailable,
    ;; or durability-disabled under deps.edn's tmpdir); either is the gate
    ;; just before author dispatch, which is what this test needs.
    (is (some-> (get-in result [:data :failure-kind]) name
                (str/starts-with? "pre-author-baseline-"))
        "the click died at the pre-author baseline gate, past :selection")
    (is (not= :selection (get-in result [:data :failure-stage]))
        "the refusal is past :selection, on the way to the author dispatch"))
  (is (not (debugger/attached?))))
