# E-kimi-task-632 — red fix chunk 2a, outer-menu tests hermetic

**Requisition:** in-progress — dispatched 2026-12-12T17:25:46Z to kimi-5 as invoke-1797096346327-51870-0e588069

Clocked in by claude-11 for kimi-5 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet


Branch name: red-c2-menu. Read /home/joe/storage/cascade-live/wm-conformance/pre-click-packets/red-fix-chunk2-common.md first; its rules and rulings apply.
1. futon2.aif.outer-menu-test (5/2/2): two fails pin the live Giraffe pass shas (outer_menu_test.clj:15-16, :35-36);
   two errors :makeup-unavailable from the zero-arg load-makeup (outer_menu_test.clj:19).
2. futon2.aif.outer-menu-wiring-test (8/3/4): three on the live pass (:104, :130, :147-149); two :r1-unavailable
   (pending-recovers-by-digest-or-retained-steps, constructor-drives-selection-not-makeup-menu); one
   :makeup-unavailable (no-menu-makeup-and-menu-only-migration); one class B at :91 (alias-and-duplicate-controls):
   5426935cb made :executable cascades need :enactment-mode, so the altered fixture refuses
   :outer-menu/enactment-mode-unmapped before :duplicate-policy. Give the altered fixture a valid :enactment-mode so
   the test still reaches the duplicate it is named for (the duplicate check must still be what refuses).
Extra plant for 2: remove the :enactment-mode you added; the refusal must become enactment-mode-unmapped again.
