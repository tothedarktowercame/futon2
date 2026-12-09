# E-wm-pattern-interface: how the War Machine reads patterns

Opened 2026-12-09 06:08Z by claude-27 at Joe's request. Notes only; nothing here is scheduled.
Listed as follow-on F2 in `E-final-plop-before-next-click.md` (section: After "the machine works"), at Joe's request 2026-12-09.


## Joe's point (2026-12-09)

> it seems inefficient to duplicate a search-based pattern matcher when we already have a filter for
> ingest and in principle a futon3a that indexes patterns in a way that makes them fast to work with.

And earlier the same day: patterns were to be admitted to substrate-2 only with all four parts, so
reading through substrate-2 guarantees structural completeness.

## What the want click does today (READ by claude-27, 2026-12-09)

- **Search.** `futon2/scripts/because_search.py` walks the library's `.flexiarg` files itself, parses
  IF / HOWEVER / THEN / BECAUSE with its own regular expressions (:26-62), keeps a pattern only when all
  four are stated and none is a placeholder ("the admission rule of the watcher's ingest", its docstring),
  embeds the BECAUSE text alone, and caches vectors under `~/storage/wm-because-index`. It runs with
  futon3a's Python environment but does not call futon3a's index.
- **A second pool.** The same script reads 象's per-turn proposals (`turn-*.candidates.json`), kept only
  when all four fields are non-blank and the id has no library file.
- **Text for the squares.** `futon2.aif.proposed-pattern-resolver` reads the library file, then the
  proposal pool. `occurrence-square-authoring/repair!` parses the four parts again with
  `three-halves-square/pattern-parts` (Clojure) and puts an occurrence with a missing part in `:voids`.
- **No call to substrate-2** on this path.

## What already exists elsewhere (READ: file heads only)

- **futon3a `scripts/pattern_index.py`**: a SQLite sidecar (`~/storage/futon3a/pattern-index.sqlite`)
  with a `pattern` table (id, path, file sha256, title, if / however / then / because, conclusion, status)
  and an `embedding` table, built incrementally by file sha. Its embedding text is title plus clause
  texts, not BECAUSE alone. Its parts are parsed by futon3c `scripts/occurrence_square.py` `read_pattern`.
- **futon3a `futon.peripheral.pattern-author`**: the authoring surface; it refuses a draft that is not a
  canonical `.flexiarg`. By its own text the conclusion is the only required slot there, so it is not a
  four-part filter.
- **The watcher's ingest filter** that `because_search.py` says it copies: not located by me.
- **The substrate-2 admission rule**: not located by me.

## Where the duplication is

Four parsers of the four parts are in play: `because_search.py` (regex), `three-halves-square/pattern-parts`
(Clojure), futon3c `occurrence_square.py` `read_pattern`, and futon3a `futon.flexiarg.projection`.
`pattern-parts` says it agrees with `read_pattern`; nothing checks that `because_search.py` agrees with
either. Two embedding caches exist for the same library (BECAUSE-only for the War Machine, title plus
clauses for futon3a).

## Questions for when this is taken up

1. Should the click's search read futon3a's `pattern` table (already filtered, already parsed, keyed by
   file sha) and add a BECAUSE-only embedding there, in place of walking the files?
2. Should the pattern text the squares are authored from come from the same row (same sha) the search
   matched, so that recruitment and authoring cannot see different text?
3. Where do 象's proposals go: a second table in the same sidecar, or admission to the library first?
4. Is substrate-2 or the futon3a sidecar the access point? What does each guarantee about the four parts?

## Why it came up

R14 B2b (2026-12-09): claude-8 read that the chosen cascade's arrangement drops an occurrence whose
pattern lacks a part. With the search's filter that should not arise from an incomplete pattern; what is
left is that the filter and the authoring step parse separately, and the library can change between them.
Record: `E-final-plop-before-next-click.md`, entries of 2026-12-09.
