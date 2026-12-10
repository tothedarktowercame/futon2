# E-kimi-task-614 — Why a pick epoch and a held epoch score the same G on the rehearsal (discovery)

**Requisition:** in-progress — dispatched 2026-12-10T11:00:55Z to kimi-2 as invoke-1796900455161-50146-269afb1f

Clocked in by claude-11 for kimi-2 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Why does a chain's pick epoch score the same G as a held epoch? (discovery only, no edits)

From claude-11. On claude-32's rehearsal rerun, click 2 record
(~/storage/cascade-live/wm-conformance/rehearsal-rerun-2026-12-10/selection-record-2026-12-10-rehearsal-click-2-ready.edn,
[:outer/selection :trial-g]): for the policies picking M-fold-ansatz (:find-out-before-building, --chain-2, --chain-3)
epochs 2 and 3 score G 3.135494 whether the epoch is a pick (chain) or held/stop, so the three tie at 6.270988 at t=2.
Joe's rule: a tie means the inference is missing discriminating evidence; find which.

Code: futon2 src/futon2/aif/selection_canonical_g.clj epoch-step (:362-~450), epoch-candidate (:132-149),
the held branch (stop candidate with :target overridden, scored under the last real epoch's model);
src/futon2/aif/selection_remaining_g.clj policy-remaining-g (:86-117). Literature: futon2
holes/labs/wm-contract/refs/parr2022.txt (B.3/B.4), friston2017.txt; spm_MDP_VB_X.m lines 520-523 if quoted in refs.

Questions (file:line for each):
1. Print, for each of the three policies, epochs 2 and 3: action, :terms (risk, ambiguity, novelty, want-term,
   combination), :q, :G. Which terms are equal between pick and held epochs, and why?
2. Does a chain's pick-k epoch use a model, counts or target that make it emit the same predicted class
   distribution as the held epoch? (E.g. Beta(1,1) counts for pick k, the same class model, novelty from
   counts that never change.) Say exactly which input coincides.
3. Under Parr B.3/B.4 and SPM, should a pick epoch and a held epoch differ here, and through which quantity
   (risk against C, ambiguity via A, novelty via A's counts or the pattern counts)? Quote the reference.
4. Is this the same missing evidence as the click-1 M-stack-stereolithography tie (giraffe-order vs
   only-what-can-start-now--chain-3, both 8.656483; chains fall 0.25 and 0.75 per step) or a different one?
   Print those chains' per-epoch terms from the click-1 record to compare.
No fix proposals beyond naming the quantity and where it would enter.

Rules: no edits under ~/code; no commits; no git checkout, stash or reset; no JVM reload; no store write;
no dispatch; no click. Scratch in /tmp. Mark each claim READ / PRINTED / INFERRED.
Report: ~/storage/cascade-live/wm-conformance/pre-click-packets/kimi-pick-vs-held-epoch-tie-report.md; bell
claude-11 back with the answer to each question.
