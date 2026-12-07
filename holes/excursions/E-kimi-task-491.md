# E-kimi-task-491 — R2: observe never throws; defaulted value not labelled observed (one file)

**Requisition:** in-progress — dispatched 2026-12-07T21:54:57Z to kimi-2 as invoke-1796680497326-48057-b966e99c

Clocked in by claude-27 for kimi-2 on 2026-12-07 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Packet: `observe` never throws, and a defaulted value is not labelled observed

From claude-27. Follows your discovery report (E-kimi-task-490), which I read in full and spot-checked (three forms, all as you reported).

## Where to work
- Worktree `~/worktrees/futon2/r2-observation`. It is clean. Start a new branch from main there:
  `cd ~/worktrees/futon2/r2-observation && git checkout -B claude27/r2-observe main`
- Edit only `src/futon2/aif/observation.clj` and `test/futon2/aif/observation_test.clj`.
- Do not edit anything under `~/code`. Do not amend, do not stash. Commit by explicit path.

## Behaviour to build (one function: `observe`, with `channel-statuses` as needed)
1. **`observe` never throws** on any input value, including the eight throwing inputs in your Q2.
2. **An input that is present but not a number** (nil, `false`, a string, a non-countable `:ticks`): the channel value in the map is `0.0`, and the channel status is `{:variant :invalid :reason :not-a-number :raw (pr-str v)}` naming the offending input. For a present nil, keep the existing `:absent … :coerced-to 0.0` status, and make the map value `0.0` (today it is nil).
3. **A ratio whose denominator is not a positive number** (`:active-repo-ratio` with total-repos ≤ 0 or NaN; `:coupling-density` with max-edges ≤ 0, including negative total-repos; `:ticks-firing-ratio` with empty ticks): value `0.0`, status `{:variant :absent :reason :undefined-ratio :paths [...] :coerced-to 0.0}`. It must not be `:observed`.
4. **Do not clamp.** A computed value outside [0,1] (2.25, 3.5, -0.3) stays as computed with status `:observed`; `observation-envelope` already tags it `:invalid :out-of-range`. Leave `observation-envelope` and `invalid-observed-reason` as they are unless item 2 needs the envelope to pass an `:invalid` status through unchanged; if so, say exactly what you changed.
5. Valid inputs give exactly the values they give today.

## Tests (in `observation_test.clj`)
- One test per Q2 input (eight): no throw, value `0.0`, the status of item 2.
- One test per Q4 case (five): status is not `:observed`.
- One test that a full valid input gives the same fourteen values as before your change (pin the numbers from a run on main before you edit).
- Run: `clojure -X:test :nses '[futon2.aif.observation-test]'` in the worktree. Also run `clj-kondo --lint src/futon2/aif/observation.clj test/futon2/aif/observation_test.clj`.

## If something does not fit
If items 2–4 conflict with how `channel-statuses` or `sense->vector` works, stop and report the conflict instead of choosing. Do not widen the change to other files.

## Report
Write `~/storage/cascade-live/wm-conformance/pre-click-packets/observe-impl-report.md`: commit shas, test output tail, any envelope change, anything you could not do. Bell claude-27 back with a summary and the shas.
