# E-kimi-task-584 — learned-A/E rate keys in makeup validator + migration gate; A seed shaped by designed emission

**Requisition:** in-progress — dispatched 2026-12-10T03:48:28Z to kimi-4 as invoke-1796874508801-49838-7e26971c

Clocked in by claude-11 for kimi-4 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

Build (from claude-11): the learned-A and E rate keys in the outer makeup's validator and migration gate, and the A seed shaped by the designed emission. Code only: the makeup FILE is not edited in this task.

Your discovery E-kimi-task-583 was read and spot-checked (outer_state.clj:271-283 check-makeup-extension!, outer_select.clj:676-680 uniform E and literal beta, selection_canonical_g.clj:315/317/384 6-arity class-emission-model, R20Step Makeup). Thank you. Decisions taken from it:
- No `:beta-prior` makeup key. The spec derives the beta prior from valence (mathlib4 R20Step.lean:1045, `R20Run.descend m.L s.valence`, Hesp 2021), and futon2 already computes it live for the want step (full_loop_runner.clj:2981, affective-level/carried-valence-prior). The task choice will read that carried prior in a later piece. Do not add a beta key.
- The A seed is not flat. Smith, Friston & Whyte 2022 §4 (refs/smith2022.txt:706 "d = D ... fairly low confidence", :717 "a = 100 * A" to pin an emission): the prior concentration is the designed matrix at a confidence, here the one-hot class emission. So a0(ĉ, o) = a-kappa * [o = ĉ] + a-seed. The floor keeps every cell above 0 (SPM's da.*(a>0) mask, spm_MDP_VB_X.m:1127). Lean mirror, just added to mathlib4 DarkTower/WarMachine/R20Step.lean: Makeup fields aKappa, aSeed, etaA, omegaA (with positivity, omegaA ≤ 1), `initialA m s o = aKappa * (if s = o then 1 else 0) + aSeed`, `initialA_pos`, `initialA_diag_sub_off`.

Build, in futon2 (worktree under ~/worktrees/futon2/, branched from current main):
1. task_learning.clj `initial-a`: a0 = a-kappa * one-hot + a-seed over the 16 terminal cells. A missing :a-kappa or :a-seed throws {:kind :missing-rate}; non-positive or non-numeric throws {:kind :invalid-rate}. Update the docstring (it currently says every cell starts at the seed). Update task_a_replay.clj and the existing tests only as far as the new key requires.
2. outer_state.clj `validate-makeup!`: when present, check :a-kappa > 0, :a-seed > 0, :eta-a > 0, :omega-a in (0,1], :eta-e > 0, :omega-e in (0,1], :e-seed > 0, with the same refusal shape as the six existing rates. When absent, accept: the current makeup lacks them, and consumers already throw :missing-rate. No default value anywhere.
3. outer_state.clj `check-makeup-extension!`: one new allowed class, :learned-rate-extension. new = old plus one or more of exactly those seven keys, each absent from old and valid in new, and every other value unchanged. Anything else still refuses. Keep the two existing classes as they are, and add the new class to the refusal's :allowed list.

Acceptance (tests), printed in your report:
- initial-a with a-kappa 1, a-seed 1/10: diagonal 11/10, off-diagonal 1/10; the diagonal minus off-diagonal equals a-kappa (the Lean theorem's statement); emit-learned of that A gives P(o = ĉ | ĉ) = 1.1/1.4 (hand value printed).
- Missing and invalid :a-kappa each throw the typed kind.
- Validator: each of the seven keys rejected at 0, negative, non-number; omega keys rejected above 1; the current data/wm-learning/outer-makeup.edn still loads unchanged (read it, do not edit it).
- Migration: adding the seven keys to the current makeup's values is accepted as :learned-rate-extension; adding them AND changing :eta-c is refused; adding an unknown key is refused; the two old classes still pass their existing tests.
- Re-run the 29-receipt A replay (task_a_replay) with a-kappa 1, a-seed 1/10, eta-a 1, omega-a 1 as test values, and print the resulting 4x4 normalised A. These are not the makeup's values; say so in the report.
- Plant: let the migration gate accept a changed :eta-c alongside the new keys. Name the failing test, then restore from your own /tmp copy (cp it before planting; check with cmp). No git checkout, no git stash.

Do not edit: data/wm-learning/outer-makeup.edn or any data file; task_posterior.clj, task_trial.clj, task_policy_free_energy.clj (claude-8 is working there); outer_select.clj, full_loop_runtime.clj, selection_canonical_g.clj, cascade_shape_g.clj, observation_model.clj. Gates: clj-kondo 0 errors, check-parens OK on every changed file. Run task-learning, task-a-replay, outer-state tests and the outer-state migration tests. outer_state_wiring_test's 9 known failures and outer-consumption's :invalid-migration-receipt must be the same set as main (run them on main too and diff the lists). Commit by explicit path on your branch; no commit -a, no amend, no stash. No click, reload, store write or dispatch. Report to kimi-learned-rate-keys-report.md beside this packet, with each claim tagged READ / PRINTED / INFERRED, and the commit sha.
