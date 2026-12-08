# E-kimi-task-538 — S3 check: do three futon3c readers of an action's precedence ever see the want cascade

**Requisition:** in-progress — dispatched 2026-12-08T20:05:15Z to kimi-2 as invoke-1796760315550-48655-6652149e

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
# Check only (read-only; no edit, no commit): do three futon3c readers ever see the War Machine's current action, and what do they do with its pattern order?

## Background
In futon2 the War Machine's click now chooses a "want cascade": an action with `:kind :want-cascade` whose `:precedence` is a map `{:co-apply {:units [...] :descent [] :patterns {unit -> pattern map}}}`. Before 2026-12-07 the chosen action came from "the judge" and its `:precedence` was a vector of pattern maps. In futon2 the function `futon2.aif.learning-trial/patterns-of` (file `~/code/futon2/src/futon2/aif/learning_trial.clj`) now returns the patterns in order for both shapes, and `pattern-ids-of` their ids. futon2 is on futon3c's classpath.

Three places in `~/code/futon3c/src` still read an action's `:precedence` as a vector:
- `loop_learning.clj`, function `enacted-cascade-pattern` (near line 94)
- `live_recommendation.clj`, function `first-acting-pattern` (near line 52)
- `war_machine_pilot.clj`, function `first-acting-pattern` (near line 261) and a line near 604: `{:patterns (vec (:precedence chosen))}`

Find the files with `grep -rn "first-acting-pattern\|enacted-cascade-pattern" ~/code/futon3c/src`.

## Questions (answer each; tag every claim READ = you read it in code, PRINTED = output of a command you ran, INFERRED)
1. For each of the four sites: quote the expression that reads `:precedence`. Say what it returns for a vector of pattern maps, and for the map `{:co-apply {...}}` (work it out from the expression; `(first m)` on a map gives a map entry `[:co-apply {...}]`).
2. For each site: where does the action it reads come from? Trace back from the function's argument to its callers until you reach either (a) a run record read from disk (which key path?), (b) the judge's decision computed in process (which function computes it?), or (c) something else. The question that matters: can this site ever be handed the want cascade the click chose, or does it only ever see the judge's own decision? Note: since futon2 commit `7fc7bc224` the run record's `[:decision :chosen :precedence]` holds a vector of pattern ids, not the map.
3. For each site: who calls it and what is done with the result? One step out: written to a file (which), shown in a prompt or page (which), or used in a decision (which).
4. Is each site reached by code that runs today? List callers; say if a caller is itself uncalled (grep for it in `~/code/futon3c/src`, `~/code/futon3c/scripts`, `~/code/futon2/src`, `~/code/futon2/scripts`).
5. Are there other reads of an action's or chosen decision's `:precedence` in `~/code/futon3c/src` not in the list above? `grep -rn ":precedence" ~/code/futon3c/src | wc -l` and list the files with a count each; for each file say in one line whether it reads a selected action's precedence.

## Bad case
If you find a test for any of the four sites under `~/code/futon3c/test`, say what shape of `:precedence` its fixture uses.

## Reply
Write the full answer to `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-s3-futon3c-readers-report.md`. "Cannot determine" is an acceptable answer for any row; say what you looked at. Then reply with a ten-line summary.
