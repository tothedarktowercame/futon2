(ns futon2.aif.generic.trial
  "Generic trial facade over futon2.aif.generic.model.

  Mirrors Trial, TurnOutput, beliefUnder, stepFreeEnergy/freeEnergy,
  expectedFreeEnergy, policyPosterior, policyPrior and precisionError
  (DarkTower/AIF/Turn.lean:300-475), Received
  (DarkTower/AIF/Received.lean:72), and TrialRecord/TrialRecord.Valid
  (DarkTower/AIF/RunRecord.lean:386 and :426).

  This namespace deliberately depends only on the generic tree. Missing
  arithmetic is returned as typed refusals with its Lean obligation. Numeric
  vectors use position i for Fin n value i and exact ratios for ℚ embedded in
  the Lean ℝ."
  (:require [futon2.aif.generic.action :as action]
            [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.efe :as efe]
            [futon2.aif.generic.free-energy :as free-energy]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.posterior :as posterior]
            [futon2.aif.generic.precision :as precision]))

(def missing-pieces
  [{:piece :learning
    :lean "DarkTower.AIF.Concentrations.learnSoft/learn"
    :detail "Generic A/B/C/D/E count learning is not implemented."}
   {:piece :record-validity
    :lean "DarkTower.AIF.TrialRecord.Valid"
    :detail "The numerical step, rollout, posterior, learning and carry clauses cannot yet be certified."}])

