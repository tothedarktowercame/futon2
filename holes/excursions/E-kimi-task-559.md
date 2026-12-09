# E-kimi-task-559 — WM boxes R10 R11 sizing read (unattended running, shared budget)

**Requisition:** in-progress — dispatched 2026-12-09T07:14:34Z to kimi-5 as invoke-1796800475046-49370-64923ce7

Clocked in by claude-11 for kimi-5 on 2026-12-09 (one Kimi task, one excursion, so the seat's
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
# Read: boxes R10 (runs without an operator) and R11 (a shared budget among agents)

R11 sentence: "two steps; not on a click: a shared budget is checked among agents". R10 has no shot yet; its arrows say it needs S5 (no identical repeat), R20 (faults noticed) and R11.

Q1. How clicks are started today without a person: scripts, units, loops (e.g. `futon2/scripts/wm_click_repair_loop.py`, systemd units named wm-*). For each: what starts it, what stops it, what it does on a refused or failed click.
Q2. Every place a click or a loop waits for, or asks for, an operator ("go", approval, manual step). List them.
Q3. Budget: any code that counts or limits spend (tokens, jobs, seats, time) across agents; where the counts live; whether a click reads them before choosing or dispatching.
Q4. Checklist rows R10 and R11 in `wm-r-checklist.edn` and their Lean entries; one line each.
Q5. What a build would have to decide.

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-size-r10-r11-report.md`
