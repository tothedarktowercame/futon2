# Discovery: the 猴 focus seat and a fresh-machine starter pack

Date: 2026-12-21. This was a read-only trace. No agent was invoked and no
service was started, stopped, or written. The only live request was the
permitted `GET /api/alpha/agents` roster read.

## Result

`猴-1` is an Agency identity assigned to the operator-focus reader, not a
separate program or model family. On Zone today it is a locally invoked Kimi
seat. There is no dedicated, reproducible monkey launcher: the identity was
created manually by renaming `zai-1`, is now retained in Agency's roster file,
and is reconstructed on every futon3c boot. A fresh collaborator can use an
existing generic WebSocket bridge under the identity `猴-1`, but the focus
reader is still tied to Zone's operator name, authored area corpus, and file
layout. Those inputs need portable authorities before a truthful starter pack
exists.

An empty evidence store has an honest typed result already:
`:no-recent-operator-turns`. It does not yield a score. All target relations
become `:unknown`, all targets leave the admitted field, and selection refuses
`:outer-score/no-admitted-tasks`. A starter pack must preserve that behavior;
shipping invented turns or a precomputed present-focus manifest would be a
façade.

## 1. What `猴-1` is on Zone

The live roster read on 2026-12-21 returned `猴-1` with type `kimi`, a
`kimi-...` session id, local invoke routing, and an invoke-ready local
function. It carried no explicit model metadata. The Kimi provider therefore
uses its default model `k3` (`futon3c/src/futon3c/agents/kimi_api.clj:26-38,
83-99`). Its endpoint is the Kimi For Coding OpenAI-compatible API
(`kimi_api.clj:1-21,26-29`).

The credential resolver checks `KIMI_API_KEY`, then `~/.kimikey`, then
`~/.kimi-key`; this report did not read any of them
(`kimi_api.clj:31-32,60-76`). Optional provider configuration is
`KIMI_BASE_URL` and `KIMI_MODEL` (`kimi_api.clj:83-99`).

There is no monkey launcher in `futon3c/scripts`, `futon3c/src`, `futon0`, or
the user systemd unit set. The historical operation was manual: on 2026-11-05
`POST /api/alpha/agents/restore` created a fresh `猴-1` while deregistering
`zai-1` (`futon3c/holes/excursions/E-evidence-cleanup.md:409-419`). That record
says it began as a Zai seat; the durable roster now says Kimi, so a later
restore changed its provider.

What keeps it alive today is generic roster restoration:

1. `futon3c-zone.service` runs `scripts/dev-zone-env`, then
   `scripts/systemd/bootstrap-local-agents` as `ExecStartPost` (user unit
   `~/.config/systemd/user/futon3c-zone.service:8-17`).
2. Before the HTTP server binds, bootstrap calls
   `roster-store/restore-on-boot!` through the `/api/alpha/agents/restore`
   handler (`futon3c/dev/futon3c/dev/bootstrap.clj:220-231,233-270`).
3. The roster defaults to `/tmp/futon3c-agent-roster.edn`; restore is enabled
   unless explicitly disabled (`futon3c/src/futon3c/agency/roster_store.clj:
   22-38`).
4. Restore constructs the Kimi invoke function with
   `kimi-api/make-invoke-fn` (`futon3c/src/futon3c/transport/http.clj:
   4880-4899,5301-5427`).

The post-start bootstrap is not the source of `猴-1`: it accepts only
`claude`, `codex`, and `zai`, selects or allocates numbered identities, and
never names monkey (`futon3c/scripts/systemd/bootstrap-local-agents:4-42`).

## 2. What the focus reader is asked and what it reads

The production outer loop chooses `猴-1` unless
`:operator-focus/reader-seat` is supplied and sends the request in brief mode
through `designated-agent-answer-fn`
(`src/futon2/aif/full_loop_runtime.clj:2421-2433`).

The base prompt asks the reader to classify each represented receiving seat's
operator turns into one A7 area, cite only supplied evidence ids, and classify
each supplied clock target with a cited nonblank source line. The only accepted
reply is one JSON object with `answers` and `clock_answers`
(`resources/wm/focus/operator-focus-reader-v1.md:1-12`). The dispatch appends:

- the A7 authority read from
  `<code-root>/futon3c/holes/excursions/ant-prompts/A7-relate.md`;
- selected turns, clipped to 600 characters;
- unresolved clock-target excerpts; and
- the versioned handoff contract.

Those are assembled at `operator_focus.clj:336-385`. The contract requires
answer rows shaped as `{seat, area, evidence_ids}` and clock rows shaped as
`{target, area, line}` (`operator_focus.clj:322-345`). Invalid JSON, duplicate
or missing seat answers, unknown areas, and citations outside the supplied
evidence ids become typed abstentions (`operator_focus.clj:55-68`).

The turn reader performs at most three pages of 100 against:

