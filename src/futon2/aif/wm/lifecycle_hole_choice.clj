(ns futon2.aif.wm.lifecycle-hole-choice
  "One-step choice over K2 units. The caller supplies the pin and handed
  habit. The only claim source is the owner row."
  (:require [futon2.aif.generic.model :as generic]
            [futon2.aif.generic.posterior :as posterior]
            [futon2.aif.generic.transcendental :as trans]
            [futon2.aif.generic.trial :as trial]
            [futon2.aif.wm.lifecycle-hole-candidates :as candidates]
            [futon2.aif.wm.lifecycle-hole-count-replay :as replay]
            [futon2.aif.wm.lifecycle-hole-counts :as counts]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]))

(defn with-before-text
  "Keep the intake text beside P1 without changing its value or pin equality."
  [table text]
  (vary-meta table assoc ::before-text text))

(defn read-before [path text]
  (with-before-text (p1/read-hole-table {:path (str path) :text text}) text))

(defn replay
  "Read the columns at this intake. Indexed history needs the supplied owners."
  [table catalogue]
  (cond
    (= :refused (:status table)) table
    (string? (::before-text (meta table)))
    (replay/replayed-columns table (::before-text (meta table)) catalogue)
    :else {:status :refused :reason :no-before-text}))

(defn- forecast [hole column]
  (when-let [reason (provisional/cost-mass-error (:cost-mass provisional/settings))]
    (throw (ex-info "Invalid cost mass for a likelihood column" {:status :refused :reason reason})))
  (if column
    {:hole hole :predicted (counts/column-forecast column)}
    {:status :refused :reason :no-replayed-column :hole-id hole}))

(defn attempt
  "Forecast a workable row directly, without requiring a habit for diagnosis."
  [{:keys [id belief]} column]
  (cond
    (nil? belief) {:status :refused :reason :no-hole-belief :hole-id id}
    (not (and (or (integer? belief) (ratio? belief)) (<= 0 belief 1)))
    {:status :refused :reason :invalid-hole-belief :hole-id id}
    (or (zero? belief) (= 1 belief))
    {:status :refused :reason :degenerate-hole-belief :hole-id id}
    :else (forecast id column)))

