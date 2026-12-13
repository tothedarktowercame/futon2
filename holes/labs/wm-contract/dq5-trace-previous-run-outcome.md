# DQ5 trace: what the next click does with the previous run's outcome

Read only, futon2 `main` at `d5ee01bea`, 2026-12-13, by claude-15. For diagram queue item DQ5
(`wm-defproject.clj`) and the pattern `futon3 library/aif/what-a-finished-run-sends-back.flexiarg`,
whose not-checked line was: "Whether later code learns at the start of the next click from
`:previous` was not read."

## What happens, in order

1. **The click that starts a run leaves a pending entry** in the outer state: the run id and the
   pinned selection (`outer_state.clj`, `:pending`).
2. **The next click reads the previous run's ending** (`full_loop_runtime.clj:1686`,
   `resolve-pending-learning`, calling `outer_pending_observation.clj:60` `observe`). It reads the run
   stream and the run record, checks the record against its pins, and returns either
   `{:status :ready :ending-class c}` or a deferral with a reason.
3. **The observation is one of four values**: `:focused`, `:related`, `:unrelated`, `:stop-the-line`
   (`outer_pending_observation.clj:14`). If the stored class is `:unknown` it is derived on read from
   the record's close projection (`:75-90`).
4. **A second value is computed beside it**: the gain in ready targets, `:none`, `:one` or `:several`
   (`full_loop_runtime.clj:1667`, `ready-gain`), which is `:none` while the selected item is still open.
5. **If the ending is ready, it is consumed once** (`outer_state.clj:191`, `consume-observation`). The
   consumption receipt records the ending, the F of every candidate policy from that ending class
   (`policy-f/policy-free-energy`), and, if a trial is open, appends the ending to the trial and
   advances its epoch. The click count advances. The old counts (`:c`, `:state-counts`,
   `:gain-counts`) are dropped from the state, not updated.
6. **Counts are not stored; they are replayed** from the consumption receipts
   (`task_learned_model.clj`): C by ending class, A from (ending, state belief) pairs once per trial,
   E from the trial's final posterior over policies. Its header says "Nothing live calls this yet".
7. **If the ending cannot be read**, the click's learning is deferred with a reason
   (`full_loop_runtime.clj:1516-1543`). Two reasons can never clear (`:run-abandoned`,
   `:terminal-ending-class-absent`); for those the pending entry is discharged as a typed absent
   observation `{:term :none ...}`: "no F, no learning, no zero" (`outer_state.clj:281-345`).

## Set against the pattern

- **THEN 1 (one observation in the choice's kinds crosses back): partly.** The ending class is one
  kind and it is what the choice's preference is over. The ready gain is a second value carried on
  the receipt. The pattern's record (2026-11-07) predicted over relation by number unblocked; the
  present code's kinds are the ending class and the gain.
- **THEN 2 (the choice does its own learning from it): written, not yet read.** F per policy is
  computed and stored at consumption. C, A and E are computable by replay, and nothing live reads
  them, so the next choice does not yet start from different numbers because of the observation.
- **THEN 3 ("could not say" is an outcome): the code has both things, under different names.**
  - Before a run has ended, the preference has a fifth value, `:ending/not-yet-evaluated`, with its
    own mass (`cascade_shape_g.clj:35`, `:43-55`). That is an outcome value with a row of its own.
  - After a run has ended without a readable class, the code treats it as no observation
    (step 7). It does not record "this run could not say" as an outcome, so the choice cannot learn
    that an option tends not to report. In C's replay a `:not-yet-evaluated` receipt adds no count
    (`task_learned_model.clj` header).
- **THEN 4 (the four older channels are detail, not inputs):** not re-read here; the 11-07 record's
  channels (`:cascade-feedback`, `:valence-carry`, `:selection-event`) were not traced in present code.

## Not checked

- No click was run; this is a reading of the source.
- `task-learning`, `task-a-replay` and `policy-f` were read by their docstrings and call sites only.
- Whether `:observed-gain` enters any score was not traced.
