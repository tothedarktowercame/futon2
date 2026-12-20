# Plan: retire `resources/wm/cascade-sources`

Status: Step 1 inventory and removal plan. No source file or reader is removed
by this document. Joe ordered complete retirement on 2026-12-20; evidence and
rationale are in `holes/TN-wm-facade-live.md` and
`futon3/library/war-machine/facade-considered-harmful.flexiarg`.

## Invariant

The production click and its pre-click preview range over the current Giraffe
field and current mission/ticket/excursion bytes. They do not read a prepared
target list, a hand-authored target declaration, or a production successor to
such a list. Unit fixtures remain permissible only when named as fixtures and
unreachable from production.

## Current measured population

Measurement source: verified Giraffe input
`20261220T184202.656Z-8e932cff`.

- Items: **599**.
- Selectable by lifecycle (`:unstarted` or `:started`, with no hold): **394**
  (215 unstarted + 179 started).
- Current dry author-reach preview reaching outer selection: **0**. The live
  endpoint presently stops before selection because the Giraffe pin names
  `20261220T184202.656Z-8e932cff` while the serving environment reports newest
  verified run `20261220T192413.163Z-8e932cff`. This is a preselection pin
  refusal, not evidence about the selectable population.
- Of the five prepared targets, the current field contains two selectable
  items (`M-aif-policy-conditioned-eig`, `M-expressions-of-interest`) and one
  completed item (`M-f11-find-production-successor`). The other two are absent.
- Census of the 31 retained runs from 2026-12-15 through 2026-12-20: **0**
  selected any of the five prepared targets. Their names occur in run records
  because the directory was read on every construction.

Step 2 repeats the same census after removal, against the then-current verified
Giraffe run, and records: total items, selectable items, preview status,
selected target, and target provenance `:live-field`. A before/after comparison
must not claim selection equivalence while the before preview is pin-refused.

## What live targets borrow today

`scripts/futon2/report/war_machine.clj:6086-6097` loads the directory, then
`mission_hole_wants.clj:296-345` projects current mission documents into that
map. A normal mission contributes its current wants, universe and locators, but
is admitted only after borrowing the one common family schedule and scale from
the prepared files. Today that means:

- beta: `1`, through context `:WM` and `:beta-by-context`;
- preference/c-schedule: terminal placement, uniform elsewhere;
- lambda: `1`;
- mu: `0`;
- common horizon: `4`;
- construction bounds: currently the code fallback, unless a source supplies
  them;
- observation schedule: not copied to ordinary live targets, hence typed held;
- token initialization: not copied to ordinary live targets, hence absent;
- interpretations and hand-authored candidates: only for an overlapping
  prepared target; ordinary live targets rely on published retrieval and
  construction;
- wants, universe and locators: current mission HEAD wins after the merge;
- the repair-ticket file does **not** generate mission-derived targets. Outer
  selection supplies exactly one live-field task and inner construction is
  restricted to it (`war_machine.clj:6120-6124`). The repair file supplies
  data only if that exact ticket is selected.

Deleting the directory without replacing the borrowed family values makes
`merge-into-sources` add no live mission rows and subsequently causes missing
universe/want/beta refusals. Step 2 must expose those missing live authorities,
not copy the September constants into a new file.

## Reader inventory and disposition

### Production selection and construction

