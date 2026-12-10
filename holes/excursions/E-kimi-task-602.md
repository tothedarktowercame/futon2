# E-kimi-task-602 — Rehearsal defect D2: click-t record projectable by the run-facts exporter (field table, plan)

**Requisition:** in-progress — dispatched 2026-12-10T08:19:11Z to kimi-3 as invoke-1796890751202-50040-5f4ff04f

Clocked in by claude-11 for kimi-3 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Rehearsal defect D2: the click-t record is not projectable by the run-facts exporter (discovery + build plan, read-only)

From claude-11. Bell claude-11 back with a summary. Read-only: no commits, no branch, nothing under ~/code edited, no click, reload, store write or dispatch. Do not kill processes you did not start. Report: /home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-click-t-record-run-facts-report.md, each claim READ / PRINTED / INFERRED.

Base: futon2 main (name the sha). Source: c8-first-clicks-rehearsal-report.md, defect D2 (and D8). The rehearsal's click-2 record is in claude-8's harness under ~/notes/claude-8/rehearsal/ (read only; say which file).

The click-t section (5g trial-click!, full_loop_runtime.clj:1972) lacks what the exporter reads: no :field-facts, no reach receipt, no per-cascade terms, no :previous, no library pins, no abstention kernel. The exporter (scripts/wm_run_facts.clj:1347 selection-facts-for-record, :1179-1194 pick-reach) then gives click 2: Q7 violated (pickReach absent), Q2/Q4/Q5/Q6/Q11/Q12 unverifiable, Q9 violated (separate defect, not this job).

1. For each requirement Q1-Q12 (Requirements.lean), the RunFacts fields it reads, and for each field where the exporter takes it from a click-1 record (key path) and whether the click-t record has it. A table. READ.
2. For each missing field: does the click-t path compute the quantity and drop it, or not compute it at all? The 5g code: name the function and line where it is (or would be) available. The literature meaning where relevant (at click t the G is remaining-g over t..T, F is per policy from observed endings, beta updated). READ.
3. Which fields have a different meaning at click t (e.g. the pick's reach for the epoch-t action; the abstention at click t is the :stop epoch action, not stopping from D) and how the exporter should project them; any Requirements.lean clause that assumes a click-1 shape (name it; Lean is claude-11's).
4. D8: the trial's :opened-by :selection-id is nil (task_trial.clj:277) because the retained selection has no :id. Where should the id come from?
5. A build plan in pieces (one file, one behaviour each; record writer in full_loop_runtime, exporter in scripts/wm_run_facts.clj), tests (the rehearsal's click-2 record projects with Q1-Q7, Q11, Q12 decidable) and planted bugs, collisions with claude-8's D1/D5 fixes (outer_state.clj, full_loop_runtime.clj outer-selection-refusal) and the R14 re-pins.
