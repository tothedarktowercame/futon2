# E-wm-lifecycle-breadcrumbs — design proposal: the click works a mission through its lifecycle

**Status:** DESIGN PROPOSAL for discussion (Joe and claude-67, 2026-12-21). Nothing
here is built or ruled. Joe: "This is an idea to discuss not a requirement", and
later: "I would much rather implement this correctly than keep running a machine
whose heuristic workings likely put it into a very damaged corner-case of AIF."

**Asked of codex-23:** what changes to the Lean specification this would require.
No implementation.

## 1. The example that prompted it

Run `2026-12-20-512e33df`, target `M-descriptive-essay-of-the-stack` (futon7),
outcome `:grounded-progress`.

- Entry. The three open rows of the mission's "Acceptance checklist" (lines 220,
  222, 223) became the three wants. Nothing else in the mission was read as a want.
- Work. The author committed `1f536319` in futon7: a claims file with four
  claims, a script that executes them, an evidence file, an essay section, and a
  receipt sub-bullet under row 223. No box was ticked. Reviewer: "Substantive
  bounded progress; target remains still-live."
- Close. For each want the machine asked whether its row reads `- [x]` at the
  commit. All three: no. All three classified `:untouched`; reached and
  progressed empty; pattern-graph update `:uses 0`, `"enactment-not-verified"`.
- `:grounded-progress` (`full_loop_runner.clj`, `classify-grounded-outcome`)
  means a reviewed commit exists and nothing mechanically verified its effect.

Meanwhile the prose-to-hole reading of the same mission at the same content
hash (`~/storage/ppq-queues/prose-to-hole/items/g1bb585df/record.v2.json`,
Hazel check verdict `proposal-valid`) found eight residuals, each citing a line
and byte span: the three checklist rows, a close checkpoint, a dependency on
`M-interim-director`, and three that only Joe can resolve (whether to split the
mission into four, which handoff route, and his verbatim answers for the
scaffold's bracketed slots: the mission says nothing in it binds until those
are replaced). One residual, `EC3-ALIGN`, was admitted to the machine at 05:27Z
with the completion predicate "Every simulation claim and reported output has a
passing executable witness or is explicitly identified as a mismatch requiring
correction." The click started at 05:33Z, the author built what that operation
describes, and the close did not evaluate the predicate.

So: the checklist decided what to work on, the work was real, and the record
says nothing happened. A click almost never carries a tick, because the unit of
work is one bounded commit and the unit of measurement is a whole row.

## 2. The proposal in one paragraph

The mission text is the authority, read at the time of work. The machine's
object is to move a mission through `futon4/holes/mission-lifecycle.md`
(IDENTIFY, MAP, DERIVE, ARGUE, VERIFY, INSTANTIATE, DOCUMENT). Each phase has a
product; that product is a typed breadcrumb, stored in Hazel in the
right-action judgment shape (`Γ ; question ⊢ subject ⇒ account ▹ residuals`).
A click selects a mission, selects the step that most reduces what blocks the
mission's current phase exit, enacts it, and a seat other than the author
judges whether the residual was filled. When what blocks the exit is something
only the operator can supply, the click's result is a typed return to the
operator ("Sorry Dave"), not work.

## 3. What changes

| Today | Proposed |
|---|---|
| Wants = the open checkbox rows, taken as the whole statement of what the mission wants | Wants = the mission's identified gap and, once VERIFY has run, its bill of materials. Checkbox rows are one observation among others |
| A reading of the mission is not kept; each click starts from the same rows | A reading pinned to the mission's content hash yields residuals; fills persist as breadcrumbs; a changed mission file makes the reading stale |
| Close asks: is the row ticked? | Close asks: which residual did this evidence fill, judged by whom, with what instrument |
| Outcome labels (`:grounded-progress`, `:untouched`) | Belief about the mission's state before, the observation, belief after |
| Any selected mission gets INSTANTIATE-style work | The step is chosen for the mission's current phase; most clicks are not INSTANTIATE |
| Operator-gated items are invisible to selection | Residuals carry `resolver: operator`; these produce a return to the operator |

Kept as they are: the live field as the only source (`TN-wm-facade-live.md`),
Giraffe's publication of it, patterns and cascades as the means of choosing
how to act, the enactment bridge, per-occurrence use rows, run certificates.

## 4. Why this is the active-inference reading (claude-67's derivation; to be checked)

- A want is a prior preference over **observations**. The preference and the
  instrument that observes it are separate. Each instrument has a reliability
  (likelihood precision): a box ticked by the work's author is low; a script
  run at a pinned commit is high. Independent judgment is then a property of
  the instrument.
- The mission file is an observation. Reading it is perception. An inherited
  checklist is an old posterior used as if it were a fresh observation.
  Breadcrumbs are the posterior carried forward as the next prior, revised on
  re-reading. So wants are few and are preferences; residuals are many and are
  beliefs about state.
- There is no primitive called progress. There is belief about the mission's
  state before and after an observation; movement of expected outcomes toward
  preferred ones is graded without an arbitrary bar. It needs a state space
  for the mission: lifecycle phase, and the residual set.
- Unknown intent is uncertainty; the epistemic part of expected free energy
  then favours asking over working. Modelling choice, unsettled: treat "what
  the operator intends" as a hidden state observed through the operator's
  statements.
- Task selection, action selection and enactment are levels with different
  timescales; staying with a mission is the default and switching is earned.
- Learning is counts on "in this state, this policy led to this observation".
  A click that closes nothing still yields an update if its observation is
  graded and reliable.
- Splitting a residual with no new evidence changes no belief about outcomes
  and so registers as nothing; a filled leaf does.

Least sure: growing the state space as residuals are discovered (structure
learning, outside the basic formulation); uncertain preferences.

## 5. Breadcrumb types by phase

> **Correction, 2026-12-27 (Joe; note by claude-67).** The table below is wrong in two ways.
> (1) It reads as one product per phase. Joe: "'one' per phase isn't how I see it. I see them as a
> progressive typing of the construction, from a vaguely stated informal hole up to a clear
> statement of what is to be built in VERIFY. 'One' might not be enough." (2) It lists completion
> criteria at IDENTIFY. Joe: "listing the completion criteria alongside IDENTIFY would apparently
> make the other phases irrelevant, but they are relevant, so that is bogus. The breadcrumbs are
> there to avoid a list of pre-computed 'wants' and sneaking them back in as completion criteria
> in IDENTIFY is of no use to me." Also the same day: breadcrumbs were supposed to replace wants;
> "want" is not to be kept as a concept, and "preference" means C only (C prefers observing
> beneficial outcomes being realised). Section 4's "a want is a prior preference over
> observations" is withdrawn with it. The table is left for the record until rewritten.

| Phase | Product | Exit judged by |
|---|---|---|
| IDENTIFY | gap, scope, completion criteria | a human agrees the gap is real |
| MAP | facts; ready-versus-missing table | every survey question answered |
| DERIVE | entities, relations, invariants, data flow | design complete |
| ARGUE | patterns applied; why the design is right | argument written |
| VERIFY | specification bill of materials, one row per aspect with its check | rows pass or cycle back to DERIVE |
| INSTANTIATE | code; round-trip tests | tests pass against the bill of materials |
| DOCUMENT | navigable entries | entries exist |

The definition of done is implicit at IDENTIFY and becomes explicit at VERIFY.
Mission kinds come from the right-action modules (a technological mission is
mostly recursive composition; a policy mission draws on the governance
modules); adding a module extends the residual types without changing the
judgment shape. Tasks and excursions are short cases of the same thing.

## 6. Missions that improve this

Joe: the machine can run missions that improve it, in code or in a knowledge
base: detailed re-readings of completed missions, producing typed accounts of
how each got from gap to solution, kept as lore for later readings.

## 7. Constraints

- Live field only. No prepared list of missions, wants or breadcrumbs.
- A breadcrumb written by the author of the work does not decide whether a
  residual is filled.
- The implemented base is thin: the right-action crosswalk says most modules
  are design vocabulary; what runs is the prose-to-hole reading and the Hazel
  check on admission and discharge. Joe prefers building this correctly to
  running the present heuristics.
- Two Lean lines exist (`darktower` and `c15/aif-turn`); which is the
  specification is Joe's undecided call (`TN-wm-facade-live.md`, SP-1b).

## 8. Open questions

1. Where the mission's phase is recorded, and whether the machine infers it
   from the text on each read.
2. Who may judge each phase's exit, and which exits always need the operator.
3. What the checkbox rows become: an observation the machine reads, a
   projection it writes, or both.
4. What happens to the nine-record pilot admission ledger
   (`data/wm-prose-hole-admissions/`): under this proposal a reading is made
   for whatever mission is selected, not for a pre-admitted set.

## 9. codex-23's answer on the Lean specification (2026-12-21)

Full answer: `~/storage/c67/LB-1-lean-changes.md` (read against both Lean
lines; claude-67 confirmed six cited declarations at their lines).

- **Carries unchanged:** `WantFreeEnergy.chance` and `wantTerm` (preferences
  over outcomes), the generic Turn and RunRecord results on c15, the live task
  census (`enumeratedTasks = openTasks`), `RunsAgainstLiveField`'s
  selected-source clauses.
- **Retire as descriptions of the running machine:**
  `SelectedWantCarrier` (`wants : List Token`, `carry := source`, and its two
  preservation theorems) and `ExecutionWantModality.observedCompletion`
  (`if wants ⊆ s then .completed`).
