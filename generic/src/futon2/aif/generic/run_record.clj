(ns futon2.aif.generic.run-record
  "Assembly and rational checking of the run portion of QTrialRecord.

  Mirrors DarkTower.AIF.QTrialRecord.QRunValid in RationalCheckTrial.lean:
  QStored, QSame, QSteps, QChain, QRunState, and QTest. Vector positions are
  finite Lean indices and exact Clojure ratios embed Q into R. The stopping
  statistic is deliberately adapter-selected: :estimate-uncertainty is
  1-max_s stateEstimate(s), analogous to the task adapter's 1-P(completed).
  :first-state-uncertainty takes the same maximum on the first state
  smoothed through the current prefix (Stopping.lean:134-160,380-405).
  Count-sourced trials also compute QLearn's exact after-counts from the
  stored received values, smoothed estimates, and stop posterior. Smoothing
  before the stop is Lean's declared trust boundary (RunRecord.lean:150-160):
  its correctness rests on the engine's forward-backward calculation, while
  QLearn checks that the stored values are used exactly."
  (:require [futon2.aif.generic.likelihood-precision :as lp]
            [futon2.aif.generic.logcert :as logcert]
            [futon2.aif.generic.logcert-reuse :as log-reuse]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.rollout-record :as rollout]
            [futon2.aif.generic.precision-certificate :as certificate]
            [futon2.aif.generic.enclosures :as enclosures]
            [futon2.aif.generic.run-settings :as settings]
            [futon2.aif.generic.transcendental :as real]
            [futon2.aif.generic.transition-counts :as transitions]))

(defn- exact-rational? [value]
  (or (integer? value) (ratio? value)))

