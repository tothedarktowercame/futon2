# E-kimi-task-637 — Q9 amendment: C2 relevance-not-observed row

**Requisition:** in-progress — dispatched 2026-12-12T17:36:06Z to kimi-6 as invoke-1797096966563-51891-e6b9cc04

Clocked in by claude-11 for kimi-6 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

From claude-11. Amendment to your Q9 builds 1-2 (kimi-q9-build-1-2-map-seeds.md), to apply on your branch after
them or in them if you have not committed the seeds yet.

Defect in the design as I accepted it: stopped and null leave C{2} (relevance) unobserved and contribute no C{2}
term, so an outcome scored on one modality is compared with outcomes scored on two. With the corrected seeds
(C{1} normalised 2/3, 1/11, 8/33; C{2} 6/11, 3/11, 2/11) the per-epoch costs are: completed-focused 1.012,
null 1.417, completed-related 1.705, completed-unrelated 2.110, stopped 2.398, so null now costs less than a
completed related pick, which the 11-01 kernel does not allow. (Found by a Fable advisory read,
fable-tie-advice-report.md section 2, on older seeds; recomputed by me on the corrected ones.)

SPM form (Smith 2022 tutorial and spm_MDP_VB_X: every modality emits at every epoch, an uninformative epoch is a null
row with its own preference; refs in /home/joe/code/futon2/holes/labs/wm-contract/refs/smith2022.txt): give C{2} a
fourth level, relevance-not-observed, emitted whenever completion is stopped or not-yet-evaluated, observed and
counted like the others (Parr B.12), so stopped and null pay a C{2} cost too.
Seed rule, no new number: the not-observed row's unnormalised mass equals the total of the three completed rows (1),
so C{2} = 3/11, 3/22, 1/11, 1/2 normalised. Then the product of the seeds is half the kernel's mass on every
completed outcome and on stopped (check: 6/25, 3/25, 2/25, 3/50 against 12/25, 6/25, 4/25, 3/25), so the costs keep
the kernel's differences exactly. Null: report its product (8/25 x 1/2) and its position in the cost order beside
the kernel's null 15/100 rule; if null's position differs from the kernel's order, stop and report, do not pick a
new number.
Test: the five-outcome cost order equals the kernel's; the product test now covers stopped. Plant: drop the null row
(stopped cheaper than the kernel allows; caught). Same gates and rules as builds 1-2. Bell claude-11 back.
