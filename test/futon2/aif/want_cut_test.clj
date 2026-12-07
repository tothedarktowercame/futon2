(ns futon2.aif.want-cut-test
  "PC-R2' (b1), the cut: a click selects only through the outer selection and
  want-execution/after-selection. With no outer selection the click is
  refused, typed, and the judge is never called; a direct task is refused
  before its pin is validated.

  The worktree guard (refuse-on-runner-source-drift!) is redefined away here
  so the real run-opportunity! runs from a worktree; it checks the serving
  JVM's loaded source against the canonical checkout, which is not what
  these tests are about."
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.full-loop-runtime]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.test-support.runner-fixture :as fixture]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)

(use-fixtures
 :each
 (fn [f]
   (debugger/detach!)
   (try
     (binding [runner/*wm-status-reporting?* false]
       (with-redefs [tripwire/observe! (fn [& _])
                     runner/refuse-on-runner-source-drift! (fn [] nil)]
         (f)))
     (finally (debugger/detach!)))))

(defn- refusal [f]
  (try (f) nil
       (catch clojure.lang.ExceptionInfo e (ex-data e))))

(deftest no-outer-selection-is-refused-and-the-judge-is-not-called
  (let [judged (atom 0)
        dispatched (atom 0)
        opts (merge (fixture/isolated-runner-opts)
                    {:run-id "want-cut-no-outer"
                     :judge-fn (fn [_] (swap! judged inc)
                                 (throw (ex-info "the judge must not be called" {})))
                     :dispatch-fn (fn [& _] (swap! dispatched inc)
                                    (throw (ex-info "no dispatch" {})))})
        result (deref (future (try (runner/run-opportunity! opts)
                                   (catch Throwable t {:thrown (or (ex-data t) (str t))})))
                      120000 ::timeout)]
    (is (not= ::timeout result))
    (is (zero? @judged) "the judge fallback is gone from the click path")
    (is (zero? @dispatched))
    (is (= :want-execution/no-outer-selection
           (get-in result [:morning-brief-ref :failure :kind]))
        (pr-str (get-in result [:morning-brief-ref :failure])))
    (is (= :selection (get-in result [:morning-brief-ref :failure :stage])))
    (is (= :incomplete (:outcome result)))))

(deftest a-direct-task-is-refused-before-pin-validation
  ;; No pin at all: if pin validation ran first, the refusal would be the
  ;; pin's. The runner's input builders must not be reached either.
  (let [reached (atom [])
        d (with-redefs [runner/want-mission-inputs (fn [& _] (swap! reached conj :mission) {})]
            (refusal #(runner/run-want-selection
                       {}
                       {:task "M-direct" :status :not-exercised :reason :direct-task-entry
                        :entry {:kind :api}})))]
    (is (= :want-execution/direct-task-has-no-outer-selection (:failure-kind d)))
    (is (= "M-direct" (:task d)))
    (is (empty? @reached))))

;; ---------------------------------------------------------------------------
;; The beta record names its menu; F is never claimed computed

(def scored-policies
  ;; the shape want-reading-policies/policies returns: no :E and no :F
  [{:cascade-id "M#1" :score {:G -0.4}} {:cascade-id "M#2" :score {:G -0.1}}])

(deftest beta-without-e-or-f-is-a-typed-absence-naming-its-menu
  (let [out (runner/want-selection-precision {} scored-policies)
        beta (:beta out)]
    (is (= :absent (:status beta)))
    (is (= [:missing-e :missing-f] (:missing beta)))
    (is (= ["M#1" "M#2"] (get-in beta [:menu :policy-ids])))
    (is (re-matches #"[0-9a-f]{64}" (get-in beta [:menu :menu-sha256])))
    (is (= {:not-supplied 2} (:f-statuses beta)) "an absent F is not :computed")
    (is (= runner/want-selection-tie-rule (:selection-order out)))
    (is (not= (get-in beta [:menu :menu-sha256])
              (get-in (runner/want-selection-precision {} (reverse scored-policies))
                      [:beta :menu :menu-sha256]))
        "the menu digest is of the menu in its order")))

(deftest an-f-the-row-does-not-state-as-computed-is-not-used
  (let [rows (mapv #(assoc-in % [:score :E] 0.5) scored-policies)
        unstated (runner/want-selection-precision {} (mapv #(assoc-in % [:score :F] 0.0) rows))]
    (is (= [:missing-f] (get-in unstated [:beta :missing])))
    (is (= {:unstated 2} (get-in unstated [:beta :f-statuses])))))

(deftest beta-with-every-term-computed-names-the-same-menu
  (let [rows (mapv #(-> % (assoc-in [:score :E] 0.5) (assoc-in [:score :F] 0.0)
                        (assoc-in [:score :f-status] :computed))
                   scored-policies)
        out (runner/want-selection-precision
             {:r20/makeup {:precision-iterations 1 :makeup/sha256 "fixture-makeup"}}
             rows)]
    (is (= :r20-computed (get-in out [:beta :status])) (pr-str (:beta out)))
    (is (number? (get-in out [:beta :value])))
    (is (= ["M#1" "M#2"] (get-in out [:beta :menu :policy-ids])))
    (is (= (get-in out [:beta :menu]) (get-in out [:reading-precision-carry :menu])))))
