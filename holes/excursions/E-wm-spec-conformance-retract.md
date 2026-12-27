# E-wm-spec-conformance-retract — what the War Machine no longer needs

Opened 2026-12-21 by claude-67 at Joe's direction: "How the machine relates to
data needs to be part of the spec and anything that is NOT needed should go
into E-wm-spec-conformance-retract for cleanup."

## Purpose

The specification being written in `E-wm-lifecycle-breadcrumbs.md` (Lean:
mathlib4 `DarkTower/WarMachine/Lifecycle*.lean`, `LiveField.lean`) is to say
which data the machine reads and writes. This file lists everything the
running machine or its repository carries that the specification does NOT
name, so it can be removed. An item enters here with: where it is, who reads
it (file:line), what the specification uses in its place or "nothing", and its
disposition (remove / keep as history / needs Joe).

Rule: nothing is removed on the strength of this list alone. Each removal is a
packet to the owner (futon2 `src` and `scripts`: codex-23), reviewed, with the
reader list checked at the time. A removal that leaves a reader is the façade
pattern in reverse.

## What the specification names today (2026-12-21)

- The live-field publication and the click's selected source
  (`LiveField.ClickRecord`, `RunsAgainstLiveField`).
- The mission reading, pinned by source and content hash.
- The lifecycle click facts: state before and after, action, observation with
  instrument, judge and evidence provenance, outcome, fuel and token costs,
  grounded commit.
- The generic run record and, for the count slice, its count tables.

Joe, 2026-12-21: the click record "may replace other evidence/data sources".

## Already retired

| Item | When | Note |
|---|---|---|
| `resources/wm/cascade-sources/` | 2026-12-20 | hand-declared targets; `holes/TN-wm-facade-live.md` |
| mathlib4 `SelectedWantCarrier.lean` | 2026-12-21 | no reader; `8652cc38e0` |
| old lifecycle instance predicates | 2026-12-21 | mathlib4 `0c0e159563`, `c92b9dc5e7` |
| `resources/wm/standing-authority/evidence/2a2a1488…fb73d8cf` | 2026-12-21 (Joe) | removed from Git by Joe: too large, thought outdated |

## Candidates, not yet classified

`resources/wm/` holds about 35 entries (482 MB, nearly all in
`standing-authority/`). None has been read against the specification yet. The
inventory of readers is discovery DR-1 (codex-23); its table is appended here.

## DR-1 inventory (codex-23, 2026-12-21; dispositions are PROPOSED, none acted on)

Source: `~/storage/c67/DR-1-wm-data-inventory.md` and `.tsv` (72 rows). Classes: N named by the
specification; R to be replaced by click record or lifecycle facts; P parameter or authority Joe
declares; U no production reader found; ? live reader with no specified replacement.
Totals: N 12, R 30, P 17, U 7, ? 6. claude-67 re-grepped the U rows: see notes below the table.

