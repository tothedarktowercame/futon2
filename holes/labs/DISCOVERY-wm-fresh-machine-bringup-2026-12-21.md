# Discovery: fresh-machine War Machine bring-up

Date: 2026-12-21. Read-only discovery for S4a; no service was started and no
endpoint was contacted.

## Result

There is no one-command fresh-clone path today. A scored selection is reachable
after provisioning the whole sibling-repository classpath, a local futon1b, two
different mission representations in that store, a missions-field Giraffe run,
a published pattern graph, the demo cascade load, and a real operator-focus
manifest. A completely fresh machine has no such focus manifest and the
production click contacts the exact seat `猴-1`; the write-free preview refuses
instead of contacting a seat. The direct selection walkthrough can avoid seats,
but it still requires a genuine focus manifest supplied as a file.

The ordered sequence below names what works and what remains blocked.

## 0. Put the required repositories under one explicit code root

Use a parent directory and export both roots: they are intentionally distinct
inputs to the runtime (`full_loop_runtime.clj:2174` documents the split).

```sh
export FUTON_CODE_ROOT=/path/to/code
export FUTON_WM_CODE_ROOT=/path/to/code
export FUTON2_DATA_ROOT=/path/to/state/futon2
export FUTON_STORAGE_ROOT=/path/to/state/storage
export FUTON_WM_GIRAFFE_ROOT="$FUTON_STORAGE_ROOT/giraffe"
export FUTON_CASCADE_LIVE_ROOT="$FUTON_CODE_ROOT/futon3c/resources/cascade-demo"
export FUTON1B_URL=http://127.0.0.1:7073
export FUTON_SUBSTRATE_URL="$FUTON1B_URL"
export FUTON3C_EVIDENCE_BACKEND=futon1b
```

**Blocked with only the four clones named in the question.** Futon3c's base
classpath has sibling `:local/root` dependencies on futon0, futon3's
`inbox-zero-lib`, futon3a and futon3b (`futon3c/deps.edn:12-40`); `:dev-serve`
also requires futon5 and futon4's webarxana (`futon3c/deps.edn:88-111`). They
must be cloned in the sibling layout or the deps file must first gain a shipped
composition that does not require them.

Remaining path defaults if the exports are omitted:

- `futon2.data-paths/configured-data-root` falls back to
  `/home/joe/code/futon2/data` (`futon2/src/futon2/data_paths.clj:11-22`).
- mission and Giraffe repository discovery falls back to `/home/joe/code`
  (`mission_registry.clj:32-39`, `futon3c/giraffe/missions.clj:13-27`).
- several futon3c dependencies assume sibling paths (`futon3c/deps.edn:12-40`).

## 1. Start an empty futon1b store

Futon1b is the XTDB 2 server. From its checkout, give a new, explicit directory
to `--store-dir`; XTDB creates the empty store there:

```sh
cd "$FUTON_CODE_ROOT/futon1b"
clojure -M:node -m futon1b-server \
  --store-dir /path/to/state/futon1b-empty --port 7073
```

The documented command and single-process warning are in
`futon1b/README.md:20-31`; argument defaults/parsing are in
`futon1b_server.clj:1891-1897`. The `:node` alias supplies Arrow/JDK flags and
1 GiB heap/direct limits (`futon1b/deps.edn:26-42`). The data directory is
exactly the `--store-dir`; its XTDB log/storage and sidecars live below it
(`zai_memory_1b.clj:122-124`, `futon1b_server.clj:1714-1743`).

Futon1b is publicly fetchable: its origin is
`github.com/tothedarktowercame/futon1b.git`, and an anonymous HTTPS
`git ls-remote` returned HEAD `1a3102d029ead3073184599eee3226dc6adff70e`.

**Works today** with an explicit directory. Do not copy the systemd template
unchanged: it embeds `/home/joe/code/futon1b/gc.log` and a host-specific store
and port (`futon1b/scripts/futon1b-server.service:16-30`).

## 2. Ingest mission entities

From futon2:

```sh
cd "$FUTON_CODE_ROOT/futon2"
clojure -M scripts/futon2/aif/mission_substrate_ingest.clj \
  --run --code-root "$FUTON_CODE_ROOT"
```

This is the script's declared invocation (`mission_substrate_ingest.clj:20-22,
63-66`). `--code-root` overrides its otherwise `$HOME/code` scan
(`:28-34`). Store calls resolve `FUTON_SUBSTRATE_URL`, then `FUTON1B_URL`, then
legacy URLs/default localhost (`src/futon2/aif/substrate.clj:24-34`). The same
operation is available in-process as:

```clojure
(futon2.aif.mission-registry/refresh-mission-substrate!
 {:code-root (System/getenv "FUTON_WM_CODE_ROOT")})
