# The workflow around squares and cascades, as institutional statements (IG 2.0)

claude-27, 2026-12-05, at Joe's request: "write up the workflow around squares
and cascades in IG 2.0 so that it can become something that we could step
through interactively as well as via Lean / Clojure."

Form: Institutional Grammar 2.0 (Frantz and Siddiki 2021). I wrote the
component names from memory and have not checked them against the
specification today.

- **Constitutive statement** (says what a thing is): Constituted entity (E),
  Modal (M), Constitutive function (F), Constituting properties (P), Context
  (C), Or else (O).
- **Regulative statement** (says who does what): Attribute, the actor (A),
  Deontic (D), Aim (I), Object (B), Context as activation condition (Cac) and
  execution constraint (Cex), Or else (O).

Each statement has a **status**: *running* (a click does it today), *built*
(code exists, off the click path), *by hand* (done in the worked examples
only), *absent*. And a **stop**: what a person stepping through would be shown
there. The same statements are in `workflow-squares-cascades-ig2.edn` as data.

Worked examples referred to: stop 3a (recruitment), 4a (one fit square), 5a
(four squares glued), 5a.2 (scored), all in this directory, all for row P4 of
`M-typed-memories`.

## Constitutive statements: what the things are

| Id | E | M | F | P | Status |
|---|---|---|---|---|---|
| C1 | A pattern | is | a library entry | with four parts: IF, HOWEVER, THEN, BECAUSE | running (`futon3/library`) |
| C2 | A square | is | a pattern read as a blend | whose ground (BECAUSE) is a regularity, whose two inputs (IF, HOWEVER) are conditions that hold together and pull apart, and whose blend (THEN) is what the regularity yields under both | Lean `ThreeHalvesBlend.Square`; reading in `square-formal-meaning.md` |
| C3 | A want | is | an open row or criterion of the target | quoted with its line, with a closing condition that can be checked | running (`mission_hole_wants`) |
| C4 | A token | is | a name for something that can come to hold | either a thing done, a thing that has to turn out so, a step a regularity yields, or a want's closing condition | by hand (5a); a click's tokens today are only "occurrence done" |
| C5 | A fit square | is | a square fitted to one target | in which each role of the pattern is matched to a particular of the target, with a quote, and the THEN ends in checks | by hand (4a); a click's squares have four texts and no roles |
| C6 | An applied pattern | is | a fit square read for scoring | as the tokens it needs present, the tokens that must be absent, the tokens it makes, and the chance its regularity is in effect here | Lean `CascadeTransition.InterpretedPattern`; producer from a fit square absent |
| C7 | A cascade | is | a set of applied patterns joined on shared tokens | such that every shared token is declared, no token has two makers, and there is no cycle | built (`open_theory/glue`); not on the click path |
| C8 | A plan | is | a cascade together with the things to be done | each thing done being a unit that makes its token with some chance | by hand (5a.2) |
| C9 | The score of a plan | is | its expected free energy G | computed against the want's tokens: a want term, an ambiguity term, less expected information gain | running scorer (`cascade-coapply-g`), fed other tokens today |
| C10 | A regularity in effect | is | a BECAUSE that holds on this target | as shown by its test not refuting it | absent (no test step is built) |

## Regulative statements: who does what, in order

**R1. List the wants.**
A: the reader. D: must. I: list. B: every open want of the target, each with
line and quote. Cac: a target has been chosen. Cex: only from the target's own
text. O: the click stops with "no open wants".
Status: running. Stop: the list of wants.

**R2. Say why each want is open.**
A: the reader. D: must. I: write. B: two statements per want: why it is still
open; why it should be closed. Cac: R1 done. Cex: from the target's text, not
from the library. O: the want goes forward marked "no account of its openness".
Status: by hand (3a). Stop: the two statements beside the want.

