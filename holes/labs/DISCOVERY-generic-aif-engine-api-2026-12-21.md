# Discovery: a generic active-inference engine API

Date: 2026-12-21. This builds on
`DISCOVERY-wm-aif-engine-seam-2026-12-21.md` and reads the generic theory in
`mathlib4/DarkTower/AIF`, not the War Machine application profile.

## Result

The current generic unit is `Trial`, not `AifAdapter` and not
`outer-select/select`. A trial has finite hidden states, observations and
actions; A/B/C/D/E; a horizon; policy temperature; observations supplied by
an independent process; and one `TurnOutput` per turn. `SelectThenAct` is an
optional composition of trials/processes, not a prerequisite for running one
trial. Consequently a game command may be the action of one standalone trial.
The exact three levels and the prohibition on task-to-action bypass belong
only to `WarMachine.ActiveInferenceProfile`.

## 1. Generic quantities and their Clojure counterparts

The rows below cover the generic computational relations named by the AIF
census, turn, learning, policy, ambiguity and hierarchy modules requested in
this packet. “None” means no Clojure implementation of the same generic type
and contract was found; a WM-specialized calculation is not called generic.

| Lean name (source) | Statement | Clojure implementation | WM vocabulary-free? |
|---|---|---|---|
| `likelihood` A (`Terms.lean:111-118`) | normalized `P(o|s)` | none; `machine-model` validates a WM A | no |
| `transition` B (`Terms.lean:120-127`) | normalized `P(s'|s,u)` | none generic | — |
| `Preference`, `IsCanonical` C (`Terms.lean:138-165`) | step-indexed categorical preference | none generic; `preferences` and task C are WM-shaped | no |
| `initialBelief` D (`Terms.lean:129-136`) | normalized initial hidden-state prior | none generic | — |
| `Habit` E (`Terms.lean:177-191`) | nonnegative policy prior weights | `task-posterior/posterior` consumes E counts | arithmetic yes; input conventions are task-shaped |
| `Policy`, `restOfPolicy` (`TermsRemaining.lean`; `Turn.lean:292-299`) | a horizon-length action sequence and its remaining suffix | none generic | — |
| `bayesUpdate`, `Trial.beliefUnder` (`Turn.lean:300-323,379-388`) | B-push then exact A-conditioning along each policy | `exact-belief-core/condition-predicted` supplies only the conditioning half | yes, but generic B push/trajectory is missing |
| `variationalFreeEnergy`, `Trial.freeEnergy` F (`Terms.lean:215-221`; `Turn.lean:389-409`) | accumulated per-policy surprise of observations so far | `policy-free-energy/f-pi-for-candidate`; categorical `task-policy-free-energy` is WM-shaped | first is plain data, but neither proves the complete generic trajectory contract |
| `PolicyRollout.rolloutState`, `predictedOutcome` (`Terms.lean:64-68`) | future Q(s) through B and Q(o) through A | none generic | — |
| `stepRisk` (`Terms.lean:64-68`) | divergence of predicted outcomes from C | only cascade/WM scorers | no |
| `ambiguity`, `ambiguity_def` (`AmbiguityRelations.lean:42-55`) | expected entropy of A under predicted states | only cascade/WM scorers | no |
| `Trial.noveltyFrom` (`Turn.lean:412-427`) | expected information gain about learned A | none generic | — |
| `expectedFreeEnergy`, `Trial.expectedFreeEnergy` G (`Terms.lean:193-204`; `Turn.lean:437-448`) | remaining-horizon risk + ambiguity − novelty | `selection-canonical-g/score` only for WM cascades | no |
| `temperedPolicyPosterior`, `Trial.policyPosterior` (`Selection.lean:46-56`; `Turn.lean:451-463`) | `sigma(ln E − F − gamma G)` | `task-posterior/posterior` | calculation yes; task row schema no |
| `precisionError`, `PrecisionSettled` (`Turn.lean:465-475`) | solve `beta = betaPrior + (pi-pi0)·G`; gamma=1/beta | `policy-precision/converge-beta` | yes |
| `actionMass`, `Selects`, `Yields` (`Turn.lean:478-495`) | sum policy mass by current action and choose a maximum | `task-posterior/masses-by-task`, `action` | calculation yes; it calls actions tasks and uniquely abstains on ties, while Lean leaves all maxima admissible |
| `softLikelihood`, `softUpdate`, `softBayes` (`SoftPerception.lean:75-116,196-230`) | weighted observation and exact soft conditioning | none generic | — |
| `Received.said/couldNotSay/nothing` (`Received.lean:71-89`) | an outcome, an explicit unknown outcome, or no input | none | — |
| `Concentrations.model/preference/trial` (`TrialLearning.lean:128-209`) | obtain A/B/C/D/E means from positive counts | none generic | — |
| `Concentrations.learnSoft/learn` (`TrialLearning.lean:338-486`) | update all A/B/C/D/E count tables from a run | task learning covers selected A/C/E cases, not this contract | no |
| `DirichletRelations.*` (`DirichletRelations.lean:46-205`) | correspondences and cell updates for count carriers | several WM count carriers only | no |
| `HabitRelations.*` (`HabitRelations.lean:42-158`) | normalization and correspondences of E carriers | task E counts partially correspond | no complete generic carrier |
| `CandidatePolicyRelations.candidateToCascadePolicy?` (`CandidatePolicyRelations.lean:38-143`) | a lossy adapter from a WM candidate/cascade to a generic policy | cascade conversion code | no; this is explicitly an adapter relation |
| `Link.descend/ascend/kernel` (`DeepLink.lean:179-242`) | hand a belief down and an outcome weighting up | none generic | — |
| `PreferenceLink`, `HabitLink` (`DeepLink.lean:310-342`) | hand C and E between levels | none | — |
| `DeepRun` (`DeepTrial.lean:171-262`) | execute two coupled levels and learn the upper | none | — |
| `Process`, `SelectThenAct`, `NestedRun` (`SelectThenAct.lean:92-160`) | compose a selecting process with the selected inner process | none | — |
| `Construction.IsEnactmentOf` (`Construction.lean:628-665`) | generated lower policy enacts a selected cascade | WM construction code only | no; generic composition does not require this relation |

