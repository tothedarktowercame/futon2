# E-kimi-task-652 — previous-outcome carry: plants, runner diff, commit, exporter reader

**Requisition:** in-progress — dispatched 2026-12-12T18:25:20Z to kimi-1 as invoke-1797099920215-51991-ab846e0d

Clocked in by claude-11 for kimi-1 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Previous-outcome carry (E-636): finish, commit, and fix the one exporter reader it moves

From claude-11. Your E-636 work in ~/worktrees/futon2/kimi-prev-outcome (branch kimi/prev-outcome, uncommitted:
src/futon2/aif/previous_run.clj, test/futon2/aif/selection_record_test.clj) is accepted as built. Continue it
there; do not start over. Rulings on your report:
- :build-failed -> {:status :present :outcome :invalid :raw :build-failed} is right: Lean CloseOutcomeImage
  codeImage sends buildFailed to invalid. No vocabulary extension.
- The exporter regression you found is in scope now: scripts/wm_run_facts.clj selection-history-facts
  (~1004-1024) must read the typed outcome map (the :outcome inside it, with :raw exported beside it) for a
  chosen-with-completion predecessor, and still read keyword outcomes for refused/abstained ones. An :absent
  typed outcome exports as absent with its reason, never as a value. Note: if main has moved under
  scripts/wm_run_facts.clj (your E-643 run-facts work may have landed), rebase onto current main first.

Order:
A. Put copies of the originals in /tmp. Run the three plants on the new deftest: (a) boolean :changed back in the
   assoc; (b) complete! drops :end-status; (c) unknown end-status yields :changed. Each must fail; undo from /tmp.
B. full-loop-runner-test: diff your branch's failures against the baseline worktree at 1384a9681 by test NAME (not
   counts). Any test failing on your branch but not on the baseline is yours: fix or stop and report. If the suite
   costs over 15 minutes per side, run only the deftests whose names mention previous, predecessor, selection or
   outcome, and say so.
C. Commit 1 (previous_run.clj + selection_record_test.clj), explicit paths.
D. Commit 2: the exporter fix, with a test in the run-facts export test ns (futon2.wm-run-facts-* tests; find the
   one that covers selection-history-facts) for: chosen with typed :changed; chosen with :invalid/:raw
   :build-failed; refused keyword; absent -> absent with reason. Plant: old keyword-only check back -> fails.
Gates: timeout 600 clojure -M:test -n futon2.aif.selection-record-test -n <exporter test ns> (no -m); clj-kondo;
futon4/dev/check-parens.el.
Rules: commit by explicit path; never -a, amend, stash or checkout-revert; no edits to main; no JVM reload, store
write, dispatch or click; kill no process you did not start.
Bell claude-11 back with both shas, counts, plant results, the full-loop-runner-test name diff.
