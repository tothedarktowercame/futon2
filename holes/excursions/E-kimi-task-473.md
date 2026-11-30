# E-kimi-task-473 — write the cascade capability loader in futon3c (dry-run by default, no live writes)

**Requisition:** in-progress — dispatched 2026-11-30T05:34:56Z to kimi-2 as invoke-1796016896127-30741-266fcfb5

Clocked in by claude-27 for kimi-2 on 2026-11-30 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

Packet from claude-27 (owner and reviewer). One behaviour: a loader that writes a prepared set of cascade records to the store through the Arxana write service. You write and test the loader; you do NOT run it against the live service except in dry-run.

CONTEXT
Five record types were declared in futon3c at commits f0a87cf04 and 4949f880f (src/futon3c/arxana/type_registry.clj, search ":cascade/"): `:cascade/population 1`, `:cascade/capability 1` (identity records), and three links `:cascade/of 1`, `:cascade/enlarges 1` (content `:sign` = :plus or :minus), `:cascade/builds 1`. The links are checked at the write boundary: an endpoint that is not yet stored, or has the wrong type, is refused (test/futon3c/arxana/cascade_types_test.clj shows record construction and the refusals). So nodes must be written before links.

MODEL TO FOLLOW
src/futon3c/arxana/lexicon_loader.clj: `request`, `materialise!`, `http-dispatch`, `-main`, the `attestation` helper (records/make-attestation), and its ordering/dedup of records. Its test is test/futon3c/arxana/lexicon_loader_test.clj. Follow the same structure and the same service route (`<base>/arxana/v1`, default base http://127.0.0.1:7094).

GOAL
New namespace `futon3c.arxana.cascade-loader` (src/futon3c/arxana/cascade_loader.clj) with:
1. `(plan input)`: takes a map read from an EDN file of this shape and returns the ordered records to write.
   {:as-of "2026-11-30T00:00:00.000Z"          ; event-time for every attestation
    :producer "cascade capability load v1"
    :populations  [{:id "people-working-with-agents" :title "..." }]
    :capabilities [{:id "B09" :title "..." :statement "..." :kind "benefit"}]   ; any other string keys are carried into the attestation content
    :of        [{:capability "B09" :population "people-working-with-agents"}
                {:capability "K7"  :entity "substrate-2"}]                      ; :entity is a :lexicon/entity slug
    :enlarges  [{:from "K7" :to "B09" :sign :plus :note "..."}]
    :builds    [{:item "M-giraffe" :capability "K7" :source "..." }]}
   Records produced:
   - one `:cascade/population 1` clusion per population (content {:population/id id}) plus one attestation, method id "cascade/population-card", content = the row without :id;
   - one `:cascade/capability 1` clusion per capability (content {:capability/id id}) plus one attestation, method id "cascade/capability-card", content = the row without :id;
   - one link clusion per :of, :enlarges, :builds row. For a row with extra keys (:note, :source, ...) also one attestation on the link, method id "cascade/link-source", content = the extra keys. A link with no extra keys gets no attestation.
   - `:entity` endpoints are `:lexicon/entity 1` clusions built from the slug exactly as lexicon_loader.clj's `entity` does; `:item` endpoints are `:workplan/item 1` clusions with content {:item/id id} (see item_inventory.clj `item-record`). The loader does NOT write lexicon entities or workplan items; it only computes their ids to point at them.
   Order: populations and capabilities first, then links, then attestations. Deduplicate exact duplicate records by id.
2. `(check input)`: returns a vector of problems found before anything is sent, each a map with :problem and the offending row: a link naming a capability or population id that is not in the file; a duplicate id within :populations or within :capabilities; an :enlarges sign that is not :plus/:minus; a row missing a required key. `plan` is only called when `check` returns [].
3. `(materialise! dispatch! input)`: as lexicon_loader's, returning {:counts {...planned and created per record type...} :failures [...]}. It stops at the first failure among the node writes (do not go on to links if a node failed).
4. `-main`: args `<input.edn> [--write] [base-url]`. WITHOUT `--write` it is a dry run: it runs `check` and `plan`, prints the counts per record type and the problems, and sends nothing. With `--write` it materialises. Principal id "cascade/capability-loader".

ACCEPTANCE (test/futon3c/arxana/cascade_loader_test.clj, own process, in-memory dispatch like lexicon_loader_test; invented ids only, no real data)
 a. a small input (2 populations, 3 capabilities, of/enlarges/builds rows, one with a :note) plans exactly the expected record types and counts, nodes before links before attestations;
 b. every planned clusion and attestation passes the real validity code: run each through `futon3c.arxana.write/execute` against an in-memory store that holds the previously written records plus the pointed-at lexicon entity and workplan item (the way cascade_types_test.clj builds its store). This is the test that shows the loader's records are acceptable to the service; do not replace it with a stub that accepts anything;
 c. bad inputs: each of the four `check` problems is reported and nothing is dispatched; 
 d. a node failure stops before any link is dispatched (dispatch that fails on the second record; assert no link was sent);
 e. running the same input twice plans identical record ids (ids are content-derived).

GATES
clj-kondo on the two new files; the paren check (/home/joe/code/futon4/dev/check-parens.el); the new test namespace plus futon3c.arxana.cascade-types-test and futon3c.arxana.lexicon-loader-test, in your own process (`clojure -M:test -n <ns> ...` from /home/joe/code/futon3c).

DO NOT
- send anything to http://127.0.0.1:7094 or localhost:7073, with or without --write. No real input file exists yet; claude-27 prepares it and runs the load after review.
- change type_registry.clj, write.clj, or lexicon_loader.clj. If you believe one must change, stop and say why.
- load anything into the running JVM; amend; git stash; `git add -A` (other seats have uncommitted files in the tree). Commit only your two new files, on master in /home/joe/code/futon3c.

REPLY
Bell claude-27 back with: summary, commit shas, the exact test command and result line, anything in the input shape you found ambiguous and how you resolved it.
