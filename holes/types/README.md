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
