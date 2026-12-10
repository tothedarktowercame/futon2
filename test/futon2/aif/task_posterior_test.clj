(ns futon2.aif.task-posterior-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.task-posterior :as tp]))

(def ^:private ln-half (Math/log 0.5))

(deftest chain-variants-vote-for-their-first-task
  (testing "two chain variants sharing first task X (pi 0.3 + 0.3) beat a\n    single candidate Y with pi 0.4: eq. 11 picks X where the mode of pi is Y"
    (let [candidates [{:id :x-chain-1 :first-task :X :G 1.0 :F 0.0 :ln-E ln-half}
                      {:id :x-chain-2 :first-task :X :G 1.0 :F 0.0 :ln-E ln-half}
                      {:id :y-single  :first-task :Y :G 1.0 :F 0.0 :ln-E ln-half}]
          pi [0.3 0.3 0.4]
          choice (tp/action candidates pi)]
      (println "chain-variant masses:" (:masses choice) "chosen:" (:task choice))
      (is (= :X (:task choice)))
      (is (= {:X 0.6 :Y 0.4} (:masses choice))))))

(deftest f-changes-the-choice
  (testing "same G, same ln E, beta-prior 1: swapping which candidate carries\n    the accuracy cost flips pi and therefore the eq. 11 action"
    (let [base [{:id :a :first-task :x :G 1.0 :ln-E ln-half}
                {:id :b :first-task :y :G 1.0 :ln-E ln-half}]
          with-f (fn [fa fb] (mapv (fn [c f] (assoc c :F f)) base [fa fb]))
          before (tp/posterior (with-f 0.0 5.0) 1.0)
          after (tp/posterior (with-f 5.0 0.0) 1.0)
          choice-before (tp/action (with-f 0.0 5.0) (:pi before))
          choice-after (tp/action (with-f 5.0 0.0) (:pi after))]
      (println "pi before (F = [0 5]):" (:pi before))
      (println "pi after  (F = [5 0]):" (:pi after))
      (is (= :x (:task choice-before)))
      (is (= :y (:task choice-after)))
      (is (> (first (:pi before)) (second (:pi before))))
      (is (< (first (:pi after)) (second (:pi after))))
      (is (every? (fn [t] (contains? t :pi)) (vals (:terms before))))
      (is (= #{:a :b} (set (keys (:terms before))))))))

(deftest precision-moves-only-when-f-differs
  (testing "with F differing across candidates the eq. 2.8 update moves beta"
    (let [candidates [{:id :a :first-task :x :G 1.0 :F 0.0 :ln-E ln-half}
                      {:id :b :first-task :y :G 2.0 :F 4.0 :ln-E ln-half}]
          post (tp/posterior candidates 1.0)]
      (println "F differing: beta-prior 1.0 -> beta" (:beta post)
               "gamma" (:gamma post))
      (is (> (Math/abs (- (:beta post) 1.0)) 0.1))))
  (testing "with F equal across candidates, (pi - pi_0).G = 0 and beta stays:\n    the constant accuracy shift cancels inside the softmax, which is exactly\n    why F must differ across candidates for precision to move"
    (let [candidates [{:id :a :first-task :x :G 1.0 :F 2.0 :ln-E ln-half}
                      {:id :b :first-task :y :G 3.5 :F 2.0 :ln-E ln-half}]
          post (tp/posterior candidates 1.0)
          dot (reduce + (map (fn [p p0 g] (* (- p p0) g))
                             (:pi post) (:pi-0 post) [1.0 3.5]))]
      (println "F equal: pi" (:pi post) "pi-0" (:pi-0 post)
               "(pi-pi_0).G =" dot "beta stays" (:beta post))
      ;; the constant shift cancels up to IEEE rounding of the shifted scores
      (is (every? #(< (Math/abs %) 1.0e-12)
                  (map - (:pi post) (:pi-0 post))))
      (is (< (Math/abs dot) 1.0e-12))
      ;; beta moves by less than the 1e-9 fixed-point residual tolerance
      (is (< (Math/abs (- (:beta post) 1.0)) 1.0e-8)))))

(deftest infinite-f-rules-out-missing-f-refuses
  (testing "##Inf F gives pi exactly 0 for that candidate"
    (let [candidates [{:id :ruled-out :first-task :x :G 1.0 :F ##Inf :ln-E ln-half}
                      {:id :alive     :first-task :y :G 1.0 :F 0.0  :ln-E ln-half}]
          post (tp/posterior candidates 1.0)]
      (println "pi with ##Inf F:" (:pi post))
      (is (= 0.0 (first (:pi post))))
      (is (= 1.0 (second (:pi post))))))
  (testing "every F = ##Inf is a refusal, not pi = pi-0"
    (is (= :observation-impossible-under-every-policy
           (try (tp/posterior [{:id :a :first-task :x :G 1.0 :F ##Inf :ln-E ln-half}
                               {:id :b :first-task :y :G 2.0 :F ##Inf :ln-E ln-half}] 1.0)
                :no-refusal
                (catch clojure.lang.ExceptionInfo e
                  (:kind (ex-data e)))))))
  (testing "a missing :F is a typed refusal, never a zero"
    (is (= :missing-f
           (try (tp/posterior [{:id :broken :first-task :x :G 1.0 :ln-E ln-half}] 1.0)
                :no-refusal
                (catch clojure.lang.ExceptionInfo e
                  (:kind (ex-data e))))))))

(deftest exact-tie-abstains
  (testing "equal summed mass at the maximum is {:abstain :tie} (R6)"
    (let [candidates [{:id :a :first-task :x :G 1.0 :F 0.0 :ln-E ln-half}
                      {:id :b :first-task :y :G 1.0 :F 0.0 :ln-E ln-half}]
          choice (tp/action candidates [0.5 0.5])]
      (println "tie masses:" (:masses choice) "->" (select-keys choice [:abstain :tasks]))
      (is (= :tie (:abstain choice)))
      (is (= [:x :y] (sort (:tasks choice)))))))
