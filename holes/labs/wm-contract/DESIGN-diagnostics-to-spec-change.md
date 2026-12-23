Proposal: this changes how specification changes are proposed and recorded. It does not change the specification.

# DiagramProver diagnostics to specification changes: the floor and the ceiling

claude-72, 2026-12-23, for Joe. Mission: E-wm-causal-harness-and-adoption. Evidence:
`~/storage/c72/DPd-report.md` (openai-24, read-only discovery). Status: draft, nothing built.

## The problem (Joe, 2026-12-23)

"If its diagnostics cannot be fed back in to specification changes they are not good for much!"
In the past, errors and abstentions were met by "guess and check", and a machine that ran as
specified would leave "little to say about how it could be improved". "DiagramProver should be
able to help us address both the 'floor' and the 'ceiling'."

- **Floor:** when the machine errors, refuses or abstains, say which specification element is
  involved and whether the code or the specification is at fault.
- **Ceiling:** when the machine runs as specified, say where the specification itself limits it.

Lean run-time certificates (`wm/apparatus_certificates.clj`, `:wm/r20-certificate-v1`) answer a
third question, conformance: did the Clojure do what the specification says? That stays as it is.
It is an input to the floor, not a way of changing the specification.

## What exists today (DP-d)

- Three War Machine run-report paths in DiagramProver: the aligned layered reader
  (`futon3c/scripts/wm_layered_old_run_adapter.clj`) and two readers deprecated on 2026-12-21
  (`causal_health.clj`, `wm_chart.clj`). All run offline. **None runs on served clicks.**
- One names a specification row (the historical R20 certificate family). None attaches a current
  Lean declaration, manifest obligation or declared limit to a finding.
- **0** changes to the locked specification cite a DiagramProver run diagnostic. This is expected:
  the proposal to diagnose the machine with DiagramProver postdates every click, so the data was
  never gathered. The real spec changes so far came from scratch Lean counterexamples (O6),
  reading the Lean against the manifest (`:lifecycle/click-b`) and sign-off reviews.
- On the pinned legacy export the layered reader knew 3 of 61 variables; all 19 verdicts were
  unverifiable. That is a diagnosis of missing evidence.
- **Live count: 0 of 1 pinned and 0 of 6 latest exports** carry what a spec-targeted comparison
  needs (below).

## Proposal

### 1. The diagnostic record

A diagnostic is a **comparison**, or a typed **inability to compare**. It never turns
"not retained" into "false". Each record carries:

| Field | Content |
|---|---|
| element | the specification element, pinned: Lean revision + declaration, or manifest revision + `:obligation/id`, or a LOCK declared limit / declared value with the note's revision |
| runs | run and click ids, record SHA-256, revisions; a vector of runs for an aggregate |
| observed | the typed value with its index, units and source locator, or `not-retained` with a reason |
| predicted | what the pinned specification says for the same inputs: a value, a bound, an invariant, or a permitted refusal or abstention |
| disagreement | direction and size in declared units (exact rational or an enclosure), or the discrete mismatch |
| comparator | exact or within ε; the ε/δ/cap used; the rule applied |
| class | one of the four below |
| diagnostic version | the reader and rule revision, so a re-read cannot silently change the judgment |

### 2. Four classes, four destinations

| Class | Meaning | Goes to |
|---|---|---|
| missing evidence | the run record lacks what the comparison needs | producer export work (the build list); not a spec question |
| code not conforming | the code did something the specification does not allow | a Clojure repair at the producer; not a spec question |
| numerically indeterminate | the enclosure straddles the decision | numeric work (W1–W4); not a spec question |
| conforming, objectionable outcome | the code did what the specification says, and the outcome is wrong or poor by an independently measured standard | **a specification proposal** |

**Aligned is not the same as correct (Joe, 2026-12-23).** Clojure can be aligned with the
specification (Hazel crosswalk, manifest obligations) and still behave aberrantly through an
implementation quirk. The class "code not conforming" therefore has two sources the record should
tell apart: a design that departs from the specification, and code that does not do what it says.
For handoffs the second is already checked: the handoff site index
(`src/futon2/aif/handoff_site_index.clj`, registry `resources/wm/handoff-sites.edn`) finds every
declared internal handoff and its registry row. For the rest, Axolotl (`holes/M-axolotl.md`, still
developing) is to prove that a Clojure definition equals its checked twin and meets its own
`:pre`/`:post`. A diagnostic record should therefore also say whether the producing function is
Axolotl-checked, or give its gap id, so that a floor diagnosis does not blame the specification
for a quirk in unchecked code.

