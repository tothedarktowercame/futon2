# War Machine build plan

Status: the one plan, written by claude-67 on 2026-12-31 and kept current. Joe: "you've
got the plan now, we're going to stick with that" (2026-12-31). Sections 0 to 0b and 6
are settled in his words where marked; lines marked (mine) or provisional are not his.
Work IS dispatched from this page since his answers of 2026-12-31 (section 6) and his
word to get the build moving (section 4e). `~/code/CLAUDE.md` points here and every
packet cites the step it serves. Section 5's table predates section 6 and is being
brought into line; where they differ, section 6 and `~/storage/c67/QUEUE.md` govern.

Sources: Joe's words in `holes/excursions/E-wm-lifecycle-breadcrumbs.md` (the
vocabulary settled 2026-12-27, the six sentences of 2026-12-28) and his rulings of
2026-12-30. Where a line below is my interpretation and not his words, it is marked (mine).

**Words.** Every term this page uses is defined in section 2 by what it is, where it
is kept and who writes it. A word that could mean several things ("reading", "state",
"record" without saying of what) is not used on its own.

## 0. One specification (Joe, 2026-12-31)

"stop creating spurious plans that rebuild things that we can't use and start thinking
about this in a straightforward way we need one specification that's clear and that
works end to end and we need it today"; "one unified plan that uses the work we've
already done that we meticulously created following the active inference scheme in
triplicate, across three layers".

And, the same day: "the idea that we can just create new plans like one mission, one
hole is not consistent with the work we were doing it's not consistent with any
specification"; "follow the specifications that we created and then look, if the
specifications aren't complete, they need to be completed"; "coming up with more new
systems, now is not the time for that if there are questions about what the
specification needs to do, now is the time to ask that with reference to the
specification"; "when I asked you for a build plan it seems that you took that as an
initiative to start over we've been going for six months on this there's no time to
start over now".

And: "any gaps presumably should be addressable at least with reference to the
literature from active inference we've used ideas about an open plan model and how
layers work together with reference to the literature"; "try to organize the
specification if needed so that we can ask sensible questions about it"; "we have a
very detailed plan and we've also prototyped this system and gotten it working end to
end maybe five or six times already but all of those prototypes have left behind this
legacy of mysterious things that aren't quite right, and that's why we've been so
careful with the specification and that's why we have to follow a Lean-led
methodology".

Rule for this page from here: every step names the existing Lean declaration it
follows. A gap is stated as a gap in that declaration and completed there. A question
to Joe quotes the specification it is about. No new statement is written beside an
existing one.

So: the three layers already stated in Lean are the specification. Each is the same
active inference run: it is handed a starting belief and a preference, it scores its
policies by G, chooses, acts, observes, updates, and hands one estimate back up.
Layer 1 chooses a mission from the field. Layer 2 plans within the mission. Layer 3
acts on a hole. What is added is only what joins them end to end: the start of a
mission, splitting, and the rule that ends the search. Nothing is built beside the
three layers. The one-hole click written earlier today (sections 5a, items A2 to A5)
is kept only as far as the join uses it; section 5c says where it went wrong.

## 0a. The specification as it stands in the Lean, end to end (read 2026-12-31)

Source: a declaration-by-declaration reading by codex-43 at mathlib4 `46595732a4`
(`~/storage/codex-43/D-L23-1/REPORT.md`), which I read in full. This section says what
the Lean states, not what was intended. Each gap is marked against the declaration it
sits in.

| Step of a run | What the Lean states | Where | Gap, in that declaration |
|---|---|---|---|
| Layer 1 chooses a mission | Constructs cascades of selection patterns over the live field, scores each by G, chooses by mass with a draw for ties, within a work limit, and writes a record a checker reads | `Selection*.lean`, units 1 to 21 | Missions with no benefit named are excluded (`SelectionBenefitRequired.revise`) |
| The mission is handed to layer 2 | Nothing. Layer 2 takes a `Mission` with its table of holes, held facts and what each hole would add (`wantOf`) as given | `LifecyclePlanBoundary` | No declaration builds a `Mission` from a chosen mission. `LifecycleStart` (today) builds one with a single untyped hole |
| Layer 2 plans | A trial whose moves are: add a pattern square, add a joining of two squares, or hand over the cascade built so far. A square fits a hole when its three inputs are facts already held and its result is exactly what the hole would add | `AIF/CascadeBuild`, `LifecyclePatternInput`, `AIF/HoleSquareFit` | A layer 2 move does not change the mission's holes: it does not type, retype or split one. On a fresh mission no square fits, because no fact is held yet (`LifecycleStart.no_fit`) |
| Layer 2 hands down to layer 3 | Installs a starting belief and a habit over which hole to work | `LifecycleHoleFamilyRun`, `LifecycleHoleProductHand` | The worked witness reaches only the first slot, on made-up inputs |
| Layer 3 chooses and acts on a hole | A trial over: attempt one typed hole, or return (corrected 12-31, see 0b; no trial chooses to type). Sent to a worker, judged by a different seat, belief updated, fill written back | `LifecycleHoleChoice`, `LifecycleHoleDispatch`, `LifecycleTurn`, `LifecycleWriteBack` | The concrete trial is fixed to two example holes |
| A hole is typed more than once | Forbidden in the rule for new work: `second_typing_refused`. The older, looser history allows it without asking that the new statement be more definite | `LifecycleHoleWork`, `LifecycleHole` | Progressive typing of one hole is not stated |
| A hole is split | `splitHole` replaces the hole by given parts and keeps beliefs. It is not an action any trial can choose, it does not keep the parent, and it asks for no judgment | `LifecycleProperties` | Splitting as a judged, chosen step is not stated |
| Part of a fill passes | Nothing: a fill passes or does not | `LifecycleTurn` | Banking a partial is not stated |
| A failed fill sends work back to the plan | The opposite is proved: a fill outcome leaves the belief in the typing unchanged (`fill_outcome_typingBelief_unchanged`) | `LifecycleTurn` | The plan does not learn from a failed fill |
| Layer 3 reports up to layer 2 | A message of which facts are now held; the plan reads it as evidence | `LifecycleHoleAscent`, `LifecycleHoleProductMessage` | Only the first slot is witnessed |
| The search ends | Horizons bound the number of moves; token cost is counted | `AIF/CascadeBuildTermination` | No fuel for splitting or retyping; no rule for what happens when it runs out |
| A question goes to Joe | A request tied to a hole, with what was considered, and a ledger of answers | `LifecycleTurn`, `LifecycleAnswerRule` | Not derived from running out; no statement that the rest goes on meanwhile |
| The mission is delivered, and layer 1 sees it | Delivered when no in-scope hole's addition is missing; `WholeClickDelivered` (today) feeds that back to layer 1 | `LifecyclePlanBoundary`, `WholeClickDelivered` | — |

As built (claude-77, `~/storage/c77/layers23-as-built.md`, 2026-12-31): layers 2 and 3
exist in the closed set, about 3,900 lines, most parts tested against Lean values; the
function that runs the two together has no such test. Seven findings, of which three
bear on the specification and are being checked against the Lean: neither layer's
trial has a typing step; the hole-choice trial and today's one-hole click give the
same hole different scores; the plan trial takes 3 seconds for one hole and 96 for
two, and cannot decide a tie.

In one sentence: each of the three layers is stated as an active inference trial, and
layer 1 is stated end to end; layers 2 and 3 are stated on a table of holes that is
given, and nothing in the Lean makes that table grow from a benefit by typing and
splitting. That growth is what the design document
(`excursions/E-wm-lifecycle-breadcrumbs.md`) describes and marked on 2026-12-27/28 as
intended or under test. It is the part to complete, in the declarations named above.

## 0b. The three layers in the literature's terms, and each gap completed in place (survey D-L23-2, 2026-12-31)

Source: `~/storage/codex-43/D-L23-2/REPORT.md` (codex-43, read-only, mathlib4
`ec57726bfb`), which I read in full. I checked five of its Lean citations, three
design-document lines and one book passage against the sources; they hold. The book is
Parr, Pezzulo and Friston, *Active Inference* (2022), cited by printed page. No Lean
was built and no code run for this section.

**One rule, three times** (`AIF/Turn:437–490`). Each layer infers a hidden state from
observations, scores each policy by expected free energy G, and sums the posterior
mass of the policies by their next action. The action with the most mass is taken.

| | Layer 1, selection | Layer 2, planning | Layer 3, action |
|---|---|---|---|
| Hidden state | Whether a mission's benefit is available, used and reached (`R1ThreeAxes`, `SelectionMissionReading`) | The plan's start, its predicted finish, the partial cascade and whether a pattern really fits (`AIF/CascadeBuildSituatedState`) | Which unit is worked and its verdict and cost (`LifecycleHoleCellNovelty`) |
| Observations | Records of started missions (`SelectionBenefitObservations`) | Snapshots of the build, fit verdicts, review verdicts (`AIF/CascadeBuildSituatedOutcome`) | The judged verdict and cost, observed exactly |
| Policies | Selection cascades, each ending in a class of missions (`SelectionCascadeTrial`) | Sequences of: add a square, add a joining, hand over (`AIF/CascadeBuild:137–194`) | Attempt a typed hole, or return (`LifecycleHoleChoice`, `LifecycleHoleCandidates`) |
| Preference C | Its own, over ending classes, with a stop score | Starts that contain the facts wanted (`AIF/CascadeBuildPlanPreference`) | A pass at low cost |
| Passed down | The chosen mission and its benefit link | The predicted slot, used as a habit over units (`LifecycleHoleProductHand`) | (the worker and the judge) |
| Passed up | (the record, `SelectionRunRecord`) | An estimate of the start; saved delivery feeds the next selection (`LifecyclePlanAscent`, `WholeClickDelivered`) | The final estimate, as evidence about facts gained (`LifecycleHoleProductMessage`) |
| Learning | Benefit beliefs from records | Counts across runs | Counts for the enacted unit (`LifecycleHoleDispatchCarry`) |

The slow-above-fast arrangement is the book's deep temporal model (§7.6, pp. 147–151,
figs. 7.12–7.13): the upper state gives the lower run its starting prior, and the lower
run's posterior is evidence for the upper state.

**Correction to 0a.** The row "Layer 3 chooses and acts on a hole" said "type it if
untyped". In the joined trial that is wrong: the trial is "attempt a typed hole, or
return", and a fresh untyped hole leaves only return (`LifecycleHoleCandidates:19–30`,
`LifecycleStart:129–139`). Typing appears only in `LifecycleTurn.LifecycleAction` and
in today's direct click (`LifecycleFirstStep`, `LifecycleClick`), which score it through
the attempt channel. So no trial in the three layers chooses to type; that is gap G2.

**Two scores for one hole.** The joined hole trial gives attempt −0.164, return 0.473;
the direct click gives fill 1.647, stop 2.708. Both reproduce from the Lean. They differ
because the first learns counts over verdict-and-cost cells (book §7.5, eqs. 7.10–7.11,
with the novelty term) and the second uses a fixed 9/10 instrument. For a run that
learns, the learned trial is the one to use; the place where the two meet already
exists (`LifecycleCountSlice`, `LifecycleCountSliceClick:330–343`).
*Corrected 2026-12-31 (queue rulings 24(b), 28(f)):* the click uses the direct trial, and
learning is added inside that trial, cost first, so the click does not change trial once
it learns.

**Each gap, where it is completed.** "Question" refers to section 6.

