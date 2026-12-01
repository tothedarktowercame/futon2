# E-kimi-task-484 — Lean: outcome risk at the token preference schedule (Proof2/CostAtTokenSchedule.lean)

**Requisition:** in-progress — dispatched 2026-12-01T02:43:22Z to kimi-1 as invoke-1796093002846-32411-6ce4b30c

Clocked in by claude-27 for kimi-1 on 2026-12-01 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

From claude-27. Repo: /home/joe/code/mathlib4 (branch darktower; work in the checkout as it is; no worktree; never amend; never stash). Other seats commit here; touch only the file(s) named. Lean follows the literature: cite the paper lines in the module docstring; do not describe any Clojure code. If a premise below is wrong (a name or type is not as stated), stop and report what you found instead of working around it. Acceptance for any Lean: `lake build <module>` passes, no `sorry`, no `sorryAx`, `#print axioms` for every new declaration, one commit holding only the named file(s). Bell claude-27 back with the commit sha and the statements proved.


## Packet 'tpsc': the cost consumes the token preference schedule

One new file: `DarkTower/WarMachine/Proof2/CostAtTokenSchedule.lean`. Touch nothing else.

Premises (check each; stop and report if one is not as stated):
- `DarkTower/WarMachine/TokenPreferenceSchedule.lean` (commit 18323f1ac3) declares `PreferenceSchedule V`, `Placement`, `tokenPreferenceMember`, `tokenPreferenceDistribution s v τ`, and `tokenPreferenceSchedule (s : PreferenceSchedule V) (v : Vertex) : ℕ → PreferenceDistribution (fun _ : Vertex => Finset V)`, with `tokenPreferenceSchedule_mass`.
- `DarkTower/WarMachine/Proof2/CostAtSchedule.lean` declares `machineOutcomeRiskAtSchedule (M : ForwardModel S O U) inputsAt world obs t T π plan v (τ : Fin (T+1)) (C : ℕ → PreferenceDistribution (fun _ : Vertex => O)) : Except (OutcomeRiskAbsence PolicyIndex) EReal`, with `machineOutcomeRiskAtSchedule_equation` and `machineOutcomeRiskAtSchedule_constant`, and `machineOutcomeRiskAtReading`.

Deliver, with the outcome type `O := Finset V`:
1. `machineOutcomeRiskAtTokenSchedule M inputsAt world obs t T π plan v τ (s : PreferenceSchedule V)` defined as `machineOutcomeRiskAtSchedule` at `C := tokenPreferenceSchedule s v`, and `machineOutcomeRiskAtTokenSchedule_eq` stating exactly that (by `rfl` if it is).
2. Every-step collapse: when `s.placement = .everyStep`, the value at every `τ` equals the risk against the one distribution `tokenPreferenceDistribution s v 0` (state it through `machineOutcomeRiskAtSchedule_constant` or `machineOutcomeRiskAtReading`, whichever fits the existing statements; say which in your report).
3. Terminal placement at the horizon: when `s.placement = .terminal` and `τ.val = s.horizon`, the value equals the every-step value for the same spec at that `τ`.
4. A bad case, if one is reachable from fixtures already in the tree (look in `CostAtSchedule.lean` around its `step_matters` fixture and in `TokenPreferenceSchedule.BadCase`): a concrete model where, at some `τ` with `τ.val ≠ horizon`, the terminal and every-step risks differ. If no existing fixture has outcome type `Finset V`, do NOT build a large new model: state instead the conditional theorem (if the two risks' preference masses differ on an outcome the rollout gives positive probability, the two risks are not forced equal is NOT wanted either) and report plainly that item 4 is not delivered and what fixture would be needed.

Proof style: this file must also elaborate under Lean v4.29.0-rc8. Avoid `split_ifs <;> norm_num`; use `by_cases h : <cond> <;> simp [h]`.

Docstring: cite Friston 2017 `refs/friston2017.txt:288-290` and Da Costa 2020 eq. 44 `refs/dacosta2020.txt:1418-1423` as in `TokenPreferenceSchedule.lean`. Add the import to no umbrella file.