`BeliefUpdateRelations`, `ExpectedFreeEnergyRelations`, `HabitRelations`,
`DirichletRelations`, `AmbiguityRelations` and `HierarchyRelations` mostly
prove correspondences between these generic definitions and older WM/Holes
carriers. They are audit bridges, not additional engine inputs. In particular,
`CandidatePolicyRelations.candidateToCascadePolicy_forgets_kernels`
(`CandidatePolicyRelations.lean:143`) records why a candidate conversion is
not a full generative model.

## 2. One generic layer and optional nesting

`Trial` contains a `GenerativeModel` (A/B/C/D/E), beta prior and positive
horizon (`Turn.lean:17-27,350-363`). A run supplies `T+1` observations. At
each of T turns it produces `TurnOutput {temperature, action}` satisfying
`Yields`; internally the certificate relations are `beliefUnder`, F, G,
posterior, settled precision, action mass and `Selects`
(`Turn.lean:365-495`). `TrialRun` stores the observation stream and one result
per turn (`TrialLearning.lean:218-229`). Step/run certificates are separately
made replayable by `StepRecord`, `TurnRecord`, `TrialRecordOfRun` and
`RunRecord`.

A game can instantiate that trial directly with game commands as U. Generic
AIF does **not** require construction. `SelectThenAct` instead says how an
outer action chooses an inner `Process`, and how an inner run is witnessed as
the next outer observation (`SelectThenAct.lean:104-150`). It can nest to any
depth because `SelectThenAct.toProcess` is itself a process
(`SelectThenAct.lean:152-160`). `threeLayers` is merely two applications of
that join (`SelectThenAct.lean:211-230`). The supplement's scope table says
exactly this; only `WarMachine.AIFLayer` assigns the three roles task,
construction and action and bans a task→action edge.

`Construction` is needed only if a domain claims that one selected object
generates/enacts a lower policy. A one-layer game whose action is already a
command needs no construction layer.

## 3. Independent judge

Commit `204d4aeb15` adds
`LifecycleProperties.modelConforms_authorObservationCannotDecide`: if a click
conforms, a received observation cannot both be authored by the deciding
author and serve as an author assertion. The concrete theorems
`sameJudgeClick_not_conform` and `assertedClick_not_conform` reject both cases
(`WarMachine/LifecycleProperties.lean`, added lines 35-68 in that commit).

This is a **War Machine lifecycle boundary**, not a generic AIF theorem. It
fits TN-zork2's “judge sits outside the player”: the game process owns legal
moves, resulting world state and score; the player supplies commands and may
model those results, but may not manufacture the observation that declares
success. Generic `Turn` likewise says observations are taken as given and the
generative process is outside the generative model (`Turn.lean:153-160`).

## 4. Missing and optional observation channels

