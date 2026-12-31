(ns futon2.aif.wm.lifecycle-hole-counts-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.efe :as efe]
            [futon2.aif.generic.transcendental :as trans]
            [futon2.aif.generic.trial :as trial]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-counts :as counts]
            [futon2.aif.wm.lifecycle-hole-step :as step]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]))

(def pass [:passing-witness :low])
(def fail [:recorded-mismatch :high])
(def back [nil :low])

(defn supplied [reversed? k]
  (let [fav [back (if reversed? fail pass) pass]
        scales [10 k 10]
        units counts/units]
    {:a (mapv (fn [o]
                (mapv (fn [x scale] (* scale (if (= x o) 4 1))) fav scales))
              (:observations provisional/settings))
     :b (mapv (fn [u] (vec (repeat 3 (mapv #(if (= % u) 2 1) units)))) units)
     :d [1 1 1] :e [1 1 1]}))

(defn run-step [input]
  (let [started (trial/begin input)
        result (trial/step (:fuel provisional/settings) started {:kind :nothing})]
    (is (= :ok (:status started) (:status result)))
    (:state result)))

(defn- lean-predictions [reversed?]
  ;; z in the order pass, fail, back. All other cells have z = 1.
  (if reversed?
    [[7/4 7/4 5/2] [7/4 5/2 7/4] [5/2 7/4 7/4]]
    [[5/2 1 5/2] [13/4 1 7/4] [13/4 1 7/4]]))

(defn- lean-risk [z]
  ;; LifecycleHoleCellNovelty.risk. The nine other cells have z = 1.
  ;; For each cell the term is (z/15) log((z/15)/(weight/(33/2))).
  (let [weights [4 4 2 2 1/2 1/2 1/4 1/4 1 1 1/2 1/2]
        cells (assoc (vec (repeat 12 1)) 0 (z 0) 6 (z 1) 8 (z 2))]
    (reduce trans/add-interval
            (map (fn [x y]
                   (trans/scale-interval (/ x 15)
                                         (trans/ln-interval (:fuel provisional/settings) (/ (* 11 x) (* 10 y)))))
                 cells weights))))

(defn- lean-ambiguity []
  (let [fuel (:fuel provisional/settings)]
    (trans/negate-interval
     (trans/add-interval
      (trans/scale-interval 4/15 (trans/ln-interval fuel 4/15))
      (trans/scale-interval 11/15 (trans/ln-interval fuel 1/15))))))

(defn- encloses? [actual expected]
  (<= (:lo actual) (:lo expected) (:hi expected) (:hi actual)))

(defn log-sum [terms]
  (reduce trans/add-interval
          (for [[coefficient argument] terms]
            (trans/scale-interval coefficient
                                  (trans/ln-interval (:fuel provisional/settings) argument)))))

(deftest uniform-cost-seed-and-risk
  (let [mass (:cost-mass provisional/settings)
        seeds [(counts/seed-attempt 3/4 mass)
               (counts/seed-attempt 1/4 mass)
               (counts/seed-return mass)]
        risks (mapv #(choice/risk (:fuel provisional/settings) {:predicted %}) seeds)]
    (is (= [[3/16 1/16 0] [1/16 3/16 0] [0 0 1/4]]
           (mapv #(mapv first (partition 4 %)) seeds)))
    (doseq [seed seeds]
      (is (= 1 (reduce + seed)))
      (is (every? #(apply = %) (partition 4 seed))))
    (doseq [[actual terms] (map vector risks
                                [[[3/8 99/128] [3/8 99/64] [1/8 33/16] [1/8 33/8]]
                                 [[1/8 33/128] [1/8 33/64] [3/8 99/16] [3/8 99/8]]
                                 [[1/2 33/8] [1/2 33/4]]])]
      (is (encloses? actual (log-sum terms))))
    (is (< (:hi (risks 0)) (:lo (risks 1)) (:hi (risks 1)) (:lo (risks 2))))))

(deftest starting-counts-and-one-observation
  (let [{:keys [cost-mass start-strength start-floor observations]} provisional/settings
        seed (counts/seed-attempt 3/4 cost-mass)
        bare (counts/start-column start-strength 0 seed)
        column (counts/start-column start-strength start-floor seed)
        before (update (supplied false 10) :a
                       #(mapv (fn [row x] (assoc row 1 x)) % column))
        index (.indexOf observations [:passing-witness :medium])
        after (counts/observe before index 1)]
    (is (= (mapcat #(repeat 4 %) [15/8 5/8 0]) bare))
    (is (= (mapcat #(repeat 4 %) [2 3/4 1/8]) column))
    (is (= 23/2 (reduce + column)))
    (is (= (mapcat #(repeat 4 %) [4/23 3/46 1/92]) (counts/column-forecast column)))
    (is (= 1 index))
    (is (= (+ 15/8 1/8 1) (get-in after [:a index 1])))
    (is (= (update-in before [:a index 1] inc) after))))

(deftest law-roll-mean-and-prediction
  (doseq [[reversed? k] [[false 2] [false 10] [true 2]]]
    (let [m (counts/count-model (supplied reversed? k))
          fav [back (if reversed? fail pass) pass]
          observations (:observations provisional/settings)]
      (is (= :ok (:status m)))
      (is (= [1/3 1/3 1/3] (:D m)))
      (is (= [1 1 1] (get-in m [:E :weights])))
      (is (= (repeat 2 (provisional/preference)) (:C m)))
      (is (= [11/300 (/ 11 (* 30 k)) 11/300]
             (mapv #(counts/expected-novelty m %) (range 3))))
      (doseq [i (range 3)]
        (let [z (zipmap [pass fail back] (nth (lean-predictions reversed?) i))]
          (is (= (mapv #(if (= (fav i) %) 4/15 1/15) observations) (get-in m [:A i])))
          (is (= (assoc [1/4 1/4 1/4] i 1/2) (belief/rollout-state m [i] 1)))
          (is (= (mapv #(/ (get z % 1) 15) observations)
                 (belief/predicted-outcomes m [i] 1))))))))

(deftest novelty-ambiguity-risk-and-exact-g
  (doseq [[reversed? k] [[false 2] [false 10] [true 2]]]
    (let [m (counts/count-model (supplied reversed? k))
          state (run-step m)
          fuel (:fuel provisional/settings)
          novelty (if (= k 2) [11/150 11/100 11/150] [11/300 11/300 11/300])]
      (doseq [i (range 3)]
        (let [p [i]
              n (efe/novelty-step m p 1)
              h (efe/step-ambiguity fuel m p 1)
              r (efe/step-risk fuel m p 1 (first (:C m)))
              g (get-in state [:G i])
              expected (trans/add-interval (trans/add-interval h r) {:lo (- (novelty i))
                                                                      :hi (- (novelty i))})]
          (is (= (novelty i) (:lo n) (:hi n)))
          (is (encloses? h (lean-ambiguity)))
          (is (encloses? r (lean-risk (nth (lean-predictions reversed?) i))))
          (is (= expected (select-keys g [:lo :hi]))))))))

(deftest same-and-learning
  (let [m (counts/count-model (supplied false 2))
        state (run-step m)
        fuel (:fuel provisional/settings)]
    (is (= (belief/predicted-outcomes m [1] 1) (belief/predicted-outcomes m [2] 1)))
    (is (= (efe/step-ambiguity fuel m [1] 1) (efe/step-ambiguity fuel m [2] 1)))
    (is (= (efe/step-risk fuel m [1] 1 (first (:C m)))
           (efe/step-risk fuel m [2] 1 (first (:C m)))))
    (is (< (:hi (efe/novelty-step m [2] 1)) (:lo (efe/novelty-step m [1] 1))))
    (is (< (get-in state [:G 1 :hi]) (get-in state [:G 2 :lo])))))

(deftest chosen-and-reversed
  (doseq [[reversed? winner] [[false :A] [true :B]]]
    (let [m (counts/count-model (supplied reversed? 2))
          action (:action (run-step m))]
      (is (= :selected (:status action)))
      (is (= winner (get (:actions m) (:action action)))))))

(deftest tie-has-equal-scores-and-distinct-rollouts
  (let [m (counts/count-model (supplied false 10))
        state (run-step m)
        [return a b] (:G state)]
    (let [selection (:action state)
          decision (#'choice/decision nil nil [#{} #{:A} #{:B}] selection)]
      (is (= :indeterminate (:status selection) (:status decision)))
      (is (= :action-masses-overlap (:reason decision)))
      (is (not-any? #(contains? decision %) [:unit :tied :tie-rule]))
      (is (= :no-single-selection (:reason (step/observe-and-finish decision nil)))))
    (is (= a b))
    (is (< (:hi a) (:lo return)))
    (is (not= (belief/rollout-state m [1] 1) (belief/rollout-state m [2] 1)))
    (is (= (belief/predicted-outcomes m [1] 1) (belief/predicted-outcomes m [2] 1)))
    (is (= (:lo (efe/novelty-step m [1] 1)) (:lo (efe/novelty-step m [2] 1)) 11/300))
    (is (= (get-in m [:A 1]) (get-in m [:A 2])))
    (is (= (get-in state [:F 1]) (get-in state [:F 2])))))

(deftest updated-and-learned
  (let [before (supplied false 2)
        after (counts/observe before 0 1)]
    (is (= (assoc-in before [:a 0 1] 9) after))
    (is (= 11/60 (counts/expected-novelty (counts/count-model before) 1)))
    (is (= 11/62 (counts/expected-novelty (counts/count-model after) 1)))
    (is (= 9/31 (get-in (counts/count-model after) [:A 1 0])))))

(deftest preference-comes-from-k4
  (let [input (supplied false 2)
        original (counts/count-model input)]
    (with-redefs [provisional/settings (assoc-in provisional/settings [:preference :pass-weight] 2)]
      (let [changed (counts/count-model input)]
        (is (= (repeat 2 (provisional/preference)) (:C changed)))
        (is (not= (:C original) (:C changed)))
        (is (not= (:G (run-step original)) (:G (run-step changed))))))))

(deftest rejects-invalid-concentrations
  (let [input (supplied false 2)]
    (doseq [bad [(assoc-in input [:a 0 1] 0)
                 (assoc-in input [:a 0 1] 8.0)
                 (assoc-in input [:b 0 0 0] -1)
                 (assoc-in input [:d 0] 0)
                 (update input :a pop)]]
      (is (= :refused (:status (counts/count-model bad)))))
    (is (= :refused (:status (counts/observe input 12 1))))))
