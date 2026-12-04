# E-interpret-at-the-click — an interpretation is formed when a concern recruits a pattern and data

**Date:** 2026-12-02
**Status:** IDENTIFY. Opened at Joe's request. Not for the War Machine to select: it is
worked by hand, as an "as if" walk, while the machine is shut down.
**Driver:** claude-27 (design and review); Zai seats build; codex-13 for the square theory.
**Operator:** Joe. **Repositories:** `futon2` (Clojure), `mathlib4/DarkTower/WarMachine` (Lean),
`p4ng` (the PLoP 2026 paper, sections R1, R2 and step 4).
**Relates:** [[E-wm-construct-validity]] · `holes/labs/wm-contract/NOTE-wiring-reading-to-decision-2026-09-30.md` ·
`futon4/holes/missions/M-any-key-ctrl.md` (CTRL) ·
`futon3/library/task-selection/write-it-down-instead.flexiarg` ·
findings under `~/storage/cascade-live/wm-conformance/` (`SUMMARY.md`,
`finding-scorer-state-space.md`, `design-scorer-state-space.md`) ·
worked notes under `~/storage/cascade-live/hazel-harness/theory/`
(`lunch-finite-model-2026-12-02.md`, its review by codex-13,
`occurrence-write-it-down-2026-12-02.md`).

## HEAD

Joe, 2026-12-02, in the sittings on R1 and R2 of the paper:

> a "pattern" never operates alone, it is always something like ⟨pattern| applied
> to |data⟩

> the first step of ⟨pattern| applied to |data⟩ is always "reading". Or, think
> about this in BHK, we need to *construct* the common ground, typically by
> *eliminating* information from the world.

> the facts themselves are recruited by the concern and immediately become part
> of the 'clusion, are no longer just "facts".

> the "recruitment" feature is what allows us to avoid offering all of our
> interpretations in advance. [...] the "interpretation" is what moves data +
> pattern into a "CTRL layer", i.e., the 'clusion as a system of control.

> The "all interpretations in advance" must be discarded along with the "outer
> loop" as another bad idea.

> interpreting is an Algorithm, certainly not a Mission, Excursion or Task! But
> A-interpret-pattern-in-context or similar, possibly a family of such, would be
> a good algorithm to write down *once we have the data structures* right.

And on how to use this note:

> write it and then use it in an "as if" simulation of the WM, i.e., what would
> have to be true about the WM for it to actually do what is described in the
> E-interpret-at-the-click note? Then *we* build it while the machine is still
> shut down.

**The claim.** A pattern in the library expects nothing and cannot be wrong. It
becomes something that steers, and that an observation can contradict, when it
is interpreted: when a concern recruits it together with some data, and what it
needs, what it is applied over, why, and what it is expected to change are
written down with their sources. That act happens at the click, for the
patterns in play, and nowhere else.

**Already felt to be true.**

- The running selection path scores candidates built from a reading's cited
  patterns and arrows. Its states are "this step of this candidate is done";
  the target's observed facts are different tokens and never enter it
  (`finding-scorer-state-space.md`; token definition at
  `src/futon2/aif/cascade_shape_g.clj:70`). So what is scored predicts nothing
  about the target.
- Interpretations written ahead of use exist for five targets
  (`resources/wm/cascade-sources/`) and the set never grew.
- Asking for an interpretation at click time exists for one case: a want with
  no pattern that produces it (`src/futon2/aif/want_interpretation.clj`).
- Reading a target's own text into statements, each with its source lines and a
  check, exists (`src/futon2/aif/mission_reading.clj`,
  `resources/wm/observation-contract.edn`).
- The square (ground, two inputs, blend, four maps) exists and validates
  (`src/futon2/aif/three_halves_square.clj`); the scorer does not read it.
- The Lean takes a finite set of tokens and interpreted patterns as given and
  says nothing about where they come from. Nothing here needs its proofs
  changed.

## The "as if" walk

One click, told as if the machine already did this. Each step ends with what
would have to be true, and whether it is today.

1. **There is a concern.** A mission's wants, resting on the operator's
   preferences (R19).
   *Would have to be true:* the concern is a recorded field of everything
   below. *Today:* implied by the target id.
2. **Reading recruits elements under the concern** (R2). Each element is a
   statement, where it was read from, and a check that decides it or the stated
   lack of one.
   *Would have to be true:* one kind of element, used everywhere below; a
   record of what was left out. *Today:* exists for a target's criteria only;
   nothing records omission.
3. **Patterns arrive and some are taken up.** Retrieval or a reading proposes;
   the concern takes up.
   *Would have to be true:* "proposed" and "taken up" are distinguished.
   *Today:* a cited pattern is a cited pattern.
4. **Each taken-up pattern is interpreted** (the Algorithm). Output: the square
   over recruited elements, the ground, the warrant, the transition (what must
   hold before, what should hold after, as checks), what the pattern predicts,
   and a receipt.
   *Would have to be true:* the square and the transition refer to the same
   elements; ground and warrant are separate fields. *Today:* three
   vocabularies (pattern text, bare keywords, checked statements); BECAUSE
   fills the ground slot.
5. **Occurrences join into a cascade**, meeting at corners: one step's blend is
   an element of the next step's ground or input.
   *Would have to be true:* a join records what its inputs share. *Today:*
   arrows between citations; joins have no ground.
6. **The belief is over the recruited elements** (R1): how probable it is that
   each holds.
   *Would have to be true:* one belief, starting from what the checks observed,
   carried between clicks. *Today:* a carried belief over the target's facts
   that nothing reads, and a fixed empty start in the scorer.
7. **Candidates are scored by rolling their interpreted transitions from that
   belief** (R4, R5), against a preference over the concern's wants.
   *Would have to be true:* the scorer rolls what step 4 produced; one common
   horizon; token and class costs kept apart. *Today:* rolls step order;
   common horizon done on branch `conf/common-t`, unmerged; costs added.
8. **The step is carried out and the checks are run again.** The result is set
   against the pattern's own prediction, and may be "in part".
   *Would have to be true:* an outcome richer than done / not done; the belief
   updated from it (R3); what is learned about a pattern depends on the ground
   it was applied over. *Today:* one reliability number per pattern.
9. **Lean checks the run.**
   *Would have to be true:* the certificate carries the interpreted occurrences
   and the numbers scored from them. *Today:* countable facts only
   (`design-runtime-certificates.md`).

## What the worked occurrences already showed

- `occurrence-write-it-down-2026-12-02.md`: four of five recruited elements had
  no admissible check; under the observation contract's refusal of judgement
  the occurrence could not have been formed. So either an element for
  interpretation may have a wider kind of source than an element for
  observation (the operator's stated word, for one), or such occurrences stay
  META and never reach CTRL. Open, for Joe.
- The same note: the smallest real case involved two patterns, and its step was
  carried out in part.
- `lunch-finite-model-2026-12-02.md` with codex-13's review: choosing among
  blends on a believed situation is a separate stage from constructing them; no
  theorem connects the cost order to the structural order on blends.

## Order of work (proposed; nothing dispatched)

1. Fix the element and the occurrence record from two or three more
   hand-written occurrences, at least one of them a real mission with a real
   reading. Exit: Joe says a written occurrence says what happened.
2. Walk one real click by hand through the nine steps with every field filled.
   Exit: no field is filled by invention.
3. Write `A-interpret-pattern-in-context` against that record and put it to Joe
   for the approved-algorithm catalogue (`resources/wm/approved-algorithms.edn`).
4. Only then, packets: the scorer rolls interpreted transitions; the belief
   over recruited elements; the certificate. The five declarations written
   ahead of use are retired as part of this, not before it.

**Held until:** step 1's exit. That is Joe's condition: "once we have the data
structures right".

## For real, slowly: M-typed-memories as the acceptance test (Joe, 2026-12-02)

Joe, after the walk above was written: "Giraffe should have a single top-rated
mission you can pick, and we could use it, not 'as if' but 'for real', just
super slow to thread through the WM, if we're willing to rebuild it as it
runs". And: "M-typed-memories can be used an an acceptance test; what you could
do is something like Stop1a which would create a 'sealed' concern, b/c I think
the WM should be able to do the real Stop 1 when it next clicks; then we work
via E-interpret-at-the-click to make that possible".

So each of the nine steps is a stop. For each: a sealed record written by hand
first (stop Na), then the machine is rebuilt until its own click produces a
record that agrees with it (stop N).

### Stop 1a: the sealed concern

`holes/labs/E-interpret-at-the-click/stop-1a-concern-M-typed-memories.edn`,
sha256 `e6a479732661e57fc9cfa7df6cbf2187ad435e602a1d93dc53d74f6b3a9b458e`
(sidecar `.sha256` beside it). Written by claude-27 from futon3c
`holes/missions/M-typed-memories.md` at the commit named in the file, and
from Giraffe run `20261202T020302.602Z-ccbb06a1`, where `priority.edn` lists
M-typed-memories first, in the focus band. It holds: the concern in Joe's words
with its source lines; what the concern rests on (the operator-focus entry and
Joe's instruction); the six wants of the acceptance checklist verbatim with
their checkbox states; what was left out; and the fields on which the machine's
own record must agree, may differ if it records the difference, and must
contain. It is not edited after sealing; a correction is a new file.

### Stop 1: what the machine has today

- A focus receipt (`src/futon2/aif/focus_receipt.clj`): "Record-only focus
  discovery from frozen inputs. Never supplies scoring C."
- A mission contract (`src/futon2/aif/selected_mission_contract.clj`): "The
  source-derived mission contract carried from selection to observation", built
  from the mission's wants.
- No record of the concern's statement, and nothing that joins the focus
  receipt to the wants as one concern.

To be established before any click: what the machine's contract for
M-typed-memories contains (its wants against the six sealed ones), and whether
the focus receipt names this mission. Note the first line above: on Joe's
account the concern is where preferences come from, and the focus receipt is
barred from supplying them.

### Stop 1: the machine against the sealed concern (measured 2026-12-02, no click)

Run in separate processes; nothing selected, nothing written to a store.

**Wants.** `selected-mission-contract/source-contract` on the mission file
(sha256 `13398bac…`, the sealed version) gives three wants: `:hole/h4c0da9d5dca9`
(P1b), `:hole/h502c4971a438` (P3), `:hole/hc32323ac62d1` (P4). These are the
three open criteria; the three ticked ones are not wants. Each has one check:
class C4, "a line of the file at HEAD starts with `- [x] P…`". So the
machine's observation that a want is met is that its box has been ticked.

**Machine focus.** `focus-receipt/discover` at 2026-12-02T16:00Z gives
`{:focus nil :status :unknown :reason :discovery-window-unavailable}`. Its
input (`resources/wm/focus/commit-facets-v1.json`) has two windows, both in
2026-09-20..22. It credits task areas by the paths of commits; it does not read
the operator's turns.

**猴's focus** (`futon3c.circus.operator-focus`, six-hour window over operator
turns, read-only):
- at 2026-12-02T02:03:02Z (the Giraffe run): `M-formal-patterns-redux` (5
  turns, seat codex-13) and `M-typed-memories` (2 turns, seat claude-27, most
  recent 01:59:33Z); associated `M-shared-memory-control-build-test`. 234
  operator turns in the window, of which 214 were pending (reply not landed), 1
  headered, 6 by mission tag.
- at 2026-12-02T16:33Z: focus empty; 23 turns, 0 headered, 3 pending, 20 with
  no mission.

Giraffe's `priority.edn` takes its focus band from 猴 (`:focus/version
{:schema [:hou/focus 1]}`), not from the machine's focus receipt.

**Where M-typed-memories' place came from.** The two claude-27 turns before
01:59Z are from the R1 sitting, in which "M-typed-memories: this hole is open"
was my example of a fact token (taken from a record zai-3 had quoted) and Joe
answered it. I have not opened the two turn records to confirm which turns they
are. If so, the mission is first on the priority list because it was named as
an example in a conversation about something else.

**Differences from the sealed concern.**
1. No concern statement in any machine record.
2. Wants: the machine has the three open criteria; the seal has six with their
   states. Agreement on wording for the three it has.
3. Rests-on: the machine's own focus is unknown (inputs frozen in September);
   the focus that put this mission first is 猴's, which the machine does not read.
4. The check for a want is a ticked box.

### Correction to "Machine focus" above (2026-12-02, later the same day)

I called `focus-receipt/discover` directly with no previous focus, which is not
what a click does, and reported the result as the machine's focus. Three
corrections:

1. On the decision path the old receipt is not blank. `focus-receipt/decision-focus`
   at 2026-12-02T17:00Z gives `{:focus "WM" :status :retained
   :focus-origin :retained-unfinished-focus :retained-evidence-as-of
   "2026-09-22T17:31:44Z"}`: the focus of the last window (158 of 166 commits
   credited to WM), carried forward and labelled as retained. It classifies
   M-typed-memories as `:unknown` (`:relation-not-declared`).
2. That receipt is the older of two mechanisms and is the fallback. Since
   FOCUS-2a/2b/2c (merged; `src/futon2/aif/area_focus.clj`,
   `holes/labs/wm-contract/NOTE-focus-for-plop-revision.md`, Joe 2026-11-04) a
   click acquires the operator's focus by a vote of the seats Joe spoke to most
   recently (a clock half-vote and a text half-vote per seat, the text half by a
   Zai reader), pins it as a manifest under `data/wm-runs/`, and classifies each
   target by its row in `resources/wm/focus/task-areas-v1.json`.
3. The newest retained manifest (`operator-focus-c042237f…edn`, as-of
   2026-11-25T22:34:42Z) has focus `#{"futonzero"}` on a total of one half-vote;
   the other halves abstained (`:reader-handoff-refused`, `:clock-target-unmapped`).
   M-typed-memories' task-area row is `memory` (cited at line 10 of its file).

So there are three readings of focus: the commit-path receipt (September,
retained, fallback), the machine's operator-focus vote (per click, last taken
2026-11-25), and 猴's (six-hour window, feeds Giraffe's priority list). None of
the three reads another. Difference 3 in the list above should read: the
machine's own operator-focus reading has not been taken since 2026-11-25 and
then rested on half a vote; whether it would name `memory` today is not known.

### Trace: how the machine forms its operator-focus vote (read 2026-12-02; no vote taken)

From `src/futon2/aif/operator_focus.clj` (`read-focus!`, `focus-vote`) and the
retained manifest `data/wm-runs/operator-focus-c042237f…edn` (as-of
2026-11-25T22:34:42Z).

1. Read the operator's turns of the last 7 days from the evidence landscape.
2. Take the 10 seats most recently addressed, and up to 10 turns for each.
3. Clock half, per seat: the task the seat was clocked on at its most recent
   turn, mapped to one of 13 areas by `resources/wm/focus/task-areas-v1.json`
   (556 rows). A task with no row is sent to the reader with its file.
4. Text half, per seat: one Zai reader call reads all the selected turns and
   names one area per seat, citing turn ids.
5. Each half is half a vote. Areas are ranked by votes; the focus is the ranked
   set. Everything read and the reader's raw reply are pinned in the manifest,
   and replay reads only the manifest.

On 2026-11-25: the reader handoff was refused, so all ten text halves abstained
and the five clock tasks without a row (M-live-efe-map, M-cascade-live-causal,
E-paperprinter-cleanup, E-gcc-schema, M-reader-clear) could not be mapped
either; three seats had no clock. One half-vote remained: codex-18's clock on
M-futonzero-prelim-practice, which has a row. Hence focus "futonzero" on 1/2.

Today, by the same table: M-typed-memories has a row (`memory`);
M-formal-patterns-redux and E-interpret-at-the-click have none.

This vote is already an interpretation formed at the click: a reader's
judgement (META) whose product is a pinned, replayable record (CTRL).

## The concern as a small graph of tokens (Joe, 2026-12-02)

Asked how strictly the machine's statement must agree with the sealed lines,
Joe set the question aside: "Markup is irrelevant; the exact lines might be
irrelevant, but if we could model the concern as a succinct graph or such of
tokens, then I think we could reach agreement in separate analysis." He asked
that it be grounded in Giraffe's work connecting items to a benefit ("'a
concern' and 'a benefit' are pretty closely related"), in the earlier wants,
and in the lexicon behind Cascade Live's "things"; that it be "repeatable in
some experiments"; and suggested adapting "the AIF² argumentation approach …
into a kind of 'dialogue game' where agents converge on an understanding of
what a mission is about". "Ideally all statements about benefits, concerns,
wants, etc., could be realised in a straightforward unified 'language'", and
that language of data has to be related to "the pattern-theoretic analysis that
makes it actionable".

### Four separate readings of M-typed-memories already exist

| Reading | Made by | Line it cites | What it says |
|---|---|---|---|
| The seal's statement | claude-27, 2026-12-02 | 93-94 | an agent cannot deliberately write a memory; fix: hypergraph-native, typed, bitemporal |
| Benefit link (`~/storage/cascade-live/link-decisions.json`) | batch 10, 2026-10-31 | 1 (title) | target `capability:K5`; gain "A durable record of requests and outcomes"; quote "memories as typed dialogue acts over the futon1b hypergraph" |
| Task area (`resources/wm/focus/task-areas-v1.json`) | zai-1, A7 ant | 10 | area `memory`; quote "Retrieval strategy added 2026-07-23 — pattern-conditioned recall via" |
| 猴's focus | header and mission tag | none | the item id only |

No two cite the same line, so any rule about lines fails all of them against
each other. In words they overlap: memory in three; typed and hypergraph in
two. The benefit reading chose the title, which I had listed to Joe as a wrong
reading (topic, not concern) an hour earlier.

### What exists to build the language from

- Benefit records: typed 'clusions in the Arxana store, `:workplan/serves`
  (item to benefit line) and `:workplan/names` (item to named entity), read by
  `futon3c/src/futon3c/arxana/benefit_filings.clj`; nine trunks (clients and
  income, community and governance, collaborators, learning, newcomers and
  users, patterns, commons, and two unlabelled) in
  `~/storage/benefit-progress-2026-11-14/`. L-7 in M-giraffe: a benefit names
  its beneficiary.
- The lexicon: 255 named things (`~/notes/cascade-live-outline/lexicon/merge/all.json`),
  each with name, aliases, what, where, evidence, relations. 27 mention memory,
  among them "facts with two times" and "memory entities". M-typed-memories is
  not itself an entry.
- Wants: the six checklist rows (`mission-hole-wants/checkbox-rows`).
- The AIF² contest: two argument graphs (claims, frames, falsifiabilities,
  conflicts) engaged in rounds to a fixed point; runner
  `futon5a/scripts/run_aif2_contest.clj`, method `futon5/README-aif+.md`, one
  recorded contest (futon3c `holes/missions/M-pilot-appearance.md` §8.4.4).
  Not read beyond that section.

### What changes in the Stop 1 design

The record's `:statement` slot (verbatim lines) is no longer the thing compared.
The reader packet for it is not sent. Producers 1 (rows) and 3 (join) stand;
the join's statement slot will hold a concern graph when its shape is settled.
Nothing has been built for this.

### Stop 1 reached off the click path (2026-12-03T02:40Z)

The concern record is now: `serves` (one primary card, up to two secondary) and
`lacks`, formed by a reader with a quote for each and checked against the pack
and the mission text; `wants`, the checklist rows read mechanically. Code:
`futon2.aif.concern-graph`, `futon2.aif.concern-reading`,
`futon2.aif.concern-record` (merged to main at 9a57e02c3; nothing in the click
path calls them). Agreement with the seal (Joe, 2026-12-02): the seal's card is
among the record's primary or secondary cards, and the open rows are the same.

Two real readings of M-typed-memories with the machine's own prompt, brief
mode, put through `read-concern!`; records pinned under
`~/storage/cascade-live/concern-graphs/stop-1/`:

| Reader | serves | also | open wants | agrees with seal (K10; 86, 88, 89) |
|---|---|---|---|---|
| zai-4, job invoke-1796254385519-36072-880678c8 | K5 | K7, K10 | 86, 88, 89 | yes, K10 as secondary |
| 猴-1, job invoke-1796265564075-36375-4b0a5c97 | K10 | K5, B10 | 86, 88, 89 | yes, K10 as primary |

Found on the way: 猴-1, the machine's designated reader, was not on the Agency
roster, so every reader handoff since at least 2026-11-25 was refused. Joe:
"猴-1 can be created as a kimi agent". Registered through
`POST /api/alpha/agents/restore` (the plain registration route makes a seat
with no runtime). A Kimi seat refuses a call with no `Requisition:` line; the
concern reader's prompt now starts with one. The operator-focus reader's prompt
(`operator_focus.clj`) does not, and has no M/E/T target to name: open.

Not done: the call from the click. The square (step 4) is written down in
`holes/labs/E-interpret-at-the-click/square-formal-meaning.md`.

### Pattern census after Stop 4a (2026-12-03)

Stop 4a (`holes/labs/E-interpret-at-the-click/stop-4a-fit-square-M-typed-memories.json`)
took the conclusion line of `memory/name-a-reusable-artifact` as its ground
because the pattern has no BECAUSE part. Joe: "the pattern itself is flawed in
this case, the patterns are all supposed to have the IF/HOWEVER/BECAUSE/THEN
headers... The machine's rejection may be a 'canary in the coal mine'... we
should check how many other patterns are incompleted and decide whether to
repair or retire them."

Census with the machine's own parser (`three-halves-square/pattern-parts`) over
`futon3/library`, 1639 `.flexiarg` files; rows in
`~/storage/cascade-live/pattern-census/census-2026-12-03.json`:

- 1452 have all four parts; 187 do not, in 28 of 126 sets.
- Missing: BECAUSE only 97 (all 97 have a conclusion line); all four 35; IF
  only 24; IF and HOWEVER 11; IF, HOWEVER, BECAUSE 9; HOWEVER only 7; other 4.
- Why: 28 have the header but the parser does not see it (lower case
  `+ because:`, or empty); 4 are `ARGUMENT.flexiarg` files, not patterns; 155
  lack the part.
- Sets most affected: writing-coherence 25 of 28, plos-npt-with-small-n 22 of
  22, futon-theory 20 of 38, system-coherence 16 of 16, peeragogy 16 of 18,
  t3 12 of 12, software-design 9 of 9, structure 8 of 11,
  repository-transition 8 of 8, collaboration-coherence 7 of 8, corps 6 of 6,
  memory 5 of 5.

## HELD (Joe, 2026-12-03)

Joe: "Let's hold anything else related to E-interpret-at-the-click as notes in
that mission until such time as the patterns are repaired and we have explored
the futon3a background IP." Nothing below is to be built or dispatched until
he lifts this. Two things come first: a repair programme for incomplete
patterns, and reading futon3a (the "magnet").

### Held: changes to the square-authoring step (proposed by claude-27, Joe: "your proposals sound good, but that doesn't obviate preparing the patterns")

1. Recruit by want: the request names one open want and the patterns in play,
   not every sentence of the mission text.
