# E-kimi-task-582 — R5: G = risk + ambiguity for class-emission, ambiguity computed from the emission

**Requisition:** in-progress — dispatched 2026-12-10T03:15:24Z to kimi-4 as invoke-1796872524091-49819-8b9ae6f4

Clocked in by claude-11 for kimi-4 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Goal

R5: for `:class-emission` models, G is risk + ambiguity, and ambiguity is computed from the emission,
not written as 0.0. Your E-kimi-task-580 report found the hard-coded `:ambiguity 0.0` at
observation_model.clj:377 (futon2 main fa015a0b3). One behaviour.

Literature and Lean (read; cite lines in your report):
- G_π = Σ_τ [ KL(q(o_τ|π) || C) + E_q(s_τ|π) H[A(·|s_τ)] ]: Parr et al. 2022 eq. 2.6 / 7.4 region
  (refs/parr2022.txt; find and cite the line), Da Costa 2020 (refs/dacosta2020.txt; cite).
- Lean `PolicyHorizon.stepAmbiguity` (mathlib4 DarkTower/WarMachine/PolicyHorizon.lean :38) and
  `rowEntropy` (:29); futon2 `task-learning/ambiguity` already implements it.

# What to build (worktree `~/worktrees/futon2/k-ambiguity`, branch from futon2 main fa015a0b3 or later;
# resolve paths and refuse if inside ~/code/futon2)

In observation_model.clj, the `:class-emission` branch (around :360-390):
1. ambiguity at step τ = Σ_s belief(s) · H[emission(s)] where emission(s) is what `class-of-state`
   returns for s (one-hot → H = 0 exactly; learned column → H > 0). Pre-horizon emission
   `{:ending/not-yet-evaluated 1}` has H = 0. Use exact arithmetic where the code already does; say
   where a double enters.
2. `:g` = risk + ambiguity (both finite), `##Inf` when risk is infinite, as now. Keep the point-mass
   branch's value for the one-hot case (ambiguity 0 there, so G is unchanged) and show it.
3. Update the comment at :368-376 to say what is now computed. Remove the fixture assertion that pins
   0.0 with the gap message (your 580 test) and assert the hand-checked value instead.

# Acceptance (printed in report)

- One-hot (no :a-counts): G identical to main on the selection-canonical-g, cascade-shape-g and
  cascade-coapply-g namespaces and on the 12-04 field (read-only replay of its menu, as you did in 578/579):
  print max |ΔG| = 0.
- Learned A (your 580 fixture): ambiguity = H[A(·|:unrelated)] = 1.1190 (hand-check printed) and
  G = risk + that, to 1e-9.
- A mixed belief over two states with different columns: ambiguity = the q-weighted mean of the two
  entropies, hand-checked.
- Plant: leave G = risk (drop the ambiguity term); name the test that catches it; restore from your own
  /tmp copy.

# Gates and limits

- clj-kondo 0 errors; check-parens OK; run only the namespaces named above plus
  class-observation-scoring-test (7 failures pre-exist on main: list them and show they are the same).
- Touch only observation_model.clj and tests. Not selection_canonical_g.clj, outer_select.clj,
  full_loop_runtime.clj (claude-8), any makeup or data file.
- **Never `git stash`** (shared .git: a stash in a worktree lands in the main checkout's stash list).
  To compare with main, use a second worktree or `git show main:path > /tmp/...`. Commit by explicit
  path; no `commit -a`, no amend. No click, reload, store write or dispatch.
- Write `kimi-ambiguity-class-emission-report.md` beside this packet; bell claude-11 back with a
  summary and the commit sha.
