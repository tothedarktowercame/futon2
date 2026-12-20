(ns futon2.aif.learning-trial
  "Prospective, record-only trials. No production parameter or learning ledger writes."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [futon2.aif.cascade-model-manifest :as model]
            [futon2.aif.live-cascade-values :as live-values]
            [futon2.aif.interpretation-evidence :as evidence]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def prior-resource "wm/learning-trial-prior.edn")
(defn declared-prior [] (edn/read-string (slurp (io/resource prior-resource))))

(defn precedence-analysis
  "Validate PRECEDENCE with the prediction seam and return its patterns in
  declared execution order. The rollout step remains in its original vector
  or co-apply representation."
  [precedence]
  ;; Resolve lazily: token-outcome is the validation authority, while this
  ;; namespace remains loadable by its historical dynamic API tests.
  (let [validate (requiring-resolve 'futon2.aif.token-outcome/precedence-step)
        step (validate precedence)]
    (if (contains? step :status)
      {:status :held :reason (:kind step) :finding step
       :patterns [] :pattern-entries []}
      (let [entries (if (vector? step)
                      (mapv (fn [pattern] {:pattern pattern}) step)
                      (let [{:keys [units patterns]} (:co-apply step)]
                        (mapv (fn [unit] {:unit unit :pattern (patterns unit)}) units)))]
        {:status :present
         :step step
         :patterns (mapv :pattern entries)
         :pattern-entries entries}))))

(defn patterns-of
  "The patterns of an action's PRECEDENCE in declared order, for both shapes:
  the legacy vector (old records, judge-side actions) and the co-apply map a
  want cascade carries (patterns in :units order). The one reader of an
  action's patterns (shot 4, box S3): a record or prompt that names the
  cascade's patterns reads them here, never by iterating :precedence itself.

  {:status :present :patterns [...]} — an empty vector is a declared empty
  precedence; otherwise a typed value, never []:
  {:status :absent :reason :no-precedence} when there is none, or
  {:status :held :reason … :finding …} from precedence-analysis when it is
  malformed."
  [precedence]
  (if (nil? precedence)
    {:status :absent :reason :no-precedence}
    (let [analysis (precedence-analysis precedence)]
      (if (= :present (:status analysis))
        {:status :present :patterns (:patterns analysis)}
        (select-keys analysis [:status :reason :finding])))))

(defn pattern-id
  "A precedence element's id: the :id of a pattern map, or the element itself
  (a bare id, as old records and chosen-summary write them)."
  [pattern]
  (if (map? pattern) (:id pattern) pattern))

(defn pattern-ids-of
  "patterns-of, with each pattern reduced to its id: {:status :present :ids
  [...]} or the same typed absent/held value."
  [precedence]
  (let [r (patterns-of precedence)]
    (if (= :present (:status r))
      {:status :present :ids (mapv pattern-id (:patterns r))}
      r)))

