# Discovery: AIF adoption levels and the Clojure seam

Date: 2026-12-21.  This is a dependency-boundary audit for the proposed
text-adventure adapter in `doc/TN-zork2.md`.  It changes no runtime or
specification.  Lean was read at the current `darktower` checkout; the HTML
supplement is useful orientation but is pinned to the older `96d6e91d78`.

## Finding

The proposed ladder is directionally right, with two corrections.  Generic
construction is optional and belongs beside nesting rather than inevitably
after it; and the WM's exact three-layer profile is already an *adapter
specialisation*, not a final generic AIF level.  Clojure does not implement
the same boundaries.  It has several domain-neutral numerical kernels, then
jumps directly to WM-shaped cascade scoring and FUTON orchestration.  There is
no public generic `Trial` constructor/step/finish API, no generic B rollout,
and no generic A/B/C/D/E learning loop.

## 1. Corrected adoption ladder

| Level | Contract | Principal Lean modules |
|---|---|---|
| L0 — one trial | Finite S/O/U; A/B/C/D/E; policy, F, risk + ambiguity − novelty G, precision, posterior, action marginal, learning and records. An absent optional observation is `Received.nothing`. | `DarkTower/AIF/{Terms,Turn,Selection,Received,SoftPerception,TrialLearning,RunRecord}.lean` |
| L1 — optional composition | An outer trial selects an inner process; an inner run is witnessed as the next outer observation. Nesting is arbitrary-depth, not obligatorily three layers. | `DarkTower/AIF/{SelectThenAct,DeepLink,DeepTrial,Levels}.lean` |
| L2 — optional construction | A selected cascade generates/enacts lower policies. This can be combined with L1, but a one-trial game need not use it. | `DarkTower/AIF/{Construction,CascadeBuild,CascadeOfSquares}.lean` |
| L3 — WM AIF profile | Exactly task selection -> cascade construction -> action selection; no task-to-action bypass; the adapter preserves generic inputs at both joins. | `DarkTower/WarMachine/ActiveInferenceProfile.lean`; supporting correspondences in `DarkTower/AIF/{CandidatePolicyRelations,TaskModelContract}.lean` |
| L4 — FUTON/WM data adapter | Live-field targets and pins, focus/relations, WM selection observations and grounded cascade policies. Giraffe, retrieval and runtime provenance are adapter obligations, not generic AIF. | `DarkTower/WarMachine/{LiveField,SelectionGrounding,R15StrategicTarget,R20Step,Requirements}.lean` plus lifecycle modules |
| L5 — mission runtime | Lifecycle/click facts, independent judge, returns to operator, dispatch and checkable records/certificates. Agency itself is explicitly outside the generic model. | `DarkTower/WarMachine/{LifecycleTurn,LifecycleClickModel,LifecycleProperties,ClickRecordBinding}.lean` and certificate modules |

There is a separate adapter specification, but not one single umbrella file.
`ActiveInferenceProfile.lean:4-46` is the clearest AIF-to-WM boundary: it calls
itself a “War Machine application ruling,” declares retrieval/dispatch/runtime
schemas separate, and defines the three-layer preservation laws.  L4 is then
distributed across `LiveField`, `SelectionGrounding`, `R15StrategicTarget`,
`R20Step` and `Requirements`; L5 is distributed across `Lifecycle*` and record
modules.  `CandidatePolicyRelations` and several `*Relations` files are audit
bridges.  Their location under `DarkTower/AIF` should not be mistaken for a
generic dependency: for example `HabitRelations.lean:4-5` and
`PrecisionRelations.lean:3` import WarMachine modules.

## 2. What Clojure implements

