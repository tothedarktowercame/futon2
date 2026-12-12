# E-kimi-task-630 — red fix chunk 2d, state-wiring on a sealed run-stream

**Requisition:** in-progress — dispatched 2026-12-12T17:23:25Z to kimi-7 as invoke-1797096205591-51861-8bec1e95

Clocked in by claude-11 for kimi-7 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

Requisition: E-final-plop-before-next-click — red fix chunk 2d: outer-state-wiring-test on a sealed run-stream (build)

Branch name: red-c2-state-wiring. Read /home/joe/storage/cascade-live/wm-conformance/pre-click-packets/red-fix-chunk2-common.md first; its rules and rulings apply.
futon2.aif.outer-state-wiring-test (5/8/1). outer-pending-observation/observe
(src/futon2/aif/outer_pending_observation.clj:60-95) proves completion from the sealed run-stream
(previous/read-stream, :closed events) since 7ec89be6a, with 8238b209f and 87989d9d7 (R14 5g/5h). The fixture
directories hold only tick-run-record files, so every consumption defers :run-completion-absent, the pending row and
click count never advance, and state.edn is never written (ERROR at outer_state_wiring_test.clj:110). :203 still
expects :terminal-ending-class-absent.
Restate the fixtures with a run-stream written by the code's own stream writer (find it; do not hand-write the event
format), so each deftest drives the behaviour it is named for:
- selection-pends-and-next-selection-learns: pending carries :giraffe/run-id; click-count advances; learning :applied.
- missing-run-record-defers-without-replacing-pending: the missing piece is the run evidence; it defers and the
  pending is kept. Say which typed reason the code now gives and why that is the right one.
- retained-qualified-already-satisfied-advances-c: :applied with a sealed stream; with a stream whose ending class
  is absent, the reason the code gives today (READ 87989d9d7: discharge of an unrecoverable ending) — restate :203 to it
  only if that commit made the change on purpose.
Extra plants: drop the :closed event (must defer :run-completion-absent); a stream for a different run id (refused).
