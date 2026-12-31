# M-axolotl: verify the War Machine's Clojure, then clojure.core, in Axolotl
**Status:** OPEN — Paused verification queue with open items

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

### WM reachability and decision (2026-12-24)

Freeze the 88 `(ns,name)` identities in Axolotl's
`census/wm-kinds-690954ce7-8699a3c.tsv`. At integrated Axolotl
`4253f43a44ebd16da84f554314c04e5243638c51` and Futon2 source
`690954ce76564e983d567ebfa635fb6181705a6d`, **9/88 are checked** and **79 are
refused**; the whole Futon2 `src` baseline is **706/6,795 checked**. Keep all
88 visible. Report missing baseline keys separately; additions and retirements
require an explicit roster revision.

| Refused rows | Planning classification |
|---:|---|
| 49 | Expected within the existing design direction: 24 pure value/control/collection rows and 25 conditional on faithful JVM numerical semantics, not yet a deployed capability. |
| 30 | Need a new semantic boundary for end-to-end checking: 24 direct/transitive digest interop, 4 filesystem/EDN (including locked mutable state and atomic replacement), 1 JVM printing/UTF-8 array, and 1 host clock/caller thunk. One digest user also needs the array boundary. |

See every row and reason in Axolotl commit `70ef17ebc1f6ca330a45ed7591bf8c8f468c873a`,
`notes/queue-ledger.md` and `notes/wm-kind-reachability.tsv`. **58/88 (9 + 49) is
a conditional planning ceiling for this design direction, not a delivered
count or a new stop target.** Joe's decision: commission the missing semantics
for unconditional 88/88, or explicitly revise the acceptance contract. A proof
conditional on an assumed external contract is useful, but report it separately
from a proved implementation. Meanwhile work the reachable tranche without
silently retiring the blocked identities. Closure is on independently reviewed
`master`: prove every declared `:pre`/`:post` (report missing declarations
separately), test changed lowerings against the real JVM, and admit no new
whole-source defects or checked→refused regressions on the same Futon2 source.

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

**Seeding from live data — revised for row closure (2026-12-24).** The old
seeder ranked first gaps by refused-row frequency (following the first named
callee for `:gap/calls-refused`). This was useful for discovery, not coverage
ranking. Three audited candidates moved diagnostics on 4, 28 and 142 rows
respectively and checked zero new rows. A change gets coverage credit only
when a definition passes the checker and its proof gates, not when it gets
farther before refusal.

1. Keep new `:defect` rows first. Use the latest integrated WM census paired
   with the whole-source census at identical checker and Futon2 pins. The WM
   roster defines the coverage count; whole-source rows can be dependencies
   and are the regression/defect guard.
2. **First new discovery packet: census closure evidence.** Today's `gap` is
   the observed refusal; `gaps` unions it with a static scan. It is neither a
   complete blocker list nor an ordered chain. The checker stops on refusal;
   failures in later typing, lowering, proof, or callees may be invisible.
   The seeder's first-callee walk also drops other dependencies. Do not
   infer zero remaining blockers by subtracting tags. Extend the census (or
   emit a sidecar from the same pinned run) to separate observed blockers,
   static hints and unexamined remainder; retain all known refused-callee
   edges, marking missing dependencies and cycles explicitly. Use focused
   single-row probes to check whether another blocker appears after a
   candidate change. Acceptance for this packet is truthful evidence, not a
   checked gain: fixtures must cover sequential blockers, multiple callees,
   missing/cyclic dependencies, and same statuses on the original roster.
3. For reachable WM rows, build the remaining blocker and dependency set as
   far as the evidence supports. Rank proposed rules by the number of
   **distinct identities predicted to go from refused to checked**, not by
   the number mentioning a changed gap. Prefer a dependency root when it
   yields more predicted closures (or breaks a tie by unblocking named
   callers). A checked callee removes only that dependency: a caller with
   another blocker or unexamined remainder is not a confirmed closure.
   Follow all known relevant edges and re-rank after each integrated batch;
   do not double-count a caller reached from multiple roots. Use first-gap
   frequency only to choose what to investigate, never as projected gain.
