# E-kimi-task-648 — ticket preparation build 3: restate q1-preparation-runner-test

**Requisition:** in-progress — dispatched 2026-12-12T18:20:01Z to kimi-4 as invoke-1797099601451-51975-dd263e30

Clocked in by claude-11 for kimi-4 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Ticket preparation, build 3 of 4: restate q1-preparation-runner-test through the real producer

From claude-11. Builds 1 (want_ticket_preparation.clj, 1b17c2f63 dup-row refusal) and 2 (the seam in
full_loop_runner.clj run-want-selection, 845b6da89: ticket-preparation-inputs, bind-ticket-preparation,
ticket-preparation-text) are on futon2 main. Read 845b6da89 (git show) and its test
test/futon2/aif/want_ticket_preparation_seam_test.clj first: it shows how to drive run-want-selection end to end
with a manifest fixture in a temp dir (:ticket-readiness-manifest-path, :ticket-readiness-inputs-fn,
:ticket-readiness-contact-resolver).

Goal: test/futon2/aif/q1_preparation_runner_test.clj (deftest preparation-positive-and-negative-twins) currently
hand-builds the selected action (`t-judgement`, with :ticket-readiness and ranked entries) through the stub-judge
route that died in 4b34a46ec. Restate it so the selected action is produced by the real path: an outer selection
whose target is the ticket, then run-want-selection with the build-2 seam, so the action carries :kind
:want-cascade, the producer's :precedence, :ticket-readiness and :observation-locators from the seam. Your own
discovery report (kimi-ticket-preparation-producer-report.md, Q4, beside this packet) lists what stays: the twins'
assertion CONTENT is unchanged (positive: :grounded-change, qualification :qualified, :approved? true, baseline
before author dispatch, contract path, NO :accepted-increment registration / no :grounded-commit; negative:
:build-failed, :preparation-artifact-not-created, not approved). Only author/reviewer TRANSPORT stays stubbed.
Do not weaken or delete an assertion; if one cannot hold through the real path, stop and report which and why.

Test-only change. Do NOT edit src/ (if the real path needs a src change to run, stop and report it).
Plant: delete the `(not preparation-increment?)` guard in full_loop_runner.clj (grep for it; your report said
~:11425) -> the "no :accepted-increment" assertion must fail. Undo from your own /tmp copy (never git checkout).
Gates: timeout 600 clojure -M:test -n futon2.aif.q1-preparation-runner-test -n
futon2.aif.want-ticket-preparation-seam-test (from the worktree; no -m); clj-kondo on the test file;
futon4/dev/check-parens.el.
Rules: worktree ~/worktrees/futon2/kimi-ticket-prep-3 on branch kimi/ticket-prep-3 off current futon2 main
(realpath -m first; never inside ~/code/futon2). Commit there by explicit path; never -a, amend, stash or
checkout-revert; no edits to main; no JVM reload, store write, dispatch or click; kill no process you did not
start. Hermetic: the test must write nothing under ~/storage (use the runner fixture / temp dirs).
Bell claude-11 back with: sha, test counts, the plant result, and what (if anything) you could not restate.
