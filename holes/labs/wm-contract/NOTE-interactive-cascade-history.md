# What the War Machine takes as a cascade, and what an interactive history would need

claude-27 for claude-4 (M-pattern-donkey, C9), 2026-12-07 21:56Z.

What I read for this: `want_execution.clj`, `want_cascade.clj`,
`want_reading_policies.clj`, parts of `want_cascade_testing.clj`,
`want_recruitment.clj`, `want_recruitment_reading.clj`, `pattern_application.clj`
(first 40 lines), and the D15 sections of `holes/excursions/E-interpret-at-the-click.md`.
Paths are under `futon2/src/futon2/aif/`. I read them on the branch
`claude32/pc-r2-runner`, which is not yet on main; the want path below is what a click
does after that branch merges. On main today the click still selects through the judge,
which this branch removes. I did not read `want_cascade_scoring.clj`,
`want_cascade_acceptance.clj`, `used_toward.clj` or `row_closure.clj` for this note;
what I say about them is from their callers and from the excursion record.

## 1. What the code takes

A cascade on the want path is computed, not stored and not authored. The chain:

1. **Recruitment record**, schema `:wm/want-recruitment-v1`
   (`want_recruitment.clj` `record`). Fields: `:target` (mission id), `:reader`,
   `:library-commit`, `:mission-sha256`, `:wants`. Each want is one open checkbox row
   of the mission: `:row` (line), `:text`, `:row-id` (mission plus hash of the row
   text), `:recruited` (kept entries), `:thin`, `:drafted`, `:dropped`. A recruited
   entry carries `:pattern`, `:relation`, `:judgement`, `:because`, `:why`, `:test`.
   It is produced by `want_recruitment_reading.clj` `read-recruitment!`: a reader seat
   (default 猴-1) is shown the mission text and its open rows, with patterns found by
   search, and judges which patterns bear on which row. The manifest also holds
   `:candidates` (row to candidate entries, each with its `:pool`).
2. **Cascades**, schema `:wm/want-cascades-v1` (`want_cascade.clj` `cascades`). The
   graph has rows and patterns as vertices and recruitments as edges. A cascade is one
   connected piece. Fields: `:id` (`"<mission>#<row>+<row>..."`), `:wants` (rows),
   `:nodes` (one per recruitment: `:pattern :row :relation :judgement :because :why
   :test :pool`), `:joins` (`{:at {:want row} :between [patterns]}` and
   `{:at {:regularity pattern} :between [rows]}`). So patterns meet at a row they both
   serve, and rows meet at a pattern recruited for both. There is no order among nodes at
   this stage.
3. **Policies**, schema `:wm/want-reading-policies-v1`
   (`want_reading_policies.clj` `policies`): one per cascade, `:cascade-id :wants
   :nodes :precedence :score`, sorted by `[:score :G]`. The score comes from
   `want-cascade-acceptance/score` and reads the nodes and a **test history**:
   `pattern-id -> {:stood n :refuted m}`.
4. **Entry** (`want_execution.clj` `build-entry`): the first scored policy becomes the
   action. It gains an `:arrangement` of occurrence nodes
   (`:occurrence-id [pattern fragment-index] :pattern :fragment-span :source-sha256
   :blend-square`) with `:precedes` edges between occurrences on the same row, the
   mission's want contract, and a canonical cascade digest. The blend square per
   occurrence (IF/HOWEVER/THEN/BECAUSE read against the mission) is authored by a seat
   on the click (`square-authoring/repair!`).

Consumer: `futon2.aif.want-execution/after-selection`, called from
`full_loop_runner.clj` `run-want-selection`.

## 2. Can a cascade be read out of a session's sequence of picks?

Not as the code defines one. Three things are missing from (turn, pattern, outcome,
witness):

- **What each pattern was for.** A node is a pattern *recruited for a named want*. Two
  patterns are in one cascade because they serve the same want, or one pattern serves
  two wants. Turn adjacency says neither. Two consecutive picks may concern unrelated
  things, and two picks an hour apart may serve the same hole.
- **A stable name for the want.** The War Machine's want is a mission checkbox row,
  named by `row-id` (mission + hash of row text; `futon2.aif.row-id`). An interactive
  turn has no such name.
