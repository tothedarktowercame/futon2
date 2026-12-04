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

## What is implemented, from the R1-D1 discovery (codex-29, 2026-12-04; two claims checked by claude-27)

Report kept at `~/notes/claude-27/R1-D1-report.md`. Checked against the code: the carry at
`scripts/futon2/report/war_machine.clj` (`judge` calls `belief/reconcile-belief-carry` on
the previous trace record's `:mu-post`), and the click route
`full-loop-runtime/selection-judge` → `wm/generate-war-machine` → `judge`.

- **The belief about items of work is built and runs at every click.** For each item it is
  a distribution over seven statuses. `judge` reads the previous tick's value from the
  daily trace file, keeps the items that still exist, adds new ones at a uniform prior,
  applies the tick's recorded events, and writes the result back to the trace.
- **The belief about patterns is staged.** As a value it is built: `futon2.aif.pattern-belief`
  (futon2 `89f5bf4d9`, merged) holds one outcome per trial `[target row pattern]`, takes
  the newest reading of a trial, counts a record once, and refuses a malformed previous
  state. Over the pilot's test records it holds 357 trials: 233 stood, 4 refuted, 120 not
  testable, across 198 patterns (pinned in its test; computed independently by claude-27).
  It is not yet in the trace or read by a click.
- **The counts cannot go inside the existing machinery.** The status belief asks which
  status one item is in now. The scan learner beside it counts scan outcomes per status.
  Neither is a count of occasions on which a pattern held.
- **The trace already carries more than one kind of state** (`:mu-post`,
  `:scan-learn-state`, `:precision-state`), each with its own update.

## R1: beginning state and steady state

Joe, 2026-12-04, accepting the design below as realistic: "you should note this is the
'Beginning state' whereas the expected 'Steady state' is different. Probably best to write
both of these things down nearby or under one heading so that they don't get too far
separated."

### Beginning state (revised 2026-12-04 after Joe ruled out writing state into trace records)

Joe: "isn't the state a hypergraph? Wouldn't it be better to put a marker in the hypergraph
'War Machine Was Here' so that we are not duplicating state but adding to it in a
stigmergic and meaningful way?"; and: "the trail is definitely a good idea, and we could
have links to identifiable points/traces from the Morning Brief at the end of each click."

From the R1-D2 discovery (codex-29; `~/notes/claude-27/R1-D2-report.md`; two claims checked
against the live store by claude-27): the shared hypergraph is futon1b's store (HTTP
:7073), with entities and hyperedges that can be read as of an instant. Patterns (1,826)
and missions (394) are already entities there. Mission rows are not. The War Machine
already writes one kind of mark, `clock/clocked-on`, joining it to the mission it is
working on. Test records, uses and closures are files; nothing puts them in the graph.

Design (*mine*, for Joe to accept or change):

- **Items of work:** unchanged. The status belief stays where it is.
- **A trial is an edge.** One test outcome is one edge joining a pattern and a mission row,
  written once by the stage that made the test and never overwritten. A row becomes an
  entity with the id the row-id rule already gives it. Uses and closures become edges of
  their own kinds on the same two ends.
- **The belief about patterns is a reading.** A click reads the trial edges as of one
  instant and folds them with the existing rule (`futon2.aif.pattern-belief`: newest
  reading of a trial stands). No count is stored anywhere.
- **The click leaves a trail.** For each pattern and row it relied on or chose, one small
  edge from the War Machine to that node, carrying the click's id and the instant it read
  the graph at. Nothing is copied into the trace record except that instant.
- **The Morning Brief links to the trail.** The Brief item that a click's run writes
  (`futon2.aif.morning-brief/queue-item!`) lists the ids of that click's marks, so a
  reader can go from the Brief to the nodes the machine read and chose.
- **Live.** There is no file to pick: an edge written is there for the next read.
- **What it does not yet do:** nothing lowers a count in practice (tests rarely refute);
  the two kinds of subject do not inform each other; the starting count has no source; a
  later click does not yet respond to earlier marks.

Not merged and not to be: `2d47f4db3` (state written into each trace record).

### Steady state (expected; *mine* except where quoted, and needing Joe's words)

