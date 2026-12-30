(ns futon2.aif.click-reason-test
  "The run record carries the failure. Historical entries can lack it."
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.flight :as flight]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.full-loop-runner-test :as fixture]
            [futon2.aif.hermetic-repair-fixture :as hermetic]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)
(use-fixtures :each (fn [f] (binding [runner/*wm-status-reporting?* false] (f))))

(def eighth-click (edn/read-string (slurp "test/fixtures/click-reason/eighth-flight-click.edn")))
(deftest the-eighth-flights-click-entry-reads-typed-absent
  (is (= :incomplete (:outcome eighth-click)) "what the eighth flight's entry carried")
  (is (not (contains? eighth-click :failure)))
  (is (= {:absent :no-failure-on-click-entry} (flight/click-failure eighth-click))))

(deftest through-the-runner-the-run-record-carries-the-failure
  ;; the hop this packet adds: the close map onto the run record
  (let [result (runner/run-opportunity!
                (merge (fixture/isolated-runner-opts)
                       {:repair-system-record-fn (fn [m] {:repair/id "repair-test-1"
                                                          :repair/class (:repair-class m)})
                        :dispatch-fn (fn [& _] (throw (ex-info "Unexpected dispatch" {})))}))
        record (edn/read-string (slurp (:run-record result)))]
    (is (= {:kind :substrate-unreachable
            :stage :selection
            :error "substrate-2 mission registry unreachable"
            :cause {:cause [{:class "java.net.ConnectException" :message "Connection refused"}]}
            :detail {:kind :substrate-unreachable
                     :failure-kind :substrate-unreachable}}
           (:failure record)))
    (is (= :incomplete (:via (last (:route record)))))))
