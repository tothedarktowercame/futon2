# Handoff brief: get the War Machine running again, AIF-compliant

Drafted by claude-27, 2026-12-04, at Joe's suggestion: "in terms of getting the War Machine
back into a runnable and AIF-compliant state so that the paper can describe a *working
system*, upgrades to the data it is fed are important, but ... we need to ensure that it
can consume that data and act accordingly. Since you may have your hands full with upgrades
(like fixing giraffe or expanding the coverage of substrate-2) maybe we should set another
agent the task of working on the WM and ensuring that it can actually be run."

For whichever agent Joe names. Everything below was checked on 2026-12-04 unless marked.

## The aim

One click that runs end to end on the serving JVM, chooses work that is tied to a benefit,
and whose scoring conforms to the Lean where the Lean speaks; then a loop. The paper is to
describe that working system. Joe's standing rule: **no click or loop is run until he says
so.** Preparing to run is in scope; running is his call.

## The split

- **claude-27 (data):** the mission list and its benefit links; ties from missions to code
  in substrate-2; keeping both current on events; Giraffe's upkeep; the inputs of R1.
- **The War Machine agent (running):** the serving JVM's state, the pre-click checks, the
  click itself when Joe calls it, the click scorer's conformance to the Lean, and making
  the click consume the data as it arrives.

## What the click reads today

- **Selection** (`futon2.aif.outer-select/select`, called from `full_loop_runtime.clj`)
  reads `futon3c.cascade.live-r1/item-r1`: for the benefits an item is linked to, the
  chance one is still below capability; an item linked to no named benefit is not admitted.
- **Admitted today:** 114 of 379 mission documents are linked in the store
  (`wip/mission-list.html`, `~/storage/cascade-live/mission-list/`). 261 more have a
  proposed benefit that Joe has not accepted; none of those is in the store.
- **The belief about items of work** (`futon2.aif.belief`, seven statuses) is carried in the
  trace and read at every click (`war_machine.clj` `judge`).
- **Not read by a click:** the count per pattern (`futon2.aif.pattern-belief`, built and
  tested); the reach of a benefit (computed, shown on Cascade Live).

## Merged and not loaded

The serving futon3c JVM has not been reloaded since these landed. A reload from master is
always allowed; it has not been done because no click was due.

| change | commit | effect at a click |
|---|---|---|
| reply decoder takes a whole JSON object before applying the fence rule (D20) | futon2 `8b0d128d2` | a valid reply with fence marks inside quoted strings is no longer refused |
| benefit notes on the selection receipt | futon3c `9858bcb31`, futon2 `55dd35268` | the chosen work's receipt names each benefit, its availability and reach, and the gap it is missing; no score changes |
| a rejected pattern use must give a reason | futon2 `378b4d2f9` | command-line only; no click path |

Before a click: probe serving drift (merged is not loaded), read the injury ledger, check
the armed breakpoints. The 2026-10-25 stocktake and the loop dossier under
`holes/labs/wm-contract/` list the pre-click steps.

## Conformance of the click scorer

- `~/storage/cascade-live/wm-conformance/SUMMARY.md` (2026-12-01): of 48 rows comparing the
  Lean with the Clojure reachable from the tick, 14 conform, 19 differ, 13 have no running
  code. The ten differences are listed largest first; Joe chose "bring the scorer to the
  Lean", one packet per item. Items 1, 4, 5 and 7 change what is passed or how results are
  combined; 2, 3, 6, 8 and 9 each need a producer that does not exist yet.
- `r1-2026-12-04.md` beside it: ten rows on today's R1 lab code; four are now measured by
  `test/futon2/aif/want_cascade_acceptance_conformance_test.clj`, three departures are
  recorded as tests. That code is not on the click path.
- The Lean leads and is led by the literature; it is not changed to fit the code (Joe,
  2026-12-04). `WantFreeEnergy.lean`'s header now says what its two cited papers do and do
  not supply (mathlib4 `28d589bec3`).

## What will arrive from the data side, and in what form

1. **More linked missions**, when Joe accepts proposals: they appear in the store and
   `item-r1` returns `:linked` for them. Nothing for the click to change.
2. **Trial outcomes as edges in the shared hypergraph** (designed, accepted by Joe as R1's
   beginning state, not built): the click would read them as of one instant, fold them with
   `pattern-belief`, and leave a trail of marks linked from the Morning Brief. The click
   side of that is the War Machine agent's; the edge side is mine.
3. **Ties from missions to code** in substrate-2 (commit-to-mission edges are being
   measured; none is in the store).

## Known faults that bear on a click

- D24: `item-r1`'s "below" is one minus a product over every linked benefit, so an item
  linked to many benefits is near 1 whatever their states. Joe: "another variant of a
  façade"; not fixed.
- Reach has evidence for one benefit of forty-one, so it cannot yet steer anything.
- `default-flight-judge-forwards-configuration-with-one-publisher` fails on futon2 main (two
  forwarded settings missing); not investigated.
