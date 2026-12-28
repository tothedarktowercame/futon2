# War Machine specification: release notes

Written by claude-67, 2026-12-23, at Joe's request. These notes explain each
change to the Lean specification by what the theory says, not by proof. Where
a change does have a proved relation to the earlier form, the theorem is
named. Where a claim about the theory has no pinned source, the entry says
"source not pinned" so the gap is visible.

Baseline: the specification as published in `wm-lean-supplement.html`
(generated 2026-12-16 from mathlib4 `96d6e91d78`, 2026-12-13).
Current: mathlib4 branch `darktower`, `cc7fe39220` (2026-12-27), not locked;
entries 10 to 15 were added 2026-12-27 and cover the commits after `934c682279`
(the pin stamped on the page built 2026-12-23).

Vocabulary since 2026-12-27 (Joe; `../../excursions/E-wm-lifecycle-breadcrumbs.md`,
sections of that date): "want" is retired; "preference" means C only; the
object a click works on is a **hole** (untyped, typed, filled), and the word
"residual" in entries 1 to 9 below should be read as "hole"; fuel bounds
recursion and build-out, not tokens. Entries 1 to 9 are left as written.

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

## 10. No token balance in the lifecycle

- **Earlier:** the lifecycle state carried a token balance; a click debited
  its cost and could end as "fuel exhausted".
- **Theory:** nothing in the sources read gives the agent an allowance of
  this kind. Joe, 2026-12-27: fuel "was related to recursion, not related to
  tokens"; measuring and shrinking token use is wanted, a cap fixed before a
  run is not.
- **Change:** the balance field, its debit rule and the exhausted outcome are
  removed (`8e1feb1b27`, 38 deletions, listed in
  `~/storage/openai-26/F1-token-balance/REPORT.md`). A click's measured step
  cost stays, and an observing click must have positive cost.
- **Old form recovered?** No; it is withdrawn.

## 11. A hole has three states, and a completion claim enters only by typing

