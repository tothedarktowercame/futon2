# M-axolotl: verify the War Machine's Clojure, then clojure.core, in Axolotl

Owner: Joe. Written by claude-68 on 2026-12-22 so that Kimi seats can run the
queue without a Claude reviewer. Requisition line for every packet:

    Requisition: M-axolotl — <one-line purpose of the item>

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
   primitives against `Eval.antt` on the JVM. Track: `notes/core-survey.md`;
   openai-25 holds `core-2` in worktree `~/worktrees/axolotl/core-1`.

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

## The queue

Items are generated from live data, not from a prepared list.

**Item 0 (once, first): integrate sa-merge into master.** In master-ro at
`sa-merge`: run the gates of "Integration" below. If they pass and master is
an ancestor of sa-merge, fast-forward master (`git -C ~/storage/axolotl merge
--ff-only sa-merge` only if `git -C ~/storage/axolotl status --short` is empty;
otherwise report and stop). Also fix the four stale assertions in
`axolotl.core-test/gaps-census-classifies-definitions` (status note): for
each, confirm the new value is right by reading the row's detail, then update
the expectation.

**Picking the next item (WM track).**
1. Run the wm-kinds census from master-ro at the current `sa-merge`
   (command under Integration).
2. Take the first gap with the most refused rows. Among its rows, pick three
   definitions; read them in futon2 source.
3. Write a Step-1 packet (discovery only): the cause with file:line in
   `src/axolotl/`, how many wm-kinds and futon2 rows share it, and a JVM table
   if semantics are involved. Then a Step-2 packet (implementation). Never
   both in one packet.
4. If the leading gap is `:gap/calls-refused`, follow the callee: the item is
   the callee's own first gap.

**Core track.** After core-2 reports (openai-25), continue in
`notes/core-survey.md` order: checked core definitions, then the equation
"core's definition = built-in" for each, smallest primitive set first.

**Backlog** (status note, "Backlog"): take items from there when the WM track
has none that move a wm-kinds row.

## One item, from start to finish

- One seat, one item, one branch: `git -C ~/storage/axolotl worktree add -b
  <item> ~/worktrees/axolotl/<item> sa-merge`. Never work in
  `~/storage/axolotl` or in another seat's worktree.
- Packet text: `notes/fixtures-2026-12-22/rules-v2.md` applies in full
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
- Commit explicit paths only. Report: commit shas, each gate's command and its
  last two lines, the live rows that changed.

## Integration (one seat at a time; per batch of items)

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
5. Append to `notes/status-2026-12-22.md` (or a new dated status note): counts,
   items merged, defects open.

## Stop and escalate

- Same error after two different fixes: stop, report the exact error.
- A rule that only works with a name list, a prepared input, or by refusing
  the live rows the item was for: stop; that is the finding.
- `Eval.antt` disagrees with the JVM on a case already admitted: stop, report
  the case; it is a soundness defect, ahead of everything else.
- Machine: never more than `-j 2` per seat; if `uptime` load exceeds the core
  count, wait.

## History

- 2026-12-19 project started (Joe); 2026-12-20 dispatch to Codex seats with
  Claude review; 2026-12-22 paused for budget (status note), core track
  started with openai-25, this mission written for Kimi seats.