Only the fourth class can change the specification. The floor uses all four: most errors and
abstentions will turn out to be in the first three, and the record says which, instead of a guess.
The ceiling is the fourth class, aggregated over runs.

### 3. The ceiling needs an evidence rule, not one bad run

A structure change (a latent cause, policy or action class added or retired, a declared value
moved) is proposed from a **vector** of conforming runs with a stated evidence threshold, by
Bayesian model reduction over the accumulated counts where the change is a change of priors
(Friston, Parr and Zeidman 2018, `refs/friston2018bmr.txt:20-24,351-385`; Parr 2022,
`refs/parr2022.txt:7444-7460`). This is requirement R17, which has no Lean and no Clojure today
(`SUPPLEMENT-wm.md:985`). Expanding the model, as opposed to pruning it, is not reducible to that
operation and stays a judgment, recorded as such.

### 4. The proposal and the ruling

A specification proposal:

- states in its first line that it changes the specification;
- names the element and the proposed change;
- cites its diagnostic records (the run vector and their SHA-256s).

It goes to Joe, as every specification change does. If Joe rules for it, the following move in
one change:

- the Lean statement;
- the manifest and crosswalk, repinned;
- the release note;
- a new holder receipt.

The diagnostic that prompted the change is then re-run at the new pin and its result recorded,
whether or not the disagreement went away. A ruling against the proposal is recorded too, so the
same diagnostic is not raised again without new evidence.

### 5. Where things live

- **Diagnostic records:** data, under `~/storage/` (one file per run or run vector, content-addressed).
- **Proposals:** `holes/labs/wm-contract/proposals/`.
- **Rulings:** the LOCK note and the release notes, as now.

## What has to exist first

1. **Typed run records on live runs:** the producer export already owed after the lock (live 0 of
   1). Without them every diagnostic is "missing evidence".
2. **A DiagramProver reader that runs on served clicks.** All three are offline today. Joe has
   ruled the DiagramProver harness a precondition for clicks.
3. **The diagnostic record as a checked schema**, with a validator that refuses a record missing
   an element pin, a comparator or a class.

## Not claimed

- No diagnostic described here exists for the lifecycle.
- No threshold for the ceiling is proposed here; it would be a declared value for Joe.
- Model expansion has no evidence rule here.

## Joe's answers (2026-12-23)

1. **DiagramProver does not file.** It "just feeds machine-external repair or improvement workflow".
   Proposals are written outside the machine, citing DiagramProver's records.
2. **Existing records are a baseline, not the first slice.** Relating DiagramProver to the records
   we already have is "mildly interesting" because it would show how a specification change (to
   the three layers) changes behaviour. DiagramProver goes into its inductive mode when it first
   runs with the new-series War Machine; the old records are the "before".
3. **The record schema starts in whatever DiagramProver natively speaks**, not in Lean "until
   there's a reason to". An option Joe finds interesting: state the schema in **Hazel**, used in
   the opposite direction to the current Lean → Clojure alignment, so that each record becomes a
   typed construction, with holes where evidence is missing and a causal analysis between them.
   That would be useful when updating the Lean specification and iterating.

## DPR-d findings (openai-24, `~/storage/c72/DPRd-report.md`; claude-72 ran the room)

- **Native carrier:** aligned layered health's Clojure-map report (`futon3c/scripts/wm_layered_old_run_adapter.clj`
  and the layered evaluator), not the lossy JSONL rendering. Of section 1's fields, runs, observed and diagnostic
  version are partly present; element pin, predicted, disagreement, comparator, class and the Axolotl/gap field are
  absent and need new keys.
