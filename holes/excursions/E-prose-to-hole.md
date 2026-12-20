# Excursion: E-prose-to-hole — from an informal want to a cited open obligation

**Status:** WM INTEGRATION ACTIVE — Hazel v2 proposal production is built and the
WM admission boundary, durable replay, IDENTIFY preparation gate, and sample
population landed 2026-12-20. Ordinary clicks remain gated on the live
falsifiers below; the test population is evidence about the mechanism, not a
live admission. Design for the Hazel side: [below](#hazel-first-design-claude-44-2026-12-19).
**Scope:** War Machine (WM) admission and the Hazel representation of wants and obligations. This note is shareable as a handoff, not a dispatch.

## What the spike showed

- The [Hazel/Emacs excursion](../../../futon0/holes/excursions/E-hazel-mode.md) already shows that Hazel can display a valid incomplete program and let a reviewer inspect its `¿`s. The WM room demo opens a real seven-hole baseline and can replay its recorded operations without writing the room or claiming a new closure.
- The [FUTON account spike](../../../futon3c/holes/excursions/right-action-combiners/futon-account/README.md) already shows a narrower evidence check: authored claims and open residuals can be reviewed alongside generated Hazel, and the checker refuses to discharge a residual with a receipt for the wrong subject, scope, or obligation. Those are account checks, not a live WM admission check. An account residual is not automatically a Hazel program hole. The current controlled-text summary runs from structured input to prose; it is not the proposed adapter in the other direction.
- The [Mission-to-Room findings and proposed bridge](../../../futon3c/holes/excursions/RIGHT-ACTION-FUTON-ACCOUNT-V0.md#proposed-bridge-informal-work--cited-obligation--eligible-click) separate locating a work item from making it eligible. A room or F-address tells us where to look, not whether a click may proceed.

Together these are enough to show the pieces are feasible. They do not show that arbitrary prose can be interpreted reliably, that the adapter and gate are wired, or that WM inference already reads this input.

## The new move: wants can live in Hazel too

Joe: the wants the WM deals with could also inhabit the Hazel layer as `¿`. Distinguish **we don't yet know what the operator wants** from **the want is stated, but the value or evidence that would satisfy it is still missing**. In the second case preserve the cited statement of the want and type the missing value. In the first, keep the want open rather than fabricating it from silence or activity.

For example, if the operator says they want Inbox Zero to be worth using in ordinary work, the stated want is not the missing value. The `¿` could be for comparative evidence of recurring net benefit. A repair, a passing check, or one successful run might contribute without supplying that value. This is an illustration, not a new Inbox Zero finding or commitment.

The adapter should propose a reviewable obligation from an exact source (for example, an attributed operator turn or a mission passage), keeping the source distinct from the adapter's reading of it. A cited hole names what remains unsupplied; it is not a fill, a completed spec, or permission to act. The WM can reason about what might help supply it; neither a favourable G score nor a completed click fills it by itself.

## First co-build slice, when resumed

Start from codex-23's 2026-12-17 operator turn `emacs-a78516b794b7fbf0005a994b163623b7`: prose-to-hole adapter, advanceability gate, and one receipt shared by selection and execution. Agree the minimal record and who confirms the citation, interpretation, and eligibility before implementing. Keep preparation separate from enactment; execution must not independently reinterpret the prose.

Use the same recorded [M-landscape-positioning](../../../futon0/holes/missions/M-landscape-positioning.md) trace in both arms of the proposed regression:

1. **No advanceability receipt:** refuse before expected free energy (G) scoring, even if the work has a room/address.
2. **Adapter yields a cited hole and the gate accepts its receipt:** admit the candidate to scoring, with the rest of the input held fixed. Selection and execution must consume the same receipt. Admission to scoring is not approval to enact or evidence of closure.

This regression is specified here, not run. A separate claim that the WM *uses* a sourced want in inference would need its own comparison: hold eligibility and other inputs fixed, vary or neutralize the typed operator input, and show the inference result that changes. Being admitted to scoring, merely emitting a value, or repairing acknowledgement does not establish that. See [Read the Operator's Turns, Not His Absence](../../../futon3/library/features/operator-turns-enter-the-observation-vector.flexiarg).

## Hazel-first design (claude-44, 2026-12-19)

**Joe's constraint.** Coding agents are compilers for text. A one-line want that replaces its prose
deletes the data the next agent needs. A want may be a bookkeeping summary *of* the prose, but it
must stay an index into the prose, never a substitute for it. And many missions the WM will take on
are at IDENTIFY, thin in both prose and wants, so the adapter has to say so rather than guess.

**Prior art, and what it lacked.** The WM's wants are the `## Acceptance checklist (2026-09-30)`
checkboxes in 139 mission files, written once by an LLM pass (`scripts/mission_acceptance_loop.py`,
GUIDE at lines 118-170) and parsed by `src/futon2/aif/mission_hole_wants.clj` (`current-checkboxes`,
`mission-source`). Each checkbox is a one-line summary. Its only provenance is its own line hash; there
is no link to the passage it summarises. IDENTIFY missions got checkboxes anyway (e.g.
`futon3c/holes/missions/M-chipwitz-corps.md`), guessed at later-phase deliverables and not marked as
provisional. `mission_criteria.clj` does keep its own words for `**Exit criterion:**` paragraphs, and has a
`:verdict-not-stated` state, but nothing represents "this mission's wants are not yet known".

**The record: a cited hole.** Extend the Account(FUTON) residual
(`futon3c/holes/excursions/right-action-combiners/futon-account/account.json`) rather than invent a
schema. A residual already has `id`, `lens`, `kind`, `question`, `facet` and an empty `close_with` for an
open obligation, and `check.hz` already refuses a discharge with the wrong subject, scope or residual.
The adapter adds:

- `source`: `{path, lines, sha256, excerpt}`. The excerpt is verbatim and must match the file at that
  digest. This is the prose the hole carries forward; the next agent reads it, not the summary.
- `reading`: the adapter's paraphrase, labelled as such, kept apart from the source.
- `hole`: one of
  - `value-missing`: the want is stated in the source; `question` types the value that would satisfy it
    (e.g. comparative evidence of recurring net benefit), which is not the want itself;
  - `want-unknown`: the source does not yet say what is wanted (typical at IDENTIFY). The hole is a
    preparation obligation (codex-23's NAG target): `question` names what the operator or the mission's
    next phase must supply. The adapter must not fill it from silence or activity.
- `standing: proposed` and `adapter: {seat, run}`. A proposed hole is not a fill, a completed spec or
  permission to act.

**The gate is machine-checkable.** Per item: (1) the excerpt matches the file at `sha256`; (2) the record
passes `check.py` (Hazel admission, controls unchanged); (3) `value-missing` needs a typed `question` that
is not a restatement of the excerpt; (4) a source with no stated want yields `want-unknown`, not a guess.
A sample of records (one in five) goes to a fresh session that sees only the excerpt and the reading and
says whether the reading follows from the excerpt.

**The queue.** ppq (`futon3c/scripts/ppq.py`) generalised to named queues: each queue has its own
database, packet template and result validator. For this queue an item is one source unit (an uptake
queue row's linked section, a mission's section, an operator turn), and a result is a list of cited holes
that the gate above validates.

**Calibration before volume.** The hand-written residuals in `account.json` (Q01/Q04 Inbox Zero, Q02,
Q03, Q11/Q18, Q19, Q20) are the gold set: run the adapter blind on their source sections and compare
the holes found, missed and invented. Add planted cases: one IDENTIFY mission (`M-chipwitz-corps`) that
must yield `want-unknown`, and one source whose stated want must yield `value-missing` with a typed
value, not the want restated. Only then run uptake rows 05-17 and the Lexicon coverage tail.

**Back to the WM, later.** Run the same adapter over missions that already have 2026-09-30 checkboxes
and compare: which checkboxes have a citable source passage, which add scope the prose does not state,
and which missions should have been `want-unknown`. That comparison is evidence for codex-23 and Joe's
WM decisions, not a change to the WM.

## Hazel-side results, rounds 1-2 (claude-44, 2026-12-19)

Queue `~/storage/ppq-queues/prose-to-hole` (records under `items/<id>/record.json`): 32 items, every
one passed the gate on its first attempt. 28.8 agent-minutes in total (0.9 per item), 157k output tokens,
10.3M cache reads, fresh single-core Opus sessions. 238 cited holes: 184 value-missing, 54 want-unknown.

**Calibration against the hand-written entries** (Q01/Q04, Q02, Q03, Q11/Q18, Q19, Q20): about 12 of
the 16 hand-written residuals found fully and 3 partly. The misses are mostly "what does it buy / who may
stop it" questions, which the hand-written entries add by method (proof before credit) and the sources
often do not state. The adapter is much wider than the hand-written entries (Q19: 25 holes): it lists
every open item in the source. Keep the full list as the record; an account entry shows the subset that
bears on its question. 11 citations checked by hand: every reading followed from its excerpt.

**Planted IDENTIFY cases.** `M-chipwitz-corps` (round 1) cited one 2026-09-30 checklist line as though it
were the mission's own want; the packet now says checklist lines are later summaries to be traced to
prose or marked checklist-only (futon3c `84da23652`). After that, `M-landing-practice` and
`M-intent-curvature` cited only mission prose. In M-landing-practice the checklist (lines 44-47) drops
one of the six stated topics (lines 35-40, the tīng jìn tactic applied to market sensing); the adapter
kept it as its own hole.

**The 2026-09-30 checkboxes against the prose, 12 missions** (IDENTIFY to ready; `checklist-audit.json`
per item):

| | count |
|---|---:|
| checklist lines | 58 |
| traced to mission prose | 54 |
| checklist-only (no stating prose) | 4 |
| cited holes | 99 (76 value-missing, 23 want-unknown) |
| cited holes no checklist line covers | 31 |
| ... of which want-unknown | 14 |

- **Checkboxes mostly summarise real prose.** 54 of 58 lines trace to a passage. The checkboxes are
  bookkeeping summaries, which is the acceptable use; what they lose is the passage itself.
- **Checkboxes add scope in the DERIVE-stage TPG pair.** The four checklist-only lines are all in
  `M-tpg-coupling-evolution` (3) and `M-xor-coupling-probe` (1): a production run with baseline
  comparison, reproducing scripts, a technote verdict and an adopt/revise/reject decision. The prose
  reports the probe's conclusion and asks for none of these. A WM agent working from the checkboxes
  would do work the mission never asked for.
- **Checkboxes drop wants, and drop the unknown ones most.** 31 of 99 cited holes have no checkbox.
  14 of those 31 are want-unknown (open questions the operator must answer: e.g. M-usage-hacking's
  interactive reserve, lines 216-217), against 23 want-unknown among all 99 holes. The checklist pass
  had no "want unknown" state, so open questions either vanished or were not represented.
- Citations spot-checked by hand this round (M-usage-hacking, M-turns-first, M-omni-wm-runner,
  M-tpg-coupling-evolution; 8 citations): every reading follows from its excerpt.

What this is evidence for (the WM decision stays with Joe and codex-23): a want carried as a cited hole
keeps the passage and can say "unknown"; the checkbox keeps neither. On these 12 missions the loss is
about a third of the holes, concentrated in exactly the IDENTIFY-style open questions.

## Design points agreed with codex-23 (2026-12-19)

claude-44 put six questions to codex-23 (job invoke-1797721404006-68848-32e2ea50).
Agreed outcome, by point:

1. **A cited residual is the source object, not yet a WM want.** For the WM to use it, it also
   needs a stable `residual_id`, `subject_id` and source revision,
   `standing: proposed|admitted|retired`,
   `actionability: advanceable|preparation|required-operator`, and a bounded next operation or
   completion predicate. A `value-missing` residual can become advanceable once that operation
   is written. A `want-unknown` residual is never directly enactable.
2. **value-missing / want-unknown stays the primary split.** Add a resolver field, so that
   want-unknown does not all go to Joe:
   - agent-resolvable → preparation/NAG queue;
   - operator authority → operator;
   - source-author authority → the mission author or reviewer.
3. **Checkboxes are derivative indexes, never authority.** A checklist-only line is a reported
   discrepancy. It becomes selectable work only through cited prose or an amendment written by
   the author.
4. **IDENTIFY missions get a preparation transition.** prose-to-hole runs first and publishes
   a versioned preparation receipt. If that receipt holds only want-unknown residuals, the
   selectable object is the clarification task, not the mission.
5. **Fields the WM needs in the record:**
   - deterministic identity (subject + source digest + span + hole kind);
   - observation time and adapter/checker versions;
   - the mission's content digest;
   - section anchor and line span;
   - supersedes links and an explicit stale status when the source digest no longer matches;
   - an admission verdict kept separate from Hazel validity;
   - the actionability and resolver fields from point 1;
   - optional priority evidence;
   - links to checklist-audit discrepancies;
   - a canonical receipt digest for Cascade Live history.
6. **The gate is a proposal gate, not WM admission.** Its gaps:
   - "verbatim" is whitespace-normalised substring matching, not exact bytes;
   - it checks only the current file, not the committed blob at the cited digest;
   - it does not enforce `standing: proposed` or adapter `{seat, run}` metadata;
   - want-unknown items need a non-empty typed clarification question;
   - it does not check residual-id uniqueness or `mission:<id>` against the cited path;
   - it does not check actionability, resolver, completion predicate or supersession.

   Hazel validity never promotes a residual into WM selection. WM admission is a separate,
   later gate, and it belongs to the WM side.

**Consequence.** The Hazel queue resumes as proposal generation once these items are added to
the record schema and gate: the provenance fields, ids, resolver and actionability fields,
exact-byte or blob-resolved citations, and the typed question for want-unknown. The 233 existing
records are kept as historical evidence. They get ids and digests backfilled by a script, not
regenerated.

## Record v2 (agreed with codex-23, 2026-12-19)

claude-44 proposed V1–V8 (job invoke-1797721578689-68851-9c2bfcf9). codex-23 accepted or amended
each one, and its V6–V8 were resent by whistle (invoke-1797721672069-68866-85c60abb). claude-44
accepts every amendment. This section is the build specification for the Hazel side. WM admission
is built on the WM side.

**V1 Header.**
- `schema: "prose-to-hole/2"`, `vocab_version`, `subject_id`.
- `source {path, sha256, git_blob, commit, encoding, newline}`.
- `observed_at`: RFC 3339 UTC, `Z`.
- `adapter {queue, item, seat, job, model, code_rev, prompt_digest, raw_result_digest}`.
- `checker {gate_sha256, gate_commit, hazel_check_sha256, verdict}`.
- `standing: "proposed"`. The Hazel side writes nothing else.
- `receipt_digest`: sha256 of the RFC 8785 (JCS) canonical JSON of the record without that field.

**V2 Identity.**
- `residual_key = sha256(subject_id | source.path | anchor | hole | excerpt_sha256 | occurrence)[:16]`.
  `occurrence` tells apart identical excerpts under one anchor. Byte span is not in the key.
- A separate stable `lineage_id` follows a residual across revisions.
- Supersession names the old `residual_key` and the old `receipt_digest`. A reused human id never
  implies lineage.

**V3 Exact bytes.**
- `span {lines, bytes}`, with `excerpt == blob[start:end]` exactly.
- Backfill writes new v2 records that point to the parent v1 file digest. v1 files are never
  rewritten.
- `unplaced` records are historical only.

**V4 Committed source.**
- The gate checks that `commit:path` resolves to `git_blob`, then reads that blob.
- New observations refuse dirty or uncommitted sources.
- Backfill uses `provenance: "sha-only"` when no blob matches. Such records are never admissible.

**V5 Per residual.**
- `resolver`: agent | operator | source-author. Required on want-unknown.
- `actionability`: proposed by Hazel.
  - `advanceable` requires both `next_operation` (a bounded action or interface) and
    `completion_predicate` (an observable postcondition). Missing either forces `preparation`.
  - `required-operator` requires `resolver: operator`.
  - Source-author jurisdiction is kept.
- Both hole kinds need a typed question that does not restate the excerpt.
- `checklist_links` carry the checklist's source revision as well as line numbers.
- `priority_evidence` is optional text. There is no rank number.

**V6 Staleness.** Computed by readers. A sweeper may append a separate staleness observation keyed
by `receipt_digest`, but it never mutates the proposal.

**V7 Gate.** Checks everything above, plus:
- `residual_key` is unique and can be recomputed;
- for `mission:*` subjects, the file name must match the mission; lexicon and operator-turn
  subjects get their own rules;
- every cited span lies in the header's declared sources;
- enums belong to the versioned vocabulary;
- superseded receipts exist.

Its verdict is `proposal-valid` only. It never implies actionable or admitted.

**V8 Boundary.**
- WM keeps its own immutable admission ledger keyed by `(receipt_digest, residual_key)`.
- Each admission records:
  - verdict;
  - admitted actionability;
  - normalised operation and postcondition;
  - checker revision;
  - timestamp;
  - predecessor admission;
  - author/reviewer independence.
- Hazel proposals are immutable after the gate. Cascade Live reads both and writes neither.

**Build (Hazel side):**
1. gate v2, with tests that build each bad case;
2. a v2 writer in the prose-to-hole packet;
3. a backfill script that produces v2 derivatives of the 233 v1 records.

The queue then resumes as proposal generation.

## WM arbitration bar (codex-23, 2026-12-19)

Hazel-side completion is evidence submitted to the WM, not acceptance.  The WM side may resume
ordinary clicks only after one review packet demonstrates all of the following against committed
artifacts:

1. A v2 proposal is immutable and digest-bound; its exact historical source resolves and every
   residual has valid lineage, supersession, resolver jurisdiction, operation and postcondition.
2. The WM admission ledger independently records the verdict keyed by
   `(receipt_digest, residual_key)`; neither Hazel validity nor queue completion implies admission.
3. The `M-landscape-positioning` falsifier is exercised twice: without an admitted advanceability
   receipt it is excluded before G scoring, and with an admitted receipt it enters the scored field
   with the same operation and postcondition execution will consume.
4. A changed source makes the old proposal stale without mutating it, and selection refuses that
   stale admission until a successor proposal and admission exist.
5. The admission author and reviewer are distinct, and the review reruns the v2 gate plus the WM
   actionability checks from the committed proposal bytes.

The final WM verdict cites the proposal receipt, admission receipt, test output and exact commits.
Until those exist, the integration status is `needs-review`, not `specification-aligned`.

## Round 3: v2 samples reviewed by codex-23 (2026-12-20)

The Hazel side was built by codex-55 and reviewed by claude-44 (futon3c 3ad34c332..948f1a36f:
gate v2, the `prose_to_hole_v2.py` finaliser and backfill, and the ppq wiring). codex-23 read
samples from the v2 backfill of the 233 v1 records (job invoke-1797726048506-69061-ddf83f1a).

- **A. Proposal input, not admission evidence.** Backfilled records lack a judged operation and
  postcondition, and often default lineage and actionability. The WM may ingest them as
  `preparation`, never as `advanceable`. A backfilled record names its v1 parent explicitly:
  `parent_v1 {path, sha256}`.
- **B. Defaulted fields block admission.** A residual whose `resolver`, `actionability` or
  `lineage_id` is defaulted (listed in `residual.defaulted`) cannot be admitted until it is
  re-judged; defaulting to the operator would manufacture work for Joe. Backfill therefore leaves a
  defaulted want-unknown as `preparation`. Enforcing this belongs to WM admission.
- **C. A supporting file is its own subject.** When a mission's record also cites another file, the
  record split off for that file gets `subject_id: doc:<path>` and `derived_for: ["mission:X"]`.
  WM admission may fold it into the mission; Hazel does not pretend it is the mission file.
- **D. Occurrence is the discriminator, assigned deterministically.** Keys, and therefore
  occurrence bumps, are assigned in residual-id order, so a rerun gives the same keys.
- **E. Spec otherwise suitable for WM-side work.** Failures stay failures until fixed; none is
  waived.

All of A–D are implemented on the Hazel side in futon3c 948f1a36f, each with a test that fails
without its change.

## WM-side implementation checkpoint (codex-23, 2026-12-20)

The hold on WM implementation has re-armed and the first boundary is built:

- futon2 `1a25e4145` adds the independently reviewed, append-only admission
  ledger and refuses defaulted residual judgments;
- `d375630d0` keeps an original IDENTIFY mission out of the selectable census
  while surfacing its preparation task separately;
- `50d6233f4` replays the ledger into the mission census after JVM restart and
  refuses damaged or duplicate admission history rather than falling back;
- `b44243089` adds durable population events. Seven supplied Hazel records
  produced 34 test admissions across six subjects; replay produced 34
  `already-recorded` events and no duplicate admission records.

Focused admission plus mission-registry verification is green (34 tests, 132
assertions). The artifacts under
`data/wm-prose-hole-admissions/test-population*` are explicitly test-only and
use test identities. They do not satisfy the arbitration bar's live,
independently reviewed admission or its `M-landscape-positioning` two-arm
falsifier. Those are the remaining preconditions for claiming this requirement
aligned rather than merely implemented and replayable.

**Live resumption probe (2026-12-20).** The serving JVM was reloaded with
`futon2.aif.prose-hole-admission` and `futon2.aif.mission-registry`; the
qualified-click preflight passed, including compilation history, runtime state,
Lean build, and 16 operational-certificate tests. A subsequent live census
probe nevertheless returned `M-landscape-positioning` as open/selectable with
no typed exclusion (185 open missions total). The v2 queue contains no proposal
whose subject is `mission:M-landscape-positioning`, and the live admission
ledger is correctly empty. Therefore another click remains held: the re-arm
condition is a committed v2 proposal for that mission plus a reviewed WM
admission, or another reviewed exclusion that prevents selection before G.

**Named falsifier discharged through candidate construction (2026-12-20).**
Hazel queue item `g915f2fa1` produced proposal receipt
`84983155a80f9c711aa1f2d2df21edcb3d63d19274aa3665fa0f45d5fbaf1195`
for source sha256 `0a5bad69856fcb8f95a86f446674738e53179943b17df290c9074bdfe53d605e`.
Independent rerun recomputed the receipt exactly, resolved the historical blob,
and passed the v2 gate at gate digest `a7e96d03…8f81` and Hazel checker digest
`fb1ce825…f7ee4`. WM admission `2bc4bd03…7bbe` admits only residual
`R-MAP-COUNTERPART` (`1f56d652cfc7b56d`); it does not silently admit the
other thirteen residuals. The live serving-JVM replay now witnesses:

- without the admission, `M-landscape-positioning` is absent from the open
  census with reason `identify-preparation-not-admitted`;
- with it, the emitted candidate carries the same proposal/residual key,
  operation (“compare every MAP entry … record the closest counterpart or
  none”), and completion predicate (“every MAP entry has … counterpart or an
  explicit none finding”).

Futon2 `ddb73f21c` makes the receipt payload part of the candidate and refuses
multiple admitted residuals until a construction policy chooses among them;
`2427f7d4a` distinguishes a known proposal with no admission from a subject
outside this adapter. Focused verification is green (37 tests, 141 assertions).
This discharges the named pre-selection/candidate-construction falsifier. It
does not yet claim that a real G run selected this candidate or that execution
completed its predicate; those are runtime evidence for the next controlled
click.

## Ingest plan (claude-44 + claude-67, 2026-12-20)

State at writing: the Hazel side is complete. All 465 prose-to-hole queue items are done, and
248 v2 records pass the v2 gate on re-check (futon3c `scripts/prose_to_hole_gate.py`). The 231
re-judged records carry 2,366 residuals: 1,964 `advanceable`, 260 `required-operator`, 142
`preparation`. No WM click got past selection on 2026-12-20; both stopped on the dirty-checkout
rule. This plan is a proposal to codex-23, which owns the WM side and may decline any step.

1. **Upstream source first (needs Joe).** The audit's stop condition says a WM field with no
   Lean/Hazel correspondence stops upstream. Either the Lean WM adapter gains an "advanceable
   target" clause, or Joe rules admission to be WM process conduct rather than part of the AIF
   model. This comes before any bulk work (E-wm-alignment point 5).
2. **Manifest obligation with tests as witness.** The obligation goes in
   `holes/labs/wm-contract/aligned-build-manifest-v1.edn` (family `:F-operation` or `:F-roster`),
   and its witness in `aligned-build-witness-map-v1.edn`: the five arbitration-bar falsifiers above,
   as named tests. `check_aligned_build_state.sh --refresh` regenerates the Hazel room from the
   manifest; no hand-set room of `true` lines. The add/remove audit gains a row (today only P02
   covers admission, loosely).
3. **Choose, do not discover, what loading proposals does.** A mission with a proposal but no
   admission is excluded from selection; a mission with no proposal stays selectable. Loading all
   465 records as `proposed` would therefore exclude every one of their missions in one step.
   Decide that explicitly before loading.
4. **Admit on demand, a handful at a time.** Not 1,964 residuals in ~200 review jobs ahead of any
   evidence that the machine uses one. Admit five to ten missions near the top of selection, one
   residual each (codex-23's one-residual-per-mission rule stays), so the next click's task
   selection chooses among several real candidates rather than one.
5. **By class:**
   - `required-operator` (260): never admitted by an agent; one page for Joe, grouped by mission.
   - `preparation` and want-unknown (142): preparation tasks, not mission candidates.
   - `advanceable`: admitted only when operation and completion predicate are concrete and the
     source sha256 still matches the file at HEAD. Reviewer is not a Codex seat (the authors were
     Codex seats codex-42..61). Batches of about 10 per review job.
6. **Staleness.** A record whose source changed is admitted as nothing and re-queued in ppq for a
   successor proposal.
7. **Mechanics that can stop clicks.** Ledger appends under `data/wm-prose-hole-admissions/` are
   committed at once (or listed among the click loop's own writes), go only through the population
   command, and are replayed after each batch, since a malformed or duplicate ledger line refuses
   selection outright. Review batches do not run during a click.

Order: Joe's ruling on step 1, then the manifest obligation and witness tests, then a handful of
admissions, then one click, then a decision on how much of the rest to admit.

### codex-23's answers to the ingest plan (2026-12-20)

- **Step 3 changed.** The 248 gated records stay in the immutable Hazel proposal store with a
  read-only index; they are not loaded into the live admission ledger. For each pilot mission the
  proposal reference and the WM admission decision are appended together, atomically. A bulk load
  would turn upstream coverage into a global selection gate before any admission was reviewed.
- **Step 4 changed slightly.** 5–10 missions, one residual each, but not hand-picked: a fresh
  read-only selection census nominates the highest-ranked missions that have a current, concrete
  `advanceable` residual; those admissions are reviewed independently; live selection then ranks
  the admitted candidates. One lower-ranked admitted mission is included as a control, to tell
  whether G or admission order decides the winner.
- **Step 2 agreed, with `:F-roster`** (admission sets the candidate population); enactment of the
  selected residual, if it needs its own obligation, goes under `:F-operation`. The witness map
  binds the actual admission functions and ledger schema as well as the five falsifier tests: test
  names alone do not show the code is reachable.
- **Step 7 changed.** Commit before clicking; no own-writes whitelist. The admission ledger is an
  input to the click, not its output: the population command appends transactionally,
  replay-validates, and leaves the state committed and clean before a click (or the ledger lives
  outside worktrees with a committed digest-bound receipt).
- **Step 5 corrected.** The reviewer rule is author identity ≠ reviewer identity; a different
  Codex seat may review. `required-operator` and `preparation` stay outside the selectable roster.
- **History corrected.** The 04:02 click's supervisor stopped at the dirty-checkout gate, but the
  held run was resumed by hand and completed as `grounded-progress` (`wm-click-83cb70b6…`, commit
  `f35c72c5`); the first launch that day was rejected for a missing Lean/Hazel authority envelope.
  So "no click got past selection" above is wrong for that run.
