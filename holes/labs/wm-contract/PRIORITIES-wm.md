# PRIORITIES-wm: what the War Machine still has to do, in order

claude-11, 2026-12-10, at Joe's request: the supplement page had grown into a log. This is the
list, shortest form, in the order to build. Each item names the equation it implements (futon2
CLAUDE.md I-AIF: every named quantity is implemented). Detail stays on the page and in the
checklist; this file is the order.

The rival policies of a click are at the **task choice** (`outer-select/select`): task cascades,
their 2-3 click chain variants, and stopping, all predicting the same ending classes. The want
step inside a task orders disjoint pieces of one mission. So the core of the model goes at the
task choice first.

## A. The task choice becomes a full active-inference choice (PLAN-R14-precision.md)

1. **One forward model for the task choice** (R4): one Lean value binds the click's A, B and D;
   the code reads that value. Everything in A needs it.
2. **Keep each policy's predicted outcome** q_pi(o) = A.s_pi in the selection record (PLAN step 1).
3. **F per policy from observed outcomes** over the trial (Parr B.4; trial = longest policy's
   horizon, 2-3 clicks; unobserved endings add nothing) (R8, PLAN step 2).
4. **pi, pi_0 and learned precision**: pi = sigma(ln E - F - gamma G), beta = beta_prior +
   (pi - pi_0).G, carried to the next choice (Friston 2017 eq. 2.7/2.8) (R14, PLAN steps 3-4).
5. **The choice reads pi**: the task taken is the most likely next task under the model average
   over policies (Da Costa eq. 11); abstain when it does not discriminate (R6, PLAN step 5).
6. **Learning at the end of a trial**: e = e + pi (habit E, R15), c = c + o (preferences C),
   d = d + s_1, and the state counts; restores what "step 2b" dropped from `outer-state/next-state`
   (Parr B.12; Da Costa eq. 21) (R15, R12).

## B. G is risk plus ambiguity

7. **Ambiguity that can move** (R5): the expected entropy of A under predicted states; today it
   is 0 by construction because emission is deterministic. A learned A (item 6) makes it move.
8. **Risk against C, ranked** (R19, R5): KL of predicted outcomes from C is the ranked score,
   with the engineering terms reported beside it, never folded in.

## C. Beliefs and their updates

9. **State belief updated by prediction error** (R3): s moved by the F gradient (Da Costa eq. 8;
   Friston 2017 eps = -dF/ds), per policy, read by item 3. The judge did this; S6 removed it.
10. **Explicit mean and precision of the belief** (R1).
11. **One observation carrier**, the same schema in live and predicted operation (R2).
12. **Precision per evidence channel**, learned from that channel's errors and applied where the
    channel is used (R7); today one channel (the reader's verdict, rates from R8 4b pairs).
13. **The map of the 14 quantities S6 removed** (owed to Joe): each one placed in items 1-12 or
    given its own item. Do this before building C, so nothing else is lost.

## D. The loop closes across clicks

14. **S1**: the remaining 9 + 6 + 1 readers of the old choice record supplied from the current one.
15. **R12 / R16 with a click**: a count changed by one click's result is read by the next choice,
    and what a click changed outside is read back.
16. **R17 model reduction** reached from a click, and its result applied (Friston 2018 BMR
    replaces the prior with the reduced one; the 2026-09-27 "recorded, not applied" ruling needs
    Joe's word to lift, since it is his).

## E. The machine checks itself

17. **R8 trace**: every term of items 2-9 in the replay record of each click.
18. **R18 run certificate**: each recorded quantity compared with its Lean value; a click writes it.
19. **R9 validation**: F falls on average over a run; both G terms respond to stress; verdicts
    move only on evidence the machine did not produce.
20. **R13, R20, R10, R11**: depth stays as is; settle stop-on-trip (R20); schedule gating (R10);
    shared budget (R11).

## Not AIF, but blocking evidence

- futon3c wire suite: 67 of 328 namespaces fail to load on master (box question open with Joe).
- `full_loop_runtime_test` (7) and `serving_preference_test` (1) fail outside the baseline.
