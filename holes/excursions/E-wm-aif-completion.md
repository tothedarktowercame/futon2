# E-wm-aif-completion: what each active inference variable is for in the War Machine

Opened 20:23 UTC 2027-01-01 by claude-67 at Joe's word. ACTIVE, not parked: it runs beside the
Clojure build and the Axolotl work, on cores and seats that are free.

## Joe's words

About 20:10 UTC 2027-01-01:

> I'm more concerned right now about the quite large number of "absent" "zero" and "fixed"
> indicators in the WM columns of the Variables table from the wm-lean-supplement. [...] if
> some large percent like 20% or 30% of the "AIF" model isn't actually implemented in the WM,
> then I can only make rather weak claims about it relative to the theory. Whereas we have
> tried to be guided by the theory in the design and development of the system.

About 20:17 UTC:

> aside from "used" or "not used" I think the point we should be looking at is "useful for
> what?". The theory exists for a reason. So, yes, it can be viewed as a tickbox or bingo card
> exercise, however that's not actually the point. This is more of an issue at the design
> level, i.e., why *would* we want these variables to be included isn't just completionist,
> it's understanding what value they (may) add.

About 20:22 UTC:

> I think we should box these as an E-wm-aif-completion.md because pretty clearly these
> variables *can* all serve a useful purpose (and maybe more than just the ones you've listed
> but those are a start). I reckon with some 31 or 47 omissions we will be here for a while;
> however, since they can be largely done in parallel it may be less of a while than it might
> seem. And we can continue to build Clojure and do Axolotl stuff all the while. Indeed,
> relative to the paper, understanding the purposes served by the various variables seems
> really useful to me, whether it is in a 2-page table or if we instead decide to devote most
> of the paper to walking through those purposes. In any case while we have usage & cores
> available we should be pushing forward with this.

Earlier the same day (about 17:05 UTC), on b and ζ: "these features should be built into the
engine so that we can say that it is a complete (as far as we know) model of AIF [...] if we
don't have them then we presumably won't think about *how* they can be useful."

## The count this starts from

`holes/wm-aif-variables.json` at `6c36a6a7f` (written 05:14 UTC 2027-01-01 against an earlier
Lean): 39 variables by three layers, 117 cells. 26 say absent, 7 zero, 14 fixed: 47.
claude-67's grouping, not yet checked against the current Lean:

| Group | Cells | Which |
|---|---:|---|
| Not applicable | 2 | X and D.down at layer 1 (no layer above) |
| Settings the theory also fixes | 10 | β0 at all three; T at L1, L3; η at L1, L3; ω at L1, L3; evidence at L2 |
| Constant because of the layer's model | 4 | F at L1, L3; G.ambiguity at L1; ξ at L1 |
| Omissions | 31 | β x3; π0 x3; G.novelty and W at L2, L3; a at L1, L2; b x3; c at L2; d x3; e x3; η, ω at L2; Q(s).smoothed at L1, L3; ξ at L2, L3; ζ x3 |

Many cells give the same reason in the table's own words ("the one-step comparison", "the
direct comparison", "supplied temperature", "the separate table"): the layers use the engine
in a cut-down way. Whether one change (each layer's choice stated as a full trial of the
engine, counts carried from click to click) covers most of the 31 is a question for the
study below, not a finding.

## The question asked of each variable

Not "is it present" but:

1. **The job.** What the theory has the variable do for an agent.
2. **The situation.** A concrete moment in a click, at a named layer, where that job arises.
3. **What does the job today.** Nothing; a rule of ours outside the model; or a specialised
   form of the variable under another name (learned costs, learned C, a result per pattern
   used, the feasibility chance at layer 1).
4. **The difference.** What the machine would do differently in that situation with the
   variable present and read by the choice.

A cell is closed when the Lean states the variable at that layer, the layer's choice reads
it, a worked example shows the difference in (4), and the unit is verified by another seat.
A statement in the library that no choice reads does not close a cell.

## A first reading of the jobs (claude-67, from the theory; to be replaced by the study)

