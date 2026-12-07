# The AIF term census: which declaration is the definition of each concept

claude-27, 2026-12-07 03:31Z. Tracker items G5a and G5b. Joe, 2026-12-07: "please sort out the remaining concepts".

The census lives in mathlib4 `DarkTower/AIF/`: `Terms.lean` (2026-09-18) and, added in this work, `TermsCascade.lean`, `TermsIdentified.lean`, `TermsRemaining.lean`. Concept numbers are those of `RE-2-report.md`; candidate tables are in `G5a-1-report.md` (both under `~/storage/cascade-live/wm-conformance/pre-click-packets/`).

## Count

| | concepts |
|---|---:|
| entry in `Terms.lean` and its delegates before this work | 22 |
| added in `TermsCascade.lean` (novelty, learning of B, want term) | 3 |
| added in `TermsIdentified.lean` | 8 |
| added in `TermsRemaining.lean` | 9 |
| left as parameters by stated decision (state space, outcome space, action, realised observation) | 4 |
| still without an entry (batch G5a-3 in progress: machine depth, ranked cost, interpretation / rates / population, scan family, policy inputs from history) | 5 |
| total | 51 |

## Decisions for the 22 concepts that had competing definitions

"Seat" means codex-4's recommendation in `G5a-1-report.md`, which I adopted unless stated. A decision names the census entry. It does not yet prove how the other candidates relate to it; that is the remaining work, listed below.

| concept | census entry | note |
|---|---|---|
| generative model | `PolicyRollout.ForwardModel` for A, B, D; `AIF.GenerativeModel` bundles it with C and E | bundle is new (mine) |
| belief state | `AIF.Belief` = `R1ThreeAxes.Belief` | seat; channel, token and slow beliefs are other grains |
| observation model A | `AIF.likelihood` | seat |
| transition model B | `AIF.transition`; cascade instance `AIF.coApplicationTransition` | seat |
| preferences C | `AIF.Preference` | seat |
| habit E | `AIF.Habit` (weights, not normalised) | seat |
| policy | `AIF.Policy U T` = a sequence of T actions; cascade grain `AIF.CascadePolicy` | differs from seat, who chose the cascade-grain structure: the formalism's policy is what `expectedFreeEnergy` takes |
| predictive outcome distribution | `PolicyRollout.predictedOutcome` | seat |
| belief update | `AIF.exactBeliefUpdate` | seat |
| precision | three entries, three quantities: `AIF.ChannelPrecision` (Π), `temperedLikelihood` (ζ), `PolicyPrecision.policyPrecision` (γ) | seat proposed the split |
| variational free energy F | `AIF.variationalFreeEnergy` | seat |
| expected free energy G | `AIF.expectedFreeEnergy` (Da Costa 2020 eq. 42); `AIF.wantTerm` marks G′ as a named variant | seat |
| risk | `PolicyHorizon.stepRisk` | seat |
| ambiguity | `PolicyHorizon.stepAmbiguity` | seat; a census alias is not yet written |
| novelty | `AIF.parameterNovelty` | seat |
| policy posterior | both laws in `AIF/Selection.lean` stay | seat |
| hierarchy | `AIF.TwoLevelModel` (new, Da Costa 2020 App. A.4) | seat found neither candidate general; the two existing ones are not yet shown to be instances |
| Dirichlet concentrations | `DirichletLearning.DirichletParams` | seat |
| Bayesian model reduction | `ModelReduction.modelReductionDecision` | seat |
| pattern, cascade | `AIF.Pattern`, `AIF.Cascade` | seat |
| preference schedules | `AIF.Preference`; adapters from token, class and mission schedules owed | seat |
| registry `rates` | two quantities under one name; both get entries in G5a-3, and the registry symbol is to be split | seat |

## What is not done (G5b proper)

For each concept above with other candidates still in the tree, one of: a theorem that the other candidate equals the census entry or is a stated special case; or a header line marking the other module as about an old path. None of these has been written in this pass. Order: ambiguity (4 candidates) and risk (3), because the click's score uses both; then G, the policy grains, C.

## What I did not verify

I adopted twenty of the seat's recommendations on its tables (signatures machine-checked verbatim; citations as the modules state them) without reading each candidate's body against the literature. The entries in `TermsRemaining.lean` I wrote from passages I located and read: Da Costa 2020 eq. (27) and (33), Appendix A.4, the notation table; Buckley 2017 eq. (46) via the carrier's header.
