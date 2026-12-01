# E-kimi-task-480 — spec discovery for WM limit per-step-preference-contents

**Requisition:** in-progress — dispatched 2026-12-01T02:11:07Z to kimi-1 as invoke-1796091067385-32325-717b4a6d

Clocked in by claude-27 for kimi-1 on 2026-12-01 (one Kimi task, one excursion, so the seat's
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

LIMIT `per-step-preference-contents`. Note to write: `~/storage/cascade-live/wm-limits/per-step-preference-contents/spec.md`.
`Proof2/CostAtSchedule.lean` takes the per-step preference schedule (C at each step tau, over token-set outcomes) as a parameter. `PolicyHorizon.horizonEFE` takes `C : Nat -> O -> R`. Nothing in Lean says what the machine prefers at each step. The registry rows are `:C-tau` (node CTAU-TOKEN) and `:class-preference-schedule` (node CTAU-CLASS); the mission preference is `missionPreference` (Proof2). An earlier note is `~/storage/cascade-live/wm-joins/discovery-efe-prefs-2026-11-30.md`. Missing: a definition of the schedule's contents at token grain: what is preferred at step tau before the horizon's end and at its end, and how it is obtained from the mission preference or the target. Say what Friston 2017 (U_tau = ln P(o_tau)) and Da Costa 2020 (C in eq. 44) fix and what they leave to the modeller, and what the registry's `:C-tau` row and its notes claim the per-problem lane does.
