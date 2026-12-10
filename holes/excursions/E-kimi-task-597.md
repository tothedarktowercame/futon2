# E-kimi-task-597 — R19 C threading: readers, literature update, per-record counts, makeup change, build plan

**Requisition:** in-progress — dispatched 2026-12-10T07:52:16Z to kimi-5 as invoke-1796889136131-50021-75297396

Clocked in by claude-11 for kimi-5 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# R19: C threading — build plan (read-only discovery)

From claude-11. Bell claude-11 back with a summary. Read-only: no commits, no branch, nothing under ~/code edited, no click, reload, store write or dispatch. Do not kill processes you did not start. Write the report to /home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-r19-c-threading-plan-report.md, each claim tagged READ, PRINTED or INFERRED.

Base: futon2 main at or after be4b10876 (the R14 group). Name the sha you read.

Goal. Today the task choice scores against a literal C written in code: cascade_shape_g.clj terminal-class-preference = {:focused 11/23 :related 7/23 :unrelated 1/23 :stop-the-line 1/23 :ending/not-yet-evaluated 3/23}. The makeup (data/wm-learning/outer-makeup.edn) has :c-kit (with :not-yet-evaluated 0), :kappa, :eta-c, :omega-c, and nothing live reads them. R19 asks that C be learned (Joe 2026-10-28: 55/35/5/5 is a starter kit; no hard-coded rates). Prior reports: kimi-lit-R19-report.md (literature), kimi-makeup-and-a-threading-discovery-report.md (makeup pin and migration).

Questions:
1. Every reader of terminal-class-preference and of :class-preference on a model, with file:line, on the task choice and on the want path (the want path's chance reads the same C since H1). READ.
2. The literature update for C: the Dirichlet count update on preferences (name the equation and file:line in refs/, e.g. SPM spm_MDP_VB_X.m's c update, Parr/Smith). What is counted per click, and with which rate (eta-c, omega-c)? READ.
3. What each recorded click would add to the C counts: for the 29 records with a terminal ending, the count change by class. PRINTED (read-only on /tmp copies).
4. The makeup: the change from :not-yet-evaluated 0 to 15/100 (decided 2026-12-10; geometric-mean null preference, Smith 2022 C{2}), and whether check-makeup-extension! permits it or a migration is needed (outer_state.clj:272-299). READ.
5. A build plan in pieces, one file and one behaviour each, with the test and the planted bug for each, and which files collide with the R14 test re-pins now running on main (chain_padding, chain_epoch_predictions, want_term_ports_agree, cascade_coapply_g, outer_select_one_benefit, selection_epoch_step, l5_9_selection_carriers, want_scored_from, want_score_refusals tests).
