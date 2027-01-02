(ns futon2.aif.generic.rollout-record
  "Exact rational QRollout production and checking.

  Mirrors RationalCheckRollout.lean:62-71, :116-143 and :228-243.
  Vector position i represents Fin i and integers/ratios represent Q embedded
  in R. Logarithms alone are approximate, through LogCert; rollout states,
  outcomes, novelty and all checker residuals remain exact rationals."
  (:require [futon2.aif.generic.action :as action]
            [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.belief-reuse :as reuse]
            [futon2.aif.generic.efe :as efe]
            [futon2.aif.generic.free-energy :as free-energy]
            [futon2.aif.generic.logcert :as logcert]
            [futon2.aif.generic.logcert-reuse :as log-reuse]
            [futon2.aif.generic.record-values :as record-values]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.posterior :as posterior]))

(defn- exact-rational? [value]
  (or (integer? value) (ratio? value)))

(defn- midpoint [interval]
  {:pre [(map? interval)]}
  (let [lo (:lo interval) hi (:hi interval)]
    (if (number? lo)
      (if (number? hi)
        (/ (+' lo hi) 2)
        (throw (ex-info "Interval endpoints must be numeric"
                        {:reason :invalid-interval :value interval})))
      (throw (ex-info "Interval endpoints must be numeric"
                      {:reason :invalid-interval :value interval})))))

(defn- certify-request [n fuel request]
  (let [result (log-reuse/certify-log (:value request)
                                    {:n n :fuel fuel :delta-max n})]
    (if (= :ok (:status result))
      (assoc request
             :l (get-in result [:certificate :l])
             :delta (get-in result [:certificate :delta])
             :certificate result)
      (assoc result :path (:path request) :value (:value request)))))

(defn- first-refusal [results]
  (first (filterv (fn [result] (= :refused (:status result))) results)))

(defn- maximum-delta [results]
  (reduce (fn [largest result] (max largest (:delta result))) 0 results))

(defn- shared-cert-valid? [n delta request]
  (:valid (logcert/log-cert? n delta (:l request) (:value request))))

(defn- future-outcomes [model step-input policy-index absolute-step]
  {:pre [(map? model) (map? step-input) (integer? policy-index) (>= policy-index 0)
         (integer? absolute-step) (>= absolute-step (:step step-input))]}
  (let [t (:step step-input)
        current-belief (get (:belief step-input) policy-index)
        rest-policy (subvec (get (:policy step-input) policy-index) t)
        planning-model (assoc model :D current-belief)]
    (reuse/predicted-outcomes planning-model rest-policy (-' absolute-step t))))

(defn- log-requests [model step-input]
  (let [n-states (count (:states model))
        n-outcomes (count (:observations model))
        horizon (:horizon model)
        t (:step step-input)
        n-policies (count (:policy step-input))
        a-requests
        (vec (for [state (range n-states)
                   outcome (range n-outcomes)
                   :let [value (get-in model [:A state outcome])]
                   :when (not (zero? value))]
               {:path [:logA state outcome] :value value}))
        zero-preference
        (first (for [tau (range (inc horizon))
                     outcome (range n-outcomes)
                     :let [value (model/preference-at model tau)]
                     :when (zero? (get value outcome))]
                 {:tau tau :outcome outcome}))
        c-requests
        (vec (for [tau (range (inc horizon))
                   outcome (range n-outcomes)]
               {:path [:logC tau outcome]
                :value (get (model/preference-at model tau) outcome)}))
        pred-requests
        (vec (for [policy-index (range n-policies)
                   :when (some? (get (:belief step-input) policy-index))
                   absolute-step (range (inc t) (inc horizon))
                   :let [outcomes (future-outcomes model step-input policy-index absolute-step)]
                   outcome (range n-outcomes)
                   :let [value (get outcomes outcome)]
                   :when (not (zero? value))]
               {:path [:logPred policy-index absolute-step outcome]
                :value value}))]
    (if (some? zero-preference)
      {:status :refused :reason :zero-preference-has-no-log
       :part :logC :tau (:tau zero-preference) :outcome (:outcome zero-preference)}
      {:status :ok :requests (vec (concat a-requests c-requests pred-requests))})))

(defn- log-value
  "Index the first certificate at each path once per rollout. Missing
   paths carry zero. The certificate vector itself retains its order."
  ([certificates]
   {:pre [(sequential? certificates)]}
   (let [index (reduce (fn [m {:keys [path l]}]
                         (if (contains? m path) m (assoc m path l)))
                       {} certificates)]
     (fn [path] (get index path 0))))
  ([certificates path]
   {:pre [(sequential? certificates)]}
   ((log-value certificates) path)))

(defn ^{:spec/lean "DarkTower.AIF.QRollout"} rollout-logs
  "Certify QRollout logA, logC and logPred with one caller-supplied n.
  The shared delta-l is the maximum individual passing delta. Increasing
  delta makes all five LogCert conjuncts weaker on their proved ranges, but
  every certificate is nevertheless rechecked at the shared value."
  [model step-input options]
  {:pre [(map? model) (map? step-input) (map? options)]
   :post [(map? %)]}
  (reuse/with-rollouts model false
    (fn []
      (let [n (get options :n 256)
            fuel (:fuel options)
            collected (log-requests model step-input)]
        (cond
          (= :refused (:status collected)) collected
          (not (and (int? n) (pos? n) (int? fuel) (>= fuel 0)))
          {:status :refused :reason :invalid-rollout-log-options :options options}
          :else
          (let [certificates (mapv (fn [request] (certify-request n fuel request))
                                   (:requests collected))
                refusal (first-refusal certificates)]
            (if (some? refusal)
              refusal
              (let [delta-l (maximum-delta certificates)
                    invalid (first (filterv (fn [request]
                                              (not (shared-cert-valid? n delta-l request)))
                                            certificates))
                    by-path (log-value certificates)
                    n-states (count (:states model))
                    n-outcomes (count (:observations model))
                    horizon (:horizon model)
                    n-policies (count (:policy step-input))]
                (if (some? invalid)
                  {:status :refused :reason :shared-delta-logcert-failed
                   :path (:path invalid) :delta-l delta-l}
                  {:status :ok :n n :delta-l delta-l
                   :logA (mapv (fn [state]
                                 (mapv (fn [outcome]
                                         (by-path [:logA state outcome]))
                                       (range n-outcomes)))
                               (range n-states))
                   :logC (mapv (fn [tau]
                                 (mapv (fn [outcome]
                                         (by-path [:logC tau outcome]))
                                       (range n-outcomes)))
                               (range (inc horizon)))
                   :logPred (mapv (fn [policy-index]
                                    (mapv (fn [tau]
                                            (mapv (fn [outcome]
                                                    (by-path [:logPred policy-index tau outcome]))
                                                  (range n-outcomes)))
                                          (range (inc horizon))))
                                  (range n-policies))
                   :certificates certificates})))))))))

(defn- same-prefix? [left right start end]
  {:pre [(vector? left) (vector? right) (integer? start) (integer? end)
         (<= 0 start end (count left)) (<= end (count right))]
   :decreases (-' end start)}
  (or (= start end)
      (and (= (get left start) (get right start))
           (recur left right (inc' start) end))))

(defn- same-printed-law? [left right i]
  {:pre [(vector? left) (vector? right) (= (count left) (count right))
         (integer? i) (<= 0 i (count left))]
   :decreases (-' (count left) i)}
  (or (= i (count left))
      (let [x (get left i)
            y (get right i)]
        (and (= x y) (= (class x) (class y))
             (recur left right (inc' i))))))

(defn- earlier-prefix [step-input previous policy-index depth i]
  {:pre [(map? step-input) (vector? previous) (integer? policy-index)
         (>= policy-index 0) (integer? depth) (pos? depth)
         (integer? i) (<= 0 i (count previous))]
   :decreases (-' (count previous) i)}
  (when (< i (count previous))
    (let [t (:step step-input)]
      (if (and (some? (get previous i))
               (= (get (:belief step-input) i) (get (:belief step-input) policy-index))
               (same-printed-law? (get (:belief step-input) i)
                                  (get (:belief step-input) policy-index) 0)
               (same-prefix? (get (:policy step-input) i)
                             (get (:policy step-input) policy-index) t (+' t depth)))
        (get-in previous [i :state-rollouts (dec' depth)])
        (recur step-input previous policy-index depth (inc' i))))))

(defn- moves-from [policy start end used]
  {:pre [(integer? start) (integer? end) (<= 0 start end) (set? used)]
   :decreases (-' end start)}
  (if (= start end)
    used
    (recur policy (inc' start) end (conj used (get policy start)))))

(defn- used-moves [model step-input handoff? i used]
  {:pre [(map? model) (map? step-input) (boolean? handoff?)
         (integer? i) (<= 0 i (count (:policy step-input))) (set? used)]
   :decreases (-' (count (:policy step-input)) i)}
  (if (= i (count (:policy step-input)))
    used
    (let [t (:step step-input)
          horizon (:horizon model)
          policy (get (:policy step-input) i)]
      (recur model step-input handoff? (inc' i)
             (cond
               (>= t horizon) used
               (some? (get (:belief step-input) i)) (moves-from policy t horizon used)
               handoff? (conj used (get policy t))
               :else used)))))

(defn- prepare-transition [used action matrix]
  {:pre [(set? used) (integer? action) (>= action 0)]}
  (when (and (contains? used action) (vector? matrix))
    (belief/prepare matrix (count matrix))))

(defn ^:no-doc prepare-matrices
  "Prepare the model's used transition slices in action order, and its
   observation matrix. These values belong to this checked step alone."
  [model step-input handoff?]
  {:pre [(map? model) (map? step-input) (boolean? handoff?)]}
  (let [used (used-moves model step-input handoff? 0 #{})
        transitions (:B model)]
    {:B (mapv (fn [action] (prepare-transition used action (get transitions action)))
              (range (count transitions)))
     :A (when (and (vector? (:A model))
                   (or (seq used) (and handoff? (= 0 (:step step-input)))))
          (belief/prepare (:A model) (count (:observations model))))}))

(defn ^:no-doc prepared-push [matrix prior prepared]
  {:pre [(vector? matrix) (vector? prior) (or (nil? prepared) (map? prepared))]}
  (if prepared
    (belief/prefix-step matrix prior true prepared)
    (belief/prefix-step matrix prior true)))

(defn- prepared-projection [model law prepared]
  {:pre [(map? model) (vector? law) (or (nil? prepared) (map? prepared))]}
  (if prepared
    (belief/q-predicted-outcomes model law prepared)
    (belief/q-predicted-outcomes model law)))

(defn- prefix-laws-from [model step-input matrices policy-index previous depth laws]
  {:pre [(map? model) (map? step-input) (integer? policy-index) (>= policy-index 0)
         (map? matrices) (vector? previous) (integer? depth) (pos? depth) (vector? laws)
         (= (count laws) (dec' depth))]
   :decreases (-' (inc' (:horizon model)) (:step step-input) depth)}
  (let [t (:step step-input)
        position (+' t (dec' depth))]
    (if (>= position (:horizon model))
      laws
      (let [prior (if (= depth 1) (get (:belief step-input) policy-index) (peek laws))
            action (get-in step-input [:policy policy-index position])
            law (or (earlier-prefix step-input previous policy-index depth 0)
                    (prepared-push (get (:B model) action) prior (get (:B matrices) action)))]
        (recur model step-input matrices policy-index previous (inc' depth) (conj laws law))))))

(defn- prefix-laws [model step-input matrices policy-index previous]
  {:pre [(map? model) (map? step-input) (map? matrices) (vector? previous)
         (integer? policy-index) (>= policy-index 0)
         ;; A vector lookup can narrow an out-of-range move before indexing B.
         ;; Validate this policy even when earlier policies supply its prefixes.
         (or (>= (:step step-input) (:horizon model))
             (and (vector? (:B model))
                  (belief/valid-prefix? (get (:policy step-input) policy-index)
                                        (count (:B model)) (:horizon model) (:step step-input))))]}
  (prefix-laws-from model step-input matrices policy-index previous 1 []))

(defn- policy-rollouts [model step-input policy-index]
  {:pre [(map? model) (map? step-input) (int? policy-index) (>= policy-index 0)]}
  (prefix-laws model step-input {} policy-index []))

(defn- outcomes-from [model prepared state-rollouts i outcomes]
  {:pre [(map? model) (or (nil? prepared) (map? prepared)) (vector? state-rollouts) (integer? i) (<= 0 i (count state-rollouts))
         (vector? outcomes)]
   :decreases (-' (count state-rollouts) i)}
  (if (= i (count state-rollouts))
    outcomes
    (recur model prepared state-rollouts (inc' i)
           (conj outcomes (prepared-projection model (get state-rollouts i) prepared)))))

(defn- policy-outcomes [model state-rollouts]
  {:pre [(map? model) (vector? state-rollouts)]}
  (outcomes-from model nil state-rollouts 0 []))

(defn- novelty-from-rollouts [rows state-rollouts]
  {:pre [(vector? state-rollouts) (or (empty? state-rollouts) (vector? rows))]
   :post [(number? %) (exact-rational? %)]}
  (reduce (fn [total law] (+' total (belief/weighted-sum law rows))) 0 state-rollouts))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.qnovelty"} qnovelty
  "Exact Q novelty over future Fin(H-step) positions."
  [model step-input policy-index]
  {:pre [(map? model) (map? step-input) (int? policy-index) (>= policy-index 0)]}
  (let [states (policy-rollouts model step-input policy-index)]
    (novelty-from-rollouts (when (seq states) (belief/novelty-rows model (:W step-input)))
                           states)))

(defn- ambiguity-row-values [model logs]
  ;; These are the record's stored logs, not the producer's entropy intervals.
  (mapv (fn [state]
          (- (reduce (fn [total outcome]
                       (let [mass (get-in model [:A state outcome])]
                         (if (zero? mass)
                           total
                           (+ total (* mass (get-in logs [:logA state outcome]))))))
                     0 (range (count (:observations model))))))
        (range (count (:states model)))))

(defn- ambiguity-slack-rows [model]
  (mapv (fn [state]
          (reduce (fn [total outcome]
                    (+ total (abs (get-in model [:A state outcome]))))
                  0 (range (count (:observations model)))))
        (range (count (:states model)))))

(defn- ambiguity-from-rollouts [row-values state-rollouts]
  {:post [(number? %) (exact-rational? %)]}
  (reduce (fn [total state-mass]
            (+ total (reduce (fn [state-total state]
                               (+ state-total (* (get state-mass state) (get row-values state))))
                             0 (range (count row-values)))))
          0 state-rollouts))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.qambiguity"} qambiguity
  "Compute stored-log ambiguity exactly; vector indices are Fin indices and
  ratios are Q embedded in R."
  [model step-input logs policy-index]
  {:pre [(map? model) (map? step-input) (map? logs)
         (int? policy-index) (>= policy-index 0)]}
  (let [rollouts (policy-rollouts model step-input policy-index)]
    (ambiguity-from-rollouts (when (seq rollouts) (ambiguity-row-values model logs)) rollouts)))

(defn- ambiguity-slack-from-rollouts [row-values state-rollouts]
  {:post [(number? %) (exact-rational? %) (>= % 0)]}
  (reduce (fn [total state-mass]
            (+ total (reduce (fn [state-total state]
                               (+ state-total (* (abs (get state-mass state)) (get row-values state))))
                             0 (range (count row-values)))))
          0 state-rollouts))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.qambiguitySlack"} qambiguity-slack
  "Compute the exact nonnegative coefficient of delta-l in ambiguity."
  [model step-input policy-index]
  {:pre [(map? model) (map? step-input) (int? policy-index) (>= policy-index 0)]}
  (let [rollouts (policy-rollouts model step-input policy-index)]
    (ambiguity-slack-from-rollouts (when (seq rollouts) (ambiguity-slack-rows model)) rollouts)))

(defn- risk-from-outcomes [t logs policy-index outcome-rollouts]
  {:post [(number? %) (exact-rational? %)]}
  (reduce-kv
   (fn [total k outcomes]
     (let [absolute-step (+ t k 1)]
       (+ total
          (reduce (fn [outcome-total outcome]
                    (let [mass (get outcomes outcome)]
                      (if (zero? mass)
                        outcome-total
                        (+ outcome-total
                           (* mass (- (get-in logs [:logPred policy-index absolute-step outcome])
                                      (get-in logs [:logC absolute-step outcome])))))))
                  0 (range (count outcomes))))))
   0 outcome-rollouts))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.qrisk"} qrisk
  "Compute stored-log risk at absolute Fin(H+1) preference/logPred indices."
  [model step-input logs policy-index]
  {:pre [(map? model) (map? step-input) (map? logs)
         (int? policy-index) (>= policy-index 0)]}
  (risk-from-outcomes (:step step-input) logs policy-index
                      (policy-outcomes model (policy-rollouts model step-input policy-index))))

(defn- risk-slack-from-outcomes [outcome-rollouts]
  {:pre [(sequential? outcome-rollouts) (every? sequential? outcome-rollouts)
         (every? (fn [row] (every? exact-rational? row)) outcome-rollouts)]
   :post [(number? %) (exact-rational? %) (>= % 0)]}
  (reduce
   (fn [total outcomes]
     (+' total (reduce (fn [outcome-total mass] (+' outcome-total (if (neg? mass) (-' mass) mass))) 0 outcomes)))
   0 outcome-rollouts))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.qriskSlack"} qrisk-slack
  "Compute the exact nonnegative coefficient of 2*delta-l in risk."
  [model step-input policy-index]
  {:pre [(map? model) (map? step-input) (int? policy-index) (>= policy-index 0)]}
  (risk-slack-from-outcomes
   (policy-outcomes model (policy-rollouts model step-input policy-index))))

(defn- engine-terms [fuel model step-input policy-index ambiguity-interval]
  (let [t (:step step-input)
        current-belief (get (:belief step-input) policy-index)]
    (if (nil? current-belief)
      {:risk {:value 0 :status {:status :missing :reason :policy-ruled-out}}
       :ambiguity {:value 0 :status {:status :missing :reason :policy-ruled-out}}
       :novelty {:value 0 :status {:status :missing :reason :policy-ruled-out}}}
      (let [rest-policy (subvec (get (:policy step-input) policy-index) t)
            planning-model (assoc model :D current-belief)
            steps (range 1 (inc (count rest-policy)))
            risk-interval (reduce (fn [total k]
                                    (let [part (efe/step-risk
                                                fuel planning-model rest-policy k
                                                (model/preference-at model (+ t k)))]
                                      {:lo (+ (:lo total) (:lo part))
                                       :hi (+ (:hi total) (:hi part))}))
                                  {:lo 0 :hi 0} steps)
            novelty-value (:lo (efe/novelty-from model
                                                  (get (:policy step-input) policy-index)
                                                  current-belief t))]
        {:risk {:value (midpoint risk-interval) :status :computed
                :engine-interval risk-interval}
         :ambiguity {:value (midpoint ambiguity-interval) :status :computed
                     :engine-interval ambiguity-interval}
         :novelty {:value novelty-value
                   :status (if (every? (fn [row] (every? zero? row)) (:novelty model))
                             {:kind :reducedIdenticallyZero
                              :reduction "novelty matrix is zero"}
                             :computed)
                   :engine-interval {:lo novelty-value :hi novelty-value}}}))))

(defn- policy-required-deltas [step-input logs terms beta policy-index ambiguity-rows slack-rows novelty-rows rollout]
  {:pre [(map? step-input) (map? logs) (vector? terms) (exact-rational? beta) (pos? beta)
         (int? policy-index) (>= policy-index 0) (or (nil? rollout) (map? rollout))
         (or (empty? (:state-rollouts rollout))
             (and (vector? ambiguity-rows) (vector? slack-rows) (vector? novelty-rows)))]}
  (if (nil? rollout)
    {:requirements {:risk 0 :ambiguity 0 :novelty 0} :risk-gap 0 :ambiguity-gap 0}
    (let [{:keys [state-rollouts outcome-rollouts]} rollout
          delta-l (:delta-l logs)
          risk-record (get-in terms [policy-index :risk :value])
          ambiguity-record (get-in terms [policy-index :ambiguity :value])
          novelty-record (get-in terms [policy-index :novelty :value])
          risk-computed (risk-from-outcomes (:step step-input) logs policy-index outcome-rollouts)
          ambiguity-computed (ambiguity-from-rollouts ambiguity-rows state-rollouts)
          novelty-computed (novelty-from-rollouts novelty-rows state-rollouts)
          risk-gap (abs (-' risk-record risk-computed))
          ambiguity-gap (abs (-' ambiguity-record ambiguity-computed))]
      {:risk-gap risk-gap :ambiguity-gap ambiguity-gap
       :risk-point risk-computed :ambiguity-point ambiguity-computed :novelty-point novelty-computed
       :requirements
       {:risk (/ (+' risk-gap (*' 2 delta-l (risk-slack-from-outcomes outcome-rollouts))) beta)
        :ambiguity (/ (+' ambiguity-gap
                          (*' delta-l (ambiguity-slack-from-rollouts slack-rows state-rollouts)))
                      beta)
        :novelty (/ (abs (-' novelty-record novelty-computed)) beta)}})))

(defn- record-rollouts-from [model step-input matrices p result]
  {:pre [(map? model) (map? step-input) (vector? (:belief step-input))
         (sequential? (:policy step-input)) (map? matrices)
         (integer? p) (<= 0 p (count (:policy step-input))) (vector? result) (= p (count result))]
   :decreases (-' (count (:policy step-input)) p)}
  (if (= p (count (:policy step-input)))
    result
    (let [row (when (some? (get (:belief step-input) p))
                (let [states (prefix-laws model step-input matrices p result)]
                  {:state-rollouts states
                   :outcome-rollouts (outcomes-from model (:A matrices) states 0 [])}))]
      (recur model step-input matrices (inc' p) (conj result row)))))

(defn ^:no-doc record-rollouts
  ([model step-input]
   {:pre [(map? model) (map? step-input) (vector? (:belief step-input))]}
   (record-rollouts model step-input (prepare-matrices model step-input false)))
  ([model step-input matrices]
   {:pre [(map? model) (map? step-input) (vector? (:belief step-input)) (map? matrices)]}
   ;; Earlier policies are plain output values.
   (record-rollouts-from model step-input matrices 0 [])))

(defn- producer-prefixes [model policy remaining n states outcomes]
  {:pre [(map? model) (vector? policy) (integer? remaining) (integer? n) (pos? n)
         (vector? states) (vector? outcomes)]
   :decreases (max 0 (-' (inc' remaining) n))}
  (if (> n remaining)
    {:state-rollouts states :outcome-rollouts outcomes}
    (let [state (reuse/q-rollout-state model policy n)]
      (recur model policy remaining (inc' n) (conj states state)
             (conj outcomes (reuse/q-predicted-outcomes model state))))))

(defn- producer-rollouts-from [model step-input p result]
  {:pre [(map? model) (map? step-input) (vector? (:belief step-input))
         (vector? (:policy step-input)) (integer? p) (<= 0 p (count (:policy step-input)))
         (vector? result)]
   :decreases (-' (count (:policy step-input)) p)}
  (if (= p (count (:policy step-input)))
    result
    (let [prior (get (:belief step-input) p)
          t (:step step-input)
          row (when prior
                (producer-prefixes (assoc model :D prior) (vec (drop t (get (:policy step-input) p)))
                                   (-' (:horizon model) t) 1 [] []))]
      (recur model step-input (inc' p) (conj result row)))))

(defn- producer-rollouts [model step-input]
  {:pre [(map? model) (map? step-input) (vector? (:belief step-input))]}
  (producer-rollouts-from model step-input 0 []))

(defn- has-belief? [belief]
  {:pre [(or (nil? belief) (vector? belief))]}
  (some? belief))

(defn- needs-rollout-rows? [model step-input]
  {:pre [(map? model) (integer? (:horizon model)) (map? step-input)
         (integer? (:step step-input)) (vector? (:belief step-input))]}
  (and (< (:step step-input) (:horizon model))
       (boolean (some has-belief? (:belief step-input)))))

(defn- requirements-from [step-input logs terms beta rollouts ambiguity-rows slack-rows
                          novelty-rows p requirements]
  {:pre [(map? step-input) (map? logs) (vector? terms)
         (exact-rational? beta) (pos? beta) (vector? rollouts)
         (or (nil? novelty-rows) (and (vector? novelty-rows)
                                      (vector? ambiguity-rows) (vector? slack-rows)))
         (integer? p) (<= 0 p (count rollouts)) (vector? requirements)]
   :decreases (-' (count rollouts) p)}
  (if (= p (count rollouts))
    requirements
    (let [required (policy-required-deltas step-input logs terms beta p ambiguity-rows
                                           slack-rows novelty-rows (get rollouts p))]
      (recur step-input logs terms beta rollouts ambiguity-rows slack-rows
             novelty-rows (inc' p) (conj requirements required)))))

(defn- policy-measurements [model step-input logs terms beta rollouts novelty-rows]
  {:pre [(map? model) (map? step-input) (map? logs) (vector? terms)
         (exact-rational? beta) (pos? beta) (vector? rollouts)
         (or (nil? novelty-rows) (vector? novelty-rows))]}
  (requirements-from step-input logs terms beta rollouts
                     (when novelty-rows (ambiguity-row-values model logs))
                     (when novelty-rows (ambiguity-slack-rows model))
                     novelty-rows 0 []))

(defn- requirements-only [measurement]
  {:pre [(map? measurement)]}
  (:requirements measurement))

(defn- policy-requirements [model step-input logs terms beta rollouts novelty-rows]
  {:pre [(map? model) (map? step-input) (map? logs) (vector? terms)
         (exact-rational? beta) (pos? beta) (vector? rollouts)
         (or (nil? novelty-rows) (vector? novelty-rows))]}
  (mapv requirements-only
        (policy-measurements model step-input logs terms beta rollouts novelty-rows)))

(defn- policy-terms [step p terms]
  {:pre [(map? step) (vector? (:policy step)) (integer? p) (<= 0 p (count (:policy step)))
         (vector? terms)] :decreases (-' (count (:policy step)) p)}
  (if (= p (count (:policy step)))
    terms
    (recur step (inc' p)
           (conj terms {:risk (get (:risk step) p)
                        :ambiguity (get (:ambiguity step) p)
                        :novelty (get (:novelty step) p)}))))

(defn ^:no-doc measure-rollout
  "Unscaled gaps and QRolloutValid requirements from the same projections."
  [model step logs rollouts]
  {:pre [(map? model) (map? step) (map? logs) (vector? rollouts)
         (exact-rational? (:beta step)) (pos? (:beta step))]}
  (policy-measurements model step logs (policy-terms step 0 []) (:beta step) rollouts
                       (when (needs-rollout-rows? model step)
                         (belief/compute-novelty-rows model (:W step)))))

(defn ^:no-doc required-logs
  "QRolloutValid quantifies over the model and the current beliefs. Enumerate
  independently of the producer and reuse the outcomes used for risk."
  [model step-input rollouts]
  {:pre [(map? model) (map? step-input) (vector? rollouts)
         (vector? (:states model)) (vector? (:observations model))
         (int? (:horizon model)) (>= (:horizon model) 0)
         (int? (:step step-input)) (>= (:step step-input) 0)]}
  (let [outcomes (range (count (:observations model)))]
    (concat
     (for [s (range (count (:states model))) o outcomes
           :let [value (get-in model [:A s o])]
           :when (not (zero? value))]
       {:path [:logA s o] :value value})
     (for [tau (range (inc (:horizon model))) o outcomes]
       {:path [:logC tau o] :value (get-in model [:C tau o])})
     (for [p (range (count rollouts))
           :let [predictions (:outcome-rollouts (get rollouts p))]
           k (range (count predictions)) o outcomes
           :let [value (get-in predictions [k o])]
           :when (not (zero? value))]
       {:path [:logPred p (+ (:step step-input) k 1) o] :value value}))))

(defn ^:no-doc stored-log [logs path]
  {:pre [(map? logs) (vector? path) (seq path)]}
  (let [i 1]
    ^{:decreases (-' (count path) i)}
    (loop [i i entry (get logs (first path))]
      (cond
        (= i (count path)) entry
        (vector? entry) (recur (inc' i) (get entry (get path i)))
        :else nil))))

(defn- log-errors [logs entries]
  {:pre [(map? logs) (sequential? entries) (int? (:n logs)) (>= (:n logs) 0)
         (exact-rational? (:delta-l logs)) (>= (:delta-l logs) 0)]}
  (let [n (:n logs)
        delta-l (:delta-l logs)]
    (second
     (reduce (fn [[checked errors] {:keys [path value]}]
               (let [stored (stored-log logs path)]
                 (cond
                   (not (exact-rational? stored))
                   [checked (conj errors {:part :LogCert :path path :reason :invalid-log})]

                   (not (and (exact-rational? value) (>= value 0)))
                   [checked (conj errors {:part :LogCert :path path :reason :invalid-value})]

                   :else
                   ;; n and delta-l are fixed for this call. Preserve numeric
                   ;; representations and share the verdict, never its path.
                   (let [key [(class stored) stored (class value) value]
                         entry (find checked key)
                         check (if entry (val entry) (logcert/log-cert? n delta-l stored value))]
                     [(if entry checked (assoc checked key check))
                      (if (:valid check)
                        errors
                        (conj errors {:part :LogCert :path path :conjuncts (:conjuncts check)}))]))))
             [{} []] entries))))

(defn- w-observation-by-state? [model step-input]
  (let [observations (:observations model)
        states (:states model)
        w (:W step-input)]
    (if (vector? observations)
      (if (vector? states)
        (and (vector? w)
             (= (count observations) (count w))
             (every? (fn [row]
                       (and (vector? row) (= (count states) (count row))))
                     w))
        false)
      false)))

(defn- recorded-terms [step-input policy-index]
  {:pre [(map? step-input) (integer? policy-index) (>= policy-index 0)]}
  {:risk (get (:risk step-input) policy-index)
   :ambiguity (get (:ambiguity step-input) policy-index)
   :novelty (get (:novelty step-input) policy-index)})

(defn- wrong-w [model]
  {:pre [(map? model)]}
  {:valid false
   :errors [{:part :qnovelty/W-index-order
             :expected [(count (:observations model)) (count (:states model))]}]})

(defn- policy-refusal []
  {:pre []}
  {:status :refused :reason :malformed-record :fields [:policy]
   :errors [{:part :malformed-record :field :policy}]})

(defn- recompute-check
  "Rebuild the checker inputs once for this record, independently of
   the producer. Both delta thresholds use the same exact residuals."
  [model step-input beta matrices]
  {:pre [(map? model) (map? step-input) (vector? (:policy step-input))
         (exact-rational? beta) (pos? beta)
         (or (nil? matrices) (map? matrices))]}
  (if (not (w-observation-by-state? model step-input))
    (wrong-w model)
    (let [logs (:rollout step-input)
          delta-l (:delta-l logs)
          terms (mapv (fn [i] (recorded-terms step-input i))
                      (range (count (:policy step-input))))]
      (if-not (and (exact-rational? delta-l) (>= delta-l 0))
        {:valid false :errors [{:part :delta_l_nonneg}]}
        (let [rollouts (record-rollouts model step-input
                                        (or matrices (prepare-matrices model step-input false)))
              errors (log-errors logs (required-logs model step-input rollouts))]
          (if (some :reason errors)
            {:valid false :errors errors}
            {:requirements (policy-requirements
                            model step-input logs terms beta rollouts
                            (when (needs-rollout-rows? model step-input)
                              (belief/compute-novelty-rows model (:W step-input))))
             :errors errors}))))))

(defn- check-at [{:keys [requirements errors] :as check} delta novelty-delta]
  {:pre [(map? check) (exact-rational? delta) (>= delta 0)
         (exact-rational? novelty-delta) (>= novelty-delta 0)]}
  (if-not requirements
    check
    (let [failures (vec (for [policy-index (range (count requirements))
                              part [:risk :ambiguity :novelty]
                              :let [required (get-in requirements [policy-index part])
                                    bound (if (= part :novelty) novelty-delta delta)]
                              :when (> required bound)]
                          {:part part :policy policy-index :required required :delta bound}))
          errors (into errors failures)]
      {:valid (empty? errors) :errors errors :requirements requirements})))

(defn ^:no-doc table-size-error
  "Find the first vector that cannot represent its Fin domain.
  An optional axis may store nil in place of its vector."
  [value sizes axis optional-axis path]
  {:pre [(vector? sizes) (integer? axis) (<= 0 axis) (<= axis (count sizes))
         (or (nil? optional-axis) (integer? optional-axis)) (vector? path)]
   :decreases (-' (count sizes) axis)}
  (when (and (< axis (count sizes))
             (not (and (= axis optional-axis) (nil? value))))
    (let [expected (get sizes axis)
          actual (when (vector? value) (count value))]
      (if (not= expected actual)
        {:part :malformed-record :field (first path) :path path
         :expected expected :recorded actual}
        (when (< (inc' axis) (count sizes))
          (let [i 0]
            ^{:decreases (-' actual i)}
            (loop [i i]
              (when (< i actual)
                (let [error (table-size-error (get value i) sizes (inc' axis)
                                              optional-axis (conj path i))]
                  (if error error (recur (inc' i))))))))))))

(defn ^:no-doc sized-fields-error
  "Check fixed-size saved fields in the order supplied by their record type."
  [record fields]
  {:pre [(map? record) (vector? fields)]}
  (let [i 0]
    ^{:decreases (-' (count fields) i)}
    (loop [i i]
      (when (< i (count fields))
        (let [field (get fields i)
              key (get field 0)
              error (table-size-error (get record key) (get field 1) 0 (get field 2) [key])]
          (if error error (recur (inc' i))))))))

(defn ^{:spec/lean "DarkTower.AIF.QRollout" :no-doc true} rollout-size-error
  [logs states outcomes policies times]
  {:pre [(map? logs) (integer? states) (integer? outcomes)
         (integer? policies) (integer? times)]}
  (sized-fields-error logs [[:logA [states outcomes]]
                            [:logC [times outcomes]]
                            [:logPred [policies times outcomes]]]))

(defn ^:no-doc check-rollout-with-matrices [model step-input beta delta matrices]
  {:pre [(map? model) (map? step-input) (exact-rational? beta) (pos? beta)
         (exact-rational? delta) (>= delta 0) (or (nil? matrices) (map? matrices))]}
  ;; QRolloutValid: only the novelty inequality has no logarithmic slack.
  (cond
    (not (w-observation-by-state? model step-input)) (wrong-w model)
    (not (vector? (:policy step-input))) {:valid false :errors (:errors (policy-refusal))}
    :else
    (let [logs (:rollout step-input)
          dl (:delta-l logs)
          error (when (and (nil? matrices) (map? logs) (integer? (:horizon model))
                           (exact-rational? dl) (>= dl 0))
                  (rollout-size-error logs (count (:states model)) (count (:observations model))
                                      (count (:policy step-input)) (inc' (:horizon model))))]
      (if error
        {:valid false :errors [error]}
        (check-at (recompute-check model step-input beta matrices) delta 0)))))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.QRolloutValid"} check-rollout-valid
  "Check the required stored logs against the model and the three
  QRolloutValid inequalities at DELTA. Producer certificates are optional
  evidence and have no vote in this check."
  [model step-input beta delta]
  {:pre [(map? model) (map? step-input) (number? beta)
         (exact-rational? beta) (pos? beta) (number? delta)
         (exact-rational? delta) (>= delta 0)]
   :post [(map? %) (boolean? (:valid %))]}
  (check-rollout-with-matrices model step-input beta delta nil))

(defn- rollout-least-delta-with-policy
  [model step-input logs terms beta]
  {:pre [(map? model) (map? step-input) (vector? (:policy step-input)) (map? logs) (vector? terms)
         (number? beta) (exact-rational? beta) (pos? beta)]
   :post [(map? %)]}
  (reuse/with-rollouts model false
    (fn []
      (let [rollouts (producer-rollouts model step-input)
            rows (when (needs-rollout-rows? model step-input)
                   (reuse/novelty-rows model (:W step-input)))
            requirements (policy-requirements model step-input logs terms beta rollouts rows)
            delta (reduce (fn [largest requirement]
                            (max largest (:risk requirement)
                                 (:ambiguity requirement) (:novelty requirement)))
                          0 requirements)
            provisional (assoc step-input :rollout logs
                               :risk (mapv :risk terms)
                               :ambiguity (mapv :ambiguity terms)
                               :novelty (mapv :novelty terms))
            check (recompute-check model provisional beta nil)
            at-delta (check-at check delta delta)
            below-delta (if (zero? delta)
                          at-delta
                          (check-at check (* delta 999/1000) (* delta 999/1000)))]
        {:status :ok :delta delta :requirements requirements :beta beta
         :valid (:valid at-delta) :errors (:errors at-delta)
         :below-valid (:valid below-delta)}))))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.QRolloutValid"} rollout-least-delta
  "Derive the least QRolloutValid delta for the stored representatives and
  shared delta-l. BETA is explicit because the current precision result is a
  bracket, not an honestly chosen StepRecord.beta."
  [model step-input logs terms beta]
  {:pre [(map? model) (map? step-input) (map? logs) (vector? terms)
         (number? beta) (exact-rational? beta) (pos? beta)]
   :post [(map? %)]}
  (if (not (vector? (:policy step-input)))
    (policy-refusal)
    (rollout-least-delta-with-policy model step-input logs terms beta)))

(defn- attach-rollout-with-policy
  [fuel model step-input beta options]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (map? step-input) (vector? (:policy step-input))
         (number? beta) (exact-rational? beta) (pos? beta) (map? options)]
   :post [(map? %)]}
  (reuse/with-rollouts model false
    (fn []
      (let [logs (rollout-logs model step-input options)]
        (if (= :refused (:status logs))
          logs
          (let [intervals (efe/horizon-ambiguities fuel model (:policy step-input)
                                                   (:belief step-input) (:step step-input))
                terms (mapv (fn [policy-index interval]
                              (engine-terms fuel model step-input policy-index interval))
                            (range (count (:policy step-input))) intervals)
                checked (rollout-least-delta model step-input logs terms beta)
                provisional (assoc step-input
                                   :rollout logs
                                   :risk (mapv :risk terms)
                                   :ambiguity (mapv :ambiguity terms)
                                   :novelty (mapv :novelty terms))
                missing (filterv (fn [field]
                                   (not (or (= field :risk)
                                            (= field :ambiguity)
                                            (= field :novelty))))
                                 (:missing-fields step-input))]
            (assoc provisional
                   :delta-rollout (:delta checked)
                   :rollout-valid? (:valid checked)
                   :rollout-errors (:errors checked)
                   :rollout-below-valid? (:below-valid checked)
                   :rollout-requirements (:requirements checked)
                   :missing-fields missing)))))))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.QRolloutValid"} attach-rollout
  "Attach independently produced engine term representatives, QRollout logs,
  and the derived least rollout delta to one partial QStepRecord."
  [fuel model step-input beta options]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (map? step-input)
         (number? beta) (exact-rational? beta) (pos? beta) (map? options)]
   :post [(map? %)]}
  (if (not (vector? (:policy step-input)))
    (policy-refusal)
    (attach-rollout-with-policy fuel model step-input beta options)))

(defn- floor-rational [value]
  (if (integer? value)
    value
    (let [n (numerator value)
          d (denominator value)
          q (quot n d)
          r (rem n d)]
      (if (and (neg? n) (not (zero? r))) (dec q) q))))

(declare attach-step-values check-belief-nothing check-belief-valid check-gsum)

(defn ^{:spec/lean "DarkTower.AIF.Trial.PrecisionSettled"} beta-representative
  "Choose beta without optimizing the record tolerance: for bracket [a,b],
  floor its midpoint to the 2^-24 dyadic grid, then use a if that floor fell
  below a. A degenerate bracket returns its point. Fin-indexed record values
  remain exact Q values embedded in R. Indeterminate/refused precision passes
  through unchanged."
  [precision-result]
  {:pre [(map? precision-result)] :post [(map? %)]}
  (cond
    (or (= :indeterminate (:status precision-result))
        (= :refused (:status precision-result))) precision-result
    (not (and (vector? (:beta-bracket precision-result))
              (= 2 (count (:beta-bracket precision-result)))))
    {:status :refused :reason :precision-bracket-absent}
    :else
    (let [a (first (:beta-bracket precision-result))
          b (second (:beta-bracket precision-result))]
      (if (= a b)
        {:status :ok :beta a :beta-bracket [a b] :rule :degenerate-bracket}
        (let [grid (/ 1 16777216)
              midpoint (/ (+ a b) 2)
              floored (* (floor-rational (/ midpoint grid)) grid)
              beta (if (< floored a) a floored)]
          {:status :ok :beta beta :beta-bracket [a b]
           :rule :midpoint-floored-dyadic-24})))))

(defn- point-from-weight-boxes [weight-result]
  (if (:all-weights-zero weight-result)
    {:status :refused :reason :all-policy-weights-zero}
    (let [weights (mapv midpoint (:weights weight-result))
          total (reduce + 0 weights)]
      (if (zero? total)
        {:status :refused :reason :all-policy-weights-zero}
        {:status :ok :point (mapv (fn [weight] (/ weight total)) weights)
         :weight-point weights}))))

(defn- certify-positive [n fuel value]
  (if (zero? value)
    nil
    (let [result (log-reuse/certify-log value {:n n :fuel fuel :delta-max n})]
      (if (= :ok (:status result))
        {:l (get-in result [:certificate :l])
         :delta (get-in result [:certificate :delta])
         :value value :certificate result}
        result))))

(defn- certificate-refusal [certificates]
  (first (filterv (fn [certificate]
                    (and (map? certificate) (= :refused (:status certificate))))
                  certificates)))

(defn- certificate-logs [certificates]
  (mapv (fn [certificate] (if (nil? certificate) nil (:l certificate)))
        certificates))

(defn- certificate-delta [certificates]
  (reduce (fn [largest certificate]
            (if (nil? certificate) largest (max largest (:delta certificate))))
          0 certificates))

(defn- qscore [step-input policy-index f]
  (let [log-e (:logE step-input)
        g (:G step-input)
        beta (:beta step-input)]
    (if (vector? log-e)
      (if (vector? g)
        (if (int? policy-index)
          (if (number? f)
            (let [log-e-value (get log-e policy-index)
                  g-value (get g policy-index)]
              (if (number? log-e-value)
                (if (number? g-value)
                  (if (number? beta)
                    (- log-e-value f (/ g-value beta))
                    (throw (ex-info "Q-score inputs must be numeric"
                                    {:reason :invalid-qscore-input
                                     :step-input step-input
                                     :policy-index policy-index :f f})))
                  (throw (ex-info "Q-score inputs must be numeric"
                                  {:reason :invalid-qscore-input
                                   :step-input step-input
                                   :policy-index policy-index :f f})))
                (throw (ex-info "Q-score inputs must be numeric"
                                {:reason :invalid-qscore-input
                                 :step-input step-input
                                 :policy-index policy-index :f f}))))
            (throw (ex-info "Q-score inputs must be numeric"
                            {:reason :invalid-qscore-input
                             :step-input step-input :policy-index policy-index :f f})))
          (throw (ex-info "Q-score inputs must be numeric"
                          {:reason :invalid-qscore-input
                           :step-input step-input :policy-index policy-index :f f})))
        (throw (ex-info "Q-score inputs must be numeric"
                        {:reason :invalid-qscore-input
                         :step-input step-input :policy-index policy-index :f f})))
      (throw (ex-info "Q-score inputs must be numeric"
                      {:reason :invalid-qscore-input
                       :step-input step-input :policy-index policy-index :f f})))))

(defn- pairwise-score-residual [step-input logs f-values require-f?]
  (let [eligible (filterv (fn [policy-index]
                            (and (some? (get logs policy-index))
                                 (or (not require-f?)
                                     (some? (get f-values policy-index)))))
                          (range (count (:policy step-input))))]
    (reduce
     (fn [largest p]
       (reduce
        (fn [inner-largest q]
          (max inner-largest
               (abs (- (- (get logs p) (get logs q))
                       (- (qscore step-input p (get f-values p))
                          (qscore step-input q (get f-values q)))))))
        largest eligible))
     0 eligible)))

(defn ^:no-doc precision-residual [step-input]
  {:pre [(map? step-input) (sequential? (:policy step-input)) (vector? (:posterior step-input))
         (vector? (:policyPrior step-input)) (vector? (:G step-input))
         (exact-rational? (:beta0 step-input)) (exact-rational? (:beta step-input))]}
  (abs
   (+ (- (:beta0 step-input) (:beta step-input))
      (reduce (fn [total policy-index]
                (+ total
                   (* (- (get (:posterior step-input) policy-index)
                         (get (:policyPrior step-input) policy-index))
                      (get (:G step-input) policy-index))))
              0 (range (count (:policy step-input)))))))

(defn- distribution-residual [values]
  {:pre [(or (nil? values) (sequential? values)) (every? number? values)]}
  (let [gap (-' (reduce +' 0 values) 1)]
    (if (neg? gap) (-' gap) gap)))

(defn- point-or-zero [recorded]
  {:pre [(map? recorded)]}
  (or (:value recorded) 0))

(defn ^:no-doc check-posterior-measured
  "Reuse the independently checked logs and residuals on the measured route."
  [step-input delta measured]
  {:pre [(map? step-input) (exact-rational? delta) (>= delta 0)
         (or (nil? measured) (map? measured))]}
  (let [n (get-in step-input [:rollout :n])
        policy-count (count (:policy step-input))
        precision (if measured (:precision measured) (precision-residual step-input))
        basic-errors
        (cond-> []
          (not (pos? (:beta0 step-input))) (conj {:part :beta0_pos})
          (not (pos? (:beta step-input))) (conj {:part :beta_pos})
          (not (every? (fn [recorded] (>= (:value recorded) 0)) (:E step-input)))
          (conj {:part :habit_nonneg})
          (or (not (every? (fn [mass] (>= mass 0)) (:posterior step-input)))
              (pos? (distribution-residual (:posterior step-input))))
          (conj {:part :posterior_dist})
          (or (not (every? (fn [mass] (>= mass 0)) (:policyPrior step-input)))
              (pos? (distribution-residual (:policyPrior step-input))))
          (conj {:part :prior_dist})
          (> precision delta)
          (conj {:part :precision :residual precision}))
        policy-errors
        (mapcat
         (fn [policy-index]
           (let [e (get-in step-input [:E policy-index :value])
                 f (get-in step-input [:F policy-index :value])
                 live (and (some? f) (pos? e))
                 lp (get (:logPosterior step-input) policy-index)
                 l0 (get (:logPrior step-input) policy-index)
                 p (get (:posterior step-input) policy-index)
                 p0 (get (:policyPrior step-input) policy-index)]
             (cond-> []
               (and (nil? measured) (pos? e)
                    (not (:valid (logcert/log-cert? n delta
                                                    (get (:logE step-input) policy-index) e))))
               (conj {:part :logE :policy policy-index})
               (not= (some? lp) live)
               (conj {:part :logPosterior_iff :policy policy-index})
               (not= (some? l0) live)
               (conj {:part :logPrior_iff :policy policy-index})
               (and (nil? lp) (not= p 0))
               (conj {:part :posterior_none :policy policy-index})
               (and (nil? l0) (not= p0 0))
               (conj {:part :prior_none :policy policy-index})
               (and (some? lp)
                    (if measured (not (pos? p))
                        (not (:valid (logcert/log-cert? n delta lp p)))))
               (conj {:part :posterior_exp :policy policy-index})
               (and (some? l0)
                    (if measured (not (pos? p0))
                        (not (:valid (logcert/log-cert? n delta l0 p0)))))
               (conj {:part :prior_exp :policy policy-index}))))
         (range policy-count))
        posterior-odds (if measured (:posterior-odds measured)
                           (pairwise-score-residual step-input (:logPosterior step-input)
                                                    (mapv point-or-zero (:F step-input)) true))
        prior-odds (if measured (:prior-odds measured)
                       (pairwise-score-residual step-input (:logPrior step-input)
                                                (vec (repeat policy-count 0)) false))
        odds-errors (cond-> []
                      (> posterior-odds delta)
                      (conj {:part :posterior_odds :residual posterior-odds})
                      (> prior-odds delta)
                      (conj {:part :prior_odds :residual prior-odds}))
        errors (vec (concat basic-errors policy-errors odds-errors))]
    {:valid (empty? errors) :errors errors}))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.QPosterior"} check-posterior-valid
  "Check QPosterior distributions at zero, and LogCert, pairwise scores
  and the stored-point precision equation at DELTA."
  [step-input delta]
  {:pre [(map? step-input) (number? delta) (exact-rational? delta) (>= delta 0)]
   :post [(map? %) (boolean? (:valid %))]}
  (check-posterior-measured step-input delta nil))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.QPosterior"} posterior-least-delta
  "Derive the maximum exact residual among QPosterior's certificates,
  pairwise scores, distribution sums, and precision equation."
  [step-input]
  {:pre [(map? step-input)] :post [(map? %)]}
  (let [certificate-deltas
        [(certificate-delta (:logECertificates step-input))
         (certificate-delta (:logPosteriorCertificates step-input))
         (certificate-delta (:logPriorCertificates step-input))]
        f-values (mapv (fn [recorded]
                         (if (some? (:value recorded)) (:value recorded) 0))
                       (:F step-input))
        posterior-odds (pairwise-score-residual step-input
                                                (:logPosterior step-input) f-values true)
        prior-odds (pairwise-score-residual
                    step-input (:logPrior step-input)
                    (vec (repeat (count (:policy step-input)) 0)) false)
        requirements {:certificates (reduce max 0 certificate-deltas)
                      :posterior-dist (distribution-residual (:posterior step-input))
                      :prior-dist (distribution-residual (:policyPrior step-input))
                      :posterior-odds posterior-odds
                      :prior-odds prior-odds
                      :precision (precision-residual step-input)}]
    {:status :ok :delta (reduce max 0 (vals requirements))
     :requirements requirements}))

(defn- attach-posterior [fuel model step-input fs gs]
  (let [beta (:beta step-input)
        post-box (posterior/policy-posterior fuel model beta fs gs)
        prior-box (posterior/policy-prior fuel model beta gs)
        post-point (point-from-weight-boxes post-box)
        prior-point (point-from-weight-boxes prior-box)]
    (cond
      (= :refused (:status post-point)) post-point
      (= :refused (:status prior-point)) prior-point
      :else
      (let [posterior-point (:point post-point)
            prior-point-values (:point prior-point)
            n (get-in step-input [:rollout :n])
            e-values (mapv :value (:E step-input))
            e-certificates (mapv (fn [value] (certify-positive n fuel value)) e-values)
            posterior-certificates
            (mapv (fn [policy-index]
                    (if (and (some? (get-in step-input [:F policy-index :value]))
                             (pos? (get e-values policy-index)))
                      (certify-positive n fuel (get posterior-point policy-index))
                      nil))
                  (range (count e-values)))
            prior-certificates
            (mapv (fn [policy-index]
                    (if (and (some? (get-in step-input [:F policy-index :value]))
                             (pos? (get e-values policy-index)))
                      (certify-positive n fuel (get prior-point-values policy-index))
                      nil))
                  (range (count e-values)))
            refusal (certificate-refusal
                     (vec (concat e-certificates posterior-certificates
                                  prior-certificates)))]
        (if (some? refusal)
          refusal
          (assoc step-input
                 :posterior posterior-point
                 :policyPrior prior-point-values
                 :logE (mapv (fn [certificate]
                               (if (nil? certificate) 0 (:l certificate)))
                             e-certificates)
                 :logPosterior (certificate-logs posterior-certificates)
                 :logPrior (certificate-logs prior-certificates)
                 :logECertificates e-certificates
                 :logPosteriorCertificates posterior-certificates
                 :logPriorCertificates prior-certificates))))))

(defn- qbelief-mass [step-input policy-index state-index]
  {:pre [(map? step-input) (integer? policy-index) (>= policy-index 0)
         (integer? state-index) (>= state-index 0)]}
  (let [belief-value (get (:belief step-input) policy-index)]
    (if (nil? belief-value) 0 (get belief-value state-index))))

(defn- point-action-masses [step-input]
  (let [t (:step step-input)
        n-actions (count (:B step-input))]
    (mapv
     (fn [action-index]
       (reduce (fn [total policy-index]
                 (if (= action-index (get-in step-input [:policy policy-index t]))
                   (+ total (get (:posterior step-input) policy-index))
                   total))
               0 (range (count (:policy step-input)))))
     (range n-actions))))

(defn- point-state-estimate [step-input]
  (mapv
   (fn [state-index]
     (reduce (fn [total policy-index]
               (+ total (* (get (:posterior step-input) policy-index)
                           (qbelief-mass step-input policy-index state-index))))
             0 (range (count (:policy step-input)))))
   (range (count (:D step-input)))))

(defn- belief-vector-from [step-input p j result]
  {:pre [(map? step-input) (integer? p) (>= p 0) (vector? (:D step-input))
         (integer? j) (<= 0 j (count (:D step-input))) (vector? result)]
   :decreases (-' (count (:D step-input)) j)}
  (if (= j (count (:D step-input)))
    result
    (recur step-input p (inc' j) (conj result (qbelief-mass step-input p j)))))

(defn- predictions-from [step-input producer? matrices p results]
  {:pre [(map? step-input) (boolean? producer?) (or (nil? matrices) (map? matrices))
         (integer? p) (<= 0 p (count (:policy step-input))) (vector? results)]
   :decreases (-' (count (:policy step-input)) p)}
  (if (= p (count (:policy step-input)))
    results
    (let [action (get-in step-input [:policy p (:step step-input)])
          matrix (get (:B step-input) action)
          prior (belief-vector-from step-input p 0 [])
          value (if producer? (reuse/q-predicted-state matrix prior)
                    (prepared-push matrix prior (get (:B matrices) action)))]
      (recur step-input producer? matrices (inc' p) (conj results value)))))

(defn- predicted-coordinate [posterior predictions j p total]
  {:pre [(vector? posterior) (vector? predictions) (integer? j) (>= j 0)
         (integer? p) (<= 0 p (count predictions)) (number? total)]
   :decreases (-' (count predictions) p)}
  (if (= p (count predictions))
    total
    (recur posterior predictions j (inc' p)
           (+' total (*' (get posterior p) (get-in predictions [p j]))))))

(defn- predicted-next-from [posterior predictions width j result]
  {:pre [(vector? posterior) (vector? predictions) (integer? width) (>= width 0)
         (integer? j) (<= 0 j width) (vector? result)]
   :decreases (-' width j)}
  (if (= j width)
    result
    (recur posterior predictions width (inc' j)
           (conj result (predicted-coordinate posterior predictions j 0 0)))))

(defn- qpredicted-next
  ([step-input]
   {:pre [(map? step-input)]}
   (qpredicted-next step-input false nil))
  ([step-input producer? matrices]
   {:pre [(map? step-input) (boolean? producer?) (or (nil? matrices) (map? matrices))]}
   (predicted-next-from (:posterior step-input) (predictions-from step-input producer? matrices 0 [])
                        (count (:D step-input)) 0 [])))

(defn- handed-model [step-input]
  {:pre [(map? step-input) (vector? (:A step-input))]}
  {:A (:A step-input) :B (:B step-input)
   :observations (vec (range (count (first (:A step-input)))))
   :horizon (count (first (:policy step-input)))})

(defn- handed-from-state
  ([step-input state-mass]
   {:pre [(map? step-input) (vector? state-mass)]}
   (handed-from-state step-input state-mass nil))
  ([step-input state-mass prepared]
   {:pre [(map? step-input) (vector? state-mass) (or (nil? prepared) (map? prepared))]}
   (prepared-projection (handed-model step-input) state-mass prepared)))

(defn- handoff-matrices [step-input]
  {:pre [(map? step-input)]}
  (let [model (handed-model step-input)
        t (:step step-input)]
    (prepare-matrices (assoc model :horizon (min (:horizon model) (inc' t)))
                      step-input true)))

(defn- handed-values [step-input matrices]
  {:pre [(map? step-input) (vector? (:A step-input)) (map? matrices)]}
  (let [t (:step step-input)
        model (handed-model step-input)
        active? (< t (:horizon model))
        predicted (when active? (qpredicted-next step-input false matrices))]
    {:predicted predicted
     :down (when active? (handed-from-state step-input predicted (:A matrices)))
     :first (when (= t 0) (handed-from-state step-input (:D step-input) (:A matrices)))}))

(defn- selected-index [engine-action]
  (cond
    (= :selected (:status engine-action)) (:action engine-action)
    (= :selected-tied (:status engine-action)) (first (:actions engine-action))
    (= :none (:status engine-action)) nil
    :else nil))

(defn- attach-action-values [step-input]
  (let [t (:step step-input)
        horizon (count (first (:policy step-input)))
        engine-action (:engine-action step-input)]
    (if (= :indeterminate (:status engine-action))
      engine-action
      (let [active? (< t horizon)
            predicted (if active? (qpredicted-next step-input true nil) nil)
            masses (if active? (point-action-masses step-input) nil)
            point-selection
            (if active?
              (action/select-action
               (mapv (fn [mass] {:lo mass :hi mass}) masses))
              {:status :none :reason :last-step})
            chosen (selected-index engine-action)
            point-leaders (cond
                            (= :selected (:status point-selection))
                            [(:action point-selection)]
                            (= :selected-tied (:status point-selection))
                            (:actions point-selection)
                            :else [])]
        (if (and active? (not (some (fn [leader] (= leader chosen)) point-leaders)))
          {:status :refused :reason :engine-action-point-mismatch
           :engine-action engine-action :point-action point-selection}
          (assoc step-input
                 :action chosen
                 :stateEstimate (point-state-estimate step-input)
                 :handedDown (if active? (reuse/q-predicted-outcomes (handed-model step-input) predicted) nil)
                 :handedFirst (if (= t 0)
                                (reuse/q-predicted-outcomes (handed-model step-input) (:D step-input)) nil)
                 :point-action-masses masses
                 :point-action-selection point-selection
                 :predictedNext predicted))))))

(defn- vector-max-residual [left right]
  (reduce (fn [largest index]
            (max largest (abs (- (get left index) (get right index)))))
          0 (range (count left))))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.QAction"} check-action-valid
  "Transcribe QAction at DELTA. Fin-indexed states, actions, and policies are
  vector positions; exact Q values embed into R without conversion."
  [step-input delta]
  {:pre [(map? step-input) (number? delta) (exact-rational? delta) (>= delta 0)]
   :post [(map? %) (boolean? (:valid %))]}
  (let [t (:step step-input)
        horizon (count (first (:policy step-input)))
        active? (< t horizon)
        expected-estimate (point-state-estimate step-input)
        action-index (:action step-input)
        masses (if active? (point-action-masses step-input) nil)
        errors (cond-> []
                 (not= masses (:point-action-masses step-input))
                 (conj {:part :action-masses})
                 (> (vector-max-residual (:stateEstimate step-input)
                                         expected-estimate) delta)
                 (conj {:part :estimate})
                 (not= (some? action-index) active?)
                 (conj {:part :action_iff})
                 (and active? (some? action-index)
                      (not= action-index (selected-index (:engine-action step-input))))
                 (conj {:part :action-choice})
                 (and active? (some? action-index)
                      (some (fn [mass] (> mass (+ (get masses action-index) delta)))
                            masses))
                 (conj {:part :most}))]
    {:valid (empty? errors) :errors errors}))

(defn- check-handoff
  [step-input delta expected]
  {:pre [(map? step-input) (map? expected) (number? delta) (exact-rational? delta) (>= delta 0)]
   :post [(map? %) (boolean? (:valid %))]}
  (let [t (:step step-input)
        horizon (count (first (:policy step-input)))
        active? (< t horizon)
        {predicted :predicted expected-down :down expected-first :first} expected
        errors (cond-> []
                 (not= predicted (:predictedNext step-input))
                 (conj {:part :predicted-next})
                 (not= (some? (:handedDown step-input)) active?)
                 (conj {:part :handed_down_iff})
                 (and active? (some? (:handedDown step-input))
                      (or (not= (count expected-down) (count (:handedDown step-input)))
                          (> (vector-max-residual (:handedDown step-input) expected-down) delta)))
                 (conj {:part :handed_down})
                 (not= (some? (:handedFirst step-input)) (= t 0))
                 (conj {:part :handed_first_iff})
                 (and (= t 0) (some? (:handedFirst step-input))
                      (or (not= (count expected-first) (count (:handedFirst step-input)))
                          (> (vector-max-residual (:handedFirst step-input) expected-first) delta)))
                 (conj {:part :handed_first}))]
    {:valid (empty? errors) :errors errors}))

(defn ^:no-doc policy-row-error [policies t]
  {:pre [(integer? t)]}
  (if (not (vector? policies))
    {:part :malformed-record :field :policy :t t}
    (let [i 0]
      ^{:decreases (-' (count policies) i)}
      (loop [i i width nil]
        (when (< i (count policies))
          (let [row (get policies i)]
            (if (and (vector? row) (or (nil? width) (= width (count row))))
              (recur (inc' i) (count row))
              {:part :malformed-record :field :policy :t t :policy i})))))))

(defn ^:no-doc move-error
  "Check the actual move before a vector lookup can narrow it to an int."
  [step-input t]
  {:pre [(map? step-input) (integer? t)]}
  (let [policies (:policy step-input)
        error (policy-row-error policies t)
        i 0]
    (cond
      error error
      (or (neg? t) (> t (count (first policies)))) {:part :malformed-record :field :step :t t}
      (= t (count (first policies))) nil
      :else
      (let [size (count (:B step-input))]
        ^{:decreases (-' (count policies) i)}
        (loop [i i]
          (when (< i (count policies))
            (let [move (get (get policies i) t)]
              (if (and (integer? move) (<= 0 move) (< move size))
                (recur (inc' i))
                {:part :malformed-record :field :policy :t t :policy i :move move}))))))))

(defn ^:no-doc chain-move-error
  "A successor requires a move at the recorded position, even at an early stop."
  [step-input t]
  {:pre [(map? step-input) (integer? t)]}
  (let [position (:step step-input)]
    (if (not= position t)
      {:part :malformed-record :field :step :t position}
      (or (move-error step-input t)
          (when (= t (count (first (:policy step-input))))
            {:part :malformed-record :field :step :t t})))))

(defn- checked-handoff [step-input delta matrices]
  {:pre [(map? step-input) (exact-rational? delta) (>= delta 0)
         (or (nil? matrices) (map? matrices))]}
  (let [t (:step step-input)
        error (if (integer? t)
                (move-error step-input t)
                {:part :malformed-record :field :step :t t})]
    (if error
      {:valid false :errors [error]}
      (check-handoff step-input delta
                     (handed-values step-input (or matrices (handoff-matrices step-input)))))))

(defn ^:no-doc check-handed-with-matrices [step-input delta matrices]
  {:pre [(map? step-input) (exact-rational? delta) (>= delta 0) (map? matrices)]}
  (checked-handoff step-input delta matrices))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.QHanded"} check-handed-valid
  "Transcribe QHanded at DELTA using the stored posterior point and beliefs.
  Check the auxiliary predictedNext exactly, including before an early stop."
  [step-input delta]
  {:pre [(map? step-input) (number? delta) (exact-rational? delta) (>= delta 0)]}
  (checked-handoff step-input delta nil))

(defn- action-budget-from [step-input expected]
  {:pre [(map? step-input) (map? expected)] :post [(map? %)]}
  (let [t (:step step-input)
        horizon (count (first (:policy step-input)))
        active? (< t horizon)
        estimate (vector-max-residual (:stateEstimate step-input)
                                      (point-state-estimate step-input))
        masses (if active? (point-action-masses step-input) nil)
        chosen (:action step-input)
        most (if (and active? (some? chosen))
               (reduce (fn [largest mass]
                         (max largest 0 (- mass (get masses chosen))))
                       0 masses)
               0)
        handed-down (if active?
                      (vector-max-residual
                       (:handedDown step-input)
                       (:down expected)) 0)
        handed-first (if (= t 0)
                       (vector-max-residual
                        (:handedFirst step-input)
                        (:first expected)) 0)
        requirements {:estimate estimate :most most
                      :handed-down handed-down :handed-first handed-first}]
    {:status :ok :delta (reduce max 0 (vals requirements))
     :requirements requirements}))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.QAction"} action-least-delta
  "Derive the least absolute delta required by QAction and QHanded at the
  stored posterior point. Exact engine-derived fields normally make every
  residual zero; no delta is chosen to force an action."
  [step-input]
  {:pre [(map? step-input)] :post [(map? %)]}
  (action-budget-from step-input
                 (handed-values step-input (handoff-matrices step-input))))

(defn- assemble-step-with-policy
  [fuel model step-input observations options]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (map? step-input) (vector? (:policy step-input))
         (vector? observations) (map? options)]
   :post [(map? %)]}
  (reuse/with-rollouts model false
    (fn []
      (let [beta-choice (beta-representative (:precision step-input))]
        (if (not= :ok (:status beta-choice))
          beta-choice
          (let [beta (:beta beta-choice)
                t (:step step-input)
                fs (mapv (fn [policy]
                           (free-energy/free-energy fuel model policy observations t))
                         (:policy step-input))
                gs (efe/expected-free-energies fuel model (:policy step-input) observations t)
                rollout-step (attach-rollout fuel model step-input beta options)]
            (if (= :refused (:status rollout-step))
              rollout-step
              (let [value-step (attach-step-values fuel model rollout-step observations beta)]
                (if (= :refused (:status value-step))
                  value-step
                  (let [precision-result (:precision step-input)
                        base (cond-> (assoc value-step :beta beta :beta0 (:beta-prior model)
                                            :beta-rule (:rule beta-choice)
                                            :zero-excluded-cells
                                            (:zero-excluded-cells precision-result)
                                            :far-witness (:far-witness precision-result))
                               (contains? precision-result :up)
                               (assoc :up (:up precision-result))

                               (or (= :equal-prior (:convergence precision-result))
                                   (= :final-step (:convergence precision-result)))
                               (assoc :exact-table
                                      (record-values/exact-table
                                       (assoc value-step :beta beta
                                              :beta0 (:beta-prior model)))))
                        posterior-step (attach-posterior fuel model base fs gs)]
                    (if (= :refused (:status posterior-step))
                      posterior-step
                      (let [action-step (attach-action-values posterior-step)]
                        (if (or (= :refused (:status action-step))
                                (= :indeterminate (:status action-step)))
                          action-step
                          (let [posterior-budget (posterior-least-delta action-step)
                                matrices (handoff-matrices action-step)
                                expected-handoff (handed-values action-step matrices)
                                action-budget (action-budget-from action-step expected-handoff)
                                parts (assoc (:delta-parts action-step)
                                             :posterior (:delta posterior-budget)
                                             :action (:delta action-budget))
                                delta-step (reduce max 0 (vals parts))
                                posterior-check (check-posterior-valid action-step delta-step)
                                action-check (check-action-valid action-step delta-step)
                                handed-check (check-handoff action-step delta-step expected-handoff)
                                below (* delta-step 999/1000)
                                rollout-checks (recompute-check model action-step beta nil)
                                rollout-check (check-at rollout-checks delta-step delta-step)
                                belief-check (if (= :nothing (:received-kind action-step))
                                               (check-belief-nothing action-step delta-step)
                                               (check-belief-valid action-step delta-step))
                                gsum-check (check-gsum action-step beta delta-step)
                                posterior-below (check-posterior-valid action-step below)
                                action-below (check-action-valid action-step below)
                                handed-below (check-handoff action-step below expected-handoff)
                                rollout-below (check-at rollout-checks below below)
                                belief-below (if (= :nothing (:received-kind action-step))
                                               (check-belief-nothing action-step below)
                                               (check-belief-valid action-step below))
                                gsum-below (check-gsum action-step beta below)
                                missing (filterv
                                         (fn [field]
                                           (not (or (= field :beta) (= field :posterior)
                                                    (= field :policyPrior) (= field :logE)
                                                    (= field :logPosterior) (= field :logPrior)
                                                    (= field :action) (= field :stateEstimate)
                                                    (= field :handedDown)
                                                    (= field :handedFirst))))
                                         (:missing-fields action-step))]
                            (assoc action-step
                                   :delta-posterior (:delta posterior-budget)
                                   :posterior-requirements (:requirements posterior-budget)
                                   :delta-action (:delta action-budget)
                                   :action-requirements (:requirements action-budget)
                                   :delta-parts parts :delta-step delta-step
                                   :posterior-valid? (:valid posterior-check)
                                   :posterior-errors (:errors posterior-check)
                                   :action-valid? (:valid action-check)
                                   :action-errors (:errors action-check)
                                   :handed-valid? (:valid handed-check)
                                   :handed-errors (:errors handed-check)
                                   :step-valid? (and (:valid rollout-check)
                                                     (:valid belief-check)
                                                     (:valid gsum-check)
                                                     (:valid posterior-check)
                                                     (:valid action-check)
                                                     (:valid handed-check))
                                   :step-below-valid? (and (:valid rollout-below)
                                                           (:valid belief-below)
                                                           (:valid gsum-below)
                                                           (:valid posterior-below)
                                                           (:valid action-below)
                                                           (:valid handed-below))
                                   :missing-fields missing)))))))))))))))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.QRunValid"} assemble-step
  "Assemble one rational step at a beta fixed solely by beta-representative's
  midpoint-floor rule. OPTIONS supplies stated :n (default 256); no beta,
  delta, or n is searched to improve acceptance."
  [fuel model step-input observations options]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (map? step-input)
         (vector? observations) (map? options)]
   :post [(map? %)]}
  (if (not (vector? (:policy step-input)))
    (policy-refusal)
    (assemble-step-with-policy fuel model step-input observations options)))

(defn ^:no-doc likelihood-at [step-input state]
  {:pre [(map? step-input) (vector? (:A step-input))
         (integer? state) (<= 0 state) (< state (count (:A step-input)))]}
  (if (= :soft (:received-kind step-input))
    (get-in step-input [:likelihood state])
    (get-in step-input [:A state (:obs step-input)])))

(defn ^:no-doc qev [step-input policy-index]
  {:pre [(map? step-input) (vector? (:priorUnder step-input))
         (integer? policy-index) (<= 0 policy-index) (< policy-index (count (:priorUnder step-input)))]}
  (let [prior (get (:priorUnder step-input) policy-index)]
    (if (nil? prior)
      0
      (reduce (fn [total state]
                (+ total (* (likelihood-at step-input state)
                            (get prior state))))
              0 (range (count prior))))))

(defn- distribution-errors [part policy-index distribution delta]
  (if (nil? distribution)
    []
    (cond-> []
      (not (every? (fn [value] (>= value 0)) distribution))
      (conj {:part part :policy policy-index :reason :negative-entry})
      (> (abs (- (reduce + 0 distribution) 1)) delta)
      (conj {:part part :policy policy-index :reason :sum
             :residual (abs (- (reduce + 0 distribution) 1))}))))

(defn- first-step-errors [step-input]
  (if (not= 0 (:step step-input))
    []
    (vec
     (mapcat (fn [policy-index]
               (cond-> []
                 (not= (:D step-input) (get (:priorUnder step-input) policy-index))
                 (conj {:part :first :policy policy-index :field :priorUnder})
                 (not= 0 (get (:FBefore step-input) policy-index))
                 (conj {:part :first :policy policy-index :field :FBefore})))
             (range (count (:policy step-input)))))))

(defn- soft-step-error [step]
  (when (= :soft (:received-kind step))
    (model/soft-likelihood-error (:likelihood step) (count (:D step)))))

(defn ^:no-doc check-belief-measured
  "QBelief. On the measured route logEvidence and the F gap were checked once."
  [step-input delta measured]
  {:pre [(map? step-input) (exact-rational? delta) (>= delta 0)
         (or (nil? measured) (map? measured))]}
  (if-let [error (soft-step-error step-input)]
    {:valid false :errors [{:part (:reason error) :detail (:detail error)}]}
    (let [n-policies (count (:policy step-input))
        errors
        (vec
         (concat
          (first-step-errors step-input)
          (mapcat
           (fn [policy-index]
             (let [prior (get (:priorUnder step-input) policy-index)
                   belief-value (get (:belief step-input) policy-index)
                   f-before (get (:FBefore step-input) policy-index)
                   f-value (get-in step-input [:F policy-index :value])
                   log-evidence (get (:logEvidence step-input) policy-index)
                   evidence (if measured (get (:evidence measured) policy-index)
                                (qev step-input policy-index))
                   expected-belief? (and (some? prior) (pos? evidence))]
               (concat
                (cond-> []
                  (not= (some? prior) (some? f-before))
                  (conj {:part :prior_iff :policy policy-index})
                  (not= (some? belief-value) expected-belief?)
                  (conj {:part :belief_iff :policy policy-index})
                  (not= (some? f-value) (some? belief-value))
                  (conj {:part :F_iff :policy policy-index})
                  (not= (some? log-evidence) (some? belief-value))
                  (conj {:part :logEvidence_iff :policy policy-index}))
                (distribution-errors :prior_dist policy-index prior 0)
                (distribution-errors :belief_dist policy-index belief-value 0)
                (if (and (some? prior) (some? belief-value) (pos? evidence))
                  (mapcat
                   (fn [state]
                     (let [joint (* (likelihood-at step-input state)
                                    (get prior state))
                           expected (/ joint evidence)
                           actual (get belief-value state)]
                       (cond-> []
                         (not= actual expected)
                         (conj {:part :bayes :policy policy-index :state state
                                :residual (abs (- actual expected))})
                         (not= (= actual 0) (= joint 0))
                         (conj {:part :zero_iff :policy policy-index :state state}))))
                   (range (count prior)))
                  [])
                (if (and (nil? measured) (some? prior) (some? log-evidence))
                  (let [check (logcert/log-cert? (get-in step-input [:rollout :n])
                                                 delta log-evidence evidence)]
                    (if (:valid check)
                      []
                      [{:part :logEvidence_eq :policy policy-index
                        :conjuncts (:conjuncts check)}]))
                  [])
                (if (and (nil? measured) (some? f-value) (some? f-before) (some? log-evidence)
                         (> (abs (- f-value (- f-before log-evidence))) delta))
                  [{:part :F_eq :policy policy-index
                    :residual (abs (- f-value (- f-before log-evidence)))}]
                  []))))
           (range n-policies))))]
      {:valid (empty? errors) :errors errors})))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.QBelief"} check-belief-valid
  "Check the QBelief distributions and Bayes coordinates at zero. The log
  certificate and F equation still use DELTA. Soft receipts use QBeliefLik."
  [step-input delta]
  {:pre [(map? step-input) (number? delta) (exact-rational? delta) (>= delta 0)]
   :post [(map? %) (boolean? (:valid %))]}
  (check-belief-measured step-input delta nil))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.QBeliefNothing"} check-belief-nothing
  "Transcribe QBeliefNothing: exact belief=prior, absent logEvidence, and
  cumulative F unchanged from FBefore."
  [step-input delta]
  {:pre [(map? step-input) (number? delta) (exact-rational? delta) (>= delta 0)]
   :post [(map? %) (boolean? (:valid %))]}
  (let [errors
        (vec
         (concat
          (first-step-errors step-input)
          (mapcat
           (fn [policy-index]
             (let [prior (get (:priorUnder step-input) policy-index)
                   f-before (get (:FBefore step-input) policy-index)
                   belief-value (get (:belief step-input) policy-index)
                   log-evidence (get (:logEvidence step-input) policy-index)
                   f-value (get-in step-input [:F policy-index :value])]
               (concat
                (cond-> []
                  (not= (some? prior) (some? f-before))
                  (conj {:part :prior_iff :policy policy-index})
                  (not= belief-value prior)
                  (conj {:part :belief_eq :policy policy-index})
                  (some? log-evidence)
                  (conj {:part :logEvidence_none :policy policy-index})
                  (not= f-value f-before)
                  (conj {:part :F_eq :policy policy-index}))
                (distribution-errors :prior_dist policy-index prior 0))))
           (range (count (:policy step-input))))))]
    {:valid (empty? errors) :errors errors}))

(defn- reduced-zero? [recorded]
  (= :reducedIdenticallyZero (get-in recorded [:status :kind])))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.QGSum"} check-gsum
  "Check G against independently recorded risk+ambiguity-novelty at DELTA*BETA,
  plus both reduced-identically-zero consequences."
  [step-input beta delta]
  {:pre [(map? step-input) (number? beta) (exact-rational? beta) (pos? beta)
         (number? delta) (exact-rational? delta) (>= delta 0)]
   :post [(map? %) (boolean? (:valid %))]}
  (let [errors
        (vec
         (mapcat
          (fn [policy-index]
            (let [risk (get (:risk step-input) policy-index)
                  ambiguity (get (:ambiguity step-input) policy-index)
                  novelty (get (:novelty step-input) policy-index)
                  g (get (:G step-input) policy-index)]
              (cond-> []
                (and (some? (get (:belief step-input) policy-index))
                     (> (abs (- g (+ (:value risk) (:value ambiguity)
                                     (- (:value novelty)))))
                        (* delta beta)))
                (conj {:part :sum_eq :policy policy-index})
                (and (reduced-zero? novelty) (not= 0 (:value novelty)))
                (conj {:part :novelty_zero :policy policy-index})
                (and (reduced-zero? ambiguity) (not= 0 (:value ambiguity)))
                (conj {:part :ambiguity_zero :policy policy-index}))))
          (range (count (:policy step-input)))))]
    {:valid (empty? errors) :errors errors}))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.QBelief"} belief-least-delta
  "Derive the least numeric delta required by QBelief or QBeliefNothing.
  Exact support/Option clauses are verified separately and cannot be bought
  by increasing delta."
  [step-input received-kind]
  {:pre [(map? step-input) (keyword? received-kind)]
   :post [(map? %)]}
  (if (= :nothing received-kind)
    {:status :ok :delta 0}
    (let [requirements
          (mapv
           (fn [policy-index]
             (let [prior (get (:priorUnder step-input) policy-index)
                   belief-value (get (:belief step-input) policy-index)
                   f-before (get (:FBefore step-input) policy-index)
                   f-value (get-in step-input [:F policy-index :value])
                   log-evidence (get (:logEvidence step-input) policy-index)
                   evidence (qev step-input policy-index)
                   log-delta (get-in step-input [:logEvidenceCertificates policy-index :delta] 0)
                   bayes-delta
                   (if (and (some? prior) (some? belief-value) (pos? evidence))
                     (reduce (fn [largest state]
                               (max largest
                                    (abs (- (get belief-value state)
                                            (/ (* (likelihood-at step-input state)
                                                  (get prior state))
                                               evidence)))))
                             0 (range (count prior)))
                     0)
                   f-delta (if (and (some? f-value) (some? f-before)
                                    (some? log-evidence))
                             (abs (- f-value (- f-before log-evidence)))
                             0)]
               (max log-delta bayes-delta f-delta
                    (if (some? prior) (abs (- (reduce + 0 prior) 1)) 0)
                    (if (some? belief-value)
                      (abs (- (reduce + 0 belief-value) 1)) 0))))
           (range (count (:policy step-input))))]
      {:status :ok :delta (reduce max 0 requirements) :requirements requirements})))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.QGSum"} gsum-least-delta
  "Derive max_p |G-(risk+ambiguity-novelty)|/beta exactly over Fin-indexed
  policies; exact ratios are Q embedded in R."
  [step-input beta]
  {:pre [(map? step-input) (number? beta) (exact-rational? beta) (pos? beta)]
   :post [(map? %)]}
  (let [requirements
        (mapv (fn [policy-index]
                (if (nil? (get (:belief step-input) policy-index))
                  0
                  (/ (abs (- (get (:G step-input) policy-index)
                             (+ (get-in step-input [:risk policy-index :value])
                                (get-in step-input [:ambiguity policy-index :value])
                                (- (get-in step-input [:novelty policy-index :value])))))
                     beta)))
              (range (count (:policy step-input))))]
    {:status :ok :delta (reduce max 0 requirements) :requirements requirements}))

(defn- recorded-f [result]
  (if (:top result)
    {:value nil :status :computed :engine-interval result}
    (let [value (record-values/record-point nil result)]
      {:value value
       :status (if (and (= value 0)
                        (contains?
                         #{"DarkTower.AIF.Trial.stepFreeEnergyReceived_nothing_zero"
                           "DarkTower.AIF.Trial.freeEnergyReceived_nothing_succ"}
                         (:lean result)))
                 {:kind :reducedIdenticallyZero :reduction (:lean result)}
                 :computed)
       :engine-interval result})))

(defn- evidence-certificate [step-input policy-index fuel]
  (let [evidence (qev step-input policy-index)]
    (if (zero? evidence)
      nil
      (let [result (log-reuse/certify-log evidence
                                        {:n (get-in step-input [:rollout :n])
                                         :fuel fuel
                                         :delta-max (get-in step-input [:rollout :n])})]
        (if (= :ok (:status result))
          {:l (get-in result [:certificate :l])
           :delta (get-in result [:certificate :delta])
           :value evidence :certificate result}
          result)))))

(defn- attach-step-values-with-policy
  [fuel model step-input observations beta]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (map? step-input) (vector? (:policy step-input))
         (vector? observations) (number? beta) (exact-rational? beta) (pos? beta)]
   :post [(map? %)]}
  (let [t (:step step-input)
        received (get observations t)
        received-kind (:kind received)
        step-input (cond-> step-input
                     (= :soft received-kind)
                     (merge (assoc (dissoc received :kind) :received-kind :soft)))
        policies (:policy step-input)
        f-before-results (mapv (fn [policy]
                                 (if (= t 0)
                                   {:top false :lo 0 :hi 0}
                                   (free-energy/free-energy fuel model policy observations (dec t))))
                               policies)
        f-results (mapv (fn [policy]
                          (free-energy/free-energy fuel model policy observations t))
                        policies)
        g-results (efe/expected-free-energies fuel model policies observations t)
        certificates (if (= :nothing received-kind)
                       (vec (repeat (count policies) nil))
                       (mapv (fn [policy-index]
                               (evidence-certificate step-input policy-index fuel))
                             (range (count policies))))
        refusal (first (filterv (fn [certificate]
                                  (and (map? certificate)
                                       (= :refused (:status certificate))))
                                certificates))]
    (if (some? refusal)
      refusal
      (let [with-values
            (assoc step-input
                   :received-kind received-kind
                   :FBefore (mapv (fn [result]
                                    (record-values/record-point nil result))
                                  f-before-results)
                   :logEvidence (mapv (fn [certificate]
                                        (if (nil? certificate) nil (:l certificate)))
                                      certificates)
                   :logEvidenceCertificates certificates
                   :F (mapv recorded-f f-results)
                   :G (mapv (fn [result]
                              (record-values/record-point 0 result))
                            g-results))
            belief-budget (belief-least-delta with-values received-kind)
            gsum-budget (gsum-least-delta with-values beta)
            parts {:rollout (:delta-rollout with-values)
                   :belief (:delta belief-budget)
                   :gsum (:delta gsum-budget)}
            delta-step (reduce max 0 (vals parts))
            belief-check (if (= :nothing received-kind)
                           (check-belief-nothing with-values delta-step)
                           (check-belief-valid with-values delta-step))
            gsum-check (check-gsum with-values beta delta-step)
            rollout-checks (recompute-check model with-values beta nil)
            rollout-check (check-at rollout-checks delta-step delta-step)
            below (* delta-step 999/1000)
            belief-below (if (= :nothing received-kind)
                           (check-belief-nothing with-values below)
                           (check-belief-valid with-values below))
            gsum-below (check-gsum with-values beta below)
            rollout-below (check-at rollout-checks below below)
            missing (filterv (fn [field]
                               (not (or (= field :FBefore) (= field :logEvidence)
                                        (= field :F) (= field :G))))
                             (:missing-fields with-values))]
        (assoc with-values
               :delta-belief (:delta belief-budget)
               :belief-requirements (:requirements belief-budget)
               :delta-gsum (:delta gsum-budget)
               :gsum-requirements (:requirements gsum-budget)
               :delta-step delta-step
               :delta-parts parts
               :belief-valid? (:valid belief-check)
               :belief-errors (:errors belief-check)
               :gsum-valid? (:valid gsum-check)
               :gsum-errors (:errors gsum-check)
               :step-valid? (and (:valid rollout-check) (:valid belief-check)
                                 (:valid gsum-check))
               :step-below-valid? (and (:valid rollout-below) (:valid belief-below)
                                       (:valid gsum-below))
               :missing-fields missing)))))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.QBelief"} attach-step-values
  "Attach cumulative F, evidence logs, generic G, and the least belief/G-sum
  deltas to an already rollout-attached step. OBSERVATIONS is the real run
  prefix through this step; BETA remains explicit until precision chooses a
  StepRecord representative."
  [fuel model step-input observations beta]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (map? step-input)
         (vector? observations) (number? beta) (exact-rational? beta) (pos? beta)]
   :post [(map? %)]}
  (if (not (vector? (:policy step-input)))
    (policy-refusal)
    (attach-step-values-with-policy fuel model step-input observations beta)))
