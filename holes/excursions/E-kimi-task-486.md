# E-kimi-task-486 — Lean: horizon EFE at the token preference schedule (HorizonEFEAtTokenSchedule.lean)

**Requisition:** in-progress — dispatched 2026-12-01T03:09:28Z to kimi-1 as invoke-1796094568282-32445-c470f621

Clocked in by claude-27 for kimi-1 on 2026-12-01 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

From claude-27. Repo: /home/joe/code/mathlib4 (branch darktower; work in the checkout as it is; no worktree; never amend; never stash). Other seats commit here; touch only the file(s) named. Lean follows the literature: cite the paper lines in the module docstring; do not describe any Clojure code. If a premise below is wrong (a name or type is not as stated), stop and report what you found instead of working around it. Acceptance for any Lean: `lake build <module>` passes, no `sorry`, no `sorryAx`, `#print axioms` for every new declaration, one commit holding only the named file(s). Bell claude-27 back with the commit sha and the statements proved.


## Packet 'hts': horizon expected free energy at the token preference schedule

One new file: `DarkTower/WarMachine/HorizonEFEAtTokenSchedule.lean`, the token-side sibling of `DarkTower/WarMachine/HorizonEFEAtClassPreference.lean` (read that file first; mirror its shape). Touch nothing else.

Premises (check; stop and report if not as stated):
- `PolicyHorizon.lean:61` declares `horizonEFE (M : ForwardModel S O U) {T : ℕ} (hT : 0 < T) (π : Fin T → U) (C : ℕ → O → ℝ) : EReal := ∑ i : Fin T, stepTerm M (policySeq hT π) (i.val + 1) C`.
- `TokenPreferenceSchedule.lean` (18323f1ac3) declares `PreferenceSchedule V` (spec, horizon, placement), `Placement`, `tokenPreferenceMember (s) (τ) : Finset V → ℝ`, `tokenPreferenceMember_eq`, `waitingMember`.
- `HorizonEFEAtClassPreference.lean` declares `classSchedule`, `horizonEFEAtClassPreference`, `_eq`, `classSchedule_terminal`, `classSchedule_before`.

Deliver, for `M : ForwardModel S (Finset V) U`:
1. `tokenSchedule (spec : PreferenceSpec V) (placement : Placement) (T : ℕ) : ℕ → Finset V → ℝ := fun τ => tokenPreferenceMember ⟨spec, T, placement⟩ τ` — the schedule whose horizon IS the policy depth T (this is the point: nothing in Lean ties the schedule's `horizon` field to the horizon of `horizonEFE` today).
2. `horizonEFEAtTokenSchedule M hT π spec placement := horizonEFE M hT π (tokenSchedule spec placement T)` and `_eq` (by rfl) writing it as the sum over `i : Fin T` of `stepTerm … (i.val+1) (tokenSchedule spec placement T)`.
3. `tokenSchedule_terminal`: at `τ = T` both placements give `spec.preference`. `tokenSchedule_before`: for `τ ≠ T` under `.terminal` it is `waitingMember spec`; under `.everyStep` it is `spec.preference` at every τ.
4. `horizonEFEAtTokenSchedule_everyStep`: under `.everyStep` the value is `horizonEFE` at the constant schedule `fun _ => spec.preference`.
5. If short: under `.terminal`, split the sum into the last term (against `spec.preference`) and the earlier terms (against `waitingMember spec`), as `HorizonEFEAtClassPreference` does for its collapse, WITHOUT claiming the earlier terms vanish (the waiting member here is uniform over outcomes not ruled out, not a point mass, so they do not vanish in general). If this is long, omit it and say so.
6. Bad case, only if `PolicyHorizon.lean` or `HorizonEFEAtClassPreference.lean` has a small fixture model you can reuse at outcome type `Finset (Fin 3)` cheaply; otherwise report "no risk-level bad case" plainly. Do not build a large model.

Proof style: must also elaborate under Lean v4.29.0-rc8; avoid `split_ifs <;> norm_num`, prefer `by_cases h : <cond> <;> simp [h]`. Docstring: Friston 2017 `refs/friston2017.txt:288-290` (U_τ = ln P(o_τ)) and the G(π) = Σ_τ G(π,τ) line cited in `PolicyHorizon.lean`; say the Lean chooses no placement and that a default, if any, is the registry's. Add the import to no umbrella file.
