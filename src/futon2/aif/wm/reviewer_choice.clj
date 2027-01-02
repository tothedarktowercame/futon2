(ns futon2.aif.wm.reviewer-choice
  "LifecycleTrustChoice at ddf64c9314. Read guarded review probabilities
   from an enclosure of saved trust, and test the fault mark on its own trust."
  (:require [futon2.aif.generic.transcendental :as real]
            [futon2.aif.wm.plan-typing-choice :as plan]
            [futon2.aif.wm.reviewer-table :as table]
            [futon2.aif.wm.reviewer-trust :as trust]))

(def fresh-approval-floor 4/5)
(def fault-mark 14/25)
(def ^:private guard-fuel 24)

(defn- refusal [reason]
  {:pre []}
  {:status :refused :reason reason})

(defn- point [value]
  {:pre []}
  {:lo value :hi value})

(defn- exact? [value]
  {:pre []}
  (or (integer? value) (ratio? value)))

(defn- enclosure? [z]
  {:pre []}
  (and (map? z) (not (record? z)) (not (sorted? z))
       (exact? (:lo z)) (exact? (:hi z)) (<= (:lo z) (:hi z))))

(defn- one-minus [probability]
  {:pre []}
  {:lo (-' 1 (:hi probability)) :hi (-' 1 (:lo probability))})

(defn guard-precision
  "LifecycleTrustChoice.guardPrecision. Divide two positive log enclosures."
  []
  {:pre []}
  (let [odds (/ fresh-approval-floor (-' 1 fresh-approval-floor))
        threshold (real/ln-interval guard-fuel odds)
        base (real/ln-interval guard-fuel 9)]
    (cond
      (:status threshold) threshold
      (:status base) base
      :else {:lo (/ (:lo threshold) (:hi base))
             :hi (/ (:hi threshold) (:lo base))})))

(defn effective
  "LifecycleTrustChoice.effective. Max is increasing in both arguments."
  [z]
  {:pre []}
  (if (not (enclosure? z))
    (refusal :invalid-trust)
    (let [guard (guard-precision)]
      (if (:status guard)
        guard
        {:lo (max (:lo guard) (:lo z)) :hi (max (:hi guard) (:hi z))}))))

(defn- power-of-three [exponent]
  {:pre [(integer? exponent) (<= 0 exponent)]}
  ^{:decreases exponent}
  (loop [exponent exponent base 3 result 1]
    (cond
      (= 0 exponent) result
      (= 1 exponent) (*' result base)
      :else (recur (quot exponent 2) (*' base base)
                   (if (odd? exponent) (*' result base) result)))))

(defn- agreement-point [z]
  {:pre [(exact? z)]}
  (let [k (*' 2 z)]
    (if (integer? k)
      ;; 9^z = 3^(2z). Evaluate rational powers exactly when 2z is integral.
      (let [power (power-of-three (if (neg? k) (-' k) k))
            odds (if (neg? k) (/ 1 power) power)]
        (point (/ odds (+' odds 1))))
      (trust/tempered table/seed z true true
                      {:exponent-bound (if (neg? z) (-' z) z)}))))

(defn agreement
  "LifecycleReviewerTrust.agreement. Its monotonicity orders the endpoints."
  [z]
  {:pre []}
  (if (not (enclosure? z))
    (refusal :invalid-trust)
    (let [lower (agreement-point (:lo z))]
      (if (or (:status lower) (= (:lo z) (:hi z)))
        lower
        (let [upper (agreement-point (:hi z))]
          (if (:status upper) upper {:lo (:lo lower) :hi (:hi upper)}))))))

(defn agreement-at
  "LifecycleTrustChoice.freshFloor and guardAtThreshold. Monotonicity gives
   agreement(max guard z) = max fresh-approval-floor (agreement z)."
  [z]
  {:pre []}
  (if (not (enclosure? z))
    (refusal :invalid-trust)
    (let [guard (guard-precision)]
      (cond
        (:status guard) guard
        (<= (:hi z) (:lo guard)) (point fresh-approval-floor)
        :else
        (let [raw (agreement z)]
          (if (:status raw)
            raw
            {:lo (max fresh-approval-floor (:lo raw))
             :hi (max fresh-approval-floor (:hi raw))}))))))

(defn- approval-at [g b]
  {:pre []}
  ;; b*g + (1-b)*(1-g), evaluated as a single affine function of g.
  (+' (-' 1 b) (*' (-' (*' 2 b) 1) g)))

(defn approval
  "LifecycleTrustChoice.approval. Preserve the shared agreement in both states."
  [z b]
  {:pre []}
  (cond
    (not (enclosure? z)) (refusal :invalid-trust)
    (not (table/chance? b)) (refusal :invalid-typing-belief)
    (= b 1/2) (point 1/2)
    :else (let [g (agreement-at z)]
            (if (:status g)
              g
              (let [x (approval-at (:lo g) b)
                    y (approval-at (:hi g) b)]
                {:lo (min x y) :hi (max x y)})))))

(defn chance
  "LifecycleTrustChoice.chanceReads. Applies equally to a row's request
   and to a named fit on that row. Fill and split questions are separate."
  [z b]
  {:pre []}
  (let [q (approval z b)]
    (if (:status q) q (real/scale-interval (plan/pass 1/2) q))))

(defn posterior
  "LifecycleTrustChoice.freshPosterior. A symmetric review from a half
   returns agreement after approval and one minus agreement after refusal."
  [z verdict]
  {:pre []}
  (if (not (table/verdict? verdict))
    (refusal :invalid-verdict)
    (let [g (agreement-at z)]
      (if (or (:status g) (= :adequate verdict)) g (one-minus g)))))

(defn review-law
  "LifecycleTrustChoice.reviewLawReads. Each state's second mass is one
   minus its first. The boxes enclose a complementary pair, not two
   independently variable masses."
  [z]
  {:pre []}
  (let [g (agreement-at z)]
    (if (:status g)
      g
      (let [other (one-minus g)]
        {true {:adequate g :inadequate other}
         false {:adequate other :inadequate g}}))))

(defn installs?
  "LifecycleTrustChoice.install. A threshold overlap is undecided."
  [z verdict]
  {:pre []}
  (let [b (posterior z verdict)]
    (cond
      (:status b) b
      (<= fresh-approval-floor (:lo b)) true
      (< (:hi b) fresh-approval-floor) false
      :else (refusal :install-threshold-straddled))))

(defn marked?
  "LifecycleTrustChoice.faultMark, on the saved unguarded trust."
  [z]
  {:pre []}
  (let [a (agreement z)]
    (cond
      (:status a) a
      (<= (:hi a) fault-mark) true
      (< fault-mark (:lo a)) false
      :else (refusal :fault-mark-straddled))))
