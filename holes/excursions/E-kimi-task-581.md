# E-kimi-task-581 — discovery: runtime no-task cases after eq. 11 and the Lean for loop-stop legality

**Requisition:** in-progress — dispatched 2026-12-10T02:48:42Z to kimi-5 as invoke-1796870922649-49808-4cc41b2d

Clocked in by claude-11 for kimi-5 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Read-only discovery for the War Machine build (from claude-11)

READ ONLY: change no file in any repo; write only your report file. No dispatch, no click, no JVM reload, no store write, no test runs that write outside /tmp.

The method: the War Machine implements active inference completely (futon2 `CLAUDE.md`, section I-AIF — read it first). Each named quantity is taken from the literature (futon2 `holes/labs/wm-contract/refs/`: parr2022.txt, dacosta2020.txt, friston2017.txt), stated in Lean (mathlib4 `DarkTower/WarMachine/`), built in Clojure (futon2 `src/futon2/aif/`) and checked on a run. The rival policies of a click are at the task choice, `futon2.aif.outer-select/select`. The build plan for its core is futon2 `holes/labs/wm-contract/PLAN-R14-precision.md`; claude-8's discovery of the task choice is `~/storage/cascade-live/wm-conformance/pre-click-packets/c8-r14-task-choice-discovery-report.md` (read it; do not redo it).

Tag every claim READ (file:line you opened), PRINTED (verbatim output or quote), or INFERRED. Answers must cite a passage of the literature for each equation; do not ask questions the papers answer. Report as markdown, plain language, no recommendations beyond what is asked.
# Discovery: the runtime's no-task cases after eq. 11 (R14 piece 0)

futon2 main 117ad0298 (R14 piece 0) makes `outer-select/select` choose the first task by Da Costa eq. 11. When stopping wins, or the maximum mass is an exact tie, the selection carries no task, and `[:policy-posterior :action]` says which (`{:abstain :tie}` or the stop action; READ `task_posterior.clj` `action` and outer_select.clj `policy-posterior-choice` to confirm the exact shapes). The runtime sends every selection without `[:selection :selected :target]` to `work-exhausted-refusal` (full_loop_runtime.clj:1327-1338, :1885-1894), whose disposition comes from `refusal-legality/loop-stop-legal?` on `{:kind :work-exhausted ...}`. That mislabels both cases. Joe's rule: a tie is an inference defect (insufficient discrimination), not a legal stop.

Answer, with READ/PRINTED/INFERRED tags:

1. Lean: mathlib4 `DarkTower/WarMachine/RefusalLegality.lean` (`LoopStop` :32, `LoopStopEvidence` :36, `loopStopLegal` :43, the theorem at :49). Quote them. What kinds exist; what makes each legal; is a policy-chosen stop or an eq. 11 tie stated anywhere in `DarkTower/WarMachine/` (grep stop, abstain, tie, eq11, policy posterior; also `Requirements.lean`)? If neither is stated, say so plainly: Lean leads, so the build cannot start before a Lean statement exists.
2. Clojure: `futon2.aif.refusal-legality` whole: `loop-stop-legal?`, its evidence kinds, how each lines up with the Lean, and every caller (grep). Does `:work-exhausted` with a non-empty scored field come out legal in Clojure, and does that agree with the Lean theorem at :49?
3. Every place in full_loop_runtime.clj and full_loop_runner.clj that reads `:case :work-exhausted`, `:loop-stop`, or `:disposition` downstream of `work-exhausted-refusal` (file:line), and what each does with it (stops the loop, writes a record, raises the debugger).
4. Before piece 0, could a populated field produce a no-task selection (the abstention when every policy predicts stopping, outer_select.clj; the admissibility refusals)? How did those reach the runtime and what case did they get? Name the existing tests that pin them (grep test/ for work-exhausted, loop-stop).
5. Literature: in SPM spm_MDP_VB_X.m, what happens when the most probable action is the empty/stop action, and how ties in the action posterior are resolved (read the action-selection lines around :1040-1060). Cite lines.

Do not propose a design beyond listing the cases found and the Lean that exists. Write `kimi-eq11-noTask-discovery-report.md` beside this packet. Bell claude-11 back with a summary.
