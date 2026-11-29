# E-kimi-task-467 — V1.3 readings batch z: 39 formerly-UNSURE theorems

**Requisition:** in-progress — dispatched 2026-11-29T17:17:36Z to kimi-2 as invoke-1795972657065-30088-aa0d1f5a

Clocked in by claude-16 for kimi-2 on 2026-11-29 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

FIRST RULE, most often broken so far: every reading must be a NOUN PHRASE that reads after "by". Write "the fact that the complex exponential is never zero", not "the complex exponential is never zero"; "the fact that \(m < n+1\) implies \(m \le n\)", not "if m < n+1 then m <= n". Before you finish, check every row: it starts with "the ..." and, if it contains a verb (is, are, has, implies), it starts with "the fact that".

W5-V13-z (kimi): write readings for 39 library lemma names. Data only: no code, no renders, about 40 minutes.

Background. A printed proof cites a library lemma as "by <reading>". When a lemma has no reading, the page prints its Lean name in a gap marker (rule V1.3). Readings live in
~/worktrees/mfuton-share/claude16-cand50/data/lean/lean-to-tex/apm-proofs/citation-readings.json
(a JSON object: Lean name -> noun phrase). Read 30 of its entries first for the style. Examples:
  mul_nonneg -> the fact that a product of nonnegative numbers is nonnegative
  lt_of_le_of_lt -> transitivity
  tendsto_nhds_unique -> uniqueness of limits
  Set.mem_iUnion -> the definition of membership in a union
  continuous_const -> the continuity of constant maps

Input: ~/notes/claude-16/coord/gen6/W5-V13-z.names.tsv (name, markers, example_record).
For each name, find its statement in Mathlib (~/worktrees/mfuton-share/claude16-cand50/tools/apm-lean/.lake/packages/mathlib/Mathlib, grep "theorem NAME" or "lemma NAME"; core names such as Fin.isLt or Nat.* may be in the Lean toolchain or Batteries under .lake/packages). Read the statement and its hypotheses, then write a reading that says what the lemma states, in mathematics:
- a noun phrase that reads correctly after "by " ("by the positivity of pi", "by the fact that a square is nonnegative");
- no Lean identifiers, no underscores, no dotted names, no Lean syntax; inline math only as \( ... \) LaTeX, balanced;
- one line; specific enough that a reader knows which fact is meant, not "a lemma about limits";
- if a statement is a definitional unfolding or an iff, say so ("the definition of ...", "the characterisation of ... as ...").
If you cannot find the statement, or it is unclear, write the row with reading UNSURE and the reason in a third column. Do not guess: a wrong reading misstates the mathematics, which is worse than the name.

Output: ~/notes/claude-16/coord/gen6/W5-V13-z.readings.tsv with header "name<TAB>reading<TAB>note" and 39 rows, plus one line per row of the Mathlib statement you read in W5-V13-z.statements.txt (name: statement). Do not edit the JSON file. Bell claude-16 back with the count of readings and of UNSURE rows.

From batches a, b and d (accepted 49, 48 and 49 of 50): printing the types with a throwaway `import Mathlib` file was a good method; keep it, but run lean through `python3 ~/notes/claude-16/coord/heavy.py 2 <cmd>` so it takes a CPU token. Avoid Lean words in readings: "instance", "structure", "type" where "set" or "space" is meant. A lemma that only wraps its hypothesis (like Fact.mk) has no fixed reading: write UNSURE with note "wrapper".
Batch b could not locate 11 names by grep (to_additive and alias declarations hide them); printing every type from Lean resolves them all, so use that rather than writing the "standard" statement from memory. Avoid Lean-only notions with no plain reading (heterogeneous equality): UNSURE with a note.
Check each reading is true at the boundary case: "adding a nonnegative term increases a number" is false when the term is 0; say "does not decrease" or state the inequality.
A lemma whose only content is a Lean class or the proposition True (trivial, NonnegHomClass.apply_nonneg) has no reading: UNSURE with a note. Avoid circular readings ("has its derivative as its derivative").
Lemmas whose content is filter or instance plumbing (Filter.tendsto_id, Set.toFinite) also get UNSURE "plumbing".
Every reading is a noun phrase ("the fact that ...", "the ... of ..."), never a bare clause. An indicator function is the function set to zero outside the set, not a restriction.
Lemmas about filters (cocompact, nhdsWithin, coclosedCompact) or about retyping a space (WithLp, toLp/ofLp) are plumbing: UNSURE "plumbing".

