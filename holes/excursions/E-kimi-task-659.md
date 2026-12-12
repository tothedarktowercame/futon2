# E-kimi-task-659 — noos chunk 5 continued: resume-capability-contract + verified-answer-delivery

**Requisition:** in-progress — dispatched 2026-12-12T19:18:31Z to kimi-3 as invoke-1797103111119-52069-23fe5eb1

Clocked in by claude-11 for kimi-3 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# No task choice chunk 5: continue your E-642 work (two namespaces left)

From claude-11. Your E-642 report is accepted. q6-repeat-after-refusal-test is on main as a2f9de37d
(10/111/0 there). Continue in ~/worktrees/futon2/kimi-3-noos, branch kimi/noos-c5, rebased on main
(recreate it if the drift check trips; realpath -m both paths first). Do not start over. Commit by explicit
path only; never -a, amend, stash or git checkout to revert. Test files only; no edit under src/.

Order, one commit per namespace, gates before each:
A. resume-capability-contract-test (baseline 3/23/9F). As planned: restate the two class-B deftests to pin
   what dc4cb42a7 does now (frozen-clauses-refused-before-review -> :open-cascade-review-answer-invalid after
   one reviewer contact; frozen-routing-failure-is-not-a-protocol-violation -> retry :routed), citing
   dc4cb42a7 in the test and the commit message. If the refusal they were written for still exists for some
   other clause, keep a case that reaches it. Wrap the third (A-noos) in a want selection (group 6 method).
   Plants: strip :outer/selection -> :no-outer-selection; put back the old class-B expectation -> fails.
B. verified-answer-delivery-test. Step 1 read-only, then decide:
   What it pins: D4 verified delivery (recognize -> requisition -> frozen author/reviewer -> validate-product
   -> retry). Its old driver (:judge-fn injecting the frozen run001 decision) has been inert since S6 piece 1,
   and the want path's canonical-cascade check refuses a redef'd execution, so the frozen run001 requisition
   (f0ba279a...) cannot go through run-opportunity! without a src change. Drive the D4 pipeline at the
   lowest production entry that still contains every step the test pins, as resume-capability-contract-test
   does. Your probe of execute-selected-cascade! returned :cascade-enactment-open with 0 holes: find what
   entry the real run001 click passed (its record is the fixture's source: read it) and reconstruct that,
   not a guess. Every D4 assertion keeps its meaning; never loosen or delete one. If no production entry can
   carry the frozen requisition without a src change, STOP on this namespace and report the entry, the
   blocking check (file:line is fine in the report) and a proposed fix; do not edit src.
   Plant: make validate-product accept a wrong product (from a /tmp copy) -> the delivery assertions fail.
Acceptance: timeout 600 clojure -M:test -n <ns> (no -m) for each, 0 failures 0 errors (or B stopped with a
report); clj-kondo; futon4/dev/check-parens.el. Hermetic: no run-time writes under ~/storage except the
-Djava.io.tmpdir scratch you already use (list any dirs it leaves; do not delete them).
Report: kimi-red-fix-noos-c5-report.md beside the original packet. Bell claude-11 back with shas, counts,
plants, and the B Step 1 answer.
