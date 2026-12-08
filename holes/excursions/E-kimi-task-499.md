# E-kimi-task-499 — item 19 b' / item 26 b join discovery (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T02:59:47Z to kimi-2 as invoke-1796698787128-48272-21355d1c

Clocked in by claude-27 for kimi-2 on 2026-12-08 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# kimi-2 — discovery only: what the want path's close could read to verify selected rows

From claude-27. Read-only: no edits anywhere under ~/code, no commit, no click, no JVM call.
Write your report to
`~/storage/cascade-live/wm-conformance/pre-click-packets/item19-26-join-report.md`.

## Context
Repo `~/code/futon2`, branch main at `4099e3dda` or later. Since item 21, a want row is named by
`row-id` = `<mission>#<12 hex>` (`src/futon2/aif/row_id.clj`), and the recruitment record, cascade
nodes, cascade `:wants`, scorer units and stands tokens all carry it.
Two recorded choices in `holes/labs/wm-contract/OPTIONS-wm.md` (rows "frozen token prediction on a
want click", option (b′), and "what a want click can close as", option (b)) need one join:
at close, the selected cascade's rows matched to the reviewer falsifier's before/after observation
of the mission's rows. Read those two OPTIONS rows first.

## Questions (each answer: path:line and the quoted form)
1. The reviewer falsifier (`src/futon2/aif/reviewer_falsifier.clj`, and `full_loop_runner.clj` near
   :10844 and :10926, `:mission-observation`): what exactly does it observe per mission row before
   and after, what is the shape of that observation, and what names a row in it (line, text,
   hole id, row-id, something else)?
2. Is that name the same value as `row-id/row-id` gives for the same row? If not, what would have to
   be computed to join them, and from which inputs that both sides already hold?
3. Where is the observation stored during a click (checkpoint path, run-record key), and is it
   available at the point `classify-grounded-outcome` (runner, about :4842) runs? Quote its arguments.
4. `want-cascade-acceptance/score`: what does it return for the selected cascade (overall acceptance
   chance, per-row chance)? Quote the return shape and its keys. Is the per-row value keyed by row-id?
5. `token-outcome/freeze-prediction`: quote its required input shape and its four readers, and say
   which fields the want path could fill from (4) and which it could not.
6. On the want path, is the falsifier run at all (is `reviewer-falsifier-input` non-nil)? Give the
   condition.

## Answer form
"I could not determine this" is a valid answer for any question and is preferred to a guess.
Separate what you read from what you infer. Do not propose a design; report what is there.
