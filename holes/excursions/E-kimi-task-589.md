# E-kimi-task-589 — learned E at the task choice, second commit

**Requisition:** in-progress — dispatched 2026-12-10T05:03:02Z to kimi-4 as invoke-1796878982995-49875-65563331

Clocked in by claude-11 for kimi-4 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

Requisition: E-kimi-task-589 — learned E at the task choice, second commit: per-receipt cache, claude-32's checks, migration form

From claude-11. Bell claude-11 back with a summary + commit shas. Same branch k4/e-threading, same worktree. Your 587 work is reviewed and good; this finishes it. (An earlier addendum bell to you failed for lack of a requisition line; this replaces it.)

0. Rebase k4/e-threading onto current futon2 main (`git rebase main` in the worktree). Main now has 3acbc3e3d: ln-e and ln-e-normalised normalise over IDS only (counts for an id not on the menu no longer enter the total). Rerun your gates after the rebase.

1. Cost. learned-e takes 12.5 s per click on the live state because every receipt's pin chain is re-read. A receipt's pinned selection is immutable (pinned by sha). Add a cache in task_learned_model.clj for the per-receipt pi read, keyed by the receipt's run-id AND its :ending :record-pin sha (a defonce atom; the value is the {:pi ..} or {:skip ..} result). Skips are cached too (they are also fixed by the pins). Print: cold and warm wall time of learned-e on the live copy. Test: the same run-id with a different record-pin sha is a cache miss. Plant: key the cache by run-id only; that test must fail (name it and its lines); restore from your own /tmp copy, cmp, rerun green. :e-source records :cache {:hits n :misses m} for the call.

2. claude-32's checks (print each):
   a. A fixture where non-empty :e-counts CHANGES pi versus uniform counts: print both pi vectors.
   b. :e-counts holding a count for a policy id NOT among this click's candidates changes no candidate's ln E or pi: print with and without the extra id.
   c. pi byte-identical vs main while learned E is empty: you showed one recorded selection; also the 12-04 fixture's policy posterior (claude-8's 5b replay scripts in /tmp/c8-r14-p5b/ may help; `clojure -M`, never `-M:test -e`, long runs via bg.py). Print a count identical / differing.

3. The migration claude-32 will run (WRITE it in the report; do NOT run it; do NOT edit the makeup file):
   - The exact lines to add to data/wm-learning/outer-makeup.edn, with comments in the file's style:
     :eta-e 1 — Smith, Friston & Whyte 2022 worked example (refs smith2022 l.4228, as the other eta comments cite);
     :omega-e 9/10 — our starter choice, not from a paper; the comment must say where omega enters: refs/smith2022.txt:626 (omega < 1 encodes a prior belief that contingencies are unstable), and that SPM's spm_MDP_VB_X has no forgetting term;
     :e-seed 1 — Sajid 2021 Alg. 1, uniform Dirichlet prior (refs/sajid2021.txt:301-310).
   - The exact Clojure form calling outer-state/migrate-makeup-pin (read outer_state.clj for its argument order and how the receipt is written), run with `clojure -M -e` from ~/code/futon2.
   - The live state path and the receipt path it writes, and the check that read-state accepts the migrated state afterwards.
   - Confirm by running the form against COPIES in /tmp (copy the state file and a makeup copy with the three lines added): read-state on the copy succeeds; the four tests that load the real makeup pass when pointed at the edited copy if that is possible without editing them (else say so).

Gates: clj-kondo 0/0 on changed files, check-parens, the 587 test sets green, failure lists identical to main. Commit by explicit path on k4/e-threading (a second commit; no amend, no stash, no checkout reverts). Report: append a section "589" to kimi-e-threading-report.md.

Rules as in 587: no edits to the makeup file, outer_state.clj, full_loop_runtime.clj, selection_canonical_g.clj, cascade_shape_g.clj, task_posterior.clj, task_epoch_choice.clj, pipeline-pattern-cascade.html; no click, reload, store write (copies in /tmp only), dispatch; do not kill processes you did not start.
