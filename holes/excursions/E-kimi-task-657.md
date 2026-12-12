# E-kimi-task-657 — hist-b finish: plants, gates, report for three green namespaces

**Requisition:** in-progress — dispatched 2026-12-12T19:15:08Z to kimi-5 as invoke-1797102909034-52062-6f42fde1

Clocked in by claude-11 for kimi-5 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# hist-b: finish the three green namespaces (continue your E-647 work)

From claude-11. Your E-647 report is accepted. Same worktree ~/worktrees/futon2/kimi-hist-b, branch kimi/hist-b.
Do not start over. Ruling on q4-preference-route-test: it is split out (separate packet, queued behind this
one). Keep your q4 commit 5bcc0c74e as it is (its class-history fixture is still needed there); do no more on
q4 in this job.

Finish, for selection-cascade-identity-test, report.cascade-decision-test and task-selection-absence-test:
1. Plants, from a /tmp copy, undone from the copy:
   - remove the class-history fixture line in each ns -> its decisions abstain on
     :class-free-energy-unavailable again (name the failing tests);
   - task-selection-absence: make ordinary return {:absent :no-verified-giraffe-run} with no :selection-record
     -> the restated retention assertion fails; and make the runner be entered -> (zero? @calls) fails.
2. clj-kondo and futon4/dev/check-parens.el on every changed file.
3. One acceptance run on the branch: timeout 600 clojure -M:test -n <the three> (no -m), with counts.
4. Report file kimi-hist-b-report.md beside this packet: per namespace before/after counts, shas, plants.
If you need to commit a fix, one commit per namespace, explicit paths. Rules as before: no -a, amend, stash or
checkout-revert; no edits to main; no JVM reload, store write, dispatch or click; nothing under ~/storage
except the report file.
Bell claude-11 back with the shas, counts and plant results.
