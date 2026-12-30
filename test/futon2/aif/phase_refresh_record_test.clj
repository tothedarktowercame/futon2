(ns futon2.aif.phase-refresh-record-test
  "WM-PHASE-SWALLOW-I: the :preference-refresh phase caught every throwable
  and said :ok, so on the eighth flight (flight-ada87008) it reported :ok
  after 85,894 ms whatever the refresh did. The phase stays non-fatal and
  its :outcome stays :ok; the refresh's own outcome is recorded beside it,
  on the phase event and the run record (:refresh). Live pin: that phase
  event (fixture header: path and sha)."
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.full-loop-runner-test :as fixture]
            [futon2.aif.hermetic-repair-fixture :as hermetic]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)
(use-fixtures :each (fn [f] (binding [runner/*wm-status-reporting?* false] (f))))

(def eighth-event (edn/read-string (slurp "test/fixtures/phase-refresh/eighth-flight-refresh-event.edn")))

(deftest the-eighth-flights-phase-event-reads-typed-absent
  (is (= [:ok 85894] [(:outcome eighth-event) (:duration-ms eighth-event)]) "what the eighth flight recorded")
  (is (not (contains? eighth-event :refresh)))
  (is (= {:absent :no-refresh-record} (runner/phase-refresh eighth-event)))
  (is (= {:absent :no-refresh-record} (runner/phase-refresh {:route []})) "an older run record likewise"))
