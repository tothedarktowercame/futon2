# Discovery: assembling an A0 rational trial record

Date: 2026-12-21.  Scope: the generic engine at `1de77982b` plus the action
review at `7fd025925`, and `mathlib4/DarkTower/AIF` at HEAD.  This is a map,
not an acceptance fixture.  A record used as evidence must be emitted from an
engine run.

## 1. Stored fields and their producers

Lean's complete rational step type is `QStepRecord` [RationalCheck.lean:157-190],
and the real `StepRecord` it mirrors is converted field-for-field
[RationalCheck.lean:196-225].  In the table, “representative” means a rational
`x` chosen inside a certified interval `[lo,hi]`; its direct absolute budget is
`max(x-lo,hi-x)`.  Midpoints minimize that local budget, but choosing one is
not a proof of clauses that combine correlated quantities: those clauses must
be evaluated on the chosen stored values.

| QStepRecord field(s) | Lean type | Current source | Assembly consequence |
|---|---|---|---|
| `step` | `Fin (H+1)` | `trial/step` advances `:t` [trial.clj:83-172] | Store the pre-increment index; `QStored` checks equality [RationalCheckTrial.lean:400-405]. |
| `A`, `B`, `D`, `W`, `C`, `E` | finite rational tables; `E` is `Recorded ℚ` | validated model [model.clj:98-168]; `preference-at` extends C [model.clj:39-46] | Exact, so no interval budget. A status for `E` is MISSING. |
| `logE` | `Fin nP → ℚ` | `ln-interval` only [transcendental.clj:181-216] | MISSING retained certificate/representative; must satisfy `LogCert` [RationalCheck.lean:431-447]. |
| `beta0` | `ℚ` | model `:beta-prior` [model.clj:170-181] | Exact. |
| `policy` | `Fin nP → Fin H → Fin nU` | canonical enumeration [model.clj:22-37] | Exact. |
| `obs` | `Fin nO` | `Received.said` index [model.clj:184-196] | Present only for `said`; `nothing` uses `QRcv.nothing`, and `obs` is not read by `QBeliefNothing` [RationalCheckTrial.lean:145-151]. |
| `priorUnder` | per-policy optional state distribution | `predicted-state` [belief.clj:15-23], used by `belief-under` [belief.clj:86-116] | Computable exactly but not retained by trial. MISSING retention. |
| `FBefore` | per-policy `Option ℚ` | cumulative `free-energy` can recompute [free_energy.clj:172-199] | MISSING retained representative; chain equality is exact [RationalCheckTrial.lean:429-436]. |
| `logEvidence` | per-policy `Option ℚ` | evidence probability is computed inside belief/F [belief.clj:25-46; free_energy.clj:130-170], log interval available [transcendental.clj:181-216] | MISSING value and Lean `LogCert`. It forces `δ` through F recurrence and `δl` is not used here [RationalCheck.lean:281-295]. |
| `belief` | per-policy optional distribution | exact `belief-under` [belief.clj:118-131] | Already exact; trial retains per-policy beliefs [trial.clj:83-172]. |
| `F` | `Recorded (Option ℚ)` | interval `free-energy` [free_energy.clj:172-199] | MISSING representative/status. Choose inside interval; check F recurrence at `δ` [RationalCheck.lean:294-295]. |
| `risk`, `ambiguity`, `novelty` | `Recorded ℚ` | risk/ambiguity intervals and exact novelty [efe.clj:29-119] | MISSING separate retained terms/statuses: trial keeps only G. Representatives must meet rollout inequalities including log slack [RationalCheckRollout.lean:239-243]. |
| `G` | `ℚ` | interval `expected-free-energy` [efe.clj:121-157] | MISSING representative. It must also equal risk+ambiguity-novelty within `δ·β` [RationalCheck.lean:397-401]. |
| `logPosterior`, `logPrior` | per-policy `Option ℚ` | posterior probability intervals exist [posterior.clj:160-175,214-225], but their logs are not retained | MISSING representatives and `LogCert`; score-difference clauses use absolute `δ` [RationalCheck.lean:431-447]. |
| `posterior`, `policyPrior` | rational vectors | interval posterior/prior [posterior.clj:160-225] | MISSING point representatives. They must be nonnegative and sum within `δ`, and jointly satisfy odds and precision clauses [RationalCheck.lean:431-447]. Independent midpoints need not sum to one; use a rational point certified to lie in the boxes, or refuse. |
| `beta` | `ℚ` | certified bracket [precision.clj:163-196] | MISSING point choice; see section 6. |
| `stateEstimate` | state vector | not computed by generic trial | MISSING: posterior-weighted per-policy belief; checked at `δ` [RationalCheck.lean:584-587]. |
| `action` | `Option (Fin nU)` | interval selection [action.clj:112-154] | Available only when certified/tied. An indeterminate choice has an explicit `δ` cost; see section 5. |
| `handedDown`, `handedFirst` | optional outcome distributions | no generic function | MISSING. `QHanded` requires the predicted next/initial outcome within `δ` and exact presence conditions [RationalCheck.lean:605-610]. |

