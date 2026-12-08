# E-kimi-task-515 — item 12 B6 certificate record shape discovery (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T06:52:26Z to kimi-5 as invoke-1796712746377-48443-c84bd27f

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
## Your item: item 12 — the run certificate assembler (B6): what one certificate line holds today

Read-only. Sources to read first, whole: `/home/joe/code/futon2/src/futon2/aif/wm/apparatus_certificates.clj` (253 lines); every `src/futon2/aif/wm/wm_alignment*.clj` or other file under `src/futon2/aif` whose name contains `alignment` or `certificate` (list them all, with line counts); in the running record `/home/joe/code/futon2/holes/excursions/E-final-plop-before-next-click.md` the passages that mention "22 certificate lines" (around lines 2782-2836) and claude-32's table of rows; `holes/labs/wm-contract/TRACKER-wm-build.md` rows B5 and B6; the Lean module for R20 (grep `mathlib4/DarkTower/WarMachine` for `R20`, read docstrings and main definitions, do not paraphrase proofs); memory note text quoted here: "R20 assembles the run certificate" (Joe, 2026-10-05).

Answer, each tagged READ / PRINTED / INFERRED:

1. `apparatus-certificates/receipt`: the exact shape of its return value (top-level keys; the shape of one row; every distinct row constructor such as `constant-row` and `absent`, with what each takes and returns). Print one whole receipt from an existing test if one builds it.
2. For each row the receipt builds: its node (R-number), whether it is a constant absence, computed from the run record, or computed from something else (say what), and the fields it names. One table, every row.
3. Who calls `receipt` and where its result is written on a run record or file. Is it reached on a want click? Trace from `full_loop_runner.clj` or the close.
4. The 22 certificate lines: list them as the record names them (claude-32's table names 14 rows; say which 8 are not named), and for each say which receipt row it corresponds to, or none.
5. What the Lean R20 module says a certificate is: the structure or definition, its fields, and what it requires of each line (present with a value, or a typed absence). Quote the docstring sentences.
6. The existing typed absences in the receipt: the exact reason keywords used, and whether any row distinguishes "not built" from "built but did not run on this click" from "ran and refused".
7. Which want-path values already on the run record would fill a row that is a constant absence today. For each candidate, the run-record key and the function that writes it. Known candidates to check: the want selection record with its G and `:test-history-source`; `:observation-locators` and the per-row before/after read at close; the tripwire evaluations; the click-test record under `wm-click-tests`; the tie stop's operating condition `:want-tie-at-minimum`.

At the end: a table certificate line | receipt row today | source on a want click (key and writer) or none; and what a build would have to decide, as facts. No recommendations.

Write the report to `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-b6-record-shape-report.md`.
