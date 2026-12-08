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
| `loop-node-exercise/receipt` (called at :1565) | `[:selection-law :posterior]`, `:beta`, `:applied` | yes | SILENT for posterior and temperature; CANNOT-FIRE for the meta-algorithm branch | checked (the reads at :88, :96, :102) |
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
Running (E-kimi-task-532).

## Slice c: the action and the target id
Running (E-kimi-task-534). Known so far: `standing-decision-readback` compares the click's target (a cascade id) with a standing record's bare mission id: WRONG-MATCH (kimi-2, E-kimi-task-530, printed).

## What the slices show so far (facts, no choice made)
- Readers that take only `:controller-decision`, `:selected-action`, `:selected-mission`, `:selection-reasons` from the checkpoint work unchanged.
- Readers that test `[:selection-law :applied]` treat a want choice exactly as they treat an abstention. Three of them are in futon3c and read run records after the click.
- Readers that find patterns through the action's `:precedence` get none. The want entry names its patterns elsewhere; no join key is stated.
- One reader records a refusal. The others write nothing.
