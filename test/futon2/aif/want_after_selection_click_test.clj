(ns futon2.aif.want-after-selection-click-test
  "Independent record and priority readers."
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [futon2.report.war-machine]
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

(deftest a-click-without-a-want-selection-records-its-absence
  (is (= {:schema :wm/want-selection-v1 :status :absent
          :reason :no-want-selection-retained}
         (runner/want-selection-record nil))))

(deftest a-nil-missing-head-yields-no-priority
  (is (= [] (vec (#'futon2.report.war-machine/head-priorities {:missing [nil] :heads []})))))