```

That refresh scans, upserts, rereads, retries stale rows once, and refuses if
freshness cannot be established (`mission_registry.clj:727-805`).

**Works today.** It does not create Arxana workplan-item clusions; those are a
separate representation required by cascade `:builds` edges.

## 3. Publish Arxana workplan items

From futon3c, with `FUTON_WM_CODE_ROOT` set before namespace load:

```sh
cd "$FUTON_CODE_ROOT/futon3c"
clojure -M -m futon3c.arxana.item-inventory --write
```

`item-inventory` scans the public mission/excursion/ticket files and creates
`:workplan/item` clusions (`item_inventory.clj:18-55,157-201`). This step must
precede the cascade loader: `cascade-loader` deliberately computes workplan
item endpoints but does not write the item nodes, and composite writes refuse
unknown endpoints (`cascade_loader.clj:18-23,147-177`).

**Works today only with futon1b on local port 7073.** Its main hardcodes
`http://localhost:7073` and offers no URL option
(`item_inventory.clj:203-209`). On a large fresh corpus it can also refuse an
incremental publication requiring more than one batch or 500 rows
(`:180-198`); the small clone set is expected to remain below that bound, but
this discovery did not execute it.

## 4. Start futon3c/Agency (which also owns the :7094 write surface)

With all sibling dependencies present:

```sh
cd "$FUTON_CODE_ROOT/futon3c"
FUTON3C_PORT=7070 \
FUTON3C_IRC_PORT=0 \
FUTON3C_DRAWBRIDGE_PORT=0 \
FUTON3C_GIRAFFE_REREAD_AUTOSTART=0 \
FUTON3C_TOGETHER_SERVICE_AUTOSTART=0 \
FUTON3C_PROCESS_WATCHDOG_AUTOSTART=0 \
make dev
```

`make dev` is `clojure ... -M:dev-serve` (`futon3c/Makefile:51-53`), whose
main is `futon3c.dev` (`deps.edn:88-145`). The transport binds 7070 from
`FUTON3C_PORT` (`dev/bootstrap.clj:233-270`). Evidence uses futon1b when
`FUTON3C_EVIDENCE_BACKEND=futon1b`; the documented store URL variable is
`FUTON1B_URL` (`futon3c/README.md:99-115`).

The service on 7094 is not another database. It is
`futon3c.arxana.workplan-service`, an in-process HTTP write/validation surface
owned by the futon3c bootstrap. It owns no XTDB node and constructs an HTTP
graph store pointed at futon1b (`workplan_service.clj:1-27`). Bootstrap starts
it by default after Agency/agents (`dev/bootstrap.clj:66-80,682-690`). A
cascade-loader write to `http://127.0.0.1:7094/arxana/v1` is validated there
and forwarded to futon1b :7073. `store_links` later queries those same futon1b
Arxana tables through `POST /api/alpha/arxana/query`; therefore no replication
or copy step exists.

**Partial fresh-machine blocker:** `workplan-service/start!` hardcodes its
backing store default to `http://localhost:7073` and does not consult
`FUTON_SUBSTRATE_URL` (`workplan_service.clj:15-23`). Local :7073 works; any
other substrate location does not. The ordinary host launch scripts also
contain Zone/Linode URLs and should not be used as portable defaults
(`scripts/dev-laptop-env:175-206`, `scripts/dev-linode-env:75-76`).

## 5. Load the demo capability graph

After steps 3 and 4:

```sh
cd "$FUTON_CODE_ROOT/futon3c"
clojure -M -m futon3c.arxana.cascade-loader \
  resources/cascade-demo/capability-load/demo.edn \
  http://127.0.0.1:7094 --write
```

The loader is dry-run unless `--write` appears and defaults to :7094
(`cascade_loader.clj:303-338`). `store_links` resolves its reader from
`FUTON_SUBSTRATE_URL`, then `FUTON1B_URL`, then localhost:7073 and appends
`/api/alpha/arxana/query` (`cascade/store_links.clj:34-49`).

**The load can work today, but the demo's production-store semantics are not
the same as its tested file semantics.** The demo seed/records use benefit IDs
`D01..D04`; the capability load declares population capabilities
`C-DEMO-*`. Store-mode `live-r1` treats population capabilities as benefit
targets, so it computes uniform R1 answers for `C-DEMO-*` rather than reading
the records about `D01..D04`. The bundle test exercises `answers` with
`:links :files`, not production `item-r1` store links
(`futon3c/test/futon3c/cascade/live_r1_test.clj`,
`repository-demo-bundle-is-readable-and-marked`). A click can technically
score the linked missions, but the advertised demo observations do not move
those scores. This is a coherence blocker for claiming that the scored click
demonstrates the demo benefit evidence.

## 6. Mint a verified missions-field Giraffe run

The direct producer is `futon3c.giraffe.run`:

