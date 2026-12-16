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

(defn retain-cascade-construction
  "Project the live policy posterior into the planning trial conditioned on
  SELECTED-TASK.  Policies for that task are grouped by their fitted cascade;
  their posterior masses and effective E counts are summed, then the masses
  are normalized within the selected task.  This makes the construction
  layer explicit without inventing another score or selecting by a single
  representative entry."
  [{:keys [trial-id roster-pin selected-task policy-posterior
           cascade-id-of witness]}]
  (when-not (pin? trial-id) (refuse! :trial-id-absent trial-id))
  (when-not (pin? roster-pin) (refuse! :roster-pin-absent roster-pin))
  (when-not (= :da-costa-2020-eq-11 (:rule policy-posterior))
    (refuse! :selection-law-mismatch (:rule policy-posterior)))
  (let [eligible (filterv #(= selected-task (:first-task %))
                          (:candidates policy-posterior))
        ids (mapv :id eligible)
        missing (vec (remove #(contains? cascade-id-of %) ids))]
    (when-not (seq eligible)
      (refuse! :planning-roster-absent {:selected-task selected-task}))
    (when (seq missing)
      (refuse! :cascade-identity-absent missing))
    (let [terms (:terms policy-posterior)
          counts (:e-counts-effective policy-posterior)
          invalid (vec (filter (fn [id]
                                 (not (and (finite-number? (get-in terms [id :pi]))
                                           (finite-number? (get counts id)))))
                               ids))]
      (when (seq invalid)
        (refuse! :planning-evidence-absent invalid))
      (let [raw-masses (reduce (fn [m id]
                                 (update m (get cascade-id-of id) (fnil + 0.0)
                                         (double (get-in terms [id :pi]))))
                               {} ids)
            total (reduce + 0.0 (vals raw-masses))]
        (when-not (pos? total)
          (refuse! :planning-posterior-zero raw-masses))
        (let [posterior (into {} (map (fn [[cascade mass]]
                                        [cascade (/ mass total)])) raw-masses)
              cascade-counts (reduce (fn [m id]
                                       (update m (get cascade-id-of id) (fnil + 0.0)
                                               (double (get counts id))))
                                     {} ids)
              maximum (apply max (vals posterior))
              winners (vec (for [[cascade mass] posterior
                                 :when (== (double maximum) (double mass))]
                             cascade))]
          (when-not (= 1 (count winners))
            (refuse! :posterior-tie {:winners winners :posterior posterior}))
          (when-not (and (map? witness) (pin? (:source-pin witness)))
            (refuse! :witness-unpinned witness))
          {:schema schema
           :role :cascade-construction
           :trial-id trial-id
           :roster-pin roster-pin
           :candidate-ids (vec (keys posterior))
           :posterior posterior
           :selected (first winners)
           :selection-law :task-conditioned-policy-mass-by-cascade
           :counts-pin (identity/digest cascade-counts)
           :temperature-pin (identity/digest (:beta policy-posterior))
           :witness-pin (identity/digest witness)})))))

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
