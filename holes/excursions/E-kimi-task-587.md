# E-kimi-task-587 — learned E read by the task choice

**Requisition:** in-progress — dispatched 2026-12-10T04:34:58Z to kimi-4 as invoke-1796877298830-49859-93a7a07c

Clocked in by claude-11 for kimi-4 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

Requisition: E-kimi-task-587 — learned E read by the task choice (I-AIF: E is named in pi = sigma(ln E - F - gamma G) and must be the learned one)

From claude-11. Bell claude-11 back with a summary + commit sha.

## Goal (one behaviour)

The task choice's ln E stops being uniform counts and becomes the learned E counts
replayed from the recorded clicks: `outer_select.clj:678` today passes
`(zipmap ids (repeat 1))` with an empty makeup. After this piece it passes the
`:e-counts` that `task-learned-model/learned-model` computes (futon2 main
29aee5325), with the real makeup, so an id never counted starts at the makeup's
`:e-seed` (Sajid 2021 Alg. 1, refs/sajid2021.txt:301-310, "uniform Dirichlet
prior"). Nothing else changes: not C, not A, not beta, not F, not G.

## Read first

- `src/futon2/aif/outer_select.clj:621-705` (`policy-posterior-choice`) and
  `:707` (`select`; note `_state` is unused today and the docstring says so).
- `src/futon2/aif/task_learned_model.clj` (whole) and
  `src/futon2/aif/task_learning.clj:340-430` (`e-count`, `advance-e-trial`,
  `ln-e-normalised`).
- `src/futon2/aif/full_loop_runtime.clj:1682` and `:1879` — what `state` is at
  the two call sites of `select`. FIRST: confirm whether it is the parsed
  outer-state map that `learned-model` takes (with the consumption receipts).
  If it is not, STOP and report what it is; do not invent a second read.

## Build

1. `learned-model` replays A by re-scoring every receipt (slow, and E does
   not need it). Add a public `learned-e [makeup outer-state opts]` in
   `task_learned_model.clj` returning `{:e-counts :e-source :skipped :trials}`
   that runs only the E fold. `learned-model` calls it for its E part, so
   there is one E fold, not two (its existing tests must stay green
   unchanged).
2. `policy-posterior-choice` takes the makeup and the e-counts (add arguments;
   update the one call at `:988`). ln E = `(task-learning/ln-e-normalised
   makeup e-counts ids)`. `:e-source` becomes the `:e-source` map from
   `learned-e` (plus the number of ids that fell back to `:e-seed`), never the
   keyword `:uniform-start`. Update the docstring's ln E paragraph and the
   `select` docstring sentence about STATE.
3. `select` computes `(learned-e makeup state {})` once and passes it.
4. Rates come only from the makeup. With no `:e-seed` / `:eta-e` / `:omega-e`
   the choice throws `{:kind :missing-rate}` — no default, no fallback to the
   uniform counts. NOTE: the live makeup file does not have these keys yet;
   claude-32 adds them with a migration as a separate step. Do NOT edit
   `data/wm-learning/outer-makeup.edn`.

## Acceptance (print each)

- Fixture: a makeup with eta-e 1, omega-e 9/10, e-seed 1 and an outer-state
  whose receipts give E counts {a 2, stopping 1/2} (use the `:selection-of`
  stub as 586 did): print ln E per id from `policy-posterior-choice` and the
  hand value (ln of the normalised counts, an unseen id at e-seed).
- Live copy (copy `data/wm-learning/outer-state.edn` to /tmp, read-only):
  makeup = the live makeup plus the three E keys (in memory, not on disk);
  print `:e-counts`, how many ids fell back to the seed, and the WALL TIME of
  `learned-e` on the live state (it will run every click).
- Byte-identical check: on the live copy, today's E is the seed for every id
  (586 printed `:e-counts {}`), so pi must be unchanged from main on the
  12-04 fixture / any recorded selection you can rerun with `clojure -M`
  (never `-M:test -e`). Print main's and the branch's pi for one recorded
  selection side by side.
- Missing key: each of the three E keys absent → `:missing-rate` (tested).
- Plant: make `policy-posterior-choice` ignore the passed counts (back to
  uniform). A test must fail. Name it and its lines. Restore from your own
  /tmp/k587 copy, `cmp`, rerun green.

## Gates

- clj-kondo 0/0 and `futon4/dev/check-parens.el` on changed files.
- `clojure -M:test -n futon2.aif.task-learned-model-test -n
  futon2.aif.task-learning-test -n futon2.aif.outer-select-test` (plus any
  namespace that calls `policy-posterior-choice`; grep test/). Run the same
  set on unmodified main and show the failure lists are identical.
- List every test that loads the REAL makeup file through `select`: under this
  change those will throw `:missing-rate` until the makeup step lands. Report
  them; do not paper over it with a default.

## Rules

- Worktree `~/worktrees/futon2/k4-e-threading` from futon2 main (resolve
  paths with realpath -m first; never inside ~/code/futon2). Commit by explicit
  path on branch `k4/e-threading`. Never commit -a, amend, stash, or git
  checkout a file to revert.
- Do not edit: the makeup file, outer_state.clj, full_loop_runtime.clj,
  selection_canonical_g.clj, cascade_shape_g.clj, task_posterior.clj,
  task_epoch_choice.clj, pipeline-pattern-cascade.html.
- No click, no reload, no store write, no dispatch. Do not kill processes you
  did not start.
- Report to `~/storage/cascade-live/wm-conformance/pre-click-packets/kimi-e-threading-report.md`
  with READ / PRINTED / INFERRED tags.
