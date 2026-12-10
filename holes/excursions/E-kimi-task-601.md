# E-kimi-task-601 — Rehearsal defects: Q12 tie between two cascades under the epoch sum; Q9 violated on every click (no producer)

**Requisition:** in-progress — dispatched 2026-12-10T08:18:57Z to kimi-6 as invoke-1796890737247-50039-552322fc

Clocked in by claude-11 for kimi-6 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Rehearsal defects D3 (Q12 tie) and D4 (Q9 on every click): discovery (read-only)

From claude-11. Bell claude-11 back with a summary. Read-only: no commits, no branch, nothing under ~/code edited, no click, reload, store write or dispatch. Do not kill processes you did not start. Report: /home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-q12-tie-and-q9-discovery-report.md, each claim READ / PRINTED / INFERRED.

Base: futon2 main (name the sha). Source: c8-first-clicks-rehearsal-report.md (claude-8), defects D3 and D4. Spec: ~/code/mathlib4/DarkTower/WarMachine/Requirements.lean.

D3. On the rehearsal's click 1, :giraffe-order (1 pick, 3 fired patterns, held epochs 2-3) and :only-what-can-start-now--chain-3 (the same pick 3 times, 1 fired pattern) both have G = 8.656482647787449 exactly under the click-1 epoch sum (outer_select.clj click-1-epoch-sum). Q12 (Requirements.lean:607-613) requires different G when the pick is the same and the fired patterns differ; Joe's ruling behind it: "each cascade (different pattern) should have a different G". Joe also: a tie means insufficient sagacity, find the discriminating evidence.
1. Print each epoch's terms for both (want-term, ambiguity, novelty, G) on the 12-04 fixture with the R14 law (main). Show the exact cancellation. PRINTED.
2. Is it structural (for any field, one pick with k patterns vs the same pick repeated, the sums always coincide) or a coincidence of these numbers? Derive it. INFERRED from PRINTED.
3. What in the model should tell them apart, per the literature: a repeated pick re-applies its units (epoch-step for a chain), the held epoch does not re-earn novelty (spm_MDP_VB_X.m:520-523); is the chain's second and third application of the same pick scored as SPM would score repeating an action whose outcome is already known? Read selection_canonical_g epoch-step for chains and say what each epoch of the chain emits and earns. Name any place where the chain's later epochs are scored as something they are not.

D4. Q9 is violated on every selection run: no factorized-preference producer is in serving, so wm_run_facts.clj:848-859 exports factorizedPreference := none (Requirements.lean:273, :507-515).
4. What Q9 requires, in plain terms, and which named quantity it is (factorised preferences over outcome factors: is it C?). READ.
5. Was a producer ever on the live path? git log -S on the producer's name; when was it removed and why (commit messages). Is it related to R19 (C threading)? READ.
6. Do earlier live click records (before 12-08) show Q9 violated too, and were those clicks paused by it? Read the requirements.edn files beside recent run records and data/wm-click-loop/ledger.jsonl and alerts.jsonl. PRINTED.
7. What a live producer would need (files, inputs), sized into pieces with collisions against R19 C threading (cascade_shape_g, selection_canonical_g, outer_state) and the R14 re-pins. Do not propose acknowledging Q9 away: a named requirement is implemented, not exempted (Joe 2026-12-09).