| Level | Current namespaces | Assessment |
|---|---|---|
| L0 | `exact-belief-core`, `policy-free-energy`, `policy-precision`, `task-posterior` | Reusable arithmetic, not a trial. `exact-belief-core.clj:1-34` only conditions an already B-pushed belief; `task-posterior.clj:1-40` consumes task-shaped rows. No generic B rollout, categorical G, `Received`, unified record, or full A/B/C/D/E learning. |
| L1 | old `adapter` + `engine` only superficially | `adapter.clj:4-9` exposes only `select-pattern` and `update-beliefs`; `engine.clj:11-19` wraps an atom. It does not implement Lean `SelectThenAct`, its witness, or nested learning. |
| L2 | `selection-canonical-g`, `cascade-coapply-g`, `cascade-shape-g`, `cascade-observation-scoring` | Implements cascade-shaped token transitions and G. It is structurally reusable only after its WM vocabulary and live-R1 assumption become injected adapter data. It does not expose `Construction.IsEnactmentOf` as a generic boundary. |
| L3 | no single Clojure composition corresponding to `ActiveInferenceProfile` | The three roles occur operationally across `outer-select`, construction/runner code and action dispatch, but there is no value-level three-layer object or preservation certificate. |
| L4 | `outer-select`, `outer-menu`, `outer-observation`, `selection-cascade`, `selection-canonical-g` | The actual FUTON adapter: missions, task-selection patterns, focus relation, Giraffe ordering and Cascade Live R1. |
| L5 | `full-loop-runtime`, `full-loop-runner`, `flight-runner`, focus/Agency/handoff/receipt namespaces | Mission autorunner and external effects. `full-loop-runtime.clj:348-355` recruits through Agency; `:1612-1702` resolves Giraffe and its pin; `:2410-2445` obtains live field and operator focus. |

### Fused boundaries

* `selection-canonical-g.clj:1-24,42-85` calls itself selection-run G,
  hard-codes pattern interpretations and target-qualified WM tokens, converts
  focus relations to WM ending classes, and treats `:operator-ask` as a token.
  Its score contract at `:541-581` assumes cascades, picks and live-R1 results.
  Thus an L2 scorer reaches up into L4 vocabulary even though its arithmetic
  dependencies are local.
* `selection-canonical-g.clj:549-553` documents a production dependency on
  `futon3c.cascade.live-r1/item-r1`.  `outer-select.clj:431-446` resolves that
  external function dynamically.  A lower scoring component therefore does
  not receive all of its model through a domain-neutral adapter.
* `cascade-shape-g.clj:1-27` is nominally structural but requires registries,
  a learning ledger, matched evidence, reading-policy F and retraction code.
  Its declared class universe and terminal preference are WM-specific
  (`cascade_shape_g.clj:29-55`).
* `outer-select.clj:852-873` constructs a task-selection menu from a filesystem
  library instead of receiving policies from an adapter, then calls canonical
  G at `:630-672` and task posterior at `:804`.  This is a valid L4 composer,
  not an L0/L2 API.
* `full-loop-runtime.clj:79-83` gives one useful seam—`select-outer-action`
  delegates to `outer-select/select`—but the surrounding namespace requires
  runner, Agency/focus, standing authority, learning and mission registries
  from its namespace header and live path. Loading it to obtain selection also
  loads L5 concerns.
* The higher-level path partly calls lower kernels (`outer-select` uses
  `policy-precision`, `selection-canonical-g` and `task-posterior`), which is
  good. It also owns trial assembly and WM-specific F/G row construction
  itself; there is no generic `Trial.step` for it to call. This is absence of
  a lower API rather than a second complete generic implementation.

## 3. Can `selection-canonical-g` be L2 for another adapter?

Yes, after extraction, and the adopter is entitled to supply its own cascade
situations. The reusable core is `cascade-coapply-g`: explicit precedence,
guards/transitions, a belief, observation model, step-indexed preference,
positive occurrence counts and horizon. The current public wrapper is not yet
generic in substance:

* entries have `:patterns`, `:pick`, `:picks` and `:relation-class`;
* facts become fixed tokens such as `:ready`, `:unmet-need`, `:operator-ask`
  and `:can-begin` (`selection_canonical_g.clj:44-78`);
* observations are the WM ending-class universe; stopping and acceptance are
  WM policies; R1 benefit-below mixtures are part of D;
* built-in interpretations, preference schedule, theta/count defaults and the
  class-emission model are policy, not neutral mechanism.

Its scalar decomposition does agree in sign and broad form with generic
`Trial.expectedFreeEnergy`: `cascade-coapply-g` computes risk + ambiguity −
expected novelty. But it is not extensionally the generic definition. Its
novelty is a Beta occurrence approximation, its A/B/C and state support are
WM cascade carriers, and it lacks the generic trial's arbitrary policy/model
types. Agreement should therefore be stated as an adapter correspondence
theorem/receipt, not identity. `ExpectedFreeEnergyRelations` is the natural
Lean home for arithmetic correspondences; the WM carrier relation belongs in
the adapter side.

## 4. Focus and ownership

