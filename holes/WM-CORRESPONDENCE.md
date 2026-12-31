# War Machine: Lean to Clojure, declaration by declaration

One row per Lean declaration the build implements (`WM-BOARD.md`, section 3). Each coordinator keeps their own section current at every merge: layer 1 is claude-77's, layers 2 and 3 on a mission and the whole click are claude-78's, the frame around a click is claude-79's.

## Layer 1 (claude-77)

Code: futon2 main with P-L1-29 (`17f13f9ce`); Lean read at mathlib4 `82cecabe99`. 358 rows. Clojure namespaces are under `futon2.aif.wm`. No line numbers, because they go stale. The whole click, including missions that name no benefit (`WholeClickUnnamed`), is in claude-78's section.

- **Verified by:** the last verification that covered the declaration's present text or, where a newer text is still being verified, the last one that passed.
- **State:** *built* means merged to main with a test. **None is wired:** a live click refuses at layer 1.
- **Test:** the words after the name say what it compares.
  - *Lean value*: a value the Lean proves for one of its examples; real numbers are compared as decimals.
  - *Lean refusal*: a refusal or ending the Lean states.
  - *record check*: a stored record is checked again, or altered and rejected.
  - *law on fixtures* or *on live inputs*: a Lean theorem tried on a few cases, which does not prove it for the code.
  - *hand-worked value*: worked out from the definition, not proved in the Lean.
- **Where the rows come from:** 308 are carried over from the table of 30 December, 50 are new or rewritten, 30 of them for the feasibility chance (31 December). A script checked that every declaration, function and test named here exists; it does not check meaning. For 182 of the carried rows a named test has been edited since. I have not re-read those tests one by one, so their words in the Test column date from 30 December.
- **Replaced:** `revise`, `reason`, `dispose`, `Account`, `Disposition` and `linkedCandidates` of `SelectionBenefitRequired` have no function any more; `WholeClickUnnamed.entry` and `dispose` took their place.
- **Differs from the Lean by ruling:** the budget test, see `SelectionLumped.run`.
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
| `entry` | V-LEAN-33 | `mission-menu/entry` | `mission-menu-test/unrealised-benefits`, Lean value | built | for missions that name a benefit; unnamed ones follow `WholeClickUnnamed.entry` |
| `reason` | V-LEAN-33 | `mission-menu/entry` | `mission-menu-test/unrealised-benefits`, Lean value | built | for missions that name a benefit; unnamed ones follow `WholeClickUnnamed.entry` |
| `names` | V-LEAN-33 | `mission-menu/benefit-names` | `mission-menu-test/unrealised-benefits`, Lean value | built |  |
| `held` | V-LEAN-33 | `mission-menu/held?` | `mission-menu-test/unrealised-benefits`, Lean value<br>`mission-inputs-test/closed-is-not-delivered`, hand-worked value | built |  |
| `unrealisedMembers` | V-LEAN-53 | `mission-menu/unrealised-members` | `mission-menu-test/unrealised-benefits`, Lean value | built |  |
| `dispose` | V-LEAN-33 | `mission-menu/dispose` | `mission-menu-test/unrealised-benefits`, Lean value<br>`mission-inputs-test/dispositions`, hand-worked value | built | for missions that name a benefit; unnamed ones follow `WholeClickUnnamed.entry` |
| `tag` | V-LEAN-33 | `mission-menu/tag` | `mission-menu-test/unrealised-benefits`, Lean value | built |  |
| `tally` | V-LEAN-33 | `mission-menu/tally` | `mission-menu-test/one-disposition-per-id`, law on fixtures | built | the run records the seven summands (`mission-menu/counts`), not the sum |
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
| `Order` | V-LEAN-38 | `mission-survivors/next` | `mission-survivors-test/orders-and-gates`, hand-worked value | built |  |
| `next` | V-LEAN-38 | `mission-survivors/next` | `mission-survivors-test/orders-and-gates`, hand-worked value | built |  |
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
| `compare` | V-LEAN-39 | `mission-expanded-record/compare` | `mission-expanded-record-test/accepted`, Lean value<br>`mission-expanded-record-test/reached-stages`, hand-worked value | built |  |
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
| `dispose` | V-LEAN-41 | `mission-run-record/dispose` | `mission-run-record-test/first-and-second`, Lean value | built | for missions that name a benefit; a field with unnamed ones follows `WholeClickUnnamed` |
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
| `run` | V-LEAN-41 | `mission-run-record/run` | `mission-run-record-test/first-and-second`, Lean value<br>`mission-run-record-test/publication`, Lean value<br>`mission-run-record-test/decoder`, Lean value<br>`mission-run-record-test/stop-before-budget`, Lean value | built | for missions that name a benefit; a field with unnamed ones follows `WholeClickUnnamed` |
| `obs` | V-LEAN-59 | `mission-run-record/obs` | `mission-run-record-test/first-and-second`, Lean value | built |  |
| `ignored` | V-LEAN-59 | `mission-run-record/ignored` | `mission-run-record-test/decoder`, Lean value | built |  |
| `failure` | V-LEAN-59 | `mission-run-record/failure` | `mission-run-record-test/decoder`, Lean value<br>`mission-run-record-test/unpicked-and-ignored`, hand-worked value | built |  |
| `code` | V-LEAN-41 | `mission-run-record/code`<br>`mission-menu/code` | `mission-run-record-test/first-and-second`, Lean value | built |  |
| `cs` | V-LEAN-41 | `mission-menu/rows` | `mission-run-record-test/first-and-second`, Lean value | built |  |
| `pol` | V-LEAN-41 | `mission-menu/compile-policy` | `mission-run-record-test/first-and-second`, Lean value | built |  |
| `menu` | V-LEAN-102 | `mission-menu/build`<br>`mission-choice/menu-inputs` | `mission-run-record-test/first-and-second`, Lean value | built | for missions that name a benefit; a field with unnamed ones follows `WholeClickUnnamed` |
| `input` | V-LEAN-41 | `mission-run-record/decoded-inputs`<br>`mission-expanded-record/full-menu` | `mission-run-record-test/first-and-second`, Lean value | built |  |
| `stop` | V-LEAN-41 | `mission-run-record/stop` | `mission-run-record-test/stop-before-budget`, Lean value | built |  |
| `stopped` | V-LEAN-41 | `mission-run-record/stopped` | `mission-run-record-test/stop-before-budget`, Lean value | built |  |
| `finish` | V-LEAN-41 | `mission-run-record/finish` | `mission-run-record-test/first-and-second`, Lean value | built |  |
| `numbered` | V-LEAN-74 | `mission-run-record/numbered` | `mission-inputs-test/relations-and-rank`, hand-worked value<br>`whole-click-test/renumbered`, Lean value | built | keyed by mission id, not by number |
| `missingTarget` (theorem) | V-LEAN-74 | `mission-run-record/numbered` | `mission-inputs-test/relations-and-rank`, law on fixtures | built | a target with no mission |
| `ending` (theorem) | V-LEAN-74 | `mission-run-record/numbered` | `whole-click-test/renumbered`, law on fixtures | built |  |
| `sameEnding` (theorem) | V-LEAN-74 | `mission-run-record/numbered` | `whole-click-test/renumbered`, law on fixtures | built |  |
| `reordered` (theorem) | V-LEAN-74 | `mission-run-record/numbered` | `whole-click-test/renumbered`, law on fixtures | built | one permuted roster |
| `Valid` | V-LEAN-41 | `mission-run-record/check` | `mission-run-record-test/validity`, record check | built |  |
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
| `channel` | V-LEAN-107 | `selection-feasibility/channel` | `selection-feasibility-test/exact-belief`, Lean value | built |  |
| `belief` | V-LEAN-107 | `selection-feasibility/belief` | `selection-feasibility-test/exact-belief`, Lean value | built |  |
| `chance` | V-LEAN-107 | `selection-feasibility/chance` | `selection-feasibility-test/exact-belief`, Lean value | built | a useful part counts as fully as all of it; fresh 2/3, one failure 2/11, two 2/83 |
| `order` (theorem) | V-LEAN-107 | `selection-feasibility/belief` | `selection-feasibility-test/exact-belief`, law on fixtures | built |  |
| `nowhere` | V-LEAN-107 | `selection-feasibility/nowhere` | `selection-feasibility-test/weight-comparisons`, hand-worked value | built | 0.3, provisional; the record gives the weights at which two comparisons turn |
| `preference` | V-LEAN-107 | `selection-feasibility/preference` | `selection-feasibility-test/score-table`, Lean value | built | weights 11, 7, 1, 0.3, 3 |
| `stop` | V-LEAN-107 | `mission-record/stop-score` | `selection-feasibility-test/score-table`, Lean value | built | log(223/30) |
| `failedAny` (theorem) | V-LEAN-107 | `mission-classes/evaluate` | `selection-feasibility-test/score-table`, law on fixtures<br>`selection-feasibility-test/failed-alone`, law on fixtures | built |  |

