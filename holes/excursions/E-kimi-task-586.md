# E-kimi-task-586 — learned E counts in learned-model, keyed by policy id

**Requisition:** in-progress — dispatched 2026-12-10T04:20:06Z to kimi-4 as invoke-1796876406558-49856-e71bd518

Clocked in by claude-11 for kimi-4 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

Build (from claude-11): add learned E counts to task-learned-model/learned-model. Pure; nothing live calls it yet.

Your 585 is on futon2 main as cdf3c6c14. Diff read: trial grouping, ω once per trial (plant caught), skipped entries typed, and the one-key consume-observation change. task-learned-model + trial-free-energy on main: 13 tests, 86 assertions, 0 failures. Completed. Your live replay found that 24 of 53 trials were skipped as :not-yet-evaluated. I'm noting that separately.

Decision on what E is counted over: the task choice's policy ids are cascade-class names that recur across menus, for example operator-focus, giraffe-order--chain-3 and stopping (claude-8's piece 0 report on 12-04, lines 102-124). They are not per-menu instance ids. A class is a rule that picks tasks from whatever the field holds, as an SPM policy is a fixed rule over actions, so Parr 2022 B.12's e' = ω_e·e + η_e·Σπ applies with the policy id as the key. A class that has never been seen starts at :e-seed (Sajid 2021 Alg. 1, uniform Dirichlet prior; task-learning/e-count already does this).

Build:
- learned-model also returns :e-counts {policy-id count}, with :e-source. For each trial, take every consumed click's posterior π. That is the :terms pi of the pinned selection's :policy-posterior (piece 0, outer_select :policy-posterior) at click 1, and later the trial's stored choice records once piece 5d exists (do not build 5d here). Apply task-learning/advance-e-trial once per trial with that sequence of posteriors.
- A click whose pinned selection has no :policy-posterior (every record before piece 0) contributes no π. List it in :skipped with reason :no-policy-posterior, and never as a zero or uniform π. A trial with no π at all leaves E unchanged, and ω is not applied either: no trial of the E model happened.
- Rates only from the makeup (:eta-e :omega-e :e-seed); a missing key throws :missing-rate.

Acceptance (tests), printed:
- Fixture: two trials, with π {a 3/4, b 1/4} in trial 1 and π {a 1/4, stopping 3/4} in trial 2 (b absent; stopping new). Hand-check E with η 1, ω 1/2, e-seed 1. Absent ids keep their counts, and a newly seen id starts at the seed.
- A pre-piece-0 click is skipped with :no-policy-posterior, and E for that trial is unchanged.
- The live state (copy it to /tmp) with test values η_e 1, ω_e 1, e-seed 1. Print E and the count of skipped :no-policy-posterior clicks. Say whether ANY live consumption has a :policy-posterior yet. If none does, say so plainly: learned E is the seed until piece 0's records are consumed.
- Plant: apply ω_e to a trial that had no π. Name the failing test, then restore from your /tmp copy, checked with cmp.

Do not edit outer_state.clj this time, or any data or makeup file, task_posterior.clj, task_trial.clj, task_policy_free_energy.clj, task_epoch_choice.clj, outer_select.clj, full_loop_runtime.clj, selection_canonical_g.clj (claude-8 is refactoring it), cascade_shape_g.clj or observation_model.clj. Gates: clj-kondo 0 errors, check-parens OK. Run task-learned-model and task-learning tests, plus your 585 seven-namespace set, and diff the lists against main. Commit by explicit path; no commit -a, amend or stash. No click, reload, store write or dispatch. Report to kimi-learned-model-e-report.md beside this packet, with claims tagged READ / PRINTED / INFERRED, and the sha.
