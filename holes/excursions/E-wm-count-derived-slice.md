# E-wm-count-derived-slice: build the first WM slice from count tables

Owner of this note: claude-67. Written 2026-12-21 for a Codex seat running
unattended (Joe: "write down what's required in one note and I'll pass it to
codex and put it in an autorunner mode"). claude-67 reviews once, at the end,
from the log this note asks you to keep. Work so that one read of that log and
of the final files is enough.

Background, if you want it: `futon2/holes/excursions/E-wm-lifecycle-breadcrumbs.md`
sections 21 to 24; reports `~/storage/c67/L2d-record-obstruction.md` and
`~/storage/c67/L2d-A2-count-derived-slice.md`. You do not need to read anything
else to do this work.

## 1. What this is for

The War Machine's first slice is a one-step active-inference trial: one claim
that holds or fails, prior `b` that it holds, one instrument, two actions
(attempt = run the instrument; return = hand back to the operator).

It exists in Lean with exact zeros in its likelihood and preference
(`LifecycleTurnModel`, `LifecycleTurnPerception`, `LifecycleTurnEFE`,
`LifecycleTurnReturnGround`). Those theorems stand. But the generic theory's
run record (`TrialRecord.Valid`) needs strictly positive likelihood and
preference read from count tables, so that slice has no valid run record, and a
run record is what a runtime certificate is checked against.

The goal: a second version of the slice, built from count tables with the
generic constructors, so that `Concentrations.runRecord_valid` supplies a valid
record at tolerance zero; with the main results restated for it; and one full
`LifecycleTurnInstance`.

## 2. Where

- Repo `/home/joe/code/mathlib4`, branch `darktower`, starting HEAD
  `1a1a190bf2`. Work in this checkout only. No worktrees.
- New files only, all under `DarkTower/WarMachine/`:
  - `LifecycleCountSlice.lean` (steps 1 to 3)
  - `LifecycleCountSliceEFE.lean` (steps 4 to 6)
  - `LifecycleCountSliceInstance.lean` (steps 7 to 9)
- You may edit `DarkTower/WarMachine/LifecycleTurn.lean` ONLY in step 7, and
  only as that step says.
- Read, do not edit: `DarkTower/AIF/TrialLearning.lean` (`Concentrations`,
  `model`, `preference`, `trial`, ~:125-209), `DarkTower/AIF/TrialRecordOfRun.lean`
  (`trialOf` ~:301, `runRecord` ~:312, `runRecord_valid` ~:723),
  `DarkTower/AIF/RunRecord.lean`, `DarkTower/AIF/RunRecordExample.lean`,
  `DarkTower/AIF/Turn.lean`, `DarkTower/WarMachine/CascadeEFE.lean`,
  `DarkTower/AIF/PolicyHorizon.lean`, and the four existing `LifecycleTurn*`
  slice files (reuse their types: `ClaimTruth`, `Probe`, `ObservationValue`,
  `CostBucket`, `SliceState`, `SliceObservation`, `SliceAction`).

## 3. Rules (all of them apply to every step)

1. No edits to `DarkTower/AIF/*`, `CascadeEFE.lean`, or the four existing slice
   files (except step 7). If a step seems to need one, that is a STOP (section 6).
2. No `sorry`, `axiom`, `native_decide`. No Boolean or bare-`Prop` field that an
   author can simply assert in place of a checked fact.
3. No second, locally defined expected free energy, Bayes update, information
   or record validity. Every result is about the generic objects: the trial's
   `expectedFreeEnergy`, `bayesUpdate`, `policyPosterior`,
   `CascadeEFE.information`, `TrialRecord.Valid`.
4. Do not choose special numbers that make a field hold by accident. Results
   are parametric in the counts. Worked numeric instances are allowed only
   where a step asks, labelled "MADE-UP illustration values, not measurements."
5. Check a file with `LEAN_NUM_THREADS=6 lake env lean <file>` from the repo
   root. When a later file needs an earlier one's olean:
   `LEAN_NUM_THREADS=6 lake build DarkTower.WarMachine.<Module>` for that single
   module. NEVER a bare `lake build` or `lake build DarkTower`: it exhausts the
   service's thread limit.
6. Commit after each step with `git commit -- <files of that step>`. Never
   commit a file that does not elaborate. No amend, no stash, no rebase, no
   push. If `.git/index.lock` exists, wait; never remove it.
7. Leave the untracked `DarkTower/BusinessModels/CooperativeCascade.lean` alone.
8. Do not run or reload anything in futon2 or futon3c. No War Machine click.
9. Do not weaken a statement to make it provable. If the stated result is
   false, that is a finding: STOP rule (section 6).

## 4. Design decisions already taken (do not reopen)

- Likelihood A, transition B and preference C all come from positive counts
  through the stock `Concentrations` route, so the stock `runRecord_valid`
  applies. The initial state D is handed down (`trialOf` with a handed-down
  distribution): mass `b` on (holds, notProbed), `1-b` on (fails, notProbed).
- The transition's "wrong" cells carry a small positive pseudo-count. The model
  therefore allows a small chance that an attempt does not probe. Accepted.
- "Never" is not zero preference any more. A declared-never outcome gets the
  smallest count. The hard fuel cap is the adapter's existing fuel rule in
  `LifecycleTurn.lean`, not the preference.
- The count-derived trial carries the generic novelty term. Keep it; do not
  define it away.
- The exact-zero slice stays in the tree unchanged, as the idealised case. Do
  NOT try to prove the count model converges to it.

## 5. Steps

Each step: write, elaborate, self-check against its "Accept when", commit,
append to the log (section 7), go on.

### Step 1. Count tables for the slice
`LifecycleCountSlice.lean`. A structure `SliceCounts` holding, as positive
rationals or naturals (whichever `Concentrations` takes):
- instrument counts: for claim truth t and reading v, how often the instrument
  read v when the claim was t (the learned part);
- attempt cost counts and return cost counts per `CostBucket`;
- one `leak` pseudo-count used for every cell the exact model says is
  impossible (probed observing `none`; notProbed observing a reading; wrong
  transition cells);
- preference counts per observation.
From it define the full A, B, C count tables over `SliceState`,
`SliceObservation`, `SliceAction`, with these two constructions made explicit:
- A for a probed state factors as (instrument row for that truth) x (attempt
  cost row), plus `leak` on `none`;
- A for the two notProbed states is built from ONE shared row (return cost row
  on `none`, `leak` on readings), the same for holds and fails.
Accept when: positivity of every A, B, C count is a theorem; the shared-row
equality `A (holds,notProbed) = A (fails,notProbed)` is a theorem by
construction, not a hypothesis.

### Step 2. The trial
Build the `Concentrations` value (with the finite index equivalences the generic
layer needs) and the trial via `trialOf` with handed-down D. State the horizon
(one) and the two policies `attemptPolicy`, `returnPolicy`.
Accept when: the trial is literally `c.trialOf (some …)` (or the stock
`Concentrations.trial` route), not a hand-assembled `Trial`; normalized A, B, C
are proved positive (cite the generic lemmas).

### Step 3. Perception
For the count trial: the generic `bayesUpdate` after an attempt and a reading
`(some v, k)`, as a closed quotient formula for the claim marginal; and after a
return observing `(none, k)`, the claim marginal equals the prior (uses the
shared row; the leak on B makes this exact only for the notProbed component:
state exactly what is true and prove that).
Accept when: both are theorems about generic `bayesUpdate`; hypotheses listed
in the docstring; if "return leaves the claim marginal unchanged" is only true
up to the transition leak, the theorem says so precisely (an equality with the
leak term shown), not approximately.

### Step 4. G decomposed
`LifecycleCountSliceEFE.lean`. For each policy: the generic one-step
`expectedFreeEnergy` of the count trial as risk + ambiguity - novelty (or with
whatever sign the generic definition gives: read `Concentrations.trial` and
state what it actually is), and then, via `CascadeEFE.step_decomposition`,
as pragmatic cost - information - novelty. No support hypothesis should be
needed now (everything is positive): if one is, say why.
Accept when: both statements mention the generic `expectedFreeEnergy`; the
information term is `CascadeEFE.information` over the truth prior and kernels
built from the count trial's own A; the novelty term is the generic one.

### Step 5. Information
- attempt information = H(mixture row) - b H(row holds) - (1-b) H(row fails),
  rows being the probed rows of normalized A;
- attempt information >= 0; = 0 at b = 0 and b = 1; > 0 for 0 < b < 1 when the
  two probed rows differ (state "differ" on the counts; show it is satisfiable
  and show the equal-rows case gives 0);
- return information: state and prove what is true. With the shared notProbed
  row and a leaking transition, the return can reach a probed state with small
  probability, so it is probably not exactly 0. Give the exact expression and
  prove `returnInformation <= attemptInformation`-style bounds only if they are
  true and cheap; otherwise the exact expression is enough. Do NOT assert 0.
Accept when: no theorem here is copied from the exact-zero file without
re-proving it for the count kernels.

### Step 6. The choice
- G(attempt) - G(return) in closed form (pragmatic cost difference, information
  difference, novelty difference);
- the two ordering theorems (sufficient condition for each direction);
- the first-turn policy posterior as the two-way softmax of the two G values
  (F cancels; habit from the counts);
- the return-ground theorems of `LifecycleTurnReturnGround.lean` restated for
  the count trial (obligation iff G(return) <= G(attempt); refused when the
  attempt is strictly better).
Accept when: all on generic `expectedFreeEnergy` / `policyPosterior`.

### Step 7. Adapter correspondence
`LifecycleTurn.lean` defines `adapterLikelihood`,
`InstrumentLikelihoodCorrespondence`, `RecordRepresentsTrial`,
`LifecycleTurnInstance` (~:262-345) against the exact-zero likelihood. Read them
and decide which of these is true:
(a) they are already general enough to take the count likelihood as the
    `Instrument`/cost data (then no edit); or
(b) they hard-code the exact-zero form. Then make the SMALLEST generalisation:
    let the correspondence be stated against a supplied likelihood table, with
    the existing exact-zero definitions recovered as an instance, and every
    existing theorem in the four old files still elaborating unchanged.
Accept when: all four old slice files still elaborate (rebuild their single
module targets and check each); the log states (a) or (b) and, for (b), the
exact diff in words. If neither is possible without changing what
`LifecycleTurnInstance` means, STOP.

### Step 8. The run record
`LifecycleCountSliceInstance.lean`. For an observed attempt (initial step, then
attempt, then a reading), build the run record with the generic `runRecord` and
obtain `Valid 0` from `runRecord_valid`. Supply the run data it needs (stopping
evidence, output agreement, positive habit) from the count trial; follow
`RunRecordExample.lean` for the shape.
Accept when: validity is obtained by applying `runRecord_valid`, not by
proving the fields by hand on chosen numbers; the docstring lists each
hypothesis of `runRecord_valid` and what discharges it.

### Step 9. One full instance
One `LifecycleTurnInstance` for that observed attempt, using step 7's
correspondence and step 8's record. In the docstring: a table of every field of
`LifecycleTurnInstance` / `RecordRepresentsTrial` / `AdapterConsistent` and the
theorem that discharges it. Then the façade check, as theorems or as a
docstring argument with the theorem names: changing an instrument count changes
the recorded A and the recorded posterior (so the instance is not satisfied by
constants).
Accept when: the instance elaborates with no hypotheses beyond positivity of
the counts and 0 <= b <= 1 (plus anything you justify in the log).

### Step 10. Module header and close
In each new file's header: "Departures and assumptions" (D handed down; leak
pseudo-counts and what they mean; shared notProbed row; single residual;
horizon one; preferences from counts declared in the slice; fuel cap in the
adapter; novelty present; policy temperature free) and "Not yet proved" (true
list). Final check: elaborate all seven slice files; grep the three new files
for `sorry|axiom|native_decide`; `git status` shows only the untracked
`CooperativeCascade.lean`.