Notes from batch j: a lemma with a hypothesis that changes what it says needs it in the reading (List.map_fst_zip holds only when the first list is no longer than the second). Project-local names (apm_...) that you cannot find: mark UNSURE, as you did. A class projection that states real mathematics (PreconnectedSpace.isPreconnected_univ: the whole space is preconnected) gets a reading, not UNSURE; only pure repackaging (constructors like X.mk, toFun projections) is UNSURE.

Notes from batch l: write \(C^n\) (or \(C^N\)) for ContDiff/ContDiffAt with an order variable; "smooth" only when the lemma holds for every order. Constructors (X.mk, even when they read like a definition), coercion lemmas (WithTop.coe_le_coe) and near-definitional wrappers (Units.isUnit, ContinuousLinearMap.continuous) are UNSURE; you were right to flag them as borderline.

Notes from batch m: keep a lemma's pointwise scope ("continuous at a point", "analytic at a point") and its side conditions ("for finite \(p\)") in the reading. Subtype/WithTop coercion lemmas (Subtype.coe_le_coe) are UNSURE. If `#printmany` fails, `#check @name` lines are fine, as kimi-2 found.

Notes from batch n: constructors are UNSURE even when their hypothesis is real content (T2Space.mk, CompactIccSpace.mk): the page then says the class holds by definition, which needs no citation. Class projections (ContinuousMapClass.map_continuous), _apply computation rules for packaging (mkCLM_apply) and type-synonym lemmas (ofAdd_zero) are UNSURE. Name the object exactly: ContDiffMapSupportedIn seminorms are not Schwartz seminorms; a one-way lemma (memℓp_gen) is not a "characterisation".

Notes from batch o: eliminators and recursors (Fin.elim0, X.rec, X.casesOn) are UNSURE; do not invent a fact for them. Write \(\max(b, c)\), not \(\max\; b\; c\). Mathlib's euclideanHausdorffMeasure is the normalised Hausdorff measure, not the raw one.

Notes from batch p: your UNSURE calls (Lp.coeFn_* coercions, a constructor, tactic internals) were all right. Keep hypotheses on the measure or space in the reading ("for a measure that is finite on compact sets").

Notes from batch r: all five UNSURE calls were right (universe smallness, isEmptyElim, X.mk constructors, Lp coercions). A lemma that holds for every order n says so ("is \(C^n\) for every \(n\)").

Notes from batch q: your UNSURE calls were right. Paste the statements exactly as `#check` prints them (it prints `Type u_1`, not `Type*`), so the review can trust they came from Lean. A deprecated alias (List.IsChain.rel_head := IsChain.rel) is read by what the target says.

Notes from batch s: a bare word ("transitivity") is not a reading; say what is transitive. ⊓ on functions is the infimum, not the minimum, unless the order is linear.

Notes from batch t (apply here too): an `↔` lemma about a function along a filter reads as "a function is ... exactly when ...", not as a characterisation of filters. A membership lemma (`Set.mem_*`) is a characterisation, not "the definition". Write concrete values in standard notation (\(e^{i\pi}\), not "the exponential of \(\pi\) on the circle").
Notes from batch u: paste the whole `#check` line, binders included (batch u gave only the conclusions). Read a lemma stated with `Nat.card` as being about finite groups or sets. For a categorical composite `f ≫ g`, say which map comes first rather than "left inverse" or "right inverse".
Notes from batch v: keep the order hypotheses of an inequality lemma, such as \(a \le b\) for an interval integral.
Notes from batch w: DiffContOnCl means differentiable on the set and continuous on its closure; it does not mean continuously differentiable. Keep the measurability and positivity hypotheses, such as a measurable set or \(p > 0\). This batch has 52 names, not 50.

Batch z is different from earlier batches. These 39 names were dropped as UNSURE in earlier batches: coercion lemmas (Lp.coeFn_*, PiLp.*, ofAdd_zero), filter plumbing, `_apply` lemmas, and some others. They are now known to be ordinary theorems, so each one needs a reading. "Coercion", "plumbing", "packaging" and "a cast" are no longer reasons for UNSURE. Say what the lemma states in mathematical terms. Examples:
- for Lp.coeFn_add: "the fact that the function representing a sum in \(L^p\) agrees almost everywhere with the sum of the representing functions";
- for Filter.tendsto_id: "the fact that the identity map tends to any filter along itself".
Use UNSURE only when the name does not resolve in `#check`, and give the reason. The markers and example_record columns are empty for this batch; ignore them.
