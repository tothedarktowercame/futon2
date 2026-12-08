(ns futon2.aif.failure-cause-record-test
  "WM-CAUSE-ON-RECORD-I: the close map carries the cause chain beneath the
  failing exception (flight/throwable-summary's shape), and the repair
  finding carries it as :failure-cause beside :failure-error/:failure-data.
  The eighth flight (flight-ada87008) recorded the registry read's outer
  message and {:kind :substrate-unreachable} and nothing of the throwable
  beneath; live pin: that finding (test/fixtures/phase-kind, header: path and
  sha). Thrown through the runner seam phase-kind-test uses (:judge-fn).

  Since e8c237186 the judge's throw no longer fails a click (it runs only
  for its readings), so the same throwables are thrown from the :selection
  phase after an outer selection is held (want-selection/opts and
  throwing-after-selection), which is where a selection failure now
  happens."
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.full-loop-runner-test :as fixture]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.want-recruitment-reading :as recruitment]
            [futon2.test-support.want-selection :as want-selection]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)
(use-fixtures :each (fn [f] (binding [runner/*wm-status-reporting?* false] (f))))

(def live (edn/read-string (slurp "test/fixtures/phase-kind/eighth-flight-failure.edn")))

(defn- run [judge-throws]
  (let [findings (atom [])
        result (want-selection/with-want-inputs
                 #(runner/run-opportunity!
                   (merge (fixture/isolated-runner-opts)
                          (want-selection/opts
                           {:want-execution-fn (want-selection/throwing-after-selection judge-throws)
                            :repair-system-record-fn (fn [m] (swap! findings conj m)
                                                       {:repair/id (str "repair-test-" (count @findings))
                                                        :repair/class (:repair-class m)})
                            :dispatch-fn (fn [& _] (throw (ex-info "Unexpected dispatch" {})))}))))]
    {:result result :finding (first @findings)}))

(defn- chain
  "An ex-info whose cause chain beneath it is N RuntimeExceptions c1..cN."
  [n]
  (ex-info "outer" {:kind :substrate-unreachable}
           (reduce (fn [cause i] (RuntimeException. (str "c" i) cause))
                   nil (range n 0 -1))))

(defn- run-record [throwable]
  (let [{:keys [result]} (run throwable)]
    (edn/read-string (slurp (:run-record result)))))

(deftest run-record-retains-bounded-error-detail
  (let [body (apply str (repeat 400 "x"))
        record (run-record
                (ex-info "Agency dispatch failed"
                         {:status 503
                          :response {:error "agent-not-found" :agent "zai-2"}
                          :body body
                          :stream (Object.)}))]
    (is (= {:status 503
            :response {:error "agent-not-found" :agent "zai-2"}
            :omitted [:body :stream]}
           (get-in record [:failure :detail]))))
  (is (= {:absent :no-error-data}
         (get-in (run-record (RuntimeException. "no ex-data"))
                 [:failure :detail])))
  (let [record (run-record
                (ex-info "long detail" {:body (apply str (repeat 301 "x"))}))]
    (is (= {:omitted [:body]} (get-in record [:failure :detail]))))
  (let [record (run-record
                (ex-info "named conditions"
                         {:failed [:repair-reviewer :distinct-actors]
                          :mixed [:a (Object.)]}))]
    (is (= {:failed [:repair-reviewer :distinct-actors] :omitted [:mixed]}
           (get-in record [:failure :detail])))))

(deftest the-eighth-flights-throw-carries-its-cause
  (let [{:keys [result finding]}
        (run (ex-info (:failure-error live) (:failure-data live)
                      (java.net.ConnectException. "Connection refused")))]
    (is (not (contains? live :failure-cause)) "what the eighth flight recorded: no cause")
    (is (= {:cause [{:class "java.net.ConnectException" :message "Connection refused"}]}
           (:failure-cause finding)))
    (is (= (:failure-cause finding) (get-in result [:data :cause])) "the close map carries it")
    (is (= :transport-unavailable (:failure-kind finding))
        "item 16 (ii): a bare :kind over a transport cause keeps the transport kind and the environmental hold")
    (is (= (:failure-error live) (:error finding)) "the outer message kept")
    (is (= (:failure-data live) (dissoc (:failure-data finding) :failure-kind))
        "the outer ex-data kept (J1 adds :failure-kind)")))

(deftest a-judge-refusal-records-what-is-beneath-the-judges-throw
  ;; the abstention re-throw is the runner's own: the chain starts beneath
  ;; the judge's exception, not with it
  (is (= {:absent :no-cause}
         (:failure-cause (:finding (run (ex-info "cascade decision refused" {:kind :live-c-stale}))))))
  (is (= {:cause [{:class "java.lang.RuntimeException" :message "c1"}]}
         (:failure-cause (:finding (run (ex-info "cascade decision refused" {:kind :live-c-stale}
                                                 (RuntimeException. "c1"))))))))

(deftest a-three-deep-chain-lands-three-entries-in-order
  (is (= {:cause [{:class "java.lang.RuntimeException" :message "c1"}
                  {:class "java.lang.RuntimeException" :message "c2"}
                  {:class "java.lang.RuntimeException" :message "c3"}]}
         (:failure-cause (:finding (run (chain 3)))))))

(deftest no-cause-is-typed
  (is (= {:absent :no-cause}
         (:failure-cause (:finding (run (ex-info (:failure-error live) (:failure-data live))))))))

(deftest a-seven-deep-chain-is-cut-at-five-and-says-so
  (let [c (:failure-cause (:finding (run (chain 7))))]
    (is (= ["c1" "c2" "c3" "c4" "c5"] (mapv :message (:cause c))))
    (is (= 5 (:cause-cut-at c)))
    (is (not (contains? (:failure-cause (:finding (run (chain 5)))) :cause-cut-at))
        "exactly five is the whole chain, not a cut")))

(deftest the-durable-finding-keeps-it
  ;; through the real writer (repair/record-system-failure!, hermetic store):
  ;; its record is built key by key, so the key must be carried there too
  (let [result (want-selection/with-want-inputs
                 #(runner/run-opportunity!
                   (merge (fixture/isolated-runner-opts)
                          (want-selection/opts
                           {:want-execution-fn
                            (want-selection/throwing-after-selection
                             (ex-info (:failure-error live) (:failure-data live)
                                      (java.net.ConnectException. "Connection refused")))
                            :dispatch-fn (fn [& _] (throw (ex-info "Unexpected dispatch" {})))}))))
        stored (get-in result [:data :repair-obligation])]
    (is (string? (:repair/id stored)))
    (is (= {:cause [{:class "java.net.ConnectException" :message "Connection refused"}]}
           (:failure-cause stored)))
    (is (= (:failure-cause stored) (runner/finding-failure-cause stored)))))

(deftest an-old-finding-reads-typed-absent
  (is (= {:absent :cause-not-on-record} (runner/finding-failure-cause live)))
  (is (= {:absent :no-cause} (runner/finding-failure-cause {:failure-cause {:absent :no-cause}}))))

;; Item 16 (WM-PHASE-KIND-I reinstated, option (ii)): at the :selection
;; thunk a thrower's bare :kind names the failure, unless a transport class
;; is in the chain, which keeps its transport kind and environmental hold.

(defn- close
  "Run one hermetic want click with EXTRA opts, inside WRAP; the finding's
  :failure-kind and :repair-class, and the close map's :failure-kind."
  ([extra] (close extra (fn [f] (f))))
  ([extra wrap]
   (let [findings (atom [])
         result (want-selection/with-want-inputs
                  #(wrap
                    (fn []
                      (runner/run-opportunity!
                       (merge (fixture/isolated-runner-opts)
                              (want-selection/opts
                               (merge {:repair-system-record-fn
                                       (fn [m] (swap! findings conj m)
                                         {:repair/id (str "repair-test-" (count @findings))
                                          :repair/class (:repair-class m)})
                                       :dispatch-fn (fn [& _] (throw (ex-info "Unexpected dispatch" {})))}
                                      extra)))))))
         f (first @findings)]
     {:kind (:failure-kind f) :class (:repair-class f) :stage (:failure-stage f)
      :close-kind (get-in result [:data :failure-kind])})))

(defn- after-selection [t]
  {:want-execution-fn (want-selection/throwing-after-selection t)})

(defn- refused [] (java.net.ConnectException. "Connection refused"))

(deftest the-reading-steps-row-throw-is-named-by-its-kind
  ;; the real thrower: a searched row with no open row-id
  (let [r (close {} (fn [f]
                      (with-redefs [recruitment/read-recruitment!
                                    (fn [_] (#'recruitment/candidate-manifest {5 []} {}))]
                        (f))))]
    (is (= {:kind :candidate-row-not-open :class :machine-failure
            :stage :selection :close-kind :candidate-row-not-open}
           r))))

(deftest what-the-selection-rethrow-leaves-alone
  (is (= {:kind :already-typed :class :machine-failure}
         (select-keys (close (after-selection (ex-info "typed" {:failure-kind :already-typed :kind :other})))
                      [:kind :class]))
      "explicit typing wins over a bare :kind")
  (is (= {:kind :untyped-failure :class :machine-failure}
         (select-keys (close (after-selection (ex-info "plain" {:x 1}))) [:kind :class]))
      "no :kind stays untyped")
  (is (= {:kind :transport-unavailable :class :environmental-hold}
         (select-keys (close (after-selection (ex-info "registry" {:kind :substrate-unreachable} (refused))))
                      [:kind :class]))
      "a bare :kind over a transport cause keeps the transport kind"))

(deftest other-phases-are-unchanged
  (is (= {:kind :transport-unavailable :class :environmental-hold :stage :ration-admission}
         (select-keys (close {:readiness-admitted-fn
                              #(throw (ex-info "admit" {:kind :substrate-unreachable} (refused)))})
                      [:kind :class :stage])))
  (is (= {:kind :untyped-failure :class :machine-failure :stage :ration-admission}
         (select-keys (close {:readiness-admitted-fn
                              #(throw (ex-info "admit" {:kind :substrate-unreachable}))})
                      [:kind :class :stage]))
      "the rule is the selection phase's only"))
