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
  * `c-preference`    — the terminal preference the scorer reads from the
                        counts: softmax(ψ(c + 1/32)), SPM spm_MDP_VB_X.m
                        :365, :382 (R19 C-a; it replaced the plain c/Σc of
                        R20Step.normalizeC / learnedClassPreference (:761)).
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

(defn require-e-rates
  "The three E rates the E fold (advance-e-trial) and ln E (ln-e,
  ln-e-normalised) read: :eta-e and :omega-e for the per-trial update,
  :e-seed for the uniform Dirichlet prior of an uncounted id.  Throws
  {:kind :missing-rate} naming the first absent key; there is no default.
  Returns the makeup."
  [makeup]
  (rate makeup :eta-e)
  (rate makeup :omega-e)
  (rate makeup :e-seed)
  makeup)

(defn digamma
  "The digamma function ψ(x) = d/dx ln Γ(x), for x > 0.

  Recurrence ψ(x+1) = ψ(x) + 1/x shifts the argument up to ≥ 20, then the
  asymptotic expansion ψ(x) = ln x − 1/(2x) − 1/(12x²) + 1/(120x⁴)
  − 1/(252x⁶) + O(1/x⁸) (Abramowitz & Stegun 6.3.18, 6.4.10).  Tested
  against ψ(1) = −γ = −0.5772156649…, ψ(2) = 1 − γ = 0.4227843351…,
  ψ(1/2) = −γ − 2 ln 2 = −1.9635100260… to 1e-9 (task-learning-test) and
  ψ(1), ψ(1/2), ψ(10) to 1e-12 (c-rule-spm-test).  The first dropped term,
  1/(240x⁸), is below 2e-13 at x = 20 (it was 2.4e-10 at the earlier
  threshold 8, too coarse for the 1e-12 check).  Read by the E fold and by
  c-preference.  Returns a double."
  [x]
  (when-not (and (number? x) (pos? (double x)))
    (throw (ex-info "digamma requires a positive argument"
                    {:kind :non-positive-digamma-argument :x x})))
  (loop [x (double x) acc 0.0]
    (if (>= x 20.0)
      (let [inv (/ 1.0 x)
            inv2 (* inv inv)]
        (+ acc (Math/log x) (* -0.5 inv)
           (* inv2 (+ (/ -1.0 12.0)
                      (* inv2 (+ (/ 1.0 120.0)
                                 (* inv2 (/ -1.0 252.0))))))))
      (recur (inc x) (- acc (/ 1.0 x))))))

;;; ---------------------------------------------------------------------------
;;; C: ending-class preference counts (R20Step.advanceC / normalizeC)
;;; ---------------------------------------------------------------------------

(defn advance-c-trial
  "The per-trial C update: c' = ω • c + η • Σ_{o ∈ endings} [c_o > 0] onehot(o).

  The mask [c_o > 0] follows SPM spm_MDP_VB_X.m:1146-1159
  (refs-external/spm/toolbox/DEM): `dc = dc.*(MDP(m).c{g} > 0)` before
  `c = c + dc*eta`.  An ending adds η to its class only where that class's
  count before this trial is positive; a class seeded at 0 (or absent from
  c-counts) never accumulates, however often it is observed.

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
  {:kind :missing-rate}.  ω is a makeup field, not SPM's: SPM has no
  forgetting term for c (there is no ω in spm_MDP_VB_X.m), and the makeup
  decides it (1 since R19, no forgetting).  Repeated terminal endings in one
  trial accumulate: two :focused endings add 2η to the focused cell, when
  that cell is positive."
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
                      (fn [c]
                        (let [c (or c 0)]
                          (+ (* omega c)
                             (if (pos? c) (get delta cls 0) 0))))))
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
  "The terminal preference the scorer reads from the counts:
  softmax(ψ(c + 1/32)) over the classes of `c-counts`, ψ the digamma function.

  SPM spm_MDP_VB_X.m:365 `C = spm_psi(c + 1/32)` and :382
  `C = spm_log(spm_softmax(C))`: ψ(c_o) - ψ(Σc) is E[ln C_o] under Dir(c),
  the expected log preference, which ln(c_o / Σc) is not; softmax
  renormalises it (the ψ(Σc) term cancels).  The 1/32 keeps a zero count's
  preference finite and positive.  This returns the probabilities; the
  scorer takes their log.  Zero total mass throws (a preference over nothing
  is not a preference)."
  [c-counts]
  (let [total (reduce + 0 (vals c-counts))]
    (when (zero? total)
      (throw (ex-info "c-counts have zero total mass; cannot normalise"
                      {:kind :zero-total :c-counts c-counts})))
    (let [log-c (into {} (map (fn [[cls c]] [cls (digamma (+ c 1/32))])) c-counts)
          top (apply max (vals log-c))
          w (into {} (map (fn [[cls l]] [cls (Math/exp (- l top))])) log-c)
          z (reduce + 0.0 (vals w))]
      (into {} (map (fn [[cls v]] [cls (/ v z)])) w))))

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
;;; Learned A: seed, per-trial update, composed emission
;;; ---------------------------------------------------------------------------

