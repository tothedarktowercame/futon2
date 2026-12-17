(ns futon2.aif.cascade-construction-policy-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.cascade-construction-policy :as sut]))

(defn node [row pattern]
  {:row-id row :row 1 :pattern pattern :judgement "strong"
   :relation "explains-why-open" :pool {:status :known :value "library"}})

(def exact-live-g 0.4044927470625663)

(deftest exact-live-tie-enters-structural-construction
  (let [a {:cascade-id "M-usage-hacking#c-4a094fde51cb"
           :nodes [(node "r-a" "p-a")]}
        b {:cascade-id "M-usage-hacking#c-79d190b74f89"
           :nodes [(node "r-b" "p-b")]}
        result (with-redefs [sut/evaluate-family
                             (fn [family _]
                               (if (= 2 (count family))
                                 {:status :tie :G exact-live-g
                                  :tied-cascade-ids (mapv :cascade-id family)
                                  :G-decompositions [{:cascade-id (:cascade-id a)
                                                      :score {:G exact-live-g}}
                                                     {:cascade-id (:cascade-id b)
                                                      :score {:G exact-live-g}}]}
                                 {:status :chosen :choice (:cascade-id (last family))
                                  :G 0.39 :G-decomposition {:G 0.39}}))]
                 (sut/construct {:target "M-usage-hacking" :policies [a b]
                                 :test-history {} :budget 2}))]
    (is (= :chosen (:status result)))
    (is (= :reconnect (get-in result [:trail 1 :operation])))
    (is (= exact-live-g (get-in result [:trail 0 :evaluation :G])))
    (is (string? (get-in result [:trail 1 :receipt :predecessor-digest])))
    (is (string? (get-in result [:trail 1 :receipt :successor-digest])))))

(deftest producer-exposes-all-four-operations-when-witnessed
  (let [a {:cascade-id "a" :nodes [(node "r1" "p1") (node "r2" "p2")]}
        b {:cascade-id "b" :nodes [(node "r3" "p3")]}
        c {:cascade-id "c" :nodes [(node "r1" "p4")]}
        ps (sut/proposals "M" [a b c]
                          {:tied-cascade-ids ["a" "b"]})]
    (is (= #{:extend :replace :split :reconnect}
           (set (map :construction-operation ps))))))

(deftest no-witness-is-a-typed-no-legal-refinement
  (let [only {:cascade-id "a" :nodes [(node "r1" "p1")]}
        result (with-redefs [sut/evaluate-family
                             (fn [_ _] {:status :tie :G exact-live-g
                                        :tied-cascade-ids ["a"]})]
                 (sut/construct {:target "M" :policies [only]
                                 :test-history {} :budget 2}))]
    (is (= :no-legal-refinement (:status result)))
    (is (= sut/operations (get-in result [:receipt :searched-operations])))))
