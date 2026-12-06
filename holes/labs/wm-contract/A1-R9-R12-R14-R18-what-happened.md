# What happened to R9, R12, R14 and R18 (tracker item A1)

claude-27, 2026-12-06 03:07Z. First pass: I read the contract, the paper's catalogue, file headers and the equation registry. I did not read the Clojure functions or the Lean statements against a click; where I say a namespace is "loaded by the runner" I mean it is in the require closure of `futon2.aif.full-loop-runner` (260 namespaces, counted by a script over `ns` forms), which is weaker than "a click calls it".

## Summary

None of the four vanished. Each has a definition and material in code or Lean. The checklist rows were thin for three different reasons:

- **R9 and R12 changed meaning** between the contract and the paper, and the equation registry declares both "plumbing" (a node that hosts no equation). That is why they are grey in Figure 6A. The checklist row was built from the registry, so it found no Lean and no Clojure, although both exist.
- **R14's row broke on two renames**: the paragraph's title and the function's name. The requirement, Lean and code all exist.
- **R18 is a criterion about the others**, never a paper pattern and never a registry node. It was audited once, on 2026-07-03, before the cascade click path existed.

## Per requirement

| | contract (`docs/futon-aif-completeness.md`) | paper catalogue (`p4ng/sec-catalog.tex`) | registry (`aif-equations.edn`) |
|---|---|---|---|
| R9 | Named validation properties: V-shrink, F-decrease, EFE-stress, Abstain-fires. Marked satisfied at v0.7 (2026-05-17). | "No Self-Certification": a verdict moves only on evidence its maker did not produce. | plumbing |
| R12 | Dual-loop: a slower loop infers the inner loop's hyperparameters. Marked satisfied (apparatus) 2026-05-21. | "Two-Layer Calibration": model-against-model consistency kept separate from comparison with witnessed outcomes. | plumbing |
| R14 | Precision over policies (the γ term). Marked satisfied v0.22 (2026-07-02), variance evidence open. | "selection gain as Commitment Temperature". The paragraph itself says the dial is connected only under the full-score selection law and is counterfactual otherwise. | node `:R14` defines `:tau` |
| R18 | Faithfulness of the quantities: every named quantity either derived from the canonical formula or badged. PARTIAL, audited 2026-07-03. | not in the catalogue | not a node |

### R9
- Two different requirements carry the number. The contract's (four named validation properties) survives as `test/futon2/aif/r9_named_validation_test.clj` (last changed 2026-09-17); it tests the older belief/EFE functions.
- The paper's (no self-certification) has Lean: `Holes.lean` (the P-R9 independence verdict and its soundness, around lines 1263–1375), `EvidenceFromTheProcess.lean`, `F11NonSelfCertifying.lean`, `R20IndependenceRowCorrespondence.lean`, and the independence row of `R20Certificate.lean` ("author is not reviewer").
- Clojure for the paper's meaning: not located in this pass. The paragraph names tags `:independent?`, `:measured`, `:settled`; no file under `src` contains `:independent?`.

### R12
- Two different requirements again. The contract's (dual loop) is `futon2.aif.intrinsic-values` (loaded by the runner; last changed 2026-07-19) and `scripts/wm_outer_loop.clj`.
- The paper's (two-layer calibration) has Lean in `EvidenceFromTheProcess.lean`, whose header names R12. Candidate Clojure: `calibration_cycle.clj`, `held_out_calibration.clj`, `calibration_admission.clj`. None of the three is loaded by the runner.

### R14
- The checklist looked for a paragraph titled "Commitment Temperature"; it is titled "selection gain as Commitment Temperature (R14)". Corrected in the checklist today; the paragraph now resolves.
- The checklist named `futon2.aif.policy/effective-temperature`, which does not exist. The temperature is computed in `futon2.aif.policy` (`:tau`, around line 626) with `futon2.aif.selection-gain` and `futon2.aif.policy-precision`; all three are loaded by the runner. Which function is the row's Clojure end needs a reading; not chosen here.
- Lean: `MachineTemperature.lean` (on the row), `MachineTemperatureWitness.lean`, `CommitmentTemperature.lean`, `GainChain.lean`, `Proof2/PolicyPosteriorAtMachine.lean`. `CommitmentTemperature`'s own header says that on the path it models, temperature changes the reported scores and not the selected action.
- Open fact to establish: whether the cascade click's ranking uses a temperature at all. The click ranks want term + ambiguity − novelty under `compare-at-horizon`; I have not seen τ enter it.

### R18
- `data/r18-badges.edn` (last changed 2026-09-01): 16 quantities, 0 derived from the canonical formula, 7 principled approximations, 9 analogical. It predates the cascade click path, so it badges quantities a click no longer ranks.
- What R18 asks for is what the checklist and the same-value checks now do per row: is the quantity the code computes the one the Lean states.

## Recommendations (for Joe to accept or change)

1. **R9**: keep the paper's meaning as the requirement. Row gets the Lean above; the Clojure end is the question "where does a click refuse evidence its own author produced" (runner, B-item if absent). Keep the contract's four properties as tests under their own name, not as R9.
2. **R12**: keep the paper's meaning. Row gets `EvidenceFromTheProcess`; the calibration namespaces are not loaded by the runner, so this is a B-item. The contract's dual loop is the outer selection loop's business and should be tracked there.
3. **R14**: keep. Row's requirement end is repaired; next is to establish whether the click's ranking uses a temperature, then choose the Clojure end.
4. **R18**: do not keep as a row with five ends. Record it as satisfied when every other row's quantity has a same-value check (tracker D1), and retire the 07-03 badge file as a dated record.
