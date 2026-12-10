(ns futon2.aif.outer-refusal-outcome-test
  "Rehearsal defect D5 (c8-first-clicks-rehearsal-report.md): an outer
  refusal outside trial-refusal-outcomes carried no :outcome, so the serving
  runner recorded :unknown (futon3c runner_service.clj:1441), which is in no
  supervisor class. Every outer refusal now carries an outcome."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.full-loop-cohort :as cohort]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.outer-menu :as menu]
            [futon2.aif.outer-state :as state]
            [futon2.aif.tripwire :as tripwire]))

(def row
  (:row (edn/read-string
         (slurp (io/file "test/fixtures/focus-gate-replay/operator-focus-chain-2-row.edn")))))

(defn- d1-refusal
  "The D1 refusal, with D1 planted back: the menu's step set without
  :focus-gate, so the operator-focus pending refuses at replay."
  []
  (with-redefs [menu/step-types (disj menu/step-types :focus-gate)]
    (let [m (state/load-makeup "data/wm-learning/outer-makeup.edn")]
      (try (state/next-state m (state/init-state m)
                             {:cascade-id (:id row) :cascade-digest (:digest row)
                              :cascades [row] :selection {}}
                             {} {:ending-class :focused})
           nil
           (catch clojure.lang.ExceptionInfo e e)))))

(deftest d1-refusal-carries-outer-selection-refused-as-outcome
  (let [e (d1-refusal)
        r (#'runtime/outer-selection-refusal e)]
    (is (some? e) "the planted D1 must refuse")
    (is (= :pending-steps-unrecoverable (:kind (ex-data e))))
    (is (= :outer-selection-refused (:outcome r)) (pr-str r))
    (is (= :pending-steps-unrecoverable (:reason r)))))

(deftest every-outer-refusal-has-an-outcome
  (doseq [data [{:kind :pending-steps-unrecoverable} {:kind :r1-unavailable} {}
                {:kind :trial-g-absent}]]
    (is (keyword? (:outcome (#'runtime/outer-selection-refusal (ex-info "x" data))))
        (pr-str data))))

(deftest t3-accepts-outer-selection-refused
  (is (contains? cohort/no-attempt-click-outcomes :outer-selection-refused))
  (testing "a cohort click ending in it is not an :unknown-outcome"
    (is (empty? (filterv #(= :unknown-outcome (:kind %))
                         (#'tripwire/t3 {:phase :opportunity :transition :end
                                         :outcome :outer-selection-refused
                                         :cohort? true :attempt-id "attempt-x"
                                         :repair-root (str (io/file (System/getProperty "java.io.tmpdir")
                                                                    "c8-d5-no-repairs"))}))))))
