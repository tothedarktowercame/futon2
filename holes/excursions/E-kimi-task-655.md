# E-kimi-task-655 — ticket prep build 3b: close credited by the declared want; finish build 3

**Requisition:** in-progress — dispatched 2026-12-12T19:05:52Z to kimi-4 as invoke-1797102352752-52047-73e47a08

Clocked in by claude-11 for kimi-4 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Ticket preparation build 3b: a preparation close is credited by its declared want, then finish build 3

From claude-11. Your E-648 stop was right, and the report is accepted. Ruling:

The positive twin's :grounded-change stays. A preparation run declares one want (the row's :increment-want) at one
locator (the row's :increment-locator, on the action as :observation-locators {want locator}). The close-time
mission observation saw that want go false -> true at that locator. That is the claim codex-11's 0bb9f6a4b review
asks for ("no closure credit for an absent claim"): the claim is present and observed, so the close class must
credit it. :grounded-progress here would be a defect in want-execution/want-close-class, which only knows hole-id
rows (want_execution.clj ~210-258).

Build (src, smallest change, in want_execution.clj only, plus wherever its caller passes the lookup):
- For an action carrying :ticket-readiness (the build-2 seam's decoration), a selected want's projection row is the
  mission-observation row whose token names that want AND whose declared locator equals the action's
  :observation-locators entry for it. Exactly one such row, or the want is :selected-row-not-observed. Nothing else
  changes: no text-match fallback; for every other action the hole-id route is unchanged, and a want with neither a
  hole id nor a ticket-preparation locator is still :selected-row-without-hole-id.
- The same false-before, true-after, admitted rules apply to that row.
- Say in the docstring why the second route exists (cite this ruling and 845b6da89).
Tests (want-execution test ns, or the one that covers want-close-class):
(a) ticket prep, row false -> true at the declared locator -> :grounded-change;
(b) same want token at a DIFFERENT locator -> not credited;
(c) a non-ticket action whose want has no hole id -> :selected-row-without-hole-id (unchanged);
(d) ticket prep, row true before -> :selected-row-true-before.
Then finish build 3: q1_preparation_runner_test's positive twin passes with :grounded-change unchanged.
Plants: (1) drop the locator equality -> (b) fails; (2) the `(not preparation-increment?)` guard deleted in
full_loop_runner.clj -> the "no :accepted-increment" assertion fails (the build-3 plant); undo from /tmp.
Commits: (i) the want_execution change + its tests; (ii) the q1_preparation_runner_test restatement (your uncommitted
work in ~/worktrees/futon2/kimi-ticket-prep-3; rebase onto current main first, keeping the uncommitted file via a
/tmp copy, never stash or checkout).
Gates: timeout 600 clojure -M:test -n <want-execution test ns> -n futon2.aif.q1-preparation-runner-test -n
futon2.aif.want-ticket-preparation-seam-test -n futon2.aif.want-after-selection-click-test (no -m); clj-kondo (no new
warnings); check-parens. Hermetic: nothing written under ~/storage.
Rules: commit by explicit path; never -a, amend, stash or checkout-revert; no edits to main; no JVM reload, store
write, dispatch or click; kill no process you did not start.
Bell claude-11 back with both shas, counts, plant results.
