(ns futon2.aif.wm.plan-generated-end-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.plan-generated-end :as end]))

;; CertainSquare.sq and built, CascadeBuildGeneratedEndCompare.lean:48–73.
(def certain {:unit {:needs #{} :yields #{:unit} :in-effect 1}})
(def noop [#{}])
(def fire [#{:unit}])

(deftest certain-square-weights-and-rows
  (is (= {noop 1/2 fire 1/2} (end/generated-weights certain #{:unit} #{} 1)))
  (is (= {noop 1} (end/generated-weights certain #{} #{} 1)))
  (is (= {#{} 1} (end/end-row certain #{} #{} 1)))
  (is (= {#{} 1/2 #{:unit} 1/2} (end/end-row certain #{:unit} #{} 1)))
  (is (= {#{:held} 1} (end/end-row certain #{} #{:held} 2)))
  (is (= {noop 1 fire 0} (end/generated-weights certain #{:unit} #{:unit} 1))))

(def chain {:a {:needs #{} :yields #{:x :z} :in-effect 1}
            :m {:needs #{:x :missing} :yields #{:y :w} :in-effect 1}
            :b {:needs #{:y} :yields #{:done} :in-effect 1}})

(deftest ordered-guarded-pair
  (let [squares (assoc-in chain [:b :needs] #{:x})]
    (is (= #{:b} (end/enabled-frontier squares #{:a :b} #{:x})))
    (is (= {#{:x :done} 1} (end/cascade-step-row squares #{:a :b} #{:x})))
    ;; Each singleton policy acts on its own unit, even on this partial.
    (is (= {#{:x} 1/3 #{:x :z} 1/3 #{:x :done} 1/3}
           (end/end-row squares #{:a :b} #{:x} 1)))
    (is (= #{:a} (end/enabled-frontier squares #{:a} #{:x})))
    (is (= #{:a} (end/enabled-frontier squares #{:a :b} #{})))))

(deftest reach-through-unguarded-middle
  (let [state #{:x :y}]
    (is (= #{} (end/enabled-frontier chain #{:m} state)))
    (is (= #{:a :b} (end/enabled-frontier chain #{:a :b} state)))
    (is (= #{:b} (end/enabled-frontier chain #{:a :m :b} state)))
    (is (= {#{:x :y :done} 1} (end/cascade-step-row chain #{:a :m :b} state)))
    (is (= #{:a} (end/enabled-frontier chain #{:a :m :b} #{})))))

(deftest guard-and-cycles
  (let [squares (assoc-in chain [:a :spoiled-by] #{:stop})
        cycle (assoc-in chain [:a :needs] #{:done})]
    (is (= #{} (end/enabled-frontier squares #{:a} #{:stop})))
    (is (= #{} (end/enabled-frontier squares #{:a} #{:x :z})))
    (is (= #{} (end/enabled-frontier cycle #{:a :m :b} #{:x :y :done})))
    (is (= #{:a} (end/enabled-frontier cycle #{:a :m} #{:done})))))

(def stochastic {:a {:needs #{} :yields #{:x} :in-effect 1/2}
                 :b {:needs #{:x} :yields #{:y} :in-effect 1}})

(deftest failure-before-later-step
  (let [weights (end/generated-weights stochastic #{:a :b} #{} 2)]
    (is (= 16 (count weights)))
    (is (= {[#{} #{}] 1/4 [#{:a} #{}] 1/4 [#{} #{:a}] 1/4 [#{:a} #{:b}] 1/4}
           (into {} (filter (comp pos? val)) weights)))
    (is (= {#{} 5/8 #{:x} 1/4 #{:x :y} 1/8}
           (end/end-row stochastic #{:a :b} #{} 2)))))

(deftest coincident-finishes
  (let [squares (assoc stochastic :b {:needs #{} :yields #{:x} :in-effect 1/3})]
    (is (= {#{} 1/3 #{:x} 2/3} (end/cascade-step-row squares #{:a :b} #{})))
    (is (= {#{} 1} (end/cascade-step-row (assoc-in squares [:a :in-effect] 0) #{:a} #{})))))

(deftest normalized-exact-rows
  (doseq [start [#{} #{:x} #{:y} #{:x :y}]
          partial [#{} #{:a} #{:b} #{:a :b}]
          t1 [1 2]]
    (let [row (end/end-row stochastic partial start t1)]
      (is (= 1 (reduce + (vals row))))
      (is (every? #(and (or (integer? %) (ratio? %)) (<= 0 %)) (vals row))))))

(deftest refused-inputs
  (doseq [theta [nil -1/2 3/2 0.5 1.0]]
    (let [bad (assoc-in certain [:unit :in-effect] theta)
          refusal {:status :refused :reason :invalid-theta :square :unit}]
      (is (= refusal (end/cascade-step-row bad #{:unit} #{})))
      (is (= refusal (end/end-row bad #{:unit} #{} 1)))))
  (doseq [t1 [0 -1 1/2]]
    (is (= {:status :refused :reason :invalid-horizon}
           (end/generated-weights certain #{:unit} #{} t1)
           (end/end-row certain #{:unit} #{} t1)))))
