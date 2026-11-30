# E-kimi-task-477 — Lean: want free energy with its starting belief, transition and likelihood all supplied by the machine (WantFreeEnergyAtCandidate.lean)

**Requisition:** in-progress — dispatched 2026-11-30T23:53:31Z to kimi-2 as invoke-1796082811173-31948-0c099cd4

Clocked in by claude-27 for kimi-2 on 2026-11-30 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

From claude-27. Repo: /home/joe/code/mathlib4 (branch darktower; work in the checkout as it is; no worktree; never amend; never stash). Other seats commit here; touch only the file(s) named. Lean follows the literature: cite the paper lines in the module docstring; do not describe any Clojure code. If a premise below is wrong (a name or type is not as stated), stop and report what you found instead of working around it. Acceptance for any Lean: `lake build <module>` passes, no `sorry`, no `sorryAx`, `#print axioms` for every new declaration, one commit holding only the named file(s). Bell claude-27 back with the commit sha and the statements proved.

## Goal
New file `DarkTower/WarMachine/Proof2/WantFreeEnergyAtCandidate.lean`: the want free energy `WantFreeEnergy.totalG'` with all three of its model inputs supplied by the machine, so none is a free parameter.

## What exists
- `WantFreeEnergy.lean:139`: `totalG' (q : ProbabilityKernel Unit X) (b : ProbabilityKernel X X) (a : ProbabilityKernel X O) (T) (w : Fin T → WantEffect O) : ℝ`. Its docstrings give the literature citation; reuse it.
- `Proof2/StartingBeliefAtMachine.lean:93-112`: `startingKernel s₀` (built with `finiteKernel` from `observedBelief s₀`) and `machineTotalG' s₀ b a T w`, where b and a are still free parameters and q is the observed starting state only.
- `Proof2/TrajectoryAtCandidate.lean`: `machineTrajectoryAtCandidate records classOf kindOf M patternsOf inputsAt world obs n : Except (StepAtCountsAbsence V PolicyIndex) (Finset V → ℝ)`; `Proof2/RolloutAtCandidate.lean` (`machineRolloutAtCandidate_fromTrajectory`) shows how to get the distribution proof for a successful trajectory belief.
- `Proof2/KernelAtCounts.lean` `machineKernel`; `tokenLikelihood k.rates` with `_nonneg`, `_colsum`; `machineCoApplyKernel (patternsOf u)` with `_nonneg`, `_rowsum` (see `StartingBeliefAtMachine.lean:41-50` for all of them used together).
- Pattern for definition + `_eq` + refusal: `Proof2/CostAtCandidate.lean`.

## Deliver
1. `beliefKernel μ hnonneg hsum : ProbabilityKernel Unit (Finset V)` via `finiteKernel`, with `beliefKernel_mass`.
2. `machineTotalG'AtCandidate records classOf kindOf M patternsOf inputsAt world obs t (u : U) T w : Except <absence> ℝ`: on a successful counted kernel k and a successful candidate trajectory belief μ at time t, `totalG'` at q := `beliefKernel μ`, b := the kernel of `machineCoApplyKernel (patternsOf u)`, a := the kernel of `tokenLikelihood k.rates` (outcomes `Finset V`). Kernel refusal and trajectory refusal are refusals by name; no default belief.
3. `_eq`: on the ok arm, an equation exhibiting k and μ with `machineKernel ... = .ok k`, `machineTrajectoryAtCandidate ... t = .ok μ`, and the value equal to `totalG'` at exactly those three kernels.
4. `_absentKernel` and a refused-trajectory theorem.
5. `machineTotalG'AtCandidate_zero` (only if it goes through without contortion): at t = 0 the q used is `startingKernel` of the model's q₀ when `M.q₀ = observedBelief s₀`, linking to the existing `machineTotalG'`. If it is awkward, omit it and say so.

