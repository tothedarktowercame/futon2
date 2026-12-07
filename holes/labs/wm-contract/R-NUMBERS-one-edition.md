# The R-numbers: one edition

claude-27, 2026-12-06. Tracker items G1 and G3. **Accepted by Joe 2026-12-07** ("I very much like your proposal"). My reading of what that settles: O1 the two-part form; O2 lettered parts under one number; O3 R20 stays in the R series; the census module `DarkTower/AIF/Terms.lean` is the home of the one definition per concept.

**Applied so far (2026-12-07 02:18Z):** changes 1, 3, 4, 5 and the second halves of change 2 (as part (a)/(b) of the requirement sentence) are in `p4ng/sec-catalog.tex` (p4ng `b090b6e`); the checklist's requirement pointers follow (all twenty R rows now have a requirement end). Not yet applied: glossary (6, 7), contract (8), registry plumbing (9), lettered rows in the checklist (10).

**Sources.** Contract: `futon2/docs/futon-aif-completeness.md` (R1–R19). Paper: `p4ng/sec-catalog.tex` (R1–R17, R20). Glossary: `p4ng/sec-glossary.tex`. Registry: `futon2/holes/labs/wm-contract/aif-equations.edn`. Side-by-side extraction: `~/storage/cascade-live/wm-conformance/pre-click-packets/RE-1-report.md` (codex-5).

**Caution about RE-1.** Its judgements (same / narrowed / different) hold up on my reading. Its "verbatim" quotations of the contract do not: six of seven I checked are paraphrases in quotation marks, and its R10 paper quotation is also a paraphrase. The contract sentences below were extracted by script from the first paragraph under each `### Rn` heading; the paper's wording I checked by machine against `sec-catalog.tex` (92 of 96 quoted parts found; the four misses are R10, replaced here from the source).

## The rule I propose for the edition

The two sources were doing different jobs under one number, which is how the meanings drifted:

- the **contract** says what active inference requires (a requirement on the model);
- the **paper** gives a design pattern: the way this system meets the requirement, and the trap it avoids.

One edition keeps both, in a fixed form per number:

> **Rn — title.** *Requirement:* one sentence, in the terms of the glossary, saying what active inference requires. *Pattern:* the paper's If / However / Then / Because, which must entail the requirement. *Lean:* the declaration that states the requirement.

Where the paper's pattern is narrower than the requirement (11 numbers), the requirement sentence is restored to full generality and the pattern stays as the implementation. Where the two are different requirements (R6, R8, R9, R12), both are kept as lettered parts, because each of the four pairs turns out to be two halves of one topic. Where one source lacks the number (R18, R19, R20), the other source gains it.

This keeps every R-number, which is what makes the Lean a model of all of active inference and not only of the parts the paper's patterns happened to stress.

## The edition

Glossary terms are the `\paragraph` titles of `sec-glossary.tex`. "Missing from pattern" is what the paper's wording does not require and the requirement does.

