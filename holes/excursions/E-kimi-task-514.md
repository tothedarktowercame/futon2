# E-kimi-task-514 — item 5 B4 fitted squares: Lean and write-up against the want path (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T06:45:42Z to kimi-2 as invoke-1796712343008-48442-a6e6959a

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
## Your item: item 5 — B4, the click builds its plan from fitted squares

Sources to read first, whole: `/home/joe/code/futon2/holes/labs/wm-contract/B4-fitted-squares-on-the-click.md`; tracker rows A3 and B4 in `holes/labs/wm-contract/TRACKER-wm-build.md`; the record sections that mention "fitted squares" (grep the running record; include the section where Joe rejected a leave-one-out proposal as the causal account, and "PC-N10"); the Lean modules `/home/joe/code/mathlib4/DarkTower/WarMachine/FittedSquarePattern.lean` and `FittedPolicyG.lean` (docstrings and the main definitions; do not paraphrase proofs).

B4 has four parts: (a) fit each chosen pattern to the work as a square; (b) form the cascade from the fitted squares, joined on shared tokens; (c) score that cascade by G; (d) record, per square, what it contributes to the work.

For EACH part (a), (b), (c), (d):
1. What the write-up and the Lean say the part is: quote the defining sentence and name the Lean definition (module, name, the types of its inputs and output).
2. What the want path does today that is nearest to it. Trace from `futon2.aif.want-recruitment-reading` (the reading that recruits rows and patterns), `futon2.aif.want-cascade/cascades` (forms cascades from a recruitment record), `futon2.aif.want-cascade-acceptance/score` and `want-cascade-scoring` (G), to `want-execution`. For each: the function, what it takes, what it returns (the keys), and where the result is recorded on the run record.
3. The difference, as a list of facts: what the Lean's value has that the Clojure value lacks, and the reverse. In particular: is a "square" (the four corners; the record calls them IF, HOWEVER, BECAUSE, THEN or similar: use the write-up's own words) present in any want-path value, or only a pattern id with rows? What are "shared tokens" in the Lean, and is there a join on them in `want-cascade/cascades`, or a different join (say which)?
4. Which stored things already hold fitted squares or occurrences (grep `occurrence_square_registry.clj`, `occurrence-square`, "fitted" in `src`), who writes them, and whether a want click reads them.

Then:
5. Joe's words on the causal account (part d): quote them exactly from the record, with the section heading, including what he rejected and why.
6. What `FittedPolicyG` leaves unstated (its docstring or the record may say: for example where the counts come from).

At the end: a table part | Lean definition | nearest want-path function | present / partly / absent; and what a build would have to decide, as facts. No recommendations.

Write the report to `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-item5-b4-report.md`.
