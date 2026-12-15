# Verified run to first-model carrier adapter v1

Status: executable adapter specification over retained records. It is not a
runtime installation.

## Preserved crossing

The source unit is a verified run envelope: run identity, a sha256-pinned run
record, a verified ending receipt, and a sha256-pinned lower estimate. The
target unit is the ordered four-kind masked observation defined by
`SPEC-first-model-carrier-v1.md`.

The crossing preserves run identity and content pins; the lower outcome order,
mask, and vector; the joint completion/station point; relevance; ready gain;
and stopped incident evidence. Agreement holds only after every named source
artifact passes its hash check and every finite value maps without a default.

## Mapping

- `:focused` and `:related` are completed/no-jam/relevant.
- `:unrelated` is completed/no-jam/irrelevant.
- `:stop-the-line` is stopped at the station obtained from
  `stage-projection-v1.edn`, with pending relevance.
- `:observed-gain` maps to the ordered `[:none :one :several]` point.
- The linked lower estimate is copied without normalization after its pin and
  schema are checked.
- An `:abstained` failure is admitted only with a nonempty readable report
  whose bytes match its pin.

The completion/station vector uses the full 14-member product carrier. A
completed run selects `[:completed :no-jam]`; a stopped selection failure
selects `[:stopped :selection]`.

## Positive evidence and falsifiers

The positives use two retained records:

1. a completed unrelated run; and
2. an abstained selection run, augmented with a clearly labelled specification
   fixture for the readable report which the current runtime did not produce.

Both use the same synthetic pinned lower estimate. This proves that the
adapter contract is inhabitable, not that the live lower boundary exists.

The falsifiers independently remove the report, alter the record hash, remove
the ending, remove or alter the lower evidence, introduce an unknown ending,
and contradict a real failure-bearing record with a completed ending. Each is
refused by a named clause.

`check_run_to_carrier_adapter.clj` recomputes file hashes, reads the retained
run records, reads the lower fixture, constructs the carrier, and emits the
Hazel room `wm-run-to-carrier-adapter-v1.hz`.

## Declared reductions and residuals

- The ending map is treated as an already verified outer-state receipt. This
  adapter does not re-run the historical completion derivation.
- The lower estimate and abstention report are specification fixtures. They
  are not claimed as runtime products.
- Existing stopped records contain machine-readable failure facts but no
  readable incident-report artifact. The unaugmented abstained record is
  therefore a required refusal, not silently repaired evidence.
- Ready gain is a hard point in this first adapter. A future producer may mask
  it only under a separately specified absence rule.
- This contract does not install observation consumption, learning, replay, or
  stacked coupling. Those remain explicit build obligations.
