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
            [futon2.aif.generic.belief-reuse :as reuse]
            [futon2.aif.generic.efe :as efe]
            [futon2.aif.generic.free-energy :as free-energy]
            [futon2.aif.generic.likelihood-precision :as lp]
            [futon2.aif.generic.likelihood-precision-carry :as kinds]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.posterior :as posterior]
            [futon2.aif.generic.precision :as precision]
            [futon2.aif.generic.rollout-record :as rollout-record]
            [futon2.aif.generic.run-record :as run-record]
            [futon2.aif.generic.run-settings :as settings]
            [futon2.aif.generic.transition-counts :as transitions]))

(def missing-pieces
  [{:piece :record-validity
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

(defn- ^{:spec/lean "DarkTower.AIF.QTrialRecord.dHanded"} empty-record
  [{:keys [D E horizon handed-D counts-source]}]
  {:pre [(integer? horizon) (>= horizon 0) (map? E)]}
  {:stop nil
   :step (vec (repeat (inc' horizon) nil))
   :rcv (vec (repeat (inc' horizon) nil))
   :smoothed (vec (repeat (inc' horizon) nil))
   :etaA nil :etaC nil :etaE nil
   :omegaA nil :omegaC nil :omegaD nil :omegaE nil
   :testValue (vec (repeat (inc' horizon) nil))
   :testBound nil
   :wholeCounts nil
   :dBefore (if (and (some? handed-D) (some? counts-source)) (:d counts-source) D)
   :dAfter nil
   :eBefore (:weights E) :eAfter nil
   :dHanded handed-D})

(def partial-step-missing-fields
  [:FBefore :logEvidence :F :risk :ambiguity :novelty :G :logE
   :logPosterior :posterior :logPrior :policyPrior :beta :stateEstimate
   :action :handedDown :handedFirst])

(defn- recorded-habits
  "Step E values. RunRecord.lean model_E defines each step's E as
  R.eBefore p, so when the model was derived from counts, writing E from
  eBefore executes the defining computation: QuantityStatus.computed.
  A directly supplied model has no eBefore counts behind E, and no Lean
  QuantityStatus names a caller-supplied value, so it stays :missing."
  [weights from-counts?]
  {:pre [(vector? weights)]}
  (mapv (fn [weight]
          {:value weight
           :status (if from-counts?
                     :computed
                     {:status :missing
                      :reason :quantity-status-unavailable})})
        weights))

(defn- preference-table [validated]
  (mapv (fn [t] (model/preference-at validated t))
        (range (inc (:horizon validated)))))

(defn- prior-under [state t]
  (if (= t 0)
    (vec (repeat (count (:policies state)) (get-in state [:model :D])))
    (mapv (fn [policy previous-belief]
            (if (nil? previous-belief)
              nil
              (reuse/predicted-state
               (get-in state [:model :B (get policy (dec t))])
               previous-belief)))
          (:policies state)
          (:beliefs state))))

(defn- partial-step-record [state received t priors beliefs]
  (let [validated (:model state)]
    (cond-> {:step t
             :A (:A validated)
             :B (:B validated)
             :D (:D validated)
             :W (:novelty validated)
             :C (preference-table validated)
             :E (recorded-habits (get-in validated [:E :weights])
                                 (contains? validated :counts-source))
             :beta0 (:beta-prior validated)
             :policy (:policies state)
             ;; Only :said reads obs. The other kinds retain an unused index 0.
             :obs (if (= :said (:kind received)) (:value received)
                      (get (get (:kind-tables state) t) :obsK 0))
             :priorUnder priors
             :belief beliefs
             :missing-fields partial-step-missing-fields}
      (= :soft (:kind received))
      (merge (assoc (dissoc received :kind) :received-kind :soft)))))

(defn- exact-rational? [value]
  (or (integer? value) (ratio? value)))

(defn ^{:spec/lean "DarkTower.AIF.Trial"} begin
  "Create a generic trial state from a direct model or exact QCounts before
  values. Counts-derived models retain their counts and required Makeup rates;
  direct models are never reverse-engineered into counts. Optional :handed-D
  is the exact first-state prior (QTrialRecord.dHanded, RationalCheckTrial.lean)."
  [input]
  {:pre [(map? input)] :post [(map? %)]}
  (let [delta-beta (:delta-beta input)
        stop-test (:stop-test input)
        record-options (:record-options input)
        validated (cond
                    (not (contains? input :delta-beta))
                    {:status :refused :reason :missing-required-input
                     :field :delta-beta}
                    (not (and (exact-rational? delta-beta) (>= delta-beta 0)))
                    {:status :refused :reason :invalid-required-input
                     :field :delta-beta :value delta-beta}
                    (and (some? stop-test)
                         (not (and (map? stop-test)
                                   (keyword? (:statistic stop-test))
                                   (exact-rational? (:bound stop-test)))))
                    {:status :refused :reason :invalid-required-input
                     :field :stop-test :value stop-test}
                    (contains? input :counts) (model/model-from-counts input)
                    (and (= :ok (:status input))
                         (or (= :learned (:carry/b input)) (= :learned (:carry/precision input))))
                    (model/model-from-counts (assoc (assoc input :counts (:counts-source input))
                                                    :rates (:rates-source input)))
                    (or (model/learned-transitions? input) (model/learned-precision? input))
                    (model/model-from-counts input)
                    (and (= :ok (:status input)) (not (contains? input :handed-D))) input
                    :else (model/make-model input))]
    (if (or (= :refused (:status validated)) (= :indeterminate (:status validated)))
      validated
      (let [ps (:policy-order validated)
            state {:status :ok
         :phase :active
         :t 0
         :model validated
         :policies ps
         :beliefs (vec (repeat (count ps) (:D validated)))
         :observations []
         :delta-beta delta-beta
         :stop-test stop-test
         :record-options record-options
         :counts-source (:counts-source validated)
         :rates-source (:rates-source validated)
         :record (empty-record validated)}]
        (if (= :learned (:carry/precision validated))
          (assoc state :kind-tables (vec (repeat (inc' (:horizon validated)) nil)))
          state)))))

(defn- refusal-value? [value]
  (and (map? value) (= :refused (:status value))))

(defn- validate-receipt [state received]
  {:pre [(map? state) (map? received)]
   :post [(map? %)]}
  (cond
    (or (= :stopped-by-test (:phase state)) (= :stopped-at-horizon (:phase state)))
    {:status :refused :reason :trial-stopped :stop (:stop state) :state state}

    (not (= :active (:phase state)))
    {:status :refused :reason :trial-not-active :state state}

    (and (= :soft (:kind received))
         (model/soft-error received (count (get-in state [:model :states]))))
    (assoc (model/soft-error received (count (get-in state [:model :states]))) :state state)

    (and (= :soft (:kind received))
         (not= (count (:l received)) (count (get-in state [:model :observations]))))
    {:status :refused :reason :invalid-soft-likelihood :detail :outcome-length :state state}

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
    (let [error (when (= :soft (:kind received))
                  (run-record/soft-admission-error received (:record-options state)))]
      (if error (assoc error :state state) {:status :ok}))))

(defn- step* [fuel state received]
  {:pre [(int? fuel) (>= fuel 0) (map? state) (map? received)]
   :post [(map? %)]}
  (let [admission (validate-receipt state received)]
    (if (refusal-value? admission)
      admission
      (let [t (:t state)
          history (conj (:observations state) received)
          priors (prior-under state t)
          beliefs (mapv #(belief/belief-under (:model state) % history t)
                        (:policies state))
          failed-values (filter refusal-value? beliefs)
          failed (first failed-values)]
      (if (some? failed)
        (assoc failed :state state)
        (let [updated (-> state
                          (assoc :beliefs beliefs :observations history)
                          (update :t inc)
                          (assoc-in [:record :rcv t] received)
                          (assoc-in [:record :step t]
                                    (partial-step-record state received t priors beliefs)))
              g-values (efe/expected-free-energies fuel (:model state)
                                                    (:policies state) history t)
              f-values (mapv (fn [policy]
                               (free-energy/free-energy fuel (:model state)
                                                        policy history t))
                             (:policies state))
              context {:policies (:policies state) :observations history}
              precision-result (precision/settle-precision
                                fuel (:model state) f-values g-values t
                                context (:delta-beta state))
              with-scores (-> updated
                              (assoc :F f-values :G g-values
                                     :precision precision-result)
                              (assoc-in [:record :step t :precision]
                                        precision-result))]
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
                        (let [selection (action/select-action masses)
                              certified (if (= :indeterminate (:status selection))
                                          (action/certify-tie
                                           selection (:policies state) t
                                           (precision/policy-signatures
                                            (:model state) f-values g-values t
                                            context precision-result))
                                          selection)]
                          (assoc certified :masses masses)))))
                  with-action (-> with-scores
                                  (assoc :posterior-enclosure posterior-result
                                         :action action-result)
                                  (assoc-in [:record :step t :engine-action]
                                            action-result))
                  stop-test (:stop-test state)
                  options (merge {:n 256 :fuel fuel} (:record-options state))
                  assembled (if (some? stop-test)
                              (rollout-record/assemble-step
                               fuel (:model state)
                               (get-in with-action [:record :step t]) history options)
                              nil)
                  statistic (if (and (some? stop-test) (not (refusal-value? assembled))
                                     (not= :indeterminate (:status assembled)))
                              (run-record/stopping-statistic
                               (:statistic stop-test) assembled
                               (subvec (get-in with-action [:record :step]) 0 t))
                              nil)
                  met? (and (some? stop-test) (number? statistic)
                            (<= statistic (:bound stop-test)))
                  at-horizon? (>= t (get-in state [:model :horizon]))
                  stopped-state (cond
                                met? (assoc with-action :phase :stopped-by-test
                                            :stop t :test-values
                                            (assoc (vec (repeat (inc t) nil)) t statistic))
                                at-horizon? (assoc with-action :phase :stopped-at-horizon
                                                   :stop t)
                                :else with-action)
                  final-state (if (and (= :first-state-uncertainty (:statistic stop-test))
                                       (number? statistic))
                                (assoc stopped-state :test-values
                                       (conj (get state :test-values []) statistic))
                                stopped-state)]
              (cond
                (or (refusal-value? assembled) (= :indeterminate (:status assembled)))
                (assoc assembled :state with-action)
                (refusal-value? statistic) (assoc statistic :state state)
                :else {:status :ok :state final-state :received received})))))))))

(defn- kind-reading [initial received]
  {:pre [(map? initial) (vector? (:Ck initial)) (map? received)]}
  (case (:kind received)
    :nothing {:status :ok :receipt received
              :table {:obsK 0 :rcvK false :vecK (vec (repeat (count (:Ck initial)) 0))}}
    :said (lp/point-reading (:Az initial) received)
    :could-not-say {:status :refused :reason :could-not-say-unmodeled}
    {:status :refused :reason :QKinds/point-or-nothing-required}))

(defn- step-kind [fuel state received]
  {:pre [(int? fuel) (>= fuel 0) (map? state) (map? received)]}
  (let [initial (get-in state [:model :kind-prior :initial])
        t (:t state)
        tables (:kind-tables state)]
    (cond
      (not= :active (:phase state)) (validate-receipt state received)
      (not (and (map? initial) (vector? (:Ck initial)) (vector? tables)
                (integer? t) (>= t 0) (< t (count tables))))
      {:status :refused :reason :QKinds/trace-shape :state state}
      :else
      (let [point (kind-reading initial received)]
        (if (not= :ok (:status point))
          (assoc point :state state)
          (let [table (merge initial (:table point))
                input (assoc state :kind-tables (assoc tables t table))
                result (step* fuel input (:receipt point))]
            (if (and (= :refused (:status result)) (= input (:state result)))
              (assoc result :state state)
              result)))))))

(defn ^{:spec/lean "DarkTower.AIF.Trial.beliefUnder"} step
  "Run generic perception, F, G, precision and action selection for one turn,
  then return the typed learning refusal with the updated state. `Received.nothing`
  adds no observation count; its belief is the unconditioned B prediction
  (Received.lean:40-50)."
  [fuel state received]
  {:pre [(int? fuel) (>= fuel 0) (map? state) (map? received)]
   :post [(map? %)]}
  (if (= :learned (get-in state [:model :carry/precision]))
    (step-kind fuel state received)
    (step* fuel state received)))

(defn- same-step-model? [left right]
  (and (= (:A left) (:A right))
       (= (:B left) (:B right))
       (= (:D left) (:D right))
       (= (:W left) (:W right))
       (= (:C left) (:C right))
       (= (mapv :value (:E left)) (mapv :value (:E right)))
       (= (:beta0 left) (:beta0 right))
       (= (:policy left) (:policy right))))

(defn- stored-errors [record]
  (let [stop (:stop record)]
    (if (not (integer? stop))
      [{:clause :QStored :part :stop :value stop}]
      (vec
       (mapcat
        (fn [t]
          (let [expected (<= t stop)
                step-record (get-in record [:step t])
                received (get-in record [:rcv t])]
            (cond-> []
              (not= expected (some? step-record))
              (conj {:clause :QStored :part :step_iff :t t})
              (not= expected (some? received))
              (conj {:clause :QStored :part :rcv_iff :t t})
              (and (some? step-record) (not= t (:step step-record)))
              (conj {:clause :QStored :part :index :t t
                     :recorded (:step step-record)}))))
        (range (count (:step record))))))))

(defn- same-errors [record]
  (let [steps (filterv some? (:step record))
        first-step (first steps)]
    (vec
     (keep-indexed (fn [index step-record]
                     (when (not (same-step-model? first-step step-record))
                       {:clause :QSame :step index}))
                   steps))))

(defn- chain-errors-for-policy [delta current next-record policy-index]
  (let [belief-vector (get (:belief current) policy-index)
        next-prior (get (:priorUnder next-record) policy-index)]
    (cond
      (nil? belief-vector)
      (if (nil? next-prior)
        []
        [{:clause :QChain :part :chain_none :policy policy-index}])

      (nil? next-prior)
      [{:clause :QChain :part :chain_some :policy policy-index}]

      :else
      (let [t (:step current)
            action-index (get-in current [:policy policy-index t])
            pushed (belief/predicted-state (get-in current [:B action-index]) belief-vector)]
        (vec
         (mapcat (fn [state-index]
                   (let [stored (get next-prior state-index)
                         exact (get pushed state-index)]
                     (cond-> []
                       (> (abs (- stored exact)) delta)
                       (conj {:clause :QChain :part :chain_some
                              :policy policy-index :state state-index})
                       (not= (= stored 0) (= exact 0))
                       (conj {:clause :QChain :part :zero_iff
                              :policy policy-index :state state-index}))))
                 (range (count pushed))))))))

(defn- chain-errors [record delta]
  (let [stop (:stop record)]
    (if (not (integer? stop))
      [{:clause :QChain :part :stop :value stop}]
      (vec
       (mapcat (fn [t]
                 (let [current (get-in record [:step t])
                       next-record (get-in record [:step (inc t)])]
                   (if (and (some? current) (some? next-record))
                     (let [error (rollout-record/chain-move-error current t)]
                       (if error
                         [(assoc error :clause :QChain)]
                         (mapcat (fn [policy-index]
                                   (chain-errors-for-policy delta current next-record policy-index))
                                 (range (count (:policy current))))))
                     [])))
               (range stop))))))

(defn ^{:spec/lean "DarkTower.AIF.QTrialRecord.QRunValid"} check-exact-chain
  "Check exactly the currently emitted QStored, QSame, and belief portion of
  QChain (RationalCheckTrial.lean:399-436). Vector position i represents Fin i;
  exact ratios represent Q embedded in R. The result remains incomplete:
  smoothed/testValue storage, QChain.chain_F, and all other QRunValid clauses
  are named in :unchecked rather than accepted vacuously."
  [record delta]
  {:pre [(map? record) (number? delta) (exact-rational? delta) (not (neg? delta))]
   :post [(map? %)]}
  (let [stored (stored-errors record)
        same (same-errors record)
        chain (chain-errors record delta)
        errors (vec (concat stored same chain (run-record/soft-record-errors record)))
        present-steps (filterv some? (:step record))
        rollout-checked? (and (seq present-steps)
                              (every? (fn [step-record]
                                        (= true (:rollout-valid? step-record)))
                                      present-steps))
        belief-checked? (and (seq present-steps)
                             (every? (fn [step-record]
                                       (= true (:belief-valid? step-record)))
                                     present-steps))
        gsum-checked? (and (seq present-steps)
                           (every? (fn [step-record]
                                     (= true (:gsum-valid? step-record)))
                                   present-steps))
        posterior-checked? (and (seq present-steps)
                                (every? (fn [step-record]
                                          (= true (:posterior-valid? step-record)))
                                        present-steps))
        action-checked? (and (seq present-steps)
                             (every? (fn [step-record]
                                       (and (= true (:action-valid? step-record))
                                            (= true (:handed-valid? step-record))))
                                     present-steps))]
    {:status :refused
     :reason (if (seq errors) :invalid-record :record-validation-incomplete)
     :errors errors
     :clauses {:QStored (if (seq stored) :failed :passed)
               :QSame (if (seq same) :failed :passed)
               :QChain (if (seq chain) :failed :passed)}
     :checked (cond-> [:QStored/step_iff :QStored/rcv_iff :QStored/index
                       :QSame :QChain/chain_none :QChain/chain_some
                       :QChain/zero_iff]
                rollout-checked? (conj :QRolloutValid)
                belief-checked? (conj :QBeliefRcv)
                gsum-checked? (conj :QGSum)
                posterior-checked? (conj :QPosterior)
                action-checked? (conj :QAction :QHanded))
     :unchecked (cond-> [:QStored/smoothed_iff :QStored/test_iff :QChain/chain_F
                         :QSteps :QRunState :QTest]
                  (not rollout-checked?) (conj :QRolloutValid)
                  (not belief-checked?) (conj :QBeliefRcv)
                  (not gsum-checked?) (conj :QGSum)
                  (not posterior-checked?) (conj :QPosterior)
                  (not action-checked?) (conj :QAction :QHanded))}))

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

(defn- count-fields [record]
  (let [whole (:wholeCounts record)
        a (:aBefore whole)
        c (:cBefore whole)
        d (:dBefore record)
        e (:eBefore record)
        states (when (vector? d) (count d))
        outcomes (when (vector? c) (count c))
        row? #(and (vector? %) (every? number? %))
        usable? #(and (row? %) (or (empty? %) (not (zero? (reduce +' 0 %)))))]
    (cond-> []
      ;; RationalCheckTrial.lean:301–304 QWholeCounts.aBefore, aAfter, cBefore, cAfter
      (not (and (vector? a) (every? usable? a)
                (or (nil? states) (<= states (count a)))
                (or (nil? outcomes) (every? #(<= outcomes (count %)) (take (or states 0) a)))))
      (conj :aBefore)
      (not (and (vector? (:aAfter whole)) (every? row? (:aAfter whole))
                (<= (or states 0) (count (:aAfter whole)))
                (every? #(<= (or outcomes 0) (count %)) (take (or states 0) (:aAfter whole)))))
      (conj :aAfter)
      (not (usable? c)) (conj :cBefore)
      (not (row? (:cAfter whole))) (conj :cAfter)
      ;; RationalCheckTrial.lean:327–330 QTrialRecord.dBefore, dAfter, eBefore, eAfter
      (not (usable? d)) (conj :dBefore)
      (not (row? (:dAfter record))) (conj :dAfter)
      (not (row? e)) (conj :eBefore)
      (not (row? (:eAfter record))) (conj :eAfter)
      ;; RationalCheckTrial.lean:311–313 QTrialRecord.stop, step, rcv
      (not (and (integer? (:stop record)) (vector? (:step record))
                (<= 0 (:stop record)) (< (:stop record) (count (:step record))))) (conj :stop)
      (not (and (vector? (:step record))
                (every? #(or (nil? %) (and (map? %) (vector? (:A %)))) (:step record))))
      (conj :step)
      (not (and (vector? (:rcv record)) (or (seq (:rcv record)) (zero? (or states 0))))) (conj :rcv)
      ;; RationalCheckTrial.lean:108 QRcv.soft.ℓ
      (and (vector? (:rcv record))
           (some #(and (= :soft (:kind %))
                       (not (and (row? (:l %)) (<= (or outcomes 0) (count (:l %))))))
                 (:rcv record))) (conj :l)
      ;; RationalCheckTrial.lean:316 QTrialRecord.smoothed
      (not (and (vector? (:smoothed record))
                (every? #(or (nil? %) (and (row? %) (<= (or states 0) (count %))))
                        (:smoothed record)))) (conj :smoothed)
      ;; RationalCheckTrial.lean:317–323 QTrialRecord learning rates
      true (into (remove #(number? (get record %)) [:etaA :etaC :etaE :omegaA :omegaC :omegaD :omegaE])))))

(defn- count-failure [record run-verdict exception]
  (assoc (dissoc run-verdict :reads-as :soundness)
         :counts {:QCountsValid :invalid
                  :errors (run-record/fault-errors exception
                                                    #(when-not (and (instance? ArithmeticException exception)
                                                                    (#{"integer overflow" "long overflow"}
                                                                     (ex-message exception)))
                                                       (count-fields record)))}))

(defn- check-record*
  [record]
  {:pre [(or (map? record) (vector? record))] :post [(map? %)]}
  (if (contains? record :carry/precision)
    {:status :refused :reason :QKinds/side-record-required}
    (if (and (map? record) (contains? record :delta) (contains? record :delta-l))
    (let [run-verdict (run-record/check-run-valid record)]
      (run-record/checked-result
       (fn []
         (let [counts-verdict (run-record/check-counts-valid record)
               verdict (assoc run-verdict :counts
                              (if (= :refused (:status counts-verdict))
                                counts-verdict
                                {:QCounts (:QCounts counts-verdict)
                                 :QLearn (:QLearn counts-verdict)
                                 :QCountsValid (:QCountsValid counts-verdict)
                                 :errors (:errors counts-verdict)}))]
           (cond
             (and (= :valid (:run verdict))
                  (= :valid (:QCountsValid counts-verdict)))
             (-> verdict
                 (assoc :reads-as (str "TrialRecord.Valid at 3δ"
                                       (when (some #(= :soft (:kind %)) (:rcv record))
                                         ", soft receipts checked at δ/12")))
                 (assoc :soundness (if (= :first-state-uncertainty (:testStatistic record))
                                     "DarkTower.AIF.QTrialRecord.checkFirst_sound"
                                     "DarkTower.AIF.QTrialRecord.check_sound")))
             ;; Omit the proof notes when step-zero dimensions or count sizes are unreadable.
             (some (fn [error]
                     (and (= :malformed-record (:part error)) (contains? error :expected)))
                   (:errors counts-verdict))
             (dissoc verdict :reads-as :soundness)
             :else verdict)))
       #(count-failure record run-verdict %)))
    (let [errors (if (map? record)
                   (concat (structural-record-errors record)
                           (run-record/soft-record-errors record))
                   [{:clause :record-fields :value record}])
          checked (if (map? record) (checked-lean-clauses record) #{})]
      (if (seq errors)
        {:status :refused :reason :invalid-record :errors (vec errors)
         :checked checked :unchecked (reduce remove-checked-clause lean-valid-clauses checked)}
        (refusal :record-validation-incomplete :record-validity
                 {:shape-checked [:stop :record-fields]
                  :checked checked
                  :unchecked (reduce remove-checked-clause lean-valid-clauses checked)}))))))

(defn- structural-fields [record]
  (cond-> []
    (not (map? record)) (conj :record)
    ;; RunRecord.lean:389–390 TrialRecord.step and rcv
    (not (and (vector? (:step record))
              (every? #(or (nil? %) (map? %)) (:step record)))) (conj :step)
    (not (vector? (:rcv record))) (conj :rcv)
    ;; StepRecord.lean:143 StepRecord.D
    (and (vector? (:step record))
         (some #(and (= :soft (:received-kind %)) (not (vector? (:D %)))) (:step record)))
    (conj :D)))

(defn intended-settings
  "The flat settings map for a state returned by begin or retained by step."
  [state]
  {:pre [(map? state) (map? (:model state)) (vector? (:policies state))]}
  (settings/from-state state))

(defn ^{:spec/lean "DarkTower.AIF.TrialRecord.Valid"} check-record
  "Check the run and its counts. A record-only call reads its own settings
  and cannot tell which mode the caller intended.
  A second argument is the complete map described by intended-settings.
  Mismatches precede all run and count checks."
  ([record]
   (run-record/checked-result
    #(check-record* record)
    (fn [e]
      {:status :refused :reason :invalid-record
       :errors (run-record/fault-errors e #(structural-fields record))
       :checked #{} :unchecked lean-valid-clauses})))
  ([record settings]
   {:pre [(map? record) (map? settings)]}
   (let [errors (settings/mismatches record settings)]
     (if (seq errors)
       (settings/refusal errors)
       (assoc (check-record record) :settings-source :supplied)))))

(defn- kind-error [part]
  {:pre [(keyword? part)]}
  {:valid false :errors [{:part part}]})

(defn ^{:spec/lean "DarkTower.AIF.checkKinds"} check-with-kinds
  "Replay a learned record with its side bundle. Options come from the caller.
  The optional fourth argument compares the ordinary intended settings first."
  ([record bundle options]
   {:pre [(map? options)]}
   (check-with-kinds record bundle options nil))
  ([record bundle options intended]
   {:pre [(map? options) (or (nil? intended) (map? intended))]}
   (cond
     (not (map? record)) (kind-error :record_shape)
     (not= :learned (:carry/precision record)) (kind-error :precision_mode)
     (not (map? bundle)) (kind-error :kind_bundle)
     (not= :learned (:mode bundle)) (kind-error :precision_mode)
     (not (model/precision-options? options)) (kind-error :kind_options)
     (not= options (:options bundle))
     {:valid false :errors [{:part :kind_options :supplied options :recorded (:options bundle)}]}
     (not= (:n options) (:n record)) (kind-error :kind_n)
     (not= (:wholeCounts record) (:counts bundle)) (kind-error :kind_counts_link)
     (not (map? (:initial bundle))) (kind-error :kind_table_shape)
     :else
     (let [errors (when intended (settings/mismatches record intended))]
       (if (seq errors)
         {:valid false :errors errors}
         (let [result (kinds/check-kinds record bundle options)]
           (if (and (:valid result) (not= (get-in bundle [:initial :Az]) (get-in bundle [:tables 0 :Az])))
             (kind-error :kind_prior_Az)
             (assoc result :settings-source (if intended :supplied :record)))))))))

(defn- finish-kind [state record]
  {:pre [(map? state) (map? record)]}
  (let [prior (get-in state [:model :kind-prior])
        options (:options prior)
        run (run-record/check-run-valid record (intended-settings state))]
    (if (not= :valid (:run run))
      {:status :refused :reason :QKinds/run :verdict run}
      (let [bundle (run-record/kind-bundle record prior (:kind-tables state))]
        (if (not= :learned (:mode bundle))
          bundle
          (let [verdict (check-with-kinds record bundle options (intended-settings state))]
            (if (:valid verdict)
              {:record record :kinds bundle :verdict verdict
               :state (-> state (assoc :phase :stopped) (assoc :record record) (assoc :kinds bundle))}
              {:status :refused :reason :QKinds/invalid :verdict verdict})))))))

(defn ^{:spec/lean "DarkTower.AIF.QTrialRecord.checkWithTransitions"} check-with-transitions
  "Check a learned run against its side table. A missing table fails this
  entry point. The ordinary verdict remains available in :verdict."
  ([record table]
   {:pre [(map? record)]}
   (check-with-transitions record table nil))
  ([record table intended]
   {:pre [(map? record) (or (nil? intended) (map? intended))]}
   (let [verdict (if (nil? intended) (check-record record) (check-record record intended))
         side (transitions/check-table record table (:delta record))]
     {:valid (and (= :valid (:run verdict)) (= :valid (get-in verdict [:counts :QCountsValid]))
                  (:valid side))
      :verdict verdict :transition-verdict side})))

(defn- finish-learned [state record]
  {:pre [(map? state) (map? record)]}
  (let [rates (:rates-source state)
        table (transitions/make-table record (get-in state [:counts-source :b])
                                      (:eta-b rates) (:omega-b rates))]
    (if (= :refused (:status table))
      table
      (let [check (check-with-transitions record table (intended-settings state))]
        {:record record :verdict (:verdict check)
         :transitions table :transition-verdict (:transition-verdict check)
         :state (assoc (assoc (assoc state :phase :stopped) :record record) :transitions table)}))))

(defn ^{:spec/lean "DarkTower.AIF.TrialRecord"} finish
  "Stop a trial and assemble its exact rational record. Count-sourced trials
  carry QLearn after-counts and are eligible for the full QValid check; direct
  models remain explicitly :model-not-from-counts. Preserve the first-state
  prior in QTrialRecord.dHanded (RationalCheckTrial.lean:331–332)."
  [state]
  {:pre [(map? state)] :post [(map? %)]}
  (if-not (or (= :active (:phase state))
              (= :stopped-by-test (:phase state))
              (= :stopped-at-horizon (:phase state)))
    {:status :refused :reason :trial-not-active :state state}
    (let [record (run-record/assemble-run state)]
      (cond
        (or (= :refused (:status record)) (= :indeterminate (:status record))) record
        (= :learned (get-in state [:model :carry/precision])) (finish-kind state record)
        (= :learned (get-in state [:model :carry/b])) (finish-learned state record)
        :else
        (let [verdict (check-record record (intended-settings state))]
          {:record record :verdict verdict
           :state (assoc state :phase :stopped :record record)})))))
