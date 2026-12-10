# E-kimi-task-607 — Rehearsal D4: authorized factorized-preference carrier (Q9) back on the task choice

**Requisition:** in-progress — dispatched 2026-12-10T08:44:41Z to kimi-1 as invoke-1796892281437-50053-fdaa640f

Clocked in by claude-11 for kimi-1 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

Rehearsal D4: put the authorized factorized-preference carrier (Q9) back on the task choice without the judge

Bell claude-11 back with a summary + commit shas.

Background (read whole first): /home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-q12-tie-and-q9-discovery-report.md, D4 sections 4-7. In short: Q9 (mathlib4 DarkTower/WarMachine/Requirements.lean:505-515) needs the run record to carry a :wm/factorized-preference-v1 certificate valid against the retained calibration and factorization authorizations. The producer (src/futon2/aif/factorized_preference_sut.clj) and the registry loader (src/futon2/aif/preference_registry.clj, resources/wm/preference-authorizations.edn) are on main. The serving attachment rode on selection-judge and was removed with it in 17f458bb5 (2026-12-09), as a side effect. 11-07 records carried it and Q9 held. Since then the exporter (scripts/wm_run_facts.clj:80-105, :848-859) correctly emits factorizedPreference := none, and Q9 fails on every click.

Base: futon2 main (name the sha; 13e317dcd or later). Branch kN/d4-q9-carrier in ~/worktrees/futon2/<your-seat>-d4-q9-carrier (realpath -m; refuse a path inside ~/code/futon2).

Step 1, READ, into the report before code:
- git show 14e7486df and 17f458bb5: what the Nov-1 threading attached, where, and exactly what 17f458bb5 removed.
- The record slot the exporter reads for the carrier (wm_run_facts.clj:80-92): the exact path in the run record.
- Where outer-select/select builds the selection record today (file:line), and which value is the C the task choice scores with (cascade_shape_g.clj:35 terminal-class-preference, read via selection_canonical_g.clj:305, :328).

Step 2, BUILD, in src/futon2/aif/outer_select.clj (and selection_record.clj only if the slot lives there; say which):
1. At the task choice, load the registry (preference-registry), build the carrier with factorized-preference-sut against the class scorer the choice uses, and write it to the record slot the exporter reads.
2. The carrier must describe the C the choice actually scored with. Check that its relevance cost order (focused < related < unrelated) and completion-first order agree with the order of the scorer's C over those classes; if they disagree, the choice refuses with a typed reason (:factorized-preference-disagrees-with-scored-c, with both orders) and writes no carrier. A carrier that does not describe the scored C is a vacuous witness.
3. A missing or invalid registry is a typed refusal on the record (:factorized-preference-unavailable with the loader's reason), never a silent absence.
Do not touch full_loop_runtime.clj (claude-32's area), the judge, the scorer, or outer_state.clj.
Tests (new namespace test/futon2/aif/outer_select_q9_carrier_test.clj), on the outer-menu fixture:
- The choice's record carries the carrier at the exporter's path; run the exporter's projection function on that record (wm_run_facts, the function at :80-105) and show factorizedPreference is some certificate, valid.
- Bad case 1: a registry whose cost order is related < focused -> the disagreement refusal, no carrier.
- Bad case 2: registry absent -> :factorized-preference-unavailable.
- Plants, each restored from your /tmp copy and checked with cmp: (a) skip the order check -> bad case 1 passes wrongly, so its test must fail; (b) write the carrier to a different key -> the exporter test fails.
Collisions to report: which R14 re-pin namespaces require outer-select (outer-select-one-benefit, chain-padding, want-scored-from): run them, list anything that moves. claude-8 is fixing outer_state.clj on c8/rehearsal-fixes; do not edit it.
Gates: clj-kondo, futon4/dev/check-parens.el, every test namespace that requires outer-select or factorized-preference-sut or preference-registry (list), failure list against main. Not to main; no click, reload, store write or dispatch; no edit under data/; no git checkout reverts, no stash; commit by explicit path.
