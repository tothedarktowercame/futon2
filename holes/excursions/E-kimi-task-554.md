# E-kimi-task-554 — R17: does a want click's trace append compute the model-reduction receipt (read only)

**Requisition:** in-progress — dispatched 2026-12-09T06:22:55Z to kimi-2 as invoke-1796797375538-49248-0907f6d7

Clocked in by claude-27 for kimi-2 on 2026-12-09 (one Kimi task, one excursion, so the seat's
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
# Read only: does a want click's trace append compute the model-reduction receipt?

You edit nothing under /home/joe/code. You run no War Machine click, no reload, no store write.
Write your report to `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-r17-append-report.md`
BEFORE your final reply. Mark every statement READ (you read the code), PRINTED (a command printed it; give the
command) or INFERRED. "Cannot determine" is an acceptable answer; say what you would need.

## Premises to check first (step 0; if one is false, say so and continue with what is true)
- P1 `futon2/src/futon2/aif/trace.clj` has a private `with-bmr-receipt` that calls
  `accumulation-bmr/receipt-for-record` and writes `[:decision :accumulation-bmr]`, and a private `finalize-accumulation`.
- P2 `futon2/src/futon2/aif/accumulation_bmr.clj` `score` calls `bmr/bayesian-model-reduction`.
- P3 `futon2/src/futon2/aif/full_loop_runner.clj` mentions `:accumulation-bmr` near lines 1743 and 8589.

## Questions
Q1. List every caller chain from `full-loop-runner/run-opportunity-core!` (or `run-opportunity!`) to
    `trace/finalize-accumulation`. For each: the functions in order, by name.
Q2. On a click whose mode is the want path (the choice made by `run-want-selection`; the judge removed), is that chain
    reached? Name the condition in the code that decides it. If the trace append is reached, does the record it appends
    carry `:accumulation-state`? Where is `:accumulation-state` put on the record, and from what (name the function)?
Q3. `receipt-for-record` returns `:status :scored` or `:status :absent` with a reason. For a want click, which reasons
    can arise, from the code? (list the `:reason` keywords and the condition for each.)
Q4. After the append, who reads `[:decision :accumulation-bmr]` or `:bmr-receipt`? List every reader in `src` and
    `scripts` (grep both names), and say for each whether it is on a click, on a slower loop, or only in tests.
Q5. Look in `/home/joe/code/futon2/data/wm-runs` (read only): among the 20 newest run records by name, how many contain
    the text `:accumulation-bmr`, and with which `:status` values? Give the command. Do not read files larger than
    50 MB whole; use grep -c / grep -o.
Q6. What does the accumulation state count (what are its "channels" and "statuses")? Name where they are declared.
    Is anything in it per-pattern or per-cascade?

Final reply: the report path and the answer to Q2 in two lines.