(defn- refusal [reason piece extra]
  (merge {:status :refused
          :reason reason
          :piece piece
          :lean (:lean (first (filter #(= piece (:piece %)) missing-pieces)))}
         extra))

(defn missing-piece-refusal
  "Return the canonical typed refusal for PIECE, or an unknown-piece refusal."
  [piece]
  {:pre [(keyword? piece)] :post [(map? %)]}
  (if-let [entry (first (filter #(= piece (:piece %)) missing-pieces))]
    {:status :refused
     :reason :generic-kernel-unavailable
     :piece piece
     :lean (:lean entry)
     :detail (:detail entry)}
    {:status :refused :reason :unknown-missing-piece :piece piece}))

(defn- empty-record [{:keys [D E horizon]}]
  {:stop nil
   :step (vec (repeat (inc horizon) nil))
   :rcv (vec (repeat (inc horizon) nil))
   :smoothed (vec (repeat (inc horizon) nil))
   :etaA nil :etaC nil :etaE nil
   :omegaA nil :omegaC nil :omegaD nil :omegaE nil
   :testValue (vec (repeat (inc horizon) nil))
   :testBound nil
   :wholeCounts nil
   :dBefore D :dAfter nil
   :eBefore (:weights E) :eAfter nil
   :dHanded nil})

(defn ^{:spec/lean "DarkTower.AIF.Trial"} begin
  "Create a generic trial state. MODEL may be raw input or make-model output."
  [input]
  {:pre [(map? input)] :post [(map? %)]}
  (let [validated (if (= :ok (:status input)) input (model/make-model input))]
    (if (= :refused (:status validated))
      validated
      (let [ps (:policy-order validated)]
        {:status :ok
         :phase :active
         :t 0
         :model validated
         :policies ps
         :beliefs (vec (repeat (count ps) (:D validated)))
         :observations []
         :record (empty-record validated)}))))

(defn- refusal-value? [value]
  (and (map? value) (= :refused (:status value))))

(defn ^{:spec/lean "DarkTower.AIF.Trial.beliefUnder"} step
  "Run generic perception, F, G, precision and action selection for one turn,
  then return the typed learning refusal with the updated state. `Received.nothing`
  adds no observation count; its belief is the unconditioned B prediction
  (Received.lean:40-50)."
  [fuel state received]
  {:pre [(int? fuel) (>= fuel 0) (map? state) (map? received)]
   :post [(map? %)]}
  (cond
    (not (= :active (:phase state)))
    {:status :refused :reason :trial-not-active :state state}

    (not (model/received? received))
    {:status :refused :reason :invalid-received :detail received :state state}

    (= :could-not-say (:kind received))
    {:status :refused
     :reason :could-not-say-unmodeled
     :piece :received-observation
     :lean "DarkTower.AIF.Received.couldNotSay/softLikelihood_couldNotSay"
     :detail "The model must expose the explicit Option-O likelihood row; none is invented."
     :state state}

    (> (:t state) (get-in state [:model :horizon]))
    {:status :refused :reason :trial-complete :state state}

    :else
    (let [t (:t state)
          history (conj (:observations state) received)
          beliefs (mapv #(belief/belief-under (:model state) % history t)
                        (:policies state))
          failed-values (filter refusal-value? beliefs)
          failed (first failed-values)]
      (if (some? failed)
        (assoc failed :state state)
        (let [updated (-> state
                          (assoc :beliefs beliefs :observations history)
                          (update :t inc)
                          (assoc-in [:record :rcv t] received))
              g-values (mapv (fn [policy]
                               (efe/expected-free-energy fuel (:model state)
                                                         policy history t))
                             (:policies state))
              f-values (mapv (fn [policy]
                               (free-energy/free-energy fuel (:model state)
                                                        policy history t))
                             (:policies state))
              precision-result (precision/settle-precision
                                fuel (:model state) f-values g-values t)
              with-scores (assoc updated :F f-values :G g-values
                                 :precision precision-result)]
          (if (or (= :indeterminate (:status precision-result))
                  (= :refused (:status precision-result)))
            (assoc precision-result :state with-scores)
            (let [bracket (:beta-bracket precision-result)
                  posterior-result
                  (if (= (first bracket) (second bracket))
                    (posterior/policy-posterior fuel (:model state)
                                                (first bracket) f-values g-values)
                    (posterior/policy-posterior-over-bracket
                     fuel (:model state) bracket f-values g-values))
                  action-result
                  (if (>= t (get-in state [:model :horizon]))
                    {:status :none :reason :last-step}
                    (let [masses (action/action-mass
                                  posterior-result (:policies state) t
                                  (count (get-in state [:model :actions])))]
                      (if (map? masses)
                        masses
                        (assoc (action/select-action masses) :masses masses))))
                  with-action (assoc with-scores
                                     :posterior-enclosure posterior-result
                                     :action action-result)]
              (refusal :generic-kernel-unavailable :learning
                       {:state with-action :received received}))))))))

(def required-record-keys
  #{:stop :step :rcv :smoothed :etaA :etaC :etaE
    :omegaA :omegaC :omegaD :omegaE :testValue :testBound :wholeCounts
    :dBefore :dAfter :eBefore :eAfter :dHanded})

(def lean-valid-clauses
  "The union of RunValid and Valid fields at the inspected Lean revision. The
  test independently parses RunRecord.lean and requires this inventory to
  remain complete."
  #{:step_iff :rcv_iff :smoothed_iff :index :same :before :atStop
    :chain_none :chain_some :chain_F :handed_D :smoothed_dist :smoothed_stop
    :test_iff :test_met :test_not_before :whole_present :counts_pos
    :model_A :model_C :model_D :model_E :eta_nonneg :omega_rate
    :learn_a :learn_c :learn_d :learn_e})

(defn- iff-errors [record field clause stop horizon]
  (let [entries (get record field)]
    (if-not (and (vector? entries) (= (inc horizon) (count entries)))
      [{:clause clause :detail :finite-index-shape
        :expected (inc horizon) :actual (when (vector? entries) (count entries))}]
      (keep-indexed (fn [t entry]
                      (when (not= (some? entry) (<= t stop))
                        {:clause clause :t t :stop stop :present? (some? entry)}))
                    entries))))

(defn- structural-record-errors [record]
  (let [missing (remove #(contains? record %) required-record-keys)
        steps (:step record)
        horizon (when (vector? steps) (dec (count steps)))
        stop (:stop record)
        stop-valid? (and (integer? stop) (integer? horizon)
                         (<= 0 stop horizon))]
    (cond-> (if (seq missing)
              [{:clause :record-fields :missing (vec missing)}]
              [])
      (not stop-valid?)
      (conj {:clause :stop :value stop :horizon horizon})

      stop-valid?
      (into (mapcat (fn [[field clause]]
                      (iff-errors record field clause stop horizon))
                    [[:step :step_iff] [:rcv :rcv_iff]
                     [:smoothed :smoothed_iff] [:testValue :test_iff]]))

      (and stop-valid? (vector? steps))
      (into (keep-indexed (fn [t step-record]
                            (when (and (some? step-record)
                                       (contains? step-record :step)
                                       (not= t (:step step-record)))
                              {:clause :index :t t :recorded (:step step-record)}))
                          steps)))))

(defn- present-option? [value]
  (some? value))

(defn- checked-lean-clauses [record]
  (let [steps (:step record)
        present (when (vector? steps) (filterv present-option? steps))]
    (cond-> #{:step_iff :rcv_iff :smoothed_iff :test_iff}
      (and (seq present) (every? #(contains? % :step) present))
      (conj :index))))

(defn- remove-checked-clause [clauses clause]
  (disj clauses clause))

(defn ^{:spec/lean "DarkTower.AIF.TrialRecord.Valid"} check-record
  "Check the structural TrialRecord clauses presently available. Returns
  :invalid-record for a failed structural clause, and otherwise refuses
  :record-validation-incomplete with the unproved TrialRecord.Valid clauses.
  It never silently treats unchecked clauses as true."
  [record]
  {:pre [(or (map? record) (vector? record))] :post [(map? %)]}
  (let [errors (if (map? record)
                 (structural-record-errors record)
                 [{:clause :record-fields :value record}])
        checked (if (map? record) (checked-lean-clauses record) #{})]
    (if (seq errors)
      {:status :refused :reason :invalid-record :errors (vec errors)
       :checked checked :unchecked (reduce remove-checked-clause lean-valid-clauses checked)}
      (refusal :record-validation-incomplete :record-validity
               {:shape-checked [:stop :record-fields]
                :checked checked
                :unchecked (reduce remove-checked-clause lean-valid-clauses checked)}))))

(defn ^{:spec/lean "DarkTower.AIF.TrialRecord"} finish
  "Stop a trial and return its current record. Learning is required by the
  generic contract but unavailable, so the record accompanies a typed refusal."
  [state]
  {:pre [(map? state)] :post [(map? %)]}
  (if-not (= :active (:phase state))
    {:status :refused :reason :trial-not-active :state state}
    (let [t (:t state)
          stop (if (pos? t) (dec t) 0)
          record (assoc (:record state) :stop stop)]
      (refusal :generic-learning-unavailable :learning
               {:record record
                :state (assoc state :phase :stopped :record record)}))))
