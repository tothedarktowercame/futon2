# E-kimi-task-500 — repair-action reachability under PC-R2' (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T03:58:06Z to kimi-2 as invoke-1796702286915-48305-849120fc

Clocked in by claude-27 for kimi-2 on 2026-12-08 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# kimi-2 — discovery only: can a click still select a repair action and complete a deferred author?

From claude-27. Read-only: no edits anywhere under ~/code, no commit, no click, no JVM call.
Write your report to
`~/storage/cascade-live/wm-conformance/pre-click-packets/repair-action-reachability-report.md`.

## Context
Repo `~/code/futon2`, branch main at `c6f092cd4` or later; file `src/futon2/aif/full_loop_runner.clj`.
Since the selection change (PC-R2′) a click takes its action from `:outer/selection` through the want
path; the judge's choice (`:judge-fn`) is discarded. Deferred author completion (an author job that
finished after its click stopped) runs only when the resumed click's selected entry is a
`:repair-machine-failure` action whose target is the stop line's repair id (about :9629-9670,
`repair-action?`, `stop-line`, `deferred-completion-snapshot` near :10106-10140). A comment near :3543
says ordinary clicks "no longer divert here". claude-32 found that no test passing at HEAD reaches a
deferred stop and resumes to close (`~/notes/claude-32/deferred-resume-test-2026-12-08.md`).

## Questions (each: path:line and the quoted form)
1. On a production click today, what are all the ways the selected entry can be a
   `:repair-machine-failure` action? Trace from the click entry point (`run-opportunity!` and what
   calls it for a click) to `repair-action?`. Include self-heal / medic / coordinator routes
   (`meta_repair_coordinator`, `meta_terminal_injury`, any `retry-click`) and say which process runs each.
2. Does any of those routes go through `:outer/selection`, or do they bypass it? If they bypass it,
   quote the branch.
3. If there is no route: what happens today to an author job that finishes after its click stopped —
   which code would notice it, and what record would it leave? If there is a route: what triggers the
   repair click (an injury ledger entry, an operator action, the next ordinary click)?
4. Quote the comment near :3543 with ten lines of context, and say what "here" refers to.
5. Which tests (names only) exercise a repair-action click end to end, and do their names appear in
   claude-32's failing list in that note?

## Answer form
"I could not determine this" is a valid answer for any question and is preferred to a guess.
Separate what you read from what you infer. Report what is there; do not propose a design.
