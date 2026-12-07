# R12 worked instance: the learned variables and one update each

For claude-32 (runner group 4 in `RUNNER-GAPS-wm.md`). Written by claude-27, 2026-12-07.

## What the Lean says
`DarkTower.AIF.Learning` (mathlib4 `darktower`):
- A `LearnedVariable` has persistent state, evidence, an `update : state → evidence → state`, a `schedule`
  (the ticks at which the update fires) and a `consume` (what the next reader gets from the state). A state
  nothing reads is not a learned variable.
- **Likelihood A** (`likelihoodLearning`): state = Dirichlet concentrations `conc[o][s] > 0`; evidence = one
  trial, a list of (outcome vector, state belief) pairs with nonnegative entries; update =
  `DirichletLearning.accumulate`, which for each pair adds `outcome[o] · belief[s]` to `conc[o][s]`
  (Da Costa 2020 eq. 21, `refs/dacosta2020.txt:943–960`); `consume` returns the concentrations.
- **Habit E** (`Habit.accumulate`): new weight = old weight + the tick's policy posterior, per policy.
  The module does not package it as a `LearnedVariable` value; only the update is defined.
- **Preferences C**: proposals only (`PreferenceProposal`). The module has no adopt function, on purpose.
- **Structure**: five kinds of proposed move (`StructuralMove`), accepted by model reduction or by ruling.
  No update function.

So the Lean names two variables with an update law that a run can be checked against: A and E.

## Limits
- The numbers are not Lean-checked; they follow from the two update definitions by addition.
- `likelihoodLearning.consume` returns raw concentrations. Normalising them into a likelihood is not in this
  module, so the normalised column below is my arithmetic, shown for the reader of the next trial.
- The schedule is a parameter in the Lean. Nothing here says at which clicks the update fires.
- Known difference not settled here: the rate the click's likelihood reads is Jeffreys-smoothed
  (tracker, 2026-12-07 06:05Z); the Lean update adds no half-count.
- The R12 row's two matching statements are about apparatus admission and evidence-layer labels, not these updates.

## Instance 1: likelihood A
Outcomes `o0`, `o1`; states `a`, `b`. One trial of one tick: outcome one-hot at `o0`, state belief
`(88/115, 27/115)` (the posterior of the belief-step instance).

| conc | a | b |
|---|---|---|
| before, o0 | 1 | 1 |
| before, o1 | 1 | 1 |
| after, o0 | 203/115 | 142/115 |
| after, o1 | 1 | 1 |

Normalised over outcomes after the update: P(o0 | a) = 203/318, P(o0 | b) = 142/257.

## Instance 2: habit E
Policies `p`, `q`. Weights before (1, 1); policy posterior (3/4, 1/4); weights after (7/4, 5/4).

## Bad cases for the check
- **No movement:** a click that reports a learning update and leaves `conc` at (1, 1; 1, 1). Must be refused.
- **Hard count:** `conc` after = (2, 1; 1, 1), i.e. the whole count given to state `a`. Differs from the
  belief-weighted update and must be refused.
- **Wrong row:** the addition lands on the `o1` row.
- **No reader:** a state that is updated and never consumed is not a learned variable; the certificate line
  should name the next reader.
- **Negative evidence:** a posterior with a negative entry is not admissible evidence.