(def terminal-classes
  "The four terminal ending classes — the output classes of
  `observation-model/class-of-state` at the horizon, and the state columns of
  the learned A.  `:not-yet-evaluated` is NOT among them: it is the
  pre-horizon emission, not a terminal outcome (Lean `endingDelta` adds
  nothing for it).  The `:ending/`-namespaced form is what class-of-state
  returns before the horizon; `emit-learned` passes it through unchanged."
  [:focused :related :unrelated :stop-the-line])

(defn initial-a
  "The seed A counts: a0(ĉ, o) = :a-kappa * [o = ĉ] + :a-seed over the 16
  (state, outcome) cells — the prior concentration is the designed one-hot
  class emission at a confidence (Smith, Friston & Whyte 2022 §4,
  refs/smith2022.txt:706,717 `a = 100 * A` to pin an emission; Lean mirror
  `R20Step.Makeup.initialA m s o = aKappa * (if s = o then 1 else 0) + aSeed`,
  mathlib4 DarkTower/WarMachine/R20Step.lean).

  The :a-seed floor keeps every cell above 0: SPM spm_MDP_VB_X.m:1127's
  learning mask `da.*(a>0)` makes a zero cell permanently zero, and we have
  no structural zero to assert — q over endings cannot be a point mass and F
  is finite from the first trial.  The diagonal minus off-diagonal equals
  :a-kappa (Lean `initialA_diag_sub_off`).

  A missing :a-kappa or :a-seed throws {:kind :missing-rate}; a non-positive
  or non-numeric value throws {:kind :invalid-rate} (a zero seed would
  recreate the point-mass likelihood this piece exists to remove)."
  [makeup]
  (let [kappa (rate makeup :a-kappa)
        seed (rate makeup :a-seed)]
    (when-not (and (number? kappa) (pos? (double kappa)))
      (throw (ex-info "makeup :a-kappa must be a positive number"
                      {:kind :invalid-rate :rate :a-kappa :value kappa})))
    (when-not (and (number? seed) (pos? (double seed)))
      (throw (ex-info "makeup :a-seed must be a positive number — a zero cell is permanent under SPM's da.*(a>0) mask"
                      {:kind :invalid-rate :rate :a-seed :value seed})))
    (into {}
          (map (fn [state]
                 [state (into {}
                              (map (fn [outcome]
                                     [outcome (+ seed (if (= outcome state) kappa 0))]))
                              terminal-classes)]))
          terminal-classes)))

