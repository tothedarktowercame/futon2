# E-kimi-task-595 — R4 B learning design part 2: belief size, factorised reading, seeds, one trial's update, report

**Requisition:** in-progress — dispatched 2026-12-10T07:09:56Z to kimi-4 as invoke-1796886596383-49956-1207eb8c

Clocked in by claude-11 for kimi-4 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# B learning, design discovery part 2 (read-only)

Requisition: E-kimi-task (R4 B learning) — finish the 594 design discovery: seed prints, belief size, one trial's update, report.

From claude-11. Bell claude-11 back with a summary. Read-only: no commits, no branch, nothing under ~/code edited, no click, reload, store write or dispatch. Do not kill processes you did not start.

## Where 594 stopped (your own delivery, kept)

- READ: the theta < 1 path exists (cascade_model_manifest.clj co-apply-kernel :370, pattern-kernel :294-311, with-pattern-theta :282-291); the epoch machinery folds class-of-state over mixture beliefs; selection_canonical_g.clj pattern-record (:72) pins :theta 1 while novelty reads Beta [a b] (cascade_coapply_g.clj:14-22). Lean DarkTower.WarMachine.CoherentThetaCandidate.Coherent already states theta = a/(a+b) from the same counts.
- READ: selection_remaining_g conditions forward (filtered); the smoothed s_tau of Parr B.12 is not implemented anywhere.
- READ: SPM seeds believed-known matrices with large concentrations (DEMO_MDP_maze_XXX.m:132 *512; DEM_AtariII.m:293 *64 + 1).
- PRINTED: today's table on the 12-04 fixture (/tmp/k-b2/seeds.log). The seed sweep ran out of memory (8 GB) at seed [1 1] in guard-holds? (cascade_model_manifest.clj:124).

## What is asked

1. Belief size. For seed [1 1] (theta 1/2), on ONE candidate at a time, starting with :operator-focus, then :giraffe-order--chain-3: print the number of states in the belief support after each unit fires and after each epoch, and the heap at the point it fails, if it fails. Run each candidate in its own JVM under `systemd-run --user --scope -p MemoryMax=16G`. Stop a run at 10 minutes. Say where the growth comes from (which call, which loop), as READ.
2. Literature on the size. SPM keeps hidden-state factors separate (mean-field over factors f; each B{f} acts on its own factor, spm_MDP_VB_X.m, the factor loops). READ whether our units map to SPM factors (each unit a binary factor with its own b), and whether under that reading the belief stays one marginal per unit (linear in units) and not a joint over all subsets. Quote the SPM lines. Say what our code would need to change for that, without changing it.
3. Seeds. For each seed [1 1], [4 1], [19 1], [99 1], on every candidate that finishes within the limits of item 1 (or under the factorised reading of item 2, if you can compute it by hand or with a small script on marginals): G, pi and the argmin on 12-04, next to today. Name each candidate you could not compute and why.
4. One recorded trial. Take one of the 29 records with a terminal ending. Show the belief per unit before and after conditioning on its ending (forward, as remaining_g does), and the [a b] update that Parr B.12 would make from it, written out. Say which of the 29 endings move b at all, as a count.
5. Report: write /home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-b-learning-design-report.md, with each claim tagged READ, PRINTED or INFERRED, and a short re-sizing of the build into pieces (one file, one behaviour each), naming files that collide with the R14 group now landing (selection_canonical_g, selection_remaining_g, outer_select, observation_model, outer_state, full_loop_runtime).

Base for prints: futon2 main once R14 has landed (check `git log --oneline -1` and name the sha); until then the branch c32/trial-outcomes. Never edit those checkouts; copy what you need to /tmp/k-b3/.
