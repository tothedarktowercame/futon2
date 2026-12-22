# R19 mission-preference reader (Notice-room iteration 3)

Smallest executable child room for the `R19 Mission preference (C read at
click time)` gap. It reads a real target's pinned text **at click time**,
records its identity, extracts preference terms with a fixed cue table,
and measures live whether the receiving Lean declarations consume them.
It does **not** claim R19 or the C → R5 expected-free-energy join closed:
the last LOOK position is the typed unresolved join state
`"term-present-not-imported"` (measured from the Lean sources, agreeing
with `~/storage/cascade-live/lean-dag/aif-lean-dag.edn`), and the parent
Notice room keeps R19 open.

Target (real): `futon6/holes/M-reader-clear.md`, the clocked mission.
Receiving declarations (from the DAG): `machineOutcomeRisk`
(OutcomeRiskAtMachine.lean, binder C) and `localDelta` (TargetGrainG.lean,
binder U); source module `Proof2.MissionPreference`. Verified 2026-11-30:
neither receiving module imports it, so the join is half-made.

Extraction is classical, no model: C terms are lines matching a cue table
fixed **before** any target is read (MissionPreference.lean discipline 1);
U-t terms are the backtick-quoted names the text itself gives. Every term
carries its verbatim quote and line, so the reading certifies itself.

Finite resources actually spent (not invented): bytes read (34,533 on the
2026-11-30 run), lines scanned, and per-kind term caps (C ≤ 12, U-t ≤ 24 —
the U-t extraction hit its cap, which is reported, not hidden).

## Run it

```sh
cd /home/joe/hazel/demo
python3 r19_preference_observe.py > /tmp/r19-room.hz 2>/tmp/r19-cert.json
cd /home/joe/hazel
OPAMSWITCH=hazel-5.2 opam exec -- ./hazel headless-session \
  /tmp/r19-room.hz demo/r19-preference-look.ndjson
```

Seen 2026-11-30 (target sha256
`6923313…ef919`, 34,533 bytes):

```
LOOK: (true, true, 3, 24, false, false, false, "term-present-not-imported")
```

Positions: input recorded now; text identity (sha) recorded; C terms (3);
U-t terms (24, at cap); receiving declarations consume them (measured
false — the join is not made); negative control, absent target yields no
preference (false = not yielded); negative control, hash-mismatched text
yields no preference (false = not yielded); typed unresolved join state.

## Negative controls

```sh
python3 r19_preference_observe.py --target /nonexistent/md   # target-absent
python3 r19_preference_observe.py --expect-sha deadbeef      # hash-mismatch
python3 r19_preference_observe.py --expect-sha <real-sha>    # pinned pass
```

Absent → `input-recorded-now: false, no-preference-reason:
"target-absent"`, zero terms. Mismatched pin → `"hash-mismatch"`, zero
terms. If either ever silently yields a preference the script exits 1
before printing a model. Refusals are still persisted as typed records.

## Persistence and supersession

`r19-preference-state/observations.jsonl` holds one typed, domain-level
`r19-preference/observation` per run (target, sha256, terms, resources,
refusal reason). A new reading of the same target whose sha differs
carries `supersedes: {run-at, target-sha256}` naming the observation it
replaces (demonstrated with a temp copy amended between runs). The
reader does not write this evidence to minus40: agent memory and the
domain observation ledger are distinct. If a room needs related agent
memory, use `minus40_room_observe.py` to query the existing minus40 store
and record the returned memory IDs in that room's action certificate.

## Artifacts

- `r19_preference_observe.py` — executable reader (read-only except its
  own `r19-preference-state/`).
- `r19-preference-room.hz` — fixture model (regenerate with the script).
- `r19-preference-look.ndjson` — LOOK + snapshot ops.
- `r19-preference-state/observations.jsonl` — typed observations,
  refusals and supersession chain.
