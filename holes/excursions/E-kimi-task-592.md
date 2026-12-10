# E-kimi-task-592 — R14 held-state emission and stopping null outcome, scorer build on branch

**Requisition:** in-progress — dispatched 2026-12-10T05:34:48Z to kimi-5 as invoke-1796880888131-49901-be3e13d6

Clocked in by claude-11 for kimi-5 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

Requisition: E-kimi-task-592 — R14 held-state emission and the stopping policy's null outcome, built in the scorer (branch only)

From claude-11. Bell claude-11 back with a summary + commit shas. This builds your own 590 design (kimi-held-emission-design-report.md). Your design is accepted with one decision added (the value x, below). Branch only: this does NOT go to main alone. It lands later together with the click-1 epoch-sum piece, so that the action changes once.

Worktree: `git -C ~/code/futon2 worktree add ~/worktrees/futon2/k5-held-emission -b k5/held-emission main` (resolve both paths first; refuse if the worktree path is inside ~/code/futon2).

Decision on x = c(:ending/not-yet-evaluated) (claude-11, from Smith 2022):
- Smith's C{2} (refs/smith2022.txt:476) gives the null outcome log-preference 0, the loss -1, the win 4: the null sits at the zero point the other outcomes are measured from, "no preference for or against" (:514). With log-preferences centred on their mean, the null's preference is the geometric mean of the terminal preferences. For the counts 55/35/5/5 that is (55*35*5*5)^(1/4) = 14.8; the starter count is 15.
- So the selection C becomes {:focused 11/23 :related 7/23 :unrelated 1/23 :stop-the-line 1/23 :ending/not-yet-evaluated 3/23} (counts 55/35/5/5/15 over 115). x = 3/23 = 0.130; G_stop = ln(23/3) = 2.037. This is below your 0.35 bound, and it lies between the loss and the win, as Smith's grey does.
- The docstring of terminal-class-preference says this and cites smith2022.txt:476 and :514. It also says that the makeup's `:c-kit :not-yet-evaluated` is the same named quantity (today 0, to become 15/100 when the scorer reads C from the makeup, PLAN R19). Do NOT edit the makeup file.

Build, in this order (one commit per numbered item; each with its test, a planted bug and the printed numbers):

1. Held epoch (your build spec 1). In selection_canonical_g.clj, `score`'s pad loop carries the last real epoch's `:model` and pick. A padded epoch after a pick runs `(assoc stop-cand :target last-pick)` under that model, from the carried belief. `scored` reports the pick's `:model`/`:target` for held epochs. Rewrite the :325-329 comment. Fix the citation in the `score` docstring at :464: remove "Da Costa 2020 Table 1"; cite spm_MDP_VB_X.m:7 (MDP.V, T-1 moves) and :520-523 (held-state emission).
   Test: on the 12-04 fixture, :operator-focus padded epochs have q = {:focused 87/91 :unrelated 4/91}, equal to epoch 1's q, and G = 0.6386 (= epoch 1's 0.1386 + the 0.5 novelty that is not re-earned). Plants that the test must catch: (i) re-apply the pick's units on the held epoch (prints 0.1386); (ii) keep the :no-pick target (prints {:stop-the-line 1}).
   Print the table of your report (all 14 policies, today vs built) from the built code.

2. Stopping from D (your build spec 2). The stop model's terminal emission becomes {:ending/not-yet-evaluated 1} through the stop model's own class-emission path. Do not change `class-of-state`'s :stop-the-line branch at observation_model.clj:274; it keeps its meaning for picks that reach no acceptance. terminal-class-preference gains the null entry with the values above. Stopping q = {:ending/not-yet-evaluated 1} at every epoch, the horizon included.
   Tests: G_stop per epoch = ln(23/3) exactly (state the tolerance). On 12-04 the stopping row is not the G minimum. Name and pin the guard: a stopping epoch's emission given to condition-on-class refuses :ending-not-terminal (pin the refusal; no workaround).
   Plant: the null preference at 0 (the test must see an infinite or refused G); restore.

3. The effect on every other policy, printed (no commit needed if nothing changes in code): on 12-04, for each of the 14 policies, give G per epoch and summed before and after items 1-2. State whether every non-stopping policy's real-epoch risk moved by exactly -ln(1-x) = ln(115/100) = 0.1398, and say where it did not and why. Before-and-after argmin of G and of pi at click 1, under today's click-1 rule (G from epoch 1 only). Also give the digest(s) that change (model/provenance digest, nothing_beats_stopping digest if it reads the terminal preference): names and old/new values.

Gates: clj-kondo 0/0 on changed files, futon4/dev/check-parens.el, the selection_canonical_g, cascade_shape_g, observation_model, selection_remaining_g and outer_select test namespaces. The failure list must be identical to main's (known pre-existing failures: outer_state_wiring 8F+1E, outer-menu-wiring 3F+4E; name any other). Use `clojure -M` with a test runner form, not `-M:test -e`; long runs via bg.py. Commit by explicit path on k5/held-emission. No amend, no stash, no checkout reverts. Planted bugs are restored from your own /tmp copy and checked with cmp. Report: kimi-held-emission-build-report.md beside this packet, with READ/PRINTED/INFERRED tags as before.

Do not edit: the makeup file, outer_state.clj, full_loop_runtime.clj, outer_select.clj, task_trial.clj, task_epoch_choice.clj, pipeline-pattern-cascade.html. No click, reload, store write (copies in /tmp only), dispatch. Do not kill processes you did not start.
