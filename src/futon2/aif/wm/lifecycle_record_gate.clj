(ns futon2.aif.wm.lifecycle-record-gate
  "BUILD-3: admit a recorded step-zero selected action from its own capped
   mass boxes. One offline gate for lower and upper row projections; no box
   producer, no validity checker, no engine contact.

   Tolerance authority: mathlib4 934c682279,
   DarkTower/AIF/OutsideKindRecordTol.lean:424-448 — deltaMax = 2^-20,
   validCapped_checker_iff uses epsilon = 3*delta, over_cap_refused refuses
   delta > deltaMax. The cap is separate from ValidWithin; record validity
   is outside this gate's scope (:validity :not-checked — no caller flag is
   read as proof).

   Box certification follows ActionBoxes/Dominates/UniqueWinner/ExactTie/
   Certified at OutsideKindRecordTol.lean:455-483: ordered intervals per
   indexed action; all-weights-zero requires zero boxes and certifies the
   first index (Certified.zero); a unique dominator wins (Certified.selected);
   an exact point tie certifies the first tied index (Certified.tied);
   anything else certifies no action (Certified.indeterminate), reported
   here as :indeterminate/:nondegenerate-tie, never settled by picking an
   action. Row attachment mirrors EnclosesStepZero / SelectsRecordedZero /
   EnclosesUpperChoice (LifecycleClickRecordTol.lean:153-178) and the
   exact action-index binding of TypedClickRec/ExecutionRec
   (:360-369); the upper enacted-action agreement is TypedStepsRec.chosen
   (LifecycleAnswerRuleRec.lean:34-43). Worker identity is BUILD-4.")

;; Declared record-tolerance cap. Lean: deltaMax = 1/2^20
;; (OutsideKindRecordTol.lean:424 at mathlib4 934c682279). Hard-coded per
;; the BUILD-3 review decision; do not substitute a threshold.
(def ^:private delta-max (/ 1 (bit-shift-left 1 20)))

(defn- exact-rational? [x]
  (or (integer? x) (ratio? x)))

(defn- refused [reason]
  {:status :refused :reason reason})

(defn- dominates?
  "Lean Dominates: hi u <= lo a for every u != a."
  [boxes-by-index a]
  (let [{:keys [lo]} (get boxes-by-index a)]
    (every? (fn [[u {:keys [hi]}]]
              (or (= u a) (<= hi lo)))
            boxes-by-index)))

(defn- certify
  "Certified winner index under the boxes, or :indeterminate when no action
   is certified. Zero-case handled by caller."
  [boxes-by-index]
  (let [dominators (vec (sort (filter #(dominates? boxes-by-index %)
                                      (keys boxes-by-index))))]
    (cond
      (= 1 (count dominators))
      (first dominators)

      ;; ExactTie: multiple dominators whose boxes are one shared point
      ;; (mutual hi<=lo with lo<=hi forces equality; checked explicitly).
      (and (> (count dominators) 1)
           (let [points (map (fn [a] (let [{:keys [lo hi]} (get boxes-by-index a)]
                                       (when (= lo hi) lo)))
                             dominators)]
             (and (every? some? points) (apply = points))))
      (first dominators)

      :else :indeterminate)))