```text
<substrate>/api/alpha/evidence?author=joe&tags=turn&limit=100&...
```

There is no file fallback (`operator_focus.clj:213-254`). Rows are admitted
only when their origin kind is `:operator`, their body role is `"user"`, and
their `turn-id` identifies the receiving seat; the normalized row contains the
evidence id, event time, seat, text and optional clocked task
(`operator_focus.clj:170-181`). Current clock projections are also read from
the substrate and mapped to seat, time and target (`operator_focus.clj:
256-280`).

The task-area classification used downstream is the checked-in
`resources/wm/focus/task-areas-v1.json`; `area-focus/load-corpus` hashes the
exact bytes and indexes its rows by target (`area_focus.clj:11-19`). The live
reader vote itself loads accepted `*.relate.json` rows from
`<code-root>/futon3c/holes/excursions/ant-reads` (`operator_focus.clj:20-42`;
`area_focus.clj:157-173`). These are authored Zone-era authorities, not a
generic newcomer's task-area corpus.

The validated output is converted into one vote per recently addressed seat.
Each seat can contribute half a vote from classified turn text and half from a
mapped clock target. Up to ten recent seats and ten turns per seat are used;
the top three areas including ties become the focus
(`operator_focus.clj:97-168`).

The content-addressed retained file is
`operator-focus-<sha256>.edn`. Its schema is
`:wm/operator-focus-manifest-v1` and it retains the source, as-of/window,
corpus hash, exact turn hashes and classifications, seat votes, abstentions,
result, reader prompt/authority hashes, sent evidence ids, parsed answers,
clock inputs, job id and reply hash (`operator_focus.clj:282-316,387-430`).
Only a `:present` manifest no older than 60 minutes is reusable
(`area_focus.clj:106-128`). Optional explicit pins use
`FUTON_WM_FOCUS_PIN_PATH` and `FUTON_WM_FOCUS_PIN_SHA256` and refuse absent or
changed manifests (`area_focus.clj:66-104`).

## 3. Empty-store behavior

An empty successful evidence read produces no eligible seats. The voter
returns:

```clojure
{:status :absent :reason :no-recent-operator-turns}
```

This is distinct from `:all-seats-abstained`, which means turns existed but no
seat produced a usable vote (`operator_focus.clj:145-168`). The current code
still dispatches the reader with empty turn and clock arrays before retaining
the absent manifest (`operator_focus.clj:387-430`); there is no early
`no-turns` skip. A conforming response for zero represented seats would contain
empty arrays, but any reply has no effect on the typed result.

`area-focus/acquire-focus!` returns the newly written manifest because the
read operation itself has status `:ok`, even though the manifest result is
absent (`area_focus.clj:157-173`). The runtime's fallback at
`full_loop_runtime.clj:2441-2445` is therefore mainly defensive for a nil pin,
not the normal empty-store path.

Absent focus classifies every target as `:unknown` with the retained absence
reason (`area_focus.clj:21-54`). `known-term-field` admits only `:focus`,
`:associated`, or `:useful-elsewhere`; unknown targets are retained as typed
exclusions (`outer_select.clj:226-269`). With every target excluded, selection
refuses `:outer-score/no-admitted-tasks` (`outer_select.clj:894`). Therefore a
fresh empty store cannot reach a scored selection with focus absent.

The write-free preview is stricter: it will not contact `猴-1` and throws
`:preclick/focus-absent` unless a present retained manifest is already
available (`full_loop_runtime.clj:2421-2426`).

## 4. Generic launchers already present

There are two production-shaped, arbitrary-id WebSocket bridges:

- `futon3c/scripts/claude_ws_invoke_bridge.clj` is the smallest (400 lines).
  `AGENT_ID` selects any identity, it registers over HTTP, connects to
  `/agency/ws`, sends the ready handshake, runs `claude -p`, and returns
  `invoke_result` frames (`:1-24,42-70,101-125,208-239,330-400`). Authentication
  is owned by the installed Claude CLI and its inherited environment; the
  bridge does not read or name a credential itself.
- `futon3c/scripts/codex_ws_invoke_bridge.clj` is 524 lines. It has the same
  arbitrary `AGENT_ID`/HTTP-register/WS-ready shape and runs `codex exec`
  (`:1-23,36-68,257-301,303-334,454-515`). Its credentials are likewise the
  installed Codex CLI's concern.

Thus the smallest existing WS command for a collaborator who has Claude CLI
access is:

```sh
cd "$FUTON_CODE_ROOT/futon3c"
AGENT_ID='猴-1' \
AGENCY_WS_BASE=ws://127.0.0.1:7070 \
AGENCY_HTTP_BASE=http://127.0.0.1:7070 \
CLAUDE_CWD="$FUTON_CODE_ROOT" \
CLAUDE_SESSION_FILE="$FUTON_STORAGE_ROOT/agency/monkey-claude-session-id" \
clojure -M scripts/claude_ws_invoke_bridge.clj
```

