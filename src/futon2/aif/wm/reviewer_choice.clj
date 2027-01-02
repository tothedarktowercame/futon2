(ns futon2.aif.wm.reviewer-choice
  "LifecycleTrustChoice at 7c29efa5d3. Read the guarded agreement as a
   rational thousandth. Test the fault mark on the unguarded enclosure."
  (:require [futon2.aif.generic.transcendental :as real]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.plan-typing-choice :as plan]
            [futon2.aif.wm.reviewer-table :as table]
            [futon2.aif.wm.reviewer-trust :as trust]))

(def fresh-approval-floor 4/5)
(def fault-mark 14/25)
(def ^:private guard-fuel 24)

;; Provisional grid for the click, as in LifecycleTrustChoice.readingDenominator.
(def reading-denominator 1000)
(def ^:private reading-refinement-fuel 48)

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

(defn- normalise-odds [odds]
  {:pre []}
  (/ odds (+' odds 1)))

(defn- refined-agreement-point [z fuel]
  {:pre []}
  (let [log-base (real/ln-interval fuel 9)]
    (if (:status log-base)
      log-base
      (let [odds (real/exp-of-interval fuel (real/signed-product (point z) log-base))]
        (if (:status odds)
          odds
          {:lo (normalise-odds (:lo odds))
           :hi (normalise-odds (:hi odds))})))))

(defn- agreement-point [z fuel]
  {:pre [(exact? z)]}
  (let [k (*' 2 z)]
    (if (integer? k)
      ;; 9^z = 3^(2z). Evaluate rational powers exactly when 2z is integral.
      (let [power (power-of-three (if (neg? k) (-' k) k))
            odds (if (neg? k) (/ 1 power) power)]
        (point (normalise-odds odds)))
      (if (nil? fuel)
        (trust/tempered table/seed z true true
                        {:exponent-bound (if (neg? z) (-' z) z)})
        (refined-agreement-point z fuel)))))

(defn- agreement-enclosure [z fuel]
  {:pre [(enclosure? z)]}
  (let [lower (agreement-point (:lo z) fuel)]
    (if (or (:status lower) (= (:lo z) (:hi z)))
      lower
      (let [upper (agreement-point (:hi z) fuel)]
        (if (:status upper) upper {:lo (:lo lower) :hi (:hi upper)})))))

(defn agreement
  "LifecycleReviewerTrust.agreement. Its monotonicity orders the endpoints."
  [z]
  {:pre []}
  (if (enclosure? z)
    (agreement-enclosure z nil)
    (refusal :invalid-trust)))

(defn- guarded-agreement [z fuel]
  {:pre []}
  (if (not (enclosure? z))
    (refusal :invalid-trust)
    (let [guard (guard-precision)]
      (cond
        (:status guard) guard
        (<= (:hi z) (:lo guard)) (point fresh-approval-floor)
        :else
        (let [raw (agreement-enclosure z fuel)]
          (if (:status raw)
            raw
            {:lo (max fresh-approval-floor (:lo raw))
             :hi (max fresh-approval-floor (:hi raw))}))))))

(defn agreement-at
  "LifecycleTrustChoice.freshFloor and guardAtThreshold. Monotonicity gives
   agreement(max guard z) = max fresh-approval-floor (agreement z)."
  [z]
  {:pre []}
  (guarded-agreement z nil))

(defn- grid-index [agreement]
  {:pre [(table/chance? agreement)]}
  ;; The bounded product is nonnegative, so truncation gives the floor.
  (quot (*' agreement reading-denominator) 1))

(defn- grid-reading [bounds]
  {:pre []}
  (let [lo (grid-index (:lo bounds))
        hi (grid-index (:hi bounds))]
    (when (= lo hi) (/ lo reading-denominator))))

(defn read-agreement
  "LifecycleTrustChoice.readAgreement. Certify the same floor at both ends.
   Refine numerical evaluation once without changing the saved trust bounds."
  [z]
  {:pre []}
  (let [bounds (agreement-at z)]
    (if (:status bounds)
      bounds
      (or (grid-reading bounds)
          (let [tight (guarded-agreement z reading-refinement-fuel)]
            (if (:status tight)
              tight
              (or (grid-reading tight)
                  (assoc (refusal :reading-straddled) :bounds tight))))))))

(defn approval
  "LifecycleTrustChoice.approval. Preserve the shared agreement in both states."
  [z b]
  {:pre []}
  (cond
    (not (enclosure? z)) (refusal :invalid-trust)
    (not (table/chance? b)) (refusal :invalid-typing-belief)
    (= b 1/2) 1/2
    :else (let [g (read-agreement z)]
            (if (:status g) g (+' (*' b g) (*' (-' 1 b) (-' 1 g)))))))

(defn chance
  "LifecycleTrustChoice.chanceReads. Applies equally to a row's request
   and to a named fit on that row. Fill and split questions are separate."
  [z b]
  {:pre []}
  (let [q (approval z b)]
    (if (:status q) q (*' (plan/pass 1/2) q))))

(defn posterior
  "LifecycleTrustChoice.freshPosterior. A symmetric review from a half
   returns agreement after approval and one minus agreement after refusal."
  [z verdict]
  {:pre []}
  (if (not (table/verdict? verdict))
    (refusal :invalid-verdict)
    (let [g (read-agreement z)]
      (if (or (:status g) (= :adequate verdict)) g (-' 1 g)))))

(defn review-law
  "LifecycleTrustChoice.wholeChances. The adequate probability in each
   state, or nil at exact trust one where the plan uses today's channel."
  [z]
  {:pre []}
  (let [g (read-agreement z)]
    (cond
      (:status g) g
      (and (= (:lo z) 1) (= (:hi z) 1)) nil
      :else {true g false (-' 1 g)})))

(defn installs?
  "LifecycleTrustChoice.install. Compare the exact posterior with the threshold."
  [z verdict]
  {:pre []}
  (let [b (posterior z verdict)]
    (if (:status b) b (<= (get-in step/provisional [:threshold :value]) b))))

(defn marked?
  "LifecycleTrustChoice.atMark, on the saved unguarded trust."
  [z]
  {:pre []}
  (let [a (agreement z)]
    (cond
      (:status a) a
      (<= (:hi a) fault-mark) true
      (< fault-mark (:lo a)) false
      :else (refusal :fault-mark-straddled))))