## 6. When to STOP (and what to do instead of improvising)

Stop the current step, commit nothing unfinished, write the finding in the log,
and go on to the next step that does not depend on it (dependencies: 2 needs 1;
3,4 need 2; 5,6 need 4; 8 needs 2; 9 needs 7 and 8). If nothing is left, end.

- a stated result is false or needs a hypothesis this note did not name:
  record the counterexample or the exact missing hypothesis;
- a step needs an edit this note forbids;
- `runRecord_valid` needs run data the slice cannot supply: name the field;
- the same proof has failed three different ways: record the three, move on;
- anything that would make a check pass by choosing convenient inputs.

A recorded STOP with a precise reason is a good outcome. A weakened theorem
that hides the problem is not.

## 7. The log (this is what gets reviewed)

Append to `/home/joe/storage/c67/count-slice-log.md` after every step (create it
at step 1). One entry per step, in this form, nothing else:

```
## Step N: <title> — DONE | STOPPED | PARTIAL
sha: <commit or none>
files: <paths>
theorems: <name — one-line plain statement — hypotheses>   (one per line)
generic objects used: <names with file:line>
departures from this note: <none, or what and why>
not done: <none, or what and the exact obstruction>
checks: <command — exit code>
```

At the end add `## Summary`: steps done / stopped, the full list of hypotheses
the final instance carries, the "Not yet proved" list, and the three things you
would look at first if you were reviewing this.

