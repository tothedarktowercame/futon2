(ns futon2.aif.generic.rollout-record
  "Exact rational QRollout production and checking.

  Mirrors RationalCheckRollout.lean:62-71, :116-143 and :228-243.
  Vector position i represents Fin i and integers/ratios represent Q embedded
  in R. Logarithms alone are approximate, through LogCert; rollout states,
  outcomes, novelty and all checker residuals remain exact rationals."
  (:require [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.efe :as efe]
            [futon2.aif.generic.logcert :as logcert]
            [futon2.aif.generic.model :as model]))

(defn- exact-rational? [value]
  (or (integer? value) (ratio? value)))

(defn- midpoint [interval]
  (/ (+ (:lo interval) (:hi interval)) 2))

(defn- certify-request [n fuel request]
  (let [result (logcert/certify-log (:value request)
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

(defn- future-outcome [model step-input policy-index absolute-step outcome]
  (let [t (:step step-input)
        current-belief (get (:belief step-input) policy-index)
        rest-policy (subvec (get (:policy step-input) policy-index) t)
        planning-model (assoc model :D current-belief)]
    (belief/predicted-outcome planning-model rest-policy (- absolute-step t) outcome)))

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
                   outcome (range n-outcomes)
                   :let [value (future-outcome model step-input policy-index
                                               absolute-step outcome)]
                   :when (not (zero? value))]
               {:path [:logPred policy-index absolute-step outcome]
                :value value}))]
    (if (some? zero-preference)
      {:status :refused :reason :zero-preference-has-no-log
       :part :logC :tau (:tau zero-preference) :outcome (:outcome zero-preference)}
      {:status :ok :requests (vec (concat a-requests c-requests pred-requests))})))

(defn- log-value [certificates path]
  (let [entry (first (filterv (fn [certificate] (= path (:path certificate)))
                              certificates))]
    (if (some? entry) (:l entry) 0)))

(defn ^{:spec/lean "DarkTower.AIF.QRollout"} rollout-logs
  "Certify QRollout logA, logC and logPred with one caller-supplied n.
  The shared delta-l is the maximum individual passing delta. Increasing
  delta makes all five LogCert conjuncts weaker on their proved ranges, but
  every certificate is nevertheless rechecked at the shared value."
  [model step-input options]
  {:pre [(map? model) (map? step-input) (map? options)]
   :post [(map? %)]}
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
                                     (log-value certificates [:logA state outcome]))
                                   (range n-outcomes)))
                           (range n-states))
               :logC (mapv (fn [tau]
                             (mapv (fn [outcome]
                                     (log-value certificates [:logC tau outcome]))
                                   (range n-outcomes)))
                           (range (inc horizon)))
               :logPred (mapv (fn [policy-index]
                                (mapv (fn [tau]
                                        (mapv (fn [outcome]
                                                (log-value certificates
                                                           [:logPred policy-index tau outcome]))
                                              (range n-outcomes)))
                                      (range (inc horizon))))
                              (range n-policies))
               :certificates certificates})))))))

