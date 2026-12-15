# Runtime boundary receipts v1

Status: executable specification. These receipts describe what a future
runtime must produce; the fixtures do not claim that it does so today.

## Preserved units

### Lower producer

The unit crossing upward is a checked stopped estimate, not an arbitrary
vector. It preserves the lower run identity, model and record pins, finite
outcome order, mask and vector, stop, temperature, and the checker receipt
which certified the estimate. Agreement requires all pins and dimensions and
forbids a false mask with nonzero evidence.

### Incident output

The unit crossing to a human-readable surface preserves the stopped run,
failure kind, runtime stage, projected task station, source record, and report
bytes. A readable report must expose station, cause, what is needed from
outside, and paths to evidence. Agreement requires the stage/station equality
and both source and report pins.

### Adapter installation

The unit crossing from a pure adapter to live observation consumption
preserves adapter code identity, run identity, input and output digests, the
consumer identity, and a test receipt. Agreement requires that the consumer
records the same run and exact output digest exactly once. Merely having the
adapter namespace on the classpath does not satisfy this receipt.

## Executable trace

`runtime-boundary-fixtures-v1.edn` contains one abstract conforming trace and
eight one-fact falsifiers. The conforming trace witnesses mutual consistency;
it is not runtime evidence. The falsifiers catch:

- a lower estimate without its checker receipt;
- a masked lower kind whose vector was defaulted rather than zero;
- incident stage/station disagreement;
- an incident report missing its outside-clearance section;
- consumption under another run identity;
- consumption of another observation digest;
- duplicate consumption; and
- installation without an executable test receipt.

`check_runtime_boundaries.clj` evaluates these clauses and generates
`wm-runtime-boundaries-v1.hz`. The Hazel room reports inhabitation separately
for all three contracts and closes only when the positive and every adversary
behave as specified.

## Declared reductions and residuals

- Pins are shape-checked in this abstract trace; prospective runtime tests
  must recompute them from bytes as the run-to-carrier adapter already does.
- The lower checker receipt is opaque here. Its own checker must certify the
  smoothed-at-stop estimate against the lower record.
- Readability is reduced to four required report sections plus a content pin;
  prose quality remains reviewable evidence, not a Boolean theorem.
- Installation identity is reduced to a prospective test receipt and exact
  consumption equality. Deployment, process restart, and operator inspection
  require their own measured receipts.
- No accepted witness or greenlight is created by this specification.
