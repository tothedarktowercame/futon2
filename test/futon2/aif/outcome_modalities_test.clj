(ns futon2.aif.outcome-modalities-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.outcome-modalities :as om]))

(deftest project-covers-all-five-endings
  (doseq [ending om/endings]
    (let [{:keys [completion relevance]} (om/project ending)]
      (is (contains? #{:completed :stopped :not-yet-evaluated} completion)
          (str ending " completion"))
      (is (or (= :not-observed relevance)
              (contains? #{:focused :related :unrelated} relevance))
          (str ending " relevance")))))

(deftest project-values
  (is (= {:completion :completed :relevance :focused}
         (om/project :focused)))
  (is (= {:completion :completed :relevance :related}
         (om/project :related)))
  (is (= {:completion :completed :relevance :unrelated}
         (om/project :unrelated)))
  (testing "stopped is a noncompletion; its relevance is not observed"
    (is (= {:completion :stopped :relevance :not-observed}
           (om/project :stop-the-line))))
  (testing "not-yet-evaluated is unmeasured, not a failed execution"
    (is (= {:completion :not-yet-evaluated :relevance :not-observed}
           (om/project :ending/not-yet-evaluated)))))

(deftest project-rejects-unknown-endings
  (is (thrown? clojure.lang.ExceptionInfo (om/project :bogus))))

