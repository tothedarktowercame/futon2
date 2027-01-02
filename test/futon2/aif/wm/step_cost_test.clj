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

(deftest only-sent-jobs-count-in-sending-order
  (let [known {:job-id "first" :cost {:tokens 60000}}
        missing {:job-id "second" :cost {:unknown :no-usage}}
        unnamed {:cost {:unknown :no-session}}
        fit {:fit known :judges [missing unnamed {:job-id "last" :cost {:tokens 1}}]}]
    (is (= [:incomplete :medium ["second" "judge"]] (cost/mark fit 60000 130000)))
    (is (= {:tokens 60001 :missing ["second" "judge"]} (cost/counted fit)))
    (is (= [:unknown ["second" "judge"]] (cost/mark {:draft missing :judge unnamed} 60000 130000)))
    (is (= [:whole :low] (cost/mark {:work known :step-cost {:unknown #{:judge}}} 60000 130000)))
    (is (= [:whole :low] (cost/mark {:writer {:cost {:tokens 0}}} 60000 130000)))
    (is (= [:whole :high] (cost/mark {:work known :judge {:cost {:tokens 70001}}} 60000 130000)))))
