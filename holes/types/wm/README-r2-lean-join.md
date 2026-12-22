# R2 Lean join room — iteration 6 (the A term bound, B blocked on an operator ruling)

Files: `r2-lean-join-room.hz` (contract), `r2-lean-join-look.ndjson` (headless ops),
`r2-lean-join-transcript.ndjson` (the session's output).

## The gap

The Cascade Live page's R2 card ("Structured observation") counts one thing to fill
in: the Lean join **Forward model → Structured observation**, terms **A** and **B**,
class `term-present-not-imported`. The registry row is `:observe`
(`aif-equations.edn`), `:imports [:world :u :A :B]`, `:lean
Proof2.ObservationAtMachine.machineObservationLaw`; A and B are exogenous symbols at
R4, superseded at token/cascade grain by `:token-likelihood` and
`:co-application-kernel`. The receiving declaration passes `M` to
`ObservationProcess.observationAfter`, which uses `M.A` and `M.B`.

## What was done (A)

`Proof2/ObservationAtMachine.lean` (mathlib4, uncommitted) gains, on the
`machineStepAtCounts` pattern: `machineObservationLawAtCounts` — the observation law
at `withKernel M k`, the model whose A is the counted kernel — with
`machineObservationLawAtCounts_eq` (the instantiation), the bad case
`machineObservationLawAtCounts_absentKernel` (a refused kernel gives no law, no
default likelihood), and `withKernel_likelihood` ((withKernel M k).A =
tokenLikelihood k.rates). `lake build
DarkTower.WarMachine.Proof2.ObservationAtMachine` succeeds; every new declaration's
axioms are [propext, Classical.choice, Quot.sound], no sorryAx.

`futon3c/scripts/r2_lean_join_check.py` is the declaration-grain checker: from the
module's own `.ilean` it requires `machineObservationLawAtCounts` to reference
`KernelAtCounts.withKernel` and `withKernel_likelihood` to reference
`TokenObservation.tokenLikelihood`, and requires (negative control) that
`machineObservationLaw`, which reaches TokenObservation only transitively through
ObservationProcess, does NOT — so a module that merely imports the term's module
cannot pass. Certificate: `r2-lean-join-cert-717ba319e7c8a4a2`
(`~/storage/cascade-live/r2-lean-join/certificate.json`; the id hashes the stable
assertion only). It also records, as a fact and never a pass, that no declaration in
the module references the cascade-grain B kernel.

## What blocks B (the join stays open)

Which kernel is the machine's B, and at which action type U, is an open operator
ruling, not a Lean fact the stack can decide:

- `wm-joins/half-made-joins.md` (claude-27, 2026-11-30) Group 1 B: "QUESTION: which
  is the machine's B, and what is the action type U at which it is bound? All four
  joins stay half made until this is answered, whatever is done for A."
- `wm-joins/brief-B.md` (claude-14, 2026-11-30): the papers require B indexed by what
  the agent chooses; they do not choose between first-enabled (cascadeKernel,
  action = precedence list) and all-at-once (machineCoApplyKernelAtObservedInterpretation,
  no action index). "The choice for Joe." No ruling is recorded (minus40 has none).

Binding B here would answer that question in Lean. The edge class is the worst of
its terms, so with B open the R4→R2 join is honestly still
`term-present-not-imported` and the page's R2 marker stays — as the bell allows:
"if theory or operator ruling blocks the binding, keep the Hazel hole open and
report the exact blocker."

## B has a ruling now (recorded after this work)

The blocker above was real when this room was built, and it has since moved: a
decision is recorded (claude-27, 2026-11-30, at Joe's request) — **B is indexed
by the chosen candidate: the co-application kernel at the candidate's patterns**
(the per-candidate reading of brief-B, which keeps B dependent on the choice as
the papers require). The Lean for it is in progress (codex-7,
`Proof2/TransitionAtCandidate.lean`). The Hazel hole `r2_lean_b_ruling` stays
open until that Lean is committed; when it lands, the `:observe` row needs its
B binding and the generator trial before the R2 marker can honestly go.

## What was NOT done

- No registry change: the `:observe` row's `:lean` still names
  `machineObservationLaw`; a `:lean-term` A hint would mispoint (A is spelled
  `tokenLikelihood` only at the counted-kernel declaration, which the row does not
  name), and no B hint exists to give. Same posture as the R3 sibling
  (`machineStepAtCounts` exists; the R4→R3 edge and its row are untouched).
- Generator trial, pinned to the registry revision the published dag was generated
  from (futon2 `4e2714384`): **zero** registry edges move; R4→R2 stays
  term-present-not-imported. (Against the current registry, futon2 `4b6b137b5` at
  22:03, R19→R5 moves to imported — that is claude-14's registry commit, not this
  work.)
- The page is generated on access; nothing here changes its inputs, and the R2
  marker is expected to remain, truthfully.

## The contract

Holes `r2_lean_a_bound` and `r2_lean_certificate` are filled (true; the certificate
id). `r2_lean_b_ruling` — the operator's ruling on which kernel is the machine's B —
is left open. The session ends `open_holes: true` with exactly that hole, and the
room's state function says `"a-bound-b-open-blocked-on-operator-ruling"`. The room
states the checker's rule—an import without a declaration reference is not
consumption—but does not pretend to test it. The executable negative control is in
`futon3c/scripts/r2_lean_join_check.py` and is recorded in its certificate.
