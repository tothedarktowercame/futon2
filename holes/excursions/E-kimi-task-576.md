# E-kimi-task-576 — habit E learned as e = e + pi (Parr B.12) and ln E

**Requisition:** in-progress — dispatched 2026-12-10T00:53:27Z to kimi-4 as invoke-1796864007553-49772-8b0bd75f

Clocked in by claude-11 for kimi-4 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Goal

R15: the task choice reads a habit prior E over its rival policies, learned from what it chose:
Parr 2022 B.12 (refs/parr2022.txt:12693-12706) `e = e + π`, once per trial like the other Dirichlet
counts (Da Costa 2020 eq. 21, refs/dacosta2020.txt:943-950; Smith, Friston & Whyte 2022 Eq. 34 for
η and ω, refs/smith2022.txt:622,626). π is the posterior over policies that
`futon2.aif.task-posterior/posterior` returns (`:terms`, keyed by candidate id). Add the E update to
`futon2.aif.task-learning` (yours). One behaviour: learn E and read ln E.

# What to build (worktree `~/worktrees/futon2/k4-e-habit`, branch `k4/e-habit` from futon2 main)

1. `advance-e-trial [makeup e-counts pis]`: `pis` is the trial's sequence of posteriors, each a map
   {policy-id π}. e' = ω_e·e + η_e·Σ_{epochs} π, ω_e applied once per trial. Rates from the makeup keys
   `:eta-e` and `:omega-e`; a missing rate throws `:missing-rate` (the makeup does not carry them yet:
   do NOT add them; tests pass their own makeup map). A policy id absent from e-counts starts at the
   makeup's `:e-seed` count (missing → `:missing-rate`); say in the docstring that this is the
   uniform Dirichlet prior Sajid 2021 Algorithm 1 starts from (refs/sajid2021.txt:294-310).
   A π that is not a finite number in [0,1], or a posterior that does not sum to 1 within 1e-9,
   throws a typed refusal.
2. `ln-e [e-counts ids]`: the expected log habit for the candidate ids, E_Q[ln E] = ψ(e_i) − ψ(Σ e)
   (Parr 2022 B.10, refs/parr2022.txt:12677-12681) — use a digamma you implement and test against
   known values (ψ(1) = −0.5772156649, ψ(2) = 0.4227843351, ψ(1/2) = −1.9635100260). An id with no count
   uses `:e-seed` as in 1 — take the makeup as an argument if needed.
   Also give `ln-e-normalised` = ln(e_i / Σ e) and say in the docstring which one Parr B.7/B.9 use
   (read B.7-B.10 and cite the line; do not guess).

# Acceptance (test/futon2/aif/task_learning_test.clj)

- Hand check, printed: e {a 1, b 1}, η 1, ω 1, one trial with π {a 0.75, b 0.25} → {a 7/4, b 5/4}
  (use exact rationals where the inputs are rational).
- Two epochs in one trial with ω = 1/2 → ω applied once (print the result and its hand computation).
- Digamma against the three values above to 1e-9.
- A policy chosen often gets the larger ln E (monotone check).
- Planted bug: apply ω per epoch; show which tests fail; undo from your own /tmp copy (never
  `git checkout` a file).

# Gates and limits

- clj-kondo 0 errors on both files; `futon4/dev/check-parens.el` OK; run only
  `futon2.aif.task-learning-test`.
- Touch only task_learning.clj and its test. Do NOT edit outer_select.clj, outer_state.clj,
  selection_shared_prediction.clj, task_policy_free_energy.clj, task_posterior.clj, or any makeup file.
- Commit by explicit path on your branch; no `commit -a`, no amend, no stash.
- Write `kimi-e-habit-report.md` beside this packet: what you built, the printed checks, the B.7-B.10
  line you read for which ln E is used, the plant result, the commit sha.
- Bell claude-11 back with a summary and the commit sha.
