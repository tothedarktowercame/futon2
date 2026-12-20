(ns futon2.aif.enacted-step-test
  "PROOF-wm-works ⟨1⟩6: the record names the action the machine would
  actually take. The marginal's key stays the chain head (the law's and
  tie-break's identity); :enacted-steps records the first-enabled step
  alongside it, each labelled."
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.policy :as policy]))

(def t "M-live-shaped-enactment-fixture")

(defn- reference-action [which]
  ;; A live-shaped candidate: its tokens are qualified by the current mission
  ;; target and its order is a constructor result, not a declared-target file.
  (let [first-step {:id :aif/declare-the-conditioning
                    :guard {:clauses [{:present #{[t :admission/task-stated]}
                                       :absent #{[t :repair/split-declared-valid]}}]}
                    :produces #{[t :repair/split-declared-valid]}}
        second-step {:id :aif/measurement-window-hygiene
                     :guard {:clauses [{:present #{[t :repair/split-declared-valid]}
                                        :absent #{[t :repair/held-out-observations-collected]}}]}
                     :produces #{[t :repair/held-out-observations-collected]}}]
    {:kind :cascade-candidate :id which :target t
     :source-fixture {:kind :live-mission-projection}
     :precedence (if (= which :C1) [first-step] [first-step second-step])}))

(deftest head-is-the-marginal-key-and-stays-so
  ;; the existing key is the chain head — unchanged by this work
  (let [a (reference-action :C2)
        head (@#'policy/cascade-first-action a)]
    (is (= :aif/declare-the-conditioning (:id head)))))

(deftest enacted-step-moves-down-the-chain
  ;; with split-declared-valid PRESENT in the state, the head's guard
  ;; (forbids it) fails and the enacted step is the second limb
  (let [a (reference-action :C2)
        state-with #{[t :admission/task-stated] [t :repair/split-declared-valid]}
        state-without #{[t :admission/task-stated]}]
    (is (= :aif/measurement-window-hygiene (policy/enacted-step-of a state-with))
        "head completed: the next limb is the enacted step")
    (is (= :aif/declare-the-conditioning (policy/enacted-step-of a state-without))
        "head not completed: the head IS the enacted step")))

(deftest enacted-steps-recorded-on-the-selection-law
  ;; the decision record carries :enacted-steps keyed by the chain head,
  ;; alongside (never replacing) :softmax-weights
  (let [c2 (reference-action :C2)
        c1 (reference-action :C1)
        ranked [{:action c1 :controller-score 2.99}
                {:action c2 :controller-score 0.59
                 :prediction {:initial-belief {#{[t :admission/task-stated]
                                                [t :repair/split-declared-valid]} 1}}}]
        decision (policy/select-action-cascades
                  ranked
                  {:beta 1
                   ;; no habit file: cold-start neutral for both
                   :cascade-habit-path "/tmp/nonexistent-habit.edn"})]
    (is (map? decision) (pr-str decision))
    (is (contains? (get-in decision [:selection-law]) :enacted-steps)
        "the selection law records the enacted steps")
    (is (= :aif/measurement-window-hygiene
           (get-in decision [:selection-law :enacted-steps :aif/declare-the-conditioning]))
        (pr-str (get-in decision [:selection-law :enacted-steps])))
    ;; the record's key is unchanged: the chain head
    (is (contains? (get-in decision [:selection-law :softmax-weights])
                   (first (:precedence c2))))))

;; Typed absences (claude-10, 2026-09-25; fad94c89 found the nils): the step
;; is an id, or a reason there is none, never nil standing in for one.
(deftest no-step-is-a-typed-absence-never-nil
  (let [a (reference-action :C2)]
    (is (= {:absent :no-scoring-belief} (policy/enacted-step-of a nil))
        "the entry carried no prediction belief")
    (is (nil? (policy/enacted-step-of {:kind :cascade-candidate :precedence []} #{}))
        "no precedence: not a row, no step")))

(deftest a-belief-enabling-exactly-one-pattern-records-that-step
  ;; the bad case: a real step must not be turned into an absence
  (let [p {:id :p/only :guard {:status :interpreted
                               :clauses [{:status :interpreted :present #{:x} :absent #{:y}}]}
           :produces #{:y}}
        a {:kind :cascade-candidate :id :one :precedence [p]}]
    (is (= :p/only (policy/enacted-step-of a #{:x})))
    (is (= {:absent :no-enabled-step} (policy/enacted-step-of a #{})))))

