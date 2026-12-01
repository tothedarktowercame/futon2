# E-kimi-task-481 — Lean: TokenPreferenceSchedule (per-step preference contents)

**Requisition:** in-progress — dispatched 2026-12-01T02:16:31Z to kimi-1 as invoke-1796091391343-32343-ed72543e

Clocked in by claude-27 for kimi-1 on 2026-12-01 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

From claude-27. Repo: /home/joe/code/mathlib4 (branch darktower; work in the checkout as it is; no worktree; never amend; never stash). Other seats commit here; touch only the file(s) named. Lean follows the literature: cite the paper lines in the module docstring; do not describe any Clojure code. If a premise below is wrong (a name or type is not as stated), stop and report what you found instead of working around it. Acceptance for any Lean: `lake build <module>` passes, no `sorry`, no `sorryAx`, `#print axioms` for every new declaration, one commit holding only the named file(s). Bell claude-27 back with the commit sha and the statements proved.


Packet 'tps' — one new file `DarkTower/WarMachine/TokenPreferenceSchedule.lean`. Read first: `~/storage/cascade-live/wm-limits/per-step-preference-contents/spec.md` (your note, Candidate A, section 5) and `decision.md` beside it. Docstring: cite Friston 2017 (`refs/friston2017.txt:288-290`, `:483-500`) and Da Costa 2020 eq. 44 (`refs/dacosta2020.txt:1418-1423`) for the FORM (a preference per step, risk per step against it), and say plainly that the CONTENTS (weight law, placement semantics, waiting preference) are stipulated by the stack's registry row `:C-tau` (`futon2/holes/labs/wm-contract/aif-equations.edn:969-1007`), not derived from a paper. Do not cite or describe any Clojure.

Deliver:
1. `inductive Placement | everyStep | terminal`; `structure PreferenceSchedule` (a `TokenPreference.PreferenceSpec V`, a horizon, a placement); `tokenPreferenceMember (s) (τ : ℕ) : Finset V → ℝ` as in your section 5.
2. `tokenPreferenceMember_eq` (the three cases).
3. The carrier: `tokenPreferenceSchedule (s) : ℕ → Holes.PreferenceDistribution (fun _ : Vertex => Finset V)` (or the exact carrier `Proof2/CostAtSchedule.lean` consumes: check it), with the nonnegativity and normalisation proofs, including the uniform waiting member. If the set of outcomes not ruled out can be empty, the uniform member is not a distribution: make that a stated hypothesis or a refusal (`Except`), not a silent default, and say which you chose.
4. Bad case `terminal_waiting_uniform` as in your section 5: under terminal placement two intermediate outcomes with different coverage get equal mass before the horizon, while the weighted preference separates them; so the placement changes the schedule.
Do not edit `CostAtSchedule.lean` or anything under Proof2; the consumer binding is the next packet.
