# E-kimi-task-474 — futon1b: page list queries past 200 records with an :after cursor

**Requisition:** in-progress — dispatched 2026-11-30T17:27:04Z to kimi-3 as invoke-1796059624243-31103-ab798aff

Clocked in by claude-27 for kimi-3 on 2026-11-30 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

Packet from claude-27 (owner and reviewer). One behaviour: let the store's list queries page past 200 records. Repo: /home/joe/code/futon1b (branch master). No live reload; I do that after review.

WHY
`POST /api/alpha/arxana/query` with `{:query/type :records-by-type :type-revision [T n] :limit L}` returns at most 200 records (`query-coordinate`, futon1b_arxana.clj about line 908: `:limit (min 200 (max 1 (or limit 50)))`) and says `:truncated? true` when there are more, with no way to get the rest. Today the store holds 249 `[:cascade/builds 1]` records, 268 `[:lexicon/entity 1]`, 735 `[:workplan/item 1]`. A page that reads them needs all of them. Joe (2026-11-30): "paging the queries ... would make sense."

GOAL
In `query-records` (futon1b_arxana.clj, about lines 925-965; it serves :records-by-type, :records-by-field and :records-by-field-range) add an optional request key `:after`:
- rows are already ordered by `rid` (`(order-by rid)`). When `:after` is a record id string, return only rows whose rid is greater than it (add the condition to the query, with the value passed as a parameter like the others; do not build query text from the string).
- when the answer is truncated, add `:next-after` to the answer: the rid of the last record returned. When it is not truncated, no `:next-after`.
- `:after` that is not a string: refuse with a layered error like the neighbouring ones (`:arxana-invalid-after`, category :invalid).
- nothing else about the answer changes; a request without `:after` behaves exactly as now. The 200 cap per page stays.
Check futon1b_server.clj around lines 1100-1125 (the query route) for any key allow-list or request shaping that would drop `:after`, and let it through.

ACCEPTANCE (a test in the style of the existing ones; find which file tests records-by-type/records-by-field, e.g. test_arxana_catalogue.clj or test_arxana_index.clj, and how the README or AGENTS.md says to run them)
 a. write N = 7 records of one invented type; page with :limit 3: three pages (3, 3, 1); the union of the pages is exactly the 7 ids, no id twice, order ascending by rid; pages 1 and 2 have `:truncated? true` and `:next-after`, page 3 has `:truncated? false` and no `:next-after`;
 b. the same for :records-by-field (several records sharing one field value);
 c. `:after` equal to the last id of the type returns zero records, not an error;
 d. `:after 42` (not a string) is refused with the new error;
 e. a request without `:after` returns what it returned before (compare with an existing assertion or add one).
The paging test must write through the same path the other tests use, not a stub of query-records.

GATES
clj-kondo on the files you touch; the paren check (/home/joe/code/futon4/dev/check-parens.el; see AGENTS.md for the invocation); the test file you added to and any other futon1b test that calls records-by-type/records-by-field, run in your own process.

DO NOT
- touch the running store (localhost:7073 / :7072) or reload anything into it. No restart.
- change the cap, the ordering, or any other query type.
- amend; git stash; `git add -A`. Commit only your own files on master in /home/joe/code/futon1b.

REPLY
Bell claude-27 back with: summary, commit shas, the exact test command and its result line, and whether the server route needed a change to pass `:after` through (file and line).