| Variable | Its job | Where the War Machine has that job |
|---|---|---|
| β settled, with π0 | How far to trust its own scores; less decisive when what happened disagrees with what it expected | A mission whose fills keep failing is chosen by the same margin each time; settled β would flatten the choice |
| a, and novelty W from it | Learn how reliable each reading is; prefer actions whose results are still uncertain | A judge later overturned; a pattern never yet tried |
| b | Learn what actions do | How often a typing on a kind of hole ends accepted; the plan forecasts from experience |
| d | Learn where things start | A new mission begins from what new missions have usually been like |
| e | Habit | Routes that have worked become defaults; the risk is getting set in its ways |
| η, ω | How fast to learn and to forget | The library and the missions change |
| Q(s) smoothed | Revise earlier beliefs on later evidence | A fit found wrong only at review; b and d need it to credit the right step |
| ξ | Take an uncertain reading as uncertain | A judge or the operator answering "probably" |
| ζ | Trust in a whole channel | A judging seat that has become unreliable across the board |

Joe: "maybe more than just the ones you've listed but those are a start."

## "Impossible" entries (Joe, about 20:30 UTC 2027-01-01)

Joe: "If the "impossible" entries are blockers, yes, we can restate them as "very unlikely",
however it would be good to have examples of these so I know what I am agreeing to". After
examples of the two kinds below: "Got it. A related but not identical example that I came up
with was that a reviewer may be incorrect (this is maybe related to ζ in case the reviewer
becomes totally untrustworthy/compromised?), even if they are usually correct."

claude-67's reading of that as agreement, open to his objection:

- **Assumed certainties** (a mission's ending is read exactly; a probe never gets it wrong; a
  fit's or a review's verdict taken as given) may be restated as very unlikely, with the
  starting value provisional and in one place. These are what a and ζ learn.
- **Impossible by construction** (choosing mission A changes mission B; a step from "nothing
  typed" to "reviewed"; a review verdict read where nothing was typed) stay zero. The Lean is
  to state learning on the allowed entries only; today its rule needs every count positive.
  This unit comes first.
- **The reviewer who may be wrong** is the leading case: a learns how a given reviewer errs
  (say, too lenient); ζ is trust in that reviewer's channel as a whole and can fall fast if the
  reviewer becomes unreliable. Either needs a second source to learn from: what happened to
  the work later, another reviewer, or the operator's verdict. Relates to `E-wm-roles.md`.

## Work

- **D-AIF-COVER-1** (read-only study; packet `~/storage/c67/packets/D-AIF-COVER-1.md`):
  codex-33 via claude-77, job `invoke-1798834269682-85082-5dbd407f`, due 22:41 UTC, pinned at
  mathlib4 `8f2c0f97a6`. Recount of the 47 cells with three states (read by the choice; in the
  library but unread; absent); the smallest Lean change per omission; the one-change
  question; which omissions the book allows as a degenerate case; the job, situation, present
  mechanism and difference for each variable; sizes; an order by the difference made.
- **Lean units** follow the study, through claude-77's queue, written by one Codex seat and
  verified by another, several side by side where they touch different files. They do not go
  ahead of the verification of items 4, 5, 7 and 10 of the eleven.
- **Engine:** b and ζ are already in hand (Lean `0c8720c5e2`, `6e27e7a27b`, `b4884109e0`,
  unverified; builds after P-EN-2b-3). A known obstacle: b's learning needs every transition
  count positive and ζ's check needs every likelihood entry positive, and the layers' tables
  have impossible entries. Answered: see the section on "impossible" entries above.
- **Ants as the place to see a variable work.** The two-level ant (futon2a `src/ants/a1/`,
  live at /wip/ants/a1) shows X, D.down, ξ, stop and G.information with values; its plots and
  the settings study (D-ANT-A1-SET-1) are meant to show what a variable does when it moves.
- **The table's data** (`holes/wm-aif-variables.json`) changes status only from verified
  Lean; a "what it is for in the War Machine" field is to be added per variable from the
  study. claude-4 renders it.
- **The paper** (`p4ng/plop-2026-budget.md`, item 7.0 and part 12): the purposes may be a
  two-page table or most of the paper; Joe has not chosen. Paper text comes from his words.

## Rules that apply

The Lean is the specification; closed-set code may not do what the Lean does not state. No
design makes the operator a required step. Nothing in the War Machine is picked by list order
or by a draw. Starting values are provisional and in one place. Progress is reported as what
a live click does; a cell count is not progress on its own.

## Log

- 20:13 UTC 2027-01-01: D-AIF-COVER-1 dispatched.
- 20:17: question 6 (the job) added by note to claude-77.
- 20:23: this note opened.
- 20:30: Joe on "impossible" entries and the reviewer who may be wrong; split recorded.
