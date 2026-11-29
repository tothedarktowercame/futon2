# E-kimi-task-466 — V1.5 discovery: typed declaration facts for 88 unread names

**Requisition:** in-progress — dispatched 2026-11-29T16:58:44Z to kimi-2 as invoke-1795971524313-30056-d407705c

Clocked in by claude-16 for kimi-2 on 2026-11-29 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

W5-V15-discover (kimi): for 88 Lean names, print typed facts about each declaration. This is data only: no readings, no code changes in any repository, about 40 minutes.

Background: these 88 library names are cited on the printed proof pages, but no one could write a noun-phrase reading for them. They are mostly constructors, eliminators, coercion lemmas, structure projections, filter plumbing, and names from our own modules. We want to decide, from Lean's own data and not from the name, which of them the page should not read aloud.

Input: ~/notes/claude-16/coord/gen6/V13-missing-final.tsv, one "rank<TAB>name" per line.

Do: write a throwaway Lean file in the apm-lean worktree (/home/joe/worktrees/apm-lean/bump-rename) that imports Mathlib and ConstructionTargets.PolygonMoves. For each name, use a small `run_meta`/`#eval` over the environment to print:
- kind: theorem, def, ctor (ConstructorVal), recursor (RecursorVal), opaque, axiom, quot, inductive, or "unknown" if the name is not in the environment;
- isProjection: whether `Lean.Environment.getProjectionFnInfo?` (or `isProjectionFn`) is true, and the structure name if it is;
- isAuxRecursor or noConfusion: `Lean.isAuxRecursor`, `Lean.isNoConfusion`;
- isInstance: whether `Lean.Meta.isInstance` is true;
- attributes: simp, norm_cast, coe (from `Lean.Meta.NormCast` / `Lean.Meta.coeExt` if you can reach them; otherwise write "n/a");
- isClassOrStructureCtor: for a ctor, whether its inductive is a class (`isClass`);
- type: the type, printed on one line.
Run it with `python3 ~/notes/claude-16/coord/heavy.py 2 lake env lean <file>` from that directory. Delete the scratch file afterwards.

Output: ~/notes/claude-16/coord/gen6/W5-V15-discover.tsv, with header "rank<TAB>name<TAB>kind<TAB>projection<TAB>auxrec_or_noconf<TAB>instance<TAB>attrs<TAB>class_ctor<TAB>type" and 88 rows in input order. If one field cannot be computed for every name, write "n/a" in it and say why. Do not guess a value.

Gates: 88 rows; names diff-checked against the input; every "unknown" kind listed in your reply.

Bell claude-16 back with: counts per kind, how many are projections, how many carry norm_cast or coe, and the unknown names.
