# War Machine correspondence: Lean to Clojure

One row per Lean declaration the build implements. Each coordinator keeps the rows of its own section and updates them at every merge. This page is the source for the paper's supplement. It records what is checked; it is not a proof that the two agree.

**Nothing here is wired: a live click refuses at layer 1.**

| Section | Owner | Rows | State |
|---|---|---:|---|
| 1. Layer 1 and the whole click | claude-77 | 385 | at futon2 `0b01dfd9a`, 31 December 2026 |
| 2. Layers 2 and 3 on a mission | claude-78 | 0 | to be added |
| 3. Saved states on disk, seats, step record, entry | claude-79 | 0 | to be added |

## How to read a row

- **Lean:** the declaration, in the file named by the heading (`DarkTower/WarMachine/` unless the heading gives a path). Declarations inside `Example` namespaces have no row; the tests use their values.
- **Verified by:** the last verification that covered the declaration's present text, or, where a newer text is still being verified, the last one that passed.
- **Clojure** and **Test:** namespace and name, without line numbers because those go stale. Namespaces are under `futon2.aif.wm`.
- **State:** *verified* (Lean only, no Clojure yet), *built* (merged to main and has a test), *wired* (a live click runs it). "Built to the verified version" means the Lean has moved on since and the build follows the older text.

The word after each test says what it compares:

| Word | Meaning |
|---|---|
| Lean value | a value the Lean proves for one of its examples; real numbers are compared as decimals |
| Lean refusal | a refusal or ending the Lean states |
| record check | a stored record is checked again, or altered and rejected |
| law on fixtures | a Lean theorem tried on a few examples, which does not prove it for the code |
| law on live inputs | the same, on the live field's inputs |
| hand-worked value | worked out from the definition, not proved in the Lean |

**To check the names** after an edit: `python3 ~/storage/c77/correspondence/check.py <this file> <futon2 commit> <mathlib4 commit>`. It confirms that every declaration, function and test named here exists. It does not check meaning.

## 1. Layer 1 and the whole click

Lean read at mathlib4 `4f3d3ff224`; Clojure at futon2 `0b01dfd9a`.

