# E-kimi-task-513 — item 10: rows R3 R4 R6 R7 R13 re-read against the want path (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T06:43:57Z to kimi-4 as invoke-1796712237418-48441-351ea473

Clocked in by claude-27 for kimi-4 on 2026-12-08 (one Kimi task, one excursion, so the seat's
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
## Your item: item 10 — rows R3, R4, R6, R7, R13 re-read against the want path

The tracker (`/home/joe/code/futon2/holes/labs/wm-contract/TRACKER-wm-build.md`, row B2 and the rows B2-R3, A-R7, C-R4, A-R6, C-R13) read these rows on 2026-12-07 against a click that still had the judge path. That path was removed from selection the same day (`e8c237186`, `9ed6072bd`); the judge now runs only as a recorded reading (`run-aif-readings`, cell marked `:read-by-selection false`). Re-read each row against today's code.

For EACH of R3, R4, R6, R7, R13:
1. Quote the row's catalogue title and its todo text from `holes/labs/wm-contract/wm-r-checklist.edn`, and the Lean declarations it points to with their verdicts.
2. Quote the tracker row for it and the OPTIONS-wm.md row (`| R3 |`, etc.) with any choice marked.
3. On a want click today (entry `full-loop-runner/run-opportunity-core!`, then `run-want-selection`, `want-reading-policies`, `want-cascade-acceptance`, `want-cascade-scoring`, `want-execution`): which function computes the row's quantity, if any? Is the result read by the selection, only recorded, or not computed? Name the function and the record key.
4. Does the row's value check script (`scripts/wm_alignment_r<N>*.clj`, if any) call a function that a want click reaches, or one that only the recorded reading or nothing reaches?
5. One line: what is the difference between what the row's Lean says and what the want click does.

Then a table: row | computed on a want click by | read by selection? | value check covers a reached function? | the difference in one line.

At the end: what a build would have to decide per row. No recommendations.

Write the report to `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-item10-rows-report.md`.
