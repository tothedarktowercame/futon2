(ns futon2.aif.generic.trial-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.trial :as trial]))

(def small-model
  {:states [:s0 :s1]
   :observations [:o0 :o1]
   :actions [:u0 :u1]
   :A [[0.8 0.2] [0.1 0.9]]
   :B [[[0.9 0.1] [0.2 0.8]]
       [[0.1 0.9] [0.8 0.2]]]
   :D [0.6 0.4]
   :C [[0.5 0.5] [0.4 0.6] [0.2 0.8]]
   :preference-extension :repeat-last
   :E {:policies [[0 0] [0 1] [1 0] [1 1]]
       :weights [1.0 1.0 1.0 1.0]}
   :beta-prior 1.0
   :horizon 2})

(deftest begin-constructs-finite-trial-and-record
  (let [state (trial/begin small-model)]
    (is (= :ok (:status state)))
    (is (= 4 (count (:policies state))))
    (is (= (model/enumerate-policies (:actions small-model) (:horizon small-model))
           (:policies state)))
    (is (every? #(= [0.6 0.4] %) (:beliefs state)))
    (is (= trial/required-record-keys (set (keys (:record state)))))
    (is (= 3 (count (get-in state [:record :step]))))))

(deftest step-refuses-missing-generic-pieces
  (let [state (trial/begin small-model)]
    (testing "nothing does not invent an observation or action"
      (let [result (trial/step state (model/received :nothing))]
        (is (= :generic-kernel-unavailable (:reason result)))
        (is (= :policy-rollout (:piece result)))
        (is (= state (:state result)))))
    (testing "said needs the generic conditioning extraction"
      (let [result (trial/step state (model/received :said :o0))]
        (is (= :generic-kernel-unavailable (:reason result)))
        (is (= :belief-conditioning (:piece result)))))
    (testing "could-not-say needs its explicit likelihood row"
      (is (= :could-not-say-unmodeled
             (:reason (trial/step state (model/received :could-not-say))))))))

(deftest every-missing-piece-is-typed-and-cited
  (is (= #{:belief-conditioning :policy-rollout :expected-free-energy
           :policy-precision :policy-posterior :learning :record-validity}
         (set (map :piece trial/missing-pieces))))
  (is (every? #(and (keyword? (:piece %)) (string? (:lean %)))
              trial/missing-pieces))
  (doseq [{:keys [piece lean]} trial/missing-pieces]
    (let [result (trial/missing-piece-refusal piece)]
      (is (= :refused (:status result)))
      (is (= :generic-kernel-unavailable (:reason result)))
      (is (= piece (:piece result)))
      (is (= lean (:lean result)))))
  (is (= :unknown-missing-piece
         (:reason (trial/missing-piece-refusal :not-declared)))))

(deftest finish-emits-record-with-learning-refusal
  (let [result (trial/finish (trial/begin small-model))]
    (is (= :generic-learning-unavailable (:reason result)))
    (is (= :learning (:piece result)))
    (is (= 0 (get-in result [:record :stop])))
    (is (= :stopped (get-in result [:state :phase])))))

(deftest check-record-separates-malformed-from-unproved
  (let [record (:record (trial/begin small-model))
        checked (trial/check-record record)]
    (is (= :record-validation-incomplete (:reason checked)))
    (is (= :record-validity (:piece checked)))
    (is (seq (:unchecked checked))))
  (let [bad (update (:record (trial/begin small-model)) :rcv pop)
        checked (trial/check-record bad)]
    (is (= :invalid-record (:reason checked)))
    (is (= :finite-index-shape (-> checked :errors first :clause)))))

(defn- forbidden-dependency? [sym]
  (let [s (str sym)]
    (and (.startsWith s "futon2.aif.")
         (not (.startsWith s "futon2.aif.generic.")))))

(deftest trial-requires-only-the-generic-tree
  (let [direct (map ns-name (vals (ns-aliases 'futon2.aif.generic.trial)))]
    (is (not-any? forbidden-dependency? direct))
    (is (= #{'futon2.aif.generic.model} (set direct)))))
