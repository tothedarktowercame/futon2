# War Machine: Lean to Clojure, declaration by declaration

One row per Lean declaration the build implements (`WM-BOARD.md`, section 3). Each coordinator keeps their own section current at every merge: layer 1 is claude-77's, layers 2 and 3 on a mission and the whole click are claude-78's, the frame around a click is claude-79's.

## Layer 1 (claude-77)

Code: futon2 main `0b01dfd9a`; Lean read at mathlib4 `4f3d3ff224`. 323 rows. Clojure namespaces are under `futon2.aif.wm`. No line numbers, because they go stale. The whole click, including missions that name no benefit (`WholeClickUnnamed`), is in claude-78's section.

- **Verified by:** the last verification that covered the declaration's present text or, where a newer text is still being verified, the last one that passed.
- **State:** *built* means merged to main with a test. **None is wired:** a live click refuses at layer 1.
- **Test:** the words after the name say what it compares.
  - *Lean value*: a value the Lean proves for one of its examples; real numbers are compared as decimals.
  - *Lean refusal*: a refusal or ending the Lean states.
  - *record check*: a stored record is checked again, or altered and rejected.
  - *law on fixtures* or *on live inputs*: a Lean theorem tried on a few cases, which does not prove it for the code.
  - *hand-worked value*: worked out from the definition, not proved in the Lean.
- **Where the rows come from:** 308 are carried over from the table of 30 December, 15 are new or rewritten. A script checked that every declaration, function and test named here exists; it does not check meaning. For 182 of the carried rows a named test has been edited since. I have not re-read those tests one by one, so their words in the Test column date from 30 December.
- **Replaced:** `revise`, `reason`, `dispose`, `Account`, `Disposition` and `linkedCandidates` of `SelectionBenefitRequired` have no function any more; `WholeClickUnnamed.entry` and `dispose` took their place.
- **Differs from the Lean by ruling:** the budget test, see `SelectionLumped.run`.
- **No row:** `SelectionDraw` (`mission-inputs/draw!` reads a draw, but by ruling nothing is built on one). Other definitions without a function, and theorems no test exercises, are listed as of 30 December in `~/storage/c77/layer1-correspondence.md`, part (a).
- **To check the names in this section again:** `python3 ~/storage/c77/correspondence/check.py <this file> <futon2 commit> <mathlib4 commit>`.

### `SelectionCascadeScores.lean` (unit 1)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `scorePolicy` | V-LEAN-21 | `mission-choice/score-policy`<br>`mission-survivors/at-target` | `mission-choice-test/cascade-trial`, Lean value<br>`mission-choice-test/bounded-choice`, Lean value | built | the run scores by class instead (unit 20 `scoredBy`) |
| `noPick` (theorem) | V-LEAN-21 | `mission-choice/score-policy` | `mission-choice-test/no-pick`, law on fixtures | built |  |

### `SelectionCascadeTrial.lean` (unit 2)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Menu` | V-LEAN-22 | `mission-menu/build`<br>`mission-survivors/pack` | `mission-menu-test/per-candidate-reading`, Lean value<br>`mission-survivors-test/unit-twelve`, Lean value | built |  |
| `row` | V-LEAN-22 | `mission-choice/score-policy` | `mission-choice-test/cascade-trial`, Lean value | built |  |
| `pick` | V-LEAN-22 | `mission-choice/score-policy` | `mission-choice-test/cascade-trial`, Lean value | built |  |
| `score` | V-LEAN-22 | `mission-choice/score-policy` | `mission-choice-test/cascade-trial`, Lean value | built |  |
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
| `Alternative` | V-LEAN-39 | `mission-expanded-record/alternative` | `mission-expanded-record-test/accepted`, Lean value | built |  |
| `alternative` | V-LEAN-39 | `mission-expanded-record/alternative` | `mission-expanded-record-test/accepted`, Lean value | built |  |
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

### `SelectionLumped.lean` (unit 20)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Key` | V-LEAN-40 | `mission-classes/label` | `mission-classes-test/one-class`, Lean value<br>`mission-classes-test/larger-total-loses`, Lean value | built |  |
| `label` | V-LEAN-40 | `mission-classes/label` | `mission-classes-test/one-class`, Lean value<br>`mission-classes-test/larger-total-loses`, Lean value | built |  |
| `firing` | V-LEAN-40 | `mission-classes/firing`<br>`mission-classes/shape` | `mission-classes-test/one-class`, Lean value<br>`mission-classes-test/exact-key-and-uncertified-action`, hand-worked value | built |  |
| `shape` | V-LEAN-40 | `mission-classes/firing`<br>`mission-classes/shape` | `mission-classes-test/one-class`, Lean value<br>`mission-classes-test/exact-key-and-uncertified-action`, hand-worked value | built |  |
| `predictMass` | V-LEAN-40 | `mission-classes/predict-mass`<br>`mission-classes/terms-of` | `mission-classes-test/exact-terms`, hand-worked value | built |  |
| `termsOf` | V-LEAN-40 | `mission-classes/predict-mass`<br>`mission-classes/terms-of` | `mission-classes-test/exact-terms`, hand-worked value | built |  |
| `assess` | V-LEAN-40 | `mission-classes/assess`<br>`mission-classes/evaluate` | `mission-classes-test/one-class`, Lean value<br>`mission-classes-test/first-fault`, Lean refusal | built |  |
| `evaluate` | V-LEAN-40 | `mission-classes/assess`<br>`mission-classes/evaluate` | `mission-classes-test/one-class`, Lean value<br>`mission-classes-test/first-fault`, Lean refusal | built |  |
| `I` | V-LEAN-40 | `mission-survivors/pairs` | `mission-classes-test/one-class`, Lean value | built | an index into the pairs |
| `classes` | V-LEAN-40 | `mission-classes/classes` | `mission-classes-test/one-class`, Lean value<br>`mission-classes-test/larger-total-loses`, Lean value | built |  |
| `members` | V-LEAN-40 | `mission-classes/classes` | `mission-classes-test/one-class`, Lean value<br>`mission-classes-test/larger-total-loses`, Lean value | built |  |
| `size` | V-LEAN-40 | `mission-classes/classes` | `mission-classes-test/one-class`, Lean value<br>`mission-classes-test/larger-total-loses`, Lean value | built |  |
| `weight` | V-LEAN-40 | `mission-classes/class-trial` | `mission-classes-test/larger-total-loses`, Lean value<br>`mission-classes-test/all-admitted-enter-z`, hand-worked value | built | formed inside the engine's trial, not stored separately |
| `Z` | V-LEAN-40 | `mission-classes/class-trial` | `mission-classes-test/larger-total-loses`, Lean value<br>`mission-classes-test/all-admitted-enter-z`, hand-worked value | built | formed inside the engine's trial, not stored separately |
| `value` | V-LEAN-40 | `mission-classes/evaluate` | `mission-classes-test/larger-total-loses`, Lean value | built |  |
| `g` | V-LEAN-40 | `mission-classes/evaluate` | `mission-classes-test/larger-total-loses`, Lean value | built |  |
| `share` | V-LEAN-40 | `mission-classes/share` | `mission-classes-test/larger-total-loses`, Lean value | built |  |
| `fault` | V-LEAN-40 | `mission-classes/fault` | `mission-classes-test/first-fault`, Lean refusal | built |  |
| `choose` | V-LEAN-40 | `mission-classes/choose` | `mission-classes-test/one-class`, Lean value<br>`mission-classes-test/larger-total-loses`, Lean value | built |  |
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

### `SelectionRunRecord.lean` (unit 21)

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Raw` | V-LEAN-59 | `mission-inputs/assemble`<br>`mission-inputs/read-inputs!` | `mission-run-record-test/first-and-second`, Lean value<br>`mission-inputs-test/raw-slice`, hand-worked value | built |  |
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
| `menu` | V-LEAN-59 | `mission-menu/build`<br>`mission-choice/menu-inputs` | `mission-run-record-test/first-and-second`, Lean value | built | for missions that name a benefit; a field with unnamed ones follows `WholeClickUnnamed` |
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

### `SelectionMissionEvidence.lean`

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Lookup` | V-LEAN-59 | `mission-choice/menu-inputs` | `mission-choice-test/reading`, hand-worked value | built | mission id with benefit key |
| `readFor` | V-LEAN-59 | `mission-choice/read-for` | `mission-choice-test/reading`, Lean value | built |  |
| `missionInputs` | V-LEAN-59 | `mission-choice/menu-inputs` | `mission-classes-test/unnamed-prior`, hand-worked value<br>`whole-click-test/after-first-and-peers`, Lean value | built |  |
| `missionMenu` | V-LEAN-59 | `mission-menu/build`<br>`mission-choice/menu-inputs` | `whole-click-test/after-first-and-peers`, Lean value | built |  |
| `singlePending` (theorem) | V-LEAN-59 | `mission-choice/read-for` | `mission-choice-test/reading`, Lean value<br>`mission-run-record-test/typing-supplies-one-pending-report`, law on fixtures | built |  |
| `setPending` (theorem) | V-LEAN-59 | `mission-choice/read-for` | `mission-choice-test/reading`, Lean value<br>`mission-run-record-test/set-and-unnamed-readings`, law on fixtures | built |  |

