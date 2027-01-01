#!/usr/bin/env python3
"""Round out the supplement's HTML page: a dependency graph at the top, and each pattern as a margin note.

Run by wm_supplement_html.sh on the page pandoc wrote. The row annotations include:
  1. Beside each section R1..R20, the row's short pattern from futon3/library/cascade-live/
     twenty-by-three.md (four lines), its War Machine instance, a hand-written note of where the
     short and long forms differ, and, folded, the long form: the fields of its file in futon3/library/aif (the one whose @holds-at names the row), or
     the paper's catalogue paragraph split the same way when no file names it. Implementation notes
     and lines naming a person or seat are left out.
  2. At the top, a graph read downward from "the machine is working" to what that needs. Each node
     links to its section. Node colour is computed from the checklist, as the badges are. The EDGES
     table below is written by hand: it is one reading of what needs what, each edge with its reason,
     printed under the graph so that it can be corrected.

The release notes and their state ledger are read at build time; listed Lean paths are
checked at the same commit the shell script stamps on the page.

usage: wm_supplement_page.py page.html lean-repo lean-sha
Scratch input overrides: WM_SUPPLEMENT_NOTES, WM_SUPPLEMENT_STATES,
WM_SUPPLEMENT_LOCK, WM_SUPPLEMENT_MANIFEST, WM_SUPPLEMENT_CROSSWALK,
WM_SUPPLEMENT_RECEIPTS.
"""
import hashlib, html, json, os, re, subprocess, sys
from collections import Counter
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import wm_map  # noqa: E402
import wm_supplement as sup  # noqa: E402
import wm_paper_outline as outline  # noqa: E402
import wm_aif_variables_page as variables  # noqa: E402

TOP = "W"
TOP_LABEL = "The machine is working"
TOP_TEXT = ("Left alone, a click chooses a want of a mission, has it built and checked, records what "
            "happened, and the next click's choice is different because of it; the run record shows "
            "that each step did what its Lean statement says.")
# Dependencies with no section on this page: the five unstated changes of 2026-12-07 found by the stocktake
# (futon2 holes/labs/wm-contract/STOCKTAKE-selection-readers.md). Kept by hand from that table:
# (title, readers still to settle, what "settled" means).
EXTRA = {
    "S1": ("The steps after the choice read the choice's result (R6's outgoing side)", 15,
           "What this is: until the swap, a click's choice was made by a judge, which wrote two things onto the choice: a law (the rule it applied, with a probability for each candidate) and a certificate (the candidates, their scores, the focus, the precision). The choice is now made by picking the lowest-scoring want cascade, and it writes neither. About 36 functions that run after the choice still looked for those two things; finding nothing, they wrote 'no choice', 'not retained' or 'unavailable' into the run record, though a choice was made and its facts were kept under other names. S1 is done when none of them writes a false statement about the current choice. In the literature's terms (Da Costa et al. 2020, sections 6.2 and 6.3; note NOTE-s1-in-aif-terms.md): the action, the state estimate and the learning update after a choice are all weighted by the posterior over policies, and choosing the single best policy is the high-precision case of that posterior. S1 is the requirement that the steps after the choice read the posterior the choice produced. It is the outgoing side of R6, not a node the R-numbers missed. It turns no R box green by itself: it is needed so that the record of a click says true things, which R12 (later runs learn from the record) and R18 (the record's quantities are the ones computed) both read. "
           "Each reader of the old law or certificate either gets what it needs from the current choice, or is retired with its replacement named. Checked 2026-12-08: the current selection keeps the rule, the menu and the chosen cascade's score, and drops the scores of the cascades it did not choose; it computes no probability over cascades. 11 readers need a fact the choice has under another name, 5 need the dropped scores, 7 need something only the old judge's law has, about 9 read the judge's own decision and never the click's choice, 7 are not reachable from a click. Answer: one function supplies the first two groups, the third says by name that it does not apply, and the old key names are not written (that would let about 9 readers go on to read a probability that does not exist). Four parts. Part 1 done 2026-12-08 (futon2 a66c2166e): every scored cascade's score is kept on the choice, and two readers that wrote 'missing' or nothing into every run record now write the chosen cascade's score terms and the mission. Part 2a done 2026-12-08 (futon2 78351ebcb, 18fc620cc): the rank, the candidate id, the terminal receipt's score row and the precision row read by the valence update now come from the choice. Found on the way: the check that the choice told its candidates apart compares probabilities, and on a current click it has only ever seen an empty list, which passes; part 2b (done 2026-12-08, futon2 ddb8be459) makes it compare G, which is what the choice is made on, so it can now fail; the candidate rows of a click are the scored cascades, and the record names the kind of action chosen. Part 2c done 2026-12-08 (futon2 ba0a70da7, 4be313aa9): readers that have only the saved run record (the run narrative, the report card, the terminal receipt, one loop-node row) get the choice from one function over the record; a record that kept no scores says so by name. Part 3 checked 2026-12-08 before building: about 15 readers ask the current choice for something only the old judge had; four of them turned out to have the fact under another name; the rest will say by name that it does not apply. Found on the way: when a click is held, a piece of the old certificate is written onto the current choice, so it can be mistaken for the judge's (fixed 2026-12-08, futon2 515a2d36e); the saved record of a held click does not name the choice that was made (queued); and on a close of the current kind no measurement of the work is run at all, which belongs to R16."),
    "S2": ("The action names its kind: a want cascade", 0,
           "Readers that branch on the action's kind handle the current action by name, not by falling through. Done 2026-12-08 (futon2 1e59debfc, de3d528f4): six readers branch on the kind by name, each held by a test with the kind removed as its bad case; a further test fails when a reader not on its list reads the kind during two test clicks; full run on main, no test joined the failing set."),
    "S3": ("One function reads the action's patterns", 0,
           "Readers that look for the action's patterns find them in the map. Checked 2026-12-08: of 13 reached readers, some return nothing and some return the whole map as if it were one pattern; one of those leaves the close's check of produced results with nothing to check. Part 1 done 2026-12-08 (futon2 7fc7bc224): seven readers that write a record or show a seat now get the patterns from one function. Part 2 done 2026-12-08 (futon2 9c8eaef60): the enacted step at close and the ledger's readers say by name what they do with a want cascade; no verdict changed. The three futon3c readers never see the click's action: they read a decision the judge makes at scan time, so they are counted under S1."),
    "S4": ("The runner's target is the mission; the cascade has its own key", 0,
           "The mission registry look-up, the standing-decision read-back and the revision check at close all match. Done 2026-12-08 (futon2 004350158, d976af792): held by tests over nine readers; full run on main, no test joined the failing set."),
    "S5": ("An identical run is refused; a different cascade is not", 0,
           "The runner's duplicate-run guard can fire on a current click and tells two cascades over one mission apart; a mission with open rows is not shut out by it; the unused command-line repeat stop, whose authorisation by learning was deleted on 2026-10-28, is removed. Done 2026-12-08 (futon2 b1bcf8b76, 1efc501ce): four tests on a real entry; full run on main, no test joined the failing set."),
    "S6": ("The judge is deleted from the click", 0,
           "What this is: on 2026-12-07 the judge's choice was swapped for the want path's choice. The swap was meant to end with the judge gone. Since then the judge has still run once per click to produce readings over 14 observation channels (belief, precision, prediction errors, accumulated counts), which are written on the record and which the choice does not read; while producing them it also builds and scores its own candidates, and that work is thrown away. None of this is part of the model being built: the beliefs it updates are not the beliefs the want choice scores on. It is dead code and is not kept working. "
           "Done when a click makes no call to the judge, the readings cell and its keys are gone from the click and the record, every reader of them is removed or reads the want path's own quantity, and the Lean items on the checklist that describe the judge's scoring are marked as about code a click no longer runs. Joe, 2026-12-09: deleting the judge is part of what the swap intends; dead code is not to be looked after. The number on this box is files that name the judge's run or its readings (judge-fn, selection-judge, :aif-readings): 35 counted 2026-12-09 before the three pieces; recounted 09:43Z after them, 19, all tests (17 test namespaces and the two test-support files runner_fixture and want_selection). No src or script file names them (two runner lines and one report line match only selection-judgement-not-observed, a different key). Done 2026-12-09 10:56Z (futon2 cdaeeccfa, 291ceb727, 940ead6e9, 10df3e3e1; futon3c bed59a42e): the judge's tests and the fixture judgement are deleted, its one live test kept on its own, and the futon3c wires that drove the deleted tests retired. 10 test files still match the names, each as an absence check, a comment or a different key. The judge's code that reads old records stays for the reports, as said above."),
}
# Joe, 2026-12-09: "green" should be realistic (some of the criteria need observed data
# from a click and some do not). A box named here has two parts. The part that needs no
# click can turn the box green; the part that needs a click's data is shown on the box
# and counted on the top box until a click supplies it.
NEEDS_CLICK = {
    "R5": "test records read on a live click (0 until the serving process is restarted with the two settings and a click closes)",
    "R12": "a count changed by one click's result and read by the next (0 until two clicks have run)",
    "R8": "a cascade chosen twice with a test result from its first click (0 today: 0 valid want choices in 321 run records; the runner began recording want choices on 12-07 and the last click was 12-04)",
}
# The no-click part of such a box, while it is still open. Kept by hand.
BUILD_OPEN = {
}
# The plan: every box that is not met, in build order, grouped in stages. Kept by hand; one plain
# sentence per box saying what is missing. Joe 2026-12-10: a short ordered plan, no agent talk, and
# the same boxes as the graph. A box leaves this list only when it turns green.
PLAN_METHOD = ("Each named quantity of active inference is taken from the literature, stated in Lean, built in "
               "Clojure that matches the Lean, and checked on a run. The machine stays runnable: each piece "
               "lands on main with the click path working, and a click is run at the end of each stage.")
