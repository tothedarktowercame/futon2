# E-kimi-task-549 — sizing read for box R15 (read only)

**Requisition:** in-progress — dispatched 2026-12-09T06:11:54Z to kimi-2 as invoke-1796796714731-49224-c2e75d4e

Clocked in by claude-27 for kimi-2 on 2026-12-09 (one Kimi task, one excursion, so the seat's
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
# Sizing read for box R15 (read and print only)

From claude-27. BOX: `R15` (checklist row `:wm-r/R15`).

Page sentence for "done": "the click's choice reads a prior over cascades from what was done before, or the page states with a passage why this rule has none"

Box-specific notes (checked by claude-27 unless marked):
- Since 2026-12-09 `full-loop-runner/want-selection-precision` records `want-uniform-habit` (every cascade takes E = 1.0; Lean `PrecisionFromObservation.uniform_habit_prior`; Parr 2022 B.13 has no E; Da Costa 2020 eq. 10).
- `futon2.aif.cascade-prior/habit-masses` is in REACH as discarded (only the removed judge read it).
- `futon2.aif.want-selection-census` now counts validated selections per cascade key. Say whether any passage defines the habit E from such counts (Friston 2017, Da Costa 2020 on learning E), and quote it.
- Extra question Q7: the arrow on the page says 'a click works on one task handed down from a longer-running level'. Which function hands the task down today (outer selection), and does it give the click any prior over cascades?

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-size-r15-report.md`

## The read (same for each box; BOX and its page sentence are given above)

No src or test change, no commit, no click, no reload, no store write, no call to the serving JVM or to
futon1b. Scratch in /tmp. WRITE THE REPORT FILE BEFORE YOUR FINAL REPLY (at most 120 lines). Mark each
claim READ, PRINTED (give the command) or INFERRED. "Cannot determine" is an accepted answer.

The supplement page (`futon2/scripts/wm_supplement_page.py`, list `SHOTS`) gives each box a sentence
saying what "done" is. A box is green when the Lean named on its checklist row is read against a
Clojure function that the click's choice actually reads. "The click" is the want path:
`futon2.aif.full-loop-runner/run-opportunity!` -> `run-want-selection` ->
`futon2.aif.want-execution/after-selection` -> `futon2.aif.want-reading-policies/policies` ->
`futon2.aif.want-cascade-acceptance/score`; then construction, close, and (after close)
`futon2.aif.want-click-trial/run-click-test!`. The table that says which functions the click reaches
is `REACH` in `futon2/scripts/wm_supplement.py`.

Step 0 (premises; print, and if one is false say so and go on):
P1. Print the BOX row from `futon2/holes/labs/wm-contract/wm-r-checklist.edn`: its `:id`, the number
    of `:lean` entries, and for each entry its declaration, `:against` function and verdict. Print the
    row's `:clojure` functions.
P2. For each `:against` and `:clojure` function: its `REACH` entry (or "not in REACH").

Questions:
Q1. For each function in P1: is it called on the want path above? Give the chain of callers by
    function name from `run-opportunity!` (or from `run-click-test!`, or from futon3c's click service),
    or say "no caller on the want path" and name the callers it does have (grep for the var name across
    `futon2/src`, `futon2/scripts` and `futon3c/src`; list every caller, not the first).
Q2. What does the want path compute TODAY for the thing this box is about? Name the function, quote its
    docstring, and say which inputs it reads. If nothing on the want path computes it, say so.
Q3. Literature. In `futon2/holes/labs/wm-contract/refs/*.txt`, find the passage that states what this
    box requires (start from the citations in the Lean modules' headers). Quote it with file and line
    numbers. If the Lean header says no passage was found for something, repeat that.
Q4. The gap, as facts: list each thing the box's page sentence requires that Q1 and Q2 show is not there.
Q5. What a build would have to decide (a list of questions, not answers), and the functions a build
    would touch (names only).
Q6. Does any part of "done" need data from a click that has run (as opposed to a test)? Say which.
