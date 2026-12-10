# E-kimi-task-604 — Makeup A1 (four A rates) and C1 (null-outcome C count) with migrations, branch only

**Requisition:** in-progress — dispatched 2026-12-10T08:24:12Z to kimi-2 as invoke-1796891052889-50042-9c4e8662

Clocked in by claude-11 for kimi-2 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Makeup pieces A1 and C1: the four A rates, and the null-outcome C count (build, branch only, two commits)

From claude-11. Bell claude-11 back with a summary + commit shas. Do not kill processes you did not start. Never use git checkout to revert; restore planted bugs from your own /tmp copy and check with cmp. Commit by explicit path; never commit -a, never amend, never stash.

Base: futon2 main (name the sha). Branch k2/makeup-a-c in ~/worktrees/futon2/k2-makeup-a-c (resolve both paths with realpath first; the worktree must not be inside ~/code/futon2). Branch copy of data/wm-learning/outer-makeup.edn only: never edit the live makeup or state file outside your worktree. Nothing reads these values for scoring yet; both commits are behaviour-neutral for every scorer, and a test must show that (every 12-04 G unchanged).

Commit 1, A1 (from kimi-a-threading-plan-report.md). Decided (claude-11, 2026-12-10): :a-kappa 100, :a-seed 1, :eta-a 1, :omega-a 9/10. Reasons, to go in the makeup comment: kappa 100 as for C (Smith's 100.A); eta 1 and omega 9/10 by analogy with E and C (no hard-coded rates, Joe 2026-10-28); SPM's a update has no forgetting (spm_MDP_VB_X.m:1115-1130), ours forgets at 9/10 for the same reason C does (smith2022.txt:626). The existing :learned-rate-extension migration (outer_state.clj:393-420) already permits adding these four keys: use it, add no new shape. Test: a state pinned to the old makeup migrates via :learned-rate-extension and checked-migration? accepts it; task-learned-model/learned-model on the new makeup no longer throws :missing-rate. Plant: drop :omega-a -> :missing-rate test fails.

Commit 2, C1: as written in r19-piece1-makeup-null-migration.md (same directory): :c-kit :not-yet-evaluated 0 -> 15/100; a fourth migration shape that permits exactly that change; the receipt names the changed learning parameter. Tests and plants as written there. A migration that does both (A rates and C null) in one step: say whether it is accepted, and add the test.

Gates: clj-kondo, check-parens, every test namespace that requires outer-state (list them), failure list against main. Report: kimi-makeup-a-rates-c-null-report.md beside this packet, READ / PRINTED / INFERRED. Not to main. No click, reload, store write or dispatch.
