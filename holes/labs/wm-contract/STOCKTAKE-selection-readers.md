# Stocktake: what reads the click's choice, and what each reader gets today

Started 2026-12-08 at Joe's direction. On 2026-12-07 the click's choice changed from the judge's decision (action with kind and precedence, certificate, selection law, …) to `{:action :controller-score :selection-boundary :beta}`, and the click's target from a mission id to a cascade id. This file lists every reader of the old shapes and what it does on a click now. It is the content of the box "what follows the choice reads the choice's record" in the graph on the supplement page. Nothing is built from it until it is whole.

Behaviour words: WORKS; REFUSAL (a typed absence is written); SILENT (nil, empty or default, nothing written); CANNOT-FIRE (a check whose condition is never true); WRONG-MATCH; THROWS; NOT-REACHED.
Source words: "kimi" = from the named report, not checked by me; "checked" = I read the code at that place.

## Slice b: selection law, checkpoint, trace, learning

Source: `kimi-inv-b-law-trace-report.md` (E-kimi-task-533), read whole 14:43Z. Its file list was incomplete: a recursive grep prints 20 files with `selection-law` in futon2 src; the report examined 10. The rest are in slice b2 (E-kimi-task-535, running).

| reader | reads | reached by a click | today | source |
|---|---|---|---|---|
| runner close, the decision binding (:1475) | checkpoint `:controller-decision` | yes | WORKS | kimi |
| `repair-obligation` finding validation | checkpoint `:selected-action`, `:selection-reasons`, `:selected-mission` | when a click produces a finding | WORKS | kimi |
| `run-narrative/decision` | checkpoint `:controller-decision` | reads run records | WORKS | kimi |
| `full-loop-cli/selected-target` | checkpoint `:selected-mission` | yes | WORKS | kimi |
| trace publish after construction (:10227) | the judgement | yes, when the click gets past construction | WORKS; a click that ends before construction publishes nothing (known loss) | kimi; the early case checked by me earlier today |
| `trace/strip-decision` | `:selection-law` | yes | WORKS (persists the decision whole); its docstring describes the old shape | kimi |
| `token-outcome/freeze-prediction` (:9950) | `:selection-certificate`, action `:kind`, `:precedence` | yes | REFUSAL `:prediction-input-unavailable` | checked earlier today |
| checkpoint `:selection-reasons` | `:rank` | yes | SILENT (nil) | kimi |
| `cascade-feedback/selected-patterns` | action `:precedence` | yes | SILENT (empty patterns) | kimi; same finding by claude-32 earlier |
| runner :8922, cascade-feedback measurement | `[:selection-law :enacted-steps]` | yes | SILENT | kimi |
| runner :8992, pattern b-update effect | `[:action :accepted-increment :acceptance]` | yes | SILENT | kimi |
| runner :9144, run-ending record | `[:selection-certificate :focus-receipt]` | yes | SILENT (`:focus-receipt nil` written) | checked |
| runner :9253, learning ledger b-update | action `:precedence` | yes | SILENT | kimi |
| `loop-node-exercise/receipt` (called at :1565) | `[:selection-law :posterior]`, `:beta`, `:applied` | yes | see slice a: the receipt records typed refusals per node (slice b's "silent" was wrong); CANNOT-FIRE for the meta-algorithm branch | checked |
| `g-term-decomposition/from-result` | `[… :selection-certificate :g-term-decomposition]` | caller not found | SILENT (typed `:missing` returned) | kimi |
| `flight-runner/click-summary` | `:precedence`, `[:selection-law :candidate]`, `:unreached-wants` | flight clicks | SILENT (empty `:precedence`, no candidate) | kimi |
| `run-narrative/candidate-rows` | `[:selection-law :posterior]`, certificate candidates | reads run records | SILENT (posterior column nil) | kimi |
| futon3c `loop-learning/enacted-cascade-pattern` | `[:selection-law :applied]`, `:precedence`, `:chosen-action-mass` | reads run records | SILENT (nil, same as an abstention) | checked |
| futon3c `live-recommendation` (four functions) | `[:selection-law :applied]`, `:posterior`, `:softmax-weights` | reads run records | SILENT | kimi |
| futon3c `war-machine-pilot/judgement->dT` | `[:selection-law …]` | reads run records | SILENT (`[]`, same as an abstention) | kimi |
| `controller-authority/authorize` | `:selection-law`, `:controller-score` | no caller on the want path | NOT-REACHED; would throw | kimi |
| `strategic-habit/accumulate` | `[:selection-law :applied]` | no caller found | NOT-REACHED; would throw | kimi |
| `machine-policy-set` | ranked actions' `:type`, `:rank` | no caller found | NOT-REACHED; would throw | kimi |
| `:selection-boundary` | — | no reader found | written, read by nothing | kimi |

Counts for this slice (kimi's): 9 WORKS, 2 REFUSAL, 12 SILENT, 1 CANNOT-FIRE, 3 NOT-REACHED that would throw, 5 not determined.

Not yet classified (slice b2): `selection_rationale.clj` (called from `war_machine.clj`), `meta_outcome_dataset.clj` (called from `outer_learning_manifest.clj`), `evidence_emit.clj` (called from `scripts/wm_scheduled_run.clj`), `decision_gate.clj`, `construction_receipt_lean_adapter.clj`; seven files taken to be producers only, unverified; three rows above marked not determined.

## Slice a: the certificate and its parts

Source: `kimi-inv-a-certificate-report.md` (E-kimi-task-532), read whole 14:47Z. 50 rows over the `:selection-certificate` reading sites in futon2 src; none in futon3c. My grep counts 164 hits in 46 files against the report's 138; five scripts are not in it (slice a2, E-kimi-task-536, running).

Reached by a click (the report's rows 1-22, 48):

| reader | reads | today | source |
|---|---|---|---|
| `loop-node-exercise/receipt` (record `:loop-node-exercise`) | the certificate, with fallbacks | REFUSAL: status `:incomplete`, nodes R6, R13, R14 and one more typed `:refused` (`:candidate-space-not-retained`, `:policy-rollout-evidence-not-retained`, `:selection-posterior-not-retained`) | checked (the refusal kinds in the file). This corrects slice b's row for the same function, which said silent |
| `apparatus-certificates/receipt`: precision row | `:policy-precision-state` | REFUSAL `:precision-update-not-retained` | kimi |
| same: class-preference row | `:scoring` | REFUSAL `:no-scored-class-emission-candidate` | kimi |
| same: strategic-focus row | `:focus-receipt`, `:scoring` | REFUSAL `:focus-record-not-retained` | kimi |
| `g-term-decomposition/from-result` (called at persist :1608) | `:g-term-decomposition` | REFUSAL `:no-recorded-cascade-selection`. Slice b did not find this caller | kimi |
| run-ending classification, at persist and at close | `:focus-receipt` | REFUSAL `:focus-receipt-unavailable` | kimi; the nil read at close checked by me |
| `token-outcome/freeze-prediction` | certificate, action `:kind` | REFUSAL `:prediction-input-unavailable` | checked earlier |
| `terminal-receipt` G decomposition | `:scoring` | REFUSAL `:selected-candidate-g-not-recorded` | kimi |
| `terminal-receipt` action kind | action `:kind` | REFUSAL `:no-recorded-action-kind` | kimi |
| `scoring-input-receipts/habit-fold-snapshot` | `:selection-route` | writes `:ln-e-source :not-observed` | kimi |
| persist :1509, valence carry | `:precision-row` | SILENT | kimi |
| persist :1605, the record's `:decision` | selects `:selection-law`, `:selection-certificate`, … from the decision | SILENT: the record's `:decision` is a map of nils | kimi |
| `retained-reading-frontiers` | `:target-policy-field` | SILENT | kimi |
| `ranked-candidates` (checkpoint `:ranked-candidates`) | `:candidates`, posterior | SILENT (rows say `:f-status :not-recorded`) | kimi |
| `previous-run` terminal and choice | `:q6`, action `:policy-key` | SILENT | kimi |
| `outer-learning-manifest` → `meta-outcome-dataset/projection` | `:selected-canonical-cascade :digest` | SILENT: a nil digest is written to the learning manifest on production clicks | checked (the read at :98-101); reachability is kimi's |
| `selection-world/live-enumerated-targets` | `:candidates` | SILENT (empty target list) | kimi |
| `meta-terminal-injury/partial-frontier-continuation?` | `:reading-frontier`, decision `:status` | CANNOT-FIRE | kimi |
| `cascade-selection/enacted-action` | `:action` first | WORKS | kimi |
| `want-execution/authoring-judgement` | — | WORKS: the want path builds a certificate-shaped map itself for the square-authoring step | kimi |

Counts for the reached rows (kimi's): 12 REFUSAL, 8 SILENT, 3 WORKS, 1 CANNOT-FIRE.

Not reached, by the report (rows 23-47): 8 judge-only, 5 flight-only, 1 off-click script, about 10 with no caller found in src (`preference-audit`, `focus-receipt/attach` and `build`, `policy-precision-carry/family`, `selected-reading/discharge-status`, the Lean adapter's record readers, `cascade-evaluation-trace`, `progress-read`, `revision-scanner`, `enactment-habit/policy-key-for`, `run-narrative`'s certificate readers).

Disputed by me: row 44, `d-predecessor-task-authority/context` (runner ~:10156), is given as not reached because "the want path has no cascade-execution phase". The runner has that phase (:9806) and slice b reports the lines just below :10156 as reached on a want click. Probably reached, reading a nil certificate. Sent back in slice a2, with the question whether flights run over want records (which would make the five flight-only rows reached).

## Slice c: the action and the target id
Running (E-kimi-task-534). Known so far: `standing-decision-readback` compares the click's target (a cascade id) with a standing record's bare mission id: WRONG-MATCH (kimi-2, E-kimi-task-530, printed).

## What the slices show so far (facts, no choice made)
- Readers that take only `:controller-decision`, `:selected-action`, `:selected-mission`, `:selection-reasons` from the checkpoint work unchanged.
- Readers that test `[:selection-law :applied]` treat a want choice exactly as they treat an abstention. Three of them are in futon3c and read run records after the click.
- Readers that find patterns through the action's `:precedence` get none. The want entry names its patterns elsewhere; no join key is stated.
- About a dozen readers of the certificate record a typed refusal on every click (slice a); about twenty readers across both slices write nothing.
- The two slices disagreed on two readers (the loop-node receipt; the caller of the G decomposition). Rows from one report alone are not settled.
- One place on the want path already builds a certificate-shaped map for a step that needs one (`want-execution/authoring-judgement`).
