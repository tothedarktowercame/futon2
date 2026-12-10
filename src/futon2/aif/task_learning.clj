(ns futon2.aif.task-learning
  "Learned A (class-emission counts) and C (ending-class preference counts) at
  the task choice, as pure functions aligned with the Lean modules:

  * `advance-c`       — DarkTower.WarMachine.R20Step.advanceC (:803),
                        Smith, Friston & Whyte 2022 §4 Eqs. 34, 37:
                        c' = ω • c + η • endingDelta(ending).  The Lean
                        `endingDelta` adds nothing for `notYetEvaluated`:
                        that class is not a terminal outcome, so observing it
                        only decays the counts, never raises a cell.
  * `c-preference`    — R20Step.normalizeC / learnedClassPreference (:761):
                        the normalised terminal preference the scorer reads.
  * `accumulate-a`    — DarkTower.WarMachine.DirichletLearning.accumulate (:60),
                        Da Costa et al. 2020 eq. (21) / Parr et al. 2022 B.12:
                        a = a + Σ oτ ⊗ sτ over (observed ending class,
                        predicted terminal state) pairs.
  * `a-likelihood`    — the normalised column A(·|s).
  * `ambiguity`       — DarkTower.WarMachine.PolicyHorizon.stepAmbiguity (:38):
                        Σ_s q(s) · H[A(·|s)].
  * `replay-consumptions` — fold the consumption receipts of
                        data/wm-learning/outer-state.edn through advance-c
                        from the makeup's κ · c-kit seed (R20Step.initialC).

  Counts are exact rationals.  `ambiguity` returns a double because entropy
  is transcendental (as in the Lean, which works over ℝ for this term).

  Representation: counts are nested maps {state {outcome count}} for A, and
  {ending-class count} for C, keyed by the runtime keywords :focused,
  :related, :unrelated, :stop-the-line, :not-yet-evaluated (the Lean
  constructors focused/related/unrelated/stopTheLine/notYetEvaluated).")

(def ending-classes
  "All five runtime ending classes, the Clojure names of the Lean
  CTauClassPreference.EndingClass constructors."
  [:focused :related :unrelated :stop-the-line :not-yet-evaluated])

(defn- rate
  "Read a named learning rate from the makeup.  A missing rate is a defect of
  the makeup, never a default: throws ex-info {:kind :missing-rate}."
  [makeup k]
  (if-let [v (get makeup k)]
    v
    (throw (ex-info (str "makeup is missing " k " — no default rate is supplied")
                    {:kind :missing-rate
                     :rate k
                     :makeup-keys (keys makeup)}))))

;;; ---------------------------------------------------------------------------
;;; C: ending-class preference counts (R20Step.advanceC / normalizeC)
;;; ---------------------------------------------------------------------------

(defn advance-c
  "Lean `R20Step.advanceC` (:803): c' = ω • c + η • endingDelta(ending-class).

  η and ω are read from the makeup's :eta-c / :omega-c (Smith, Friston &
  Whyte 2022 §4 Eqs. 34, 37); a missing rate throws {:kind :missing-rate}.

  Lean `endingDelta`: `c ending + if observed = ending ∧
  ending ≠ .notYetEvaluated then 1 else 0` — i.e. :not-yet-evaluated is NOT a
  terminal outcome and adds nothing; observing it performs decay only."
  [makeup c-counts ending-class]
  (let [eta (rate makeup :eta-c)
        omega (rate makeup :omega-c)]
    (reduce (fn [counts cls]
              (update counts cls
                      (fn [c]
                        (+ (* omega (or c 0))
                           (if (and (= cls ending-class)
                                    (not= cls :not-yet-evaluated))
                             eta 0)))))
            c-counts
            ending-classes)))

