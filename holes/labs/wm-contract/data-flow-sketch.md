# War Machine data flow: first sketch

Started 2026-12-13 at Joe's direction: a map of what is sent from node to node, as distinct
from the checks on handoffs. This first pass is an inventory of what one finished click
recorded. It is a sketch: the record is from November, and none of the work of the week of
7 December has been run or written in Clojure.

Read from: `futon2/data/wm-runs/tick-run-record-2026-11-07-ebafc353-4705-4166-bc0a-df99c6f5910d.edn`
(7.7 MB, 62 top-level keys, no failure, ended `:grounded-progress`; click
`wm-click-27369492`, target `T-arxana-direct-reads`). Every value below is copied from that
record. Nothing here was read from code.

## 1. The task choice (outer selection), `:outer/selection`, 1.4 MB

| what | where in the record | shape, with the values in this record |
|---|---|---|
| the field of work | `:field-facts` (976 KB), `:outer-field/admitted`, `:outer-field/excluded` | 350 items admitted, 174 excluded each with a reason |
| a rating of every item | `:per-task-rating` | 350 rows: target, G, rank, terms, a prediction digest |
| the candidate cascades | `:cascades`, `:cascade-picks`, `:cascade-scores` | 4 cascades, each with its pick, patterns, terms, prediction |
| the classes compared | `:classes` | 3 classes; candidates with the same prediction are one class |
| **state belief** | `:prediction :q` | two states: `{:doable 0.9907, :blocked 0.0093}` |
| **predicted outcome** | `:prediction :outcomes` | a distribution over 15 pairs: (not-yet-evaluated, stop-the-line, related, unrelated, focused) x (none, one, several) |
| **G and its terms** | `:classes [i] :G`, `:terms` | e.g. G 2.437 = risk 1.885 + ambiguity 0.557 - novelty 0.005 |
| stopping as an option | `:abstention` | G 11.251 = risk 1.251 + a fixed 10 nats read from a file |
| the choice | `:why :decision`, `:chosen-class`, `:cascade-id` | chose `T-arxana-direct-reads`, G 0.895, against stopping 11.251 and 2 other classes |
| the previous click | `:previous` | run id, pick, outcome `:changed`, the selection record's path and hash |
| learning at this level | `:outer/learning` | a status and a reason only |
| operator focus | `:focus` | `#{"APM" "patterns"}` |

Two things to note for the specification question that was put on hold. The predicted
outcome already has **two kinds** (how the result relates to the focus, and how many things
it unblocks), recorded as one distribution over pairs. And the state has two values.

## 2. The policy choice within the task, `:decision`, 3.4 MB

| what | where | shape, with values |
|---|---|---|
| candidate policies | `:selection-certificate :candidates`, `:policies` | 1 candidate in this run (so nothing was compared) |
| G per policy | `candidates[0] :g`, `:g-term-decomposition`, `:preference-receipts` | g 1.931; class-emission risk 0.263 |
| F per policy | `candidates[0] :computed-f`, `:f`, `:f-status` | computed 0.135 from the reading's fit, but `:f nil`, `:f-status :not-applicable`, reason `:certified-zero-history` |
| habit | `candidates[0] :habit` | 1.0, source `:enactment-fold` |
| precision | `:selection-certificate :precision-row`, `:valence-carry` | beta prior 1.25, posterior 1.25, 16 iterations, carried from the run before |
| preference | `:selection-certificate :preference` | a named function, `cascade-shape-g/progress-preference`; `:live-c :observation-only` |
| novelty of parameters | `:selection-certificate :parameter-novelty` | 1 entry: terms, an observation model, an expected KL |
| the model used to predict | `:selection-certificate :pattern-prediction-input` | q0, horizon, want, a transition kernel, an observation model |
| what was proposed | `:selection-certificate :proposal-supply` (678 KB) | proposals, declines, files |
| the chosen policy | `:chosen` | target, policy id, precedence (1 entry) |
| retired inputs | `:selection-certificate :retired-diagnostics` | token belief, joint q0, measured A and eight more, each marked retired |

## 3. Carrying it out

| what | where | shape, with values |
|---|---|---|
| reading the target | `:selected-target-reading` | the ticket's path and hashes; reader seat `wm-author`, model named; one format correction allowed |
| who took part | `:participants :roles` | author, reviewer, repair reviewer, issuing caller |
| the author's answer | `:answer-delivery` | a reviewed patch: namespace, var, commit; a list of (pattern, index) pairs answered |
| what was built | `:run-output :summary` | one sentence built, want coverage "1/5", `:matches-intent? true` |
| the result | `:terminal-receipt`, `:grounded-commit` | outcome `:grounded-progress`, commit sha and repo, reviewer id, and a copy of G (80 KB) |
| time per phase | `:registered-run/timing` | about 25 phases; the longest are waiting on the reading (153 s) and on authoring the occurrence squares (114 s) |
| tokens | `:registered-run/model-usage` | input, output, total per job |

## 4. What goes back

| what | where | shape, with values |
|---|---|---|
| wants met | `:cascade-feedback :mission-state` | 5 wants selected; reached, progressed, blocked all empty; status `:refused`, reason `:selected-want-census-mismatch` |
| patterns used | `:cascade-feedback :patterns` | selected, applications, reinforcement: all empty |
| valence | `:valence-carry` | q before and after both `{:pos 0.5 :neg 0.5}`; charge 0.0; `:gamma-applied false` |
| habit | `:habit-reinforcement`, `:selection-event` | `:legacy-habit-store-retired`; reinforcement `:none`, reason `:selection-is-not-outcome` |
| accumulated state | `:decision :accumulation` | a state hash, the previous tick's id, one entity |
| observation labels | `:observation-labels` | counts of labels written, skipped, dropped |

In this record the run made real progress, and none of the four things that should carry
that back changed: wants were refused on a census mismatch, patterns are empty, valence did
not move, habit was not reinforced.

## 5. Bulk that is not flow

`:run-ending-classification` (2.4 MB) is a projection of the record made at closing.
`:runner/source`, `:execution-cohort`, `:registered-run/chronology`, the many digests and
the `:q6` and `:repair-*` groups say which code and data the run used and what was open.
They identify the run; they are not quantities passed between parts of the model.

## Not done

- Nothing is yet matched to the 53 wires of the squares drawing.
- Producers and consumers are not named: this says what was recorded, not which function
  wrote it or which reads it.
- One record only. The task choice in the current code is to be read from the
  2026-12-04 record, which stopped in selection.