PLAN = [
    ("1. The task choice becomes a full active-inference choice", [
        ("R8", "now: building the second click", "F for each policy, from the endings actually observed (Parr B.4); built for one click, the sum over a trial's clicks is being built. Replaces the removed judge's prediction errors and F."),
        ("R14", "on main, not live; the trial over three clicks (held epochs, G summed over the trial, stopping as a null outcome) merged to main 2026-12-10 (be4b10876); old test values restated for the new law and checked by hand, the Lean restated to match; four older tests ruled and fixed (12-10, a78c479b9 to 05c7d0d09); 48 test namespaces that were already failing before this work are to be sorted out before any click (sorting started 12-10: the first, a test fixture that reached a real agent call and leaked into the next test, is fixed, fcbd410db, 394c9782b; the 20 supervisor test failures had one cause and are fixed, cf1845f16; of the next ten sorted, none is a defect in the code: each is a test written before a later change to what the code requires, and their fixes are being made in groups by cause, nine fixed on main (12-10 and 12-12, 354d0a073 to 2e43ee7c7), the makeup migration's own test among them; two that checked against today's live task list are rewritten on recorded fixtures (main 12-12, d312ca651, 1384a9681); the state-wiring tests now run on a closed run built by the code's own writers (main 12-12, e05fed217), and three more are restated to deliberate changes (05d92fc68 to 384a2182a); the last batch sorted (12-12) has three shared causes, each now being fixed for all its tests at once: a test-only copy of the run history the scorer reads (shared helper and first two test files on main 12-12, 6fdfe9441 to d2c26b7b1; it exposed a check dropped on 10-30, that a precision carried from the previous click was not tampered with: traced 12-12, the task choice needs no carrier (SPM's update always returns to the trial's prior, so its value does not depend on the previous click's), but the want step's precision does carry one, and a tampered or old-format carrier there was silently replaced by a flat prior; it is now refused by name (on main 12-12, 053d4c9b2; checked against the live runs: the next click's predecessor is readable, so it does not refuse), and the F of a policy with no observations now records that it was computed over none (on main 12-12, 6dd181a67)), a task choice held by the click, and the makeup's newer required fields; one test of the reading-policy posterior and two entries in the index of places where the machine exchanges with an agent were held until it was settled whether the runner still uses that posterior: it does not since the judge was removed (12-09), and the posterior is computed at the task choice instead, so they are moved there or retired (main 12-12, 1508f2575 to b0aef518c; the want path's own cases are now tested on whole clicks, and code left with no reader is with its owner for deletion); a selection-history test now runs on a stated all-linked task relation instead of failing for want of one (main 12-12, 24cf4f566); a consumption test found that a choice made before two successive changes to the makeup could not be consumed after them, and that the live state could meet the same refusal: each change stays one kind, and a chain of checked changes is being made acceptable; a test whose pre-author snapshot counted a row nobody could read as observed found a real defect: such a snapshot is now refused (main 12-12, cef901381 to 6b0d76de7); one tests a ticket-preparation step that no click can reach since its producer was deleted on 10-28; Joe 12-12: tickets are included, so a producer on the current selection path is being built (its pure policy is on main 12-12, 8f481501d; the runner seam is on main 12-12, 1b17c2f63, 845b6da89: the preparation step goes through the same reading, authoring and binding stages as any other work, reading the ticket's text with only the preparation step open, and the bound choice is checked against the policy; the old ticket test is restated on it, and a preparation step that reaches its declared row now counts as reached in the click's closing account too, found only by the ticket's want at its declared place (main 12-12, 35f11af82, 1b9d8d04f); a ticket that is not ready is now refused by name rather than sent on as ordinary work (main 12-12, c97e1162c, d8eddac74); every ticket the live readiness record has assessed is marked unknown for the same reason (its inputs changed during the assessment), so no ticket can yet become ready; the cause is found (the assessment's inputs included a fingerprint of the whole agent roster, whose activity counters change every few milliseconds) and fixed: ownership now records who owns the ticket, and the roster fingerprint is kept as provenance outside the comparison (main 12-12, 30e0dceb9, 88bb57f1b); the tickets still need reassessing before any can become ready (a rehearsal on a copy, with the assessing agent stubbed, keeps each verdict and it stays current; the real pass waits on the assessing agent's seat, which is on a lapsed plan like the click's own author seat, ; the assessment had been saving its evidence under the locked code directory, now under the data directory, main 12-12, 128bec180, acb68f2d2)); one finding: since the judge was removed, no click writes the readable scan report, which is recorded as absent); an off-line rehearsal of the first two clicks found defects (the second click was refused for an operator-focus pick (fixed on main 12-10, 0b211d3e5; a rerun on copies consumed it); a missing stopping G crashed instead of refusing (fixed on main 12-10, 4e0c27e91); a refused task choice left no outcome in the run record (fixed on main 12-10, 33a964b3f); the makeup now carries A's four learning rates, the null outcome's starting preference 15/100 and C without forgetting (main 12-10, 7418cd4d1, 83423e522, b8608ac75), so the live state needs its makeup migration written before the first click (tried on copies 12-10: without it the next click refuses on the makeup pin; with it the state reads back unchanged apart from the pin; the live write comes after validation, and the rehearsal is rerun with it first); the old 55/35/5/5 copy of C in the decision code is deleted, so C has one source (main 12-10, f84d32915), and the Lean states the same C (mathlib4 d9290cd55c); C is now learned as in SPM: an outcome counts only where its count is above 0, no forgetting, and the scorer will read softmax(psi(c + 1/32)) (main 12-10, e256ccc8f; wiring it into the scorer is the next piece); the run-facts export cannot read a later click (the second click's record now keeps its field, predecessor and relation, main 12-10, 0b70ec496; the export now reads the trial's length from the records for both clicks, and a later click's pick reach and relation (main 12-10, 9318030ee); a policy ruled out by an observation is recorded with no F and probability exactly 0 (Joe 12-12; Lean mathlib4 6b06cdbca4), and the export now carries the task choice's posterior with the stopping policy ruled out, and the Lean check of the posterior (Q11) passes on a test click (main 12-12, 80aeaf599); the older test of this export now checks it on the task choice too, including that F differing between policies moves the posterior (main 12-12, b7f7616b3), and a record missing a policy's mass now exports as absent instead of crashing (237373f68); a later click's record does not yet say which patterns each cascade fires over the clicks still to come, so the check that cascades with the same pick and different patterns get different G (Q12) could not be made there; added on main 12-10, 04f4a738d; corrected 12-12 (ad751de67) to report what fires in the step that produced each G, so a chain whose later picks can never start reports no firing there and its equal G with the single pick is an honest tie, not a violation; the rehearsal was rerun on copies with the makeup migration first, 12-10: the migration, the pin and both clicks behave as intended, and the bad case is refused; the second click failed the check that every open task is enumerated (Q1) because a helper's task file appeared between two reads of the task list in one click: the helper script is fixed (futon3c d32038a76), and the task list is now read immediately before and after the choice's own read, with one retry and then a typed refusal if it moved, main 12-10, 0fd9e5488); one tie between two cascades (the literature check, 12-10, found SPM scores every future step with the current counts, so that form is not used; since 12-12 (bc65a7072) a pattern repeated along a chain is again less novel than a new one on the trial path, which separates the click-1 tie on the rehearsal record (8.864816 against 8.656483); further evidence still to be wired: each pattern's counts from observed firings, and ambiguity from a learned A; the belief over a cascade's states is now split into independent factors whose product equals the full belief exactly, so long cascades can be scored in milliseconds instead of minutes, main 12-10, 408a4e9c4, d06f6bd5f, not yet used by the scorer); Q7 (no absences on the chosen decision's path) fails on both rehearsed clicks for three causes: rival cascades' inputs counted on the chosen path (fixed on main 12-12, 3992121f1), a zero cone recorded as an absence (fixed on main 12-12, 6e92284ee), and the next click recording 'changed' instead of the previous click's actual ending (fixed on main 12-12, a692da78a, with the export reading it, b2505c0c7); Q9 fails on every click (its certificate rode on the judge and was removed with it on 12-09; its authorisation of 11-01 covers the cascade scorer's preference, not the task choice's, Joe decided 12-12: the task choice's C becomes two learned outcome modalities, completion and relevance, seeded from the authorised kernel; the outcome map and the seeds are on main 12-12, 0b856cb8b, 7c436b481, and reproduce the kernel exactly; relevance gets a not-observed level so a stopped outcome pays for both parts, as in SPM; the not-yet-evaluated outcome's starting preference follows the same rule as before (the geometric mean of the four ending preferences, now of the authorised kernel: 22/100), which keeps it between a related and an unrelated pick as in the earlier C (main 12-12, 5383c949d); the scorer now reads them (main 12-12, aebe6f6b9 to 7671e018e: one scoring path; the outcome's chance is the product over the two measures, its cost the sum; with these seeds holding loses to an unrelated pick that carries novelty))), being fixed; the rehearsal is repeated before any click", "pi, pi_0 and a precision beta learned from outcomes (Friston 2017 eq. 2.7, 2.8); the task choice now computes pi at the first click of a trial, where F is the same for every policy, so beta stays at its prior until the later clicks of a trial are built. The removed judge computed pi (cascade-selection/selection-posterior); it is rebuilt here over the task policies."),
        ("R6", "on main, not live", "The task taken is the most likely next task under pi (Da Costa eq. 11), not the least G alone; the task choice uses it, recording the old least-G choice beside it. Not yet in the serving machine: a choice to stop must first stop being reported as work exhausted."),
        ("R15", "done: on main, read at the next click", "A habit E over the task policies, learned once per trial from the recorded policy posterior (Parr B.12), counted per policy (policies are task classes that recur across menus). The task choice reads it: pi = sigma(ln E - F - gamma G), with ln E normalised over the policies on the menu. Its rate settings (eta-e 1, omega-e 9/10, e-seed 1) are in the makeup and the live state is migrated to them. No recorded click has a policy posterior yet, so the learned E is still at its starting value and changes no choice today (pi identical for all 14 policies on 12-04)."),
        ("R4", "now: designing B learning; starter seed decided (4 to 1); the belief is being split into independent groups of pattern units, as SPM does, before the transitions can be uncertain (design done; first two of five pieces building)", "One Lean value fixes the task choice's A, B and D, and the code reads it. The transition (whether a pick's patterns fire and produce their tokens) is certain today, while the information-gain term reads separate flat counts; in SPM both come from one set of counts (spm_MDP_VB_X.m:306, :319). Learning those counts from observed endings (Parr B.12) is owed. It needs the transition to read the counts, because a certain transition would only ever count its own predictions. No recorded click carries fired-pattern evidence; the counts must come from the posterior after each ending."),
    ]),
    ("2. G is risk plus ambiguity, from a learned model", [
        ("R5", "on main, not live", "G is risk plus ambiguity; ambiguity is computed from the map from predicted state to ending (A). With the present one-hot A it is 0 and G is unchanged. A learned A, counted from the endings observed and rebuilt from the recorded clicks, is on main and gives ambiguity above 0; the scorer does not read it yet, and its rate settings enter the makeup together with that wiring."),
        ("R19", "now: the literature is read (SPM, Sajid 2021): C learns by counting outcomes with no forgetting, and is read as the expected log preference; the update in our code is being brought to that rule; then the scorer reads the learned C together with the learned A. On 12-04 the SPM rule leaves the choice unchanged; our current update would have broken the stopping policy", "Risk against the preferences C is recorded but not ranked. The learned C, counted once per trial from the recorded clicks, is on main, but nothing live reads it or the makeup's C settings: the scorer uses the starter values 55/35/5/5, with 15 for the null outcome, written into its code. Owed: the scorer reads the learned C."),
        ("R13", "later", "No comparison shows a multi-step policy beating the one-step choice where they differ."),
        ("novelty", "later", "The information term is computed; its Lean is not yet shown beside the code's value."),
        ("cascade-scoring", "later", "Inside a task, the score is an acceptance chance with no forward model."),
    ]),
    ("3. Beliefs and their updates", [
        ("R3", "now: reading what was removed", "The belief over states is not updated by prediction error on a click. The removed judge did this (belief update from prediction errors); it is owed at the task choice."),
        ("R1", "later", "The belief has no explicit mean and precision."),
        ("R2", "later", "Observations have no single format shared by live and predicted operation. The removed judge had one (the 14-channel observation envelope and its per-channel prediction error)."),
        ("R7", "later", "Precision per evidence channel is not learned from that channel's errors. The removed judge did this (precision/update-precision-state, inverse rolling error variance); it is owed on the live path."),
    ]),
    ("4. The loop closes across clicks", [
        ("S1", "later", "About 15 readers still read the old choice record."),
        ("R12", "needs clicks", "No count changed by one click's result has yet been read by the next choice. The apparatus admission check the removed judge ran (calibration-cycle) belongs on this slower loop, off the click."),
        ("R16", "later", "What a click changes outside is not read back by the next click's choice."),
        ("R17", "later", "Model reduction is not run from a click, and its result is not applied."),
    ]),
    ("5. The machine checks itself and runs unattended", [
        ("R18", "later", "No run certificate compares each recorded quantity with its Lean value."),
        ("R9", "later", "Nothing computes the validation properties (F falls on average; G responds to stress)."),
        ("R20", "later", "Stopping on a tripped wire and the final run certificate are not reconciled."),
        ("R10", "later", "No schedule; no check that a tick changed anything."),
        ("R11", "later", "No shared budget checked among agents."),
    ]),
]
# Shots: the box to turn green next, in order. Kept by hand.
SHOTS = [
    ("S4", "done 2026-12-08", "the three look-ups match on a click's close, each held by a test that fails when given the cascade name"),
    ("S5", "done 2026-12-08", "an identical run is refused and a different cascade over the same mission is not, each held by a test; the dead command-line stop is removed"),
    ("S2", "done 2026-12-08", "the action carries the kind :want-cascade, and every reader a click reaches that branches on an action's kind has a branch for it by name, each held by a test"),
    ("S3", "done 2026-12-08", "every reader that looks for the action's patterns gets them from one function that reads both shapes. Part 1: readers that write a record or show a seat. Part 2: the close's check of produced results and the learning ledger, each after its own check"),
    ("S1", "parts 1 to 3 done 2026-12-09: no function reads the old keys on a click and gets nothing (a test on main pins that count at 0). Paused, not finished: 9 named readers of the saved record and 6 named readers in futon3c and one report script are left on a list frozen 2026-12-09 00:40Z, and each is done when an R shot needs it", "each reader of the old law or certificate is supplied from the current choice through one function, or says by name that the fact does not apply. Part 1: keep every scored cascade's score on the choice, and two readers. Part 2: the other readers of facts the choice has. Part 3: readers of facts only the judge's law has (whether the choice should have a probability over cascades is R6's question). Part 4: displays that show the judge's decision, not the click's"),
    ("R8", """list frozen 2026-12-09 06:20Z at six pieces. 1 (done 06:40Z, mathlib4 d4ae2a058e, module WantStep): the Lean statement of one observed step of a want cascade and its free energy. 2 (done 06:25Z, futon2 7bf839cfc): the run record keeps what the scorer read: the counts per pattern, their source and the instant. 3 (done 06:41Z, futon2 main): a record of steps per cascade, joining each click's test results to its cascade, that says whether it is complete. 4: the reader's measured error rates, or the step is refused as unmeasured (4a done 06:57Z; 4b settled 07:03Z: the reference is a second, blind reader on another model family, so the rates measure disagreement between readers, not error against the truth). 5 (restated 07:10Z): 5a, the pure F function, on main 07:04Z; 5b (futon2 fee27e9c0, 09:16Z): WITHDRAWN 2026-12-09 14:57Z (Joe): it removed F from the precision on the claim that F is common at the choice; that claim misreads B.4 (rival policies are scored on the same observed outcomes and F differs once anything is observed) and would stop precision learning from outcomes, so 5b is reverted (15:03Z, futon2 3e30f0721); 5c (with claude-8 from 09:22Z): the summed surprise of every verdict over all clicks is computed from run records off the click, for R9 and R17. 6 (mathlib4 f6a8929e09, module WantFCommon): WITHDRAWN 2026-12-09 14:57Z (Joe): its hypothesis that F is the same for every cascade is a misreading, and the module is not evidence of conformance (status header, mathlib4 e3cf8f0ab5). Owed instead: F per policy from observed outcomes, in the posterior and in the precision update (Friston 2017 eq. 2.7), at the choice whose candidates are rival policies. One shot for R2, R3, R7 and R8""", """the click's rule for choosing includes a free energy for each candidate cascade, computed from what was observed (Friston et al. 2017: the agent keeps a separate record of expected states, in the past and future, for each allowable policy; Parr et al. 2022, appendix B.2.2). For a want cascade the observation is a reader's verdict on each pattern after a click closes, and the prediction is the chance the scorer gave that pattern before the test. Inventory 2026-12-09: the real run records hold 0 valid want choices and no test has run on a real click, so no cascade has an F to compute today; the pieces are built and tested without a click, and the box also needs data from clicks. The Lean already refuses a step whose reader error rates were assumed and not measured; no rates are measured for the want test today"""),
    ("S6", "called 2026-12-09 06:55Z; list frozen 07:05Z at three pieces. 1 (with claude-8): the click no longer runs the judge's readings phase; R16's thetas, read from the want entry, are kept under their own key. 2: the runtime no longer builds the judge for a click (its judge function, the selected judgement it fed to cascade revision, and the replay tool's call). 3: the Lean items about the judge's scoring are marked as about code a click no longer runs, and the rows that were held by them are restated. The judge's code itself stays, because reports and the status-page scheduler still call it", "a click makes no call to the judge; its readings and their readers are gone or read the want path's own quantity; the Lean items about the judge's scoring are marked as about code a click no longer runs. Boxes that were held yellow only by judge items (cascade-scoring, R6's ten older entries) are then judged on the want path alone. R17 loses the counts its score reads today and is restated over the pattern counts"),
    ("R2", 'queued; restated after S6', "Restated 2026-12-09 09:20Z after S6 (a click no longer calls the judge, futon2 4f0a9f9c0). WITHDRAWN 2026-12-09 14:57Z (Joe): the sentence here that F is the same for every cascade, from R8 5b (fee27e9c0, reverted as 3e30f0721). The observation of a click is the close's before/after projection of the chosen rows (mission-observation capture-before, capture-after, project, read by want-close-class), and it reaches the next choice only through the pattern counts (R12). Done when the Lean for the observation is read against that projection. The row's older Lean entries are about the judge's observation envelope, a path a click no longer runs"),
    ("R3", 'queued; restated after S6', "Restated 2026-12-09 09:20Z after S6 (a click no longer calls the judge, futon2 4f0a9f9c0). CORRECTED 2026-12-09 (kimi-3 audit, checked against the papers): an earlier text here called the count fold the belief update and rested on R8 5b, which is reverted. The count fold (pattern-belief/history, Da Costa et al. 2020 eq. 21, a = a + sum o x s) is learning of the likelihood's counts, R12's part. R3 asks for the update of the belief over hidden states by prediction error, the free-energy gradient (Da Costa eq. 8; Friston et al. 2017: state prediction error = -dF/ds), which lowers F. On the want path nothing computes it; S6 removed the judge, which did. Owed: a state belief per policy updated by that gradient and read by the choice. Done when it runs on a click and its Lean is read against it. The row's older Lean entries are about the judge's belief update"),
    ("R7", 'queued; restated after S6', "Restated 2026-12-09 09:20Z after S6 (a click no longer calls the judge, futon2 4f0a9f9c0); the earlier premise R8 5b (the choice reads no F) is withdrawn with 5b's revert (3e30f0721). R7 asks for a precision per channel, applied wherever a channel is used and learned from its errors; the per-channel registry was the judge's and is owed again on the live path (S6 owed list). Today the want path has one evidence channel, the reader's verdict, and its precision is the reader's measured error rates (want-reader-rates, from pairs with a second, blind reader on another model family, R8 4b); they weight the verdicts' F off the click (R8 5c). Done when the Lean for channel precision (ChannelIdentity, AdjudicationCounts) is read against want-reader-rates and a producer of pairs exists. The precision over policies (beta) is R14, not this row. The row's older Lean entries are about the judge's per-channel registry"),
    ("R5", "part needing no click done 2026-12-09 02:36Z; part needing a click waits for the restart and the first clicks", "without a click (done): the Lean for the want score is read against the scorer the click uses, three entries, and agrees with the numbers a test on main prints; a test holds that a pattern refuted in the records changes which of two cascades is chosen. With a click (open): the scorer reads test records written by earlier clicks. The 321 old records were moved to an archive on 2026-12-09 and the store starts empty. The row's 13 older Lean entries are about the judge's scoring, which a click no longer runs (S6, 2026-12-09); they are marked as such. Four of them were read against the horizon scorer (cascade-coapply-g/compare-at-horizon), which the want choice does not reach: its want-side caller, want-cascade-scoring/compare-cascades, has no caller. Not met while G is not risk + ambiguity (kimi-3 audit, checked against Da Costa et al. 2020: policy selection minimises risk and ambiguity): today ambiguity is 0 by construction, risk is recorded and not ranked (R19), and the ranked score is a closed-form acceptance chance with no forward model. Owed: both terms from a forward model, ranked, reported apart"),
    ("R12", "part needing no click done 2026-12-09 02:45Z; part needing a click waits for the restart and two clicks", "without a click (done): the Lean that states the count update is read against the function that counts; a test on main holds that one click's test result, written to the store and read back, changes the score the next click gives, that a record written twice counts once, that a record only partly written is left out and listed, and that a read as of an instant before the write sees nothing. The store in that test is a stand-in. With a click (open): a count changed by one click's result is read by the next (0 today). The row's three older Lean entries are about the judge's calibration scan, which a click no longer runs (S6); apparatus admission (calibration-cycle/admit-apparatus!) is now called only by the report script. Whether it moves onto the want path or stays a report certificate is open"),
    ("R14", """all four pieces of the frozen list on main 06:10Z; R8 5b (futon2 fee27e9c0) removed F from the precision; WITHDRAWN 2026-12-09 14:57Z (Joe): reverted 15:03Z (futon2 3e30f0721), and the Lean entry precisionTerm_eq_zero is withdrawn as evidence (F constant freezes precision, contradicting this requirement). Restated 2026-12-09 14:37Z (Joe asked where the candidates come from): the want step's candidates are the connected pieces of one mission's row/pattern recruitment graph (want-cascade/cascades), disjoint by construction, so they are separate parts of the mission's open work, not rival policies for one outcome; if the recruitment connects every row there is one piece and no choice. R14 asks for a precision over policies that sets how sharply the agent commits to the best one; the rival policies in a click are at the task choice (outer-select/select, which mission), and that choice reads no precision. So the beta computed at the want step, and the Lean entries matched against it, describe a comparison that is not R14's; WantFCommon's hypothesis (policies share one trial's states and differ only in transitions, Parr B.4) is also not obviously true of disjoint pieces. Read against the task choice 14:37Z: it takes the unique minimum of G and carries no precision. Joe 2026-12-09: a precision learned from outcomes is needed; owed there: F per policy, pi = sigma(ln E - F - gamma G), beta = beta_prior + (pi - pi_0).G (Friston 2017 eq. 2.7). Pattern restated: futon3 policy-precision-commitment-temperature (10b1646)""", """the choice among rival policies (the task choice) carries a precision gamma = 1/beta, inferred from outcomes: pi = sigma(ln E - F - gamma G) with F per policy from the outcomes observed so far (Parr et al. 2022 B.4), pi_0 = sigma(ln E - gamma G), and beta = beta_prior + (pi - pi_0).G at every choice (Friston et al. 2017 eq. 2.7, 2.8), each term recorded. Restated 15:09Z (Joe, 2026-12-09): the 07:10Z sentence here (F the same for every cascade, update term 0, nothing owed) is withdrawn; constant F freezes precision, which contradicts this requirement"""),
    ("R15", 'queued; restated after S6', "Restated 15:09Z: the choice among rival policies reads a habit prior E over them, learned from what was done before: pi_0 = sigma(ln E - G) and pi = sigma(ln E - F - G) (Parr et al. 2022 B.7, B.9), with E's counts updated by e = e + pi (B.12). Today the want model's E is uniform (want-uniform-habit): present but constant, and never learned; the learned E is owed. Withdrawn: the 09:20Z citation of Da Costa eq. 10 and Parr B.13 as a passage for having no E (they are special cases without E; B.7, B.9 and B.12 carry and learn it), and the clause resting on R8 5b (reverted). The row's older Lean entry is about the judge's habit masses"),
    ("R16", "queued", "what a click changed outside is read back by the next click's choice; needs S1, S2, S4 and R12; and a test click that builds its work through the constructor production uses (today none does); and a settled answer to what the close of a click checks: today the author is asked for every compiled step, and the close checks none of them"),
    ("R4", "queued; sized 2026-12-09", "a click makes two choices. The choice of task reads the forward model the Lean on this row states (states, transition, likelihood, horizon). The choice among want cascades reads a different, two-outcome model (accepted or not), whose Lean is on R5. Done when the row says which choice reads which, and one Lean value binds the click's A, B and starting belief for the choice of task (today none does). Restated 2026-12-09: the sentence before said 'the choice' without saying which"),
    ("R6", 'open: WantFCommon withdrawn as evidence (2026-12-09); restated after S6', "Restated 2026-12-09 09:20Z after S6 (a click no longer calls the judge, futon2 4f0a9f9c0) . WITHDRAWN 2026-12-09 14:57Z (Joe): the claim that the choice reads every term of the posterior because F is common and drops out (WantFCommon IsChosen.posteriorF_lt). F is the free energy of each rival policy given observed outcomes and does not drop out; the posterior pi = sigma(ln E - F - gamma G) with F is owed where the rival policies are compared. The ten older Lean entries, about the judge's list and posterior, are marked as about a path a click no longer runs. Open: the Lean's containment order is stated over the judge's candidates; whether it is restated over the want arrangement's edges (want-execution/arrangement) or dropped"),
    ("cascade-scoring", "all three pieces of the frozen list done 2026-12-09 06:47Z: the row lists the Lean for the scorer the choice reads; seven tests on main hold the four refusals and the 20-row limit (futon2 test namespace want-score-refusals-test); the limit is stated here. Restated 2026-12-09 09:20Z after S6: the judge's building of candidates no longer runs on a click and its Lean items are marked as about that path. Settled 2026-12-09 09:42Z: a click scores cascades at two choices. The task choice runs outer-select/select, then selection-canonical-g/score, then compare-at-horizon (checked by grep), so the two :matches items read against compare-at-horizon (CascadeTransition guard, scoreCascadeCoNIndexed') hold for the task choice's scorer, and the reach table's 'reached' stands. The want choice does not reach compare-at-horizon (kimi-2, E-kimi-task-566): its scorer is want-cascade-acceptance/score, whose Lean is R5's three WantFreeEnergy entries. Scoring a cascade of exactly 20 rows takes about 5 seconds", "where the click gives a cascade a score it is the Lean's score, and each of the click's four refusals is either an input the Lean's types exclude (three, a malformed list of rows) or the stated limit of 20 rows, above which the click refuses and gives no score while the Lean has a value. Each is held by a test built from the bad input. Restated 2026-12-09: the sentence before said the two sides refuse on the same inputs, and they cannot, because the Lean has no limit on rows"),
    ("R17", "queued; sized 2026-12-09", "two steps, red to yellow to green: model reduction is called by something a click or its slower loop reaches; then its result is read. Read 2026-12-09: a want click's trace append reaches the model-reduction score, over counts of 14 observation channels by 7 statuses for one entity (nothing per pattern or per cascade). On the serving process it has not scored: the five newest records that carry the result all say the list of proposals could not be loaded. The list loads from the futon2 directory; the code names its file by a path relative to where the process started (cause inferred, not confirmed). The second step, reading the result, is against Joe's 2026-09-27 ruling that the score is recorded and not applied, so it needs his word. Restated 2026-12-09 09:20Z after S6: the trace append that reached the score was the judge's readings, which a click no longer runs; a want click now only accumulates trials (attempt-learning/pattern-receipt at close), and r17-offline/run has no caller. So the first step is open again: model reduction over the per-pattern counts the want path keeps, called by a click or its slower loop"),
    ("R18", "queued", "two steps: the run certificate compares each recorded quantity with its Lean value; then a click writes it"),
    ("R9", "queued; sized 2026-12-09; waits for R8, because one of its four properties is that F falls on average", "two steps; not on a click: the validation properties are computed from run records. Today nothing computes the four and no Lean states them"),
    ("R11", "queued", "two steps; not on a click: a shared budget is checked among agents"),
]
# Stages whose input population has been measured: {box: "n of N <what>"}. Empty until measured.
POPULATION = {}
# What the code bounds each stage's input to, read from the source (no click has run on the current path, so
# none of the processed numbers is a measured count). Source: kimi-population-report.md, 2026-12-08, three N counts
# re-run; R15's population is from the Giraffe run the outer selection reads (~/storage/giraffe/<run>/report.md).
BOUNDS = {
    "R15": "1 item chosen; Giraffe run 2026-12-08 06:20Z: 435 open items, 277 ready, 50 held",
    "R6": "up to 14 patterns per statement of 1614; cascades uncapped",
    "R2": "at close, the chosen rows only, of the mission's open rows",
    "R5": "0 test records read on a click; the store starts empty (the 321 old records were archived 2026-12-09)",
    "R12": "0 beliefs or counts changed by a click's result",
}
# (needs, needed, reason). Hand-written; see the module docstring.
EDGES = [
    (TOP, "R16", "a click's result has to come back as an observation, or nothing is closed"),
    (TOP, "R12", "the next choice has to differ because of the result"),
    (TOP, "R10", "it has to run without an operator"),
    (TOP, "R9", "the work has to be checked by someone other than its author"),
    (TOP, "R18", "the recorded quantities have to be the ones the Lean states"),
    (TOP, "R15", "a click works on one task handed down from a longer-running level"),
    ("R16", "R6", "there has to be a choice to enact"),
    ("R16", "S4", "construction and close look the chosen mission up by name"),
    ("R16", "S2", "what was enacted is recorded by the action's kind"),
    ("R12", "S3", "learning finds the patterns that were used through the action's pattern order"),
    ("R12", "S1", "learning counts the policy pursued and its outcome from the run record (Da Costa 2020 eq. 21; Friston 2017 on policy counts); a record that says no choice was made adds nothing"),
    ("R16", "S1", "the action and its close are taken under the chosen policy (Da Costa 2020 eq. 11); the close must read the choice that was made"),
    ("R3", "S1", "the state estimate after a choice is weighted by the posterior over policies (Da Costa 2020 eq. 12)"),
    ("R18", "S1", "a record that reports a computed quantity of the choice as absent is not faithful; S1 does not supply what makes R18 red"),
    ("R10", "S5", "unattended running must not repeat identical work, and must not be stopped by ordinary progress through a mission"),
    ("R16", "R2", "the result is read back through the observation"),
    ("R12", "R3", "what is learned enters through the belief update"),
    ("R12", "R17", "the model's structure is revised on the slower loop"),
    ("R12", "R8", "the slower loop reads the per-click trace"),
    ("R18", "R8", "the comparison is made on what the trace recorded"),
    ("R10", "R20", "unattended running needs the machine to notice its own faults"),
    ("R10", "R11", "several agents share one budget"),
    ("R6", "R5", "policies are compared by expected free energy"),
    ("R6", "R14", "precision over policies sets how sharply the comparison decides"),
    ("R14", "R8", "precision moves only through the observed free energy F of each cascade (Friston et al. 2017, eq. 2.7)"),
    ("R6", "cascade-scoring", "the policies compared are cascades, scored as cascades"),
    ("cascade-scoring", "S6", "two Lean items on the row describe the judge's candidates"),
    ("R6", "S6", "ten Lean items on the row describe the judge's list and posterior"),
    ("R5", "R4", "the score is over outcomes the forward model predicts"),
    ("R5", "R19", "risk is measured against the prior preferences"),
    ("R5", "R13", "the score is summed over the policy's steps"),
    ("R5", "R1", "the prediction starts from the current belief"),
    ("R5", "novelty", "the score's information term"),
    ("R1", "R3", "the belief is whatever the last update left"),
    ("R3", "R2", "the update is driven by the observation"),
    ("R3", "R7", "each observation channel is weighted by its precision"),
    ("R8", "R3", "free energy is computed from the belief and the observation"),
]


