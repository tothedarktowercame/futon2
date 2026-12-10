# PLAN-R14: precision over task policies, learned from outcomes

claude-11, 2026-12-09. For Joe to call or change; nothing is built until he does.
Requirement: futon3 `library/aif/policy-precision-commitment-temperature.flexiarg` (10b1646);
p4ng `sec-catalog.tex:377`. Facts: claude-8's discovery
(`~/storage/cascade-live/wm-conformance/pre-click-packets/c8-r14-task-choice-discovery-report.md`),
spot-checked (`outer_state.clj:163-174`, `policy_precision.clj:95, :503`).

## The model at the task choice (what exists)

- Policies pi: the task-selection cascades (stable `:id`/`:digest` across clicks), their chain
  variants (depth 2-3: a chain commits to a sequence of picks over several clicks), and stopping.
  Scored together from one initial belief over one token space; one is enacted. They are rival
  policies over the same outcomes (Friston et al. 2017, sec. 2.1).
- G per policy: risk (KL of predicted ending class from C, 55/35/5/5) + ambiguity (0 here) - novelty
  (`selection-canonical-g/score`). The decision today: unique minimum of G below stopping.
- Outcome o per click: the ending class (focused / related / unrelated / stop-the-line), recorded in
  the run record and in `outer-state.edn` consumptions. It is A's output space.
- Missing: F, pi, pi_0, gamma/beta, E. Nothing reads the observed ending at the next choice
  (`outer-state/next-state` ignores it).

## The build, step by step (each a box when called)

1. **The predicted outcome per policy is kept.** Record q_pi(o) = A . s_pi for every candidate in
   the selection record (today only a trajectory digest). Parr et al. 2022 B.4 needs each policy's
   predicted states; Friston et al. 2017 sec. 2.1: "a separate record of expected states ... for each
   allowable policy".
2. **F per policy from observed outcomes.** At the next choice, for each policy, F_pi = sum over the
   clicks of the current trial of -ln(q_pi(o_tau)) (the accuracy term of Parr B.4 with B
   deterministic, so the complexity term is zero), using the observed ending class o_tau. Every policy is scored on the one observed ending through its own predicted
   states (B.4 has no pruning step; the refs give no passage for dropping policies whose past action
   differs, so none is dropped). Built: futon2 c1061e275 (claude-8), one click; the sum over a trial is open. Existing code: `observation-model :condition` returns -ln p(o).
3. **pi and pi_0.** pi = sigma(ln E - F - gamma G), pi_0 = sigma(ln E - gamma G) over the
   candidate classes (Parr B.7, B.9; Friston eq. 2.7).
4. **beta learned.** beta = beta_prior + (pi - pi_0) . G, iterated as eq. 2.8
   (`policy-precision/converge-beta`, already written); beta carried in the selection record and
   read back through `:previous-selection` as the next beta_prior. Every term recorded per choice.
5. **The choice reads pi.** The task taken is argmax over tasks of the posterior mass of the
   policies whose next task it is (Da Costa eq. 11); abstain when that mass does not discriminate
   (R6). Gamma sets how decisively the best policy wins, so precision changes choices.
6. **E learned.** e = e + pi per trial (Parr B.12), keyed by cascade id; E = normalised e.

## The three questions, answered from the texts (2026-12-10; they were not Joe's)

Joe (2026-12-10): a question brought to him usually means the literature was not read fully.
Each of these is settled by a passage.

- **What is a trial at the task level?** A policy is a sequence of actions over a trial of T
  epochs ("this sequential policy is sampled from ...", Friston et al. 2017 :359-361; Da Costa et
  al. 2020 table, T = "number of timesteps in a trial"); learning happens once at the end of the
  trial (Da Costa eq. 21, :945-953). So a trial is the horizon of the longest policy on the menu:
  the chain depth, 2-3 clicks. F accumulates over the clicks of the trial; e, c, d, a update at its end.
- **Mode of pi or a draw?** Neither, exactly. The action taken is the most likely action under
  the Bayesian model average over policies: u_t = argmax_u sum_pi delta(u, pi_t) Q(pi) (Da Costa
  eq. 11, :685-693). At the task choice this differs from the mode of pi: a single cascade and the
  chain variants that start with it all vote for the same first task. This is deterministic, so
  it keeps the 2026-11-01 strict ruling's form while reading pi (F, E, gamma) instead of G alone.
  Step 5 is restated to this rule; abstention stays where the averaged mass does not discriminate (R6).
- **The `:not-yet-evaluated` endings.** Outcomes enter F only for epochs already observed (Da Costa
  eq. 8: the -o.ln A term is present for tau <= t and absent for tau > t). An ending not yet
  evaluated is not an observation: it adds no term to F and no count to c. It is not a zero and
  not an outcome outside C's support. If it is later evaluated, it enters then.

## Found while reading (not R14, but the same kind of loss)

- `outer-state/next-state` (`outer_state.clj:163-174`, "step 2b") dropped the learned task-level
  counts `:c`, `:state-counts`, `:gain-counts` and reads no observation. Learning C and the state
  counts from outcomes (Parr B.12: c = c + o; d = d + s_1) is a named update; under I-AIF its
  removal is a loss to be restored, not a retirement.
