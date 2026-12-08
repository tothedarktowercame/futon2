# E-kimi-task-523 — item 13: Lean concrete-value theorems for the want click's own scorer (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T07:23:24Z to kimi-3 as invoke-1796714604125-48468-be4b3236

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
# Discovery (read-only): which Lean theorems state concrete values a same-value script could compare with the want click's own scorer

No edits, no commits, no clicks, no store writes, no JVM calls, no `lake build`. Write the report to
`~/storage/cascade-live/wm-conformance/pre-click-packets/kimi-item13-lean-values-report.md`.
Tag every claim READ / PRINTED / INFERRED.

## Background
kimi-5 (E-kimi-task-522): of the want click's own quantities only novelty (`cascade-coapply-g/beta-novelty`) has a same-value script calling the function the click calls. These have none:
- `futon2.aif.want-cascade-acceptance/acceptance-chance` and `/score` (`:acceptance-chance :chance :want-term :novelty :G`)
- `futon2.aif.want-free-energy/chance`, `/want-term`, `want-effect`
- `futon2.aif.pattern-belief/advance`, `/history` (test-history mean)
- `futon2.aif.want-execution/tie-at-minimum`
A same-value script needs, per stated input, a Lean value that is a theorem. This packet finds what Lean already has.

## Questions
1. For each Clojure function above: read it (futon2 `src/futon2/aif/`), and write its formula in one line with its refusals.
2. In mathlib4 `DarkTower/` (start with `WarMachine/WantFreeEnergy*.lean`, `WantEffect`, `ValueCheckInstances.lean`, `SelectionDraw`, `PatternTheta`, anything the checklist `futon2/holes/labs/wm-contract/wm-r-checklist.edn` points at under rows R5, R16, R19, cascade-scoring, novelty): which definition states the same quantity? Quote name, file, line, and signature. If two candidates exist, list both.
3. For each such definition: which theorems or `example`s evaluate it at concrete numbers (a closed value on the right-hand side)? Quote each statement. These are the stated inputs a script could reuse.
4. Where the Lean has a definition but no concrete-value theorem, say so. Where the Lean has no definition of the quantity at all (for example: the acceptance chance of a cascade as a function of per-pattern means and shared rows; the Beta mean from stood/refuted counts with prior (1,1); the exact-tie stop), say so, and name the nearest declaration.
5. For `acceptance-chance`: describe exactly what it computes from `row->patterns` and `theta` (the docstring says the sum has 2^rows terms). Is it a product over patterns, inclusion-exclusion over rows, something else? Give a two-row worked example by hand with the numbers.

End with a table: Clojure function | Lean definition or none | concrete-value theorems (count, names) | what is missing.
Do not recommend; state facts.
