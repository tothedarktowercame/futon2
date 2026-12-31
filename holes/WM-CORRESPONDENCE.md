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

Code: futon2 main `5dc0aab45`, and its line numbers. The Lean commit is in each heading. State of every row below: **verified** in Lean and **built** in Clojure; **none is wired** to a live entry.

- **How it was made:** a script matched each Lean declaration to the function with the same name or whose docstring cites it, and to the tests whose comments cite it. I corrected the wrong matches by hand. It is a reading, not a proof that the two agree.
- **Checked by:** "names it" means the test's comment cites the declaration and checks a Lean value, refusal or law. "calls it" means the test only calls the function. An empty cell means neither was found: a private function reached through its caller, or a gap.
- **Private functions** are listed where they carry the definition.
- **Later Lean:** newer commits change some of these files. The rows follow the commit in each heading, not the newest.

### `LifecycleFirstFit.lean` at mathlib4 `e20f06fff0` (V-LEAN-73)

| Lean | Clojure | Checked by |
|---|---|---|
| `Cited`:30 | `lifecycle_first_fit/cited-conditions` 144 | `conditions` lifecycle_first_fit_test:146, names it |
| `CitedFit`:38 | `lifecycle_first_fit/cited-conditions` 144<br>`lifecycle_first_fit/row-conditions` 134 | `outstanding-goals` lifecycle_first_fit_test:125, names it |
| `proposal`:94 | `lifecycle_first_fit/proposal` 210 |  |
| `rejected_pattern`:124 (theorem) |  | `written-and-rejected` lifecycle_first_fit_test:58, names it |
| `facts`:147 | `lifecycle_first_fit/facts` 16 | `held-sources` lifecycle_click_test:657<br>`previous-menu` lifecycle_click_test:693, names it |
| `question`:149 | `lifecycle_first_fit/question` 97 | `latest-question` lifecycle_first_fit_test:88, names it |
| `asked`:152 | `lifecycle_first_fit/asked` 102 | `latest-question` lifecycle_first_fit_test:88, names it |
| `openQuestion`:155 | `lifecycle_first_fit/open-question?` 107 | `latest-question` lifecycle_first_fit_test:88, names it |
| `latest`:159 (theorem) | `lifecycle_first_fit/open-question?` 107 | `latest-question` lifecycle_first_fit_test:88, names it |
| `DistinctGoals`:164 | `lifecycle_first_fit/distinct-goals?` 163 | `distinct-goals` lifecycle_first_fit_test:102, names it |
| `EligibleIndex`:168 | `lifecycle_first_fit/row-conditions` 134<br>`lifecycle_first_fit/distinct-then?` 172<br>`lifecycle_first_fit/eligibility` 191 | `distinct-goals` lifecycle_first_fit_test:102<br>`outstanding-goals` lifecycle_first_fit_test:125<br>`conditions` lifecycle_first_fit_test:146, names it |
| `NoEligibleIndex`:181 | `lifecycle_first_fit/no-eligible?` 201 | `passages-and-fit` lifecycle_first_fit_test:40<br>`latest-question` lifecycle_first_fit_test:88<br>`malformed` lifecycle_first_fit_test:173, calls it |
| `transfer`:191 (theorem) | `lifecycle_first_fit/eligibility` 191 | `passages-and-fit` lifecycle_first_fit_test:40<br>`two-rows` lifecycle_first_fit_test:74<br>`latest-question` lifecycle_first_fit_test:88, calls it |
| `good`:228 | `plan_typing_choice/good?` 51 | `good-and-masked` plan_typing_choice_test:99, names it |
| `allowable`:248 (theorem) | `plan_typing_choice/good?` 51 | `good-and-masked` plan_typing_choice_test:99, names it |
| `entryFor`:281 | `lifecycle_first_fit/write` 224 | `written-and-rejected` lifecycle_first_fit_test:58<br>`two-rows` lifecycle_first_fit_test:74<br>`distinct-goals` lifecycle_first_fit_test:102, calls it |
| `breadcrumb`:287 | `lifecycle_first_fit/asked` 102<br>`lifecycle_first_fit/write` 224 | `written-and-rejected` lifecycle_first_fit_test:58<br>`two-rows` lifecycle_first_fit_test:74<br>`distinct-goals` lifecycle_first_fit_test:102, calls it |
| `replaceRow`:300 | `lifecycle_first_fit/replace-row` 219 |  |
| `write`:303 | `lifecycle_first_fit/write` 224 | `written-and-rejected` lifecycle_first_fit_test:58<br>`two-rows` lifecycle_first_fit_test:74<br>`distinct-goals` lifecycle_first_fit_test:102, calls it |
| `fresh_agrees`:311 (theorem) |  | `written-and-rejected` lifecycle_first_fit_test:58, names it |
| `keepsGoals`:386 (theorem) | `lifecycle_first_fit/write` 224 | `distinct-goals` lifecycle_first_fit_test:102, names it |

- Example declarations cited by a test: 22 of 43.
- No row (34; abbreviations, fixtures, proof steps, and theorems no test cites): `judge_differs`, `needs_citation`, `past_end`, `ofHoleFit`, `fromPatternInput`, `openRow`, `start_has_fit`, `judged`, `firstTyping`, `typed_after`, `rejected_unchanged`, `citedRecord`, `Catalogue`, `Index`, `noCitedFit_implies`, `appended`, `newPatterns_then_fit`, `newPattern_then_fit`, `addedSquare`, `sequence`, `weight`, `validWrite`, `after`, `rejectedWrite`, `refusalQuestion`, `refusedAgain`, `otherQuestion`, `acceptedWrite`, `otherGoal`, `others`, `sameHeld`, `partialReport`, `noRetyping`, `typedFit`.

### `LifecycleClick.lean` at mathlib4 `c409f86ef3` (V-LEAN-79)

