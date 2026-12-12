# E-kimi-task-661 — red triage 3 resumed: r20-reading-beta held-input, 7 class-observation-scoring reds, 3 want-execution tie reds (report only)

**Requisition:** in-progress — dispatched 2026-12-12T19:45:45Z to kimi-7 as invoke-1797104745258-52108-1ef2fc17

Clocked in by claude-11 for kimi-7 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Red triage 3: eight pre-existing failures in two namespaces

From claude-11. These tests are red on futon2 main (now 6dd181a67 or later) and were red before the last two
merges (E-650, E-651). Nobody is working on them. Goal: each one either green for the right reason, or a typed
report of a src defect. Discovery first: classify every failure before you change anything.

Failures on main (timeout 600 clojure -M:test -n <ns>):
1. futon2.aif.r20-reading-beta-test — held-input-certification-and-consumer: 8 FAIL (lines 64-77) + 1 ERROR
   (decision_gate.clj:84). It was 10F/1E before E-650 (053d4c9b2), which tightened
   affective-level/carried-valence-prior: a missing/foreign/old-schema predecessor now refuses typed, and
   fixtures must declare the cold start explicitly (see test/futon2/test_support/reading_route.clj for how).
2. futon2.aif.class-observation-scoring-test — 7 FAIL:
   active-repair-precedes-ticket-parent-explicitly (485, 492), parent-source-kind-is-recorded (462),
   production-relation-context-resolves-from-futon3c (634), relation-context-is-working-directory-independent
   (532), shared-relation-producer-classifies-both-paths-alike (381, 2).

3. futon2.aif.want-execution-test — 3 FAIL, all tie tests (red on main 52/142/3F at 242464f25):
   a-tie-stops-before-publishing-and-authoring, two-policies-at-exactly-equal-minimum-g-bind-nothing,
   a-tie-above-a-unique-minimum-does-not-stop. Joe's standing ruling: a tie is an inference defect, so a tie
   test that no longer behaves as pinned is a validity question: say what the code now does on an exact tie
   (stop, bind nothing, pick one?) and which commit changed it. Do not restate these three; report them
   (class A or C) and stop on them.

Resuming after the Kimi quota stop (E-656 failed after 27 tool calls): your worktree
~/worktrees/futon2/kimi-red-triage-3 has an uncommitted edit to r20_reading_beta_test.clj; continue from it.

Step 1 (read-only): for each failing test, find the commit that made it red (git log -S / bisect over the
test's src dependencies) and classify it:
  A. stale test: src changed on purpose (cite the commit and what it says), the test pins the old behaviour;
  B. environment: the test reads something outside the repo (a futon3c path, the cwd, a live store) — say
     exactly what;
  C. src defect: the test is right and src is wrong.
Step 2: fix A by restating the expectation from the commit that changed it (never weaken an assertion to
pass: if you would delete or loosen one, say why in the commit message and the bellback). Fix B by making the
test hermetic (fixtures under test/, no reads of ~/code/futon3c or ~/storage at run time unless the test is
explicitly an integration test, in which case say so). For C, STOP on that test: do not edit src; report the
defect, the commit that introduced it and a proposed fix.
One commit per namespace. For each fix, a plant: put back the cause (or the old expectation) and show the test
fails; undo from your /tmp copy.

Rules: worktree ~/worktrees/futon2/kimi-red-triage-3 on branch kimi/red-triage-3 off main (resolve both paths
with realpath -m first; the worktree must not be inside ~/code/futon2). Commit by explicit path only; never
-a, amend, stash or checkout-revert; no edits to main; no JVM reload, store write, dispatch or click; kill no
process you did not start; nothing written under ~/storage.
Gates: timeout 600 clojure -M:test -n <ns> (no -m); clj-kondo; futon4/dev/check-parens.el.
Bell claude-11 back with: the classification table (test, class, causing commit), shas, counts per namespace,
plant results, and any C reports.
