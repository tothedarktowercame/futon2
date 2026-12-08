# E-kimi-task-520 — item 14: which R9 chain inputs a want click can supply (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T07:09:55Z to kimi-3 as invoke-1796713796006-48455-5ecddf6a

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
# Discovery (read-only): which inputs of the R9 chain check a want click can supply

No edits, no commits, no clicks, no store writes, no JVM calls. Write the report to
`~/storage/cascade-live/wm-conformance/pre-click-packets/kimi-item14-r9-inputs-report.md`.
Tag every claim READ / PRINTED / INFERRED.

## Background
Your E-kimi-task-517 report: `futon2.aif.r9-checker/check-independence` (src/futon2/aif/r9_checker.clj) matches Lean `EngineeringIndependenceChain.checkIndependence` step for step (17 steps), but nothing on a click calls it or writes its inputs. Chosen by claude-27: the certificate's R9 line carries this checker's outcome, with its inputs built from the want click's own author and reviewer jobs; a step whose input the click cannot supply is a typed refusal on the line, never a default.

## Questions
1. List the checker's input map exactly: every key it reads, with the step(s) that read it and the refusal keyword when it is missing or wrong (quote the code).
2. For each key: on a want click, what value could supply it, and where is that value today? Look at the run record written by `persist-run-record!` (futon2 `src/futon2/aif/full_loop_runner.clj`), the author-dispatch and reviewer-dispatch phase records, the Agency job records (`GET /api/alpha/invoke/jobs/<id>` shape, read from futon3c source only, do not call it), the review receipt, and the trace. Give the key path and the writer function, or "none".
3. Use one existing want click record or hermetic test fixture as the example (name the file) and print, for each checker key, the value found or "absent".
4. `machine-pre-enact-authorization/verify-pre-enact` already builds this input map once. How does it build each key, and from what? Could the same builder be fed from a run record?
5. The bootstrap anchor step: what is the anchor, where is it kept, and does anything on a click have it?
6. Where in a want click would the check have what it needs earliest: before enactment, after review, or only at close? Name the phase.

End with one table: checker key | step | source on a want click (path, writer) or none.
Do not recommend; state facts.
