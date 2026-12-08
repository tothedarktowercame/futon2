# E-kimi-task-529 — two runner tests whose expectation came from the judge's choice: what the want path does instead (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T09:16:35Z to kimi-3 as invoke-1796721395499-48532-d6b36c37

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
# Question: two runner tests whose expectation came from the judge's choice

In `futon2/test/futon2/aif/full_loop_runner_test.clj`. claude-32's notes: `/home/joe/notes/claude-32/testdebts-2026-12-08.md` (group A table).

1. `flat-leading-g-stops-before-spending-an-agent-turn` expects `:incomplete` / `:policy-nondiscrimination` when the judge's two leading entries cannot be told apart, before any agent turn. `:policy-nondiscrimination` is still in src (`full_loop_runner.clj`, `meta_terminal_injury.clj`). (a) What code raises it today and can a want click reach that code (follow from `run-want-selection`)? (b) On the want path a tie at the minimum G is refused as `:want-tie-at-minimum` (grep it in `futon2/src/futon2/aif`): which function, what does the refusal carry, and does it happen before any seat is dispatched (authoring, reading, judging)? Note: the want path's reading step dispatches a reader seat before scoring; say whether the tie refusal is before or after that. (c) Which passing tests pin the tie refusal and whether any asserts "no dispatch" (grep `want-tie-at-minimum` in `futon2/test`).
2. `early-terminal-selection-trace-retains-observed-judgement-once` asserts that a selection trace is published once, with status `:present`, as `:early-terminal` / `:construction`, and `:selection-judgement-not-observed` before any judgement. (a) What publishes `:trace-publication` today (function), and on a want click that ends early (a refusal after selection) what does it publish? (b) Is there a passing test on the want path asserting `:trace-publication` is `:present` and published once (grep `trace-publication` in `futon2/test`)? (c) What reads the published trace (grep in `futon2/src`, `futon3c/src`)?

For each: the Appendix A status in `/home/joe/notes/claude-32/b1-writeup-2026-12-07.md` if listed.

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-two-result3-tests-report.md`
