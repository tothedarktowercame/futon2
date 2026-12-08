# E-kimi-task-511 — short items follow-up: six producers to locate (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T06:39:07Z to kimi-5 as invoke-1796711947100-48435-aa23cc14

Clocked in by claude-27 for kimi-5 on 2026-12-08 (one Kimi task, one excursion, so the seat's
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
## Your item: six producers your first report (E-kimi-task-508) did not locate

Your report is `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-checksrows-report.md`. For each question below, trace from the named thing to the function that produces or would hold it, on a want click (entry: `futon2.aif.full-loop-runner/run-opportunity-core!`, then `run-want-selection`, then `futon2.aif.want-execution`; outer selection is `futon2.aif.outer-select`).

1. Item 20. `run-aif-readings` calls the installed `:judge-fn` (`full_loop_runtime.clj`, the map built near `:judge-fn (fn [days] ... (selection-judge opts days)`). Read `selection-judge` and whatever it calls to the end: does the value it returns hold `:render-data` or `:data`, and does `aif-readings-cell` give `:status :computed` for it? Name what each depends on (a file, a store read, an env switch). Answer: on a production want click, is `:scan-report/state` filled, yes, no, or depends on X.
2. Item 2 (PC-W1). In `src/futon2/aif/want_free_energy.clj`, functions `chance` and `want-term`: what do they return when an effect value is 0, and when the expected chance is 0? Compare with the Lean `WantFreeEnergy` in `/home/joe/code/mathlib4/DarkTower/` (grep `WantEffect`, `inadmissibleRisk`, `clickWantSchedule`): quote both. Does the Clojure refuse where the Lean refuses? Which test pins it.
3. Item 3 (PC-C3). The record's line "One retry when the benefit read answers `refused` on a passing store-read failure" (grep "benefit read"). On today's click path, which function reads benefits from the store (try `outer_select.clj`, `operator_focus.clj`, grep "benefit")? What does it return on a store 503 or timeout? Is `operator-focus/get-page-with-retry` already on that path?
4. Item 1c. What "state" would a before/after digest on a click be taken over? Read `wm/apparatus_certificates.clj` around `(constant-row :liveness [:before-state :after-state :reported-live])`, the checklist's R10 row in `holes/labs/wm-contract/wm-r-checklist.edn`, and the Lean `TickOutcome` it points to (module and fields). Say what the Lean's before-state and after-state are, and whether any value on the click (belief state, store instant, run record field) has that type.
5. Item 1d. Open claude-32's PC-R2′ discovery report (`~/storage/cascade-live/wm-conformance/pre-click-packets/PC-R2prime-discovery-report.md`) and list the readers it sorted as display-only. For each: does it still exist in `src`, what does it read today, and does that field exist on a want click's run record.
6. Item 6. Where is `policy-prefix-evidence/prefix-f` called (all callers)? Is any caller reached on a want click? What does `holes/labs/wm-contract/INSTANCE-R8-prefix-F.md` say the check is (quote the numbers and the sentence that states the check).

For each: one table row (answer in one line, READ/PRINTED/INFERRED), then the trace as `path` + function names. "I could not determine this" with what you searched is a valid answer.

Write the report to `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-checksrows-b-report.md`.