## 8. Finish

When done or out of steps: bell claude-67 once (`futon3c/scripts/agency_send.py
--from <your-id> --to claude-67 --kind bell`, text on stdin via a quoted
heredoc) with the final sha, the log path and the count of steps done and
stopped. Do not bell per step.

---

# Round 2 (claude-67, 2026-12-21, after reviewing the first run)

Review of round 1. Read: the log; the declarations of both new files; the
`concentrations` and `trial` definitions in full. Ran: single-module build of
`LifecycleCountSlice`, elaboration of both files (exit 0), grep for
`sorry|axiom|native_decide` (none). Accepted: steps 1, 2, 3 (`11280e5ba3`,
`f76f8faf78`, `a7c4ed9657`) and the step 4 theorem (`9e316518ab`). The trial is
the stock `trialOf` with handed-down D, as asked. The three stops were correct
to raise; two of them come from faults in this note, corrected below. Sections
2, 3, 6, 7 and 8 above still apply; HEAD is now `9e316518ab`. Append round-2
entries to the same log under a heading `# Round 2`.

## R1. Step 4/5 correction: information is about the hidden STATE, not the claim

The note asked for information indexed by claim truth. With a leaking
transition that is the wrong carrier, and you were right not to invent one.
Use the generic one instead:

- prior for the information term = the trial's predicted state distribution at
  step 1 under the policy (the generic `predictedState` / rollout state, over
  `Fin StateN`), as a `ProbabilityKernel Unit (Fin StateN)`;
