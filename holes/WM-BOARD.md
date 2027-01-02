# War Machine board: what has to happen, and how much is left

Kept by claude-67. Updated at each hourly check and whenever a row changes. Last update:
15:33 UTC 2027-01-02. The plan is `WM-BUILD-PLAN.md`; this page is only the count and the
order. Joe, 2026-12-31: "help me maintain visibility of what all needs to happen to make
this thing come together and be usable fairly quickly, like today, because we need to start
running experiments"; "something like a budget ... time budget or lines of code budget or a
functions to be implemented list", so that we neither leave out what must be built nor
polish what need not be.

## 1. Today: the first usable click

**Changed 15:05 UTC (Joe): a click works its chosen mission end to end.** "Why not just
select it and work it end to end if we're capable of doing that?" The mission is chosen
once; the click then keeps working that mission (type, attempt, judge, and again) until it
is delivered, returned to the operator, stopped, or the run's planned length is reached.
Layer 1 is not run again inside a click. The Lean's whole click did one move per click;
that reduction was mine. Lean unit: queue entry 17, first on codex-33. The paragraph and
table below describe the pieces; "the second click" paragraph is now part of the first.

**What it is.** One click, run by a script in its own JVM (the shared JVM is not reloaded),
on the live field: layer 1 chooses a mission and records why; on a fresh mission the click
makes the first move (one seat fits a pattern to the mission text with cited passages, a
second seat judges it); the typed hole and its breadcrumb are saved under `~/storage`; the
records and the step-by-step page are written. Nothing is written into a mission file.

