# E-kimi-task-508 — state of the short open items, read-only discovery

**Requisition:** in-progress — dispatched 2026-12-08T06:28:13Z to kimi-5 as invoke-1796711293281-48427-ead6770c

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

## Your item: the state of the short open items (1c, 1d, 2, 3, 4, 5, 6, 10, 20, 22, 26 B2)

The record carries a list of open items by short labels. From my notes they are: "1c", "1d", "2 PC-W1", "3 PC-C3", "4 PC-C4", "5 B4", "6 R8 prefix F", "10 B2 rows", "20 scan retention", "22", and "26 (B2 parked)". Grep the record for each label (try `PC-W1`, `PC-C3`, `PC-C4`, `B4`, `prefix F`, `B2`, `scan-report`, `item 22`, `**22`, `1c`, `1d`) and also `OPTIONS-wm.md` and `/home/joe/notes/claude-32/` (file names and contents).

For EACH item, one section:
1. What the item is: quote the sentence(s) in the record that define it, with the heading it sits under and the date-stamp of that section. If several sections mention it, quote the latest too.
2. What has been built for it since: commits (`git log --oneline --since=2026-12-05 --grep` on the label, and grep of the record for the label near commit shas). Name them.
3. What the code does today for the thing the item names: the function(s) and file(s), READ.
4. Whether a test pins it today: name the test.
5. Whether a recorded choice exists (an OPTIONS-wm.md row): quote its chosen option.
6. Your reading of its state: "done and pinned", "built, no test", "chosen, not built", "not chosen", "cannot be shown without a run", or "could not determine", with the reason in one sentence.

For item 20 in particular: find what writes `:scan-report/state` and whether any code a want click reaches still calls it (READ; say how you searched).
For item 26 B2: find the receipt `runs/deferred-completion-2026-09-21/RECEIPT.md` and the ruling `RULING-selection-precedence-2026-09-19.md` and say what they establish about deferred completion being dormant.

End with a table: item, state, the one thing still missing.

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-checksrows-report.md`
