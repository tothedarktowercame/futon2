(ns futon2.aif.wm.step-cost-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.step-cost :as cost]))

(deftest step-totals-keep-all-counted-tokens
  (let [work {:tokens 7993}
        judge {:tokens 23992}
        missing {:unknown :no-usage}]
    (is (= {:author 7993 :judge 23992 :instrument 0 :tokens 31985}
           (cost/step-cost work judge)))
    (is (= {:author 7993 :instrument 0 :unknown #{[:judge 1]}}
           (cost/fit-step-cost work [judge missing])))
    (is (= {:instrument 0 :draft 7993 :tokens 7993}
           (cost/first-split-cost {:draft {:cost work}})))
    (is (= {:known {[1 :lister] 7993} :unknown {[1 :judge] :no-usage}}
           (cost/conditions-cost [{:lister {:cost work} :judge {:cost missing}}])))
    (is (= 9223372036854775808N (:tokens (cost/step-cost {:tokens 9223372036854775807} {:tokens 1}))))))