| Gap | In the literature | Completed in | Question |
|---|---|---|---|
| G1 selection to a mission the plan reads | The upper state gives a prior for the lower run; a prior is not an observation that work is done (§6.4.2, §7.6) | Extend `LifecycleStart.fromRow/initial` and `LifecyclePlanBoundary.StartsFrom` to give the plan its start from the chosen mission's file and saved records; only established facts and filled results count as held; an empty list of facts must not read as delivered | S1 |
| G2 what a plan move changes | Adding structure is a comparison of the model with and without it (§7.6 box 7.3) | Add the existing `typeHole id proposal` (`LifecycleTurn:134–137`) to the moves of `AIF/CascadeBuild` and `SituatedBuildRunModel`, written through `LifecycleHole.TypingBreadcrumb.Valid`; the next snapshot agrees with the updated row. Fit evidence and adequacy of the statement stay separate | S2 |
| G3 typing more than once | A revised statement is a new hypothesis needing its own evidence, not one more observation of the old one (§7.2, §7.6) | Change `StrictStep`, `CanWork`, `BoundaryValid`, `OutcomeObligations` together to admit a typed, unfilled hole when the new statement is a judged refinement of the old; filled holes and repeated or weaker statements still refused | none on whether; S2 for the evidence. Needs a test of "more definite" |
| G4 a judged split that keeps the parent | A product of truth factors within one model, or an expanded model compared with its parent; model reduction alone cannot add coordinates (§7.3, app. B.2.6) | Extend `splitHole` (`LifecycleProperties:188–201`) to keep the parent, add judged parts and a refinement map; with no evidence the joint belief that all parts hold equals the parent's belief | S3 |
| G5 banking a partial pass | Several outcome kinds can report different aspects; a verified part plus a remainder needs a rule about content (§7.3, §7.5) | A partial verdict in `LifecycleTurn.ObservationValue`, written with G4's split and `WriteFill` for the passing part in one write; `holeUp` credits only that part | S4 |
| G6 what a failed fill tells the plan | A failure moves the belief in the statement only if it is more likely under a bad statement than a good one (§7.5, app. B eq. B.12) | Extend `OutcomeObligations` and the count-slice projection with either a joint likelihood or a separate judged diagnosis. Today `fill_outcome_typingBelief_unchanged` says no change | S5 |
| G7 search fuel | The book has horizon, restricted policy sets and stopping when no addition wins; none is a recursion budget (§6.4.3, app. C.6) | A decreasing counter and a record of candidates visited beside `CascadeBuildTermination.resultOf`; the choice is the best among those visited; an explicit bound-reached result | S6 |
| G8 a question to Joe | Asking is an action preferred for the uncertainty it removes; the answer is a later observation (§7.3–7.4) | Connect G7's bound-reached result to `OperatorReturnValid` and `LocalReturnEFEObligation`, and the pending check of `LifecycleAnswerRule.advance`. `OutsideKindOptional` already carries an optional later answer | S6 |
| G9 hand-down and report-up beyond the first slot | Prior down, posterior up (§7.6) | Instantiate `LifecycleHoleFamilyRun` with the real square owners, rows, start and counts; prove a second slot whose support is changed by the first slot's result | S5; follows G1 |
| G10 cost and ties in the plan | Factor variables, shorten the horizon, restrict policies; nothing in the book breaks an exact tie (§6.4.3, §7.4, app. C.6) | In `SituatedBuildRunModel`: drop zero-weight policies, apply `SituatedFixedScores.comparison`, reuse `SelectionLumped.regroup`. For a tie, the draw of `SelectionDecision` applied to the tied actions of `AIF/Turn.Selects` | S7 (decided provisionally: the draw) |

## 1. What one click does

1. **Layer 1 chooses a mission** from the live field of mission files, and explains
   the choice.
2. **Layer 2 plans within that mission**: it decides which hole to type next or which
   typed hole to hand down, and fits patterns that explain the plan.
3. **Layer 3 attempts one hole**: an author seat does the work, a different seat
   judges whether the hole was filled, and belief about the mission is updated.

All three layers run on one engine. Each writes a record, and a check reads the
record against the Lean.

## 2. What each thing is, and where it lives

| Thing | What it is | Where it lives | Who writes it |
|---|---|---|---|
| Mission text | The authority, read at the time of work | Mission files in the repos | Joe and agents, as ordinary work |
| Benefit | What doing the mission is for. A mission naming none is open and its first step is to name one; a mission whose benefit is already realised has nothing left to do | Benefit links in the store graph; the Hazel benefit form | Outside the machine |
| Hole | An unrealised benefit, or a part of one, as it gets typed during the work: untyped, typed or filled. Joe 2026-12-30: an identified hole means "that benefit has not been realized". No list of holes is prepared or read in advance | Hazel, written as the work proceeds | Layer 2, judged by a seat that did not propose it |
| Breadcrumb | The machine's own saved state of a mission: which holes it has found, how far each is typed, and its belief that each will be filled. One is written each time the machine takes a step on the mission. It is an output of the machine's action and the state it resumes from at the next click. It is never a prerequisite: where none exists, the first step writes the first one | Hazel, not the mission file (mine) | The machine (layer 2 for typing, layer 3 for a fill), with the verdict of a seat that did not do the work |
| Cascade | Fitted patterns that explain the plan. It grows beside the breadcrumbs; neither is derived from the other | The run record | Layer 2 |
| Giraffe ranking | What Joe thinks is important. Information the choice reads, not an order it follows | Giraffe's published run | Giraffe |

