(ns futon2.aif.generic.carry
  "Build counted successor inputs and independently check exact or rounded seams."
  (:require [futon2.aif.generic.likelihood-precision-carry :as precision]
            [futon2.aif.generic.trial :as trial]
            [futon2.aif.generic.run-record :as run-record]
            [futon2.aif.generic.transition-counts :as transitions])
  (:import (java.math BigInteger)))

(def ^:private rate-fields
  [[:eta-a :etaA] [:eta-c :etaC] [:eta-e :etaE]
   [:omega-a :omegaA] [:omega-c :omegaC] [:omega-d :omegaD] [:omega-e :omegaE]])

(def ^:private layout-fields
  [:states :observations :actions :horizon :policy-order :epoch])

(def ^:private setting-fields
  (into (set layout-fields) [:rates :stop-test :handed-D :carry]))

(defn- refuse [reason field]
  {:status :refused :reason reason :field field})

(defn- same-exact? [expected actual]
  (and (or (integer? actual) (ratio? actual)) (= expected actual)))

(defn- grid-exponent? [p]
  (and (int? p) (not (neg? p))))

(defn- grid-scale ^BigInteger [p]
  (.shiftLeft BigInteger/ONE (int p)))

(defn- grid-scale-representable? [p]
  ;; BigInteger's maximum supported bit length is Integer/MAX_VALUE.
  (< p Integer/MAX_VALUE))

