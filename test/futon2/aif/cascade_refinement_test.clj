(ns futon2.aif.cascade-refinement-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.cascade-refinement :as sut]))

(deftest a-tie-with-budget-is-refined-and-rescored
  (let [calls (atom [])
        result (sut/run
                {:family [:a :b]
                 :budget 2
                 :evaluate (fn [family]
                             (swap! calls conj [:evaluate family])
                             (if (= family [:a :b])
                               {:status :tie :G 0.404 :tied-cascade-ids [:a :b]}
                               {:status :chosen :choice :a+ :G 0.31}))
                 :refine (fn [{:keys [family remaining-budget]}]
                           (swap! calls conj [:refine family remaining-budget])
                           {:status :refined :family [:a+ :b]
                            :operation :extend
                            :receipt {:predecessor "p0" :successor "p1"}})})]
    (is (= :chosen (:status result)))
    (is (= :a+ (:choice result)))
    (is (= 1 (:remaining-budget result)))
    (is (= [[:evaluate [:a :b]] [:refine [:a :b] 2]
            [:evaluate [:a+ :b]]]
           @calls))))

(deftest a-tie-only-terminates-when-the-budget-is-exhausted
  (let [result (sut/run {:family [:a :b] :budget 0
                         :evaluate (constantly {:status :tie :G 0.404})
                         :refine (fn [_] (throw (ex-info "must not refine" {})))})]
    (is (= :budget-exhausted (:status result)))
    (is (= 0 (:remaining-budget result)))))

(deftest unchanged-or-unwitnessed-refinements-refuse
  (testing "an unchanged family is not progress"
    (is (= :refinement-did-not-change-family
           (:reason (sut/run {:family [:a :b] :budget 1
                              :evaluate (constantly {:status :tie})
                              :refine (constantly {:status :refined
                                                   :family [:a :b]
                                                   :operation :reconnect
                                                   :receipt {:id "r"}})})))))
  (testing "a changed family without a receipt is not admissible"
    (is (= :refinement-receipt-absent
           (:reason (sut/run {:family [:a :b] :budget 1
                              :evaluate (constantly {:status :tie})
                              :refine (constantly {:status :refined
                                                   :family [:a :c]
                                                   :operation :replace})}))))))

(deftest no-legal-refinement-is-distinct-from-budget-exhaustion
  (let [result (sut/run {:family [:a :b] :budget 3
                         :evaluate (constantly {:status :tie :G 0.404})
                         :refine (constantly {:status :no-legal-refinement
                                              :receipt {:search "complete"}})})]
    (is (= :no-legal-refinement (:status result)))
    (is (= 3 (:remaining-budget result)))
    (is (= {:search "complete"} (:receipt result)))))
