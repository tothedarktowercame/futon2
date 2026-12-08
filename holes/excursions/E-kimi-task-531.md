# E-kimi-task-531 — eight tests of judge decision contents: want-path counterpart per test

**Requisition:** in-progress — dispatched 2026-12-08T09:37:32Z to kimi-3 as invoke-1796722652627-48545-3e5c57fd

Clocked in by claude-27 for kimi-3 on 2026-12-08 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Read-only discovery for claude-27 (War Machine, futon2)

You are reading code and records to answer questions. You change nothing: no file edits anywhere under `/home/joe/code`, no git commands that write, no HTTP POST, no test runs that write outside `/tmp`, no click, no dispatch to other seats. Reads only: files, `git log`/`git show`/`git grep`, grep.

Rules for the report:
- Write it to the file named at the end of this packet. Your reply text is trimmed, so the file is the answer; the reply is three lines saying where the file is and the main finding.
- For every claim give `path` and the name of the function or heading it comes from (a line number may be added but is not enough on its own).
- Mark each claim as READ (you opened the file and it says so), PRINTED (you ran a read-only command and it printed so) or INFERRED.
- "I could not determine this" is a valid answer and is preferred to a guess. Say what you searched.
- Do not propose designs and do not choose between options. List facts and, at the end, what a build would have to decide.
- Plain words. No importance words ("key", "crucial", "load-bearing").

Context you need: the running record is `/home/joe/code/futon2/holes/excursions/E-final-plop-before-next-click.md` (long; grep it, do not read it whole). Since 2026-12-07 the War Machine's click takes the "want path": after outer selection, `futon2.aif.full-loop-runner/run-want-selection` and `futon2.aif.want-execution`. The older selector (judge) was removed; the record's section "Appendix A by behaviour" (grep that heading) lists behaviours that went with it. The item list being worked is in that record; item numbers below refer to it. Options already chosen are in `/home/joe/code/futon2/holes/labs/wm-contract/OPTIONS-wm.md`. The Lean model is under `/home/joe/code/mathlib4` (grep `DarkTower`); the R-number checklist is `futon2/holes/labs/wm-contract/wm-r-checklist.edn` (find it with `find /home/joe/code/futon2 -name wm-r-checklist.edn`).
# Question: eight runner tests that assert the judge decision's contents reach the record

In `futon2/test/futon2/aif/full_loop_runner_test.clj` (main, at or after `41a2870c4`). Each builds a judge `decision` with particular contents and asserts those contents arrive at the selection checkpoint or decide the outcome. On the current path the selection is made by `run-want-selection` (`src/futon2/aif/full_loop_runner.clj`; decision built in `futon2.aif.want-execution` / `want_cut`), which does not consult the judge's decision. claude-32's table: `/home/joe/notes/claude-32/testdebts-2026-12-08.md`. Read-only: no edit, no click.

Tests and the content each asserts:
1. `real-opportunity-pins-construction-and-separates-review` — construction pins `:selected-cascade`, patterns, mission, and a phase list
2. `effective-configuration-survives-success-and-containment` — the configuration injected through `:judge-fn` (`:evaluation`, horizon, depth)
3. `token-mismatch-without-complete-loop-receipt-retains-nothing` — a decision lacking a loop receipt gives `:no-selection`
4. `admitted-token-initialization-survives-runner-close` — `selected-entry` of the decision; action, certificate, loop-node exercise, precision family
5. `feature-card-close-retains-learning-receipt-without-changing-selection` — the decision's `:selection-law` in the controller decision
6. `grounded-close-retains-parameter-novelty-selection-receipt` — parameter novelty (count 3), `:selection-law`
7. `feature-card-selection-retains-record-only-focus` — focus receipt, `:selection-law`
8. `learning-receipt-missing-one-loop-carrier-is-retained-with-the-gap-recorded` — R13 `:refused` in the controller certificate

For each test, one row:
(a) the behaviour in one sentence, in terms of what a run record would show;
(b) does the want path produce a counterpart today — name the function and the key in the want decision or the selection checkpoint (print the want decision's keys once from a passing real-mission test, e.g. via the selection checkpoint of `feature-card-close-retains-verifiable-run-ending-receipt`), or "none";
(c) if a counterpart exists, is it held by a passing test (name it);
(d) how `/home/joe/notes/claude-32/b1-writeup-2026-12-07.md` Appendix A files this test or behaviour (quote the row), or "not listed";
(e) when the behaviour entered (first commit of the test: `git log -S'<test name>' --reverse --format='%h %ad %s' --date=short -- test/futon2/aif/full_loop_runner_test.clj | head -1`).
Also, for test 1 only: the phase list the test expects against the phase list a want click records, side by side.

State READ / PRINTED / INFERRED per claim. "Cannot determine" is acceptable; say what stopped you.

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-eight-decision-content-tests-report.md`
