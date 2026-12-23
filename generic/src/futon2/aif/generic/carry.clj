(ns futon2.aif.generic.carry
  "Build counted successor inputs and independently check exact carry chains."
  (:require [futon2.aif.generic.run-record :as run-record]))

(def ^:private rate-fields
  [[:eta-a :etaA] [:eta-c :etaC] [:eta-e :etaE]
   [:omega-a :omegaA] [:omega-c :omegaC] [:omega-d :omegaD] [:omega-e :omegaE]])

(def ^:private layout-fields
  [:states :observations :actions :horizon :policy-order :epoch])

(def ^:private setting-fields
  (into (set layout-fields) [:rates :stop-test :handed-D]))

(defn- refuse [reason field]
  {:status :refused :reason reason :field field})

(defn- same-exact? [expected actual]
  (and (or (integer? actual) (ratio? actual)) (= expected actual)))

(defn successor-input
  "Given the actual in-process trial/finish result and explicit next settings,
  return {:status :ok :input begin-input} or a typed refusal. The settings map
  must declare :states, :observations, :actions, :horizon, :policy-order, :epoch
  (nil for an unnamed epoch), :rates, and :stop-test (nil when disabled).
  Read predecessor config from the stopped state's model and trial fields.
  Trust finish's two verdicts for the record it retained by reference in the
  stopped state; this is not a verifier for external or reconstructed maps.

  DarkTower/AIF/RationalCheckLevels.lean:138–165, mathlib4 darktower 934c682279
  (QTrialRecord.QCarries, QCarries.sound):
  - record.wholeCounts.aAfter/cAfter -> input.counts.a/c -> next aBefore/cBefore;
  - record.dAfter/eAfter -> input.counts.d/e -> next dBefore/eBefore;
  - record.etaA/etaC/etaE and omegaA/omegaC/omegaD/omegaE -> input.rates
    :eta-a/:eta-c/:eta-e and :omega-a/:omega-c/:omega-d/:omega-e;
  - record.testBound -> input.stop-test.bound (disabled sentinel -1).
  - Lean's shared nP/nS/nO/nU/H are the sizes of policy-order/states/
    observations/actions and horizon. Equal ordered labels, enumeration and
    epoch are additional adapter rules, not Lean equalities.

  Likewise retaining B (:carry/b :fixed-reduction), :novelty, :beta-prior,
  numeric budgets (:delta-beta, :record-options), and the stopping-rule config
  are adapter rules, not QCarries fields. No caller-supplied :counts or A/C/D/E
  overrides. A predecessor's handed D is never inherited. An optional
  settings :handed-D is the upper level's prior for this trial (the D link
  of a level record, recorded as QTrialRecord.dHanded); it replaces only the
  step prior D, while the carried d counts remain dBefore, so QCarries is
  unaffected. Without it the successor derives D from raw d.
  trial/begin delegates count-to-model conversion to model-from-counts.
  This constructs the candidate input; it does not check a successor record."
  [{:keys [record verdict state]} settings]
  (let [model (:model state)
        whole (:wholeCounts record)
        counts {:a (:aAfter whole) :c (:cAfter whole)
                :d (:dAfter record) :e (:eAfter record)}
        rates (:rates settings)
        stop-test (:stop-test settings)
        bound (if (nil? stop-test) -1 (:bound stop-test))]
    (cond
      (not (and (= :stopped (:phase state)) (map? record)
                (identical? record (:record state)) (integer? (:stop record))))
      (refuse :not-finish-result :record)

      (not (and (map? (:counts-source state)) (every? vector? (vals counts))))
      (refuse :not-counted :wholeCounts)

      (not= :valid (:run verdict))
      (refuse :invalid-verdict :run)

      (not= :valid (get-in verdict [:counts :QCountsValid]))
      (refuse :invalid-verdict :QCountsValid)

      (not (map? settings))
      (refuse :invalid-settings :settings)

      :else
      (or (some #(when (contains? settings %) (refuse :count-override %))
                [:counts :A :C :D :E])
          (some #(when-not (contains? setting-fields %) (refuse :unsupported-setting %))
                (keys settings))
          (some #(when-not (and (contains? settings %) (= (get model %) (get settings %)))
                   (refuse :layout-mismatch %))
                layout-fields)
          (when-not (and (map? rates) (= (set (map first rate-fields)) (set (keys rates))))
            (refuse :invalid-settings :rates))
          (some (fn [[setting field]]
                  (when-not (same-exact? (get record field) (get rates setting))
                    (refuse :rate-mismatch setting)))
                rate-fields)
          (when-not (and (contains? settings :stop-test)
                         (same-exact? (:testBound record) bound))
            (refuse :bound-mismatch :testBound))
          (when-not (= (:stop-test state) stop-test)
            (refuse :stopping-rule-mismatch :stop-test))
          {:status :ok
           :input (merge (select-keys model (conj layout-fields :B :novelty :beta-prior
                                                :preference-extension))
                         (select-keys state [:delta-beta :record-options :stop-test])
                         {:counts counts
                          :epoch (:epoch settings)
                          :rates (into {} (map (fn [[setting field]] [setting (get record field)]))
                                       rate-fields)
                          :carry/b :fixed-reduction}
                         (when (contains? settings :handed-D)
                           {:handed-D (:handed-D settings)}))}))))

