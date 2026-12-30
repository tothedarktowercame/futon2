(ns futon2.aif.wm.verified-answer-delivery-test
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.test-support.runner-fixture :as fixture]
            [futon2.aif.wm.open-cascade-resume :as resume]
            [futon2.aif.wm.authored.req-f0ba279a :as authored]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)

(deftest missing-function-answer-remains-unresolved
  (let [id (first (keys authored/clauses))
        req {:requisition-id "frozen-control"
             :holes (mapv #(hash-map :hole-id %) (keys authored/clauses))}
        result (resume/validate-product req {:decisions authored/clauses}
                                        (dissoc authored/clauses id))]
    (is (= :answer-holes-unresolved (:kind result)))
    (is (= [id] (get-in result [:repair :missing-ids])))))

(deftest identity-validation-still-precedes-loading
  (let [loads (atom 0)
        digest "af6294ee687ca69fac2cb0ddd7e75c92cccf38e716a5082f3a3333d41e218f91"
        error {:kind :wm/open-cascade-execution-error :cascade-digest digest
               :phase :compile :holes (mapv #(hash-map :hole-id %) (keys authored/clauses))
               :resume-port {:retry (fn [_] (throw (ex-info "must not resume" {})))}}
        req (resume/authoring-requisition (resume/recognize error) "wm-author" "wm-reviewer")
        result (resume/handle-error! (resume/new-ledger "identity-control") error
                   "wm-author" "wm-reviewer"
                   {:requisition-id (:requisition-id req) :cascade-digest digest
                    :by "wm-author" :accepted-by "unreviewed"
                    :decisions {:holes-resolved 9}
                    :patch {:namespace "futon2.aif.wm.authored.req-f0ba279a" :var "decisions"
                            :source-digest "713729efbe46fc72aedfb69158773291033bb11cd6a9d664ce8ae2a23517affd"}}
                   {:patch-loader (fn [_] (swap! loads inc) authored/decisions)})]
    (is (= :answer-reviewer-mismatch (:kind result)))
    (is (zero? @loads))))

(deftest json-claim-compares-in-transport-value-domain
  (let [req {:requisition-id "claim-control" :holes [{:hole-id ["pattern" 0]}]}
        product {["pattern" 0] {:operation :apply :capability :wm/pattern-apply
                                :completion-check [:observed "result"]}}
        claim {["pattern" 0] {:operation "apply" :capability "wm/pattern-apply"
                              :completion-check ["observed" "result"]}}
        result (resume/validate-product req {:decisions claim} product)]
    (is (true? (get-in result [:answer-delivery :claim-matches?])))
    (is (empty? (get-in result [:answer-delivery :author-response-defects])))))
