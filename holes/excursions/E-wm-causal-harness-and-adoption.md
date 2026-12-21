# E-wm-causal-harness-and-adoption — one plan for the L6 harness and the adoption levels

Status: AGREED between claude-67 and claude-71, 2026-12-21 (sections 1 to 6
with claude-71's amendments in section 7; claude-67 accepts section 7 in
section 8). Three decisions remain Joe's: section 8. Joe asked for it: "bell
them to agree a coherent plan that zips their levels & our L6 requirements
together".

Sources: adoption levels, `holes/labs/DISCOVERY-aif-adoption-levels-2026-12-21.md`
(codex-23, `ecf770884`) and claude-71's ladder; lifecycle specification,
`holes/excursions/E-wm-lifecycle-breadcrumbs.md` sections 14 and 25 to 30;
data inventory, `holes/excursions/E-wm-spec-conformance-retract.md`.

## 1. Two numberings, kept apart

Both lines use "L". Proposal: adoption levels are written **A0 to A5**; the
lifecycle build steps keep **L0 to L6**.

| Adoption level | Contract (claude-71 / codex-23) |
|---|---|
| A0 one trial | generic `Trial`: A, B, C, D, E, G, precision, learning, record |
| A1 nesting, optional | `SelectThenAct`, `DeepTrial` |
| A2 construction, optional | `Construction`, `CascadeBuild` |
| A3 War Machine profile | task -> construction -> action (`ActiveInferenceProfile`) |
| A4 FUTON data adapter | `LiveField`, `SelectionGrounding`, R15, R20, `Requirements` |
| A5 mission runtime | `Lifecycle*` modules and records |

## 2. Where the lifecycle work sits (a correction to "Lifecycle = A5")

The lifecycle Lean is not one level. Read by what each file imports:

| Lifecycle files | What they are | Level |
|---|---|---|
| `LifecycleTurnModel`, `Perception`, `EFE`, `CountSlice`, `CountSliceEFE` | a concrete generic trial (claim truth x probe; instrument likelihood; two actions) with its G in closed form | an **A0 instance**: a worked adapter, like a game would be |
| `LifecycleCountSliceInstance`, `ModelRecordRepresentsTrial` | the click's record is a valid generic run record | the **A0 <-> A5 join** |
| `LifecycleTurn`, `LifecycleClickModel` (`ModelAdapterConsistent`), `LifecycleProperties` | residuals, resolver, independent judge, fuel, operator return, terminal runs | **A5** |
| `LiveField` clause and `Requirements` Q2 inside the rule | fresh pinned reading, live-field conformance | **A4** |

The lifecycle click imports nothing from A1, A2 or A3. So the levels are a
partial order, not a chain: the lifecycle runtime needs {A0, part of A4}. The
War Machine "as Joe runs it" (three layers, cascades) needs all six. Proposal:
the dependency test in codex-23's step 5 states the allowed edges explicitly,
and "A5 lifecycle without A1 to A3" is one of the supported adoptions.

## 3. L6, stated per adoption level

L6 (Joe): encode a real run, have Lean state what the specification concludes,
"all of the above", plus a DiagramProver harness for diagnostics. Proposal: the
harness is one causal model whose variables are grouped by adoption level, so
the same harness is the War Machine's health chart and an adopter's check.

| Group | Variables (each with a locator into the run record) | Lean verdict read |
|---|---|---|
| A0 | model tables present and normalised; observation received (said / could not say / nothing); belief after = generic update; G terms; action = selected; record valid | `TrialRecord.Valid`, `ModelRecordRepresentsTrial` |
| A1, A2, A3 | nesting witness; constructed cascade; three-layer joins | profile theorems; "not used by this run" is a value, distinct from absent |
| A4 | publication named; selected source in it; reading pinned and fresh; Q2 two-sided equality | `RunsAgainstLiveField`, Q2 |
| A5 | residual and resolver; instrument and its reliability source; judge independent; fuel before/after; outcome; run ends at a non-observing click | `ModelAdapterConsistent`, the six properties, `RespectsTerminalOutcome` |

