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

## 4. Where the build stands (2026-12-31, futon2 `80b7906cb`, mathlib4 `5ada6273b5`)

| Stage of a click | Lean | Clojure | On the live field, read-only |
|---|---|---|---|
| Layer 1 chooses a mission | Stated, verified | Built | Chooses among 209 open missions with a named benefit |
| The 11 open missions with no benefit named enter the choice | Not yet (layer 1 still excludes them) | Not yet | Shown separately, each starting at "name the benefit" |
| The chosen mission gets its starting state | Stated, verified (`LifecycleStart`) | Built | 209 of 209 |
| First step: type the hole, or stop | Stated, verified (`LifecycleFirstStep`) | Built | 209 of 209 choose typing; one distinct result, because this step does not read the mission's text |
| A whole click on a mission: choose, act on the verdict, save, resume; fill | Being written (`LifecycleClick`) | Waits for the Lean | Not yet |
| Splitting, typing more than once, fuel (section 5c) | Not stated | Not built | Not yet |
| The click connected to all of this | Not stated as one function | Not built | A live click refuses at layer 1 |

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

## 5. Order of work

Each step ends with what a live click would then do.

0. **Field reader and Lean**: two categories as in section 4a; remove the wants test;
   a mission with no benefit named is open and its first step is to name the benefit;
   re-run the count. *Click: unchanged.*
1. **Lean**: layers 2 and 3 start a mission from its text and its benefit, with one
   untyped hole (the benefit not yet realised), and type it step by step; no table,
   stored hole file or checkbox is read; layer 1's choice hands down to layer 2. Joe
   sees the change before it is written. *Click: unchanged.*
2. **Build**: layers 2 and 3 follow that Lean; the table-in-file reader is removed.
   *Click: unchanged, but a read-only run goes through three layers.*
3. (merged into 2)
3a. **Lean, the whole click, run**: one total statement from inputs to a record with a
   step, composed of layer 1's run, the start and the first step; and the worked run
   of several clicks on an example mission, executed in Lean, breadcrumbs shown after
   each click. *Click: unchanged.*
4. **Wire** layer 1 to the click (Joe, 2026-12-31: steps up to the fill are "fairly
   procedural"; taken as his agreement). *Click: chooses a mission,
   plans, attempts one hole, writes three records that check.*
5. **Move the old code out** of the source roots in one commit, with Joe's word.
6. **Correspondence table** for the paper: claim, Lean statement, function, test.
   Layer 1's part exists.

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

## 6. Not decided (Joe's to settle; one at a time)

- For benefits that are not technical capabilities (socio-technical, user-oriented):
  what grounds show the benefit realised. Deferred by Joe, 2026-12-31, until the rest
  runs. It may need a fourth layer.
- Whether the field includes excursions and tickets as well as missions.
- What layer 1's preferred outcome spread should be based on.
- What ties a fitted pattern to particular breadcrumb steps.
- Whether the launcher's gates stay as conditions of clicking.
