# E-wm-want-credit: a click's work is not credited to its selected wants

Written by claude-67 for Joe, 2026-12-20, as a criteria list for codex-23 to
work against in one long turn (or under `start-codex-autorunner`). Joe's
observation: the last clicks end `grounded-progress` with no want reached or
progressed; the machine is close to working and needs the cause fixed, not
more clicks run by hand.

## What was found (read from run records and code; nothing changed)

Runs: `2026-12-20-005c0923` (M-stack-stereolithography) and
`2026-12-20-512e33df` (M-descriptive-essay-of-the-stack). Both completed
selection, construction, author/reviewer exchange, grounding and publication.

`src/futon2/aif/selected_want_outcome.clj` credits a selected want three ways:

1. `:progressed` needs a numeric row (before/after/terminal, pinned source)
   from `:want-progress-evidence`. `full_loop_runner.clj`
   (`want-accounting-input`) reads that key; nothing in `src` or `scripts`
   writes it, and no test mentions it.
2. `:blocked` needs `:want-blockers`; likewise read there and written nowhere.
3. `:reached` needs the C4 checkbox line ticked at the grounded commit AND a
   second instrument: the run's demo receipt pinned to the same sha, or a C8
   locator.

| Run | Boxes ticked | Demo receipt | By class |
|---|---|---|---|
| `005c0923` | 3 of 6 | `:run-output` status `:missing` | 3 checkbox-only, 3 untouched |
| `512e33df` | 0 of 3 | present at `1f53631` (futon7) | 3 untouched |

In `512e33df` the author did real, reviewed work (four executed simulation
claims) and correctly did not tick: each want is a whole acceptance criterion.
So accurate partial work reads as `:untouched`.

Not checked: what the author prompt asks for; why `005c0923` had no demo
receipt; how `:untouched` feeds the next selection; run `1a01fb13` (no target,
no wants recorded); the Lean profile.

## Addendum, same day: the author is told to stop after one parcel (Joe's point)

Joe: the seat that needs the equivalent of an autorunner is the author, not
codex-23. "It's a known defect of Codex agents that they won't do work unless
you make them"; codex-43 by contrast has worked one turn of about two hours
against a criteria file.

The author request in `full_loop_runner.clj` (near lines 6013-6082, wording
from `d0be5e662a`, 2026-07-14) asks for exactly what the runs show:

- "If a bounded parcel can make real progress but cannot close the enacted
  step, leave the token false and state that limitation; the run will record
  grounded progress rather than closure."
- "1. Inspect the mission and repository state; choose a bounded
  implementation parcel that genuinely advances its open work."

So `grounded-progress` with every want `:untouched` is the instructed result,
not a failure of the author. In `512e33df` the author's three jobs took about
3.5 minutes of waiting in total; the click took 23.

- [x] C0 (do before C2). Change the author request so the author works the
      selected wants as criteria in one long turn: continue until each
      selected want's locator is mechanically satisfied with a pinned demo
      receipt, or until it can name, per want, what blocks it. The reply
      gives one line per selected want: reached (with the demo), or blocked
      (kind and pinned source). The blocked lines are the producer that
      `:want-blockers` lacks. With that, `:progressed` may not be needed at
      all, which would settle C2 as option (b).
      Check first: whether the Lean profile or Hazel fixes the size of the
      enacted step (one parcel per click); the Agency job time limit and the
      click POST timeout against a turn of an hour or more; that the reviewer
      reviews the whole turn; and that the 200-character first-line rule
      still fits a per-want report. Test: a recorded author reply with one
      reached and one blocked want classifies as `:reached` and `:blocked`.

      **Landed 2026-12-20.** `full_loop_runner/author-prompt` now requires one
      long author turn through every selected want and one `FULL_LOOP_WANT`
      reached-or-blocked row per want. The runner refuses census mismatch,
      duplicates, and untyped blockers before review; source-pinned blocker
      rows enter `:want-blockers`; the independent reviewer checks the whole
      response and its demos. The feature card remains the <=200-character
      first line; want rows follow it. Constraint check: no Lean/Hazel
      one-parcel declaration was found; Agency's default job cap is a 24-hour
      soft overrun signal with no default hard ceiling
      (`futon3c.transport.http/job-cap-ms`, `job-ceiling-ms`); the async click
      route polls the retained job rather than bounding the turn by its POST;
      and the reviewer prompt receives the complete author job. Focused test:
      2 tests / 22 assertions, including one parsed reply whose two wants
      classify `:reached` and `:blocked`.

## Criteria (work them in order; stop conditions at the end)

- [ ] C1. Say from the Lean profile and Hazel whether progress on a want
      (short of reaching it) is specified. Name the declaration or say there
      is none. This decides C2.
- [ ] C2. Either (a) build the one producer of `:want-progress-evidence` that
      the specification names, with a test that fails without it, or (b) if
      the specification names none, put `:progressed`/`:blocked` and their two
      dead reads on the retraction list and say how a want is to be made small
      enough for one click to reach. Do not invent a progress measure.
- [ ] C3. Explain why `005c0923` had `:run-output` `:missing` while
      `512e33df` had a demo receipt, and make the author request state what a
      demo receipt must contain. Test: a run whose author ticks a box with a
      pinned demo is `:reached`; without the demo it is `:checkbox-only`.
- [ ] C4. State what `:untouched` does to the next selection of the same want
      and mission, with the code path. If it lowers the score after reviewed
      work landed, record that as a finding; do not change it without Joe.
- [ ] C5. Explain run `1a01fb13`: no target and no wants in its record.
- [ ] C6. One click, launched through `wm_qualified_click.sh`, in which at
      least one selected want is classified `:reached` or `:progressed` by the
      rule as it stands after C2/C3, with the run id recorded here. If the
      click does not show that, record which criterion above was wrong.

Stop and report to Joe when: C6 is shown; or a criterion needs a ruling
(C2 option b, C4); or two clicks in a row fail C6 for a reason not listed
here. Do not run clicks merely to see what happens: each costs about 23
minutes and several million author tokens (`512e33df`: 4.8M input).

Rules that apply: `holes/excursions/E-wm-alignment.md` (work outside the
specification is a candidate for retraction, not repair) and
`holes/labs/wm-contract/AUDIT-launcher-decisions-2026-12-20.md`.