| Lean | Clojure | Checked by |
|---|---|---|
| `Action`:33 | `lifecycle_click/actions` 224 | `saved-and-actions` lifecycle_click_test:60<br>`agrees` lifecycle_click_test:77<br>`mixed-priors` lifecycle_click_test:95, calls it |
| `VerdictOn`:51 | `lifecycle_click/verdict?` 365 |  |
| `citation`:66 | `lifecycle_click/citation` 87 | `same-write` lifecycle_click_test:216<br>`note-alias` lifecycle_click_test:350, names it |
| `note`:86 | `lifecycle_click/note` 92 | `note-alias` lifecycle_click_test:350, names it |
| `sameFacts`:97 (theorem) | `lifecycle_click/note` 92 | `note-alias` lifecycle_click_test:350, names it |
| `key`:106 | `lifecycle_click/citation` 87<br>`lifecycle_click/listed-pattern?` 152 | `typing-conditions` lifecycle_click_test:412, names it |
| `Answer`:113 | `lifecycle_click/describe` 387 | `rejection-answers` lifecycle_click_test:317, names it |
| `EntryOn`:123 | `lifecycle_click/apply` 465 | `held-sources` lifecycle_click_test:657, calls it |
| `SavedOn`:131 | `lifecycle_click/resume` 27 | `saved-and-actions` lifecycle_click_test:60<br>`run-two` lifecycle_click_test:165, calls it |
| `Verdict`:135 | `lifecycle_click/verdict?` 365 |  |
| `Saved`:137 | `lifecycle_click/resume` 27<br>`lifecycle_click/check` 526 | `saved-and-actions` lifecycle_click_test:60, names it |
| `judgments`:139 | `lifecycle_click/judgments` 291 | `same-write` lifecycle_click_test:216, calls it |
| `typingBelief`:144 | `lifecycle_click/typing-belief` 296 | `run-two` lifecycle_click_test:165<br>`delivered-second` lifecycle_click_test:607, calls it |
| `fresh`:150 | `lifecycle_click/fresh` 17 | `supplied-fact-agreement` lifecycle_click_test:196, calls it |
| `freshGoal`:154 (theorem) | `lifecycle_click/fresh` 17 | `supplied-fact-agreement` lifecycle_click_test:196, names it |
| `resume`:159 | `lifecycle_click/resume` 27 | `saved-and-actions` lifecycle_click_test:60, names it |
| `settled`:164 | `lifecycle_click/settled?` 45 | `covered` lifecycle_click_test:576, calls it |
| `delivered`:169 | `lifecycle_click/delivered` 54 | `agrees` lifecycle_click_test:77<br>`run-two` lifecycle_click_test:165<br>`supplied-fact-agreement` lifecycle_click_test:196, calls it |
| `finish`:173 | `lifecycle_click/finish` 36 | `finish-and-report` lifecycle_click_test:632, names it |
| `sources`:175 (theorem) | `lifecycle_click/sources` 62 | `held-sources` lifecycle_click_test:657, names it |
| `agrees`:183 (theorem) | `lifecycle_click/delivered` 54 | `agrees` lifecycle_click_test:77<br>`finish-and-report` lifecycle_click_test:632<br>`held-sources` lifecycle_click_test:657, names it |
| `filledDone`:201 (theorem) | `lifecycle_click/settled?` 45 | `covered` lifecycle_click_test:576, calls it |
| `canFill`:205 | `lifecycle_click/can-fill?` 76 | `saved-and-actions` lifecycle_click_test:60, names it |
| `needsWrite`:210 | `lifecycle_click/needs-write?` 115 | `written-fit` lifecycle_click_test:255, calls it |
| `listedPattern`:226 | `lifecycle_click/listed-pattern?` 152 |  |
| `answered`:230 | `lifecycle_click/answered` 143 | `written-fit` lifecycle_click_test:255<br>`answered-and-renamed` lifecycle_click_test:300<br>`invalid-fit-judge` lifecycle_click_test:435, calls it |
| `askable`:236 | `lifecycle_click/askable?` 159 | `answered-and-renamed` lifecycle_click_test:300<br>`rejection-answers` lifecycle_click_test:317<br>`invalid-fit-judge` lifecycle_click_test:435, calls it |
| `fitsInHand`:245 | `lifecycle_click/fits-in-hand` 195 | `offers-and-new-text` lifecycle_click_test:234<br>`same-eligibility` lifecycle_click_test:367<br>`bad-note-in-trail` lifecycle_click_test:456, calls it |
| `sameEligibility`:257 (theorem) | `lifecycle_click/rebuild` 104 | `same-eligibility` lifecycle_click_test:367, names it |
| `menu`:318 | `lifecycle_click/menu` 210 | `mixed-priors` lifecycle_click_test:95<br>`held-sources` lifecycle_click_test:657, names it |
| `actions`:324 | `lifecycle_click/actions` 224 | `saved-and-actions` lifecycle_click_test:60, names it |
| `offers`:326 (theorem) | `lifecycle_click/actions` 224 | `offers-and-new-text` lifecycle_click_test:234, names it |
| `noWork`:339 (theorem) | `lifecycle_click/actions` 224 | `held-sources` lifecycle_click_test:657, names it |
| `Work`:348 | `lifecycle_click/actions` 224 | `saved-and-actions` lifecycle_click_test:60<br>`agrees` lifecycle_click_test:77<br>`mixed-priors` lifecycle_click_test:95, calls it |
| `idle`:349 | `lifecycle_click/actions` 224 | `saved-and-actions` lifecycle_click_test:60, names it |
| `prior`:351 | `lifecycle_click/prior` 233 | `saved-and-actions` lifecycle_click_test:60, names it |
| `direct`:355 | `lifecycle_click/direct` 241 | `saved-and-actions` lifecycle_click_test:60<br>`mixed-priors` lifecycle_click_test:95, names it |
| `channel`:361 | `lifecycle_click/channel` 247 |  |
| `forecast`:365 | `lifecycle_click/forecast` 253 | `saved-and-actions` lifecycle_click_test:60<br>`mixed-priors` lifecycle_click_test:95, calls it |
| `trial`:380 | `lifecycle_click/trial` 269 | `decision-and-check` lifecycle_click_test:624, names it |
| `G`:383 | `lifecycle_click/choose` 275 | `run-failed-fill` lifecycle_click_test:479<br>`zero-score` lifecycle_click_test:647, names it |
| `directG`:385 (theorem) | `lifecycle_click/trial` 269 | `mixed-priors` lifecycle_click_test:95, names it |
| `sameScore`:412 (theorem) |  | `offers-and-new-text` lifecycle_click_test:234, names it |
| `fitScore`:417 (theorem) |  | `offers-and-new-text` lifecycle_click_test:234, names it |
| `tiedTyping`:422 (theorem) |  | `two-fits` lifecycle_click_test:279, names it |
| `minimum`:427 (theorem) | `lifecycle_click/choose` 275 | `mixed-priors` lifecycle_click_test:95, names it |
| `best`:432 | `lifecycle_click/choose` 275 | `saved-and-actions` lifecycle_click_test:60<br>`agrees` lifecycle_click_test:77<br>`mixed-priors` lifecycle_click_test:95, calls it |
| `decision`:434 | `lifecycle_click/choose` 275 | `saved-and-actions` lifecycle_click_test:60<br>`agrees` lifecycle_click_test:77<br>`mixed-priors` lifecycle_click_test:95, calls it |
| `choose`:438 | `lifecycle_click/choose` 275 | `decision-and-check` lifecycle_click_test:624, names it |
| `previous`:468 (theorem) | `lifecycle_click/answered` 143 | `offers-and-new-text` lifecycle_click_test:234<br>`previous-menu` lifecycle_click_test:693, names it |
| `selected`:501 (theorem) | `lifecycle_click/choose` 275 | `saved-and-actions` lifecycle_click_test:60<br>`agrees` lifecycle_click_test:77<br>`mixed-priors` lifecycle_click_test:95, calls it |
| `chooses`:526 (theorem) | `lifecycle_click/choose` 275 | `saved-and-actions` lifecycle_click_test:60<br>`agrees` lifecycle_click_test:77<br>`mixed-priors` lifecycle_click_test:95, calls it |
| `update`:533 | `lifecycle_click/update` 305 | `run-failed-fill` lifecycle_click_test:479, calls it |
| `marginal`:538 (theorem) | `lifecycle_click/update` 305 | `run-failed-fill` lifecycle_click_test:479, calls it |
| `writeFill`:542 | `lifecycle_click/write-fill` 335 |  |
| `usable`:546 | `lifecycle_click/usable?` 404 |  |
| `additions`:550 | `lifecycle_click/additions` 415 | `written-fit` lifecycle_click_test:255, calls it |
| `proposed`:555 | `lifecycle_click/additions` 415 | `written-fit` lifecycle_click_test:255, calls it |
| `rendered`:560 | `lifecycle_click/describe` 387 | `blocked-second` lifecycle_click_test:508, calls it |
| `supplied`:563 | `lifecycle_click/describe` 387 | `blocked-second` lifecycle_click_test:508, calls it |
| `describe`:566 | `lifecycle_click/describe` 387 | `rejection-answers` lifecycle_click_test:317, names it |
| `keys`:574 | `lifecycle_click/usable?` 404<br>`lifecycle_click/next` 504 | `written-fit` lifecycle_click_test:255, calls it |
| `recordFit`:576 | `lifecycle_click/record-fit` 420 | `rejection-answers` lifecycle_click_test:317, names it |
| `heldFit`:587 | `lifecycle_click/held-fit?` 439 | `separate-judges` lifecycle_click_test:391<br>`bad-note-in-trail` lifecycle_click_test:456, calls it |
| `apply`:591 | `lifecycle_click/apply` 465 | `rejection-answers` lifecycle_click_test:317<br>`held-sources` lifecycle_click_test:657, names it |
| `applyTyping`:626 (theorem) | `lifecycle_click/apply` 465 | `held-sources` lifecycle_click_test:657, calls it |
| `sameWrite`:644 (theorem) |  | `same-write` lifecycle_click_test:216, names it |
| `refusedTyping`:658 (theorem) | `lifecycle_click/apply` 465 | `two-fits` lifecycle_click_test:279, names it |
| `refusedFitAgain`:667 (theorem) |  | `answered-and-renamed` lifecycle_click_test:300, names it |
| `refusedName`:674 (theorem) |  | `answered-and-renamed` lifecycle_click_test:300, names it |
| `acceptedFit`:690 (theorem) |  | `retained-fit` lifecycle_click_test:527, names it |
| `listedAgain`:695 (theorem) |  | `rejection-answers` lifecycle_click_test:317, names it |
| `noRetyping`:734 (theorem) |  | `two-fits` lifecycle_click_test:279, names it |
| `inHand_iff`:751 (theorem) |  | `retained-fit` lifecycle_click_test:527, names it |
| `collision`:808 (theorem) |  | `blocked-second` lifecycle_click_test:508<br>`two-rows-retained-fit` lifecycle_click_test:539, names it |
| `answeredAfter`:830 (theorem) |  | `answered-and-renamed` lifecycle_click_test:300, names it |
| `batchAnswered`:852 (theorem) |  | `answered-and-renamed` lifecycle_click_test:300, names it |
| `click`:874 | `lifecycle_click/click` 516 | `separate-judges` lifecycle_click_test:391, names it |
| `next`:876 | `lifecycle_click/next` 504 | `written-fit` lifecycle_click_test:255, calls it |
| `writes`:879 (theorem) |  | `written-fit` lifecycle_click_test:255, names it |
| `noRestoredFit`:887 (theorem) |  | `written-fit` lifecycle_click_test:255, names it |
| `nextFit`:925 (theorem) |  | `written-fit` lifecycle_click_test:255, names it |
| `afterInadequate`:944 (theorem) |  | `two-fits` lifecycle_click_test:279, names it |
| `clickPattern`:953 (theorem) | `lifecycle_click/click` 516 | `same-write` lifecycle_click_test:216, names it |
| `clickKeeps`:984 (theorem) | `lifecycle_click/click` 516 | `supplied-fact-agreement` lifecycle_click_test:196, names it |
| `click_total`:1007 (theorem) | `lifecycle_click/click` 516 | `run-two` lifecycle_click_test:165, calls it |
| `half`:1079 (theorem) | `lifecycle_click/direct` 241 | `saved-and-actions` lifecycle_click_test:60, names it |
| `two`:1089 (theorem) |  | `held-sources` lifecycle_click_test:657, names it |
| `newText`:1189 (theorem) |  | `offers-and-new-text` lifecycle_click_test:234, names it |
| `freshFitting`:1226 (theorem) |  | `run-two` lifecycle_click_test:165, names it |
| `fillClick`:1234 (theorem) | `lifecycle_click/apply` 465 | `written-fit` lifecycle_click_test:255<br>`two-fits` lifecycle_click_test:279<br>`answered-and-renamed` lifecycle_click_test:300, calls it |
| `fittedOne`:1247 (theorem) |  | `run-two` lifecycle_click_test:165, names it |
| `typedChoice`:1256 (theorem) |  | `run-two` lifecycle_click_test:165, names it |
| `noteAlias`:1270 (theorem) |  | `note-alias` lifecycle_click_test:350, names it |
| `predicateMatters`:1286 (theorem) |  | `typing-conditions` lifecycle_click_test:412, names it |
| `separateJudges`:1294 (theorem) |  | `separate-judges` lifecycle_click_test:391, names it |
| `selfJudged`:1322 (theorem) |  | `typing-conditions` lifecycle_click_test:412, names it |
| `run_two`:1341 (theorem) |  | `run-two` lifecycle_click_test:165, names it |
| `writtenFit`:1405 (theorem) |  | `written-fit` lifecycle_click_test:255, names it |
| `twoFits`:1456 (theorem) |  | `two-fits` lifecycle_click_test:279, names it |
| `anotherGoal`:1523 (theorem) |  | `blocked-second` lifecycle_click_test:508, names it |
| `unnamed_run`:1570 (theorem) |  | `run-two` lifecycle_click_test:165, names it |
| `wrong_hole`:1577 (theorem) |  | `wrong-hole` lifecycle_click_test:495, names it |
| `sharedGoal`:1585 (theorem) |  | `blocked-second` lifecycle_click_test:508, names it |
| `blockedSecond`:1602 (theorem) |  | `blocked-second` lifecycle_click_test:508, names it |
| `sameTrial`:2000 (theorem) | `lifecycle_click/trial` 269 | `supplied-fact-agreement` lifecycle_click_test:196, names it |
| `oneEligible`:2037 (theorem) |  | `supplied-fact-agreement` lifecycle_click_test:196, names it |
| `agreement`:2057 (theorem) |  | `supplied-fact-agreement` lifecycle_click_test:196, names it |
| `resume_run`:2107 (theorem) |  | `run-two` lifecycle_click_test:165, names it |

