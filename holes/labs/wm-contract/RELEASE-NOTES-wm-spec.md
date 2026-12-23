# War Machine specification: release notes

Written by claude-67, 2026-12-23, at Joe's request. These notes explain each
change to the Lean specification by what the theory says, not by proof. Where
a change does have a proved relation to the earlier form, the theorem is
named. Where a claim about the theory has no pinned source, the entry says
"source not pinned" so the gap is visible.

Baseline: the specification as published in `wm-lean-supplement.html`
(generated 2026-12-16 from mathlib4 `96d6e91d78`, 2026-12-13).
Current: mathlib4 branch `darktower`, `0a66f0f145` (2026-12-23), not yet locked.

Sources: `refs/dacosta2020.txt`, `refs/smith2022.txt` (this directory);
SPM `spm_MDP_VB_X.m`; decisions in `LOCK-A0-A3.md` and
`../../excursions/E-wm-causal-harness-and-adoption.md` ("the plan").

Each entry gives: what the earlier form was; what the theory says; what
changed; whether the old form is recovered as a case of the new one.

## 1. What a click decides: from a checkbox to a belief about a claim

- **Earlier:** a click selected a "want" and a checkbox recorded it as met.
- **Theory:** the agent holds a belief over hidden states and updates it from
  observations through a likelihood. A yes/no record is a belief with all its
  mass on one state. Source not pinned (standard; Da Costa 2020 section 2).
- **Change:** the hidden state is whether a residual's claim holds. A click
  runs one instrument, receives a reading and a cost bucket, and updates the
  belief by the instrument's reliability
  (`LifecycleTurn.lean`, `LifecycleTurnModel.lean`,
  `LifecycleTurnPerception.lean`).
- **Old form recovered:** yes, proved. At reliability 1 the belief rule gives
  the checkbox decision (`LifecycleCheckboxSpecialCase.lean`). Below
  reliability 1 the two differ, and a contrast theorem states how.

## 2. Two actions with different consequences: attempt, or return to the operator

- **Earlier:** a click could only attempt; a refusal was outside the model.
- **Theory:** actions are scored by expected free energy, which has a
  preference part (risk) and an information part (ambiguity, information
  gain). Source not pinned (Da Costa 2020, expected free energy section).
- **Change:** `attempt` leads to a probed state and yields a reading;
  `returnToOperator` leads to a not-probed state and yields none. Their
  expected free energies are given in closed form, and the attempt's
  information gain is positive exactly when the prior belief is strictly
  between 0 and 1 (`LifecycleTurnEFE.lean`).
- **Old form recovered:** not applicable; the earlier form had no second action.

## 3. The trial's tables come from counts, with full support

- **Earlier:** the slice model used exact probabilities, including zeros.
- **Theory:** the likelihood, preference, first-state and habit tables are
  Dirichlet counts, and a valid run record needs strictly positive entries.
  Da Costa 2020 eq. (21), `refs/dacosta2020.txt:939-952`.
- **Change:** the click trial is built from positive count tables
  (`LifecycleCountSlice*.lean`), so the generic record validity holds for it.
- **Old form recovered:** partly. The exact-zero form is kept for the
  reliability-1 special case in entry 1; it is not a limit theorem of the
  count form. The exact-zero variant is deferred.

## 4. Learning is on from the first click

- **Earlier (my proposal, withdrawn):** first clicks with every learning rate 0.
- **Theory:** after each trial the counts gain what was observed, weighted by
  the belief about the state: "a = a + sum over tau of o_tau (x) s_tau ...
  formally identical to associative or Hebbian plasticity"
  (`refs/dacosta2020.txt:939-952`); "the agent becomes increasingly confident
  about its likelihood matrix" (`:959-962`).
- **Change:** learning rates 1 for A, C, E; forgetting 9/10 for A and E, 1 for
  C and D (Joe, 2026-12-23; values in `LOCK-A0-A3.md`). The click instance is
  stated for any positive tables, not only the seed
  (`LifecycleCountSliceClick.GeneralStartInstance`).
- **Old form recovered:** yes, as the case of rate 0, which the generic
  validity theorem also covers (`Concentrations.runRecord_valid` holds for
  any rate >= 0).

## 5. Nothing is received at step 0

- **Earlier:** step 0 of a click received a placeholder observation
  ("no reading, initial cost").
