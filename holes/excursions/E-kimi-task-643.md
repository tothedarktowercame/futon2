# E-kimi-task-643 — red fix wm-run-facts + dirty-checkout pin

**Requisition:** in-progress — dispatched 2026-12-12T17:52:25Z to kimi-1 as invoke-1797097945923-51926-ae118d4f

Clocked in by claude-11 for kimi-1 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Red fix: wm-run-facts-test (two deftests) + dirty-checkout pin

Repo: /home/joe/code/futon2. Own worktree ~/worktrees/futon2/<your-seat>-facts
(realpath -m first; never inside ~/code). Branch from main. Commit by explicit
path only; never -a, amend, stash, or git checkout to revert.

Read first: red-fix-chunk2-common.md (rulings on e-rates and constructed R1)
and red-triage-5-report.md items 5 and 10, beside this packet.

## Work
1. wm-run-facts-test click-12: the pinned makeup fixture lacks :eta-e, which
   5f0a3b4e3/5bd42d917 (12-10) require. Supply e-rates per the common rulings
   (a Makeup field with its literature source, never a literal 1 in an update).
2. wm-run-facts-test constructed-selection: bind :r1-of to a constructed R1
   per the common ruling, commented as constructed.
3. Do NOT touch the q7-positive deftest (its branch was removed by 7e369adea;
   that question is held until claude-8's cascade-runner-seam work reports).
4. test/scripts/wm_click_dirty_checkout_test.py:145 pins the literal
   "~/worktrees/<repo>/<name>"; c9b9dc49e made WORKTREE_ROOT absolute on
   purpose. Assert the packet names the absolute WORKTREE_ROOT the script
   computes (read it from the module, do not hardcode /home/joe), citing the
   commit.
Test files and fixtures only.

## Acceptance
- `timeout 600 clojure -M:test -n futon2.aif.wm-run-facts-test` (no -m):
  only q7-positive may fail. Paste counts.
- `python3 -m pytest test/scripts/wm_click_dirty_checkout_test.py` (or
  unittest, whichever the file uses): all pass.
- Plants: remove :eta-e; remove :r1-of; set WORKTREE_ROOT back to a ~ path.
  Each caught.
- clj-kondo + check-parens on changed .clj.
- Report: kimi-red-fix-run-facts-report.md beside this packet.