Not used: the stored hole files under `~/storage/ppq-queues/prose-to-hole` and their
file hashes (Joe 2026-12-31: "all of that needs to be thrown out because it isn't part
of the specification"), wants, checkboxes as a source of work, completion criteria stated in
advance, tables written into mission files, the word "residual".

**Terms, each with its role in the model** (survey D-L23-2; "role" means what the term
does in this model, and a judgment or a record need not have a counterpart in the book).

| Term | What it is | Role | Lean |
|---|---|---|---|
| Hole | One unresolved item, with an id, place, resolver and status | Whether its claim is true is a hidden variable; the row is recorded context | `LifecycleHoleTypes:32–57` |
| Typing | Proposing and judging what would count as filling the hole | Inference about adequacy; on acceptance the specification changes | `LifecycleHole:37–68` |
| Square | One pattern fitted with its IF, HOWEVER, BECAUSE and THEN | A proposed guarded step from facts held to new facts | `AIF/Construction:140–199` |
| Joining | A map from one square's result to a named corner of another | A relation between two such steps | `AIF/CascadeOfSquares:155–169` |
| Cascade | Fitted squares and their joinings | Limits which sequences of units a policy may contain | `AIF/CascadeBuild:490–528` |
| Hand-over | The plan move that ends adding squares and joinings | A stopping decision for construction | `AIF/CascadeBuild:183–194` |
| Breadcrumb | One step of the developing specification: the proposal, the evidence, the change of belief | A record of inference, and input to the next prior | `LifecycleHole:53–103` |
| Fuel | The bound on recursive search before deciding | Limits computation; not a cost observation, precision or preference | not yet in the Lean (G7) |
| Benefit | A possible gain linked to a mission | A hidden-state hypothesis and a possible later observation | `R1ThreeAxes:12–27` |
| Slot | One step of the upper layer at which a lower trial runs | The fast trial inside a slow step | `LifecycleHoleFamilyRun:39–53` |
| Unit | The squares enacted together, or the empty action | What layer 3 chooses among | `AIF/Construction:428–442` |
| Fit | A checked interpretation of a pattern in context | Its verdict is evidence about a hidden hypothesis | `LifecyclePatternInput:9–31` |
| Claim, fill | A statement to test; the attempt to build and check it | Hypothesis, intervention; the verdict is the observation | `LifecycleHole:70–87` |
| Return | An empty dispatch back to the plan, or a specific request to the operator | The second is a policy action with a possible later answer | `LifecycleHoleDispatch:35–41`, `LifecycleAnswerRule:130–140` |
| E, C, F, G, precision | Habit: prior weight on policies. Preference: prior over outcomes. Free energy on evidence received. Expected free energy of future outcomes. Inverse temperature on G | Book §4.4.1, app. B.2.2–B.2.4 | `AIF/Turn:189–195, 451–485` |
| Delivery | No in-scope addition is missing | A report; distinct from observing the benefit | `LifecyclePlanBoundary:23–42` |

"Want" was the old name for the set of facts a filled row would add. Joe retired it.

## 3. Rules

- **The Lean specifies** the active inference and its adaptations to this system. The
  code is built from it. If the Lean is unclear, the Lean is fixed first.
- **This page specifies the build**: what each layer reads, where each thing lives,
  and the order of work. The Lean does not decide those and must not contradict them.
- **The specification is of the whole click, not of parts.** One Lean statement says
  what a click is: a function from the live inputs (mission files, benefit links,
  Giraffe's ranking) to a record that contains the step taken. It is total: it has a
  value for every live input. Every other Lean statement must be used by it; a
  statement that takes its inputs as "supplied" with nothing in the Lean producing
  them is unfinished specification, and is listed as such. The code has one entry
  function that corresponds to it. (Added 2026-12-31 after Joe asked why a specified
  system could fail to run: the Lean had specified each layer given its inputs, and
  never the run.)
- **The specified system must run.** Joe, 2026-12-31: "there's no point creating a
  specification for a system [that] simply refuses to work"; "I'm not going to require
  that we run the system in lean if we run it in lean and that's convenient great and
  if we run it in Clojure". Each phase is shown working on an example, in Lean or in
  Clojure, whichever is convenient, before the next phase is specified. The example of
  several clicks on one mission is the illustration in the paper.
- **A valid start is not refused.** A mission may be taken up at any phase; its start
  is whatever its records hold, which may be one paragraph. A mission with no typed
  hole yet is a mission whose next step is to type one.
- **Refusals are for things that are wrong**, for example a record that fails its
  check. Every refusal is listed here with the
  number of live missions it stops today.
- **Live field only.** Nobody writes a table, declaration or hole list into a file to
  make a run pass.
- **The operator is not a step.** A hole goes to Joe only when no procedure resolves it.
- **Old code is moved out of the way**, not preserved and not catalogued.

## 4. Where the build stands (2026-12-31, futon2 `80b7906cb`, mathlib4 `c69b562472`)

| Stage of a click | Lean | Clojure | On the live field, read-only |
|---|---|---|---|
| Layer 1 chooses a mission | Stated, verified | Built | Chooses among 209 open missions with a named benefit |
| The 11 open missions with no benefit named enter the choice | Not yet (layer 1 still excludes them) | Not yet | Shown separately, each starting at "name the benefit" |
| The chosen mission gets its starting state | Stated, verified (`LifecycleStart`) | Built | 209 of 209 |
| First step: type the hole, or stop | Stated, verified (`LifecycleFirstStep`) | Built | 209 of 209 choose typing; one distinct result, because this step does not read the mission's text |
| A whole click on a mission: choose, act on the verdict, save, resume; fill | Stated, verified (`LifecycleClick`) | Built | Six live missions, verdicts supplied by the script and not judged: each types then fills |
| Splitting, typing more than once, fuel (section 5c) | Not stated | Not built | Not yet |
| The whole click as one function, from the field to the saved state | Stated, verified (`WholeClick`) | Built | Three clicks in memory, verdicts supplied by the script: the chosen mission is typed, then filled; none of the five named errors occurs on any of the 209 |
| A mission with every hole filled is not chosen again | Stated, verified (`WholeClickDelivered`): proved in general; on the example the third click takes up the next mission | Not built | Not yet |
| The click connected to all of this | — | Not built | A live click refuses at layer 1 |

Known gap to settle before the click is connected: after a typing proposal is rejected
the state is as at the start, so the machine would make the same attempt again without
limit. Section 5c's rule 3 (running out is an action) and fuel are what bound it.

The old hole-level code (13 source files, 2,145 lines) is cut off from the new entry
and from layer 1 by a test, and is replaced when the Lean for the fill lands.

## 4a. Open and closed (Joe, 2026-12-31)

Joe: "there are basically two categories open and closed and everything else is
confusing." A mission is **open** or **closed**. Nothing else is a category.

- **Closed**: done, until it is reopened. Closed missions are not counted among the
  missions available.
- **Open**: available to be chosen. Every open mission is processed.
- **An open mission with no benefit named is still open.** Joe: "the first thing to do
  when you admit them is to read them and figure out what the benefits are supposed to
  be." It scores below a mission whose benefit is named (his ruling of 2026-12-30), and
  its first step is to name the benefit.
- **A mission is never dropped for how its file is written**: not for a status word
  the reader does not know, and not for lacking a checkbox or a completion list.
- The reader reports two numbers, open and closed, and they add up to the number of
  mission files.

**Counted on the live field, 2026-12-31, after the reader was changed** (futon2
`1cc045a65`; record `~/storage/c77/p15-result.md`):

| | Missions |
|---|---:|
| Mission files in the field | 375 |
| OPEN | 220 |
| CLOSED | 155 |
| Open and layer 1 can choose it today | 209 |
| Open, no benefit named (first step is to name one; not yet built) | 11 |

The 11: M-arxana-demos, M-axolotl, M-benefit-probing, M-futon-clean, M-joe-reflection,
M-latex-wysiwyg, M-lean-parallel-ports, M-mission-apparatus, M-mission-bookkeeping,
M-pattern-donkey, M-teletype-switchover.

Not missions, and not counted: 17 companion documents (a dot in the file name), 38
copies and drafts in deeper folders, 2 stored names with no file. One file,
`M-lean-parallel-ports` in Rob's `mfuton-share`, is labelled DRAFT; it is counted as
open and we do not edit it.

Before the change 171 could be chosen. The 38 that entered had been kept out as parked
(12), no checkbox or criteria heading (11), waiting on Joe (9), "no wants" (3) and an
unrecognised status word (3).

Joe, 2026-12-31: "there is one reason for refusal It's closed full stop everything else
is available until such time as it's closed." A third value, **unsorted**, is allowed
only as a short list waiting to be read by Joe or by us; it is not a reason the
machine gives.

**The label.** The first word of a mission's `Status:` line is OPEN or CLOSED; anything
after it is free text. On 2026-12-31, of 430 `M-` files on disk, 347 already begin
that way and 83 begin with another word (COMPLETE, SUPERSEDED, a phase name, DRAFT, or
no status line).

**When a mission is closed** (Joe 2026-12-31: criteria "easy enough that we can sort
them"): the file says it is complete, done, delivered, superseded, folded into
something else, abandoned, archived or will not be done. Everything else is open,
including draft, parked, waiting on Joe and any phase name. A mistake is corrected by
changing the one word.

**Keeping it sorted.** A check fails when a mission file's status line does not begin
with OPEN or CLOSED. The field reader reads only that word.

In hand 2026-12-31: 64 files being relabelled (packet S-LABEL-1); 19 files in
`mfuton-share` are Rob's and are not edited.

Also with Joe's word: the same label in the mission files and in their
reflection in substrate 2, so the two categories are read and not inferred.

## 4b. What the whole click takes from outside (the boundary of the specification)

The Lean function `WholeClick.click` (2026-12-31) is the whole click. On a three-mission
example it chooses a mission, types its hole on click 1, resumes and fills it on click 2.
On click 3 it chose the same mission again and did nothing; item A6 closes that.

Everything below is given to the function; the Lean does not produce it. The build must
produce each one from the place named. "Provisional constant" means one value in one
place, marked provisional.

| Given to the click | Comes from |
|---|---|
| Giraffe run: its id, the mission ids it published, path and hash of each mission file | Files |
| Per mission: id, open or closed, needs, already delivered, path and hash | Files |
| Per mission: the benefit or benefits it names | The store (graph) |
| Per mission: Giraffe's rank, readiness, cone and unblocks | Files; absent values have Lean defaults |
| Per mission: four flags (placed work, unmet need, named later item, non-work placement) | Nothing reads these today; all false |
| Per mission: reach | Provisional constant, 1 |
| Which benefits are available; the records of work started on a benefit | The store |
| Stored belief about a benefit | The store; the Lean's uniform prior where nothing is stored |
| How reliable a "started" record is | Provisional constant, 3/4 |
| Focus and relation to it; preference over endings; temperature | Provisional constants |
| The draw for ties | Made at the click (A10); nothing makes it yet |
| Work limit | Provisional constant |
| The text of the chosen mission: path, hash as read, reader's receipt | Files; the receipt has no content in the Lean |
| Saved state per mission (the mission's holes and its breadcrumbs in order) | The store on disk (A8); no Hazel form yet |
| A new hole: id, prior 1/2, routed to an agent | Provisional constants |
| Instrument reliability 9/10, costs, preference 4/15 and 1/15, threshold 4/5, adequacy prior 1/2 | Provisional constants |
| The verdict: proposed typing with adequate or not, or fill with pass or mismatch, and its evidence (judge is not the author) | The world, after the action (A9) |

**No special cases (Joe, 2026-12-31, on hearing of five named errors and two missions
with no file):** "two missions with no file sounds like an extreme special case and
I've said basically I don't want to have any more special cases so either those two
missions are fictions which don't really exist or they should have files"; "having five
named errors isn't a great plan".

Built to (mine): a mission is a mission file. The two names with no file
(`M-ukrns-wp`, `M-wm-eat-your-own-tail`) are old entries in the store, not missions;
the field is read from the files and they do not appear in it. The five named errors
of `WholeClick` go (item A13): four describe states that cannot arise once the field
is the files (chosen mission not in the field, empty benefit set, no recorded path and
hash, saved state of another mission) and are removed from the function, not reported;
the fifth (the file changed between choosing and reading) is answered by reading the
field again, not by an error.

## 4c. How the paper gets written (Joe, 2026-12-31)

"you should be able to run it in super slow motion and explain to me exactly what each
step is doing, and I should be able to say back to you, I understand this is what's
going on now and then my exact words could go right into the paper, maybe edited down";
"overnight we really try to get it working and then we spend a couple weeks working on
it step by step so that I can understand it and see it and verify exactly what's going
on inside the machine and the redundancy that it uses across layers should help with
that so that we know which component we're in within which layer".

So: stage A is tonight's target. From 2027-01-01 the work is the slow-motion reading
(A14, F2), and stages B to E are taken in the order the reading needs them.

## 4e. Who coordinates what (Joe, 2026-12-31, about 12:40 UTC)

Joe: "We need to get the Aligned [Clojure] build going so that we have a war machine
ready to run ... I do like the idea of having maybe multiple coordinators ... maybe by
the end of the day we'd have the aligned build sorted out."

| Seat | Part | Codex seats | Record |
|---|---|---|---|
| claude-67 | The Lean's content, rulings, this page, answers to Joe | none | `~/storage/c67/QUEUE.md` |
| claude-77 | Dispatch of the Lean units; layer 1's Clojure | codex-33, codex-43 | `~/storage/c77/RESULTS.md` |
| claude-78 | Clojure for layers 2 and 3 on a mission: pattern catalogue, the first move, its score, then each verified unit of the queue | codex-96 | `~/storage/c78/RESULTS.md` |
| claude-79 | The frame around a click: saved states on disk, the seats interface, the slow-motion record, the entry on main, preparing the move of old code | codex-81 | `~/storage/c79/RESULTS.md` |
| claude-71 | Axolotl on the closed set (4d) | codex-80, codex-25, codex-78 | `~/storage/c71/AXL-closed-set.md` |

Rules common to the build coordinators: `~/storage/c67/packets/BRIEF-build-common.md`.
Clojure is built only from Lean recorded as verified. No live click, no reload and no
change to Joe's launcher; the first live click is Joe's word. This relaxes Joe's
2026-12-29 limit of about six cores for the build in total: each coordinator keeps one
packet in flight at about six cores (the machine has 32).

## 4d. Axolotl checks the closed set (Joe, 2026-12-31)

Joe: restart Axolotl, "integrated into our work plan ... so that we could verify the AIF
stuff", with "feedback that it was actually useful for our Work". Coordinator:
claude-71 (folder `~/storage/c71`, findings file `~/storage/c71/AXL-closed-set.md`),
Codex seats other than the three the build uses, two at a time.
- **Target:** the closed set only (`generic/src` and `src/futon2/aif/wm`). At the last
  census (futon2 `c9d7c7ff4`, 607 commits ago) 153 of 945 closed-set functions were
  checked (engine 88 of 384, layers 65 of 561); a fresh scan at main is running. Its
  old "WM" roster of 88 was old code and is dropped.
- **"Checked" is conditional:** a checked function may rest on a proof premise its
  precondition does not state (16 of 85 in the engine at the last review). The census
  will show the premises; both counts are reported.
- **Two kinds of feedback:** the checked share of the closed set; and faults, found by
  running the real code on inputs that meet its preconditions (file, line, input,
  exception). A refusal by the checker is not a fault. Findings go to claude-77.
- **Contract target:** the layer 1 record checker equals the Lean's rational check
  (`AIF/RationalCheck*.lean`), an estimated three to five feature packets away.
- It also reports every `require` from the closed set that reaches outside it.

## 4g. House style for the closed set: `axolotl-exact-v1` (Joe, 2027-01-01, about 16:35 UTC)

Joe: "I've talked with claude-71 about a 'house style' that we should use to make it possible
to check things with Axolotl. We don't have the checks all ready yet, but maybe it's possible to
fix the house style right now before we start the build." The style is the subset of Clojure
that Axolotl verifies (claude-71, `~/storage/c71/AXL-subset-draft.md`, with its amendments).
It applies to every function in `futon2/generic/src` and `futon2/src/futon2/aif/wm` that a
Lean statement is checked against. Reading and writing files, calling a seat and the clock
stay at the edge (the shell and the frame) and hand plain values in.

A packet for the closed set says "house style axolotl-exact-v1" and its reviewer checks these:

1. **Numbers are exact.** Long, BigInt, BigInteger and Ratio only. No double, float or decimal
   literal, no `Math/` call, no `##Inf` or `##NaN`, no `double`, `float` or `/` that is meant to
   give a decimal. A logarithm or exponential is an enclosure from the engine
   (`transcendental`, `logcert`), never `Math/log`. A number becomes a decimal only in text
   made for display, after every check.
2. **Closed-set code never overflows Long (Joe, 17:37 UTC 2027-01-01: "narrow").** Each
   fixed-Long step is either proved in range or uses a promoting operator (`+'`, `*'`, `-'`,
   `inc'`) or ratios. Where neither holds, the function states a narrower input domain with a
   check on entry, and its callers carry the obligation. claude-71's projection on today's
   pins: no checked row lost, 38 narrowed (17 in C9 generic, 18 in the engine, 3 in the
   layers). This point becomes checkable as Axolotl's overflow packets land; the style script
   does not check it.
3. **Data is plain.** nil, booleans, strings, keywords, exact numbers; persistent vectors and
   lists; ordinary maps and sets whose keys and elements are scalars. Not as arguments or
   results of a checked function: sorted maps and sets, records and types, Java collections
   and arrays, queues, `vector-of` vectors, symbols as data, functions as data, atoms and
   other mutable things, lazy sequences (realise with `vec` or `mapv` before returning).
   A map keyed by a vector (for instance by a policy) and a set of vectors are outside: key
   by an index or a keyword and keep the vector as a value. A set of keywords (a fact set) and
   a map whose values are vectors are inside. Axolotl checks the arguments at entry; that a
   result is plain is for the reviewer.
4. **Nothing depends on what the JVM happens to do.** No reliance on the iteration order of a
   map or set (sort explicitly when order matters, by a stated key), on when a lazy value
   fails, on the printed form of a value, or on the class of a computed integer (`int?`,
   `class`, `instance?`, `type` on a result of arithmetic). Axolotl checks only the integer
   class today; map order, lazy timing and printing are for the reviewer.
5. **No primitive type hints** (`^long`, `^int`, `^double`, `^float`, primitive arrays).
   `^BigInteger` and `^String` receivers are allowed and are stated in the domain.
6. **The domain is written down, and a refusal is a value.** `:pre`, in source order, states
   only what the caller must guarantee: inputs for which the Lean gives no answer at all.
   Where the Lean states a refusal, the function returns it as a value (`:status`, `:reason`)
   and does not use `:pre` for it, since a failed `:pre` throws. No `throw` or `ex-info` in a
   checked function.
7. **Only forms that the checker, the interpreter and the proof back end all support.** The
   list below is from Axolotl's census of the closed set at futon2 `ba2833616` and Axolotl
   `6ab5bb2` (claude-71 and codex-63; `~/storage/codex-63/AXL-STYLE-LIST-2/REPORT.md`, whose
   sections (a) and (b) cite the sites behind each line; accepted by claude-67 at 22:38 UTC
   2027-01-01, replacing the list of 16:40). It gets shorter as Axolotl admits more, and
   claude-71 keeps it. Check the definition and the functions it calls. A refusal that comes
   from a caller, or a stated fact that is not carried through, goes to claude-71. Avoid:
   - a top-level `def` or `defonce` with effects, objects, delays, a var of another namespace
     as its value, or an unsupported initialiser: use literal data or a call of closed-set
     functions on literals, and pass settings in as arguments;
   - mutation, dynamic binding, reading or writing, and regular expressions in the checked
     calculation: parsing and effects belong at the edge;
   - calling through a rebound or supplied local, a map or a set: use `get` for a lookup and
     `contains?` for membership, and pass a named helper for a fixed operation;
   - callbacks built with `partial`, `comp`, `juxt`, `complement` or a bare lookup keyword:
     use a named `defn`, or a `fn` that captures at most two values. One allowance: a unary
     core type predicate such as `vector?` or `keyword?` may be given to `every?` on a
     supported receiver. Nothing wider;
   - `reduce-kv`, a `reduce` with no seed, and a vector or map as the accumulator of a
     `reduce`: give a seed that is right for the empty case (number and boolean accumulators
     are proved); build collections with `mapv`, `into` or a bounded `loop`;
   - `mapv` over several collections: use one collection, or an index range over the inputs
     that stops where the original did;
   - `loop` without `^{:decreases expr}`, and `recur` outside tail position. Keep the
     annotation even where a row is refused at such a loop today: that is a fault in the
     checker (LOOPMETA-1, claude-71), not in the code;
   - `case` without a default: return the stated refusal for a tag that is not handled;
   - a definition named like a core function (`next`, `compare`, `apply`, ...), and more than
     one body expression in a `fn` or `let`;
   - `update` and `update-in`: use `get` and `assoc` with one key and value per `assoc`; with
     a computed path, handle the absent key explicitly instead of `get-in` with a default;
   - `subvec`, `drop` and `map-indexed` for scans of a vector: keep the vector and walk its
     index range; explicit membership tests in place of `clojure.set/subset?`;
   - a comparator given to `sort` or `sort-by`: use a named key that yields a number or string
     where that gives the same order; where a comparison's arity is refused, bind the operands
     once and compare in pairs;
   - `format` beyond plain conversions, and variadic calls: formatting belongs at the edge,
     and the checked part uses fixed arities;
   - reaching into another namespace's private var: pass its value, or call a public function
     of the namespace that owns it;
   - vector destructuring of a value not known to be a vector or nil; `:syms`; namespaced
     destructuring keys: give the input its real shape or look the parts up explicitly.
   A caution, not a measured refusal for each: ask claude-71 before using `letfn`, `for`,
   `doseq`, `try`/`catch`, `some->`, `some->>`, `condp`, `if-let`, `when-let`, `cond->`. Fine:
   `let`, `if`, `cond`, `when`, `->`, `->>`, `get`, `assoc`, `contains?`, `count`, `mapv` and
   `reduce` with a named function and a seed, `sort` and `sort-by` with a named key, `str`,
   `str/join` on supported inputs.

What the style does not do: it does not say the code is right. That is the Lean statement and
the certificate. It says the code is written in the part of Clojure where Axolotl's verdict
means something.

**Point 7 is read from Axolotl's own verdicts (22:47 UTC 2027-01-01, `73a530caf`).**
`bb scripts/wm_house_style.clj --axolotl` joins each definition in the closed set, by namespace
and name, to the verdict claude-71 publishes under `~/storage/axolotl-census/futon2-<sha>/`
for the nearest pinned ancestor of HEAD. It prints the pin and how far HEAD is ahead, marks
every verdict in a file changed since the pin as stale, and lists edge files and edge functions
as edge. At the pin `ba2833616`, with main 44 commits ahead: 257 definitions checked, 2,072
refused, 117 reached only as dependencies, 82 not classified at the pin, 467 stale, 102 edge.
So about one definition in ten is in the part of Clojure where Axolotl's verdict means
something; the rest is the distance the build has to cover under point 7, file by file. The
script loads no source and starts no JVM. A packet's report gives the refused count for the
files it touched, before and after.

**Where the closed set is outside the style today.** The count comes from one command, run in
`futon2`, which reads the source as forms and loads nothing: `bb scripts/wm_house_style.clj`
(`--edn` for data, `--self-test` for its own tests). It checks points 1, 3, 4 and 5 and whether a
public `defn` has a `:pre`; it does not check point 2 or the forms list of point 7. On main at
16:48 UTC 2027-01-01 it lists 742 lines as outside the style, and 1,356 more for a reviewer to
look at (313 uses of `int?`, `class`, `pr-str` and the like; 1,043 public functions with no
`:pre`). The 742 are in three groups:

- **559 in the 57 files of `aif/wm/authored/`.** These are saved request maps keyed by vectors.
  A search found no reader of them inside the closed set; the readers are old code outside it.
  They are not style work. They go with the old code when it is moved (claude-79), and the count
  drops by 559 then.
- **12 in the engine** (`belief.clj` 8, `logcert.clj` 2, `transcendental.clj` 2): the tables that
  hold reused results (`volatile!`, `IdentityHashMap`, a boolean array, a transient). Whether a
  table held inside one call is admitted is a question for claude-71; until answered they count.
- **171 in 43 files of the layers and the frame.** By kind: 46 arrays, 33 maps keyed by a
  vector, 30 mutable things, 27 sets of vectors, 16 primitive hints, 12 conversions to a
  decimal, 8 Java collections, 6 sorted collections, 2 `Math/` calls, 2 decimal literals, 1
  non-finite number. Some are at the edge (reading files, calling a seat), where the style
  does not bind; the script cannot tell the edge from a checked function. A coordinator who
  wants a file treated as edge names it and the reason, and it is added to the script's
  `allowances`, which today holds one entry (`shell/convert.clj`, point 1, and no line of that
  file needs it at present).

Since then four layer 1 files that only read from disk or the store (`mission_files`,
`entry_field`, `mission_inputs`, `pattern_catalogue`; named by claude-77) are in `allowances`,
which removes 11 lines: the script now lists 731, of which 160 are in the layers and the frame.
In the frame, claude-79 named edge functions in seven files that also hold checked functions
(list: `~/storage/c79/EDGE-FILES.md`); the script allows those by function name, not by file
(`edge-functions`), which removes 29 more lines: it lists 702 at 16:56 UTC on 2027-01-01, of which
131 are in the layers and the frame. By claude-79's move list, 70 of those 131 are in 17 files
that go with the old code.

New code may not add to these. Each existing one is rewritten in the style by the packet that
next touches its function, or by its own small packet; a double-valued certificate does not
check the run against the Lean and is rewritten on exact values or removed (ruling of 14:53).
A packet's report gives the script's count for each file it touched, before and after. Until
Axolotl's own classifier lands, this script is the mechanical check.

## 4f. To do, from the paper walk-through (Joe, 2026-12-31, about 14:56 UTC)

Joe went through the paper outline part by part (`p4ng/plop-2026-budget.md`, "Revised
outline, 2026-12-31"). Where a part touched something not built, or part built, he said:
"these are not limits these are your shortcomings now in terms of delivering on the design
... these are not limits these are a list of things to do". This is that list. Each line
is work, with where it stands; none is to be written up as a limitation.

| # | To do | Stands at | Whose |
|---|---|---|---|
| T1 | The preferences make the machine finish: high cost worse than low and a failed attempt worse than not trying; each wanted fact held counts; completing the goal outweighs what one reading can tell | Ruled 15:00 UTC (queue item 29): the plan's weight is 3 to the number of wanted facts held; in the hole trial a failed attempt weighs half of not trying and high cost halves a weight, so after one failed fill stopping wins. Numbers provisional, with their ranges. Units queued; layer 1's preference gets the same treatment (item 26) | claude-67, then claude-77's queue |
| T2 | Layer 1: feasibility as a belief; a skim as an action that finds out; Giraffe's priority inside G, not only sorting | D-L1-8 back; ruled 15:00 UTC (queue item 26): three answers (none, part, all); priority through the existing broad class; the skim competes on every click; no new exclusion, the belief and a corrected preference keep a hopeless mission from being chosen again. Units after entries 13 and 14 | claude-67, claude-77 |
| T3 | Ties at layer 1 are removed by more detail on the cascade, not by a draw (queue entry 7, held) | Follows T2: the skim is the added detail | claude-67 |
| T4 | The click chooses by the plan (queue entry 13) | First unit running; five rulings given | claude-77 |
| T5 | Splits: second reading per part (5a3), structure among parts (5b), split as a plan action (5c), the search and its fuel (5d) | 5a, 5e written; 5a3 next | claude-77, split line |
| T6 | After a failed fill: diagnosis, rebuttal, no identical retry (queue entry 6) | Ruled; four units queued | claude-77 |
| T7 | No eligible pattern: the click writes one (6c). Naming a benefit as its own act (entry 14) | 6c back for review; 14 queued | claude-77 |
| T8 | Learning: every parameter that can be learned is learned; structure learning reachable from a click | D-LEARN-1 back; ruled 15:00 UTC (queue item 28): cost is learned first, then what is preferred (C), which Joe wants learned (corrected 15:09 UTC: I had ruled C not learned against his words of 12-13 and 12-27); the rules (eligibility, ties, thresholds) are not learned; starting strength 10, provisional; judge and pattern reliability later | claude-67, claude-77 |
| T9 | The return to the operator carries "not feasible" as a stated reason beside "unclear" | In D-L1-8's scope | claude-67 |
| T10 | Backlog tickets are admitted to the field beside missions | Not started; where tickets are kept not yet looked at | claude-67 to scope |
| T11 | Slow motion (A14) and the morning briefing (A15) | A14 not started; A15 added today | claude-79 |
| T12 | An evaluation protocol for the system as a whole: what is measured, over how many clicks, against what | Not started; proposal from Joe's recorded words after the rough cut of paper part 10 | claude-67 |
| T13 | The entry on main (A11) and the first live click | A11 waits for the first move, the seats and 6c; a live click needs Joe's word | claude-79; Joe |
| T14 | The variables diagram brought up to date for print (three uses of one rule, layer 1 by cascades, benefits, typing) | Seven changes listed in `p4ng/walkthrough/S2-the-variables-on-the-diagram.md` | claude-67 to dispatch |
| T15 | Illustration for the paper: a selection that is not the top-ranked mission, with its reason; the selection under different preferences | Needs T2 and a running layer 1; the second half needs Joe's word before any run | claude-67 |
| T16 | Each click run inside a harness as an experiment (DiagramProver); a study of the patterns as they show up in interactive sessions | Joe: once the system is working | later |

## 5. Everything still to do, in order

This is the whole list. Anything agreed but not yet in the Lean or the build is on it;
if it is not here it is not planned. Nothing on it waits for a confirmation: where a
choice has not been made, the choice I will build to is written in the last column and
marked provisional, and Joe changes it by saying so. Each item is done when it is
shown working on an example (rule in section 3).

**Stage A. One click works end to end on the live field (one hole per mission).**

| # | Item | Where agreed | State | Built to |
|---|---|---|---|---|
| A1 | Open/closed field reader | 4a | Done | |
| A2 | Starting state of a mission | 5a | Lean and Clojure done | |
| A3 | First step: type the hole | 5a | Lean and Clojure done | |
| A4 | Click on a mission: choose, apply verdict, save, resume, fill | 5a | Done (Lean verified; Clojure merged `e9e8b374f`) | |
| A5 | Whole click as one function from the field, with a store of saved states | 3 | Done (Lean verified `c69b562472`; Clojure merged `c38c676af`) | Its inputs are listed in section 4b |
| A6 | A mission whose holes are all filled is no longer chosen by layer 1 | 5b | Lean done and verified (`WholeClickDelivered`, `60dac860f6`); Clojure merged (packet 20, `305181061`; reviewed by claude-77: 38 tests on the merged tree, live numbers from the seat's record). Question L1 in section 6 comes from its live run | Layer 1 reads `delivered` of the saved state; it then counts exactly as a mission delivered before, including for missions that need its benefit |
| A7 | The 11 open missions with no benefit named can be chosen; first step names the benefit | 4a | Layer 1 Lean done and verified (`WholeClickUnnamed`, `ec57726bfb`): named and unnamed missions score the same at the prior, so the order comes from the habit: while any mission with a named benefit scores below stopping, no unnamed mission is chosen. Open: a benefit named in the first step does not yet reach layer 1 at the next click | They score below every mission with a named benefit |
| A8 | Where saved states are kept on disk | 2 | Not started | One file per mission under `~/storage/wm/saved/`, provisional; Hazel form when A-stage runs |
| A9 | Seats that propose and judge on a live click | 2 | Not started | Two Codex seats that did not work on the old plan, judge never the proposer; provisional |
| A10 | The random draw for ties, made at the moment of the click | layer 1 Lean | Reader merged (packet 22, `46700b867`): one draw made before the field is read, kept in the record even when unused. Not yet called by any click; a failed field read loses the draw (it is in memory until the record is written) | The click built from the one statement calls this reader; the draw is written before the read |
| A11 | Connect the click to the whole-click function | Joe 12-31 ("procedural") | Not started | After A5, A6, B1 |
| A13 | The whole click has no named errors: four impossible states are removed from the function, and a file changed mid-click means the field is read again | Joe 12-31 ("no more special cases") | Lean done and verified (`WholeClickTotal`, `46595732a4`): three of the five are proved impossible outright; the other two cannot occur when the text and the field are one reading of the files and each saved state is stored under its own mission. The click then returns one of two records: no mission, or work. Clojure not started | Names in the store with no file are not missions |
| A14 | Slow motion: a click can be run one step at a time, and at each step the machine says which layer and which part of the active inference it is in (belief, observation, preference, policies, G, choice, update), with the values | Joe 12-31, below | Not started | Each step is a record the build already writes; the slow-motion view prints them in order and waits |
| A15 | Morning briefing: after clicks have run unattended, the operator gets something back from the machine and decides whether it is worth using. It is what he evaluates (paper part 10.4) | Joe 12-31: "we had this notion of the morning briefing whereby I would get something back from the machine and I could decide if it was worth using or not so that's something that we need to make sure is built into it so that I have something to evaluate" | Not started; not in the Lean | Read first: `holes/missions/M-run-produces-its-own-brief.md`. Built from the click records the build already writes (what was chosen and why, what was typed, filled, returned, where the work is); it adds no step the operator must take for the machine to go on. claude-79, after A14 |
| A12 | Move the old code out of the source roots, one commit | CLAUDE.md | Not started | After A11 runs once |

**Stage B. A mission is many holes (section 5c).**

| # | Item | Where agreed | State | Built to |
|---|---|---|---|---|
| B1 | Repeated rejection is bounded: running out of search is an action | 5c rule 3 | Not started | Fuel counts attempts on a hole; at the bound the machine chooses among fill what is typed, stop, or a question to Joe, by G. Needed because with today's scores stopping never wins while a hole can be worked: trying again scores at most 2.5694 at any belief and stopping is 2.7081 (claude-77's calculation, 12-31) |
| B2 | A hole splits into holes, as a judged typing step | 5c rule 1 | Not started | Joe's three rules of 12-27, taken as the specification from today |
| B3 | Bank the partial: fill what can be filled, the rest is a new hole | 5c rule 2 | Not started | Same |
| B4 | A hole is typed more than once, each time more definite | 5c | Not started | Each accepted typing must be judged more definite than the last |
| B5 | Fuel governs the recursion of splitting and retyping; not a token budget | 5c | Named in Lean, rule unwritten | One number per mission click, provisional |
| B6 | Dependent holes: a hole that needs an unfilled hole | Joe 12-2x ("waits") | Lean allows typing it | It may be typed; it is not filled until what it needs is filled |
| B7 | Several benefits of one mission are separate holes | 5a s.6 | One hole holds all the names | Split at the first typing step |
| B8 | Typed statements and breadcrumbs kept in Hazel | 2, 5c | Not started | After B2 to B4 run on an example |

**Stage C. The plan explains itself (patterns beside the breadcrumbs).**

| # | Item | Where agreed | State | Built to |
|---|---|---|---|---|
| C1 | Layer 2 fits patterns to the mission as it types: the cascade grows beside the breadcrumbs, neither derived from the other | design doc 12-28, sentences 1 to 4 | Lean has squares and fits for the older hand-over only; a fresh mission can fit none | A pattern covers a region of the mission, not one hole |
| C2 | Plan level and action level work on each other (hand down, estimate back up) for a mission with several holes | 5c | Stated for the older hand-over | Reconnected to the saved state of B |
| C3 | What the machine learns from one click to the next (counts) | design doc | Stated for the older path | Carried in the saved state |
| C4 | A hole only Joe can resolve becomes a question to him | Joe's rulings | Lean has the action | Code `:operator-error`; never a required step |
| C5 | Lifecycle phases (IDENTIFY to DOCUMENT) and their exits, in terms of holes | design doc | Exit reader built; not tied to holes | Provisional: a phase exit is a hole like any other |

**Stage D. Closing.**

| # | Item | Where agreed | State | Built to |
|---|---|---|---|---|
| D1 | The machine closes a mission on technical grounds | 5b | Not started | Benefit marked technical in its statement; DOCUMENT records the built capability; the machine sets the label CLOSED |
| D2 | Grounds for closing other missions | Joe, deferred | Joe's, later | Until then Joe closes them |

**Stage E. Layer 1's own unfinished parts.**

| # | Item | State | Built to |
|---|---|---|---|
| E1 | Preferred outcome spread uses placeholder numbers | Provisional constants | Kept provisional and listed; Joe's to set |
| E2 | Two of five choice patterns cannot fire: four facts have no source | Flags false | Removed from the menu until a source exists, and said so in the record |
| E3 | Pattern vocabulary for choosing is 5 of the library's 21 | Stated | The 5, listed as a limit |
| E4 | A mission linked to several benefits reads the prior, not its members' evidence | Stated | Fixed by B7 |
| E5 | Requirements text rejects a drawn tie that the choice allows | Text conflict | Text changed to allow a sealed draw |
| E6 | Relations between alternatives are almost all unrecorded (127 of 129) | Scored as not yet evaluated | Kept, listed as a limit |
| E7 | Build limits not in the Lean (class limit 32, comparison tolerance, uncertified class action) | Listed | Stated in the Lean or listed in the paper table |
| E8 | Whether excursions and tickets are in the field | Missions only | Missions only, provisional |

**Stage F. For the submission.**

| # | Item | State |
|---|---|---|
| F1 | Table: paper claim, Lean statement, function, test | Layer 1 part exists; rest follows each stage |
| F2 | Joe goes through a click in slow motion (A14), layer by layer, and says back what each step does; his words, edited down, are the paper's account. Two weeks from 2027-01-01 | Needs a working click (stage A) |
| F3 | The five test files that test new code through old code | Listed; cleaned at A12 |
| F4 | One status label in substrate 2's reflection of the missions | Not started |
| F5 | The launcher's gates (Giraffe pin, tripwires) | Joe's files; kept as they are unless he says |

With two weeks: A is the target for a working click; B1 is inside A because a click
must not loop; B2 to B4 next, because without them a mission is one hole; C and D as
time allows, and whatever is not done is listed in F1 as a stated limit, not hidden.

## 5a. Starting a mission (Joe, 2026-12-31)

Joe: "benefit is all we're going to work with here from the very start"; a missing
section or an empty specification is "not a reason to throw something out that's a
reason to look at the system and say, oh, you missed the initialization step".

The sentences the Lean for step 1 is written to:

1. Layers 2 and 3 are given the mission layer 1 chose: its text and its benefit.
2. Every open mission has a starting state. Where nothing is recorded for it, the
   starting state is made at the start of the run: one untyped hole, which is the
   benefit not yet realised.
3. Where no benefit is named, the starting hole is "name the benefit".
4. Any number the engine needs that is not recorded starts from the prior the Lean
   states. It is never a missing input.
5. Where the Hazel record for the mission does not exist, the run creates it.
6. A mission linked to several benefits is handed down with all of them.
7. The absence of an input never ends a run. A run ends by doing a step, by stopping
   because stopping scores best, or with an error when a record fails its check. An
   error is a defect to fix, not an answer.

## 5c. A mission is many holes: progressive typing, splitting, fuel

A mission is not one hole typed once and filled once (Joe, 2026-12-31). The record of
what was agreed is in `holes/excursions/E-wm-lifecycle-breadcrumbs.md`; the parts that
bear on this, with where each stands:

| Agreed | Joe's words (date) | In the Lean today |
|---|---|---|
| Typing is progressive | "a progressive typing of the construction, from a vaguely stated informal hole up to a clear statement of what is to be built in VERIFY" (12-27) | One typing step per hole; an accepted statement cannot be typed further (found 12-31) |
| The plan and the actions work on each other | The plan level hands a start down, the action level runs and passes its estimate back up, and the plan reads that as evidence (stated 12-28) | Stated, as two nested trials, for the older hand-over; not connected to a fresh mission |
| A hole splits into holes | Three rules, 12-27, below | Not stated. Only: a split with no new evidence changes no belief |
| Fuel bounds the recursion | Fuel is "strictly to govern recursion"; not a token budget (12-27) | Named; the stopping rule for the search is not written |
| Typed statements kept in Hazel | "might end up in Hazel as build specs" (12-28); Hazel because it allows progressive typing (12-31) | Outside Lean. A Hazel stage was planned 12-21; not built to my knowledge (mine) |

The three rules against endless or blocked splitting (Joe, 2026-12-27, then "under test
before being finalized"):
1. A split must itself be a typing step: breaking a hole into parts counts only if an
   independent judge accepts the breakdown as a more definite statement than before.
2. Bank the partial: if part of a hole can be filled now, fill it and leave the rest as
   a new hole.
3. Running out is an action, not a block: when the search bound is reached the machine
   takes the best available action, fills what is typed or returns to Joe with a
   specific question.
And: depth is not what is limited; the effort spent searching before a choice is
bounded, and the choice among split, fill and return is made by G.

Why the Lean has less than this: on 2026-12-28 the specification was closed with these
listed as intended or not decided, so as to get on with building. The one-hole click
(units 1 to 3) is the first stage of this, not the whole of it.

### The specification of splitting, as one statement (written 2026-12-31 for Joe to talk through; mine until he agrees)

Joe, 2026-12-31: "splitting is going to happen now"; "calling it one mission, one hole
just defeats the whole concept of the progressive typing which is closely related to
the action system"; "it has to have a clear specification now and we have to talk
through that". Nothing in this section is deferred to after the working click.

1. **A mission's saved state is a tree of holes.** The top hole is the benefit, not yet
   realised. Every hole is untyped, typed (it has a statement of what is to be built)
   or filled. A hole that has been split has parts, and is filled when all its parts
   are filled. The mission is delivered when the top hole is filled.
2. **At a click the machine looks at every hole that is open and has no parts, and at
   every step it could take on each:**
   - *type it*: propose a statement for an untyped hole;
   - *type it again*: propose a more definite statement for a typed hole;
   - *split it*: propose two or more parts, each with its own statement;
   - *fill it*: build what a typed hole's statement says;
   - *ask Joe* a specific question about it;
   - or *stop* for this click.
   One engine scores every (hole, step) pair by expected free energy G, and the
   lowest wins. This is the same trial as layers 1 and 2 use.
3. **Every step is judged by a seat that did not propose it.**
   - A typing is accepted only if the statement is adequate.
   - A second typing, or a split, is accepted only if it is more definite than the
     statement it replaces (rule 1).
   - A fill is checked against the hole's statement.
   - The judge of a fill may pass part of it. The hole then has two parts: the part
     that passed, filled, and what is left, as a new typed hole with a statement of
     what is left (rule 2). So a partial fill is a split with one part already built,
     and it works the same way on the top hole as on any other.
4. **Planning and acting work on each other.** Typing and splitting are the plan;
   filling is the action. Each hole has two beliefs: that its statement is adequate,
   and that a fill of it will pass. A failed fill lowers both. A lower belief in the
   statement makes typing it again or splitting it score better than trying the same
   fill again. That is how an action sends the machine back to the plan.
5. **Fuel bounds the search, not the depth.** A mission has one fuel number.
   - Every typing, second typing, split, failed fill and partial fill spends one,
     accepted or not.
   - A fill that passes whole restores it. A partial fill does not, so a run of ever
     smaller partial fills cannot go on without limit (gap found by claude-77, 12-31).
   - At zero no more typing or splitting is offered. A typed hole can be filled as it
     stands, and any other open hole goes to Joe as a specific question with the
     record of what was tried (rule 3).
   So the machine can split as deep as it likes while fills keep passing, and it
   cannot search without limit when nothing is being built. The starting value is one
   provisional constant.
6. **Each judged step writes one breadcrumb**: the hole, the step, what was proposed,
   the verdict, both beliefs before and after, fuel before and after. The breadcrumbs
   in order are the mission's history, and the tree of holes with their statements is
   what Hazel holds: an untyped hole is a Hazel hole of unknown type, a typed hole
   has its statement as its type, a filled hole has its term.
7. **A question to Joe is not a refusal.** The hole waits for the answer, other holes
   of the mission and other missions go on.

### What layers 2 and 3 specified before today, and how it relates (2026-12-31)

Joe: "you told me that layers two and three were done ... what was the specification
that was built in layers two and three?" Read from the Lean (D-L1-6 report and file
headers), not from memory:

- **Layer 2 as specified:** given a mission that already has a table of holes, the
  facts held, and what each hole would add, it builds a plan as a cascade of pattern
  squares by a trial, and hands the plan down.
- **Layer 3 as specified:** given those holes and the squares fitted to them, it
  chooses one hole to work or a return, by G, sends it to a worker, has it judged,
  updates the belief and writes the fill back. Typing a hole is one of its actions,
  and a hole's history may hold several typings.
- **What was never specified:** where the table of holes comes from, a mission's
  start, splitting, a partial fill, the rule that ends the search. Every one of these
  was an input "supplied" to the statements. So the two layers were complete as
  trials and ran only on two hand-made missions.
- **Today's units** (`LifecycleStart`, `LifecycleFirstStep`, `LifecycleClick`) start a
  fresh mission with one hole and work it. They do not use layer 2's pattern cascade
  at all (`no_fit`: no square fits a fresh mission). So there are now three partial
  statements: the old two layers, today's one-hole click, and the seven sentences
  above. They have to become one.
- **How they become one (mine, for Joe to confirm):** the tree of holes is the
  mission's cascade. Layer 2's step is to grow it: apply a pattern to a hole to type
  it or split it. Layer 3's step is to fill a hole. The seven sentences are then
  restated with "type" and "split" as layer 2's pattern steps and "fill" as layer 3's
  action, and the existing Lean for both layers is used, joined by the start.

## 5b. Closing a mission (Joe, 2026-12-31)

- The machine can close a mission **on technical grounds**: the mission's benefit is a
  technical capability, the capability has been built, and the mission's DOCUMENT phase
  records it. For such a mission the documented development is the benefit realised.
- A mission whose benefit is not a technical capability needs other grounds to close.
  Those are not settled (section 6). Until they are, the machine does not close such a
  mission; Joe does.
- A mission may be closed before every benefit is proved; benefits can be attested
  later in its documents.
- Not yet stated in Lean or built: how the machine tells that a benefit is a technical
  capability, and the check that DOCUMENT records it.

## 6. Questions for Joe, each tied to a line of the specification

Asked one at a time. Each quotes the line it is about. S1 to S7 come from the survey
(section 0b), in the order in which later ones depend on earlier ones. L1 and L2 are
about layer 1 and came from live runs.

**S1. How a chosen mission starts in the plan.** `LifecycleStart:44`: "The only goal
is outstanding, with no established facts or citations." (a) The first plan reads
particulars cited from the mission's file, which needs a reading step and a test of
which facts are held. (b) It starts empty and the plan's first move is to type the
goal, before any square fits, which needs typing as a plan move (G2). *My provisional
reading of what you have said:* (b), from "benefit is all we're going to work with
here from the very start" and from ruling out tables and readings written from files.

**S1 answered (Joe, 2026-12-31, after a hand trial on `M-run-produces-its-own-brief`).**
The first move on any mission, fresh or further along:
1. read the mission text;
2. fit a pattern whose IF and HOWEVER are things the text says, citing the passages;
3. the pattern's THEN, read in this mission, is the proposed statement for a hole;
4. a different seat judges whether the passages still hold and whether the statement
   is adequate;
5. layer 3 attempts the hole. The breadcrumb cites the pattern.
Joe: "the order certainly sounds sensible the way you've described it"; "in terms of
the bread crumbs, yes, you have it exactly right". A mission further along has more
text; the order is the same.
- **No pattern fits.** Joe: "That would be a refusal and we've already noted that a
  refusal is a missing pattern so you would say, well, what is the logic here? What is
  the tension? ... let's write down at least one pattern [that] deals with this Gap ...
  and then you use the new pattern in that case." So the machine does not refuse: it
  writes a pattern stating the tension and uses it. Existing Lean for the move:
  `AIF/Learning.StructuralMove.newPattern`.
- **What patterns are for.** Joe: "agents could work the whole thing end to end Without
  the patterns the patterns are there partly Just for an explainable AI interpretation
  of how the machine works and it may also be, this is a hypothesis, that having the
  patterns might tend to make the way the agent works through things align with how I
  like to think about things but that still remains a hypothesis." The paper may state
  the second only as a hypothesis.
- **Completed in** (Lean unit P-L23-9): `AIF/HoleSquareFit.HoleFit` asks IF, HOWEVER and
  BECAUSE to be facts held and THEN to equal what the hole already wants;
  `LifecyclePatternInput.FittedPattern` already carries a citation of a passage for each
  of them (`cite`) and a fitter and a judge who differ. The completion: on an untyped
  hole the judged citations stand for the three inputs, and THEN is the proposal written
  through `LifecycleHole.TypingBreadcrumb.Valid`. `LifecycleStart.no_fit` then no longer
  describes the first move.
- **Lean written** (`LifecycleFirstFit.lean`, mathlib4 `85b2e28455`, 222 lines, codex-33;
  verified V-LEAN-50 by codex-43, 21 theorems). `CitedFit`: a pattern fits an open row when its IF,
  HOWEVER and BECAUSE each cite a nonempty passage inside the text, the fit verdict is
  "fits", and the fitter and judge differ. The old `HoleFit` is a special case; on the
  fresh start `CitedFit` holds while `HoleFit` still fails (`start_has_fit`). The
  pattern's THEN, read as a statement, is the typing proposal; accepted, the row is
  typed and one valid breadcrumb is written; rejected, the state is unchanged and one
  breadcrumb is written. An empty or out-of-range citation gives no fit. A pattern added
  to a catalogue in which nothing fitted then fits (`newPattern_then_fit`).
  **Not yet in the existing declarations** (cost survey D-L23-3 running): the breadcrumb
  carries the pattern's id and hash only as text in a receipt, because
  `TypingBreadcrumb` has no field for a pattern; no plan `Move` performs this step, so
  no trial can choose it yet; after typing, what the row would add (`Mission.wantOf`) is
  not set to the THEN. **Supplied from outside:** the fit verdict, the adequacy verdict,
  the reading of THEN as a sentence, and the text's length. The example is made up
  (two short passages), not a live mission.
  **Limits found by the verifier's reading:** (1) the length the citations are checked
  against is supplied; nothing ties it to the actual mission text. (2) On a fresh start
  what the hole would add is a placeholder and nothing is held, so "the goal is still
  outstanding" is true of every fresh mission whatever it says. (3) No theorem looks at
  the cited words, only at where they start and end; whether the passage says what the
  pattern needs rests wholly on the judge's verdict.
- **The first move is in the existing declarations** (2026-12-31, coordinator's record
  `~/storage/c77/RESULTS.md`, which I read; I did not read the diffs). mathlib4
  `b0dc055266` (verified V-LEAN-51): the breadcrumb carries its pattern as a field, and
  citations are checked against the mission text's real length. mathlib4 `d6091ab346`
  (verified V-LEAN-52): the plan's existing "add a square" move carries a pattern and a
  row; an accepted typing types the row and sets what it would add to the pattern's
  THEN; a rejected one changes nothing and leaves a breadcrumb. **Not yet shown:** that
  this move scores better than handing over at once (queue 1c); that the two writers of
  a typing agree (queue 3a); that a rejected typing changes anything the plan reads
  (waits for the finishing claim).
- **Typing wins on a fresh mission** (2026-12-31, mathlib4 `e9ddbd5e28`,
  `SituatedTypingChoice.lean`, verified V-LEAN-55; from `~/storage/c77/RESULTS.md`).
  With fit and adequacy as two readings and no preference over the adequacy verdict, G
  is 21.108 for "type, then hand over" against 21.476 for handing over at once (order
  proved in Lean for any prior on the fit; masses calculated: 0.81 for typing on the
  two-row example, 0.59 with a single pattern). The gain is what the judge's verdict is
  expected to tell. Prior one half and judge nine in ten are provisional. **Limit:**
  every typing has the same G, by theorem; the score reads neither the THEN nor the
  citations, so two fitting patterns tie. Queue entry 9 makes the forecast run through
  the fill.
- **Two-hole missions** could not finish over one shared fact (proved,
  `LifecycleClick.blockedSecond`); repair queued as 4b.
- **Layer 1 build** (futon2 `f7038dab8`, packet 24): delivering a mission now removes
  0 other missions (23 before).
- **S2 settled with it (Joe, 2026-12-31: "I think this is a good interpretation ... your
  comments about that makes sense").** Every typing has a pattern, option (b) of S2;
  where none fits, one is written.
- **More than one new pattern.** Joe: "we'll fit several patterns if it's a complex
  statement that's just in a domain that we haven't Encountered, so it's not necessarily
  the case that we just leave The initial reading with one pattern if none of the
  existing ones fit". He expects this to be rare: "I'd be fairly surprised if none of
  the existing ones ones fit because we have quite a lot".
- **The patterns are also kept up outside the machine** (context, not part of this
  specification): one agent tags Joe's turns with patterns and sometimes proposes a new
  one; another is meant to judge whether a pattern an agent used actually fitted, and
  adjust the patterns. Joe: "the machine isn't all on its own here there's also other
  agents using the patterns as well". Comparing the agents' use of existing patterns
  with the newly proposed ones has not been tried yet.

**S2. What ties a typing to the cascade.** Design document line 1385: "and neither is
derived from the other. Not yet settled: what ties a piece of the cascade to a step in
the breadcrumbs." (a) A typing cites its region of the cascade and the fits that bear
on it, with a separate judgment that the statement is adequate and more definite.
(b) Every typing must have its own square, so no typing without a pattern.

**S3. Belief in the parts after a split.** Design document line 906: "Open: 6, how a
child's belief starts after a split." (a) One joint belief over the parts, at the cost
of more states. (b) Independent parts, which needs a justified way to divide the
parent's belief and loses what one part's result says about its siblings.

**S3 answered (Joe, 2026-12-31): (b).** "We can certainly say this is the usual choice
in the literature and move on from there that's fine." Each part has its own belief
(the factorised approximation); splitting alone does not change the belief in the
parent. Existing Lean for the product: `AIF/LevelsKinds` `FactorLink.join`.

**S4. What a split and a partial pass leave behind.** `LifecycleProperties:188–191`:
"Minimal split: replace the named hole by children carrying its resolver." (a) Keep the
parent, and require a checked decomposition before a passing part is banked. (b)
Replace the parent by a typed remainder and a cited result, which needs a separate
proof that the original claim is discharged.

**S4 answered (Joe, 2026-12-31): (a).** "I'm happy to follow your yes recommendation
that makes sense." The parent hole stays, with its parts under it, and counts as filled
when all its parts are. A partial pass is a split in which one part is already built.
The same rule holds at every level, including a named benefit over the missions that
name it (L1).

**S5. What a failed fill says.** Design document line 1441: "how the plan level
predicts where a set of units leads". The Lean today: a fill outcome leaves the belief
in the typing unchanged (`LifecycleTurn:335`). (a) The plan predicts facts only, and
after a failure a separate judgment says whether the statement was at fault. (b) The
plan predicts the claim's truth and the statement's adequacy jointly, which needs a
calibrated link and a check that one failure is not counted twice.

**S5 answered (Joe, 2026-12-31): (a), with the judge itself open to rebuttal.** "I
think your option A is good I think the worst case scenario would be to try exactly the
same fill again, because ... it will just fail the same way again so we need to Learn
something there And furthermore, another thing that could be wrong is the judge ...
bouncing it back, with a separate judgment that can be interrogated leaves open the
room for a rebuttal that says, I'm sorry, the judge was mistaken and the fill was
correct ... otherwise we get into a Ryle's regress situation of judging everything
Forever ... if it was bounced back And It was incorrect, then we have the opportunity
to learn something if it was bounced back and the judge was incorrect, we have the
opportunity to learn something this is almost a perfect model of what Bayes' Theorem
actually does in practice".
So after a failed fill there are three places the fault can lie: the work, the
statement, or the judge. *How I read that into the existing Lean (mine):* the judge is
already an instrument with a stated reliability (9/10, provisional,
`LifecycleFirstStep.Defaults`), so a verdict is evidence and not a fact. The diagnosis
is a second reading from the judge. A rebuttal from the worker is a further
observation on the same question, weighed by the same rule; it is not a judge of the
judge, so there is no regress. Agreement and disagreement between them are counts from
which the instrument's reliability is learned (`AIF/DirichletLearning`). The same fill
is not attempted again unchanged.

**S6. What happens at the search bound.** Design document line 1204: "the best
available action: fill what is typed, or return to the operator with a specific
question and the evidence." (a) A typed fill stays available at the bound even if it
can fail repeatedly, which needs a separate retry limit. (b) The machine asks when no
remaining local action can settle the hole, which needs a certificate that none can
and a check for a question already pending.

**S6 answered in outline (Joe, 2026-12-31); two further questions raised by him.** "I
think this sounds Like a reasonable approach to how to work with things at that limit
... the limit ... was inspired by the work we've been doing with Axolotl And obviously
by the idea that ... if we split things infinitely, We run into a Xeno's paradox never
finishing So that would be one more sanity check on your recommendation is this
recommendation more likely to Lead to finishing or not And how exactly that limit is
set is is a relevant question ... How do we know how many times we can split? ...
however, the basic premise you've put forward about how to deal with things when we're
at that limit makes sense."
Earlier rulings that bear on it (design document section 10 and lines 1193-1210): fuel
is "strictly to govern recursion", as in Axolotl; no "arbitrary made-up caps before we
start"; "depth is the wrong thing to limit; the effort spent searching before a choice
is what is bounded, and the choice among split, fill and return is made by G"; a split
counts only if an independent judge accepts it as more definite.
*What I proposed in reply (mine until agreed):* (1) Within one click, fuel is the
decreasing argument of the plan's recursive search, so each click ends; its size is
measured on live missions and set once, provisionally, as layer 1's work limit was.
(2) Across clicks there is no count of splits or retries. I withdraw the "retry limit".
Finishing comes from learning: under S5 every failed fill and every rejected typing or
split lowers a belief, so the score of doing the same again worsens until asking, or
stopping, has the most mass. (3) That this always happens is NOT proved in the Lean
today. It is a theorem to state: along any run on one mission, the number of plan moves
with no passed fill between them is bounded, given the update rule and the stop score.
If it cannot be proved as the model stands, that is a gap to close in the model, not
with a cap.

**S6, what already exists (searched 2026-12-31 after Joe: "we considered it to be a
measure-theoretic statement ... maybe that theorem has already been started").**
- Design document section 26b (Joe and claude-67, 2026-12-21, "analysis not done"): a
  split refines the partition of claim truth; the parent's two cells become the truth
  assignments of the parts, and "parent holds" is the one cell "every part holds". A
  split with no observation leaves the measure unchanged on the coarse partition: mass
  of "every part holds" equals the parent's belief. This is the S3 rule.
- Lean: `LifecycleProperties.splitHole_preserves_belief` proves that a split with no
  observation changes no belief. That is the only split theorem.
- Report `~/storage/c67/SP-6-split-joint-tree.md` (read-only analysis, December): after
  a split the parent's number is derived from the parts and never updated directly
  (agrees with S3 and S4); a tree that grows under a recursion budget "needs a new
  search-tree object plus a ... compilation theorem into fixed policies"; proposed order
  put fuel last. No Lean was dispatched from it.
- So the measure statement about beliefs is started and half proved; the finishing
  statement is not started. The first gives the second its first step: a split that
  brings no new evidence changes nothing, so it has a cost and no gain and G cannot
  prefer it. Zeno's case needs each further split to be accepted as new evidence by an
  independent judge.

**S6, the finishing check came back negative (read-only pass D-L23-4, codex-43;
numbers recomputed by claude-77; a calculation, not a Lean theorem).** My proposal (2)
above is false in the model as it stands. In the direct click an attempt scores G 1.647
at belief one half, 2.312 at one tenth and 2.569 at belief zero, and stopping scores
2.708, so a hopeless attempt is still chosen every time. The hole trial likewise
prefers attempting at every positive belief (`LifecycleHoleChoice.beatsReturn`). The
reason: the preference is over the judge's report; the judge is right nine times in
ten, so a hopeless attempt is still reported as a pass one time in ten; the attempt is
modelled as costless; and a failed attempt is preferred no less than doing nothing.
Lowering the belief does not repair that. Joe ruled on 2026-12-27 that token cost stays
in the model as an observation with a preference over it; a read-only calculation with
the real cost is queued (6b). Two unending runs also remain open whatever the scores:
a new pattern written after every refusal, and split after split each truthfully
"more definite". Fuel has nothing to attach to today, because the plan trial
enumerates every move sequence at a fixed horizon and does not search.
*Candidate for what makes a split progress (mine, from Joe's Axolotl rules, design
lines 1193-1200, and S4):* a split is accepted only together with a part that is filled
in the same step, so every accepted split adds a held fact.
**Joe's answer (2026-12-31): not delivery per split; rising feasibility.** "I don't
think every split leaving something built is necessarily the right way ... it's not how
many splits are done or how many actions are done right away it's about the eventually
doable nature of the splits ... you might split that thing into Two, four, ... sixteen
doable packets and then do each of the sixteen ... I think you need to rate the
confidence On the split ... the split should produce a rising sense of feasibility ...
I wouldn't Demand delivery per split, I would demand an increasing confidence that the
split increases feasibility and if not Then we don't split and we return". Also: "I
can do half the mission now, and the other half I don't know what to do so the other
half becomes an operator return So there's actually two actions ... [the return is]
just an action maybe not a preferred one"; and "supposing I split the [mission] into
thirty operator returns ... that's overwhelming for me ... it might somehow be
necessary ... but it's not ideal".
*How I read it into the existing declarations (mine):* feasibility of a hole is the
belief that it can be done. Under S3 and S4 the parent's belief after a split is
derived from its parts: all must be done, so it is their product. A split with no new
evidence leaves that product equal to the parent's old belief
(`splitHole_preserves_belief`). So "the split raises feasibility" is: the judge's
verdict on the split is evidence, and after it the derived belief in the parent is
higher than before. A split that does not raise it is not accepted; the plan then
attempts, or returns. A part may be given to the operator; that is the return action
for that part, with its own cost, and many returns at once cost more.
**Where the split rule comes from (Joe, 2026-12-31).** "where we have the most
experience with this working very well is in the APM workflow in the most recent set of
problems [where] Claude agents were creating blueprints so this is basically taking the
blueprint pattern from APM [and] formal theorem proving in general and applying it ...
splits should increase confidence that it's doable if in fact we think it is doable and
the splits are not arbitrary the splits are splits into lemmas which have a structure".
The blueprint practice is already written as patterns in `futon3/library/efficiency/`
(found 2026-12-31): `review-the-decomposition-before-dispatch` (the decomposition is
judged once, before any part is worked, by someone other than its author),
`the-assembly-does-not-move` (the statement the parts assemble into stays fixed while
they are worked), `give-the-dependent-piece-its-hypothesis` (a part that needs another
part's result takes it as a stated hypothesis), `split-by-shared-dependency`,
`split-the-partial-not-retry-it`, `a-false-leaf-goes-back-to-the-statement`.
**The written procedure exists** (Joe: "I don't know if there were any specific
instructions left behind ... I just know that they were working much better seemingly
than any other method that we had tried"): `~/notes/packets/blueprints/make-blueprint.md`
(168 lines, claude-14, 2026-10-23) and `library-split-preamble.md` beside it. Order:
read first and search for what already exists; try to break the target statement;
write all the statements top-down before any proof text; check each leaf (true as
stated including degenerate cases, not vacuous, not carrying the whole argument,
statable on its own, dependencies as explicit hypotheses, split by shared dependency);
compile the skeleton; only the assembly is proved by the author. It lives under
`~/notes`, which has no backup class.
**A blueprints pattern set now exists** (Joe, 2026-12-31: "I would put more credence on
those because they're battle tested ... maybe we could turn them into a new [futon3]
blueprints library and suggest those patterns be used and read at this [stage]"):
`futon3/library/blueprints/` (futon3 `e63c9a5`), ten patterns drafted by me from the
procedure, status proposed, with the procedure file copied in beside them and a README
giving the order of use. These are the patterns the plan fits when it splits a hole and
the checks the judge of a split applies. Not done: I have not registered the set with
whatever indexes the library for retrieval, and nobody but me has reviewed the drafts.
*What that adds to the split in the Lean (mine):* a split is not only a list of parts.
It carries the assembly: the statement that the parts together give the parent's
statement. The judge's verdict is on that assembly and on each part's statement, and
that verdict is the evidence that raises (or does not raise) feasibility. The assembly
is fixed while the parts are worked; a part found false sends the split back to the
plan (S5). Since every typing has a pattern (S2) and a split is a typing step, a split
is made by fitting one of these patterns.
*Finishing, to be shown, not yet shown:* a split uses seats, so it has a cost; belief
cannot exceed one; so G can prefer a split only while its expected rise is worth more
than its cost, and the rises along one branch add up to less than one. That would bound
the splits on a branch by a number that comes from the measured cost and the
preference, not from a cap. It needs the costed scores of queue entry 6b first.

**S7. A tie between plan actions.** `AIF/Turn:482–483`: "With ties, this holds of each
of the tied actions." (a) A recorded draw, as layer 1 has (`SelectionDecision.drawAt`).
(b) A fixed order, with its lasting bias. *Decided provisionally: (a)*, because it is
what layer 1 already does and the three layers follow one scheme. Lean:
`AIF/TurnDraw.lean` (mathlib4 `5156acdb5d`, codex-33; verified V-LEAN-49 by codex-43, 13 theorems):
layer 1's draw applied to the actions tied under `Turn.Selects`; one maximal action
needs no draw, a tie with no draw gives no choice, a tie with a valid draw always
chooses. Still open in the same place: no plan or hole trial calls it yet (they go
through `SelectsFrom`), and a run needs a certified test that two masses are exactly
equal before it may draw.

**S7 answered (Joe, 2026-12-31): not a draw; a tie is a sign the cascade is too
coarse.** "I tend to dislike any Draws because it's a sign that G is not being
calculated in [a] very refined manner and in the case of cascades, usually we can build
more detail on the cascade to get more distinctive readings of the items, if we can
find any other patterns that help distinguish them ... those actions are themselves
subject to a action selection so I would say ties are a bad sign when we find [them]".
So my provisional decision for the draw is withdrawn as the rule. On a tie the machine
adds a pattern that distinguishes the tied items and scores again; this is the same
move as "no pattern fits" (S1). It applies to layer 1's ties as well (A10, L2).
`AIF/TurnDraw.lean` and layer 1's draw reader stay in the tree but are not the rule and
are not built on. **When the fuel is spent and the tie remains (Joe, 2026-12-31):** "the tie case ...
Could allow [a] one time kind of sudden death overtime extension to settle the tie so
that [ties] don't become a reason to refuse to work, They become a reason to do more
work". So a tie at the bound grants one extension of the search, once, spent on finding
a pattern that separates the tied items. *Withdrawn (mine):* a rule for a tie that survives the extension. Joe, same day: "rather
than deciding what to do in case of a tie, Let's back up and look at the ties as
symptomatic of a machine that doesn't know what it's doing ... building the system
that's going to start tying Everything all the time It just means that it's not a very
[sagacious] Machine ... we run the risk of it making lots of decisions which haven't
been differentiated from lots of other decisions".
**Why layer 1 ties today (read from the records, 2026-12-31).** 209 candidate missions
fall into 15 classes with identical score (packet 17 record); the first selection row
leaves 106 missions tied (packet 7 record); only three distinct benefit beliefs occur
(3/5, 11/13, 5/7). The cause: layer 1 uses five selection patterns
(`SelectionFieldReading:133-149`), each reduced to a gate or a sort on a few fields
(ready, unblocks, cone, undetermined, Giraffe rank), plus four flags that nothing
computes and that are false for every live mission (survey D-L1-4). No live mission
states a need, so the sorts on unblocks and cone separate nothing. Layer 1 never reads
what a mission says. The library has about twenty task-selection patterns
(`futon3/library/task-selection/`). The same holds lower down: fresh holes all start at
one half with identical forecasts (`LifecycleHoleChoice.tied`).
**Joe on this (2026-12-31):** "we need to be selecting things in a way that can
sufficiently differentiate what to do ... just imagine someone who's indecisive and
can't decide what to do, It basically recreates the dark room problem because then
they'll just sit there doing nothing And ... doing some arbitrary tie ... where you
don't care what you do is like ... a second order dark room problem so you act but
without understanding why". So neither refusing at a tie nor choosing arbitrarily is
acceptable; the choice has to be differentiated. He also said the earlier live runs are
not to be trusted. Note (mine): the counts above are from the layer 1 built this week
from Lean units 1 to 21, not from the old system, so the weakness is in that Lean.
**Joe's question (2026-12-31):** "why is it in layer 1? Because Our uptake of active
inference should be telling us that we cannot have dark room problems in there ...
are the cascades not sufficiently elaborated and detailed to avoid ties ... and if it
occurs in layer one Why should we expect it's going to be any different in layers two
and three? If they are implemented using the same core."
*My answer (to be checked by D-L1-7):* the core computes G correctly at every layer;
what differs is each layer's model, that is, what its actions let it observe. An active
inference agent escapes the dark room through preferences and through actions whose
outcomes are informative. Layer 1's trial has a horizon of one step
(`Policy (Fin n) 1` in `SelectionDecision`) and its only actions are "choose this
mission". It has no action whose outcome tells it more about a mission, so the
information-gain part of G is the same for every mission at the prior and cannot
separate them. The textbook case is the T-maze (Parr et al., ch. 7): with the two arms
symmetric the agent first visits the cue. Layer 1 has no cue. Layers 2 and 3 have
informative actions (a fit verdict, a typing verdict, a fill verdict), and S1 adds the
cited fit; whether that is enough there is what queue entry 1c measures.
*Proposed (mine; agreed in direction, the mechanism not yet confirmed):* layer 1 uses the S1 mechanism, as an action of its own trial: "read this mission against a selection pattern", with the fit verdict as outcome and a horizon of two, so that G itself prefers reading where reading would separate the choice. A selection pattern fits a
mission by citing passages of its text, judged by a second seat; the fit is evidence
about that mission and is kept in its saved state (L2). The "extension" at a tie is then
reading the tied missions against the selection patterns.

**How layer 1 reads (Joe, 2026-12-31).** Agreed: his priority comes from Giraffe,
feasibility from reading the mission, and layer 1's G combines them ("Yeah, well that's
fine"). "my view was that we were always going to be selecting based on feasibility
and that the Q from giraffe [is] telling my priorities but it doesn't necessarily take
into account the feasibility". The reading at layer 1 is a skim, not the full reading:
"I don't think that the entire mission necessarily needs to be read just to kind of
make some distinctions ... what's actually going on here? Is this just a one-shot
thing is [it] going to be a lot of work ... It says it's open, but ... what's really
open is blah ... what wouldn't be efficient would be to read the mission and try to
make absolutely every detailed sense of it before it's selected ... going into the old
VHS selection at the store it's making your selection based on what's on the box, or
maybe ... asking the clerk, but you don't watch the movie before you decide which one
to rent". So a layer 1 reading fits one selection pattern to a few cited passages; the
detailed reading is layer 2's first move, after the mission is chosen. The loop at
layer 1: build the selection cascade from what is known; score; if the top is not
separated the action of most mass is "read mission X against pattern P" (two seats, a
fit verdict); the verdict is kept as a breadcrumb in the mission's saved state and the
cascade grows by that pattern; score again. Some clicks are therefore reading clicks.

**What the Lean lacks for that (read-only pass D-L1-7, codex-43, as summarised by
claude-77; I have not yet read the report in full).** (1) My account of the tie holds,
with a correction: layer 1's score does contain an information term, the uncertainty
about how the pick will end; it is equal only between missions with equal forecasts.
(2) Feasibility is not in the Lean. Layer 1's three axes describe the benefit
(available, used, reached); none says how hard the mission is or what is really open.
(3) Giraffe's priority is not in G either: it only sorts, inside the steps that use
it. So today G combines neither. (4) A real reading needs: a hidden "this pattern fits
this mission" per pair with a prior, the judge's error rates, a record per mission, a
reading action and a two-step trial. A smaller shortcut exists (a citation sets one
existing flag) and is not taken, because it moves no belief about the mission.
*Open with Joe:* where each enters G. My proposal: his priority is the preference (what
he would rather see realised); feasibility is a belief (can this be done), moved by the
skim; G's risk term then weighs the one by the other.

**Feasibility at layer 1 (Joe, 2026-12-31, about 14:26 UTC).** "I don't want to
leave out feasibility ... if we don't really have a notion of feasibility, that would be
bad." His account:
- Some missions "have to be interactive by their very nature" (much QA) and are "just not
  suitable for automated software production"; they are on the list all the same. "The
  worst failure mode would be to keep reselecting missions that simply can't be done."
- Backlog tickets "which aren't missions, but by the way they should be admitted as well
  are almost all available for basically one shot solutions": a description, a test
  failing now, a test passing later, the code.
- Some work "could be partially automated, but it's not fully automated".
- The return to the operator "allows us to kick things back that aren't actually feasible
  ... the whatever reason has so far been clarity but ... feasibility is even more
  important in some ways than clarity because ... something could be very clear and not
  doable".
- "layer 1 also needs to talk about fitting the patterns to the current context and so,
  again, feasibility is part of that": "if this thing depends on some other feature that
  doesn't exist, we don't have the capability yet it's not feasible".
*My reading (mine), to be put into the Lean's terms by a read-only pass first:* feasibility
is a hidden state of each open mission at layer 1, "the machine can carry this out
unattended now", held as a belief. It is moved by (a) a skim reading against a selection
pattern (interactive by nature; one-shot; partly automatable), (b) whether what the
mission depends on is delivered (layer 1 already has "waits on" for a benefit not yet
available), and (c) the mission's own record: a return to the operator for infeasibility,
or clicks that did not advance it, lower the belief, so it is not chosen again and again.
The operator return gains a second stated reason beside "unclear": "not feasible". The
field would also admit tickets; where they are kept and in what form is not yet looked at.

**The preferences are too weak (found 2026-12-31 by the cost calculation D-L23-5 and
the forecast unit, as recorded by claude-77; calculations, the second awaiting
verification).** Three effects of the placeholder preference tables (plan item E1):
- *The machine never stops a hopeless attempt, even with real cost.* The preference
  gives no penalty for high cost (high, medium and over budget weigh the same) and a
  failed attempt weighs the same as not trying. At belief zero trying still scores
  2.569 against 2.708 for stopping.
- *An uncertain result is preferred to a completed goal.* In the plan's forecast a
  pattern that completes the goal for certain scores worse than one with a one-in-four
  chance; the best chance is two in three. Completing the goal weighs 2 against 1,
  which is small beside what an uncertain reading is worth.
  *Correction (codex-43 via claude-77, 12:47 UTC 12-31):* the arithmetic stands, but the
  judging instrument as written never gives a certain result, so "certain loses to
  uncertain" cannot arise in a run today. What can arise: an unwanted fact forecast at
  0.45 beats completing the goal forecast at 0.05.
- *Part of a goal counts for nothing.* The preference asks whether all wanted facts are
  held, so a pattern giving one of two wanted facts ties with one giving an unwanted
  fact. There is also no smallest rise that a split must bring, so the rising-belief
  condition does not by itself bound the splits.
*Open with Joe, as orderings and one principle, not numbers:* (i) high cost is worse
than low, and a failed attempt is worse than not trying; (ii) each wanted fact held
counts, all of them most; (iii) the preference for completing the goal exceeds the most
one reading can tell the machine, so a sure completion beats an uncertain one. A
read-only calculation of what each does to the scores is queued (6d).

**Splits: Lean under way (13:08 UTC 12-31, at Joe's word).** A second pair of seats
(codex-41 author, codex-55 verifier) runs the split line of `~/storage/c67/QUEUE.md`:
5a the judged split with its assembly and the parent kept; 5e a row whose goal is already
held is not a hole and does not hold up delivery (found by V-LEAN-58: with two rows a
mission could otherwise never be delivered); 5b structure among parts; 5c split as an
action of the plan trial; 5d the search inside a click and its fuel. Entry 4b (several
rows, each owing its own facts) passed V-LEAN-58.

**Found at 14:09 UTC 12-31, and ruled (queue block of that time).**
- *The click does not yet choose by the plan.* `LifecycleClick` chooses with its own
  one-step trial, in which typing has one fixed score whatever the pattern; the results
  that typing beats handing over and that patterns score differently are about the
  plan's trial, and no theorem joins the two. Taken as a defect: queue entry 13 makes
  the click's choice the first move of the plan's trial.
- *A split raised the belief with no work done* (5a, verified): a hole believed at 1/100
  went to 1/4 when its split was judged adequate, and splitting again raised it further,
  so splitting beat doing the work. Ruled: adequacy moves no belief; the judge gives a
  second reading for each part, whether it can be done as stated, and only that moves
  it. A split into parts no easier than the whole is then refused (unit 5a3).
- *After a failed fill* (entry 6): only a pass fills a hole; a rebuttal is an argument the
  judge reads before judging again, and the second verdict replaces the first.
- 5e (a hole whose goal is already held does not hold up delivery) is written and in
  verification.

**L1. Missions that name the same benefit.** The Lean: a mission is a candidate only
while its own benefit is unrealised, and a benefit counts as held when it is in the
register "or a delivered mission's single link names it"
(`SelectionMissionNeeds.Available`, `SelectionBenefitUnrealised.held`). On the live
field, one mission delivered alone (packet 20 record): R-K6, 23 of 23 others naming it
leave the choice; R-K4, 29 of 29; B08, 9 of 43; B10, 2 of 36; B12, 2 of 22. Only
missions linked to that single benefit leave. In a six-click run 34 missions left and
3 were worked on. (a) Keep the line: one mission delivering a benefit realises it for
all that name it. (b) A delivered mission releases missions that *need* its benefit;
missions that *name* the same benefit stay until the register says it is realised.

**L1 answered (Joe, 2026-12-31): the question rested on a misreading of what a named
benefit is.** A benefit named by many missions is a kind, not one thing delivered 23
times. Joe: "They're probably not all saying, oh, there are 23 different attempts to
deliver the exactly the same benefit so if you do one all the others are moot What
it's saying is that the benefits themselves have a typology ... a benefit of eating
Potatoes is that you're nourished and a benefit of eating Pasta is that you're
nourished ... that doesn't mean that eating pasta is moot if you have eaten potatoes";
"if we've got 23 different ways of realizing a benefit, there needs to be some further
distinction ... between those twenty three so that we don't imagine that they're all
exactly identical once they are observed and realized ... that was just a first pass
basically about the benefits". He sees it as the same move as S3: "just 'cause you
have this benefit broken down across multiple different Delivery mechanisms Doesn't
mean that All of them are inheriting that same". On making the distinction: it "could
happen on the fly if that's not too complicated or ... we need to do some more work on
that".
*What I take from it (mine, to confirm):* the named benefit stands to the missions that
name it as a parent hole stands to its parts. A mission leaves the choice by its own
delivery only; delivering one does not remove the others. The distinction between the
23 is made on the fly by the first move: each mission's first typed statement says
which particular realisation of the benefit it is. The line to change is
`SelectionBenefitUnrealised.held` ("or a delivered mission's single link names it") as
it applies to missions that *name* the benefit.

**L2. A mission already started.** Layer 1 draws afresh at each click among
alternatives of equal mass (`SelectionDecision`). The Lean gives no preference to a
mission whose saved state shows work begun. Ties occur on the live field: once today's
winner is delivered, `M-essays-edit-cycle` and `M-prior-mathematics` tie, so the next
click can pick the other while the first is typed and not filled. Is a started mission
continued, or is each click a fresh choice? Checked (packet 20 record, claude-77):
one step of work does not separate them. Layer 1 takes only `delivered` from a saved
state, so a typed mission scores exactly as an untouched one; after
`M-essays-edit-cycle` was typed the two were still tied at G 1.2525 and a second draw
was needed. While a tie lasts, every click draws again.

Later, not blocking: the grounds for closing a mission whose benefit is not a
technical capability (D2), and the paper's own words.

**L2 answered (Joe, 2026-12-31): yes.** "I like your idea of the layer one reading the
saved beliefs if there are any in particular, this sounds like ... The only way we
could get the operator return material fed back into the machine". Layer 1 reads the
beliefs in a mission's saved state, not only whether it is delivered; an answer from
the operator enters the saved state and reaches the next choice the same way.