- **Theory:** counts are credited for every observed cell. With learning on,
  the placeholder cell gains b on one column and 1-b on the other, so each
  click would re-learn its own prior as if it were evidence. Source: follows
  from eq. (21) above; the generic treatment of an unreceived step is
  `AIF/Received.lean` (`step_nothing`).
- **Change:** step 0 receives nothing: likelihood factor 1, no count
  (`AIF/SoftTrialRecordNothing.lean`, `LifecycleCountSliceStart.lean`). A
  record that puts the placeholder back is refused
  (`pseudo_observation_at_start_refused`).
- **Old form recovered:** no. The earlier form is wrong once learning is on.

## 6. An upper level chooses what to work on

- **Earlier:** an outer selection outside the model chose the target.
- **Theory:** a deep model has a slower level whose outcomes set the lower
  level's first-state belief, and the lower run returns one observation to it.
  Source not pinned (hierarchical models; generic Lean is `AIF/Levels.lean`,
  `AIF/DeepLink.lean`).
- **Change:** the upper level's actions are the residuals of admitted missions
  that still need work; its preference is "benefits delivered by missions",
  stated as a delivered yes/no; it hands the predicted truth of the chosen
  claim to the click (`LifecycleUpper.lean`, `LifecycleClickLevel.lean`).
- **Old form recovered:** no. Declared limit: the preference does not weight
  benefits (`../../excursions/E-wm-further-paths.md`).

## 7. The operator's answer is a second kind of observation

- **Earlier (my choice, rejected by Joe 2026-12-23):** the operator as the
  instrument of a return click, which made the click wait for the answer.
- **Theory:** a model may have several outcome modalities, each with its own
  likelihood: "A becomes a multi-dimensional tensor"
  (`refs/dacosta2020.txt:1273-1282`); "one A matrix per outcome modality"
  (`refs/smith2022.txt:206`). An upper-level kind may be observed directly
  rather than through the lower level (`spm_MDP_VB_X.m:550`; generic Lean
  `AIF/OutsideKind.lean`). That a second kind corrects the first is my
  inference, not a quotation.
- **Change:** the answer is an outside kind of the upper level, written out
  in Lean before the lock (Joe's option B, 2026-12-23; mathlib4 `934c682279`,
  not pushed). A return click ends at once. An answer may arrive at any later
  step, must be for an outstanding request, and moves the published upper
  belief for that residual; it does not by itself resolve the residual
  (`LifecycleUpperOperator.lean`, `LifecycleAnswerRuleRec.lean`,
  `AnswerRuleOkRec`, `PublishedOkRec`). One prepared two-run record satisfies
  the record contracts jointly (`lifecycle_joint`,
  `LifecycleJointFixtureStack.lean`); no live record does yet (0 of 1).
- **Declared limits:** "reading holds does not lower the belief" is claimed
  only where the table in use separates holds-states from fails-states; that
  is true at the declared 9/1/1/9 seed and learning can remove it. The answer
  kind is normalised over all candidates at once, so once the rows' totals
  differ, an answer about one candidate also shifts the others; normalising
  per candidate is a possible later change, with Joe.
- **Found by the independent read (openai-22) and repaired:** the typed lower
  click could not be satisfied at the declared leak, because the old adapter
  rebuilt its prior from one number while the upper level hands down a leaky
  table. The record route now uses adapters that read the handed table
  (`ModelAdapterConsistentD`, `ModelRecordRepresentsTrialWithinD`). The lower
  belief is the published share pulled toward 1/2 by at most 2/259. Two
  checks were not attached to the record (action boxes, tolerance cap) and
  now are.
- **Old form recovered:** no.

## 8. Transition learning (B) is checked by the record, with credit to the enacted action

- **Earlier:** every run already learns transition counts, at both levels: the
  click (`LifecycleClickLevel.lean:71`, `ClickRun.after`) and the one-kind
  upper level (`AIF/Forgetting.lean:351`). A contract for the arithmetic exists
  from the task-model work (`AIF/TaskModelContract.lean:170`,
  `LearnedTransitions.Valid`), but no run record uses it, so nothing checks the
  B a run reports. The outside-kind upper level does not learn B at all.
  (Discovery BL-d, 2026-12-23, `~/storage/c72/BLd-report.md`.)
- **Theory:** B is learned by counting observed transitions under the enacted
  action. Da Costa 2020 eq. (32), as cited in decision MD-B-LEARNED
  (Joe, 2026-12-15, `wm-r-checklist.edn`); line reference not pinned by me.
