# E-wm-spec-conformance-retract — what the War Machine no longer needs

Opened 2026-12-21 by claude-67 at Joe's direction: "How the machine relates to
data needs to be part of the spec and anything that is NOT needed should go
into E-wm-spec-conformance-retract for cleanup."

## Purpose

The specification being written in `E-wm-lifecycle-breadcrumbs.md` (Lean:
mathlib4 `DarkTower/WarMachine/Lifecycle*.lean`, `LiveField.lean`) is to say
which data the machine reads and writes. This file lists everything the
running machine or its repository carries that the specification does NOT
name, so it can be removed. An item enters here with: where it is, who reads
it (file:line), what the specification uses in its place or "nothing", and its
disposition (remove / keep as history / needs Joe).

Rule: nothing is removed on the strength of this list alone. Each removal is a
packet to the owner (futon2 `src` and `scripts`: codex-23), reviewed, with the
reader list checked at the time. A removal that leaves a reader is the façade
pattern in reverse.

## What the specification names today (2026-12-21)

- The live-field publication and the click's selected source
  (`LiveField.ClickRecord`, `RunsAgainstLiveField`).
- The mission reading, pinned by source and content hash.
- The lifecycle click facts: state before and after, action, observation with
  instrument, judge and evidence provenance, outcome, fuel and token costs,
  grounded commit.
- The generic run record and, for the count slice, its count tables.

Joe, 2026-12-21: the click record "may replace other evidence/data sources".

## Already retired

| Item | When | Note |
|---|---|---|
| `resources/wm/cascade-sources/` | 2026-12-20 | hand-declared targets; `holes/TN-wm-facade-live.md` |
| mathlib4 `SelectedWantCarrier.lean` | 2026-12-21 | no reader; `8652cc38e0` |
| old lifecycle instance predicates | 2026-12-21 | mathlib4 `0c0e159563`, `c92b9dc5e7` |
| `resources/wm/standing-authority/evidence/2a2a1488…fb73d8cf` | 2026-12-21 (Joe) | removed from Git by Joe: too large, thought outdated |

## Candidates, not yet classified

`resources/wm/` holds about 35 entries (482 MB, nearly all in
`standing-authority/`). None has been read against the specification yet. The
inventory of readers is discovery DR-1 (codex-23); its table is appended here.
