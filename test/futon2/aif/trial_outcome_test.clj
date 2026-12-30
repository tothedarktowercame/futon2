(ns futon2.aif.trial-outcome-test
  "R14 piece 5g. Deferred reasons, refusal outcomes and the T3 vocabulary."
  (:require [clojure.java.io :as io]
            [clojure.set :as set]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.full-loop-cohort :as cohort]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.tripwire :as tripwire]))

(def deferred-table
  "Every reason outer_pending_observation `defer`s with, plus the runtime's
  :previous-giraffe-run-absent, with its trial outcome (claude-32 Q1)."
  {:run-in-flight :trial-awaiting-ending
   :run-completion-absent :trial-awaiting-ending
   :run-record-absent :trial-awaiting-ending
   :run-abandoned :trial-ending-unrecoverable
   :terminal-ending-class-absent :trial-ending-unrecoverable
   :run-stream-unreadable :trial-ending-defect
   :run-completion-ambiguous :trial-ending-defect
   :run-record-identity-mismatch :trial-ending-defect
   :run-record-tampered :trial-ending-defect
   :run-record-pin-unavailable :trial-ending-defect
   :run-ending-classification-invalid :trial-ending-defect
   :run-record-unreadable :trial-ending-defect
   :previous-giraffe-run-absent :trial-ending-defect})

(defn- defer-reasons-in-source []
  (let [src (slurp (io/resource "futon2/aif/outer_pending_observation.clj"))]
    (set (map (comp keyword second) (re-seq #"\(defer\s+:([A-Za-z0-9*+!?<>=/_.-]+)" src)))))

(deftest every-deferral-reason-has-a-row
  (let [in-source (defer-reasons-in-source)]
    (println "piece 5g2 defer reasons in source:" (sort in-source))
    (is (<= 10 (count in-source)) "the source scan finds the defer calls")
    (is (empty? (set/difference in-source (set (keys deferred-table))))
        "a reason `defer` is called with has no row in the table")
    (doseq [[reason outcome] deferred-table]
      (is (= outcome (runtime/trial-deferred-outcome reason)) (str reason)))
    (is (= :trial-ending-defect (runtime/trial-deferred-outcome :some-future-reason))
        "a reason not listed is a defect")))

(deftest trial-refusals-carry-their-reason-as-outcome
  (testing "the closed set"
    (doseq [k [:trial-complete-unclosed :trial-open-at-click-1-write
               :trial-scoring-inputs-absent :trial-g-absent]]
      (let [r (#'runtime/outer-selection-refusal (ex-info "x" {:kind k :epoch 2}))]
        (is (= {:absent :outer-selection-refused :reason k :details {:epoch 2} :outcome k} r)
            (str k)))))
  (testing "every other reason's outcome is :outer-selection-refused (D5)"
    (doseq [data [{:kind :r1-unavailable :x 1} {:kind :outer-score/no-admitted-tasks} {}]]
      (let [r (#'runtime/outer-selection-refusal (ex-info "x" data))]
        (is (= {:absent :outer-selection-refused
                :reason (or (:kind data) :outer-selection-failed)
                :details (dissoc data :kind)
                :outcome :outer-selection-refused}
               r)
            (pr-str data))))))

;;; --- 3. T3 and the cohort vocabulary --------------------------------------------

(def trial-outcomes
  #{:trial-stopped :trial-awaiting-ending :trial-ending-unrecoverable :trial-ending-defect
    :trial-choice-tie :trial-complete-unclosed :trial-open-at-click-1-write
    :trial-scoring-inputs-absent :trial-g-absent})

(def ^:private no-repairs
  "An empty repair root: T3 never reads the live repair store here."
  (str (io/file (System/getProperty "java.io.tmpdir") "c8-p5g2-no-repairs")))

(deftest t3-accepts-each-trial-outcome
  (is (= trial-outcomes (set/union (set (vals deferred-table)) #{:trial-stopped :trial-choice-tie}
                                   runtime/trial-refusal-outcomes))
      "the runtime produces exactly these")
  (is (empty? (set/intersection trial-outcomes cohort/outcome-kinds))
      "none is in machine C's support")
  (is (contains? cohort/no-attempt-click-outcomes :cohort-complete))
  (doseq [o (conj trial-outcomes :cohort-complete)]
    (let [findings (#'tripwire/t3 {:phase :opportunity :transition :end :outcome o
                                   :cohort? true :attempt-id "attempt-x"
                                   :repair-root no-repairs})]
      (is (empty? findings) (str o " " (pr-str findings)))))
  (testing "an unlisted outcome is still caught"
    (is (= [{:kind :unknown-outcome :outcome :trial-made-up}]
           (filterv #(= :unknown-outcome (:kind %))
                    (#'tripwire/t3 {:phase :opportunity :transition :end :outcome :trial-made-up
                                    :cohort? true :attempt-id "attempt-x"
                                    :repair-root no-repairs}))))))
