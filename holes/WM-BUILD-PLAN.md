# War Machine build plan

Status: DRAFT for Joe, written by claude-67 on 2026-12-31. Not agreed. Nothing is
dispatched from this page until Joe has read and corrected it. Once agreed, this is
the one plan; `~/code/CLAUDE.md` points here and every packet cites the step it serves.

Sources: Joe's words in `holes/excursions/E-wm-lifecycle-breadcrumbs.md` (the
vocabulary settled 2026-12-27, the six sentences of 2026-12-28) and his rulings of
2026-12-30. Where a line below is my reading and not his words, it is marked (reading).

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
| Hole | Something the mission text shows is still to be done: untyped, typed or filled | The mission's **hole record** (defined below) | A seat that reads the mission; a Hazel program checks the record |
| Breadcrumb | One step of typing a hole, from an informal statement to a clear statement of what is to be built by VERIFY | Hazel (reading: beside the mission's reading, not in the mission file) | Layer 2, judged by a seat that did not propose it |
| Cascade | Fitted patterns that explain the plan. It grows beside the breadcrumbs; neither is derived from the other | The run record | Layer 2 |
| Giraffe ranking | What Joe thinks is important. Information the choice reads, not an order it follows | Giraffe's published run | Giraffe |

**Hole record** (this page does not say "reading"). One file per mission under
`~/storage/ppq-queues/prose-to-hole`, made by a seat that read the mission text. It
holds a list of holes; each hole quotes the passage of the mission it rests on, asks
the question still open there, and says who can resolve it (an agent or Joe). It also
holds a few statements quoted from the mission. It is not the benefit: the benefit
link is a separate record in the store graph. 197 missions had one on 2026-12-31. They
were made on 2026-12-20 and still use retired words ("residual", "want-unknown",
"completion predicate").

**When a hole record is out of date.** Today it is tied to the hash of the whole
mission file, so any edit anywhere marks it out of date. That is wrong. A hole is out
of date only when the passage it quotes has changed. To fix in step 3.

Not used: wants, checkboxes as a source of work, completion criteria stated in
advance, tables written into mission files, the word "residual".

## 3. Rules

- **The Lean specifies** the active inference and its adaptations to this system. The
  code is built from it. If the Lean is unclear, the Lean is fixed first.
- **This page specifies the build**: what each layer reads, where each thing lives,
  and the order of work. The Lean does not decide those and must not contradict them.
- **A valid start is not refused.** A mission may be taken up at any phase; its start
  is whatever its records hold, which may be one paragraph. A mission with no typed
  hole yet is a mission whose next step is to type one. A mission with no reading yet
  is a mission whose first step is the reading.
- **Refusals are for things that are wrong**, for example a record that fails its
  check. Every refusal is listed here with the
  number of live missions it stops today.
- **Live field only.** Nobody writes a table, declaration or reading into a file to
  make a run pass.
- **The operator is not a step.** A hole goes to Joe only when no procedure resolves it.
- **Old code is moved out of the way**, not preserved and not catalogued.

## 4. Where the build stands (2026-12-31)

| Layer | State | What is wrong |
|---|---|---|
| 1 | Chooses on the live field, read-only: 171 candidates of 377 missions, record and check pass | Not wired to a click. Open questions for Joe in section 6 |
| 2 | Code exists | Reads a table under a `## Breadcrumbs` heading in the mission file and refuses without it. All 171 candidates are refused. Contradicts section 2 |
| 3 | Code exists | Same source, same refusal |

A live click today refuses at layer 1.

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

How the 377 files of 2026-12-30 fall under this:

| Count | What the file says | Category |
|---:|---|---|
| 171 | Open, names a benefit | Open |
| 6 | Open, no benefit named | Open; first step is to name the benefit |
| 15 | Open, was excluded by the retired wants test | Open |
| 5 | Status line the old reader did not understand | Open, unless the file says it is done |
| 2 | Draft | Open (reading) |
| 9 | Marked as waiting on Joe | Open (reading): the next hole is a question for Joe |
| 143 | Complete | Closed |
| 12 | Superseded or abandoned; the status line names what replaced it | Closed |
| 12 | "OPEN — parked" (all in futon3c, last touched 2026-09-30) | Unsorted until read; list given to Joe 2026-12-31 |
| 2 | Registry name with no mission file | Not a mission; registry entries to tidy |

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
1. **Count** (read-only): how many of the 171 candidates have a current Hazel-checked
   reading, and what holes those readings give. *Click: unchanged.*
2. **Lean**: layers 2 and 3 take a mission's holes from the reading; a mission with no
   reading, or no typed hole, has that as its next step; layer 1's choice hands down
   to layer 2. Joe sees the change before it is written. *Click: unchanged.*
3. **Build**: layers 2 and 3 read the Hazel-checked store; the table-in-file reader is
   removed. *Click: unchanged, but a read-only run goes through three layers.*
4. **Wire** layer 1 to the click, with Joe's agreement. *Click: chooses a mission,
   plans, attempts one hole, writes three records that check.*
5. **Move the old code out** of the source roots in one commit, with Joe's word.
6. **Correspondence table** for the paper: claim, Lean statement, function, test.
   Layer 1's part exists.

## 6. Not decided (Joe's to settle; one at a time)

- What observation shows that a benefit has been realised.
- Whether the field includes excursions and tickets as well as missions.
- What layer 1's preferred outcome spread should be based on.
- What ties a fitted pattern to particular breadcrumb steps.
- Whether the launcher's gates stay as conditions of clicking.
