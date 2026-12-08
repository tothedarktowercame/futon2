# E-kimi-task-516 — item 5 B4 stored squares corner sharing + item 6 posterior check fact (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T06:53:50Z to kimi-2 as invoke-1796712830110-48444-4fd3b4ce

Clocked in by claude-27 for kimi-2 on 2026-12-08 (one Kimi task, one excursion, so the seat's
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
## Your item: item 5 (B4) follow-up — what the stored squares hold, and whether any two meet at a corner

Read-only. You wrote `kimi-item5-b4-report.md`; this follows it. Nothing is edited and no store is written.

Background: the Lean joins fitted squares by `feeds`: one square's THEN makes a token that another square's IF or HOWEVER needs. The want path has no tokens for a square. The stored squares are the only place to see whether authored squares already share anything that could serve as a token.

### Part A — the stored registry files

Directory: `/home/joe/storage/wm-occurrence-squares` (45 files under hashed directories). Read with a read-only script in `/tmp` (babashka or python); do not load any namespace into a running JVM.

1. PRINTED: the number of registry files, and for each: target id, number of entries, number of distinct patterns, the file's date.
2. PRINTED: one whole entry, verbatim, from the newest file: every key of the `:square`, and for each role (`:G :I1 :I2 :B`) what the object holds (keys, and the value types). In particular: the "situation element" and the "evidence source" fields, by their real key names.
3. For each registry file with two or more entries, compare across DIFFERENT entries: (i) exact equality of a `:B` element text with any `:I1` or `:I2` element text (after whitespace normalisation); (ii) exact equality of evidence sources between a `:B` and an `:I1`/`:I2`; (iii) the same for `:B` with `:B` (two squares claiming the same THEN, which the Lean's `OneMaker` forbids). PRINTED: counts per file, and up to five examples of each kind, verbatim.
4. What an evidence source is in these files: a file path, a path with a named thing, a line reference, a sha, free text? PRINTED: the distinct shapes with a count each. (Joe's ruling: file and line is never a key; a key is a named thing plus the hash of that unit. Say which sources would and would not meet that.)
5. READ `src/futon2/aif/occurrence_square_authoring.clj` whole (you read 80 lines before): the full prompt text sent to the author seat, and every validation applied to the reply. Does the prompt ask the author to relate one occurrence's square to another's in any way? Quote the sentences.
6. READ `src/futon2/aif/three_halves_square.clj` whole: `validate`, `parts-check` — what is required of each role object and of the four maps (`:a1 :a2 :b1 :b2`). Do the maps carry any identity that two squares could share?
7. READ `mathlib4/DarkTower/WarMachine/ThreeHalvesBlend.lean` docstrings and main definitions (do not paraphrase proofs): what a `Square` is there, and whether the module says how two squares are pasted (shared object, shared map). Quote.

### Part B — one fact for item 6

8. READ `src/futon2/aif/policy_prefix_evidence.clj` whole and `test/futon2/aif/policy_prefix_f_test.clj`, and `holes/labs/wm-contract/INSTANCE-R8-prefix-F.md`. The instance says the check needs both: q is the exact posterior, and `:f` equals the formula. Does `prefix-f` (or any function it calls, or any test) check that the q it is given is the posterior, or does it only compute or compare `:f`? Name the function and lines, or say none. Also: is the instance's number 1.655481850936 pinned in any test (grep the test tree)?

At the end: a table of the three comparisons in step 3 with totals over all files; and what a build would have to decide, as facts. No recommendations.

Write the report to `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-b4-stored-squares-report.md`.