- **Change:** `LiveField.ClickRecord` (want/acceptance source become reading
  hash, lifecycle state, residual account, instrument); `R20Step.Observation`;
  `Requirements` Q2 (`tc.reading ≠ 0` is too weak); on c15 `CandidateRoster`
  (a roster may be fixed within one trial but must be derived from the current
  pinned reading) and an application record around `RunRecord`.
- **New:** `MissionLifecycleState`, `MissionReading`, `ResidualObservation`,
  `IndependentResidualJudgment`, `Breadcrumb`, `ResidualFilledAtClose`,
  `OperatorReturn`, `PhaseStepPolicy`, `LifecycleRunCorrespondence`.
- **Objections:** the phases are not a linear state machine (VERIFY can send
  work back to DERIVE), so phase is a belief with legal revisits; discovering
  residuals changes the state space and no rule for that is given; resolver
  authority and exit judges are not enumerated; instrument reliability has no
  calibration source; "author is not judge" should constrain where the
  deciding evidence comes from, not forbid replaying an author-written test;
  a well-typed breadcrumb is not proof its account is true; a checkbox may
  stay an observation but must not regain authority as the residual census.
- **Smallest first slice it proposes:** one technological mission at VERIFY,
  residual type "each named claim has a passing executable witness or a
  recorded mismatch", with phase inference and structure learning left
  typed-absent. Lean checks source freshness, selected/enacted identity, the
  instrument's binding to the grounded commit, judge independence, the belief
  transition, and the retained breadcrumb. It claims no phase exit and no
  complete residual census.

## 10. Fuel (Joe, 2026-12-21)

