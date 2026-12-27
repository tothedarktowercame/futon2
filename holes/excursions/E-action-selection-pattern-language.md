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

## 5. Prior note I had not read when drafting sections 1 to 4

`holes/labs/wm-contract/DESIGN-reading-actions-from-cascades-2026-12-16.md`
(codex-23, design-only, "canonical action dispatch stays red" until its
examples and four decisions are reviewed). It already states:
- a **cascade reader**: (situation, selected fitted cascade, observations,
  history) -> finite proposed enactable units with receipts; the reader
  proposes, the action trial selects;
- four sources of proposals: the empty unit; enabled singletons; a group of
  enabled units only with a witness that they can be enacted together; a
  search suggestion admitted by the same checker;
- worked examples E1 chain, E2 diamond, E3 SET/FLIP, E4 critic and repair;
- a proposed rule: apply one selected unit, then observe again.

Corrections to section 2 from it:
- AS-1 is wrong as written for groups. "Enabled" does not imply "can be done
  together": SET and FLIP are both enabled, share a write scope, and give
  different results in different orders (E3). A group is a candidate only
  with a witness. Singletons and the empty unit stand.
- AS-6's "take one unit, read again" is that note's proposed re-observation
  rule, still awaiting Joe's ruling there (its decision 4).
- AS-8's bound is its decision 2 (a proposal budget), also open.

## 6. First zip, by hand: the patterns of section 2 run over the diamond (E2)

Strategic cascade (from E2; its nodes are library patterns,
`meta/fill-meta-policy-slots`, `meta/injury-routes-to-self-heal`,
`meta/minimise-g-over-filled-meta-policies`, after an observe step):

    observe -> { fill , injury } -> minimise

This is design work on an existing worked example, not a run of the machine
and not a live mission.

| Build state (holes) | Pattern applied | What is read off |
|---|---|---|
| nothing filled | AS-1 | enabled: observe. Candidates: `[]`, `[observe]` |
| | AS-2 | runs to the horizon: observe, fill, injury, minimise; observe, injury, fill, minimise; observe, {fill, injury}, minimise (last only if fill and injury have a together-witness); and the empty run |
| | AS-3 | each step predicts a judge's verdict on that step's hole with the instrument's reliability, and a cost |
| | AS-4 | G per run. `REPORT-diamond-four-numbers-2026-10-05.md` has G for four arrangements of these patterns; I have not re-read its values |
| | AS-5 | minimise has zero weight now: its needs are not produced |
| | AS-6 | choose; enact `[observe]` only; take the verdict |
| observe filled | AS-1 | enabled: fill, injury. Candidates: `[]`, `[fill]`, `[injury]`, and `[fill injury]` only with a witness |
| observe's predicted result not seen | AS-7 | the discrepancy is itself the observation (E4); no silent retry; hand back |

What the zip shows:
- The reading recovers Alexander's order without stating it: the step that
  establishes context comes first because the others need what it yields.
- Quick and articulated actions are both present as candidates: a singleton
  is the quick one, a witnessed group or a longer run the articulated one.
  Which wins is decided by G in the circumstances (cost and ambiguity), not
  by a rule about action kinds.
- Made up or missing in this walk: the together-witness for `[fill injury]`;
  C; the instrument reliabilities; the horizon. Those are the inputs a real
  walk on a live mission has to supply.

## 7. Literature check of the layered choices (2026-12-27)

Joe: "we have to make sure that we haven't deviated too much from what the
literature says is allowed to do in any given layer so that's worth checking
before we finalize these choices."

Report: `~/storage/codex-29/D-LIT/REPORT.md` (codex-29; local sources under
`holes/labs/wm-contract/refs/` only). No choice conflicts with the held
sources. I opened the quoted passages for C1 (`dacosta2020.txt:1289-1301`),
C2 (`hesp2021.txt:258,262`), C6 (`smith2022.txt:290`) and C7
(`dacosta2020.txt:737-742`); they read as quoted.

