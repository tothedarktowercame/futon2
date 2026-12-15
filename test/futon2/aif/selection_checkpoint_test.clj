(ns futon2.aif.selection-checkpoint-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-cohort :as cohort]
            [futon2.aif.full-loop-runner :as runner]))

(deftest an-observed-unvalidated-selection-is-an-honest-checkpoint-sorry
  (let [cell {:judgment {:outer-task-selection {:id "outer-1"}
                         :want-execution/after-selection
                         {:status :refused :refusal {:kind :no-want-served}}
                         :want-selection/validated? false}
              :ground {:kind :content-addressed-after-selection}}
        admitted (#'runner/admitted-selection-checkpoint-cell cell)]
    (is (cohort/typed-sorry? admitted))
    (is (= :want-selection-not-validated (get-in admitted [:sorry :kind])))
    (is (= (:judgment cell) (:judgment admitted)))))

(deftest a-validated-selection-is-not-relabelled
  (let [cell {:judgment {:want-selection/validated? true}
              :ground {:kind :validated-selection}}]
    (is (= cell (#'runner/admitted-selection-checkpoint-cell cell)))))
