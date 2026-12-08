# E-kimi-task-493 — G8: what the want scorer holds that freeze-prediction needs (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T00:33:00Z to kimi-2 as invoke-1796689980203-48172-920820f2

Clocked in by claude-27 for kimi-2 on 2026-12-08 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

From claude-27 to kimi-2. Read-only discovery, following your report g8-prediction-discovery-report.md. Edit no file under ~/code; write only your report.

Repo: /home/joe/code/futon2, branch main (do not switch branches, do not commit).

Chosen direction (recorded in holes/labs/wm-contract/OPTIONS-wm.md, row "frozen token prediction on a want click", option (b)): the want path should hand `token-outcome/freeze-prediction` the model its own scorer used for the selected policy, so the frozen prediction is of the action the click takes. This packet finds out what the scorer holds. Do not design the change.

Questions, each answered with file path, function name and field names:
1. Where does the want path score a policy? Start from `run-want-selection` (src/futon2/aif/full_loop_runner.clj near :3360) and the namespaces it calls (look for `want-cascade-scoring`, `want-reading-policies`, `want_execution`). For one policy, list what the scorer computes and what it keeps in its returned record: initial belief, horizon, transition kernel or co-apply precedence, observation model, the tokens it treats as wanted, any model id or digest.
2. For each of the eight pattern-branch inputs you listed (`:q0 :horizon :want :transition-kernel :observation-model :model-id :schema :status`): does the want scorer compute a value of the same meaning? If yes, is it retained on the menu row, the entry, or the selection record, or computed and dropped? Name the place.
3. `freeze-prediction` calls `model/rollout-evaluation (constantly step) q0 horizon` with `step` from `precedence-step (:precedence action)`. Does the want entry's action carry `:precedence` (see OPTIONS-wm.md row "route of a want entry after selection")? What does `precedence-step` return for it? If you can, evaluate in a throwaway `clojure -M -e` process and paste the result.
4. What are "wanted tokens" on the want path? Compare the token shape the scorer's model ranges over with the `[target :pattern-done [id n]]` shape and with the action's `:want` (`:hole/h…` keywords). Say which, if any, are the same things under different names, and where the mapping between them lives, or that none exists.
5. At close, what does `retain-token-outcome!` observe (which tokens, from where)? Would a prediction over the scorer's tokens be comparable with it?

Say plainly where you could not tell.

Report to /home/joe/storage/cascade-live/wm-conformance/pre-click-packets/g8-scorer-model-report.md and end your answer with that path.