| Choice | Verdict | Difference from the sources, and what brings it into line |
|---|---|---|
| C1 three nested trials | variant | sources: an upper *state* conditions the lower model and the lower run is the upper outcome. Ours: an upper *action* selects the lower model. Fix: state the selection as an upper control state with an explicit conditional lower model, and show the witness is a likelihood for the upper observation |
| C2 upper choice restricts lower policies | variant | conditional lower priors are standard; zero weight is a limiting case. Fix: declare a normalised conditional prior over lower policies whose support is the generated ones, not a filter applied afterwards |
| C3 order makes the policy | standard | |
| C4 group enacted together | variant | joint actions are standard (Maisto 2022); the witness is ours. Fix: each admitted group is one control value with its own transition; the witness must suffice for it |
| C5 one step, observe, replan | standard | |
| C6 sampled from the posterior | variant | standard, but the action's probability is the summed posterior of all policies that start with it; "infinite risk" should be zero support |
| C7 bounded search | variant | sources prune by an Occam window on G, not a count. Fix: record the rule and the searched set; say best among searched |
| C8 empty unit always offered | variant | wait/no-report actions appear in examples but are not required. Fix: give the hand-back its own transition, observation and preference, or treat it as a boundary outside the action space |
| C9 judge verdict and threshold | variant | Bayes with a reliability is standard; the operator's threshold is a stopping rule, not part of inference |
| C10 separate typing and fill beliefs | extension | factorised hidden states are standard; this pair is ours. State their joint model so one verdict is not counted twice |
| C11 construction as a trial | extension | nearest: Bayesian model reduction and structure learning (Friston 2018), which reduce a fitted full model; ours builds up by moves. Source wanted: active structure learning / model expansion |
| C12 learned C | variant | Smith 2022 allows concentration updates for C; the report did not use `sajid2021.txt`, which is about learned (reward-free) preferences and should be read for this row |
| C13 risk + ambiguity + novelty | standard | keep signs; state information gain and parameter novelty are different terms |

Not decided here: C1 and C11 are design questions for Joe (report, last
section).

## 8. Joe's decisions on the literature check (2026-12-27)

"let's restate the layering in the way the deep temporal models do for choice
one and as for choice 11, it sounds like we need to do some more research but
with the other ones I'm happy with your suggestions. So let's get those sorted
out before we come back to choice 11 and look at it in detail."

So:
- **C1, decided:** the three layers are restated as a deep temporal model: the
  upper level's state conditions the lower model's start, and what the lower
  run estimates is passed up as the upper outcome. The Lean already has this
  form for two levels (`AIF/DeepLink.lean`, `AIF/DeepTrial.lean` `DeepRun`,
  sources Da Costa 2020 A.4 and Friston et al. 2017 deep temporal models) and
  states `SelectThenAct` as its special case (one-to-one link, certain
  outcome). `ActiveInferenceProfile.lean` is built on `SelectThenAct` and no
  `WarMachine` module imports `DeepTrial`; that is the change to make.
- **C11, open:** research first (a source on building model structure up, not
  only reducing it), then discussed in detail.
- **Others, accepted as suggested.** Changes to section 2 that follow:
  - AS-5 (C2): the restriction to generated runs is a prior over the lower
    level's policies conditioned on the level above, with support exactly the
    generated runs; not a filter applied after scoring.
  - AS-6 (C6): the probability of a first step is the summed posterior of
    every run that starts with it (`Trial.actionMass`, `AIF/Turn.lean:478`);
    a run that cannot be taken has zero support, not "infinite risk". Note:
    Friston et al. 2017 take the action with most posterior mass
    (`Trial.Selects`, `Turn.lean:485`); Smith et al. 2022 sample. Both are in
    the sources; which the machine does in live use is still decision 3 of
    the 12-16 reader note.
  - AS-8 (C7): the bound is the sources' pruning rule: stop scoring a run
    once its G is far above the best so far (Occam window,
    `dacosta2020.txt:737-742`); record the window, the runs scored and the
    runs dropped; the result is the best among those scored.
  - AS-7 (C8): the hand-back needs its own stated consequences (what is
    observed after it, at what cost, how C values it) or is a boundary
    outside the action space. Not yet chosen.
  - C9: the operator's threshold is recorded as a stopping rule with its
    owner, separate from the belief update.
  - C10: the typing and fill beliefs need a stated joint model so one verdict
    is never counted in both.
  - C12: read `refs/sajid2021.txt` (Sajid and Tigas, learned reward-free
    preferences) before the row is settled.

