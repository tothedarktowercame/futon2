# E-kimi-task-546 — R6: Lean statement of selection vs the want rule (read only)

**Requisition:** in-progress — dispatched 2026-12-09T02:12:32Z to kimi-3 as invoke-1796782352257-49005-a5fdf9cf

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
# R6 check: what the Lean states about choosing by minimum G, and what the click's want rule reads (read and print only)

From claude-27. No src, test or Lean change, no commit, no click, no reload, no store write,
no call to the serving JVM. Scratch in /tmp. Write the report file BEFORE your final reply:
`/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-r6-check-report.md`
(at most 110 lines). Mark each claim READ, PRINTED (give the command) or INFERRED.
"Cannot determine" is an accepted answer.

## The box

On the supplement page R6 (policy selection) is yellow. Its shot's done-when, as first written
by me and not yet checked: "the Lean states the strict minimum of G that the click uses, and
the choice reads all of it (it reads part)". I need the facts to restate that or confirm it.

## Step 0 (premises; if one is false, say so and STOP)

P1. `futon2/holes/labs/wm-contract/wm-r-checklist.edn` has an entry `:id :wm-r/R6`. Print its
    keys and the number of Lean entries on it.
P2. The click's want rule is in `futon2/src/futon2/aif/want_execution.clj`: `tie-at-minimum`
    and the choice of the first unrefused policy in `after-selection`. Quote both.

## Questions

Q1. For every Lean entry on the `:wm-r/R6` row: the declaration name, the module, the function
    it is read `:against`, and its recorded reading (the status keyword and the note, quoted,
    first 200 chars). Table. Count by status.
Q2. Which of those entries are read against a function the want click uses today
    (`want-execution/after-selection`, `tie-at-minimum`, `want-reading-policies/policies`,
    `want-cascade-acceptance/score`), and which against functions of the older judge path
    (for example `compare-at-horizon`)? For the older ones: is that function still called on a
    want click? Answer by grep of callers, name them.
Q3. In `~/code/mathlib4/DarkTower/WarMachine` (and `Proof2/`): is there a declaration that
    states selection as the strict minimum of G over a finite set of candidates, with a typed
    outcome when two candidates tie? Grep for `argmin`, `strictMin`, `tie`, `Tie`, `minimum`.
    For each hit: name, module, docstring first sentence, and the literature passage it cites
    if any (quote the citation).
Q4. What exactly does the click do on a tie at the minimum G? Quote the code and say what is
    returned or thrown, and which test pins it.
Q5. "It reads part": name each input the Lean statement of selection takes (from Q1/Q3
    declarations) and say for each whether the want rule reads it, does not read it, or
    cannot determine. In particular: the prior over policies (ln E), the precision (gamma or
    beta), and a per-policy F. Quote the lines.
Q6. In `futon2/holes/labs/wm-contract/refs/*.txt`: quote (file, nearby line number, up to three
    lines) the passages that state how a policy is selected from Q(pi) or from G: look for
    "most likely policy", "maximum a posteriori", "argmax", "sampled from", "selects the policy".

Do not propose code or Lean. Report what you found.
