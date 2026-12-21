# Aligned Clojure build certificate v1

Status: specification fixture, not an implementation certificate.

This specification turns the first-build accounting rule into a finite
interface that Hazel can check. It does not claim that the aligned Clojure War
Machine has been implemented.

## Authorities

The fixed comparison boundary is:

- Lean AIF contracts at merged mathlib4 darktower `e7df099203`;
- `wm-defproject.clj` at futon2 `88c92d2ba`; and
- `aligned-clojure-build-codex23.md`, including its explicit residual.

Changing an authority creates a new denominator version. A checker cannot
silently follow the branch head and continue to issue the old certificate.

## Interface signature

### Input ports

| Name | Type | Source | Carries |
|---|---|---|---|
| `denominator` | `AlignedBuildDenominator/v1` EDN | frozen Lean, defproject, and build design | every obligation id, exactly one family, dependencies, and required evidence |
| `witness-map` | `AlignedBuildWitnessMap/v1` EDN | Clojure producers and checkers | producer, validator, positive fixture, falsifiers, artifact SHA, and receipt for each discharged obligation |
| `reductions` | `AlignedBuildReduction/v1` EDN | operator-reviewed design decisions | what is not preserved and the conditions under which agreement holds |
| `residuals` | `AlignedBuildResidual/v1` EDN | versioned first-build residual | consequence, guard, evidence needed, owner, and reopening condition |
| `evidence` | pinned receipts | build, test, replay, and runtime tools | measured results tied to exact source and artifact revisions |

### Output ports

| Name | Type | Consumer | Provides |
|---|---|---|---|
| `alignment-result` | `AlignedBuildAlignment/v1` | greenlight review and later Cascade Live | valid/invalid plus violations and per-family coverage |
| `residual-snapshot` | `AlignedBuildResidualSnapshot/v1` | greenlight review and later Cascade Live | exact accepted omissions and their active guards |
| `certificate` | `AlignedBuildCertificate/v1` | advisory/enactment gate | authority pins, denominator digest, witness digest, result, and residual digest |

### Composition constraint

The certificate is valid only when all inputs name the same denominator and
authority revisions. Every output is specified here, produced by a named
compiler, checked by Hazel with positive and adversarial fixtures, and consumed
without strengthening its claim. Until those producer and consumer modules
exist, this file and its Hazel room certify only the specification fixture.

## Denominator

The denominator is the disjoint union of exactly seven named families:

```text
F-model F-kinds F-trial F-stack F-roster F-record F-operation
```

Every obligation has a stable id and exactly one family. Evidence may satisfy
dependencies across families, but membership is unique. The complete v1
denominator is enumerated in `aligned-build-manifest-v1.edn`. Its present
states are an honest actual-side snapshot: the eight ruled deferrals are
residuals and every unimplemented first-build obligation is blocked.
`aligned-build-spec-fixture-v1.edn` is the smaller satisfiability fixture and
cannot be consumed as a greenlight certificate.

Each obligation has exactly one accounting state:

```text
discharged | reduced | residual | blocked
```

- `discharged` requires a producer, validator, positive fixture, relevant
  falsifiers, and pinned receipt.
- `reduced` additionally requires the preserved subset, lost property, and
  agreement condition.
- `residual` additionally requires observable consequence, active guard,
  evidence needed, owner, and reopening condition.
- `blocked` is required work without a valid discharge, reduction, or
  residual.

The pre-greenlight rule is:

```text
all seven families occur
and every denominator obligation occurs exactly once
and the four accounting sets are pairwise disjoint
and their union is the denominator
and blocked is empty
and every reduction and residual is fully declared
and every witness and receipt is pinned to the same authorities
and every required live-runtime gate has a prospective witness
```

The allowed conclusion is only:

> The first-build specification is aligned and completely accounted for
> relative to denominator F and residual snapshot R.

It is not a claim that the residual is empty or that empirical unknowns have
resolved. A live greenlight additionally requires every `:runtime-gates`
entry to be `:witnessed`; implementation accounting alone cannot imply that
the canonical click has installed the aligned entrypoint or its failure path.

## Hazel fixture

`~/hazel/demo/wm-aligned-build-manifest-v1.hz` contains one representative
obligation per family. Its conforming trace has a complete seven-family
partition, one state per obligation, no blocker, a guarded residual, and
matching authority pins.

It also checks five adversarial traces independently:

1. one family absent;
2. one obligation placed in two accounting states;
3. one blocker hidden behind otherwise passing evidence;
4. one residual without its guard; and
5. one witness pinned to the wrong authority revision.

The room's final tuple must report the conforming certificate `true`, every
adversary `false`, and `all_falsifiers_caught = true`.

`check_aligned_build_manifest.clj` validates the complete EDN denominator and
generates `~/hazel/demo/wm-aligned-build-current-v1.hz`. The generated room
reports schema validity, family and state counts, denominator accounting,
runtime-gate counts, and the current greenlight decision. The validator
self-tests missing-family,
duplicate-id, missing-dependency, unguarded-residual, and residual-state
falsifiers, plus absent and incomplete runtime-gate declarations, before it
emits a snapshot. A declared `:missing` runtime gate is valid bookkeeping but
forces greenlight false.

## Next specification step

The witness-map schema is `aligned-build-witness-map-v1.edn`. Each witness has
a stable id, one obligation reference or an explicit vector of obligation
references, phase, standing, preservation declaration,
and five typed ports: producer, validator, positive fixture, falsifiers, and
receipt. `breadcrumb` records reusable earlier behavior; `candidate` records a
prospective boundary with missing ports; only `accepted` may discharge an
obligation.

`check_aligned_build_witnesses.clj` verifies that witness ids are unique,
obligation references exist, accepted witnesses have all five ports, and no
denominator obligation is discharged without an accepted witness. Its
falsifiers cover duplicate witness ids, unknown obligations, an incomplete
witness relabelled accepted, and a status edited to discharged without an
accepted witness.

The denominator manifest deliberately does not copy those five evidence ports
into every obligation row. Its checker validates the finite partition and the
residual declarations; the witness-map checker validates discharge evidence.
`check_aligned_build_state.sh` always runs both, so neither half can greenlight
alone.

One executable producer may witness several denominator obligations when the
same positive and adversarial tests exercise them together. Such a witness
uses `:obligation/refs`; the validator expands it obligation by obligation,
checks every reference against the denominator, and counts each covered
obligation once. This avoids copying one receipt into several cosmetically
different entries while retaining total traceability.

The witness map records six phase-0 breadcrumbs and five phase-1 candidates.
Two candidates are the executable first-model carrier and joint outcome
contract; their two positives and eight falsifiers pass, while their missing
runtime producer and adapter remain explicit. The validator rejects both an
accepted witness missing a required port and one with all ports populated but
declared runtime work still missing. No candidate discharges an obligation.

The historical-stage-to-seven-station projection now covers all 29 inventoried
runner stages, checks three real pinned records, and refuses parked/unknown
stages. Next, specify a pure adapter from verified existing run records into
the carrier, with named completed, stopped, abstained, missing-evidence, and
tampered-pin fixtures; apparatus/content classification remains separate.
