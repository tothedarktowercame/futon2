# E-kimi-task-590 — held-state emission design

**Requisition:** in-progress — dispatched 2026-12-10T05:11:16Z to kimi-5 as invoke-1796879476852-49885-0ab3345a

Clocked in by claude-11 for kimi-5 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

Requisition: E-kimi-task-590 — the held-state emission: design for the empty action (follow-on to 588)

From claude-11. Read-only design discovery. Bell claude-11 back with a summary.

Decided from your 588 report: the empty action is SPM's held state — transition identity, and the epoch emits the outcome of the state it holds (spm_MDP_VB_X.m:520-523; Parr 2022 :6733; Smith 2022 :514). The :no-pick model's {:stop-the-line 1} from any belief goes; :stop-the-line stays what the classifier means by it (a machine-side typed failure, run_ending_classification.clj:137-139).

Two cases need a concrete design before claude-8 builds it (with the click-1 epoch-sum piece, one digest change):

(a) A stop epoch after at least one pick (padded epochs; a stop at click t > 1). The held belief is the carried belief after the last pick. Which emission model and target produce "the outcome of the held state": the last pick's own model and target applied to the carried belief? Read selection_canonical_g.clj epoch-step and observation_model.clj class-of-state, and say exactly which model/target, with file:line, and whether applying it again re-applies the pick's units (it must not: B is identity, the state does not move). PRINTED on 12-04: per policy, the epoch q and epoch G of each padded epoch under this design.

(b) The stopping policy from D (no pick ever). The held state is the starting state; in Smith 2022 it emits a 'null' outcome with no preference for or against (:514, :754, :838). In the WM's terms, what is that outcome and its preference? Candidates to assess against the literature, not an exhaustive survey: the existing :not-yet-evaluated class (c-kit 0 today — read how C treats it, task_learning.clj initial-c and cascade_shape_g.clj :35-39, and whether a 0 there gives -ln 0); or a null outcome whose risk term is 0 relative to C. Recommend one, with the passage that supports it, and say whether it needs a new named quantity (a makeup key, a C entry) — if so, name it; nothing is to be removed or proved away. PRINTED on 12-04: stopping's G under your recommendation vs today, and whether stopping then ever has the least G.

Also: the piece-1 docstring cites Da Costa 2020 Table 1 for padding; give the correct citation (SPM MDP.V shape, spm_MDP_VB_X.m:7) and the file:line of the docstring to fix.

Report to ~/storage/cascade-live/wm-conformance/pre-click-packets/kimi-held-emission-design-report.md, READ / PRINTED / INFERRED tags, ending with a short build spec (functions, files, tests that would pin it, the plant that a test must catch).

Rules: edit no file under ~/code (scripts in /tmp/k590). No commit except the excursion file kimi-task.sh manages. `clojure -M`, never `-M:test -e`; long runs via bg.py. No click, reload, store write, dispatch; do not kill processes you did not start; no git stash or checkout.