(defn c-preference
  "Lean `R20Step.normalizeC`: the normalised terminal preference the scorer
  reads, `c ending / Σ c`.  Zero total mass throws (a preference over nothing
  is not a preference)."
  [c-counts]
  (let [total (reduce + 0 (vals c-counts))]
    (when (zero? total)
      (throw (ex-info "c-counts have zero total mass; cannot normalise"
                      {:kind :zero-total :c-counts c-counts})))
    (into {}
          (map (fn [[cls c]] [cls (/ c total)]))
          c-counts)))

;;; ---------------------------------------------------------------------------
;;; A: class-emission counts (DirichletLearning.accumulate)
;;; ---------------------------------------------------------------------------

(defn accumulate-a
  "Lean `DirichletLearning.accumulate` (:60), Da Costa et al. 2020 eq. (21):
  a = a + Στ oτ ⊗ sτ.

  `a-counts` is a nested map {state {outcome count}} (one concentration per
  (outcome, state) pair).  `pairs` is a sequence of maps {:ending-class o,
  :terminal-state s, (optional :weight w)}: the observed ending class and the
  predicted terminal state it is paired against.  Each pair adds w
  (default 1) to exactly its own cell — the Clojure reading of Lean
  `machineAppendRaisesItsOwnCell` / `machineAppendMovesNoOtherCell`."
  [a-counts pairs]
  (reduce (fn [counts {:keys [ending-class terminal-state weight]
                       :or {weight 1}}]
            (update-in counts [terminal-state ending-class]
                       (fn [c] (+ (or c 0) weight))))
          a-counts
          pairs))

(defn a-likelihood
  "The normalised column A(·|s): per-outcome probability of an ending class
  given `state`, from the learned counts.  A state with no observations
  throws {:kind :unseen-state}."
  [a-counts state]
  (let [column (get a-counts state)
        total (reduce + 0 (vals column))]
    (when (zero? total)
      (throw (ex-info (str "no A-counts for state " state)
                      {:kind :unseen-state :state state})))
    (into {}
          (map (fn [[cls c]] [cls (/ c total)]))
          column)))

(defn ambiguity
  "Lean `PolicyHorizon.stepAmbiguity` (:38): Σ_s q(s) · H[A(·|s)], where
  H[A(·|s)] = −Σ_o A(o|s) ln A(o|s) (PolicyHorizon.rowEntropy :29).

  `q` is a map {state probability}; zero-probability outcomes contribute 0
  (the limit of x·ln x).  Returns a double: entropy is transcendental."
  [a-counts q]
  (reduce-kv (fn [acc state p]
               (let [column (a-likelihood a-counts state)
                     h (reduce-kv (fn [acc2 _cls po]
                                    (if (pos? po)
                                      (- acc2 (* (double po) (Math/log (double po))))
                                      acc2))
                                  0.0
                                  column)]
                 (+ acc (* (double p) h))))
             0.0
             q))

;;; ---------------------------------------------------------------------------
;;; Replay of the recorded consumptions
;;; ---------------------------------------------------------------------------

(defn initial-c
  "Lean `R20Step.initialC`: κ · c-kit, the seed preference counts from the
  makeup.  Missing :kappa or :c-kit is a makeup defect ({:kind :missing-rate})."
  [makeup]
  (let [kappa (rate makeup :kappa)
        kit (rate makeup :c-kit)]
    (into {}
          (map (fn [[cls v]] [cls (* kappa v)]))
          kit)))

(defn replay-consumptions
  "Fold the consumptions of an outer-state map through `advance-c`, seeded
  from the makeup's κ · c-kit.  Consumptions are ordered by :click-count-before
  so the fold is deterministic; each contributes its `:ending :ending-class`.
  Exact rationals throughout.  Returns the final counts.

  Reads the receipts read-only; this function does not depend on the file —
  pass the parsed outer-state map."
  [makeup outer-state]
  (let [consumptions (sort-by :click-count-before
                              (vals (:outer/consumptions outer-state)))]
    (reduce (fn [counts consumption]
              (advance-c makeup counts
                         (get-in consumption [:ending :ending-class])))
            (initial-c makeup)
            consumptions)))
