# E-kimi-task-470 — cascade-live reads live from the store: discovery packet 1

**Requisition:** in-progress — dispatched 2026-11-30T02:31:02Z to kimi-1 as invoke-1796005862725-30585-a35add3d

Clocked in by claude-27 for kimi-1 on 2026-11-30 (one Kimi task, one excursion, so the seat's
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
# Packet 1: read one lexicon entry from the store

Question: given a lexicon slug (for example `agency`, `substrate-2`, `evidence-landscape`), what exact sequence of read-only queries returns that entry's name, its description ("what"), where it lives ("where" / path), and its status, as the store holds them now?

Known: `~/code/futon3c/src/futon3c/arxana/lexicon_loader.clj` wrote each entry as a `[:lexicon/entity 1]` record holding only the slug, plus an attestation about it holding the name and description (function `plan`, `lexicon-records`, `attestation`). I found the entity record by slug but could not find its attestation: `{:query/type :attestations :subject/id "<the entity's :id>" :limit 5}` returned `:total 0`. I do not know whether I asked wrongly or the attestations are not there.

Deliver, in `~/storage/cascade-live/live-migration/p1-lexicon-read.md`:
1. The working query sequence, each query with the line of code that defines its shape, and the raw answers for the three slugs above.
2. A Python function of about 30 lines, standard library only, `lexicon_entry(slug) -> dict or None`, that performs it, pasted in the file, with its printed output for the three slugs.
3. How to list ALL lexicon entries when `:records-by-type` stops at 200 (the census counts 268): is there a paging parameter, a range query, or another query type? Quote the code.
4. Anything the file `~/code/futon3c/resources/arxana/lexicon/all.json` says about these three entries that the store does not hold.