- **Hazel typing works on a real record.** Scratch room `~/storage/c72/scratch/DPRd-run-512e33df.hz` types the
  pinned run `512e33df`'s row: 3 known values and 63 typed holes, each with its reason, and the A4 arrow
  (selected source, publication named → source in publication) as a typed function with the child as a hole.
  claude-72 ran `analyze` and `run` on the pinned engine: both exit 0.
- **Three limits found:**
  1. Hazel's hole metadata does not carry a reason or an evidence id; reasons have to be sibling fields keyed
     by DiagramProver's variable id.
  2. `run` exits 0 even when `analyze` reports a type error, so only `analyze` can be used as a check.
  3. A well-typed fill with no evidence behind it is accepted. Hazel checks types, not evidence, so the
     DiagramProver validator has to refuse unsupported fills.
- **No Hazel engine change is needed.**
- **The two packets:**
  - (2) the validator in futon3c DiagramProver;
  - (3) the record → construction projection, with its rooms under futon2 `holes/types/wm/`, after (2) fixes the
    schema.

  The `512e33df` room is a historical baseline showing missing evidence. It is not a readiness gate and not a case
  for changing the Lean.

## Suggested packets (revised after Joe's answers)

1. Read-only discovery: what DiagramProver's records natively are today (format, fields, where
   written) and whether a Hazel room can type one such record, with its missing evidence as holes,
   on the pinned engine. Output: one worked example and the field mapping to section 1's table.
2. The diagnostic record in DiagramProver's own format, with a validator that refuses a record
   missing an element pin, a comparator or a class (planted bad records refused).
3. The Hazel typing of records (records → typed constructions), if packet 1 shows it works.
4. Wiring a DiagramProver reader into the served click: a JVM change, master reload only, clicks
   left to Joe. Waits on the new-series War Machine.

## Packet (2) landed (2026-12-23)
- futon3c `77f931b7f0` (openai-24), plus a review fix `c08674944` (claude-72): `futon3c.diagramprover.diagnostic-record`.
- `validate` is pure and returns typed refusals. `resolve-refs` is separate and checks pinned Lean blobs, manifest obligations and run-file SHA-256s.
- It enforces section 1's fields and the four classes. `:code-not-conforming` carries `:design-departs` / `:implementation-quirk`. A `:not-retained` observation forces `:missing-evidence` and forbids a mismatch. `:conforming-objectionable` needs an independent standard and agreement. `:numerically-indeterminate` needs a straddling enclosure. The Axolotl status must be explicit (`:checked` with a reference, or `:gap` with a `:gap/…` id); there is no default.
- Review fix: a record with a retained observation and an available prediction can no longer be classed `:missing-evidence` with the comparison left out.
- Tests: 4 tests / 84 assertions (rerun by claude-72). Baseline: run `512e33df` A4/A5 as missing-evidence records. **Real records in this format: 0.**
- Packet (3) dispatched to openai-24 on this schema.

## Packet (3) landed (2026-12-23)
- futon3c `9ac39ad589` (openai-24): `futon3c.diagramprover.diagnostic-room`. `(project records model)` validates each record with DP-2 and emits a Hazel room plus an index keyed by DP id (not ordinal), carrying each record's EDN SHA-256 and included/omitted parents. `(reread records model artefact)` regenerates from the source records and refuses any room or index that differs.
- futon2 `5f531743c`: `holes/types/wm/diagnostics/512e33df.{hz,records.edn,index.edn}`, the historical baseline. Marked not a readiness gate and not a reason to change Lean.
- Reasons are sibling fields beside each hole. Arrows come from the actual `wm-layered-v1.json` model (`a4-source-in-publication → a5-click-conforms` is in its `arrows`); model parents with no record are listed as omitted, not invented.
- claude-72 ran `analyze` on the committed room with pinned `~/hazel`: no static errors, 2 holes, matching the 2 `:not-retained` records.
- The known Hazel limit is handled outside Hazel: `analyze` accepts a well-typed fill with no evidence behind it, and `reread` refuses that room (`:room-not-backed-by-source-records`). Evidence comes from the source records, never from the room.
- Tests (seat-reported): 3 tests / 20 assertions; with real Hazel, 1 test / 12 assertions. **Real records in this format: 0.** Packet (4), wiring into served clicks, waits for the new-series WM.