| Class | Source | Production readers | Replacement or reason |
|---|---|---|---|
| U | `resources/wm/admission-ledgers` | none | no production reader |
| U | `resources/wm/cascade-order-ambiguity-sample-v1.edn` | none | no production reader |
| U | `resources/wm/cascade-three-relations-sample-v1.edn` | none | no production reader |
| U | `resources/wm/injuries` | none | no production reader |
| U | `resources/wm/peripheral-recognition-sensitivity-sample-v1.edn` | none | no production reader |
| U | `resources/wm/retained-injury-disposition.edn` | none | no production reader |
| U | `resources/wm/ticket-queue.edn` | ticket_queue.clj:40-49; finding_ticket.clj:39 | live queue is data/wm-ticket-queue/queue.edn; remove fallback after migration |
| ? | `Hazel demo and reading store` | wm_qualified_click.sh:10; concern/operator-focus readers retain manifests; alignment scripts | Breadcrumb storage is proposed but no single canonical Hazel lifecycle store exists yet |
| ? | `data/wm-meta-injuries-live-2026-10-22` | meta_injury_store.clj:24-55 | legacy repair authority not named by lifecycle spec |
| ? | `data/wm-ticket-readiness + wm-ticket-queue` | full_loop_runner.clj:3737; runtime.clj:478; ticket_queue.clj:43 | tickets need same live-source/lifecycle contract |
| ? | `futon1b /api/alpha/graph/inhabited` | substrate.clj:94-101 | graph membership needed by current model but absent from lifecycle spec |
| ? | `resources/wm/kernel-example-domain.edn` | kernel_example.clj:17 | live reader exists but relation to lifecycle model unsettled |
| ? | `resources/wm/standing-authority` | standing_authority.clj:29-115; full_loop_runtime.clj:29; meta_injury_store.clj:10-55; meta_self_heal_production.clj:16 | legacy medic authority not named by lifecycle spec; live verifier still consumes it |
| P | `resources/wm/action-scales.edn` | wm/action_scale.clj:28-56 | declared action-scale parameter |
| P | `resources/wm/approved-algorithms.edn` | meta_field_observation.clj:19,57-82 | algorithm authority |
| P | `resources/wm/attempt-learning-contract-v2.edn` | attempt_learning.clj:13,36-70 | learning contract authority |
| P | `resources/wm/attempt-learning-contract-v3.edn` | attempt_learning.clj:14,36-70 | learning contract authority |
| P | `resources/wm/attempt-learning-contract.edn` | attempt_learning.clj:12,36-70 | learning contract authority |
| P | `resources/wm/cohort-contracts.edn` | full_loop_cohort.clj:147 | cohort retention contract |
| P | `resources/wm/focus` | focus_receipt.clj:19; area_focus.clj:11,165-168; operator_focus.clj:356-420 | area vocabulary and reading instrument; selection itself belongs in ClickRecord |
| P | `resources/wm/harm-rules.edn` | harm_rules.clj:12-55 | operator-declared harm authority |
| P | `resources/wm/learning-trial-prior.edn` | learning_trial.clj:12; parameter_novelty.clj:72 | declared prior/count initialization |
| P | `resources/wm/observation-contract.edn` | wm/cascade_decision.clj:52; observation_checks.clj:1-40; observation_rates.clj:110 | instrument/observation vocabulary and reliability authority |
| P | `resources/wm/outer-abstention-altitude.edn` | selection_cascade.clj:24-53 | selection threshold/allowance |
| P | `resources/wm/outer-admission.edn` | outer_observation.clj:33-55 | admission rule authority pending spec decision |
| P | `resources/wm/outer-learning-authority.edn` | outer_learning_manifest.clj:1-80 | learning authority |
| P | `resources/wm/preference-authorizations.edn` | preference_registry.clj:8-45; outcome_modality_seeds.clj:23 | operator-declared preferences |
| P | `resources/wm/reading-policy-class-f-v1.edn` | reading_policy_class_free_energy.clj:34-73 | policy-class F parameter |
| P | `resources/wm/repair-evaluator-admissions.edn` | repair_evaluators.clj:83-115 | evaluator authority |
| P | `resources/wm/self-heal-runtime.edn` | full_loop_runtime.clj:216-233; wm_runtime_preflight.clj:7-30 | operator capability switch/limits |
| R | `Agency :7070 agents/invoke/jobs/park/click routes` | full_loop_runner.clj:149,330-359; d_predecessor_task_authority.clj:416; qualified-click.sh:30-115 | judge/author identity, action, observation, costs, outcome in ClickRecord |
| R | `data/wm-artifact-reads` | artifact_read_observation.clj:12 | ResidualObservation with instrument/provenance |
| R | `data/wm-cascade-continuation-*` | full_loop_runtime.clj:172-174 | LifecycleOutcome and Breadcrumb |
| R | `data/wm-cascade-proposals` | cascade_proposals.clj:17 | considered action / selected action facts |
| R | `data/wm-d-task-enactment` | d_predecessor_task_authority.clj:29 | EnactmentEvidence and groundedCommit |
| R | `data/wm-executable-cascades + wm-execution-journals` | wm/cascade_decision.clj:1539-1541 | LifecycleAction, enactment and observation facts |
| R | `data/wm-full-loop` | full_loop_cohort.clj:28 | ClickRecord/lifecycle facts and retained job lineage |
| R | `data/wm-interpretations` | want_interpretation.clj:363; full_loop_enactment.clj:10 | MissionReading and residual account |
| R | `data/wm-observation-labels` | full_loop_runner.clj:401 | ResidualObservation instrument/value |
| R | `data/wm-pattern-graph-diffs` | full_loop_runtime.clj:77 | lifecycle before/after state and breadcrumb |
| R | `data/wm-policy-satisfaction` | policy_satisfaction.clj:9 | ResidualObservation/Judgment |
| R | `data/wm-prose-hole-admissions` | prose_hole_admission.clj:21-22 | MissionReading/residual account; no pre-admitted roster under new design |
| R | `data/wm-rationale` | selection_rationale.clj:65 | selected LifecycleAction / model explanation |
| R | `data/wm-repair-obligations` | finding_ticket.clj:17; repair_obligation.clj:30 | Residual and resolver/operator return |
| R | `data/wm-trace` | trace.clj:67; lane_futility.clj:23-24; selection_authoring_coupling.clj:16 | ClickRecord and generic run record |
| R | `data/wm-tripwires` | tripwire.clj:33-40; tripwire_calibration.clj:18 | LifecycleOutcome/observation plus calibration facts |
| R | `resources/wm/concern` | concern_reading.clj:18-19,64-174 | MissionReading/residual account and instrument |
| R | `resources/wm/eig` | held_out_observations.clj:41,200-298; held_out_calibration.clj:375-377 | Lifecycle count tables / observation reliability |
| R | `resources/wm/handoff-sites.edn` | handoff_site_index.clj:8-35 | ClickRecord boundary/outcome facts |
| R | `resources/wm/reading-precision-beta` | full_loop_runtime.clj:169-170 | Lifecycle count/prior record or retire if no current consumer beyond campaign pin |
| R | `resources/wm/rechecks` | repair_recheck.clj:1-90 | ResidualObservation/judgment evidence |
| R | `resources/wm/recruitment` | want_recruitment_reading.clj:15-16,364-451 | MissionReading instrument; old checkbox-want projection is superseded |
| R | `resources/wm/refusal-sites.edn` | refusal_site_index.clj:7,27-45 | ClickRecord typed outcome / operator return |
| R | `resources/wm/route-attestation-v1.edn` | increment_attestation.clj:23,172-220 | grounded-commit/instrument provenance in LifecycleClickFacts |
| R | `resources/wm/run-ending-classification-v1.edn` | run_ending_classification.clj:13-45 | LifecycleOutcome |
| R | `resources/wm/terminal-kind-classification.edn` | terminal_kind_classification.clj:6-35; refusal_site_index.clj:8 | LifecycleOutcome / operator return reason |
| R | `~/storage/wm-evidence-ledger` | wm_qualified_click.sh:11,100-130 | ClickRecord/certificate receipt |
| R | `~/storage/wm-occurrence-squares` | occurrence_square_registry.clj:12 | LifecycleAction/cascade construction facts |
| R | `~/storage/wm-proposals + wm-because-index` | full_loop_runner.clj:3348-3413 | considered actions and reading provenance |
| R | `~/storage/wm-target-reading-requests` | selected_target_reading.clj:24-25 | MissionReading instrument request/receipt |
| N | `data/wm-habit` | cascade_habit_store.clj:18 | prior/count tables |
| N | `data/wm-learning` | outer_state.clj:23-24; outer_learning_manifest.clj:13; task_a_replay.clj:2 | count tables, priors, fuel/state carry |
| N | `data/wm-learning-trials` | learning_trial_ledger.clj:18 | generic RunRecord/count tables |
| N | `data/wm-pattern-feedback` | cascade_feedback.clj:22 | count tables / policy outcome learning |
| N | `data/wm-runs` | full_loop_runner.clj:176-185,3412; runtime.clj:1803,2432; telemetry.clj:229; tripwire.clj:1380 | generic run record plus ClickRecord/LifecycleClickFacts |
| N | `futon1b /api/alpha/entities and /entity/:id` | substrate.clj:103-130; mission_registry.clj:702-716 | live source records |
| N | `futon1b /api/alpha/entities?type=mission` | mission_registry.clj:692-725 via substrate.clj:103-122 | Live field mission population and SourcePin |
| N | `futon1b /api/alpha/evidence` | operator_focus.clj:223-292 | operator observation and focus input |
| N | `futon1b /api/alpha/hyperedges?type=wm/pattern-trial` | pattern_trial_read.clj:51-90 | generic RunRecord/count learning |
| N | `~/storage/giraffe (via ~/code/storage/giraffe)` | full_loop_runtime.clj:213-215,1636-1716; selection_walkthrough.clj:87 | LiveFieldPublication and selected SourcePin |
| N | `~/storage/ppq-queues/prose-to-hole` | prose-hole adapter and admission tooling; lifecycle design cites record.v2.json | MissionReading/residual account pending direct click binding |
| N | `~/storage/wm-target-readings` | target_reading_registry.clj:17 | MissionReading source/hash/receipt |

