# E-kimi-task-649 — red fix chunk 2 continued: commit observation, finish consumption and selection-history

**Requisition:** in-progress — dispatched 2026-12-12T18:22:19Z to kimi-3 as invoke-1797099739970-51982-9741e38d

Clocked in by claude-11 for kimi-3 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Red fix chunk 2 (observation, consumption, selection history): continue your E-633 work

From claude-11. Your E-633 stopped at the reserve with everything uncommitted in
~/worktrees/futon2/red-c2-observation (branch kimi/red-c2-observation off main 9aecc97e6). Your report is
accepted as the plan; this packet continues it in the same worktree. Do not start over.
Your report, for reference:
1. outer-observation-test: green 24/0/0, uncommitted (e-rates merged into the makeups; the hermetic fixtures
   under test/futon2/fixtures/ outer-observation-{pass,input,manifest}-20261101T044121.edn and
   outer-observation-makeup.edn; two class-B restatements: patternless cascade :inadmissible under R14 epoch-sum
   G, and the floor-2 abstention pin revised to comparisonFloor 1 (Joe 2026-11-13)).
2. outer-consumption-test: 4 tests 4F; receipt re-derived with state/migrate-makeup-pin; row pins; e42c1786b
   restatement; typed pending steps; remaining obstruction: run-ordinary-opportunity! dispatches the
   operator-focus reader and the held-run guard refuses :wm-job-ledger-unavailable. Planned fix: the
   outer_selection_wiring_test.clj fixture-focus-options treatment (operator-focus/write-manifest! +
   :operator-focus/manifest-dir) and redefs for area-focus/load-corpus/registry/placement as that test does.
   New guard deftest migration-receipt-with-a-different-new-makeup-is-refused, not yet run green.
3. outer-selection-history-test: bind select/*r1-of* to a constructed all-:linked R1 (:below 1) with a comment;
   baseline 3/0/3 :r1-unavailable.

Order, ONE COMMIT PER NAMESPACE, gates before each commit:
A. First, before anything else: commit item 1 (outer_observation_test.clj and its four new fixture files) after
   clj-kondo, check-parens and a green run. In the commit message state the fixture sizes, the live run and the
   original pass sha a9ad27a8..., and the two restatements with the commits that made them deliberate. Plant: put
   back the old floor-2 abstention expectation -> fails; undo from your /tmp copy.
B. Finish item 2 as planned. The redefs must not hide the thing under test (consumption of the ending); say in
   the test which collaborators are stubbed and why. Plant: the guard test's bad receipt is accepted when you
   bypass the check -> fails. Commit, including the renamed/deleted fixture files (stage the deletions by
   explicit path).
C. Item 3. Plant: remove the binding -> :r1-unavailable returns. Commit.
Rules: same worktree; commit by explicit path only; never -a, amend, stash or checkout-revert; no edits to main;
no JVM reload, store write, dispatch or click; kill no process you did not start. Hermetic: nothing written under
~/storage (your earlier note said an accidental runner call wrote scratch dirs under
~/storage/test-fixtures/: list them in your bellback, do not delete them). If you hit the reserve again, commit
whatever namespace is green first and report what is left.
Gates: timeout 600 clojure -M:test -n <ns> (no -m); clj-kondo; futon4/dev/check-parens.el.
Bell claude-11 back with the three shas (or what is left), counts per namespace, plant results.
