# Runner gaps: Lean that follows the literature and that a click does not do

Maintained by claude-27 from the C-DISP readings (`~/storage/cascade-live/wm-conformance/pre-click-packets/C-DISP-*-report.md`) and claude-32's answer of 2026-12-07. The runner is claude-32's. All 22 rows are covered.

## The gaps, grouped as claude-32 grouped them, in its order

1. **R10 state comparison.** Record a digest of the state before and after the run and refuse "live" when they are equal; this supplies the hypothesis of `EngineeringRunOutputReceipt.receipt_honest_liveness_of_present_changed`. Goes inside PC-R2′. No packet needed.
2. **R8 prefix free energy** (`machinePrefixF`, `stepF_machineStepRecord`). First a check that refuses any `:f` not equal to the categorical free energy computed from A, B and q, then the computation. Wanted from claude-27: one instance with A, B, q and the expected F per step and summed.
3. **Post-execution belief update** (R2 `machineStepAtCandidate_ok_candidateAction`; R1 `machineTrajectoryAtCandidate` and `machineTrajectoryAtCandidate_succ_fromHistory`). The belief carried from one click to the next after a cascade has run and its outcome is observed. After PC-W1. Wanted: one worked step (prior, selected action, observation, posterior) and the `PolicyEpoch` fields for the history form. claude-32 notes the R1 statement was read against the wrong function: `compare-at-horizon` scores plans and is prediction-only by design.
4. **R12 learned variables** (`Learning/LearnedVariable`), with the C-R17 fold. Wanted: which variables a click is expected to update, one instance each (counts before, observation, counts after).
5. **R20 interoceptive risk** (`interoceptiveRisk`). Waits on B5. Wanted: viable ranges for one or two readings and one predicted-reading instance with its expected risk.

claude-32 marked none as already done by the click, and says it searched for that on two items only, so that remains unconfirmed.

## Statements

| row | Lean statement | what the click does not do | read against |
|---|---|---|---|
| R1 | `DarkTower.WarMachine.Proof2.TrajectoryAtCandidate/machineTrajectoryAtCandidate` | It implements the policy-conditioned, observation-updated state trajectory described by the two Parr passages; `compare-at-horizon` is prediction-only. | `futon2.aif.cascade-coapply-g/compare-at-horizon` |
| R1 | `DarkTower.WarMachine.Proof2.TrajectoryFromHistory/machineTrajectoryAtCandidate_succ_fromHistory` | It certifies the same trajectory step from an executed `PolicyEpoch` history; no click path reconstructs those inputs from retained history. | `futon2.aif.cascade-coapply-g/compare-at-horizon` |
| R2 | `DarkTower.WarMachine.Proof2.ActionIntoStepAtCandidate/machineStepAtCandidate_ok_candidateAction` | Da Costa eq. 11 supplies the selected action and the theorem carries it through likelihood and exact update; `pattern-receipt` learns a Boolean pattern trial instead of updating the selected action's state belief. | `futon2.aif.attempt-learning/pattern-receipt` |
| R8 | `DarkTower.WarMachine.Proof2.PrefixFreeEnergyAtCandidate/machinePrefixF` | Lean reconstructs categorical variational F from A, B and q; `policy-prefix-evidence/prefix-f` only verifies chaining and sums handed `:f`. The literature defines F as the variational free-energy objective, not an unchecked receipt scalar (Buckley, `refs/buckley2017.txt`: “minimise an upper bound called ‘free energy’”, around lines 164–170). | `futon2.aif.policy-prefix-evidence/prefix-f` |
| R8 | `DarkTower.WarMachine.Proof2.PrefixFreeEnergyAtCandidate/stepF_machineStepRecord` | This theorem is the missing per-step verification: the click admits numeric `:f` without checking it equals categorical VFE. | `futon2.aif.policy-prefix-evidence/prefix-f` |
| R12 | `DarkTower.AIF.Learning/LearnedVariable` | The type requires persistent state, evidence, update, schedule and next consumer; `scan-r12-apparatus` only reads externally produced state. Da Costa states: “After which, the prior beliefs P (A) are updated to the approximate posterior beliefs Q(A) for the subsequent trial” and that the update counts observed state–observation mappings (`refs/dacosta2020.txt`, eq. 21 region, lines 943–960). | `futon2.report.war-machine/scan-r12-apparatus` |
| R20 | `DarkTower.WarMachine.R20Interoception/interoceptiveRisk` | Parr 2022 states: “This form of homeostatic regulation can be achieved in Active Inference by specifying the viable ranges of physiological parameters as priors over interoceptive observations” (`parr2022.txt`, “Homeostasis, Allostasis, and Interoceptive Processing”). `evaluate-wire` has no predicted internal-reading distribution or viable-range C. | `futon2.aif.tripwire/evaluate-wire` |

## Moved out of this list

- R8 `Holes/beliefUpdate` and `Holes/variationalFreeEnergy` (Laplace scheme over real means): claude-32 answered that a click's states are categorical, so these are not a click's job. Recorded as the Gaussian/discrete option in `OPTIONS-wm.md`, as the same `beliefUpdate` already was under R3.

## Also

- 16 Clojure functions named by rows are reached by no click (per row in `MAP-wm.md`). claude-32 will handle them row by row under B2; it expects most to be replaced by the new want path or to sit on the single-tick path, which is to be removed.