> **Correction, 2026-12-27 (Joe's ruling; note by claude-67).** Joe: "We introduced the concept
> with reference to the way it's used in Axolotl, which is strictly to govern recursion. And any
> other concepts are pure drift, which have nothing to do with anything I've asked for." Earlier
> the same day: no "arbitrary made-up caps before we start"; measuring token use and shrinking it
> is wanted. So in this section only the first sentence and the proof-device reading stand. The
> bullets that make fuel a resource budget (unit = measured token cost, budgets allocated
> downward, a declared allowance, fuel entering selection, running out as a typed outcome) are an
> agent's elaboration and are withdrawn, as are section 26a item 5's token reading, the
> `Fuel.tokens` balance, debit and `fuelExhausted` outcome in `LifecycleTurn.lean` (statement
> change being scoped: `~/storage/c67/fuel-scope/REPORT.md`), and the 4,000,000-token allowance
> at `LOCK-A0-A3.md:1185`. Token cost stays in the model as an observation (the cost bucket) with
> a preference over it.

Joe: unbounded moves can be handled with fuel, as claude-68 does for recursion
and as the Clojure already does in places: "we simply don't have fuel to fund
an unlimited polishing of MAP". And: connect fuel to token cost, so the machine
has a reason to be efficient with tokens in its strategy.

- Two roles, to be kept apart in the specification. *Proof-device fuel*
  (`~/storage/axolotl/README.md`: `f-fuel`, `fuel-stable`) organises a
  termination proof for a recursion that has a measure; more fuel never changes
  the answer. *Resource fuel* bounds a recursion with no such measure (phase
  revisits, residual discovery and splitting, re-reading); the answer depends
  on it and running out is a result.
- Running out is its own typed outcome: breadcrumbs so far, plus the phase at
  which fuel ran out. Not "done", not "blocked".
- Fuel enters selection, not only the stopping rule: with a finite budget the
  value of a step depends on what remains.
- The unit is the measured token cost of the click. Run records already carry
  it (`:registered-run/model-usage`; run `512e33df`: about 6.1M input and 41k
  output tokens). Budgets are allocated downward: mission, phase, step.
- The allowance is a declared parameter with Joe's authority, not a default.
- Fuel settles termination for the phase graph and bounds structure growth. It
  does not settle resolver authority, exit judges, instrument calibration, or
  the gap between a well-typed breadcrumb and a true one.
- Guard: the cost of the judging instrument is part of the step's cost and is
  not optional. A strategy must not become cheaper by skipping its check.

## 11. The cascade as the growing solution, and how the machine learns (Joe, 2026-12-21)

**Choice is forward, not credited back.** A step is chosen for what the model
expects to follow from it. MAP looks for earlier episodes that tackled similar
gaps; that assembles the prior for how this one will go. (claude-67 had listed
"credit from late results back to early steps" as unsolved; Joe corrected
this.)

**The cascade grows until it describes the solution.** Joe: "rather than
building up a big cascade that we then refer to as a Guide to Oneshotting the
Solution, we keep building the cascade up until it actually describes the
solution, and then we know we're done." IDENTIFY states the gap; MAP gathers
what is available; DERIVE and ARGUE grow the cascade, each pattern application
filling a hole or exposing smaller ones; VERIFY checks no holes remain and the
account answers the gap; INSTANTIATE carries it out. A cascade with no holes
is the VERIFY exit, not yet a built thing. The stored cascade is pinned to the
mission text and the library and re-checked when either changes; its growth
spends fuel.

**Learning, in the model's own terms.**

| What changes | Timescale | From what evidence | Where it lives |
|---|---|---|---|
| Belief about this mission's state | within a click | the judged observation of a residual | breadcrumbs |
| Expectation "this kind of step, in this kind of state, gives this observation at this cost" | across clicks | each step's own observation and measured token cost | the machine's data (counts) |
| What MAP looks for and retrieves first | across missions | finished cascades: which early finding the solution depends on | priors over retrieval; lore from re-read missions |
| What kinds of step, residual and module exist | rarely | a diagnosed gap that the above cannot express | the codebase, changed by a mission |

**Credit by causal analysis.** Joe: "Remember that idea that we came across in
MAP and found interesting? Yeah, it turned out to be the clue to the whole
thing. How can we find more things like that in future missions." A finished
cascade is a structure whose dependencies are explicit, so which MAP finding
the solution rests on can be read from it. This shows what was used, not what
was necessary. DiagramProver is the diagnostic that scaffolds this analysis;
the machine is the developing entity. Consistent with the 2026-12-20 ruling
that diagnostics are not machine inputs, a diagnostic finding reaches the
machine as a change to its code or data, made by a mission in the live field.
That is why façades are anathema here: the machine develops through its
codebase and data, so anything prepared or pretended corrupts what it becomes.

## 12. Joe's positions so far (2026-12-21)

- **Lean.** Whatever is retired or kept is in the AIF-to-WM adapter layer, and
  Joe does not mind what is kept from that layer. The aim is to show that the
  new design is a strictly better adaptation of AIF than the present one.
- **Phase exits.** `wm-author` and `wm-reviewer` work as a pair; the reviewer
  judges phase exits.
- **Fuel.** The amount is unknown. Agents polishing small local solutions and
  taking depth-first dives into large spaces show the bound is needed. The hope
  is that AIF itself indicates how to set it.

A way to make "better adaptation" checkable (claude-67): the present adapter
records its own departures from the generic turn. Run `512e33df`'s score law
carries `:departures [:no-ambiguity-term]` and its decision carries `:posterior
{:status :not-applicable, :reason :want-selection-computes-no-posterior}`. A
better adaptation is one whose run records carry fewer such departures: a
posterior over the mission's state, an epistemic term, and a likelihood with a
stated reliability for each instrument.

## 13. Decisions and direction (Joe, 2026-12-21, later)

- **Merge the Lean lines first.** Joe does not recognise `c15/aif-turn` as a
  separate authority. Sent to codex-63 as LM-1: merge it into `darktower` in
  the primary checkout and build; no declaration retired or reconciled in that
  packet.
- **Design patterns for agents.** The active-inference points are also written
  as patterns in `futon3/library/war-machine/`:
  `want-is-a-preference-over-observations`, `spend-fuel-you-can-account-for`,
  `grow-the-cascade-until-it-is-the-solution`. Knowledge is to be pushed into
  the computations where possible and kept as patterns as well.
- **IDENTIFY is to be ungated.** Joe's plan is for agents to write their own
  missions, with IDENTIFY turned into an algorithm (A-identify). His Cambridge
  proposal on AI ethics (meaningful agent autonomy as a precondition for
  studying the moral rights of agents) depends on that and on the WM working.
  So the IDENTIFY exit judge is a role: the operator today, an algorithm later.
  Nothing in this design may assume it is permanently human.

## 14. Build plan (2026-12-21)

Joe: "the first thing is to build the Lean specification and demonstrate to our
satisfaction that it is AIF aligned." Stages are in order; each packet is one
file or one behaviour, authored by a Codex seat and reviewed by claude-67.
No click until stage 5.

**Stage 0, done.** One Lean line (`darktower` `e7df099203`). This document.
Three patterns in `futon3/library/war-machine/`. In flight: repinning the Hazel
crosswalk and manifest (codex-23, RP-1).

**Stage 1, the Lean specification of the adapter.**

- L0 (discovery). What `DarkTower/AIF/Turn.lean`, `RunRecord.lean` and
  `TaskModelContract.lean` require of anything claiming to be an instance:
  the carriers, the hypotheses, and the existing statement of how a run is
  checked against the turn. No new Lean.
- L1 (statements only, must compile). The adapter's types: mission reading
  pinned to a source hash; lifecycle state (phase, residuals, each residual's
  resolver); instrument with a reliability; residual observation; breadcrumb;
  fuel; the outcomes (residual filled, operator return, fuel exhausted).
- L2 (the alignment). The lifecycle click as an instance of the generic turn:
  hidden state = phase and residual fills; observations = instrument outputs;
  likelihood from instrument reliability; preferences over observations,
  including cost; policies = phase steps; expected free energy with both its
  risk and its ambiguity term. Stated with no declared departure, or with each
  departure named.
- L3 (properties). Each a theorem, each with a constructed violating case that
  is refused:
  1. the author's own observation cannot decide a residual;
  2. the step loop terminates for any fuel, and running out is a different
     outcome from filled;
  3. splitting a residual with no new observation changes no belief about
     outcomes;
  4. a stale reading is refused;
  5. a residual whose resolver is the operator yields only an operator return;
  6. the live-field clause still holds of every conforming click.
- L4 (the old adapter as a special case). The checkbox rule is the new adapter
  with one instrument of reliability one, a two-valued state, no ambiguity term
  and no posterior. This is the formal content of "strictly better adaptation":
  the old design embeds as a degenerate case with its departures listed.
- L5 (retire). `SelectedWantCarrier` and `ExecutionWantModality` stop being
  normative for the running machine; `Requirements` Q2 and
  `LiveField.ClickRecord` change as in section 9.
- L6 (read against a real click). Encode run `512e33df`'s recorded facts and
  have Lean state what the new specification concludes about it.

**What "AIF aligned to our satisfaction" means.** (a) L2 compiles with its
departure list empty or explicit; (b) L4 shows the old adapter's departures;
(c) the hazard classes of the 2026-12-20 specification audit (pins checked only
as non-zero, fixed rosters, caller-supplied values proved equal to themselves)
are re-run on the new modules and find none; (d) L6 gives a conclusion about a
real run that Joe agrees is the right one; (e) Joe reads a plain-language
rendering of L1 to L4 and recognises the design.

**Stage 2, Hazel.** Breadcrumb judgments for the first slice in the
right-action shape; the reading store keyed by source hash; the Hazel check
extended from admission to observation and judgment.

**Stage 3, Clojure, aligned through Hazel.** Mission state store; the close
evaluates a residual observation judged by `wm-reviewer`; fuel ledger in
measured tokens with a declared cap; operator-return and fuel-exhausted
outcomes; run record fields.

**Stage 4, checks that run.** The live-field tripwire and the per-run Lean
certificate over the new record; health-chart columns for residuals, fuel and
departures.

**Stage 5, one click on the live field** demonstrating the first slice
(section 9), with the prediction written before it runs.

**Later.** Phase inference from mission text; the stored, growing cascade;
re-readings of completed missions as lore; A-identify.

**First slice throughout:** a technological mission at VERIFY, residual type
"each named claim has a passing executable witness or a recorded mismatch".

## 15. L1 in plain language (mathlib4 `DarkTower/WarMachine/LifecycleTurn.lean`)

Statements only, after three review rounds (codex-63 authored; claude-67
reviewed and made the last small fixes). It elaborates in about nine seconds.
Nothing here is proved about any real click.

**What the machine is uncertain about.** For the first slice: whether one named
claim holds or fails. The machine's record keeps a probability that it holds.
The record is the machine's belief; it is not the hidden state.

**A reading.** The mission source, the hash of the bytes read, and a receipt.
It is fresh when its hash equals the hash of the live source the click selected.

**A residual.** An id, a kind ("this claim has a passing executable witness or
a recorded mismatch"), and who resolves it: the operator, or a named agent.

**Phases.** The seven lifecycle phases, with an explicit list of legal moves
that includes going back (verify to derive, argue to map, document to map).
The record holds the current phase, not a belief over phases.

**An instrument.** What kind of check, at which revision and code hash, and a
reliability strictly above one half and at most one. From the reliability
comes the likelihood: if the claim holds, a passing witness is seen with that
probability and a mismatch with the rest; mirrored if it fails.

**An observation.** Which residual, which instrument, passing witness or
recorded mismatch, a cost bucket, the revision it was run against, who wrote
the work, who judged, and where the deciding evidence came from: an
independent replay, an external judgment, or the author's assertion.

**What a click may end as.** Four outcomes:
- *resolved*: something was observed, the belief moved by Bayes' rule, and it
  is now past the threshold either way (the claim is settled, true or false);
- *observed*: the same, but the belief is not yet past the threshold;
- *operator return*: nothing was observed, beliefs and fuel unchanged, and the
  action was to return a question to the operator;
- *fuel exhausted*: nothing was observed, beliefs and fuel unchanged, and the
  step's declared cost was more than the fuel left.

**The threshold** has an owner and a value strictly between one half and one.

**What every conforming click must satisfy.** The reading is fresh and is the
one the state started from; the click runs against the live field; beliefs are
probabilities; the token cost is the sum of author, judge and instrument costs;
the phase move is legal; what was selected is what was enacted, and the
enactment evidence names the same commit; an observation is of the residual the
click set out to fill, that residual is not reserved to the operator, the
artifact observed is the grounded commit, and the judge is not the author and
the deciding evidence is not the author's assertion; an observing click costs
at least one token, no more than the fuel left, and fuel goes down by exactly
that.

**What makes it an instance of the generic turn.** In addition: the generic
model's likelihood, at the claim's two truth values and the possible
observations, equals the instrument's likelihood times a declared distribution
over cost; the generic run record is a record of that model, that observation
(or of nothing received), that action, and beliefs before and after equal to
the machine's; and the generic record is valid in the generic theory's sense.

**Checked in Lean now.** Four concrete records, one per outcome, satisfy the
outcome obligations (for example: prior one half, reliability nine tenths, a
passing witness, posterior nine tenths, threshold four fifths: resolved; the
same with reliability three fifths: observed, not resolved). Four more, each
breaking one obligation, are refused.

**Stated for later proof.** The author's observation cannot decide; fuel bounds
the number of observing clicks in a run and exhaustion leaves beliefs alone;
splitting without observation changes no belief; a stale reading is refused; an
operator-reserved residual is never attempted and its return is an operator
return; a conforming click runs against the live field.

**Assumptions made explicit.** Cost is treated as independent of whether the
claim holds and of what the instrument says (codex-63 flagged this; it stays
an assumption until run data supports it). The cost bucket in the observation
is not yet tied to the token count. Phase inference and the growth of the
residual set are not specified.

## 16. Decisions taken for L2, revisitable (Joe, 2026-12-21)

1. **Preferences are not handed down between levels.** Each level keeps its own
   pinned preferences; the generic theory's interface (only the starting belief
   goes down) is unchanged. Revisit once a run exists.
2. **Fuel stays in the War Machine adapter**: a preference over the cost
   observation plus the declared hard cap. A generic form is proposed only if
   the adapter version cannot express how fuel changes selection.

L2 therefore proceeds without editing any generic `DarkTower/AIF` module. It is
split: L2a builds the first slice's generic model from an instrument and proves
its likelihood is the instrument's; L2b proves the generic belief update on
that model is the adapter's Bayes update; L2c states expected free energy for
it with risk and ambiguity and lists departures; L2d exhibits a full instance.

## 17. What an operator return must carry (Joe, 2026-12-21)

Joe: "returning to the operator with a specific request and evidence that it
can't be resolved from local info is indeed totally fine."

So an operator return is a legitimate result, on two conditions that the
specification should state:

- **A specific request.** One question about one residual, answerable by the
  operator, not "this mission needs attention".
- **Evidence that local information does not resolve it.** What was read (the
  pinned reading, the cited spans), and why that leaves the residual open:
  either the residual's resolver is the operator, or the available local steps
  were considered and none is expected to settle it.

In `LifecycleTurn.lean` at `9acb61e3f0` an operator return carries only a
residual id and a question string. To add (after codex-63's L2a2, which is
editing that file): the reading hash and cited spans the request rests on, and
the ground for returning (operator-reserved residual, or local steps compared
and found insufficient). In the model's terms the second ground is a statement
about expected free energy: returning scores better than every local attempt.
A return without either ground is refused, as an attempt on an
operator-reserved residual already is.

## 18. L2a state (mathlib4 `91389bbcde`), and a limit codex-63 pointed out

The first slice's generic model is built in
`DarkTower/WarMachine/LifecycleTurnModel.lean`. Hidden state: whether the claim
holds, and whether the instrument was run. Attempting moves to "run"; returning
to the operator moves to "not run". A run instrument gives its reading with the
likelihood its reliability induces; a not-run one gives "no reading" with
certainty. Each action has its own declared cost distribution, so cost depends
on what was done and not on whether the claim holds. Horizon one: act at step
0, observe the consequence at step 1, which is what expected free energy at
step 0 scores (`AIF/Turn.lean:161-166`, `437-444`). Proved: the model is valid;
its likelihood is the instrument's by definition; the two actions predict
different observations; below perfect reliability both readings stay possible.

**Limit.** Returning to the operator predicts "no reading" and so can never, in
this model, reduce uncertainty about the claim. It can beat attempting only
through cost and preference. That is right for a residual reserved to the
operator, but it does not model asking in order to learn. The natural
extension: the operator is an instrument too (very reliable, expensive in
attention), and asking is an attempt with that instrument whose answer arrives
as a later observation. Not in the first slice.

## 19. A residual is a hole to build around, not a stop sign (Joe, 2026-12-21)

Joe: "the existence of a residual doesn't necessarily mean that no work can be
done on the mission, it's not like 'Oh I found one ambiguity better stop and ask
Joe'. Rather, asking me is just one part of the progressive creation of a
well-typed solution given that it can't be achieved in some other way."

Consequences for the design:

- **An operator-reserved residual blocks only what depends on it.** Other
  residuals of the same mission can be worked. This is the ordinary situation
  with typed holes: a term with a hole in it is still well formed, and the
  rest can be built around the hole.
- **Asking is one step among others, and need not end the work.** A question
  can be put to the operator while independent residuals are attempted. The
  answer, when it comes, is an observation like any other (section 18: the
  operator as an instrument).
- **Asking is the step of last resort for that residual**: taken when the
  residual cannot be settled another way, with the specific request and the
  evidence of section 17.
- **What the specification lacks for this:** a dependency relation among
  residuals (which ones need which); an "asked, awaiting answer" state for a
  residual, distinct from open and from resolved; and operator return as a
  non-terminal step. In `LifecycleTurn.lean` today, operator return is a
  terminal outcome of the click, and residuals have no dependencies. The
  property already there is the narrow one: an operator-reserved residual is
  never itself attempted. Nothing there stops work on the others.
- **Correction to section 1's reading of run `512e33df`** (claude-67 wrote
  that a phase-aware machine "would have stopped at IDENTIFY and come back").
  That was too strong. Three of the mission's eight residuals were the
  operator's; the alignment residual the author worked on does not obviously
  depend on any of them. The work was legitimate. What was wrong was the
  accounting, and that the three questions were never put to Joe.