## Layers 2 and 3 on a mission, and the whole click (claude-78)

Code: futon2 main `68c967838`; the `LifecycleSplit` and `LifecycleNestedSplit` rows at `e9e9b8d36`, the `CascadeBuildPlanPreference`, `SituatedTypingChoice` and `SituatedMissionTrial` rows at `195f2f40b`, the ruling 29 B rows at `bd742ae13`, `feedEnding` and `Example.renumbered` at `fcb21c032`, the `SituatedHandOver` rows at `3edf2972d`. Line numbers are those of `3edf2972d`. State of every row below: **verified** in Lean and **built** in Clojure; **none is wired** to a live entry.

- **How it was made:** a script matched each Lean declaration to the function with the same name or whose docstring cites it, and to the tests whose comments cite it. I corrected the wrong matches by hand. It is a reading, not a proof that the two agree.
- **Checked by:** "names it" means the test's comment cites the declaration and checks a Lean value, refusal or law. "calls it" means the test only calls the function. An empty cell means neither was found: a private function reached through its caller, or a gap.
- **Private functions** are listed where they carry the definition.
- **Later Lean:** newer commits change some of these files (entry 6c). The rows follow the commits given, not the newest.

### `LifecycleFirstFit.lean` at mathlib4 `6dd29103ce` (V-LEAN-58)

| Lean | Clojure | Checked by |
|---|---|---|
| `Cited`:30 | `lifecycle_first_fit/cited-conditions` 138 | `conditions` lifecycle_first_fit_test:146, names it |
| `CitedFit`:38 | `lifecycle_first_fit/cited-conditions` 138<br>`lifecycle_first_fit/row-conditions` 131 | `outstanding-goals` lifecycle_first_fit_test:125, names it |
| `proposal`:94 | `lifecycle_first_fit/proposal` 202 |  |
| `rejected_pattern`:124 (theorem) |  | `written-and-rejected` lifecycle_first_fit_test:58, names it |
| `facts`:147 | `lifecycle_first_fit/facts` 16 | `held-sources` lifecycle_click_test:498<br>`previous-menu` lifecycle_click_test:534, names it |
| `question`:149 | `lifecycle_first_fit/question` 97 | `latest-question` lifecycle_first_fit_test:88, names it |
| `asked`:152 | `lifecycle_first_fit/asked` 102 | `latest-question` lifecycle_first_fit_test:88, names it |
| `openQuestion`:155 | `lifecycle_first_fit/open-question?` 107 | `latest-question` lifecycle_first_fit_test:88, names it |
| `latest`:159 (theorem) | `lifecycle_first_fit/open-question?` 107 | `latest-question` lifecycle_first_fit_test:88, names it |
| `DistinctGoals`:164 | `lifecycle_first_fit/distinct-goals?` 155 | `distinct-goals` lifecycle_first_fit_test:102, names it |
| `EligibleIndex`:168 | `lifecycle_first_fit/row-conditions` 131<br>`lifecycle_first_fit/distinct-then?` 164<br>`lifecycle_first_fit/eligibility` 183 | `distinct-goals` lifecycle_first_fit_test:102<br>`outstanding-goals` lifecycle_first_fit_test:125<br>`conditions` lifecycle_first_fit_test:146, names it |
| `NoEligibleIndex`:181 | `lifecycle_first_fit/no-eligible?` 193 | `passages-and-fit` lifecycle_first_fit_test:40<br>`latest-question` lifecycle_first_fit_test:88<br>`malformed` lifecycle_first_fit_test:173, calls it |
| `transfer`:191 (theorem) | `lifecycle_first_fit/eligibility` 183 | `passages-and-fit` lifecycle_first_fit_test:40<br>`two-rows` lifecycle_first_fit_test:74<br>`latest-question` lifecycle_first_fit_test:88, calls it |
| `good`:228 | `plan_typing_choice/good?` 50 | `good-and-masked` plan_typing_choice_test:99, names it |
| `allowable`:248 (theorem) | `plan_typing_choice/good?` 50 | `good-and-masked` plan_typing_choice_test:99, names it |
| `entryFor`:281 | `lifecycle_first_fit/write` 216 | `written-and-rejected` lifecycle_first_fit_test:58<br>`two-rows` lifecycle_first_fit_test:74<br>`distinct-goals` lifecycle_first_fit_test:102, calls it |
| `breadcrumb`:287 | `lifecycle_first_fit/asked` 102<br>`lifecycle_first_fit/write` 216 | `written-and-rejected` lifecycle_first_fit_test:58<br>`two-rows` lifecycle_first_fit_test:74<br>`distinct-goals` lifecycle_first_fit_test:102, calls it |
| `replaceRow`:300 | `lifecycle_first_fit/replace-row` 211 |  |
| `write`:303 | `lifecycle_first_fit/write` 216 | `written-and-rejected` lifecycle_first_fit_test:58<br>`two-rows` lifecycle_first_fit_test:74<br>`distinct-goals` lifecycle_first_fit_test:102, calls it |
| `fresh_agrees`:311 (theorem) |  | `written-and-rejected` lifecycle_first_fit_test:58, names it |
| `keepsGoals`:386 (theorem) | `lifecycle_first_fit/write` 216 | `distinct-goals` lifecycle_first_fit_test:102<br>`click-keeps-goals` lifecycle_click_test:291, names it |

- Example declarations cited by a test: 25 of 43.
- No row (34; abbreviations, fixtures, proof steps, and theorems no test cites): `judge_differs`, `needs_citation`, `past_end`, `ofHoleFit`, `fromPatternInput`, `openRow`, `start_has_fit`, `judged`, `firstTyping`, `typed_after`, `rejected_unchanged`, `citedRecord`, `Catalogue`, `Index`, `noCitedFit_implies`, `appended`, `newPatterns_then_fit`, `newPattern_then_fit`, `addedSquare`, `sequence`, `weight`, `validWrite`, `after`, `rejectedWrite`, `refusalQuestion`, `refusedAgain`, `otherQuestion`, `acceptedWrite`, `otherGoal`, `others`, `sameHeld`, `partialReport`, `noRetyping`, `typedFit`.

### `LifecycleClick.lean` at mathlib4 `98e898ab67` (V-LEAN-62)

