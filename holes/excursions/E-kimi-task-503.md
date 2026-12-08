# E-kimi-task-503 — model steps without a want-path counterpart (R2 R9 R12 R17 R18 R20, B6), read-only discovery

**Requisition:** in-progress — dispatched 2026-12-08T06:20:47Z to kimi-2 as invoke-1796710847362-48412-99e5dfa2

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

## Your item: the model steps that have no running counterpart on the want path (items 8, 9, 11, 13, 14, 12)

From the record's earlier list: 8 = R2 observation on the want path; 9 = R12 and the R17 habit rule; 11 = R20 risk; 13 = R18 comparison; 14 = R9 chain check; 12 = B6 certificate assembler. Grep the record for each ("R2 observation", "R12", "R17", "R20 risk", "R18 comparison", "R9 chain", "B6") to find what was written when each was listed.

For EACH of R2, R9, R12, R17, R18, R20, answer in a table row and then in a short paragraph:
1. What the R-number is: quote its definition from `wm-r-checklist.edn` and name the Lean declaration(s) it points to (module and name).
2. What ran before the 2026-12-07 merge that corresponded to it (function, file), per the record's Appendix A section.
3. What, if anything, on the want path today computes something for it: name the function, or say "nothing found" and how you searched.
4. What inputs it would need on a want click, and whether those inputs exist in the close judgment or run record today (for example the `:want-outcome` map written at close: grep `want-outcome-record` in `want_execution.clj`).
Then:
5. Which of the six share inputs or outputs with each other (for example: does R18's comparison read R2's observation? does R20 read what R12 writes?). Draw the dependencies as a list of "X needs Y" lines, each with the source that says so.
6. B6 certificate assembler: what is it meant to assemble, from which R-numbers, and what exists of it today?
7. What would a build have to decide, and in what order could the six be built so that each can be tested without running a click?

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-group3-report.md`
