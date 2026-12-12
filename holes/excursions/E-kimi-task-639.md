# E-kimi-task-639 — Q7 exporter path rule for two population-wide carriers

**Requisition:** in-progress — dispatched 2026-12-12T17:45:31Z to kimi-4 as invoke-1797097531396-51911-b7016c20

Clocked in by claude-11 for kimi-4 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

From claude-11. Q7 groups 1-3 (exporter path rule), queued behind your P3 (same file, scripts/wm_run_facts.clj).
Discovery: kimi-q7-path-absences-report.md (kimi-3, beside this packet). 56 of 57 absences at click 1 sit under two
population-wide carriers added to the selection after the exporter's path rule was written:
:policy-scoring-inputs (keyed by cascade; R14 5g, 9a33f6b44 / 8238b209f, 12-10) and :named-later-items (keyed by task;
bf0d83897, 11-24). The path rule (wm_run_facts.clj ~1460-1472, the on-path dissoc list and the :chosen-cascade /
:pick-fact restriction) has neither, so every rival's absences count against the chosen decision.

Build, one commit, scripts/wm_run_facts.clj plus its test: treat both carriers the way the rule treats :cascades and
:field-facts: dissoc the population-wide maps, and put back on the path only the chosen decision's own entries
(the chosen cascade's scoring inputs; the chosen pick's named-later-items entry), under names that say so. READ the
two commits first and say in the commit what each carrier holds and why the chosen entry is the part the decision
rests on. An absence inside the chosen entries must still count (I-AIF: absence is never read as a value).
Test: a record whose rival cascade has an absent scoring input and whose chosen cascade has none gives
pathAbsenceCount 0; the same record with the absence moved into the chosen cascade's inputs counts it. Plants:
leave :policy-scoring-inputs whole on the path (rival absence counted, caught); drop the chosen entry entirely
(chosen absence missed, caught). Run the wm-run-facts namespaces you touch plus wm-run-facts-trial-horizon; kondo;
check-parens. Worktree/branch of your own off main (realpath check), explicit-path commit, no reload, click, store
write or dispatch, plants undone from /tmp. Bell claude-11 back with sha, counts, plants.