```sh
cd "$FUTON_CODE_ROOT/futon3c"
clojure -M -m futon3c.giraffe.run \
  --source missions \
  --repos "$FUTON_CODE_ROOT/futon2,$FUTON_CODE_ROOT/futon3c" \
  --edges "$FUTON_CODE_ROOT/futon3c/holes/missions/giraffe-mission-edges.json" \
  --root "$FUTON_WM_GIRAFFE_ROOT"
```

The CLI contract is at `giraffe/run.clj:985-1045`. A missions run does not
require a checked readings corpus; `--readings-root` is only admitted for the
combined missions/excursions source (`:777-823`). The producer itself honors
`FUTON_STORAGE_ROOT` for its default root, not `FUTON_WM_GIRAFFE_ROOT`
(`:35-38`), so pass `--root` explicitly. The click consumer honors
`FUTON_WM_GIRAFFE_ROOT` (`futon2/full_loop_runtime.clj:213-215`).

"Verified" means the manifest identifies a missions edge source (not a
tickets index), lists the required `input.edn`, `rejected.edn`, `pass.edn`, and
`report.md`, and every listed byte hash, content-addressed object reference,
and focus-schema pin verifies (`giraffe/run.clj:380-430,
669-719`; consumer gate `full_loop_runtime.clj:1606-1644`).

**Works today** when the explicit repos and roots exist. Without `--repos` /
`FUTON_WM_CODE_ROOT`, repo discovery hardcodes `/home/joe/code`
(`giraffe/missions.clj:13-27`). Without `--root`, the old default is
`$HOME/code/storage/giraffe` unless `FUTON_STORAGE_ROOT` is set
(`giraffe/run.clj:35-38`).

## 7. Build and publish `mined-pattern-graph.json`

The miner does not read futon1b evidence. It reads:

1. public `.flexiarg` files for the pattern roster plus authored `@why` and
   `@how` edges;
2. optional published `*.analysis.json` operator-turn analyses from batch and
   live-session directories; and
3. optional applied pattern-graph diffs
   (`futon3c/scripts/mined_pattern_graph.py:1-35,90-140,160-198`).

A minimal real input is therefore the public futon3 pattern library. Empty
batch/live/diff directories yield zero mined analyses but still a valid graph
from authored relations; an empty *library* does not work because component
construction indexes the first component (`:191-235`). Publish, rather than
using `--raw-out`, so the required pin/generation is created:

```sh
mkdir -p "$FUTON_STORAGE_ROOT/operator-turns/batches" \
         "$FUTON_STORAGE_ROOT/operator-turns/pattern-graph-diffs/applied"
cd "$FUTON_CODE_ROOT/futon3c"
python3 scripts/mined_pattern_graph.py \
  --batches "$FUTON_STORAGE_ROOT/operator-turns/batches" \
  --live '' \
  --diffs "$FUTON_STORAGE_ROOT/operator-turns/pattern-graph-diffs/applied" \
  --library "$FUTON_CODE_ROOT/futon3/library" \
  --out "$FUTON_CODE_ROOT/storage/operator-turns/mined-pattern-graph.json" \
  --futon2-root "$FUTON_CODE_ROOT/futon2"
```

The publisher calls futon2's validated `pattern-graph-pin/publish!`
(`mined_pattern_graph.py:238-252`; `futon2/scripts/publish_pattern_graph.clj:1-10`).
Thus an empty futon1b is irrelevant; near-empty operator-turn evidence is fine.
It is a real authored-library graph, but it contains no mined-turn edges and
must be reported as such, not as evidence that mining ran.

All five miner defaults remain Joe-machine paths:
`/home/joe/code/storage/...`, `/home/joe/code/futon3/library`, and
`/home/joe/code/futon2` (`mined_pattern_graph.py:47-48,262-272`), so every
path above must be passed. The click's default graph path is relocated from
`/home/joe/code/storage/operator-turns/mined-pattern-graph.json` through
`FUTON_WM_CODE_ROOT` (`full_loop_runtime.clj:74-75` and
`data_paths.clj:33-57`); there is no dedicated graph-path environment variable.

## 8. Supply the agent seats, or stop at a seatless boundary

The production click's first agent contact is operator focus. It defaults to
the exact registered Agency identity `猴-1`
(`full_loop_runtime.clj:2421-2433`); no environment variable changes that
identity. On a fresh machine, one WS-connected worker must register as `猴-1`
on `ws://127.0.0.1:7070/agency/ws?agent-id=猴-1`. The normal role-based dev
bootstrap registers `claude-1` and/or `codex-1`, not `猴-1`; no tracked
fresh-machine launcher for the monkey seat was found.

Later author/review phases use:

- `FUTON_WM_AUTHOR_AGENT`
- `FUTON_WM_REVIEWER_AGENT`
- `FUTON_WM_REPAIR_REVIEWER_AGENT`

