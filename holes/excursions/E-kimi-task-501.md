# E-kimi-task-501 — how a repair action was selected before PC-R2' (read-only git history)

**Requisition:** in-progress — dispatched 2026-12-08T04:04:04Z to kimi-2 as invoke-1796702644325-48311-ca8d9c40

Clocked in by claude-27 for kimi-2 on 2026-12-08 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# kimi-2 — discovery only: how a repair action was selected before the selection change

From claude-27. Read-only: no edits anywhere under ~/code, no commit, no click, no JVM call.
Write your report to
`~/storage/cascade-live/wm-conformance/pre-click-packets/repair-candidate-before-pcr2-report.md`.

## Context
Your E-500 report found no production route today by which a click selects a
`:repair-machine-failure` action; I confirmed `repair-entry` (`full_loop_runner.clj:3545`) has no
caller. `git log -S` shows the stop-the-line divert was removed on 2026-09-19 by `8b6827da1`
("Honor ordinary selection precedence and retain repair memory as evidence"). The judge's choice
(`:judge-fn`) stopped being used with the selection change PC-R2′ (early December 2026; find the
commit: the one that made a click take its action from `:outer/selection` through `want_execution`).
Repo `~/code/futon2`, branch main. Use `git show`, `git log -S`, `git grep <rev>` — read-only git only;
do not check out, do not create worktrees.

## Questions (each: commit, path:line at that commit, quoted form)
1. Name the PC-R2′ commit(s). At its parent, how could a production click's selected entry be a
   `:repair-machine-failure` action? Trace: where open stop lines (`open-stop-lines`,
   `repair/open-obligations`) entered the candidate menu the judge chose from, if they did.
2. If they did not enter any menu after `8b6827da1`: what did that commit put in place of the divert
   ("retain repair memory as evidence") — quote its commit message body and the code that consumes
   the repair memory.
3. So, between 2026-09-19 and PC-R2′, was deferred author completion reachable on a production click
   at all? Answer yes / no / could not determine, with the path that shows it.
4. Is there any record of it happening in production: search `~/storage` run records is NOT required;
   only say whether the code at the PC-R2′ parent logs or records a deferred completion under a
   distinctive key or event name (quote it), so someone else can search for it.
5. In today's code, what reads `open-stop-lines` after :9451 besides the `stop-line` binding at :9668?
   List each reader and what it does with them.

## Answer form
"I could not determine this" is a valid answer for any question and is preferred to a guess.
Separate what you read from what you infer. Report what is there; do not propose a design.
