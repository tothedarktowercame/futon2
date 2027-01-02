# War Machine: Lean to Clojure, declaration by declaration

One row per Lean declaration the build implements (`WM-BOARD.md`, section 3). Each coordinator keeps their own section current at every merge: layer 1 is claude-77's, layers 2 and 3 on a mission and the whole click are claude-78's, the frame around a click is claude-79's.

## Layer 1 (claude-77)

Code: futon2 main `e04efad38`. Lean: mathlib4 `fa75aae1de`. 423 rows. Clojure namespaces are under `futon2.aif.wm` unless given as engine namespaces. The other sections cover the rest of the click and its frame.

- **Verified by:** the last verification identified for the present Lean declaration. A verification concerns the Lean statement. The Test column describes the Clojure evidence.
- **State:** *built* means on main with a test. *Click* means reachable from `click-entry/click!`, *reader* adds the requirement that the entry receives `:reader`, and *click record* means reached while a click records or rechecks its result. *Standalone* identifies a tested function with no production caller found. An unqualified *built* makes no claim about that row's call path. *Briefing* and *operator answer* refer to the separate briefing and operator-answer paths. Some named Clojure functions are private.
- **Live status:** the recorded live click still refuses at layer 1. The call paths in this section describe reachability in code.
- **Click path:** ordinary choice reads saved feasibility and learned preferences via `whole-click/ready`. With `:reader`, `click-dispatch` reads saved names before asking questions on the ordinary list. Its hand-off tries the wide list for naming and uses the ordinary list for work. The expanded ordinary layer 1 record is rechecked on the entry path. The compact `mission-record/check` and `mission-classes/check` have direct tests and no production caller found.
- **Test:** the words after the name say what it compares.
  - *Lean value*: a value the Lean proves for one of its examples; real numbers are compared as decimals.
  - *Lean refusal*: a refusal or ending the Lean states.
  - *record check*: a stored record is checked again, or altered and rejected.
  - *law on fixtures* or *on live inputs*: a Lean theorem tried on a few cases, which does not prove it for the code.
  - *hand-worked value*: worked out from the definition, not proved in the Lean.
- **Where the rows come from:** the 30 December table plus subsequent packets. The name checker confirms the listed declarations, functions and tests exist. Descriptions carried forward from the earlier table retain its test evidence.
- **Differs from the Lean by ruling:** the budget test, see `SelectionLumped.run`.
- **Caller settings:** P-L1-38 compares a stored trial with the intended settings supplied by the caller. The `intended-trial-settings` tests in `mission-record-test`, `mission-expanded-record-test` and `mission-classes-test` replace a whole trial with one made at a different temperature or preference. This comparison is outside the Lean.
- **No row:** `SelectionDraw` (`mission-inputs/draw!` reads a draw, but by ruling nothing is built on one). Other definitions without a function, and theorems no test exercises, are listed as of 30 December in `~/storage/c77/layer1-correspondence.md`, part (a).
- **To check the names in this section again:** `python3 ~/storage/c77/correspondence/check.py <this file> <futon2 commit> <mathlib4 commit>`.

### `SelectionCascadeScores.lean` (unit 1)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `scorePolicy` | V-LEAN-102 | `mission-choice/score-policy`<br>`mission-survivors/at-target` | `mission-choice-test/cascade-trial`, Lean value<br>`mission-choice-test/bounded-choice`, Lean value | built | the run scores by class instead (unit 20 `scoredBy`) |
| `noPick` (theorem) | V-LEAN-21 | `mission-choice/score-policy` | `mission-choice-test/no-pick`, law on fixtures | built |  |
| `rate` | V-LEAN-102 | `mission-choice/rate` | `selection-feasibility-test/id-and-classes`, Lean value | built | 1 where nothing is supplied or there is no target |

### `SelectionCascadeTrial.lean` (unit 2)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Menu` | V-LEAN-22 | `mission-menu/build`<br>`mission-survivors/pack` | `mission-menu-test/per-candidate-reading`, Lean value<br>`mission-survivors-test/unit-twelve`, Lean value | built |  |
| `row` | V-LEAN-102 | `mission-choice/score-policy` | `mission-choice-test/cascade-trial`, Lean value | built |  |
| `pick` | V-LEAN-22 | `mission-choice/score-policy` | `mission-choice-test/cascade-trial`, Lean value | built |  |
| `score` | V-LEAN-102 | `mission-choice/score-policy` | `mission-choice-test/cascade-trial`, Lean value | built |  |
| `Admitted` | V-LEAN-22 | `mission-choice/fault`<br>`mission-classes/fault` | `mission-choice-test/refusal-and-abstention`, Lean refusal<br>`mission-classes-test/first-fault`, Lean refusal | built | holds when no fault is found |
| `source` | V-LEAN-22 | `mission-choice/score-policy`<br>`mission-choice/benefit-candidate` | `mission-choice-test/cascade-trial`, Lean value | built |  |
| `candidate` | V-LEAN-22 | `mission-choice/score-policy`<br>`mission-choice/benefit-candidate` | `mission-choice-test/cascade-trial`, Lean value | built |  |
| `law` | V-LEAN-22 | `mission-choice/law`<br>`mission-classes/predict-mass` | `mission-choice-test/bounded-choice`, hand-worked value<br>`mission-classes-test/exact-terms`, hand-worked value | built |  |
| `info` | V-LEAN-22 | `mission-choice/expected-novelty`<br>`mission-classes/terms-of` | `mission-choice-test/cascade-trial`, Lean value | built |  |
| `S` | V-LEAN-22 | `mission-choice/trial-model`<br>`mission-choice/trial` | `mission-choice-test/cascade-trial`, record check | built | the engine checks its own stored trial; no Lean value for the state space itself |
| `trial` | V-LEAN-22 | `mission-choice/trial-model`<br>`mission-choice/trial` | `mission-choice-test/cascade-trial`, record check | built | the engine checks its own stored trial; no Lean value for the state space itself |
| `bel` | V-LEAN-22 | `mission-choice/trial-model`<br>`mission-choice/trial` | `mission-choice-test/cascade-trial`, record check | built | the engine checks its own stored trial; no Lean value for the state space itself |
| `free` | V-LEAN-22 | `mission-choice/trial` | `mission-choice-test/free-zero`, Lean value | built | `freeZero`: every F in the engine record is exactly 0 |
| `mass` | V-LEAN-22 | `mission-choice/trial`<br>`mission-classes/share` | `mission-survivors-test/unit-twelve`, Lean value<br>`mission-expanded-record-test/single`, Lean value | built |  |
| `refused` (theorem) | V-LEAN-22 | `mission-choice/run` | `mission-choice-test/refusal-and-abstention`, Lean refusal | built |  |
| `terms` (theorem) | V-LEAN-22 | `mission-choice/score-terms` | `mission-choice-test/bounded-choice`, law on fixtures | built |  |
| `exactG` (theorem) | V-LEAN-22 | `mission-choice/trial`<br>`mission-choice/certify-tie` | `mission-choice-test/cascade-trial`, Lean value | built | the rows' G here is the engine's |
| `taskMass` (theorem) | V-LEAN-22 | `mission-choice/mass-inputs`<br>`mission-choice/trial` | `mission-choice-test/non-uniform-habit`, law on fixtures | built |  |
| `massLt` (theorem) | V-LEAN-22 | `mission-choice/trial` | `mission-choice-test/cascade-trial`, law on fixtures | built |  |

### `SelectionPolicyConstruction.lean` (unit 3)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `CompileFailure` | V-LEAN-23 | `mission-menu/compile-policy` | `mission-menu-test/unmapped-unit`, Lean refusal | built |  |
| `missingUnit` (theorem) | V-LEAN-23 | `mission-menu/compile-policy` | `mission-menu-test/unmapped-unit`, Lean refusal | built |  |
| `patterns` | V-LEAN-23 | `mission-menu/patterns` | `mission-menu-test/per-candidate-reading`, Lean value | built |  |

### `SelectionRankEvidence.lean` (unit 4)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Rank` | V-LEAN-24 | `mission-menu/build` | `mission-menu-test/per-candidate-reading`, Lean value | built | held as `:rank-keys`, by target |
| `rankStep` | V-LEAN-24 | `mission-choice/order-key`<br>`mission-choice/apply-selection-step` | `mission-choice-test/rank-evidence`, Lean value | built |  |

### `SelectionDecision.lean` (unit 5)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Alternative` | V-LEAN-25 | `mission-choice/alternative` | `mission-choice-test/cascade-trial`, Lean value<br>`mission-choice-test/twins`, Lean value | built |  |
| `key` | V-LEAN-25 | `mission-choice/alternative` | `mission-choice-test/cascade-trial`, Lean value<br>`mission-choice-test/twins`, Lean value | built |  |
| `Keying` | V-LEAN-25 | `mission-choice/tags`<br>`mission-choice/code`<br>`mission-expanded-record/faithful?` | `mission-choice-test/faithful-keying`, Lean value | built | the Lean's `k1`, `k2`, `k3`, and one failing control |
| `Refusal` | V-LEAN-25 | `mission-choice/fault`<br>`mission-choice/decide`<br>`mission-classes/choose` | `mission-choice-test/refusal-and-abstention`, Lean refusal<br>`mission-choice-test/sealed-draw`, Lean refusal | built |  |
| `Outcome` | V-LEAN-25 | `mission-choice/decide`<br>`mission-classes/choose` | `mission-choice-test/sealed-draw`, Lean value | built |  |
| `group` | V-LEAN-25 | `mission-choice/group` | `mission-choice-test/twins`, Lean value | built |  |
| `eligible` | V-LEAN-25 | `mission-choice/eligible` | `mission-choice-test/sealed-draw`, Lean value<br>`mission-record-test/live-inputs`, Lean value | built |  |
| `best` | V-LEAN-25 | `mission-choice/best`<br>`mission-classes/minimum` | `mission-choice-test/twins`, Lean value<br>`mission-classes-test/larger-total-loses`, Lean value | built | the run compares G by class instead (unit 20 `prefers`) |
| `tied` | V-LEAN-25 | `mission-choice/tied`<br>`mission-classes/choose` | `mission-choice-test/twins`, Lean value<br>`mission-classes-test/one-class`, Lean value | built |  |
| `drawAt` | V-LEAN-25 | `mission-choice/draw-at` | `mission-choice-test/sealed-draw`, Lean value | built |  |
| `decide` | V-LEAN-25 | `mission-choice/decide`<br>`mission-classes/choose` | `mission-choice-test/cascade-trial`, Lean value<br>`mission-classes-test/larger-total-loses`, Lean value | built |  |
| `fault` | V-LEAN-25 | `mission-choice/fault`<br>`mission-classes/fault` | `mission-choice-test/refusal-and-abstention`, Lean refusal<br>`mission-classes-test/first-fault`, Lean refusal | built |  |
| `run` | V-LEAN-25 | `mission-choice/run` | `mission-choice-test/cascade-trial`, Lean value | built |  |
| `tag` | V-LEAN-25 | `mission-choice/tags`<br>`mission-choice/code` | `mission-choice-test/twins`, Lean value | built |  |
| `code` | V-LEAN-25 | `mission-choice/tags`<br>`mission-choice/code` | `mission-choice-test/twins`, Lean value | built |  |
| `members` (theorem) | V-LEAN-25 | `mission-choice/group` | `mission-choice-test/twins`, law on fixtures | built |  |
| `drawSound` (theorem) | V-LEAN-25 | `mission-choice/draw-at` | `mission-choice-test/twins`, law on fixtures<br>`mission-choice-test/sealed-draw`, law on fixtures | built |  |
| `orderFree` (theorem) | V-LEAN-25 | `mission-choice/run` | `mission-choice-test/sealed-draw`, law on fixtures | built |  |
| `empty` (theorem) | V-LEAN-25 | `mission-choice/run`<br>`mission-classes/choose` | `mission-choice-test/refusal-and-abstention`, Lean refusal | built |  |

### `SelectionStepLists.lean` (unit 6)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `StepCode` | V-LEAN-26 | `mission-menu/code` | `mission-menu-test/per-candidate-reading`, Lean value | built |  |
| `compile` | V-LEAN-26 | `mission-menu/compile-policy` | `mission-menu-test/per-candidate-reading`, Lean value | built |  |
| `gate` | V-LEAN-26 | `mission-menu/find-out`<br>`mission-choice/apply-selection-step` | `mission-choice-test/candidate-reading`, Lean value | built |  |
| `findOut` | V-LEAN-26 | `mission-menu/find-out` | `mission-menu-test/per-candidate-reading`, Lean value | built |  |
| `missingUnit` (theorem) | V-LEAN-26 | `mission-menu/compile-policy` | `mission-menu-test/unmapped-unit`, Lean refusal | built |  |

### `SelectionBudget.lean` (unit 7)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Sound` | V-LEAN-27 | `mission-menu/sound?` | `mission-menu-test/per-candidate-reading`, law on fixtures<br>`mission-expanded-record-test/full-examples`, record check | built | now called by the record check, `mission-expanded-record/full` |
| `longest` | V-LEAN-27 | `mission-menu/longest` | `mission-menu-test/per-candidate-reading`, Lean value | built |  |
| `Refusal` | V-LEAN-27 | `mission-menu/budget-refusal`<br>`mission-choice/bounded-run`<br>`mission-classes/finish` | `mission-menu-test/benefit-required`, Lean refusal | built |  |
| `Outcome` | V-LEAN-27 | `mission-choice/bounded-run`<br>`mission-classes/finish` | `mission-choice-test/bounded-choice`, Lean value | built | the receipt |

### `SelectionMissionField.lean` (unit 8)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Link` | V-LEAN-28 | `mission-inputs/kind`<br>`mission-menu/kind` | `mission-menu-test/published-field`, Lean value<br>`mission-inputs-test/dispositions`, hand-worked value | built |  |
| `Row` | V-LEAN-28 | `mission-inputs/mission-row` | `mission-menu-test/published-field`, Lean value<br>`mission-inputs-test/dispositions`, hand-worked value | built |  |
| `Row.id` | V-LEAN-28 | `mission-inputs/mission-row` | `mission-menu-test/published-field`, Lean value<br>`mission-inputs-test/dispositions`, hand-worked value | built |  |
| `Disposition` | V-LEAN-28 | `mission-menu/field-reason` | `mission-menu-test/published-field`, Lean value<br>`mission-inputs-test/dispositions`, hand-worked value | built |  |
| `reason` | V-LEAN-28 | `mission-menu/field-reason` | `mission-menu-test/published-field`, Lean value<br>`mission-inputs-test/dispositions`, hand-worked value | built |  |
| `Refusal` | V-LEAN-28 | `mission-menu/check` | `mission-menu-test/published-controls`, Lean refusal | built |  |
| `check` | V-LEAN-28 | `mission-menu/check` | `mission-menu-test/published-controls`, Lean refusal | built |  |
| `Ledger` | V-LEAN-28 | `mission-menu/dispose-field` | `mission-menu-test/published-field`, Lean value | built |  |
| `dispose` | V-LEAN-28 | `mission-menu/dispose-field` | `mission-menu-test/published-field`, Lean value | built |  |
| `ids` | V-LEAN-28 | `mission-menu/sort-ids` | `mission-menu-test/published-field`, Lean value | built |  |
| `sorted` | V-LEAN-28 | `mission-menu/sorted` | `mission-menu-test/published-field`, Lean value | built |  |
| `candidates` | V-LEAN-28 | `mission-menu/candidates` | `mission-menu-test/published-field`, Lean value | built |  |
| `target` | V-LEAN-28 | `mission-menu/target` | `mission-menu-test/published-field`, Lean value | built |  |
| `field` | V-LEAN-28 | `mission-menu/field` | `mission-menu-test/published-field`, Lean value | built |  |
| `atTarget` | V-LEAN-28 | `mission-menu/at-target` | `mission-menu-test/published-field`, Lean value | built |  |
| `facts` | V-LEAN-28 | `mission-menu/facts` | `mission-menu-test/published-field`, Lean value | built |  |
| `kind` | V-LEAN-28 | `mission-menu/kind` | `mission-menu-test/published-field`, Lean value | built |  |
| `link` | V-LEAN-28 | `mission-menu/link` | `mission-menu-test/published-field`, Lean value | built |  |
| `rank` | V-LEAN-28 | `mission-menu/rank` | `mission-menu-test/published-field`, Lean value<br>`mission-inputs-test/relations-and-rank`, hand-worked value | built |  |
| `lastRank` | V-LEAN-28 | `mission-menu/last-rank`<br>`mission-menu/rank-key` | `mission-menu-test/published-field`, Lean value<br>`mission-inputs-test/relations-and-rank`, hand-worked value | built |  |
| `rankKey` | V-LEAN-28 | `mission-menu/last-rank`<br>`mission-menu/rank-key` | `mission-menu-test/published-field`, Lean value<br>`mission-inputs-test/relations-and-rank`, hand-worked value | built |  |
| `orderFree` (theorem) | V-LEAN-28 | `mission-menu/dispose-field` | `mission-menu-test/published-field`, law on fixtures | built |  |
| `unrankedStillCandidate` (theorem) | V-LEAN-28 | `mission-menu/field` | `mission-menu-test/published-field`, law on fixtures | built |  |

### `SelectionMissionReading.lean` (unit 9)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Origin` | V-LEAN-29 | `mission-choice/read-at` | `mission-choice-test/reading`, Lean value | built |  |
| `Read` | V-LEAN-29 | `mission-choice/read-at` | `mission-choice-test/reading`, Lean value | built |  |
| `readAt` | V-LEAN-29 | `mission-choice/read-at` | `mission-choice-test/reading`, Lean value | built | reached through `mission-choice/read-for` |
| `Read.q` | V-LEAN-29 | `mission-choice/read-q` | `mission-choice-test/reading`, Lean value | built |  |
| `Refusal` | V-LEAN-29 | `mission-choice/read-at` | `mission-choice-test/reading`, Lean refusal | built |  |
| `readRow` | V-LEAN-29 | `mission-choice/read-row` | `mission-choice-test/reading`, Lean refusal | built |  |
| `Key` | V-LEAN-29 | `mission-choice/benefit-key` | `mission-choice-test/bounded-choice`, Lean value | built |  |
| `key` | V-LEAN-29 | `mission-choice/benefit-key` | `mission-choice-test/bounded-choice`, Lean value | built |  |
| `decode` | V-LEAN-29 | `mission-choice/decode` | `mission-choice-test/decode-keys`, Lean value | built | the two defining equations, and `Example.setKey` |
| `menuInputs` | V-LEAN-29 | `mission-choice/menu-inputs`<br>`mission-menu/build` | `mission-choice-test/candidate-reading`, Lean value | built | the build now keys readings by mission: `SelectionMissionEvidence.missionInputs` |
| `menu` | V-LEAN-29 | `mission-choice/menu-inputs`<br>`mission-menu/build` | `mission-choice-test/candidate-reading`, Lean value | built | the build now keys readings by mission: `SelectionMissionEvidence.missionMenu` |
| `priorQ` (theorem) | V-LEAN-29 | `mission-choice/uniform`<br>`mission-choice/below-mass` | `mission-choice-test/reading`, Lean value | built |  |
| `priorScore` (theorem) | V-LEAN-29 | `mission-choice/score-policy` | `mission-choice-test/bounded-choice`, Lean value | built |  |
| `pendingQ` (theorem) | V-LEAN-29 | `mission-choice/update-belief` | `mission-choice-test/reading`, Lean value | built |  |

### `SelectionFieldReading.lean` (unit 10)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `support` | V-LEAN-30 | `mission-menu/support` | `mission-menu-test/benefit-required`, Lean value | built |  |
| `applicable` | V-LEAN-30 | `mission-menu/applicable?`<br>`mission-menu/active` | `mission-menu-test/per-candidate-reading`, Lean value | built |  |
| `active` | V-LEAN-30 | `mission-menu/applicable?`<br>`mission-menu/active` | `mission-menu-test/per-candidate-reading`, Lean value | built |  |
| `component` | V-LEAN-30 | `mission-menu/component`<br>`mission-menu/label` | `mission-menu-test/per-candidate-reading`, Lean value | built |  |
| `label` | V-LEAN-30 | `mission-menu/component`<br>`mission-menu/label` | `mission-menu-test/per-candidate-reading`, Lean value | built |  |
| `cite` | V-LEAN-30 | `mission-menu/cite` | `mission-menu-test/per-candidate-reading`, Lean value | built |  |
| `mapped` | V-LEAN-30 | `mission-menu/mapped` | `mission-menu-test/per-candidate-reading`, Lean value | built | through the construction work, 30 |

### `SelectionCandidateReading.lean` (unit 11)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `profile` | V-LEAN-31 | `mission-menu/profile` | `mission-menu-test/per-candidate-reading`, Lean value | built |  |
| `profiles` | V-LEAN-31 | `mission-menu/profiles` | `mission-menu-test/per-candidate-reading`, Lean value | built |  |
| `pieces` | V-LEAN-31 | `mission-menu/pieces` | `mission-menu-test/per-candidate-reading`, Lean value | built |  |
| `readingOf` | V-LEAN-31 | `mission-menu/reading-of` | `mission-menu-test/per-candidate-reading`, Lean value | built |  |
| `raw` | V-LEAN-31 | `mission-menu/raw`<br>`mission-menu/rows` | `mission-menu-test/per-candidate-reading`, Lean value | built |  |
| `rows` | V-LEAN-31 | `mission-menu/raw`<br>`mission-menu/rows` | `mission-menu-test/per-candidate-reading`, Lean value | built |  |
| `charge` | V-LEAN-31 | `mission-menu/charge` | `mission-menu-test/five-pattern-bound`, Lean value | built |  |
| `constructionWork` | V-LEAN-31 | `mission-menu/construction-work` | `mission-menu-test/per-candidate-reading`, Lean value | built |  |
| `work` | V-LEAN-31 | `mission-menu/work` | `mission-menu-test/per-candidate-reading`, Lean value | built |  |
| `emptyRows` (theorem) | V-LEAN-31 | `mission-menu/rows` | `mission-record-test/empty-and-outside-domain`, law on fixtures | built |  |

### `SelectionBenefitUnrealised.lean` (unit 13)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Disposition` | V-LEAN-33 | `mission-menu/entry` | `mission-menu-test/unrealised-benefits`, Lean value | built |  |
| `Entry` | V-LEAN-33 | `mission-menu/entry` | `mission-menu-test/unrealised-benefits`, Lean value | built |  |
| `entry` | V-LEAN-33 | `mission-menu/entry` | `mission-menu-test/unrealised-benefits`, Lean value | built | ordinary list excludes an eligible row with no stated benefit; the naming list keeps it |
| `reason` | V-LEAN-33 | `mission-menu/entry` | `mission-menu-test/unrealised-benefits`, Lean value | built | ordinary list excludes an eligible row with no stated benefit; the naming list keeps it |
| `names` | V-LEAN-33 | `mission-menu/benefit-names` | `mission-menu-test/unrealised-benefits`, Lean value | built |  |
| `held` | V-LEAN-33 | `mission-menu/held?` | `mission-menu-test/unrealised-benefits`, Lean value<br>`mission-inputs-test/closed-is-not-delivered`, hand-worked value | built |  |
| `unrealisedMembers` | V-LEAN-53 | `mission-menu/unrealised-members` | `mission-menu-test/unrealised-benefits`, Lean value | built |  |
| `dispose` | V-LEAN-33 | `mission-menu/dispose` | `mission-menu-test/unrealised-benefits`, Lean value<br>`mission-inputs-test/dispositions`, hand-worked value | built | ordinary list excludes an eligible row with no stated benefit; the naming list keeps it |
| `tag` | V-LEAN-33 | `mission-menu/tag` | `mission-menu-test/unrealised-benefits`, Lean value<br>`selection-naming-test/benefit-required-example`, hand-worked value | built (click) | Separate slot for no benefit stated. |
| `tally` | V-LEAN-33 | `mission-menu/tally`<br>`mission-menu/counts` | `mission-menu-test/one-disposition-per-id`, law on fixtures<br>`selection-naming-test/benefit-required-example`, hand-worked value | built (click for counts) | The run records the seven disposition counts, including the ordinary list's unnamed exclusions. |
| `intake` | V-LEAN-33 | `mission-menu/intake` | `mission-menu-test/unrealised-benefits`, Lean value | built |  |
| `total` (theorem) | V-LEAN-33 | `mission-menu/dispose`<br>`mission-menu/tally` | `mission-menu-test/one-disposition-per-id`, law on fixtures | built |  |
| `remaining_iff` (theorem) | V-LEAN-53 | `mission-menu/unrealised-members` | `mission-menu-test/shared-kind`, law on fixtures | built |  |
| `deliveryPreserves` (theorem) | V-LEAN-53 | `mission-menu/entry` | `mission-menu-test/delivery-preserves-peers`, law on fixtures | built | replaces `deliveryRetires` |
| `deliveryKeepsCandidate` (theorem) | V-LEAN-53 | `mission-menu/entry` | `mission-menu-test/delivery-preserves-peers`, law on fixtures<br>`whole-click-test/fresh-peer`, law on fixtures | built |  |

### `SelectionBoundedChoice.lean` (unit 14)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `work` | V-LEAN-34 | `mission-menu/work` | `mission-menu-test/benefit-required`, Lean value | built |  |
| `Full` | V-LEAN-34 | `mission-expanded-record/full`<br>`mission-expanded-record/check` | `mission-expanded-record-test/full-examples`, Lean value<br>`mission-expanded-record-test/full-components`, hand-worked value<br>`mission-expanded-record-test/full-record-edits`, record check<br>`mission-expanded-record-test/full-construction-faults`, record check<br>`mission-live-equivalence-test/live-equivalence`, record check | built | checked on the record, from its account and profiles, by an enumeration separate from `mission-menu/rows`; reported `:not-recorded` where a record has no rows |
| `Refusal` | V-LEAN-34 | `mission-menu/budget-refusal`<br>`mission-choice/bounded-run` | `mission-choice-test/bounded-choice`, Lean refusal | built |  |
| `Bounded.refusesOver` (theorem) | V-LEAN-34 | `mission-menu/budget-refusal`<br>`mission-choice/bounded-run` | `mission-choice-test/bounded-choice`, Lean refusal | built |  |
| `Outcome` | V-LEAN-34 | `mission-choice/bounded-run` | `mission-choice-test/bounded-choice`, Lean value | built |  |
| `Bounded.run` | V-LEAN-34 | `mission-choice/bounded-run` | `mission-choice-test/bounded-choice`, Lean value | built |  |
| `Bounded.sameWithin` (theorem) | V-LEAN-34 | `mission-choice/bounded-run` | `mission-choice-test/bounded-choice`, law on fixtures | built |  |
| `Five.charges` (theorem) | V-LEAN-34 | `mission-menu/charge` | `mission-menu-test/five-pattern-bound`, Lean value | built |  |
| `Five.sharp` (theorem) | V-LEAN-34 | `mission-menu/rows` | `mission-menu-test/five-pattern-bound`, Lean value | built |  |

### `SelectionExplanation.lean` (unit 15)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Input` | V-LEAN-59 | `mission-record/prepare`<br>`mission-expanded-record/full-menu` | `mission-record-test/first-live`, Lean value | built |  |
| `ledger` | V-LEAN-35 | `mission-menu/intake` | `mission-record-test/first-live`, Lean value | built |  |
| `m` | V-LEAN-35 | `mission-menu/menu` | `mission-record-test/first-live`, Lean value | built |  |
| `cost` | V-LEAN-35 | `mission-menu/work` | `mission-record-test/first-live`, Lean value | built |  |
| `Result` | V-LEAN-35 | `mission-choice/bounded-run` | `mission-record-test/first-live`, Lean value | built |  |
| `run` | V-LEAN-35 | `mission-choice/bounded-run` | `mission-record-test/first-live`, Lean value | built |  |
| `Line` | V-LEAN-35 | `mission-record/line` | `mission-record-test/first-live`, Lean value<br>`mission-record-test/valid-fields`, record check | built |  |
| `line` | V-LEAN-35 | `mission-record/line` | `mission-record-test/first-live`, Lean value<br>`mission-record-test/valid-fields`, record check | built |  |
| `lines` | V-LEAN-35 | `mission-record/lines` | `mission-record-test/second-live`, Lean value | built |  |
| `Comparison` | V-LEAN-35 | `mission-record/comparison` | `mission-record-test/first-live`, Lean value<br>`mission-record-test/draw-and-tie`, hand-worked value | built |  |
| `compare` | V-LEAN-35 | `mission-record/comparison` | `mission-record-test/first-live`, Lean value<br>`mission-record-test/draw-and-tie`, hand-worked value | built |  |
| `Explanation` | V-LEAN-35 | `mission-record/write` | `mission-record-test/first-live`, Lean value<br>`mission-record-test/valid-fields`, record check | built |  |
| `write` | V-LEAN-35 | `mission-record/write` | `mission-record-test/first-live`, Lean value<br>`mission-record-test/valid-fields`, record check | built |  |
| `counts` | V-LEAN-35 | `mission-record/counts` | `mission-record-test/first-live`, Lean value | built |  |
| `supports` | V-LEAN-35 | `mission-record/supports` | `mission-record-test/first-live`, Lean value | built |  |
| `groups` | V-LEAN-35 | `mission-record/groups` | `mission-record-test/first-live`, Lean value | built |  |
| `rankStep` | V-LEAN-35 | `mission-choice/order-key`<br>`mission-record/top` | `mission-record-test/rank-reading`, hand-worked value | built |  |
| `readValue` | V-LEAN-59 | `mission-record/read-value` | `mission-record-test/first-live`, Lean value | built |  |
| `components` | V-LEAN-35 | `mission-record/components` | `mission-record-test/first-live`, Lean value | built |  |
| `used` | V-LEAN-35 | `mission-record/used` | `mission-record-test/draw-and-tie`, hand-worked value | built |  |
| `top` | V-LEAN-35 | `mission-record/top` | `mission-record-test/rank-reading`, hand-worked value | built |  |
| `chosen` | V-LEAN-35 | `mission-record/chosen` | `mission-record-test/rank-reading`, hand-worked value | built |  |
| `ranking` | V-LEAN-35 | `mission-record/ranking` | `mission-record-test/first-live`, Lean value<br>`mission-record-test/rank-reading`, hand-worked value | built |  |
| `explain` | V-LEAN-35 | `mission-record/explain` | `mission-record-test/live-inputs`, Lean value | built |  |
| `Valid` | V-LEAN-35 | `mission-record/check` | `mission-record-test/valid-fields`, record check | built | the run checks unit 19's record instead |
| `rankFlags` | V-LEAN-35 | `mission-record/rank-flags` | `mission-record-test/first-live`, Lean value<br>`mission-record-test/rank-reading`, hand-worked value | built |  |
| `rankReadOff` (theorem) | V-LEAN-35 | `mission-record/rank-flags` | `mission-record-test/first-live`, Lean value<br>`mission-record-test/rank-reading`, hand-worked value | built |  |
| `sound` (theorem) | V-LEAN-35 | `mission-record/check` | `mission-record-test/valid-fields`, record check | built | one edit per field, on one record |
| `unique` (theorem) | V-LEAN-35 | `mission-record/check` | `mission-record-test/valid-fields`, record check | built | one edit per field, on one record |
| `complete` (theorem) | V-LEAN-35 | `mission-record/check` | `mission-record-test/first-live`, record check | built |  |

### `SelectionLiveInputs.lean` (unit 16)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `stopScore` | V-LEAN-36 | `mission-record/stop-score` | `mission-record-test/first-live`, Lean value<br>`mission-record-test/live-inputs`, Lean refusal | built |  |
| `stopValue` | V-LEAN-36 | `mission-record/stop-value` | `mission-record-test/stop-value`, Lean value | built | not called: the runs read `:value` from `mission-record/stop-score` |
| `massOrder` (theorem) | V-LEAN-36 | `mission-classes/share`<br>`mission-classes/choose` | `mission-classes-test/temperature-order`, Lean value<br>`mission-classes-test/temperature-order`, law on fixtures<br>`mission-live-equivalence-test/live-equivalence`, law on live inputs | built | Lean values at temperature 1; those at 1/2 and 2 are calculated |
| `Live` | V-LEAN-36 | `mission-record/live?`<br>`mission-expanded-record/live?` | `mission-record-test/live-inputs`, Lean value<br>`mission-expanded-record-test/wrong-stop`, Lean value | built |  |
| `Failure` | V-LEAN-36 | `mission-record/without-record` | `mission-record-test/live-inputs`, Lean refusal | built |  |
| `liveRun` | V-LEAN-36 | `mission-record/live-run` | `mission-record-test/live-inputs`, Lean value | built |  |
| `stopRefusal` (theorem) | V-LEAN-36 | `mission-record/live-run` | `mission-record-test/live-inputs`, Lean refusal | built |  |
| `equalStop` (theorem) | V-LEAN-36 | `mission-choice/eligible` | `mission-choice-test/sealed-draw`, law on fixtures | built |  |
| `stopOne` (theorem) | V-LEAN-36 | `mission-record/stop-score` | `mission-record-test/first-live`, law on fixtures<br>`mission-record-test/live-inputs`, Lean refusal | built |  |

### `SelectionBenefitObservations.lean` (unit 17)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `State` | V-LEAN-37 | `benefit-observations/states` | `benefit-observations-test/state-file`, hand-worked value | built |  |
| `Record` | V-LEAN-37 | `benefit-observations/event` | `benefit-observations-test/sample-and-contrast`, Lean value | built |  |
| `Event` | V-LEAN-37 | `benefit-observations/event` | `benefit-observations-test/sample-and-contrast`, Lean value | built |  |
| `event` | V-LEAN-37 | `benefit-observations/event` | `benefit-observations-test/sample-and-contrast`, Lean value | built |  |
| `Refusal` | V-LEAN-37 | `benefit-observations/check` | `benefit-observations-test/conflicts`, Lean refusal | built |  |
| `check` | V-LEAN-37 | `benefit-observations/check` | `benefit-observations-test/conflicts`, Lean refusal | built |  |
| `unreadCount` | V-LEAN-37 | `benefit-observations/unread-count`<br>`benefit-observations/count-unread-lines` | `benefit-observations-test/unread-count`, hand-worked value | built | **no Lean value**: the Lean defines it as list length and only supplies a 7 |
| `table` | V-LEAN-37 | `benefit-observations/table` | `benefit-observations-test/sample-and-contrast`, Lean value<br>`benefit-observations-test/pair-and-last`, Lean value | built |  |
| `ids` | V-LEAN-37 | `benefit-observations/ids`<br>`benefit-observations/active` | `benefit-observations-test/sample-and-contrast`, Lean value | built |  |
| `active` | V-LEAN-37 | `benefit-observations/ids`<br>`benefit-observations/active` | `benefit-observations-test/sample-and-contrast`, Lean value | built |  |
| `peak` | V-LEAN-37 | `benefit-observations/peak` | `benefit-observations-test/pair-and-last`, Lean value | built |  |
| `bad` | V-LEAN-37 | `benefit-observations/bad` | `benefit-observations-test/conflicts`, Lean refusal | built |  |
| `latest` | V-LEAN-37 | `benefit-observations/latest` | `benefit-observations-test/pair-and-last`, Lean value | built |  |
| `sources` | V-LEAN-37 | `benefit-observations/sources` | `benefit-observations-test/sample-and-contrast`, Lean value | built |  |
| `decode` | V-LEAN-37 | `benefit-observations/decode` | `benefit-observations-test/sample-and-contrast`, Lean value<br>`benefit-observations-test/pair-and-last`, Lean value | built |  |
| `readWith` | V-LEAN-37 | `benefit-observations/read-with` | `benefit-observations-test/conflicts`, Lean refusal<br>`benefit-observations-test/count-law`, Lean value | built | the run uses `mission-run-record/obs` instead (unit 21 `readsDecoded`) |
| `onlyTrue` (theorem) | V-LEAN-37 | `benefit-observations/decode` | `benefit-observations-test/pair-and-last`, law on fixtures | built |  |
| `orderFree` (theorem) | V-LEAN-37 | `benefit-observations/decode`<br>`benefit-observations/sources` | `benefit-observations-test/order-repetition-and-movement`, law on fixtures | built |  |
| `repeated` (theorem) | V-LEAN-37 | `benefit-observations/decode`<br>`benefit-observations/sources` | `benefit-observations-test/order-repetition-and-movement`, law on fixtures | built |  |
| `repeatFree` (theorem) | V-LEAN-37 | `benefit-observations/decode`<br>`benefit-observations/sources` | `benefit-observations-test/order-repetition-and-movement`, law on fixtures | built |  |
| `moved` (theorem) | V-LEAN-37 | `benefit-observations/decode`<br>`benefit-observations/sources` | `benefit-observations-test/order-repetition-and-movement`, law on fixtures | built |  |
| `evidence` (theorem) | V-LEAN-37 | `mission-choice/evid` | `mission-choice-test/reading`, law on fixtures | built |  |
| `numbers` (theorem) | V-LEAN-37 | `mission-choice/update-belief`<br>`mission-choice/read-q` | `benefit-observations-test/count-law`, Lean value<br>`benefit-observations-test/sample-and-contrast`, Lean value | built |  |
| `count` (theorem) | V-LEAN-37 | `mission-choice/update-belief`<br>`mission-choice/read-at` | `benefit-observations-test/count-law`, law on fixtures | built |  |
| `priorCount` (theorem) | V-LEAN-37 | `mission-choice/update-belief`<br>`mission-choice/read-at` | `benefit-observations-test/count-law`, law on fixtures | built |  |
| `decodedCount` (theorem) | V-LEAN-37 | `mission-choice/update-belief`<br>`mission-choice/read-at` | `benefit-observations-test/count-law`, law on fixtures | built |  |

### `SelectionSurvivors.lean` (unit 18)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Order` | V-LEAN-38 | `mission-survivors/step-order` | `mission-survivors-test/orders-and-gates`, hand-worked value | built |  |
| `next` | V-LEAN-38 | `mission-survivors/step-order` | `mission-survivors-test/orders-and-gates`, hand-worked value | built |  |
| `facts` | V-LEAN-38 | `mission-menu/facts` | `mission-survivors-test/unit-twelve`, Lean value | built |  |
| `survivors` | V-LEAN-38 | `mission-survivors/survivors` | `mission-survivors-test/orders-and-gates`, hand-worked value<br>`mission-expanded-record-test/accepted`, Lean value | built |  |
| `lastKey` | V-LEAN-38 | `mission-survivors/last-key` | `mission-survivors-test/orders-and-gates`, hand-worked value | built |  |
| `bestTied` | V-LEAN-38 | `mission-survivors/best-tied` | `mission-survivors-test/unit-twelve`, Lean value<br>`mission-survivors-test/orders-and-gates`, hand-worked value | built |  |
| `canonical` | V-LEAN-38 | `mission-survivors/canonical` | `mission-survivors-test/orders-and-gates`, hand-worked value | built |  |
| `pairs` | V-LEAN-38 | `mission-survivors/pairs` | `mission-survivors-test/unit-twelve`, Lean value | built |  |
| `N` | V-LEAN-38 | `mission-survivors/pairs` | `mission-survivors-test/unit-twelve`, Lean value | built |  |
| `targetPolicy` | V-LEAN-38 | `mission-survivors/target-policy` | `mission-survivors-test/unit-twelve`, Lean value | built |  |
| `pack` | V-LEAN-38 | `mission-survivors/pack`<br>`mission-survivors/expand` | `mission-survivors-test/unit-twelve`, Lean value | built |  |
| `expand` | V-LEAN-38 | `mission-survivors/pack`<br>`mission-survivors/expand` | `mission-survivors-test/unit-twelve`, Lean value | built |  |
| `atTarget` | V-LEAN-38 | `mission-survivors/at-target`<br>`mission-survivors/score-at` | `mission-survivors-test/unit-twelve`, Lean value<br>`mission-survivors-test/singleton`, law on fixtures | built |  |
| `scoreAt` (theorem) | V-LEAN-38 | `mission-survivors/at-target`<br>`mission-survivors/score-at` | `mission-survivors-test/unit-twelve`, Lean value<br>`mission-survivors-test/singleton`, law on fixtures | built |  |
| `keys` | V-LEAN-38 | `mission-choice/code` | `mission-survivors-test/empty-and-twins`, hand-worked value | built |  |
| `work` | V-LEAN-38 | `mission-survivors/work` | `mission-survivors-test/unit-twelve`, Lean value<br>`mission-survivors-test/unit-thirteen`, hand-worked value | built |  |
| `receipt` | V-LEAN-38 | `mission-survivors/receipt` | `mission-survivors-test/unit-twelve`, Lean value | built |  |
| `liveRun` | V-LEAN-38 | `mission-survivors/live-run` | `mission-survivors-test/unit-twelve`, Lean value<br>`mission-survivors-test/observations`, Lean value<br>`mission-live-equivalence-test/live-equivalence`, law on live inputs | built |  |
| `tiedPerm` (theorem) | V-LEAN-38 | `mission-survivors/best-tied` | `mission-survivors-test/reversed-field`, law on fixtures | built |  |
| `orderFree` (theorem) | V-LEAN-38 | `mission-survivors/expand` | `mission-survivors-test/reversed-field`, Lean value | built |  |
| `decisionFree` (theorem) | V-LEAN-38 | `mission-survivors/live-run` | `mission-survivors-test/reversed-field`, Lean value | built |  |
| `forced` (theorem) | V-LEAN-38 | `mission-survivors/target-policy`<br>`mission-survivors/at-target` | `mission-survivors-test/unit-thirteen`, law on fixtures | built |  |
| `singleton` (theorem) | V-LEAN-38 | `mission-survivors/score-at` | `mission-survivors-test/singleton`, law on fixtures | built |  |
| `refusesOver` (theorem) | V-LEAN-38 | `mission-survivors/live-run` | `mission-survivors-test/unit-twelve`, Lean refusal | built |  |
| `sameWithin` (theorem) | V-LEAN-38 | `mission-survivors/live-run` | `mission-survivors-test/unit-twelve`, law on fixtures | built |  |

### `SelectionExpandedExplanation.lean` (unit 19)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Structural` | V-LEAN-39 | `mission-expanded-record/structural` | `mission-expanded-record-test/accepted`, Lean value<br>`mission-expanded-record-test/structural-rows`, hand-worked value | built |  |
| `structural` | V-LEAN-39 | `mission-expanded-record/structural` | `mission-expanded-record-test/accepted`, Lean value<br>`mission-expanded-record-test/structural-rows`, hand-worked value | built |  |
| `Alternative` | V-LEAN-102 | `mission-expanded-record/alternative` | `mission-expanded-record-test/accepted`, Lean value | built |  |
| `alternative` | V-LEAN-102 | `mission-expanded-record/alternative` | `mission-expanded-record-test/accepted`, Lean value | built |  |
| `components` | V-LEAN-39 | `mission-record/components`<br>`mission-expanded-record/alternative` | `mission-expanded-record-test/accepted`, Lean value | built |  |
| `P` | V-LEAN-39 | `mission-survivors/pairs` | `mission-expanded-record-test/accepted`, Lean value | built |  |
| `Result` | V-LEAN-39 | `mission-classes/run`<br>`mission-expanded-record/live-run` | `mission-expanded-record-test/accepted`, Lean value | built | computed by classes (unit 20 `lumpedDecision`) |
| `run` | V-LEAN-39 | `mission-classes/run`<br>`mission-expanded-record/live-run` | `mission-expanded-record-test/accepted`, Lean value | built | computed by classes (unit 20 `lumpedDecision`) |
| `Explanation` | V-LEAN-39 | `mission-expanded-record/write` | `mission-expanded-record-test/accepted`, Lean value<br>`mission-expanded-record-test/validity-fields`, record check | built |  |
| `write` | V-LEAN-39 | `mission-expanded-record/write` | `mission-expanded-record-test/accepted`, Lean value<br>`mission-expanded-record-test/validity-fields`, record check | built |  |
| `ordered` | V-LEAN-39 | `mission-expanded-record/ordered` | `mission-expanded-record-test/structural-rows`, hand-worked value | built |  |
| `reached` | V-LEAN-39 | `mission-expanded-record/reached` | `mission-expanded-record-test/refused`, Lean value | built |  |
| `used` | V-LEAN-39 | `mission-record/used` | `mission-expanded-record-test/accepted`, Lean value | built |  |
| `chosen` | V-LEAN-39 | `mission-record/chosen` | `mission-expanded-record-test/accepted`, Lean value | built |  |
| `compare` | V-LEAN-39 | `mission-expanded-record/comparison` | `mission-expanded-record-test/accepted`, Lean value<br>`mission-expanded-record-test/reached-stages`, hand-worked value | built |  |
| `ranking` | V-LEAN-39 | `mission-expanded-record/ranking` | `mission-expanded-record-test/accepted`, Lean value<br>`mission-expanded-record-test/ranking`, hand-worked value | built |  |
| `added` | V-LEAN-39 | `mission-expanded-record/added`<br>`mission-expanded-record/original` | `mission-expanded-record-test/accepted`, Lean value<br>`mission-expanded-record-test/refused`, Lean value | built |  |
| `original` | V-LEAN-39 | `mission-expanded-record/added`<br>`mission-expanded-record/original` | `mission-expanded-record-test/accepted`, Lean value<br>`mission-expanded-record-test/refused`, Lean value | built |  |
| `explain` | V-LEAN-39 | `mission-expanded-record/explain`<br>`mission-expanded-record/live-run` | `mission-expanded-record-test/accepted`, Lean value<br>`mission-expanded-record-test/wrong-stop`, Lean value | built |  |
| `Valid` | V-LEAN-39 | `mission-expanded-record/check` | `mission-expanded-record-test/validity-fields`, record check<br>`mission-expanded-record-test/wrong-stop`, Lean value | built |  |
| `sound` (theorem) | V-LEAN-39 | `mission-expanded-record/check` | `mission-expanded-record-test/validity-fields`, record check | built | one edit per field, on one record |
| `unique` (theorem) | V-LEAN-39 | `mission-expanded-record/check` | `mission-expanded-record-test/validity-fields`, record check | built | one edit per field, on one record |
| `complete` (theorem) | V-LEAN-39 | `mission-expanded-record/check` | `mission-expanded-record-test/accepted`, record check | built |  |
| `everyTied` (theorem) | V-LEAN-39 | `mission-survivors/pairs`<br>`mission-expanded-record/write` | `mission-expanded-record-test/accepted`, law on fixtures | built |  |
| `noHead` (theorem) | V-LEAN-39 | `mission-expanded-record/live-run` | `mission-expanded-record-test/structural-rows`, law on fixtures | built |  |
| `Alternative.recompute` | V-LEAN-102 | `mission-expanded-record/recompute` | `selection-feasibility-test/feed-and-check`, record check | built | from the recorded key, chance and preference |
| `recorded` (theorem) | V-LEAN-102 | `mission-expanded-record/check` | `selection-feasibility-test/feed-and-check`, record check | built |  |

### `SelectionForecast.lean` (split from unit 20 for the feasibility chance)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Key` | V-LEAN-102 | `mission-classes/label` | `mission-classes-test/one-class`, Lean value<br>`mission-classes-test/larger-total-loses`, Lean value | built |  |
| `firing` | V-LEAN-102 | `mission-classes/firing`<br>`mission-classes/shape` | `mission-classes-test/one-class`, Lean value<br>`mission-classes-test/exact-key-and-uncertified-action`, hand-worked value | built |  |
| `shape` | V-LEAN-102 | `mission-classes/firing`<br>`mission-classes/shape` | `mission-classes-test/one-class`, Lean value<br>`mission-classes-test/exact-key-and-uncertified-action`, hand-worked value | built |  |
| `predictMass` | V-LEAN-102 | `mission-classes/predict-mass` | `mission-classes-test/exact-terms`, hand-worked value | built |  |
| `termsOf` | V-LEAN-102 | `mission-classes/predict-mass`<br>`mission-classes/terms-of` | `mission-classes-test/exact-terms`, hand-worked value | built |  |
| `assess` | V-LEAN-102 | `mission-classes/assess`<br>`mission-classes/evaluate` | `mission-classes-test/one-class`, Lean value<br>`mission-classes-test/first-fault`, Lean refusal | built |  |
| `evaluate` | V-LEAN-102 | `mission-classes/assess`<br>`mission-classes/evaluate` | `mission-classes-test/one-class`, Lean value<br>`mission-classes-test/first-fault`, Lean refusal | built |  |
| `mix` | V-LEAN-102 | `mission-choice/mix` | `selection-feasibility-test/score-table`, Lean value | built | the rest of the law goes to "stop the line" |
| `forecast` | V-LEAN-102 | `mission-classes/forecast` | `selection-feasibility-test/weight-comparisons`, hand-worked value<br>`selection-feasibility-test/score-table`, Lean value | built |  |
| `blocked` (theorem) | V-LEAN-102 | `mission-classes/forecast` | `selection-feasibility-test/id-and-classes`, law on fixtures | built |  |
| `certain` (theorem) | V-LEAN-102 | `mission-classes/forecast` | `selection-feasibility-test/certain`, law on fixtures | built | at chance 1 the law is the old one |

### `SelectionLumped.lean` (unit 20)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `label` | V-LEAN-40 | `mission-classes/label` | `mission-classes-test/one-class`, Lean value<br>`mission-classes-test/larger-total-loses`, Lean value | built |  |
| `I` | V-LEAN-40 | `mission-survivors/pairs` | `mission-classes-test/one-class`, Lean value | built | an index into the pairs |
| `classes` | V-LEAN-40 | `mission-classes/classes` | `mission-classes-test/one-class`, Lean value<br>`mission-classes-test/larger-total-loses`, Lean value | built |  |
| `members` | V-LEAN-40 | `mission-classes/classes` | `mission-classes-test/one-class`, Lean value<br>`mission-classes-test/larger-total-loses`, Lean value | built |  |
| `size` | V-LEAN-40 | `mission-classes/classes` | `mission-classes-test/one-class`, Lean value<br>`mission-classes-test/larger-total-loses`, Lean value | built |  |
| `weight` | V-LEAN-40 | `mission-classes/class-trial` | `mission-classes-test/larger-total-loses`, Lean value<br>`mission-classes-test/all-admitted-enter-z`, hand-worked value | built | formed inside the engine's trial, not stored separately |
| `Z` | V-LEAN-102 | `mission-classes/class-trial` | `mission-classes-test/larger-total-loses`, Lean value<br>`mission-classes-test/all-admitted-enter-z`, hand-worked value | built | formed inside the engine's trial, not stored separately |
| `value` | V-LEAN-40 | `mission-classes/evaluate` | `mission-classes-test/larger-total-loses`, Lean value | built |  |
| `g` | V-LEAN-102 | `mission-classes/evaluate` | `mission-classes-test/larger-total-loses`, Lean value | built |  |
| `share` | V-LEAN-102 | `mission-classes/share` | `mission-classes-test/larger-total-loses`, Lean value | built |  |
| `fault` | V-LEAN-40 | `mission-classes/fault` | `mission-classes-test/first-fault`, Lean refusal | built |  |
| `choose` | V-LEAN-102 | `mission-classes/choose` | `mission-classes-test/one-class`, Lean value<br>`mission-classes-test/larger-total-loses`, Lean value | built |  |
| `lumpedWork` | V-LEAN-40 | `mission-classes/lumped-work` | `mission-classes-test/one-class`, hand-worked value | built | kept outside the Lean record, by ruling. The 68 is from the unit's report |
| `run` | V-LEAN-40 | `mission-classes/run` | `mission-classes-test/one-class`, Lean value | built | **differs by ruling:** the budget test and receipt use unit 18's `work` |
| `scoredBy` (theorem) | V-LEAN-40 | `mission-classes/evaluate` | `mission-classes-test/one-class`, law on fixtures<br>`mission-live-equivalence-test/live-equivalence`, law on live inputs | built |  |
| `sameScore` (theorem) | V-LEAN-40 | `mission-classes/evaluate` | `mission-classes-test/one-class`, law on fixtures | built |  |
| `sameTerms` (theorem) | V-LEAN-40 | `mission-classes/terms-of`<br>`mission-classes/minimum` | `mission-classes-test/exact-terms`, law on fixtures | built |  |
| `partition` (theorem) | V-LEAN-40 | `mission-classes/classes` | `mission-classes-test/one-class`, law on fixtures | built |  |
| `lumpedMass` (theorem) | V-LEAN-40 | `mission-classes/share` | `mission-classes-test/expanded-equivalence`, law on fixtures<br>`mission-live-equivalence-test/live-equivalence`, law on live inputs | built |  |
| `classMass` (theorem) | V-LEAN-40 | `mission-classes/share`<br>`mission-expanded-record/certified?` | `mission-classes-test/larger-total-loses`, law on fixtures<br>`mission-expanded-record-test/validity-fields`, record check | built |  |
| `prefers` (theorem) | V-LEAN-40 | `mission-classes/minimum` | `mission-classes-test/larger-total-loses`, law on fixtures | built |  |
| `lumpedDecision` (theorem) | V-LEAN-40 | `mission-classes/choose` | `mission-classes-test/expanded-equivalence`, law on fixtures<br>`mission-live-equivalence-test/live-equivalence`, law on live inputs | built |  |
| `workLe` (theorem) | V-LEAN-40 | `mission-classes/lumped-work` | `mission-classes-test/one-class`, law on fixtures | built |  |
| `sameRun` (theorem) | V-LEAN-40 | `mission-classes/run` | `mission-classes-test/expanded-equivalence`, law on fixtures<br>`mission-live-equivalence-test/live-equivalence`, law on live inputs | built |  |
| `chanceAt` | V-LEAN-102 | `mission-classes/prepare` | `selection-feasibility-test/id-and-classes`, Lean value | built | by mission id; `:chance` on each scored row |
| `ClassKey`, `classOf` | V-LEAN-102 | `mission-classes/class-of`<br>`mission-classes/prepare` | `selection-feasibility-test/id-and-classes`, Lean value<br>`selection-feasibility-test/mixed-chances`, hand-worked value | built | label and chance together; where a class mixes named and unnamed missions it is split again, for `WholeClickUnnamed.habit` |

### `SelectionRunRecord.lean` (unit 21)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Raw` | V-LEAN-102 | `mission-inputs/assemble`<br>`mission-inputs/read-inputs!` | `mission-run-record-test/first-and-second`, Lean value<br>`mission-inputs-test/raw-slice`, hand-worked value | built |  |
| `Account` | V-LEAN-41 | `mission-run-record/dispose` | `mission-run-record-test/first-and-second`, Lean value | built |  |
| `dispose` | V-LEAN-41 | `mission-run-record/dispose` | `mission-run-record-test/first-and-second`, Lean value | built | ordinary by default; naming expressly asks for the wide list |
| `Evidence` | V-LEAN-41 | `mission-run-record/evidence` | `mission-run-record-test/publication`, Lean value | built |  |
| `evidence` | V-LEAN-41 | `mission-run-record/evidence` | `mission-run-record-test/publication`, Lean value | built |  |
| `Conflict` | V-LEAN-41 | `mission-run-record/conflicts` | `mission-run-record-test/decoder`, Lean value | built |  |
| `conflicts` | V-LEAN-41 | `mission-run-record/conflicts` | `mission-run-record-test/decoder`, Lean value | built |  |
| `Context` | V-LEAN-41 | `mission-run-record/context` | `mission-run-record-test/decoder`, hand-worked value<br>`mission-run-record-test/validity`, record check | built |  |
| `context` | V-LEAN-41 | `mission-run-record/context` | `mission-run-record-test/decoder`, hand-worked value<br>`mission-run-record-test/validity`, record check | built |  |
| `full` | V-LEAN-59 | `mission-expanded-record/full`<br>`mission-expanded-record/check`<br>`mission-run-record/check` | `mission-expanded-record-test/full-examples`, Lean value<br>`mission-expanded-record-test/full-components`, hand-worked value<br>`mission-expanded-record-test/full-record-edits`, record check<br>`mission-expanded-record-test/full-construction-faults`, record check<br>`mission-live-equivalence-test/live-equivalence`, record check | built | as unit 14 `Full` |
| `Contributors` | V-LEAN-41 | `mission-run-record/contributors` | `mission-run-record-test/first-and-second`, Lean value | built |  |
| `contributors` | V-LEAN-59 | `mission-run-record/contributors` | `mission-run-record-test/first-and-second`, Lean value | built |  |
| `RunRecord` | V-LEAN-41 | `mission-run-record/run` | `mission-run-record-test/first-and-second`, Lean value<br>`mission-run-record-test/publication`, Lean value<br>`mission-run-record-test/decoder`, Lean value<br>`mission-run-record-test/stop-before-budget`, Lean value | built |  |
| `run` | V-LEAN-41 | `mission-run-record/run` | `mission-run-record-test/first-and-second`, Lean value<br>`mission-run-record-test/publication`, Lean value<br>`mission-run-record-test/decoder`, Lean value<br>`mission-run-record-test/stop-before-budget`, Lean value | built | ordinary by default; naming expressly asks for the wide list |
| `obs` | V-LEAN-59 | `mission-run-record/obs` | `mission-run-record-test/first-and-second`, Lean value | built |  |
| `ignored` | V-LEAN-59 | `mission-run-record/ignored` | `mission-run-record-test/decoder`, Lean value | built |  |
| `failure` | V-LEAN-59 | `mission-run-record/failure` | `mission-run-record-test/decoder`, Lean value<br>`mission-run-record-test/unpicked-and-ignored`, hand-worked value | built |  |
| `code` | V-LEAN-41 | `mission-run-record/code`<br>`mission-menu/code` | `mission-run-record-test/first-and-second`, Lean value | built |  |
| `cs` | V-LEAN-41 | `mission-menu/rows` | `mission-run-record-test/first-and-second`, Lean value | built |  |
| `pol` | V-LEAN-41 | `mission-menu/compile-policy` | `mission-run-record-test/first-and-second`, Lean value | built |  |
| `menu` | V-LEAN-102 | `mission-menu/build`<br>`mission-choice/menu-inputs` | `mission-run-record-test/first-and-second`, Lean value | built | Built from the account of the list the run was given. |
| `input` | V-LEAN-41 | `mission-run-record/decoded-inputs`<br>`mission-expanded-record/full-menu` | `mission-run-record-test/first-and-second`, Lean value | built |  |
| `stop` | V-LEAN-41 | `mission-run-record/stop` | `mission-run-record-test/stop-before-budget`, Lean value | built |  |
| `stopped` | V-LEAN-41 | `mission-run-record/stopped` | `mission-run-record-test/stop-before-budget`, Lean value | built |  |
| `finish` | V-LEAN-41 | `mission-run-record/finish` | `mission-run-record-test/first-and-second`, Lean value | built |  |
| `numbered` | V-LEAN-74 | `mission-run-record/numbered` | `mission-inputs-test/relations-and-rank`, hand-worked value<br>`whole-click-test/renumbered`, Lean value | built | keyed by mission id, not by number |
| `missingTarget` (theorem) | V-LEAN-74 | `mission-run-record/numbered` | `mission-inputs-test/relations-and-rank`, law on fixtures | built | a target with no mission |
| `ending` (theorem) | V-LEAN-74 | `mission-run-record/numbered` | `whole-click-test/renumbered`, law on fixtures | built |  |
| `sameEnding` (theorem) | V-LEAN-74 | `mission-run-record/numbered` | `whole-click-test/renumbered`, law on fixtures | built |  |
| `reordered` (theorem) | V-LEAN-74 | `mission-run-record/numbered` | `whole-click-test/renumbered`, law on fixtures | built | one permuted roster |
| `Valid` | V-LEAN-41 | `mission-run-record/check` | `mission-run-record-test/validity`, record check<br>`selection-naming-test/intended-list-is-checked`, record check | built (click record) | The caller supplies the list. The checker rebuilds the matching account and expanded record. |
| `stage` | V-LEAN-41 | `mission-run-record/stage` | `mission-run-record-test/first-and-second`, Lean value<br>`mission-run-record-test/publication`, Lean value | built |  |
| `selected` | V-LEAN-41 | `mission-run-record/selected` | `mission-run-record-test/first-and-second`, Lean value | built |  |
| `complete` (theorem) | V-LEAN-41 | `mission-run-record/check` | `mission-run-record-test/first-and-second`, record check | built |  |
| `agrees` (theorem) | V-LEAN-41 | `mission-run-record/check` | `mission-run-record-test/first-and-second`, record check | built |  |
| `unique` (theorem) | V-LEAN-41 | `mission-run-record/check` | `mission-run-record-test/validity`, record check | built | one edit per field, on four records |
| `exactlyOne` (theorem) | V-LEAN-41 | `mission-run-record/stage` | `mission-run-record-test/publication`, law on fixtures<br>`mission-run-record-test/decoder`, law on fixtures | built |  |
| `sound` (theorem) | V-LEAN-41 | `mission-run-record/selected` | `mission-run-record-test/first-and-second`, law on fixtures | built |  |
| `readsDecoded` (theorem) | V-LEAN-59 | `mission-run-record/obs`<br>`mission-run-record/decoded-inputs` | `mission-run-record-test/first-and-second`, law on fixtures | built |  |
| `names` | V-LEAN-59 | `mission-menu/benefit-names` | `mission-run-record-test/first-and-second`, Lean value | built | replaces `links` |
| `own` | V-LEAN-59 | `mission-run-record/own` | `mission-run-record-test/foreign-reading-and-once`, Lean value | built |  |
| `reports` | V-LEAN-59 | `mission-run-record/reports` | `mission-run-record-test/foreign-reading-and-once`, Lean value<br>`whole-click-test/dated-and-undated`, law on fixtures | built |  |
| `oneReport` (theorem) | V-LEAN-59 | `mission-run-record/reports` | `mission-run-record-test/foreign-reading-and-once`, law on fixtures | built |  |
| `relevant`, `conflictLabel` | V-LEAN-71 | `mission-run-record/relevant` | `mission-run-record-test/conflict-labels`, Lean value (`Example.conflictingBenefit`, `Example.splitBenefits`) and hand-worked values | built | the benefit named is the first whose own records disagree; if none does, the first one mentioned at that time |
| `numberedChance` | V-LEAN-102 | `mission-run-record/numbered-chance` | `selection-feasibility-test/id-and-classes`, Lean value | built | by mission id, not by number |
| `chanceById` (theorem) | V-LEAN-102 | `mission-run-record/numbered-chance` | `selection-feasibility-test/id-and-classes`, law on fixtures | built |  |
| `recordedChance` (theorem) | V-LEAN-102 | `mission-run-record/check` | `selection-feasibility-test/id-and-classes`, law on fixtures<br>`selection-feasibility-test/feed-and-check`, record check | built | the record alone does not prove a chance; the check starts from the saves of before the click |
| `sameChoice` (theorem) | V-LEAN-102 | `mission-run-record/run` | `selection-feasibility-test/certain`, law on fixtures | built |  |
| `outcomeAt` (theorem) | V-LEAN-167 | `mission-run-record/run` | `selection-learned-preference-test/learned-book-can-change-selection`, law on fixtures | built (click) | The same rule compares each candidate with stop at the current preference. |

### `SelectionMissionEvidence.lean`

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Lookup` | V-LEAN-59 | `mission-choice/menu-inputs` | `mission-choice-test/reading`, hand-worked value | built | mission id with benefit key |
| `readFor` | V-LEAN-59 | `mission-choice/read-for` | `mission-choice-test/reading`, Lean value | built |  |
| `missionInputs` | V-LEAN-59 | `mission-choice/menu-inputs` | `mission-classes-test/unnamed-prior`, hand-worked value<br>`whole-click-test/after-first-and-peers`, Lean value | built |  |
| `missionMenu` | V-LEAN-59 | `mission-menu/build`<br>`mission-choice/menu-inputs` | `whole-click-test/after-first-and-peers`, Lean value | built |  |
| `singlePending` (theorem) | V-LEAN-59 | `mission-choice/read-for` | `mission-choice-test/reading`, Lean value<br>`mission-run-record-test/typing-supplies-one-pending-report`, law on fixtures | built |  |
| `setPending` (theorem) | V-LEAN-59 | `mission-choice/read-for` | `mission-choice-test/reading`, Lean value<br>`mission-run-record-test/set-and-unnamed-readings`, law on fixtures | built |  |

### `SelectionFeasibilityCore.lean`

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `prior` | V-LEAN-107 | `selection-feasibility/prior` | `selection-feasibility-test/exact-belief`, Lean value | built | nothing, a useful part, all: 1/3 each; provisional |
| `likelihood` | V-LEAN-107 | `selection-feasibility/likelihood` | `selection-feasibility-test/exact-belief`, Lean value | built | the provisional 9/10 instrument |
| `channel` | V-LEAN-107 | `selection-feasibility/likelihood` | `selection-feasibility-test/exact-belief`, Lean value | built (click) | The test constructs the channel row from the likelihood for each outcome. |
| `belief` | V-LEAN-107 | `selection-feasibility/belief` | `selection-feasibility-test/exact-belief`, Lean value | built |  |
| `chance` | V-LEAN-107 | `selection-feasibility/chance` | `selection-feasibility-test/exact-belief`, Lean value | built | a useful part counts as fully as all of it; fresh 2/3, one failure 2/11, two 2/83 |
| `order` (theorem) | V-LEAN-107 | `selection-feasibility/belief` | `selection-feasibility-test/exact-belief`, law on fixtures | built |  |
| `nowhere` | V-LEAN-107 | `selection-feasibility/nowhere` | `selection-feasibility-test/weight-comparisons`, hand-worked value | built | 0.3, provisional; the record gives the weights at which two comparisons turn |
| `preference` | V-LEAN-107 | `selection-feasibility/preference` | `selection-feasibility-test/score-table`, Lean value | built | weights 11, 7, 1, 0.3, 3 |
| `stop` | V-LEAN-107 | `mission-record/stop-score` | `selection-feasibility-test/score-table`, Lean value | built | log(223/30) at the starting preference |
| `failedAny` (theorem) | V-LEAN-107 | `mission-classes/evaluate` | `selection-feasibility-test/score-table`, law on fixtures<br>`selection-feasibility-test/failed-alone`, law on fixtures | built |  |

### `SelectionFeasibilityTrail.lean`

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Attempt` | V-LEAN-160 | `selection-feasibility/observation` | `selection-feasibility-test/retyped-statement-counts-at-the-same-revision`, Lean value | built (click) | Fills use row, statement and work revision. Reports use row, worker and receipt. |
| `observation` | V-LEAN-157 | `selection-feasibility/observation` | `selection-feasibility-test/retyped-statement-counts-at-the-same-revision`, Lean value<br>`selection-feasibility-test/counts-new-fill-and-refuses-old-form`, record check | built (click) | Reads the statement with the fill. Naming contributes no reading. Malformed statements get a named refusal. |
| `scan` | V-LEAN-160 | `selection-feasibility/scan` | `selection-feasibility-test/retyped-statement-counts-at-the-same-revision`, Lean value | built (click) | One result per key. A corrected statement can count again on the same revision. |
| `readings` | V-LEAN-160 | `selection-feasibility/readings` | `selection-feasibility-test/first-result-only`, law on fixtures | built (click) | Projects observations in trail order. |
| `read` | V-LEAN-107 | `selection-feasibility/belief` | `selection-feasibility-test/exact-belief`, Lean value | built | no function of its own |
| `fromSave` | V-LEAN-160 | `selection-feasibility/from-save` | `selection-feasibility-test/next-choice`, Lean value | built (click) | The ordinary and wide choices read the saved chance. |
| `silent`, `returned`, `duplicate` (theorems) | V-LEAN-160 | `selection-feasibility/scan` | `selection-feasibility-test/first-result-only`, law on fixtures | built |  |

### `SelectionFeasibility.lean` and `SelectionFeasibilityClicks.lean`, examples (V-LEAN-107)

- `failedAgain`, `reportAgain`: `next-click-after-result` whole_click_test; the only mission, after one failure: the next click stops.
- `Clicks.first`, `failedFirst`, `afterFailure`, `afterOperator`: `next-choice` selection_feasibility_test; the peer is chosen.
- `Clicks.OpenRow.histories`, `values`, `again`: `operator-left` selection_feasibility_test and `open-row` whole_click_test; 2/3, 18/19, 2/3, 2/11, then stop.
- The whole-click entries in claude-78's section have their own revision pins. The trail rows above cover the current key. One prior failure followed by a pass on the corrected statement at the same work revision gives 2/3 by `Clicks.statementKey` (V-LEAN-124 and V-LEAN-160), `SelectionFeasibility.order` and `Clicks.dropped`. Repeating the result on the same statement keeps the first result.

### `SelectionBenefitRequired.lean`

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `revise` | not determined | `mission-menu/entry-on` | `selection-naming-test/benefit-required-example`, Lean value | built (click) | The ordinary account marks an otherwise eligible unnamed mission as no benefit stated. |

### `WholeClickUnnamed.lean`

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `entry` | V-LEAN-59 | `mission-menu/entry-on` | `mission-menu-test/unnamed-dispositions`, hand-worked value | built (reader) | The wide account keeps an unnamed candidate's field disposition. |
| `dispose` | V-LEAN-59 | `mission-menu/dispose`<br>`mission-run-record/dispose` | `whole-click-test/fixture-click3`, Lean value<br>`mission-menu-test/unnamed-dispositions`, hand-worked value | built (reader) | For the naming list. Ordinary choice and skim use the benefit-required list. |
| `menu` | V-LEAN-107 | `mission-menu/build`<br>`mission-choice/menu-inputs` | `mission-choice-test/candidate-reading`, Lean value | built (reader) | A picked unnamed target reads the uniform prior. |
| `run` | V-LEAN-107 | `mission-run-record/run`<br>`mission-run-record/check` | `selection-naming-test/intended-list-is-checked`, record check | built (reader) | The caller supplies the list. A run or embedded explanation on the other list can be refused. |
| `lookup` | V-LEAN-59 | `whole-click/lookup-in` | `selection-naming-test/alone-naming-selects-the-unnamed-mission`, hand-worked value | built (reader) | The wide decision uses this lookup on the list that numbered the target. The public lookup and lookup-uses-the-runs-list cover the ordinary list. |
| `hand` | V-LEAN-171 | `whole-click/row-to-start`<br>`whole-click/decision-for-row`<br>`selection-naming/mixed-handoff` | `selection-skim-test/selected-start-and-individual-matching`, hand-worked value<br>`selection-naming-test/mixed-handoff-keeps-the-callers-fact`, hand-worked value | built (reader) | Checks the selected row, prepares the start and reads the plan. The ordinary decision tests the shared start checks. A mixed roster uses the single fact. |
| `decide` | V-LEAN-167 | `selection-naming/naming-choice`<br>`whole-click/decide-on` | `selection-naming-test/mixed-unnamed-with-a-judged-list-and-no-fact`, hand-worked value | built (reader) | Wide choice is used to see whether naming is needed. |

### `WholeClickNaming.lean`

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `retained` | V-LEAN-157 | `saved-name/retained` | `saved-name-test/changed-typed`, Lean value | built (reader) | Keeps the original reading of a typed or filled row. |
| `holdsFor` | V-LEAN-157 | `saved-name/holds-for` | `saved-name-test/changed-untyped`, Lean value | built (reader) | Checks the pin and retained reading. The test reaches it through origin and read-row. |
| `purposeAt` | V-LEAN-157 | `saved-name/purpose-at` | `saved-name-test/purpose-answer-backs-link`, hand-worked value | built (briefing and operator answer) | Reads the purpose finding at its saved position. The reader reaches the private purpose-reading helper through the saved-link check. |
| `backs` | V-LEAN-157 | `saved-name/backs`<br>`saved-name/supports-link?` | `saved-name-test/saved-b-positive`, Lean value<br>`saved-name-test/purpose-answer-backs-link`, hand-worked value | built (reader) | Requires evidence for the saved link. The reader uses supports-link?, which the public backs wrapper also calls. |
| `waiting` | V-LEAN-157 | `saved-name/waiting?` | `saved-name-test/waiting-for-purpose`, Lean value | built (reader) | A finding on the current text counts once. |
| `origin` | V-LEAN-157 | `saved-name/origin` | `saved-name-test/file-name-wins`, hand-worked value<br>`saved-name-test/purpose-answer-backs-link`, hand-worked value | built (reader) | Tracks file, naming or operator evidence beside the row. |
| `readRow` | V-LEAN-157 | `saved-name/read-row` | `saved-name-test/saved-b-positive`, Lean value<br>`saved-name-test/unbacked`, hand-worked value | built (reader) | Reads the saved link with its evidence. An unbacked link leaves the row as it was. |
| `ready` | V-LEAN-157 | `selection-naming/ready` | `selection-naming-test/saved-b-positive-second`, Lean value<br>`selection-naming-test/malformed-save-stops-selection`, record check | built (reader) | Projects saved names into the roster before pricing a skim or choosing. |
| `stillOpen` | V-LEAN-157 | `saved-name/still-open?`<br>`saved-name/open-purpose` | `saved-name-test/open-purpose-stays-answerable`, hand-worked value<br>`saved-name-test/open-purpose-newest`, hand-worked value | built (operator answer) | Tests cover still-open? through open-purpose, which finds the latest eligible purpose finding. |
| `canName` | V-LEAN-157 | `saved-name/can-name?` | `saved-name-test/can-name-after-naming`, Lean value | built (operator answer) | Checks a proposed operator answer. |
| `refusedOn` | V-LEAN-157 | `saved-name/refused-on` | `saved-name-test/refused-on-first-occurrence`, hand-worked value<br>`saved-name-test/barred-only-after-review`, hand-worked value | built (reader) | A prior reviewed refusal bars a name for the pinned text. |
| `awaiting` | V-LEAN-157 | `selection-naming/awaiting` | `selection-naming-test/awaiting-purpose`, Lean value<br>`click-dispatch-test/waiting-count-is-given-the-file-roster`, hand-worked value | built (reader) | Lists pending purposes using the original roster and updated saves. |
| `naming` | V-LEAN-157 | `selection-naming/naming-choice`<br>`click-dispatch/naming-turn` | `click-dispatch-test/naming-is-the-entire-turn`, Lean value | built (reader) | Selection hands off to the frame for the naming turn. |

### `SelectionSkim.lean`

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `r` | V-LEAN-116 | `selection-skim/r` | `selection-skim-test/readings`, Lean value | built (reader) | Probability of yes. |
| `after` | V-LEAN-116 | `selection-skim/after` | `selection-skim-test/readings`, Lean value | built (reader) | Chance conditional on the answer. |
| `move` | V-LEAN-116 | `selection-skim/move` | `selection-skim-test/readings`, Lean value | built (reader) | An inconclusive reading preserves the chance. |
| `cost` | V-LEAN-167 | `selection-skim/cost` | `selection-skim-test/examples`, Lean value | built (reader) | Uses the preference of the run. |
| `scored` (theorem) | V-LEAN-167 | `selection-skim/score-table`<br>`selection-skim/cost` | `selection-skim-test/three-firstRead-peerAfterNo-and-bounded`, law on fixtures | built (reader) | The fixture exercises the row scores through skim-next and skim-fields. |
| `step` | V-LEAN-167 | `selection-skim/after-best`<br>`selection-skim/changed-scores` | `selection-skim-test/three-firstRead-peerAfterNo-and-bounded`, Lean value | built (reader) | The hypothetical answer changes the asked mission’s chance. Every row for that mission is then repriced. |
| `stopAt` | V-LEAN-167 | `selection-skim/account`<br>`mission-record/stop-score` | `selection-learned-preference-test/skim-uses-the-learned-stop`, law on fixtures | built (reader) | Uses stop from the same run as the menu. |
| `best` | V-LEAN-167 | `selection-skim/best` | `selection-skim-test/examples`, Lean value | built (reader) | The minimum includes stop. |
| `price` | V-LEAN-167 | `selection-skim/price`<br>`selection-skim/after-best` | `selection-skim-test/examples`, Lean value | built (reader) | Weights the best of the full menu after yes and after no. |
| `bids` | V-LEAN-167 | `selection-skim/bids` | `selection-skim-test/noGain-nobody-missingScore-and-skipped`, Lean refusal | built (reader) | Only strict gains. |
| `leaders` | V-LEAN-167 | `selection-skim/leaders` | `selection-skim-test/peers-prices-tied-and-rankedFirst`, Lean value | built (reader) | Unseparated prices with no exact equality yield a build refusal. |
| `ranked` | V-LEAN-167 | `selection-skim/ranked` | `selection-skim-test/peers-prices-tied-and-rankedFirst`, Lean value | built (reader) | Read ranks only among equal price leaders. |

### `WholeClickSkim.lean`

V-LEAN-174 verified P-NB-3 at this pin. Its additions changed none of the statements listed here.

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `account` | V-LEAN-145 | `selection-skim/account` | `selection-skim-test/selected-start-and-individual-matching`, hand-worked value | built (reader) | Uses the ordinary run, including its start refusals. |
| `matching` | V-LEAN-145 | `selection-skim/matching?` | `selection-skim-test/noGain-nobody-missingScore-and-skipped`, Lean refusal | built (reader) | Checks both readings against the pin. |
| `admitted` | V-LEAN-145 | `selection-skim/admitted?` | `selection-skim-test/selected-start-and-individual-matching`, hand-worked value | built (reader) | A missing draw is the one decision refusal the skim can resolve. |
| `available` | V-LEAN-145 | `selection-skim/available`<br>`selection-skim/matches?` | `selection-skim-test/selected-start-and-individual-matching`, hand-worked value | built (reader) | Only individually eligible, current readings enter the pool. |
| `cite` | V-LEAN-145 | `selection-skim/cite` | `selection-skim-test/example-firstRead-once-and-savedFirst`, Lean value | built (reader) | The cited failure keeps its original saved position. |
| `initial` | V-LEAN-145 | `selection-skim/skim-pool` | `selection-naming-test/ordinary-skim-pool`, hand-worked value | built (reader) | The skim pool uses only the ordinary mission list. |
| `request` | V-LEAN-145 | `selection-skim/request` | `selection-skim-test/example-firstRead-once-and-savedFirst`, Lean value | built (reader) | Builds the question in mission row order. |
| `next` | V-LEAN-145 | `selection-skim/skim-next` | `selection-skim-test/second-question-after-no`, law on fixtures<br>`selection-skim-test/lowest-needs-equality-or-separation`, hand-worked value | built (reader) | Recomputes the best question after each answer. |
| `skipped` | V-LEAN-145 | `selection-skim/skim-skipped` | `selection-skim-test/noGain-nobody-missingScore-and-skipped`, Lean refusal | built (reader) | Names stale and unpinned readings. |
| `handoff` | V-LEAN-145 | `selection-skim/skim-handoff` | `selection-skim-test/peers-prices-tied-and-rankedFirst`, Lean value<br>`click-dispatch-test/tied-questions-clear-the-draw-for-both-decisions`, hand-worked value | built (reader) | A tie clears the draw before deciding again. |
| `dispatch` | V-LEAN-157 | `selection-naming/naming-choice`<br>`click-dispatch/after-readings` | `selection-naming-test/wider-stops-ordinary-still-chooses`, Lean value<br>`click-dispatch-test/a-mixed-list-keeps-the-judged-list-for-ordinary-work`, law on fixtures | built (reader) | When naming takes no turn, decide fresh on the ordinary list with saved names still read in. |

### `WholeClick.lean`

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `ClickInputOn.fed` | V-LEAN-167 | `whole-click/ready`<br>`mission-run-record/supplied` | `selection-learned-preference-test/ready-replaces-after-feed`, law on fixtures<br>`selection-learned-preference-test/check-requires-the-used-preference`, record check | built (click) | Read the feasibility trail first, then the preference book. The run carries the resulting table. `selection-naming-test/malformed-save-precedes-malformed-preferences` separately tests the Clojure refusal order. |
| `currentPreference` (theorem) | V-LEAN-167 | `whole-click/ready`<br>`learned-preferences/selection-preference` | `selection-learned-preference-test/ready-reads-the-book`, Lean value | built (click) | Select from the book or the starting weights. |
| `skimNote` | V-LEAN-167 | `selection-skim/skim-fields` | `selection-skim-test/three-firstRead-peerAfterNo-and-bounded`, Lean value<br>`selection-learned-preference-test/skim-uses-the-learned-stop`, law on fixtures | built (reader) | Stores the price, both conditional minima, the prior and the pre-rank tie. |
| `readBase` | V-LEAN-145 | `selection-skim/read-base` | `selection-skim-test/example-firstRead-once-and-savedFirst`, Lean value | built (reader) | The question uses the save itself before refreshing a start. |
| `replayPreferences` (theorem) | V-LEAN-167 | `whole-click/preference-at`<br>`learned-preferences/carry` | `whole-click-test/preference-checkpoints-and-ordered-learning`, law on fixtures<br>`learned-preferences-test/replay-across-clicks`, law on fixtures | built (click and standalone) | The click learns from the ordered moves, then the wait, then the ending. The standalone carry folds supplied events. |

### `LifecyclePreferenceTable.lean`

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Book` | V-LEAN-167 | `learned-preferences/book-error` | `learned-preferences-test/damaged-book-and-events-refused`, record check | built (click) | Names malformed persisted books. |
| `initial` | V-LEAN-167 | `learned-preferences/initial-book` | `learned-preferences-test/starting-tables`, Lean value | built (click) | Initial upper and lower counts. |
| `observe` | V-LEAN-167 | `learned-preferences/observe` | `learned-preferences-test/one-reading-per-id`, law on fixtures<br>`learned-preferences-test/failures-guarded`, Lean value | built (click) | A receipt counts once. Guarded readings leave weights unchanged. |
| `closeClick` | V-LEAN-167 | `learned-preferences/close-click` | `learned-preferences-test/stop-class-guarded`, law on fixtures<br>`learned-preferences-test/omission-tallies`, hand-worked value | built (click) | A separate click id can teach an ending. |
| `upperC` | V-LEAN-167 | `learned-preferences/upper-preference` | `learned-preferences-test/starting-tables`, Lean value | built (standalone) | Normalises the upper counts. |
| `selectionC` | V-LEAN-167 | `learned-preferences/selection-preference` | `learned-preferences-test/focused-delivery-and-low-pass`, Lean value | built (click) | Feeds mission choice, stop and skim from one table. |
| `lowerC` | V-LEAN-167 | `learned-preferences/lower-preference` | `learned-preferences-test/focused-delivery-and-low-pass`, Lean value | built (standalone) | Lower preference as a vector. Work uses the projected readout below. |
| `project` | V-LEAN-167 | `learned-preferences/project` | `lifecycle-live-preference-test/starting-readout`, Lean value<br>`whole-click-test/second-row-reads-the-final-verdict`, law on fixtures | built (click) | Projects the learned book onto the work state. |
| `Readout.preference` | V-LEAN-167 | `learned-preferences/readout-preference` | `lifecycle-live-preference-test/starting-readout`, Lean value<br>`whole-click-test/second-row-reads-the-final-verdict`, law on fixtures | built (click) | Readout in the hole choice's observation order. |

### `LifecycleGuardedPreference.lean`

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `seed` | V-LEAN-167 | `learned-preferences/initial-book` | `learned-preferences-test/starting-tables`, Lean value | built (click) | Seed the two learned tables. |
| `update` | V-LEAN-167 | `learned-preferences/record-cell` | `learned-preferences-test/failures-guarded`, Lean value<br>`learned-preferences-test/waits-guarded`, Lean value | built (click) | The guarded event goes into history without changing its count. |

### `LifecyclePreferenceLearning.lean`

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `drift` | V-LEAN-167 | `learned-preferences/drift` | `learned-preferences-test/focused-delivery-and-low-pass`, hand-worked value | built (standalone) | The Clojure returns only the change in each preference entry. The Lean also gives a KL distance. |

### `PatternUse.lean`

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Work.key` | V-LEAN-160 | `pattern-use/work-key` | `pattern-use-test/first-key-and-latest-matching-installation`, law on fixtures | built (briefing) | The briefing’s usage ledger keys fills by row, statement and work revision. This path is outside click!. |

### `DarkTower/AIF/RationalCheckTrial.lean`

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `QSame` | not determined | `trial/check-exact-chain`<br>`run-record/check-run-valid` | `trial-test/record-w-is-observation-by-state-and-policy-reorder-fails-qsame`, record check | built (click record) | Checks the same A, B, D, W, C, E, beta0 and policies across the stored steps of one trial. |
| `QRunState` | not determined | `run-record/check-run-valid` | `trial-test/handed-d-preserves-counts-and-learns-from-its-own-smoothed-estimate`, record check<br>`run-record-test/run-bad-cases-name-their-clause`, record check | built (click record) | Checks handed D, smoothed distributions and agreement between the terminal smoothed row and state estimate. Layer 1 delegates to the engine. |

**Verification not determined:** `SelectionBenefitRequired.revise` and `RationalCheckTrial.QSame` and `QRunState`. The tests named in those rows give the Clojure evidence.

### In Lean, verified, read by no choice

| Lean unit | Verified by | Clojure packet |
|---|---|---|
| SupportLearning | V-LEAN-162 | P-EN-11 |
| LifecycleRequestTable | V-LEAN-163 | P-LT-1 |
| LifecycleStartTable | V-LEAN-166 at `182c4ddfb5`. V-LEAN-166b recalculated wait cases at `58c9dbb474`. Verification of the revised statements is undetermined. | P-LT-2 |
| LifecycleReviewerTable | V-LEAN-165 | P-LT-3 |
| LifecycleReviewerTrust | V-LEAN-169 | P-LT-3 |
| LifecycleCostNovelty | V-LEAN-164 | None, by ruling 109 |
| PlanWorkExchange | V-LEAN-170 | P-LT-4 |
| OccasionRecord | V-LEAN-172b | P-OC-2 |

## Layers 2 and 3 on a mission, and the whole click (claude-78)

Code: futon2 main `3e65c5226`, and its line numbers. The Lean commit is in each heading. State of every row below: **verified** in Lean and **built** in Clojure; **none is wired** to a live entry.

- **How it was made:** a script matched each Lean declaration to the function with the same name or whose docstring cites it, and to the tests whose comments cite it. I corrected the wrong matches by hand. It is a reading, not a proof that the two agree.
- **Checked by:** "names it" means the test's comment cites the declaration and checks a Lean value, refusal or law. "calls it" means the test only calls the function. An empty cell means neither was found: a private function reached through its caller, or a gap.
- **Private functions** are listed where they carry the definition.
- **Later Lean:** newer commits change some of these files. The rows follow the commit in each heading, not the newest.

### `LifecycleFirstFit.lean` at mathlib4 `1a1bc4ca06` (V-LEAN-91)

| Lean | Clojure | Checked by |
|---|---|---|
| `Cited`:30 | `lifecycle_first_fit/cited-conditions` 158 | `conditions` lifecycle_first_fit_test:146, names it |
| `CitedFit`:38 | `lifecycle_first_fit/cited-conditions` 158<br>`lifecycle_first_fit/row-conditions` 148 | `outstanding-goals` lifecycle_first_fit_test:125, names it |
| `proposal`:95 | `lifecycle_first_fit/proposal` 224 |  |
| `rejected_pattern`:125 (theorem) |  | `written-and-rejected` lifecycle_first_fit_test:58, names it |
| `facts`:148 | `lifecycle_first_fit/facts` 35 | `held-sources` lifecycle_click_test:690<br>`previous-menu` lifecycle_click_test:726, names it |
| `question`:157 | `lifecycle_first_fit/question` 111 | `latest-question` lifecycle_first_fit_test:88, names it |
| `asked`:160 | `lifecycle_first_fit/asked` 116 | `latest-question` lifecycle_first_fit_test:88, names it |
| `openQuestion`:163 | `lifecycle_first_fit/open-question?` 121 | `latest-question` lifecycle_first_fit_test:88, names it |
| `latest`:167 (theorem) | `lifecycle_first_fit/open-question?` 121 | `latest-question` lifecycle_first_fit_test:88, names it |
| `DistinctGoals`:172 | `lifecycle_first_fit/distinct-goals?` 177 | `distinct-goals` lifecycle_first_fit_test:102, names it |
| `EligibleIndex`:176 | `lifecycle_first_fit/row-conditions` 148<br>`lifecycle_first_fit/distinct-then?` 186<br>`lifecycle_first_fit/eligibility` 205 | `distinct-goals` lifecycle_first_fit_test:102<br>`outstanding-goals` lifecycle_first_fit_test:125<br>`conditions` lifecycle_first_fit_test:146, names it |
| `NoEligibleIndex`:189 | `lifecycle_first_fit/no-eligible?` 215 | `passages-and-fit` lifecycle_first_fit_test:40<br>`latest-question` lifecycle_first_fit_test:88<br>`malformed` lifecycle_first_fit_test:173, calls it |
| `transfer`:199 (theorem) | `lifecycle_first_fit/eligibility` 205 | `passages-and-fit` lifecycle_first_fit_test:40<br>`two-rows` lifecycle_first_fit_test:74<br>`latest-question` lifecycle_first_fit_test:88, calls it |
| `good`:236 | `plan_typing_choice/good?` 61 | `good-and-masked` plan_typing_choice_test:101, names it |
| `allowable`:256 (theorem) | `plan_typing_choice/good?` 61 | `good-and-masked` plan_typing_choice_test:101, names it |
| `entryFor`:289 | `lifecycle_first_fit/write` 238 | `written-and-rejected` lifecycle_first_fit_test:58<br>`two-rows` lifecycle_first_fit_test:74<br>`distinct-goals` lifecycle_first_fit_test:102, calls it |
| `breadcrumb`:295 | `lifecycle_first_fit/asked` 116<br>`lifecycle_first_fit/write` 238 | `written-and-rejected` lifecycle_first_fit_test:58<br>`two-rows` lifecycle_first_fit_test:74<br>`distinct-goals` lifecycle_first_fit_test:102, calls it |
| `replaceRow`:308 | `lifecycle_first_fit/replace-row` 233 |  |
| `write`:311 | `lifecycle_first_fit/write` 238 | `written-and-rejected` lifecycle_first_fit_test:58<br>`two-rows` lifecycle_first_fit_test:74<br>`distinct-goals` lifecycle_first_fit_test:102, calls it |
| `fresh_agrees`:319 (theorem) |  | `written-and-rejected` lifecycle_first_fit_test:58, names it |
| `keepsGoals`:394 (theorem) | `lifecycle_first_fit/write` 238 | `distinct-goals` lifecycle_first_fit_test:102, names it |

- Example declarations cited by a test: 22 of 43.
- No row (35; abbreviations, fixtures, proof steps, and theorems no test cites): `judge_differs`, `needs_citation`, `past_end`, `ofHoleFit`, `fromPatternInput`, `openRow`, `start_has_fit`, `judged`, `firstTyping`, `typed_after`, `rejected_unchanged`, `citedRecord`, `Catalogue`, `Index`, `factsHeld`, `noCitedFit_implies`, `appended`, `newPatterns_then_fit`, `newPattern_then_fit`, `addedSquare`, `sequence`, `weight`, `validWrite`, `after`, `rejectedWrite`, `refusalQuestion`, `refusedAgain`, `otherQuestion`, `acceptedWrite`, `otherGoal`, `others`, `sameHeld`, `partialReport`, `noRetyping`, `typedFit`.

### `LifecycleClick.lean` at mathlib4 `dd80d94311` (V-LEAN-106, V-LEAN-107, V-LEAN-108)

| Lean | Clojure | Checked by |
|---|---|---|
| `SplitSource`:59 | `lifecycle_split/source?` 87 | `proposal-sources` lifecycle_split_test:271, checks it without naming it |
| `Proposal`:67 | `lifecycle_split/proposal?` 96 | `proposal-sources` lifecycle_split_test:271<br>`proposal-metadata` lifecycle_split_test:284, checks it without naming it |
| `Action`:97 | `lifecycle_click/actions` 396 | `saved-and-actions` lifecycle_click_test:62<br>`agrees` lifecycle_click_test:79<br>`mixed-priors` lifecycle_click_test:97, calls it |
| `FitReply`:115 | `lifecycle_click/fit-reply?` 212 | `denied-and-cautious` lifecycle_click_test:743, names it |
| `FitReply.read`:125 | `lifecycle_click/read-fit-reply` 219 | `denied-and-cautious` lifecycle_click_test:743, calls it |
| `FitReply.fits`:132 | `lifecycle_click/fit-yes` 208 | `run-two` lifecycle_click_test:167<br>`supplied-fact-agreement` lifecycle_click_test:198<br>`written-fit` lifecycle_click_test:258, calls it |
| `FitReply.yes`:135 (theorem) |  | `denied-and-cautious` lifecycle_click_test:743, names it |
| `VerdictOn`:148 | `lifecycle_click/verdict?` 853 | `malformed-fit-replies` lifecycle_click_test:815, calls it |
| `citation`:167 | `lifecycle_click/citation` 203 | `same-write` lifecycle_click_test:218<br>`note-alias` lifecycle_click_test:354, names it |
| `note`:194 | `lifecycle_click/note` 244 | `note-alias` lifecycle_click_test:354<br>`stored-verdict-and-judgment` lifecycle_click_test:801, names it |
| `sameFacts`:209 (theorem) | `lifecycle_click/note` 244 | `note-alias` lifecycle_click_test:354, names it |
| `key`:218 | `lifecycle_click/citation` 203<br>`lifecycle_click/listed-pattern?` 320 | `typing-conditions` lifecycle_click_test:416<br>`invalid-omission` lifecycle_click_test:1116, names it |
| `Answer`:225 | `lifecycle_click/describe` 886 | `rejection-answers` lifecycle_click_test:321, names it |
| `JudgedList`:244 | `lifecycle_click/judged-list?` 41 | `usable-and-read-list` lifecycle_click_test:1278<br>`issue-order` lifecycle_click_test:1299, names it |
| `JudgedList.goals`:256 | `lifecycle_click/goals` 31 | `usable-and-read-list` lifecycle_click_test:1278, calls it |
| `JudgedList.issue`:259 | `lifecycle_click/list-issue` 46 | `issue-order` lifecycle_click_test:1299, names it |
| `JudgedList.enough`:269 (theorem) |  | `usable-and-read-list` lifecycle_click_test:1278, names it |
| `EntryOn`:284 | `lifecycle_click/apply` 1006 | `held-sources` lifecycle_click_test:690, calls it |
| `SavedOn`:316 | `lifecycle_click/resume` 95 | `saved-and-actions` lifecycle_click_test:62<br>`run-two` lifecycle_click_test:167, calls it |
| `appendReturn`:330 | `lifecycle_click/append-return` 25 | `return-readers` lifecycle_click_test:1348<br>`one-reading` lifecycle_click_test:1682, calls it |
| `Verdict`:333 | `lifecycle_click/verdict?` 853 | `malformed-fit-replies` lifecycle_click_test:815, calls it |
| `Saved`:335 | `lifecycle_click/resume` 95<br>`lifecycle_click/check` 1076 | `saved-and-actions` lifecycle_click_test:62, names it |
| `typingRead`:339 | `lifecycle_click/typing-read` 229 | `narrow-typing` lifecycle_click_test:988, calls it |
| `contradictionRead`:343 (theorem) |  | `narrow-typing` lifecycle_click_test:988, names it |
| `leavesOut`:346 | `lifecycle_click/leaves-out?` 528 | `narrow-history` lifecycle_click_test:1024, checks it without naming it |
| `judgments`:349 | `lifecycle_click/judgments` 499 | `same-write` lifecycle_click_test:218, calls it |
| `typingBelief`:358 | `lifecycle_click/typing-belief` 504 | `run-two` lifecycle_click_test:167<br>`delivered-second` lifecycle_click_test:634, calls it |
| `oneReading`:367 (theorem) | `lifecycle_click/typing-belief` 504 | `one-reading` lifecycle_click_test:1682, names it |
| `typingOrder`:399 (theorem) | `lifecycle_click/typing-belief` 504 | `typing-order` lifecycle_click_test:1659, names it |
| `freshFor`:410 | `lifecycle_click/fresh-for` 59 |  |
| `fresh`:414 | `lifecycle_click/fresh` 68 | `supplied-fact-agreement` lifecycle_click_test:198, calls it |
| `freshGoal`:416 (theorem) | `lifecycle_click/fresh` 68 | `supplied-fact-agreement` lifecycle_click_test:198, names it |
| `reanchor`:424 | `lifecycle_click/reanchor` 73 | `reanchor-fields` lifecycle_click_test:1504<br>`refresh-facts` lifecycle_click_test:1577, calls it |
| `refresh`:429 | `lifecycle_click/refresh` 88 | `reanchor-fields` lifecycle_click_test:1504<br>`refresh-fields` lifecycle_click_test:1559<br>`refresh-facts` lifecycle_click_test:1577, calls it |
| `reanchorSame`:432 (theorem) | `lifecycle_click/reanchor` 73 | `reanchor-fields` lifecycle_click_test:1504, names it |
| `reanchorTyped`:436 (theorem) | `lifecycle_click/reanchor` 73 | `reanchor-fields` lifecycle_click_test:1504, names it |
| `reanchorChanged`:439 (theorem) | `lifecycle_click/reanchor` 73 | `reanchor-fields` lifecycle_click_test:1504, names it |
| `reanchorFields`:443 (theorem) | `lifecycle_click/reanchor` 73 | `reanchor-fields` lifecycle_click_test:1504, names it |
| `refreshSame`:450 (theorem) | `lifecycle_click/refresh` 88 | `refresh-fields` lifecycle_click_test:1559, names it |
| `refreshIdem`:458 (theorem) | `lifecycle_click/refresh` 88 | `refresh-fields` lifecycle_click_test:1559, names it |
| `resumeOn`:474 | `lifecycle_click/resume` 95 | `saved-and-actions` lifecycle_click_test:62<br>`run-two` lifecycle_click_test:167, calls it |
| `resume`:484 | `lifecycle_click/resume` 95 | `saved-and-actions` lifecycle_click_test:62, names it |
| `settled`:488 | `lifecycle_click/settled?` 121 | `rejected-not-done` lifecycle_click_test:1412, names it |
| `delivered`:493 | `lifecycle_click/delivered` 126 | `preserves-due` lifecycle_click_test:1232, names it |
| `finish`:497 | `lifecycle_click/finish` 112 | `finish-and-report` lifecycle_click_test:665, names it |
| `missing`:501 | `lifecycle_click/missing` 968 | `stored-verdict-and-judgment` lifecycle_click_test:801, names it |
| `partFacts`:504 | `lifecycle_click/part-facts` 974 | `extra-cases` lifecycle_click_test:1070<br>`part-given-and-covers-read` lifecycle_click_test:1099, calls it |
| `oneValue`:509 (theorem) |  | `part-given-and-covers-read` lifecycle_click_test:1099, names it |
| `coversRead`:516 (theorem) |  | `part-given-and-covers-read` lifecycle_click_test:1099, names it |
| `partGiven`:521 (theorem) | `lifecycle_click/part-facts` 974 | `part-given-and-covers-read` lifecycle_click_test:1099, names it |
| `sources`:530 (theorem) | `lifecycle_click/sources` 133 | `held-sources` lifecycle_click_test:690, names it |
| `agrees`:538 (theorem) | `lifecycle_click/delivered` 126 | `agrees` lifecycle_click_test:79<br>`finish-and-report` lifecycle_click_test:665<br>`held-sources` lifecycle_click_test:690, names it |
| `resumeOpen`:556 (theorem) |  | `usable-and-read-list` lifecycle_click_test:1278, names it |
| `met`:570 | `lifecycle_first_fit/credit` 16 | `least-credit` lifecycle_click_test:858, calls it |
| `filledDone`:573 (theorem) | `lifecycle_click/settled?` 121 | `covered` lifecycle_click_test:603, calls it |
| `prior`:588 | `lifecycle_click/prior` 405 | `saved-and-actions` lifecycle_click_test:62, names it |
| `refreshCredit`:641 (theorem) |  | `refresh-facts` lifecycle_click_test:1577, names it |
| `refreshFacts`:666 (theorem) | `lifecycle_click/finish` 112 | `refresh-facts` lifecycle_click_test:1577, names it |
| `refreshSettled`:687 (theorem) | `lifecycle_click/settled?` 121 | `refresh-facts` lifecycle_click_test:1577, names it |
| `refreshDelivered`:703 (theorem) | `lifecycle_click/delivered` 126 | `refresh-facts` lifecycle_click_test:1577, names it |
| `refreshMet`:708 (theorem) |  | `refresh-facts` lifecycle_click_test:1577, names it |
| `refreshPrior`:712 (theorem) | `lifecycle_click/prior` 405 | `refresh-facts` lifecycle_click_test:1577, names it |
| `direct`:722 | `lifecycle_click/direct` 413 | `saved-and-actions` lifecycle_click_test:62<br>`mixed-priors` lifecycle_click_test:97<br>`needs-example` lifecycle_click_test:902, names it |
| `wins`:728 | `lifecycle_click/wins` 445 | `covered` lifecycle_click_test:603, names it |
| `half`:732 (theorem) | `lifecycle_click/direct` 413 | `saved-and-actions` lifecycle_click_test:62, names it |
| `beats`:748 | `lifecycle_click/beats` 467 | `assume-when` lifecycle_click_test:1171<br>`comparison` lifecycle_click_test:1196, calls it |
| `assumed`:750 | `lifecycle_click/assumed` 172 | `assume-when` lifecycle_click_test:1171, names it |
| `waitingNeed`:759 | `lifecycle_click/waiting-needs` 181 |  |
| `waits`:763 | `lifecycle_click/waiting-needs` 181 | `order-conflict-and-untyped-a1` lifecycle_click_test:843, names it |
| `canFill`:766 | `lifecycle_click/can-fill?` 190 | `saved-and-actions` lifecycle_click_test:62, names it |
| `refreshAssumed`:770 (theorem) | `lifecycle_click/assumed` 172 | `refresh-facts` lifecycle_click_test:1577, names it |
| `needsWrite`:868 | `lifecycle_click/needs-write?` 278 | `written-fit` lifecycle_click_test:258, calls it |
| `narrow`:878 | `lifecycle_click/narrow` 536 | `narrow-history` lifecycle_click_test:1024, calls it |
| `narrowAfterAdequate`:892 (theorem) |  | `narrow-history` lifecycle_click_test:1024, names it |
| `narrowAfterRefusal`:898 (theorem) |  | `narrow-history` lifecycle_click_test:1024, names it |
| `maySplit`:908 | `lifecycle_click/may-split?` 553 | `refusal-on-list` lifecycle_split_test:74, calls it |
| `noSinglePart`:920 (theorem) |  | `narrow-history` lifecycle_click_test:1024, names it |
| `listedPattern`:943 | `lifecycle_click/listed-pattern?` 320 |  |
| `answered`:947 | `lifecycle_click/answered` 311 | `stored-verdict-and-judgment` lifecycle_click_test:801, names it |
| `askable`:953 | `lifecycle_click/askable?` 327 | `answered-and-renamed` lifecycle_click_test:304<br>`rejection-answers` lifecycle_click_test:321<br>`invalid-fit-judge` lifecycle_click_test:439, calls it |
| `fitsInHand`:967 | `lifecycle_click/fits-in-hand` 362 | `offers-and-new-text` lifecycle_click_test:237<br>`same-eligibility` lifecycle_click_test:371<br>`bad-note-in-trail` lifecycle_click_test:461, calls it |
| `sameEligibility`:979 (theorem) | `lifecycle_click/rebuild` 257 | `same-eligibility` lifecycle_click_test:371, names it |
| `menu`:1040 | `lifecycle_click/menu` 378 | `mixed-priors` lifecycle_click_test:97<br>`held-sources` lifecycle_click_test:690<br>`narrow-typing` lifecycle_click_test:988, names it |
| `actions`:1046 | `lifecycle_click/actions` 396 | `saved-and-actions` lifecycle_click_test:62, names it |
| `refreshAttempts`:1048 (theorem) | `lifecycle_click/refresh` 88 | `refresh-facts` lifecycle_click_test:1577, names it |
| `offers`:1118 (theorem) | `lifecycle_click/actions` 396 | `offers-and-new-text` lifecycle_click_test:237, names it |
| `noWork`:1131 (theorem) | `lifecycle_click/actions` 396 | `held-sources` lifecycle_click_test:690, names it |
| `filledIdle`:1140 (theorem) |  | `least-credit` lifecycle_click_test:858, names it |
| `Work`:1150 | `lifecycle_click/actions` 396 | `saved-and-actions` lifecycle_click_test:62<br>`agrees` lifecycle_click_test:79<br>`mixed-priors` lifecycle_click_test:97, calls it |
| `idle`:1151 | `lifecycle_click/actions` 396 | `saved-and-actions` lifecycle_click_test:62, names it |
| `channel`:1153 | `lifecycle_click/channel` 419 |  |
| `forecast`:1157 | `lifecycle_click/forecast` 428 | `saved-and-actions` lifecycle_click_test:62<br>`mixed-priors` lifecycle_click_test:97, calls it |
| `trialOn`:1160 | `lifecycle_click/trial-on` 439 |  |
| `trial`:1172 | `lifecycle_click/trial` 476 | `decision-and-check` lifecycle_click_test:657, names it |
| `G`:1175 | `lifecycle_click/choose` 483 | `run-failed-fill` lifecycle_click_test:505<br>`zero-score` lifecycle_click_test:680, names it |
| `directG`:1177 (theorem) | `lifecycle_click/trial` 476 | `mixed-priors` lifecycle_click_test:97, names it |
| `sameScore`:1204 (theorem) |  | `offers-and-new-text` lifecycle_click_test:237, names it |
| `fitScore`:1209 (theorem) |  | `offers-and-new-text` lifecycle_click_test:237, names it |
| `tiedTyping`:1214 (theorem) |  | `two-fits` lifecycle_click_test:282, names it |
| `minimum`:1219 (theorem) | `lifecycle_click/choose` 483 | `mixed-priors` lifecycle_click_test:97, names it |
| `best`:1224 | `lifecycle_click/choose` 483 | `saved-and-actions` lifecycle_click_test:62<br>`agrees` lifecycle_click_test:79<br>`mixed-priors` lifecycle_click_test:97, calls it |
| `decision`:1226 | `lifecycle_click/choose` 483 | `narrow-typing` lifecycle_click_test:988, names it |
| `choose`:1230 | `lifecycle_click/choose` 483 | `decision-and-check` lifecycle_click_test:657, names it |
| `previous`:1260 (theorem) | `lifecycle_click/answered` 311 | `offers-and-new-text` lifecycle_click_test:237<br>`previous-menu` lifecycle_click_test:726, names it |
| `selected`:1294 (theorem) | `lifecycle_click/choose` 483 | `saved-and-actions` lifecycle_click_test:62<br>`agrees` lifecycle_click_test:79<br>`mixed-priors` lifecycle_click_test:97, calls it |
| `chooses`:1319 (theorem) | `lifecycle_click/choose` 483 | `saved-and-actions` lifecycle_click_test:62<br>`agrees` lifecycle_click_test:79<br>`mixed-priors` lifecycle_click_test:97, calls it |
| `update`:1326 | `lifecycle_click/update` 695 | `run-failed-fill` lifecycle_click_test:505, calls it |
| `marginal`:1331 (theorem) | `lifecycle_click/update` 695 | `run-failed-fill` lifecycle_click_test:505, calls it |
| `belief`:1344 | `lifecycle_click/belief` 725 | `stable-work` lifecycle_split_test:745<br>`stalled-sibling` lifecycle_split_test:1213, names it |
| `complete`:1347 | `lifecycle_click/complete?` 730 | `settled-part` lifecycle_split_test:976, names it |
| `parentNow`:1350 | `lifecycle_click/parent-now` 740 | `settled-part` lifecycle_split_test:976, names it |
| `back`:1355 | `lifecycle_click/back` 748 | `routed-and-restored-needs` lifecycle_split_test:1288, calls it |
| `canRejoin`:1362 | `lifecycle_click/can-rejoin?` 758 | `rejoin-only-complete-dependencies` lifecycle_split_test:1432, names it |
| `joined`:1367 | `lifecycle_click/joined` 765 | `rejoin-only-complete-dependencies` lifecycle_split_test:1432, names it |
| `absent`:1371 | `lifecycle_click/absent?` 776 | `built-back` lifecycle_split_test:1101, names it |
| `restored`:1375 | `lifecycle_click/restored` 781 | `settled-part` lifecycle_split_test:976<br>`rejoin-only-complete-dependencies` lifecycle_split_test:1432, names it |
| `repeatedRevision`:1383 | `lifecycle_click/repeated-revision?` 790 |  |
| `restoreCompleted`:1390 | `lifecycle_click/restore-completed` 805 | `built-back` lifecycle_split_test:1101, names it |
| `writeFill`:1444 | `lifecycle_click/write-fill` 813 |  |
| `usable`:1448 | `lifecycle_click/usable?` 920 |  |
| `additions`:1452 | `lifecycle_click/additions` 931 | `written-fit` lifecycle_click_test:258, calls it |
| `proposed`:1457 | `lifecycle_click/additions` 931 | `written-fit` lifecycle_click_test:258, calls it |
| `rendered`:1462 | `lifecycle_click/describe` 886 | `invalid-judge-and-batch` lifecycle_click_test:785, names it |
| `supplied`:1466 | `lifecycle_click/describe` 886 | `blocked-second` lifecycle_click_test:534, calls it |
| `describe`:1469 | `lifecycle_click/describe` 886 | `rejection-answers` lifecycle_click_test:321, names it |
| `keys`:1479 | `lifecycle_click/usable?` 920<br>`lifecycle_click/next` 1055 | `written-fit` lifecycle_click_test:258, calls it |
| `recordFit`:1481 | `lifecycle_click/record-fit` 936 | `rejection-answers` lifecycle_click_test:321, names it |
| `heldFit`:1493 | `lifecycle_click/held-fit?` 956 | `separate-judges` lifecycle_click_test:395<br>`bad-note-in-trail` lifecycle_click_test:461, calls it |
| `apply`:1542 | `lifecycle_click/apply` 1006 | `rejection-answers` lifecycle_click_test:321<br>`held-sources` lifecycle_click_test:690<br>`needs-example` lifecycle_click_test:902, names it |
| `returnPrefix`:1658 (theorem) | `lifecycle_click/append-return` 25 | `return-readers` lifecycle_click_test:1348, names it |
| `unanswered`:1684 (theorem) | `lifecycle_click/usable?` 920 | `wrote-not-done` lifecycle_click_test:1393, names it |
| `historyWithoutReports`:1688 (theorem) | `lifecycle_click/worker-history` 575 | `worker-history` lifecycle_click_test:1451, names it |
| `wroteNotDone`:1708 (theorem) | `lifecycle_click/apply` 1006 | `wrote-not-done` lifecycle_click_test:1393<br>`report-reading` lifecycle_click_test:1492, names it |
| `rejectedNotDone`:1717 (theorem) | `lifecycle_click/apply` 1006 | `rejected-not-done` lifecycle_click_test:1412, names it |
| `sameFailure`:1732 (theorem) | `lifecycle_click/apply` 1006 | `wrote-not-done` lifecycle_click_test:1393, names it |
| `notDoneFacts`:1858 (theorem) | `lifecycle_click/finish` 112 | `not-done-offers` lifecycle_click_test:1476, names it |
| `notDoneOffers`:1870 (theorem) | `lifecycle_click/offer` 367 | `not-done-offers` lifecycle_click_test:1476, names it |
| `wrongAssumptions`:1953 (theorem) |  | `needs-example` lifecycle_click_test:902<br>`wrong-assumptions` lifecycle_click_test:962, names it |
| `applyTypingWith`:1960 (theorem) |  | `narrow-typing` lifecycle_click_test:988, names it |
| `acceptedCovers`:1984 (theorem) |  | `part-given-and-covers-read` lifecycle_click_test:1099, names it |
| `typingFacts`:1993 (theorem) |  | `extra-cases` lifecycle_click_test:1070, names it |
| `invalidOmission`:2015 (theorem) |  | `invalid-omission` lifecycle_click_test:1116, names it |
| `applyTyping`:2026 (theorem) | `lifecycle_click/apply` 1006 | `held-sources` lifecycle_click_test:690, calls it |
| `sameWrite`:2038 (theorem) |  | `same-write` lifecycle_click_test:218, names it |
| `refusedTyping`:2053 (theorem) | `lifecycle_click/apply` 1006 | `two-fits` lifecycle_click_test:282, names it |
| `refusedFitAgain`:2062 (theorem) |  | `answered-and-renamed` lifecycle_click_test:304, names it |
| `refusedName`:2069 (theorem) |  | `answered-and-renamed` lifecycle_click_test:304, names it |
| `acceptedFit`:2085 (theorem) |  | `retained-fit` lifecycle_click_test:553, names it |
| `invalidJudge`:2091 (theorem) |  | `invalid-fit-judge` lifecycle_click_test:439<br>`invalid-judge-and-batch` lifecycle_click_test:785, names it |
| `listedAgain`:2102 (theorem) |  | `rejection-answers` lifecycle_click_test:321, names it |
| `invalidSaved`:2107 (theorem) |  | `denied-and-cautious` lifecycle_click_test:743, names it |
| `noRetyping`:2157 (theorem) |  | `two-fits` lifecycle_click_test:282, names it |
| `denied`:2175 (theorem) |  | `denied-and-cautious` lifecycle_click_test:743, names it |
| `inHand_iff`:2198 (theorem) |  | `retained-fit` lifecycle_click_test:553, names it |
| `collision`:2258 (theorem) |  | `blocked-second` lifecycle_click_test:534<br>`two-rows-retained-fit` lifecycle_click_test:565, names it |
| `answeredAfter`:2280 (theorem) |  | `answered-and-renamed` lifecycle_click_test:304, names it |
| `batchAnswered`:2306 (theorem) |  | `answered-and-renamed` lifecycle_click_test:304, names it |
| `goalStable`:2328 (theorem) |  | `changed-goal` lifecycle_click_test:1145<br>`preserves-due` lifecycle_click_test:1232, names it |
| `click`:2378 | `lifecycle_click/click` 1066 | `separate-judges` lifecycle_click_test:395, names it |
| `next`:2380 | `lifecycle_click/next` 1055 | `least-credit` lifecycle_click_test:858<br>`wrote-not-done` lifecycle_click_test:1393, names it |
| `writes`:2383 (theorem) |  | `written-fit` lifecycle_click_test:258, names it |
| `noRestoredFit`:2391 (theorem) |  | `written-fit` lifecycle_click_test:258, names it |
| `nextFit`:2431 (theorem) |  | `written-fit` lifecycle_click_test:258, names it |
| `afterInadequate`:2451 (theorem) |  | `two-fits` lifecycle_click_test:282, names it |
| `clickPattern`:2460 (theorem) | `lifecycle_click/click` 1066 | `same-write` lifecycle_click_test:218, names it |
| `clickKeeps`:2492 (theorem) | `lifecycle_click/click` 1066 | `supplied-fact-agreement` lifecycle_click_test:198, names it |
| `holdsAfterTyping`:2529 (theorem) |  | `extra-cases` lifecycle_click_test:1070, names it |
| `dueIff`:2582 (theorem) |  | `preserves-due` lifecycle_click_test:1232, names it |
| `preservesDue`:2592 (theorem) |  | `preserves-due` lifecycle_click_test:1232, names it |
| `deliveredDue`:2677 (theorem) |  | `preserves-due` lifecycle_click_test:1232, names it |
| `click_total`:2684 (theorem) | `lifecycle_click/click` 1066 | `run-two` lifecycle_click_test:167, calls it |
| `two`:2853 (theorem) |  | `held-sources` lifecycle_click_test:690<br>`words-work` lifecycle_click_test:770<br>`refresh-fields` lifecycle_click_test:1559, names it |
| `eligible`:2940 (theorem) |  | `invalid-omission` lifecycle_click_test:1116, names it |
| `newText`:2957 (theorem) |  | `offers-and-new-text` lifecycle_click_test:237, names it |
| `priorRefusal`:2985 (theorem) | `lifecycle_click/typing-belief` 504 | `prior-refusal` lifecycle_click_test:1629, names it |
| `refusedOnNewText`:2994 (theorem) | `lifecycle_click/typing-belief` 504 | `prior-refusal` lifecycle_click_test:1629, names it |
| `returnsToText`:3003 (theorem) | `lifecycle_click/typing-belief` 504 | `prior-refusal` lifecycle_click_test:1629, names it |
| `resetQuestion`:3013 (theorem) | `lifecycle_click/askable?` 327 | `reset-refusal-and-question` lifecycle_click_test:1602, names it |
| `resetRefusal`:3023 (theorem) |  | `reset-refusal-and-question` lifecycle_click_test:1602, names it |
| `oldFitExcluded`:3043 (theorem) | `lifecycle_click/eligible-row` 336 | `reset-refusal-and-question` lifecycle_click_test:1602, names it |
| `freshFitting`:3057 (theorem) |  | `run-two` lifecycle_click_test:167, names it |
| `fillClick`:3065 (theorem) | `lifecycle_click/apply` 1006 | `written-fit` lifecycle_click_test:258<br>`two-fits` lifecycle_click_test:282<br>`answered-and-renamed` lifecycle_click_test:304, calls it |
| `fittedOne`:3078 (theorem) |  | `run-two` lifecycle_click_test:167, names it |
| `deniedThen`:3100 (theorem) |  | `denied-and-cautious` lifecycle_click_test:743, names it |
| `typedChoice`:3124 (theorem) |  | `run-two` lifecycle_click_test:167, names it |
| `noteAlias`:3138 (theorem) |  | `note-alias` lifecycle_click_test:354, names it |
| `predicateMatters`:3154 (theorem) |  | `typing-conditions` lifecycle_click_test:416, names it |
| `separateJudges`:3162 (theorem) |  | `separate-judges` lifecycle_click_test:395, names it |
| `selfJudged`:3190 (theorem) |  | `typing-conditions` lifecycle_click_test:416, names it |
| `run_two`:3210 (theorem) |  | `run-two` lifecycle_click_test:167, names it |
| `writtenFit`:3274 (theorem) |  | `written-fit` lifecycle_click_test:258, names it |
| `twoFits`:3326 (theorem) |  | `two-fits` lifecycle_click_test:282, names it |
| `anotherGoal`:3393 (theorem) |  | `blocked-second` lifecycle_click_test:534, names it |
| `unnamed_run`:3440 (theorem) |  | `run-two` lifecycle_click_test:167, names it |
| `wrong_hole`:3447 (theorem) |  | `wrong-hole` lifecycle_click_test:521, names it |
| `sharedGoal`:3455 (theorem) |  | `blocked-second` lifecycle_click_test:534, names it |
| `blockedSecond`:3472 (theorem) |  | `blocked-second` lifecycle_click_test:534, names it |
| `withoutNeeds`:3883 (theorem) |  | `without-needs` lifecycle_click_test:888, names it |
| `sameTrial`:3914 (theorem) | `lifecycle_click/trial` 476 | `supplied-fact-agreement` lifecycle_click_test:198, names it |
| `assumeWhen`:4135 (theorem) | `lifecycle_click/assumed` 172 | `assume-when` lifecycle_click_test:1171, names it |
| `matchingAnswer`:4152 (theorem) |  | `needs-example` lifecycle_click_test:902, names it |
| `sameRefusal`:4163 (theorem) |  | `narrow-typing` lifecycle_click_test:988, names it |
| `omittedAgrees`:4185 (theorem) |  | `narrow-typing` lifecycle_click_test:988, names it |
| `oneEligible`:4214 (theorem) |  | `supplied-fact-agreement` lifecycle_click_test:198, names it |
| `agreement`:4508 (theorem) |  | `supplied-fact-agreement` lifecycle_click_test:198, names it |
| `resume_run`:4560 (theorem) |  | `run-two` lifecycle_click_test:167, names it |

- Example declarations cited by a test: 29 of 53.
- **The fault of the earlier commit is closed** (item 56): an "adequate" answer to a pattern that leaves out something the hole still owes counts as inadequate and the goal stays whole. Tests `preserves-due` and `extra-cases`.
- **Which hole may be split** (`narrow`, `maySplit`) is built (C46). The plan reads it when it offers the split question (C51). On the live field 0 of 220 open missions may split, as `noSplitAtStart` says.
- **The judge's words** on a typing are saved as given and read by nothing yet (C45).
- **A moved file** (mathlib4 `76b03d7271`, V-LEAN-110; `reanchorMoved`:446, `reanchorHash`:452, `movedFile` in `WholeClick.lean`:2629): an untyped row takes the new place when the file moves with the same bytes. Tests `reanchor-fields` lifecycle_click_test:1504 and `moved-file` whole_click_test:1695. **Limit:** a fit judged before the move cannot be typed after it (test `moved-positive-fit-limit-p-l1-32` lifecycle_click_test:1536); the repair is being written in Lean.
- The trail entry `proposals` for the drafts of a split is in the next section.
- **Judged lists:** no open mission has one yet, and nothing supplies one.
- **Not done, or one commit, handed in twice** (C63, mathlib4 `164c727567`, V-LEAN-124; `seenFill`:2512, `seenReport`:2517): counted once. The repeat is saved whole as rejected, `:reused-revision` or `:reused-receipt`, and the belief stays (`lifecycle-click/seen-fill?`, `seen-report?`; test `distinct-attempt-keys`).
- **Text and typing chance:** `typing-belief` counts a judgment only for the text the row now stands on (C42, on main). The next move changes on 0 of 220 open missions.
- **Returns:** every returning click saves an entry that says whether that click held an attempt's result (C43). Layer 1's feasibility chance reads it.
- No row (94; abbreviations, fixtures, proof steps, and theorems no test cites): `Part`, `ViewOn`, `View`, `MoveFor`, `FitReply.doesNot`, `FitReply.cautious`, `Citation`, `FitNote`, `spansFor`, `spanFacts`, `Rejection`, `QuotedCondition`, `ListIssue`, `Cause`, `ReturnReasons`, `SplitEntry`, `Entry`, `freshOpen`, `released`, `refreshFields`, `refreshTyped`, `mappedExists`, `refreshCanFill`, `waitsOld`, `sameWaiting`, `blocked`, `unavailableNeed`, `laterNeed`, `mutualNeeds`, `noSplitAtStart`, `singleHistory`, `refused`, `single`, `only`, `oneComparison`, `offer`, `freshMenu`, `scoreOn`, `choose_eq`, `ready`, `sameActions`, `unchanged`, `applySplits`, `applyPrefix`, `indexKept`, `resumeTrail`, `refuseRevision`, `beliefCredit`, `beliefFacts`, `answeredPersists`, `afterFit`, `inHand`, `lastFit`, `beforeOtherFill`, `fitKeeps`, `clickTyping`, `fillKeeps`, `due`, `done_stays`, `retryG`, `clampBelief`, `attemptChance`, `attemptScore`, `monotoneWin`, `Wins`, `state`, `fillChoice`, `evidence`, `passage`, `patternOn`, `pattern`, `catalogue`, `seen`, `proposal`, `judge`, `askChoice`, `fitReply`, `fitted`, `first`, `second`, `badFitJudges`, `alternative`, `retry`, `noneAnswer`, `supply`, `altReply`, `altNote`, `both`, `alternate`, `altTyping`, `twoRows`, `onlyStop`, `oneView`, `oneProposal`.

### Drafts of a split and their review, in `LifecycleClick.lean` at mathlib4 `6eb3288f90` (V-LEAN-111)

| Lean | Clojure | Checked by |
|---|---|---|
| `listedSplit`:1632 | `lifecycle_split/listed-split?` 569 | `invalid-batches` lifecycle_split_move_test:95<br>`rejected-reviews` lifecycle_split_move_test:130, checks it without naming it |
| `reviewedName`:1688 | `lifecycle_split/reviewed-name?` 573 | `draft-path` lifecycle_split_move_test:57<br>`rejected-reviews` lifecycle_split_move_test:130, calls it |
| `sharesMatch`:1717 | `lifecycle_split/shares-match?` 585 | `stale-draft` lifecycle_split_move_test:171, calls it |
| `pending`:1728 | `lifecycle_split/pending` 592 | `draft-path` lifecycle_split_move_test:57<br>`stale-draft` lifecycle_split_move_test:171, calls it |
| `askNow`:1736 | `lifecycle_split/ask-now?` 604 | `draft-path` lifecycle_split_move_test:57, calls it |
| `unreviewed`:1739 | `lifecycle_split/unreviewed?` 611 | `invalid-batches` lifecycle_split_move_test:95, checks it without naming it |
| `draftOK`:1742 | `lifecycle_split/draft-ok?` 620 | `invalid-batches` lifecycle_split_move_test:95, calls it |
| `draftBatch`:1746 | `lifecycle_split/draft-batch?` 631 | `draft-path` lifecycle_split_move_test:57, calls it |
| `Proposal.draft`:1752 | `lifecycle_split/draft` 636 | `draft-path` lifecycle_split_move_test:57, calls it |
| `splitOffers`:1759 | `lifecycle_split/split-offers` 643 | `draft-path` lifecycle_split_move_test:57<br>`invalid-batches` lifecycle_split_move_test:95, calls it |
| `draftIds`:1764 | `lifecycle_split/draft-ids` 628 | `invalid-batches` lifecycle_split_move_test:95, checks it without naming it |
| `askReply`:1766 | `lifecycle_split/ask-reply` 650 | `draft-path` lifecycle_split_move_test:57<br>`invalid-batches` lifecycle_split_move_test:95, checks it without naming it |
| `reviewReply`:1771 | `lifecycle_split/review-reply` 659 | `rejected-reviews` lifecycle_split_move_test:130<br>`refused-splits` lifecycle_split_move_test:146, checks it without naming it |
| `apply`:2056 | `lifecycle_split_move/apply` 23 | `draft-path` lifecycle_split_move_test:57<br>`wrong-actions-and-malformed` lifecycle_split_move_test:188, calls it |
| `applySplits`:2114 (theorem) | `lifecycle_split_move/apply` 23 | `draft-path` lifecycle_split_move_test:57, checks it without naming it, in `step` |

- **Offered by the plan** (`plan_next_move/extra`) since C51, and carried out by the click entry (claude-79's section). At a fresh start 0 of 220 open missions offer the question, as `noEarlyAsk` says: it needs a judged list and a typing refused for leaving something out.
- **The Lean's run** in `WholeClickSplitMoves.lean` (`noFit`, `wrote`, `requestAgain`, `batch`, `pendingDraft`, `validAnswer`, `installed`, `refusedDraft`, `shared`) is replayed by value in tests `draft-path`, `rejected-reviews` and `invalid-batches`.
- **Limits, as in the Lean:** nothing makes a repeated question less likely; an answer that does not match its draft closes that name unjudged.
- V-LEAN-111 says failed only for a draft saved by the version before this one. There is no such save; claude-77 released the commit.

### The operator's answer, in `LifecycleClick.lean` at mathlib4 `9070fea54d` (V-LEAN-112)

| Lean | Clojure | Checked by |
|---|---|---|
| `answerFor`:830 | `lifecycle_click/answer-for?` 566 | `answer-to-operator` lifecycle_click_test:1704<br>`restore-rows` lifecycle_click_test:1753, checks it without naming it |
| `workerHistory`:840 | `lifecycle_click/worker-history` 575 | `answer-to-operator` lifecycle_click_test:1704<br>`answer-on-return` whole_click_test:1723, calls it |
| `putsBack`:2505 | `lifecycle_click/puts-back?` 592 | `restore-rows` lifecycle_click_test:1753, checks it without naming it |
| `closesFailures`:2512 | `lifecycle_click/closes-failures?` 596 | `failure-spells` lifecycle_click_test:1731, names it |
| `failurePrior`:2517 | `lifecycle_click/failure-prior` 602 | `failure-spells` lifecycle_click_test:1731, checks it without naming it |
| `beforeFailures`:2523 | `lifecycle_click/before-failures` 608 | `failure-spells` lifecycle_click_test:1731, names it |
| `resetRow`:2526 | `lifecycle_click/reset-row` 617 | `restore-rows` lifecycle_click_test:1753, names it |
| `restore`:2534 | `lifecycle_click/restore` 637 | `restore-rows` lifecycle_click_test:1753, checks it without naming it |
| `retryReasons`:2539 | `lifecycle_click/retry-reasons` 643 | `answer-targets` lifecycle_click_test:1794<br>`answer-at-checkpoints` whole_click_test:1758, checks it without naming it |
| `answerTarget`:2544 | `lifecycle_click/answer-target` 660 | `answer-targets` lifecycle_click_test:1794, calls it |
| `restoredIds`:2553 | `lifecycle_click/restore` 637 | `restore-rows` lifecycle_click_test:1753, names it |
| `mayAnswer`:2560 | `lifecycle_click/may-answer?` 672 | `answer-to-operator` lifecycle_click_test:1704<br>`answer-targets` lifecycle_click_test:1794, checks it without naming it |
| `answer`:2564 | `lifecycle_click/answer` 676 | `answer-to-operator` lifecycle_click_test:1704<br>`answer-on-return` whole_click_test:1723, calls it |
| `answerTwice`:2572 (theorem) | `lifecycle_click/answer` 676 | `answer-to-operator` lifecycle_click_test:1704<br>`answer-on-return` whole_click_test:1723, checks it without naming it |
| `lastAnswer`:2588 (theorem) | `lifecycle_click/answer` 676 | `answer-to-operator` lifecycle_click_test:1704<br>`answer-targets` lifecycle_click_test:1794, checks it without naming it |
| `answerReset`:2632 (theorem) | `lifecycle_click/answer` 676 | `failure-spells` lifecycle_click_test:1731<br>`answer-on-return` whole_click_test:1723, checks it without naming it |
| `keptRow`:2654 (theorem) | `lifecycle_click/reset-row` 617 | `restore-rows` lifecycle_click_test:1753, checks it without naming it |
| `answerWords`:2697 (theorem) | `lifecycle_click/answer` 676<br>`lifecycle_click/worker-history` 575 | `answer-on-return` whole_click_test:1723, checks it without naming it |
| `resetAgent`:2733 (theorem) | `lifecycle_click/reset-row` 617 | `answer-to-operator` lifecycle_click_test:1704<br>`restore-rows` lifecycle_click_test:1753, checks it without naming it |
| `restoreFacts`:2740 (theorem) | `lifecycle_click/restore` 637 | `restore-rows` lifecycle_click_test:1753, checks it without naming it |
| `staleAnswer`:2774 (theorem) | `lifecycle_click/answer` 676 | `answer-targets` lifecycle_click_test:1794, checks it without naming it |
| `answerNo`:2783 (theorem) | `lifecycle_click/answer` 676 | `answer-to-operator` lifecycle_click_test:1704<br>`passive-operator-answer` lifecycle_click_test:1810, checks it without naming it |
| `answerFields`:2791 (theorem) | `lifecycle_click/answer` 676 | `restore-rows` lifecycle_click_test:1753<br>`passive-operator-answer` lifecycle_click_test:1810, checks it without naming it |

- **The Lean's runs** in `SelectionFeasibilityClicks.lean` (`answerOnce`, `againState`, `failedTwice`, `twoOnRecord`, `operatorAnswer`, `Checkpoint.cutOff`, `Checkpoint.missingPattern`) are replayed for the row in tests `answer-on-return`, `answer-to-operator` and `answer-at-checkpoints`. What they say of the mission's own chance is not built.
- **Called by nothing.** Layer 1 does not read the answer yet (claude-77's, after P-L1-32), so none may be written to a real save. 0 of 220 open missions have an entry to answer.
- **Not built:** the length ending and answers to it (`lengthTarget`); its saved form is changing in P-L1-32.
- **Known fault in the Lean, followed as written:** after a click that was cut off or stopped on a missing pattern, a "no" shuts out a later "yes". It will be repaired there.
- **Beyond the Lean:** when the engine cannot settle whether an attempt beats stopping, the named refusal comes back and nothing is written.
- No row (proof steps): `lastFailure`, `returnedTarget`, `resetFields`, `resetBelief`, `retryNoOperator`, `retryTarget`, `retryKeeps`, `retryIds`, `answerKeeps`.

### "I did not write one" and "I see no division", at mathlib4 `53effdc754` (V-LEAN-113)

`LifecycleClick.lean`:

| Lean | Clojure | Checked by |
|---|---|---|
| `Request`:174 | `lifecycle_click/apply` 1006 | `negative-answers` lifecycle_click_test:1842, checks it without naming it |
| `needsWrite`:970 | `lifecycle_click/needs-write?` 278 | `negative-answers` lifecycle_click_test:1842, calls it |
| `closed`:980 | `lifecycle_click/closed?` 268 | `negative-answers` lifecycle_click_test:1842, calls it |
| `offer`:1156 | `lifecycle_click/offer` 367 | `negative-answers` lifecycle_click_test:1842, checks it without naming it |
| `oldOffer`:1275 (theorem) | `lifecycle_click/offer` 367 | `separate-requests` plan_next_move_test:323, checks it without naming it |
| `askNow`:1882 | `lifecycle_split/ask-now?` 604 | `declined-division` lifecycle_split_move_test:231, calls it |
| `describe`:2165 | `lifecycle_click/describe` 886 | `negative-answers` lifecycle_click_test:1842, calls it |
| `noWriting`:2369 (theorem) | `lifecycle_click/apply` 1006<br>`lifecycle_click/closed?` 268 | `negative-answers` lifecycle_click_test:1842, names it |
| `noDivision`:2381 (theorem) | `lifecycle_click/apply` 1006<br>`lifecycle_click/closed?` 268 | `negative-answers` lifecycle_click_test:1842<br>`declined-division` lifecycle_split_move_test:231, names it |
| `stillClosed`:2491 (theorem) | `lifecycle_click/closed?` 268 | `negative-answers` lifecycle_click_test:1842, names it |

`SituatedMove.lean` and `SituatedNextMove.lean`:

| Lean | Clojure | Checked by |
|---|---|---|
| `given`:182 | `plan_move/given` 58 | `negative-reasons` plan_move_test:263, checks it without naming it |
| `why`:188 | `plan_move/why` 68 | `negative-reasons` plan_move_test:263, checks it without naming it |
| `splitClosed`:136 (theorem) | `lifecycle_split/ask-now?` 604 | `declined-division` lifecycle_split_move_test:231, checks it without naming it |
| `closedWrite`:139 (theorem) | `lifecycle_click/offer` 367 | `negative-answers` lifecycle_click_test:1842<br>`separate-requests` plan_next_move_test:323, checks it without naming it |
| `closedSplit`:158 (theorem) | `lifecycle_split/split-offers` 643 | `declined-division` lifecycle_split_move_test:231, checks it without naming it |
| `oldEntries`:187 (theorem) | `plan_next_move/choose` 70 | `separate-requests` plan_next_move_test:323, names it |
| `oldChoice`:438 (theorem) | `plan_next_move/choose` 70 | `separate-requests` plan_next_move_test:323, names it |

`SelectionFeasibilityClicks.lean` (WithoutResult) and `WholeClickSplit.lean` (NoDivision), the runs:

| Lean | Clojure | Checked by |
|---|---|---|
| `writerReturned`:205 (theorem) | `whole_click/click` 281 | `writer-answer` whole_click_test:1909, checks it without naming it |
| `writerAnswer`:236 (theorem) | `whole_click/click` 281<br>`whole_click/check` 338 | `writer-answer` whole_click_test:1909, checks it without naming it |
| `noWriterAgain`:263 (theorem) | `whole_click/click` 281 | `writer-answer` whole_click_test:1909, checks it without naming it |
| `writerNewText`:306 (theorem) | `plan_move/reasons` 92 | `writer-answer` whole_click_test:1909, checks it without naming it |
| `writerChangedClick`:319 (theorem) | `whole_click/click` 281 | `writer-answer` whole_click_test:1909, checks it without naming it |
| `four`:221 (theorem) | `whole_click/click` 281<br>`whole_click/check` 338 | `no-division` whole_click_test:1942, names it |

- These rows replace the older ones of the same name above, which cite earlier commits and give the rule without the negative answers.
- **Asked separately:** after "I did not write one" the row offers no fit and no writing on that text, and a split it has earned is still offered (test `separate-requests`).
- **The seats' side is built** (P-A9-39, claude-79's section): the readers give these answers, and the click goes on.
- **Not built from this commit:** the split after "not done" (`workerReady`, `listedAsk`, not verified) and the length ending in the `NoDivision` run, which is saved here without a trail entry.

### Copies and a pattern's writer, at mathlib4 `53effdc754` (V-LEAN-113; C56)

| Lean | Clojure | Checked by |
|---|---|---|
| `LifecycleClick.copied`:2112 | `lifecycle_click/copied?` 1114 | `copy-and-new` lifecycle_click_test:1901, checks it without naming it |
| `LifecycleClick.usable`:2114 | `lifecycle_click/usable?` 1119 | `copy-and-new` lifecycle_click_test:1901, checks it without naming it |
| `LifecycleClick.additions`:2120 | `lifecycle_click/additions` 1132 | `copy-and-new` lifecycle_click_test:1901, checks it without naming it |
| `LifecycleClick.supplyTrail`:2183 | `lifecycle_click/supply-trail` 1137 | `copy-and-new` lifecycle_click_test:1901, checks it without naming it |
| `LifecycleClick.writtenBy`:1065 | `lifecycle_click/written-by?` 338 | `writer-later` lifecycle_click_test:1942, checks it without naming it |
| `LifecycleClick.mayJudge`:1073 | `lifecycle_click/may-judge?` 353 | `writer-later` lifecycle_click_test:1942, checks it without naming it |

### A split asked for after "not done", at mathlib4 `53effdc754` (V-LEAN-113, V-LEAN-114; C58)

| Lean | Clojure | Checked by |
|---|---|---|
| `LifecycleClick.workerReady`:868 | `lifecycle_click/worker-ready?` 757 | `worker-readiness` whole_click_test:2153<br>`worker-first-work` whole_click_test:2077, checks it without naming it |
| `LifecycleClick.listedAsk`:1767 | `lifecycle_split/listed-ask?` 283 | `worker-readiness` whole_click_test:2153, checks it without naming it |
| `LifecycleClick.canAsk`:1772 | `lifecycle_split/can-ask?` 292 | `worker-first-work` whole_click_test:2077<br>`no-worker-report-keeps-plan` whole_click_test:2188, checks it without naming it |

### A fit and a draft after the mission file moved, at mathlib4 `dc6ad3e244` (V-LEAN-115; C59)

| Lean | Clojure | Checked by |
|---|---|---|
| `LifecycleFirstFit.Cited`:30 | `lifecycle_first_fit/cited-conditions` 158 | `moved-positive-fit` lifecycle_click_test:1541<br>`old-fit-excluded` lifecycle_click_test:1568<br>`moved-fit` whole_click_test:1698, checks it without naming it |
| `LifecycleClick.parentOn`:1760 | `lifecycle_split/parent-on?` 260 | `moved-draft` lifecycle_split_move_test:57<br>`moved-draft-parent-conditions` lifecycle_split_move_test:77, checks it without naming it |

### A fit that leaves out something owed is a candidate part, at mathlib4 `ba95877c7f` (V-LEAN-121, its moves and choices; C62)

| Lean | Clojure | Checked by |
|---|---|---|
| `LifecycleClick.owed`:1164 | `lifecycle_click/owed` 408 | `owed-and-parts` lifecycle_split_test:1556, calls it |
| `LifecycleClick.inHandParts`:1169 | `lifecycle_click/in-hand-parts` 455 | `owed-and-parts` lifecycle_split_test:1556<br>`narrow-and-covering-supply` plan_move_test:284, calls it |
| `LifecycleClick.coversKey`:1184 | `lifecycle_click/full-note` 475<br>`lifecycle_click/covering-note` 466 | `narrow-and-covering-supply` plan_move_test:284, checks it without naming it |
| `LifecycleClick.typingKeys`:1188 | `lifecycle_click/typing-actions` 481 | `narrow-and-covering-supply` plan_move_test:284, checks it without naming it |
| `LifecycleClick.narrow`:999 | `lifecycle_click/narrow` 697 | `owed-and-parts` lifecycle_split_test:1556, calls it |
| `LifecycleClick.maySplit`:1220 | `lifecycle_click/may-split?` 705 | `owed-and-parts` lifecycle_split_test:1556, calls it |
| `LifecycleClick.offer`:1244 | `lifecycle_click/offer` 491 | `owed-and-parts` lifecycle_split_test:1556<br>`narrow-and-covering-supply` plan_move_test:284, calls it |
| `LifecycleClick.noSingleFit`:1230 (theorem) | `lifecycle_click/in-hand-parts` 455 | `owed-and-parts` lifecycle_split_test:1556, checks it without naming it |
| `SituatedMove.matchesFit`:69 | `plan_move/matches-fit?` 39<br>`plan_move/matches-note?` 25 | `narrow-and-covering-supply` plan_move_test:284, checks it without naming it |
| `SituatedMove.lackingList`:178 | `plan_move/lacking-list?` 81 | `narrow-and-covering-supply` plan_move_test:284, calls it |
| `SituatedNextMove.beforeFit`:386 | `plan_next_move/before-fit` 62 | `cross-row-order` plan_next_move_test:363, calls it |
| `SituatedNextMove.ordered`:445 | `plan_next_move/before-fit` 62 | `cross-row-order` plan_next_move_test:363, checks it without naming it |
| `SituatedMissionTrial.credit`:51 | `plan_typing_choice/credit` 61 | `credit-for-complete-typing` plan_typing_choice_test:1076, calls it |
| `SituatedMissionTrial.allowed`:63 | `plan_typing_choice/good?` 96 | `credit-for-complete-typing` plan_typing_choice_test:1076, calls it |
| `SituatedFitRow.InHand`:46 | `plan_typing_choice/in-hand` 256 | `narrow-and-covering-supply` plan_move_test:284, checks it without naming it |

- These rows take the place of the earlier rows of `narrow`, `maySplit`, `fitsInHand` in the menu, `ordered`, `lackingList`, `matchesFit` and `InHand` on this page.
- The three clicks of the two-fact mission (`firstFour`, `secondFour`, `third`) are `split-through-three-clicks` in whole_click_test.
- **Two places where the code is narrower than the Lean.** `coversKey` takes any covering note of a key that is in hand; the code takes a covering note that is itself usable, because `heldFit` asks for one before the typing is done. `typingKeys` can list a key twice; the menu lists it once, as `names` does.
- **Scores after the draft.** The code's G is 4 log 3 above the decimals in V-LEAN-121 section 8 (38.317888 against 33.923439) for every plan alike. Its trial counts outcomes over two entries, the request and the draft; the decimals are what one entry gives. The decimals are not a theorem; the comparison is, and it agrees.

### What a fit leaves out, saved with it, at mathlib4 `8bb263321b` (V-LEAN-128; C66)

| Lean | Clojure | Checked by |
|---|---|---|
| `EntryOn.fitted`, its comparison; `recordFit` | `lifecycle_click/record-fit` 1193 | `saved-fit-comparison` lifecycle_click_test:2063<br>`rejected-fit-has-no-comparison` lifecycle_click_test:2093 |
| `missing`:641 | `lifecycle_click/missing` 414 | `saved-fit-comparison` lifecycle_click_test:2063 |
| `comparisonIndependent`:3589 (theorem) | no reader of the comparison in `lifecycle_click` or `plan_move` | `comparison-independent` plan_move_test:313, which also compares menus, scores and the choice; the theorem covers the parts only |
| `WholeClickSplit.firstFitRecorded`:156 (theorem) | `whole_click/click` | the three clicks with a partial fit, whole_click_test:2023 |

- An empty set means compared and nothing left out. `nil` in the Lean means not compared; the code never writes it.

### A failed fill with an argument, a second verdict and a diagnosis, at mathlib4 `164c727567` (V-LEAN-124; C64)

| Lean | Clojure | Checked by |
|---|---|---|
| `LifecycleClick.FillReview`:200, `validReview`:2527 | `lifecycle_click/valid-review?` 1183 | `fill-review-carrier` lifecycle_click_test:517<br>`invalid-fill-reviews` lifecycle_click_test:538, fifteen reviews refused whole |
| `LifecycleClick.finalVerdict`:2524 | `lifecycle_click/final-verdict` 1177 | `fill-review-carrier` lifecycle_click_test:517<br>`review-without-second-verdict` lifecycle_click_test:570 |
| `LifecycleClick.FillAudit`:204, `auditOf`:2541 | `lifecycle_click/audit-of` 1200 | `fill-review-carrier` lifecycle_click_test:517<br>`diagnosis-examples` whole_click_test:2228 |
| `LifecycleClick.typingBelief`:454, a fault in the statement | `lifecycle_click/typing-belief` 708 | `diagnosis-examples` whole_click_test:2228<br>`after-diagnosis` whole_click_test:2256<br>`only-a-statement-fault-opens-a-split` whole_click_test:2303 |

- The seat half (asking for the argument, the second verdict and the diagnosis) is claude-79's and not built: today every review in a test is supplied by a script.

### A split may add one lemma, at mathlib4 `717bc2ca81` (V-LEAN-140; C67)

| Lean | Clojure | Checked by |
|---|---|---|
| `LifecycleClick.spareNames`:2085 | `lifecycle_split/spare-names` 323 | `lemma-names` lifecycle_split_test:1629 |
| `LifecycleClick.rowFacts`:2090, `reservedNames`:2093, `newNames`:2097 | `lifecycle_split/row-facts` 342, `reserved-names` 360, `new-names` 366 | `lemma-names` lifecycle_split_test:1629 |
| `LifecycleClick.inheritedNames`:2104, `namesOK`:2107 | `lifecycle_split/inherited-names?` 371, `names-ok?` 389 | `inherited-name-at-live-limit` lifecycle_split_test:1672<br>`inference-exception` lifecycle_split_test:1684<br>`name-limit-reasons` lifecycle_split_move_test:324 |
| `LifecycleClick.fromList`:2030, `singleMiss`:2052, `listedAsk`:2065 | `lifecycle_split/from-list` 252, `single-miss?` 300, `listed-ask?` 307 | `single-list-and-empty-list` lifecycle_click_test:1396<br>`single-miss` lifecycle_split_test:1711 |
| `LifecycleClick.workerReady`:1030 | `lifecycle_click/worker-ready?` 875 | `whole-click-lemma` whole_click_test:2508, checks it without naming it |

- **Known difference, until C69B:** the plan counts a last part's success without its lemma. In the quoted example the code chooses review where the Lean chooses two more fits.

### Hand-over knows that one row needs another, `SituatedHandOver.lean` at mathlib4 `1a8cc3822e` (V-LEAN-122, 137, 143; C69A)

| Lean | Clojure | Checked by |
|---|---|---|
| `mark`:141, `written`:146, `result`:151 | `plan_typing_choice/mark` 355, `written` 370, `result` 384 | `overlapping-needs` plan_typing_choice_test:1337<br>`release-and-free` plan_typing_choice_test:1357<br>`future-typing-releases-work` plan_typing_choice_test:1386 |
| `free`:156 | `plan_typing_choice/free?` 342 | `release-and-free` plan_typing_choice_test:1357<br>`free-forecast-controls` plan_typing_choice_test:1419 |
| `endpoint`:303, `massBy`:103, `predict`:312 | `plan_typing_choice/endpoint` 392, `mass-by` 448, `predict` 482 | `overlapping-needs` plan_typing_choice_test:1337<br>`released-outcome-and-replay` plan_typing_choice_test:1405 |

- **Live:** none of 221 open missions has an unmet need at a fresh start, so they go through the old path. The new path has run on prepared missions only.
- **Limit:** needs inside a split are ignored in the forecast until C69B.

### What steps cost, `LifecycleCostTable.lean`, `LifecycleCostLearning.lean` and `LifecycleClick.lean` at mathlib4 `10cdf1a1fb` (V-LEAN-142, 146, 148, 149; C70A)

| Lean | Clojure | Checked by |
|---|---|---|
| `Counts`:34, `seed`:41, `Table`:118, `initial`:124 | `lifecycle_cost/initial-costs` 106 | `starting-columns` lifecycle_cost_test:22 |
| `seedTotal`:49, `startLaw`:69, `otherColumn`:90 (theorems); `one`:113, `many`:119 in `LifecycleCostLearning` | `lifecycle_cost/cost-forecast` 117 | `starting-columns` lifecycle_cost_test:22 |
| `column`:12 in `LifecycleCostLearning`; `usedForChoice`:432 | `lifecycle_cost/cost-kind` 14, `used-for-choice?` 22 | `column-and-reading` lifecycle_cost_test:41 |
| `Measurement`:100, `Receipt`:108, `Receipt.level`:113 | `lifecycle_cost/receipt-error` 49, `receipt-level` 58 | `column-and-reading` lifecycle_cost_test:41<br>`malformed-costs` lifecycle_cost_test:68 |
| `add`:77, `update`:126, `carry`:177; `updateNames`:150, `firstReceipt`:163, `betweenClicks`:228 (theorems) | `lifecycle_cost/update-costs` 142, `carry-costs` 149 | `column-and-reading` lifecycle_cost_test:41 |
| `LifecycleClick.liveWins`:973, `beats`:978; `score`:261, `wins`:268 | `lifecycle_click/wins` 611, `beats` 638 | `learned-scores` lifecycle_cost_test:106<br>`learned-retry` lifecycle_cost_test:136 |
| `LifecycleClick.holeScore`:1612 | `lifecycle_click/trial-on` 602 | `learned-scores` lifecycle_cost_test:106 |
| `LifecycleClick.startWin`:982, `liveHalf`:985; `SituatedNextMove.startingScore`:332 (theorems) | the same functions | `learned-scores` lifecycle_cost_test:106<br>`fresh-and-failed-scores` hole_steps_test |
| `SituatedSplitRow.fillChance`:43, its counts | `plan_split_row/fill-chance` 20 | `split-uses-current` lifecycle_cost_test:173 |

- **Nothing gives the table a reading yet.** The receipts of a click, and the saved counts, are C70's second half. Until then every choice is the one made without a table.
- At the starting counts every hole score is log 2 / 42 higher than the fixed one, for every action alike. This replaces the G values of the hole trial given in the older rows of this page.

### A click that ends at its planned length saves that ending, `WholeClick.lean` at mathlib4 `944b9ed128` (V-LEAN-115; C60)

| Lean | Clojure | Checked by |
|---|---|---|
| `MoveOn.typed`, `MoveOn.created`, `remaining`, `TraceOn.left` | `whole_click/typed?`, `created?`, `left` | `saved-length-and-grace`, `review-and-batch-at-length` whole_click_test |
| `TraceOn.lengthEntry`, `TraceOn.saved`, `closeStore` at the length | `whole_click/length-entry`, `whole_click/close-store`, `lifecycle_click/append-passive` | `saved-length-and-grace` whole_click_test |
| `previousBare` | `lifecycle_click/previous-bare?` | `saved-length-and-grace` whole_click_test |
| `LifecycleClick.oneLengthGrace`, as layer 1 reads it | claude-77's `selection_feasibility` (P-L1-34) | `saved-length-and-grace` whole_click_test: 2/11 after a bare ending, 2/3 when a usable fit is left |

### A skim's answer saved in the mission, and its yes on a failed row: `WholeClick.lean` and `LifecycleClick.lean` at mathlib4 `27417f110c` (V-LEAN-135, 138; C68). Nothing asks a skim yet

| Lean | Clojure | Checked by |
|---|---|---|
| `WholeClick.rowFailure`, `LifecycleClick.closesFailures`, `failurePrior` | `lifecycle_skim/row-failure`, `closes-failures?`, `failure-prior` | `failureOfRow` lifecycle_skim_test |
| `WholeClick.lastFailure`, `consumed`, `canRead`, `SkimNote.used` | `lifecycle_skim/last-failure`, `consumed?`, `can-read?` | `lastFailureSkim`, `spent-noThird-changedQuestion` lifecycle_skim_test |
| `WholeClick.skimRefusal` | `lifecycle_skim/skim-refusal` | `skim-refusals-and-question-periods`, `explain-failed-row`, `utf8-span-bounds` lifecycle_skim_test |
| `WholeClick.skimChecked`, `saveReading` | `lifecycle_skim/save-reading` | `saved-skim-raises-failed-row`, `quiet-skim` lifecycle_skim_test |
| `LifecycleClick.preamble`, `skimOnly`, `begun`, `resumeOn` | `lifecycle_click/preamble-size`, `begun?`, `resume` | `before-start` lifecycle_skim_test |
| `WholeClickSplit.SkimCitation.firstList`; `parentStatement` after skims | `lifecycle_split/parent-statement`, `source-text` | `skim-list-source` lifecycle_skim_test |
| `mayAnswer`, `answerTarget` with a skim | `lifecycle_click/may-answer?`, `answer-target` | `skim-in-worker-history-and-answer-suffix` lifecycle_skim_test |

- A disagreement between a reader's answer and its words (`:disagreed`) is a field of the frame, not of the Lean. The store's half is in claude-79's section.

### Which class a click's ending teaches layer 1: `WholeClick.lean` at mathlib4 `58c9dbb474` (V-LEAN-167; C76, joined to the click by C81)

| Lean | Clojure | Checked by |
|---|---|---|
| `MoveOn.outcome` | `whole_click/outcome` | `outcome-reads-the-new-fill` click_ending_class_test |
| `TraceOn.endingClass` | `whole_click/ending-class` | `typed-return` (theorem `Wait.typedReturn`), `held-failure-and-other-endings`, `pass-and-delivery-precedence`, `length-grace-and-return` click_ending_class_test |
| `ClickRecordOn.endingClass` | `whole_click/record-class` | `delivered-and-records` click_ending_class_test |

### The certificates of layers 2 and 3 are checked against the intended model (claude-67's item 97 (c); C75)

This is a rule of the engine's checker (`trial/intended-settings`, `trial/check-record` with settings), not a statement of the layer's own Lean. The model, its preference, habit, horizon and stop test are built again from the save, the view and the planned length that the checker is given. They are never read from the record.

| What is checked | Clojure | Checked by |
|---|---|---|
| The settings of a model, normalised as the run does | `lifecycle_first_step/settings-for`, `plan_typing_choice/settings-for`, `plan_next_move/decision-settings` | the seven tests below |
| The hole's trial in a decision of its own | `lifecycle_click/check` | `click-certificate-uses-intended-prior` plan_move_test |
| The first step | `lifecycle_first_step/check`, which now takes the state from its caller | `first-step-certificate-uses-intended-preference-and-start` plan_move_test |
| The plan and the hole trial of one move | `plan_move/certificates-valid?`, `plan_next_move/check` | `move-plan-certificate-uses-intended-habit`, `move-hole-certificate-reads-the-working-costs`, `next-move-checks-the-expanded-preference` plan_move_test |
| A mission's plan, with the allowed plans only | `plan_typing_choice/check-trial`, `check` | `prepared-plan-checks-the-intended-horizon`, `example-plan-checks-the-intended-stop-test` plan_move_test |
| Every decision of a click, each on the save before it | `whole_click/trace-certificates?` | whole_click_test, the altered-record cases |

- In each of the seven tests the altered record is a valid run of another model: checked by itself it passes, checked against the intended model it fails with the differing field named.

### Each step's cost is recorded, and the next choice reads it: `WholeClick.lean` at mathlib4 `10cdf1a1fb` (V-LEAN-149; C70B). The click entry supplies the frame and, at the start of each click, the initial table

| Lean | Clojure | Checked by |
|---|---|---|
| `working` | `whole_click/working`, the cost table and the learned preference (C82) | `measured-click-and-checkpoints` whole_click_test |
| `measure` | `whole_click/receipt-for` | `frame-measures-only-completed-actions` whole_click_test |
| `TraceOn.receipts`, `receiptsAt`, `costAt`, `TraceOn.costIssue` | `receipts`, `receipts-at`, `costs-at`, `cost-issue` in whole_click | `measured-click-and-checkpoints`, `unmeasured-delivery-still-saves` whole_click_test |
| `machineAt`, `carryTo` | `whole_click/machine-at`, `carry-to`, the store and the costs | `measured-click-and-checkpoints` whole_click_test |
| `LifecycleFillCostLabel.fill`, `typing` (`eafe84f68a`, V-LEAN-152; C70C) | the saved fill and the saved typing have no `:cost` | `saved-observations-have-no-cost-label`, `cost-labels-refused-before-writing-a-fill` whole_click_test |

### A part of a split found impossible: `LifecyclePartRefuted.lean`, `PartRefutedClick.lean`, `PartReturn.lean`, `PartRouting.lean` at mathlib4 `6c69a2b116` (V-LEAN-150, 151, 154b; C71)

| Lean | Clojure | Checked by |
|---|---|---|
| `LifecycleSplit.Refuted.refusal` | `lifecycle_part_refuted/refusal` | `refused-readings-and-spent-revisions` lifecycle_part_refuted_test |
| `Refuted.retire`, the whole change of the table | `lifecycle_part_refuted/retire` | `withdrawn-and-delivery`, `ending-a-nested-division`, `lemma-and-step`, `inquiry-keeps-alternate-support`, `ending-a-division-also-ends-standing-descendants` lifecycle_part_refuted_test |
| `Cases.Again.reopens`, `secondTable` | the same, then a new split of the returned parent | `returned-parent-can-be-divided-again` lifecycle_part_refuted_test |
| `PartRefutedClick.ordinaryResult`, `observed`, `threeClicks` | `lifecycle_click/apply` and `whole_click/click` on a judged reading after the fill | `reading-after-failure-only`, `three-clicks-and-the-return` part_refuted_click_test |
| `freshLimit`, `changes`, `operatorReset` | the failures counted again from the parent's return | `failure-spell-restarts-for-the-parent-and-reopened-rows`, `yes-restores-the-first-prior-of-the-new-spell` part_refuted_click_test |
| `PartReturn.newParts`, `twoEnds`, `missingName`, `returnWithoutEnds`; `PartRouting.NameCase.routedB` | the parent's name put back where a removed part was named | `returning-a-parent-after-another-division-ended`, `turn-back-before-expanding-the-latest-division`, `parent-returns-with-names-of-the-active-split` part_refuted_click_test |

- The Lean proves no general statement that every saved table keeps its names present (`reachableGap`).

### Naming a mission's benefit: `WholeClickNaming.lean` at mathlib4 `d05413fffe` (V-LEAN-157; C77). Called by `click_dispatch` (C84), which `click-entry/click!` calls when it is given a reader

| Lean | Clojure | Checked by |
|---|---|---|
| `accepts` | `lifecycle_naming/accepts?` | `each-acceptance-condition` lifecycle_naming_test |
| `asked`, `Turn.closed` | `lifecycle_naming/turn` | `named-click`, `a-turn-teaches-at-most-one-reading`, `repeats-and-superseded-links` lifecycle_naming_test |
| `answerPurpose` | `lifecycle_naming/answer-purpose` | `an-operator-can-name-through-an-open-purpose`, `a-purpose-answer-restores-no-failed-row` lifecycle_naming_test |
| `LifecycleClick.NamingAnswer` on disk | `saved_store` refuses any other form through `saved_name/naming-entry?`, on write and on read; a link with nothing in the trail to back it is not refused there, since that needs the file's row | `naming-turns-round-trip-with-their-endings`, `malformed-naming-entries-name-their-position` saved_store_test |
| `purposeAnswer`, `afterNaming`, `closedPurpose` through the files | `operator_answer/write!` | `purpose-answer-saves-the-operators-benefit`, `after-naming-the-earlier-purpose-is-still-open`, `closed-purpose-refuses-each-superseding-case` operator_answer_test |
| `LifecycleClick.preamble` with naming turns | `lifecycle_click/preamble-size` | `the-preamble-and-the-parent` lifecycle_naming_test |
| `restore`, `restoredIds` | `lifecycle_click/restore` | `a-purpose-answer-restores-no-failed-row` lifecycle_naming_test |
| `passive`, `namingTarget` | `lifecycle_click/answer-target` and the work tests | `naming-is-passive-work-and-no-answer-target` lifecycle_naming_test |

- An answer to "what is this mission for?" names the benefit and restores no failed row: its reasons hold no "not better", so a row at 1/10 stays there.

### The learned preference is read at the hole and carried through the click: `LifecycleClick.lean`, `WholeClick.lean` and `WholeClickLearning.lean` at mathlib4 `58c9dbb474` (V-LEAN-167; C80, C81, C82)

| Lean | Clojure | Checked by |
|---|---|---|
| `LifecyclePreferenceTable.Readout`, `startReadout`, `LifecycleClick.liveWins` | `learned_preferences/readout-preference`, `starting-readout`, `project`, read by `lifecycle_click` and `lifecycle_first_step` | `starting-readout`, `one-pass-and-order`, `learned-hand-over`, `supplied-preference-must-match` lifecycle_live_preference_test |
| `WholeClickLearning.cheapWait`, `costShift`, `freshScores` | the same scores at the hole | `guarded-readings-and-cheap-wait` lifecycle_live_preference_test |
| `working`, `afterReceipt` | `whole_click/working`; the two tables are read by the choice and never saved in the mission file | `working-uses-both-histories` whole_click_test, `working-copy-only` lifecycle_live_preference_test |
| `MoveOn.learn`, `TraceOn.learnWait`, `learnAt` | `whole_click/learn-move`, `learn-wait`, `learn-at` | `click-learning-and-the-next-choice`, `wait-and-typed-return-teach-different-readings`, `learning-the-counted-fill`, `every-move-uses-its-receipt` whole_click_test |
| `ClickRecordOn.closedAt`, `preferenceAt` | `whole_click/closed-at?`, `preference-at` | `preference-checkpoints-and-ordered-learning`, `click-identity-and-the-worked-relation` whole_click_test |
| `machineAt`, `carryTo`, the preference as well as the costs | `whole_click/machine-at`, `carry-to` | `carry-two-clicks-and-never-higher`, `measured-loop-and-checkpoint-agree` whole_click_test |
| The loop reads what its own earlier moves taught | `whole_click/drive`, `check-trace` | `second-row-reads-the-final-verdict`, `fourth-pass-opens-the-second-row`, `three-and-four-passes-change-the-whole-click`, `loops-stop-learning-at-a-cut-or-without-a-frame` whole_click_test |

- Outside the Lean: a malformed book refuses the click (`:invalid-preference-book`), an absent one is the starting book, and a trace names its starting book when it is another one (`:starting-preferences`), so that a replay can tell two histories with the same scores apart (`receipt-identity-matters-even-when-scores-match`, `replay-uses-the-input-book`).
- No book is kept between two live clicks yet (claude-79's P-A9-60).

### A split review whose cost was not measured is saved without a level (C72)

| Rule | Clojure | Checked by |
|---|---|---|
| claude-67's ruling on item 95, for the case that `LifecycleFillCostLabel` at mathlib4 `3335d493f1` (V-LEAN-153) does not prove | `lifecycle_split`: a part's reading and an already built part keep `:cost` when it was measured and leave the key out when it was not; the click then ends unmeasured | `split-review-cost-forms`, `split-level-does-not-change-acceptance`, `levelled-and-unlevelled-parts-restore-the-same-parent`, `unlevelled-reviews-survive-further-division-and-retirement` in the split tests, `unmeasured-split-review-is-saved-before-the-cut` whole_click_test |

- This form rests on a reading of the Lean, not on a theorem, for everything after the first offers that follow the split.

### The click's loop as checked code, and comparisons without a result (C79, C83)

These change how the code is laid out, not what the Lean states.

- C79: `whole_click/recorded-trace` and `replay` take the replies as data; only the part that asks a seat is outside the checked functions (`recorded-data-replays-each-ending`, `edge-uses-the-request-and-checked-ending` whole_click_test).
- C83: a comparison of two patterns whose text is unavailable, or whose writer is unknown, returns `{:refusal ..}` from `lifecycle_click` and `plan_move` where it threw before (`boundaries-and-first-refusal`, `assumptions-checked-before-equality`, `old-writer-cannot-be-a-judgment`, `no-draft-from-a-refusal` lifecycle_refusal_test). A click that reaches its length without knowing what is left writes no length ending (`no-length-entry-without-a-comparison` whole_click_test).
- A record that is outside the Lean never gets a valid certificate; `check` names `:outside-lean`.

### A click asks its questions, then names a benefit or works: `WholeClickSkim.lean` and `WholeClickNaming.lean` at mathlib4 `d05413fffe` (V-LEAN-145, V-LEAN-157; C84). `click-entry/click!` calls it when it is given a reader

| Lean | Clojure | Checked by |
|---|---|---|
| `WholeClickNaming.ready`, `WholeClickSkim.initial` | `click_dispatch/begin` | `saved-name-precedes-the-questions-and-work`, `budget-and-candidate-lists` click_dispatch_test |
| `WholeClickSkim.drive`, one answer at a time | `click_dispatch/take-reading` | `refused-readings-use-the-id-and-malformed-ones-do-not-write`, `budget-and-candidate-lists` click_dispatch_test |
| `handoff`, `naming`, `dispatch` | `click_dispatch/after-readings` | `unnamed-winner-remains-in-wide-selection`, `tied-questions-clear-the-draw-for-both-decisions`, `a-mixed-list-keeps-the-judged-list-for-ordinary-work`, `ordinary-work-uses-the-new-reading-and-the-old-fields`, `a-failed-decision-keeps-the-readings-and-ordinary-work` click_dispatch_test |
| `WholeClickNaming.naming`, `Turn.storeAt` | `click_dispatch/naming-turn`, `turn-store-at` | `naming-is-the-entire-turn`, `rejected-or-repeated-names-leave-the-purpose-answerable`, `purpose-return-can-be-answered-and-other-work-continues` click_dispatch_test |
| `WholeClickSkim.checkpoint`, `waitingCount` | `click_dispatch/checkpoint`, `waiting-count` | `waiting-count-is-given-the-file-roster` click_dispatch_test |
| `dispatchRecord` | `click_dispatch/dispatch-record`, `check-naming` | `naming-is-the-entire-turn` click_dispatch_test |
| `fileDispatch` | the same record as without a dispatcher when every file names its benefit | `all-file-names-keep-the-ordinary-record` click_dispatch_test |
| `machineAt`, `namingKeepsTables`, `workMachine`, `checkpointStore` (fa75aae1de, V-LEAN-174; C91) | `click_dispatch/machine-at`; nothing calls it yet | `naming-carries-the-starting-tables`, `unnamed-winner-remains-in-wide-selection`, and every dispatch in click_dispatch_test through `record-with-checkpoints` |
| `carryTo`, `namingPreference`, `carryNamedTrail`, `carryPurposeTrail`, `namingCarriesHistory`, `workCarriesMachine` (fa75aae1de, V-LEAN-174; C91) | `click_dispatch/carry-to`; nothing calls it yet. Outside the Lean: a refused record, cost table or preference book is returned by name | `naming-carries-the-starting-tables`, `carry-rereads-the-named-mission-on-its-next-click`, `handoff-refusals-are-values` click_dispatch_test |

- What a naming turn hands on (item 21: both tables unchanged) is in the Lean since fa75aae1de and built as `machine-at` and `carry-to` above (C91). The outer run does not call them yet.
- Outside the Lean: a third result, `:outside-lean`, when a record cannot be decided; it keeps the readings already made.

### One choice of plan within a caller's fuel: `PlanSearch.lean` and `SituatedPlanFuel.lean` at mathlib4 `761fc87acf` (V-LEAN-136, V-LEAN-161; C86). No live entry calls it yet

| Lean | Clojure | Checked by |
|---|---|---|
| `SituatedPlanFuel.sequences`, `padded`, `plans` | `plan_fuel/sublists`, `permutations`, `allowed-plans` | `mathlib-list-order` plan_fuel_test |
| `catalogueOrder`, `requestOrder`, `ordinaryOrder`, `splitOrder`, `count` | `plan_fuel/ordered-entries`, `listing` | `catalogue-entries-keep-click-order`, `request-entries-keep-click-order`, `agrees-with-ordinary-choice` plan_fuel_test |
| `PlanSearch.run`, `partition`, `label`, `leaders`; `SituatedPlanFuel.scan`, `Record` | `plan_fuel/scan-partition`, `label`, `sums`, `scan-record` | `mixed-comparison`, `budget-count-and-replay` plan_fuel_test |
| `exit`, `exitReturn`, `stopTie` | `plan_fuel/exit-move` | `zero-fuel-and-strict-stop`, `mixed-comparison` plan_fuel_test |
| `decide`, `completeChoice`, `exhaustion` | `plan_fuel/decide` | `agrees-with-ordinary-choice`, `mixed-comparison` plan_fuel_test |
| `resolve`, `decideMove` (held already and a missing pattern first) | `plan_fuel/decide` | `zero-fuel-and-strict-stop` plan_fuel_test |

- The caller gives the fuel; anything but a whole number of zero or more is refused, and there is no default.
- The recorded sums are the engine's masses over the plans looked at; the Lean's are not divided by their total. The order is the same.
- Outside the Lean: two sums whose bounds overlap without an exact witness of equality are a refusal, also when the fuel had run out and the sums would only have been evidence.

### A statement found at fault is written again: `LifecycleRetype.lean` and `SituatedRetyping.lean` at mathlib4 `761fc87acf` (V-LEAN-147, V-LEAN-160, V-LEAN-171; C87). The click entry asks its question since P-A9-70; no live click has run

| Lean | Clojure | Checked by |
|---|---|---|
| `LifecycleRetype.concerns`, `latest`, `finding`; `SituatedRetyping.fault` | `lifecycle_retype/concerns?`, `latest`, `finding`; `statement-fault?` | `finding-and-candidates`, `latest-on-the-row` lifecycle_retype_test |
| `openFor`; `openFault` | `open-fault?` | `open-row-guards` lifecycle_retype_test |
| `clear`, `withdraw` | `withdraw` | `finding-and-candidates` lifecycle_retype_test |
| `eligible`, `judged`, `candidate`, `candidates` | `candidate?`, `candidates` | `finding-and-candidates`, `covering-typing`, `reopened-parent`, `supplied-order` lifecycle_retype_test |
| `barred`, `usable` | `barred?`, `usable?` | `barred-statements` lifecycle_retype_test |
| `replacement`, `withdrawals`, `withdrawal`, `byConvention` | `withdrawals`, `withdrawal`, `by-convention` | `withdrawn-only-on-choice` lifecycle_retype_test |
| `reset`, `replace`, `retype`, `SituatedRetyping.write` | `write` | `withdrawn-only-on-choice`, `invalid-replacement-answers` lifecycle_retype_test |
| `question`, `faultEpoch`, `asked` (C88) | `unjudged-keys`, `fault-epoch`, `asked` | `stamp-before-the-answer`, `fault-epoch-and-exhaustion` fit_question_test |
| `sameQuestion`, `exhausted`, `closedQuestion`; `repeated`, `noGuess`, `onNoneFits`, `notFinished`, `changedQuestion` (theorems) | `same-question?`, `closed-question?` | `closing-only-the-same-question`, `fault-epoch-and-exhaustion` fit_question_test |
| `mechanical`, `stamp`, `remember`; `onMechanical` (theorem) | `mechanical?`, `stamp`, `remember` | `no-stamp-for-unsound-or-positive-batch`, `stamped-readers-and-nil` fit_question_test |

- `statement-fault?` alone decides whether a fill's audit blames the statement; item 5 will narrow it.
- Outside the Lean: a malformed answer or a trail that cannot be read is returned by name with the save as it was, the old statement still on the row.
- Not in this file: the forecast of a typing that replaces another, the names and the menu, and the question saved with a fit request.

### `PatternUse.lean` at mathlib4 `874f74f81d` (V-LEAN-126)

| Lean | Clojure | Checked by |
|---|---|---|
| `typing`:48 | `pattern_use/typing` 6 | `retyped-open-and-no-source` pattern_use_test:51, checks it without naming it |
| `division`:52 | `pattern_use/division` 18 | `partial-pass-and-shared-revision` pattern_use_test:73<br>`ties-absent-patterns-and-unlinked-first` pattern_use_test:152, checks it without naming it |
| `fill`:73 | `pattern_use/fill` 26 | `retyped-open-and-no-source` pattern_use_test:51, checks it without naming it |
| `Work.key`:68 | `pattern_use/work-key` 83 | `report-key-and-final-fill` pattern_use_test:177, calls it |
| `Use.accepted`:76 | `pattern_use/accepted?` 101 | `first-key-and-latest-matching-installation` pattern_use_test:128<br>`divided-and-refused` pattern_use_test:91, checks it without naming it |
| `Use.matches`:81 | `pattern_use/matches?` 107 | `first-key-and-latest-matching-installation` pattern_use_test:128<br>`partial-pass-and-shared-revision` pattern_use_test:73, checks it without naming it |
| `owner`:86 | `pattern_use/owner` 115 | `first-key-and-latest-matching-installation` pattern_use_test:128, checks it without naming it |
| `step`:91 | `pattern_use/step` 31 | `first-key-and-latest-matching-installation` pattern_use_test:128<br>`report-key-and-final-fill` pattern_use_test:177, checks it without naming it |
| `splitStep`:100 | `pattern_use/split-step` 41 | `partial-pass-and-shared-revision` pattern_use_test:73<br>`divided-and-refused` pattern_use_test:91, checks it without naming it |
| `weave`:109 | `pattern_use/divisions` 55<br>`pattern_use/events` 68 | `inconsistent-supplied-histories` pattern_use_test:113<br>`ties-absent-patterns-and-unlinked-first` pattern_use_test:152, checks it without naming it |
| `events`:116 | `pattern_use/events` 68 | `inconsistent-supplied-histories` pattern_use_test:113, checks it without naming it |
| `scan`:218 | `pattern_use/read-ledger` 125 | `first-unlinked-attempt-stays-unlinked` pattern_use_test:167, checks it without naming it |
| `read`:228 | `pattern_use/read-ledger` 125 | `fit-alone` pattern_use_test:38, calls it |
| `Ledger.results`:233 | `pattern_use/results` 145 | `partial-pass-and-shared-revision` pattern_use_test:73, checks it without naming it |
| `Ledger.status`:242 | `pattern_use/status` 157 | `divided-and-refused` pattern_use_test:91, checks it without naming it |
| `uses`:255 | `pattern_use/uses` 165 | `retyped-open-and-no-source` pattern_use_test:51, calls it |
| `Report.listed`:259 | `pattern_use/listed` 178 | `ties-absent-patterns-and-unlinked-first` pattern_use_test:152, calls it |
| `forPattern`:621 | `pattern_use/for-pattern` 190 | `retyped-open-and-no-source` pattern_use_test:51, calls it |
| `exactlyOnce`:565 (theorem) | `pattern_use/uses` 165<br>`pattern_use/listed` 178 | `exactly-once-on-click` pattern_use_test:209, names it |
| `fitAlone`:616 (theorem) | `pattern_use/events` 68 | `fit-alone` pattern_use_test:38, names it |
| `retyped`:648 (theorem) | `pattern_use/uses` 165 | `retyped-open-and-no-source` pattern_use_test:51, names it |
| `openUse`:653 (theorem) | `pattern_use/uses` 165 | `retyped-open-and-no-source` pattern_use_test:51, names it |
| `divided`:658 (theorem) | `pattern_use/uses` 165 | `divided-and-refused` pattern_use_test:91, names it |
| `partialPass`:695 (theorem) | `pattern_use/uses` 165 | `partial-pass-and-shared-revision` pattern_use_test:73, names it |
| `sharedRevision`:706 (theorem) | `pattern_use/uses` 165 | `partial-pass-and-shared-revision` pattern_use_test:73, names it |
| `rejected`:715 (theorem) | `pattern_use/uses` 165 | `divided-and-refused` pattern_use_test:91, names it |
| `noRetroactiveSource`:729 (theorem) | `pattern_use/uses` 165 | `no-retroactive-source` pattern_use_test:103, names it |
| `noSource`:736 (theorem) | `pattern_use/uses` 165 | `retyped-open-and-no-source` pattern_use_test:51, names it |

- **Nothing in a click reads this.** It is for the briefing, and no Lean declaration reads the report either. It learns nothing and changes no belief.
- **Two saves that contradict themselves are read, not refused** (V-LEAN-126, section 3; test `inconsistent-supplied-histories`): the place of a split is the length its original states.
- **Read by the briefing** (P-A15-5, claude-79's section): `click_briefing/patterns-text` calls `pattern-use/uses` once per mission, on its newest readable save among the supplied clicks, and prints the results per pattern and hash (tests `latest-written-history-once-in-either-order`, `partial-pass-and-shared-revision`, `refused-uses-have-no-results`). `joined` is used across missions only: two saves of one mission would count its work twice. No choice reads it.

### Ruling 29 B: after a failed fill a click stops, at mathlib4 `c4f17d0648` (V-LEAN-72)

Only what that commit itself changes. In these rows the Lean file is named, since the commit touches seven.

| Lean | Clojure | Checked by |
|---|---|---|
| `LifecycleHoleAttemptModel.passWeight`:20 | `lifecycle_provisional_settings/preference-weights` 110 | `verdict-and-cost-orders` lifecycle_provisional_settings_lean_test:18, checks it without naming it |
| `LifecycleHoleAttemptModel.failedWeight`:21 | `lifecycle_provisional_settings/preference-weights` 110 | `verdict-and-cost-orders` lifecycle_provisional_settings_lean_test:18, checks it without naming it |
| `LifecycleHoleAttemptModel.expensiveFactor`:22 | `lifecycle_provisional_settings/preference-weights` 110 | `verdict-and-cost-orders` lifecycle_provisional_settings_lean_test:18, checks it without naming it |
| `LifecycleHoleAttemptModel.provisionalPreference`:24 | `lifecycle_provisional_settings/preference-weights` 110 | `verdict-and-cost-orders` lifecycle_provisional_settings_lean_test:18, names it |
| `LifecycleHoleAttemptModel.positive`:33 (theorem) | `lifecycle_provisional_settings/preference-weights` 110 | `verdict-and-cost-orders` lifecycle_provisional_settings_lean_test:18, names it |
| `LifecycleHoleAttemptModel.verdictOrder`:37 (theorem) | `lifecycle_provisional_settings/preference-weights` 110 | `verdict-and-cost-orders` lifecycle_provisional_settings_lean_test:18, names it |
| `LifecycleHoleAttemptModel.costOrder`:42 (theorem) | `lifecycle_provisional_settings/preference-weights` 110 | `verdict-and-cost-orders` lifecycle_provisional_settings_lean_test:18, names it |
| `LifecycleHoleAttemptModel.crossTie`:48 (theorem) | `lifecycle_provisional_settings/preference-weights` 110 | `verdict-and-cost-orders` lifecycle_provisional_settings_lean_test:18, names it |
| `LifecycleHoleChoice.pref`:25 | `lifecycle_provisional_settings/preference` 119 | `verdict-and-cost-orders` lifecycle_provisional_settings_lean_test:18, checks it without naming it |
| `LifecycleHoleChoice.totalWeight`:27 (theorem) | `lifecycle_provisional_settings/preference-weights` 110 | `verdict-and-cost-orders` lifecycle_provisional_settings_lean_test:18, names it |
| `LifecycleHoleChoice.prefSum`:38 (theorem) | `lifecycle_provisional_settings/preference` 119 | `verdict-and-cost-orders` lifecycle_provisional_settings_lean_test:18, names it |
| `LifecycleHoleChoice.prefPos`:43 (theorem) | `lifecycle_provisional_settings/preference` 119 | `verdict-and-cost-orders` lifecycle_provisional_settings_lean_test:18, names it |
| `LifecycleHoleChoice.atZero`:154 (theorem) | `lifecycle_hole_choice/risk` 62 | `direct-risk-at-zero` lifecycle_hole_choice_test:159, names it |
| `LifecycleFirstStep.typeG`:97 | `lifecycle_first_step/decide` 137 | `scores-and-selection` lifecycle_first_step_test:21, checks it without naming it |
| `LifecycleFirstStep.stopG`:98 | `lifecycle_first_step/decide` 137 | `scores-and-selection` lifecycle_first_step_test:21, checks it without naming it |
| `LifecycleFirstStep.scores`:106 (theorem) | `lifecycle_first_step/decide` 137 | `scores-and-selection` lifecycle_first_step_test:21, names it |
| `LifecycleClick.retryScore`:658 (theorem) | `lifecycle_click/choose` 483 | `mixed-priors` lifecycle_click_test:97<br>`run-failed-fill` lifecycle_click_test:505, names it |
| `LifecycleClick.retryOrder`:678 (theorem) | `lifecycle_click/choose` 483 | `run-failed-fill` lifecycle_click_test:505, names it |
| `LifecycleClick.zeroScore`:693 (theorem) | `lifecycle_click/choose` 483 | `zero-score` lifecycle_click_test:680, names it |
| `LifecycleClick.zeroOrder`:718 (theorem) | `lifecycle_click/choose` 483 | `zero-score` lifecycle_click_test:680, names it |
| `LifecycleClick.freshWins`:755 (theorem) | `lifecycle_click/choose` 483 | `mixed-priors` lifecycle_click_test:97, names it |
| `LifecycleClick.run_failed_fill`:1048 (theorem) | `lifecycle_click/choose` 483 | `run-failed-fill` lifecycle_click_test:505, names it |
| `LifecycleSplit.Example.afterMismatch`:779 (theorem) | `lifecycle_click/choose` 483 | `stable-work` lifecycle_split_test:745, names it |
| `LifecycleNestedSplit.Nested.oldFirst`:315 (theorem) | `lifecycle_split/work` 554 | `nested-readings` lifecycle_split_test:815, names it |
| `WholeClick.Example.failedRun`:533 (theorem) | `click_entry/click!` 676 | `failed-fill-stops-with-moves-left` click_entry_test:610, names it |

- The three weights (4, 1/2, 1/2) are provisional, with no source for the values.

### `LifecycleSplit.lean` at mathlib4 `dd80d94311` (V-LEAN-87, V-LEAN-91, V-LEAN-105, V-LEAN-108)

| Lean | Clojure | Checked by |
|---|---|---|
| `Part.posterior`:25 | `lifecycle_split/posterior` 115 | `feasibility-controls-posterior` lifecycle_split_test:515, names it |
| `cut`:31 | `lifecycle_split/cut` 120 | `exact-shares` lifecycle_split_test:295, names it |
| `ratios`:33 | `lifecycle_split/ratios` 125 | `exact-shares` lifecycle_split_test:295, names it |
| `shares`:39 | `lifecycle_split/shares` 152<br>`lifecycle_split/exact-root` 133 | `exact-shares` lifecycle_split_test:295<br>`mixed-and-rise` lifecycle_split_test:528<br>`stable-work` lifecycle_split_test:745, names it |
| `shares_product`:59 (theorem) | `lifecycle_split/shares` 152 | `exact-shares` lifecycle_split_test:295, names it |
| `shares_inside`:70 (theorem) | `lifecycle_split/shares` 152 | `exact-shares` lifecycle_split_test:295, names it |
| `shares_equal`:100 (theorem) | `lifecycle_split/shares` 152 | `exact-shares` lifecycle_split_test:295, names it |
| `before`:105 | `lifecycle_split/before` 168 | `mixed-and-rise` lifecycle_split_test:528, names it |
| `after`:106 | `lifecycle_split/after` 174 | `stable-work` lifecycle_split_test:745, names it |
| `child`:111 | `lifecycle_split/child` 486 | `history` lifecycle_split_test:688, names it |
| `BuiltOK`:118 | `lifecycle_split/built-failures` 415 | `refused-builds` lifecycle_split_test:1051, names it |
| `route`:124 | `lifecycle_split/route` 496 | `routed-and-restored-needs` lifecycle_split_test:1288, calls it |
| `replace`:128 | `lifecycle_split/install` 506 |  |
| `goals`:131 | `lifecycle_split/install` 506 | `valid-conditions` lifecycle_split_test:602, names it |
| `install`:134 | `lifecycle_split/install` 506 |  |
| `Entry`:137 | `lifecycle_split/split` 517 | `malformed` lifecycle_split_test:653, names it |
| `mentioned`:144 | `lifecycle_split/mentioned` 177 | `history` lifecycle_split_test:688<br>`mentioned-answers` lifecycle_split_test:707<br>`mentioned-assumptions` lifecycle_split_test:1242, names it |
| `parentStatement`:166 | `lifecycle_split/parent-statement` 231 | `listed-parent` lifecycle_split_test:120, names it |
| `parentQuote`:180 | `lifecycle_split/parent-quote` 240 | `listed-parent` lifecycle_split_test:120, names it |
| `used`:183 | `lifecycle_split/used` 202 | `history` lifecycle_split_test:688<br>`mentioned-answers` lifecycle_split_test:707<br>`revision-precedence` lifecycle_split_test:1402, names it |
| `ancestor`:187 | `lifecycle_split/ancestor?` 212 | `history` lifecycle_split_test:688, names it |
| `refusalText`:191 | `lifecycle_split/source-text` 363 | `refusal-sources` lifecycle_split_test:177, names it |
| `sourceText`:203 | `lifecycle_split/source-text` 363 | `refusal-sources` lifecycle_split_test:177<br>`quote-sources` lifecycle_split_test:222<br>`reason-sources` lifecycle_split_test:235, calls it |
| `citedAt`:223 | `lifecycle_split/fitted-failures` 386 | `each-citation` lifecycle_split_test:249, names it |
| `splitFit`:229 | `lifecycle_split/fitted-failures` 386 | `each-citation` lifecycle_split_test:249, checks it without naming it |
| `Fitted`:240 | `lifecycle_split/fitted-failures` 386 | `refused-fits` lifecycle_split_test:357<br>`restated-fit` lifecycle_split_test:377, names it |
| `namesPresent`:246 | `lifecycle_split/names-present?` 269 | `dangling` lifecycle_split_test:1277<br>`stages-with-needs` lifecycle_split_test:1302<br>`nested-inherited-needs` lifecycle_split_test:1363, calls it |
| `fromList`:252 | `lifecycle_split/from-list` 245 | `listed-parent` lifecycle_split_test:120, names it |
| `parentOn`:256 | `lifecycle_split/parent-on?` 260 | `listed-parent` lifecycle_split_test:120, calls it |
| `availableParent`:262 | `lifecycle_split/eligibility` 438 | `install-listed-parent` lifecycle_split_test:142<br>`dangling` lifecycle_split_test:1277, checks it without naming it |
| `canAsk`:268 | `lifecycle_split/can-ask?` 277 | `refusal-on-list` lifecycle_split_test:74, calls it |
| `noEarlyAsk`:278 (theorem) |  | `refusal-on-list` lifecycle_split_test:74, names it |
| `Valid`:314 | `lifecycle_split/part-failures` 285<br>`lifecycle_split/eligibility` 438 | `refused-fits` lifecycle_split_test:357<br>`mixed-and-rise` lifecycle_split_test:528<br>`valid-conditions` lifecycle_split_test:602, names it |
| `Valid.starting`:354 (theorem) |  | `install-listed-parent` lifecycle_split_test:142, names it |
| `dangling`:373 (theorem) |  | `dangling` lifecycle_split_test:1277, names it |
| `observedBy`:380 | `lifecycle_split/observed-by` 299 | `refused-votes` lifecycle_split_test:462<br>`refused-readings` lifecycle_split_test:494, names it |
| `voteOK`:387 | `lifecycle_split/vote-failures` 309 | `refused-votes` lifecycle_split_test:462, names it |
| `approved`:392 | `lifecycle_split/approved?` 352<br>`lifecycle_split/approval-failures` 340<br>`lifecycle_split/feasibility-failures` 321 | `refusals` lifecycle_split_test:438<br>`refused-votes` lifecycle_split_test:462<br>`refused-readings` lifecycle_split_test:494, names it |
| `accepts`:398 | `lifecycle_split/accepts?` 481 | `accepted-plan` lifecycle_split_test:319<br>`refused-votes` lifecycle_split_test:462<br>`mixed-and-rise` lifecycle_split_test:528, calls it |
| `split`:401 | `lifecycle_split/split` 517 | `restated-fit` lifecycle_split_test:377<br>`one-negative-reading` lifecycle_split_test:566<br>`stalled-sibling` lifecycle_split_test:1213, names it |
| `joinedPart`:493 (theorem) | `lifecycle_click/joined` 765 | `rejoin-only-complete-dependencies` lifecycle_split_test:1432, names it |
| `work`:590 | `lifecycle_split/work` 554 | `rows-and-scores` lifecycle_split_test:388<br>`stable-work` lifecycle_split_test:745<br>`report-has-no-revision` lifecycle_split_test:1388, names it |
| `reportHasNoRevision`:595 (theorem) | `lifecycle_click/repeated-revision?` 790 | `report-has-no-revision` lifecycle_split_test:1388, names it |
| `refusedRevision`:600 (theorem) | `lifecycle_click/repeated-revision?` 790 | `revision-precedence` lifecycle_split_test:1402, names it |
| `keepsRecord`:608 (theorem) | `lifecycle_split/work` 554 | `rows-and-scores` lifecycle_split_test:388<br>`malformed` lifecycle_split_test:653<br>`stable-work` lifecycle_split_test:745, calls it |
| `install_unique`:613 (theorem) | `lifecycle_split/install` 506 | `stable-work` lifecycle_split_test:745, names it |
| `claim`:636 |  | `stable-work` lifecycle_split_test:745, names it |
| `Stable`:655 |  | `stable-work` lifecycle_split_test:745, names it |
| `preserves`:706 (theorem) |  | `stable-work` lifecycle_split_test:745, names it |
| `work_step`:823 (theorem) | `lifecycle_split/work` 554 | `stable-work` lifecycle_split_test:745, names it |
| `work_list`:827 (theorem) | `lifecycle_split/work` 554 | `stable-work` lifecycle_split_test:745, names it |
| `part_statements`:837 (theorem) |  | `stable-work` lifecycle_split_test:745, names it |
| `agreesWithSplit`:845 (theorem) |  | `row-order` lifecycle_split_test:730, names it |
| `listed`:869 (theorem) |  | `accepted-plan` lifecycle_split_test:319, names it |
| `unchanged`:880 (theorem) | `lifecycle_split/work` 554 | `accepted-plan` lifecycle_split_test:319<br>`row-order` lifecycle_split_test:730, names it |
| `keepsGoals`:937 (theorem) |  | `accepted-plan` lifecycle_split_test:319<br>`row-order` lifecycle_split_test:730, names it |
| `filled_iff`:961 (theorem) | `lifecycle_click/parent-now` 740 | `rows-and-scores` lifecycle_split_test:388<br>`settled-part` lifecycle_split_test:976, names it |
| `heldFacts`:968 (theorem) |  | `rows-and-scores` lifecycle_split_test:388<br>`settled-part` lifecycle_split_test:976, names it |
| `part_moves`:976 (theorem) | `lifecycle_split/posterior` 115 | `mixed-and-rise` lifecycle_split_test:528, names it |
| `growth`:994 (theorem) | `lifecycle_split/eligibility` 438 | `accepted-plan` lifecycle_split_test:319<br>`cited-split` lifecycle_split_test:342<br>`refused-fits` lifecycle_split_test:357, calls it |
| `readings`:1047 |  | `refused-readings` lifecycle_split_test:494<br>`mixed-and-rise` lifecycle_split_test:528, names it |
| `rise`:1050 (theorem) | `lifecycle_split/accepts?` 481 | `mixed-and-rise` lifecycle_split_test:528, names it |
| `noRise`:1057 (theorem) | `lifecycle_split/accepts?` 481 | `refusals` lifecycle_split_test:438<br>`mixed-and-rise` lifecycle_split_test:528, names it |
| `adequacyOnly`:1062 (theorem) | `lifecycle_split/posterior` 115 | `refusals` lifecycle_split_test:438<br>`feasibility-controls-posterior` lifecycle_split_test:515, names it |
| `mismatch`:1071 (theorem) | `lifecycle_split/accepts?` 481 | `mixed-and-rise` lifecycle_split_test:528<br>`one-negative-reading` lifecycle_split_test:566<br>`stable-work` lifecycle_split_test:745, names it |
| `allMismatch`:1081 (theorem) |  | `mixed-and-rise` lifecycle_split_test:528, names it |
| `unjudged`:1106 (theorem) |  | `refusals` lifecycle_split_test:438, names it |
| `selfJudged`:1110 (theorem) |  | `refused-votes` lifecycle_split_test:462, names it |
| `reserved`:1116 (theorem) |  | `part-conditions` lifecycle_split_test:634, names it |
| `rejected`:1120 (theorem) | `lifecycle_split/split` 517 | `retry` lifecycle_split_test:578<br>`history` lifecycle_split_test:688<br>`mentioned-answers` lifecycle_split_test:707, names it |
| `citedSplit`:1124 (theorem) |  | `cited-split` lifecycle_split_test:342, names it |
| `noFit`:1139 (theorem) |  | `refused-fits` lifecycle_split_test:357, names it |
| `wrongRow`:1146 (theorem) |  | `refused-fits` lifecycle_split_test:357, names it |
| `missingSource`:1156 (theorem) | `lifecycle_split/fitted-failures` 386 | `refusal-sources` lifecycle_split_test:177<br>`each-citation` lifecycle_split_test:249, checks it without naming it |
| `emptySource`:1166 (theorem) | `lifecycle_split/fitted-failures` 386 | `refusal-sources` lifecycle_split_test:177, checks it without naming it |
| `outsideText`:1178 (theorem) |  | `refused-fits` lifecycle_split_test:357, names it |
| `builtFacts`:1192 (theorem) | `lifecycle_split/child` 486 | `partial-delivery` lifecycle_split_test:1012<br>`built-facts-wait-for-credit` lifecycle_split_test:1346, names it |
| `builtIdle`:1206 (theorem) |  | `partial-delivery` lifecycle_split_test:1012<br>`built-facts-wait-for-credit` lifecycle_split_test:1346, names it |
| `openSibling`:1223 (theorem) |  | `partial-delivery` lifecycle_split_test:1012, names it |
| `badBuild`:1229 (theorem) |  | `refused-builds` lifecycle_split_test:1051, names it |
| `sameRevision`:1237 (theorem) |  | `refuses-repeated` lifecycle_split_test:1083, names it |
| `inherited`:1309 (theorem) |  | `nested-inherited-needs` lifecycle_split_test:1363, names it |
| `routed`:1312 (theorem) | `lifecycle_split/route` 496 | `routed-and-restored-needs` lifecycle_split_test:1288, names it |
| `namesAfter`:1322 (theorem) |  | `nested-inherited-needs` lifecycle_split_test:1363, names it |
| `dependent`:1351 (theorem) |  | `built-facts-wait-for-credit` lifecycle_split_test:1346, names it |
| `restoredNeeds`:1356 (theorem) | `lifecycle_click/back` 748 | `routed-and-restored-needs` lifecycle_split_test:1288, names it |
| `restoredDistinct`:1397 (theorem) | `lifecycle_click/restored` 781 | `rejoin-only-complete-dependencies` lifecycle_split_test:1432, names it |
| `noLater`:1530 (theorem) |  | `no-later` lifecycle_split_test:1252, names it |

- Example declarations cited by a test: 47 of 96.
- Example declarations are checked by value in the tests named above (`acceptedPlan`, `controls`, `halfShares`, `mixed`, `refusedVotes`, `refusedReadings`, `deliveredBoth`).
- **Limits, also in this Lean:** a build supplied with the split may not reuse the revision of its part's feasibility reading, but a later attempt still can. A very unlikely mission can be split and left with a part no click will try. A part can still be assumed when the click would no longer attempt it.
- **An accepted split brings back completed parents at once** (mathlib4 `fae4c1c33a`, V-LEAN-109; `lifecycle_split/split` 517, test `built-back` lifecycle_split_test:1101). A built part whose own needs are not met still keeps its parent away (test `built-parts-and-outside-needs` lifecycle_split_test:1185). No click makes a split.
- The drafts are built from a later commit: see "Drafts of a split and their review".
- **What a split may cite** (C47): each cited fact names its own source, and a refusal says which fact failed. An ordinary typing still cites the mission text only. On the live field 0 of 220 open missions have another source yet.
- `belief`, `complete`, `parentNow`, `back`, `canRejoin`, `joined`, `absent`, `restored`, `restoreCompleted` moved to `LifecycleClick.lean`; their rows are there.
- No row (49; abbreviations, fixtures, proof steps, and theorems no test cites): `cut_pos`, `ratios_product`, `Ledger`, `Ledger.splits`, `returnMentioned`, `returnParent`, `splitFit.one`, `noList`, `askParent`, `listedKey`, `unlisted`, `typedParent`, `parentFields`, `Valid.located`, `Valid.scope`, `Valid.installed`, `patternName`, `sameDraft`, `pendingOnly`, `pendingAfter`, `noSecondAsk`, `closed`, `restoredFields`, `parentId`, `joinedFields`, `restoredRows`, `restoreOnce`, `restoreMember`, `restoredCredit`, `keptFacts`, `keptSettled`, `UniqueIds`, `restoredUnique`, `Stable.trans`, `restoreStable`, `selected`, `withoutSplits`, `splitKeepsGoal`, `splitDue`, `restoredDue`, `freeStep`, `freshNames`, `restoredNames`, `restoredDelivered`, `restoredParent`, `noExtraCredit`, `restoredFinish`, `restoredAccepted`, `needsParts`.

### `LifecycleNestedSplit.lean` at mathlib4 `1ecc53eb72` (V-LEAN-87, V-LEAN-91, V-LEAN-105)

| Lean | Clojure | Checked by |
|---|---|---|
| `roll`:22 | `lifecycle_split/roll` 529 | `nested-readings` lifecycle_split_test:815<br>`rejected-between-splits` lifecycle_split_test:899, names it |
| `readAll`:29 | `lifecycle_split/read-all` 541 | `nested-readings` lifecycle_split_test:815, names it |
| `atEntry`:101 | `lifecycle_split/at-entry` 548 | `nested-readings` lifecycle_split_test:815, names it |
| `read_filled_iff`:104 (theorem) | `lifecycle_split/roll` 529 | `nested-readings` lifecycle_split_test:815, names it |
| `product`:132 (theorem) | `lifecycle_split/roll` 529 | `nested-readings` lifecycle_split_test:815, names it |
| `nestedProduct`:141 (theorem) | `lifecycle_split/read-all` 541 | `nested-readings` lifecycle_split_test:815, names it |
| `Nested.dependentOK`:624 (theorem) | `lifecycle_split/accepts?` 481 | `stages-with-needs` lifecycle_split_test:1302, names it |
| `Nested.installedRows`:667 (theorem) | `lifecycle_split/route` 496 | `stages-with-needs` lifecycle_split_test:1302, names it |
| `Nested.reverseNames`:673 (theorem) | `lifecycle_click/back` 748 | `stages-with-needs` lifecycle_split_test:1302, names it |
| `Nested.stagesWithNeeds`:725 (theorem) | `lifecycle_split/split` 517<br>`lifecycle_click/actions` 396<br>`lifecycle_click/assumed` 172 | `stages-with-needs` lifecycle_split_test:1302, names it |

- Example declarations are checked by value in `nested-readings` (`first`, `oneRows`, `second`, `rows`, `choices`, `scores`, `order`, `stages`, `parentsFilled`).
- The reading is a view: nothing saves it, and the click never sees it.
- An outer parent can read as filled while an inner part is still open; the mission is then not delivered (test `open-parent-settled-by-coverage`).
- No theorem covers a refused split between two accepted ones as a whole; `rejected-between-splits` checks one.

### `LifecyclePlanBoundary.lean`, the credit rule only, at mathlib4 `1a1bc4ca06` (V-LEAN-91)

| Lean | Clojure | Checked by |
|---|---|---|
| `supports`:23 | `lifecycle_first_fit/credit` 16 | `least-credit` lifecycle_click_test:858, names it |
| `credited`:31 | `lifecycle_first_fit/credit` 16 | `least-credit` lifecycle_click_test:858, calls it |
| `creditRule`:34 (theorem) | `lifecycle_first_fit/credit` 16 | `least-credit` lifecycle_click_test:858, names it |
| `creditedRows`:55 | `lifecycle_first_fit/credit` 16 | `least-credit` lifecycle_click_test:858, names it |

- The Lean takes the least set closed under the rule; the function reaches it by repeated passes. A row filled on an assumption counts only once every need is settled.

### `CascadeBuildPlanPreference.lean` at mathlib4 `f0d8266fe5` (V-LEAN-69)

| Lean | Clojure | Checked by |
|---|---|---|
| `factBase`:16 | `plan_preference/fact-base` 21 | `each-wanted-fact` plan_preference_lean_test:49, calls it |
| `factWeight`:21 | `plan_preference/fact-weight` 30 | `each-wanted-fact` plan_preference_lean_test:49, names it |
| `weight_pos`:24 (theorem) | `plan_preference/fact-base` 21 | `each-wanted-fact` plan_preference_lean_test:49, checks it without naming it |
| `weight_lt`:27 (theorem) | `plan_preference/fact-weight` 30 | `each-wanted-fact` plan_preference_lean_test:49, names it |
| `complete_max`:31 (theorem) | `plan_preference/fact-weight` 30 | `each-wanted-fact` plan_preference_lean_test:49, names it |
| `irrelevant`:37 (theorem) | `plan_preference/fact-weight` 30 | `each-wanted-fact` plan_preference_lean_test:49, names it |
| `further`:41 (theorem) | `plan_preference/fact-weight` 30 | `each-wanted-fact` plan_preference_lean_test:49, names it |
| `PlanPreference`:50 | `plan_preference/plan-preference` 39 | `wanted-fact-values` plan_preference_lean_test:17<br>`each-wanted-fact` plan_preference_lean_test:49, calls it |
| `normalizePlan`:57 | `plan_preference/canonical-plan` 49 | `wanted-fact-values` plan_preference_lean_test:17, checks it without naming it |
| `canonicalPlan`:83 | `plan_preference/canonical-plan` 49 | `wanted-fact-values` plan_preference_lean_test:17<br>`finish-visibility` plan_preference_lean_test:33, calls it |
| `canonicalPlan_sum`:87 (theorem) | `plan_preference/canonical-plan` 49 | `wanted-fact-values` plan_preference_lean_test:17, checks it without naming it |
| `WantedFact.total`:102 (theorem) | `plan_preference/plan-preference` 39 | `wanted-fact-values` plan_preference_lean_test:17, names it |
| `WantedFact.values`:116 (theorem) | `plan_preference/canonical-plan` 49 | `wanted-fact-values` plan_preference_lean_test:17, names it |
| `WantedFact.strictly_preferred`:122 (theorem) | `plan_preference/canonical-plan` 49 | `wanted-fact-values` plan_preference_lean_test:17, names it |
| `WantedFact.final_finish_invisible`:132 (theorem) | `plan_preference/canonical-plan` 49 | `finish-visibility` plan_preference_lean_test:33, names it |
| `WantedFact.distinct_finishes`:140 (theorem) | `plan_preference/canonical-plan` 49 | `finish-visibility` plan_preference_lean_test:33, names it |

- `planPreferenceWith` (the old rule) has no code: the plan reads only `canonicalPlan`.

### `SituatedTypingChoice.lean` at mathlib4 `f0d8266fe5` (V-LEAN-69)

| Lean | Clojure | Checked by |
|---|---|---|
| `channel`:25 | `plan_typing_choice/adequacy` 100 |  |
| `channelValues`:27 (theorem) | `plan_typing_choice/adequacy` 100 | `product-and-restriction` plan_typing_choice_test:74, names it |
| `adequacy`:38 | `plan_typing_choice/adequacy` 100 | `product-and-restriction` plan_typing_choice_test:74, names it |
| `likelihood`:51 | `plan_typing_choice/emissions` 316 | `product-and-restriction` plan_typing_choice_test:74, names it |
| `preference`:58 | `plan_typing_choice/full-price` 373 | `kept-preference` plan_typing_choice_test:66<br>`product-and-restriction` plan_typing_choice_test:74, names it |
| `stay`:69 | `plan_typing_choice/stay` 71 |  |
| `reader`:98 | `plan_typing_choice/reader` 47 | `passing-and-adequate` plan_typing_choice_test:139, calls it |
| `settled`:108 | `plan_typing_choice/settled` 51 | `one-pattern` plan_typing_choice_test:54, calls it |
| `mass`:110 | `plan_typing_choice/initial-mass` 93 |  |
| `model`:117 | `plan_typing_choice/model` 471 | `kept-preference` plan_typing_choice_test:66<br>`product-and-restriction` plan_typing_choice_test:74<br>`good-and-masked` plan_typing_choice_test:101, calls it |
| `trial`:120 | `plan_typing_choice/choose-two` 631 | `scores` plan_typing_choice_test:29<br>`one-pattern` plan_typing_choice_test:54<br>`good-and-masked` plan_typing_choice_test:101, calls it |
| `price`:227 (theorem) | `plan_typing_choice/full-price` 373 | `scores` plan_typing_choice_test:29, names it |
| `scores`:289 (theorem) |  | `scores` plan_typing_choice_test:29<br>`forecast-scores` plan_typing_choice_test:181, names it |
| `strict`:297 (theorem) |  | `scores` plan_typing_choice_test:29<br>`one-pattern` plan_typing_choice_test:54<br>`forecast-scores` plan_typing_choice_test:181, names it |
| `handAllowed`:312 (theorem) |  | `scores` plan_typing_choice_test:29<br>`good-and-masked` plan_typing_choice_test:101, names it |
| `exampleWins`:315 (theorem) |  | `scores` plan_typing_choice_test:29, names it |
| `Forecast.pass`:335 | `plan_typing_choice/pass` 111 | `passing-and-adequate` plan_typing_choice_test:139, calls it |
| `Forecast.passing`:339 (theorem) | `plan_typing_choice/pass` 111 | `passing-and-adequate` plan_typing_choice_test:139, names it |
| `Forecast.adequate`:346 | `plan_typing_choice/adequate` 117 | `passing-and-adequate` plan_typing_choice_test:139, calls it |
| `Forecast.adequateValue`:347 (theorem) | `plan_typing_choice/adequate` 117 | `passing-and-adequate` plan_typing_choice_test:139, names it |
| `Forecast.chance`:350 | `plan_typing_choice/chance` 123 | `passing-and-adequate` plan_typing_choice_test:139, names it |
| `Forecast.fresh`:351 (theorem) | `plan_typing_choice/chance` 123 | `passing-and-adequate` plan_typing_choice_test:139, names it |
| `Forecast.mix`:355 | `plan_typing_choice/mix` 139 | `slot-and-timing` plan_typing_choice_test:153, names it |
| `Forecast.forecast`:358 | `plan_typing_choice/example-forecast` 144 | `slot-and-timing` plan_typing_choice_test:153, calls it |
| `Forecast.noSlot`:373 (theorem) | `plan_typing_choice/example-forecast` 144 | `slot-and-timing` plan_typing_choice_test:153, names it |
| `Forecast.slot`:376 (theorem) | `plan_typing_choice/example-forecast` 144 | `slot-and-timing` plan_typing_choice_test:153, names it |
| `Forecast.grade`:381 | `plan_preference/fact-weight` 30 | `forecast-ties` plan_typing_choice_test:248, names it |
| `Forecast.zeroFinish`:399 (theorem) |  | `certain-failure` plan_typing_choice_test:219, names it |
| `Forecast.tie`:415 (theorem) |  | `forecast-ties` plan_typing_choice_test:248<br>`one-row-foreign-goals` plan_typing_choice_test:265, names it |
| `Forecast.timing`:473 (theorem) | `plan_typing_choice/example-forecast` 144 | `slot-and-timing` plan_typing_choice_test:153, names it |
| `Forecast.model3`:490 | `plan_typing_choice/model` 471 | `kept-preference` plan_typing_choice_test:66<br>`product-and-restriction` plan_typing_choice_test:74<br>`good-and-masked` plan_typing_choice_test:101, calls it |
| `Forecast.trial3`:498 | `plan_typing_choice/choose` 626 | `certificate` plan_typing_choice_test:118<br>`forecast-scores` plan_typing_choice_test:181<br>`certain-failure` plan_typing_choice_test:219, calls it |
| `Forecast.price3`:503 (theorem) | `plan_typing_choice/full-price` 373 | `forecast-scores` plan_typing_choice_test:181, names it |
| `Forecast.atThree`:555 (theorem) |  | `slot-and-timing` plan_typing_choice_test:153, names it |
| `Forecast.outcomeThree`:575 (theorem) |  | `slot-and-timing` plan_typing_choice_test:153, names it |
| `Forecast.riskThree`:590 (theorem) |  | `forecast-scores` plan_typing_choice_test:181, names it |
| `Forecast.ambiguityThree`:615 (theorem) |  | `slot-and-timing` plan_typing_choice_test:153, names it |
| `Forecast.scores`:637 (theorem) |  | `scores` plan_typing_choice_test:29<br>`forecast-scores` plan_typing_choice_test:181, names it |
| `Forecast.strict`:647 (theorem) |  | `scores` plan_typing_choice_test:29<br>`one-pattern` plan_typing_choice_test:54<br>`forecast-scores` plan_typing_choice_test:181, names it |
| `Forecast.failComparison`:650 (theorem) | `plan_typing_choice/choose-two` 631 | `certain-failure` plan_typing_choice_test:219, names it |
| `Forecast.better`:424 (theorem) |  | `part-better` plan_typing_choice_test:237, checks it without naming it |
| `Forecast.partBetter`:659 (theorem) |  | `part-better` plan_typing_choice_test:237, names it |
| `Forecast.uncertain`:666 (theorem) |  | `uncertain` plan_typing_choice_test:291, names it |

- No separate example section.
- No row (86; abbreviations, fixtures, proof steps, and theorems no test cites): `D`, `Bits`, `S`, `O`, `sumVerdicts`, `adequacySum`, `normalized`, `preferenceSum`, `extend`, `A`, `P`, `H`, `State`, `Out`, `M`, `Plan`, `prior`, `massSum`, `wanted`, `point`, `path`, `rollout`, `visible`, `emit`, `average`, `pred`, `predict`, `entropy`, `row`, `ambiguity`, `risk`, `flatStep`, `flatComparison`, `G`, `hand`, `add`, `Forecast.riskAt`, `Forecast.riskPair`, `Forecast.riskPoint`, `Forecast.score`, `Forecast.whole`, `Forecast.cat`, `Forecast.Id`, `Forecast.a`, `Forecast.b`, `Forecast.yieldOf`, `Forecast.eligible`, `Forecast.P`, `Forecast.M`, `Forecast.Plan`, `Forecast.hand`, `Forecast.add`, `Forecast.Q`, `Forecast.first`, `Forecast.handed`, `Forecast.S3`, `Forecast.O3`, `Forecast.rd`, `Forecast.scale`, `Forecast.finishRisk`, `Forecast.F`, `Forecast.seq3`, `Forecast.visible3`, `Forecast.atOne`, `Forecast.atTwo`, `Forecast.readThree`, `Forecast.offset`, `Forecast.G`, `Forecast.handG`, `Forecast.scored`, `Forecast.handPath`, `Forecast.atHand`, `Forecast.seen`, `Forecast.readEarly`, `Forecast.rowEarly`, `Forecast.predicted`, `Forecast.averageEarly`, `Forecast.earlyTerm`, `Forecast.firstTwo`, `Forecast.handTerm`, `Forecast.initial`, `Forecast.initialBelief`, `Forecast.trialSum`, `Forecast.typingG`, `Forecast.handScore`, `Forecast.trialStrict`. `scores` tests check the same numbers, but none cites the last three as theorems about the trial.

### `SituatedMissionTrial.lean` at mathlib4 `91cb4798a0` (V-LEAN-68)

| Lean | Clojure | Checked by |
|---|---|---|
| `wanted`:38 | `plan_typing_choice/wanted` 391 | `wants-and-held-facts` plan_typing_choice_test:412, names it |
| `wants`:41 (theorem) | `plan_typing_choice/wanted` 391 | `wants-and-held-facts` plan_typing_choice_test:412, names it |
| `eligible`:45 | `plan_typing_choice/build-model` 411 |  |
| `allowed`:46 | `plan_typing_choice/good?` 61<br>`plan_typing_choice/build-model` 411 |  |
| `initial`:48 | `plan_typing_choice/initial` 400 | `partial-start` plan_typing_choice_test:391, calls it |
| `reader`:53 | `plan_typing_choice/reader` 47 |  |
| `hidden`:64 | `plan_typing_choice/uniform` 56 | `saved-trial-agrees` plan_typing_choice_test:375, calls it |
| `independent`:67 (theorem) | `plan_typing_choice/uniform` 56<br>`plan_typing_choice/initial-mass` 93 | `saved-trial-agrees` plan_typing_choice_test:375, names it |
| `habit`:81 | `plan_typing_choice/build-model` 411 | `saved-trial-agrees` plan_typing_choice_test:375, calls it |
| `pref`:82 | `plan_typing_choice/full-price` 373 | `saved-trial-agrees` plan_typing_choice_test:375, calls it |
| `temperature`:83 | `plan_typing_choice/build-model` 411 | `saved-trial-agrees` plan_typing_choice_test:375, calls it |
| `model`:90 | `plan_typing_choice/mission-model` 521<br>`plan_typing_choice/build-model` 411 | `saved-trial-agrees` plan_typing_choice_test:375, calls it |
| `trial`:97 | `plan_typing_choice/choose-mission` 658 | `partial-start` plan_typing_choice_test:391<br>`only-hand-over` plan_typing_choice_test:451, calls it |
| `lawful`:102 (theorem) |  | `saved-trial-agrees` plan_typing_choice_test:375, checks it without naming it |
| `startsAt`:109 (theorem) | `plan_typing_choice/build-model` 411 | `partial-start` plan_typing_choice_test:391<br>`wants-and-held-facts` plan_typing_choice_test:412, names it |
| `firstReading`:120 (theorem) | `plan_typing_choice/initial` 400 | `partial-start` plan_typing_choice_test:391<br>`only-hand-over` plan_typing_choice_test:451, names it |
| `turnZero`:137 (theorem) |  | `partial-start` plan_typing_choice_test:391, names it |
| `supported`:149 (theorem) | `plan_typing_choice/build-model` 411 | `supported-squares` plan_typing_choice_test:434, names it |
| `square`:173 (theorem) |  | `supported-squares` plan_typing_choice_test:434, names it |
| `handAllowed`:183 (theorem) |  | `supported-squares` plan_typing_choice_test:434, names it |
| `handOnly`:195 (theorem) | `plan_typing_choice/choose-mission` 658 | `only-hand-over` plan_typing_choice_test:451, names it |
| `emptyCatalogue`:209 (theorem) |  | `only-hand-over` plan_typing_choice_test:451, names it |
| `noOpenRow`:215 (theorem) |  | `only-hand-over` plan_typing_choice_test:451, names it |

- `Example.agrees` is checked in `saved-trial-agrees` (every state, A, B, C, D and E) and `Example.partialStart` in `partial-start`.
- The end prediction `Q` is a parameter in this Lean. `choose-mission` computes it (`SituatedHandOver`, below); only the trial controls pass one. A missing one, one that is not a law on the mission's facts, and a horizon below 2 are refused (`mission-refusals`).
- **Joined to the click on 2026-12-31** (`WholeClick.lean` at `70c5987089`, V-LEAN-100): every move of a click is decided by `plan_move/decide-move`, called from `whole_click/plan`. No live entry is wired.
- No row (7; abbreviations and proof steps): `I`, `Plan`, `State`, `Outcome`, and the lemmas `total`, `retained`, `hand`.

### `SituatedHandOver.lean` at mathlib4 `dd80d94311` (V-LEAN-95, V-LEAN-108)

| Lean | Clojure | Checked by |
|---|---|---|
| `weight`:32 | `plan_typing_choice/weight` 269 | `products` plan_typing_choice_test:578, names it |
| `mass`:33 | `plan_typing_choice/mass` 276 | `products` plan_typing_choice_test:578, names it |
| `total`:34 (theorem) | `plan_typing_choice/mass` 276 | `products` plan_typing_choice_test:578, names it |
| `nonnegative`:36 (theorem) | `plan_typing_choice/mass` 276 | `products` plan_typing_choice_test:578, names it |
| `pairMass`:42 (theorem) | `plan_typing_choice/mass` 276 | `products` plan_typing_choice_test:578, names it |
| `units`:97 | `plan_typing_choice/units` 251 | `products` plan_typing_choice_test:578, names it |
| `predict`:99 | `plan_typing_choice/predict` 310 | `products` plan_typing_choice_test:578, names it |
| `pair`:123 (theorem) | `plan_typing_choice/predict` 310 | `products` plan_typing_choice_test:578, names it |
| `beats`:135 | `lifecycle_click/beats` 467 | `comparison` lifecycle_click_test:1196<br>`belief-matters` plan_typing_choice_test:508, names it |
| `attempts`:137 | `plan_typing_choice/attempts` 166 | `offered-and-excluded` plan_typing_choice_test:493, names it |
| `offered`:141 (theorem) | `plan_typing_choice/attempts` 166 | `offered-and-excluded` plan_typing_choice_test:493, names it |
| `comparison`:151 (theorem) | `lifecycle_click/beats` 467 | `comparison` lifecycle_click_test:1196, names it |
| `retryOut`:171 (theorem) | `plan_typing_choice/attempts` 166 | `belief-matters` plan_typing_choice_test:508, names it |
| `halfIn`:175 (theorem) | `plan_typing_choice/attempts` 166 | `belief-matters` plan_typing_choice_test:508, names it |
| `excluded`:180 (theorem) | `plan_typing_choice/attempts` 166 | `offered-and-excluded` plan_typing_choice_test:493, names it |
| `bound`:193 | `plan_typing_choice/rate` 177 | `belief-matters` plan_typing_choice_test:508, names it |
| `rate`:196 | `plan_typing_choice/rate` 177 | `belief-matters` plan_typing_choice_test:508, names it |
| `rateBounds`:197 (theorem) | `plan_typing_choice/rate` 177 | `belief-matters` plan_typing_choice_test:508, names it |
| `added`:219 | `plan_typing_choice/added` 183 | `products` plan_typing_choice_test:578, names it |
| `yields`:220 | `plan_typing_choice/yields` 227 | `products` plan_typing_choice_test:578, names it |
| `requestChance`:207 | `plan_typing_choice/request-chance` 232<br>`plan_typing_choice/chance-of` 238 | `indexed-chances` plan_typing_choice_test:884<br>`fit-after-refusal` plan_typing_choice_test:872, calls it |
| `requestBounds`:209 (theorem) | `plan_typing_choice/request-chance` 232 | `request-chances` plan_typing_choice_test:845, names it |
| `forecast`:221 | `plan_typing_choice/forecast` 301<br>`plan_typing_choice/choose-mission` 658 | `products` plan_typing_choice_test:578, names it<br>`mixed-scores` plan_typing_choice_test:650, names it |
| `unchanged`:225 (theorem) | `plan_typing_choice/predict` 310 | `products` plan_typing_choice_test:578, names it |
| `failed`:230 (theorem) | `plan_typing_choice/forecast` 301 | `belief-matters` plan_typing_choice_test:508, names it |
| `single`:237 (theorem) | `plan_typing_choice/predict` 310 | `fit-after-refusal` plan_typing_choice_test:872, names it |
| `typed`:242 (theorem) | `plan_typing_choice/predict` 310 | `belief-matters` plan_typing_choice_test:508, names it |
| `rowCover`:247 (theorem) | `plan_typing_choice/mass` 276 | `hand-and-joint` plan_typing_choice_test:605, names it |
| `different`:260 (theorem) | `plan_typing_choice/rate` 177 | `belief-matters` plan_typing_choice_test:508, names it |
| `order`:290 (theorem) | `plan_typing_choice/mass` 276 | `order` plan_typing_choice_test:621<br>`indexed-chances` plan_typing_choice_test:884, names it |
| `Example.agrees`:322 (theorem) | `plan_typing_choice/forecast` 301 | `supported-forecast-agrees` plan_typing_choice_test:634, names it |
| `Example.offeredRow`:363 (theorem) | `plan_typing_choice/attempts` 166 | `offered-and-excluded` plan_typing_choice_test:493, names it |
| `Example.failedHand`:368 (theorem) | `plan_typing_choice/forecast` 301 | `belief-matters` plan_typing_choice_test:508, names it |
| `Example.twoRetries`:385 (theorem) | `plan_typing_choice/attempts` 166 | `two-retries` plan_typing_choice_test:555, names it |
| `Example.highIn`:424 (theorem) | `plan_typing_choice/attempts` 166 | `belief-matters` plan_typing_choice_test:508, names it |
| `Example.beliefMatters`:438 (theorem) | `plan_typing_choice/rate` 177 | `belief-matters` plan_typing_choice_test:508, names it |
| `Example.handMass`:432 (theorem) | `plan_typing_choice/forecast` 301 | `hand-and-joint` plan_typing_choice_test:605, names it |
| `Example.jointMass`:444 (theorem) | `plan_typing_choice/forecast` 301 | `hand-and-joint` plan_typing_choice_test:605, names it |

- **The comparison is the click's own trial.** There is no cut-off number. If the bounds of an attempt and of stopping overlap without a certified tie, the model is refused by name (`:unseparated-attempt`); no live mission does this today.
- `Example.twoRetries` is checked at lengths 3 and 4 with the masses calculated in V-LEAN-80, which the Lean does not prove.
- No row (19; fixtures, proof steps, and theorems no test cites): `one`, `marginal`, `cover`, `best_not_stop`, `stopScore`, `directBelief`, `permPrior`, `Example.noTyped`, `Example.typedRow`, `Example.mixed`, `Example.oneFit`, `Example.k`, `Example.openRow`, `Example.scalar`, `Example.menuRow`, `Example.another`, `Example.twoFailed`, `Example.twoView`, `Example.high`.

### `SituatedFitRow.lean` at mathlib4 `dd80d94311` (V-LEAN-95, V-LEAN-106, V-LEAN-108)

| Lean | Clojure | Checked by |
|---|---|---|
| `requests`:29 | `plan_typing_choice/requests` 196 | `fresh-plans` plan_typing_choice_test:686<br>`mixed-plans` plan_typing_choice_test:706, checks it without naming it |
| `offered`:33 (theorem) | `plan_typing_choice/requests` 196 | `fresh-plans` plan_typing_choice_test:686, checks it without naming it |
| `InHand`:44 | `plan_typing_choice/in-hand` 201<br>`lifecycle_click/fit-notes` 343 | `saved-hand-only` plan_typing_choice_test:749, checks it without naming it |
| `separate`:52 (theorem) | `plan_typing_choice/requests` 196 | `saved-hand-only` plan_typing_choice_test:749, names it |
| `Entry`:65 | `plan_typing_choice/mission-entries` 215 | `mixed-plans` plan_typing_choice_test:706, checks it without naming it |
| `owner`:68 | `plan_typing_choice/owner` 225<br>`plan_typing_choice/good?` 61 | `request-constraints` plan_typing_choice_test:737, names it |
| `yields`:70 | `plan_typing_choice/yields` 227 | `fresh-plans` plan_typing_choice_test:686<br>`mixed-plans` plan_typing_choice_test:706, checks it without naming it |
| `allowed`:72 | `plan_typing_choice/good?` 61 | `request-constraints` plan_typing_choice_test:737, names it |
| `freshPrediction`:110 (theorem) | `plan_typing_choice/chance-of` 238 | `indexed-chances` plan_typing_choice_test:884, names it |
| `prediction`:107 | `plan_typing_choice/forecast` 301 | `fresh-plans` plan_typing_choice_test:686, checks it without naming it |
| `requestChance`:80 | `plan_typing_choice/request-chance` 232 | `request-chances` plan_typing_choice_test:845, names it |
| `requestBounds`:81 (theorem) | `plan_typing_choice/request-chance` 232 | `request-chances` plan_typing_choice_test:845, names it |
| `freshRequestChance`:83 (theorem) | `plan_typing_choice/request-chance` 232 | `request-chances` plan_typing_choice_test:845, names it |
| `restartedRequest`:94 (theorem) | `plan_typing_choice/chance-of` 238 | `restarted-request` plan_typing_choice_test:1054, names it |
| `chanceOf`:99 | `plan_typing_choice/chance-of` 238 | `indexed-chances` plan_typing_choice_test:884<br>`fit-after-refusal` plan_typing_choice_test:872, names it |
| `buildTrial`:133 | `plan_typing_choice/build-model` 411 | `no-requests` plan_typing_choice_test:789, checks it without naming it |
| `supported`:150 (theorem) | `plan_typing_choice/build-model` 411 | `mixed-plans` plan_typing_choice_test:706, names it |
| `trialFor`:157 | `plan_typing_choice/mission-trial` 513 | `no-requests` plan_typing_choice_test:789, checks it without naming it |
| `trial`:161 | `plan_typing_choice/mission-model` 521<br>`plan_typing_choice/choose-mission` 658 | `no-requests` plan_typing_choice_test:789<br>`fresh-plans` plan_typing_choice_test:686, names it |
| `noRequests`:163 (theorem) | `plan_typing_choice/mission-trial` 513 | `no-requests` plan_typing_choice_test:789, checks it without naming it |
| `order`:225 (theorem) | `plan_typing_choice/in-hand` 201<br>`plan_typing_choice/mission-entries` 215 | `mixed-plans` plan_typing_choice_test:706, names it |
| `Example.freshRequest`:269 (theorem) | `plan_typing_choice/requests` 196 | `fresh-plans` plan_typing_choice_test:686, names it |
| `Example.freshPlans`:292 (theorem) | `plan_typing_choice/choose-mission` 658 | `fresh-plans` plan_typing_choice_test:686, names it |
| `Example.mixedMenu`:377 (theorem) | `lifecycle_click/actions` 396 | `mixed-plans` plan_typing_choice_test:706, names it |
| `Example.twoEntries`:397 (theorem) | `plan_typing_choice/mission-entries` 215 | `mixed-plans` plan_typing_choice_test:706, names it |
| `Example.noFills`:451 (theorem) | `plan_typing_choice/attempts` 166 | `fresh-plans` plan_typing_choice_test:686<br>`mixed-plans` plan_typing_choice_test:706, names it |

- `InHand` at this commit asks what the code does: a saved, judged fit with the same facts, each row and pattern once. The code also refuses a supplied catalogue.
- **A fit already in hand** is forecast with its hole's own typing chance, as a request is: 1/4 on a fresh hole, 9/100 after a refusal (C44). No open mission has a typing yet, so nothing changes on the live field.
- **Used by the click:** the whole click takes its next move from this plan (C37). The click itself is not wired to a live entry.
- **Time** (C27, choosing and replaying at length 4): two entries 8 to 9 s, three 18 to 25 s, four 70 to 115 s.
- No row (17; abbreviations, fixtures and proof steps): `ModelTrial`, `expanded`, `weights`, `withRequests`, `eligibility`, `sameMenu`, `Example.view`, `Example.noneYet`, `Example.fresh`, `Example.freshFits`, `Example.R`, `Example.only`, `Example.onlyEntry`, `Example.catalogue`, `Example.mixed`, `Example.mixedEligible`, `Example.mixedFits`.

### `SituatedSplitRow.lean` at mathlib4 `6eb3288f90` (V-LEAN-84, V-LEAN-95, V-LEAN-108, V-LEAN-111)

| Lean | Clojure | Checked by |
|---|---|---|
| `prob`:30 | `plan_split_row/prob` 14 | `example-masses` plan_split_row_test:37, calls it through the masses |
| `post`:38 | `plan_split_row/part-posterior` | `example-masses` plan_split_row_test:37, calls it |
| `fillChance`:39 | `plan_split_row/fill-chance` 20 | `example-masses` plan_split_row_test:37<br>`comparison-refusal` plan_split_row_test:88, calls it |
| `approval`:40 | `plan_split_row/approval` 31 | `example-masses` plan_split_row_test:37<br>`proposal-adequacy` plan_split_row_test:115, names it |
| `parent`:48 | `plan_split_row/parent` 37 | `replaces-and-below` plan_split_row_test:60, checks it without naming it |
| `refused`:50 | `plan_split_row/refused` 56 | `replaces-and-below` plan_split_row_test:60, checks it without naming it |
| `accepted`:51 | `plan_split_row/accepted` 45 | `example-masses` plan_split_row_test:37, checks it without naming it |
| `forecast`:52 | `plan_split_row/forecast` 71 | `example-masses` plan_split_row_test:37<br>`replaces-and-below` plan_split_row_test:60, calls it |
| `total`:71 (theorem) | `plan_split_row/forecast` 71 | `example-masses` plan_split_row_test:37, checks it without naming it |
| `sharesMatch`:94 | `plan_split_row/shares-match?` 40 | `replaces-and-below` plan_split_row_test:60<br>`proposal-order` plan_split_row_test:204, names it |
| `below`:96 (theorem) | `plan_split_row/forecast` 71 | `replaces-and-below` plan_split_row_test:60, names it |
| `rowId`:148 | `plan_split_row/row-id` 77 | `split-choices` plan_next_move_test:188, checks it without naming it |
| `chanceFor`:149 | `plan_split_row/prediction-data` (one law per question or flat draft) | `split-choices` plan_next_move_test:188, checks it without naming it |
| `chanceTotal`:160 (theorem) | `plan_split_row/prediction-data` | `split-choices` plan_next_move_test:188, checks it without naming it |
| `readyEntry`:166 | `plan_split_row/ready-entry?` 80 | `replaces-only-its-own-row` plan_split_row_test:246, calls it |
| `typingChance`:174 | `plan_typing_choice/chance-of` 238 | `example-masses` plan_split_row_test:37, calls it |
| `q`:179 | `plan_typing_choice/chance-of` 238 | `example-masses` plan_split_row_test:37<br>`no-proposals` plan_split_row_test:95, calls it |
| `remaining`:193 | `plan_split_row/predict` 104 | `replaces-only-its-own-row` plan_split_row_test:246, names it |
| `replaces`:196 (theorem) | `plan_split_row/predict` 104 | `replaces-and-below` plan_split_row_test:60<br>`replaces-only-its-own-row` plan_split_row_test:246, names it |
| `prediction`:202 | `plan_split_row/prediction` 132<br>`plan_split_row/predict` 104 | `replaces-and-below` plan_split_row_test:60<br>`overlapping-gains` plan_split_row_test:126, calls it |
| `noProposals`:225 (theorem) | `plan_split_row/prediction` 132 | `no-proposals` plan_split_row_test:95, names it |
| `unchanged`:231 (theorem) | `plan_split_row/prediction` 132 | `no-proposals` plan_split_row_test:95, names it |
| `allowed`:249 | `plan_split_row/allowed` 140 | `replaces-and-below` plan_split_row_test:60<br>`scores-and-options` plan_split_row_test:156, checks it without naming it |
| `trial`:267 | `plan_split_row/trial` 160 | `replaces-and-below` plan_split_row_test:60<br>`full-and-small` plan_split_row_test:220, calls it |
| `proposalOrder`:271 (theorem) | `plan_split_row/catalogue` 129 | `proposal-order` plan_split_row_test:204<br>`draft-order` plan_next_move_test:252, names it |
| `Example.typing`:333 (theorem) | `plan_typing_choice/chance-of` 238 | `example-masses` plan_split_row_test:37, names it |
| `Example.shares`:343 (theorem) | `plan_split_row/shares-match?` 40 | `example-masses` plan_split_row_test:37, names it |
| `Example.noParent`:347 (theorem) | `plan_typing_choice/attempts` 166 | `example-masses` plan_split_row_test:37, names it |
| `Example.twoPasses`:355 (theorem) | `plan_split_row/fill-chance` 20 | `example-masses` plan_split_row_test:37, names it |
| `Example.masses`:359 (theorem) | `plan_split_row/forecast` 71 | `example-masses` plan_split_row_test:37, names it |
| `Example.options`:429 (theorem) | `plan_split_row/allowed` 140 | `scores-and-options` plan_split_row_test:156, names it |
| `Example.nextRequest`:460 (theorem) | `plan_typing_choice/chance-of` 238 | `request-chances` plan_typing_choice_test:845, names it |
| `Example.finishOrder`:479 (theorem) | `plan_split_row/choose` 170 | `request-after-refusal` plan_split_row_test:182, names it |

- **Called by the plan of one move** (`plan_next_move/choose`) when a split question or a waiting draft can be offered, and only then. None of the 220 open missions has one.
- **Parts that need something** are forecast by the section below. Each pass chance is conditional on the part's needs being done; a cause shared by two passes is counted twice (item 78 (a)).
- **Two provisional numbers decide whether a split wins:** a question is priced as an ordinary addition at 1/4, whatever the row's own chance; a draft by `:proposal-adequacy` 1/2 (LifecycleFirstStep.Defaults.proposalAdequacy), to be learned from reviewed splits. The decision names the second when there is a split move.
- The scores and masses in the tests are calculated in V-LEAN-84 and V-LEAN-109, not proved.
- No row (abbreviations, fixtures and proof steps): `wins`, `sameTest`, `bounds`, `approvalBounds`, `fallback`, `nonneg`, `score`, `monotoneWin`, `Candidate`, `chancePositive`, `Base`, `Entry`, `fresh`, `qBounds`, `ordinary`, `project`, `active`, `owner`, `yields`, `supported`, `onePerRow`, `order`, `Example.r`, `Example.named`, `Example.other`, `Example.narrow`, `Example.view`, `Example.cat`, `Example.startSave`, `Example.afterRefusal`, `Example.hand`.

### After a fault: which typings have a name: `SituatedRetyping.lean` at mathlib4 `761fc87acf` (V-LEAN-136, V-LEAN-160, V-LEAN-161, V-LEAN-171; C89B, C89C, C89D, C89E). No caller yet

| Lean | Clojure | Checked by |
|---|---|---|
| `ordinaryName`; `barredName`, `newBytes` (theorems) | `plan_retype/ordinary-name?` | `barred-statements-are-independent-of-the-key` plan_retype_test |
| `alternatives` | `plan_retype/alternatives` | `only-the-alternative-needs-a-pattern`, `coverage-on-the-withdrawn-table` plan_retype_test |
| `names`; `WholeClick.Retype.singleName` | `plan_retype/names` | `only-the-alternative-needs-a-pattern`, `ordinary-names-precede-alternatives` plan_retype_test |
| `qualifies` | `plan_retype/qualifies?` | `only-the-alternative-needs-a-pattern`, `coverage-on-the-withdrawn-table` plan_retype_test |
| `catalogue`; `missingName`, `newCatalogue` (theorems) | `plan_retype/catalogue` | `only-the-alternative-needs-a-pattern`, `no-fault-agrees-with-the-ordinary-reader` plan_retype_test |
| `special` (C89C adds the third clause) | `plan_retype/special?` | `the-second-special-clause-applies-without-an-open-fault`, `an-ordinary-stamped-question-needs-the-finite-menu` plan_retype_test |
| `canRequest` (C89C) | `plan_retype/can-request?` | `a-fault-can-ask-for-a-new-fit`, `fault-menu-and-admissible-replacement` plan_retype_test |
| `requests`; `exhaustedOnly`, `freshRequest` (theorems; C89C) | `plan_retype/requests` | `a-stamp-closes-the-faults-question`, `exhausted-ordinary-questions` plan_retype_test |
| `order`, `menu`; `WholeClickRetype.menuOrder` (C89C) | `plan_retype/order` | `fault-menu-and-admissible-replacement`, `order-keeps-the-other-row-between-the-fault-rows-actions`, `a-replacement-can-outlive-its-rows-ordinary-actions` plan_retype_test |
| `entries`, `admissible`; `WholeClickRetype.twoEntries` (C89C) | `plan_retype/context` (`:base`, `:candidates`, `:admissible`) | `fault-menu-and-admissible-replacement`, `ordinary-context-agrees-on-menu-and-entries` plan_retype_test |
| `entries`, `action`, `allowed`, `trial` (C89D) | `plan_split_row/prepared-context` | `supplied-order-and-distinct-owners`, `handed-ordinary-contexts-agree` plan_fuel_test |
| `displaced`, `prediction` over a handed menu (C89D) | `plan_split_row/prepared-context` | `search-uses-saved-attempts-and-displacement` plan_fuel_test |
| `scan`, `count`; `WholeClickRetype.three`, `shortOnFault` (C89D) | `plan_fuel/search`, `check-search` | `search-after-statement-fault` plan_fuel_test |
| `pick`, `decide`, `resolve`; `heldOnly`, `offered`, `short` (C89E) | `plan_replan/decide` | `missing-patterns-and-delivery-precede-search`, `hand-over-uses-the-saved-hole-trial`, `hand-over-in-a-plan-tie-does-not-run-the-hole` plan_replan_test |
| `SituatedReplan.decideMove`; `sufficient`, `noScan`, `namedReturn`, `offered`; `WholeClickRetype.finalChoice`, `firstPlan`, `triedAgain` (C89E) | `plan_replan/decide`, `check` | `actions-are-offered-and-returns-name-the-rows`, `enough-fuel-agrees-with-the-ordinary-choice`, `certificates-are-checked-against-the-saved-model` plan_replan_test |
| `WholeClick.ClickInputOn.fuel`, `plan`, `compared`, `performed`, `resultOf`, `drive` with fuel, `clickWithFuel` (C90) | `whole_click/choose`, `performed`, `drive`, `click`; the caller gives `:fuel`, absent is the Lean's none, no number in src | `whole-and-counted`, `fuel-is-given-afresh`, `no-fuel-returns-with-a-record`, `short-on-fault`, `bounded-with-fuel`, `enough-run` whole_click_fuel_test |
| `WholeClick.TraceStep`, `replay` with reads and changes, `savedLast` (C90) | `whole_click/trace-step`, `replay` | `saved-last-and-replay` whole_click_fuel_test |
| `WholeClick.TraceOn.terminal`, `conventions`, `terminalReturn`, `namedReturn` (C90) | `whole_click/finish-plan`, `convention-count`, `plans-compared` | `held-already-and-drive-at-zero`, `conventions-count-moves-with-a-convention`, `bounded-with-fuel` whole_click_fuel_test |
| `WholeClickRetype.whole`, `counted`, `noFuel`, `shortOnFault`; `Review.kept`, `repeated`, `noSecond` (C90; the three of Review on the fit-question saves, not on the quoted text) | `whole_click/click`, `drive`, `check` | `whole-and-counted`, `kept-repeated-no-second`, `reply-with-another-statement` whole_click_fuel_test |
| Outside the Lean (C90): the click record keeps the caller's `:fuel`, so that a record made with one number is refused under another also when its last decision made no search | `whole_click/with-fuel`, `check` | `check-compares-fuel-and-each-decision` whole_click_fuel_test |

### A split forecast with its needs: `SituatedSplitRow.lean` at mathlib4 `761fc87acf` (V-LEAN-122, V-LEAN-137, V-LEAN-143, V-LEAN-160, V-LEAN-171; C69B)

| Lean | Clojure | Checked by |
|---|---|---|
| `flatPart`, `simple` | `plan_split_row/flat-part?`, `simple?` | `flat-draft-can-release-an-outside-need`, `overlapping-gains` plan_split_row_test |
| `freshParts`, `partRate` | `plan_split_row/part-rates` | `built-parts-are-not-drawn` plan_split_row_test |
| `accepted`, `refused`, `forecast` | `plan_split_row/accepted`, `refused`, `forecast` | `built-parts-are-not-drawn` plan_split_row_test<br>`whole-click-quoted-lemma` whole_click_test |
| `installAll`, `grants` | `plan_split_row/branch-table`; `lifecycle_split/install` is the one installer | `joint-fills-release-other-work` plan_split_row_test |
| `freshWork`, `work` | `plan_split_row/work-draws` | `shared-work-has-one-draw`, `joint-keeps-the-refused-review-attempt` plan_split_row_test |
| `branch`, `joint` | `plan_split_row/joint`; `plan_typing_choice/mass-by` | `credit-requires-each-link`, `parent-and-built-dependencies` plan_split_row_test |
| `prediction` | `plan_split_row/predict` | `certificates-replay-the-dependent-table` plan_split_row_test |
| `retain`; `SituatedRetyping.displaced`, `noDouble` (C89A) | `plan_split_row/retain-attempts` | `replacement-displaces-only-selected-attempts`, `joint-replacement-and-declined-review`, `check-rebuilds-with-the-displacement-setting` plan_split_row_test |
| `partNames`, `namedIds`, `dependsOn`, `related`, `allowed` | `plan_split_row/compatible?`, `depends-on?`, `separate-reviews?`, `allowed` | `shared-review-constraints` plan_split_row_test |

- 9943/13300 and 407663/665000 are Lean theorems (`SituatedNeedsForecast.Example`); the other masses are the verifiers' calculations.
- Outside the Lean: a draft in which one part id occurs twice is refused by name before any forecast. The Lean proves distinct ids only for drafts the click wrote.
- `hide` is an option of `prediction`, `prepared`, `trial`, `choose` and `check`, off unless asked for; no caller asks yet.

### `SituatedNextMove.lean` at mathlib4 `6eb3288f90` (V-LEAN-85, V-LEAN-111)

| Lean | Clojure | Checked by |
|---|---|---|
| `tied`:33 | `plan_next_move/leaders` 40<br>`plan_next_move/ordered` 44 | `greatest-first-mass` plan_next_move_test:64<br>`ordered-requests` plan_next_move_test:51, names it |
| `translate`:53 | `plan_next_move/translate` 30 | `fresh-shape-and-one-fit` plan_next_move_test:39, checks it without naming it |
| `extra`:67 | `plan_next_move/extra` 11 | `extra-conditions` plan_next_move_test:278<br>`draft-order` plan_next_move_test:252, calls it |
| `splitAction`:73 | `plan_next_move/split-action` 25 | `draft-order` plan_next_move_test:252, calls it |
| `planMenu`:77 | `plan_next_move/choose` 70 | `split-choices` plan_next_move_test:188<br>`accepted-choices` plan_next_move_test:235, checks it without naming it |
| `ordinaryMenu`:110 (theorem) | `plan_next_move/choose` 70 | `ordinary-path` plan_next_move_test:306, names it |
| `winners`:120 | `plan_next_move/winners` 49 | `greatest-first-mass` plan_next_move_test:64, names it |
| `ordinaryTrial`:125 (theorem) | `plan_next_move/choose` 70 | `ordinary-path` plan_next_move_test:306, names it |
| `planOffered`:156 (theorem) | `plan_next_move/winners` 49 | `fresh-shape-and-one-fit` plan_next_move_test:39<br>`greatest-first-mass` plan_next_move_test:64, names it, in `decision` |
| `order`:175 (theorem) | `plan_next_move/choose` 70 | `ordered-requests` plan_next_move_test:51, names it |
| `holeMenu`:210 | `plan_next_move/hand-over` 58 | `restricted-trial` plan_next_move_test:103, names it |
| `holeTies`:214 | `plan_next_move/hand-over` 58<br>`lifecycle_click/trial-on` 439 | `hand-and-return` plan_next_move_test:78, checks it without naming it |
| `sameScore`:226 (theorem) | `lifecycle_click/trial-on` 439 | `hand-and-return` plan_next_move_test:78<br>`restricted-trial` plan_next_move_test:103, names it |
| `noAttempt`:266 (theorem) | `plan_next_move/hand-over` 58 | `hand-and-return` plan_next_move_test:78, names it |
| `ordered`:279 | `lifecycle_click/actions` 396<br>`plan_next_move/ordered` 44 | `tie-order` plan_next_move_test:117<br>`extra-tie-order` plan_next_move_test:290, names it |
| `first`:299 | `plan_next_move/ordered` 44 | `ordered-requests` plan_next_move_test:51<br>`tie-order` plan_next_move_test:117, names it |
| `writes`:308 | `plan_next_move/writes` 54 | `writes-wait` plan_next_move_test:90, names it |
| `handOver`:312 | `plan_next_move/hand-over` 58 | `writes-wait` plan_next_move_test:90<br>`extra-tie-order` plan_next_move_test:290, names it |
| `additions`:316 | `plan_next_move/winners` 49 | `tie-order` plan_next_move_test:117, checks it without naming it |
| `choose`:329 | `plan_next_move/choose` 70 | `fresh-shape-and-one-fit` plan_next_move_test:39, calls it |
| `returns`:401 (theorem) | `plan_next_move/choose` 70 | `hand-and-return` plan_next_move_test:78, names it |
| `handOffered`:412 (theorem) | `plan_next_move/hand-over` 58 | `hand-and-return` plan_next_move_test:78, names it, in `decision` |
| `offered`:431 (theorem) | `plan_next_move/choose` 70 | `fresh-shape-and-one-fit` plan_next_move_test:39<br>`greatest-first-mass` plan_next_move_test:64, names it, in `decision` |
| `oneFit`:441 (theorem) | `plan_next_move/choose` 70 | `fresh-shape-and-one-fit` plan_next_move_test:39, names it |
| `Example.freshShape`:474 (theorem) | `plan_next_move/choose` 70 | `fresh-shape-and-one-fit` plan_next_move_test:39, names it |

- **Joined to the click:** `plan_move/decide-move` calls `plan_next_move/choose` for every move. With no split move to offer, the menu, scores and choice are the ordinary ones.
- The record names every tied move and says `:listed-order` (ruling 43). No certified tie between an attempt and stopping was found, so that order is tested on a supplied tie.
- Rows with needs follow the menu as it is today; the needs rule is held until its Lean repair.
- The masses in the tests are calculated in V-LEAN-85 and the four split scores in V-LEAN-109, not proved. The order of the choice is proved (`WholeClickSplitMoves`).
- No row (proof steps and fixtures): `greatest`, `someMove`, `typing`, `winnersFor`, `noExtra`, `noTextList`, `noWorkEntries`, `ordinaryWinners`, `extendedAction`, `named`, `ordinaryOffered`, `idle`, `holeNonempty`, `holeSelected`, `covers`, `covered`, `ordinaryOnly`, `member`, `addition`, `firstMiss`, `planNonempty`, `planKind`, `winnerWorks`, `handChosen`, `handReturns`, `holeOrder`, `Example.oneInHand`.

### `SituatedMove.lean` at mathlib4 `6eb3288f90` (V-LEAN-97, V-LEAN-104, V-LEAN-111)

| Lean | Clojure | Checked by |
|---|---|---|
| `names`:40 | `plan_move/names` 13 | `permuted` plan_move_test:73, calls it |
| `scan`:43 | `plan_move/catalogue` 35 | `permuted` plan_move_test:73, checks it without naming it |
| `needed`:55 (theorem) | `plan_move/names` 13 | `other-work` plan_move_test:48, checks it without naming it |
| `matchesFit`:68 | `plan_move/matches-fit?` 24<br>`lifecycle_click/held-fit?` 956<br>`lifecycle_click/eligible-row` 336 | `judge-alias` plan_move_test:58, names it |
| `catalogue`:74 | `plan_move/catalogue` 35 | `judge-alias` plan_move_test:58<br>`permuted` plan_move_test:73, calls it |
| `scanned`:76 (theorem) | `plan_move/catalogue` 35 | `permuted` plan_move_test:73, names it |
| `missing`:119 (theorem) | `plan_move/catalogue` 35 | `permuted` plan_move_test:73, names it |
| `Cause` (in LifecycleClick.lean, 280) | `plan_move/why` 68 | `chain-return` plan_move_test:110, checks it without naming it |
| `lackingList`:177 | `plan_move/lacking-list?` 48 | `no-judged-list` plan_move_test:206<br>`refusal-on-row-reading` plan_move_test:249, checks it without naming it |
| `why`:180 | `plan_move/why` 68<br>`lifecycle_click/waiting-needs` 181 | `chain-return` plan_move_test:110<br>`no-judged-list` plan_move_test:206, checks it without naming it |
| `reasons`:188 | `plan_move/reasons` 92 | `chain-return` plan_move_test:110, calls it |
| `trueWhy`:200 (theorem) | `plan_move/why` 68 | `chain-return` plan_move_test:110<br>`list-and-refusal-boundaries` plan_move_test:228, names it |
| `openRows`:203 (theorem) | `plan_move/reasons` 92 | `chain-return` plan_move_test:110, checks it without naming it |
| `Result`:282 | `plan_move/decide-move` 124 | `examples` plan_move_test:24, checks it without naming it |
| `ties`:289 | `plan_move/ties` 107 | `ties-and-write` plan_move_test:139, names it |
| `move`:293 | `plan_move/result-for` 111 | `examples` plan_move_test:24, checks it without naming it |
| `decideMove`:305 | `plan_move/decide-move` 124 | `examples` plan_move_test:24, calls it |
| `held`:312 (theorem) | `plan_move/decide-move` 124 | `examples` plan_move_test:24, checks it without naming it |
| `missingResult`:315 (theorem) | `plan_move/decide-move` 124 | `other-work` plan_move_test:48, checks it without naming it |
| `heldGoals`:330 (theorem) | `plan_move/decide-move` 124 | `chain-return` plan_move_test:110, checks it without naming it |
| `permuted`:342 (theorem) | `plan_move/decide-move` 124 | `permuted` plan_move_test:73, names it |
| `offered`:360 (theorem) | `plan_move/decide-move` 124 | `examples` plan_move_test:24, names it, in `checked` |
| `returned`:377 (theorem) | `plan_move/result-for` 111 | `examples` plan_move_test:24<br>`chain-return` plan_move_test:110, checks it without naming it |
| `step`:402 | `plan_move/step` 139 | `same-step` plan_move_test:169, names it |
| `sameStep`:406 (theorem) | `plan_move/step` 139 | `same-step` plan_move_test:169, names it |

- **Joined to the click:** `whole_click/plan` calls `plan_move/decide-move` for every move.
- **The seven examples** (`fresh`, `afterFit`, `afterTyping`, `passed`, `failed`, `noPattern`, `onlyOperator`) are in test `examples`.
- **Beyond the Lean:** a comparison the engine cannot settle, or a bad length, comes back as a named refusal, never as a return. The Lean compares exact reals, so it has no such case.
- **Repaired since V-LEAN-97:** a filled row whose credit is withheld names every need it waits for, never `:nothing-to-ask` (test `chain-return`).
- **"No judged list", limits as in the Lean (V-LEAN-109):** it can report a refusal made on an older text, and it says nothing when a list is present but cannot be used (test `list-and-refusal-boundaries`). None of the 220 open missions gets this reason today.
- No row (abbreviations, proof steps and fixtures): `Name`, `name`, `naming`, `test`, `absent`, `inHand`, `scanPerm`, `trueOf`, `noWork`, `explained`, `finish`, `finishEq`, `resolved`, `chosenOffered`, `singleAction`, `returning`, and the examples and the `Chain` fixture, which the tests `examples` and `chain-return` use.

### `SituatedAllowedPlans.lean` and `SituatedAllowedRecord.lean` at mathlib4 `fa6e3e043d` (V-LEAN-93, V-LEAN-99)

| Lean | Clojure | Checked by |
|---|---|---|
| `moves`:179 | `plan_habit/orders` 34 | `listed` plan_habit_test:79, checks it without naming it |
| `form`:182 (theorem) | `plan_habit/orders` 34 | `listed` plan_habit_test:79, names it |
| `orders`:215 | `plan_habit/orders` 34 | `listed` plan_habit_test:79, calls it |
| `listed`:220 (theorem) | `plan_habit/orders` 34 | `listed` plan_habit_test:79, names it |
| `exactList`:232 (theorem) | `plan_habit/orders` 34 | `listed` plan_habit_test:79, names it |
| `AllowedRecord`:225 | `plan_typing_choice/choose-trial` 636 | `five-checked` plan_typing_choice_test:958, checks it without naming it |
| `checkList`:231 | `plan_typing_choice/check-list` 664 | `five-checked` plan_typing_choice_test:958, calls it |
| `check`:241 | `plan_typing_choice/check-list` 664 | `five-checked` plan_typing_choice_test:958, calls it |
| `boundTo`:247 | `plan_typing_choice/bound-to` 676 | `five-checked` plan_typing_choice_test:958, calls it |
| `Valid`:251 | `plan_typing_choice/check-trial` 692 | `five-checked` plan_typing_choice_test:958, checks it without naming it |
| `missing`:281 (theorem) | `plan_typing_choice/check-list` 664 | `five-checked` plan_typing_choice_test:958, names it |
| `repeated`:286 (theorem) | `plan_typing_choice/check-list` 664 | `five-checked` plan_typing_choice_test:958, names it |
| `forbidden`:289 (theorem) | `plan_typing_choice/check-list` 664 | `five-checked` plan_typing_choice_test:958, names it |

- `moves` to `exactList` are in the first file, the rest in the second.
- **The equalities** (same masses, same ties, same choice as with every plan: `massEq`, `tiedEq`, `bothMass`, `bothTiesEq`, `bothChoice`) are checked by helper `compare-support` in plan_typing_choice_test, which scores both lists and compares them.
- **The examples** `fiveChecked`, `fourRefused` and the wrong count are in test `five-checked`: five plans of 27, 22 left out.
- **In the engine:** `generic/model.clj` accepts a shortened habit only with `:left-out`. It checks the count, not which plans the mission allows.
- **Limits:** the first decision only; the learned counts are not checked; no learning may read this record. The record alone does not say which mission it is from, so `check` rebuilds the trial from the mission and compares.

### `SituatedReachableStates.lean` at mathlib4 `0a3837426e` (V-LEAN-120) and `SituatedReachableOutcomes.lean` at `3aae2e0aba` (V-LEAN-127; C61)

| Lean | Clojure | Checked by |
|---|---|---|
| `prefixSet`, `reached`, `used` | `plan_typing_choice/small` 522 | `prefix-counts` plan_typing_choice_test:1156, `separate-and-attempts` plan_typing_choice_test:1189 |
| `stay`, `Rows` | `plan_typing_choice/complete-steps` 512 | `used-pairs` plan_typing_choice_test:1206 |
| `lost` | `plan_typing_choice/check-trial` 1023 | `coverage-rebuilt` plan_typing_choice_test:1278 |
| `given`, `fromRows` | `plan_typing_choice/outcome-row` 580, `plan_typing_choice/outcome-names` 609 | `prefix-counts` plan_typing_choice_test:1156, `coverage-rebuilt` plan_typing_choice_test:1278 |
| `initial` | `plan_typing_choice/initial-law?` 639 | no test gives it a failing start |
| `Z`, `price`, `hard`, `score` | `plan_typing_choice/build-model` 730, `plan_typing_choice/score-plans` 905 | `signed-shift` plan_typing_choice_test:1238, `actual-shift` plan_typing_choice_test:1292 |
| `silent`, `prices`, `constant` | `plan_typing_choice/reduction-refusal` 672 | `original-premises` plan_typing_choice_test:1225 |
| `tiedEq`, `winnerSet`, `choice` | `plan_typing_choice/choose-mission` | helpers `compare-support` and `compare-models` in plan_typing_choice_test |

- **Counts** of 45, 33 and 6n + 3 states are the Lean's. 155 and 499 states, 9, 65 and 2,049 states, and 38 and 8 readings are the verifiers' calculations, not theorems.
- **Limits:** the first decision only; the shift of G is stated only for plans with habit weight. Typed rows ready to attempt still double the states; there is no cap.
- `lift` and `with-draw`, named in the table of `SituatedSmallState.lean` below, are now in plan_typing_choice_test, as the comparison with the earlier model.

### `SituatedSmallState.lean` at mathlib4 `724fd93a99` (V-LEAN-92)

| Lean | Clojure | Checked by |
|---|---|---|
| `draw`:35 | `plan_typing_choice/draw` 339 | `saved-trial-agrees` plan_typing_choice_test:375<br>`run-three` plan_typing_choice_test:808, calls it |
| `lift`:43 | test helper `lift` plan_typing_choice_test:797 | `saved-trial-agrees` plan_typing_choice_test:375, calls it |
| `withDraw`:46 | test helper `with-draw` plan_typing_choice_test:803<br>`plan_situated_model/transitions` 152 | `differs` plan_typing_choice_test:819, calls it |
| `small`:63 | `plan_typing_choice/small` 370 | `saved-trial-agrees` plan_typing_choice_test:375<br>`no-requests` plan_typing_choice_test:789, calls it |
| `visible`:95 | `plan_situated_model/visible-states` 101 | `run-three` plan_typing_choice_test:808, calls it |
| `rows`:139 (theorem) |  | `no-requests` plan_typing_choice_test:789, every plan and depth on five missions |
| `agrees`:243 (theorem) | `plan_typing_choice/choose-mission` 658 | `saved-trial-agrees` plan_typing_choice_test:375<br>`no-requests` plan_typing_choice_test:789, names it |
| `trialCases`:281 (theorem) | `plan_typing_choice/mission-model` 521 | `no-requests` plan_typing_choice_test:789, names it |
| `sameTies`:294 (theorem) | `plan_typing_choice/choose-mission` 658 | `no-requests` plan_typing_choice_test:789, names it |
| `sameChoice`:332 (theorem) |  | `no-requests` plan_typing_choice_test:789, names it |
| `wrong`:355 |  | `differs` plan_typing_choice_test:819, names it |
| `firstReading`:364 (theorem) |  | `differs` plan_typing_choice_test:819, names it |
| `differs`:387 (theorem) |  | `differs` plan_typing_choice_test:819, names it |
| `Example.runThree`:421 (theorem) |  | `run-three` plan_typing_choice_test:808, names it |
| `Example.counts`:452 (theorem) |  | `run-three` plan_typing_choice_test:808, names it |

- **Limits:** the first decision only (`later`, `repeated`: 41/50 against 1/2 after an adequate reading); the chance that a typing is adequate must be 1/2; no novelty. The learning units must look at this again.
- **Counts:** the Lean counts a separate graph. The test counts the states the Clojure closes, and gets the same 304 and 23.
- No row: abbreviations and proof steps, among them `fullRoll`, `smallRoll`, `marginal`, `rowMass`, `outcomes`, `ambiguity`, `risk`, `minimum`, `sameWinners`.

### `WholeClick.lean` at mathlib4 `82cecabe99` (V-LEAN-100, V-LEAN-104, V-LEAN-107)

| Lean | Clojure | Checked by |
|---|---|---|
| `Supply`:40 | `whole_click/extend-patterns` 174 | `counterexample` whole_click_test:991, names it |
| `plannedLength`:43 | `whole_click/planned-length` 105 | `fixture-clicks` whole_click_test:262, calls it |
| `plan`:45 | `whole_click/plan` 109<br>`plan_move/decide-move` 124 | `return-ordered` whole_click_test:1322, names it |
| `ClickInputOn`:48 | `click_readings/click-input` 31 | `distinct-starting-facts` whole_click_test:944, names it |
| `pending`:70 | `whole_click/pending` 27 | `conditions-are-not-typing-evidence` whole_click_test:1118<br>`return-ordered` whole_click_test:1322, calls it |
| `startIssue`:99 | `whole_click/start-issue` 76 | `resumed-with` whole_click_test:1050, names it |
| `Failure`:104 | `whole_click/row-to-start` 86 | `errors-preserve-store` whole_click_test:754, names it |
| `lookup`:118 | `whole_click/lookup` 66 | `fixture-decision` whole_click_test:68, names it |
| `decide`:121 | `whole_click/decide` 152 | `ordered-failures` whole_click_test:99<br>`live-reading-boundary` whole_click_test:857<br>`only-the-chosen-mission-needs-a-fact` whole_click_test:973, names it |
| `step`:151 | `whole_click/step` 182 | `fixture-clicks` whole_click_test:262, calls it |
| `extend`:157 | `whole_click/extend-patterns` 174 | `pattern-supply` whole_click_test:1283, names it |
| `TraceOn`:173 |  | `ties-by-trial` whole_click_test:1300, names it |
| `TraceOn.planTies`:181 | `whole_click/tie-counts` 193 | `ties-by-trial` whole_click_test:1300, names it |
| `TraceOn.holeTies`:182 | `whole_click/tie-counts` 193 | `ties-by-trial` whole_click_test:1300, names it |
| `MoveOn.heldResult`:186 | `whole_click/held-result?` 256 | `failed-run` whole_click_test:321<br>`rejected-attempts-hold-no-result` whole_click_test:1234<br>`earlier-result-survives-later-moves` whole_click_test:1251, calls it |
| `TraceOn.saved`:193 | `whole_click/close-store` 264 | `rejected-attempts-hold-no-result` whole_click_test:1234<br>`restored-parent-keeps-the-result` whole_click_test:1263<br>`open-row` whole_click_test:1183, calls it |
| `drive`:198 | `whole_click/drive` 199 | `choice-order` whole_click_test:395, names it |
| `saveMoves`:217 | `whole_click/save-moves` 251 |  |
| `replay`:221 | `whole_click/replay` 307 | `fixture-clicks` whole_click_test:262, calls it |
| `reusedStep`:230 (theorem) | `whole_click/step` 182 | `reused-drive` whole_click_test:1606, names it |
| `reusedReplay`:239 (theorem) | `whole_click/check-trace` 346<br>`whole_click/recorded-replies` 320 | `reused-drive` whole_click_test:1606, names it<br>`recorded-verdict-count-and-order` whole_click_test:293<br>`recorded-answers-follow-the-prefix` whole_click_test:315 |
| `reusedDrive`:248 (theorem) | `whole_click/drive` 199 | `reused-drive` whole_click_test:1606, names it |
| `driveSplits`:263 (theorem) | `whole_click/drive` 199 | `reused-drive` whole_click_test:1606<br>`without-splits` whole_click_test:1652, names it |
| `bounded`:301 (theorem) | `whole_click/drive` 199 | `bounded` whole_click_test:368<br>`choice-after-failure-at-length` whole_click_test:1163, names it |
| `lengthExact`:369 (theorem) |  | `bounded` whole_click_test:368, names it |
| `shortStop`:384 (theorem) |  | `failed-run` whole_click_test:321<br>`bounded` whole_click_test:368<br>`choice-after-failure-at-length` whole_click_test:1163, names it |
| `savedLast`:407 (theorem) |  | `operator-return` whole_click_test:1149, names it |
| `complete`:428 | `whole_click/complete` 238 | `errors-preserve-store` whole_click_test:754, names it |
| `click`:437 | `whole_click/click` 281 | `named-field` whole_click_test:166<br>`fixture-clicks` whole_click_test:262<br>`three-passages-through-whole-click` whole_click_test:417, calls it |
| `closeStore`:440 | `whole_click/close-store` 264 | `operator-return` whole_click_test:1149<br>`refreshed-store-boundary` whole_click_test:1544, names it |
| `storeAt`:447 | `whole_click/store-at` 273 | `refreshed-store-boundary` whole_click_test:1544, names it |
| `store'`:452 | `whole_click/store'` 295 | `errors-preserve-store` whole_click_test:754, names it |
| `exactly_one`:498 (theorem) | `whole_click/check` 338 | `others-and-verdict-independence` whole_click_test:769, names it |
| `noMission`:505 (theorem) |  | `no-mission` whole_click_test:657, names it |
| `others_untouched`:514 (theorem) |  | `others-and-verdict-independence` whole_click_test:769<br>`operator-return` whole_click_test:1149, names it |
| `checkpoint`:526 (theorem) | `whole_click/store-at` 273 | `fixture-clicks` whole_click_test:262<br>`keep-statement` whole_click_test:1529, names it |
| `chosen_is_layer1`:544 (theorem) | `whole_click/decision-for-target` 121 | `ordered-failures` whole_click_test:99, calls it |
| `worked`:559 (theorem) | `whole_click/check` 338 | `named-field` whole_click_test:166<br>`mixed-record-check` whole_click_test:197<br>`fixture-clicks` whole_click_test:262, calls it |
| `ClickInput`:572 | `click_readings/click-input` 31 | `live-reading-boundary` whole_click_test:857, names it |
| `Decision`:573 | `whole_click/decision-for-target` 121<br>`whole_click/kind` 164 | `ordered-failures` whole_click_test:99<br>`named-field` whole_click_test:166<br>`released-need` whole_click_test:494, calls it |
| `ClickRecord`:577 | `whole_click/kind` 164 | `named-field` whole_click_test:166<br>`released-need` whole_click_test:494<br>`fresh-peer` whole_click_test:583, calls it |
| `Decision.work`:578 | `whole_click/decision-for-target` 121 | `ordered-failures` whole_click_test:99, calls it |
| `ClickRecord.kind`:579 | `whole_click/kind` 164 | `named-field` whole_click_test:166<br>`released-need` whole_click_test:494<br>`fresh-peer` whole_click_test:583, calls it |
| `oneLiveAttempt`:739 (theorem) |  | `other-work` whole_click_test:1450, names it |
| `returnOrdered`:870 (theorem) |  | `return-ordered` whole_click_test:1322, names it |

- Example declarations cited by a test: 42 of 124.
- No row (46; abbreviations, fixtures, proof steps, and theorems no test cites): `MissionId`, `StoreOn`, `markOn`, `feedOn`, `ClickInputOn.fed`, `DecisionOn`, `ReplyOn`, `Ending`, `Ending.advance`, `replay_prefix`, `untouched`, `movesOffered`, `plannedOffered`, `returnedReason`, `emptyLast`, `ClickRecordOn`, `drivePrefix`, `savedPrefix`, `readStored`, `click_total`, `Case`, `DecisionOn.kind`, `ClickRecordOn.kind`, `failed`, `Store`, `Reply`, `Move`, `Trace`, `Decision.error`, `ClickRecordOn.planTies`, `ClickRecordOn.holeTies`, `Move.action`, `Move.verdict`, `noTies`, `singlePlan`, `noAttemptMenu`, `askPlan`, `freshPlan`, `typePlan`, `fillPlan`, `writePlan`, `returnCatalogue`, `returnWinners`, `returnMove`, `returnPlan`, `MoveOn`.

### `WholeClickDelivered.lean` at mathlib4 `82cecabe99` (V-LEAN-62, V-LEAN-107)

| Lean | Clojure | Checked by |
|---|---|---|
| `mark`:157 | `whole_click/mark` 19 | `saved-delivery-feed` whole_click_test:221<br>`refused-typing-failed-fill-and-partial-fill` whole_click_test:724, calls it |
| `ownChance`:20 (theorem) | `whole_click/feed` 33 | `feed-and-check` selection_feasibility_test:198, names it |
| `sameReading`:23 (theorem) | `whole_click/feed` 33 | `feed-and-check` selection_feasibility_test:198, names it |
| `numberedReading`:26 (theorem) | `whole_click/feed` 33 | `feed-and-check` selection_feasibility_test:198, names it |
| `feed`:158 | `whole_click/feed` 33 | `saved-delivery-feed` whole_click_test:221<br>`rejects-retired-peer` whole_click_test:617<br>`set-delivery-does-not-supply-members` whole_click_test:646, calls it |
| `feed_idem`:45 (theorem) | `whole_click/feed` 33 | `saved-delivery-feed` whole_click_test:221, names it |
| `feed_keeps`:48 (theorem) | `whole_click/mark` 19 | `saved-delivery-feed` whole_click_test:221, names it |
| `feed_none`:163 (theorem) | `whole_click/feed` 33 | `saved-delivery-feed` whole_click_test:221, names it |
| `feedFields`:56 (theorem) | `whole_click/feed` 33 | `saved-delivery-feed` whole_click_test:221<br>`feed-and-check` selection_feasibility_test:198, checks it without naming it |
| `feedEnding`:37 (theorem) | `whole_click/feed` 33<br>`mission_run_record/numbered` 154 | `renumbered` whole_click_test:550, names it |
| `Example.renumbered`:459 (theorem) | `mission_run_record/numbered` 154 | `renumbered` whole_click_test:550, names it |
| `ready`:159 | `whole_click/ready` 61 | `delivered-never-chosen` whole_click_test:631<br>`no-mission` whole_click_test:657, names it |
| `click`:160 | `whole_click/click` 281 | `named-field` whole_click_test:166<br>`fixture-clicks` whole_click_test:262<br>`three-passages-through-whole-click` whole_click_test:417, calls it |
| `store'`:161 | `whole_click/store'` 295 | `errors-preserve-store` whole_click_test:754, names it |
| `delivered_never_chosen`:104 (theorem) | `whole_click/click` 281 | `delivered-never-chosen` whole_click_test:631, names it |

- No row (8; abbreviations, fixtures, proof steps, and theorems no test cites): `safePreference`, `feed_noneOn`, `readyOn`, `clickOn`, `storeOn`, `candidate`, `delivered_next`, `available`.

### `WholeClickEvidence.lean` at mathlib4 `82cecabe99` (V-LEAN-62, V-LEAN-107)

| Lean | Clojure | Checked by |
|---|---|---|
| `refusedTyping`:32 (theorem) |  | `refused-typing-failed-fill-and-partial-fill` whole_click_test:724, names it |
| `failedFill`:47 (theorem) |  | `refused-typing-failed-fill-and-partial-fill` whole_click_test:724, names it |
| `partialFill`:117 (theorem) |  | `refused-typing-failed-fill-and-partial-fill` whole_click_test:724, names it |
| `operatorAnswer`:129 (theorem) |  | `refused-typing-failed-fill-and-partial-fill` whole_click_test:724, names it |
| `dated`:135 (theorem) |  | `dated-and-undated` whole_click_test:710, names it |
| `undated`:140 (theorem) |  | `dated-and-undated` whole_click_test:710, names it |

- No row (2; abbreviations, fixtures, proof steps, and theorems no test cites): `benefitFeed`, `sameFeed`.

### `WholeClickTotal.lean` at mathlib4 `82cecabe99` (V-LEAN-62, V-LEAN-107)

Its theorems say that a click never ends in an error on consistent input. No test cites one, and no function is written from it.

- No row (18; abbreviations, fixtures, proof steps, and theorems no test cites): `chosenField`, `selected_lookup`, `lookup_facts`, `failure_kind`, `no_missingTarget`, `no_emptySet`, `no_missingPin`, `Consistent`, `feed_kept`, `resume_id`, `no_error`, `apply_id`, `trace_id`, `consistent_kept`, `Record.original`, `decode`, `click`, `agrees`.

### `WholeClickUnnamed.lean` at mathlib4 `82cecabe99` (V-LEAN-59, V-LEAN-107)

| Lean | Clojure | Checked by |
|---|---|---|
| `entry`:21 | `mission_menu/entry` 89 | `unnamed-dispositions` mission_menu_test:70<br>`unnamed-need` mission_menu_test:85, names it |
| `dispose`:25 | `mission_menu/dispose` 101 | `published-controls` mission_menu_test:47<br>`unnamed-dispositions` mission_menu_test:70, names it |
| `menu`:28 | `mission_menu/menu` 463 | `unnamed-prior` mission_classes_test:315, names it |
| `unnamedCandidate`:34 (theorem) |  | `unnamed-dispositions` mission_menu_test:70, names it |
| `prior`:39 (theorem) | `mission_run_record/beliefs` 191 | `unnamed-prior` mission_classes_test:315, names it |
| `priority`:55 | `mission_classes/eligible-classes` 183 | `priority-and-ordinary` mission_classes_test:339, names it |
| `habit`:57 | `mission_classes/weights` 194 | `mixed-record-check` whole_click_test:197, names it |
| `ordinary`:60 (theorem) |  | `priority-and-ordinary` mission_classes_test:339<br>`named-field` mission_classes_test:404, names it |
| `unnamed_scores_lower`:68 (theorem) |  | `priority-and-ordinary` mission_classes_test:339, names it |
| `namedWins`:87 (theorem) | `mission_classes/choose` 242 | `priority-and-ordinary` mission_classes_test:339, names it |
| `unnamedWins`:93 (theorem) | `mission_classes/choose` 242 | `priority-and-ordinary` mission_classes_test:339, names it |
| `named`:128 | `mission_classes/separate-mixed` 107 | `shared-key` mission_classes_test:370, names it |
| `sameTarget`:130 (theorem) |  | `shared-key` mission_classes_test:370, names it |
| `weights`:137 | `mission_classes/weights` 194 | `shared-key` mission_classes_test:370, names it |
| `outcome`:138 | `mission_classes/choose` 242 |  |
| `noUnnamed`:143 (theorem) | `mission_classes/choose` 242 | `priority-and-ordinary` mission_classes_test:339, names it |
| `comparison`:164 | `mission_classes/eligible-classes` 183 | `shared-key` mission_classes_test:370<br>`mixed-record-check` whole_click_test:197, names it |
| `alternative`:175 | `mission_expanded_record/alternative` 32 | `fixture-decision` whole_click_test:68, reached through the run |
| `explain`:192 | `mission_expanded_record/explain` 161 | `mixed-record-check` whole_click_test:197, names it |
| `run`:225 | `mission_run_record/run` 256 | `fixture-decision` whole_click_test:68, names it |
| `lookup`:234 | `whole_click/lookup` 66 | `unnamed-prior` mission_classes_test:315<br>`fixture-decision` whole_click_test:68, names it |
| `hand`:237 | `whole_click/row-to-start` 86 | `ordered-failures` whole_click_test:99, calls it |
| `decide`:250 | `whole_click/decide` 152 | `fixture-decision` whole_click_test:68<br>`ordered-failures` whole_click_test:99<br>`fixture-click3` whole_click_test:444, calls it |
| `click`:261 | `whole_click/click` 281 | `named-field` mission_classes_test:404<br>`fixture-clicks` whole_click_test:262<br>`three-passages-through-whole-click` whole_click_test:417, calls it |
| `store'`:262 | `whole_click/store'` 295 | `errors-preserve-store` whole_click_test:754, names it |
| `firstAction`:265 (theorem) |  | `fixture-click3` whole_click_test:444, names it |
| `named_field`:270 (theorem) |  | `named-field` mission_classes_test:404<br>`named-field` whole_click_test:166, names it |

- No row (4; abbreviations, fixtures, proof steps, and theorems no test cites): `sameScore`, `namedOnly`, `reach`, `y`.

### `WholeClickSplit.lean` at mathlib4 `6eb3288f90` (V-LEAN-109, V-LEAN-111)

| Lean | Clojure | Checked by |
|---|---|---|
| `firstFour`:24 (theorem) | `whole_click/drive` 199 | `split-through-two-clicks` whole_click_test:1824, checks it without naming it |
| `lastFill`:53 (theorem) | `whole_click/drive` 199 | `split-through-two-clicks` whole_click_test:1824, checks it without naming it |
| `nextFour`:64 (theorem) | `whole_click/drive` 199 | `split-through-two-clicks` whole_click_test:1824, checks it without naming it |
| `starts`:83 (theorem) | `whole_click/decide` 152 | `split-through-two-clicks` whole_click_test:1824, checks it without naming it |
| `firstClick`:102 (theorem) | `whole_click/click` 281 | `split-through-two-clicks` whole_click_test:1824, names it |
| `savedFirst`:107 (theorem) | `whole_click/store'` 295 | `split-through-two-clicks` whole_click_test:1824, names it |
| `continues`:129 (theorem) | `whole_click/ready` 61 | `split-through-two-clicks` whole_click_test:1824, names it |
| `nextClick`:159 (theorem) | `whole_click/click` 281 | `split-through-two-clicks` whole_click_test:1824, names it |
| `twoClicks`:194 (theorem) | `whole_click/click` 281<br>`whole_click/check` 338 | `split-through-two-clicks` whole_click_test:1824, names it |

- **One run:** two clicks, eight moves, the second from the first one's saved store. The answers are scripted, as in the Lean.
- **A difference in layer 1's account:** the Lean's fixture (`WholeClickSplitLayer.account`) marks mission b `noBenefitStated`. Main keeps b as a candidate, following the later `WholeClickUnnamed`. Both clicks still choose a, with the Lean's scores.
- **Will change:** with the length rule of item 66 (P-L1-32, not released) the saved form after click one is different.

## The frame around a click: saved states on disk, seats, step record, entry (claude-79)

Code: futon2 main `a80b27cd0`; Lean read at mathlib4 `98e898ab67`. Every row is **built** (merged, with a test); **none is wired** to a live entry. `scripts/wm_one_click.clj` runs one click by hand on a scratch directory.

- The frame makes no inference. It carries the Lean's inputs and results to disk, to the seats and to the page. The functions that judge, choose and update are in the sections above, so a row here says what is *carried*, and a test here is of the carrying.
- The rows were written by reading the code and the tests, not by a script.
- **Not in the Lean at all:** files, locks and stale writers; how a question reaches a seat, deadlines and lost answers; whether a commit exists, its branches, diff and merge status; the wording of prompts and of the page.

| Lean | Clojure | Checked by |
|---|---|---|
| `LifecycleClick.SavedOn` | `saved-store/encode`, `saved-store/decode` | `saved-store-test/whole-value-and-collection-kinds`: every part reads back equal, kinds of collection included |
| `LifecycleClick.resume` | `saved-store/read-store` supplies the saved state | `saved-store-test/three-clicks-resume-from-disk`: fit, type and fill from disk and from memory, equal at every step |
| `LifecycleClick.refresh`, `reanchor`, `reanchorTyped`, `resumeOn` (efbc5a7748, V-LEAN-104) | The rule is `lifecycle-click/resume` (claude-78's C39). The frame: `click-entry/click!` reads today's file for work on a typed row; `seat-requests/work-request` and `work-judge-request` keep the statement and its old reading and say that the file has changed; `ending.edn` holds `:text-changed`, taken from the rows as they were on disk; `click-ending/page` says which holes are read again. A click with no move and no return writes nothing. Naming the file and telling the change are outside the Lean | `click-entry-test/changed-rows-are-reported-from-disk-before-refresh`, `zero-move-endings-do-not-publish-refreshed-rows`, `zero-move-return-publishes-the-refreshed-state-once`, `old-hash-echo-is-refused-after-a-change`, `the-new-pin-still-guards-an-old-statement`; `seat-requests-test/work-questions-name-the-earlier-reading-only-when-the-hash-changes` |
| `LifecycleClick.reanchorMoved`, `reanchorHash` (76b03d7271, V-LEAN-110) | The rule is `lifecycle-click/reanchor` (claude-78's C49). The frame: `ending.edn` holds `:text-moved` when a row's text is the same and its file is at another path, and `click-ending/page` gives the old and the new path and says which holes are read at the new place. Telling the move is outside the Lean. Limit, in the Lean and to be repaired there (P-L1-32): a fit accepted, or a split draft waiting, before the move cannot be used after it; the page does not say so | `click-entry-test/a-moved-file-is-reported-when-its-text-is-the-same` |
| `LifecycleClick.SavedOn.splits`, `SplitEntry`, `EntryOn.proposals` (6eb3288f90, V-LEAN-111) | The entry is made by `lifecycle-split/split` (claude-78). The frame: `saved-store/encode` writes each split's earlier mission once, with the number of trail entries before it; `saved-store/decode` rebuilds the whole state. A state that does not rebuild exactly is refused as `:split-history` with its position, and nothing is written. A saved `:proposals` entry is checked for its row, its text's hash and its drafts. The file form is outside the Lean. Limit: a file edited by hand so that a split names another count within the trail still reads | `saved-store-test/split-histories-survive-and-can-be-extended`, `split-prefixes-must-be-exact`, `split-forms-are-checked-in-both-directions`, `rejected-splits-grow-by-one-entry-at-a-time`, `proposals-require-a-row-a-hash-and-drafts` |
| `WholeClick.Example.Changed`: `refusedFirst`, `secondClick`, `keepStatement` (efbc5a7748, V-LEAN-104) | `click-entry/click!` over two clicks, the file changed between them | `click-entry-test/changed-refused-first-and-second-click`: 4 fits, then fit, type and fill, typing beliefs 1/2, 9/10, 9/10; `a-typed-row-keeps-its-statement-and-reading-after-a-new-text`: one attempt, statement and reading unchanged |
| `WholeClick.store'`, `WholeClick.checkpoint`, `ClickInputOn.patterns` (70c5987089, V-LEAN-100) | `saved-store/write!` replaces the chosen mission's file: the saved state and the mission's full patterns in one atomic write (form 2), because a saved fit cannot give the full pattern back. Both are compared with what was read, else `:stale`. A `:returned` entry needs its reasons and a boolean (`EntryOn.returned`, 82cecabe99); an older one is refused as `:return-held-result`, with no default. The file, its form and its lock are outside the Lean | the same test: the store on disk equals `store'`; `saved-store-test/full-patterns-keep-order-and-repeats-with-a-return`, `a-return-says-whether-its-click-held-a-result`, `bad-pattern-carriers-refuse-the-entire-store`, `another-process-changing-only-patterns-makes-a-write-stale` |
| `LifecycleClick.SavedOn.splits`, a save that has none (1ecc53eb72, V-LEAN-105) | `saved-store/saved-error`: a save without `:splits` is read and resumes with none, and `[]` is written. A save holding splits: see `SplitEntry` (6eb3288f90) | `saved-store-test/a-save-without-splits-is-readable-and-a-split-is-never-dropped` |
| `LifecycleClick.typingBelief` (c0a6b30a25, V-LEAN-106) | The rule is `lifecycle-click/typing-belief` (claude-78's C42); `click-entry/click!` records the value before and after each move | `click-entry-test/a-refused-statement-can-be-fitted-again-on-new-text`: 1/10 on the old text, 1/2 on the new, then 9/10 |
| `WholeClick.others_untouched` | `saved-store/write!` | the same test: the other mission's bytes do not change |
| `WholeClickTotal.Consistent` (a saved state is filed under its own id) | `saved-store/encode`, `saved-store/decode` | `saved-store-test/damaged-file-is-named-and-untouched` |
| `LifecycleClick.VerdictOn` (`fit`) at f081619236 (V-LEAN-89) | `seat-requests/fits-request`, `read-fits`, `fit-judge-request`, `read-fit-judgment`, `fits-answer`; sent by `seat-jobs/fits!`; called by `click-entry/click!` for a fit move | `seat-requests-test/two-fits-in-seat-order`: two fits with two judges, in order; `judgments-must-belong-to-their-fit`: swapped, missing or unread judgments give no answer; `seat-jobs-test/two-fits-go-to-one-judge-in-order`, `seat-jobs-test/failed-second-judge-stops-without-a-partial-answer` |
| `LifecycleClick.missing`, `thenYields` of the square as named by a seat, at b000c54228 (V-LEAN-101) | `click-entry/owed` (wanted less `lifecycle-click/finish`); `seat-requests/fits-request` numbers what is owed; `read-fits` puts the facts named under `:gives` into THEN. Numbering is outside the Lean. The refusal of a pattern that gives too little is in `lifecycle-click` (C35) | `seat-requests-test/gives-uses-the-numbered-request-and-keeps-the-seats-words`, `bad-gives-refuses-the-whole-batch-at-its-position`, `click-entry-test/a-numbered-claim-survives-fit-and-typing`, `an-empty-claim-leaves-the-mission-owed`, `the-fit-list-excludes-held-facts` |
| `LifecycleClick.QuotedCondition`, the lister's half of `JudgedList` at b000c54228 (V-LEAN-96, V-LEAN-101) | `condition-requests/conditions-request` asks one seat for the passages; `read-conditions` returns them in file order with the lister and text hash. `seat-jobs/list-conditions!` sends the question once and measures it. There is no judge or receipt yet, so it is not a `JudgedList`. Outside the Lean: comparing the words with the bytes at their place, reading ticks from those bytes, using the words as the fact, refusing repeats and overlaps | `condition-requests-test/the-list-is-in-file-order-with-the-quoted-facts`, `a-bad-quotation-refuses-the-whole-list`, `a-ticked-box-cannot-read-as-open`; `seat-jobs-test/listing-keeps-the-listers-cost-and-needs-a-judge`, `unknown-cost-keeps-the-whole-list` |
| `LifecycleClick.JudgedList`, the judge's half, at b000c54228 (V-LEAN-96, V-LEAN-101) | `condition-requests/conditions-judge-request` asks a second seat about the listed passages; `read-conditions-judgment` builds the `JudgedList` from the passages it kept, in file order, and only when it names nothing left out. Strikes, omissions and their reasons are outside the Lean (claude-67's ruling of 21:24 UTC 2026-12-31). `lifecycle-click/list-issue` decides whether the list is long enough. `seat-jobs/settle-conditions!` sends the lister's question, then the judge's. If something is left out, `condition-requests/conditions-again-request` returns the list to the lister with the judge's words, as often as the caller allows (no default); the later list is returned, not a merge. If it still fails there is no list, with the reason, seat and round. `click-entry/click!` calls it when given `:lister` | `condition-requests-test/the-kept-list-and-the-struck-passages-are-whole`: accepted by `list-issue` and used by `lifecycle-click/resume`; `an-omission-returns-the-strikes-and-no-list`, `the-click-decides-if-the-list-is-long-enough`, `judge-comes-from-the-job`; `seat-jobs-test/a-list-is-judged-in-one-round`: accepted by `list-issue`; `the-second-list-alone-is-judged-with-both-rounds-kept`, `the-return-limit-stops-at-the-last-omission`, `every-failed-question-stops-with-its-role-and-round` |
| `WholeClick.ClickInputOn.conditions`, `startIssue`; the saved `EntryOn.conditions` of `LifecycleClick.resumeOn`, at b000c54228 (V-LEAN-96, V-LEAN-101) | The rule is `whole-click/start-issue` and `lifecycle-click/list-issue` (claude-78's C36). The frame: `click-entry/click!` takes an optional `:conditions`, asks it once for the chosen mission, takes the issue before the first save and hands it to the replay check; `saved-store/saved-error` accepts a list only as the first entry and only if usable by its own text hash; `click-ending/page` lists what is open or says why the list was not used. Given `:lister`, the click gets the list itself: it asks that seat and the click's judge once, only for the chosen mission, only when it is unsaved, names a benefit and could start without a list. If the judge still names an omission after the last return (`:returns`, 1, provisional), the mission starts on its single fact; if a seat gives no usable answer, the click ends before any move and saves nothing. The exchange is in `conditions.edn`. Outside the Lean: asking, returning and failing; the page's words, and leaving out list markers when it prints a condition | `click-entry-test/a-judged-list-starts-once-and-survives-delivery`, `the-saved-list-wins-over-a-different-list`, `unusable-lists-name-the-reason-and-start-with-one-fact`, `the-original-issue-is-checked-against-the-trace`, `a-click-asks-once-for-the-chosen-fresh-mission`, `an-unsettled-list-starts-with-one-fact-after-the-limit`, `a-failed-list-question-stops-before-the-first-move`, `a-silence-in-the-second-round-does-not-start-on-the-single-fact`; `saved-store-test/only-a-usable-list-in-first-place-can-be-saved` |
| Outside the Lean (claude-67, item 30): a settled list that is lost because the click saved nothing | `click-entry/click!` writes `:list-not-saved` in `ending.edn`, also after an exception; `click-ending/page` and `click-briefing/page` say so, the briefing with the count | `click-entry-test/a-silent-fitter-after-a-settled-list-is-not-a-failed-list`, `a-lost-list-is-named-after-an-exception-and-only-when-lost` |
| `LifecycleClick.Listing`, `Draft`, `EntryOn.written`, `Rejection.copy`, `Rejection.writerJudged`, `mayJudge` (53effdc754, V-LEAN-113) | The rules are `lifecycle-click` (claude-78's C56). The frame: `click-entry/listings` gives the click every pattern's four parts and its writer as saved by any mission; `pattern-requests/written-pattern` hands on the four parts and the writer, and the next question names the copies refused; `seat-jobs` sends no fit question to the pattern's writer; `saved-store` refuses a `written` entry without a writer at each key. On disk the decision keeps keys, writers and one SHA-256 over the four texts in order. **Outside the Lean:** two saves that name different writers for one pattern stop the click before any question (`:two-writers`), and the briefing counts it | `click-entry-test/a-copy-is-refused-and-named-on-the-next-question`, `the-view-uses-the-entire-key-and-every-saved-mission`, `a-patterns-writer-cannot-judge-its-fit`, `the-writer-cannot-judge-a-first-splits-fit`, `a-saved-fit-by-the-writer-is-no-longer-in-hand`, `conflicting-writers-stop-before-any-seat`, `only-the-digest-of-ordered-parts-reaches-the-decision`; `saved-store-test/written-entries-need-the-writer-at-each-key` |
| `SelectionSkim.question`, `Answer`, `LifecycleClick.SkimReply` (27417f110c, V-LEAN-138), `WholeClickSkim.Request` (f80f00d402, V-LEAN-145) | `skim-requests/skim-request` and `skim-judge-request` show one context to both seats; `skim-reply` joins their answers. Wrong hash, outside text, no receipt and a missing explanation pass through to `WholeClick.skimRefusal` and `skimChecked`. Outside the Lean: the quotation compared with its bytes, and a disagreement given as `cannotTell` (claude-67, item 35 (a)). Sent by `seat-jobs/skim!`, which no click calls yet | `skim-requests-test/supported-answers`, `disagreement`, `failures-on-both-requests`, `a-changed-file-is-passed-on`, `the-question-is-the-saved-key's` |
| `LifecycleClick.EntryOn.skim`, `SkimNote`, `preamble`, `skimOnly`, `begun`, `resumeOn`, `answerTarget`; `WholeClickSplit.SkimCitation.firstList`, `takesDraft`, `SkimAnswer.atReturn` (27417f110c, V-LEAN-138) | The entry is made by `lifecycle-skim/save-reading` (claude-78's C68). The frame: `saved-store/skim-entry?` refuses a malformed one as `:skim` with its place, a raised row must cite an earlier failure of that row, and the list may stand after skims and the operator's answers (`preamble-size`); `click-entry` asks for the list while `begun?` is false; `seat-requests/work-request` tells the next worker the failure and then the reader's words; `click-ending/skim-text` and the briefing tell a refused reading, a cannot tell and a disagreement apart. No click asks a skim yet | `skim-save-test` (all), `click-entry-test/a-skim-preamble-still-allows-the-first-list` |
| `LifecycleClick.FitReply`, its five fields as given; read only by `lifecycle-click/read-fit-reply` (f081619236, V-LEAN-89) | `seat-requests/fit-judge-request` asks for the words, `read-fit-judgment` and `fits-answer` hand the reply on whole. Nonblank words are the frame's own rule | `seat-jobs-test/three-judgments-keep-their-words-and-stated-verdicts`, `seat-requests-test/fit-words-are-required-and-nonblank` |
| `LifecycleClick.Example.denied`, `deniedThen` (f081619236, V-LEAN-89) | `click-entry/click!`; `click-ending/page` gives the words and says when verdict and answers disagree | `click-entry-test/a-fit-that-denies-its-own-grounds-is-never-typed`: for each question, saved as does-not, untyped, read back in a second JVM, named as answered in the next click; `page-keeps-the-words-and-reports-both-directions-of-disagreement` |
| `LifecycleClick.invalidFitJudge` (25f9208733, V-LEAN-86) | `click-entry/click!` refuses an unnamed seat, or fitter and judge the same, before any reading or question | `click-entry-test/missing-arguments-and-same-seat-precede-all-io`, `a-denial-by-an-invalid-judge-counts-for-nothing-on-the-page` |
| `LifecycleClick.VerdictOn` (`noneFits`), `LifecycleClick.noneAnswer` | the same, for none fits; called by `click-entry/click!`; the next choice is to write a pattern | `seat-requests-test/none-answer-retains-the-tension`, `seat-requests-test/empty-is-not-none`, `seat-jobs-test/no-fit-sends-only-the-fitter-question`, `click-entry-test/none-fits-leads-to-a-write-without-another-question` |
| `LifecycleClick.VerdictOn` (`supply`), `writePattern`, `needsWrite`, `additions`, `next`, `nextFit`, and `Example.supply` (0fd1e0d027, V-LEAN-95) | `pattern-requests/write-pattern-request`, `written-pattern`: the question to a writer and its reader, which gives the supply and the text of a proposed pattern file. The judge is blank and the three answers are no, so a supply is never a fit. Sent by `seat-jobs/write-pattern!`; `click-entry/click!` puts the file into the run's own library and goes on with the view `next` gives. Outside Lean: the file and its wording, the rule that no file goes into futon3/library before Joe's word (the click ends there without asking a seat), and, provisionally until its Lean unit is verified, the refusal of a copy (`:copy-of`) | `pattern-requests-test/supply-is-proposed-and-never-a-fit`: through the click, the key comes first in the next view and the next move is a fit; `empty-supply-keeps-the-reason`, `id-and-copy-checks`, `headings-cannot-break-the-file`; `click-entry-test/a-written-pattern-is-judged-before-typing` (none fits, write, fit, type; replayed and read back in a second JVM), `live-library-is-never-a-writing-target`, `competing-pattern-files-are-never-replaced` |
| `LifecycleClick.VerdictOn.noAnswer`, `EntryOn.noAnswer`, `Cause.noAnswer`, `closed`; `SituatedMove.given`, `why` (53effdc754, V-LEAN-113) | `pattern-requests/written-pattern` and `split-requests/read-first-split` give `[:no-answer {:who :words}]`, who from the job and the words byte for byte. `saved-store` refuses a malformed entry or cause as `:no-answer`. `click-ending`, `click-briefing` and `plan-steps` tell it as a seat declining, in its words, and say when it was about an earlier text; the briefing counts such clicks apart from those that got nowhere | tests `a-declined-write-is-saved-and-the-planner-returns`, `a-declined-division-is-told-in-the-drafters-words`, `a-closed-write-still-leaves-the-earned-split`, `a-write-decline-leaves-the-split-to-be-asked-next`, `a-new-reading-reopens-writing-and-keeps-the-older-reason`, `malformed-declines-name-their-place` | The readers refuse blank words; the Lean allows them. On a changed text both questions open again, but a split still needs a list of conditions for that text, and a list is asked for only when a mission starts |
| `LifecycleClick.VerdictOn` (`typing`, its verdict and receipt), `LifecycleHole.TypingVerdict` at c409f86ef3 (V-LEAN-79) | `seat-requests/adequacy-request`, `read-adequacy`; sent by `seat-jobs/adequacy!`; `click-entry/click!` builds the typing answer from the saved fit, asking this click’s judge and taking the name from the job | `seat-jobs-test/adequacy-is-one-question-with-one-measured-judge`, `seat-jobs-test/rejected-adequacy-requests-never-reach-agency`, `click-entry-test/typing-uses-this-clicks-judge-and-no-fitter`, `typing-uses-the-judge-from-the-job`, `the-earlier-fitter-cannot-judge-the-statement` |
| `LifecycleClick.VerdictOn.typing` and `EntryOn.typing` with their omissions and the judge's own verdict, `typingRead`, `contradictionRead`, `omittedAgrees` (011bd50417, V-LEAN-94) | `seat-requests/adequacy-request` numbers what the hole has to deliver, `read-adequacy` reads the numbers left out; `click-entry/click!` hands both on unread; `lifecycle-click/typing-read` decides; `saved-store` refuses a typing without them as `:typing-omissions`; `click-ending/page` names what is left out and says when verdict and omissions disagree | `click-entry-test/narrow-typing-and-contradiction-survive-the-click` (`OmissionExample`, two wanted facts put into the starting state by the test: no live mission has them), `saved-store-test/typing-requires-omissions-and-the-stated-verdict` |
| `LifecycleClick.invalidOmission` (011bd50417, V-LEAN-94) | `click-ending/page` words the reason; the reader refuses a number outside the list first | `click-entry-test/invalid-omission-retains-the-rendered-answer` (answer given to the click directly) |
| `LifecycleClick.EntryOn.typing`, its `found` and `covered`, at b000c54228 (V-LEAN-101) | `lifecycle-click` writes them (claude-78's C35); `saved-store/saved-error` requires both sets and recomputes nothing; `click-ending/page` tells the judge's omissions from the compared ones; `split-requests/split-draft-request` lists their union and what the statement would give | `click-entry-test/narrow-typing-and-contradiction-survive-the-click`, `delivery-requires-both-facts`, `an-earlier-click-cannot-narrow-the-goal`, `the-page-reads-the-recorded-sets-even-if-the-goal-differs`; `saved-store-test/typing-requires-omissions-and-the-stated-verdict`; `split-requests-test/draft-question-shows-the-union-and-only-narrow-statements` |
| `LifecycleClick.VerdictOn.typing` and `EntryOn.typing`, their `words`; `EntryOn.notDone`, its `textHash` (dd80d94311, V-LEAN-108) | `seat-requests/adequacy-request` asks the judge for a reason and `read-adequacy` hands it on byte for byte; `lifecycle-click` saves it, also in a refused typing (claude-78's C45); `saved-store` refuses a typing or a refused typing without it as `:judge-words`, and a "not done" without the hash as `:not-done`, each with the entry's place; `selection-feasibility/observation` requires the hash too; `click-ending/page` and the briefing give "The judge's reason". That the words may not be blank is the frame's own rule: the Lean takes any text | `click-entry-test/the-judges-words-survive-the-click-and-both-pages`, `rejected-typing-keeps-the-judges-words-on-disk`, `no-words-give-no-typing`; `saved-store-test/old-answers-and-unreadable-fill-name-the-entry`; `selection-feasibility-test/malformed-trail` |
| `LifecycleClick.FitNote`, `heldFit`, `sameEligibility` and its `judgment`, at f081619236 (V-LEAN-89) | `saved-store/write!` and `read-store` carry the full reading and separate span sets. `lifecycle-click/rebuild` restores the fit. Its judge stays in the note. A fitted entry whose judgment is missing or unreadable refuses the file as `:fit-judgment` | `saved-store-test/saved-corners-and-reading-survive-a-second-jvm`, `a-bad-fit-judge-does-not-block-the-store-or-allow-typing`, `unreadable-fit-judgments-refuse-the-file-on-read-and-write`, `a-readable-disagreement-and-rejected-notes-survive` |
| `LifecycleClick.EntryOn.fitted` with its comparison, `recordFit`, `missing` (8bb263321b, V-LEAN-128) | `lifecycle-click` writes the fourth place (claude-78's C66). `saved-store` takes an entry of four places only, its comparison nil or a set that shares nothing with the note's THEN, and refuses others as `:fit-comparison`; it does not ask whether the row still wants those facts, because a later typing may narrow the goal. `click-ending/entry-text`, which the briefing also uses, tells the recorded omissions beside a "fits" only, apart from what a judge named. Not in the Lean: the wording, and the sentence that the statement is not put to a judge, which is worked out from what the hole owes after the move | `click-entry-test/fit-comparison-lines`, `negative-fits-do-not-announce-omissions`, `comparisons-are-historical-and-do-not-choose-a-move` (`comparisonIndependent` for the parts, and the next choice by running it), `three-clicks-start-with-a-partial-fit` (`firstFitRecorded`); `saved-store-test/fit-comparisons-round-trip-in-a-second-jvm`, `malformed-fit-comparisons-name-the-entry`, `comparison-precedes-the-narrowed-goal` |
| `LifecycleClick.answered` (by hash; the set comes from the caller) | `seat-requests/fits-request` names those patterns in the question | `seat-requests-test/answered-hashes-include-accepted-patterns` |
| `LifecycleFirstFit.judge_differs` | `seat-requests/fit-judge-request`, `seat-requests/adequacy-request` | `seat-requests-test/fitter-cannot-judge-even-with-a-claimed-name`: refused before a question exists |
| `LifecycleClick.canFill`, `LifecycleClick.assumed` at 1a1bc4ca06 (V-LEAN-91) | `seat-requests/work-request` takes the saved state and asks `lifecycle-click` both; the worker's and the judge's questions list the holes taken for granted | `seat-requests-test/work-only-on-an-eligible-typed-row`, `assumed-statements-follow-the-given-order` |
| `LifecycleTurn.HoleObservation` | `seat-requests/fill-observation`, all but the cost (below) | `seat-requests-test/exercise-fill-observations` |
| `LifecycleClick.fillClick`, `LifecycleClick.run_failed_fill` | the same observation with a cost, given to `lifecycle-click/apply` | the same test: 9/10 and filled, 1/10 and still typed; the cost is supplied by the test |
| `LifecycleClick.VerdictOn.fill` and `EntryOn.fill` with their assumptions, `wrongAssumptions` (1a1bc4ca06, V-LEAN-91) | `seat-requests/read-work-judgment`, `fill-verdict` hand on the judge's own list; `saved-store` refuses a fill without a list as `:fill-assumptions` and a seven-slot fill with a non-string statement as `:fill-statement`, with its trail position | `click-entry-test/wrong-assumptions-keep-the-judges-answer`, `saved-store-test/fills-require-an-explicit-vector-of-strings-on-read-and-write`, `saved-store-test/fills-require-a-text-statement-on-read-and-write`, `seat-requests-test/the-judges-list-is-carried-verbatim` |
| `LifecycleClick.VerdictOn.notDone`, `EntryOn.notDone`, `workerHistory` (5a84f8e2e8, V-LEAN-103) | `seat-requests/not-done-verdict` makes the answer from the question as sent, the worker's exact words and the job; `work-request` tells the next worker what was tried on this statement, and the judge is not told; `saved-store/saved-error` checks the entry as `:not-done`; `click-ending/page` gives the reason, the belief, and that an attempt follows an earlier one. A report handed in twice goes to the click, which refuses it itself (`seenReport`, 164c727567, P-A9-56). Outside the Lean: the job id as the receipt, which is new for every question | `click-entry-test/not-done-is-a-saved-report-even-without-a-cost`, `the-next-worker-sees-the-reason-and-the-judge-does-not`, `a-repeated-job-cannot-lower-belief-twice`, `a-refused-report-does-not-spend-the-receipt`, `a-receipt-belongs-to-the-worker`, `a-commit-repeated-on-one-statement-is-refused`, `a-job-repeated-within-one-click-and-an-interrupted-page-names-the-attempt`, `assumptions-come-from-the-sent-question-even-when-the-state-would-differ`, `a-new-accepted-statement-cuts-off-earlier-reasons`; `saved-store-test/not-done-entries-have-exactly-the-report-and-two-rational-beliefs` |
| `LifecycleFillCostLabel.fill`, `typing`, `typingEntry` (eafe84f68a, V-LEAN-152) | A saved fill and a saved typing carry no cost level: `seat-requests/fill-verdict` adds none, and `saved-store/saved-error` refuses the key, also as nil, as `:fill-observation` or `:typing-observation`. The review of a split carries the level of its own job on the assembly, every vote and every feasibility reading, or on none of them (`approval`, `acceptance`, 3335d493f1; claude-67's ruling of 15:02 UTC 1 January 2027; for the votes and the assembly only V-LEAN-152 and V-LEAN-153): the store refuses a mixture as `:mixed-split-cost-levels` and a bad level as `:invalid-split-cost-level`. An unmeasured fill is saved like any other (P-A9-52A) | `saved-store-test/saved-observations-refuse-cost-labels-including-nil`, `both-review-forms-round-trip-with-independent-built-costs`, `invalid-review-levels-refused-in-every-carrier`; `split-requests-test/an-unmeasured-review-omits-all-five-levels`; `seat-requests-test/exercise-fill-observations` |
| `LifecycleCostTable.Kind`, `Measurement`, `Receipt`; `WholeClick.measure`, `drive`, `TraceOn.wait`, `costIssue`, `persisted`; `WholeClickDelivered.Example.Measured`: `actualFirst`, `unknownDelivery`, `secondScores` (10cdf1a1fb, V-LEAN-149) | The receipts, the counts and the cut are `whole-click`'s (claude-78's C70B). The frame: `step-cost/mark` measures each step from the jobs that were sent for it, whole, partly known or unknown with the missing jobs in order; `click-entry/work!` saves the move and then ends the click `:unmeasured`; a return gets `[:whole :low]` because no job was sent; `costs-before.edn` holds the table the run check starts from; `saved-store/saved-error` refuses a save that carries `:current`. Delivery is read from the save, not from the ending. Outside the Lean: tokens, times, the two limits and the step's id. The learned weights (`LifecyclePreferenceTable.project`, 58c9dbb474) go from move to move in the same way. Both go from click to click: next two rows | `click-entry-test/a-pass-changes-the-weights-of-the-next-choice-in-the-same-click`, `measured-first-click-saves-only-the-mission`, `a-partially-measured-delivery-stops-after-saving`, `a-cut-saves-the-answered-step-only`, `a-cut-follows-the-write`, `only-a-return-has-a-wait-receipt`, `a-high-attempt-changes-the-next-hole-score`, `changing-the-first-receipt-breaks-replay`, `two-moves-never-save-the-current-table`; `step-cost-test` (all); `saved-store-test/a-mission-file-never-carries-current-counts` |
| `WholeClick.receiptsAt`, `costAt`, `machineAt` (the store and the costs), `LifecycleCostTable.once`, `firstReceipt`, `carry`; `WholeClickDelivered.Example.Measured.counted` (10cdf1a1fb, V-LEAN-149) | `cost-store`: one `costs.edn` per root, written after the mission's save through the store's own lock and atomic write. `cost-store/start!` adds, before layer 1 reads anything, every receipt of a saved step that is not in the table, in order of time; a file that is missing beside a saved receipt, unreadable or malformed stops the click as `:costs`. Outside the Lean: the file's place, the two proofs that a step was saved (its write note, or the mission on disk equal to the record's state), the order of two clicks at the same instant. Both starting files are written before layer 1 reads anything at the first start, so a missing file is always a lost one | `click-entry-test/counted-across-two-jvms` (high +1, medium unchanged, partial 1, unknown 0), `the-next-start-recovers-the-last-saved-checkpoint`, `a-return-recovers-from-its-intended-save` (against `whole/machine-at`), `cost-store-test/only-two-proofs-of-a-save`, `same-id-counts-by-its-first-receipt` |
| `LifecyclePreferenceTable.Book`, `initial`, `observe`, `closeClick`; `LifecycleGuardedPreference.recorded`, `counts`, `once`; `WholeClick.learnWait`, `learnAt`, `endingClass`, `preferenceAt`, `replayPreferences`, `machineAt`, `carriedPreferences` (58c9dbb474, V-LEAN-155, 155b, 167) | `cost-store`: one `preferences.edn` per root beside `costs.edn`, written after it. What a move, a wait and a click teach is worked out by `whole-click` and `learned-preferences` (claude-78). `cost-store/carry` has one order and one proof of a save for both tables; each table uses up a step's id for itself. `book-file-error` refuses a book whose counts do not follow from its history. Before the end of a click is written, `click-entry/close-preferences!` compares the book with `whole/preference-at` from `preferences-before.edn`; a difference ends the click `:refused :preferences`. Only an ending with a Lean record closes (delivered, returned, length reached, missing pattern, unmeasured, no mission). Outside the Lean: `close.edn`, written before the book so that a crash between them is recovered; the order of the two files; both files made at the first start. Limits: no page says yet what a click taught (P-A9-52C) | `click-entry-test/learned-weights-across-two-jvms` (score moved as `LifecyclePreferenceShift.scores` says), `the-next-start-recovers-the-last-saved-checkpoint` and `a-close-recovers-the-whole-machine-checkpoint` (against `whole/machine-at`), `every-saved-move-follows-the-mission-and-costs`, `an-interrupted-click-keeps-its-moves-but-does-not-close`, `a-failure-and-wait-are-guarded-on-disk`, `a-mismatched-book-replay-does-not-publish-a-close`; `cost-store-test/book-history-is-checked-against-the-counts`, `a-separate-close-is-carried-once` |
| `WholeClick.costAt`, `preferenceAt`, `LifecycleCostLearning.usedForChoice` (58c9dbb474), told on the pages | `click_ending/choice-cost-text`, `return-cost-text`, `taught-text`; `click_briefing/machine-learning-text`. Words only: they carry the click's own starting tables over its recorded moves and change no choice | `first-with-cost-reads-the-table-in-force`, `counted-partial-keeps-its-names`, `unknown-delivery-says-both`, `a-failed-attempt-moves-no-weight`, `a-return-without-a-wait-receipt-says-so` click_ending_test |
| `SplitEntry.ended`, `EntryOn.partRefuted`, `Refuted.Note`, `mark`, `recorded`, `refusedNote`; `PartRefutedClick.refusedReading` (6c69a2b116) | `saved-store/saved-error` checks the note's twelve keys, that the entry before it is a failed attempt, and that the splits it ends exist, were accepted and were made before it. A reading about another row is saved only as `:not-open`. The file keeps each split's earlier mission by reference; `saved-store/split-history` works out every mark again from the notes before that point, and refuses a mark that differs as `:split-ended`. No click asks for such a reading yet (P-A9-55) | `saved-store-test/historical-originals-use-only-the-marks-before-their-trail-length` (`Again.secondTable`, with shares worked out after the saved failed attempt; `Cases.nested`), `split-marks-must-match-the-accepted-notes`, `part-refutation-checks-the-carrying-note-and-preceding-attempt`, `a-reading-about-another-row-is-saved-as-not-open`, `a-note-cannot-end-a-division-made-after-it` |
| `LifecycleClick.FillReview`, `FillAudit`, `finalVerdict`, `validReview`, when `auditOf` gives a belief; `WholeClickSplitMoves.faultNote` (164c727567, V-LEAN-124) | The reading half only. `seat-requests/fill-verdict` gives every fill a nil review, so no click makes a review yet: the seats' questions wait for P-E6-2. `saved-store/fill-audit?` checks a saved fill with the click's own rule, by name `:fill-review`, and that a belief in the statement stands exactly beside a fault of the statement; its value is not worked out again from the file. `click-ending/fill-review-text`, `audit-text` tell both readings, whose words each are, and that the second counts alone; `click-briefing` counts reversed first readings; `seat-requests/fill-history-text` does not tell the next worker that a passed fill failed; `split-requests` offers the judge's words on a statement at fault as a text to cite | `saved-store-test/four-reviewed-results` (Lean values 1/10, 9/10, 2/11; 1/10, 1/2, 2/11; 9/10, 9/10, 18/19; 1/10, 9/10, 2/11), `malformed-fill-reviews-name-the-entry`, `an-argument-alone-and-a-refused-review`, `reviewed-fill-in-a-second-jvm`; `split-requests-test/a-statement-fault-supplies-the-judges-words` |
| `LifecycleClick.Fault`, `Diagnosis`, `finalVerdict`, `validReview` (164c727567, V-LEAN-124), the questions and their readers (P-A9-45) | `seat-requests/read-work-judgment` reads what the judge found at fault, and `fill-verdict` now passes it on, so the row above is out of date where it says every review is nil. `rebuttal-request`, `read-rebuttal`, `second-judge-request`, `read-second-judgment`, `fill-review`: the worker's one argument and the same judge's second reading of the same commit; no click sends these two yet (P-A9-46). The fault kept is the one of the reading that stands. A fault of the wrong form refuses the whole answer (P-E6-2 is not verified) | `diagnosis-examples-join-the-four-reviews`, `fault-note-uses-the-judges-words-and-own-receipt`, `malformed-fault-refuses-the-whole-reading`, `a-pass-on-review-replaces-the-earlier-fault`, `an-unusable-second-reading-leaves-the-first-standing` in seat_requests_test |
| `LifecycleClick.VerdictOn.withReading`, `failedAttempt`; `PartRefutedClick.report`, `diagnosis`, `response` (6c69a2b116), the question and its readers (P-A9-54) | `seat-requests/as-stated-judge-request` adds the question "can the part be done as it is stated?" to the work judge's request; `not-done-judge-request` asks one judge who is not the worker after a "not done"; `judge-answer` and `with-reading` build the reply. Only "cannot be done" beside a failed attempt becomes a reading. Outside the Lean, the frame's choices: when the question is asked; that an answer counts only if it came from the reading that stands (`:not-the-standing-reading`); that the reading's revision is the SHA-256 of the judge's note; that its author is the worker (the Lean asks only that author and judge differ, and its example names another). The five refusals of a reading are the click's. Limit: two readings whose notes have the same path and kind of evidence cannot be told apart. No click asks this yet (P-A9-55) | `judge-reading-of-the-lean-example`, `a-pass-gets-no-reading`, `the-final-value-decides`, `answers-other-than-cannot-leave-the-reply`, `after-not-done-another-judge-is-asked`, `an-answer-beside-a-reading-that-does-not-stand-is-not-used` in seat_requests_test |
| `SituatedPlanFuel.Decision`, `Record`, `Exit`, `exit`; `LifecycleRetype.Withdrawal`; `SituatedRetyping.byConvention` (761fc87acf), as words (P-A9-67A) | `fuel-steps/decision-lines`, `fuel-lines`, `largest-compared`, `withdrawal-lines`: text only. The best plan of an unfinished search is told as evidence, never as the choice; all leaders are named and none is drawn. The click's pages and the briefing call it (P-A9-67B, the next row). |
| `WholeClick.ClickInputOn.fuel`, `compared`, `MoveOn.comparison`, `withdrawal`, `convention`, `TraceOn.terminal`, `performed`, `drive`, `enoughRun`; `SituatedPlanFuel.exit`, `atHalf`, `atZero`, `completeChoice` (761fc87acf), at the entry (P-A9-67B) | `click-entry/provisional` holds the one number, 260, provisional (claude-67, 2 January 05:19 UTC); `:fuel` in the options replaces it; a number the layer refuses ends the click before any question. Each move has `comparison.edn`, the end has `trace.edn`, the ending keeps `:fuel` and `:plans-compared`; the run check is given the same number. A replacement statement is judged by a seat (P-A9-70, the next row). |
| `SituatedRetyping.withdrawal`, `write`, `byConvention`; `WholeClick.MoveOn.withdrawal`; `WholeClickRetype.whole`, `counted`, `facts` (761fc87acf), at the entry (P-A9-70) | `click-entry/ask-adequacy!` asks the typing judge, never the fitter, about the statement the record names, and gives the old statement and the words of the judge who found it at fault; `replacement-fit` takes the whole pattern from the ordered supply. The layer writes the row, the chance and the withdrawal. The Lean has two verdicts, adequate and inadequate: "cannot tell" ends the click with the save unchanged, as for an ordinary typing. `retype-*` in click_entry_test. |
| `LifecycleClick.finalVerdict`, `auditOf`, `validReview`, `seenFill`, `repeatFill`; `LifecycleSplit.repeatedRevision` (164c727567, 7a09dbc00b); `LifecycleCostTable.Receipt`, `WholeClick.measuredStep`, `savedLast` (10cdf1a1fb), in the click (P-A9-46) | `seat-jobs/fill!` offers the worker one argument after a mismatch and asks the first judge once more; `seat-requests/fill-review` gives the review the click saves. The four cases of `DiagnosisExamples` run as whole clicks and give the Lean's numbers from the saved file. Outside the Lean, the frame's choices: which questions are sent and when; none for a reading the click would refuse as a repeat; a second reading whose cost cannot be read is kept in the record and not used. Every job counts in the step's cost (`step-cost/fill-cost`). |
| `LifecycleCostTable.Measurement` (10cdf1a1fb, V-LEAN-149): `whole`, `incomplete`, `unknown`, taken from the frame as given | Outside the Lean, how the frame reads the number (P-A9-63): `seat-jobs/token-cost` compares a job with the one before it in its own seat's list of 20, read with `?agent=`. A list holding another seat's job is unread. Left out of "between" are a note carried inside a listed turn and a job that never began a turn; every other job without a count leaves the cost unknown | `seat-jobs-test/a-seat-idle-for-long-is-measured-from-its-own-list`, `a-list-with-another-seat-is-unread`, `jobs-without-usage-between-two-turns` |
| `LifecycleClick.VerdictOn.withReading`; `LifecycleSplit.Refuted.refusal`; `PartRefutedClick.threeClicks` (6c69a2b116), the question asked in a click (P-A9-55C) | `seat-jobs/fill!`: when the row is an open part of a standing split (`lifecycle-part-refuted/standing-split` of the save before the step), the work judge is asked beside its reading whether the part can be done; after a worker's "not done" that judge alone is asked. `click-entry/with-question` sends the answer beside the reading that stands. Outside the Lean, the frame's choices: when the question is asked (item 37); none for a report the click would refuse as a repeat; an answer whose job has no readable cost is not used; the revision is the SHA-256 of the judge's note, read only from an absolute path to a regular file | `click-entry-test/three-clicks-and-a-part-found-impossible`, `a-reading-the-click-refuses-moves-no-row`, `part-questions-that-attach-nothing`, `only-the-answer-beside-the-standing-reading-counts` |
| `OccasionRecord.due`, `reads`, `closeFrom`, `firstOpening`, `canClose`, `notOffered` (5e0da7e317, V-LEAN-172b), the recorder at each save (P-A9-68A) | `occasion-log/at-boundary` closes, then opens; `after-move` keeps the passing results whose occasion is not yet closed. One log is for one mission. Outside the Lean, the recorder's choices: a step whose occasion is open gets no second one; ids are the caller's prefix and the place in `due`, and a prefix that would reuse an id is refused; a step that is open and no longer due is returned by id and nothing is written for it. Called by nothing yet | `occasion-log-test` |
| `OccasionRecord.reads`, `witness`, `closeFrom`, `counts`, `Use` (5e0da7e317, V-LEAN-172b), kept by the click (P-A9-68B, 68C) | `click-entry/start-occasion!`, `prepare-occasion!` and `publish-occasion!` run the recorder at a click's start and after each saved move; `occasion-store` keeps one file per mission; `occasion-log/after-operator-answers` turns an operator's yes into help with use unknown; `click-briefing` tells the counts. Outside the Lean, the keeper's choices: what is written first and how it is recovered (`cost-store/start!`), help coverage always unknown, a step superseded when its row's text or statement changed, only the chosen mission recorded. No choice reads the record | `click-entry-test/click-occasions-fit-typing-and-fill`, `click-occasions-recover-only-a-saved-move`, `an-answer-after-length-restarts-the-same-typed-work`, `occasion-store-test`, `operator-answer-test/operator-help-is-written-only-after-the-save` |
| `PatternOffers.fromMove`, `offers`, `word`, `inUse`, `unanswered`, `requestAnswer`, `observe`, `unchanged`, `entryAt` (e47b2b3dc8, V-LEAN-183), at the entry (P-A9-71A, 71B) | `pattern-offers/from-move` reads the record from the move's own view and its two saves; `click-entry/write-offers!` writes `moves/<n>/offers.edn` after the mission is saved, for a fit move only; `click-ending` and `click-briefing` tell it. A pattern offered and not judged is never told as a miss. Outside the Lean, the frame's choices: the file leaves out the patterns not judged and `restore` works them out; a record the reader refuses, or a file that cannot be written, does not end the click. No choice reads the record. | `pattern-offers-test`; `fit-offers-match-the-moves-own-view-and-saves`, `observing-offers-keeps-the-saved-machine-files-byte-for-byte` and the other offers tests in `click-entry-test` |
| `LifecycleClick.omittedFault`, `effectiveReview`, `auditOf`, `suppliedReview`, `validReview`; `SelectionFeasibilityClicks.unusableNote` (c5c3bba5c1, V-LEAN-173), read from the save and told (P-A9-69) | `saved-store/fill-audit?` puts the left-out diagnosis back into the review and accepts the saved pair only when `lifecycle-click/omitted-fault` gives exactly that pair; without the key the same rule must give nil. `seat-requests/omitted-fault-text` is the one sentence for both pages, the next worker and the skim. The frame's judge's reader cannot send such a note today: it shares the seat and the receipt with the reading and refuses a blank receipt. |
| `LifecycleClick.FitQuestion`; `SituatedRetyping.stamp`, `fault`, `faultEpoch`, `asked` (761fc87acf), on disk (P-A9-66) | `saved_store` accepts what a fit request had asked only in the three places `stamp` writes, with `:fault` the latest statement fault of that row and text before the entry; no stamp is accepted and never filled in. The file writes each list of unjudged patterns once (`:questions`) and reads the same value back; that form is the store's own and not in the Lean. A save without stamps is written as before. |
| `LifecycleClick.EntryOn.operatorAnswer`, `answerFor`, `workerHistory` (9070fea54d, V-LEAN-112) | The entry is made by `lifecycle-click/answer` (claude-78's C53); `operator-answer/write!` calls it (next row). The frame: `saved-store/encode` and `decode` refuse a malformed one as `:operator-answer` with its place (a "no" that restores a row, a place not before its own); a blank receipt is refused too, which is the file's rule and not the Lean's. `seat-requests/work-request` gives the next worker the operator's exact words, in trail order with the failures; the work judge is not given them. `click-ending` and `click-briefing` tell the answer | `saved-store-test/operator-answers-round-trip-with-their-original-words`, `malformed-operator-answers-name-their-place`; `seat-requests-test/the-worker-reads-the-failure-then-the-operators-words`, `an-operator-handoff-does-not-invent-an-earlier-attempt`, `an-answer-about-another-hole-is-not-told-to-this-worker`; `click-entry-test/a-worker-is-told-the-operators-answer-after-a-return` (the retry starts past layer 1, which does not read answers yet) |
| `WholeClick.answerMachine`, `resetReads` (58c9dbb474, V-LEAN-167); `answerStore`, `noSaveAnswer`, `otherAnswer`, `repeatedAnswer`; `LifecycleClick.answer`, `answerTarget`, `afterNo`; `Answer.LastMove.afterLength`, `attemptAgain`, `Answer.answerOnce`, `noThenYes` (164c727567, V-LEAN-124) | `operator-answer/write!` takes the machine's root, reads the save, counts the saved steps of an interrupted click first (`cost-store/start!`; the frame's choice, not in the Lean), calls `whole-click/answer-machine` with the machine's costs and preferences, and writes one mission's file, patterns unchanged; a table that cannot be read refuses the answer by name; no save, not answerable and a newer save are each told. `click-briefing` shows what a yes would change, by calling the same pure function with the tables as last written, and never writes; without the tables it gives no figures and says why. Nothing in the closed set calls `write!`. A yes to a purpose return goes to `lifecycle-naming/answer-purpose` with the mission's own row of the field, which the caller gives; without the row it is refused and nothing is written (the frame's choice). | `operator-answer-test`, with `a-yes-uses-starting-or-learned-comparisons`, `a-saved-wait-is-carried-before-the-answer`, `previews-and-written-answers-agree-with-both-tables`; `an-answer-after-length-restarts-the-same-typed-work` click_entry_test; `no-caller-of-operator-answer` closed_set_test |
| `LifecycleClick.NamingJudgment`, `NamingProposal`, `WholeClickNaming.refusedOn`, `selfJudgment`, `Example.positive` (d05413fffe, V-LEAN-157) | `naming-requests/naming-request` asks one seat what benefit the mission's text states, `naming-judge-request` asks another only whether it does, `naming-proposal` joins the two into a judged, repeated or not-stated proposal. Sent by `seat-jobs/name!`, which `click-entry/click!` calls for a mission chosen for a name. Whether a judgment is accepted is the turn's (claude-78's C77). Outside the Lean: the cited words compared with their bytes; a benefit must be a code that was shown or words in the passage (ruling 33 (a)); a reply that arrived and is unusable gives no proposal (`:proposal nil`, the Lean's silence), and a job that gave no reply is a refusal that names the seat (item 39). |
| `WholeClickSkim.drive`, `skim` (one reply per question), `LifecycleClick.SkimReply` (f80f00d402, 27417f110c); `WholeClickNaming.asked`, `LifecycleClick.NamingProposal` (d05413fffe, V-LEAN-157) | `seat-jobs/skim!` and `name!` ask one seat, then a different one, each once, and hand back one reply or one proposal. A barred name, "none stated" or an unusable proposing reply goes to no judge. Outside the Lean: sending, deadlines and tokens. A skim reply that cannot be read is a refusal (claude-67, item 35 (b)); a naming reply that arrived and cannot be read is `:proposal nil`, and a job that failed or never answered is a refusal with no `:proposal` (item 39). `click-entry/click!` calls `skim!` (next row); it calls `name!` once for a mission chosen for a name | `seat-jobs-test/skim-keeps-the-judged-answer-even-for-another-hash`, `skim-keeps-the-first-exchange-when-the-judge-gives-no-reply`, `naming-judgments-join-before-the-record-is-compacted`, `naming-does-not-send-barred-none-or-unreadable-to-the-judge`, `naming-without-a-job-reply-is-not-an-unusable-proposal` |
| `WholeClickSkim.skipped`, `Asking`, `offer`, `next`, `drive`, `skim`, `handoff`, `worked`, `click` (f80f00d402, V-LEAN-145), `dispatch`, `checkpoint` (d05413fffe, V-LEAN-157) | `click-entry/click!` with `:reader` holds the loop: `click-dispatch/begin`, a question to two seats, `take-reading`, the save, the record `skim.edn`, and again on the new state; then `after-readings`. Before work it reads `skim.edn` back from disk and replays its replies with the same pure functions on the first input; a difference refuses the click. When a mission with no stated benefit wins the wide list the click ends there (the naming turn is P-A9-65). Outside the Lean: no `:reader` means no question; a silent seat or a cost not measured ends the click before work with the readings kept (claude-67, item 35 (b)); no limit on the number of questions | `click-entry-test/three-skims-handoff-yes-and-no` (`Example.Three.yesWorks`, `noWorks`), `a-refused-skim-uses-the-mission-for-this-click` (`Example.badHash`), `no-question-left-uses-the-ordinary-choice` (`noQuestion`), `cannot-tell-does-not-ask-a-mission-twice` (`onePerMission`), `a-changed-reply-on-disk-stops-the-skim-handoff`, `a-naming-handoff-keeps-the-reading-that-preceded-it` |
| `SelectionSkim.price`, `best`, `leaders`, `ranked` (27417f110c); `WholeClickNaming.origin`, `waiting` (d05413fffe) | `click-steps/skim-opening` prints them from skim.edn and the ordinary run; `click-ending/naming-text`; `click-briefing/questions-summary` | pages only (P-A9-51C). The one added value is `:origin` in skim.edn, from `saved-name/origin`, compared at the replay. `:if-yes` and `:if-no` are best scores, not chances |
| `WholeClickNaming.Turn` (`last`, `lengthEntry`, `closed`, `why`, `storeAt`), `oneReason`, `Example.namedClick`, `savedB`, `chargedNaming`, `second`; `WholeClickSkim.DispatchRecord`, `dispatch`, `checkpoint` (d05413fffe, V-LEAN-157) | `click-entry/click!` with `:reader`: a mission with no stated benefit that wins the wide list gets one naming question and the click then ends. The turn and the record are `click-dispatch`'s; before the save, `skim.edn` and `naming.edn` are read back from disk and given to `check-naming` with the first input. One mission is saved, its pattern list unchanged; neither table learns. Outside the Lean: a seat that never answers makes no turn and saves nothing for it (claude-67, item 39); the pages' words. | `named-click-saved-b-and-charged-naming`, `second-click-reads-the-saved-name`, `no-gain-has-one-ending`, `a-barred-name-is-not-sent-again`, `edited-naming-verdict-is-refused-before-the-save`, `named-b-keeps-the-other-mission-and-its-patterns` click_entry_test |
| `LifecycleClick.settled`, `NeedsExample.overlapOpen`, `overlapDone` (1a1bc4ca06, V-LEAN-91) | `click-entry/click!`; `click-ending/page` says when finished work is not counted yet, for which holes it waits, and when the hole counts as done | `click-entry-test/overlap-open-and-done-across-a-second-jvm` (two clicks; A9 starts at 3/5 so that it is chosen first), `a-failed-need-stops-the-click-before-the-row-that-waits-for-it` (`failedMenu`, 0fd1e0d027, V-LEAN-95), `a-hole-settled-by-another-row-is-not-credited-with-its-own-work`, `page-names-only-distinct-open-needs` |
| `SelectionMissionReading.priorQ`, `pendingQ` | `click-steps/steps`, steps 1 to 3 | `click-steps-test/lean-examples`: 3/5 and 5/7 |
| `SelectionMissionEvidence.singlePending` | `click-steps/steps`, step 2 says what supplied a report | `click-steps-test/typing-and-record-give-the-same-update` |
| `SelectionRunRecord.RunRecord` | `click-steps/steps`, `click-steps/page` | `click-steps-test/lean-examples`, `click-steps-test/endings`: the two example runs, and every ending has a page |
| `SelectionFeasibility.fromSave`, `chance`, `readings`, `nowhere` (82cecabe99, V-LEAN-107), as recorded | `click-steps/steps`, step 1 gives each shown mission's chance and the saved results behind it, and names the missions with a failed result that are not shown; step 4 names the fourth ending; step 6 says how the chance enters the score. Nothing is computed: a missing chance is said to be missing | `click-steps-test/saved-results-and-chances-stay-with-their-mission`, `history-is-in-saved-order-and-shortened-only-in-prose`, `no-chance-is-inferred-from-the-prior-or-the-score`, `the-failed-winner-is-still-named`, `the-fourth-ending-is-getting-nowhere` |
| `SituatedMove.Result`, `why` (4ee3e1a6fe, V-LEAN-100), `SituatedAllowedRecord`, `StepRecord` (fa6e3e043d), `SituatedMissionTrial.startsAt` | `plan-steps/steps` puts the plan of one saved move into words, layer 2 of the step-by-step page; the page is outside the Lean and copies its numbers. `click-entry/click!` writes it as `layer-2.txt` beside each move's decision, and under `last-choice/` for the choice a click ends on | `plan-steps-test/fresh-plans-scores`: `SituatedFitRow.Example.freshPlans`, the Lean's example; `score-columns-stay-together`: `GValid.sum_eq`; `tie-in-menu-order`; `return-names-the-waiting-hole` |
| `SituatedNextMove.handOver` (4ee3e1a6fe, V-LEAN-100), `LifecycleClick.trialOn` (82cecabe99, V-LEAN-107), `LifecycleFirstStep.obs`, `LifecycleHoleChoice.pref` (c4f17d0648, V-LEAN-72), `StepRecord` (fa6e3e043d) | `hole-steps/steps` puts the choice between doing the work and stopping into words, layer 3 of the step-by-step page, and gives no page when the plan did not hand over; the page is outside the Lean and copies its numbers. `click-entry/click!` writes it as `layer-3.txt` in the same places | `hole-steps-test/fresh-and-failed-scores`: `LifecycleClick.wins` and the failed attempt, G 2.0887, 2.9759 against stopping 2.8034; `scores-belong-to-the-move`: `GValid.sum_eq`; `tie-in-listed-order`; `weights-by-outcome`; `assumed-and-waiting`; `click-entry-test/every-choice-leaves-its-pages` |
| `SelectionRunRecord.Valid` | `click-entry/click!` checks layer 1's record before any seat is asked | `click-entry-test/an-altered-layer-1-record-stops-before-any-seat` |
| `WholeClick.plan`, `step`, `extend`, `drive`, `SituatedMove.decideMove`, one mission worked to an ending by the plan (70c5987089, V-LEAN-100); `WholeClick.plannedLength`, 4 | `click-entry/click!` takes each move from `whole-click/plan` over the full length, whatever the run's own limit, applies it with `step`, extends the patterns from the state before the move, checks decision and step again, then saves. At an ending it replays the run with `whole-click/check-trace` (`run-check.edn`). It does not call `drive`, because seats are asked and states saved between moves. The check cannot tell who gave a verdict | `click-entry-test/accepted-and-resumed-from-disk`, `the-run-limit-does-not-change-the-plan`, `the-supply-is-extended-from-the-pre-move-state`, `a-different-replayed-step-is-refused-before-saving`, `a-written-and-fitted-pattern-is-typed-from-disk` |
| `LifecycleClick.refusedTyping` | `click-entry/click!` | `click-entry-test/rejected-fit-is-named-next-time`: one rejected entry, the row still untyped |
| `WholeClick.Ending` (four), `WholeClick.bounded`, `WholeClick.closeStore` (70c5987089, V-LEAN-100), with `LifecycleClick.EntryOn.returned` at 82cecabe99 (V-LEAN-107) | `click-entry/click!`: `:delivered`, `:missing-pattern` with row and key, `:returned` with the causes of each open hole, `:length-reached`; every other ending is outside the Lean and says so or names the refusal. A return is saved by `whole-click/close-store` only after the run check holds, also when no move was made. Every return adds an entry, which says whether this click held an attempt's result | `click-entry-test/failed-fill-stops-with-moves-left`, `a-missing-full-pattern-ends-before-any-question` (absent, or with another THEN under the right name), `return-without-a-move-creates-the-first-file`, `a-click-without-a-move-says-so-and-is-saved-each-time`, `each-zero-move-return-is-published-with-the-refreshed-state`, `a-failed-run-check-never-saves-a-return`, `a-refused-return-write-keeps-the-checked-prefix` |
| `WholeClick.closeStore`, `TraceOn.lengthEntry`, `previousBare`, `LifecycleClick.oneLengthGrace` for a click that reaches its length (944b9ed128, V-LEAN-115) | `click-entry/save-ending!` appends the entry after a valid run check; `saved-store/length-ending?` checks its form and its last flag against the trail before it; `click-ending/length-ending-text` says from the entry whether it counts | `checked-last-move-saves-length-without-changing-the-plan` (`LastMove.firstRun`), `an-empty-length-counts-and-no-mission-is-chosen-next` (`emptyWrites`, 2/11), `the-written-pattern-gives-one-free-ending` (`oneInARow`), `length-endings-check-shape-and-the-previous-flag` | built | the store cannot check whether a statement was typed, a result held or work left: only the run shows that |
| `LifecycleSplit.limitWords`, `overLimitCount`, `pending`, `LifecycleClick.draftBatch`, `draftIds`, `newNames` (717bc2ca81, V-LEAN-140) | `click-entry/save-step!` keeps the layer's `limit-words` on the save before the move as `:limit-words` in that move's `record.edn`; `click-ending/limit-sentence` and `added-items-text` say them, `waiting-drafts-text` names each draft nobody has reviewed; `click-briefing` counts drafts refused for new items from the latest save; `saved-store/proposal-batch?` refuses a saved batch that repeats a draft's name or a part's id, and still reads one inside a rejection | `click-entry-test/budget-refusal-is-recorded-and-the-planner-asks-again` (`budgetRefusal`), `division-refusals-use-all-the-limits-at-the-move`, `pending-drafts-are-told-once-at-the-ending`; `click-briefing-test/draft-limit-counts-the-latest-save-once-and-counts-drafts`; `saved-store-test/saved-draft-batches-require-distinct-names-and-part-ids`; `split-requests-test/whole-click-lemma-through-the-readers` (891/950) | built | the Lean proves the batch rule for drafts a click wrote; for a file read from disk it is the store's own refusal |
| `WholeClick.Ending`, in words | `click-ending/page`, written as `ending.txt` beside `ending.edn`: the mission, each move's result from the trail entry it appended, the ending with each open hole's causes, ties in listed order and the location of judged or retained work; it scores and decides nothing. By claude-67's rulings of 21:24 and 21:25 UTC it says when a mission began without a list of conditions, and when a pattern was written and no work attempted | `click-entry-test/a-click-without-a-move-says-so`, `the-ending-page-tells-each-result-apart`, `a-return-page-names-each-open-hole-and-cause`, `a-fresh-mission-without-a-list-says-so-once`, `a-result-that-was-not-saved-is-not-called-saved`, `page-names-unmerged-work-and-its-closed-files`, `page-distinguishes-no-branch-from-unknown` |
| `LifecycleClick.EntryOn`, `Cause`, `delivered`, `WholeClick.Ending` (82cecabe99, V-LEAN-107), counted over several clicks | `click-briefing/page`: one page for Joe from the click directories a caller names, each click counted by its own saved changes; outside the Lean, and it scores nothing. `click-run` calls it; it has no place for a verdict yet | `click-briefing-test/only-new-fills`: the overlapping fills A9 and A1 over two clicks; `counts-and-judgments`; `missing-write-is-not-a-save`; `decisions-still-standing`; `a-tie-between-missions-is-named` |
| `BriefingAnswer.write`, `read`, `Review.replace`; `absent`, `unknown`, `replaced`, `unchanged` (20dd32b07b, V-LEAN-117) | `click-review/write!` keeps the operator's verdict and words as `review.edn` beside the click it is about, `read-review` reads it back, and `click-briefing/page` shows it or says there is none. Known clicks are the click directories whose decision chose a mission. **Nothing calls `write!`**: the command is Joe's to choose, and `closed-set-test/no-review-writers` refuses a caller in the closed set. The other places of `EnactmentHabit.Record` are not written (claude-67, item 32). No choice reads it, as the Lean says | `click-review-test/two-clicks`, `same-mission`, `unknown-click`, `absent-answer`, `unchanged` (the Lean's examples and theorems; layer 1's choice equal before and after), `mismatched-or-unreadable`; `click-briefing-test/verdicts-belong-to-clicks` |
| `SelectionFeasibilityClicks.afterFailure` (82cecabe99, V-LEAN-107), read once more after a run | `click-run/run!`: up to N clicks one after another, each by `click-entry/click!`, and one page for exactly those; `click-run/field-choice` lets layer 1 choose again on the saves as they now are, without a draw, for the page only. Outside the Lean: the run, its list `run.edn`, the rule that it ends when a click leaves the saves unchanged, and the page. Run only by hand on a scratch directory (`scripts/wm_run_clicks.clj`) | `click-run-test/the-last-failure-changes-the-next-choice`, `two-clicks-use-their-own-list-and-the-previous-save`, `unchanging-saves-stop-even-a-different-ending`, `checkpoint-precedes-each-click-and-the-last-reading-writes-nothing`, `a-click-that-died-before-its-decision-is-still-on-the-page` |
| `WholeClick.Example.failedRun` (mathlib4 c4f17d0648) | `click-entry/click!` | `click-entry-test/failed-fill-stops-with-moves-left`: fit, type, attempt, stop, belief 1/10. `a-click-without-a-move-says-so`: the next two clicks on the same store choose the mission again, make no move and leave its file's bytes unchanged |
| `LifecycleTurn.HoleObservation`, a fill without a cost | `seat-requests/fill-verdict`; the limits between levels are `step-cost/cost-level` with two provisional numbers in `click-entry/settings` | `click-entry-test/measured-level-boundaries`, `click-entry-test/unknown-delivery-keeps-the-commit-and-the-fill` |
| `LifecycleSplit.Proposal`, `Part` as drafted, `shares`, `Fitted` (proposer = fitter), `used` (1a1bc4ca06, V-LEAN-91) | `split-requests/split-draft-request` asks the fitter of the cited pattern and lists what the parts must deliver and the names already taken; `drafted-proposal` returns an unreviewed proposal with `lifecycle-split/shares`. It checks the reply's form only; `Valid` stays with `lifecycle-split/eligibility`. At dd80d94311 (V-LEAN-108) the draft also carries `:name` (asked of the drafter, blank refused), `:source` (`[:mission]` for each cited fact on this route), `:blueprints` (the ids given with the question) and an empty `:failures`. `seat-jobs/split-draft!` sends the question once and measures the job; an unknown cost does not withhold the draft. No click calls it. Not in the Lean: how a question reaches a seat and what it costs; the answer "no such division", returned with its words; the `blueprints/` patterns as reading. A row without an accepted statement is asked by `first-split-request`, next row | `split-requests-test/drafting-example-plan-before-and-after-review` (`Example.plan`, accepted once reviewed, shares 1/10 and 1/10), `nested-draft-reserves-the-first-splits-names` (`Nested.one`, `two`), `two-parts-of-one-name-reach-the-checker-and-are-refused`, `shares-and-needs-stay-in-draft-order`, `seat-jobs-test/draft-and-review-are-two-independent-questions`, `split-requests-test/only-citations-get-sources` |
| `LifecycleSplit.canAsk`, `askParent`, `fromList`, `sourceText`, `Fitted` (THEN covers the outstanding wants), `shares` (dd80d94311, V-LEAN-108) | `split-requests/first-split-request` asks a seat to divide a first hole that has no accepted statement, only when `lifecycle-split/can-ask?` holds; the parent comes from `from-list` only. It offers the texts that `source-text` can read, numbered; `read-first-split` finds the seat's quoted words in the text it names and measures them in UTF-8 bytes. Words that are absent or stand twice are refused by name. The draft has no judge, answers or verdict, so the checker does not take it yet. Only `seat-jobs/first-split!` calls it, and no click calls that. Not in the Lean: the question, quoting by words, and that a fact must be a nonblank string or one already listed | `split-requests-test/the-list-and-the-refusal-supply-the-first-draft` (`Refusal.refusalOnList`, `offeredDraft`), `only-an-askable-row-can-be-divided` (`missingList`), `passages-are-unique-and-measured-in-utf8`, `the-reader-keeps-the-list-even-when-the-parts-miss-a-fact`, `first-draft-refusals-retain-the-reply` |
| `LifecycleClick.reported`, `workerReady`; `LifecycleSplit.canAsk`, `askParent`, second case; `LifecycleClick.Valid.covers` (0ddd4f56ba, V-LEAN-114) | `split-requests/first-split-request` also asks about a typed hole on which a worker reported "not done": the parent is the row itself, with its statement and present belief, also when a judged list exists. `lifecycle-split/can-ask?` alone decides; the file counts no facts of its own there. The question shows the whole goal, marks what is already met, and offers the worker's reason as a text to cite; `first-fit-judge-request` shows the same statement. The questions for an untyped hole are unchanged | `split-requests-test/typed-parent-keeps-its-statement-and-belief`, shares 11/20 and 2/11; `worker-report-must-match-and-two-facts-must-be-owed`; `whole-goal-includes-the-fact-already-met`; `worker-reason-is-a-citable-text`; `untyped-questions-stay-byte-for-byte`; `click-entry-test/worker-report-opens-a-planned-split-and-the-draft-survives-the-save`, the planner choosing all four moves. Open missions that can be asked today: 0, there is no live save |
| `LifecycleClick.owed`, `inHandParts`, `coversKey` (ba95877c7f, V-LEAN-121); `apply` on `.askSplit` with `.noneFits` | `split-requests/first-split-request` keeps the fits in hand that leave something out (`:in-hand`) and what is still owed (`:owed`), and the question shows each: its pattern, its statement, what it would give and what it leaves out. They cannot be cited, because `sourceText` has no such source. `read-first-split` takes "no pattern fits the whole hole" as `[:none-fits ...]`. `click-entry/ask-adequacy!` takes the statement from `lifecycle-click/full-note`, so an incomplete note with the same key is passed over. Narrower than the Lean: the answer "none fits" is offered only when such a fit is in hand; the Lean takes it on any split question. Not in the Lean: the wording | `click-entry-test/three-clicks-start-with-a-partial-fit` (`firstFour`, `secondFour`, `third`, delivered with no typing judged), `the-complete-note-supplies-the-statement-for-a-shared-key`; `split-requests-test/the-fit-in-hand-shows-only-what-is-still-owed`, `a-held-fact-is-not-listed-as-left-out`. Open missions that can be asked today: 0 of 221, each fresh mission owes one fact |
| `LifecycleSplit.Proposal.fit`, `citedAt`, `splitFit`, `Fitted`; `LifecycleFirstFit.judge_differs` (dd80d94311, V-LEAN-108) | `split-requests/first-fit-judge-request` asks a seat that is not the drafter whether the pattern of a first draft fits, showing each cited passage with where it stands and the list THEN is taken to give; it does not show the parts. `judged-draft` adds the judge (from the job), the three answers and the verdict as said; a no goes to the checker, `lifecycle-split/eligibility`. Only `seat-jobs/first-split!` calls it, and no click calls that. Not in the Lean: the question, and the judge's words about this fit, which stay in the exchange because `Proposal` has no place for them | `split-requests-test/an-untyped-hole-through-both-judgments` (`offeredDraft`, accepted once reviewed), `what-the-fit-judge-said-goes-to-the-checker`, `the-fit-judge-sees-the-passages-and-the-list`, `a-fit-question-needs-an-independent-judge-and-readable-sources`, `a-judgment-belongs-to-one-draft-and-keeps-its-exchanges` |
| `LifecycleSplit.offeredDraft`, `draftFits`, `Fitted`; `LifecycleFirstFit.judge_differs` (dd80d94311, V-LEAN-108) | `seat-jobs/first-split!` sends the question of `first-split-request` once and then, only if a draft came back, the question of `first-fit-judge-request` once, to a different seat. A judge who is the drafter, or unnamed, is refused before anything is sent. "Does not fit" comes back as a proposal for the checker; the review of the assembly and the parts is the separate call `split-review!`. No click calls it. Not in the Lean: how a question reaches a seat, deadlines, and the cost, which is measured and withholds nothing when unknown | `seat-jobs-test/a-first-split-has-two-questions-before-the-separate-review` (accepted once reviewed), `a-negative-fit-is-an-answer`, `no-draft-means-no-judge`, `the-fit-judge-must-be-named-and-independent-before-posting`, `a-lost-or-refused-post-is-never-repeated` |
| `LifecycleSplit.approved`: `Proposal.review`, `Part.vote`, `Part.feasibility`, `patternName` (1a1bc4ca06, V-LEAN-91) | `split-requests/split-review-request`, `reviewed-proposal`: one judge, not the proposer, about the assembly and each part; a no is kept as a no. `seat-jobs/split-review!` sends the question once and measures the judge's job; an unknown cost gives the same judgment without a level, and the click ends after saving it. `click-entry/ask-split-review!` calls it for a waiting draft. Outside the Lean (claude-67's ruling on item 53, provisional): the judge is given the library's `blueprints/` patterns to read and names in words those the split fails; kept in `:blueprints` beside the proposal and as lines in the proposal's `:failures`, read by no verdict. `sourceText`, `citedAt` (dd80d94311, V-LEAN-108): the question shows each cited passage, cut in UTF-8 bytes from `lifecycle-split/source-text`, with where it stands; a source without a text or a span outside it is refused before a seat is asked; it lists the draft's own `:blueprints` | `split-requests-test/plan-passes-with-the-jobs-judge-and-the-supplied-cost` (`Example.plan`, accepted), `mixed-plan-and-votes-only` (`mixedPlan`, `votesOnly`), `inadequate-assembly-and-part-stay-separate`, `parts-must-match-exactly`, `blueprint-comments-leave-the-plan-and-approval-alone`, `the-judges-words-are-not-mission-bytes` (`Refusal.onWords`, `onMission`, `refusalOnList`), `each-passage-is-cut-from-its-own-utf8-bytes`, `review-reading-is-the-drafts-own-list`, `seat-jobs-test/split-review-measures-only-the-judge-at-both-limits`, `negative-split-answers-reach-the-checker`, `unknown-split-cost-keeps-the-whole-answer-and-its-refusal` |
| `LifecycleClick.Reply.proposals`, `Reply.review`, `draftBatch`, `reviewedName`, `pending` (6eb3288f90, V-LEAN-111) | `click-entry/ask-split!` sends the draft question and the question about its fit and hands the draft to the move unaltered, whatever was said of its fit; `click-entry/ask-split-review!` sends only the draft of that name in `lifecycle-split/pending`. The drafter is told the names already closed for the row. Outside the Lean: seats, questions, tokens; a drafter who sees no division ends the click with the words kept, until P-L23-40 is verified. The plan offers both moves since C51; 0 of 220 open missions could reach one, because none has a saved list | `click-entry-test/a-split-question-and-review-reach-the-move`, `a-negative-fit-is-still-a-draft`, `a-declined-division-has-no-verdict`, `a-question-names-only-the-divisions-closed-for-its-own-row`, `the-review-is-of-the-named-draft-among-several` |
| `LifecycleClick.Entry.proposals`, `SplitEntry`, the `Rejection` reasons of the two moves, `restoreCompleted` (6eb3288f90, V-LEAN-111), in words | `click-ending/page` and `click-briefing/page` tell a draft (never as approved), an accepted review from what it added to `:splits`, a refused one from its trail entry with what the judge said, and a hole done through its parts. The briefing counts holes divided and clicks that left a draft to review, and does not call those clicks "got nowhere". Outside the Lean: the words; a drafter who sees no division, is said to be unsaved; a saved review without a cost level is counted. Limit: seen with stand-in seats only | `click-entry-test/the-planner-asks-reviews-and-works-on-both-parts` (four clicks from `refusedOnList`, every move chosen by the planner, delivered), `a-refused-division-gives-its-reasons-once`, `no-rise-is-the-clicks-reason-not-the-judges`, `a-declined-division-is-told-in-the-drafters-words`, `an-unmeasured-review-is-not-called-work` |
| The split moves in the plan: `WholeClickSplitMoves.choices`, `SituatedNextMove`'s extra menu, `SituatedSplitRow`'s pieces, the provisional chance that a proposal is adequate (6eb3288f90, V-LEAN-111), in words | `plan-steps/steps` names the question and the review wherever a move is told, says what the 1/2 is and that it is provisional, and lists the parts as the open holes after an accepted review. Outside the Lean: the words. Gamma is still not in the record | `plan-steps-test/the-planner-names-the-question-and-the-review`, `a-question-and-an-ordinary-request-can-tie` (a tie the planner made), `a-review-leaves-the-two-parts-open`, `ordinary-pages-match-main-byte-for-byte` |
| Outside Lean, claude-67 item 16 | `seat-jobs/read-commit` and `fill!` keep the commit, branches, changed files, futon2 closed-set paths and merge status with the work exchange. `click-entry/click!` also keeps these on an ending without a verdict. Delivery still follows `LifecycleClick.apply` | `seat-jobs-test/branch-diff-and-ancestry-follow-the-common-repository`, `no-main-is-unknown-not-an-empty-diff`, `failed-location-checks-keep-the-commit-and-ask-the-judge` |
| `SituatedMove.ties` (70c5987089, V-LEAN-100); the count is claude-67's item 43 | `click-entry/click!` counts the moves taken whose plan was tied (`:plan-ties`) and whose choice of hole was tied (`:hole-ties`) in `ending.edn`; `click-ending/page` names each, taken in listed order | `click-entry-test/the-first-choice-counts-on-resume`, `the-hole-tie-is-counted-separately`, `tied-fits-name-both-patterns-in-order`, `tie-uses-the-listed-order` |
| `LifecycleClick.singleMiss`, `listedAsk`, `workerReady`, `fromList`, `spareNames`, `reservedNames`, `newNames`, `Valid.parts`, `Valid.covers` (717bc2ca81, V-LEAN-140), in the questions | `split-requests/first-split-request` and `split-draft-request` ask about a hole that owes one fact; a part with `:new` delivers its own statement as the new item, and the reader refuses none for the limit, so the layer's refusal is saved. The question gives the limit still left and whether the last part may have the whole goal, both read from `lifecycle-split`. The judges see a new item in words. Outside the Lean: the words, and `:new` itself. Left out: `Quoted.firstFour`, where the planner picks the order, which waits for Lean not yet released | `split-requests-test/one-open-condition-and-a-new-item`, `the-checker-refuses-two-new-items`, `only-a-dependent-last-step-may-repeat-the-goal`, `a-lemma-and-its-last-step`, `whole-click-lemma-through-the-readers` (delivered at 891/950) |
| `SituatedMove.lackingList`, `LifecycleClick.Cause.noJudgedList` (6eb3288f90, V-LEAN-111) | The cause is worked out by `plan-move/why` (claude-78's C52). The frame: `click-ending/return-text` and `plan-steps/steps` say that a pattern was refused for leaving something out and that a split needs a current judged list. As in the Lean, the refusal may be about an older text; the pages do not say so | `plan-steps-test/return-says-that-a-split-needs-a-list`: a return the planner made, in the words of both pages |
| `LifecycleSplit.Refuted.Note`, `refusal`, `recorded`, `LifecycleClick.EntryOn.partRefuted`, `SplitEntry.active`, `endedRestored` (6c69a2b116, V-LEAN-154b), in words | `click-ending/part-refuted-text` tells the saved note: the judge, the division that ended, each part that stayed or left, the needs that changed, or why the reading was refused. `click-ending/split-results` and `plan-steps` no longer show an ended division as standing. `click-briefing` counts the parts found impossible and the readings refused | `part-refuted-pages-test/three-clicks-then-a-hand-back`, `each-refusal-in-words-and-no-row-changed`, `part-return-turns-the-need-on-u-to-a`, `nested-lower-division-ends-outer-stands` |

**Stated in the Lean, not yet carried:**
- a page for the first move, the plan and the choice of a hole;
- choosing the next move by the plan (entry 13), and learning beyond the saved beliefs; `over-budget` is never produced, because no budget is stated.
