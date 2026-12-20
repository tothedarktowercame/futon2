(ns futon2.aif.prose-hole-admission-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.prose-hole-admission :as sut]))

(def identify-sample
  "/home/joe/storage/ppq-queues/prose-to-hole/items/g1532bcb7/v2/record-1.json")

(defn proposal [residual]
  {:schema "prose-to-hole/2" :standing "proposed"
   :receipt_digest "receipt-1" :subject_id "mission:M-example"
   :checker {:verdict "proposal-valid"} :adapter {:seat "hazel-seat"}
   :source {:path "M-example.md" :sha256 "abc"}
   :entry {:residuals [residual]}})

(deftest identify-backfill-is-held-not-selected
  (let [decisions (sut/identify-decisions (sut/read-proposal identify-sample))]
    (is (= 6 (count decisions)))
    (is (every? #(= :held (:verdict %)) decisions))
    (is (every? #(= :fresh-residual-judgment
                    (get-in % [:rearm :condition])) decisions))
    (is (not-any? :task decisions))))

(deftest identify-preparation-and-advanceability-are-distinct
  (testing "want clarification becomes a preparation task, not mission work"
    (let [r {:id "W" :residual_key "rk" :lineage_id "line"
             :question "What outcome is wanted?" :resolver "operator"
             :actionability "required-operator"}
          d (sut/residual-decision (proposal r) r)]
      (is (= :preparation (:verdict d)))
      (is (= :identify/clarify-want (get-in d [:task :kind])))))
  (testing "advanceability needs an operation and postcondition"
    (let [r {:id "A" :residual_key "rk" :lineage_id "line" :question "q"
             :actionability "advanceable"}
          d (sut/residual-decision (proposal r) r)]
      (is (= :refused (:verdict d)))
      (is (= #{:next-operation :completion-predicate} (set (:missing d)))))))

(deftest ledger-is-immutable-idempotent-and-independently-reviewed
  (let [r {:id "A" :residual_key "rk" :lineage_id "line" :question "q"
           :actionability "advanceable" :next_operation "do-x"
           :completion_predicate "x-is-observed"}
        p (proposal r)
        d (sut/residual-decision p r)
        record (sut/admission-record p r d {:author "wm-author"
                                             :reviewer "wm-reviewer"
                                             :admitted-at "2026-12-20T00:00:00Z"
                                             :checker-revision "test"})
        path (.getPath (java.io.File/createTempFile "wm-admissions" ".jsonl"))]
    (is (= :appended (:status (sut/append-admission! path record))))
    (is (= :already-recorded (:status (sut/append-admission! path record))))
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"already has a decision"
                          (sut/append-admission! path
                                                 (assoc record :verdict :refused
                                                               :admission-id "different"))))
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"independent"
                          (sut/admission-record p r d {:author "same" :reviewer "same"})))))
