# E-kimi-task-506 — the interpretation ask, read-only discovery

**Requisition:** in-progress — dispatched 2026-12-08T06:20:49Z to kimi-5 as invoke-1796710849707-48415-df2b9059

Clocked in by claude-27 for kimi-5 on 2026-12-08 (one Kimi task, one excursion, so the seat's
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

## Your item: 15 — the interpretation ask

Record text: "15 (G1) interpretation ask: a click short of an interpretation or time slice asked, then selected in the same click, and kept question and answer on the record. Installed, unread. No replacement."

Questions:
1. What was the interpretation ask before the 2026-12-07 merge: which function decided a click was "short of an interpretation or time slice", whom it asked and how, and where question and answer were kept on the record? Use the record's Appendix A section and `git log -S`.
2. "Installed, unread": which code is still installed (namespace, function), and show that nothing on the want path reads it (say how you searched).
3. On the want path today, what happens when a selected mission has no current interpretation (look at `want-mission-inputs`, `want-recruitment-inputs`, `want-authoring-inputs` in `full_loop_runner.clj`, and the stale-interpretation-pin handling recorded under `:refused-sources`, commit `b2a6019b4`)? Refused, abstained, or continues? Quote the refusal kinds.
4. Is there a recorded ruling on what a click should do when the interpretation is missing or stale (grep OPTIONS-wm.md and `RULING-*` files)? Quote it.
5. Which tests pinned the old ask? Deleted, failing or passing?
6. What would a build have to decide?

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-item15-report.md`
