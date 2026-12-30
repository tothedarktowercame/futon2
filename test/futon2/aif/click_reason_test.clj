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
