(ns futon2.aif.wm.lifecycle-claim-update
  "BUILD-2: recompute the selected residual's lower belief for a retained
  two-step click from its exact handed D and its in-use A/B, and check the
  record's claimed scalars against that recomputation.

  `decoded` is the :value of
  futon2.aif.wm.lifecycle-click-record/decode-held-click; the record's model
  claims live in its retained :trial. `reference` is an independent,
  caller-authoritative binding; it is never inferred from retained cells.

  Supported exact shape (this prepared projection only):
  - 4 states; reference :state-index must be exactly [0 1], the two distinct
    holds cells in the pinned order [holds/probed, holds/not-probed,
    fails/probed, fails/not-probed].
  - 12 observations; receipt cell [value cost] encodes none -> 0..3,
    :passing-witness -> 4..7, :recorded-mismatch -> 8..11
    (LifecycleClickRecordCheckD.lean Examples.observedIndex).
  - 2 actions; :attempt-fill -> 0, :return-to-operator -> 1. Reference :B is
    the COMPLETE action-indexed vector of two 4x4 tables; the retained
    :trial carries a two-element snapshot of that full table per retained
    step. The kernel applies only (nth B action-index), after the retained
    :policy, :action-index and :observation-index are checked against the
    reference maps and the BUILD-1 selected-action tag / :said cell.
  - :d-handed (handed D) and :decision-prior (selected predecessor decision
    prior) are distinct channels; each is compared independently to the
    caller-authoritative reference :d-handed (:wrong-handed-d versus
    :reconstructed-prior).
  - Priors and A/B rows are exact nonnegative rationals, normalized, of the
    supported dimensions; every claim is an explicit {:before q :after q}
    with q rational in [0,1]. Violations are typed refusals
    (:unsupported-state-mapping / :unsupported-reference-shape /
    :unsupported-claim-shape), never throws.

  Recomputation reuses futon2.aif.generic.belief/exact-belief-update
  (DarkTower/AIF/Turn.lean bayesUpdate: zero evidence yields no posterior,
  refused as :impossible-receipt with no fallback). The before value sums
  both holds cells; no original prior cell is overwritten by its marginal.
  No I/O, no live-field claim, no action finding or whole-trial checking."
  (:require [futon2.aif.generic.belief :as belief]))

(def ^:private cost-index {:low 0 :medium 1 :high 2 :over-budget 3})
(def ^:private action-tag-index {:attempt-fill 0 :return-to-operator 1})

(def ^:private supported-states 4)
(def ^:private supported-observations 12)
(def ^:private supported-actions 2)
(def ^:private holds-order [0 1])

(defn- cell-observation-index
  "Encode a receipt cell [value cost] as the observation index of the pinned
  bijection, or nil when the cell is not encodable."
  [[value cost]]
  (when (contains? cost-index cost)
    (case value
      nil (cost-index cost)
      :passing-witness (+ 4 (cost-index cost))
      :recorded-mismatch (+ 8 (cost-index cost))
      nil)))