4. Before dispatch, record source/checker pins, proposed rule, predicted
   checked identities and count (including explicit zero), what supports
   that forecast, and any unknown or semantic-boundary identities. A zero
   forecast needs a reason: for example, a named prerequisite for specific
   downstream rows, a soundness repair, or diagnostic instrumentation.
   Afterward report actual checked gains by identity at the same source pin,
   misses and newly exposed blockers, diagnostic moves, omissions, defects,
   and regressions separately. Use the mismatch to revise the next forecast.
5. Diagnostic-only work is allowed as labelled discovery/tooling, never as a
   coverage `fix` or credit toward 88. Until independently reviewed seeder
   changes are installed, apply this forecast policy when choosing new work
   or rescoping an existing plan; the already dispatched rework can finish
   under its reviewed gate. If only semantic-boundary rows remain, bring the
   scope decision to Joe, rather than interpreting no moves as WM completion
   or automatically switching to the separate `core` track.

Only current mechanically accepted fixes with an exact independent review
are eligible for an integration batch. Only one `integrate` item runs at a
time, and no `step2` item starts while it runs.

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
`git diff --check`), and that the diff adds at least one test. The WM spec
also compares same-source whole-tree censuses and runs targeted JVM
differentials for changed lowerings. A failure returns the item's gate
output as the next attempt's error. Before promotion, **every** coverage fix
needs a reviewer whose recorded seat differs from the author's, on the exact
commit and current attempt's mechanical receipt. Review the plant, exact
refusal tests and live probes in `gates.md`, and compare forecast with actual
closure. A refused review blocks that fix and routes its findings to rework.

## Integration (the `integrate` item; one at a time)

In `~/worktrees/axolotl/master-ro` on `sa-merge`:

1. Merge only exact candidate commits from the validated integration batch
   (`git merge --no-edit <commit_sha>`), not the current tips of seat branches.
   On conflict in `src/axolotl/antt/*`, resolve by keeping both rules; rerun
   that item's gates 1-2.
2. `bb examples`: 0 differences; EXPECTED set comparison against the previous
   sa-merge: additions only.
3. In clean owned detached checker worktrees at pre-batch master and the
   candidate commit, run both censuses against the same clean detached
   Futon2 source pin:
   `nice -n 19 timeout 590 bb gaps --label futon2-all "$futon2_pin_tree/src"`
   and `... --label wm-kinds "$futon2_pin_tree/src/futon2/aif/kinds"`.
   Compare the results by identity: no checked→refused rows, no new `:defect`
   and no silently omitted WM identities. Report actual gains and diagnostic
   movement separately. A new defect blocks the master update and goes to
   discovery first (reproduce as a single-file fixture).
4. Commit the candidate's two census TSVs with counts. With both refs still
   at the audited pins, fast-forward master to the exact receipt commit.
5. Use the resulting census for the next explicit seed (or the reviewed
   automatic seeder if enabled).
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

## Checkpoint 2026-12-29: queue dispatch stopped (Joe)

Joe, 2026-12-29: "write up a summary of how far it's gotten, a little
retrospective ... include it in the mission as a checkpoint ... then stop the
dispatches in that queue so that we not only free up the seats but preserve
the usage ... we might as well have the build first and then port it to a
verified version later." Written by claude-71, the queue operator since
2026-12-27. Freed seats go to the WM build packets
(`holes/labs/wm-contract/wm-defproject.clj` `:build-list :packets`).

**Stop.** `ppq.py --queue axolotl config target_cores 0` took effect at
2026-12-29 02:56:20Z (the tick held the DB lock for a gate until then; earlier attempts
from 02:39Z got "database is locked"). In flight at the stop: 2 jobs: integrate gc17082ee (record-point ga5a93123 + novelty g7a3e5cbe, codex-83, invoke-1798510162069-79868-1e659851) and the automatic attempt-2 retry of fix g435dd872 posterior/first-refusal (codex-84, invoke-1798512978496-79949-178bc389), which the tick started at 02:56:19Z, one second before the stop. Fix g05fd6e00 (rollout-record/selected-index review retry) passed its gate at the stop and has no review: a review is a new dispatch, so it is left for the resume. Running jobs were not
killed; what lands is gated, reviewed and integrated as usual, and nothing
new is dispatched.