| Reader | Current read | Step 2 disposition |
|---|---|---|
| `scripts/futon2/report/war_machine.clj:51,6086-6161` | Loads all files; merges live missions/tickets; passes facts, wants, locators, interpretations, candidates, beta, schedules/scales, horizon, token initialization and source provenance into construction. Preview uses this same production selector. | **REPLACE FROM LIVE FIELD.** Start from mission/ticket/excursion projections and published interpretation receipts. Remove `:cascade-sources-dir`, `:declared-files`, and `:declared-targets`. Values not present in the live record remain typed absent. |
| `mission_hole_wants.clj:267-345` | Adopts common schedule/scales from declared targets before adding live mission/ticket rows. | **REPLACE FROM LIVE FIELD / TYPED ABSENCE.** Always project current mission wants, universe and locators. Read family parameters only from a named live-field policy record if one exists; otherwise carry typed absence to construction. Never suppress the live target because a prepared family parameter is missing. |
| `cascade_problems.clj:78-89,127-208,235-348` | Consumes the merged universe, wants, locators, interpretations, candidates, beta, c-schedule, λ/μ, observation schedule and token initialization. | **REPLACE FROM LIVE FIELD** for wants/universe/locators; **REPLACE FROM PUBLISHED LIVE INTERPRETATIONS** for patterns/candidates; **TYPED ABSENCE** for beta/schedule/scales/observation schedule/token initialization until a current live record supplies them. A missing value must be named, not defaulted from retired constants. |
| `wm/construction_inputs.clj:143-176` | Attributes a supplied construction budget and horizon to `:cascade-sources`; otherwise computes bounds/horizon. | **REMOVE** the `:cascade-sources` authority. Use a current live policy record when present; otherwise retain the existing computed horizon with `:computed` authority and typed absence/default provenance for bounds pending a ruling. |
| `candidate_derivations.clj:38-47,59-115,128-175` | Uses `:files` to label candidate source SHA and construction as declared-file/hand-admitted. Historical acceptance has already been removed from the live slot. | **REPLACE FROM LIVE FIELD.** Candidate source is the pinned current mission head plus published interpretation/construction receipts. If no such receipt exists, use typed absence; never `:hand-admitted`. |
| `wm/cascade_decision.clj` | Documentation/types refer to cascade-source target ids. | **REMOVE/REWORD** to selected live target identity. |
| `construction_moves.clj` | Documentation names the namespace but does not read it. | **REMOVE/REWORD** only. |

### Preview, enactment, wants and close

| Reader | Current read | Step 2 disposition |
|---|---|---|
| `full_loop_runtime.clj:98-139` | Preview reads target acceptance declarations and file presence for a diagnostic block. | **REMOVE.** Preview reports live target provenance and live want-source status instead. No historical declaration census. |
| `full_loop_runner.clj:1716,12742` | Binds and retains declaration-read occurrences. | **REMOVE** from live run state. Replace with pinned live-field and mission-source reads already carried by selection/run records. |
| `full_loop_runner.clj:5579-5625` | Previously rendered prepared locators as author criteria. | Acceptance authority was removed in `1e8a299af`; **KEEP LIVE REPLACEMENT** using selected action `:observation-locators`, then remove stale comments/requires. |
| `full_loop_runner.clj:5740-5752,6178-6185,11539-11547` | Reads prepared acceptance rows for diagnostics at author census, prompt, and pre-author. | **REMOVE.** Do not replace with a new gate. Record live want-source/locator availability already derived from the selected mission. |
| `full_loop_runner.clj:5920-5943,10025-10040` | Previously used prepared locators/acceptance in grounded close. | Acceptance fallback was removed in `1e8a299af`; **KEEP LIVE REPLACEMENT** using selected action locators and action-carried evidence only. |
| `declared_effect_record.clj:67-112` | Independently scans the directory to find a target declaration, then pins it. | **REPLACE FROM LIVE FIELD.** Resolve the selected target's pinned mission/ticket/excursion source from the selection record. If the selected effect is not stated there, record typed absence. |
| `d_predecessor_task_authority.clj:16,146,323` | Calls the namespace's observation-schedule validator on predecessor declarations. | **MOVE GENERIC VALIDATOR** to a live-policy/schema namespace; selected live action supplies the schedule, otherwise typed absence. |
| `learning_trial.clj:6,123` and `kernel_example.clj:6,98` | Reuse the same observation-schedule parser/check. | **MOVE GENERIC VALIDATOR**; inputs must be retained live records or named fixtures. No production directory read. |

### Scripts and ancillary paths

| Reader | Current read | Step 2 disposition |
|---|---|---|
| `target_field.clj:47,480` | Read-only field CLI loads prepared sources into target-field options. | **REPLACE FROM LIVE FIELD.** Field rows come only from current mission/ticket/excursion scans and current published readings. |
| `flight_driver.clj:38,351` | Default flight loader reads prepared sources. | **REPLACE FROM LIVE FIELD** using the same field/source builder as production selection. Fixtures may inject fixture sources explicitly. |
| `cascade_proposals.clj` | Comments and proposal assembly assume the problem came from `load-declared`; proposals themselves do not populate executable declarations. | **REWORD/REPLACE INPUT CONTRACT** to a live constructed problem. Proposal records remain proposals, never target authority. |
| `open_cascade_relatedness_sut.clj:8,23` and `want_interpretation.clj:25,295` | Use `canonical-pattern-id`, a generic spelling helper housed in the declaration loader. | **MOVE GENERIC HELPER** to a neutral pattern-id namespace. |
| `load_identity.clj` and `wm_var_surface_inventory.clj` | Inventory/register the declaration namespace as click-path source. | **REMOVE ENTRY** after all live readers are gone. |
| `declared_effect_record.clj:67-75` | Resolves the directory independently rather than through `load-declared`. | Covered above; **REMOVE DIRECTORY RESOLUTION**. |
| `cascade_sources.clj` | Loader, validators, observation checks, interpretation receipt binding, family parameter assembly, acceptance helpers. | **REMOVE production namespace** after generic helpers move. If archival parsing is retained at all, put it under test/tooling and make it unreachable from click/preview composition. |

