# E-kimi-task-565 — S6 piece 3: want-path counterparts for rows that lost the judge

**Requisition:** in-progress — dispatched 2026-12-09T08:52:53Z to kimi-2 as invoke-1796806373149-49571-168ebe5a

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
Requisition: E-final-plop-before-next-click — S6 piece 3: want-path counterparts for rows that lost the judge

Background: since futon2 main 4f0a9f9c0 a War Machine click no longer calls the judge
(`scripts/futon2/report/war_machine.clj` `generate-war-machine`). The click's route is the want
path: `full_loop_runner.clj` `run-want-selection`, `want-execution/after-selection`,
`want-cascade-acceptance/score`, `want-reading-policies`, `pattern-belief/history`,
`want-selection-precision`, `want-entry-thetas`, and the close (`want-cascade-close-checks`).
The checklist `futon2/holes/labs/wm-contract/wm-r-checklist.edn` has rows R2 (observation
vector), R3 (belief update), R5, R6 (policies and selection), R7 (precision), R12 (slower loop),
R15 (hierarchy / habit prior), R17, and cascade-scoring; the Lean pointers of these rows that
were read against judge-only functions are now `:verdict :old-path`.

Question, per row (R2, R3, R5, R6, R7, R12, R15, R17, cascade-scoring): on futon2 main as it is
now, which function(s) on the want path compute the thing the row names, if any? For each give
file:function, one sentence on what it computes, and whether the want selection READS its
result (say how you know: the call site). If nothing on the want path computes it, say
"none" and name the nearest function that does it off the click.

Read the row's `:done` / title text in the checklist edn first so you answer the row's own
question. Mark each claim READ (you read the code) or INFERRED. No edits anywhere. Write the
answer to `~/storage/cascade-live/wm-conformance/pre-click-packets/kimi-s6p3-want-counterparts-report.md`
as a table plus one short paragraph per row.
