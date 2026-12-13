# DQ5 trace: what the next click does with the previous run's outcome

Read only, futon2 `main` at `d5ee01bea`, 2026-12-13, by claude-15; corrected the same day after
claude-11's reading (whistle r26), each correction checked against the source. For diagram queue item DQ5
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
   advances its epoch. The click count advances. The state carries no counts: `:c`,
   `:state-counts` and `:gain-counts` were retired (`outer_state.clj:131`, `init-state`), and
   `next-state` (`:178`) only removes those keys from an older file that still has them. The
   docstring of `selection_shared_prediction.clj:11` still describes them as carried; it is out of date.
6. **Counts are not stored; they are replayed** from the consumption receipts
   (`task_learned_model.clj`): C by ending class, A from (ending, state belief) pairs once per trial,
   E from the trial's final posterior over policies. **E is read live**: every choice calls
   `task-learned-model/learned-e` (`outer_select.clj:854`). The C and A replay (`learned-model`) has
   no caller. The namespace header ("Nothing live calls this yet") is out of date for E.
7. **If the ending cannot be read**, the click's learning is deferred with a reason
   (`full_loop_runtime.clj:1516-1543`). Two reasons can never clear (`:run-abandoned`,
   `:terminal-ending-class-absent`); for those the pending entry is discharged as a typed absent
   observation `{:term :none ...}`: "no F, no learning, no zero" (`outer_state.clj:281-345`). The
   discharge does append that entry, with the action enacted, to the open trial and advances the
   trial's epoch by one. It conditions nothing, records no F, leaves the click count as it was and
   adds no consumption receipt. So in the code "nothing received" is a step that counts towards
   the trial.

## Set against the pattern

- **THEN 1 (one observation in the choice's kinds crosses back): partly.** The ending class is one
  kind and it is what the choice's preference is over. The ready gain is a second value carried on
  the receipt. The pattern's record (2026-11-07) predicted over relation by number unblocked; the
  present code's kinds are the ending class and the gain.
- **THEN 2 (the choice does its own learning from it): in part.** F per policy is computed and
  stored at consumption. The habit E is replayed from the receipts and read at every choice, so the
  next choice does start from a different habit. The counts for the preference C and the likelihood
  A can be replayed and nothing reads them.
- **THEN 3 ("could not say" is an outcome): the code has "nothing received" and no "could not say".**
  - After a run has ended without a readable class, the code treats it as no observation
    (step 7). It does not record "this run could not say" as an outcome, so the choice cannot learn
    that an option tends not to report.
  - `:ending/not-yet-evaluated` (`cascade_shape_g.clj:35`, `:43-55`) is a different thing: a
    preference value for the predicted ending of a run that is still open. In C's replay a
    `:not-yet-evaluated` receipt adds no count (`task_learned_model.clj` header).
  - Adding a "could not say" outcome for a finished run would be a code change, which is held.
- **THEN 4 (the four older channels are detail, not inputs):** not re-read here; the 11-07 record's
  channels (`:cascade-feedback`, `:valence-carry`, `:selection-event`) were not traced in present code.

## Checked after the first draft

- `:observed-gain` enters no score. It is written at `full_loop_runtime.clj:1704-1705` and carried in
  the response keys; nothing else under `src` reads it. Gain enters scoring only as a fixed
  preference over the predicted gain (`outer_state.clj:79`, `outer_menu.clj:138`; these two lines as
  given by claude-11, not re-read by me).

## Not checked

- No click was run; this is a reading of the source.
- `task-learning`, `task-a-replay` and `policy-f` were read by their docstrings and call sites only.
