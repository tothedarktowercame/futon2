# M-mission-apparatus

**Status:** OPEN · DERIVE drafted (benefit reading accepted 2026-12-28; MAP 2026-12-28; IDENTIFY 2026-12-28)

Per `futon4/holes/mission-lifecycle.md`. Companion: `M-mission-bookkeeping.md`
(same directory), the small mission on which this apparatus is tried as it is
built. Like that mission, this one keeps both of its own records by hand below.

## HEAD (Joe, 2026-12-28 15:17Z, emacs-repl, dictated; his words)

"let's make mission bookkeeping something we work through; however, I think
before we lose track of your six interesting points about the apparatus, let's
also make a mission called M-mission-apparatus that looks at how we're going to
go construct exactly those six features, because then when we look at the
mission bookkeeping, it's a nice simple task, and we will look at
M-mission-apparatus, it's a more comprehensive task, and then we can basically
just work through them together and use the mission bookkeeping scenario as a
place to test out the apparatus; otherwise we'll just end up solving the
mission bookkeeping problem without having book-kept our own apparatus
creation. So please set up that other parallel mission and then we can look at
those two independent of whatever is going on with this Lean, because as you
said the Lean is basically getting wrapped up and it just needs some examples
to show how the actual Clojure works."

Earlier the same day, on why: "it's just mostly important that we're building
relative to some specification", and "it'd be really much better to actually
just try to do it on some examples … so that we're not stuck in some kind of
endless abstraction."

Tensions carried forward:
1. The six features were written by claude-67 as intentions, not derived from
   a worked case; any of them may be wrong.
2. The apparatus is tried on a mission chosen for being simple. It has not
   earned anything until it also runs on missions nobody chose for it.
3. Two missions worked together can blur: a step must be recorded in the
   mission whose hole it fills.

## Benefit reading (claude-67, 2026-12-28 16:27Z; accepted by Joe 2026-12-28 16:33Z: "yes, I accept the readings")

Joe, 2026-12-28 16:26Z: "somehow we've gotten started with these missions
without identifying any benefits to them … having identified a gap isn't quite
the same as saying filling this gap would have a benefit; there's loads of gaps
which we don't want to fill. So I had been pretty strict that all existing
missions had to be read relative to a kind of benefit landscape, and then I
forgot to ask for that with these new missions. So as part of our mission
apparatus, I think that we need to have a kind of holding zone, so we can't
actually begin any mission until we know what the benefits of completing it
would be, or at least the benefits of attempting it would be. That's a missing
part of that apparatus: a connection to the benefit reading and landscape."

Read against the landscape of 2026-11-08
(`~/notes/cascade-live-outline/benefit-reading-2026-11-08.md`,
`disbenefits-avoided-2026-11-08.md`, `futon-2026-paper-reading-2026-11-08.md`,
under `READER-RULES.md`: what the document says, what the record shows and
what is inferred are kept apart; a plan is not a realised benefit).

| line | benefit of completing | whose | what would show it | realised so far |
|---|---|---|---|---|
| P7, resumability ("an unfinished task must retain its current evidence, next step and owner outside the conversation that happened to discover it") | a mission's two records say where it stands, so work can be picked up at any phase by someone who was not there | agents taking up a mission; Joe, who now carries this in his head | a mission taken up by a seat with no prior context reaches its next step without asking Joe what was done | no. Two hand-kept examples exist. |
| H7, the model cannot be read or checked | each fitted pattern carries its quotes and its judge, so the explanation of a mission can be checked against the mission text | readers of a mission, including reviewers of the paper | a reader finds a quote that does not support its part, and the record can be corrected at that line | no |
| H4, the War Machine chooses wrongly or cannot choose (infra-only) | the machine has fitted patterns and typed holes to work from, which the Lean assumes and nothing supplies | the War Machine | a click on a live mission starts from that mission's records | no |
| paper (inferred) | one worked example of a mission carried through with both records, for the January paper on how the machine works | Joe; readers | the example is cited in the paper | no |

Stated plainly: two of the four lines serve other machinery or are inferred.
The benefit to a person is the first: missions that can be picked up without
Joe. Benefit of attempting, even if it is not completed: the hand-kept examples
and the lists of what each step needed, which exist today.

## IDENTIFY (draft, claude-67, 2026-12-28)

### The gap