(defn- unit-model [table pin offered unit columns]
  (when (contains? offered unit)
    (if (empty? unit)
      (forecast nil (get columns #{}))
      (let [row (candidates/target table pin (first unit))]
        (attempt row (get columns #{(:id row)}))))))

(defn model
  "An absent candidate has no model. An admitted owner without a claim
  gives a typed refusal instead of a forecast."
  [table pin handed unit columns]
  (unit-model table pin (candidates/candidates table pin handed) unit columns))

(defn risk
  "KL against the preference, before the engine subtracts novelty."
  [fuel attempt-model]
  (when-let [predicted (:predicted attempt-model)]
    (trans/kl fuel predicted (provisional/preference))))

(defn weight
  "Unshifted one-step policy weight. A missing forecast has no weight."
  [fuel beta handed unit score]
  (when score
    (posterior/policy-weight fuel (get handed unit 0) beta {:lo 0 :hi 0} score)))

(defn- owner-column [models columns unit]
  (let [hole (get-in models [unit :hole])]
    (get columns (if hole #{hole} #{}))))

(defn- trial-input
  "LifecycleHoleCellNovelty.learnTrial and noveltyLaw. Each unit in K2
  action order owns one block of states in K4 observation order. B repeats
  the chosen block for every source. A projects the cell. D starts on return."
  [units models handed columns]
  (let [{:keys [observations beta delta-beta]} provisional/settings
        states (vec (for [unit units cell observations] [unit cell]))
        n (count states)
        pref (provisional/preference)
        block (fn [unit]
                (vec (mapcat #(if (= % unit)
                                (:predicted (models unit))
                                (repeat (count observations) 0))
                             units)))
        novelty (vec (mapcat (fn [unit]
                               (let [column (owner-column models columns unit)
                                     total (reduce + column)]
                                 (map #(/ (- (/ 1 %) (/ 1 total)) 2) column)))
                             units))]
    {:states states :observations observations :actions units
     :A (mapv (fn [[_ cell]] (mapv #(if (= cell %) 1 0) observations)) states)
     :B (mapv #(vec (repeat n (block %))) units)
     :D (block #{})
     :C [pref pref] :preference-extension :repeat-last
     :E {:policies (generic/enumerate-policies units 1)
         :weights (mapv #(get handed % 0) units)}
     :novelty (vec (repeat (count observations) novelty))
     :horizon 1 :beta-prior beta :delta-beta delta-beta}))

(defn- certify-columns
  "LifecycleHoleCellNoveltyAscent.tie and selected. Compare all undominated
  leaders. Equal G also needs equal habit weights to certify equal masses.
  Preserve the engine result for any unresolved competitor."
  [active units models columns handed]
  (let [{:keys [status actions candidates reason] :as action} (:action active)
        leaders (case status
                  :selected-tied actions
                  :indeterminate (when (= :action-masses-overlap reason) candidates)
                  nil)
        signature (fn [i]
                    (let [unit (units i)]
                      [(:predicted (models unit))
                       (reduce + (owner-column models columns unit))
                       (get handed unit 0)]))]
    (if (and (> (count leaders) 1) (apply = (map signature leaders)))
      (let [certified {:status :selected-tied :actions leaders :masses (:masses action)
                       :witness :equal-columns :tie-certificate :equal-columns}]
        ;; Record assembly needs a certified action at step zero. Retain the
        ;; original comparison separately from the K3 certificate it consumes.
        (-> active
            (assoc :engine-selection action :action certified)
            (assoc-in [:record :step 0 :engine-action] certified)))
      active)))

(defn- selected [unit witness]
  {:status :selected :witness witness :unit unit
   :action (if (empty? unit) :return :attempt)})

(defn- decision [table models units {:keys [status action actions candidates witness reason tie-certificate]}]
  (case status
    :selected (selected (units action) witness)
    :selected-tied
    (let [tied (mapv units actions)
          order (zipmap (map :id (:holes table)) (range))
          ;; The empty unit follows all breadcrumb rows. Keep engine order
          ;; between aliases of the same hole.
          rank #(get order (get-in models [% :hole]) (count order))
          unit (first (sort-by rank tied))]
      (cond-> (assoc (selected unit witness) :tied tied :tie-rule :file-order)
        tie-certificate (assoc :tie-certificate tie-certificate)))
    :indeterminate {:status status :reason reason :candidates (mapv units candidates)}))

(defn choice
  "Run the generic horizon-one trial. A missing claim refuses the unit and
  the choice rather than silently dropping a positive handed weight. Zero
  weight units outside Candidates have zero mass and no model. Keep the
  exact active state and bind the decision to its inputs for step one.
  A certified tie keeps all leaders and chooses the first attempt in
  breadcrumb order. An indeterminate overlap stays indeterminate."
  [table pin handed columns]
  (let [offered (candidates/candidates table pin handed)
        units (vec offered)
        models (zipmap units (map #(unit-model table pin offered % columns) units))
        refused (into {} (filter (fn [[_ m]] (= :refused (:status m))) models))]
    (if (seq refused)
      {:status :refused :reason (if (some #(= :no-replayed-column (:reason %)) (vals refused))
                                 :no-replayed-column :unmodelled-candidate)
       :refused refused}
      (let [started (trial/begin (trial-input units models handed columns))
            result (if (= :ok (:status started))
                     (trial/step (:fuel provisional/settings) started {:kind :nothing})
                     started)]
        (if (= :ok (:status result))
          (let [{:keys [action G precision] :as active}
                (certify-columns (:state result) units models columns handed)
                selected (decision table models units action)
                zero-masses (into {} (for [[unit w] handed :when (zero? w)]
                                       [unit {:lo 0 :hi 0}]))]
            (with-meta
              (assoc selected
                     :trial active
                     :columns columns
                     :models models
                     :risks (zipmap units G)
                     :masses (into zero-masses (zipmap units (:masses action)))
                     :beta-bracket (:beta-bracket precision))
              {::source {:table table :pin pin :handed handed :columns columns
                         :unit (:unit selected) :trial active}}))
          result)))))

(defn mission-step
  "Read P1 or consume its result. Preserve reader refusals and require a
  handed habit before evaluating candidates."
  [path-or-table pin handed columns]
  (let [table (if (string? path-or-table) (p1/read-hole-file path-or-table) path-or-table)]
    (cond
      (= :refused (:status table)) table
      (nil? handed) {:status :refused :reason :no-handed-habit}
      :else (choice table pin handed columns))))
