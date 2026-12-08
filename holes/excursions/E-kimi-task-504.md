# E-kimi-task-504 — untyped failure at close, read-only discovery

**Requisition:** in-progress — dispatched 2026-12-08T06:20:47Z to kimi-3 as invoke-1796710848175-48413-61c00c87

Clocked in by claude-27 for kimi-3 on 2026-12-08 (one Kimi task, one excursion, so the seat's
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

## Your item: 16 — a failure with a bare `:kind` closes as `:untyped-failure`

Record text: "16 (G3) bare `:kind` names a failure: a registry or substrate error was named; it now closes `:untyped-failure`, classed as a machine failure. No replacement."

Questions:
1. Where is `:untyped-failure` assigned at close (function, file)? What exactly does it test to decide a failure is untyped?
2. Before the 2026-12-07 merge, which code named a failure from a bare `:kind` (use `git log -S` on the relevant keyword, and the record's Appendix A section)? Quote the removed code's rule.
3. Which throw sites reachable on the want path throw `ex-info` with `:kind` and no `:failure-kind` (or whatever key the close reads)? List them by namespace and function, with the `:kind` values. Say how you searched and what you may have missed.
4. What happens downstream to an `:untyped-failure` close: injury ledger entry, repair class, self-heal? Name the functions.
5. Is there a test that pinned the old behaviour (named failure from `:kind`)? Is it deleted, failing, or still passing?
6. What would a build have to decide?

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-item16-report.md`