**R3. Recruit regularities.**
A: the recruiter. D: must. I: search and keep. B: library patterns whose
BECAUSE, if in effect here, would make the want's openness or its closing what
one would expect, or would bear against the stated way of closing it. Cac: R2
done. Cex: record for each kept pattern its relation, a one-sentence why, a
test that would show the regularity is not in effect here, and a judgement;
never pad a want that has only weak regularities. Search twice: for each want,
and for what one want's closing needs from another want or from a thing to be
done (what lies between wants). A retrieved pattern for which no refuting test
specific to this target can be written is rejected in one line and gets no
square. O: the want is reported as thinly covered.
(Revised 2026-12-05 after stop 5b: recruiting per want only gave one pattern
per want and a nearly flat cascade; full squares for weak matches "made a
generic analogy look more causal than I believe it is".)
Status: built (`want_recruitment_*`, search by BECAUSE), off the click path.
Stop: per want, the kept patterns with relation and test.

**R3a. Draft what the library lacks.**
A: the recruiter. D: may. I: draft. B: a new pattern, all four parts. Cac: R3
found nothing that bears on a want. Cex: written as a proposal, not entered in
the library. O: none.
Status: by hand. Stop: the draft.

**R4. Fit each kept pattern.**
A: the author. D: must. I: write. B: a fit square (C5). Cac: R3 kept the
pattern for a want. Cex: every role has a particular and a quote from the
target; the THEN states what it predicts and its checks; at least one check is
a want's own closing condition; "could fail" names how the regularity might
not be in effect and how the conditions might have been misread. O: the
pattern is marked "not fitted" for this target, with the part that could not
be written.
Status: by hand (4a). A click authors four texts per occurrence without
roles, quotes for roles, or checks. Stop: the fit square.

**R5. State what each fit square needs and makes.**
A: the author. D: must. I: name. B: the tokens the square needs present, any
it needs absent, and those it makes. Cac: R4 done. Cex: a token name is reused
across squares only for the same thing; every token the square reads from
another square is declared as shared. O: the gluing in R7 refuses.
Status: by hand (5a). Stop: needs and makes per square.

**R6. Seal before joining.**
A: the author. D: must. I: seal. B: the fit squares and their tokens, with a
hash. Cac: R5 done for all kept patterns. Cex: before any gluing or scoring is
run. O: results from unsealed squares are not accepted as a prediction.
Status: by hand. Stop: the hash.

**R7. Join the squares.**
A: the gluer. D: must. I: join. B: the applied patterns and the wants into one
cascade (C7). Cac: R6 done. Cex: refuse undeclared sharing, two makers of one
token, and cycles; say which. O: the refusal goes back to the author (R5); no
order is guessed.
Status: built (`open_theory/glue`), off the click path. Stop: the order
between squares; or the refusal.

**R7a. Ask of each thing to be done whether it can be done as stated.**
A: the planner. D: must. I: check. B: every token that no square makes and
that the plan counts as "done by the work". Cac: R7 joined. Cex: for each, say
whether the thing exists already, can be done as stated, or rests on something
not yet known to exist; give the file or record looked at. O: the token is
marked "not known to be doable" and every want that depends on it is reported
as depending on it.
Status: by hand; added 2026-12-05 after stop 5b, whose squares took "blend
content defined" as a thing one simply does when finding that it did not exist
is what changed the order of the day's work. Stop: the list of things to be
done, each marked.

**R8. Lay out the plans.**
A: the planner. D: must. I: state. B: the plan as the target writes it, and
any plan the squares suggest instead. Cac: R7 joined. Cex: a plan differs from
another only in the things to be done. O: only the target's own plan is scored.
Status: by hand (5a, 5a.2). Stop: the plans side by side, with which wants
each closes if every regularity holds.

**R9. Score the plans.**
A: the scorer. D: must. I: compute. B: G for each plan against the wants'
tokens (C9). Cac: R8 done. Cex: a unit's chance comes from its record (times
stood, times refuted); a unit never tried uses the bare prior and is named as
such; no chance is invented. O: a plan that cannot be scored is refused with
its reason and is not ranked.
Status: running scorer, by-hand inputs (5a.2). Stop: the table: G, chance each
want is closed by the horizon, want term, information gain.

**R10. Choose.**
A: the selector. D: must. I: choose. B: the plan with the least G. Cac: R9
done. Cex: only if its G is below that of stopping. O: stop, and say so.
Status: running for selection of a target; for plans of work, as R9.
Stop: the choice and the margin.

**R11. Do the work.**
A: the worker. D: must. I: carry out. B: the things to be done in the chosen
plan. Cac: R10 chose a plan. Cex: in an order the cascade allows. O: the unit
is recorded as not done.
Status: running (dispatch), without reference to a plan of this shape.
Stop: each thing done, as it is reported.

