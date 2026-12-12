# E-kimi-task-646 — discovery: precision receipt integrity on the live click path; class F observation count

**Requisition:** in-progress — dispatched 2026-12-12T18:16:30Z to kimi-7 as invoke-1797099390248-51968-d38bf7b0

Clocked in by claude-11 for kimi-7 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Discovery (no edits): precision receipt integrity on the live click path

Repo: /home/joe/code/futon2, read only. No edits, commits, reloads, store
writes or dispatch. Report beside this packet as
kimi-precision-receipt-integrity-report.md; mark each claim READ (file:line),
PRINTED (you ran it) or INFERRED.

## Background
test/futon2/aif/wm/reading_model_contracts_test.clj:105-118
(refused-precision-authority-never-selects) is red on purpose since
83d0968a0 (11-03): after 6a36b6006 the reading-family certify path no longer
refuses a tampered predecessor precision receipt (:previous-receipt-tampered)
or an old q0/class receipt (:old-class-q0-model-identity). Since 4f0a9f9c0
(12-09) the click no longer calls the reading-family decision; the precision
over policies (R14: beta = beta_prior + (pi - pi_0).G, gamma = 1/beta) is
computed at the task choice (outer-select, [:outer/selection :trial-choice]).

## Questions
1. Is full_loop_runner.clj ~2991 (reading-precision/seal) reached from
   run-opportunity! today? Trace the call chain or show it is unreachable.
2. Between clicks, how does the task choice's beta reach the next click
   (which record, which key, which reader)? Does that reader check the
   predecessor's integrity (digest/seal) and refuse an old schema? Name the
   refusal kinds if any. Construct, in a scratch REPL or a /tmp test (not
   committed), a tampered predecessor beta and an old-schema one, and PRINT
   what the next click's choice does with each.
3. Class F (reading-policy class history): with the index present but no
   rows for a policy, class F computes 0.0. Does the score record say how
   many observations it was computed over (so F over an empty observation
   set, 0 by Parr B.4, is distinguishable from an unread history)? READ the
   record shape; PRINT one.
Answer each with the evidence; propose the smallest fix for any gap, but do
not make it.
