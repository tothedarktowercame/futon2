(ns futon2.aif.generic.run-record-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.run-record :as run-record]
            [futon2.aif.generic.rollout-record-test :as fixture]
            [futon2.aif.generic.trial :as trial]))

(def observations
  [(model/received :said 0) (model/received :said 1) (model/received :said 0)])

(defn- run-state [mdl received]
  (reduce (fn [state observation]
            (:state (trial/step 8 state observation)))
          (trial/begin (assoc mdl :record-options {:n 64 :fuel 8})) received))

(defn- finished [mdl received]
  (trial/finish (run-state mdl received)))

(defn- brute-paths [length]
  (loop [left length paths [[]]]
    (if (= left 0) paths
        (recur (dec left)
               (vec (mapcat (fn [path] [(conj path 0) (conj path 1)]) paths))))))

(defn- brute-weight [mdl policy received path]
  (reduce (fn [weight t]
            (let [state (get path t)
                  observation (get received t)
                  likelihood (if (= :nothing (:kind observation)) 1
                                 (get-in mdl [:A state (:value observation)]))]
              (* weight likelihood
                 (if (= t 0) (get (:D mdl) state)
                     (get-in mdl [:B (get policy (dec t))
                                  (get path (dec t)) state])))))
          1 (range (count path))))

(defn- brute-policy-marginal [mdl policy received stop t]
  (let [paths (brute-paths (inc stop))
        weights (mapv (fn [path] (brute-weight mdl policy received path)) paths)
        total (reduce + 0 weights)]
    (mapv (fn [state]
            (/ (reduce (fn [mass index]
                         (if (= state (get (get paths index) t))
                           (+ mass (get weights index)) mass))
                       0 (range (count paths))) total)) [0 1])))

(defn- brute-smoothed [record mdl received t]
  (let [stop (:stop record)
        policies (get-in record [:step stop :policy])
        posterior (get-in record [:step stop :posterior])]
    (mapv (fn [state]
            (reduce (fn [mass policy-index]
                      (+ mass (* (get posterior policy-index)
                                 (get (brute-policy-marginal
                                       mdl (get policies policy-index)
                                       received stop t) state))))
                    0 (range (count policies)))) [0 1])))

(deftest full-run-passes-at-derived-delta-only
  (let [result (finished fixture/switching-model observations)
        record (:record result)
        below (assoc record :delta (* (:delta record) 999/1000))]
    (is (= 2 (:stop record)))
    (is (= [true true true] (mapv some? (:step record))))
    (is (= :valid (get-in result [:verdict :run])))
    (is (= :valid (:run (trial/check-record record))))
    (is (= :invalid (:run (run-record/check-run-valid below))))
    (is (every? (fn [step]
                  (let [checked (run-record/check-model step)]
                    (and (:valid checked) (= 0 (:delta checked)))))
                (filterv some? (:step record))))
    (is (= {:status :missing :reason :learning-not-implemented} (:etaA record)))
    (is (= :unchecked (get-in result [:verdict :counts])))))

(deftest engine-stops-at-first-crossing
  (testing "certain initial state stops at step zero"
    (let [input (assoc fixture/switching-model
                       :stop-test {:statistic :estimate-uncertainty :bound 0}
                       :record-options {:n 64 :fuel 8})
          first-state (:state (trial/step 8 (trial/begin input) (first observations)))
          result (trial/finish first-state)]
      (is (= :stopped-by-test (:phase first-state)))
      (is (= 0 (:stop first-state)))
      (is (nil? (get-in result [:record :step 0 :action])))
      (is (nil? (get-in result [:record :step 0 :handedDown])))
      (is (= [true false false] (mapv some? (get-in result [:record :step]))))
      (is (= :valid (get-in result [:verdict :run])))))
  (testing "noisy stay action crosses at step one"
    (let [chi 1040445518641/58508839035402
          mdl (assoc fixture/switching-model
                     :D [1/2 1/2]
                     :B [[[1 0] [0 1]] [[9/10 1/10] [1/10 9/10]]]
                     :stop-test {:statistic :estimate-uncertainty :bound chi}
                     :record-options {:n 64 :fuel 8})
          first-state (:state (trial/step 8 (trial/begin mdl) (first observations)))
          second-state (:state (trial/step 8 first-state (first observations)))
          result (trial/finish second-state)]
      (is (= 1/10 (first (get-in result [:record :testValue]))))
      (is (= chi (second (get-in result [:record :testValue]))))
      (is (= 1 (:stop second-state)))
      (is (= :stopped-by-test (:phase second-state)))
      (is (= [true true false] (mapv some? (get-in result [:record :step]))))
      (is (nil? (get-in result [:record :step 1 :action])))
      (is (= :trial-stopped (:reason (trial/step 8 second-state (first observations)))))
      (is (= :valid (get-in result [:verdict :run])))
      (let [lower (assoc-in mdl [:stop-test :bound] (- chi 1/1000000000000000000000000000000))
            after-two (run-state lower [(first observations) (first observations)])]
        (is (= :active (:phase after-two)))))))

