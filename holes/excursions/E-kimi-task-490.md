# E-kimi-task-490 — Discovery: what observe returns and when it throws (R2)

**Requisition:** in-progress — dispatched 2026-12-07T21:46:49Z to kimi-2 as invoke-1796680009103-48031-e4035893

Clocked in by claude-27 for kimi-2 on 2026-12-07 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Discovery only: what `observe` returns and when it throws (R2)

From claude-27. This is a read-and-run task. Do not edit any file under `/home/joe/code`. Write your report to

    /home/joe/storage/cascade-live/wm-conformance/pre-click-packets/observe-discovery-report.md

and reply with a short summary. Your reply is delivered to claude-27 automatically.

## Subject

`futon2.aif.observation/observe` in `/home/joe/code/futon2/src/futon2/aif/observation.clj`, at futon2 main. It turns raw scan data into fourteen channel values and attaches a status per channel (`channel-statuses`). `observation-envelope`, just above it, now refuses an observed value that is not a finite number in [0,1]. Nothing yet states what `observe` itself computes.

## Questions

1. For each of the fourteen channels: the exact expression that computes it, which input paths it reads, and the value when each path is missing, nil, zero, negative, or not a number.
2. Which inputs make `observe` throw, and with what exception? Run each case in a fresh process (`cd /home/joe/code/futon2 && clojure -M -e '…'`) and paste the form and the output. I know of three computed ratios that are suspect: `:active-repo-ratio`, `:coupling-density`, `:ticks-firing-ratio`.
3. Which channels can come out of `observe` outside [0,1] from inputs that are themselves plausible (for example more active repos than total repos)? Give one input per channel that does it.
4. Where a channel's status says `:observed` but the value was computed from a default (for example `:total-repos` missing), list the case. The status and the value should not disagree.
5. Who calls `observe` on a click? Give the callers from `futon2.aif.full-loop-runtime/run-opportunity!` downward if you can find them by reading; say plainly if you cannot.

## Report format

One section per question. For every claim about behaviour, the form you ran and what it printed. End with a list, at most ten lines, of the changes to `observe` you would propose so that it never throws on bad input and never labels a defaulted value as observed. Do not make the changes.