def status(rows):
    """{rid: (has Artifact Exists, read-by-selection word, open-item count)} from the checklist."""
    out = {}
    for row in rows:
        _, has, read = outline.margin(row, [0])
        todo = [t for t in row.get("todo") or [] if not t.startswith("add Hazel")]
        out[row["id"]] = (has, read, len(todo))
    return out


GRAPH_FILE = "wm-lean-supplement-graph.svg"   # the graph alone, written beside the page
GRAPH_DIR = [None]


def wrap_label(text, width=34):
    import textwrap
    return "\\n".join("\\n".join(textwrap.wrap(line, width)) or "" for line in text.split("\\n"))


def graph_svg(st, anchors):
    def node(rid):
        out = node0(rid)
        return re.sub(r'label="([^"]*)"', lambda m: f'label="{wrap_label(m.group(1))}"', out, count=1)

    def node0(rid):
        def green(d):
            return (d in EXTRA and EXTRA[d][1] == 0) or (d in st and st[d][0] and st[d][1] == "yes" and st[d][2] == 0 and d not in BUILD_OPEN)
        if rid == TOP:
            deps = {b for _, b, _ in EDGES}
            notgreen = sum(1 for d in deps if not green(d))
            fill = "#dff0d8" if notgreen == 0 and len(POPULATION) >= len(st) else "#fde8e8"
            waiting = sum(1 for d in deps if d in NEEDS_CLICK)
            return (f'"{rid}" [label="{TOP_LABEL}\\n{notgreen} of {len(deps)} boxes below not met\\n{waiting} boxes also need data from a click\\n'
                    f'input population measured at {len(POPULATION)} of {len(st)} stages", shape=box, style="filled,bold", fillcolor="{fill}", penwidth=2];')
        if rid in EXTRA:
            title, left, _ = EXTRA[rid]
            words = title.split(); mid = (len(words) + 1) // 2
            return (f'"{rid}" [label="{rid} {" ".join(words[:mid])}\\n{" ".join(words[mid:])}\\n{"settled" if left == 0 else f"about {left} readers to settle"}", shape=box, '
                    f'style="filled", fillcolor="{"#dff0d8" if left == 0 else "#fde8e8"}", href="#graph-notes"];')
        has, read, n = st[rid]
        title = wm_map.TITLE.get(rid, "")
        name = title if not rid.startswith("R") else f"{rid} {title}"
        if not has: fill, word = "#fde8e8", "no Artifact Exists"
        elif read == "yes": fill, word = "#dff0d8", "Lean matches; the click's choice reads it"
        elif read == "partly": fill, word = "#fcf3cf", "Lean matches; the choice reads part"
        else: fill, word = "#fcf3cf", "Lean matches; the choice does not read it"
        if rid in BUILD_OPEN and fill == "#dff0d8": fill, word = "#fcf3cf", word + "; part needing no click still open"
        if fill == "#dff0d8" and n: fill, word = "#fcf3cf", "Lean matches and the choice reads it; not yet met"
        if rid in NEEDS_CLICK: word += "\\nalso needs data from a click"
        style = "filled,dashed" if rid in wm_map.GREY else "filled"
        where = "" if rid not in wm_map.GREY else "\\nnot on a click"
        pop = (f"\\ninputs: {POPULATION[rid]}" if rid in POPULATION
               else f"\\nby code: {BOUNDS[rid]}" if rid in BOUNDS else "")
        return (f'"{rid}" [label="{name}\\n{word}\\n{n} open{where}{pop}", shape=box, style="{style}", '
                f'fillcolor="{fill}", href="#{anchors[rid]}"];')
    ids = [TOP] + sorted({b for _, b, _ in EDGES} | {a for a, _, _ in EDGES} - {TOP})
    dot = ['digraph g { rankdir=LR; nodesep=0.15; ranksep=0.6; bgcolor="transparent";',
           'node [fontname="Helvetica", fontsize=14, margin="0.12,0.08"]; edge [color="#555555", arrowsize=0.7];']
    dot += [node(i) for i in ids] + [f'"{a}" -> "{b}";' for a, b, _ in EDGES] + ["}"]
    svg = subprocess.run(["dot", "-Tsvg"], input="\n".join(dot), text=True, capture_output=True, check=True).stdout
    if GRAPH_DIR[0]:
        open(os.path.join(GRAPH_DIR[0], GRAPH_FILE), "w").write(svg.replace('xlink:href="#', 'xlink:href="wm-lean-supplement.html#'))
    svg = svg[svg.index("<svg"):]
    # natural size: the box scrolls sideways; shrinking to the column made the text unreadable at any zoom
    return svg


