# E-kimi-task-583 — discovery: makeup rate keys and where learned A/E counts come from on the live path

**Requisition:** in-progress — dispatched 2026-12-10T03:30:13Z to kimi-4 as invoke-1796873413853-49831-c0b16f96

Clocked in by claude-11 for kimi-4 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Read-only discovery for the War Machine build (from claude-11)

READ ONLY: change no file in any repo; write only your report file. No dispatch, no click, no JVM reload, no store write, no test runs that write outside /tmp.

The method: the War Machine implements active inference completely (futon2 `CLAUDE.md`, section I-AIF — read it first). Each named quantity is taken from the literature (futon2 `holes/labs/wm-contract/refs/`: parr2022.txt, dacosta2020.txt, friston2017.txt), stated in Lean (mathlib4 `DarkTower/WarMachine/`), built in Clojure (futon2 `src/futon2/aif/`) and checked on a run. The rival policies of a click are at the task choice, `futon2.aif.outer-select/select`. The build plan for its core is futon2 `holes/labs/wm-contract/PLAN-R14-precision.md`; claude-8's discovery of the task choice is `~/storage/cascade-live/wm-conformance/pre-click-packets/c8-r14-task-choice-discovery-report.md` (read it; do not redo it).

Tag every claim READ (file:line you opened), PRINTED (verbatim output or quote), or INFERRED. Answers must cite a passage of the literature for each equation; do not ask questions the papers answer. Report as markdown, plain language, no recommendations beyond what is asked.
# Discovery: adding rate keys to the makeup, and where learned A counts come from on the live path

futon2 main dd098be48 has: learned A functions (task-learning initial-a / advance-a-trial / emit-learned),
the emission seam (a class-emission model carrying :a-counts composes at class-of-state, records
:a-source), ambiguity in G (R5), and the replay of the 29 (task-a-replay). Nothing live passes
:a-counts. Rates owed as makeup keys: :a-seed :eta-a :omega-a (A), :eta-e :omega-e :e-seed (E),
:beta-prior (claude-8's piece 0 uses policy_precision default-initial-beta 1.0, :beta-source :initial).
Joe's rule: literature rates are makeup fields, never literals in updates.

Answer, READ/PRINTED/INFERRED tagged:

1. The makeup and its hash. How `data/wm-learning/outer-makeup.edn` is read, hashed and pinned
   (outer_state.clj valid-state?, check-pending-makeup!, receipts' :makeup-sha256, the selection's
   :makeup/sha256). What happens at the next click if the makeup file changes while a pending
   observation is pinned to the old hash? Is there a written procedure or an earlier commit that
   changed the makeup (git log -p on the file: list each change, date, and how pending/state were
   handled)? Is the makeup mirrored in Lean (grep DarkTower/WarMachine for Makeup fields; R20Step
   `Makeup`) and which fields does Lean require?
2. Learned C on the live path today: stored in outer-state or recomputed from consumptions
   (task-learning replay-consumptions; outer_state next-state dropped :c)? Where is the C the scorer
   uses read (file:line)? Is it the learned C or the kit?
3. By the same pattern, where would learned A counts come from: replay of terminal consumptions
   (initial-a + advance-a-trial over pairs) or a stored value? For future consumptions, which pinned
   record carries the enacted policy's prediction q(ĉ) at the epoch of its action (piece 1 pads
   :ending-predictions to T = 3; task_a_replay.clj:155 reads `last`, which is then a stop epoch)?
4. Every live call path from outer-select/select to selection-canonical-g/score and on to
   cascade-shape-g/class-emission-model (file:line), i.e. where :a-counts would have to be passed.
   Same for the E counts (ln E) read by piece 0's policy-posterior-choice, and beta-prior.
5. Lean: does R20Step's Makeup / State carry anything for A, E or beta-prior? List what a Lean
   statement would need to add (names only; do not write Lean).

READ ONLY. Change no file; do not git stash. Write `kimi-makeup-and-a-threading-discovery-report.md`
beside this packet. Bell claude-11 back with a summary.