(defn admit-recorded-action
  "Decide whether `row`'s recorded selected action is admissible from its
   attached mass boxes at the declared record cap.

   `row`: {:row-id .. :level (:lower|:upper) :n-actions n :selected i
           :boxes [{:index i :lo .. :hi ..} ..] :boxes-row-id .. :delta ..
           [:epsilon ..] [:enacted ..] [:all-weights-zero true]}
   :n-actions is the number of actions in the model's action list,
   projected by the caller from the model, never derived from :boxes
   (review round 1 ruling). Endpoints, delta and epsilon must be exact
   rationals; delta = 0 is admitted (the cap is an upper bound;
   RationalCheckTrial.lean:486-496 uses 0 <= delta). An upper row must
   carry a non-nil :enacted.

   Returns {:status :admitted :action i :validity :not-checked},
   {:status :indeterminate :reason :nondegenerate-tie}, or
   {:status :refused :reason ..} with reason one of :malformed-row,
   :detached-boxes, :missing-enacted, :over-cap-delta,
   :tolerance-mismatch, :invalid-boxes, :action-row-mismatch."
  [row]
  (try
    (let [{:keys [row-id level selected boxes boxes-row-id delta
                n-actions enacted all-weights-zero]} row]
    (cond
      ;; Shape first, typed: no arithmetic on unvalidated input, no
      ;; exceptions escape the gate.
      (or (not (map? row))
          (not (contains? #{:lower :upper} level))
          (not (pos-int? n-actions))
          (not (vector? boxes))
          (some (fn [b]
                  (or (not (map? b))
                      (not (exact-rational? (:lo b)))
                      (not (exact-rational? (:hi b)))
                      (not (integer? (:index b)))
                      (neg? (:index b))))
                boxes)
          (not (exact-rational? delta))
          (neg? delta))
      (refused :malformed-row)

      ;; Attachment: both identities must be present and equal (nil = nil
      ;; is not attachment), and boxes must cover every action index of
      ;; this row exactly once. Dominance alone never suffices.
      (or (nil? row-id) (nil? boxes-row-id) (not= boxes-row-id row-id))
      (refused :detached-boxes)

      (let [indexed (map :index boxes)
            boxes-by-index (into {} (map (juxt :index identity)) boxes)]
        (or (not= (count boxes) (count boxes-by-index))
            (not= (set (range n-actions)) (set indexed))))
      (refused :detached-boxes)

      ;; Upper row: the enacted choice must be present to compare
      ;; (LifecycleClickRecordTol.lean:367 upperEnacted : some u;
      ;; LifecycleAnswerRuleRec.lean:41-43 chosen : enacted = some u).
      (and (= level :upper) (not (some? enacted)))
      (refused :missing-enacted)

      ;; Tolerance: over_cap_refused — delta above deltaMax is refused even
      ;; when every row predicate still holds. delta = 0 is under the cap.
      (> delta delta-max)
      (refused :over-cap-delta)

      ;; An epsilon the row carries must be exactly 3*delta; key presence,
      ;; not non-nilness, is the claim.
      (and (contains? row :epsilon)
           (let [epsilon (:epsilon row)]
             (or (not (exact-rational? epsilon))
                 (not= epsilon (* 3 delta)))))
      (refused :tolerance-mismatch)

      ;; Ordered endpoints; ActionBoxes.zero_boxes — a zero-weights claim
      ;; forces zero boxes.
      (or (some (fn [{:keys [lo hi]}] (> lo hi)) boxes)
          (and (= true all-weights-zero)
               (some (fn [{:keys [lo hi]}] (not (and (zero? lo) (zero? hi))))
                     boxes)))
      (refused :invalid-boxes)

      :else
      (let [boxes-by-index (into {} (map (juxt :index identity)) boxes)
            winner (if (= true all-weights-zero)
                     ;; Certified.zero: the first index, by index order.
                     0
                     (certify boxes-by-index))]
        (cond
          (= :indeterminate winner)
          {:status :indeterminate :reason :nondegenerate-tie}

          (not= winner selected)
          (refused :action-row-mismatch)

          ;; Upper row: enacted action must agree with the certified upper
          ;; step-zero choice (ExecutionRec.upperEnacted / TypedStepsRec.chosen).
          (and (= level :upper) (some? enacted) (not= enacted winner))
          (refused :action-row-mismatch)

          :else
          {:status :admitted :action winner :validity :not-checked}))))
    (catch Throwable _
      ;; No exceptions escape the gate; anything unanticipated is malformed.
      (refused :malformed-row))))