from `full_loop_runner/config` (`full_loop_runner.clj:374-405`). The author is
explicitly required before want authoring (`:3415-3435`); reviewer seats are
needed by later execution/review, not to compute the outer score itself. The
HTTP ordinary-click admission nevertheless resolves and checks a distinct cast
*before* it queues the worker. With no explicit environment/request cast it
requires invoke-ready `wm-author` and `wm-reviewer`
(`futon3c/wm/runner_service.clj:923-982`). Thus the HTTP route cannot be used
as a selection-only route with just `猴-1`.

The worker also requires request/config opts
`:wm/aligned-authority {:lean-revision <nonblank> :hazel-revision <nonblank>}`
before it constructs the preselection carrier
(`runner_service.clj:829-845,1674-1694`). The HTTP JSON field is
`aligned-authority` (`transport/http.clj:10921-10925`). No fresh-machine
producer or environment default for these two authority pins was found; Rob's
listed clone set does not include Hazel. Supplying invented strings passes the
shape check but would be a façade, not a valid bring-up.

The write-free selection preview is:

```sh
curl http://127.0.0.1:7070/api/alpha/wm/author-reach-preview
```

It calls `preview-author-reach` with `:preclick/preview? true`
(`futon3c/transport/http.clj:13552-13555`,
`full_loop_runtime.clj:2746-2769`). It performs no agent contact or writes,
but requires a retained focus manifest no older than 60 minutes and refuses
`:preclick/focus-absent` on a genuinely fresh machine
(`full_loop_runtime.clj:2421-2426`). Therefore **selection cannot be reached
through the production runtime with zero seats and zero prior focus evidence**.

The seatless alternative is the existing direct walkthrough, which calls
`outer-select/select` and deliberately substitutes a caller-supplied real
focus manifest without contacting a reader (`scripts/selection_walkthrough.clj:1-32,
124-205`):

```sh
cd "$FUTON_CODE_ROOT/futon3c"
clojure -Sdeps "{:paths [\"src\"] :deps {futon2/futon2 {:local/root \"$FUTON_CODE_ROOT/futon2\"}}}" \
  -M "$FUTON_CODE_ROOT/futon2/scripts/selection_walkthrough.clj" \
  --focus-manifest /path/to/real-focus-manifest.edn \
  --giraffe-root "$FUTON_WM_GIRAFFE_ROOT" \
  --out /path/to/selection-walkthrough.edn
```

This avoids seats, not evidence: there is no shipped demo focus manifest. Its
file header still hardcodes `/home/joe` in the example command
(`selection_walkthrough.clj:6-14,69-70`), and its default Giraffe root follows
futon2's code-root-derived `storage/giraffe` (`:86-87`), so pass the paths.

## 9. Start and observe a real click

Once `猴-1` is connected and author/reviewer seats are configured:

```sh
curl -sS -X POST http://127.0.0.1:7070/api/alpha/wm/click \
  -H 'content-type: application/json' \
  -d '{"aligned-authority":{"lean-revision":"<verified Lean revision>",
       "hazel-revision":"<verified Hazel revision>"}}'
curl -sS http://127.0.0.1:7070/api/alpha/wm/click
```

The POST route is `futon3c/transport/http.clj:14047-14048`; `runner-service/click!`
queues the in-process runtime and returns immediately (`runner_service.clj:1741-1817`).
The GET route reports status (`transport/http.clj:14056-14057`).

**Not honestly proven runnable on a fresh machine today.** Besides the focus
seat, distinct execution cast, missing authority-pin producer, and
sibling-repository blockers, the demo ID mismatch in step 5 means a score does
not demonstrate its demo records. The serving runner also defaults
its code root to `/home/joe/code` unless `FUTON_WM_CODE_ROOT` is set
(`runner_service.clj:74-95`), and many mutable futon2 stores default into
`/home/joe/code/futon2/data` unless `FUTON2_DATA_ROOT` is set
(`data_paths.clj:11-31`).

## Minimal closing work

Before a bootstrap script can make a truthful fresh-machine demonstration:

1. ship or document the complete sibling dependency set for `:dev-serve`;
2. make item-inventory and the :7094 workplan service consume the configured
   substrate URL;
3. align demo store capability/benefit IDs with demo seed/record IDs and test
   production `item-r1` store mode, not only `answers :links :files`;
4. provide a supported way to register/configure the focus reader, or a real
   explicitly generated focus input for seatless preview; and
5. provide a source and verifier for the Lean/Hazel authority pins; and
6. wrap the explicit commands above in a clean-HOME acceptance test.

Until those are done, the direct walkthrough with a genuine focus manifest is
the shortest path to a scored selection; the full HTTP click is an integration
bring-up, not a fresh-clone demo.
