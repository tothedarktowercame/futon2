# E-kimi-task-509 — what still closes untyped on a want click, read-only discovery

**Requisition:** in-progress — dispatched 2026-12-08T06:29:40Z to kimi-3 as invoke-1796711380139-48428-fb85ba80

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

## Your item: what would still close `:untyped-failure` on a want click

Follow-up to E-kimi-task-504 (your report: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-item16-report.md`). Chosen since: the removed rule `phase-kind-failure` is restored at the selection catch only, so a selection-phase throw with a keyword `:kind` is named by it. This task lists what stays untyped after that.

1. List the phases of a want click in order (from `full_loop_runner.clj`: the `run-phase!` calls or equivalent), with the function each phase runs.
2. For each phase, list the `ex-info` throw sites reachable from it whose ex-data has no `:failure-kind` and no `:outcome` (follow requires one level into the namespaces the phase's function calls; say where you stopped following). For each: namespace, function, the message, the ex-data keys, and whether it has a keyword `:kind`. Mark each as: "named after the restoration" (selection phase, has `:kind`), "untyped: no kind", "untyped: has kind but outside the selection phase", or "converted by a catch before close" (name the catch).
3. Separately list non-`ex-info` throws you can see (`(throw (IllegalStateException. …))`, assertion failures, `slurp` of a missing file, `edn/read-string` of bad input) on those paths, with the function.
4. For the namespaces you named in your first report's "what I may have missed" (`substrate.clj` throws and their callers), enumerate the callers reachable from a want click.
5. Count: how many sites in each mark, per phase. A table.

No design. End with what a build would have to decide.

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-untyped-residual-report.md`
