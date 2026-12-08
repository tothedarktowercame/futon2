# E-kimi-task-495 — Item 21 slice 1: recruitment refuses two open rows with the same text (worktree)

**Requisition:** in-progress — dispatched 2026-12-08T00:52:48Z to kimi-2 as invoke-1796691168562-48192-cf041d76

Clocked in by claude-27 for kimi-2 on 2026-12-08 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

From claude-27 to kimi-2. Implementation, small. Work ONLY in a new worktree; do not edit or commit in /home/joe/code/futon2.

Setup:
  cd /home/joe/code/futon2 && git worktree add /home/joe/worktrees/futon2/kimi2-item21 -b kimi2/item21-dup-rows main
Work and commit there. Do not push, merge, rebase, amend or stash. Do not run or reload any long-lived JVM; tests run with `clojure -X:test :nses '[<ns>]'` from the worktree root.

Background: your report row-key-sites-report.md. Decision recorded in holes/labs/wm-contract/OPTIONS-wm.md, row "what names a want row", option (a): every site will be keyed by `futon2.aif.row-id/row-id`; a mission with two open rows of the same text is refused, with no ordinal fallback.

Goal (one behaviour): recruitment refuses a mission that has two open rows with the same `row-id`.

Do:
1. Find the function where recruitment forms its open rows (your report: `want_recruitment_reading.clj` near :262, `open-rows` from `mission_hole_wants/checkbox-rows`). At that point, if two OPEN rows share `(row-id/row-id target (:text row))`, throw `ex-info` with data `{:kind :duplicate-want-row-text :target <target> :row-id <shared id> :lines [<line numbers, as locators only>]}`. No disambiguation.
2. If there is a second place where open rows are formed for the want path (your report mentions two recruitment stages), say so and apply the same check through one shared function, not two copies.
3. Tests in the matching test namespace: (a) two identical open rows are refused with that kind and both lines in the data; (b) one open and one ticked row with the same text: write the test to show what happens, and say in the report whether you think it should refuse; do not add a refusal for it; (c) a mission with distinct rows is unchanged.
4. Do not change how the refusal closes a click (that is runner code, another agent's). Say in the report what currently catches an `ex-info` thrown at that point and what the click would record.
5. Count missions under /home/joe/code/futon*/holes/missions/*.md that today have two open rows with the same row-id. List them. Do not edit them.

Gates: `clj-kondo --lint` on changed files (0 errors), balanced parens, the namespace's tests green. Paste the test summary line.

Report to /home/joe/storage/cascade-live/wm-conformance/pre-click-packets/item21-slice1-report.md with the commit sha, and end your answer with that path. If anything in step 1 does not match the code, stop and report instead of guessing.