## 20. L2b: the adapter's belief change is generic perception (mathlib4 `d05566d44b`)

`DarkTower/WarMachine/LifecycleTurnPerception.lean`, 286 lines, no sorry or
axiom; elaborated by claude-67. The theorems are about the generic theory's own
update (`bayesUpdate`, `AIF/Turn.lean:299`, as used by `Trial.beliefUnder`)
applied to the model of section 18:

- after an attempt and a reading, the generic posterior probability that the
  claim holds equals the adapter's Bayes update (`attempt_posterior_claim`);
- the cost bucket cancels from that posterior
  (`attempt_posterior_cost_independent`);
- after a return to the operator the probability is unchanged
  (`return_posterior_claim`);
- "no reading" after an attempt, and a reading after a return, have zero
  evidence and the generic update returns no belief;
- a click whose belief transition satisfies the adapter's obligation has, as
  its posterior, the generic posterior (`click_transition_agrees`);
- numeric check: prior one half, reliability nine tenths, passing witness,
  generic posterior nine tenths.

The generic theory predicts through the action first and then conditions on
the observation, as assumed. No generic lemma was missing.

Remaining in stage 1: L2c (expected free energy with risk and ambiguity for
this model, and the departure list); L2d (one full instance including the
generic run record); then L3 to L6. Queued changes to the adapter from sections
17 and 19: operator-return fields; residual dependencies and an
asked-awaiting-answer state.

## 21. L2c: what the slice now says about choosing (mathlib4 `5f816cb696`)

File: `DarkTower/WarMachine/LifecycleTurnEFE.lean`, authored by codex-63 and
then codex-64, each commit read and elaborated by claude-67 (exit 0; no
`sorry`, `axiom` or `native_decide`). Every statement below is about the
generic expected free energy of the built trial (`X.expectedFreeEnergy` from
`DarkTower/AIF/Turn.lean`), not about a quantity defined locally for the slice.

The slice: one claim that either holds or fails; prior probability `b` that it
holds; one instrument with reliability `r > 1/2`; two actions, attempt (run the
instrument) and return to the operator; one step.

What is proved, in plain terms:

1. **Belief before acting is the prior.** The first observation "(nothing run,
   cost k0)" does not move belief about the claim.
2. **G splits into risk and ambiguity** for both actions, by the generic
   definitions. If the declared preference says an outcome the action can
   produce must never happen, G is infinite; that is how a declared-never
   (including an exhausted fuel bucket) rules an action out.
3. **Ambiguity of an attempt** is the instrument's own entropy plus the entropy
   of the attempt's cost. Below reliability 1 it is strictly larger than the
   cost entropy alone; at reliability 1 the instrument part is zero.
4. **Information gain.**
   - A return gains none, for any prior.
   - An attempt gains none when the prior is already 0 or 1.
   - An attempt gains a strictly positive amount when `0 < b < 1`.
   - The amount is `H2(b r + (1-b)(1-r)) - H2(r)`, with `H2` binary entropy.
     Cost does not enter, because cost was assumed independent of the claim.
5. **G = pragmatic cost - information gain**, for each action, as an instance
   of the tree's existing general decomposition. For a return this is pragmatic
   cost alone.
6. **The comparison.** G(attempt) - G(return) = (pragmatic cost of attempt -
   pragmatic cost of return) - information gain of the attempt. So attempt has
   the lower G exactly when its expected information exceeds its extra
   pragmatic cost, and return has the lower G in the opposite case. Both
   directions are theorems with the declared preference left as a parameter.
7. **The policy posterior at the first turn** is the two-way softmax of the two
   G values. The variational free energy term is the same for both policies
   and cancels.

Hypotheses the finite formulas carry: the initial observation has positive
probability; the declared preference sums to one; it gives positive weight to
every outcome the action can actually produce.

Departures and assumptions (also in the module header): likelihood fixed, so no
parameter-learning term; initial observation `(none, k0)`; cost independent of
claim truth given the action; a single residual; horizon one; a return gains no
information; preferences declared in the slice, not handed down; fuel only as a
declared-never preference, not a budget state; uniform habit over the two
policies; policy temperature a free parameter.

Not proved: concrete numeric examples of each ordering (they need real-log
inequalities; left out as not worth the proof cost). Listed under "Not yet
proved" in the module header.

What this does not yet say (see also the 2026-12-21 note on cascades): nothing
about sequencing two actions, about more than one open claim, or about a
return that is answered and continued. A candidate after L3: horizon two with
two squares sharing a corner, asking when the two orders have equal G.

Seat note: codex-63's session stopped producing commits (two turns of about 38
seconds with a plan and no edit; about 81 million cumulative input tokens). The
work moved to a fresh seat, codex-64, which finished it in four packets.

Remaining in stage 1: L1d operator-return fields; L2d (one full instance with a
generic run record); L3 to L6.

## 22. L1d: what an operator return carries (mathlib4 `dcf6a6c6e8`)

Authored by codex-64, read and elaborated by claude-67 (all four adapter files
exit 0; no `sorry`, `axiom`, `native_decide`, no Boolean attestation field).
Implements section 17.

An operator return now carries: a question; the hash of the reading it rests
on; cited byte spans of that reading; and a ground, which is either
"operator-reserved" or "local steps insufficient" with the list of local
actions considered and the reason each falls short.

Checked by the adapter (`OperatorReturnValid`): question non-empty; hash equal
to the reading's hash; at least one cited span; for the first ground, the
residual's resolver really is the operator; for the second, a non-empty list
whose entries name this residual, an action and a reason. An operator outcome
in a click must now satisfy this. Refusals are theorems on constructed cases
(empty question; no spans; operator-reserved claimed on an agent's residual;
empty considered list), and one valid return of each ground is constructed.

Stated, not yet attached to anything (`LocalReturnEFEObligation`): the return's
expected free energy is no greater than that of each considered attempt. It
takes the numbers as arguments, so by itself it constrains nothing. L2d must
supply them from the built trial's generic expected free energy.

Review findings left open, to be closed with L2d:
- a cited span is not required to be well formed (start before end) or to lie
  within the reading;
- there is no constructed refusal for a wrong reading hash (the predicate does
  refuse it);
- the reasons are free text; the adapter checks they are present, not that
  they are true. That is the same standing as an author's statement anywhere
  else in the design: the reviewer judges it.

## 23. L2d: the slice trial has no valid generic run record (2026-12-21)

mathlib4 `b13ebf5199` (span and hash refusals), `1a1a190bf2` (return ground
tied to generic G). Report: `~/storage/c67/L2d-record-obstruction.md`
(codex-64; preference claim checked by claude-67 against
`DarkTower/AIF/RunRecord.lean:139-143`).

Done:
- A cited span must have start before end; a wrong reading hash and a malformed
  span are refused in constructed cases. `MissionReading` has no length, so
  spans are not bounded above.
- `LifecycleTurnReturnGround.lean`: for a return grounded on "the attempt is
  insufficient", the stated obligation with the built trial's generic G values
  holds exactly when G(return) <= G(attempt); it follows when the attempt's
  information is less than its extra pragmatic cost; and it is refused when the
  attempt's information exceeds that cost. So that ground is now a statement
  the model can contradict.

Blocked: one full `LifecycleTurnInstance`. The generic run record
(`TrialRecord.Valid`) reads the likelihood and the preference from positive
count tables and requires strictly positive preference at every outcome. The
slice has
- zero preference for a declared-never outcome (how fuel was represented);
- likelihood zeros that are part of its structure: a probed state cannot
  observe "nothing run", and a not-probed state cannot observe an instrument
  value; also zeros at reliability 1 or a zero cost mass.
Transition zeros are accepted by the record; the prior over the not-yet-probed
states can be handed down.

Ruled out: recasting a return as a step that "receives nothing". In the generic
layer that is a fact about a past recorded step, not an outcome planning can
predict; and without the probe factor the two actions have the same generic G.

Open choice (to Joe):
- A. Keep the slice, restrict to positive preferences and reliability below 1,
  and approximate the structural zeros within the record tolerance. Small, but
  the record would then state a small positive number where the model states
  zero.
- A2. Build the slice trial itself from count tables: instrument reliability,
  cost masses and preferences read from counts with positive pseudo-counts
  everywhere. The record is then exact, the likelihood can be learned from past
  witnesses (departure 1 goes away), and "never" becomes "very unlikely" in the
  model with the hard fuel cap enforced by the adapter's fuel rule. Cost: the
  L2a to L2c theorems are stated for the exact-zero likelihood and must be
  restated for a general full-support one; the closed forms change.
- C. Change the generic record to admit zeros. Exact, but a large change
  across the generic layer and its checkers.
