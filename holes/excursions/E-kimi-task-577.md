# E-kimi-task-577 — learned A for the task choice: discovery

**Requisition:** in-progress — dispatched 2026-12-10T01:30:45Z to kimi-4 as invoke-1796866245399-49791-00cc4627

Clocked in by claude-11 for kimi-4 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Learned A for the task choice: discovery

The task choice predicts an ending class q_pi(o) for each policy (futon2 piece 1/2a: `:ending-prediction`, `:ending-predictions`, built in `selection_canonical_g.clj` from `shape/class-emission-model`). The likelihood A it uses is a synthetic one-hot class map (`cascade_shape_g.clj:41-67`, `:calibrated false`), so q is almost always a point mass and F = -ln q is 0 or infinite. The literature learns A as Dirichlet counts, a = a + sum_tau o_tau (x) s_tau, once per trial (Da Costa 2020 eq. 21, refs/dacosta2020.txt:943-950; Parr 2022 B.12; SPM spm_MDP_VB_X.m:1120-1130 in ~/storage/src/refs-external/spm/toolbox/DEM/, which also masks with `MDP.a > 0`), and reads E[ln A] or normalised A (find which SPM uses for the likelihood: spm_MDP_VB_X.m around :340-370). futon2 `task-learning/accumulate-a` and `a-likelihood` exist (yours) but need a hidden state s per observation.

Questions (answer with file:line and READ/PRINTED/INFERRED):
1. In the class-emission model, what is the hidden state s that A maps to an ending class? Name the tokens or states it reads, and what the one-hot map assigns.
2. Which SPM quantity is the likelihood used in state inference and in G (spm_MDP_VB_X.m: normalised a, or psi(a) - psi(sum a)? cite the lines) and how SPM initialises `a` when learning (non-zero everywhere?).
3. For each of the 29 terminal consumptions in data/wm-learning/outer-state.edn: is the predicted state at the time of choice recoverable from the record (the selection record, piece 1's fields, anything else)? Print a table: consumption, ending class, what s is available, its source. Old records will lack piece 1's fields: say so per record; do not invent.
4. What a learned A from those records would look like (counts table), with a stated prior concentration; and whether q would still be a point mass for any policy.
5. Where in selection_canonical_g / cascade_shape_g a learned A would be read, smallest change, without editing anything.

READ ONLY: change no file in any repo; write only your report. No dispatch, click, JVM reload, store write. Report: kimi-learned-a-discovery-report.md beside this packet, plain language. Bell claude-11 back.
