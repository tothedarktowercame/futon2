# Alexander reader reproduction — first two fixtures

Status: design verification over transcribed traces.  This is not a Lean,
Hazel, or runtime certificate and does not greenlight canonical action wiring.

## Committed pointers

At futon2 HEAD, this report depends on these named forms:

- `DESIGN-reading-actions-from-cascades-2026-12-16.md` — cascade-reader
  contract and E1–E4;
- `EXEMPLAR-alexander-multiservice-centres-2026-12-16.md` — source receipt
  and import boundary;
- `fixtures/alexander-multiservice-centres-v1.edn` — two worked traces.

The source PDF and provisional SVG are pinned by digest in the fixture.  They
are not committed into futon2; therefore this report certifies the
transcription's shape and explicit residuals, not byte availability from a
fresh checkout.

## Reproduction result

Hunts Point supplies a seven-stage situated sequence.  Brooklyn supplies a
six-stage construction with two independent kinds of branching: a staged
expansion state and two site-crossing routes converging through two arenas.
For both cases the reader can reproduce the *form* of the paper's behaviour:

```
bound state
  -> one source-witnessed group of pattern occurrences
  -> described whole-design change
  -> re-read the changed whole at the next lettered stage
```

The test deliberately cannot reproduce a unique next group from pattern IDs
alone.  Site, climate, population, political constraints, slope, existing
shops, and the current sketch supply load-bearing particulars.  That refusal
is the expected result: graph reachability is insufficient to construct the
next action.

## Comparison with E1–E3

| Existing example | Alexander evidence | Consequence for the reader |
|---|---|---|
| E1 chain | Lettered stages impose a coarse before/after sequence. | Preserve stage order, but do not pretend patterns inside a stage form a total order. |
| E2 diamond | Brooklyn carries two routes and two development states; stages contain multi-pattern groups. | Branches may coexist and later converge, but a group needs a worked-example or other coherence witness. |
| E3 conflict | Hunts Point rejects the first site and explicitly subordinates Pattern 1 to a political constraint. | Applicability and reachability do not force enactment; HOWEVER/refusal evidence remains first-class. |

The paper adds a fourth case absent from the toy examples: **channel
disagreement**.  Its prose and adjacent highlighted mini-graphs sometimes name
different pattern sets.  The reader must keep `highlighted` and `narrative`
separate and return a residual; union, intersection, or preference for either
channel would be an unsupported repair.

## Falsifier outcomes

1. **All descendants as one action — rejected.** The worked cases use bounded
   stage groups and leave most of the language unused.
2. **Pattern ID as occurrence — rejected.** Patterns 2, 4, 7, 10 and others
   recur under different bindings and effects across the two cases.
3. **Next stage without changed state — rejected.** The prose justifies later
   moves from design facts established by earlier moves.
4. **Highlighted list is complete — rejected.** Hunts Point F names 25, 33
   and 40 in prose but not its highlighted list.
5. **Narrative list is complete — rejected.** Hunts Point G highlights 36 and
   51 without naming them in its closing paragraph.
6. **Printed numbering is silently repaired — rejected.** Brooklyn D and E
   retain apparent number/name discrepancies as residuals.

## Reader rule earned by the exemplar

An Alexander stage may enter the proposal roster as a reviewed-exemplar
co-application witness only when all of the following are pinned:

- case and stage identity;
- current-state particulars;
- occurrence bindings, not bare pattern numbers;
- the evidence channel used (`highlighted`, `narrative`, or both);
- the described state change;
- every disagreement or missing statement as a residual.

It does **not** establish that the group is executable by the WM, that the SVG
edge direction means action precedence, or that an analogous unreviewed group
is coherent.

## Finite next decision

The exemplar resolves the re-observation question in favour of one selected
coherent stage/unit followed by a fresh read of the whole.  It does not resolve
how to select among several simultaneously legal units.  That remaining
decision belongs to the action trial (and, later, the bounded OpenSpiel spike),
not to graph traversal.
