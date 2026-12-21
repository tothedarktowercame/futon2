# Discovery: the War Machine AIF-engine seam

Date: 2026-12-21.  This is a read-only map of the current code, prompted by
the proposed use of War Machine as the driver of an independently judged text
adventure (`doc/TN-zork2.md:8-27`).  It describes what exists; it does not
change the focus rule or propose that prepared game data stand in for a live
game.

## Finding

There is a reusable numerical core, but there is not yet a single public,
domain-neutral “observation in, action out” seam.  `outer-select/select` is the
FUTON adapter: even when its facts, field and focus are supplied as values, it
constructs cascades from the task-selection library and asks Cascade Live R1
about mission/benefit links (`src/futon2/aif/outer_select.clj:852-873`).  The
smallest honest game seam belongs below it, around the finite-state belief,
EFE, precision and policy-posterior kernels.  That seam still needs a generic
policy rollout (A/B), categorical G, and model-learning loop.

## 1. Engine core and adapter boundary

| Namespace | Implemented quantity | FUTON-free? |
|---|---|---|
| `aif.exact-belief-core` | Exact categorical conditioning of a B-pushed prior by A | **Yes**: plain finite maps (`exact_belief_core.clj:1-34`). It assumes the transition push has already happened. |
| `aif.observation-model` | Class likelihood and Bayesian state update | Numerically yes, but the vocabulary is the WM ending/class model (`observation_model.clj:326-370`). |
| `aif.policy-free-energy` | Gaussian observed-data `F_pi`, per candidate and vector | **Yes**: plain candidate observations/predictions (`policy_free_energy.clj:41-146`). |
| `aif.task-policy-free-energy` | Categorical task prediction and `F_pi = -ln q(o)` | Numerically yes, but outcomes are WM task endings (`task_policy_free_energy.clj:56-114,171-198`). |
| `aif.policy-precision` | fixed-point beta update and `gamma = 1/beta` | **Yes** (`policy_precision.clj:95-153`). |
| `aif.task-posterior` | `pi = sigma(ln E - F - gamma G)`, masses and action | **Yes** for supplied policy rows/counts (`task_posterior.clj:94-195`). |
| `aif.selection-canonical-g` | canonical G per cascade policy, including risk/ambiguity terms | The arithmetic accepts supplied data and an R1 function, but **no** as a game API: its policies, targets, stopping action and observations are Cascade/WM-shaped (`selection_canonical_g.clj:99-157,273-421,541-581`). |
| `aif.machine-belief` / `aif.machine-belief-update` | WM belief admission and multichannel prediction-error update | Numerically plain, but fixed to the WM state/channel vocabulary (`machine_belief.clj:14-68`; `machine_belief_update.clj:18-80,181-198` in the Lean authority). |
| `aif.machine-model` | checks declared A, B, D and policy prior E | **No** as a generic seam: validation also checks pinned WM measurement authority and WM support (`machine_model.clj:230-275`). C is supplied separately by WM preferences. |
| `aif.preferences` / `aif.free-energy` | C channels, prediction errors and controller diagnostics | **No**: the preferences and channels are WM-specific, although the calculations consume values (`preferences.clj`; `free_energy.clj`). |
| `aif.outer-select` | enumerate/admit mission targets, construct cascade policies, score and select | **No**: task-selection library, Giraffe ordering/facts, Cascade Live R1, WM focus and standing constraints (`outer_select.clj:1-18,361-447,852-910`). |
| `aif.full-loop-runtime` | live click orchestration | **No**: missions, Giraffe run, mined patterns, futon1b evidence, Agency seats/operator focus, authority pins and outer selection all meet here. |

The independent specification contains the corresponding finite-model pieces:
`PolicyPrecision.policyPrecision` and `precisionWeightedPosterior`
(`mathlib4/DarkTower/WarMachine/PolicyPrecision.lean:20-61`), categorical
conditioning and `machineBeliefUpdate`
(`MachineBeliefUpdate.lean:66-86,181-198`), and the policy/G requirements in
`Requirements.GTerms` and `PolicyPreference.Valid`
(`Requirements.lean:102-157`).  Those definitions do not mention missions,
Giraffe, futon1b, Agency or operator turns.  The current Clojure production
composition does.

## 2. Calling `outer-select/select` from supplied data

The call shape is simply:

```clojure
(outer-select/select makeup state observation)
```

The smallest examples are `base-makeup`, `base-state` and `base-observation`
in `test/futon2/aif/outer_select_test.clj:61-86`, used directly from line 88
onward.  `makeup` supplies cascades and may supply `:r1-of`; `state` supplies
learned A/E receipts; `observation` supplies field, facts, focus/relation and
exclusions.

This is not a no-I/O production call.  `select` canonicalises a filesystem
library root and calls `outer-menu/construct` (`outer_select.clj:867-873`).
Its unit namespace installs `with-fixture-constructor`
(`outer_select_test.clj:13`), which redefines `menu/construct` and binds an R1
answer (`outer_menu_fixture.clj:19-45`).  Therefore there is a pure-value
**test harness**, but no public injected-menu argument and no production test
which proves `select` needs no FUTON files.  The targeted namespace was run as
`clojure -M:test -n futon2.aif.outer-select-test`; its registry subsequently
reported the closure stale/not a warrant, so this discovery does not claim a
fresh warrant from that run.

## 3. Absent/unknown focus

`known-term-field` calls the supplied relation on every focus/target pair and
admits only `:focus`, `:associated` or `:useful-elsewhere`; every other result
becomes `{:reason :relation-unrecognised ...}` in `:excluded`
(`outer_select.clj:237-269`).  If none remain, `select` refuses
`:outer-score/no-admitted-tasks` (`outer_select.clj:893-898`).  This is where
an absent focus currently becomes exclusion.

