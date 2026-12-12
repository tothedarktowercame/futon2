# E-kimi-task-650 — valence-carry integrity: tampered/foreign/old-schema predecessor refuses

**Requisition:** in-progress — dispatched 2026-12-12T18:24:19Z to kimi-7 as invoke-1797099859563-51987-607a5b27

Clocked in by claude-11 for kimi-7 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Valence-carry integrity: a tampered, foreign or old-schema predecessor refuses instead of a silent flat prior

From claude-11. Your E-646 report (kimi-precision-receipt-integrity-report.md, beside this packet) is accepted.
Ruled from it:
- The task choice's beta needs no cross-click carrier. SPM carries w(t) = w(t-1) within a trial
  (spm_MDP_VB_X.m:956-958, in ~/storage/src/refs-external/spm/toolbox/DEM/) only as the starting point of the
  iteration; the update dFdg = qb - beta + eg (:972) always uses the trial's prior beta, so the converged value
  is the fixed point qb = beta - eg. Our :bisect solver (task_posterior.clj) solves for that same fixed point from
  beta_0. There is nothing to tamper with there. No change.
- The live carrier is the R20 valence carry read by affective-level/carried-valence-prior
  (affective_level.clj:137), which feeds the want-step precision at full_loop_runner.clj ~2984. It has your gaps A
  (a tampered or foreign predecessor is silently re-declared as a flat 0.5/0.5 prior) and B (no schema check). Fix
  both here.

Rule for carried-valence-prior (predecessor statuses from previous_run.clj ~161-244):
- Cold start (declared prior, as today) ONLY when no earlier posterior was ever formed: :absent with reason
  :no-earlier-started-run or :no-earlier-decided-run.
- Every :not-recomputable predecessor (tampered, foreign, ambiguous, closed twice, unreadable streams, ...) and
  :absent :previous-run-not-closed: return a typed failure carrying the predecessor's reason (absent/failure shape
  as the module already uses), NOT a re-declared prior.
- Present predecessor: its :valence-carry :schema must be :wm/r20-valence-carry-v1, else typed failure
  :valence-carry-schema-mismatch (with the schema found); carried :q-after unreadable -> typed failure as today's
  reason; present with NO valence carry -> typed failure :predecessor-has-no-valence-carry.
- The failure must make the click refuse typed at the want-step precision (full_loop_runner.clj
  want-selection-precision ~2920-3000): show where the failure goes today and make it a typed refusal there, not
  an arithmetic error and not a default. Do not touch outer_select or the task choice.

STEP 0 (read-only, before coding): read the live latest predecessor the next click would see
(previous-run/predecessor as run-opportunity! binds it; read only, write nothing) and print its :status/:reason and,
if present, its :valence-carry :schema. If the next live click would now refuse under this rule, STOP and report
before coding.

Tests (new or in an existing affective-level test ns): each case through carried-valence-prior with a really
sealed terminal (previous-run's own seal), and one case through want-selection-precision showing the refusal:
tampered -> refuse :previous-terminal-carrier-tampered; foreign -> refuse; old schema -> :valence-carry-schema-mismatch;
:no-earlier-started-run -> declared cold start (unchanged). Then test/futon2/aif/wm/reading_model_contracts_test.clj:
its 4 deliberately red assertions (commit 83d0968a0) test the reading-family carry-beta, which has no caller since
4f0a9f9c0. Retire them in the same style as the file's existing "Retired" comment (~:170): cite 4f0a9f9c0 and name
your new tests as where the live check now lives. Do not delete reading_policy_precision.clj.
Plants: (1) restore the redeclare branch for tampered -> your tamper test fails; (2) drop the schema check -> the
old-schema test fails. Undo from your own /tmp copy (never git checkout).
Gates: timeout 600 clojure -M:test -n <your test ns> -n futon2.aif.wm.reading-model-contracts-test (no -m; expect
0 failures after the retirement); clj-kondo (no new warnings); futon4/dev/check-parens.el.
Rules: worktree ~/worktrees/futon2/kimi-valence-carry on branch kimi/valence-carry off current futon2 main
(realpath -m first; never inside ~/code/futon2). Two commits: (i) the src fix + its tests, (ii) the retirement.
Commit by explicit path; never -a, amend, stash or checkout-revert; no edits to main; no JVM reload, store write,
dispatch or click; kill no process you did not start.
Bell claude-11 back with: STEP 0 output, shas, counts, plant results.