(defn- marginal [state-index p]
  (reduce + 0 (map #(nth p %) state-index)))

(defn- refusal [reason detail]
  {:status :refused :reason reason :detail detail})

(defn- exact-number?
  "Only exact integers and ratios are supported. BigDecimal and floating
  point leaves are refused, never coerced to exact (a non-terminating
  expansion would throw) and never silently mixed into Ratio arithmetic."
  [x]
  (or (integer? x) (ratio? x)))

(defn- bounded-rational? [x]
  (and (exact-number? x) (<= 0 x) (<= x 1)))

(defn- stochastic-vector? [v n]
  (and (vector? v) (= n (count v))
       (every? bounded-rational? v)
       (= 1 (reduce + 0 v))))

(defn- observation-matrix? [a]
  (and (vector? a) (= supported-states (count a))
       (every? #(stochastic-vector? % supported-observations) a)))

(defn- transition-table? [b]
  (and (vector? b) (= supported-actions (count b))
       (every? (fn [m]
                 (and (vector? m) (= supported-states (count m))
                      (every? #(stochastic-vector? % supported-states) m)))
               b)))

(defn- action-index? [u]
  (and (int? u) (<= 0 u) (< u supported-actions)))

(defn- observation-index? [o]
  (and (int? o) (<= 0 o) (< o supported-observations)))

(defn- claim-shape? [c]
  (and (map? c)
       (bounded-rational? (:before c))
       (bounded-rational? (:after c))))

(defn- reference-shape?
  [{:keys [d-handed A B policy action-index observation-index
           residual-index slot]}]
  (and (stochastic-vector? d-handed supported-states)
       (observation-matrix? A)
       (transition-table? B)
       (vector? policy) (= 2 (count policy)) (every? action-index? policy)
       (action-index? action-index)
       (observation-index? observation-index)
       (nat-int? residual-index)
       (integer? slot)))

(defn- record-shape?
  [decoded trial receipts residuals claims residual-index]
  (and (map? decoded) (map? trial)
       (vector? receipts) (= 2 (count receipts))
       (vector? residuals) (seq residuals)
       (< residual-index (count residuals))
       (vector? claims) (= (count claims) (count residuals))
       (every? claim-shape? claims)
       (stochastic-vector? (:d-handed trial) supported-states)
       (stochastic-vector? (:decision-prior trial) supported-states)
       (vector? (:A trial)) (= 2 (count (:A trial)))
       (every? observation-matrix? (:A trial))
       (vector? (:B trial)) (= 2 (count (:B trial)))
       (every? transition-table? (:B trial))
       (vector? (:policy trial)) (= 2 (count (:policy trial)))
       (every? action-index? (:policy trial))
       (action-index? (:action-index trial))
       (observation-index? (:observation-index trial))))

(defn recompute-claim-belief
  "Check decoded's claimed dHanded, decision prior, before/after and
  other-residual scalars against the belief recomputed from reference's
  independent D/A/B under the checked action/policy/observation
  correspondence. Returns {:status :ok :prior :decision-prior :posterior
  :before-marginal :after-marginal :observation-index} or
  {:status :refused :reason .. :detail ..}. All shape validation precedes
  any nth/index/kernel call, so hostile input yields typed refusals, never
  throws."
  [decoded reference]
  (let [trial (:trial decoded)
        receipts (when (map? trial) (:receipts trial))
        residuals (get-in decoded [:before :residuals])
        claims (when (map? trial) (:claims trial))
        {:keys [d-handed state-index A B policy action-index observation-index
                residual-index slot]} reference]
    (cond
      (not= holds-order state-index)
      (refusal :unsupported-state-mapping
               {:state-index state-index :supported holds-order})

      (not (reference-shape? reference))
      (refusal :unsupported-reference-shape
               {:keys (when (map? reference) (keys reference))})

      (not (record-shape? decoded trial receipts residuals claims residual-index))
      (refusal :unsupported-claim-shape
               {:trial-keys (when (map? trial) (keys trial))})

      (not= slot (:slot decoded))
      (refusal :swapped-slot
               {:reference-slot slot :record-slot (:slot decoded)})

      (not= (:id (nth residuals residual-index))
            (get-in decoded [:selected-action :residual-id]))
      (refusal :swapped-slot
               {:residual-index residual-index
                :residual-id (:id (nth residuals residual-index))
                :selected (get-in decoded [:selected-action :residual-id])})

      (not= (:d-handed trial) d-handed)
      (refusal :wrong-handed-d
               {:claimed (:d-handed trial) :reference d-handed})

      (not= (:decision-prior trial) d-handed)
      (refusal :reconstructed-prior
               {:claimed (:decision-prior trial) :reference d-handed})

      (not= (:before (nth claims residual-index))
            (marginal state-index d-handed))
      (refusal :wrong-before-marginal
               {:claimed (:before (nth claims residual-index))
                :recomputed (marginal state-index d-handed)})

      (not (every? #(= % A) (:A trial)))
      (refusal :wrong-A {:steps (:A trial)})

      (not (every? #(= % B) (:B trial)))
      (refusal :wrong-B {:steps (:B trial)})

      (not (and (= policy (:policy trial))
                (= action-index (:action-index trial))
                (every? #(= % action-index) policy)
                (= action-index (action-tag-index
                                 (get-in decoded [:selected-action :tag])))))
      (refusal :wrong-action
               {:reference {:policy policy :action-index action-index}
                :record {:policy (:policy trial)
                         :action-index (:action-index trial)}
                :selected-tag (get-in decoded [:selected-action :tag])})

      (not (and (= observation-index (:observation-index trial))
                (= observation-index
                   (cell-observation-index (:cell (second receipts))))))
      (refusal :wrong-observation
               {:reference observation-index
                :record (:observation-index trial)
                :cell (:cell (second receipts))})

      :else
      (let [posterior (belief/exact-belief-update
                       A (nth B action-index) observation-index d-handed)]
        (cond
          (nil? posterior)
          (refusal :impossible-receipt
                   {:observation-index observation-index
                    :cell (:cell (second receipts))})

          (not= (:after (nth claims residual-index))
                (marginal state-index posterior))
          (refusal :wrong-after-marginal
                   {:claimed (:after (nth claims residual-index))
                    :recomputed (marginal state-index posterior)})

          (not (every? (fn [[i c]]
                         (or (= i residual-index) (= (:before c) (:after c))))
                       (map-indexed vector claims)))
          (refusal :changed-other-residual
                   {:claims claims :residual-index residual-index})

          :else
          {:status :ok
           :prior d-handed
           :decision-prior (:decision-prior trial)
           :posterior posterior
           :before-marginal (marginal state-index d-handed)
           :after-marginal (marginal state-index posterior)
           :observation-index observation-index})))))
