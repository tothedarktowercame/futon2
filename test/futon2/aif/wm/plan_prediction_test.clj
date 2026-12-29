(ns futon2.aif.wm.plan-prediction-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.model :as generic]
            [futon2.aif.generic.rollout-record :as rollout]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.plan-ascent-test :as ascent]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]
            [futon2.aif.wm.plan-hand-down :as hand]
            [futon2.aif.wm.plan-hand-down-test :as fixture]
            [futon2.aif.wm.plan-observation :as observation]
            [futon2.aif.wm.plan-prediction :as prediction]
            [futon2.aif.wm.plan-trial :as plan]
            [futon2.aif.wm.plan-trial-test :as separation]))

(defn project [a prior]
  (apply mapv + (map (fn [mass row] (mapv #(* mass %) row)) prior a)))

(defn one-step [model step]
  ;; DeepTrial.lean:132–154. Apply each policy's own first action to
  ;; its own belief. A missing belief has zero softMass.
  (let [{:keys [A B D]} model
        next-state (reduce (fn [total [policy belief weight]]
                             (if (or (nil? belief) (zero? weight))
                               total
                               (mapv + total (mapv #(* weight %)
                                                   (project (B (first policy)) belief)))))
                           (vec (repeat (count D) 0))
                           (map vector (:policy step) (:belief step) (:posterior step)))]
    (project A next-state)))

(defn separation-run []
  ;; Use SituatedPlanSeparation's model and first message. A never-met
  ;; test here reaches the next prediction instead of stopping at zero.
  (let [started (assoc-in (separation/separation) [:stop-test :bound] -1)
        message (generic/received :soft
                                  (plan/point-message-likelihood (get-in started [:model :states]) #{} 1/10))]
    (reduce (fn [state _] (:state (engine/step 8 state message))) started (range 3))))

(deftest fresh-zero-before-the-first-message
  (let [text (ascent/mission #{"A9"})
        table (assoc (p1/read-hole-table {:path "fixture.md" :text text})
                     :commit "0123456789abcdef0123456789abcdef01234567")
        catalogue (ascent/catalogue table text)
        started (plan/plan-trial (assoc catalogue :capacity 384 :settings settings/settings
                                      :finishes []))
        model (:model started)
        prediction (prediction/predicted-outcomes started 0)
        masses (:outcome-mass prediction)
        down (prediction/turn-hand-down catalogue table started 0 settings/settings)
        message (generic/received :soft
                                  (plan/point-message-likelihood (:states model) (:sigma0 catalogue)
                                                                 (get-in started [:plan :leak])))
        stepped (:state (engine/step 8 started message))
        assembled (rollout/assemble-step 8 model (get-in stepped [:record :step 0])
                                         (:observations stepped) {:n 256 :fuel 8})]
    (is (= 0 (:t started)))
    (is (nil? (get-in started [:record :step 0])))
    (is (= :ok (:status prediction)))
    (is (= (:outcomes model) (vec (keys masses))))
    (is (= 768 (count masses)))
    (is (= 1 (reduce + (vals masses))))
    (is (= (:handedFirst assembled) (vec (vals masses))))
    (is (= prediction (prediction/predicted-outcomes stepped 0)))
    (is (= :ok (:status down)))
    (is (= {#{} 1 #{(first (:order catalogue))} 0} (:handed down)))
    (is (= :not-reached (:reason (prediction/predicted-outcomes started 1))))))

(deftest prediction-through-the-stop
  (let [state (separation-run)
        finished (:state (engine/finish state))
        model (:model state)
        step (get-in finished [:record :step 0])
        predicted (mapv #(prediction/predicted-outcomes state %) (range 3))
        menu (assoc-in (fixture/catalogue fixture/table {:unit "A4"})
                       [:squares :unit] (assoc separation/square :owner "A4"))
        down (prediction/turn-hand-down menu fixture/table state 1 settings/settings)]
    (is (= 2 (:stop state)))
    (is (= [0 1 2] (mapv :t predicted)))
    (is (= [0 0] (mapv (:posterior step) [0 2])))
    (is (= (project (:A model) (:D model)) (vec (vals (:outcome-mass (first predicted))))))
    (is (= (one-step model step) (vec (vals (:outcome-mass (second predicted))))))
    (is (= {#{} 1 #{:unit} (get (:posterior step) 1)} (:handed down)))
    (is (nil? (get-in finished [:record :step 2 :handedDown])))
    (is (= (get-in finished [:record :step 1 :handedDown])
           (vec (vals (:outcome-mass (last predicted))))))
    (is (not= (get-in finished [:record :step 0 :handedDown])
              (get-in finished [:record :step 1 :handedDown])))
    (doseq [t (range 3)]
      (let [result (predicted t)
            masses (:outcome-mass result)]
        (is (= result (prediction/predicted-outcomes finished t)))
        (is (= (:outcomes model) (vec (keys masses))))
        (is (= 1 (reduce + (vals masses))))
        (is (= 384 (count masses)))))
    (is (= :not-reached (:reason (prediction/predicted-outcomes state 3))))))

(deftest complete-product-preserves-zero-masses
  (let [state {:stop 0 :model {:outcomes [:b :a :c]}
               :record {:step [{:handedFirst [0 1 0]}]}}
        result (prediction/predicted-outcomes state 0)]
    (is (= [:b :a :c] (vec (keys (:outcome-mass result)))))
    (is (= [0 1 0] (vec (vals (:outcome-mass result)))))))

(deftest later-prediction-uses-the-preceding-turn
  (let [state {:stop 1 :model {:outcomes [:a :b]}
               :record {:step [{:handedFirst [1 0] :handedDown [1/3 2/3]}
                               {:handedDown nil}]}}]
    (is (= {:status :ok :t 1 :outcome-mass {:a 1/3 :b 2/3}}
           (prediction/predicted-outcomes state 1)))))

(deftest point-at-zero-is-the-k57-stand-in
  (let [catalogue (assoc (fixture/catalogue fixture/table {}) :facts #{:b1 :b2} :sigma0 #{:b1})
        started (plan/plan-trial (assoc catalogue :capacity 48 :settings settings/settings))
        state (:trial (plan/plan-choice started))
        result (prediction/predicted-outcomes state 0)
        stand-in {(observation/observation #{:b1} observation/partial-start nil nil) 1}
        down (prediction/turn-hand-down catalogue fixture/table state 0 settings/settings)]
    (is (= 0 (:stop state)))
    (is (= :ok (:status result)))
    (is (= stand-in (into {} (filter (comp pos? val)) (:outcome-mass result))))
    (is (= (hand/hand-down catalogue fixture/table stand-in settings/settings) down))
    (is (= {#{} 1} (:handed down)))
    (is (= :not-reached (:reason (prediction/predicted-outcomes state 1))))
    (is (= :not-reached (:reason (prediction/turn-hand-down catalogue fixture/table state 1
                                                           settings/settings))))))

(deftest stored-first-takes-precedence
  (let [state {:t 1 :model {:outcomes [:a :b] :observations [:a :b] :A [[1 0] [0 1]] :D [1 0]}
               :record {:step [{:handedFirst [1/3 2/3]} nil]}}]
    (is (= [1/3 2/3] (vec (vals (:outcome-mass (prediction/predicted-outcomes state 0))))))))

(deftest missing-later-record
  (let [state {:t 2 :phase :active
               :model {:outcomes [:a :b] :observations [:a :b] :A [[1 0] [0 1]] :D [1 0]}
               :record {:step [{:handedFirst [1 0] :handedDown [1/2 1/2]} nil nil]}}]
    (is (= :missing-prediction (:reason (prediction/predicted-outcomes state 2))))))

(deftest missing-and-inexact-refusals
  (let [state {:stop 1 :model {:outcomes [:a :b]}
               :record {:step [{:handedFirst [1 0] :handedDown [1/2 1/2]} {}]}}
        reason #(-> (prediction/predicted-outcomes % 1) :reason)]
    (is (= :missing-prediction (reason (update-in state [:record :step 0] dissoc :handedDown))))
    (is (= :inexact (reason (assoc-in state [:record :step 0 :handedDown]
                                      [{:lo 0 :hi 1} {:lo 0 :hi 1}]))))
    (is (= :inexact (reason (assoc-in state [:record :step 0 :handedDown] [0.5 0.5]))))
    (is (= :invalid-prediction (reason (assoc-in state [:record :step 0 :handedDown] [1 1]))))
    (is (= :invalid-prediction (reason (assoc-in state [:record :step 0 :handedDown] [1]))))
    (is (= :not-reached (:reason (prediction/predicted-outcomes state -1))))))
