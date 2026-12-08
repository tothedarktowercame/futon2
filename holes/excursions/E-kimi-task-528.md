# E-kimi-task-528 — when a click stopped being able to select a repair, why, and what does repair work now (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T09:16:34Z to kimi-2 as invoke-1796721394822-48531-3537530f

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
# Question: when did a click stop being able to select a repair, why, and what does the repair work now?

claude-32 printed (notes `/home/joe/notes/claude-32/testdebts-2026-12-08.md`, section on group A; log `/home/joe/notes/claude-32/td-gA-try1.log`): eleven tests in `futon2/test/futon2/aif/full_loop_runner_test.clj` build their judgement with `explicitly-selected-repair-judgement` (the judge picks `{:type :repair-machine-failure}` or `:revalidate-historical-repair`). The code they cover (deferred completion, historical verification, the repair stop-line) runs only when the selected action is a repair (`futon2/src/futon2/aif/full_loop_runner.clj`, `repair-action?` and the `stop-line` binding near :9866). On the want path the selection is always a want cascade. `repair-entry` in that file carries the comment "Retained for explicit repair callers; ordinary clicks no longer divert here"; `historical-revalidation-entry` has no caller in src.

Answer from source and git history:
1. `repair-entry`: which commit added that comment and removed its caller on the click (`git log -S"ordinary clicks no longer divert here"`, `git log -S"repair-entry"` on the file)? Quote the commit message's reason. Same for `historical-revalidation-entry`'s last caller.
2. Before that commit, how did a click come to select a repair (which function diverted, on what condition)? After it, and after the want-path commits of 2026-12-07 (`4b34a46ec`, `9ed6072bd`, `708a2bbc1`), is there any caller in `futon2/src`, `futon2/scripts`, `futon3c/src`, `futon3c/scripts` that can make `run-opportunity!` run with a repair action selected? List "explicit repair callers" if any exist.
3. What handles an open machine failure today: follow the failure finding (`:repair-system-record-fn`, the injury ledger, self-heal / medic code; grep `self-heal`, `medic`, `repair/class` in `futon2/src/futon2/aif` and `futon3c/src`). Which process makes the repair commit, and does any of it go through `run-opportunity!`?
4. For each of these behaviours, say whether its code is reached today by a mission (want) click, only by a repair-selected click, or by something else, naming the function and the condition: (a) deferred author completion (`:deferred-completion-job-terminal`, `:deferred-completion-artifact-missing`, `-artifact-ref-malformed`, `-provenance-missing`); (b) recoverable late author / late review completion; (c) historical verification (`:historical-verification-awaiting-validation`, the completion marker); (d) `:repair-action-not-traced`; (e) a recovered review rejection handing the line to one review finding.
5. What the record says: grep `E-final-plop-before-next-click.md`, `OPTIONS-wm.md`, `/home/joe/notes/claude-32/b1-writeup-2026-12-07.md` (its "Appendix A by behaviour" G-rows) and `futon2/holes/labs/wm-contract/*.md` for "repair-entry", "repair route", "repair-machine-failure", "divert". Is the repair route listed as a behaviour that went with the old selector, and under what status? Is there a ruling by Joe on repairs and clicks (also grep "out-of-band", "self-heal")?
6. The Lean model: grep `/home/joe/code/mathlib4/DarkTower` for "repair" and say in one line each what the hits state.

At the end: what a build would have to decide. No designs.

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-repair-route-report.md`