claude-67's recommendation: A2, pending a size estimate.

## 24. Sizing of the count-derived slice (report `~/storage/c67/L2d-A2-count-derived-slice.md`)

codex-64, read-only; constructor names spot-checked by claude-67
(`TrialRecordOfRun.lean:301` `trialOf`, `:723` `runRecord_valid`).

- The generic layer already builds a trial from count tables
  (`Concentrations.trial`, `trialOf`) and proves its run record valid at
  tolerance zero (`runRecord_valid`). That route requires positive counts for
  the transition as well, and it carries a novelty term (the value of learning
  the likelihood).
- If the slice goes that way in full (A, B and C from counts, D handed down)
  the record comes from the existing theorem. A deterministic transition would
  need the generic constructor extended.
- Of the present theorems: about 10 carry over, 30 to 40 need restating, 8 to
  12 are lost because they assert an exact zero (impossible observations, the
  declared-never infinities, the exact 9/10 example).
- Restated shapes: G = pragmatic cost - information - novelty; information =
  H(mixture) - b H(row holds) - (1-b) H(row fails); "a return gains nothing"
  holds only if the two not-probed rows are built from one shared count row,
  which is an adapter construction, not something the generic counts enforce.
- A theorem relating the exact-zero model to the count model as pseudo-counts
  shrink is feasible but hard; not proposed.

Awaiting Joe's choice among A, the count-derived slice, and C (section 23).

## 25. L2 closed: a count-derived click is an instance of the generic turn (2026-12-21)

mathlib4 `darktower` at `e6a4ddae0a` (not pushed). Nine slice files, each
checked alone with `lake env lean`, exit 0, no `sorry`, `axiom` or
`native_decide`. The five exact-zero files are unchanged since `1a1a190bf2`.

**What is proved.** `exists_count_instance`
(`LifecycleCountSliceInstance.lean`): for a click that attempted a residual and
got a reading, with tables read from positive counts, there is a run of the
stock generic trial whose stock run record is valid at tolerance 0 and which
makes the click a `ModelLifecycleTurnInstance`. The instance has five fields:
the record's facts are the click's facts; the adapter rule; the click's two
tables are the trial's tables; the record represents the trial; the record is
valid.

**Two corrections to the specification found on the way.**
1. The old adapter rule contained the single reliability-number belief formula
   four definitions down. `ModelAdapterConsistent` is the same rule with only
   that clause exchanged for "the retained belief is the claim-truth share of
   the generic update under the tables the click carries". For outcomes with no
   observation the two rules are proved equivalent
   (`modelAdapter_iff_of_not_observed`); at the exact tables the old rule
   implies the new one (`exact_modelAdapter_of_legacy`).
2. The old `RecordRepresentsTrial` asked for the selected action and the
   reading in one step of the record, and for the after-belief to be the mass
   of one state. The generic record puts the action in one step and the
   reading in the next, so no stock record could have met it, for the
   exact-zero slice either. `ModelRecordRepresentsTrial` asks for the two
   consecutive steps and for the claim-truth share.

**The belief is one belief.** `count_modelTransition` gets the table-level rule
from the trial's generic update (carried back to named states by
`exactUpdate_pullback`). `beliefUnder_zero_eq_prior` shows the initial
"no reading yet" observation leaves the handed prior unchanged, and
`step_one_belief_eq_update` shows the record's step-1 belief is that same
update. So the instance's two hypotheses about the after-belief are the same
statement.

**Refusals.** `exact_model_refused_by_count` is closed (no mismatch supplied by
the caller): the exact-zero tables are refused against a count trial at the
entry "probed and no reading". `correspondence_refuses_A_mismatch` and
`transition_refuses_wrong_marginal` are the general forms.

**The placeholder is gone.** The uniform 1/4 cost masses and `countCarriers`
were deleted. The model predicates take the trial and the three encodings and
read no cost-mass field.

**Hypotheses the instance keeps** (facts about a click, not about the model):
the adapter facts no table determines (live field, boundary, step cost, fuel,
threshold); the after-belief equals the generic one; the generic turn's action
is the attempt.

**Open, stated in the file headers.**
- Operator return under count tables: the adapter keeps the belief unchanged;
  the generic belief moves by the transition leak. No instance for a return.
- "The turn's action is the attempt" is a hypothesis; the ordering theorems in
  `LifecycleCountSliceEFE` say when attempt has lower G but are not joined to
  the turn's selection.
- The reverse implication (new belief rule to old) at the exact tables.
- Strict positivity of state information and the claim-truth share (5d, 5e).
- The old instance predicates (`LifecycleTurnInstance`, `RecordRepresentsTrial`,
  `AdapterConsistent`) remain in `LifecycleTurn.lean`, unsatisfied by any stock
  record. Retiring them belongs to L5.

**Not run on anything live.** These are theorems about the model. No click,
no live-field data and no runtime record entered. L6 (encode run `512e33df`)
is the first contact with a real record.

## 26. L3: the six properties against the current rule (2026-12-21)

mathlib4 `721a7633b6..58016e19d9`, new file
`DarkTower/WarMachine/LifecycleProperties.lean` (codex-64; reviewed by
claude-67 by reading the file in full). Report:
`~/storage/c67/L3-properties.md`. Theorems about the rule only; nothing live.

The conformance predicate is `ModelConforms c := ∃ model,
ModelAdapterConsistent ⟨c, model⟩`.

**Proved as stated.** (6) a conforming click runs against the live field;
(1) its observation has a judge different from its author and is not an author
assertion; (4) its reading matches the selected live source's hash, and it has
a selected source; (2) the number of observing clicks in a run is at most the
starting fuel, fuel never increases, each observing click spends at least one
token, and an exhausted click has no observation and leaves beliefs alone.

**Found false or unbounded, each with a proved counterexample.**

- Fuel does not bound the run. For every n there is a conforming run of n
  clicks from one state: the same exhausted click repeated. Returns and
  exhausted clicks cost nothing and nothing makes them final.
- (5) is false in both clauses. A click may select an attempt on a residual
  reserved to the operator and end exhausted; a click may select a return and
  end exhausted instead of as an operator return. What is true: no observation
  is made of an operator-reserved residual, and that needs residual ids to be
  distinct, which the state does not require.
- (3) The minimal split (children take the parent's resolver, beliefs and fuel
  untouched) preserves beliefs. But an exhausted click may change the residual
  list, so "only a split changes the residuals" is false.

All four come from one place: the rule says little about clicks that observe
nothing.

**Review finding (test adequacy).** The file exhibits no conforming click that
observes anything. Its violating cases are variants of `resolvedClick`, which
itself does not conform (its reading does not match the example live pin), so
each differs from a conforming click in more than the named field. The
refusals are proved through the named clause and are correct, but until a
conforming observed click is exhibited, properties 1, 2 and 4 could hold of
observed clicks only because there are none. L3b supplies the witness.

