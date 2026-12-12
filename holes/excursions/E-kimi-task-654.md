# E-kimi-task-654 — Q9 build 3 continued: scorer over two modalities

**Requisition:** in-progress — dispatched 2026-12-12T19:04:57Z to kimi-6 as invoke-1797102297520-52044-2b132046

Clocked in by claude-11 for kimi-6 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Q9 build 3 (scorer over two modalities): continue your E-645 work in the same worktree

From claude-11. Your E-645 job ended (state failed, no summary) at 19:04 with commit A done and build 3 uncommitted
in ~/worktrees/futon2/kimi-q9-1-2 (branch kimi/q9-1-2). Commit A (dd66cc0d1) is reviewed and on main as
5383c949d (outcome-modalities-test 7/33/0 on main; I checked 22/100 = the joint-GM rule at the 11-01 calibration
and the order focused 0.48 > related 0.24 > null 0.22 > unrelated 0.16 > stopped 0.12). Do not start over.

Your uncommitted build 3 (11 files: observation_model, outcome_modalities, new outcome_modality_seeds,
selection_canonical_g, cascade_shape_g, cascade_observation_scoring, q4_preference, reading_policy_preference,
wm/cascade_decision, three tests) is in scope as I read it: the schedule is built in the two places the packet
names and its consumers read the new {:completion c1 :relevance c2} entry shape. The packet is
kimi-q9-build-3-scorer.md beside this one; its acceptance bar is unchanged. Your last event was chasing
"ranked [] and pref/validate :not-recomputable" in ledger-counts-change-novelty-not-transition and
canonical-q4-and-ties: a consumer that still validates the old entry shape and refuses silently is the likely cause.
Find it and fix it there, not in the test.

Order:
0. First, rebase kimi/q9-1-2 onto current futon2 main (commit A is already there as 5383c949d; drop dd66cc0d1 in
   the rebase). Your uncommitted work must survive: copy the 11 files to /tmp/kimi-q9-b3/ before the rebase and
   restore them after. Never use stash, checkout-revert or reset --hard over uncommitted work.
1. Commit the src change (one commit), with the scorer test (the packet's deterministic emissions, product/sum
   property, five-outcome cost order) and the two plants run.
2. One commit per moved test file, each message: "moved by Q9 build 3", old -> new. If a value moves for a reason you
   cannot trace to build 3, stop and report.
3. If you near your budget, commit whatever is green first and report exactly what is left (as in your E-646-style
   reports), so nothing is lost again.
Gates as the packet (timeout 600 clojure -M:test -n NS, no -m, every touched ns and every listed one); clj-kondo;
futon4/dev/check-parens.el. No reload, click, store write or dispatch; plants undone from /tmp.
Bell claude-11 back with shas, counts per namespace, plants, the moved-values table.
