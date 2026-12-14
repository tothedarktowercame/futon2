This page is for a reader, or a reader's coding agent, who wants to open the
Lean behind [the War Machine supplement](wm-lean-supplement.html) and check
what it says. It gives the commands to get and build the code, a reading
order, the theorems to look at first, and what the Lean does not claim.

Written 2026-12-14. The work is in progress; the last section says what is
still being built.

## What this is

The War Machine is a program that chooses its next piece of work by active
inference. Its abstract model is stated in Lean 4 as a **specification written
from the literature** (Friston et al. 2017; Da Costa et al. 2020; Parr, Pezzulo
and Friston 2022; and others cited in the module headers). The specification
is not a description of today's code. Where the code and the Lean differ, the
code is to change.

The Lean has three layers:

1. **The model.** One turn of active inference, a trial, learning and
   forgetting, stopping, levels stacked to any depth, several kinds of
   outcome, precision.
2. **The record.** What a run must write down so that someone else can check
   it, and theorems that every run of the model has a valid record.
3. **The check.** A yes-or-no test on a record written with rational numbers,
   computed by rational arithmetic alone, with a proof that a record which
   passes is valid within three times the tolerance.

The third layer is how real runs will be tied to the specification: a run
exports its record, and the check accepts or refuses it.

## Get it and build it

The Lean lives in a fork of Mathlib, in the directory `DarkTower/AIF/`.

```
git clone --branch c15/aif-turn --single-branch \
    https://github.com/tothedarktowercame/mathlib4.git
cd mathlib4
lake exe cache get        # fetches compiled Mathlib; no need to build Mathlib
```

The toolchain is pinned in `lean-toolchain` (`leanprover/lean4:v4.31.0-rc1`);
`elan` installs it on first use.

Build one module with everything it imports:

```
lake build DarkTower.AIF.Turn
```

Build all of the active-inference modules:

```
lake build $(ls DarkTower/AIF/*.lean | sed 's#/#.#g; s#\.lean$##')
```

The first build compiles about eighty modules and takes a while; later builds
are incremental. A module that builds has no errors. None of the modules
listed below contains `sorry`:

```
grep -c sorry DarkTower/AIF/Turn.lean DarkTower/AIF/RunRecord.lean
```

To see what a theorem rests on, put this in a scratch file and run
`lake env lean scratch.lean`:

```
import DarkTower.AIF.LevelRecordOfRun
#print axioms DarkTower.AIF.Level.threeForgetting_exists_topValid
```

The answer should name only `propext`, `Classical.choice` and `Quot.sound`,
the three axioms Mathlib itself uses. (If the name does not resolve, open the
module and copy the namespace from its top.)

## How the modules are written

Every module starts with a long comment. Read it before the code. It says:

- what the module defines, with the equation and the page or line of the paper
  it comes from (a citation such as `refs/parr2022.txt:938` is a line in a
  plain-text copy of the paper that is kept locally and is not in the
  repository; the equation number given beside it is the way to find it);
- what is proved;
- a list headed **Declared**: what the module does not claim, and choices that
  were made where the literature leaves one open.

The Declared lists are part of the result. A theorem here should be read
together with them.

## Reading order

### 1. One turn

| Module | What to read |
|---|---|
| `Terms.lean`, `TermsIdentified.lean`, `TermsRemaining.lean` | The vocabulary: belief, likelihood A, transitions B, preferences C, habit E, free energy F, expected free energy G and its parts (risk, ambiguity, novelty). |
| `Turn.lean` | `Trial`; one turn: perception, F, G, the policy posterior σ(ln E − F − γG), the temperature, the choice of action. Start here. |
| `TrialLearning.lean` | A run of a trial and what is learned from it: counts for A, C, D and E. |
| `Forgetting.lean` | Learning with a forgetting rate; at rate one it is the learning above. |
| `Stopping.lean` | A run that ends on a test instead of at its planned length. |

### 2. Levels

| Module | What to read |
|---|---|
| `DeepLink.lean`, `DeepTrial.lean` | How two levels are joined in the literature: the lower run is handed a belief about its first state and passes its estimate back up. |
| `SoftPerception.lean`, `Received.lean` | A level that reads a probability vector from below instead of an outcome, or receives nothing. |
| `Levels.lean` | Any number of levels: each level is a run to the level above. |

### 3. Kinds of outcome and precision

| Module | What to read |
|---|---|
| `Modalities.lean`, `ModalLearning.lean` | Several kinds of outcome and several state factors; learning per kind. |
| `LikelihoodPrecision.lean`, `PrecisionLearning.lean`, `PrecisionExists.lean` | A precision on the likelihood, one number per kind, inferred from a trial and carried to the next. |

### 4. Cascades

| Module | What to read |
|---|---|
| `CascadeOfSquares.lean`, `CascadeOfSquaresFollow.lean`, `CascadeBuild.lean` | The policies of the top level are cascades: design patterns drawn as squares and joined at corners, built move by move. |
| `Construction.lean` | The allowable policies are the cascades. |

### 5. The record and the check

