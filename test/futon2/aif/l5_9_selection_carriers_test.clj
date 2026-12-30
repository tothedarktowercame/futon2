(ns futon2.aif.l5-9-selection-carriers-test
  "L5-9: the immutable outer decision carries the execution identity and the
  refusal history visible when the click began."
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.outer-selection-wiring-test :as wiring]
            [futon2.aif.selection-record :as selection-record]
            [wm-run-facts :as facts]))

(use-fixtures :each menu-fixture/with-fixture-constructor)

(deftest pre-l5-9-selection-keeps-its-old-absences
  (let [record {:schema selection-record/schema
                :run/id "old" :click/id "old"
                :startedAt "2026-11-01T11:00:00Z"
                :chain-index 1
                :outer/selection {:construction {:policy-count 0}
                                  :selection nil}
                :selection-outcome {:status :abstained :case :empty-field}}
        before (:facts (facts/selection-facts-for-record
                        record "pre-l5-9.edn" {} {:phase-log-path nil}))]
    (is (= {"not-recomputable" "no carrier on the selection path"}
           (before "refusalHistory")))
    (is (= {"not-recomputable" "no carrier on the selection path"}
           (before "refusalHistorySource")))))

(deftest refusal-before-scoring-still-carries-available-context
  (let [dir (wiring/temp-dir)
        result (with-redefs [runtime/find-giraffe-run (constantly nil)]
                 (#'runtime/run-ordinary-opportunity!
                  {:run-id "early-refusal" :click-id "click-early"
                   :startedAt "2026-11-01T13:00:00Z"
                   :run-record-dir (.getPath dir)}))
        record (selection-record/read-reference (:selection-record result))]
    (is (= {:kind :selection-execution :id "selection--click-early"}
           (:runner-execution/identity record)))
    (is (= {:refusal-history [] :refusal-history-unsealed 0
            :refusal-history-sealed-before-r18 0}
           (get-in record [:outer/selection :q6])))))
