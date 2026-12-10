# E-kimi-task-585 — learned C and A counts replayed from consumption receipts (pure)

**Requisition:** in-progress — dispatched 2026-12-10T04:06:01Z to kimi-4 as invoke-1796875561414-49845-25c8da04

Clocked in by claude-11 for kimi-4 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

Build (from claude-11): learned C and learned A counts replayed from the outer state's consumption receipts, as one pure function. Nothing live calls it yet. Threading it into select comes after R14 piece 5's design, which is in progress.

Your 584 is on futon2 main as b2954da1b. Diff read. task-learning + makeup-pin-migration on main: 38 tests, 124 assertions, 0 failures. The 1 error, :outer-observation-unverified, matches what you showed on unmodified main. Completed.

Why: kimi-4's 583 found that the scorer's C is a code literal (cascade_shape_g.clj:35-39) and the A is one-hot, with no learned counts reaching select. replay-consumptions (task_learning.clj:473) and pairs-for-a (task_a_replay.clj:193) exist but have no live caller. Every named quantity must be live (futon2 CLAUDE.md I-AIF). This piece gives select one function to call.

Build, in futon2 (worktree under ~/worktrees/futon2/, from main b2954da1b or later):
1. New namespace futon2.aif.task-learned-model with `(learned-model makeup outer-state opts)` returning
   {:c {class count} :a-counts {ĉ {o count}} :trials n :c-source .. :a-source .. :skipped [{:run-id :reason}]}.
   Rules:
   - Trial grouping: a receipt carrying :trial-epoch belongs to that trial. Every earlier receipt is its own one-click trial, keyed by run-id; say so in the docstring.
   - C: task-learning/replay-consumptions with that trial-of.
   - A: initial-a, then advance-a-trial once per trial in the same order. The pairs come from pairs-for-a over that trial's receipts, weighted by the posterior.
   - A receipt that cannot give a pair is listed in :skipped with a typed reason, contributes nothing, and is never counted as 0. Examples: a not-yet-evaluated ending, a selection that is not retained or has the wrong sha, or :zero-posterior-mass.
   - Rates come only from the makeup. A missing key throws :missing-rate, with no default anywhere.
2. outer_state.clj consume-observation: add the open trial's :trial-id to the receipt's :trial-epoch copy. This is one key, so trial grouping has a source. Do not change anything else there.

Acceptance (tests), printed in your report:
- A fixture outer state with three one-click consumptions and one two-epoch trial. Print C and A, hand-checked against advance-c-trial and advance-a-trial applied by hand: ω is applied once for the two-epoch trial, not twice.
- A skipped receipt is listed and changes nothing; removing it gives identical counts.
- Missing :a-kappa throws :missing-rate.
- The live outer state (read-only; copy data/wm-learning/outer-state.edn to /tmp first) with test values a-kappa 1, a-seed 1/10, eta-a 1, omega-a 1 and the makeup's own C rates. Print C, the normalised A, the trial count and the skipped list. Say these are test values for A.
- The receipt round trip: :trial-epoch now carries :trial-id, and write-state!/read-state accept it (task-trial / outer-state validators).
- Plant: apply ω per receipt instead of per trial. Name the failing test, then restore from your /tmp copy, verified with cmp.

Do not edit: data/wm-learning/* (any data or makeup file); task_posterior.clj, task_trial.clj, task_policy_free_energy.clj, task_epoch_choice.clj, outer_select.clj, full_loop_runtime.clj, selection_canonical_g.clj, cascade_shape_g.clj, observation_model.clj. Gates: clj-kondo 0 errors, check-parens OK on every changed file. Run the new namespace's tests plus task-learning, task-a-replay, trial-free-energy, outer-state, outer-state-wiring and outer-consumption, and diff the failure and error lists against main. Commit by explicit path; no commit -a, no amend, no stash. No click, reload, store write or dispatch. Report to kimi-learned-model-replay-report.md beside this packet, with claims tagged READ / PRINTED / INFERRED, and the sha.

Not in this piece, and noted so you do not build it: E counts. The policy ids differ between menus, so what E is counted over is an open modelling question for me, not you.