- Example declarations cited by a test: 19 of 31.
- **Stricter than this Lean:** a fit whose judge is empty or is its fitter is refused as `:invalid-judge` (test `invalid-fit-judge`). The Lean repair is being written.
- No row (60; abbreviations, fixtures, proof steps, and theorems no test cites): `ViewOn`, `View`, `MoveFor`, `Citation`, `FitNote`, `spansFor`, `spanFacts`, `Rejection`, `Entry`, `freshOpen`, `refused`, `single`, `only`, `offer`, `trialOn`, `scoreOn`, `choose_eq`, `ready`, `sameActions`, `unchanged`, `answeredPersists`, `afterFit`, `inHand`, `lastFit`, `beforeOtherFill`, `fitKeeps`, `clickTyping`, `fillKeeps`, `done_stays`, `retryG`, `Wins`, `state`, `fillChoice`, `evidence`, `passage`, `patternOn`, `pattern`, `catalogue`, `seen`, `proposal`, `judge`, `eligible`, `askChoice`, `fitReply`, `fitted`, `first`, `second`, `alternative`, `enlarged`, `retry`, `noneAnswer`, `supply`, `altReply`, `altNote`, `both`, `alternate`, `altTyping`, `twoRows`, `oneView`, `oneProposal`.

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
| `LifecycleClick.retryScore`:658 (theorem) | `lifecycle_click/choose` 275 | `mixed-priors` lifecycle_click_test:95<br>`run-failed-fill` lifecycle_click_test:479, names it |
| `LifecycleClick.retryOrder`:678 (theorem) | `lifecycle_click/choose` 275 | `run-failed-fill` lifecycle_click_test:479, names it |
| `LifecycleClick.zeroScore`:693 (theorem) | `lifecycle_click/choose` 275 | `zero-score` lifecycle_click_test:647, names it |
| `LifecycleClick.zeroOrder`:718 (theorem) | `lifecycle_click/choose` 275 | `zero-score` lifecycle_click_test:647, names it |
| `LifecycleClick.freshWins`:755 (theorem) | `lifecycle_click/choose` 275 | `mixed-priors` lifecycle_click_test:95, names it |
| `LifecycleClick.run_failed_fill`:1048 (theorem) | `lifecycle_click/choose` 275 | `run-failed-fill` lifecycle_click_test:479, names it |
| `LifecycleSplit.Example.afterMismatch`:779 (theorem) | `lifecycle_click/choose` 275 | `stable-work` lifecycle_split_test:498, names it |
| `LifecycleNestedSplit.Nested.oldFirst`:315 (theorem) | `lifecycle_split/work` 434 | `nested-readings` lifecycle_split_test:564, names it |
| `WholeClick.Example.failedRun`:533 (theorem) | `click_entry/click!` 330 | `failed-fill-stops-with-moves-left` click_entry_test:476, names it |

- The three weights (4, 1/2, 1/2) are provisional, with no source for the values.

### `LifecycleSplit.lean` at mathlib4 `e20f06fff0` (V-LEAN-73)

| Lean | Clojure | Checked by |
|---|---|---|
| `Part`:18 | `lifecycle_split/part?` 65 | `feasibility-controls-posterior` lifecycle_split_test:273, names it |
| `Proposal`:31 | `lifecycle_split/proposal?` 76 | `malformed` lifecycle_split_test:411, names it |
| `Part.posterior`:42 | `lifecycle_split/posterior` 87 | `feasibility-controls-posterior` lifecycle_split_test:273, names it |
| `cut`:48 | `lifecycle_split/cut` 92 | `exact-shares` lifecycle_split_test:55, names it |
| `ratios`:50 | `lifecycle_split/ratios` 97 | `exact-shares` lifecycle_split_test:55, names it |
| `shares`:56 | `lifecycle_split/shares` 124<br>`lifecycle_split/exact-root` 105 | `exact-shares` lifecycle_split_test:55<br>`mixed-and-rise` lifecycle_split_test:286<br>`stable-work` lifecycle_split_test:498, names it |
| `shares_product`:76 (theorem) | `lifecycle_split/shares` 124 | `exact-shares` lifecycle_split_test:55, names it |
| `shares_inside`:87 (theorem) | `lifecycle_split/shares` 124 | `exact-shares` lifecycle_split_test:55, names it |
| `shares_equal`:117 (theorem) | `lifecycle_split/shares` 124 | `exact-shares` lifecycle_split_test:55, names it |
| `before`:122 | `lifecycle_split/before` 140 | `mixed-and-rise` lifecycle_split_test:286, names it |
| `after`:123 | `lifecycle_split/after` 146 | `stable-work` lifecycle_split_test:498<br>`nested-readings` lifecycle_split_test:564, names it |
| `child`:128 | `lifecycle_split/child` 345 | `history` lifecycle_split_test:441, names it |
| `BuiltOK`:135 | `lifecycle_split/built-failures` 289 | `refused-builds` lifecycle_split_test:793, names it |
| `replace`:139 | `lifecycle_split/install` 355 |  |
| `goals`:142 | `lifecycle_split/install` 355 | `valid-conditions` lifecycle_split_test:360, names it |
| `install`:145 | `lifecycle_split/install` 355 |  |
| `Entry`:148 | `lifecycle_split/split` 366 | `malformed` lifecycle_split_test:411, names it |
| `mentioned`:158 | `lifecycle_split/mentioned` 149 | `history` lifecycle_split_test:441<br>`mentioned-answers` lifecycle_split_test:460, names it |
| `used`:170 | `lifecycle_split/used` 170 | `history` lifecycle_split_test:441<br>`mentioned-answers` lifecycle_split_test:460, names it |
| `ancestor`:174 | `lifecycle_split/ancestor?` 179 | `history` lifecycle_split_test:441, names it |
| `Fitted`:180 | `lifecycle_split/fitted-failures` 272 | `refused-fits` lifecycle_split_test:117<br>`restated-fit` lifecycle_split_test:137, names it |
| `Valid`:188 | `lifecycle_split/part-failures` 198<br>`lifecycle_split/eligibility` 301 | `refused-fits` lifecycle_split_test:117<br>`mixed-and-rise` lifecycle_split_test:286<br>`valid-conditions` lifecycle_split_test:360, names it |
| `observedBy`:209 | `lifecycle_split/observed-by` 212 | `refused-votes` lifecycle_split_test:220<br>`refused-readings` lifecycle_split_test:252, names it |
| `voteOK`:216 | `lifecycle_split/vote-failures` 222 | `refused-votes` lifecycle_split_test:220, names it |
| `approved`:221 | `lifecycle_split/approved?` 265<br>`lifecycle_split/approval-failures` 253<br>`lifecycle_split/feasibility-failures` 234 | `refusals` lifecycle_split_test:196<br>`refused-votes` lifecycle_split_test:220<br>`refused-readings` lifecycle_split_test:252, names it |
| `accepts`:227 | `lifecycle_split/accepts?` 340 | `accepted-plan` lifecycle_split_test:79<br>`refused-votes` lifecycle_split_test:220<br>`mixed-and-rise` lifecycle_split_test:286, calls it |
| `split`:230 | `lifecycle_split/split` 366 | `restated-fit` lifecycle_split_test:137<br>`one-negative-reading` lifecycle_split_test:324<br>`stalled-sibling` lifecycle_split_test:845, names it |
| `belief`:235 | `lifecycle_split/belief` 378 | `stable-work` lifecycle_split_test:498<br>`stalled-sibling` lifecycle_split_test:845, names it |
| `complete`:238 | `lifecycle_split/complete?` 383 | `settled-part` lifecycle_split_test:719, names it |
| `parentNow`:241 | `lifecycle_split/parent-now` 393 | `settled-part` lifecycle_split_test:719, names it |
| `restored`:246 | `lifecycle_split/restored` 401 | `settled-part` lifecycle_split_test:719, names it |
| `work`:253 | `lifecycle_split/work` 434 | `rows-and-scores` lifecycle_split_test:148<br>`stable-work` lifecycle_split_test:498<br>`nested` lifecycle_split_test:687, names it |
| `keepsRecord`:258 (theorem) | `lifecycle_split/work` 434 | `rows-and-scores` lifecycle_split_test:148<br>`malformed` lifecycle_split_test:411<br>`stable-work` lifecycle_split_test:498, calls it |
| `install_unique`:262 (theorem) | `lifecycle_split/install` 355 | `stable-work` lifecycle_split_test:498, names it |
| `claim`:285 |  | `stable-work` lifecycle_split_test:498, names it |
| `Stable`:290 |  | `stable-work` lifecycle_split_test:498, names it |
| `preserves`:304 (theorem) |  | `stable-work` lifecycle_split_test:498, names it |
| `work_step`:367 (theorem) | `lifecycle_split/work` 434 | `stable-work` lifecycle_split_test:498, names it |
| `work_list`:374 (theorem) | `lifecycle_split/work` 434 | `stable-work` lifecycle_split_test:498, names it |
| `part_statements`:384 (theorem) |  | `stable-work` lifecycle_split_test:498, names it |
| `agreesWithSplit`:392 (theorem) |  | `row-order` lifecycle_split_test:483, names it |
| `listed`:411 (theorem) |  | `accepted-plan` lifecycle_split_test:79, names it |
| `unchanged`:422 (theorem) | `lifecycle_split/work` 434 | `accepted-plan` lifecycle_split_test:79<br>`row-order` lifecycle_split_test:483, names it |
| `keepsGoals`:432 (theorem) |  | `accepted-plan` lifecycle_split_test:79<br>`row-order` lifecycle_split_test:483, names it |
| `filled_iff`:455 (theorem) | `lifecycle_split/parent-now` 393 | `rows-and-scores` lifecycle_split_test:148<br>`settled-part` lifecycle_split_test:719, names it |
| `heldFacts`:462 (theorem) |  | `rows-and-scores` lifecycle_split_test:148<br>`settled-part` lifecycle_split_test:719, names it |
| `part_moves`:470 (theorem) | `lifecycle_split/posterior` 87 | `mixed-and-rise` lifecycle_split_test:286, names it |
| `growth`:488 (theorem) | `lifecycle_split/eligibility` 301 | `accepted-plan` lifecycle_split_test:79<br>`cited-split` lifecycle_split_test:102<br>`refused-fits` lifecycle_split_test:117, calls it |
| `readings`:541 |  | `refused-readings` lifecycle_split_test:252<br>`mixed-and-rise` lifecycle_split_test:286, names it |
| `rise`:544 (theorem) | `lifecycle_split/accepts?` 340 | `mixed-and-rise` lifecycle_split_test:286, names it |
| `noRise`:551 (theorem) | `lifecycle_split/accepts?` 340 | `refusals` lifecycle_split_test:196<br>`mixed-and-rise` lifecycle_split_test:286, names it |
| `adequacyOnly`:556 (theorem) | `lifecycle_split/posterior` 87 | `refusals` lifecycle_split_test:196<br>`feasibility-controls-posterior` lifecycle_split_test:273, names it |
| `mismatch`:565 (theorem) | `lifecycle_split/accepts?` 340 | `mixed-and-rise` lifecycle_split_test:286<br>`one-negative-reading` lifecycle_split_test:324<br>`stable-work` lifecycle_split_test:498, names it |
| `allMismatch`:575 (theorem) |  | `mixed-and-rise` lifecycle_split_test:286, names it |
| `unjudged`:600 (theorem) |  | `refusals` lifecycle_split_test:196, names it |
| `selfJudged`:604 (theorem) |  | `refused-votes` lifecycle_split_test:220, names it |
| `reserved`:610 (theorem) |  | `part-conditions` lifecycle_split_test:392, names it |
| `rejected`:614 (theorem) | `lifecycle_split/split` 366 | `retry` lifecycle_split_test:336<br>`history` lifecycle_split_test:441<br>`mentioned-answers` lifecycle_split_test:460, names it |
| `citedSplit`:618 (theorem) |  | `cited-split` lifecycle_split_test:102, names it |
| `noFit`:633 (theorem) |  | `refused-fits` lifecycle_split_test:117, names it |
| `wrongRow`:640 (theorem) |  | `refused-fits` lifecycle_split_test:117, names it |
| `outsideText`:649 (theorem) |  | `refused-fits` lifecycle_split_test:117, names it |
| `builtFacts`:660 (theorem) | `lifecycle_split/child` 345 | `partial-delivery` lifecycle_split_test:755, names it |
| `builtIdle`:674 (theorem) |  | `partial-delivery` lifecycle_split_test:755, names it |
| `openSibling`:690 (theorem) |  | `partial-delivery` lifecycle_split_test:755, names it |
| `badBuild`:698 (theorem) |  | `refused-builds` lifecycle_split_test:793, names it |