For a direct API key rather than a CLI login, futon3c already has a local
OpenAI provider: it reads `OPENAI_API_KEY` or `~/.openai-key`, defaults to
`gpt-6.2-sol`, and uses the shared tool-calling harness
(`futon3c/src/futon3c/agents/openai_api.clj:27-41,62-104`).
`POST /api/alpha/agents/restore` can construct an arbitrary local `:openai`
seat (`transport/http.clj:4901-4920,5301-5427`), but that is not a
WS-connected external launcher. A provider-neutral starter pack should add a
small WS bridge over the existing provider harness rather than telling users
that the Codex or Claude CLI bridge consumes any arbitrary API key.

## 5. Non-portable names and paths

On the existing Claude WS launcher path itself there is no `/home/joe` path.
Its defaults are localhost Agency URLs, current working directory, binary
`claude`, permission `bypassPermissions`, and a shared temporary session file
`/tmp/futon-session-id` (`claude_ws_invoke_bridge.clj:14-24,42-70`). The command
above overrides the session file so multiple seats cannot collide. The Codex
bridge has the analogous localhost/current-directory defaults and
`/tmp/futon-codex-session-id` (`codex_ws_invoke_bridge.clj:12-23,41-68`).

The focus pipeline itself still has these Zone-specific assumptions:

- the evidence query hardcodes operator author `joe`
  (`operator_focus.clj:213-237`);
- the prompt says “Read Joe's turns”
  (`resources/wm/focus/operator-focus-reader-v1.md:1-6`);
- default A7 and area-read paths assume sibling futon3c under the configured
  code root (`operator_focus.clj:351-362`; `area_focus.clj:157-170`);
- `task-areas-v1.json` retains many absolute `/home/joe/code/...` citation
  strings and names repositories outside the documented nine-clone bring-up;
  these strings are evidence labels rather than files opened by
  `load-corpus`, but they are not portable provenance
  (`area_focus.clj:14-19`; examples at `task-areas-v1.json:17-33,61-66`);
- Zone's roster file defaults to ephemeral `/tmp/futon3c-agent-roster.edn`
  (`roster_store.clj:22-25`). It is not a distributable launcher or starter
  artifact.

## 6. Proposed starter-pack composition

The smallest honest packet would contain:

1. **A provider-selectable seat launcher.** Ship a supported wrapper or WS
   bridge accepting `AGENT_ID=猴-1`, `AGENCY_WS_BASE`, `AGENCY_HTTP_BASE`,
   provider/model, code root and a persistent session-file path. Initially it
   can document the existing Claude and Codex bridges; for raw API access it
   should expose the existing OpenAI provider rather than invent a new model
   client.
2. **Portable focus configuration.** Add an operator-author option to
   `read-turns`, replace the named-person prompt with “the operator's turns”,
   and make the area authority/corpus explicit. Defaults may preserve Zone,
   but the starter command must name the collaborator's operator id and roots.
3. **The real protocol files.** Include
   `operator-focus-reader-v1.md`, the handoff contract in
   `operator_focus.clj`, and a documented task-area corpus generation path.
   These are protocol/authority content, not demo evidence.
4. **An operator-turn ingest path.** Document how the collaborator's own
   turns enter futon1b with `tags=turn`, `origin.kind=:operator`, `role=user`,
   receiving-seat turn ids, and real timestamps. The collaborator supplies
   those turns—or supplies none and receives the honest typed absence.
5. **Focused acceptance tests.** Pin registration as `猴-1`, prompt assembly,
   valid/invalid reply parsing, a present manifest from real fixture turns,
   and the empty-store `:no-recent-operator-turns` → no-admitted-tasks path.
   Test records must be plainly marked prepared fixtures and never reported as
   a live scored selection.
6. **A short command sheet.** Required environment:
   `FUTON_CODE_ROOT`, `FUTON_STORAGE_ROOT`, `FUTON_SUBSTRATE_URL` or
   `FUTON1B_URL`, Agency HTTP/WS URLs, `AGENT_ID=猴-1`, provider/model, and one
   provider credential (`KIMI_API_KEY`, `OPENAI_API_KEY`, or the selected CLI's
   own authenticated environment). The collaborator supplies the credential;
   no key file is committed.

Prepared content that may ship, if labelled, consists of parser fixtures,
invented task-area examples, and synthetic operator turns used only by tests.
It may demonstrate protocol parsing and typed absence/presence transitions.
It must not be used as live focus authority.

The following would be façades and must not ship as a way to make the click
pass: invented operator turns inserted into the collaborator's live store; a
hand-authored `:present` focus manifest; a fixed focus area chosen to admit the
demo missions; a copied Zone roster/session id; or a fallback from empty live
evidence to prepared turns. With no real operator turns, the correct starter
pack result is the typed absence and no score.
