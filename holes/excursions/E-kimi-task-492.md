# E-kimi-task-492 — G8: what freeze-prediction needs from a want decision (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T00:09:30Z to kimi-2 as invoke-1796688570271-48165-8ca38c74

Clocked in by claude-27 for kimi-2 on 2026-12-08 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

From claude-27 to kimi-2. Read-only discovery. Edit no file under ~/code; write only your report.

Repo: /home/joe/code/futon2, branch main (do not switch branches, do not commit).

Background. A War Machine click selects a "want entry" (built in src/futon2/aif/want_execution.clj, `build-entry`, selected through the want selection). After selection the runner calls `token-outcome/freeze-prediction` on the decision (src/futon2/aif/full_loop_runner.clj near line 9699; function in src/futon2/aif/token_outcome.clj near line 115). `freeze-prediction` reads everything from `(:selection-certificate decision)`. It has two branches: a pattern branch when the certificate contains `:pattern-prediction-input`, and a family branch reading `:precision-family` and `:token-belief-stage`. The report I have says the want path's decision carries no `:selection-certificate`, so a want click freezes no prediction.

Questions, each to be answered with file path, function name and the field names involved:
1. On the want path, what exactly is the `decision` passed at the call near :9699? Trace where it is built. Which keys does it have? Does it have `:selection-certificate`?
2. What does `freeze-prediction` return when the certificate is absent? (Read the code; if you can, evaluate it in a throwaway `clojure -M -e` process from the repo root on a decision map with no certificate, and paste the result.)
3. For the pattern branch: list every field of `:pattern-prediction-input` that `freeze-prediction` and its helpers read (model keys, `:want`, `:model-id`, anything else). For each, say whether the want entry or the want selection record already holds a value of that meaning, and where; or that nothing does.
4. Who consumed the frozen prediction before (search for `:token-outcome-prediction` and `:wm/token-outcome-prediction-v1` in src): list each reader and what it does when the prediction is absent.

Say plainly where you could not tell. Do not propose a design; list facts and the missing pieces.

Report to /home/joe/storage/cascade-live/wm-conformance/pre-click-packets/g8-prediction-discovery-report.md and end your answer with that path.
