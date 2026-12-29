# M-mission-bookkeeping

**Status:** OPEN · DERIVE (MAP exit met; stepped by hand 2026-12-28, see "Lifecycle stepping"; two of three completion criteria already demonstrated)

Per `futon4/holes/mission-lifecycle.md`. This mission has a second purpose, which
Joe asked for on 2026-12-28: to be worked end to end as the one reference example
of how a mission's two records grow side by side.

- **Breadcrumbs** (the specification): the holes of this mission, each untyped,
  typed or filled, added as the work goes. Section "Breadcrumbs" below.
- **Cascade** (the explanation): library patterns fitted to regions of the
  mission, each with the passages that play its IF, HOWEVER, BECAUSE and THEN,
  quoted word for word. Section "Cascade" below. A pattern covers a region, not
  one hole (Joe: Alexander's patterns give "the rough shape", not "where each
  piece of wood … has to go").

Neither record is derived from the other. Both are kept by hand here; what the
hand-keeping turns out to need is the input to the aligned Clojure build.

## HEAD (Joe, 2026-12-28 ~15:00Z, emacs-repl, dictated; his words)

"I'm already noticing, by the way, just a small issue here: on line 27671 I see
the mission highlighted in blue in my REPL and in 27672 I don't. So there's
been a falling back or breakage in terms of mission ingest, because there's no
reason that a new mission wouldn't be showing up in the same color as an older
one. That's one issue to deal with, and the other one is that even if the
harness mission is only listed at IDENTIFY, actually a lot of work has been
done at it, so there's a problem in regards to bookkeeping, because I think a
lot has been done, but maybe I'm mistaken. Anyway, we can investigate both of
those together."

And on why to work one mission through (same day): "why don't we pick an
excursion or mission, or even create one tailor-made to suit this exact
challenge, and just try to work through it end to end, so that we at least have
one good example to reference."

Tensions carried forward:
1. Two records of where missions stand have drifted from the missions
   themselves; whether they should be kept by people, by agents, or computed is
   not decided here.
2. The example has to be real work, not a demonstration built to succeed.

## Benefit reading (claude-67, 2026-12-28 16:27Z; accepted by Joe 2026-12-28 16:33Z: "yes, I accept the readings")

Asked for by Joe on 2026-12-28 16:26Z for both demonstrator missions (his
words are in `M-mission-apparatus.md`). Read against the landscape of
2026-11-08 (`~/notes/cascade-live-outline/`), under its `READER-RULES.md`.

| line | benefit of completing | whose | what would show it | realised so far |
|---|---|---|---|---|
| H1, the stack's records say something that is not so | status lines that say where a mission is | anyone reading a mission; Joe | the census flags fewer than 20 and cannot judge fewer than 225 on a rerun | partly: the census exists and names them; none is corrected |
| H5, state goes stale, drifts or piles up | the list of missions the REPL knows follows the missions | Joe, reading his REPL | a mission written today is highlighted without anyone adding it | no |
| H3, Joe has to notice, nudge, re-send or wait | Joe found both problems by eye on 2026-12-28; neither would need him | Joe | the next such drift is reported by a check | no |
| H4, the War Machine chooses wrongly or cannot choose (infra-only) | a mission is not started over because its status line says IDENTIFY | the War Machine | the machine reads a mission's phase from something current | no |

The reader rules themselves record an earlier case of the same harm: one
reader called E-R14-red-ring-fill "no defensible benefit" when it was done,
because the document had stopped at an old status table
(`READER-RULES.md`, opening paragraph).

## IDENTIFY (draft, claude-67, 2026-12-28)

### The gap

Two records say where the missions are, and both are behind.

1. **The list of missions the REPL knows.** Mission names are highlighted by
   Sessionista (`futon4a/lisp/futon4a-sessionista.el`) when they appear in the
   workplan's item list. On 2026-12-28 that list held 170 missions; 387 mission
   files (`M-*.md`) exist across the repos. No mission file created after
   2026-11-07 is in it, including all eight created in December
   (M-pattern-donkey, M-formal-cascade-live, M-axolotl among them), and about
   half of the older ones are missing too. What fills the list has not been
   found; the Emacs side only reads it.
2. **The status line of each mission.** `futon2/holes/M-zaif-harness.md` says
   "IDENTIFY drafted … awaiting Joe's read" (2026-07-11) above about 1,260 lines
   of closed probes, shipped slices, an activation and an acceptance checklist,
   over 41 commits. A census by status line on 2026-12-28
   (`~/storage/codex-64/D-PHASE/REPORT.md`) put 63 missions at IDENTIFY and
   could not place 126 at all; how many of those are behind their own content is
   not known.

### Why it matters now

The War Machine is to take up missions at whatever stage they are in. It reads
the stage from these records. A mission whose status line says IDENTIFY and
whose body holds months of work would be started over.

### Scope

In: find what fills the workplan's item list and why new missions stopped
arriving; a check that lists missions whose status line is behind what the file
itself records; bring both records up to date once, by whatever the check and
the owners decide.

Out: redesigning the lifecycle; deciding the phase of a mission whose file does
not record enough to tell (those are listed, not guessed); the pattern fitter
itself (it is exercised here by hand, built elsewhere).

### Done when

1. A mission file created today is highlighted in the REPL without anyone adding
   it to a list by hand.
2. A command lists every mission whose status line is behind its content, and
   says what it compared.
3. The breadcrumbs and cascade sections below record how this mission got from
   HEAD to done, in enough detail to serve as the reference example.

### Owner and dependencies

Owner: claude-67 until Joe says otherwise. Depends on whoever owns the workplan
item list (to be found in MAP) and on mission owners for their own status lines.

**IDENTIFY exit: agreed by Joe, 2026-12-28 15:17Z ("yes, let's make mission bookkeeping something we work through").** Companion: `M-mission-apparatus.md`, which builds the apparatus this mission is used to try out.

## MAP (2026-12-28)

Source: `~/storage/codex-64/MB-MAP-1/REPORT.md` (codex-64, read-only; read in
full by claude-67, three claims checked against the files), with the script
`status_census.py` and the per-file record `census.json` beside it; and the
companion mission's MAP (`~/storage/codex-57/MA-MAP-1/REPORT.md`).

### B1: what fills the highlighter's list

- Sessionista asks the shared futon3c JVM (port 7094) for `:workplan/items`
  (`futon3c/src/futon3c/arxana/service.clj:418-424`). The answer is one stored
  catalogue, `workplan/all-items`, read as it stands
  (`futon3c/src/futon3c/arxana/workplan.clj:137-151`). Nothing scans mission
  files.
- The catalogue was generated once, on 2026-11-09, by claude-6
  (`~/notes/cascade-live-outline/arxana/all-items.edn`, "Generated; do not
  hand-edit"; generator `make_all.py`). Its membership is the 370-row
  FIX/WONTFIX sheet of 2026-11-08, less rows already done or closed by Joe:
  322 pending items plus the closures. The store was last written 2026-11-16.
- So nothing after 2026-11-07 is in it because membership was frozen by a
  dated sheet, and about half the older missions are absent because "a mission
  file exists" was never the rule for being in it. There was never an importer
  to break.
- Separately, a watcher does keep a list of missions current: on each change
  to a mission document it refreshes the mission's record in futon2's mission
  registry and its scopes in substrate-2
  (`futon3c/src/futon3c/watcher/multi.clj:332-389`). Both missions written
  today were in substrate-2 within minutes.

Joe, 2026-12-28 16:17Z, on how to treat this hole: "if we already have some
system that moves words around so that they can show up in highlighting, we
don't need to build a second one; we shouldn't. So we should find whatever
apparatus already exists and revive it, and maybe reviving it is our operation
that we do relative to the existing substrate."

### B2: status lines behind content

A mechanical test, stated exactly in the report: take the first `**Status:**`
line; if it names no lifecycle phase, the file cannot be judged; otherwise flag
it when a later phase's exit line was added after the status line last changed,
or when the status line is at least 14 days old and the file has since had at
least two commits and either 50 added lines or two later-dated headings. A flag
means "review this status", not "the mission is at phase X".

Over 408 mission files: **20 flagged, 163 not flagged, 225 cannot be judged**
(187 have a status naming no phase, often just OPEN or CLOSED; 38 have no
status line). Flagged, most behind first: M-arxana-incubator (117 commits since
its status line changed), M-象-2000 (111), M-zaif-harness (40 commits, 1,063
lines), M-landscape-positioning (34), M-cascade-live-causal (27),
M-pattern-donkey (19), M-giraffe (18), and thirteen more in the report. This
mission is not flagged.

### Ready / missing

| ready | missing |
|---|---|
| the highlighter, its read path and the item records, with provenance | a rule for which missions are items; today a November sheet is the rule by accident |
| a mission list already kept current by the watcher (mission registry, substrate-2) | anything connecting that list to what the highlighter reads |
| the lifecycle's definition of the status line and of phase-exit lines | agreement on the review test's thresholds, and who rules on each flagged mission |
| a reproducible census of 408 files with its evidence | 225 files whose own text records no phase; the check lists them and does not guess |

### Surprise

IDENTIFY called B1 "a falling back or breakage in terms of mission ingest".
MAP found there was no ingest: the list was a snapshot. The thing that does
ingest missions as they are written exists and works, in a different store.

**MAP exit:** both MAP questions have concrete answers and the inventory is
complete as far as the two surveys reached. Not yet declared: Joe has not read
it.

## Lifecycle stepping, first pass by hand (claude-67, 2026-12-28 23:47Z)

Joe, 23:44Z: "if we … have that mission peripheral set up, we can use it as a
stepper to step the existing bookkeeping back into it, and prove that as and
when we need to clean up [an] old mission, we can do so." This is that step
done by hand, phase by phase, against the lifecycle's own exit criteria
(`futon4/holes/mission-lifecycle.md`). Every verdict below except HEAD and
IDENTIFY is mine, and I did the work being judged; no second reader has
confirmed any of them.

**HEAD exit: Met.** The HEAD is Joe's own words, and he asked for the mission
to be worked from it (15:17Z).

**IDENTIFY exit: Met.** Joe agreed the gap and scope at 15:17Z. The scope is
two things: the highlighter's list, and status lines behind content.

**MAP exit: Met.** Both MAP questions have concrete answers and the ready /
missing table is complete, for the two things in scope. Holes B3 and B4 were
opened later, from work on B1; they are outside the agreed scope and have no
MAP answers.

**DERIVE exit: Not met.** There is no DERIVE section. B1 and B2 were each built
from a typed statement in the hole table plus a packet. The criterion asks
that someone could implement from the design alone without questions; for B1
the build had to decide two things the statement left out, and for B2 my
packet contradicted a constraint recorded on B1.

**ARGUE exit: Not met.** The cascade section holds what ARGUE asks for by way
of patterns (three fittings, two full fits). There is no plain-language
argument that the design is the right one.

**VERIFY exit: Not met.** Nothing is recorded as a check of the design before
building. The checks that happened were tests and live runs inside the build.

**INSTANTIATE exit: Not met.** Done-when 1 has a demonstration
(`M-benefit-probing`, created 18:20Z, marked on screen, seen by Joe 22:22Z).
Done-when 2 has one (`mission_status_check.py` on futon3c master, live counts
above). Done-when 3, that this file serves as the reference example, is not
demonstrated; this section is the first attempt at it.

**DOCUMENT exit: Not started.**

### What stepping it showed

| | found |
|---|---|
| phase the status line gave | MAP |
| first phase not met | DERIVE |
| furthest phase with a demonstration | INSTANTIATE (two of three completion criteria) |
| phases with no entry at all | DERIVE, ARGUE, VERIFY |
| holes opened beyond the agreed scope | B3, B4 |

- The work went from MAP straight to building. For a mission of this size
  that may be right, but the file did not say so; a stepper would have asked
  at each boundary and recorded "skipped, because" in place of silence.
- The mission cannot close while it keeps taking in new holes. B3 and B4 need
  one of two rulings each: admitted into scope by the operator, or set aside
  into a ticket or a later mission. Until then they are marked set aside
  below.
- The same procedure would work on an old mission, with one difference: there
  the phase sections exist under other headings, and reading them is the cost
  Joe expects to be poor value. Here it took one reading of a file I already
  knew.

## Breadcrumbs

One heading per hole: `### Breadcrumb <id> — <state> — <name>`, the state one of
untyped, typed, filled (the three typing states of the Lean `HoleTyping`).
Beneath it, labelled lines: `Resolver:` (operator, or agent and a name),
`Scope:` (in scope, or set aside), and `Statement:`, which is
present exactly when the hole is typed or filled. `Record:` holds the dated
history as it was written. This form replaced a table on 2026-12-28 23:58Z so
that a program can read the holes (apparatus hole A1,
`~/storage/codex-43/D-APP-1/REPORT.md` section 3); the words are unchanged.

### Breadcrumb B1 — filled — the highlighter's list of missions

State note: filled; seen on screen by Joe 2026-12-28 22:22Z ("it works now"); typed 16:41Z
Resolver: agent claude-67
Scope: in scope
Statement: every mission the watcher has ingested is in what the highlighter reads, and gets there when the watcher ingests it, with no file regenerated by hand. One command prints the gap (missions ingested but not highlighted, by name); after the build it prints none. The workplan catalogue of 2026-11-09 is kept only for what it adds to a row (pending level, story).

Record: HEAD, "a falling back or breakage in terms of mission ingest". **Statement:** every mission the watcher has ingested is in what the highlighter reads, and gets there when the watcher ingests it, with no file regenerated by hand. One command prints the gap (missions ingested but not highlighted, by name); after the build it prints none. The workplan catalogue of 2026-11-09 is kept only for what it adds to a row (pending level, story). **Attaches to:** the watcher's mission maintenance (`futon3c/src/futon3c/watcher/multi.clj:359`, which already refreshes the mission record and broadcasts an update to Emacs) on the writing side; `:workplan/items` (`arxana/workplan.clj:137`) and `futon4a-sessionista.el:378` on the reading side. No second mission ingester. Joe, 16:40Z: "we don't need … yet another duplicate mission ingest system, but what we do need is a further ingest of the things we already know so that they get pushed into the surface … we do know what missions have been ingested; there's a very calculable gap between those things". **One list** (Joe, 2026-12-28 16:43Z): "the failure mode there would be to have numerous lists of every live mission, many copies of that list, and we don't want that either … Emacs can query Clojure, so if that list exists inside of Clojure, it's one query away". So the fill adds no new list of missions: the highlighter asks the list the watcher already keeps, and the gap command is a check, not a store. **Gap measured** 2026-12-28 16:48Z by `scripts/mission_highlight_gap.py` (futon3c branch `mb-b1`, `1ad074d5f`; codex-64, reviewed and run by claude-67, one review fix: an empty mission read is refused): 376 missions ingested, 170 highlighted, 206 in the gap. **Way chosen:** the item list adds a row for each live mission record when asked (no stored copy); fill dispatched as MB-B1-2. Open after it: Emacs does not handle the watcher's update broadcast, so an open buffer repaints only on `sessionista-refresh`. **Filled** 2026-12-28 17:20Z: futon3c master `bea2c0548` (codex-64 `46451b779`, reviewed by claude-67; review fix `bea2c0548`: a failed or empty mission read is an error, because both Emacs pagers stop only at "complete" and a non-complete page would keep them requesting for ever). Reloaded from master in the serving JVM. Live after reload: 376 ingested, 376 highlighted, gap 0; the list serves 529 rows (323 catalogue + 206 read from the mission registry when asked), and both missions written today are among them. Nothing is stored or cached. **Still open:** an Emacs buffer already open gets the new list only at its next `sessionista-refresh`; nothing in futon4a handles the watcher's `mission_scopes_updated` broadcast. **Emacs side** 2026-12-28 17:26Z (claude-67, after discovery `~/storage/codex-64/D-B1-3/REPORT.md`): `futon4a-sessionista.el` subscribes to the watcher's `mission_scopes_updated` frame and refreshes for `M-` stems; two ERT tests, suite 11 of 11. Mission broadcasts ran at most 9 a day over the last eight days, so no debounce. Not live until Joe's Emacs loads the file; the hole is filled when a mission written after that highlights without a manual refresh. **Witness, first try** 2026-12-28 18:20Z: with Joe's word, the new code was loaded in his Emacs by emacsclient. Two further defects showed. (1) Every refresh had been failing: `:workplan/entity-rules` takes 12 s and the client allowed 10; fixed in futon4a `9fe0c8b` (60 s), after which the list went from 323 to 529 rows and both of today's missions were marked. (2) `M-benefit-probing.md` was created at 18:20:15Z as the witness; the watcher ingested it at 18:20:34Z and the served list had it, the broadcast did start a refresh in Emacs, but one store read failed during it ("public read failed") and the old marks were kept. Fixed in futon4a by retrying such a refresh twice, 20 s apart. **Witness** 2026-12-28 18:46:15Z: `M-benefit-probing` was marked in Joe's Emacs (530 items) with no manual refresh. The watcher processed the queued edit of this file at 18:45:50Z, broadcast, and the subscriber refreshed. Limits of the witness: the refresh was started by a different mission landing, not by the new mission's own landing (that one failed at 18:20Z before the retry existed); and the watcher took 22 minutes from queueing the edit (18:23:27Z) to processing it. **Not marked on screen** (Joe, 2026-12-28 22:13Z: "I am not totally convinced; 29247 in this buffer is not marked"). He was right, and my witness had only read the list in memory, not the screen. Two causes, both fixed and loaded in his Emacs at 22:15Z. (1) After a refresh the marks were cleared and never repainted, because the repaint call does nothing in buffers that run without font-lock; so the first refresh that succeeded today removed every mark from all 38 REPL buffers (futon4a `2f21a33`). (2) An unprompted agent turn was not treated as an agent turn, so nothing in it was ever marked (futon3c `aea6b845a`). Read back after both: line 29247 carries a mark on `M-benefit-probing`. Joe, 22:22Z: "it works now".

### Breadcrumb B2 — typed — missions whose status line is behind their content

State note: typed 2026-12-28 22:23Z (statement by claude-67; Joe 22:22Z said to move on with this task and has not read the statement line by line; command built 22:32Z; status lines not yet corrected)
Resolver: agent claude-67
Scope: in scope
Statement: one command lists the missions flagged by the test above with the evidence for each, and the missions it cannot judge; owners correct their own status lines from it.

Record: HEAD, "only listed at IDENTIFY, actually a lot of work has been done". **Statement:** one command lists the missions flagged by the test above with the evidence for each, and the missions it cannot judge; owners correct their own status lines from it. **Attaches to:** the lifecycle's status-line and exit-line conventions; `status_census.py` as the first form of the command. The command is a check and stores nothing; it prints a later phase only where the file itself records that phase's exit, and never a guessed one. Dispatched as MB-B2-1. **Command built** 2026-12-28 22:32Z: `futon3c/scripts/mission_status_check.py` on master `672690664` (codex-43; reviewed and run by claude-67; 13 and 5 tests). It takes its missions and file paths from the watcher's records through the one reader in `mission_highlight_gap.py`: no repo list, no file pattern. My first packet gave a file pattern that left out 119 mission files, `M-zaif-harness` among them; the seat's comparison with the watcher's list showed it. Live at 22:32Z, 377 records, all accounted for: **20 flagged, 162 not flagged, 193 cannot judge, 2 with no file** (`M-ukrns-wp` has no path; `M-wm-eat-your-own-tail` points at a missing file). `M-zaif-harness` is flagged: status IDENTIFY, 170 days old, 40 commits and 1,063 lines since. Four of the 20 have a later phase's exit recorded in their own file (`M-象-2000` DOCUMENT, `M-inbox-zero-claim-lifecycle` DOCUMENT, `M-pattern-donkey` ARGUE, `M-G-over-cascades` ARGUE), in every case written before the status line was last edited; the other 16 need reading. Of the 193, by a keyword sort of my own on the status text: 137 say finished, closed or set aside, 48 say open or in progress and name no phase, 8 have no status line. So 78 missions need something done: 20 + 48 + 8 + 2. **Stopped here** (Joe 2026-12-28 23:50Z, forward only, no clean-up): the command exists and satisfies done-when 2; no status line of an old mission is to be corrected under this mission.

### Breadcrumb B3 — untyped — excursions and tickets in the highlighter's list

State note: untyped; outside the agreed scope, set aside pending a ruling (23:47Z)
Resolver: operator
Scope: set aside pending a ruling

Record: Joe 2026-12-28 18:14Z proposed `E-bookkeeping-test.md` as the witness for B1; checking that showed it could not highlight | The served list (read 18:15Z) has 134 excursion rows and 19 ticket rows, all from the 2026-11-09 catalogue; the 206 rows added today are missions only. The mission registry admits only `holes/missions/M-*.md`, so no live record of excursions is read. The watcher's scope lane does process `E-` and `C-` documents. How many excursions are missing has not been measured.

### Breadcrumb B4 — untyped — how long the watcher takes to act on a mission file

State note: untyped; outside the agreed scope, set aside pending a ruling (23:47Z)
Resolver: operator
Scope: set aside pending a ruling

Record: found while waiting for the B1 witness | On 2026-12-28 the time from the watcher queueing a mission file to processing it was 13 s, 19 s, 14 min and 22 min in the four cases looked at (journal of `futon3c-zone.service`, `mission-scope-lane enqueue` and `run` lines). Until it runs, the mission record, the scopes and the broadcast are all behind. Cause not looked for.

## Cascade

First fitting, 2026-12-28 15:56Z, of HEAD and IDENTIFY as they stood at futon0
`00efd6a2`. Candidates came from two searches, neither of them the judge: the
library search on this file's text (`~/storage/codex-29/X-CAND-1/`) and the
search over past pattern rulings (`~/storage/codex-57/X-RUL-1/`). Judge:
claude-67, by hand, because the platform reader is down. Every quote was
checked against this file with line breaks treated as spaces.

### Fitted (all four parts quoted)

**`process-coherence/status-refresh-before-work`** (futon3 `e05f871`, file
sha256 `8976e27af52c114c…`; found by the library search only)

| part | the pattern says | this mission says |
|---|---|---|
| IF | you are taking on a mission in progress | "The War Machine is to take up missions at whatever stage they are in." |
| HOWEVER | its status is out of date relative to the body | "even if the harness mission is only listed at IDENTIFY, actually a lot of work has been done at it" (HEAD, Joe) |
| THEN | re-derive the phase from the body and update the status line | "a check that lists missions whose status line is behind what the file itself records; bring both records up to date once" |
| BECAUSE | a stale banner misdirects everyone downstream; agents start at the wrong step | "A mission whose status line says IDENTIFY and whose body holds months of work would be started over." |

Region covered: the second half of the gap (status lines), "Why it matters",
the second item of Scope and the second "Done when". Breadcrumb inside it: B2.
It says nothing about B1.

### Partial

- `futon-theory/mission-lifecycle` (both searches): IF ("Two records say where
  the missions are, and both are behind.") and BECAUSE ("Two records of where
  missions stand have drifted from the missions themselves"); nothing here
  plays its HOWEVER (blocked, split or merged missions) or its THEN (the state
  machine).
- `war-machine/want-is-a-preference-over-observations` (both searches): THEN
  only, its fourth step, name the instrument ("A command lists every mission
  whose status line is behind its content, and says what it compared.").

### Considered, not fitted

`aif/no-self-certification`, `operator/pin-the-defect-with-its-evidence`,
`task-selection/write-it-down-instead`: on topic for how to work, no passage in
HEAD or IDENTIFY plays their parts. The other candidates in the two search
outputs were not judged in this pass.

### Second fitting, at MAP (2026-12-28 16:46Z)

Asked for by Joe at 16:45Z: "what I'm telling you right now probably is a
design pattern … don't create duplicate copies of things unnecessarily; the
other … is … one reference standard is the one to use, and keep it live … I
bet there are patterns in there talking about these things, because they come
up all the time." Candidates: three local library searches on those two
sentences and a word search of the library; six pattern files read. Judge:
claude-67 by hand. Quotes checked by program against this file with white
space normalised.

**`apparatus/one-authority-per-question`** (futon3 `5dda620`, file sha256
`b367ff7d0f8d122e…`; status promoted 2026-09-08). It holds both of Joe's points
in one pattern.

| part | the pattern says | this mission says |
|---|---|---|
| IF | two or more places can answer the same question | "Separately, a watcher does keep a list of missions current" (MAP, beside the stored catalogue) |
| HOWEVER | the second copy agrees most of the time, so it is read as authoritative by whoever finds it first | "nothing after 2026-11-07 is in it because membership was frozen by a dated sheet" (MAP) |
| THEN | one owner per fact; a second copy is kept only as a pin, read only by a comparator | "the highlighter asks the list the watcher already keeps, and the gap command is a check, not a store" (B1) |
| BECAUSE | a second source of truth is not a view; it will be believed | "the failure mode there would be to have numerous lists of every live mission, many copies of that list" (B1, Joe) |

Region covered: MAP "B1: what fills the highlighter's list" and the B1 row.
Grain: one section. Breadcrumb inside it: B1. The pattern's "pin read only by a
comparator" is what the gap command is.

Read and not fitted: `invariant-coherence/single-locus` (one record per
identity and attribute: close, but about which copy is the home of a work
item, not about readers); `futon-theory/single-source-of-truth` (one UUID per
entity); `stack-coherence/staleness-scan` (flags stale prose by date; it would
find the catalogue, not say what to read instead);
`storage/postcommit-materialization-gate` (writes acknowledged before they are
readable); `agency/single-routing-authority` (not read past its title).

What this fitting showed, for the apparatus: the passages that play the parts
were written at MAP and at typing, not at IDENTIFY, so this fit could not have
been made at IDENTIFY; and three of the four quotes are from text written
today after the first fitting. Also `war-machine/want-is-a-preference-over-observations`,
listed as a partial above, was retired in the library on 2026-12-27 (futon3
`5dda620`); it stays in the record as considered and is not to be built on.

### Third fitting, to find the design for B2 (2026-12-28 23:34Z)

Joe, 23:33Z: "This seems like an opportunity to try to do the double square
reading with a design pattern, because I'm actually not quite sure what the
right design here is supposed to be … see whether we can come up with a version
of that design using our design pattern catalog." Candidates: six local
library searches on the B2 situation and a word search for "status line";
six pattern files read in full. Judge: claude-67 by hand. Quotes checked by
program. Library at futon3 `5dda620`.

What was different this time: the patterns were read for what the mission does
*not* yet say. Where a pattern's THEN has no passage in the mission, the
pattern is proposing the design step.

| pattern | IF | HOWEVER | THEN | BECAUSE |
|---|---|---|---|---|
| `apparatus/one-authority-per-question` (`b367ff7d0f8d122e…`), on B2 | "Four of the 20 have a later phase's exit recorded in their own file" (the status line and the exit lines both say what phase) | "A mission whose status line says IDENTIFY and whose body holds months of work would be started over." | "it prints a later phase only where the file itself records that phase's exit, and never a guessed one" (the check as comparator) | "Two records of where missions stand have drifted from the missions themselves" |
| `process-coherence/status-refresh-before-work` (`8976e27af52c114c…`), fitted before | as before | as before | mission: "owners correct their own status lines from it". Pattern: the one who takes the mission up re-derives the phase from the body and updates the line, citing what was checked. **These differ.** | as before |
| `cascade-live/no-work-done-on-its-authors-word` (`69428c8f36f27bbc…`) | "The War Machine is to take up missions at whatever stage they are in." | "the other 16 need reading" (a second look costs) | none in the mission | none in the mission |
| `aif/valuation-reads-the-paperwork` (`54af04d55c3e51c9…`) | none | none | none | none; read as a caution, below |

Read and not fitted: `agent/state-is-hypothesis` (general; nothing here plays
its parts), `workshop/progress-is-a-witnessed-state-change` (its claim, that a
state change carries a witness that could refuse it, is what an exit line is;
no four quotes), `ways-of-working/backlog-understood` (wants every open item
placed; pulls the other way from status-refresh, see below).

**The design the fitted patterns give (proposed by claude-67 from them; not
decided).**

1. *The exit lines are the authority for a mission's phase; the status line is
   a copy.* From one-authority ("any second copy is either a pin … or a
   defect") and from status-refresh's own words ("The banner is a cache; the
   body and the neighbors are the truth").
2. *The check is the comparator, and its verdict travels with the mission
   record.* A reader of the record (the War Machine, the highlighter) is told
   "status behind" or "phase not recorded" in place of a stale phase. From
   one-authority's THEN: disagreement is "an alarm that stops the dependent
   publish". Today the verdict is printed and goes nowhere.
3. *A status line is corrected when the mission is taken up, by whoever takes
   it up, citing what was checked.* From status-refresh's THEN. This replaces
   the B2 statement's "owners correct their own status lines", and it means
   **no sweep of the 78**.
4. *The correction is accepted by a second party and recorded with its
   evidence.* From no-work-done-on-its-authors-word, whose THEN the mission
   had no passage for.
5. *Caution against a bulk edit.* valuation-reads-the-paperwork records that
   one status-line change moved a mission's computed value from 4.141 to
   0.792. Editing 78 status lines at once would re-value the field with no
   record of why. Its THEN (keep, beside each score, which text it was
   computed from) is outside this mission.

**Where the patterns disagree.** backlog-understood wants every open item
placed now; status-refresh corrects only at take-up. The design above takes
the second and answers the first with point 2: an item whose record says
"phase not recorded" is not hidden in a pile, it is labelled.

**What this changes.** My proposal of 22:33Z (a seat reads 64 missions and
proposes a status for each) is withdrawn; no fitted pattern supports a sweep
and two speak against it. The four missions whose files record a later exit
could be corrected mechanically under point 1.

### Joe on the design: readable in the store, and missions must be moved forward (2026-12-28 23:37Z)

Joe: "item three definitely sounds better now that you've put it this way, but
… all these status lines are just living in a file, so no one really knows
which items are open and which items are closed … I'm a little bit surprised
that there's nothing coming up here about having them readable inside of
substrate 2, but again, maybe that's already an automatic feature of the
ingest … not just open and closed; this is the problem with missions like the
[zaif] harness one … they keep getting updated without getting moved forward
in their mission life cycle, and that's quite tedious, both when we come back
to them and they seem to be done but they're not clearly done … maybe … we
need to have a mission peripheral or a mission tool that will cause them to
actually be moved forward item by item into their appropriate life cycle
phase. So your design is okay, but it's maybe not complete."

Checked 23:38Z, before answering:

- **Open and closed are already in the store.** Each mission record the
  watcher writes carries `mission/status-class` and the status line's text.
  Classes today over the 377: open 176, complete 142, inactive 25,
  operator-gated 15, active 6, unknown 5, identify 5, draft 2, none 1.
- **The lifecycle phase is not in the store.** There is no phase property;
  "identify" appears as a status class for 5 missions, and that is all.
  `M-zaif-harness` is recorded as open, with its stale status text and 5 open
  holes.
- **A mission peripheral exists and does something else.**
  `futon3c/src/futon3c/peripheral/mission.clj` with its backend (about 1,150
  lines, last changed 2026-06-10; its mission `M-mission-peripheral.md` is
  CLOSED, archived). Its nine phases are a cycle of work on one obligation
  (observe, propose, execute, validate, classify, integrate, commit,
  gate-review, completed), not the lifecycle's phases. It does have what Joe
  describes in kind: phases in a fixed order, outputs required before a phase
  can advance, and the tools allowed in each.
- **The lifecycle already says how an advance is written**: an exit line,
  `**<PHASE> exit: Met.**`, at the start of a line
  (`futon4/holes/mission-lifecycle.md:373-383`). The status check reads those.
- **Pattern.** `futon-theory/mission-lifecycle` (`78eee0c50b9af03f…`):
  "Treat each mission as a state machine with explicit transition requirements
  so scope, blockage, review, and closure leave an auditable trail instead of
  drifting invisibly." Its states (greenfield to done) are not the lifecycle's
  phases, but its THEN is the missing piece Joe names. HOWEVER and BECAUSE not
  fitted yet.

**Design, added points (from Joe; wording by claude-67).**

6. *The phase is a property of the mission record in the store*, derived by
   the watcher from the exit lines (point 1), beside the open/closed class
   that is already there. Then "which missions are at VERIFY" is one query.
7. *Advancing is a step of its own.* Work on a mission ends with either the
   current phase's exit written, or a stated reason it is not met. A mission
   that is edited again and again with no exit written is the case to make
   visible: the status check already measures it (commits and lines since the
   status last changed) and can report it as "worked on without advancing".
   The tool that carries a mission across a phase boundary, checking that
   phase's exit conditions, does not exist for the lifecycle; the June
   peripheral is the nearest thing to revive. This is the apparatus mission's
   subject and is recorded there as hole A9.

### Joe on legacy missions and going forward (2026-12-28 23:41Z)

Joe: "possibly we should just go back to these old ones and close out the ones
that need closing … but then develop a method going forward that will keep
them up to date, and … we'll have some legacy ones which we know don't match
the mission lifecycle fully, but in the future we'll get some guarantees that
they do … I'm not that impressed with retroactive cleanup if we don't actually
solve the problem going forward."

So, for this mission (wording by claude-67):

- **Legacy missions are not re-annotated.** The by-hand walk of
  `M-zaif-harness` that I proposed at 23:39Z is withdrawn. Legacy missions that
  are finished get closed; the rest are labelled legacy and are corrected only
  when taken up (design point 3).
- **The work is the method going forward**, with guarantees for missions
  opened from now. That is the apparatus mission's hole A9.
- **The problem is already present in this file.** Checked 23:42Z: this
  mission's status says "MAP, exit not declared", while hole B1 has been
  typed, built, merged and seen working, and B2 has a command on master. None
  of DERIVE, ARGUE, VERIFY or INSTANTIATE has an entry. Its two exit lines are
  not in the lifecycle's form (`**<PHASE> exit: Met.**`). The status check
  does not flag it, because it is one day old. It was written today, by me,
  with the lifecycle open in front of me.

### Not covered

After the second fitting, B1 and B2 each sit inside one fully fitted pattern.