Notes from review (claude-67):
- U rows `cascade-order-ambiguity-sample-v1.edn` and `cascade-three-relations-sample-v1.edn`: no reader in src, scripts or test by my grep.
- U rows `retained-injury-disposition.edn`, `admission-ledgers`, `injuries`, `peripheral-recognition-sensitivity-sample-v1.edn`: also no hit in src, scripts or test by my grep on the name (2026-12-21). A name grep does not see a path built at run time; the removal packet re-checks.
- `ticket-queue.edn` is marked U but has two production readers (an empty fallback that admits 0). It is a fallback to remove after migration, not an unread file.
- The removed standing-authority blob `2a2a1488…fb73d8cf` is still on this machine (gitignored), so nothing fails here; `policy.edn:1964,2037` still cites it, so a fresh clone refuses with `:evidence/missing` at `standing_authority.clj`. Standing authority as a whole is `?`: a live reader the specification does not name.

Facts the machine needs that the specification does not yet name (to ADD, not retire): data location
and retention; publication and transport authority (Giraffe verifier, futon1b query semantics);
parameter authority (who declares thresholds, fuel allowance, preferences, priors; with revision);
instrument calibration (where a reliability comes from and how it updates); agent/job provenance and
token metering; learning persistence (which click fields update which tables, idempotently); the
relation of tickets and injuries to the live field; the Hazel breadcrumb store.

