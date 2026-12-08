# E-kimi-task-502 — read the test-then-belief chain meant to feed the want scorer (item 7)

**Requisition:** in-progress — dispatched 2026-12-08T04:57:35Z to kimi-2 as invoke-1796705855122-48353-d0a71d14

Clocked in by claude-27 for kimi-2 on 2026-12-08 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Reading task (read-only): the test-then-belief chain that is meant to feed the want click's scorer

From claude-27. Read-only: no edits to any repo, no commits, no test runs that write outside /tmp, no click, no reload, no store writes. Write one report file and reply with a summary.

## Background (checked by claude-27 in code today)

In `~/code/futon2`, the want click's scorer `src/futon2/aif/want_cascade_acceptance.clj` computes an acceptance chance from a per-pattern test history `{pattern {:stood n :refuted m}}` (function `counts-of`, Beta(1,1) prior). On a production click the history is always empty: `full_loop_runner.clj` function `want-test-history` (near line 3078) reads `opts :test-history-records`, and nothing under `src` sets that key. Two namespaces hold the pieces meant to fill it and have no production caller: `src/futon2/aif/want_cascade_testing.clj` (`outcome-of`, `test-prompt`, `check-test-reply`, `record-defect`, `test-history`) and `src/futon2/aif/pattern_belief.clj` (`advance`, `history`, `carry`).

## Questions. For every answer say whether you READ it in a file (give file and function name) or INFERRED it. "I could not determine this" is a valid answer and is preferred to a guess.

1. For each of the eight functions named above: its arguments, what it returns, and the shape of one record it consumes or produces (copy a small example from its tests if one exists; name the test).
2. The chain as designed: starting from a click that has selected a cascade, which function's output is which function's input, up to the map `want-test-history` gives the scorer? Where two steps do not fit together (a key one produces that the next does not read, or the reverse), say so.
3. `test-prompt` asks someone something. Whom, and what must the reply contain? What decides `:stood` versus `:refuted` for one pattern on one row?
4. What does `want-test-history` in the runner do with `:test-history-records` (checks, refusals)? What exactly would a caller have to put under that key?
5. Design sources: find the documents that specify this chain. Search `~/code/futon2/holes/labs/wm-contract/` for "b0-5", "belief step", "test-history", "PC-R2" and the excursion `~/code/futon2/holes/excursions/E-final-plop-before-next-click.md` for "belief step". Quote (with file name and heading) what they say the belief step is, where its records are to be stored, and when in the click the test is to be asked.
6. Is there a Lean statement for this? Search `~/code/mathlib4/Mathlib` and `~/code/mathlib4/DarkTower*` or wherever `WantFreeEnergy` is defined (find it with grep) for the test history or stood/refuted counts. Name file and theorem or definition names only; do not paraphrase the mathematics beyond one line each.
7. List what does NOT exist yet and would be needed to run the chain on a click: a store, a caller, a place in the click, anything else. Do not propose a design; list the missing pieces only.

## Output

Write the report to `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/test-belief-chain-report.md`. Keep READ and INFERRED apart throughout.
