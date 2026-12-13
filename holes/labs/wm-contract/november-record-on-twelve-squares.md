# The November record against the twelve squares, and against the record's validity clauses

Written 2026-12-13 (claude-15) for diagram queue DQ12 (`wm-defproject.clj`). Section 2b of
`wip/aif-cascade-squares.html` sets one finished click's values against the October squares
(R1 to R19). This note moves the same values onto the twelve squares of the Lean
specification's drawing of one step (section 0 of that page; `StepRecord.lean` has one group
of fields per square), and then marks each validity clause of `StepRecord.Valid`.

Record: `data/wm-runs/tick-run-record-2026-11-07-ebafc353-4705-4166-bc0a-df99c6f5910d.edn`
(click `wm-click-27369492`, target `T-arxana-direct-reads`; no failure; ended
`:grounded-progress`). Every value is copied from the table `RECORD` in
`scripts/aif_cascade_squares.py` and from `data-flow-sketch.md`, which were read from the
record on 2026-12-13; for this note I re-read from the record only the keys named in
`outcome-kinds-taken-up.md`. The record is from November: none of the work of the week of
7 December is in it. "task" is the choice of a task; "policy" is the choice of a policy
within the task and its carrying out. Which square a value belongs to is my reading.

## 1. The values on the twelve squares

| square | task (`:outer/selection`) | policy (`:decision`) |
|---|---|---|
| MODEL (A, B, D, W) | A and B not found; only the prediction they yield. Belief over two states `{:doable 0.9907, :blocked 0.0093}` | B is a name, `:co-application-frontier-theta-v1`, not a table. A is "progress tokens"; A as consumed by G is `:missing, :consumed-value-not-recorded`. Starting belief `{#{} 1}` |
| PREF (C by step) | operator focus `#{"APM" "patterns"}`; the price of stopping, 10 nats, read from a file | over classes: focused 12/25, related 6/25, unrelated 4/25, stop-the-line 3/25; by step: a distribution at each of steps 1 to 10 over (count, done?) pairs |
| HABIT (E) | not found | 1.0 for the one candidate, source `:enactment-fold`; the habit store is marked retired |
| TEMP0 (β₀) | not found | prior 1.25, "from the run before" |
| POLICIES | 4 cascades in 3 classes, plus stopping; 350 items rated | 1 candidate, so nothing was compared |
| OBS | previous click's outcome `:changed`; at closing, class `:unrelated` | observed "pattern done" tokens (4, in `:cascade-feedback`); 20 labels written |
| BELIEF and F | one belief over two states; no belief before and after an observation; no F | F computed 0.135 from the reading's fit, then `:f nil`, `:f-status :not-applicable`, reason `:certified-zero-history` |
| G | per class: e.g. 2.437 = risk 1.885 + ambiguity 0.557 − novelty 0.005; the chosen class 0.895; stopping 11.251 = risk 1.251 + 10 nats | g 1.931; class risk 0.263, ambiguity 0.0; the decomposition's status is `:missing`; parameter novelty `:absent` |
| POST (posterior, β) | no posterior: the rule is least G (`:strict-G-minimum-over-prediction-classes`), margin to stopping 10.355 nats | a posterior over 1 policy; β 1.25 before and after, 16 iterations |
| ACT | chose `T-arxana-direct-reads` | the chosen policy: target, policy id, precedence |
| HAND (to the level below) | the chosen target and cascade, as a pick | not applicable: nothing below |
| LEARN | `:deferred, :run-in-flight` | wants refused on a census mismatch; patterns used empty; habit reinforcement `:none`; model reduction `:absent`; valence unchanged |

## 2. Each validity clause of a step record

"Would pass": the record holds the values the clause reads and they satisfy it. "Would
fail": the record holds values that violate it. "Does not record": the record does not hold
what the clause reads, in any form I found. The clauses are those of `StepRecord.Valid`
(`ModelValid`, `PreferenceValid`, `BeliefValid`, `GValid`, `PosteriorValid`, `ActionValid`,
`HandedDownValid`).

