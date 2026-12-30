(ns futon2.aif.already-satisfied-review-test
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.meta-terminal-injury :as terminal]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.test-support.runner-fixture :as fixture]))
(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)

(deftest commit-existence-and-missing-review-do-not-clear-c4
  (let [grounded {:repo "futon0" :sha "cfb1408629826c6d825e2ddc06aad84ee5ac6108"}]
    (is (seq (#'tripwire/t5 {:grounded-commit grounded :cohort? true})))
    (is (seq (#'tripwire/t5 {:grounded-commit grounded :cohort? true
                            :reviewer-job {:prompt "Review some other commit"}})))))

;; RETIRED: frozen-run001-drives-review-before-ordinary-refusal. It drove a
;; click from frozen run001 and can no longer be driven:
;; - since 4b34a46ec a click selects through :outer/selection and want
;;   execution, and its frozen D4 author/reviewer answers are bound to
;;   run001's reading-family cascade digest, which a want cascade's
;;   requisition never names;
;; - its author claim cites M-futonzero-prelim-practice and futon0 commit
;;   cfb14086, not the selected target, which 3216b63c6 refuses before review;
;; - a want click measures its mission, which for run001 would read today's
;;   live mission text and ~/code/futon0 HEAD.

(deftest ordinary-claim-refusal-is-not-an-injury
  (let [r {:run/id "claim-review" :click/id "claim-click"
           :failure {:kind :reviewed-claim-refused :stage :author-wait}
           :run-output {:outcome :guardrail-refusal}}
        c (terminal/classify r {:path "record.edn" :sha256 (apply str (repeat 64 "a"))})]
    (is (= :non-injury (:classification c)))))
