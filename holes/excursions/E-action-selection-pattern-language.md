# E-action-selection-pattern-language: reading an action off a built cascade

Status: DRAFT candidates by claude-67, 2026-12-27, for interactive work with
Joe. Not installed in `futon3/library`; nothing reads this file.

Joe, 2026-12-27: "just like we've got a pattern language for cascade
construction, let's build a pattern language for action selection, but let's
root it and the mechanism that we use in the active inference formalism, which
we have to hand and we've been using all along for months now … I don't think
we should be guessing, I think we should be building the machine and we could
step through it interactively." Earlier the same day: "it's more like a Turing
machine where instead of running it on a tape, we run it on a cascade."

Context: `E-wm-lifecycle-breadcrumbs.md`, the sections dated 2026-12-27.

## 1. What the formalism already fixes

Each row is a step of one turn of active inference as the Lean states it
(mathlib4 `darktower`, `DarkTower/AIF/`). The candidate patterns in section 2
are these steps said for a cascade; none adds a mechanism.

| Step | Lean | What it says |
|---|---|---|
| candidates | `Construction.lean`: `actionsNow` (:334), `Generates` (:413), `GeneratesUnits` (:442) | the policies are the orders of units the built cascade generates from the current situation; a unit is usable when its needs are available |
| transition | `Construction.lean`: `cascadeStep` (:368) | enacting a unit adds what its THEN corners yield to the situation |
| prediction | `PolicyRollout.lean`: `rolloutState` (:38), `predictedOutcome` (:114) | each policy is rolled forward to predicted states and observations |
| G | `Risk.lean` `risk` (:27), `Ambiguity.lean` `ambiguity` (:25), `PolicyHorizon.lean` `horizonEFE` (:61) | G of a policy is the sum over its steps of risk (distance of predicted observations from C) and ambiguity |
| habit | `Construction.lean`: `generatedUnitHabit` (:635 region), `IsUnitEnactmentOf` | a policy the cascade does not generate has weight zero |
| choice | `PolicySelection.lean`: `selectionPosterior` (:29); `PolicyPrecision.lean` | probability of a policy is softmax of log habit − F − G/β; infinite risk excludes |
| act and re-read | `Turn.lean`: `restOfPolicy` (:296), `planningModel` (:259) | after one step the belief is updated and the rest is planned again from there |
| ending | `Stopping.lean` | a lower run ends on a condition, not only at its planned length |
| learning | `Learning.lean`, `Habit.accumulate` (:143) | counts and habit are updated from what was observed and chosen |

I read the module headers and the definitions named; I did not re-read the
proofs.

## 2. Candidate patterns

Form: IF / HOWEVER / THEN / BECAUSE, with the Lean root and what would show
the pattern being violated. Names are provisional.

### AS-1 Read what is enabled now
- IF: a cascade has been handed over and the build is in some state.
- HOWEVER: the cascade lists everything that will eventually be done, and the
  order it was written in looks like a plan.
- THEN: take as candidates only the units whose needs are met by the current
  situation: the reading's particulars plus what the filled holes have
  produced. Always include the empty unit.
- BECAUSE: `actionsNow`, `GeneratesUnits`; the empty unit is always generated
  (`generatesUnits_empty`).
- Violation: an action whose pattern is not in the cascade, or whose needs are
  not yet produced.

### AS-2 A run is an order, and each order is its own candidate
- IF: more than one unit is enabled, now or later.
- HOWEVER: two orders of the same units end in the same place.
- THEN: enumerate runs (orders of units to the horizon) and score each
  separately.
- BECAUSE: `Generates` is per policy; Requirements Q10 (same patterns in a
  different arrangement are distinct policies with their own G).
- Violation: scoring a set of units once, or ranking single units.

### AS-3 Roll each run through the typed construction
- IF: a run is to be scored.
- HOWEVER: the cascade says what each unit yields but not what will be
  observed when it is tried.
