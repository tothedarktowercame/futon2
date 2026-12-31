# War Machine build plan

Status: DRAFT for Joe, written by claude-67 on 2026-12-31. Not agreed. Nothing is
dispatched from this page until Joe has read and corrected it. Once agreed, this is
the one plan; `~/code/CLAUDE.md` points here and every packet cites the step it serves.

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
| Layer 3 chooses and acts on a hole | A trial over: work one hole (type it if untyped, fill it if typed) or return. Sent to a worker, judged by a different seat, belief updated, fill written back | `LifecycleHoleChoice`, `LifecycleHoleDispatch`, `LifecycleTurn`, `LifecycleWriteBack` | The concrete trial is fixed to two example holes |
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
| A6 | A mission whose holes are all filled is no longer chosen by layer 1 | 5b | Lean done and verified (`WholeClickDelivered`, `60dac860f6`); Clojure merged (packet 20, `305181061`; reviewed by claude-77: 38 tests on the merged tree, live numbers from the seat's record). Question 1 in section 6 comes from its live run | Layer 1 reads `delivered` of the saved state; it then counts exactly as a mission delivered before, including for missions that need its benefit |
| A7 | The 11 open missions with no benefit named can be chosen; first step names the benefit | 4a | Layer 1 Lean done and verified (`WholeClickUnnamed`, `ec57726bfb`): named and unnamed missions score the same at the prior, so the order comes from the habit: while any mission with a named benefit scores below stopping, no unnamed mission is chosen. Open: a benefit named in the first step does not yet reach layer 1 at the next click | They score below every mission with a named benefit |
| A8 | Where saved states are kept on disk | 2 | Not started | One file per mission under `~/storage/wm/saved/`, provisional; Hazel form when A-stage runs |
| A9 | Seats that propose and judge on a live click | 2 | Not started | Two Codex seats that did not work on the old plan, judge never the proposer; provisional |
| A10 | The random draw for ties, made at the moment of the click | layer 1 Lean | Not started | Server makes it before the field is read |
| A11 | Connect the click to the whole-click function | Joe 12-31 ("procedural") | Not started | After A5, A6, B1 |
| A13 | The whole click has no named errors: four impossible states are removed from the function, and a file changed mid-click means the field is read again | Joe 12-31 ("no more special cases") | Lean done and verified (`WholeClickTotal`, `46595732a4`): three of the five are proved impossible outright; the other two cannot occur when the text and the field are one reading of the files and each saved state is stored under its own mission. The click then returns one of two records: no mission, or work. Clojure not started | Names in the store with no file are not missions |
| A14 | Slow motion: a click can be run one step at a time, and at each step the machine says which layer and which part of the active inference it is in (belief, observation, preference, policies, G, choice, update), with the values | Joe 12-31, below | Not started | Each step is a record the build already writes; the slow-motion view prints them in order and waits |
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

Asked one at a time, in this order. Each quotes the line it is about.

1. **Missions that name the same benefit.** The Lean: a mission is a candidate only
   while its own benefit is unrealised, and a benefit counts as held when it is in the
   register "or a delivered mission's single link names it"
   (`SelectionMissionNeeds.Available`, `SelectionBenefitUnrealised.held`). On the live
   field, 2026-12-31: delivering `M-aif-policy-conditioned-eig` takes 23 other missions
   that name R-K6 out of the choice; six clicks that deliver three missions take the
   candidates from 209 to 175. Options: (a) keep the line: one mission delivering a
   benefit realises it for all that name it; (b) a delivered mission releases missions
   that *need* its benefit, and missions that *name* the same benefit stay until the
   register says the benefit is realised.
   Live counts by benefit, one mission delivered alone (packet 20 record): R-K6 23 of
   23 others leave; R-K4 29 of 29; B08 9 of 43; B10 2 of 36; B12 2 of 22. Only missions
   linked to that single benefit leave; none with a set does. In the six-click run 34
   missions left the choice and 3 were worked on.
2. **A mission already started.** Layer 1 draws afresh at each click among
   alternatives of equal mass (`SelectionDecision`, the sealed draw among distinct tied
   alternatives). The Lean gives no preference to a mission whose saved state shows work
   begun. On the live field ties occur: once the winner is delivered,
   `M-essays-edit-cycle` and `M-prior-mathematics` tie, so the next click can pick the
   other while the first is typed and not filled. Is a started mission continued, or is
   each click a fresh choice? (To be checked against the survey: whether the saved
   state's beliefs already separate the two after one step, which would make the tie
   occur only before any work.)
3. to 8. From the survey of the gaps in section 0a against the literature (in hand).

Later, not blocking: the grounds for closing a mission whose benefit is not a
technical capability (D2), and the paper's own words.
