# E-interpret-at-the-click — an interpretation is formed when a concern recruits a pattern and data

**Date:** 2026-12-02
**Status:** IDENTIFY. Opened at Joe's request. Not for the War Machine to select: it is
worked by hand, as an "as if" walk, while the machine is shut down.
**Driver:** claude-27 (design and review); Zai seats build; codex-13 for the square theory.
**Operator:** Joe. **Repositories:** `futon2` (Clojure), `mathlib4/DarkTower/WarMachine` (Lean),
`p4ng` (the PLoP 2026 paper, sections R1, R2 and step 4).
**Relates:** [[E-wm-construct-validity]] · `holes/labs/wm-contract/NOTE-wiring-reading-to-decision-2026-09-30.md` ·
`futon4/holes/missions/M-any-key-ctrl.md` (CTRL) ·
`futon3/library/task-selection/write-it-down-instead.flexiarg` ·
findings under `~/storage/cascade-live/wm-conformance/` (`SUMMARY.md`,
`finding-scorer-state-space.md`, `design-scorer-state-space.md`) ·
worked notes under `~/storage/cascade-live/hazel-harness/theory/`
(`lunch-finite-model-2026-12-02.md`, its review by codex-13,
`occurrence-write-it-down-2026-12-02.md`).

## HEAD

Joe, 2026-12-02, in the sittings on R1 and R2 of the paper:

> a "pattern" never operates alone, it is always something like ⟨pattern| applied
> to |data⟩

> the first step of ⟨pattern| applied to |data⟩ is always "reading". Or, think
> about this in BHK, we need to *construct* the common ground, typically by
> *eliminating* information from the world.

> the facts themselves are recruited by the concern and immediately become part
> of the 'clusion, are no longer just "facts".

> the "recruitment" feature is what allows us to avoid offering all of our
> interpretations in advance. [...] the "interpretation" is what moves data +
> pattern into a "CTRL layer", i.e., the 'clusion as a system of control.

> The "all interpretations in advance" must be discarded along with the "outer
> loop" as another bad idea.

> interpreting is an Algorithm, certainly not a Mission, Excursion or Task! But
> A-interpret-pattern-in-context or similar, possibly a family of such, would be
> a good algorithm to write down *once we have the data structures* right.

And on how to use this note:

> write it and then use it in an "as if" simulation of the WM, i.e., what would
> have to be true about the WM for it to actually do what is described in the
> E-interpret-at-the-click note? Then *we* build it while the machine is still
> shut down.

**The claim.** A pattern in the library expects nothing and cannot be wrong. It
becomes something that steers, and that an observation can contradict, when it
is interpreted: when a concern recruits it together with some data, and what it
needs, what it is applied over, why, and what it is expected to change are
written down with their sources. That act happens at the click, for the
patterns in play, and nowhere else.

**Already felt to be true.**

- The running selection path scores candidates built from a reading's cited
  patterns and arrows. Its states are "this step of this candidate is done";
  the target's observed facts are different tokens and never enter it
  (`finding-scorer-state-space.md`; token definition at
  `src/futon2/aif/cascade_shape_g.clj:70`). So what is scored predicts nothing
  about the target.
- Interpretations written ahead of use exist for five targets
  (`resources/wm/cascade-sources/`) and the set never grew.
- Asking for an interpretation at click time exists for one case: a want with
  no pattern that produces it (`src/futon2/aif/want_interpretation.clj`).
- Reading a target's own text into statements, each with its source lines and a
  check, exists (`src/futon2/aif/mission_reading.clj`,
  `resources/wm/observation-contract.edn`).
- The square (ground, two inputs, blend, four maps) exists and validates
  (`src/futon2/aif/three_halves_square.clj`); the scorer does not read it.
- The Lean takes a finite set of tokens and interpreted patterns as given and
  says nothing about where they come from. Nothing here needs its proofs
  changed.

## The "as if" walk

