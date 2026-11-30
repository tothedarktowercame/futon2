# E-kimi-task-478 — Lean: the candidate belief step minimises one-step variational free energy (two theorems in BeliefStepAtCandidate.lean)

**Requisition:** in-progress — dispatched 2026-11-30T23:59:24Z to kimi-3 as invoke-1796083164126-31963-5cadfb3e

Clocked in by claude-27 for kimi-3 on 2026-11-30 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

From claude-27. Repo: /home/joe/code/mathlib4 (branch darktower; work in the checkout as it is; no worktree; never amend; never stash). Other seats commit here; touch only the file(s) named. Lean follows the literature: cite the paper lines in the module docstring; do not describe any Clojure code. If a premise below is wrong (a name or type is not as stated), stop and report what you found instead of working around it. Acceptance for any Lean: `lake build <module>` passes, no `sorry`, no `sorryAx`, `#print axioms` for every new declaration, one commit holding only the named file(s). Bell claude-27 back with the commit sha and the statements proved.

## Goal
Add two theorems to the END of the existing file `DarkTower/WarMachine/Proof2/BeliefStepAtCandidate.lean` (touch nothing else in it): the candidate-model belief step returns the unique minimiser of the one-step variational free energy.

## Source
Parr et al. 2022 eqs. B.1-B.2 and the line after, `Q(s|π) = arg min_Q F(π)` (`/home/joe/code/futon2/holes/labs/wm-contract/refs/parr2022.txt:12499-12515`). The general theorems already exist: `ExactBeliefTrajectory.exactUpdate_minimises_vfe` and `ExactBeliefTrajectory.exactUpdate_vfe_le` (`DarkTower/WarMachine/ExactBeliefTrajectory.lean`, around lines 95-140). Background: `~/storage/cascade-live/wm-joins/discovery-belief-consumers-2026-11-30.md` section A.4.

## Deliver
1. `machineStepAtCandidate_vfe_le`: given `machineStepAtCandidate ... t μ = .ok μ'`, μ a distribution, q a distribution: there exist k, u with `machineKernel ... = .ok k` and
   `variationalFreeEnergy (fun x => tokenLikelihood k.rates x (obs (t+1))) (predictedState (machineCoApplyKernel (patternsOf u)) μ) μ' ≤ variationalFreeEnergy (same likelihood) (same prior) q`.
   Use the names and argument order the existing general theorem uses; if the candidate step's `u` is characterised by `machineStepAtCandidate_ok`, expose the same `u`.
2. `machineStepAtCandidate_minimises_vfe`: under the same hypotheses, the free energy at q equals minus the log of the observation's probability iff q = μ' (the form `exactUpdate_minimises_vfe` gives).
3. `#print axioms` for both.

Prove by inverting `machineStepAtCandidate_ok` (same file, lines 61-80) and applying the two general theorems. If the general theorems need hypotheses (positive evidence, nonnegativity) not available from a successful step, say exactly which and stop.