(def ^:private adapter-layout [:states :observations :actions :policy-order])
(def ^:private adapter-fields (conj adapter-layout :carry/b :stop-test))

(defn chain-entry
  "Snapshot the carry adapter evidence alongside an actual trial/finish's
  record. No verdict is read. An absent original stop test becomes an explicit
  nil snapshot, distinct from an explicit estimate-uncertainty rule at -1."
  [{:keys [record state]}]
  (if (and (= :stopped (:phase state)) (map? record) (identical? record (:record state)))
    {:record record
     :adapter (assoc (select-keys (:model state) adapter-layout)
                     :carry/b (get-in state [:model :carry/b])
                     :stop-test (:stop-test state))}
    {:status :refused :kind :record :part :finish-result}))

(defn- chain-error [kind part]
  {:status :refused :kind kind :part part})

(defn- exact-number? [x]
  (or (integer? x) (ratio? x)))

(defn- inexact-data? [data]
  (boolean (some #(and (number? %) (not (exact-number? %)))
                 (tree-seq coll? seq data))))

(defn- count-table? [x]
  (or (exact-number? x)
      (and (vector? x) (seq x) (every? count-table? x))))

(defn- dimensions [record]
  (let [steps (:step record)
        {:keys [policy A B]} (first steps)]
    (when (and (vector? steps) (vector? policy) (vector? A)
               (vector? (first A)) (vector? B))
      [[:nP (count policy)] [:nS (count A)] [:nO (count (first A))]
       [:nU (count B)] [:H (dec (count steps))]])))

(defn- check-locally [record]
  ;; These checkers expect record-shaped data. A malformed record is a refusal,
  ;; not an exception escaping the chain check.
  (letfn [(check [part verifier]
            (try
              (when-not (= :valid (get (verifier record) part))
                (chain-error :record part))
              (catch RuntimeException _
                (assoc (chain-error :record part) :reason :malformed))
              (catch AssertionError _
                (assoc (chain-error :record part) :reason :malformed))))]
    (let [run-error (check :run run-record/check-run-valid)
          counts-error (check :QCountsValid run-record/check-counts-valid)]
      (or run-error counts-error))))

(defn- record-shape-error [record]
  (cond
    (not (and (map? record) (vector? (:step record)) (dimensions record)))
    (chain-error :record :shape)

    (inexact-data? record)
    (chain-error :record :inexact)))

(def ^:private count-paths
  [[:a [:wholeCounts :aAfter] [:wholeCounts :aBefore]]
   [:c [:wholeCounts :cAfter] [:wholeCounts :cBefore]]
   [:d [:dAfter] [:dBefore]]
   [:e [:eAfter] [:eBefore]]])

(defn- numeric-seam-error [left right]
  (or (some (fn [[[part x] [_ y]]] (when (not= x y) (chain-error :size part)))
            (map vector (dimensions left) (dimensions right)))
      (when-not (every? #(and (map? %) (not= :missing (:status %)))
                        [(:wholeCounts left) (:wholeCounts right)])
        (chain-error :qcarries :wholeCounts))
      (some (fn [[part after before]]
              (let [x (get-in left after) y (get-in right before)]
                (when-not (and (vector? x) (vector? y)
                               (count-table? x) (count-table? y) (= x y))
                  (chain-error :qcarries part))))
            count-paths)
      (some (fn [field]
              (when-not (same-exact? (get left field) (get right field))
                (chain-error :qcarries field)))
            (conj (mapv second rate-fields) :testBound))))