(defn advance-a-trial
  "The per-trial A update: a' = ω_a • a + η_a • Σ_{pairs} o ⊗ ĉ.

  `pairs` is a sequence of maps {:predicted ĉ, :ending-class o}: ĉ is the
  predicted terminal class (the one-hot class-of-state output at prediction
  time, the state column), o the observed ending class.  The observation sum
  is `accumulate-a` (DirichletLearning.accumulate, Da Costa 2020 eq. 21)
  over the pairs with weight η_a.

  ω_a (Smith, Friston & Whyte 2022 Eq. 34, refs/smith2022.txt:622,626) is
  applied EXACTLY ONCE per trial, however many pairs the trial carries — the
  same reading as `advance-c-trial`.  SPM has no forgetting on a
  (spm_MDP_VB_X.m:1120-1130); ω_a = 1 is no forgetting.

  A :predicted or :ending-class outside the four terminal classes — including
  :ending/not-yet-evaluated — throws {:kind :unknown-ending-class}: a
  pre-horizon emission is not a trial outcome and its count must never enter
  a terminal column.  Missing :eta-a / :omega-a throws {:kind :missing-rate}.

  A pair may carry :weight w (default 1): a finite number in [0,1] that η_a
  multiplies — SPM learns a from o ⊗ X with X the state posterior
  (spm_MDP_VB_X.m:1120-1130), so a non-point q(ĉ) contributes q(ĉ)-weighted
  counts, one pair per (ĉ, q) cell.  Any other :weight — non-number,
  non-finite, outside [0,1] — throws {:kind :invalid-weight}."
  [makeup a-counts pairs]
  (let [eta (rate makeup :eta-a)
        omega (rate makeup :omega-a)
        terminal (set terminal-classes)
        bad (remove (fn [{:keys [predicted ending-class]}]
                      (and (contains? terminal predicted)
                           (contains? terminal ending-class)))
                    pairs)]
    (when (seq bad)
      (throw (ex-info "trial pair carries a class outside the four terminal classes; a non-terminal emission must never enter a learned-A count"
                      {:kind :unknown-ending-class :pairs (vec bad)})))
    (let [bad-weight (remove (fn [{:keys [weight] :or {weight 1}}]
                               (and (number? weight)
                                    (Double/isFinite (double weight))
                                    (<= 0 (double weight) 1)))
                             pairs)]
      (when (seq bad-weight)
        (throw (ex-info "trial pair carries a :weight outside the finite numbers in [0,1]; a q mass is a probability"
                        {:kind :invalid-weight :pairs (vec bad-weight)}))))
    (let [delta (accumulate-a {}
                              (map (fn [{:keys [predicted ending-class weight]
                                         :or {weight 1}}]
                                     {:terminal-state predicted
                                      :ending-class ending-class
                                      :weight (* eta weight)})
                                   pairs))
          cells (into #{}
                      (mapcat (fn [[s col]]
                                (map (fn [[o _]] [s o]) col)))
                      (concat a-counts delta))]
      (reduce (fn [counts [state outcome]]
                (assoc-in counts [state outcome]
                          (+ (* omega (get-in a-counts [state outcome] 0))
                             (get-in delta [state outcome] 0))))
              {}
              cells))))

(defn emit-learned
  "The composed emission: p(o) = Σ_ĉ onehot(ĉ) · A(o|ĉ), where A is the
  normalised learned counts (`a-likelihood`, SPM spm_MDP_VB_X.m:280
  A = spm_norm(a)).

  `onehot` is what `observation-model/class-of-state` returns.  At the
  horizon it is a point mass on one terminal class, so the result is that
  column of the learned A — a distribution over the four terminal classes
  summing to 1, with no zero entry while the seed was positive (so −ln q is
  finite for every class).  A mixed distribution over terminal classes mixes
  the columns.

  `{:ending/not-yet-evaluated 1}` (the pre-horizon emission) is returned
  UNCHANGED: it is not a terminal class and composes with nothing.  Any
  other key outside the four terminal classes throws
  {:kind :unknown-ending-class}."
  [a-counts onehot]
  (if (= onehot {:ending/not-yet-evaluated 1})
    onehot
    (let [terminal (set terminal-classes)
          unknown (remove terminal (keys onehot))]
      (when (seq unknown)
        (throw (ex-info "emission carries a key outside the four terminal classes"
                        {:kind :unknown-ending-class :keys (vec unknown)})))
      (reduce-kv (fn [dist state p]
                   (reduce-kv (fn [d outcome po]
                                (update d outcome (fnil + 0) (* p po)))
                              dist
                              (a-likelihood a-counts state)))
                 {}
                 onehot))))

;;; ---------------------------------------------------------------------------
;;; E: habit prior over policies (Parr 2022 B.12, e = e + π)
;;; ---------------------------------------------------------------------------

(defn- valid-posterior?
  "A trial posterior is a map {policy-id π} whose values are finite numbers
  in [0,1] summing to 1 within 1e-9 (a categorical distribution over the
  rival policies, Parr 2022 B.7 Q(π) = Cat(π))."
  [posterior]
  (and (map? posterior)
       (every? (fn [[_ pi]] (and (number? pi)
                                 (let [p (double pi)]
                                   (and (Double/isFinite p)
                                        (<= 0.0 p 1.0)))))
               posterior)
       (< (Math/abs (- 1.0 (double (reduce + 0 (vals posterior))))) 1e-9)))

(defn- e-count
  "The count for one policy id: its entry in e-counts, or the makeup's
  :e-seed when the id has never been counted — the uniform Dirichlet prior
  Sajid 2021 Algorithm 1 initialises from (refs/sajid2021.txt:294-310).
  A missing :e-seed is a makeup defect ({:kind :missing-rate})."
  [makeup e-counts id]
  (if (contains? e-counts id)
    (get e-counts id)
    (rate makeup :e-seed)))

