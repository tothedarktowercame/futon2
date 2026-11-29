# E-kimi-task-468 — V1.5: build citation-kinds.json (Lean declaration facts for all cited names)

**Requisition:** in-progress — dispatched 2026-11-29T17:22:14Z to kimi-2 as invoke-1795972934765-30095-d2d5923a

Clocked in by claude-16 for kimi-2 on 2026-11-29 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# W5-V15-kinds: build citation-kinds.json (data table only; no printer change)

Goal: a data table giving, for every library or project declaration the paper printer may cite, the facts Lean itself records about it. Sub-rule V1.5 (futon4 endgame subrules.tsv) will later decide from this table which citations are not printed. This packet builds the table and a rerunnable generator, nothing else.

## Input names
The union of
- every key of `~/worktrees/mfuton-share/claude16-cand50/data/lean/lean-to-tex/apm-proofs/citation-readings.json` (1525 keys), and
- column 2 of `~/notes/claude-16/coord/gen6/V13-missing-final.tsv` (88 names).
De-duplicate. Expect roughly 1600 names.

## Generator
Start from your own `W5-V15-discover.template.lean` / `W5-V15-discover.gen.py` (same directory). Make one Python driver `W5-V15-kinds.gen.py` that takes a name-list file and writes the JSON, so it can be rerun when names are added. Per name, emit:
- `kind`: theorem / def / ctor / recursor / opaque / axiom / quot / inductive / unknown (from `env.find?`);
- `class_ctor`: true if a ctor of a class;
- `projection_of`: structure name if `env.getProjectionFnInfo?` is some, else null; also mark class fields reached through a `...Class` parent (e.g. `ContinuousMapClass.map_continuous`, `NonnegHomClass.apply_nonneg`, `Fact.out`): say how you detect these, typed, not by name;
- `aux`: "noconf", "auxrec", "matcher" (`Lean.Meta.isMatcher`), "internal" (`Name.isInternal`, `_proof_N`, `match_N`, aux lemmas), or null;
- `norm_cast`: list of up/down/squash, possibly empty; `coe`: bool; `simp`: bool;
- `module`: the module the declaration is defined in (`env.getModuleIdxFor?` -> `env.header.moduleNames`), e.g. "Mathlib.Tactic.Module";
- `instance`: bool.
No reading, no decision about printing: facts only.

Output: `~/notes/claude-16/coord/gen6/citation-kinds.json`, `{"<name>": {...}, ...}`, keys sorted, written with `json.dumps(d, indent=1, ensure_ascii=False, sort_keys=True)` plus a trailing newline. Names that do not resolve get `"kind": "unknown"` and are also listed in `W5-V15-kinds.unknown.tsv` with a guess at the module that would have to be imported.

Imports: `import Mathlib` plus the ConstructionTargets modules in your discovery template; run from `~/worktrees/mfuton-share/claude16-cand50/tools/apm-lean` (Mathlib oleans built there; bump-rename is broken at PointWedgeQuotient.lean:131/135, do not use it). Run Lean only through `python3 ~/notes/claude-16/coord/heavy.py 2 lake env lean <file>`. Delete scratch .lean files afterwards; do not commit anything in that worktree.

## Acceptance checks (write the results into the report)
1. Every one of the 34 names in `V15-names.tsv` has at least one of: kind ctor/def, projection_of set (or class field), aux set, norm_cast non-empty, coe true, module under Mathlib.Tactic. List any of the 34 with none of these: that would mean the table cannot decide V1.5 for it.
2. Control: of the 39 batch-z names (`W5-V13-z.names.tsv`, ordinary theorems), report which ones trip any of those facts (e.g. coercion lemmas may be norm_cast). Do not change anything because of it; just list them.
3. Counts by kind, by aux, by norm_cast non-empty, by Mathlib.Tactic module.
4. JSON loads; key count equals de-duplicated input count.

## Report
`~/notes/claude-16/coord/gen6/W5-V15-kinds.md.REPORT` with the counts, check results, unknowns, and the exact command lines used. Bell claude-16 back with a summary.
