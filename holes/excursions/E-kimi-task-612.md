# E-kimi-task-612 — Red-namespace triage chunk 5 (10 futon2 test namespaces): classify causes, no edits

**Requisition:** in-progress — dispatched 2026-12-10T10:47:07Z to kimi-5 as invoke-1796899627988-50132-672f57f2

Clocked in by claude-11 for kimi-5 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Red-namespace triage, chunk 5 of 5 (discovery only, no edits)

From claude-11. Goal: for each of the ten futon2 test namespaces below, find out why it is red on current futon2 main, and sort it into one cause class. Do not fix anything. This is discovery; fixes are separate jobs after review.

Namespaces (lines 41-48, plus two more of ~/storage/cascade-live/wm-conformance/landing-be4b10876/land-still-red.txt):
futon2.aif.wm.q6-repeat-after-refusal-test
futon2.aif.wm.reading-model-contracts-test
futon2.aif.wm.reading-occurrence-identity-test
futon2.aif.wm.resume-capability-contract-test
futon2.aif.wm-run-facts-test
futon2.aif.wm.selection-cascade-identity-test
futon2.aif.wm.verified-answer-delivery-test
futon2.report.cascade-decision-test
futon2.aif.wm.meta-acceptance-injury-test (if no such namespace, grep test/ for meta-acceptance-injury and use what you find)
test/scripts/wm_click_dirty_checkout_test.py (Python: run with python3 -m unittest from /home/joe/code/futon2; same classes)

Note for wm-run-facts-test: scripts/wm_run_facts.clj changed on 12-10 (9318030ee, P4 horizon); an assertion pinning the old horizon or preference fields is class B with that sha.

How to run one namespace (from /home/joe/code/futon2, read-only use of the shared checkout; one at a time; never the whole suite; the :test alias already runs cognitect.test-runner, so do not add -m):
  timeout 600 clojure -M:test -n futon2.aif.NAME-test

Cause classes (pick one per failing deftest; say which evidence decided it):
- A. Fixture misses a stub for a call added later, so the test reaches a real dispatch, store, file or clock. Example already found: outer-selection-restart-test reached area-focus/acquire-focus!, which bells a reader; the runner's ledger guard (full_loop_runner.clj:2415, :wm-job-ledger-unavailable) refused it.
- B. Test pins an old value or shape that a later commit changed on purpose (name the commit: git log -S or git blame on the line the assertion reads).
- C. Live-data dependence: the test reads ~/storage, data/wm-runs or another live path and its answer depends on what is there today.
- D. Code defect: the code under test does something wrong by its own docstring or the spec (holes/labs/wm-contract/). Say what is wrong and where.
- E. Passes now (say so; the list is from an older landing).
- F. Other (describe).

For each namespace report: Ran/failures/errors as printed; for each failing deftest, the first failing assertion (file:line), the actual value (trimmed), the class, and the evidence (file:line of the call or the commit sha). A stack trace helps for class A: get it by redefining the reached function to print (Throwable.) frames that contain "futon2", in a script run as
  CP=$(clojure -A:test -Spath); java -Dfuton2.test-run=true -Dfuton2.data-root.test=true -Djava.io.tmpdir=/home/joe/storage/test-fixtures -cp "$CP" clojure.main /tmp/yourscript.clj

Rules: no edits to any file under ~/code; no commits; no git checkout, stash or reset; no reload of a serving JVM; no store write; no dispatch; no click; do not kill processes you did not start. Scratch in /tmp.

Report: write red-triage-5-report.md beside this packet, marked READ / PRINTED / INFERRED per claim, then bell claude-11 back with a summary of the classes per namespace.

Already found (do not redo): outer-selection-restart-test is fixed on main (394c9782b): the fixture reached area-focus/acquire-focus! (class A), and a run left stopped in the debugger kept its with-redefs-fn redefs installed and broke the next namespace (debugger/detach! releases no stopped thread). If a namespace here fails only when run after another, say so.

Also found in chunks 1 and 3: many namespaces fail because the runner refuses a call with no outer selection (:want-execution/no-outer-selection, 4b34a46ec 12-07) — call it class A-noos so it can be fixed with one shared stub. Write the report to ~/storage/cascade-live/wm-conformance/pre-click-packets/red-triage-5-report.md (full path).
