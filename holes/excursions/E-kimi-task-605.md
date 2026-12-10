# E-kimi-task-605 — R19 C-a: C update mask and digamma preference per SPM; null-outcome READ

**Requisition:** in-progress — dispatched 2026-12-10T08:35:43Z to kimi-5 as invoke-1796891743540-50046-645e6e05

Clocked in by claude-11 for kimi-5 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

R19 C-a: the C update and the preference read follow SPM (task_learning.clj only), plus one READ question on the null outcome

Bell claude-11 back with a summary + commit shas.

Base: futon2 main (name the sha; e8fc84236 or later). Branch k5/c-rule-spm in ~/worktrees/futon2/kimi-5-c-rule-spm (resolve the path with realpath -m and refuse it if it is inside ~/code/futon2). Your previous report is the background: kimi-r19-c-learning-literature-report.md (Q1, Q3).

Decided (claude-11, 2026-12-10, from your report):
- The C update follows SPM spm_MDP_VB_X.m:1146-1159: an outcome adds eta to its class only where the current count is > 0 (the mask). A class seeded at 0 never accumulates.
- The preference the scorer reads from counts is SPM's :365 and :382: C = softmax(psi(c + 1/32)), psi the digamma function. This is the expected log preference under Dir(c), which plain c / sum c is not. It replaces c-preference's plain normalisation.
- The forgetting rate for C becomes 1 (no forgetting), as in SPM and Sajid 2021. Smith's reason for forgetting (eq. 34, smith2022.txt:626) is a belief that the world's contingencies change; C is what the agent wants, not a contingency. That is a makeup value change and is NOT in this job: advance-c-trial keeps reading :omega-c from the makeup, unchanged.

Work, in src/futon2/aif/task_learning.clj only:
1. advance-c-trial (:71-107): apply the c > 0 mask to the increment. Keep the throw on an unknown class. Keep the current :not-yet-evaluated rule (adds nothing) in this job; see the READ question below. Update the docstring: cite SPM :1146-1159 for the mask and say omega is a makeup field (SPM has none; the makeup decides).
2. c-preference (:125-140): return softmax(psi(c + 1/32)) over the classes. Write a private digamma (recurrence psi(x) = psi(x+1) - 1/x up to x >= 6, then the asymptotic series ln x - 1/2x - 1/12x^2 + 1/120x^4 - 1/252x^6). Keep the zero-total throw. Docstring cites SPM :365, :382 and says it is E[ln C] under Dir(c), renormalised.
3. Do not touch the scorer, the replay (task_learned_model.clj), the makeup, or outer_state.

Tests (new namespace test/futon2/aif/c_rule_spm_test.clj):
- digamma against known values: psi(1) = -0.5772156649015329, psi(1/2) = -1.9635100260214235, psi(10) = 2.251752589066721, to 1e-12.
- mask: counts {focused 55 related 35 unrelated 5 stop-the-line 5 nye 0}, eta 1, omega 1, endings [:focused :focused]: focused 57; a class at 0 receiving an ending stays 0 (write that case with a terminal class seeded 0).
- c-preference on {55 35 5 5 15}: compute by hand (show the five numbers in the test comment, from psi of each count + 1/32, then softmax); sum is 1 to 1e-12; it is not equal to {11/23 7/23 1/23 1/23 3/23} (print the difference per class in your report).
- Plants, each restored from your /tmp copy and checked with cmp: (a) drop the mask -> the stays-0 case fails; (b) return c / sum c -> the hand-computed c-preference case fails; (c) psi asymptotic series with the 1/12x^2 sign flipped -> the digamma case fails.

READ question (no code): the 24 :not-yet-evaluated receipts (ccb 0-23, run-ids 2026-10-29..11-05) and the null outcome that H1 stopping emits (selection_canonical_g.clj:296-298). Is there a field on a receipt, or on the click record, that tells an OBSERVED null outcome (an epoch whose emitted outcome was :ending/not-yet-evaluated under H1) from a click whose ending was simply never evaluated (absence)? Quote file:line for the fields you find, print the relevant fields of ccb 0, 11 and 23 from data/wm-learning/outer-state.edn (read only), and say what the code writes for each case today. The rule after this: an observed null outcome counts (SPM counts every outcome); an absent ending never counts ("absence must not read as a value").

PRINT (read-only, as in your Q4 script): 12-04 G / pi / action and stopping pi with C = c-preference(SPM-masked replay of the 29 terminal endings, omega 1, seed kappa * kit with nye 15), using the new c-preference. Compare with your (ii-b) row.

Gates: clj-kondo on task_learning.clj and the test; futon4/dev/check-parens.el on both; every test namespace that requires task-learning or task-learned-model (list them, run them, failure list against main). Not to main; no click, reload, store write or dispatch; no edit of data/ files; no git checkout reverts, no stash, commit by explicit path.