(defn- produces-of [pattern]
  (or (:produces pattern) (get-in pattern [:transition :produces]) #{}))

(defn- with-pattern-theta [step {:keys [unit pattern]} theta]
  (if (vector? step)
    (mapv #(if (= (:id pattern) (:id %)) (assoc % :theta theta) %) step)
    (let [patterns (get-in step [:co-apply :patterns])]
      (if (contains? patterns unit)
        (assoc-in step [:co-apply :patterns unit :theta] theta)
        step))))

(defn- shadow [prediction pattern-entry theta]
  (let [{:keys [status step] :as analysis}
        (precedence-analysis (get-in prediction [:action :precedence]))
        precedence (when (= :present status) (with-pattern-theta step pattern-entry theta))]
    (if (and (= :frozen (:status prediction)) (seq (:initial-belief prediction)))
      (if precedence
        {:theta theta :rollout (model/rollout-evaluation (constantly precedence)
                                                         (:initial-belief prediction) (:horizon prediction))}
        {:status :held :reason (:reason analysis) :precedence-finding (:finding analysis)})
      {:status :held :reason :prediction-input-unavailable})))

(defn receipt
  "Retain endpoint evidence and hypothetical Beta means. Every trial remains
   held: no currently declared execution-clock contract licenses per-firing
   counts. seen-identities/previous-meanings are explicit replay inputs only;
   neither is a mutable learning store. No inferred state is called observed."
  [{:keys [comparison occurrence route source-record prior seen-identities previous-meanings]
    :or {seen-identities #{} previous-meanings {}}}]
  (let [prior (or prior (declared-prior))
        prediction (:prediction comparison)
        action (:action prediction)
        rows (into {} (map (juxt :token identity)) (:tokens comparison))
        precedence (precedence-analysis (get-in prediction [:action :precedence]))
        valid-prior? (and (= :illustrative (:authority prior)) (= :record-only (:mode prior))
                          (every? #(and (integer? %) (pos? %)) [(:alpha prior) (:beta prior)]))
        trials
        (mapv
         (fn [[pattern-entry token]]
           (let [pattern (:pattern pattern-entry)
                 row (get rows token)
                 observed (:observed row)
                 measurement (:measurement row)
                 meaning {:token token :locator (:declared-locator measurement)
                          :declaration-sha256 (:declaration-sha256 measurement)}
                 meaning-digest (evidence/value-digest meaning)
                 identity-data {:occurrence (select-keys occurrence [:action/id :action/value-sha256 :transition/id])
                                :pattern (:id pattern) :effect token :grain (:trial-grain prior)}
                 identity (evidence/value-digest identity-data)
                 declarations (filter #(= (first token) (get-in % [:snapshot :target]))
                                      (get-in source-record [:dispatch :declarations]))
                 placement (if (= 1 (count declarations))
                             (live-values/observation-schedule (:snapshot (first declarations)))
                             {:status :held :reason :observation-placement-not-declared})
                 initial-prob (reduce-kv (fn [p s mass] (+ p (if (contains? s token) mass 0)))
                                        0 (or (:initial-belief prediction) {}))
                 reason (cond
                          (or (not= (first token) (:target action))
                              (and occurrence (not= (first token) (get-in occurrence [:action/value :target]))))
                          :unselected-target
                          (pos? initial-prob) :effect-already-present
                          (contains? seen-identities identity) :duplicate-replay
                          (and (contains? previous-meanings token)
                               (not= meaning-digest (get previous-meanings token))) :revised-meaning
                          (not (boolean? observed)) :observation-missing
                          (not valid-prior?) :illustrative-prior-invalid
                          :else (or (:reason placement) :execution-clock-contract-missing))
                 a (:alpha prior) b (:beta prior)
                 theta (when valid-prior? (/ a (+ a b)))
                 after (when (and valid-prior? (boolean? observed))
                         {:alpha (+ a (if observed 1 0)) :beta (+ b (if observed 0 1))})
                 next-theta (when after (/ (:alpha after) (+ (:alpha after) (:beta after))))]
             {:pattern (:id pattern) :effect token :trial-grain (:trial-grain prior)
              :status :held :reason reason :counted? false
              :occurrence occurrence :performed-step {:status :missing :reason :execution-clock-contract-missing}
              :before-observation {:status :missing :reason :before-observation-not-bound
                                   :retained-evidence (get-in source-record [:dispatch :before-evidence])}
              :initial-model-marginal initial-prob
              :after-observation (if (boolean? observed) observed {:status :unknown :reason :observation-missing})
              :measurement measurement :measurement-verification (:measurement-verification comparison)
              :placement placement :meaning meaning :meaning-sha256 meaning-digest
              :guard (:guard pattern) :guard-sha256 (evidence/value-digest (:guard pattern))
              :effect-sha256 (evidence/value-digest (:produces pattern))
              :interpretation-sha256 (evidence/value-digest (get-in action [:interpretation-receipts (:id pattern)]))
              :route route :route-sha256 (evidence/value-digest route)
              :deduplication {:identity identity :inputs identity-data}
              :shadow (if (and next-theta (#{:observation-placement-not-declared :execution-clock-contract-missing} reason))
                        {:status :hypothetical :counted? false :prior (select-keys prior [:alpha :beta])
                         :if-counted after :prior-rollout (shadow prediction pattern-entry theta)
                         :if-counted-rollout (shadow prediction pattern-entry next-theta)}
                        {:status :held :reason reason})}))
         (for [pattern-entry (:pattern-entries precedence)
               token (sort-by pr-str (produces-of (:pattern pattern-entry)))]
           [pattern-entry token]))]
    (cond->
     {:schema :wm/learning-trial-receipt-v1 :mode :record-only
      :prior prior :prior-sha256 (evidence/value-digest prior)
      :status :held
      :reason (cond (= :held (:status precedence)) (:reason precedence)
                    (seq trials) :execution-clock-contract-missing
                    :else :prediction-input-unavailable)
      :production-parameters :unchanged :trials trials}
      (= :held (:status precedence))
      (assoc :precedence-finding (:finding precedence)))))