(defn- rollout-state [model step-input policy-index k]
  (let [t (:step step-input)
        planning-model (assoc model :D (get (:belief step-input) policy-index))
        rest-policy (subvec (get (:policy step-input) policy-index) t)]
    (belief/rollout-state planning-model rest-policy k)))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.qnovelty"} qnovelty
  "Exact Q novelty over future Fin(H-step) positions."
  [model step-input policy-index]
  {:pre [(map? model) (map? step-input) (int? policy-index)
         (>= policy-index 0)]
   :post [(number? %) (exact-rational? %)]}
  (let [remaining (- (:horizon model) (:step step-input))]
    (reduce
     (fn [total k]
       (let [state-mass (rollout-state model step-input policy-index (inc k))]
         (+ total
            (reduce
             (fn [state-total state]
               (+ state-total
                  (* (get state-mass state)
                     (reduce (fn [outcome-total outcome]
                               (+ outcome-total
                                  (* (get-in model [:A state outcome])
                                     (get-in step-input [:W outcome state]))))
                             0 (range (count (:observations model)))))))
             0 (range (count (:states model)))))))
     0 (range remaining))))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.qambiguity"} qambiguity
  "Compute stored-log ambiguity exactly; vector indices are Fin indices and
  ratios are Q embedded in R."
  [model step-input logs policy-index]
  {:pre [(map? model) (map? step-input) (map? logs)
         (int? policy-index) (>= policy-index 0)]
   :post [(number? %) (exact-rational? %)]}
  (let [remaining (- (:horizon model) (:step step-input))]
    (reduce
     (fn [total k]
       (let [state-mass (rollout-state model step-input policy-index (inc k))]
         (+ total
            (reduce (fn [state-total state]
                      (+ state-total
                         (* (get state-mass state)
                            (- (reduce (fn [outcome-total outcome]
                                         (+ outcome-total
                                            (* (get-in model [:A state outcome])
                                               (get-in logs [:logA state outcome]))))
                                       0 (range (count (:observations model))))))))
                    0 (range (count (:states model)))))))
     0 (range remaining))))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.qambiguitySlack"} qambiguity-slack
  "Compute the exact nonnegative coefficient of delta-l in ambiguity."
  [model step-input policy-index]
  {:pre [(map? model) (map? step-input) (int? policy-index) (>= policy-index 0)]
   :post [(number? %) (exact-rational? %) (>= % 0)]}
  (let [remaining (- (:horizon model) (:step step-input))]
    (reduce
     (fn [total k]
       (let [state-mass (rollout-state model step-input policy-index (inc k))]
         (+ total
            (reduce (fn [state-total state]
                      (+ state-total
                         (* (abs (get state-mass state))
                            (reduce (fn [row-total outcome]
                                      (+ row-total (abs (get-in model [:A state outcome]))))
                                    0 (range (count (:observations model)))))))
                    0 (range (count (:states model)))))))
     0 (range remaining))))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.qrisk"} qrisk
  "Compute stored-log risk at absolute Fin(H+1) preference/logPred indices."
  [model step-input logs policy-index]
  {:pre [(map? model) (map? step-input) (map? logs)
         (int? policy-index) (>= policy-index 0)]
   :post [(number? %) (exact-rational? %)]}
  (let [t (:step step-input)
        remaining (- (:horizon model) t)]
    (reduce
     (fn [total k]
       (let [absolute-step (+ t k 1)
             outcomes (mapv (fn [outcome]
                              (future-outcome model step-input policy-index
                                              absolute-step outcome))
                            (range (count (:observations model))))]
         (+ total
            (reduce (fn [outcome-total outcome]
                      (+ outcome-total
                         (* (get outcomes outcome)
                            (- (get-in logs [:logPred policy-index absolute-step outcome])
                               (get-in logs [:logC absolute-step outcome])))))
                    0 (range (count outcomes))))))
     0 (range remaining))))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.qriskSlack"} qrisk-slack
  "Compute the exact nonnegative coefficient of 2*delta-l in risk."
  [model step-input policy-index]
  {:pre [(map? model) (map? step-input) (int? policy-index) (>= policy-index 0)]
   :post [(number? %) (exact-rational? %) (>= % 0)]}
  (let [t (:step step-input)
        remaining (- (:horizon model) t)]
    (reduce
     (fn [total k]
       (+ total
          (reduce (fn [outcome-total outcome]
                    (+ outcome-total
                       (abs (future-outcome model step-input policy-index
                                            (+ t k 1) outcome))))
                  0 (range (count (:observations model))))))
     0 (range remaining))))

(defn- engine-terms [fuel model step-input policy-index]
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
            ambiguity-interval (reduce (fn [total k]
                                         (let [part (efe/step-ambiguity
                                                     fuel planning-model rest-policy k)]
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
         :novelty {:value novelty-value :status :computed
                   :engine-interval {:lo novelty-value :hi novelty-value}}}))))

(defn- policy-required-deltas [step-input logs terms beta policy-index]
  (if (nil? (get (:belief step-input) policy-index))
    {:risk 0 :ambiguity 0 :novelty 0}
    (let [delta-l (:delta-l logs)
          risk-record (get-in terms [policy-index :risk :value])
          ambiguity-record (get-in terms [policy-index :ambiguity :value])
          novelty-record (get-in terms [policy-index :novelty :value])
          risk-computed (qrisk (:model step-input) step-input logs policy-index)
          ambiguity-computed (qambiguity (:model step-input) step-input logs policy-index)
          novelty-computed (qnovelty (:model step-input) step-input policy-index)]
      {:risk (/ (+ (abs (- risk-record risk-computed))
                   (* 2 delta-l (qrisk-slack (:model step-input) step-input policy-index)))
                beta)
       :ambiguity (/ (+ (abs (- ambiguity-record ambiguity-computed))
                        (* delta-l
                           (qambiguity-slack (:model step-input) step-input policy-index)))
                     beta)
       :novelty (/ (abs (- novelty-record novelty-computed)) beta)})))

(defn- stored-log [logs path]
  (get-in logs path))

(defn- log-errors [logs]
  (vec
   (keep (fn [certificate]
           (let [path (:path certificate)
                 stored (stored-log logs path)
                 check (logcert/log-cert? (:n logs) (:delta-l logs)
                                          stored (:value certificate))]
             (when (not (:valid check))
               {:part :LogCert :path path :conjuncts (:conjuncts check)})))
         (:certificates logs))))