The old hard-observation `Trial` expects an observation at each of T+1 steps
(`Turn.lean:23-27`). The newer generic soft/multikind theory explicitly permits
absence. `Received` distinguishes:

> “the run could not say” … is an outcome …; “nothing was received” … is not
> an outcome: the belief stays at what was predicted, and no count is added.

That statement is at `Received.lean:8-20`. The operative results are
`softLikelihood_nothing = 1`, `softUpdate_nothing` returns the predicted
prior, and `step_nothing` changes no likelihood counts
(`Received.lean:141-166`). Nothing received is still a transition step and
A/C receive no count (`Received.lean:46-50,114-122`). Several kinds each have
their own `Received` (`Received.lean:51-58`); current record work also allows
a kind to receive nothing.

This supports “we don't know, move on” only after the adapter declares focus
as an observation kind and represents absence as `Received.nothing`. It does
not prove that WM's current SelectionGrounding/R15 relation may be omitted,
nor that `couldNotSay` and `nothing` are interchangeable. The former is a real
modeled outcome with its own A and C row; the latter contributes no A/C
observation. A focus-as-optional-channel rule still needs the WM profile/spec
line codex-67 identified.

## 5. Minimal generic engine API for a game

An honest adapter-facing API can be specified without WM nouns:

1. `make-model({states, observations, actions, A, B, C, D, E, beta, horizon})`
   validates finite supports, nonnegativity and normalization. Lean contract:
   `GenerativeModel`, `Preference.IsCanonical`, `Trial`. **Missing** as a
   generic Clojure constructor/validator.
2. `begin-trial(model) -> trial-state` creates per-policy beliefs and an
   auditable record. Contract: `Concentrations.trial`, `TrialRun`. **Missing**.
3. `step(trial-state, Received observation) -> {action, state, certificate}`
   performs B push/A update, F, remaining-policy rollout, decomposed G,
   precision settlement, posterior, action mass and choice. Contracts:
   `bayesUpdate`, `Trial.{beliefUnder,freeEnergy,expectedFreeEnergy,
   PrecisionSettled,policyPosterior,Selects,Yields}`. Existing pieces:
   `exact-belief-core/condition-predicted`, `policy-free-energy`,
   `policy-precision/converge-beta`, and task-posterior arithmetic. **Missing**:
   generic B push/trajectory, A/B rollout, categorical risk/ambiguity/novelty,
   generic row types and certificate assembly.
4. `finish(trial-state) -> {learned-model, run-record}` updates Dirichlet
   counts and emits a checkable record. Contracts:
   `Concentrations.learnSoft/learn`, `TrialRecordOfRun`, `RunRecord`.
   **Missing** generically.
5. Optional `nest(outer, inner-of-action, witness) -> Process` implements
   `SelectThenAct`; optional construction additionally satisfies
   `Construction.IsEnactmentOf`. **Both missing**, and neither is needed for a
   single-layer game.

The game adapter supplies live legal commands/policies and observations from
the game judge. Retrieval, dispatch and handoff remain outside this API, as
the supplement explicitly says; they are not consequences of AIF.

## 6. Supplement revision versus HEAD

The supplement repeatedly labels its generic comparison “specification of
2026-12-13” at mathlib4 revision `96d6e91d78`. Current HEAD inspected here is
`f3e4eea508a45e7a9fb960c9fcd351bc1620dca0` (“Document current lifecycle model
rule”, 2026-12-21). There are **150 commits touching `DarkTower/AIF`** in
`96d6e91d78..HEAD`, so the HTML is not current as a revision-pinned inventory.

Material generic additions since its pin include: per-kind modalities and
factor links; likelihood precision and its learning; explicit `Received`
absence; stopping and forgetting; generic arbitrary-depth `Level` stacks;
construction/enactment; A/B/C/D/E trial learning; soft and multikind run
records; rational executable record checks; and operational evidence
certificates. Representative commits are `0030adc085` (Received),
`597e40f164` (Stopping), `de8c9cedb4` (arbitrary-depth Levels), `2ff6375892`
(Construction), `c976b9fe6e` and `7f83f54b90` (precision), `1072699b8d` and
`9c768b09bf` (records of real runs), and `7b200ed3e7` (operational evidence).
The complete reproducible list is:

```sh
git -C ~/code/mathlib4 log --oneline 96d6e91d78..HEAD -- DarkTower/AIF
```

The supplement remains accurate on the central scope boundary, but its
statements that the specification lacks likelihood precision or that Clojure
build work has not started must be read as dated claims, not HEAD inventory.
