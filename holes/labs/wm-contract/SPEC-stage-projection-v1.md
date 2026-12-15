# Runtime stage to task station projection v1

Status: executable specification fixture; no runtime adapter is claimed.

The runtime has a larger stage vocabulary than the seven-value station carrier
in `TaskModelContract`. This contract makes the reduction explicit. It is not
permitted to infer a station from prose or to silently map an unknown stage.

## Interface signature

### Input

`RuntimeFailureStage/v1` is the keyword retained at `[:failure :stage]` in a
verified run record, together with the record path and sha256.

### Output

`TaskStationProjection/v1` is either:

```clojure
{:status :mapped :runtime-stage ... :task-station ...}
```

or a typed refusal `:stage/outside-trial` / `:stage/unmapped`.

### Composition constraint

The run-record hash is verified before reading the stage. A mapped station is
accepted only from the finite table in `stage-projection-v1.edn`. The adapter
does not decide whether a failure is apparatus or content evidence; that
requires failure kind and cause and is a later contract.

## Reduction

- initialization, source, readiness, and preflight stages map to `:setup`;
- selection-world, selection, and target reading map to `:selection`;
- occurrence authoring, construction, dispatch/wait, artifact binding, and
  build resolution map to `:authoring`;
- reviewer dispatch/wait and review-evidence correction map to `:review`;
- cascade resume and revision phases map to `:revision`;
- grounding, completion, QA, discovery close, and close map to `:close`;
- completed work uses `:no-jam` without consulting a failure stage; and
- `:parked` is outside the task trial and is refused, not mapped.

## Fixtures

Three real stopped records exercise selection, authoring, and review. Their
paths and hashes are pinned. A synthetic `:parked` case and an unknown keyword
are the falsifiers. `check_stage_projection.clj` additionally proves that each
of the 29 inventoried runner stages occurs in exactly one of the mapped or
outside sets.

## Declared residual

The station projection alone does not determine whether a stop should update
pattern learning. Wait, dispatch, build, and resume stages can be apparatus,
content, or mixed. That classification must read failure kind and cause.
