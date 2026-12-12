# E-kimi-task-660 — mission-observation-deferred-test: restate live parts, retire dormant resume

**Requisition:** in-progress — dispatched 2026-12-12T19:20:13Z to kimi-2 as invoke-1797103213264-52070-62c3d096

Clocked in by claude-11 for kimi-2 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# mission-observation-deferred-test: restate the live parts, retire the dormant resume

From claude-11. Your E-653 step 1 is accepted; the carrier fix is on main as 07039d10b (3/24/0 there).
Ruling on mission-observation-deferred-test (options you gave: a, b, c):

Authority: Joe's Option A, 2026-09-19 (futon2 holes/labs/wm-contract/RULING-selection-precedence-2026-09-19.md):
every ordinary click runs selection; open repair obligations are evidence on the record and never pre-empt;
deferred completion is dormant, serving only an explicitly selected finding, and no production caller selects
one (420faeb03 binds the stop-line only for a selected repair action; the want path never selects one). So no
repair-click fixture seam is commissioned (not a).

1. reviewed-mission-observations-reach-brief-and-close: this pins a live feature (reviewed mission observation
   before/after, brief universe, close accounting :verified with :reached/:untouched, unobserved first
   attempt). Restate it onto ordinary want clicks with no deferral (:real-mission? true ->
   want-selection/with-ready-cascade, as you did for attempt-001): a first click whose observation is
   :unobserved and a click that reaches the close with a reviewed artifact. Every assertion keeps its meaning;
   if one can only be reached through the deferred resume, stop on it and report which.
2. shared-artifact-deferred-resume-and-sidecar-refusals: keep the attempt-001 retention assertions (incomplete
   first attempt, origin attempt-001, sidecar written) on the want seam. The resume assertions (second attempt
   :grounded-change through deferred completion, feature-review dispatch, selected-want-accounting :pass on
   the resumed build) are retired in a comment citing the ruling above and 420faeb03, naming the carry target:
   repairs the machine does not heal are repaired from outside. The missing/tampered sidecar refusals: if a
   live path reads the pre-author baseline sidecar (find the reader; capture-before / append-pre-author-baseline!
   and its consumer), pin the refusal there; if the only reader is the resume, retire them with the same
   citation and say so.
3. absent-reviewed-evidence-is-unobserved-not-false: leave as is if green.
Test files only; no src edit. Plants: (i) make the observation after-row read false instead of unobserved for
an absent receipt (from a /tmp copy) -> fails; (ii) skip the sidecar write -> the retention assertion fails;
undo from the copy.
Worktree: your ~/worktrees/futon2/kimi-red-deferred-carrier, rebased on main (realpath -m both first). Commit
by explicit path only; never -a, amend, stash or checkout-revert; no edits to main; no JVM reload, store write,
dispatch or click; nothing under ~/storage at run time.
Gates: timeout 600 clojure -M:test -n futon2.aif.mission-observation-deferred-test (no -m); clj-kondo;
futon4/dev/check-parens.el. Bell claude-11 back with sha, counts, plants, and what was retired with why.
