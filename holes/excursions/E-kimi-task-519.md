# E-kimi-task-519 — item 10 checklist chains per declaration for R3 R4 R6 R7 R13 (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T07:04:19Z to kimi-5 as invoke-1796713459744-48453-edef4e8c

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
## Your item: item 10 follow-up — the checklist chains for R3, R4, R6, R7, R13, declaration by declaration

Read-only. Nothing is edited. This produces the table claude-27 will edit the checklist from.

Background (kimi-4's report `kimi-item10-rows-report.md`, read it first): on a want click the judge runs once for its readings only (`run-aif-readings`, cell `:read-by-selection false`); the outer selection (`outer-select/select`) chooses the mission and reaches `compare-at-horizon`; the want level (`want-execution/after-selection`) chooses the cascade by `want-cascade-acceptance/score`. The checklist's chains for these rows were written when the judge's choice was the click's choice.

Source: `/home/joe/code/futon2/holes/labs/wm-contract/wm-r-checklist.edn`, entries `:wm-r/R3`, `:wm-r/R4`, `:wm-r/R6`, `:wm-r/R7`, `:wm-r/R13`, whole. Also the value-check scripts named in those entries (`scripts/wm_alignment_r3.clj`, `r4*.clj`, `r6*.clj`, `r7*.clj`, `wm_alignment_cascade_scoring.clj`): the header comment of each, verbatim.

For EACH declaration listed in each of the five entries:
1. Its id (module and name), and verbatim: its `:reached-from-click` chain (or whatever key holds the chain), its `:read-against-click` verdict and disposition if present.
2. The Clojure function at the end of the chain. Open it and its callers (READ) and place it in exactly one of: (J) reached only inside `run-aif-readings` (the recorded judge run); (O) reached at the outer selection; (W) reached on the want path (`run-want-selection` / `after-selection` / the close); (N) not reached on a want click. Give the call path you followed, with file and function names.
3. Whether the function's result is read by a selection (outer or want) on a want click: yes with the reader's name, or no.

Then for each value-check script: which function it exercises, and that function's place (J / O / W / N).

At the end: one table, a row per declaration: entry | declaration | chain as written | place (J/O/W/N) | read by selection (which) | chain still true as written (yes / no: what is no longer so). Count per entry how many are J, O, W, N.

Write the report to `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-item10-checklist-chains-report.md`.
