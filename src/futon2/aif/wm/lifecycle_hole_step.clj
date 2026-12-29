(ns futon2.aif.wm.lifecycle-hole-step
  "Continue the active K3 trial with a checked K10 receipt."
  (:require [futon2.aif.generic.trial :as trial]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-observation :as observation]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]))

(defn observe-and-finish
  "Step the original trial once. Return the unchanged engine record under
  :record and the WM decision's unit under :enacted, or pass through a
  refusal. The engine's first tied index is its own action projection.
  Keep both results in memory. Their source metadata binds the checked
  dispatch to the choice and is lost on an ordinary EDN round trip.
  A plan return or a failed attempt supplies the no-verdict cell at its
  measured cost. The dispatch still has to match the selected unit."
  [decision checked]
  (let [chosen (::choice/source (meta decision))
        read-from (::observation/source (meta checked))
        {:keys [table pin dispatch]} read-from
        active (:trial decision)
        problem (provisional/cost-mass-error (:cost-mass provisional/settings))]
    (cond
      (= :refused (:status decision)) decision
      (not= :selected (:status decision)) {:status :refused :reason :no-single-selection}
      (= :refused (:status checked)) checked
      problem {:status :refused :reason problem}
      (not (observation/checked? checked)) {:status :refused :reason :unchecked-observation}

      (or (nil? chosen)
          (not (identical? active (:trial chosen)))
          (not= (:table chosen) table)
          (not= (:pin chosen) pin)
          (not= (:handed chosen) (:handed dispatch))
          (not= (:unit chosen) (:unit decision) (:unit dispatch))
          (not= (:cell checked) (get-in active [:model :observations (:index checked)])))
      {:status :refused :reason :stale-decision}

      :else
      (let [step (trial/step (:fuel provisional/settings) active
                             {:kind :said :value (:index checked)})]
        (if (= :ok (:status step))
          (let [finished (trial/finish (:state step))]
            (if-let [record (:record finished)]
              {:enacted (:unit decision) :record record}
              finished))
          step)))))