**What the queue was for.** Make each top-level definition of futon2
(the War Machine, then the generic AIF engine under `generic/src`) `checked`
by Axolotl: AnTT-admitted, with a JVM differential, so that the engine the WM
runs on has proved Clojure. One item per refused row: step1 discovery (why
refused, what closes it, a landing plan bound to a census sha), step2 fix,
review by a seat other than the author, then batch integration to Axolotl
master with a fresh census.

**How far it got.** Figures from the census TSVs in
`~/storage/axolotl/census/` (column `status` = `checked`) and from
`~/storage/axolotl` master.

| family | at queue start | at stop |
|---|---|---|
| full Futon2 scan | 699 of 6767 (`futon2-all-aed0b2b23-4798c45.tsv`, 2026-12-23 17:26Z) | 816 of 6898 (`futon2-all-6897bc2fd-58048a6.tsv`) |
| WM kinds | 9 of 88 (`wm-kinds-aed0b2b23-4798c45.tsv`) | 22 of 88 |
| generic engine | 46 of 384 (`futon2-generic-599606f0e-a915e11.tsv`, the first generic census, 2026-12-27 23:50Z) | 84 of 384 (`futon2-generic-6897bc2fd-58048a6.tsv`, sha256 c131f1ea...) |

Denominators move because the Futon2 revision scanned moved (6767 -> 6898
rows). Axolotl master at stop: `ce486795735faf3b57659aaaa5a18d4f275ef9b4`;
75 first-parent commits on master since 2026-12-23 17:00Z
(`git -C ~/storage/axolotl log --first-parent --since=2026-12-23T17:00Z master`).
So the generic engine is 22% checked (84/384); 300 generic rows are not.

**What it cost.** From `~/storage/ppq-queues/axolotl/queue.sqlite` (tables
`items`, `runs`), read-only:

- 278 items: 127 done, 84 split, 59 held, 5 cancelled, 3 running at the time
  of writing (counts read 02:4xZ, before the stop). By kind: step1 discovery 99 (60 split, 37 held, 2 done), step2
  fix 91 (56 done: 49 fix + 7 false-positive; 20 held; 11 split; 2 running;
  2 cancelled), review 50 (48 done: 35 approved, 13 refused; 2 cancelled),
  integrate 21 (19 done, 1 running, 1 cancelled), other 17 (gap groups and
  audits seeded at the start).
- 431 runs, 2026-12-23 17:15Z to 2026-12-29: 380 done, 45 failed, 2 overrun,
  1 cancelled, 3 open. Codex 297 runs, Kimi 134. Seats: codex-83 98, codex-84
  69, codex-85 58, codex-86 33, codex-87 19, codex-88 9, codex-93/94/95 8,
  kimi-8..13 134.
- Tokens are recorded for Codex runs only (291 of 297): 24.2 M input, 1.14 G
  cache-read input, 4.05 M output. Kimi runs record no token figures (tok_in
  0 or empty). Wall time: Codex 148,726 s (41.3 h), Kimi 107,477 s (29.9 h),
  summed over runs, which overlap. Weekly-usage share is not recorded by the
  queue.

**What worked.**
- Discovery split from fix, with the landing plan bound to the census sha the
  seat read (AX-11, AX-12): fixes stopped landing on rows the census no longer
  had.
- Author != reviewer, with the reviewer constructing the bad case; 13 of 48
  reviews refused, and the retries closed most of them.
- Batched integration with one census per batch (AX-16, AX-18), which let fixes
  and merges run at the same time.
- Read-only design discoveries on side seats (AX-13, AX-14, AX-15, AX-17,
  AX-19) before seeding a family of rows.
- Soundness work found by the queue: AX-20/21 found 63 of 896 checked rows
  whose JVM result differed from the model on Long/BigInt; AX-22/23
  (exact-class differential, refl-jvm repairs) and AX-26 (`int?` on a possible
  BigInt refused without fixed-width evidence) followed.

