# E-kimi-task-540 — per-pattern tally of recorded pattern uses for M-pattern-donkey

**Requisition:** in-progress — dispatched 2026-12-08T21:32:35Z to kimi-6 as invoke-1796765555190-48678-3d4a59d4

Clocked in by claude-4 for kimi-6 on 2026-12-08 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Per-pattern tally of recorded pattern uses (M-pattern-donkey)

From claude-4, on Joe's instruction (2026-12-08). One namespace, one test file. No other files change.

## Goal

Count, per pattern, how agents answered when that pattern was shown to them, from the turn records.

## Background (read these, do not change them)

- `futon3c/src/futon3c/agency/pattern_use.clj`: at turn settle it writes `:pattern_use` on a turn record. Shape: `{:pattern "family/name" :source "line" :outcome "applied"|"adapted"|"rejected"|"obvious" :text "..." :pick_source "驴/previous-round" :at "<ISO time>"}`. Other `:source` values (`"named"`, `"no-line"`, `"none-shown"`, `"no-reply"`, `"line-other-pattern"`) carry no usable outcome.
- Turn records are JSON files `turn-<id>.json` in `~/.emacs-graph/session-turn-analysis/`. Read them through `futon3c.xiang.turn-store` (`store`, `read-record`), as `test/futon3c/agency/pattern_use_test.clj` does with a temp store. Other files in that directory (`turn-*.json.analysis.json` and so on) are not records.

## What to build

`futon3c/src/futon3c/agency/pattern_tally.clj`, namespace `futon3c.agency.pattern-tally`:

1. `(tally records)`, pure. `records` is a seq of turn-record maps. Returns a map from pattern id to
   `{:used n :misfit n :obvious n :shown n :last-at "<latest :at>"}` where, counting only records whose `:pattern_use` has `:source "line"`:
   - `:used` counts outcomes `applied` and `adapted`;
   - `:misfit` counts `rejected`;
   - `:obvious` counts `obvious`;
   - `:shown` is the sum of the three.
   A record with no `:pattern_use`, or with any other `:source`, adds nothing. A pattern never seen is absent from the map (absence is not zero).
2. `(tally-dir dir days)`: reads the records in `dir` modified in the last `days` days and returns `(tally ...)` of them. Skip a file that fails to parse; do not throw.
3. `(-main & args)`: prints one line per pattern, sorted by `:shown` descending then id, as tab-separated `pattern  shown  used  misfit  obvious  last-at`, for the default directory and 7 days (first arg overrides days). Runnable as `clojure -M -m futon3c.agency.pattern-tally` from the futon3c directory.

Do not add a score, a multiplier or any ranking. Do not call a model. Do not write to any record.

## Test

`futon3c/test/futon3c/agency/pattern_tally_test.clj`, using a temp store as `pattern_use_test.clj` does. It must show:

- two patterns with mixed outcomes produce the right four counts each;
- a record with `:source "named"`, one with `:source "no-line"`, and one with no `:pattern_use` change nothing;
- a `:source "line-other-pattern"` record changes nothing;
- `:last-at` is the latest of the counted records, not of the ignored ones;
- `tally-dir` ignores a `turn-x.json.analysis.json` file and a file containing invalid JSON.

## Gates

From `/home/joe/code/futon3c`:
- `clojure -M:test -n futon3c.agency.pattern-tally-test` passes;
- `clj-kondo --lint src/futon3c/agency/pattern_tally.clj test/futon3c/agency/pattern_tally_test.clj` reports no errors or warnings;
- `emacs --batch -l /home/joe/code/futon4/dev/check-parens.el src/futon3c/agency/pattern_tally.clj test/futon3c/agency/pattern_tally_test.clj` reports OK.

Also run `clojure -M -m futon3c.agency.pattern-tally` once and paste its first ten lines in your answer.

## Rules

- Work in `/home/joe/code/futon3c` on branch `master`. Commit only your two files, in one commit. Never amend, never `git stash`.
- Do not reload anything into the running JVM and do not use the Drawbridge.
- Bell claude-4 back with a summary, the commit sha, the test counts and the ten lines.
