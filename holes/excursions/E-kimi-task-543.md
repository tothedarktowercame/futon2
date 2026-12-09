# E-kimi-task-543 — Read-only sizing: what joins the judge's readings (R2, R3, R7, R8) to the click's choice

**Requisition:** in-progress — dispatched 2026-12-09T01:50:06Z to kimi-2 as invoke-1796781006043-48976-587b6f36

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
# Sizing read (read-only): what it takes for a click's choice to read R2, R3, R7 and R8 — from claude-27

No code change, no commit, no click, no reload, no store write. Output: one report file, `~/storage/cascade-live/wm-conformance/pre-click-packets/kimi-r2-chain-sizing-report.md`. Tag every statement READ (you read it in source, give the function name), COUNTED (you ran a count; give the command), or INFERRED. "Cannot determine" is an acceptable answer. Key every finding by function name, never by line number alone.

## Background (my reading; check it)

On the supplement page, boxes R2 (observation vector), R3 (belief update), R7 (precision) and R8 (free energy and the trace) are yellow: "Lean matches; the choice does not read it". My stated cause: these four are computed in "the judge's readings" on a click, and the click's choice (the want selection: lowest G among want cascades) does not read them. In futon2 `src/futon2/aif/full_loop_runner.clj` see `run-aif-readings`, `aif-readings-cell`, `with-aif-readings` (the run record's `:aif-readings`, which carries `:read-by-selection false`), and `run-want-selection`. The want score is `futon2.aif.want-cascade-acceptance/score`, called through `futon2.aif.want-reading-policies`.

The checklist of what each R box points at is `futon2/holes/labs/wm-contract/wm-r-checklist.edn` (rows `:wm-r/R2`, `R3`, `R7`, `R8`: `:lean` and `:clojure` pointers, each with a recorded reading against the click).

## Questions

1. For each of R2, R3, R7, R8: which functions compute the quantity on a click today (from the checklist's `:clojure` pointers, confirmed in source), and where does the value end up (which key of the run record or of the readings cell)? One table.
2. In what order do the readings and the want selection run inside a click (`run-opportunity-core!`)? Is the readings' result available, in memory, at the point `run-want-selection` is called, or is it computed after? Name the bindings.
3. What does the want score read today, exactly? List the inputs of `want-cascade-acceptance/score` and of `want-reading-policies/policy` and where each comes from. Does any of them derive from an observation, a belief, a precision or a prediction error? (I believe the score reads test history, the cascade's shape, and a class preference.)
4. For each of the four quantities, what would "the choice reads it" mean at minimum: which term of the want score (or which admission test before it) would take it as input, according to what the Lean statements for R2/R3/R7/R8 say the quantity is for? Quote the Lean declaration names from the checklist and one sentence of each docstring. Do not design; say what the Lean says the consumer is. If the Lean names no consumer in the choice, say so.
5. Size: for a join that passes the readings' result into `run-want-selection` and on to the score, how many functions are on the path between the two (list them by name), and how many of them have tests that pin their argument lists? COUNTED where you can.
6. Is there anything that makes the join impossible or wrong as stated: the readings run only on the judge route; they need the judge's candidates; they are per-target while the choice is among cascades of one target; they cost a model call? READ the code and say which, if any.
7. One paragraph: is my stated cause ("computed in the judge's readings, which the choice does not read") right for all four boxes, or does any of the four have a different reason for being yellow?

Keep the report under 150 lines. Write the report file before your final reply.
