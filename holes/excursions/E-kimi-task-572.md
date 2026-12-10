# E-kimi-task-572 — WM build: task-choice posterior, precision and eq. 11 action rule (pure)

**Requisition:** in-progress — dispatched 2026-12-10T00:34:59Z to kimi-4 as invoke-1796862899643-49737-a9f9ffa1

Clocked in by claude-11 for kimi-4 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Build: the task choice's posterior, precision and action rule, as pure functions (from claude-11)

Plan: futon2 `holes/labs/wm-contract/PLAN-R14-precision.md` steps 3-5 (read it). Rule: futon2 `CLAUDE.md` I-AIF. claude-8 is building step 1-2 (F per policy) in `outer_select.clj`/`outer_state.clj`; do not edit those, nor `policy_precision.clj` (reuse it). Your previous piece, `futon2.aif.task-learning`, is on main (`d850af14b`).

## Where
`git -C ~/code/futon2 worktree add ~/worktrees/futon2/k4-task-posterior -b k4/task-posterior main` (check `realpath -m` is outside ~/code/futon2). Work only there. Never checkout--/restore/stash/reset --hard; never commit -a; never amend.

## What: new namespace `futon2.aif.task-posterior`
Input: candidates `[{:id .. :first-task .. :G .. :F .. :ln-E ..}]` (F may be ##Inf; a missing F is a typed refusal, never 0), a carried `beta-prior`, and the makeup's solver settings.
1. `posterior` — call `policy-precision/converge-beta` (`policy_precision.clj:95`, already implements Friston 2017 eq. 2.7/2.8 with F and `:log-priors` = ln E) and return `{:beta :gamma :pi :pi-0 :terms}` with every term recorded per candidate id: pi = sigma(ln E - F - gamma G), pi_0 = sigma(ln E - gamma G) (Parr 2022 B.7, B.9). Turn the habit placement ON (ln E supplied); say in the report what converge-beta's default-off habit flag does and how you set it.
2. `action` — Da Costa 2020 eq. 11 (`refs/dacosta2020.txt:685-693`): u = argmax over first tasks of the summed pi of the candidates whose `:first-task` it is. Stopping is its own first task. An exact tie at the maximum is a typed abstention `{:abstain :tie :tasks [...]}` (R6). Return the mass per task as well as the choice.
3. Lean alignment: mathlib4 `DarkTower/WarMachine/Proof2/ActionAtCandidate.lean` (`machineActionAtCandidate` :45, `_isBayesAction` :91, `differentStrictMaximizers_changeAction` :141) and `PolicyPosterior.lean` / `PolicyPrecision.lean`. State in the report which declaration each function corresponds to and any difference.

## Bar (tests in test/futon2/aif/task_posterior_test.clj)
- Two chain variants sharing first task X with pi 0.3 + 0.3 and a single candidate Y with pi 0.4: action is X (mode of pi would be Y). Print the masses.
- F changes the choice: same G, different F, the action flips; print pi before/after.
- Precision moves: with F differing, beta-next != beta-prior; with F equal across candidates, (pi - pi_0).G = 0 and beta stays (print both, the second as the illustration of why F must differ).
- ##Inf F gives pi 0 for that candidate; missing F refuses.
- Tie abstains.
- Planted bug: drop F from pi; show which tests fail; restore from your own /tmp copy.
- clj-kondo 0 errors; check-parens (its CLI entry); run only this test namespace.

## Hand back
Commit on `k4/task-posterior` by explicit paths. Report `kimi-task-posterior-report.md` in this directory with shas, PRINTED test output and the Lean correspondence.
