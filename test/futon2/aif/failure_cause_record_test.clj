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
            [futon2.aif.hermetic-repair-fixture :as hermetic]))
(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)
(use-fixtures :each (fn [f] (binding [runner/*wm-status-reporting?* false] (f))))

(def live (edn/read-string (slurp "test/fixtures/phase-kind/eighth-flight-failure.edn")))

(deftest an-old-finding-reads-typed-absent
  (is (= {:absent :cause-not-on-record} (runner/finding-failure-cause live)))
  (is (= {:absent :no-cause} (runner/finding-failure-cause {:failure-cause {:absent :no-cause}}))))
