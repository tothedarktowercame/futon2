# E-final-plop-before-next-click — what changes before the War Machine runs another click

**Date:** 2026-12-04
**Status:** IDENTIFY. Opened at Joe's request ("Let's save your whole plan in
E-final-plop-before-next-click"). No click runs until the "must be done first" items are done.
**Driver:** claude-27 (Lean statements, data side). **Running side:** claude-32 (Clojure on the
click path, deletions, run-time checks; takes the go for a click from Joe directly).
**Operator:** Joe. **Repositories:** `mathlib4/DarkTower/WarMachine` (Lean), `futon2`, `futon3c`.
**Parent:** E-interpret-at-the-click (futon2)
**Relates:** `~/storage/cascade-live/wm-conformance/alignment-audit-2026-12-04/` (`SUMMARY-per-feature.md`,
`BEFORE-NEXT-CLICK.md`) · `~/notes/claude-32/WM-pre-click-2026-12-04.md` ·
`~/notes/claude-29/darktower/` (PaperPrinter on the War Machine Lean)

## Why

Joe, 2026-12-04: "I'd like to have a clear and decisive list about the changes that need to be
made before we run another click. From my side, it means that cascades should be processed the
way that we described that in this session, mainly, but there may be other improvements that
are needed as well."

The click of 2026-12-04 (`wm-click-bd2442a8`) chose a mission with the new selection and then
ran the older judge and the September hand-admitted cascade files. The alignment audit found
the reasons: no Lean for the reading step; no Lean joining the blend to the run certificate;
two cascade scores; several generations of Clojure on or near the click path.

The rule (Joe): the specification is in Lean, Clojure aligns, run time is checked. Code on the
click path with no Lean behind it is removed. Lean changes only with references to the
literature, and is not written to describe the Clojure.

## Must be done first

### Cascades: what the click does after it has chosen a mission

1. **Lean: the reading step.** State concern reading, want recruitment, used-toward and row
   closure. No module has it. [claude-27]
2. **Lean: join the blend to the run.** Join `ThreeHalvesBlend` and the five modules round it
   to `R20Step`, `R20Run`, `SelectionGOverCascades`. Today `ThreeHalvesCascadeBridge` joins the
   blend only to the September score. [claude-27]
3. **Lean: one cascade score.** Keep the October statement
   (`CascadeCoApplyGNovelty.scoreCascadeCoN`, defined on joined cascades) and restate the run
   certificate over it. The September statement (`CascadeEFE.scoreCascade`) stays only as the
   chain case, where the two are already proved equal. [claude-27]
4. **Clojure: the reading step on the click path** after selection, each file naming its Lean
   module (`concern_reading`, `want_recruitment`, `want_recruitment_reading` are lab-only
   now). [claude-32]
5. **Delete from the click path:** the second choice step (`selection-judge` → `judge` in
   `war_machine.clj`), its scorers (`cascade_shape_g`, `wm/cascade_decision`), and the
   September declared-cascade loader with its hash-pinned files (`cascade_sources`). Search the
   sibling repos on the futon3c classpath for readers first. Items 4 and 5 go in together: the
   judge is what picks the cascade and its first pattern today. [claude-32]
6. **Run-time checks,** one per kept step, including: the cascade executed is the one the
   reading step produced; the score used is the port of the one Lean score. [claude-32]

### Selection: what the click chooses from

7. **D24: several linked benefits.** `SelectionR1.belowMass` is stated for one benefit; the
   code takes one minus the product over an item's benefits, so each extra link raises "below".
   Needs a Lean statement with a reference. [claude-27 proposes]
8. **Admission per Joe's rulings of 12-04.** All open excursions are admitted without a benefit
   link in advance; the parent edge decides what the click says an excursion serves (11 of 169
   report a parent mission, 158 report "no parent recorded" until item 1 exists). Tickets on
   their own merits. Run-time check: no closed item in the admitted field. [claude-32]
9. **One retry** when the benefit read answers `refused` on a passing store-read failure. [claude-32]
10. **Confirm on a fixture** that nothing is dispatched before the stop-after-selection
    breakpoint. [claude-32]

## Should follow, does not block

11. Measure selection and admission timings at the next click (the changes are made:
    futon2 `f01e82f7d`, `6cc668b5d`, `2765e5880`).
12. Pre-click step: `(futon3c.cascade.live-r1/reset-graph!)` after any store link load.
13. The drift report does not register the selection namespaces.
14. Typed check that a click with no active injury ignores the old `:active` transaction file.
15. Data: 17 companion documents still "proposed"; `M-joe-reflection` and `M-latex-wysiwyg`
    accepted, not loaded.

## Review of the Lean statements and their literature (Joe, 2026-12-04)

Joe: "regarding the statements and literature supporting them, yes, it would be good to review
that. I had previously asked some agent for the ability to run paperprinter on the Lean
statements and collect the references, that would be nice to see."

So items 1, 2, 3 and 7 each go to Joe as: the statement printed readably, beside the passages
it rests on, before claude-32 builds on it.

**The earlier request.** It went to claude-29 (Joe, 2026-12-01: claude-29 owns the AIF-in-Lean
PaperPrinter workflow). State as of claude-29's notes of 12-01: 100 War Machine modules compile
and emit under Lean 4.29 in a scratch copy; printed pages exist for two modules
(`~/storage/darktower/pages/BeliefStepAtCandidate.html`, `TrialAtCandidate.html`); 132
line-located pointers into source texts (`refs/<source>.txt:LINE`) were counted in 59 of 423
modules, mostly Da Costa 2020 (51), Parr 2022 (41), Friston 2017 (34). Joe's criterion then:
a page is good if it is recognisably like the literature passage the Lean paraphrases.

**References in the modules this plan touches** (my text search, 2026-12-04; a count of what
the files cite, not a judgement of whether the citation supports the statement):

| Module | Line-located pointers | Works named |
|---|---|---|
| `ThreeHalvesBlend` | 0 | Goguen 1999 (once) |
| `ThreeHalvesCascadeBridge` | 0 | none |
| `CascadeEFE` (September score) | 0 | none |
| `CascadeCoApplyGNovelty` (October score) | 3 | Da Costa 2020 |
| `R20Step` | 0 | Smith, Friston & Whyte 2022; Friston 2017 |
| `R20Run` | 0 | Friston 2017; pointers to `refs/friston2017.txt`, `refs/hesp2021.txt` without lines |
| `SelectionGOverCascades` | 0 | none |
| `SelectionR1` | 0 | none |
| `R1ThreeAxes` | 0 | none |

Reading: the selection, benefit-belief and blend-bridge modules carry no literature reference
in the file. Under Joe's rule that is a gap in the existing Lean, before any new statement.

## Order of work

a. claude-29: say what the PaperPrinter workflow can print today and print the statements of
   the nine modules above with their references collected. (Asked 2026-12-04.)
b. claude-27: for each of items 1, 2, 3, 7, write down the passages the statement would rest
   on, then the statement; send both to Joe through (a)'s pages.
c. Joe reviews. Then claude-32 builds items 4 to 6 and 8 to 10.

## Log

- 2026-12-04 20:2xZ: opened; list checked with claude-32 (five corrections applied).