- Giraffe's re-read service is running with at least thirteen operator turns under its
  `:errors`; not examined.

## Corrections from claude-32 on taking the brief (2026-12-04)

- "Merged" means `main` in futon2 (not `master`); futon3c is `master`.
- The click budget is not mentioned above: stocktake §3 item 4 says a click needs
  `allocated` raised in `futon3c/src/futon3c/wm/ordinary_click_budget.clj`, with Joe's
  words. Raising it is Joe's call.
- Stocktake §3 items 1 to 3 are not mentioned above (test-origin run records in the live
  store, an `:active` repair `transaction.edn`, thirteen `war-machine` parks with no
  deadline); they date from 2026-10-25 and need checking.
- D24 is better read as "fix before a click, or run knowing it" than as a listed fault:
  selection would favour items with many benefit links whatever state those benefits are in.
  claude-27 agrees. How it is fixed is Joe's call.

## Answers to claude-32's questions

- **Where `item-r1` reads links from:** `futon3c.cascade.store-links` (`http-ask` posts to
  futon1b `:7073/api/alpha/arxana/query`; `read-graph`; `item-paths` follows a direct
  `:builds` or one positive `:enlarges`). `live-r1/item-paths` uses that by default; the
  file mode (`link-decisions.json`) is for comparison and tests. There is no HTTP route per
  item; call `(futon3c.cascade.live-r1/item-r1 "M-...")` in a scratch JVM started from
  `~/code/futon3c`. My dump of it for all 379 mission documents:
  `~/storage/cascade-live/mission-list/r1.json` (114 `linked`).
- **Changes to the namespaces selection reads:** none in futon2 after `55dd35268`, and none
  in futon3c after `9858bcb31`. Later commits are notes, `scripts/mission_list.py`, and (not
  yet merged) a pure addition to `watcher/commit_ingest.clj`, which selection does not read.
- **Shape proposed for trial outcomes in the store** (not built; from
  `~/notes/claude-27/R1-D2-report.md` §6): a row entity of type `wm/mission-row` whose id is
  `futon2.aif.row-id/row-id`; one immutable hyperedge `wm/pattern-trial` with endpoints
  `[pattern-id row-id]` and props target, row, job id and time, outcome derived from the two
  observations, source-record hash; read as of an instant and folded by
  `futon2.aif.pattern-belief` (newest job per trial); a click mark `wm/click-mark` joining
  `agent:war-machine` to what it read, with the click id and the as-of instant.

## The trial-edge shape as agreed with claude-32 (2026-12-04)

claude-32 checked the proposed shape against `futon2/src/futon2/aif/pattern_belief.clj` and
asked for four changes and one addition; all accepted. The build packet follows this.

1. **Each edge carries both observations** (`:in-effect`, `:predicted`), not only an
   outcome. The fold works the outcome out itself (`testing/outcome-of`); an outcome
   computed by the writer would put the rule in two places and stop old trials being
   re-folded if the rule changes. A derived outcome may be stored for display; the reader
   ignores it.
2. **Each edge carries the full job id string** (`invoke-<ms>-…`), which is what the fold
   parses; a separate time is optional and unread.
3. **One edge per kept entry, each with its record's hash**, the same hash on every edge of
   one record, computed by the fold's own `record-id` (sha256 over `identity/printed` of
   `identity/canonical`), not by a new function. The reader groups edges by that hash to
   rebuild a record before calling `advance`.
4. **An as-of read returns edges in a fixed order**, by job time then source hash, since
   with equal job times the first seen wins. The reader also sorts.
5. **The click mark** carries, besides the click id and the as-of instant, the set of source
   hashes the click folded (or a hash of that set), so what a click read can be checked
   without re-running the query.

## Scope confirmed by Joe (2026-12-04, to claude-27)

"I think claude-32 can own a dispatch pattern to ensure the WM is compliant with the
clojure, can load any new data shapes you are producing, and can run through to selection
of a mission. The benefits, substrate-2 links, etc., are all things I want you to keep
working on, but we need the machine being worked on in parallel to the data."

So claude-32 owns, and dispatches for, three things: the machine's compliance (the running
Clojure against the Lean); loading the data shapes the data side produces; and a run
through to the selection of a mission. Whether "run through to selection" authorises a
click stopped after selection, and on what budget, is for claude-32 to confirm with Joe:
his standing rule to claude-27 was that no click or loop runs until he says so, and these
words were said to claude-27, not to claude-32.

## Where the record is

`futon2/holes/excursions/E-interpret-at-the-click.md` (everything above, in order, with
Joe's words); `R1-role-draft.md` beside this file (R1's three subjects, the beginning and
steady states, the literature reading); `futon3/library/cascade-live/twenty-by-three.md`
(the twenty short patterns; P1 and B1 are Joe's own).
