# M-f11-find-production-successor — OPEN — repair-024 successor

> **Closed 2026-11-08 (already done).** F11's applied-find acceptance and the fresh 24-pattern observation were recorded, and repair-024 was given a durable typed terminal failure (`:repair-unresolved`, no successor link published); both checklist boxes were already ticked. Evidence: futon2 `4c0d4f663`, `c8c652302`, `da696a8d0`; `holes/labs/M-f11-find-production-successor/acceptance.edn` (6 scenarios, 6 F4 passes, 0 drift mismatches) and `successor-disposition.edn`. Checked by f2 in the closure pass (claude-6, FIX/WONTFIX sheet).

**Status:** CLOSED — DONE — closed 2026-11-08, see the closure note (was: OPEN — first continuous-backlog item)

Authority: Joe directed the commissioned WM backlog to run continuously on
2026-09-12. Claude-15's in-lane disposition makes this ordinary F11 work item
the distinct production-shaped successor for
`repair-attempt-024-feature-card-missing-or-invalid`; it does not relax F11.

## Objective

Complete worklist row `:F11` at its applied `find` interface. Implement the
evidence-producing finder and state its laws in Lean, witness every law on a
real find over the committed 24-pattern library, and discharge or amend the
`find` sorry formerly anchored at `DarkTower/WarMachine/Holes.lean:264`.

The implementation must follow Joe's recorded choices without silently
substituting weaker readings:

- F2 checks acknowledged-clause, route, and as-of content against an
  independently supplied expectation;
- F3 carries a distinct citation datum (exact pattern text provenance or an
  authored descent);
- F4 uses reading C: an externally supplied zero-mass designation, with an
  empty applicable designation reported as vacuous rather than discriminatory.

Accumulated F11 progress and original acceptance in
`holes/labs/wm-contract/worklist.edn` remain authoritative.

## Acceptance

- Reconcile the F2 falsifier against current library state.
- Supply a conformant implementation at the applied interface.
- State F1–F4 in Lean and witness each on a real find over the committed
  library.
- Discharge or amend the `find` sorry.
- Run the same gates as F12, including focused Lean builds, negative controls,
  pointer checks, clj-kondo for scripts, and paren checks.
- Preserve unrelated work and report any residual limitation without calling
  it success.

## RUN4 claim boundary

The run must persist its G/selection, cascade, enriched wiring, holes,
validator results, source and artifact digests. This is runtime validation
only; `:lean-attestation :suspended-vocabulary` remains explicit.

Repair-024 is resolved only after this mission's ordinary gates produce strict
durable terminal evidence. A failure—especially
`:feature-card-missing-or-invalid`—leaves repair-024 awaiting validation and
stops the continuous loop.

## Open holes

### Bounded reconciliation repair, 2026-09-12 — COMMITTED 2026-09-13 under repair-attempt-001

Committed by claude-15 as the r3 full-loop author (independent reviewer
codex-24), after re-running every stated gate: kondo 0/0, parens OK, focused
tests 3/38 green, `bb f11_f2_reconcile.bb --negative` PASS
(:clause-text-differs rejected), positive reconciliation 96 receipts / 0
differing / no structural differences, and `flip_readiness_check.bb` PASS —
the gate that blocked this parcel on 2026-09-12 has since been repaired, so
no exemption is claimed. The parcel was authored in the F11 lane; this
commit records validation and inclusion, not re-authorship. F1–F4, the Lean
witnesses, and repair-024 resolution remain open below.

Original parcel description (2026-09-12):

The F2 reconciliation script now delegates to the pure
`futon2.aif.find-reconciliation` module. Comparisons join scenario
(treatment/disposition), round, and pattern identities instead of zipping by
position and silently skipping missing receipts. Reports enumerate missing
and duplicate scenario/round/receipt identities. Any such structural difference
prevents a line-coordinates-only classification; ordering alone changes nothing.