### C11 leads (web search 2026-12-27; found, not read; none held in refs/)

- Smith, Schwartenbeck, Parr, Friston (2020), "An active inference approach
  to modeling structure learning: concept learning as an example case",
  Front. Comput. Neurosci. 14:41, doi 10.3389/fncom.2020.00041. From the
  search summary: structure learning as expansion (new hidden states engaged
  when observations do not fit, within a fixed upper bound of spare slots)
  paired with Bayesian model reduction.
- Friston et al. (2023), "Supervised structure learning", arXiv 2311.10300.
  From the search summary: model structure is selected as data are taken in,
  with priors on the selection of models based on expected free energy.
- "Active inference and artificial reasoning", arXiv 2512.21129, and the
  "active selection" of model structures it builds on (Friston et al. 2024,
  2025; titles not found yet).
- Champion et al., "Branching Time Active Inference", arXiv 2111.11107: the
  generative model is expanded during tree search (bears on C7 as well).

### C1 restatement: what the Lean has and the design choice made (2026-12-27, claude-67)

Discovery `~/storage/codex-29/D-DEEP/REPORT.md` (I checked `Level.stack`,
`Upper`, `DeepRun.yields_of_certain` and `HabitLink` against the source):
- Stacking to any finite depth exists (`AIF/Levels.lean`: `Level`, `Upper`,
  `Level.stack`, `Level.tower`); `DeepRun` itself is two levels.
- There is no full equivalence between `SelectThenAct` and `DeepRun`, only a
  special-case construction and a theorem for the certain case
  (`DeepRun.yields_of_certain`).
- A `Link` passes down only the lower level's starting belief; the lower
  habit E is unchanged. So "the cascade restricts the lower policies" cannot
  travel through the link alone.
- `HabitLink` (`AIF/DeepLink.lean:329`, after `spm_MDP_VB_X.m:638`,
  `E = linkE·O`) is the sources' way of handing a policy prior down; it
  exists in Lean but is not wired into `DeepRun`.

