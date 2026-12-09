# E-kimi-task-557 — WM box R16 sizing read (click result read back by next choice)

**Requisition:** in-progress — dispatched 2026-12-09T07:14:33Z to kimi-2 as invoke-1796800473461-49368-286e57dc

Clocked in by claude-11 for kimi-2 on 2026-12-09 (one Kimi task, one excursion, so the seat's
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
# Read: box R16, a click's result comes back as an observation the next choice reads

Box sentence (SHOTS, R16): "what a click changed outside is read back by the next click's choice; needs S1, S2, S4 and R12; and a test click that builds its work through the constructor production uses (today none does); and a settled answer to what the close of a click checks: today the author is asked for every compiled step, and the close checks none of them".

Q1. The close of a want click (`full_loop_runner.clj` `close-core!` and what it calls): list every check it makes, each with what it compares and what happens on failure (refuse, record, nothing). Which of the "compiled steps" the author is asked for does the close verify, if any?
Q2. What does the code call "success" of a click? Every place a click's outcome is classified (keywords like :succeeded, :closed, :outcome, :verified). Table: function, values, who reads the value.
Q3. What a want click changes outside the process (files written, commits, store writes, mission files). For each, does any function the NEXT click's want choice calls read it? Trace from `run-want-selection` and `want-cascade-acceptance/score` inputs backwards.
Q4. Tests that run a click and build its work through the production constructor (the function production uses to construct the action). Name the constructor; list tests that use it versus a stub.
Q5. Lean: grep `mathlib4/DarkTower` for modules naming close, outcome, observation-return, or R16; list module names and their main statements (one line each).
Q6. What a build would have to decide.

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-size-r16-report.md`
