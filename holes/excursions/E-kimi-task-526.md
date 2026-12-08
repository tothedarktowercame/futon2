# E-kimi-task-526 — what a :captured pre-author baseline promises when its rows are all :missing, and who reads it (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T08:58:02Z to kimi-3 as invoke-1796720282389-48514-f640ee9d

Clocked in by claude-27 for kimi-3 on 2026-12-08 (one Kimi task, one excursion, so the seat's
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
# Question: what does a `:captured` pre-author baseline promise, and who relies on it?

Printed by claude-32 (notes `/home/joe/notes/claude-32/testdebts-2026-12-08.md`, logs `/home/joe/notes/claude-32/td-c4a-probe*.log`): in the test `w1-a-want-cascade-resumes-through-d4-to-construction` (`futon2/test/futon2/aif/want_after_selection_click_test.clj`), `futon2.aif.mission-observation/capture-before` returned `:status :captured` with one row whose result is `{:status :missing :kind :different-artifact-repository}` and `:observed nil`. The repository it read was `/home/joe/storage` (the fixture directory is inside that git repository). The runner's construction phase then passed its guard `:pre-author-baseline-unavailable` and stopped at `:pre-author-baseline-durability-disabled` (`futon2/src/futon2/aif/full_loop_runner.clj`, grep those two keywords).

Answer from the source:
1. `capture-before` (`futon2/src/futon2/aif/mission_observation.clj`): every status it can return and the condition for each. Under what condition is the status `:captured`? Quote the docstring sentence about missing results.
2. Where `:different-artifact-repository` is produced on this path (grep it in `src`; `completion_check.clj` and `d_predecessor_task_authority.clj` have it) and what comparison produces it. What two repositories were compared in the printed case, as far as the logs show?
3. Every reader of the baseline after the guard: which functions read the baseline's rows or `:observed` values (the after-author observation, the before/after comparison, `:before-revision-mismatch`, `:after-revision-mismatch`, any R-number check). For each: what does it do when a row is `:missing`? Does anything downstream refuse a run whose baseline rows are all `:missing`, and with what kind?
4. How the fixture mission's locator gets `:repo "home"` and a path starting `joe/storage/...` (which function builds the locator; what it uses as the repository root). In a real click, what would the repository and path be for a mission in `/home/joe/code/futon2/holes/missions`?
5. Other tests in `futon2/test` whose fixture directory is under `/home/joe/storage/test-fixtures` and that call `capture-before` unstubbed: list them (grep).
6. Does the record or `OPTIONS-wm.md` already say anything on a baseline with missing rows (grep "baseline", "different-artifact-repository")?

At the end: what a build would have to decide. No designs.

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-baseline-captured-all-missing-report.md`
