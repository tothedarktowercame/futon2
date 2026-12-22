# R8 present-fit mismatch reader (Notice-room iteration 4)

Smallest executable child room for the `R8 Present-fit mismatch` gap. It
reads the **real newest Giraffe priority run** (its content-addressed
object store) and the cascade-live mutations evidence, and emits typed
per-item mismatch records with provenance. It does **not** claim R8 or
F-pi closed: the last LOOK position is the typed unresolved state
`"f-pi-join-absent: not a claim that R8 is closed"`, and the parent
Notice room keeps R8 open.

## What is measured

- **Inputs:** newest run under `~/code/storage/giraffe`
  (`20261130T205819.481Z-95684a09`, as-of 2026-11-30) — `input.edn` →
  object refs → 576 item bodies from `objects.sqlite` (read-only);
  `~/storage/cascade-live/mutations.edn`; and the Lean sources for the
  F-pi position.
- **Per-item mismatch records** (`r8-mismatch-state/observations.jsonl`),
  one typed `r8-mismatch/observation` per mismatch item plus the fresh
  control: item id, pinned sha256-16, live sha256-16, mtime, the item's
  own threshold (`**Date:**` + `**Timebox:** N weeks` with the computed
  expiry), and a typed verdict (`present-fit-mismatch:<kinds>` or
  `no-mismatch-found`).
- **Mismatch kinds, all real evidence:** the run's own stale markers
  (body-closeout quotes, timebox-expired with date/weeks/expired-on),
  the run's status contradictions, and source drift measured live at
  click time (pinned sha vs current file sha — Giraffe's own rule leaves
  a digest-mismatched source unmarked, so this is recomputed here).
- **F-pi measured live:** the declaration `prefixF` exists
  (`Proof2/PrefixFreeEnergyAtMachine.lean:170`) but the receiving
  belief-update modules (`Proof2/BeliefStepAtMachine.lean`,
  `LaplaceBeliefUpdate.lean`) do not import it → join absent, agreeing
  with `aif-lean-dag.edn` (`:from :R8 :to :R3 :class :absent`).
- **minus40:** queried live and read-only through `minus40_room_observe.py`
  (terms `giraffe`, `stale`); the certificate records the index time and
  store-checked count, and cites the returned stable memory ids
  returned memory ids cited in the certificate
  (`closed-item-staleness-is-not-a-problem`,
  `giraffe-readings-stay-current-automatically`,
  `giraffe-canonical-corpus-stale-20261031`). Nothing asserted to any
  memory store, no store created or simulated.
- **Resources actually spent (not invented):** 576 items scanned, 576
  files hashed, 14,558,010 bytes hashed, 175 mutation lines parsed.

## Run it

```sh
cd /home/joe/hazel/demo
python3 r8_mismatch_observe.py > /tmp/r8-room.hz 2>/tmp/r8-cert.json
cd /home/joe/hazel
OPAMSWITCH=hazel-5.2 opam exec -- ./hazel headless-session \
  /tmp/r8-room.hz demo/r8-mismatch-look.ndjson
```

Seen 2026-11-30 (run `20261130T205819.481Z-95684a09`):

```
LOOK: (7, 175, true, false, false, "f-pi-join-absent: not a claim that R8 is closed")
```

Positions: stale count (7: 4 body-closeout markers, 3 status
contradictions, 0 source drift — all 576 pinned shas still match);
mutation records (175, newest 2026-11-30T20:55Z, 44 that day); F-pi
declaration present (true, measured); F-pi join present (false,
measured — absent); fresh-item negative control (false = not counted
stale); typed unresolved state.

## Negative control

A named fresh fixture, `:M-capability-levels`, must exist and must NOT be
counted stale. It is selected by identity before its verdict is inspected,
not chosen from the classifier's own fresh output. If it is absent or lands
in the mismatch set, the script exits 1 before any Hazel model is printed.
The room's rule
`stale_requires_mismatch_evidence` encodes the same discipline.

## Artifacts

- `r8_mismatch_observe.py` — executable reader (read-only except its own
  `r8-mismatch-state/`).
- `r8-mismatch-room.hz` — fixture model (regenerate with the script).
- `r8-mismatch-look.ndjson` — LOOK + snapshot ops.
- `r8-mismatch-state/observations.jsonl` — typed per-item records
  (mismatches + fresh control) with run id and as-of provenance.