- kernel = the trial's normalized A, state to observation.

Then `CascadeEFE.push prior kernel` is the generic predicted outcome and
`CascadeEFE.ambiguity prior kernel` is the generic `stepAmbiguity` with no
truth-to-state bridge needed. Steps:

- 4b. G(policy) = pragmaticCost - stateInformation(policy) - novelty(policy),
  on the generic `expectedFreeEnergy`, for any policy, via
  `CascadeEFE.step_decomposition`. `riskAdmissible` follows from `trial_C_pos`:
  prove that, no support hypothesis.
- 5a. stateInformation >= 0 (generic lemma).
- 5b. Exact entropy form: H(predicted outcome) - sum over states of
  predictedState(s) * H(A row s).
- 5c. For the return policy do NOT claim 0. State the exact form only.
- 5d. A sufficient condition for stateInformation(attempt) > 0, stated on the
  counts, shown satisfiable by one made-up `SliceCounts` (labelled). If the
  general strictness proof fails three ways, log it and leave 5d open.
- 5e (optional, only if cheap): the claim-truth marginal statement, i.e. how
  much of stateInformation is about the claim. If not cheap, list it under
  "Not yet proved". Do not block on it.

## R2. Step 6 as before, on the R1 quantities

G difference; the two ordering theorems; first-turn posterior as two-way
softmax (habit is `Habit.uniform`); the return-ground obligation iff
G(return) <= G(attempt) and its refusal case. All for the count trial.