`QRollout` has exactly `logA : Fin nS → Fin nO → ℚ`, `logC : Fin
(H+1) → Fin nO → ℚ`, and `logPred : Fin nP → Fin (H+1) → Fin nO → ℚ`
[RationalCheckRollout.lean:62-71].  The engine can compute all positive
arguments exactly (`A`, `C`, and `belief/predicted-outcome` at
[belief.clj:69-76]), and `ln-interval` can bound their logs, but it does not
retain rational representatives or Lean certificates.  Thus all three stored
arrays are MISSING as record artifacts.

`QTrialRecord` stores `stop`, `step`, `rcv`, `logs`, `smoothed`, `etaA`,
`etaC`, `etaE`, `omegaA`, `omegaC`, `omegaD`, `omegaE`, `testValue`,
`testBound`, `wholeCounts`, `dBefore`, `dAfter`, `eBefore`, `eAfter`, and
`dHanded` [RationalCheckTrial.lean:307-332].  `stop/step/rcv` have partial
counterparts in trial state [trial.clj:49-78,83-172]; `logs` is missing as
above; `smoothed`, stopping-test values/bound, handed D, every learning rate,
forgetting rate and before/after count are MISSING.  Model D/E can seed
`dBefore/eBefore`, but doing so would assert count provenance which the engine
does not possess. `QWholeCounts` itself contains `aBefore`, `aAfter`,
`cBefore`, `cAfter` [RationalCheckTrial.lean:299-305].

## 2. Log certificates and `n`, `δl`

`LogCert n δ l v` is not an interval payload.  It is the decidable rational
proposition `0<n`, `-n≤l+δ`, `l-δ<n`, `expHi n (l-δ)≤v`, and
`v≤expLo n (l+δ)` [RationalCheck.lean:114-120].  It proves
`exp(l-δ)≤v≤exp(l+δ)` and hence `|log v-l|≤δ`
[RationalCheck.lean:122-146].  Here `n` controls the rational exponential
bounds `expHi/expLo`; it is not the atanh series term count returned as
`:fuel` by Clojure.  A Clojure `[lo,hi]` proves a fact about `log v`, but does
not directly inhabit `LogCert`: assembly must choose rational `l`, choose
`δl ≥ max(l-lo,hi-l)`, and search/verify a positive Lean `n` satisfying the
five rational inequalities.  Treating Clojure fuel as `n` without checking
those inequalities would be invalid.

`QRolloutValid` applies `LogCert n δl` to nonzero A, every C, and nonzero
predicted outcomes [RationalCheckRollout.lean:228-238].  Its ambiguity and
risk checks charge respectively `δl·ambiguitySlack` and
`2δl·riskSlack`, and require the resulting totals to fit `δ·beta`
[RationalCheckRollout.lean:239-243].  `QCommon`, and therefore both `QBefore`
and `QAtStop`, receives the same `δ`, `δl`, and `n`
[RationalCheckTrial.lean:215-236].

## 3. The tolerance budget

Absolute-`δ` clauses include distribution sums/model/preference
[RationalCheck.lean:227-257], Bayes and F recurrence [RationalCheck.lean:281-295],
G sum [RationalCheck.lean:397-401], posterior score differences and precision
[RationalCheck.lean:431-447], action/estimate [RationalCheck.lean:584-587],
handoff [RationalCheck.lean:605-610], inter-step chain
[RationalCheckTrial.lean:429-436], smoothed state [RationalCheckTrial.lean:470-475],
and all count learning equations [RationalCheckTrial.lean:441-464].
Multiplicative exponential bounds occur only through `LogCert`'s
`exp(l±δ)` envelope [RationalCheck.lean:122-146]; rollout converts their
`δl` cost into the absolute `δ·beta` budget described above.

At fuel 20, outward rounding uses 80 significant bits (`4·fuel`) in every
public transcendental result [transcendental.clj:117-139].  One directed
rounding contributes less than one ulp at that magnitude, so a single
representative has local half-width on the order of `2^-80 ≈ 8.3e-25` times
its magnitude; composed F/G intervals may be several ulps.  Therefore the
arithmetic-model record should derive, not assume, `δ`: after choosing all
rationals, take the maximum actual residual of every absolute clause and the
rollout requirements `(term residual + log slack)/beta`.  The existing
`<1e-9` tests are only coarse assertions and are not an admissible record
budget.  `checkRun_sound` and full `check_sound` establish real validity at
`3δ`, not at `δ` [RationalCheckTrial.lean:526-529,743-749].

## 4. `Received.nothing`

Yes. `QRcv.nothing` has a zero learning vector [RationalCheckTrial.lean:99-126].
`QBeliefNothing` requires belief=prior, no log evidence, and
`F.value=FBefore` [RationalCheckTrial.lean:145-151], and its soundness proves
the real `BeliefValidNothing` clauses [RationalCheckTrial.lean:155-180].  This
is precisely the engine's declared reduction that a nothing step contributes
zero F [free_energy.clj:38-44,130-170].  Thus the reduction now has a Lean
record-side statement; emitting and passing this clause would discharge the
current `:lean-correspondence :none` provenance.  It does not by itself prove
the rest of the step or learning.