(deftest smoothing-is-exact-and-stop-equals-estimate
  (let [record (:record (finished fixture/switching-model observations))]
    (is (= (get-in record [:step 2 :stateEstimate]) (get-in record [:smoothed 2])))
    (is (every? #(= 1 (reduce + 0 %)) (filterv some? (:smoothed record))))
    (is (= (brute-smoothed record fixture/switching-model observations 0)
           (get-in record [:smoothed 0])))
    (is (= (brute-smoothed record fixture/switching-model observations 1)
           (get-in record [:smoothed 1])))))

(deftest indeterminate-step-prevents-a-run-record
  (let [received (model/received :said 0)
        state (:state (trial/step 8 (trial/begin fixture/symmetric-action-model) received))
        result (trial/finish state)]
    (is (= :indeterminate (:status result)))
    (is (= :action-masses-overlap (:reason result)))
    (is (not (contains? result :record)))))

(deftest run-bad-cases-name-their-clause
  (let [record (:record (finished fixture/switching-model observations))
        delta (:delta record)]
    (testing "stop smoothing"
      (let [bad (update-in record [:smoothed 2 0] + (* 2 delta))]
        (is (some #(= :smoothed_stop (:part %))
                  (:errors (run-record/check-run-valid bad))))))
    (testing "exact F chain"
      (let [bad (update-in record [:step 1 :FBefore 0]
                           + 1/1000000000000000000000000000000)]
        (is (some #(= :chain_F (:part %))
                  (:errors (run-record/check-run-valid bad))))))
    (testing "step after stop"
      (let [bad (assoc record :stop 1)]
        (is (some #(= :step_iff (:part %))
                  (:errors (run-record/check-run-valid bad))))))
    (testing "test met before stop"
      (let [bad (assoc-in record [:testValue 0] -2)]
        (is (some #(= :test_not_before (:part %))
                  (:errors (run-record/check-run-valid bad))))))))

(deftest stop-estimate-and-trust-boundary-smoothing
  (let [record (:record (finished fixture/switching-model observations))
        delta (:delta record)]
    (testing "QAtStop estimate conjunct: estimate moved off the posterior mixture
              (smoothed moved with it, so smoothed_stop alone cannot catch it)"
      (let [shift (fn [v] (-> v (update 0 + (* 2 delta)) (update 1 - (* 2 delta))))
            bad (-> record
                    (update-in [:step 2 :stateEstimate] shift)
                    (update-in [:smoothed 2] shift))
            parts (set (map :part (:errors (run-record/check-run-valid bad))))]
        (is (contains? parts :atStop/estimate))
        (is (not (contains? parts :smoothed_stop)))))
    (testing "filtered belief stored as an earlier smoothed value: inside Lean's
              declared trust boundary (RunRecord.lean:150-160), so the run check
              accepts it, but it is not the smoothed value and brute force says so"
      (let [filtered (get-in record [:step 1 :stateEstimate])
            bad (assoc-in record [:smoothed 1] filtered)]
        (is (not= filtered (get-in record [:smoothed 1])))
        (is (= :valid (:run (run-record/check-run-valid bad))))
        (is (not= (brute-smoothed bad fixture/switching-model observations 1)
                  (get-in bad [:smoothed 1])))))))
