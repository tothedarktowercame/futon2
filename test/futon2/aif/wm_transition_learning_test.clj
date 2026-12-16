(ns futon2.aif.wm-transition-learning-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.wm-transition-learning :as learning]))

(def prior {[:blocked :ready] 2, [:ready :done] 1})
(def updated {[:blocked :ready] 3, [:ready :done] 1})
(def conforming
  {:role :cascade-construction
   :trial-id "planning/trial-7"
   :source-pin "sha256:observed-transition"
   :prior-counts prior
   :observation {:from :blocked :to :ready :weight 1}
   :updated-counts updated
   :next-decision {:trial-id "planning/trial-8"
                   :consumed-transition-pin (identity/digest updated)}})

(deftest observed-transition-moves-and-is-consumed-by-next-decision
  (let [receipt (learning/receipt conforming)]
    (is (= learning/schema (:schema receipt)))
    (is (= 3 (get-in receipt [:updated-counts [:blocked :ready]])))
    (is (= (identity/digest updated) (:update-pin receipt)))
    (is (:valid? (learning/check receipt)))))

(deftest each-correspondence-has-a-refuting-behaviour
  (doseq [[label bad clause]
          [[:decorative-pattern
            (assoc conforming :updated-counts prior)
            :update-is-observation]
           [:wrong-transition
            (assoc conforming :updated-counts
                   {[:blocked :ready] 2, [:ready :done] 2})
            :update-is-observation]
           [:next-decision-ignores-learning
            (assoc-in conforming [:next-decision :consumed-transition-pin]
                      (identity/digest prior))
            :next-consumes-update]
           [:unobserved-source
            (assoc conforming :source-pin "")
            :source-pinned]]]
    (testing (name label)
      (let [result (learning/check bad)]
        (is (false? (:valid? result)))
        (is (false? (get-in result [:clauses clause])))))))

(deftest all-three-layer-roles-use-the-same-checked-form
  (doseq [role learning/roles]
    (is (:valid? (learning/check (assoc conforming :role role))))))
