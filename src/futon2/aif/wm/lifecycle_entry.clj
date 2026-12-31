(ns futon2.aif.wm.lifecycle-entry
  "Read-only hand-down beside the layer 1 record."
  (:require [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-start :as start]
            [futon2.aif.wm.mission-candidates :as candidates]
            [futon2.aif.wm.mission-inputs :as inputs]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-run-record :as run]))

(defn from-row
  "LifecycleStart.fromRow. Check the row against the file and graph pins
   from this field. Use the publication reference as the provisional receipt."
  [field reference {:keys [id pin kind]}]
  (let [source (get-in field [:pins :sources id])
        reading (get-in field [:links id])
        names (candidates/benefit-names reading)
        expected (case (count names) 0 :none 1 [:single (first names)] [:set names])]
    (cond
      (or (nil? pin) (not= pin source)) {:refusal :mission-pin-mismatch}
      (not= expected kind) {:refusal :benefit-link-mismatch}
      (not-every? candidates/digests? (:edges reading)) {:refusal :missing-edge-pins}
      :else (start/start-input id {:source source :content-sha256 (:sha256 source)
                                   :receipt reference} kind))))

(defn from-choice
  "SelectionRunRecord.selected and LifecycleStart.fromRow. Only a finished
   choice has a numbered candidate to hand down."
  [result field]
  (let [{:keys [ref account outcome]} (:record result)]
    (if-let [target (run/selected result)]
      (let [rows (menu/candidates (menu/intake account))
            row (get rows (dec target))]
        (cond
          (nil? row) {:refusal :unknown-target}
          (not= ref (:ref (inputs/publication (:path ref) (:entries field))))
          {:refusal :other-field-read}
          :else (from-row field ref row)))
      {:stage (:stage result) :ending (or (:outcome outcome) (:refusal outcome)
                                          (:why result) (:refusal result) (:stage result))})))

(defn diagnose
  "LifecycleStart.initial and LifecycleFirstStep.firstStep. Carry both
   certificates. No observation is made and no state is written."
  [result field]
  (let [input (from-choice result field)]
    (if (:id input)
      (let [state (:state (start/initial nil input))
            decision (step/decide state)]
        (assoc decision :mission (:id input) :input input
               :goal (second (start/starting-hole input))
               :start-provisional start/provisional
               :layer-1-certificate (get-in result [:record :outside-lean-record :certificate])))
      input)))
