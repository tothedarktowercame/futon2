(ns futon2.aif.wm-layer-trial
  "Pure finite-trial producer for the three War Machine adapter layers.

  The caller supplies the finite roster, every AIF score term, temperature,
  counts and a source-pinned witness.  This namespace computes the posterior
  with the existing Lean-aligned cascade-selection law and chooses only a
  unique posterior maximum.  Missing evidence refuses; nothing is defaulted."
  (:require [clojure.string :as str]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.cascade-selection :as selection]))

(def schema :wm/finite-layer-trial-v1)

(defn- refuse! [reason detail]
  (throw (ex-info "Finite War Machine layer trial refused"
                  {:kind :wm-layer-trial/refused :reason reason :detail detail})))

(defn- pin? [x]
  (and (string? x) (not (str/blank? x))))

(defn produce
  [{:keys [role trial-id roster-pin candidates beta counts witness]}]
  (when-not (contains? #{:task-selection :cascade-construction :action-selection} role)
    (refuse! :invalid-role role))
  (when-not (pin? trial-id) (refuse! :trial-id-absent trial-id))
  (when-not (pin? roster-pin) (refuse! :roster-pin-absent roster-pin))
  (when-not (and (vector? candidates) (seq candidates))
    (refuse! :finite-roster-absent candidates))
  (when-let [candidate (first (filter #(some (fn [k] (not (contains? % k)))
                                               [:id :habit :f :g])
                                      candidates))]
    (refuse! :score-field-absent
             {:candidate-id (:id candidate)
              :missing (vec (remove #(contains? candidate %) [:id :habit :f :g]))}))
  (when-not (= (count candidates) (count (set (map :id candidates))))
    (refuse! :duplicate-candidate-identity (mapv :id candidates)))
  (when-not (and (map? counts) (seq counts))
    (refuse! :counts-absent counts))
  (when-not (and (map? witness) (pin? (:source-pin witness)))
    (refuse! :witness-unpinned witness))
  (let [posterior (selection/selection-posterior
                   {:beta beta :candidates candidates})
        maximum (apply max (vals posterior))
        winners (vec (for [[id p] posterior :when (= maximum p)] id))]
    (when-not (= 1 (count winners))
      (refuse! :posterior-tie {:winners winners :posterior posterior}))
    {:schema schema
     :role role
     :trial-id trial-id
     :roster-pin roster-pin
     :candidate-ids (mapv :id candidates)
     :posterior posterior
     :selected (first winners)
     :counts-pin (identity/digest counts)
     :temperature-pin (identity/digest beta)
     :witness-pin (identity/digest witness)}))