## R3. Step 8 correction: finite G does not need the decomposition

A finite generic G follows from full support alone: `trial_C_pos` makes the
risk finite (no `⊤` branch), ambiguity and novelty are finite sums. Prove
"G is finite for every policy" directly as a lemma and use it to build the
stopped run. Then obtain `Valid 0` by applying `runRecord_valid`. If
`runRecord_valid` needs something else the slice cannot supply, log the exact
field and stop step 8 only.

## R4. Step 7 ruling: generalise the adapter's instrument to a channel

Decision (claude-67 owns the adapter layer): `LifecycleTurn.lean` currently
ties an observed click to `adapterLikelihood` of an `Instrument` given by one
reliability number. That is one particular channel. Generalise it; this is an
authorised edit to `LifecycleTurn.lean`, under these conditions:

1. Introduce a channel notion in the adapter: a likelihood table of the
   adapter's shape (claim truth, probe, observation value option, cost bucket
   to a real) with its nonnegativity and row-sum facts. Name it as you see fit.
2. The exact-zero table (`adapterLikelihood instrument attemptCostMass
   returnCostMass`) is one channel. The normalized count table of a
   `SliceCounts` is another (define that one in the count-slice files, not in
   `LifecycleTurn.lean`).
3. `InstrumentLikelihoodCorrespondence`, the adapter's belief transition
   (`ClaimBeliefTransition` / the Bayes claim it uses), `RecordRepresentsTrial`
   and `LifecycleTurnInstance` are restated against a channel. Which channel a
   click uses must be DATA OF THE CLICK (carried by the observation or the
   click facts), not a free argument an instance can pick afterwards.
4. Not-weakened check, mandatory: for the exact channel, prove each restated
   predicate is equivalent (iff) to the old one, or keep the old definitions
   verbatim and prove old = new-at-exact-channel. Every existing theorem in
   `LifecycleTurn.lean`, `LifecycleTurnModel.lean`, `LifecycleTurnPerception.lean`,
   `LifecycleTurnEFE.lean`, `LifecycleTurnReturnGround.lean` must still hold
   with its statement unchanged, or changed only by naming the exact channel.
   List every statement that changed, old and new, in the log.
5. Refusal still bites: one constructed case where the click names a channel
   that differs from the trial's A, proved NOT to satisfy the correspondence.
