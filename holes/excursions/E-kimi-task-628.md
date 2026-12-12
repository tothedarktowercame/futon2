# E-kimi-task-628 — red fix chunk 2b, observation/consumption/history tests

**Requisition:** in-progress — dispatched 2026-12-12T17:23:24Z to kimi-3 as invoke-1797096204120-51859-7dc47f26

Clocked in by claude-11 for kimi-3 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

Requisition: E-final-plop-before-next-click — red fix chunk 2b: outer-observation, outer-consumption, outer-selection-history tests (build)

Branch name: red-c2-observation. Read /home/joe/storage/cascade-live/wm-conformance/pre-click-packets/red-fix-chunk2-common.md first; its rules and rulings apply.
1. futon2.aif.outer-observation-test (24/1/2): retained-open-field-is-exact-and-policy-independent reads the live pass
   (outer_observation_test.clj:389-396; also :giraffe-run-unverified); retained-relation-is-the-scoring-receipt has
   fixture makeup {:default-reach 1/2} (:19) without :eta-e.
2. futon2.aif.outer-consumption-test (3/0/1): checked-migration? (outer_state.clj:496-505) fails only on :makeup/path:
   the pinned receipt test/fixtures/outer-consumption/outer-state.edn.makeup-migration-e23abc*.edn names the canonical
   path, while the test's makeup fn (outer_consumption_test.clj:26-29) assocs state/default-makeup-path, which is a
   scratch path under :test since b13461d2e. Make the receipt and the loaded makeup agree on a fixture path. If that
   means a new receipt, derive it with the code's own receipt function, not by hand, and say so in the commit.
   The check must still refuse a receipt whose :new-makeup differs in any other key (plant one).
3. futon2.aif.outer-selection-history-test (3/0/3): all :r1-unavailable; the fixture binds no R1.
