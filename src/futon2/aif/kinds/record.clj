(ns futon2.aif.kinds.record
  "Executable clause-tree checker for one complete kinds run record.  It
  recomputes model, transition learning, count learning, precision, trial
  seal, and stack coupling; it never fills a missing field with a default."
  (:require [futon2.aif.action-identity :as identity]
            [futon2.aif.kinds.learn :as learn]
            [futon2.aif.kinds.model :as model]
            [futon2.aif.kinds.precision :as precision]
            [futon2.aif.kinds.smoothing :as smoothing]
            [futon2.aif.kinds.stack :as stack]
            [futon2.aif.kinds.transitions :as transitions]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def schema :wm/kinds-run-record-v1)
(def required-keys
  #{:schema/id :schema/version :run/id :whole-counts :source-pins
    :model-input :model :transition-input :transition :smoothing-input :recorded-smoothed
    :count-input :count-learning
    :precision :precision-settings :steps :trial :stack :evidence-refs})

(defn- sealed-trial? [trial]
  (and (= :closed (:status trial))
       (string? (:trial-digest trial))
       (= (:trial-digest trial) (identity/digest (dissoc trial :trial-digest)))))

(defn- evidence-refs? [refs]
  (and (map? refs) (seq refs)
       (every? (fn [[_ v]]
                 (and (= #{:path :sha256} (set (keys v)))
                      (string? (:path v)) (string? (:sha256 v)))) refs)))

(defn check [record epsilon]
  (let [missing (seq (remove #(contains? record %) required-keys))]
    (if missing
      {:valid? false
       :clauses {:required {:present false :missing (vec missing)}}
       :recomputed {}}
      (let [rebuilt-model (model/build-model (:model-input record)
                                         (get-in record [:model :precision]))
        rebuilt-transition
        (transitions/advance (get-in record [:transition-input :before])
                             (:steps record) (get-in record [:transition-input :rates]))
        rebuilt-counts (learn/advance (get-in record [:count-input :before])
                                      (:steps record) (get-in record [:count-input :rates]))
        recomputed-smoothing
        (smoothing/recompute (:model record)
                             (transitions/kernel (get-in record [:transition-input :before]))
                             (get-in record [:smoothing-input :initial-belief])
                             (get-in record [:smoothing-input :observations])
                             (get-in record [:smoothing-input :actions]))
        checked-smoothing (smoothing/certify-recorded recomputed-smoothing
                                                      (:recorded-smoothed record))
        checked-precision (precision/validate (:model record) (:steps record)
                                              (:precision record) epsilon)
        checked-stack (stack/check (:stack record))
        clauses
        {:schema {:id (= schema (:schema/id record))
                  :version (= 1 (:schema/version record))}
         :required {:present (nil? missing) :missing (vec missing)}
         :whole-counts {:explicitly-absent (and (contains? record :whole-counts)
                                                (nil? (:whole-counts record)))}
         :pins {:source (and (map? (:source-pins record)) (seq (:source-pins record))
                             (every? string? (vals (:source-pins record))))
                :evidence-refs (evidence-refs? (:evidence-refs record))
                :no-embedded-evidence (not (contains? record :embedded-evidence))}
         :model {:recomputed (= :ready (:status rebuilt-model))
                 :equal (= (:model rebuilt-model) (:model record))}
         :transitions {:recomputed (= :ready (:status rebuilt-transition))
                       :equal (= (:after rebuilt-transition) (:transition record))}
         :smoothing {:recomputed (= :ready (:status recomputed-smoothing))
                     :equal (:valid? checked-smoothing)
                     :steps-equal (= (:recorded-smoothed record)
                                     (mapv :smoothed (:steps record)))}
         :counts {:recomputed (= :ready (:status rebuilt-counts))
                  :equal (= (:after rebuilt-counts) (:count-learning record))}
         :precision (:clauses checked-precision)
         :trial {:sealed (sealed-trial? (:trial record))}
         :stack (:clauses checked-stack)}
        leaves (for [[_ values] clauses
                     [_ value] values
                     :when (boolean? value)] value)]
        {:valid? (every? true? leaves)
         :clauses clauses
         :recomputed {:model rebuilt-model :transition rebuilt-transition
                      :counts rebuilt-counts :smoothing recomputed-smoothing
                      :precision checked-precision
                      :stack checked-stack}}))))