(defn- map-count-table [f table]
  (if (vector? table) (mapv #(map-count-table f %) table) (f table)))

(defn- producer-round-up [^BigInteger scale q]
  ;; Integer inputs already lie on the grid; preserve their representation.
  (if (integer? q)
    q
    (let [^BigInteger n (numerator q)
          ^BigInteger d (denominator q)
          ^objects parts (.divideAndRemainder (.multiply n scale) d)
          ^BigInteger quotient (aget parts 0)
          ^BigInteger remainder (aget parts 1)
          ceiling (if (pos? (.signum remainder)) (.add quotient BigInteger/ONE) quotient)
          rounded (/ ceiling scale)]
      ;; Newly integral outputs use Long when it fits, otherwise BigInt.
      (if (and (integer? rounded) (<= Long/MIN_VALUE rounded Long/MAX_VALUE))
        (long rounded)
        rounded))))

(defn- rounded-counts [p counts]
  (let [scale (grid-scale p)]
    (update-vals counts #(map-count-table (partial producer-round-up scale) %))))

(defn- carry-setting-error [carry]
  (let [p (:grid-exponent carry)]
    (cond
      (= {:mode :exact} carry) nil
      (not (and (map? carry) (= :rounded (:mode carry))
                (= #{:mode :grid-exponent} (set (keys carry))) (grid-exponent? p)))
      (refuse :invalid-settings :carry)
      (not (grid-scale-representable? p))
      (refuse :grid-exponent-unrepresentable :carry))))

(defn- b-setting-error [learned? table rates]
  {:pre [(boolean? learned?) (map? rates)]}
  (let [eta? (contains? rates :eta-b)
        omega? (contains? rates :omega-b)]
    (cond
      (or (not= learned? eta?) (not= learned? omega?))
      (refuse :transition-mode :rates)
      (and learned? (not (same-exact? (:etaB table) (:eta-b rates))))
      (refuse :rate-mismatch :eta-b)
      (and learned? (not (same-exact? (:omegaB table) (:omega-b rates))))
      (refuse :rate-mismatch :omega-b))))

(defn- carried-rates [record learned? table]
  {:pre [(map? record) (boolean? learned?) (or (nil? table) (map? table))]}
  (let [rates (into {} (mapv (fn [pair] [(first pair) (get record (second pair))]) rate-fields))]
    (if learned?
      (assoc (assoc rates :eta-b (:etaB table)) :omega-b (:omegaB table))
      rates)))

(defn- kind-carry-error [finished settings transfer]
  {:pre [(map? finished) (map? settings) (map? transfer)]}
  (let [record (:record finished)
        bundle (:kinds finished)
        options (:precision-options settings)]
    (cond
      (not (and (map? bundle) (identical? bundle (get-in finished [:state :kinds]))
                (true? (get-in finished [:verdict :valid]))))
      (refuse :invalid-verdict :kinds)
      (not (map? options)) (refuse :precision-options :precision-options)
      (not= options (:options bundle)) (refuse :precision-options :precision-options)
      (and (= :rounded (:mode transfer)) (not (boolean? (:round-rate transfer))))
      (refuse :invalid-settings :round-rate)
      :else
      (let [checked (trial/check-with-kinds record bundle options)]
        (when-not (:valid checked)
          (assoc (refuse :invalid-verdict :kinds) :errors (:errors checked)))))))

(defn- carry-kind [result bundle transfer]
  {:pre [(map? result) (map? bundle) (map? transfer)]}
  (let [p (:precision bundle)
        initial (:initial bundle)
        carried (precision/carry-rate initial p transfer)]
    (if (not= :ok (:status carried))
      carried
      (let [config {:rate0 (:rate0 carried) :rate1 (:rate1 p) :floor (:floor p)
                    :omega (:omega p) :muted (:muted initial) :options (:options bundle)}
            input (assoc (assoc (:input result) :carry/precision :learned)
                         :likelihood-precision config)]
        (assoc result :input (dissoc input :novelty))))))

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

  A likelihood-precision successor requires the caller's :precision-options.
  For rounded carry, supply :round-rate in :carry. Rebuild the tempered table
  and plain-count novelty at begin. Muted rates stay exact.

  Retain fixed B (:carry/b :fixed-reduction). Learned mode requires the
  checked transition side table and carries its raw after counts, with the
  same exact or rounded transfer as a. begin normalizes those counts to B.
  Retaining :novelty, :beta-prior,
  numeric budgets (:delta-beta, :record-options), and the stopping-rule config
  are adapter rules, not QCarries fields. No caller-supplied :counts or A/C/D/E
  overrides. A predecessor's handed D is never inherited. An optional
  settings :handed-D is the upper level's prior for this trial (the D link
  of a level record, recorded as QTrialRecord.dHanded); it replaces only the
  step prior D, while the carried d counts remain dBefore, so QCarries is
  unaffected. Without it the successor derives D from raw d.
  Absent :carry or {:mode :exact} keeps QCarries. With :carry set to
  {:mode :rounded :grid-exponent p}, round the raw a/c/d/e counts up to the
  2^-p grid, not the rates, bound or handed D. p must be a natural int?
  whose grid scale is representable by BigInteger. Each count changes by
  [0, 2^-p) upward; this is not exact learning across a chain and makes no
  cumulative drift claim. See DarkTower/AIF/RationalCarryRounded.lean,
  mathlib4 darktower b4d475130f51156c03d9f631db84caf628e19bec.
  trial/begin delegates count-to-model conversion to model-from-counts.
  This constructs the candidate input; it does not check a successor record."
  [{:keys [record verdict state transitions transition-verdict kinds] :as finished} settings]
  {:pre []}
  (let [model (:model state)
        kind? (= :learned (:carry/precision model))
        whole (:wholeCounts record)
        learned? (= :learned (:carry/b model))
        fixed-counts {:a (:aAfter whole) :c (:cAfter whole)
                      :d (:dAfter record) :e (:eAfter record)}
        counts (if learned? (assoc fixed-counts :b (:bAfter transitions)) fixed-counts)
        carry (get settings :carry {:mode :exact})
        rates (:rates settings)
        stop-test (:stop-test settings)
        bound (if (nil? stop-test) -1 (:bound stop-test))]
    (cond
      (not (and (= :stopped (:phase state)) (map? record)
                (identical? record (:record state)) (integer? (:stop record))))
      (refuse :not-finish-result :record)

      (not (and (map? (:counts-source state)) (every? vector? (vals fixed-counts))))
      (refuse :not-counted :wholeCounts)

      (and (not kind?) (not= :valid (:run verdict)))
      (refuse :invalid-verdict :run)

      (and (not kind?) (not= :valid (get-in verdict [:counts :QCountsValid])))
      (refuse :invalid-verdict :QCountsValid)

      (and learned?
           (not (and (map? transitions) (identical? transitions (:transitions state))
                     (:valid transition-verdict))))
      (refuse :invalid-verdict :transitions)

      (and (not learned?) (some? transitions))
      (refuse :transition-mode :transitions)

      (not (map? settings))
      (refuse :invalid-settings :settings)

      (and kind? learned?) (refuse :no-joint-transition-check :kinds)
      (and (not kind?) (or (some? kinds) (contains? record :carry/precision)))
      (refuse :precision-mode :kinds)

      :else
      (or (some #(when (contains? settings %) (refuse :count-override %))
                [:counts :A :C :D :E])
          (some #(when-not (contains? (if kind? (conj setting-fields :precision-options) setting-fields) %)
                   (refuse :unsupported-setting %))
                (keys settings))
          (carry-setting-error (if (and kind? (map? carry) (= :rounded (:mode carry)))
                                 (dissoc carry :round-rate) carry))
          (when kind? (kind-carry-error finished settings carry))
          (some #(when-not (and (contains? settings %) (= (get model %) (get settings %)))
                   (refuse :layout-mismatch %))
                layout-fields)
          (when-not (map? rates) (refuse :invalid-settings :rates))
          (b-setting-error learned? transitions rates)
          (when-not (= (set (map first rate-fields)) (set (keys (dissoc (dissoc rates :eta-b) :omega-b))))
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
          (let [result {:status :ok
           :input (merge (select-keys model (if learned?
                                             (into layout-fields [:novelty :beta-prior :preference-extension])
                                             (conj layout-fields :B :novelty :beta-prior :preference-extension)))
                         (select-keys state [:delta-beta :record-options :stop-test])
                         {:counts (if (= :rounded (:mode carry))
                                    (rounded-counts (:grid-exponent carry) counts)
                                    counts)
                          :epoch (:epoch settings)
                          :rates (carried-rates record learned? transitions)
                          :carry/b (if learned? :learned :fixed-reduction)}
                         (when (contains? settings :handed-D)
                           {:handed-D (:handed-D settings)}))}]
            (if kind? (carry-kind result kinds carry) result))))))

(def ^:private adapter-layout [:states :observations :actions :policy-order])
(def ^:private adapter-fields (conj adapter-layout :carry/b :stop-test))

(defn chain-entry
  "Snapshot the carry adapter evidence alongside an actual trial/finish's
  record. No verdict is read. An absent original stop test becomes an explicit
  nil snapshot, distinct from an explicit estimate-uncertainty rule at -1."
  [{:keys [record state transitions kinds]}]
  {:pre []}
  (if (and (= :stopped (:phase state)) (map? record) (identical? record (:record state)))
    (let [mode (get-in state [:model :carry/b])
          adapter (assoc (assoc (select-keys (:model state) adapter-layout)
                                :carry/b mode)
                         :stop-test (:stop-test state))
          entry {:record record :adapter adapter}]
      (cond
        (= :learned (get-in state [:model :carry/precision]))
        (assoc (assoc entry :adapter (assoc adapter :carry/precision :learned)) :kinds kinds)
        (= :learned mode) (assoc entry :transitions transitions)
        :else entry))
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
    (not (and (map? record) (vector? (:step record)) (map? (get (:step record) 0))
              (dimensions record)))
    (chain-error :record :shape)

    (inexact-data? record)
    (chain-error :record :inexact)))

(def ^:private count-paths
  [[:a [:wholeCounts :aAfter] [:wholeCounts :aBefore]]
   [:c [:wholeCounts :cAfter] [:wholeCounts :cBefore]]
   [:d [:dAfter] [:dBefore]]
   [:e [:eAfter] [:eBefore]]])

(defn- numeric-seam-error [expected-table left right]
  (or (some (fn [[[part x] [_ y]]] (when (not= x y) (chain-error :size part)))
            (map vector (dimensions left) (dimensions right)))
      (when-not (every? #(and (map? %) (not= :missing (:status %)))
                        [(:wholeCounts left) (:wholeCounts right)])
        (chain-error :qcarries :wholeCounts))
      (some (fn [[part after before]]
              (let [x (get-in left after) y (get-in right before)]
                (when-not (and (vector? x) (vector? y)
                               (count-table? x) (count-table? y) (= (expected-table x) y))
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

(defn- transition-entry-error [entry record intended-mode]
  {:pre [(map? record)]}
  (let [mode (get-in entry [:adapter :carry/b])
        table (:transitions entry)]
    (cond
      (and (some? intended-mode) (not= intended-mode mode))
      (assoc (assoc (chain-error :settings :transition-mode) :supplied intended-mode) :recorded mode)

      (= :learned mode)
      (let [checked (transitions/check-table record table (:delta record))]
        (when-not (:valid checked)
          (assoc (chain-error :record :transitions) :errors (:errors checked))))

      (some? table) (chain-error :adapter :transition-mode))))

(defn- indexed-transition-error [entry record intended-mode i]
  {:pre [(map? record) (integer? i) (>= i 0)]}
  (let [error (transition-entry-error entry record intended-mode)]
    (when error (assoc error :record-index i))))

(defn- learned-seam? [left right]
  {:pre []}
  (or (= :learned (get-in left [:adapter :carry/b]))
      (= :learned (get-in right [:adapter :carry/b]))))

(defn- b-seam-error [left right p]
  {:pre [(or (nil? p) (and (integer? p) (>= p 0)))]}
  (let [a (:transitions left)
        b (:transitions right)
        x (get-in left [:adapter :carry/b])
        y (get-in right [:adapter :carry/b])]
    (if (not= x y)
      (chain-error :adapter :transition-mode)
      (let [error (transitions/seam-error a b p)]
        (when error (assoc error :status :refused :kind :qcarries))))))

(defn- adapter-seam-error [left right]
  (let [a (:adapter left) b (:adapter right)]
    (or (when-not (or (= :fixed-reduction (:carry/b b)) (= :learned (:carry/b b)))
          (chain-error :adapter :B))
        (some #(when (not= (get a %) (get b %)) (chain-error :adapter %))
              (conj adapter-layout :stop-test)))))

(defn- entry-error [entry record intended]
  {:pre [(map? record) (or (nil? intended) (map? intended))]}
  (let [mode (get-in entry [:adapter :carry/precision])
        bundle (:kinds entry)
        options (:options intended)]
    (cond
      (and intended (not= (:mode intended) (or mode :fixed)))
      (chain-error :settings :precision-mode)
      (and (nil? mode) (not (contains? record :carry/precision)) (nil? bundle))
      (check-locally record)
      (not (and (= :learned mode) (= :learned (:carry/precision record))))
      (chain-error :adapter :precision-mode)
      (or (= :learned (get-in entry [:adapter :carry/b])) (some? (:transitions entry)))
      (chain-error :adapter :no-joint-transition-check)
      (not (map? bundle)) (chain-error :record :kinds)
      (not (map? options)) (chain-error :settings :precision-options)
      (not= options (:options bundle)) (chain-error :settings :precision-options)
      :else
      (let [checked (trial/check-with-kinds record bundle options)]
        (when-not (:valid checked)
          (assoc (chain-error :record :kinds) :errors (:errors checked)))))))

(defn- first-kind-error [entry]
  {:pre []}
  (let [bundle (:kinds entry)]
    (when (map? bundle)
      (let [checked (precision/check-first (:initial bundle) (:precision bundle))]
        (when-not (:valid checked)
          (assoc (chain-error :qcarries :first-rate) :errors (:errors checked)))))))

(defn- precision-seam-error [left right p intended]
  {:pre [(or (nil? p) (and (integer? p) (>= p 0))) (or (nil? intended) (map? intended))]}
  (let [a (:kinds left)
        b (:kinds right)
        transfer (if (nil? p) {:mode :exact}
                     {:mode :rounded :grid-exponent p :round-rate (:round-rate intended)})]
    (when (or (some? a) (some? b))
      (let [checked (precision/check-follows a b transfer)]
        (when-not (:valid checked)
          (assoc (chain-error :qcarries :precision) :errors (:errors checked)))))))

(defn- check-chain*
  [expected-table entries p intended-mode intended-precision]
  (if-not (and (vector? entries) (seq entries))
    (assoc (chain-error :record :chain) :seam nil)
    (let [entry (first entries)
          ;; Ignore any verdict, even if somebody put it inside the record.
          record (fn [entry] (let [r (:record entry)] (if (map? r) (dissoc r :verdict) r)))
          left (record entry)
          left-shape (record-shape-error left)
          left-error (or left-shape (entry-error entry left intended-precision)
                         (first-kind-error entry))]
      (if (= 1 (count entries))
        (if-let [error (or left-error (snapshot-error entry) (transition-entry-error entry left intended-mode))]
          (assoc error :seam nil :record-index 0)
          {:status :ok :seams 0})
        (loop [i 0 left left]
          (let [a (nth entries i) b (nth entries (inc i))
                right (record b)
                right-shape (record-shape-error right)
                right-error (or right-shape (entry-error b right intended-precision))
                error (or (when (and (zero? i) left-shape) (assoc left-shape :record-index i))
                          (when right-shape (assoc right-shape :record-index (inc i)))
                          (numeric-seam-error expected-table left right)
                          (when-not (learned-seam? a b) (fixed-b-error left right))
                          (when (and (zero? i) left-error) (assoc left-error :record-index i))
                          (when right-error (assoc right-error :record-index (inc' i)))
                          (when-let [e (and (zero? i) (snapshot-error a))] (assoc e :record-index i))
                          (when-let [e (snapshot-error b)] (assoc e :record-index (inc i)))
                          (when (zero? i) (indexed-transition-error a left intended-mode i))
                          (indexed-transition-error b right intended-mode (inc' i))
                          (when (learned-seam? a b) (b-seam-error a b p))
                          (precision-seam-error a b p intended-precision)
                          (adapter-seam-error a b))]
            (cond
              error (assoc error :seam i)
              (= (+ i 2) (count entries)) {:status :ok :seams (inc i)}
              :else (recur (inc i) right))))))))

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
  expect the successor's :carry/b declaration. Learned B checks each entry's
  transition side table and compares raw counts and rates at the seam.
  Ordered labels, policy order
  and the stop config are adapter rules, not QCarries. The record does not
  contain ordered labels or the full stop config, so those are only as reliable
  as the adapter snapshot; compiled policy order is also checked against the
  recorded policies. Snapshots cannot satisfy a numeric or size obligation.
  With intended-mode (:learned or :fixed-reduction), each entry must match
  that caller setting. With no intended transition mode the mode is the
  record's own. For learned likelihood precision the third argument must
  supply {:mode :learned :options ...} for every entry. The first rate must
  equal rate1 and later rates must follow their predecessors."
  ([entries]
   (check-chain entries nil))
  ([entries intended-mode]
   {:pre [(or (nil? intended-mode) (contains? #{:learned :fixed-reduction} intended-mode))]}
   (check-chain entries intended-mode nil))
  ([entries intended-mode intended-precision]
   {:pre [(or (nil? intended-mode) (contains? #{:learned :fixed-reduction} intended-mode))
          (or (nil? intended-precision) (map? intended-precision))]}
   (check-chain* identity entries nil intended-mode intended-precision)))

(defn- checker-round-up [scale q]
  ;; Independent from the producer's numerator/denominator implementation:
  ;; take the ceiling of the scaled exact rational, then unscale.
  (let [scaled (* q scale)
        ceiling (if (ratio? scaled) (let [n (numerator scaled) d (denominator scaled) truncated (quot n d)]
                    (if (pos? n) (inc truncated) truncated))
                  scaled)]
    (/ ceiling scale)))

(defn check-chain-rounded
  "Like check-chain, independently recheck each trial on its own inputs and
  report the first broken seam. The three eta, four omega and testBound
  fields stay exact; each successor raw A/C/D/E count must be its predecessor's
  after count rounded up to the declared 2^-p grid. Per entry, the change is
  upward in [0, 2^-p); this is not exact learning across the chain and gives
  no bound on accumulated drift. The stacked carry stays exact.

  DarkTower/AIF/RationalCarryRounded.lean (QTrialRecord.QCarriesRounded),
  mathlib4 darktower b4d475130f51156c03d9f631db84caf628e19bec.
  The optional intended-mode has the same meaning as in check-chain.
  The fourth argument for likelihood precision also supplies :round-rate."
  ([p entries]
   (check-chain-rounded p entries nil))
  ([p entries intended-mode]
   {:pre [(or (nil? intended-mode) (contains? #{:learned :fixed-reduction} intended-mode))]}
   (check-chain-rounded p entries intended-mode nil))
  ([p entries intended-mode intended-precision]
   {:pre [(or (nil? intended-mode) (contains? #{:learned :fixed-reduction} intended-mode))
          (or (nil? intended-precision) (map? intended-precision))]}
   (cond
     (not (grid-exponent? p))
     (assoc (chain-error :settings :grid-exponent) :seam nil)

     (not (grid-scale-representable? p))
     (assoc (chain-error :settings :grid-exponent) :seam nil :reason :unrepresentable)

     :else
     (let [scale (delay (grid-scale p))]
       (check-chain* #(map-count-table (partial checker-round-up @scale) %) entries p intended-mode
                     intended-precision)))))
