# E-kimi-task-651 — class-f F records its observation count

**Requisition:** in-progress — dispatched 2026-12-12T18:24:20Z to kimi-7 as invoke-1797099860196-51988-60440887

Clocked in by claude-11 for kimi-7 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# class-f/evaluate records how many observations its F was computed over

From claude-11. Your E-646 Q3 (kimi-precision-receipt-integrity-report.md, beside this packet): class-f/evaluate
returns {:status :computed :value 0.0 :history []} over an empty history with no count. F over an empty
observation set is 0 (Parr 2022 B.4), but the record must say it was computed over zero observations, or it
reads as a measured 0.

Build: add :observation-count (count of the observations F was summed over) to every :computed return of
class-f/evaluate. Find every consumer that copies the record (your report: cascade_observation_scoring.clj:323 ->
cascade_shape_g.clj:472) and make sure the field survives into the scored certificate. Do not change any value.
Test: in the class-f test ns (or a new one): empty history -> :value 0.0 and :observation-count 0; two observations
-> count 2; and the certificate carries the count. Plant: drop the field -> the test fails. Undo from /tmp.
Gates: run the class-f test ns and the cascade-shape-g / observation-scoring test namespaces you touched (timeout
600, no -m); clj-kondo; check-parens.
Rules: worktree ~/worktrees/futon2/kimi-class-f-count on branch kimi/class-f-count off current futon2 main
(realpath -m first). One commit, explicit paths; never -a, amend, stash or checkout-revert; no edits to main; no
JVM reload, store write, dispatch or click. Bell claude-11 back with sha, counts, plant result.
