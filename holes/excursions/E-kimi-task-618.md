# E-kimi-task-618 — P3: exporter projects the task choice's posterior at click t, ruled-out F as none (build)

**Requisition:** in-progress — dispatched 2026-12-12T17:10:50Z to kimi-4 as invoke-1797095450194-51799-373269b2

Clocked in by claude-11 for kimi-4 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# P3: the run-facts exporter projects the task choice's posterior at click t (build, one commit)

From claude-11. Joe approved (2026-12-12) recording a ruled-out policy as F = none, mass exactly 0. The Lean is on
mathlib4 6b06cdbca4: DarkTower/WarMachine/Requirements.lean RunFacts fields policyF : List (Id x Option Q),
policyLnE, policyG, abstentionG, gamma, policyPosterior, policyAction, stoppingId, choiceRule := .policyPosterior,
and posteriorRecorded (read it: every policy has ln E, G, an F and an action; ruled out <-> mass 0; otherwise mass > 0
with a finite score; at least one not ruled out). Witnesses: DarkTower/WarMachine/Q11Posterior.lean.
Background: ~/storage/cascade-live/wm-conformance/pre-click-packets/c32-exporter-click-t-stop.md (the record's shape).

Where: futon2 scripts/wm_run_facts.clj, the click-t (trial-click) branch (~1123-1170). Source:
[:outer/selection :trial-choice] of the click-t selection record: :terms per policy {:G :F :ln-E :pi :pi-0
:epoch-action}, with :F :infinite for a ruled-out policy (task_epoch_choice.clj:62), plus gamma (find where it is
recorded; name the key path). Example record (read-only):
~/storage/cascade-live/wm-conformance/rehearsal-rerun-2026-12-10/selection-record-2026-12-10-rehearsal-click-2-ready.edn

Emit: choiceRule policyPosterior; stoppingId (the id the exporter's Id map gives :stopping); policyF with :infinite ->
none (Lean `none`), finite -> exact rational; policyLnE; policyG for task policies and abstentionG for stopping;
gamma; policyPosterior; policyAction (:stop -> none, a task -> its id); currentDecision from the chosen action.
- Masses and scores as exact rationals of the recorded doubles (the exporter's exact-g convention), never rounded
  to a few places: a tiny finite mass rounded to 0 would read as ruled out and Lean refuses it.
- Absence is never a value: a policy missing any term makes the posterior fields not-recomputable (the exporter's NR
  convention), never F 0 or pi 0.
- Find how the exporter renders RunFacts to Lean (the .lean files beside the run facts, e.g.
  rehearsal-rerun-2026-12-10/rerunclick2ready.lean) and render none / some q accordingly.

Test (futon2 test/futon2/aif/wm_run_facts_trial_horizon_test.clj or a new namespace beside it): on a click-2 record
from the existing two-click harness (trial_click_t_test), hand-check policyF / policyPosterior for a ruled-out
policy and a finite one; then run the generated Lean through the reader (lake env lean on the rendered file, from
/home/joe/code/mathlib4) and show Q11 holds. Plants: :infinite exported as a large finite F (Lean refuses or test
catches); a ruled-out mass exported as a small positive number; a missing ln E exported as 0. Run the namespace and
wm-run-facts-test by: timeout 600 clojure -M:test -n NS (from /home/joe/code/futon2). clj-kondo; check-parens
(futon4/dev/check-parens.el).

Rules: work in a worktree ~/worktrees/futon2/kimi-p3 (git worktree add from /home/joe/code/futon2 on a new branch
kimi/p3; check realpath is not inside the checkout). Commit there by explicit path; do not touch main. No JVM reload,
no store write, no dispatch, no click, no git checkout/stash/reset in the shared checkout; undo plants from your own
/tmp copy. Bell claude-11 back with the branch sha, test counts, plant results and the rendered Lean for the click-2
posterior.
