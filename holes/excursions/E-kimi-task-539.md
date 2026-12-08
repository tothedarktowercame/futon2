# E-kimi-task-539 — S1 part 2: check whether the judge certificate's q6 is the same fact as the want path's outer repeat comparison (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T21:26:35Z to kimi-2 as invoke-1796765195283-48675-e0895b84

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
# CHECK ONLY (no edits, no commits, no test runs that write to the repo): is the judge certificate's `:q6` the same fact as the want path's outer repeat comparison?

Repo: `/home/joe/code/futon2`, branch main. Read-only. Do not run a click, do not reload any JVM, do not write to any store.

## Why

`previous-run/terminal` and `previous-run/typed-outcome` (src/futon2/aif/previous_run.clj, near lines 598 and 612) read `[:selection-certificate :q6]` from a click's decision. On a current click the decision is made by the want selection (`run-want-selection` in src/futon2/aif/full_loop_runner.clj) and has no `:selection-certificate`, so they get nil. An earlier check INFERRED that the want-side counterpart is the outer repeat comparison (`:outer-repeat-comparison/state`, built for the runner's duplicate-run guard). Nobody compared the two.

## Questions (answer each; tag every claim READ = read in code with file and function name, or INFERRED; "cannot determine" is an acceptable answer, with what you would need)

Q1. Where is the certificate's `:q6` produced (look in src/futon2/aif/wm/cascade_decision.clj and what it calls)? List its keys and, in one line each, what each key states.
Q2. What exactly do `previous-run/terminal` and `previous-run/typed-outcome` read from `:q6`, and what do they write with it (which keys of the terminal carrier)? What do they write when it is nil?
Q3. Who reads those written keys one step out (grep src, scripts, and /home/joe/code/futon3c/src)? For each: what does it do when the key is nil?
Q4. Where is the outer repeat comparison produced, what are its keys, and where on a want click's decision, judgment or options is it available? Is it reachable from the arguments `previous-run/terminal` receives today?
Q5. Verdict, with reasons: (a) same fact under another name; (b) overlapping but different (say what differs); (c) unrelated. Do not recommend a change; say what a reader of `:q6` would get wrong if handed the outer repeat comparison.
Q6. `full_loop_runtime/reselect-q6-refusal` (src/futon2/aif/full_loop_runtime.clj near line 1251) reads `[:judgement :decision :selection-certificate :q6]` from a judge it calls itself. Is it reached on the production click path today? Name the caller chain or say there is none.

## Report

Write the answers to `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-s1-q6-compare-report.md`. Name things by function and key, not by line alone. End with a list of what you read and what you did not read.
