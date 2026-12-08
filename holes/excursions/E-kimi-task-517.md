# E-kimi-task-517 — items 11 (R20 risk) and 14 (R9 line) discovery (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T06:55:45Z to kimi-3 as invoke-1796712945049-48445-76443858

Clocked in by claude-27 for kimi-3 on 2026-12-08 (one Kimi task, one excursion, so the seat's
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
## Your items: item 11 (the R20 interoceptive risk on a want click) and item 14 (the R9 chain line)

Read-only. Nothing is edited; no test, click or store write.

### Item 11 — R20 risk

Sources to read first: `/home/joe/code/mathlib4/DarkTower/WarMachine/R20Interoception.lean` and `EngineeringTripwires.lean` (docstrings and main definitions; do not paraphrase proofs); `futon2/holes/labs/wm-contract/TRACKER-wm-build.md` row B5 and the text of item 11 in the running record `/home/joe/code/futon2/holes/excursions/E-final-plop-before-next-click.md` (grep "R20 interoceptive risk"); `wm-r-checklist.edn` entry `:wm/R20`; the Clojure tripwire namespace (find it: grep `tripwire` under `futon2/src/futon2/aif`), whole.

1. What the Lean says the interoceptive risk is: the definition (module, name, input and output types), what it is a risk of, and what it requires of a run. Quote the docstring.
2. The Clojure: for each of the 13 tripwires, its name, what it reads, and what it yields when it fires. Which function evaluates them at a phase event (`evaluate-wire`, `observe!`), and where the results are kept (atom, run record key, file). `tripwire/check!` has no caller: what would it do if called, and how does that differ from what the phase-event evaluation does?
3. On a want click (trace from `emit-phase!` in `full_loop_runner.clj`): which phase events occur, so which wires are evaluated when; what each wire reads on a want record that does not carry the old selection's fields (for each wire: its input present, or absent and then what it yields). PRINTED from an existing hermetic want test click's record if a test builds one: the tripwire part of the record, verbatim.
4. Is any number computed that the Lean would call the risk (a chance, a count, a KL)? Or only fired / not fired per wire?
5. The checklist's verdict and disposition for each R20Interoception declaration, verbatim.

### Item 14 — R9 chain line

Sources: the Lean module(s) for R9 (grep `R9` in `mathlib4/DarkTower/WarMachine`; there is a directory `machine-contracts-2026-09-16-r9` — say what it holds); `wm-r-checklist.edn` entry `:wm/R9`; the record's item 14 text (grep "R9 chain check" and "R9 line"); the packets `C-R9-lean.md` and `C-R9-pair.md` under `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/` if present there (else say so).

6. What the R9 chain is in the Lean (definition and docstring quoted), and what "the R9 line" on a certificate would state.
7. Which values on a want click's run record are the links of that chain (key and writer for each), or none.
8. The checklist's verdict and disposition for each R9 declaration, verbatim.

At the end: for each item, a table Lean statement | want-click value (key, writer) or none; and what a build would have to decide, as facts. No recommendations.

Write the report to `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-item11-item14-report.md`.