- **Change:** ruled into the lock by Joe 2026-12-23. Two parts.
  (a) Credit goes only to the action that was enacted (Joe 2026-12-23, keeping
  the wording of MD-B-LEARNED). The generic learner follows eq. (32) literally
  and weights every policy by its posterior at the stop; our posterior is not
  conditioned on the action taken, so an unenacted action received credit. The
  new statistic is eq. (32) with all posterior weight on the enacted policy
  (`LifecycleClickTransitions.lean`, `oneStepPairMass`, mathlib4 `72036ca223`).
  Only B changes; A, C, D and E learn as before.
  (b) A record beside the run record states B before and after, tied to that
  statistic, the enacted action and the run's rates, and at the upper level
  that the next trial starts from the B this one ended with
  (`LifecycleUpperTransitions.lean`, `6fef9ff7d2`); a rational checker
  recomputes the statistic itself (`LifecycleTransitionCheck.lean`,
  `7aaa728473`). No live run exports the needed fields yet.
- **Consequence to note:** because the click learns B from seeds that put a
  small count on every successor, it can move weight onto "attempt makes a
  failing claim hold". The click is therefore already learning something about
  its own effect, which `E-wm-further-paths.md` had listed for later.
- **Old form recovered:** not as rate 0: the learner has one learning rate for
  all tables, and forgetting alone changes the B counts.

## 9. Records are tied to each other within a tolerance; the action is certified exactly

- **Earlier:** the statements added for the upper level, the operator's answer
  and B-learning tied a click's recorded values to the ideal real-valued run by
  equality. After the first step of an upper trial the ideal value handed to
  the click is a softmax-weighted sum, in general irrational, and the record is
  rational, so no real run could meet the tie (found 2026-12-23,
  `~/storage/c72/O5-report.md`, `Td-report.md`).
- **Theory:** no literature point. This is the generic layer's own convention:
  a record is valid at a tolerance, a stack of records agrees at its seams
  within that tolerance, and the ideal run is the case of tolerance 0
  (`AIF/RunRecord.lean`, `Valid`, `StackRecord.Valid`).
- **Change:** the outside-kind record gets the same form
  (`AIF/OutsideKindRecordTol.lean`, mathlib4 `eb66a17fee`:
  `Record.ValidWithin`, `ValidStackWithin`). Three things stay exact: values
  the record holds as rationals, the B update over them, and the choice of
  action. The action is certified by rational boxes in which the chosen action
  dominates (`ActionBoxes.Certified`, `certified_selects`), never by "largest
  within tolerance". The tolerance is capped (`deltaMax` = 2^-20,
  `over_cap_refused`), so a record cannot pass by declaring a large one.
- **Declared limit:** a valid stack is consistent with itself step by step. It
  is not claimed to be within any bound of the ideal real-valued run; that
  enclosure is owed.
- **Old form recovered:** yes, proved, as tolerance 0
  (`valid_iff_validWithin_zero` and its stack counterpart).
- **Build finding:** the engine's fixtures currently carry a tolerance near
  0.17 (seat run at futon2 `e75046749`, not verified by me), far above the cap.
  Tightening it is engine work before any click. The seat's breakdown
  (`~/storage/c72/Dbd-report.md`, not verified by me): most of the 0.17 is a
  loose stated bound on logarithms (actual log errors near 3e-8), but with the
  actual log errors substituted only 4 of 13 fixture records fit the cap; the
  other nine fail on a real error in the stored precision equation, up to
  about 0.035.
- **Earlier agreement claims, restated:** the Lean/Clojure agreement results
  on prepared records (A0-6a to A0-16, packet 5 slices 1-3, W4/W4b,
  `run_record_test`) were made at tolerance 3 x 0.17, about 0.5. They show
  that the two checkers agree on those prepared records at that tolerance.
  They do not show agreement at the cap, closeness to the ideal run, or
  acceptance of any live record. The exact count checks at tolerance 0 and the
  action certificates were not made at that tolerance and stand as they were.

## On proving each version adapts the last

Joe's stricter proposal is that a later specification should come with a
proved adaptation from the earlier one. Entries 1 and 4 already have that
shape: the old form is a named special case of the new. Entries 5 and 7
do not and could not, because the earlier form was wrong or was rejected.
A fuller treatment would state, for each release, which of the two it is.
