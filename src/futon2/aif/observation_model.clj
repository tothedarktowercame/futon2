(ns futon2.aif.observation-model
  "Bounded observation-model query interface. Models are EDN, including their
   parameters and authority. The enumeration backend is the persistent oracle
   for future compiled backends; callers use query, never backend internals.
   This version admits declared synthetic experiments only, not calibration.

   Optional :parameters {id {:value exact-rational :basis record#population}}
   gives rates identity: token rates may be bare probabilities or {:param id}.
   Repeated references name ONE parameter; equal bare values do not. An id
   names an instrument and persists across re-measurement: a follow-up
   declaration changes value/basis, not id. A changed instrument convention or
   channel requires a NEW id, never a quiet redefinition. This identity rule
   governs declaration revisions; this stateless validator cannot compare history.
   Reserved instrument ids: :intake-refusal-fp, :handoff-correction-fp,
   :frame-selfcorrection-fp, :judgement-default-fp, :judgement-default-fn,
   :bad-window-p. This schema change attaches no measured rates.
   Parameter uncertainty belongs on the parameter entry later, never inline
   in rates. probability? governs :value alone, never :variance. Parameter
   metadata is retained, but variance propagation is not implemented here.

   The synthetic-provenance refusal is a gate, not a temporary nuisance:
   when calibrated rates exist (programme point 5) it WIDENS to require a
   calibration record. It is never dropped."
  (:require [clojure.set :as set]
            [futon2.aif.reading-policy-class-free-energy :as class-f]
            [futon2.aif.task-learning :as task-learning]
            [clojure.string :as str]
            [futon2.aif.cascade-g :as cascade-g]
            [futon2.aif.cascade-model-manifest :as m]
            [futon2.aif.matched-observation-evidence :as evidence]
            [futon2.aif.outcome-modalities :as om]))

(def max-tokens 10)

(defn refuse! [kind data]
  (throw (ex-info (name kind) (merge {:status :missing :kind kind} data))))

(defn- probability? [x]
  (and (or (integer? x) (ratio? x)) (<= 0 x 1)))

(defn- require-parameters! [model]
  (when (contains? model :parameters)
    (when-not (and (map? (:parameters model))
                   (every? (fn [[id entry]]
                             (and (keyword? id) (map? entry)
                                  (probability? (:value entry))
                                  (string? (:basis entry))
                                  (not (str/blank? (:basis entry)))))
                           (:parameters model)))
      (refuse! :invalid-model-parameters {:parameters (:parameters model)}))))

(defn- rate-value! [parameters value]
  (cond
    (probability? value) value
    (and (map? value) (= #{:param} (set (keys value))))
    (if (contains? parameters (:param value))
      (get-in parameters [(:param value) :value])
      (refuse! :unknown-observation-parameter {:param (:param value)}))
    :else (refuse! :invalid-model-rates {:rate value})))

(defn- require-rates! [universe rates parameters]
  (when-not (map? rates)
    (refuse! :invalid-model-rates {:rates rates}))
  (when (or (contains? rates :variance)
            (some #(and (map? %) (or (contains? % :variance)
                                     (some (fn [v] (and (map? v) (contains? v :variance)))
                                           (vals %)))) (vals rates)))
    (refuse! :inline-rate-variance {:rates rates}))
  (when-not (and (map? rates) (= universe (set (keys rates)))
                 (every? map? (vals rates)))
    (refuse! :invalid-model-rates {:rates rates}))
  (update-vals rates (fn [r] (-> r
                                (update :false-neg #(rate-value! parameters %))
                                (update :false-pos #(rate-value! parameters %))))))

(defn- modality-preference?
  "A factorised schedule entry {:completion c1 :relevance c2}: each
  modality is a normalised distribution over its own levels (Q9 build 3;
  AUTH-q9-task-choice-factorized-c-2026-12-12)."
  [entry]
  (and (map? entry)
       (contains? entry :completion)
       (contains? entry :relevance)
       (let [{:keys [completion relevance]} entry]
         (and (map? completion) (map? relevance)
              (every? #(contains? om/completion-levels %) (keys completion))
              (every? #(contains? om/relevance-levels %) (keys relevance))
              (every? probability? (vals completion))
              (every? probability? (vals relevance))
              (= 1 (reduce + (vals completion)))
              (= 1 (reduce + (vals relevance)))))))

(defn validate!
  "Validate a declared bounded model. No rate, independence or authority default."
  [{:keys [schema backend kind universe rates components provenance parameters
            horizon class-universe acceptance target-class class-preference
            progress-tokens want progress-preference] :as model}]
  (when-not (= :wm/observation-model-v1 schema)
    (refuse! :invalid-model-schema {}))
  (when-not (= :exact-enumeration backend)
    (refuse! :unsupported-observation-backend {:backend backend}))
  (when-not (if (contains? #{:class-emission :progress-count} kind)
              ;; The class model never enumerates the token powerset -- its
              ;; risk lives over at most five classes -- so the enumeration
              ;; backend's token bound does not apply; only set-ness does.
              (set? universe)
              (and (set? universe) (<= 1 (count universe) max-tokens)))
    (refuse! :observation-universe-out-of-bounds
             {:limit (when-not (contains? #{:class-emission :progress-count} kind) max-tokens)}))
  (when-not (and (= :synthetic (:status provenance))
                 (false? (:calibrated provenance))
                 (string? (:source provenance)) (seq (:source provenance)))
    (refuse! :synthetic-provenance-required {}))
  (require-parameters! model)
  (case kind
    :exact-checks
    (let [resolved (require-rates! universe rates parameters)]
        (when-not (every? #(and (zero? (:false-neg %))
                                (zero? (:false-pos %))) (vals resolved))
          (refuse! :nonzero-checkable-rate {})))
    :independent-judgement (require-rates! universe rates parameters)
    :coupled-judgement
    (do
      (when-not (and (vector? components) (seq components)
                     (every? #(and (some? (:id %))
                                   (probability? (:weight %))) components)
                     (= (count components) (count (set (map :id components))))
                     (= 1 (reduce + (map :weight components))))
        (refuse! :invalid-common-cause-mixture {}))
      (doseq [component components]
        (require-rates! universe (:rates component) parameters)))
    :class-emission
    (do
      (when-not (and (pos-int? horizon) (<= horizon 10))
        (refuse! :invalid-class-horizon {:horizon horizon}))
      (when-not (= [:focused :related :unrelated :stop-the-line
                    :ending/not-yet-evaluated] class-universe)
        (refuse! :invalid-class-universe {:class-universe (:class-universe model)}))
      (when-not (and (set? acceptance) (set/subset? acceptance universe))
        (refuse! :invalid-class-acceptance {:acceptance acceptance}))
      (when-not (and (map? target-class)
                     (every? #(contains? #{:focused :related :unrelated :unknown} (val %)) target-class))
        (refuse! :invalid-target-class {:target-class target-class}))
      (when-not (and (map? class-preference)
                     (= (set (range 1 (inc horizon))) (set (keys class-preference)))
                     (every? (fn [[_pref-tau pref]]
                               (modality-preference? pref))
                             class-preference))
        (refuse! :invalid-class-preference {:class-preference class-preference})))
    :progress-count
    (do
      (when-not (and (pos-int? horizon) (<= horizon 10))
        (refuse! :invalid-progress-horizon {:horizon horizon}))
      (when-not (and (set? progress-tokens) (set/subset? progress-tokens universe)
                     (set? want) (set/subset? want universe))
        (refuse! :invalid-progress-domain
                 {:progress-tokens progress-tokens :want want}))
      (when-not (and (map? progress-preference)
                     (= (set (range 1 (inc horizon))) (set (keys progress-preference)))
                     (every? (fn [[_ pref]]
                               (and (map? pref) (seq pref)
                                    (every? (fn [[[n met?] p]]
                                              (and (int? n) (<= 0 n (count progress-tokens))
                                                   (boolean? met?) (number? p)
                                                   (Double/isFinite (double p))
                                                   (<= 0 p 1))) pref)
                                    (< (Math/abs (- 1.0 (double (reduce + (vals pref)))))
                                       1.0e-10)))
                             progress-preference))
        (refuse! :invalid-progress-preference
                 {:progress-preference progress-preference})))
    (refuse! :unknown-observation-model {:kind-declared kind}))
  model)

(defn- state! [model state]
  (when-not (and (set? state) (set/subset? state (:universe model)))
    (refuse! :state-outside-model {:state state})))

(defn- belief! [model belief]
  (when-not (and (map? belief) (seq belief) (m/normalized-exact? belief))
    (refuse! :invalid-state-belief {:belief belief}))
  (doseq [s (keys belief)] (state! model s)))

(defn- event! [model {:keys [present absent] :as event}]
  (when-not (and (map? event) (set? present) (set? absent)
                 (empty? (set/intersection present absent))
                 (set/subset? (set/union present absent) (:universe model)))
    (refuse! :invalid-observation-event {:event event})))

(defn- row [model state]
  (if (= :coupled-judgement (:kind model))
    (apply merge-with +
           (for [{:keys [weight rates]} (:components model)]
             (update-vals (m/observation-distribution
                           (require-rates! (:universe model) rates (:parameters model)) state)
                          #(* weight %))))
    (m/observation-distribution
     (require-rates! (:universe model) (:rates model) (:parameters model)) state)))

(defn- predictive [model belief]
  (apply merge-with +
         (for [[state mass] belief]
           (update-vals (row model state) #(* mass %)))))

(defn- event-probability [distribution {:keys [present absent]}]
  (reduce + 0 (for [[o p] distribution
                    :when (and (set/subset? present o)
                               (empty? (set/intersection absent o)))] p)))

(defn- ordered [distribution]
  (sort-by (fn [[state _]] (pr-str (if (set? state) (sort-by pr-str state) state))) distribution))

(defn entropy
  "Natural-log entropy; zero masses contribute zero."
  [distribution]
  (- (reduce + 0.0 (for [[_ p] (ordered distribution) :when (pos? p)]
                     (* (double p) (Math/log (double p)))))))

(defn- observation!
  [model observation context]
  (when-not (= :observed (:status observation))
    (refuse! :missing-observation {:observation observation}))
  (when-not (and (some? (:occurrence-id context))
                 (pos-int? (:tau context))
                 (= (select-keys observation [:occurrence-id :tau])
                    (select-keys context [:occurrence-id :tau])))
    (refuse! :observation-context-mismatch
             {:observation observation :prediction-context context}))
  (event! model observation)
  (when (empty? (set/union (:present observation) (:absent observation)))
    (refuse! :missing-observation {:observation observation})))

(defn- emit-terminal
  "The terminal emission under the model's A.  A model carrying :a-counts
  (cascade-shape-g/class-emission-model's 8-arity, E-kimi-task-580) composes
  the one-hot terminal class with task-learning/emit-learned: the emission is
  the learned column A(·|ĉ), not the one-hot.  A model without :a-counts is
  the one-hot synthetic A, unchanged.  Called ONLY on terminal emissions —
  the pre-horizon {:ending/not-yet-evaluated 1} is returned by class-of-state
  before this is consulted."
  [model onehot]
  (if (contains? model :a-counts)
    (task-learning/emit-learned (:a-counts model) onehot)
    onehot))

(defn- possible-terminal-costs
  "The terminal cost each completed relevance would pay under MODEL's own
  horizon entry {:completion c1 :relevance c2}, summed per modality as the
  scorer sums them: -ln c1(:completed) - ln c2(r) (Q9 build 3). A horizon
  entry that is not factorised states no costs: the scorer would refuse it."
  [model]
  (let [entry (get-in model [:class-preference (:horizon model)])]
    (if (modality-preference? entry)
      (into {} (for [r [:focused :related :unrelated]]
                 [r (- (+ (Math/log (double (get-in entry [:completion :completed] 0)))
                          (Math/log (double (get-in entry [:relevance r] 0)))))]))
      {:status :absent :reason :terminal-entry-not-factorised})))

(defn- class-of-state
  "PROOF-wm-works 1.3 handoff A (codex-20): the CANDIDATE's own target's
   ending class. Before the horizon every state emits
   :ending/not-yet-evaluated UNCONDITIONALLY (an acceptance reached early is
   still not-yet-evaluated: only the horizon's state is the ending). At the
   horizon a state carrying an acceptance token of the candidate's OWN target
   takes that target's class -- tokens of other targets are never averaged
   in and never count as this candidate's ending -- and a state carrying none
   of its target's acceptance is :stop-the-line per Joe's ruling
   (unmeasured/not reached), unless the model declares
   :no-acceptance-ending (E-kimi-task-592: the stopping policy's channel
   emits the null outcome :ending/not-yet-evaluated instead). One target per
   candidate. When the model carries
   :a-counts (E-kimi-task-580) the terminal one-hot is composed with
   task-learning/emit-learned: the emission is the learned column A(·|ĉ), a
   genuine distribution; without :a-counts the emission is the deterministic
   one-hot."
  [{:keys [acceptance target-class] :as model} state target terminal?]
  (if-not terminal?
    {:ending/not-yet-evaluated 1}
    (let [own (some (fn [token] (when (and (= target (first token))
                                           (contains? state token))
                                  token))
                    acceptance)]
      ;; codex-20 ruling, handoff B: a target whose relation genuinely cannot
      ;; be resolved gets NO scalar G -- no stop-the-line scoring, no worst
      ;; case, no averaging, no uniform, no exclusion. The refusal carries
      ;; the possible terminal costs under Joe's C so the certificate states
      ;; them; selection proceeds only over candidates that have a scalar.
      ;; SelectionR1 (E4): a model carrying :benefit-below-token (task
      ;; selection only) ends the pick in its class only while the pick's
      ;; linked benefit is below CAPABILITY; without the token the ending is
      ;; :unrelated. Reading-policy models carry no such key and are unchanged.
      (let [c (and own (contains? target-class target) (get target-class target))]
        (cond
          (= :unknown c)
          (refuse! :class-unknown-no-scalar-g
                   {:target target
                    :possible-costs (possible-terminal-costs model)})

          (and c (contains? model :benefit-below-token)
               (not (contains? state (:benefit-below-token model))))
          (emit-terminal model {:unrelated 1})

          c (emit-terminal model {c 1})

          ;; R14 stopping (E-kimi-task-592): the stopping policy's own
          ;; channel declares that reaching no acceptance is the null
          ;; outcome -- Smith 2022 :514, the 'null' (starting) outcome is
          ;; "no preference for or against" -- not the machine-side
          ;; stop-the-line failure class. Pick models carry no such key and
          ;; keep :stop-the-line (Joe's ruling, unmeasured/not reached).
          (:no-acceptance-ending model)
          (emit-terminal model {(:no-acceptance-ending model) 1})

          :else (emit-terminal model {:stop-the-line 1}))))))

(defn- class-predictive
  [{:keys [horizon] :as model} belief tau target]
  (let [terminal? (>= tau horizon)]
    (apply merge-with +
           (for [[state mass] belief]
             (update-vals (class-of-state model state target terminal?) #(* mass %))))))

(defn- refused! [kind data]
  (throw (ex-info (name kind) (merge {:status :refused :kind kind} data))))

(defn condition-on-class
  "R14 piece 5a: the posterior over states given one observed terminal
  ending class O under the class-emission model's A:

      belief'(s) ∝ belief(s) · P(O | s)

  (SPM spm_MDP_VB_X.m:804-880, the likelihood term for an observed epoch
  j ≤ t).  P(O | s) is class-of-state at the horizon: the one-hot class
  without :a-counts, or the learned column A(·|ĉ) (task-learning/
  emit-learned) when the model carries :a-counts.  States whose P(O | s) is
  0 are dropped; the rest are renormalised.  Exact rationals in, exact
  rationals out.

  When every state has P(O | s) = 0 the belief is returned UNCHANGED with
  :status :prediction-missed and :log-floor :spm-log: SPM's spm_log is
  log(A + 1e-16) (:1279-1282), so the likelihood term is the same constant
  for every state, is removed by v - mean(v) (:866), and the policy keeps
  its forward prediction.  Where some state has positive likelihood, a
  zero-likelihood state gets exactly 0 here; SPM's floor would leave it
  about 1e-16 of relative weight.

  A separate function from query's :condition op, whose :posterior is the
  belief unchanged and whose :f is the live F receipt; that op is not
  changed.  Pure.  Throws ex-info {:status :refused :kind ...} for
  :not-class-emission-model, :ending-not-terminal (O is not one of
  task-learning/terminal-classes, e.g. :ending/not-yet-evaluated),
  :missing-scoring-target and :invalid-state-belief; class-of-state's own
  :class-unknown-no-scalar-g propagates."
  [model belief target observed-class]
  (when-not (= :class-emission (:kind model))
    (refused! :not-class-emission-model {:model-kind (:kind model)}))
  (when-not (some #{observed-class} task-learning/terminal-classes)
    (refused! :ending-not-terminal {:observed-class observed-class
                                    :terminal-classes task-learning/terminal-classes}))
  (when (nil? target)
    (refused! :missing-scoring-target {:observed-class observed-class}))
  (when-not (and (map? belief) (seq belief) (m/normalized-exact? belief)
                 (every? set? (keys belief)))
    (refused! :invalid-state-belief {:belief-size (when (map? belief) (count belief))}))
  (let [weights (into {} (for [[s mass] belief]
                           [s (* mass (get (class-of-state model s target true)
                                           observed-class 0))]))
        evidence (reduce + 0 (vals weights))
        base {:law :bayes-on-class-emission
              :observed-class observed-class :target target
              :a-source (if (contains? model :a-counts) :learned :one-hot-synthetic)
              :evidence evidence}]
    (if (zero? evidence)
      (assoc base :status :prediction-missed :posterior belief :log-floor :spm-log)
      (assoc base :status :conditioned
             :posterior (into {} (for [[s w] weights :when (pos? w)] [s (/ w evidence)]))))))

(defn- class-preference-for
  [model tau]
  (let [pref (get-in model [:class-preference tau])]
    (when-not (and (map? pref) (seq pref))
      (refuse! :invalid-class-preference {:tau tau :preference pref}))
    pref))

(defn- ->exact-rational
  "The exact rational a finite number represents (doubles rationalize to
   their exact binary value); anything else is refused, never rounded."
  [x]
  (cond
    (or (integer? x) (ratio? x)) x
    (and (number? x) (Double/isFinite (double x))) (rationalize x)
    :else (refuse! :invalid-chance-input {:value x})))

(defn- want-chance
  "WantFreeEnergy.chance on this path: the lane's C mass READ AS A WANT
   EFFECT, chance(q, c) = sum_o q(o) * c(o), exact (rational). c(o) = 0 on a
   predicted outcome is the deferred hard-want case: chance loses that mass
   (the caller's :infinite-risk check refuses the candidate; -log 0 is never
   ranked)."
  [prediction pref]
  (reduce +' 0 (for [[o p] prediction
                     :when (pos? p)]
                 (*' (->exact-rational p) (->exact-rational (get pref o 0))))))

(defn- class-preference!
  "The schedule entry is the factorised {:completion c1 :relevance c2}
  (Q9 build 3): each modality keyed by its own levels, each NORMALISED
  (handoff A: a total inside [0,1] -- including 0 -- silently flattens
  every risk and is refused)."
  [preference]
  (when-not (modality-preference? preference)
    (refuse! :invalid-observation-preference {:preference preference}))
  preference)

(defn- progress-outcome [{:keys [progress-tokens want]} state]
  [(count (set/intersection progress-tokens state))
   (set/subset? want state)])

(defn- progress-predictive [model belief]
  (reduce (fn [out [state mass]]
            (update out (progress-outcome model state) (fnil + 0) mass))
          {} belief))

(defmulti evaluate
  "Backend dispatch. query validates and records the model around this method."
  (fn [model _request] (:backend model)))

(defmethod evaluate :exact-enumeration
  [model {:keys [op state belief event observation context preference tau target]}]
  (cond
    (= :class-emission (:kind model))
    (case op
      :score
      (do
        ;; Class check: a valid distribution over SET states. The token-
        ;; universe subset check is a token-model concern; the class model
        ;; reads states only for acceptance-token membership.
        (when-not (and (map? belief) (seq belief) (m/normalized-exact? belief)
                       (every? set? (keys belief)))
          (refuse! :invalid-state-belief {:belief belief}))
        (let [_ (when (nil? target)
                  (refuse! :missing-scoring-target
                           {:reason "class emission is per candidate: the candidate's target must travel with the score query"}))
              tau (or tau (:horizon model))
              pref (class-preference! (class-preference-for model tau))
              prediction (class-predictive model belief tau target)
              ;; Q9 build 3 (AUTH-q9-task-choice-factorized-c-2026-12-12):
              ;; each modality is scored on its own marginal prediction
              ;; (SPM: every modality emits every epoch, and the expected
              ;; cost is summed over modalities). Risk is the SUM of the
              ;; per-modality risks and the want chance the exact PRODUCT
              ;; of the per-modality chances, so the want term is the sum
              ;; of the per-modality -ln chances. These equal the joint
              ;; terms against C1 x C2 when the prediction factorises
              ;; (Lean DarkTower.WarMachine.OutcomeModalities.risk_prod:
              ;; point masses, or mass on completed endings only); a
              ;; prediction mixing completed and stopped/null endings is
              ;; correlated across the modalities and the sums differ from
              ;; the joint terms (correlated_risk_ne_sum; pinned in
              ;; outcome-modality-scoring-test).
              marginals (om/marginals prediction)
              risk-completion (m/outcome-risk (ordered (:completion marginals))
                                              (:completion pref))
              risk-relevance (m/outcome-risk (ordered (:relevance marginals))
                                             (:relevance pref))
              risk (if (or (= :infinite risk-completion)
                           (= :infinite risk-relevance))
                     :infinite
                     (+ risk-completion risk-relevance))
              terminal? (>= tau (:horizon model))
              ;; G' (want free energy): the lane's C read as a want effect.
              ;; chance is EXACT (rational); the want term is -log chance as
              ;; a double, exactly as risk is a double today (decision 1,
              ;; E-kimi-task-438). The rational enclosure of the want term is
              ;; recorded for audit; ranking uses the double, unchanged.
              chance-completion (want-chance (:completion marginals)
                                             (:completion pref))
              chance-relevance (want-chance (:relevance marginals)
                                            (:relevance pref))
              chance (*' chance-completion chance-relevance)
              want-term (if (pos? chance)
                          (+ (- (Math/log (double chance-completion)))
                             (- (Math/log (double chance-relevance))))
                          ##Inf)
              want-term-enclosure (when (pos? chance)
                                    (let [[lo1 hi1] (cascade-g/log-bounds chance-completion)
                                          [lo2 hi2] (cascade-g/log-bounds chance-relevance)]
                                      ;; -(ln c1 + ln c2): the
                                      ;; negated sum of the two bounds.
                                      [(-' 0 hi1 hi2) (-' 0 lo1 lo2)]))
              ;; Ambiguity at step τ (Parr et al. 2022 eq. 2.6; Lean
              ;; DarkTower.WarMachine.PolicyHorizon.stepAmbiguity :38 /
              ;; rowEntropy :29; futon2 task-learning/ambiguity):
              ;; Σ_s belief(s) · H[emission(s)] where emission(s) is what
              ;; class-of-state returns for s at this τ.  A one-hot emission
              ;; (no :a-counts, or the pre-horizon
              ;; {:ending/not-yet-evaluated 1}) has H = 0 exactly, so the
              ;; one-hot synthetic model keeps ambiguity 0.0 and G
              ;; unchanged; a learned column (:a-counts, E-kimi-task-580)
              ;; contributes H[A(·|ĉ)] > 0.  Belief masses are exact
              ;; rationals; the double enters in entropy (Math/log), as
              ;; with risk above.  class-of-state may refuse
              ;; (:class-unknown-no-scalar-g) — class-predictive above has
              ;; already refused on the same inputs, so this adds no new
              ;; refusal mode.
              ambiguity (reduce + 0.0
                                (for [[state mass] belief]
                                  (* (double mass)
                                     (entropy (class-of-state model state target terminal?)))))]
          {:prediction prediction :risk risk :ambiguity ambiguity
           :chance chance :want-term want-term
           :want-term-enclosure want-term-enclosure
           :g-evaluation :class-emission
           :tau tau
           :g (cond (= :infinite risk) ##Inf
                    ;; point mass: -ln C of the single emitted class, exact;
                    ;; the emission is then a one-hot (H = 0), so this equals
                    ;; risk + ambiguity for the one-hot synthetic A. The
                    ;; factorised C contributes its two modality masses.
                    (= 1 (count (filter pos? (vals prediction))))
                    (let [outcome (first (filter #(pos? (get prediction %))
                                                 (keys prediction)))
                          {:keys [completion relevance]} (om/project outcome)]
                      (+ (- (Math/log (double (get (:completion pref) completion))))
                         (- (Math/log (double (get (:relevance pref) relevance))))))
                    :else (double (+ risk ambiguity)))}))
      :condition
      (do (when-not (and (map? belief) (seq belief) (m/normalized-exact? belief)
                         (every? set? (keys belief)))
            (refuse! :invalid-state-belief {:belief belief}))
          (let [{:keys [policy-key policy-key-carrier window sources status]
                 :as history} (:class-free-energy context)
                noncanonical? (= :policy-key-noncanonical (:status policy-key-carrier))
                unavailable? (contains? #{:history-index-absent :history-index-incomplete} status)
                _ (when-not (or noncanonical? unavailable?
                                (and policy-key (some? window) (vector? sources)))
                    (refuse! :class-free-energy-history-not-supplied
                             {:required [:policy-key :window :sources]}))
                prediction (class-predictive model belief (:horizon model) target)
                result (if unavailable?
                         (assoc (select-keys history
                                            [:status :index-path :missing-records
                                             :covered-count :record-count :window])
                                :value nil :history nil :policy-key policy-key)
                         (class-f/evaluate policy-key window sources prediction))]
            {:posterior belief :status (:status result) :f result}))
      (refuse! :unsupported-observation-query {:op op}))
    (= :progress-count (:kind model))
    (case op
      :score
      (do
        (belief! model belief)
        (let [tau (or tau (:horizon model))
              pref (get-in model [:progress-preference tau])
              prediction (progress-predictive model belief)
              risk (m/outcome-risk (ordered prediction) pref)]
          {:prediction prediction :risk risk :ambiguity 0.0
           :g-evaluation :progress-count :tau tau
           :g (if (= :infinite risk) ##Inf (double risk))}))
      :condition
      (do
        (belief! model belief)
        {:posterior belief :f {:value 0.0 :status :not-supplied
                               :reason :progress-model-unconditioned-at-selection}})
      (refuse! :unsupported-observation-query {:op op}))
    :else
  (case op
    :row (do (state! model state) {:distribution (row model state)})
    :likelihood (do (state! model state) (event! model event)
                    {:probability (event-probability (row model state) event)})
    :predict (do (belief! model belief) {:distribution (predictive model belief)})
    :condition
    (do
      (belief! model belief)
      (observation! model observation context)
      (let [weights (into {} (for [[s mass] belief]
                              [s (* mass (event-probability (row model s) observation))]))
            p (reduce + (vals weights))]
        (if (zero? p)
          {:status :contradiction :kind :impossible-observation
           :probability 0 :f ##Inf :observation observation :context context}
          {:probability p :f (evidence/surprisal p)
           :posterior (into {} (for [[s w] weights :when (pos? w)] [s (/ w p)]))
           :observation observation :context context})))
    :score
    (do
      (belief! model belief)
      (when-not (and (map? preference) (seq preference)
                     (every? #(and (number? %) (Double/isFinite (double %))
                                   (<= 0 % 1)) (vals preference))
                     (< (Math/abs (- 1.0 (double (reduce + (vals preference))))) 1e-10))
        (refuse! :invalid-observation-preference {}))
      (doseq [o (keys preference)] (state! model o))
      (let [prediction (predictive model belief)
            risk (m/outcome-risk (ordered prediction) preference)
            ambiguity (reduce + 0.0 (for [[s p] (ordered belief)]
                                     (* (double p) (entropy (row model s)))))
            point-mass? (= 1 (count (filter (comp pos? val) belief)))
            ;; For a point mass, risk + ambiguity = E_A[-ln C]. Aggregate
            ;; equal C values with EXACT masses before taking logs. This
            ;; preserves symmetry under token permutations instead of letting
            ;; floating summation order split mathematically tied policies.
            c-masses (reduce (fn [acc [o p]] (update acc (get preference o 0) (fnil + 0) p))
                             (sorted-map) prediction)
            cross-entropy (- (reduce + 0.0 (for [[c p] c-masses :when (and (pos? c) (pos? p))]
                                              (* (double p) (Math/log (double c))))))]
        {:prediction prediction :risk risk :ambiguity ambiguity
         :g-evaluation (if point-mass? :point-mass-cross-entropy :risk-plus-ambiguity)
         :g (cond (= :infinite risk) ##Inf
                  point-mass? cross-entropy
                  :else (+ risk ambiguity))}))
    (refuse! :unsupported-observation-query {:op op}))))

(defn query
  "One production-facing query contract, independent of representation.
   Every answer/refusal carries the exact model including synthetic authority.
   Partial events marginalize unmentioned tokens; conditioning requires at
   least one observed token and an explicit matching occurrence/horizon."
  [model request]
  (try
    (validate! model)
    (merge {:status :computed :model model :query (:op request)}
           (evaluate model request))
    (catch clojure.lang.ExceptionInfo e
      (merge {:model model :query (:op request)} (ex-data e)))))
