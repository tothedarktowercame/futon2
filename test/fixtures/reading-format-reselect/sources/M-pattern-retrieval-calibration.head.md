# Mission: Pattern Retrieval Calibration

**Status:** OPEN — DERIVE (entered 2026-05-04, MAP 2026-05-04, IDENTIFY 2026-05-04).
**Owner:** Joe
**Cross-refs:**
- `holes/missions/M-pattern-mining.md` — established that the current
  futon3a MiniLM-cosine substrate is artifact-prone and unsafe to treat
  as a clean sensor.
- `holes/missions/M-pattern-application-diagnostic.md` — carries the
  build-the-new typed substrate and the requirement that pattern
  application be well-specified, repeatable, and demonstrably useful.
- `holes/excursions/E-pattern-peripheral.md` — companion Codex-handoff
  excursion; the symmetric *creation*-side gate to this mission's
  *retrieval*-side calibration. Blocks on P-1 (canonical parser at
  `futon3a/src/futon/flexiarg/projection.clj`) shipping; lands in
  advisory mode first, enforced mode after a violation corpus exists.
- `futon5a/holes/missions/M-trip-journal.md` — the B→A complement; this
  mission should improve the A→B side in a form that the B→A side can
  actually learn from.
- `futon5a/holes/excursions/E-btoa-candidate-queue-reweighting-v0.md`
  and `E-btoa-evidence-sample-mapping-v0.md` — phase-1 B→A/SORRY
  weighting and the first hand-labeled sample.

## Motivation

Pattern retrieval is already live enough to matter:

- futon3a retrieves patterns every turn and surfaces them operationally
- the evidence landscape is accumulating pattern-attributed turn records
- downstream consumers are starting to treat those retrievals as priors
