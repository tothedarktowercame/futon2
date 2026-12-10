(ns futon2.aif.task-learning
  "Learned A (class-emission counts) and C (ending-class preference counts) at
  the task choice, as pure functions aligned with the Lean modules:

  * `advance-c`       — DarkTower.WarMachine.R20Step.advanceC (:803),
                        Smith, Friston & Whyte 2022 §4 Eqs. 34, 37:
                        c' = ω • c + η • endingDelta(ending).  The Lean
                        `endingDelta` adds nothing for `notYetEvaluated`:
                        that class is not a terminal outcome, so observing it
                        only decays the counts, never raises a cell.
  * `advance-c-trial` — the per-trial form: ω applied ONCE per trial, the
                        observation term summed over the trial's epochs
                        (Da Costa 2020 eq. 21, Parr 2022 B.12, Smith 2022
                        Eq. 34).  `advance-c` is the one-epoch case.
  * `c-preference`    — R20Step.normalizeC / learnedClassPreference (:761):
                        the normalised terminal preference the scorer reads.
  * `accumulate-a`    — DarkTower.WarMachine.DirichletLearning.accumulate (:60),
                        Da Costa et al. 2020 eq. (21) / Parr et al. 2022 B.12:
                        a = a + Σ oτ ⊗ sτ over (observed ending class,
                        predicted terminal state) pairs.
  * `a-likelihood`    — the normalised column A(·|s).
  * `ambiguity`       — DarkTower.WarMachine.PolicyHorizon.stepAmbiguity (:38):
                        Σ_s q(s) · H[A(·|s)].
  * `replay-trials`   — fold a sequence of trials (each a sequence of ending
                        classes) through advance-c-trial from the makeup's
                        κ · c-kit seed (R20Step.initialC).
  * `replay-consumptions` — group the consumption receipts of
                        data/wm-learning/outer-state.edn by a caller-supplied
                        trial-of function and replay-trials the groups.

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

(defn advance-c-trial
  "The per-trial C update: c' = ω • c + η • Σ_{o ∈ endings} onehot(o).

  ω (the forgetting rate) is applied EXACTLY ONCE per trial, however many
  ending classes the trial contains — Smith, Friston & Whyte 2022 Eq. 34
  (refs/smith2022.txt:622,626): d_{trial+1} = ω·d_trial + η·s; and Da Costa
  2020 eq. 21 (refs/dacosta2020.txt:943-950): learning is \"a one-step belief
  update at the end of each trial of observation epochs\".  Parr 2022 B.12
  (refs/parr2022.txt:12693-12706) sums the observation term over the trial's
  epochs.

  :not-yet-evaluated entries add nothing (Lean `endingDelta`: that class is
  not a terminal outcome, Da Costa eq. 8), but the trial still decays once —
  an empty `endings` is a trial with no observed outcome and yields
  ω • c.

  η and ω are read from the makeup's :eta-c / :omega-c; a missing rate throws
  {:kind :missing-rate}.  Repeated terminal endings in one trial accumulate:
  two :focused endings add 2η to the focused cell."
  [makeup c-counts endings]
  (let [eta (rate makeup :eta-c)
        omega (rate makeup :omega-c)
        delta (reduce (fn [d ending]
                        (if (= ending :not-yet-evaluated)
                          d
                          (update d ending (fnil + 0) eta)))
                      {}
                      endings)
        unknown (remove (set ending-classes) (keys delta))]
    (when (seq unknown)
      (throw (ex-info "trial carries an ending class outside the C classes; its count would be lost"
                      {:kind :unknown-ending-class :classes (vec unknown)})))
    (reduce (fn [counts cls]
              (update counts cls
                      (fn [c] (+ (* omega (or c 0)) (get delta cls 0)))))
            c-counts
            ending-classes)))

(defn advance-c
  "The one-epoch trial: `(advance-c-trial makeup c [ending-class])`.

  Lean `R20Step.advanceC` (:803): c' = ω • c + η • endingDelta(ending-class),
  Smith, Friston & Whyte 2022 §4 Eqs. 34, 37.  This is `advance-c-trial`
  specialised to a single observed ending, so ω is applied once and the
  ending adds η to its own cell only.  Lean `endingDelta`:
  :not-yet-evaluated is NOT a terminal outcome and adds nothing; observing it
  performs decay only.

  η and ω are read from the makeup's :eta-c / :omega-c; a missing rate throws
  {:kind :missing-rate}."
  [makeup c-counts ending-class]
  (advance-c-trial makeup c-counts [ending-class]))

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

(defn replay-trials
  "Fold a sequence of trials through `advance-c-trial`, seeded from the
  makeup's κ · c-kit (`initial-c`).  Each trial is a sequence of ending
  classes (the trial's observed epochs, Da Costa eq. 21's \"trial of
  observation epochs\"); ω is applied once per trial.  Exact rationals
  throughout.  Returns the final counts."
  [makeup trials]
  (reduce (fn [counts trial]
            (advance-c-trial makeup counts trial))
          (initial-c makeup)
          trials))

(defn replay-consumptions
  "Fold the consumptions of an outer-state map through `advance-c-trial`,
  seeded from the makeup's κ · c-kit.

  `trial-of` is REQUIRED: a function from a consumption to its trial key.
  Consumptions are grouped by it; trials are ordered by their least
  :click-count-before, epochs within a trial likewise, so the fold is
  deterministic.  There is no default grouping — trial identity is supplied
  by the caller (the R14 trial-identity piece).  Exact rationals throughout.
  Returns the final counts.

  Reads the receipts read-only; this function does not depend on the file —
  pass the parsed outer-state map."
  [makeup outer-state trial-of]
  (let [consumptions (vals (:outer/consumptions outer-state))
        by-trial (group-by trial-of consumptions)
        ordered-trials (->> (vals by-trial)
                            (map (fn [cs] (sort-by :click-count-before cs)))
                            (sort-by (fn [cs]
                                       (reduce min (map :click-count-before cs)))))
        trials (map (fn [cs] (map #(get-in % [:ending :ending-class]) cs))
                    ordered-trials)]
    (replay-trials makeup trials)))
