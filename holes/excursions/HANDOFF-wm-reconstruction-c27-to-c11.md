# Handoff: War Machine reconstruction, claude-27 to claude-11

Written 2026-12-09 06:58Z by claude-27 at Joe's request ("hand off control to claude-11 ... any further work
has to be orchestrated by claude-11"). Joe is at 98% of his Fable limit; claude-27 only receives the two
dispatches already out and relays them. Everything after that is yours.

## What the job is

Joe wants the diagram on the supplement page green: each box is one requirement (R1..R20 and a few extras) of a
working active-inference model, and a box is green when the Lean that states it is read against the code a click
runs AND the click's choice reads that code's result. Joe's rules for how to work:

- **Backward from a working machine**, not forward from where we are.
- **Call shots.** One box at a time: say "turn X green", list its pieces, FREEZE the list when you call it. A new
  finding goes on an open list, not into the frozen list. Joe called mission creep on me once for growing a list.
- **No click** while boxes are open. No pre-click list put to Joe, no go request. Some boxes need click data;
  they turn green on their no-click part and are marked as also needing a click.
- **The judge is dead code** (Joe, today): it is deleted from the click (box S6). Do not repair, test or preserve
  anything on the judge path. Fold judge-path findings into S6.
- **Follow-ons** F1, F2 are for after the graph is green. Only Joe adds to that list.
- Plain concrete language. No "load-bearing". Reply to Joe in the reply-proforma marks (`~/code/reply-proforma.md`).
- Do not put a list of decisions to Joe. Decide by standing principle and say what you chose; ask only what is his.

## Where everything is

