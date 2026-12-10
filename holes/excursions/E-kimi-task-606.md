# E-kimi-task-606 — Rehearsal D3: chain epochs score a repeated pattern from its chain counts, after a literature read

**Requisition:** in-progress — dispatched 2026-12-10T08:44:40Z to kimi-6 as invoke-1796892280851-50052-d858c56b

Clocked in by claude-11 for kimi-6 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

Rehearsal D3: a chain's later epochs score a repeated pattern from the counts its earlier firings leave (selection_canonical_g.clj epoch-step), after a literature read

Bell claude-11 back with a summary + commit shas.

Background: your report kimi-q12-tie-and-q9-discovery-report.md, D3 sections 1-3. The tie: with ambiguity 0 and the same want in every epoch, G = T*w - (1/4)*(unit firings), so a 1-pick 3-pattern cascade ties a 3-pick 1-pattern chain whatever the field. The scorer already computes the chain posterior Beta(1+n, 1) for a pattern repeated along a chain (counts-for, selection_canonical_g.clj:316-329, Lucy 2026-11-13), but epoch-step's chain branch (:476-479) scores pick k's units with fresh [1 1].

Base: futon2 main (name the sha; 13e317dcd or later). Branch k6/d3-chain-counts in ~/worktrees/futon2/kimi-6-d3-chain-counts (realpath -m; refuse a path inside ~/code/futon2).

Step 1, READ (no code), and write it into the report before building:
- spm_MDP_VB_X.m (/home/joe/storage/src/refs-external/spm/toolbox/DEM/): where the novelty term for a (and for b if present) is computed for future time steps of a policy. Are the counts it uses the current counts at every future step, or updated by the outcomes predicted at earlier steps of the same policy? Quote file:line.
- holes/labs/wm-contract/refs/: friston2017.txt, dacosta2020.txt, parr2022.txt, maisto2022.txt, hesp2021.txt. Search for any statement that beliefs about parameters are updated along a planned path (counterfactual or "sophisticated" learning within the horizon). Quote what you find, or say none found.
- Then say plainly which form the literature supports: (A) counts updated along the path within the horizon, or (B) current counts at every future step.

Step 2, BUILD only if Step 1 finds (A). If it finds (B), stop after Step 1, commit nothing, and report: under (B) the tie is structural in SPM too, and the discriminating evidence must come from somewhere else; say where you would look.
Build under (A), in src/futon2/aif/selection_canonical_g.clj only:
1. epoch-step's chain branch (:else, :465-481) passes, for pick k's units, the counts in (get-in ctx [:opts :pattern-counts policy]) instead of fresh [1 1]. A unit of pick k that is missing from those counts is a typed refusal (:epoch-refused with a reason naming the unit), never a [1 1] default.
2. The held/empty-action branch keeps [1 1] for stop-cand units (they do not fire; spm_MDP_VB_X.m:520-523). Say in the report that you checked this.
3. Update the counts-for comment and the epoch-step docstring with the literature cite from Step 1.
Tests (extend test/futon2/aif/selection_canonical_g_test.clj or a new namespace):
- A chain of three picks with one pattern: epoch 1 novelty at Beta(1,1), epoch 2 at Beta(2,1), epoch 3 at Beta(3,1). Write the three novelty values by hand from the novelty formula the code uses (cascade_observation_scoring.clj:293), in a comment, and pin them.
- The rehearsal's tie, rebuilt on the outer-menu fixture or a minimal synthetic menu: a 1-pick 3-pattern cascade and a 3-pick 1-pattern chain with equal per-epoch want no longer tie; pin both sums with the hand derivation.
- Missing unit: refusal, not [1 1].
- Plants, each restored from your /tmp copy, checked with cmp: (a) restore the [1 1] in the chain branch -> the novelty and tie tests fail; (b) default a missing unit to [1 1] -> the refusal test fails.
PRINT (read-only, the rehearsal's click-1 input as in your report): the 12-04 policy table under the fix: every policy's G and pi, the action, stopping's pi, and every remaining exact tie between policies with different first picks or different patterns.
Collisions: the R14 re-pin namespaces that require selection-canonical-g (chain-padding, chain-epoch-predictions, outer-select-one-benefit, selection-epoch-step, l5-9-selection-carriers): run each, list pins that move, and give each moved pin's new value with its hand derivation. Do not edit tests outside your new cases; list them for me.
Gates: clj-kondo, futon4/dev/check-parens.el, every test namespace that requires selection-canonical-g (list), failure list against main. Not to main; no click, reload, store write or dispatch; no edit under data/; no git checkout reverts, no stash; commit by explicit path.
