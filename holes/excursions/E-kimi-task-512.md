# E-kimi-task-512 — item 22 checkpoint collision trace and item 4 admission field trace (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T06:42:45Z to kimi-3 as invoke-1796712165111-48438-5e555563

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
## Your items: two short traces (item 22 and item 4)

### A. Item 22 — the history checkpoint collision

The record (grep "checkpoint collision" in the running record; first at the section "00:53Z 2026-12-08 — class (iii) trial") says: "an on-production history checkpoint collision closes `:untyped-failure` at `:selection-world` with no phase error (a fixture effect here; whether a production retry can hit it is not checked)". A second instance is mentioned a few sections later (grep "ArityException").

1. What is `:selection-world` (a phase, a breakpoint name, a record key)? Where is it set (grep `selection-world` in `/home/joe/code/futon2/src`).
2. Which function writes a "history checkpoint", what is its file or store key made from, and which throw is the "collision" (quote the `ex-info` and its ex-data keys; does it carry `:kind`, `:failure-kind` or `:outcome`).
3. Why was it a fixture effect in the trial (what did the fixture reuse)? On a production click, what would have to repeat for the same key to be written twice: a retry within one click, a second click with the same run id, a resumed click? For each, say whether the code allows it, with the function that decides.
4. Which catch, if any, sits between that throw and the close.

### B. Item 4 — PC-C4 admission checks

The packet table in the record (grep "PC-C4") says: "Admission checks: no closed item in the field; every open excursion admitted; an excursion with a parent edge reports its parent | a field fixture with one closed item is refused by name".

1. Where is the click's field of candidate items built today? Start at `futon2.aif.outer-select` (the docstring near "The admitted field in Giraffe rank order") and follow to the producer: which function lists the items, from which source (Giraffe run file, store read, `futon3c.cascade.live-r1`), and where an item's open/closed status comes from.
2. Is there any place on that path where a closed item is filtered or refused today (name it), or none?
3. How does an excursion appear in the field (its type or id form), is there a parent edge type in the store or the Giraffe run for excursions (name it), and does any code read it.
4. What does "every open excursion admitted" compare: which list of open excursions exists to compare the field against?

For each question: answer in one line with READ/PRINTED/INFERRED, then the trace as `path` + function names. "I could not determine this" with what you searched is a valid answer.

Write the report to `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-item22-item4-report.md`.
