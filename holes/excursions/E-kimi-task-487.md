# E-kimi-task-487 — Lean: outcome risk at the preference read from the mission record (Proof2/CostAtMissionTokenSchedule.lean)

**Requisition:** in-progress — dispatched 2026-12-01T03:12:32Z to kimi-2 as invoke-1796094752116-32448-4fdb6801

Clocked in by claude-27 for kimi-2 on 2026-12-01 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

From claude-27. Repo: /home/joe/code/mathlib4 (branch darktower; work in the checkout as it is; no worktree; never amend; never stash). Other seats commit here; touch only the file(s) named. Lean follows the literature: cite the paper lines in the module docstring; do not describe any Clojure code. If a premise below is wrong (a name or type is not as stated), stop and report what you found instead of working around it. Acceptance for any Lean: `lake build <module>` passes, no `sorry`, no `sorryAx`, `#print axioms` for every new declaration, one commit holding only the named file(s). Bell claude-27 back with the commit sha and the statements proved.


## Packet 'rms': the outcome risk at the preference read from the mission record

One new file: `DarkTower/WarMachine/Proof2/CostAtMissionTokenSchedule.lean`. Touch nothing else. Follows your 'tpm' (c86d886c02) and kimi-1's `Proof2/CostAtTokenSchedule.lean` (e40eee4d16). claude-14's registry read found the gap: `machineOutcomeRiskAtTokenSchedule` takes a `PreferenceSchedule` as an argument and nothing calls `missionTokenSchedule`.

Premises (check; stop and report if not as stated):
- `Proof2/TokenPreferenceAtMission.lean`: `missionTokenSchedule (t : RecordedPreference V) (horizon : ℕ) (placement : Placement) : Except PreferenceSpecAbsence (PreferenceSchedule V)`, with `missionTokenSchedule_ok`, `_spec`, `_absent`.
- `Proof2/CostAtTokenSchedule.lean`: `machineOutcomeRiskAtTokenSchedule M inputsAt world obs t T π plan v τ (s : PreferenceSchedule V) : Except (OutcomeRiskAbsence PolicyIndex) EReal`.

Deliver:
1. An absence type with two arms, one wrapping `PreferenceSpecAbsence` (the record refused) and one wrapping `OutcomeRiskAbsence PolicyIndex` (the rollout refused). Do not merge or rename the causes.
2. `machineOutcomeRiskAtMissionTokenSchedule M inputsAt world obs t T π plan v τ (rec : RecordedPreference V) (placement : Placement)`: reads `missionTokenSchedule rec T placement` (the schedule's horizon is the rollout's `T`), refuses with the record arm if that refuses, otherwise is `machineOutcomeRiskAtTokenSchedule` at the schedule read, its refusal carried in the rollout arm.
3. `_ok`: if `missionTokenSchedule rec T placement = .ok s` then the value is `(machineOutcomeRiskAtTokenSchedule … s).mapError <rollout arm>` (or the equivalent statement by cases). `_recordRefused`: if `missionTokenSchedule rec T placement = .error a` then the value is `.error (<record arm> a)`: no risk is produced from an unread preference.
4. Bad case on `Fin 3`, reusing `emptyWantRecord` / `noWantRecord` from `TokenPreferenceAtMission`: for ANY model and rollout arguments, the risk at each of those records is the record refusal (so a missing want is never scored against a default preference). This needs no model fixture: state it for arbitrary `M inputsAt world obs …`.

Proof style: must also elaborate under Lean v4.29.0-rc8; avoid `split_ifs <;> norm_num`. Docstring: same citations as `TokenPreferenceAtMission.lean`; say that the record is an input taken as given and that this is not a derivation from the mission's text. Add the import to no umbrella file.
