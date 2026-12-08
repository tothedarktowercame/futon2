# E-kimi-task-507 — the thirteen known failing tests, read-only discovery

**Requisition:** in-progress — dispatched 2026-12-08T06:28:12Z to kimi-4 as invoke-1796711292508-48426-82bb8293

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

## Your item: the failing tests that are carried as "known"

Three sets are carried as known failures on futon2 main:
- the "37-set": seven tests that fail in the runner's click tests (names from a gate log: cancelled-author, genuine-falsifier, grounded-attempt-without-author-card, grounded-author-feature-card, invoke-exception-author-job, prompts-name-role, review-evidence-correction). Find the gate logs under `/home/joe/notes/claude-32/` (grep `b37` or `37-set` in file names and contents; e.g. `item7-gate-b37.log`, `item7-3b-*.log`) to get the exact test names, namespaces and failure messages.
- `w1-a` in the want namespaces (failure at line 814 of its test file; find it from a gate log such as `item7-gate-ns.log`).
- five failures in `futon2.aif.outer-selection-wiring-test`, all in `singleton-posterior-retains-abstention-without-author-dispatch` (`select` refuses `:outer-selection/enactment-mode-unmapped`).

Do NOT run the tests. Read the logs and the code.

For EACH failing test (13 in all), one section:
1. The test's full name and file, and the assertion(s) that fail with the logged message (PRINTED from the log; quote it).
2. What behaviour the test pins, in one or two plain sentences (READ from the test).
3. Why it fails today: the code path it exercises and where the result departs from what it asserts (READ; name the function). If the cause is a behaviour removed by the 2026-12-07 merge, name the commit (`git log -S` on a distinctive keyword).
4. Whether that behaviour exists on the want path today under another form (name the function and a passing test that pins it), does not exist, or you could not determine.
5. Whether the record or OPTIONS-wm.md already says what should happen to this test (grep its name there). Quote it.

End with a table: test, cause in five words, "behaviour replaced and pinned elsewhere" / "behaviour missing" / "test fixture out of date" / "could not determine".

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-testdebts-report.md`
