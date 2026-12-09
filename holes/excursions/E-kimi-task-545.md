# E-kimi-task-545 — R5: can old integer-row test records be given row-ids (read only)

**Requisition:** in-progress — dispatched 2026-12-09T02:05:58Z to kimi-2 as invoke-1796781958935-48998-06093a2d

Clocked in by claude-27 for kimi-2 on 2026-12-09 (one Kimi task, one excursion, so the seat's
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
# R5 check: can the old test records be given row-ids? (read and print only)

From claude-27. No src or test change, no commit, no click, no reload, no store write,
no call to the serving JVM. Scratch in /tmp. Write the report file BEFORE your final reply:
`/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-r5-rowid-recovery-report.md`
(at most 100 lines). Mark each claim READ, PRINTED (you ran it, give the command) or INFERRED.
"Cannot determine" is an accepted answer; say what you would need.

## Background (checked by claude-8 and me)

- Test records: `~/storage/cascade-live/concern-graphs/general-run/tests-1bfa165bb0aaa257.edn`
  and `tests-4af93782f3d50da5.edn` (schema `:wm/cascade-tests-v2`, 107 records each). Every kept
  entry names its mission row by an integer `:row`.
- The trial store refuses such an entry: `futon2/src/futon2/aif/pattern_trial_edges.clj`
  (`:entry-without-row-id`). Joe's ruling: a line number is not a key; key by named thing + hash.
- `futon2/holes/labs/wm-contract/OPTIONS-wm.md`, row "the stored form of a pattern trial",
  point (9): "recovering row-ids from mission text at the recorded mission sha is possible
  later and not started."
- New-form nodes carry a string `:row-id` (see `futon2/src/futon2/aif/want_click_trial.clj`,
  `node-key`).

## Step 0 (premises; if one is false, say so and STOP)

P1. Print one whole record from the first file (truncate long strings to 200 chars). List its keys.
P2. Find the function that produces a `:row-id` for a mission row today (grep `row-id` in
    `futon2/src`). Name it, its namespace, and quote what the id is computed from.

## Questions

Q1. Does a record say which mission file its integer `:row` refers to, and at which git sha
    or content hash? Look at `:target`, `:recruitment-manifest`, `:nodes`, and the
    `recruitment-*.edn` files beside the tests files. Quote the fields.
Q2. What does the integer `:row` count: a line number, an index into a parsed row list, or
    something else? Find the writer (`futon2/holes/labs/E-interpret-at-the-click/general-run/tests.clj`
    and what it calls) and quote the line that sets `:row`.
Q3. For ONE record, try the recovery by hand, read-only: get the mission text at the recorded
    sha (`git show <sha>:<path>`), find the row the integer names, compute the row-id with the
    function from P2 (in your own `clojure` process started in a scratch dir or a futon2
    worktree of your own; never the serving JVM). Print the row text (first 120 chars) and the
    row-id. Does the entry's `:observation` or `:evidence` plausibly concern that row?
Q4. Count: of the 214 records, how many have what Q1 needs (file + sha) for every kept entry?
    How many distinct mission files and shas? Print the counts and the bad cases.
Q5. Name what cannot be recovered and why (for example, a sha not in the repo, a row index
    past the end, a mission file since renamed).

Do not write any converted records. Do not propose code. Report what you found.
