(ns futon2.aif.candidate-derivations-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.candidate-derivations :as cd]
            [futon2.aif.cascade-equivalence :as ce]))

(def target "M-live-shaped-fixture")
(def s0 #{[target :mission/stated]})
(def candidate
  {:id {:kind :cascade-candidate
        :id :live-candidate
        :target target
        :target-source {:revision "0123456789012345678901234567890123456789"
                        :sha256 "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"}
        :precedence []
        :construction-receipt {:kind :machine-constructed :by :constructor}
        :interpretation-receipt {:kind :retrieved :by :published-path}
        :observation-locators {}}
   :source-fixture {:kind :live-mission-projection
                    :mission-bytes "# Live fixture\n- [ ] stated want\n"}})

(deftest live-candidate-carries-live-provenance
  (let [e (:live-candidate (cd/derivations [candidate] s0))]
    (is (= :live-field (:source-kind e)))
    (is (= "0123456789012345678901234567890123456789" (:source-revision e)))
    (is (= "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
           (:source-content-sha256 e)))
    (is (= :machine-constructed (get-in e [:construction :kind])))
    (is (= :retrieved (get-in e [:interpretation :kind])))
    (is (= :live-field-construction (get-in e [:admission :kind])))
    (is (= (ce/canonical-sha256 (:id candidate))
           (:candidate-payload-sha256 e)))))

(deftest absent-live-pins-are-typed-gaps
  (let [unbound (update candidate :id dissoc
                        :target-source :construction-receipt :interpretation-receipt)
        e (:live-candidate (cd/derivations [unbound] s0))]
    (is (= {:status :missing :reason :live-target-revision-not-carried}
           (:source-revision e)))
    (is (= {:status :missing :reason :live-target-sha-not-carried}
           (:source-content-sha256 e)))
    (is (= {:status :missing :reason :construction-receipt-not-carried}
           (:construction e)))
    (is (= {:status :missing :reason :interpretation-receipt-not-carried}
           (:interpretation e)))))

(deftest action-payload-must-join-candidate
  (let [matching (cd/derivations [candidate] s0 {:actions [(:id candidate)]})
        drifted (cd/derivations [candidate] s0
                                {:actions [(assoc (:id candidate) :target "M-other")]})]
    (is (map? (:live-candidate matching)))
    (is (= :refused (:status drifted)))
    (is (= :candidate-payload-drift (:kind drifted)))))
