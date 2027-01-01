(ns futon2.aif.wm.lifecycle-provisional-settings-lean-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]
            [futon2.aif.wm.plan-habit :as habit]))

(deftest uniform-base-habit-before-masking
  ;; 6c69a2b116 CascadeBuild.Allowable, buildHabit, buildHabit_of_allowable.
  ;; The supplied E0 is 1/4 per policy, since Habit.uniform itself uses 1.
  (let [square [:add-square :unit]
        hand [:hand-over]
        menu (habit/policies #{:unit} #{} 2)
        good (fn [s j] (and (#{#{} #{:unit}} s) (empty? j)))
        e0 (provisional/uniform-e0 menu)]
    (is (= {[square square] 1/4 [square hand] 1/4 [hand square] 1/4 [hand hand] 1/4} e0))
    (is (= {[square square] 0 [square hand] 1/4 [hand square] 0 [hand hand] 1/4}
           (habit/build-habit #{:unit} #{} 2 good e0)))))

(deftest verdict-and-cost-orders
  ;; 6c69a2b116 LifecycleHoleAttemptModel.provisionalPreference, positive,
  ;; verdictOrder, costOrder, crossTie and LifecycleHoleChoice.totalWeight,
  ;; pref_eq, prefSum, prefPos.
  (let [cells (:observations provisional/settings)
        weights (provisional/preference-weights cells)
        w (zipmap cells weights)
        pref (provisional/preference)]
    (is (= [4 4 2 2 1/2 1/2 1/4 1/4 1 1 1/2 1/2] weights))
    (is (= 33/2 (reduce +' weights)))
    (is (= 1 (reduce +' pref)))
    (is (every? pos? (concat weights pref)))
    (is (= (mapv #(/ % 33/2) weights) pref))
    (doseq [cost [:low :medium :high :over-budget]]
      (is (< (w [:recorded-mismatch cost]) (w [nil cost]) (w [:passing-witness cost]))))
    (doseq [verdict [:passing-witness :recorded-mismatch nil]]
      (is (= (w [verdict :low]) (w [verdict :medium])))
      (is (= (w [verdict :high]) (w [verdict :over-budget])))
      (is (< (w [verdict :high]) (w [verdict :low]))))
    (is (= 1/2 (w [:recorded-mismatch :low]) (w [nil :high])))))

(deftest settings-match-the-choice-trial
  ;; 6c69a2b116 LifecycleHoleAttemptModel.passWeight, failedWeight, expensiveFactor,
  ;; LifecycleProperties.quarterMass and LifecycleHoleStartRisk.counts.
  (is (= {:pass-weight 4 :failed-weight 1/2 :expensive-factor 1/2}
         (:preference provisional/settings)))
  (is (= {:low 1/4 :medium 1/4 :high 1/4 :over-budget 1/4}
         (:cost-mass provisional/settings)))
  (is (= [10 1/8] ((juxt :start-strength :start-floor) provisional/settings))))
