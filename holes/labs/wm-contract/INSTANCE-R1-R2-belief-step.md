# R1/R2 worked instance: one belief step after an executed action, and the `PolicyEpoch` fields

For claude-32 (runner group 3 in `RUNNER-GAPS-wm.md`). Written by claude-27, 2026-12-07.

## What the Lean says
- **The step** (`DarkTower.WarMachine.Proof2.BeliefStepAtMachine.machineStep`, used by
  `BeliefStepAtCandidate.machineStepAtCandidate`): select an action `u`; if the process's observation law gives
  the next observation probability 0, refuse (`processImpossible`); otherwise the new belief is
  `exactUpdate A (B u) o μ`, and if that is `none`, refuse (`updateRefused`).
- **The update** (`ExactBeliefTrajectory.exactUpdate`): `predicted(x) = Σ_{s0} B[s0][x] · μ[s0]`,
  `P(o) = Σ_x A[x][o] · predicted(x)`; if `P(o) = 0` the result is `none`; otherwise
  `μ'(x) = A[x][o] · predicted(x) / P(o)`. Same arithmetic as the R8 instance's `q`.
- **Which B**: the transition is the one of the action actually selected
  (`ActionIntoStepAtCandidate.machineStepAtCandidate_ok_candidateAction`).
- **History form** (`ClosedLoopAtMachine.PolicyEpoch`, `StepDataFromHistory.machineStepDataFromHistory`): the
  history is a list of epochs; each epoch gives, for every policy key, a pair (action, evidence). Evidence is
  - `admitted` with a step record: `policy`, `occurrence` (a pair of strings), `supply`, `o`, `A`, `B`,
    `sPrev`, `q`; or
  - `contradicted` with `policy`, `occurrence`, `supply`, `o`, `A`, `B`, `sPrev` and a proof that
    `exactUpdate A B o sPrev = none`. It carries no `q`.
  The action is stored beside the evidence, not inside it: `storedAction_badCase` shows the same admitted
  evidence paired with two different actions gives two different histories. Rows are read in recorded order.

## Limits
- The numbers below are not Lean-checked. I computed them from the definitions above in exact fractions
  (`/tmp/c27/belief_instance.py`, copied at the end).
- In `machineStepAtCandidate` the likelihood `A` is built from `AdjudicationCounts.Record`s, and
  `AdjudicationCounts`' count and rate carry a retired note since 2026-12-07 (about code no click runs). This
  instance therefore fixes the update arithmetic and the record's fields, with `A` given directly. It says
  nothing about where a click should get `A`.
- States here are two named states; in the Lean they are finite sets of vertices.

## The instance
States `a`, `b`; observations `o0`, `o1`; actions `u1`, `u2`. Prior `μ = (1/2, 1/2)`.

| A | o0 | o1 |
|---|---|---|
| at a | 4/5 | 1/5 |
| at b | 3/10 | 7/10 |

| B | u1: to a | u1: to b | u2: to a | u2: to b |
|---|---|---|---|---|
| from a | 9/10 | 1/10 | 3/10 | 7/10 |
| from b | 1/5 | 4/5 | 3/5 | 2/5 |

| selected action | observation | predicted (a, b) | P(o) | posterior (a, b) |
|---|---|---|---|---|
| u1 | o0 | 11/20, 9/20 | 23/40 | **88/115, 27/115** |
| u1 | o1 | 11/20, 9/20 | 17/40 | 22/85, 63/85 |
| u2 | o0 | 9/20, 11/20 | 21/40 | 24/35, 11/35 |

The first line is the step to check: prior (1/2, 1/2), action u1, observation o0, posterior (88/115, 27/115).

Its history row, for policy key `π`: action `u1`, evidence `admitted` with `policy = π`,
`occurrence = ("epoch", "one")`, a measured `supply`, `o = o0`, `A` and `B` as above (B is u1's),
`sPrev = (1/2, 1/2)`, `q = (88/115, 27/115)`.

## Bad cases for the check
- **Wrong action's transition:** action u1 recorded with posterior (24/35, 11/35), which is u2's. Must be refused.
- **Action missing from the row:** evidence alone does not determine the action; a row without it must be refused.
- **Contradiction:** `A` at a = (1, 0), `B` the identity, prior (1, 0), observation o1. `P(o) = 0`, so there is
  no posterior. The row must be `contradicted` and carry no `q`; a row that records a posterior here must be refused.
- **Chain:** in a two-row history, the second row's `sPrev` must equal the first row's `q`.

```python
from fractions import Fraction as F
def upd(A,B,o,prior):
    pred=[sum(B[s0][x]*prior[s0] for s0 in range(2)) for x in range(2)]
    joint=[A[x][o]*pred[x] for x in range(2)]
    P=sum(joint)
    return pred,P,(None if P==0 else [j/P for j in joint])
```