`construction_moves.clj`, `wm/cascade_decision.clj`, and comments in
`cascade_proposals.clj` are not data readers, but are included so the retired
model does not survive in production documentation.

## Tests

### Delete with the retired production format

- `cascade_sources_test.clj`
- `cascade_sources_spelling_test.clj`
- `eoi_declaration_test.clj`
- canonical prepared-target portions of `click2_replay_fixture_test.clj`
- `test/fixtures/click2-replay/{M-aif-policy-conditioned-eig,
  M-f11-find-production-successor,M-wm-08-external-f2,
  T-repair-occ-444…}.edn` and their source manifest

Archival history, if required, belongs in documentation/history, not a
production test resource reachable by source composition.

### Rewrite against named live-field fixtures

Use explicit fixtures named `test/fixtures/live-field/` containing a pinned
Giraffe item row, pinned current mission bytes, and published interpretation
receipts. They are unit fixtures and never become a production fallback.

- `war_machine_construction_test.clj`
- `outer_consumption_test.clj`
- `abstention_record_test.clj`
- `class_observation_scoring_test.clj`
- `preference_family_test.clj`
- `declared_preference_scales_test.clj`
- `theta_consumption_test.clj`
- `token_observation_initialization_test.clj`
- `enacted_step_test.clj`, `enacted_step_dispatch_test.clj`
- `runner_acceptance_criterion_test.clj`
- `candidate_derivations_test.clj`
- `witness_reference_test.clj`
- `run_ending_failure_close_classification_test.clj`
- `cascade_proposals_withhold_test.clj`
- `self_documenting_stack_redecision_replay_test.clj`

Tests of generic schedule validation and canonical pattern-id spelling move
with those helpers and use synthetic, explicitly named unit fixtures.

## Standing prohibition test

Add `live_field_no_prepared_sources_test.clj` with two independent checks:

1. Instrument filesystem/resource reads, invoke both the production selection
   entrypoint and the inert pre-click preview, and fail if either reads a path
   under `resources/wm/cascade-sources`, any configured replacement directory,
   or a file whose schema is `:wm/cascade-source-v1`.
2. Static composition census: fail if any production namespace under `src/`
   or `scripts/futon2/report/war_machine.clj` requires
   `futon2.aif.cascade-sources`, contains the retired resource path/schema, or
   accepts a target-list/source-directory option. Test namespaces and named
   fixture paths are excluded explicitly.

The dynamic check prevents indirection from defeating the grep; the static
check prevents a dormant reader from waiting for a future branch. A negative
control temporarily injects a prepared-source read and must make each check
fail.

## Acceptance and wants after retirement

There is no cascade-source acceptance gate. As loaded at `9576e3eaf` and
`1e8a299af`, those files refuse nothing, pre-type nothing, and cannot bar
`:reached`; Step 2 removes even their diagnostic reads.

The current live-mission accounting rule remains unchanged:

1. one outcome row for every selected want derived from current mission bytes;
2. its checkbox/locator is observed at the grounded implementing revision;
3. `:reached` additionally requires a demo receipt at that same revision;
4. checkbox without the same-revision demo is `:checkbox-only`, not reached;
5. an untouched checkbox is untouched; an author may report a real,
   source-pinned blocker.

This rule can establish that a stated checkbox changed and that the grounded
revision demonstrated something at the same SHA. It cannot decide that human
mission prose is the right acceptance criterion, that a checkbox fully captures
the mission owner's intent, or that a demo command is semantically sufficient.
No new acceptance rule is introduced here. Those are specification questions
to settle from the survey of the 599 live items.

## Step 2 order

1. Land/move generic helpers and live source-map construction.
2. Carry typed absences for unsupplied live family parameters; do not copy old
   constants.
3. Rewrite candidate provenance and downstream readers.
4. Remove all production namespace/path/schema references.
5. `git rm` the five source files and the obsolete loader.
6. Rewrite/delete tests and land the standing prohibition test with negative
   controls.