# The near-term plan: what has to be true before the first click is proposed (claude-11, 2026-12-12,
# after Joe: "I don't have clear visibility right now into what exactly the plan to finish this work
# comprises"). Each row: (step, state, who). Kept current with the record E-final-plop-before-next-click.
PRECLICK = [
    ("1. Finish the builds in progress",
     "the task choice's two learned outcome measures are on main; one test the change broke is being closed (claude-8); a choice made before two makeup changes is to be accepted after both (claude-32)",
     "claude-8, claude-32"),
    ("2. Sort out the tests that were already failing",
     "the largest step, and to be a fixed list (futon2 holes/labs/wm-contract/FROZEN-red-test-files-2026-12-12.md). Its first count, 36 failing files, came from a run of only 172 of futon2's 905 test files, and at least four known failing files were outside it; a single run of all 905 on main is under way (started 20:35Z) so that the list is complete before it is frozen. After that, files are struck off, never added. Progress (12-12, 21:15Z): 5 files green (q1 preparation runner, target policy field, class observation scoring, injury 41 repair, habit fold call); 3 reported unchanged because a removed belief update is involved, waiting for item R3 (token observation initialisation, scoring input receipts, token belief carry); 1 reported unchanged because a check on F before work is carried out may have been lost on 12-07 in a change marked unfinished, being investigated (certified zero history); 5 files all but one test done, the remaining test reported unchanged (declared preference scales: one mission's cascade is left out of the live field because a pattern it was interpreted against was repaired in futon3 since, so its interpretation must be re-run; resume capability contract: drives a selection made through the judge, removed 12-07, needs a ruling; full loop runtime: its recorded repair names a function deleted on 12-07, needs a ruling; self-documenting stack replay: tests a selection route removed on 10-28, needs a ruling; reading family decision: a guard against a foreign history pin may have gone with a retired route, being asked; that file also had a real defect, fixed: a forged action crashed the decision gate instead of being refused); 1 file with its other parts fixed and its checks of the measured likelihood A left failing: A is still computed but nothing in the live choice calls it since 10-15, so it is owed (observation labels); the rest in progress. Each is either a test written before a later deliberate change (restate it, citing the change) or a fault in the code (fix it). The fixes made since 12-10 are listed in the R14 row of the plan below. Not done by running everything: one file at a time, and only the files that load changed code are rerun",
     "eight Codex seats from 12-12 20:48Z, one file each (Joe: use Codex for this step); claude-11 reviews and merges"),
    ("3. A seat for the click's author and reviewer",
     "the click's author and reviewer seats run on a plan that lapsed on 12-05, so a click could not author. The same seat assesses ticket readiness. To be recast onto a working seat and tested with one job",
     "claude-11 decides; claude-32 changes the casting"),
    ("4. Reassess the tickets",
     "the readiness record could never mark a ticket ready (fixed 12-12); the 35 live tickets need one reassessment pass, about 25 minutes of seat time, after step 3",
     "claude-32"),
    ("5. Rehearse the first two clicks on copies",
     "with the makeup migration first, as on 12-10; then the run facts are exported and every Lean check (Q1 to Q12) is run on them. Anything that fails goes back to step 1",
     "claude-11 with claude-32"),
    ("6. Propose the click",
     "only when 1 to 5 hold, with the evidence for each",
     "claude-11 to Joe"),
]


def preclick_block():
    rows = "".join(f"<tr><td>{html.escape(a)}</td><td>{html.escape(b)}</td><td>{html.escape(c)}</td></tr>" for a, b, c in PRECLICK)
    return ('<section id="preclick"><h2>Before the first click</h2>'
            "<p>The steps that remain before a click is proposed, in order. The plan further down lists every requirement of the "
            "machine; this list is only what stands between now and the first click.</p>"
            f"<table><tr><th>step</th><th>state</th><th>who</th></tr>{rows}</table></section>")


def graph_block(st, anchors):
    def name(i):
        if i == TOP: return TOP_LABEL
        if i in EXTRA: return f"{i}. {html.escape(EXTRA[i][0])}"
        return f'<a href="#{anchors[i]}">{html.escape(i if i.startswith("R") else wm_map.TITLE.get(i, i))}</a>'
    rows = "".join(f"<tr><td>{name(a)}</td><td>{name(b)}</td><td>{html.escape(r)}</td></tr>" for a, b, r in EDGES)
    missing = sorted(set(st) - {x for e in EDGES for x in e[:2]})
    def met(d):
        return (d in EXTRA and EXTRA[d][1] == 0) or (d in st and st[d][0] and st[d][1] == "yes" and st[d][2] == 0 and d not in BUILD_OPEN)
    boxes = {x for e in EDGES for x in e[:2]} - {TOP}
    unmet = {d for d in boxes if not met(d)}
    planned = [b for _, items in PLAN for b, _, _ in items]
    if set(planned) != unmet or len(planned) != len(set(planned)):
        sys.exit(f"PLAN does not list exactly the unmet boxes: missing {sorted(unmet - set(planned))}, "
                 f"extra {sorted(set(planned) - unmet)}")
    plan_rows = "".join(
        f"<tr><th colspan=3>{html.escape(stage)}</th></tr>"
        + "".join(f"<tr><td>{name(b)}</td><td>{html.escape(state)}</td><td>{html.escape(missing)}</td></tr>"
                  for b, state, missing in items)
        for stage, items in PLAN)
    return (
        '<section id="graph"><h2>The plan</h2>'
        f"<p><strong>Goal: {TOP_LABEL.lower()}.</strong> {html.escape(TOP_TEXT)}</p>"
        f"<p>{html.escape(PLAN_METHOD)}</p>"
        f"<p>{len(unmet)} of {len(boxes)} boxes are not met. Each is listed once below, in the order it will be built; "
        "the graph under the list shows the same boxes. A box is met (green) only when its Lean matches code a click reaches, "
        "the click's choice reads the result, and the box has no open item.</p>"
        f"<table><tr><th>box</th><th>state</th><th>what is missing</th></tr>{plan_rows}</table>"
        "<h3>The boxes and what needs what</h3>"
        "<p>An arrow from A to B says A needs B; each box links to its section. Green: met. Yellow: the Lean matches but the box is not met. "
        "Red: no Lean statement matches code a click reaches. Dashed: not part of a click. "
        "<a href=\"" + GRAPH_FILE + "\">Open the graph alone</a>.</p>"
        f'<div class="graph">{graph_svg(st, anchors)}</div>'
        '<details><summary>Record of earlier shots (each box\'s history, kept for reference)</summary>'
        "<table><tr><th>shot</th><th>box</th><th>state</th><th>done when</th></tr>"
        + "".join(f"<tr><td>{n}</td><td>{b if b in EXTRA else name(b)}</td><td>{html.escape(state)}</td><td>{html.escape(done)}</td></tr>"
                  for n, (b, state, done) in enumerate(SHOTS, 1)) + "</table>"
        "<p><strong>Input population.</strong> A stage that runs on a token input is a facade; each stage must state how many inputs it processed "
        f"out of how many exist. Measured so far: {len(POPULATION)} of {len(st)} stages; the 'by code' lines in the boxes are bounds read from the source.</p></details>"
        '<details id="graph-notes"><summary>Why each arrow is there</summary>'
        "<p>Boxes S1 to S6 have no section: they are changes made to the click's choice on 2026-12-07 that no requirement states. Each is settled when:</p><ul>"
        + "".join(f"<li><strong>{k}. {html.escape(v[0])}</strong> (about {v[1]} readers): {html.escape(v[2])}</li>" for k, v in EXTRA.items()) + "</ul>"
        f"<table><tr><th>needs</th><th>needed</th><th>because</th></tr>{rows}</table>"
        + (f"<p>Rows with no arrow yet: {', '.join(missing)}.</p>" if missing else "")
        + "</details></section>")


SHORT = os.path.expanduser("~/code/futon3/library/cascade-live/twenty-by-three.md")
OWN_WORDS = {"R1", "R2"}  # the two written by the paper's author; the rest are compressions of the long form
# Where the short and long forms differ in what they say, beyond length. Written by hand from reading both.
DIFF = {
    "R1": "The short form is about choosing work from a track record (how likely things are to finish, how likely a way of working is to work). The long form is about keeping a compact map of hypotheses instead of the raw conversation. Different IF, different THEN.",
    "R2": "The short form starts from not perceiving the world directly. The long form starts from making observations comparable across steps as a typed vector. The typed vector is not in the short form.",
    "R3": "Same claim. The long form also fixes the rule (mean moved by rate x precision x error; variance with a sensor floor); the short form keeps only 'keep the uncertainty'.",
    "R4": "Same claim.",
    "R5": "Same claim. The long form lists six terms; the short form names none.",
    "R6": "The short form chooses among cascades built from recruited patterns; the long form chooses among single pattern ids.",
    "R7": "Same claim. The long form adds becoming stricter when outcomes are volatile.",
    "R8": "Same claim. The long form fixes the formula and keeps F apart from G; the short form does neither.",
    "R9": "Same claim. The long form says how (tags fixed at the record's birth that the maker cannot forge).",
    "R10": "Same claim.",
    "R11": "Same claim. The long form separates a hard limit on the shared total from a soft penalty for predicted exhaustion; the short form has one check.",
    "R12": "Both are about keeping self-consistency apart from witnessed outcomes. The row's title is 'The slower loop'; neither form says what the slower loop does.",
    "R13": "The short form asks for a stated horizon only. The long form also asks for a slow loop over a fast one, which is the subject of R15 and R12, and its conclusion cites R15.",
    "R14": "The long form samples in proportion to exp(-G/tau) with tau tied to pressure signals. The short form asks only for a stated setting. The click takes the strict minimum of G, so neither describes it.",
    "R15": "Same claim.",
    "R16": "Same claim.",
    "R17": "Same claim. The long form names the method and its threshold.",
    "R18": "No long form exists; the catalogue paragraph is shown in its place.",
    "R19": "No long form exists; the catalogue paragraph is shown in its place. The short form adds that the operator's focus sets the preferences.",
    "R20": "Same claim. Unresolved: the library files R20 as tripwires, and an earlier ruling has R20 as the final run certificate.",
}


