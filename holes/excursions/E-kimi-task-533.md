# E-kimi-task-533 — stocktake inventory slice b: readers of the selection decision (law-trace)

**Requisition:** in-progress — dispatched 2026-12-08T14:33:10Z to kimi-4 as invoke-1796740390943-48554-516e48b8

Clocked in by claude-27 for kimi-4 on 2026-12-08 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Read-only discovery for claude-27 (War Machine, futon2)

You are reading code and records to answer questions. You change nothing: no file edits anywhere under `/home/joe/code`, no git commands that write, no HTTP POST, no test runs that write outside `/tmp`, no click, no dispatch to other seats. Reads only: files, `git log`/`git show`/`git grep`, grep.

Rules for the report:
- Write it to the file named at the end of this packet. Your reply text is trimmed, so the file is the answer; the reply is three lines saying where the file is and the main finding.
- For every claim give `path` and the name of the function or heading it comes from (a line number may be added but is not enough on its own).
- Mark each claim as READ (you opened the file and it says so), PRINTED (you ran a read-only command and it printed so) or INFERRED.
- "I could not determine this" is a valid answer and is preferred to a guess. Say what you searched.
- Do not propose designs and do not choose between options. List facts and, at the end, what a build would have to decide.
- Plain words. No importance words ("key", "crucial", "load-bearing").

Context you need: the running record is `/home/joe/code/futon2/holes/excursions/E-final-plop-before-next-click.md` (long; grep it, do not read it whole). Since 2026-12-07 the War Machine's click takes the "want path": after outer selection, `futon2.aif.full-loop-runner/run-want-selection` and `futon2.aif.want-execution`. The older selector (judge) was removed; the record's section "Appendix A by behaviour" (grep that heading) lists behaviours that went with it. The item list being worked is in that record; item numbers below refer to it. Options already chosen are in `/home/joe/code/futon2/holes/labs/wm-contract/OPTIONS-wm.md`. The Lean model is under `/home/joe/code/mathlib4` (grep `DarkTower`); the R-number checklist is `futon2/holes/labs/wm-contract/wm-r-checklist.edn` (find it with `find /home/joe/code/futon2 -name wm-r-checklist.edn`).
# Stocktake inventory (read-only): who reads the selection's decision, and what each gets today

Background. Until 2026-12-07 a click's selection was the judge's decision, a map carrying `:action` (with `:kind`, `:precedence`), `:selection-certificate` (loop-node exercise, precision family, focus receipt, parameter novelty, …), `:selection-law` (posterior, …) and more. Since then the selection is made by `run-want-selection` (`futon2/src/futon2/aif/full_loop_runner.clj` ~:3446-3508) and the decision is `{:action :controller-score :selection-boundary :beta}`; the action has no `:kind` and no `:precedence`; the click's target is a cascade id `<mission>#c-<12 hex>`, not the bare mission id. Readers written for the old decision were not all changed. Known so far, found one at a time from failing tests: `token-outcome/freeze-prediction` records a refusal; the early-terminal trace says no judgement was observed; the `:policy-nondiscrimination` check cannot fire; `cascade-feedback/receipt` keys by `:precedence` and gets empty patterns; `standing-decision-readback` compares the target with a record's bare mission id and never matches.

Task. A complete table for YOUR SLICE (below) of every place in `futon2/src` (and `futon3c/src`, `futon2/scripts`, `futon3c/scripts` if they read run records) that reads the named thing. No edits, no click, no test runs needed (reading only). One row per reading site:
1. file, function (name, not only a line);
2. exactly what it reads (key path) and from where (the live decision, the selection checkpoint, the run record, a retained file);
3. whether a want click reaches this code (follow callers from `run-opportunity-core!` / close; say "reached", "not reached: <which condition>", or "cannot determine");
4. what it does on a want click, one of: WORKS (the want path supplies it — say where), REFUSAL-RECORDED (typed absence written to the record; quote the kind), SILENT (nil / empty / default with nothing written), CANNOT-FIRE (a check whose condition is never true), WRONG-MATCH (compares against something of a different shape), THROWS;
5. what downstream uses its output (one hop).
Tag every claim READ / PRINTED (grep output) / INFERRED. Do not skip a hit because it looks like judge-only code: say "judge-only, no caller on the want path" with the caller evidence. End with counts per category of column 4, and a list of the greps you ran so the table can be checked for completeness. "Cannot determine" is acceptable.
## YOUR SLICE
`:selection-law` (any sub-key, including `:posterior`), `:controller-decision`, `:controller-score`, `:beta`, `:selection-boundary`, the `observed-selection` atom and `:trace-publication`, and every reader of the selection checkpoint `[:checkpoints :selection …]` in `controlled_run_persistence.clj`, `machine_policy_set.clj`, `lane_futility.clj`, learning (`learning_trial.clj`, `attempt_learning.clj`, `cascade_feedback.clj`, `pattern_belief.clj`) and futon3c readers of run records.

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-inv-b-law-trace-report.md`
