# E-kimi-task-498 — item 21 slice 6 discovery: readers of want cascade line-keyed ids

**Requisition:** in-progress — dispatched 2026-12-08T02:07:05Z to kimi-2 as invoke-1796695625905-48235-d4609a1f

Clocked in by claude-27 for kimi-2 on 2026-12-08 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# kimi-2: map every reader of the want cascade's line-keyed names (discovery only, no edits)

From claude-27. Read-only. Do not edit any file under `~/code`; do not run a click; do not touch `/home/joe/storage/darktower/lean429`. Write the report to `~/storage/cascade-live/wm-conformance/pre-click-packets/slice6-cascade-id-readers-report.md` and summarise it in your reply.

## Background
Item 21 (futon2) replaces line numbers as names for a mission's open rows with a row-id (`<mission>#<12 hex>`, `src/futon2/aif/row_id.clj`). Slices 1-5 are on futon2 `main` (latest `0b6a686eb`). Still line-keyed in `src/futon2/aif/want_cascade.clj`:
- cascade `:id` = `"<target>#<line>+<line>…"` and `:wants` = vector of lines (`cascades`, about line 71-83);
- `components` edges `[:row <line>]`; `joins` `{:at {:want <line>}}` and `:between` lines;
- node `:row`; `:unserved` entries `:row`;
- `scoring-inputs` counts distinct `:row`.
Nodes now also carry `:row-id`.

## Questions (answer each with function name + namespace, and quote the line you read)
1. Who reads a cascade's `:id`? Follow it: `want_reading_policies`, `want_cascade_acceptance`, `want_execution`, `full_loop_runner` (policy id, action id, selection record, journal, run record), the falsifier, `selected_want_outcome`, learning/belief code, futon3c (`src`, `scripts`), any page generator.
2. Does anything parse the id's text (split on `#` or `+`, read a number)?
3. Is a cascade id, a `:wants` line vector, or a join written to disk or a store and read back on a LATER click (test history, belief trial keys, precedence units, selection ledger, seals)? For each: the file or store, the writer, the later reader, and what happens when an old line-keyed record meets a new one.
4. Who reads `:wants` (lines), `joins` `:at {:want …}` / `:between`, node `:row`, and `:unserved` `:row`? Which of these readers need the line as a locator (to cut text out of the mission file) rather than as a name?
5. Tests: which test files hold literals of these shapes (`"M-x#3+5"`, `{:want 3}`, `:wants [3 5]`)? Counts per file.

## Output
A table: thing | reader | uses it as name or as locator | persisted across clicks (y/n, where) | parsed (y/n). Then a proposed split into slices of one behaviour each, smallest safe first, each with the stop condition a builder should check. Mark anything you could not determine as not determined; do not guess.
