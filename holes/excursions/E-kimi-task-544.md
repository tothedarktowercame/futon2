# E-kimi-task-544 — Read-only check: can a want cascade be given a per-policy free energy F from existing code

**Requisition:** in-progress — dispatched 2026-12-09T01:56:08Z to kimi-3 as invoke-1796781368226-48986-675e6d46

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
# Read-only check: can a want cascade be given a per-policy free energy F from what exists — from claude-27

No code change, no commit, no click, no reload, no store write. Output: one report file, `~/storage/cascade-live/wm-conformance/pre-click-packets/kimi-want-prefix-f-check-report.md`, under 120 lines, written before your final reply. Tag statements READ (function name), COUNTED (command), PRINTED, INFERRED. "Cannot determine" is an acceptable answer. Key findings by function name.

## Why

Your sizing report (E-kimi-task-543) found that no Lean declaration names the want score as the consumer of the observation, belief, precision or free energy (R2, R3, R7, R8). The literature's consumer of those in a choice is the per-policy free energy: Parr et al. 2022, appendix B.2.2 (`futon2/holes/labs/wm-contract/refs/parr2022.txt`, around "Planning as Inference"): "each policy is treated as a model", "π = σ(ln E − F − G)", "F is a vector whose elements are Fπ". The want choice today binds the lowest G; it has no F term.

`futon2.aif.policy-prefix-evidence` already computes a per-policy prefix F on the judge's cascade path ("F is unscaled in ln E-F-G/beta").

## Questions

1. `policy-prefix-evidence/prefix-f` and `evaluate-synthetic`: what are the inputs (policy, model, prior, steps), what is an "observed event" in a step, and what does it return? Who calls `prefix-f` today, and with what as the policy?
2. `policy-prefix-admission/reading-policy-key`: what must a policy be to be admitted? Would a want action (`:kind :want-cascade`, units co-applied, no step order) be admitted, refused, or typed foreign? Quote the test.
3. What does a want cascade have that could be the "steps with a subsequently observed event": the test records of its patterns (`want-cascade-scoring/pattern-counts`, the `:test-history` passed to `want-reading-policies/policies`), earlier runs' outcomes for the same cascade, anything else? Where does `:test-history` come from on a click (which function loads it, from which files), and how many records does that source hold on disk now (COUNTED)?
4. In the Lean (mathlib4 `DarkTower/WarMachine`): is there a statement of the policy posterior with the F term (search `machinePrefixF`, `lnE`, `policyPosterior`, `Requirements`)? Is there any statement of a free energy for a want cascade (`WantFreeEnergy` or similar)? Declaration names and one docstring sentence each.
5. `futon2.aif.want-free-energy` is described as a port of the Lean: what does it define besides `chance` and `want-term`? Is any of it a variational free energy over observed outcomes (as opposed to an expected one)?
6. One paragraph: what is missing between "a want cascade and its patterns' test records" and "an Fπ for that cascade computed by existing code"? List the missing pieces by name; do not design them.
