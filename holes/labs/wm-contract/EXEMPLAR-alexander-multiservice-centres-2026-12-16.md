# Alexander multi-service-centre language as a cascade-reader exemplar

Status: inspected exemplar; design evidence only.  It does not amend Lean,
Hazel, the O7 ruling, or the Clojure alignment claim.

## Source receipt

Joe identified two files in phone2's shared Downloads directory.  They were
read on 2026-12-16 through phone2's reverse-SSH endpoint and hashed before
inspection:

| Source | Phone2 path | Bytes | SHA-256 |
|---|---|---:|---|
| Paper scan | `/storage/emulated/0/Download/download.pdf` | 30,362,671 | `da15d43d1be30700b24ef3b009a7fac6382fdf14259a499a3d69ee418035cd09` |
| Provisional graph | `/storage/emulated/0/Download/pattern-language-graph.svg` | 61,382 | `926e67646a70f3eb7894ad7e5ba1ac5a5e22b9e31eecdaacbe7c663503ad6571` |

The 41-page PDF is an image-only scan headed **A Collection of Patterns Which
Generate Multi-Service Centres**, by Christopher Alexander, Sara Ishikawa and
Murray Silverstein.  The SVG was generated in a ChatGPT conversation and calls
itself a “provisional directed graph”; its legend says dashed arrows are an
“uncertain or shared-trunk reading”.  Consequently the PDF is the source and
the SVG is a refutable translation of it, not evidence that the paper itself
declares every drawn edge.

## What was observed

The paper presents the collection as a pattern language: individual patterns
plus rules for combining them to generate buildings.  Its later pages show a
network of patterns and then worked multi-service centres.  Each worked case
has both a building/design state and a lettered sequence of sketches; the
surrounding small graphs identify the patterns used at successive stages.
Thus a language is not read as “enact every reachable node”.  A particular
construction is a situated path through a larger reusable structure, and each
move is interpreted against the design produced so far.

Mechanical inspection of the supplied SVG found:

- 64 numbered nodes;
- 116 unique directed edges: 82 solid and 34 dashed;
- one root (`1`) and 19 sinks;
- an acyclic graph with maximum directed depth nine;
- large fan-out at pattern `4` (10 edges), and large fan-in at `63` and `64`
  (10 edges each).

These are properties of the provisional SVG, not yet claims about the source
paper.  In particular, its acyclicity does not prove that a live WM cascade
cannot recur across observations.

## The useful correspondence

| Alexander exemplar | WM reader hypothesis | What is *not* preserved |
|---|---|---|
| Complete pattern-language graph | selected fitted cascade | The SVG's edge meaning is not automatically WM dependency or precedence. |
| Site/program and current sketch | typed observation and particulars | Architectural judgement is not reduced to WM scalar evidence. |
| One lettered design move | one proposed coherent enactable unit | A paper sketch does not supply an executable effect function. |
| Changed sketch after the move | post-enactment observation | The paper does not provide our run receipt or B update. |
| Worked building sequence | reviewed cascade trajectory/exemplar | One successful trajectory does not make every subgraph coherent. |
| Dashed provisional edge | unresolved relation requiring evidence | Uncertainty is not permission to enact the relation. |

This supports the current reader design in three ways.

1. **Occurrence, not just pattern ID.** A pattern becomes a particular move
   only when bound to the current project state.  Reuse of the same pattern in
   another building is another occurrence.
2. **Plan plus repeated interpretation.** The larger language constrains and
   explains a sequence, but the next move is read from the changed whole.  It
   supports re-observation after an enactable unit rather than dispatching a
   whole reachable frontier blindly.
3. **Examples teach the reader.** The six worked constructions are positive
   trajectories.  Differences among their paths, and graph edges unused by a
   given construction, are essential negative evidence against treating the
   language graph as one fixed action list.

## Reproduction test before importing the lesson

Build an offline fixture from at least two of the paper's worked cases.  For
each lettered stage record:

```
current-state -> eligible pattern occurrences -> chosen occurrence/group
              -> stated design change -> next-state
```

The fixture passes only when a reader can reproduce the recorded next move
without being given the answer as its sole candidate.  It must also face these
falsifiers:

- reverse one solid SVG edge and show which source behaviour disagrees;
- treat one dashed edge as certain and require a source citation or refuse it;
- offer all descendants of the root as one action and reject the proposal;
- transplant a move from one building into another without rebinding its
  particulars and reject it;
- omit the post-move state and refuse to infer the next occurrence;
- preserve the same pattern ID across two cases while keeping the occurrence
  receipts distinct.

Disagreements must be attributed either to the SVG translation, our fixture
encoding, or the proposed WM reader.  We should not “repair” the paper to make
the reader pass.

## Bounded next step

Do not yet add this 64-node graph to the canonical WM tests.  First transcribe
one short worked sequence and one branching sequence from the scan, retaining
page/stage provenance, and compare them with E1 (chain), E2 (diamond), and E3
(conflict) in `DESIGN-reading-actions-from-cascades-2026-12-16.md`.  Only the
relations reproduced from source behaviour become candidate reader rules;
the rest stay exemplar-specific data.