**What did not.**
- Throughput: generic went 46 -> 84 (38 rows) over 232 runs started since
  2026-12-27 23:50Z, about one row per 6 runs (`runs.started_at`); each row
  typically needed step1 + step2 + review + integrate, and many rows
  sit behind shared walls (`:gap/param-types` 8, `:gap/seqs` 6 of the held).
- The Codex model pin: from 2026-12-28 ~18:27Z to 22:18Z (3 h 51 m) every
  Codex job failed in seconds ("The 'gpt-5.6-sol' model is not supported when
  using Codex with a ChatGPT account"). Dispatch was set to 0 and probed hourly
  until Joe changed the default to gpt-6.2-sol; seats codex-89/90/91, pinned to
  5.6, stay disabled.
- The tick gates fixes one at a time and holds the DB lock while it does, so
  adds and config changes queue behind it (minutes to tens of minutes).
- `ppq requeue` on a done fix exits 0 and does nothing; a refused review is
  retried by a step2 under the step1 parent.
- Held at the limit: 59 items. Of these, 6 cite Long/BigInt or overflow
  evidence (the integer wall; Long overflow is a documented deviation, not a
  defect, and the guarantee is partial correctness); 3 are lifecycle WM rows
  held by rule (gc5d3084c, gc72bb9c0, gf13cbce9); the kinds float rows are held
  by rule; the rest are rows whose discovery found no sound change within the
  checker as it is (for example prior-support `:pre` vs `top?`, precision.clj:42
  vs :420; bounded-bit-length overflow), each with its evidence in `items.evidence`.

**Where a later verified port starts.**
- State: Axolotl master `ce486795735f` (AX-26 `int?` merge by codex-78 was
  in flight at stop: check `~/storage/codex-78/AX-26-merge/REPORT.md` and
  master before resuming); census `6897bc2fd-58048a6`; Futon2 pinned at
  `6897bc2fda2190c5469a388bd6c51c87547df7d3` (futon2 main has moved since; the
  WM build will move it further, so the port re-censuses first).
- Queue: `~/storage/ppq-queues/axolotl/queue.sqlite`, spec
  `runtime/9a8498f4711c8cb30993902c5f48d24d6298091a/axolotl_ppq_spec.py`
  (AX-18). Ready step1s left unstarted: g1cb216f9 add-interval, gc315824c
  walk-from-step, g72370b0c ambiguity-from-rollouts (and gecff4e31,
  g303f98c4 whose children ran). Resume with `config target_cores 18`.
- Rules in force: never `spec-seed`; never seed broad step1 groups; reviewer
  differs from every author seat; never requeue a review with `--why`; stop
  when the same wall repeats; hold the kinds float and lifecycle rows; Long
  overflow is a deviation, not a defect; skip rows needing `int?` on a
  possible BigInt (AX-26) unless fixed-width evidence exists; on a Codex model
  error set target_cores 0.
- Operator record: `~/storage/c67/axolotl-ppq-operator-log.md` (STATUS line
  and dated entries) and `~/storage/c67/axolotl-ppq-operator-handoff.md`.

### Checkpoint addendum, 2026-12-29 03:1xZ: the two in-flight jobs landed

- Integrate gc17082ee (codex-83) fast-forwarded master to `7a4f5713a1c85c307bcbac37c299d1ad431a9913`, merging record-point (ga5a93123) and novelty (g7a3e5cbe). Census at Futon2 c9d7c7ff4: full 816/6898, WM 22/88, generic 86/384 (from 84), zero regressions or defects. Files `futon2-*-c9d7c7ff4-17b5a71.tsv`. Receipt: `~/storage/codex-83/gc17082ee/gates.md`.
- Fix g435dd872 attempt 2 (codex-84, first-refusal posterior.clj:41) returned outcome fix, commit `4f4785ad542064be42c046e4ee23701f885e68e1` on base ce4867957; its probe rose 4 to 5 checked of 16. It is not reviewed; like g05fd6e00 it waits for a resumed queue.
- No job is now running in the queue. The resume point is master 7a4f5713a and the c9d7c7ff4-17b5a71 census.

### Checkpoint addendum, 2026-12-29: AX-26 merged (int? on possible BigInt refused)

- AX-26 (author codex-80; reviews codex-79 on AX-26 and AX-26c; merge codex-78) merged to master `fc627c3efcc6518aadeac0fdf92f2222af6db12e`. It refuses `int?` and fixed-width operations on values that may be BigInt, where the JVM and the model disagree.
- Census at Futon2 c9d7c7ff4, files `futon2-*-c9d7c7ff4-2c5885b.tsv`: full 816→813/6898, WM 22/88, generic 86→79/384. Ten rows moved checked→refused: eight `:gap/int-class`, and `transcendental.clj:61 signed-power-of-two` and `:126 rounding-unit` as `:gap/calls-refused`, which refuse only through `power-of-two`. 0 refused→checked, 0 defects, 0 roster omissions. These rows were checked unsoundly before; the lower count is the true one.
- Not started: a fixed-width rule for `quot`/`mod` results, which would recover `power-of-two`, its two callers and `depth-gcd`.
- The resume point is now master fc627c3 and the c9d7c7ff4-2c5885b census. Report: `~/storage/codex-78/AX-26-merge/REPORT.md`.

## Campaign summary to date (2026-12-29, claude-71, at Joe's request)

The whole campaign, 2026-12-19 to the stop. Sources: `git -C ~/storage/axolotl log master`,
the census TSVs in `~/storage/axolotl/census/`, and `queue.sqlite` (read-only).

**Phases.**
- 2026-12-19 to 12-22: Axolotl v0 (first commit `30c7f1b`, 12-20 00:28Z), AnTT back end,
  Codex seats with Claude review; core track to 16/550 clojure.core rows; paused for budget.
- 2026-12-23 to 12-27: ppq queue on Kimi seats (kimi-8..13), then Codex queue seats;
  claude-71 took over as operator on 12-27; generic-engine census added 12-27 23:50Z.
- 2026-12-28: busiest day (194 of 432 runs); generic 47 -> 80. Codex outage 18:27Z-22:18Z
  (gpt-5.6-sol refused) until Joe moved the default to gpt-6.2-sol.
- 2026-12-29 02:56Z: dispatch stopped (Joe); in-flight jobs landed; AX-26 merged at 03:33Z.

**Where the counts went** (status `checked`):

| family | queue start | peak | now (`c9d7c7ff4-2c5885b`) |
|---|---|---|---|
| full Futon2 | 699/6767 | 816/6898 | 813/6898 |
| WM kinds | 9/88 | 22/88 (from 12-28 03:52Z) | 22/88 |
| generic engine | 46/384 | 86/384 | 79/384 |

The fall from the peak is AX-26: ten rows that had been checked although the JVM and the
model disagree on `int?` for a possible BigInt. The current numbers are the sound ones.

**Volume.** Axolotl master: 659 commits, 453 first-parent, now `fc627c3`. Queue: 278 items
(130 done, 84 split, 59 held, 5 cancelled); 432 runs on 18 seats, 72.7 h summed wall time
(runs overlap); 51 fixes and 11 false-positives found; 48 reviews (35 approved, 13 refused);
20 integrations, each with a fresh census and zero regressions.

**Assessment.**
- The pipeline (discovery, fix, independent review, batched integration with a census
  bound to each plan) produced no regressions and caught real defects; its reviews refused
  27% of fixes.
- It was slow per row: about one checked row per 6 runs on the generic engine, because
  each row needs four jobs and many share walls.
- WM kinds stopped at 22/88. Of the 66 refused, most need either faithful JVM numerics
  (Long/BigInt, floats) or a new boundary for interop (digests, filesystem/EDN, printing,
  clock), which the 2026-12-24 table already put outside the current design (planning
  ceiling 58/88).
- The soundness side lane (AX-20..26) is the part most worth keeping: it found 63 of 896
  checked rows whose JVM result differed from the model, added an exact-class differential,
  and made the checker refuse the `int?` case. It lowered the counts and made them true.
- Joe's decision stands: build the WM in plain Clojure first, port to a verified version
  later. The resume point, rules and open items are in the checkpoint above.