(defn- fixed-b-error [left right]
  ;; A valid run has one B across its populated steps. Compare all populated
  ;; entries without requiring the two realized stops to be equal.
  (let [expected (get-in left [:step 0 :B])]
    (when-not (every? #(= expected (:B %)) (keep identity (concat (:step left) (:step right))))
      (chain-error :adapter :B))))

(defn- snapshot-error [{:keys [record adapter]}]
  (or (when-not (map? adapter)
        (assoc (chain-error :adapter :adapter) :reason :absent))
      (some #(when-not (contains? adapter %)
               (assoc (chain-error :adapter %) :reason :absent))
            adapter-fields)
      (when (inexact-data? adapter) (chain-error :adapter :inexact))
      (some #(when-not (vector? (get adapter %)) (chain-error :adapter %)) adapter-layout)
      (when (not= (:policy-order adapter) (get-in record [:step 0 :policy]))
        (chain-error :adapter :policy-order))))

(defn- adapter-seam-error [left right]
  (let [a (:adapter left) b (:adapter right)]
    (or (when-not (= :fixed-reduction (:carry/b b)) (chain-error :adapter :B))
        (some #(when (not= (get a %) (get b %)) (chain-error :adapter %))
              (conj adapter-layout :stop-test)))))

(defn check-chain
  "Check a nonempty vector of {:record r :adapter a} entries (see chain-entry).
  Success is {:status :ok :seams n}; a singleton checks a record, not a seam.
  Refusals name the first broken zero-based seam, or nil if there is no seam;
  :record-index identifies any individual record or snapshot failure. Never
  trust a stored verdict: run both existing checks on each record at its own δ.

  DarkTower/AIF/RationalCheckLevels.lean:138–165, mathlib4 darktower 934c682279
  (QTrialRecord.QCarries and QCarries.sound): both :wholeCounts must be present;
  its :aAfter/:cAfter equal next :aBefore/:cBefore; top-level :dAfter/:eAfter
  equal next :dBefore/:eBefore. The three eta and four omega fields and
  :testBound compare exactly. :dHanded is not in QCarries. No inexact numbers.
  Shared Lean indices nP/nS/nO/nU/H come from the first recorded step's policy,
  A rows, A columns, B actions and the record step vector length minus one.

  Fixed B is an adapter rule, not QCarries: compare the stored B tables and
  expect the successor's :carry/b declaration. Ordered labels, policy order
  and the stop config are adapter rules, not QCarries. The record does not
  contain ordered labels or the full stop config, so those are only as reliable
  as the adapter snapshot; compiled policy order is also checked against the
  recorded policies. Snapshots cannot satisfy a numeric or size obligation."
  [entries]
  (if-not (and (vector? entries) (seq entries))
    (assoc (chain-error :record :chain) :seam nil)
    (let [entry (first entries)
          ;; Ignore any verdict, even if somebody put it inside the record.
          record (fn [entry] (let [r (:record entry)] (if (map? r) (dissoc r :verdict) r)))
          left (record entry)
          left-shape (record-shape-error left)
          left-error (or left-shape (check-locally left))]
      (if (= 1 (count entries))
        (if-let [error (or left-error (snapshot-error entry))]
          (assoc error :seam nil :record-index 0)
          {:status :ok :seams 0})
        (loop [i 0 left left]
          (let [a (nth entries i) b (nth entries (inc i))
                right (record b)
                right-shape (record-shape-error right)
                right-error (or right-shape (check-locally right))
                error (or (when (and (zero? i) left-shape) (assoc left-shape :record-index i))
                          (when right-shape (assoc right-shape :record-index (inc i)))
                          (numeric-seam-error left right)
                          (fixed-b-error left right)
                          (when (and (zero? i) left-error) (assoc left-error :record-index i))
                          (when right-error (assoc right-error :record-index (inc i)))
                          (when-let [e (and (zero? i) (snapshot-error a))] (assoc e :record-index i))
                          (when-let [e (snapshot-error b)] (assoc e :record-index (inc i)))
                          (adapter-seam-error a b))]
            (cond
              error (assoc error :seam i)
              (= (+ i 2) (count entries)) {:status :ok :seams (inc i)}
              :else (recur (inc i) right))))))))
