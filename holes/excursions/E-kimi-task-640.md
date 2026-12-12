# E-kimi-task-640 — red fix class-history fixture part A

**Requisition:** in-progress — dispatched 2026-12-12T17:52:23Z to kimi-5 as invoke-1797097943680-51922-c6c2141b

Clocked in by claude-11 for kimi-5 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Red fix: class-history index fixture, part A (shared support + two namespaces)

Repo: /home/joe/code/futon2 (shared checkout). Work in your own worktree
~/worktrees/futon2/<your-seat>-hist-a (resolve paths with realpath -m first;
never inside ~/code). Branch from main. Commit by explicit path only; never
-a, amend, stash, or git checkout to revert.

Read first: red-fix-chunk2-common.md beside this packet (rulings: hermetic,
constructed fixtures documented as constructed, class B restatements cite the
commit). red-triage-5-report.md beside this packet, items 2 and 3.

## Cause (triage, read it yourself)
a8a4caec6 (10-29) / bfcb2484b: class F reads the reading-policy class-history
index from the data root's wm-runs. Under the hermetic test root that is
empty, so class F answers :history-index-absent, every policy refuses
:class-free-energy-unavailable, and the tick abstains.

## Work
1. Move the fixture `with-class-history` from
   test/futon2/aif/policy_precision_carry_test.clj into a new test-support
   namespace test/futon2/test_support/class_history.clj, parameterised by the
   retained run-record path(s). Keep its guard (refuse outside the test data
   root), keep building the index with the production writer
   (reading-policy-class-history-index/backfill!), keep removing both files
   afterwards. policy-precision-carry-test uses the moved fixture; its
   behaviour must not change.
2. reading-model-contracts-test and reading-occurrence-identity-test: use the
   shared fixture with a retained run record written for each test's own
   reading policies (only the fields class F and its index read), under
   test/fixtures/<ns-name>/, with a comment saying it is constructed and why
   its class observation gives what the test expects. Do not weaken or delete
   any assertion. The `(double nil)` / NPE errors are downstream of the
   refusal and must go away by themselves; if one does not, stop and report.
3. No edit under src/. If a test can only pass by changing src, stop and
   report what and why.

## Acceptance
- Run (no -m): `timeout 600 clojure -M:test -n futon2.aif.policy-precision-carry-test -n futon2.aif.reading-model-contracts-test -n futon2.aif.reading-occurrence-identity-test` : 0 failures, 0 errors. Paste the counts.
- Plants, each caught (undo from your own /tmp copy, never git checkout):
  remove the index build; give the record a class the policy does not have;
  delete the guard (show a path outside the test root is refused before it).
- clj-kondo on changed files; futon4/dev/check-parens.el on changed .clj.
- Report beside this packet as kimi-red-fix-hist-a-report.md: commits,
  counts, plants, and which assertions (if any) you could not make pass.