- Example declarations cited by a test: 25 of 60.
- Example declarations are checked by value in the tests named above (`acceptedPlan`, `controls`, `halfShares`, `mixed`, `refusedVotes`, `refusedReadings`, `deliveredBoth`).
- **Limits marked by tests:** one observation can raise a built part twice; a very unlikely mission can be split and left with a part no click will try.
- No row (7; abbreviations, fixtures, proof steps, and theorems no test cites): `cut_pos`, `ratios_product`, `Ledger`, `patternName`, `UniqueIds`, `Stable.trans`, `selected`.

### `LifecycleNestedSplit.lean` at mathlib4 `64ca78f9ee` (V-LEAN-67)

| Lean | Clojure | Checked by |
|---|---|---|
| `roll`:22 | `lifecycle_split/roll` 410 | `nested-readings` lifecycle_split_test:564<br>`rejected-between-splits` lifecycle_split_test:644, names it |
| `readAll`:29 | `lifecycle_split/read-all` 421 | `nested-readings` lifecycle_split_test:564, names it |
| `atEntry`:32 | `lifecycle_split/at-entry` 428 | `nested-readings` lifecycle_split_test:564, names it |
| `read_filled_iff`:35 (theorem) | `lifecycle_split/roll` 410 | `nested-readings` lifecycle_split_test:564, names it |
| `product`:62 (theorem) | `lifecycle_split/roll` 410 | `nested-readings` lifecycle_split_test:564, names it |
| `nestedProduct`:71 (theorem) | `lifecycle_split/read-all` 421 | `nested-readings` lifecycle_split_test:564, names it |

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
| `channel`:25 | `plan_typing_choice/adequacy` 101 |  |
| `channelValues`:27 (theorem) | `plan_typing_choice/adequacy` 101 | `product-and-restriction` plan_typing_choice_test:72, names it |
| `adequacy`:38 | `plan_typing_choice/adequacy` 101 | `product-and-restriction` plan_typing_choice_test:72, names it |
| `likelihood`:51 | `plan_typing_choice/emissions` 295 | `product-and-restriction` plan_typing_choice_test:72, names it |
| `preference`:58 | `plan_typing_choice/full-price` 310 | `kept-preference` plan_typing_choice_test:64<br>`product-and-restriction` plan_typing_choice_test:72, names it |
| `stay`:69 | `plan_typing_choice/stay` 61 |  |
| `reader`:98 | `plan_typing_choice/reader` 37 | `passing-and-adequate` plan_typing_choice_test:137, calls it |
| `settled`:108 | `plan_typing_choice/settled` 41 | `one-pattern` plan_typing_choice_test:52, calls it |
| `mass`:110 | `plan_typing_choice/initial-mass` 94 |  |
| `model`:117 | `plan_typing_choice/model` 386 | `kept-preference` plan_typing_choice_test:64<br>`product-and-restriction` plan_typing_choice_test:72<br>`good-and-masked` plan_typing_choice_test:99, calls it |
| `trial`:120 | `plan_typing_choice/choose-two` 530 | `scores` plan_typing_choice_test:27<br>`one-pattern` plan_typing_choice_test:52<br>`good-and-masked` plan_typing_choice_test:99, calls it |
| `price`:227 (theorem) | `plan_typing_choice/full-price` 310 | `scores` plan_typing_choice_test:27, names it |
| `scores`:289 (theorem) |  | `scores` plan_typing_choice_test:27<br>`forecast-scores` plan_typing_choice_test:179, names it |
| `strict`:297 (theorem) |  | `scores` plan_typing_choice_test:27<br>`one-pattern` plan_typing_choice_test:52<br>`forecast-scores` plan_typing_choice_test:179, names it |
| `handAllowed`:312 (theorem) |  | `scores` plan_typing_choice_test:27<br>`good-and-masked` plan_typing_choice_test:99, names it |
| `exampleWins`:315 (theorem) |  | `scores` plan_typing_choice_test:27, names it |
| `Forecast.pass`:335 | `plan_typing_choice/pass` 112 | `passing-and-adequate` plan_typing_choice_test:137, calls it |
| `Forecast.passing`:339 (theorem) | `plan_typing_choice/pass` 112 | `passing-and-adequate` plan_typing_choice_test:137, names it |
| `Forecast.adequate`:346 | `plan_typing_choice/adequate` 118 | `passing-and-adequate` plan_typing_choice_test:137, calls it |
| `Forecast.adequateValue`:347 (theorem) | `plan_typing_choice/adequate` 118 | `passing-and-adequate` plan_typing_choice_test:137, names it |
| `Forecast.chance`:350 | `plan_typing_choice/chance` 124 | `passing-and-adequate` plan_typing_choice_test:137, names it |
| `Forecast.fresh`:351 (theorem) | `plan_typing_choice/chance` 124 | `passing-and-adequate` plan_typing_choice_test:137, names it |
| `Forecast.mix`:355 | `plan_typing_choice/mix` 140 | `slot-and-timing` plan_typing_choice_test:151, names it |
| `Forecast.forecast`:358 | `plan_typing_choice/example-forecast` 145 | `slot-and-timing` plan_typing_choice_test:151, calls it |
| `Forecast.noSlot`:373 (theorem) | `plan_typing_choice/example-forecast` 145 | `slot-and-timing` plan_typing_choice_test:151, names it |
| `Forecast.slot`:376 (theorem) | `plan_typing_choice/example-forecast` 145 | `slot-and-timing` plan_typing_choice_test:151, names it |
| `Forecast.grade`:381 | `plan_preference/fact-weight` 30 | `forecast-ties` plan_typing_choice_test:246, names it |
| `Forecast.zeroFinish`:399 (theorem) |  | `certain-failure` plan_typing_choice_test:217, names it |
| `Forecast.tie`:415 (theorem) |  | `forecast-ties` plan_typing_choice_test:246<br>`one-row-foreign-goals` plan_typing_choice_test:263, names it |
| `Forecast.timing`:473 (theorem) | `plan_typing_choice/example-forecast` 145 | `slot-and-timing` plan_typing_choice_test:151, names it |
| `Forecast.model3`:490 | `plan_typing_choice/model` 386 | `kept-preference` plan_typing_choice_test:64<br>`product-and-restriction` plan_typing_choice_test:72<br>`good-and-masked` plan_typing_choice_test:99, calls it |
| `Forecast.trial3`:498 | `plan_typing_choice/choose` 525 | `certificate` plan_typing_choice_test:116<br>`forecast-scores` plan_typing_choice_test:179<br>`certain-failure` plan_typing_choice_test:217, calls it |
| `Forecast.price3`:503 (theorem) | `plan_typing_choice/full-price` 310 | `forecast-scores` plan_typing_choice_test:179, names it |
| `Forecast.atThree`:555 (theorem) |  | `slot-and-timing` plan_typing_choice_test:151, names it |
| `Forecast.outcomeThree`:575 (theorem) |  | `slot-and-timing` plan_typing_choice_test:151, names it |
| `Forecast.riskThree`:590 (theorem) |  | `forecast-scores` plan_typing_choice_test:179, names it |
| `Forecast.ambiguityThree`:615 (theorem) |  | `slot-and-timing` plan_typing_choice_test:151, names it |
| `Forecast.scores`:637 (theorem) |  | `scores` plan_typing_choice_test:27<br>`forecast-scores` plan_typing_choice_test:179, names it |
| `Forecast.strict`:647 (theorem) |  | `scores` plan_typing_choice_test:27<br>`one-pattern` plan_typing_choice_test:52<br>`forecast-scores` plan_typing_choice_test:179, names it |
| `Forecast.failComparison`:650 (theorem) | `plan_typing_choice/choose-two` 530 | `certain-failure` plan_typing_choice_test:217, names it |
| `Forecast.better`:424 (theorem) |  | `part-better` plan_typing_choice_test:235, checks it without naming it |
| `Forecast.partBetter`:659 (theorem) |  | `part-better` plan_typing_choice_test:235, names it |
| `Forecast.uncertain`:666 (theorem) |  | `uncertain` plan_typing_choice_test:289, names it |

