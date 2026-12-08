# E-kimi-task-505 — stop on a tie on the want path, read-only discovery

**Requisition:** in-progress — dispatched 2026-12-08T06:20:48Z to kimi-4 as invoke-1796710848904-48414-95912166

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

## Your item: 18 — stop on a tie

Record text: "18 (G7) stop on a tie: the check runs and cannot fire, since the want decision has no posterior; the want tie rule picks one and goes on. Joe's 10-18 ruling: a tie means missing ingest."

Questions:
1. Find Joe's ruling of 2026-10-18 on ties (grep the record, `futon2/holes/labs/wm-contract/`, and files named `RULING-*`). Quote it with its file and heading. If you cannot find the words themselves, say so.
2. Where is the tie check that "runs and cannot fire" (function, file)? What does it read, and why can it not fire on a want click?
3. Where is the want tie rule that "picks one and goes on" (look in `futon2.aif.want-cascade-acceptance`, `want-execution`, `want-reading-policies`)? What does it compare, what counts as a tie (exact equality? a margin?), and how does it pick?
4. What does the Lean model say about a tie in selection (grep the DarkTower modules for `tie`, `argmin`, `unique`)? Quote the statement names.
5. With an empty test history (every pattern at the Beta(1,1) prior), how often would two candidate cascades have exactly equal acceptance chance? Answer from the scorer's formula and from any stored test-click records you can find; say which.
6. Which tests cover the tie check and the tie rule today?
7. What would a build have to decide?

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-item18-report.md`
