# E-kimi-task-556 — S6: size the deletion of the judge from a click (read only)

**Requisition:** in-progress — dispatched 2026-12-09T06:55:46Z to kimi-4 as invoke-1796799346949-49316-8eff6512

Clocked in by claude-27 for kimi-4 on 2026-12-09 (one Kimi task, one excursion, so the seat's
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
# Read only: what it takes to delete the judge from a click (sizing for box S6)

You edit nothing under /home/joe/code. You run no War Machine click, no reload, no store write.
Write your report to `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-size-s6-judge-report.md`
BEFORE your final reply. Mark every statement READ, PRINTED (give the command) or INFERRED. "Cannot determine" is an
acceptable answer; say what you would need.

Background: on a click the choice is made by the want path (`full-loop-runner/run-want-selection`). The judge
(the runtime's `:judge-fn`: selection-judge -> generate-war-machine -> judge) still runs once per click in
`full-loop-runner/run-aif-readings`; its "readings" are copied by `with-aif-readings` using `aif-reading-keys`
and recorded by `aif-readings-cell`. The owner has ruled that the judge is to be deleted from the click and that
its code is dead code that need not be kept working. This read sizes that deletion. It proposes no design.

## Premises (step 0)
P1 `full_loop_runner.clj` has `aif-reading-keys`, `aif-readings-cell`, private `run-aif-readings`, `with-aif-readings`.
P2 `run-opportunity-core!` calls `run-aif-readings` before `run-want-selection`.

## Questions
Q1. In `futon2/src`: every call site of `run-aif-readings`, `with-aif-readings`, `aif-readings-cell`, and every
    read of the run-record key `:aif-readings` or of a key in `aif-reading-keys` taken FROM the click's judgement
    AFTER `with-aif-readings` merged it. For each reader: function name, what it does with the value, and whether
    the click would throw, refuse, or just record an absence if the key were missing. A table.
Q2. Which of those readers sit between selection and the close of a click such that removing the readings changes
    what the click DOES (not just what it records)? Name each and say what changes. In particular: the trace append
    (`trace/write-trace!`, `finalize-accumulation`, `finalize-scan-learn`), `publish-observed-selection!`,
    the R20/run certificate, `choice-facts`, the tripwire, the close.
Q3. The `:judge-fn` in the runtime (`full_loop_runtime.clj`): who else calls it or `selection-judge` besides
    `run-aif-readings`? Is `outer-select/select` (the choice of task) dependent on anything the judge computes?
Q4. In `futon3c/src`: grep for `aif-readings`, `judge-route`, and the reading keys' consumers (status pages, report
    cards, live graph). List files and functions.
Q5. Tests: list the test namespaces under `futon2/test` that reference `run-aif-readings`, `aif-readings`,
    `:judge-fn` or `selection-judge` (file and count of references). Do not read them all; the list and counts.
Q6. `scripts/futon2/report/war_machine.clj` `judge` and `generate-war-machine`: are they called from anywhere that is
    NOT the click (reports, pages, other scripts)? List callers outside `full_loop_runtime.clj`.
Q7. Suggest NO plan. Instead give the natural cut lines you observed: groups of call sites that could be removed
    together without the others (for example: "the call in run-opportunity-core! plus with-aif-readings"), each
    with the readers that would then see an absence.

Final reply: the report path; the number of non-test readers in Q1; the answer to Q2 in three lines.
