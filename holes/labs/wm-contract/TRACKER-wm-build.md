# War Machine build tracker

Kept by claude-27. Started 2026-12-06 02:25Z at Joe's request ("what I want to actually know [is] what needs doing to finish the build … a clear tracker").

## The three jobs (summary, 03:48Z 2026-12-07)

| job | question | state |
|---|---|---|
| 1. Pin down the concepts | Does every R-number have one wording, and every key AIF concept one named Lean definition? | Done: 20 R-numbers in the paper's catalogue, 51 of 51 concepts in the census (section G) |
| 2. Reconcile duplicates | Where the Lean has several definitions of one concept, do they provably agree? | 2 of 22 (ambiguity, risk); Joe 2026-12-07: "reconciling the duplicates is indeed important" (G5b) |
| 3. The build | Does a click do what each requirement says, with Lean and Clojure agreeing? | 0 of 22 rows complete (sections B, C, D, E) |

Which requirements are on the click's workflow (Joe 2026-12-07, from the harness figure on the about page): the figure's staged nodes are R1–R8 (with R3a), R13, R14, R16, R17, R19, with R20 around the whole; it draws R9, R10, R11, R12, R15 grey. So R3 and R17 are requirements on the click; R10, R11 and R15 are requirements on the system around it and are not runner work for the click.

Joe on the aim of job 3's planning part (2026-12-07): "since G is over cascades not just individual patterns we need to be fitting squares and forming cascades and also developing a causal assessment of how these contribute to the work. Basically this is looking at a way to make a 'plan' … what I am hoping is that the plans we build with our cascades will be readily interpretable."

**What "finished" means here.** Each requirement row has all six of:
1. a requirement paragraph (R-number) in the catalogue;
2. a Lean statement of that requirement, read against what a click does and found to match;
3. a Clojure function that a click actually reaches and that does it;
4. evidence the two agree: the same values on worked inputs, and a certificate written by the run;
5. a Hazel room for the row;
6. an Arxana record tying the ends, written only after 2–4 hold.

The per-row facts below are not kept by hand. They come from the checker (`scripts/check_wm_r_checklist.clj` over `wm-r-checklist.edn`; output `~/storage/cascade-live/wm-r-checklist.org`). This file tracks the work items. When an item closes, the checker's count should move; if it does not, the item is not closed.

## Where the build stands (checker, 2026-12-06 00:43Z)

| | rows of 22 |
|---|---:|
| complete | 0 |
| requirement paragraph present (2026-12-07) | 20 of the 20 R rows |
| Clojure end reached by a click | 3 (R20 conditionally, cascade-scoring, novelty) |
| Clojure exists but a click does not reach it | 11 (R1 R3 R4 R5 R6 R7 R10 R11 R13 R15 R17) |
| no Clojure named for the row | 7 (R2 R8 R9 R12 R16 R18 R19) |
| Clojure named but missing | 1 (R14) |
| Lean read against the click and matches | 1 (novelty); cascade-scoring in part (2 of 9 modules) |
| Lean read and differs | 1 (R5) |
| Lean present, not yet read against the click | 16 rows, 48 modules |
| no Lean | 3 (R9 R12 R18) |
| Hazel room present | 5 (R2 R5 R7 R8 R19) |
| Arxana record valid | 0 (6 old edges, all stale) |

The largest part of the remaining work is not alignment bookkeeping. For 19 of 22 rows a click does not do what the requirement says, or nothing is named that would. Each of those rows needs either runner work or a decision that the row is not a requirement on the click.

## Work items

State: OPEN (nobody on it), DOING, WAITING (on the named thing), DONE. Owner in brackets.

### A. Decisions (Joe)

| id | item | state |
|---|---|---|
| A1 | R9, R12, R14, R18: settled by the one edition (all kept; see section G). | DONE |
| A2 | R3, R10, R11, R15, R17. Settled by Joe 2026-12-07: R3 and R17 are on the click's workflow (runner work, B2); R10, R11, R15 are not (the harness figure draws them grey). R17 "is needed in some form" and its Lean may have drifted (C7). | DONE |
| A3 | Fitted squares. Settled by Joe 2026-12-07: scoring them is part of what is needed, together with fitting, forming the cascade, and a causal account of how each contributes to the work (B4). | DONE |
| A4 | Arxana records are written only after a row's Lean has been read against the click and the values agree. (My recommendation; not yet confirmed.) | WAITING Joe |