Prepared inputs still gating or shaping behaviour (façade check): the nine-item prose-hole admission
ledger (can gate readings); `outer-admission.edn` (gates rows with undefined completion; admitted
count not retained); `focus/task-areas-v1.json` (focus vocabulary); allow-lists for algorithms and
repair evaluators; the empty ticket fallback.

## Fact to add: the reading authority (from RP-2 and RP-2b, 2026-12-21)

`Requirements` Q2 (mathlib4 `3e834a1a13`) compares three independently
produced things. For it to be verifiable a run must retain:

1. from the reader of the selected mission source, under
   `:selected-target-reading` with its `:target`: a `:reading-authority` of
   `:source-pin` (which source bytes), `:content-hash` (of those bytes) and
   `:receipt-hash` (of the reader's receipt);
2. from the constructor, on each construction entry: its citation of that same
   three-field authority;
3. from outer selection: the selected live source's hash (already retained at
   `[:outer/selection :selected-source :sha256]`).

State on 2026-12-21 over the five newest runs (`6bba2043`, `5003fddb`,
`0e16bfa3`, `512e33df`, `1a01fb13`): (1) 0 of 5; (2) 0 of 5; (3) 5 of 5. All
five carry a typed `:selected-target-reading`, and in none of the five is it
`:published`. Q2 is unverifiable for all five. The futon2 projection
(`7ad378471`, `3afcfc2a0`) reads each side from its own record and reports
"not recomputable" otherwise; it never copies one side into the other.

## Fact to add: the adoption profile (from DPS-1, 2026-12-21)

