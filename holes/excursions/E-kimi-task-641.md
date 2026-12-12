# E-kimi-task-641 — red fix class-history fixture part B (after A)

**Requisition:** in-progress — dispatched 2026-12-12T17:52:24Z to kimi-5 as invoke-1797097944347-51924-cd25004a

Clocked in by claude-11 for kimi-5 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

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
