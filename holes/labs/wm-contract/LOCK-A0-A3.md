# Lean specification lock: adoption levels A0–A3

Locked by Joe, 2026-12-22 ("Happy for you to lock A0-A3 now"); written by claude-72.
Mission: E-wm-causal-harness-and-adoption (plan sections 73, 73a). Disposition:
`~/storage/c72/c72-lock-disposition.md`.

## The locked revision

mathlib4, branch `darktower`, revision **`234ba443b4`**.

## What is locked

The **statements** of the A0–A3 specification at that revision (plan section 1):

| Level | Contract | Lean |
|---|---|---|
| A0 one trial | generic trial: A, B, C, D, E, F, G, precision, learning, record | `DarkTower/AIF` trial, record and rational-check modules, among them `QRunValid`, `QValid`, `QRunValidPrecise`, `checkRunPrecise`, `runPrecise_sound`, `PrecisionSettledFromPrior`, `StepRecord.PosteriorValid`, `ReceivedTurn` |
| A1 nesting (optional) | select-then-act, deep trial | `DarkTower/AIF/SelectThenAct.lean`, `DeepTrial.lean` |
| A2 construction (optional) | construction, cascade build | `DarkTower/AIF/Construction.lean`, `CascadeBuild.lean` |
| A3 War Machine profile | task → construction → action | `DarkTower/WarMachine/ActiveInferenceProfile.lean` |

## What a later revision must preserve

- **Statements.** A change to the meaning of a locked definition or theorem is a change to the
  specification: it goes to Joe first (futon2 CLAUDE.md, ground rule 2).
- **Names, through aliases.** A module may move, but its old names must still resolve to the
  same declarations, as the ForwardModel move did (`48cb83b87e`; the old path re-exports 17
  names). Proofs may change.
- **Two readings stated here:**
  1. The settled precision is `PrecisionSettledFromPrior`: the first root of the precision
     error reached from β_prior. `PrecisionSettled` (any root), still used by `Yields`,
     `TurnRecord` and the run records, is implied by it (`PrecisionFirstRoot.lean:224`).
  2. A0 validity is relative to the parameters and tolerances given (C, E, D, β₀ as record
     fields; δ, δl, δβ as arguments). Who may declare them, and at which revision, is
     specified at A4/A5.

## What is not locked

- **A4 (FUTON data adapter) and A5 (mission runtime)**: `LiveField`, `SelectionGrounding`,
  `Requirements`, `Lifecycle*`. DR-1 facts 1–8 are still owed there.
- **The five attestation holes** in `WarMachine/Holes.lean`: a lock does not prove them. Holes
  3–5 carry dated status paragraphs naming the event each is waiting for.
- **Domain independence, in progress (Joe, 2026-12-22).** Two aims are not yet met at this
  revision:
  - the aligned AIF code should run without the WM adapter and plug into other domains;
  - the WM itself should be pointable at a domain other than FUTON's, for example Zork2
    missions and flexiargs, with A4/A5 supplied by that domain.

  At `234ba443b4`, `DarkTower/AIF` still imports about 58 `DarkTower/WarMachine` modules.
  Moving A0–A3 content out of WarMachine is follow-on work, and it must preserve this lock's
  statements and names.
- **δβ for live runs.** It is a value, not a statement. claude-67 is proposing a
  theory-compatible choice.