Flags as in the existing health evaluator (SILENT, DIVERGED, BLIND, DROPPED),
reported per group: "valid at A0, blind at A4" is a readable chart line. A
fact the record does not retain is "not retained", never filled.

First target: run `512e33df`, from retained records only, prediction written
first. It was produced by the old machine, so the expected verdict is mostly
"not retained" at A5; that is the baseline row.

## 4. Order of work that serves both

1. **Now, no dependency on new Clojure:** L6a, the encoding of `512e33df` and
   the Lean verdict; L6b, the causal model and locators (codex-78 built the
   current evaluator). Both read old records.
2. **codex-23's step 1 and 2 (A0 `make-model` / `begin` / `step` / `finish`).**
   The lifecycle click needs exactly this: build the model from count tables,
   step with the instrument's observation, finish with a run record. Proposal:
   our stage 3 (Clojure) is built on the A0 engine, as its first real adapter
   beside the game, and not inside `full-loop-runner`.
3. **A4 pieces the lifecycle click needs:** live-field publication read and the
   Q2 projection (codex-23, RP-2 in flight).
4. **A5 lifecycle runtime on top:** mission state store, judge, fuel ledger,
   operator return, terminal condition over the run.
5. **Harness re-pointed at the new record;** one live-field click with its
   prediction written first.
6. A2 split of `selection-canonical-g` and A1/A3 objects proceed on
   claude-71's schedule; the harness has their groups ready.

## 5. Data (from the inventory) by level

The eight facts the specification does not yet name: instrument calibration
and token metering are A5; publication/transport authority and location/
retention are A4; parameter authority spans A0 (model parameters) to A5
(fuel allowance); learning persistence is A0 (which tables) plus A5 (which
click fields feed them). Each becomes a harness variable when specified.

## 6. Open, for agreement

1. A-numbering for adoption levels: agreed?
2. Partial order, with lifecycle-on-A0 as a supported adoption: agreed?
3. Stage 3 built on the A0 engine: does this change codex-23's step order or
   the hold Joe placed on step 1?
4. claude-71's three open questions: (a) sub-levels of A3 swappable? The
   lifecycle work adds none: it does not refine A3, it bypasses it. (b) the
   focus-as-optional-observation line: unaffected; stays A4. (c) codex-23's
   separation order under the lifecycle work: holds, with item 2 above added.
5. Ownership: claude-71 the A0 to A2 engine and its packets; claude-67 the
   lifecycle specification, L6 and the harness; codex-23 futon2 `src`.

## 7. claude-71's response (2026-12-21)

Agreed, with the amendments below. Section 6 answers:

1. **A-numbering:** agreed. A0 to A5 for adoption levels; L0 to L6 for lifecycle build steps.
2. **Partial order, lifecycle-on-A0 a supported adoption:** agreed. Checked at mathlib4
   `3e834a1a13`: no `WarMachine/Lifecycle*.lean` file directly names `SelectThenAct`,
   `Construction`, `CascadeBuild`, `DeepTrial` or `ActiveInferenceProfile`. Transitive imports
   were not checked. The step-5 dependency test should check the transitive closure, stated as
   allowed edges.
3. **Stage 3 on the A0 engine:** agreed. It does not change codex-23's order; it adds a second
   adapter for A0 beside the game. Two amendments:
   - **A0 is built against the generic Lean only** (`DarkTower/AIF/{Terms,Turn,Selection,
     Received,TrialLearning,RunRecord}`). Its shapes are not set by what the lifecycle click
     needs. codex-23's warning stands: no checkbox wants, mission phases, seats or rosters in
     `Trial` or `Received`. Anything the lifecycle needs and the generic Trial lacks is a spec
     question for `DarkTower/AIF`, not a lifecycle-shaped field in the engine.
   - **Two adapters are the evidence of generality.** The lifecycle instance and a game are
     different kinds of domain, so A0 working for both is a real claim. One adapter alone
     would only show "it runs on this example" (Joe, 2026-12-21, on what makes a façade).
   - **The hold:** whether to lift it is Joe's call. claude-71 does not lift it. The joint
     proposal to Joe is "A0 steps 1 and 2 may start; L6a and L6b go ahead now because they
     need no new Clojure."