What Joe has said the machine should come to: "we want to understand causal trends, in
particular, which ones apply; and to notice that there are causal trends in the way the
system itself develops" (2026-12-04); "the machine believes through its patterns, and
particularly through their causal layer" (2026-12-04); the library compacted so that it
reads as one cascade (2026-12-03, excursion "Direction of travel").

Read against the beginning state, that would mean:

- **The two subjects are joined.** What the machine believes about an item of work is
  reached through the patterns that apply to it: a row is expected to close because a trend
  that has held before applies here. The status belief stops being a separate filter and
  becomes what the pattern beliefs predict for that item.
- **A pattern's count depends on where it was applied.** Not one number per pattern, but
  what was learned about it over this kind of ground.
- **Evidence comes from use.** A count moves when a pattern was used toward a row and the
  row did or did not close, not only when a reader inspects the repository.
- **The machine's own development is a subject.** The trends in how missions open, stall
  and close are themselves patterns with counts, which is the pattern language for Cascade
  Live begun in `futon3/library/cascade-live/`.
- **The starting count has a source** in what is already known about a pattern.

### What separates the two, as work

1. Count uses and closures. Ruled by Joe, 2026-12-04: both a rejection and a use whose row
   does not close count against a pattern, "though either could be an agent malfunction. So
   'rejected for reason' would be better than a bare 'rejected', and a row that is marked
   'AWAITING FIX' or similar is better than one that just gets no update at all." So:
   a rejection counts only with a stated reason (built: the command refuses a bare one,
   `:rejected-without-reason`); an unclosed row counts only when the row carries a mark
   saying it is waiting (not built: nothing reads such a mark yet); silence counts as
   nothing.
2. Read the count at the click.
3. Condition a count on the kind of ground.
4. Express an item's status through the patterns recruited for it.

Items 1 and 2 finish the beginning state. Items 3 and 4 are the steady state and are not
planned.

## R1 in four clauses: notes to compare (2026-12-04)

Joe: "if we compare notes on the IF / HOWEVER / etc. behind R1, I could see it in the WM
terms and translate it into the general language like R2 is written in, while maintaining
some connection to the way the WM does things."

**In War Machine terms** (*mine*; each clause names what it refers to in the machine):

- IF the machine chooses work at each click, and the two things the choice depends on are
  out of its sight between clicks: the state of each item of work, and whether a pattern it
  might apply will hold here.