- No separate example section.
- No row (86; abbreviations, fixtures, proof steps, and theorems no test cites): `D`, `Bits`, `S`, `O`, `sumVerdicts`, `adequacySum`, `normalized`, `preferenceSum`, `extend`, `A`, `P`, `H`, `State`, `Out`, `M`, `Plan`, `prior`, `massSum`, `wanted`, `point`, `path`, `rollout`, `visible`, `emit`, `average`, `pred`, `predict`, `entropy`, `row`, `ambiguity`, `risk`, `flatStep`, `flatComparison`, `G`, `hand`, `add`, `Forecast.riskAt`, `Forecast.riskPair`, `Forecast.riskPoint`, `Forecast.score`, `Forecast.whole`, `Forecast.cat`, `Forecast.Id`, `Forecast.a`, `Forecast.b`, `Forecast.yieldOf`, `Forecast.eligible`, `Forecast.P`, `Forecast.M`, `Forecast.Plan`, `Forecast.hand`, `Forecast.add`, `Forecast.Q`, `Forecast.first`, `Forecast.handed`, `Forecast.S3`, `Forecast.O3`, `Forecast.rd`, `Forecast.scale`, `Forecast.finishRisk`, `Forecast.F`, `Forecast.seq3`, `Forecast.visible3`, `Forecast.atOne`, `Forecast.atTwo`, `Forecast.readThree`, `Forecast.offset`, `Forecast.G`, `Forecast.handG`, `Forecast.scored`, `Forecast.handPath`, `Forecast.atHand`, `Forecast.seen`, `Forecast.readEarly`, `Forecast.rowEarly`, `Forecast.predicted`, `Forecast.averageEarly`, `Forecast.earlyTerm`, `Forecast.firstTwo`, `Forecast.handTerm`, `Forecast.initial`, `Forecast.initialBelief`, `Forecast.trialSum`, `Forecast.typingG`, `Forecast.handScore`, `Forecast.trialStrict`. `scores` tests check the same numbers, but none cites the last three as theorems about the trial.

### `SituatedMissionTrial.lean` at mathlib4 `91cb4798a0` (V-LEAN-68)

| Lean | Clojure | Checked by |
|---|---|---|
| `wanted`:38 | `plan_typing_choice/wanted` 328 | `wants-and-held-facts` plan_typing_choice_test:360, names it |
| `wants`:41 (theorem) | `plan_typing_choice/wanted` 328 | `wants-and-held-facts` plan_typing_choice_test:360, names it |
| `eligible`:45 | `plan_typing_choice/build-model` 342 |  |
| `allowed`:46 | `plan_typing_choice/good?` 51<br>`plan_typing_choice/build-model` 342 |  |
| `initial`:48 | `plan_typing_choice/initial` 337 | `partial-start` plan_typing_choice_test:341, calls it |
| `reader`:53 | `plan_typing_choice/reader` 37 |  |
| `hidden`:64 | `plan_typing_choice/uniform` 46 | `saved-trial-agrees` plan_typing_choice_test:322, calls it |
| `independent`:67 (theorem) | `plan_typing_choice/uniform` 46<br>`plan_typing_choice/initial-mass` 94 | `saved-trial-agrees` plan_typing_choice_test:322, names it |
| `habit`:81 | `plan_typing_choice/build-model` 342 | `saved-trial-agrees` plan_typing_choice_test:322, calls it |
| `pref`:82 | `plan_typing_choice/full-price` 310 | `saved-trial-agrees` plan_typing_choice_test:322, calls it |
| `temperature`:83 | `plan_typing_choice/build-model` 342 | `saved-trial-agrees` plan_typing_choice_test:322, calls it |
| `model`:90 | `plan_typing_choice/mission-model` 421<br>`plan_typing_choice/build-model` 342 | `saved-trial-agrees` plan_typing_choice_test:322, calls it |
| `trial`:97 | `plan_typing_choice/choose-mission` 535 | `partial-start` plan_typing_choice_test:341<br>`only-hand-over` plan_typing_choice_test:399, calls it |
| `lawful`:102 (theorem) |  | `saved-trial-agrees` plan_typing_choice_test:322, checks it without naming it |
| `startsAt`:109 (theorem) | `plan_typing_choice/states` 71 | `partial-start` plan_typing_choice_test:341<br>`wants-and-held-facts` plan_typing_choice_test:360, names it |
| `firstReading`:120 (theorem) | `plan_typing_choice/initial` 337 | `partial-start` plan_typing_choice_test:341<br>`only-hand-over` plan_typing_choice_test:399, names it |
| `turnZero`:137 (theorem) |  | `partial-start` plan_typing_choice_test:341, names it |
| `supported`:149 (theorem) | `plan_typing_choice/build-model` 342 | `supported-squares` plan_typing_choice_test:382, names it |
| `square`:173 (theorem) |  | `supported-squares` plan_typing_choice_test:382, names it |
| `handAllowed`:183 (theorem) |  | `supported-squares` plan_typing_choice_test:382, names it |
| `handOnly`:195 (theorem) | `plan_typing_choice/choose-mission` 535 | `only-hand-over` plan_typing_choice_test:399, names it |
| `emptyCatalogue`:209 (theorem) |  | `only-hand-over` plan_typing_choice_test:399, names it |
| `noOpenRow`:215 (theorem) |  | `only-hand-over` plan_typing_choice_test:399, names it |

- `Example.agrees` is checked in `saved-trial-agrees` (every state, A, B, C, D and E) and `Example.partialStart` in `partial-start`.
- The end prediction `Q` is a parameter in this Lean. `choose-mission` computes it (`SituatedHandOver`, below); only the trial controls pass one. A missing one, one that is not a law on the mission's facts, and a horizon below 2 are refused (`mission-refusals`).
- **Not joined to the click.** The fits come from the saved notes (`SituatedFitRow`, below).
- No row (7; abbreviations and proof steps): `I`, `Plan`, `State`, `Outcome`, and the lemmas `total`, `retained`, `hand`.

### `SituatedHandOver.lean` at mathlib4 `f9dd3ffd7a` (V-LEAN-80)

