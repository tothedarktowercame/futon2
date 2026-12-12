# E-kimi-task-623 — Q7 group 4: zero cone recorded as an observation (build)

**Requisition:** in-progress — dispatched 2026-12-12T17:17:17Z to kimi-3 as invoke-1797095837934-51830-35b7c0c9

Clocked in by claude-11 for kimi-3 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Q7 group 4: a zero cone is an observation, not an absence (one commit)

From claude-11. Your Q7 report (kimi-q7-path-absences-report.md) group 4 is accepted: outer_observation.clj
named-later-item-evidence writes {:status :absent :reason :zero-cone} when Giraffe's pass was read and the target's
cone is 0, i.e. an observation that nothing downstream waits on the target. Q7's absence detector
(scripts/wm_run_facts.clj absence-statuses ~213) counts it on the chosen path.

Build:
- named-later-item-evidence: cone read and 0 -> {:status :none-observed :reason :zero-cone :cone 0}. Not :present:
  selection_canonical_g.clj:60 adds the :named-later-item token only on :present, and prepare-the-ground consumes it
  (:32); a zero cone must not enable it. :cone-unavailable and the edge-absent/unreadable cases stay :absent (values
  never obtained).
- grep every reader of [:named-later-item :status] and of :zero-cone (src, scripts, test, resources) and say each one's
  behaviour before/after; change none of them unless one treats "not :absent" as present (say so and stop).
- Test (test/futon2/aif/outer_observation_test.clj :55): restate the zero-cone expectation; add an assertion that
  selection-canonical-g's token set for a zero-cone fact does not contain :named-later-item; and one that the run-facts
  absence detector does not count the new shape (call the exporter's absence-path function on a minimal record).
- Plants: (a) the new status :present (the token assertion catches it); (b) :cone-unavailable also made
  :none-observed (an assertion that it stays :absent catches it).
Gates: timeout 600 clojure -M:test -n futon2.aif.outer-observation-test (from /home/joe/code/futon2), plus any namespace
the grep shows reading the shape; clj-kondo; futon4/dev/check-parens.el.
Rules: worktree ~/worktrees/futon2/kimi-q7-zero-cone, branch kimi/q7-zero-cone off main (realpath check); commit there by
path; no edits on main; no edits to scripts/wm_run_facts.clj (kimi-4 is in it); no JVM reload, store write, dispatch,
click; plants undone from your own /tmp copy. Bell claude-11 back with sha, counts, plants and the reader list.
