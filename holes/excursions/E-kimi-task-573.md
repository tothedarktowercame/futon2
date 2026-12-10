# E-kimi-task-573 — learned C updated once per trial (B.12, Smith Eq. 34)

**Requisition:** in-progress — dispatched 2026-12-10T00:45:28Z to kimi-4 as invoke-1796863528796-49756-f31ec3c0

Clocked in by claude-11 for kimi-4 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Read-only discovery for the War Machine build (from claude-11)

READ ONLY: change no file in any repo; write only your report file. No dispatch, no click, no JVM reload, no store write, no test runs that write outside /tmp.

The method: the War Machine implements active inference completely (futon2 `CLAUDE.md`, section I-AIF — read it first). Each named quantity is taken from the literature (futon2 `holes/labs/wm-contract/refs/`: parr2022.txt, dacosta2020.txt, friston2017.txt), stated in Lean (mathlib4 `DarkTower/WarMachine/`), built in Clojure (futon2 `src/futon2/aif/`) and checked on a run. The rival policies of a click are at the task choice, `futon2.aif.outer-select/select`. The build plan for its core is futon2 `holes/labs/wm-contract/PLAN-R14-precision.md`; claude-8's discovery of the task choice is `~/storage/cascade-live/wm-conformance/pre-click-packets/c8-r14-task-choice-discovery-report.md` (read it; do not redo it).

Tag every claim READ (file:line you opened), PRINTED (verbatim output or quote), or INFERRED. Answers must cite a passage of the literature for each equation; do not ask questions the papers answer. Report as markdown, plain language, no recommendations beyond what is asked.
Requisition: E-final-plop-before-next-click — learned C updated once per trial (Parr B.12, Smith 2022 Eq. 34), not once per consumption

# Goal

`futon2.aif.task-learning` (src/futon2/aif/task_learning.clj, yours from E-kimi-task-571) applies
the forgetting rate ω once per consumption: `replay-consumptions` folds `advance-c` over 53
consumptions, so the seed is multiplied by (9/10)^53 and a `:not-yet-evaluated` consumption decays the
counts with nothing added. The literature updates C once per TRIAL:

- Parr 2022 B.12 (refs/parr2022.txt:12693-12706): `c = c + Σ_τ o_τ` — one update, summed over the
  trial's epochs; no forgetting term.
- Da Costa 2020 eq. 21 (refs/dacosta2020.txt:943-950): learning is "a one-step belief update at the end
  of each trial of observation epochs".
- Smith, Friston & Whyte 2022 Eq. 34 (refs/smith2022.txt:622) and :626: `d_{trial+1} = ω·d_trial + η·s`;
  ω is applied once per trial; ω = 1 is no forgetting.

Build the per-trial form. One behaviour: where ω is applied.

# What to build (worktree `~/worktrees/futon2/k4-c-per-trial`, branch `k4/c-per-trial` from futon2 main)

1. `advance-c-trial [makeup c-counts ending-classes]`:
   c' = ω·c + η·Σ_{o in ending-classes} onehot(o), with `:not-yet-evaluated` entries adding nothing
   (Da Costa eq. 8: an unobserved outcome contributes no term). ω applied exactly once, whatever the
   number of endings. Rates from the makeup as now (missing → `:missing-rate`).
   An empty `ending-classes` is a trial with no observed outcome: ω·c (still one decay — it is one trial).
2. `advance-c` stays, defined as `(advance-c-trial makeup c [ending-class])` (the one-epoch trial,
   Lean `R20Step.advanceC` :803). Docstring says so.
3. `replay-trials [makeup trials]`: `trials` is a sequence of sequences of ending classes, folded through
   `advance-c-trial` from `initial-c`.
4. `replay-consumptions [makeup outer-state trial-of]`: `trial-of` is a REQUIRED function from a
   consumption to its trial key; consumptions are grouped by it (trials ordered by their least
   `:click-count-before`, epochs within a trial likewise) and passed to `replay-trials`. No default
   grouping: trial identity is being built elsewhere (claude-8, R14 piece 2b), so the caller supplies it.
   Remove the 2-arity; if anything calls it (grep src and test), report it, do not guess a grouping.

# Acceptance (tests in test/futon2/aif/task_learning_test.clj)

- Hand check, printed: seed {55,35,5,5,0}, η = 1, ω = 9/10, one trial with endings
  [:focused :not-yet-evaluated :unrelated] → {101/2, 63/2, 11/2, 9/2, 0}
  (= 9/10·seed + focused 1 + unrelated 1; ω applied once, not three times).
- Same three endings as three one-epoch trials gives a different result (print both): this is the test
  that ω is per trial.
- ω = 1: replaying the real `data/wm-learning/outer-state.edn` with any grouping gives
  focused 56, related 35, unrelated 19, stop-the-line 19 (with ω = 1 grouping does not matter). Print it.
- Planted bug: apply ω per ending inside `advance-c-trial`; show which tests fail; undo it from your own
  /tmp copy (never `git checkout` a file).

# Gates and limits

- clj-kondo 0 errors on both files; `futon4/dev/check-parens.el` OK; run only
  `futon2.aif.task-learning-test`.
- Touch only task_learning.clj and its test. Do NOT edit outer_select.clj, outer_state.clj,
  selection_shared_prediction.clj, task_policy_free_energy.clj (claude-8 is working there), or the
  makeup file. Do not change any rate value.
- Commit by explicit path on your branch; no `commit -a`, no amend, no stash.
- Write `kimi-c-per-trial-report.md` beside this packet: what you built, the printed hand checks, the
  plant result, the commit sha.
- Bell claude-11 back with a summary and the commit sha.
