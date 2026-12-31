(ns futon2.aif.wm.lifecycle-click
  "LifecycleClick. Saved carries a mission and its ordered trail as EDN.
   This namespace runs a single in-memory decision and has no writer."
  (:require [futon2.aif.generic.belief :as belief]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-start :as start]))

(defn resume
  "LifecycleClick.Saved and resume. Preserve the saved pair, reporting
   a changed digest beside it. Only a fresh start gets an empty trail."
  [input saved]
  (let [{:keys [state source-changed? refusal]} (start/initial (:mission saved) input)]
    (if refusal
      {:refusal refusal}
      {:saved (or saved {:mission state :trail []}) :source-changed? source-changed?})))

(defn- filled? [row]
  (= :filled (get-in row [:hole :typing :kind])))

(defn delivered
  "LifecycleClick.delivered. Check local completion in every in-scope row."
  [saved]
  (every? filled? (filter #(= :in-scope (:scope %)) (get-in saved [:mission :rows]))))

(defn finish
  "LifecycleClick.finish and agrees. Credit the Unit goal only when all
   in-scope rows owing it have been filled."
  [{:keys [mission]}]
  (let [owing (filter #(and (= :in-scope (:scope %))
                            (contains? (get-in mission [:want-of (get-in % [:hole :id])]) :unit))
                      (:rows mission))]
    (if (every? filled? owing) #{:unit} #{})))

(defn can-fill?
  "LifecycleClick.canFill. An absent scalar takes the default prior."
  [rows {:keys [scope hole] :as row} id]
  (and (some #(= row %) rows)
       (= :in-scope scope)
       (not= :operator (get-in hole [:resolver :kind]))
       (= id (:id hole))
       (= :typed (get-in hole [:typing :kind]))))

(defn actions
  "LifecycleClick.Action, actions, Work and idle. Enumerate in row order,
   including stop once. The Lean action set itself has no ordering."
  [saved]
  (let [rows (get-in saved [:mission :rows])]
    (conj (vec (distinct (keep (fn [row]
                                 (let [id (get-in row [:hole :id])]
                                   (cond
                                     (step/can-work? rows row) [:type-hole id]
                                     (can-fill? rows row id) [:attempt-fill id])))
                               rows)))
          :stop)))

(defn- find-row [saved id]
  (first (filter #(= id (get-in % [:hole :id])) (get-in saved [:mission :rows]))))

(defn prior
  "LifecycleClick.prior. Only a fill reads the scalar on its own row."
  [saved action]
  (or (when (vector? action)
        (let [[kind id] action]
          (when (= :attempt-fill kind) (:belief (find-row saved id)))))
      (:adequacy step/provisional)))

(defn direct
  "LifecycleClick.direct and half. Clamp only the scoring prior."
  [b]
  (let [offered [:attempt :stop]]
    (step/trial-model offered (mapv step/transition-matrix offered) (max 0 (min 1 b)))))

(defn channel
  "LifecycleClick.channel. Both work actions use the attempt channel."
  [action]
  (if (vector? action) :attempt :return-to-operator))

(defn forecast
  "LifecycleClick.forecast and PolicyRollout.rolloutState at one step."
  [saved action]
  (let [model (direct (prior saved action))
        index (if (= :attempt (channel action)) 0 1)]
    (belief/rollout-state model [index] 1)))

(defn trial
  "LifecycleClick.trial and directG. Each action installs its own forecast
   from every source state. The shared initial belief is the base prior."
  [saved]
  (let [offered (actions saved)
        transitions (mapv (fn [action]
                            (vec (repeat (count step/states) (forecast saved action))))
                          offered)]
    (step/trial-model offered transitions (:adequacy step/provisional))))

(defn choose
  "LifecycleClick.minimum, best, choose, selected and chooses. Common F,
   uniform habit and unit temperature equate least G with largest mass.
   Ties use this build's row order, not a Lean preference."
  [saved]
  (if (delivered saved)
    {:selected :done :actions []}
    (let [model (trial saved)
          decision (step/run-trial model)
          selected (:selected decision)]
      (cond
        (:refusal decision) {:build-error (:refusal decision) :saved saved}
        (set? selected) (assoc decision :selected (first (filter selected (:actions model)))
                               :tied selected :tie-order :build-row-order)
        :else decision))))
