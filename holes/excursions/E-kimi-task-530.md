# E-kimi-task-530 — why two token tests fail on a real mission (standing evidence, token prediction)

**Requisition:** in-progress — dispatched 2026-12-08T09:37:31Z to kimi-2 as invoke-1796722651892-48544-b4847231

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
# Question: two runner tests that fail on a real mission for a reason not yet explained

In `futon2/test/futon2/aif/full_loop_runner_test.clj` (main, at or after `41a2870c4`). claude-32 tried both with `:real-mission? true` (helper `run-token-feature-card-attempt`, `real-mission-runner-options`) and left them unconverted; notes `/home/joe/notes/claude-32/testdebts-2026-12-08.md`, log `/home/joe/notes/claude-32/td-gAt-b2.log` (if not there, grep `td-gAt-b2.log` under `/home/joe/notes/claude-32` and `/tmp`). Read-only: do not edit, do not run a click. You may run a single test in your own process to print values, in a scratch copy only if you need to add `:real-mission? true` (worktree under `~/worktrees/futon2/<name>`, never the shared tree).

1. `measured-close-persists-standing-readback` (~:7754). With a real mission the outcome is `:incomplete`, failure-kind `:standing-evidence-insufficient` (raised at `src/futon2/aif/full_loop_runner.clj` ~:7476), where the test expects `:grounded-progress`. (a) What exact condition raises it, and which value in this run made it true (print it)? (b) Is that value something the test's fixture supplies for the stub mission but not for the real mission (a fixture gap), or something the want path produces differently from the judge path (a runner difference)? Say which, with the lines. (c) Do the 14 converted tests that reach `:grounded-progress` with a real mission pass through the same check, and why do they pass it?
2. `close-retains-token-mismatch-before-manifest-freeze` (~:8082). With a real mission `[… :token-outcome-prediction :status]` is `:refused` where `:frozen` is expected, then the token receipt count is 0 where 3 is expected. (a) What refuses the prediction (function, the refusal's kind and detail, printed)? (b) Fixture gap or runner difference, as above. (c) Does any passing test on a real mission assert a `:frozen` token outcome prediction?

For each: state READ / PRINTED / INFERRED per claim. "Cannot determine" is an acceptable answer; say what stopped you.

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-two-result2-token-tests-report.md`
