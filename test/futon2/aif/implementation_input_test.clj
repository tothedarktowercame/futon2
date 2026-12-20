(ns futon2.aif.implementation-input-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.implementation-input :as sut]))

(deftest retains-the-author-decision-and-reviewed-patch-lineage
  (let [construction {:selected-action
                      {:arrangement {:nodes [{:occurrence-id ["p/a" 0]}]}}}
        receipt (sut/receipt
                 {:author-job-id "author-1" :author-prompt "implement this"
                  :construction construction :occurrence-ids [["p/a" 0]]
                  :review-job-id "review-1" :reviewer-prompt "review this commit"
                  :repo "/repo" :commit "abc" :files ["src/x.clj"]})]
    (is (= :diagnostic (:status receipt)))
    (is (= :none (:effect receipt)))
    (is (= [["p/a" 0]] (:occurrence-ids receipt)))
    (is (= {:repo "/repo" :commit "abc" :files ["src/x.clj"]}
           (:reviewed-patch receipt)))
    (is (= 64 (count (:author-request-sha256 receipt))))
    (is (= 64 (count (:decision-packet-sha256 receipt))))))
