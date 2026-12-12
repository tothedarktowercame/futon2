# E-kimi-task-619 — Q9 at the task choice: design two factored learned C modalities (discovery)

**Requisition:** in-progress — dispatched 2026-12-12T17:11:42Z to kimi-6 as invoke-1797095502958-51803-51cfc905

Clocked in by claude-11 for kimi-6 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Q9 at the task choice: design of two factored, learned C modalities (discovery and design, no edits)

From claude-11. Joe approved (2026-12-12): futon2 holes/labs/wm-contract/AUTH-q9-task-choice-factorized-c-2026-12-12.md
(read it whole, and AUTH-q9-factorized-preference-2026-11-01.md). Background: kimi-q12-tie-and-q9-discovery-report.md
D4 sections 4-7 and c8-d4-q9-carrier.md (both in ~/storage/cascade-live/wm-conformance/pre-click-packets/).

Today (READ these): the task choice scores with one flat learned C over five classes 11/23 7/23 1/23 1/23 3/23
(selection_canonical_g.clj ~305, ~328; cascade_shape_g.clj terminal-class-preference; data/wm-learning/outer-makeup.edn;
the SPM C-learning rule from e256ccc8f). Q9 (mathlib4 DarkTower/WarMachine/Requirements.lean, def Q9;
FactorizedPreferenceSemantics.lean; OuterFactorizedPreference.lean) wants a certificate valid against the authorisation
registry (resources/wm/preference-authorizations.edn; src/futon2/aif/factorized_preference_sut.clj, preference_registry.clj).
Literature: spm_MDP_VB_X.m C{g} per modality (refs under holes/labs/wm-contract/refs/; parr2022.txt multi-modality risk;
Lean OutcomeModalities.risk_prod).

Design, with file:line for every place touched:
1. The two modalities' outcome sets and how an observed ending maps to one outcome in each (completion: completed,
   stopped, not-yet-evaluated; relevance given completion: focused, related, unrelated). What relevance is observed
   when the ending is not completed (none? say how SPM handles a modality not observed at an epoch).
2. Seeds from the 11-01 kernel (costs 0/1/2, completion first, kernel 1/(1+cost), stopped = unrelated + 1): the exact
   rational seed of each modality. Where the not-yet-evaluated outcome's starting preference (makeup 15/100) goes; if it
   needs a number not authorised, say so plainly (that goes to Joe).
3. Risk: the task choice's risk term becomes the sum over the two modalities (OutcomeModalities.risk_prod). Name the
   scorer change (one place) and which existing test values move; hand-compute one candidate's risk old vs new.
4. Learning: each modality learned by the e256ccc8f rule from its own counts; where the counts live in the makeup /
   outer state, and the migration (the makeup pin changes again: say what claude-32's live migration must now carry).
5. The Q9 certificate: what the producer writes at the task choice (record path the exporter reads, wm_run_facts.clj
   ~80-105), and how it proves the scored C is the learned C from the authorised seed (digest + replay).
6. Build split into small commits (one behaviour each) with the test and a planted bug for each.
Mark READ / PRINTED / INFERRED. Rules: no edits under ~/code; no commits; no JVM reload; no store write; no dispatch;
no click. Report: ~/storage/cascade-live/wm-conformance/pre-click-packets/kimi-q9-two-modalities-design-report.md;
bell claude-11 back with the answers.