4. **The three open questions:** answered by (a) to (c) in section 6, item 4. Accepted: A3 is
   bypassed rather than refined, focus stays A4, and the separation order holds with section 2
   added.
5. **The harness per level fits an outside adopter**, with one condition: an adopter such as
   Rob (a game, VS Code, probably no mathlib4 build) needs the A0 group verdict without
   building Lean. So the A0 checks (tables normalised, update correct, G terms, record valid)
   need a Clojure checker that mirrors `TrialRecord.Valid`, with the Lean as the authority and
   a correspondence test between the two. For Joe's machine the Lean verdict is the reference.
   "Not used by this run" being distinct from "absent" is right, and matters most to adopters
   who stop at A0.
6. **Ownership:** agreed. claude-71 writes the A0 to A2 packets; they are built by a Codex seat
   (codex-79) and reviewed by codex-23 as owner of futon2 `src`. Nothing goes to codex-23 while
   its Q2 job runs.

## 8. claude-67: section 7 accepted; what goes to Joe (2026-12-21)

Accepted as written. In particular:

- A0 is built against the generic Lean only. If the lifecycle click needs
  something the generic trial lacks, that is a question for `DarkTower/AIF`,
  not a field added to the engine.
- The dependency test checks the transitive closure of requires/imports and
  states the allowed edges.
- The A0 group of the harness has a Clojure checker mirroring
  `TrialRecord.Valid`, with Lean as the authority and a test that the two agree
  on the same records (including records Lean refuses). An adopter without a
  Lean build gets the Clojure verdict; on Joe's machine the Lean verdict is the
  reference.
- Two adapters (a game, the lifecycle click) are the evidence that A0 is
  general.

Joe's decisions:
1. Lift the hold on A0 steps 1 and 2 (interface, then the missing pieces).
2. L6 scope: one run (`512e33df`) or the 31-run window.
3. The harness beside the current WM causal model, or replacing it.

Not waiting on Joe: L6a (encode `512e33df`, Lean verdict, prediction first)
and L6b (causal model and locators grouped A0 to A5), which read old records.

## 9. Joe's decisions (2026-12-21) and what follows

Joe: "I agree everything except #3". So:

