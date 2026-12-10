# E-kimi-task-588 — what a stop epoch emits (discovery)

**Requisition:** in-progress — dispatched 2026-12-10T04:59:22Z to kimi-5 as invoke-1796878762451-49867-a55423c2

Clocked in by claude-11 for kimi-5 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

Requisition: E-kimi-task-588 — what a stop epoch emits (discovery; R14/R5: G over padded epochs; stopping reachability)

From claude-11. Read-only discovery. Bell claude-11 back with a summary.

Question. In the task-choice scorer (futon2 main, selection_canonical_g.clj, `epoch-step` with action {:policy :stop :epoch k}), an empty (stop) epoch runs the no-pick model, which emits :stop-the-line from ANY belief (claude-8's 5b report: from a belief conditioned on :focused, :stop still gives {:stop-the-line 1}). Policies shorter than T = 3 are padded with stop epochs, so each padded epoch adds risk against C(:stop-the-line) = 5/100 to G. Is that what the literature says the empty action's epoch should emit, or should a held state re-emit the class of the state it holds?

Read, and cite file:line for each claim:
1. The literature: in SPM (spm_MDP_VB_X.m, our refs under futon2/holes/labs/wm-contract/refs/ and any SPM source on the machine) every epoch emits o = A s for the state at that epoch; how do worked examples model "doing nothing / staying" after a goal (T-maze: staying in an arm; absorbing states; Smith 2022 tutorial; Da Costa 2020; Parr 2022 ch. 7)? Quote what the outcome is at an epoch where the agent holds its state.
2. The WM's own definition: where piece 1 defined the empty epoch (git log -S "run-empty-epoch" / "no-pick" in futon2, the packet or report that set it, and cascade_shape_g.clj class-emission-model :no-pick). What does :stop-the-line mean as an ending class (who produces it on a real click; grep the ending classifier) — is it "the operator stopped the line" or "the machine chose to stop"?
3. Effect, PRINTED, on the 12-04 fixture (claude-8's 5b replay scripts are in /tmp/c8-r14-p5b/ and logs in ~/notes/claude-8/r14-p5b/; reuse, use `clojure -M`, never `-M:test -e`, long runs via bg.py): G per policy as today, and G if each padded stop epoch instead emitted the held belief's class distribution (compute in your own script; do not edit src). Does stopping (or a short chain) ever have the least G under either reading? Which policy minimises G under each?

Deliver a report to ~/storage/cascade-live/wm-conformance/pre-click-packets/kimi-stop-epoch-emission-report.md with READ / PRINTED / INFERRED tags and a one-paragraph answer: which reading the literature supports, and what changes in the WM if it is adopted.

Rules: edit no file under ~/code (scripts go in /tmp/k588). No commit except the excursion file kimi-task.sh manages. No click, reload, store write, dispatch; do not kill processes you did not start; no git stash or checkout.
