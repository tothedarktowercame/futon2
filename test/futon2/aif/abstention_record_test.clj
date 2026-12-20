(ns futon2.aif.abstention-record-test
  "An abstention without a retained refusal list is a typed absence."
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-runner :as runner]))

(deftest live-abstention-retains-typed-refusals
  (let [decision {:status :abstained
                  :refusals [{:target "M-live-shaped-fixture"
                              :kind :no-constructed-candidate
                              :missing [:published-interpretation]}]}
        declines [{:target "M-live-shaped-fixture"
                   :reason :published-interpretation-absent
                   :missing-evidence [:interpretation-receipt]}]
        carrier (runner/abstention-carrier decision declines)]
    (is (= :abstained (:status carrier)))
    (is (= :no-constructed-candidate
           (get-in carrier [:targets 0 :kind])))))

(deftest abstention-without-refusal-list-is-typed-absence
  (let [carrier (runner/abstention-carrier {:status :abstained} [])]
    (is (= :absent (:status carrier)))
    (is (= :judge-recorded-no-refusal-list (:reason carrier)))
    (is (not (contains? carrier :targets))))
  (is (= {:status :not-abstained}
         (runner/abstention-carrier {:status :selected} [])))
  (is (= :absent (:status (runner/abstention-carrier nil nil)))))