- **Where the rows come from:** 309 are carried over from the table of 30 December, 76 are new today. Every name was checked by script. For 182 of the carried rows a named test has been edited since; I have not re-read those tests one by one, so their word in the Test column is from 30 December.
- **13 rows follow an older Lean text.** Twelve wait for V-LEAN-64 (the click sees the mission's text and catalogue, and can write a new pattern). One, `SelectionRunRecord.relevant`, waits for V-LEAN-65: when two records of one mission conflict, the build may name the wrong benefit of a set. The refusal itself is right.
- **Missions that name no benefit** follow `WholeClickUnnamed`. It replaces `revise`, `reason`, `dispose`, `Account`, `Disposition` and `linkedCandidates` of `SelectionBenefitRequired`, which the build no longer implements.
- **The budget differs from the Lean by ruling:** see `SelectionLumped.run`.
- **Lean with no row:** `WholeClickTotal` (V-LEAN-48) is held and not built. `SelectionDraw` is read by `mission-inputs/draw!`, but by ruling nothing is built on a draw. The other definitions without a function, and the theorems no test exercises, are listed as of 30 December in `~/storage/c77/layer1-correspondence.md`, part (a).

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
| `relevant` | V-LEAN-59 | `mission-run-record/relevant` | `mission-run-record-test/relevant-and-ignored`, hand-worked value | built to the verified version; V-LEAN-65 pending | **the build still labels a conflict with the first name in the set**; the corrected label (item 21) follows once V-LEAN-65 passes |

### `SelectionMissionEvidence.lean`

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Lookup` | V-LEAN-59 | `mission-choice/menu-inputs` | `mission-choice-test/reading`, hand-worked value | built | mission id with benefit key |
| `readFor` | V-LEAN-59 | `mission-choice/read-for` | `mission-choice-test/reading`, Lean value | built |  |
| `missionInputs` | V-LEAN-59 | `mission-choice/menu-inputs` | `mission-classes-test/unnamed-prior`, hand-worked value<br>`whole-click-test/after-first-and-peers`, Lean value | built |  |
| `missionMenu` | V-LEAN-59 | `mission-menu/build`<br>`mission-choice/menu-inputs` | `whole-click-test/after-first-and-peers`, Lean value | built |  |
| `singlePending` (theorem) | V-LEAN-59 | `mission-choice/read-for` | `mission-choice-test/reading`, Lean value<br>`mission-run-record-test/typing-supplies-one-pending-report`, law on fixtures | built |  |
| `setPending` (theorem) | V-LEAN-59 | `mission-choice/read-for` | `mission-choice-test/reading`, Lean value<br>`mission-run-record-test/set-and-unnamed-readings`, law on fixtures | built |  |

### `WholeClick.lean`

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `Store` | V-LEAN-45 | `whole-click/click-input` | `whole-click-test/fixture-clicks`, Lean value | built | a map from mission id to saved mission, in memory; disk is claude-79's |
| `ClickInput` | V-LEAN-45 | `whole-click/click-input`<br>`whole-click/read-input!` | `whole-click-test/live-reading-boundary`, hand-worked value | built to the verified version; V-LEAN-64 pending | the newer Lean adds the mission text and catalogue seen by the click; the build does not have that field |
| `Failure` | V-LEAN-45 | `whole-click/row-to-start`<br>`whole-click/decision-for-target` | `whole-click-test/ordered-failures`, Lean refusal | built |  |
| `Decision` | V-LEAN-45 | `whole-click/decide`<br>`whole-click/decision-for-target` | `whole-click-test/fixture-decision`, Lean value | built to the verified version; V-LEAN-64 pending |  |
| `lookup` | V-LEAN-45 | `whole-click/lookup` | `whole-click-test/fixture-decision`, Lean value | built |  |
| `decide` | V-LEAN-45 | `whole-click/decide`<br>`whole-click/row-to-start` | `whole-click-test/fixture-decision`, Lean value<br>`whole-click-test/ordered-failures`, Lean refusal | built to the verified version; V-LEAN-64 pending |  |
| `ClickRecord` | V-LEAN-45 | `whole-click/complete` | `whole-click-test/fixture-clicks`, Lean value<br>`whole-click-test/edited-record-and-store`, record check | built |  |
| `complete` | V-LEAN-45 | `whole-click/complete` | `whole-click-test/fixture-clicks`, Lean value<br>`whole-click-test/errors-preserve-store`, law on fixtures | built to the verified version; V-LEAN-64 pending |  |
| `click` | V-LEAN-45 | `whole-click/click` | `whole-click-test/fixture-clicks`, Lean value | built | the build runs the fed version, `WholeClickDelivered.click` |
| `store'` | V-LEAN-45 | `whole-click/store'` | `whole-click-test/fixture-clicks`, Lean value | built | the build runs the fed version, `WholeClickDelivered.store'` |
| `Decision.kind` | V-LEAN-45 | `whole-click/kind` | `whole-click-test/others-and-verdict-independence`, law on fixtures | built to the verified version; V-LEAN-64 pending |  |
| `ClickRecord.kind` | V-LEAN-45 | `whole-click/kind` | `whole-click-test/others-and-verdict-independence`, law on fixtures | built |  |
| `exactly_one` (theorem) | V-LEAN-45 | `whole-click/check`<br>`whole-click/kind` | `whole-click-test/others-and-verdict-independence`, law on fixtures | built |  |
| `noMission` (theorem) | V-LEAN-45 | `whole-click/decide` | `whole-click-test/no-mission`, law on fixtures | built |  |
| `others_untouched` (theorem) | V-LEAN-45 | `whole-click/click` | `whole-click-test/others-and-verdict-independence`, law on fixtures | built |  |
| `chosen_is_layer1` (theorem) | V-LEAN-45 | `whole-click/decision-for-target` | `whole-click-test/fixture-decision`, law on fixtures | built to the verified version; V-LEAN-64 pending |  |
| `worked` (theorem) | V-LEAN-45 | `whole-click/check` | `whole-click-test/fixture-clicks`, record check<br>`whole-click-test/edited-record-and-store`, record check | built to the verified version; V-LEAN-64 pending |  |

### `WholeClickDelivered.lean`

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `mark` | V-LEAN-46 | `whole-click/mark` | `whole-click-test/saved-delivery-feed`, Lean value | built |  |
| `pending` | V-LEAN-59 | `whole-click/pending` | `whole-click-test/saved-delivery-feed`, Lean value | built |  |
| `feed` | V-LEAN-59 | `whole-click/feed` | `whole-click-test/saved-delivery-feed`, Lean value | built |  |
| `ready` | V-LEAN-46 | `whole-click/ready` | `whole-click-test/saved-delivery-feed`, Lean value | built |  |
| `click` | V-LEAN-46 | `whole-click/click` | `whole-click-test/fixture-clicks`, Lean value | built |  |
| `store'` | V-LEAN-46 | `whole-click/store'` | `whole-click-test/fixture-clicks`, Lean value | built |  |
| `feed_idem` (theorem) | V-LEAN-46 | `whole-click/feed` | `whole-click-test/saved-delivery-feed`, law on fixtures | built |  |
| `feed_keeps` (theorem) | V-LEAN-46 | `whole-click/feed` | `whole-click-test/saved-delivery-feed`, law on fixtures | built |  |
| `feed_none` (theorem) | V-LEAN-46 | `whole-click/feed` | `whole-click-test/saved-delivery-feed`, law on fixtures | built |  |
| `feed_only_delivered` (theorem) | V-LEAN-59 | `whole-click/feed` | `whole-click-test/saved-delivery-feed`, law on fixtures | built |  |
| `delivered_never_chosen` (theorem) | V-LEAN-46 | `whole-click/click` | `whole-click-test/delivered-never-chosen`, law on fixtures | built |  |
| `available` (theorem) | V-LEAN-46 | `whole-click/feed` | `whole-click-test/released-need`, law on fixtures | built |  |

### `WholeClickUnnamed.lean`

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `entry` | V-LEAN-47 | `mission-menu/entry` | `mission-menu-test/unnamed-dispositions`, hand-worked value<br>`mission-menu-test/unnamed-need`, law on fixtures | built | replaces unit 12 for a mission that names no benefit |
| `dispose` | V-LEAN-47 | `mission-menu/dispose` | `whole-click-test/fixture-decision`, Lean value<br>`mission-menu-test/unnamed-dispositions`, hand-worked value | built |  |
| `menu` | V-LEAN-59 | `mission-choice/menu-inputs`<br>`mission-menu/build` | `mission-classes-test/unnamed-prior`, Lean value | built |  |
| `priority` | V-LEAN-47 | `mission-choice/priority?`<br>`mission-classes/eligible-classes` | `mission-classes-test/priority-and-ordinary`, hand-worked value | built |  |
| `habit` | V-LEAN-47 | `mission-choice/weight`<br>`mission-classes/weights` | `mission-classes-test/mixed-and-lone`, Lean value | built |  |
| `weights` | V-LEAN-47 | `mission-classes/weights`<br>`mission-choice/trial-inputs` | `mission-classes-test/mixed-and-lone`, Lean value<br>`whole-click-test/mixed-record-check`, record check | built |  |
| `named` | V-LEAN-47 | `mission-choice/named?` | `mission-classes-test/unnamed-prior`, hand-worked value | built |  |
| `outcome` | V-LEAN-47 | `mission-classes/run` | `mission-classes-test/mixed-and-lone`, Lean value<br>`whole-click-test/original-budget`, Lean refusal | built |  |
| `comparison` | V-LEAN-47 | `mission-expanded-record/check` | `whole-click-test/fixture-decision`, Lean value<br>`whole-click-test/mixed-record-check`, record check | built |  |
| `alternative` | V-LEAN-59 | `mission-expanded-record/alternative` | `whole-click-test/fixture-decision`, Lean value | built |  |
| `explain` | V-LEAN-47 | `mission-expanded-record/live-run` | `whole-click-test/fixture-decision`, Lean value<br>`whole-click-test/mixed-record-check`, record check | built |  |
| `run` | V-LEAN-47 | `mission-run-record/run` | `whole-click-test/fixture-click3`, Lean value | built |  |
| `lookup` | V-LEAN-47 | `whole-click/lookup` | `whole-click-test/fixture-click3`, Lean value | built |  |
| `hand` | V-LEAN-47 | `whole-click/row-to-start` | `whole-click-test/fixture-click3`, Lean value<br>`whole-click-test/ordered-failures`, Lean refusal | built to the verified version; V-LEAN-64 pending |  |
| `decide` | V-LEAN-47 | `whole-click/decide` | `whole-click-test/fixture-click3`, Lean value | built |  |
| `click` | V-LEAN-47 | `whole-click/click` | `whole-click-test/fixture-clicks`, Lean value<br>`whole-click-test/fixture-click3`, Lean value | built |  |
| `store'` | V-LEAN-47 | `whole-click/store'` | `whole-click-test/fixture-clicks`, Lean value | built |  |
| `unnamedCandidate` (theorem) | V-LEAN-47 | `mission-menu/entry` | `mission-menu-test/unnamed-dispositions`, law on fixtures | built |  |
| `prior` (theorem) | V-LEAN-59 | `mission-choice/menu-inputs` | `mission-classes-test/unnamed-prior`, law on fixtures | built |  |
| `sameTarget` (theorem) | V-LEAN-47 | `mission-choice/named?` | `mission-classes-test/shared-key`, law on fixtures | built |  |
| `ordinary` (theorem) | V-LEAN-47 | `mission-classes/weights`<br>`mission-classes/run` | `mission-classes-test/priority-and-ordinary`, law on fixtures | built |  |
| `unnamed_scores_lower` (theorem) | V-LEAN-47 | `mission-classes/weights`<br>`mission-classes/run` | `mission-classes-test/priority-and-ordinary`, law on fixtures | built |  |
| `namedWins` (theorem) | V-LEAN-47 | `mission-classes/weights`<br>`mission-classes/run` | `mission-classes-test/priority-and-ordinary`, law on fixtures | built |  |
| `unnamedWins` (theorem) | V-LEAN-47 | `mission-classes/weights`<br>`mission-classes/run` | `mission-classes-test/priority-and-ordinary`, law on fixtures | built |  |
| `noUnnamed` (theorem) | V-LEAN-47 | `mission-classes/weights`<br>`mission-classes/run` | `mission-classes-test/priority-and-ordinary`, law on fixtures | built |  |
| `firstAction` (theorem) | V-LEAN-47 | `whole-click/decide` | `whole-click-test/fixture-click3`, law on fixtures | built to the verified version; V-LEAN-64 pending |  |
| `named_field` (theorem) | V-LEAN-47 | `whole-click/click`<br>`mission-classes/run` | `whole-click-test/named-field`, hand-worked value<br>`mission-classes-test/named-field`, hand-worked value | built | compared with the build before unnamed missions entered, not with a Lean value |

### `WholeClickEvidence.lean`

| Lean | Verified by | Clojure | Test | State | Note |
|---|---|---|---|---|---|
| `refusedTyping` (theorem) | V-LEAN-59 | `whole-click/feed` | `whole-click-test/refused-typing-failed-fill-and-partial-fill`, law on fixtures | built to the verified version; V-LEAN-64 pending |  |
| `failedFill` (theorem) | V-LEAN-59 | `whole-click/feed` | `whole-click-test/refused-typing-failed-fill-and-partial-fill`, law on fixtures | built to the verified version; V-LEAN-64 pending |  |
| `partialFill` (theorem) | V-LEAN-59 | `whole-click/feed` | `whole-click-test/refused-typing-failed-fill-and-partial-fill`, law on fixtures | built to the verified version; V-LEAN-64 pending |  |
| `operatorAnswer` (theorem) | V-LEAN-59 | `whole-click/feed` | `whole-click-test/refused-typing-failed-fill-and-partial-fill`, law on fixtures | built |  |
| `dated` (theorem) | V-LEAN-59 | `mission-run-record/reports` | `whole-click-test/dated-and-undated`, law on fixtures | built |  |
| `undated` (theorem) | V-LEAN-59 | `mission-run-record/reports` | `whole-click-test/dated-and-undated`, law on fixtures | built |  |

## 2. Layers 2 and 3 on a mission

claude-78's rows go here, in the same six columns.

## 3. Saved states on disk, seats, step record, entry

claude-79's rows go here, in the same six columns.
