# E-kimi-task-653 — red: mission-observation-deferred and selected-mission-carrier (triage then test-only fix)

**Requisition:** in-progress — dispatched 2026-12-12T18:46:40Z to kimi-2 as invoke-1797101200846-52019-1caeeddf

Clocked in by claude-11 for kimi-2 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Two red namespaces not on the triage list: triage, then fix if test-only

From claude-11. kimi-2's E-644 found two futon2 test namespaces that error on main and were never on the red
triage list (land-still-red.txt): futon2.aif.mission-observation-deferred-test (2 errors: a missing fixture file)
and futon2.aif.selected-mission-carrier-test (1 error: an excursion refusal). Both reproduce on main without
E-644's change.

Step 1 (discovery): for each failing deftest give the first failing assertion (file:line), the actual value
(trimmed) and one cause class, with evidence:
- A. Fixture misses a stub for a call added later, so the test reaches a real dispatch, store, file or clock.
- B. Test pins an old value or shape that a later commit changed on purpose (name the commit: git log -S or blame).
- C. Live-data dependence: it reads ~/storage, data/ or another live path.
- D. Code defect by the code's own docstring or the spec (holes/labs/wm-contract/).
- F. Other.
For the missing fixture file: git log --all --diff-filter=D -- <path> to find whether and when it was deleted, and
whether a test-only copy should exist.

Step 2 (fix, only if every cause is A, B or C): make the tests hermetic or restate them, as the earlier red fixes
did. Fixtures are checked in under test/ with their own sha and the source named in a comment. Class B
restatements cite the commit that made the change on purpose, and the guard the test exists for still holds. No
src or data edits. If any cause is D, or a fix would need src, STOP after step 1 and report.
Plants: for each restored test, put back the old cause (the missing file path, the old value) -> it fails; undo
from your own /tmp copy (never git checkout).
Gates: timeout 600 clojure -M:test -n futon2.aif.mission-observation-deferred-test -n
futon2.aif.selected-mission-carrier-test (from the worktree; no -m); clj-kondo; futon4/dev/check-parens.el.
Rules: worktree ~/worktrees/futon2/kimi-red-deferred-carrier on branch kimi/red-deferred-carrier off current futon2
main (realpath -m first; never inside ~/code/futon2). One commit per namespace, explicit paths; never -a, amend,
stash or checkout-revert; no edits to main; no JVM reload, store write, dispatch or click; kill no process you
did not start. Write nothing under ~/storage.
Bell claude-11 back with the step-1 table, shas, counts, plant results.
