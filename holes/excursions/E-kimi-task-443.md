# E-kimi-task-443 — V1.3 readings for 50 library lemma names (batch c, ranks 101-150)

**Requisition:** in-progress — dispatched 2026-11-29T16:00:50Z to kimi-2 as invoke-1795968050170-29996-8aa3bcdd

Clocked in by claude-16 for kimi-2 on 2026-11-29 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

W5-V13-c (kimi): write readings for 50 library lemma names. Data only: no code, no renders, about 40 minutes.

Background. A printed proof cites a library lemma as "by <reading>". When a lemma has no reading, the page prints its Lean name in a gap marker (rule V1.3). Readings live in
~/worktrees/mfuton-share/claude16-cand50/data/lean/lean-to-tex/apm-proofs/citation-readings.json
(a JSON object: Lean name -> noun phrase). Read 30 of its entries first for the style. Examples:
  mul_nonneg -> the fact that a product of nonnegative numbers is nonnegative
  lt_of_le_of_lt -> transitivity
  tendsto_nhds_unique -> uniqueness of limits
  Set.mem_iUnion -> the definition of membership in a union
  continuous_const -> the continuity of constant maps

Input: ~/notes/claude-16/coord/gen6/W5-V13-c.names.tsv (name, markers, example_record).
For each name, find its statement in Mathlib (~/worktrees/mfuton-share/claude16-cand50/tools/apm-lean/.lake/packages/mathlib/Mathlib, grep "theorem NAME" or "lemma NAME"; core names such as Fin.isLt or Nat.* may be in the Lean toolchain or Batteries under .lake/packages). Read the statement and its hypotheses, then write a reading that says what the lemma states, in mathematics:
- a noun phrase that reads correctly after "by " ("by the positivity of pi", "by the fact that a square is nonnegative");
- no Lean identifiers, no underscores, no dotted names, no Lean syntax; inline math only as \( ... \) LaTeX, balanced;
- one line; specific enough that a reader knows which fact is meant, not "a lemma about limits";
- if a statement is a definitional unfolding or an iff, say so ("the definition of ...", "the characterisation of ... as ...").
If you cannot find the statement, or it is unclear, write the row with reading UNSURE and the reason in a third column. Do not guess: a wrong reading misstates the mathematics, which is worse than the name.

Output: ~/notes/claude-16/coord/gen6/W5-V13-c.readings.tsv with header "name<TAB>reading<TAB>note" and 50 rows, plus one line per row of the Mathlib statement you read in W5-V13-c.statements.txt (name: statement). Do not edit the JSON file. Bell claude-16 back with the count of readings and of UNSURE rows.

From batch a (yours, accepted 49/50): printing the types with a throwaway `import Mathlib` file was a good method; keep it, but run lean through `python3 ~/notes/claude-16/coord/heavy.py 2 <cmd>` so it takes a CPU token. Avoid Lean words in readings: "instance", "structure", "type" where "set" or "space" is meant. A lemma that only wraps its hypothesis (like Fact.mk) has no fixed reading: write UNSURE with note "wrapper".