**Decisions for Joe** (claude-67's recommendation in brackets): residual ids
distinct in a well-formed state [yes]; an exhausted click and an operator
return end the run [yes; then run length is at most fuel + 1]; a click that
observes nothing leaves phase and residual list as they were [yes]; an attempt
may not be selected on an operator-reserved residual whatever the outcome
[yes]; a return costs fuel [not now; record it as open]; how a child's belief
starts after a split [open].

### 26a. Joe's rulings on the section-26 decisions (2026-12-21)

Joe: "I agree with 1-5; in particular a return is basically a standard UI
continuation (e.g. the WM gets its own REPL). It might cost *mana* but that's
different from fuel which governs recursions. As for 6 ... I don't have a view
on it yet, that will need some theoretical analysis."

Decided:
1. Residual ids are distinct in a well-formed state.
2. An exhausted click and an operator return each end the run.
3. A click that observes nothing leaves the phase and the residual list as
   they were.
4. An attempt may not be selected on an operator-reserved residual, whatever
   the outcome.
5. A return costs no fuel. Fuel governs recursion (the step loop). A return is
   a continuation of the conversation with the operator; if it has a cost it is
   in a different quantity (mana), not modelled yet.

Open: 6, how a child's belief starts after a split. Needs analysis before a
rule is written; the minimal split of L3 (beliefs untouched) stands meanwhile.

To do (L3c, after L4b): write 1 to 4 into the rule, then prove property 5 as
originally stated, run length at most fuel + 1, and "a no-observation click
changes neither phase nor residuals"; the L3 counterexamples become refusals.

### 26b. Decision 6 as a measure question (Joe and claude-67, 2026-12-21; analysis not done)

Joe: the parent's belief constraining the children jointly "reads as intro to
measure theory". The reading, to be checked:

- A split refines the partition of claim-truth: the parent's two cells
  (holds, fails) become the 2^n truth assignments of n children, with "parent
  holds" the single cell "every child holds".
- Property 3 (a split with no observation changes no belief about outcomes)
  is then: the new measure on the fine partition, restricted to the coarse
  one, is the old measure. Mass of "every child holds" = the parent's belief.
- The per-residual beliefs the state stores are only the marginals. They do
  not determine the joint. For parent belief p and child marginals b_i the
  constraint is max(0, sum b_i - (n-1)) <= p <= min b_i, and many joints fit.
- So the rule needs a choice of joint (independent children, maximum entropy
  given p, or fully dependent), and the state needs to carry it, because an
  observation of one child should move belief about its siblings unless they
  are independent. The current `claimBelief : ResidualId -> Q` cannot say this.

## 27. L4: the checkbox decision is the belief rule with a perfect instrument (2026-12-21)

mathlib4 `f2908cc616..65be50743a`, new file
`DarkTower/WarMachine/LifecycleCheckboxSpecialCase.lean` (codex-64; read in
full by claude-67). Discovery report: `~/storage/c67/L4a-old-adapter.md`.

**What the discovery found.** There is no old adapter in Lean to embed. There
are two fragments nothing else imports: a want list passed through unchanged
(`SelectedWantCarrier`, whose preservation theorems prove an input equal to
itself) and the checkbox decision "completed iff every want token is in the
token set" (`ExecutionWantModality`). The rule the running machine used
(checkbox, same-commit receipt, accepted increment) is not stated in Lean. The
checkbox carries no belief.

**What L4 therefore claims.** Not "the old design is a special case". The
decision rule is. Under one interpretation written in the file (all tokens
present = passing witness, otherwise recorded mismatch):

- with reliability one and a prior strictly between 0 and 1, "completed" holds
  exactly when the belief after the reading is 1, and either reading resolves
  the residual at every allowed threshold (`checkbox_is_perfect_belief_rule`);
- below reliability one this fails: at reliability 9/10, prior 1/2 and
  threshold 19/20 one passing witness gives belief 9/10, not resolved
  (`imperfect_passingWitness_not_resolved`);
- at reliability one the instrument's ambiguity is zero, the step's ambiguity
  is the cost entropy alone, and the attempt still carries positive
  information for an interior prior.

**What the old rule lacks** (file header, with locations): a pinned fresh
reading, live-field conformance, an independent judge and evidence provenance,
fuel and cost arithmetic, a breadcrumb, selected/enacted agreement with a
grounded commit, and a threshold with an owner. No record embedding is claimed
because every one of these would have to be invented.

**Limit of the interpretation (reviewer's note).** Reading a missing token as a
recorded mismatch makes "not completed" a refutation (belief 0). The old rule
meant "not yet". A closer reading is an instrument that can only say pass or
say nothing; that is not in the file and may be worth one theorem later.

Joe, later the same day: the workup "also reminds me of a game tree. So whereas
the cascade is like a developing world model, the splits are more of an
inferential artefact." Reading (claude-67, to be checked): a split is a node of
a search tree over one mission (all children needed = an AND node; alternative
ways to fill one residual = an OR node), built during planning and discarded
with the mission. The cascade is the generative model that persists and
learns. Two consequences to test: (i) the joint over children is then not a
free choice of rule but should be read off the cascade (children that rest on
the same patterns are correlated); (ii) fuel, which Joe says governs
recursion, is the depth and breadth budget of this tree.

## 28. L3c: Joe's rulings written into the rule (2026-12-21)

mathlib4 `ca4e4786dd..c6e150e7a6` (codex-64; rule diff and the refusal and
termination proofs read by claude-67; all eleven lifecycle files check).

`RuledClauses` is one further conjunct of `ModelAdapterConsistent`
(`LifecycleClickModel.lean`): distinct residual ids before and after; a click
that receives nothing keeps phase and residual list; no attempt selected on an
operator-reserved residual; an exhausted outcome requires a selected attempt;
a selected return ends as an operator return. The last two are claude-67's
derivation from ruling 5 (a return costs no fuel) and are marked so in the file.

Now proved: property 5 as first stated, both clauses, no extra hypothesis
(`modelStep_operatorResidualOnlyReturns`); no observation of an
operator-reserved residual, without the uniqueness hypothesis; a
no-observation click preserves phase and residuals. The three L3
counterexample clicks are refused, each by the clause it violates.

Ruling 2 is in the definition of a run, not in the single-click rule:
`RespectsTerminalOutcome` (every click but the last observes). For such a run,
length <= fuel + 1 (`terminalRun_length_le_fuel_add_one`); two returns in a row
are refused. Without that condition runs are still unbounded (a conforming
return repeated), proved as `arbitrarily_long_clickRuns_without_terminal_rule`.
So the runtime must enforce the terminal condition on runs; the per-click
certificate cannot.

### 26c. What DarkTower's theory says about splits (codex-80 discovery, 2026-12-21)

Report: `~/storage/c67/SP-6-split-joint-tree.md` (read-only; three citations
spot-checked by claude-67). No Lean work is dispatched from it; Joe decides.

- **Joint over children, fixed:** already an instance. The generic model has
  one finite state type, and a product of child truths is one finite type.
- **Splitting during work:** not in the theory. Model and state space are
  fixed within a trial and across carried trial records; there is no map
  between generative models. The fitting object is a new trial per split plus
  a stated relation to the old one (coarse map, pushforward of the belief).
  A named departure: "model refinement at a trial boundary".
- **The parent's belief is not a sound running summary.** Updating then
  summarising equals summarising then updating only if the observation cannot
  tell apart fine states the coarse map identifies. Observing one child does
  tell them apart (among "parent fails": which child failed). So after a
  split, belief must be kept over the children jointly; the parent's number
  is derived, never updated directly.
- **Joint from the cascade:** possible but not with what the cascade carries
  now. A pattern's posterior mean is not a distribution over joint pattern
  success, and there is no model from pattern success to a child's truth.
  Smallest model: one shared success variable Z, two child truths independent
  given Z. The conditional independence is itself an assumption.
- **Fuel as tree budget:** outside the theory as stated. Policies are flat
  sequences over a fixed horizon; there is no tree search or depth bound. A
  fixed bounded AND/OR tree can be compiled to flat policies; a tree that
  grows, with a recursion budget, needs a new object and a theorem relating it
  to fixed policies.
- Proposed order if built: two-child AND joint and the no-observation split
  contract; common-cause construction; commuting condition with the
  child-observation counterexample; trial refinement; bounded tree compiled
  to policies; only then fuel.

## 29. L5b: old predicates retired inside Lean (2026-12-21)

mathlib4 `8652cc38e0..f3e4eea508` (codex-64; reviewed by claude-67: diff stat,
loss inventory, grep of the removed names, all eleven lifecycle files and
`ExecutionWantModality` check). Readers report and inventory:
`~/storage/c67/L5a-retirement-readers.md`.

- `SelectedWantCarrier.lean` deleted (no reader; its theorems proved an input
  equal to itself). `ExecutionWantModality.lean` kept with a historical header,
  only as the old side of the L4 comparison.
- Removed from the lifecycle files: `AdapterConsistent`,
  `LifecycleTurnCarriers`, `InstrumentLikelihoodCorrespondence`,
  `RecordRepresentsTrial`, `LifecycleTurnInstance`, and the `carriers` bridge.
  The one rule is `ModelAdapterConsistent`. 46 lines added, 186 removed.
- Kept: the cost, boundary and outcome definitions the rule is built from; the
  scalar belief formula, with the theorem that it implies the model rule at
  exact tables; `LifecycleClickRecord`; the live-field rule untouched.
- Nothing from L2 to L4 is lost: the eight deleted theorems were either about
  the unread carrier or bridges into removed predicates, and the refusal of a
  mismatched likelihood table survives without the carrier wrapper.

Not done, waiting for Joe: renaming the two source fields of
`LiveField.ClickRecord`, and strengthening `Requirements` Q2 from "reading
digest non-zero" to equality with a structured reading authority read
independently at run time (25 + 3 Lean tests restated; futon2 run-facts
projection and one test changed by codex-23).

## 30. L5c: click record source roles and Requirements Q2 (2026-12-21)

mathlib4 `38d81d229e`, `bdb493235f`, `6667e05313` (codex-64) and `3e834a1a13`
(claude-67, review fix). Joe approved both changes. Report:
`~/storage/c67/L5c-clickrecord-q2.md`.

- `LiveField.ClickRecord`: `wantSource` is now `readingSource`,
  `acceptanceSource` is `observationSource`. The twelve conjuncts of
  `RunsAgainstLiveField` are unchanged in meaning (diff read: names only). A
  record that differs from the conforming one only in a foreign reading source,
  or only in a foreign observation source, is refused.
- The record's `acceptance` payload has no reader (two constructor
  assignments only). Not removed yet.
- `Requirements` Q2: a construction's reading is a `ReadingAuthority` (source
  pin, content hash, receipt hash). It must equal the run's retained authority
  and its content hash must equal the selected live source's hash; the two
  sides are separate fields of the run facts with separate producers. Four
  one-field refusals, including the case the old rule accepted (a non-zero
  digest that is not the live source's hash).
- Review finding, fixed: the new rule had dropped the non-absence test, so a
  run with every reading field 0 agreed with itself and passed (confirmed
  against the previous build). Three non-absence clauses restored, with
  `absent_reading_everywhere_not_Q2`.

Outside Lean, pending (codex-23): futon2's run-facts generator and one test
emit the old shape and will not elaborate against the new `Requirements`. Where
the run record does not retain a reading receipt or the live source's hash,
the projection must emit "not retained" for Q2 (unverifiable), not a filled
value.

L3, L4 and L5 are closed on the Lean side. L6 is next and is to be specified
with Joe (real run, "all of the above", DiagramProver harness).

## Vocabulary settled with Joe, 2026-12-27 (interactive; recorded by claude-67)

Each line was put to Joe and accepted or corrected by him; quotations are his.

- **Want: retired.** "Breadcrumbs were supposed to replace wants." Calling wants preferences
  "is confusing because C is already a description of preferences".
- **Preference: C only.** "the preference would be to observe beneficial outcomes being realised".
- **Breadcrumbs:** "a progressive typing of the construction, from a vaguely stated informal hole
  up to a clear statement of what is to be built in VERIFY". Not one per phase. No completion
  criteria at IDENTIFY: "The breadcrumbs are there to avoid a list of pre-computed 'wants' and
  sneaking them back in as completion criteria in IDENTIFY is of no use to me." (Joe: this
  description "now passes muster".)