## 5. Indeterminate selection

`QAction` asks only that the stored action's mass be within `δ` of every
action's mass [RationalCheck.lean:584-603].  Consequently an indeterminate
interval result can be made valid by choosing candidate `a` and taking at
least `δ_action = max_u(max(0, hi_u-lo_a))`, plus posterior-representation
error.  This is an approximate `ActionValid.most`, not a certified Lean
`Selects`; exact `Selects` is not what the rational checker claims.

Recommendation: do not silently select. Emit either (a) no QRunValid record
and the current typed indeterminate, or (b) an explicitly approximate record
whose chosen action, candidate set and computed `δ_action` are reported, with
an operator-supplied maximum admissible δ. Raising δ merely until a preferred
candidate passes would hide the engine's uncertainty and violate the
no-façade rule.

## 6. Precision representative

For any rational `β` inside the settled bracket, recompute point posterior,
prior and G representatives, then the exact rational residual
`|β0-β+Σ(π-π0)G|`; `QPosterior` requires that residual ≤δ
[RationalCheck.lean:431-447].  The midpoint is the natural size-bounded first
candidate, but the bracket alone does not certify its residual: bisection can
stop because a midpoint error interval straddles zero
[precision.clj:139-161].  The honest δ is the upper absolute endpoint of
`precision-error` at the chosen β [precision.clj:29-58], enlarged for the
chosen F/G/posterior representatives.  If that δ exceeds the admissible
record budget, assembly refuses. No endpoint or midpoint is privileged by
Lean, and root uniqueness is explicitly not claimed in the precision result
[precision.clj:108-116].

## 7. Small implementation slices

To reach an engine-emitted `QRunValid` record (the counts-independent checker
is `checkRun` [RationalCheckTrial.lean:507-512]):

1. Retain per-step exact prior/belief chains, F-before, received value and
   index; emit the `QStored`, `QSame`, and `QChain` fields. These clauses are
   exact except chain's δ [RationalCheckTrial.lean:399-436].
2. Add a generic log-certificate adapter: choose `l`, derive `δl`, find and
   verify Lean `n`; retain evidence, A/C/prediction and habit logs. It must
   refuse when `LogCert` cannot be established.
3. Retain separate risk, ambiguity, novelty and F/G representatives and
   statuses; compute the least residual δ satisfying `QBelief`, `QGSum`, and
   `QRolloutValid` [RationalCheck.lean:279-295,397-401;
   RationalCheckRollout.lean:228-243].
4. Choose β under section 6, construct coherent posterior/prior rational
   points (not coordinate midpoints), their log certificates, estimates, and
   precision residual.
5. Emit action and exact generic handoff predictions, with explicit refusal
   or bounded approximate action as in section 5; this completes `QBefore`.
6. Add a real stopping predicate, smoothed state, and final no-action/no-handoff
   step, completing `QAtStop`, `QRunState`, and `QTest`
   [RationalCheckTrial.lean:231-293,468-489]. Then invoke Lean `checkRun` on
   the serialized engine record; do not use a handwritten record as evidence.

Only after that, reach `QCountsValid`:

7. Introduce actual A/C/D/E concentration counts and their provenance;
   `QCounts` requires positive before counts and proves the stored model is
   normalized from them [RationalCheckTrial.lean:440-451].
8. Implement smoothing and the A/C/D/E updates with explicit η and ω;
   `QLearn` checks every after-count equation [RationalCheckTrial.lean:453-466].
9. Emit `QWholeCounts`, before/after D/E and learning parameters, then run
   full `check`; passing implies `TrialRecord.Valid (3δ)`
   [RationalCheckTrial.lean:501-509,743-749].

## 8. Same-input fixtures

`QOneStep.record` is the smallest full record: one state/outcome/policy, no
actions, and it includes concrete learning counts [RationalCheckTrial.lean:753-778].
It is excellent for serializer/checker plumbing but too degenerate to exercise
the arithmetic model's B, policy competition, precision or action.
`QTwoOutcomes` plus the two-step trial has one action and real log slack and
chain/learning clauses [RationalCheckTrial.lean:1017-1085], making it the
smallest useful same-input run fixture. `QSoftTwoStates` is two-state and
exercises a soft observation [RationalCheckTrial.lean:875-1011], which the
current generic `Received` does not implement, so it is a later fixture.
`RunRecordExample.lean` demonstrates real-valued validity rather than the
rational checker, while `RationalCheckKindsExample.lean` exercises kinds;
neither is smaller or closer than `QTwoOutcomes` for A0. The recommended first
fixture is therefore: encode the `QTwoOutcomes` model as a normal A0 model,
run it, emit the record, and compare the emitted record/check result—never
substitute Lean's prepared record for engine output.
