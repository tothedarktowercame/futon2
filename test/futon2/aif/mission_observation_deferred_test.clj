(ns futon2.aif.mission-observation-deferred-test
  "Absent reviewed mission evidence remains unobserved."
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.full-loop-runner-test :as owner]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.test-support.runner-fixture :as runner-fixture]))

(use-fixtures :once hermetic/with-hermetic-stores
              runner-fixture/with-hermetic-traces)
(use-fixtures :each (var owner/with-field-desk-stub)
              (var owner/without-live-wm-status))

(deftest absent-reviewed-evidence-is-unobserved-not-false
  (let [view (#'runner/reviewed-mission-observation
              {:target "M-test" :want [:hole/one :hole/two]} nil)]
    (is (= :unobserved (:status view)))
    (is (= :mission-observation-not-retained (:reason view)))
    (is (= {} (:universe-after view)))
    (is (= [["M-test" :hole/one] ["M-test" :hole/two]] (:unobserved view)))
    (is (every? #(not (contains? (:after %) :observed)) (:rows view)))))
