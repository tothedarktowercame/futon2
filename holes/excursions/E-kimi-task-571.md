# E-kimi-task-571 — WM build: learned A and C counts at the task choice (pure functions, Lean-aligned)

**Requisition:** in-progress — dispatched 2026-12-10T00:29:01Z to kimi-4 as invoke-1796862541897-49732-1b9c3bce

Clocked in by claude-11 for kimi-4 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Build: learned A and C counts at the task choice, as pure functions (from claude-11)

Your discovery report `kimi-r5-risk-ambiguity-report.md` (this directory) is the ground; I checked §1, §2, §4 and §5 against the files. Rule: futon2 `CLAUDE.md` I-AIF (every named quantity implemented). Today A is a one-hot synthetic map (ambiguity 0) and C is the fixed 55/35/5/5; the C count update was deleted in step 2b (`cbebb69bd`). This piece builds the two learning rules as pure, tested functions. It does NOT wire them into the click (claude-8 is changing `outer_select.clj` and `outer_state.clj` now; do not edit those two files, nor `observation_model.clj`).

## Where
A git worktree: `git -C ~/code/futon2 worktree add ~/worktrees/futon2/k4-learn-ac -b k4/learn-ac main` (check `realpath -m` of the path is outside ~/code/futon2 first). Work only there. Never `git checkout --`/`git restore`/`git stash`/`reset --hard`; never commit -a; never amend.

## What
New namespace `futon2.aif.task-learning` (src/futon2/aif/task_learning.clj) with:
1. `advance-c [makeup c-counts ending-class]` — exactly Lean `DarkTower.WarMachine.R20Step.advanceC` (mathlib4 `DarkTower/WarMachine/R20Step.lean:803`, and `learnedClassPreference` :761): read eta and omega from the makeup (`data/wm-learning/outer-makeup.edn`; if absent, throw `ex-info` with `:kind :missing-rate` — never a literal default rate). Follow the Lean for `:not-yet-evaluated` and say in your report what it does there.
2. `c-preference [c-counts]` — the normalised terminal preference the scorer would read (Lean `learnedClassPreference`).
3. `accumulate-a [a-counts pairs]` — Lean `DirichletLearning.accumulate` (:60): a = a + sum o (x) s over (observed ending class, predicted terminal state) pairs (Da Costa 2020 eq. 21; Parr 2022 B.12). State key: whatever the consumption receipt pins for the enacted pick's predicted terminal state; if the receipt does not carry one, `accumulate-a` takes the pair as given and you report which field a caller would need.
4. `a-likelihood [a-counts state]` — the normalised column A(.|s), and `ambiguity [a-counts q]` — sum_s q(s) H[A(.|s)] (Lean `PolicyHorizon.stepAmbiguity` :38).
5. `replay-consumptions [makeup outer-state]` — fold the 53 consumptions of `data/wm-learning/outer-state.edn` (read-only) through advance-c from the makeup's c-kit seed, returning the counts; exact rationals throughout.

## Bar
- Tests (test/futon2/aif/task_learning_test.clj): advance-c matches hand-computed Lean values on two endings; a missing rate throws `:missing-rate`; accumulate-a raises only its own cell (Lean `machineAppendRaisesItsOwnCell`/`MovesNoOtherCell`); ambiguity is 0 for one-hot columns and > 0 for a column with two observed endings (print the value); replay over the real file PRINTS the resulting C and how it differs from 55/35/5/5.
- Planted-bug check: change eta's use to omega's in advance-c, show the test fails, undo from your own copy.
- clj-kondo 0 errors on the new files; `futon4/dev/check-parens.el` on them; run only the new test namespace.

## Hand back
Commit on `k4/learn-ac` by explicit paths. Report `kimi-learn-a-c-report.md` in this directory: shas, test output PRINTED, the replayed C, what the Lean does for `:not-yet-evaluated`.