“Focus is an optional observation kind; absence is `Received.nothing`” has two
parts. The semantics of absence are L0 (`DarkTower/AIF/Received.lean`): no
likelihood/preference count and the B-predicted belief is retained. Declaring
**focus** to be such a kind, defining its likelihood/preference and mapping a
FUTON focus read to `said`/`couldNotSay`/`nothing`, is L4. It is not part of
the three-layer L3 profile.

`SelectionGrounding` is a WarMachine L4 record/checker: its relation inventory
and grounded policy terms are application carriers
(`SelectionGrounding.lean:9-70`). R15/R20 are likewise WM application history
and selection machinery (`R20Step.lean:62-74,302-349`), not generic AIF and
not obligations on Rob's game. Generic AIF owns only the observation-kind and
absence semantics; the WM adapter owns focus acquisition, provenance,
relation interpretation and its effect on selection.

## 5. Smallest ordered separation proposal

1. **Publish an L0 value API without moving the existing WM path.** Define a
   domain-neutral model/trial-state/received observation and `begin`, `step`,
   `finish` facade. Initially compose the existing exact conditioning,
   precision and posterior arithmetic, but refuse typed missing B rollout,
   categorical G or learning rather than importing WM defaults. This most
   directly aligns Clojure with `AIF.Trial`.
2. **Implement the missing generic mechanics behind that facade.** Add B push
   and multi-step policy rollout; categorical risk/ambiguity/novelty; generic
   action marginal; A/B/C/D/E concentration update; and a checkable run
   record. This yields an honest L0 game without loading WM namespaces.
3. **Split cascade mechanism from WM interpretation.** Extract the pure
   co-application scorer behind an adapter record supplying tokenisation,
   policy construction, A/B/C/D/E, stopping and observation decoding. Make
   `selection-canonical-g` the WM implementation of that adapter. Rob can then
   run L2 using game-supplied cascades without missions, focus, R1 or Agency.
4. **Represent optional nesting and construction explicitly.** Add value-level
   `SelectThenAct` and construction/enactment receipts, then have the WM
   composer instantiate the exact three-layer profile. Do not make either a
   prerequisite for L0.
5. **Move all effects above the adapter boundary.** `outer-select` remains the
   L4 live-field adapter; `full-loop-runtime` remains L5. Neither is required
   by the L0/L2 namespaces. Add a require-graph test enforcing that direction.

Steps 1, 3 and 4 most improve specification alignment because they create the
same boundaries Lean already names. This does not conflict with the lifecycle
work if the new lifecycle click facts remain L5 observations/records and the
live mission reader remains L4. It **would** conflict if the generic API froze
checkbox wants, mission phases, author/reviewer seats or a precomputed mission
roster into `Trial`, cascade construction, or `Received`. The lifecycle work
is still moving, so its mission-reading and residual semantics should be one
WM adapter instance, not prerequisites of the extracted engine.

## Conclusion for the Zork experiment

Rob can use L0 without missions once steps 1-2 exist. He can use L2 once step
3 exists, supplying live game states, observations, commands and cascades
through his adapter. Today he can reuse individual kernels or a test harness,
but claiming a standalone general engine would overstate the Clojure seam.
The clean adoption claim is therefore capability-based: which generic record
and checker a run produces, not which WM namespace happened to be loaded.

## 6. The base level's dependencies (extension, 2026-12-21)

This extension is read-only discovery against mathlib4 darktower
`c47e63d61031` (later than the requested `3e834a1a13`).  A mechanical walk of
Lean `import` lines from `Terms`, `TermsRemaining`, `Turn`, `RunRecord`,
`TurnRecord`, `TrialLearning`, `Received`, `Selection`, `ScaledLikelihood` and
`SoftPerception` reaches 124 DarkTower modules, **99 under WarMachine**.  That
is not a clean A0 boundary.

### Closure and what A0 actually reads