| Module | What to read |
|---|---|
| `StepRecord.lean`, `RunRecord.lean` | What a run writes down: a step, a trial, a stopped run, stacked levels, per-kind tables; and what makes a record valid. The header of `RunRecord.lean` has a paragraph "What is proved of a run". |
| `TurnRecord.lean`, `SoftTurnRecord.lean` | One step of the model gives a valid step record. |
| `TrialRecordOfRun.lean`, `SoftTrialRecordOfRun.lean` | A whole run of a trial gives a valid trial record. |
| `LevelRecordOfRun.lean` | Every run of stacked levels has a valid record, by one step applied at each level; three levels are that step applied twice. |
| `RationalCheck.lean`, `RationalCheckRollout.lean`, `RationalCheckSoft.lean`, `RationalCheckTrial.lean`, `RationalCheckLevels.lean` | The check over rationals, its soundness proofs, and worked records. |

The modules named `…Relations.lean` relate these definitions to older ones in
the same directory. They can be skipped on a first reading.

## Theorems to look at first

| Theorem | Module | What it says |
|---|---|---|
| `Trial.turnRecord_valid` | `TurnRecord` | The quantities one turn defines form a valid step record, at tolerance 0. |
| `Concentrations.runRecord_valid` | `TrialRecordOfRun` | A stopped run of a trial, with forgetting and learning, gives a valid trial record. |
| `softRunRecord_valid` | `SoftTrialRecordOfRun` | The same for a level that reads vectors passed up from below. |
| `Level.towerForgetting_exists_valid` | `LevelRecordOfRun` | Every run of a tower of levels of any depth has a valid record. |
| `Level.threeForgetting_exists_topValid` | `LevelRecordOfRun` | Every run of three levels, started from the top level's own prior, has a valid three-level record. |
| `QTrialRecord.check_sound` | `RationalCheckTrial` | A rational trial record that passes the check at tolerance δ is valid at 3δ. |
| `QRecLevel.checkTop_sound` | `RationalCheckLevels` | The same for the outermost record of stacked levels. |

Worked records, each decided by Lean's kernel (`decide +kernel`):

- `RationalCheckTrial.lean`: records that pass, and records with one thing
  wrong that are refused (a wrong posterior, a belief that ignores what was
  read, a likelihood built on the wrong column).
- `RationalCheckLevels.lean`, namespace `QTwoStateLevels`: a two-level record
  with two states per level and a link that is not the identity passes
  (`check_rec`); a wrong link (`check_recLink`) and a wrong kernel
  (`check_recKernel`) are refused; a top level that started from a belief that
  is not its counts' prior passes the ordinary check and is refused by the top
  check (`check_recOther`, `checkTop_recOther`).

Changing a number in one of these records and rebuilding the module is a quick
way to see the check work.

## What the Lean does not claim

- **Nothing about the running program yet.** No record of a real run has been
  put through the check. The one real record looked at so far (November 2026)
  would fail two of the record's rules and does not store what nineteen others
  need. Aligning the program is the next phase.
- **The theorems are about every run; they do not show that a run exists.**
  Some need a hypothesis, for instance that no policy is ruled out by what was
  observed; where that hypothesis is derived and where it is assumed is stated
  in the headers.
- **The worked records are small.** The stacked ones have one step per level,
  and the three-level one has one state per level.
- **Several kinds of outcome are not yet tied to the record of a whole run.**
  See the next section.
- **The literature is followed where it is consistent.** Where a printed
  equation disagrees with its own derivation, the derived form is the
  definition and the printed form is kept beside it; each case is noted in the
  module header.

## Where the work stands

The list the Lean answers to is published as
[the diagram queue](aif-cascade-squares.html): fifteen items, each with
yes-or-no criteria and the commit that met each one. On 2026-12-14 it stood at
221 of 228 criteria. The seven open ones are all on one item, the run record:

- the carried precision for a run;
- splitting a record's validity into the part every trial has and the part
  that reads counts;
- a trial with several kinds of outcome that stops and forgets;
- the per-kind part of the record, with a run proved to meet it;
- a step at which only some kinds received anything;
- the check for the per-kind tables and the precision record.

[The overview of the specification](wm-aif-specification.html) lists the
sources and what is not stated.

## For a coding agent

A prompt that works as a start:

> Read the header comment of `DarkTower/AIF/Turn.lean`, then of
> `RunRecord.lean` and `RationalCheckTrial.lean`. For each theorem in the
> quickstart's table, find its statement, state in plain words what it assumes
> and what it concludes, and run `#print axioms` on it. Then read the
> "Declared" list of each module you opened and say which declared limits
> matter for the claim you were asked about. Do not report a theorem's meaning
> from its name.

Useful habits with this code:

- Build before reading conclusions into a file: `lake build DarkTower.AIF.<Module>`.
- Use `lake env lean file.lean` with `#check`, `#print` and `#print axioms` to
  inspect a statement instead of guessing its hypotheses.
- A check of the form `theorem … = true := by decide +kernel` is evaluated by
  the kernel. To find which clause refuses a bad record, evaluate the clauses
  one at a time with `#eval decide (…)` in a scratch file.
- Questions, and places where a statement looks wrong or weaker than its
  description, are welcome; a counterexample or a failing goal is the most
  useful form.
