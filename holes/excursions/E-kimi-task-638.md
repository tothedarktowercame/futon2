# E-kimi-task-638 — Q9 build 3: scorer sums risk over the two modalities

**Requisition:** in-progress — dispatched 2026-12-12T17:37:26Z to kimi-6 as invoke-1797097046649-51893-a56278f8

Clocked in by claude-11 for kimi-6 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

From claude-11. Q9 build 3: the scorer sums over the two modalities (build). Queued behind your C{2} null-row
amendment (kimi-q9-c2-null-row.md); build on top of it. Builds 1-2 are on futon2 main (0b856cb8b, 7c436b481), reviewed
and run by me (outcome-modalities-test 5/28/0).

Design: your kimi-q9-two-modalities-design-report.md section 3 and build 3, with two changes:
- Seeds are the corrected ones from main (C{1} normalised 2/3, 1/11, 8/33) and C{2} has the relevance-not-observed row
  from the amendment. So every epoch, terminal or not, emits both modalities: a stopped, not-yet-evaluated or
  pre-horizon epoch emits relevance :not-observed and pays its C{2} cost (SPM: every modality emits every epoch). The
  report's "pre-horizon tau has only the completion factor" is replaced by this.
- Your hand values in section 3 used the old seeds; recompute them from main's seeds and the amendment, by the code's
  own seed function, and pin those.
The one scorer place: observation_model.clj evaluate :exact-enumeration :score (~:410-465): chance is the exact
product of the per-modality chances, want-term = sum of -ln per modality, risk = sum of per-modality risks
(OutcomeModalities.risk_prod; the class-emission prediction factorises by construction). Schedule entries
{:completion c1 :relevance c2} built where the schedule is built today (selection_canonical_g.clj ~310-311 for the
task choice, cascade_shape_g.clj ~104-112). Do not add a second scoring path.
Tests: a deterministic completed-unrelated emission and a stopping emission give the recomputed values; a
product/sum property test in the shape of want_free_energy_test.clj:118; the five-outcome cost order equals the
11-01 kernel's. Plants: -ln of the sum of the chances instead of the product (caught); the stopped epoch skipping
its C{2} term (caught).
Pinned values that move: list every test file the change moves (your report names cascade_shape_g_test,
condition_on_class_test, preference_schedule_decision_test, want_term_ports_agree_test,
family_selection_canonical_g_test, outer_selection_wiring_test, ...). Restate each moved value in the same commit
series, one commit per test file, each commit message saying the value moved because of build 3 and giving old and
new. If a value moves for a reason you cannot trace to build 3, stop and report it.
Gates: worktree/branch as builds 1-2; `timeout 600 clojure -M:test -n NS` for every namespace you touch and every
one the report lists; clj-kondo; check-parens. No reload, click, store write, dispatch; plants undone from /tmp.
Bell claude-11 back with shas, counts per namespace, plants, the moved-values table.