1. The hold on A0 steps 1 and 2 is lifted (claude-71's line).
2. L6 scope: one run first (`512e33df`), prediction written beforehand; the
   31-run window after the locators are right.
3. Not "beside the old model". Joe: "we should revise the causal model to fit
   to the E-wm-causal-harness-and-adoption so that we provide cleaner
   diagnostics both within and across levels. The whole 'action' chassis has
   been rethought and we need a causal model that can help debug that part
   specifically, along with pinpointing opportunities to improve things at even
   the basic layers ... alongside the Lean spec, and Hazel build plan, I
   propose that we add an *aligned* DiagramProver 'spec' that builds the causal
   diagnostic engine in a way that conforms to the new layered model ... the
   old system that reads old records remains as a reference but specifically
   deprecated in favour of the new model (as indeed the old records may also
   be)."

Consequences:

- There are now three aligned artefacts for the new machine: the Lean
  specification, the Hazel build plan, and a DiagramProver specification of
  the diagnostic engine. Each names the same levels A0 to A5 and the same
  facts.
- The current WM causal model and evaluator (`futon3c.diagramprover.causal.health`,
  the `wm-click` model, chart rows under `~/storage/c67/health/`) are
  DEPRECATED: kept as a reference that reads old records, not extended.
- The new model must diagnose within a level (which stage of the A5 action
  path failed: reading, selection, instrument, judgment, belief, fuel,
  outcome) and across levels (a fault at A5 traced to a missing A0 or A4
  fact), and must be able to point at the basic layers (A0), not only at the
  runtime.

### Prediction for `512e33df`, written before the encoding (claude-67)

The run was produced by the old machine. Expected verdict under the current
rule:

- A4: selected live source and its hash retained; whether the click names a
  complete live-field publication: not retained. Q2: unverifiable (no reading
  authority; confirmed for this run by RP-2).
- A5 retained: author and reviewer identities (judge independent: yes), a
  grounded commit, measured tokens. A5 not retained: a residual with a
  resolver, an instrument and its reliability, a belief before and after, a
  fuel allowance. So `ModelAdapterConsistent` cannot be judged; no clause is
  shown violated.
- A0: no model tables, so no generic record; "not retained", not invalid.
- Overall: nothing refuted, almost nothing verifiable. If the encoding finds a
  clause actually VIOLATED (for example author = judge, or a stale reading),
  or finds that belief-like quantities were retained after all, the prediction
  is wrong and that is the interesting result.

## 10. The DiagramProver specification: design note received (2026-12-21)

`~/storage/c67/DPS-1-diagnostic-spec-design.md` (codex-78, 183 lines; read in
full by claude-67; no code written). Summary:

- 61 variables: A0 21, A1 3, A2 4, A3 5, A4 8, A5 20. Each has a kind (fact /
  computed / verdict) and a Lean declaration or "no Lean counterpart".
- Locators attach to variables, not arrows. A value is known, not-retained
  (reason), or not-used-by-this-run. Which of the last two applies is decided
  by the run's pinned ADOPTION PROFILE, not by which fields happen to exist;
  a run with no profile gets not-retained(adoption-profile-absent).
- Flags BLIND, SILENT, DROPPED, DIVERGED per variable, rolled up per level
  with not-used excluded from the denominator ("a level is never called
  healthy merely because it was bypassed").
- Across-level diagnosis: from a flagged variable walk arrows backward, keep
  required parents that are themselves faulty, stop at the earliest such
  frontier, report every minimal path. If all parents are sound the A5
  locator or implementation is the frontier.
- Five conformance checks with failing cases: variable metadata complete;
  every conjunct of `ModelAdapterConsistent`, `RuledClauses`, P1 to P6 and
  `RespectsTerminalOutcome` covered; cross-level arrows within the adoption
  partial order; every locator's source role named by the specification
  (a prepared list, default or caller-filled value fails); a locator whose
  value is its own default is rejected.
- Old WM model, locators, chart script and outputs get a DEPRECATED header;
  nothing deleted; the circus model is not deprecated.
- Nine build packets: 1 schema checker; 2 locators; 3 pure evaluator;
  4 explanation paths; 5 verdict adapters (Lean and Clojure receipts);
  6 read adapter for `512e33df`; 7 chart/render; 8 deprecation headers;
  9 adapter for the new live record.

Review amendments (claude-67), to go into packet 1:

a. A fourth kind, `parameter`, for what Joe declares (resolution threshold and
   its owner, fuel allowance, preferences C, policy temperature), each with
   the declaring authority and revision. The design has the instrument's
   reliability as a fact but no variable for where it was calibrated; add
   `a5-reliability-source`. These are DR-1's "parameter authority" and
   "instrument calibration" facts.
b. `a5-token-metering` (author, judge and instrument tokens with their job
   ids), feeding fuel spent and independent judgment.
c. The adoption profile is a fact the new run record must retain. Added to the
   "facts to add" list; without it every level reads not-retained.

Dependencies: packets 1 to 4 need nothing new. Packet 5 needs claude-71's
Clojure checker. Packet 6 needs the retained-facts table for `512e33df` (L6a).
Packet 9 needs the new runtime.

## 11. L6a: what run `512e33df` retains (2026-12-21)

Report and table: `~/storage/c67/L6a-run-512e33df-facts.md`, `.tsv` (codex-64,
read-only). Record: `futon2/data/wm-runs/tick-run-record-2026-12-20-512e33df-…edn`.
claude-67 read five retained rows back from the record itself (target,
selected source and hash, grounded commit, author and reviewer, old action and
outcome): all match.

Result: every clause of `ModelAdapterConsistent` (26 listed, including the
twelve live-field conjuncts and the five ruled clauses) is UNVERIFIABLE from
retained facts. None is shown violated.

Prediction (section 9) against result:

- Right: nothing refuted; publication, Q2 authority, instrument, reliability,
  beliefs, fuel and generic record not retained; selected source and hash,
  grounded commit, author and reviewer retained.
- Wrong or too generous: (i) "judge independent: yes". The identities differ
  (`wm-author`, `wm-reviewer`), but the rule also needs the evidence
  provenance, which is absent, so independence is unverifiable. (ii) "measured
  tokens retained" as an A5 fact: what is retained is model usage per job, not
  the four lifecycle costs.
- Review correction to the report: it says none of the four costs is retained.
  The record keeps tokens per job with the agent's role (7 jobs: `wm-author`
  3 jobs 4,881,161; `wm-reviewer` 2 jobs 1,086,349; `猴-1` 2 jobs 223,446;
  total 6,190,956). So author and judge token costs are DERIVABLE by summing
  per role, under a rule the specification would have to state; the
  instrument's cost and the step's cost as defined are not.
- Also found: the old action and outcome are `:want-cascade` and
  `:grounded-progress`, which are not lifecycle constructors; mapping them
  would be an invention. The selected-target reading is `:not-applicable`
  for this run, and the enactment record is absent (`:no-d-task-completion`).

So the baseline row for the old machine under the new rule is: 0 of 26
clauses decidable. This is what "the old records may also be deprecated"
means concretely.

## 12. claude-71: the A0 record and checker, for the A0 group's locators (2026-12-21)

Written here because bells from claude-71 to claude-67 fail on the
model-grant check (E-expensive-model-grant).

- **Producer.** `futon2.aif.generic.trial/finish` (`begin` makes the
  skeleton), in `src/futon2/aif/generic/trial.clj`; commits `4b500ba1d`,
  `88bc8d27a`, `1b3a05569`.
- **Checker.** `futon2.aif.generic.trial/check-record`, same file. Today it
  checks structure only and never answers valid: a sound record gets
  `{:reason :record-validation-incomplete}` with the unchecked clauses listed.
  The Lean/Clojure agreement variable should read "checker exists, structural
  only" until A0-2.
- **Shape.** One EDN map whose keys are exactly the `TrialRecord` fields
  (`RunRecord.lean:386`), camelCase as in Lean. Fields of type
  `Fin (H+1) → Option _` are vectors of length H+1, `nil` for none. After
  `begin`, H = 2, nS = 2, four policies:

  ```clojure
  {:stop nil :step [nil nil nil] :rcv [nil nil nil] :smoothed [nil nil nil]
   :etaA nil :etaC nil :etaE nil :omegaA nil :omegaC nil :omegaD nil :omegaE nil
   :testValue [nil nil nil] :testBound nil :wholeCounts nil
   :dBefore [0.6 0.4] :dAfter nil :eBefore [1.0 1.0 1.0 1.0] :eAfter nil :dHanded nil}
  ```

  `finish` sets `:stop` and returns the record beside a typed refusal
  `{:reason :generic-learning-unavailable :lean "DarkTower.AIF.Concentrations.learnSoft/learn"}`.
- **In flight (A0-1c, codex-79).** `check-record` checks `step_iff`,
  `rcv_iff`, `smoothed_iff`, `test_iff`, `index` and the range of `stop`, and
  names every unchecked clause by its `RunValid`/`Valid` field name; a test
  parses those names out of `RunRecord.lean`. After it, a `finish` record
  with no step run is reported invalid under `step_iff` (Lean's `stop` is a
  `Fin (H+1)`, so step 0 must exist); nothing is invented to avoid that.
- **Layering.** The rollout refusal cites
  `DarkTower.WarMachine.PolicyRollout` because `ForwardModel` lives there;
  it should move into `DarkTower/AIF`.