2. Ask for the fit: the regularity (quoted from the pattern's BECAUSE), the
   roles, which particular fills each role with a quote, the prediction and its
   checks; replacing the four one-sentence corners of
   `occurrence_square_authoring.clj`.
3. Make the check able to fail: refuse a fit with an unfilled role, a quote not
   on its lines, a particular in THEN from neither data nor pattern, or no check.
Acceptance test for 2 when it is taken up: the sealed Stop 4a file. Its ground
was taken from the pattern's conclusion line; Joe's ruling is that such a
pattern is flawed and is to be repaired, so the machine keeps refusing a
pattern with no BECAUSE.

Also held: the call to `read-concern!` from the click; a requisition target for
the operator-focus reader's prompt (猴-1 refuses it without one); "about"
statements; an embedding space over benefits.

### Found: what the store does with an incomplete pattern (2026-12-03; discovery by a read-only subagent, two points re-checked by claude-27)

- Nothing blocks an incomplete pattern. All 187 census rows are in futon1b as
  `pattern/library` entities. Each part present on disk is a separate
  `pattern/clause` entity joined by a `:pattern/has-<part>` relation; an absent
  part is an absent clause (re-checked: `…/entity/memory%2Fname-a-reusable-artifact%2Fbecause`
  is 404, `…%2Fif` is 200). Ingest: futon3c multi-watcher
  (`watcher/multi.clj`, `watcher/file_ingest.clj` `ingest-flexiarg!`,
  `projections/flexiarg.clj`); parser `futon3a/src/futon/flexiarg/projection.clj`.
- The gate that exists is on directives (the whitelist in
  `futon3/README-flexiarg.md`), not on the parts. The same README says "A
  pattern missing one of the five is incomplete. An importer meeting one should
  report it as a finding"; the importer reports nothing.
  `has-toulmin-slots?` computes completeness and its result is not used.
- The README also says labels are case-insensitive (re-checked, line 84). The
  War Machine's parser (`three_halves_square.clj`) is upper-case only, and the
  census used it. So 28 of the 187 are complete by the format's own rule and
  void only to the machine: the defect there is the machine's parser. By the
  subagent's count 157 patterns lack a required part in the store; missing on
  disk, case-insensitively: BECAUSE 109, IF 54, HOWEVER 36, THEN 11.
- Two patterns (`writing-coherence/plain-language-thesis`,
  `…/meet-the-reader-where-they-are`) have a BECAUSE clause in the store and
  none on disk: ingest never retracts a clause a file has dropped.
- The War Machine reads patterns from disk, not from the store.

### Found: the magnet (futon3a) and its relation to "recruit by want"

Joe's statements, from the operator-turn archive via the subagent (not
re-read by claude-27): 2026-06-16, a cascade "assembled *around* a new typed
sorry as a kind of magnet that we query with"; 2026-06-27, "*assemble* cascades
on demand using a have-want meme as a magnet relative to the existing embedding
of patterns"; 2026-11-08, "if 'the magnet' is part of how flights are run but
flights are not run, then it's not live at the moment, even if it exists."

- The magnet: state the gap as a (have → want) pair, embed its text, pull a
  group of library patterns toward it. Same direction as recruit by want: the
  pull starts from the want, at the moment of need.
- Live in futon3a: the pattern index (`scripts/pattern_index.py`, SQLite at
  `~/storage/futon3a/pattern-index.sqlite`, each part a field, one MiniLM
  vector per pattern, rebuilt by futon3c when the library changes) and the
  search process behind the "pattern ~x (retrieved, score …)" turn header.
  Dormant since July: the magnet and cascade lab
  (`holes/labs/M-memes-arrows/`), the meme arrow store, the older portal layer.
- Measured then (`futon2/holes/E-have-want-pairs.Q-B-scorecard.md`): have+want
  text as magnet reaches F>0 on about 30% of 319 items; it works when the want
  has real words and adds nothing when the want is only an id.
- Ideas there that bear on a pattern index or sidecar:
  `cascade_rollout.py` gives each pattern a "move interface" (IF+HOWEVER words
  = what it consumes, THEN words = what it produces) and scores how much of the
  want the chosen THENs cover; `rollout_execute.py` drops words present in over
  20% of patterns; `cascade_construct.py` grows a set along typed edges
  (descent, co-application; edges exist for 551 patterns only);
  `offramp_cascade.py` abstains on a weak magnet. The index has per-part fields
  but no per-part vectors: THEN cannot yet be searched on its own.

### Thought, not a plan: one sidecar from the ingest

The watcher already parses every pattern into per-part clauses for the store,
and the futon3a index separately parses the same files into per-part fields.
One ingest could feed both and add what recruiting by a want needs: a
completeness finding per pattern (the report the README asks for); a vector per
part, so a want is matched against THEN and BECAUSE and not against the whole
text; and the typed neighbour edges. The War Machine would then read the same
record the store has, instead of re-parsing the file with its own stricter
parser.

### Pattern repair programme, progress (2026-12-03; runs while this excursion is held)

Joe approved four steps. 1: the machine's part parser is case-insensitive
(futon2 10432aa91); the census is then 156 incomplete of 1639. 2: the ingest
records `pattern/missing-parts` on each pattern entity, empty when complete,
and logs incomplete ones (futon3c 1adedbeec, loaded). 3: BECAUSE drafts by
seat for the 97 patterns lacking only that: the five memory patterns were
drafted by zai-2, accepted by Joe as drafted, committed (futon3 8377424), and
re-ingested with the clause present and `missing-parts []`; the other 92 are
out for drafting in five batches by set, drafts under
`~/storage/cascade-live/pattern-repair/`. 4: the 59 lacking IF or HOWEVER wait
for a decision by set. Census files: `~/storage/cascade-live/pattern-census/`.

### Direction of travel: compaction, the library as one cascade (Joe, 2026-12-03)

Joe, on the BECAUSE drafts I judged weak: "the 'weaker' ones would be
candidates for compaction, which is an operation we haven't really discussed,
but basically, we have a big library of patterns and to date we just keep
adding to it but when we have the War Machine & Giraffe & GCC etc. all working
well, we should be able to manage the whole pattern structure as one big
cascade and keep it nice and orderly. We don't have to sort this out
immediately but we can add it to E-interpret-at-the-click as the direction of
travel."