7. Run touched suites, lint and paren checks; reload only while no click is
   live.
8. Run the inert preview and retain its receipt plus before/after store digests.
9. Repeat the 599/selectable/preview census against the then-current live field.

No click is authorized by this plan.

## Test disposition after removal (2026-12-20)

The named fixture used by rewritten tests is a current mission document plus
the outer makeup record, projected through `live-cascade-source-map`.  A copy
of the retired declared-target EDN is not a live-shaped fixture.

| Test namespace | Disposition | Reason / replacement |
|---|---|---|
| `report.eig-source-remaining-test` | DELETE | Tested one retired declaration end-to-end; the live machine no longer admits that authority. |
| `aif.click2-replay-fixture-test` | DELETE | Replayed the retired five-target declaration manifest. |
| `aif.witness-reference-test` | DELETE | Checked witness references embedded in retired declarations. |
| `aif.preference-family-test` | DELETE | Read preference families from declared files; makeup is now the authority. |
| `aif.eoi-declaration-test` | DELETE | Tested the retired EoI declaration file. |
| `aif.cascade-sources-spelling-test` | DELETE | Tested spelling in the retired source schema. |
| `aif.declared-preference-scales-test` | DELETE | Tested scales declared by retired files; live makeup carries the declared constants and residual. |
| `aif.cascade-sources-test` | DELETE | Unit-tested the retired production loader; archival loader coverage is test-only. |
| `aif.declaration-reads-test` | DELETE | Tested byte snapshots, collision ordering, and absence states for the retired declaration-file scanner; the live-field path records that scanner as not applicable. |
| `report.preference-schedule-decision-test` | DELETE | Its subject is the schedule carried by the retired F11 declaration. |
| `aif.self-documenting-stack-redecision-replay-test` | DELETE | Replays declaration-derived candidates rather than a live mission projection. |
| `report.cascade-habit-accumulation-test` | REWRITE | Habit accumulation remains live behavior; use a live mission+makeup projection fixture. |
| `report.war-machine-construction-test` | REWRITE | Construction remains live behavior; use production projection and constructor. |
| `aif.cascade-proposals-test` | REWRITE | Proposal enrichment remains, but cannot introduce a target outside the selected live mission. |
| `aif.abstention-record-test` | REWRITE | Abstention records remain; construct an unanswerable live mission fixture. |
| `aif.theta-consumption-test` | REWRITE | Theta consumption remains; source the target and wants from a live mission projection. |
| `aif.class-observation-scoring-test` | REWRITE | Class scoring remains; replace declaration setup with a live mission projection. |
| `aif.registry-orthogonality-test` | DELETE | Its assertions exercise the retired loader and declaration-read recording, not live registry projection. |
| `aif.accepted-increment-test` | REWRITE | Increment admission remains; bind it to a live candidate. |
| `aif.runner-acceptance-criterion-test` | DELETE | Its four criteria are locators read from the retired repair declaration; current want accounting has separate live-field coverage. |
| `aif.cascade-proposals-withhold-test` | DELETE | Its subject is the declared-source/sourceless distinction; live selection has no declared-source class. |
| `aif.d-predecessor-task-authority-test` | REWRITE | D-predecessor authority remains; use live mission bytes and outer makeup. |
| `aif.enacted-step-test` | REWRITE | Enactment remains; use a live selected candidate fixture. |
| `aif.enacted-step-dispatch-test` | REWRITE | Dispatch remains; use a live selected candidate fixture. |
| `aif.token-observation-initialization-test` | EXPECTED-GAP | Live projection reports token initialisation held/absent; assert that typed absence until a live authority exists. |
| `aif.observation-label-wire-test` | REWRITE | Observation label wiring remains; construct labels from live wants. |
| `aif.interpretation-construction-test` | EXPECTED-GAP | Live candidates currently type missing interpretation/construction receipts when they are not carried; assert those reasons, do not synthesize receipts. |
| `aif.candidate-derivations-test` | EXPECTED-GAP | Provenance now exposes missing live revision/content and receipt pins explicitly; tests must assert those typed reasons until carriers land. |

`live-field-only-test`, `mission-hole-wants-test`, and
`preclick-author-reach-test` are already rewritten against named live-shaped
fixtures.  The DELETE rows remove only tests whose subject was the retired
authority.  REWRITE and EXPECTED-GAP rows must be green before this retirement
is considered test-complete.
