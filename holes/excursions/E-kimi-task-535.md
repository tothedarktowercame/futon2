# E-kimi-task-535 — stocktake inventory slice b2: the selection-law readers not examined in slice b

**Requisition:** in-progress — dispatched 2026-12-08T14:43:11Z to kimi-4 as invoke-1796740991996-48570-30c23a2a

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
## YOUR SLICE (follow-up to E-kimi-task-533; same table columns, same tags)
Your report's grep 2 listed ten files; `grep -rl selection-law futon2/src` prints twenty. Classify the readers in the ones not examined, one row per reading site, with the caller chain traced far enough to say whether a want click, its close, or a script that reads run records reaches it:
- `selection_rationale.clj` (:119, :164, :251, :307; called from `war_machine.clj`)
- `meta_outcome_dataset.clj` (:94, :445; called from `outer_learning_manifest.clj` and `scripts/wm_learning_projection_backfill.clj`)
- `evidence_emit.clj` (:60, :174; called from `scripts/wm_scheduled_run.clj` and `req_0898090e.clj`)
- `decision_gate.clj` (:149, :254, :307; called from `strategic_habit.clj`, `wm/cascade_decision.clj`, futon3c `live_recommendation.clj`)
- `construction_receipt_lean_adapter.clj` (:382, :460, :484, :501)
- and confirm by reading (not by name) that `policy.clj`, `cascade_selection.clj`, `cascade_shape_g.clj`, `q4_preference.clj`, `wm/terminal_receipt.clj`, `wm/selection_cascade_identity.clj`, `wm/family_canonical_g.clj` only produce `:selection-law` and never read a retained decision; a row for any that reads.
Also settle three of your CANNOT DETERMINE rows by tracing callers: `cascade-feedback/pattern-evidence-prior` (is `attach-pattern-evidence` on the want path?), `enact/decision-lane-entry`, `full_loop_cli/learned-repeat-authorized?` (does `run-want-selection`'s `:outer-task-selection` carry `:outer-learning`?).

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-inv-b2-law-rest-report.md`
