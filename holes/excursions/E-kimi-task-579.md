# E-kimi-task-579 — learned A: replay the 29 terminal consumptions into (predicted, observed) pairs

**Requisition:** in-progress — dispatched 2026-12-10T01:50:03Z to kimi-4 as invoke-1796867403988-49798-184abbe8

Clocked in by claude-11 for kimi-4 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Goal

Recompute, for each of the 29 terminal consumptions in `data/wm-learning/outer-state.edn`, the
predicted terminal class distribution q(ĉ) of the cascade that was enacted, so the learned A
(`task-learning/initial-a`, `advance-a-trial`, `emit-learned`, on futon2 main as cf0465884) can be
learned from the machine's own history. Your discovery report `kimi-learned-a-discovery-report.md`
Q3/Q4 is the basis: s is not stored, but each record's pinned selection record carries the cascades,
field facts and world census needed to replay it.

Settled readings (do not re-open):
- The pair is (q(ĉ), o): q(ĉ) = the one-hot emission `observation-model/class-of-state` applied to the
  enacted cascade's predicted horizon state, under the CURRENT scorer
  (`selection-canonical-g/score`), and o = the receipt's ending class (under `:ending`).
  Do not assume ĉ = class-of-relation; read it from the replay. Where the replay's q(ĉ) is not a point
  mass (e.g. the SelectionR1 benefit belief), keep the distribution.
- SPM learns a from o ⊗ X, X the state posterior (spm_MDP_VB_X.m:1120-1130), so a non-point q(ĉ)
  contributes q(ĉ)-weighted counts.

# What to build (worktree `~/worktrees/futon2/k-a-replay`, branch `k/a-replay` from futon2 main;
# resolve both paths first and refuse if the worktree path is inside ~/code/futon2)

1. In `task_learning.clj`: let `advance-a-trial` pairs carry an optional `:weight` (default 1), a finite
   number in [0,1]; anything else throws `:invalid-weight`. η_a multiplies the weight. Existing tests
   stay green.
2. New namespace `futon2.aif.task-a-replay` (new file `src/futon2/aif/task_a_replay.clj`):
   `replay-pairs [outer-state-path]` → a vector, one entry per terminal consumption, of
   {:run-id, :ending-class o, :predicted {ĉ q}, :source {:selection-record path :sha256 ...}}, built by
   following each receipt's `:record-pin` → tick-run record → `:selection-record`, rebuilding the
   score inputs from the record's fields and calling `selection-canonical-g/score` READ-ONLY, then
   taking the enacted cascade's horizon ending prediction. Verify each pin's sha256 before reading;
   a mismatch or a missing input throws a typed refusal naming the run-id (no silent skip, no
   default class). For `r1-of`, use what the record carries; if it carries nothing, say so per record
   in `:source` and use `(constantly {:status :unlinked})` (the pre-E4 point mass), stating it.
   `pairs-for-a [replay]` → the weighted pairs for `advance-a-trial`.
3. Write the 29 results to `~/storage/cascade-live/wm-conformance/a-replay-29.edn` (not under futon2).

# Acceptance (test/futon2/aif/task_a_replay_test.clj + task_learning_test.clj), printed in report

- A small fixture (hand-built outer-state + records in a temp dir) where the expected ĉ is known,
  including one where ĉ ≠ class-of-relation (acceptance not reached → :stop-the-line).
- Weighted pair {:predicted :focused :ending-class :focused :weight 1/2}: the cell rises by η/2, exact.
- On the real data: a table of the 29 (run-id prefix, o, q(ĉ)), the count of records whose ĉ differs
  from class-of-relation, and the learned A after one advance per consumption with seed 1, η 1, ω 1.
- Planted bugs caught by named tests, undone from your own /tmp copy (never `git checkout`):
  (a) ignore :weight; (b) skip a record whose pin sha mismatches instead of refusing.

# Gates and limits

- clj-kondo 0 errors on the touched files; `futon4/dev/check-parens.el` OK; run only
  `clojure -M:test -n futon2.aif.task-learning-test` and `-n futon2.aif.task-a-replay-test`.
- Touch only task_learning.clj, the new task_a_replay.clj, and their tests. Do NOT edit
  selection_canonical_g.clj, observation_model.clj, cascade_shape_g.clj, outer_select.clj,
  outer_state.clj, task_posterior.clj, any makeup file or anything under data/ (claude-8 is editing the
  click path). Calling score read-only is fine. No JVM reload, no click, no store write.
- Commit by explicit path on your branch; no `commit -a`, no amend, no stash.
- Write `kimi-a-replay-pairs-report.md` beside this packet: what you built, the printed checks, the
  29-row table, the plant results, the commit sha.
- Bell claude-11 back with a summary and the commit sha.
