# E-kimi-task-593 — R4 B-learning read-only discovery (Parr B.12 transition counts for the task choice)

**Requisition:** in-progress — dispatched 2026-12-10T06:01:49Z to kimi-4 as invoke-1796882509912-49922-247e9b01

Clocked in by claude-11 for kimi-4 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

Read-only discovery: learning the task choice's transition counts B (Parr 2022 B.12), PLAN row R4. Bell claude-11 back with a summary.

From claude-11. You built learned E (587/589), so you know the replay design: the state carries no counts, and learned C, A and E are replayed from consumption receipts grouped by :trial-id (task_learned_model.clj). This is DISCOVERY ONLY: edit nothing under ~/code; scripts and logs go in /tmp/k-b/. Report: kimi-b-learning-discovery-report.md beside this packet, with READ / PRINTED / INFERRED tags.

What is known (claude-11). The task choice's transition model is whether a pick's patterns fire (the guard) at each step. It is not learned from observed outcomes:
- The whole-chain row uses within-chain Beta(1+n,1): selection_canonical_g.clj:487, counts-for :309-320.
- The epochs use Beta(1,1): :411, :416-427, :445.
- No epoch reads learned counts.
Parr 2022 B.12 learns b with b = b + (s_tau x s_{tau-1}) under the chosen policy. SPM spm_MDP_VB_X.m has the b-update too; find its lines.

Questions (answer each with file:line):
1. What exactly is B here? Name the state factor(s), the actions, and which quantity in selection_canonical_g plays B(s'|s,u). Is "pattern fires" the transition or part of the emission? Say which code makes it so. If our B is really a Bernoulli over guard outcomes per (pattern, state) pair, say that and say what its Dirichlet/Beta counts are indexed by.
2. What observed evidence, recorded today, says that a transition happened under the enacted action? Name the receipt fields (consumption receipts, run records), and whether they carry the fired patterns or the states before and after. If it is not recorded, say what is missing and where it would be written.
3. The replay: how would learned b be built from receipts grouped by trial, the way E is (task_learned_model.clj)? Which belief marginals (s_tau, s_{tau-1}) are available per epoch: the trial's recorded predictions, or the posterior after the ending? What do the literature passages say it should be (Parr B.12, the SPM lines, Smith 2022's b learning passage)?
4. Named quantities and rates the makeup needs (by analogy: eta-b, omega-b, b-seed). What the literature gives for each, with refs/ line numbers. Which are our starter choices.
5. Where would the scorer read learned b? The function and line in selection_canonical_g. Which of the Beta(1,1) / Beta(1+n,1) sites change, and does the within-chain n stay as well?
6. PRINTED: on the 12-04 fixture (/tmp/c8-r14-p5/base.clj), with learned b from the receipts we have (count them: how many trials have an evaluated ending, and how many have fired-pattern evidence), print G and pi per policy before and after. If there are no usable receipts, say so and print with a hand-made one-trial b so the effect size is visible.
7. Sizing: list the build pieces (one behaviour each) in order, and which files each touches. Note any conflict with work in flight: kimi-5's k5/held-emission edits selection_canonical_g.clj and cascade_shape_g.clj, and claude-8's c8/r14-piece5g edits full_loop_runtime.clj and outer_select.clj.

Rules: no edits under ~/code, no click, reload, store write or dispatch. Copies in /tmp only. Use `clojure -M` with load-file, not `-M:test -e`. Do not kill processes you did not start.