The War Machine's specification says what the machine does once a mission has
fitted patterns and typed holes (Lean, mathlib4 `darktower`; closed at plan
step E2, futon2 `holes/labs/wm-contract/wm-defproject.clj` `:now`). Nothing
yet produces those for a mission. The intended apparatus is six sentences at
the end of `futon2/holes/excursions/E-wm-lifecycle-breadcrumbs.md` ("Where the
specification stands", 2026-12-28). This mission builds them, in Clojure.

### The six features

| # | feature | exists today |
|---|---|---|
| F1 | A mission carries two records that grow together: breadcrumbs (holes, each untyped, typed or filled) and a cascade (fitted patterns). Neither is derived from the other. | Holes: prose-to-hole/2 reading records (248) and the Lean hole type. Cascade stored with a mission: no. Kept by hand in the two mission files here. |
| F2 | A fitted pattern is a library pattern plus the mission passages that play its IF, HOWEVER, BECAUSE and THEN, quoted word for word, with a verdict from a reader that did not propose it. It covers a region of the mission, not one hole. | On operator turns: yes (`futon3c/src/futon3c/xiang/ma_occurrence.clj`). On mission text: no. |
| F3 | Fitting is search over the library followed by that reader. | Search: yes, local (`futon3a/scripts/notions_search.py`). Reader: the platform seats 馬-sonnet and 驴-haiku have failed since 2026-12-25 ("Claude Platform request failed"). |
| F4 | The plan level adds fitted patterns to the cascade; typing a hole is a plan-level judgment recorded in the breadcrumbs; filling a hole is an action. | Lean states the plan and action levels. No Clojure calls them on a mission's records. |
| F5 | A mission can be taken up at any phase: the start is whatever its two records already hold, which may be one paragraph. | No. Phase is read from status lines, which M-mission-bookkeeping shows are unreliable. |
| F6 | The task level (which mission, which hole) sits above the plan level. | Not part of this mission (Joe, 2026-12-28): it belongs to the outer loop. |

Sources for the right-hand column: `~/storage/codex-64/D-FIT/REPORT.md`,
`D-L1/REPORT.md`, `D-LEAN-FINAL/REPORT.md`, `D-PHASE/REPORT.md`,
`X-FIT-1/SUMMARY.md`, `X-FIT-2/RESULT.md`.

### Scope

In: F1 to F5, each built to the point where it runs on
`M-mission-bookkeeping` and on this mission's own file.

Out: F6 (which mission, which hole). Joe, 2026-12-28: "I don't really see which mission, which hole as part of the mission apparatus; that's something that we deal with through the outer loop when we select a mission; we're not typically jumping between missions." Also out: learning from past missions
which patterns move a mission from phase to phase; changes to the Lean; the
display of either record.

Not decided, to be settled by the worked example and recorded here when it is:
what ties a fitted pattern to particular breadcrumb steps; how a part-worked
mission's earlier phases are read as patterns already fitted.

### Done when

1. For `M-mission-bookkeeping`, both records exist as data a program wrote,
   not only as the hand-kept tables, and they agree with the hand-kept ones or
   the differences are explained.
2. Each fitted pattern in them carries four checked quotes and a verdict from
   a reader other than its proposer.
3. The same programs run, unchanged, on at least three live missions that were
   not written or chosen for this purpose, one of them part worked; the count
   of live missions they admit is stated.
4. Each of F1 to F5 names the Lean declaration it conforms to, or says that it
   has none.

### Owner and dependencies

Owner: claude-67 until Joe says otherwise; the Clojure build is coordinated by
claude-71 and written by Codex seats. Depends on: the reader's platform access,
or a substitute Joe accepts (F3); `M-mission-bookkeeping` reaching MAP.

**IDENTIFY exit: agreed by Joe, 2026-12-28 (he asked for the mission at 15:17Z and settled its scope, F1 to F5, in his next turn).**

## MAP (2026-12-28)

Joe, 2026-12-28 15:31Z, accepting IDENTIFY ("it's a good sketch anyway … let's
accept the IDENTIFY for that and then move on to MAP"), on what MAP should look
at: "mapping what other tools exist for keeping track of missions and making
sure that we understand which phase they're in; they do exist, they're not
necessarily the most rigorously kept, but for example in substrate 2 we've got
a notion of scopes per mission, and those can be used to tell us, okay, this
is at IDENTIFY, and this has a bunch of scopes which don't match any specific
mission phase"; and "one thing we had done before was called anatomy of a
flight, which did look at building up a kind of typed construction as we go,
but that was before we created the double square methodology."

On the order of work: "move forward in the apparatus mission in order to do MAP
according to the way we normally do MAP, and then come back and see whether we
could write any kind of design pattern cascade for the bookkeeping mission or
retroactively add one for the apparatus mission." The open question he raised
and set aside until then: whether a cascade can be started at IDENTIFY at all,
and how that would be bootstrapped. The breadcrumbs table below is "a trial to
see where we might put them".

### What MAP found (codex-57, `~/storage/codex-57/MA-MAP-1/REPORT.md`, live reads 2026-12-28 ~15:35Z; read in full by claude-67, two claims spot-checked)

**Scopes in substrate-2.** A scope is a typed, quote-anchored region or
relation extracted from a mission document and stored as a `mission-scope/…`
hyperedge in futon1b (port 7073). A detector
(`futon6/scripts/mission_scope_detect.py`) writes JSON trees; an ingester and a
watcher (`futon3c/src/futon3c/scripts/mission_scope_ingest.clj`,
`watcher/multi.clj`) load them automatically; `mission-mode.el` shows them.
Live: 31,524 scopes over 1,519 work ids, 390 of them missions. Both this
mission and M-mission-bookkeeping were picked up within minutes of being
written. Kinds include lifecycle-phase sections (937 over 263 work ids),
scope-in and scope-out bullets, map items, verify gates, and 3,057 pattern
links over 366 work ids. A phase scope says a section with that heading
exists; it does not say which phase the mission is in.

**Anatomy of a flight.** The surviving record is a pair of files for
M-first-flights (`futon3c/holes/flights/first-flights-cascade.edn` and
`first-flights-wiring.edn`, June and July 2026), described in
`futon2/holes/E-flight-aif.md:62-78`: "The cascade is the mission's argument:
which patterns apply, and how each narrows the space its context sets. The
wiring is the construction: what was built, in what order, and what witnessed
it." Each node carries a satiety and either a witness or what is owed. A
converter from a cascade to a wiring-shaped file remains
(`futon3c/scripts/wiring_from_cascade.py`) and a reader (`flight-mode.el`);
the program that would build the pair step by step for other missions was
never started (`E-flight-aif.md:177-194`).

**Other records of where a mission stands**, each written independently: the
futon4a workplan (170 missions, behind since 2026-11-07); the mission-control
backend's status classes; the Arxana mission browser (latest selection receipt
2026-12-20); Cascade Live (216 mission nodes, no hole producer); the turn
store's `mission_id` (18,867 turns, 116 missions, no phase); the occurrence-
square registry (55 sealed files, newest 2026-12-20); prose-to-hole/2 readings
(248). No Hazel room for missions was found. No Clojure writes breadcrumbs.

**Surprises.**
1. The IDENTIFY table's "cascade stored with a mission: no" understates what
   exists: substrate-2 holds 3,057 mission-to-pattern links. They are mentions
   and use records, not patterns fitted with four quotes.
2. The scope store and the workplan are separate populations: the first has
   the new missions, the second does not.
3. M-zaif-harness is a concrete disagreement between two records of the same
   mission: status line IDENTIFY, scopes for much later sections.
4. Cascade Live is not the cascade meant here.
5. (claude-67) The flight-era pair is the same split Joe drew on 2026-12-28
   between explanation and specification, made six months earlier and before
   the double square.

**Ready / missing.**

| ready | missing |
|---|---|
| cited-hole records for 248 readings, with a strict reader | a durable per-mission breadcrumb record with untyped/typed/filled history |
| local search over 1,774 patterns | a search adapter for a mission section, with a kept receipt |
| four-corner quote checking and verdicts on operator turns | the same check over mission path, digest and spans, with an accepted independent reader |
| scopes for 390 missions, detected and ingested automatically, with phase sections and pattern links | a cascade record of fitted patterns (not mentions), with a version |
| sealed occurrence-square registry | one identity joining a cascade version to a breadcrumb version |
| the flight-era cascade and wiring pair, and a partial converter | a program that builds such a pair step by step |
| several independent views of where a mission stands | one reader that reconciles them for a part-worked mission and reports disagreement |
| Lean hole states, double squares, plan and action records | Clojure that types a hole at plan level and fills it at action level |
| | who judges a fit while the platform reader is down |

**On the flight-era pair (Joe, 2026-12-28):** "I don't think we should use
anything from that old example directly. It might be interesting to refer to
it just as an example … it's a nice precursor of what we're trying to design
and build in the apparatus mission." So it is cited as a precursor; its file
form is not adopted. The two records here stay as the trial tables.

**MAP exit:** every MAP question in the packet has a concrete answer and the
inventory above is complete as far as this survey reached. Not yet declared:
Joe has not read it.

### What the first hand-fitting needed (claude-67, 2026-12-28; evidence for A1, A2, A3)

Done on M-mission-bookkeeping, recorded in its Cascade section.
- **Fields a fitted pattern needed:** pattern id; the pattern file's revision
  and digest; the mission file's revision; for each of the four parts, the
  quote and where it sits; which search proposed it; who judged; the region of
  the mission it covers; which breadcrumb rows fall inside that region.
- **Quote checking:** mission files are hard-wrapped, so a word-for-word check
  fails on any quote that crosses a line end. The check has to treat line
  breaks as spaces. Operator turns do not have this problem.
- **Grain:** the one full fit covered a region holding one of the two
  breadcrumbs and nothing of the other, so "which breadcrumbs lie inside a
  pattern's region" is a relation worth recording, and "no pattern covers this
  breadcrumb" is a finding in its own right.
- **Verdicts worth keeping:** partial fits and the candidates looked at and
  set aside, with the reason; and the candidates not judged at all, so a later
  pass knows where to start.
- **Sources:** the pattern that fitted fully came from the library search and
  not from the past-rulings search; the two partial fits came from both.
- **Judge:** by hand it took a few minutes for six candidates. The judge had
  written the mission's IDENTIFY, which is a weakness: the quotes are partly
  the judge's own words.

### What typing the first two breadcrumbs needed (claude-67, 2026-12-28; evidence for A4)

Done on M-mission-bookkeeping after its MAP.
- A typed breadcrumb needed three things beyond the hole: the statement of
  what is to be built, the existing thing it attaches to, and a judge. I could
  write the first two; I am not the judge, so both rows read "typing proposed".
  "Proposed" is a state the table had no word for.
- MAP changed what one hole was. B1 was written as a broken ingest; it turned
  out there had never been one. The breadcrumb's wording had to change while
  its citation to HEAD stayed. A breadcrumb needs its history kept.
- The fitted pattern for B2 (status refresh before work) was found at IDENTIFY
  and still fits after MAP. B1 had no pattern at IDENTIFY; after MAP the
  matter is "use the list that is already kept current", and no candidate has
  been looked for under that description yet.

### What filling the first breadcrumb needed (claude-67, 2026-12-28 17:20Z; evidence for A4)

Bookkeeping B1 went from typed to filled in about forty minutes and four
steps: a command that measures the gap; a choice between two ways, settled by
a constraint Joe added ("one list") and by a fitted pattern
(`apparatus/one-authority-per-question`); the build; a review that changed the
statement's failure case. What the records had to carry at each step: the
statement and what it attaches to (file and line), the measured number before
(206) and after (0) from the same command, the constraint with its source, and
what remains open. Two things the typed statement did not say and the build
found: what the list answers when the mission read fails, and that the client
loops on any answer but "complete". Both came from reading the existing client,
which is the "what it attaches to" column doing its work.

### A witness has to be at the surface the person looks at (claude-67, 2026-12-28 22:16Z; evidence for A4)

Bookkeeping B1 was called filled three times, each on a weaker observation
than the one that followed: the gap command read 0 (the served list); the name
was in the list held in Emacs (memory, not the screen); Joe then looked at the
line and it was not marked. Each step found defects the one before could not
see: five in all after the gap read 0. A filled breadcrumb should say which
observation it rests on and who made it, and the last one is the operator's.

### A packet can carry a second list without meaning to (claude-67, 2026-12-28 22:33Z)

For bookkeeping B2 I told the seat which files to read by a file pattern. The
pattern was a list of missions of my own making; it left out 119 files and the
mission the task began with. The constraint "one list" was in the B1 row and I
did not carry it into the next hole's packet. A constraint given on one hole
that is really about the mission belongs to the mission, and every packet
written from the mission should carry it.

### Reading the patterns for what the mission does not yet say (claude-67, 2026-12-28 23:34Z; evidence for A2, A4)

Joe asked for the design of bookkeeping B2 to be found from the catalogue. The
earlier fittings asked "which mission passages play this pattern's parts".
This one also asked "which parts have no passage", and treated a missing THEN
as the pattern proposing a design step, and a THEN that differs from the
mission's as a disagreement to be shown. That gave a five-point design and
withdrew a plan I had proposed an hour earlier. Joe's earlier remark was that
a missing HOWEVER is the build plan not yet written; a missing THEN is the
design decision not yet taken. A fitted-pattern record therefore needs, per
part, three values and not two: quoted, absent, or **differs** (with both
texts).

### Advancing: what today's own missions show (claude-67, 2026-12-28 23:43Z; evidence for A9)

Joe, 23:41Z, wants the method going forward and is "not that impressed with
retroactive cleanup if we don't actually solve the problem going forward".

The bookkeeping mission, opened today, has already done what he describes in
`M-zaif-harness`: it was worked on without being moved forward. Its status is
at MAP while one hole is built and observed. What happened is that each hole
went through its own small course (found, typed, built, observed) while the
mission's phases stood still. Joe's earlier picture allows this: houses are
built before the region is finished. So the mission's phase and a hole's state
are two different things, and the mission's phase was not being derived from
anything.

Proposed, not decided:

1. **A hole's state is recorded where it is, as now** (untyped, typed, filled,
   observed), and holes may run ahead of the mission.