- **Earlier:** a click attempted a "residual" that already carried its claim.
- **Theory:** not from the active-inference sources; this is the War
  Machine's reading of a mission as a construction that is typed
  progressively (Joe, 2026-12-27: breadcrumbs are "a progressive typing of
  the construction, from a vaguely stated informal hole up to a clear
  statement of what is to be built").
- **Change:** `LifecycleHoleTypes.lean`, `LifecycleHole.lean`: a hole is
  untyped, typed with a statement, or filled with that statement. The
  lifecycle state carries holes (`1d0fe8546f`); a fill attempt is a valid
  click only on a typed hole (`untyped_hole_attempt_not_boundaryValid`); a
  successful fill marks that hole filled and changes no other. The claim a
  fill is judged against is the statement the hole was typed with
  (`fillClaimComesFromTyping`). Names: residual -> hole across the lifecycle
  files (`0705ca7bff`).
- **Old form recovered?** Yes, for clicks on typed holes: `existingFillFits`
  (a valid click under the earlier rules, with distinct hole ids, is a valid
  fill click here).

## 12. Typing a hole is a click on the same trial, with its own belief

- **Earlier:** no typing step.
- **Theory:** the typing judgement is a binary claim ("the proposed statement
  is adequate") observed through an instrument with a reliability, updated by
  Bayes' rule, as in entry 1 (`refs/smith2022.txt:101-106`). Two beliefs
  about one hole are two hidden-state factors (`refs/smith2022.txt:106`);
  this pair is the War Machine's.
- **Change:** `b59da15cca`: a lifecycle action `typeHole`, which in the trial
  model is the existing `attempt` (the trial's sizes and numbers are
  unchanged); a typing belief held separately from the fill belief
  (`typing_outcome_claimBelief_unchanged`,
  `fill_outcome_typingBelief_unchanged`); outcomes untyped -> typed, or
  typing observed and not resolved; typing a hole that is not untyped is
  refused (`unavailable_hole_typing_not_boundaryValid`).
- **Old form recovered?** The fill click is unchanged except that it must
  name a fill attempt.
- **Open:** the proposed statement is handed in. It is to come from the
  construction level (entries 13 and 14).

## 13. Three levels as a deep temporal model, with the policy prior handed down

- **Earlier:** `ActiveInferenceProfile.lean`: the upper level's selected
  *action* picked the lower process (`SelectThenAct`), and a witness function
  turned the lower run into one certain upper observation.
- **Theory:** "a state at the higher level corresponds to a trial of
  observation epochs at the lower level … one computes the variational free
  energy at the higher levels by treating the lower levels as outcomes"
  (`refs/dacosta2020.txt:1296-1301`); descending messages are empirical
  priors, including over policies (`refs/hesp2021.txt:258-262`;
  `spm_MDP_VB_X.m:638`, `E = linkE·O`). Literature check:
  `~/storage/codex-29/D-LIT/REPORT.md` (C1, C2 variant; Joe 2026-12-27:
  restate as the deep temporal models do).
- **Change:** `ActiveInferenceProfileDeep.lean` (`d93980451d`, `0651ba4ba4`,
  `44ed770a8e`): the construction level's outcome is a hand-over (a situation
  and a cascade). It goes down twice: as the action level's starting state
  (`situationLink`) and as its policy prior (`cascadeHabitLink`), whose
  support is exactly the policies some positively predicted hand-over
  generates (`cascadeHabitLink_positiveSupport`,
  `cascadeHabitLink_unsupported_zero`). Every pattern in a selected step
  belongs to a positively predicted cascade (`selectedOccurrenceSupported`).
  `ActiveInferenceProfileDeepRun.lean` (`2171116b7b`, `84d80dbab0`): a run of
  the three levels in which an action trial follows every construction step
  and its estimate is passed up before the next (the plan stays open; Joe
  2026-12-27), with learned counts carried and the number of action runs
  counted from the record.
- **Old form recovered?** In the certain case:
  `certain_recovers_unitEnactment` (a point prediction gives the earlier
  coupling `IsUnitEnactmentOf`); `toDeepRunOfHabitEq` (when the handed-down
  prior is the lower level's own habit the run is an ordinary `DeepRun`).
  There is no equivalence with `SelectThenAct` in general.
- **Ours, not from the sources:** exact zero support outside the generated
  policies; the cascade as the thing handed over.

## 14. Construction ends by hand-over or by reaching its bound

- **Earlier:** `CascadeBuild.lean` admits only move sequences that hand over;
  a sequence that does not has zero weight.
- **Theory:** structure learning stops when the model stops growing
  (`refs/friston2023ssl.txt:99-101`), commits at an odds threshold
  (`refs/friston2025reasoning.txt:600-606`), and may fix an upper bound on
  structure in advance (`refs/smith2020structure.txt:664-668`). Literature
  check for construction as a trial: `~/storage/codex-29/D-C11/REPORT.md`
  (variant; affirmed by Joe 2026-12-27).
- **Change:** `CascadeBuildTermination.lean` (`cc7fe39220`): a typed outcome,
  handed over or bound reached, exact and disjoint; at the bound the partial
  work is kept (`resultOf_boundReached_built`).
  `buildHabit_weight_of_boundReached` records that the current habit cannot
  produce the second outcome.
- **Old form recovered?** Nothing existing is changed.
- **Ours:** treating the bound as its own outcome.
- **Added the same day:** `CascadeBuildEvidence.lean` (`f017eed623`): adding
  a pattern is a comparison of the cascade without and with it; the belief
  that the pattern fits after a judge's verdict is prior odds plus the
  verdict's evidence (`fitPosterior_eq_logistic`), with a structural prior
  from expected free energy (`structuralPosteriorLogOdds_eq`, form of
  `refs/friston2023ssl.txt:444-448`); it is the lifecycle's typing update
  (`CascadeBuildEvidenceLifecycle.lean`, `fitPosterior_eq_bayesClaim`).
  `CascadeBuildLicence.lean` (`efe9804645`): hand-over is licensed when the
  evidence for what is built passes a threshold owned by the operator, or no
  fresh addition improves (an untried addition is compared on its prior and
  the expected-free-energy difference); the licensed habit gives weight to a
  tidy sequence that reaches the bound and none to an unlicensed hand-over
  (`licensedHabit_weight_of_tidy_boundReached`,
  `licensedHabit_weight_of_handsOver_unlicensed`), and agrees with the
  earlier habit when the licence always holds
  (`licensedHabit_eq_buildHabit_of_handsOver`).
- **Assumed:** verdicts on different patterns are independent given whether
  each fits (the sum in `builtLogOdds`).
- **Ours:** the operator-owned threshold; a judge's verdict where the sources
  compute evidence; patterns and joinings as the structural vocabulary.
- **Open:** evidence for a joining (the model has none); the two expected
  free energies in the comparison are inputs; the lower level run after every
  construction step.

## 15. Rounding at the seam between trials

- **Earlier:** counts carried from one trial to the next were exactly equal.
- **Change:** `3cff7a8571`, `b4d475130f`, `6666f9b43e` (`QCarriesRounded`):
  the carried counts may be rounded at the seam, each entry by less than a
  stated power of two; within a trial the record stays exact. The exact carry
  is the case of no rounding.
- **Not re-read for this entry;** written from the packet summaries of
  2026-12-23 to 2026-12-26. Source not pinned (an implementation bound, not a
  claim about the theory).

## 16. Handing a question back to the operator is an action inside the model

- **Earlier:** a return to the operator was a boundary outside the trial: the
  lifecycle recorded a request, and no action in the model produced it.
- **Theory:** the sources end a deep-temporal run on an uncertainty test
  (`refs/friston2018deep.pdf.txt:318-324`) and allow several kinds of outcome
  at one level (`refs/dacosta2020.txt:1273-1282`, `refs/smith2022.txt:206`).
  None of them has an action that ends the run by asking someone.
- **Change (2026-12-27, Joe's decision that hand-back is an action in the
  model):** `ReturnStopping.lean` and `ActiveInferenceProfileDeepReturn.lean`
  (`26a8eed03f`, `4b2e074aae`, `49f697e6de`). The return is one fitted
  occurrence whose square asks the operator; its singleton is an ordinary
  unit, so it has a transition, a predicted observation, a cost and a
  preference like any other (`ReturnOccurrenceSemantics`). An action run ends
  when its test holds or when the return is enacted, and no turn follows a
  return (`ReturnStopped.no_turn_after_return`). The three endings (returned,
  settled, planned length reached) are exclusive and cover every run
  (`deepActionEnding_exhaustive`, `deepActionEnding_pairwise_disjoint`). The
  operator's answer is a second, optional kind of outcome at the plan level:
  with no answer it adds no likelihood factor
  (`operatorAnswerLikelihood_none`), with one it multiplies in its own factor
  (`operatorAnswerLikelihood_some`), and it adds no action steps
  (`operatorAnswerReceipt_totalSteps`). Learning carries through a returned
  run exactly as through a test-stopped one
  (`Concentrations.learnFromReturnStopped_ofStopped`), and the action-step
  bound `(T2 + 1) * T1` is unchanged (`actionStepCount_le_horizons`). The
  lifecycle's request record is built from a returned run
  (`ActiveInferenceProfileDeepReturnLifecycle.lean`, `deepReturnRequest_valid`).
- **Old form recovered?** A run in which no action is a return is the earlier
  test-stopped run (`ReturnStopped.ofStopped`, `toStoppedFalse`).
- **Ours:** the return action, ending the run on it (Joe 2026-12-23), and
  the operator as the second observer. Two encodings were set aside: the
  empty unit (it already means "do nothing this step") and an extra element
  in the action type (it would change the policy type under the proved
  support theorems).
- **Instance (2026-12-28):** `ReturnOccurrenceSemantics` has a concrete
  instance, `ActiveInferenceProfileDeepReturnInstance.returnSemantics`
  (mathlib4 `34a9539148`): situations over `Bool`, two units, three
  observations, leak 1. At the empty situation the cost-bearing observation
  has probability 11/25 after the return, 9/25 after the attempt and 9/25
  after doing nothing. Its action run has length 1 and its preference is
  uniform, so it shows the obligations can be met together; it does not show
  a run ending early, or a preference that favours or disfavours the return.
- **Early return (2026-12-28):** `ReturnEarlyExample.earlyReturnRun`
  (mathlib4 `bda9ab6948`) is a run of planned length 2 that stops at step 1
  because its first turn enacted the return; its ending is classified
  `returned`. Every turn the trial can yield at step 0 takes the return
  (`softYields_zero_action`), by the support lemmas in `AIF/HabitSupport`
  (`cbfbd9f345`). This is a standalone trial, not the War Machine profile:
  its habit supports one return-first policy, and its likelihood and
  transition are uniform. It shows that the stopping record can be met by a
  return, and nothing about when the War Machine would choose one.
- **Open:** a return chosen inside the profile. The profile's habit always
  supports the all-empty policy (`AIF/Construction.lean:450-460`), so there
  the return has to win on preference; that needs G evaluated for the
  generated policies and is not started. When the operator's answer arrives
  is stated, not scheduled.
- **Read for this entry:** the module text of the two files and the
  declaration list; the proofs were reviewed at the packets (P-DEEP-6 to
  P-DEEP-8), not re-read.

## 17. The action level passes up its last state, not its first

- **Decided:** Joe, 2026-12-28: the action level passes up its estimate of
  the last state of its run, and the plan level infers its new situation from
  that estimate (it is not carried over as a value from the enacted action).
- **Why:** in the profile the action run starts at a point mass on the
  handed-over situation, and that situation does not depend on the plan
  state. The first-state estimate is therefore always that situation
  (`TrialRun.lower_stateEstimate_zero_of_descend_zero`,
  `AIF/StateEstimateSupport.lean`, mathlib4 `566a2bb49a`), and the plan level
  learns nothing from an action run.
- **Literature:** Friston et al. 2018 have the upper level set the lower
  level's initial state and the lower level supply evidence "for the current
  state at the level above" (`refs/friston2018deep.pdf.txt:411`; also `:178`,
  `:847`). There the first-state posterior is informative because the lower
  initial state depends on the upper state. Passing up the last state is the
  War Machine's variation.
- **In Lean so far:** `Level.ofTrialLast` (`AIF/LastStateLevel.lean`,
  mathlib4 `2f075a647d`): the action trial as a level whose upward estimate
  is the last state; every other field agrees with `Level.ofTrial`, and the
  generic `DeepRunOver` record accepts it unchanged. `Level.ofStoppingTrialLast`
  (`AIF/StoppedLastStateLevel.lean`, `40a64afc36`) is the same for a run that
  stops early: it passes up the estimate, at the stopping step, of the state
  at that step; it equals the full-run last estimate when the run reached its
  planned length.
- **Start/finish plan state (Joe, 2026-12-28):** the plan state holds the
  start situation handed down, the finish the plan level expects, and the
  partial cascade. What the action run passes up is evidence about the
  finish, read with a positive leak; the finish becomes the next start. The
  early-stop test reads the same last-state estimate that is passed up. All
  of this is the War Machine's own. In Lean (mathlib4, one new file each):
  state and transition `681a07e7ea`; outcome and likelihood `72d046a4b7`;
  model `005e55ba51`; join `cd93a84e25`; last-state stop test `e85fb553c5`;
  habit handed down from each outcome's start `57006f5b5a`, with an example
  where two starts give different habits `1b4a13435a`; run record and step
  bounds `f6cc93695c`; the record specialised to the model, with predicted
  snapshot and habit support `b337446163`.
- **A run exists (E1):** `80c2556f32` (`WarMachine/SituatedBuildRunExists.lean`)
  builds one for a small fixture, with no run or settled temperature
  assumed; pieces `eddb09ab23`, `24e86151fa`, `3390908a65`, `834602c1ed`.
  Both levels stop at step 0 and both stop tests always hold, so it shows
  the record can be inhabited and nothing more.
- **A run that reads the evidence (E1b):** `813d9668bf`
  (`WarMachine/SituatedBuildRunOneStep.lean`) builds a run with one plan turn
  and two action runs, nothing assumed; its step-1 prediction is the model's
  prediction from the first passed-up vector (`run_predicted_one`).
  `dae4cd4d43` (`WarMachine/SituatedEvidenceSensitivity.lean`) proves that
  for a passed-up vector naming one finish, the start handed down at step 1
  puts 10/13 on that finish and 1/13 on each other, for every plan turn
  (`stepOne_start_mass_of_point_message`). Pieces `bf4a07b841`, `bcc8a9ce60`,
  `2d6a6b706b`, `7dc9e0446e`, `2bcf905f11`.
- **An action run that reaches its planned length (E2, part):** `4286e551b6`
  (`WarMachine/SituatedActionLengthOne.lean`) and `b23cee7a12`
  (`WarMachine/SituatedBuildRunActionLengthOne.lean`): a situated run whose
  action run has a constantly false test and ends at its length of one step,
  so one action is enacted (`run_actionStepCount`) and the vector passed up
  is the estimate after it, which sums to 1 (`run_passedState_zero_sum`).
  Which action is enacted is not determined. The plan level there stops at
  step 0, so no later plan step reads that vector. The records name three
  endings for an action run (returned, test met, length reached).
- **An action run that returns (E2):** `6fbd4cc331`
  (`WarMachine/SituatedReturnBuildRunReturned.lean`): a situated run with one
  plan step and two action runs, both ending `returned`
  (`reachedRunZero_ending`, `reachedRunOne_ending`), two action steps in all
  (`run_actionStepCount`). The plan run goes on after the first return, which
  is the rule that a return ends only the action run, shown in an instance.
  The second action run is over the counts learned from the first
  (`c2f20bf0d9`, `WarMachine/SituatedReturnActionRunCounts.lean`: the run
  exists for any count table whose likelihood counts do not depend on the
  state, and learning at rate 0 keeps a table in that class).
  The return is the empty unit, as the design has it
  (`E-wm-lifecycle-breadcrumbs.md:1276`); it is always generated, so for every
  plan prediction it is handed weight exactly 2 against at most 1
  (`340fc61dbd`), and with equal step-0 scores every turn enacts it
  (`9d6dbedfdd`, with `WarMachine/SelectsOfEqualScores.lean`). An earlier
  attempt modelled the return as an ordinary unit; `82f5937c64` is the
  counterexample (a unit whose result the start already holds is not
  enabled), and those files stay as lemmas. Limits: the return wins by the
  handed habit only; the plan fixture supports a single move (`506698dbe1`);
  the learning rate is 0; the operator's answer between the two action runs
  is not modelled.
- **Open:** the plan run of E1b ends on its length of one turn, not on a
  stop test, and both its action runs stop at step 0, so the vectors passed
  up are estimates from before any action is enacted. The 10/13 and 1/13
  figures are for point vectors; no figure is proved for the vector the run
  itself passes up. The plan level's prediction of the finish is a supplied
  parameter; the uniform one in the fixtures is not the model. Plan step E2
  closes the Lean plan (Joe, 2026-12-28); what is intended and not stated in
  Lean is listed at the end of `E-wm-lifecycle-breadcrumbs.md`.
- **Read for the E2 additions:** the headers and every statement of the
  files named there, and the generic lemma file in full; not every proof
  line.
- **Read for this entry:** each file named above in full, except the
  shorter proofs of `StoppedLastStateLevel.lean`; the reports
  `~/storage/codex-29/D-UP/REPORT.md`, `D-SIT/REPORT.md` and
  `~/storage/codex-64/D-S56/REPORT.md`.

## On proving each version adapts the last

Joe's stricter proposal is that a later specification should come with a
proved adaptation from the earlier one. Entries 1 and 4 already have that
shape: the old form is a named special case of the new. Entries 5 and 7
do not and could not, because the earlier form was wrong or was rejected.
A fuller treatment would state, for each release, which of the two it is.
