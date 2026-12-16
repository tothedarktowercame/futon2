(ns futon2.aif.wm-layer-trial-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm-layer-trial :as trial]))

(def input
  {:role :cascade-construction
   :trial-id "planning/run-1"
   :roster-pin "sha256:planning-roster"
   :beta 1.0
   :counts {:cascade-a 3 :cascade-b 1}
   :witness {:source-pin "sha256:planning-observation" :observation :ready}
   :candidates [{:id :cascade-a :habit 3 :f 0.1 :g 0.2}
                {:id :cascade-b :habit 1 :f 0.4 :g 0.8}]})

(deftest finite-trial-computes-and-pins-the-selection
  (let [receipt (trial/produce input)]
    (is (= trial/schema (:schema receipt)))
    (is (= :cascade-construction (:role receipt)))
    (is (= [:cascade-a :cascade-b] (:candidate-ids receipt)))
    (is (= :cascade-a (:selected receipt)))
    (is (> (get-in receipt [:posterior :cascade-a])
           (get-in receipt [:posterior :cascade-b])))
    (doseq [k [:counts-pin :temperature-pin :witness-pin]]
      (is (re-matches #"[0-9a-f]{64}" (get receipt k))))))

(deftest missing-source-fields-refuse-instead-of-defaulting
  (doseq [[label bad reason]
          [[:roster (dissoc input :roster-pin) :roster-pin-absent]
           [:counts (dissoc input :counts) :counts-absent]
           [:witness (assoc input :witness {:observation :ready}) :witness-unpinned]
           [:temperature (dissoc input :beta) :invalid-temperature]
           [:score (update input :candidates #(update-in % [0] dissoc :g))
            :score-field-absent]]]
    (testing (name label)
      (let [failure (try (trial/produce bad) nil
                         (catch clojure.lang.ExceptionInfo e e))
            data (ex-data failure)]
        (is failure)
        (if (= :wm-layer-trial/refused (:kind data))
          (is (= reason (:reason data)))
          (is (= reason (get-in data [:refusal :kind]))))))))

(deftest tied-posterior-refuses
  (let [tied (assoc input
                    :counts {:cascade-a 1 :cascade-b 1}
                    :candidates [{:id :cascade-a :habit 1 :f 0 :g 0}
                                 {:id :cascade-b :habit 1 :f 0 :g 0}])
        failure (try (trial/produce tied) nil
                     (catch clojure.lang.ExceptionInfo e e))]
    (is (= :posterior-tie (:reason (ex-data failure))))))

(def retained-task-input
  {:trial-id "run/run-1"
   :roster-pin "sha256:task-roster"
   :witness {:source-pin "sha256:preselection-carrier"}
   :policy-posterior
   {:rule :da-costa-2020-eq-11
    :beta 0.75
    :e-counts-effective {:policy-a 3.0 :policy-b 1.0 :stopping 1.0}
    :action {:task "M-a" :mass 0.7 :masses {"M-a" 0.7 "M-b" 0.2 :stop 0.1}}}})

(deftest retained-task-selection-preserves-live-posterior
  (let [receipt (trial/retain-task-selection retained-task-input)]
    (is (= trial/schema (:schema receipt)))
    (is (= :task-selection (:role receipt)))
    (is (= :da-costa-2020-eq-11 (:selection-law receipt)))
    (is (= ["M-a" "M-b" :stop] (:candidate-ids receipt)))
    (is (= "M-a" (:selected receipt)))
    (is (= {"M-a" 0.7 "M-b" 0.2 :stop 0.1} (:posterior receipt)))
    (doseq [k [:counts-pin :temperature-pin :witness-pin]]
      (is (re-matches #"[0-9a-f]{64}" (get receipt k))))))

(deftest retained-task-selection-falsifiers
  (doseq [[label alter reason]
          [[:law #(assoc-in % [:policy-posterior :rule] :other-law)
            :selection-law-mismatch]
           [:winner #(assoc-in % [:policy-posterior :action :task] "M-b")
            :selected-task-not-unique-maximum]
           [:mass #(assoc-in % [:policy-posterior :action :masses "M-b"] 0.4)
            :posterior-not-normalized]
           [:counts #(assoc-in % [:policy-posterior :e-counts-effective] {})
            :counts-absent]
           [:witness #(assoc % :witness {}) :witness-unpinned]
           [:abstain #(assoc-in % [:policy-posterior :action]
                                {:abstain :tie :tasks ["M-a" "M-b"]
                                 :masses {"M-a" 0.5 "M-b" 0.5}})
            :task-selection-abstained]]]
    (testing (name label)
      (let [failure (try (trial/retain-task-selection (alter retained-task-input))
                         nil
                         (catch clojure.lang.ExceptionInfo e e))]
        (is (= reason (:reason (ex-data failure))))))))

(def cascade-a {:target "M-a" :policy-key "policy-a"
                :cascade-digest "cascade-digest-a"})
(def cascade-b {:target "M-a" :policy-key "policy-b"
                :cascade-digest "cascade-digest-b"})

(def retained-planning-input
  {:trial-id "planning/run-1"
   :roster-pin "sha256:planning-roster"
   :task "M-a"
   :task-trial {:selected "M-a"}
   :witness {:source-pin "sha256:task-trial"}
   :decision
   {:action cascade-a
    :beta {:value 0.75 :status :r20-computed}
    :selection-law {:applied :cascade-selection-posterior
                    :law :strict-G-minimum-over-prediction-classes
                    :posterior {cascade-a 0.4 cascade-b 0.6}}
    :selection-certificate
    {:candidates [{:id cascade-a :habit 2.0
                   :habit-provenance {:source :enactment-fold}}
                  {:id cascade-b :habit 3.0
                   :habit-provenance {:source :enactment-fold}}]
     :selected-canonical-cascade {:digest "cascade-digest-a"
                                  :nodes [{:id "p/a"}]}}}})

(deftest retained-planning-selection-preserves-strict-g-decision
  (let [receipt (trial/retain-planning-selection retained-planning-input)]
    (is (= :cascade-construction (:role receipt)))
    (is (= ["cascade-digest-a" "cascade-digest-b"] (:candidate-ids receipt)))
    (is (= "cascade-digest-a" (:selected receipt)))
    (is (= {"cascade-digest-a" 0.4 "cascade-digest-b" 0.6}
           (:posterior receipt)))
    (is (= :strict-G-minimum-over-prediction-classes (:selection-law receipt)))
    (doseq [k [:counts-pin :temperature-pin :witness-pin]]
      (is (re-matches #"[0-9a-f]{64}" (get receipt k))))))

(deftest retained-planning-selection-falsifiers
  (doseq [[label alter reason]
          [[:task #(assoc % :task "M-other") :planning-task-mismatch]
           [:target #(assoc-in % [:decision :action :target] "M-other")
            :selected-cascade-task-mismatch]
           [:law #(assoc-in % [:decision :selection-law :applied] :other-law)
            :selection-law-mismatch]
           [:roster #(update-in % [:decision :selection-certificate :candidates] pop)
            :certificate-roster-mismatch]
           [:identity #(assoc-in % [:decision :selection-certificate
                                    :selected-canonical-cascade :digest]
                                "forged")
            :selected-cascade-identity-mismatch]
           [:witness #(assoc % :witness {}) :witness-unpinned]]]
    (testing (name label)
      (let [failure (try (trial/retain-planning-selection
                          (alter retained-planning-input))
                         nil
                         (catch clojure.lang.ExceptionInfo e e))]
        (is (= reason (:reason (ex-data failure))))))))