| Lean | Clojure | Checked by |
|---|---|---|
| `Action`:23 | `lifecycle_click/actions` 81 | `saved-and-actions` lifecycle_click_test:34<br>`agrees` lifecycle_click_test:51<br>`mixed-priors` lifecycle_click_test:69, calls it |
| `VerdictOn`:30 | `lifecycle_click/verdict?` 197 |  |
| `EntryOn`:36 | `lifecycle_click/apply` 229 | `mismatch-keeps-typing` lifecycle_click_test:342<br>`wrong-hole-and-invalid-receipts` lifecycle_click_test:380<br>`held-sources` lifecycle_click_test:498, calls it |
| `SavedOn`:41 | `lifecycle_click/resume` 23 | `saved-and-actions` lifecycle_click_test:34<br>`run-two` lifecycle_click_test:153<br>`fresh-agreement` lifecycle_click_test:242, calls it |
| `Verdict`:45 | `lifecycle_click/verdict?` 197 |  |
| `Saved`:47 | `lifecycle_click/resume` 23<br>`lifecycle_click/check` 264 | `saved-and-actions` lifecycle_click_test:34, names it |
| `judgments`:51 | `lifecycle_click/judgments` 153 | `exhausted-and-reopened` lifecycle_click_test:178<br>`refusal-bound` lifecycle_click_test:197<br>`blocked-second-and-other-row` lifecycle_click_test:216, calls it |
| `typingBelief`:56 | `lifecycle_click/typing-belief` 158 | `run-two` lifecycle_click_test:153<br>`fresh-agreement` lifecycle_click_test:242<br>`delivered-second` lifecycle_click_test:270, calls it |
| `fresh`:62 | `lifecycle_click/fresh` 13 | `fresh-agreement` lifecycle_click_test:242, calls it |
| `freshGoal`:66 (theorem) | `lifecycle_click/fresh` 13 | `fresh-agreement` lifecycle_click_test:242, names it |
| `resume`:71 | `lifecycle_click/resume` 23 | `saved-and-actions` lifecycle_click_test:34, names it |
| `settled`:76 | `lifecycle_click/settled?` 41 | `blocked-second-and-other-row` lifecycle_click_test:216<br>`fresh-agreement` lifecycle_click_test:242<br>`covered` lifecycle_click_test:456, calls it |
| `delivered`:81 | `lifecycle_click/delivered` 50 | `done-stays` lifecycle_click_test:413, names it |
| `finish`:85 | `lifecycle_click/finish` 32 | `finish-and-report` lifecycle_click_test:310, names it |
| `sources`:87 (theorem) | `lifecycle_click/sources` 58 | `held-sources` lifecycle_click_test:498, names it |
| `agrees`:95 (theorem) | `lifecycle_click/delivered` 50 | `agrees` lifecycle_click_test:51<br>`finish-and-report` lifecycle_click_test:310<br>`held-sources` lifecycle_click_test:498, names it |
| `freshOpen`:109 (theorem) |  | `fresh-agreement` lifecycle_click_test:242, names it |
| `filledDone`:113 (theorem) | `lifecycle_click/settled?` 41 | `blocked-second-and-other-row` lifecycle_click_test:216<br>`fresh-agreement` lifecycle_click_test:242<br>`covered` lifecycle_click_test:456, calls it |
| `canFill`:117 | `lifecycle_click/can-fill?` 72 | `saved-and-actions` lifecycle_click_test:34, names it |
| `actions`:126 | `lifecycle_click/actions` 81 | `saved-and-actions` lifecycle_click_test:34, names it |
| `noWork`:128 (theorem) | `lifecycle_click/actions` 81 | `held-sources` lifecycle_click_test:498, names it |
| `Work`:136 | `lifecycle_click/actions` 81 | `saved-and-actions` lifecycle_click_test:34<br>`agrees` lifecycle_click_test:51<br>`mixed-priors` lifecycle_click_test:69, calls it |
| `idle`:137 | `lifecycle_click/actions` 81 | `saved-and-actions` lifecycle_click_test:34, names it |
| `prior`:139 | `lifecycle_click/prior` 100 | `saved-and-actions` lifecycle_click_test:34, names it |
| `direct`:143 | `lifecycle_click/direct` 108 | `saved-and-actions` lifecycle_click_test:34<br>`mixed-priors` lifecycle_click_test:69, names it |
| `channel`:149 | `lifecycle_click/channel` 114 |  |
| `forecast`:153 | `lifecycle_click/forecast` 119 | `saved-and-actions` lifecycle_click_test:34<br>`mixed-priors` lifecycle_click_test:69, calls it |
| `trial`:168 | `lifecycle_click/trial` 126 | `decision-and-check` lifecycle_click_test:437, names it |
| `directG`:173 (theorem) | `lifecycle_click/trial` 126 | `mixed-priors` lifecycle_click_test:69, names it |
| `minimum`:200 (theorem) | `lifecycle_click/choose` 137 | `mixed-priors` lifecycle_click_test:69, names it |
| `best`:205 | `lifecycle_click/choose` 137 | `saved-and-actions` lifecycle_click_test:34<br>`agrees` lifecycle_click_test:51<br>`mixed-priors` lifecycle_click_test:69, calls it |
| `decision`:207 | `lifecycle_click/choose` 137 | `saved-and-actions` lifecycle_click_test:34<br>`agrees` lifecycle_click_test:51<br>`mixed-priors` lifecycle_click_test:69, calls it |
| `choose`:211 | `lifecycle_click/choose` 137 | `decision-and-check` lifecycle_click_test:437, names it |
| `previous`:215 (theorem) |  | `mixed-priors` lifecycle_click_test:69<br>`run-two` lifecycle_click_test:153<br>`delivered-second` lifecycle_click_test:270, names it |
| `selected`:247 (theorem) | `lifecycle_click/choose` 137 | `saved-and-actions` lifecycle_click_test:34<br>`agrees` lifecycle_click_test:51<br>`mixed-priors` lifecycle_click_test:69, calls it |
| `chooses`:272 (theorem) | `lifecycle_click/choose` 137 | `saved-and-actions` lifecycle_click_test:34<br>`agrees` lifecycle_click_test:51<br>`mixed-priors` lifecycle_click_test:69, calls it |
| `update`:279 | `lifecycle_click/update` 167 | `run-failed-fill` lifecycle_click_test:349, calls it |
| `marginal`:284 (theorem) | `lifecycle_click/update` 167 | `run-failed-fill` lifecycle_click_test:349, calls it |
| `writeFill`:288 | `lifecycle_click/write-fill` 207 |  |
| `apply`:292 | `lifecycle_click/apply` 229 | `wrong-hole-and-invalid-receipts` lifecycle_click_test:380<br>`done-stays` lifecycle_click_test:413<br>`decision-and-check` lifecycle_click_test:437, names it |
| `applyTyping`:319 (theorem) | `lifecycle_click/apply` 229 | `mismatch-keeps-typing` lifecycle_click_test:342<br>`wrong-hole-and-invalid-receipts` lifecycle_click_test:380<br>`held-sources` lifecycle_click_test:498, calls it |
| `refusedTyping`:332 (theorem) | `lifecycle_click/apply` 229 | `exhausted-and-reopened` lifecycle_click_test:178, names it |
| `click`:353 | `lifecycle_click/click` 254 | `decision-and-check` lifecycle_click_test:437, names it |
| `Refusals`:375 |  | `refusal-bound` lifecycle_click_test:197, names it |
| `afterRefusal`:382 (theorem) |  | `refusal-bound` lifecycle_click_test:197, names it |
| `refusalBound`:397 (theorem) |  | `refusal-bound` lifecycle_click_test:197, names it |
| `clickPattern`:429 (theorem) | `lifecycle_click/click` 254 | `exhausted-and-reopened` lifecycle_click_test:178, names it |
| `fillKeeps`:440 (theorem) |  | `click-keeps-goals` lifecycle_click_test:291, names it |
| `clickKeeps`:461 (theorem) | `lifecycle_click/click` 254 | `click-keeps-goals` lifecycle_click_test:291, names it |
| `click_total`:478 (theorem) | `lifecycle_click/click` 254 | `run-two` lifecycle_click_test:153<br>`exhausted-and-reopened` lifecycle_click_test:178<br>`refusal-bound` lifecycle_click_test:197, calls it |
| `done_stays`:480 (theorem) |  | `done-stays` lifecycle_click_test:413, names it |
| `half`:522 (theorem) | `lifecycle_click/direct` 108 | `saved-and-actions` lifecycle_click_test:34, names it |
| `Wins`:528 |  | `run-two` lifecycle_click_test:153, names it |
| `two`:532 (theorem) |  | `run-two` lifecycle_click_test:153, names it |
| `typingChoice`:566 (theorem) |  | `run-two` lifecycle_click_test:153, names it |
| `fillChoice`:572 (theorem) |  | `run-two` lifecycle_click_test:153, names it |
| `fillClick`:632 (theorem) | `lifecycle_click/apply` 229 | `mismatch-keeps-typing` lifecycle_click_test:342, names it |
| `run_two`:643 (theorem) |  | `run-two` lifecycle_click_test:153, names it |
| `exhausted`:666 (theorem) |  | `exhausted-and-reopened` lifecycle_click_test:178, names it |
| `reopened`:693 (theorem) |  | `exhausted-and-reopened` lifecycle_click_test:178, names it |
| `run_rejected`:713 (theorem) |  | `run-rejected` lifecycle_click_test:325, names it |
| `unnamed_run`:737 (theorem) |  | `run-two` lifecycle_click_test:153, names it |
| `wrong_hole`:744 (theorem) |  | `wrong-hole-and-invalid-receipts` lifecycle_click_test:380, names it |
| `sharedGoal`:752 (theorem) |  | `blocked-second-and-other-row` lifecycle_click_test:216, names it |
| `blockedSecond`:769 (theorem) |  | `blocked-second-and-other-row` lifecycle_click_test:216, names it |
| `sameTrial`:927 (theorem) | `lifecycle_click/trial` 126 | `fresh-agreement` lifecycle_click_test:242, names it |
| `oneEligible`:962 (theorem) |  | `fresh-agreement` lifecycle_click_test:242, names it |
| `agreement`:982 (theorem) |  | `fresh-agreement` lifecycle_click_test:242, names it |
| `resume_run`:1013 (theorem) |  | `resume-run` lifecycle_click_test:426, names it |

