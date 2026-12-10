(ns futon2.aif.condition-on-class-test
  "R14 piece 5a: observation-model/condition-on-class, the posterior over
  states given one observed terminal ending class under the class-emission
  model's A.  Hand posteriors are exact rationals."
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.cascade-shape-g :as shape]
            [futon2.aif.observation-model :as om]
            [futon2.aif.task-learning :as task-learning]))

(def done [:T :can-begin])
(def s-done #{done :x})
(def s-done-2 #{done})
(def s-none #{:x})
(def s-none-2 #{})

(defn- model
  ([] (model nil))
  ([a-counts]
   (shape/class-emission-model :T #{done :x} #{done} 3 :focused
                               {:status :synthetic :source "piece 5a test"}
                               shape/terminal-class-preference a-counts)))

(defn- refusal [f]
  (try (f) nil (catch clojure.lang.ExceptionInfo e (ex-data e))))

(deftest one-hot-point-mass-confirmed-is-unchanged
  (doseq [[b o] [[{s-done 1} :focused] [{s-none 1} :stop-the-line]]]
    (let [r (om/condition-on-class (model) b :T o)]
      (is (= :conditioned (:status r)))
      (is (= b (:posterior r)))
      (is (= 1 (:evidence r)))
      (is (= :one-hot-synthetic (:a-source r))))))

(deftest one-hot-keeps-exactly-the-states-of-the-observed-class
  (let [b {s-done 1/8 s-done-2 1/8 s-none 1/4 s-none-2 1/2}
        focused (om/condition-on-class (model) b :T :focused)
        stopped (om/condition-on-class (model) b :T :stop-the-line)]
    (testing "observed :focused: the two can-begin states, renormalised from 1/8 + 1/8"
      (is (= {s-done 1/2 s-done-2 1/2} (:posterior focused)))
      (is (= 1/4 (:evidence focused))))
    (testing "observed :stop-the-line: the two states without acceptance, 1/4 : 1/2"
      (is (= {s-none 1/3 s-none-2 2/3} (:posterior stopped)))
      (is (= 3/4 (:evidence stopped))))
    (is (every? ratio? (vals (:posterior stopped))))))

(deftest learned-a-reweights-by-hand
  (testing "seed A (a-kappa 1, a-seed 1/10): P(o|s) = 11/14 on the state's own class, 1/14 off it"
    (let [a (task-learning/initial-a {:a-kappa 1 :a-seed 1/10})
          b {s-done 1/3 s-none 2/3}
          r (om/condition-on-class (model a) b :T :focused)]
      (is (= 11/14 (get (task-learning/a-likelihood a :focused) :focused)))
      (is (= 1/14 (get (task-learning/a-likelihood a :stop-the-line) :focused)))
      ;; hand: (1/3 * 11/14) : (2/3 * 1/14) = 11/42 : 2/42 -> 11/13, 2/13
      (is (= {s-done 11/13 s-none 2/13} (:posterior r)))
      (is (= 13/42 (:evidence r)))
      (is (= :learned (:a-source r)))))
  (testing "asymmetric learned A: P(o|s) is the column of the state's class, A(o|c(s)), not the row"
    (let [a {:focused {:focused 3 :related 1 :unrelated 1 :stop-the-line 1}
             :related {:focused 1 :related 1 :unrelated 1 :stop-the-line 1}
             :unrelated {:focused 1 :related 1 :unrelated 1 :stop-the-line 1}
             :stop-the-line {:focused 2 :related 1 :unrelated 1 :stop-the-line 4}}
          b {s-done 1/3 s-none 2/3}
          r (om/condition-on-class (model a) b :T :focused)]
      ;; P(focused|done) = 3/6, P(focused|none) = 2/8:
      ;; 1/3 * 1/2 = 1/6 and 2/3 * 1/4 = 1/6 -> 1/2, 1/2.
      ;; Swapping rows and columns would give 1/6 : 1/9 -> 3/5, 2/5.
      (is (= {s-done 1/2 s-none 1/2} (:posterior r)))
      (is (= 1/3 (:evidence r))))))

(deftest missed-prediction-keeps-the-forward-belief
  (let [b {s-none 1/4 s-none-2 3/4}
        r (om/condition-on-class (model) b :T :focused)]
    (is (= :prediction-missed (:status r)))
    (is (= b (:posterior r)))
    (is (= :spm-log (:log-floor r)))
    (is (= 0 (:evidence r))))
  (testing "a class the one-hot model never emits for this target"
    (is (= :prediction-missed
           (:status (om/condition-on-class (model) {s-done 1} :T :related))))))

(deftest refusals-are-typed
  (let [b {s-done 1}]
    (is (= {:status :refused :kind :ending-not-terminal}
           (select-keys (refusal #(om/condition-on-class (model) b :T :ending/not-yet-evaluated))
                        [:status :kind])))
    (is (= :ending-not-terminal
           (:kind (refusal #(om/condition-on-class (model) b :T :bogus)))))
    (is (= :missing-scoring-target
           (:kind (refusal #(om/condition-on-class (model) b nil :focused)))))
    (is (= :invalid-state-belief
           (:kind (refusal #(om/condition-on-class (model) {s-done 1/2} :T :focused)))))
    (is (= :not-class-emission-model
           (:kind (refusal #(om/condition-on-class {:kind :token} b :T :focused)))))))
