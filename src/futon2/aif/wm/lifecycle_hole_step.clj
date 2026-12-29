(ns futon2.aif.wm.lifecycle-hole-step
  "Continue the active K3 trial with a checked K10 observation."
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
  A plan return has no ruled step-one payload."
  [decision checked]
  (let [chosen (::choice/source (meta decision))
        read-from (::observation/source (meta checked))
        {:keys [table pin dispatch]} read-from
        active (:trial decision)]
    (cond
      (= :refused (:status decision)) decision
      (not= :selected (:status decision)) {:status :refused :reason :no-single-selection}
      (= #{} (:unit decision)) {:status :refused :reason :return-step-unruled}
      (= :refused (:status checked)) checked
      (or (not= :ok (:status checked)) (nil? read-from)
          (not= checked (observation/read-observation table pin dispatch (:observation checked))))
      {:status :refused :reason :unchecked-observation}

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
