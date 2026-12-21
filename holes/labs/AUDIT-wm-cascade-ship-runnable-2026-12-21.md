# Audit: what a fresh clone needs to run a War Machine click via cascade (2026-12-21)

Trigger: Rob cloned futon2 and futon3c, tried to run the WM via cascade, and could
not find `a.edn`. The file is `~/storage/cascade-live/A.edn` on Zone. It is
untracked, and the code reads it from a hardcoded path with no override.
Joe (2026-12-21): commit what is needed to run, tagged as demo content that Rob can
rewrite locally. Nothing needs to "work-work" yet, but Rob should be able to play and
test. The A.edn hardcode to storage is not ideal. Audit how to make the WM ship in a
runnable state.

How the click runs: `POST :7070/api/alpha/wm/click` →
`futon3c/src/futon3c/wm/runner_service.clj` `click!` →
`futon2.aif.full-loop-runtime` (selection at `full_loop_runtime.clj:2403-2713`) →
`outer_select/select` (`outer_select.clj:852`) → `futon3c.cascade.live-r1/item-r1`
(requiring-resolve, `outer_select.clj:442`). The click runs inside the Agency JVM. It
needs Agency (:7070) and futon1b (:7073).

## Inputs a fresh clone cannot obtain, in the order a click meets them

| # | Input | Reader | Override today | Missing → |
|---|---|---|---|---|
| 1 | futon1b server with mission entities | `aif/mission_registry.clj:692-716` | `FUTON_SUBSTRATE_URL` | typed `:substrate-unreachable` |
| 2 | verified missions-field Giraffe run under `~/code/storage/giraffe/` | `outer_observation.clj:81-102` | `FUTON_WM_GIRAFFE_ROOT` | typed `:no-verified-giraffe-run` |
| 3 | `~/code/storage/operator-turns/mined-pattern-graph.json` | `full_loop_runtime.clj:74-75,126` | opt `:pattern-graph-path` | **untyped FileNotFoundException** |
| 4 | `:cascade/*` link graph in futon1b (from `~/storage/cascade-live/capability-load/*`) | futon3c `cascade/store_links.clj:34` | **none, hardcoded localhost:7073** | empty → typed `:outer-score/no-admitted-tasks` |
| 5 | `~/storage/cascade-live/A.edn` | futon3c `cascade/live_r1.clj:61,112-117` | **none** (item-r1 is called with one argument) | typed `:no-A-table` → `:r1-refused` |
| 6 | `~/storage/cascade-live/benefits-v1/seed.edn` | `live_r1.clj:59,73-77` | **none** | **untyped FileNotFoundException** |
| 7 | `~/storage/cascade-live/records/*.jsonl` | `live_r1.clj:60,79-110` | **none** | **silent** uniform prior |
| 8 | futon3 `library/task-selection` | `outer_select.clj:361-376` | `FUTON_TASK_SELECTION_LIBRARY_ROOT` etc. | typed; obtainable (public futon3) |

Not on the click path by default: `link-decisions.json` and `link-reasons.json`
(`:links :files` only), `mission_list.clj`, `mission_benefit_invariant.clj` (hardcodes
`/home/joe/storage/...`), `giraffe_transitions.clj`, and the SPA `index.html` symlink
(UI only, already in `INSTALL.md`).

Finding: A.edn is the fifth of these walls. Shipping it alone moves Rob to the next one.

## Configuration splits

- `FUTON_WM_CODE_ROOT` and `FUTON_CODE_ROOT` are separate variables
  (`full_loop_runtime.clj:2166-2168` says so).
- `FUTON_STORAGE_ROOT` exists in futon3c (`giraffe/run.clj:36`, `inbox_zero/paths.clj:5`)
  but neither `live_r1.clj` nor `store_links.clj` reads it.
- On Zone, `~/code/storage` → `~/storage`, which hides the split between the two roots.

## Façade guard (workspace rule "Live means live")

Demo content is prepared input. It is acceptable only as Rob's local starting point,
and only when it is visibly labelled. It must never be what Zone's live WM reads.
- The demo directory is read only when an env var names it. Nothing falls back to it
  when the live file is missing; a missing live file stays a typed refusal.
