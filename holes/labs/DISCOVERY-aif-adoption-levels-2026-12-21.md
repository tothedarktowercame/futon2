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
