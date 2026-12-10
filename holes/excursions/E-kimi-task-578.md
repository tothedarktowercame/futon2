# E-kimi-task-578 — learned A for the task choice: pure seed, per-trial update, composed emission

**Requisition:** in-progress — dispatched 2026-12-10T01:39:23Z to kimi-4 as invoke-1796866764020-49795-cba44009

Clocked in by claude-11 for kimi-4 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Goal

Learned A for the task choice, pure functions only (R5, R14): the likelihood from a predicted ending
to an observed ending, learned from Dirichlet counts, so that q over endings is not a point mass and F
is finite. Your discovery report `kimi-learned-a-discovery-report.md` (beside this packet) is the
basis. One behaviour: seed, update and apply a learned A. No wiring into scoring (a later piece).

Settled readings (do not re-open):
- The state column is the one-hot emission's output class ĉ in {:focused :related :unrelated
  :stop-the-line} (your Q4 reading). The learned A composes AFTER `observation-model/class-of-state`:
  p(o) = Σ_ĉ p_onehot(ĉ) · A(o|ĉ). `{:ending/not-yet-evaluated 1}` (before the horizon) passes through
  unchanged; it is not a terminal class.
- The likelihood is the normalised a (SPM spm_MDP_VB_X.m:280 `A = spm_norm(a)`), i.e. the existing
  `task-learning/a-likelihood`. The digamma form is only the novelty weight (:289); do not use it here.
- Update per trial: a' = a + η_a · Σ_trial o ⊗ ĉ (SPM :1120-1130, Da Costa 2020 eq. 21). SPM has no
  forgetting on a; take ω_a from the makeup anyway (Smith 2022 Eq. 34, refs/smith2022.txt:622,626;
  ω = 1 is no forgetting), applied once per trial, as in `advance-c-trial`.
- Seed: every one of the 16 cells starts at the makeup's `:a-seed` (> 0). No zero cell: SPM's mask
  `da.*(a>0)` (:1127) makes a zero cell permanent, and we have no structural zero to assert.

# What to build (worktree `~/worktrees/futon2/k-learned-a`, branch `k/learned-a` from futon2 main;
# resolve both paths first and refuse if the worktree path is inside ~/code/futon2)

In `futon2.aif.task-learning` (src/futon2/aif/task_learning.clj):

1. `initial-a [makeup]` → {ĉ {o count}} with all 16 cells = `:a-seed`. Missing or non-positive seed
   throws `:missing-rate` / `:invalid-rate`.
2. `advance-a-trial [makeup a-counts pairs]`: pairs are {:predicted ĉ :ending-class o}; a' = ω_a·a +
   η_a·Σ pairs, using the existing `accumulate-a` for the sum. Rates `:eta-a`, `:omega-a`, missing →
   `:missing-rate`. A ĉ or o outside the four terminal classes (including :ending/not-yet-evaluated)
   throws `:unknown-ending-class`. Do NOT add the keys to any makeup file; tests pass their own map.
3. `emit-learned [a-counts onehot]`: onehot is what `class-of-state` returns. Terminal: returns
   Σ_ĉ onehot(ĉ)·a-likelihood(a-counts, ĉ), a map over the four classes summing to 1.
   `{:ending/not-yet-evaluated 1}` → returned unchanged. Any other key → `:unknown-ending-class`.
4. The existing `ambiguity` should then be non-zero on the learned columns; show it.

# Acceptance (test/futon2/aif/task_learning_test.clj), printed in your report

- Hand check with exact rationals: seed 1, η 1, ω 1, pairs from your Q4 (ĉ :focused: o focused ×1,
  stop-the-line ×2; ĉ :unrelated: o unrelated ×14, stop-the-line ×12) → your Q4 table exactly
  (A(·|:focused) = {2/7 1/7 1/7 3/7}, A(·|:unrelated) = {1/30 1/30 15/30 13/30}).
- ω applied once per trial: one trial of two pairs with ω = 1/2, printed with its hand computation.
- emit-learned on {:focused 1} gives A(·|:focused); on {:ending/not-yet-evaluated 1} is unchanged;
  sums to 1; no entry is 0 (so −ln q is finite for every class).
- ambiguity of {:focused 1} under the learned A is > 0 and equals the hand-computed entropy.
- Planted bugs, each caught by a named test, undone from your own /tmp copy (never `git checkout`):
  (a) apply ω per pair; (b) seed one cell at 0; (c) let :ending/not-yet-evaluated through `advance-a-trial`.

# Gates and limits

- clj-kondo 0 errors on both files; `futon4/dev/check-parens.el` OK; run only
  `clojure -M:test -m cognitect.test-runner -n futon2.aif.task-learning-test`.
- Touch only task_learning.clj and its test. Do NOT edit observation_model.clj, cascade_shape_g.clj,
  selection_canonical_g.clj, outer_select.clj, outer_state.clj, task_posterior.clj, or any makeup or
  data file (claude-8 is editing the click path).
- Commit by explicit path on your branch; no `commit -a`, no amend, no stash.
- Write `kimi-learned-a-pure-report.md` beside this packet: what you built, the printed checks, the
  plant results, the commit sha.
- Bell claude-11 back with a summary and the commit sha.