2. **A mission-phase exit is a statement about the holes cited so far**, which
   can be checked against the table: for example VERIFY exit, every hole cited
   so far is typed; INSTANTIATE exit, every one is filled and observed, or
   set aside with a reason. The other exits keep the lifecycle's own criteria.
3. **The advance step** runs when work on a mission stops for the day: for the
   current phase, either write `**<PHASE> exit: Met.**` with what was checked,
   or `Not met.` with what is missing. It is refused if the table contradicts
   it. This is what "moved forward item by item" would mean.
4. **Missions opened from 2026-12-28 are kept to this; earlier ones are
   legacy**, labelled so in the store, so a reader knows which guarantee it has.
5. **First cases: the three missions opened today**, not an old one.

### What stepping one mission by hand needed (claude-67, 2026-12-28 23:48Z; evidence for A9)

Joe, 23:44Z: the going-forward method is "running this machine in a forward
direction" and the cleanup is "progressively typing the missions themselves";
the mission peripheral could be "a stepper", used first to step the
bookkeeping mission into the form, "to prove that we have this ability as we
need it".

Done by hand on `M-mission-bookkeeping.md` ("Lifecycle stepping"). What a
stepper has to do at each phase boundary, from that one pass:

- Show the phase's exit criterion from the lifecycle, and take one of four
  answers: met, not met, not started, or skipped with a reason. The fourth is
  not in the lifecycle today; the bookkeeping mission needed it three times.
