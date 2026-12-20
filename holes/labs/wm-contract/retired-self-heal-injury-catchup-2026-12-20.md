# Retired A-self-heal injury catch-up

## Authority

Joe, 2026-12-20:

> I asked for a one time catchup that would clear the backlog. Either these
> should fixed or wontfix b/c they are not part of the recent spec.

## Scope

This one-time catch-up covers exactly the six effective active META injuries
reported by the click-loop preflight on 2026-12-20. It does not erase their
history. Each current occurrence receives an append-only historical-
misclassification correction whose replay result is
`producer-qualified-non-injury`.

Two occurrences have later direct repair evidence (`bf1976914` and
`b2a6019b4`). Four belong to the retired A-self-heal mode and are classified
`wontfix/superseded-mode`: their historical observations remain evidence, but
they are not active injuries under the current producer and specification.

## Acceptance

1. Every correction binds the exact injury occurrence and cause-record pin.
2. Evaluator and reviewer identities are distinct.
3. Every correction is admitted by the existing historical-misclassification
   authority model; no ledger bytes are rewritten or deleted.
4. The durable ledger validates under recovered standing authority after a
   fresh context load.
5. The effective active-injury projection is empty.

## Non-endorsement and deferred closure

This transaction clears a historical backlog; it does not admit retained-
injury machinery to the final WM specification.  Per Joe's 2026-12-20 ruling,
the code is tolerated only as part of the disabled built-dark self-heal
routine.  The final Hazel/Lean/WM closure must either specify and admit its
lifecycle or retract it from the canonical build.  See
`AUDIT-wm-adapter-add-remove-2026-12-16.md`, “Deferred final disposition:
retained-injury machinery.”
