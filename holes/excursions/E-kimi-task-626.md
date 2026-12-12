# E-kimi-task-626 — Red fix: three tests pinning values or anchors changed on purpose (build)

**Requisition:** in-progress — dispatched 2026-12-12T17:20:21Z to kimi-2 as invoke-1797096022029-51848-bf12b4e7

Clocked in by claude-11 for kimi-2 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Red fix: three tests that pin a value or source anchor changed on purpose (build, one commit per namespace)

From claude-11. Triage (beside this packet): kimi-red-triage-1-report.md (handoff-contract) and red-triage-4-report.md
(delivery-seam-retention, want-after-selection-click).
1. futon2.aif.handoff-contract-test: greps the runner source for handoff/exchange; the runner calls handoff/prompt-block
   since 708a2bbc1 (full_loop_runner.clj ~5012, ~7734). Fails at handoff_contract_test.clj:183.
2. futon2.aif.wm.delivery-seam-retention-test: four source anchors drifted. Checked by claude-11:
   resources/wm/handoff-sites.edn:136 anchors "def notify(args, reason"; scripts/wm_click_repair_loop.py:2386 is now
   def notify(args, case: str, legal: bool, reason: str). Others per the report (strategic-selection-invoke-fn,
   handoff/exchange, response-json-object). The fix may be in resources/wm/handoff-sites.edn (the site index), not
   the test.
3. futon2.aif.want-after-selection-click-test: pins :pre-author-baseline-unavailable; the code gives
   :pre-author-baseline-durability-disabled since d3530b527 (544592c44 documented it as known-failing).
For each: Step 1 READ the commit that changed the value or anchor (git show) and say what the test is meant to guard;
restate the assertion to the current value only if the change was deliberate and the guard still holds (e.g. the
anchor still points at the site the index describes). If an anchor's site no longer exists at all, stop and say so.
Plants: put the old value/anchor back (the test must fail as in the triage); for the site index, an anchor that
matches nothing (the audit must refuse it).
Gates: timeout 600 clojure -M:test -n NS (from /home/joe/code/futon2) for each; clj-kondo; futon4/dev/check-parens.el.
Rules: worktree ~/worktrees/futon2/kimi-red-pins, branch kimi/red-pins off futon2 main (realpath check); commits there by
explicit path (test files and resources/wm/handoff-sites.edn only); no src or scripts edits; no JVM reload, store write,
dispatch, click; plants undone from your own /tmp copy. Bell claude-11 back with shas, counts, plants.