- Every demo file carries `:demo true` (or a header saying so), and every run receipt
  records the cascade root it read.
- A check fails if a Zone click receipt names the demo root.
- Live count today: Zone reads the live A.edn (8 rows, all `:calibration :placeholder`)
  and seed.edn (live benefit cards). The demo bundle changes neither.

## Proposed slices (one behaviour each)

1. futon3c `live_r1` + `store_links`: one cascade-live root from `FUTON_CASCADE_LIVE_ROOT`,
   then `FUTON_STORAGE_ROOT/cascade-live`, then `~/storage/cascade-live`. The store URL
   comes from `FUTON_SUBSTRATE_URL`. A missing seed.edn becomes a typed refusal.
   Tests cover each override and the missing-seed case.
2. futon2 `full_loop_runtime`: a missing mined-pattern-graph becomes a typed absence
   instead of an exception.
3. Demo bundle `futon3c/resources/cascade-demo/`: A.edn, a seed.edn with a few
   demo benefit cards, a few records, and a capability-load file, all marked demo.
   Content question for Joe: the live seed.edn holds business statements (fair share,
   IPO), and futon3c is PUBLIC.
4. Bootstrap script: load the demo capability graph into a local futon1b, ingest
   missions, run one missions-field Giraffe pass, then click. Prove it in a clean
   HOME (a container or a fresh user), not on Zone's live stores.
5. The façade check above.

## Status (2026-12-21, end of first pass, claude-71 reviewing codex-79)

- S1 done: futon3c dc0c29053 + 4ba74ff4a (cascade-live root, store URL, typed missing seed).
- S2 done: futon2 62ee09499 (typed `:pattern-graph-absent`).
- S3 done: futon3c b4880891e + 4a6443119 (demo bundle; ids aligned for store mode).
- S4a done: futon2 f9806a331 (`DISCOVERY-wm-fresh-machine-bringup-2026-12-21.md`).
- S4b-1 done: futon3c 3e0e8092b (one substrate URL resolver for inventory, :7094 service, store_links).
- S4b-2 done: futon3c fb2ec709a; futon2 d080b7da4 (no `/home/joe` fallbacks on the bring-up path).
- S4b-3 done: futon2 e24d6e2dd (INSTALL fresh-machine section).
- S4b-4 (bootstrap script) and S5 (façade check): waiting on Joe. (a) Where does an off-Zone click
  get its focus (`猴-1` or a demo manifest) and its Lean/Hazel pins? (b) Is the bring-up proved in
  a container, or does Rob run it?
- Open, not checked: futon3c `runner-service-test` shows 31 failures and 17 errors (codex-79,
  during S4b-2), reported as pre-existing.

## Status (2026-12-21, later): from shipping the WM to shipping an AIF engine, on hold

Joe redirected the work: the WM should run without operator turns ("we don't know, move on"),
and what ships to Rob should work as an AIF engine without the FUTON adapter. Rob's interest
is the WM as a game driver (`doc/TN-zork2.md`).
- Discoveries: G1 `DISCOVERY-wm-aif-engine-seam-2026-12-21.md` (c9fc2ecb8, correction
  297b8ed57); G2 `DISCOVERY-generic-aif-engine-api-2026-12-21.md` (6012cdd6e); codex-23
  `DISCOVERY-aif-adoption-levels-2026-12-21.md` (ecf770884), with the levels L0 trial,
  L1 nesting, L2 construction, L3 WM profile, L4 FUTON adapter, L5 mission runtime, and a
  five-step separation order.
- The 猴 starter pack is done for the L4 path (SP1 0d2dab0c2, SP2 futon3c 510b0c277 + futon2
  2baebdf14) but is not needed for "just AIF".
- ON HOLD (Joe): no build until claude-67's further breakdown of L3 (its own L-numbers,
  around "action") settles. The aligned Clojure should then be built in structured form,
  so that each grade of adoption, from just AIF to the full WM, can be used on its own.
  Open: whether claude-67's sub-levels can be swapped in and out independently, and the
  L4 spec line making focus an optional observation (`Received.nothing`) in
  `SelectionGrounding` / R15 / R20.
