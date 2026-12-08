# E-kimi-task-510 — group 3 follow-up: five undetermined facts on the want path (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T06:32:19Z to kimi-2 as invoke-1796711539477-48431-0f74ee03

Clocked in by claude-27 for kimi-2 on 2026-12-08 (one Kimi task, one excursion, so the seat's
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
## Your item: five facts your first report (E-kimi-task-503) could not determine

Your report is `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-group3-report.md`; its section 6 lists what was not determined. This packet asks for those, traced in code. For each question, follow the value back from where it is read to the code that produces it on a want click (entry: `futon2.aif.full-loop-runner/run-want-selection`, then `futon2.aif.want-execution`), naming each function on the way. Stop when you reach a function that sets the value, or say where the trace ends.

1. `retain-token-outcome!` in `full_loop_runner.clj` (called near the close; it runs `attempt-learning/pattern-receipt` and `learning-trial-ledger/record!`). It is guarded by `cohort?` and an action occurrence. On a want click: what sets `cohort?`, what sets the action occurrence, and is the call reached? If it is reached, what does `pattern-receipt` receive for a want action (which patterns, which Booleans), and does anything on the want path read `learning-trial-ledger` afterwards?
2. Beta and `:missing-e`. The record (grep "missing-e") says Beta is `{:status :absent :reason :missing-e}` on every real click. Where is that value computed, is that code reached on a want click, and what reads the result? Separately: does anything in want selection (`want_reading_policies.clj`, `want_cascade_scoring.clj`, `run-want-selection`) read a habit prior E or a precision, or is the choice the minimum of G alone? Quote the comparison.
3. `:observation-locators` on a want entry. What sets it (your report names `selected_mission_contract.clj`), is that code reached on a want click, and is `fold_cascade/realize` then called with it? If `observation/observe` runs on a want click, which channels does it return and what reads them.
4. Tripwires. Where is the set of enabled tripwires configured (env var, request key, file), what is its value when nothing is configured, and is `tripwire/evaluate-wire` reached on a want click with that default?
5. The enactment record that the habit rule reads (the record says its checker verdict, operator answer and use flag are all typed absences; grep "typed absences" near "increment"). Which function writes that record, is it reached on a want click, and where would each of the three fields come from if it were not absent (name the producer, or say none exists).

For each: a table row (question, answer in one line, READ/PRINTED/INFERRED) and then the trace as a list of `path` + function names.

At the end: for each of the five, one line saying whether the answer changes anything in section 3 (dependencies) of your first report.

Write the report to `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-group3b-report.md`.
