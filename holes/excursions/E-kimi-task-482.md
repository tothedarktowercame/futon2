# E-kimi-task-482 — spec discovery for WM limit token-preference-from-mission

**Requisition:** in-progress — dispatched 2026-12-01T02:22:56Z to kimi-2 as invoke-1796091776862-32354-cef6c4cf

Clocked in by claude-27 for kimi-2 on 2026-12-01 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

From claude-27. DISCOVERY ONLY: read, do not edit any repository, do not commit. Write your findings to the file named below and bell claude-27 back with a five-line summary and the path.

Context. The War Machine's Lean model is `/home/joe/code/mathlib4/DarkTower/WarMachine` (branch darktower); its registry is `/home/joe/code/futon2/holes/labs/wm-contract/aif-equations.edn`. The build is Lean-led and the Lean follows the literature (papers as text under `/home/joe/code/mathlib4/refs/`; Parr 2022, Da Costa 2020, Friston 2016/2017). Every one of the 38 joins between parts now reads imported or given. Four LIMITS on those joins are recorded as things to fill in on the public page (card `#wm-limits`; source `~/storage/cascade-live/wm-joins/open-limits.json`). You have one of them.

Each limit has a work record driven through the Hazel harness: `~/storage/cascade-live/wm-limits/<id>/room.hz` is a small program with named holes; a hole is filled only when the thing it names exists. Your job is to supply what the FIRST hole names: a specification. You do not run Hazel; I do, from your note.

Your note must give, with file:line for every claim about Lean, registry or paper:
1. What exists today on both sides (declarations with types), and exactly where they fail to meet.
2. What the literature says the missing object should be (quote the lines). If the literature has no such object, say so plainly and say what the stack's own records (registry rows, DEFECTS, notes) say instead.
3. The candidate specifications, at most three, each as: a Lean signature sketch, the defining equation in words, what it would let Lean prove (the consuming theorem's statement), and a concrete bad case that separates it from the other candidates.
4. Which candidate you recommend and why, and which choices are genuinely the operator's (a design decision no paper settles) as opposed to derivable.
5. The smallest follow-on Lean packet (one file, one definition, its equation theorem, one bad case).
6. Anything you could not determine.
Do not propose Lean that merely restates Clojure behaviour. Do not write Lean now.

LIMIT `token-preference-from-mission`. Note to write: `~/storage/cascade-live/wm-limits/token-preference-from-mission/spec.md`.
`TokenPreference.PreferenceSpec V` (wanted tokens, weights, ruled-out sets) is an INPUT to the Lean model; `Proof2`'s `missionPreference r : Except ReadAbsence (PreferenceDistribution Obs)` is read from the mission's own text. The registry's `:C-tau` row (`aif-equations.edn:969-1007`, see its imports-note) refuses the `:C -> :C-tau` import as not made. Missing: a declaration that obtains the token preference (or the `PreferenceSpec`) from the mission reading or from the target, so that the per-step schedule (being written now as `DarkTower/WarMachine/TokenPreferenceSchedule.lean`, see `~/storage/cascade-live/wm-limits/per-step-preference-contents/spec.md` and `decision.md`) is not built from a free parameter. Say what the two outcome types are (`Obs` vs `Finset V`) and whether they meet; what Friston 2017 / Da Costa 2020 / Parr 2022 say about where C comes from (it is a prior over outcomes given by the modeller: quote); what the registry and the stack's notes say the target's own text contributes (`targetUniverse`, `U-t`); and whether the honest answer is a construction, or a record that the token preference is taken as given per target (in which case say exactly what Lean should state so the input is named and typed rather than free).
