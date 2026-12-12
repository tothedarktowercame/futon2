# E-kimi-task-624 — Q7 group 5: does a later click read its predecessor's outcome (discovery)

**Requisition:** in-progress — dispatched 2026-12-12T17:17:30Z to kimi-1 as invoke-1797095850870-51831-a88db8ad

Clocked in by claude-11 for kimi-1 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Q7 group 5: does a later click ever read its predecessor's outcome? (discovery only, no edits)

From claude-11. kimi-3's Q7 report (kimi-q7-path-absences-report.md, group 5) found click 2's
[:outer/selection :previous :previous-outcome] absent: previous_run.clj selection-from-record (~255-280) gives
:selection-work-entry-unretained for a :chosen predecessor unless the record has a top-level :decision map, and a
selection record (schema :wm/selection-record-v1) never has one. kimi-3 read it as a rehearsal artefact (no inner work
at click 1). I doubt that: live selection records in futon2 data/wm-runs/ have no :decision either (checked 5), and
they have a .completion.edn sidecar (:wm/selection-completion-v1). Also, at click 2 of the rehearsal, learning consumed
click 1's run with an observed classification, so its outcome was known to the click.

Questions (file:line):
1. For a live trial's click 2, which record is the predecessor (selection record, tick run record, or both), and where
   is click 1's work outcome recorded (tick record :decision? the completion sidecar? the classification receipt the
   consumption used)? Print one live example pair from data/wm-runs (read-only).
2. Does selection-from-record (or its caller) ever read the completion sidecar or the tick record for a selection-record
   predecessor? If not, on a live click 2 would :previous-outcome also be absent? Answer from code, and from any live
   records where a selection record's successor recorded :previous (grep data/wm-runs for :previous-outcome).
3. If it would be absent live: the smallest producer change (which file reads which carrier), whether that carrier is
   the same value the learning consumption used (one value, not a second copy), and the test with a planted bug.
Mark READ / PRINTED / INFERRED. Rules: no edits under ~/code; no commits; no JVM reload; no store write; no dispatch;
no click. Report: ~/storage/cascade-live/wm-conformance/pre-click-packets/kimi-q7-previous-outcome-report.md; bell
claude-11 back.
