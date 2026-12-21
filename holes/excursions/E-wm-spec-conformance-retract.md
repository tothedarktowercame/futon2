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
