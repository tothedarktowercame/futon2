# E-kimi-task-537 — input population per stage of a click: n processed of N existing

**Requisition:** in-progress — dispatched 2026-12-08T15:42:50Z to kimi-2 as invoke-1796744570124-48597-0aac11b5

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
# Question (read-only): how many inputs does each stage of a click process, out of how many exist?

Purpose: a stage that runs on a token input is a facade. For each stage below give two numbers, n (what the stage processed on a real click) and N (what exists for it to process), with where each number comes from. No edit, no click, no test run.

Use the most recent production click made on the current path (after 2026-12-07 22:00Z). Find it: `ls -t ~/code/futon2/data/wm-runs | head`, `~/storage` run directories, `curl -s localhost:7070/api/alpha/wm/click` (read only; do not POST), and the notes `~/notes/claude-32/*2026-12-0[78]*.md` which name run ids. Say which record you used and its time. If there is no production click on the current path, say so, and take n from the code's own bound (a constant, a `take`, a filter) instead, marked INFERRED.

Stages (the selection is `run-want-selection` in `~/code/futon2/src/futon2/aif/full_loop_runner.clj` ~:3446, calling `futon2.aif.want-execution/after-selection`, the recruitment and reading namespaces `want_recruitment*.clj`, `want_reading_policies.clj`, `want_cascade_scoring.clj`, `want_cascade_acceptance.clj`, `mission_hole_wants.clj`, `mission_observation.clj`):
1. Missions: how many missions are candidates for a click, of how many mission files exist (`futon*/holes/missions/M-*.md`, the mission registry)? What narrows them (a focus setting, an allow-list, a single configured mission)?
2. Wants / holes: for the chosen mission, how many open rows are read as wants, of how many open rows the file has?
3. Patterns: how many patterns can recruitment draw on, of how many pattern files exist under `~/code/futon3/library` (count `*.flexiarg`)? What narrows them?
4. Cascades (policies): how many are built and scored, and what bounds that number?
5. Reader seat readings: how many rows / policies get a reading, of how many were recruited?
6. History the scorer reads: how many test-history records feed the acceptance chance (`:test-history-records`), of how many test or trial records exist on disk (`data/wm-learning-trials`, any pattern-trial store)?
7. Observation at close: how many holes are observed before and after, of the mission's open rows?
8. Learning: how many beliefs or counts are updated by the click's result, of how many exist?
9. The judge's readings (`run-aif-readings`): how many observation channels and entities does it read, of how many are defined?

One row per stage: n, N, source of n (record path and key, PRINTED), source of N (command, PRINTED), what narrows it (READ, file and function). "Cannot determine" is acceptable; say what stopped you.

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-population-report.md`
