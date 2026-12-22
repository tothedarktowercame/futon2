# R2 read-back witness (Notice-room iteration 2)

Bounded repair for the `R2 Structured observation` gap on the Cascade Live
Notice step. It does **not** claim R2 is closed, and it changes no
published completion marker: the page's R2 card still says *Partly*, and
the fifth room position is the typed unresolved state
`"read-back-lag-open: not a claim that R2 is closed"`.

Adapted from the smallest existing path: the WM tick reader
`~/notes/claude-5/cascade-live/observable/sources.py::ticks()` — same
input directory (`/home/joe/code/futon2/data/wm-runs`) and the same
filename grammar (main `tick-run-record-YYYY-MM-DD…​.edn` records; the
`.learning.edn` projections are excluded exactly as that regex excludes
them). One such record is one **act** of the War Machine (a click's route
ledger entry). An act is **read back** only when an observation record in
the witness's own state names it — nothing else counts.

Watermark semantics: each run records the newest act it knows
(`cursor.json`, with sha256/size/mtime). Only acts strictly newer than the
cursor's newest act are read back (at most 25 per run, newest first), so a
run with no new acts reads nothing, and repeat runs do not creep through
the backlog.

## Run it

```sh
cd /home/joe/hazel/demo
python3 r2_readback_observe.py > /tmp/r2-room.hz 2>/tmp/r2-cert.json
cd /home/joe/hazel
OPAMSWITCH=hazel-5.2 opam exec -- ./hazel headless-session \
  /tmp/r2-room.hz demo/r2-readback-look.ndjson
```

The script prints the Hazel model to stdout and a JSON certificate to
stderr. Seen on first run, 2026-11-30:

```
acts-total 316, acts-read-back 25, acts-unread 291, read-this-run 25
negative-control: read-with-observation true, read-without false,
                  silently-counted false, synthetic-act-unread true
Hazel LOOK: (true, false, true, 291,
             "read-back-lag-open: not a claim that R2 is closed")
```

Tuple positions: partition holds (read + unread == total); an unobserved
act is not read back; a never-observed synthetic act is unread; the
explicit unread count; the typed unresolved state.

## Artifacts

- `r2_readback_observe.py` — the executable witness/adapter. Read-only
  everywhere except `r2-readback-state/` (its own state).
- `r2-readback-state/observations.jsonl` — one typed
  `r2-readback/observation` record per run: run time, input root,
  watermark it started from, the act refs read back, and per-act
  provenance (date, sha256-16, size, mtime).
- `r2-readback-state/cursor.json` — the watermark.
- `r2-readback-room.hz` — fixture model (regenerate with the script).
- `r2-readback-look.ndjson` — LOOK + snapshot ops.

## Negative controls

1. In every run the script recomputes the read set with the control act's
   observations removed and asserts it becomes unread and the count drops
   by exactly one — no silent retention. A failure exits non-zero before
   any Hazel model is printed.
2. A synthetic never-observed act ref must be unread.
3. External: `cp -r r2-readback-state /tmp/neg && : > /tmp/neg/observations.jsonl`
   then `python3 r2_readback_observe.py --state-dir /tmp/neg` —
   `acts-read-back` drops to 0 (the watermark does not silently keep
   unobserved acts counted) and the run exits 0.

The 291 unread acts are the honest measurement of the page's own claim
that "most acts are not read back".
