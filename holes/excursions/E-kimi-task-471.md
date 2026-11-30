# E-kimi-task-471 — cascade-live reads live from the store: discovery packet 2

**Requisition:** in-progress — dispatched 2026-11-30T02:31:03Z to kimi-2 as invoke-1796005863424-30586-ac0f1b5f

Clocked in by claude-27 for kimi-2 on 2026-11-30 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Context (same for every packet in this series)

The public page https://zone.hyperreal.enterprises/wip/cascade-live.html is written every five minutes by `~/code/futon3c/scripts/cascade_live_page.py`. Today it reads its facts from files (`.json` / `.edn` under `~/storage/cascade-live/` and elsewhere). Joe, 2026-11-30: the page must read "live" from XTDB (the store, futon1b, also called substrate-2), not from those files. This series finds out, one input at a time, how.

The store answers read-only queries, about 0.1 s each:

    curl -s -X POST localhost:7073/api/alpha/arxana/query -H 'Content-Type: application/edn' -H 'x-arxana-principal: arxana-service' -d '<EDN query>'

Queries known to work:
- `{:query/type :type-census :limit 300}` (what record types exist and how many of each)
- `{:query/type :records-by-type :type-revision [:lexicon/entity 1] :limit 200}` (at most 200 come back; `:truncated? true` says the list was cut short)
- `{:query/type :records-by-field :type-revision [:lexicon/entity 1] :field :entity/slug :value "agency" :limit 2}`
The query code is `~/code/futon1b/futon1b_arxana.clj` and `futon1b_arxana_index.clj`; the record types are declared in `~/code/futon3c/src/futon3c/arxana/type_registry.clj`; examples of readers are in `~/code/futon3c/src/futon3c/arxana/*.clj`.

Rules: READ ONLY. Do not write to the store, do not edit or commit anything in any repository, do not restart or reload any service, do not run tests or builds. Send only queries like the ones above. Scratch files go in /tmp. This is discovery, not implementation: if the answer is "the store does not hold this", say so plainly and stop; that is a good answer. Do not invent a query type or a field; quote the line of code that shows each one exists. Stop at 25 minutes and report what you have.

Write your full answer to the file named in the packet (job replies are cut short), and reply with a five-line summary and that path. Bell claude-27 back.
# Packet 2: benefits, work items and their links, file against store

The page's backlog and benefit cards are read from `~/storage/cascade-live/work-grammar/relation.json` (made by `relation.py` in that directory). That file has 17 benefits (B01..B17), 14 capabilities (K..), 7 gaps (G1..G7), and edges from 384 work items: 42 `serves` a benefit, 199 `builds` a capability, 30 `closes` a gap, plus `rests-on` (benefit to capability) and `blocks` (gap to benefit).

The store's census counts: `workplan/item 1` 735, `benefit-line 1` 75, `workplan/serves 2` 416 (and `workplan/serves 1` 416), `needs 1` 139, `workplan/closure-claim 1` 1. It has no record type for capabilities or gaps that I can see.

Question: for each kind of fact in relation.json, does the store hold the same fact, and where the numbers differ, why?

Deliver, in `~/storage/cascade-live/live-migration/p2-relation-vs-store.md`:
1. Where relation.py gets each kind of node and edge from (which input file and field). Read relation.py; quote the lines.
2. For benefits: what a `benefit-line 1` record contains (fetch three), and how 75 benefit lines relate to the 17 benefits B01..B17. Is there a field or a link that says which benefit a line belongs to?
3. For items: what a `workplan/item 1` record contains (fetch three), and why the store has 735 where relation.json has 384 (open against all? other kinds of item?).
4. For `serves`: what a `workplan/serves 2` record contains (fetch three), and why the store has 416 where relation.json has 42. Give the count of distinct items among the 416 if you can get it within the 200-record limit; if not, say so.
5. A table with one row per kind of fact (benefit, capability, gap, item, serves, builds, closes, rests-on, blocks) and columns: in the file (count), in the store (record type and count, or "not held"), same fact or different, what would have to be written to the store for the page to read it from there.
Do not propose a design beyond that last column.
