(ns futon2.aif.wm.lifecycle-claim-update
  "BUILD-2: recompute the selected residual's lower belief for a retained
  two-step click from its exact handed D and its in-use A/B, and check the
  record's claimed scalars against that recomputation.

  `decoded` is the :value of
  futon2.aif.wm.lifecycle-click-record/decode-held-click; the record's model
  claims live in its retained :trial (:d-handed, per-step :A/:B, and
  per-residual :claims aligned with :before :residuals). `reference` is an
  independent caller binding {:d-handed :A :B :state-index :residual-index
  :slot}; the record never certifies itself.

  The recomputation reuses the exact generic belief kernel
  (futon2.aif.generic.belief/exact-belief-update; DarkTower/AIF/Turn.lean
  bayesUpdate: zero evidence yields no posterior) with the selected action's
  B and the actual step-1 encoded observation cell, matching the pinned
  prepared witness of DarkTower/WarMachine/LifecycleClickRecordCheckD.lean.
  `.said [none cost]` conditions, unlike step-0 `.nothing`. The before value
  is the sum of both holds cells, not one; no original prior cell is
  overwritten by its holds marginal. No I/O, no live-field claim."
  (:require [futon2.aif.generic.belief :as belief]))

(def ^:private cost-index {:low 0 :medium 1 :high 2 :over-budget 3})

(defn- observation-index
  "Encode a receipt cell [value cost] as the observation index of the pinned
  bijection: none -> 0..3, :passing-witness -> 4..7,
  :recorded-mismatch -> 8..11 (LifecycleClickRecordCheckD.lean
  Examples.observedIndex)."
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

(defn- normalized? [v]
  (and (vector? v) (seq v) (every? number? v) (= 1 (reduce + 0 v))))

(defn- dropped-positive-mass?
  "True when claimed preserves the reference's holds marginal but zeroes a
  cell that is positive in the reference: the signature of the old scalar
  reconstruction, not an arbitrary redistribution."
  [claimed reference state-index]
  (and (vector? claimed)
       (= (count claimed) (count reference))
       (every? number? claimed)
       (some (fn [[c r]] (and (pos? r) (zero? c))) (map vector claimed reference))
       (= (marginal state-index claimed) (marginal state-index reference))))

(defn recompute-claim-belief
  "Check decoded's claimed dHanded, before, after and other-residual scalars
  against the belief recomputed from reference's independent D/A/B. Returns
  {:status :ok :prior :posterior :before-marginal :after-marginal
  :observation-index} or {:status :refused :reason .. :detail ..}. Refusals
  are checked in binding order: slot and residual identity, claimed handed D
  (:reconstructed-prior before :wrong-handed-d), before marginal, per-step A,
  per-step B, then the kernel run (:impossible-receipt on zero evidence),
  after marginal, and finally the other-residual scalars."
  [decoded reference]
  (let [trial (:trial decoded)
        receipts (when (map? trial) (:receipts trial))
        residuals (get-in decoded [:before :residuals])
        claims (when (map? trial) (:claims trial))
        {:keys [d-handed A B state-index residual-index slot]} reference]
    (cond
      (not (and (map? decoded) (map? trial)
                (vector? receipts) (= 2 (count receipts))
                (vector? residuals) (seq residuals)
                (vector? claims) (= (count claims) (count residuals))
                (map? (:selected-action decoded))
                (normalized? d-handed)
                (vector? A) (vector? B)
                (vector? state-index) (seq state-index)
                (nat-int? residual-index) (< residual-index (count residuals))
                (integer? (:slot decoded)) (integer? slot)))
      (refusal :incomplete-claim-input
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
      (if (dropped-positive-mass? (:d-handed trial) d-handed state-index)
        (refusal :reconstructed-prior
                 {:claimed (:d-handed trial) :reference d-handed})
        (refusal :wrong-handed-d
                 {:claimed (:d-handed trial) :reference d-handed}))

      (not= (get-in trial [:claims residual-index :before])
            (marginal state-index d-handed))
      (refusal :wrong-before-marginal
               {:claimed (get-in trial [:claims residual-index :before])
                :recomputed (marginal state-index d-handed)})

      (not (and (vector? (:A trial)) (= 2 (count (:A trial)))
                (every? #(= % A) (:A trial))))
      (refusal :wrong-A {:steps (:A trial)})

      (not (and (vector? (:B trial)) (= 2 (count (:B trial)))
                (every? #(= % B) (:B trial))))
      (refusal :wrong-B {:steps (:B trial)})

      :else
      (let [receipt (second receipts)
            o (when (and (map? receipt) (= :said (:tag receipt)))
                (observation-index (:cell receipt)))]
        (if (nil? o)
          (refusal :incomplete-claim-input {:receipt receipt})
          (let [posterior (belief/exact-belief-update A B o d-handed)]
            (cond
              (nil? posterior)
              (refusal :impossible-receipt {:observation-index o
                                            :cell (:cell receipt)})

              (not= (get-in trial [:claims residual-index :after])
                    (marginal state-index posterior))
              (refusal :wrong-after-marginal
                       {:claimed (get-in trial [:claims residual-index :after])
                        :recomputed (marginal state-index posterior)})

              (not (every? (fn [[i c]]
                             (or (= i residual-index) (= (:before c) (:after c))))
                           (map-indexed vector claims)))
              (refusal :changed-other-residual
                       {:claims claims :residual-index residual-index})

              :else
              {:status :ok
               :prior d-handed
               :posterior posterior
               :before-marginal (marginal state-index d-handed)
               :after-marginal (marginal state-index posterior)
               :observation-index o})))))))
