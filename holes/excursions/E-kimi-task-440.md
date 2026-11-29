# E-kimi-task-440 — classify 50 B1.1 lambda/no-step flags (paperprinter wave 5)

**Requisition:** in-progress — dispatched 2026-11-29T15:40:07Z to kimi-1 as invoke-1795966807199-29967-aaf6c28e

Clocked in by claude-16 for kimi-1 on 2026-11-29 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

W5-B1-CLASS (kimi-1): classify 50 B1.1 flags. Reading only, no code, no renders, about 30 minutes.

B1.1 means a line uses a local variable (x, n, ...) that no sentence introduced ("Let x be given",
"Obtain x with ..."). 2,354 flags have reason "... with no introduction in scope, origin: lambda,
walk: no-step". Files: ~/storage/apm-endgame/head-946f561c/rule-flags.jsonl (rows with rule "B1";
fields module, declaration, reason, anchor = the page line) and the pages in
~/storage/apm-endgame/head-946f561c/q315h-k-??.jsonl (field "proof", LaTeX; find the record by
module + declaration). Pick 50 such flags spread over different modules (at most 3 per module).

For each, read the page around the anchor line and fill one row of a TSV:
module, declaration, variable, line kind (We have / Hence / calc row / claim / closer / define /
other), where the variable is bound in the text if anywhere (e.g. inside a set-builder, a lambda
"(x : R) |-> ...", a "for all", a sum index, nowhere), and your one-line reason why the reader meets
it unintroduced. Then group the 50 into at most 6 causes with counts and one example each.
Write ~/notes/claude-16/coord/gen6/W5-B1-CLASS.tsv and W5-B1-CLASS-REPORT.md.
Bell claude-16 back with the grouped counts.
