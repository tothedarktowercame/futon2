# M-axolotl: verify the War Machine's Clojure, then clojure.core, in Axolotl

Owner: Joe. Written by claude-68 on 2026-12-22 so that Kimi seats can run the
queue without a Claude reviewer; dispatch moved to ppq the same day (claude-44,
"The queue runs in ppq"). Requisition line for every item:

    Requisition: M-axolotl — <item id>: <one-line purpose of the item>

## What Axolotl is

A verified subset of Clojure. A Clojure `defn` is read, typed and translated
to AnTT (Rattle's proof checker): the twin (an AnTT definition) is proved
equal to what Axolotl's evaluator `eval2` (`antt-lib/Eval.antt`) computes on
the quoted source, and `:pre`/`:post` become proof obligations. Anything the
checker cannot prove it must refuse with a gap id (`:gap/...`). Twins are
also sampled against the real Clojure function on the JVM.

- Repo: `~/storage/axolotl` (local git; not in `~/code`). The shared checkout
  there is on `master`; do not work in it.
- Integration branch: `sa-merge`, checked out at `~/worktrees/axolotl/master-ro`.
- AnTT: `~/storage/rattle/rattle/build/cargo/release/antt` (not on PATH).
  Always `-j 2`, always under `nice -n 19`.
- Read first: `notes/status-2026-12-22.md` (state, defects, backlog, split,
  order of work), `notes/core-survey.md` (core track),
  `notes/fixtures-2026-12-22/rules-v2.md` (packet rules).
- `src/axolotl/antt.clj` is split into `src/axolotl/antt/NN_*.clj`, one
  namespace loaded in order. Lint with `bb lint`, never clj-kondo on one file.

## Goal and order (Joe, 2026-12-22)

1. **War Machine coverage, then "it does what it says".** Raise the number of
   checked definitions in futon2, wm-kinds first (`futon2/src/futon2/aif/kinds`,
   8/87 at `7fde16e`; all futon2: 720/7022). Then prove the WM functions' own
   `:pre`/`:post` contracts, not only twin agreement.
2. **clojure.core relative to the JVM.** Prove core.clj's definitions equal to
   Axolotl's built-ins over a small list of Java primitives; test those
   primitives against `Eval.antt` on the JVM. Track: `notes/core-survey.md`.
   core-survey..core-6 (openai-25, worktree `~/worktrees/axolotl/core-1`) are
   merged in sa-merge at `a8b5427`: 16/550 core rows checked, 0 defects, 24
   equations admitted; `instance?` is a 13-class TypeTag table gated by a
   338-cell JVM differential test. The core track is paused at core-7 (below).

## What AnTT checks, and what it does not

AnTT checks every proof it is given. It does NOT check these, which a Claude
reviewer checked until now. Each is made a gate below; none may be skipped.

1. **Refusing instead of proving.** A refusal with a gap id is always
   "green". Every new refusal must be the exact shape the item is about, with
   an exact test of its message, and the item must say how many live futon2
   rows it refuses.
2. **Name lists.** A rule keyed on a function's name (a whitelist, a per-name
   special case) is a façade (`~/code/CLAUDE.md`, "Live means live"). Rules
   are keyed on type, operator, encoding or shape.
3. **Accepted then failed.** The checker accepts a definition and AnTT then
   rejects its agreement, or the twin disagrees with the JVM. Only the census
   finds these across futon2 (rows whose gap column starts `:defect`).
4. **The evaluator against the JVM.** `Eval.antt` is our definition of
   Clojure; AnTT cannot tell whether it matches the JVM. Every new or changed
   evaluator case needs a JVM differential test (`test/axolotl/refl_jvm_test.clj`
   style: evaluate, print back as Clojure, `eval` on the JVM, compare) and a
   Step-1 JVM table of its edge cases (nil, empty, negative, overflow, mixed
   numeric types, strings with non-BMP characters).
