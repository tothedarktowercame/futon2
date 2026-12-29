(ns futon2.aif.wm.plan-prediction
  "Read the upper prediction at a reached turn and pass it to K57."
  (:require [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.rollout-record :as rollout]
            [futon2.aif.wm.plan-hand-down :as hand]))

(defn- refusal [reason]
  {:status :refused :reason reason})

(defn- prediction-vector [{:keys [model observations record-options record]} t]
  (let [index (max 0 (dec t))
        field (if (zero? t) :handedFirst :handedDown)
        step (get-in record [:step index])]
    (cond
      (contains? step field) (field step)
      ;; Active trials retain partial steps. Reuse the same rational
      ;; assembly as trial/step and run-record, including its beta rule.
      (and (some #{field} (:missing-fields step))
           (:precision step) (vector? observations) (< index (count observations)))
      (let [options (merge {:n 256 :fuel 8} record-options)
            assembled (rollout/assemble-step (:fuel options) model step
                                             (subvec observations 0 (inc index)) options)]
        (field assembled))

      ;; DeepTrial.predictedStateAt 0 is q₀ before any message is received.
      (and (zero? t) (vector? (:D model)) (vector? (:A model)))
      (belief/predicted-outcomes model (:D model))
      :else nil)))

(defn- ordered-mass [outcomes masses]
  (let [indices (zipmap outcomes (range))
        ordered (sorted-map-by #(compare (indices %1) (indices %2)))]
    (into ordered (map vector outcomes masses))))

(defn predicted-outcomes
  "Trial.predictedOutcomeAt (DeepTrial.lean:132–154). At zero read A·D.
  Later read the previous turn's A·predictedNext, including at the stop.
  The stop clears only its own outgoing prediction. Retain the complete
  K47 order and the engine's exact rational point without renormalizing."
  [trial-state t]
  (let [stop (or (:stop trial-state) (get-in trial-state [:record :stop]) (:t trial-state))]
    (if-not (and (integer? t) (integer? stop) (<= 0 t stop))
      (refusal :not-reached)
      (let [outcomes (get-in trial-state [:model :outcomes])
            masses (prediction-vector trial-state t)]
        (cond
          (or (nil? masses) (empty? outcomes)) (refusal :missing-prediction)
          (not (and (vector? masses) (every? #(or (integer? %) (ratio? %)) masses)))
          (refusal :inexact)
          (or (not= (count outcomes) (count masses))
              (some neg? masses) (not= 1 (reduce +' 0 masses)))
          (refusal :invalid-prediction)
          :else {:status :ok :t t :outcome-mass (ordered-mass outcomes masses)})))))

(defn turn-hand-down
  "Supply the reached prediction to K57, including turn zero and the stop
  (SituatedBuildRun.lean:43–74). No lower action is taken here."
  [catalogue table trial-state t settings]
  (let [prediction (predicted-outcomes trial-state t)]
    (if (= :ok (:status prediction))
      (hand/hand-down catalogue table (:outcome-mass prediction) settings)
      prediction)))