- Example declarations cited by a test: 11 of 16.
- No row (28; abbreviations, fixtures, proof steps, and theorems no test cites): `Entry`, `menu`, `trialOn`, `scoreOn`, `G`, `choose_eq`, `typingPattern`, `clickTyping`, `clickRefused`, `rowBound`, `retryG`, `state`, `evidence`, `passage`, `patternOn`, `pattern`, `catalogue`, `proposal`, `judge`, `eligible`, `typeClick`, `first`, `second`, `oneRefusal`, `alternative`, `retry`, `twoRows`, `oneProposal`.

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
| `LifecycleFirstStep.typeG`:97 | `lifecycle_first_step/decide` 133 | `scores-and-selection` lifecycle_first_step_test:21, checks it without naming it |
| `LifecycleFirstStep.stopG`:98 | `lifecycle_first_step/decide` 133 | `scores-and-selection` lifecycle_first_step_test:21, checks it without naming it |
| `LifecycleFirstStep.scores`:106 (theorem) | `lifecycle_first_step/decide` 133 | `scores-and-selection` lifecycle_first_step_test:21, names it |
| `LifecycleClick.retryScore`:658 (theorem) | `lifecycle_click/choose` 137 | `mixed-priors` lifecycle_click_test:69<br>`run-failed-fill` lifecycle_click_test:349, names it |
| `LifecycleClick.retryOrder`:678 (theorem) | `lifecycle_click/choose` 137 | `run-failed-fill` lifecycle_click_test:349, names it |
| `LifecycleClick.zeroScore`:693 (theorem) | `lifecycle_click/choose` 137 | `zero-score` lifecycle_click_test:370, names it |
| `LifecycleClick.zeroOrder`:718 (theorem) | `lifecycle_click/choose` 137 | `zero-score` lifecycle_click_test:370, names it |
| `LifecycleClick.freshWins`:755 (theorem) | `lifecycle_click/choose` 137 | `mixed-priors` lifecycle_click_test:69, names it |
| `LifecycleClick.run_failed_fill`:1048 (theorem) | `lifecycle_click/choose` 137 | `run-failed-fill` lifecycle_click_test:349, names it |
| `LifecycleSplit.Example.afterMismatch`:779 (theorem) | `lifecycle_click/choose` 137 | `stable-work` lifecycle_split_test:382, names it |
| `LifecycleNestedSplit.Nested.oldFirst`:315 (theorem) | `lifecycle_split/work` 380 | `nested-readings` lifecycle_split_test:453, names it |
| `WholeClick.Example.failedRun`:533 (theorem) | `click_entry/click!` 289 | `failed-fill-stops-with-moves-left` click_entry_test:453, names it |

- The three weights (4, 1/2, 1/2) are provisional, with no source for the values.

### `LifecycleSplit.lean` at mathlib4 `64ca78f9ee` (V-LEAN-67)

| Lean | Clojure | Checked by |
|---|---|---|
| `Part`:17 | `lifecycle_split/part?` 60 | `feasibility-controls-posterior` lifecycle_split_test:213, names it |
| `Proposal`:28 | `lifecycle_split/proposal?` 67 | `malformed` lifecycle_split_test:323, names it |
| `Part.posterior`:37 | `lifecycle_split/posterior` 76 | `feasibility-controls-posterior` lifecycle_split_test:213, names it |
| `cut`:43 | `lifecycle_split/cut` 81 | `exact-shares` lifecycle_split_test:41, names it |
| `ratios`:45 | `lifecycle_split/ratios` 86 | `exact-shares` lifecycle_split_test:41, names it |
| `shares`:51 | `lifecycle_split/shares` 113<br>`lifecycle_split/exact-root` 94 | `exact-shares` lifecycle_split_test:41, names it |
| `shares_product`:71 (theorem) | `lifecycle_split/shares` 113 | `exact-shares` lifecycle_split_test:41, names it |
| `shares_inside`:82 (theorem) | `lifecycle_split/shares` 113 | `exact-shares` lifecycle_split_test:41, names it |
| `shares_equal`:112 (theorem) | `lifecycle_split/shares` 113 | `exact-shares` lifecycle_split_test:41, names it |
| `before`:117 | `lifecycle_split/before` 129 | `mixed-and-rise` lifecycle_split_test:226, names it |
| `after`:118 | `lifecycle_split/after` 135 | `refusals` lifecycle_split_test:137<br>`mixed-and-rise` lifecycle_split_test:226, names it |
| `child`:121 | `lifecycle_split/child` 294 |  |
| `replace`:124 | `lifecycle_split/install` 301 |  |
| `goals`:127 | `lifecycle_split/install` 301 | `row-order` lifecycle_split_test:367, names it |
| `install`:130 | `lifecycle_split/install` 301 |  |
| `mentioned`:143 | `lifecycle_split/mentioned` 138 | `history` lifecycle_split_test:348, names it |
| `used`:150 | `lifecycle_split/used` 153 | `history` lifecycle_split_test:348, names it |
| `ancestor`:154 | `lifecycle_split/ancestor?` 162 | `history` lifecycle_split_test:348, names it |
| `Valid`:158 | `lifecycle_split/part-failures` 181<br>`lifecycle_split/eligibility` 254 | `valid-conditions` lifecycle_split_test:273<br>`part-conditions` lifecycle_split_test:304<br>`malformed` lifecycle_split_test:323, names it; the allocation clause: `mixed-and-rise` lifecycle_split_test:226 |
| `observedBy`:177 | `lifecycle_split/observed-by` 195 | `refused-votes` lifecycle_split_test:160<br>`refused-readings` lifecycle_split_test:192, names it |
| `voteOK`:181 | `lifecycle_split/vote-failures` 205 | `refused-votes` lifecycle_split_test:160, names it |
| `approved`:185 | `lifecycle_split/approved?` 247<br>`lifecycle_split/approval-failures` 235<br>`lifecycle_split/feasibility-failures` 217 | `refusals` lifecycle_split_test:137<br>`refused-votes` lifecycle_split_test:160<br>`refused-readings` lifecycle_split_test:192, names it |
| `accepts`:191 | `lifecycle_split/accepts?` 289 | `accepted-plan` lifecycle_split_test:65<br>`refused-votes` lifecycle_split_test:160<br>`mixed-and-rise` lifecycle_split_test:226, calls it |
| `split`:194 | `lifecycle_split/split` 312 | `accepted-plan` lifecycle_split_test:65<br>`rows-and-scores` lifecycle_split_test:88<br>`refusals` lifecycle_split_test:137, calls it |
| `belief`:199 | `lifecycle_split/belief` 324 | `rows-and-scores` lifecycle_split_test:88<br>`nested` lifecycle_split_test:576<br>`settled-part` lifecycle_split_test:611, calls it |
| `complete`:202 | `lifecycle_split/complete?` 329 | `settled-part` lifecycle_split_test:611, names it |
| `parentNow`:205 | `lifecycle_split/parent-now` 339 | `settled-part` lifecycle_split_test:611, names it |
| `restored`:210 | `lifecycle_split/restored` 347 | `rows-and-scores` lifecycle_split_test:88<br>`nested` lifecycle_split_test:576<br>`settled-part` lifecycle_split_test:611, calls it |
| `work`:217 | `lifecycle_split/work` 380 | `rows-and-scores` lifecycle_split_test:88<br>`stable-work` lifecycle_split_test:382<br>`nested` lifecycle_split_test:576, names it |
| `keepsRecord`:222 (theorem) | `lifecycle_split/work` 380 | `rows-and-scores` lifecycle_split_test:88<br>`malformed` lifecycle_split_test:323<br>`stable-work` lifecycle_split_test:382, calls it |
| `install_unique`:226 (theorem) | `lifecycle_split/install` 301 | `stable-work` lifecycle_split_test:382, names it |
| `claim`:249 |  | `stable-work` lifecycle_split_test:382, names it |
| `Stable`:254 |  | `stable-work` lifecycle_split_test:382, names it |
| `preserves`:268 (theorem) |  | `stable-work` lifecycle_split_test:382, names it |
| `work_step`:330 (theorem) | `lifecycle_split/work` 380 | `stable-work` lifecycle_split_test:382, names it |
| `work_list`:337 (theorem) | `lifecycle_split/work` 380 | `stable-work` lifecycle_split_test:382, names it |
| `part_statements`:347 (theorem) |  | `stable-work` lifecycle_split_test:382, names it |
| `agreesWithSplit`:354 (theorem) |  | `row-order` lifecycle_split_test:367, names it |
| `listed`:373 (theorem) |  | `accepted-plan` lifecycle_split_test:65, names it |
| `unchanged`:384 (theorem) |  | `accepted-plan` lifecycle_split_test:65<br>`row-order` lifecycle_split_test:367, names it |
| `keepsGoals`:394 (theorem) |  | `accepted-plan` lifecycle_split_test:65<br>`row-order` lifecycle_split_test:367, names it |
| `filled_iff`:417 (theorem) | `lifecycle_split/parent-now` 339 | `rows-and-scores` lifecycle_split_test:88<br>`settled-part` lifecycle_split_test:611, names it |
| `heldFacts`:424 (theorem) |  | `rows-and-scores` lifecycle_split_test:88<br>`settled-part` lifecycle_split_test:611, names it |
| `part_moves`:432 (theorem) | `lifecycle_split/posterior` 76 | `mixed-and-rise` lifecycle_split_test:226, names it |
| `readings`:503 |  | `mixed-and-rise` lifecycle_split_test:226, names it |
| `rise`:506 (theorem) | `lifecycle_split/accepts?` 289 | `mixed-and-rise` lifecycle_split_test:226, names it |
| `noRise`:513 (theorem) | `lifecycle_split/accepts?` 289 | `refusals` lifecycle_split_test:137<br>`mixed-and-rise` lifecycle_split_test:226, names it |
| `adequacyOnly`:518 (theorem) | `lifecycle_split/posterior` 76 | `refusals` lifecycle_split_test:137<br>`feasibility-controls-posterior` lifecycle_split_test:213, names it |
| `mismatch`:527 (theorem) | `lifecycle_split/accepts?` 289 | `mixed-and-rise` lifecycle_split_test:226, names it |
| `unjudged`:552 (theorem) |  | `refusals` lifecycle_split_test:137, names it |
| `selfJudged`:556 (theorem) |  | `refused-votes` lifecycle_split_test:160, names it |
| `reserved`:562 (theorem) |  | `part-conditions` lifecycle_split_test:304, names it |
| `rejected`:566 (theorem) | `lifecycle_split/split` 312 | `refusals` lifecycle_split_test:137<br>`history` lifecycle_split_test:348<br>`stable-work` lifecycle_split_test:382, names it |

