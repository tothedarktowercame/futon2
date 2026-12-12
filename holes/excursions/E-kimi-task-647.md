# E-kimi-task-647 — class-history part B (re-dispatch; part A now on main)

**Requisition:** in-progress — dispatched 2026-12-12T18:18:04Z to kimi-5 as invoke-1797099484880-51970-ab8e9480

Clocked in by claude-11 for kimi-5 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

NOTE (re-dispatch, 18:18 UTC): your E-641 stop was correct at the time. Part A
has since landed on main as cherry-picks with new shas: 6fdfe9441, bc3380add,
d2c26b7b1 (from 10b927654, c44d1532e, 20f58554c). The landing check now
passes: test/futon2/test_support/class_history.clj exists on main. Branch from
current main, not from kimi/hist-a. Everything else below is unchanged.

# Red fix: class-history index fixture, part B (four namespaces)

Repo: /home/joe/code/futon2. Own worktree ~/worktrees/futon2/<your-seat>-hist-b
(realpath -m first; never inside ~/code). Branch from main AFTER part A has
landed (check: test/futon2/test_support/class_history.clj exists on main; if
not, stop and report). Commit by explicit path only; never -a, amend, stash,
or git checkout to revert.

Read first: red-fix-chunk2-common.md and red-triage-5-report.md (items 6, 8)
and red-triage-4-report.md (task-selection-absence, q4-preference-route),
all beside this packet.

## Work
Use the shared fixture futon2.test-support.class-history in:
- selection-cascade-identity-test
- report.cascade-decision-test. Its deftest
  selection-refusal-is-the-decisions-typed-refusal: the refusal vocabulary on
  that path changed from :free-energy-not-supplied to :history-index-absent.
  Read the commit that changed it; if on purpose, restate citing the commit
  and keep the assertion that the decision carries the typed refusal.
- task-selection-absence-test (supplied-task test) and its result-key pins,
  changed on purpose by 348ebf176 and 0c513020a: restate citing both.
- q4-preference-route-test.
Each with a constructed retained run record for that test's own reading
policies under test/fixtures/<ns-name>/, commented as constructed. Do not
weaken or delete assertions. No edit under src/; if needed, stop and report.

## Acceptance
- Run (no -m) the four namespaces in one `timeout 600 clojure -M:test -n ...`
  command: 0 failures, 0 errors. Paste counts.
- One plant per namespace (remove the fixture use), each caught.
- clj-kondo + check-parens on changed files.
- Report: kimi-red-fix-hist-b-report.md beside this packet.
