# DiagramProver DPO for cascade rewriting — adoption assessment

Decision: **use for one bounded structural-rewrite spike; do not make it a
canonical WM dependency yet.**  This assessment changes no Lean, Hazel or
Clojure alignment claim.

## Source receipt

Inspected against committed futon3c HEAD
`cb3a58309d4cc0fb3f03db6278cf70e0d103157b` on 2026-12-16.  The working
tree had unrelated modifications, but none under the four inspected source
paths or their three focused test namespaces.

| Named form | SHA-256 |
|---|---|
| `src/futon3c/diagramprover/rewrite.clj` | `b88c5d55d2be28194d55455fbfe7c8a0630769d0078c956616ee21b681a2b8e0` |
| `src/futon3c/diagramprover/matcher.clj` | `125121f3123c75653e71ee43d94fa3c2f65aa5b1dc3fe7433a215d80ad0334e2` |
| `src/futon3c/diagramprover/rule.clj` | `9569154635c7444e2747385848fd3b1061f85801e6600c4363eadd33114dbdcb` |
| `test/futon3c/diagramprover/rewrite_test.clj` | `36953a7c411053ef7c3e2795c90fde4bf80c15d933489c5037b5a60f18240194` |

The DPO implementation landed in futon3c commit
`07115ef8522396ab1fa8e757fb657f052b1cdcd8`.  It declares itself a Clojure
reconstruction of chyp's kernel.  The current upstream chyp master resolved to
`3d2848361e261b07a86daaacf70b2b4b018affcf`; no differential run against that
revision was found or performed here.

Focused verification command:

```sh
clojure -M:test \
  -n futon3c.diagramprover.rewrite-test \
  -n futon3c.diagramprover.matcher-test \
  -n futon3c.diagramprover.critical-pairs-test
```

Result: **14 tests, 31 assertions, 0 failures, 0 errors**.

Primary external references:

- chyp, the named upstream: <https://github.com/akissinger/chyp>
- Kissinger, *Chyp: Composing Hypergraphs, Proving Theorems*:
  <https://act2023.github.io/papers/paper25.pdf>
- Bonchi et al., *String Diagram Rewrite Theory II* (convex matches and
  boundary complements):
  <https://discovery.ucl.ac.uk/id/eprint/1520754/1/Bonchi_Rewriting_modulo_symmetric_monoidal_AAM.pdf>

## What the landed code actually claims

The operative clauses are quoted here so the assessment and any later spike
read one pinned interpretation.

1. Namespace contract, `rewrite.clj`: **“Pure double-pushout rewriting of open
   hypergraphs.”**
2. Rule application, `rewrite.clj`: **“Apply one match of a rule by double
   pushout. Returns the rewritten graph and the induced RHS match.”**
3. Relation, `rewrite.clj`: **“Return the lazy relation of all legal convex
   applications to graph.”**
4. Rule boundary, `rule.clj`: LHS and RHS must have equal domains and equal
   codomains; otherwise `make-rule` throws.
5. Match contract, `matcher.clj`: matches are total; the default search
   requires convexity; `convex?` additionally requires an injective match.
6. Explicit refusal, `rewrite.clj`: **“Rewriting modulo Frobenius is not
   supported”** when a matched boundary is not 1-in/1-out.
7. Critical-pair limit, `critical_pairs.clj`: **“Not a complete enumeration of
   partial hypergraph overlaps or a confluence proof.”**

This is a real executable DPO-like string-diagram rewriting kernel, not merely
a diagram renderer.  However, its concrete rule representation is narrower
than a generic span supplied by the caller.  The public rule is `(lhs, rhs)`
with equal ordered boundaries.  `dpo` derives the preserved interface from
those boundaries: it removes all matched LHS edges and interior vertices,
splits eligible boundary vertices, then embeds the RHS.  There is no explicit
caller-provided `K` object in an arbitrary span `L <- K -> R`.

## What it can buy the WM