- Example declarations are checked by value in the tests named above (`acceptedPlan`, `controls`, `halfShares`, `mixed`, `refusedVotes`, `refusedReadings`, `deliveredBoth`).
- **Not built, on purpose:** the `ViewOn` argument and the `writePattern` and `supply` cases, which belong to entry 6c.
- **To change with entry 5b:** a split with a part judged not doable can still be accepted (test `one-negative-reading`).
- No row (8; abbreviations, fixtures, proof steps, and theorems no test cites): `Entry`, `Ledger`, `UniqueIds`, `Stable.trans`, `selected`, `growth`, `cut_pos`, `ratios_product`.

### `LifecycleNestedSplit.lean` at mathlib4 `64ca78f9ee` (V-LEAN-67)

| Lean | Clojure | Checked by |
|---|---|---|
| `roll`:22 | `lifecycle_split/roll` 356 | `nested-readings` lifecycle_split_test:453<br>`rejected-between-splits` lifecycle_split_test:533, names it |
| `readAll`:29 | `lifecycle_split/read-all` 367 | `nested-readings` lifecycle_split_test:453, names it |
| `atEntry`:32 | `lifecycle_split/at-entry` 374 | `nested-readings` lifecycle_split_test:453, names it |
| `read_filled_iff`:35 (theorem) | `lifecycle_split/roll` 356 | `nested-readings` lifecycle_split_test:453, names it |
| `product`:62 (theorem) | `lifecycle_split/roll` 356 | `nested-readings` lifecycle_split_test:453, names it |
| `nestedProduct`:71 (theorem) | `lifecycle_split/read-all` 367 | `nested-readings` lifecycle_split_test:453, names it |

- Example declarations are checked by value in `nested-readings` (`first`, `oneRows`, `second`, `rows`, `choices`, `scores`, `order`, `stages`, `parentsFilled`).
- The reading is a view: nothing saves it, and the click never sees it.
- An outer parent can read as filled while an inner part is still open; the mission is then not delivered (test `open-parent-settled-by-coverage`).
- No theorem covers a refused split between two accepted ones as a whole; `rejected-between-splits` checks one.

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
| `channelValues`:27 (theorem) | `plan_typing_choice/adequacy` 100 | `product-and-restriction` plan_typing_choice_test:72, names it |
| `adequacy`:38 | `plan_typing_choice/adequacy` 100 | `product-and-restriction` plan_typing_choice_test:72, names it |
| `likelihood`:51 | `plan_typing_choice/emissions` 216 | `product-and-restriction` plan_typing_choice_test:72, names it |
| `preference`:58 | `plan_typing_choice/full-price` 231 | `kept-preference` plan_typing_choice_test:64<br>`product-and-restriction` plan_typing_choice_test:72, names it |
| `stay`:69 | `plan_typing_choice/stay` 60 |  |
| `reader`:98 | `plan_typing_choice/reader` 36 | `passing-and-adequate` plan_typing_choice_test:137, calls it |
| `settled`:108 | `plan_typing_choice/settled` 40 | `one-pattern` plan_typing_choice_test:52, calls it |
| `mass`:110 | `plan_typing_choice/initial-mass` 93 |  |
| `model`:117 | `plan_typing_choice/model` 307 | `kept-preference` plan_typing_choice_test:64<br>`product-and-restriction` plan_typing_choice_test:72<br>`good-and-masked` plan_typing_choice_test:99, calls it |
| `trial`:120 | `plan_typing_choice/choose-two` 440 | `scores` plan_typing_choice_test:27<br>`one-pattern` plan_typing_choice_test:52<br>`good-and-masked` plan_typing_choice_test:99, calls it |
| `price`:227 (theorem) | `plan_typing_choice/full-price` 231 | `scores` plan_typing_choice_test:27, names it |
| `scores`:289 (theorem) |  | `scores` plan_typing_choice_test:27<br>`forecast-scores` plan_typing_choice_test:179, names it |
| `strict`:297 (theorem) |  | `scores` plan_typing_choice_test:27<br>`one-pattern` plan_typing_choice_test:52<br>`forecast-scores` plan_typing_choice_test:179, names it |
| `handAllowed`:312 (theorem) |  | `scores` plan_typing_choice_test:27<br>`good-and-masked` plan_typing_choice_test:99, names it |
| `exampleWins`:315 (theorem) |  | `scores` plan_typing_choice_test:27, names it |
| `Forecast.pass`:335 | `plan_typing_choice/pass` 111 | `passing-and-adequate` plan_typing_choice_test:137, calls it |
| `Forecast.passing`:339 (theorem) | `plan_typing_choice/pass` 111 | `passing-and-adequate` plan_typing_choice_test:137, names it |
| `Forecast.adequate`:346 | `plan_typing_choice/adequate` 117 | `passing-and-adequate` plan_typing_choice_test:137, calls it |
| `Forecast.adequateValue`:347 (theorem) | `plan_typing_choice/adequate` 117 | `passing-and-adequate` plan_typing_choice_test:137, names it |
| `Forecast.chance`:350 | `plan_typing_choice/chance` 123 | `passing-and-adequate` plan_typing_choice_test:137, names it |
| `Forecast.fresh`:351 (theorem) | `plan_typing_choice/chance` 123 | `passing-and-adequate` plan_typing_choice_test:137, names it |
| `Forecast.mix`:355 | `plan_typing_choice/mix` 139 | `slot-and-timing` plan_typing_choice_test:151, names it |
| `Forecast.forecast`:358 | `plan_typing_choice/example-forecast` 144 | `slot-and-timing` plan_typing_choice_test:151, calls it |
| `Forecast.noSlot`:373 (theorem) | `plan_typing_choice/example-forecast` 144 | `slot-and-timing` plan_typing_choice_test:151, names it |
| `Forecast.slot`:376 (theorem) | `plan_typing_choice/example-forecast` 144 | `slot-and-timing` plan_typing_choice_test:151, names it |
| `Forecast.grade`:381 | `plan_preference/fact-weight` 30 | `forecast-ties` plan_typing_choice_test:246, names it |
| `Forecast.zeroFinish`:399 (theorem) |  | `certain-failure` plan_typing_choice_test:217, names it |
| `Forecast.tie`:415 (theorem) |  | `forecast-ties` plan_typing_choice_test:246<br>`one-row-foreign-goals` plan_typing_choice_test:263, names it |
| `Forecast.timing`:473 (theorem) | `plan_typing_choice/example-forecast` 144 | `slot-and-timing` plan_typing_choice_test:151, names it |
| `Forecast.model3`:490 | `plan_typing_choice/model` 307 | `kept-preference` plan_typing_choice_test:64<br>`product-and-restriction` plan_typing_choice_test:72<br>`good-and-masked` plan_typing_choice_test:99, calls it |
| `Forecast.trial3`:498 | `plan_typing_choice/choose` 435 | `certificate` plan_typing_choice_test:116<br>`forecast-scores` plan_typing_choice_test:179<br>`certain-failure` plan_typing_choice_test:217, calls it |
| `Forecast.price3`:503 (theorem) | `plan_typing_choice/full-price` 231 | `forecast-scores` plan_typing_choice_test:179, names it |
| `Forecast.atThree`:555 (theorem) |  | `slot-and-timing` plan_typing_choice_test:151, names it |
| `Forecast.outcomeThree`:575 (theorem) |  | `slot-and-timing` plan_typing_choice_test:151, names it |
| `Forecast.riskThree`:590 (theorem) |  | `forecast-scores` plan_typing_choice_test:179, names it |
| `Forecast.ambiguityThree`:615 (theorem) |  | `slot-and-timing` plan_typing_choice_test:151, names it |
| `Forecast.scores`:637 (theorem) |  | `scores` plan_typing_choice_test:27<br>`forecast-scores` plan_typing_choice_test:179, names it |
| `Forecast.strict`:647 (theorem) |  | `scores` plan_typing_choice_test:27<br>`one-pattern` plan_typing_choice_test:52<br>`forecast-scores` plan_typing_choice_test:179, names it |
| `Forecast.failComparison`:650 (theorem) | `plan_typing_choice/choose-two` 440 | `certain-failure` plan_typing_choice_test:217, names it |
| `Forecast.better`:424 (theorem) |  | `part-better` plan_typing_choice_test:235, checks it without naming it |
| `Forecast.partBetter`:659 (theorem) |  | `part-better` plan_typing_choice_test:235, names it |
| `Forecast.uncertain`:666 (theorem) |  | `uncertain` plan_typing_choice_test:283, names it |