- THEN: roll the run forward: each unit moves holes (typed -> filled) with the
  instrument's reliability, and predicts a judge's verdict and a cost. The
  predicted state of the hole list is the predicted situation.
- BECAUSE: `rolloutState`, `predictedOutcome` over `cascadeStep`; the
  per-attempt observation model already in `LifecycleTurnModel.lean`.
- Violation: G computed without a predicted observation per step.

### AS-4 Score a run by what it is expected to show against C, and by how unsure the showing is
- IF: runs have predicted observations.
- HOWEVER: finishing more holes looks better whatever they are.
- THEN: G(run) = sum over steps of risk against C plus ambiguity. C is the
  learned preference over observations; nothing else enters as a completion
  rule.
- BECAUSE: `risk`, `ambiguity`, `horizonEFE`. Joe 2026-12-27: preference means
  C only; benefits are not completion criteria.
- Violation: a count of filled holes, or a mission-completion flag, used as
  the score.

### AS-5 Only what the cascade generates can be chosen
- IF: habit or history favours some action.
- HOWEVER: a familiar action may not belong to this cascade.
- THEN: habit weight is zero for any run the cascade does not generate from
  the current situation.
- BECAUSE: `generatedUnitHabit`, `IsUnitEnactmentOf`,
  `selected_outside_refused` (`ActiveInferenceProfile.lean:192`).
- Violation: an enacted unit with an occurrence outside the selected cascade.

### AS-6 Choose with a temperature, take one unit, read again
- IF: runs are scored.
- HOWEVER: the best run was scored on predictions.
- THEN: choose by the policy posterior (softmax of log habit − F − G/β), enact
  only the first unit of the chosen run, take the judge's verdict, update the
  hole and the belief, and go back to AS-1.
- BECAUSE: `selectionPosterior`, `restOfPolicy`, `planningModel`.
- Violation: enacting a whole run without re-reading after an observation.

### AS-7 The empty run is the hand-back
- IF: the empty unit's run has the highest posterior, or nothing is enabled.
- HOWEVER: stopping looks like failure.
- THEN: return the hole to the operator with the considered units and why
  they do not settle it (the existing operator-return request), or hand back
  to construction if a pattern is missing.
- BECAUSE: `generatesUnits_empty`; `Stopping.lean`; `OperatorReturnValid`
  (`LifecycleTurn.lean`). Open: which of the two hand-backs applies when.
- Violation: a return with no considered units recorded.

### AS-8 Bound the search, and say what was not searched
- IF: the runs are too many to enumerate.
- HOWEVER: a partial search returns a minimum that looks exact.
- THEN: search to a stated bound (fuel: depth and number of runs), record the
  bound and how many runs were scored, and treat the result as the minimum
  over those runs only.
- BECAUSE: Joe 2026-12-27: "we compute an exact approximation, but not a true
  minimum, and this is one place we need some notion of fuel"; fuel governs
  recursion, not tokens. No Lean statement yet.
- Violation: a selection record with no count of runs scored.

## 3. What is not covered

- AS-7's choice between returning to the operator and returning to
  construction.
- AS-8 has no Lean statement.
- Whether the reading patterns themselves are chosen among by G (several ways
  of reading) or are one fixed reading. Section 2 is one reading.
- Fitting patterns to a reading (layer 2's input) is outside this set.

## 4. Stepping through interactively

Proposed first walk, by hand, as design work and not as evidence that the
machine runs:
1. Take one live admitted mission and its pinned prose-to-hole reading.
2. Fit three or four library patterns to it as double squares, corners
   pointing at spans of the reading (layer 2, done by hand here).
3. Write the hole list those THEN corners give, all untyped.
4. Apply AS-1 to AS-7 once: enabled units, runs, predicted verdicts, G per
   run with a stated C, choice, one step, re-read.
5. Note every place a number or rule had to be made up. Those are the gaps.