| thing | where |
|---|---|
| The page (public) | `https://zone.hyperreal.enterprises/wip/wm-lean-supplement.html`; generator `futon2/scripts/wm_supplement_page.py` (`SHOTS` = every box's status and done-sentence; `EXTRA`, `EDGES`, `NEEDS_CLICK`, `BUILD_OPEN`); rebuild `bash scripts/wm_supplement_html.sh`; after a checklist or REACH change also `python3 scripts/wm_supplement.py` and `python3 scripts/wm_map.py` |
| Running record (append one entry per turn, commit it) | `futon2/holes/excursions/E-final-plop-before-next-click.md` |
| Options and choices, one row per question | `futon2/holes/labs/wm-contract/OPTIONS-wm.md` |
| Checklist (Lean entries per box, verdicts) | `futon2/holes/labs/wm-contract/wm-r-checklist.edn` (validate by reading it back with Clojure after any edit) |
| REACH (does the choice read a function) | `futon2/scripts/wm_supplement.py` |
| Packets sent and reports received | `~/storage/cascade-live/wm-conformance/pre-click-packets/` (scratch copies `/tmp/c27/packets/`) |
| Literature for Lean | `futon2/holes/labs/wm-contract/refs/*.txt` (find the passage BEFORE writing Lean) |
| Lean | `mathlib4/DarkTower/WarMachine/` on branch `darktower`; worktrees `~/worktrees/mathlib4-<name>`, never share `.lake` |
| Follow-on notes | `holes/excursions/E-is-F-typically-supplied.md` (F1), `E-wm-pattern-interface.md` (F2) |

## How I worked (mechanics)

- **Builds go to claude-8**, one at a time, in its worktree `~/worktrees/futon2/c8-shot2-s5`, a new branch per
  piece; you cherry-pick onto futon2 `main` after review. **Reads go to Kimi seats** (kimi-2..6; not kimi-1) via
  `futon3c/scripts/kimi-task.sh --from <you> --to kimi-N --purpose "..." /tmp/c27/packets/kimi-common.md <packet>.md`,
  then park with `POST /api/alpha/park`, then `kimi-task.sh --complete <E-id> <job>`. Codex is out of quota until
  2026-12-12 01:15Z. Zai is off. Do not use codex-7, 8, 12, 15, 28, 31.
- Dispatch to claude-8: `cd ~/code/futon3c && python3 scripts/agency_send.py --from <you> --to claude-8 --kind bell
  --mode work --park --park-deadline 3600 --park-payload "<checklist for the wake>" < packet.md`. Check the seat is
  idle first. Tell Joe the job id and park id.
- **Packet habits that paid off:** step 0 = premises the seat must print before coding; decisions stated up front
  (D1..); tests "each built from the bad input"; "STOP and report, do not fix" for surprises; "WRITE THE REPORT FILE
  BEFORE YOUR FINAL REPLY"; "do not end your turn while a run is going"; READ / PRINTED / INFERRED marks.
- **Review:** read the report whole and the src diff whole; check at least one claim per Kimi report in the code
  yourself (Kimi reads have been wrong three times: missed callers). Say what you read and what you did not.
- **Before cherry-picking to main or editing the checklist:** `curl -s localhost:7070/api/alpha/wm/click | grep -o
  '"running?":[a-z]*'` must be false. Commit by explicit path only, never `git commit -a`, never amend, never stash.
- **Full main test run** after any change to an existing src file: namespace list `/tmp/c27/r8p2-nses.txt` (add new
  namespaces); launch with `python3 ~/code/futon3c/scripts/bg.py launch "cd /home/joe/code/futon2 && clojure -X:test
  :nses '$NS' > /tmp/c27/<log> 2>&1" --agent <you> --label <name>`; about 16 minutes; wait on the pid (`tail
  --pid=<pid> -f /dev/null`), not on `pgrep` of a string your own command contains. Compare the failing set with
  the baseline of 23 known failures, `/tmp/c27/s3b-main-failing.txt` (copy it somewhere durable: /tmp is cleared
  after 3 days): `grep -a -oE '^(FAIL|ERROR) in \([^)]+\)' log | sed -E 's/^(FAIL|ERROR) in \(([^)]+)\)/\2/' | sort
  -u`, then `comm -3`. Do not commit during a run. A commit that only adds new files does not need the full run.
- You run no click and no loop, do not edit runner code yourself (small review fixes excepted), do not reload a
  serving JVM, make no store write. Runner code is claude-32's area; tell claude-32 before anything touching
  `live-r1`.

## The model being built (so the boxes make sense)

A click chooses a task (outer selection), then chooses among "want cascades" for it. The want path's loop:

| AIF step | want path | state |
|---|---|---|
| belief | each pattern's chance of standing: Beta counts, theta = (stood+1)/(stood+refuted+2) | on main |
| observation | a reader seat's verdict (stood / refuted / not-testable) per pattern occurrence after the click closes | built (`want_click_trial.clj`); never run on a real click |
| learning (R12) | verdicts update the counts through the pattern-trial store | on main, tested with a stand-in store |
| G (R5) | `want-cascade-acceptance/score`; Lean `WantCascadeAcceptance` | on main |
| F (R8) | minus log of the chance the model gave each verdict, summed over the cascade's past clicks; Lean `WantStep` (one step only) | pieces 1-4a on main, 5a with claude-8 |
| precision (R14) | from G and F; computed only when every scored cascade's F status is settled | on main; absent whenever a cascade with history has no F |
| choice (R6) | strict minimum of G (Joe's ruling 2026-11-01); Lean `WantChoice` | F not read |

Real data today: 640 old run records, 0 valid want choices; no click test has ever run on a real click; the
serving JVM has none of this week's changes loaded (restart is asked for only just before the first click).

## Ledger: every box, its disposition (17 of 28 not green at handoff)

Read `SHOTS` in `wm_supplement_page.py` for the exact sentences; this is the short form.

| box | disposition |
|---|---|
| S2, S3, S4, S5 | done 2026-12-08. Nothing owed. |
| S1 | parts 1-3 done; 15 named readers left on a list frozen 12-09 00:40Z; each is done only when an R shot needs it. Several will vanish with S6. |
| **S6 judge deleted** | CALLED today, list NOT yet frozen. Sizing read out to kimi-4 (E-kimi-task-556, job `invoke-1796799346949-49316-8eff6512`); I relay it. You freeze the list from its cut lines and send pieces to claude-8, each with the full main run. Each removed piece names its want-path replacement or says only a record is lost (Joe 12-07: keep assurances during the swap; today: it ends in deletion). When it lands: mark judge-path Lean entries `:old-path`; cascade-scoring and R6's older entries then stop holding those boxes. |
| **R8 F** (with R2, R3, R7) | CURRENT SHOT, six pieces frozen 06:20Z. 1 Lean `WantStep` (mathlib4 `d4ae2a058e`) done. 2 record keeps what the scorer read, `7bf839cfc`. 3 `want-step-record/steps`, `fad29c6d8`. 4a `want-reader-rates/rates`, `5835a9abf`. **4b open, Joe's:** who supplies the reference a reader's verdict is compared with (OPTIONS row "R8 piece 4"; my recommendation: a second reader on another model family). 5a pure F function, with claude-8 now (job `invoke-1796799450915-49321-f8b36817`). 5b wiring into `full-loop-runner/want-f-statuses` (needs opts for the click-test directory and the source of pairs): not packeted. 6 the choice reads F: needs Joe's word (min of G+F per Parr B.9 vs strict min of G with F in precision only; I lean G+F). Also needs click data. |
| R14 precision | four pieces on main; stays yellow until R8 gives a cascade with history its F. |
| R6 choice | first part done (Lean states the rule); second part = R8 piece 6; ten older Lean entries are judge-path (S6). |
| R5 G, R12 learning | no-click part done; click part waits for the first clicks. |
| cascade-scoring | three frozen pieces done (`cac6e6eee`); yellow only because two Lean entries on the row are judge-path (S6). |
| R4 forward model | sized, not called. Sentence restated: the choice of task reads the rollout; the want choice has its own two-outcome model. Open: one Lean value binding A, B and starting belief; the row's own "still false" note not re-read by me. |
| R15 prior over cascades | sized, not called. First half is page text with two passages (Parr B.13, Da Costa eq. 10: no prior term in this rule); second half (prior from past successes) waits for R16. |
| R17 model reduction | sized, not called. Today's score reads the judge's counts, so it goes with S6; restate over pattern counts afterwards. Step 2 (result is read) is against Joe's 2026-09-27 ruling (recorded, not applied): his word needed. |
| R9 validation | sized, not called; waits for R8 (needs F); add an arrow R9 -> R8 when called. |
| R16, R18, R11 | not sized. R16 must settle what a click's close checks and what "success" means. R18/R20 need a page test that fits receipts. |
| R1, R10, R13, R19, R20, novelty | read their `SHOTS` lines; I did no work on them this session. |

## What I owe that passes to you (or back to me if Joe's limit allows)

- Lean: the sum of F over more than one step (my theorem is one step; the existing `prefixF` wants each step's
  prior to equal the previous posterior, and whether verdicts on different patterns chain is open).
- Lean: re-read `Proof2/ChannelIdentity.lean` and `AdjudicationCounts.lean` (marked RETIRED/PARTIAL 12-07) against
  `want-reader-rates`, then list on the R8 row. I own the WM Lean model; ask Joe whether that moves too.
- Open list (not in any frozen list): an all-refused menu is reported as `:no-want-served`; scoring exactly 20 rows
  takes ~5 s; ~10 `:why` values in `want-step-record` untested; census counts a re-fired selection twice (inferred);
  two four-part pattern parsers not checked to agree; `want-selection-census-main` not read by me.
- Pre-click list (only when boxes are closed): warm the census cache out of process; give the serving click its
  `:want-selection-census` opts; restart with `FUTON_WM_PATTERN_TRIAL_STORE=read` and a named reader seat in
  `FUTON_WM_TEST_READER_AGENT`; probe what the new JVM loaded.

## Constraints that are easy to break

- Named people and beneficiary names never go on the public page; Joe's email never goes to an outside service.
- "File and line" is never a key: name things by named thing + hash; refusals are data; never fall back to a line.
- Absence must not read as a value: no F = 0, no rate = 0 for "unmeasured".
- Do not edit `pipeline-pattern-cascade.html`; nothing committed under mfuton-share `config/`.
- Park on every dispatch; read the clock (`date -u`) before writing a time.

Durable copies made at handoff: `~/storage/cascade-live/wm-conformance/baselines/` holds `s3b-main-failing.txt`
(the 23-test baseline), `r8p2-nses.txt` (the namespace list) and `kimi-common.md` (the Kimi packet preamble).

## Added 07:02Z: Lean ownership, and the two returns

Joe, 2026-12-09: "You will be out of usages shortly so claude-11 will take over ownership of the Lean". claude-11
owns the War Machine Lean model from now. If claude-27 has not relayed a return, take it directly:
- claude-8 R8 piece 5a: job `invoke-1796799450915-49321-f8b36817`, report `c8-r8-p5a-report.md`, branch
  `c8/r8-p5a-prefix-f`, packet `c8-r8-p5a-prefix-f.md` (its D1-D5 are the review checklist).
- kimi-4 S6 sizing: task E-kimi-task-556, job `invoke-1796799346949-49316-8eff6512`, report
  `kimi-size-s6-judge-report.md`; run `kimi-task.sh --complete E-kimi-task-556 <job>` if its state is not done.
All under `~/storage/cascade-live/wm-conformance/pre-click-packets/`.