| Lean | Clojure | Checked by |
|---|---|---|
| `weight`:32 | `plan_typing_choice/weight` 258 | `products` plan_typing_choice_test:527, names it |
| `mass`:33 | `plan_typing_choice/mass` 265 | `products` plan_typing_choice_test:527, names it |
| `total`:34 (theorem) | `plan_typing_choice/mass` 265 | `products` plan_typing_choice_test:527, names it |
| `nonnegative`:36 (theorem) | `plan_typing_choice/mass` 265 | `products` plan_typing_choice_test:527, names it |
| `pairMass`:42 (theorem) | `plan_typing_choice/mass` 265 | `products` plan_typing_choice_test:527, names it |
| `units`:97 | `plan_typing_choice/units` 244 | `products` plan_typing_choice_test:527, names it |
| `predict`:99 | `plan_typing_choice/predict` 289 | `products` plan_typing_choice_test:527, names it |
| `pair`:123 (theorem) | `plan_typing_choice/predict` 289 | `products` plan_typing_choice_test:527, names it |
| `beats`:135 | `plan_typing_choice/beats` 154 | `comparison` plan_typing_choice_test:471<br>`belief-matters` plan_typing_choice_test:455, names it |
| `attempts`:139 | `plan_typing_choice/attempts` 170 | `offered-and-excluded` plan_typing_choice_test:441, names it |
| `offered`:143 (theorem) | `plan_typing_choice/attempts` 170 | `offered-and-excluded` plan_typing_choice_test:441, names it |
| `comparison`:153 (theorem) | `plan_typing_choice/beats` 154 | `comparison` plan_typing_choice_test:471, names it |
| `retryOut`:173 (theorem) | `plan_typing_choice/attempts` 170 | `belief-matters` plan_typing_choice_test:455, names it |
| `halfIn`:177 (theorem) | `plan_typing_choice/attempts` 170 | `belief-matters` plan_typing_choice_test:455, names it |
| `excluded`:187 (theorem) | `plan_typing_choice/attempts` 170 | `offered-and-excluded` plan_typing_choice_test:441, names it |
| `bound`:200 | `plan_typing_choice/rate` 188 | `belief-matters` plan_typing_choice_test:455, names it |
| `rate`:203 | `plan_typing_choice/rate` 188 | `belief-matters` plan_typing_choice_test:455, names it |
| `rateBounds`:204 (theorem) | `plan_typing_choice/rate` 188 | `belief-matters` plan_typing_choice_test:455, names it |
| `added`:212 | `plan_typing_choice/added` 194 | `products` plan_typing_choice_test:527, names it |
| `yields`:213 | `plan_typing_choice/yields` 233 | `products` plan_typing_choice_test:527, names it |
| `forecast`:214 | `plan_typing_choice/forecast` 276<br>`plan_typing_choice/choose-mission` 535 | `products` plan_typing_choice_test:527, names it<br>`mixed-scores` plan_typing_choice_test:599, names it |
| `unchanged`:218 (theorem) | `plan_typing_choice/predict` 289 | `products` plan_typing_choice_test:527, names it |
| `failed`:223 (theorem) | `plan_typing_choice/forecast` 276 | `belief-matters` plan_typing_choice_test:455, names it |
| `single`:230 (theorem) | `plan_typing_choice/predict` 289 | `products` plan_typing_choice_test:527, names it |
| `typed`:235 (theorem) | `plan_typing_choice/predict` 289 | `belief-matters` plan_typing_choice_test:455, names it |
| `rowCover`:240 (theorem) | `plan_typing_choice/mass` 265 | `hand-and-joint` plan_typing_choice_test:554, names it |
| `different`:253 (theorem) | `plan_typing_choice/rate` 188 | `belief-matters` plan_typing_choice_test:455, names it |
| `order`:283 (theorem) | `plan_typing_choice/mass` 265 | `order` plan_typing_choice_test:570, names it |
| `Example.agrees`:311 (theorem) | `plan_typing_choice/forecast` 276 | `supported-forecast-agrees` plan_typing_choice_test:583, names it |
| `Example.offeredRow`:351 (theorem) | `plan_typing_choice/attempts` 170 | `offered-and-excluded` plan_typing_choice_test:441, names it |
| `Example.failedHand`:356 (theorem) | `plan_typing_choice/forecast` 276 | `belief-matters` plan_typing_choice_test:455, names it |
| `Example.twoRetries`:373 (theorem) | `plan_typing_choice/attempts` 170 | `two-retries` plan_typing_choice_test:504, names it |
| `Example.highIn`:437 (theorem) | `plan_typing_choice/attempts` 170 | `belief-matters` plan_typing_choice_test:455, names it |
| `Example.beliefMatters`:451 (theorem) | `plan_typing_choice/rate` 188 | `belief-matters` plan_typing_choice_test:455, names it |
| `Example.handMass`:445 (theorem) | `plan_typing_choice/forecast` 276 | `hand-and-joint` plan_typing_choice_test:554, names it |
| `Example.jointMass`:457 (theorem) | `plan_typing_choice/forecast` 276 | `hand-and-joint` plan_typing_choice_test:554, names it |

- **The comparison is the click's own trial.** There is no cut-off number. If the bounds of an attempt and of stopping overlap without a certified tie, the model is refused by name (`:unseparated-attempt`); no live mission does this today.
- `Example.twoRetries` is checked at lengths 3 and 4 with the masses calculated in V-LEAN-80, which the Lean does not prove.
- No row (19; fixtures, proof steps, and theorems no test cites): `one`, `marginal`, `cover`, `best_not_stop`, `stopScore`, `directBelief`, `permPrior`, `Example.noTyped`, `Example.typedRow`, `Example.mixed`, `Example.oneFit`, `Example.k`, `Example.openRow`, `Example.scalar`, `Example.menuRow`, `Example.another`, `Example.twoFailed`, `Example.twoView`, `Example.high`.

### `SituatedFitRow.lean` at mathlib4 `f9dd3ffd7a` (V-LEAN-78, V-LEAN-80)

| Lean | Clojure | Checked by |
|---|---|---|
| `requests`:28 | `plan_typing_choice/requests` 199 | `fresh-plans` plan_typing_choice_test:635<br>`mixed-plans` plan_typing_choice_test:655, checks it without naming it |
| `offered`:32 (theorem) | `plan_typing_choice/requests` 199 | `fresh-plans` plan_typing_choice_test:635, checks it without naming it |
| `InHand`:41 | `plan_typing_choice/in-hand` 207<br>`lifecycle_click/fit-notes` 176 | `saved-hand-only` plan_typing_choice_test:698, checks it without naming it |
| `separate`:47 (theorem) | `plan_typing_choice/requests` 199 | `saved-hand-only` plan_typing_choice_test:698, names it |
| `Entry`:60 | `plan_typing_choice/mission-entries` 221 | `mixed-plans` plan_typing_choice_test:655, checks it without naming it |
| `owner`:63 | `plan_typing_choice/owner` 231<br>`plan_typing_choice/good?` 51 | `request-constraints` plan_typing_choice_test:686, names it |
| `yields`:65 | `plan_typing_choice/yields` 233 | `fresh-plans` plan_typing_choice_test:635<br>`mixed-plans` plan_typing_choice_test:655, checks it without naming it |
| `allowed`:67 | `plan_typing_choice/good?` 51 | `request-constraints` plan_typing_choice_test:686, names it |
| `prediction`:72 | `plan_typing_choice/forecast` 276 | `fresh-plans` plan_typing_choice_test:635, checks it without naming it |
| `buildTrial`:80 | `plan_typing_choice/build-model` 342 | `no-requests` plan_typing_choice_test:725, checks it without naming it |
| `supported`:97 (theorem) | `plan_typing_choice/build-model` 342 | `mixed-plans` plan_typing_choice_test:655, names it |
| `trialFor`:104 | `plan_typing_choice/mission-trial` 401 | `no-requests` plan_typing_choice_test:725, checks it without naming it |
| `trial`:108 | `plan_typing_choice/mission-model` 421<br>`plan_typing_choice/choose-mission` 535 | `no-requests` plan_typing_choice_test:725<br>`fresh-plans` plan_typing_choice_test:635, names it |
| `noRequests`:110 (theorem) | `plan_typing_choice/mission-trial` 401 | `no-requests` plan_typing_choice_test:725, checks it without naming it |
| `order`:169 (theorem) | `plan_typing_choice/in-hand` 207<br>`plan_typing_choice/mission-entries` 221 | `mixed-plans` plan_typing_choice_test:655, names it |
| `Example.freshRequest`:211 (theorem) | `plan_typing_choice/requests` 199 | `fresh-plans` plan_typing_choice_test:635, names it |
| `Example.freshPlans`:234 (theorem) | `plan_typing_choice/choose-mission` 535 | `fresh-plans` plan_typing_choice_test:635, names it |
| `Example.mixedMenu`:319 (theorem) | `lifecycle_click/actions` 224 | `mixed-plans` plan_typing_choice_test:655, names it |
| `Example.twoEntries`:339 (theorem) | `plan_typing_choice/mission-entries` 221 | `mixed-plans` plan_typing_choice_test:655, names it |
| `Example.noFills`:354 (theorem) | `plan_typing_choice/attempts` 170 | `fresh-plans` plan_typing_choice_test:635<br>`mixed-plans` plan_typing_choice_test:655, names it |

- **Stricter than this Lean (V-LEAN-78, asked for by claude-77):** `InHand` compares only row, name and hash. The code takes each fit from the saved positive note, THEN included, lists each row and pattern once, and refuses a supplied catalogue. The Lean repair is planned.
- **Not joined to the click.** The click still chooses its own moves; the plan only scores.
- **Time:** one entry under a second, two 5 to 10 seconds, three not within a minute (codex-96, 2026-12-31).
- No row (17; abbreviations, fixtures and proof steps): `ModelTrial`, `expanded`, `weights`, `withRequests`, `eligibility`, `sameMenu`, `Example.view`, `Example.noneYet`, `Example.fresh`, `Example.freshFits`, `Example.R`, `Example.only`, `Example.onlyEntry`, `Example.catalogue`, `Example.mixed`, `Example.mixedEligible`, `Example.mixedFits`.

### `SituatedNextMove.lean` at mathlib4 `d1795c17c3` (V-LEAN-85)

