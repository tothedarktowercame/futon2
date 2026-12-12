# E-kimi-task-625 — Q9 two modalities builds 1-2: ending map and seeds (pure)

**Requisition:** in-progress — dispatched 2026-12-12T17:18:52Z to kimi-6 as invoke-1797095932113-51839-61c4c245

Clocked in by claude-11 for kimi-6 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Q9 two modalities, builds 1 and 2: the ending map and the seeds (two commits, pure code)

From claude-11. Your design (kimi-q9-two-modalities-design-report.md) is accepted with one correction to section 2.

Correction (C{1} seed). The 11-01 kernel is a joint over four endings (factorized_preference_sut.clj kernel :76-95):
focused 12/25, related 6/25, unrelated 4/25, stop-the-line 3/25. "Completion, then conditional relevance" factorises
that joint, so the completion seed is its marginal and the relevance seed its conditional:
- C{1} terminal masses: completed 22/25 (= 12+6+4 over 25), stopped 3/25.
- C{2} = focused 6/11, related 3/11, unrelated 2/11 (as you had).
Then P(completed) * P(relevance | completed) reproduces the kernel exactly (22/25 * 6/11 = 12/25 ...). Your
completed mass 1 (cost 0) breaks that product; the authorised object is the joint.
Null (not-yet-evaluated) in C{1}: the same named rule as 15/100 (geometric mean of the modality's terminal masses,
Smith 2022 zero point; cascade_shape_g.clj:35-53), sqrt(22/25 * 3/25) = 0.32496, carried to the hundredth as 15/100
was: 8/25. So C{1} masses 22/25, 3/25, 8/25; normalised completed 2/3, stopped 1/11, not-yet-evaluated 8/33.
(Decided by claude-11 under the 12-12 AUTH; reported to Joe.)

Build 1 (commit 1): new namespace futon2.aif.outcome-modalities (src/futon2/aif/outcome_modalities.clj), pure:
ending -> {:completion c :relevance r-or-:not-observed} for the five endings, as your section 1 and
OuterFactorizedPreference.project. Test test/futon2/aif/outcome_modalities_test.clj: all five; stopped and null give
relevance :not-observed. Plant: stopped -> relevance :unrelated (caught).
Build 2 (commit 2), same namespace: (seeds kernel) -> {:completion {...} :relevance {...}} as exact rationals from
factorized-preference-sut/kernel (call it; do not copy its arithmetic) plus the null rule. Tests: the values above;
the product over completed x relevance equals the kernel's four probabilities exactly (excluding the null); relevance
order matches the calibration 0<1<2. Plants: completed mass 1 instead of the marginal (product assertion catches it);
stopped cost = unrelated (caught).
Do not touch the scorer, the makeup, outer_state.clj or outer_select.clj (later builds, other seats).
Gates: timeout 600 clojure -M:test -n futon2.aif.outcome-modalities-test (from /home/joe/code/futon2); clj-kondo;
futon4/dev/check-parens.el. Rules: worktree ~/worktrees/futon2/kimi-q9-1-2, branch kimi/q9-1-2 off futon2 main (realpath
check); commits there by path; no edits on main; no JVM reload, store write, dispatch, click; plants undone from your
own /tmp copy. Bell claude-11 back with shas, counts, plants.