- **Completion:** nothing precomputed. The statement of what is to be built comes out of the
  breadcrumbs at VERIFY; INSTANTIATE is checked against it.
- **Benefit link:** every mission is linked to an expected, potential or putative benefit; "it is
  not the same as completion criteria".
- **Right-action semantics:** "precomputed and gives an idea of what is to be constructed. But
  again, it is not a completion criterion."
- **Benefit realised:** a later observation, if ever. Open: "when and how we check whether the
  benefits were actually realised". Joe accepted as reasonable: the right-action benefit-and-harm
  lens already names the observation that would witness a benefit, and the check is a future of
  the same kind as the operator's answer (his 2026-12-23 "delayed credit").
- **Direction, not yet a build instruction:** "maybe we do need the deferred by-benefit reading
  and weighting, i.e. just completing missions is indeed kind of boring relative to high-benefit
  capability-enhancing missions"; "the futures in which the benefits are probed should come into
  play, and ... this can bring the war machine more into alignment with nomad science as a
  concept". In the Lean today the upper level prefers "mission delivered", yes or no
  (`LOCK-A0-A3.md:916`, `:992` record benefit weighting as a path not taken).
- **Residual: not used at all.** Joe: "I suggest we simply do not use the term residual at all."
  The general thing (what a reading finds, what a click works on, what a breadcrumb leaves over)
  is a **hole**: untyped, typed, or filled. What goes back to the operator has no settled name yet
  (claude-67's working name: operator question). The reading's labels "want-unknown" and
  "value-missing" are to be renamed with it (working names: untyped hole, typed hole).
- Still unsettled on this day: who decides that a hole goes to the operator, and which reading
  the build consumes.
- **G, the minimum, and fuel (Joe, later the same day).** "missions are never ranked against each
  other by G"; G compares policies. "we compute an exact approximation, but not a true minimum,
  and this is one place we need some notion of fuel. Because there is no pre-computed policy, we
  need heuristic and incomplete methods to find our low-G cascade." So each G that is evaluated is
  exact, the cascade chosen is the lowest found by an incomplete search, and fuel governs that
  search's recursion. Note by claude-67: unlike a recursion with a measure, more fuel here can
  find a different cascade, so a record should say the choice is the best found within the fuel
  given. Also Joe: "C can itself change as long as we allow learned" C; C is fixed within a trial
  and moves with learning across trials.

## Changes that follow from the settled vocabulary (Joe: "please make the changes as outlined or delegate them to claude-71", 2026-12-27)

Joe: "some changes would be conceptual, not just terminological". Sorting accepted by him as the
outline. Measure: `holes/labs/wm-contract/vocabulary_check.py` (909 retired-term uses on the
aligned route at the start; the count is the surface, items 1 to 7 are the work).

Conceptual, with owner:
1. **The states of a hole** (claude-67, Lean). The lifecycle Lean models one stage only: an item
   is "this claim has a passing executable witness or a recorded mismatch" and the click's hidden
   state is whether the claim holds. That is a typed hole waiting to be filled. The typing itself
   (informal hole, through MAP, DERIVE, ARGUE, to a clear statement at VERIFY) has no model.
2. **No completion stated in advance** (claude-71, build; claude-67, Lean). No intake or
   selection step may require a completion definition. The 37 uses in `LifecycleClickReader.lean`
   are the encoded exclusions of historical run `512e33df` and stay as history.
3. **"Want" as a carrier of meaning** (claude-67). `LifecycleCheckboxSpecialCase.lean` (21 uses)
   and two other lifecycle files state things in terms of wants; restate in terms of breadcrumbs
   and C, or mark as a statement about the old rule.
4. **What C prefers** (claude-67, Lean; direction from Joe, not yet a build instruction). From
   "mission delivered" toward benefits, with benefit realised as a later observation.
5. **Fuel** (claude-67). It governs the cascade search; the contract for stopping that search is
   named in `ActiveInferenceProfile.lean` and not written. The token balance is gone from the
   lifecycle Lean (mathlib4 `8e1feb1b27`, not yet reviewed by claude-67).
6. **Who decides that a hole goes to the operator** (Joe; unsettled). The `Resolver` removal
   stays on hold.
7. **Which reading intake consumes** (claude-71, build). The design names the pinned
   prose-to-hole record; the merged snapshot writer `cde89f324` reads the old runner's
   `wm-target-readings` store.
Also for claude-71: DiagramProver is to help learned C "not get stuck on dumb stuff" (Joe), so
the run record must keep C before and after each click and the records must be chained.

Terminological, after the conceptual items: "residual" to "hole" where it only names the cited
place a click works on (Lean, adapters, ledger, lock note, paper plan); a label for the engine's
numeric limit that is not confused with the search bound.

### Under test before being finalized: three rules against endless or blocked splitting (Joe, 2026-12-27)

Joe: "Axolotl has blocked on too many splits and I think we'll see similar things showing up here
if we're not careful. Either we split indefinitely which isn't great or we say oh we're going to
limit the number of splits and then we block on that." And: "Let's add them ... to the design for
the war machine and test it in Axolotl so we don't lose track of what we're doing ... as something
that's being tested before being finalized."

Evidence from the Axolotl queue (counted by claude-67 from its database, 2026-12-27 13:30Z, 102
items): 50 discoveries, of which 27 split, 10 were refused a split at the depth limit of 2 and sat
held, 12 held otherwise; 33 implementations, of which 15 were accepted, 11 split again, 5 held.
Of 35 lines of work that began with a discovery, 9 reached an accepted fix.

Rules, stated for holes; status of each is PROPOSED, UNDER TEST IN AXOLOTL, not part of the
specification:
1. **A split must itself be a typing step.** Breaking a hole into parts counts only if an
   independent judge accepts the breakdown as a more definite statement than before, so every
   split banks a breadcrumb. (Section 4 already says a split with no new evidence changes no
   belief and registers as nothing.) Axolotl form: a split child must name the gain it lands by
   itself.
2. **Bank the partial.** If part of a hole can be filled now, fill it and leave the rest as a new
   hole. Axolotl form: an implementation that closes some of its forecast rows lands those and
   lists the rest as follow-ups.
3. **Running out is an action, not a block.** When the search bound is reached the machine takes
   the best available action: fill what is typed, or return to the operator with a specific
   question and the evidence. Axolotl form: an item that reaches the limit raises a question
   instead of sitting held.
The measure for the test: the share of lines of work that reach an accepted fix (9 of 35 before),
and the number of items held at the limit with no question raised (10 before). Also from the
same discussion: depth is the wrong thing to limit; the effort spent searching before a choice is
what is bounded, and the choice among split, fill and return is made by G.
Joe has also accepted as reasonable, for the states of a hole: typing is judged by an independent
seat in the way a fill is, and completion enters only at the fill, against the statement the
typing produced.

## Typing a hole uses the existing one-step trial (2026-12-27; recorded by claude-67)

Joe asked for a case, from what the current trial does, on whether typing is a
separate phase. The fill trial (`LifecycleTurnModel.lean`) is one step with two
actions, attempt or return to the operator, over one binary claim probed by an
instrument; it forgets which hole it concerns. The approved hole-state
statements (`LifecycleHole.lean`) map "the proposed statement is adequate or
inadequate" onto the same holds/fails truth, the same two verdict values and
the same Bayes update. So typing is the existing "attempt" asked about a
different claim, not a new phase and not a third trial action.

Joe, 2026-12-27: "let's get the three-phase model actually working, and … if
we've got to leave anything to one side in order for it to work, we will, but
… selecting an action and then enacting it feels to me quite akin to the typed
model that we've been talking about and so if we can align those steps, that
will reduce the complexity and increase the chances of the whole thing working
end to end."

Built on that (Lean packet H3-4, mathlib4 `darktower`, base `1d0fe8546f`):
- a lifecycle action `typeHole`, projected onto the trial's `attempt`;
- a belief about the typing claim held separately from the belief about the
  fill claim, so neither is reset or inherited;
- outcomes untyped -> typed (resolved) and typing observed (not resolved).

Correction, same day (Joe): construction is not left to one side. "We can't
really leave to one side how the machine constructs the choice of which hole
to work on and what to propose or attempt because that's the fundamental part
of action selection, just like the machine has to construct a cascade in order
to choose which mission to tackle in the first so-called outer phase; it has
to be able to read that cascade and propose an action from that cascade in the
inner action selection phase."

The Lean already states this as a ruling: `ActiveInferenceProfile.lean` (task
selection -> cascade construction -> action selection; `no_task_to_action`
rejects a direct bypass). The lifecycle click imports none of it
(E-wm-causal-harness-and-adoption.md section 2, line 64), so as specified it
is the bypass: its selected action, and H3-4's typing proposal, are handed in.
I read Joe's "three-phase model" as the three hole states; it is this profile.

Open, to be designed with Joe before further Lean: the join of the lifecycle
click to the profile. My reading, not his words: layer 2 (construction)
produces the typed statement of a hole, layer 3 (action) the fill attempt.
Discovery D-A3 (codex-29) reports what each profile field needs.

## Joining the lifecycle click to the three-layer profile: proposal for Joe (2026-12-27, claude-67; not approved)

Source: discovery D-A3 (`~/storage/codex-29/D-A3/REPORT.md`, Lean read at
mathlib4 `1d0fe8546f`, futon2 `4b5c215a4`). I checked the profile's field list
(`ActiveInferenceProfile.lean:208-228`), `IsUnitEnactmentOf`
(`AIF/Construction.lean:646-650`), `Readers` (`AIF/CascadeBuild.lean:625-638`)
and `cascade_policy.clj:284-296` against the report.

What plays each part (my proposal):

| Profile part | In the lifecycle | Exists today |
|---|---|---|
| task | an admitted mission of the live field | names exist; no task-selection trial over them |
| situation | the particulars of the mission's pinned reading and its holes | reading and holes exist; no projection to particulars |
| pattern pool | library patterns fitted to that situation at the time of choice, each as a double square (IF, HOWEVER, BECAUSE, THEN) | nothing fits patterns to a reading |
| layer 2, construction | a build trial: add a fitted pattern, join two, or hand over; its observations are fit verdicts from an independent judge, a run of what was built, and a review | Lean `CascadeBuild` states it generically; no lifecycle instance; the typing click has the shape of the fit verdict |
| typed statement of a hole | read from the handed-over cascade, not supplied separately | H3-4's proposal is handed in |
| layer 3, action | a trial whose actions are the units the cascade generates; a unit is enacted as a fill attempt, the empty unit as a return to the operator | the two-action trial is not this: its actions are not generated by a cascade |
| per-attempt observation | instrument verdict, judge independence, Bayes update, breadcrumb | exists, kept |

Existing Clojure: every construction seam takes interpretations, a pattern
repository, a candidate family or a ranked menu as input; none fits patterns
to a prose-to-hole reading. None of the 152 admitted readings can be taken as
input (no adapter; they were not attempted). The one click-time library search
belongs to the retired want route.

Missing Lean statements, smallest first (D-A3 section 5): reading -> situation
particulars; a fitted occurrence of a pattern at a cited span; typing verdict
implies build-level fit verdict; a construction run hands over a cascade;
the cascade determines the typed statement; the cascade generates the unit
roster (with the empty unit); units map to lifecycle actions; the action
trial enacts only generated units.

### Joe on acting from a cascade (2026-12-27, dictated; his words)

"our cascades are these double squares joined at corners things that have yet
another cognitive science interpretation as conceptual blends with inputs from
reality so no, we haven't fully articulated how that leads to action selection
and again, we basically need a join of two cascades that allows us to take a
cascade for selecting an action and a cascade that we've built that tells us
what to do and put them together … given a cascade, how do you act on it, or
given a conceptual blend or complex of different conceptual blends and data
what should you do about it, and in what order seems like something we're well
prepared to articulate at this stage using exactly G over cascades minimizers
so it could be also that we look at sub cascades of the assembled plan and
look at specific sort of runs like ski runs down a mountain and look for the
paths that minimize G relative to the current state of play with the build,
but what's different now from previous attempts, is that because of what we're
doing with the breadcrumbs we're building up a typed construction as we go so
we've kind of got an above mountain and a below reflection of that mountain in
our typed construction and so there's articulation of the conceptual territory
into a typed domain that's adjacent to it and I've really got to imagine that
the energy minimizing framework we've talked about applies to this
construction."

My reading (claude-67, not his words), in terms the Lean already has:
- A run down the mountain is a policy generated by the built cascade from the
  current situation (`Generates` / `GeneratesUnits`, `AIF/Construction.lean`):
  an order of units in which each unit's needs are met when it is used. G is
  already defined per such policy; the same patterns in a different order are
  a different policy with its own G (Requirements Q10).
- The reflection is the hole list. Each THEN corner of a fitted pattern in the
  cascade corresponds to a hole: typed when the pattern is fitted and judged
  adequate, filled when its unit is enacted and judged. The "current state of
  play with the build" is the situation: the reading's particulars plus what
  the filled holes have produced. Filling a hole adds its product to the
  situation, which changes which runs are generated and their G.
- Not yet articulated by me: the "cascade for selecting an action" and its
  join at corners with the built cascade. The Lean composes the layers as
  nested trials (`SelectThenAct`), not as a join of two cascades.

### Joe: not a join; patterns that read an action off a cascade (2026-12-27, dictated; his words)

"this could also be a place … where we could bring in Ostrom because what she
considers to be an action situation is very similar to what I think about as a
blend and what we think about policies, she's got a name for that it's called
policies so I think what we're doing is we're effectively moving from the
cognitive science domain into the type theoretic domain and our action
situations, our typed constructions. So what I said about the join of two
cascades is simply that we have to have some design patterns that we use for
reading off an arbitrary cascade to select an action. So join might be the
wrong word, it's more like a Turing machine where instead of running it on a
tape, we run it on a cascade."

My reading (claude-67, not his words): each layer has a pattern set that is
the program, and something it reads. `futon3/library/task-selection/` reads
the live field and history; `cascade-construction/` reads the library and the
mission's situation and builds a cascade; a third set, which does not exist
in the library today, reads the built cascade together with the typed
construction and yields the next action. The Lean's `GeneratesUnits` is one
fixed reading rule (take a unit whose needs are met); under Joe's statement
the reading rules are patterns, so there can be several and they are chosen
among like any other policy. Not checked: Ostrom's own term for what we call
policies (to be read in the IAD sources before it goes in the paper).

### Joe: the typed construction specifies, the cascade explains; they grow side by side (2026-12-28, dictated; his words)

On the two kinds of start: "one is … a mission or a ticket or an excursion
[that has] just been written down, so it's at the identify stage, so we've got
one loosely stated gap and we've got to make sense of it; the other is that
we're taking on a mission that's actually been worked through to a reasonable
extent … we don't have a full solution and we're meant to jump in and take
over … building a big elaborate plan and saying, okay, we're going to work on
this big, elaborate plan from the very top down is quite different from
saying, okay, well, we've just got an identified hole, we're going to have to
build a quite small plan and then build up a big construction on the way, but
ultimately to achieve the same work, so you've got to square those two
different types of scenarios with each other and make a plan that
accommodates both."

Then: "you could even imagine saying that the typed construction is like the
specification, and the design pattern cascade is built along the way
effectively as documentation … if we were to start from an identify, there's
not that much data there, it's just a paragraph or two … we can write [the
plan that reflects the paragraph into some design patterns], but that doesn't
necessarily mean that's the end of the writing about design patterns as we go.
Because in this case I'd imagine the cascade being built up piece by piece as
we walk through the mission alongside the typed construction and not
replacing it, because they're not doing the same thing: the design patterns
are giving an explanation, whereas … the breadcrumbs are giving a
specification rather than an explanation, which is a different thing."

