# E-kimi-task-525 — classify the remaining failing tests of full-loop-runner-test by cause (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T08:52:33Z to kimi-2 as invoke-1796719953052-48508-4312970f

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
# Question: why does each remaining failing test in `full-loop-runner-test` fail?

A baseline run of `futon2.aif.full-loop-runner-test` (254 tests, 251 failing assertions, 15 errors) is logged at `/home/joe/notes/claude-32/td-before-flr.log`. The test source is `/home/joe/code/futon2/test/futon2/aif/full_loop_runner_test.clj`. claude-32's notes on a first few are `/home/joe/notes/claude-32/testdebts-2026-12-08.md` and `/home/joe/notes/claude-32/td-why.log`.

Leave out these, which are already being handled: `cancelled-author-closes-distinctly-from-build-failure`, `grounded-attempt-without-author-card-is-an-incomplete-deliverable`, `review-evidence-correction-is-opt-in-and-pre-falsifier-only`, `grounded-author-feature-card-is-persisted-and-rendered`, `invoke-exception-author-job-is-retried-once`, `genuine-falsifier-refusal-is-amended-once-and-then-closes`, `prompts-name-role-specific-limb-evidence-deposits`.

For every other test with a FAIL or ERROR in the log:
1. Its name, the count of failing assertions and errors, and its first failing assertion with expected and actual as the log prints them.
2. Which entry helper it calls (`runner/run-opportunity!` directly, `want-run`, `run-feature-card-attempt`, `run-token-feature-card-attempt`, other), and whether it passes `:want-selection? true` or a `:want-mission`. READ from the test source.
3. A group, from what the log prints, not from a guess: (A) abstains at `:no-outer-selection` (does not use the want seam); (B) closes `:build-failed` with `:before-revision-mismatch` / `:revision-authority-missing` or another sign that the want selection is the stub mission `M-test` while the fixture serves another mission; (C) asserts a behaviour of the removed selector (judge); say which key or function it names and whether `git grep` finds that name in `src`; (D) other: say what the log shows.
4. A table of counts per group, and the list of errors (not failures) with their exception class and message.

Also: does the record `E-final-plop-before-next-click.md` or `OPTIONS-wm.md` already name a set of known failing runner tests (grep "37", "known failing", "b37")? If so, which of the tests above are in that set and which are not.

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-failing-runner-tests-report.md`
