# E-kimi-task-542 — Read-only: five open reads from claude-8's S1 part 3 check (q6 terminal readers, run-facts historical reader, discrimination on record, futon3c readers, outer menu ids)

**Requisition:** in-progress — dispatched 2026-12-08T22:55:18Z to kimi-3 as invoke-1796770518118-48817-b33c8511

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
# Read-only check: five things claude-8's part 3 check could not determine

From claude-27. READ ONLY. Change no file except your report. No test run is needed; if you run one, wait for it inside the turn. No click, no reload, no store write.

Background, in one paragraph. In futon2 (`/home/joe/code/futon2`, branch `main`), a click's choice is now made by the want selection, not the judge. A want decision has no `:selection-law` and no `:selection-certificate`. `futon2.aif.choice-facts` (`facts`, `record-facts`) is the one place that reads what a want choice does have. claude-8 checked what readers of judge-only facts do on a want click; its report is `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/c8-shot5-s1-part3-check-report.md` (read items 6, 8, 9, 10 and "Could not determine"). The five questions below are what it left open. For each, quote the code you rely on, with the function name, and tag each statement READ (you read it in the source), PRINTED (you ran something) or INFERRED.

1. **Six readers of a run's `[:q6 :terminal]`**: `c1_exclusion`, `c3_exclusion`, `meta_terminal_injury`, `medic_ticket_closure`, `reading_policy_class_history_index`, `outer_pending_observation` (under `src/futon2/aif/`, find the files). A want run's terminal carrier has `:choice {:status :foreign :reason :not-a-reading-policy-identity :target "…"}`, `:focus {:status :absent :reason :focus-not-retained}`, `:input-digest nil`, and an `:outcome`. For each of the six: which keys of the terminal it reads; what it does with a `:foreign` choice, an absent focus and a nil digest; whether its result is a record, a verdict, a refusal or a thrown exception; who calls it (a click, a script, nothing).
2. **`scripts/wm_run_facts`**: when `q4-facts` returns nil (near :113–122 and its caller near :729), what does "the historical reader" write for a record whose `:decision` has only `:abstention`, `:chosen` and `:g-term-decomposition`? Quote it.
3. **`:selection-reasons :discrimination`**: the selection checkpoint judgment holds `:selection-reasons` with a `:discrimination` map (runner `selection-discrimination`). Does it reach the persisted run record, under which key path, or does it stay on the checkpoint only? Find the copy in `persist-run-record!` or say there is none.
4. **futon3c** (`/home/joe/code/futon3c/src`, and `scripts`): every place that reads `:selection-law`, `:selection-certificate`, `:ranked-candidates`, or `[:decision …]` of a War Machine run record or trace. For each: file, function, what it shows or decides, and what it shows when those keys are absent. A list is enough; do not judge them.
5. **The outer selection's menu**: where the runner retains the outer task selection (`outer-task-selection-record`, `:outer/selection`, `:outer-task-selection`), does the retained receipt keep the ids of the eligible targets and of the targets it assessed, or only the chosen one? Quote the keys.

If something cannot be determined by reading, say "cannot determine" and what would be needed. Do not guess.

Report to `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-s1-part3-open-reads-report.md`, one section per question, written before your final reply.
