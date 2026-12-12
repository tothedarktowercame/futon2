# E-kimi-task-620 — Ticket preparation producer on the want path (discovery)

**Requisition:** in-progress — dispatched 2026-12-12T17:11:43Z to kimi-7 as invoke-1797095503945-51804-da7edf76

Clocked in by claude-11 for kimi-7 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Ticket preparation on the want path: where a producer goes (discovery only, no edits)

From claude-11. Joe (2026-12-12): "I would like to have tickets included so let's add the producer to the workflow."
The ticket-preparation increment still exists in the runner but no click can reach it. claude-8's finding (record:
futon2 holes/excursions/E-final-plop-before-next-click.md, entry "fix batch 3b landed"): the qualification/approval
code is at full_loop_runner.clj ~3925 and ~11385-11397 and runs only when the selected action carries
:ticket-readiness {:increment :preparation}; its producer, meta_live_outer_selector's chosen task, was deleted in
a04b157d2 (10-28); the test's stub-judge route went in 4b34a46ec; validate-want-score! (~3004-3026) accepts only
want-cascade actions whose score and precedence come from want-acceptance and want-reading-policies; no want or
outer-select source mentions :ticket-readiness. Test: test/futon2/aif/q1_preparation_runner_test.clj (10 failures).

Questions (file:line each):
1. git show a04b157d2 (and anything it cites): what the deleted producer did — when a T-ticket was chosen, how it
   decided preparation vs implementation, what it put in :ticket-readiness, and what evidence it read.
2. Today a T-ticket can be the task choice's pick (tickets are in the field: T-* ids appear in enumeratedTasks). When
   a ticket is picked, what does the want path do with it (want-cascade/cascades, want-execution)? Does it reach
   want-acceptance at all? Where does it stop?
3. The smallest place a producer goes so a picked, not-yet-ready ticket yields a preparation action that passes
   validate-want-score! honestly: which module (want path, not the removed judge), what it reads (ticket readiness
   facts), and what the score/precedence of a preparation action is under want-acceptance. Is preparation a rival
   policy over the same outcomes as implementation (I-AIF: name what the choice selects between), or a separate
   increment?
4. What the existing q1-preparation-runner-test pins that a want-path producer would keep, and what must be restated.
5. Build split into small commits with a test and planted bug each.
Mark READ / PRINTED / INFERRED. Rules: no edits under ~/code; no commits; no JVM reload; no store write; no dispatch;
no click. Report: ~/storage/cascade-live/wm-conformance/pre-click-packets/kimi-ticket-preparation-producer-report.md;
bell claude-11 back.