- No separate example section.
- No row (86; abbreviations, fixtures, proof steps, and theorems no test cites): `D`, `Bits`, `S`, `O`, `sumVerdicts`, `adequacySum`, `normalized`, `preferenceSum`, `extend`, `A`, `P`, `H`, `State`, `Out`, `M`, `Plan`, `prior`, `massSum`, `wanted`, `point`, `path`, `rollout`, `visible`, `emit`, `average`, `pred`, `predict`, `entropy`, `row`, `ambiguity`, `risk`, `flatStep`, `flatComparison`, `G`, `hand`, `add`, `Forecast.riskAt`, `Forecast.riskPair`, `Forecast.riskPoint`, `Forecast.score`, `Forecast.whole`, `Forecast.cat`, `Forecast.Id`, `Forecast.a`, `Forecast.b`, `Forecast.yieldOf`, `Forecast.eligible`, `Forecast.P`, `Forecast.M`, `Forecast.Plan`, `Forecast.hand`, `Forecast.add`, `Forecast.Q`, `Forecast.first`, `Forecast.handed`, `Forecast.S3`, `Forecast.O3`, `Forecast.rd`, `Forecast.scale`, `Forecast.finishRisk`, `Forecast.F`, `Forecast.seq3`, `Forecast.visible3`, `Forecast.atOne`, `Forecast.atTwo`, `Forecast.readThree`, `Forecast.offset`, `Forecast.G`, `Forecast.handG`, `Forecast.scored`, `Forecast.handPath`, `Forecast.atHand`, `Forecast.seen`, `Forecast.readEarly`, `Forecast.rowEarly`, `Forecast.predicted`, `Forecast.averageEarly`, `Forecast.earlyTerm`, `Forecast.firstTwo`, `Forecast.handTerm`, `Forecast.initial`, `Forecast.initialBelief`, `Forecast.trialSum`, `Forecast.typingG`, `Forecast.handScore`, `Forecast.trialStrict`. `scores` tests check the same numbers, but none cites the last three as theorems about the trial.

### `SituatedMissionTrial.lean` at mathlib4 `91cb4798a0` (V-LEAN-68)

| Lean | Clojure | Checked by |
|---|---|---|
| `wanted`:38 | `plan_typing_choice/wanted` 249 | `wants-and-held-facts` plan_typing_choice_test:354, names it |
| `wants`:41 (theorem) | `plan_typing_choice/wanted` 249 | `wants-and-held-facts` plan_typing_choice_test:354, names it |
| `eligible`:45 | `plan_typing_choice/build-model` 263 |  |
| `allowed`:46 | `plan_typing_choice/good?` 50<br>`plan_typing_choice/build-model` 263 |  |
| `initial`:48 | `plan_typing_choice/initial` 258 | `partial-start` plan_typing_choice_test:335, calls it |
| `reader`:53 | `plan_typing_choice/reader` 36 |  |
| `hidden`:64 | `plan_typing_choice/uniform` 45 | `saved-trial-agrees` plan_typing_choice_test:316, calls it |
| `independent`:67 (theorem) | `plan_typing_choice/uniform` 45<br>`plan_typing_choice/initial-mass` 93 | `saved-trial-agrees` plan_typing_choice_test:316, names it |
| `habit`:81 | `plan_typing_choice/build-model` 263 | `saved-trial-agrees` plan_typing_choice_test:316, calls it |
| `pref`:82 | `plan_typing_choice/full-price` 231 | `saved-trial-agrees` plan_typing_choice_test:316, calls it |
| `temperature`:83 | `plan_typing_choice/build-model` 263 | `saved-trial-agrees` plan_typing_choice_test:316, calls it |
| `model`:90 | `plan_typing_choice/mission-model` 322<br>`plan_typing_choice/build-model` 263 | `saved-trial-agrees` plan_typing_choice_test:316, calls it |
| `trial`:97 | `plan_typing_choice/choose-mission` 445 | `partial-start` plan_typing_choice_test:335<br>`only-hand-over` plan_typing_choice_test:401, calls it |
| `lawful`:102 (theorem) |  | `saved-trial-agrees` plan_typing_choice_test:316, checks it without naming it |
| `startsAt`:109 (theorem) | `plan_typing_choice/states` 70 | `partial-start` plan_typing_choice_test:335<br>`wants-and-held-facts` plan_typing_choice_test:354, names it |
| `firstReading`:120 (theorem) | `plan_typing_choice/initial` 258 | `partial-start` plan_typing_choice_test:335<br>`only-hand-over` plan_typing_choice_test:401, names it |
| `turnZero`:137 (theorem) |  | `partial-start` plan_typing_choice_test:335, names it |
| `supported`:149 (theorem) | `plan_typing_choice/build-model` 263 | `supported-squares` plan_typing_choice_test:376, names it |
| `square`:173 (theorem) |  | `supported-squares` plan_typing_choice_test:376, names it |
| `handAllowed`:183 (theorem) |  | `supported-squares` plan_typing_choice_test:376, names it |
| `handOnly`:195 (theorem) | `plan_typing_choice/choose-mission` 445 | `only-hand-over` plan_typing_choice_test:401, names it |
| `emptyCatalogue`:209 (theorem) |  | `only-hand-over` plan_typing_choice_test:401, names it |
| `noOpenRow`:215 (theorem) |  | `only-hand-over` plan_typing_choice_test:401, names it |

- `Example.agrees` is checked in `saved-trial-agrees` (every state, A, B, C, D and E) and `Example.partialStart` in `partial-start`.
- **Supplied from outside:** the end prediction `Q`, as in the Lean. A missing one, one that is not a law on the mission's facts, and a horizon below 2 are refused (`mission-refusals`).
- **Not joined to the click.** `ViewOn` here is only the text and the judged fits; nothing of entry 6c is built.
- No row (7; abbreviations and proof steps): `I`, `Plan`, `State`, `Outcome`, and the lemmas `total`, `retained`, `hand`.

### `SituatedHandOver.lean` at mathlib4 `334d2b7d8e` (V-LEAN-75)

| Lean | Clojure | Checked by |
|---|---|---|
| `weight`:28 | `plan_typing_choice/weight` 186 | `products` plan_typing_choice_test:469, names it |
| `mass`:29 | `plan_typing_choice/mass` 193 | `products` plan_typing_choice_test:469, names it |
| `total`:30 (theorem) | `plan_typing_choice/mass` 193 | `products` plan_typing_choice_test:469, names it |
| `nonnegative`:32 (theorem) | `plan_typing_choice/mass` 193 | `products` plan_typing_choice_test:469, names it |
| `pairMass`:38 (theorem) | `plan_typing_choice/mass` 193 | `products` plan_typing_choice_test:469, names it |
| `units`:93 | `plan_typing_choice/units` 176 | `products` plan_typing_choice_test:469, names it |
| `predict`:95 | `plan_typing_choice/predict` 204 | `products` plan_typing_choice_test:469, names it |
| `pair`:119 (theorem) | `plan_typing_choice/predict` 204 | `products` plan_typing_choice_test:469, names it |
| `attempts`:131 | `plan_typing_choice/attempts` 153 | `offered-and-excluded` plan_typing_choice_test:443, names it |
| `offered`:134 (theorem) | `plan_typing_choice/attempts` 153 | `offered-and-excluded` plan_typing_choice_test:443, names it |
| `excluded`:140 (theorem) | `plan_typing_choice/attempts` 153 | `offered-and-excluded` plan_typing_choice_test:443, names it |
| `bound`:152 | `plan_typing_choice/rate` 160 | `belief-matters` plan_typing_choice_test:457, names it |
| `rate`:155 | `plan_typing_choice/rate` 160 | `belief-matters` plan_typing_choice_test:457, names it |
| `rateBounds`:156 (theorem) | `plan_typing_choice/rate` 160 | `belief-matters` plan_typing_choice_test:457, names it |
| `added`:164 | `plan_typing_choice/added` 166 | `products` plan_typing_choice_test:469, names it |
| `yields`:165 | `plan_typing_choice/yields` 171 | `products` plan_typing_choice_test:469, names it |
| `forecast`:166 | `plan_typing_choice/forecast` 211<br>`plan_typing_choice/choose-mission` 445 | `products` plan_typing_choice_test:469, names it<br>`mixed-scores` plan_typing_choice_test:540, names it |
| `unchanged`:170 (theorem) | `plan_typing_choice/predict` 204 | `products` plan_typing_choice_test:469, names it |
| `single`:175 (theorem) | `plan_typing_choice/predict` 204 | `products` plan_typing_choice_test:469, names it |
| `typed`:180 (theorem) | `plan_typing_choice/predict` 204 | `belief-matters` plan_typing_choice_test:457, names it |
| `rowCover`:185 (theorem) | `plan_typing_choice/mass` 193 | `hand-and-joint` plan_typing_choice_test:495, names it |
| `different`:198 (theorem) | `plan_typing_choice/rate` 160 | `belief-matters` plan_typing_choice_test:457, names it |
| `order`:207 (theorem) | `plan_typing_choice/mass` 193 | `order` plan_typing_choice_test:511, names it |
| `Example.agrees`:251 (theorem) | `plan_typing_choice/forecast` 211 | `supported-forecast-agrees` plan_typing_choice_test:524, names it |
| `Example.offeredRow`:283 (theorem) | `plan_typing_choice/attempts` 153 | `offered-and-excluded` plan_typing_choice_test:443, names it |
| `Example.beliefMatters`:291 (theorem) | `plan_typing_choice/rate` 160 | `belief-matters` plan_typing_choice_test:457, names it |
| `Example.handMass`:297 (theorem) | `plan_typing_choice/forecast` 211 | `hand-and-joint` plan_typing_choice_test:495, names it |
| `Example.jointMass`:303 (theorem) | `plan_typing_choice/forecast` 211 | `hand-and-joint` plan_typing_choice_test:495, names it |

