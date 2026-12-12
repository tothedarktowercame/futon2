(ns futon2.aif.outcome-modalities-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.factorized-preference-sut :as sut]
            [futon2.aif.outcome-modalities :as om]
            [futon2.aif.outcome-modality-seeds :as om-seeds]))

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
  (let [{:keys [completion completion-normalized relevance
                relevance-normalized]}
        (om-seeds/seeds calibration)]
    (testing "completion terminal masses are the kernel marginal"
      (is (= 22/25 (:completed completion)))
      (is (= 3/25 (:stopped completion))))
    (testing "null mass: GM of the kernel's four joint terminal masses"
      (is (= 22/100 (:not-yet-evaluated completion))))
    (testing "normalised completion masses"
      (is (= {:completed 44/61 :stopped 6/61 :not-yet-evaluated 11/61}
             completion-normalized))
      (is (= 1 (reduce + (vals completion-normalized)))))
    (testing "relevance is the kernel conditioned on completion, plus a
             :not-observed row with mass equal to the completed total"
      (is (= {:focused 6/11 :related 3/11 :unrelated 2/11 :not-observed 1}
             relevance)))
    (testing "normalised relevance"
      (is (= {:focused 3/11 :related 3/22 :unrelated 1/11 :not-observed 1/2}
             relevance-normalized))
      (is (= 1 (reduce + (vals relevance-normalized)))))
    (testing "relevance order matches the calibration costs 0 < 1 < 2"
      (is (> (:focused relevance) (:related relevance)
             (:unrelated relevance))))))

(deftest null-mass-is-the-rule-over-the-kernels-terminal-masses
  (testing "C{1} null equals the GM rule applied to sut/kernel's four
           terminal joint masses (derived, not typed in)..."
    (let [probs (:probabilities (sut/kernel calibration))
          gm (Math/pow (double (* (:focused probs) (:related probs)
                                  (:unrelated probs)
                                  (:stop-the-line probs)))
                       (/ 1.0 4.0))
          rule-value (/ (Math/round (* 100.0 gm)) 100)]
      (is (= rule-value
             (:not-yet-evaluated (:completion (om-seeds/seeds calibration)))))
      (testing "...and that derived value is 22/100 at this calibration"
        (is (= 22/100 rule-value))))))

(deftest seeds-products-are-proportional-to-the-kernel-with-one-constant
  (let [kernel-probs (:probabilities (sut/kernel calibration))
        seeds (om-seeds/seeds calibration)
        completion (get seeds :completion)
        relevance (get seeds :relevance)
        terminal-products {:focused (* (get completion :completed)
                                       (get relevance :focused))
                           :related (* (get completion :completed)
                                       (get relevance :related))
                           :unrelated (* (get completion :completed)
                                         (get relevance :unrelated))
                           :stop-the-line (* (get completion :stopped)
                                             (get relevance :not-observed))}
        constant (/ (get terminal-products :focused)
                    (get kernel-probs :focused))
        null-product (* (get completion :not-yet-evaluated)
                        (get relevance :not-observed))
        gm-rule-value (get completion :not-yet-evaluated)]
    (testing "every terminal product / kernel mass is one constant"
      (doseq [r [:focused :related :unrelated :stop-the-line]]
        (is (= constant (/ (get terminal-products r) (get kernel-probs r)))
            (str "product/kernel for " r))))
    (testing "null product / GM rule value is the same constant"
      (is (= constant (/ null-product gm-rule-value))))))

(deftest five-outcome-cost-order
  (testing "cheap -> expensive: focused, related, null, unrelated, stopped
           (the makeup's 55/35/5/5/15 order carried over by the GM rule)"
    (let [seeds (om-seeds/seeds calibration)
          completion (get seeds :completion)
          relevance (get seeds :relevance)
          masses {:focused (* (get completion :completed)
                              (get relevance :focused))
                  :related (* (get completion :completed)
                              (get relevance :related))
                  :null (* (get completion :not-yet-evaluated)
                           (get relevance :not-observed))
                  :unrelated (* (get completion :completed)
                                (get relevance :unrelated))
                  :stopped (* (get completion :stopped)
                              (get relevance :not-observed))}]
      (is (> (:focused masses) (:related masses) (:null masses)
             (:unrelated masses) (:stopped masses))))))