(defn- distribution-valid? [xs delta]
  {:pre [(sequential? xs) (every? number? xs) (exact-rational? delta) (>= delta 0)]}
  (and (every? #(>= % 0) xs)
       (<= (abs (-' (reduce +' 0 xs) 1)) delta)))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.QModel"} check-model
  "QDist bounds the row sum at delta. QModel also requires nonnegative W
  and QPreference requires strictly positive C. The one-argument check
  retains the exact (zero tolerance) test."
  ([step]
   {:pre [(map? step)]}
   (check-model step 0))
  ([step delta]
   {:pre [(map? step) (exact-rational? delta) (>= delta 0)]
    :post [(map? %) (boolean? (:valid %))]}
   (let [rows (concat (:A step) (mapcat identity (:B step)) [(:D step)])
         errors (cond-> []
                  (not (every? #(distribution-valid? % delta) rows))
                  (conj {:part :QModel/dist})
                  (not (every? #(every? (fn [x] (>= x 0)) %) (:W step)))
                  (conj {:part :QModel/W})
                  (not (every? #(and (distribution-valid? % delta) (every? pos? %))
                               (:C step)))
                  (conj {:part :QPreference}))]
     {:valid (empty? errors) :errors errors :delta delta})))

(defn- policy-smoothed [steps stop policy-index]
  {:pre []}
  ;; Keep the ordinary reader's source indices and skip zero-prior cells
  ;; in the shared backward step. Transition evidence has its own shapes.
  (let [t stop]
    ^{:decreases t}
    (loop [t t result [(get-in steps [stop :belief policy-index])]]
      (cond
        (nil? (peek result)) nil
        (zero? t) (vec (rseq result))
        :else
        (let [k (dec' t)
              source (get steps k)
              filtered (get-in source [:belief policy-index])
              prior (get-in steps [t :priorUnder policy-index])
              policy (get-in source [:policy policy-index])]
          (when (and filtered prior policy)
            (recur k (conj result (transitions/backward-one (get-in source [:B (get policy k)])
                                                          filtered prior (peek result))))))))))

(defn- smoothed-run [steps stop]
  (let [last-step (get steps stop)
        posterior (:posterior last-step)
        indices (range (count (:policy last-step)))
        supported (filterv #(pos? (get posterior %)) indices)
        paths (mapv #(policy-smoothed steps stop %) supported)
        failed (first (keep-indexed (fn [i path] (when (nil? path) (get supported i))) paths))]
    (cond
      (some nil? (take (inc stop) steps))
      {:status :refused :reason :missing-step-prefix :t stop}
      ;; mix permits an absent path at zero weight. ANS-40 also requires
      ;; an actual terminal filter for each positive weight.
      (some? failed)
      {:status :refused :reason :missing-smoothed-policy :t stop :policy failed}
      :else
      (mapv (fn [t]
              (if (= t stop)
                (:stateEstimate last-step)
                (mapv (fn [s]
                        (reduce + 0 (map (fn [p path] (* (get posterior p) (get-in path [t s])))
                                         supported paths)))
                      (range (count (:D last-step))))))
            (range (inc stop))))))

(defn ^:no-doc checked-result
  "Force nested lazy results inside the catch, preserving the original value."
  [check on-failure]
  (try
    (let [result (check)]
      (dorun (tree-seq coll? seq result))
      result)
    (catch Exception e (on-failure e))
    (catch AssertionError e (on-failure e))))

(defn ^:no-doc fault-errors [exception fields]
  ;; A diagnostic can itself encounter a broken collection or key lookup.
  (let [unknown [{:part :malformed-record :field :unidentified
                  :exception (.getName (class exception))}]]
    (checked-result
     #(if-let [names (seq (distinct (fields)))]
        (mapv (fn [field] {:part :malformed-record :field field}) names)
        unknown)
     (constantly unknown))))

(defn- stopping-statistic*
  ([statistic step]
   (stopping-statistic* statistic step []))
  ([statistic step previous]
   {:pre [(keyword? statistic) (map? step) (vector? previous)]
    :post [(or (map? %) (exact-rational? %))]}
   (case statistic
     :estimate-uncertainty (- 1 (reduce max (:stateEstimate step)))
     :first-state-uncertainty
     (if (and (= (:step step) (count previous)) (every? some? previous))
       (let [smoothed (smoothed-run (conj previous step) (:step step))]
         (if (map? smoothed)
           smoothed
           (- 1 (reduce max (first smoothed)))))
       {:status :refused :reason :missing-step-prefix})
     {:status :refused :reason :unknown-stop-statistic :statistic statistic})))

(defn- numeric-row? [row]
  (and (sequential? row) (every? number? row)))

(defn- rows? [width rows]
  (and (vector? rows)
       (every? #(and (numeric-row? %) (= width (count %))) rows)))

(defn- smoothing-fields [step previous]
  (let [states (when (vector? (:D step)) (count (:D step)))
        steps (conj previous step)]
    (cond-> []
      ;; RationalCheck.lean:163–164,173,176 QStepRecord.B, D, priorUnder, belief
      (not states) (conj :D)
      (some #(not (and (vector? (:B %)) (every? (partial rows? states) (:B %)))) previous)
      (conj :B)
      (some #(not (and (vector? (:belief %)) (rows? states (filterv some? (:belief %))))) steps)
      (conj :belief)
      (some #(not (and (vector? (:priorUnder %)) (rows? states (filterv some? (:priorUnder %)))))
            (rest steps)) (conj :priorUnder))))

(defn- statistic-fields [statistic step previous]
  (cond-> []
    (not (keyword? statistic)) (conj :statistic)
    (not (map? step)) (conj :step)
    (not (vector? previous)) (conj :previous)
    ;; RationalCheck.lean:187 QStepRecord.stateEstimate
    (and (map? step) (or (= :estimate-uncertainty statistic) (empty? previous))
         (not (and (numeric-row? (:stateEstimate step)) (seq (:stateEstimate step))
                   (every? exact-rational? (:stateEstimate step)))))
    (conj :stateEstimate)
    ;; RationalCheck.lean:171,183 QStepRecord.policy, posterior
    (and (= :first-state-uncertainty statistic) (map? step)
         (not (or (nil? (:policy step)) (sequential? (:policy step))))) (conj :policy)
    (and (= :first-state-uncertainty statistic) (map? step)
         (sequential? (:policy step)) (seq (:policy step))
         (not (and (vector? (:posterior step)) (numeric-row? (:posterior step))
                   (<= (count (:policy step)) (count (:posterior step)))))) (conj :posterior)
    (and (= :first-state-uncertainty statistic) (vector? previous) (seq previous))
    (into (smoothing-fields step previous))))

(defn ^{:spec/lean "DarkTower.AIF.QTrialRecord.QTest"} stopping-statistic
  "Return 1 minus the largest state mass. For :estimate-uncertainty use
  the current estimate. For :first-state-uncertainty use the estimate at
  tau = 0 through this step only (QTrialRecord.prefixFirst). Earlier steps
  supply filters, transitions and predictions, the current step supplies
  the policy posterior. A failed supported path refuses the statistic.
  A thrown check returns a named malformed-record refusal."
  ([statistic step]
   (stopping-statistic statistic step []))
  ([statistic step previous]
   (checked-result
    #(stopping-statistic* statistic step previous)
    (fn [e]
      (let [errors (fault-errors e #(statistic-fields statistic step previous))]
        {:status :refused :reason :malformed-record
         :fields (mapv :field errors) :errors errors})))))

(defn- stopping-values [statistic steps]
  (mapv (fn [t]
          (stopping-statistic* statistic (get steps t) (subvec steps 0 t)))
        (range (count steps))))

(defn- learning-missing []
  {:status :missing :reason :learning-not-implemented})

(defn- model-counts-missing []
  {:status :missing :reason :model-not-from-counts})

(defn- zero-vector [size]
  (mapv (fn [_] 0) (range size)))

(defn- qvec-at [record t observation-count]
  (let [received (get-in record [:rcv t])]
    (cond
      (nil? received) (zero-vector observation-count)
      (= :nothing (:kind received)) (zero-vector observation-count)
      (= :soft (:kind received)) (:l received)
      (= :said (:kind received))
      (mapv (fn [observation]
              (if (= observation (:value received)) 1 0))
            (range observation-count))
      :else (zero-vector observation-count))))

(defn- qsmoothed-at [record t state-count]
  (let [smoothed (get-in record [:smoothed t])]
    (if (nil? smoothed) (zero-vector state-count) smoothed)))

(defn- learned-counts [record]
  (let [whole (:wholeCounts record)
        a-before (:aBefore whole)
        c-before (:cBefore whole)
        d-before (:dBefore record)
        e-before (:eBefore record)
        horizon (dec (count (:rcv record)))
        state-count (count d-before)
        observation-count (count c-before)
        policy-count (count e-before)
        qvecs (mapv (fn [t] (qvec-at record t observation-count))
                    (range (inc horizon)))
        qsmoothed (mapv (fn [t] (qsmoothed-at record t state-count))
                        (range (inc horizon)))
        stop-posterior (get-in record [:step (:stop record) :posterior])
        a-after
        (mapv (fn [state]
                (mapv (fn [observation]
                        (+ (* (:omegaA record) (get-in a-before [state observation]))
                           (* (:etaA record)
                              (reduce (fn [total t]
                                        (+ total (* (get-in qvecs [t observation])
                                                    (get-in qsmoothed [t state]))))
                                      0 (range (inc horizon))))))
                      (range observation-count)))
              (range state-count))
        c-after
        (mapv (fn [observation]
                (+ (* (:omegaC record) (get c-before observation))
                   (* (:etaC record)
                      (reduce (fn [total t]
                                (+ total (get-in qvecs [t observation])))
                              0 (range (inc horizon))))))
              (range observation-count))
        d-after
        (mapv (fn [state]
                (+ (* (:omegaD record) (get d-before state))
                   (get-in qsmoothed [0 state])))
              (range state-count))
        e-after
        (mapv (fn [policy]
                (+ (* (:omegaE record) (get e-before policy))
                   (* (:etaE record) (get stop-posterior policy))))
              (range policy-count))]
    {:aAfter a-after :cAfter c-after :dAfter d-after :eAfter e-after}))

(defn- tighten-delta [fuel n l value lower upper]
  {:pre [(int? fuel) (>= fuel 0) (int? n) (pos? n)
         (number? l) (number? value) (number? lower) (number? upper)]
   :decreases fuel
   :post [(number? %) (exact-rational? %)]}
  (if (= fuel 0)
    upper
    (let [midpoint (/ (+' lower upper) 2)]
      (if (:valid (logcert/log-cert? n midpoint l value))
        (tighten-delta (-' fuel 1) n l value lower midpoint)
        (tighten-delta (-' fuel 1) n l value midpoint upper)))))

(defn- log-allowance [n fuel value]
  {:pre [(integer? n) (pos? n) (integer? fuel) (>= fuel 0)
         (exact-rational? value) (pos? value)]}
  (let [result (logcert/certify-log value {:n n :fuel fuel :delta-max n})
        certificate (:certificate result)]
    (if (= :ok (:status result))
      {:raw (:delta certificate)
       :tight (tighten-delta 20 n (:l certificate) value 0 (:delta certificate))}
      {:reason (:reason result)})))

(defn- tighten-certificate [n certificate]
  (if (nil? certificate)
    nil
    (let [{:keys [l value delta]} certificate
          fuel 20]
      (assoc certificate :delta
             (log-reuse/cached-tightening fuel n l value delta
                                       #(tighten-delta fuel n l value 0 delta))))))

(defn- tighten-step-certificates [step]
  (let [n (get-in step [:rollout :n])
        tighten-many (fn [certificates]
                       (mapv (fn [certificate]
                               (tighten-certificate n certificate)) certificates))]
    (-> step
        (update-in [:rollout :certificates] tighten-many)
        (update :logECertificates tighten-many)
        (update :logPosteriorCertificates tighten-many)
        (update :logPriorCertificates tighten-many)
        (update :logEvidenceCertificates tighten-many))))

(defn- shared-rollout [model step delta-l]
  {:pre [(map? model) (map? step) (vector? (:policy step)) (map? (:rollout step))
         (exact-rational? delta-l) (>= delta-l 0)]}
  (let [logs (assoc (:rollout step) :delta-l delta-l)
        terms (mapv (fn [index]
                      {:risk (get (:risk step) index)
                       :ambiguity (get (:ambiguity step) index)
                       :novelty (get (:novelty step) index)})
                    (range (count (:policy step))))
        budget (rollout/rollout-least-delta model step logs terms (:beta step))]
    (-> step
        (assoc :rollout logs)
        (assoc :delta-rollout (:delta budget))
        (assoc :rollout-valid? (:valid budget)))))

(defn- recompute-parts [step]
  (let [posterior (:delta (rollout/posterior-least-delta step))
        belief (:delta (rollout/belief-least-delta step (:received-kind step)))
        gsum (:delta (rollout/gsum-least-delta step (:beta step)))
        action (:delta (rollout/action-least-delta step))]
    (assoc step :delta-parts {:rollout (:delta-rollout step) :belief belief
                              :gsum gsum :posterior posterior :action action})))

(defn- truncate [values stop horizon]
  (mapv (fn [t] (if (<= t stop) (get values t) nil)) (range (inc horizon))))

(defn- certify-soft-row [row xi options]
  {:pre [(vector? row) (vector? xi) (= (count row) (count xi)) (map? options)]}
  ;; QSoftLik (RationalCheckSoft.lean:335–341). Unweighted entries and
  ;; weighted zeros have no log obligation. Even in a zero row, certify
  ;; each other active positive entry for the receipt.
  (let [i 0
        certificates ^{:decreases (-' (count row) i)}
        (loop [i i result []]
          (if (= i (count row))
            result
            (let [value (get row i)
                  certificate (when (and (pos? (get xi i)) (pos? value))
                                (log-reuse/certify-log value options))]
              (recur (inc' i) (conj result certificate)))))]
    (if-let [failure (some #(when (and % (not= :ok (:status %))) %) certificates)]
      (select-keys failure [:status :reason])
      {:logs (mapv #(get-in % [:certificate :l] 0) certificates)
       :delta (reduce max 0 (map #(get-in % [:certificate :delta] 0) certificates))})))

(defn- certify-soft-receipts
  "Pass one of QBeliefSoft. Keep the kernel logs and raise the run tolerance
  to cover each least log budget at delta/12. The checker independently
  verifies the final tolerance and the weighted likelihood in pass two."
  [record options]
  (let [options (assoc options :delta-max (:n options))]
    (reduce-kv
     (fn [run t {:keys [kind K xi]}]
       (if (not= :soft kind)
         run
         (let [rows (mapv #(certify-soft-row % xi options) K)
               failure (some :reason rows)]
           (if failure
             (reduced {:status :refused :reason :soft-log-certification-failed
                       :t t :detail failure})
             (let [delta (max (:delta run) (* 12 (reduce max 0 (map :delta rows))))
                   logs (mapv :logs rows)]
               (if (> delta 1)
                 (reduced {:status :refused :reason :soft-delta-exceeds-one
                           :t t :delta delta})
                 (-> run
                     (assoc :delta delta)
                     (assoc-in [:rcv t :logK] logs)
                     (assoc-in [:step t :logK] logs))))))))
     record (:rcv record))))

(defn- assemble-run-fields [state]
  (let [model (:model state)
        horizon (:horizon model)
        observations (:observations state)
        raw-steps (get-in state [:record :step])
        options (merge {:n 256 :fuel 8} (:record-options state))
        assembled (mapv (fn [t]
                          (rollout/assemble-step (:fuel options) model (get raw-steps t)
                                                 (subvec observations 0 (inc t)) options))
                        (range (min (inc horizon) (count observations))))
        refusal (first (filterv (fn [value]
                                  (or (= :refused (:status value))
                                      (= :indeterminate (:status value)))) assembled))]
    (if (some? refusal)
      refusal
      (let [stop (if (some? (:stop state))
                   (:stop state)
                   (if (> (count observations) horizon) horizon nil))]
        (if (nil? stop)
          {:status :refused :reason :run-incomplete :required-through horizon}
          (let [tightened (mapv tighten-step-certificates
                                (subvec assembled 0 (inc stop)))
                delta-l (reduce max 0
                                (mapcat (fn [step]
                                          (mapv :delta
                                                (get-in step [:rollout :certificates])))
                                        tightened))
                shared (mapv (fn [step]
                               (recompute-parts
                                (shared-rollout model step delta-l))) tightened)
                stopped (-> (get shared stop) (assoc :action nil) (assoc :handedDown nil))
                steps (assoc shared stop stopped)
                statistic (if (nil? (:stop-test state)) :estimate-uncertainty
                              (get-in state [:stop-test :statistic]))
                bound (if (nil? (:stop-test state)) -1 (get-in state [:stop-test :bound]))
                values (stopping-values statistic steps)
                smoothed (smoothed-run steps stop)
                parts-by-step (mapv (fn [step]
                                      (assoc (:delta-parts step) :rollout (:delta-rollout step)))
                                    steps)
                delta (reduce (fn [largest parts] (reduce max largest (vals parts)))
                              0 parts-by-step)
                missing (learning-missing)
                counts (:counts-source state)
                rates (:rates-source state)
                absent (model-counts-missing)
                whole-counts (if (some? counts)
                               {:aBefore (:a counts) :cBefore (:c counts)
                                :aAfter missing :cAfter missing}
                               absent)
                base-record {:stop stop
                        ;; One copy of each step's logs: QTrialRecord.logs is the
                        ;; top-level field, so steps do not also carry :rollout.
                        ;; delta-l and n are checkRun arguments, held once at the
                        ;; top level; the logs do not repeat them.
                        :step (truncate (mapv (fn [step] (dissoc step :rollout)) steps)
                                        stop horizon)
                        :rcv (truncate observations stop horizon)
                        :logs (truncate (mapv (fn [step] (dissoc (:rollout step) :n :delta-l))
                                                    steps)
                                              stop horizon)
                        :smoothed (truncate smoothed stop horizon)
                        :testValue (truncate values stop horizon)
                        :testBound bound :testStatistic statistic
                        ;; QTrialRecord.dHanded: the first-state prior begin was handed.
                        :dHanded (get-in state [:record :dHanded])
                        :delta delta :delta-beta (:delta-beta state)
                        :delta-l delta-l :n (:n options)
                        :refinement-steps (:fuel options)
                        :delta-parts-by-step parts-by-step
                        :etaA (if (some? rates) (:eta-a rates) absent)
                        :etaC (if (some? rates) (:eta-c rates) absent)
                        :etaE (if (some? rates) (:eta-e rates) absent)
                        :omegaA (if (some? rates) (:omega-a rates) absent)
                        :omegaC (if (some? rates) (:omega-c rates) absent)
                        :omegaD (if (some? rates) (:omega-d rates) absent)
                        :omegaE (if (some? rates) (:omega-e rates) absent)
                        :wholeCounts whole-counts
                        :dBefore (if (some? counts) (:d counts) absent)
                        :dAfter (if (some? counts) missing absent)
                        :eBefore (if (some? counts) (:e counts) absent)
                        :eAfter (if (some? counts) missing absent)}
                base-record (if (= :learned (:carry/precision model))
                              (assoc base-record :carry/precision :learned)
                              base-record)
                base-record (certify-soft-receipts base-record options)]
            (cond
              (map? smoothed) smoothed
              (some map? values) (first (filter map? values))
              (= :refused (:status base-record)) base-record
              (nil? counts) base-record
              :else (let [after (learned-counts base-record)]
                      (-> base-record
                          (assoc-in [:wholeCounts :aAfter] (:aAfter after))
                          (assoc-in [:wholeCounts :cAfter] (:cAfter after))
                          (assoc :dAfter (:dAfter after))
                          (assoc :eAfter (:eAfter after)))))))))))

(defn ^{:spec/lean "DarkTower.AIF.QTrialRecord.QRunValid"} assemble-run
  "Assemble QTrialRecord's run fields from real engine steps. N is stated,
  delta-l and delta are derived. For a count-sourced model, after-counts are
  the exact QLearn formulas over every index 0..H; absent stored values and a
  Received.nothing both supply the zero outcome vector. With no stop test,
  testBound is -1: estimate uncertainty is nonnegative, so this fixed disabled
  bound truthfully claims no early crossing and is not fitted to the run."
  [state]
  {:pre [(map? state)] :post [(map? %)]}
  (log-reuse/with-certificate-cache #(assemble-run-fields state)))

(defn kind-bundle
  "Settle using the saved smoothing and the actual masks, including nil suffixes.
  For one kind, the soft outcome vector is the ordinary producer's count vector."
  [record prior tables]
  {:pre []}
  (let [options (:options prior)]
    (if (not (and (map? record) (map? prior) (map? (:initial prior)) (map? (:settings prior))
                  (map? options) (vector? tables) (vector? (:smoothed record))))
      {:status :refused :reason :QKinds/trace-shape}
      (let [result (lp/settle (:initial prior) (:smoothed record) tables (:settings prior) options)]
        (if (not= :ok (:status result))
          result
          {:mode :learned :options options :initial (:initial prior) :tables tables
           :counts (:wholeCounts record) :precision (:precision result)
           :certificates {:flatten (mapv (fn [table] (when table (:flatten prior))) tables)
                          :precision (:certificate result)}})))))

(defn- max-row-residual [actual expected]
  (reduce (fn [largest row-index]
            (reduce (fn [inner col-index]
                      (max inner (abs (- (get-in actual [row-index col-index])
                                         (get-in expected [row-index col-index])))))
                    largest (range (count (get expected row-index)))))
          0 (range (count expected))))

(defn- run-dimensions [record intended]
  {:pre [(map? record) (or (nil? intended) (map? intended))]}
  (let [step (or intended (get (get record :step) 0))
        state-law (get step :D)
        outcomes (get (get step :A) 0)
        moves (get step :B)
        policies (get step :policy)
        policy (get policies 0)
        horizon (if intended (get intended :horizon) (when (vector? policy) (count policy)))
        path (cond
               (not (map? step)) [:step]
               (not (vector? state-law)) [:D]
               (not (vector? outcomes)) [:A 0]
               (not (vector? moves)) [:B]
               (not (vector? policies)) [:policy]
               (and (nil? intended) (not (vector? policy))) [:policy 0]
               (not (and (integer? horizon) (>= horizon 0))) [:horizon]
               :else nil)]
    (if path
      (let [field (first path)
            expected (case field :step :map :horizon :nonnegative-integer :vector)]
        {:part :malformed-record :reason :count-dimensions
         :field field :path path :t 0 :expected expected})
      {:states (count state-law) :outcomes (count outcomes)
       :moves (count moves) :policies (count policies) :horizon horizon})))

(defn- count-size-error [record after?]
  {:pre [(map? record) (map? (:wholeCounts record)) (boolean? after?)]}
  (let [dims (run-dimensions record nil)]
    (if (contains? dims :horizon)
      (let [s (:states dims) o (:outcomes dims) p (:policies dims)
            whole (if after? [[:aAfter [s o]] [:cAfter [o]]]
                      [[:aBefore [s o]] [:cBefore [o]]])
            separate (if after? [[:dAfter [s]] [:eAfter [p]]]
                         [[:dBefore [s]] [:eBefore [p]]])]
        (or (rollout/sized-fields-error (:wholeCounts record) whole)
            (rollout/sized-fields-error record separate)))
      dims)))

(defn ^{:spec/lean "DarkTower.AIF.QTrialRecord.QCounts"} check-counts
  "Check QCounts at zero on every stored step. D is skipped exactly when dHanded
  is present, matching Lean. Direct-model records refuse rather than inventing
  concentration counts."
  [record]
  {:pre [(map? record)] :post [(map? %)]}
  (let [whole (:wholeCounts record)
        shape (when (map? whole) (count-size-error record false))]
    (cond
      (= :model-not-from-counts (:reason whole))
      {:status :refused :reason :model-not-from-counts}
      (not (map? whole))
      {:status :ok :QCounts :invalid :errors [{:part :whole_present}]
       :delta (:delta record)}
      shape {:status :ok :QCounts :invalid :errors [shape] :delta 0}
      :else
      (let [delta 0
            a (:aBefore whole) c (:cBefore whole)
            d (:dBefore record) e (:eBefore record)
            a-model (mapv (fn [row]
                            (let [total (reduce + 0 row)]
                              (mapv (fn [x] (/ x total)) row))) a)
            c-total (reduce + 0 c)
            c-model (mapv (fn [x] (/ x c-total)) c)
            d-total (reduce + 0 d)
            d-model (mapv (fn [x] (/ x d-total)) d)
            steps (filterv some? (:step record))
            errors
            (vec
             (concat
              (when (some nil? a) [{:part :malformed-record :field :aBefore}])
              (if (every? (fn [row] (every? pos? row)) a) [] [{:part :a_pos}])
              (if (every? pos? c) [] [{:part :c_pos}])
              (if (every? pos? d) [] [{:part :d_pos}])
              (if (every? (fn [x] (>= x 0)) e) [] [{:part :e_nonneg}])
              (mapcat
               (fn [step]
                 (cond-> []
                   (> (max-row-residual (:A step) a-model) delta)
                   (conj {:part :model_A :step (:step step)})
                   (some (fn [row] (> (max-row-residual [row] [c-model]) delta))
                         (:C step))
                   (conj {:part :model_C :step (:step step)})
                   (and (nil? (:dHanded record))
                        (> (reduce max 0 (mapv (fn [x y] (abs (- x y)))
                                              (:D step) d-model)) delta))
                   (conj {:part :model_D :step (:step step)})
                   (not= (mapv :value (:E step)) e)
                   (conj {:part :model_E :step (:step step)})))
               steps)))]
        {:status :ok :QCounts (if (empty? errors) :valid :invalid)
         :errors errors :delta delta
         :residuals {:model_A (reduce max 0
                                      (mapv (fn [step]
                                              (max-row-residual (:A step) a-model)) steps))
                     :model_C (reduce max 0
                                      (mapcat (fn [step]
                                                (mapv (fn [row]
                                                        (max-row-residual [row] [c-model]))
                                                      (:C step))) steps))
                     :model_D (if (nil? (:dHanded record))
                                (reduce max 0
                                        (mapcat (fn [step]
                                                  (mapv (fn [x y] (abs (- x y)))
                                                        (:D step) d-model)) steps)) 0)}}))))

(defn- vector-residual [actual expected]
  (reduce max 0 (mapv (fn [left right] (abs (- left right))) actual expected)))

(defn- check-learn* [record check-before?]
  {:pre [(map? record) (boolean? check-before?)]}
  (let [whole (:wholeCounts record)
        shape (when (map? whole)
                (or (when check-before? (count-size-error record false))
                    (count-size-error record true)))]
    (cond
      (= :model-not-from-counts (:reason whole))
      {:status :refused :reason :model-not-from-counts}
      (not (map? whole))
      {:status :ok :QLearn :invalid :errors [{:part :whole_present}]
       :delta (:delta record)}
      shape {:status :ok :QLearn :invalid :errors [shape] :delta 0}
      :else
      (let [expected (learned-counts record)
            delta 0
            residuals
            {:a_after (max-row-residual (:aAfter whole) (:aAfter expected))
             :c_after (vector-residual (:cAfter whole) (:cAfter expected))
             :d_after (vector-residual (:dAfter record) (:dAfter expected))
             :e_after (vector-residual (:eAfter record) (:eAfter expected))}
            eta-values [(:etaA record) (:etaC record) (:etaE record)]
            omega-values [(:omegaA record) (:omegaC record)
                          (:omegaD record) (:omegaE record)]
            errors (cond-> []
                     (not (every? (fn [value] (>= value 0)) eta-values))
                     (conj {:part :eta_nonneg})
                     (not (every? (fn [value] (and (pos? value) (<= value 1)))
                                  omega-values))
                     (conj {:part :omega_rate})
                     (> (:a_after residuals) delta) (conj {:part :a_after})
                     (> (:c_after residuals) delta) (conj {:part :c_after})
                     (> (:d_after residuals) delta) (conj {:part :d_after})
                     (> (:e_after residuals) delta) (conj {:part :e_after}))]
        {:status :ok :QLearn (if (empty? errors) :valid :invalid)
         :errors errors :delta delta :residuals residuals}))))

(defn ^{:spec/lean "DarkTower.AIF.QTrialRecord.QLearn"} check-learn
  "Check every QLearn conjunct at zero. qvecAt and
  qsmoothedAt are evaluated at every Fin (H+1) index and are zero when the
  corresponding stored option is nil; Received.nothing also has the zero
  outcome vector."
  [record]
  {:pre [(map? record)] :post [(map? %)]}
  (check-learn* record true))

(defn ^{:spec/lean "DarkTower.AIF.QTrialRecord.QCountsValid"} check-counts-valid
  "Check 0<=delta and the QCounts and QLearn residuals at zero."
  [record]
  {:pre [(map? record)] :post [(map? %)]}
  (let [counts (check-counts record)]
    (if (= :refused (:status counts))
      counts
      (let [size-error (first (:errors counts))
            learn (if (contains? size-error :expected)
                    {:QLearn :invalid}
                    (check-learn* record false))
            errors (vec (concat
                         (if (or (= :count-dimensions (get size-error :reason))
                                 (>= (:delta record) 0))
                           []
                           [{:part :delta_nonneg}])
                         (:errors counts) (:errors learn)))]
        {:status :ok
         :QCountsValid (if (empty? errors) :valid :invalid)
         :QCounts (:QCounts counts) :QLearn (:QLearn learn)
         :errors errors :delta (:delta record)
         :residuals {:QCounts (:residuals counts) :QLearn (:residuals learn)}}))))

(defn- same-model? [left right]
  (and (= (:A left) (:A right)) (= (:B left) (:B right))
       (= (:D left) (:D right)) (= (:W left) (:W right))
       (= (:C left) (:C right)) (= (mapv :value (:E left)) (mapv :value (:E right)))
       (= (:beta0 left) (:beta0 right)) (= (:policy left) (:policy right))))

(defn- chain-step-errors [left right delta t matrices]
  {:pre [(map? left) (map? right) (exact-rational? delta) (integer? t) (>= t 0)
         (map? matrices)]}
  (let [error (rollout/chain-move-error left t)]
    (if error
      [error]
      (reduce
       (fn [result p]
         (let [b (get (:belief left) p)
               prior (get (:priorUnder right) p)
               f-errors (if (= (get-in right [:FBefore p]) (get-in left [:F p :value]))
                          [] [{:part :chain_F :t t :policy p}])]
           (cond
             (nil? b)
             (into result (concat f-errors
                                  (if (nil? prior) [] [{:part :chain_none :t t :policy p}])))
             (nil? prior)
             (into result (concat f-errors [{:part :chain_some :t t :policy p}]))
             :else
             (let [action-index (get-in left [:policy p t])
                   pushed (rollout/prepared-push (get-in left [:B action-index]) b
                                                 (get (:B matrices) action-index))
                   state-errors
                   (reduce (fn [errors state]
                             (cond-> errors
                               (> (abs (- (get prior state) (get pushed state))) delta)
                               (conj {:part :chain_some :t t :policy p :state state})
                               (not= (= 0 (get prior state)) (= 0 (get pushed state)))
                               (conj {:part :chain_zero_iff :t t :policy p :state state})))
                           [] (range (count pushed)))]
               (into result (concat f-errors state-errors))))))
       [] (range (count (:policy left)))))))

(defn- soft-matrix? [matrix states width]
  (and (vector? matrix) (= states (count matrix))
       (every? #(and (vector? %) (= width (count %)) (every? exact-rational? %))
               matrix)))

(defn- weighted-log [xi logs i total]
  {:pre [(vector? xi) (vector? logs) (= (count xi) (count logs))
         (integer? i) (<= 0 i (count xi)) (exact-rational? total)]
   :decreases (-' (count xi) i)}
  (if (= i (count xi))
    total
    (recur xi logs (inc' i) (+' total (*' (get xi i) (get logs i))))))

(defn- soft-state-error [n tolerance xi active kernel logs likelihood]
  ;; QSoftLik is a disjunction per state. In the zero branch no logarithm
  ;; is read, even for the other weighted coordinates of the same state.
  (if (some #(zero? (kernel %)) active)
    (when-not (zero? likelihood) {:part :soft-weighted-zero})
    (if-let [omega (first (remove #(and (pos? (kernel %))
                                        (:valid (logcert/log-cert? n tolerance (logs %) (kernel %))))
                                 active))]
      {:part :soft-kernel-log :omega omega}
      (let [weighted (weighted-log xi logs 0 0)]
        (when-not (:valid (logcert/log-cert? n tolerance weighted likelihood))
          {:part :soft-likelihood-log})))))

(defn- soft-likelihood-error
  "RationalCheckSoft.lean:335–341,421–424. QBeliefSoft uses the record's
  depth and exactly delta/12 for both LogCert checks. Stored search budgets
  are diagnostics only. QBeliefRcv ignores the outcome vector :l."
  [{:keys [K xi logK likelihood] :as received} delta n]
  {:pre [(map? received) (exact-rational? delta) (integer? n)]}
  (let [missing (filterv #(nil? (get received %)) [:K :xi :logK])
        states (count likelihood)]
    (cond
      (seq missing) {:part :soft-receipt-incomplete :missing missing}
      (not (<= 0 delta 1)) {:part :soft-delta-range}
      (not (and (int? n) (>= n 0))) {:part :soft-depth}
      (not (and (vector? xi) (every? exact-rational? xi))) {:part :soft-xi-shape}
      (some neg? xi) {:part :soft-xi-negative}
      (> (reduce +' 0 xi) 2) {:part :soft-xi-total}
      (not (soft-matrix? K states (count xi))) {:part :soft-kernel-shape}
      (not (soft-matrix? logK states (count xi))) {:part :soft-logK-shape}
      :else
      (let [active (keep-indexed (fn [omega weight] (when (pos? weight) omega)) xi)
            tolerance (/ delta 12)]
        (some (fn [s]
                (when-let [error (soft-state-error n tolerance xi active (K s)
                                                   (logK s) (likelihood s))]
                  (assoc error :state s)))
              (range states))))))

(defn- point-weights? [xi i seen]
  {:pre [(vector? xi) (integer? i) (<= 0 i (count xi)) (boolean? seen)]
   :decreases (-' (count xi) i)}
  (if (= i (count xi))
    seen
    (let [weight (get xi i)]
      (cond
        (= 0 weight) (recur xi (inc' i) seen)
        (and (= 1 weight) (not seen)) (recur xi (inc' i) true)
        :else false))))

(defn- kernel-logs [receipt options s rows delta]
  {:pre [(map? receipt) (vector? (:K receipt)) (vector? (:xi receipt))
         (map? options) (integer? s) (<= 0 s (count (:K receipt)))
         (vector? rows) (exact-rational? delta) (>= delta 0)]
   :decreases (-' (count (:K receipt)) s)}
  (if (= s (count (:K receipt)))
    {:logs rows :delta delta}
    (let [row (certify-soft-row (get (:K receipt) s) (:xi receipt) options)]
      (if (:reason row)
        {:status :refused :reason :soft-log-certification-failed :detail (:reason row) :state-index s}
        (recur receipt options (inc' s) (conj rows (:logs row))
               (max delta (*' 12 (:delta row))))))))

(defn ^:no-doc soft-admission-error
  "Check a shape-validated receipt before use. The kernel alone fixes a
  lower bound on the final run delta. A later step can only raise it.
  Point messages already passed the exact column check in model/soft-error."
  [receipt settings]
  {:pre [(map? receipt) (vector? (:K receipt)) (vector? (:xi receipt))
         (vector? (:likelihood receipt)) (or (nil? settings) (map? settings))]}
  (when-not (point-weights? (:xi receipt) 0 false)
    (let [n (get settings :n 256)
          fuel (get settings :fuel 8)
          certified (kernel-logs receipt {:n n :fuel fuel :delta-max n} 0 [] 0)
          delta (:delta certified)]
      (cond
        (:reason certified) certified
        (> delta 1) {:status :refused :reason :soft-delta-exceeds-one :delta delta}
        :else
        (let [error (soft-likelihood-error (assoc receipt :logK (:logs certified)) delta n)]
          (when error
            {:status :refused :reason (:part error) :detail error :n n :bound (/ delta 12)}))))))

(defn soft-record-errors
  "Bind the step's likelihood to the received message before any
  arithmetic. A soft step cannot be replayed as a hard observation."
  [record]
  (vec
   (keep-indexed
    (fn [t step]
      (let [received (get-in record [:rcv t])]
        (when (or (= :soft (:kind received)) (= :soft (:received-kind step))
                  (contains? step :likelihood))
          (cond
            (not (and (= :soft (:kind received)) (= :soft (:received-kind step))))
            {:part :soft-kind :t t}
            (model/soft-likelihood-error (:likelihood received) (count (:D step)))
            {:part :invalid-soft-likelihood :t t}
            (not= (:likelihood received) (:likelihood step))
            {:part :soft-likelihood-mismatch :t t}))))
    (:step record))))

(defn- step-model [step]
  {:pre [(map? step) (vector? (:D step)) (vector? (:A step))
         (vector? (:B step)) (sequential? (:policy step))]}
  {:states (vec (range (count (:D step))))
   :observations (vec (range (count (first (:A step)))))
   :actions (vec (range (count (:B step))))
   :A (:A step) :B (:B step) :C (:C step) :D (:D step)
   :horizon (count (first (:policy step))) :novelty (:W step)})

(defn- add-request [requests t path value stored kind]
  {:pre [(vector? requests) (integer? t) (vector? path) (keyword? kind)]}
  (if (or (= :rollout kind) (and (exact-rational? value) (pos? value)))
    (conj requests {:t t :path path :value value :stored stored :kind kind})
    requests))

(defn- rollout-requests [entries logs t i requests]
  {:pre [(vector? entries) (map? logs) (integer? t) (integer? i)
         (<= 0 i (count entries)) (vector? requests)]
   :decreases (-' (count entries) i)}
  (if (= i (count entries))
    requests
    (let [entry (get entries i)
          path (:path entry)]
      (recur entries logs t (inc' i)
             (add-request requests t path (:value entry)
                          (rollout/stored-log logs path) :rollout)))))

(defn- policy-requests [step t p requests evidence-row]
  {:pre [(map? step) (sequential? (:policy step)) (integer? t) (integer? p)
         (<= 0 p (count (:policy step))) (vector? requests) (vector? evidence-row)]
   :decreases (-' (count (:policy step)) p)}
  (if (= p (count (:policy step)))
    {:requests requests :evidence evidence-row}
    (let [habit (get-in step [:E p :value])
          live? (and (pos? habit) (some? (get-in step [:F p :value])))
          evidence (if (= :nothing (:received-kind step)) 0 (rollout/qev step p))]
      (recur step t (inc' p)
             (-> requests
                 (add-request t [:logEvidence p] evidence (get (:logEvidence step) p) :policy)
                 (add-request t [:logE p] habit (get (:logE step) p) :policy)
                 (add-request t [:logPrior p] (when live? (get (:policyPrior step) p))
                              (get (:logPrior step) p) :policy)
                 (add-request t [:logPosterior p] (when live? (get (:posterior step) p))
                              (get (:logPosterior step) p) :policy))
             (conj evidence-row evidence)))))

(defn- kernel-requests [receipt t i requests]
  {:pre [(map? receipt) (vector? (:K receipt)) (vector? (:xi receipt))
         (integer? t) (integer? i) (<= 0 i (*' (count (:K receipt)) (count (:xi receipt))))
         (vector? requests)]
   :decreases (-' (*' (count (:K receipt)) (count (:xi receipt))) i)}
  (let [width (count (:xi receipt))]
    (if (= i (*' (count (:K receipt)) width))
      requests
      (let [s (quot i width)
            o (rem i width)
            value (get-in receipt [:K s o])]
        (recur receipt t (inc' i)
               (if (pos? (get (:xi receipt) o))
                 (add-request requests t [:logK s o] value (get-in receipt [:logK s o]) :kernel)
                 requests))))))

(defn- request-value [request]
  {:pre [(map? request)]}
  (if (exact-rational? (:value request)) (:value request) 0))

(defn- prepare-run [record t steps requests]
  {:pre [(map? record) (integer? t) (<= 0 t (inc' (:stop record)))
         (vector? steps) (vector? requests)]
   :decreases (-' (inc' (:stop record)) t)}
  (if (> t (:stop record))
    {:steps steps :requests (vec (sort-by request-value requests))}
    (let [step (get (:step record) t)
          logs (get (:logs record) t)
          receipt (get (:rcv record) t)
          model (step-model step)
          matrices (rollout/prepare-matrices model step true)
          rollouts (rollout/record-rollouts model step matrices)
          paths (vec (rollout/required-logs model step rollouts))
          policy (policy-requests step t 0 (rollout-requests paths logs t 0 requests) [])
          required (:requests policy)]
      (recur record (inc' t) (conj steps {:model model :matrices matrices :rollouts rollouts
                                           :evidence (:evidence policy)})
             (if (= :soft (:kind receipt))
               (kernel-requests receipt t 0 required)
               required)))))

(defn- log-fault [request n bound]
  {:pre [(map? request) (integer? n) (pos? n) (exact-rational? bound) (>= bound 0)]}
  (let [stored (:stored request)
        value (:value request)]
    (when (or (not (exact-rational? stored))
              (not (:valid (logcert/log-cert? n bound stored value))))
      {:part :LogCert :path (:path request) :t (:t request)
       :n n :value value :stored stored :bound bound})))

(defn- log-allowances [requests n fuel]
  {:pre [(vector? requests) (integer? n) (pos? n) (integer? fuel) (>= fuel 0)]}
  (let [values (mapv (fn [request]
                       (let [value (:value request)]
                         (if (exact-rational? value) value 0)))
                     requests)]
    (into {} (mapv (fn [value] [value (log-allowance n fuel value)])
                   (real/positive-inputs values)))))

(defn- check-requests [requests n allowances i result]
  {:pre [(vector? requests) (integer? n) (pos? n) (map? allowances)
         (integer? i) (<= 0 i (count requests)) (map? result)]
   :decreases (-' (count requests) i)}
  (if (= i (count requests))
    result
    (let [request (get requests i)
          value (:value request)
          current (if (and (exact-rational? value) (pos? value))
                    (get allowances value)
                    {:reason :invalid-value})
          kind (:kind request)]
      (if (:reason current)
        (recur requests n allowances (inc' i)
               (assoc result :errors
                      (conj (:errors result) {:part :LogCert :reason (:reason current)
                                              :path (:path request) :t (:t request)
                                              :n n :value value})))
        (let [bound (if (= :kernel kind) (:raw current) (:tight current))
              fault (when (not= kind :kernel) (log-fault request n bound))
              next-result (assoc result kind (max (get result kind) bound))]
          (recur requests n allowances (inc' i)
                 (if fault
                   (assoc next-result :errors (conj (:errors result) fault))
                   next-result)))))))

(defn- measure-logs [record prepared]
  {:pre [(map? record) (map? prepared) (vector? (:requests prepared))]}
  (let [requests (:requests prepared)
        n (:n record)
        allowances (log-allowances requests n (:refinement-steps record))]
    (check-requests requests n allowances 0 {:rollout 0 :policy 0 :kernel 0 :errors []})))

(defn- measure-policies [policies p result]
  {:pre [(vector? policies) (integer? p) (<= 0 p (count policies)) (map? result)]
   :decreases (-' (count policies) p)}
  (if (= p (count policies))
    result
    (let [policy (get policies p)
          req (:requirements policy)]
      (recur policies (inc' p)
             {:risk (max (:risk result) (:risk-gap policy))
              :ambiguity (max (:ambiguity result) (:ambiguity-gap policy))
              :novelty (max (:novelty result) (:novelty req))
              :rollout (max (:rollout result) (:risk req) (:ambiguity req) (:novelty req))}))))

(defn- measure-step [step logs prepared fuel previous]
  {:pre [(map? step) (map? logs) (map? prepared) (int? fuel) (>= fuel 0)
         (vector? previous)]}
  (let [policies (rollout/measure-rollout (:model prepared) step logs (:rollouts prepared))
        gaps (measure-policies policies 0 {:risk 0 :ambiguity 0 :novelty 0 :rollout 0})
        boxes (enclosures/check-step step prepared fuel policies previous)
        odds (max (:posterior-odds boxes) (:prior-odds boxes))
        f (:free-energy boxes)
        ;; QPosterior still includes the residual in delta. The independent
        ;; certOk check bounds the root bracket at delta-beta instead.
        precision (rollout/precision-residual step)]
    {:risk (:risk gaps) :ambiguity (:ambiguity gaps) :free-energy f
     :odds odds :precision precision :novelty (:novelty gaps)
     :prior-odds (:prior-odds boxes) :posterior-odds (:posterior-odds boxes)
     :fs (:fs boxes) :ratios (:ratios boxes) :errors (:errors boxes)
     :evidence (:evidence prepared)
     :matrices (:matrices prepared)
     :delta (max (:rollout gaps) f odds precision)}))

(defn- step-faults [errors t i result]
  {:pre [(vector? errors) (integer? t) (integer? i) (<= 0 i (count errors))
         (vector? result)]
   :decreases (-' (count errors) i)}
  (if (= i (count errors))
    result
    (recur errors t (inc' i) (conj result (assoc (get errors i) :t t)))))

(defn- measure-run [record prepared delta-l t result]
  {:pre [(map? record) (vector? prepared) (exact-rational? delta-l) (>= delta-l 0)
         (integer? t) (<= 0 t (count prepared)) (map? result)]
   :decreases (-' (count prepared) t)}
  (if (= t (count prepared))
    result
    (let [step (get (:step record) t)
          logs (-> (get (:logs record) t) (assoc :delta-l delta-l) (assoc :n (:n record)))
          values (measure-step step logs (get prepared t) (:refinement-steps record)
                               (get result :fs []))
          errors (step-faults (:errors values) t 0 (:errors result))]
      (recur record prepared delta-l (inc' t)
             {:delta (max (:delta result) (:delta values))
              :fs (:fs values)
              :steps (conj (:steps result) (dissoc values :fs :errors))
              :errors (if (pos? (:novelty values))
                        (conj errors {:part :novelty :t t :measured (:novelty values) :bound 0})
                        errors)}))))

(defn- mismatch [errors field recorded measured]
  {:pre [(vector? errors) (keyword? field) (exact-rational? recorded) (exact-rational? measured)]}
  (if (= recorded measured)
    errors
    (conj errors {:part field :recorded recorded :measured measured})))

(defn- invalid-log-input? [error]
  {:pre [(map? error)]}
  (= :invalid-value (:reason error)))

(defn- independent-check [record]
  {:pre [(map? record) (integer? (:stop record)) (>= (:stop record) 0)]}
  (let [prepared (prepare-run record 0 [] [])
        logs (measure-logs record prepared)
        delta-l (:rollout logs)]
    (if (or (nil? delta-l) (some invalid-log-input? (:errors logs)))
      {:errors (:errors logs)}
      (let [errors (mismatch (:errors logs) :delta-l (:delta-l record) delta-l)
            initial {:delta (max (:policy logs) (*' 12 (:kernel logs)))
                     :steps [] :errors errors}
            measured (measure-run record (:steps prepared) delta-l 0 initial)
            delta (:delta measured)]
        {:delta delta :delta-l delta-l :steps (:steps measured)
         :errors (mismatch (:errors measured) :delta (:delta record) delta)}))))


(defn- estimate-error? [error]
  {:pre [(map? error)]}
  (= :estimate (:part error)))

(defn- mass-error? [error]
  {:pre [(map? error)]}
  (= :action-masses (:part error)))

(defn- stop-handoff-error? [error]
  {:pre [(map? error)]}
  (and (not= :handed_down (:part error)) (not= :handed_down_iff (:part error))))

(defn- step-errors [record measured matrices]
  {:pre [(map? record) (or (nil? measured) (map? measured)) (vector? matrices)]}
  (let [delta (:delta record)
        stop (:stop record)]
    (vec
     (mapcat
      (fn [t]
        (let [step (assoc (get-in record [:step t]) :rollout
                          (-> (get-in record [:logs t])
                              (assoc :delta-l (:delta-l record))
                              (assoc :n (:n record))))
              received (get-in record [:rcv t])
              measured-step (get (:steps measured) t)
              model-check (check-model step delta)
              common (concat (:errors model-check)
                             (when (nil? measured)
                               (:errors (rollout/check-rollout-with-matrices
                                         (step-model step) step (:beta step) delta (get matrices t))))
                             (:errors (rollout/check-posterior-measured step delta measured-step))
                             ;; QBeliefRcv (RationalCheckTrial.lean:186-190): the
                             ;; branch comes from the retained rcv, and .said o
                             ;; also requires r.obs = o.
                             (case (:kind received)
                               :said (concat
                                      (when (not= (:obs step) (:value received))
                                        [{:part :received_obs :t t}])
                                      (:errors (rollout/check-belief-measured step delta measured-step)))
                               ;; QBeliefSoft checks both the belief at delta and the
                               ;; receipt at delta/12, independently of first-state replay.
                               :soft (let [error (soft-likelihood-error received delta (:n record))]
                                       (cond-> (:errors (rollout/check-belief-measured step delta measured-step))
                                         error (conj (assoc error :t t))))
                               :nothing (:errors (rollout/check-belief-nothing step delta))
                               ;; a missing rcv is reported by :rcv_iff
                               nil []
                               [{:part :received_unsupported :t t
                                 :kind (:kind received)}])
                             (:errors (rollout/check-gsum step (:beta step) 0)))
              action-errors (:errors (rollout/check-action-valid step 0))
              handed-errors (:errors (rollout/check-handed-with-matrices step 0 (get matrices t)))]
          (if (= t stop)
            (concat common
                    ;; QAtStop's estimate conjunct (RationalCheckTrial.lean:232);
                    ;; QAction is not required at the stop, so only its :estimate
                    ;; part is taken.
                    (mapv (fn [_] {:part :atStop/estimate})
                          (filterv estimate-error? action-errors))
                    (filterv mass-error? action-errors)
                    ;; QAtStop omits the downwards handoff. The stored prediction
                    ;; still belongs to the current step, even at an early stop.
                    (filterv stop-handoff-error? handed-errors)
                    (when (some? (:action step)) [{:part :atStop/action}])
                    (when (some? (:handedDown step)) [{:part :atStop/handedDown}]))
            (concat common action-errors handed-errors))))
      (range (inc stop))))))

(defn- step-matrices [step]
  {:pre [(map? step)]}
  (rollout/prepare-matrices (step-model step) step true))

(defn- measured-matrices [measured-step]
  {:pre [(map? measured-step)]}
  (:matrices measured-step))

(defn- check-run-clauses
  [record measured]
  (let [stop (:stop record)
        delta (:delta record)
        horizon (dec (count (:step record)))
        storage-errors
        (reduce (fn [result t]
                  (let [expected (<= t stop)]
                    (cond-> result
                      (not= expected (some? (get-in record [:step t])))
                      (conj {:part :step_iff :t t})
                      (not= expected (some? (get-in record [:rcv t])))
                      (conj {:part :rcv_iff :t t})
                      (not= expected (some? (get-in record [:smoothed t])))
                      (conj {:part :smoothed_iff :t t})
                      (not= expected (some? (get-in record [:testValue t])))
                      (conj {:part :test_iff :t t}))))
                [] (range (inc horizon)))
        present-steps (subvec (:step record) 0 (inc stop))
        matrices (if measured
                   (mapv measured-matrices (:steps measured))
                   (mapv step-matrices present-steps))
        first-state? (= :first-state-uncertainty (:testStatistic record))
        soft? (some #(= :soft (:kind %)) (:rcv record))
        ;; Replay the record's own prefixes before collecting :same errors.
        ;; A failed mix is a refusal, never a numeric crossing.
        expected-values (stopping-values (:testStatistic record) present-steps)
        smoothed (smoothed-run present-steps stop)
        same-errors (if (every? (fn [step] (same-model? (first present-steps) step))
                                present-steps)
                      [] [{:part :same}])
        index-errors (reduce (fn [result t]
                               (if (= t (get-in record [:step t :step])) result
                                   (conj result {:part :index :t t})))
                             [] (range (inc stop)))
        chain-errors (reduce (fn [result t]
                               (into result
                                     (chain-step-errors (get present-steps t)
                                                        (get present-steps (inc t))
                                                        0 t (get matrices t))))
                             [] (range stop))
        smoothed-errors
        (reduce (fn [result t]
                  (let [smooth (get-in record [:smoothed t])
                        estimate (get-in record [:step t :stateEstimate])
                        stop-residual (if (= t stop)
                                        (reduce max 0 (mapv (fn [x y] (abs (- x y)))
                                                            smooth estimate)) 0)]
                    (cond-> result
                      (not (distribution-valid? smooth 0))
                      (conj {:part :smoothed_dist :t t})
                      (and (vector? smoothed)
                           (or (not= (count smooth) (count (get smoothed t)))
                               (pos? (vector-residual smooth (get smoothed t)))))
                      (conj {:part :smoothed_value :t t})
                      (pos? stop-residual)
                      (conj {:part :smoothed_stop :t t}))))
                [] (range (inc stop)))
        crossings (:testValue record)
        earlier-met? (some (fn [t]
                             (and (number? (get crossings t))
                                  (<= (get crossings t) (:testBound record))))
                           (range stop))
        statistic-errors
        (reduce (fn [result t]
                  (let [expected (get expected-values t)
                        stored (get crossings t)]
                    (cond
                      (map? expected) (conj result (assoc expected :part (:reason expected)))
                      (and (exact-rational? stored) (= expected stored)) result
                      :else (conj result {:part :test_value :t t}))))
                (if (map? smoothed) [(assoc smoothed :part (:reason smoothed))] [])
                (range (inc stop)))
        handed (:dHanded record)
        ;; QRunState's dHanded conjunct (RationalCheckTrial.lean:470-471).
        handed-errors (cond-> []
                        (and (some? handed) (not (distribution-valid? handed 0)))
                        (conj {:part :handed_dist})
                        (and (some? handed)
                             (not-every? (fn [step] (= handed (:D step))) present-steps))
                        (conj {:part :handed_D}))
        test-errors (cond-> []
                      (and (< stop horizon)
                           (number? (get crossings stop))
                           (> (get crossings stop) (:testBound record)))
                      (conj {:part :test_met})
                      earlier-met? (conj {:part :test_not_before}))
        errors (vec (concat (:errors measured) storage-errors index-errors same-errors
                            (step-errors record measured matrices) chain-errors
                            smoothed-errors handed-errors statistic-errors
                            test-errors))]
    (if (empty? errors)
      (cond-> {:run :valid :delta delta :delta-l (:delta-l record) :n (:n record)
               :reads-as (str (if first-state?
                                "RunValid at 3δ with FirstStop"
                                "TrialRecord.RunValid at 3δ (checkRun_sound)")
                              (when soft? ", soft receipts checked at δ/12"))
               :counts :unchecked}
        (or first-state? soft?)
        (assoc :soundness (if first-state?
                            "DarkTower.AIF.QTrialRecord.checkFirstRun_sound"
                            "DarkTower.AIF.QTrialRecord.checkRun_sound")))
      {:run :invalid :errors errors :delta delta :delta-l (:delta-l record)
       :n (:n record)})))

(defn- exact-row? [row]
  {:pre []}
  (and (vector? row) (every? exact-rational? row)))

(defn- policy-log-errors [step t policies fields i errors]
  ;; RationalCheck.lean:169,175,182,184. Each column has domain Fin nP.
  {:pre [(map? step) (integer? t) (integer? policies) (>= policies 0)
         (vector? fields) (integer? i) (<= 0 i (count fields)) (vector? errors)]
   :decreases (-' (count fields) i)}
  (if (= i (count fields))
    errors
    (let [field (get fields i)
          row (get step field)
          ;; A nothing receipt has no evidence to read, even if the column is omitted.
          omitted (and (= :logEvidence field) (= :nothing (:received-kind step))
                       (not (contains? step field)))]
      (recur step t policies fields (inc' i)
             (if (or omitted (and (vector? row) (= policies (count row))))
               errors
               (conj errors {:part :malformed-record :field field :t t
                             :expected policies :recorded (when (vector? row) (count row))}))))))

(defn- matrix-errors [steps measured? t errors]
  {:pre [(vector? steps) (boolean? measured?) (integer? t)
         (<= 0 t (count steps)) (vector? errors)]
   :decreases (-' (count steps) t)}
  (if (= t (count steps))
    errors
    (let [step (get steps t)
          a (:A step)
          w (:W step)
          policy-error (when (some? step) (rollout/policy-row-error (:policy step) t))]
      (recur steps measured? (inc' t)
             (cond
               (nil? step) errors
               (not (and (vector? a) (every? exact-row? a)))
               (conj errors {:part :malformed-record :field :A :t t})
               (not (and (vector? w) (every? exact-row? w)))
               (conj errors {:part :malformed-record :field :W :t t})
               policy-error (conj errors policy-error)
               (and measured? (not= t (:step step)))
               (conj errors {:part :malformed-record :field :step :t t :recorded (:step step)})
               measured?
               (policy-log-errors step t (count (:policy step))
                                  [:logE :logEvidence :logPrior :logPosterior] 0 errors)
               :else errors)))))

(defn- depth-diagnostic [record errors]
  ;; A certificate's depth can explain an already failed check. It cannot
  ;; set the checker's depth or turn an otherwise valid run into a refusal.
  {:pre [(map? record) (vector? errors)]}
  (let [recorded (get-in record [:logs 0 :certificates 0 :certificate :certificate :n])]
    (if (and (seq errors) (integer? recorded) (not= recorded (:n record)))
      (conj errors {:part :n :recorded (:n record) :certificate-depth recorded})
      errors)))

(defn- public-measurement [step]
  {:pre [(map? step)]}
  (dissoc step :evidence :matrices))

(defn- check-measured [record]
  {:pre [(map? record)]}
  (let [fuel (:refinement-steps record)
        n (:n record)]
    (cond
      (not (and (integer? fuel) (<= 0 fuel 9223372036854775679)))
      {:run :invalid :errors [{:part :refinement-steps :recorded fuel}]}
      (not (and (integer? n) (pos? n)))
      {:run :invalid :errors [{:part :n :recorded n}]}
      :else
      (let [precision (certificate/check-certificates (:step record) (:delta-beta record))
            measured (independent-check record)
            combined (assoc measured :errors (into (:errors precision) (:errors measured)))]
        (if (nil? (:delta measured))
          {:run :invalid :precision-check precision :errors (:errors combined)}
          (let [checked (check-run-clauses
                         (-> record (assoc :delta (:delta measured)) (assoc :delta-l (:delta-l measured)))
                         combined)
                detailed (-> checked
                             (assoc :precision-check precision)
                             (assoc :measurements (mapv public-measurement (:steps measured))))]
            (if (= :invalid (:run checked))
              (assoc detailed :errors (depth-diagnostic record (:errors checked)))
              detailed)))))))

(defn- step-size-error [step dims measured?]
  {:pre [(map? step) (map? dims) (boolean? measured?)]}
  (let [s (:states dims) o (:outcomes dims) u (:moves dims)
        p (:policies dims) h (:horizon dims)
        model-and-scores [[:policy [p h]] [:A [s o]] [:B [u s s]] [:D [s]] [:W [o s]]
                          [:C [(inc' h) o]] [:E [p]] [:FBefore [p]]
                          [:priorUnder [p s] 1] [:belief [p s] 1]
                          [:F [p]] [:risk [p]] [:ambiguity [p]] [:novelty [p]] [:G [p]]
                          [:posterior [p]] [:policyPrior [p]] [:stateEstimate [s]]]
        omitted (and (= :nothing (:received-kind step)) (not (contains? step :logEvidence)))
        legacy-logs (when-not measured?
                      [[:logE [p]] [:logEvidence [p] (when omitted 0)]
                       [:logPrior [p]] [:logPosterior [p]]])]
    (rollout/sized-fields-error step (into model-and-scores legacy-logs))))

(defn- run-step-size-error [record dims]
  {:pre [(map? record) (map? dims) (vector? (:step record))]}
  (let [steps (:step record)
        measured? (contains? record :refinement-steps)
        n (count steps)
        t 0]
    ^{:decreases (-' n t)}
    (loop [t t]
      (when (< t n)
        (let [step (get steps t)
              receipt (get (:rcv record) t)
              logs (get (:logs record) t)
              error (or (when (map? step)
                          (or (step-size-error step dims measured?)
                              (when (and (= :soft (:kind receipt)) (contains? receipt :K)
                                         (contains? receipt :xi) (contains? receipt :logK))
                                (rollout/sized-fields-error receipt [[:l [(:outcomes dims)]]]))
                              (when (= t (:stop record))
                                (rollout/sized-fields-error step [[:handedDown [(:outcomes dims)] 0]]))))
                        (when (map? logs)
                          (rollout/rollout-size-error logs (:states dims) (:outcomes dims)
                                                      (:policies dims) (inc' (:horizon dims)))))]
          (if error (assoc error :t t) (recur (inc' t))))))))

(defn- run-size-error [record intended]
  {:pre [(map? record) (or (nil? intended) (map? intended))]}
  (let [dims (run-dimensions record intended)]
    (when (contains? dims :horizon)
      (let [times (inc' (:horizon dims))
            states (:states dims)]
        (or (rollout/sized-fields-error record [[:step [times]] [:rcv [times]] [:logs [times]]
                                               [:smoothed [times states] 1] [:testValue [times]]
                                               [:dHanded [states] 0]])
            (run-step-size-error record dims))))))

(defn- check-run-valid*
  [record]
  {:pre [(map? record)] :post [(map? %)]}
  ;; QRunValid's 0 <= delta (RationalCheckTrial.lean:488) and QRolloutValid's
  ;; 0 <= delta-l (RationalCheckRollout.lean:232). Either failing makes the
  ;; conjunction false, so the other clauses are not evaluated.
  (let [measured? (contains? record :refinement-steps)
        matrix-errors (matrix-errors (:step record) measured? 0 [])
        shape (when (empty? matrix-errors) (run-size-error record nil))
        entry-errors (cond-> (if (contains? #{:step :rcv} (:field shape))
                               matrix-errors
                               (into matrix-errors (soft-record-errors record)))
                       (and (= :first-state-uncertainty (:testStatistic record))
                            (some nil? (take (inc (:stop record)) (:step record))))
                       (conj {:part :step_iff})
                       (neg? (:delta record)) (conj {:part :delta_nonneg})
                       (neg? (:delta-l record)) (conj {:part :delta_l_nonneg}))]
    (if (seq entry-errors)
      {:run :invalid :errors entry-errors :delta (:delta record)
       :delta-l (:delta-l record) :n (:n record)}
      (cond
        shape {:run :invalid :errors [shape] :delta (:delta record)
               :delta-l (:delta-l record) :n (:n record)}
        measured? (assoc (check-measured record) :allowance-check :checker-derived)
        :else (check-run-clauses record nil)))))

(defn- distribution-row? [row]
  (and (numeric-row? row) (every? #(>= % 0) row) (= 1 (reduce +' 0 row))))

(defn- log-fields [step logs]
  (let [future? (and (integer? (:step step)) (sequential? (:policy step))
                     (sequential? (first (:policy step)))
                     (< (:step step) (count (first (:policy step)))))
        log-row? #(and (numeric-row? %) (every? exact-rational? %))]
    (cond-> []
      ;; RationalCheckRollout.lean:66,68,71 QRollout.logA, logC, logPred
      (not (or (map? logs) (and (nil? logs) (not future?)))) (conj :logs)
      (and (some? (:logA logs)) (not (and (vector? (:logA logs)) (every? log-row? (:logA logs)))))
      (conj :logA)
      (and (some? (:logC logs)) (not (and (vector? (:logC logs)) (every? log-row? (:logC logs)))))
      (conj :logC)
      (and (some? (:logPred logs))
           (not (and (vector? (:logPred logs))
                     (every? #(and (vector? %) (every? (fn [row] (or (nil? row) (log-row? row))) %))
                             (:logPred logs))))) (conj :logPred))))

(defn- step-fields [step received]
  (let [states (when (vector? (:D step)) (count (:D step)))
        outcomes (when (and (vector? (:A step)) (vector? (first (:A step))))
                   (count (first (:A step))))
        actions (when (vector? (:B step)) (count (:B step)))
        policies (when (sequential? (:policy step)) (count (:policy step)))]
    (cond-> []
      ;; RationalCheck.lean:161–166 QStepRecord.step, A, B, D, W, C
      (not (integer? (:step step))) (conj :step)
      (not (numeric-row? (:D step))) (conj :D)
      (not (and (rows? outcomes (:A step)) (= states (count (:A step)))
                (every? distribution-row? (:A step)))) (conj :A)
      (not (and (vector? (:B step))
                (every? #(and (rows? states %) (= states (count %))
                              (every? distribution-row? %)) (:B step)))) (conj :B)
      (not (and (rows? states (:W step)) (= outcomes (count (:W step))))) (conj :W)
      (and (some? (:C step)) (not (rows? outcomes (:C step)))) (conj :C)
      ;; RationalCheck.lean:170–172,186 QStepRecord.beta0, policy, obs, beta
      (not (number? (:beta0 step))) (conj :beta0)
      (not (and (exact-rational? (:beta step)) (pos? (:beta step)))) (conj :beta)
      (not (and actions (vector? (:policy step))
                (every? #(and (vector? %) (every? (fn [a] (and (integer? a) (<= 0 a)
                                                                 (< a actions))) %))
                        (:policy step)))) (conj :policy)
      (and (= :said (:kind received))
           (not (and outcomes (integer? (:obs step)) (<= 0 (:obs step)) (< (:obs step) outcomes))))
      (conj :obs)
      ;; RationalCheck.lean:173,176 QStepRecord.priorUnder, belief
      (not (and (vector? (:priorUnder step)) (rows? states (filterv some? (:priorUnder step)))))
      (conj :priorUnder)
      (not (and (vector? (:belief step)) (rows? states (filterv some? (:belief step)))
                (every? distribution-row? (filterv some? (:belief step)))))
      (conj :belief)
      ;; RationalCheck.lean:187–190 QStepRecord.stateEstimate, action, handedDown, handedFirst
      (not (and (numeric-row? (:stateEstimate step)) (seq (:stateEstimate step))
                (or (nil? states) (<= (count (:stateEstimate step)) states))))
      (conj :stateEstimate)
      (and (some? (:action step))
           (not (and actions (integer? (:action step)) (<= 0 (:action step)) (< (:action step) actions))))
      (conj :action)
      (and (some? (:handedDown step)) (not (numeric-row? (:handedDown step)))) (conj :handedDown)
      (and (some? (:handedFirst step)) (not (numeric-row? (:handedFirst step)))) (conj :handedFirst)
      ;; RationalCheckTrial.lean:107–108 QRcv.soft.lik
      (and (= :soft (:kind received)) (not (numeric-row? (:likelihood step)))) (conj :likelihood)
      ;; RationalCheck.lean:169,181,183,185 QStepRecord.logE, G, posterior, policyPrior
      policies
      (into (for [k [:logE :G :posterior :policyPrior]
                  :let [v (get step k)]
                  :when (not (and (numeric-row? v) (<= policies (count v))
                                  (or (= k :G) (every? exact-rational? v))))]
              k))
      ;; RationalCheck.lean:174–175,182,184 QStepRecord optional logs and scores
      true
      (into (for [k [:FBefore :logEvidence :logPosterior :logPrior]
                  :let [v (get step k)]
                  :when (not (or (nil? v) (and (vector? v)
                                               (every? #(or (nil? %) (exact-rational? %)) v))))]
              k))
      ;; RationalCheck.lean:167,177–180 QStepRecord.E, F, risk, ambiguity, novelty
      policies
      (into (for [k [:E :F :risk :ambiguity :novelty]
                  :let [v (get step k)]
                  :when (not (and (vector? v) (<= policies (count v))
                                  (every? #(or (number? (:value %))
                                               (and (= k :F) (nil? (:value %)))) v)))]
              k)))))

(defn- run-fields [record]
  (let [steps (:step record)
        stop (:stop record)]
    (cond-> []
      (not (map? record)) (conj :record)
      ;; RationalCheckTrial.lean:487 QRunValid parameters δ, δl, n
      (not (exact-rational? (:delta record))) (conj :delta)
      (not (exact-rational? (:delta-l record))) (conj :delta-l)
      (not (and (int? (:n record)) (<= 0 (:n record)))) (conj :n)
      ;; RationalCheckTrial.lean:311–313 QTrialRecord.stop, step, rcv
      (not (and (integer? stop) (<= 0 stop))) (conj :stop)
      (not (and (vector? steps) (seq steps) (every? #(or (nil? %) (map? %)) steps)
                (or (not (integer? stop)) (< stop (count steps))))) (conj :step)
      (not (vector? (:rcv record))) (conj :rcv)
      ;; RationalCheckTrial.lean:315–316 QTrialRecord.logs, smoothed
      (not (vector? (:logs record))) (conj :logs)
      (not (and (vector? (:smoothed record))
                (every? #(or (nil? %) (numeric-row? %)) (:smoothed record)))) (conj :smoothed)
      ;; RationalCheckTrial.lean:324–325,332 QTrialRecord.testValue, testBound, dHanded
      (not (vector? (:testValue record))) (conj :testValue)
      (and (vector? steps) (> (count steps) 1) (not (number? (:testBound record)))) (conj :testBound)
      (and (some? (:dHanded record)) (not (numeric-row? (:dHanded record)))) (conj :dHanded)
      ;; The adapter chooses the replay statistic.
      (not (keyword? (:testStatistic record))) (conj :testStatistic)
      (and (vector? steps) (integer? stop) (<= 0 stop) (< stop (count steps)))
      (into (mapcat #(concat (step-fields (get steps %) (get-in record [:rcv %]))
                             (log-fields (get steps %) (get-in record [:logs %])))
                    (range (inc stop)))))))

(defn- run-failure [record e]
  {:pre [(or (instance? Exception e) (instance? AssertionError e))]}
  (let [parameters (checked-result #(select-keys record [:delta :delta-l :n]) (constantly {}))
        n (:n parameters)
        errors (fault-errors
                e #(cond
                     ;; LogCert casts nonunit exponents to int and increments its fuel.
                     ;; RationalCheckTrial.lean:487 QRunValid.n, logcert.clj:16–21,61–74.
                     (and (instance? ArithmeticException e) (int? n)
                          (or (and (> n Integer/MAX_VALUE) (= "integer overflow" (ex-message e)))
                              (and (= n Long/MAX_VALUE) (= "long overflow" (ex-message e))))) [:n]
                     (instance? ArithmeticException e) []
                     :else (run-fields record)))]
    (-> parameters (assoc :run :invalid) (assoc :errors errors))))

(defn- run-at-controls [record controls]
  {:pre [(map? record) (map? controls) (exact-rational? (:delta controls))
         (exact-rational? (:delta-l controls)) (int? (:n controls))]}
  ;; The measured record must pass on its own terms first. QRunValid at
  ;; another tolerance reads the supplied controls only in its clauses.
  (let [measured? (contains? record :refinement-steps)
        original (check-run-valid* (if measured? record (merge record controls)))]
    (cond
      (or (not measured?) (not= :valid (:run original))) original
      (= controls (select-keys record [:delta :delta-l :n])) original
      (neg? (:delta controls)) {:run :invalid :errors [{:part :delta_nonneg}]}
      (neg? (:delta-l controls)) {:run :invalid :errors [{:part :delta_l_nonneg}]}
      :else
      (let [checked (check-run-clauses (merge record controls) nil)]
        (-> checked
            (assoc :precision-check (:precision-check original))
            (assoc :measurements (:measurements original))
            (assoc :allowance-check (:allowance-check original)))))))

(defn- check-in-context [record controls]
  {:pre [(or (nil? controls) (map? controls))]}
  (let [result (checked-result
                #(if controls
                   (run-at-controls record controls)
                   (check-run-valid* record))
                #(run-failure record %))]
    (-> result
        (assoc :settings-source :record)
        (assoc :allowance-check (get result :allowance-check :legacy-record-tolerances-only)))))

(defn ^:no-doc check-run-at
  "QRunValid for the precision clause, with independent supplied tolerances."
  [record delta delta-l n]
  {:pre [(map? record) (exact-rational? delta) (exact-rational? delta-l) (int? n)]}
  (check-in-context record {:delta delta :delta-l delta-l :n n}))

(defn ^{:spec/lean "DarkTower.AIF.QTrialRecord.QRunValid"} check-run-valid
  "Check QStored, QSame, QSteps, QChain, QRunState and QTest. With one
  argument the settings come from the record. With two, compare all
  normalized settings (see run-settings/from-state) before arithmetic."
  ([record]
   (check-in-context record nil))
  ([record settings]
   {:pre [(map? record) (map? settings)]}
   (let [errors (settings/mismatches record settings)
         field (:field (first errors))
         size-error (when (seq errors) (run-size-error record settings))]
     (cond
       (and size-error
            (or (= field (:field size-error))
                (and (= field :horizon) (= :step (:field size-error)))))
       (settings/refusal (assoc errors 0 size-error))
       (seq errors) (settings/refusal errors)
       :else (assoc (check-run-valid record) :settings-source :supplied)))))