### `WholeClick.lean` at mathlib4 `98e898ab67` (V-LEAN-62)

| Lean | Clojure | Checked by |
|---|---|---|
| `ClickInput`:22 | `whole_click/click-input` 175 | `live-reading-boundary` whole_click_test:632, names it |
| `Failure`:27 | `whole_click/row-to-start` 57 | `errors-preserve-store` whole_click_test:556, names it |
| `Decision`:35 | `whole_click/decision-for-target` 74<br>`whole_click/kind` 101 | `ordered-failures` whole_click_test:86<br>`named-field` whole_click_test:136<br>`released-need` whole_click_test:294, calls it |
| `lookup`:41 | `whole_click/lookup` 47 | `fixture-decision` whole_click_test:55, names it |
| `decide`:44 | `whole_click/decide` 89 | `ordered-failures` whole_click_test:86<br>`live-reading-boundary` whole_click_test:632, names it |
| `ClickRecord`:63 | `whole_click/kind` 101 | `named-field` whole_click_test:136<br>`released-need` whole_click_test:294<br>`fresh-peer` whole_click_test:384, calls it |
| `complete`:69 | `whole_click/complete` 111 | `errors-preserve-store` whole_click_test:556, names it |
| `click`:77 | `whole_click/click` 129 | `named-field` whole_click_test:136<br>`fixture-clicks` whole_click_test:203<br>`three-passages-through-whole-click` whole_click_test:220, calls it |
| `store'`:79 | `whole_click/store'` 138 | `errors-preserve-store` whole_click_test:556, names it |
| `Decision.kind`:89 | `whole_click/kind` 101 | `named-field` whole_click_test:136<br>`released-need` whole_click_test:294<br>`fresh-peer` whole_click_test:384, calls it |
| `ClickRecord.kind`:94 | `whole_click/kind` 101 | `named-field` whole_click_test:136<br>`released-need` whole_click_test:294<br>`fresh-peer` whole_click_test:384, calls it |
| `exactly_one`:99 (theorem) | `whole_click/check` 143 | `others-and-verdict-independence` whole_click_test:571, names it |
| `noMission`:106 (theorem) |  | `no-mission` whole_click_test:458, names it |
| `others_untouched`:111 (theorem) | `whole_click/next-store` 124 | `others-and-verdict-independence` whole_click_test:571, names it |
| `chosen_is_layer1`:120 (theorem) | `whole_click/decision-for-target` 74 | `ordered-failures` whole_click_test:86, calls it |
| `worked`:135 (theorem) | `whole_click/check` 143 | `named-field` whole_click_test:136<br>`mixed-record-check` whole_click_test:164<br>`fixture-clicks` whole_click_test:203, calls it |

- Example declarations cited by a test: 7 of 26.
- No row (4; abbreviations, fixtures, proof steps, and theorems no test cites): `MissionId`, `Store`, `click_total`, `Case`.

### `WholeClickDelivered.lean` at mathlib4 `98e898ab67` (V-LEAN-62)

| Lean | Clojure | Checked by |
|---|---|---|
| `mark`:19 | `whole_click/mark` 15 | `saved-delivery-feed` whole_click_test:188<br>`refused-typing-failed-fill-and-partial-fill` whole_click_test:528, calls it |
| `pending`:23 | `whole_click/pending` 23 |  |
| `feed`:26 | `whole_click/feed` 29 | `saved-delivery-feed` whole_click_test:188<br>`rejects-retired-peer` whole_click_test:418<br>`set-delivery-does-not-supply-members` whole_click_test:447, calls it |
| `feed_idem`:31 (theorem) | `whole_click/feed` 29 | `saved-delivery-feed` whole_click_test:188, names it |
| `feed_keeps`:34 (theorem) | `whole_click/mark` 15 | `saved-delivery-feed` whole_click_test:188, names it |
| `feed_none`:37 (theorem) | `whole_click/feed` 29 | `saved-delivery-feed` whole_click_test:188, names it |
| `feed_only_delivered`:41 (theorem) | `whole_click/feed` 29 | `saved-delivery-feed` whole_click_test:188, names it |
| `feedEnding` (theorem, at `5243359886`, V-LEAN-74) | `whole_click/feed` 29<br>`mission_run_record/numbered` 152 | `renumbered` whole_click_test:350, names it |
| `Example.renumbered` (theorem, at `5243359886`, V-LEAN-74) | `mission_run_record/numbered` 152 | `renumbered` whole_click_test:350, names it |
| `ready`:48 | `whole_click/ready` 42 | `delivered-never-chosen` whole_click_test:432<br>`no-mission` whole_click_test:458, names it |
| `click`:49 | `whole_click/click` 129 | `named-field` whole_click_test:136<br>`fixture-clicks` whole_click_test:203<br>`three-passages-through-whole-click` whole_click_test:220, calls it |
| `store'`:50 | `whole_click/store'` 138 | `errors-preserve-store` whole_click_test:556, names it |
| `delivered_never_chosen`:84 (theorem) | `whole_click/click` 129 | `delivered-never-chosen` whole_click_test:432, names it |

- Example declarations cited by a test: 24 of 59.
- No row (2; abbreviations, fixtures, proof steps, and theorems no test cites): `candidate`, `available`.

### `WholeClickEvidence.lean` at mathlib4 `98e898ab67` (V-LEAN-62)