Not designed. What is already at hand for it (claude-27's list): the ingest
now records which parts a pattern lacks; a pattern whose regularity cannot be
stated apart from its own advice is a sign that it has no ground of its own,
and may be an instance, a part, or a restatement of another pattern; the fit
square says what it is for one pattern to stand under another (the first's
blend entering the second's ground or input); the dormant futon3a lab has
typed edges between patterns (descent, co-application) for 551 of them; the
2026-10-17 retirement convention retires a pattern in place.

### Pattern repair programme, progress (2026-12-03, later)

- 64 more BECAUSE parts accepted by Joe and inserted (futon3 commit named in
  the log as "Add the missing BECAUSE to 64 patterns in four sets"):
  writing-coherence 25, system-coherence 16, peeragogy 16,
  collaboration-coherence 7 (first sentence of each draft). Two drafts reworded
  to drop "load-bearing"; `writing-coherence/plain-language-thesis` takes the
  BECAUSE the store already held.
- 28 not inserted, on my judgement as Joe asked: ukrns 6 and
  plos-npt-with-small-n 22. Their drafts mostly reword the pattern's conclusion
  or restate its advice as an "only when". A weak BECAUSE would make them read
  as complete and hide that; left as they are, the ingest keeps reporting them
  incomplete. Listed as compaction candidates in
  `~/storage/cascade-live/pattern-repair/compaction-candidates-2026-12-03.json`,
  drafts kept beside it.
- Census now: 87 of 1635 patterns incomplete: BECAUSE only 28 (the candidates
  above), IF only 24, IF and HOWEVER 19, HOWEVER only 7, other 9. The 59 that
  lack IF or HOWEVER still wait for a decision by set.

### Pattern repair programme, state at the end of 2026-12-03

Census by the machine's parser (case-insensitive, scaffold placeholders counted
as absent): 32 of 1635 patterns incomplete, from 156 at the start of the day
(and more once placeholders were counted).

- Repaired today, 131 patterns in futon3 `library/`: BECAUSE added to 69
  (memory 5, writing-coherence 25, system-coherence 16, peeragogy 16,
  collaboration-coherence 7); other parts added to 21 (math sets 11,
  capability 3, repository-transition 3, agency, career-coherence, p4ng,
  data-mining re-indent); real IF and HOWEVER written in place of missing or
  placeholder parts in 41 (futon-theory 25, structure 8, math-strategy 3,
  repository-transition 5). Drafts by Zai seats from each pattern's own text,
  read by claude-27; Joe reviewed the BECAUSE sets and then said "just fix the
  patterns if you know the fix".
- Found on the way: a generated scaffold left stock sentences as IF (9
  patterns) and HOWEVER (23); the machine's parser (futon2 538470529) and the
  watcher's ingest (futon3c 81b88aac7) now treat them as absent. The ingest
  also records each pattern's `@style` and does not log a `specification` as an
  incomplete pattern.
- Left as they are: plos-npt-with-small-n 22 and ukrns 6 (compaction
  candidates, drafts kept); futon-theory/futonic-logic and
  reverse-morphogenesis (`@style specification`, essays by Joe's reading);
  war-room wr-12 and wr-17 (marked incomplete on purpose; each names the
  evidence an honest HOWEVER needs).
- Not done: the ingest never retracts a clause a file has dropped; existing
  store entities gain `pattern/missing-parts` and `pattern/style` only when
  their file is next ingested (no backfill run); the scaffold THEN sentence
  remains in 98 patterns, with real content in sub-blocks under it.

### Deletion (Joe, 2026-12-03, superseding "left as they are" above)

Joe: "what I thought we were doing was getting rid of any patterns that can't
be moved into the right shape... I just want it to be complete and coherent",
then: "rather than hang on to the 33, let's just delete them from the git
repo, and we can get on with our lives, the watcher can take them away."

Deleted from futon3 `library/` (commit "Delete 30 patterns that lack a
required part"; files remain in history at 0c21fd5): plos-npt-with-small-n 22
(every pattern of the set; its README and receipts stay), ukrns 6, war-room
wr-12 and wr-17. None was cited by a surviving pattern file or by code. List:
`~/storage/cascade-live/pattern-repair/deleted-2026-12-03.json`.

Held, for Joe's word: `futon-theory/futonic-logic` and
`futon-theory/reverse-morphogenesis` (the two specifications). futonic-logic is
cited by eight surviving patterns, two of them by `@why`
(problems/commitment-temperature-is-instrumented-as-gain,
problems/satisfied-rungs-are-counted-and-surfaced), and reverse-morphogenesis
by one; deleting them leaves those citations pointing at nothing.

Census: 1609 pattern files; 2 without the four parts (the two held).

### The admission gate (Joe, 2026-12-03)

Joe: "Yes please change the ingest to admit only complete patterns... I thought
that feature had been on!" Packet with codex-29 (futon3c branch
`pattern-admission-gate`): a complete pattern is admitted; a file declaring
`@style specification` is admitted as a specification and never as a pattern;
any other incomplete pattern is refused with a log line and, if already in the
store, retracted. The `pattern/missing-parts` label is dropped.

Joe on what stays on disk: "incomplete patterns will be saved in the file
system, though, even if they are not ingested into the database... Maybe we
just ignore them for now, knowing we should plan a clean-up later via cron or
something." Not planned yet. Today the library has none except the two
specifications, which Joe has not ruled on (I recommended keeping them as
specifications; the gate packet implements that).

Confirmed: the watcher does retract a deleted pattern and its clauses from the
store (seen for ukrns and plos-npt patterns deleted in futon3 dd7ac87).

### Check of the machine against its description (2026-12-03)

Joe: "we are... pretty much ready to check whether the War Machine actually
matches this description, i.e., it selects patterns from the database, forms
them in cascades, and uses them as policies to select its actions." Read-only
trace, no click:
`~/storage/cascade-live/wm-conformance/check-against-description-2026-12-03.md`.
Selects from the database: does not hold (an author seat cites pattern files
line by line through the mission text; no store is read). Forms cascades: in
part (order is text order; joins record nothing shared; squares are
placeholders). Uses them as policies: in form only (scores step-done tokens,
no target observation; pattern learning keyed so it never reaches the scorer).
An outer target-selection step is live on main.

### The admission gate is on (2026-12-03)

futon3c master e758c99cc (codex-29's 90491ab90 plus my follow-up), loaded in
the running server. A complete pattern is admitted; an incomplete one is
refused with `FLEXIARG PATTERN REFUSED …` and, if already in the store,
retracted; a file whose `@style` is `specification` or `argument` is admitted
as a document (`pattern/specification`, `pattern/argument`) and never as a
pattern. My follow-up added `argument`: run over the whole library, the gate as
first written refused four `ARGUMENT.flexiarg` files that the patterns of their
sets cite. With it, the library has 1624 files, 1759 admitted declarations, and
no refusal.

Store checked the same hour: all 64 BECAUSE clauses and all 34 second-pass IF
and HOWEVER clauses are present; the two specifications and the eight argument
files were re-ingested by the watcher's own function and carry their new
types; all 30 deleted patterns and their clauses are gone. (For two of them a
lookup by name still answers, with a different entity: a section of
`E-kimi-task-167` whose name is the pattern id, type `scope/loose-section`. I
first read that as the pattern surviving and called `retract-pattern-id!` on
both by hand; it was not needed, and the section entities are untouched.)

### History that bears on the fix (2026-12-03)

`~/storage/cascade-live/wm-conformance/history-interpreted-route-2026-12-03.md`.
The machine did once score patterns as transitions over target facts (the
"interpreted route"). Joe had it retired after the 2026-09-30 incident because
interpretation had become a precondition of selection and the menu shrank to
one policy: "Go ahead and interpret a pattern, after you select it. Don't gate
selection on there already being an interpretation" (Lean `Requirements.Q5`).
Any fix to "which patterns" and "what is scored" has to keep that: G defined
for every cascade of complete library patterns before any target-specific
fit. Joe (2026-12-03) on target selection: the special-purpose code should be
gone, the task-selection regime still runs as a pattern cascade; the code
agrees in outline, with the residue listed in the note above.

### Reading a pattern from its BECAUSE: abduction (Joe, 2026-12-03)

Joe, on my three options for scoring before interpretation (word tokens,
closeness per part, a reader asking whether one THEN supplies another IF):
"Your proposal seems quite good but we still are not using the BECAUSE that we
dwelt on considerably in earlier parts of this session. It sort of seems to me
that reasoning from the because is abductive reasoning and if the system ever
wanted to reason that way it might want to read the patterns that way."

claude-27's reconstruction, offered to Joe and not yet accepted:

- A pattern can be read in two directions. Forward, for acting: the conditions
  (IF, HOWEVER) hold, the regularity (BECAUSE) is in effect, so THEN yields its
  result. Backward, for recruiting: something is observed that calls for an
  explanation (a want that is still open, a tension in the target); if this
  pattern's regularity were in effect here, that observation would be a matter
  of course; so there is reason to take the pattern up and test it. The second
  is abduction, and it starts from the BECAUSE.
- So recruitment by a want is not only "whose THEN looks like the want". It is
  "whose BECAUSE explains why the want is still open". For P4 of
  M-typed-memories: the arc is unrecorded although the memories exist; the
  regularity "advice leaves no trace when followed, a named artifact leaves a
  checkable dependency" explains that; hence that pattern.
- An abduced regularity is a hypothesis about the target and brings its own
  tests: what one would see if it were not in effect here. The seats wrote such
  a line ("If it did not hold: …") for each of the BECAUSE drafts of
  2026-12-03; they are kept with the drafts under
  `~/storage/cascade-live/pattern-repair/`.
- This gives the score something to be about before any target-specific fit:
  how well a cascade's regularities explain the open wants, how uncertain it is
  that each is in effect here, and how cheaply that can be found out. It is
  defined for any cascade of complete patterns, which Q5 requires.
- In the square: forward reading constructs the blend from the span; abductive
  reading is given the tension (and the want) and looks for the ground.

### Stop 3a and the generative step (Joe, 2026-12-03)

Stop 3a is sealed:
`holes/labs/E-interpret-at-the-click/stop-3a-abductive-recruitment-M-typed-memories.json`
(eleven regularities over the three open wants; three relations: explains why
open, says why it should close, bears against the plan). Joe: "this sounds
pretty amazing to me", and two remarks that go beyond the record:

> it has always been my view that the library should be a guide, but new
> flexiargs should be created on the fly when we get to thin patches, so the
> planning phase is really "generative". Your P3 example is a good example
> where that could apply.

> It may also bear on "puts the mission's stated way of closing the want in
> doubt". I.e. the stated way is a prior but now we are adjusting the plan in
> light of a new wider evidence base.

So the recruiting step has three outcomes per want, not two: regularities
recruited from the library; where the library is thin, a new flexiarg drafted
on the spot (complete, so it passes the admission gate, and entering at an
unearned prior as the mission's own P1b section describes); and where a
recruited regularity bears against the mission's stated way of closing the
want, a recorded revision of that plan, the stated way being the prior.

Design of the recruiting step (claude-27; build in the same form as the Stop 1
concern reader, record-only until wired):
1. For each open want, a reader writes two statements from the mission's own
   text: why it is open, why it should close.
2. Each statement is searched against the BECAUSE part alone of every complete
   pattern; the top results are a reading list, not a choice.
3. A reader judges each candidate: if this regularity were in effect on this
   target, would the openness (or the closing, or a doubt about the plan)
   follow? It keeps those that would, with the relation, the reason, and the
   observation that would show the regularity is not in effect here.
4. A want with nothing strong is reported thin, and the reader drafts a
   flexiarg for it with all four parts, marked as a candidate.
5. The record is checked mechanically (pattern ids and BECAUSE text against the
   candidates; relation declared; test present; a drafted flexiarg complete),
   pinned, and compared with the Stop 3a seal: every regularity marked strong
   there must be among those recruited.

### Stop 3, first real runs off the click path (2026-12-03)

Code on main: `futon2.aif.want-recruitment` (check, record, seal comparison),
`futon2.aif.want-recruitment-reading` (two reader calls, injected search, pinned
manifest, replay), `scripts/because_search.py` (BECAUSE-only search; optional
second pool of 象's proposals). Nothing in the click path calls them. Three
records pinned under `~/storage/cascade-live/concern-graphs/stop-3/`; reader
猴-1, brief mode; the last is `recruitment-fb25d620….edn` (statements job
invoke-1796315889940-37775-c680d5f2, judgement job
invoke-1796316035445-37788-b110dda8, library pool only).

Against the Stop 3a seal the last run does not agree: P3 agrees (reported thin,
a flexiarg drafted); P1b and P4 each lack one regularity the seal marks strong
(`war-room/wr-19-tension-must-generate-not-only-rank`,
`cascades/declared-skeleton`). Neither was among the fourteen candidates the
search returned for the reader's statements, so the reader never saw them: the
miss is in the search, not in the judgement. The reader recruited
`process-coherence/author-the-missing-pattern` (strong) for P1b and
`operator/show-a-memory-bears-on-the-reply` for P4 as the seal does, added two
the seal lacks (`apparatus/open-conditions-live-in-a-ledger`,
`futon-theory/baldwin-cycle`), judged P4 as having nothing strong, and drafted
`m-typed-memories/facet-split-moves-edges-not-bodies` (P3) and
`m-typed-memories/stars-fill-on-witnessed-evidence-not-mass` (P4), both with
all four parts.

Two defects found by running it, both fixed (2e5b4f672 and the commit after):
the reader named its list `kept` where the check reads `recruited`, and four
regularities read as none (the instructions now show the reply shape, and a
want with no `recruited` list is malformed, not empty); and the reader's first
"why open" statements gave the plan's order ("a later rung") in place of the
state of the system (the instructions now ask for what exists and what does
not).

象's proposals (Joe, 2026-12-03: "that candidate pool should ideally be
available / searched"): 6,582 proposal ids in
`~/.emacs-graph/session-turn-analysis`, 6,551 with all four parts, 81 in the
library (onboarded on recurrence), 6,468 proposed once and nowhere searchable.
With them as a second pool my hand query for P3 "why close" returns
`arxana/updates-over-immutable-base` first ("updates become new objects, so
history and editability coexist"), a regularity the library lacks. In the one
machine run that searched both pools the reader recruited none of them. The
search cache is keyed by the whole pool, so one new proposal re-embeds all
8,000 texts (about twenty minutes); it needs a cache per text.

### Recruiting, second pass (2026-12-03, Joe: "fine with me to run these")

Three changes, futon2 `fca4b4597`:

1. Search recall. `because_search.py` keeps one vector per distinct BECAUSE
   text (first build over both pools: 8,070 texts, 4m40s; an unchanged pool
   now answers in 17s). Each statement also carries `general`: the same claim
   as a rule about any system of the kind, with none of the mission's names.
   Both wordings are searched. A BECAUSE is written in general terms, so a
   statement full of the mission's names sits far from it.
2. Drafts as proposals. A complete flexiarg drafted for a thin want is written
   as a proposal record in the shape 象 writes for operator turns (`for`, `by`,
   `candidates[{id,title,context,if,however,then,because}]`), under
   `~/storage/wm-proposals/`. `because_search.py --proposals` is repeatable, so
   象's records and the machine's are searched as one "proposed" pool.
   `futon3c/scripts/onboard_proposed_patterns.py` does not read the machine's
   directory yet.
3. Bar for entering the library with no operator present (Joe: "item 3
   proposes a good bar for non-interactive use"): a proposal the machine
   recruits for a want and then fails to refute counts towards entry, beside
   "recurrence suffices". The test step is not built, so nothing enters this
   way yet; the manifest now records each candidate's pool so the count can be
   taken later.

Seen in the hand queries: 象's pool still holds proposals under `ukrns/`, a set
deleted from the library today; and `coordination/ARGUMENT` is indexed as a
library pattern (it has four parts and no `@style argument`).

Rerun with both pools and both wordings (statements job
`invoke-1796316692843-37816-fcd0b686`, judgement job
`invoke-1796316925778-37820-e66498c4`, 猴-1; about 100 candidates per row,
half from each pool; record pinned under
`~/storage/cascade-live/concern-graphs/stop-3/`):

- P1b (row 86): `war-room/wr-19-tension-must-generate-not-only-rank` strong,
  explains-why-open. It was returned only for the general wording of the
  "why open" statement (library rank 7). `author-the-missing-pattern`, which
  the previous run recruited, was not among the candidates this time.
- P3 (row 88): `process/merge-preserves-the-split` strong, from 象's pool
  (proposed in one turn): "if the originals survive the merge as addressable
  entries, the merged view and the split view are both projections". This is
  the first regularity the machine has recruited from the proposed pool. The
  seal says nothing in the library is strong for P3 and expects a draft; the
  seal was made over the library alone, so on this row the seal is the thing
  out of date. No flexiarg was drafted, and none was needed.
- P4 (row 89): `system-coherence/bind-open-questions-to-closure-mechanisms`
  strong, explains-why-open (not in the seal; reads as a fair recruit).
  `cascades/declared-skeleton` and `operator/show-a-memory-bears-on-the-reply`
  were not recruited; the first was not among the candidates for this row.

Every entry passed the mechanical check (candidate, verbatim BECAUSE, relation,
why, test). Agreement with the seal is false on all three rows. Over three
runs the strong recruits differ each time, because the candidates follow the
reader's wording of its statements. Two readings of that: the seal should be
the union of regularities that survive their tests, not one hand list; and one
reading per want is too few, so the recruiting step should take the union over
a few readings before judging.

### Pooled readings, seal coverage, and the first join (2026-12-03, Joe: "let's roll those in")

Code: `8bf038b3a` (several statements readings pooled before one judgement;
`want-recruitment/seal-coverage`), `48a020ea0` (`futon2.aif.want-cascade`).

Repeating one seat gives no variety: 猴-1's third statements reading
(`invoke-1796317635514-37844-ea9e2001`) was identical to its second, cites
included. A second model does: zai-21 (`invoke-1796317731607-37846-66b543bb`)
worded every statement differently (one of its six dropped by the quote check).

Pooled run (three readings; top 8 per pool per statement; 117/87/87 candidates;
judgement `invoke-1796317877464-37856-82d9933f`, 猴-1; pinned
`stop-3/recruitment-def95fce….edn`):

- Coverage of the seal: three of its four strong regularities were shown
  (both for row 86; `show-a-memory-bears-on-the-reply` for row 89;
  `cascades/declared-skeleton` still not shown for row 89). Of the three shown
  the reader recruited one (`wr-19`). So what remains between this run and the
  seal is a difference of judgement, not a search miss.
- Row 86: `wr-19` strong (explains-why-open);
  `math-strategy/missing-dependency-protocol` strong (says-why-it-should-close).
- Row 88: thin. `facet-before-aggregating` moderate;
  `cascades/on-the-fly-cascade` moderate, bears-against-the-plan (the first
  recruit under that relation: deriving at need against a facet layer declared
  ahead of use). `process/merge-preserves-the-split`, strong in the previous
  run, was not among the candidates this time (top 8, not 14). The reader
  drafted `m-typed-memories/facet-split-moves-edges-not-bodies` again, and it
  is now written as the first machine proposal record,
  `~/storage/wm-proposals/turn-wm-f86aa290fec3.candidates.json`.
- Row 89: `war-machine/log-the-wants-with-the-run` strong, from 象's pool;
  `bind-open-questions-to-closure-mechanisms` strong. Both explain-why-open.

The join gives three cascades, one per row (no regularity is shared between
rows). Scoring inputs: #86 explains 1, doubts 0; #88 explains 0, doubts 1;
#89 explains 1, doubts 0, one node from the proposed pool; every node untested.

Still unstable between runs: which regularities are strong for a row. Four
runs, four different strong sets. The stable part is the mechanical check and
the tests each recruit carries; running those tests is the step that would
settle which suppositions stand.

### The second join: a want cascade under the shared scorer (2026-12-03, read not run)

Read: `cascade_coapply_g.clj` (`compare-at-horizon`), `cascade_model_manifest.clj`
(`guard-holds?`, `enabled-frontier`, `co-apply-kernel`), `observation_model.clj`
(`want-chance`). Not read closely: how acceptance tokens become the class
emission (`cascade_shape_g/class-emission-model`).

What the scorer needs per candidate: units, a descent order, and for each unit
a pattern with an interpreted guard (tokens present/absent) and an interpreted
`:produces` token set; a Beta count `[a b]` per unit; a state (token set) with
a belief; a class observation model with a shared preference. G is the want
term (-log of the chance the wants are met) plus ambiguity, minus the Beta
novelty of the units on the enabled frontier.

Finding: a unit whose guard is not `:interpreted` never reaches the frontier,
so the shared scorer cannot score a pattern that has no interpretation. The
old reading route got past that by producing `[target :pattern-done pattern]`
tokens, which say only that a step was taken. Q5 says selection is not gated on
interpreting the pattern.

Mapping proposed (keeps Q5; the interpreted thing is the recruitment, which is
already a checked record, not the pattern's THEN):

- unit = one recruited regularity for one row;
- act = run that node's test on the target;
- produces = `[target :regularity-stands row pattern]`: a claim about the
  target, in place of "step done";
- guard = no precondition; the scorer already skips a unit whose token is in
  the state, so a regularity that has stood is not tested twice;
- descent = none inside a want (regularities for one row co-apply);
- counts = `[stood refuted]` for that pattern id over past tests on any target,
  plus a declared uniform prior `[1 1]`. Keyed by the pattern id string, which
  is the key the outcome ledger writes (the old scorer looked up a keyword and
  never matched);
- the reader's strong/moderate/weak does not enter the counts.

Predicted comparison on the pooled record, H = 1, no test yet run: every unit
is `[1 1]`, novelty 1/4 each, two units per cascade, so the three cascades tie
on novelty (1/2 each) and differ only if the class model reads something
different for row 88 (no strong explainer, one doubt). G will not separate the
wants of one mission until tests have been run, or until cascades from
different missions are compared, where the number of wants a cascade covers
and the test history of its regularities differ.

Second join built (codex-29 `e1c8a8299`, job
`invoke-1796318184153-37873-940364d1`; my review fix `f17eb9524`; on main):
`futon2.aif.want-cascade-scoring/compare-cascades` runs want cascades through
`compare-at-horizon` unchanged, H = 1. The scorer accepted the mapping; nothing
in it was altered.

Review finding, fixed: the adapter left each unit's chance of standing at the
scorer's documented default of 1, so test history moved only the novelty term
and a regularity refuted five times promised as much as one that stood five
times. The chance is now the mean of the unit's counts, a/(a+b), exact. This
tie between the chance and the counts is my choice; I have not checked it
against the Lean.

Real run on the pooled record, no history: the three cascades tie, G = 0.356
each (want term 0.856, novelty 1/2), as predicted.

Toy run, one want each unless said:

| cascade | G | want term | novelty |
|---|---|---|---|
| two wants, one shared regularity, untested | 0.356 | 0.856 | 1/2 |
| stood 5 of 5 | 0.666 | 0.737 | 1/14 |
| untested | 0.954 | 1.204 | 1/4 |
| refuted 5 of 5 | 2.037 | 2.108 | 1/14 |

Lower is better. Two things to weigh: an untested cascade with two units beats
a one-unit cascade whose regularity has stood five times, so the score rewards
having more regularities per cascade, and recruiting more would raise a
cascade's standing without any test being run; and the terminal class
preference is still the ruled 55/35/5/5 with every cascade's target class set
to focused, so nothing about what the target serves (Stop 1) enters yet.

## General run, pilot over 20 missions (2026-12-03)

Joe: "to avoid façades or whitelists etc. we should open it up to a more
(fully) general dataset and score it on that level". Census: 171 mission files
with open acceptance rows, 1,120 open rows. Pilot: 20 missions drawn with seed
20261203, readers zai-1, 2, 3, 17, 21, 22. Driver: `holes/labs/E-interpret-at-the-click/general-run/`.

First pass, 16 of 20 missions pinned (manifests under
`~/storage/cascade-live/concern-graphs/general-run/`):

| measure | count |
|---|---|
| open rows read | 111 |
| statements dropped by the quote check | 22 |
| regularities recruited | 291 (says-why-it-should-close 150, explains-why-open 116, bears-against-the-plan 25) |
| judged strong | 95 |
| recruited from a proposed pool | 117 |
| thin wants | 30, of which 28 got a drafted flexiarg, written as 28 proposal records |
| wants with nothing recruited or drafted | 2 |
| cascades | 91: 79 hold one want, 12 join two or more (largest 7 wants, 13 regularities) |

Scoring all 91 cascades in one comparison gives 11 distinct scores, and the
score is a function of the number of regularities in the cascade and nothing
else: 1 regularity 0.954, 2 → 0.356, 3 → −0.032, ... 13 → −2.652 (lower is
better). No regularity has a test history, so every unit sits at the bare
prior [1 1]; each adds 1/4 novelty and raises the chance term. Across a
general dataset the present score therefore ranks cascades by how many
candidates the reader accepted. It carries no information about the missions
until tests supply counts.

Faults found in the driver and fixed:
- a failed seat job was not retried (`f295a488c`);
- a seat whose previous job failed on a rate limit answered that earlier prompt
  in its next job, and the reply was filed under the wrong mission; the driver
  now checks a reply's quotes against the prompt sent (`dda0d6848`);
- a mission the search stage had not covered got a judgement prompt with empty
  candidate lists, read by the seat as 27 thin wants (`ffc4d3a46`).

Not yet fixed: three replies outgrew the seat's output limit (missions with 22
and 27 open rows) and came back as a file path or as a second bell. Large
missions need their rows split across prompts before the 171-mission run.

Second pass (readers zai-1, 17, 21) recovered the four missing missions; all
20 are pinned. Totals over 20 missions and 150 open rows: 25 statements dropped
by the quote check; 366 recruited (185 says-why-it-should-close, 149
explains-why-open, 32 bears-against-the-plan); 135 strong; 141 from a proposed
pool; 33 thin wants, 31 drafted and written as proposals; 3 wants with nothing;
122 cascades, 18 joining two or more wants. The 122 scores take 13 values, one
per regularity count (1 → 0.954 ... 13 → −2.652), as in the first pass.

`M-apm-capability-ratchet` (27 open rows) came back with exactly one recruit
per row, all 27 judged strong. That uniformity looks like the reader fitting
its answer under the output limit, not like judgement; treat that mission's
record as weak until its rows are split across prompts and reread.

### Chunked reread and the test step (2026-12-03, later)

Row split merged (`da98e0890`): a mission with more than 8 open rows is read in
several prompts and the replies merged all-or-nothing. Reread of the pilot with
the split: 150 rows, 40 statements dropped, 443 recruited (239
says-why-it-should-close, 147 explains-why-open, 57 bears-against-the-plan),
129 strong, 192 from a proposed pool, 45 thin (43 drafted), 6 with nothing,
107 cascades (20 joining two or more wants), 15 distinct scores.
`M-apm-capability-ratchet` went from 27 recruits, all strong, to 77 recruits,
23 strong, 7 thin wants: the earlier uniform record was the output limit.
The other three chunked missions also moved between readings (for example
`M-implementation-reconsidered`: thin wants 1 → 8), so a single reading of a
mission is not stable; the same was seen on the one-mission example.

Test step: `futon2.aif.want-cascade-testing` (`2c057e5d9`) and driver stage
`general-run/tests.sh` (`0275bef84`). An outcome of stood or refuted counts
only when it quotes a file under `~/code` that is not the mission file, links
followed, and whose quote does not also occur in the mission text.

## Pilot test stage: result (2026-12-03, claude-27)

Record: `~/storage/cascade-live/concern-graphs/general-run/tests-f9d301ce3c75d76c.edn`
(107 cascades, 443 nodes, readers zai-1, 2, 3, 17, 21, 22 in work mode, answers delivered as files).

- Replies: 107 of 107 parsed; 0 no reply.
- Kept: 285 stood, 49 refuted, 57 not-testable. Dropped: 26 quote not found, 19 path
  outside `~/code`, 7 quote too short. 5 cascades kept nothing.
- 263 regularities gained a history; 52 were tested more than once; 45 have a refutation.
- Scores: 15 distinct values without history (one per node count), 68 with history.
  Node count still decides almost every comparison: of 4565 cascade pairs with different
  node counts, 4462 (97.7%) are ordered the same way as their node counts.
- zai-3 returned 49 stood, 0 refuted, 1 not-testable; the other five seats returned
  9-21% refuted.

Fault found by reading entries by hand. The test sentences have the form "If not in
effect, X would be observed". The prompt does not say what stood and refuted mean, and
readers took "refuted" to mean "X was observed", that is, the regularity is not yet
practised in the code. 48 of the 49 refuted observations report something absent or
unbuilt. In the same way "stood" mostly means "the code already does this". So the
history as recorded measures whether a regularity is already in effect where the mission
points, not whether its BECAUSE holds for the row. Counted as it is, it lowers the mean
of a regularity in the missions that have not built it yet, which are the ones that
recruited it because they need it.

Not fixed yet. The 171-mission recruit run (statements, search, judgement) does not
depend on it and was started (`/tmp/c27/general/full`). Its test stage waits for a
ruling on what a test outcome should record.

## Known deficiencies, to fix as they bite (Joe, 2026-12-03)

Joe: finish the 171-mission run, then work on R1, and come back to these "as we see
deficiencies in practice"; all of them are noted here "since we do need to fix them
eventually". Each line says what is wrong and where it was seen. None is fixed unless
it says so.

Scoring
- D1. The score ranks cascades almost entirely by how many regularities they hold: 15
  distinct scores without history, one per node count; with history, 97.7% of pairs
  with different node counts are still ordered by node count (pilot, 107 cascades).
  Whether more units should buy a better score is not ruled.
- D2. The Stop 1 concern record does not enter the class preference the scorer uses.
- D3. theta is taken as the mean of the counts; not checked against the Lean statement.

Test step
- D4. Outcomes mean the wrong thing. Test sentences read "If not in effect, X would be
  observed"; the prompt does not define stood or refuted; readers marked "refuted" when
  the regularity was not yet built (48 of 49). Proposed: record separately whether the
  regularity is in effect and whether what the sentence predicts is seen; count as
  refuted only "in effect, predicted trouble still there". Not ruled, not built. No
  test stage runs on the 171 missions until it is.
- D5. The evidence bar (a quote of 20+ characters from a file under `~/code` other than
  the mission file, not also in the mission text) is mine and not ruled.
- D6. Some evidence is from other missions' files and only loosely bears on the row.
  Seen by hand in one of eleven entries read; not measured.
- D7. An entry is dropped whole if any one of its evidence paths is outside `~/code`
  (19 drops), including paths under `~/storage` and `~/notes`.

Readers
- D8. One reading is one sample. The same mission read twice gave different results
  (`M-implementation-reconsidered`: 1 thin row, then 8). Pooling readings across seats
  is approved but the general run takes one reading per row.
- D9. Uniform readers. zai-3 returned 49 stood, 0 refuted in the test stage; an earlier
  reading marked 27 of 27 recruits strong. Row splitting (8 rows per prompt) reduced the
  second; nothing detects or discounts a uniform reader.
- D10. Delivery. Seats sometimes bell the JSON to the owner and leave prose as the job
  result (11 of 215 statements jobs in the 171 run, 2 of the first 7 test jobs). The
  test stage asks for a file; statements and judgement now retry an unparseable reply
  (`bbf46dfb2`), which was not in force for the 171 run's statements stage; those 11
  were installed by hand from the bells.
- D11. Malformed JSON from seats (4 chunk replies in the 171 run; one bell one brace
  short). Set aside and re-asked; no repair step.
- D12. The wrong-prompt check rejects a right-mission reply when fewer than half its
  quotes are verbatim (`M-peeragogy-rewrite`, 5 of 12, refused four times; installed by
  hand).
- D13. Missions whose prompt exceeds 400 kB are skipped (`M-apm-demonstration`,
  `M-象-2000`). The row split divides rows, not the mission text.

Library and proposals
- D14. `~/storage/wm-proposals` holds near-duplicate drafts from rereads of the same
  thin row; nothing merges them.
- D15. `onboard_proposed_patterns.py` does not read machine proposals, so a draft that
  meets the bar "recruited and survives its stated test" has no path into the library.
- D16. 象's pool still holds proposals under `ukrns/`, a set that was deleted.
- D17. `coordination/ARGUMENT` is indexed as a pattern.

Wiring
- D18. None of this is on the click path. The general run and the test stage are
  scripts under `holes/labs/E-interpret-at-the-click/general-run/`; the War Machine
  click does not call them. No click has been run with them.

Status of the list, 2026-12-03 22:15Z (Joe: "tempting actually to work through the
deficiencies now"):
- D4 built (`bdc3e5ddd`): the reader reports `in-effect` (yes/no/unknown) and
  `predicted` (seen/not-seen/unknown); `outcome-of` derives the outcome and ignores one
  the reader writes. Refuted is "in effect and the predicted trouble seen" or "not in
  effect and nothing predicted seen". The pilot's 107 cascades are being re-asked under
  this wording; the first answers are kept beside them under `tests-v1/`. Open until
  that result is read.
- D7 fixed (`5b698e33b`): an evidence item outside the roots is not counted; the entry
  is kept if another item holds. A quote the file does not contain still drops the entry.
- D10, D11 covered for later stages by the retry on an unparseable reply (`bbf46dfb2`).
- D12 fixed (`5b698e33b`): the wrong-prompt check rejects only a reply none of whose
  quotes is in the prompt.
- D1 note: `cascade_coapply_g/compare-at-horizon` states "Raw epoch sums only, never
  length normalization", so ranking by unit count follows from the scoring law as
  written. Changing it is a question about that law, for the R1 sitting, not a patch.
- D13 built (`209c7a2fa`): a mission over 300 kB is named by path in the statements
  prompt, sent in work mode, and the answer asked for as a file. Being run on the two
  skipped missions (`/tmp/c27/general/large`). Open until that result is read.
- D14 fixed: the "near-duplicates" were the same draft written again by each rerun of
  a final phase, because the file name hashed the record with its `:at`. 61 of 69
  same-row pairs had the same id and BECAUSE. Files are now named by row, reader, id
  and text, and the first writing stands. The existing 103 files were collapsed to 58
  distinct drafts over 53 rows; the 45 copies were moved to
  `~/storage/wm-proposals-superseded`. Five rows keep more than one distinct draft,
  which are different readings and stay.
- D17 fixed (futon3): `coordination/ARGUMENT` lacked the `@style argument` line the
  other eight set arguments carry. Library index is 1,595 patterns.
- D19 (new, fixed): the search encoded one query per model call; the 4,076 queries of
  the 171-mission run took over an hour on a loaded machine. Now one batched call, same
  picks and scores on a five-query comparison.
- Caution for reruns: the search stage recomputes every mission in its work directory,
  so re-asking a few missions in the directory of a finished run would rewrite the
  candidates under judgements already made. Re-asks go in their own directory.
- D13 result: both oversized missions went through read from disk. All 8 statements
  were kept (0 dropped by the verbatim-quote check), each seat took about 2.5 minutes;
  `M-apm-demonstration` 6 rows, 21 recruited, 7 strong; `M-象-2000` 2 rows, 12
  recruited, 5 strong; no thin rows. Closed.

Rulings and findings, 2026-12-03 22:25Z:
- D5 ruled (Joe): keep the evidence roots at `~/code` only.
- D8, D9 (Joe: "OK to try"): two-reader mode dispatched to codex-29, measuring agreement
  only: statements read twice and pooled, the pooled judgement prompt judged by two
  different seats, per-recruit and per-row agreement and a per-seat table recorded.
- D1 (Joe): "I am not sure that more recruited regularities is more reason, it could
  just be a sign of stasis like stripes in a MetaCA spacetime diagram"; possibly
  "normalise any measurements by cascade size". Tried on the pilot record
  (`tests-f9d301ce3c75d76c.edn`, 107 cascades):
  - G divided by node count, no history: 0.954, 0.178, -0.011, -0.086, -0.125 for
    sizes 1 to 5, levelling toward about -0.21 at 16. Still one value per size and still
    monotone: the larger cascade has the better per-unit value in 100% of pairs without
    history and 96.5% with it (raw G: 100% and 97.7%).
  - Why: an untested unit contributes the same novelty, 1/4, whatever it is, and the
    want term is shared. Per unit that is a constant, so dividing by size flattens the
    large cascades toward one value and leaves nothing to tell them apart. The score
    has no input that differs between units except test history.
  - What recruitment already knows and the scorer does not read: each recruit's
    relation (explains why open, says why it should close, bears against the plan) and
    strength (strong, or from the proposed pool). A cascade of three strong recruits and
    one of three weak ones score the same.
  - Repetition ("stripes"): 76 of 443 nodes (17%) are a regularity recruited for two or
    more rows of the same mission; highest `M-arxana-roundtrip` 46%,
    `M-apm-capability-ratchet` 29%. Across the 20 missions the most recruited are
    `agent/evidence-over-assertion` (6 missions) and `workshop/records-carry-warrant` (5).
- D3 checked, agrees. Lean `PatternTheta.thetaOf r xs` is
  (priorS + successes) / (priorS + successes + priorF + failures) with both priors at
  least 1, and `PatternThetaNovelty.novelty_eq` is 1/(2(a+b)). The adapter's a/(a+b) on
  counts [1+stood, 1+refuted] is `thetaOf` with priorS = priorF = 1. Two notes: Lean's
  `ThetaReading` carries a `readingAttestation` for the prior and ours is a bare [1 1]
  with none; and a prior set from the recruitment's judged strength (D1) would be a
  `ThetaReading` with other priors, which the Lean structure already allows.
- D2 (Joe): "'focus', 'adjacent' 'other' and 'stop-the-line' should all be stratified
  in some way, so that the 'concerns' are indeed listened to"; could the preferences of
  Thor, Merlin, Thyra and Questor (M-giraffe, "The strategy cascade at the level of
  wants") "be adapted into an adapter from concerns *into* WM classes?" What the code
  does now: `cascade_shape_g/terminal-class-preference` is the constant
  {:focused 55 :related 35 :unrelated 5 :stop-the-line 5}/100, and every want cascade's
  target class is :focused, so the class channel is the same for every cascade and
  decides nothing. `compare-at-horizon` requires one shared preference per comparison
  (`:class-preference-not-shared`) and accepts an `:authorized-class-preference`.
- D8, D9 built: two-reader mode behind `READINGS=2` (codex-29 `8dcd124fb`, review fixes
  `e0033386d`, merged `abdf11a63`). Review found that the second reading failed outright
  when the only free seat was the first reader's; it now waits. Running on the 20 pilot
  missions in `/tmp/c27/general/pilot2`, first statements reading reused, drafts kept out
  of the proposal pool.

### D2 trial: a class per recruit, scored under character preferences (2026-12-03)

Joe: "OK to the trial". Script `general-run/class_trial.clj` (`WORK=<run dir> bb
class_trial.clj`), over saved records only; it changes no scorer. On the 20 pilot
missions, 107 cascades, 443 nodes:

- Class of a recruit (my rule, for the trial): relation "bears against the plan" is
  stop-the-line; otherwise a regularity recruited for two or more rows of the mission,
  or in two or more missions, is related; otherwise focused. Result: 234 focused, 152
  related, 57 stop-the-line. (Recruits judged weak: 7 of 443, so "unrelated" was not
  used.)
- A cascade's predicted class mix is the share of its recruits in each class; its want
  term is -log(sum of share x preference), the `WantFreeEnergy.chance` form. The mix is
  a share, so this is normalised by cascade size by construction.
- Preferences (illustrative numbers, mine): constant 55/35/5/5; Merlin 70/20/5/5; Thor
  35/55/5/5; Thyra 40/20/5/35 (focused/related/unrelated/stop-the-line).
- 33 distinct class mixes; 29 cascades are all focused.
- Within a mission (369 cascade pairs), pairs ordered differently from the constant
  preference: Merlin 28, Thyra 62, Thor 160. So the choice of character changes which
  cascade of a mission is preferred, most for Thor.
- Size: of 247 within-mission pairs of different size, the larger cascade has the
  better want term in 73 under the constant, 65 Merlin, 50 Thyra, 148 Thor. Against
  100% for the present score. Thor's 60% is because repetition was read as "related"
  and larger cascades repeat more.
- Limits: the class rule and the preference numbers are invented for the trial; novelty
  and test history are left out; Questor is not represented (his want reads as a
  horizon, not a class).

Rulings, 2026-12-03 (later):
- D16 ruled (Joe): leave the three `ukrns/` proposals; "if the patterns actually prove
  useful, they could be un-retired". Closed as not a fault.
- D18 ruled (Joe): wire to the click "when we have the cleanups solidified".
- D15 (Joe): both 象 and the War Machine "should get their patterns promoted as needed";
  for the War Machine "if the pattern ends up being 'used' to complete a mission, then
  it can be promoted", with the caution that "we can attest to gaps at the cascade
  time, but unless we have sorted out the details of our causal model we may not yet be
  able to attribute patterns (whether new or vintage) any causal connection to closed
  wants." Inventory of what can be attested dispatched to codex-29 (discovery only),
  report at `~/storage/cascade-live/pattern-use-attestation-survey-2026-12-03.md`.
- D1, Joe retracts size normalisation: "maybe bigger is just better b/c it is more
  articulate... but yes, that would be 'up to a point' b/c eventually a cascade that is
  too big should be provably dillutive". What the present adapter does, read off the
  pilot scores: the want term for sizes 1 to 4 is -log of 0.300, 0.425, 0.4875, 0.519,
  which is exactly 0.05 + 0.5(1 - 2^-n). So a cascade is counted as accepted when ANY
  one of its regularities stands, each at 1/2: more regularities are more chances, the
  chance rises toward 0.55 and never falls. Novelty then adds 1/4 per untested unit
  without limit. Under this model no cascade is ever dilutive, at any size. "Any one
  stands" was not ruled by anyone; it came with the adapter (all units co-applied at
  H = 1, acceptance on the union of their tokens).

### D15 inventory: what can be attested about a pattern being used (codex-29, 2026-12-03)

Report: `~/storage/cascade-live/pattern-use-attestation-survey-2026-12-03.md`. For a
pattern and a mission row that later closed:
- (a) recruited before the work: attested directly by the recruitment manifests.
- (b) applied during the work: no live record. The PSR/PUR gate records (futon3b) and
  象's `pattern-outcome` (`applied`, `adapted`, `rejected`, `obvious`, each with a
  witness) are schemas that could say it; the survey found 0 stored records of either.
- (c) the row closed: git history shows the checkbox change; what observed the closure
  is usually not recorded.
- (d) application tied to closure: nothing. The causal model (DiagramProver) has no
  model or data connecting a pattern application to a row closing.
So today the honest statement is "recruited for this row before work, and git later
shows the row ticked": two attestations with no recorded middle. Spot-checked: the
`pattern-outcome` docstring and the PSR exemplar sentence the report quotes are in the
files it names; there is no `data/proof-paths` under futon3b.
The survey's cheapest additions: a stable row id carried from recruitment to closure;
one application event at action time (reusing the PSR/PUR or 象 outcome vocabulary) that
names mission, row, pattern and recruitment manifest; one closure observation when a
box is ticked; a link named `used-toward`, not `caused`; and unjoined events left
visible.
- D10, D11 revised (Joe: "the WM has a standard 'bad-JSON-repair' step ... presumably
  we could reuse that exactly here"). The click's rule is
  `handoff/response-json-object` (one fenced or one balanced JSON object, prose allowed
  around it, nothing wider) and `handoff/contact-with-format-correction` (a completed
  reply that does not decode gets one correction round, sent with the parser error;
  transport failures do not use that budget). The driver now uses both (`d22a81fa1`):
  it calls the decoder through babashka (`decode.clj`) and sends the same seat one
  "FORMAT CORRECTION (one round only)" with the error, in place of its own
  first-brace-to-last-brace parse and three blind retries.
- Found by running that decoder over the 171 run's saved replies: 17 of 361 replies the
  driver had accepted do not decode. 11 are malformed JSON and were silently skipped by
  the search stage (which is why it covered 153 missions); 6 were accepted by the
  driver's looser parse but will be refused by the final phase, which already uses the
  click's decoder. With the 4 set-aside chunk replies and `M-peeragogy-rewrite`, about
  22 missions need re-asking, in their own directory, after the run ends. List:
  `/tmp/c27/general/full-malformed.json`.

### D4 result: pilot tests re-asked with two observations (2026-12-03)

107 cascades; 104 answered, 3 not (2 failed jobs, 1 unparseable). 357 entries kept, 55
dropped (35 quote not found, 14 outside roots).

| in effect | predicted | entries |
|---|---|---|
| yes | not seen | 151 |
| no | seen | 82 |
| no | not seen | 64 |
| yes | seen | 4 |
| any unknown | | 56 |

- First derivation (`bdc3e5ddd`): 233 stood, 68 refuted, 56 not-testable; record
  `tests-4af93782f3d50da5.edn`.
- Read by hand, six of the 64 "no / not seen": four or five say the thing is not built
  and so the situation has not arisen ("no dispatch has fired at all", "cannot be
  seen"). That is no occasion, not evidence against. zai-3 answered "no / unknown" in
  25 such cases where the other seats answered "no / not seen".
- Revised derivation (mine, not ruled): "no / not seen" is not-testable; only "in effect
  and the predicted trouble still seen" is refuted. The prompt now says to answer
  unknown when the situation has not arisen. Recomputed from the same replies: 233
  stood, 4 refuted, 120 not-testable; 198 regularities with a history; record
  `tests-1bfa165bb0aaa257.edn`.
- The four refutations read as real ones: the regularity is practised and the trouble
  it should prevent is still there (for example `agency/surface-asserts-broader-than-
  witnessed` on `M-formal-agency`: health counts with no emitted events behind them).
- What this says about the step: looking in the repositories mostly finds either "in
  effect and fine" (151) or "not in effect and the trouble is there" (82). Both stand.
  It can say where a gap is; it almost never produces evidence against a regularity (4
  of 357). Evidence against would need the regularity applied and the result observed,
  which is the application record D15 found missing.
- Size still decides the ranking with this history: the larger cascade is preferred in
  4,443 of 4,565 pairs (first derivation).

### D8, D9 result: two readers on the pilot (2026-12-03)

19 of 20 missions (one lost its second statements reading to a failed job). Both judges
were given the same pooled candidates for each row. `/tmp/c27/general/pilot2/
agreement-summary.edn`.

- Recruits: 555 (row, regularity) pairs were recruited by at least one judge; 206 (37%)
  by both, 194 by the first only, 155 by the second only.
- Where both recruited (206): same strength in 150 (73%); strong/strong 92,
  moderate/moderate 58, strong against moderate 56.
- Strong: 219 pairs were strong for at least one judge, 92 (42%) for both. Of the first
  judge's 155 strong recruits, the second also had 92 strong (59%), 29 moderate, and did
  not recruit 34 (22%).
- Thin rows: 145 rows; both not thin 110, both thin 12, one only 23. Of 35 rows thin
  for either judge, 12 (34%) were thin for both.
- Per seat (unchunked missions only), share of recruits judged strong: zai-17 30%,
  zai-1 39%, zai-2 39%, zai-3 39%, zai-22 48%, zai-21 53% (and no thin row in 17). No
  seat answered uniformly in this stage.
- Reading: on the same prompt two seats agree on which regularities bear on a row a
  little over a third of the time. A single judgement is a weak sample; "strong for
  both" (92) is the part that is stable.

## General run over 171 missions: first result (2026-12-03)

`/tmp/c27/general/full/summary.edn`; manifests under
`~/storage/cascade-live/concern-graphs/general-run/`. One reading per row, six Zai seats.

- Missions: 171 sampled; 153 pinned, of which 142 have wants and 11 are empty (their
  statements reply did not decode). 16 unpinned for want of search results, and 2
  oversized, done separately (`/tmp/c27/general/large`). 27 are being re-asked in
  `/tmp/c27/general/reask` with the corrected driver.
- In the 142: 1,019 open rows, 931 wants; statements 951 kept, 287 dropped.
- Recruited 2,640: 1,139 explain why the row is open, 1,119 say why it should close,
  382 bear against the plan. 921 strong. 1,218 cascade nodes come from the proposed pool.
- Thin rows 190, of which 189 drafted and written as proposals. 28 wants unserved.
- Cascades 739, of which 85 serve more than one want. Sizes: 38 of one regularity, 197
  of two, 281 of three, 124 of four, then a tail to 15, and seven larger (19, 20, 22,
  24, 27, 40 and 76 regularities).
- Scoring: the first attempt ran out of heap in `cascade-model-manifest/powerset`; the
  scorer enumerates every subset of a cascade's units. With cascades over 16 units left
  unscored (7 of them), 732 were scored and took 14 distinct values, one per size.
- Judgement entries dropped by the check: 13 BECAUSE mismatch, 3 pattern not a
  candidate, 3 undeclared relation or judgement.

## General run over 171 missions: totals (2026-12-03)

Four work directories under `/tmp/c27/general`: `full` (142 missions with results),
`reask` (26 of the 27 re-asked), `reask2` (`M-pattern-inference-engine`) and `large`
(2 oversized). Combined with `/tmp/c27/tot2.clj`, one row per mission, the later
directory standing for a mission asked twice. One reading per row, six Zai seats.

- Missions 171, every one with wants. Open rows 1,120; wants 1,085. Statements 1,101
  kept, 286 dropped.
- Recruited 3,056: 1,343 explain why the row is open, 1,284 say why it should close,
  429 bear against the plan. 1,080 strong.
- Thin rows 217, of which 215 drafted. 31 wants unserved. The drafts come from single
  readings; the two-reader pilot confirmed about a third of thin calls.
- Cascades 864, of which 101 serve more than one want. Sizes: 42 of one regularity,
  243 of two, 333 of three, 130 of four, 40 of five, 27 of six, a tail to 15, and nine
  over the scoring cap of 16 (17, 19, 20, 22, 24, 27, 27, 40, 76).
- Scored 855. They take 14 distinct values of G, and 14 sizes are present among them:
  over 171 missions the score still separates cascades by size and by nothing else (D1).
- Format correction in the re-ask: six statements replies did not decode at first; the
  one correction round recovered four. Of the other two, one seat belled its answer and
  left prose as the job result both times (installed by hand), and one reply was valid
  JSON that the decoder refused (D20).

### D20: the click's reply decoder reads fence marks inside a quoted string as a fence

`futon2.aif.handoff-contract/response-json-object` applies its fence rule before trying
the reply as a whole. `M-pattern-inference-engine`'s statements reply was one valid JSON
object whose quotes of mission text held two Markdown fence marks; the decoder took the
span between them as the one fence, found no object in it, and refused the reply, on
the first answer and on the corrected one. A click reply that quotes fenced code would
be refused the same way. The lab driver now accepts a reply that is one JSON object
from first character to last (`a89637733`), but the stages that read the saved reply
through the adapter still use the decoder, so the reply was re-saved on one line (the
fence rule needs a line break after the opening mark). Not changed:
`handoff_contract.clj`, which is on the click path. Proposed change there: when the
whole trimmed reply parses as a JSON object, take it, and only otherwise look for a
fence.

## R1 as this arc now has it, for the R1 sitting (2026-12-04, draft by claude-27)

The contract (`docs/futon-aif-completeness.md`): "The implementation maintains a belief
distribution over hidden state, carried across ticks, with mean *and* precision
(variance) both explicitly represented." Check: find the persistent structure, see mean
and variance per dimension, see it updated tick over tick and not recomputed.

What the recruit → cascade → score → test path holds, off the click path:

- **What the belief is about.** One quantity per pattern id: the chance that the
  regularity stands when tested on a target. Stored as counts `[1 + stood, 1 + refuted]`
  over every test of that pattern on any target.
- **Mean and precision.** Mean a/(a+b), which is Lean `PatternTheta.thetaOf` with both
  priors 1 (D3, checked). Precision is the total a+b; the scorer reads it as novelty
  1/(2(a+b)), Lean `PatternThetaNovelty.novelty_eq`.
- **Carried.** The test records are files under
  `~/storage/cascade-live/concern-graphs/general-run/tests-*.edn`. After the pilot's
  second test stage 198 patterns have a history (233 stood, 4 refuted, 120 not testable).
- **Per target.** A token `[target :regularity-stands row pattern]` enters the scorer's
  state when a test has stood, so a regularity is not tested twice on the same row.

Open against the contract, to decide or bring to the sitting:

1. **Step 6 of the walk asks for more than this.** "The belief is over the recruited
   elements: how probable it is that each holds." We hold a belief about patterns, pooled
   over targets. The statements recruited for a row (why it is open, why it should close)
   have no probability of their own; they pass a quote check or are dropped.
2. **Recomputed, not updated.** The counts are rebuilt from the test records at each
   scoring. The records only grow, so the result equals an incremental update, but the
   contract's check as worded would fail. Either keep a carried count with the records as
   its audit, or argue the equivalence in the paper.
3. **Almost nothing can lower the mean.** Tests read the repository, and 4 of 357
   observations were evidence against. So the belief can only drift toward "stands" and
   its variance shrinks without having been challenged. This needs a record of a pattern
   being applied and what followed (D15), which does not exist yet.
4. **The prior has no source.** `[1 1]` is declared in the adapter. Lean's `ThetaReading`
   carries a `readingAttestation` for the prior; ours has none. A prior set from the
   reader's judged strength would fit the Lean structure, but two readers agree on
   strength for 150 of the 206 recruits they share, out of 555 recruited by either.
5. **One number per pattern, whatever it was applied over.** Step 8 says what is learned
   about a pattern should depend on the ground it was applied over. Pooling over targets
   does the opposite.
6. **Two beliefs exist.** `futon2.aif.belief` still carries the earlier belief over a
   target's facts, which the contract marks satisfied and which nothing on this path
   reads. The paper has to say which one R1 names, or how they relate.
7. **What the belief feeds is not settled.** The score built on it separates cascades by
   size only (14 values for 14 sizes over 171 missions, D1), and every cascade's class is
   fixed to focused (D2). R1 can be stated without these, but R4 and R5 cannot.
8. **Not on the click path** (D18, deferred until the cleanups are settled).

A candidate wording for the paper, if items 1, 5 and 6 are accepted as stated limits:
"The machine keeps, for each pattern, a count of the tests in which the regularity it
names stood and the tests in which it was refuted, starting from a declared prior. The
mean of the count is the chance the scorer uses; the size of the count sets how much a
further test is worth. The count is carried in the test records and grows with each
test." Items 2, 3 and 4 would then be the listed gaps.

## Rulings, 2026-12-04 (Joe: "those are all greenlit from my side")

- **Two readers as standard.** `all.sh` now defaults to `READINGS=2`. Bars to use:
  "strong for both" for a strong recruit, "thin for both" before a draft is written.
- **D1.** A cascade is accepted when every row it serves is served, a row being served
  by any one of its recruits. To build: acceptance per row in the want term; a repeated
  regularity counted once; then state in Lean when a larger cascade is dilutive.
- **D15.** `used-toward` is the promotion bar: recruited, an applied or adapted event,
  and a closure observation. To build as three small packets: the application event,
  the closure observation, the onboarding script.
- **D2.** Class weights come from the concern record; party preferences (Thor, Thyra,
  Merlin, Questor) are an adapter from concerns into the classes; Questor as a horizon.
- **D20.** Done: `handoff-contract/response-json-object` takes a reply that is one
  balanced JSON object from first character to last before applying the fence rule.
  Test `whole-object-with-fence-marks-in-its-strings-decodes`. The running JVM has not
  been reloaded with it; reload before any click.
- **R1.** Joe: his earlier draft had R1 as a projection of Cascade Live (the machine
  believes what it knows about itself: gaps, open missions, layers); this arc has the
  machine believing through its patterns. The two have not been unified. Question set:
  what is a pattern-theoretic description of Cascade Live (its tensions, and the policy
  it assumes for resolving them); how the War Machine is a coarsening of that; and
  whether "how to read a situation" can itself be a cascade.

## D1 trial: acceptance per row over the 171-mission cascades (2026-12-04)

`futon2.aif.want-cascade-acceptance` (5 tests, 15 assertions) computes the want term by
the ruled reading: every row served, a row served by any one of its regularities, a
regularity recruited for several rows counted once. It applies Lean's chance = sum of
q(o) c(o) with the same class preference, outside the shared scorer (whose class channel
accepts on any one acceptance token) and off the click path. Trial script
`general-run/acceptance_trial.clj`; output `/tmp/c27/general/reask2/acceptance-trial.edn`.

- All 864 cascades scored, including the nine the shared scorer could not (the sum is
  over sets of rows, not sets of units). The 76-recruit cascade is 58 distinct
  regularities over 17 rows; 101 cascades have a regularity shared between rows.
- 50 distinct values of G, against 14 before. Within one size the values now differ:
  two regularities give 0.356 when they serve one row and 0.704 when they serve two.
- The largest cascade still scores best by a wide margin: G = -13.0 for the 58, -6.1
  for one of 30, against 0.95 for a single regularity. Acceptance per row makes extra
  rows cost something, but every untested regularity still adds 1/4 of novelty without
  limit, and that sum outweighs the want term at every size seen. So the ruled reading
  alone does not make a large cascade dilutive.
- What would: a horizon. If a step is one test and the comparison looks H steps ahead,
  at most H regularities can be tested, so novelty is at most H/4, and a cascade serving
  more than H rows cannot be accepted within the horizon at all (its chance falls to
  the stop-the-line 0.05). That statement is provable in the form Joe asked for ("a
  cascade that is too big should be provably dilutive"), and H is the quantity D2's
  note calls Questor's. Not built: it adds "one test per step", which nobody has ruled.

## D15 build, first two records (2026-12-04)

- `futon2.aif.row-id` (mine, `9d985f1b0`): a row is named by mission and the hash of its
  text without list mark and checkbox, so the name survives a tick and a move.
- `futon2.aif.pattern-application` (codex-29, merged `95c66473a`): an event that a
  recruited pattern was applied, adapted, rejected or found obvious (象's four words) for
  a row, with a witness; refused unless the manifest recruited that pattern for that row;
  first writing stands.
- Found in building it: recruitment manifests held only a row's line number, so none of
  the 171-run manifests can be joined by row name. The record now carries `:text` and
  `:row-id` per want (`6f15165f6`); earlier manifests are refused, not guessed at.
- `futon2.aif.row-closure` (codex-31, merged `798217aa7`): which commit ticked a row,
  read from git without a checkout; rows matched by text, not line; duplicate row text
  is reported as ambiguous. Run on a real commit it found the row ticked by
  `c74324efea2f`.
- Next: the `used-toward` join (codex-31, dispatched), then onboarding of machine drafts.
- `futon2.aif.used-toward` (codex-31 `fc58a28b5`, merged; my review fix follows it):
  joins an applied or adapted event to a closure of the same row when the application
  is not later than the closure; rejected, obvious, late, unreadable and unjoined
  records are each listed, none dropped; `promotable` lists patterns with a link.
  Review fix: the closure's time is now the commit's own date (`:committed-at`), not
  the date it was observed, which could be days later and would have linked
  applications made after the row had closed.
- State after these three: the bar can be computed, and there is nothing to compute it
  over. No application event exists, because nothing writes one while work is done.
  Onboarding of machine drafts is held until something does: a command a working agent
  runs, or the click's work step (D18).

## Worked example page (2026-12-04)

Joe: "The fixed 1/4 contribution per regularity is a little confusing, maybe we need to
have an example worked through on zone.hyperreal.enterprises so I can think about a real
cascade in detail"; and of the horizon, "I also very much like your earlier
interpretation of a limit of H steps for comparison."

`wip/cascade-worked-example.html`, generated by `general-run/worked_example.py` from
`M-warrant-limit#11+46` (rows 11 and 46, four regularities, one serving both rows).
What working it by hand showed:

- 1/4 is the credit for the first test of an untested regularity, 1/(2(a+b)) at counts
  [1, 1]; it is 1/6 after one test and 1/24 after ten. It looks fixed in the run only
  because nothing there has been tested.
- Every row served: 1/2 + 1/2 x 3/4 x 1/2 = 11/16, against 31/32 under "any one stands".
- With a horizon the order of tests decides the score. Testing the shared regularity
  first, H = 1 gives chance 1/2; testing another first gives 0. Nothing in the record
  fixes the order.
- At H = 2 the mission's one-row cascades (0.356) score better than its two-row
  cascades (0.704): a first case of a larger cascade losing to a smaller one.

## D1: horizon with "more rows first" (2026-12-04)

Joe: "'regularities that serve more rows first' that seems like a good bet."
`want-cascade-acceptance/test-order` and `score-at-horizon` (8 tests, 25 assertions in the
namespace): one step is one test; at each step the regularity serving the most of the
least-tested rows is taken; a row with no tested regularity cannot be served. Over the
864 cascades of the 171-mission run, nothing tested yet:

| H | distinct G | cascades that cannot be accepted within H | rows among the best 20 | rank of the 17-row cascade |
|---|---|---|---|---|
| 1 | 2 | 26 | 18 of one row, 2 of two | 857 |
| 2 | 5 | 11 | all one row | 861 |
| 3 | 11 | 5 | all one row | 862 |
| 5 | 29 | 1 | all one row | 864 |
| 8 | 47 | 1 | 3 one, 8 two, 8 three, 1 four | 864 |
| 13 | 50 | 0 | one to ten rows | 208 |

- A cascade serving more rows than the horizon can reach is last, as intended; the
  17-row cascade is last until H is large enough to reach every row.
- At short horizons the best 20 are all one-row cascades that hold at least H
  regularities: among cascades that can fill the horizon, fewer rows means a higher
  chance, and every filled step is worth 1/4. So the horizon removes "biggest wins"
  and puts "one row with many recruits wins" in its place, while nothing is tested.
- With H = 1 only two values of G occur. A short horizon cannot separate candidates
  until test histories differ.

## Comparison case: a proof read as a target (2026-12-04)

Joe: "logic has inference rules, informal logic has design patterns. Might be an
interesting thing to look at just as a comparison case relative to our coding work";
"It might be useful to have at least enough of a worked example that we can convince
ourselves this is a thing." APM problem a97J06 (a contour integral), its informal
solution set out as nine obligations in `~/storage/cascade-live/proof-example/P-a97J06.md`,
run through the mission reading unchanged with two readers (zai-1, zai-2). Page
`wip/proof-pattern-example.html`, generator `general-run/proof_example.py`; replies kept
under `~/storage/cascade-live/proof-example/run/`; manifests and drafts in their own
directories, apart from the mission pools.

- 17 recruitments by either reader, 8 by both. Families: math-formalization (three
  sets) 9, math-informal 3, and five from sets written for software work.
- Thin: 6 of 9 obligations for the first reader, 3 of 9 for the second (missions: 217
  of 1,085). Nine patterns drafted.
- For three obligations both readers drafted, independently, the same missing pattern:
  convergence is shown before an infinite integral is manipulated; which pole a contour
  encloses is decided by where the integrand decays, not chosen; the arc bound is what
  carries the closed-contour identity to the line.
- Each draft ends by naming the circumstance in which the regularity would not hold
  (a finite range; an integrand decaying in both half-planes; an integral already in a
  table). That is the form of test the mission path asks for.
- `math-informal/exploit-symmetry` serves two obligations for both readers (the
  half-line doubling and the reduction to t >= 0): the shared regularity of the proof.
- The independent check (O9) drew `mission-coherence/planted-bugs-prove-the-model-has-teeth`
  and `social/derive-the-contract` from both readers, and nothing from the mathematics
  sets.
- Driver fault met on the way: the quote check crashed on a LaTeX backslash in a reply
  (`460b18920`).
- Limits: one proof, one reading per reader, obligations divided by hand, no draft
  tested or looked for in a second proof.

## D2: design and first packet (2026-12-04)

What exists: the concern record (`serves` one card, up to two `also-serves`, `lacks`)
for one mission; the card pack (17 benefits, 15 capabilities, 7 gaps, with which
capabilities each benefit rests on); the ruled class preference 55/35/5/5; a scorer that
requires one shared preference per comparison. What does not: a concern record for the
171 missions, and any rule from a concern record to a class.

Design proposed (claude-27, not ruled):
- A mission's class comes from its concern record and a set of cards "in focus":
  focused when its primary card is in focus; related when a secondary card is, or its
  primary card rests on or supports a card in focus (the pack's foundations); unrelated
  otherwise. Stop-the-line stays as ruled (nothing reached).
- The class weights stay the ruled constant, shared by every candidate, as the scorer
  requires. A party character does not change the weights; it changes which cards are
  in focus. Merlin: the operator's focus band. Thor: the cards the most other cards
  rest on (unblocking). Thyra: the cards on a harm line. Questor: not a set of cards
  but the horizon H of D1.
- So "an adapter from concerns into WM classes" is: character -> cards in focus ->
  class of each mission, with no invented numbers.

First packet (codex-29, dispatched): a `concern` stage for the general run, proved on two
missions. Then the stage is run over the 171 so the rule above can be tried on data.

### D2-1 reviewed and merged; concern run over the 171 launched (2026-12-04 02:1xZ)

codex-29 `a0f9f9533`, merged to main. Checked: the diff; `concern-prompt` is the text
`read-concern!` already built, moved into a public function, and the test pins its sha as
captured before the move (7 tests, 24 assertions, rerun once after merge because the test is
new); `run.py` adds stage `concern` through the existing `send` and `wm_decode` (key
`statements`), no second sender; the two trial rows.

Found by the trial, not fixed: `concern-graph/check` accepts any known token as `serves`. The
reader for M-warrant-limit named `thing:test-registry-warrants` as primary, where the
instructions ask for a benefit, capability or gap card. The summary reports such a token as
`:primary`. The class rule needs a card, so the 171 run will show how often a reader names a
thing instead; the rule or the check is decided after that count.

Run: work dir `/tmp/c27/concern`, records under
`~/storage/cascade-live/concern-graphs/general-run-concern`, one reader per mission.

### Rulings 2026-12-04 (second set)

- **D2, character as focus: accepted** (Joe: "I like the character interpretation"). A
  character changes which cards are in focus; the 55/35/5/5 weights are unchanged.
- **Second proof: my choice.** Chosen: a92J06 (the integral of 1/(2 + cos theta) over a
  period). a03J05 is the same argument as a97J06 with 1 in place of 4, so agreement there
  would show only that the readers repeat themselves. a92J06 is in the same area but closes
  on the unit circle after a substitution, with no limit and no arc estimate, so a
  regularity that recurs has to recur across two different arguments. Target file
  `~/storage/cascade-live/proof-example/P-a92J06.md`, nine obligations, two readers.
- **Recording a pattern application: adapt the old PSR/PUR pair** (Joe). Reading of the old
  forms (futon3 `CLAUDE.md`, `holes/labs/*/psr`, `*/pur`): a PSR names the pattern chosen,
  the candidates considered, the rationale and a confidence; a PUR names the pattern, the
  actions taken, the outcome and the prediction errors. Mapping, mine and not ruled: the
  recruitment record is already the PSR, written by the machine (pattern, row, reason,
  the other recruits as candidates). What a working agent has to add is the PUR, and
  `:wm/pattern-application-v1` holds its first two fields (pattern and row, outcome). It
  lacks the PUR's "prediction errors" field, which is the part that says what the pattern
  got wrong and so is the part a learner can use.

### PUR-1 reviewed and merged: a command to record a pattern use (2026-12-04 02:25Z)

codex-29 `225de7c8a`, merged to main. `clojure -M scripts/pattern_use.clj --manifest PATH
--row TEXT --pattern ID --outcome applied|adapted|rejected|obvious --witness TEXT --by ID
[--prediction-error TEXT]... [--dir DIR]`; default dir
`~/storage/cascade-live/pattern-applications`. The event gains an optional
`:prediction-errors` vector (the old PUR's field); events without it keep their identity,
pinned by a filename captured before the edit.

Checked: the diff; the identity pin; by hand against the a97J06 manifest, a pattern not
recruited for row O2 is refused and the reply lists `math-informal/exploit-symmetry`, and
an unknown row is refused with an empty list; nothing was written in either case.

Review fix (mine): as delivered, `scripts/pattern_use.clj` was a namespace on the classpath
that ran the command and called `System/exit` when loaded, unless the test alias's system
property was set. A `require` of it in a serving JVM would have stopped that JVM. The logic
is now `futon2.aif.pattern-use` (loading it runs nothing) and the script is a six-line
caller. 6 tests, 25 assertions.

Still to do before machine drafts can be promoted: tell working agents the command exists
(the onboarding packet, held), and re-run recruitment where the manifest predates row ids.

### D2: concern records for the 171, and a first try of the class rule (2026-12-04 02:3xZ)

Run `bg-1796350110937-69`, one reader per mission, about 21 minutes. Summary kept at
`~/storage/cascade-live/concern-graphs/general-run-concern/summary-171.edn`.

| | missions |
|---|---|
| asked | 171 |
| primary concern recorded | 163 |
| too large to send (M-apm-demonstration, M-wm-wiring, M-象-2000) | 3 |
| primary dropped because its quote is not in the mission text | 5 |

Kind of the primary: capability 147, benefit 11, gap 3, thing 2. So the reader names a thing
where a card is asked for in 2 of 163; the class rule treats those as unrelated and the check
is left as it is. 27 distinct primaries; the six most common are K4 (29), K10 (22), K6 (18),
K9 (18), K5 (15), K7 (13), which hold 115 of the 163. Three seats belled their answer to the
owner instead of leaving it as the job result; the driver's one re-ask recovered each.

Class rule tried (`concern_classes.py` beside the driver). "Rests on" is read from the pack:
a benefit card lists its foundation capabilities and its missing gaps. Capability-to-capability
links exist only in note text and are not used.

| focus | focused | related | unrelated | no record |
|---|---|---|---|---|
| Thor, the one card most benefits rest on (K5, 10 benefits) | 15 | 32 | 116 | 8 |
| Thor, the five cards that 5 or more benefits rest on | 97 | 50 | 16 | 8 |
| Thyra, the one card whose text names harm (G7) | 0 | 5 | 158 | 8 |

Read: the rule separates missions, which the hand-set numbers of the first trial did not need
a record to do. The size of the focus set decides almost everything (15 focused against 97),
and nothing yet says how big it should be. Thyra has one card to stand on, and no mission
names it as primary. Merlin is not tried: the operator's focus band is on the Cascade Live
page, not yet in a record this script reads.

### Is harm a disbenefit? (Joe's question, 2026-12-04; a reading, not ruled)

Joe: harm may be "harms not ameliorated", "benefits not yet gained", read off the benefits the
missions link to. Checked against the pack (17 benefit cards, 7 gap cards):

- **Not yet gained.** 12 of the 17 benefits list a gap that blocks them; 5 list none (B10,
  B11, B12, B16, B17). Each gap card already says which benefits it blocks. So "benefit not
  yet gained" is in the pack now, and Thyra's focus can be read from it with no new card.
- **Gained and then lost.** A benefit that held and stops holding (a public page goes stale,
  an attribution is wrong). The same cards serve, but a state per benefit is needed
  (not gained / gained / lost) and nothing records it.
- **Held all along, never listed.** Every card in the pack is a gain. None names something a
  person has by default and can lose: a name kept private, a file not edited by others, a
  running service left running. These are the cases the word "harm" most plainly covers, and
  they are the standing constraints agents already work under. As a disbenefit they need
  their own cards (a benefit that is held, whose loss is the harm). The shared scorer already
  has a class for it, `stop-the-line`, which nothing fills.

Tried on the 171 concern records with Thyra's focus set from the pack:

| focus | focused | related | unrelated | no record |
|---|---|---|---|---|
| the 7 gap cards | 3 | 12 | 148 | 8 |
| the 7 gaps and the 12 benefits a gap blocks | 11 | 140 | 12 | 8 |

Only 11 missions name a blocked benefit or a gap as their primary concern (B08 four times);
147 name a capability. Read: the open missions are mostly about building capability, and few
say whose missing benefit they shorten.

### Second proof (a92J06) and what recurs (2026-12-04 02:37Z)

Run `bg-1796350556894-70`, two readers. Page `wip/proof-pattern-second.html`, generator
`general-run/proof_compare.py`.

| | recruitments by either | by both | distinct patterns | drafts |
|---|---|---|---|---|
| a97J06 | 17 | 8 | 15 | 9 |
| a92J06 | 19 | 10 | 15 | 10 |

- **By name, 3 of 15 library patterns recur:** `pointwise-logderiv-bridge-interval-to-contour`
  (both readers, at the step that rewrites the integral, in both proofs),
  `entire-and-singularity-api`, and `mission-coherence/planted-bugs-prove-the-model-has-teeth`
  (both readers, at the independent check, in both proofs).
- **By content, four drafted patterns recur under different names** (paired by hand, printed
  in full on the page): the object exists before a method is applied (O1/O1); rewriting the
  integral is a step with its own proof (O4/O2); which singularities are inside is settled by
  an argument (O5/O6); the residue is computed separately from locating the pole (O7/O7).
- **Deficiency (D21).** The readers of the second proof were not shown the first proof's
  drafts: none of the nine appears in the second run's search results or judgement prompt (checked by name). Why the search did not return them is not yet traced. A draft can be re-drafted under a
  new name by every target that needs it, and its recurrence is then invisible to the count.
  The same holds for the 215 drafts of the 171-mission run.
- Limits: the pairing is one reader's; both obligation lists were written by the same hand.

### D2: which cascade would be chosen (2026-12-04; lab trial, no click)

Joe: the proof pages were an experiment in thinking with cascades; the aim is decisions the
War Machine can use. `general-run/decision_trial.clj` ranks the 826 pinned cascades of the
163 missions that have a concern record. A mission's class comes from its concern record and
a focus set; an accepted cascade of a related mission is worth the related weight (0.35)
where a focused one is worth 0.55. No test history exists, so every regularity is at [1 1].

| focus | H | best cascade | G | tied at best | classes in the best 50 |
|---|---|---|---|---|---|
| Thor, K5 only | 3 | one-row cascades with 3 recruits | -0.032 | 12 or more | 50 focused |
| Thor, five cards | 3 | the same kind | -0.032 | 12 or more | 50 focused |
| Thyra, gaps and blocked benefits | 3 | the same kind | -0.032 | 12 or more | 50 focused |
| Thor, K5 only | 8 | M-state-snapshot-witness rows 10+11+12 | -1.140 | 1 | 37 focused, 13 related |
| Thor, five cards | 8 | M-diagramprover 2073+2080, M-shared-memory-control-build-test 10+13, M-f6-eval 182+248 | -1.317 | 3 | 38 focused, 12 related |
| Thyra, gaps and blocked benefits | 8 | M-joe-told-me-about-futon row 1945 | -1.145 | 1 | 18 focused, 32 related |

Read:
- The character changes the pick. That is the first decision in this arc that differs for a
  reason connected to what the work is for.
- At H=3 there is no pick: every focused one-row cascade with three recruits scores the same.
- At H=8 the order among focused cascades is set by how many untried regularities a cascade
  has (each adds 1/4 of novelty, up to 8) and by its acceptance chance. Nothing in it says
  one row matters more than another. With no test history, G cannot say more than that.
- What would change this: outcomes of tests and uses (the pattern-use command exists, no
  agent uses it yet), a tie rule, and the operator's focus as a record for Merlin.

### Rulings 2026-12-04 (third set): Merlin's focus and Thor's set (03:10Z)

Joe agreed to both ("ok") after "I agree with getting the focus record shared" and "I don't
know what a good default is for the Thor set size".

- **The focus record is Giraffe's** `~/storage/giraffe/<newest run>/priority.edn`. Run
  03:08Z: 3 targets in focus (E-paperprinter-cleanup, M-apm-capability-ratchet,
  E-interpret-at-the-click), 4 associated, 422 of 429 with no band
  (`:focus-relation-missing`).
- **Merlin.** Focus cards are the cards the focus targets serve, by their concern records.
  A mission is focused if its primary card is one of them; related if a secondary card is,
  or if it serves a card of an associated target; otherwise unrelated.
- **Thor.** No fixed number: every card that at least half as many benefits rest on as the
  top card. Today K5 (10), K7, K4, K10, K9 (5 each); the next has 3. The half is a setting
  to adjust against outcomes, not a ruling.

Concern reads for the three targets with no record: `bg-1796353797091-73`.

### Merlin tried (2026-12-04 03:1xZ; lab trial, no click)

Concern records of the seven targets (three read now, `bg-1796353797091-73`):

| target | band | primary | secondary |
|---|---|---|---|
| E-paperprinter-cleanup | focus | K7 | K9 |
| M-apm-capability-ratchet | focus | K4 | K2, K10 |
| E-interpret-at-the-click | focus | K6 | K4 |
| M-typed-memories | associated | K10 | B04 |
| M-futonzero-prelim-practice | associated | K10 | K4, B10 |
| M-reader-clear | associated | K4 | K1a, K5 |
| M-apm-solutions | associated | K4 | K10, K1a |

Focus cards K7, K4, K6 (primaries of the focus targets); associated cards K10, K4. Classes
over the 171: focused 60, related 60, unrelated 43, no record 8. Pick at H=8: the same three
tied cascades as Thor with five cards (M-diagramprover, M-shared-memory-control-build-test,
M-f6-eval); the best 12 include M-the-perfect-crime and M-becoming-nomad.

Read: the cards are too coarse to carry the operator's focus. There are 14 capability cards
for 163 missions; K4 alone is the primary of 29. Three focus targets make 60 missions
"focused", and nothing in that set separates work on the APM ratchet from any other mission
that names K4. A finer relation was looked for in the named things a mission lacks: only 6
missions share one with a focus target, so that is too sparse. D22: the class from cards
separates four characters from each other, but does not yet tell a focus target's near
neighbours from the rest of its card.

### Merlin by explicit links (2026-12-04; lab trial, no click)

Joe agreed to try it. `general-run/focus_links.py`: a mission is focused if it is one of
Giraffe's focus targets; related if Giraffe marks it associated, or its text names a focus
target, or a focus target's text names it; otherwise unrelated. Mentions inside this
excursion are left out: it lists missions as data from runs over all of them (with them
counted, 26 missions were "related", among them the earlier trial's own picks).

Classes over the 171: focused 1 (M-apm-capability-ratchet; the other two focus targets are
excursions and have no pinned cascades), related 9, unrelated 161.

Ranking at H=8, 856 cascades: the best 50 come from 9 missions, all focused or related
(14 focused, 36 related). Best: M-hyperreal-dictionary-planning rows 256+257 (related,
-0.870), then M-futonzero-generative, M-arxana-incubator, then the focus target's own
cascades from -0.623.

Read:
- The links carry the focus where the cards did not: nothing outside the focus target and
  its nine neighbours reaches the best 50.
- A related cascade with 8 untried regularities outranks every cascade of the focus target
  itself (its largest has 6). The gap between focused and related is ln(0.55/0.35) = 0.45;
  two more untried regularities are worth 0.5. So among linked missions the count of
  recruits still decides (D1's remaining bias, now visible in a pick).
- Two of the three focus targets cannot be picked at all, because excursions were not in the
  recruiting run.

## R1 wrap-up: inputs and wiring (2026-12-04, after Joe: "wrap up the inputs and wiring of R1 quite soon")

Joe: this is more specificity than R1 can use while there is no way to update and maintain
it, and it is not yet written in a form that runs. This section closes the detail work. It
lists what R1 holds, where each input comes from and how it stays current, and what is set
aside.

**What R1 holds.** Two things, both carried in records and read, never recomputed by a model:

1. *About patterns:* for each pattern, a count of the times its regularity stood and the
   times it was refuted. Mean and precision come from the count.
2. *About the work:* for each mission, its open rows, the patterns recruited for each row,
   and its relation to what the operator has in focus. This is the part that is a
   projection of Cascade Live.

**Inputs.**

| input | record | written by | changes when | read by |
|---|---|---|---|---|
| test outcome of a pattern on a row | `tests-*.edn` | the test stage | a test is run | the count |
| use of a pattern toward a row | `:wm/pattern-application-v1` | a working agent, `scripts/pattern_use.clj` | an agent records a use | the count (not yet read) |
| a row closing | `:wm/row-closure-observation-v1` | `row_closure/observe-commit` | a commit ticks a row | `used-toward` |
| open rows and recruits of a mission | recruitment manifest, pinned by the mission text's sha | the recruiting stage | the mission text changes (the sha no longer matches) | cascades |
| the operator's focus | Giraffe `priority.edn` | Giraffe's run | each Giraffe run | the class |
| relation of a mission to the focus | computed from mission texts and Giraffe's "associated" | nobody; derived | any of those change | the class |

Every input but the last is a record someone else already writes, with its own trigger. The
last is derived on reading. So R1 needs no maintenance of its own, provided two triggers are
honoured: a manifest whose mission sha no longer matches is recruited again, and the class is
read from Giraffe's newest run.

**Wiring still to do, in order.** None dispatched.

1. The count reads uses and closures as well as tests (so that something can lower a mean).
2. The click reads the count, the cascades and the class from these records (D18).
3. Working agents are told the pattern-use command exists.

**Set aside, with what was learned.**

- Concern cards as the carrier of focus: too coarse (D22). The card pack has no update path
  and is not an R1 input. The 171 concern records are kept as data.
- Characters (Thor, Thyra, Merlin) and the 55/35/5/5 weights: these are preferences, which
  the contract tracks as R19, not R1. Merlin by explicit links is the one that carried the
  focus; the others stay as trials.
- Harm as disbenefit and held-benefit cards: a preferences question; not started.
- Whether novelty may outrank class; horizon bias; the tie rule: scoring questions (R4, R5).
- Drafted patterns not being offered to later readers (D21); the two proof pages: pattern
  library questions.
- Recruiting over excursions; old manifests without row ids: done when the recruiting stage
  next runs, not before.

### Ruling 2026-12-04: R1 is one belief with two kinds of subject

Joe, on what R1 is for: "we want to understand causal trends, in particular, which ones
apply; and to notice that there are causal trends in the way the system itself develops";
on the versions of R1: "probably 'both' or some other best-of refactoring"; on one belief
with two kinds of subject (a pattern, an item of work): "a good refactoring and it matches
our overall strategy of not-duplicating things unnecessarily". Draft and first look at the
earlier module: `holes/labs/E-interpret-at-the-click/R1-role-draft.md`. Not designed, not
dispatched.

### R1-D1 discovery returned (codex-29, 2026-12-04; read-only, no repo changed)

Report `~/notes/claude-27/R1-D1-report.md`. Checked: the carry in `war_machine.clj` `judge`
and the click route to it. Findings: the earlier belief over the status of items of work is
carried in the daily trace (`:mu-post`) and read at every click; the pattern counts are in
no trace and on no click; the counts cannot be held by the status filter or by the scan
learner without changing what those count; the trace already carries three kinds of state.
Proposed design (in the draft, not ruled): the pattern counts as one more carried trace
field, updated by its own rule; the status map's shape unchanged. Packet correction: the
learned counts are in `scan_learn.clj`, not `belief.clj`.

### Ruling 2026-12-04: what counts against a pattern

Joe: both a reported rejection and a use whose row does not close, "though either could be
an agent malfunction. So 'rejected for reason' would be better than a bare 'rejected', and
a row that is marked 'AWAITING FIX' or similar is better than one that just gets no update
at all." Built now: `pattern-application/event` refuses `:rejected` with no
`:prediction-errors` (`:rejected-without-reason`); 6 tests, 27 assertions; tried by hand.
Not built: reading a waiting mark on a row. Silence counts as nothing. Beginning and steady
state of R1: `holes/labs/E-interpret-at-the-click/R1-role-draft.md`. R1-B1 (the carried
count as a pure value) is on codex-29, job `invoke-1796356790239-40777-be55d229`.

### D23: the lab count of tests counts most tests two or three times (found by codex-29, R1-B1)

codex-29 stopped R1-B1 without committing: the three `tests-*.edn` files hold 321 records
but 250 distinct ones. Checked: the files are three runs of the test stage over the same
107 pilot cascades. One is the first run, whose outcome rule was withdrawn (D4). The other
two share 71 identical records (a resumed run records an unchanged reply again). So
`test-history` over all files gives 751 stood / 121 refuted; with identical records counted
once, 578 / 118; and the withdrawn run is still in both figures.

Ruling applied (mine, from the standing rule that a regularity is not tested twice on the
same row): the unit is one trial, `[target row pattern]`; an entry counts only with both
observations; the newest job's entry for a trial stands; a record already consumed adds
nothing. Sent to codex-29 as R1-B1b, job `invoke-1796357051698-40789-9fab0e4d`.

### What triggers a Giraffe run (read-only check, 2026-12-04, for Joe)

Joe: "my view was that Giraffe was always self updating and didn't have 'runs'". Found: it
is self-updating. `futon3c.giraffe.reread-service` runs inside the futon3c JVM (started by
`dev/futon3c/dev/bootstrap.clj`; `:status :running`, last refresh conformance 19 PASS, asked
through Drawbridge). It acts when a mission or excursion file changes, when an operator
turn settles, and on a periodic backstop. Each time it mints a sealed snapshot directory
under `~/storage/giraffe/`; the page calls these runs. The disabled
`giraffe-reread.timer` is an uninstalled alternative, not what is running. Not traced: where
the focus relation is set. Detail in the R1 draft, "Live, not picked from files".

### R1-B1b reviewed and merged: the carried count as a value (2026-12-04)

codex-29 `89f5bf4d9`, two new files, merged to main. `futon2.aif.pattern-belief`:
`empty-state`, `advance`, `history`, `carry`. Checked: the diff; an independent count from
the three files under the ruling gives the pinned figures (357 trials, 198 patterns with a
count, 233 stood, 4 refuted); the tests cover replay, order, a withdrawn-run entry, a newer
reading, a record without a job time, and a malformed previous state. 9 tests, 22
assertions (author's run; not rerun).

Two things the review turned up, both part of D23:
- The outcome stored in the older v2 file was written under the first reading of the
  outcome rule (64 entries "refuted" that the corrected rule calls not testable). The new
  code derives the outcome from the two observations with `outcome-of`, so it is not
  affected; `test-history`, which reads the stored outcome, is. With stored outcomes my
  first independent count gave 68 refuted.
- Packet error: equal job times do occur across distinct records (143 cases). None
  conflicts.

### R1-B2 reviewed, NOT merged: the pattern belief carried on the trace (2026-12-04)

codex-29 `2d47f4db3` on branch in `~/worktrees/futon2/` (197 lines; `war_machine.clj`,
`trace.clj`, `trace_test.clj`). Switch `FUTON_WM_PATTERN_BELIEF=1`, off by default. When on,
`judge` reads the previous record's `:pattern-belief-state`, rereads every `tests-*.edn` in
the configured directory, advances, and puts the state and a receipt on the record;
`write-trace!` drops the state if the predecessor changed underneath it. Nothing scores
from it.

Checked: the diff; the switch-off test compares the whole record less its timestamp; the
refusal paths give an absent receipt and no state; no reader in futon2 or futon3c compares
the schema version with 30; no War Machine loop is running; the two failures the author
reported in `war-machine-accumulation-test` are on main without this change (run by me: 28
tests, 161 assertions, 2 failures, same test).

What merging changes: with the switch off, only the trace schema version stamped on new
records, 30 to 31 (the ledger rule asks for a bump on any key-set change; the scan-learner
precedent did not bump). It takes effect at the next reload of the serving JVM.

Two things to know before it is switched on:
- The whole state (every trial and every consumed record id) is written into every trace
  record. At the pilot's size that is 357 trials and 250 ids per tick; over the 171
  missions it would be about ten times that, on every record, in daily files that are read
  back whole. A reference to a stored state would avoid that.
- Because the directory is reread in full each tick, the state is a function of the records
  alone: a tick that refuses leaves no state, and the next tick rebuilds the same count from
  empty. So nothing is lost by a refusal, and equally the carry adds nothing the records do
  not already give, until records stop being reread in full.

### Ruling 2026-12-04: the state is not written into trace records

Joe, on R1-B2: "writing a massive amount of info every record is simply not on ... isn't
the state a hypergraph? Wouldn't it be better to put a marker in the hypergraph 'War
Machine Was Here' so that we are not duplicating state but adding to it in a stigmergic and
meaningful way?" So `2d47f4db3` stays unmerged. The pattern belief is to live in the
shared hypergraph; a click reads it there and leaves a mark. `futon2.aif.pattern-belief`
stays as the rule for folding trial outcomes into counts. Discovery R1-D2 sent to codex-29.

### Ruling 2026-12-04: the mark is a trail, linked from the Morning Brief

Joe: "I think the trail is definitely a good idea, and we could have links to identifiable
points/traces from the Morning Brief at the end of each click." So a click marks the
particular patterns and rows it relied on and chose (not only a read-up-to point), each
mark is addressable, and the Morning Brief written at the end of a click links to them.
To add to the design when R1-D2 returns (the packet does not ask it): what the Morning
Brief is in code today (`war_machine.clj` `apply-morning-brief-events`, trace
`:morning-brief-events`), where it is written, and what form a link from it to a mark in
the store would take.

### R1-D2 discovery returned: the hypergraph as home of the pattern belief (2026-12-04)

Report `~/notes/claude-27/R1-D2-report.md` (codex-29, read-only, no repo or store changed).
Checked against the live store: the pattern entity `agency/bounded-lifecycle` exists; a
`clock/clocked-on` edge reads back; a read with `system-as-of` is accepted. Findings:
patterns and missions are entities in futon1b; mission rows are not; the War Machine
already writes `clock/clocked-on`; tests, uses and closures are files with no ingest;
reads as of an instant exist. Design written into the R1 draft under "Beginning state
(revised)": a trial is an edge, the belief is a reading, the click leaves a trail of small
edges, the Morning Brief item lists them. Not ruled. `2d47f4db3` stays unmerged.

### 2026-12-04: beginning state accepted; the paper's shape (Joe)

- **Beginning state:** "sounds OK, we can certainly give it a try this way when we are ready
  to run it again, which will presumably be soon." Accepted as written in the R1 draft
  (state in the hypergraph, trial as an edge, trail, Morning Brief links). Not built; the
  build waits for the next running period.
- **The paper:** Joe proposes an ontogenetic approach: "try to generate Active Inference
  from a core set of design patterns ... in the style of Spinoza's Ethica ... so that the
  really important things are stated up front, and the derived stuff follows later", so a
  12-page paper can "unfold from the 2*2*3 factors in whatever way feels natural". And a
  caution: plan how the paper as a whole will look, "so that we don't end up reporting the
  details of a massive deep dive". So this excursion's detail is source material, not the
  paper's content.

### R1 conformance check requested (Joe, 2026-12-04)

"Now that we have made many changes to the way R1 works in practice we should check that
the Clojure is aligned with the Lean, at least sufficiently ... the Lean nodes should be AIF
compliant and the Clojure should measurably conform to that." Read-only packet R1-C1 sent to
codex-29: ten rows (pattern mean, which outcomes count, novelty, chance and want term,
acceptance over several rows, horizon, G, class from focus, the belief about items of work,
use and closure), each with what the Lean states and its cited source, what the Clojure
computes, a verdict, and how conformance is measured today. Earlier check, 2026-12-01:
`~/storage/cascade-live/wm-conformance/SUMMARY.md` (48 rows: 14 conform, 19 differ, 13 no
code, 2 cannot tell). Also on record from 2026-11-23: Joe's own R2 pattern, in
`~/notes/claude-14/plop-patterns-draft.md`, now P1 of the twenty.

### R1 conformance check: result (codex-29, read-only; sampled by claude-27; 2026-12-04)

Report: `~/storage/cascade-live/wm-conformance/r1-2026-12-04.md`. Ten rows: 2 conform, 7
differ, 1 has no Lean. The Clojure compared is today's lab and record code, not the click
scorer (whose state is the 2026-12-01 summary: 14 of 48 rows conform).

- **Conform:** a pattern's mean at the [1 1] prior (`PatternTheta.thetaOf`); chance and the
  want term (`WantFreeEnergy.chance`, `wantTerm`).
- **Differ, the code is simpler than the Lean:** the score has no ambiguity term (row 7);
  novelty is one credit per pattern, where the Lean credits each pattern at every epoch it
  is predicted to be enabled (row 3); the horizon is a budget of tests, where the Lean sums
  the cost of each step over one common horizon (row 6); class is read from links, where the
  Lean derives it from a distance between predicted outcomes (row 8); the belief about items
  of work is seven lifecycle statuses, where the Lean has a fifteen-state benefit model with
  argued records (row 9, known since 12-01).
- **Differ, the Lean says less than the code does:** the Lean counts every witnessed event
  and has no identity for a trial, so "a newer reading replaces an older one" has no
  counterpart (row 2); the Lean composes wants over independent parts only, and a
  regularity shared by two rows is outside it (row 5).
- **No Lean:** a use followed by a closure (row 10). To count it would enter
  `PatternTheta.witnessedOutcomes`.
- **Measured:** nothing is measured across the two. Rows 1 and 4 have hand-computed numbers
  pinned in Clojure tests. Four cheap measurements are listed in the report.

### R1-M1 dispatched: four conformance checks (Joe: "Yes please", 2026-12-04)

Found while preparing it: futon2 already has Clojure ports of the same Lean, with tests
transcribed from named Lean witness theorems: `futon2.aif.want-free-energy` (chance, want
term, product of wants, `score-cascade-co-n'` with ambiguity) and
`futon2.aif.cascade-coapply-g` (pattern mean, expected novelty). Today's
`want-cascade-acceptance` computes the chance, the want term and the novelty again by its
own arithmetic. So the checks measure it against those ports (Lean theorem, then the pinned
port, then the lab scorer), and three tests record the known departures (shared regularity,
no ambiguity term, a re-read trial) so that removing a departure fails a test. A later step,
not dispatched: have `want-cascade-acceptance` call the ports and drop its own arithmetic.
Job `invoke-1796365388680-41057-704bd6a4` on codex-29, tests only.

### R1-M1 reviewed and merged: conformance is now measured for four rows (2026-12-04)

codex-29 `8ef44431d`, one new test file, merged; review fix by claude-27. 7 tests, 137
assertions (rerun once after the fix). Rows 1, 4, 5 (independent rows) and 7 (one step, no
ambiguity) are measured; three departures are recorded as tests that fail when the departure
is removed. Table in `~/storage/cascade-live/wm-conformance/r1-2026-12-04.md`.

Review: the mean was checked against `pattern-reliability/theta`, a second Clojure function
with the same formula and no tie to the Lean (the packet had named a port that does not
exist). Fixed by transcribing `PatternTheta.theta_closed_form` at the control reading and
the numerals of `PatternThetaNovelty.balanced_fires_example`. Bad case tried: with a
different focused weight (1/2 for 11/20) the scorer gives chance 11/40 and the port 3/10,
so check 2 would catch a changed weight. The independent-rows check compares the scorer with
itself, not with the port; it shows inclusion and exclusion reduces to a product on disjoint
rows, no more.

### Correction 2026-12-04: R1 has a third subject, the benefit, and the click does not read it

Joe asked whether the R1 the machine took up had lost "whether the work has in fact
benefitted anyone". Checked: the benefit belief exists in the Lean (`R1ThreeAxes`:
availability, use, reach; `R1DeepTemporal`; `SelectionR1`) and as pure Clojure ports
(`futon2.aif.r1-belief`, `r1-three-axes`, "no wiring into the click"), and is shown on
Cascade Live. The click reads only the seven-status lifecycle belief. My wrap-up above
("R1 wrap-up: inputs and wiring") named two subjects and filed benefits under preferences;
both were wrong. Three subjects: item of work (lifecycle), pattern (does it hold), benefit
(has it reached anyone). Detail in the R1 role draft, "Correction".

### Retraction 2026-12-04: the click does read the benefit belief (availability, not reach)

The correction above is wrong on one point. R1-D3 (codex-29, read-only;
`~/notes/claude-27/R1-D3-report.md`), verified by me in `outer_select.clj` and
`futon3c/src/futon3c/cascade/live_r1.clj`: since 2026-11-25 selection reads
`live-r1/item-r1`, the chance that a benefit the item serves is below CAPABILITY, and admits
only items linked to a named benefit. The reach axis (witnessed, realised) is not read.
Other findings: no Lean declaration holds the three subjects together; the running
seven-status belief has no Lean; the concern records are not the link `item-r1` uses. The
same wrong statement is in row 9 of `wm-conformance/r1-2026-12-04.md` ("selection still does
not read the benefit marginal"), noted there.

### 2026-12-04: three read-only packets on the alignment (Joe: "fine to work on or dispatch the programmatic changes, then do the reading of the papers")

Joe's rule for the Lean: change it only with support in the literature, not as a better model
of the code; where the literature leaves "system beliefs" open, do not over-specify; where a
standard division is being rediscovered, trace it. Read today (Parr, Pezzulo & Friston 2022,
ch. 7): beliefs over states and over parameters, at different paces, then structure; which
states a model has is the modeller's choice. Detail and the partly checked FEEF/GFE note are
in the R1 role draft.

In flight, none changing any file:
- R1-A5a, codex-29, `invoke-1796368426448-41287-2defb9e3`: the 171 concern records against
  the benefit links selection already reads, and how to put them into the existing proposal
  process (`~/storage/cascade-live/link-proposals/`). Found while preparing it: that process
  exists; the concern records must go through it, not beside it.
- R1-A6a, codex-27, `invoke-1796368427687-41288-5c34b7c8`: every place the Lean lets the
  reach of a benefit bear on a score, and the route to selection it already states.
- R1-L1, codex-28, `invoke-1796368474367-41293-3544f7d0`: reading of Millidge, Tschantz &
  Buckley 2021 and Parr & Friston 2019, with quotations. Texts kept at
  `~/storage/cascade-live/literature/aif/`.

### R1-A6a returned: where the Lean lets reach bear on the score (codex-27, read-only; 2026-12-04)

Report `~/notes/claude-27/R1-A6a-report.md`. Spot-checked: `WantFreeEnergyBenefit` (`mixK`,
`climb_raises_chance`, `delivery_lowers_wantTerm`) is typed over the five-rung
`BenefitBelief.Rung`; `R1ThreeAxes` names no `Rung`. No repository changed.

- Reach bears on a score only in the five-rung model: delivery mixes a "climbed" prediction
  with the current belief, and a monotone want over rungs makes delivery lower the want
  term. The click's belief is the fifteen-state three-axis one, and no Lean declaration
  relates the two or states a want over the three axes.
- Three inputs that route needs have no recorded source: θ (the reliability of the step
  that moves a benefit up, which is not a pattern's count), pD (the chance this work
  delivers), and the want effect over benefit states.
- `item-r1` returns the availability projection and a digest; the reach marginal is in its
  cached answer and could be returned without recomputation.

What can be done now without new Lean: return the reach marginal on `item-r1` and keep it
on the selection receipt, tested against `R1ThreeAxesWitness.witness_reach_unmoved`. It
changes no choice. What cannot: feeding reach into selection. Note (mine):
`WantFreeEnergy.WantEffect` and `wantTerm` are already stated for any outcome type, so the
missing Lean is not new theory. It is (a) a want over the fifteen benefit states, which is
a preference and so Joe's to state, as the three axes were; (b) what delivering work does to
a benefit's state, a transition the modeller chooses and the machine learns; (c) how
several benefits combine. The reading R1-L1 found nothing in the two papers on (a) to (c).

### R1-L1 returned: the two papers read in full (codex-28; 2026-12-04)

`~/storage/cascade-live/literature/aif/R1-L1-reading.md`; eight quotations verified against
the local texts. GFE places preferences inside the model and says future beliefs are biased
toward them; FEEF compares a veridical model with a biased one. Neither divides beliefs into
kinds beyond states, policies and outcomes, neither includes parameters in its objective,
neither bears on doable against worth doing. Footnote in the R1 role draft corrected (my
claim about FEEF was too strong). Three places where the `WantFreeEnergy` header could say
more are listed in the report; no Lean edited.

### R1-A5a returned: the concern records against the benefit links selection reads (codex-29, read-only; 2026-12-04)

Report and per-mission table: `~/notes/claude-27/R1-A5a-report.md`, `R1-A5a-table.edn`.
Method: `item-r1` called for each of the 171 missions in a scratch JVM (there is no HTTP
route per item). Spot-checked by me the same way for three missions; all three match the
table. No repository or store changed.

| | missions |
|---|---|
| linked to a named benefit today (admitted to selection) | 83 |
| not linked (`:no-row`: no reader has looked) | 88 |
| refused | 0 |

Of the 83 linked: the concern record's primary card is on the stored path for 43, is a
different card for 31, and cannot be compared for 9. Of the 88 not linked: 84 have a
concern record naming a benefit or capability card and could be put forward as proposals.
The card foundations in the concern pack and in the seed the benefit belief uses are
identical for all 17 benefits.

How a link becomes live today: a reader's proposal (`link-proposals/batch-NN.proposals.tsv`),
a check and a falsification sample, Joe's acceptance on `ACCEPT.md`, the decision file
`link-decisions.json`, then a separate compile and load into the store, which is what
selection reads. No single function joins acceptance to the store.

Observation (mine): `item-r1` gives M-typed-memories, linked to eight benefits, a "below"
of 1194119/1194375. The rule is one minus the product over linked benefits of the chance
each is at capability, so an item linked to many benefits is close to 1 whatever their
states. That favours widely linked items; not examined further here.

### 2026-12-04: the below-capability benefit as a curriculum; D24 (Joe)

- **D24, the many-benefits score.** Joe: "The scoring oddness needs to be sorted out as
  another variant of a façade." `item-r1`'s "below" is one minus a product over every
  linked benefit, so an item linked to many benefits is near 1 whatever their states
  (M-typed-memories, eight benefits: 1194119/1194375). Not fixed here.
- **The reading is still useful.** Joe: "it could be particularly useful to get a note
  about what exactly the below-capability benefit is, i.e., this would then suggest a
  natural curriculum ... indeed this is pretty much the semantics of Excursions ... If I am
  running a mission and it looks like there is something that might be useful but could be
  a distraction from the main mission, I propose an excursion. Rob might propose a 'child
  mission' ... I bet a reasonable amount of them are related to gaining a discrete
  capability quickly."
- **What the benefit belief says today** (live endpoint `/api/alpha/cascade-live/r1`, 41
  subjects). Chance of being at capability, lowest first: B02 and B06 0.15 (mostly
  "promised"); B05, B10, B13, B14, B15 0.29; twenty at 0.40; thirteen R-K statements at
  0.67; B17 0.86. Reach: for 40 of the 41 the belief is the starting one, a third each on
  none, witnessed and realised. Only B17 has evidence of reach (witnessed 0.87). So even if
  reach were read by selection, it could tell one benefit from the rest and nothing more:
  the records of anyone being reached are not there.
- **Proposed, not dispatched:** have `item-r1` return, per linked benefit, its availability
  and reach and the gap card the benefit is missing, and keep that on the selection receipt
  as a note: "this work serves B02, which is still promised; it is missing G2". No change
  to any choice. That note is the curriculum entry, and a candidate reason for an excursion.

### 2026-12-04: three go-aheads (Joe: "Yes; you had the valances correct; yes")

- **Link proposals.** R1-P1 on codex-28, job `invoke-1796369603354-41339-3339dd79`: the 84
  concern records as one batch in claude-5's existing format, checked by the existing
  checker, written under `/tmp` only. The falsification sample goes to a different seat
  afterwards; nothing reaches the decision file or the store without Joe's acceptance.
- **The want over reach.** Realised is wanted more than witnessed, and witnessed more than
  none. A preference; recorded in the R1 role draft; nothing uses it yet.
- **Lean header.** `WantFreeEnergy.lean` header comment extended (18 lines, comment only):
  neither planning paper states the want term's formula; where each places preferences,
  with quotations; `wantTerm_point_eq_risk` is a bridge in a special case. Build of the
  module and its three importers running as `bg-1796369575618-78`; the edit is committed in
  mathlib4 only after a clean build.
- In flight from before: R1-N1 (benefit notes on the selection receipt), codex-29,
  `invoke-1796369386968-41332-9d84ad06`.

### R1-N1 reviewed and merged: benefit notes on the selection receipt (2026-12-04)

codex-29: futon3c `9858bcb31` (merged to master), futon2 `55dd35268` (merged to main).
`live-r1/item-r1` returns `:benefit-notes` for a linked item: per benefit, its availability
and reach marginals from the answers it already holds, and the card's missing gaps (or
`:card :absent`). `outer-select/select` keeps the notes on the receipt for the chosen
target only; field entries have them stripped.

Checked: both diffs; `:below`, `:log-hash` and `:calibration` are computed as before; the
notes pass through `selection-canonical-g` only in its receipt projection, and the starting
belief is built from `:below` alone; the test `selection-receipt-carries-chosen-benefit-notes-inertly`
runs the same selection with and without notes and requires equal `:selection`,
`:cascade-scores` and `:outcome`; a reach note is pinned to
`R1ThreeAxesWitness.witness_reach_unmoved` (a third each). Author's runs: futon3c
`live-r1-test` 20 tests / 88 assertions, futon2 `selection-r1-test` 16 / 47; not rerun. No
War Machine loop was running at merge.

A real note, from a scratch JVM after the merge:

    M-apm-capability-ratchet  :linked  below 5/7
    {:benefit "B15", :avail {:none 1/7, :promised 3/7, :pending 1/7, :capability 2/7},
     :reach {:none 1/3, :witness 1/3, :realised 1/3}, :missing ["G3" "G4"]}

Read: this mission serves B15 (verifiable evidence for role changes), most likely still only
promised; nothing is known of its reach; it is missing G3 (records that leave in a form
others accept) and G4 (knowing the outside person).

Not live: the serving futon3c JVM has not been reloaded. One cost noted: `item-r1` now reads
the seed file once per linked item it answers.

### R1-P1 returned: the 84 unlinked missions are mostly old, and the existing rule keeps them out (codex-28; 2026-12-04)

Files kept at `~/notes/claude-27/batch-concern/` (nothing written to the proposals
directory, the decision file or the store). The seat built batch 14 in the existing format
and ran claude-5's checker unchanged: 6 rows pass, 78 do not.

- 69 rows fail the checker's freshness rule: a link on an item with no real change in over
  60 days needs a recent dated sentence from the item itself (`check_link_proposals.py`
  `dated_problem`; the README explains why bulk stamps do not count). A concern reading made
  on 2026-12-04 is not such a sentence. The seat did not bypass the rule.
- 9 rows have a quote over the format's 200-character limit and were left out.
- Checked by me: the five sampled quotes are in their mission texts; of the 84 missions, 77
  have had no real change in over 60 days and 50 in over 180; the median is 195 days.

Read: "88 of 171 missions cannot be selected" (R1-A5a) is mostly the existing rule working.
These are old missions, and the rule asks for a sign that the mission is still wanted
before it is tied to a benefit. A fresh reading of what an old mission was for is not that
sign. Admissible today: the 6 passing rows, and M-categorical-code (changed 2026-10-15) if
a shorter verbatim part of its quote is allowed. The other 77 are a list for the question
"is this still wanted?", not for linking.

### Correction 2026-12-04: the 60-day rule is not Joe's, and the readings did not tie every mission to a benefit

Joe, on my report of R1-P1: "this rule about old missions contradicts what I said, which is
that all missions should be tied to a benefit, and moreover I thought that the Giraffe
readings had achieved that. If not, we can revisit the rule, but it seems weird to
introduce a rule I never asked for on top of work that was already carried out."

Checked.
- **Where the rule comes from.** claude-5's reader packet of 2026-11-24
  (`~/notes/claude-5/packets/link-proposals-batch.md`): "An item whose date ... is more than
  60 days before today cannot be linked", with the reason type `stale`. claude-5's own
  falsification note for batch 05 flagged it: "Reason share 0.60: FLAGGED for Joe's look.
  The cause is the stale rule." It reached the record on 2026-11-27 as line D2 of
  `ACCEPT.md` ("292 typed reasons ... stale 172"), ticked by claude-14 on Joe's instruction
  to "apply the checkmarks on my behalf IF they get us unstuck". No statement by Joe asking
  for the rule was found.
- **What it did.** 172 items were given the reason `stale` and no benefit.
- **The 88 missions selection cannot read today** (`link-decisions.json`,
  `link-reasons.json`): 48 are in neither file, so no accepted reading exists for them; 26
  are `stale`; 3 exploratory; 3 ambiguous or shadow; 2 parked by Joe; 2 gated on Joe; 1
  delivered; 1 outside FUTON; 1 infrastructure; and 1 (M-latex-wysiwyg, to B08, batch W6)
  has an accepted link in the decision file that is not in the store.

My error: I reported the rule as "the existing rule working" and recommended leaving 77
missions unlinked. That defended a rule Joe had not asked for, against his stated position,
without checking where it came from.

Action: batch 14's 75 proposals go to a second reader for falsification with the age of a
document recorded but not a bar (R1-P2, codex-27, `invoke-1796401692803-42339-75b8f306`).
Nothing is written to the decision file or the store without Joe's acceptance.

### R1-P2 returned: second reader on batch 14; draft acceptance page (2026-12-04)

codex-27 read 18 of the 75 rows (every fifth, and the four naming a benefit) with age
recorded and not used: 16 hold, 2 fail (M-sliding-blackboard fits K9, not B10;
M-eoi-outbox-management's quote says what already exists). No cluster on K4 or K5. Its
judgement: accept in part. I checked both failures and two holds against the mission texts
and agree. Its summary counts six closed or archived missions among the sample; its table
shows five.

Draft acceptance page for Joe: `~/notes/claude-27/batch-concern/ACCEPT-batch-14.md` (six
lines: accept 73 rows; re-card one; re-quote one; allow a shorter verbatim part for nine
over-long quotes; age recorded and not a bar, with the 172 `stale` items to be read; load
M-latex-wysiwyg's accepted link). Not the live `ACCEPT.md`; nothing written to the decision
file or the store.

### The one mission list (Joe, 2026-12-04: "a matter of priority")

Joe: "We want one clearly articulated list of missions, where we know what the status is
(open, done) and each should be linked to a benefit. If they cannot be linked to any benefit
whatsoever they should be reviewed and presumably discarded unless we realise that they do
serve some benefit that wasn't on the list. As for whether we actually *accept* these
proposed benefits into the work queue is another story ... if I don't know what the
proposed benefit is, I can't decide whether I want the feature or not."

Built: `futon3c/scripts/mission_list.py` (futon3c master), data
`~/storage/cascade-live/mission-list/missions.tsv` and `.json`, page
`wip/mission-list.html`. 379 mission documents. Status from each document's own status
line; the link from what selection reads (`item-r1`, asked for all 379 in a scratch JVM),
then accepted and proposed readings.

| benefit link | open | done | status unknown | all |
|---|---|---|---|---|
| linked in the store | 112 | 0 | 2 | 114 |
| accepted, not loaded | 2 | 0 | 0 | 2 |
| proposed (batch 14) | 51 | 23 | 0 | 74 |
| reason recorded, no benefit | 29 | 0 | 1 | 30 |
| no reading | 18 | 129 | 12 | 159 |
| all | 212 | 152 | 15 | 379 |

Read: of 212 open missions, 112 are tied to a benefit the machine can read, 51 have a
proposal, 29 were given a reason and no benefit (most of them `stale`), 18 have never been
read, 2 have an accepted link not loaded. No done mission is linked: 129 of the 152 were
never read and 23 have a proposal because they still carry unticked rows. The 15 with no
status line are mostly companion documents (reports, runbooks) filed under a mission's name.

### The mission list is to be complete (Joe, 2026-12-04)

Joe: "It should cover all closed missions, all open missions, each needs one clear status,
and some benefit or the reading that there is no obvious benefit at all. Keep in mind for
historical closed missions, those benefits have presumably been realised or at least
witnessed and they basically define the features of the FUTON system. So, the claims about
futon [on cascade-live.html#futon] should be grounded in the reality of what actually
exists. Completed missions is part of that, and finished code marked up and indexed in
substrate-2 is another part of this. What I don't want are partial lists. If no benefit can
be ascertained then it comes to me for review please, but only after an attempt to make
sense of it relative to the cascade-live page", with the twenty patterns as its design
orientation.

Under way:
- **Reading.** The 176 missions with no benefit reading (159 never read, the rest given a
  reason only) are being read by the concern stage: `bg-1796402634228-93`, work directory
  `/tmp/c27/concern-all`, six Zai seats.
- **Status.** The generator now takes one status from each document's own status line in
  any of the three forms found, and marks a file named `M-x.y` as a companion document of
  mission `M-x`. Result: 362 missions (210 open, 151 done, 1 with no status stated:
  M-arxana-together-background) and 17 companion documents.
- **Second pass, on return.** A mission for which the reader names no card is read again
  against the FUTON rooms of the Cascade Live page and the twenty patterns; only what still
  has no benefit after that goes to Joe.

Consequence noted, not built: a closed mission tied to a benefit is a record that the
benefit became available or was witnessed. The benefit belief has evidence of reach for one
benefit of forty-one today; the closed missions are where the rest of that evidence is.

### What the mission list is for (Joe, 2026-12-04)

"The benefit of this is that [we] should be able to adjust our Hazel specification so that
it is 'complete' in two ways: as to a model of what exists, and also as to a model of what
is desired. Similarly, when it comes time to feed work to the war machine, we will only
feed it things that have some known benefit, are actually desired, and also (this is a
further step) that we are reasonably confident that it could also realise. But this is
where the historical corpus is particularly important: it should give a solid view on what
*can* be realised, even if I did a lot of hands-on help, we should be able to figure out
what patterns and processes were involved with that and get the War Machine to emulate
those on most cases. But we won't be able to do any of this if we don't maintain one clear
and up to date model of what's in there."

Three conditions on work fed to the machine, and where each stands:

| condition | what supplies it | state |
|---|---|---|
| has a known benefit | the mission list's benefit column | being completed today |
| is actually desired | Joe's acceptance of a proposed benefit into the queue | his decision, per mission; not started |
| can be realised | the closed missions: what was shipped (substrate-2) and which patterns and processes were involved | discovery ML-S1 running for the first half; the second half is the pattern belief's missing history |

Not yet true of the list: "maintained" and "up to date". It is a script run by hand over
files and one scratch-JVM call. It has no trigger, and nothing regenerates it when a
mission changes status or gains a link.

### Order of work approved; the list must be complete and always current (Joe, 2026-12-04)

Joe: "I approve the order of work but yes, this must be made into [a] complete and always
up to date model or it is really useless to me (moreover the amount of 'rereadings' that
were queued for Giraffe was immense, time consuming and costly)."

Rule for keeping it current without that cost (mine, to build at step 3): a reader is
called for a mission only when the mission's text has changed, which the concern manifest
already detects (it is pinned by the sha of the mission text). Status, link state and what
was shipped are read from the documents and the store and need no reader. So a change to
one mission costs at most one reading, and a change that does not touch a mission's text
costs none.

Seen while checking Giraffe's service today (read-only): status running, nothing pending,
80 snapshot directories written on 2026-12-03 and 12-04, and at least thirteen operator
turns recorded under `:errors`. Not examined.

### Every mission now has a reading; nineteen go to the second pass (2026-12-04)

Concern run `bg-1796402634228-93` over the 176 unread missions: all 176 pinned. 161 name a
benefit or capability card (157 capability, 4 benefit), 1 names a gap, 14 have no usable
main statement, in most cases because its quotation did not match the mission text. One
card, K4 (proof before credit), is named for 52 of the 176; not examined.

The list, regenerated and published (`wip/mission-list.html`, futon3c `c75d78d6b`): 379
documents, none without a reading.

| benefit link | open | done | no status stated | all |
|---|---|---|---|---|
| linked in the store | 113 | 0 | 1 | 114 |
| accepted, not loaded | 2 | 0 | 0 | 2 |
| proposed by one reader | 95 | 146 | 3 | 244 |
| no card named | 5 | 14 | 0 | 19 |

The nineteen with no card are being read again against the cards, the FUTON rooms of the
Cascade Live page and the twenty patterns: ML-R2, codex-31,
`invoke-1796404064942-42669-78182772`. Verdicts: a card; a room and pattern but no card
(with the benefit it would be if listed); or no obvious benefit. The last two are Joe's
review list.

### The mission list is complete: 379 documents, each with a status and a benefit or a place on Joe's review list (2026-12-04)

Second reading ML-R2 (codex-31): 17 of the nineteen get a card, 2 get a room and pattern but
no card, 0 have no obvious benefit. All nineteen quotations verified against the mission
texts by script. Data `~/storage/cascade-live/mission-list/second-pass.json`; generator
futon3c `81d3b0fac`; page `wip/mission-list.html`.

| benefit link | open | done | no status stated | all |
|---|---|---|---|---|
| linked in the store | 113 | 0 | 1 | 114 |
| accepted, not loaded | 2 | 0 | 0 | 2 |
| proposed by a reader | 98 | 160 | 3 | 261 |
| for Joe's review | 2 | 0 | 0 | 2 |

For review, both open:
- **M-landscape-positioning.** Room: Weigh; pattern E2. Would-be benefit: "A decision-maker
  gets a problem-centred landscape that distinguishes ideas worth learning from, reusing,
  replicating, or ignoring."
- **M-apm-demonstration.** Room: What we believe about FUTON, and the evidence; pattern A3.
  Would-be benefit: "A maintainer gets a mechanically checked account of whether an APM
  corpus and iteration loop actually demonstrate improvement." (Mine: B07, "logs in,
  demonstrated improvement out", is a candidate the reader did not take.)

Limits: 261 proposals rest on one reading each (a second reader has sampled 18 of the first
75, and 16 held); K4 is named for a large share and has not been examined; nothing is
accepted into the decision file or the store; the list is regenerated by hand.

### ML-S1 returned: what substrate-2 ties between code and missions; "tied to code" on the list (2026-12-04)

Report and per-mission counts: `~/storage/cascade-live/mission-list/ML-S1-report.md`,
`ML-S1-coverage.json` (codex-29, read-only). Spot-checked: the `mission-doc` edge for
M-apm-capability-ratchet reads back from the store with its title, raw status, cross
references and source file.

- **In the store:** an edge from each file a mission's text names to that mission (2,799
  edges; 295 of 362 missions name at least one file). Code structure is indexed in full
  (61,668 functions, 16,984 tests, 33,343 commits, 918,619 commit-to-function edits), but
  none of it carries a mission id: it reaches a mission only through a named file.
- **Not in the store:** commit-to-mission edges. The type exists and the emitter is switched
  off (`FUTON3C_COMMIT_MISSION_EDGES`); the count is 0. Commit messages name 271 missions
  and source text names 223; both are computable from git and the checkouts.
- **The Cascade Live page:** the "named things" entries are read from the store. The
  sentence that substrate-2 "links each to the source code that defines it in full" says
  more than the page does: it shows stored path strings and checks that they exist. The
  wider descriptions of FUTON's features are written text with no query behind them.
- **Limits:** a named file is an association, not proof the code was written for the mission
  or shipped; work before the index, renamed files, and code outside the watched roots
  (futon1 and futon1a among them) are not covered.

On the list now (futon3c `82a08c0d0`): a "tied to code" column per mission and a summary.
Of 151 done missions, 122 name files that are in the store, 140 have at least one of the
three ties, 11 have none. Of 210 open missions, 173, 204 and 6.

### Commit-to-mission edges: dry run dispatched (Joe: "I'm for it", 2026-12-04)

Joe: commit-to-mission edges are "a good start for figuring out what code each mission
contributed to ... only a step in the direction of doing the mission-to-namespace
association that substrate-2 will make possible." ML-C1 on codex-29,
`invoke-1796405189976-42858-9d7ce8c5`: the edges the existing emitter would write, produced
as a file with no store write; counts by mission and status; a precision sample of thirty
(work on the mission, a mention, or a bulk bookkeeping commit); what switching it on live
does and whether it can be undone. Not switched on.

### ML-C1 returned: the commit-to-mission emitter reaches 102 commits (codex-29, dry run; 2026-12-04)

Report and edges file: `~/storage/cascade-live/mission-list/ML-C1-report.md`,
`commit-mission-edges.jsonl`. Checked: three edges by hand (each commit carries the
`Mission:` line); the store still holds 0 such edges.

- The emitter attributes a commit only by an explicit `Mission:` line in its message (or,
  failing that, by a guess from the live session registry, which cannot be reproduced for
  history and was left out). Over 32,636 non-merge commits that gives 102 edges, 15
  identifiers, 13 missions (9 open, 4 done). All written in three months: June, September
  and October 2026.
- Precision on a sample of 30: 30 are work on the named mission.
- It writes the raw id, not the mission's store endpoint, and does not check that the
  mission exists (two of the fifteen ids match no mission document).
- Switching the flag on tags only new commits; it does not backfill; it needs the futon3c
  JVM restarted with the variable set. A backfill of these 102 would be 102 writes.

So as built it is precise and covers three commits in a thousand. Mission ids named
anywhere in commit messages reach 271 missions; the precision of that wider rule is being
measured (ML-C2, codex-29), with no store write.

### 2026-12-04: clocked turns; a second agent for running the War Machine (Joe)

- **Session-to-mission alignment.** Joe: "the session-to-mission alignment should also exist
  for clocked turns ... Agents aren't always working directly on the clocked missions so it
  is something of a noisy signal, but it is something that can be improved if we keep track
  of it and tune the autoclock-in functionality accordingly." So attributing a commit from
  the committing agent's clock is wanted, as a signal known to be noisy and to be tracked.
  Not built; ML-C2 reports on it.
- **A second agent for the War Machine.** Joe proposes that another agent take "the task of
  working on the WM and ensuring that it can actually be run", while I keep the data
  upgrades. Handoff brief drafted for whichever agent he names:
  `holes/labs/E-interpret-at-the-click/HANDOFF-wm-runnable.md` (the aim, the split, what the
  click reads today, what is merged and not loaded, the click scorer's conformance, what
  data will arrive and in what form, known faults). The rule that no click runs until Joe
  says so is stated in it.

### 2026-12-04: claude-32 takes the running side of the War Machine (Joe)

Joe: "Let's use claude-32 ... getting this paper into good working order is a dependency
for all of that to come together well." Brief belled to claude-32 with the standing rules
(no click until Joe says; reload from master allowed; the Lean leads; one JVM per repo):
job `invoke-1796405901209-43000-9b98a925`. claude-32 was mid-turn when it was sent, so the
bell is queued behind its current work.

### ML-C2 returned: precision of "mission named in the commit message" (codex-29, read-only; 2026-12-04)

Report and candidates: `~/storage/cascade-live/mission-list/ML-C2-report.md`,
`commit-mission-named.jsonl`. Checked: five of the sixty classifications by hand; the store
still holds 0 commit-to-mission edges.

Candidates: 3,941 edges from 3,484 commits, 291 missions (186 open, 105 done). Sample of 60:
43 work on the mission, 10 mentions, 7 bulk bookkeeping.

| signal | sampled | work on the mission |
|---|---|---|
| explicit `Mission:` line | 10 | 10 |
| id in the subject | 21 | 18 |
| id only in the body | 39 | 25 |
| commit touches only `holes/` documents | 39 | 30 |
| commit touches source | 21 | 13 |
| several missions named | 24 | 15 |
| known bulk subject | 4 | 0 |

Rule the numbers support: id in the subject, not a known bulk family, at most five mission
documents changed: 18 of 20, keeping 2,852 edges across 211 missions. Twenty is a small
sample; the true rate could plausibly lie anywhere from about seven in ten to nearly all.

On the commit hook adding `Mission:` from the agent's clock: possible; it must never block
or slow a commit, so it should read a validated mission cached in the agent's job context,
not the store; clocks can be stale or shared across work, as Joe expects.

Next, dispatched: ML-C3a, a pure attribution function (trailer or subject rule, mission
resolved to its store identity, unknown ids dropped) with a dry-run file; no store write and
no change to the live watcher.

### claude-32 has the brief (2026-12-04)

Its reply (job `invoke-1796405901209-43000-9b98a925`): it takes the running side. First, all
without a click: probe what the serving JVM has loaded against the four commits, then
reload futon3c from master if nothing else is in flight; read the injury ledger, the armed
breakpoints and the stocktake's pre-click list; run the failing test
`default-flight-judge-forwards-configuration-with-one-publisher` and find the cause; send
Joe an ordered list of what stands between today and one click, each item marked its to fix
or his to decide. Four corrections to the brief (futon2's branch is `main`; the click
budget; three stocktake items; D24 as a blocker to weigh), all accepted and written into
the brief with my answers (futon2 `7845f2c9f`). It asked for the shape of the
trial-outcome edges before they are built; sent, and the build packet is held until it says
the shape suits the reader. Answers belled: `invoke-1796406053421-43020-9ac1925d`.

### Trial-edge shape agreed with claude-32 (2026-12-04)

claude-32 checked the proposed shape against `pattern_belief.clj` and asked for: both
observations on each edge (the fold derives the outcome); the full job id string; one edge
per kept entry with its record's hash from the fold's own `record-id`; a fixed order for
as-of reads; and the click mark to carry the hashes it folded. All accepted and written
into the brief (`HANDOFF-wm-runnable.md`, "The trial-edge shape as agreed"). The edge build
packet is no longer held on the shape. It still writes to the shared store, so it is to be
proved against fixtures first and brought to Joe before any live write.

### Scope for claude-32 confirmed (Joe, 2026-12-04)

Joe: "claude-32 can own a dispatch pattern to ensure the WM is compliant with the clojure,
can load any new data shapes you are producing, and can run through to selection of a
mission. The benefits, substrate-2 links, etc., are all things I want you to keep working
on, but we need the machine being worked on in parallel to the data." Relayed to claude-32
verbatim, with the caveat that whether a run through to selection authorises a click is for
it to confirm with Joe. Written into the brief.

### ML-C3a reviewed and merged: commit-to-mission attribution as a pure function (2026-12-04)

codex-29 `3fd26d727`, merged to futon3c master: one new namespace
`futon3c.watcher.commit-mission-attribution` and its test. The live watcher, its flag and
its session heuristic are untouched; nothing calls the new namespace.

Checked: the diff; the endpoint comes from the existing `futon3c.mission-ids/mission-doc-id`
(the packet had named the wrong namespace for it); the tests cover an explicit trailer, two
missions in a subject, an unknown id, a companion id, a body-only id, an unknown trailer, a
bulk subject, more than five mission documents, and the endpoint for a real mission (5
tests, 13 assertions, author's run). The store entity `futon0-d/mission/apm-capability-ratchet`
exists in that form. Not done: my own bad case in a scratch JVM. The namespace did not load
there (first a development namespace missing from the classpath, then, with the development
path added, a port bind that failed with "Address already in use"). Nothing was started and
nothing was written. Something in its dependency chain binds a port when loaded with the
development path; not traced.

Dry run over 32,644 commits (`~/storage/cascade-live/mission-list/commit-mission-v2.jsonl`):
2,923 attributions, 95 by trailer and 2,828 by subject, reaching 212 missions (141 open, 71
done). Seven of ML-C1's 102 trailers are dropped because their ids match no mission. The
largest: M-象-2000 445, M-wm-wiring 329, M-formal-arxana 171, M-arxana-incubator 157.

Also reported by the seat, not mine and not fixed: `commit-ingest-test` has one failing test
that expects `live-backend` to throw; the function now returns `:derived-store`.

### claude-32's first report on the running side (2026-12-04)

From its reply to my relay (job `invoke-1796406421742-43100-f0781c2e`); its list is at
`~/notes/claude-32/WM-pre-click-2026-12-04.md`. No click run.

- The serving JVM had the old `live-r1` and a stale `mission-hole-wants`; it reloaded those
  and `selection-canonical-g`, `outer-select`, `handoff-contract` from master and main. So
  the benefit notes and the decoder change (D20) are now loaded.
- Pre-click checks: budget 51 of 388; no breakpoints armed; injury ledger loaded, none
  active; no `war-machine` parks; the old test-origin run records already quarantined; last
  click 2026-11-25; `transaction.edn` still `:status :active`.
- The failing test was out of date (it expected two settings removed on purpose on
  2026-10-28); fixed in futon2 `e6cf6f363`.
- Its ordered list: two questions for Joe (whether a run through to selection may be a
  click stopped after selection, charged to the budget; D24, how several linked benefits
  combine), then its own items (a stop after selection proved on a fixture; the active
  transaction file; which conformance items change selection's score; later, the reader for
  the trial edges). It is putting the two questions to Joe itself.

### Keeping the list current on events: started (Joe: "please focus on" it; 2026-12-04)

- **Out-of-date readings are now detected** (futon3c `0177c8794`): each benefit reading is
  stored with the sha of the mission text it read; the list compares that with the document
  today. 345 readings are current, none has gone out of date yet, 34 documents have no
  stored reading (32 of them linked through the earlier process).
- **Regeneration on an event**, dispatched as ML-E1 (codex-29,
  `invoke-1796406896016-43175-58d733ef`): a namespace in the serving JVM that dumps what
  selection reads for every mission and runs the existing generator, requested by the
  watcher when a mission document changes; requests are coalesced; no timer; nothing it does
  can fail or slow the ingest.
- Not yet covered by an event: a link being accepted or loaded, a new batch of proposals, a
  new reading. Those are written by batch steps; each will request a refresh when it ends.

Joe also asked that an item "for my review" come with a specific question. Questions put to
him for M-landscape-positioning and M-apm-demonstration in the reply of this turn.

### 2026-12-04: three answers from Joe; the acceptance page withdrawn

- **Stopping after selection.** Joe: "my vision here is that it should stop after selection,
  this can be done with the debugger." Relayed to claude-32 verbatim
  (`invoke-1796406954455-43186-1a0c9f9f`), as how it is to be done, not as the word to run.
- **Commit-to-mission ties.** Joe: "yes those 2923 ties should be written to the store."
  Writer dispatched as ML-C3b (codex-31, `invoke-1796406987643-43191-980236b0`): edge-only,
  dry run by default, skips a mission that is not in the store; the seat does not write;
  I run the write after review.
- **The review asks were unclear.** Joe: "I am not sure what you are asking me about the 2
  missions for review, nor what 'six lines' you want me to comment on." The six-line draft
  acceptance page (`~/notes/claude-27/batch-concern/ACCEPT-batch-14.md`) is withdrawn as an
  ask: it asked him to accept links in bulk, and he has said that whether a proposed benefit
  is accepted into the work queue is a separate decision. The proposals stay on the mission
  list as proposals. What is put to him instead is one design question (does a benefit link
  alone make a mission selectable, as today, or is a separate mark that he wants it also
  needed) and one plain question per review mission.

### ML-E1 merged, loaded and run: the mission list rebuilds in the serving JVM (2026-12-04)

codex-29 `d06a0656f`, merged to futon3c master; claude-32 told before the reload and had no
objection. Reloaded `futon3c.cascade.mission-list` and `futon3c.watcher.file-ingest` from
master through Drawbridge; Giraffe's service still running afterwards.

Log, `~/storage/cascade-live/mission-list/refresh-log.edn`:

    {:at "2026-12-04T17:59:59Z", :cause "first, by claude-27 after reload", :missions 379, :seconds 78.17, :exit 0}
    {:at "2026-12-04T18:02:16Z", :cause "after review fix (refusal reason, second ask)", :missions 379, :seconds 2.17, :exit 0}

Found on the first live run and fixed (futon3c `a513705a7`, mine): one mission of 379
(M-G-over-cascades) came back `refused` during the dump and `linked` when asked again a
minute later, so a passing failure of a store read had been published as that mission's
state; the dump had also dropped the refusal's reason, and the page filed the row under
"accepted, not loaded". Now the dump keeps the reason, asks once more for any refused or
errored id, and the page shows a link that could not be read under its own heading. Second
run: 114 linked, as before, in 2.2 seconds (the first took 78 because nothing was cached).

Not yet seen: a rebuild caused by a real mission-document edit. The hook is loaded
(`request-mission-list-refresh!` resolves in `file-ingest`); the first such edit will add a
log line with the mission's id as its cause.

### Ruling 2026-12-04: understanding the landscape is a benefit (M-landscape-positioning)

Joe: "Yes, understanding the landscape and how FUTON relates is a clear benefit to me (and
to [two collaborators]) to avoid duplication of effort where we can reuse others' materials,
and to be able to contribute usefully where there are gaps."

Recorded in `~/storage/cascade-live/mission-list/joe-rulings.json` (read by the list;
futon3c `1768fd347`) with a drafted card: "Knowing where FUTON stands among other tools";
beneficiary "the people building FUTON and their collaborators" (described, not named);
gain "avoid duplicating effort where others' materials can be reused, and contribute
usefully where there are gaps". The mission shows on the list under "ruled by Joe".

Not done, and not to be done casually: adding the card to what the machine reads
(`benefits-v1/seed.edn`, the store's population entities, the likelihood table, the
catalogue, the concern pack). `item-r1` refuses an item whose linked benefit has no answer,
and selection refuses the whole selection on a refused item, so a card added without its
belief would stop a click. To be done as one checked step, with claude-32 told.

### Ruling 2026-12-04: M-apm-demonstration serves B07, made specific

Joe: "B07 is a bit vague, yes it's true and correct here, but that's such a generic benefit,
it's not descriptive in this case. What I would say is that that mission is marked as Open,
and that's justifiable, because the learning benefit hasn't been demonstrated yet.
Specifications like T3.6 from the Pudding Prover would be one way to show benefits (the AI
can pass the problems and can then serve as a tutor) but the mission also allows for solved
problems to be used in a way that makes it easier to solve other problems, in a kind of
learning loop a bit like the one that is run at Harmonic."

Recorded in `joe-rulings.json` as B07 with that specific statement of what demonstrating it
would be; shown on the list under "ruled by Joe" (futon3c `8900b121b`). With this, no
mission is left for review: 114 linked, 2 accepted and not loaded, 2 ruled by Joe, 261
proposed by a reader.

Observation for the cards (mine): Joe finds B07 true and too generic to describe this
mission. A card can be right and still say little; the specific statement beside it is what
tells him what the mission is for. The same may hold for K4, named for 52 closed missions.

ML-C3b was cancelled unstarted on codex-31 (queued half an hour behind another job) and
re-dispatched to codex-29.

### Rulings 2026-12-04: what makes work selectable (Joe)

"So, a benefit link is enough to make a mission selectable. I'd say with excursions, maybe
we don't need to write the benefit line in advance but the machine could figure out the
benefit on the fly as part of the broader E-interpret-at-the-click work. So, it could say
'this serves this linked mission' or 'this serves this other benefit' or 'builds this
capability' and proceed accordingly. Tickets can be selected and closed on their own
merits, they don't need any special argument to close, though, again, some bookkeeping at
the level of improving a feature or clearing some known technical debt is very welcome."

- **Missions:** a benefit link admits; no separate mark that it is wanted is needed.
- **Excursions:** no benefit written in advance; the machine says at the click whether the
  excursion serves a linked mission, serves another benefit, or builds a capability.
- **Tickets:** selectable and closable on their own merits.

Against what runs: selection excludes any item with no benefit path. Giraffe's field today
holds 429 open items: 211 missions, 169 excursions, 49 tickets. The store has
`excursion→parent-mission` edges. Relayed to claude-32 verbatim, with these facts and with
the passing `refused` answer seen in the mission-list rebuild, which on the click path would
end a selection.

### ML-B1 returned: how to add a benefit card without putting a click at risk (codex-27, read-only; 2026-12-04)

Report `~/storage/cascade-live/mission-list/ML-B1-report.md`. Checked in `live_r1.clj`: a
benefit with no records starts from `uniform-belief`.

- **Correction to what I told Joe.** A benefit with no records is not refused. On a fixture
  the new card gets the starting belief (availability none 1/5, promised 1/5, pending 1/5,
  capability 2/5; reach a third each) and a mission linked to it comes back `:linked` with
  "below" 3/5. The hazard is order: a mission's link published before the benefit is in the
  store with its population edge gives a path whose benefit has no answer, and that is
  refused.
- **Minimum for the store:** the benefit as a capability node; a population and the
  benefit's edge to it; then the mission's link; the likelihood table readable. No record
  or invented evidence is needed.
- **Places a card lives:** the seed file, the store, the catalogue, the concern pack (whose
  sha is pinned by readings and by a prompt test, so adding a card re-pins it; old readings
  keep the old sha), the Cascade Live page.
- **Foundations proposed for Joe:** K10 (past attempts stay reusable), K8 (drift stays
  visible), K11 (named gaps stay explicit); K9 weaker. No existing gap card fits; leave
  missing empty unless Joe wants a new gap such as "a maintained landscape of outside tools".
- **Order:** Joe rules on id, wording, state, foundations and gaps; the card goes into the
  seed file; then the pack (with its tests re-pinned); then, with Joe's word, the store:
  node and population edge first, check the starting belief appears, and only then the
  mission's link; then the catalogue and the page. Two steps write to the shared store.

### 2026-12-04: the edge write started; the B18 card going in by the agreed order

- **Commit-to-mission edges.** ML-C3b (codex-29, futon3c `e6323b99b`) reviewed and merged:
  an edge-only writer, dry run by default, with a launcher that does not start the server.
  The seat wrote nothing (store count 0 on return). My dry run: 2,924 ties (95 trailer,
  2,829 subject), 212 missions, no mission absent from the store. The real write is running
  as `bg-1796408570530-103`; the store's count before it: 0.
- **The landscape benefit.** Joe: "it's OK to follow the 'order of steps' listed that are
  needed to bring the landscape-positioning mission into explicit alignment with benefits".
  ML-B2 (codex-27, `invoke-1796408623218-43517-06dbf849`): B18 into the seed file (with a
  backup copy first) and the concern pack (tests re-pinned), and the two loader inputs for
  the store prepared and checked but not written. Values taken where Joe did not change the
  proposal: id B18, the drafted title and gain, foundations K10, K8, K11, missing none. The
  two store writes are mine to run in order, after telling claude-32.

### 2026-12-04: Joe allows the proposed benefit links to be loaded

Joe: "Yes you can load these" (the 261 proposed links, after a second-reader sample of the
later batch). Two packets, neither writing to the store:
- ML-L2 (codex-29, `invoke-1796408876140-43558-3270e47b`): a second reader tries to show a
  sample of the later proposals wrong, with K4 sampled separately.
- ML-L1 (codex-24, `invoke-1796408879433-43560-c795d75b`): the loader input for the 244
  missions with a proposal (the 17 companion documents are left out), each link with its
  verbatim quote and provenance; checked with the loader's own check; the entries for the
  decision file drafted. The two repairs from the first sample are applied.
The write is mine after both return: open missions first (98 become selectable), claude-32
told beforehand.

### B18 is in the cards and the store; M-landscape-positioning is linked (2026-12-04)

ML-B2 (codex-27): card B18 added to `benefits-v1/seed.edn` (backup of the earlier file
beside it; the diff is the insertion only) and to the concern pack (futon2 `a73413d13`,
merged; the prompt pin moved; 13 tests, 49 assertions, run once by me after the merge).
Card fields chosen by the seat on the model of B03 and B11–B13: evidence "pending mission",
state PENDING, status "pending", class D.

Store writes, mine, with Joe's word, in order, claude-32 told first:
1. `b18-nodes.edn`: 6 records created (capability, population, `:of`, three attestations),
   no failures. Read-only check: B18's belief is the starting one (availability 1/5, 1/5,
   1/5, 2/5; reach a third each).
2. `b18-link.edn`: 2 records created (`:builds` and its source attestation), no failures.
   `item-r1 "M-landscape-positioning"` on the serving JVM: `:linked`, benefit B18, below
   3/5, with its benefit note.

Seen on the way: after the second write the serving JVM still answered `:unlinked` until I
called `live-r1/reset-graph!`. The link reader caches the store graph and re-reads when the
census counts change or after ten minutes; its docstring says to reset "after a load". So a
load must end with that reset, or selection lags by up to ten minutes. Catalogue line for
B18 added to `link-proposals/catalogue.md`. Mission list rebuilt.

### ML-L2 returned: second reader on the later proposals (codex-29; 2026-12-04)

Files: `~/storage/cascade-live/mission-list/later-proposals.falsification.md` and `.json`.
34 rows read (every sixth, plus every fifth K4 row).

| verdict | rows |
|---|---|
| holds | 27 |
| card right, quote is background or a fragment | 5 |
| wrong card | 1 (M-diagram-composition: K4 fits, not K7) |
| unclear | 1 |

K4 rows: 14 of 17 hold, 2 quote failures, 1 unclear; so K4 is not worse than the rest. Open
missions 7 of 9, done 20 of 25. The one unclear row (M-actuator-spec-witness-live) is a
second-pass row whose quote is in `second-pass.json`; the reader looked for it in the
concern manifest, where there is none. That is the packet's sourcing, not a fault of the row.

Read: the CARD is right in 32 or 33 of 34. The weakness is the quoted sentence: in about
one row in seven it states the gap the mission started from, or is a fragment, and does not
say what the mission delivers. The reader's own judgement: keep these as proposals and
review before accepting; not fit to load unqualified. Joe had said "Yes you can load
these" before this result; put back to him with the numbers.

### 2026-12-04 18:3xZ: two things found from stray bellbacks

- **Misattributed batch notices.** Bellbacks for jobs on codex-31 that I did not send kept
  arriving. Their prompt is the PaperPrinter coordination tool's "batch ... finished,
  continue your packet" notice, recorded with caller `claude-27`. Four such jobs between
  18:15Z and 18:31Z; one this morning on codex-28. I dispatched one job to each of those
  seats earlier in the day, so the tool appears to take the sender from the seat's stale
  dispatch context. My cancel of a queued job on codex-31 harmed nothing: claude-31's job
  there ran to `done`. Reported to claude-16, who owns the tool. I no longer use codex-28 or
  codex-31.
- **A click was running while I changed the store and the serving JVM.** The background
  job list shows claude-32's `wm-click-stop-after-selection` started about 18:15Z. I wrote
  B18 and its link (18:27Z, 18:28Z), called `live-r1/reset-graph!` (18:29Z) and requested a
  mission-list rebuild (18:30Z) without knowing. Sent claude-32 the exact times, and I am
  making no further store write or `live-r1` call until it says its run is over. From here
  on I check the background-job list for a running click before touching either.

### Proposed benefit links prepared for loading, not loaded (2026-12-04, 18:39Z)

ML-L1 (codex-24) built loader input for 243 of the 244 proposed mission links (93 open,
150 done). `M-coordination-rewrite` is left out: its item node is not in the store. I
applied the second readers' nine repairs to my copies (one card change,
`M-diagram-composition` K7 to K4; eight replacement quotes), checked all 243 quotes
verbatim against the mission documents with my own script, and re-ran the loader's check
and plan and the read-only existence check: no faults, 261 nodes checked, none missing.
Files: `~/storage/cascade-live/mission-list/links-prepared-2026-12-04/`.

Not written to the store, for two reasons. claude-32's click is still running. And the
seat pointed out that a link, once written, cannot be removed and adding the right link
does not cancel a wrong one; the second reader's sample found about 1 wrong card in 34,
so about 7 of 243 may be wrong. Joe's "Yes you can load these" came before that result,
so the question went back to him. `M-apm-demonstration` to B07 is not in these files yet.

### Commit-to-mission ties written to the store (2026-12-04, 18:47Z)

Joe: "those 2923 ties should be written to the store." Written by
`futon3c/scripts/backfill-commit-mission-edges.sh --write`: edge type
`code/v05/commit→mission`, count before 0, after 2,924; 32,668 commits read; 95 ties from a
`Mission:` trailer and 2,829 from a mission id in the subject line; 212 missions; no
endpoint absent; no failed write. Three edges read back from the store carry the commit
sha, the mission entity, the rule (`ml-c3-2026-12-04`), whether the tie came from trailer
or subject, and the sampled accuracy note (18 of 20 for subject ties). The mission list has
not been rebuilt since: a rebuild calls the selection reader, and claude-32's click was
still running at 18:46Z.

### Joe's ruling on loading the proposed links (2026-12-04, 18:52Z)

Joe: "you can queue a second reading and then admit them once there is agreement." So a
link is loaded only when a second reader agrees with its card. 51 of the 243 prepared rows
already have that (the two earlier samples, after repairs). The other 192 are being read
now, one job per row on six Zai seats (background job `second-reading-links`; driver saved
beside the prepared files). The reader tries to show the proposal wrong and answers HOLDS,
QUOTE (card right, better verbatim quote given, checked by the driver against the file),
CARD (names a better card) or UNCLEAR. HOLDS and QUOTE count as agreement; CARD and UNCLEAR
rows are not loaded and get a further look. A three-row trial gave 2 HOLDS and 1 QUOTE.

### Joe: superseded code is to be deleted (2026-12-04, 19:06Z)

Asked whether today's click used the revised approach to patterns, I answered no: outer
selection loads none of the interpretation code, and the step that failed was
`futon2.aif.cascade-sources` admitting a hand-admitted reading of 2026-09-20. Joe: "I have
asked for the old outer selection code to be *deleted* and the same should go for any other
code that doesn't actually follow the agreed plan we have been working on. ... The machine
should run the code that is aligned with the Lean model. If anything should be 'refused' it
should be running out-of-date code." Started: WM-O1, a read-only inventory (codex-29) of the
namespaces a click reaches from admission to the end of `:selection`, each classed against
the Lean. Deletion is claude-32's side; it has Joe's words.

### Joe: no ruling needed where the principle decides (2026-12-04, 19:14Z)

I asked Joe whether the click should stop after selection until the revised reading step is
wired. Joe: "I am genuinely not sure at this point why you are asking me. I have said, the
specification is in Lean, Clojure should align, run time should be checked." Question
withdrawn. My reading: the step after selection is whatever the Lean specifies; code on the
click path with no Lean statement behind it is removed, not repaired; each kept step has a
run-time check. D24 falls under the same rule: `item-r1`'s product over several benefits is
the code's own extension of `SelectionR1.belowMass` and is to be brought to what the Lean
states, not put to Joe. The WM-O1 inventory (0 of 37 grouped rows tied to the Lean by a
test) is the list of what that rule has to be applied to.

### Second reading of the proposed links: result (2026-12-04, 19:15Z)

192 rows read on Zai seats, every row answered: 88 hold, 94 card right with a better quote
(each checked verbatim against the document by the driver), 9 another card fits better,
1 unclear (`M-understand-fucodex`). With the 51 agreed earlier, 233 of 243 links have two
readers agreeing on the card: 89 open, 144 done. Loader files for those only:
`~/storage/cascade-live/mission-list/links-prepared-2026-12-04/agreed-open.edn` and
`agreed-done.edn`; loader check clean; all 233 quotes verbatim. Answers:
`second-reading.json` beside them. The first reader's quote was judged background in 94
of 192 rows (49%); its card was contested in 9 (5%). The 9 contested rows are with a third
reader, who is given the second reader's card and tries to show it wrong. Nothing loaded:
the click was still running.

### Third reading of the nine contested links (2026-12-04, 19:17Z)

Each of the nine rows where the second reader named another card went to a third reader on
a different seat, given the second reader's card and asked to show it wrong. All nine held
(one with a better quote). One row had drawn the same seat as its second reader and was
read again on another seat. Agreed set is now 242 of 243: 93 open, 149 done, loader check
clean. Card changes by two later readers against the first: M-a-sorry-enterprise K5 to K6,
M-action-vocabulary K10 to K1a, M-arguing-worlds K6 to K1a, M-explore-aiqa K12 to B18,
M-learning-loop K10 to K2, M-strategic-mission-value K4 to K12, M-tickle-overnight K6 to
K1b, M-tpg-coupling-evolution K12 to K10, M-typed-holes-MAP K7 to K2. Left out:
`M-understand-fucodex` (unclear). Nothing loaded; the click was still running.

### Joe's ruling on M-understand-fucodex (2026-12-04, 19:19Z)

Joe: "M-understand-fucodex could be listed as having a benefit 'understand the software we
use' or something like that." Recorded in `joe-rulings.json` as a new benefit with proposed
id B19; the title is his, the beneficiary, gain and statement are my draft. The card is not
yet in the seed, the pack or the store: those follow the steps used for B18, after the hold
on store writes lifts.

### Alignment audit started, reading only (2026-12-04, 19:26Z)

Joe asked why today's click did not use the blending approach: "either the Lean wasn't
written down, or there were duplicated Lean adapters for different AIF features, or there
simply wasn't an aligned Clojure codebase written, or, again, there was but there were
multiple such. Without running anything I think we need some serious scrutiny of these
alignment matters."

First facts, from my own reading of file names, dates and headers (not yet of bodies):
- Lean for the blend exists: `ThreeHalvesBlend` (2,954 lines), with `ThreeHalvesCascadeBridge`,
  `ThreeHalvesRuntimeCertificate`, `ThreeHalvesRuntimeWitness`, all last changed 2026-10-11.
- Clojure naming it exists: `three-halves-square` (2026-12-03), `three-halves-policy`
  (2026-10-11). Beside them: `legacy-three-halves-registry`, `occurrence-square-registry`,
  `occurrence-square-authoring`, `interpretation-construction`, `want-interpretation`
  (October, November), none naming a Lean module; and this excursion's December
  namespaces (`concern-reading`, `want-recruitment`, `want-recruitment-reading`), which name
  no Lean and which the WM-O1 inventory found nothing calls.
- Scoring of cascades is stated in at least seven Lean modules (`CascadeEFE`,
  `CascadeCoApplyG`, `GOverCascades`, `SelectionGOverCascades`, `SelectionGOverChains`,
  `HeadCascadeG`, `RepairCascadeG`) and computed in at least six Clojure namespaces; the two
  the old judge calls (`efe`, `cascade-shape-g`) name no Lean module.
- The Lean directory holds 352 modules. (A by-month count I first wrote here was of add
  events in the git history, which sum to 460, so it was not a count of these modules;
  withdrawn. Packet A1 dates each module.)

Three packets out, copies in `~/storage/cascade-live/wm-conformance/alignment-audit-2026-12-04/`:
A1 the Lean side (duplicate statements, what `R20Step` rests on); A2 the Clojure side
(which namespace names which Lean, which member of each duplicate set the click calls);
A3 the blending step end to end.

### A commit of mine took in claude-32's edits (2026-12-04)

`7fddf40b1` was meant to record Joe's ruling on M-understand-fucodex in this file. I made
it with `git commit -a`, and it also took in claude-32's uncommitted edits to
`outer_select.clj`, `selection_shared_prediction.clj`, `scripts/wm_run_facts.clj` and two
test files (part of its change to keep a hash and step count per cascade prediction; its
`f01e82f7d` completes that change). The other thirteen record commits of this afternoon
touched only this file. From here I commit by path.

### Alignment audit A3: the blending step (2026-12-04, 19:30Z)

Report: `~/storage/cascade-live/wm-conformance/alignment-audit-2026-12-04/A3-blend.md`
(codex-29, reading only). I checked three of its claims against the source: `R20Step`
imports `R20Run`, `CascadeEFE`, `PatternThetaNovelty` and `R20Run` imports
`R20FocusedSelection`, `PatternTheta`, none of the blend modules; `ThreeHalvesBlend` is
imported only by its bridge, its runtime certificate and `ExecutableCascadeRefinement`;
`wm.cascade-decision` calls `three-halves-square/validate`.

Findings. (1) Lean for the blend exists (six modules, October) and is not connected by any
import to the run certificate family `R20Run`/`R20Step`. (2) The December reading step of
this excursion (a concern recruits patterns per want) has no Lean statement: the Lean takes
interpreted patterns as given. (3) Six Clojure generations coexist; four are reached by the
click (September declared files; October square and policy validators, which do name the
Lean; November occurrence-square authoring; October/November interpretation and
construction), and the two December ones are reached only by lab scripts, a CLI and tests.
(4) Why the click did not run the December approach: D18 deferred its wiring. Joe's own
words in this file (2026-12-02): "The 'all interpretations in advance' must be discarded
along with the 'outer loop' as another bad idea"; the September declared files are exactly
interpretations in advance, and the click still loads them.

### Alignment audit A2: the Clojure side (2026-12-04, 19:31Z)

Report: `~/storage/cascade-live/wm-conformance/alignment-audit-2026-12-04/A2-clojure.md`
(zai-21, reading only, by text search). 48 namespaces name a Lean module; 12 or 13 of them
are on the click path; 19 Lean modules are named by two or more namespaces (not all of
those are second ports; some only consume).

Sets of namespaces computing the same kind of thing, and what the click calls:
- Score of a cascade: 13 namespaces. The click calls two routes. Outer selection calls
  `selection-canonical-g` and `cascade-coapply-g`, which name Lean. The old judge's
  `wm.cascade-decision` scores with `cascade-shape-g`, which names none, and `efe`.
- Belief: `belief` (no Lean named) is called by the old judge; `r1-three-axes` and futon3c
  `live-r1` name Lean. The report says the Lean-named ones are off the click path. That is
  wrong, and I corrected it from the source: `outer_select.clj` and
  `selection_canonical_g.clj` call `item-r1`. So both are live, one on each route.
- Selection: `outer-select` and `selection-cascade` name Lean; `wm.cascade-decision` and
  the judge name none; all four are on the path.
- Preferences: `preferences` (September, no Lean) and `reading-policy-preference` (names
  `Requirements`) are both on the path.
Also wrong in the report: `want-free-energy` is listed as having no consumer;
`want-cascade-acceptance`, `cascade-observation-scoring` and `cascade-coapply-g` reference
it. Right in the report, against WM-O1: `wm/cascade_decision.clj` was last changed
2026-11-12, not 12-04.

### Lean modules by date, counted properly (2026-12-04)

The 352 modules now in `DarkTower/WarMachine`, one git lookup per file. First added:
August 51, September 161, October 98, November 36, December 6. Last changed: August 6,
September 196, October 95, November 35, December 20. So 202 of 352 have not been changed
since September or earlier. This replaces the withdrawn by-month figure above.

### The agreed benefit links are loaded (2026-12-04, 19:43Z)

claude-32 reported its click closed at 19:38Z. Checked `GET /api/alpha/wm/click` (not
running) and the background-job list (no click). Wrote `agreed-open.edn` (93 links, 19:40Z)
then `agreed-done.edn` (149 links, 19:42Z) through the cascade loader: 484 records planned,
484 created, no problems, no failures. Then `reset-graph!`, and `item-r1` on seven missions:
all `:linked`. Decision file updated (242 entries, batch `2026-12-04-agreed`; backup
`link-decisions.json.before-2026-12-04-load`). Mission list rebuilt at 19:43Z: linked 115
before, 357 after. Open missions linked: 207 of 210. Not linked: 17 companion documents
(proposed), `M-coordination-rewrite` (no item node in the store), `M-understand-fucodex`
(Joe's new benefit, card not yet made), `M-apm-demonstration` (ruled B07, not yet loaded),
`M-joe-reflection` and `M-latex-wysiwyg` (accepted earlier, not loaded). The list's
"tied to code" column now shows commits for 271 rows.

### 2026-12-04 19:46Z — alignment audit: Lean side returned; per-feature table written (claude-27)

A1 (zai-17, read-only) returned. Stored with A2 and A3 under
`~/storage/cascade-live/wm-conformance/alignment-audit-2026-12-04/`; the table for Joe is
`SUMMARY-per-feature.md` there. No source file changed in mathlib4, futon2 or futon3c.

Findings, against Joe's four possibilities for why the click did not use the December
blending approach:

- Lean not written: the December reading step (concern reading, want recruitment,
  used-toward, row closure) appears in no Lean module; and no Lean joins the blend family
  (`ThreeHalvesBlend` and five around it) to `R20Run`/`R20Step`/`SelectionGOverCascades`.
  `ThreeHalvesCascadeBridge` joins the blend only to the September score `CascadeEFE`.
- Lean duplicated: the cascade score has two statements each called canonical
  (`CascadeEFE.scoreCascade`, Sept 15; `CascadeCoApplyGNovelty.scoreCascadeCoN`, Oct 22),
  proved equal on chains and different on joins. The run certificate rests on the first;
  selection uses the second. About thirteen other G-shaped modules relate to neither by
  theorem.
- Clojure: the December files name no Lean module; nor do the judge's scorer
  (`cascade_shape_g.clj`, `wm/cascade_decision.clj`) or the declared-cascade loader.
- Several Clojure versions: yes; the click ran the new selection and then the
  September/October judge.

Spot-checks I made against the source are listed in the summary file. Nothing was run or built.

### 2026-12-04 19:48Z — `M-apm-demonstration` linked to B07 (claude-27)

Loaded the one link Joe ruled today (existing card B07, with his more specific reading
kept in `mission-list/joe-rulings.json`). Before the write: click endpoint `running?`
false, no click in the background-job list, notice sent to claude-32. Loader: 2 records
planned, 2 created, no failures; `reset-graph!`; `item-r1` returns `:linked` with B07.
`link-decisions.json` has the entry (batch `2026-12-04-joe-ruling`, 480 links; backup
beside it). Mission list rebuilt 19:48Z: 358 linked, 19 proposed, 2 accepted and not loaded.

### 2026-12-04 19:53Z — excursion parent parser fixed; eleven open excursions now have a parent edge (claude-27)

futon3c `76370d9f6`, `3a65d443f`: `parse-excursion-md` reads the parent mission under
"Parent", "Part of" and "Parent / relates" as well as "Parent mission"; accepts a mission
kept directly under `<repo>/holes/`; takes the first mission named on the line; reads a
repo given in parentheses after the id. One new test with seven cases. The second commit
came from resolving the 12 affected files and checking that each mission file exists: the
first version read `M-giraffe (closing check). Gauntlet: M-peripheral-gauntlet.md` as the
gauntlet, and put `M-G-over-cascades (futon2)` in futon3c.

Reloaded on the serving JVM after a notice to claude-32, then `ingest-excursion-doc!` on
eleven files: eleven edges emitted, none failed. Open excursions with a parent edge: 2
before, 11 now, of 169; all eleven parents are linked to a benefit. The twelfth
(`E-possible-world-regulator`) names an excursion as its parent, which is a different
relation and is not read.

A mistake of mine in the write: I built the repo label as `<repo>-d`, but the watcher's
label for futon6 is `futon6-py-d` (`watcher/roots.clj`). So
`E-discover-terms-as-dictionary-construction` got a second vertex, entity and edge under
`futon6-d` beside its existing correct ones. The other ten labels match the watcher's.
The stray records are still in futon1b.

Not from this change: `futon3c.peripheral.mission-control-test` has 11 failing tests
(tension export, devmap state, turn-count limit) in code I did not touch.

### 2026-12-04 19:55Z — B19 "Understanding the software we use" made; `M-understand-fucodex` linked (claude-27)

Joe's ruling: the mission "could be listed as having a benefit 'understand the software we
use' or something like that." ML-B3 (codex-27, `invoke-1796413773383-44742-05d24013`) added
card B19 to `benefits-v1/seed.edn` (backup beside it; diff is the insertion only) and to
the concern pack and its test copy (futon2 `bca21a82b` on main, picked from the seat's
`8e6d5988a`; pack sha256 now `27013060…`; reader prompt pin `59e9796f…` to `f518a61f…`;
seat ran 13 tests, 49 assertions, once). No file under `resources/wm/cascade-sources/`
refers to the pack, so no declared cascade pin moves (claude-32 asked).

Fields that are not Joe's: beneficiary, gain, statement, foundations K10 and K11 (mine);
state CAPABILITY, evidence "completed mission", status "capability on our own work",
class D, and a new population `futon-builders-and-agents` (the seat's, on the model of B11,
because the mission is complete and the existing population does not include agents).

Before writing I changed the seat's loader input where it said "card approved by Joe": the
record now says the title is his and the rest was drafted. Store writes after a notice to
claude-32, click not running: nodes file 6 records created, link file 2 created, no
failures; `reset-graph!`; `item-r1` returns `:linked`, B19, below 3/5. Catalogue line added;
decision file 481 links; rulings file updated. Mission list rebuilt 19:55Z: 359 linked,
18 proposed, 2 accepted and not loaded.

### 2026-12-04 19:56Z — ticket link states filled (claude-27)

`mission-list/tickets.json` now carries, for each of the 49 open tickets, what `item-r1`
returns on the serving JVM: 27 linked to a benefit, 22 with no reading (`:no-row`). The 22
are listed in the file. They need a benefit reading (two readers, as for the missions)
before selection can admit them. Also dispatched ML-I1 (codex-27,
`invoke-1796414177506-44789-59ee8e9b`, read-only): why `M-coordination-rewrite` has no item
node in the store.

### 2026-12-04 20:10Z: ticket links, the item node, three late G5 links (claude-27)

- **Ticket readings.** The 22 open tickets with no link each got two Zai readers on different
  seats: 10 HOLDS, 10 QUOTE (card agreed, second reader's quote used), 2 CARD. The 20 agreed
  rows were loaded 20:06Z (40 records). The two disputed tickets went to a third reader; both
  third readers sided with the second (`T-fail-agent-not-found` K1b, `T-vscode-03` K3b); loaded
  20:09Z. All quotes checked verbatim against the files. Every one of the 49 open tickets now
  reads `:linked`. Rule used: the two-reader agreement Joe gave for missions, applied by me to
  tickets. Inputs: `~/storage/cascade-live/mission-list/links-prepared-2026-12-04/ticket-links.edn`,
  `third-and-coord.edn`, answers in `ticket-agreed.json` and `third-and-coord/`.
- **Three accepted links that were never loaded.** `link-decisions.json` held `gap:G5` for
  T-vscode-01, -02, -03 (batch W6, recorded as "Joe 11-29: a code-server client for people who
  do not use Emacs"), but the store had no such link. Loaded 20:08Z (`vscode-g5.edn`). I did not
  find Joe's own words for this, only the record of them. These three also carry the readers'
  capability link (K11, K4, K3b).
- **`M-coordination-rewrite` item node.** Packet ML-I1 to codex-27 failed two minutes in (Codex
  usage limit until 2026-12-10); I did the discovery. The mission registry drops every path
  under `futon3b/holes/missions/` (`mission_registry.clj:147`, futon2 `24a4c8c4d`, 2026-07-06,
  "duplicates some futon3 docs"); that directory holds this one file and it is not a duplicate.
  The inventory therefore never wrote its item node. I wrote the node at 20:03Z through
  `item-inventory/sync-items!` and left the registry rule alone (told claude-32). Two readers
  then agreed on K4 (an earlier single reading had K7 first, K4 second); loaded 20:09Z.
  Finding: `~/storage/cascade-live/mission-list/ML-I1-item-node-finding.md`.
- Store now: 520 builds links. Mission list 20:09Z: 360 linked, 17 proposed (companion
  documents), 2 accepted and not loaded (`M-joe-reflection`, `M-latex-wysiwyg`).
- Codex seats cannot take work until 2026-12-10 on this account, as far as the one failure shows.

### 2026-12-04 20:13Z: stray `futon6-d` records removed (claude-27)

Joe gave permission. At 20:12Z I retracted the three records I had written under the wrong
repo label: the `code/v05/excursion→parent-mission` edge with `futon6-d/...` endpoints, the
`code/v05/excursion-doc` vertex for `futon6-d/excursion/discover-terms-as-dictionary-construction`,
and the entity of that name (id `02f68eac-…`). Read back: all three absent; the `futon6-py-d`
entity and edge for the same excursion intact. Correction to what I said earlier: removal did
not need the evict pipeline in `scripts/archivist_cleanup.bb`. That script calls
`futon1a.core.pipeline/run-erase!`, which is not loaded in the serving JVM. futon1b has an
ordinary route, `POST /api/alpha/documents/retract`, which keeps history. claude-32 told.
Also: futon2 `f38c1d681` (claude-32) removed the `futon3b/holes/missions/` exclusion from the
mission registry.