What this puts in question (claude-67): the table row above that says the
typed statement of a hole is "read from the handed-over cascade", and my
earlier reading that a pattern's THEN corner is the hole. Under Joe's
statement the breadcrumbs and the cascade are two records that grow together
and neither is derived from the other. Not yet settled: what ties a piece of
the cascade to a step in the breadcrumbs. Asked of Joe 2026-12-28.

Also from 2026-12-28: fitting library patterns to a mission is Clojure work,
modelled on the per-turn retrieval and occurrence reading that already runs on
operator turns (survey: ~/storage/codex-64/D-FIT/REPORT.md); and the Lean E2
example now takes the return to the operator to be the empty unit, as the
table's layer-3 row has it (mathlib4 340fc61dbd).

### Where the specification stands (claude-67, 2026-12-28; Joe: "say what we intend to do and get that wrapped up")

Joe, 2026-12-28: "from the point of view of this lean specification I think
it's more important to say what we intend to do and get that wrapped up so that
we can then get on with building our aligned Clojure … if we need to change the
specification later, we can do that too; it's just mostly important that we're
building relative to some specification."

**Stated in Lean** (mathlib4 `darktower`; list with file:line in
`~/storage/codex-64/D-LEAN-FINAL/REPORT.md` section 4):
- the one-step lifecycle click: state, actions (type a hole, attempt a fill,
  return to the operator), observation, validity conditions, learned counts;
- the plan level and the action level as two nested trials: the plan keeps a
  start, a predicted finish and a partly built cascade; it hands the start
  down, the action level runs and passes up its last state estimate, and the
  plan reads that as evidence about where the action run ended;
- the habit handed to the action level supports only units the predicted
  cascade generates; a return to the operator is the empty unit;
- three ways an action run ends (test met, planned length reached, returned),
  each with an example inside a situated run (plan step E2);
- learning carried from one action run to the next.

**Intended, not stated in Lean.** The Clojure is built to these sentences; each
is open to correction by the worked example
(`futon0/holes/missions/M-mission-bookkeeping.md`):
1. A mission carries two records that grow together: breadcrumbs (holes,
   untyped, typed, filled) and a cascade (fitted patterns). Neither is derived
   from the other.
2. A fitted pattern is a library pattern plus the passages of the mission that
   play its IF, HOWEVER, BECAUSE and THEN, quoted word for word, with a verdict
   from a reader that did not propose it. It covers a region of the mission,
   not one hole.
3. Fitting is done by search over the library followed by that reader, as
   already runs on operator turns; it is Clojure, outside Lean.
4. The plan level's moves add fitted patterns to the cascade; typing a hole is
   a plan-level judgment recorded in the breadcrumbs; filling a hole is an
   action-level unit.
5. A mission may be taken up at any phase: the start is whatever its two
   records already hold, which may be one paragraph.
6. The task level (which mission, which hole) sits above the plan level; in
   Lean it exists for the older hand-over only.
   Joe, 2026-12-28: this is not part of the mission apparatus; "that's
   something that we deal with through the outer loop when we select a
   mission; we're not typically jumping between missions." Sentences 1 to 5
   are built by `futon0/holes/missions/M-mission-apparatus.md`.

**Not decided:** what ties a fitted pattern to particular breadcrumb steps;
how the plan level predicts where a set of units leads; evidence for joinings.