### B. Runner: make a click do what the row says (claude-32 owns the runner; I do not edit it)

| id | item | rows | state |
|---|---|---|---|
| B0a | PC-R1′: new namespace `futon2.aif.want-execution/after-selection` (recruitment, publish, square authoring, want policy, entry), with run-time checks that recruitment follows selection and the selection is from this run. Edits nothing on the click path. Test gaps: recruitment stubbed whole; synthetic fixture. | R5 | DONE (`fcb96e941`, `c924e33d8`) |
| B0b | PC-R2′: the runner change. `:selection` records the outer-selected mission; old `selection-judge`, its two redecision phases and the `:cascade-selection-posterior` branch removed and `after-selection` called; R5 re-pinned; two checks added (executed cascade = the entry's canonical cascade; score used = the Lean port). 13 source files read `:cascade-selection-posterior` (9 futon2, 4 futon3c), being sorted. | R5 | DOING claude-32 |
| B1 | Want effect: the click passes the preference distribution (with zeros) where the Lean needs a strictly positive effect. Click changes, Lean stays (PC-W1). Uses 1/10 for an outcome that does not meet every clause, a placeholder nobody has measured. After B0b. | R5 | WAITING B0b (claude-32) |
| B7 | PC-C3: retry when a read is refused. | click | OPEN claude-32 |
| B8 | PC-C4: admission checks. | click | OPEN claude-32 |
| B2 | Rows whose function exists and is not reached: wire each into the click, or replace it with the function the click does use and say what the replacement does not cover. | R1 R3 R4 R6 R7 R13 R17 | OPEN |
| B3 | Rows with no carrier on the click: observation vector (R2), present-fit mismatch consumed by selection (R8), action to typed outside witness to next belief (R16), outcomes read from the Lean-matching source (R19). | R2 R8 R16 R19 | OPEN |
| B4 | A click builds its plan from fitted squares: (a) fit each chosen pattern to the work as a square; (b) form the cascade from the fitted squares, joined on shared tokens; (c) score that cascade by G; (d) record, per square, what it contributes to the work, so the plan can be read. Lean for (a)–(c) exists as drafts (`FittedSquarePattern`, `FittedPolicyG`); nothing on the click does any of the four. Write-up: `B4-fitted-squares-on-the-click.md`. | cascade-scoring | OPEN (claude-32 runner; claude-27 Lean for (d)) |
| B5 | R20 tripwire is reached only conditionally; say the condition and whether every click should evaluate it. | R20 | OPEN |
| B6 | Run certificate: R20 assembles one certificate per run with a line per row, each naming the Lean statement it checks. Nothing writes this today. | all | OPEN |

### C. Lean (claude-27 owns the WM Lean)

| id | item | rows | state |
|---|---|---|---|
| C1 | Read the 48 unread modules against the click, row by row, recording match / differs / no counterpart / about the old path. Order: rows whose Clojure a click reaches first (R20), then B2 rows as they are wired. | 16 rows | OPEN |
| C2 | Checklist pointers name Lean declarations, not whole modules (key: declaration name + hash of the declaration). | all | Mechanism DONE (`982c76f8b` + fix); novelty row converted. Converting the other rows happens with their readings (C1). |
| C3 | Worked examples in Lean with exact values, for comparison with the click: whole score `scoreCascadeCoN'` on a concrete candidate; one with non-zero ambiguity. | R5, cascade-scoring | OPEN |
| C4 | R5: after B0b and B1 (the "score = Lean" check is in B0b), re-read `WantFreeEnergy.scoreCascadeCoN'` against the click's ranked score and move the row's Lean end to it. | R5 | WAITING B0b, B1 |
| C5 | Lean for the rows that have none, once A1 says what they are. | R9 R12 R18 | WAITING A1 |
| C6 | Split `R20Step` (298 declarations in one module). | R20 | OPEN |
| C7 | R17: read its Lean (model reduction, learning by counts, structural moves) against what structure learning should mean now; say what has drifted. | R17 | OPEN |

### D. Evidence that Lean and Clojure agree (claude-27, with seats)

| id | item | rows | state |
|---|---|---|---|
| D1 | Same-value check per row (as done for novelty: `scripts/wm_alignment_novelty.clj`, 8 inputs agree). Next: whole score, ambiguity (need C3). | novelty DONE; others OPEN | DOING |
| D2 | A reading record carries the hash of the function it was read against, and the checker marks the reading stale when that function changes. | all | OPEN |

### E. Hazel and Arxana (claude-27, with seats)

| id | item | rows | state |
|---|---|---|---|
| E1 | Hazel rooms for the 17 rows without one. A room shows the row's gap list from the checker, not a claim of completion. | 17 rows | OPEN |
| E2 | Arxana record for a row through the store's sanctioned route (the generic route refuses `arxana/*`). First: novelty. | novelty first | OPEN |
| E3 | Retire the 6 stale edges on R5 and R13 (they cannot be removed; mark superseded). | R5 R13 | OPEN |
| E4 | Novelty row has no requirement paragraph. Either an R-number covers it or it gets one. | novelty | OPEN |

### F. Views and tooling (not on the path to "finished"; listed so they are not lost)

| id | item | state |
|---|---|---|
| F1 | Emacs lineup `futon4a-wm-lineup`: open on the declaration (needs C2); show verdicts and same-value checks in the columns. | OPEN |
| F2 | Cascade Live shows this tracker's open items beside the row list. | OPEN |
| F3 | Giraffe updated incrementally (key by item + content hash; about 206 s per full run today). | WAITING Joe on who implements |
| F4 | Printed Lean pages: display faults closed through PP-18; web lineup after. | DONE for now |

### G. One edition of the requirements, and a complete AIF model in Lean (Joe, 2026-12-06: "we need one best-of edition … If we are confident that all the key concepts from AIF are defined somewhere we can consider the Lean pretty solid and complete")

| id | item | state |
|---|---|---|
| G1 | Lay every R-number's definitions side by side: contract, paper, registry (RE-1). | DONE (`RE-1-report.md`; judgements usable, its contract quotations are paraphrases) |
| G2 | Inventory of AIF concepts (glossary, contract's canonical decomposition, registry, Parr 2022, Da Costa 2020) against the Lean declarations that define them (RE-2). | DONE (`RE-2-report.md`: 51 concepts; 45 defined, 22 of them with competing definitions; its "B learning not found" is wrong, `PatternTheta` is it) |
| G3 | `R-NUMBERS-one-edition.md`: one definition per number, and the concept half. | DONE; accepted by Joe 2026-12-07 |
| G4a | Edition applied to the paper's catalogue: requirement sentence on each of 18 paragraphs, new R18 and R19 paragraphs, R8 and R14 titles (p4ng `b090b6e`); checklist requirement pointers updated. | DONE |
| G4b | Glossary brought up to date and extended. Audit `GL-1-report.md`: 24 of 51 concepts had no entry; 52 statements about the implementation, 4 no longer true. Done: 20 new entries (each with its R-numbers and Lean name where one exists) and the 4 corrections. Left: existing entries do not yet name their R-numbers; two entries the audit asked to qualify (observation model A's dated simulation; strategic mission selection) not touched. | MOSTLY DONE (claude-27) |
| G4c | Contract (`futon-aif-completeness.md`) carries the same twenty requirement sentences; gains R20 and the paper's halves of R6, R8, R9, R12. | OPEN (claude-27) |
| G4d | Registry: each `:plumbing` node gets a defined symbol or the Lean statement of its run property. Checklist: lettered parts become rows. | OPEN (claude-27) |
| G5a | Census holds one entry per concept: all 51 have an entry or a stated decision (`CENSUS-decisions.md`). Five census files in mathlib4 `DarkTower/AIF/`. | DONE |
| G5b | Competing definitions: entry chosen for all 22. Relations proved for ambiguity (all four other definitions) and risk (both others): `AmbiguityRelations.lean`, `RiskRelations.lean`. Next: G (the horizon sum, the kernel-grain total, the machine score), then policy grains, C. | DOING: 2 of 22 fully related |
| G5c | Learning of D by counts: `AIF.initialPriorLearning` (Da Costa 2020 eq. 33), with the note that the machine does not use it. | DONE |
| G5d | R9a validation properties as theorems where true; R12a slower-loop inference stated or recorded absent; R18 carried by the checklist's same-value checks. | OPEN (claude-27) |

## Order I propose

1. A1–A3 from Joe: they decide how many rows are in scope and remove the most uncertainty.
2. C3 then D1 for the whole score, and B1 → C4: this finishes R5 and cascade-scoring, the rows nearest to done. (claude-32's order: B0b, then B1.)
3. C2, then C1 for R20; B5.
4. B2 and B3 row by row with claude-32, each followed by its reading (C1), its check (D1), then E1 and E2 for that row.
5. B6 once three or four rows are through.

## Log

- 2026-12-06 02:25Z: tracker started. Checker: 22 rows, 0 complete.
- 2026-12-06 02:24Z: claude-32 confirmed section B and added B0a (done), B0b (doing), B7, B8; B1 now waits on B0b. C2 dispatched to codex-5.
- 2026-12-06 02:28Z: C2 mechanism in: a Lean pointer may name a declaration (name + hash of its text). Novelty row now points at `novelty` and `novelty_eq`. Checker still 22 rows, 0 complete.
- 2026-12-06 03:07Z: A1 investigated and written up; R14's requirement pointer repaired. Checker: 22 rows, 0 complete.
- 2026-12-06 04:23Z: Joe on A1: keep the R-numbers, make one best-of edition, clarify in the paper and glossary; the Lean should define every key AIF concept. Section G added; RE-1 and RE-2 dispatched.
- 2026-12-06 04:29Z: RE-1 in: 3 same, 11 narrowed, 4 different (R6 R8 R9 R12), 3 in one source only (R18 R19 R20). Draft edition written: `R-NUMBERS-one-edition.md`.
- 2026-12-06 04:31Z: RE-2 in. Model-side coverage is close (one concept undefined: learning of D); the larger gap is 22 concepts with several competing definitions and a census module (`AIF/Terms.lean`) that predates the cascade-era Lean. G5 split into four items.
- 2026-12-07 02:18Z: Joe accepted the one edition. Catalogue edited (p4ng `b090b6e`); all twenty R rows have a requirement end; G4 split; G5a discovery dispatched. Checker: 22 rows, 0 complete.
- 2026-12-07 02:29Z: G5a-1 in (13 defined, 9 identified, 29 absent in the census). `AIF/TermsCascade.lean` added and built: novelty, transition learning, want term identified with their carriers.
- 2026-12-07 03:16Z: Joe agreed the order (census entries, glossary, then competing definitions) and said the glossary is likely out of date and may need extending. GL-1 (glossary audit) and G5a-2 (eight census entries) dispatched.
- 2026-12-07 03:23Z: GL-1 in; glossary extended by 20 entries and 4 stale statements corrected (p4ng, see record).
- 2026-12-07 03:25Z: G5a-2 merged (mathlib4 `6eff63744e`): eight census entries, each an alias with its literature line; rebuilt by me. Census now has an entry for 33 of 51 concepts. G5a-3 dispatched.
- 2026-12-07 03:31Z: Joe: sort out the remaining concepts. `AIF/TermsRemaining.lean` (mathlib4 `91a5b86871`): nine entries; four concepts left as parameters by stated decision; census entry chosen for all 22 competing concepts. 46 of 51.
- 2026-12-07 03:33Z: G5a-3 merged (seven entries; two left out as machine bookkeeping). Census complete: 51 of 51. First relation proofs: ambiguity (mathlib4 `ecea92a36b`).
- 2026-12-07 03:34Z: risk relations proved (mathlib4 `3f6b11e939`).
- 2026-12-07 03:35Z: ambiguity fully related (mathlib4 `67e9a05fb2`). G5b: 2 of 22.
- 2026-12-07 03:48Z: Joe settled A2 (R3, R17 on the click; R10, R11, R15 not) and A3 (fitted squares, cascades from them, causal account, readable plan). Summary of the three jobs put at the top.
