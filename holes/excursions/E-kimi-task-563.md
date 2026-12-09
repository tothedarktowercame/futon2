# E-kimi-task-563 — WM box R13 literature read (passages before Lean)

**Requisition:** in-progress — dispatched 2026-12-09T07:27:16Z to kimi-3 as invoke-1796801236618-49385-da35c039

Clocked in by claude-11 for kimi-3 on 2026-12-09 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Read-only discovery for claude-11 (War Machine, futon2)

You are reading code and records to answer questions. You change nothing: no file edits anywhere under `/home/joe/code`, no git commands that write, no HTTP POST, no test runs that write outside `/tmp`, no click, no dispatch to other seats. Reads only: files, `git log`/`git show`/`git grep`, grep.

Rules for the report:
- Write it to the file named at the end of this packet. Your reply text is trimmed, so the file is the answer; the reply is three lines saying where the file is and the main finding.
- For every claim give `path` and the name of the function or heading it comes from (a line number may be added but is not enough on its own).
- Mark each claim as READ (you opened the file and it says so), PRINTED (you ran a read-only command and it printed so) or INFERRED.
- "I could not determine this" is a valid answer and is preferred to a guess. Say what you searched.
- Do not propose designs and do not choose between options. List facts and, at the end, what a build would have to decide.
- Plain words. No importance words ("key", "crucial", "load-bearing").

Context you need: the running record is `/home/joe/code/futon2/holes/excursions/E-final-plop-before-next-click.md` (long; grep it, do not read it whole). Since 2026-12-07 the War Machine's click takes the "want path": after outer selection, `futon2.aif.full-loop-runner/run-want-selection` and `futon2.aif.want-execution`. The older selector (the judge) still runs once per click for "readings" in `run-aif-readings`, and is being deleted from the click (box S6, piece 1 in progress); treat everything on the judge path as going away and do not report on it beyond naming it as judge-path; the record's section "Appendix A by behaviour" (grep that heading) lists behaviours that went with it. The item list being worked is in that record; item numbers below refer to it. Options already chosen are in `/home/joe/code/futon2/holes/labs/wm-contract/OPTIONS-wm.md`. The Lean model is under `/home/joe/code/mathlib4` (grep `DarkTower`); the R-number checklist is `futon2/holes/labs/wm-contract/wm-r-checklist.edn` (find it with `find /home/joe/code/futon2 -name wm-r-checklist.edn`).

The page these boxes are drawn on: `/home/joe/code/futon2/scripts/wm_supplement_page.py` (`SHOTS`, `EDGES`) and `/home/joe/code/futon2/scripts/wm_supplement.py` (`REACH`: whether the choice reads a function). A box is green when the Lean that states the requirement is read against the code a click runs AND the click's choice reads that code's result. Settled 2026-12-09 (OPTIONS rows dated today): F at the want choice is common to all cascades and cancels; the choice is the strict minimum of G; precision equals its carried value.
# Literature read: passages for box R13

Texts: `/home/joe/code/futon2/holes/labs/wm-contract/refs/*.txt` (Parr 2022, Da Costa 2020, Friston 2016/2017, Sajid 2021, Smithe 2021, Millidge 2021, Hesp 2021 and others; `ls` the directory). Read only.

Question: How is expected free energy G of a policy summed over time steps (tau) in these texts? In particular: (a) the sum over future time points and whether every step's outcome is scored against preferences C or only the final step's; (b) how a policy of horizon H with one decision per trial relates to a one-step policy; (c) any statement that a multi-step (deep) policy can be preferred over a greedy one-step choice; (d) how novelty/parameter information gain is summed over steps.

For each passage you report: file, line range, the passage quoted exactly (up to 15 lines), and one sentence on what it says about the question. Report what the texts say, including where they disagree or say nothing; "no passage found" with what you searched is a valid answer. Do not propose code. At most 8 passages; prefer equations over prose.

Report file: `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-lit-R13-report.md`
