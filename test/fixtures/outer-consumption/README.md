# Completed-run consumption witness

These are copies of the durable outer state (click-count 0, pending f74df9cc),
its Makeup migration evidence, and the actual f74df9cc record. The two run
stream events and the history-index row are retained verbatim from the live
publications. The Giraffe directory is the pending selection's original
verified snapshot. Tests copy these files into a temporary directory before
reading or mutating any of them. They use the existing frozen click-51 outer
observation from ../q6-reselection/preview.edn as the subsequent observation.

No source record, index, ledger or live state is mutated. The classified-arm
control modifies the copied record and republishes its SHA; the tamper arm
modifies it without republishing the SHA.

Lean correspondence is unchanged: R20Step.Observation.endingClass admits
CTauClassPreference.EndingClass.notYetEvaluated; R20Step.endingDelta contributes
zero evidence, advanceC decays C, advanceStateCounts and advanceGainCounts
retain their ordinary update rules, and step increments runId. This packet
implements the previously missing completed-run adapter, not a new Lean rule.

Makeup history (2026-12-12). The pending selection is pinned to makeup 4928...
(pre-precision). Two one-shape migrations, each written by the code's own
outer-state/migrate-makeup-pin + write-makeup-migration!, take it to the
current makeup: 4928 -> f312 (:precision-extension, receipt 59a7..., backup
pre-r20-d8f86776) and f312 -> e596 (:learned-rate-extension adding :eta-e
:omega-e :e-seed with the live makeup's values, receipt 2caf..., backup
pre-r20-59a7c7bf). check-pending-makeup! accepts the pending only by
following that receipt chain.
