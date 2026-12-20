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

(defn- finite-number? [x]
  (and (number? x) (Double/isFinite (double x))))

(defn retain-task-selection
  "Retain the task selector's already-computed Da Costa posterior as the
  task-layer trial receipt.

  This function deliberately does not recompute selection with `produce`:
  the live outer selector chooses a task from posterior mass summed across
  policies, whereas `produce` chooses one policy.  It checks the complete
  finite task roster, normalization, unique winning task, learned effective
  E counts, temperature, and source-pinned witness before issuing the common
  finite-layer receipt used by `wm-profile`."
  [{:keys [trial-id roster-pin policy-posterior witness]}]
  (when-not (pin? trial-id) (refuse! :trial-id-absent trial-id))
  (when-not (pin? roster-pin) (refuse! :roster-pin-absent roster-pin))
  (when-not (= :da-costa-2020-eq-11 (:rule policy-posterior))
    (refuse! :selection-law-mismatch (:rule policy-posterior)))
  (let [action (:action policy-posterior)
        posterior (:masses action)
        selected (:task action)
        counts (:e-counts-effective policy-posterior)
        beta (:beta policy-posterior)]
    (when (:abstain action)
      (refuse! :task-selection-abstained action))
    (when-not (and (map? posterior) (seq posterior))
      (refuse! :finite-roster-absent posterior))
    (when-not (every? finite-number? (vals posterior))
      (refuse! :posterior-mass-invalid posterior))
    (when-not (every? #(<= 0.0 (double %)) (vals posterior))
      (refuse! :posterior-mass-negative posterior))
    (when-not (< (Math/abs (- 1.0 (reduce + 0.0 (map double (vals posterior)))))
                 1.0e-9)
      (refuse! :posterior-not-normalized posterior))
    (when-not (contains? posterior selected)
      (refuse! :selected-task-outside-roster selected))
    (let [maximum (apply max (vals posterior))
          winners (vec (for [[task mass] posterior :when (== (double maximum)
                                                               (double mass))]
                         task))]
      (when-not (= [selected] winners)
        (refuse! :selected-task-not-unique-maximum
                 {:selected selected :winners winners :posterior posterior})))
    (when-not (and (map? counts) (seq counts)
                   (every? finite-number? (vals counts)))
      (refuse! :counts-absent counts))
    (when-not (finite-number? beta)
      (refuse! :invalid-temperature beta))
    (when-not (and (map? witness) (pin? (:source-pin witness)))
      (refuse! :witness-unpinned witness))
    {:schema schema
     :role :task-selection
     :trial-id trial-id
     :roster-pin roster-pin
     :candidate-ids (vec (keys posterior))
     :posterior posterior
     :selected selected
     :selection-law :da-costa-2020-eq-11
     :counts-pin (identity/digest counts)
     :temperature-pin (identity/digest beta)
     :witness-pin (identity/digest witness)}))

(defn retain-task-epoch-selection
  "Retain a later-epoch Da Costa task choice from an open task trial."
  [{:keys [trial-id trial choice]}]
  (when-not (pin? trial-id) (refuse! :trial-id-absent trial-id))
  (when-not (= :chosen (:status choice))
    (refuse! :task-selection-abstained choice))
  (let [posterior (:masses choice)
        selected (:action choice)
        beta (:beta choice)
        counts (into {} (map (juxt :id :ln-E)) (:policies trial))
        witness {:source-pin (str "sha256:" (identity/digest trial))
                 :trial-id (:trial-id trial) :epoch (:epoch choice)}]
    (when-not (= (:epoch trial) (:epoch choice))
      (refuse! :choice-epoch-mismatch
               {:trial-epoch (:epoch trial) :choice-epoch (:epoch choice)}))
    (when-not (and (map? posterior) (seq posterior)
                   (every? finite-number? (vals posterior))
                   (< (Math/abs (- 1.0 (reduce + 0.0 (map double (vals posterior)))))
                      1.0e-9))
      (refuse! :posterior-invalid posterior))
    (when-not (contains? posterior selected)
      (refuse! :selected-task-outside-roster selected))
    (let [maximum (apply max (vals posterior))
          winners (vec (for [[task mass] posterior
                             :when (== (double maximum) (double mass))]
                         task))]
      (when-not (= [selected] winners)
        (refuse! :selected-task-not-unique-maximum
                 {:selected selected :winners winners :posterior posterior})))
    (when-not (and (map? counts) (seq counts)
                   (every? finite-number? (vals counts)))
      (refuse! :counts-absent counts))
    (when-not (finite-number? beta) (refuse! :invalid-temperature beta))
    {:schema schema :role :task-selection :trial-id trial-id
     :roster-pin (str "sha256:" (identity/digest (vec (keys posterior))))
     :candidate-ids (vec (keys posterior)) :posterior posterior
     :selected selected :selection-law :da-costa-2020-eq-11-at-epoch
     :counts-pin (identity/digest counts)
     :temperature-pin (identity/digest beta)
     :witness-pin (identity/digest witness)}))

(defn retain-planning-selection
  "Retain the reading-family selector's fitted-cascade decision as the
  planning-layer trial for TASK.

  The production selector chooses the strict minimum prediction class by G;
  its posterior is evidence, not the chooser.  This function therefore does
  not route the decision through `produce`, whose unique-posterior-maximum
  rule is a different law.  It checks that the finite posterior roster is
  exactly the certificate roster, that every candidate has a canonical
  cascade identity, and that the selected canonical record, action and task
  all name the same fitted cascade before retaining the existing result."
  [{:keys [trial-id roster-pin task task-trial decision witness]}]
  (when-not (pin? trial-id) (refuse! :trial-id-absent trial-id))
  (when-not (pin? roster-pin) (refuse! :roster-pin-absent roster-pin))
  (when-not (= task (:selected task-trial))
    (refuse! :planning-task-mismatch
             {:task task :task-trial-selected (:selected task-trial)}))
  (when-not (= :cascade-selection-posterior
               (get-in decision [:selection-law :applied]))
    (refuse! :selection-law-mismatch
             (get-in decision [:selection-law :applied])))
  (let [action (:action decision)
        posterior (get-in decision [:selection-law :posterior])
        candidates (get-in decision [:selection-certificate :candidates])
        canonical (get-in decision [:selection-certificate
                                    :selected-canonical-cascade])
        selected (:cascade-digest action)
        candidate-actions (mapv :id candidates)]
    (when-not (= task (:target action))
      (refuse! :selected-cascade-task-mismatch
               {:task task :action-target (:target action)}))
    (when-not (and (map? posterior) (seq posterior))
      (refuse! :finite-roster-absent posterior))
    (when-not (= (set candidate-actions) (set (keys posterior)))
      (refuse! :certificate-roster-mismatch
               {:certificate candidate-actions :posterior (vec (keys posterior))}))
    (when-not (and (every? finite-number? (vals posterior))
                   (every? #(<= 0.0 (double %)) (vals posterior))
                   (< (Math/abs (- 1.0 (reduce + 0.0
                                              (map double (vals posterior)))))
                      1.0e-9))
      (refuse! :posterior-invalid posterior))
    (let [candidate-digests (mapv :cascade-digest candidate-actions)]
      (when-not (and (every? pin? candidate-digests)
                     (= (count candidate-digests)
                        (count (distinct candidate-digests))))
        (refuse! :canonical-candidate-identity-absent candidate-digests))
      (when-not (some #{action} candidate-actions)
        (refuse! :selected-cascade-outside-roster action))
      (when-not (and (pin? selected)
                     (= selected (:digest canonical)))
        (refuse! :selected-cascade-identity-mismatch
                 {:action-digest selected :canonical-digest (:digest canonical)}))
      (when-not (= selected
                   (:cascade-digest
                    (first (filter #(= action %) candidate-actions))))
        (refuse! :selected-cascade-outside-roster action))
      (when-not (finite-number? (get-in decision [:beta :value]))
        (refuse! :invalid-temperature (:beta decision)))
      (when-not (and (map? witness) (pin? (:source-pin witness)))
        (refuse! :witness-unpinned witness))
      {:schema schema
       :role :cascade-construction
       :trial-id trial-id
       :roster-pin roster-pin
       :candidate-ids candidate-digests
       :posterior (into {} (map (fn [[candidate mass]]
                                  [(:cascade-digest candidate) mass])) posterior)
       :selected selected
       :selection-law :strict-G-minimum-over-prediction-classes
       :counts-pin (identity/digest
                    (mapv #(select-keys % [:id :habit :habit-provenance]) candidates))
       :temperature-pin (identity/digest (get-in decision [:beta :value]))
       :witness-pin (identity/digest witness)})))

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