(defn advance-e-trial
  "The per-trial E update: e' = ω_e • e + η_e • π_T, where π_T is the policy
  posterior at the END of the trial, added once.  SPM spm_MDP_VB_X.m:1174
  (refs-external): `MDP(m).e = MDP(m).e + eta*u{m}(:,T)` -- the posterior at
  the last epoch T, not a sum over epochs; Parr 2022 B.12
  (refs/parr2022.txt:12693-12706) e = e + π; Da Costa 2020 eq. 21
  (refs/dacosta2020.txt:943-950) one update at the end of each trial; Smith,
  Friston & Whyte 2022 Eq. 34 (refs/smith2022.txt:622,626) for η and ω, ω
  once per trial.  (The first build summed π over the trial's epochs, which
  adds T units of mass per trial; corrected in review, claude-11.)

  `pi-final` is a map {policy-id π} as in the :terms of
  `futon2.aif.task-posterior/posterior` at the trial's last click.  A
  posterior whose values are not finite numbers in [0,1], or that does not
  sum to 1 within 1e-9, is refused ({:kind :invalid-posterior}).

  A policy id absent from e-counts starts at the makeup's :e-seed count --
  the uniform Dirichlet prior Sajid 2021 Algorithm 1 initialises from
  (refs/sajid2021.txt:294-310).  Rates come from the makeup's :eta-e and
  :omega-e (and the seed from :e-seed); a missing rate throws
  {:kind :missing-rate}.  Counts are exact when the inputs are rational."
  [makeup e-counts pi-final]
  (when-not (valid-posterior? pi-final)
    (throw (ex-info "trial posterior is not a categorical distribution over policies"
                    {:kind :invalid-posterior :posterior pi-final})))
  (let [eta (rate makeup :eta-e)
        omega (rate makeup :omega-e)
        seeded (reduce (fn [c id]
                         (if (contains? c id) c (assoc c id (rate makeup :e-seed))))
                       e-counts
                       (keys pi-final))]
    (reduce-kv (fn [counts id e]
                 (assoc counts id (+ (* omega e) (* eta (get pi-final id 0)))))
               {}
               seeded)))

(defn ln-e
  "The expected log habit for the candidate ids, E_Q[ln E_i] = ψ(e_i) − ψ(Σe)
  — Parr 2022 B.10 (refs/parr2022.txt:12677-12681), the expectation of the
  log of a Dirichlet-distributed variable under the current counts.

  An id with no count uses the makeup's :e-seed (the uniform prior, as in
  `advance-e-trial`).  Returns {id double}."
  [makeup e-counts ids]
  (let [counts (map #(e-count makeup e-counts %) ids)
        ;; The total runs over IDS only -- the policies of this choice.
        ;; Counts kept for a policy id that is not among IDS (a class not
        ;; on today's menu) are not part of this E (claude-32, 2026-12-10).
        seeded-total (reduce + 0 counts)
        psi-total (digamma seeded-total)]
    (into {}
          (map (fn [id c] [id (- (digamma c) psi-total)])
               ids
               counts))))

(defn ln-e-normalised
  "ln(e_i / Σ e): the log of the point habit vector E = e / Σe.

  This is the ln E that Parr 2022 B.7 and B.9 use: π₀ = σ(lnE − G) and
  π = σ(lnE − F − G) (refs/parr2022.txt:12642-12656), where \\\"E is a vector
  of fixed beliefs about policies\\\" — a categorical probability vector, so
  its log is ln of the normalised counts.  The digamma form E_Q[ln E]
  (`ln-e`, B.10) is instead what the free-energy gradient ∇E[ln D]F consumes
  when the Dirichlet parameter itself is uncertain (B.11, the learning
  update).  An id with no count uses the makeup's :e-seed.  Returns
  {id double}."
  [makeup e-counts ids]
  (let [counts (map #(e-count makeup e-counts %) ids)
        ;; Normalised over IDS only, the policy set this choice's pi runs
        ;; over; counts for ids absent from IDS do not enter (claude-32,
        ;; 2026-12-10).
        seeded-total (reduce + 0 counts)]
    (into {}
          (map (fn [id c] [id (Math/log (/ (double c) (double seeded-total)))])
               ids
               counts))))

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
