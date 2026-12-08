# E-kimi-task-518 — item 13 R18 comparison discovery (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T07:02:15Z to kimi-4 as invoke-1796713335401-48451-d51fb07d

Clocked in by claude-27 for kimi-4 on 2026-12-08 (one Kimi task, one excursion, so the seat's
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
## Your item: item 13 — the R18 comparison section on a want click

Read-only. Nothing is edited; no test, click or store write.

Sources to read first: the Lean module(s) for R18 (grep `R18` under `/home/joe/code/mathlib4/DarkTower/WarMachine`, list every file with line counts; read docstrings and main definitions, do not paraphrase proofs); `futon2/holes/labs/wm-contract/wm-r-checklist.edn` entry `:wm/R18`, whole; the running record `/home/joe/code/futon2/holes/excursions/E-final-plop-before-next-click.md`: grep "R18" and read each passage (include "R18 comparison section", "C-R17", "r18-to-c32"); `TRACKER-wm-build.md` rows naming R18; the packet `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/r18-to-c32-bell.md` if present; `futon-aif-completeness.md` (find it under `futon2/holes`), the R18 sentence.

Answer, each tagged READ / PRINTED / INFERRED:

1. What R18 requires, in the contract's sentence and in the Lean: what is compared with what (name both sides and their types), and what the comparison yields. Quote the docstrings.
2. The Clojure that computes an R18 comparison today: namespace, function, inputs, output keys, and who calls it. Is it called on a click at all? On a want click? Trace from `full_loop_runner.clj` (the close, `publish!`, the certificate receipt) and from `scripts/futon2/report/war_machine.clj`.
3. On a want click, which of the comparison's inputs exist on the run record: for each input, the key and writer, or absent. Known candidates: the want selection's `:G` and `:chance` for the bound cascade (the prediction); the close's per-row before/after from `mission-observation` (the outcome); the click-test record under `wm-click-tests` (stood / refuted per row and pattern); the held zero-trial receipt written by `retain-token-outcome!`; `freeze-prediction` (which refuses on a want decision: say exactly what it needs and what the want decision lacks).
4. What the certificate receipt (`wm/apparatus_certificates.clj`) holds for R18 today: the row, verbatim.
5. The checklist's verdict and disposition for each R18 declaration, verbatim.
6. Is there an R18 value-check script (`scripts/wm_alignment_r18*.clj` or similar)? What function does it exercise, and is that function reached on a want click?

At the end: a table comparison side | Lean name | want-click value (key, writer) or none; and what a build would have to decide, as facts. No recommendations.

Write the report to `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-item13-r18-report.md`.
