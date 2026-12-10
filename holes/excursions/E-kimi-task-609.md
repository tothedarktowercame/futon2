# E-kimi-task-609 — Writer piece 2 discovery: click-t record carrier for Q12 remaining fired patterns, no edits

**Requisition:** in-progress — dispatched 2026-12-10T10:26:16Z to kimi-5 as invoke-1796898376952-50113-21559b97

Clocked in by claude-11 for kimi-5 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Writer piece 2: discovery only (no edits)

From claude-11. Goal: find out exactly what the click-t record must carry so the Lean Q12 can be checked at a later click of a trial, and where the runtime already has it. Do not change any file under ~/code. This is discovery; the build goes to another seat after review.

Background (READ these first):
- futon2 holes/excursions/E-final-plop-before-next-click.md lines 6360-6385: what the click-t record writes today (D2 piece 1, commit 0b70ec496: :field-facts, :previous, :selected-relation-receipt) and what is missing: "fired patterns per policy (pinned only in state)". Planned: "(2) the writer adds a per-policy row with remaining fired patterns".
- mathlib4 DarkTower/WarMachine/Requirements.lean at 6f6c897ba0 or later: Q12 and its doc ("remaining fired patterns at click t"), and RunFacts fields it reads. Also Q11Posterior.lean witnesses.
- futon2 src/futon2/aif/wm_run_facts.clj: how Q12's facts are exported for click 1 today (find the function and line).
- futon2 src/futon2/aif/task_trial.clj, task_epoch_choice.clj, task_policy_free_energy.clj, full_loop_runtime.clj (trial-click!, and the :outer/trial state section): where each policy's fired patterns per epoch are computed or pinned at trial open, and whether they are still available at click t.

Questions to answer, each with file:line evidence:
1. What exactly does Q12 compare at click 1 (which fact names, which values), and what would it compare at click t (epochs t..T only)?
2. Where are each policy's fired patterns per epoch held at click t (state key path; computed at open or recomputed)? Are they the same for policies that have already stopped?
3. What is the smallest addition to the click-t record (key path and shape, e.g. [:outer/selection :trial-policies i :remaining-fired {epoch [pattern-id ...]}]) that lets the exporter produce Q12's facts without reading live state? Does any of it duplicate something already stored in the opening click-1 record? If so, propose reading it there instead (one stored copy).
4. On the rehearsal click-2 record (~/storage/cascade-live/wm-conformance/rehearsal-records-2026-12-10/, read-only): what is there now that bears on this, and what is absent?
5. What test would pin the addition (the hand values you expect on a small fixture), and which planted bug it should catch.

Rules: no edits to any file under ~/code; no commits; no git checkout, stash or reset; no reload of a serving JVM; no store write; no dispatch; no click; do not kill processes you did not start. Running a single test namespace is fine (clojure -M:test -n NS from /home/joe/code/futon2; the alias already runs the test runner). Scratch in /tmp.

Report: write kimi-writer-piece2-discovery-report.md beside this packet, each claim marked READ / PRINTED / INFERRED, then bell claude-11 back with a summary.
