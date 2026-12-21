(ns futon2.aif.generic.trial
  "Generic trial facade over futon2.aif.generic.model.

  Mirrors Trial, TurnOutput, beliefUnder, stepFreeEnergy/freeEnergy,
  expectedFreeEnergy, policyPosterior, policyPrior and precisionError
  (DarkTower/AIF/Turn.lean:300-475), Received
  (DarkTower/AIF/Received.lean:72), and TrialRecord/TrialRecord.Valid
  (DarkTower/AIF/RunRecord.lean:386 and :426).

  This namespace deliberately depends only on the generic tree. Missing
  arithmetic is returned as typed refusals with its Lean obligation."
  (:require [futon2.aif.generic.model :as model]))

(def missing-pieces
  [{:piece :belief-conditioning
    :lean "DarkTower.AIF.Turn.bayesUpdate"
    :extraction-candidate "futon2.aif.exact-belief-core/condition-predicted"
    :detail "The existing function conditions an already B-pushed belief, but is outside the generic tree."}
   {:piece :policy-rollout
    :lean "DarkTower.WarMachine.PolicyRollout.rolloutState/predictedOutcome"
    :detail "Generic B push and multi-step A/B rollout are not implemented in the generic tree."}
   {:piece :expected-free-energy
    :lean "DarkTower.AIF.Trial.expectedFreeEnergy"
    :detail "Generic categorical risk + ambiguity - novelty is not implemented."}
   {:piece :policy-precision
    :lean "DarkTower.AIF.Trial.precisionError/PrecisionSettled"
    :extraction-candidate "futon2.aif.policy-precision/converge-beta"
    :detail "The matching arithmetic is outside the generic tree."}
   {:piece :policy-posterior
    :lean "DarkTower.AIF.Trial.policyPosterior/policyPrior"
    :extraction-candidate "futon2.aif.task-posterior/posterior"
    :detail "The existing row schema is domain-specific and is not imported."}
   {:piece :learning
    :lean "DarkTower.AIF.Concentrations.learnSoft/learn"
    :detail "Generic A/B/C/D/E count learning is not implemented."}
   {:piece :record-validity
    :lean "DarkTower.AIF.TrialRecord.Valid"
    :detail "The numerical step, rollout, posterior, learning and carry clauses cannot yet be certified."}])

(defn- refusal [reason piece & [extra]]
  (merge {:status :refused
          :reason reason
          :piece piece
          :lean (:lean (first (filter #(= piece (:piece %)) missing-pieces)))}
         extra))

(defn missing-piece-refusal
  "Return the canonical typed refusal for PIECE, or an unknown-piece refusal."
  [piece]
  (if-let [entry (first (filter #(= piece (:piece %)) missing-pieces))]
    {:status :refused
     :reason :generic-kernel-unavailable
     :piece piece
     :lean (:lean entry)
     :detail (:detail entry)}
    {:status :refused :reason :unknown-missing-piece :piece piece}))

(defn- policies [actions horizon]
  (if (zero? horizon)
    [[]]
    (for [prefix (policies actions (dec horizon))
          action actions]
      (conj (vec prefix) action))))

(defn- empty-record [{:keys [D E horizon]}]
  {:stop nil
   :step (vec (repeat (inc horizon) nil))
   :rcv (vec (repeat (inc horizon) nil))
   :smoothed (vec (repeat (inc horizon) nil))
   :etaA nil :etaC nil :etaE nil
   :omegaA nil :omegaC nil :omegaD nil :omegaE nil
   :testValue (vec (repeat (inc horizon) nil))
   :testBound nil
   :wholeCounts nil
   :dBefore D :dAfter nil
   :eBefore E :eAfter nil
   :dHanded nil})

(defn begin
  "Create a generic trial state. MODEL may be raw input or make-model output."
  [input]
  (let [validated (if (= :ok (:status input)) input (model/make-model input))]
    (if (= :refused (:status validated))
      validated
      (let [ps (vec (policies (:actions validated) (:horizon validated)))]
        {:status :ok
         :phase :active
         :t 0
         :model validated
         :policies ps
         :beliefs (vec (repeat (count ps) (:D validated)))
         :record (empty-record validated)}))))

(defn step
  "Attempt one generic turn. Until the missing generic kernels are supplied,
  returns a typed refusal and leaves STATE unchanged. `Received.nothing` is
  recognized as requiring no A/C observation, but action selection still
  requires the missing A/B rollout and G (Received.lean:40-50)."
  [state received]
  (cond
    (not (= :active (:phase state)))
    {:status :refused :reason :trial-not-active :state state}

    (not (model/received? received))
    {:status :refused :reason :invalid-received :detail received :state state}

    (= :said (:kind received))
    (refusal :generic-kernel-unavailable :belief-conditioning
             {:state state :received received})

    (= :could-not-say (:kind received))
    {:status :refused
     :reason :could-not-say-unmodeled
     :piece :belief-conditioning
     :lean "DarkTower.AIF.Received.couldNotSay/softLikelihood_couldNotSay"
     :detail "The model must expose the explicit Option-O likelihood row; none is invented."
     :state state}

    :else
    (refusal :generic-kernel-unavailable :policy-rollout
             {:state state :received received
              :detail "Nothing adds no A/C count, but an action still requires rollout and G."})))

(def required-record-keys
  #{:stop :step :rcv :smoothed :etaA :etaC :etaE
    :omegaA :omegaC :omegaD :omegaE :testValue :testBound :wholeCounts
    :dBefore :dAfter :eBefore :eAfter :dHanded})

(defn- structural-record-errors [record]
  (let [missing (remove #(contains? record %) required-record-keys)
        lengths (keep #(when (vector? (get record %)) (count (get record %)))
                      [:step :rcv :smoothed :testValue])]
    (cond-> []
      (seq missing) (conj {:clause :fields :missing (vec missing)})
      (and (seq lengths) (not (apply = lengths)))
      (conj {:clause :finite-index-shape :lengths (vec lengths)})
      (not (vector? (:dBefore record)))
      (conj {:clause :d-before :value (:dBefore record)})
      (not (vector? (:eBefore record)))
      (conj {:clause :e-before :value (:eBefore record)}))))

(defn check-record
  "Check the structural TrialRecord clauses presently available. Returns
  :invalid-record for a failed structural clause, and otherwise refuses
  :record-validation-incomplete with the unproved TrialRecord.Valid clauses.
  It never silently treats unchecked clauses as true."
  [record]
  (let [errors (if (map? record)
                 (structural-record-errors record)
                 [{:clause :record-map :value record}])]
    (if (seq errors)
      {:status :refused :reason :invalid-record :errors errors}
      (refusal :record-validation-incomplete :record-validity
               {:checked [:fields :finite-index-shape :d-before :e-before]
                :unchecked [:step-valid :received-chain :smoothed-beliefs
                            :free-energy :expected-free-energy :posterior
                            :precision :selected-action :learning :carry]}))))

(defn finish
  "Stop a trial and return its current record. Learning is required by the
  generic contract but unavailable, so the record accompanies a typed refusal."
  [state]
  (if-not (= :active (:phase state))
    {:status :refused :reason :trial-not-active :state state}
    (let [record (assoc (:record state) :stop (:t state))]
      (refusal :generic-learning-unavailable :learning
               {:record record
                :state (assoc state :phase :stopped :record record)}))))
