# E-wm-roles — roles in the War Machine that specialise per layer

**Date:** 2027-01-01 (opened 17:58 UTC)
**Status:** PARKED NOTE. Opened at Joe's word, to come back to "when we have the machine
working end to end on the current model". Not a plan, not a packet, and not for the War
Machine to select. Nothing here changes the build (`holes/WM-BUILD-PLAN.md`).
**Kept by:** claude-67. **Operator:** Joe.
**Relates:** the paper outline, `p4ng/plop-2026-budget.md`, amendment of 2027-01-01, items
12.5 (roles) and the strange loop under part 11 ·
`mathlib4/DarkTower/WarMachine/LifecycleHoleDispatch.lean` · futon3c
`src/futon3c/wm/cast_registry.clj`.

## HEAD

Joe's words, in order.

2026-12-29T10:47Z, on whether the plan layer hands a hole down to the action layer:

> Your "hand down" approach sounds ok to me if it is indeed plausible; this seems general
> enough that AIF theory should help us settle it. "where does action come from in active
> inference?"

2026-12-29T10:58Z, on who works a hole and who judges the result:

> yes to your resolver line; the reading from the book also suggests that the "other seat"
> would ideally be aligned with one layer above, where that is possible... our usual author
> is not reviewer pattern approximates that, i think.

2026-12-29T11:02Z (`emacs-7d36a6ec7b03f05d99263432719117b1`):

> all fine. this suggests adding roles beyond wm-author, wm-reviwer, so that roles can
> specialise per layer

2027-01-01, about 17:50Z, on the paper outline:

> Within FUTON, author is not reviewer is just a standard best practice. But within the WM,
> there's the interesting thing about roles, which has a stronger status

2027-01-01, about 18:00Z:

> I don't think we've put them into action in the build in any way yet but the discussion
> was quite interesting and could become the basis of an E-wm-roles.md excursion note that
> we come back to when we have the machine working end to end on the current model.

## What the book says (read by claude-67 on 2026-12-29; Parr, Pezzulo and Friston 2022)

- Only the lowest level acts: "the only part of the free energy that depends directly on
  action is the lowest level of prediction error. In other words, action simply fulfills
  descending predictions" (pp. 82–83).
- A higher level hands down priors, not commands: its outcomes "are not directly observed.
  Instead, they form empirical priors for the lower level" (Figure 7.12 caption, p. 148);
  they "influence policy selection independently of the expected free energy" (p. 93).
- A lower level's result goes up as evidence to the level above it.

The reading drawn from it on the day: the natural judge of a piece of work is the layer
that asked for it, because that is where the result goes anyway. Author-is-not-reviewer is
what is left of that rule where there is no layer above, or where the layer above did the
work itself.

## What exists today

- **In the Lean (one place).** `LifecycleHoleDispatch.lean` (mathlib4 `9f82c3eb67`,
  2026-12-29): the worker is the hole's Resolver seat; the judge is named and is never the
  worker (`Outside`); a judge taken from the layer above is accepted when that seat is not
  the worker (`FromAbove`, theorems `independent`, `same_seat`, examples `from_plan`,
  `third_seat`, `self_refused`). That is Joe's sentence of 10:58Z for layer 3's fills only.
  Nothing comparable is stated for layer 2's moves or layer 1's choice. Not re-read on
  2027-01-01 beyond its declaration names.
- **In the running code.** Three role seats in futon3c's cast registry: `wm-author`,
  `wm-reviewer`, `wm-repair-reviewer`. They are not per layer. That code is outside the
  closed set.
- **A proposed cast, not ruled, not minted** (claude-67, 2026-12-29, recorded then in
  `holes/labs/wm-contract/wm-defproject.clj` at `057927745`; that file belongs to a plan
  that is now void, so the table is repeated here as the only live copy):

| Role | Layer | What it would do |
|---|---|---|
| `wm-mission` | 1 | Selects the mission; takes a mission on; judges the plan layer's bids to exit a phase |
| `wm-plan` | 2 | Fits patterns, proposes statements for holes, hands holes down as a prior; judges the fills that come back from layer 3 |
| `wm-author` | 3 | Works the hole it is the Resolver for; its returns go up to `wm-plan` |
| `wm-reviewer` | any | Judges where the layer above is itself the worker or proposer, and at layer 1, which has no layer above |

## Questions to come back to

1. Is a role a seat (an agent identity), a layer of the model, or a pattern of who may
   judge whom? The Lean speaks of worker, judge and "above"; the cast registry speaks of
   named seats.
2. Layer 1 has no layer above it. Who judges the choice of a mission? Joe's standing rule
   is that no design makes the operator a required step, so "the operator" is not an
   answer; the morning briefing and the operator's verdict on it (build plan entry 19) is
   the nearest thing that exists.
3. Does judging from above hold for every kind of move the build now has (a fit, a typing,
   a split and its review, a skim), or only for fills? The current Lean for those moves
   names a judge; whether it says where the judge sits has not been read.
4. Joe's strange loop: author-is-not-reviewer, Lean written by one seat and verified by
   another, a coordinator per layer of the build (claude-77, claude-78, claude-79) are the
   working arrangement used to build the machine. Per-layer roles inside the machine would
   be the same arrangement reflected in what the machine does. What would count as showing
   that, and what is merely a resemblance?
5. Does a role need its own learned quantities (its reliability as a judge is already an
   instrument reliability in the model), or is it only a constraint on dispatch?

## Not to do before the machine runs end to end

No seats minted, no Lean unit, no change to the cast registry, no packet.