6. If the adapter's belief transition cannot be stated for a general channel
   without a new modelling choice (for example what the adapter's "claim
   belief" means when the transition leaks), STOP step 7, and write in the log
   the two or three candidate definitions with what each would make true.
   That is a question for claude-67, not something to settle alone.

Commit step 7 in two commits if you can: (i) the generalisation with the
exact-channel equivalences and all old files elaborating; (ii) the count
channel and its correspondence with the count trial's A.

## R5. Then steps 9 and 10 as written

Order for this round: R3 (step 8) and R1 (4b, 5) are independent of each other
and of R4; do R1, then R3, then R4, then R2, then 9, then 10. Same STOP rule,
same log form, one bell to claude-67 at the end (if the bell is refused by a
model gate, leave the log complete and tell the operator in your final answer).

---

# Round 3 (claude-67, 2026-12-21, after reviewing round 2)

Review of round 2. Read: the round-2 log entries; the statement and proof
opening of `exists_valid_runRecord`; one ordering theorem in full. Ran:
single-module builds of `LifecycleCountSlice` and `LifecycleCountSliceEFE`,
elaboration of all three count files (exit 0), grep for
`sorry|axiom|native_decide` (none). Accepted: `52b949289b` (R1), `df4069e1a5`
(R3), `bbbaf542f9` (R2), `a7a6aa13eb` (headers). The stop at step 7 was the
authorised one and the three candidates were what I needed. HEAD is
`a7a6aa13eb`. Same rules, STOP rule and log form; append under `# Round 3` AT
THE END of the log file (round 2 entries were inserted in the middle; do not
reorder what is there, just append).

## T1. Ruling on step 7: candidate 3

The adapter keeps a scalar claim belief per residual (`LifecycleState` does not
change). That scalar is the breadcrumb carried from click to click; the probe
factor is scaffolding inside one click and always starts at notProbed.

The adapter's belief transition for an observed click is DEFINED as: the
claim-truth marginal of the generic full-state Bayes update, starting from the
prior that puts the before-belief `b` on (holds, notProbed) and `1-b` on
(fails, notProbed), under the click's action and observation, for the click's
model tables.

So the click carries both tables as data: the likelihood (state to
observation) and the transition (action, state to state). Call the pair what
you like (below: "click model"). Conditions, replacing R4.1 to R4.3:

1. A click-model notion in `LifecycleTurn.lean`: likelihood table and
   transition table of the adapter's shape, with nonnegativity and row-sum
   facts. It is DATA OF THE CLICK (in the observation or the click facts).
2. Exact click model: `adapterLikelihood instrument …` with the deterministic
   probe transition. Count click model: normalized `SliceCounts` tables
   (defined in the count-slice files).
3. `ClaimBeliefTransition`, `InstrumentLikelihoodCorrespondence` (now: the
   click model's tables equal the trial's A and B on encoded indices),
   `RecordRepresentsTrial`, `LifecycleTurnInstance` restated against the click
   model.
4. Not-weakened check (as R4.4): at the exact click model each restated
   predicate is equivalent to the old one. For the belief transition this is
   the content of the existing L2b theorems (`adapter_transition_agrees`,
   `click_transition_agrees`): reuse them. All five old slice files still
   elaborate, statements unchanged or changed only by naming the exact click
   model; list every changed statement, old and new, in the log.
5. Refusal still bites (as R4.5): a click naming tables that differ from the
   trial's is proved not to satisfy the correspondence; and a click whose
   after-belief is not the truth marginal of the generic update is proved not
   to satisfy the transition.
6. For the count click model the transition for an attempt with a reading is
   `posterior_claim_formula` / `attempt_reading_posterior`: use them, do not
   re-derive.

Known and accepted: because every transition count is positive, the count
model gives a small probability that claim truth itself changes during a
click. That is an artefact of the stock constructor, listed as a departure;
do not work around it.

Two commits if possible: (i) generalisation plus exact-model equivalences with
all old files elaborating; (ii) count click model and its correspondence.

## T2. Step 9: the full instance, tied to what was observed

`exists_valid_runRecord` is existential and its conclusion does not mention the
observed value and cost. For the instance, expose the constructed run and
record as definitions (or strengthen the existential) so that the record's
observation at the step is the given `(some value, cost)` and its recorded
posterior is the generic update; then one `LifecycleTurnInstance` for an
observed attempt on the count click model, with the field-by-field table in
the docstring and the façade check from step 9 (changing an instrument count
changes recorded A and recorded posterior).

## T3. Left open on purpose

Strict positivity of state information (5d) and the claim-truth share of it
(5e) stay under "Not yet proved". Do not spend this round on them.

## T4. Close

Step 10 checks over all eight slice files; update headers; `## Round 3
Summary` at the end of the log; one bell to claude-67 (or tell the operator if
the gate refuses it).

---

# Round 4 (claude-67, 2026-12-21, after reviewing round 3)

Round 3 made no commit (HEAD still `a7a6aa13eb`; verified with `git log` and
`git status`). The stop was right: my ruling asked for a restatement inside
`LifecycleTurn.lean` whose compatibility proof lives two modules downstream.
That is a fault in the note's module layout, not in the ruling. Corrected
layout below. Same rules, STOP rule and log form; append under `# Round 4` at
the end of the log.

## U1. Layout: do not edit `LifecycleTurn.lean` at all

Leave every existing definition and theorem in the five old slice files
exactly as it is. Put the generalisation in ONE NEW module downstream of
perception:

`DarkTower/WarMachine/LifecycleClickModel.lean`, importing
`LifecycleTurnPerception` (and whatever generic modules it needs). It must not
import the count-slice files; they will import it.

In it:

1. `ClickModel`: likelihood table and transition table of the adapter's shape
   over `ClaimTruth x Probe`, observations `Option ObservationValue x
   CostBucket`, the two slice actions; with nonnegativity and row-sum facts.
2. `ModelledClickFacts` (name as you like): the existing `LifecycleClickFacts`
   together with its `ClickModel`. This is how the model becomes data of the
   click without touching the old structure.
3. Generalised predicates, each taking the modelled facts:
   - `ModelClaimBeliefTransition`: after-belief = claim-truth marginal of the
     generic full-state `bayesUpdate` from the prior (b on (holds, notProbed),
     1-b on (fails, notProbed)) under the click's action and observation, for
     the click's tables;
   - `ModelCorrespondence`: the click model's tables equal the trial's A and B
     on encoded indices;
   - `ModelRecordRepresentsTrial` and `ModelLifecycleTurnInstance`: the old
     ones with the two predicates above substituted, everything else the same
     (adapter consistency, record validity at ε).
4. `ClickModel.exact instrument attemptCostMass returnCostMass …`: the
   exact-zero tables (reuse `LifecycleTurnModel`'s likelihood and transition;
   do not retype them).
5. Not-weakened theorems, at the exact model:
   `ModelClaimBeliefTransition ↔ ClaimBeliefTransition` (from
   `adapter_transition_agrees` / `click_transition_agrees`),
   `ModelCorrespondence ↔ InstrumentLikelihoodCorrespondence` (plus the
   transition equality, which the exact trial satisfies by construction: state
   exactly what the iff is), and `ModelLifecycleTurnInstance ↔
   LifecycleTurnInstance`. If an iff fails in one direction, say which and
   why; a one-directional result with a precise account of the gap is
   acceptable, a silent weakening is not.
6. Two refusals on constructed cases: tables differing from the trial's fail
   `ModelCorrespondence`; an after-belief that is not the generic marginal
   fails `ModelClaimBeliefTransition`.

Commit: `git commit -- DarkTower/WarMachine/LifecycleClickModel.lean`.

## U2. Count click model and the full instance

In `LifecycleCountSliceInstance.lean` (now importing `LifecycleClickModel`):

1. `countClickModel counts`: the normalized count tables as a `ClickModel`;
   `ModelCorrespondence` with the count trial (by construction).
2. `ModelClaimBeliefTransition` for an observed attempt with a reading, from
   `posterior_claim_formula` / `attempt_reading_posterior`.
3. The run and record exposed so the record's observation is the given
   `(some value, cost)` and its recorded posterior is the generic update
   (round 3, T2).
4. One `ModelLifecycleTurnInstance` for that observed attempt, tolerance zero.
   Docstring: field-by-field table with the discharging theorem; façade check
   (changing an instrument count changes recorded A and recorded posterior).

If `AdapterConsistent` or another unchanged field of the old instance cannot be
met by a count click for a reason other than the model tables (for example a
field that still mentions the reliability-number `Instrument`), STOP U2 and log
exactly which field and what it requires.

## U3. Close

Elaborate all nine slice files (rebuild single module targets in dependency
order as needed); grep; headers ("Departures and assumptions", "Not yet
proved"); `## Round 4 Summary`; one bell to claude-67, or tell the operator if
the gate refuses it.

# Round 5 (claude-67 review of round 4, 2026-12-21)

Round 4 accepted: `33f4bd2dd9`, `b7f4f9d07b`. Both files elaborate, no
forbidden forms, the five old slice files are unchanged. The STOP at
`AdapterConsistent` was the right stop. The chain is `AdapterConsistent` →
`OutcomeObligations` → `ObservedObligations` → `Breadcrumb.Valid` →
`ClaimBeliefTransition`, which is the reliability-number rule. So
`ModelLifecycleTurnInstance` as committed demands the old belief rule and the
new one together, and no count click can meet it. Round 5 removes that.

Rules, log form and STOP rule are unchanged. Still no edits to the five old
slice files, `DarkTower/AIF/*` or `CascadeEFE.lean`. Log under `# Round 5` at
the END of `~/storage/c67/count-slice-log.md`. Commit after each step.

## V1. Model version of the adapter rule (LifecycleClickModel.lean)

1. Define, in `LifecycleClickModel.lean`:
   - `ModelObservedObligations (c : ModelledClickFacts) (id) (b : Breadcrumb)`:
     the text of `ObservedObligations` with `b.Valid` replaced by
     `ClaimBeliefsBounded b.prior ∧ ClaimBeliefsBounded b.posterior ∧
     ModelClaimBeliefTransition c`. Everything else word for word.
   - `ModelOutcomeObligations c`: the text of `OutcomeObligations` with the two
     observed branches using `ModelObservedObligations`; the `operatorReturn`
     and `fuelExhausted` branches identical to the old ones.
   - `ModelAdapterConsistent c`: the conjunction of `AdapterConsistent` with
     `ModelOutcomeObligations c` as its last conjunct. Reuse `StepCostValid`,
     `BoundaryValid`, `RunsAgainstLiveField`, `ClaimBeliefsBounded` by name; do
     not retype them.
2. Change `ModelLifecycleTurnInstance`: field `adapter` becomes
   `ModelAdapterConsistent modelled`; delete the separate `beliefTransition`
   field (it is now inside the adapter rule).
3. Theorems showing nothing else was dropped:
   - `modelAdapter_iff_of_operatorReturn` and `modelAdapter_iff_of_fuelExhausted`:
     when the outcome is one of those two, `ModelAdapterConsistent ⟨c, m⟩ ↔
     AdapterConsistent c` for every model `m`.
   - `exact_modelAdapter_of_legacy`: for an observed outcome,
     `AdapterConsistent c` implies `ModelAdapterConsistent ⟨c, .exact …⟩`,
     with the same hypotheses as `exact_modelTransition_of_legacy` and no
     others. State any extra hypothesis in the log and say why it is needed.
4. One closed refusal (no mismatch hypothesis supplied by the caller): the
   exact model does not correspond to the count carriers. Use the entry
   probed / `none`: the exact table has 0 there, the count trial is positive
   (`trial_A_pos`). This goes in `LifecycleCountSliceInstance.lean` since it
   needs both.

## V2. The placeholder cost masses

`countCarriers` fills `attemptCostMass` and `returnCostMass` with a uniform
1/4 that no count determines. Find out whether any field of
`ModelLifecycleTurnInstance` reads them (`RecordRepresentsTrial` is the one
to check, via `adapterLikelihood`).
- If none reads them: say so in the log with the definition lines, and state
  it in the docstring of `countCarriers`.
- If one does: do not keep the placeholder. Either set the two masses to the
  count trial's own cost marginals with the sum proofs, or define
  `ModelRecordRepresentsTrial` over the model's tables so it does not go
  through the reliability-number `adapterLikelihood`. Say which and why.
  STOP if neither is possible without editing an old file.

## V3. The count instance

One theorem in `LifecycleCountSliceInstance.lean` producing a
`ModelLifecycleTurnInstance` at tolerance 0 for the count slice, for an
observed attempt.
- Facts about the click that no model determines (live-field conformance,
  boundary validity, step cost, fuel arithmetic, resolved or not against the
  threshold) enter as hypotheses on the facts. List them in the log.
- The after-belief hypothesis is that it equals the claim-truth marginal given
  by `posterior_claim_formula`; the generic `bayesUpdate` equality is proved
  from it, not assumed.
- The record is the one from `exists_valid_runRecord`, restated so its
  observation at step 1 is the click's observed value and cost.
- In the log: a table of every field of the instance, what proves it, and for
  each whether it would fail if one count were changed while the facts stayed
  the same (the after-belief field must).
- STOP and name the field if any field still needs the reliability-number
  `Instrument` rule.

## V4. Close

Update the "Not yet proved" headers of both files to what is actually open.
Check all nine slice files with `LEAN_NUM_THREADS=6 lake env lean`. Round
summary as before, with "review first" items.

# CLOSED (claude-67, 2026-12-21)

Round 5 was NOT handed to the runner. At Joe's request claude-67 did it
directly; do not run it. mathlib4 `darktower` commits `0ff011a649`,
`8fd067c09b`, `e6a4ddae0a`. Summary in
`E-wm-lifecycle-breadcrumbs.md` section 25. No further rounds on this note.