| Lean | Clojure | Checked by |
|---|---|---|
| `tied`:32 | `plan_next_move/leaders` 18<br>`plan_next_move/ordered` 22 | `greatest-first-mass` plan_next_move_test:55<br>`ordered-requests` plan_next_move_test:42, names it |
| `translate`:52 | `plan_next_move/translate` 10 | `fresh-shape-and-one-fit` plan_next_move_test:30, checks it without naming it |
| `winners`:64 | `plan_next_move/winners` 27 | `greatest-first-mass` plan_next_move_test:55, names it |
| `planOffered`:72 (theorem) | `plan_next_move/winners` 27 | `fresh-shape-and-one-fit` plan_next_move_test:30<br>`greatest-first-mass` plan_next_move_test:55, names it, in `decision` |
| `order`:94 (theorem) | `plan_next_move/choose` 48 | `ordered-requests` plan_next_move_test:42, names it |
| `holeMenu`:117 | `plan_next_move/hand-over` 36 | `restricted-trial` plan_next_move_test:94, names it |
| `holeTies`:121 | `plan_next_move/hand-over` 36<br>`lifecycle_click/trial-on` 260 | `hand-and-return` plan_next_move_test:69, checks it without naming it |
| `sameScore`:133 (theorem) | `lifecycle_click/trial-on` 260 | `hand-and-return` plan_next_move_test:69<br>`restricted-trial` plan_next_move_test:94, names it |
| `noAttempt`:173 (theorem) | `plan_next_move/hand-over` 36 | `hand-and-return` plan_next_move_test:69, names it |
| `ordered`:186 | `lifecycle_click/actions` 224<br>`plan_next_move/ordered` 22 | `tie-order` plan_next_move_test:108, names it |
| `first`:196 | `plan_next_move/ordered` 22 | `ordered-requests` plan_next_move_test:42<br>`tie-order` plan_next_move_test:108, names it |
| `writes`:205 | `plan_next_move/writes` 32 | `writes-wait` plan_next_move_test:81, names it |
| `handOver`:209 | `plan_next_move/hand-over` 36 | `writes-wait` plan_next_move_test:81, names it |
| `additions`:213 | `plan_next_move/winners` 27 | `tie-order` plan_next_move_test:108, checks it without naming it |
| `choose`:226 | `plan_next_move/choose` 48 | `fresh-shape-and-one-fit` plan_next_move_test:30, calls it |
| `returns`:281 (theorem) | `plan_next_move/choose` 48 | `hand-and-return` plan_next_move_test:69, names it |
| `handOffered`:293 (theorem) | `plan_next_move/hand-over` 36 | `hand-and-return` plan_next_move_test:69, names it, in `decision` |
| `offered`:312 (theorem) | `plan_next_move/choose` 48 | `fresh-shape-and-one-fit` plan_next_move_test:30<br>`greatest-first-mass` plan_next_move_test:55, names it, in `decision` |
| `oneFit`:322 (theorem) | `plan_next_move/choose` 48 | `fresh-shape-and-one-fit` plan_next_move_test:30, names it |
| `Example.freshShape`:354 (theorem) | `plan_next_move/choose` 48 | `fresh-shape-and-one-fit` plan_next_move_test:30, names it |

- **Not joined to the click.** `plan_next_move/choose` is called by nothing. The Lean that makes the whole click follow it is not written.
- The record names every tied move and says `:listed-order` (ruling 43). No certified tie between an attempt and stopping was found, so that order is tested on a supplied tie.
- Rows with needs follow the menu as it is today; the needs rule is held until its Lean repair.
- The masses in the tests are calculated in V-LEAN-85, not proved.
- No row (18; proof steps and fixtures): `greatest`, `someMove`, `typing`, `winnersFor`, `named`, `idle`, `holeNonempty`, `holeSelected`, `covers`, `member`, `addition`, `firstMiss`, `planNonempty`, `planKind`, `handChosen`, `handReturns`, `holeOrder`, `oneInHand`.

### `WholeClick.lean` at mathlib4 `dd1120b2f7` (V-LEAN-76)

| Lean | Clojure | Checked by |
|---|---|---|
| `ClickInput`:26 | `whole_click/click-input` 286 | `live-reading-boundary` whole_click_test:768, names it |
| `Failure`:32 | `whole_click/row-to-start` 59 | `errors-preserve-store` whole_click_test:668, names it |
| `Decision`:40 | `whole_click/decision-for-target` 76<br>`whole_click/kind` 109 | `ordered-failures` whole_click_test:87<br>`named-field` whole_click_test:142<br>`released-need` whole_click_test:406, calls it |
| `lookup`:46 | `whole_click/lookup` 49 | `fixture-decision` whole_click_test:56, names it |
| `decide`:49 | `whole_click/decide` 97 | `ordered-failures` whole_click_test:87<br>`live-reading-boundary` whole_click_test:768, names it |
| `plannedLength`:69 | `whole_click/planned-length` 119 | `fixture-clicks` whole_click_test:229, calls it |
| `drive`:100 | `whole_click/drive` 137 | `choice-order` whole_click_test:317, names it |
| `saveMoves`:111 | `whole_click/save-moves` 185 |  |
| `replay`:115 | `whole_click/replay` 214 | `fixture-clicks` whole_click_test:229, calls it |
| `bounded`:145 (theorem) |  | `bounded` whole_click_test:291, names it |
| `lengthExact`:169 (theorem) |  | `bounded` whole_click_test:291, names it |
| `shortStop`:185 (theorem) |  | `failed-run` whole_click_test:261<br>`bounded` whole_click_test:291, names it |
| `ClickRecord`:230 | `whole_click/kind` 109 | `named-field` whole_click_test:142<br>`released-need` whole_click_test:406<br>`fresh-peer` whole_click_test:496, calls it |
| `complete`:235 | `whole_click/complete` 172 | `errors-preserve-store` whole_click_test:668, names it |
| `click`:241 | `whole_click/click` 195 | `named-field` whole_click_test:142<br>`fixture-clicks` whole_click_test:229<br>`three-passages-through-whole-click` whole_click_test:334, calls it |
| `storeAt`:244 | `whole_click/store-at` 190 | `fixture-clicks` whole_click_test:229<br>`already-delivered` whole_click_test:253, calls it |
| `store'`:249 | `whole_click/store'` 202 | `errors-preserve-store` whole_click_test:668, names it |
| `Decision.kind`:257 | `whole_click/kind` 109 | `named-field` whole_click_test:142<br>`released-need` whole_click_test:406<br>`fresh-peer` whole_click_test:496, calls it |
| `ClickRecord.kind`:262 | `whole_click/kind` 109 | `named-field` whole_click_test:142<br>`released-need` whole_click_test:406<br>`fresh-peer` whole_click_test:496, calls it |
| `exactly_one`:267 (theorem) | `whole_click/check` 245 | `others-and-verdict-independence` whole_click_test:683, names it |
| `noMission`:274 (theorem) |  | `no-mission` whole_click_test:570, names it |
| `others_untouched`:283 (theorem) |  | `others-and-verdict-independence` whole_click_test:683, names it |
| `checkpoint`:292 (theorem) | `whole_click/store-at` 190 | `fixture-clicks` whole_click_test:229, names it |
| `chosen_is_layer1`:300 (theorem) | `whole_click/decision-for-target` 76 | `ordered-failures` whole_click_test:87, calls it |
| `worked`:315 (theorem) | `whole_click/check` 245 | `named-field` whole_click_test:142<br>`mixed-record-check` whole_click_test:170<br>`fixture-clicks` whole_click_test:229, calls it |

- Example declarations cited by a test: 13 of 51.
- No row (15; abbreviations, fixtures, proof steps, and theorems no test cites): `MissionId`, `Store`, `Reply`, `Move`, `step`, `Ending`, `Ending.advance`, `Trace`, `replay_prefix`, `untouched`, `emptyLast`, `savedLast`, `click_total`, `Case`, `failed`.

### `WholeClickDelivered.lean` at mathlib4 `98e898ab67` (V-LEAN-62)

| Lean | Clojure | Checked by |
|---|---|---|
| `mark`:19 | `whole_click/mark` 17 | `saved-delivery-feed` whole_click_test:194<br>`refused-typing-failed-fill-and-partial-fill` whole_click_test:640, calls it |
| `pending`:23 | `whole_click/pending` 25 |  |
| `feed`:26 | `whole_click/feed` 31 | `saved-delivery-feed` whole_click_test:194<br>`rejects-retired-peer` whole_click_test:530<br>`set-delivery-does-not-supply-members` whole_click_test:559, calls it |
| `feed_idem`:31 (theorem) | `whole_click/feed` 31 | `saved-delivery-feed` whole_click_test:194, names it |
| `feed_keeps`:34 (theorem) | `whole_click/mark` 17 | `saved-delivery-feed` whole_click_test:194, names it |
| `feed_none`:37 (theorem) | `whole_click/feed` 31 | `saved-delivery-feed` whole_click_test:194, names it |
| `feed_only_delivered`:41 (theorem) | `whole_click/feed` 31 | `saved-delivery-feed` whole_click_test:194, names it |
| `feedEnding` (theorem, at `5243359886`, V-LEAN-74) | `whole_click/feed` 31<br>`mission_run_record/numbered` 152 | `renumbered` whole_click_test:462, names it |
| `Example.renumbered` (theorem, at `5243359886`, V-LEAN-74) | `mission_run_record/numbered` 152 | `renumbered` whole_click_test:462, names it |
| `ready`:48 | `whole_click/ready` 44 | `delivered-never-chosen` whole_click_test:544<br>`no-mission` whole_click_test:570, names it |
| `click`:49 | `whole_click/click` 195 | `named-field` whole_click_test:142<br>`fixture-clicks` whole_click_test:229<br>`three-passages-through-whole-click` whole_click_test:334, calls it |
| `store'`:50 | `whole_click/store'` 202 | `errors-preserve-store` whole_click_test:668, names it |
| `delivered_never_chosen`:84 (theorem) | `whole_click/click` 195 | `delivered-never-chosen` whole_click_test:544, names it |

- Example declarations cited by a test: 24 of 59.
- No row (2; abbreviations, fixtures, proof steps, and theorems no test cites): `candidate`, `available`.

### `WholeClickEvidence.lean` at mathlib4 `98e898ab67` (V-LEAN-62)