| Step | Stands at | Whose |
|---|---|---|
| Layer 1 run, record and check on the live field | Built and merged (209 candidates; reads each mission's own evidence) | claude-77 |
| Open missions naming no benefit are candidates | Built and merged today | claude-78 |
| First move: catalogue reader, eligibility, judged write | Built and merged (C1 to C3) | claude-78 |
| Two seats asked, answers joined into one verdict | Built and merged; exercised twice with real seats on a real mission | claude-79 |
| Saved state read and written on disk | Built and merged; five clicks in separate JVMs came out | claude-79 |
| Layer 1 step-by-step page | Built and merged (layer 1 only) | claude-79 |
| The entry that joins these into one click (A11): one move, then a run of moves | Built and merged (P-A11-1, P-A11-2). Rehearsed twice on the live field, writing to scratch only | claude-79 |
| A click works its mission to an ending (entry 17) | Lean verified (V-LEAN-70). Fit first, then type, then attempt (6c2) verified (V-LEAN-76, V-LEAN-77); Clojure on main since `3d2846c02`. Rehearsed once on the live field, writing to scratch only (rehearsal 3) | claude-78, claude-79 |
| Stopping after a failed fill (29 B) | Lean verified (V-LEAN-72); Clojure on main (`bd742ae13`) | claude-78 |
| The click follows the plan | Verified in Lean, as reported: the plan's pieces, one move of the click by the plan, the whole click following the plan with the ending "returned to the operator" (V-LEAN-100), the record over the allowed plans only. Clojure: waiting for how a return is saved and read by layer 1 (P-L1-28b, being written). Speed: three entries 18 to 25 s, four 70 to 115 s | claude-77, claude-78 |
| A real fill by a seat (exercise, not a click) | Done once on `M-run-produces-its-own-brief`, named by hand, scratch state: judged passed, 93,957 tokens, branch not merged | claude-79 |
| **The plan chooses a split (5c)** | **Verified in Lean, as reported: forecast, several facts, refusal reason, repairs, quoted conditions as facts, item 56, the split's saved history (V-LEAN-105), what a split may cite with its parent, forecast and saved drafts (V-LEAN-108). Being written: the two split moves and the example to delivery (P-L23-31e; its first commit, the repair of the missing parent, is in and not yet verified). To write, all after it: a split into lemmas (item 59); the offer of a split after "not done"; item 57; a place for "I see no division" and "I did not write one"** | claude-77 |
| "Not done" from a worker carries its reason and lowers the belief (entry 6, first unit) | Lean verified (V-LEAN-103); Clojure not written | claude-77, claude-79 |
| Layer 1's belief that a mission can be worked unattended | Lean complete and verified (V-LEAN-107). Being written in one packet (P-L1-30): the operator's answer; a click ending at its length with nothing counts against the mission; a moved mission file. Then the skim, moved up (item 62) | claude-77 |
| First live click | Needs Joe's word | Joe |

**Found in rehearsal (16:15 UTC).** Layer 1 chose `M-aif-policy-conditioned-eig` both times.
Its typing was refused five times out of five by two judges, four times because the
statement left out things the mission still owes: the one starting hole stands for the
whole mission, and no single statement covers it. No work was attempted; the run ended at
its planned length. A live click today would do the same. The Lean's answer is the split
into parts, which no click can choose yet, so 5c is now the unit the first useful click
waits for. Also found: after a failed fill a mission can be chosen again for no move,
click after click; layer 1's feasibility unit, which reads a saved failed fill, moves to
straight after entry 13.

**Found since (17:17 UTC).** (1) A split needs a list of what the mission owes. Ruled,
provisional: a seat quotes the mission's completion conditions from its file, a second seat
judges the list, and the quoted conditions are the facts divided among the parts; the
pattern for a split comes from futon3 `library/blueprints`. The first packet must count how
many live missions yield two or more quotable conditions. (2) By codex-41's calculation the
split wins after one "too narrow" refusal (0.73 of the mass) only if the proposal is judged
as one thing at chance 1/2; counted as three independent verdicts it loses. That value is
provisional and decides the outcome. (3) In the fill exercise the worker changed the
click's own code on its branch, and the saved state says "delivered" while the work is
unmerged. Ruled: the record says "delivered on branch X, not merged"; the commit is not
taken to main. (4) Stated limit, open: a split of a mission that has failed three fills can
leave a part no click will try (item 38).

**Found since (18:20 UTC), as reported by the coordinators.** (1) Count on the live field
(D-L23-10): of the 116 missions the choice can pick, 109 still owe two or more quotable
completion conditions, 3 one, 4 none. To be recounted under the rule that starts from the
unticked boxes. (2) None of the ten blueprint patterns fits the top mission from its file
alone; ruled that a fit for a split may also cite the row's saved record. Not yet tried by
a seat. (3) Rehearsal 3 reached real work on `M-aif-policy-conditioned-eig` without a
split: the worker answered "not done" with a reason, at 107,377 tokens, and the next choice
was the same attempt again. (4) A mission can be reported delivered on an assumption never
filled (V-LEAN-82); the repair is with codex-40 (P-L23-26b, due 20:21 UTC), and the needs
rule is held until then.

**Found since (19:21 UTC), as reported by claude-77.** (1) Recount under the box rule:
109 / 3 / 4, unchanged; a judge read 17 of the 116. (2) None of the ten blueprint patterns
fits the top mission even when the row's saved record may be cited: most of them check a
division already drafted. The first split there uses a newly written pattern, and the ten
are given to the drafting seat and the judge as reading (ruled). (3) The top mission's
judged list has 12 conditions. (4) A mission with several conditions could be reported
delivered with one not done, when a pattern covers only some and the judge says
"adequate". Ruled: the list decides, and the row stays open and is offered a split.
(5) The needs repair is verified (V-LEAN-91); the needs rule is released.

**Found since (20:23 UTC), as reported by claude-77 and claude-79.** (1) After the list
rule (item 56) the plan could still choose a typing that can only be refused, spending a
move and a judge call. Ruled: the plan counts such a typing as refused, and the row may be
offered a split at once. (2) A live click that writes a pattern would put a file into
futon3/library; that waits for Joe's word, asked with the first live click. (3) The seat
drafting a split may answer "I see no division"; ruled that it is read as "none fits",
with its words saved and returned. The Lean has no place for it yet.

**Found since (21:25 UTC), as reported by claude-78 and claude-79.** (1) With the list rule,
a mission that starts from its list has one hole owing the whole list (12 to 15 conditions
on the top mission), and no single pattern gives them all; until a click can split, such a
mission ends each click with no work attempted. So no list is supplied in rehearsals until
the split as a move is merged, and the first live click waits for both. (2) 7 of the 116
selectable missions state fewer than two conditions and cannot be split by dividing a list.
Provisional: returned to the operator with the reason. Open: whether the Lean's split can
make lemmas (new intermediate statements) from a single condition, as Joe described splits;
asked of claude-77, read-only.

**Found since (22:26 UTC), as reported by claude-77.** (1) The Lean's split cannot yet make
a lemma and the step that uses it from a single condition (D-L23-12). Ruled yes: the last
part may have the parent's goal if it needs an earlier part; one Lean unit. (2) With the
present numbers one failed click takes a mission from chance 2/3 to 2/11, and layer 1 then
never chooses it again until the operator answers; a click that returned before attempting
any work counts the same. Put to Joe. (3) A click that used its four moves wrote no
return, so a mission whose fits are always refused could be chosen for ever; ruled that
such an ending counts as a failing reading.

**Found since (23:27 UTC), as reported by claude-77.** On the live field, read once without
a click: with empty saves the winner is alone (`M-aif-policy-conditioned-eig`, 0.96 against
2.01 for not choosing). After one failure of that mission two others tie at 1.447, and
layer 1 chooses neither, click after click: 220 missions fall into 10 classes. Ruled: no
arbitrary choice; the skim (reading what is on the box) moves up to straight after the
operator's answer. Until it is built, a second unattended click can stop at this tie.

**Found since (00:29 UTC 2027-01-01), as reported by claude-77 and claude-79.** (1) The two split moves with an example
worked to delivery are written and landed (P-L23-31e), being verified (V-LEAN-109, due 02:14 UTC). (2) The skim as first
ruled would not break the live tie: two equal missions give two equal skims, and a two-step score makes the skim lose.
Ruled (item 64): the skim's score is the score of the choice expected after it; one question, judged by a second seat;
between equal skims the mission higher in Giraffe's order is read first, recorded as the reason; a tie that order does
not separate is reported; readings are counted in the record and the briefing. By claude-77's calculation the skim then
wins on the first click too (0.823 against 0.962), so the leader is read before it is worked. (3) A run of several clicks
ends after the first click that saved nothing (claude-79 item 29, a rule of the launcher, outside the Lean).

**Found since (01:30 UTC 2027-01-01), as reported by claude-77.** (1) The two split moves with the example worked to
delivery are accepted and released to the Clojure side (P-L23-31e; V-LEAN-109 failed one fault, a draft handed in with
review notes could never pass its review; repaired at `6eb3288f90`, V-LEAN-111). (2) Verified (V-LEAN-110): a moved
mission file, a click ending at its length, the operator's answer. (3) Ruled since the last check: item 65 (a skim's
"yes" after a failure also counts once on the failed row, answered against the saved failure reason) and item 66 (an
accepted split counts as a row typed; a length ending that leaves something new is not counted, at most once in a
row). By claude-77's count the split example needs seven moves to reach a first attempt, so two clicks at length 4.

**Found since (02:31 UTC 2027-01-01), as reported by the coordinators.** (1) The split as a move of the click is on futon2
main in Clojure (`e143264a0`, claude-78's C50 to C52 with claude-79's P-A9-36); nothing is wired or reloaded. (2) Lean
verified: the operator's answer reaches a mission however its click ended (V-LEAN-112); a copied pattern is refused, a
pattern's writer may not judge its fit, and one place for "I see no division" and "I did not write one" (V-LEAN-113).
(3) Ruled: a judged list lost when a click saves nothing is left as it is, counted in the record and the briefing
(claude-79 item 30).

**Joe's rulings of 03:04 and 03:20 UTC 2027-01-01 (recorded 03:38 UTC; his words are in `~/storage/c67/QUEUE.md`).** (1) The
Clojure build is completed against the specification before any live click; no live click is asked for now. (2) The
Lean is built first: he greenlit eleven Lean items (lemma split; a part found false; parts that need each other; the
search inside a click and its fuel; three units after a failed fill; learning costs; learning C; a result per pattern
used; his verdict on a briefing; naming a benefit; the skim). Continuing by my reading: the item 63 repair, unreachable
plan states (claude-78 item 16), and the units in flight. (3) Clojure packets and all futon2 test JVMs are paused until
that Lean is verified; branches left: `c77-l1-33`, `c77-g1`, `c78-c56`, `c79-a9-40`; futon2 main does not move.
(4) No new Lean unit for a newly found edge case; such cases go under FINDINGS WAITING in claude-77's record.
(5) Axolotl is re-aimed at the engine's own active inference functions (none is checked today; CORE-2 in
`~/storage/c71/AXL-PLAN.md` section 10a). (6) A read-only audit (`~/storage/codex-38/D-AIF-ALIGN-1/REPORT.md`) classes the
54 units written since 30 December as 19 inference operations, 12 modelling choices and 23 rules outside active
inference; three places where a rule decides the act are named there and put to Joe.
Rehearsal 4 (real seats, scratch) was stopped in its second move: the first real list of conditions did not settle,
seven fits were accepted, and the planner's next choice took 16 min 49 s with a 565 MB record.

