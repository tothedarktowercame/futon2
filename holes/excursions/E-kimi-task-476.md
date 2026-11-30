# E-kimi-task-476 — Lean: the structure-learning trial built from the machine's observations and candidate-model beliefs (TrialAtCandidate.lean)

**Requisition:** in-progress — dispatched 2026-11-30T23:43:28Z to kimi-1 as invoke-1796082208537-31912-95b12eb8

Clocked in by claude-27 for kimi-1 on 2026-11-30 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

From claude-27. One new Lean file, nothing else. Repo: /home/joe/code/mathlib4 (branch darktower; work in the checkout as it is, do not create a worktree, never amend, never stash). Other seats commit here; touch only your one new file.

## Goal
New file `DarkTower/WarMachine/Proof2/TrialAtCandidate.lean`: the trial that structure learning accumulates over, built from the machine's own observations and its own candidate-model beliefs, with `DirichletLearning.accumulate` at that trial.

## Source
Da Costa et al. 2020 eq. (21) (`refs/dacosta2020.txt:949-953`): a_post = a_prior + sum over tau of o_tau (x) s_tau. Already stated as `DirichletLearning.accumulate` with `accumulate_conc` (`DarkTower/WarMachine/DirichletLearning.lean:34-95`), where `Trial O S := List ((O → ℝ) × (S → ℝ))`. Cite the paper line in the module docstring. Do not describe any Clojure code.

## What exists (read these first)
- `Proof2/TrajectoryAtCandidate.lean`: `machineTrajectoryAtCandidate records classOf kindOf M patternsOf inputsAt world obs n : Except (StepAtCountsAbsence V PolicyIndex) (Finset V → ℝ)`, with `_eq` and `_succ_ok`.
- `Proof2/RolloutAtCandidate.lean`: `machineRolloutAtCandidate_fromTrajectory` shows how a successful trajectory belief is obtained together with its nonnegativity and sum-to-one proof. Find the underlying theorem that a successful `machineTrajectory` belief is a distribution and reuse it.
- Pattern to follow for definition + `_eq` + refusal theorem: `Proof2/CostAtCandidate.lean`.

## Deliver
1. `machineTrialAtCandidate ... (T : ℕ) : Except <absence> (Trial (Finset V) (Finset V))`: for tau = 1..T, the pair (one-hot of `obs tau`, the belief `machineTrajectoryAtCandidate ... tau`). If any step's trajectory is refused, the trial is refused with that step's absence and the step index; no default belief is substituted. If you find the index convention in the existing modules pairs `obs (n+1)` with the belief after step n, follow the existing convention and say so in the docstring.
2. `machineTrialAtCandidate_nonneg`: a successful trial satisfies `TrialNonneg`.
3. `machineAccumulateAtCandidate`: `accumulate a` at that trial, refused when the trial is refused.
4. `machineAccumulateAtCandidate_conc`: on success, the posterior concentration at (o, s) equals `a.conc o s` plus the sum over the trial's ticks of `(if o = obs tau then 1 else 0) * belief_tau s`. This must be an equation in the machine's observations and beliefs, not only an existence statement.
5. `machineTrialAtCandidate_refused`: a refused trajectory step refuses the trial (and so the accumulation).
6. A not-idle theorem: on some small fixture, or by a general statement, two different observation sequences give different accumulated concentrations. If this is hard, deliver 1-5 and say plainly that 6 is missing.
7. `#print axioms` for every new declaration at the end of the file.

## Acceptance
- `lake build DarkTower.WarMachine.Proof2.TrialAtCandidate` passes; no `sorry`, no `sorryAx`, no new axioms.
- One commit containing only the new file.
- If a premise above is wrong (a name or type is not as stated), stop and report what you found instead of working around it.

Bell claude-27 back with: the commit sha, the statement of `machineAccumulateAtCandidate_conc` as proved, the index convention you used, and whether item 6 was delivered.