def short_forms():
    """{R-id: {code, title, lines, wm}} from twenty-by-three.md."""
    t = open(SHORT).read(); out = {}
    for m in re.finditer(r"^### (\w+)\. (.+?) \((R\d+)[^)]*\)\n(.*?)(?=^##)", t, re.M | re.S):
        code, title, rid, body = m.groups()
        lines = [(k, " ".join(v.split()).rstrip(",")) for k, v in
                 re.findall(r"^- (IF|HOWEVER|THEN|BECAUSE),? (.*?)(?=\n- |\n\n)", body, re.M | re.S)]
        wm = re.search(r"War Machine: (.*?)(?=\s+FUTON:)", body, re.S)
        out[rid] = {"code": code, "title": title, "lines": lines, "wm": " ".join(wm.group(1).split()) if wm else None}
    return out


def short_block(rid, sf, dropped):
    s = sf.get(rid)
    if not s: return ""
    if len(s["lines"]) != 4: sys.exit(f"short form for {rid} has {len(s['lines'])} of 4 lines")
    lines = [f"@title {s['code']}. {s['title']}"] + [f"+ {k}: {v}" for k, v in s["lines"]]
    whose = "as its author wrote it" if rid in OWN_WORDS else "a compression of the long form, not yet corrected by the author"
    wm = s["wm"] if s["wm"] and not outline.PRIVATE.search(s["wm"]) else None
    if s["wm"] and not wm: dropped[0] += 1
    return (f'<div class="src">Short form ({whose}): <code>futon3/library/cascade-live/twenty-by-three.md</code></div>'
            f'<pre>{html.escape(chr(10).join(lines))}</pre>'
            + (f'<p class="wm"><em>In the War Machine:</em> {html.escape(wm)}</p>' if wm else "")
            + (f'<p class="diff"><em>Short against long:</em> {html.escape(DIFF[rid])}</p>' if rid in DIFF else ""))


def pattern_aside(d, dropped, rid=None, sf=None):
    short = short_block(rid, sf or {}, dropped)
    if not d and not short: return ""
    if not d: return f'<aside class="pattern">{short}</aside>'
    lines = []
    if d.get("id"): lines.append(f"@flexiarg {d['id']}")
    if d.get("title"): lines.append(f"@title {d['title']}")
    if d.get("conclusion"): lines += ["", f"! conclusion: {d['conclusion']}"]
    for name in ["context"] + outline.PARTS:
        if d.get(name): lines += ["", f"+ {name}:", f"  {d[name]}"]
    keep = [l for l in lines if not outline.PRIVATE.search(l)]
    dropped[0] += len(lines) - len(keep)
    src = d["file"] if d.get("id") else f"{d['file']} (catalogue paragraph; no pattern file names this row)"
    return (f'<aside class="pattern">{short}<details{"" if short else " open"}><summary class="src">Long form: '
            f'<code>{html.escape(src)}</code></summary><pre>{html.escape(chr(10).join(keep))}</pre></details></aside>')


CSS = """<style>
body{max-width:none;width:56%;margin:2rem 0 4rem 4%;padding:0}
aside.pattern{float:right;clear:right;width:62%;margin-right:-68%;margin-top:-2.6rem;font-size:.8rem;line-height:1.35;
 border-left:3px solid #a00;padding-left:.7rem;background:#fffdf5}
aside.pattern pre{white-space:pre-wrap;background:none;border:0;padding:0;margin:.3rem 0;font-size:.78rem;
 font-family:Consolas,"DejaVu Sans Mono",monospace;overflow:visible}
aside.pattern p{margin:.35rem 0}aside.pattern p.diff{border-top:1px dotted #a00;padding-top:.3rem}
aside.pattern details{margin-top:.4rem}
aside.pattern .src{font-family:Helvetica,Arial,sans-serif;color:#555}
#graph{width:170%}#graph .graph{overflow-x:auto;border:1px solid #ccc;padding:.5rem;background:#fff}
#graph table{font-size:.85rem}
@media (max-width:800px){body{width:92%}#graph{width:100%}
 aside.pattern{float:none;width:auto;margin:1rem 0}}
</style>"""


SPEC_FRAGMENT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "holes", "labs", "wm-contract",
                             "spec-turn-section.html")


def spec_block():
    """The Lean specification of one turn (claude-15, 2026-12-13): a hand-written fragment, placed first on the page."""
    return open(SPEC_FRAGMENT).read() if os.path.exists(SPEC_FRAGMENT) else ""


SPEC_ROWS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "holes", "labs", "wm-contract",
                         "spec-by-row.json")
GREEN_CSS = """<style>
aside.clj{float:right;clear:right;width:62%;margin-right:-68%;margin-top:.6rem;font-size:.8rem;line-height:1.35;
 background:#dff0d8;border:1px solid #3c763d;border-radius:.3rem;padding:.4rem .7rem;font-family:Helvetica,Arial,sans-serif}
aside.clj p{margin:.3rem 0}aside.clj ul{margin:.3rem 0;padding-left:1.1rem}
div.spec2{border-left:4px solid #3c763d;background:#f7fbf5;padding:.4rem .8rem;margin:1rem 0;font-size:.92rem}
div.spec2 table{font-size:.86rem;margin:.4rem 0}div.spec2 p{margin:.4rem 0}
p.legend2{border:1px solid #3c763d;background:#f7fbf5;padding:.4rem .7rem;font-size:.92rem}
@media (max-width:800px){aside.clj{float:none;width:auto;margin:1rem 0}}
</style>"""


def spec_rows():
    """What the 2026-12-13 specification, and Clojure of the same form, hold for each row. Kept by hand in spec-by-row.json."""
    return json.load(open(SPEC_ROWS)) if os.path.exists(SPEC_ROWS) else {"rows": {}}


def spec_row_blocks(rid, data):
    """(green sidebar, block for the section body) for one row; either may be empty."""
    r = data["rows"].get(rid)
    if not r: return "", ""
    e = html.escape
    side = ""
    if r.get("clojure"):
        items = "".join(f"<li><code>{e(f)}</code>, <code>{e(fn)}</code>: {e(says)}</li>" for f, fn, says in r["clojure"])
        side = (f'<aside class="clj"><p><b>Clojure of the same form</b></p><ul>{items}</ul>'
                f'<p>{e(r.get("clojure_scope", ""))}</p>'
                f'<p>Read against the Lean on {e(data["read"])}, by claude-15. Form only: nothing was run.</p></aside>')
    body = [f'<div class="spec2"><p><b>In the specification of {e(data["read"])}</b> '
            f'(mathlib4 <code>{e(data["branch"])}</code>, <code>{e(data["tip"])}</code>, <code>DarkTower/AIF/</code>)</p>']
    if r.get("lean"):
        body.append("<table><tr><th>Lean name</th><th>module</th><th>what it states</th></tr>" +
                    "".join(f"<tr><td><code>{e(n)}</code></td><td><code>{e(m)}</code></td><td>{e(w)}</td></tr>"
                            for n, m, w in r["lean"]) + "</table>")
    if r.get("note"): body.append(f"<p>{e(r['note'])}</p>")
    if not r.get("clojure"):
        body.append(f"<p>Clojure of the same form: {e(r.get('clojure_status', 'not yet read against the specification'))}.</p>")
    body.append("</div>")
    return side, "".join(body)


LEGEND = ('<p class="legend2">Since 2026-12-13 the abstract model is stated in Lean as a specification written from the '
          'literature (<a href="wm-aif-specification.html">overview, sources and what is not stated</a>). In each section '
          'below, a block with a green rule says what that specification holds for the row. A green block in the margin '
          'marks Clojure that was read and has the same form as the Lean; where there is none, the block in the section '
          'says whether the code was read. The rest of each section predates the specification. To get and build the Lean, '
          'see <a href="wm-lean-quickstart.html">the quickstart</a>; the per-row blocks were written on 2026-12-13 and do '
          'not yet mention what was added on 2026-12-14 (three levels, the record of a run, the check).</p>')


def strip_earlier(text):
    """Remove what an earlier run of this script added, so a second run on the same file replaces it.

    Found 2026-12-12: the script was being run on the published page, not on pandoc's fresh output.
    Each run put a new plan above the table of contents and under the older ones, so the page held
    74 plans (11 MB) with the oldest at the top, and 74 margin notes beside each section."""
    for pat in (r'<style id="wm-variables-style">.*?</style>\n?',
                r'<section id="wm-variables".*?</section>\n?',
                r'<p class="wm-var-back">.*?</p>',
                r'<section id="spec">.*?</section>\n?',
                r'<section id="(?:wm-lifecycle|changes-since-pin|open-items-section|closing-the-loop)">.*?</section>\n?',
                r'<style id="wm-supplement-layout">.*?</style>',
                r'<section id="preclick">.*?</section>', r'<section id="graph">.*?</details></section>',
                r'<aside class="pattern">.*?</aside>', r'<aside class="clj">.*?</aside>',
                r'<div class="spec2">.*?</div>', r'<p class="legend2">.*?</p>'):
        text = re.sub(pat, "", text, flags=re.S)
    return text.replace(CSS, "").replace(GREEN_CSS, "")


# Editorial names, scope descriptions and R-row cross-references only. The
# manifest owns which families exist and all obligation states.
FIRST_BUILD_LABELS = {
    'F-model': ('The model and its choices',
        'A, learned B, C, D, E, belief, decomposed G, F, posterior, action mass and temperature',
        ('R1', 'R3', 'R4', 'R5', 'R6', 'R8', 'R14', 'R19')),
    'F-kinds': ('What each run observes',
        'typed kinds; point, spread and absent vectors; per-kind precision; joint completion and stop station',
        ('R2', 'R7')),
    'F-trial': ('What persists through time',
        'stopping, smoothing, learned transitions, trial lifecycle, carry and idempotent consumption',
        ('R12', 'R13', 'R17')),
    'F-stack': ('How levels are coupled',
        'descent, ascent, linked versus outside kinds, lower carry and the checked join between levels',
        ('R15',)),
    'F-roster': ('Which patterns may become actions',
        'finite roster, corpus pin, retrieval and gating receipts, fitted slots and selected/enacted identity',
        ('R6',)),
    'F-record': ('How a result proves what happened',
        'faithful records, schemas, rational checks, tolerances, digests and no invented defaults',
        ('R9', 'R18', 'R20')),
    'F-operation': ('How the machine runs safely',
        'atomic handoff, inspectable incidents, bounded copies, bytes and latency, migration and the Agency adapter boundary',
        ('R10', 'R11', 'R16')),
}


# Keep the earlier build commentary separate from current manifest states.
FIRST_BUILD_EARLIER_NOTES = {
    'F-model': 'Task-level Clojure computes several quantities, but not yet as one current contract.',
    'F-kinds': "Lean and record checks are frozen; today's task observation remains a flat ending class.",
    'F-trial': 'Trials and receipts exist, but their learned-B, stop and smoothing evidence is not yet aligned.',
    'F-stack': 'Blocked for live use until the lower level produces a pinned stopped state estimate.',
    'F-roster': 'Retrieval and fitting machinery exists across futon3 and the donkey agent; the canonical receipt is not built.',
    'F-record': 'Run records and checks exist; the complete producer-to-certified-record path is not yet witnessed.',
    'F-operation': 'Hard-won handoff practices are reusable; the aligned runtime and its measurements are not yet built.',
}


CONTRACT = Path(sup.ROOT) / 'holes/labs/wm-contract'
SOURCE_BLOB = 'https://github.com/tothedarktowercame/futon2/blob'


class Source:
    """Cite line numbers in the exact input when it is committed; scratch inputs stay local."""

    def __init__(self, path, revision, *, optional=False, repo=sup.ROOT, blob=SOURCE_BLOB):
        self.path = Path(path).resolve()
        try:
            self.content = self.path.read_bytes()
            self.text = self.content.decode("utf-8")
        except FileNotFoundError:
            if not optional:
                raise
            self.missing = True
            self.content = b''
            self.text = ''
        else:
            self.missing = False
        self.lines = self.text.splitlines()
        self.url = self.path.as_uri()
        if revision and self.path.is_relative_to(Path(repo)):
            relative = self.path.relative_to(repo).as_posix()
            result = subprocess.run(['git', '-C', repo, 'show', f'{revision}:{relative}'],
                                    text=True, capture_output=True)
            if result.returncode == 0 and result.stdout == self.text:
                self.url = f'{blob}/{revision}/{relative}'

    def line(self, pattern, start=1):
        return next((n for n, line in enumerate(self.lines[start-1:], start)
                     if re.search(pattern, line)), None)

    def link(self, line, label=None):
        href = self.url + (f'#L{line}' if line else '')
        label = label or self.path.name + (f':{line}' if line else '')
        return f'<a href="{html.escape(href, quote=True)}">{html.escape(label)}</a>'


def gap(text, source):
    return f'<span class="source-gap">Gap: {html.escape(text)}. {source}</span>'