- **Whether the want was met.** See 4.

So the smallest addition per turn is: **which want the turn was working on**, named so
it can be matched later. If the session is working a mission, that is the mission id and
the row text (from which `row-id` is computed). If it is not, some other stable name of
the hole (a file-and-declaration hash, a ticket id); I do not know what M-pattern-donkey
has available, and this is undecided on the War Machine side too.

With that one field the session history becomes the same graph `want_cascade.clj`
builds: wants and patterns as vertices, an edge for each applied or adapted use. Its
connected pieces are cascades in the code's sense, and the joins fall out without
recording them.

"Which earlier pattern's THEN the current one took up" would be an edge between
occurrences. The entry's `:arrangement` has such edges (`:precedes`), but today they are
derived (occurrences on the same row, in text order), not read from anything an agent
said. Recording it would be new information the War Machine does not yet consume. I
would not add it before the want name.

## 3. What would the War Machine require of an offered cascade, and where would it enter

There is no entry point for an offered cascade. A cascade is recomputed from a
recruitment on each click; nothing reads a candidate cascade file. That is unbuilt.

What exists, and where an interactive history can already land:

- **Test history** (`pattern -> {:stood n :refuted m}`), read by the score. Built by
  `want-cascade-testing/test-history` from records `{:cascade-id :raw-sha256 :kept
  [{:row :pattern :outcome :evidence [{:path :quote :sha256}]}]}`. `outcome` is
  `stood | refuted | not-testable`, decided from two separate observations
  (`outcome-of`): is the regularity in effect at that place, and is the trouble its test
  sentence predicts seen there. The runner reads these through
  `full_loop_runner/want-test-history` from `:test-history-records`; its docstring says
  no production store of such records exists yet.
- **Application events**, schema `:wm/pattern-application-v1`
  (`pattern_application.clj` `event`): `:mission :row-id :row-text :pattern
  :manifest-sha :outcome :witness :by :at`, outcome one of your four words; a rejection
  must carry `:prediction-errors`. It is refused unless a recruitment manifest recruited
  that pattern for that row. The record says (2026-12-04) that nothing writes these
  events while work is done.
- **`used-toward`** joins an applied or adapted event to a closure of the same row
  (`row-closure`: which commit ticked it). Joe ruled this the promotion bar (D15):
  recruited, applied or adapted, and a closure observation.

So the route that needs the least new code: an interactive turn that names a mission row
writes a `:wm/pattern-application-v1` event. Two obstacles, both real:
(a) the event requires a recruitment manifest that recruited that pattern for that row,
and 驴's pick is not a recruitment; either 驴's pick is recorded as a recruitment of a
different kind, or the requirement is loosened for interactive use. Undecided.
(b) an application event is not a test record: "applied" says the agent used the
pattern, not that the regularity stood. The score reads stood/refuted, not applied.

## 4. A finding from E-interpret-at-the-click that bears on recording

Two, both negative.

- The D15 inventory (2026-12-03) found recruitment attested, closure attested by git,
  and nothing in between: no record that a pattern was applied, and nothing tying an
  application to the row closing. Your `pattern_use` is the first live source of the
  middle record. It becomes joinable only if it names the row.
- In the test pilot (2026-12-03) a reader asked to say "stood or refuted" chose refuted
  when the pattern's remedy was simply not built yet (48 of 49 refutations). The fix was
  to ask for two observations separately and derive the outcome. The parallel for
  interactive use: "applied" from the agent that was shown the pattern is a self-report
  about use; it does not say the trouble the pattern predicts went away. "Effective" in
  C9 needs an observation after the turn (the want closed, the next turn did not reopen
  it, the operator's reply), made separately from the use word.

Also: `pattern_application` is described in its own docstring as non-causal evidence.
Nothing built so far shows that applying a pattern caused a row to close.

## Short answer for C9

Record per turn the want being worked on (mission + row text where there is one). Then
a "cascade with an interactive history" is a connected piece of the want/pattern graph
over applied and adapted uses, with closure observations, and it can be offered as
application events and, where a separate observation exists, test records. The offer
route into a click (a place where a click reads them) is unbuilt on both ends: no
production store of test records, and nothing writes application events.