- HOWEVER what it learns about either arrives as separate records, written by different
  parties at different times and of different reliability (a test of a pattern on a row, a
  reported use, a commit that closes a row, a reader's judgement), and a click that began
  from nothing would decide everything again from scratch.
- THEN keep two things from click to click. For each item of work, a spread over its
  possible states, moved by each record as it arrives. For each pattern, a count of the
  trials in which it held and did not. Read both from the records where they were written,
  and leave a mark on what was read.
- BECAUSE the next choice is scored from them: the count gives the chance that a recruited
  pattern will stand and how much there is still to learn by trying it; and a belief that
  is a reading of records can be corrected when a record is replaced.

**What each clause is in the machine today.**

| clause | in the machine | state |
|---|---|---|
| IF: state of each item | `futon2.aif.belief`, seven statuses per item | runs at every click |
| IF: whether a pattern holds | `futon2.aif.pattern-belief`, one outcome per trial | built, not on a click |
| HOWEVER: separate records | test records, `:wm/pattern-application-v1`, `:wm/row-closure-observation-v1` | written by lab stages and commands |
| THEN: carried spread | `:mu-post` on the trace, `reconcile-belief-carry` | runs |
| THEN: count read from records, a mark left | trial edges and a trail in the hypergraph | designed, accepted, not built |
| BECAUSE: scored from them | `want-cascade-acceptance` (chance, novelty), measured against the Lean | lab code |

**Earlier versions, for comparison.**

- The paper's long form (`futon3/library/aif/belief-state-operational-hypotheses`): IF you
  want decisions to depend on tractable hypotheses and not on raw conversation history;
  HOWEVER a belief that is just the conversation cannot be updated, compared or falsified;
  THEN keep a map of operational hypotheses updated at each step; BECAUSE a compact belief
  makes predict, observe, update implementable and testable.
- claude-14's general draft of 2026-11-25, for Joe to rework
  (`~/notes/claude-14/plop-patterns-draft.md`): IF one acts in a world that keeps changing
  while one is not looking; HOWEVER what one learns of it arrives in scattered, dated
  pieces of uneven reliability; THEN keep a standing belief about how things stand, held
  with its uncertainty, and revise it from each new piece; BECAUSE a belief carried forward
  lets each piece count once, lets one act before everything is known, and can be
  corrected when a ground is withdrawn.

**What has changed since those two.** Both are about *how things stand*. Since then Joe
has said the belief is also about *what tends to happen*: "we want to understand causal
trends, in particular, which ones apply; and to notice that there are causal trends in the
way the system itself develops." A general version in the manner of his R2 would need to
hold both: a standing view of how things are, and a standing view of which regularities
can be relied on, each revised by what is observed.

## R1 in Joe's words (2026-12-04)

- IF your system needs to select work based on what is completed and what known policies,
  ways of working, or solutions might apply to it
- HOWEVER you can only infer what work is actually relevant since you do not know it
  directly
- THEN maintain an awareness of how likely things are to finish, and how likely your ways
  of working are to work in practice not just in principle: the track record can help
  understand which pending work to select.
- BECAUSE learning from concrete successes and failures, and what makes them successes or
  failures, provides a strong method for learning just about anything.

"Something like that, it is subject to correction. In FUTON terms, we do maintain an
awareness of capabilities, for example, so it is validated at that level." Now B1 of
`futon3/library/cascade-live/twenty-by-three.md`. This replaces the *mine* paragraphs 2 and
4 of the draft text above as the statement of what R1 is; they remain as the War Machine
reading under it.

## Correction: the belief about benefit was left out (2026-12-04)

Joe, on his own R1 pattern: "'doable' and 'worth doing' get a bit conflated. We don't know
what's worth doing, but we know what we can do." And: "the big push in the FUTON level has
been to maintain a record of what *is* worth doing ... with Hazel, wants, etc., and
moreover we've tried to expose this to the WM as its R1. So, I wonder... has the R1 that the
machine has actually taken up lost that core aspect? Because for instance 'state of each
item of work' sounds entirely procedural, not ethical: is it done or not? If it actually
was intended to be an ethical statement it might say something about whether the work has
in fact benefitted anyone."

Checked. It exists, and it is not what the click reads.

- **In the Lean:** `R1ThreeAxes` (after Joe's ruling of 2026-11-24) holds, for each benefit,
  a belief over three axes: availability (none, promised, pending, capability), use (a
  habit or not), and reach (none, witnessed, realised). Reach is the axis that says whether
  the work has benefited anyone. `R1DeepTemporal` updates it from records; `SelectionR1`
  feeds it to selection.
- **In Clojure:** `futon2.aif.r1-belief` and `r1-three-axes` are ports of those modules,
  with the Lean's numbers transcribed. Both say "no wiring into the click".
- **On the page:** Cascade Live shows this belief under each benefit ("that it is already
  so ... that it has reached someone").
- **What the click reads:** `futon2.aif.belief`, seven lifecycle statuses per item. That is
  the procedural belief.

So there are three subjects, not the two this draft has been describing:

| subject | question it answers | where | on the click |
|---|---|---|---|
| an item of work | where is it in its lifecycle? | `futon2.aif.belief` | yes |
| a pattern | does this way of working hold in practice? | `futon2.aif.pattern-belief` | no |
| a benefit | is it available, in use, and has it reached anyone? | `R1ThreeAxes`, `futon2.aif.r1-three-axes` | no |

The first two together are "doable". Only the third is "worth doing". Two errors of mine in
this draft: the wrap-up listed two subjects and omitted the third; and it set the benefit
cards aside as "preferences (R19), not R1". The preference is that benefits should reach
people. Whether a given benefit has reached anyone is a belief, updated by records, and is
R1. What joins the third subject to the other two already exists as data: the concern
records of 2026-12-04 name, for 163 missions, the capability or benefit card each serves.

## R1 in War Machine terms, revised to three subjects (2026-12-04, *mine*)

This replaces the four clauses under "R1 in four clauses" as the War Machine's version of
the pattern. Joe: "we definitely need to fix the alignment, across the Lean, Clojure, and
the WM version of the design pattern. Once that is in place I can adjust mine to match."

- IF the machine chooses work at each click, and the choice depends on three things it
  cannot see directly: where each item of work stands, whether a way of working it might
  apply will hold here, and whether the benefit the work is for has reached anyone.
- HOWEVER the first two can be learned from a track record of what was done, and the third
  cannot: finishing work and a pattern holding say only that the work was doable. Whether
  it was worth doing has to be kept as its own account, of who was to gain and what record
  shows that they did, and that account arrives as scattered records too.
- THEN keep three beliefs from click to click, each read from records where they were
  written: for each item of work, a spread over its states; for each pattern, a count of
  the trials where it held; for each benefit, a spread over whether it is available, in
  use, and has reached someone. Tie each item of work to the benefit it serves. Leave a
  mark on what was read.
- BECAUSE a choice scored only from the first two prefers what can be finished, and a
  machine left to that would do more and more of what is easy to complete; the third is
  what lets the score ask what the finishing is for.[^r1-wm-1]

[^r1-wm-1]: Where "what the work is for" sits is not settled in the literature; two
formulations of the planning objective place it differently. In generalised free energy
(Parr & Friston 2019) preferred outcomes are a prior inside the generative model ("priors
over outcomes become an explicit component of the generative model", abstract), and the
authors say this bends beliefs about the future toward what is wanted ("hidden state
beliefs in the future are biased towards these preferred outcomes"). In the free energy of
the expected future (Millidge, Tschantz & Buckley 2021, p. 10) the objective is "the KL
divergence between the agent's veridicial generative model of what is likely to happen, and
a biased generative model of what it desires to happen", kept as two models so that
prediction is "not biased towards the agent's desires" (p. 11, n. 10). This version of the
pattern follows the second placement: the three beliefs are the unbiased account, and what
is wanted is held apart from them. The choice is not settled, and neither paper speaks of
track records or of whether a benefit has reached anyone. Both papers read in full,
2026-12-04: `~/storage/cascade-live/literature/aif/R1-L1-reading.md`.

Method note (Joe, same message): "the 20 short design patterns you've written act as a
preregistration of what is in the system before we give it a detailed look. My reading of
them constitutes an informal check, is this how it really works for me? So I notice if the
statement is missing something that seems important. At least, that worked this time."

## Retraction: the benefit belief IS read by the click (2026-12-04, after R1-D3)

The section "Correction: the belief about benefit was left out" says the click does not
read the benefit belief. That is wrong. I took it from the docstrings of the two ports
("no wiring into the click") and from row 9 of the conformance report, and did not look at
the selection code. Checked now against source (R1-D3 by codex-29, then by me):

- `futon2.aif.outer-select/selection-r1-of` resolves `futon3c.cascade.live-r1/item-r1`, and
  `outer-select/select` is called from `full_loop_runtime.clj` (two sites). In place since
  2026-11-25 (`2c7b1a672`) and 2026-11-27 (`8cedc8ab7`, `414dee67c`, M-cascade-live-causal).
- What selection takes from it: for the benefits an item is linked to, the chance that at
  least one is below CAPABILITY on the availability axis (Lean `SelectionR1.belowMass`). It
  enters the starting belief of the selection score and so the want side of G. An item
  linked to no named benefit is not admitted.
- What selection does not take: the reach axis. Whether a benefit has been witnessed or
  realised (has reached anyone) is computed and shown on Cascade Live, and is not read.
- The link it uses comes from graph links in the store and the cards' foundations, not from
  the concern records of 2026-12-04.

Corrected table:

| subject | question | Lean | on the click |
|---|---|---|---|
| an item of work | where is it in its lifecycle? | none for the seven statuses | yes |
| a pattern | does this way of working hold? | `PatternTheta` | no |
| a benefit | available? in use? reached anyone? | `R1ThreeAxes`, `SelectionR1` | availability yes; reach no |

So the answer to Joe's question is narrower than I gave it: the machine does take up "what
the work is for", as "the capability this work serves is not yet available". It does not
take up "has the work benefited anyone".

## What the literature fixes about "system beliefs", and what it leaves open (2026-12-04)

Joe: "I'm OK with changing the Lean, but only if we can support the changes with references
to the literature, not just a better model of our code ... If the question of 'system
beliefs' is left open in the literature, then we are open to interpret it and don't need to
over-specify it in Lean. Otherwise, if what we are doing is rediscovering a standard 3-part
or multi-part division, then we should trace that in the Lean. I am wondering if the FEEF
model says something different from GFE in this regard."

Read today in Parr, Pezzulo & Friston 2022, chapter 7 (Joe's PDF; passages located by text
search, quoted from the extraction):

- States and parameters are both objects of belief. "we have described inference in terms
  of an update of beliefs about states of the generative model. In much the same way, we
  can describe learning as an update of beliefs about parameters of the generative model."
  And: learning "may operate on a slower timescale".
- A third level: "it is possible to go (at least) one step further and think about
  structure learning: the process of not just optimizing the parameters in the model but
  selecting between different models".
- States themselves come at more than one timescale in a hierarchical model (figure 7.13:
  "a slow timescale ... and a fast timescale").
- What the states ARE is the modeller's choice: the chapter covers "models that are
  completely designed by hand".

So the division is standard, and our three subjects fall inside it:

| our subject | in the literature's division | Lean today |
|---|---|---|
| a pattern (does it hold) | belief about parameters; learning | `PatternTheta`, cites Friston 2017 and Da Costa 2020 |
| a benefit (available, used, reached) | belief about slow states in a hierarchical model | `R1DeepTemporal`, `R1ThreeAxes`, cite Da Costa 2020 and this chapter |
| an item of work (lifecycle) | belief about fast states | none for the seven statuses; `ExactBeliefTrajectory` over tokens |

Fixed by the literature, so to be traced in the Lean: that beliefs are held over states (at
more than one timescale) and over parameters, each updated by its own rule at its own pace.
Left open, so not to be over-specified: which states a model has. Seven lifecycle statuses,
or fifteen benefit states, are design choices; the Lean should not be made to assert them
as theory. (`R1ThreeAxes` already says its three axes are Joe's ruling.)

FEEF and GFE (read in full 2026-12-04 by codex-28; eight quotations verified against the
local texts by claude-27; report `~/storage/cascade-live/literature/aif/R1-L1-reading.md`).

- Neither paper gives a division of beliefs into our three subjects. Both work with beliefs
  about states, policies and (in GFE) future outcomes. Neither includes beliefs about
  parameters in its objective; the novelty term's warrant is Da Costa et al. 2020, as
  `PatternThetaNovelty` already cites. The states / parameters / structure division comes
  from the wider literature (the 2022 book, chapter 7), not from these two.
- They differ on where what is wanted sits. GFE: a prior over outcomes inside the model,
  which the authors say distorts expected trajectories "towards preferences in an
  optimistic way". FEEF: a divergence between a veridical model of what is likely and a
  biased model of what is desired. My earlier wording, that in FEEF "the beliefs stay an
  account of what is so", was too strong: FEEF keeps an unbiased predictive model apart,
  and also keeps a biased one.
- On "doable" against "worth doing": nothing in either paper. Their distinction is between
  epistemic and extrinsic value. Joe's distinction is his own and is not over-specified by
  citing these.
- The Lean header of `WantFreeEnergy` attributes correctly to both, but neither paper
  states the want term's formula (minus the log of the summed chance); the module's
  agreement theorem at a point mass is a bridge in a special case. The header does not say
  which placement of preferences the want term follows.

## Ruling 2026-12-04: the want over reach

Asked: "is 'realised' wanted more than 'witnessed', and 'witnessed' more than 'none',
whatever the availability? Or does reach count only once the capability exists?" Joe: "you
had the valances correct". So the order of preference along the reach axis is realised,
then witnessed, then none. Recorded as a preference (the contract's R19), not a belief. Not
stated: whether the order holds at every level of availability or only at capability; I am
taking it to hold throughout until told otherwise. No Lean or code uses it yet: a want
effect over the fifteen benefit states still has to be written, with this order as its
constraint on reach.

## Still needed from Joe

1. Paragraphs 3 and 5 are still mostly my wording.