def read_edn(source):
    if source.missing:
        return {}
    # Use the project's existing EDN reader; JSON is only a display projection.
    code = "(require '[clojure.edn :as edn] '[cheshire.core :as j]) " \
           "(print (j/generate-string (edn/read-string (slurp *in*))))"
    return json.loads(subprocess.run(['bb', '-e', code], input=source.text, text=True,
                                     capture_output=True, check=True).stdout)


def obligation_rows(manifest):
    return manifest.get('obligations') or []


def obligation_line(source, obligation):
    return source.line(r':obligation/id\s+:' + re.escape(obligation) + r'(?=[\s}])')


def state_counts(rows):
    counts = Counter(r.get('state') or 'state not stated' for r in rows)
    return ', '.join(f'{n} {name}' for name, n in sorted(counts.items()))


def first_build_block(anchors, manifest, source):
    families = manifest.get('families') or []
    rows = []
    for family in families:
        fid = html.escape(family)
        title, scope, ids = FIRST_BUILD_LABELS.get(family, (family, 'Scope not stated on this page.', ()))
        records = [r for r in obligation_rows(manifest) if r.get('family') == family]
        states = {r.get('state') for r in records}
        css = ('discharged' if states == {'discharged'} else 'blocked' if 'missing' in states
               else 'reuse' if records else 'specified')
        counts = html.escape(state_counts(records)) if records else gap('no obligations listed', source.link(None))
        refs = ', '.join(f'<a href="#{html.escape(anchors[i])}">{html.escape(i)}</a>' for i in ids)
        # Keep every obligation inspectable, notably residuals with no current producer.
        evidence = ''.join(f'<li>{source.link(obligation_line(source, r["obligation/id"]), r["obligation/id"])} '
                           f'— {html.escape(r.get("state") or "state not stated")}</li>' for r in records)
        earlier = FIRST_BUILD_EARLIER_NOTES.get(family)
        note = (f'<details><summary>Earlier build note (not current state)</summary><p>{html.escape(earlier)}</p></details>'
                if earlier else '')
        rows.append(f'<tr class="f-{css}"><th><code>{fid}</code><br>{html.escape(title)}</th>'
                    f'<td>{counts}</td><td>{html.escape(scope)}</td><td>{refs}</td>'
                    f'<td><details><summary>Manifest obligations ({len(records)})</summary>'
                    f'<ul>{evidence}</ul></details>{note}</td></tr>')
    manifest_ref = source.link(source.line(r':families\s'), 'aligned-build manifest')
    header = 'The first Clojure build, in seven parts' if len(families) == 7 else 'The first Clojure build'
    return (
        f'<section id="first-build-f"><h2>{header}</h2>'
        '<p><b>The first build is ready only when every required part is accounted for; strong results in one part '
        'cannot hide an unbuilt part elsewhere.</b> These colours report Clojure build evidence, not Lean completeness. '
        f'States and residuals come from the {manifest_ref}; they are not a live greenlight.</p>'
        '<table><tr><th>part</th><th>build state</th><th>what it preserves</th><th>page rows</th><th>evidence now</th></tr>'
        f'{"".join(rows)}</table>'
        + ('' if families else f'<p>{gap("no family list", manifest_ref)}</p>') +
        '<p>The denominator and residual rules are defined in <code>aligned-clojure-build-codex23.md</code>, '
        'design v3. A later certificate must report each family separately and name every reduction or residual; '
        'aggregate green is not enough.</p></section>')


def layered_adoption(lock, manifest_source, manifest, lean_sha):
    table_start = lock.line(r'^## What is locked$')
    table_end = lock.line(r'^## ', table_start + 1) if table_start else None
    contracts = {}
    if table_start:
        for n in range(table_start, (table_end or len(lock.lines)+1)):
            cells = lock.lines[n-1].strip('|').split('|')
            if len(cells) == 3 and re.match(r'^A[0-3]\b', cells[0].strip()):
                contracts[cells[0].strip().split()[0]] = (n, *(c.strip() for c in cells[:2]))
    signoff = lock.line(r'^## Status .*at mathlib4 `[a-f0-9]+`')
    locked = lock.line(r'^mathlib4, branch .*revision')
    live = lock.line(r'live count \d+ of \d+ everywhere')
    count = re.search(r'(\d+ of \d+)', lock.lines[live-1]).group(1) if live else None
    at_stamp = signoff and any(lean_sha.startswith(x) for x in re.findall(r'`([a-f0-9]+)`', lock.lines[signoff-1]))
    lean = (f'Locked statements {lock.link(locked)}; sign-off at stamped Lean {lock.link(signoff)}'
            if at_stamp and locked else gap('no lock/sign-off matched to the stamped Lean revision', lock.link(signoff or locked)))
    manifest_ref = manifest_source.link(manifest_source.line(r':families\s'), 'manifest families')
    profile_line = manifest_source.line(r'^\s*:model/concrete-three-layer-profile(?:\s|$)')
    profile_ref = manifest_source.link(profile_line, 'three-layer profile source')
    measured = (f'{count} pinned exports (typed records, shared count) {lock.link(live)}' if count else
                gap('no live export count stated', lock.link(signoff)))
    families = manifest.get('families') or []
    family_rows = [r for r in obligation_rows(manifest) if r.get('family') in families]
    family_status = (f'{html.escape(state_counts(family_rows))}, aggregate for the WM first build '
                     f'({manifest_ref}; <a href="#first-build-f">by family</a>)' if family_rows else
                     gap('no family obligation states', manifest_ref))
    blocks = ['<section id="layered-adoption"><h2>Layered adoption</h2>']
    if all(key in contracts for key in ('A0', 'A1', 'A2', 'A3')):
        refs = [lock.link(contracts[key][0], key) for key in ('A0', 'A1', 'A2', 'A3')]
        blocks.append(f'<p>The specification starts with one active-inference trial ({refs[0]}). '
                      f'Nesting ({refs[1]}) and construction ({refs[2]}) are optional additions. '
                      f'The War Machine profile ({refs[3]}) is the application, not the core trial.</p>')
    blocks.extend(['<h3>Core specification and adoption levels</h3>',
                   '<table><tr><th>Adoption level</th><th>Contract</th><th>Lean</th><th>Clojure</th><th>Live evidence</th></tr>'])
    for key in ('A0', 'A1', 'A2', 'A3'):
        if key not in contracts:
            blocks.append(f'<tr><th>{key}</th><td colspan="4">{gap("lock table row not stated", lock.link(table_start))}</td></tr>')
            continue
        n, label, contract = contracts[key]
        clj = family_status if key == 'A3' else gap('no build status keyed to this adoption level', manifest_ref)
        live_status = measured if key == 'A3' else gap('no separate live count for this adoption level', lock.link(live))
        blocks.append(f'<tr><th>{html.escape(label)} {lock.link(n)}</th><td>{html.escape(contract)}</td>'
                      f'<td>{lean}</td><td>{clj}</td><td>{live_status}</td></tr>')
    blocks.extend(['</table>', '<h3>The War Machine’s three layers</h3>'])
    profile = manifest.get('model/concrete-three-layer-profile') or {}
    order = profile.get('order') or []
    if not order:
        return ''.join(blocks) + f'<p>{gap("three-layer profile or order not stated", profile_ref)}</p></section>'
    order_ref = manifest_source.link(manifest_source.line(r'^\s*:order\s', (profile_line or 0)+1), 'layer order')
    blocks.append(f'<p>{" → ".join(map(html.escape, order))} ({order_ref}).</p>')
    if standing := profile.get('standing'):
        blocks.append('<p>Manifest standing for the whole profile: <code>' + html.escape(standing) + '</code> '
                      + manifest_source.link(manifest_source.line(r'^\s*:standing\s', (profile_line or 0)+1)) + '.</p>')
    else:
        blocks.append(f'<p>{gap("no profile-wide standing", profile_ref)}</p>')
    layers = {layer.get('layer'): layer for layer in profile.get('layers') or []}
    blocks.append('<table><tr><th>Layer</th><th>Policy object</th><th>Producer</th><th>Lean</th><th>Clojure</th><th>Live evidence</th></tr>')
    for name in order:
        layer = layers.get(name, {})
        at = manifest_source.line(r':layer\s+:' + re.escape(name) + r'(?=[\s}])', (profile_line or 0)+1)
        ref = manifest_source.link(at or profile_line)
        obj = layer.get('policy-object')
        producers = []
        for key in ('producer', 'structural-producer', 'trial-producer', 'effect-gate'):
            if value := layer.get(key):
                line = manifest_source.line(r'^\s*:' + key + r'\s+' + re.escape(value) + r'(?=[\s}]|$)', at or 1)
                producers.append(f'{key}: <code>{html.escape(value)}</code> {manifest_source.link(line or at)}')
        policy = f'<code>{html.escape(obj)}</code> {ref}' if obj else gap('policy object not stated', ref)
        producer = '<br>'.join(producers) if producers else gap('producer not stated', ref)
        layer_rows = [r for r in family_rows if r.get('layer') == name]
        clj = (html.escape(state_counts(layer_rows)) + ' ' + manifest_ref if layer_rows else
               gap('no obligation states assigned to this layer', manifest_ref))
        a3_ref = lock.link(contracts['A3'][0]) if 'A3' in contracts else lock.link(table_start)
        layer_lean = f'A3 profile lock only {a3_ref}; ' if at_stamp and 'A3' in contracts else ''
        blocks.append(f'<tr><th>{html.escape(name)} {ref}</th><td>{policy}</td><td>{producer}</td>'
                      f'<td>{layer_lean}{gap("no separate Lean status", ref)}</td><td>{clj}</td>'
                      f'<td>{gap("no separate live count for this layer", lock.link(live))}</td></tr>')
    return ''.join(blocks) + '</table></section>'


def lifecycle_block(lock, notes):
    # The sources place these in the lifecycle's lower/upper model or check a
    # seam, but do not identify those roles with the three WM producer layers.
    items = [
        ('The click as a belief about a claim',
         'A residual’s claim is hidden state; a reading updates the belief through the instrument likelihood.', 1),
        ('Attempt versus operator return',
         'An attempt probes for a reading. A return is not a probe and ends without waiting for an answer.', 2),
        ('Upper selection and leak',
         'The lifecycle upper level selects a residual. Its predicted claim share descends with leak to the lower prior, '
         'whose holds marginal is pulled toward one half.', 6),
        ('The operator’s answer as an outside kind',
         'A later answer to an outstanding request updates the published upper belief; it does not itself resolve the residual.', 7),
        ('Records within tolerance',
         'Supplied records agree at their seams within the declared tolerance; action certification is exact. '
         'This is not an enclosure against an ideal run.', 9),
    ]
    blocks = ['<section id="wm-lifecycle"><h2>WM implementation details: the lifecycle</h2>',
              f'<h3>Layer not stated ({len(items)})</h3>',
              '<p>The notes name lifecycle upper and lower roles, but do not assign these details to a named layer of '
              'the three-layer War Machine profile.</p><ul>']
    for title, text, rn in items:
        n = notes.line(rf'^## {rn}\. ')
        body = (html.escape(text) + ' ' + notes.link(n)) if n else gap('lifecycle source not stated', notes.link(None))
        if rn == 6:
            leak = lock.line(r'The lower breadcrumb is the published share pulled toward')
            body += ' ' + lock.link(leak, 'descent limit')
        blocks.append(f'<li><strong>{html.escape(title)}.</strong> {body}</li>')
    return ''.join(blocks) + '</ul></section>'


STATE_CLASSES = {
    "settled": "settled",
    "stated, not built": "stated",
    "being changed": "changing",
    "with Joe": "with-joe",
}


def change_status(item, lean_repo, lean_sha):
    """Return the badge and file list, taking missing files over a declared state."""
    files = []
    missing = False
    for path in item.get("lean", []):
        result = subprocess.run(
            ["git", "-C", lean_repo, "cat-file", "-e", f"{lean_sha}:{path}"],
            capture_output=True,
        )
        warning = ""
        if result.returncode:
            missing = True
            warning = f' — <strong>Lean file missing at {html.escape(lean_sha)}</strong>'
        files.append(f'<li><code>{html.escape(path)}</code>{warning}</li>')
    state = item.get("state")
    if state is None:
        label, kind = "state missing", "problem"
    elif state not in STATE_CLASSES:
        label, kind = f"invalid state: {state}", "problem"
    elif missing:
        label, kind = f"Lean file missing at {lean_sha}", "problem"
    else:
        label, kind = state, STATE_CLASSES[state]
    badge = f'<strong class="change-state change-{kind}">{html.escape(label)}</strong>'
    return badge, '<ul>' + ''.join(files) + '</ul>' if files else 'None listed'


RELEASE_NOTES_PIN = '96d6e91d78'


def lean_commit_date(lean_repo, revision):
    result = subprocess.run(
        ['git', '-C', lean_repo, 'log', '-1', '--format=%cs', revision, '--'],
        capture_output=True, text=True,
    )
    return result.stdout.strip() if result.returncode == 0 else ''