Choice (mine, for Joe's review with the statements): the construction level's
outcome names the handed-over cascade and its situation; that outcome goes
down twice, as the action level's starting state and, through a `HabitLink`,
as its policy prior. Statements-only packet P-DEEP-1 (codex-64), new file
`DarkTower/WarMachine/ActiveInferenceProfileDeep.lean`; the construction
level's own moves are left abstract (C11 open).

### Joe on the topology of the layers (2026-12-27, dictated; his words)

"is it certain what's handed over? I had always thought it would be certain,
however, I also had the idea that the handover might include a degree of
flexibility so that what's handed over might change later … In a more
thought-through model, what could happen is the plan does stay open and
another model would be that we can kind of bounce back and forth between
these layers. So we do some planning, we do some action, then we go back to
planning again and so forth … the topology of the active inference layers,
whether they go from one to the next or go in a loop or go back and forth
isn't entirely settled or known to me, or how they go back and forth, whether
the theory has anything to say about that."

What the sources and the Lean say (claude-67; passages read in
`refs/dacosta2020.txt:1289-1301` and the headers and fields of
`AIF/DeepLink.lean`, `AIF/DeepTrial.lean`):
- The deep temporal form is back-and-forth by construction. At every upper
  step, the first included, the upper level predicts its outcome, the lower
  level runs a whole trial started from that prediction, the lower level's
  estimate is passed up, and the upper level updates and takes its next turn
  (`DeepRun`: `predicted`, `run : ∀ t : Fin (T₂ + 1)`, `ascended`, `yields`).
  Da Costa: "At the end of each trial at the lower level, the slower hand
  ticks once, which corresponds to a time-step at the higher level, and the
  process unfolds again."
- What goes down is the upper level's predicted outcome, a distribution. A
  certain hand-over is the special case of a point prediction.
- Only adjacent levels exchange anything: priors down (starting state; policy
  prior; in Hesp 2021 also precision), estimates up. No level reads past its
  neighbour.
- Not found in what I have read: the lower level deciding for itself to
  return early, or a varying number of lower steps per upper step. Our
  `AIF/Stopping.lean` (a lower run ends on a condition) is where that would
  sit; it is ours, not from these sources.

Reading for the War Machine (mine): "plan stays open" and "bounce back and
forth" are the same model, the construction level having more than one step,
each followed by an action trial whose result comes back before the next
construction move. "Certain hand-over, then act" is that model with one
construction step. `cascade-construction/run-it-on-a-real-case` and
`CascadeBuild.Readers.ran` already make "the result of running what was
built" an observation of the construction level.

### Stopping and the lifecycle's exit criteria (2026-12-27)

Joe: "I like the open plan model … the stopping condition is related to the
type-theoretic filling of holes, right? So if you fill the hole, then clearly
you're done or … maybe this is where we go back to the narrative per mission
life cycle phase and to think about what actually the criteria are for
clearing those different kind of levels of each mission … maybe each level of
the mission can have a different topology for its playthrough, but it still
has a clear exit condition and that means for that we could just read
mission lifecycle.md".

Decided: the open-plan model (construction has several steps; an action run
follows each and its result comes back before the next construction move).

Exit criteria as written in `futon4/holes/mission-lifecycle.md`:

| Phase | Exit criterion (verbatim, line) | Who can tell |
|---|---|---|
| HEAD | "The operator recognises the `HEAD` as faithful to the mission's live shape, and the carried-forward tensions are named well enough that IDENTIFY can proceed" (:45) | the operator |
| IDENTIFY | "A human has read the proposal and agrees the gap is real and the scope is right." (:68) | a human |
| MAP | "Every MAP question has a concrete answer. The 'ready vs missing' table is complete." (:151) | checkable against the document |
| DERIVE | "Someone could implement the mission from the DERIVE section alone, without needing to ask clarifying questions." (:191) | an independent reader |
| ARGUE | "The design feels *inevitable* given the constraints … someone outside the project can understand what it does and why from the plain-language argument alone." (:229) | an independent reader |
| VERIFY | "The design has been checked against available structural constraints. Any risks that can't be verified statically have been spiked. DERIVE revisions (if any) are recorded." (:269) | checks and spikes |
| INSTANTIATE | "Every completion criterion has a concrete demonstration. A new person (human or agent) could reproduce the demo from the mission doc without help." (:304) | demonstrations; an independent reader |
| DOCUMENT | "Someone browsing the docbook can discover what this mission built without knowing the mission exists." (:331) | an independent reader |

The document also fixes how an exit verdict is recorded in the mission file:
`**<PHASE> exit: Met.**` / `Not met.` / `Not started.` (:373-384).

Live count, 2026-12-27: of 386 `M-*.md` files under `~/code/futon*/holes`, 8
carry at least one verdict line in that form. So recorded exit verdicts cannot
today be the machine's source for where a mission stands.

Reading (mine, not Joe's words):
- Two stopping conditions at two layers. An action run ends when its step has
  been judged (the hole is filled, or the verdict did not resolve it) or with
  the hand-back. A phase ends when its exit criterion is judged met.
- Each exit criterion is itself a claim an independent judge can give a
  verdict on, so it fits the click's existing observation model (a judge's
  verdict with a reliability); HEAD and IDENTIFY name a human as the judge,
  which is the existing return to the operator.
- In hole terms: MAP's exit is "the situation is established"; DERIVE's is
  "every hole has a statement someone could build from" (typed); VERIFY's is
  "the statements have been checked"; INSTANTIATE's is "every statement has a
  demonstration" (filled). IDENTIFY's exit does not mention completion
  criteria, which matches Joe's rule that none are set at IDENTIFY.
- "A different topology per phase": the number of construction steps and how
  long an action run lasts may differ by phase; the exit criterion is what is
  common.

### Joe: Alexander's three scales and growth in both directions (2026-12-27, dictated)

"another reference here could be Towns, Regions and construction, or whatever
the three levels are of a pattern language … there's nothing that says that
you have to fully finalize your region before you can build a house; actually
houses grow up organically around regions and regions grow up around houses."

Notes (claude-67; from memory of *A Pattern Language* (1977), not re-read):
its three parts are Towns, Buildings and Construction. The Towns part says its
patterns cannot be designed or built in one stroke and come about through
piecemeal growth in which each individual act helps to create the larger
patterns. To be checked against the text before use in the paper.

Fit with the open-plan model: in the deep form the upper level acts on a
prediction, not a finished plan, even at its first step, and revises its
belief from what the lower level passes up at every step. That is "regions
grow up around houses". Naming hazard: Alexander's "Construction" is the
smallest scale (how a building is made); our "construction" layer is the
middle one (building the cascade).

## 9. Choice 11 after the new sources (2026-12-27)

Choice 11: building the cascade is itself an active-inference trial (moves:
add a fitted pattern, add a joining, hand over; observations: a fit verdict,
the result of running what was built, a review; `AIF/CascadeBuild.lean`).

Report `~/storage/codex-29/D-C11/REPORT.md` (codex-29), on
`refs/friston2023ssl.txt`, `refs/smith2020structure.txt`,
`refs/friston2025reasoning.txt`. Verdict: **variant** (was "extension"). I
opened `friston2023ssl.txt:49-54, 95-101, 444-448`,
`friston2025reasoning.txt:600-606`, `smith2020structure.txt:664-668` and
`CascadeBuild.lean:790-800`; they read as quoted.

What the sources say:
- Selecting model structure is treated as an action: "we generalise the
  notion of action to include selection, not just of training data, but of
  the generative models that best explain those data … three levels of belief
  updating … inference, learning and selection" (friston2023ssl:50-54).
- Structure is built up as well as cut down: candidates are "the original or
  parent model", "an additional state", "an additional path" or "a new
  factor", scored by free energy "under suitable model priors … repeated for
  successive epochs of data, until the model stops growing" (:95-101); the
  model prior comes from the difference in expected free energy (:444-448).
- Stopping: growth ends when nothing new needs explaining; commitment to one
  model at a posterior-odds threshold (friston2025reasoning:600-606); Smith
  2020 fixes an upper bound on structure in advance (:664-668).

Differences that remain ours:
1. Our moves add patterns and joinings; theirs add states, paths, factors.
   Joinings (which patterns depend on which) have no counterpart.
2. They score a parent against an augmented model by evidence plus an
   expected-free-energy prior; our construction trial has a generic G over
   moves. To align: each move is a comparison of the cascade without and with
   the addition.
3. They place structure selection on a slower timescale above inference and
   learning; we place it as the middle layer. Defensible ("selection … as an
   action") but the placement is ours.
4. Observations: "run it on a real case" matches; a fit verdict is their
   evidence comparison given to us as a judge's verdict with a reliability;
   independent review has no counterpart.
5. Hand-over should be licensed by the evidence (odds past a threshold, or no
   addition improves), not only by the built thing being admissible; and
   running out of fuel is a separate outcome, never a hand-over.
6. Lean gap against the open-plan decision: `BuildOverEnact`
   (`CascadeBuild.lean:790`) runs the level below once, after hand-over; it
   does not run after each construction move.

### Choice 11 decided (Joe, 2026-12-27, dictated)

"choice 11, I affirm we want it and the more we can use those papers to help
make sense of what goes on with the already existing cascade construction
patterns the better, how they're used and what those patterns actually amount
to … how also we learn how to construct new cascades hopefully better over
time is one of the main motivating ideas behind this whole project so we're
not just constructing same old, same old, boring cascades, but learning, like
you talked about with structure learning, how they work. And that's again
where some of this causal reasoning can come into play."

The existing construction patterns read against the sources (my reading;
pattern names from `futon3/library/cascade-construction/README.md`):

| Construction pattern | In the sources' terms |
|---|---|
| read-what-exists-first | start from the parent model: what is already in place before any addition is proposed |
| mine-patterns-from-incidents, borrow-a-sibling-cascade | where candidate additions come from (an observation the current structure does not explain; a structure that worked on a neighbouring problem) |
| add-a-pattern-when-an-item-fits-no-class | bottom-up expansion: add a component when a new observation needs a novel explanation (friston2023ssl:444-448; smith2020structure) |
| choose-the-grain-where-state-lives, order-by-what-each-step-needs | no counterpart found: these fix what the added component's states are and what depends on what (our joinings) |
| run-it-on-a-real-case | take in a new exemplar and compare the structures on it (friston2023ssl:186-190) |
| separate-construction-from-meaning-review | no counterpart: an independent reviewer as a second observation channel |
| lift-when-three-align | nearest: model reduction, merging components that the evidence does not distinguish (friston2018bmr; smith2020structure) |
| hand-over-when-acting-is-worth-more | commitment: stop adding when no addition improves, or the odds pass a threshold (friston2023ssl:99-101; friston2025reasoning:600-606) |

Learning to construct better over time, in the same terms: the construction
level's counts and habit over its moves are learned from runs like any other
level's (`DeepRun.learnUpper`, `Habit.accumulate`); the sources' model prior
from expected free energy is what makes one addition preferred to another
before it is tried. Not yet stated in Lean for the construction level.

### Restating the construction Lean: plan (2026-12-27, claude-67)

Discovery `~/storage/codex-29/D-BUILD/REPORT.md`; I checked `Allowable`,
`buildHabit`, `Readers` and `BuildOverEnact` against `AIF/CascadeBuild.lean`.
All five decisions can be added beside the existing file; `Move`, `Allowable`
and `BuildOverEnact` stay as they are (the last as the closed-plan case).

Packets, in order: (1) typed termination: handed over or bound reached;
(2) a move as a comparison of the cascade without and with the addition
(evidence difference plus expected-free-energy prior); (3) hand-over licensed
by evidence with an operator-owned threshold; (4) what the construction level
hands down at every step, including a partial cascade; (5) carried counts for
the run with a handed-down policy prior; (6) construction over action in the
open-plan form; (7) the construction level's learning across runs;
(8) the old run as the special case.

Found while checking: the current build habit gives zero weight to any move
sequence that does not hand over (`buildHabit`, :518-528). So today a
bound-reached outcome cannot occur. Once hand-over needs evidence, a sequence
may reach the bound without a licence, and such sequences need support; that
is a change of the habit in packet 3, to be shown to Joe.

### Decisions, 2026-12-27 (Joe: "I'm happy to follow your recommendations on these questions")

- The hand-back to the operator is an action inside the model with its own
  stated consequences (what is observed after it, its cost, how C values it),
  not a boundary outside the action space (choice 8).
- Hand-over of a built cascade is licensed by evidence: odds past a threshold
  owned by the operator, or no addition improves; the construction habit gives
  support to sequences that reach the bound without a licence; an untried
  addition is compared on its prior and the expected-free-energy difference.
- The plan of what this round of Lean is for is kept in
  `p4ng/plop-2026-budget.md` (section dated 2026-12-27), by sub-function; no
  separate tracker. The supplement page is revised when the Lean has settled.