The direct seams explain most of the useful part.  `Terms.lean:1-3` imports
`PolicyHorizon`, `OutcomeRiskKL`, and `PolicyVariationalFreeEnergy` and uses
`ForwardModel`, `stepRisk`, `stepAmbiguity`, `horizonEFE`, `policyPosterior`
and `variationalFreeEnergy` (`Terms.lean:104-221`).  `Selection.lean:2,39-71`
uses `PolicySelection`/`PolicyPrecision`.  `TermsRemaining.lean:2-5,73-122`
uses `R1ThreeAxes.Belief`, `SensoryPredictionError`, and also introduces
cascade/pattern aliases from `CascadeEFE`, `CascadeSpec`, and `Holes` that the
generic `GenerativeModel` does not need.  `Learning.lean:2,102ff` uses
`DirichletLearning`.  `Turn.lean:2,326` imports all of `TermsIdentified` for
the generic theorem `exactBeliefUpdate_def`; that single edge pulls in the
Proof2 mission/cascade branch.  `TurnRecord -> Modalities` pulls in
`RiskRelations` and `AmbiguityRelations`; those contain generic formulae but
also import cascade comparison modules (`Modalities.lean:1-3,340-507`).

Key declarations currently filed under WarMachine are genuinely generic:
`PolicyRollout.ForwardModel` (`PolicyRollout.lean:23`),
`PolicyHorizon.stepRisk/stepAmbiguity/horizonEFE` (`:50/:38/:61`),
`OutcomeRiskKL.policyPosterior` (`:416`),
`PolicyVariationalFreeEnergy.variationalFreeEnergy` (`:43`),
`PolicyPrecision.PolicyTemperature` (`:20`),
`PolicySelection.selectionPosterior` (`:29`),
`R1ThreeAxes.Belief` (`:41`), `SensoryPredictionError.sensoryPredictionError`
(`:27`), `DirichletLearning.accumulate` (`:60`), and
`ExactBeliefTrajectory.exactUpdate` (`:56`).  A0 uses no mission, want, focus,
R-number, or operator declaration deliberately; it reaches them through
mixed files and audit bridges.

Every WarMachine module in the closure is classified below.  `G` means its
carrier/formula is generic AIF but misfiled; `M` mixes generic material with a
WM carrier/example; `W` is application material.  Grouping is exhaustive
over the mechanically obtained 99-module set.

| Class | Modules in the A0 transitive closure | A0 use / WM vocabulary evidence |
|---|---|---|
| G | `ActionMarginal`, `BeliefTrajectory`, `CommitmentTemperature`, `DirichletLearning`, `ExactBeliefTrajectory`, `GNonPointMassDecomposition`, `GTotalMarginalInvariance`, `MixtureJointSeparationWitness`, `ObservationProcess`, `OutcomeModalities`, `OutcomeRiskKL`, `PolicyExpectedFreeEnergy`, `PolicyFreeEnergy`, `PolicyHorizon`, `PolicyPosterior`, `PolicyPrecision`, `PolicyRollout`, `PolicySelection`, `PolicyVariationalFreeEnergy`, `PrecisionFiniteMenu`, `PrecisionFromObservation`, `PreferenceRiskSeparation`, `PreferenceSurprise`, `PreferenceSurpriseUncertain`, `SensoryPredictionError`, `StatePredictionError` | A0 directly uses the declarations named above; the remainder arrive through their proof/import closure. Their statements quantify over arbitrary finite states/outcomes/actions or finite menus; filenames/namespaces are the WM residue. |
| M | `CascadeEFE`, `EvidenceFromTheProcess`, `Holes`, `MachinePrecision`, `MachinePredictionError`, `MachineTemperature`, `R1ThreeAxes` | `CascadeEFE` contains generic risk/entropy arithmetic on a cascade carrier; `Holes` contains generic `Pattern`/precision types alongside hole machinery; the Machine* files wrap generic precision/error in machine records; `R1ThreeAxes` supplies the generic `Belief` type beside availability/reach/habit axes. A0 needs only the generic pieces. |
| W | `BenefitBelief`, `BenefitFactoredG`, `CTauClassPreference`, `CascadeCoApplyG`, `CascadeCoApplyGBridge`, `CascadeCoApplyGNovelty`, `CascadeCoScoringExamples`, `CascadeEFEPolicies`, `CascadeOrder`, `CascadeScoringExamples`, `CascadeSpec`, `CascadeTransition`, `CoherentThetaCandidate`, `GOverCascades`, `MixedTokenObservation`, `PatternTheta`, `PatternThetaNovelty`, `PreferenceLadderDraft`, `Proof2.ActionAtMachine`, `Proof2.AdjudicationCounts`, `Proof2.BeliefAtMachine`, `Proof2.BeliefStepAtMachine`, `Proof2.CascadePolicySet`, `Proof2.ClosedLoopAtMachine`, `Proof2.CoApplicationAtMachine`, `Proof2.CoApplicationKernel`, `Proof2.ContainmentOrder`, `Proof2.ContainmentOrderAtMachine`, `Proof2.CostAtMission`, `Proof2.EnactmentHabit`, `Proof2.KernelAtCounts`, `Proof2.MachineModelAtCandidate`, `Proof2.MissionPreference`, `Proof2.ObservationAtMachine`, `Proof2.ObservedInterpretation`, `Proof2.OutcomeRiskAtMachine`, `Proof2.PolicyPosteriorAtMachine`, `Proof2.PrefixFreeEnergyAtMachine`, `Proof2.PrefixFreeEnergyPosterior`, `Proof2.RolloutAtMachine`, `Proof2.StatePredictionErrorAtCandidate`, `Proof2.StatePredictionErrorAtMachine`, `Proof2.TargetGrainG`, `Proof2.TargetUniverse`, `Proof2.TokenLikelihoodRestrict`, `Proof2.TransitionAtCandidate`, `R10ScheduledEntrypoint`, `R11JointAction`, `R15FocusDistance`, `R15HabitPrior`, `R15InjuryTier`, `R15StrategicTarget`, `R15TemporalHierarchy`, `R1DeepTemporal`, `R20Certificate`, `R20FocusedSelection`, `R20Graph`, `R20Interoception`, `R20Run`, `R20Step`, `SelectionGOverCascades`, `SelectionGainModality`, `ThetaPredictionConsumer`, `TokenObservation`, `TokenState`, `WantFreeEnergy` | These name cascades, patterns, mission costs/targets, wants, tokens, focus, injuries, scheduled operation, or R/Proof2 machine witnesses. A0 does not use a W declaration. They arrive through `Turn -> TermsIdentified` and `TermsCascade`, or through the mixed comparison/import branches. |

