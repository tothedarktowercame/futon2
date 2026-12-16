# DiagramProver in the three-layer War Machine

Status: design boundary for an executable spike; not an alignment certificate.

## Decision

Use the same construction protocol at all three War Machine layers:

1. represent the current, source-pinned situation as a typed open hypergraph;
2. obtain legal convex matches of admitted rewrite rules;
3. treat each legal rewrite result as a candidate policy continuation;
4. calculate `G` over those candidates at that layer;
5. select one candidate (or the explicit no-op/stopping candidate);
6. apply exactly that rewrite and retain its match as a construction receipt;
7. enact only at the action layer, then observe the external result before the
   next construction step.

This makes the three levels instances of one game rather than three unrelated
selectors:

| layer | host graph | candidate construction | selected result |
|---|---|---|---|
| task selection | current M/E/T/A and machine-condition observation | rewrites which bind an eligible task-selection cascade to that field | one task commitment, stop, or refusal |
| cascade construction | selected task plus available pattern/evidence graph | rewrites which add one coherent fitted pattern occurrence or sub-cascade | one extended planning cascade or stop |
| action construction | current planning cascade, current world observation, and enactment capabilities | rewrites which turn an enabled fitted subdiagram into a typed executable action | one action bundle, no-op, or refusal |

The name **action construction** is intentional. The machine is not choosing
from an unexplained enumeration of commands. It constructs legal actions from
the selected cascade and the current observation, just as the middle layer
constructs cascades and the outer layer constructs a task commitment.

## What DiagramProver contributes

At futon3c HEAD on 2026-12-16, `diagramprover.rule/make-rule` admits an
`lhs`/`rhs` pair only when their input and output boundaries agree.
`diagramprover.matcher/match-rule` finds legal matches, and
`diagramprover.rewrite/rule-applications` returns all legal convex DPO
applications. `rewrite/dpo` requires a total match and returns both the
rewritten graph and the induced RHS match.

That is useful at two distinct boundaries:

- **construction legality:** the proposed occurrence really matches the
  current graph and preserves its declared interface;
- **construction provenance:** the returned match identifies the exact host
  subgraph replaced and the exact result embedded.

It does **not** by itself show that the external action worked, that the chosen
candidate had minimal expected free energy, or that a pattern caused a later
benefit.

## Tactical receipt

Every application at every layer should emit one immutable receipt containing:

- layer and construction-step identity;
- host graph digest and observation/source digests;
- pattern/rule source digest and interpretation-record digest;
- concrete LHS match (vertex and edge maps);
- preserved boundary, removed image, and added image;
- every legal candidate result digest and its `G` components;
- selected candidate or typed stop/refusal, including tie handling;
- result graph digest and induced RHS match;
- residuals which remain open;
- for the action layer only, the proposed executable action digest followed by
  a separately recorded external enactment witness and next observation.

An operator turn which changes construction must enter the host observation as
a typed, source-pinned node/channel. Acknowledging or logging the turn without
showing a changed candidate set, `G`, selection, or refusal is not evidence that
the channel was read.

## Reading an action from a cascade

One-hop neighborhoods collect typed prerequisites and immediate consequences.
Two-hop neighborhoods expose candidate spines such as
`G -> posterior -> enactment` and the return edge
`enactment -> observation -> belief`. They do not mean "execute every reachable
node". A tactical action constructor should:

1. match the currently enabled fitted subdiagram;
2. construct all legal rewrite alternatives, including no-op where admitted;
3. score the alternatives by the action-layer `G`;
4. apply one selected structural rewrite;
5. dispatch the resulting typed action bundle;
6. re-observe before extending the action sequence.

## Global influence ledger

The same receipts can form a run-wide lineage DAG. Its nodes are source-pinned
observations and construction states; its edges are individual rewrite
occurrences, selections, enactments, and learning carries. This supports three
increasingly strong claims which must not be conflated:

1. **structural reachability:** a pattern occurrence lies on the recorded path
   to an action or later state;
2. **counterfactual sensitivity:** replaying the same pinned pre-state with a
   different legal rewrite changes the constructed candidate, score, or action;
3. **observed causal contribution:** an externally witnessed outcome changes
   after the selected action, under a declared causal design or comparison.

DiagramProver can check (1) and construct the alternatives needed for (2).
It cannot establish (3) from graph rewriting alone. That requires an external
observation plus a warranted comparison (randomisation, intervention, matched
replay, or an explicitly weaker causal claim). Pattern-to-benefit paths without
such a comparison remain `reachable` or `associated`, never `caused`.

## First executable spike

Use four fixtures:

