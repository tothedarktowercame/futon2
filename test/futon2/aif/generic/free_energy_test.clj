(ns futon2.aif.generic.free-energy-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.free-energy :as free-energy]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.transcendental :as transcendental]))

(def arithmetic-model
  {:states [:s0 :s1] :observations [:o0 :o1] :actions [:u0 :u1]
   :A [[9/10 1/10] [1/5 4/5]]
   :B [[[4/5 1/5] [1/10 9/10]]
       [[1/5 4/5] [9/10 1/10]]]
   :D [3/4 1/4]
   :C [[9/10 1/10] [9/10 1/10] [9/10 1/10]]
   :novelty [[0 0] [0 0]] :horizon 2 :preference-extension :repeat-last})

(defn- contains-with-margin? [interval reference]
  (let [margin (* 4.0 (Math/ulp reference))]
    (and (<= (double (:lo interval)) (+ reference margin))
         (>= (double (:hi interval)) (- reference margin)))))

(defn- vfe-double [lik prior q]
  (reduce + 0.0
          (map (fn [l p posterior]
                 (if (zero? posterior)
                   0.0
                   (* (double posterior)
                      (- (Math/log (double posterior))
                         (Math/log (* (double l) (double p)))))))
               lik prior q)))

(deftest exact-posterior-free-energy-is-negative-log-evidence
  (let [result (free-energy/variational-free-energy
                20 [9/10 1/5] [3/4 1/4] [27/29 2/29])
        reference (- (Math/log (/ 29.0 40.0)))]
    (is (contains-with-margin? result reference))
    (is (< (double (- (:hi result) (:lo result))) 1.0e-9))
    (is (contains-with-margin?
         result (vfe-double [9/10 1/5] [3/4 1/4] [27/29 2/29])))))

(deftest positive-posterior-on-zero-joint-is-top
  (is (= true (:top (free-energy/variational-free-energy
                     20 [1 0] [1/2 1/2] [1/2 1/2]))))
  (let [zero-evidence-model (assoc arithmetic-model :A [[1 0] [1 0]])
        observations [(model/received :said 1)]]
    (is (= true (:top (free-energy/step-free-energy
                       20 zero-evidence-model [0 0] observations 0))))))

(deftest rival-policies-have-disjoint-free-energy
  (let [observations [(model/received :said 0) (model/received :said 1)]
        left (free-energy/free-energy 20 arithmetic-model [0 0] observations 1)
        right (free-energy/free-energy 20 arithmetic-model [1 0] observations 1)]
    (is (not= :overlap (transcendental/interval-compare left right)))
    (is (= :gt (transcendental/interval-compare left right)))))

(deftest declared-reduction-nothing-has-exact-zero-free-energy
  (let [result (free-energy/step-free-energy
                20 arithmetic-model [0 0] [(model/received :nothing)] 0)]
    (is (= false (:top result)))
    (is (= [0 0] ((juxt :lo :hi) result)))
    (is (= :exact (:convergence result)))
    (is (= :declared-reduction (:provenance result)))
    (is (= :none (:lean-correspondence result)))))

(deftest declared-reduction-provenance-survives-summation
  (let [certified [(model/received :said 0) (model/received :said 1)]
        mixed [(model/received :said 0) (model/received :nothing)]]
    (is (nil? (:provenance (free-energy/free-energy 20 arithmetic-model [0 0] certified 1))))
    (is (nil? (:provenance (free-energy/step-free-energy 20 arithmetic-model [0 0] mixed 0))))
    (is (= :declared-reduction
           (:provenance (free-energy/free-energy 20 arithmetic-model [0 0] mixed 1))))))

(deftest free-energy-is-endpoint-wise-step-sum
  (let [observations [(model/received :said 0) (model/received :said 1)]
        step0 (free-energy/step-free-energy 20 arithmetic-model [0 0] observations 0)
        step1 (free-energy/step-free-energy 20 arithmetic-model [0 0] observations 1)
        total (free-energy/free-energy 20 arithmetic-model [0 0] observations 1)]
    (testing "the EReal sum is finite for this positive-support case"
      (is (= false (:top total))))
    (is (= (+ (:lo step0) (:lo step1)) (:lo total)))
    (is (= (+ (:hi step0) (:hi step1)) (:hi total)))
    (let [reference (+ (vfe-double [9/10 1/5] [3/4 1/4] [27/29 2/29])
                       (vfe-double [1/10 4/5] [109/145 36/145] [109/397 288/397]))]
      (is (contains-with-margin? total reference)))))

(deftest declared-reduction-yields-to-top-on-nil-belief
  ;; Lean's stepFreeEnergy is top wherever beliefUnder is none. With
  ;; A = [[1 0] [1 0]] the observation 1 is impossible, so the belief is nil
  ;; from step 0 on, and the later nothing step is top, not exact zero.
  (let [m (assoc arithmetic-model :A [[1 0] [1 0]])
        observations [(model/received :said 1) (model/received :nothing)]]
    (is (= true (:top (free-energy/step-free-energy 20 m [0 0] observations 1))))))
