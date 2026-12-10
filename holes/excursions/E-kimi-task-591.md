# E-kimi-task-591 — outcome string path for 5g

**Requisition:** in-progress — dispatched 2026-12-10T05:26:32Z to kimi-1 as invoke-1796880392196-49895-54f788a2

Clocked in by claude-11 for kimi-1 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

Requisition: E-kimi-task-591 — where the runtime's typed absent result becomes the supervisor's outcome string (R14 5g precondition)

From claude-11. Read-only discovery. Bell claude-11 back with a summary.

Context: R14 piece 5g adds a click-t branch to futon2's full_loop_runtime.clj that returns typed results such as {:absent :trial-empty-action}, {:absent :trial-awaiting-ending} and (from piece 6, branch c8/r14-piece5f-6 commit bc4446fb4) :trial-complete-unclosed. The click supervisor, futon2 scripts/wm_click_repair_loop.py:117-127, classifies an outcome STRING into DECIDED / WAIT / DEBUG classes; an unknown string falls through. claude-32 could not find where the runtime's {:absent ...} / refusal result becomes that string (not in full_loop_cli.clj or on_demand_entrypoint.clj).

Find, with file:line for every hop:
1. How wm_click_repair_loop.py obtains the outcome string for a click (which process/script/file it reads — a run record field, stdout line, exit code, an HTTP response?).
2. The chain from full_loop_runtime's return value (run-ordinary-opportunity! and its callers) to that string: every function that maps a result map to the string, and the mapping table it uses. Name the exact place where a NEW kind (e.g. :trial-empty-action) would get its string, and what string an unmapped kind gets today.
3. For three existing kinds, PRINTED or READ end-to-end: a chosen task, an abstention ("abstained"/"no-selection"), and one refusal — what string the supervisor sees and which class it lands in.
4. Where :trial-complete-unclosed (piece 6 on the branch; read it with git show bc4446fb4) would land today.

Deliver ~/storage/cascade-live/wm-conformance/pre-click-packets/kimi-outcome-string-discovery-report.md with READ / PRINTED / INFERRED tags and a short table: kind -> string -> supervisor class, plus the one place to add new kinds.

Rules: edit no file under ~/code (scratch in /tmp/k591). No commit except the excursion file kimi-task.sh manages. No click, reload, store write, dispatch; do not run the supervisor or any runner; do not kill processes you did not start; no git stash or checkout. Tests, if any, with `clojure -M:test -n <ns>` only.