1. the source-pinned Hunts Point A-to-B move;
2. the WM local path `R5 -> R6.posterior -> R16`;
3. the learning return `R6.posterior -> R17 -> later R6.posterior`;
4. one operator-turn pair where the typed turn is present/absent and a candidate
   set or score must change only in the present case.

For each fixture, require a positive match and these falsifiers:

- boundary mismatch refuses rule construction;
- non-convex or non-total match refuses application;
- dropping a declared residual refuses the interpretation/receipt even if the
  structural rewrite succeeds;
- executing all outgoing neighbors fails the action-construction test;
- treating a next-trial carry as a same-turn instruction fails scheduling;
- a fabricated, model-authored success record cannot satisfy external
  re-observation;
- removing the operator-turn node while leaving inference unchanged fails the
  operator-channel sensitivity test.

## Present limitation

DiagramProver derives the preserved interface from equal open-graph boundaries;
callers do not provide an arbitrary `L <- K -> R`. If evidence, residuals, or
operator-turn provenance cannot be represented as honest boundary/interface
data, keep them in the interpretation receipt and rewrite only the faithful
structural projection. Do not distort internal evidence into fake wires merely
to obtain a DPO check.

## Representation decision: wires, hypergraphs, and Arxana

The current DiagramProver is already more general than a wire-only graph.
`graph/add-edge` creates an ordered hyperedge from any vector of source vertices
to any vector of target vertices, and preserves arbitrary payload on vertices
and edges. The string-diagram presentation and equal input/output boundary rule
are the narrower parts.

Arxana's intended object is a recursive attributed hypergraph. A 'clusion has
named endpoint roles, provenance, evidence, standing, dynamics and convergence
policy; a hyperedge may itself be the endpoint of another relation. The present
DiagramProver kernel lacks four corresponding capabilities:

1. hyperedge-as-endpoint recursion (only vertices are edge endpoints);
2. role-labelled endpoints as identity, rather than position alone;
3. rewrite laws over attributed evidence/standing, not merely preserved payload;
4. an explicit caller-supplied interface `K` when preservation is not identical
   to the external open boundary.

Do not encode evidence or a residual as a fake causal wire. For the first spike,
use a **typed incidence encoding**:

- every Arxana content object becomes a DiagramProver vertex;
- every Arxana 'clusion becomes a typed relation-vertex;
- each named endpoint becomes a role-typed incidence hyperedge between the
  relation-vertex and its endpoint;
- provenance, standing and source digests remain attributed records, with the
  identity-bearing subset included in matching and the rest pinned by the
  interpretation receipt;
- a recursive 'clusion endpoint points to the relation-vertex representing that
  inner 'clusion.

This is not a lossy flattening if an encoder/decoder round trip preserves the
Arxana clusion key (type revision, ordered role-labelled endpoints, and asserted
identity content) byte-for-byte. The round-trip is the admission test; a graph
which cannot decode to the same clusion identities is refused.

### Extension sequence

1. **Adapter first:** implement the incidence encoder/decoder and test identity
   round trips, recursive endpoints, named roles, residual retention, and DPO
   rewrite on one WM and one Arxana fixture.
2. **Measure friction:** record which rule interfaces require internal
   relation/evidence objects to be exposed as the open boundary and which
   attributed constraints remain outside the matcher.
3. **Extend only at the demonstrated seam:** if honest rules repeatedly require
   it, add explicit span rules `L <- K -> R` and attributed gluing conditions;
   if incidence expansion itself prevents useful matching or critical-pair
   analysis, add a native recursive-hypergraph category behind a common rewrite
   protocol.
4. **Preserve the string-diagram engine:** it remains the efficient special case
   for genuine process/wiring diagrams and the Multi-Service Centre-style
   directional cascade. Do not replace it merely to obtain a more general name.

The target architecture is therefore one rewrite interface with at least two
faithful models: typed open hypergraphs for process wires, and recursive
attributed hypergraphs for Arxana. Shared receipts expose matches, preserved
interfaces and results; each model owns its own legality and gluing laws.

## G remains a separate obligation

DiagramProver can construct the finite legal candidate roster and prove how
each candidate changes the graph. That does not define `G` over a cascade.
For every layer, the evaluator must separately declare:

- the outcome variables read from the rewritten candidate graph;
- the preference distribution and horizon used at that layer;
- epistemic and pragmatic terms, their units and reductions;
- what residual/evidence attributes are visible to the score;
- a stopping/no-op candidate on the same numeric footing;
- falsifiers where two structurally legal candidates exchange rank when one
  declared observation or preference changes.

Until those are validated for R5, DiagramProver integration yields a checked
candidate constructor, not a faithful active-inference selector.
