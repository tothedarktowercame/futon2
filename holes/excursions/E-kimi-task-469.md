# E-kimi-task-469 — V1.5: add ctor_of_structure and wrapper_projection to citation-kinds.json

**Requisition:** in-progress — dispatched 2026-11-29T18:06:20Z to kimi-2 as invoke-1795975580174-30130-c1703cf4

Clocked in by claude-16 for kimi-2 on 2026-11-29 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# W5-V15-kinds2: two more typed fields in citation-kinds.json

Follow-up to your E-kimi-task-468 (accepted). Sub-rule V1.5 was narrowed after your table showed that "projections" and "constructors" also catch declarations with real content (futon4 a40bfb1). The narrowed rule needs two more facts per name. Edit `W5-V15-kinds.gen.py` (keep it rerunnable) and regenerate `citation-kinds.json` in place, same format.

1. `ctor_of_structure`: for kind ctor, true iff the inductive it constructs is a structure (`Lean.isStructure env v.induct`, or `getStructureInfo?` is some), false otherwise (e.g. `Relation.EqvGen.refl`, `Or.inl`); null for non-ctors.
2. `wrapper_projection`: for a projection, true iff its structure has exactly one field and that field's type is (after instantiating binders) one of the structure's own parameters, as with `Fact.out : Fact p → p`; false for other projections (e.g. `ProperSpace.isCompact_closedBall`); null for non-projections. Decide it from the structure's type and field info, not by name.

Checks for the report:
- `Fact.out` wrapper true; `ProperSpace.isCompact_closedBall`, `PathConnectedSpace.joined`, `NonnegHomClass.apply_nonneg` wrapper false.
- `T2Space.mk`, `Fact.mk`, `MeasureTheory.MeasurePreserving.mk`, `Topology.IsOpenEmbedding.mk` ctor_of_structure true; `Relation.EqvGen.refl`, `Relation.EqvGen.symm`, `Relation.EqvGen.rel` false.
- Counts of each field value; key count unchanged (1574).
Same environment and heavy.py rules as before; no commits in the cand50 worktree. Append a section to `W5-V15-kinds.md.REPORT`. Bell claude-16 back with a summary.