For a cascade state already encoded as a typed open hypergraph, DiagramProver
can provide:

- all convex placements of a structural rule, rather than an arbitrary first
  match;
- a typed replacement which preserves the host's ordered external boundary;
- an induced match witnessing where the RHS landed;
- an empty relation when a rule is inapplicable;
- reversible rules via `rule/converse`, subject to the same matching limits;
- bounded exploration of descendant states and inclusion-overlap critical
  pairs, with bounded search reported as `:inconclusive` rather than false.

This fits the **enactment** half of a cascade reader: once a source-pinned
interpretation has established a legal coherent unit, a graph rewrite can
make its structural remove/preserve/add effect explicit.  It is especially
promising for the proposed “build out and retract together” closure work.

## What it cannot buy the WM

DiagramProver does not establish any of the following:

- that a pattern's IF/HOWEVER/THEN interpretation is faithful to its source;
- that several enabled occurrences form one coherent action;
- that a rewrite is preferred under G, or should be selected;
- that the predicted effect occurred in the external substrate;
- that an evidence receipt, operator constraint or residual is valid;
- that arbitrary semilattice sharing is soundly represented;
- that critical pairs are complete or the rewrite system is confluent;
- that Markov-category copy/discard equations are handled modulo their
  commutative-comonoid laws.

The last limitation is already documented by DiagramProver's own research.
The landed kernel is the SDRT-II regime: convex DPO for plain symmetric
monoidal categories.  `WS-B-causal-layer-spec.md` deliberately represents
copy/discard as explicit, canonically arranged generators.  That can run, but
is not rewriting modulo the comonoid equations.  A cascade encoding that uses
shared nodes or fan-out must not silently treat the kernel as quotienting that
structure.

## Bounded spike: decision gate

Build no production integration.  Add an offline fixture adapter for exactly
four examples:

1. **E1 chain:** rewrite one enabled occurrence and preserve the surrounding
   chain; re-observation supplies the next host graph.
2. **E2 witnessed group:** encode a diamond only with explicit copy/join
   generators and apply one reviewed co-application rule.
3. **E3 SET/FLIP conflict:** show that no joint rule exists without an ordering
   or conflict-resolution witness; two singleton rewrites remain possible.
4. **Alexander Hunts Point A→B:** encode only the state facts and occurrence
   boundaries present in the transcription, then demonstrate that the graph
   alone cannot manufacture stage B without its situated source binding.

Every spike rewrite must emit:

```clojure
{:source-state-digest ...
 :rule-digest ...
 :interpretation-receipt ...
 :match ...
 :preserved-boundary ...
 :removed ...
 :added ...
 :result-state-digest ...
 :residuals [...]}
```

Required falsifiers:

- mismatched LHS/RHS boundary is refused;
- non-convex placement is absent from `rule-applications`;
- an unmatched incident edge prevents illegal interior deletion;
- non-(1,1) boundary use returns the existing Frobenius refusal;
- reversing a rule restores an isomorphic graph only for a genuinely
  reversible fixture, not by assumption;
- an unpinned interpretation cannot invoke `dpo`;
- highlighted/narrative disagreement in the Alexander fixture survives in
  `:residuals` and is not changed by rewriting;
- a DPO result absent a post-enactment observation is structural output, not a
  successful WM action.

## Adoption ruling

**Use it for the spike.**  DiagramProver is already local, pure and capable of
making structural replacement inspectable.  Its relational match enumeration
and honest empty/inconclusive results fit the WM's evidence discipline.

**Do not yet use it as the cascade reader or closure theorem.**  Promotion
requires all four fixtures, the falsifiers above, a pinned differential check
against chyp for the same examples, and an explicit encoding/decoding contract
showing which cascade information is preserved and which is reduced.  Even
after promotion, DPO belongs downstream of clause interpretation and legal-unit
construction, and upstream of external enactment and re-observation.  It is a
structural transition checker, not another action-selection oracle.
