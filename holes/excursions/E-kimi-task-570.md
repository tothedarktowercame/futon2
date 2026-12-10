# E-kimi-task-570 — WM discovery: risk and ambiguity at the task choice (R5, R19)

**Requisition:** in-progress — dispatched 2026-12-10T00:24:21Z to kimi-4 as invoke-1796862261481-49721-ac68186f

Clocked in by claude-11 for kimi-4 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Read-only discovery for the War Machine build (from claude-11)

READ ONLY: change no file in any repo; write only your report file. No dispatch, no click, no JVM reload, no store write, no test runs that write outside /tmp.

The method: the War Machine implements active inference completely (futon2 `CLAUDE.md`, section I-AIF — read it first). Each named quantity is taken from the literature (futon2 `holes/labs/wm-contract/refs/`: parr2022.txt, dacosta2020.txt, friston2017.txt), stated in Lean (mathlib4 `DarkTower/WarMachine/`), built in Clojure (futon2 `src/futon2/aif/`) and checked on a run. The rival policies of a click are at the task choice, `futon2.aif.outer-select/select`. The build plan for its core is futon2 `holes/labs/wm-contract/PLAN-R14-precision.md`; claude-8's discovery of the task choice is `~/storage/cascade-live/wm-conformance/pre-click-packets/c8-r14-task-choice-discovery-report.md` (read it; do not redo it).

Tag every claim READ (file:line you opened), PRINTED (verbatim output or quote), or INFERRED. Answers must cite a passage of the literature for each equation; do not ask questions the papers answer. Report as markdown, plain language, no recommendations beyond what is asked.
## Task: risk and ambiguity at the task choice (rows R5, R19)

G = risk + ambiguity (Da Costa 2020 eq. 10 and :772-785; Parr 2022 :1781-1786). At the task choice today ambiguity is 0 on every candidate, and the 12-04 click shows every non-chosen candidate at risk -ln 0.05 (claude-8's report, §"PRINTED").

1. Read `cascade-shape-g/class-emission-model` and the scorer the task choice calls. Write out A (states, outcomes, entries) as built today, with file:line, and say exactly why its rows are one-hot (ambiguity 0).
2. Write out C as the scorer reads it (where it comes from, file:line, values), and how risk is computed from A, the predicted states and C.
3. From the literature: how A is learned (Da Costa eq. 21; Parr B.12) and how a learned A makes ambiguity nonzero. Say what counts a learned A at the task choice would accumulate from the records that exist (ending classes per consumed run: `outer-state.edn [:outer/consumptions run-id :ending]`), and how many such observations exist now (PRINTED count).
4. How C is learned (c = c + o, Parr B.12) and what "step 2b" (`outer_state.clj` next-state) removed that held it.
5. Which Lean modules in mathlib4 `DarkTower/WarMachine/` state risk, ambiguity, A-learning or C-learning (module, declaration, file:line).

Report: `~/storage/cascade-live/wm-conformance/pre-click-packets/kimi-r5-risk-ambiguity-report.md`.