| Lean | Clojure | Checked by |
|---|---|---|
| `refusedTyping`:26 (theorem) |  | `refused-typing-failed-fill-and-partial-fill` whole_click_test:528, names it |
| `failedFill`:37 (theorem) |  | `refused-typing-failed-fill-and-partial-fill` whole_click_test:528, names it |
| `partialFill`:72 (theorem) |  | `refused-typing-failed-fill-and-partial-fill` whole_click_test:528, names it |
| `operatorAnswer`:84 (theorem) |  | `refused-typing-failed-fill-and-partial-fill` whole_click_test:528, names it |
| `dated`:90 (theorem) |  | `dated-and-undated` whole_click_test:514, names it |
| `undated`:95 (theorem) |  | `dated-and-undated` whole_click_test:514, names it |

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
| `habit`:57 | `mission_classes/weights` 179 | `mixed-record-check` whole_click_test:164, names it |
| `ordinary`:60 (theorem) |  | `priority-and-ordinary` mission_classes_test:338<br>`named-field` mission_classes_test:403, names it |
| `unnamed_scores_lower`:68 (theorem) |  | `priority-and-ordinary` mission_classes_test:338, names it |
| `namedWins`:87 (theorem) | `mission_classes/choose` 226 | `priority-and-ordinary` mission_classes_test:338, names it |
| `unnamedWins`:93 (theorem) | `mission_classes/choose` 226 | `priority-and-ordinary` mission_classes_test:338, names it |
| `named`:128 | `mission_classes/separate-mixed` 92 | `shared-key` mission_classes_test:369, names it |
| `sameTarget`:130 (theorem) |  | `shared-key` mission_classes_test:369, names it |
| `weights`:137 | `mission_classes/weights` 179 | `shared-key` mission_classes_test:369, names it |
| `outcome`:138 | `mission_classes/choose` 226 |  |
| `noUnnamed`:143 (theorem) | `mission_classes/choose` 226 | `priority-and-ordinary` mission_classes_test:338, names it |
| `comparison`:164 | `mission_classes/eligible-classes` 168 | `shared-key` mission_classes_test:369<br>`mixed-record-check` whole_click_test:164, names it |
| `alternative`:175 | `mission_expanded_record/alternative` 32 | `fixture-decision` whole_click_test:55, reached through the run |
| `explain`:191 | `mission_expanded_record/explain` 154 | `mixed-record-check` whole_click_test:164, names it |
| `run`:224 | `mission_run_record/run` 222 | `fixture-decision` whole_click_test:55, names it |
| `lookup`:233 | `whole_click/lookup` 47 | `unnamed-prior` mission_classes_test:314<br>`fixture-decision` whole_click_test:55, names it |
| `hand`:236 | `whole_click/row-to-start` 57 | `ordered-failures` whole_click_test:86, calls it |
| `decide`:249 | `whole_click/decide` 89 | `fixture-decision` whole_click_test:55<br>`ordered-failures` whole_click_test:86<br>`fixture-click3` whole_click_test:245, calls it |
| `click`:260 | `whole_click/click` 129 | `named-field` mission_classes_test:403<br>`fixture-clicks` whole_click_test:203<br>`three-passages-through-whole-click` whole_click_test:220, calls it |
| `store'`:261 | `whole_click/store'` 138 | `errors-preserve-store` whole_click_test:556, names it |
| `firstAction`:266 (theorem) |  | `fixture-click3` whole_click_test:245, names it |
| `named_field`:271 (theorem) |  | `named-field` mission_classes_test:403<br>`named-field` whole_click_test:136, names it |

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
| `LifecycleClick.resume` | `saved-store/read-store` supplies the saved state | `saved-store-test/two-clicks-resume-from-disk`: the Lean's two-click example from disk and from memory, equal at both steps |
| `WholeClick.store'` | `saved-store/write!` replaces the chosen mission's file | the same test: the store on disk equals `store'` |
| `WholeClick.others_untouched` | `saved-store/write!` | the same test: the other mission's bytes do not change |
| `WholeClickTotal.Consistent` (a saved state is filed under its own id) | `saved-store/encode`, `saved-store/decode` | `saved-store-test/damaged-file-is-named-and-untouched` |
| `LifecycleClick.VerdictOn` (`fit`) at dd1120b2f7 (V-LEAN-76) | `seat-requests/fits-request`, `read-fits`, `fit-judge-request`, `read-fit-judgment`, `fits-answer`; sent by `seat-jobs/fits!`; called by `click-entry/click!` for a fit move | `seat-requests-test/two-fits-in-seat-order`: two fits with two judges, in order; `judgments-must-belong-to-their-fit`: swapped, missing or unread judgments give no answer; `seat-jobs-test/two-fits-go-to-one-judge-in-order`, `seat-jobs-test/failed-second-judge-stops-without-a-partial-answer`; `click-entry-test/a-fit-that-denies-its-own-grounds-is-never-typed`: the saved note does not hold the judge's three joint answers, so "fits" with a "no" among them is refused when read (a Lean gap, claude-79 item 18) |
| `LifecycleClick.VerdictOn` (`noneFits`), `LifecycleClick.noneAnswer` | the same, for none fits; called by `click-entry/click!`; the write-a-pattern move that follows is not built and ends the click | `seat-requests-test/none-answer-retains-the-tension`, `seat-requests-test/empty-is-not-none`, `seat-jobs-test/no-fit-sends-only-the-fitter-question`, `click-entry-test/none-fits-leads-to-a-write-without-another-question` |
| `LifecycleClick.VerdictOn` (`typing`, its verdict and receipt), `LifecycleHole.TypingVerdict` at dd1120b2f7 (V-LEAN-76) | `seat-requests/adequacy-request`, `read-adequacy`; sent by `seat-jobs/adequacy!`; `click-entry/click!` builds the typing answer from the saved fit | `seat-jobs-test/adequacy-is-one-question-with-one-measured-judge`, `seat-jobs-test/rejected-adequacy-requests-never-reach-agency`, `click-entry-test/typing-uses-the-saved-judge-and-no-fitter` |
| `LifecycleClick.answered` (by hash; the set comes from the caller) | `seat-requests/fits-request` names those patterns in the question | `seat-requests-test/answered-hashes-include-accepted-patterns` |
| `LifecycleFirstFit.judge_differs` | `seat-requests/fit-judge-request`, `seat-requests/adequacy-request` | `seat-requests-test/fitter-cannot-judge-even-with-a-claimed-name`: refused before a question exists |
| `LifecycleClick.canFill` | `seat-requests/work-request` | `seat-requests-test/work-only-on-an-eligible-typed-row` |
| `LifecycleTurn.HoleObservation` | `seat-requests/fill-observation`, all but the cost (below) | `seat-requests-test/exercise-fill-observations` |
| `LifecycleClick.fillClick`, `LifecycleClick.run_failed_fill` | the same observation with a cost, given to `lifecycle-click/apply` | the same test: 9/10 and filled, 1/10 and still typed; the cost is supplied by the test |
| `SelectionMissionReading.priorQ`, `pendingQ` | `click-steps/steps`, steps 1 to 3 | `click-steps-test/lean-examples`: 3/5 and 5/7 |
| `SelectionMissionEvidence.singlePending` | `click-steps/steps`, step 2 says what supplied a report | `click-steps-test/typing-and-record-give-the-same-update` |
| `SelectionRunRecord.RunRecord` | `click-steps/steps`, `click-steps/page` | `click-steps-test/lean-examples`, `click-steps-test/endings`: the two example runs, and every ending has a page |
| `SelectionRunRecord.Valid` | `click-entry/click!` checks layer 1's record before any seat is asked | `click-entry-test/an-altered-layer-1-record-stops-before-any-seat` |
| `WholeClick.drive`, `WholeClick.step`, `WholeClick.replay`, one mission worked to an ending with the view carried from move to move (mathlib4 `c60cde39e9`, V-LEAN-77); `WholeClick.plannedLength`, 4 | `click-entry/click!` calls `whole-click/step` for each move, saves, and at a Lean ending replays the run with `whole-click/check-trace` (`run-check.edn`). It does not call `drive`, because seats are asked and states saved between moves. The check cannot tell who gave a verdict | `click-entry-test/accepted-and-resumed-from-disk`, `click-entry-test/a-run-that-does-not-replay-is-refused`, `click-entry-test/the-next-view-is-used-by-the-next-decision` |
| `LifecycleClick.refusedTyping` | `click-entry/click!` | `click-entry-test/rejected-fit-is-named-next-time`: one rejected entry, the row still untyped |
| `WholeClick.Ending`, `WholeClick.bounded` | `click-entry/click!`: `:delivered`, `:stop`, `:planned-length`; every other ending is outside the Lean and says so or names the refusal | `click-entry-test/failed-fill-stops-with-moves-left`: stopped only with moves left; at the length the run ended there |
| `WholeClick.Ending`, in words | `click-ending/page`, written as `ending.txt` beside `ending.edn`: the mission, each move's result from the trail entry it appended, the ending, tied choices in listed order and the location of judged or retained work; it scores and decides nothing | `click-entry-test/a-click-without-a-move-says-so`, `the-ending-page-tells-each-result-apart`, `a-result-that-was-not-saved-is-not-called-saved`, `page-names-unmerged-work-and-its-closed-files`, `page-distinguishes-no-branch-from-unknown` |
| `WholeClick.Example.failedRun` (mathlib4 c4f17d0648) | `click-entry/click!` | `click-entry-test/failed-fill-stops-with-moves-left`: fit, type, attempt, stop, belief 1/10. `a-click-without-a-move-says-so`: the next two clicks on the same store choose the mission again, make no move and leave its file's bytes unchanged |
| `LifecycleTurn.HoleObservation`, the cost | `seat-requests/fill-verdict`, from measured tokens and two provisional limits | `click-entry-test/measured-level-boundaries`, `click-entry-test/unknown-cost-preserves-the-commit-without-a-verdict` |
| Outside Lean, claude-67 item 16 | `seat-jobs/read-commit` and `fill!` keep the commit, branches, changed files, futon2 closed-set paths and merge status with the work exchange. `click-entry/click!` also keeps these on an ending without a verdict. Delivery still follows `LifecycleClick.apply` | `seat-jobs-test/branch-diff-and-ancestry-follow-the-common-repository`, `no-main-is-unknown-not-an-empty-diff`, `failed-location-checks-keep-the-commit-and-ask-the-judge` |
| Outside Lean, claude-67 item 43 | `click-entry/click!` counts `:tied` decisions in `ending.edn` under `:ties`, including the first and the final choice at the planned length. `click-ending/page` names the tied moves in listed order | `click-entry-test/the-first-choice-counts-on-resume`, `tied-fits-name-both-patterns-in-order`, `tie-uses-the-listed-order` |

**Stated in the Lean, not yet carried:**
- a page for the first move, the plan and the choice of a hole;
- choosing the next move by the plan (entry 13), and learning beyond the saved beliefs; `over-budget` is never produced, because no budget is stated.
