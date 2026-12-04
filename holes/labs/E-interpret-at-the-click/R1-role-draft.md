# R1 in the War Machine: draft for the paper

Status: draft by claude-27, 2026-12-04. Joe: "R1 for the paper will need to be drawn from
thing I say. But you can write a draft first." So each paragraph below is followed by its
source. Where the source is Joe's words they are quoted with the date. Where it says
*mine*, the paragraph is my wording of what was built or measured, and stands in for words
Joe has not yet said. Register: `p4ng/PROMPT-plop-2026.md`. Everything described is staged:
it runs off the click path (`holes/excursions/E-interpret-at-the-click.md`, "R1 wrap-up").

## What R1 is for, in Joe's words (2026-12-04)

"Basically, we want to understand causal trends, in particular, which ones apply; and to
notice that there are causal trends in the way the system itself develops."

On the several versions of R1: "probably 'both' or some other best-of refactoring would be
the right way to make sense of the various versions of R1."

How the draft below follows from that (*mine*):

- "Which ones apply" is the record about patterns (paragraphs 2, 3, 6). A pattern states a
  causal trend; the count says how often it has been found to apply.
- "Causal trends in the way the system itself develops" is the record about the work
  (paragraph 4): what is open, what closed, and what was used toward the closing.
- "Both": the earlier `futon2.aif.belief` already holds a belief over the status of items
  of work, updated by typed events. That is the mechanism for the second record. The count
  over patterns is the mechanism for the first. A best-of refactoring would keep one belief
  with two kinds of subject, a pattern and an item of work, each updated from recorded
  events. This has not been designed; it is the reading the draft now assumes.

## Draft text

**1.** The contract asks for a belief the machine keeps from one tick to the next, with
both a best estimate and a measure of how sure it is. The War Machine keeps two such
records. One is about patterns. The other is about the work.

> Source. Contract: `futon2/docs/futon-aif-completeness.md`, R1. The split into two
> records: Joe, 2026-12-04: "I thought R1 was going to be a projection of
> cascade-live.html, so the machine would 'believe' what it knows about itself, its gaps,
> its open missions, its layers, and so on. But what you've presented [is] that the machine
> believes through its patterns, and particularly through their causal layer. That is good
> too, and it offers a further opportunity to unify these two perspective[s]."

**2.** A pattern in the library states a regularity: in this kind of situation, this
tension arises, and this response resolves it, for this reason. The machine treats the
reason as a claim that can turn out true or false of a particular piece of work. For each
pattern it keeps a count of the occasions on which the regularity was found to stand and
the occasions on which it was found not to. The proportion is its estimate that the
pattern will hold next time. The size of the count is how sure it is, and it sets how much
one more test is worth.

> Source. "Reasoning from the because is abductive reasoning": Joe, 2026-12-03 (excursion,
> "Reading a pattern from its BECAUSE: abduction"). The count, its mean and the worth of a
> further test: *mine*, describing `want_cascade_acceptance.clj` and the Lean modules
> `PatternTheta`, `PatternThetaNovelty`.

**3.** The count is not stored as a number that is overwritten. It is read from records
that only grow: each test of a pattern against a row of a mission, each use of a pattern
that a working agent reports, and each row that a commit closes. A pattern recruited for a
row, reported as used, and followed by that row closing is recorded as *used toward* the
closure. The record does not say the pattern caused it.

> Source. The promotion bar "used-toward" and its three parts: Joe's ruling, 2026-12-04
> (excursion, "Rulings, 2026-12-04"). The pattern-use record adapting the earlier
> selection and use records: Joe, 2026-12-04: "we had an old PSR and PUR pair, though that
> would need adapting". The wording: *mine*.

**4.** The second record is about the work itself. For each mission the machine holds the
rows that are still open, a statement for each row of why it is open and what closing it
gives, the patterns recruited for it, and how the mission relates to what the operator has
placed in focus. These are the things the Cascade Live page shows a person. The machine
holds them as records it can score over.

> Source. Joe, 2026-12-04, as quoted under 1; and "If we understood Cascade Live and all of
> its components in pattern terms, then we could look at how the War Machine is kind of a
> simplification or 'coarsening' of those feature[s]." The list of what is held: *mine*,
> from the wrap-up table.

**5.** Neither record needs a keeper. Each input is written by a part of the system that
has its own occasion to write it: a test stage, a working agent, a commit, the reading of a
mission whose text has changed, the run that sets the operator's priorities. The belief is
what those records say when read together.

> Source. The requirement: Joe, 2026-12-04: "this is a lot of specificity to be getting
> into with regard to R1, if we don't have a good way to update and maintain it." The
> answer: *mine*, from the wrap-up table.

**6.** Where the library has no pattern for a row, the reader drafts one. A draft enters
the same count as any other pattern, starting with no history.

> Source. Joe, 2026-12-03: "the library should be a guide, but new flexiargs should be
> created on the fly" (excursion, "Stop 3a and the generative step"). Second sentence:
> *mine*.

## Gaps the paper would have to state (all *mine*; figures from the excursion)

- Tests so far almost never count against a pattern: in the pilot's second test stage, 4 of
  357 observations were evidence against (excursion, "Pilot test stage: result" and "D4
  result"). Reported uses and closures are the intended source of contrary evidence. The
  command for reporting a use exists (futon2 `4b23bfdd5`); no agent uses it yet.
- The count is one number per pattern across every mission it was tried on.
- The starting count is declared, not derived.
- An earlier belief, over the facts of a single target, remains in `futon2.aif.belief` and
  is what the contract currently marks as satisfying R1. The paper has to say how the two
  relate, or which one R1 names.
- None of this is read by a click.

## Ruled: one belief with two kinds of subject (Joe, 2026-12-04)

"I think this is a good refactoring and it matches our overall strategy of not-duplicating
things unnecessarily."

What the refactoring has to reconcile, from a first look at `src/futon2/aif/belief.clj`
(1,351 lines, read by twelve namespaces; *mine*, not yet a design):

- For an item of work the belief is over *which status it is in* (seven statuses), kept as
  a distribution and updated by a filter step on each recorded event.
- For a pattern the belief is over *how often it applies*, kept as two counts.
- These are different kinds of quantity. The first asks where one thing is now. The second
  asks about a rate over many occasions. One structure can hold both only if it says, per
  subject, which kind it is. The filter module already has its own machinery for learned
  counts (its observation model); whether the pattern counts can live there is the first
  thing to find out.

## Still needed from Joe

1. Paragraphs 3 and 5 are still mostly my wording.
