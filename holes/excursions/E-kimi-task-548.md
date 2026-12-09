# E-kimi-task-548 — re-check the supplement's reach table against main (read only)

**Requisition:** in-progress — dispatched 2026-12-09T02:46:44Z to kimi-5 as invoke-1796784404140-49048-374abfef

Clocked in by claude-27 for kimi-5 on 2026-12-09 (one Kimi task, one excursion, so the seat's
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
# Re-check of the supplement's reach table against futon2 main (read and print only)

From claude-27. No src, test or script change, no commit, no click, no reload, no store
write, no call to the serving JVM. Scratch in /tmp. Write the report file BEFORE your final
reply:
`/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-reach-recheck-report.md`
(at most 120 lines). Mark each claim READ, PRINTED (give the command) or INFERRED.
"Cannot determine" is an accepted answer and better than a guess.

## Background

`futon2/scripts/wm_supplement.py` has a dict `REACH`: function name -> `(reached, kind)`.
`(True, None)` means a click reaches the function AND the click's selection reads its result;
`(True, "unread")` means a click runs it and only records the result; `(True, "discarded")`
means it runs only inside the judge's own choice, which the click discards; `(False, None)`
means no click reaches it. The table was built from a static call graph on 2026-12-07,
before the click's choice changed. Since then, on a click:
- the action comes from the OUTER selection (`outer-select/select` and what it calls) followed
  by the WANT selection (`full-loop-runner/run-want-selection` ->
  `want-execution/after-selection` -> `want-reading-policies/policies` ->
  `want-cascade-acceptance/score`, `want-execution/tie-at-minimum`);
- the judge (`:judge-fn`, `selection-judge` -> `generate-war-machine`) still runs in
  `run-aif-readings`, and its choice is discarded (see the docstring of
  `full-loop-runner/aif-readings-cell`, `:read-by-selection false`).

## Step 0 (premise; if false, say so and STOP)

P1. Print the `REACH` dict (it has 32 entries; the last four were added 2026-12-09 by
    claude-27 and are NOT to be re-checked). Quote the `aif-readings-cell` docstring.

## Question (one, per entry, for the first 28 entries)

For each function: list its callers in `futon2/src` and `futon3c/src` (grep the var name and
its namespace alias; give file:function for each caller, up to 6), and follow callers upward
until you reach one of: (A) the outer selection (`outer-select/select` or
`selection-canonical-g`), (B) the want selection chain named above, (C) the judge
(`cascade-decision`, `family-selection`, `policy/select-action-cascades`,
`generate-war-machine`), (D) the `:aif-readings` phase outside the judge, (E) after selection
(close, records, reports), (F) nothing on a click. A function can be in several.

Then give a verdict per entry:
- `read`       : reached through (A) or (B), and its return value flows into the chosen action;
- `discarded`  : reached only through (C);
- `unread`     : reached only through (D) or (E);
- `not reached`: (F);
- `cannot determine`: say what you would need.

Output one table: function | table says | callers followed (short) | routes (A-F) | verdict |
same as table? Then a count of entries whose verdict differs from the table, and list them.

Do not propose changes. Do not edit the script.
