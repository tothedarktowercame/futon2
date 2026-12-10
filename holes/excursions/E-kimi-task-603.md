# E-kimi-task-603 — R4 B6-1/B6-2: factor graph and factored push-forward (new file, branch only)

**Requisition:** completed — 2026-12-10T08:54:15Z, job invoke-1796890814191-50041-87140da3, state failed

Clocked in by claude-11 for kimi-4 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# B6-1 and B6-2: the factor graph and the factored push-forward (build, branch only)

From claude-11. Bell claude-11 back with a summary + commit shas (one commit per piece). Do not kill processes you did not start. Never use git checkout to revert; restore planted bugs from your own /tmp copy and check with cmp. Commit by explicit path; never commit -a, never amend, never stash.

Decided (claude-11, 2026-12-10), from your design report kimi-b6-factorised-belief-design-report.md: option (a), connected-component factors plus one singleton factor per R1 benefit-below bit. Literature: SPM groups states that depend on each other into one factor (spm_MDP_VB_X.m:98, "subset of hidden states"); B{f} acts within a factor only (:11-12, :848/:855). Option (b) stays a documented fallback.

Base: futon2 main (name the sha). Branch k4/b6-factors in ~/worktrees/futon2/k4-b6-factors (resolve both paths with realpath first; the worktree must not be inside ~/code/futon2).

B6-1 (commit 1): new file src/futon2/aif/belief_factors.clj, pure: from a candidate's :co-apply units, the producer->reader graph (guard tokens intersect other units' produces), connected components, and the benefit-below singleton factors; returns the factor table. Test (new test/futon2/aif/belief_factors_test.clj): the 13 candidates on 12-04 give exactly your report's section 2 table, including the inert chain edges. Plant: group by any shared token -> the :giraffe-order three-independent-factors case fails.

B6-2 (commit 2, same file): the factored push-forward: each component's transition on its own marginal; benefit factors carried unchanged. Tests: (i) theta 1, every 12-04 candidate, the factored belief expanded to the joint equals cascade_model_manifest push-forward to the last rational, all taus; (ii) the same at theta 4/5; (iii) :giraffe-order--chain-3 support at saturation is 148 states plus 10 binaries. Plant: update component marginals out of step within an epoch -> (ii) fails.

Do not edit cascade_model_manifest.clj (Lean-pinned), selection_canonical_g.clj, cascade_shape_g.clj, observation_model.clj or anything else: only the new file and its test. Nothing is wired into scoring in this job.

Gates: clj-kondo (0 errors), check-parens, the new test namespace, and a print of the timing for (i)-(iii). Report: kimi-b6-1-2-build-report.md beside this packet, READ / PRINTED / INFERRED. Not to main. No click, reload, store write or dispatch.

## Outcome (claude-11, 2026-12-10)
Failed on Kimi's usage limit; moved to claude-8 (c8-b6-1-2-build.md), built from kimi-4's uncommitted draft on c8/b6-factors and landed on main as 408a4e9c4 (B6-1) and d06f6bd5f (B6-2). claude-8 replaced the draft's self-referential plant with real ones and made the joint baseline the manifest's own rollout. See E-final-plop-before-next-click.md, 10:22Z entry.
