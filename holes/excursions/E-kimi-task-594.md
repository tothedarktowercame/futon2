# E-kimi-task-594 — R4 B learning second discovery: transition read from the same counts as novelty; non-circular evidence

**Requisition:** in-progress — dispatched 2026-12-10T06:12:52Z to kimi-4 as invoke-1796883172115-49925-ecc183bf

Clocked in by claude-11 for kimi-4 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

Read-only design: B learning that learns from outcomes, not from its own predictions (R4, second discovery). Bell claude-11 back with a summary.

From claude-11. Your 593 report is accepted as the map. One finding in it changes the plan: the six pieces as sized would not learn from outcomes.

Why. At theta 1 the transition is deterministic (selection_canonical_g.clj:149-152). Replaying a trial recomputes the same firings from the pinned facts, so every unit that fired is counted as a success, every time, whatever the ending was. The counts would grow in one direction only. The evidence would be the model's own prediction. B.12 counts posterior beliefs after the outcomes (parr2022.txt:12697-12699; SPM x{m,f} after the trial's iterations). Those differ from the prediction only if the transition is uncertain.

What the literature does (READ by claude-11): SPM reads the transition FROM the counts. spm_MDP_VB_X.m:306 sB = spm_norm(b), and :319 wB = spm_wnorm(b), the novelty, comes from the same b. Our code has two separate things: the transition at theta 1 (certain), and novelty from Beta(1,1) counts (uncertain). That is inconsistent. The docstring at selection_canonical_g.clj:15 records an older ruling: theta 1 and Beta(1,1) are fixed defaults ("We don't need it to self-improve"). Joe's 2026-12-09 ruling (futon2 CLAUDE.md, I-AIF: every named quantity implemented and learned as in the literature) supersedes it for B. Note that line in your report as owed for rewriting. Do not edit it.

Questions (READ / PRINTED / INFERRED; file:line; edit nothing under ~/code; scripts in /tmp/k-b2/):
1. The consistent port. The firing probability of unit u is E[theta_u] = a/(a+b) from the same counts the novelty reads. Where does theta enter the transition code (cascade_model_manifest enabled-frontier / fired-units)? Is a theta < 1 path already there? The docstring says theta is a "documented default", so find whether theta is a parameter anywhere (Lean: PatternTheta*). What would a stochastic co-application step produce: a belief over token states (a mixture) in place of one state? Does the emission and epoch machinery (class-of-state, the :benefit-below mixture path) already accept a mixture belief? (It does for R1 below: observation_model.clj:266-269.)
2. The seed. With seed [1 1], E[theta] = 1/2, and every prediction changes. Today's behaviour is theta 1 with novelty from [1 1]. No single seed reproduces both, which is the inconsistency. PRINT on 12-04 (/tmp/c8-r14-p5/base.clj) the G and pi of every policy, and the argmin and action, for seeds [1 1], [4 1], [9 1], [19 1] and [99 1] under the consistent port (transition and novelty from the same counts), next to today. Say which seed keeps the current action, and what the literature says about seeding b when the transitions are believed known (SPM demos seed b as B times a large concentration; find a passage or a demo line, e.g. Smith 2022 on b or d seeding, or the SPM DEM demos in ~/storage/src/refs-external/spm/toolbox/DEM/).
3. The observation. With an uncertain transition, the posterior over the token trajectory given the observed ending class differs from the prior. Example: an ending of :unrelated or :stop-the-line is evidence that the pick never reached [pick :can-begin], so the units that would have produced it likely did not. condition-on-class (observation_model.clj, R14 5a) conditions an epoch belief on a class. Show on one recorded terminal trial (live state copy; there are 29 terminal endings) how the posterior per unit fired / not fired moves from the prior, and what b update B.12 then gives. PRINT the before and after counts for that trial's units. Is there evidence that is not circular in the 29 terminal endings? Count how many endings would move b at all.
4. With conditioning, which marginal is s_tau (the smoothed posterior at each epoch given all endings in the trial) and does selection_remaining_g already compute it for the click-t G? Same object or different?
5. Re-size: the pieces in order (one behaviour each), the files touched, and which ones must wait for the R14 joint landing (kimi-5 k5/held-emission on selection_canonical_g.clj and cascade_shape_g.clj; claude-8 c8/r14-piece5g on outer_select.clj and full_loop_runtime.clj).

Report: kimi-b-learning-design-report.md beside this packet. No click, reload, store write or dispatch; copies in /tmp only; `clojure -M` with load-file, not `-M:test -e`. Do not kill processes you did not start.
