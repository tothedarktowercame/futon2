# R8 worked instance: prefix free energy from A, B and q

For claude-32 (runner group 2 in `RUNNER-GAPS-wm.md`). Written by claude-27, 2026-12-07.

## What the Lean says
`DarkTower.WarMachine.Proof2.PrefixFreeEnergyAtMachine` (mathlib4 `darktower`):
- predicted state: `predicted(x) = Σ_{s0} B[s0][x] · sPrev[s0]` (`predictedState`; B is indexed from, to);
- step F: with `joint(s) = A[s][o] · predicted(s)`,
  `F = Σ_{s : q(s) > 0} q(s) · (ln q(s) − ln joint(s))`, and F is infinite (`⊤`) if some state has
  `q(s) > 0` and `joint(s) = 0` (`stepF`, `variationalFreeEnergy`; Parr B.2, `refs/parr2022.txt:12499–12514`);
- an admitted step has `q` equal to the exact posterior `joint(s) / P(o)`, where `P(o) = Σ_s joint(s)`;
  there `F = −ln P(o)` (`stepF_eq_negLogEvidence`);
- prefix F is the plain sum of the admitted steps' F, in nats (`sumF`, `prefixF`).

## Limits
The general statements above are Lean theorems. The numbers below are not Lean-checked: I computed them from
those definitions with exact fractions (`/tmp/c27/r8_instance.py`, copied below the table), logs in floating point.

## The instance
States `a`, `b`; observations `o0`, `o1`.

| | to a | to b |
|---|---|---|
| B from a | 9/10 | 1/10 |
| B from b | 1/5 | 4/5 |

| | o0 | o1 |
|---|---|---|
| A at a | 4/5 | 1/5 |
| A at b | 3/10 | 7/10 |

| step | o | sPrev (a, b) | predicted (a, b) | P(o) | q (a, b) | F (nats) |
|---|---|---|---|---|---|---|
| 1 | o0 | 1/2, 1/2 | 11/20, 9/20 | 23/40 | 88/115, 27/115 | 0.553385238185 |
| 2 | o1 | 88/115, 27/115 | 423/575, 152/575 | 191/575 | 423/955, 532/955 | 1.102096612751 |

Sum over the two steps: **1.655481850936**. Step 2's sPrev is step 1's q (the chain).

## Bad cases for the check
- **Wrong `:f`:** step 1 with `:f 0.5` in place of 0.553385238185 must be refused.
- **Last step in place of the sum:** a prefix `:f` of 1.102096612751 is wrong; the sum is 1.655481850936.
- **q that is not the posterior:** step 1 with `q = (1/2, 1/2)` has F = 0.718583345747 by the formula, which is
  larger than `−ln P(o)`. The Lean does not admit this step (`notPosterior`), so a check that only compares `:f`
  to the formula would pass a step the Lean refuses. The check needs both: q is the exact posterior, and `:f`
  equals the formula.
- **Zero support:** set `A at a` and `A at b` to 0 for `o0`; then `P(o0) = 0`, there is no posterior, and the
  step is the contradiction case (`:contradiction`, not a number).

## Script
```python
from fractions import Fraction as Fr
from math import log
S=['a','b']
B={'a':{'a':Fr(9,10),'b':Fr(1,10)},'b':{'a':Fr(1,5),'b':Fr(4,5)}}   # B[from][to]
A={'a':{'o0':Fr(4,5),'o1':Fr(1,5)},'b':{'o0':Fr(3,10),'o1':Fr(7,10)}} # A[state][obs]
def pred(sp): return {x:sum(B[s0][x]*sp[s0] for s0 in S) for x in S}
def vfe(o,sp,q):
    p=pred(sp)
    if any(q[s]>0 and A[s][o]*p[s]==0 for s in S): return 'TOP'
    return sum(float(q[s])*(log(q[s])-log(A[s][o]*p[s])) for s in S if q[s]>0)
```
