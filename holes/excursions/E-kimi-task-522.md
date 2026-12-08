# E-kimi-task-522 — item 13: what the same-value scripts leave on disk and which want-path functions they call (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T07:14:09Z to kimi-5 as invoke-1796714049082-48459-2041ac5c

Clocked in by claude-27 for kimi-5 on 2026-12-08 (one Kimi task, one excursion, so the seat's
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
# Discovery (read-only): what the same-value scripts leave behind, and which want-path quantities they cover

No edits, no commits, no clicks, no store writes, no JVM calls. Write the report to
`~/storage/cascade-live/wm-conformance/pre-click-packets/kimi-item13-samevalue-results-report.md`.
Tag every claim READ / PRINTED / INFERRED.

## Background
Chosen by claude-27 for item 13: the certificate's R18 line reads recorded results of the same-value scripts (`futon2/scripts/wm_alignment_*.clj`, 23 files) and says, per quantity on the want path, which script compared it with the Lean value, on which stated inputs, at which source sha, and whether the compared function's source is unchanged since. A quantity no script covers is a typed absence. Nothing is re-run on the click.

## Questions
1. For each of the 23 scripts: what does a run write (stdout only? a file? a test-registry warrant?), and where. Quote the output code. Is any past result on disk (search `~/storage` and futon2 for result files or warrants naming the script)? Print what you find with dates.
2. For each script: which Clojure functions (namespace/name) does it call as the implementation side, how many stated inputs, and where does the Lean-side value come from (a literal with a Lean theorem named beside it? computed?). Table.
3. The want path's own quantities are computed by `want-cascade-acceptance/score` (`:acceptance-chance :chance :want-term :G`), `want-effect`/`want-term`, the novelty term, `pattern-belief` (test-history mean), and `want-execution/tie-at-minimum`. For each: which script, if any, calls it. `wm_alignment_cascade_scoring.clj` and `wm_alignment_novelty.clj` are the likely ones; say exactly which functions they call and whether those are the functions the want click calls or older ones.
4. How does the checklist (`futon2/holes/labs/wm-contract/wm-r-checklist.edn`) record a value check per row (key name, fields: script, cases, date, sha)? Quote one entry. How many rows have one?
5. Is there an existing way to tell that a function's source is unchanged since a recorded run (a unit hash by named thing, not file and line)? Look at the test registry (`futon2/holes/labs/wm-contract/NOTE-test-registry.md` and the code it names) and say what key it uses.

End with a table: want-path quantity | function | covering script or none | inputs | recorded result or none.
Do not recommend; state facts.