| R | Title | Requirement (one sentence) | Glossary terms | Judgement | Missing from the paper's pattern |
|---|---|---|---|---|---|
| R1 | Belief state | The agent keeps a belief distribution over hidden state, carried across steps, with both mean and precision explicit. | Belief state μ; Generative model | narrowed | that it is a distribution with explicit precision, not only a map of hypotheses |
| R2 | Observation vector | Every observation arrives as a named, normalised channel schema of fixed shape, the same in live and predicted operation. | Observation vector o | same | — |
| R3 | Belief update | The belief update is driven by prediction error per channel (a), weighted by precision (b), and reduces variational free energy (c), in one update step (d). | Prediction error ε; Precision Π; Variational free energy F | narrowed | that the update is stated as reducing F |
| R4 | Forward model | A pure forward model gives the next-state (and outcome) distribution from state and action, and the same model scores candidate actions before they are taken. | Predictive outcome distribution Q(o∣π); Observation model A | narrowed | that the output is a distribution (the pattern stresses the shared kernel) |
| R5 | Expected free energy | Candidates are scored by expected free energy with at least risk and ambiguity, each computed from the forward model and reported separately; any engineering term is named and kept outside that core. | Expected free energy G; Risk; Ambiguity; Model uncertainty and EIG | same | — |
| R6 | Policies and their selection | (a) The set of policies considered is constructed, bounded, and each inclusion or exclusion has a stated reason. (b) A policy is selected by `P(π) ∝ exp(−G(π)/τ)`, sampled or argmax as a stated mode, with abstention when the scores cannot discriminate. | Policy π; Control states U and the policy vocabulary; Softmax and controller calibration | different | the paper has (a) only; (b) is the contract's |
| R7 | Precision | Each evidence channel has an explicit precision, applied wherever error, scoring or gating uses that channel, and updated from that channel's prediction-error history. | Precision Π | narrowed | the update from error history |
| R8 | Free energy and the trace | (a) Variational free energy F (present-fit mismatch) is computed from belief, observation and precision, and something named consumes it. (b) Each step writes a record sufficient to replay it: prior and posterior belief, observation, errors, candidates, each term of G, the choice, τ and F. | Variational free energy F | different | the paper has (a); (b) is the contract's and is the registry's `TRACE` node |
| R9 | Validation | (a) The implementation has named, quantitative validation properties: at least belief variance shrinks under informative evidence, F falls on average, G responds to stress in both terms, and abstention fires under high uncertainty. (b) A verdict moves only on evidence its maker did not produce. | No self-certification | different | the paper has (b); (a) is the contract's |
| R10 | Live operation | The loop runs on a schedule without an operator, persists a queryable trace, and counts as live only when a step changed authoritative state; a step that could only do nothing is recorded as such. | — (no glossary entry) | narrowed | persistence of the trace to a queryable store |
| R11 | Composition of agents | When several active-inference agents act on shared state, a coordination layer makes their actions compose: shared consumables are conserved at every level and conflicts are resolved explicitly. | — (no glossary entry) | narrowed | composition in general (the pattern covers the shared budget) |
| R12 | The slower loop | (a) A second, slower loop treats the inner loop's hyperparameters (preference priors, learning rates, weights in G) as hidden state and infers them. (b) Its evidence keeps two layers apart: the model against its own later scores, which never counts as evidence of value, and the model against outcomes it did not produce, which alone does. | Softmax and controller calibration | different | the paper has (b); (a) is the contract's |
| R13 | Temporal depth of policies | G is evaluated over multi-step policies by a sum over a forward-model rollout, with a witness that a multi-step policy beats the greedy one-step choice where they differ. | Policy π; Pattern language / cascade | same | — |
| R14 | Precision over policies | The agent carries a precision γ (temperature τ = 1/γ) over policies that sets how sharply it commits to the best one, and γ is inferred from outcomes. | Softmax and controller calibration | narrowed | that γ is inferred from outcomes (the pattern couples the dial to diagnostic signals) |
| R15 | Hierarchy | Generative models are nested across timescales: the upper level's state is a prior for the lower, the lower's witnessed outcomes are evidence for the upper, and longer policies use their own named discount. | Strategic mission selection | narrowed | nested generative models as such, and beliefs about future beliefs |
| R16 | Closed loop | The loop observe, infer, select, act, observe is closed: acting changes something outside the model, a typed witness of that change is written there, and that witness enters the next belief. | — (no glossary entry) | narrowed (paper is stronger) | — |
| R17 | Structure learning | The model's structure can change on evidence: latent causes, policies or action classes are added or retired; reduction is by Bayesian model reduction over accumulated counts with a stated evidence threshold. | Bayesian Model Reduction; Dirichlet concentration parameters; Log multivariate beta and ΔF; Bayes factor threshold | narrowed | adding structure (the pattern covers reduction only) |
| R18 | Faithfulness of the quantities | Every quantity named after an active-inference construct is computed from the corresponding terms of the generative model, or carries a stated badge saying how it departs. | — (no glossary entry) | contract only | not in the paper |
| R19 | Prior preferences | Preferences are a distribution C over outcomes, set from the agent's goals, and risk is the divergence of a policy's predicted outcomes from C. | Preference distribution C; Risk | contract only | not in the paper's catalogue (the glossary has C) |
| R20 | Interoception | The machine's own run is observed at its phase boundaries by invariant tripwires, with a measured coverage and a stated blind-spot map; a tripped wire stops the run and records why. | — (no glossary entry) | paper only | not in the contract |

## What would change, if you accept this

**In the paper's catalogue (`sec-catalog.tex`).**
1. Each `\paragraph{… (Rn).}` gains a first sentence, "Requirement:", with the wording above. The If / However / Then / Because stays.
2. R6, R8, R9, R12 gain their second part as a short paragraph: softmax selection with abstention (R6b), the replayable step record (R8b), the named validation properties (R9a), the slower loop that infers hyperparameters (R12a).
3. New paragraphs for R18 and R19.
4. The summary table's title for R8 still reads "Present-Fit Mismatch as a Per-Tick Scalar"; the paragraph says "as a Consumed Quantity". One of them changes.
5. R14's title returns to a form that names the concept ("Precision over policies: the commitment temperature").

**In the glossary (`sec-glossary.tex`).**
6. Entries are missing for terms the requirements use: policy precision γ (R14 has only "Softmax and controller calibration"), transition model B and initial-state prior D (the glossary has A, C and E), hyperparameters (R12a), hierarchy / nested model (R15), closed loop / actuation witness (R16), interoception (R20), trace (R8b), abstention (R6b). RE-2 will say which of these the Lean already defines.
7. Each glossary entry names the R-number(s) that use it.

**In the contract (`futon-aif-completeness.md`).**
8. It gains R20, and its R6, R8, R9, R12 gain the paper's half. After that the contract and the paper carry the same twenty requirement sentences, and the contract's status columns can be regenerated from the checklist.

