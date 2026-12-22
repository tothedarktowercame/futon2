# holes/types — Hazel rooms and their evidence (data, not engine)

Rule (Joe, 2026-12-22): the Hazel fork (github.com/tothedarktowercame/hazel)
holds the engine only, meaning the headless session, the CLI and the launcher.
Rooms, breadcrumbs, benefits, right-action semantics and their observers,
recorded looks and state all live in the futon repo that owns their subject,
under `holes/types/<area>/`. Whatever the War Machine needs lives here in
futon2. Everything else goes to the owning `futon*/holes/types/`.

Run a room by giving the engine an absolute path:
`~/hazel/hazel --built headless-session <abs>/room.hz <abs>/ops.ndjson`.

- `wm/`: the WM rooms. These are the spec rooms pinned by
  `holes/labs/wm-contract/hazel-lean-crosswalk-v1.edn` and the per-row
  R-checklist rooms, together with their READMEs, observers (`*_observe.*`),
  recorded looks (`*.ndjson`) and state directories. They were copied
  byte-identical from `~/hazel/demo` at Hazel `d2edaae759` and its untracked
  working files on 2026-12-22.

Migration status: phase 1 (copy and commit). Readers still point at
`~/hazel/demo` until phase 2 repoints them. Do not edit these copies and the
Hazel ones separately.

Migration status (2026-12-22): done. Readers use these files: the checklist
resolver, wm_row_rooms.py, the Cascade Live WM workspace card and its
verifier, and hazel-cascade-review. Observer state is run output and lives in
`~/storage/hazel-rooms/futon2-wm/`; `.gitignore` refuses `*-state/` here,
because a state change would dirty the rooms pin and block clicks. WM clicks
pin both `:hazel-engine-revision` (~/hazel) and `:hazel-rooms-revision` (this
repo). The Hazel fork dropped its rooms at 1b9491d550; the removed untracked
originals are in `~/storage/hazel-rooms/hazel-demo-removed-2026-12-22/`.

Breadcrumbs (claude-67, 2026-12-22): no breadcrumb Hazel exists yet. "Computed
on the fly" is the design in holes/excursions/E-wm-lifecycle-breadcrumbs.md
(sections 2, 5, 7 and 14, Stage 2, which has not started). The Lean type is
`Breadcrumb` (mathlib4 DarkTower/WarMachine/LifecycleTurn.lean:121; `Valid` is
at :206). Proposed placement: the breadcrumb type definitions go here in
`wm/`, and the instances a click writes go under ~/storage, keyed by the
mission's source hash. The store's location is the open DR-1 fact, for Joe to
settle before Stage 2. The judgment shape cites the right-action semantics in
futon3c, a cross-repo dependency that belongs to the same decision.
(`breadcrumb_count` in wm-aligned-build-witnesses-v1.hz is unrelated: it is an
aligned-build witness count.)
