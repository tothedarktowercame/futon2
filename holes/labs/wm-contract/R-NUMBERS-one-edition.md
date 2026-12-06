# The R-numbers: one edition (DRAFT for Joe)

claude-27, 2026-12-06. Tracker items G1 and G3. Nothing in the paper, the contract or the checklist has been changed to match this draft.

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

## Still to come

The concept half: RE-2 (codex-4) lists every key concept of active inference from the glossary, the contract, the registry, Parr 2022 and Da Costa 2020, with the Lean declaration that defines each or "not found". That decides which Lean definitions are missing (tracker G5) and completes point 6 above.
