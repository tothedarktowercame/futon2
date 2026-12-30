(ns futon2.aif.cascade-plan-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.cascade-plan :as plan]))

(deftest twenty-patterns-have-an-explicit-size-bound
  (let [patterns (mapv #(hash-map :id (keyword (str "pattern-" %))
                                 :produces #{:z :a}) (range 20))
        receipts (into {} (map (fn [{:keys [id]}]
                                [id {:reading (apply str (repeat 10000 "x"))}]) patterns))
        c {:precedence patterns :interpretation-receipts receipts
           :wiring {:boxes [] :wires []}}
        rendered (plan/cascade-plan-text c)]
    (is (<= (count rendered) plan/max-plan-chars))
    (is (= 20 (count (re-seq #"\[truncated [0-9]+ chars\]" rendered))))
    (is (= (mapv #(str "pattern " (inc %) ": :pattern-" %) (range 20))
           (re-seq #"pattern [0-9]+: :pattern-[0-9]+" rendered)))
    (is (= rendered (plan/cascade-plan-text c)))
    (is (str/includes? rendered "wires: none"))))

(deftest holes-wires-and-unestablished-guards-are-not-hidden
  (let [c {:precedence [{:id :second} {:id :first}]
           :wiring {:boxes [{:id ":first" :produces #{:z :a}}]
                    :policy-holes
                    [{:unfolded-pattern ":second"
                      :construction-blockers [:guard-not-established]
                      :guard-evidence [{:status :unchecked
                                        :witness {:token [:mission :condition]
                                                  :expected false
                                                  :observation {:check :C6 :observed false}}}]}]
                    :wires [{:from ":first" :to ":second" :token [:mission :condition]}]}}
        rendered (plan/cascade-plan-text c)]
    (is (< (str/index-of rendered "pattern 1: :second")
           (str/index-of rendered "pattern 2: :first")))
    (is (str/includes? rendered "expected false: not established"))
    (is (str/includes? rendered "check :C6"))
    (is (str/includes? rendered "resolved sha not recorded"))
    (is (str/includes? rendered "construction-blockers = :guard-not-established"))
    (is (str/includes? rendered "wires:\n- :from = :first; :to = :second"))
    (is (str/includes? rendered "produces: :a, :z"))
    (is (= rendered (plan/cascade-plan-text
                    (assoc-in c [:wiring :wires 0]
                              (array-map :token [:mission :condition]
                                         :to ":second" :from ":first")))))))