| clause | task | policy |
|---|---|---|
| **Model**: each row of A and B, and D, is a distribution; W ≥ 0 | does not record (no A, B, W; a state belief only) | does not record: B is a name; A as consumed is missing; W not found. D would pass (all mass on one state) |
| **Preference**: at each step a positive distribution | does not record a distribution over outcomes (focus and a price) | the class preference would pass (12/25 + 6/25 + 4/25 + 3/25 = 1, all positive). The per-step distributions were not opened: recorded, not checked |
| **Habit** nonnegative | does not record | would pass (1.0) |
| **Starting temperature** positive | does not record | would pass (1.25) |
| **Policies**: the action each takes at each step | does not record in that form (cascades and picks, not actions by step) | does not record in that form (one policy id) |
| **Belief**: prior before the observation, Bayes, exact support | does not record (no belief before and after) | does not record |
| **F** = F before − ln evidence; present exactly where there is a belief | does not record | does not record: the clause asks that F is present exactly where a belief is, and no belief after the observation is recorded. That a value was computed (0.135) and then recorded as absent is a fact about the producer which no clause sees; what the clauses do catch is in the posterior row |
| **G terms**: each is the rollout from the recorded belief through A, B, C, W | does not record what the rollout needs (no A, B) | does not record (decomposition missing) |
| **G sum**: G = risk + ambiguity − novelty (asked where a policy has a belief; both markings here take the one recorded belief over two states as the belief of each class and of stopping) | would pass for the classes (1.885 + 0.557 − 0.005 = 2.437). **Would fail for stopping**: 11.251 includes 10 nats that are none of the three terms | does not record the terms that sum to 1.931 |
| **Posterior**: a log posterior exactly for live policies; odds over all live pairs as ln E − F − G/β | does not record a posterior; the recorded rule, least G, is not the rule the clause checks | **would fail**: F is recorded as absent, so the policy is not live, has no log posterior, and its posterior must be 0; the record gives it all the mass. This holds with or without a recorded belief. Logarithms are not recorded |
| **Precision equation** β = β₀ + (π − π₀)·G | does not record | would pass as arithmetic: with one policy the posterior equals the prior, and β = β₀ = 1.25 |
| **State estimate** is the posterior-weighted belief | does not record | does not record |
| **Action** has the most posterior mass; none at the last step | does not record a posterior to check against | would pass trivially (one policy) |
| **Handed down**: the likelihood applied to the predicted next state | does not record in that form: a pick is handed down, not a predicted outcome | not applicable |

Counts, over the 14 clauses and two choices (28 cells, one not applicable; the task's G-sum
cell is counted once as a pass and once as a fail, since it passes for the classes and fails
for stopping, which makes 28 entries): would pass 7, would fail 2, does not record 19, of
which one is "recorded, not checked". Corrected after claude-11's reading (whistle r35): the
policy's F was first marked "would fail" and is "does not record".

## 3. What this says

- The record of November holds outcomes of the computation (a G, a choice, a temperature)
  and not the tables they were computed from. A certifier that follows `StepRecord` could
  check almost nothing in it.
- The two failures are of two sorts. The policy's F is recorded as absent and the posterior
  was formed without it; `StepRecord` refuses a posterior on a policy with no F. Stopping's
  G contains a fixed number that is not one of G's terms.
- The task choice had no posterior in November. claude-11's account (whistles r1, r2) is
  that the code now has one; no record of it has been read.

## Not done

- One record. The 2026-12-04 record, which stopped in selection, and any later one were not
  read.
- The per-step preference distributions and the 350-row rating were not opened.
- Section 2b of the page still shows the October squares; this note is the move onto the
  twelve, and the page is not redrawn.
- Nothing here is checked by machine. It is a reading of one record against the clauses.
