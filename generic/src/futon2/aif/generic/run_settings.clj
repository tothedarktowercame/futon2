(ns futon2.aif.generic.run-settings
  "Compare a finished run with independently supplied, normalized settings.
  QSame compares the values of E, not the status of each Recorded value."
  (:require [futon2.aif.generic.model :as model]))

(defn- preferences [model t rows]
  {:pre [(map? model) (vector? (:C model)) (seq (:C model))
         (integer? (:horizon model)) (integer? t) (<= 0 t (inc' (:horizon model)))
         (vector? rows)]
   :decreases (-' (inc' (:horizon model)) t)}
  (if (> t (:horizon model))
    rows
    (recur model (inc' t) (conj rows (model/preference-at model t)))))

(defn from-state
  "Use the normalized model and controls retained by begin. Direct models
  supply nil for each count and rate. No step or verdict supplies a setting."
  [state]
  {:pre [(map? state) (map? (:model state)) (vector? (:policies state))
         (or (nil? (:stop-test state)) (map? (:stop-test state)))
         (or (nil? (:record-options state)) (map? (:record-options state)))
         (or (nil? (:counts-source state)) (map? (:counts-source state)))
         (or (nil? (:rates-source state)) (map? (:rates-source state)))]}
  (let [model (:model state)
        counts (:counts-source state)
        rates (:rates-source state)
        stop (:stop-test state)
        options (:record-options state)
        fixed {:A (:A model) :B (:B model) :D (:D model) :W (:novelty model)
                :C (preferences model 0 []) :E (get-in model [:E :weights])
                :beta0 (:beta-prior model) :policy (:policies state)
                :horizon (:horizon model) :dHanded (:handed-D model)
                :testBound (get stop :bound -1)
                :testStatistic (get stop :statistic :estimate-uncertainty)
                :aBefore (:a counts) :cBefore (:c counts) :dBefore (:d counts) :eBefore (:e counts)
                :etaA (:eta-a rates) :etaC (:eta-c rates) :etaE (:eta-e rates)
                :omegaA (:omega-a rates) :omegaC (:omega-c rates)
                :omegaD (:omega-d rates) :omegaE (:omega-e rates)
                :n (get options :n 256) :refinement-steps (get options :fuel 8)
                :delta-beta (:delta-beta state)}]
    (if (= :learned (:carry/precision model))
      (assoc fixed :carry/precision :learned)
      fixed)))

(defn- habit-value [entry]
  {:pre []}
  (get entry :value :missing))

(defn- recorded-value [row field]
  {:pre [(map? row) (keyword? field)]}
  (let [value (get row field :missing)]
    (cond
      (= field :horizon) (if (vector? (:step row)) (-' (count (:step row)) 1) :missing)
      (= field :E) (if (vector? value) (mapv habit-value value) :missing)
      (or (= field :aBefore) (= field :cBefore))
      (if (= :model-not-from-counts (get-in row [:wholeCounts :reason]))
        nil (get (:wholeCounts row) field :missing))
      (= :model-not-from-counts (:reason value)) nil
      :else value)))

(defn- compare-fields [row settings t fields i errors]
  {:pre [(or (nil? row) (map? row)) (map? settings) (or (nil? t) (integer? t))
         (vector? fields) (integer? i) (<= 0 i (count fields)) (vector? errors)]
   :decreases (-' (count fields) i)}
  (if (= i (count fields))
    errors
    (let [field (get fields i)
          recorded (if (nil? row) :missing (recorded-value row field))
          supplied (get settings field :missing)
          ;; Without a present step only the caller's key is required.
          matches? (if (nil? row)
                     (contains? settings field)
                     (and (not= :missing supplied) (not= :missing recorded) (= recorded supplied)))]
      (recur row settings t fields (inc' i)
             (if matches?
               errors
               (conj errors {:part :settings-mismatch :field field :t t
                             :recorded recorded :supplied supplied}))))))

(defn- compare-steps [steps settings t present? errors]
  {:pre [(vector? steps) (map? settings) (integer? t) (<= 0 t (count steps))
         (boolean? present?) (vector? errors)]
   :decreases (-' (count steps) t)}
  (let [fields [:A :B :D :W :C :E :beta0 :policy]]
    (if (= t (count steps))
      (if present? errors (compare-fields nil settings nil fields 0 errors))
      (let [step (get steps t)]
        (recur steps settings (inc' t) (or present? (map? step))
               (if (map? step)
                 (compare-fields step settings t fields 0 errors)
                 errors))))))

(defn mismatches
  "Run fields first, then precision mode, then QSame fields in step order.
  Missing values are explicit, including a missing key where the intended
  value would be nil."
  [record settings]
  {:pre [(map? record) (map? settings)]}
  (let [steps (:step record)
        errors (compare-fields record settings nil
                               [:horizon :dHanded :testBound :testStatistic
                                :aBefore :cBefore :dBefore :eBefore
                                :etaA :etaC :etaE :omegaA :omegaC :omegaD :omegaE
                                :n :refinement-steps :delta-beta] 0 [])
        field :carry/precision
        recorded (get record field :missing)
        supplied (get settings field :missing)
        mode-errors (if (and (= (contains? record field) (contains? settings field))
                             (= recorded supplied))
                      errors
                      (conj errors {:part :settings-mismatch :field field :t nil
                                    :recorded recorded :supplied supplied}))]
    (compare-steps (if (vector? steps) steps []) settings 0 false mode-errors)))

(defn refusal [errors]
  {:pre [(vector? errors) (seq errors)]}
  {:run :invalid :settings-source :supplied :errors errors})
