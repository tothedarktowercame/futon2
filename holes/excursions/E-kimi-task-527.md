# E-kimi-task-527 — four failing runner tests: is the behaviour each pins still in src, removed by which commit, replaced by what (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T09:04:06Z to kimi-4 as invoke-1796720646499-48517-8edce82b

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
# Question: four failing runner tests that assert something the want path may no longer have

In `/home/joe/code/futon2/test/futon2/aif/full_loop_runner_test.clj`. Background: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-failing-runner-tests-report.md` (groups B, C, D). Joe's rule (2026-12-07): no old test is deleted until its behaviour is replaced or shown still running. So for each test the question is: what behaviour does it pin, is that behaviour still in `src`, and if not, which commit removed it and what replaced it.

1. `ordinary-bare-selection-close-is-refused` expects `:guardrail-refusal` / `:selected-want-contract-missing`. `git grep selected-want-contract-missing src` prints nothing today (checked by claude-27). Find the commit that removed it (`git log -S'selected-want-contract-missing' -- src`), quote the removed code and the commit message's reason, and say what a "bare selection" (a selection with no want contract) now does on the want path: which function refuses it, with what kind. Is that refusal pinned by a passing test (name it)?
2. `opt-in-judgement-transform-runs-inside-the-selection-phase`: `:judgement-transform-fn` is gone from `src`. Same questions: removing commit, reason, who used the option outside tests (grep `futon3c/src`, `futon2/scripts`, `futon3c/scripts` for `judgement-transform`), and whether anything on the want path lets a caller alter the selection inside the selection phase.
3. `selection-checkpoint-keeps-controller-decision-without-fixture-selector`: `:strategic-selection-fn` / `:strategic-selection-invoke-fn` are gone from `src`, but `:controller-decision` is still there. What writes `[:checkpoints :selection :judgment :controller-decision]` today, on the want path (function name), and what does it hold? Is the test's second claim (no fixture selector runs) now true by construction? Is the first claim (the checkpoint keeps the decision) pinned by another passing test?
4. `outer-enactment-pin-survives-selected-entry-and-construction`: it calls `#'runner/selected-entry` and `runner/construct-selected-action` directly with `token-loop-exercised-decision`. Which decision shapes does `selected-entry` build an entry from today (READ the `cond`)? Which shape does the want path pass it (follow `run-want-selection` to the call)? Is "the outer enactment pin reaches the entry and the construction" pinned by a passing test on the want path (grep `:outer-enactment` in `futon2/test`)?

For each: also say whether the Appendix A section of the record (`grep -n "Appendix A by behaviour"` in `E-final-plop-before-next-click.md`) lists the behaviour, and under what status.

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-four-runner-tests-report.md`