def changes_since_pin(lean_repo, lean_sha):
    start = lean_commit_date(lean_repo, RELEASE_NOTES_PIN)
    end = lean_commit_date(lean_repo, lean_sha) or 'an unknown end date'
    coverage = (f'These notes cover changes from {start} to {end}' if start else
                f'These notes cover changes through {end} (the start date is unknown)')
    contract = Path(sup.ROOT) / 'holes/labs/wm-contract'
    notes = Path(os.environ.get('WM_SUPPLEMENT_NOTES', contract / 'RELEASE-NOTES-wm-spec.md'))
    states = Path(os.environ.get('WM_SUPPLEMENT_STATES', contract / 'supplement-states.json'))
    ledger = json.loads(states.read_text())
    by_number = {item['release-note']: item for item in ledger['entries']}
    sections = re.split(r'^## (.+)\n', notes.read_text(), flags=re.M)
    blocks = [
        f'<section id="changes-since-pin"><h2>Changes since pin {RELEASE_NOTES_PIN}</h2>',
        f'<p>{html.escape(coverage)}; earlier history is not summarised here.</p>',
        '<p>The release notes describe the changes as recorded when written. The badges and state sources '
        'below come from the supplement state ledger. Listed Lean paths are checked at the stamped commit; '
        'their presence does not verify the claims in the notes.</p>',
    ]
    for title, body in zip(sections[1::2], sections[2::2]):
        match = re.match(r'(\d+)\. ', title)
        if not match:
            # The closing section is commentary, not a numbered release-note entry.
            blocks.append(markdown_fragment(f'### {title}\n{body}'))
            continue
        number = int(match[1])
        item = by_number.get(number, {})
        badge, files = change_status(item, lean_repo, lean_sha)
        source = item.get('source')
        provenance = f'<p>State source: {html.escape(source)}</p>' if source else ''
        blocks.extend([
            f'<article id="release-note-{number}"><h3>{html.escape(title)}</h3>',
            f'<p>{badge}</p>{markdown_fragment(body)}<p>Lean files:</p>{files}{provenance}</article>',
        ])
    blocks.append('</section>')
    open_items = ['<section id="open-items-section"><h2 id="open-items">Open items</h2><table><thead><tr><th>Item</th><th>State</th>'
                  '<th>Lean files</th><th>State source</th></tr></thead><tbody>']
    for item in ledger['open-items']:
        badge, files = change_status(item, lean_repo, lean_sha)
        open_items.append(f'<tr><td>{html.escape(item["title"])}</td><td>{badge}</td><td>{files}</td>'
                      f'<td>{html.escape(item.get("source", ""))}</td></tr>')
    open_items.append('</tbody></table></section>')
    return '\n'.join(blocks), '\n'.join(open_items)


RECEIPT_NAME = re.compile(r'^wm-hazel-holder-observation-(\d{8}-\d{6}|\d{4}-\d\d-\d\dT\d{6}Z)\.edn$')


def newest_holder_receipt(directory, lock, revision):
    """Choose the newest named receipt, not the newest one that happens to open."""
    relative = (CONTRACT / 'receipts').relative_to(sup.ROOT)
    tracked = subprocess.check_output(
        ['git', '-C', sup.ROOT, 'ls-tree', '-r', '--name-only', revision, '--', str(relative)], text=True)
    names = {Path(p).name.removesuffix('.sha256') for p in tracked.splitlines()}
    names.update(p.name.removesuffix('.sha256') for p in directory.glob('wm-hazel-holder-observation-*'))
    names.update(re.findall(r'`(wm-hazel-holder-observation-[^`]+\.edn)`', lock.text))
    candidates = [(re.sub(r'\D', '', m[1]), name) for name in names if (m := RECEIPT_NAME.fullmatch(name))]
    return Source(directory / max(candidates)[1], revision, optional=True) if candidates else None


def holder_receipt_block(receipt, script, crosswalk, manifest_source, lean_sha):
    producer = script.link(script.line(r'^record_check hazel-lean-crosswalk '), 'holder checks')
    if receipt is None or receipt.missing:
        expected = f' ({receipt.path.name})' if receipt else ''
        return f'<p>{gap("newest holder receipt is missing" + expected, producer)} No older receipt substituted.</p>'
    try:
        data = read_edn(receipt)
    except (subprocess.CalledProcessError, ValueError):
        return f'<p>{gap("newest holder receipt is unreadable", receipt.link(1))}</p>'
    if not isinstance(data, dict):
        return f'<p>{gap("newest holder receipt is not a record", receipt.link(1))}</p>'
    lean = data.get('authorities', {}).get('lean', {})
    checks = data.get('checker/results') or []
    standing, pin, observed = data.get('standing'), lean.get('revision'), lean.get('observed-head')
    when, scope = data.get('observed-at'), data.get('claim/scope')
    if (data.get('schema/id') != 'wm/hazel-holder-observation-v1' or
            not all((standing, pin, observed, when, scope, checks))):
        return f'<p>{gap("newest holder receipt lacks its standing, provenance or results", receipt.link(1))}</p>'
    passes = sum(row.get('status') == 'pass' for row in checks)
    latest = (f'<p>Newest holder receipt, {html.escape(when)} {receipt.link(receipt.line(r":observed-at"))}: '
              f'<strong>{html.escape(standing)}</strong> {receipt.link(receipt.line(r":standing"))}; '
              f'{passes}/{len(checks)} checks passed {receipt.link(receipt.line(r":checker/results"))}. '
              f'Lean pin <code>{html.escape(pin)}</code>; observed Lean HEAD <code>{html.escape(observed)}</code> '
              f'{receipt.link(receipt.line(r":authorities.*:lean"))}. '
              f'{html.escape(scope)} {receipt.link(receipt.line(r":claim/scope"))}</p>')
    inputs = data.get('inputs') or {}
    for key, source in (('crosswalk', crosswalk), ('manifest', manifest_source)):
        digest = None if source.missing else hashlib.sha256(source.content).hexdigest()
        if digest is None or digest != inputs.get(key, {}).get('sha256'):
            latest += f'<p>{gap(f"receipt does not cover the displayed {key} bytes", receipt.link(receipt.line(r":inputs")))}</p>'
    if pin != lean_sha or observed != lean_sha:
        latest += f'<p>{gap("receipt does not pin and observe the page’s stamped Lean revision", receipt.link(receipt.line(r":authorities.*:lean")))}</p>'
    return latest


def crosswalk_table(crosswalk, data):
    rows = []
    for entry in data.get('entries') or []:
        label = entry['id']
        line = crosswalk.line(r':id\s+:' + re.escape(label) + r'(?=[\s}]|$)')
        ref = crosswalk.link(line) if line else gap('crosswalk entry source line not found', crosswalk.link(None))
        preserves = html.escape(entry['preserves']) if entry.get('preserves') else gap('preservation not stated', ref)
        reductions = entry.get('reductions')
        limits = ('<ul>' + ''.join(f'<li>{html.escape(x)}</li>' for x in reductions) + '</ul>' if reductions
                  else 'None listed' if reductions == [] else gap('reductions not stated', ref))
        rows.append(f'<tr><th><code>{html.escape(label)}</code> {ref}</th><td>{preserves}</td><td>{limits}</td></tr>')
    if not rows:
        return f'<p>{gap("no crosswalk entries", crosswalk.link(1))}</p>'
    return ('<table><thead><tr><th>Crosswalk entry</th><th>Preserves</th><th>Reductions</th></tr></thead>'
            f'<tbody>{"".join(rows)}</tbody></table>')


def axolotl_coverage(mission):
    # The mission publishes the dated WM census; core and whole-futon2 counts
    # are different populations, not substitutes for an absent wm-kinds count.
    heading = mission.line(r'^## Goal and order \(Joe, \d{4}-\d{2}-\d{2}\)$')
    census = re.search(r'`futon2/src/futon2/aif/kinds`,\s+(\d+/\d+) at `([0-9a-f]{7,40})`', mission.text)
    if heading and census:
        date = re.search(r'\d{4}-\d{2}-\d{2}', mission.lines[heading-1])[0]
        line = mission.text.count('\n', 0, census.start(1)) + 1
        return (f'{mission.link(line, "dated wm-kinds census")}: {census[1]} definitions checked '
                f'({date}, Axolotl <code>{census[2]}</code>), not War Machine-wide contract coverage.')
    return gap('no dated War Machine coverage figure with a commit', mission.link(heading, 'Axolotl mission'))


def handoff_audit_status(index, registry):
    # Use the production scanner and registry reader, not a second definition of a site.
    index_ref = index.link(index.line(r'^\(defn audit'), 'handoff index')
    registry_ref = registry.link(registry.line(r'^\s*:sites\b'), 'registry')
    refs = f'{index_ref} and {registry_ref}'
    code = "(require '[futon2.aif.handoff-site-index :as h] '[cheshire.core :as j]) " \
           "(print (j/generate-string (h/audit \".\")))"
    if not (index.missing or registry.missing):
        result = subprocess.run(['bb', '-cp', 'src:resources', '-e', code], cwd=sup.ROOT,
                                text=True, capture_output=True)
        if result.returncode == 0:
            audit = json.loads(result.stdout)
            rows, declarations = audit['site-count'], audit['source-declared-count']
            counts = (f'{rows} {registry_ref} {"row" if rows == 1 else "rows"} and '
                      f'{declarations} source-declared internal {"site" if declarations == 1 else "sites"}')
            if audit['status'] == 'verified':
                return f'The {index_ref} audit passed: {counts}.'
            return f'The {index_ref} audit counted {counts}. {gap("handoff audit did not verify the index", index_ref)}'
    return gap('handoff audit or its inputs unavailable', refs)


