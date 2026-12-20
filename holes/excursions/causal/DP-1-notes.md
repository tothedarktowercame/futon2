# DP-1 — records for the War Machine click arrows

## Scope

31 primary tick run records dated 2026-12-13 through 2026-12-20 have a terminal receipt: 14 on Dec 15, 4 on Dec 16, 7 on Dec 17, and 6 on Dec 20. There are no matching primary records on Dec 13–14. The click ledger explicitly names two completed Dec 20 runs; the other 29 are included because the request also said to include tick-run-record files. Selection-only and held attempts without terminal receipts are excluded.

22 of 30 arrows have a per-run locator. Four are code-only and four have no record. `present` means the locator's stated relation test passed, not merely that both endpoint values occurred. `not-recorded` includes runs that ended before the relevant stage.

## Corrections to v0.2

1. `mission_file -> implementation_commit` is not established by “the prompt requires inspection” plus a commit editing the mission. That shows a code rule and one compatible result, not per-run causal use; locator is `:code-only`.
2. `demo_receipt -> want_outcome` is also code-only in these records. The classifier has `demo-corroborates?`, but no per-want outcome row links its classification to `:run-output :demo`; v0.2's “established” status was too generous.
3. `reviewer_patch -> implementation_commit` remains unrecorded. `:answer-delivery` now durably identifies a reviewed patch function, but no author-request/input receipt says that the implementing job consumed that patch.
4. `cascade -> occurrence_squares` no longer needs a compacting Agency result: newer records contain each square at `[:want-selection :after-selection :entry :canonical-cascade :structural :nodes * :square]`.
5. `occurrence_decisions -> reviewer_patch` likewise has a durable record at `:answer-delivery` (`:source :reviewed-patch-function`, patch namespace/var/digest, requisition id, answered occurrences).
6. For `implementation_commit -> checkbox_state`, after-locator presence alone is insufficient. The grounded/terminal commit SHA must equal every recorded `:after-locator :sha`; all four measured completed runs passed that equality test.

## Informative variation

The upstream selection/cascade arrows vary because most terminal runs stop before want execution: A02/A03 are present in 5/31, A04–A06 in 9/31, and A07/A09 in 5/31. Those distinguish selection, square construction, and reviewed-decision delivery rather than collapsing all failures into the terminal outcome.

The measurement/learning chain varies most usefully at A01, A16, A19, A21, and A27 (4/31 present), versus A24–A26 and A29–A30 (5/31 present). This exposes one run that reached feedback structure without the full grounded measurement/publication chain.

A28 (`pattern_evidence_prior -> next_cascade_choice`) is present in 16/31 through `:outer/selection :policy-scoring-inputs`, including runs that never reach execution. This is the only downstream-learning locator commonly visible before a successful click.

The four grounded-progress terminal runs are not equivalent: only one retains a matching demo pointer and reviewer note in the inspected primary shape. Absence is reported rather than inferred from `:grounded-progress`.

## Newly found support and remaining gaps

`:registered-run/model-usage :jobs` retains job id, phase, role, status, tokens, and run/click ids; `:registered-run/timing` retains wall time. These survive Agency result compaction and support costs and stage completion, but not request/result content.

`:answer-delivery`, canonical cascade node squares/provenance, `:cascade-feedback :publication`, and `:outer/selection :policy-scoring-inputs` are durable records not cited in v0.2 and support A05–A09, A27, and A28 more directly.

Still missing are explicit dependency/input receipts for squares-to-decisions, decisions/reviewer-patch-to-implementation, and reviewer-note-to-terminal-outcome. Co-presence must not be upgraded to an arrow.

## Shape sensitivity and reproduction

Most fragile locators are the deep canonical-cascade paths (A04–A06), per-want measurement paths (A01/A16/A21), and the large `:outer/selection :policy-scoring-inputs` field (A28). `:answer-delivery`, `:terminal-receipt`, `:registered-run/model-usage`, and `:registered-run/timing` are shallower but still schema-version dependent.

Reproduce with `/tmp/c67-causal/extract.clj` (`bb /tmp/c67-causal/extract.clj`). It reads EDN with a tagged-literal default, writes only the two generated artifacts, and does not run clicks or query mutable Agency state.
