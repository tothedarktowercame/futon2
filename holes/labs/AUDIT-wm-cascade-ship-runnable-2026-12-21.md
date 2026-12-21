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
