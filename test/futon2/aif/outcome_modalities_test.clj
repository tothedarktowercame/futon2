(ns futon2.aif.outcome-modalities-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.factorized-preference-sut :as sut]
            [futon2.aif.outcome-modalities :as om]))

(def calibration
  "The authorised 11-01 calibration costs (receipt 4001): 0, 1, 2."
  {:focused-cost 0 :related-cost 1 :unrelated-cost 2})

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

(deftest seeds-values
  (let [{:keys [completion completion-normalized relevance]}
        (om/seeds calibration)]
    (testing "completion terminal masses are the kernel marginal"
      (is (= 22/25 (:completed completion)))
      (is (= 3/25 (:stopped completion))))
    (testing "null mass: geometric mean of terminal masses to the hundredth"
      (is (= 8/25 (:not-yet-evaluated completion))))
    (testing "normalised completion masses"
      (is (= {:completed 2/3 :stopped 1/11 :not-yet-evaluated 8/33}
             completion-normalized))
      (is (= 1 (reduce + (vals completion-normalized)))))
    (testing "relevance is the kernel conditioned on completion"
      (is (= {:focused 6/11 :related 3/11 :unrelated 2/11} relevance))
      (is (= 1 (reduce + (vals relevance)))))
    (testing "relevance order matches the calibration costs 0 < 1 < 2"
      (is (> (:focused relevance) (:related relevance)
             (:unrelated relevance))))))

(deftest seeds-product-reproduces-the-kernel
  (let [kernel-probs (:probabilities (sut/kernel calibration))
        {:keys [completion relevance]} (om/seeds calibration)
        completed (:completed completion)]
    (doseq [r [:focused :related :unrelated]]
      (is (= (r kernel-probs) (* completed (r relevance)))
          (str "completed marginal x conditional " r
               " equals the kernel joint")))
    (is (= (:stop-the-line kernel-probs) (:stopped completion)))))
