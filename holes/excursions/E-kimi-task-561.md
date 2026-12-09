# E-kimi-task-561 — WM box S1 remaining readers after judge deletion

**Requisition:** in-progress — dispatched 2026-12-09T07:14:36Z to kimi-4 as invoke-1796800476972-49372-3ee9abf5

Clocked in by claude-11 for kimi-4 on 2026-12-09 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Read-only discovery for claude-11 (War Machine, futon2)

You are reading code and records to answer questions. You change nothing: no file edits anywhere under `/home/joe/code`, no git commands that write, no HTTP POST, no test runs that write outside `/tmp`, no click, no dispatch to other seats. Reads only: files, `git log`/`git show`/`git grep`, grep.

Rules for the report:
- Write it to the file named at the end of this packet. Your reply text is trimmed, so the file is the answer; the reply is three lines saying where the file is and the main finding.
- For every claim give `path` and the name of the function or heading it comes from (a line number may be added but is not enough on its own).
- Mark each claim as READ (you opened the file and it says so), PRINTED (you ran a read-only command and it printed so) or INFERRED.
- "I could not determine this" is a valid answer and is preferred to a guess. Say what you searched.
- Do not propose designs and do not choose between options. List facts and, at the end, what a build would have to decide.
- Plain words. No importance words ("key", "crucial", "load-bearing").

Context you need: the running record is `/home/joe/code/futon2/holes/excursions/E-final-plop-before-next-click.md` (long; grep it, do not read it whole). Since 2026-12-07 the War Machine's click takes the "want path": after outer selection, `futon2.aif.full-loop-runner/run-want-selection` and `futon2.aif.want-execution`. The older selector (the judge) still runs once per click for "readings" in `run-aif-readings`, and is being deleted from the click (box S6, piece 1 in progress); treat everything on the judge path as going away and do not report on it beyond naming it as judge-path; the record's section "Appendix A by behaviour" (grep that heading) lists behaviours that went with it. The item list being worked is in that record; item numbers below refer to it. Options already chosen are in `/home/joe/code/futon2/holes/labs/wm-contract/OPTIONS-wm.md`. The Lean model is under `/home/joe/code/mathlib4` (grep `DarkTower`); the R-number checklist is `futon2/holes/labs/wm-contract/wm-r-checklist.edn` (find it with `find /home/joe/code/futon2 -name wm-r-checklist.edn`).

The page these boxes are drawn on: `/home/joe/code/futon2/scripts/wm_supplement_page.py` (`SHOTS`, `EDGES`) and `/home/joe/code/futon2/scripts/wm_supplement.py` (`REACH`: whether the choice reads a function). A box is green when the Lean that states the requirement is read against the code a click runs AND the click's choice reads that code's result. Settled 2026-12-09 (OPTIONS rows dated today): F at the want choice is common to all cascades and cancels; the choice is the strict minimum of G; precision equals its carried value.
# Read: which of S1's 15 remaining readers disappear when the judge is deleted from the click

S1 left 9 named readers of the saved run record and 6 named readers in futon3c plus one report script on a list frozen 2026-12-09 00:40Z. Find that list: grep the running record for "00:40Z" and "S1". The judge deletion (S6) is sized in `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-size-s6-judge-report.md` (read it whole): piece 1 removes the readings phase and the run record's `:aif-readings` key; piece 2 removes the runtime's `:judge-fn`, `selection-judge`, `selected-judgment`.

Q1. Print the 15 (+1) readers as listed. For each: what it reads (keys), and whether every key it reads is produced only by the judge path (then it vanishes or must be deleted with S6), only by the want path, or both.
Q2. For the readers that survive S6: what each one needs from the want choice that it does not get today.
Q3. What a build would have to decide.

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-size-s1-after-s6-report.md`
