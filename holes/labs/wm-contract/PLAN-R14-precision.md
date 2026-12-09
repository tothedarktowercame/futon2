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
   deterministic, so the complexity term is zero), using the observed ending class o_tau. A policy
   whose own past action differs from the action taken predicts that action with probability 0
   and drops out, as B.4 gives. Existing code: `observation-model :condition` returns -ln p(o).
3. **pi and pi_0.** pi = sigma(ln E - F - gamma G), pi_0 = sigma(ln E - gamma G) over the
   candidate classes (Parr B.7, B.9; Friston eq. 2.7).
4. **beta learned.** beta = beta_prior + (pi - pi_0) . G, iterated as eq. 2.8
   (`policy-precision/converge-beta`, already written); beta carried in the selection record and
   read back through `:previous-selection` as the next beta_prior. Every term recorded per choice.
5. **The choice reads pi.** Gamma sets how decisively the best policy wins; with pi in the decision
   rule (mode of pi, or abstain when pi does not discriminate, R6), precision changes choices.
6. **E learned.** e = e + pi per trial (Parr B.12), keyed by cascade id; E = normalised e.

## Questions that are Joe's (modelling choices the texts do not settle)

- **What is a trial at the task level?** F accumulates within a trial; learning (E, and the
  Dirichlet counts) between trials (Friston 2017 :716-721). Proposal: a trial is the horizon of the
  longest chain (2-3 clicks), so a chain's later clicks are scored against what its first click
  observed. The alternative (each click a trial) leaves F at the choice with no observation, which
  is the reading that froze precision.
- **Is the decision the mode of pi, or a draw from pi?** Either makes gamma matter once F differs.
- **The 24 consumed `:not-yet-evaluated` endings** lie outside C's terminal support; how they count.

## Found while reading (not R14, but the same kind of loss)

- `outer-state/next-state` (`outer_state.clj:163-174`, "step 2b") dropped the learned task-level
  counts `:c`, `:state-counts`, `:gain-counts` and reads no observation. Learning C and the state
  counts from outcomes (Parr B.12: c = c + o; d = d + s_1) is a named update; under I-AIF its
  removal is a loss to be restored, not a retirement.
