(ns futon2.aif.wm.plan-habit-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.plan-habit :as habit]))

(def square [:add-square :unit])
(def hand [:hand-over])
(def pi [square hand])
(def rho [hand hand])

(defn- good [squares joinings]
  ;; SituatedPlanSeparation.good on its Unit square and Empty joining types.
  (and (#{#{} #{:unit}} squares) (empty? joinings)))

(deftest separation-habit
  (let [menu (habit/policies #{:unit} #{} 2)
        e0 (zipmap menu (repeat 1))]
    (testing "SituatedPlanSeparation.allowed and supported, lines 21 and 48"
      (is (= #{[square square] pi [hand square] rho} (set menu)))
      (is (habit/allowable? good pi))
      (is (habit/allowable? good rho))
      (is (not (habit/allowable? good [square square])))
      (is (not (habit/allowable? good [hand square]))))
    (testing "buildHabit_of_allowable and extendedPolicyWeight_of_not_allowable"
      (is (= {pi 1 rho 1 [square square] 0 [hand square] 0}
             (habit/build-habit #{:unit} #{} 2 good e0)))
      (is (= {pi 3/7 rho 5 [square square] 0 [hand square] 0}
             (habit/build-habit #{:unit} #{} 2 good (assoc e0 pi 3/7 rho 5)))))))

(deftest empty-catalogues
  (let [policy [hand hand hand]
        empty-good (fn [squares joinings] (and (empty? squares) (empty? joinings)))]
    (is (= [policy] (habit/policies #{} #{} 3)))
    (is (habit/allowable? empty-good policy))
    (is (= {policy 7} (habit/build-habit #{} #{} 3 empty-good {policy 7})))))

(deftest all-move-sequences
  (let [joining [:add-joining :unit]
        menu (habit/policies [:unit] [:unit] 3)]
    (is (= 27 (count menu)))
    (is (= menu (habit/policies [:unit :unit] [:unit] 3)))
    (is (= (set (for [a [square joining hand]
                      b [square joining hand]
                      c [square joining hand]]
                  [a b c]))
           (set menu)))
    (is (every? #(= 3 (count %)) menu))))

(deftest fresh-moves-and-good-build
  (let [joining [:add-joining :unit]
        both (fn [s j] (and (= #{:unit} s) (= #{:unit} j)))]
    (is (habit/allowable? both [square joining hand]))
    (is (habit/allowable? both [joining square hand]))
    (is (not (habit/allowable? both [square joining])))
    (is (not (habit/allowable? both [square hand])))
    (is (not (habit/allowable? both [square joining joining hand])))
    (is (not (habit/allowable? both [square square joining hand])))
    (is (not (habit/allowable? both [square joining hand joining])))
    (is (not (habit/allowable? both [square joining hand square])))
    (is (not (habit/allowable? good [])))))

(deftest habit-refusals
  (let [menu (habit/policies #{:unit} #{} 2)
        e0 (zipmap menu (repeat 1))]
    (doseq [[squares joinings horizon base reason]
            [[#{:unit} #{} 2 (dissoc e0 [hand square]) :missing-policy]
             [#{:unit} #{} 2 (assoc e0 [hand square] -1) :negative-weight]
             [#{:unit} #{} 0 e0 :invalid-horizon]
             [#{:unit} #{} -1 e0 :invalid-horizon]
             [#{:unit} #{} 2 (assoc e0 pi 0 rho 0) :all-zero-habit]
             [nil #{} 2 e0 :missing-catalogue]
             [#{:unit} nil 2 e0 :missing-catalogue]
             [#{:unit} #{} 2 nil :invalid-habit]
             [#{:unit} #{} 2 (assoc e0 pi nil) :invalid-weight]]]
      (is (= {:status :refused :reason reason}
             (habit/build-habit squares joinings horizon good base))))
    (is (= {:status :refused :reason :all-zero-habit}
           (habit/build-habit #{:unit} #{} 2 (constantly false) e0)))))

(deftest listed
  ;; SituatedAllowedPlans.form, listed, exactList. The mixed case
  ;; shares an owner between 0 and 1 and a yield between 1 and 2.
  (doseq [n (range 1 5) h (range 2 5) shape [:one :separate :mixed]]
    (let [ids (vec (range n))
          owners (case shape :one (constantly 0) :separate identity :mixed #(quot % 2))
          yields (if (= shape :mixed) #(quot (inc %) 2) identity)
          good (fn [xs joins]
                 (and (empty? joins)
                      (= (count xs) (count (set (map owners xs))) (count (set (map yields xs))))))
          full (habit/policies ids [] h)
          listed (habit/orders ids h good)]
      (is (= (set (filter #(habit/allowable? good %) full)) (set listed)) (pr-str [n h shape]))
      (is (= (count listed) (count (set listed))) (pr-str [n h shape]))
      (is (every? #(= hand (peek %)) listed)))))
