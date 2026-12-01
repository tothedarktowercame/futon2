# E-kimi-task-485 — Lean: token preference read from the mission record (Proof2/TokenPreferenceAtMission.lean)

**Requisition:** in-progress — dispatched 2026-12-01T02:44:17Z to kimi-2 as invoke-1796093057279-32412-3b9ecbf3

Clocked in by claude-27 for kimi-2 on 2026-12-01 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

From claude-27. Repo: /home/joe/code/mathlib4 (branch darktower; work in the checkout as it is; no worktree; never amend; never stash). Other seats commit here; touch only the file(s) named. Lean follows the literature: cite the paper lines in the module docstring; do not describe any Clojure code. If a premise below is wrong (a name or type is not as stated), stop and report what you found instead of working around it. Acceptance for any Lean: `lake build <module>` passes, no `sorry`, no `sorryAx`, `#print axioms` for every new declaration, one commit holding only the named file(s). Bell claude-27 back with the commit sha and the statements proved.


## Packet 'tpm': the token preference read from the mission's record

One new file: `DarkTower/WarMachine/Proof2/TokenPreferenceAtMission.lean`. Touch nothing else. This follows your own note `~/storage/cascade-live/wm-limits/token-preference-from-mission/spec.md` section 5 and the decision beside it (`decision.md`): Candidate A.

Premises (check; stop and report if not as stated):
- `DarkTower/WarMachine/TokenPreference.lean` declares `PreferenceSpec V` with fields `want`, `want_nonempty`, `evidence`, `lam`, `lam_pos`, `mu`, `mu_nonneg`, `zeroed`, `zeroed_proper : zeroed ≠ Finset.univ` (read the structure for any further field).
- `DarkTower/WarMachine/Proof2/TargetUniverse.lean:66-94` is the pattern: recorded `Option`, a named absence type, `Except`, an ok theorem and an absent theorem.
- `DarkTower/WarMachine/TokenPreferenceSchedule.lean` is committed (18323f1ac3) and declares `PreferenceSchedule V` (spec, horizon, placement) and `tokenPreferenceSchedule`.

Deliver:
1. `RecordedPreference V` (want : Option (Finset V); evidence : Finset V; lam : Option ℝ; mu : Option ℝ; zeroed : Finset (Finset V)) and `PreferenceSpecAbsence` with one constructor per refusal (no want, empty want, no lam, lam not positive, no mu, mu negative, zeroed is everything). Adjust to the real fields of `PreferenceSpec`; report any change.
2. `missionTokenSpec : RecordedPreference V → Except PreferenceSpecAbsence (PreferenceSpec V)`. No default anywhere: every missing or ill-formed part is a named refusal.
3. `missionTokenSpec_ok`: if it returns `.ok s` then `s.want`, `s.evidence`, `s.lam`, `s.mu`, `s.zeroed` are exactly the recorded ones. One absent theorem per refusal constructor (each short).
4. `missionTokenSchedule (t) (horizon) (placement) : Except PreferenceSpecAbsence (PreferenceSchedule V)` = the schedule whose spec is `missionTokenSpec t`, with the theorem that on the ok arm its `spec` is that spec. (This is the smallest form of "the schedule takes the spec from the record"; do not touch Proof2/CostAtSchedule or any cost declaration.)
5. Bad case on `Fin 3`: a record with `want = some ∅` is refused with the empty-want constructor, and a record with `want = none` with the no-want one; neither returns a spec.

Proof style: must also elaborate under Lean v4.29.0-rc8; avoid `split_ifs <;> norm_num`, prefer `by_cases h : <cond> <;> simp [h]`. Real-number comparisons are not decidable by `decide`; use `by_cases` with classical decidability or `if h : 0 < l then ... else ...` under `open Classical` / `noncomputable`.

Docstring: say the papers (Friston 2017 U_τ = ln P(o_τ); Da Costa 2020 eq. 44) give the preference as supplied by the modeller and are silent on where it comes from, so this module reads it from the record and refuses when it is absent. Add the import to no umbrella file.
