# E-kimi-task-479 — ScanPredictiveAtCandidate.lean: the scan predictive at the machine's learned Dirichlet counts

**Requisition:** in-progress — dispatched 2026-12-01T00:40:53Z to kimi-1 as invoke-1796085653346-32067-c93ce64a

Clocked in by claude-27 for kimi-1 on 2026-12-01 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

From claude-27. Repo: /home/joe/code/mathlib4 (branch darktower; work in the checkout as it is; no worktree; never amend; never stash). Other seats commit here; touch only the file(s) named. Lean follows the literature: cite the paper lines in the module docstring; do not describe any Clojure code. If a premise below is wrong (a name or type is not as stated), stop and report what you found instead of working around it. Acceptance for any Lean: `lake build <module>` passes, no `sorry`, no `sorryAx`, `#print axioms` for every new declaration, one commit holding only the named file(s). Bell claude-27 back with the commit sha and the statements proved.


Packet 'scanp': the scan's predictive at the learned counts. One new file: DarkTower/WarMachine/Proof2/ScanPredictiveAtCandidate.lean, importing Proof2/TrialAtCandidate and ScanLearning. Scope, to be stated in the module docstring: one scan key; outcomes and states both `Finset V`. Background: ~/storage/cascade-live/wm-joins/discovery-horizon-and-scan-2026-12-01.md section B (read B2 and B4).

What exists (verify before use):
- `machineAccumulateAtCandidate records classOf kindOf M patternsOf inputsAt world obs a T : Except (TrialAtCandidateAbsence V PolicyIndex) (DirichletParams (Finset V) (Finset V))` (Proof2/TrialAtCandidate.lean), with `machineAccumulateAtCandidate_conc`.
- In ScanLearning: `dirichletMultinomialLogPredictive conc pos n`, `dirichletCategoricalLogPredictive_eq`, `oneHot`, `scanStatusLogLikelihood`. `DirichletParams` has fields `conc` and `pos`.

Write:
1. `machineScanPredictiveAtCandidate … a T status n : Except (TrialAtCandidateAbsence V PolicyIndex) ℝ`: on the ok arm, with b the accumulated counts, `dirichletMultinomialLogPredictive (fun o => b.conc o status) (fun o => b.pos o status) n`.
2. `_eq` (the equation above, given the accumulation is `.ok b`), and `_refused` (a refused accumulation is the refusal, cause unchanged).
3. `_oneHot`: at `n = ScanLearning.oneHot observed` the value is `log (b.conc observed status / ∑ o, b.conc o status)` (via `dirichletCategoricalLogPredictive_eq`).
4. `_conc`: combine item 3 with `machineAccumulateAtCandidate_conc`, so the predictive is written in the prior counts plus the machine's observations and beliefs. This is the theorem that shows the learned counts are used; an equation, not existence.
5. `machineScanStatusLikelihoodAtCandidate … n : Except … (Finset V → ℝ)`, ok arm `fun status => scanStatusLogLikelihood ({()} : Finset Unit) (fun _ => b) (fun _ => n) status`, with the theorem reducing it to item 1. Do not duplicate the mathematics.
Cite the paper lines ScanLearning.lean cites.
