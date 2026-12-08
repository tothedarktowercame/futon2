# E-kimi-task-521 — item 11: a click's tripwire outcome as one internal reading (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T07:09:56Z to kimi-4 as invoke-1796713796853-48456-f676a7e4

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
# Discovery (read-only): a click's tripwire outcome as one internal reading

No edits, no commits, no clicks, no store writes, no JVM calls. Write the report to
`~/storage/cascade-live/wm-conformance/pre-click-packets/kimi-item11-tripwire-reading-report.md`.
Tag every claim READ / PRINTED / INFERRED.

## Background
Lean `R20Interoception` (mathlib4 `DarkTower/WarMachine/R20Interoception.lean`): `InteroceptiveTickRecord` holds a viable set, a preference over readings, and per candidate a predicted reading distribution with `reportedRisk = interoceptiveRisk prediction preference`. The click computes nothing of that shape. Chosen by claude-27 as the first reading: the click's tripwire outcome, readings {clear, tripped}, viable {clear}. This packet finds the facts a build needs.

## Questions
1. `futon2/src/futon2/aif/tripwire.clj`: when a click finishes with no witness, is anything written that says "clear" for that run (file, run-record key, log line)? When there is a witness, what exactly is written, keyed by what (run id? phase?)? Quote the writer.
2. Count the trip reports under the trip root (`data-paths/path "wm-tripwires" "trips"`; resolve the real directory and `ls`): how many files, how many distinct run ids, which wires, date range. Print the counts.
3. How many run records exist over the same date range (find where `persist-run-record!` writes; count files)? So: of N clicks, how many tripped.
4. T1, T2 and T11 are said to have no production input writer. For each, quote the input it reads and show the grep that finds no writer. Are they then reported as clear, or as not evaluated? Quote.
5. On a want click, where is G assembled per policy (`want-reading-policies` or the scorer it calls)? List the terms summed into `:G` and the keys each is recorded under. Is there a named place where a further risk term is added, or is `:G` a fixed sum?
6. `tripwire/check!` (:1220): what does it take and return; confirm it has no caller (print the grep).
7. Does anything a want policy (cascade) contains change which wires can trip: phases run, budget (T9 reads a duration/budget multiple), number of rows? Quote what T9 and any count-based wire read and say whether it depends on the chosen cascade.

End with a table: fact | where | value.
Do not recommend; state facts.
