# The kinds of outcome taken up: levels, observer, producer, and what one record holds

Written 2026-12-13 (claude-15) for diagram queue DQ14, criteria 6 and 9
(`wm-defproject.clj`). It follows `outcome-kinds-inventory.md`, section 5, for the seven
kinds taken up: the three the code or a record already has, and the four candidates Joe
accepted ("Those candidate kinds are good"). The formal side is in Lean
(`mathlib4 DarkTower/AIF`: `Modalities`, `AddKind`, `AddKindInformation`, `Received`,
`CascadeBuild`); nothing here is Lean.

**What is read and what is proposed.** For the first three kinds the levels are read from
`src/futon2/aif/outcome_modalities.clj` and from one run record. For the last four the
levels, the observer and the producer are **my proposals, for Joe to correct**: no code
or record has them as outcomes.

Three conventions from the specification apply to every kind:

- **could not say** is a level of the kind with its own row in the likelihood: the kind
  was asked and gave no answer (`Received.couldNotSay`).
- **none due** is a level predicted with probability 1 at a step where the kind is not
  asked (`CascadeBuild`, the `none` level).
- **nothing received** is not a level: the kind was due and nothing arrived; the step adds
  no count (`Received.nothing`).

The code today has one null row per kind (`:not-observed`, `:not-yet-evaluated`) that
serves for the first two. It has no "could not say" for a finished run
(`dq5-trace-previous-run-outcome.md`).

## 1. The seven kinds

| kind | levels | observed by | producer in a run | can a policy change it? |
|---|---|---|---|---|
| completion | completed, stopped, could not say; none due while the run is open (the code's `:not-yet-evaluated`) | the level that chooses the task, once per click, at the step after the run it set up ends | the run's terminal receipt (`:terminal-receipt :outcome`), classified at closing | yes: which task is chosen, and how it is carried out |
| relevance to the operator's focus | focused, related, unrelated, could not say; none due when the run did not complete (the code's `:not-observed`) | the level that chooses the task, same step | the closing classification (`:run-ending-classification :class`) against `:focus` | yes: which task is chosen |
| unblocking | none, one, several, could not say | the level that chooses the task, same step | **no producer found**: the record holds a prediction over it and no observed count | yes in the prediction; unobserved, so it cannot be learned |
| opening (proposed) | nothing opened, opened (a goal, hole or mission was minted), opened and taken up later, could not say | the level that chooses the task; "taken up later" can only be known at a later click, so it is a second observation of the same kind about an earlier click | a count of what the click minted; whether a later click selected it | yes: carrying out a task can mint; a task choice can favour tasks that tend to |
| exteriority (proposed) | closed something outside the stack, fed the stack, neither, could not say | the level that chooses the task | the repository and workstream of the commit that landed | yes: which task is chosen |
| declared or recovered (proposed) | declared as made, recovered afterwards, neither, could not say | the level that carries the task out, at the step a structure is recorded | the observation labels: written at the time, or skipped and filled by a later pass | yes: the carrying-out policy decides whether to declare |
| sovereignty (proposed) | proceeded without the operator, asked the operator, stopped the line, could not say | the level that chooses the task | whether the click raised an ask to the operator or a stop-the-line | yes: both levels |

Also a kind in the specification, not in this list: the three kinds the level that builds a
cascade observes (the reader's verdict on fit, the result of a run on a real case, a
reviewer's verdict; `CascadeBuild`). They belong to that level.

## 2. Each kind against one record

Record: `data/wm-runs/tick-run-record-2026-11-07-ebafc353-4705-4166-bc0a-df99c6f5910d.edn`
(click `wm-click-27369492`, target `T-arxana-direct-reads`, read 2026-12-13). One record;
"does not hold it" means I did not find it among the 61 top-level keys I listed and the
sub-keys I opened, which are named below.

| kind | in this record |
|---|---|
| completion | **there**: `:terminal-receipt :outcome :grounded-progress`; `:run-output :summary :outcome` the same. Level: completed |
| relevance | **there**: `:run-ending-classification :class :unrelated`, `:facet {:class :useful-elsewhere, :ending-class :unrelated}`; `:outer/selection :focus #{"APM" "patterns"}`. Level: unrelated |
| unblocking | **predicted only**: `:outer/selection :prediction :outcomes` is over 15 pairs including the three counts. `:terminal-receipt` has no unblocking field (its keys: target-kind, click-id, action-kind, outcome, G, kind, commit, target, reviewer). The record does not hold an observed level |
| opening | **the record does not hold it** as an outcome. `:mission-hole-coverage` counts holes retained and projected (1,613 retained) for the whole field, not what this click minted. `:pattern-graph-diff` reports `:uses 0 :links 0` |
| exteriority | **derivable, not recorded as a level**: `:grounded-commit {:repo ".../futon4"}` gives the repository; no workstream label is stored with it |
| declared or recovered | **there as counts**: `:observation-labels` has written 20, skipped 40, dropped 12 (reason `:check-refused`). Not reduced to a level |
| sovereignty | **there in part**: `:interpretation-ask {:status :not-applicable, :reason :selection-complete-no-ask-required}` (no ask was raised); `:open-stop-lines` counts 231 open stop lines across the field, which is not about this click. Level, read by me: proceeded without the operator |

So of seven kinds, this record holds an observed value for two (completion, relevance),
counts from which a level could be read for two (declared or recovered, sovereignty), the
raw datum for one (exteriority), a prediction without an observation for one (unblocking),
and nothing for one (opening).

## 3. Whether the likelihood precision is per kind or per state (criterion 7)

The Lean has a precision for each kind and state, and the tied case of one per kind
(`PrecisionLearning`: `Modal.precisionRateKind`, `exists_kindSettled`). **Proposed for the
War Machine: one per kind.** The reason is the data: one click gives one observation per
kind, so a precision per kind and state would be estimated from very few observations per
cell. This is a proposal; the choice is Joe's.

## Not done

- One record. No record after 2026-12-04 was read.
- The levels of the four proposed kinds are not checked against any data; "taken up later"
  for opening needs two clicks and no pair was read.
- No preference over the levels is proposed here. Per `Modalities`, preferences per kind
  multiply; what the machine should prefer in each kind is Joe's to say.
- Whether the candidates of section 2 of the inventory (wants, review, grounding, pattern
  use, cost, the operator's next turn) and the April channels are taken up was not said and
  is not assumed.
