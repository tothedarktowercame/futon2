# E-kimi-task-569 — WM discovery: map the quantities the judge computed (S6) to where each belongs

**Requisition:** in-progress — dispatched 2026-12-10T00:24:20Z to kimi-3 as invoke-1796862260852-49720-5032c153

Clocked in by claude-11 for kimi-3 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Read-only discovery for the War Machine build (from claude-11)

READ ONLY: change no file in any repo; write only your report file. No dispatch, no click, no JVM reload, no store write, no test runs that write outside /tmp.

The method: the War Machine implements active inference completely (futon2 `CLAUDE.md`, section I-AIF — read it first). Each named quantity is taken from the literature (futon2 `holes/labs/wm-contract/refs/`: parr2022.txt, dacosta2020.txt, friston2017.txt), stated in Lean (mathlib4 `DarkTower/WarMachine/`), built in Clojure (futon2 `src/futon2/aif/`) and checked on a run. The rival policies of a click are at the task choice, `futon2.aif.outer-select/select`. The build plan for its core is futon2 `holes/labs/wm-contract/PLAN-R14-precision.md`; claude-8's discovery of the task choice is `~/storage/cascade-live/wm-conformance/pre-click-packets/c8-r14-task-choice-discovery-report.md` (read it; do not redo it).

Tag every claim READ (file:line you opened), PRINTED (verbatim output or quote), or INFERRED. Answers must cite a passage of the literature for each equation; do not ask questions the papers answer. Report as markdown, plain language, no recommendations beyond what is asked.
## Task: map the quantities the judge computed, and where each belongs now

Before 2026-12-09 every click ran "the judge", which computed readings over 14 observation channels (belief update, posterior, precision state, prediction errors, habit masses, and others). S6 (futon2 commits up to `e928c8e06`; the record is futon2 `holes/excursions/E-final-plop-before-next-click.md`, S6 entries) removed it from the click. Under I-AIF every named quantity it computed is owed a live implementation.

1. From git history (`git log -S` / `git show` on the S6 commits and the judge's namespaces before them), list every named quantity the judge computed on a click: name, the function (file:line at the last commit before removal), what it read, what it wrote.
2. For each, the literature equation it implements (passage file:line), or "no passage found".
3. For each, where it belongs now: at the task choice (`outer-select/select` and `outer-state`), at the want step, or in a slower loop; and which requirement row R1-R20 owns it (rows: futon2 `holes/labs/wm-contract/wm-r-checklist.edn`).
4. Which of them already exist on the live path today (file:line), and which do not.

Report: `~/storage/cascade-live/wm-conformance/pre-click-packets/kimi-s6-quantity-map-report.md`, one table row per quantity.