A run must retain which adoption levels it used (for example "A0 + A4 + A5
lifecycle", or all six). The diagnostic model needs it to tell "not used by
this run" from "not retained"; it must not be inferred from which fields are
present. See `E-wm-causal-harness-and-adoption.md` section 10.

## S1 survey of existing Clojure (read-only, futon2 b4acd2675, Lean 8e1feb1b27; 2026-12-27)

This merges the three S1 surveys without changing their dispositions. It remains
subject to the rule above: nothing is removed on this list alone; every RETRACT is
a later reviewed owner packet whose reader list is checked at that time.

| Namespace/function | File:line | Disposition | One-line reason | Readers (file:line) | Source |
|---|---|---|---|---|---|
| `action.clj` | `generic/src/futon2/aif/generic/action.clj:1` | KEEP | G reaches actions only through policy posterior; no mission objects. | none in `src`; tests only | S1a |
| `belief.clj` | `generic/src/futon2/aif/generic/belief.clj:1` | KEEP | Numeric recursion uses an integer bound, not token balance or lifecycle fuel. | `lifecycle_claim_update.clj:34-39,134-180` | S1a |
| `carry.clj` | `generic/src/futon2/aif/generic/carry.clj:1` | KEEP | Confirms `cAfter -> cBefore`; external record identity/hash remains A08/A12 work. | none in `src`; tests only | S1a |
| `efe.clj` | `generic/src/futon2/aif/generic/efe.clj:1` | KEEP | G is computed separately for each policy; no mission value or comparison. | none in `src`; tests only | S1a |
| `free_energy.clj` | `generic/src/futon2/aif/generic/free_energy.clj:1` | KEEP | Fuel is an enclosure/recursion numeric limit. | none in `src`; tests only | S1a |
| `logcert.clj` | `generic/src/futon2/aif/generic/logcert.clj:1` | KEEP | Fuel bounds series, bisection and certificate recursion. | none in `src`; tests only | S1a |
| `model/enumerate-policies` | `generic/src/futon2/aif/generic/model.clj:22` | DECISION | Decide whether this is downstream of incomplete cascade search or a forbidden precomputed policy set. | none in `src`; tests only | S1a |
| `model` remainder | `generic/src/futon2/aif/generic/model.clj:1` | KEEP | C is normalized from counts and fixed across one trial. | `lifecycle_observation_index.clj:4,19-42`; `lifecycle_lower_model_input.clj:12` | S1a |
| `posterior.clj` | `generic/src/futon2/aif/generic/posterior.clj:1` | KEEP | Every vector position is a policy; no mission comparison. | none in `src`; tests only | S1a |
| `precise_diagnostics.clj` | `generic/src/futon2/aif/generic/precise_diagnostics.clj:1` | KEEP | Absence of a production reader is not removal authority. | none in `src`; tests only | S1a |
| `precise_record.clj` | `generic/src/futon2/aif/generic/precise_record.clj:1` | KEEP | This is the aligned checker named by the ledger. | `lifecycle_precise_admission.clj:1-25,84-118` | S1a |
| `precision.clj` | `generic/src/futon2/aif/generic/precision.clj:1` | KEEP | Fuel bounds numerical certification/search, not tokens or construction. | none in `src`; tests only | S1a |
| `record_values.clj` | `generic/src/futon2/aif/generic/record_values.clj:1` | KEEP | F/G/E entries are policy indexed; no mission ranking. | none in `src`; tests only | S1a |
| `rollout_record.clj` | `generic/src/futon2/aif/generic/rollout_record.clj:1` | KEEP | Residuals are numerical errors, not lifecycle holes. | none in `src`; tests only | S1a |
| `run_record/stopping-statistic` | `generic/src/futon2/aif/generic/run_record.clj:43` | DECISION | Decide numeric trial stopping versus forbidden completion-in-advance. | none in `src`; tests only | S1a |
| `run_record` remainder | `generic/src/futon2/aif/generic/run_record.clj:1` | KEEP | Confirms learned C; residual fields are numeric check distances. | none in `src`; tests only | S1a |
| `shell/convert.clj` | `generic/src/futon2/aif/generic/shell/convert.clj:1` | KEEP | Explicit exact-ratio boundary; no silent core coercion. | none in `src`; tests only | S1a |
| `transcendental.clj` | `generic/src/futon2/aif/generic/transcendental.clj:1` | KEEP | Fuel controls enclosure recursion/precision. | none in `src`; tests only | S1a |
| `trial/stop-test-flow` | `generic/src/futon2/aif/generic/trial.clj:128-259` | DECISION | Numeric termination may stay but must not encode mission completion at IDENTIFY. | `lifecycle_lower_start.clj:3,14-47` | S1a |
| `trial` remainder | `generic/src/futon2/aif/generic/trial.clj:1` | KEEP | `:trial-complete` is temporal engine state; numeric step fuel stays. | `lifecycle_lower_start.clj:3,14-47`; `lifecycle_lower_model_input.clj:12` | S1a |
| `lifecycle-answer-ledger/fold-answer-ledger` | `src/futon2/aif/wm/lifecycle_answer_ledger.clj:2-24,192-204,297-313` | CHANGE | Behavior remains; cited-place/outcome vocabulary changes after Lean. | internal click-record read at `:26` | S1b |
| `lifecycle-claim-update/recompute-claim-belief` | `src/futon2/aif/wm/lifecycle_claim_update.clj:1-24,136-232` | CHANGE | Computation stays; cited-place keys and refusals follow Lean. | none external | S1b |
| `lifecycle-click-record/decode-held-click` | `src/futon2/aif/wm/lifecycle_click_record.clj:95-161,166-193` | CHANGE | Legacy cited-place and assignment fields remain. | `lifecycle_receipt_cell.clj:21`; `lifecycle_enacted_action.clj:4`; `lifecycle_answer_ledger.clj:26` | S1b |
| `lifecycle-enacted-action/validate-selected-action` | `src/futon2/aif/wm/lifecycle_enacted_action.clj:25-70` | KEEP | Matches action/enactment correspondence. | none external | S1b |
| `lifecycle-lower-model-input/lower-model-input` | `src/futon2/aif/wm/lifecycle_lower_model_input.clj:114-260` | KEEP | Preference storage is C; no mission ranking by G. | `lifecycle_lower_start.clj:4`; `lifecycle_observation_index.clj:5` | S1b |
| `lifecycle-lower-start/lower-start` | `src/futon2/aif/wm/lifecycle_lower_start.clj:14-43` | KEEP | Fuel is the generic numeric limit, not token balance. | none | S1b |
| `lifecycle-observation-index/held-click-received` | `src/futon2/aif/wm/lifecycle_observation_index.clj:19-61` | KEEP | Observation/instrument projection matches the locked slice. | none external | S1b |
| `lifecycle-precise-admission/admit-precise-record` | `src/futon2/aif/wm/lifecycle_precise_admission.clj:84-128` | KEEP | Required independent numeric checker; remains unwired. | none | S1b |
| `lifecycle-reading-snapshot/validate,retain!,read-back` | `src/futon2/aif/wm/lifecycle_reading_snapshot.clj:84-155,247-318` | KEEP | Reads exact pinned `prose-to-hole/2`; old registry schema is gone. | none | S1b |
| `lifecycle-receipt-cell/held-click-observation-cell` | `src/futon2/aif/wm/lifecycle_receipt_cell.clj:26-58` | KEEP | Projects observed value and measured cost only. | `lifecycle_observation_index.clj:6` | S1b |
| `lifecycle-record-gate/admit-recorded-action` | `src/futon2/aif/wm/lifecycle_record_gate.clj:45-83` | KEEP | Prepared checker; no incompatible intake or token rule. | none | S1b |
| `lifecycle-stack/derive-lower-handoff` | `src/futon2/aif/wm/lifecycle_stack.clj:50-143` | CHANGE | Handoff stays; candidate cited-place waits for Lean and A09 authority. | none external | S1b |
| `lifecycle-step-measurement/measure-step` | `src/futon2/aif/wm/lifecycle_step_measurement.clj:44-72` | KEEP | Measures cost; no allowance, debit, exhaustion or token fuel. | none | S1b |
| `action-identity` public identity functions | `src/futon2/aif/action_identity.clj:9-65` | KEEP | Shared identity infrastructure. | `lifecycle_stack.clj:45`; `cascade_selection.clj:25`; `full_loop_runner.clj:96`; more | S1b |
| `load-identity` public provenance functions | `src/futon2/aif/load_identity.clj:11-18,122-198` | KEEP | Shared load/source-composition provenance. | `action_identity.clj:3`; `full_loop_runner.clj:10`; `target_reading_registry.clj:11`; more | S1b |
| `prose-hole-admission` public functions | `src/futon2/aif/prose_hole_admission.clj:46-285` | RETRACT | Predeclared completion and separate admission ledger conflict with the settled specification. | `mission_registry.clj:25,866,874` | S1b |
| `target-reading-registry` public functions | `src/futon2/aif/target_reading_registry.clj:16-17,179-252` | RETRACT | Old registry/store is superseded for aligned intake. | `family_selection.clj:235-240`; `cascade_decision.clj:1013`; `selected_target_reading.clj:14,572`; more | S1b |
| `mission-reading` public functions | `src/futon2/aif/mission_reading.clj:53-117,247-455` | RETRACT | Asks for completion criteria and publishes into the old interpretation store. | `flight_runner.clj:758-811`; `flight.clj:73-115`; `flight_driver.clj:175`; `c2_question.clj:23` | S1b |
| `selected-reading/default-library-root` | `src/futon2/aif/selected_reading.clj:1-20` | KEEP | Pattern-library location only; not mission intake. | `wm/cascade_decision.clj:1475` | S1b |
| `selected-target-reading` selection/options | `src/futon2/aif/selected_target_reading.clj:218-259,605-620` | CHANGE | Must consume pinned snapshot authority instead of old registry state. | `full_loop_runtime.clj:1428-1431`; `full_loop_runner.clj:1594,1913-1921`; more | S1b |
| `selected-target-reading/repair-need!,repair!` | `src/futon2/aif/selected_target_reading.clj:300-599` | DECISION | Whether every selected mission receives a fresh model-made reading is undecided. | `full_loop_runtime.clj:1431`; `full_loop_runner.clj:114` | S1b |
| `mission-hole-wants` public functions | `src/futon2/aif/mission_hole_wants.clj:90-216,291-313` | RETRACT | Checkbox rows are not authority for the aligned lifecycle route. | `mission_registry.clj:24,334`; `full_loop_runner.clj:111,3295,3756-3762`; more | S1b |
| `want-recruitment-reading` public functions | `src/futon2/aif/want_recruitment_reading.clj:35-95,345-480` | RETRACT | Model reader over checkbox rows writes recruitment records. | `want_execution.clj:13` | S1b |
| `want-recruitment-publish/publish!` | `src/futon2/aif/want_recruitment_publish.clj:41-76` | RETRACT | Remaining producer of old registry records. | `want_execution.clj:12`; registry call at `:69` | S1b |
| `outer-select/policy-posterior-choice` | `src/futon2/aif/outer_select.clj:728-835` | CHANGE | G compares policies; C is fixed within a trial and learned across trials. | `outer_select.clj:1149` | S1c |
| `outer-select/select` | `src/futon2/aif/outer_select.clj:852-1208` | CHANGE | Missions are never ranked against each other by G. | `full_loop_runtime.clj:83,2097` | S1c |
| `selection-canonical-g/epoch-step` | `src/futon2/aif/selection_canonical_g.clj:387-538` | CHANGE | Each evaluated G is exact; C means preference only. | same file `:614,625` | S1c |
| `selection-canonical-g/score` | `src/futon2/aif/selection_canonical_g.clj:541-640` | CHANGE | G compares policies; C is learned; want is retired. | `outer_select.clj:672`; `task_a_replay.clj:149` | S1c |
| `cascade-construction-policy/evaluate-family` | `src/futon2/aif/cascade_construction_policy.clj:30-43` | CHANGE | Useful inner evaluation, not the incomplete-search contract. | same file `:70,203` | S1c |
| `cascade-construction-policy/construct` | `src/futon2/aif/cascade_construction_policy.clj:194-265` | CHANGE | Bound is not settled fuel search; no best-within-fuel receipt. | same file `:355,360` | S1c |
| `cascade-construction-policy/construct-with-observations` | `src/futon2/aif/cascade_construction_policy.clj:344-407` | CHANGE | Separate observation budget; benefit-realised semantics remain open. | `want_execution.clj:559` | S1c |
| `cascade-coapply-g/beta-novelty` | `src/futon2/aif/cascade_coapply_g.clj:14-21` | CHANGE | Approximation lacks exact evaluated-G correspondence. | same file `:45,53`; `want_execution.clj:28` | S1c |
| `cascade-coapply-g/compare-at-horizon` | `src/futon2/aif/cascade_coapply_g.clj:118-198` | CHANGE | Reusable shape; fixed old C and approximate novelty. | `selection_canonical_g.clj:380,584`; `wm/family_canonical_g.clj:106,163` | S1c |
| `policy/select-action-cascades` | `src/futon2/aif/policy.clj:399-620` | KEEP | Directly serves A3 policy selection. | `cascade_efe_sut.clj:142`; `cascade_observation_route.clj:29`; `wm/cascade_decision.clj:354`; `wm/family_selection.clj:532` | S1c |
| `wm-layer-trial/retain-task-selection` | `src/futon2/aif/wm_layer_trial.clj:24-81` | CHANGE | Receipt is useful; producer is the old A1 adapter. | `full_loop_runtime.clj:159` | S1c |
| `wm-layer-trial/retain-task-epoch-selection` | `src/futon2/aif/wm_layer_trial.clj:83-122` | CHANGE | Same old A1 provenance. | `full_loop_runtime.clj:2362` | S1c |
| `wm-layer-trial/retain-planning-selection` | `src/futon2/aif/wm_layer_trial.clj:124-197` | HISTORY | Close to A2 receipt, but no reader or fuel-search claim. | none found | S1c |
| `wm-layer-trial/produce` | `src/futon2/aif/wm_layer_trial.clj:199-244` | CHANGE | Posterior-max conflicts with A2 lowest-G-found law. | `full_loop_runner.clj:3123`; `wm/action_construction.clj` | S1c |
| `wm-profile/assemble-from-layer-trials!` | `src/futon2/aif/wm_profile.clj:80-112` | KEEP | Directly serves three-layer topology. | none found | S1c |
| `wm-profile/check` | `src/futon2/aif/wm_profile.clj:114-143` | KEEP | Checks topology, joins, generation and pins. | `kinds/runtime.clj:66`; `wm/aligned_carrier.clj:28,73` | S1c |
| `wm.aligned-carrier/produce!` | `src/futon2/aif/wm/aligned_carrier.clj:51-69` | CHANGE | Source inventory lacks settled reading authority. | `full_loop_runtime.clj:134,151` | S1c |
| `first-model-carrier/adapt` | `src/futon2/aif/first_model_carrier.clj:79-159` | DECISION | Benefit-realised observation timing remains open. | `kinds/observe.clj:35`; helper readers | S1c |
| `machine-slow-state-carrier/project-transition` | `src/futon2/aif/machine_slow_state_carrier.clj:325-432` | HISTORY | Not established as C learner or aligned carrier. | `machine_slow_feedback_provenance.clj:9` | S1c |
| `full-loop-runtime` selection sites | `src/futon2/aif/full_loop_runtime.clj:79-83,2097,2362` | CHANGE | Old A1 production wiring. | internal live path | S1c |
| `full-loop-runner/produce-want-planning-trial!` | `src/futon2/aif/full_loop_runner.clj:3091-3143` | RETRACT | Want is retired; wrong construction law. | same file `:4049` | S1c |
| `full-loop-runner/construct-selected-action :cascade-candidate` | `src/futon2/aif/full_loop_runner.clj:4416-4459` | CHANGE | Execution seam is reusable only after hole/new-construction projection. | dispatch `:4624`; `selected_mission_contract.clj:69` | S1c |
| `full-loop-runner/construct-selected-action :want-cascade` | `src/futon2/aif/full_loop_runner.clj:4592-4609` | RETRACT | Superseded want route. | dispatch `:4624` | S1c |

The TSV counts agree with the reports (order: KEEP / CHANGE / RETRACT /
HISTORY / DECISION): S1a **17 / 0 / 0 / 0 / 3** (20 rows); S1b
**12 / 5 / 6 / 0 / 1** (24 rows); S1c **3 / 15 / 2 / 2 / 1** (23 rows).
No function receives conflicting dispositions across the three reports, so no
merged row needed promotion to DECISION. Total merged rows: **67**.

Sources:

- S1a: `~/storage/codex-57/S1a/REPORT.md` and `SURVEY.tsv`
- S1b: `~/storage/codex-54/S1b-lifecycle-survey/REPORT.md` and `survey.tsv`
- S1c: `~/storage/codex-47/S1c-old-runner-survey/REPORT.md` and `survey.tsv`