### `SelectionFeasibilityTrail.lean`

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Attempt` | V-LEAN-107 | `selection-feasibility/observation` | `selection-feasibility-test/first-key-and-distinct-reports`, hand-worked value | built | row and work revision; or row, worker and receipt |
| `observation` | V-LEAN-107 | `selection-feasibility/observation` | `selection-feasibility-test/first-result-only`, hand-worked value<br>`selection-feasibility-test/malformed-trail`, hand-worked value | built | an entry the Lean type cannot hold is refused by reason, mission and place |
| `scan` | V-LEAN-107 | `selection-feasibility/scan` | `selection-feasibility-test/first-result-only`, hand-worked value<br>`selection-feasibility-test/first-key-and-distinct-reports`, hand-worked value | built | the first result of a key counts |
| `readings` | V-LEAN-107 | `selection-feasibility/readings` | `selection-feasibility-test/first-result-only`, hand-worked value | built |  |
| `read` | V-LEAN-107 | `selection-feasibility/belief` | `selection-feasibility-test/exact-belief`, Lean value | built | no function of its own |
| `fromSave` | V-LEAN-107 | `selection-feasibility/from-save` | `selection-feasibility-test/first-result-only`, Lean value<br>`selection-feasibility-test/next-choice`, Lean value | built |  |
| `silent`, `returned`, `duplicate` (theorem) | V-LEAN-107 | `selection-feasibility/scan` | `selection-feasibility-test/first-result-only`, law on fixtures | built |  |

### `SelectionFeasibility.lean` and `SelectionFeasibilityClicks.lean`, examples (V-LEAN-107)

- `failedAgain`, `reportAgain`: `next-click-after-result` whole_click_test; the only mission, after one failure: the next click stops.
- `Clicks.first`, `failedFirst`, `afterFailure`, `afterOperator`: `next-choice` selection_feasibility_test; the peer is chosen.
- `Clicks.OpenRow.histories`, `values`, `again`: `operator-left` selection_feasibility_test and `open-row` whole_click_test; 2/3, 18/19, 2/3, 2/11, then stop.
- The rows of `WholeClickDelivered` and `WholeClickUnnamed`, which now carry the chance, are in claude-78's section and still cite the older text.

## Layers 2 and 3 on a mission, and the whole click (claude-78)

Code: futon2 main `5112d4af0`, and its line numbers. The Lean commit is in each heading. State of every row below: **verified** in Lean and **built** in Clojure; **none is wired** to a live entry.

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
| `facts`:148 | `lifecycle_first_fit/facts` 35 | `held-sources` lifecycle_click_test:670<br>`previous-menu` lifecycle_click_test:706, names it |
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

### `LifecycleClick.lean` at mathlib4 `82cecabe99` (V-LEAN-106, V-LEAN-107)

| Lean | Clojure | Checked by |
|---|---|---|
| `Action`:52 | `lifecycle_click/actions` 376 | `saved-and-actions` lifecycle_click_test:62<br>`agrees` lifecycle_click_test:79<br>`mixed-priors` lifecycle_click_test:97, calls it |
| `FitReply`:70 | `lifecycle_click/fit-reply?` 206 | `denied-and-cautious` lifecycle_click_test:723, names it |
| `FitReply.read`:80 | `lifecycle_click/read-fit-reply` 213 | `denied-and-cautious` lifecycle_click_test:723, calls it |
| `FitReply.fits`:87 | `lifecycle_click/fit-yes` 202 | `run-two` lifecycle_click_test:167<br>`supplied-fact-agreement` lifecycle_click_test:198<br>`written-fit` lifecycle_click_test:258, calls it |
| `FitReply.yes`:90 (theorem) |  | `denied-and-cautious` lifecycle_click_test:723, names it |
| `VerdictOn`:103 | `lifecycle_click/verdict?` 678 | `malformed-fit-replies` lifecycle_click_test:795, calls it |
| `citation`:121 | `lifecycle_click/citation` 197 | `same-write` lifecycle_click_test:218<br>`note-alias` lifecycle_click_test:353, names it |
| `note`:148 | `lifecycle_click/note` 238 | `note-alias` lifecycle_click_test:353<br>`stored-verdict-and-judgment` lifecycle_click_test:781, names it |
| `sameFacts`:163 (theorem) | `lifecycle_click/note` 238 | `note-alias` lifecycle_click_test:353, names it |
| `key`:172 | `lifecycle_click/citation` 197<br>`lifecycle_click/listed-pattern?` 301 | `typing-conditions` lifecycle_click_test:415<br>`invalid-omission` lifecycle_click_test:1061, names it |
| `Answer`:179 | `lifecycle_click/describe` 707 | `rejection-answers` lifecycle_click_test:320, names it |
| `JudgedList`:197 | `lifecycle_click/judged-list?` 40 | `usable-and-read-list` lifecycle_click_test:1220<br>`issue-order` lifecycle_click_test:1241, names it |
| `JudgedList.goals`:209 | `lifecycle_click/goals` 30 | `usable-and-read-list` lifecycle_click_test:1220, calls it |
| `JudgedList.issue`:212 | `lifecycle_click/list-issue` 45 | `issue-order` lifecycle_click_test:1241, names it |
| `JudgedList.enough`:222 (theorem) |  | `usable-and-read-list` lifecycle_click_test:1220, names it |
| `EntryOn`:237 | `lifecycle_click/apply` 827 | `held-sources` lifecycle_click_test:670, calls it |
| `SavedOn`:307 | `lifecycle_click/resume` 89 | `saved-and-actions` lifecycle_click_test:62<br>`run-two` lifecycle_click_test:167, calls it |
| `appendReturn`:321 | `lifecycle_click/append-return` 24 | `return-readers` lifecycle_click_test:1290<br>`one-reading` lifecycle_click_test:1584, calls it |
| `Verdict`:324 | `lifecycle_click/verdict?` 678 | `malformed-fit-replies` lifecycle_click_test:795, calls it |
| `Saved`:326 | `lifecycle_click/resume` 89<br>`lifecycle_click/check` 892 | `saved-and-actions` lifecycle_click_test:62, names it |
| `typingRead`:330 | `lifecycle_click/typing-read` 223 | `narrow-typing` lifecycle_click_test:968, calls it |
| `contradictionRead`:334 (theorem) |  | `narrow-typing` lifecycle_click_test:968, names it |
| `judgments`:340 | `lifecycle_click/judgments` 479 | `same-write` lifecycle_click_test:218, calls it |
| `typingBelief`:349 | `lifecycle_click/typing-belief` 484 | `run-two` lifecycle_click_test:167<br>`delivered-second` lifecycle_click_test:614, calls it |
| `oneReading`:358 (theorem) | `lifecycle_click/typing-belief` 484 | `one-reading` lifecycle_click_test:1584, names it |
| `typingOrder`:390 (theorem) | `lifecycle_click/typing-belief` 484 | `typing-order` lifecycle_click_test:1561, names it |
| `freshFor`:401 | `lifecycle_click/fresh-for` 58 |  |
| `fresh`:405 | `lifecycle_click/fresh` 67 | `supplied-fact-agreement` lifecycle_click_test:198, calls it |
| `freshGoal`:407 (theorem) | `lifecycle_click/fresh` 67 | `supplied-fact-agreement` lifecycle_click_test:198, names it |
| `reanchor`:415 | `lifecycle_click/reanchor` 72 | `reanchor-fields` lifecycle_click_test:1434<br>`refresh-facts` lifecycle_click_test:1479, calls it |
| `refresh`:420 | `lifecycle_click/refresh` 82 | `reanchor-fields` lifecycle_click_test:1434<br>`refresh-fields` lifecycle_click_test:1461<br>`refresh-facts` lifecycle_click_test:1479, calls it |
| `reanchorSame`:423 (theorem) | `lifecycle_click/reanchor` 72 | `reanchor-fields` lifecycle_click_test:1434, names it |
| `reanchorTyped`:427 (theorem) | `lifecycle_click/reanchor` 72 | `reanchor-fields` lifecycle_click_test:1434, names it |
| `reanchorChanged`:430 (theorem) | `lifecycle_click/reanchor` 72 | `reanchor-fields` lifecycle_click_test:1434, names it |
| `reanchorFields`:434 (theorem) | `lifecycle_click/reanchor` 72 | `reanchor-fields` lifecycle_click_test:1434, names it |
| `refreshSame`:441 (theorem) | `lifecycle_click/refresh` 82 | `refresh-fields` lifecycle_click_test:1461, names it |
| `refreshIdem`:449 (theorem) | `lifecycle_click/refresh` 82 | `refresh-fields` lifecycle_click_test:1461, names it |
| `resumeOn`:465 | `lifecycle_click/resume` 89 | `saved-and-actions` lifecycle_click_test:62<br>`run-two` lifecycle_click_test:167, calls it |
| `resume`:475 | `lifecycle_click/resume` 89 | `saved-and-actions` lifecycle_click_test:62, names it |
| `settled`:479 | `lifecycle_click/settled?` 115 | `rejected-not-done` lifecycle_click_test:1354, names it |
| `delivered`:484 | `lifecycle_click/delivered` 120 | `preserves-due` lifecycle_click_test:1174, names it |
| `finish`:488 | `lifecycle_click/finish` 106 | `finish-and-report` lifecycle_click_test:645, names it |
| `missing`:492 | `lifecycle_click/missing` 789 | `stored-verdict-and-judgment` lifecycle_click_test:781, names it |
| `partFacts`:495 | `lifecycle_click/part-facts` 795 | `extra-cases` lifecycle_click_test:1015<br>`part-given-and-covers-read` lifecycle_click_test:1044, calls it |
| `oneValue`:500 (theorem) |  | `part-given-and-covers-read` lifecycle_click_test:1044, names it |
| `coversRead`:507 (theorem) |  | `part-given-and-covers-read` lifecycle_click_test:1044, names it |
| `partGiven`:512 (theorem) | `lifecycle_click/part-facts` 795 | `part-given-and-covers-read` lifecycle_click_test:1044, names it |
| `sources`:521 (theorem) | `lifecycle_click/sources` 127 | `held-sources` lifecycle_click_test:670, names it |
| `agrees`:529 (theorem) | `lifecycle_click/delivered` 120 | `agrees` lifecycle_click_test:79<br>`finish-and-report` lifecycle_click_test:645<br>`held-sources` lifecycle_click_test:670, names it |
| `resumeOpen`:547 (theorem) |  | `usable-and-read-list` lifecycle_click_test:1220, names it |
| `met`:561 | `lifecycle_first_fit/credit` 16 | `least-credit` lifecycle_click_test:838, calls it |
| `filledDone`:564 (theorem) | `lifecycle_click/settled?` 115 | `covered` lifecycle_click_test:583, calls it |
| `prior`:579 | `lifecycle_click/prior` 385 | `saved-and-actions` lifecycle_click_test:62, names it |
| `refreshCredit`:632 (theorem) |  | `refresh-facts` lifecycle_click_test:1479, names it |
| `refreshFacts`:657 (theorem) | `lifecycle_click/finish` 106 | `refresh-facts` lifecycle_click_test:1479, names it |
| `refreshSettled`:678 (theorem) | `lifecycle_click/settled?` 115 | `refresh-facts` lifecycle_click_test:1479, names it |
| `refreshDelivered`:694 (theorem) | `lifecycle_click/delivered` 120 | `refresh-facts` lifecycle_click_test:1479, names it |
| `refreshMet`:699 (theorem) |  | `refresh-facts` lifecycle_click_test:1479, names it |
| `refreshPrior`:703 (theorem) | `lifecycle_click/prior` 385 | `refresh-facts` lifecycle_click_test:1479, names it |
| `direct`:713 | `lifecycle_click/direct` 393 | `saved-and-actions` lifecycle_click_test:62<br>`mixed-priors` lifecycle_click_test:97<br>`needs-example` lifecycle_click_test:882, names it |
| `wins`:719 | `lifecycle_click/wins` 425 | `covered` lifecycle_click_test:583, names it |
| `half`:723 (theorem) | `lifecycle_click/direct` 393 | `saved-and-actions` lifecycle_click_test:62, names it |
| `beats`:739 | `lifecycle_click/beats` 447 | `assume-when` lifecycle_click_test:1113<br>`comparison` lifecycle_click_test:1138, calls it |
| `assumed`:741 | `lifecycle_click/assumed` 166 | `assume-when` lifecycle_click_test:1113, names it |
| `waitingNeed`:750 | `lifecycle_click/waiting-needs` 175 |  |
| `waits`:754 | `lifecycle_click/waiting-needs` 175 | `order-conflict-and-untyped-a1` lifecycle_click_test:823, names it |
| `canFill`:757 | `lifecycle_click/can-fill?` 184 | `saved-and-actions` lifecycle_click_test:62, names it |
| `refreshAssumed`:761 (theorem) | `lifecycle_click/assumed` 166 | `refresh-facts` lifecycle_click_test:1479, names it |
| `needsWrite`:859 | `lifecycle_click/needs-write?` 262 | `written-fit` lifecycle_click_test:258, calls it |
| `listedPattern`:934 | `lifecycle_click/listed-pattern?` 301 |  |
| `answered`:938 | `lifecycle_click/answered` 292 | `stored-verdict-and-judgment` lifecycle_click_test:781, names it |
| `askable`:944 | `lifecycle_click/askable?` 308 | `answered-and-renamed` lifecycle_click_test:303<br>`rejection-answers` lifecycle_click_test:320<br>`invalid-fit-judge` lifecycle_click_test:438, calls it |
| `fitsInHand`:958 | `lifecycle_click/fits-in-hand` 343 | `offers-and-new-text` lifecycle_click_test:237<br>`same-eligibility` lifecycle_click_test:370<br>`bad-note-in-trail` lifecycle_click_test:460, calls it |
| `sameEligibility`:970 (theorem) | `lifecycle_click/rebuild` 251 | `same-eligibility` lifecycle_click_test:370, names it |
| `menu`:1031 | `lifecycle_click/menu` 358 | `mixed-priors` lifecycle_click_test:97<br>`held-sources` lifecycle_click_test:670<br>`narrow-typing` lifecycle_click_test:968, names it |
| `actions`:1037 | `lifecycle_click/actions` 376 | `saved-and-actions` lifecycle_click_test:62, names it |
| `refreshAttempts`:1039 (theorem) | `lifecycle_click/refresh` 82 | `refresh-facts` lifecycle_click_test:1479, names it |
| `offers`:1109 (theorem) | `lifecycle_click/actions` 376 | `offers-and-new-text` lifecycle_click_test:237, names it |
| `noWork`:1122 (theorem) | `lifecycle_click/actions` 376 | `held-sources` lifecycle_click_test:670, names it |
| `filledIdle`:1131 (theorem) |  | `least-credit` lifecycle_click_test:838, names it |
| `Work`:1141 | `lifecycle_click/actions` 376 | `saved-and-actions` lifecycle_click_test:62<br>`agrees` lifecycle_click_test:79<br>`mixed-priors` lifecycle_click_test:97, calls it |
| `idle`:1142 | `lifecycle_click/actions` 376 | `saved-and-actions` lifecycle_click_test:62, names it |
| `channel`:1144 | `lifecycle_click/channel` 399 |  |
| `forecast`:1148 | `lifecycle_click/forecast` 408 | `saved-and-actions` lifecycle_click_test:62<br>`mixed-priors` lifecycle_click_test:97, calls it |
| `trialOn`:1151 | `lifecycle_click/trial-on` 419 |  |
| `trial`:1163 | `lifecycle_click/trial` 456 | `decision-and-check` lifecycle_click_test:637, names it |
| `G`:1166 | `lifecycle_click/choose` 463 | `run-failed-fill` lifecycle_click_test:485<br>`zero-score` lifecycle_click_test:660, names it |
| `directG`:1168 (theorem) | `lifecycle_click/trial` 456 | `mixed-priors` lifecycle_click_test:97, names it |
| `sameScore`:1195 (theorem) |  | `offers-and-new-text` lifecycle_click_test:237, names it |
| `fitScore`:1200 (theorem) |  | `offers-and-new-text` lifecycle_click_test:237, names it |
| `tiedTyping`:1205 (theorem) |  | `two-fits` lifecycle_click_test:282, names it |
| `minimum`:1210 (theorem) | `lifecycle_click/choose` 463 | `mixed-priors` lifecycle_click_test:97, names it |
| `best`:1215 | `lifecycle_click/choose` 463 | `saved-and-actions` lifecycle_click_test:62<br>`agrees` lifecycle_click_test:79<br>`mixed-priors` lifecycle_click_test:97, calls it |
| `decision`:1217 | `lifecycle_click/choose` 463 | `narrow-typing` lifecycle_click_test:968, names it |
| `choose`:1221 | `lifecycle_click/choose` 463 | `decision-and-check` lifecycle_click_test:637, names it |
| `previous`:1251 (theorem) | `lifecycle_click/answered` 292 | `offers-and-new-text` lifecycle_click_test:237<br>`previous-menu` lifecycle_click_test:706, names it |
| `selected`:1285 (theorem) | `lifecycle_click/choose` 463 | `saved-and-actions` lifecycle_click_test:62<br>`agrees` lifecycle_click_test:79<br>`mixed-priors` lifecycle_click_test:97, calls it |
| `chooses`:1310 (theorem) | `lifecycle_click/choose` 463 | `saved-and-actions` lifecycle_click_test:62<br>`agrees` lifecycle_click_test:79<br>`mixed-priors` lifecycle_click_test:97, calls it |
| `update`:1317 | `lifecycle_click/update` 521 | `run-failed-fill` lifecycle_click_test:485, calls it |
| `marginal`:1322 (theorem) | `lifecycle_click/update` 521 | `run-failed-fill` lifecycle_click_test:485, calls it |
| `belief`:1335 | `lifecycle_click/belief` 551 | `stable-work` lifecycle_split_test:504<br>`stalled-sibling` lifecycle_split_test:878, names it |
| `complete`:1338 | `lifecycle_click/complete?` 556 | `settled-part` lifecycle_split_test:735, names it |
| `parentNow`:1341 | `lifecycle_click/parent-now` 566 | `settled-part` lifecycle_split_test:735, names it |
| `back`:1346 | `lifecycle_click/back` 574 | `routed-and-restored-needs` lifecycle_split_test:946, calls it |
| `canRejoin`:1353 | `lifecycle_click/can-rejoin?` 584 | `rejoin-only-complete-dependencies` lifecycle_split_test:1090, names it |
| `joined`:1358 | `lifecycle_click/joined` 591 | `rejoin-only-complete-dependencies` lifecycle_split_test:1090, names it |
| `absent`:1362 | `lifecycle_click/absent?` 602 | `all-built-still-away` lifecycle_split_test:858, names it |
| `restored`:1366 | `lifecycle_click/restored` 607 | `settled-part` lifecycle_split_test:735<br>`rejoin-only-complete-dependencies` lifecycle_split_test:1090, names it |
| `repeatedRevision`:1374 | `lifecycle_click/repeated-revision?` 616 |  |
| `restoreCompleted`:1381 | `lifecycle_click/restore-completed` 631 | `all-built-still-away` lifecycle_split_test:858, names it |
| `writeFill`:1435 | `lifecycle_click/write-fill` 639 |  |
| `usable`:1439 | `lifecycle_click/usable?` 741 |  |
| `additions`:1443 | `lifecycle_click/additions` 752 | `written-fit` lifecycle_click_test:258, calls it |
| `proposed`:1448 | `lifecycle_click/additions` 752 | `written-fit` lifecycle_click_test:258, calls it |
| `rendered`:1453 | `lifecycle_click/describe` 707 | `invalid-judge-and-batch` lifecycle_click_test:765, names it |
| `supplied`:1457 | `lifecycle_click/describe` 707 | `blocked-second` lifecycle_click_test:514, calls it |
| `describe`:1460 | `lifecycle_click/describe` 707 | `rejection-answers` lifecycle_click_test:320, names it |
| `keys`:1469 | `lifecycle_click/usable?` 741<br>`lifecycle_click/next` 871 | `written-fit` lifecycle_click_test:258, calls it |
| `recordFit`:1471 | `lifecycle_click/record-fit` 757 | `rejection-answers` lifecycle_click_test:320, names it |
| `heldFit`:1483 | `lifecycle_click/held-fit?` 777 | `separate-judges` lifecycle_click_test:394<br>`bad-note-in-trail` lifecycle_click_test:460, calls it |
| `apply`:1532 | `lifecycle_click/apply` 827 | `rejection-answers` lifecycle_click_test:320<br>`held-sources` lifecycle_click_test:670<br>`needs-example` lifecycle_click_test:882, names it |
| `returnPrefix`:1648 (theorem) | `lifecycle_click/append-return` 24 | `return-readers` lifecycle_click_test:1290, names it |
| `workerHistory`:1662 | `lifecycle_click/worker-history` 500 | `worker-history` lifecycle_click_test:1393, names it |
| `unanswered`:1674 (theorem) | `lifecycle_click/usable?` 741 | `wrote-not-done` lifecycle_click_test:1335, names it |
| `historyWithoutReports`:1678 (theorem) | `lifecycle_click/worker-history` 500 | `worker-history` lifecycle_click_test:1393, names it |
| `wroteNotDone`:1698 (theorem) | `lifecycle_click/apply` 827 | `wrote-not-done` lifecycle_click_test:1335, names it |
| `rejectedNotDone`:1707 (theorem) | `lifecycle_click/apply` 827 | `rejected-not-done` lifecycle_click_test:1354, names it |
| `sameFailure`:1722 (theorem) | `lifecycle_click/apply` 827 | `wrote-not-done` lifecycle_click_test:1335, names it |
| `notDoneFacts`:1848 (theorem) | `lifecycle_click/finish` 106 | `not-done-offers` lifecycle_click_test:1418, names it |
| `notDoneOffers`:1860 (theorem) | `lifecycle_click/offer` 348 | `not-done-offers` lifecycle_click_test:1418, names it |
| `wrongAssumptions`:1943 (theorem) |  | `needs-example` lifecycle_click_test:882<br>`wrong-assumptions` lifecycle_click_test:942, names it |
| `applyTypingWith`:1950 (theorem) |  | `narrow-typing` lifecycle_click_test:968, names it |
| `acceptedCovers`:1974 (theorem) |  | `part-given-and-covers-read` lifecycle_click_test:1044, names it |
| `typingFacts`:1983 (theorem) |  | `extra-cases` lifecycle_click_test:1015, names it |
| `invalidOmission`:2005 (theorem) |  | `invalid-omission` lifecycle_click_test:1061, names it |
| `applyTyping`:2016 (theorem) | `lifecycle_click/apply` 827 | `held-sources` lifecycle_click_test:670, calls it |
| `sameWrite`:2028 (theorem) |  | `same-write` lifecycle_click_test:218, names it |
| `refusedTyping`:2043 (theorem) | `lifecycle_click/apply` 827 | `two-fits` lifecycle_click_test:282, names it |
| `refusedFitAgain`:2052 (theorem) |  | `answered-and-renamed` lifecycle_click_test:303, names it |
| `refusedName`:2059 (theorem) |  | `answered-and-renamed` lifecycle_click_test:303, names it |
| `acceptedFit`:2075 (theorem) |  | `retained-fit` lifecycle_click_test:533, names it |
| `invalidJudge`:2081 (theorem) |  | `invalid-fit-judge` lifecycle_click_test:438<br>`invalid-judge-and-batch` lifecycle_click_test:765, names it |
| `listedAgain`:2092 (theorem) |  | `rejection-answers` lifecycle_click_test:320, names it |
| `invalidSaved`:2097 (theorem) |  | `denied-and-cautious` lifecycle_click_test:723, names it |
| `noRetyping`:2147 (theorem) |  | `two-fits` lifecycle_click_test:282, names it |
| `denied`:2165 (theorem) |  | `denied-and-cautious` lifecycle_click_test:723, names it |
| `inHand_iff`:2188 (theorem) |  | `retained-fit` lifecycle_click_test:533, names it |
| `collision`:2248 (theorem) |  | `blocked-second` lifecycle_click_test:514<br>`two-rows-retained-fit` lifecycle_click_test:545, names it |
| `answeredAfter`:2270 (theorem) |  | `answered-and-renamed` lifecycle_click_test:303, names it |
| `batchAnswered`:2296 (theorem) |  | `answered-and-renamed` lifecycle_click_test:303, names it |
| `goalStable`:2318 (theorem) |  | `changed-goal` lifecycle_click_test:1087<br>`preserves-due` lifecycle_click_test:1174, names it |
| `click`:2368 | `lifecycle_click/click` 882 | `separate-judges` lifecycle_click_test:394, names it |
| `next`:2370 | `lifecycle_click/next` 871 | `least-credit` lifecycle_click_test:838<br>`wrote-not-done` lifecycle_click_test:1335, names it |
| `writes`:2373 (theorem) |  | `written-fit` lifecycle_click_test:258, names it |
| `noRestoredFit`:2381 (theorem) |  | `written-fit` lifecycle_click_test:258, names it |
| `nextFit`:2421 (theorem) |  | `written-fit` lifecycle_click_test:258, names it |
| `afterInadequate`:2441 (theorem) |  | `two-fits` lifecycle_click_test:282, names it |
| `clickPattern`:2450 (theorem) | `lifecycle_click/click` 882 | `same-write` lifecycle_click_test:218, names it |
| `clickKeeps`:2482 (theorem) | `lifecycle_click/click` 882 | `supplied-fact-agreement` lifecycle_click_test:198, names it |
| `holdsAfterTyping`:2519 (theorem) |  | `extra-cases` lifecycle_click_test:1015, names it |
| `dueIff`:2572 (theorem) |  | `preserves-due` lifecycle_click_test:1174, names it |
| `preservesDue`:2582 (theorem) |  | `preserves-due` lifecycle_click_test:1174, names it |
| `deliveredDue`:2667 (theorem) |  | `preserves-due` lifecycle_click_test:1174, names it |
| `click_total`:2674 (theorem) | `lifecycle_click/click` 882 | `run-two` lifecycle_click_test:167, calls it |
| `two`:2843 (theorem) |  | `held-sources` lifecycle_click_test:670<br>`words-work` lifecycle_click_test:750<br>`refresh-fields` lifecycle_click_test:1461, names it |
| `eligible`:2930 (theorem) |  | `invalid-omission` lifecycle_click_test:1061, names it |
| `newText`:2947 (theorem) |  | `offers-and-new-text` lifecycle_click_test:237, names it |
| `priorRefusal`:2975 (theorem) | `lifecycle_click/typing-belief` 484 | `prior-refusal` lifecycle_click_test:1531, names it |
| `refusedOnNewText`:2984 (theorem) | `lifecycle_click/typing-belief` 484 | `prior-refusal` lifecycle_click_test:1531, names it |
| `returnsToText`:2993 (theorem) | `lifecycle_click/typing-belief` 484 | `prior-refusal` lifecycle_click_test:1531, names it |
| `resetQuestion`:3003 (theorem) | `lifecycle_click/askable?` 308 | `reset-refusal-and-question` lifecycle_click_test:1504, names it |
| `resetRefusal`:3013 (theorem) |  | `reset-refusal-and-question` lifecycle_click_test:1504, names it |
| `oldFitExcluded`:3033 (theorem) | `lifecycle_click/eligible-row` 317 | `reset-refusal-and-question` lifecycle_click_test:1504, names it |
| `freshFitting`:3047 (theorem) |  | `run-two` lifecycle_click_test:167, names it |
| `fillClick`:3055 (theorem) | `lifecycle_click/apply` 827 | `written-fit` lifecycle_click_test:258<br>`two-fits` lifecycle_click_test:282<br>`answered-and-renamed` lifecycle_click_test:303, calls it |
| `fittedOne`:3068 (theorem) |  | `run-two` lifecycle_click_test:167, names it |
| `deniedThen`:3090 (theorem) |  | `denied-and-cautious` lifecycle_click_test:723, names it |
| `typedChoice`:3114 (theorem) |  | `run-two` lifecycle_click_test:167, names it |
| `noteAlias`:3128 (theorem) |  | `note-alias` lifecycle_click_test:353, names it |
| `predicateMatters`:3144 (theorem) |  | `typing-conditions` lifecycle_click_test:415, names it |
| `separateJudges`:3152 (theorem) |  | `separate-judges` lifecycle_click_test:394, names it |
| `selfJudged`:3180 (theorem) |  | `typing-conditions` lifecycle_click_test:415, names it |
| `run_two`:3200 (theorem) |  | `run-two` lifecycle_click_test:167, names it |
| `writtenFit`:3264 (theorem) |  | `written-fit` lifecycle_click_test:258, names it |
| `twoFits`:3316 (theorem) |  | `two-fits` lifecycle_click_test:282, names it |
| `anotherGoal`:3383 (theorem) |  | `blocked-second` lifecycle_click_test:514, names it |
| `unnamed_run`:3430 (theorem) |  | `run-two` lifecycle_click_test:167, names it |
| `wrong_hole`:3437 (theorem) |  | `wrong-hole` lifecycle_click_test:501, names it |
| `sharedGoal`:3445 (theorem) |  | `blocked-second` lifecycle_click_test:514, names it |
| `blockedSecond`:3462 (theorem) |  | `blocked-second` lifecycle_click_test:514, names it |
| `withoutNeeds`:3873 (theorem) |  | `without-needs` lifecycle_click_test:868, names it |
| `sameTrial`:3904 (theorem) | `lifecycle_click/trial` 456 | `supplied-fact-agreement` lifecycle_click_test:198, names it |
| `assumeWhen`:4125 (theorem) | `lifecycle_click/assumed` 166 | `assume-when` lifecycle_click_test:1113, names it |
| `matchingAnswer`:4142 (theorem) |  | `needs-example` lifecycle_click_test:882, names it |
| `sameRefusal`:4153 (theorem) |  | `narrow-typing` lifecycle_click_test:968, names it |
| `omittedAgrees`:4175 (theorem) |  | `narrow-typing` lifecycle_click_test:968, names it |
| `oneEligible`:4204 (theorem) |  | `supplied-fact-agreement` lifecycle_click_test:198, names it |
| `agreement`:4498 (theorem) |  | `supplied-fact-agreement` lifecycle_click_test:198, names it |
| `resume_run`:4550 (theorem) |  | `run-two` lifecycle_click_test:167, names it |

- Example declarations cited by a test: 28 of 53.
- **The fault of the earlier commit is closed** (item 56): an "adequate" answer to a pattern that leaves out something the hole still owes counts as inadequate and the goal stays whole. Tests `preserves-due` and `extra-cases`.
- **Not built:** `narrow`, the partial statement kept as a candidate part. It waits for the split as a move of the click.
- **Judged lists:** no open mission has one yet, and nothing supplies one.
- **Not done:** the click does not notice one report handed in twice; it lowers the belief again (test `wrote-not-done`). The caller refuses the repeat (claude-79's section).
- **Text and typing chance:** `typing-belief` counts a judgment only for the text the row now stands on (C42, on main). The next move changes on 0 of 220 open missions.
- **Returns:** every returning click saves an entry that says whether that click held an attempt's result (C43, on main). Nothing reads it until layer 1's branch is merged.
- No row (103; abbreviations, fixtures, proof steps, and theorems no test cites): `ViewOn`, `View`, `MoveFor`, `FitReply.doesNot`, `FitReply.cautious`, `Citation`, `FitNote`, `spansFor`, `spanFacts`, `Rejection`, `QuotedCondition`, `ListIssue`, `Cause`, `ReturnReasons`, `Part`, `SplitSource`, `Proposal`, `SplitEntry`, `Entry`, `leavesOut`, `freshOpen`, `released`, `refreshFields`, `refreshTyped`, `mappedExists`, `refreshCanFill`, `waitsOld`, `sameWaiting`, `blocked`, `unavailableNeed`, `laterNeed`, `mutualNeeds`, `narrowAfterAdequate`, `narrowAfterRefusal`, `maySplit`, `noSplitAtStart`, `singleHistory`, `noSinglePart`, `refused`, `single`, `only`, `oneComparison`, `offer`, `freshMenu`, `scoreOn`, `choose_eq`, `ready`, `sameActions`, `unchanged`, `applySplits`, `applyPrefix`, `indexKept`, `resumeTrail`, `refuseRevision`, `beliefCredit`, `beliefFacts`, `answeredPersists`, `afterFit`, `inHand`, `lastFit`, `beforeOtherFill`, `fitKeeps`, `clickTyping`, `fillKeeps`, `due`, `done_stays`, `retryG`, `clampBelief`, `attemptChance`, `attemptScore`, `monotoneWin`, `Wins`, `state`, `fillChoice`, `evidence`, `passage`, `patternOn`, `pattern`, `catalogue`, `seen`, `proposal`, `judge`, `askChoice`, `fitReply`, `fitted`, `first`, `second`, `badFitJudges`, `alternative`, `enlarged`, `retry`, `noneAnswer`, `supply`, `altReply`, `altNote`, `both`, `alternate`, `altTyping`, `twoRows`, `onlyStop`, `oneView`, `oneProposal`, `narrow`.

### Ruling 29 B: after a failed fill a click stops, at mathlib4 `c4f17d0648` (V-LEAN-72)

Only what that commit itself changes. In these rows the Lean file is named, since the commit touches seven.

| Lean | Clojure | Checked by |
|---|---|---|
| `LifecycleHoleAttemptModel.passWeight`:20 | `lifecycle_provisional_settings/preference-weights` 110 | `verdict-and-cost-orders` lifecycle_provisional_settings_test:74, checks it without naming it |
| `LifecycleHoleAttemptModel.failedWeight`:21 | `lifecycle_provisional_settings/preference-weights` 110 | `verdict-and-cost-orders` lifecycle_provisional_settings_test:74, checks it without naming it |
| `LifecycleHoleAttemptModel.expensiveFactor`:22 | `lifecycle_provisional_settings/preference-weights` 110 | `verdict-and-cost-orders` lifecycle_provisional_settings_test:74, checks it without naming it |
| `LifecycleHoleAttemptModel.provisionalPreference`:24 | `lifecycle_provisional_settings/preference-weights` 110 | `verdict-and-cost-orders` lifecycle_provisional_settings_test:74, names it |
| `LifecycleHoleAttemptModel.positive`:33 (theorem) | `lifecycle_provisional_settings/preference-weights` 110 | `verdict-and-cost-orders` lifecycle_provisional_settings_test:74, names it |
| `LifecycleHoleAttemptModel.verdictOrder`:37 (theorem) | `lifecycle_provisional_settings/preference-weights` 110 | `verdict-and-cost-orders` lifecycle_provisional_settings_test:74, names it |
| `LifecycleHoleAttemptModel.costOrder`:42 (theorem) | `lifecycle_provisional_settings/preference-weights` 110 | `verdict-and-cost-orders` lifecycle_provisional_settings_test:74, names it |
| `LifecycleHoleAttemptModel.crossTie`:48 (theorem) | `lifecycle_provisional_settings/preference-weights` 110 | `verdict-and-cost-orders` lifecycle_provisional_settings_test:74, names it |
| `LifecycleHoleChoice.pref`:25 | `lifecycle_provisional_settings/preference` 119 | `verdict-and-cost-orders` lifecycle_provisional_settings_test:74, checks it without naming it |
| `LifecycleHoleChoice.totalWeight`:27 (theorem) | `lifecycle_provisional_settings/preference-weights` 110 | `verdict-and-cost-orders` lifecycle_provisional_settings_test:74, names it |
| `LifecycleHoleChoice.prefSum`:38 (theorem) | `lifecycle_provisional_settings/preference` 119 | `verdict-and-cost-orders` lifecycle_provisional_settings_test:74, names it |
| `LifecycleHoleChoice.prefPos`:43 (theorem) | `lifecycle_provisional_settings/preference` 119 | `verdict-and-cost-orders` lifecycle_provisional_settings_test:74, names it |
| `LifecycleHoleChoice.atZero`:154 (theorem) | `lifecycle_hole_choice/risk` 62 | `direct-risk-at-zero` lifecycle_hole_choice_test:159, names it |
| `LifecycleFirstStep.typeG`:97 | `lifecycle_first_step/decide` 137 | `scores-and-selection` lifecycle_first_step_test:21, checks it without naming it |
| `LifecycleFirstStep.stopG`:98 | `lifecycle_first_step/decide` 137 | `scores-and-selection` lifecycle_first_step_test:21, checks it without naming it |
| `LifecycleFirstStep.scores`:106 (theorem) | `lifecycle_first_step/decide` 137 | `scores-and-selection` lifecycle_first_step_test:21, names it |
| `LifecycleClick.retryScore`:658 (theorem) | `lifecycle_click/choose` 463 | `mixed-priors` lifecycle_click_test:97<br>`run-failed-fill` lifecycle_click_test:485, names it |
| `LifecycleClick.retryOrder`:678 (theorem) | `lifecycle_click/choose` 463 | `run-failed-fill` lifecycle_click_test:485, names it |
| `LifecycleClick.zeroScore`:693 (theorem) | `lifecycle_click/choose` 463 | `zero-score` lifecycle_click_test:660, names it |
| `LifecycleClick.zeroOrder`:718 (theorem) | `lifecycle_click/choose` 463 | `zero-score` lifecycle_click_test:660, names it |
| `LifecycleClick.freshWins`:755 (theorem) | `lifecycle_click/choose` 463 | `mixed-priors` lifecycle_click_test:97, names it |
| `LifecycleClick.run_failed_fill`:1048 (theorem) | `lifecycle_click/choose` 463 | `run-failed-fill` lifecycle_click_test:485, names it |
| `LifecycleSplit.Example.afterMismatch`:779 (theorem) | `lifecycle_click/choose` 463 | `stable-work` lifecycle_split_test:504, names it |
| `LifecycleNestedSplit.Nested.oldFirst`:315 (theorem) | `lifecycle_split/work` 436 | `nested-readings` lifecycle_split_test:574, names it |
| `WholeClick.Example.failedRun`:533 (theorem) | `click_entry/click!` 488 | `failed-fill-stops-with-moves-left` click_entry_test:532, names it |

- The three weights (4, 1/2, 1/2) are provisional, with no source for the values.

### `LifecycleSplit.lean` at mathlib4 `1ecc53eb72` (V-LEAN-87, V-LEAN-91, V-LEAN-105)

| Lean | Clojure | Checked by |
|---|---|---|
| `Part.posterior`:25 | `lifecycle_split/posterior` 96 | `feasibility-controls-posterior` lifecycle_split_test:274, names it |
| `cut`:31 | `lifecycle_split/cut` 101 | `exact-shares` lifecycle_split_test:54, names it |
| `ratios`:33 | `lifecycle_split/ratios` 106 | `exact-shares` lifecycle_split_test:54, names it |
| `shares`:39 | `lifecycle_split/shares` 133<br>`lifecycle_split/exact-root` 114 | `exact-shares` lifecycle_split_test:54<br>`mixed-and-rise` lifecycle_split_test:287<br>`stable-work` lifecycle_split_test:504, names it |
| `shares_product`:59 (theorem) | `lifecycle_split/shares` 133 | `exact-shares` lifecycle_split_test:54, names it |
| `shares_inside`:70 (theorem) | `lifecycle_split/shares` 133 | `exact-shares` lifecycle_split_test:54, names it |
| `shares_equal`:100 (theorem) | `lifecycle_split/shares` 133 | `exact-shares` lifecycle_split_test:54, names it |
| `before`:105 | `lifecycle_split/before` 149 | `mixed-and-rise` lifecycle_split_test:287, names it |
| `after`:106 | `lifecycle_split/after` 155 | `stable-work` lifecycle_split_test:504, names it |
| `child`:111 | `lifecycle_split/child` 370 | `history` lifecycle_split_test:447, names it |
| `BuiltOK`:118 | `lifecycle_split/built-failures` 301 | `refused-builds` lifecycle_split_test:810, names it |
| `route`:124 | `lifecycle_split/route` 380 | `routed-and-restored-needs` lifecycle_split_test:946, calls it |
| `replace`:128 | `lifecycle_split/install` 390 |  |
| `goals`:131 | `lifecycle_split/install` 390 | `valid-conditions` lifecycle_split_test:361, names it |
| `install`:134 | `lifecycle_split/install` 390 |  |
| `Entry`:137 | `lifecycle_split/split` 401 | `malformed` lifecycle_split_test:412, names it |
| `mentioned`:144 | `lifecycle_split/mentioned` 158 | `history` lifecycle_split_test:447<br>`mentioned-answers` lifecycle_split_test:466<br>`mentioned-assumptions` lifecycle_split_test:907, names it |
| `used`:182 | `lifecycle_split/used` 182 | `history` lifecycle_split_test:447<br>`mentioned-answers` lifecycle_split_test:466<br>`revision-precedence` lifecycle_split_test:1060, names it |
| `ancestor`:186 | `lifecycle_split/ancestor?` 191 | `history` lifecycle_split_test:447, names it |
| `Fitted`:192 | `lifecycle_split/fitted-failures` 284 | `refused-fits` lifecycle_split_test:116<br>`restated-fit` lifecycle_split_test:136, names it |
| `Valid`:200 | `lifecycle_split/part-failures` 210<br>`lifecycle_split/eligibility` 324 | `refused-fits` lifecycle_split_test:116<br>`mixed-and-rise` lifecycle_split_test:287<br>`valid-conditions` lifecycle_split_test:361, names it |
| `observedBy`:224 | `lifecycle_split/observed-by` 224 | `refused-votes` lifecycle_split_test:221<br>`refused-readings` lifecycle_split_test:253, names it |
| `voteOK`:231 | `lifecycle_split/vote-failures` 234 | `refused-votes` lifecycle_split_test:221, names it |
| `approved`:236 | `lifecycle_split/approved?` 277<br>`lifecycle_split/approval-failures` 265<br>`lifecycle_split/feasibility-failures` 246 | `refusals` lifecycle_split_test:197<br>`refused-votes` lifecycle_split_test:221<br>`refused-readings` lifecycle_split_test:253, names it |
| `accepts`:242 | `lifecycle_split/accepts?` 365 | `accepted-plan` lifecycle_split_test:78<br>`refused-votes` lifecycle_split_test:221<br>`mixed-and-rise` lifecycle_split_test:287, calls it |
| `split`:245 | `lifecycle_split/split` 401 | `restated-fit` lifecycle_split_test:136<br>`one-negative-reading` lifecycle_split_test:325<br>`stalled-sibling` lifecycle_split_test:878, names it |
| `joinedPart`:268 (theorem) | `lifecycle_click/joined` 591 | `rejoin-only-complete-dependencies` lifecycle_split_test:1090, names it |
| `work`:365 | `lifecycle_split/work` 436 | `rows-and-scores` lifecycle_split_test:147<br>`stable-work` lifecycle_split_test:504<br>`report-has-no-revision` lifecycle_split_test:1046, names it |
| `reportHasNoRevision`:370 (theorem) | `lifecycle_click/repeated-revision?` 616 | `report-has-no-revision` lifecycle_split_test:1046, names it |
| `refusedRevision`:375 (theorem) | `lifecycle_click/repeated-revision?` 616 | `revision-precedence` lifecycle_split_test:1060, names it |
| `keepsRecord`:383 (theorem) | `lifecycle_split/work` 436 | `rows-and-scores` lifecycle_split_test:147<br>`malformed` lifecycle_split_test:412<br>`stable-work` lifecycle_split_test:504, calls it |
| `install_unique`:388 (theorem) | `lifecycle_split/install` 390 | `stable-work` lifecycle_split_test:504, names it |
| `claim`:411 |  | `stable-work` lifecycle_split_test:504, names it |
| `Stable`:430 |  | `stable-work` lifecycle_split_test:504, names it |
| `preserves`:481 (theorem) |  | `stable-work` lifecycle_split_test:504, names it |
| `work_step`:598 (theorem) | `lifecycle_split/work` 436 | `stable-work` lifecycle_split_test:504, names it |
| `work_list`:602 (theorem) | `lifecycle_split/work` 436 | `stable-work` lifecycle_split_test:504, names it |
| `part_statements`:612 (theorem) |  | `stable-work` lifecycle_split_test:504, names it |
| `agreesWithSplit`:620 (theorem) |  | `row-order` lifecycle_split_test:489, names it |
| `listed`:639 (theorem) |  | `accepted-plan` lifecycle_split_test:78, names it |
| `unchanged`:650 (theorem) | `lifecycle_split/work` 436 | `accepted-plan` lifecycle_split_test:78<br>`row-order` lifecycle_split_test:489, names it |
| `keepsGoals`:707 (theorem) |  | `accepted-plan` lifecycle_split_test:78<br>`row-order` lifecycle_split_test:489, names it |
| `filled_iff`:731 (theorem) | `lifecycle_click/parent-now` 566 | `rows-and-scores` lifecycle_split_test:147<br>`settled-part` lifecycle_split_test:735, names it |
| `heldFacts`:738 (theorem) |  | `rows-and-scores` lifecycle_split_test:147<br>`settled-part` lifecycle_split_test:735, names it |
| `part_moves`:746 (theorem) | `lifecycle_split/posterior` 96 | `mixed-and-rise` lifecycle_split_test:287, names it |
| `growth`:764 (theorem) | `lifecycle_split/eligibility` 324 | `accepted-plan` lifecycle_split_test:78<br>`cited-split` lifecycle_split_test:101<br>`refused-fits` lifecycle_split_test:116, calls it |
| `readings`:817 |  | `refused-readings` lifecycle_split_test:253<br>`mixed-and-rise` lifecycle_split_test:287, names it |
| `rise`:820 (theorem) | `lifecycle_split/accepts?` 365 | `mixed-and-rise` lifecycle_split_test:287, names it |
| `noRise`:827 (theorem) | `lifecycle_split/accepts?` 365 | `refusals` lifecycle_split_test:197<br>`mixed-and-rise` lifecycle_split_test:287, names it |
| `adequacyOnly`:832 (theorem) | `lifecycle_split/posterior` 96 | `refusals` lifecycle_split_test:197<br>`feasibility-controls-posterior` lifecycle_split_test:274, names it |
| `mismatch`:841 (theorem) | `lifecycle_split/accepts?` 365 | `mixed-and-rise` lifecycle_split_test:287<br>`one-negative-reading` lifecycle_split_test:325<br>`stable-work` lifecycle_split_test:504, names it |
| `allMismatch`:851 (theorem) |  | `mixed-and-rise` lifecycle_split_test:287, names it |
| `unjudged`:876 (theorem) |  | `refusals` lifecycle_split_test:197, names it |
| `selfJudged`:880 (theorem) |  | `refused-votes` lifecycle_split_test:221, names it |
| `reserved`:886 (theorem) |  | `part-conditions` lifecycle_split_test:393, names it |
| `rejected`:890 (theorem) | `lifecycle_split/split` 401 | `retry` lifecycle_split_test:337<br>`history` lifecycle_split_test:447<br>`mentioned-answers` lifecycle_split_test:466, names it |
| `citedSplit`:894 (theorem) |  | `cited-split` lifecycle_split_test:101, names it |
| `noFit`:909 (theorem) |  | `refused-fits` lifecycle_split_test:116, names it |
| `wrongRow`:916 (theorem) |  | `refused-fits` lifecycle_split_test:116, names it |
| `outsideText`:925 (theorem) |  | `refused-fits` lifecycle_split_test:116, names it |
| `builtFacts`:936 (theorem) | `lifecycle_split/child` 370 | `partial-delivery` lifecycle_split_test:771<br>`built-facts-wait-for-credit` lifecycle_split_test:1004, names it |
| `builtIdle`:950 (theorem) |  | `partial-delivery` lifecycle_split_test:771<br>`built-facts-wait-for-credit` lifecycle_split_test:1004, names it |
| `openSibling`:967 (theorem) |  | `partial-delivery` lifecycle_split_test:771, names it |
| `badBuild`:975 (theorem) |  | `refused-builds` lifecycle_split_test:810, names it |
| `sameRevision`:983 (theorem) |  | `refuses-repeated` lifecycle_split_test:842, names it |
| `inherited`:1058 (theorem) |  | `no-later` lifecycle_split_test:922<br>`nested-inherited-needs` lifecycle_split_test:1021, names it |
| `routed`:1061 (theorem) | `lifecycle_split/route` 380 | `routed-and-restored-needs` lifecycle_split_test:946, names it |
| `namesAfter`:1071 (theorem) |  | `no-later` lifecycle_split_test:922<br>`nested-inherited-needs` lifecycle_split_test:1021, names it |
| `dependent`:1100 (theorem) |  | `built-facts-wait-for-credit` lifecycle_split_test:1004, names it |
| `restoredNeeds`:1105 (theorem) | `lifecycle_click/back` 574 | `routed-and-restored-needs` lifecycle_split_test:946, names it |
| `restoredDistinct`:1146 (theorem) | `lifecycle_click/restored` 607 | `rejoin-only-complete-dependencies` lifecycle_split_test:1090, names it |
| `noLater`:1278 (theorem) |  | `no-later` lifecycle_split_test:922, names it |

- Example declarations cited by a test: 31 of 65.
- Example declarations are checked by value in the tests named above (`acceptedPlan`, `controls`, `halfShares`, `mixed`, `refusedVotes`, `refusedReadings`, `deliveredBoth`).
- **Limits, also in this Lean:** a build supplied with the split may not reuse the revision of its part's feasibility reading, but a later attempt still can. A very unlikely mission can be split and left with a part no click will try. A part can still be assumed when the click would no longer attempt it.
- **Excepted by V-LEAN-105:** a split whose parts are all built already leaves its parent out, though the mission counts as delivered (test `all-built-still-away`). The Lean repair is not written; no click makes a split.
- `belief`, `complete`, `parentNow`, `back`, `canRejoin`, `joined`, `absent`, `restored`, `restoreCompleted` moved to `LifecycleClick.lean`; their rows are there.
- No row (37; abbreviations, fixtures, proof steps, and theorems no test cites): `cut_pos`, `ratios_product`, `Ledger`, `Ledger.splits`, `parentStatement`, `returnMentioned`, `returnParent`, `parentQuote`, `patternName`, `restoredFields`, `parentId`, `joinedFields`, `restoredRows`, `restoreOnce`, `restoreMember`, `restoredCredit`, `keptFacts`, `keptSettled`, `UniqueIds`, `restoredUnique`, `Stable.trans`, `restoreStable`, `selected`, `withoutSplits`, `splitKeepsGoal`, `splitDue`, `restoredDue`, `namesPresent`, `freeStep`, `freshNames`, `restoredNames`, `restoredDelivered`, `restoredParent`, `noExtraCredit`, `restoredFinish`, `restoredAccepted`, `needsParts`.

### `LifecycleNestedSplit.lean` at mathlib4 `1ecc53eb72` (V-LEAN-87, V-LEAN-91, V-LEAN-105)

| Lean | Clojure | Checked by |
|---|---|---|
| `roll`:22 | `lifecycle_split/roll` 411 | `nested-readings` lifecycle_split_test:574<br>`rejected-between-splits` lifecycle_split_test:658, names it |
| `readAll`:29 | `lifecycle_split/read-all` 423 | `nested-readings` lifecycle_split_test:574, names it |
| `atEntry`:101 | `lifecycle_split/at-entry` 430 | `nested-readings` lifecycle_split_test:574, names it |
| `read_filled_iff`:104 (theorem) | `lifecycle_split/roll` 411 | `nested-readings` lifecycle_split_test:574, names it |
| `product`:132 (theorem) | `lifecycle_split/roll` 411 | `nested-readings` lifecycle_split_test:574, names it |
| `nestedProduct`:141 (theorem) | `lifecycle_split/read-all` 423 | `nested-readings` lifecycle_split_test:574, names it |
| `Nested.dependentOK`:624 (theorem) | `lifecycle_split/accepts?` 365 | `stages-with-needs` lifecycle_split_test:960, names it |
| `Nested.installedRows`:667 (theorem) | `lifecycle_split/route` 380 | `stages-with-needs` lifecycle_split_test:960, names it |
| `Nested.reverseNames`:673 (theorem) | `lifecycle_split/back` 434 | `stages-with-needs` lifecycle_split_test:960, names it |
| `Nested.stagesWithNeeds`:725 (theorem) | `lifecycle_split/split` 401<br>`lifecycle_click/actions` 376<br>`lifecycle_click/assumed` 166 | `stages-with-needs` lifecycle_split_test:960, names it |

- Example declarations are checked by value in `nested-readings` (`first`, `oneRows`, `second`, `rows`, `choices`, `scores`, `order`, `stages`, `parentsFilled`).
- The reading is a view: nothing saves it, and the click never sees it.
- An outer parent can read as filled while an inner part is still open; the mission is then not delivered (test `open-parent-settled-by-coverage`).
- No theorem covers a refused split between two accepted ones as a whole; `rejected-between-splits` checks one.

### `LifecyclePlanBoundary.lean`, the credit rule only, at mathlib4 `1a1bc4ca06` (V-LEAN-91)

| Lean | Clojure | Checked by |
|---|---|---|
| `supports`:23 | `lifecycle_first_fit/credit` 16 | `least-credit` lifecycle_click_test:838, names it |
| `credited`:31 | `lifecycle_first_fit/credit` 16 | `least-credit` lifecycle_click_test:838, calls it |
| `creditRule`:34 (theorem) | `lifecycle_first_fit/credit` 16 | `least-credit` lifecycle_click_test:838, names it |
| `creditedRows`:55 | `lifecycle_first_fit/credit` 16 | `least-credit` lifecycle_click_test:838, names it |

- The Lean takes the least set closed under the rule; the function reaches it by repeated passes. A row filled on an assumption counts only once every need is settled.

### `CascadeBuildPlanPreference.lean` at mathlib4 `f0d8266fe5` (V-LEAN-69)

| Lean | Clojure | Checked by |
|---|---|---|
| `factBase`:16 | `plan_preference/fact-base` 21 | `each-wanted-fact` plan_preference_test:55, calls it |
| `factWeight`:21 | `plan_preference/fact-weight` 30 | `each-wanted-fact` plan_preference_test:55, names it |
| `weight_pos`:24 (theorem) | `plan_preference/fact-base` 21 | `plan-weight-refusals` plan_preference_test:100, checks it without naming it |
| `weight_lt`:27 (theorem) | `plan_preference/fact-weight` 30 | `each-wanted-fact` plan_preference_test:55, names it |
| `complete_max`:31 (theorem) | `plan_preference/fact-weight` 30 | `each-wanted-fact` plan_preference_test:55, names it |
| `irrelevant`:37 (theorem) | `plan_preference/fact-weight` 30 | `each-wanted-fact` plan_preference_test:55, names it |
| `further`:41 (theorem) | `plan_preference/fact-weight` 30 | `each-wanted-fact` plan_preference_test:55, names it |
| `PlanPreference`:50 | `plan_preference/plan-preference` 39 | `wanted-fact-values` plan_preference_test:25<br>`each-wanted-fact` plan_preference_test:55, calls it |
| `normalizePlan`:57 | `plan_preference/canonical-plan` 49 | `wanted-fact-values` plan_preference_test:25, checks it without naming it |
| `canonicalPlan`:83 | `plan_preference/canonical-plan` 49 | `wanted-fact-values` plan_preference_test:25<br>`finish-visibility` plan_preference_test:41, calls it |
| `canonicalPlan_sum`:87 (theorem) | `plan_preference/canonical-plan` 49 | `wanted-fact-values` plan_preference_test:25, checks it without naming it |
| `WantedFact.total`:102 (theorem) | `plan_preference/plan-preference` 39 | `wanted-fact-values` plan_preference_test:25, names it |
| `WantedFact.values`:116 (theorem) | `plan_preference/canonical-plan` 49 | `wanted-fact-values` plan_preference_test:25, names it |
| `WantedFact.strictly_preferred`:122 (theorem) | `plan_preference/canonical-plan` 49 | `wanted-fact-values` plan_preference_test:25, names it |
| `WantedFact.final_finish_invisible`:132 (theorem) | `plan_preference/canonical-plan` 49 | `finish-visibility` plan_preference_test:41, names it |
| `WantedFact.distinct_finishes`:140 (theorem) | `plan_preference/canonical-plan` 49 | `finish-visibility` plan_preference_test:41, names it |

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
| `beats`:135 | `lifecycle_click/beats` 447 | `comparison` lifecycle_click_test:1138<br>`belief-matters` plan_typing_choice_test:508, names it |
| `attempts`:137 | `plan_typing_choice/attempts` 166 | `offered-and-excluded` plan_typing_choice_test:493, names it |
| `offered`:141 (theorem) | `plan_typing_choice/attempts` 166 | `offered-and-excluded` plan_typing_choice_test:493, names it |
| `comparison`:151 (theorem) | `lifecycle_click/beats` 447 | `comparison` lifecycle_click_test:1138, names it |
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
| `InHand`:44 | `plan_typing_choice/in-hand` 201<br>`lifecycle_click/fit-notes` 324 | `saved-hand-only` plan_typing_choice_test:749, checks it without naming it |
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
| `Example.mixedMenu`:377 (theorem) | `lifecycle_click/actions` 376 | `mixed-plans` plan_typing_choice_test:706, names it |
| `Example.twoEntries`:397 (theorem) | `plan_typing_choice/mission-entries` 215 | `mixed-plans` plan_typing_choice_test:706, names it |
| `Example.noFills`:451 (theorem) | `plan_typing_choice/attempts` 166 | `fresh-plans` plan_typing_choice_test:686<br>`mixed-plans` plan_typing_choice_test:706, names it |

- `InHand` at this commit asks what the code does: a saved, judged fit with the same facts, each row and pattern once. The code also refuses a supplied catalogue.
- **A fit already in hand** is forecast with its hole's own typing chance, as a request is: 1/4 on a fresh hole, 9/100 after a refusal (C44). No open mission has a typing yet, so nothing changes on the live field.
- **Used by the click:** the whole click takes its next move from this plan (C37). The click itself is not wired to a live entry.
- **Time** (C27, choosing and replaying at length 4): two entries 8 to 9 s, three 18 to 25 s, four 70 to 115 s.
- No row (17; abbreviations, fixtures and proof steps): `ModelTrial`, `expanded`, `weights`, `withRequests`, `eligibility`, `sameMenu`, `Example.view`, `Example.noneYet`, `Example.fresh`, `Example.freshFits`, `Example.R`, `Example.only`, `Example.onlyEntry`, `Example.catalogue`, `Example.mixed`, `Example.mixedEligible`, `Example.mixedFits`.

### `SituatedSplitRow.lean` at mathlib4 `dd80d94311` (V-LEAN-84, V-LEAN-95, V-LEAN-108)

| Lean | Clojure | Checked by |
|---|---|---|
| `prob`:30 | `plan_split_row/prob` 13 | `example-masses` plan_split_row_test:37, calls it through the masses |
| `post`:38 | `plan_split_row/post` 16 | `example-masses` plan_split_row_test:37, calls it |
| `fillChance`:39 | `plan_split_row/fill-chance` 19 | `example-masses` plan_split_row_test:37<br>`comparison-refusal` plan_split_row_test:88, calls it |
| `approval`:40 | `plan_split_row/approval` 30 | `example-masses` plan_split_row_test:37<br>`proposal-adequacy` plan_split_row_test:115, names it |
| `parent`:48 | `plan_split_row/parent` 36 | `replaces-and-below` plan_split_row_test:60, checks it without naming it |
| `refused`:50 | `plan_split_row/refused` 60 | `replaces-and-below` plan_split_row_test:60, checks it without naming it |
| `accepted`:51 | `plan_split_row/accepted` 49 | `example-masses` plan_split_row_test:37, checks it without naming it |
| `forecast`:52 | `plan_split_row/forecast` 75 | `example-masses` plan_split_row_test:37<br>`replaces-and-below` plan_split_row_test:60, calls it |
| `total`:71 (theorem) | `plan_split_row/forecast` 75 | `example-masses` plan_split_row_test:37, checks it without naming it |
| `sharesMatch`:94 | `plan_split_row/shares-match?` 39 | `replaces-and-below` plan_split_row_test:60<br>`proposal-order` plan_split_row_test:195, names it |
| `below`:98 (theorem) | `plan_split_row/forecast` 75 | `replaces-and-below` plan_split_row_test:60, names it |
| `typingChance`:150 | `plan_typing_choice/chance-of` 238 | `example-masses` plan_split_row_test:37, calls it |
| `q`:155 | `plan_typing_choice/chance-of` 238 | `example-masses` plan_split_row_test:37<br>`no-proposals` plan_split_row_test:95, calls it |
| `replaces`:172 (theorem) | `plan_split_row/predict` 94 | `replaces-and-below` plan_split_row_test:60, names it |
| `prediction`:178 | `plan_split_row/prediction` 122<br>`plan_split_row/predict` 94 | `replaces-and-below` plan_split_row_test:60<br>`overlapping-gains` plan_split_row_test:126, calls it |
| `noProposals`:201 (theorem) | `plan_split_row/prediction` 122 | `no-proposals` plan_split_row_test:95, names it |
| `unchanged`:207 (theorem) | `plan_split_row/prediction` 122 | `no-proposals` plan_split_row_test:95, names it |
| `allowed`:225 | `plan_split_row/allowed` 130 | `replaces-and-below` plan_split_row_test:60<br>`scores-and-options` plan_split_row_test:156, checks it without naming it |
| `trial`:243 | `plan_split_row/trial` 150 | `replaces-and-below` plan_split_row_test:60<br>`full-and-small` plan_split_row_test:211, calls it |
| `proposalOrder`:247 (theorem) | `plan_split_row/catalogue` 119 | `proposal-order` plan_split_row_test:195, names it |
| `Example.typing`:302 (theorem) | `plan_typing_choice/chance-of` 238 | `example-masses` plan_split_row_test:37, names it |
| `Example.shares`:312 (theorem) | `plan_split_row/shares-match?` 39 | `example-masses` plan_split_row_test:37, names it |
| `Example.noParent`:316 (theorem) | `plan_typing_choice/attempts` 166 | `example-masses` plan_split_row_test:37, names it |
| `Example.twoPasses`:324 (theorem) | `plan_split_row/fill-chance` 19 | `example-masses` plan_split_row_test:37, names it |
| `Example.masses`:328 (theorem) | `plan_split_row/forecast` 75 | `example-masses` plan_split_row_test:37, names it |
| `Example.options`:398 (theorem) | `plan_split_row/allowed` 130 | `scores-and-options` plan_split_row_test:156, names it |
| `Example.nextRequest`:429 (theorem) | `plan_typing_choice/chance-of` 238 | `request-chances` plan_typing_choice_test:845, names it |
| `Example.finishOrder`:448 (theorem) | `plan_split_row/choose` 156 | `request-after-refusal` plan_split_row_test:182, names it |

- **Called by nothing.** The split is not a move of the click yet, and nothing makes a proposal. None of the 220 open missions has one.
- **Assumes** unreviewed, unbuilt, independent parts. A reviewed proposal or a built part would be priced wrongly; the caller must keep to that, and the Lean states no refusal for it.
- **One provisional number decides whether a split wins:** `:proposal-adequacy` 1/2 (LifecycleFirstStep.Defaults.proposalAdequacy), to be learned from reviewed splits. No record shows it yet.
- The scores and masses in the tests are calculated in V-LEAN-84, not proved.
- No row (30; abbreviations, fixtures and proof steps): `wins`, `sameTest`, `bounds`, `approvalBounds`, `fallback`, `nonneg`, `score`, `monotoneWin`, `Base`, `Entry`, `fresh`, `qBounds`, `ordinary`, `project`, `active`, `remaining`, `owner`, `yields`, `supported`, `onePerRow`, `order`, `Example.r`, `Example.named`, `Example.other`, `Example.narrow`, `Example.view`, `Example.cat`, `Example.startSave`, `Example.afterRefusal`, `Example.hand`.

### `SituatedNextMove.lean` at mathlib4 `d1795c17c3` (V-LEAN-85)

| Lean | Clojure | Checked by |
|---|---|---|
| `tied`:32 | `plan_next_move/leaders` 17<br>`plan_next_move/ordered` 21 | `greatest-first-mass` plan_next_move_test:59<br>`ordered-requests` plan_next_move_test:46, names it |
| `translate`:52 | `plan_next_move/translate` 9 | `fresh-shape-and-one-fit` plan_next_move_test:34, checks it without naming it |
| `winners`:64 | `plan_next_move/winners` 26 | `greatest-first-mass` plan_next_move_test:59, names it |
| `planOffered`:72 (theorem) | `plan_next_move/winners` 26 | `fresh-shape-and-one-fit` plan_next_move_test:34<br>`greatest-first-mass` plan_next_move_test:59, names it, in `decision` |
| `order`:94 (theorem) | `plan_next_move/choose` 47 | `ordered-requests` plan_next_move_test:46, names it |
| `holeMenu`:117 | `plan_next_move/hand-over` 35 | `restricted-trial` plan_next_move_test:98, names it |
| `holeTies`:121 | `plan_next_move/hand-over` 35<br>`lifecycle_click/trial-on` 419 | `hand-and-return` plan_next_move_test:73, checks it without naming it |
| `sameScore`:133 (theorem) | `lifecycle_click/trial-on` 419 | `hand-and-return` plan_next_move_test:73<br>`restricted-trial` plan_next_move_test:98, names it |
| `noAttempt`:173 (theorem) | `plan_next_move/hand-over` 35 | `hand-and-return` plan_next_move_test:73, names it |
| `ordered`:186 | `lifecycle_click/actions` 376<br>`plan_next_move/ordered` 21 | `tie-order` plan_next_move_test:112, names it |
| `first`:196 | `plan_next_move/ordered` 21 | `ordered-requests` plan_next_move_test:46<br>`tie-order` plan_next_move_test:112, names it |
| `writes`:205 | `plan_next_move/writes` 31 | `writes-wait` plan_next_move_test:85, names it |
| `handOver`:209 | `plan_next_move/hand-over` 35 | `writes-wait` plan_next_move_test:85, names it |
| `additions`:213 | `plan_next_move/winners` 26 | `tie-order` plan_next_move_test:112, checks it without naming it |
| `choose`:226 | `plan_next_move/choose` 47 | `fresh-shape-and-one-fit` plan_next_move_test:34, calls it |
| `returns`:281 (theorem) | `plan_next_move/choose` 47 | `hand-and-return` plan_next_move_test:73, names it |
| `handOffered`:293 (theorem) | `plan_next_move/hand-over` 35 | `hand-and-return` plan_next_move_test:73, names it, in `decision` |
| `offered`:312 (theorem) | `plan_next_move/choose` 47 | `fresh-shape-and-one-fit` plan_next_move_test:34<br>`greatest-first-mass` plan_next_move_test:59, names it, in `decision` |
| `oneFit`:322 (theorem) | `plan_next_move/choose` 47 | `fresh-shape-and-one-fit` plan_next_move_test:34, names it |
| `Example.freshShape`:354 (theorem) | `plan_next_move/choose` 47 | `fresh-shape-and-one-fit` plan_next_move_test:34, names it |

- **Not joined to the click.** `plan_next_move/choose` is called by nothing. The Lean that makes the whole click follow it is not written.
- The record names every tied move and says `:listed-order` (ruling 43). No certified tie between an attempt and stopping was found, so that order is tested on a supplied tie.
- Rows with needs follow the menu as it is today; the needs rule is held until its Lean repair.
- The masses in the tests are calculated in V-LEAN-85, not proved.
- No row (18; proof steps and fixtures): `greatest`, `someMove`, `typing`, `winnersFor`, `named`, `idle`, `holeNonempty`, `holeSelected`, `covers`, `member`, `addition`, `firstMiss`, `planNonempty`, `planKind`, `handChosen`, `handReturns`, `holeOrder`, `oneInHand`.

### `SituatedMove.lean` at mathlib4 `efbc5a7748` (V-LEAN-97, V-LEAN-104)

| Lean | Clojure | Checked by |
|---|---|---|
| `names`:40 | `plan_move/names` 11 | `permuted` plan_move_test:71, calls it |
| `scan`:43 | `plan_move/catalogue` 33 | `permuted` plan_move_test:71, checks it without naming it |
| `needed`:55 (theorem) | `plan_move/names` 11 | `other-work` plan_move_test:46, checks it without naming it |
| `matchesFit`:65 | `plan_move/matches-fit?` 22<br>`lifecycle_click/held-fit?` 777<br>`lifecycle_click/eligible-row` 317 | `judge-alias` plan_move_test:56, names it |
| `catalogue`:71 | `plan_move/catalogue` 33 | `judge-alias` plan_move_test:56<br>`permuted` plan_move_test:71, calls it |
| `scanned`:73 (theorem) | `plan_move/catalogue` 33 | `permuted` plan_move_test:71, names it |
| `missing`:116 (theorem) | `plan_move/catalogue` 33 | `permuted` plan_move_test:71, names it |
| `Cause` (in LifecycleClick.lean, 226) | `plan_move/why` 46 | `chain-return` plan_move_test:108, checks it without naming it |
| `why`:174 | `plan_move/why` 46<br>`lifecycle_click/waiting-needs` 175 | `chain-return` plan_move_test:108, checks it without naming it |
| `reasons`:181 | `plan_move/reasons` 69 | `chain-return` plan_move_test:108, calls it |
| `trueWhy`:192 (theorem) | `plan_move/why` 46 | `chain-return` plan_move_test:108, names it |
| `openRows`:195 (theorem) | `plan_move/reasons` 69 | `chain-return` plan_move_test:108, checks it without naming it |
| `Result`:274 | `plan_move/decide-move` 101 | `examples` plan_move_test:22, checks it without naming it |
| `ties`:281 | `plan_move/ties` 84 | `ties-and-write` plan_move_test:137, names it |
| `move`:285 | `plan_move/result-for` 88 | `examples` plan_move_test:22, checks it without naming it |
| `decideMove`:297 | `plan_move/decide-move` 101 | `examples` plan_move_test:22, calls it |
| `held`:304 (theorem) | `plan_move/decide-move` 101 | `examples` plan_move_test:22, checks it without naming it |
| `missingResult`:307 (theorem) | `plan_move/decide-move` 101 | `other-work` plan_move_test:46, checks it without naming it |
| `heldGoals`:322 (theorem) | `plan_move/decide-move` 101 | `chain-return` plan_move_test:108, checks it without naming it |
| `permuted`:334 (theorem) | `plan_move/decide-move` 101 | `permuted` plan_move_test:71, names it |
| `offered`:352 (theorem) | `plan_move/decide-move` 101 | `examples` plan_move_test:22, names it, in `checked` |
| `returned`:369 (theorem) | `plan_move/result-for` 88 | `examples` plan_move_test:22<br>`chain-return` plan_move_test:108, checks it without naming it |
| `step`:394 | `plan_move/step` 116 | `same-step` plan_move_test:167, names it |
| `sameStep`:398 (theorem) | `plan_move/step` 116 | `same-step` plan_move_test:167, names it |

- **Joined to the click:** `whole_click/plan` calls `plan_move/decide-move` for every move.
- **The seven examples** (`fresh`, `afterFit`, `afterTyping`, `passed`, `failed`, `noPattern`, `onlyOperator`) are in test `examples`.
- **Beyond the Lean:** a comparison the engine cannot settle, or a bad length, comes back as a named refusal, never as a return. The Lean compares exact reals, so it has no such case.
- **Repaired since V-LEAN-97:** a filled row whose credit is withheld names every need it waits for, never `:nothing-to-ask` (test `chain-return`).
- No row (abbreviations and proof steps): `Name`, `name`, `naming`, `test`, `absent`, `inHand`, `scanPerm`, `trueOf`, `noWork`, `explained`, `finish`, `finishEq`, `resolved`, `chosenOffered`, `singleAction`, `returning`.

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

### `SituatedSmallState.lean` at mathlib4 `724fd93a99` (V-LEAN-92)

| Lean | Clojure | Checked by |
|---|---|---|
| `draw`:35 | `plan_typing_choice/draw` 339 | `saved-trial-agrees` plan_typing_choice_test:375<br>`run-three` plan_typing_choice_test:808, calls it |
| `lift`:43 | `plan_typing_choice/lift` 349 | `saved-trial-agrees` plan_typing_choice_test:375, calls it |
| `withDraw`:46 | `plan_typing_choice/with-draw` 355<br>`plan_situated_model/transitions` 152 | `differs` plan_typing_choice_test:819, calls it |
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
| `Supply`:40 | `whole_click/extend-patterns` 158 | `counterexample` whole_click_test:962, names it |
| `plannedLength`:43 | `whole_click/planned-length` 89 | `fixture-clicks` whole_click_test:246, calls it |
| `plan`:45 | `whole_click/plan` 93<br>`plan_move/decide-move` 101 | `return-ordered` whole_click_test:1269, names it |
| `ClickInputOn`:48 | `whole_click/click-input` 363 | `distinct-starting-facts` whole_click_test:915, names it |
| `pending`:70 | `whole_click/pending` 26 | `conditions-are-not-typing-evidence` whole_click_test:1085<br>`return-ordered` whole_click_test:1269, calls it |
| `startIssue`:99 | `whole_click/start-issue` 60 | `resumed-with` whole_click_test:1017, names it |
| `Failure`:104 | `whole_click/row-to-start` 70 | `errors-preserve-store` whole_click_test:725, names it |
| `lookup`:118 | `whole_click/lookup` 50 | `fixture-decision` whole_click_test:61, names it |
| `decide`:121 | `whole_click/decide` 136 | `ordered-failures` whole_click_test:92<br>`live-reading-boundary` whole_click_test:828<br>`only-the-chosen-mission-needs-a-fact` whole_click_test:944, names it |
| `step`:151 | `whole_click/step` 166 | `fixture-clicks` whole_click_test:246, calls it |
| `extend`:157 | `whole_click/extend-patterns` 158 | `pattern-supply` whole_click_test:1230, names it |
| `TraceOn`:173 |  | `ties-by-trial` whole_click_test:1247, names it |
| `TraceOn.planTies`:181 | `whole_click/tie-counts` 177 | `ties-by-trial` whole_click_test:1247, names it |
| `TraceOn.holeTies`:182 | `whole_click/tie-counts` 177 | `ties-by-trial` whole_click_test:1247, names it |
| `MoveOn.heldResult`:186 | `whole_click/held-result?` 240 | `failed-run` whole_click_test:288<br>`rejected-attempts-hold-no-result` whole_click_test:1181<br>`earlier-result-survives-later-moves` whole_click_test:1198, calls it |
| `TraceOn.saved`:193 | `whole_click/close-store` 248 | `rejected-attempts-hold-no-result` whole_click_test:1181<br>`restored-parent-keeps-the-result` whole_click_test:1210<br>`open-row` whole_click_test:1142, calls it |
| `drive`:198 | `whole_click/drive` 183 | `choice-order` whole_click_test:364, names it |
| `saveMoves`:217 | `whole_click/save-moves` 235 |  |
| `replay`:221 | `whole_click/replay` 291 | `fixture-clicks` whole_click_test:246, calls it |
| `reusedStep`:230 (theorem) | `whole_click/step` 166 | `reused-drive` whole_click_test:1499, names it |
| `reusedReplay`:239 (theorem) | `whole_click/check-trace` 311 | `reused-drive` whole_click_test:1499, names it |
| `reusedDrive`:248 (theorem) | `whole_click/drive` 183 | `reused-drive` whole_click_test:1499, names it |
| `driveSplits`:263 (theorem) | `whole_click/drive` 183 | `reused-drive` whole_click_test:1499<br>`without-splits` whole_click_test:1545, names it |
| `bounded`:301 (theorem) | `whole_click/drive` 183 | `bounded` whole_click_test:337<br>`return-at-next-click` whole_click_test:1130, names it |
| `lengthExact`:369 (theorem) |  | `bounded` whole_click_test:337, names it |
| `shortStop`:384 (theorem) |  | `failed-run` whole_click_test:288<br>`bounded` whole_click_test:337<br>`return-at-next-click` whole_click_test:1130, names it |
| `savedLast`:407 (theorem) |  | `operator-return` whole_click_test:1116, names it |
| `complete`:428 | `whole_click/complete` 222 | `errors-preserve-store` whole_click_test:725, names it |
| `click`:437 | `whole_click/click` 265 | `named-field` whole_click_test:159<br>`fixture-clicks` whole_click_test:246<br>`three-passages-through-whole-click` whole_click_test:386, calls it |
| `closeStore`:440 | `whole_click/close-store` 248 | `operator-return` whole_click_test:1116<br>`refreshed-store-boundary` whole_click_test:1437, names it |
| `storeAt`:447 | `whole_click/store-at` 257 | `refreshed-store-boundary` whole_click_test:1437, names it |
| `store'`:452 | `whole_click/store'` 279 | `errors-preserve-store` whole_click_test:725, names it |
| `exactly_one`:498 (theorem) | `whole_click/check` 322 | `others-and-verdict-independence` whole_click_test:740, names it |
| `noMission`:505 (theorem) |  | `no-mission` whole_click_test:627, names it |
| `others_untouched`:514 (theorem) |  | `others-and-verdict-independence` whole_click_test:740<br>`operator-return` whole_click_test:1116, names it |
| `checkpoint`:526 (theorem) | `whole_click/store-at` 257 | `fixture-clicks` whole_click_test:246<br>`keep-statement` whole_click_test:1422, names it |
| `chosen_is_layer1`:544 (theorem) | `whole_click/decision-for-target` 105 | `ordered-failures` whole_click_test:92, calls it |
| `worked`:559 (theorem) | `whole_click/check` 322 | `named-field` whole_click_test:159<br>`mixed-record-check` whole_click_test:187<br>`fixture-clicks` whole_click_test:246, calls it |
| `ClickInput`:572 | `whole_click/click-input` 363 | `live-reading-boundary` whole_click_test:828, names it |
| `Decision`:573 | `whole_click/decision-for-target` 105<br>`whole_click/kind` 148 | `ordered-failures` whole_click_test:92<br>`named-field` whole_click_test:159<br>`released-need` whole_click_test:463, calls it |
| `ClickRecord`:577 | `whole_click/kind` 148 | `named-field` whole_click_test:159<br>`released-need` whole_click_test:463<br>`fresh-peer` whole_click_test:553, calls it |
| `Decision.work`:578 | `whole_click/decision-for-target` 105 | `ordered-failures` whole_click_test:92, calls it |
| `ClickRecord.kind`:579 | `whole_click/kind` 148 | `named-field` whole_click_test:159<br>`released-need` whole_click_test:463<br>`fresh-peer` whole_click_test:553, calls it |
| `oneLiveAttempt`:739 (theorem) |  | `other-work` whole_click_test:1343, names it |
| `returnOrdered`:870 (theorem) |  | `return-ordered` whole_click_test:1269, names it |

- Example declarations cited by a test: 42 of 124.
- No row (46; abbreviations, fixtures, proof steps, and theorems no test cites): `MissionId`, `StoreOn`, `markOn`, `feedOn`, `ClickInputOn.fed`, `DecisionOn`, `ReplyOn`, `Ending`, `Ending.advance`, `replay_prefix`, `untouched`, `movesOffered`, `plannedOffered`, `returnedReason`, `emptyLast`, `ClickRecordOn`, `drivePrefix`, `savedPrefix`, `readStored`, `click_total`, `Case`, `DecisionOn.kind`, `ClickRecordOn.kind`, `failed`, `Store`, `Reply`, `Move`, `Trace`, `Decision.error`, `ClickRecordOn.planTies`, `ClickRecordOn.holeTies`, `Move.action`, `Move.verdict`, `noTies`, `singlePlan`, `noAttemptMenu`, `askPlan`, `freshPlan`, `typePlan`, `fillPlan`, `writePlan`, `returnCatalogue`, `returnWinners`, `returnMove`, `returnPlan`, `MoveOn`.

### `WholeClickDelivered.lean` at mathlib4 `98e898ab67` (V-LEAN-62)

| Lean | Clojure | Checked by |
|---|---|---|
| `mark`:19 | `whole_click/mark` 18 | `saved-delivery-feed` whole_click_test:211<br>`refused-typing-failed-fill-and-partial-fill` whole_click_test:697, calls it |
| `pending`:23 | `whole_click/pending` 26 |  |
| `feed`:26 | `whole_click/feed` 32 | `saved-delivery-feed` whole_click_test:211<br>`rejects-retired-peer` whole_click_test:587<br>`set-delivery-does-not-supply-members` whole_click_test:616, calls it |
| `feed_idem`:31 (theorem) | `whole_click/feed` 32 | `saved-delivery-feed` whole_click_test:211, names it |
| `feed_keeps`:34 (theorem) | `whole_click/mark` 18 | `saved-delivery-feed` whole_click_test:211, names it |
| `feed_none`:37 (theorem) | `whole_click/feed` 32 | `saved-delivery-feed` whole_click_test:211, names it |
| `feed_only_delivered`:41 (theorem) | `whole_click/feed` 32 | `saved-delivery-feed` whole_click_test:211, names it |
| `feedEnding` (theorem, at `5243359886`, V-LEAN-74) | `whole_click/feed` 32<br>`mission_run_record/numbered` 152 | `renumbered` whole_click_test:519, names it |
| `Example.renumbered` (theorem, at `5243359886`, V-LEAN-74) | `mission_run_record/numbered` 152 | `renumbered` whole_click_test:519, names it |
| `ready`:48 | `whole_click/ready` 45 | `delivered-never-chosen` whole_click_test:601<br>`no-mission` whole_click_test:627, names it |
| `click`:49 | `whole_click/click` 265 | `named-field` whole_click_test:159<br>`fixture-clicks` whole_click_test:246<br>`three-passages-through-whole-click` whole_click_test:386, calls it |
| `store'`:50 | `whole_click/store'` 279 | `errors-preserve-store` whole_click_test:725, names it |
| `delivered_never_chosen`:84 (theorem) | `whole_click/click` 265 | `delivered-never-chosen` whole_click_test:601, names it |

- Example declarations cited by a test: 24 of 59.
- No row (2; abbreviations, fixtures, proof steps, and theorems no test cites): `candidate`, `available`.

### `WholeClickEvidence.lean` at mathlib4 `98e898ab67` (V-LEAN-62)

| Lean | Clojure | Checked by |
|---|---|---|
| `refusedTyping`:26 (theorem) |  | `refused-typing-failed-fill-and-partial-fill` whole_click_test:697, names it |
| `failedFill`:37 (theorem) |  | `refused-typing-failed-fill-and-partial-fill` whole_click_test:697, names it |
| `partialFill`:72 (theorem) |  | `refused-typing-failed-fill-and-partial-fill` whole_click_test:697, names it |
| `operatorAnswer`:84 (theorem) |  | `refused-typing-failed-fill-and-partial-fill` whole_click_test:697, names it |
| `dated`:90 (theorem) |  | `dated-and-undated` whole_click_test:683, names it |
| `undated`:95 (theorem) |  | `dated-and-undated` whole_click_test:683, names it |

- Example declarations cited by a test: 5 of 16.
- No row (1; abbreviations, fixtures, proof steps, and theorems no test cites): `sameFeed`.

### `WholeClickTotal.lean` at mathlib4 `98e898ab67` (V-LEAN-62)

Its theorems say that a click never ends in an error on consistent input. No test cites one, and no function is written from it.

- Example declarations cited by a test: 2 of 7.
- No row (18; abbreviations, fixtures, proof steps, and theorems no test cites): `chosenField`, `selected_lookup`, `lookup_facts`, `failure_kind`, `no_missingTarget`, `no_emptySet`, `no_missingPin`, `Consistent`, `feed_kept`, `resume_id`, `no_error`, `apply_id`, `consistent_kept`, `Record`, `Record.original`, `decode`, `click`, `agrees`.

### `WholeClickUnnamed.lean` at mathlib4 `cb59f7e0d0` (V-LEAN-59)

| Lean | Clojure | Checked by |
|---|---|---|
| `entry`:21 | `mission_menu/entry` 89 | `unnamed-dispositions` mission_menu_test:70<br>`unnamed-need` mission_menu_test:85, names it |
| `dispose`:25 | `mission_menu/dispose` 101 | `published-controls` mission_menu_test:47<br>`unnamed-dispositions` mission_menu_test:70, names it |
| `menu`:28 | `mission_menu/menu` 463 | `unnamed-prior` mission_classes_test:314, names it |
| `unnamedCandidate`:34 (theorem) |  | `unnamed-dispositions` mission_menu_test:70, names it |
| `prior`:39 (theorem) | `mission_run_record/beliefs` 178 | `unnamed-prior` mission_classes_test:314, names it |
| `priority`:55 | `mission_classes/eligible-classes` 168 | `priority-and-ordinary` mission_classes_test:338, names it |
| `habit`:57 | `mission_classes/weights` 179 | `mixed-record-check` whole_click_test:187, names it |
| `ordinary`:60 (theorem) |  | `priority-and-ordinary` mission_classes_test:338<br>`named-field` mission_classes_test:403, names it |
| `unnamed_scores_lower`:68 (theorem) |  | `priority-and-ordinary` mission_classes_test:338, names it |
| `namedWins`:87 (theorem) | `mission_classes/choose` 226 | `priority-and-ordinary` mission_classes_test:338, names it |
| `unnamedWins`:93 (theorem) | `mission_classes/choose` 226 | `priority-and-ordinary` mission_classes_test:338, names it |
| `named`:128 | `mission_classes/separate-mixed` 92 | `shared-key` mission_classes_test:369, names it |
| `sameTarget`:130 (theorem) |  | `shared-key` mission_classes_test:369, names it |
| `weights`:137 | `mission_classes/weights` 179 | `shared-key` mission_classes_test:369, names it |
| `outcome`:138 | `mission_classes/choose` 226 |  |
| `noUnnamed`:143 (theorem) | `mission_classes/choose` 226 | `priority-and-ordinary` mission_classes_test:338, names it |
| `comparison`:164 | `mission_classes/eligible-classes` 168 | `shared-key` mission_classes_test:369<br>`mixed-record-check` whole_click_test:187, names it |
| `alternative`:175 | `mission_expanded_record/alternative` 32 | `fixture-decision` whole_click_test:61, reached through the run |
| `explain`:191 | `mission_expanded_record/explain` 154 | `mixed-record-check` whole_click_test:187, names it |
| `run`:224 | `mission_run_record/run` 222 | `fixture-decision` whole_click_test:61, names it |
| `lookup`:233 | `whole_click/lookup` 50 | `unnamed-prior` mission_classes_test:314<br>`fixture-decision` whole_click_test:61, names it |
| `hand`:236 | `whole_click/row-to-start` 70 | `ordered-failures` whole_click_test:92, calls it |
| `decide`:249 | `whole_click/decide` 136 | `fixture-decision` whole_click_test:61<br>`ordered-failures` whole_click_test:92<br>`fixture-click3` whole_click_test:413, calls it |
| `click`:260 | `whole_click/click` 265 | `named-field` mission_classes_test:403<br>`fixture-clicks` whole_click_test:246<br>`three-passages-through-whole-click` whole_click_test:386, calls it |
| `store'`:261 | `whole_click/store'` 279 | `errors-preserve-store` whole_click_test:725, names it |
| `firstAction`:266 (theorem) |  | `fixture-click3` whole_click_test:413, names it |
| `named_field`:271 (theorem) |  | `named-field` mission_classes_test:403<br>`named-field` whole_click_test:159, names it |

- Example declarations cited by a test: 17 of 46.
- No row (4; abbreviations, fixtures, proof steps, and theorems no test cites): `sameScore`, `namedOnly`, `reach`, `y`.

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
| `WholeClick.Example.Changed`: `refusedFirst`, `secondClick`, `keepStatement` (efbc5a7748, V-LEAN-104) | `click-entry/click!` over two clicks, the file changed between them | `click-entry-test/changed-refused-first-and-second-click`: 4 fits, then fit, type and fill, typing beliefs 1/2, 9/10, 9/10; `a-typed-row-keeps-its-statement-and-reading-after-a-new-text`: one attempt, statement and reading unchanged |
| `WholeClick.store'`, `WholeClick.checkpoint`, `ClickInputOn.patterns` (70c5987089, V-LEAN-100) | `saved-store/write!` replaces the chosen mission's file: the saved state and the mission's full patterns in one atomic write (form 2), because a saved fit cannot give the full pattern back. Both are compared with what was read, else `:stale`. A `:returned` entry needs its reasons and a boolean (`EntryOn.returned`, 82cecabe99); an older one is refused as `:return-held-result`, with no default. The file, its form and its lock are outside the Lean | the same test: the store on disk equals `store'`; `saved-store-test/full-patterns-keep-order-and-repeats-with-a-return`, `a-return-says-whether-its-click-held-a-result`, `bad-pattern-carriers-refuse-the-entire-store`, `another-process-changing-only-patterns-makes-a-write-stale` |
| `LifecycleClick.SavedOn.splits` (1ecc53eb72, V-LEAN-105, verified except a split whose parts are all built already) | **Partly.** `saved-store/saved-error`: a save without `:splits` is read (it resumes with none), `[]` is written, and a save holding a split is refused as `:splits-form-open`, because its form on disk is not settled. No move of the click makes a split yet | `saved-store-test/a-save-without-splits-is-readable-and-a-split-is-never-dropped` |
| `LifecycleClick.typingBelief` (c0a6b30a25, V-LEAN-106) | The rule is `lifecycle-click/typing-belief` (claude-78's C42); `click-entry/click!` records the value before and after each move | `click-entry-test/a-refused-statement-can-be-fitted-again-on-new-text`: 1/10 on the old text, 1/2 on the new, then 9/10 |
| `WholeClick.others_untouched` | `saved-store/write!` | the same test: the other mission's bytes do not change |
| `WholeClickTotal.Consistent` (a saved state is filed under its own id) | `saved-store/encode`, `saved-store/decode` | `saved-store-test/damaged-file-is-named-and-untouched` |
| `LifecycleClick.VerdictOn` (`fit`) at f081619236 (V-LEAN-89) | `seat-requests/fits-request`, `read-fits`, `fit-judge-request`, `read-fit-judgment`, `fits-answer`; sent by `seat-jobs/fits!`; called by `click-entry/click!` for a fit move | `seat-requests-test/two-fits-in-seat-order`: two fits with two judges, in order; `judgments-must-belong-to-their-fit`: swapped, missing or unread judgments give no answer; `seat-jobs-test/two-fits-go-to-one-judge-in-order`, `seat-jobs-test/failed-second-judge-stops-without-a-partial-answer` |
| `LifecycleClick.missing`, `thenYields` of the square as named by a seat, at b000c54228 (V-LEAN-101) | `click-entry/owed` (wanted less `lifecycle-click/finish`); `seat-requests/fits-request` numbers what is owed; `read-fits` puts the facts named under `:gives` into THEN. Numbering is outside the Lean. The refusal of a pattern that gives too little is in `lifecycle-click` (C35) | `seat-requests-test/gives-uses-the-numbered-request-and-keeps-the-seats-words`, `bad-gives-refuses-the-whole-batch-at-its-position`, `click-entry-test/a-numbered-claim-survives-fit-and-typing`, `an-empty-claim-leaves-the-mission-owed`, `the-fit-list-excludes-held-facts` |
| `LifecycleClick.QuotedCondition`, the lister's half of `JudgedList` at b000c54228 (V-LEAN-96, V-LEAN-101) | `condition-requests/conditions-request` asks one seat for the passages; `read-conditions` returns them in file order with the lister and text hash. `seat-jobs/list-conditions!` sends the question once and measures it. There is no judge or receipt yet, so it is not a `JudgedList`, and no click asks for one. Outside the Lean: comparing the words with the bytes at their place, reading ticks from those bytes, using the words as the fact, refusing repeats and overlaps | `condition-requests-test/the-list-is-in-file-order-with-the-quoted-facts`, `a-bad-quotation-refuses-the-whole-list`, `a-ticked-box-cannot-read-as-open`; `seat-jobs-test/listing-keeps-the-listers-cost-and-needs-a-judge`, `unknown-cost-keeps-the-whole-list` |
| `LifecycleClick.JudgedList`, the judge's half, at b000c54228 (V-LEAN-96, V-LEAN-101) | `condition-requests/conditions-judge-request` asks a second seat about the listed passages; `read-conditions-judgment` builds the `JudgedList` from the passages it kept, in file order, and only when it names nothing left out. Strikes, omissions and their reasons are outside the Lean (claude-67's ruling of 21:24 UTC 2026-12-31). `lifecycle-click/list-issue` decides whether the list is long enough. `seat-jobs/settle-conditions!` sends the lister's question, then the judge's. If something is left out, `condition-requests/conditions-again-request` returns the list to the lister with the judge's words, as often as the caller allows (no default); the later list is returned, not a merge. If it still fails there is no list, with the reason, seat and round. No click calls it | `condition-requests-test/the-kept-list-and-the-struck-passages-are-whole`: accepted by `list-issue` and used by `lifecycle-click/resume`; `an-omission-returns-the-strikes-and-no-list`, `the-click-decides-if-the-list-is-long-enough`, `judge-comes-from-the-job`; `seat-jobs-test/a-list-is-judged-in-one-round`: accepted by `list-issue`; `the-second-list-alone-is-judged-with-both-rounds-kept`, `the-return-limit-stops-at-the-last-omission`, `every-failed-question-stops-with-its-role-and-round` |
| `WholeClick.ClickInputOn.conditions`, `startIssue`; the saved `EntryOn.conditions` of `LifecycleClick.resumeOn`, at b000c54228 (V-LEAN-96, V-LEAN-101) | The rule is `whole-click/start-issue` and `lifecycle-click/list-issue` (claude-78's C36). The frame: `click-entry/click!` takes an optional `:conditions`, asks it once for the chosen mission, takes the issue before the first save and hands it to the replay check; `saved-store/saved-error` accepts a list only as the first entry and only if usable by its own text hash; `click-ending/page` lists what is open or says why the list was not used. No caller supplies a list. Outside the Lean: the page's words, and leaving out list markers when it prints a condition | `click-entry-test/a-judged-list-starts-once-and-survives-delivery`, `the-saved-list-wins-over-a-different-list`, `unusable-lists-name-the-reason-and-start-with-one-fact`, `the-original-issue-is-checked-against-the-trace`; `saved-store-test/only-a-usable-list-in-first-place-can-be-saved` |
| `LifecycleClick.FitReply`, its five fields as given; read only by `lifecycle-click/read-fit-reply` (f081619236, V-LEAN-89) | `seat-requests/fit-judge-request` asks for the words, `read-fit-judgment` and `fits-answer` hand the reply on whole. Nonblank words are the frame's own rule | `seat-jobs-test/three-judgments-keep-their-words-and-stated-verdicts`, `seat-requests-test/fit-words-are-required-and-nonblank` |
| `LifecycleClick.Example.denied`, `deniedThen` (f081619236, V-LEAN-89) | `click-entry/click!`; `click-ending/page` gives the words and says when verdict and answers disagree | `click-entry-test/a-fit-that-denies-its-own-grounds-is-never-typed`: for each question, saved as does-not, untyped, read back in a second JVM, named as answered in the next click; `page-keeps-the-words-and-reports-both-directions-of-disagreement` |
| `LifecycleClick.invalidFitJudge` (25f9208733, V-LEAN-86) | `click-entry/click!` refuses an unnamed seat, or fitter and judge the same, before any reading or question | `click-entry-test/missing-arguments-and-same-seat-precede-all-io`, `a-denial-by-an-invalid-judge-counts-for-nothing-on-the-page` |
| `LifecycleClick.VerdictOn` (`noneFits`), `LifecycleClick.noneAnswer` | the same, for none fits; called by `click-entry/click!`; the next choice is to write a pattern | `seat-requests-test/none-answer-retains-the-tension`, `seat-requests-test/empty-is-not-none`, `seat-jobs-test/no-fit-sends-only-the-fitter-question`, `click-entry-test/none-fits-leads-to-a-write-without-another-question` |
| `LifecycleClick.VerdictOn` (`supply`), `writePattern`, `needsWrite`, `additions`, `next`, `nextFit`, and `Example.supply` (0fd1e0d027, V-LEAN-95) | `pattern-requests/write-pattern-request`, `written-pattern`: the question to a writer and its reader, which gives the supply and the text of a proposed pattern file. The judge is blank and the three answers are no, so a supply is never a fit. Sent by `seat-jobs/write-pattern!`; `click-entry/click!` puts the file into the run's own library and goes on with the view `next` gives. Outside Lean: the file and its wording, the rule that no file goes into futon3/library before Joe's word (the click ends there without asking a seat), and, provisionally until its Lean unit is verified, the refusal of a copy (`:copy-of`) | `pattern-requests-test/supply-is-proposed-and-never-a-fit`: through the click, the key comes first in the next view and the next move is a fit; `empty-supply-keeps-the-reason`, `id-and-copy-checks`, `headings-cannot-break-the-file`; `click-entry-test/a-written-pattern-is-judged-before-typing` (none fits, write, fit, type; replayed and read back in a second JVM), `live-library-is-never-a-writing-target`, `competing-pattern-files-are-never-replaced` |
| `LifecycleClick.VerdictOn` (`typing`, its verdict and receipt), `LifecycleHole.TypingVerdict` at c409f86ef3 (V-LEAN-79) | `seat-requests/adequacy-request`, `read-adequacy`; sent by `seat-jobs/adequacy!`; `click-entry/click!` builds the typing answer from the saved fit, asking this click’s judge and taking the name from the job | `seat-jobs-test/adequacy-is-one-question-with-one-measured-judge`, `seat-jobs-test/rejected-adequacy-requests-never-reach-agency`, `click-entry-test/typing-uses-this-clicks-judge-and-no-fitter`, `typing-uses-the-judge-from-the-job`, `the-earlier-fitter-cannot-judge-the-statement` |
| `LifecycleClick.VerdictOn.typing` and `EntryOn.typing` with their omissions and the judge's own verdict, `typingRead`, `contradictionRead`, `omittedAgrees` (011bd50417, V-LEAN-94) | `seat-requests/adequacy-request` numbers what the hole has to deliver, `read-adequacy` reads the numbers left out; `click-entry/click!` hands both on unread; `lifecycle-click/typing-read` decides; `saved-store` refuses a typing without them as `:typing-omissions`; `click-ending/page` names what is left out and says when verdict and omissions disagree | `click-entry-test/narrow-typing-and-contradiction-survive-the-click` (`OmissionExample`, two wanted facts put into the starting state by the test: no live mission has them), `saved-store-test/typing-requires-omissions-and-the-stated-verdict` |
| `LifecycleClick.invalidOmission` (011bd50417, V-LEAN-94) | `click-ending/page` words the reason; the reader refuses a number outside the list first | `click-entry-test/invalid-omission-retains-the-rendered-answer` (answer given to the click directly) |
| `LifecycleClick.EntryOn.typing`, its `found` and `covered`, at b000c54228 (V-LEAN-101) | `lifecycle-click` writes them (claude-78's C35); `saved-store/saved-error` requires both sets and recomputes nothing; `click-ending/page` tells the judge's omissions from the compared ones; `split-requests/split-draft-request` lists their union and what the statement would give | `click-entry-test/narrow-typing-and-contradiction-survive-the-click`, `delivery-requires-both-facts`, `an-earlier-click-cannot-narrow-the-goal`, `the-page-reads-the-recorded-sets-even-if-the-goal-differs`; `saved-store-test/typing-requires-omissions-and-the-stated-verdict`; `split-requests-test/draft-question-shows-the-union-and-only-narrow-statements` |
| `LifecycleClick.VerdictOn.typing` and `EntryOn.typing`, their `words`; `EntryOn.notDone`, its `textHash` (dd80d94311, V-LEAN-108) | `seat-requests/adequacy-request` asks the judge for a reason and `read-adequacy` hands it on byte for byte; `lifecycle-click` saves it, also in a refused typing (claude-78's C45); `saved-store` refuses a typing or a refused typing without it as `:judge-words`, and a "not done" without the hash as `:not-done`, each with the entry's place; `selection-feasibility/observation` requires the hash too; `click-ending/page` and the briefing give "The judge's reason". That the words may not be blank is the frame's own rule: the Lean takes any text | `click-entry-test/the-judges-words-survive-the-click-and-both-pages`, `rejected-typing-keeps-the-judges-words-on-disk`, `no-words-give-no-typing`; `saved-store-test/old-answers-and-unreadable-fill-name-the-entry`; `selection-feasibility-test/malformed-trail` |
| `LifecycleClick.FitNote`, `heldFit`, `sameEligibility` and its `judgment`, at f081619236 (V-LEAN-89) | `saved-store/write!` and `read-store` carry the full reading and separate span sets. `lifecycle-click/rebuild` restores the fit. Its judge stays in the note. A fitted entry whose judgment is missing or unreadable refuses the file as `:fit-judgment` | `saved-store-test/saved-corners-and-reading-survive-a-second-jvm`, `a-bad-fit-judge-does-not-block-the-store-or-allow-typing`, `unreadable-fit-judgments-refuse-the-file-on-read-and-write`, `a-readable-disagreement-and-rejected-notes-survive` |
| `LifecycleClick.answered` (by hash; the set comes from the caller) | `seat-requests/fits-request` names those patterns in the question | `seat-requests-test/answered-hashes-include-accepted-patterns` |
| `LifecycleFirstFit.judge_differs` | `seat-requests/fit-judge-request`, `seat-requests/adequacy-request` | `seat-requests-test/fitter-cannot-judge-even-with-a-claimed-name`: refused before a question exists |
| `LifecycleClick.canFill`, `LifecycleClick.assumed` at 1a1bc4ca06 (V-LEAN-91) | `seat-requests/work-request` takes the saved state and asks `lifecycle-click` both; the worker's and the judge's questions list the holes taken for granted | `seat-requests-test/work-only-on-an-eligible-typed-row`, `assumed-statements-follow-the-given-order` |
| `LifecycleTurn.HoleObservation` | `seat-requests/fill-observation`, all but the cost (below) | `seat-requests-test/exercise-fill-observations` |
| `LifecycleClick.fillClick`, `LifecycleClick.run_failed_fill` | the same observation with a cost, given to `lifecycle-click/apply` | the same test: 9/10 and filled, 1/10 and still typed; the cost is supplied by the test |
| `LifecycleClick.VerdictOn.fill` and `EntryOn.fill` with their assumptions, `wrongAssumptions` (1a1bc4ca06, V-LEAN-91) | `seat-requests/read-work-judgment`, `fill-verdict` hand on the judge's own list; `saved-store` refuses a fill without a list as `:fill-assumptions` | `click-entry-test/wrong-assumptions-keep-the-judges-answer`, `saved-store-test/fills-require-an-explicit-vector-of-strings-on-read-and-write`, `seat-requests-test/the-judges-list-is-carried-verbatim` |
| `LifecycleClick.VerdictOn.notDone`, `EntryOn.notDone`, `workerHistory` (5a84f8e2e8, V-LEAN-103) | `seat-requests/not-done-verdict` makes the answer from the question as sent, the worker's exact words and the job; `work-request` tells the next worker what was tried on this statement, and the judge is not told; `saved-store/saved-error` checks the entry as `:not-done`; `click-ending/page` gives the reason, the belief, and that an attempt follows an earlier one. Outside the Lean: the job id as the receipt, and the refusal of a report whose job was already recorded (`:repeated-receipt`, provisional until the Lean has a rule) | `click-entry-test/not-done-is-a-saved-report-even-without-a-cost`, `the-next-worker-sees-the-reason-and-the-judge-does-not`, `a-repeated-job-cannot-lower-belief-twice`, `a-job-repeated-within-one-click-stops-it-and-an-interrupted-page-names-the-attempt`, `assumptions-come-from-the-sent-question-even-when-the-state-would-differ`, `a-new-accepted-statement-cuts-off-earlier-reasons`; `saved-store-test/not-done-entries-have-exactly-the-report-and-two-rational-beliefs` |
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
| `WholeClick.Ending`, in words | `click-ending/page`, written as `ending.txt` beside `ending.edn`: the mission, each move's result from the trail entry it appended, the ending with each open hole's causes, ties in listed order and the location of judged or retained work; it scores and decides nothing. By claude-67's rulings of 21:24 and 21:25 UTC it says when a mission began without a list of conditions, and when a pattern was written and no work attempted | `click-entry-test/a-click-without-a-move-says-so`, `the-ending-page-tells-each-result-apart`, `a-return-page-names-each-open-hole-and-cause`, `a-fresh-mission-without-a-list-says-so-once`, `a-result-that-was-not-saved-is-not-called-saved`, `page-names-unmerged-work-and-its-closed-files`, `page-distinguishes-no-branch-from-unknown` |
| `LifecycleClick.EntryOn`, `Cause`, `delivered`, `WholeClick.Ending` (82cecabe99, V-LEAN-107), counted over several clicks | `click-briefing/page`: one page for Joe from the click directories a caller names, each click counted by its own saved changes; outside the Lean, and it scores nothing. Nothing calls it yet; it has no place for a verdict yet | `click-briefing-test/only-new-fills`: the overlapping fills A9 and A1 over two clicks; `counts-and-judgments`; `missing-write-is-not-a-save`; `decisions-still-standing`; `a-tie-between-missions-is-named` |
| `WholeClick.Example.failedRun` (mathlib4 c4f17d0648) | `click-entry/click!` | `click-entry-test/failed-fill-stops-with-moves-left`: fit, type, attempt, stop, belief 1/10. `a-click-without-a-move-says-so`: the next two clicks on the same store choose the mission again, make no move and leave its file's bytes unchanged |
| `LifecycleTurn.HoleObservation`, the cost | `seat-requests/fill-verdict`, from measured tokens and two provisional limits | `click-entry-test/measured-level-boundaries`, `click-entry-test/unknown-cost-preserves-the-commit-without-a-verdict` |
| `LifecycleSplit.Proposal`, `Part` as drafted, `shares`, `Fitted` (proposer = fitter), `used` (1a1bc4ca06, V-LEAN-91) | `split-requests/split-draft-request` asks the fitter of the cited pattern and lists what the parts must deliver and the names already taken; `drafted-proposal` returns an unreviewed proposal with `lifecycle-split/shares`. It checks the reply's form only; `Valid` stays with `lifecycle-split/eligibility`. `seat-jobs/split-draft!` sends the question once and measures the job; an unknown cost does not withhold the draft. No click calls it. Not in the Lean: how a question reaches a seat and what it costs; the answer "no such division", returned with its words; the `blueprints/` patterns as reading. A row without an accepted statement cannot be asked | `split-requests-test/drafting-example-plan-before-and-after-review` (`Example.plan`, accepted once reviewed, shares 1/10 and 1/10), `nested-draft-reserves-the-first-splits-names` (`Nested.one`, `two`), `two-parts-of-one-name-reach-the-checker-and-are-refused`, `shares-and-needs-stay-in-draft-order`, `seat-jobs-test/draft-and-review-are-two-independent-questions` |
| `LifecycleSplit.approved`: `Proposal.review`, `Part.vote`, `Part.feasibility`, `patternName` (1a1bc4ca06, V-LEAN-91) | `split-requests/split-review-request`, `reviewed-proposal`: one judge, not the proposer, about the assembly and each part; a no is kept as a no. `seat-jobs/split-review!` sends the question once and measures the judge's job; an unknown cost returns no proposal and keeps the whole reply. Nothing in src calls it, proposes a split or applies one. Outside the Lean (claude-67's ruling on item 53, provisional): the judge is given the library's `blueprints/` patterns to read and names in words those the split fails; kept in `:blueprints`, read by no verdict | `split-requests-test/plan-passes-with-the-jobs-judge-and-the-supplied-cost` (`Example.plan`, accepted), `mixed-plan-and-votes-only` (`mixedPlan`, `votesOnly`), `inadequate-assembly-and-part-stay-separate`, `parts-must-match-exactly`, `blueprint-comments-leave-the-plan-and-approval-alone`, `seat-jobs-test/split-review-measures-only-the-judge-at-both-limits`, `negative-split-answers-reach-the-checker`, `unknown-split-cost-keeps-the-whole-answer-and-its-refusal` |
| Outside Lean, claude-67 item 16 | `seat-jobs/read-commit` and `fill!` keep the commit, branches, changed files, futon2 closed-set paths and merge status with the work exchange. `click-entry/click!` also keeps these on an ending without a verdict. Delivery still follows `LifecycleClick.apply` | `seat-jobs-test/branch-diff-and-ancestry-follow-the-common-repository`, `no-main-is-unknown-not-an-empty-diff`, `failed-location-checks-keep-the-commit-and-ask-the-judge` |
| `SituatedMove.ties` (70c5987089, V-LEAN-100); the count is claude-67's item 43 | `click-entry/click!` counts the moves taken whose plan was tied (`:plan-ties`) and whose choice of hole was tied (`:hole-ties`) in `ending.edn`; `click-ending/page` names each, taken in listed order | `click-entry-test/the-first-choice-counts-on-resume`, `the-hole-tie-is-counted-separately`, `tied-fits-name-both-patterns-in-order`, `tie-uses-the-listed-order` |

**Stated in the Lean, not yet carried:**
- a page for the first move, the plan and the choice of a hole;
- choosing the next move by the plan (entry 13), and learning beyond the saved beliefs; `over-budget` is never produced, because no budget is stated.
