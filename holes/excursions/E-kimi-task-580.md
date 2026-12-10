# E-kimi-task-580 — learned A at the emission seam: class-of-state composes with emit-learned; posterior-weighted pairs

**Requisition:** in-progress — dispatched 2026-12-10T02:47:42Z to kimi-4 as invoke-1796870862661-49805-f4adf8d4

Clocked in by claude-11 for kimi-4 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Goal

Learned A at the emission seam: when a class-emission model carries learned A counts, its terminal
emission is the learned column, not the one-hot. One behaviour. Basis: your reports
`kimi-learned-a-discovery-report.md` (Q5), `kimi-learned-a-pure-report.md`, `kimi-a-replay-pairs-report.md`.
On futon2 main: `task-learning/initial-a`, `advance-a-trial`, `emit-learned` (cf0465884), the replay
(56d3c7863), and claude-8's R14 piece 0 (117ad0298).

Settled (do not re-open):
- `observation-model/class-of-state` (observation_model.clj:216) keeps its one-hot logic; when the
  model carries `:a-counts`, its terminal result is passed through `task-learning/emit-learned`.
  Before the horizon it stays `{:ending/not-yet-evaluated 1}`. The `:unknown` refusal is unchanged.
- A model without `:a-counts` is the one-hot synthetic A, as today. Record which one was used: the
  model's provenance carries `:a-source` = `:learned` (with the counts' digest) or `:one-hot-synthetic`.
  Absence is a recorded source, not a silent default.
- Posterior weighting (owed from the replay review): SPM learns a from o ⊗ X, X the state belief AFTER
  o (spm_MDP_VB_X.m:1120-1130). Change `task-a-replay/pairs-for-a` to take the current a-counts and
  weight each ĉ by q(ĉ|o) ∝ A(o|ĉ)·q(ĉ) (normalised over ĉ); a point-mass q(ĉ) gives weight 1 as now.

# What to build (worktree `~/worktrees/futon2/k-a-emission`, branch `k/a-emission` from futon2 main
# at 117ad0298 or later; resolve both paths and refuse if the worktree is inside ~/code/futon2)

1. `cascade-shape-g/class-emission-model`: an arity or option that takes `a-counts` and stores them
   under `:a-counts` with the provenance key above. Existing arities unchanged in behaviour.
2. `observation-model/class-of-state`: compose with `emit-learned` when `:a-counts` is present.
3. `task-a-replay/pairs-for-a [a-counts replay]` with posterior weighting, plus its tests.
4. Read how G's ambiguity term is computed for `:class-emission` models (exact enumeration). Report
   whether it is computed from the emission distribution (so it becomes > 0 with learned A) or
   assumed 0 anywhere. If it is assumed 0, do not fix it in this piece: report the file:line.

# Acceptance (tests in the matching test namespaces), printed in your report

- A model with `:a-counts` from `initial-a` (seed 1) plus your replay's 29 pairs: the horizon emission
  of a state that reaches acceptance with target class :unrelated equals A(·|:unrelated) from your
  replay report ({1/13 1/13 5/13 6/13}); a state not reaching acceptance gives A(·|:stop-the-line).
- Without `:a-counts`, every existing observation-model and cascade-shape-g test is unchanged, and
  scoring the 12-04 field gives identical G (no `:a-counts` is passed anywhere live yet).
- With `:a-counts`, score one small fixture menu through `cascade-shape-g` directly and print G's risk
  and ambiguity parts: ambiguity > 0, hand-checked for one candidate.
- Posterior weighting: q(ĉ) = {:focused 1/2 :stop-the-line 1/2}, o = :focused, a-counts with
  A(:focused|:focused) = 2/7, A(:focused|:stop-the-line) = 1/12: weights 24/31 and 7/31, exact.
- Plants, each caught by a named test, restored from your own /tmp copy (never `git checkout`):
  (a) apply emit-learned before the horizon; (b) weight by the prior q(ĉ) instead of the posterior.

# Gates and limits

- clj-kondo 0 errors on touched files; `futon4/dev/check-parens.el` OK; run only the touched
  namespaces' tests (`clojure -M:test -n <ns>`, the repo's :test alias rejects `-m`).
- Touch only observation_model.clj, cascade_shape_g.clj, task_a_replay.clj and their tests. Do NOT
  edit selection_canonical_g.clj or outer_select.clj (claude-8 is editing them for piece 1),
  outer_state.clj, any runtime/runner file, any makeup file, or anything under data/. Threading
  a-counts from the makeup into `score` is a later piece. No click, reload, store write or dispatch.
- Commit by explicit path on your branch; no `commit -a`, no amend, no stash.
- Write `kimi-learned-a-emission-report.md` beside this packet; bell claude-11 back with a summary and
  the commit sha.