Thus all W dependencies are filing/import-closure defects, not semantic A0
requirements.  The especially costly edge is `Turn.lean:2`; the only symbol
from `TermsIdentified` used by `Turn` is the generic
`exactBeliefUpdate_def` at `Turn.lean:326`.

### The 31 AIF files with direct WarMachine imports

Eight are in the current A0 closure: `Terms`, `TermsRemaining`, `Selection`,
`Learning`, `TermsIdentified`, `TermsCascade`, `RiskRelations`, and
`AmbiguityRelations`.  The first four contain A0 definitions; the latter four
are mixed/bridge files that should not be imported wholesale by A0.

The bridge/audit group is: `BeliefRelations` (A3/A4),
`BeliefUpdateRelations` (A3), `CandidatePolicyRelations` (A3),
`ClickForwardModel` (A4/A5), `DirichletRelations` (A3/A4),
`ExpectedFreeEnergyRelations` (A3/A4), `HabitRelations` (A4),
`HierarchyRelations` (A3/A4), `HolesModelRelations` (A3),
`ModelReductionRelations` (A3/A4), `ModelRelations` (A3),
`NoveltyRelations` (A3/A4), `PolicyRelations` (A3),
`PrecisionCensus` and `PrecisionRelations` (A4),
`PredictedOutcomeRelations` (A3), `PredictionErrorRatesRelations` (A3/A4),
`PreferenceRelations` (A3/A4), and `SoftmaxRelations` (A3).  Their
`*Relations` names describe correspondences; directory placement does not
make them A0.

The remaining direct importers are `Construction` and `CascadeOfSquares`
(A2), `ProductFactorization` (generic modality work contaminated by
`TokenObservation`, so split), and `TermsMachine` (A3/A4 census).  This
accounts for all 31.

### Minimal clean-base moves

