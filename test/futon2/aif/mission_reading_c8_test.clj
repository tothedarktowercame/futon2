(ns futon2.aif.mission-reading-c8-test
  "C8 command locator validation."
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.mission-reading :as mr]))

(def target "M-f11-find-production-successor")
(def gate ["lake" "build" "DarkTower.WarMachine.F11AppliedConformance"])

(deftest a-command-locator-with-config-is-the-checks-refusal
  ;; the rule is the check's, not a second copy in the validator: a command
  ;; with :config refuses in the check and comes back :check-refused
  (let [issued {:kind :locator :target target :want {:token :exit/hx}
                :criterion {:stated "- Run the same gates as F12"}}
        v (mr/validate-locator issued {:locator {:class :C8 :repo "futon2" :command gate :config "x"}
                                       :cue {:quote "Run the same gates"} :reading "r"})]
    (is (= :rejected (:status v)))
    (is (= :check-refused (:reason (first (:reasons v)))))))
