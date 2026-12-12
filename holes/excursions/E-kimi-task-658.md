# E-kimi-task-658 — q4-preference-route-test through the entry that builds the Q4 carrier

**Requisition:** in-progress — dispatched 2026-12-12T19:15:09Z to kimi-5 as invoke-1797102909711-52063-971ef461

Clocked in by claude-11 for kimi-5 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# q4-preference-route-test: clicks need a task choice (A-noos)

From claude-11. Repo /home/joe/code/futon2. Continue on your branch kimi/hist-b in ~/worktrees/futon2/kimi-hist-b
(after kimi-hist-b-finish.md is done), rebased on main if main moved. Commit by explicit path only; never -a,
amend, stash or git checkout to revert.

What you found (E-647): with the class-history fixture in place the ns is still 4/61/36F/5E. click! calls
runner/run-opportunity! with no :outer/selection and abstains at :selection with
:want-execution/no-outer-selection (guard 4b34a46ec); it used to inject the decision through :judge-fn, dropped
as inert by 4f0a9f9c0. With a canned want-selection/outer-selection it passes selection, then fails
:pre-author-baseline-unavailable at :construction, and the want-path :decision has no :selection-certificate /
Q4 carrier.

Fact to start from: the live path does produce the Q4 carrier. The exporter reads it at
[:decision :selection-certificate :q4 :policies] (scripts/wm_run_facts.clj ~:479-515), the carrier is built in
src/futon2/aif/wm/cascade_decision.clj ~:1406, and the rehearsal clicks on copies of the live runs hold Q4 at
horizon 3 (record E-final-plop-before-next-click.md, the "Lean reader" lines). So the test must reach the
decision that builds it. That decision is the reading-family / cascade decision, not the want step.

Step 1 (read-only, report before editing): which entry point in production builds
[:decision :selection-certificate :q4] on a click today, and with what inputs? Trace from cascade_decision.clj
~:1406 back to its caller(s) on the click path. Say whether this test can reach it through
runner/run-opportunity! with a want selection (the group 6 method: `git show 8576775ba b3f05252b 2c343ede9
cb014902f c208987df`, test_support/want_selection.clj), or only through a lower entry (cascade-decision directly,
as report.cascade-decision-test does).
Step 2: restate the test through the entry Step 1 found. Every Q4 assertion keeps its meaning: the carrier holds
every compared policy's terms at every step; a Q6-forbidden policy stays compared; mixed horizons hold under the
per-step normalization; forged and lost evidence is refused by q4/verify-record. Never loosen or delete one; if
one cannot be kept, stop and report why. :pre-author-baseline-unavailable is the known environment debt (4a in
want-after-selection-click-test); if your path hits it, use that file's treatment and say so.
If passing needs a src change, stop and report.

Acceptance: timeout 600 clojure -M:test -n futon2.aif.wm.q4-preference-route-test, 0 failures, 0 errors.
Plants: (a) strip the want selection / bypass the entry -> abstains or no carrier, tests fail; (b) in a /tmp copy
of q4_preference.clj, make verify-record accept a forged carrier -> forged-and-lost-evidence-is-refused fails;
undo from the copy. clj-kondo + check-parens. Hermetic: nothing under ~/storage.
Report kimi-q4-route-noos-report.md beside this packet; bell claude-11 back with shas, counts, plants and the
Step 1 answer.
