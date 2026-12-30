(ns futon2.aif.loop-closure-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.flight-driver :as driver]))

(deftest a-chosen-target-says-so-with-the-seed-or-its-absence
  (is (= {:target "M-autoclock-in" :target-source :operator-supplied :draw-seed {:absent :no-draw-seed}}
         (driver/resolve-target {:chosen-target "M-autoclock-in"})))
  (is (= 42 (:draw-seed (driver/resolve-target {:chosen-target "M-autoclock-in" :draw-seed 42})))))

(deftest neither-is-the-drivers-missing-target-refusal
  ;; the same ex-info check-args! has thrown for a missing choice
  (is (= {:missing :target}
         (try (driver/resolve-target {}) nil
              (catch clojure.lang.ExceptionInfo e (ex-data e)))))
  (is (= {:missing :target}
         (try (driver/resolve-target {:chosen-target ""}) nil
              (catch clojure.lang.ExceptionInfo e (ex-data e))))
      "blank is not a target"))

(deftest eligibility-is-not-filtered-here
  ;; a chosen target that is not a lifecycle mission is carried as given,
  ;; with the field's entry beside it: eligibility is the field's to record
  (let [entry {:target "M-agent-minted" :reason :not-lifecycle-shaped}]
    (is (= {:target "M-agent-minted" :target-source :operator-supplied :draw-seed {:absent :no-draw-seed}
            :field-entry entry}
           (driver/resolve-target {:chosen-target "M-agent-minted" :field-entry entry})))))

;; H-T-CALLER-I: the chosen target carries the outer cascade's record of the choice.
(deftest a-chosen-target-carries-its-selection
  (let [sel {:rule :seeded-draw-from-E :support ["M-a"] :chosen "M-a"}]
    (is (= {:target "M-a" :target-source :operator-supplied :draw-seed 5 :target-selection sel}
           (driver/resolve-target {:chosen-target "M-a" :draw-seed 5 :target-selection sel})))))

(deftest a-hand-target-alone-is-not-a-choice
  (is (thrown-with-msg? clojure.lang.ExceptionInfo #"missing target"
                        (driver/resolve-target {:target "M-x"}))))