**In the registry and checklist.**
9. `:plumbing` loses its meaning as "no equation, so nothing to align": R9a, R12a and R15 have mathematical content. Each plumbing node gets either a defined symbol or the statement that its requirement is a property of the run, with the Lean that states that property.
10. The checklist's rows take these titles, and lettered parts become separate rows (24 requirement rows).

## Open points for Joe

- **O1.** Is the two-part form (requirement sentence + pattern) the edition you want, or should the paper's wording simply win where they differ?
- **O2.** R6, R8, R9, R12 as lettered parts under one number, as above, or new numbers for the second halves?
- **O3.** R20 in the contract: it is a requirement on this machine's assurance more than on active inference. Keep it in the R series, or mark it as the one non-AIF member?

## The concept half: is every key concept of active inference defined in the Lean? (added 04:31Z)

Source: `~/storage/cascade-live/wm-conformance/pre-click-packets/RE-2-report.md` (codex-4, read-only). It merged the glossary's entries, the contract's canonical decomposition, the 55 symbols the equation registry defines, and the quantities of Parr, Pezzulo & Friston 2022 and Da Costa et al. 2020 into 51 concepts, and searched all of `mathlib4/DarkTower/` for a defining declaration of each.

**Its counts:** 45 defined, 1 only stated about, 2 only parameters, 3 not found.

**My check of five rows.** Two "defined" rows are as reported (`DarkTower.AIF.likelihood`, `PolicyPrecision.policyPrecision`). The "competing" row for ambiguity is right: four `def ambiguity` in four modules. Of the two "not found" rows I searched myself, one is wrong: learning of the transition model B does exist, as `PatternTheta` (its header cites Da Costa 2020 Appendix A.1 "Learning B and D"; Beta counts per pattern, `thetaOf`). The other, learning of the initial-state prior D, I also did not find.

**Corrected reading.**

| | concepts |
|---|---|
| no Lean definition | learning of the initial-state prior D by counts |
| not a gap | "the Active Inference framework" as one object (framing, not a quantity); hidden state and the realised observation (type parameters and inputs by design) |
| only stated about, no carrier | faithfulness of the quantities (R18) |
| defined, but several competing definitions | 22 of the 51 (list in RE-2 under "Concepts with competing definitions") |

RE-2's list came from the model side (glossary, matrices, equations). The requirement sentences above use some terms it did not include; I searched declaration names for those:

| term (requirement) | found by name |
|---|---|
| abstention (R6b) | yes (`abstains`, `selectionAbstainsWithWork`, …, 5 files) |
| step record / trace (R8b) | yes (`JointStepRecord`, `machineStepRecord`) |
| no self-certification (R9b) | yes (`independenceVerdict` and its soundness) |
| named validation properties (R9a) | no: nothing states that variance shrinks, F falls, or G responds to stress, as properties of the model |
| inference of hyperparameters by a slower loop (R12a) | no declaration by that name; habit accumulation (`Habit.accumulate`) is the nearest |
| tripwires (R20) | none by that name; the R20 modules exist under other names (7 on the checklist row), unread against this requirement |
| shared budget (R11) | yes by name (11 files), unread |
| scheduled step that does nothing (R10) | yes by name (`noOpTick`), unread |

A name search shows a declaration exists, not that it states the requirement.

**What this says about "the Lean is complete".** Coverage is close: of the model-side concepts, one has no definition. The larger gap is the opposite of a missing definition: 22 concepts have two to four definitions each (for example four for ambiguity, several for G, for the policy, for C), and nothing says which one is the definition and how the others relate to it. A reader cannot point at "the" Lean definition of expected free energy.

There is already a module commissioned for exactly this: `DarkTower/AIF/Terms.lean`, "AIF term census — declared formalism and fundamental terms" (Joe, 2026-09-18: "we need to declare that here and now, and then the implementation in Clojure will be mapped to that"). It declares finite discrete active inference as the formalism and says a term absent from it is a finding. It was last changed on 2026-09-18, before the cascade-era Lean (novelty, the want-based G′, the co-application transition), so those are outside it.

**Proposed Lean work (tracker G5).**
1. Bring the census module up to date so that each of the 51 concepts has exactly one entry there: either its definition, or the name of the one declaration that is its definition.
2. For each of the 22 concepts with competing definitions: pick the census entry, and for every other definition either prove it equal to (or a stated special case of) the census one, or mark the module as about an old path.
3. Define learning of D by counts (Da Costa 2020, Appendix A.1), or record in the census that this machine fixes D and why.
4. State the R9a properties as theorems about the census definitions where they are true, and say plainly where one is not a theorem (F falling "on average" is a property of runs).
5. R12a: state what the slower loop infers and from what, against the literature on hyperpriors, or record that the machine does not do this.
6. R18 gets its carrier from the checklist: a quantity is faithful when its row's Clojure agrees in value with the census definition.

## Still to come

Point 6 above (glossary entries to add) can now be completed from the two tables in the concept half. Each proposed Lean item needs its literature passage located before any Lean is written.
