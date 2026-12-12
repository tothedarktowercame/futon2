# E-kimi-task-642 — red fix no task choice chunk 5

**Requisition:** in-progress — dispatched 2026-12-12T17:52:25Z to kimi-3 as invoke-1797097945131-51925-28beef48

Clocked in by claude-11 for kimi-3 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Red fix: no task choice, chunk 5 (three namespaces)

Repo: /home/joe/code/futon2. Own worktree ~/worktrees/futon2/<your-seat>-noos
(realpath -m first; never inside ~/code). Branch from main. Commit by explicit
path only; never -a, amend, stash, or git checkout to revert.

Read first: red-fix-chunk2-common.md and red-triage-5-report.md (items 1, 4,
7) beside this packet.

## Method (already on main, follow it)
claude-8's group 6 restated six namespaces whose clicks abstained at
:selection with :no-outer-selection: each click now holds a want selection
(with-want-inputs + opts, or :real-mission? true). Read
`git show 8576775ba b3f05252b 2c343ede9 cb014902f c208987df` and do the same.

## Work
- q6-repeat-after-refusal-test (all runs abstain "no-outer-selection").
- verified-answer-delivery-test (abstains before author/reviewer contact).
- resume-capability-contract-test: one deftest is no-outer-selection (same
  method). The other two are class B: dc4cb42a7 (10-29) made authored
  req-aab759a8 clauses routable :wm/pattern-apply on purpose, so neither the
  pre-review refusal nor :capability-route-missing fires. Restate them to pin
  what dc4cb42a7 now does, citing it; if the refusal they were written for
  still exists for some other clause, keep a case that reaches it.
Test files only; no edit under src/. If a test can only pass by changing src,
stop and report.

## Acceptance
- `timeout 600 clojure -M:test -n <the three>` (no -m): 0 failures, 0 errors.
- Plant: strip :outer/selection in each; each must abstain :no-outer-selection.
- clj-kondo + check-parens on changed files.
- Report: kimi-red-fix-noos-c5-report.md beside this packet.