5. **Unproved shortcuts in the library.** No `grind` applied to `eval2` itself
   (it unfolds the whole evaluator); unfold with the existing step lemmas. No
   new axioms or holes (`extra-axioms` must stay 0).
6. **Downgrades hidden by `--update`.** `bb examples --update` rewrites
   `examples/EXPECTED.tsv`; compare it as a set against the base.

## The queue runs in ppq (claude-44, 2026-12-22, at Joe's request)

Dispatch, retries, seats and the record of every run go through ppq, the
work queue that runs the PaperPrinter repairs (`~/code/futon3c/scripts/ppq.py`).
Nobody bells a seat by hand. Each item is one bell to a fresh Kimi session
whose prompt starts with its requisition line:

    Requisition: M-axolotl — <item id>: <one-line purpose of the item>

**The queue.** `ppq.py --queue axolotl …` with `kind spec`: the prompts and
gates are in futon2 (see "The queue's spec lives here"); ppq keeps the state in
`~/storage/ppq-queues/axolotl/queue.sqlite`, item work directories in
`~/storage/ppq-queues/axolotl/items/<id>/`. Config: `kind spec`,
`cores_per_item 2` (AnTT runs `-j 2`), `target_cores` = 2 × the number of Kimi
seats wanted, `mint kimi` when short of seats. ppq's load gate (`max_load`,
26 on Zone) holds dispatch while the box is full. A usage-limit failure marks
Kimi exhausted for an hour and puts the item back without counting an attempt;
two real failures hold the item for a person. The ppq timer ticks every queue
once a minute (`ppq-tick.service`, one `ExecStart` line per queue).