Lean does **not** state the stronger rule “unknown relation means remove this
candidate before scoring.”  It does state related but narrower facts:

* `Requirements.Q7` requires the selected path's `pickRelation` to be observed
  (`Requirements.lean:492-513`); `relationUnknown` and
  `relation_unknown_not_Q7` show an unknown selected relation is not Q7
  (`Requirements.lean:1201-1206,1277-1280`).
* `R15StrategicTarget.outcomeClass` leaves an unrecognised relation unscored
  (`R15StrategicTarget.lean:17-21,89-96`).
* `OuterFactorizedPreference.unknown_incomparable` proves that unknown is not
  preferred in either direction (`OuterFactorizedPreference.lean:91-94`).

Thus “a conforming selected receipt has a known relation” is specified;
“drop every unknown candidate and refuse if that empties the field” is the
current Clojure implementation.  Joe's “we don't know and move on” direction
therefore raises a specification decision; this packet makes none.

## 4. The existing `AifAdapter`

`AifAdapter` has only `select-pattern [adapter state context]` and
`update-beliefs [adapter state observation]`; `engine/step!` merely calls those
two around an atom (`adapter.clj:1-10`; `engine.clj:1-19`).  Repository uses
are confined to the older adapters and their tests.  The live outer-selection
and full-loop namespaces do not implement or call the protocol.

It is too weak to describe an honest text-adventure generative model: it does
not expose A likelihoods, B transitions, C preferences, D initial beliefs, E
habits, policy trajectories, F, G, beta/gamma, or posterior receipts.  `ants`
and `futon5_mca` are explicit empty stubs (`adapters/ants.clj:1-18` and
`adapters/futon5_mca.clj:1-18`); `fulab` selects from precomputed candidates
and updates evidence counts (`adapters/fulab.clj:260-340`); and
`interest_network` reads FUTON HTTP data (`adapters/interest_network.clj:18-74`).
Conversely, `outer-select/select` asks for much more, but in mission/cascade
terms.  Neither interface is the desired game seam.

## 5. Smallest honest game demonstration

For a text adventure whose game is the independent judge, the outside runner
must supply real, current values rather than a prepared winning transcript:

1. hidden-state support S and initial distribution D;
2. observations O returned by the game (including its score/status);
3. currently legal actions and finite candidate policies;
4. A, the observation likelihood for states;
5. B, action-conditioned transitions, or real experience plus an explicit
   learning rule;
6. C, preferences over independently judged outcomes;
7. E, the policy prior/habit (uniform is legitimate only when declared as the
   actual prior), and the beta prior.

The reusable loop can call `exact-belief-core/condition-predicted`,
`policy-free-energy/f-pi-for-candidate` (when its Gaussian observation model
fits), `policy-precision/converge-beta`, `task-posterior/posterior`, and
`task-posterior/action`.  It should return the chosen action **and** the
auditable per-policy A/B rollout, predicted observations, F, G, E, beta,
gamma and pi; the game executes the action and returns the next observation.

Three pieces do not yet exist as a domain-neutral Clojure boundary: (a) a
generic B push and multi-step policy rollout, (b) categorical expected free
energy G from arbitrary game A/B/C rather than WM cascades, and (c) a unified
A/B/D/E learning/receipt loop.  The Lean definitions constrain those pieces,
but `selection-canonical-g` is not a substitute: encoding only hand-selected
game situations as cascades would be a façade, not evidence that the game
runner drives the general engine.

> **Correction (Joe, 2026-12-21).** The warning above is too strong. Making
> `selection-canonical-g` reusable, so that an adopter's adapter can supply its
> own situations, is not a façade: which situations are supplied is the
> adapter's business. What would be a façade is a *claim*: presenting one
> hand-chosen example as evidence of general application. Reuse of
> `selection-canonical-g` stays on the table alongside a new categorical G.

## 6. Work in progress and conclusions at risk

Recent `outer_select.clj` commits (seven days) are:

* `ee0bc805c` — Replay pinned likelihood through trial actions;
* `c464369f7` — register learned selection dependencies for live reload;
* `4cb73bf21` — wire learned A into outer selection;
* `3690a2e51` — retain the live task posterior.

They affect the A/F/posterior state integration described above, not the
filesystem menu/R1 boundary.

The War Machine specification has 84 commits in the same interval.  The
current tip series is especially relevant: `c975c3eee3` (first-slice lifecycle
AIF model), `d05566d44b` (generic posterior), `a8c6724` (generic EFE boundary),
`204d4aeb15` (independent-judge property), `721a7633b6` (live-field
conformance), `ca4e4786dd` through `c6e150e7a6` (ruled lifecycle clauses), and
today's `f3e4eea508`, `c92b9dc5e7`, `0c0e159563`, `450705f725` and
`8652cc38e0` (current lifecycle rule and removal of legacy adapter bridges).
The authoritative complete list is produced by:

```sh
git -C ../mathlib4 log --since=7.days --oneline -- DarkTower/WarMachine
```

At inspection time the only uncommitted path in that repository was unrelated
`DarkTower/BusinessModels/CooperativeCascade.lean`; the noted codex-67 work is
landing as commits rather than an inspectable WarMachine diff.  The lifecycle
model, unknown-relation interpretation, and the proposed generic seam are
therefore the findings most likely to change.  The source-level finding that
today's `outer-select/select` constructs a FUTON menu and R1 admission remains
directly observable at the cited lines.
