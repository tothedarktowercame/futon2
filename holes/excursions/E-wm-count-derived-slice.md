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
