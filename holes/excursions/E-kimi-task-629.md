# E-kimi-task-629 — red fix chunk 2c, restate three tests to deliberate changes

**Requisition:** in-progress — dispatched 2026-12-12T17:23:24Z to kimi-2 as invoke-1797096204889-51860-57dca303

Clocked in by claude-11 for kimi-2 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

Requisition: E-final-plop-before-next-click — red fix chunk 2c: meta-self-heal-production, observation-model-route, outer-relation-admission tests (build)

Branch name: red-c2-restate. Read /home/joe/storage/cascade-live/wm-conformance/pre-click-packets/red-fix-chunk2-common.md first; its rules and rulings apply.
1. futon2.aif.meta-self-heal-production-test (70/75/12): the pinned production-functions fixture
   (meta_self_heal_production_test.clj:151-160) names full-loop-runner/strategic-selection!, deleted on purpose by
   708a2bbc1; every diagnosis then comes back :diagnosis-correction-exhausted and receipts slurp nil (:1106). READ
   708a2bbc1 and the meta-self-heal-production source: what is the fixture meant to name (functions on the recorded
   failure path)? Replace the deleted var with functions that exist and lie on the click path today, chosen for the
   reason the original was chosen. If the namespace's purpose depended on the deleted judge path itself, stop and say so.
2. futon2.aif.observation-model-route-test (8/2/0), production-interface-and-recorded-family:
   :198 refusal candidates now keep :f (980b78939, retaining F absence/impossibility, deliberate under I-AIF: keep it);
   restate to check the retained :f is the typed absence/impossibility the commit introduced, not that :f is missing.
   :199 rank-actions with no :horizon-steps refuses :invalid-bounded-horizon first (7fd488331); supply a valid horizon
   so the call reaches the nil-model check the assertion is about (:invalid-model-schema).
3. futon2.aif.outer-relation-admission-test (2/3/1): unrecognised-relation-is-enumerated-but-typed-excluded errors
   :missing-interpretation for pattern "fixture" (selection_canonical_g.clj:95-115, from 81f76c2e6): give the fixture
   an interpretation; the test must still be about the unrecognised relation being typed-excluded.
   known-relations-score-below-stop-with-one-prediction-class (:121-126) pins the per-cascade singleton relation and
   :landing shape removed by b70f4635f (a chain predicts one ending per click epoch). Restate on the per-epoch shape:
   the guard is that known relations score below stop; state which epoch's prediction you read and why.
Extra plants: for 2, a candidate whose :f is dropped (caught); for 3, a known relation scored above stop (caught).