One click, told as if the machine already did this. Each step ends with what
would have to be true, and whether it is today.

1. **There is a concern.** A mission's wants, resting on the operator's
   preferences (R19).
   *Would have to be true:* the concern is a recorded field of everything
   below. *Today:* implied by the target id.
2. **Reading recruits elements under the concern** (R2). Each element is a
   statement, where it was read from, and a check that decides it or the stated
   lack of one.
   *Would have to be true:* one kind of element, used everywhere below; a
   record of what was left out. *Today:* exists for a target's criteria only;
   nothing records omission.
3. **Patterns arrive and some are taken up.** Retrieval or a reading proposes;
   the concern takes up.
   *Would have to be true:* "proposed" and "taken up" are distinguished.
   *Today:* a cited pattern is a cited pattern.
4. **Each taken-up pattern is interpreted** (the Algorithm). Output: the square
   over recruited elements, the ground, the warrant, the transition (what must
   hold before, what should hold after, as checks), what the pattern predicts,
   and a receipt.
   *Would have to be true:* the square and the transition refer to the same
   elements; ground and warrant are separate fields. *Today:* three
   vocabularies (pattern text, bare keywords, checked statements); BECAUSE
   fills the ground slot.
5. **Occurrences join into a cascade**, meeting at corners: one step's blend is
   an element of the next step's ground or input.
   *Would have to be true:* a join records what its inputs share. *Today:*
   arrows between citations; joins have no ground.
6. **The belief is over the recruited elements** (R1): how probable it is that
   each holds.
   *Would have to be true:* one belief, starting from what the checks observed,
   carried between clicks. *Today:* a carried belief over the target's facts
   that nothing reads, and a fixed empty start in the scorer.
7. **Candidates are scored by rolling their interpreted transitions from that
   belief** (R4, R5), against a preference over the concern's wants.
   *Would have to be true:* the scorer rolls what step 4 produced; one common
   horizon; token and class costs kept apart. *Today:* rolls step order;
   common horizon done on branch `conf/common-t`, unmerged; costs added.
8. **The step is carried out and the checks are run again.** The result is set
   against the pattern's own prediction, and may be "in part".
   *Would have to be true:* an outcome richer than done / not done; the belief
   updated from it (R3); what is learned about a pattern depends on the ground
   it was applied over. *Today:* one reliability number per pattern.
9. **Lean checks the run.**
   *Would have to be true:* the certificate carries the interpreted occurrences
   and the numbers scored from them. *Today:* countable facts only
   (`design-runtime-certificates.md`).

## What the worked occurrences already showed

- `occurrence-write-it-down-2026-12-02.md`: four of five recruited elements had
  no admissible check; under the observation contract's refusal of judgement
  the occurrence could not have been formed. So either an element for
  interpretation may have a wider kind of source than an element for
  observation (the operator's stated word, for one), or such occurrences stay
  META and never reach CTRL. Open, for Joe.
- The same note: the smallest real case involved two patterns, and its step was
  carried out in part.
- `lunch-finite-model-2026-12-02.md` with codex-13's review: choosing among
  blends on a believed situation is a separate stage from constructing them; no
  theorem connects the cost order to the structural order on blends.

## Order of work (proposed; nothing dispatched)

1. Fix the element and the occurrence record from two or three more
   hand-written occurrences, at least one of them a real mission with a real
   reading. Exit: Joe says a written occurrence says what happened.
2. Walk one real click by hand through the nine steps with every field filled.
   Exit: no field is filled by invention.
3. Write `A-interpret-pattern-in-context` against that record and put it to Joe
   for the approved-algorithm catalogue (`resources/wm/approved-algorithms.edn`).
4. Only then, packets: the scorer rolls interpreted transitions; the belief
   over recruited elements; the certificate. The five declarations written
   ahead of use are retired as part of this, not before it.

**Held until:** step 1's exit. That is Joe's condition: "once we have the data
structures right".
