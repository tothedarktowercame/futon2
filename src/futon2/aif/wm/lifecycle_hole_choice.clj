(ns futon2.aif.wm.lifecycle-hole-choice
  "One-step choice over K2 units. The caller supplies the pin, handed habit
  and numerical trial parameters. The only claim source is the owner row."
  (:require [futon2.aif.generic.model :as generic]
            [futon2.aif.generic.posterior :as posterior]
            [futon2.aif.generic.transcendental :as trans]
            [futon2.aif.generic.trial :as trial]
            [futon2.aif.wm.lifecycle-hole-candidates :as candidates]))

(def observations
  (vec (for [verdict [:passing-witness :recorded-mismatch nil]
             cost [:low :medium :high :over-budget]]
         [verdict cost])))

(def provisional-preference
  (mapv #(if (= % [:passing-witness :low]) 4 1) observations))

(defn- preference []
  (let [total (reduce + provisional-preference)]
    (mapv #(/ % total) provisional-preference)))

(defn attempt
  "Forecast a workable row directly, without requiring a habit for diagnosis."
  [{:keys [id belief]}]
  (cond
    (nil? belief) {:status :refused :reason :no-hole-belief :hole-id id}
    (not (and (or (integer? belief) (ratio? belief)) (<= 0 belief 1)))
    {:status :refused :reason :invalid-hole-belief :hole-id id}
    :else
    {:hole id
     :predicted (mapv #(case %
                         [:passing-witness :low] belief
                         [:recorded-mismatch :high] (- 1 belief)
                         0)
                      observations)}))

(def returning
  {:hole nil :predicted (mapv #(if (= % [nil :low]) 1 0) observations)})

(defn- unit-model [table pin offered unit]
  (when (contains? offered unit)
    (if (empty? unit)
      returning
      (attempt (candidates/target table pin (first unit))))))

(defn model
  "An absent candidate has no model. An admitted owner without a claim
  gives a typed refusal instead of a forecast."
  [table pin handed unit]
  (unit-model table pin (candidates/candidates table pin handed) unit))

(defn risk
  "KL against the normalized provisional counts, as a rational enclosure."
  [fuel attempt-model]
  (when-let [predicted (:predicted attempt-model)]
    (trans/kl fuel predicted (preference))))

(defn weight
  "Unshifted one-step policy weight. A missing forecast has no weight."
  [fuel beta handed unit score]
  (when score
    (posterior/policy-weight fuel (get handed unit 0) beta {:lo 0 :hi 0} score)))

(defn- trial-input [units models handed beta delta-beta]
  (let [n (count observations)
        pref (preference)]
    {:states observations :observations observations :actions units
     :A (mapv (fn [s] (mapv #(if (= s %) 1 0) observations)) observations)
     :B (mapv #(vec (repeat n (:predicted (models %)))) units)
     :D (:predicted returning)
     :C [pref pref] :preference-extension :repeat-last
     :E {:policies (generic/enumerate-policies units 1)
         :weights (mapv #(get handed % 0) units)}
     :novelty (vec (repeat n (vec (repeat n 0))))
     :horizon 1 :beta-prior beta :delta-beta delta-beta}))

(defn- decision [units {:keys [status action actions candidates witness reason]}]
  (case status
    :selected (let [unit (units action)]
                {:status status :witness witness :unit unit
                 :action (if (empty? unit) :return :attempt)})
    :selected-tied {:status status :witness witness :units (mapv units actions)}
    :indeterminate {:status status :reason reason :candidates (mapv units candidates)}))

(defn choice
  "Run the generic horizon-one trial. A missing claim refuses the unit and
  the choice rather than silently dropping a positive handed weight. Zero
  weight units outside Candidates have zero mass and no model."
  [table pin handed {:keys [fuel beta delta-beta]}]
  (let [offered (candidates/candidates table pin handed)
        units (vec offered)
        models (zipmap units (map #(unit-model table pin offered %) units))
        refused (into {} (filter (fn [[_ m]] (= :refused (:status m))) models))]
    (if (seq refused)
      {:status :refused :reason :unmodelled-candidate :refused refused}
      (let [started (trial/begin (trial-input units models handed beta delta-beta))
            result (if (= :ok (:status started))
                     (trial/step fuel started {:kind :nothing})
                     started)]
        (if (= :ok (:status result))
          (let [{:keys [action G precision]} (:state result)
                zero-masses (into {} (for [[unit w] handed :when (zero? w)]
                                       [unit {:lo 0 :hi 0}]))]
            (assoc (decision units action)
                   :models models
                   :risks (zipmap units G)
                   :masses (into zero-masses (zipmap units (:masses action)))
                   :beta-bracket (:beta-bracket precision)))
          result)))))