Validation: the focused `futon2.aif.find-reconciliation-test` namespace passes
3 tests / 38 assertions using the committed 24-pattern, 96-receipt record.
Controls remove scenarios, rounds, or receipts and duplicate scenarios or
rounds in both comparison directions, alongside a clause-text mutation.
The existing `bb f11_f2_reconcile.bb --negative` control passes. clj-kondo
and `futon4/dev/check-parens.el` pass for the script, module, and tests.
Read-only comparison of the current sibling pin against the committed live
record observes 96 receipts, zero differences, and no structural differences.

The required pointer check passes: 4006 pointers scanned, zero unresolved.
The earlier nine stale control-stage references were repaired separately in
`46ab6c0d`; this parcel changes no pointer gate or control-stage record.

The subsequent broader `p4ng/empirics-futon/negative_controls.sh` run exits 1
at its flip-readiness positive control. Direct `bb flip_readiness_check.bb`
confirms two mismatches: the committed Markdown verdict block and sidecar
still include `:figure5-partials` among blockers, while the live derivation
does not. This separate generated-artifact reconciliation remains unresolved;
the parcel is uncommitted and no gate exemption is claimed.

This parcel repairs the reconciliation interface only. It does not discharge
F1–F4, amend Lean, complete production-finder acceptance, or resolve repair-024.
No Lean witness or dependency changed, so focused Lean builds and their
negative controls remain part of the outstanding acceptance work below.

- [x] Complete F11's ordinary acceptance and persist its runtime validation evidence.
- [x] Publish the strict successful successor link for repair-024, or retain the typed failure without resolution. (retained typed failure without resolution: `holes/labs/M-f11-find-production-successor/successor-disposition.edn` records that no independent replay receipt exists, so no strict successor link is published and repair-024 stays unresolved)

### Applied-interface acceptance receipt, 2026-09-22

The runtime finder now exposes `find-receipt/applied-find`: one call executes
the existing F1--F4 validator and returns a content-addressed
`:wm/find-applied-receipt-v1` binding the interpreted input, captured repository,
external F4 designation, validated result, and one explicit witness per law.
Exact replay is tested. This is a substantive acceptance seam, but it does not
close either task above: the full committed 24-pattern run, persisted ordinary
gate packet, Lean `find` discharge/amendment, and repair-024 successor judgment
remain outstanding.

### Fresh 24-pattern applied observation, 2026-09-22

`holes/labs/M-f11-find-production-successor/run-applied-acceptance.sh` executes
the genuine `find-snatch/-main` applied interface against futon3's committed
Snatch library in an isolated temporary layout, so its fixed output path cannot
rewrite the sibling repository. The retained result covers 24 patterns, 34
rounds in six scenarios, all six F4 checks, and zero drift; its digest exactly
matches the independently pinned fixture. `acceptance.edn` binds those counts,
the library revision, and all three output digests.

This closes the missing fresh runtime observation. The conformance gate now
reads the amended opaque applied signature and `F11AppliedConformance`, binds
its source pins to the retained 24-pattern run, and has planted controls for
signature drift, source drift, `sorry`, declaration loss, F4 violation, and
determinism. Those controls pass, as do the focused Lean build and the existing
F11 carrier controls. The old remainder probe is a historical pre-ruling
classifier for `def find ... := sorry`; it is superseded by this applied gate,
not counted as a test of the amended signature. Ordinary F11 acceptance is
therefore complete. The separate repair-024 successor disposition is unchanged.

## Acceptance checklist (2026-09-30)

- [x] F11's applied-interface acceptance and fresh 24-pattern observation are recorded with runtime validation evidence. (evidence: §Applied-interface acceptance receipt and §Fresh 24-pattern applied observation)
- [x] Repair-024 has either a strict successful production successor link or a durable typed terminal failure that explicitly leaves the repair unresolved. (durable typed terminal failure: `holes/labs/M-f11-find-production-successor/successor-disposition.edn`, disposition :repair-unresolved, kind :typed-terminal-failure, successor-link :none-published)