| Lean | Clojure | Checked by |
|---|---|---|
| `refusedTyping`:26 (theorem) |  | `refused-typing-failed-fill-and-partial-fill` whole_click_test:640, names it |
| `failedFill`:37 (theorem) |  | `refused-typing-failed-fill-and-partial-fill` whole_click_test:640, names it |
| `partialFill`:72 (theorem) |  | `refused-typing-failed-fill-and-partial-fill` whole_click_test:640, names it |
| `operatorAnswer`:84 (theorem) |  | `refused-typing-failed-fill-and-partial-fill` whole_click_test:640, names it |
| `dated`:90 (theorem) |  | `dated-and-undated` whole_click_test:626, names it |
| `undated`:95 (theorem) |  | `dated-and-undated` whole_click_test:626, names it |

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
| `habit`:57 | `mission_classes/weights` 179 | `mixed-record-check` whole_click_test:170, names it |
| `ordinary`:60 (theorem) |  | `priority-and-ordinary` mission_classes_test:338<br>`named-field` mission_classes_test:403, names it |
| `unnamed_scores_lower`:68 (theorem) |  | `priority-and-ordinary` mission_classes_test:338, names it |
| `namedWins`:87 (theorem) | `mission_classes/choose` 226 | `priority-and-ordinary` mission_classes_test:338, names it |
| `unnamedWins`:93 (theorem) | `mission_classes/choose` 226 | `priority-and-ordinary` mission_classes_test:338, names it |
| `named`:128 | `mission_classes/separate-mixed` 92 | `shared-key` mission_classes_test:369, names it |
| `sameTarget`:130 (theorem) |  | `shared-key` mission_classes_test:369, names it |
| `weights`:137 | `mission_classes/weights` 179 | `shared-key` mission_classes_test:369, names it |
| `outcome`:138 | `mission_classes/choose` 226 |  |
| `noUnnamed`:143 (theorem) | `mission_classes/choose` 226 | `priority-and-ordinary` mission_classes_test:338, names it |
| `comparison`:164 | `mission_classes/eligible-classes` 168 | `shared-key` mission_classes_test:369<br>`mixed-record-check` whole_click_test:170, names it |
| `alternative`:175 | `mission_expanded_record/alternative` 32 | `fixture-decision` whole_click_test:56, reached through the run |
| `explain`:191 | `mission_expanded_record/explain` 154 | `mixed-record-check` whole_click_test:170, names it |
| `run`:224 | `mission_run_record/run` 222 | `fixture-decision` whole_click_test:56, names it |
| `lookup`:233 | `whole_click/lookup` 49 | `unnamed-prior` mission_classes_test:314<br>`fixture-decision` whole_click_test:56, names it |
| `hand`:236 | `whole_click/row-to-start` 59 | `ordered-failures` whole_click_test:87, calls it |
| `decide`:249 | `whole_click/decide` 97 | `fixture-decision` whole_click_test:56<br>`ordered-failures` whole_click_test:87<br>`fixture-click3` whole_click_test:360, calls it |
| `click`:260 | `whole_click/click` 195 | `named-field` mission_classes_test:403<br>`fixture-clicks` whole_click_test:229<br>`three-passages-through-whole-click` whole_click_test:334, calls it |
| `store'`:261 | `whole_click/store'` 202 | `errors-preserve-store` whole_click_test:668, names it |
| `firstAction`:266 (theorem) |  | `fixture-click3` whole_click_test:360, names it |
| `named_field`:271 (theorem) |  | `named-field` mission_classes_test:403<br>`named-field` whole_click_test:142, names it |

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
| `WholeClick.store'` | `saved-store/write!` replaces the chosen mission's file | the same test: the store on disk equals `store'` |
| `WholeClick.others_untouched` | `saved-store/write!` | the same test: the other mission's bytes do not change |
| `WholeClickTotal.Consistent` (a saved state is filed under its own id) | `saved-store/encode`, `saved-store/decode` | `saved-store-test/damaged-file-is-named-and-untouched` |
| `LifecycleClick.VerdictOn` (`fit`) at f081619236 (V-LEAN-89) | `seat-requests/fits-request`, `read-fits`, `fit-judge-request`, `read-fit-judgment`, `fits-answer`; sent by `seat-jobs/fits!`; called by `click-entry/click!` for a fit move | `seat-requests-test/two-fits-in-seat-order`: two fits with two judges, in order; `judgments-must-belong-to-their-fit`: swapped, missing or unread judgments give no answer; `seat-jobs-test/two-fits-go-to-one-judge-in-order`, `seat-jobs-test/failed-second-judge-stops-without-a-partial-answer` |
| `LifecycleClick.FitReply`, its five fields as given; read only by `lifecycle-click/read-fit-reply` (f081619236, V-LEAN-89) | `seat-requests/fit-judge-request` asks for the words, `read-fit-judgment` and `fits-answer` hand the reply on whole. Nonblank words are the frame's own rule | `seat-jobs-test/three-judgments-keep-their-words-and-stated-verdicts`, `seat-requests-test/fit-words-are-required-and-nonblank` |
| `LifecycleClick.Example.denied`, `deniedThen` (f081619236, V-LEAN-89) | `click-entry/click!`; `click-ending/page` gives the words and says when verdict and answers disagree | `click-entry-test/a-fit-that-denies-its-own-grounds-is-never-typed`: for each question, saved as does-not, untyped, read back in a second JVM, named as answered in the next click; `page-keeps-the-words-and-reports-both-directions-of-disagreement` |
| `LifecycleClick.invalidFitJudge` (25f9208733, V-LEAN-86) | `click-entry/click!` refuses an unnamed seat, or fitter and judge the same, before any reading or question | `click-entry-test/missing-arguments-and-same-seat-precede-all-io`, `a-denial-by-an-invalid-judge-counts-for-nothing-on-the-page` |
| `LifecycleClick.VerdictOn` (`noneFits`), `LifecycleClick.noneAnswer` | the same, for none fits; called by `click-entry/click!`; the write-a-pattern move that follows is not built and ends the click | `seat-requests-test/none-answer-retains-the-tension`, `seat-requests-test/empty-is-not-none`, `seat-jobs-test/no-fit-sends-only-the-fitter-question`, `click-entry-test/none-fits-leads-to-a-write-without-another-question` |
| `LifecycleClick.VerdictOn` (`typing`, its verdict and receipt), `LifecycleHole.TypingVerdict` at c409f86ef3 (V-LEAN-79) | `seat-requests/adequacy-request`, `read-adequacy`; sent by `seat-jobs/adequacy!`; `click-entry/click!` builds the typing answer from the saved fit, asking this click’s judge and taking the name from the job | `seat-jobs-test/adequacy-is-one-question-with-one-measured-judge`, `seat-jobs-test/rejected-adequacy-requests-never-reach-agency`, `click-entry-test/typing-uses-this-clicks-judge-and-no-fitter`, `typing-uses-the-judge-from-the-job`, `the-earlier-fitter-cannot-judge-the-statement` |
| `LifecycleClick.FitNote`, `heldFit`, `sameEligibility` and its `judgment`, at f081619236 (V-LEAN-89) | `saved-store/write!` and `read-store` carry the full reading and separate span sets. `lifecycle-click/rebuild` restores the fit. Its judge stays in the note. A fitted entry whose judgment is missing or unreadable refuses the file as `:fit-judgment` | `saved-store-test/saved-corners-and-reading-survive-a-second-jvm`, `a-bad-fit-judge-does-not-block-the-store-or-allow-typing`, `unreadable-fit-judgments-refuse-the-file-on-read-and-write`, `a-readable-disagreement-and-rejected-notes-survive` |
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
| `WholeClick.Ending`, in words | `click-ending/page`, written as `ending.txt` beside `ending.edn`: the mission, each move's result from the trail entry it appended, the ending, tied choices in listed order and the location of judged or retained work; it scores and decides nothing | `click-entry-test/a-click-without-a-move-says-so`, `the-ending-page-tells-each-result-apart`, `the-earlier-fitter-cannot-judge-the-statement`, `a-result-that-was-not-saved-is-not-called-saved`, `page-names-unmerged-work-and-its-closed-files`, `page-distinguishes-no-branch-from-unknown` |
| `WholeClick.Example.failedRun` (mathlib4 c4f17d0648) | `click-entry/click!` | `click-entry-test/failed-fill-stops-with-moves-left`: fit, type, attempt, stop, belief 1/10. `a-click-without-a-move-says-so`: the next two clicks on the same store choose the mission again, make no move and leave its file's bytes unchanged |
| `LifecycleTurn.HoleObservation`, the cost | `seat-requests/fill-verdict`, from measured tokens and two provisional limits | `click-entry-test/measured-level-boundaries`, `click-entry-test/unknown-cost-preserves-the-commit-without-a-verdict` |
| Outside Lean, claude-67 item 16 | `seat-jobs/read-commit` and `fill!` keep the commit, branches, changed files, futon2 closed-set paths and merge status with the work exchange. `click-entry/click!` also keeps these on an ending without a verdict. Delivery still follows `LifecycleClick.apply` | `seat-jobs-test/branch-diff-and-ancestry-follow-the-common-repository`, `no-main-is-unknown-not-an-empty-diff`, `failed-location-checks-keep-the-commit-and-ask-the-judge` |
| Outside Lean, claude-67 item 43 | `click-entry/click!` counts `:tied` decisions in `ending.edn` under `:ties`, including the first and the final choice at the planned length. `click-ending/page` names the tied moves in listed order | `click-entry-test/the-first-choice-counts-on-resume`, `tied-fits-name-both-patterns-in-order`, `tie-uses-the-listed-order` |

**Stated in the Lean, not yet carried:**
- a page for the first move, the plan and the choice of a hole;
- choosing the next move by the plan (entry 13), and learning beyond the saved beliefs; `over-budget` is never produced, because no budget is stated.
