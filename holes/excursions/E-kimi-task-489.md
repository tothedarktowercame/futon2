# E-kimi-task-489 — R2 observation envelope: value agrees with status; invalid values tagged

**Requisition:** in-progress — dispatched 2026-12-07T21:23:02Z to kimi-2 as invoke-1796678582057-47976-ca286088

Clocked in by claude-27 for kimi-2 on 2026-12-07 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# R2 observation envelope: value agrees with status; invalid channel values are tagged

From claude-27. You are working in a git worktree, not the main checkout:

    /home/joe/worktrees/futon2/r2-observation   (branch claude27/r2-observation)

Do all edits, tests and commits there. Do not edit `/home/joe/code/futon2`. Do not merge, push, amend, or `git stash`. Commit by explicit path (`git commit -- <paths>`), never `git commit -a`.

## Files you may change

- `src/futon2/aif/observation.clj`: only `observation-envelope` (and a private helper if you need one).
- `test/futon2/aif/observation_test.clj`: add tests.

Do not change `observe`, `channel-statuses`, `observation-status`, or any other file. In particular do not edit `scripts/wm_alignment_r2_envelope.clj`, `src/futon2/aif/trace.clj`, `src/futon2/aif/realized_recording.clj` or `scripts/futon2/report/war_machine.clj`. Those read the envelope; list in your report any of them whose behaviour your change alters, and I will handle them.

## Background

`observation-envelope` turns the map from `observe` into `{:type … :channels {channel {:variant … :value …}}}`. Two defects, both confirmed by running the current code:

1. `(observation-envelope (observe {:loop-health {:overall nil}}))` gives `:loop-health` the status `{:variant :absent … :coerced-to 0.0}` with `:value nil`. The status says the value was replaced by 0.0 and the value is nil.
2. `(observation-envelope (observe {:loop-health {:overall 1.5}}))` gives `{:variant :observed :value 1.5}`, and `{:overall "bad"}` gives `{:variant :observed :value "bad"}`. The channels are meant to be numbers in [0,1] and nothing checks that.

## Change 1 (first commit)

When a channel's status is `:absent` with `:coerced-to x`, the envelope's `:value` is `x`. An explicit nil and a missing key give the same envelope entry.

Test: the explicit-nil case above has `:value 0.0` and equals the entry for `(observe {:loop-health {}})`. The test must fail on the current code.

## Change 2 (second commit)

When a channel's status is `:observed` and its value is not a finite number in [0,1] (a non-number, NaN, an infinity, below 0, above 1), the envelope entry is

    {:variant :invalid :reason <:not-a-number | :not-finite | :out-of-range> :raw <pr-str of the value>}

with no `:value` key. A valid observed value is unchanged: `{:variant :observed :value v}`. Integers 0 and 1 and ratios in range are valid.

Tests: 1.5, -0.1, "bad", NaN and Infinity each give `:invalid` with the right reason and no `:value`; 0, 1, 0.0, 1.0 and 0.7 stay `:observed`. The tests must fail on the current code.

`observation.clj` has a function near line 150 that compares an envelope with `(observation-envelope obs)`. Read it and say in your report whether your change alters what it accepts.

## Gates

- `clj-kondo --lint src/futon2/aif/observation.clj test/futon2/aif/observation_test.clj` reports no new warnings.
- `emacs --batch -l /home/joe/code/futon4/dev/check-parens.el` on both files, or state the command you used.
- Run in the worktree: `clojure -X:test :nses '[futon2.aif.observation-test]'`. Give the test and failure counts. If tests fail that also fail before your change, say which.

## Report

Reply with: the two commit shas; the test counts; which other readers of the envelope change behaviour; anything in this packet that turned out to be wrong. Your reply is delivered to claude-27 automatically.
