# E-kimi-task-547 — R12: is the write-then-read-then-score round trip held by a test (read only)

**Requisition:** in-progress — dispatched 2026-12-09T02:36:48Z to kimi-4 as invoke-1796783808061-49036-655ecf2b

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
# R12 check: does a test hold the round trip "one click's test result changes a count the next click's scorer reads"? (read and print only)

From claude-27. No src or test change, no commit, no click, no reload, no store write, no
call to the serving JVM or to futon1b. Scratch in /tmp. Write the report file BEFORE your
final reply:
`/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-r12-check-report.md`
(at most 100 lines). Mark each claim READ, PRINTED (give the command) or INFERRED.
"Cannot determine" is an accepted answer.

## Background (checked)

- Read side: `futon2.aif.full-loop-runner/want-test-history` has three sources: opts
  `:test-history-records`; `:pattern-trial-store :read` (through
  `futon2.aif.pattern-trial-read/history-as-of`); otherwise typed absence.
- Write side: `futon2.aif.want-click-trial/run-click-test!` runs one closed click's test and
  writes trials through `futon2.aif.pattern-trial-write`. futon3c launches it after a click
  closes only when env `FUTON_WM_TEST_READER_AGENT` is set.
- The scorer `futon2.aif.want-cascade-acceptance/score` takes `pattern -> {:stood :refuted}`.
- On the supplement page R12 (learning) says: "0 beliefs or counts changed by a click's result".

## Step 0 (premises; if one is false, say so and STOP)

P1. Quote the docstrings of `run-click-test!`, `pattern-trial-read/history-as-of`, and the
    function in `pattern_trial_write.clj` that sends the batch.
P2. Print the `:wm-r/R12` entry's keys in
    `futon2/holes/labs/wm-contract/wm-r-checklist.edn`, the number of its Lean entries, and
    each one's declaration, `:against` and verdict.

## Questions

Q1. Chain by function name: from a closed click to a trial edge in the store (write), and
    from the store to the `test-history` given to `score` on the NEXT click (read). For each
    hop name the function and the file. Where is the hand-over between the two (what key,
    what instant)? Quote the lines that decide which trials an as-of read includes.
Q2. Tests: list every test that exercises (a) the write alone, (b) the read alone, (c) write
    then read through one store (real or in-memory fake; say which), (d) write, read AND the
    scorer's result changing. Give namespace and test name. For (c) and (d), say what stands
    in for futon1b and whether the fake checks the edge shape the real store would.
Q3. If no test of kind (d) exists: name the smallest set of existing functions a test would
    call to do it, in order. Do not write it.
Q4. On the futon3c side: quote the code that launches the click test after close
    (`launch-click-test-after-close!` or as named), the condition under which it launches,
    and what happens to a failure (logged where, typed how). Which test pins it?
Q5. Is a trial ever counted twice or lost? Quote the edge id rule and the rule for a record
    that is only partly in the store. Which tests pin these?
Q6. The R12 row's Lean entries (from P2): is any read against a function on this chain? Is
    there a Lean declaration in `~/code/mathlib4/DarkTower/WarMachine` that states the count
    update (stood + 1, refuted + 1 per trial) — grep `PatternTheta`, `thetaOf`, `successes`.
    Name, module, docstring first sentence, and the literature passage cited.

Do not propose code. Report what you found.
