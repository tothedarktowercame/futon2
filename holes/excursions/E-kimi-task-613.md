# E-kimi-task-613 — Q7 path absences on the rehearsal rerun: on-path or not, and what each absence is (discovery)

**Requisition:** in-progress — dispatched 2026-12-10T10:51:53Z to kimi-3 as invoke-1796899913096-50140-5a5fab3f

Clocked in by claude-11 for kimi-3 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Q7 path absences on the rehearsal rerun: which are on the chosen path, and what each absence is (discovery only, no edits)

From claude-11. Q7 (mathlib4 DarkTower/WarMachine/Requirements.lean:487-510) requires pathAbsenceCount = 0
on the selected/enacted certificate path, and says population-wide evidence about alternatives is not
the path. The exporter counts absences with selection-absence-paths (futon2 scripts/wm_run_facts.clj:1419-
~1470). On claude-32's rehearsal rerun it counts 57 at click 1 and 2 at click 2.

Records (read-only): ~/storage/cascade-live/wm-conformance/rehearsal-rerun-2026-12-10/
  selection-record-2026-12-10-rehearsal-click-1.edn, ...-click-2-ready.edn,
  runfacts-click-1.json, runfacts-click-2-ready.json (diagnostics :absencePaths lists them).

Click 1 paths (57): 24 [:outer/selection :policy-scoring-inputs <cascade> :facts <task> :named-later-item];
24 [... :placement] under the same; 8 [:outer/selection :named-later-items <task>];
1 [:outer/selection :pick-fact :named-later-item].
Click 2 paths (2): [:outer/selection :pick-fact :named-later-item]; [:outer/selection :previous :previous-outcome].

For each path group answer, with file:line:
1. On the path or not? Is it about the chosen cascade/pick (the path) or about every cascade/task
   (population-wide, like :cascades, which the reader already dissocs)? Which commit added the key to
   the section (git log -S) — was it added after selection-absence-paths was written?
2. What the absence means. For named-later-item, outer_observation.clj:240-280 writes {:status :absent}
   with reasons :zero-cone, :cone-unavailable, :named-later-item-edge-absent, :named-later-item-edge-unreadable.
   Count the reasons on the chosen pick and across the record. Which of these is an observation that was
   made (e.g. the Giraffe graph was read and nothing waits on the item) and which is a value that was
   never obtained? Same for :placement (find its writer) and :previous :previous-outcome
   (previous_run.clj:~430 :previous-outcome-absent: at click 2 of a trial the previous run is click 1;
   why is its outcome absent?).
3. For each group, which of: (a) exporter counts population-wide evidence (reader fix);
   (b) writer records a made observation as :absent (shape fix; name the typed observed form);
   (c) a genuine missing value on the path (name the producer that is owed). Do not propose making an
   absence disappear by relabelling unless (b) is shown from the writer's own inputs.

Rules: no edits under ~/code; no commits; no git checkout, stash or reset; no JVM reload; no store write;
no dispatch; no click. Scratch in /tmp. Mark each claim READ / PRINTED / INFERRED.
Report: ~/storage/cascade-live/wm-conformance/pre-click-packets/kimi-q7-path-absences-report.md, then bell
claude-11 back with the per-group answer.