**Item kinds** (the item's `gap_kind`). One aspect per item, as in the
packet rules; discovery and implementation are never one item.

| Kind | What the seat does | It returns (`PPQ_RESULT:`) |
|---|---|---|
| `integrate` | the Integration procedure below, once per batch | `fix` (master sha) or `held` |
| `step1` | discovery for one gap: cause with file:line in `src/axolotl/`, rows sharing it, JVM table if semantics are involved; writes `step2.md` in its item directory | `split` with one child, the `step2` item whose selector is `step2.md`; or `false-positive` / `held` |
| `step2` | implements its parent's `step2.md` on its own branch, clears the item gates | `fix` (branch, sha) |
| `defect` | an accepted-then-failed census row: Step 1 reproduces it as a single-file fixture; its `step2` child fixes it by rule or exact refusal | as `step1` |
| `core` | the next item in `notes/core-survey.md` order | as `step1` |

**Seeding from live data.** Items are generated from the latest census, not
from a prepared list. After each integration, the seeder reads the new
wm-kinds census in `master-ro/census/`:
1. every new `:defect` row becomes a `defect` item, ranked first;
2. each first gap, ranked by refused rows, becomes one `step1` item unless an
   open item already covers it; for `:gap/calls-refused`, the item is the
   callee's own first gap;
3. when no WM gap moves a wm-kinds row: `core` items in survey order, then
   the status note's Backlog.
An `integrate` item is added when three `step2` fixes are done, or when none
is ready and at least one is done. Only one `integrate` item runs at a time,
and no `step2` item starts while it runs.

**Item 0 (once, first): integrate sa-merge into master.** It is the
first `integrate` item. In master-ro at `sa-merge`: run the gates of
"Integration" below. If they pass and master is an ancestor of sa-merge,
fast-forward master (`git -C ~/storage/axolotl merge
--ff-only sa-merge` only if `git -C ~/storage/axolotl status --short` is empty;
otherwise report and stop). Also fix the stale expectations listed in the status note: four
assertions in `gaps-census-classifies-definitions`, and the tests
`census-requires-antt-admission` (`require!` is now checked),
`type-tests-unfold-only-what-they-use` (4 vs 6 obligations) and
`structural-and-type-refusals-name-their-gap` (3 of 4 fail at `cff73d7`).
For each, confirm the new value is right by reading the row's detail or the
emitted output, then update the expectation.

**First `core` item: core-7 (step1, discovery only).** Since core-6 every
refused core root shows its real gap; most stop at a JVM `.` call (`RT.seq`,
`RT.first`, `RT.next`, `RT.nth`) or at a call chain into one (`second`,
`every?`). Survey the JVM side of `seq`/`first`/`next`/`rest` for the values
`Eval.antt` represents: for each core definition, its exact host call
(owner, member, overload) with core.clj line; a JVM table of results on one
sample of every value kind (nil, vector, list, set, map, string, lazy seq if
represented); and, for each, whether an existing `Eval.antt` operation
(`eseq`, `efirst`, `enext`, `erest`) agrees on every sample. Write it as a
new section in `notes/core-survey.md` and a `step2.md` proposing ONE rule:
lower a host call to an evaluator operation only with a table entry carrying
its JVM evidence and a differential test (the core-4 `instance?` pattern).
Count, from the core census, which rows the rule would reach. Follow-ups
recorded in the status note, not part of core-7: `resolve-fn-self` in
lang.clj is a second walk over binding forms; JVM overflow for `inc`/`dec`;
`let`/`fn` as syntax.

## One item, from start to finish

- One seat, one item, one branch: `git -C ~/storage/axolotl worktree add -b
  <item> ~/worktrees/axolotl/<item> sa-merge`. Never work in
  `~/storage/axolotl` or in another seat's worktree.
- The prompt includes `notes/fixtures-2026-12-22/rules-v2.md` in full
  (targeted tests only, stop rule, no `git stash` / `add -A` / `commit -a` /
  `checkout --`, do not kill processes you did not start).
- **Item gates (all, before commit):**
  1. `bb check --antt examples/<item>.axl`: 0 open, 0 failed, 0 extra-axioms,
     every twin agrees. The example copies at least one live futon2
     definition verbatim (cite file:line at futon2's revision) where one exists.
  2. Exact tests for every new rule and every new refusal message.
  3. Plant: break the new rule in a /tmp copy of the file, show the new test
     fails, restore, `cmp` against your saved copy.
  4. If `antt-lib/` changed: `antt check -j 2 antt-lib`, 0 rejected; a JVM
     differential test per new evaluator case; grep your diff for `grind` on
     `eval2`.
  5. `git diff <base> -- src | grep '^+'` shows no futon2 function names as
     string or symbol literals in a rule.
  6. `bb examples`; then compare `examples/EXPECTED.tsv` with the base as sets
     (`comm -23 <(sort base) <(sort new)` must be empty: no removed or changed
     rows).
  7. Single-file probes (`bb gaps --label probe FILE`, delete the TSV): three
     live futon2 definitions whose gap sets should change, before/after; none
     may become `:defect`.
  8. `bb lint` 0/0; `emacs --batch -l ~/code/futon4/dev/check-parens.el <changed .clj>`;
     `git diff --check`.
- Commit explicit paths only. Write `gates.md` in the item directory: commit
  shas, each gate's command and its last two lines, the live rows that
  changed, and the plant's `cmp` line.

**What ppq checks itself before it accepts a `fix`.** A seat's report is not
the acceptance. ppq reruns the mechanical gates on the branch: gate 1
(`bb check --antt` on the item's examples: 0 open, 0 failed, 0
extra-axioms), gate 5 (no futon2 names as literals in added rule lines),
gate 6 (EXPECTED set comparison: additions only), gate 8 (`bb lint` 0/0,
`git diff --check`), and that the diff adds at least one test. A failure
returns the item with the gate's output as the next attempt's error. Gates 2,
3 and 7 (exact tests, plant, probes) need judgement; ppq requires their
evidence in `gates.md`, and every fifth `fix` (ppq's `REVIEW_EVERY`) gets a
review item for a different Kimi seat: is the plant the bug the rule is for,
do the tests pin the refusal message exactly, do the probes cite live futon2
definitions. A refused review sends the fix back as a new attempt.

## Integration (the `integrate` item; one at a time)

In `~/worktrees/axolotl/master-ro` on `sa-merge`:

1. Merge each finished item branch (`git merge --no-edit <item>`). On conflict
   in `src/axolotl/antt/*`, resolve by keeping both rules; rerun that item's
   gates 1-2.
2. `bb examples`: 0 differences; EXPECTED set comparison against the previous
   sa-merge: additions only.
3. Census, about 40 s each:
   `nice -n 19 timeout 590 bb gaps --label futon2-all /home/joe/code/futon2/src`
   and `... --label wm-kinds /home/joe/code/futon2/src/futon2/aif/kinds`.
   Compare with the previous census TSV in `census/`:
   - no row checked → refused;
   - no new `:defect` row (`awk -F'\t' '$6 ~ /^:defect/'`). A new defect blocks
     the master update: make it the next item (Step 1: reproduce it as a
     single-file fixture; Step 2: fix by rule or exact refusal).
4. Commit the two census TSVs with the counts in the message, then update
   master as in Item 0.
5. The seeder runs on the new census (above).
6. Append to `notes/status-2026-12-22.md` (or a new dated status note): counts,
   items merged, defects open.

## Stop and escalate

A seat that stops returns `held` with the exact error as its evidence; ppq
holds the item and does not retry it. Held items are for Joe (or a seat he
names) to read.

- Same error after two different fixes: stop, report the exact error.
- A rule that only works with a name list, a prepared input, or by refusing
  the live rows the item was for: stop; that is the finding.
- `Eval.antt` disagrees with the JVM on a case already admitted: stop, report
  the case; it is a soundness defect, ahead of everything else.
- Machine: never more than `-j 2` per seat; if `uptime` load exceeds the core
  count, wait.

## The queue's spec lives here, in futon2

ppq runs the queue machinery (seats, minting, load gate, usage-limit backoff,
two-attempt hold, run records). Since futon3c `9d07e6418` it also runs
queues whose rules live in the repository that owns the work (`kind spec`):
it reads one Python file, afresh on every tick. For Axolotl that file is
`futon2/scripts/axolotl_ppq_spec.py`. It provides:
1. `prompt(item, attempt, cores, last_error, workdir)`: the bell for each
   item kind above, built from this mission's sections and `rules-v2.md`,
   with the requisition line first. A `step1` returns `split` with one child
   `{"form": …, "kind": "step2", "selector": "<workdir>/step2.md"}`.
2. `accept(item, result, workdir)`: the mechanical gates of "What ppq checks
   itself", run on the returned branch; each with a planted bad case (a
   branch that fails it) in its test.
3. `dispatchable(ready, running)`: one `integrate` at a time, and no `step2`
   while it runs.
4. `seed(add, items)`: census → items, as in "Seeding from live data";
   `ppq.py --queue axolotl spec-seed` calls it.
Then: `ppq.py --queue axolotl config kind spec`, `config spec
/home/joe/code/futon2/scripts/axolotl_ppq_spec.py`, `seat add` the Kimi seats
(or `target … --mint kimi`), and one `ExecStart` line in `ppq-tick.service`.
Until the spec exists, items are not dispatched. `integration_worktree` stays
unset: integration is its own item, never an automatic merge.

## History

- 2026-12-19 project started (Joe); 2026-12-20 dispatch to Codex seats with
  Claude review; 2026-12-22 paused for budget (status note), core track
  started with openai-25, this mission written for Kimi seats.
- 2026-12-22 (later): dispatch moved to ppq, one Kimi requisition per item
  (Joe to claude-44); ppq reads the queue's spec from futon2 ("The queue's spec
  lives here").
- 2026-12-23: queue started (claude-72, Joe: "get that up and running"). `config kind spec`, `spec` = this repo's `scripts/axolotl_ppq_spec.py` (36 spec tests pass), `spec-seed` from the census gave 14 items (one integrate, 13 gap types); seats kimi-10 and kimi-11, `target 4` at 2 cores per item, mint off; `--queue axolotl tick` added to `ppq-tick.service`. First tick dispatched the integrate item and `:gap/param-types`.