**R12. Check the THENs.**
A: the observer (not the worker). D: must. I: check. B: every check of every
fit square in the chosen plan. Cac: R11 reported. Cex: each check by its
stated kind (a store query, a file line). O: the check is recorded as not
observed, which is not the same as failed.
Status: partly running (a click checks the THEN corner's completion; the
mission's rows are checked separately). Stop: checks, each held / not held /
not observed.

**R13. Record what each regularity did.**
A: the observer. D: must. I: record. B: for each square, whether its
regularity stood or was refuted on this target. Cac: R12 done. Cex: "stood"
only if its makes came about after its needs held; "refuted" only if its needs
held and its makes did not. O: the square's record is unchanged.
Status: absent (12-04 inventory: nothing records that a pattern was applied
during the work). Stop: the updated counts, which are R9's chances next time.

**R13a. Learn from what fell short.** (Later in the flow; Joe, 2026-12-05:
"learn from any deficiencies in the patterns or cascades, and improve them or
improve the strategy. But these learning aspects can come later in the WM
flow.")
A: the learner. D: must. I: propose. B: for each deficiency recorded on the
way, a change to one of three things: the pattern (its parts; a missing
pattern drafted in R3a), the cascade (a join that was refused or missing), or
the strategy (how R2 to R8 were carried out). Cac: R13 done, or a statement
above ended in its "or else". Cex: each proposal names the record that shows
the deficiency; nothing enters the library or changes the method without the
bar already set for that (recurrence, or surviving its stated test). O: the
deficiency stays on record with no proposal.
Deficiencies the steps already write down: R3 thin coverage and one-line
rejects; R3a drafts; R4 "not fitted"; R7 refusals; R7a "not known to be
doable"; R12 checks not held; R13 regularities refuted; and a seat's account
of where the method got in its way.
Status: absent. Stop: the proposals, each with its record.

**R14. Step, amend, halt.**
A: the operator. D: may. I: stop at any statement above, read what it
produced, amend it, or halt. Cac: always. Cex: an amendment is recorded as the
operator's. O: none.
Status: breakpoints exist for a click's phases; none for R2 to R8.

**R15. A second reader.**
A: a reviewer who is not the author. D: must. I: open. B: a sample of the
quotes in the fit squares. Cac: R6 sealed. Cex: against the pinned copy of the
target. O: the squares are not used for a click.
Status: by hand.

## The same thing as a path

```
target chosen
  R1 wants -> R2 why open -> R3 recruit by BECAUSE (R3a draft if none)
  -> R4 fit square -> R5 needs / makes -> R6 seal -> R15 second reader
  -> R7 join (refuse: back to R5) -> R7a can each thing be done? -> R8 plans
  -> R9 score -> R10 choose (or stop)
  -> R11 do -> R12 check THENs -> R13 record what each regularity did
                                   └─ feeds R9's chances at the next click
  -> R13a learn from what fell short (later): pattern, cascade, or strategy
R14: the operator may stop at any arrow.
```

## "Must be absent", plainly

A square can need something to be present, and it can need something to be
absent. In the worked example the square from `fill-forward-not-sweep` yields
"time-to-fill measures fill" only if the star has been promoted AND the eight
memories were NOT attached after the fact. "Attached after the fact" is a
token; the square needs it absent.

Two points.

- It does not come from HOWEVER. A HOWEVER is a second thing that holds. This
  absence comes from a pattern recruited because it bears against the plan:
  its regularity says what spoils the result.
- In the scorer, tokens only ever get added. So "absent" is tested at the
  moment the square fires. If the spoiling thing happens later, the square has
  already fired and its result stands. That is why the plan as the mission
  wrote it scored 0.0007 and not 0 in stop 5a.2. For a rule meant as "this
  must never have happened", the absence has to be checked at the end (R12),
  not only when the square fires. How to state that in Lean is open.

## What stepping through needs that does not exist

- A producer for R4 and R5 on the click path (a seat writes the fit square and
  its tokens; `arranged->candidate` reads them).
- R7 called from the click with its refusals shown.
- R13.
- Stops for R2 to R8 in the stepper.
