# R20 worked instance: a viable range and the risk of a predicted reading

For claude-32 (runner group 5 in `RUNNER-GAPS-wm.md`; waits on B5). Written by claude-27, 2026-12-07.

## What the Lean says
`DarkTower.WarMachine.R20Interoception` (mathlib4 `darktower`); Parr 2022, "Homeostasis, Allostasis, and
Interoceptive Processing": viable ranges are stated as priors over interoceptive observations.
- A reading modality has finitely many values. `C` is the preference over them and `P` a policy's predicted
  distribution over them.
- `PrefersViable C viable`: every viable value has strictly higher preference than every non-viable value.
- `HardRange C viable`: non-viable values have preference 0.
- `interoceptiveRisk P C = Σ_{i : P(i) > 0} P(i) · ln(P(i) / C(i))`, and it is infinite (`⊤`) if some value has
  `P(i) > 0` and `C(i) = 0`.
- A tick record (`InteroceptiveTickRecord`) holds the viable set, the preference and, per candidate policy, its
  prediction and reported risk. It conforms when the preference prefers the viable set and every reported risk
  equals `interoceptiveRisk` of that prediction.

## Limits
- The preference (9/10, 1/10), the viable set and the two point predictions are the module's own example
  (`gaugePreference`, `viableGauge`, `goodInteroceptiveTick`, proved to conform). The decimal values and the
  two mixed predictions are my arithmetic, not Lean-checked.
- One modality with two values. The Lean does not say which of the machine's readings are modalities, nor
  how a policy's predicted distribution over a reading is produced. `evaluate-wire` has neither today.

## The instance
Modality: a gauge with values `inRange`, `alarm`. Viable set {`inRange`}. Preference C = (9/10, 1/10).

| predicted P (inRange, alarm) | risk (nats) |
|---|---|
| 1, 0 | ln(10/9) = 0.105360515658 |
| 0, 1 | ln 10 = 2.302585092994 |
| 1/2, 1/2 | 0.510825623766 |
| 1/10, 9/10 | 1.757779661869 |

With a hard range, C = (1, 0): P = (1, 0) has risk 0, and any P with alarm mass above 0 has infinite risk.

## Bad cases for the check
- **Reversed preference:** C = (1/10, 9/10) with viable {`inRange`}. Refused (`reversedPreferenceTick_rejected`).
- **Equal reported risks:** predictions (1, 0) and (0, 1) both reporting risk 0. Refused (`equalRiskTick_rejected`).
- **Expectation used as preference:** a record whose C is the expected distribution (1/10, 9/10). Under that
  expectation the alarm is the less surprising reading, while under the preference the in-range prediction has
  the lower risk (`expectation_and_preference_differ`); a check must read C, not the expectation.
- **Infinite risk reported as a number:** hard range, P = (1/2, 1/2), reported risk finite. Must be refused.