(defn- w-observation-by-state? [model step-input]
  (and (vector? (:W step-input))
       (= (count (:observations model)) (count (:W step-input)))
       (every? (fn [row]
                 (and (vector? row) (= (count (:states model)) (count row))))
               (:W step-input))))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.QRolloutValid"} check-rollout-valid
  "Check stored log certificates and all three QRolloutValid inequalities at
  DELTA. The result names LogCert, risk, ambiguity, or novelty failures."
  [model step-input beta delta]
  {:pre [(map? model) (map? step-input) (number? beta)
         (exact-rational? beta) (pos? beta) (number? delta)
         (exact-rational? delta) (>= delta 0)]
   :post [(map? %) (boolean? (:valid %))]}
  (if (not (w-observation-by-state? model step-input))
    {:valid false
     :errors [{:part :qnovelty/W-index-order
               :expected [(count (:observations model)) (count (:states model))]}]}
    (let [logs (:rollout step-input)
        terms (mapv (fn [policy-index]
                      {:risk (get (:risk step-input) policy-index)
                       :ambiguity (get (:ambiguity step-input) policy-index)
                       :novelty (get (:novelty step-input) policy-index)})
                    (range (count (:policy step-input))))
        input (assoc step-input :model model)
        requirements (mapv (fn [policy-index]
                             (policy-required-deltas input logs terms beta policy-index))
                           (range (count (:policy step-input))))
        log-failures (log-errors logs)
        term-failures
        (vec
         (mapcat (fn [policy-index]
                   (let [requirement (get requirements policy-index)]
                     (keep (fn [part]
                             (when (> (get requirement part) delta)
                               {:part part :policy policy-index
                                :required (get requirement part) :delta delta}))
                           [:risk :ambiguity :novelty])))
                 (range (count requirements))))
        errors (vec (concat log-failures term-failures))]
      {:valid (empty? errors) :errors errors :requirements requirements})))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.QRolloutValid"} rollout-least-delta
  "Derive the least QRolloutValid delta for the stored representatives and
  shared delta-l. BETA is explicit because the current precision result is a
  bracket, not an honestly chosen StepRecord.beta."
  [model step-input logs terms beta]
  {:pre [(map? model) (map? step-input) (map? logs) (vector? terms)
         (number? beta) (exact-rational? beta) (pos? beta)]
   :post [(map? %)]}
  (let [input (assoc step-input :model model)
        requirements (mapv (fn [policy-index]
                             (policy-required-deltas input logs terms beta policy-index))
                           (range (count (:policy step-input))))
        delta (reduce (fn [largest requirement]
                        (max largest (:risk requirement)
                             (:ambiguity requirement) (:novelty requirement)))
                      0 requirements)
        provisional (assoc step-input :rollout logs
                           :risk (mapv :risk terms)
                           :ambiguity (mapv :ambiguity terms)
                           :novelty (mapv :novelty terms))
        at-delta (check-rollout-valid model provisional beta delta)
        below-delta (if (zero? delta)
                      at-delta
                      (check-rollout-valid model provisional beta (* delta 999/1000)))]
    {:status :ok :delta delta :requirements requirements :beta beta
     :valid (:valid at-delta) :errors (:errors at-delta)
     :below-valid (:valid below-delta)}))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.QRolloutValid"} attach-rollout
  "Attach independently produced engine term representatives, QRollout logs,
  and the derived least rollout delta to one partial QStepRecord."
  [fuel model step-input beta options]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (map? step-input)
         (number? beta) (exact-rational? beta) (pos? beta) (map? options)]
   :post [(map? %)]}
  (let [logs (rollout-logs model step-input options)]
    (if (= :refused (:status logs))
      logs
      (let [terms (mapv (fn [policy-index]
                          (engine-terms fuel model step-input policy-index))
                        (range (count (:policy step-input))))
            checked (rollout-least-delta model step-input logs terms beta)
            provisional (assoc step-input
                               :rollout logs
                               :risk (mapv :risk terms)
                               :ambiguity (mapv :ambiguity terms)
                               :novelty (mapv :novelty terms))
            at-delta (check-rollout-valid model provisional beta (:delta checked))
            below-delta (if (zero? (:delta checked))
                          at-delta
                          (check-rollout-valid model provisional beta
                                               (* (:delta checked) 999/1000)))
            missing (filterv (fn [field]
                               (not (or (= field :risk)
                                        (= field :ambiguity)
                                        (= field :novelty))))
                             (:missing-fields step-input))]
        (assoc provisional
               :delta-rollout (:delta checked)
               :rollout-valid? (:valid at-delta)
               :rollout-errors (:errors at-delta)
               :rollout-below-valid? (:valid below-delta)
               :rollout-requirements (:requirements checked)
               :missing-fields missing)))))
