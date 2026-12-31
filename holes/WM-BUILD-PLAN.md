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
| Benefit | What doing the mission is for. A mission naming none is not a candidate; a mission whose benefit is already realised is not a candidate | Benefit links in the store graph; the Hazel benefit form | Outside the machine |
| Hole | What the reading finds still to be done: untyped, typed or filled | The Hazel-checked reading of the mission, pinned to the mission's content hash (`~/storage/ppq-queues/prose-to-hole`) | A reading seat; Hazel checks it |
| Breadcrumb | One step of typing a hole, from an informal statement to a clear statement of what is to be built by VERIFY | Hazel (reading: beside the mission's reading, not in the mission file) | Layer 2, judged by a seat that did not propose it |
| Cascade | Fitted patterns that explain the plan. It grows beside the breadcrumbs; neither is derived from the other | The run record | Layer 2 |
| Giraffe ranking | What Joe thinks is important. Information the choice reads, not an order it follows | Giraffe's published run | Giraffe |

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
  check, or a mission that names no benefit. Every refusal is listed here with the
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

## 4a. What layer 1 processes today (377 mission files, counted 2026-12-30)

Source: the read-only field run recorded in `~/storage/c77/p6-result.md` and
`~/storage/c77/unread-17.md`; rule in `src/futon2/aif/wm/mission_files.clj`.

| Count | What the file says | What the machine does | Right or wrong |
|---:|---|---|---|
| 171 | Open, names a benefit | Candidate: layer 1 can choose it | Right |
| 143 | Status says complete | Nothing to do | Right |
| 24 | Status says parked, archived, superseded, deferred, frozen or abandoned | Left alone | Right, if the status lines are current |
| 9 | Marked as waiting on Joe | Left alone | Right, if the marks are current |
| 2 | Status says draft | Left alone | Right |
| 2 | Named in the registry, no mission file | Nothing to read | Registry entries to tidy |
| 6 | Open, no benefit named | Not a candidate until a benefit is named, outside the machine | Right by Joe's ruling of 2026-12-30. The six: M-arxana-demos, M-joe-reflection, M-latex-wysiwyg, one more listed in the run record, M-mission-apparatus, M-mission-bookkeeping |
| 15 | Open, but the file has no unchecked box and no "completion criteria" style heading | Excluded | **Wrong.** This is the retired wants test, rebuilt in the new field reader. To remove |
| 5 | Status line the reader does not understand (for example "NOTED", "STUB", or no status line) | Excluded | **Wrong.** A reader defect. To fix |

So 20 open missions are wrongly kept out, 6 wait for a benefit to be named, and the
other 180 non-candidates are finished, parked, draft, waiting on Joe or have no file.
The same wants test also sits inside the admission of the 171: it will be removed for
all of them, and the count re-run.

## 5. Order of work

Each step ends with what a live click would then do.

0. **Field reader**: remove the wants test and read the five status lines; re-run the
   count in section 4a. *Click: unchanged.*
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
