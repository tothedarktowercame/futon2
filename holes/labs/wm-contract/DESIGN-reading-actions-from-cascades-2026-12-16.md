# Reading actions from a cascade — design pause

Status: design-only; canonical action wiring paused.  Authority remains Lean
`e9f9aa0990` and the O7 ruling.  This note does not promote OpenSpiel, MCTS or
AlphaZero into the WM specification.

## Why the pause is necessary

The action-unit carrier now has a correct *type*: no-op, singleton occurrence,
or coherent sub-cascade selected from the fitted cascade.  It does not yet
have an adequate reader.  Enumerating every subset would be exponential and
would confuse set membership with semantic coherence.  Always taking the
complete enabled frontier is also wrong: the existing SET/FLIP worked example
has two initially enabled patterns whose shared write scope makes their order
change the result.

The missing object is therefore a **cascade reader**:

```
(situation, selected fitted cascade, observations, history)
    -> finite proposed enactable units + receipts
```

It proposes; the action trial remains the selector.

## Useful precedent

Proof planning separates a high-level *method* from its object-level tactic.
A method states preconditions and expected effects; planning composes methods,
execution applies the tactic to the current proof state, and a critic uses a
failed precondition or partial success to patch the plan.  That is close to a
double-square: IF/HOWEVER are applicability conditions, THEN is the predicted
effect, and BECAUSE records why the move belongs in this plan.

OpenSpiel supplies the next, narrower precedent.  A `State` supplies
`LegalActions`; an evaluator supplies a prior over those legal actions and a
value; MCTS searches; one action is applied; then the resulting state supplies
a new legal-action set.  The local OpenSpiel 2.0.2 installation reproduces
that boundary on tic-tac-toe: 9 legal actions initially, 8 after applying one,
with the action recorded in state history.  OpenSpiel cannot decide which WM
sub-cascades are semantically coherent; it can search once the reader exposes
them as legal actions.

Primary references:

- OpenSpiel AlphaZero overview and explicit reimplementation caveat:
  <https://github.com/google-deepmind/open_spiel/blob/master/docs/alpha_zero.md>
- OpenSpiel `State::LegalActions` contract:
  <https://github.com/google-deepmind/open_spiel/blob/master/open_spiel/spiel.h>
- OpenSpiel MCTS evaluator (`prior` over legal actions, `evaluate` a state):
  <https://github.com/google-deepmind/open_spiel/blob/master/open_spiel/python/algorithms/mcts.py>
- Bundy proof-planning lineage: methods encode tactic preconditions/effects;
  critics repair failed high-level plans.  Local entry point:
  `docs/futonzero-alphazero.md`; repository examples are cited below.

## A non-enumerative reader contract

At an observation boundary, construct proposals from four sources only:

1. **No-op:** always one explicit empty unit.
2. **Enabled singletons:** one proposal per enabled occurrence.
3. **Witnessed co-application:** the complete enabled group, or a named
   sub-cascade, only when it carries a structural witness that its members can
   enact together.  A witness may be a declared co-application group, pairwise
   non-interference/commutation evidence, or an already reviewed exemplar.
4. **Search suggestion:** a learned/search procedure may nominate another
   sub-cascade, but the same membership, suppliedness, enabledness and
   coherence checker must admit it.  Search does not mint legality.

Every proposal records its member occurrences, source, applicable IF/HOWEVER
facts, predicted THEN facts, coherence witness, and provenance digest.  The
reader does not attach G, choose a winner or dispatch anything.

This makes the current bounded Clojure roster a bootstrap, not the final
reader: its complete-frontier candidate must remain unavailable unless it has
a coherence witness.

## Worked examples to build before canonical wiring

### E1 — chain: one forced next method

```
observe -> fill -> minimise
```

Initially only `observe` is enabled.  Proposals are `[]` and `[observe]`.
After enactment the machine observes again; if the expected evidence arrived,
`fill` becomes enabled.  This is the proof-plan case where one method's effect
establishes the next method's precondition.

Expected reading: singleton, re-observe, singleton, re-observe, singleton.

### E2 — diamond: genuine co-application

```
             fill
observe  <          >  minimise
             injury
```

After `observe`, `fill` and `injury` are both enabled and unordered.  If their
effects are independently witnessed as compatible, the reader may propose
`[fill]`, `[injury]`, and `[fill injury]`.  The action trial decides among
these; selecting `[fill injury]` enacts both together.  `minimise` is not a
candidate until the next observation establishes its inputs.

The repository's measured diamond report already predicts this frontier:
`REPORT-diamond-four-numbers-2026-10-05.md`.

### E3 — SET/FLIP: enabled does not imply coherent

SET and FLIP are initially enabled, overlap in write scope, and produce
different results in different orders.  The reader proposes `[SET]` and
`[FLIP]`, but not `[SET FLIP]` without a conflict-resolution/ordering witness.
This is the counterexample to “the complete frontier is automatically one
action.”  The numerical worked example is
`runs/cascade-worked-example-2026-09-15/WORKED-NUMBERS.md`.

### E4 — critic and repair

A proposed unit's IF matches but its HOWEVER check fails, or its predicted THEN
is not observed.  The unit is not silently retried.  The discrepancy becomes
an observation: update B/evidence, invoke an external critic/incident path,
and reconstruct proposals from the new situation.  This preserves the current
ban on autonomous self-heal while retaining the proof-planning critic shape.

## Re-observation ruling proposed by the examples

Apply one selected coherent unit, then observe again.  A multi-unit policy is
a contingent proof plan, not an irrevocable dispatch list.  Its later units
remain predictions about what should become legal; they are reconsidered from
the new state.  This is exactly the chess-board analogy: search may evaluate a
line, but only one move is made before the board is read again.

This proposal still needs an explicit WM ruling before Lean/Hazel closure.

## Bounded OpenSpiel spike (after E1–E4)

Do not begin with neural training.  Implement a small deterministic
single-agent OpenSpiel game whose state is `(observed particulars, completed
occurrences)`, whose legal actions are the reader's witnessed units, and whose
transition applies the unit's declared effects.  Compare three selectors over
the same fixtures:

1. exact one-step action trial;
2. ordinary MCTS with a transparent hand evaluator;
3. packaged AlphaZero evaluator only after the first two reproduce the known
   readings.

Required falsifiers:

- SET/FLIP is never exposed as an unwitnessed joint legal action;
- a member outside the selected cascade is never legal;
- `minimise` is unavailable before the diamond join conditions hold;
- changing the post-action observation changes the next legal-action set;
- MCTS/AlphaZero output is rejected if it names an action absent from the
  reader receipt;
- search logs and trajectories are evidence, not proof of alignment.

Success is not “AlphaZero runs.”  Success is that the reader reproduces E1–E4,
the searcher cannot escape its legal-action boundary, and at least one example
shows multi-step evaluation choosing a different first unit from a greedy
one-step value for an intelligible reason.

## Remaining design decisions

1. Which evidence is sufficient to witness co-application: declared grouping,
   non-interference, commutation, reviewed exemplar, or a typed disjunction?
2. Whether the reader proposes all witnessed groups or applies a separate
   bounded proposal budget.
3. Whether the action trial selects deterministically or samples at nonzero
   policy temperature in live operation.
4. Confirmation of the proposed re-observe-after-each-unit rule.

Until E1–E4 and these decisions are reviewed, canonical action dispatch stays
red.  The rest of the six-stage closure plan is unchanged.