def closing_the_loop(lock, manifest_source, manifest, revision, lean_sha):
    def repo_file(path):
        return Source(Path(sup.ROOT) / path, revision, optional=True)

    def contract_file(name):
        return Source(CONTRACT / name, revision, optional=True)

    crosswalk = Source(os.environ.get('WM_SUPPLEMENT_CROSSWALK', CONTRACT / 'hazel-lean-crosswalk-v2.edn'),
                       revision, optional=True)
    script = contract_file('check_aligned_build_state.sh')
    mirrors = contract_file('NOTE-build-mirrors-machine.md')
    design = contract_file('DESIGN-diagramprover-three-layer-integration-2026-12-16.md')
    limits = contract_file('ASSESSMENT-diagramprover-dpo-for-cascades-2026-12-16.md')
    plan = Source(Path(sup.ROOT) / 'holes/excursions/E-wm-causal-harness-and-adoption.md', revision)
    futon3c = Path(sup.ROOT).parent / 'futon3c'
    rev = subprocess.run(['git', '-C', str(futon3c), 'rev-parse', 'HEAD'], text=True, capture_output=True)

    def dp_file(path):
        return Source(futon3c / path, rev.stdout.strip() if rev.returncode == 0 else None,
                      optional=True, repo=futon3c, blob='https://github.com/tothedarktowercame/futon3c/blob')

    def cite(source, pattern, label):
        line = source.line(pattern)
        return source.link(line, label) if line else gap(f'source location not found for {label}', source.link(None))

    mission = dp_file('holes/missions/M-diagramprover.md')
    structural = dp_file('src/futon3c/diagramprover/wm_action_construction.clj')
    evaluator = dp_file('src/futon3c/diagramprover/causal/layered_health.clj')
    receipt = newest_holder_receipt(Path(os.environ.get('WM_SUPPLEMENT_RECEIPTS', CONTRACT / 'receipts')), lock, revision)
    why = ('an appendix that talks about Hazel & DiagramProver, since even though these aren\'t \'lean\', they will help ensure '
           '(1) that the Clojure build aligns with the Lean (2) that we are able to rigorously update the specification based on '
           'observational data gathered as the machine runs. So, in effect, together with the Clojure implementation, these '
           'layers close the loop.')
    live_line = lock.line(r'live count \d+ of \d+ everywhere')
    live_count = re.search(r'(\d+ of \d+)', lock.lines[live_line-1]).group(1) if live_line else None
    live_status = (f'{live_count} pinned exports supply typed records {lock.link(live_line)}' if live_count else
                   gap('no live typed-record count stated', lock.link(None)))
    lifecycle = [r for r in obligation_rows(manifest) if r.get('obligation/id', '').startswith('lifecycle/')]
    family_summary = '; '.join(f'{html.escape(family)}: {html.escape(state_counts(rows))} '
                               f'({manifest_source.link(obligation_line(manifest_source, rows[0]["obligation/id"]), "source")})'
                               for family in manifest.get('families', [])
                               if (rows := [r for r in obligation_rows(manifest) if r.get('family') == family]))
    plan_request = cite(plan, 'Joe: the outline is good; add an appendix', 'plan’s record of the request')
    mirror = cite(mirrors, r'^\| Specify \|', 'build/plan/deliver/learn note')
    design_ref = cite(design, r'^## What DiagramProver contributes', 'construction design')
    checks_ref = cite(script, r'^record_check aligned-manifest ', 'manifest checks')
    holder_ref = cite(script, r'^record_check hazel-engine-at-pin ', 'pinned holder checks')
    crosswalk_ref = cite(script, r'^record_check hazel-lean-crosswalk ', 'crosswalk check')
    owed_ref = cite(lock, r'Owed after the lock', 'work still owed')
    manifest_families = cite(manifest_source, r':families\s', 'manifest families')
    action_layer = next((row for row in manifest.get('model/concrete-three-layer-profile', {}).get('layers', [])
                         if row.get('layer') == 'action-construction'), {})
    producer = action_layer.get('structural-producer')
    consumer = Source(Path(sup.ROOT) / 'src/futon2/aif/wm/action_construction.clj', revision, optional=True)
    if producer == 'futon3c.diagramprover.wm-action-construction/produce':
        producer_pin = cite(manifest_source, r':structural-producer\s+' + re.escape(producer), 'manifest producer')
        action_text = (f'The manifest names <code>{html.escape(producer)}</code> as structural producer. It checks for one legal '
                       'rewrite per generated action unit and records the match and result digest. The Clojure action trial '
                       'checks the resulting receipt against its roster, and requires separate score inputs. '
                       'A structural receipt does not supply the G score, selection proof, enactment or observed effect. '
                       f'{producer_pin} {cite(structural, "^[(]defn produce", "structural producer")} '
                       f'{cite(consumer, "map[?] diagram-receipt", "Clojure receipt consumer")} '
                       f'{cite(limits, "^## What it cannot buy the WM", "DPO assessment")}')
    else:
        action_text = gap('no sourced account of the declared structural producer', manifest_families)
    eval_ref = cite(evaluator, r'^\(defn evaluate', 'layered evaluator')
    readback = plan.line(r'^- \*\*The harness on that click')
    figures = (re.search(r'(\d+ of \d+) variables known.*all (\d+) verdicts unverifiable; (\d+) earliest frontiers',
                         plan.lines[readback-1]) if readback else None)
    diagnostic_counts = (f'On the pinned legacy export, {figures[1]} variables were known, all {figures[2]} verdicts were '
                         f'unverifiable, and {figures[3]} earliest frontiers were reported. '
                         f'{plan.link(readback, "pinned-run read-back")}' if figures else
                         gap('pinned-run diagnostic counts not stated', plan.link(readback)))
    mission_ref = cite(mission, r'^DiagramProver works bottom-up', 'DiagramProver mission')
    learn_ref = cite(mirrors, r'^\| Learn \|', 'build note')
    routing_ref = cite(plan, r'\*\*Learning loop, by kind of frontier', 'proposed routing')
    discovery_ref = cite(plan, r'DP-d read-only discovery', 'discovery commissioned')
    diagnostics_design = contract_file('DESIGN-diagnostics-to-spec-change.md')
    floor_ref = cite(diagnostics_design, r'^- \*\*Floor:', 'floor in the diagnostic design')
    draft_ref = cite(diagnostics_design, r'^## Proposal$', 'draft diagnostic-to-specification process')
    axolotl = repo_file('holes/M-axolotl.md')
    axolotl_ref = cite(axolotl, r'^## What Axolotl is$', 'what Axolotl checks')
    alignment_ref = cite(diagnostics_design, r'^\*\*Aligned is not the same as correct', 'why this matters for the floor')
    handoff_audit = contract_file('HANDOFF-REPRESENTATION-AUDIT-2026-10-17.md')
    handoff_ref = cite(handoff_audit, r'^## Results$', 'handoff representation audit')
    handoffs = handoff_audit_status(repo_file('src/futon2/aif/handoff_site_index.clj'),
                                    repo_file('resources/wm/handoff-sites.edn'))
    precondition_ref = cite(plan, r'^### 79\. The DiagramProver harness', 'click precondition')
    gaps_ref = cite(plan, r'^\*\*Before clicks resume', 'owed work')
    parts = [
        '<h3>The loop</h3>',
        f'<blockquote><p>“{html.escape(why)}”</p><p>Joe, 2026-12-23; {plan_request}</p></blockquote>',
        '<p><strong>Lean specification → Clojure implementation → live runs → observations → specification update.</strong> '
        'This is the intended loop, not a claim of current live operation. Hazel relates the specification to the build plan and its evidence; '
        'DiagramProver checks structural construction and can diagnose recorded observations for people to review. '
        f'{mirror} {design_ref}</p>',
        '<h3>Hazel: does the Clojure build align with the Lean?</h3>',
        '<p>The holder script checks the manifest and witness map, Hazel room freshness and evaluation, the pinned crosswalk, '
        f'and the three-layer denominator before writing an observation. {checks_ref} {holder_ref}</p>',
        holder_receipt_block(receipt, script, crosswalk, manifest_source, lean_sha),
        crosswalk_table(crosswalk, read_edn(crosswalk)),
        f'<p><strong>Clojure obligation states by family:</strong> {family_summary or gap("no obligation states", manifest_source.link(1))}. '
        f'Lifecycle subset: {html.escape(state_counts(lifecycle)) if lifecycle else "none listed"}; '
        f'<a href="#first-build-f">individual obligations and residuals in the build table</a>. {manifest_families}</p>',
        '<p><strong>Hazel status.</strong> Built: typed accounting, crosswalk and holder checks. '
        'Owed: discharge the registered residuals with runtime evidence; a passing receipt does not certify a live producer. '
        f'{crosswalk_ref} {owed_ref}. Live: {live_status}.</p>',
        '<h3>Axolotl and handoff checks: does the Clojure do what it says?</h3>',
        f'<p>The {crosswalk.link(1, "Hazel crosswalk")} and {manifest_source.link(1, "manifest")} record alignment with Lean; '
        'aligned code can still misbehave because of an implementation error. '
        'Axolotl is being developed to prove that a Clojure definition agrees with its checked twin '
        'under Axolotl’s evaluator and satisfies its own <code>:pre</code>/<code>:post</code> conditions. '
        f'Handoffs already have a dedicated check. {handoffs} That distinction matters when tracing a failure: '
        f'an implementation error should not be blamed on the specification. {axolotl_ref} {handoff_ref} {alignment_ref}</p>',
        f'<p><strong>Axolotl status.</strong> Developing. {axolotl_coverage(axolotl)}</p>',
        '<h3>DiagramProver: updating the specification from observations</h3>',
        f'<p><strong>Action construction today.</strong> {action_text}</p>',
        '<p><strong>Diagnostics today.</strong> The layered evaluator and old-run adapter can report what was retained and where a check '
        f'first lacks evidence. {eval_ref} {diagnostic_counts} That is a diagnostic of missing evidence, not a successful check '
        'of a live aligned click.</p>',
        '<p>The mission describes bottom-up inquiry from evidence, and the build note describes people reading diagnostics. '
        'The plan proposes routing missing-fact findings to repair work and discussing machine findings with Joe. It also commissions '
        'discovery of whether any specification change cites such diagnostics. These are proposals and inquiry, not an exercised '
        f'update path. {mission_ref} {learn_ref} {routing_ref} {discovery_ref}</p>',
        '<p>Joe distinguishes the <strong>floor</strong> (trace an error or abstention to the relevant specification element '
        'and tell whether the fault is in the code or the specification) '
        'from the <strong>ceiling</strong> (find where the specification limits the machine even when a run conforms). '
        f'Both need diagnostics over run records that are not yet available. {floor_ref}</p>',
        f'<p>{gap("the path from run observations to a checked specification change is still a draft; nothing built or exercised", draft_ref)}</p>',
        '<p><strong>DiagramProver status.</strong> Built: structural construction receipts and a layered diagnostic over retained data. '
        'Owed: the aligned record on the live click path, a usable per-click diagnostic and the launch condition. '
        'Joe made the harness a precondition for resuming clicks. '
        f'{precondition_ref} {gaps_ref}. Live: {live_status}.</p>',
    ]
    body = '\n'.join(parts)
    gaps = body.count('class="source-gap"')
    return ('<section id="closing-the-loop"><h2>Appendix — Hazel and DiagramProver: closing the loop</h2>'
            + body + f'<p><strong>Appendix gaps shown: {gaps}.</strong></p></section>')


def markdown_fragment(text):
    return subprocess.run(['pandoc', '-f', 'markdown', '-t', 'html'],
                          input=text, text=True, check=True, capture_output=True).stdout


def main():
    page, lean_repo, lean_sha = sys.argv[1:]
    GRAPH_DIR[0] = os.path.dirname(os.path.abspath(page))
    text = strip_earlier(open(page).read())
    chk = json.load(open(sup.CHECK)); rows = chk["rows"]; fx = outline.flexiargs()
    anchors = {}
    for m in re.finditer(r'<h2[^>]*\bid="([^"]+)"', text):
        rid = m.group(1).split(".-")[0]
        for row in rows:
            if row["id"].lower() == rid: anchors[row["id"]] = m.group(1)
    lost = [r["id"] for r in rows if r["id"] not in anchors]
    if lost: sys.exit(f"no section heading found for {lost}")
    dropped = [0]; n = 0; sf = short_forms(); sr = spec_rows(); g = 0; b2 = 0
    for row in rows:
        d = fx.get(row["id"]) or outline.catalogue(row)
        aside = pattern_aside(d, dropped, row["id"], sf)
        side, body = spec_row_blocks(row["id"], sr)
        if not (aside or side or body): continue
        pat = re.compile(r'(<h2[^>]*\bid="' + re.escape(anchors[row["id"]]) + r'"[^>]*>.*?</h2>)', re.S)
        text, k = pat.subn(lambda m: m.group(1) + aside + side + body, text, count=1)
        n += k if aside else 0; g += 1 if side else 0; b2 += 1 if body else 0
    # Joe, 2026-12-13: remove the material in the page up to "Summary" (the specification overview, the
    # steps before the first click, the plan graph, the table of contents, the badge key). The overview
    # is published beside the page as wm-aif-specification.html.
    m1 = re.search(r'</header>', text); m2 = re.search(r'<h2[^>]*\bid="summary"[^>]*>.*?</h2>', text, re.S)
    if not (m1 and m2): sys.exit("no title block or no Summary heading to cut between")
    cascade = (
        '<section id="lean-pattern-cascade"><h2>The Lean model as a pattern cascade</h2>'
        '<p>This is the regenerated Lean-derived drawing. It shows the semantic quantities passed within one turn; '
        'the record, stopping, roster and certified-check layers constrain the evidence around those quantities rather '
        'than adding hidden wires. <a href="aif-cascade-squares.html#lean">Open the drawing and its source table</a>.</p>'
        '<iframe class="cascade-frame" src="aif-cascade-squares.html#lean" '
        'title="The Lean active-inference model as a pattern cascade"></iframe></section>')
    action_grain = (
        '<section id="wm-action-grain"><h2>War Machine ruling: the action grain</h2>'
        '<p><strong>This is a War Machine application decision, not active inference per se.</strong> '
        'The planning layer selects a fitted cascade. The action layer then selects one generated coherent unit: '
        'a singleton unit enacts one fitted pattern occurrence, a larger unit co-applies a coherent sub-cascade, '
        'and the empty unit is the no-op. Every member of the selected unit enacts together; other enabled units '
        'remain candidates rather than running automatically.</p>'
        '<p>Lean authority: <code>Construction.GeneratesUnits</code>, '
        '<code>Construction.IsUnitEnactmentOf</code>, and '
        '<code>WarMachine.ActiveInferenceProfile.actionEnacts</code>. This closes defproject shortfall O7. '
        'The Clojure action trial remains red until it constructs and records this roster, its AIF inputs, '
        'the selected unit, and the exact enacted member set.</p></section>')
    revision = subprocess.check_output(['git', '-C', sup.ROOT, 'rev-parse', 'HEAD'], text=True).strip()
    lock = Source(os.environ.get('WM_SUPPLEMENT_LOCK', CONTRACT / 'LOCK-A0-A3.md'), revision, optional=True)
    manifest_source = Source(os.environ.get('WM_SUPPLEMENT_MANIFEST', CONTRACT / 'aligned-build-manifest-v1.edn'), revision, optional=True)
    notes = Source(os.environ.get('WM_SUPPLEMENT_NOTES', CONTRACT / 'RELEASE-NOTES-wm-spec.md'), revision)
    manifest = read_edn(manifest_source)
    overview = layered_adoption(lock, manifest_source, manifest, lean_sha)
    build = first_build_block(anchors, manifest, manifest_source)
    history, open_items = changes_since_pin(lean_repo, lean_sha)
    accepted = re.search(r'<h2[^>]*\bid="accepted-model-decisions"[^>]*>.*?(?=<h2\b|</body>)', text, re.S)
    if not accepted:
        sys.exit('no Accepted model decisions section to move')
    current = text[m2.end():accepted.start()] + text[accepted.end():]
    current = current.replace('</body>', '\n'.join([lifecycle_block(lock, notes), history, accepted[0],
                                                      open_items, closing_the_loop(lock, manifest_source, manifest, revision, lean_sha),
                                                      '</body>']), 1)
    text = '\n'.join([text[:m1.end()], overview, cascade, action_grain, build,
                      text[m2.start():m2.end()] + LEGEND + current])
    text = re.sub(r'(<h2 id="status-by-row">.*?</h2>)',
                  r'\1<p>The R1–R20 rows were written against pin <code>96d6e91d78</code> '
                  r'and have not been re-read against the current Lean.</p>', text, count=1, flags=re.S)
    frame_css = ('<style id="wm-supplement-layout">#lean-pattern-cascade{position:relative;left:calc(-4vw + 1rem);'
                 'width:calc(100vw - 2rem);max-width:none}'
                 '.cascade-frame{display:block;width:100%;height:max(52rem, calc(100dvh - 2rem));'
                 'border:1px solid #bbb;background:#fff}'
                 '#first-build-f table{font-size:.84rem}#first-build-f tr.f-discharged{background:#dff0d8}'
                 '#first-build-f tr.f-specified{background:#e8f1fb}#first-build-f tr.f-reuse{background:#fcf3cf}'
                 '#first-build-f tr.f-blocked{background:#fde8e8}.f-key{display:inline-block;padding:.15rem .4rem;'
                 'margin-right:.35rem;border:1px solid #999;border-radius:.25rem}.f-key.f-discharged{background:#dff0d8}'
                 '.f-key.f-specified{background:#e8f1fb}.f-key.f-reuse{background:#fcf3cf}'
                 '.f-key.f-blocked{background:#fde8e8}'
                 '@media(max-width:700px){#lean-pattern-cascade{left:calc(-4vw + .5rem);width:calc(100vw - 1rem)}}'
                 '</style>')
    if variables.DATA.is_file():
        data = json.loads(variables.DATA.read_text(encoding="utf-8"))
        text = variables.supplement_section(text, anchors, data)
    text = text.replace("</head>", CSS + GREEN_CSS + frame_css + "</head>", 1)
    open(page, "w").write(text)
    overview = os.path.join(os.path.dirname(os.path.abspath(page)), "wm-aif-specification.html")
    frag = spec_block()
    if frag:
        open(overview, "w").write(
            '<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><title>The active inference model in Lean</title>'
            '<style>body{max-width:60rem;margin:2rem auto;padding:0 1rem;font-family:Georgia,serif;line-height:1.5;color:#222}'
            'h1,h2,h3{font-family:Helvetica,Arial,sans-serif}table{border-collapse:collapse;margin:1rem 0;font-size:.92rem}'
            'th,td{border:1px solid #bbb;padding:.3rem .6rem;text-align:left;vertical-align:top}th{background:#eee}'
            'code{font-size:.9em}blockquote{border-left:3px solid #bbb;margin-left:0;padding-left:1rem;color:#333}</style></head><body>'
            '<p><a href="wm-lean-supplement.html">The War Machine in Lean, against R1 to R20</a></p>' + frag + '</body></html>')
    print(f"patterns beside {n} of {len(rows)} sections; specification blocks in {b2}; green Clojure blocks beside {g}; "
          f"{dropped[0]} pattern lines left out for names; rendered layered adoption first and history last")


if __name__ == "__main__":
    main()
