# First-model carrier and observation contract v1

Status: executable specification fixture; no runtime producer is claimed.

## Preserved unit

The unit crossing from a verified run into the first per-kind model is one
ordered masked observation over four likelihood kinds:

```clojure
[:lower/eased-tension
 :task/completion-station
 :task/relevance
 :task/ready-gain]
```

Completion and station are one joint kind. They remain named projections for
reporting and preferences, but they are not multiplied as independent
likelihoods. This preserves `TaskModelContract.CompletionStation` and
`MD-JOINT-COMPLETION-STATION`.

## Interface signature

### Input ports

| Name | Type | Source | Description |
|---|---|---|---|
| `lower-vocabulary` | finite ordered vector of keywords | linked lower model | outcome order of the lower stopped estimate |
| `lower-estimate` | nonnegative real vector plus received mask | pinned lower run | linked, possibly spread-out observation |
| `run-ending` | verified completion/classification receipt | existing run records and adapter | completion, relevance, ready gain, stop status |
| `incident` | `IncidentEvidence/v1` | stopped/abstained run | station, failure kind, readable report pin |
| `content-pins` | `ContentPin/v1` | source artifact store | path and sha256 for each large source artifact |

### Output ports

| Name | Type | Consumer | Description |
|---|---|---|---|
| `masked-observation` | `KindsObservation/v1` | future `kinds.observe` and record producer | exact kind order, outcome orders, masks, and vectors |
| `projection` | `TaskOutcomeProjection/v1` | reporting and preference adapter | completion, station, relevance, and ready gain decoded from point vectors |
| `refusal` | `CarrierRefusal/v1` | census, incident output, and tests | named failing clause and data path |

### Composition constraint

The output is admitted only when its kind order and every outcome order match
the pinned model, every vector has the corresponding finite dimension, a
false mask has an all-zero vector, a true mask has a nonnegative vector, and
the cross-kind producer rules below hold. Content pins are checked before the
observation is constructed. Consumers must not replace a refusal with a
uniform distribution or another default.

## Finite carriers

The joint completion/station carrier mirrors the Lean product type rather
than removing invalid combinations:

```clojure
(for [completion [:stopped :completed]
      station [:no-jam :setup :selection :authoring :review :revision :close]]
  [completion station])
```

Observed points are restricted by the producer rules. Retaining the full
carrier makes the reduction explicit and leaves model support visible rather
than changing the type silently.

Relevance order is `[:pending :irrelevant :relevant]`; ready-gain order is
`[:none :one :several]`. The lower order is supplied and pinned by the lower
model.

## Mask and vector rules

- `received? false` requires every vector entry to be exactly zero.
- `received? true` requires every entry to be finite and nonnegative.
- A point vector has exactly one entry equal to one and all others zero.
- A spread vector is allowed, especially for `:lower/eased-tension`.
- No normalization is inferred: generic soft vectors are evidence weights,
  not necessarily probability distributions.

## Producer rules

At task close, completion/station and relevance are received point vectors.
Ready gain is either a received point or masked with the zero vector. Then:

- stopped implies a station other than `:no-jam` and relevance `:pending`;
- completed implies station `:no-jam` and relevance not `:pending`;
- stopped and abstained runs carry incident evidence;
- abstained incident evidence includes a readable report content pin;
- completed runs do not claim a jam station; and
- the lower kind is accepted only with its lower-model content pin.

## Executable fixtures

`first-model-carrier-fixtures-v1.edn` contains two valid observations:

1. completed/no-jam with a spread lower estimate and received ready gain;
2. stopped-at-selection with pending relevance, masked ready gain, and an
   incident report.

It also changes one fact at a time for these falsifiers:

- wrong kind order;
- false mask with nonzero vector;
- stop at `:no-jam`;
- completion at a jam station;
- stop with non-pending relevance;
- completion with pending relevance;
- abstention without a readable report pin; and
- malformed sha256 pin.

`check_first_model_carrier.clj` checks every case and emits a Hazel snapshot.
The room passes only when both positives are accepted and every falsifier is
refused by its expected clause.

## Declared reductions and residuals

- The first lower vocabulary in the fixture is synthetic. A live linked
  vector remains blocked until a lower producer supplies it.
- This contract checks carrier and producer semantics, not A/F/G, learning,
  precision, or stacked coupling.
- The station carrier is the seven-value Lean station vocabulary. The finite
  historical projection is specified and exercised in
  `SPEC-stage-projection-v1.md`; installing it in a runtime producer and
  classifying apparatus versus content failures remain producer tasks.
- Content bytes are not embedded; the fixture uses pins and does not claim the
  named paths currently exist.
