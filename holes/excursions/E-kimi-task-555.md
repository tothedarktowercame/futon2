# E-kimi-task-555 — R8 piece 4: how reference labels are admitted and what the label store holds (read only)

**Requisition:** in-progress — dispatched 2026-12-09T06:48:10Z to kimi-3 as invoke-1796798890054-49305-72afe31b

Clocked in by claude-27 for kimi-3 on 2026-12-09 (one Kimi task, one excursion, so the seat's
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
# Read only: how a reference label gets admitted, and what the label store holds today

You edit nothing under /home/joe/code. You run no War Machine click, no reload, no store write.
Write your report to `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-r8-p4-labels-report.md`
BEFORE your final reply. Mark every statement READ (you read the code), PRINTED (a command printed it; give the
command) or INFERRED. "Cannot determine" is an acceptable answer; say what you would need.

Background: the Lean `mathlib4/DarkTower/WarMachine/Proof2/AdjudicationCounts.lean` counts a checker's error rates
from records that pair the checker's verdict with an ADMITTED reference label for the same subject; a cell with no
pairs has no rate. In futon2 the code is `src/futon2/aif/observation_label_reader.clj` (`rates-inputs`,
`read-rates-inputs`), `observation_label_store.clj`, `observation_checks.clj`, `observation_labels.clj`.

## Premises (step 0; if one is false say so and go on)
- P1 `rates-inputs` needs at least 5 labels admitted `:present` and 5 admitted `:absent` per class, else the class
  is excluded.
- P2 `wm/cascade_decision.clj` near line 465 is the only caller of `read-rates-inputs` in `src`.

## Questions
Q1. What is one label record in the store (keys), and what is a "label key" (its positions; position 5 is a
    mechanism string)? Name the function that builds each.
Q2. How does a label become ADMITTED (`:admitted :present` / `:absent`)? Name every function that writes one, who
    calls it (a seat, a human review step, a script), and what evidence it requires. Is there any path by which the
    same agent that produced the verdict also supplies the reference?
Q3. Which "token classes" exist (`observation-checks/checks` keys)? Is any of them about a pattern standing or being
    refuted on a row of a mission (the want click's test, `want_cascade_testing.clj`)? Grep for callers that would
    write a label for a want-test verdict.
Q4. Where is the label store on disk (config key, env var, default path)? Does a store file exist? If so: how many
    labels, per class, per admitted value (give the command; do not print label contents).
    The run records say `:observation-labels :no-label-store-configured`; find where that keyword is produced and
    which configuration would remove it.
Q5. Who reads the rates after `read-rates-inputs` in `cascade_decision.clj`: follow to the function that turns
    counts into the two rates (false negative, false positive), name it, and say whether anything on the want path
    (`run-want-selection`, `want-execution/after-selection`, `want-click-trial/run-click-test!`) calls it.
Q6. In `want_cascade_testing.clj` and `want_click_trial.clj`: after a reader answers, is there any second check of
    the answer against something independent of the reader (file quotes, sha checks, a second reader)? List what
    `check-test-reply` verifies mechanically for a kept entry.

Final reply: the report path and the answers to Q2 and Q4 in three lines.
