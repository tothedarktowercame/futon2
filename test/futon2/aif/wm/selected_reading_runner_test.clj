(ns futon2.aif.wm.selected-reading-runner-test
  "The Q5 interpretation-order fact compares instants, not strings. The
  selected-reading phase these tests once drove through the runner was
  removed with the judge path (PC-R2' (b1))."
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.full-loop-runtime]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.learning-trial-ledger :as ledger]
            [futon2.test-support.runner-fixture :as fixture]
            [wm-run-facts :as facts])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)
(use-fixtures :each
  (fn [run]
    (binding [runner/*wm-status-reporting?* false]
      (with-redefs [ledger/default-root
                    (.getPath (.toFile (Files/createTempDirectory
                                        "selected-reading-ledger-"
                                        (make-array FileAttribute 0))))]
        ;; This namespace is intentionally exercised from isolated packet
        ;; worktrees.  Bypass only the canonical-checkout location guard;
        ;; the dedicated source-drift controls live in full-loop-runner-test.
        (with-redefs-fn
          {#'runner/refuse-on-runner-source-drift! (fn [] nil)}
          run)))))

(def snap {:open-missions #{"M-current"} :open-excursions #{} :open-tickets #{}
           :patterns #{"p/a" "p/b" "p/c"} :seats #{"zai-5"} :library-pattern-count 3})

(deftest q5-compares-instants-not-strings
  ;; Instant/toString drops trailing zeros: 12.5Z sorts after 12.500000001Z
  ;; as text, though it is the earlier instant.
  (is (= "selectionBeforeInterpretation"
         (facts/interpretation-order
          {:selection-ended-at "2026-10-15T20:00:12.5Z"
           :interpretation-issued-at "2026-10-15T20:00:12.500000001Z"})))
  (is (= "interpretationBeforeSelection"
         (facts/interpretation-order
          {:selection-ended-at "2026-10-15T20:00:12.500000001Z"
           :interpretation-issued-at "2026-10-15T20:00:12.5Z"})))
  (is (contains? (facts/interpretation-order
                  {:selection-ended-at "2026-10-15T20:00:12Z"
                   :interpretation-ask-status {:kind :selected-reading :status :absent
                                               :discharge :interpretation-owed-after-selection
                                               :reason :selected-reading-source-unpinned}})
                 "not-recomputable"))
  (is (= "selectionBeforeInterpretation"
         (facts/interpretation-order {:selection-ended-at "2026-10-15T20:00:12Z"}))
      "nothing owed and nothing asked"))