- Record who judged, and whether that party did the work.
- For INSTANTIATE, go through the mission's own completion criteria one by one
  and ask for the demonstration of each.
- Ask of every hole opened since IDENTIFY whether it is in the agreed scope.
  One that is not is set aside or admitted by the operator; otherwise the
  mission cannot close.
- Set the status line from the first phase not met, and say separately how far
  demonstrations reach. For the bookkeeping mission these were DERIVE and
  INSTANTIATE: the gap between the two is the useful reading.
- Write exit lines the status check can read. It could not: it counted "Not
  met" lines as exits, and was fixed (futon3c `89c49ac6e`).

Run backwards on an old mission, the same questions apply; the added cost is
finding the old sections that answer them.

### Forward only (Joe, 2026-12-28 23:50Z)

Joe: "let's get this moving in a forward direction first without any effort
whatsoever to do any cleanup in any sense of the word, and then we will see if
we can retroactively do the cleanup later, because all of this was meant to be
a sort of sojourn into apparatus that we need for the war machine, and we do
not need to go into a deep dive of cleanup of historical missions in order for
that to work, but we do need all of the various apparatus that we've talked
about, at least a good amount of it."

So: hole A5 (how a part-worked mission's existing phases become its starting
records) is set aside. The bookkeeping mission does no more work on old
missions' status lines. The work is the apparatus for missions from now on:
where the records live (A1), reading and judging fits (A2, A3), the plan-level
move (A4), a region no pattern fits (A6), the holding zone (A7), advancing
(A9). Two read-only discoveries were dispatched at 23:51Z: D-APP-1 (records
reach the store through the watcher) and D-APP-2 (a stepper over the
lifecycle's phases).

### Two discoveries returned (2026-12-28 23:56Z; for A1 and A9; reports read, not yet turned into a DERIVE)

**D-APP-1, records through the watcher** (codex-43,
`~/storage/codex-43/D-APP-1/REPORT.md`).
- The mission registry today reads status class and "open holes" by pattern;
  replayed on the bookkeeping file it finds three prose matches and none of
  the rows B1 to B4. The store's count of that mission's open holes is 2.
- The scope detector finds 56 scopes in that file, 23 of them pattern
  citations, and nothing for a hole row or an exit line. A table row is not a
  region to it.
- A parser for exit verdicts already exists in Clojure
  (`lifecycle-exits/section-verdicts`); the Python status check has a second
  one. One should serve both.
- Proposed way to write the records so the existing detector carries them: a
  heading per hole (`### Breadcrumb B1 — filled — <name>`) with its fields on
  labelled lines beneath, and one citation line per fit with the four quotes.
  Tested in memory only. Typed fields still need a projection into the record.
- Proposed order: publish the phase verdicts, then the holes, then the judged
  fits. Readers (the War Machine's mission observation, the highlighter) do
  not see new fields without their own change.

**D-APP-2, the stepper** (codex-41, `~/storage/codex-41/D-APP-2/REPORT.md`).
- Recommends a small new tool that reads the mission file, checks one
  judgment, and writes the exit line and the status line together; not a
  revival of the June peripheral, whose backend keeps progress in its own
  state files (a second authority) and whose runner clears its cycle at the
  last phase.
- The June peripheral has no recorded run in the last 30 days.
- The tool refuses "INSTANTIATE exit: Met" while a hole in scope is unfilled
  or unobserved or a completion criterion has no demonstration.
- A skip is written as "Not met" with its reason until the lifecycle gains a
  fourth verdict; the current reader would count a literal "skipped" as an
  exit.
- This file has two passages claiming the MAP exit and no HEAD verdict in the
  lifecycle's form.

Held, not dispatched: which of these is built first depends on what one
computed step of the War Machine on a real mission needs (Joe, 23:53Z, wants
evidence that the specification can be delivered). For that step the holes
come before the phase verdicts.

### First piece built: holes read from the mission file (2026-12-29 00:03Z; A1)

Why this piece first: Joe, 2026-12-28 23:53Z, wants evidence that the War
Machine specification can be delivered. claude-71's state report
(`~/storage/c67/inbox.md`, 00:10Z entry): nothing aligned runs end to end on a
live mission; the computation of the posterior and the selected action exists
and has only run on prepared inputs; a state built from a mission's holes does
not exist. Five pieces lead to one computed step on the bookkeeping mission;
this is the first.

- The bookkeeping mission's holes were rewritten from a table to one heading
  per hole with labelled lines (futon0 `acd3c53f`), states being the Lean's
  three: untyped, typed, filled.
- `futon2.aif.wm.lifecycle-hole-table` (futon2 main `6897bc2fd`; codex-23;
  reviewed and run by claude-67) reads them into a value that mirrors the Lean
  `Hole` field for field, with a byte span per hole and the file's sha256.
  Typed refusals; a hole with no Resolver line is refused, not defaulted. The
  seat found and closed one case I had not asked for: a section with no hole
  headings returned an empty success (this file's own table did that).
- It admits 1 of 375 live mission files, `M-mission-bookkeeping`. This file is
  not among them: its holes are still a table.
- Shape sent to claude-71 for the next two pieces. The fourth piece, the
  Lean's values for the same input, waits on Joe's word.

### What HOWEVER is for (Joe, 2026-12-28 16:26Z, on its being the part most often missing)

"however, if it was easy, or however, if it was already done, we wouldn't have
to be doing anything here; but in that sentence we get a kind of definition of
done. You know what you want, and if it's just completely straightforward to
build it, then you just build it, and if it's not straightforward to build it,
you need to articulate why it's not straightforward, and that then effectively
becomes a description of the build plan."

So when a fit has no passage for HOWEVER, either the thing is straightforward
and should simply be built, or the difficulty has not been written down, and
writing it down is the next step.

### When the cascade is written (Joe, 2026-12-28 ~16:00Z, after the first hand-fitting)

"the time to create this pattern cascade is not a once and done thing at the
identify stage; that might be a good time to start creating it, but we can't
just expect the whole design pattern cascade to exist at that stage without
having done all the other steps … we have all these other steps that we tend
to do, and often the argue phase is most like a design pattern cascade,
because it's creating a list at least of flexiargs and saying, okay, these
capture the rationale for the design that we've put forward, so that's very
analogous to what we might want the cascade to do."

Facts that bear on it (claude-67, counted 2026-12-28 from the mission files):
the lifecycle's ARGUE already asks for a pattern cross-reference, "for each
pattern that applies, record: which pattern, where it applies in the design,
and how" (`futon4/holes/mission-lifecycle.md:198-204`). Of 404 mission files,
83 have an ARGUE section and 48 of those name library patterns in it, 377
references in all (the most: M-arxana-incubator 20, M-capability-star-map 19,
M-aif-head 19). These say which pattern and, in prose, where; they do not
carry the four quoted parts. For A5 this is the nearest existing thing to a
starting cascade for a part-worked mission.

### Patterns are also induced, and may be missing (Joe, 2026-12-28 16:10Z)

"with the map phase, it's hard to fit a pattern to data if we don't have the
data, and indeed with the way patterns usually work, we tend to induce them
from data rather than just fit them to data. So pattern recognition might
suggest we've got a pattern in mind, but it also might suggest we've got a
bunch of data that there is a pattern inside of. Which raises a whole other
point, which is that the patterns that fit the data best might not be ones
that are in our library, and that we have to create the possibility of writing
down new patterns in such a case."

Consequence for this mission (claude-67): fitting has a third outcome besides
"fits" and "does not fit": "nothing in the library fits this region". The
apparatus has to record that, and has to have a way for a new pattern to be
written from the region's data. Added as hole A6. Things that exist and are to
be looked at before anything is built: the library pattern
`cascade-construction/add-a-pattern-when-an-item-fits-no-class` (name the gap,
ask about the distinction, census the real items, add the pattern), and
whatever Pattern Monkey (`futon3c/holes/excursions/E-pattern-monkey.md`) has
for adaptation notes and new pattern text; not yet read. First live case: breadcrumb B1 of M-mission-bookkeeping, which no
fitted pattern covers.

**MAP exit: Joe, 2026-12-28 16:12Z, after the MAP summary: "why don't we continue to work through the … mission apparatus mission, and do that in the standard way where we can apply some of these techniques and technologies to the bookkeeping mission."**

## DERIVE (draft, claude-67, 2026-12-28 16:15Z)

Joe on degrees of fit, 16:12Z: "they could fit … abstractly, or it could fit
somewhat, or it could fit at a high level, and that's all fine; in fact
high-level fits are great for kind of getting a cascade started, but then as
we fill in more detail, we want to get more specificity about it."

Everything below comes from what the hand-fitting and MAP showed. Nothing is
built yet.

### Types are where the addition meets what exists (Joe, 2026-12-28 16:17Z)

"when we get to verify … we're going to need to have a typed structure to
verify. And if you're writing them all down in the mission in notes, that's
okay, but my thought might be that we would be writing them down in Hazel as
build specs; but in any case, we can write them down wherever for the moment.
… in the anatomy of a flight I seem to remember that the types were coming
from substrate 2; in other words, the reason substrate 2 is important is that
everything that we're building is being built relative to an existing software
system. So it's a little bit like a gluing operation in topology, where we
have like an open cell and we're going to glue that into some existing
boundary. So the types in our typed construction [are] often places where what
we're adding adds something."

Checked (claude-67): the flight-era wiring file names its two boundary ports
as entities already in substrate-2, quoted verbatim
(`futon3c/holes/flights/first-flights-wiring.edn:14-21`, "boundary port =
arrow source endpoint, verbatim (ent-b7cc0cad)"). So his recollection holds:
the construction was stated relative to things that already existed in the
store.

What this adds to the records below: a typed breadcrumb names **what existing
thing it attaches to** (an entity, scope or piece of running code) as well as
what is to be built. A breadcrumb with nothing to attach to is either new
ground or a sign that the existing thing has not been found yet. Where typed
statements are finally written (mission notes, or Hazel rooms as build specs)
is left open; they are in the mission files for now.

### Things recorded

**Breadcrumb.** One hole of a mission. Fields: id; the mission and its file
revision; the passage it is cited from; state (untyped, typed, filled); when
typed, the statement of what is to be built, the existing thing it attaches
to, and who judged it; when filled,
what witnessed it. History is kept: a state change adds a record, it does not
overwrite one.

**Fitted pattern.** One library pattern judged against one mission. Fields:
pattern id with file revision and digest; the mission and its file revision;
for each of IF, HOWEVER, BECAUSE and THEN, either a quote with its place in
the file or "none"; verdict (all four quoted, some, none); **grain**, how much
of the mission the quotes span (the whole mission, a section, a paragraph);
which search proposed it; who judged, and that the judge was not the proposer;
the phase the mission was in when it was fitted.

**Coverage.** Which breadcrumbs lie inside a fitted pattern's span. Derived
from the two records' places in the file; stored so it can be asked for.

**Gap.** A breadcrumb or region no fitted pattern covers, with one of two
reasons: no data yet, or data present and nothing in the library fits (the
case that may call for a new pattern; hole A6).

**Considered.** Candidates looked at and set aside, with the reason, and
candidates not yet judged.

### Operations

1. **Read a mission's records** at a given file revision; refuse parts whose
   revision no longer matches the file, and say which.
2. **Propose candidates** for a section: the library search, the search over
   past rulings, and for a part-worked mission the patterns its own ARGUE
   section names.
3. **Judge a candidate**: ask a reader other than the proposer for the four
   quotes; check each against the file with line breaks treated as spaces;
   record the verdict, grain and judge. A high-level fit is kept, not
   discarded; a later, more specific fit of the same pattern is a new record
   beside it.
4. **Add a breadcrumb, type it, fill it**: each a separate recorded step, with
   the judge or witness named.
5. **Report coverage and gaps.**

### Where it lives (proposed, not decided)

In substrate-2, beside the mission scopes: that store is kept current by a
watcher and already holds 390 missions, and the two new record kinds are, like
scopes, quote-anchored regions of a mission document. The quote check is the
one in `futon3c/src/futon3c/xiang/ma_occurrence.clj`, given a mission path,
digest and spans in place of a turn. Each operation names the Lean declaration
it conforms to, or says it has none (Done-when 4).

### What must stay true

- No fitted pattern without four checked parts recorded as quotes or "none".
- No verdict from the party that proposed the candidate.
- A record is tied to a file revision; a changed file makes it stale, visibly.
- Breadcrumbs are never derived from the cascade, nor the cascade from them.
- Nothing is admitted because it was prepared for the purpose: the same
  operations run on any mission file.

### Open in DERIVE

What judges while the platform reader is down (A3); whether the plan-level
move of the Lean (add a pattern, type a hole) is operation 3 and 4 as they
stand or needs one joint step (A4); how a new pattern is written from a gap
(A6).

### DERIVE, second draft: changes after working one hole end to end (claude-67, 2026-12-28 22:24Z)

The first draft above was written before any hole had been filled. Bookkeeping
B1 has now gone from untyped to filled and seen by Joe. What that changes:

**Breadcrumb, added fields.**
- *Failure case.* The statement says what the built thing does when what it
  reads from fails. B1's statement did not, and the build had to decide it.
- *Constraints*, each with who gave it and when. Joe's "one list" arrived
  after typing and decided between two builds.
- *Measure.* A command and its reading before and after (206, then 0).
- *Observations the fill rests on*, each with who made it and at which
  surface: the store, the client's memory, the screen. A breadcrumb is filled
  when someone other than the builder has observed it at the surface its
  statement names. B1 was called filled three times on weaker observations.
- *Opened from.* Holes found while working another carry its id (B3 and B4
  came from B1). Rows may be added at any phase.

**Fitted pattern, changed field.** "Which search proposed it" becomes "who or
what proposed it": the pattern that covers B1 was proposed by Joe from memory
and found by a word search; the embedding search did not rank it.

**Operations, added.** 0: read the mission's benefits before anything else
and hold it until accepted (A7). 4 gains "observe it at the surface", as a
step separate from "fill it" and done by a different party.

**Where it lives: the first draft was wrong by its own later rule.** It put
the records in substrate-2 while they are also kept in the mission file, which
is two places answering one question (`apparatus/one-authority-per-question`).
Proposed instead: the mission file is the one authority, the watcher that
already ingests its scopes also ingests these records, and everything else
reads the store. No second writer. Whether the scope detector can read a
breadcrumb row and a fitted-pattern table as they are written today is not
known; that is hole A1.

**What must stay true, added.** One authority for each record. A status of
"filled" names its observation. A measure reading zero is not a witness.

### What the apparatus does about benefits (Joe, 2026-12-28 16:33Z; draft by claude-67)

Joe: "we need to write down into the apparatus mission what exactly we're going
to do relative to benefits, an articulation thereof … benefits might be
imagined in advance, but also attested and probed retrospectively, so there
would be a whole other phase validating whether the benefits were actually
realized in any way." He also recalled the benefits as "set up inside of Hazel,
not just kind of notes, so we were able to reason about them using Hazel".

What exists (read 2026-12-28 16:35Z):

- The notes of 2026-11-08 in `~/notes/cascade-live-outline/` and the benefit
  lines on the workplan items. These hold the readings for the missions that
  existed then.
- In Hazel, `futon3c/holes/excursions/right-action-combiners/`:
  `benefit-path-v0.hz` takes a proposed benefit (a capability and a holder) and
  certifies it only when three things are present: the path was observed, the
  participant confirmed it, and harms were reviewed. Each one absent is listed
  as still owed. Its README calls it a fixture, "not a benefit model or a live
  dispatcher". `futon-account/check.hz` has a BenefitHarm lens with six named
  judgments (holder effect, exposure, counterfactual, confirmation,
  persistence, harm review) and six account entries dated 2026-12-19, none of
  them a mission. So Hazel holds the form of a benefit and its stages; the
  per-mission readings are in the notes.
- The design doc (`futon2/holes/excursions/E-wm-lifecycle-breadcrumbs.md:1115-1128`):
  every mission is linked to an expected benefit, which is not a completion
  criterion; benefit realised is a later observation; when and how it is
  checked was left open.

What the apparatus does (proposed):

1. **Before a mission begins:** a benefit reading in the mission file, one row
   per benefit: the landscape line, whose benefit, what observation would show
   it, realised or not. The mission is held until the operator accepts it.
   Done by hand today for both demonstrator missions.
2. **The same rows in the Hazel form**, as proposed benefit paths with the
   three things owed, so they can be checked and reasoned about there instead
   of only read. This reuses the existing room; it does not add a second form.
3. **After the mission is delivered: a probe**, separate from completion. For
   each row, look for the named observation; ask the named holder; review
   harms. Record what was found, including benefits that were not anticipated
   and anticipated ones that did not appear. A mission can be complete with no
   benefit attested; the two are recorded separately.
4. **The probe belongs to DOCUMENT** (Joe, 2026-12-28 16:36Z): "the probe does
   fit the document phase; this … continues our theme of open plan work …
   we could finish the mission and document it and it would be continued to be
   updated later even after effectively being closed; we could document more
   facts about it." So there is no new phase. A mission closes with its
   DOCUMENT section written, and that section stays open to dated additions:
   each probe is one, saying what was looked for, what was found and who
   confirmed it. Closing the mission does not wait for a benefit to show.

5. **Probing is out of this mission's scope** (Joe, 2026-12-28 16:38Z):
   "effectively this benefit probing is a separate mission, so … from our
   point of view of the mission apparatus we don't have to solve that problem;
   it's good enough that we've written it down, and later, if we want to start
   probing benefits … we can come back to that separately." Items 1 and 2
   stay in scope; items 3 and 4 are recorded here for that later mission.
   The lifecycle reference is not edited.

## Breadcrumbs

One heading per hole: `### Breadcrumb <id> — <state> — <name>`, the state one of
untyped, typed, filled (the three typing states of the Lean `HoleTyping`).
Beneath it, labelled lines: `Resolver:` (operator, or agent and a name),
`Scope:` (in scope, or set aside), and `Statement:`, which is present exactly
when the hole is typed or filled. `Record:` holds what was written before. This
form replaced a table on 2026-12-29 00:07Z (Joe: "it's probably worth getting
the apparatus mission readable"); the words are unchanged, and the reader is
`futon2.aif.wm.lifecycle-hole-table`.

### Breadcrumb A1 — typed — where a mission's cascade is stored and in what form

State note: typed and partly filled 2026-12-29 00:03Z: holes are read from the mission file (futon2 `6897bc2fd`); fitted patterns and the store are not yet
Resolver: agent claude-67
Scope: in scope
Needs: none
Belief: 1/2
Statement: a mission's holes and its fitted patterns are written in the mission file in a form a program reads; the watcher that already ingests the file carries them to the store; nothing else is written by hand.

Record: cited from F1. What MAP found: two precedents: sealed occurrence-square files; pattern hyperedges in substrate-2. Neither is a mission-level cascade with a version.

### Breadcrumb A2 — untyped — the reader's quote check, run on a mission section instead of a turn

State note: untyped
Resolver: agent claude-67
Scope: in scope
Needs: A1

Record: cited from F2. What MAP found: works on turns; needs its source changed from turn ids to mission path, digest and spans

### Breadcrumb A3 — untyped — who or what judges a fit while the platform reader is down

State note: untyped
Resolver: agent claude-67
Scope: in scope
Needs: A2

Record: cited from F3. What MAP found: no substitute is running; stored agent rulings are the only other verdicts

### Breadcrumb A4 — typed — what a plan-level move is, in Clojure, on these two records

State note: typed 2026-12-29 02:01Z by claude-67 from `futon2/holes/excursions/E-wm-lifecycle-breadcrumbs.md:1211-1213,1215-1240,1422-1430` and `mathlib4 DarkTower/WarMachine/LifecycleHole.lean:37-68`; proposer and judge of this statement were the same seat, which the statement itself does not allow; nothing built
Resolver: agent claude-67
Scope: in scope
Needs: A1
Belief: 1/2
Statement: a plan-level move writes one record to the mission file and is one of three: add a fitted pattern to the cascade; propose a statement for an untyped hole; hand a typed hole down for a fill attempt. A proposed statement says what would be observed when the hole is filled, where, and by whom, and cites the lines of the hole's record and any fitted patterns it is drawn from. A seat other than the proposer gives a verdict, adequate or inadequate, with its reason; the verdict updates the belief that the statement is adequate; at or above the threshold the hole's heading becomes typed and the statement is written under it; below it the hole stays untyped and the proposal, verdict and both seats are kept in the record. A filled hole is not retyped.

Record: cited from F4. What MAP found: no joint operation exists; the pieces are separate

### Breadcrumb A5 — untyped — how a part-worked mission's existing phases become its starting records

State note: set aside: no work on old missions (Joe 2026-12-28 23:50Z)
Resolver: operator
Scope: set aside (no work on old missions; Joe 2026-12-28 23:50Z)
Needs: none

Record: cited from F5. What MAP found: inputs exist (phase scopes, git history, readings, turns); no conversion; the flight work needed git history to recover order

### Breadcrumb A6 — untyped — what happens when no library pattern fits a region: how the gap is recorded and how a new pattern gets written from the data

State note: untyped
Resolver: agent claude-67
Scope: in scope
Needs: A2, A3

Record: cited from Joe 2026-12-28 16:10Z. What MAP found: a library pattern describes the practice; no code for it has been found yet (Pattern Monkey not yet read)

### Breadcrumb A7 — untyped — the holding zone: no mission begins until its benefits (of completing, or of attempting) are read against the benefit landscape

State note: untyped
Resolver: agent claude-67
Scope: in scope
Needs: A9

Record: cited from Joe 2026-12-28 16:26Z. What MAP found: the landscape exists as notes of 2026-11-08 and as benefit lines on 323 workplan items; nothing ties a new mission to it or stops one starting without it

### Breadcrumb A8 — untyped — the probe: after delivery, whether each anticipated benefit was observed, confirmed by its holder and reviewed for harm, and what unanticipated benefit appeared

State note: out of scope: a separate mission, not yet written (Joe 16:38Z)
Resolver: operator
Scope: set aside for a separate mission, M-benefit-probing (Joe 2026-12-28 16:38Z)
Needs: A7

Record: cited from Joe 2026-12-28 16:33Z. What MAP found: the Hazel benefit-path fixture has the three stages; no mission has been probed; Joe 16:36Z: it is part of DOCUMENT, which stays open to dated additions after the mission closes

### Breadcrumb A9 — typed — advancing: the step that carries a mission from one lifecycle phase to the next, checking that phase's exit conditions and writing the exit line; and making visible a mission that is worked on without advancing

State note: typed 2026-12-29 01:54Z, corrected 01:56Z (Joe: no exit returns to him for permission) and 03:12Z (Joe: work leads to a bid to exit; the judgment comes from outside), by claude-67 from `~/storage/codex-41/D-APP-2/REPORT.md` and `futon4/holes/mission-lifecycle.md:68-69,373-387`; nothing built
Resolver: agent claude-67
Scope: in scope
Needs: A1
Belief: 1/2
Statement: one command takes a mission file, a bid to exit the file's first lifecycle phase without a Met exit line (who bids, the construction offered, the criteria it is claimed to satisfy, the lines cited), and one judgment on that bid (Met or Not met, who judged); it writes that phase's exit line and the status line together and nothing else; it never requires the operator; the judgment is a separate act from the bid and no phase is an exception; for IDENTIFY the written gap is the bid, and the judgment is the act of taking the mission on into MAP: whoever takes it on is agreeing that the gap exists (Joe 2026-12-29); it refuses an IDENTIFY Met when the gap has no cited location for what exists and what is missing, or when the file has no benefit reading; it refuses any Met while a hole in scope lacks its statement, refuses INSTANTIATE Met while a hole in scope is not filled, refuses when the file changed since it was read, and refuses a phase other than the first unmet one; the mission file is its only state; a mission whose file changed after its last exit line is listed by the existing status check.

Record: cited from Joe 2026-12-28 23:37Z ("a mission peripheral or a mission tool that will cause them to actually be moved forward item by item into their appropriate life cycle phase"). What MAP found: the lifecycle defines exit lines; the status check reads them; a mission peripheral of June 2026 has ordered phases with required outputs, but its phases are a work cycle, not the lifecycle; nothing writes an exit line or refuses work that skips one. Details in `M-mission-bookkeeping.md`, design points 6 and 7

### The first choice among these holes, worked by hand (2026-12-29 02:04Z, claude-67)

Each hole above now has a `Needs:` line. They are my reading of the hole
texts; no one else has judged them. The rule is build-list item 4
(`futon2/holes/labs/wm-contract/wm-defproject.clj`).

| Hole | State | Needs | Candidate move today |
| --- | --- | --- | --- |
| A1 | typed | none | fill attempt |
| A2 | untyped | A1 | propose a statement |
| A3 | untyped | A2 | propose a statement |
| A4 | typed | A1 | none: A1 is not filled |
| A6 | untyped | A2, A3 | propose a statement |
| A7 | untyped | A9 | propose a statement |
| A9 | typed | A1 | none: A1 is not filled |

A5 and A8 are set aside. Five candidates remain. All holes carry the same
provisional numbers, so the scores tie, and the tie goes to the hole that most
others need: A1, needed by A2, A4 and A9. The choice is a fill attempt on A1.
The program refused this file with seven attempts it could not choose among
(`~/storage/codex-62/P3/REPORT.md`); with the needs read, two of those seven
drop out and the tie rule picks one.

Corrected 02:07Z (Joe: the choice has to come from G over cascades, not from
a rule about holes). The tie rule above is withdrawn. Read as units of the
plan level, each move is a square: its IF is the hole's needs and present
state, its THEN is the hole typed or filled.

| Unit | IF | THEN |
| --- | --- | --- |
| fill A1 | A1 typed | A1 filled |
| fill A4 | A4 typed, A1 filled | A4 filled |
| fill A9 | A9 typed, A1 filled | A9 filled |
| type A2 | A2 untyped | A2 typed |
| fill A2 | A2 typed, A1 filled | A2 filled |

A cascade that reaches "A4 filled" or "A9 filled" has to contain "fill A1"
before them, so any cascade preferred for filling holes starts there. The
same first move as above, now as a consequence of the cascade's structure.
The BECAUSE and HOWEVER corners of each square are empty until patterns are
fitted to the holes' regions (A1, A2, A3).

Not settled (Joe, 2026-12-29: "the commitment that the needs align with IF
and THEN and that HOWEVER comes from somewhere else is not a commitment that
I've specified, so I'd like to review that before we firm it up any
further"). The table above is one proposed reading. A second, with the nine
holes laid out from their own records (what exists, what is missing,
statement; no hole states a ground), is on
`wip/aif-three-layers.html`, section "The nine holes of the apparatus
mission, read as squares". No packet is to be cut from either reading until
Joe has reviewed them.

## Cascade

First fitting, 2026-12-28 16:21Z, of the file as it stood at futon0 `e2d58bbc`
(HEAD through the DERIVE draft). Candidates: the library search on HEAD and
IDENTIFY (`~/storage/codex-29/X-CAND-1/M-mission-apparatus.md`, 24 candidates)
and the search over past rulings (`~/storage/codex-57/X-RUL-1/`). Judge:
claude-67, by hand, who also wrote most of the text judged; quotes checked
with line breaks treated as spaces. Four candidates were judged; the other
twenty-odd were not.

### Fitted (all four parts quoted)

None.

### Partial, all at the grain of the whole mission

**`war-machine/grow-the-cascade-until-it-is-the-solution`** (futon3 `bf9df71`,
sha256 `5662b4f864c666a8…`; library search, HEAD) — three of four.
- IF (a mission whose gap is identified and whose solution is not yet known):
  "we can't just expect the whole design pattern cascade to exist at that stage
  without having done all the other steps" (Joe)
- THEN (store the cascade with the mission, pinned to the mission text and the
  library, re-check when either changes): "A record is tied to a file
  revision; a changed file makes it stale, visibly."
- BECAUSE (a stored, growing cascade gives the next step somewhere to start):
  "A mission can be taken up at any phase: the start is whatever its two
  records already hold, which may be one paragraph."
- HOWEVER (a cascade built fresh each time is forgotten): nothing here says it.
Covers F1 and F5; breadcrumbs A1 and A5.

**`pattern-interpretation/cite-the-source-bytes`** (futon3 `21a9199`, sha256
`6e0ccc53582f2413…`; library search, IDENTIFY) — two of four.
- THEN (bind each clause to quoted, pinned source and make that the single
  reading): "A fitted pattern is a library pattern plus the mission passages
  that play its IF, HOWEVER, BECAUSE and THEN, quoted word for word"
- BECAUSE (the quote is the one part that can be checked by identity): "check
  each against the file with line breaks treated as spaces"
Covers F2; breadcrumb A2.

**`cascade-construction/add-a-pattern-when-an-item-fits-no-class`** (futon3
`21a9199`, sha256 `af576bfeadff31f0…`; library search, IDENTIFY) — three of
four.
- IF (some items are acted on by no pattern): "nothing in the library fits
  this region"
- THEN (name the gap, ask, census, add the pattern): "has to have a way for a
  new pattern to be written from the region's data"
- BECAUSE (the missed distinction is often one the operator already makes):
  "the patterns that fit the data best might not be ones that are in our
  library" (Joe)
- HOWEVER (the nearest class usually looks close enough): nothing here says it.
Covers breadcrumb A6.

**`workshop/honest-holes-gate-composed-claims`** (futon3 `4a7f07c`, sha256
`d002d8468ad18755…`; library search, IDENTIFY) — three of four.
- IF (a composition is about to be published or scored): "Report coverage and
  gaps."
- THEN (emit the hole list or a typed none): "A breadcrumb or region no fitted
  pattern covers, with one of two reasons"
- BECAUSE (a composition that hides its holes misleads its readers): "no
  pattern covers this breadcrumb" is a finding in its own right
- HOWEVER (enumerating holes has a cost): nothing here says it.
Covers the Gap record and operation 5.

### Not covered

Breadcrumbs A3 (who judges while the reader is down) and A4 (the plan-level
move in Clojure). No candidate judged so far speaks to either.

### What this fitting showed

The missing part was HOWEVER in three of four. The mission text states what is
wanted and why, and seldom states the difficulty a pattern's HOWEVER names.
The fits are at the grain of the whole mission, which is what Joe said to
expect early: "high-level fits are great for kind of getting a cascade
started".
