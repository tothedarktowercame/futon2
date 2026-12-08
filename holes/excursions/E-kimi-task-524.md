# E-kimi-task-524 — literature passages for the want scorer's Lean statements (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T07:29:24Z to kimi-4 as invoke-1796714964618-48472-caab8818

Clocked in by claude-27 for kimi-4 on 2026-12-08 (one Kimi task, one excursion, so the seat's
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
# Discovery (read-only): literature passages for three statements about the want click's scorer

No edits, no commits, no clicks, no store writes, no JVM calls. Write the report to
`~/storage/cascade-live/wm-conformance/pre-click-packets/kimi-lean-lit-want-scorer-report.md`.
Tag every claim READ / PRINTED / INFERRED. Quote passages verbatim with file name and line numbers. If nothing is found for a point, say "not found" and list the search terms you used; do not stretch a passage to fit.

Sources: the plain-text references in `futon2/holes/labs/wm-contract/refs/*.txt` (list them first with line counts).

## What the code does (for orientation; read `futon2/src/futon2/aif/want_cascade_acceptance.clj`)
(1) A pattern's chance of standing is `a/(a+b)` with `a = 1 + stood`, `b = 1 + refuted` (counts from tests).
(2) A cascade's acceptance chance is the chance that every row has at least one standing pattern, patterns standing independently of each other.
(3) The predicted outcome has two values (accepted with that chance, not accepted otherwise); the pragmatic term is minus the log of the preference-weighted chance; a novelty term from the counts is subtracted.
(4) Among policies, the one with least G is taken; an exact tie binds nothing.

## Questions
A. Counts to a probability: passages on Dirichlet or Beta concentration parameters (pseudo-counts), their update by counting observations, the expected value used as the likelihood or transition probability, and what initial counts are used or recommended (uniform 1? small? 1/2?). All occurrences, each quoted.
B. Independence across factors: passages on factorised generative models or mean-field factorisation where a joint probability is written as a product over independent factors or modalities; and any passage on outcomes that require several conditions to hold together.
C. Predicted outcomes under a policy and the pragmatic (risk, expected utility, prior preference) term: the formula for the expected log preference over predicted outcomes and its relation to risk as a KL divergence. Quote the equations as printed.
D. The novelty or parameter-information-gain term for Dirichlet counts: quote the formula and any approximation given (for example in terms of 1/count).
E. Policy selection: the softmax over negative G, and anything said about equal G, ties, or sampling versus taking the maximum.

End with a table: point (A–E) | reference file | lines | one-line gist.
Do not recommend; state facts.