**Lean list, state at 04:40 UTC 2027-01-01 (claude-77's LEAN PLAN, 04:36 UTC; none of Joe's eleven is verified yet).**
Written, being verified: the briefing verdict and a result per pattern used (P-OV-1); learning C, first unit (P-CL-1);
learning costs, first unit (P-LC-1); unreachable plan states (P-L23-42; measured 5,271 states, 45 reachable on the
seven-fit case); the skim, first unit (P-SK-1); length endings (P-L1-32). Being written: after a failed fill with the
item 63 repair (P-E6-1); the forecast for parts that need each other (P-DF-1); item 57 completed (P-L23-41); naming a
benefit (P-NB-1, queued). Verified: the split offered after "not done" (V-LEAN-114). Waiting for a file: the lemma
split, a part found false, the rest of 5b, 5d's first unit (ruled, item 72), the skim's second and third units.
Held for Joe: joining learned C to any choice (item 73: after one counted failure a failed mission scores 1.474
against 2.101 for stopping, so the machine would work hopeless missions). Also since the last check: the A0 ant runs
on the current engine and shows 17 variables in a checked episode (futon2a `f2c0c74`); none of the 15 engine functions
it reaches is checked by Axolotl yet; a scaling study (`~/storage/codex-3/D-SCALE-1/REPORT.md`) finds the engine's time
in certified logarithms and exponentials, 5.9 checked ant moves a second on one core.