| Move (proposal only) | Current direct importers changed | Pins/consumers to update |
|---|---:|---|
| Move/split `PolicyRollout`, `PolicyHorizon`, `OutcomeRiskKL`, `PolicyVariationalFreeEnergy`, `PolicyPosterior`, `PolicyPrecision`, `PolicySelection` into AIF base modules. | respectively 11, 9, 5, 6, 6, 2, 5 Lean files | futon2 generators explicitly import `OutcomeRiskKL` and `PolicyVariationalFreeEnergy` (`construction_receipt_lean_adapter.clj:697-698`); Clojure doc/receipt strings name all seven; the HTML supplement names `PolicyRollout`, `PolicyHorizon`, `OutcomeRiskKL`; update crosswalk/manifest rows if their declaration locators move. |
| Extract generic `Belief` from `R1ThreeAxes`, generic sensory error from `SensoryPredictionError`, and generic count update from `DirichletLearning`. | 3, 3, 5 | supplement pins R1 and sensory declarations; futon2 `r1_three_axes`, `task_learning`, alignment scripts and many receipt strings name them. |
| Split `TermsRemaining`: A0 gets `Belief`, `Policy`, `GenerativeModel`; cascade/pattern aliases move to an A2/A3 terms file. | its AIF importers; no caller should lose the generic names | crosswalk/supplement declaration locators, not runtime data. |
| Move `exactBeliefUpdate_def` beside the generic update and remove `Turn -> TermsIdentified`; keep `TermsIdentified`, `TermsCascade`, and Proof2 as adapter audits. | one decisive import plus their downstream users | supplement and `cascade_model_manifest`/alignment scripts name `ExactBeliefTrajectory`; preserve an alias during migration if required. |
| Split generic risk/ambiguity facts from the cascade equivalence theorems, so `Modalities` imports only generic halves. | `Modalities` plus relation importers | relation theorem locators in the supplement/crosswalk; no Clojure runtime import. |

Import counts are source counts, not estimates.  External-name impact is
material: repository searches find many historical docs, but the live code
pins of concern are the Lean-generating adapter, Hazel crosswalk/aligned-build
locators, receipt strings, and the supplement.  Moves should therefore carry
compatibility aliases and a locator migration, not a bulk textual rename.

### A1 and A2

A1 (`SelectThenAct -> DeepLink -> DeepTrial -> Levels`) introduces no new
direct W declaration; it inherits the dirty A0 closure.  A2 does have real W
content: `Construction.lean:2` imports `FittedSquarePattern`, and
`CascadeOfSquares.lean:2` imports `ThreeHalvesBlend`.  Those are square/pattern
adapter declarations, not necessities of generic construction.  Split a
carrier-neutral `Construction.IsEnactmentOf`/build relation from the WM square
instances before claiming adapter-independent A2.  `CascadeBuild` inherits
that dependency through `CascadeOfSquaresFollow`.

### Clojure value-correspondence baseline

| Namespace | Claimed Lean declaration | Value correspondence today |
|---|---|---|
| `exact-belief-core` | `ExactBeliefTrajectory.exactUpdate` / generic exact Bayes update | No direct unit test of this namespace and no same-input Lean/Clojure value check. `cascade_model_manifest` names the relation, but that is a WM manifest/receipt, not an A0 correspondence test. **Unchecked.** |
| `policy-free-energy` | Gaussian observed-data horizon-one F; only loosely adjacent to `PolicyVariationalFreeEnergy.variationalFreeEnergy` | Clojure unit tests exercise its own formula and WM zero-variance policy. No Lean theorem computes this Gaussian carrier on the same inputs. **Unchecked and not extensionally the generic Lean VFE.** |
| `policy-precision` | `PolicyPrecision.policyPrecision` plus the iterative/fixed-point update used by `Turn` | Extensive Clojure unit tests and runtime receipts, but no test runs Lean and compares the same beta/gamma/posterior values. **Unchecked correspondence.** |
| `task-posterior` | `PolicyPrecision.precisionWeightedPosterior`, `PolicyPosterior.softmaxWithFPi`, and machine action marginal | Unit tests check Clojure posterior/action behaviour; the docstring records a deliberate tie-rule difference. No same-value Lean check or receipt proves equivalence. **Unchecked; known non-identity on ties.** |

The new `generic.model` validator is therefore a shape/admission boundary, not
evidence that the older arithmetic implements A0 Lean.  The A0 packets need
same-input correspondence fixtures (including refused cases), and must name
deliberate reductions rather than inheriting WM receipts as proof.

### Hazards

No universal A0 theorem found here is proved only by a WM fixture: the Bool
examples near the end of `Turn.lean` are examples after the generic
definitions.  The hazard is structural instead: generic hypotheses are
packaged by WM types (`Belief`, `ForwardModel`, `PolicyTemperature`) and one
generic rewrite theorem is obtained through `TermsIdentified`.  This makes a
future WM-specialised change capable of altering the apparent base without a
generic boundary failing.  `TermsRemaining` also exports WM cascade aliases
beside `GenerativeModel`, making accidental use easy.  Cleaning the imports
and adding value-level correspondence tests are prerequisites for treating
the Clojure base as aligned rather than merely runnable.