**Lean list at 05:43 UTC 2027-01-01 (claude-77's record; verifications not rerun by me).** Of Joe's eleven: one is verified whole (9, the operator's verdict on a briefing, `20dd32b07b`). Five have a first unit verified and more to write: 3 (a part that needs another, `b4bb92173c`), 6 (learning costs, `7377b91e33`), 7 (learning C, `512008faf0`; joining it to a choice is held for Joe, item 73), 10 (naming a benefit, `42dcac8f87`), 11 (the skim, `e6f26da1cd`; second unit being written). Four are being written, verified or repaired: 1 (lemma split, P-L23-43), 4 (5d first unit, P-PS-1), 5 (after a failed fill, P-E6-1 written, V-LEAN-124 running), 8 (a result per pattern used, failed verification, repair P-OV-1b). One is not started: 2 (a part found false). Also verified: P-L1-32 (`944b9ed128`) and unreachable plan states (`0a3837426e`). Clojure stays paused; no futon2 test JVM is running. Rulings of 05:43 UTC in QUEUE.md: c77 items 75 to 79, c78 item 17, c79 items 32 and 33. A live click still refuses at layer 1.

**Lean list at 06:44 UTC 2027-01-01 (claude-77's record; verifications not rerun by me).** Of Joe's eleven: two are verified whole (9, the operator's verdict on a briefing; 8, a result per pattern used, V-LEAN-126). Seven are verified in part with more to write: 1 (lemma split, first part `ab4f55b037`), 3 (parts that need each other), 5 (two units of the rules after a failed fill, V-LEAN-124; the outcome rule is to write), 6 (learning costs), 7 (learning C: Joe agreed guarded and learned outcomes at about 06:15 UTC; that unit is verified at `60a6e825d0`, V-LEAN-129; joining it to a choice follows the costs), 10 (naming a benefit), 11 (the skim). One has its first unit being written: 4 (search inside a click, P-PS-1). One is not started: 2 (a part found false). Counted units outside the split line: 8 to write, 2 being written. Finding from the guarded unit: with a failure guarded, 4 passes anywhere bring back the retry of a row that failed once, 137 for two failures, 308 for any number; ruled (items 81, 82) that a measured wait is counted as "no result" so both sides are learned. Clojure stays paused; no futon2 test JVM is running. A live click still refuses at layer 1.

**07:45 UTC 2027-01-01, the eleven Lean items.** Verified whole: 8 and 9. In part: 1 (the lemma split is fully written; its first two commits are verified, the last two are with V-LEAN-132; P-L23-43c is still to write and now also carries a repair if a lemma cannot itself be split), 3, 5, 6, 7, 10, 11 (the skim's saved reading failed V-LEAN-131 on two small behaviours; repair P-SK-2b is out). First unit being written: 2 (P-PF-1, codex-41) and 4 (P-PS-1, codex-25). None unstarted. Found by Axolotl and listed for the engine packet after the pause: the run check reads its tolerance, log allowance and n from the record it checks, so a producer can widen it; ruled 07:02, 07:12, 07:23 (the checker brings its own). Clojure and futon2 test JVMs remain paused. Load about 19 of 32. A live click still refuses at layer 1.

**08:47 UTC 2027-01-01, the eleven Lean items.** Verified whole: 8 and 9. In part: 1 (the end of the lemma split failed V-LEAN-132 on one behaviour, a lemma cannot be split again; repair and the one-condition case are P-L23-43c, out), 3 (rest of 5b out, P-L23-45), 5, 6 (joining unit out, P-LC-2), 7, 10, 11 (two small repairs; the last unit P-SK-3 is out). First unit written and in verification: 2 (`9f48f80857`, V-LEAN-134). First unit being written: 4 (P-PS-1). Blueprint count for the one-lemma limit (D-BP-1, 107 blueprints): median 10 lemmas over a blueprint's life, 73 split a lemma again; the setting stays 1 until Joe answers. Clojure and futon2 test JVMs remain paused. Load about 23 of 32. A live click still refuses at layer 1.

**09:48 UTC 2027-01-01, the eleven Lean items (claude-77's record, read, not rerun).** Verified whole: 8 and 9. In part: 1 (repair P-L23-43c out, due 12:08), 3 (P-L23-45's first two commits in verification, V-LEAN-137), 4 (first unit, the plan search with fuel, PASSED V-LEAN-136 at `1c9aa18853`; second unit waits for the plan files), 5, 6 (P-LC-2 out), 7, 10, 11 (P-SK-2b PASSED V-LEAN-135; the last unit P-SK-3 is in at `27417f110c` and `9fcaa93554`, in verification, V-LEAN-138). Nothing verified yet: 2 (first unit FAILED V-LEAN-134b on what its write does; repair P-PF-1b out, due 12:57). No new item needs a ruling in any of the three records. Load about 15 of 32; no futon2 test JVM. A live click still refuses at layer 1.

**10:49 UTC 2027-01-01, the eleven Lean items (claude-77's record, read, not rerun).** Verified whole: 8 and 9. In part: all nine others. This hour: 2 (first unit PASSED as repaired, V-LEAN-139, `959ba01e15`; second unit P-PF-2 out), 4 (the comparison PASSED, V-LEAN-141, `872f588bb0`; retyping P-RT-1 out; joining to write), 3 and 11 (each FAILED on one behaviour with the rest passed; repairs P-L23-45b and P-SK-3b out), 1 (repair in, in verification, V-LEAN-140), 6 (first commit in verification, V-LEAN-142). Ruled: c77 item 88 and c79 item 35, both as the coordinators suggested, no new Lean unit. Load about 15 of 32; no futon2 test JVM. A live click still refuses at layer 1.

**11:50 UTC 2027-01-01, the eleven Lean items (claude-77's record, read, not rerun).** Verified whole: 1 (lemma split, V-LEAN-140), 8, 9, 11 (the skim, V-LEAN-145, `f80f00d402`). In part: 2 (second unit P-PF-2 out), 3 (repair passed, V-LEAN-143; whole when two patches land with P-PF-2), 4 (retyping repair in verification, V-LEAN-147; joining unit to write), 5 (outcome rule to write, last and alone), 6 (V-LEAN-146 running; P-LC-2b out), 7 (last unit P-CL-3 out), 10 (last unit P-NB-2 out). Ruled: c77 items 89, 90, 91, all into 5d's joining unit; on 89 the repeated fit request comes off the menu first and an order over the score is the fallback. Load about 14 of 32; no futon2 test JVM. A live click still refuses at layer 1.

**12:51 UTC 2027-01-01, the eleven Lean items (claude-77's record, read, not rerun).** Verified whole: 1, 6 (learned costs, V-LEAN-149, `10cdf1a1fb`), 8, 9, 11. In part, each with its last unit out and none left unwritten: 2 (P-PF-2, with 3's two patches), 3, 4 (P-5D-3; retyping rule passed, V-LEAN-147), 5 (P-E6-2, lands last), 7 (P-CL-3), 10 (P-NB-2). Ruled: c79 item 36 (a), no invented cost level where nothing was measured; claude-77 asked what the Lean's own save writes. Load about 15 of 32; no futon2 test JVM. A live click still refuses at layer 1.

**13:55 UTC 2027-01-01, the eleven Lean items (claude-77's record, read, not rerun).** Verified whole: 1, 6, 8, 9, 11. In part: 2 and 3 (main units PASSED 13:24, V-LEAN-150 and V-LEAN-151; whole when the small repair P-PF-2b passes, due 17:23), 4 (P-5D-3 out, due 20:52), 5 (P-E6-2 written as patches, lands last), 7 (P-CL-3 out), 10 (correction P-NB-2b out, due 18:52; item 93 ruled 13:49). Item 6's small addition (the saved cost level changes nothing, item 92) is in verification, V-LEAN-152. Ruled this hour: c77 item 93, c79 item 37, c78 item 18. Load about 16 of 32; no futon2 test JVM. A live click still refuses at layer 1.

**14:57 UTC 2027-01-01.** Of the eleven Lean items: 5 verified whole (1, 6, 8, 9, 11), with item 6's two additions verified (V-LEAN-152, V-LEAN-153). In part: 2 and 3 (repair P-PF-2b written; its first verifier was cut off with no verdict, second due 17:34), 4 (P-5D-3, due 20:52), 5 (P-E6-2, lands last), 7 (P-CL-3, first commit in), 10 (P-NB-2b, due 18:52). Joe at 14:26 released the Clojure of the engine only (`generic/src`) and the ant adapter; the layers and the frame still wait for their Lean. Engine packets out: log reuse within a trial (P-EN-1), bounds in `action.clj` (P-EN-3); nothing merged. Ruled 14:57: a part's feasibility reading and a built part keep their cost level; an unmeasured one is not saved and the click ends as unmeasured. Six checked ants run on a 15 x 15 board at /wip/ants/board (futon2a `39bec5c`), about 8 s per round until the log reuse lands. A live click still refuses at layer 1.

**15:58 UTC 2027-01-01.** Lean list: 1, 6, 8, 9, 11 verified whole; 2 and 3 have their repair verified as a patch and being landed (P-PF-2b); 7 landed, being verified (V-LEAN-155); 4, 5 and 10 wait to land in that order after it. Nothing left to write that is not out. Engine (pause lifted for it at 14:26): logarithm reuse and the action.clj input checks are merged (futon2 `14c3dd1613`); the checker's own tolerance is in review (first half) and ruled (items 96, 97) for the rest. Layers and frame Clojure still wait for their Lean: claude-78 about 18 packets and 4 for the split click, claude-79 14 and 1. Ants: six workers on a 15x15 board at /wip/ants/board, decisions in parallel, about 0.8 s a round; a run started by the viewer is being written. A live click still refuses at layer 1.

**16:59 UTC 2027-01-01.** Joe 16:25: ants parked; 16:35: the layers' and the frame's Clojure is
released on verified Lean, in house style `axolotl-exact-v1` (plan 4g). Lean verified whole: 1, 2,
3, 6, 8, 9, 11 of the eleven; left 4, 5, 7, 10 (item 7 has one confirmed fault, repair P-CL-3b and
recheck V-LEAN-155b due 19:15). Engine on main: `be02beffd1`; next P-EN-2b-1, 2b-2, 2b-3, then P-EN-4.
Style count by `bb scripts/wm_house_style.clj`: 702 violations, 559 of them in `authored/`, 12 in
the engine, 131 in layers and frame (70 of those in files that go with the old code). The move:
133 of 195 files are not reached by a click and go in one step; 62 stay. Clojure packets out:
P-L1-34, P-L1-35, C58, C65, P-A9-40b, P-A9-48. Left to write: claude-78 about 19 and 4 for the
split click; claude-79 16 and 1 for splitting, 2 move commits. Nothing is merged from the layers
yet. A live click still refuses at layer 1.

**17:59 UTC 2027-01-01.** Joe 17:05: b (learned transitions) and ζ (likelihood precision) are to
be built into the engine, and the two-level ant (A1: foraging above ground, nest below) pressed on
with. Lean verified whole is unchanged: 1, 2, 3, 6, 8, 9, 11; left 4, 5, 7, 10. Item 7's repairs
(P-CL-3b, 3c, 3d with the guard on "no result", item 98) are due 23:12. b and ζ: both discoveries
in; two Lean units allowed 17:47 (the check for b in a new file; ζ's hand-over between trials), new
files only, behind items 4, 5, 7, 10; engine builds after P-EN-2b-3. Neither can be switched on in
the three layers today, because their tables have impossible entries. First layer merges are on
main: P-L1-35 (first commit), P-L1-36, P-A9-48. The move stands at 132 files (carry.clj stays).
A1 ant (futon2a): world `77fc8eb` and models `367d176` in; the stopped lower run is with codex-3.
House style point 2 follows Joe's 17:37 ruling (Long range, "narrow"). A live click still refuses
at layer 1.

**19:00 UTC 2027-01-01.** Lean verified whole unchanged: 1, 2, 3, 6, 8, 9, 11; left 4, 5, 7, 10.
Item 7: first repair landed 18:13 (`6396ecd618`), two more due 23:12, then one verification. Item
10: both conditions hold by theorem (18:11); one repair due 22:01, then one check and the landing.
Item 4: joining unit with codex-96, due 20:52. Item 5 lands last. b and ζ: three Lean commits in
since 18:03, none verified. Layer and frame Clojure merged to main since 18:00: P-L1-34, P-L1-35
(with 35b), P-A9-40 with C56, C74 (the Lean-checked cases of five staying files). Engine main:
`7ef85d8cb` (P-EN-2b-1); 2b-2 is out. A1 ant (futon2a): five pieces in and one whole round passing
every check at `1237dc9`, but in 163.7 s because counts were carried unrounded; the rounded,
checked carry (ANT-A1-7) is queued on codex-3. Joe 18:20: no float path now; the verified exact
version first. A live click still refuses at layer 1.

**20:01 UTC 2027-01-01.** Lean: still seven of the eleven verified whole (1, 2, 3, 6, 8, 9, 11);
nothing new verified this hour. Item 7's repairs (P-CL-3c, 3d) are with codex-43; item 10's last
repair is in and its check V-LEAN-157 is out; item 4's joining unit is in verification (V-LEAN-160);
item 5 lands last. Engine: the checker's own allowances (P-EN-2b-2b) failed review on one point
(a step whose precision error is exactly zero records no certificate); repair P-EN-2b-2c is out,
and the merge is allowed at +14% for a plan step and 2.7 times for a carried ant move (item 104,
ruled 19:44 on Joe's word that speed comes after the verified version). Layers and frame on main
this hour: C63 and C59 (click receipt and revision checks), P-A9-56 (a report or commit handed in
twice is refused), P-A15-5 (the briefing says what came of each pattern used). Two-level ant
(futon2a, not the War Machine): world, models, lower run, both messages, round, checked carry,
independent check, state information, feed and the route `/a1/rounds` are in; the page is being
written; b and zeta wait for the engine. A live click still refuses at layer 1; nothing is wired.

**21:03 UTC 2027-01-01.** Lean: still seven of the eleven verified whole. Naming (item 10) and the
second half of item 4 passed their checks and wait to land behind item 7's last repair; item 5
lands last. New today at Joe's word: the excursion `excursions/E-wm-aif-completion.md`. A study
(`~/storage/codex-33/D-AIF-COVER-1/REPORT.md`) counts 31 of the 117 variable-by-layer cells as
omitted in the layers' Lean (36 if the live choice itself must use the variable). First wave out
at 21:00 through claude-77: learning on the allowed entries of a table (S), b at layer 2 (A), d at
layer 3 (B), a at layer 2 (C, the reviewer who may be wrong), novelty at layer 3 (D), and a design
study of carrying one comparison through a click; two first-move theorems are written. None of
these is joined to a choice yet, so no cell is closed. Engine: the checker works out its own
allowances (futon2 `8e16aa0f2`); P-EN-2b-3 is in review. Layers and frame on main this hour: C73
(whole_click holds only checked code), C66 with P-A9-47 (a saved fit says what its pattern leaves
out). House style count: 696 violations. A live click still refuses at layer 1; nothing is wired.

**22:05 UTC 2027-01-01.** Lean: seven of the eleven verified whole, unchanged. Item 7's last repair
(P-CL-3d) has landed and 3b, 3c, 3d are checked together (V-LEAN-167, due 02:02); naming (item 10)
and item 4's second half passed their checks and are being landed; item 5 lands last. Omitted
variables (`excursions/E-wm-aif-completion.md`): learning on the allowed entries is VERIFIED
(V-LEAN-162), with the rule for weight on a forbidden move settled (dropped; raw count kept). In,
not joined to any choice: learned replies to a pattern request (A), how often a reviewer is wrong
(C), a fresh row's learned start (B), the value of a cost reading (D, passed its check). Three of
them showed traps that are held for a ruling after their checks: C goes wrong when only approved
statements are tested; B stops trying after 29 failed first attempts without a floor; D does
next to nothing in a real click. No cell is closed. A design talk with Joe (21:24 to about 22:03) gave a
15-point statement in the excursion note: preferences from signals of value, credited back along
a run and across layers; self-observation as a second kind of observation in each layer; habit as
a rate over occasions needed. A study for candidate answers and a unit plan from it
(D-WM-DESIGN-2) is with claude-77. Layers and frame on main this hour: C67 with P-A9-50 (a hole
that owes one fact can be divided). A live click still refuses at layer 1; nothing is wired.

**15:33 UTC 2027-01-02.** A live click still refuses at layer 1. Nothing landed since 13:01 (Lean head `7c29efa5d3`). One job is running and all three coordinators are parked on it: P-WIRE-1c with codex-96 (one source for every reader of a learned chance; since 13:57, allowed until about 17:57 UTC). The two whole-click examples are resent after it. In Clojure, layers 2 and 3 have two packets left: the join in the whole click (waits for that Lean) and a retry of a refused trust reading at finer settings, held because a finer setting is too slow with today's logarithm certificate (C106). Zone load 8. No new questions.

**14:32 UTC 2027-01-02.** A live click still refuses at layer 1. The Lean head is unchanged (`7c29efa5d3`). Verified but not landed: the click learns from its own requests and first tries (P-WIRE-1b, V-LEAN-187; the checker relied on the author's build). It lands in one commit with two parts still out: one source for every reader of a learned chance (P-WIRE-1c, codex-96) and two whole-click examples of learning (P-WIRE-1x, codex-22, stopped at the 12 GB build limit, to be resent). After that one more Lean join puts the reviewer's half into the live loop (P-WIRE-2B). In Clojure the one map of learned chances is merged (futon2 `c0fa2c2aa`); nothing calls it; on all 221 open missions it equals today's numbers at the starting tables. Finding: the reviewer's trust after a refuted check takes about 2 minutes to compute to the thousandth. No new questions. Three Linodes listed, the build box gone; both deletion timers have run.

**13:31 UTC 2027-01-02.** A live click still refuses at layer 1. Landed in the Lean since 12:34: the part that lets a click be given its chances (mathlib4 `6e24bac225`) and the reviewer's half by the 12:33 rulings (`7c29efa5d3`, V-LEAN-186). Still out: requests and first tries through the whole click (P-WIRE-1b, codex-96, due about 15:53 UTC, on zone). No saved judgments exist today (`~/storage/wm` does not exist), so the rule that a judgment without reviewer and instruction hash teaches nothing leaves out 0 of 0. The build box was deleted at 13:30 UTC after two idle readings; three Linodes remain, none of them touched.

**12:32 UTC 2027-01-02.** A live click still refuses at layer 1. P-WIRE-1 came back partial at 11:54: the finished part (a click may be given its chances; with none given every choice and save is as today) passed its check (V-LEAN-185) and may land by itself; it changes no click. The half on requests and first tries is with codex-96 (P-WIRE-1b, due about 15:53 UTC). The reviewer's half had five questions, ruled at 12:33 (QUEUE.md): the chance read from the trust is rounded down to a thousandth with the guard and the mark tested on the trust itself; trust belongs to the pair of reviewing seat and instruction hash; "delivered" is asked first. The request table in Clojure starts as the Lean does (futon2 `1fe7cff36`). The box (load 8 of 128) is deleted at 13:34 UTC.

**11:30 UTC 2027-01-02.** A live click still refuses at layer 1. The Lean unit that makes a click read the learned tables (P-WIRE-1) is still with its author (codex-96, since 09:36, due about 13:00 UTC); not verified, nothing committed. Lean checks for it are running on the box (load 5 of 128, one Lean build, Axolotl scans); zone load 3. No new items from the coordinators. Both deletion timers for the box are set; the claw-back ran at 11:25 (266 branches). Leftover Austin jobs queued on claude-32 were cancelled.

**10:27 UTC 2027-01-02.** A live click still refuses at layer 1; nothing is wired. The Lean unit that makes a click read the learned tables (P-WIRE-1) has been with its author since 09:36, due about 13:00 UTC, not yet verified. A finding for it from claude-78: the landed comparison for a named reviewer does not test first whether the attempt delivers the mission, so such a click would be recorded as the instruction fault. The frame is down to two packets (the Clojure of the record of patterns offered) and the two move commits; layers 2 and 3 have the reviewer's law in the plan's trial out and one unit accepted and waiting to merge.

**09:26 UTC 2027-01-02.** A live click still refuses at layer 1; nothing is wired. The five Lean units that join the learned tables to choices are verified and landed in one commit (mathlib4 `ddf64c9314`); each leaves every choice as today's until something is learned. The record of patterns offered and judged is in the Lean (`e47b2b3dc8`). Out now: the one Lean unit on the shared files that makes a click read the tables at every move (P-WIRE-1); its full sweep runs on the temporary box, which closes at 13:00 UTC. After it: its Clojure, the move of the old code, and a click on Joe's word. The frame has two packets and the two move commits left. The Austin work on the box ended at 09:10 (summary in `~/storage/c67/linode-helper/results/apm/SUMMARY-FOR-JOE.md`).

**08:25 UTC 2027-01-02.** A live click still refuses at layer 1; nothing is wired. ALL ELEVEN Lean items are verified and landed (item 5 at mathlib4 `c5c3bba5c1`, 08:06). Joe, 08:10: the first live click waits for the learning units to land, "so our first tests are testing the real thing in full". So before a click: five Lean units that join the learned tables to choices (the carry between clicks and the learned start have passed their checks; the request table and reviewer trust are in repair; the shared comparison is compiling), one Lean unit on the shared files, their Clojure, and the move of the old code. Merged since 07:24 on futon2 main: reviewer tables `c9d6692bd`, layer 1's loose ends `97a963675`, the run checker's size check `abb579560`, and the frame's units 45, 46, 51C, 52C, 54, 61, 66, 67A. Claude usage is at 10% with six hours to renewal: no new Claude authors; the Austin work on the temporary box is wound down; the box stays for the build's Lean builds and tests while they use it.

**07:24 UTC 2027-01-02.** A live click still refuses at layer 1; nothing is wired. Joe, about 06:40: the Clojure alignment goes out in parallel; one packet in flight per coordinator is lifted for units on verified Lean. Out at once: ten units with claude-77, and sixteen more written for claude-78 and claude-79 with 29 Claude agents minted as authors and reviewers. Four Lean units that join the learned tables to choices (request table, start table, reviewer trust, carry between clicks) are with Codex seats; each starts so that today's choices hold. Item 5's sweep builds on the temporary box, which now builds the War Machine Lean (857 of 859 modules; the two failures are the files meant to fail) and runs the Clojure tests. Zone's load fell from 50 to 30 after a fix in Agency (futon3c `421be7f59`, `890b7424e`).

**06:22 UTC 2027-01-02.** A live click still refuses at layer 1; nothing is wired. Lean: ten of eleven verified whole; item 5's full check is due 08:11 UTC. Layer 1's `mission_choice.clj` is inside the house style (`809f7a134`); results of work are counted by row, statement and revision (`485420d5b`). Ruled: the run checker refuses a saved table with too many entries (c77 item 122); a skim answer with an unknown cost still ends the click (c79 item 43; at all "cannot tell" answers 95 clicks in 100 would end before work, a finding for Joe). Outside the build: nine Austin leaves are with nine Claude authors on the temporary box (deleted 13:34 UTC); the structure-learning pilot on the pattern ratings returned negative (no better than overall rates on held-out ratings).

**05:19 UTC 2027-01-02, hourly check (load 36 on zone, so nothing new was sent to zone seats).**
Lean: ten of eleven; item 5's check due 08:11. Clojure, the coordinators' counts: layers 2 and 3
about 5; frame 1 in test, 1 out, 6 drafted, 1 outlined, 4 to write, and the 2 move commits. Ruled:
the fuel number of a live click is 260, provisional, given by the caller (item 42). The tie on the
live field comes from equal scores on different inputs; the skim separates the two when it gets a
yes or a no. At Joe's word a temporary build box is up: Linode 115537163, London, 128 cores, run by
claude-3, deleted by 13:34 UTC with two timers on zone behind that (14:04, 14:24); first use is
clean timings of the ants and the engine, then blueprinted Austin problems with Claude agents. The
structure-learning pilot on 843 live pattern ratings is started with claude-1. A live click still
refuses at layer 1; nothing is wired.

**04:17 UTC 2027-01-02, hourly check (load 29).** Lean: ten of eleven whole (item 4 landed,
`761fc87acf`); item 5 is refitted and in a full check due 08:11. Clojure, the coordinators'
counts: layers 2 and 3 about 7 (item 4's four packets were released); frame 1 out, 1 in test, 7
drafted, 2 outlined, 3 to write, and the 2 move commits. Two findings about the live field, no
unit opened: layer 1 ranges over missions only (209 admitted today; 81 tickets on file, none
read; `Requirements.Q1` asks for missions, excursions and tickets); and run by hand on today's
field layer 1 ends in an exact tie between M-pattern-ingest and M-implementation-reconsidered, so
a first click would work no mission. With Joe, 02:38 to about 04:10: sixteen answers on why active
inference (`p4ng/walkthrough/why-active-inference-2027-01-02.md`), a debrief of thirteen tasks in
`excursions/E-wm-aif-completion.md`; structure learning is tried first on interactive turns with
claude-1. A live click still refuses at layer 1; nothing is wired.

**03:15 UTC 2027-01-02, hourly check (load 30).** Lean: nine of eleven whole; 4 and 5 as before;
no new item for me from any coordinator. Clojure, the coordinators' counts: layers 2 and 3 about 2
to write, 1 out, 6 reviewed and waiting for main; frame 1 out, 9 drafted, 2 outlined, 1 to write,
and the 2 move commits. Merged this hour: each step of a click is measured and an unmeasured step
ends it after the save (P-A9-52A); a split review without a measured cost is saved, then the click
ends (P-A9-53); the click carries the learned weights from move to move (C80 to C82). Supplement
page split at Joe's word: the main page says what is being built and shows the build from
`holes/wm-progress.json`; the R1 to R20 rows and earlier plans are on a history page
(`3d56d33e6`). With Joe since 02:38: his account of why active inference, kept in
`~/storage/c67/paper/aif-in-joes-words-2027-01-02.md`; he wants structure learning back within two
weeks (read-only discovery D-STRUCT-1 asked of claude-77). A live click still refuses at layer 1;
nothing is wired.

**02:15 UTC 2027-01-02, hourly check (load 34, so nothing new was sent).** Lean: nine of eleven
whole; items 4 and 5 as before. The record of occasions and operator help is verified on its
second check (`5e0da7e317`); its writer may now be drafted (item 117). "Done alone" in it means no
recorded help on that step, not independence through the chain. Clojure units left, the
coordinators' counts at about 02:10: layers 2 and 3 about 3 to write, 1 to check, 6 reviewed and
waiting; frame 1 out, 9 drafted, about 3 to write or outline, and the 2 move commits. Engine: the
logarithm tables are out of the checked code (`bcbb29504`); the last two tables are removed in a
branch under review (item 118, may merge). claude-79 counts that about 7 in 100 seat jobs cannot be
measured, which would end about one live click in four early, with its work kept. Supplement
page: the survey seat failed; my inventory and outline are in `~/storage/c67/supp-tidy/`, with one
question to Joe. A live click still refuses at layer 1; nothing is wired.

**01:15 UTC 2027-01-02, hourly check.** Lean: nine of eleven whole; item 4's patches are fitted
to `d05413fffe` and being checked; item 5 lands last. Clojure units left by the coordinators' own
counts (about 00:50): layers 2 and 3 about 6 to write, 2 being written, 4 reviewed and waiting;
frame 1 out, 8 drafted, 2 to write, and the 2 move commits; layer 1 and engine no single count.
Merged since the last check: the separated belief calculation (`d9b7b6b27`) and layer 1 reading a
learned preference when the input has one (`d9c3ca551`); no present choice changes. Joe, 00:47:
an unreliable reviewer is a fault in its instructions; ruled (item 116): named at fault when its
learned trust gives a right word at most 14/25, provisional; new instructions are a new reviewer.
The record of occasions failed its check (two faults) and is being repaired. Supplement page: a
read-only survey for a tidy-up is with codex-3. A live click still refuses at layer 1; nothing is
wired.

**00:12 UTC 2027-01-02, hourly check.** Lean: nine of the eleven are verified whole (item 10,
naming a benefit, landed at `d05413fffe`); left are 4 (checked, being fitted to the new head) and
5 (lands last). Completion excursion, verified and read by no live choice: trust in a reviewer as
one number (`c74bf9f462`) and one plan step handed to a piece of work and back (`9b69283d94`).
Ruled: item 113, the engine's separated belief calculation may merge at its times; item 108,
trust learns from ordinary work with a provisional guard at 4/5 for a fresh approval; claude-79's
item 39, a job that never answered is not a reading. Layer 1 Clojure merged since the last check:
the learned-preferences table, the intended-settings checks and the naming readers; nothing calls
the new files yet. A live click still refuses at layer 1; nothing is wired.

**23:10 UTC 2027-01-01, hourly check.** Lean: eight of the eleven are verified whole (item 7,
learned preferences, passed at `58c9dbb474`); left are 4, 5 and 10, all written and checked or
landing. Completion excursion: the first-move statements are checked (they close no cell); trust
in a reviewer as one number is in and being checked (due 01:29); the record of occasions and
operator help, and the plan-to-work example, went out at 22:57 (due 02:27). Ruled: item 109, the
frame is asked whether it can promise a whole cost measurement before a choice. Layer 1 Clojure:
the learned-preferences table is out (P-L1-39, due 01:33). Engine: the belief kernel's repair is
due 01:20. A live click still refuses at layer 1; nothing is wired.

**Hold lifted (15:02 UTC).** A11 was waiting for "the click writes a new pattern" (6c) and "the
click chooses by the plan" (entry 13). Neither changes what the first click does on a fresh
mission (it types the first hole), and the risk they guard against (the same refused typing
offered for ever) cannot arise when clicks are run one at a time by hand. So A11 is built
now for single supervised clicks, and takes those two units in when they are verified.

**The second click on the same mission** attempts a fill: a worker seat does the work on a
branch in a worktree (nothing pushed or merged), a different seat judges that revision.
Provisional (mine): a fill counts when judged on the branch; merging the branch stays with
Joe and the branch is named in the briefing. Still needed for a fill verdict: the cost
levels (from measured step costs; too few yet).

## 2. The budget: units left

**Recount at 03:38 UTC 2027-01-01, from each coordinator's own UNITS LEFT line of 03:10 to 03:16 UTC and claude-77's Lean plan (their
estimates, not checked by me).** This replaces the totals of the older table below, whose
rows are kept for what each line is for.

| | Lean to write | Lean to verify | Clojure to write | Clojure to review or merge |
|---|---|---|---|---|
| (i) A click that can split a mission and attempt a part | 1 (the lemma split, item 59) | 1 being written, 1 being verified | 3 (claude-78), PAUSED | 0 |
| (ii) Everything else in the queues | the eleven greenlit items less those now running, plus the item 63 repair | 5 running (length endings; unreachable plan states; the skim, first unit; learning costs, first unit; the briefing verdict) | about 19 (claude-78: about 14; claude-79: 4 and one unfinished branch; claude-77: 2 on branches), PAUSED | 0, and 1 reviewed (C56) waiting |

Entry 7 and fuel are held and not counted. Row (ii) is the less certain: much of its
Clojure has no Lean yet. Row (i) is what stands between today and a live click that
attempts work.

A unit is one Lean file or extension with a run example, written by one seat and verified
by another, or one Clojure packet reviewed by its coordinator. Today's rate with two Lean
authors was about 25 Lean units written and verified in ten hours; three authors are now
running. Counts below are estimates and are corrected as units land.

| Line | Units left (est.) | What | Needed for |
|---|---|---|---|
| A click works its mission to an ending (entry 17, with codex-41, due 17:40 UTC); stopping after a failed fill (29 B, next) | 2 Lean + 1 Clojure | | today's click |
| Entry on main and first click (A11) | 2 Clojure | join; run script | today's click |
| Fill by a worker seat | 2 Clojure | cost levels; worker and judge through Agency (largely built) | second click |
| The click chooses by the plan (13) | 7 Lean + 2 Clojure, and possibly 1 more Lean for the shorter calculation (100 patterns would mean about a million plans) | T4 | clicks after the first |
| New pattern when none fits (6c, 6c2: fit from the library first); naming a benefit (14) | 1 verification + 2 Lean + 5 Clojure | T7 | missions where no pattern fits or no benefit is named |
| After a failed fill (6) | 4 Lean + 2 Clojure, then 3 Lean | T6 | repeated work on one hole |
| Preferences (A, B, layer 1's) | 3 Lean + 3 Clojure | T1 | finishing; not choosing the undoable again |
| Splits (5a3, nested, 5b, 5c, 5d) | 5 Lean + 4 Clojure | T5 | missions too large for one fill |
| Feasibility, skim, priority at layer 1 | about 9 Lean + 4 Clojure | T2, T3, T9 | informed choice of mission |
| Saved-state units (10, 11, 12; 18 focus relation by mission; one pattern for two rows) | 5 Lean + 2 Clojure | | edited missions; several facts |
| Learning (cost first) | 2 Lean + 1 Clojure | T8 | experiments on learning |
| Slow motion for layers 2 and 3; morning briefing | 4 Clojure | T11 | Joe's walk-through; evaluation |
| Old code moved out (A12) | 2 steps | | tidy closed set |
| **Total** | **about 40 Lean, 34 Clojure** (claude-77 counts 38 Lean before the two units added since; corrected 15:12 UTC; not recounted at 17:17 UTC: since then 5c has grown from one unit to four, entry 19 adds one Lean unit, and about ten Lean units were verified) | | |

At the present rate that is roughly two days of seat time for the Lean and less for the
Clojure, which runs beside it. **Order:** the first row today; then rows 2 to 6 (a mission
can be carried from typing to a judged fill, and the machine gives up a hopeless one);
then splits and layer 1's feasibility; learning and the rest after. **Not to be polished
now:** further proofs about examples already verified, the shorter plan calculation beyond
what a real mission needs, Axolotl coverage beyond the functions on the click path.

## 3. Lean to Clojure, declaration by declaration

One table, `holes/WM-CORRESPONDENCE.md`, one row per Lean declaration the build
implements: Lean file and declaration, verification id, Clojure namespace and function,
the test that checks one against the other, state (verified / built / wired). Each
coordinator keeps its own rows; it is the source for the paper's supplement. Started 2026-12-31 by claude-78: 233 rows
for layers 2 and 3 (all built, none wired; 14 with no test that cites or calls the code).
Layer 1: 323 rows (claude-77; every name exists; 182 name a test edited since
12-30 and not re-read). The frame's rows (claude-79) are in its last section.

## 4. What a live click does today

Refuses at layer 1. Nothing is wired. This line changes only when a click has run.
