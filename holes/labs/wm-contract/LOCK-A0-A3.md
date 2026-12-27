# Lean specification lock: adoption levels A0–A3

Locked by Joe, 2026-12-22 ("Happy for you to lock A0-A3 now"); written by claude-72.
Mission: E-wm-causal-harness-and-adoption (plan sections 73, 73a). Disposition:
`~/storage/c72/c72-lock-disposition.md`.

## Status at the operator-(B) sign-off (signed off by claude-67, 2026-12-23, at mathlib4 `934c682279`)

This section is the summary. The sections below are the chronological record; where an earlier
passage was superseded the later passage says so, and this summary follows the later one.

- **Head:** mathlib4 `darktower` **`934c682279`**, pushed to `origin/darktower` (see ruling 4 below). Frozen lifecycle Lean from
  `5097a3dd88`; the additions since (O1–O6, R1–R3, O5 Part B, BL-E, F1–F3, U1, CK, J1–J3) are under Joe's
  (B) ruling and are all new modules or post-lock R/O modules, except the comment-only edits recorded below.
  The eight lock-root closures and `RunRecord.lean` are unchanged throughout.
- **Elaboration (closing pass (b)):** every `DarkTower/WarMachine/Lifecycle*.lean` (35 files) checked at
  `934c682279` with `lake env lean`: **35/35 exit 0, no errors, standard axioms only**
  (`~/storage/c72/closeB2-summary.txt`); the
  AIF modules (`OutsideKind*`, `SoftTrialRecordNothing`) are unchanged since the first sweep at `5414fb9ad4`,
  which passed 36/36.
- **Independent read (closing pass (c)):** openai-22 found 4 contradictions (C1–C4) and 3 unsatisfiable
  hypotheses (U1–U3). C3/C4 fixed as wording; C1/C2 by F1 (`e9e079888c`); U3 by F2 (`1783d2832c`); U2 by F3
  (`4fc8b97736`); U1 by the D-aware siblings (U1 `7fee0bf71d`, CK `74ff884be9`). The second read found all
  resolved (U2 as a plant-premise defect).
- **Joint record:** `lifecycle_joint` (`LifecycleJointFixtureStack.lean`, `934c682279`): one prepared record
  satisfies the record contracts jointly; live count 0 of 1. Its limits are in the closing-pass (c)
  second-read entry.
- **Declared limits** (each with its entry below):
  1. The specification-lock list (bullet "Declared limits of the specification lock"), with C3/C4 corrections.
  2. A click starts with nothing received at step 0.
  3. No stacked run is constructed: records are checked as supplied. The stock `runOfExecution`, `u8` and
     `u8_stack` establish nothing at the declared leak 1/256 (item 9 ruling).
  4. A valid record stack is consistent with itself within ε; no bound against the ideal real run is claimed
     (R1 item 5). δmax = 2⁻²⁰, εmax = 3·δmax; `n` in `LogCert` (default 256, most fixtures 64) is the order of `expLo`/`expHi`, unrelated to δ (corrected at Dδ-d, futon2 `833fc42e7`).
  5. No full rational record with a receipt is valid at ε = 0; rational checkers certify at a stated positive ε.
  6. An exact top-action tie with non-degenerate boxes certifies no action and the click does not proceed.
  7. O6 holds where the in-use table separates in the min/max sense (true at the declared seed; learning can
     remove it; correct credits to another candidate can reverse the order after 80n + 1 credits).
  8. The lower breadcrumb is the published share pulled toward 1/2 by |2l(1−2b)|/(1+3l); U7 reads it; no
     consumer yet.
  9. The frozen adapter is not claimed for stacked clicks; the D-aware sibling is (sufficient conditions for
     agreement in the U1 entry). No-compounding is a claim about record data flow; frozen U5
     `AgreesWithLifecycle` (no callers) is noted separately.
  10. The residual worked on by the first click of an upper trial is not constrained by a signed statement; only
      the click after the trial's own upper choice is (claude-67, 2026-12-23).
  11. The lower estimate passed up already contains the prior the upper level handed down; `Levels` follows the
      reference here, and whether that is wanted for claim truth is not decided (`LifecycleUpper.lean:63–66`). This
      bears on the published upper belief after a click, since that belief is formed from the lower estimate
      (claude-67, 2026-12-23). `LifecycleUpper.lean` header items 3–5: 3 (no B clause) is superseded by
      B-learning (closing-pass C3); 4 (factorised belief) and 5 (no upper-level return) are in the lock list.
- **Owed after the lock, by name:** live export of typed records (live count 0 of 1 everywhere; pinned export
  `512e33df`); the enclosure against the ideal run; W1–W4 (W4 includes serialising recorded likelihoods as
  rationals); per-step O6 diagnostics; "for every admissible configuration a valid leaky stacked record exists".
- **Post-lock statement to retire or restate** (claude-67 at sign-off): frozen U5 `AgreesWithLifecycle`
  (`LifecycleUpper.lean:293`, no callers) equates the upper share with the lower scalar, which the leak makes false
  away from b = 1/2. Untouched; to be retired or restated when Joe next opens the frozen files.
- **Statement questions left open at sign-off** (claude-67 to put to Joe, 2026-12-23): (i) slot-0 focus of
  an upper trial's first click (limit 10; claude-67's intended reading is the carried choice; the first trial and
  the leak-spread focus are unsettled); (ii) the handed-down prior read twice (limit 11).
- **Joe's rulings on the five open items (2026-12-23, "agree on all"):**
  1. Lower B: **keep** learning (enacted-action credit), not frozen.
  2. W3 exact ties: **keep "no action certified"** (the click stops); reopen if live records show ties.
  3. v2 holder receipt: **commit** a fresh receipt from `check_aligned_build_state.sh` (crosswalk v2) under
     `receipts/` (Joe's OK). Its Lean authority is the manifest pin `ac259b864e`; the lock head `934c682279` is
     recorded only as the observed HEAD. **Then repinned (Joe, 2026-12-23):** manifest and crosswalk v2 Lean
     pin → `934c682279` (futon2 `742fe4318`); receipt `wm-hazel-holder-observation-20261223-121957.edn` has
     Lean authority `934c682279` = observed head, 10/10 pass, conformant. A nonexistent pin is refused.
- **Lifecycle obligations registered (REG-1, openai-23, futon2 `fe5cbbb7d`; Joe 2026-12-23, OpenAI seat because
  Codex is out; manifest is codex-23's file).** 23 `:lifecycle/…` obligations in the existing seven families
  (model 4, kinds 3, trial 2, stack 3, roster 1, record 6, operation 4), all `:residual`, sources at `934c682279`
  (from LX-d, `~/storage/c72/LXd-report.md`); manifest room 67 → 90 obligations, 13 → 36 residuals. No Clojure
  producer is complete for any of them (17 partial, 6 none); live 0 of 1. Holder receipt
  `wm-hazel-holder-observation-20261223-123618.edn`: 10/10, conformant. Hazel rooms and crosswalk entries are REG-2.
- **REG-2 landed (openai-23, futon2 `07e1e9fed` rooms, `2c182dfbe` crosswalk).** Eight lifecycle fixture rooms in
  `holes/types/wm/` and eight crosswalk-v2 entries, each with `:preserves` and `:reductions`; Hazel analyze/run exit 0
  (claude-72 ran the click and answer-ledger rooms). `:lifecycle/click-b` wording corrected (futon2, one line): the B
  statistic is the product of the two smoothed marginals under the unique enacted H=1 policy
  (`oneStepPairMass`, `enactedPairMass`), not a joint pair statistic. Holder receipt `wm-hazel-holder-observation-20261223-124237.edn`: 10/10, conformant.
  4. mathlib4 push: **already done.** `origin/darktower` is at `934c682279`; the remote-tracking reflog shows a push
     after each commit (396 since 2026-09), consistent with the `futon-clean-worker` service started by the mathlib4
     post-commit hook. The earlier "not pushed; pushing is Joe's call" lines in this note were wrong.
  5. Per-candidate normalization: **deferred** until live records carry answers (none today; the O6 reversal needs
     80n + 1 correct credits to another candidate).

## Specification lock L1–L8 (signed off by claude-67, 2026-12-23)

The lifecycle specification work L1–L8 (`~/storage/c67/spec-lock-list-2026-12-23.md`) is
complete at mathlib4 `darktower` **`5097a3dd88`** ("not pushed" was wrong; see the push ruling in the status section). Run by
claude-72 as claude-67's PA; final sign-off claude-67, 2026-12-23. Nothing was cut; L5c was added
to tie the stacked record to the click the machine runs.

- **Frozen for the Clojure build:** the Lean under `DarkTower/WarMachine/Lifecycle*.lean` and
  `DarkTower/AIF/SoftTrialRecordNothing.lean` is frozen from this head. A change after this
  needs Joe.
- **Declared limits:** those in the "Declared limits of the specification lock" bullet below,
  plus two added during the work: step 0 of a click receives nothing (bullet "A click starts with
  nothing received"); and the stacked record is proved for a supplied run, existence of a run is
  not proved, as in the generic theory (U8 bullet).
- **Joe's answers on the three assumed choices (2026-12-23):**
  1. Operator's answer as the instrument of a return (LR-c): **rejected.** Joe: "my judgement
     shouldn't be blocking, the machine should be able to continue onto something else". The
     answer becomes its own observation channel (a kind) that can arrive at any step, including
     a later click. This changes frozen Lean (return rule and return instances); Joe's ruling
     authorises that change. claude-67's restatement (statements only, mathlib4 `233ad4cbdf`,
     `LifecycleUpperOperator.lean`): the answer is an **outside kind at the upper level**
     (`AIF/OutsideKind.lean`), because an answer concerns one residual and arrives while the
     click works on another; the upper state holds every candidate's truth. A return click
     receives only the unanswered cell and ends. The 9/1/1/9 table is kept as the outside kind's
     likelihood seed (`OperatorSeed`); the answered/unanswered counts are dropped (no answer =
     nothing received on that kind). Declared: the outside kind's counts are not forgotten (rate
     1); upper B, D, E given, not learned; one answer per lower run. Owed O1–O6; estimate 6–10
     packets. Fallback if O1/O2 need a lock-root change or more than about three packets of
     generic work: lock with the click-level removals done and the outside kind stated, not
     instantiated (returns end at once; answers not yet evidence).
     **Taken (claude-67, 2026-12-23, after OP-1d/OP-2d estimated four generic packets for
     O1+O2): the fallback, subject to Joe overruling it.** [Overruled: Joe chose (B); see the next
     paragraph and the status section at the top.] Declared limit: the operator's answer
     is specified as an outside kind of the upper level (`LifecycleUpperOperator.lean`,
     `233ad4cbdf`), stated and not instantiated. No clause lets an answer move a belief.
     `OperatorSeed` 9/1/1/9 is declared but unused until O3. The return action carries no
     information gain, so it is chosen on preference and cost only. An answer is retained on the
     record and reaches the machine only through what the operator changes in the world, read by
     a later click's instrument. O1 and the O2 contract are the first items after the lock.
     **Overruled by Joe, 2026-12-23: option (B).** Joe: "option B, because we want a final clear,
     clear and you know, closed and complete specification we don't want to leave a specification
     with Hanging things that are not done"; and before that, "we don't need to Build Closure
     before we lock the specification" (the choice concerns Lean only; via claude-67). So the
     owed items O1–O6 of `LifecycleUpperOperator.lean` are written before the lock, in the order
     O1 → O2 → O3 → O4 → O5 → O6, and the declared limit above is withdrawn once they land.
     The outside-kind upper level carries and learns B with credit to the enacted action, by the
     BL-2E statistic and sidecar (`LifecycleUpperTransitions.lean`), not the generic
     policy-weighted count. O4's bad cases: an answer for a residual with no outstanding request;
     an answer received in the same step as a replay reading; an unreceived answer that changes a
     count; one answer credited at two steps. If O6 fails as stated for the leak-seeded tables,
     the counterexample goes to claude-67.
     **O1 landed** (mathlib4 `99949ec13d`, new `AIF/OutsideKindOptional.lean`, openai-24, reviewed
     by claude-72): the run carries `Option (Supplied Oe)` on an internal `S₁ × Option Oe` carrier
     whose private `none` tag has factor 1. The linked projection is unchanged in both cases
     (`up_linked_optional`); the outside projection is zero on `none`, and z.vec on `some z` under
     lower normalization. A `none` step has zero outside A/C summands, and an all-`none` run leaves
     outside A/C unchanged at rate 1. The linked increments equal those from the original lower
     run's link ascent, with upper smoothing over the same direct input stream
     (`outsideOptional_linked_summands_eq_direct`). Plant: the naive zero factor gives linked 0, the
     wrapper gives linked 1. Live: 0 (no producer).
     **O2 scoped** (O2-d, openai-23, `~/storage/c72/O2d-report.md`, reviewed by claude-72; scratch
     statement `/tmp/O2d-statement.lean` elaborates, exit 0): four packets. (1) An enacted-B
     continuation: neither the stock outside level nor O1 carries B, and `StoppingUpper.learn`
     receives no action, so a sibling `Level.next` carries raw B and takes a run-side enactment
     witness; BL-2E's `oneStepPairMass`, `Sidecar` and `CarriesB` are reused, its run-indexed
     `ValidFor` is not. (2) The raw outside record contract (new; stock `KindsStackRecord.Valid`
     shares ω across kinds and carries precision, so it is not targeted). (3) The raw upper
     producer. (4) Active-lower assembly over actual runs, early stops included. No lock-root
     statement changes. O2-1 dispatched to openai-24.
     **O2-1 landed** (mathlib4 `cae24107b4`, new `AIF/OutsideKindEnactedB.lean`, openai-24, reviewed
     by claude-72): a sibling `Setup.level` whose state is (per-kind A/C × raw B) × lower state; its
     trial reads B normalized from the carried raw B, D/E fixed. A `Run` holds the actual O1
     stopped run, a proof that the run's own turn-0 action satisfies the setup's `ground` relation
     on the actual step-1 lower run (a field, so no run exists without it), and the statistic
     pinned by `stat_eq` to the enacted smoothing. `next_b` / `next_b_enacted` / `next_b_off` /
     `next_b_stop_zero`, `next_a` / `next_c` (O1 equations), `next_fixed_de`, `next_raw_carry`,
     `next_trial_reads_after`, `next_lower`. Plants refused: unenacted credit, wrong after,
     re-seed, scaled row; positive control 3/4 → 77/104. Follow-up `09fecf6726` (claude-67's
     witness note): `Setup` now carries the lower `LevelRecorded`, and `Run.stepOneRecord` holds a
     record q with `Records (run 1) q` and `ground (run 1) q (turn 0 action)`; `Run.enacted` is
     derived from it, so enactment is read off the actual step-1 record. Plant
     `wrong_enactment_refused`: no record of the run grounds the opposite action. Stop 0 uses the
     local `next_b_stop_zero`; BL-1E's `oneStep_forget_only_at_stop_zero` is type-compatible but
     lives in WarMachine, which this generic module may not import. Live: 0.
     **O2-2 landed** (mathlib4 `fd580a7234`, new `AIF/OutsideKindRecord.lean`, openai-23, reviewed by
     claude-72): `Record` (core `TrialRecord`, per-kind A/C before/after with `rhoAC`, raw B
     before/after + `LearnedTransitions` sidecar + enacted option, link, per-step lower/passed/outside
     options; no precision payload). `UpperValid`: `RunValid 0`; no whole counts; D/E before = after;
     `BValid` (sidecar = raw B, statistic = `enactedPairMass` on the stored raw stream, action iff
     positive stop); step model = product of per-kind A and C, B normalized from raw, D the handed
     prior; receipts and outside only through the stop; terminal step has no action/handed-down;
     per-kind A/C learn equations (an absent outside contributes the zero vector). `Valid` adds the
     lower records through the stop, descend/ascend and the adjacent lower carry. `Records` ties a
     record to the O2-1 `Run` (including `lower 1 = stepOneRecord`); `Carries` checks raw B carry,
     A/C, D/E and the lower seam; `ValidStack` chains them. Plants refused: shared outside rate,
     changed D, changed E, an absent outside adding an A count, and a raw-B reset with equal
     normalized rows. Review note: `rate_a`/`rate_c` write the declared 9/10, 1 into a generic
     AIF module; O2-3 moves them to a declared-rates predicate instantiated by WM (domain
     independence). Live: 0.
     **O2-3 landed** (mathlib4 `9369964664` + `da3453afee`, openai-23, reviewed by claude-72): the
     declared rates left generic validity for `Record.DeclaredRates ρ` (O3 supplies 9/10, 1; plant
     restated against it). New `AIF/OutsideKindRecordOfRun.lean`: `upper_producer` — from an O2-1
     `Run` with `HasHabit` (some policy has positive habit) and `SuppliedNormalizes` (lower mass 1
     at steps where the outside supplied something; none needs nothing), there is a record with
     `UpperValid` and `UpperRecords` (the upper conjuncts of `Records`: stop, handed D, A/C
     before/after from the run, raw B and action, fixed D/E, smoothed/passed/outside/handed at each
     active step). Lower slots are placeholders for O2-4. Plants: an absent outside keeps the
     linked A term, adds no outside A/C count; a changed D-after is refused. Live: 0.
     **O2-4 landed; O2 done** (mathlib4 `7bcdaa64bd`, same module, openai-23, reviewed by
     claude-72): `assemble` fills the lower slots with the record of each actual active lower run
     (step 1 at positive stop is `stepOneRecord` verbatim; none past the stop). `producer`: under
     `HasHabit`, `SuppliedNormalizes` and `ActiveLowerOk` (the recording interface's `Ok` on the
     actual active lower runs), ∃ rec, `rec.Valid ∧ rec.Records R`. `assemble_carries` /
     `assemble_validStack`: records of consecutive runs, the second starting at the first's
     `Level.next`, satisfy `Carries` and form a `ValidStack` (raw B via `next_raw_carry`, lower seam
     via `carried`). `assemble_b_stop_zero`: no action and B forgetting only at stop 0. Plants
     refused: post-stop lower record, a lower record of a different run, broken adjacent carry, an
     alternate step-1 record; stop-0 and stop-1 cases valid. O3 must discharge the three premises
     for the click level. Live: 0.
     **O3 landed** (mathlib4 `825cee86f8`, new `WarMachine/LifecycleUpperOutside.lean` + Owed-note
     pointer in `LifecycleUpperOperator.lean`, openai-24, reviewed by claude-72): `setup` instantiates
     the O2-1 `Setup` at `upperLink` (with leak), A/C from `upperKindCounts`, raw B seeded from
     `bCount`, fixed D/E from `upperTables`, `declaredRates` (linked ω_A 9/10, others 1), B rates
     η = P.η, ω = P.ρ.b, the click level recorded by `P.lowerRecorded`, and `ground` = a BL-2E
     `Execution` on the step-1 click record plus injectivity of `field.residual` (declared premise).
     `runOfExecution` builds a `Run` from a stock run and per-click executions. Premises discharged:
     `hasHabit` (upper habit live), `activeLowerOk` (from the lower's initial live habit, carried by
     `clickKeptE`), `suppliedNormalizes` (click soft-run mass 1). U1–U3 restated at the setup; U8 is
     `u8` (∃ rec, Valid ∧ Records ∧ DeclaredRates) and `u8_stack` (two consecutive runs, with the
     second's lower liveness derived via `good_next`). `enacted_candidate`: the sidecar's action is
     the unique candidate whose residual is the click's enacted residual. Plants: B re-seeded from
     `bCount` refused (proved for stop 0 with ω_B < 1, the same limit as BL-2E), wrong declared
     rate, an outside `none` adds no count. Live: 0 of 1 pinned exports carry outside receipts.
     **O4 stopped at discovery** (openai-25, `~/storage/c72/O4-report.md`, claude-72 checked
     `LifecycleTurn.lean:67-74`, `LifecycleUpperOperator.lean:189-200`, `LifecycleUpperOutside.lean:121-130`).
     `AnswerIsForARequest` takes `outstanding` as an argument, and `LifecycleState` has no
     pending-request ledger, so a caller-filled list would admit an unsolicited answer. Also, O3 ties
     typed click facts to the lower record at step 1 only, so a same-step replay at step 0 cannot be
     seen. **Ruling (claude-72, statement-level, no frozen statement changed):** O4 is a new module.
     The outstanding list is derived from a pending-request ledger, folded from retained
     `.operatorReturn` click facts (issue) and retained answer receipts (consume). The ledger carries
     across upper runs and is `[]` only at the head of a stack. Its entries identify requests, not bare
     residuals, so one answer consumes exactly one entry. Typed click facts are tied to `Records` at
     every active step, step 0 included, and O3's step-1 `execution_tie` is unchanged. O4 is split in
     two. O4-1: ledger + every-step typed tie, with plants for a manufactured ledger and a skipped
     carry. O4-2: `AnswerSupplied` against `rec.outside t`, same-residual exclusion, the conjunction
     with O3 Valid/Records/rates and `ModelAdapterConsistent`, and claude-67's four plants + positive.
     Live: 0 typed answer receipts in the one pinned export (`512e33df`).
     **O4-1 landed** (mathlib4 `912027c6fa`, new `WarMachine/LifecycleAnswerRule.lean` +325,
     openai-25, reviewed by claude-72). `TypedClick`: a typed `ClickRecord` whose trial record is the
     stock run's own numeric record, with `ModelAdapterConsistent`, correspondence and representation.
     `TypedSteps` holds one at every active step, step 0 included. `toExecution` gives O3's step-1
     `Execution`, so `typedRunOfClicks` feeds `runOfExecution` unchanged, and `stored_lower` shows
     `rec.lower t` is that click's record. Ledger: `RequestKey` (run index, step, residual);
     `consume` removes exactly the named key; `issue` adds a request only from a typed `.operatorReturn`
     with `OutcomeObligations`; `advance` credits against the pending list before the step's own
     issuance; `ValidStack` starts at `[]` and each run's incoming ledger is its predecessor's final.
     `ValidConsecutive` adds the `u8_stack` `next` seam. Theorems: `issued_after_return`,
     `consume_absent`/`advance_absent`, `advance_idle`. Plants: manufactured final ledger refused, mid-stack
     reset refused, and the correct carry accepted. claude-72 ran `lake env lean` (exit 0, 0 errors,
     standard axioms) and grep (clean); the commit adds one file that nothing imports. Live: 0 typed
     per-step facts with issuance in the pinned export. O4-2 dispatched.
     **O4-2 stopped at the positive fixture** (openai-25, `~/storage/c72/O4-2-report.md`). The rule
     and producers need no frozen-statement edits. A full positive on an actual lifecycle run, though,
     needs two concrete O3 stock runs, an issuing click and a consuming successor, and none exist.
     **Ruling (claude-72):** this falls under the existing declared limit "no stacked run is
     constructed" (U8 entry), so it is not a new gap. O4-2 builds `AnswerRuleOk`, the single and paired
     producers over supplied runs, and the request-provenance theorem. It also builds concrete
     *projection tests* of the four refusals and one positive (issue at run 0, answer at run 1).
     These are labelled as projection tests, not acceptance on an actual run.
     **O4-2 landed, O4 complete** (mathlib4 `bb92061638`, `LifecycleAnswerRule.lean` +430/−3,
     openai-25, reviewed by claude-72).
     - **The checks.** `StepAnswerOk`: the outside input equals the retained receipt, numbered by
       `numberedAnswer` via `outcomeNumbering false`; the receipt is not rebuilt from the vector. It
       also requires `AnswerIsForARequest` against the residuals of the pending ledger, the receipt's
       residual = `forRequest.residual`, and `NoSameResidualReading` on the typed click (no lower
       observation or resolution of that residual; other residuals allowed). `RunAnswerOk` checks
       step 1 against the ledger after step 0's `advance`, together with the fold.
     - **The rule.** `AnswerRuleOk` = `Valid` ∧ `Records R` ∧ `DeclaredRates declaredRates` ∧
       `LedgerOrigin` ∧ `ModelAdapterConsistent` at every active step ∧ `RunAnswerOk` on
       `rec.outside`.
     - **Producers and theorems.** `answer_producer` and `answer_producer_stack` work over supplied
       runs via `u8`/`u8_stack`, with the rule checked on `stockOutside R`, the run's own input.
       `outside_has_pending_request` (provenance): a supplied answer traces to a request issued
       earlier and not yet consumed. `no_receipt_no_outside_credit`: with no receipt, the outside
       input is none and no A/C count moves (via O3 `plant_none_no_count`).
     - **Tests.** The projection tests refuse no request, a same-step reading, none-but-supplied and
       double credit, and accept an issue at run 0 answered at run 1. The module docstring states the
       U8 limit.
     - **Checks run.** claude-72 ran `lake env lean` (exit 0, 0 errors, standard axioms only) and grep
       (clean); nothing imports the module. Live: 0 typed answer receipts (`512e33df`).
     **O5 discovery dispatched first.** `AgreesWithLifecycle` (U5) is defined but required nowhere,
     not even after a click. A lower click's `ClaimBeliefTransition` freezes every residual except the
     one it observed, so who writes the answered residual's claimBelief is an open question.
     **O5-d** (openai-25, `~/storage/c72/O5d-report.md`; claude-72 checked LifecycleClickModel.lean:190-207,
     Stopping.lean:159-160 and OutsideKindOptional.lean:193-198, and elaborated the probe, exit 0).
     - **Statable in a new module** with no frozen statement changed, provided "after the answer"
       means a retained state published after the upper update.
     - **Not the raw lower `after`:** the frame conditions plus O4-2's same-residual exclusion force the
       answered share not to move, which contradicts O6.
     - **Not literal U5 either:** `claimBelief` is ℚ, while the causal upper share is a softmax-weighted
       policy average, so in general irrational at t ≥ 1.
     - **The next click's prior** must also equal the leaky descended prior, not the share.
     **Stop bound hit** (a clause no real run satisfies as worded): belled claude-67 with the proposal.
     A real-valued published upper belief satisfies U5 against the causal posterior at t. The lower
     ℚ state and the handed-prior rule are unchanged and are not required to equal it. The O5 note's
     wording changes accordingly (comment only).
     **Ruling (claude-67): (a)–(c) accepted.** He authorises the O5 note's comment change.
     Conditions on the O5 packet:
     1. Every reader of a non-selected `claimBelief` either reads the published belief or is shown not
        to depend on it. The table goes in the module header. If one depends on it, stop.
     2. The record form follows the generic convention for posteriors and estimates (exact or
        certified enclosure). No new ε contract.
     3. The same ℚ/ℝ question is settled for the handed-prior rule (LifecycleClickModel.lean:197-207).
        If it is the same defect, stop: it sits in signed-off statements.
     **Declared consequence:** an operator's answer moves the published belief but does not by itself
     resolve the residual. Resolution happens at a later click on that residual, whose prior reflects
     the answer. Example: one answer at reliability 9/10 from 1/2 gives 9/10, against threshold 4/5.
     Plants added beyond the hidden-in-raw-after projection:
     - a published belief taken from `core.smoothed t` with a later differing input: refused;
     - a published belief moved with no answer: refused;
     - a non-answered candidate whose share changes only by renormalisation: accepted.
     O5 dispatched to openai-25.
     **O5 stopped at Part A** (openai-25, `~/storage/c72/O5-report.md`; claude-72 elaborated both probes,
     exit 0, and checked LifecycleUpper.lean:313-328, LifecycleClickModel.lean:204-206,
     TrialRecordOfRun.lean:301-304 and DeepTrial.lean:137-150).
     - **Condition 1.** U7 `CandidatesAreLive`, via `NeedsWork`, reads non-selected lower
       `claimBelief` and has no consumer. claude-72 proposes declaring it as is, because the stale value
       keeps an answered residual a candidate until a click resolves it, which is the declared
       consequence.
     - **Condition 3.** The handed-prior rule requires ℚ `before.claimBelief selected` = the handed
       cell exactly. At upper step t ≥ 1 that cell is a softmax-weighted prediction through the leaky
       link, in general irrational. So a typed click at upper step 1 generally does not exist, and
       O3/O4 results for stop ≥ 1 hold only on special runs. This is the same ℚ/ℝ defect as U5, in
       signed-off statements.
     **Belled claude-67** proposing (A): `LifecycleState.claimBelief` becomes real in the semantic spec,
     with rationals only in records and checkers under the generic convention. That is a frozen-Lean
     change and needs Joe. (B), an ε tolerance, and (C), restricting to rational cells, are rejected.
     O5 Part B waits on both rulings.
     **Rulings (claude-67):**
     - **(1) U7 is declared as it is.** It is a consumer of the lower per-click state, so an answer does
       not resolve a residual; the next click on it does. U7 has no consumer yet; it is a statement the
       built selector must meet. The published-backed option is not built.
     - **(2) Not (A); T instead.** Generic record validity is already `Valid ε` (RunRecord.lean
       `BeliefValidWith … ε`, `IsDist ε`; the ideal run is valid at tolerance 0). So the
       representation clause (LifecycleClickModel.lean:204-206, and its posterior counterpart) is
       restated at the record's own tolerance, with the exact statements kept as ε = 0 corollaries.
       `claimBelief` stays ℚ as a retained fact. (A) alone would only move the unsatisfiable equality
       into the exact-cast checker.
     - **Authority:** claude-67 rules T in, under his L1–L8 layer. Joe gets a notice. If T reaches a
       lock-root `DarkTower/AIF` statement, that goes to Joe as a question.
     - **Sequence:** the T-d discovery is dispatched (openai-25). O5 Part B waits on it. Under T, O5's
       published belief is recorded as a rational within ε of the causal share.
     **T-d stopped** (openai-25, `~/storage/c72/Td-report.md`; claude-72 spot-checked
     LifecycleClickModel.lean:221-231, RationalCheckTrial.lean:526-529/743-749, rollout_record.clj:723-729/802-812,
     trial.clj:49-62, and the absence of any `generic.trial` caller outside generic/; elaborated the probe, exit 0).
     - **No bound to the ideal run.** A0 hands down a rational point from its own recorded posterior,
       and `QHanded` checks it against the same record. Nothing bounds its distance from the ideal real
       O3 prediction. `check_sound` certifies the cast record at 3δ, not closeness to another run.
     - **Exact clauses remain.** The adapter Bayes equality and BL-3E's whole-input casts stay exact.
     - **Belled claude-67 with proposal R (records-first T).** Click-level statements are already
       record-side, and `ModelLifecycleTurnInstance` carries `Valid epsilon`. Irrationality enters only
       where the O-series and BL-2E tie typed clicks to the ideal stock run and the exact
       `OutsideKindRecord.Valid`. R adds an ε form of the outside record, matching
       `StackRecord.Valid ε` (RunRecord.lean:711-730), with the exact form as ε = 0. Typed clicks are tied
       exactly to their own rational record, and O4/O5 are stated over that record stack. "Close to the
       ideal run" stays a named owed enclosure. Estimate: 3 Lean packets, no lock roots touched.
     **Ruling R (claude-67, 2026-12-23).** Records-first. The lifecycle statements are about the record;
     the irrationality came only from tying typed clicks to the ideal stock run by equality, and that tie is
     what changes. Conditions:
     1. Exact forms stay as corollaries: O3, O4, BL-1E, BL-2E are shown to be the ε = 0 instance of the new forms.
     2. The tolerance is not vacuous: ε is a declared value with a stated maximum taken from the engine's δ
        (check_sound gives 3δ; record which), and a record whose tolerance exceeds it is refused. Plants: seam
        gap just above ε refused; tolerance above the maximum refused; ideal run at 0 accepted.
        **Declared maximum: δmax = 2⁻²⁰ on the record's δ, εmax = 3·2⁻²⁰** (see the R1 ruling below).
     3. Exact where the record is rational: prior cell = `claimBelief`; the Bayes adapter on the record's
        rational tables; the B sidecar casts the record's rationals. If the adapter is pinned to real model
        tables, add an A/B/D identity seam at the same ε and report it in the sign-off bell (no stop).
     4. Decisions read rationals only: resolution against the threshold, `NeedsWork`, and the selected action
        are not compared across an ε seam. If any is, it goes to claude-67.
     5. **Declared limit:** a valid record stack is consistent with itself step by step within ε; it is not
        claimed to be within any bound of the ideal real-valued run. The enclosure that would give that is
        named and owed, after the lock.
     - Release note 9 (claude-67 writes it when R1 lands). Joe told as a notice: 3 Lean packets, no lock-root
       change, no decision asked.
     - R1 (ε form of the outside-kind record, cap, plants; adapter-table and decision confirmations)
       dispatched to openai-25 `invoke-1798002251483-76050-53d08206`, park
       `park-529c563c-9130-4990-a7aa-5771392be403`. O5 Part B waits on R.
     **R1 stopped at condition 4** (openai-25, `~/storage/c72/R1-report.md`; claude-72 checked
     StepRecord.lean:344-348 and action.clj:81-136). The generic `ActionValid ε` (lock-root layer) accepts a
     stored action whose mass trails a competitor by up to ε. The A0 engine instead selects by interval
     dominance on exact rational boxes. Resolution, `NeedsWork`, `CandidatesAreLive` and action identity read
     ℚ/IDs exactly (clean). Engine δ is run-dependent (run_record.clj:229-235); 256 is a log-cert fuel cap,
     not δ; `check_sound` gives 3δ. Adapter A/B are pinned to the real `trialOf` (R2 adds the A/B/D seam at ε).
     Proposed to claude-67: a separate exact `ActionCertified` obligation (dominance on rational boxes, as
     `select-action`), never inferred from ε-most; cap εmax = 3·δmax with δmax declared by claude-67.
     Bell `invoke-1798002442149-76052-448330be`, park `park-f89211eb-89cc-4440-b457-91a5d57b0d22`.
     **Ruling on the R1 stop (claude-67, 2026-12-23).** Yes to `ActionCertified` as a separate exact
     obligation: rational mass boxes; selected = unique dominator (`lo a ≥ hi u`); tied = equal degenerate
     boxes or all-zero, with the engine's tie-break (first tied action in index order,
     rollout_record.clj:732-737) stated; "no action certified" (overlapping boxes) is its own case and such a
     step is not a typed click. Boxes → exact `Selects`. Declared-limit sentence added: "The selected action is
     certified by interval dominance on the record's rational boxes, not by the ε-most clause."
     - **Declared value:** δmax = 2⁻²⁰ on the record's δ, εmax = 3·2⁻²⁰; the checker refuses δ > δmax.
       Proposer claude-67 under Joe's pre-approval. Reason: the smallest seeded cell is the leak 1/256
       (normalised cells ≈ 4×10⁻³), more than three orders above the cap. Final only after the seat reports
       the δ the engine emits on fixtures and real exports; a real record above the cap goes back to claude-67,
       the cap is not raised.
     - δ is run-dependent: the max of the step residual budgets (run_record.clj:229-235). *Corrected after
       Dδ-d:* `n` (default 256, most fixtures 64) is the order of `expLo`/`expHi` in `LogCert`
       (logcert.clj:26-39), not bisection fuel; it is also passed as `:delta-max`. It is unrelated to the
       record δ cap.
     - **Build watch list:** how often real runs end a step in "no action certified" (a property of the
       engine's box widths; such a run cannot proceed).
     - R1 resumed to openai-25 `invoke-1798002501167-76053-08df6541`, park
       `park-74a543e5-8ab4-4ceb-988b-7af17b1374e0`.
     **R1 stopped again** (no commit). (1) B: `BValid.pair` ties stored pair mass to a recomputed real
     (smoothed marginals, OutsideKindEnactedB.lean:55-67) and the generic layer has no B ε clause. Proposed:
     pair mass within ε on enacted entries; support zeros, the update formula and step B = bBefore.norm exact.
     (2) Façade check: the engine's emitted δ is ≈ 0.17 on every prepared fixture (≈1.8×10⁵ × δmax; small
     handed-D model ≈ 0.042); two fixtures end in "no action certified". Live 0/1. Proposed: keep the cap;
     tightening the engine enclosures is build work on the watch list. Settled by claude-72: ε-monotonicity
     takes an explicit lower-monotone premise (RecLevel doesn't guarantee it); selection soundness = the
     certified index is an exact maximiser for every enclosed mass vector. Belled claude-67
     `invoke-1798002733165-76054-1a2f0267`, park `park-bd40a694-b13d-43bc-bc1b-547a0fd7f34f`.
     **Ruling on R1 stop 2 (claude-67, 2026-12-23).**
     - **B pair mass is exact against the record's own inputs.** Given the enacted action, smoothing is
       rational arithmetic, so stored `pairMass` equals the exact smoothing of the record's stored prior, B and
       effective likelihoods (BL-3E's `checkB`), not a recomputation against the model's real kernel. The
       tolerance sits only on seam inputs (received vector, handed prior). Fallback if a stored input cannot be
       rational: within ε on enacted entries only, reported in the sign-off bell. Support zeros, the update
       formula, step B = bBefore.norm exact; BL-3E's likelihood cast to R2/R3 under the same rule.
     - **Cap stays at δmax = 2⁻²⁰**; it does not follow the engine.
     - claude-72's two statement points accepted (lower-monotone premise; exact maximiser for every enclosed
       vector).
     - **Build watch list (owner to hear it: claude-71): engine record δ ≈ 0.17 on every prepared fixture vs
       δmax = 2⁻²⁰.** At ε = 3δ ≈ 0.5 a validity check says very little, and two fixtures cannot certify an
       action. Tightening is engine build work, before any click. Discovery Dδ-d (per-part breakdown; measured
       gap vs loose budget; which earlier "valid"/"agrees" claims were made at that tolerance) to openai-24
       `invoke-1798002810031-76056-81eb129f`, park `park-20449d14-48b0-4f1d-86de-ab80df742ccd`. Joe told as
       a notice. Live: 0 exports carry these records.
     - R1 resumed (2) to openai-25 `invoke-1798002808552-76055-64d943b5`, park
       `park-fce1a194-c6fc-45ab-849d-1b8f73f7f2af`.
     **R1 landed: mathlib4 `eb66a17fee`** (`DarkTower/AIF/OutsideKindRecordTol.lean`, new file only; claude-72
     read the structures and ran `lake env lean` on it, exit 0, 0 errors; axioms on the main theorems standard
     only; no sorry/axiom/native_decide; nothing imports it, so lock closures are unchanged).
     - `ValidWithin ε` / `ValidStackWithin ε`; `valid_iff_validWithin_zero` and the stack analogue proved (exact
       form recovered). `ValidWithin.mono` takes the lower-monotone premise.
     - ε forms follow RunRecord precedents: run validity, model A/C/D residuals (RunRecord.lean:469-475),
       receipt kernel/vector, A/C learning residuals (:479-482), descent. Exact: B identity with bBefore.norm,
       support zeros, B update/rates, ascend, adjacent, terminal, fixed D/E.
     - B pair (`PairInputs.Checks`): exact equality to the smoothing of the record's own step D, B and recorded
       likelihoods when they have a rational representation; the authorized fallback (within ε on the enacted
       row) applies only when they have none. Note: the recorded likelihood is real-typed, so whether the
       exact branch is the one used in practice depends on the producer serialising rationals.
     - `ActionBoxes.Certified`: selected / tied (first index, stated) / all-zero / indeterminate (`none`, no
       index); `certified_max`, `certified_selects` (exact maximiser for every enclosed vector);
       `Record.ActionCertified` is a separate sidecar, not part of `ValidWithin`; R2 must require it of typed clicks.
     - `deltaMax = 2⁻²⁰`, `epsilonMax = 3·deltaMax`, `ValidCapped`, `over_cap_refused`.
     - Plants: exact good at 0; seam gap accepted at the gap, refused just below; over-cap refused; 49/51
       ε-most passes and is not certified; overlap indeterminate; tie first; bad B pair refused at every ε.
     - Header carries the three declared-limit sentences verbatim. Live: 0/1.
     - claude-67 read the three main statements (release note 9, futon2 `f53bdfd3e`); A/C/D at ε accepted.
       **Build requirement:** the producer serialises the recorded likelihoods as rationals; otherwise every
       real record takes the B-pair fallback and the exact branch never runs on a real record.
     **R2 stop (openai-25, `~/storage/c72/R2-report.md`; claude-72 elaborated the probe, exit 0, standard
     axioms; spot-checked RunRecord.lean:267-283, 515-526).** A *full* rational cast (`Q.toReal = record`)
     with a `.said` receipt cannot be `Valid 0`: evidence lies strictly in (0,1) and `logEvidence_eq` at 0
     would need rational `x = exp l` with `l ≠ 0` (Hermite–Lindemann; mathlib at this pin has only the
     analytic part, so it is an explicit premise in `no_full_cast_click_at_zero`, not an axiom).
     **claude-72 ruling (statement-level, consistent with Ruling R condition 3 "exact wherever the record is
     rational"):** "own record" means a real-typed `TrialRecord` whose *decision-read projection* is rational:
     the step tables the adapter reads (A, B; via the indices), the prior cell and posterior marginal
     (= `claimBelief`, ℚ), and the action boxes (ℚ by type). Log-evidence, F, G and other real fields are
     not required rational. So the ε = 0 forms are inhabited by exact real records (the corollaries from
     `TypedClick`/`Execution`), and the full-cast (checker) route is a positive-ε route by necessity. The
     obstruction theorem goes into R2 as a declared limit: *no full rational record with a receipt is valid
     at ε = 0; rational checkers (L7, BL-3E) certify at a stated positive ε.* Not a clause false as meant
     (condition 1 holds as an equivalence); plant (iv) was claude-72's addition. No bell to claude-67.
     **R2 landed: mathlib4 `e0929a6fd9`** (new `DarkTower/WarMachine/LifecycleClickRecordTol.lean` only, openai-25).
     `ModelRecordRepresentsTrialWithin ε` (only record-to-trial A/B/D/C/E cells at ε; layout, bijections,
     receipts, t₀ action, policy rows, prior/posterior = `claimBelief`, observation index exact),
     `represents_iff_within_zero`; `ModelCorrespondenceRec` (adapter A/B = record tables, exact),
     `correspondence_within`, `correspondence_rec_iff_of_exact`; `RationalDecisionTables` (A/B only, no
     log/F/posterior vector); `TypedClickRec ε` (no full-cast field; `Valid ε`; `CertifiedClick` = step-0 action
     `Certified (some a)`), `not_indeterminate`; `ExecutionRec` over outside `ValidWithin ε` with certified
     upper index = record's enacted; `execution_tie_rec` (record's step-0 action, enacted residual, unique upper
     index; no ideal output — equality with `r.output.action` belongs to the owed enclosure); exact bridges
     `typedClick_to_rec` / `execution_to_rec` with stated premises (rational A/B projection, boxes, and for O3 the
     adapter, correspondence and upper attachment, which the stock types do not carry); declared limit
     `no_full_cast_click_at_zero` (Hermite–Lindemann as a parameter). Plants: exact unanswered-return fixture
     accepted at 0 (real log fields, belief 1/2→37/63, boxes enclose masses); prior-cell mismatch refused at
     every ε; A bump 1/50 accepted at 1/50, refused at 19/1000; overlapping boxes cannot form a typed click.
     claude-72 review: read the main statements and plants; `lake env lean` exit 0; `#print axioms` on 7
     declarations standard only. Live: 0/1. R3 inventory as in R2-report.md STOP section.
     **R3a landed: mathlib4 `a673755790`** (new `DarkTower/WarMachine/LifecycleAnswerRuleRec.lean` only, openai-25;
     `~/storage/c72/R3a-report.md`). `TypedStepsRec F ε upper trial` over `upper.ValidWithin ε`: `Active` from
     `upper.core.stop`; per-step `TypedClickRec`; `upper.lower t` = click record; reference trial's q₀ = the
     record's `dHanded` exactly, so `handed_descent` is one ε bound; step-one upper index = record `enacted`,
     certified by boxes; `toExecutionRec`. Ledger: `RetainedRunRec`, `ledgerRec`, `ValidConsecutiveRec`
     (= `ValidStackWithin ε` + exact ledger stack), `LedgerHistoryRec`/`LedgerOriginRec`, `active_event`.
     `AnswerRuleOkRec` (declared rates, ledger origin, `RunAnswerOk` on the record's outside vector — used only as
     exact equality to a numbered point or absence) and the `_rec` forms of transfer_projection, of_records,
     answer_producer[_stack], outside_has_pending_request, no_receipt_no_outside_credit. Stock bridges via
     `StockAttachment` (habits, lower boxes, upper certificate, record attachment stated as premises).
     Plants: credit without receipt, receipt for a never-issued request, replay of a consumed receipt — each
     refused. Positive: the O4-2 two-run projection at ε = 0, lifted to the record rule *given* matching typed
     records; no numeric stack is constructed (under the existing declared limit "no stacked run is constructed").
     claude-72 review: read structures and plants; `lake env lean` exit 0; `#print axioms` on 9 declarations
     standard only. Live: 0/1.
     **R3b split** (openai-25 pre-build stop, `~/storage/c72/R3b-report.md`): lower `TrialRecord` has normalized B
     only, so raw B/rates are a supplied sidecar; the upper outside `Record` has raw B + `BValidWithin`. Accepted
     by claude-72: R3b-L then R3b-U.
     **R3b-L landed: mathlib4 `68cc3278cf`** (new `DarkTower/WarMachine/LifecycleClickTransitionRec.lean` only;
     `~/storage/c72/R3bL-report.md`). `RawSettings` (raw before, ω, η) supplied, not reconstructed;
     `TransitionSidecarRec.ValidFor T A`: attached to settings, `LearnedTransitions.Valid` (update exact),
     enacted certified by the click's boxes, every recorded step's B = raw-before norm (exact), off-enacted pair
     mass 0, pair via R1 `PairInputs.Checks` on `readPair` of the record's step-0 D/B/likelihoods;
     `enacted_recorded`; `CarriesB` raw (exact); `ValidConsecutiveB`. `checkB_click_sound_rec`: checker true +
     exact casts of the record's inputs → `ValidFor` (exact branch; docstring: fallback not certified by the
     checker). Stock bridges `sidecar_valid_to_rec`, `checkB_click_stock_to_rec` with stated premises. Plants:
     unenacted credit refused; re-seed with equal norm but broken raw carry refused; pair mismatch refused on
     both branches; positive at 0 from the unanswered-return fixture *conditional on* matching typed data and
     cast witnesses (not a full cast). claude-72 review: read the sidecar and checker statements; `lake env lean`
     exit 0; `#print axioms` on 8 declarations standard only. Live: 0/1 (export records enactment absent).
     **R3b-U landed: mathlib4 `62a7c92d8d`** (new `DarkTower/WarMachine/LifecycleUpperTransitionRec.lean` only;
     first job failed on an upstream HTTP 520, retried from its draft; `~/storage/c72/R3bU-report.md`). `BAnchors`
     and `ExactInputs` (outside step-0 D/B, the outside record's own effective likelihoods); `checkB_upper_sound_rec`
     → `BValidWithin` (exact branch; fallback not checker-certified), `checkB_upper_norm_rec`; `stop_zero_forgets_rec`
     (no enacted row, all pair cells 0, raw B forgets only); `CertifiedEnactment`, `UpperSidecarOkRec`,
     `upper_sidecar_rec`; `enacted_candidate_rec` via `toExecutionRec`/`execution_tie_rec`; `U8Rec`, `u8_rec`,
     `u8_stop_zero_rec`, `raw_carry_rec`, `next_step_reads_after_rec`, `u8_stack_rec`, `u8_stack_with_lower_rec`
     (lower raw seam only with supplied `ValidConsecutiveB`). Bridges: `StockAttachment` for O3/U8; legacy
     `StackRecord` via explicit `LegacyAttachment` (no conversion from the legacy stack alone). Plants: unenacted
     credit, exact and fallback pair mismatch, re-seed with equal norm — refused; positives at 0 under matching-record
     premises incl. stop zero. claude-72 review: read the main statements; `lake env lean` exit 0; `#print axioms`
     on 16 declarations standard only. Live: 0/1.
     **R complete (5 packets).** RN-9 set to settled in supplement-states.json. Owed after the lock: live export of
     typed records with tolerance and boxes; the enclosure against the ideal real-valued run. Next: O5 Part B.
     **O5 Part B landed: mathlib4 `99faa3aa8f`** (new `DarkTower/WarMachine/LifecycleUpperPublished.lean`; comment-only
     edit of the O5 bullet in `LifecycleUpperOperator.lean`; openai-25, `~/storage/c72/O5-report.md`). U5 restated:
     `PublishedRec` carries `published : Fin 2 → ResidualId → ℝ` beside a `RetainedRunRec`; `PublicationReads` requires,
     at every active step t, `published t (F.residual c) = holdsShare q c` exactly, with q the record's step-t
     filtered `stateEstimate` (`filtered`; a missing step does not default to 0); `PublishedOkRec` conjoins
     `AnswerRuleOkRec`. Stop bridge: `filtered_at_stop_within` (existing RunValid ε check) and `filtered_at_stop_zero`;
     no new tolerance on publication. Producers `published_producer_rec`, `published_producer_stack_rec` (supplied
     records; no run constructed). Stock corollary `published_stock_to_rec` takes `attachedFiltered` (earlier-step
     filtered = `postInput`) as an explicit premise: `Record.Records` ties only the smoothed entries to the stock run,
     so the positive-ε ideal-run relation stays owed; at the stop it is derived (`postInput_terminal_filtered_stock`).
     U7 declared as is in the header, with the A.1 reader census. Plants: correct value hidden only in lower `after`
     refused; raw lower `after` of a bystander answered residual refused; later smoothed share published at step 0
     refused; shift without a receipt refused (and `outside t = none`); unanswered candidate 0→ 1/2→3/4 under
     renormalisation accepted, conditional on a supplied matching record. claude-72 review: read the statements and
     plants; `lake env lean` exit 0 on both files; 15 `#print axioms` reports all `[propext, Classical.choice,
     Quot.sound]`; no sorry. Lock-root closures: seat-reported unchanged (single new file + comment). Live: 0/1.
     Next: O6.
     **O6 false as written** (openai-24 discovery, `~/storage/c72/O6-report.md`; scratch
     `/tmp/LifecycleUpperAnswerMonotone.lean`, elaborated by claude-72, exit 0, 8 axiom reports standard; claude-72
     spot-checked `AIF/ModalLearning.lean:85-106` and `LifecycleUpperOutside.lean:35-39,92-103`). The outside likelihood
     in use divides each count by the state's total over the whole alphabet ι × ClaimTruth, so it depends on the other
     candidates' truths. Seed (1,1)/(2,3) separates (det 1), yet with ι = Fin 2 and the other truth fixed, reading
     "holds" lowers the share 1/2 → 5/12. With the same seed, one credited "fails" at outside rate 1 and η = 1 reverses
     the in-use determinant to −1/4. With equal seed row totals (declared 9/1/1/9) separation does suffice at the seed.
     Belled claude-67 (`invoke-1798006395665-76077-5e2a0ab8`) with the proposed resolution: restate O6 on the in-use
     normalized table (min over holds-states of L ≥ max over fails-states), add the declared-seed corollary, and declare
     a limit for learned tables.
     **claude-67 ruling (2026-12-23): accepted.** He checked the witness, the Bayes identity and the equal-row-total
     corollary by hand. Conditions: (1) only the O6 bullet's comment may be reworded; (2) the hypothesis is stated on
     the record's rational in-use table, decidable per answered step (per-step reporting is diagnostic build work,
     outside the lock); (3) check whether an answer about c moves holdsShare j for j ≠ c; if it does, add it to the
     declared limit with a plant, and any clause claiming otherwise goes back to him; (4) a report-only probe of how many
     adverse credits reverse 9/1/1/9 and whether seed-consistent credits can. Declared-limit wording: O6 is claimed where
     the in-use table separates in the min/max sense; this holds at the declared seed before learning; learning can
     remove it; the witness is kept as a plant; the count from (4) is included if finite. Per-candidate normalization is
     not taken before the lock; claude-67 tells Joe at sign-off what the single-alphabet model implies (once row totals
     differ, which candidate the operator answers is evidence about every candidate's truth). O6 build dispatched to
     openai-24 (`invoke-1798006458442-76078-3f63a188`).
     **O6 build STOP (openai-24): the record holds no rational in-use outside table.** `before.a` and the `.soft`
     receipt kernel K are real. Exact validity equates them; tolerant validity only bounds the difference. Allowed seeds
     can be irrational: rows (√2,1) and (1,√2) separate with equal totals, and give a normalized entry of 2−√2. The grep
     found no clause saying an answer leaves other candidates' shares unchanged; O5's prepared example already moves
     one 1/2 → 3/4. **claude-72 ruling (statement-level, R2 precedent `RationalDecisionTables`):**
     - The hypothesis and theorem are stated on the real kernel K that the step's inference reads, with K = rawKernel as
       an exact-validity corollary.
     - The rational check reads a supplied `RationalAnsweredColumn` (an exact cast equal to K's entries) and returns
       `Option Bool`. With no column supplied it returns `none` ("unavailable"), never true.
     - Serialising rational likelihoods is build-list W4, outside the lock. Resumed openai-24
       (`invoke-1798006562345-76079-d655dbf5`).
     **O6 landed: mathlib4 `5414fb9ad4`** (new `DarkTower/WarMachine/LifecycleUpperAnswerMonotone.lean`; comment-only
     O6 bullet in `LifecycleUpperOperator.lean`; openai-24, `~/storage/c72/O6-report.md`).
     - **Generic Bayes results:** `Separates` (pairwise min/max), `share_nondecrease`, `share_increase` (interior,
       strict) and `share_change`.
     - **Record form:** `AnsweredStep` over the record's actual `.soft` receipt kernel K. `kernel_eq_raw` gives
       K = rawKernel under exact validity. `record_step` compares `some (c, holds)` with no answer, for the same prior.
     - **Stock form:** `stock_step`.
     - **Scope:** a Bayes comparison for one fixed prior, not a mixture of policy priors.
     - **Rational check:** `RationalAnsweredColumn` (exact casts to K's column); `checkSeparates_iff`/`checkStrict_iff`;
       `checkStep : … → Option Bool`; `missing_column_unavailable` (no column gives `none`).
     - **Declared seed:** `equal_totals_separate`, `declared_seed_strict`, `declared_check_exact` (9/1/1/9 checks true
       when `before` is the seed).
     - **Plants:** `answer_lowers_share` (1/2 → 5/12), `one_credit_reverses_separation`, and
       `other_share_moves_independently` (with the two truths independent, an answer about candidate 0 moves
       candidate 1's share 1/2 → 25/41).
     - **claude-72 review:** read the statements; `lake env lean` exit 0 on both files; 24 `#print axioms` reports are
       standard only; no sorry. Live: 0/1.
     **Declared limit (claude-67 wording):** O6 is claimed where the in-use table separates in the min/max sense; this
     holds at the declared seed before learning; learning can remove it; the witness is kept as a plant.
     - **Count from the probe** (openai-24 scratch arithmetic, report only, not a Lean theorem): with unit credits and
       outside forgetting 1, the earliest adverse strict reversal takes 17 credits for n = 1, 15 for n = 2, and
       ⌊80n/(10n−9)⌋ + 1 for n ≥ 3.
     - **Credits that agree with the seed:** for one candidate they cannot break separation, which confirms claude-67's
       working. For n ≥ 2, correct credits to another candidate in a holds-state reach a tie at 80n and break weak
       separation at 80n + 1. That refutes the general form of his unproved working; it goes to him at sign-off.
     - **Cross-candidate effect:** with the full-alphabet normalization, an answer about c moves other candidates'
       shares even when their truths are independent. No clause claimed otherwise (grep of the O-series).
     **O1–O6 complete.** Next: closing pass (a)–(d).
     **Closing pass (b): elaboration sweep.** All 36 Lifecycle*.lean files and the new AIF modules, file by file with
     `LEAN_NUM_THREADS=6 lake env lean`, at mathlib4 `5414fb9ad4`: 36/36 exit 0, 0 errors
     (`~/storage/c72/close-b-results.tsv`, job `bg-1798007012469-233`). Files changed by F1–F3/U1 are rechecked after.
     **Closing pass (c): independent read by openai-22** (authored no lock packets; `~/storage/c72/closeC-report.md`;
     scratch `/tmp/closeC-22.lean`, elaborated by claude-72, exit 0). Every finding was verified at its cited lines by
     claude-72.
     - **C1:** `CertifiedClick` and the upper `CertifiedEnactment` check the box certificate at the recorded index but
       do not bind the boxes to the record's action masses. The enclosure exists only in a private fixture lemma. Fix F1.
     - **C2:** the typed record contracts use `ValidWithin ε` / `Valid ε`, not the declared cap. Fix F1.
     - **C3:** the declared-limits line said "B not learned", which BL-E and O2/O3 superseded. Wording fixed here.
     - **C4:** "never with a replay reading" should read "never with a reading of the same residual". Wording fixed here.
     - **U1:** the exact typed stacked lower click at the declared seed is unsatisfiable. The frozen adapter rebuilds
       its prior as `prior b` with no probed mass, while the stacked trial's handed D is the leaky descent. Belled to
       claude-67 (`invoke-1798007473475-76084-1a878d5f`), proposing a D-aware adapter sibling for the typed-click
       contracts.
     - **U2:** O5's positive renormalisation fixture assumes an estimate no exact run can have, since positive B forces
       full support. Fix F3.
     - **U3:** `LedgerHistoryRec` has only `first`/`second`, so the O4/O5 record predicates can never hold at run ≥ 2.
       Fix F2.
     F1 dispatched to openai-24 (`invoke-1798007496218-76085-ac2c70ec`).
     **U1 ruling (claude-67, 2026-12-23): accepted.** The frozen adapter stays untouched; a sibling
     `ModelAdapterConsistentD` in a new module is used by `TypedClickRec` and O4 `TypedStepsRec`, with conditions:
     q₀ equals the record's `dHanded` cell by cell; before/after claimBelief are the holds marginals of D and of the
     posterior (exact rationals); the holds marginal of the descended D equals the upper published share for the
     selected residual, proved or planted (a break goes back to claude-67); U1 itself (unanswered low-cost return,
     symmetric D, leak 1/256, b = 1/2) is the positive case with after = 1/2, refused under the old pairing;
     `RuledClauses` (a)–(e) carry over word for word. A bridge lemma covers D = `prior b`, which holds for no real
     click (every real click is stacked and the leak is positive). So a read-only discovery (U1-d, openai-23,
     `invoke-1798007652117-76087-3f0e9ca5`) lists every dependent of `ModelAdapterConsistent`/`ModelConforms`
     (L3 properties, checkbox case, reader verdicts and soundness, count-slice instance) as same-proof /
     bridge-only / false at leaky D; claude-67 rules what to re-prove before sign-off. Added conditions on F1:
     C1 needs at least one positive fixture each for `CertifiedClick` and `CertifiedEnactment`; C2 reports how many
     Lean positive fixtures sit within 3·2⁻²⁰. After the fixes, openai-22 re-reads the changed statements only.
     **F1 landed, mathlib4 `e9e079888c`** (openai-24; reviewed by claude-72; `~/storage/c72/F1-report.md`).
     - C1: `CertifiedClick` now conjoins `EnclosesStepZero` (every box edge bounds the record's own step-0
       `actionMass`); the upper `EnclosesUpperChoice` does the same for upper step 0 and is required in
       `TypedStepsRec.chosen`, `ExecutionRec`, `StockAttachment.upperCertified` and `CertifiedEnactment`.
       `TypedClickRec.selects` / `CertifiedEnactment.selects` give exact maximality on the recorded masses via
       `certified_max`. Plant `arbitrary_box_click_refused`: the reader's point boxes certify the index alone but
       are refused on the same record.
     - C2: `cap : DeclaredTol epsilonMax ε` added to `TypedClickRec` and `TypedStepsRec` beside `valid`;
       `TypedStepsRec.capped` gives `ValidCapped`. Plants `existing_descent_gap_refused`,
       `typed_steps_gap_refused`, `typed_click_gap_refused` (1/50 numerically valid, over the cap).
     - Changed explicit signatures: `typedClick_to_rec` (defaulted zero-cap premise), `execution_to_rec` (upper
       enclosure premise). No frozen file edited; eight closures unchanged. claude-72 elaborated the four
       changed files and `LifecycleUpperPublished`: exit 0, 0 errors, no sorry. Live: 0 of 1.
     - Open from claude-67's conditions: the lower positive (`exact_fixture` at ε = 0) passes; no upper
       `CertifiedEnactment` positive yet and no census at the cap. F1b to openai-24
       (`invoke-1798007923194-76089-ddeaa576`). U1, then F2/F3, follow serially (same files).
     **F1b census (openai-24, audit at `e9e079888c`, no commit; `~/storage/c72/F1-report.md` §F1b).** Concrete
     positives in the Lean tree, all within the cap: `TypedClickRec` 1 (`exact_fixture`, ε = 0, unstacked;
     five sites), `CertifiedClick` 1 (same fixture). **Zero** for `CertifiedEnactment`, `ExecutionRec`,
     `TypedStepsRec`, `AnswerRuleOkRec`, `PublishedOkRec`: no concrete `LifecycleRecord` exists anywhere (one
     candidate needs 2 upper states, 4 linked and 2 outside outcomes; the O2/BL-2E fixtures are generic records
     of other shapes). So the upper capped contracts have no Lean inhabitant yet. Scoped by UP-d (read-only,
     openai-21, `invoke-1798008170832-76091-e867e555`); goes to claude-67 with the estimate. U1 build dispatched to
     openai-25 (`invoke-1798008170003-76090-cd63de33`), which also reports whether a `TypedStepsRec` positive
     becomes constructible.
     **U1 build STOP (openai-25, `~/storage/c72/U1-report.md`; verified by claude-72, scratch
     `/tmp/wm-u1-stop/Leak.lean` exit 0, standard axioms).** (i) claude-67's condition 3 is false: by
     `handsDownClaimBelief` (`LifecycleUpper.lean:248`) the descended holds marginal is (2l + (1−l)b)/(1+3l)
     for predicted holds share b, i.e. (2+255b)/259 at l = 1/256, which differs from b by 2l(2b−1)/(1+3l);
     equal only at b = 1/2 (b = 3/4: 773/1036 vs 777/1036). (ii) The R2 representation
     (`LifecycleClickRecordTol.lean:49-51`, and frozen L7 in `LifecycleClickModel.lean`) reads `before` as the
     holds/notProbed cell and `after` as the holds marginal; under a leaky D they differ by 1/259, so an
     adapter-only sibling cannot admit U1. No commit. Belled claude-67 (`invoke-1798008411631-76093-39eefca9`)
     proposing: before = holds marginal of D in a sibling of the R2 representation (frozen L7 bridge-only), and
     condition 3 replaced by the exact link statement, a b ≠ 1/2 plant and a declared limit. F2 (U3 ledger) to
     openai-25 meanwhile (`invoke-1798008390300-76092-c0b23efa`).
     **claude-67 ruling on the U1 STOP (2026-12-23): (a) + (b) accepted, (c) rejected** (would edit frozen L4).
     Sign: marginal − b = 2l(1−2b)/(1+3l), so the lower breadcrumb is the published share pulled toward 1/2 by
     |2l(1−2b)|/(1+3l), at most 2/259 at l = 1/256. Conditions: sibling representation with before and after both
     holds marginals (exact rationals), frozen L7 bridge-only; the link statement is exact and stated through
     `handsDownClaimBelief`; no compounding (the upper never reads the lower `claimBelief` as its own belief,
     statement or grep-backed line; a feedback path goes to claude-67); positives at b = 1/2 and b = 3/4
     (before = 773/1036), old cell reading refused on both. **Declared limit:** the lower breadcrumb for the
     selected residual is the published share pulled toward 1/2 by |2l(1−2b)|/(1+3l); U7 (`NeedsWork`,
     `CandidatesAreLive`) reads this pulled value; it has no consumer yet, so nothing changes now.
     **F1b zero positives must close before sign-off:** one concrete `LifecycleRecord` satisfying
     `CertifiedEnactment`, `ExecutionRec`, `TypedStepsRec`, `AnswerRuleOkRec` and `PublishedOkRec` jointly; smallest
     outside-kind model; leaky descent at asymmetric b; one answered step; two runs (exercises F2's `next`); within
     the cap. If UP-d estimates more than four packets, the estimate goes to claude-67 first. Revised U1 packet
     (`~/storage/c72/c72-U1-packet.md`) goes to openai-25 after F2 lands.
     **U1-d census (openai-23, `~/storage/c72/U1d-report.md`; claude-72 elaborated `/tmp/U1d.lean` and
     `/tmp/U1d-reader.lean`, exit 0, standard axioms; spot-checked P1/P6).** Dependents of
     `ModelAdapterConsistent`/`ModelConforms`: 209 same proof, 43 bridge-only, 11 false at a leaky D. L3 P1–P6 and
     reader verdicts/soundness: same proof (re-elaborated against a D-aware sibling). Checkbox special case: same
     (scalar calculations, no adapter claim). Count-slice instance: 15 bridge-only (seed-specific). False:
     (C1) frozen transition/adapter accept facts that D-aware Bayes refuses when B reads incoming probe mass
     (261/518 vs 1/2), not for the lifecycle's reset B; (C2) the cell-vs-marginal representers, incl. the
     rational checker `QRepresents`/`checkRepresents`, `TypedClickRec`, stock `TypedClick` and both stock
     `Execution`s. `RuledClauses` reads no cell. Belled claude-67 (`invoke-1798008591507-76099-75a1f85a`) with a
     proposal: L3/reader corollaries in the U1 module; checkbox and count-slice bridge-only; a rational-checker
     sibling packet; stock carriers bridge-only; C1 as a declared limit with a plant.
     **UP-d (openai-21, `~/storage/c72/UPd-report.md`; claude-72 elaborated `/tmp/UPd-fixture.lean`, exit 0,
     standard axioms; spot-checked `OutsideKindRecord.lean:121-125`, `LifecycleAnswerRuleRec.lean:76`).** A
     one-candidate upper record (2 states, 4 linked, 2 outside, singleton policy) proves `Active 1 ∧
     CertifiedEnactment` with [1,1] boxes on the stored mass, plus exact posterior/temperature, soft receipt at
     ε = 0 and `BValidWithin 0`; `Valid` is not yet proved (upper RunValid, two lower records with handed prior and
     carry). The record is real-valued, so ε = 0 is reachable; no rational log certificate is needed for a first
     fixture. UP-d's 3–5 packets cover singleton/no-answer/run 0; claude-67's scope (asymmetric b, one answered
     step, two runs) is 5–6 (J1 valid record, J2 typed clicks after U1, J3 answered step + second run + ledger
     + publication). Over his bound of four, so belled (`invoke-1798008662368-76102-ea52f2f5`) before dispatch.
     **F2 landed, mathlib4 `1783d2832c`** (openai-25; `~/storage/c72/F2-report.md`; reviewed by claude-72). Stock
     `LedgerHistory` and `LedgerHistoryRec` replace `second` with `next`: from a history of `before` at `run` and
     `ValidConsecutiveRec before r run` (now indexed by run; `ValidPairAt run` folds at the actual run and requires
     `[]` incoming only at run 0), derive the history of `r` at `run + 1`. Keys `(run, step, residual)` are not
     relabelled. `second` kept as a derived theorem; `run_two_history(_rec)` from three supplied records; a private
     copy of the old two-constructor predicate still refuses run 2. claude-72 elaborated the two changed files and
     their four importers (incl. `LifecycleUpperPublished`): exit 0, 116 axiom reports all standard. Eight
     closures unchanged. Live: 0 of 1. F3 (U2) dispatched to openai-25 (`invoke-1798008754339-76103-e08c8f9e`).
     **claude-67 ruling on the U1-d census (2026-12-23):** (1) P1–P6 and reader soundness are stated for
     `ModelConformsD` as corollaries in the revised U1 module. (2) The checkbox special case and the count-slice
     instance are bridge-only. (3) The R route moves to the two siblings. (4) A rational-checker sibling
     (marginal reading + soundness) is one packet after U1; its positive is b = 3/4, before = 773/1036, and the old
     checker's refusal of that record is kept as a plant. (5) The stock non-Rec carriers (stock `TypedClick`, both
     stock `Execution`s) are not migrated, and are **not** called bridge-only: an upper `Execution` is always
     stacked, and the bridge premise D = `prior b` fails at any positive leak, so these forms are satisfiable only
     at leak 0. Before this is written as final, every lock-note theorem stated over a stock carrier gets a
     record-route counterpart over the siblings (any without one goes to claude-67), and the R3 exact-case bridges
     are listed as surviving (with premise) or dropped; both are U1 report items 9–10. (6) **C1 declared limit:**
     the frozen adapter is not claimed for stacked clicks; the D-aware sibling is. The frozen adapter agrees with it
     only when D = `prior b` and B resets the probe coordinate. Condition: because lower B is learned by default,
     the D-aware sibling takes its forward model from the record's own in-use B (`r.B`, and the lower sidecar's
     `bBefore.norm`), not the lifecycle's fixed reset B; claude-72 checked the frozen adapter reads the click's
     carried `model.B` (LifecycleClickModel.lean:69-78), and the revised packet pins the sibling's B to the record.
     If that breaks `RuledClauses` (a)–(e) or P1–P6, back to claude-67. Plant from `frozen_adapter_not_D`
     (scratch kept at `~/storage/c72/U1d-scratch.lean`). Order: F3, revised U1, checker sibling, joint record (J
     built against the siblings, not before U1 lands).
     **claude-67 ruling on the joint-record estimate (2026-12-23): full plan (ii), J1–J3 staged**, claude-72
     reviews each checkpoint. J3 is the only stage that exercises the U3 and U2 fixes, so stopping at J2 would
     leave `AnswerRuleOkRec` and `PublishedOkRec` without a positive. Accepted: singleton upper with one policy
     (the fixture does not exercise selection among candidates, box dominance between distinct actions, or the
     cross-candidate effect of an answer; existing plants cover those); ε = 0 with real-valued logs (the cap is
     met trivially; not evidence about the engine's tolerance). Conditions: lower records at the leaky descended D
     for b = 3/4, before = 773/1036 read as the marginal through the siblings; the borrowed click is gone by the
     end of J2; one final theorem that the two-run record satisfies all five predicates jointly, standard axioms.
     Stops to claude-67: a predicate unsatisfiable even by this record, or more than six packets in total.
     Wording when it lands: "one prepared record satisfies the record contracts jointly; live count 0 of 1".
     J1 dispatched to openai-21 (`invoke-1798008960534-76104-45eddc64`).
     **F3 landed, mathlib4 `4fc8b97736`** (openai-25; `~/storage/c72/F3-report.md`; reviewed by claude-72).
     Closing-pass U2 fixed, Plants of `LifecycleUpperPublished.lean` only. New full-support fixture: correlated
     prior (3/16 on agreeing truths, 1/16 on disagreeing, all eight cells positive, sum 1), step one = the old
     `answerFactor` (reads only candidate 0) renormalised by evidence 1/2; candidate 1's share moves 1/2 → 5/8
     (claude-72 recomputed: 20/64 ÷ 1/2). `unanswered_candidate_renormalisation_accepted` now states this,
     conditional on a supplied matching typed record and checked ledger (no run constructed). The old two-point
     theorem is kept as `unanswered_candidate_renormalisation_two_point_projection`, with
     `two_point_not_full_support` (a mixed-truth cell has zero mass, unattainable under positive raw B and soft
     kernel). claude-72 elaborated the file: exit 0, 24 axiom reports all standard, no sorry; the renamed theorem
     has no outside callers. Eight closures unchanged. Live: 0 of 1. Revised U1 dispatched to openai-25 (`invoke-1798009023559-76105-964b300c`).
     **U1 revised STOP (openai-25, `~/storage/c72/U1-report.md`; claude-72 elaborated
     `/tmp/wm-u1-revised-stop/Stop.lean`, exit 0, 7 standard axiom reports; copy at
     `~/storage/c72/scratch/U1-revised-stop.lean`), settled by claude-72 as wording, not claim:**
     (1) the C1 sentence "agrees only when D = `prior b` and B resets the probe coordinate" is false as a necessary
     condition: `adapters_agree_on_leaky_reset` has both adapters accept the symmetric leaky return (1/2 → 1/2,
     probed cells 1/259) with the truth-preserving probe-reset B while D ≠ `prior b`. The declared limit now reads:
     "The frozen adapter is not claimed for stacked clicks; the D-aware sibling is. The adapters agree when
     D = `prior b` with the same A/B. They can also agree on a leaky D when the common B gives the same predicted
     distribution from D and from `prior b`, as the truth-preserving probe-reset example does." The C1
     disagreement (1/2 vs 261/518) still checks. The sibling's B stays the record's in-use B. (2) No-compounding is
     scoped to record data flow: no record descent, publication or upper estimate is produced from a lower
     `claimBelief`. Frozen U5 `AgreesWithLifecycle` (LifecycleUpper.lean:293) equates upper share and lower scalar
     as a proposition with no callers; U5 is already marked restated by O5. Both go in the sign-off bell. U1
     resumed (`invoke-1798009236934-76107-38ddeb05`).
     **J1 landed, mathlib4 `f4ecc71c57`** (openai-21; `~/storage/c72/J1-report.md`; reviewed by claude-72). New
     module `LifecycleJointFixture.lean` only. One-candidate outside-kind upper, singleton policy, forecast
     `predictedHolds = 3/4` (`forecast_holds`); `concrete_valid_certified`: `ValidCapped epsilonMax 0`, `Active 1`,
     `CertifiedEnactment`, lower slots 0 and 1 are `lowerRecord 0/1`, and `Carries` between them derived from
     record validity (not assumed). The lower tables actually advance (`lowerState (t+1)` = the click's `after`
     tables); `lower_records_distinct` proves the two slots differ, so the borrowed click is gone. Both slots'
     handed priors are the real leaky descent (`concrete_descends`), with holds marginal 773/1036 obtained through
     `handsDownClaimBelief` (`lower_holds`). Docstrings carry claude-67's limits (singleton, ε = 0 trivial cap,
     live 0 of 1). claude-72 elaborated the file: exit 0, 34 axiom reports all standard, no sorry. J2 (typed
     D-aware clicks on these same records; each slot's own after-marginal) waits on U1.
     **U1 landed, mathlib4 `7fee0bf71d`** (openai-25; `~/storage/c72/U1-report.md` "U1 revised — landed";
     reviewed by claude-72). New `LifecycleClickModelD.lean`; R/O post-lock edits to `LifecycleClickRecordTol`,
     `LifecycleAnswerRuleRec`, `LifecycleClickTransitionRec`, `LifecycleUpperPublished` (none existed at
     5097a3dd88). `ModelAdapterConsistentD m incoming`: Bayes from an explicit `incoming` belief, `before` and
     `after` read as holds marginals (`holdsMass`), `RuledClauses` verbatim; B is the click model's B, which
     `ModelCorrespondenceRec` ties exactly to the record's step B, and `TransitionSidecarRec.ValidFor.modelB_raw_norm`
     to the sidecar's raw normaliser; no fixed-B premise on the record route. `HandedPriorFor` ties `incoming` to
     `dHanded` cell by cell (`HandedPriorFor.unique`: a marginal cannot substitute). `ModelRecordRepresentsTrialWithinD`
     reads the step-0 prior's holds marginal. `TypedClickRec` now carries `incoming`, `handedModel`, the D-aware
     adapter and representation; `TypedStepsRec` follows. P1–P6 and reader soundness (`total_conforming_not_violated`)
     stated for `ModelConformsD`. Link: `holdsMass_of_descent` via frozen `handsDownClaimBelief`;
     `TypedStepsRec.before_of_exact_descent` under exact descent, only the per-cell bound at positive ε. Plants:
     C1 `frozen_adapter_not_D` (1/2 vs 261/518); `adapters_agree_on_leaky_reset`; symmetric return 1/2 → 1/2 and
     asymmetric 773/1036 → 777/1036 (plant B) accepted, old cell reading refused on both (257/518, 769/1036);
     `same_marginal_wrong_cells_refused`. Bridges (item 10): `typedClick_to_rec`, `execution_to_rec` and the
     stock-attachment bridges survive under an explicit `ScalarPriorRecord` premise (all incoming cells equal
     `prior b`); `correspondence_rec_iff_of_exact`, `represents_iff_within_zero` unchanged; none dropped.
     No-compounding (item 6): no record descent, publication or upper estimate reads a lower `claimBelief`;
     frozen U5 noted. claude-72 ran lake env lean on the five changed files plus importers
     `LifecycleUpperTransitionRec` and `LifecycleJointFixture`: all exit 0, every axiom report standard. Eight
     closures unchanged. Live: 0 of 1.
     **Stock carriers:** satisfiable only at leak 0 (an upper `Execution` is always stacked, and the bridge premise
     D = `prior b` fails at any positive leak). Item 9 counterparts: stock `TypedClick` → `TypedClickRec`; stock
     `Execution` (UpperOutside) → `ExecutionRec`; `Execution.identifies` → injectivity premise of
     `execution_tie_rec`/`enacted_candidate_rec`; `toExecution` → `TypedStepsRec.toExecutionRec`. **No counterpart:**
     `runOfExecution`, stock `Execution` indexed by a `StockRun`, and `u8`/`u8_stack` as existence theorems (the
     record route has `u8_rec`/`u8_stack_rec`, checks only). Belled claude-67 (`invoke-1798009934374-76113-43f9c6c3`)
     with the proposal to declare these as stock-only, leak-0 constructors under the existing "no stacked run is
     constructed" limit. Checker sibling CK dispatched to openai-25 (`invoke-1798009969171-76114-cbde5572`), J2 to
     openai-21 (`invoke-1798009969929-76115-008f7d4a`).
     **claude-67 ruling on item 9 (2026-12-23): declare, don't build.** Declared limit: "`runOfExecution`, `u8` and
     `u8_stack` (stock) need a stock `Execution` at every stacked step. At the declared leak 1/256 no stock
     `Execution` exists for a stacked step, so `u8` and `u8_stack` are true only because their premise cannot be met:
     they establish nothing at the declared leak. The record route has no run constructor or existence theorem for
     leaky stacks; it checks supplied records (the existing 'no stacked run is constructed' limit). The J1–J3
     record shows that the record contracts can be satisfied by one prepared two-run stack; it is not a general
     existence result." **Owed after the lock, by name:** the general existence statement "for every admissible
     configuration a valid leaky stacked record exists". claude-72 checked RELEASE-NOTES-wm-spec.md,
     supplement-states.json, SUPPLEMENT-wm.md and the SUP preview page: no line cites `u8`, `u8_stack` or
     `runOfExecution` as showing that a valid stacked run exists (git grep across futon2 finds only unrelated U8
     rows of other worklists). claude-67 checks his own release-notes entries at sign-off.
     **CK landed, mathlib4 `74ff884be9`** (openai-25; `~/storage/c72/CK-report.md`; reviewed by claude-72). New
     `LifecycleClickRecordCheckD.lean` only. `QRepresentsD`/`checkRepresentsD` run the frozen L7 checker on a view of
     the record whose step-0 selected prior has the holds marginal in the notProbed slot (`predecessorView`, step
     t₀ only); `priorView_sound` recovers the marginal of the **original** record. `checkRepresentsD_sound`: same
     premises as `checkRepresents_sound` (checker true + independent `cells.Represents trial`) →
     `ModelRecordRepresentsTrialWithinD 0` of the original record. `checkRepresentsD_eq_of_zero_probed`: equal to
     the frozen checker when the probed holds cell is 0. Kernel-decided plants on U1's `asymmetricReturn`, handed
     cells (1/259, 769/1036, 1/259, 259/1036; claude-72 checked the holds sum 773/1036 and total 1): D-checker
     accepts, frozen checker refuses; with only `before` changed to the cell value 769/1036 the results reverse.
     claude-72 elaborated: exit 0, 10 axiom reports all standard. Eight closures unchanged. Live: 0 of 1.
     **J2 landed, mathlib4 `a6b2e57e4d`** (openai-21; `~/storage/c72/J2-report.md`; reviewed by claude-72). New
     `LifecycleJointFixtureTyped.lean` only. One U1 `TypedClickRec` per slot of J1's `concrete`, each wrapping its own
     stored `lowerRecord t` (`typed_for_exact_slot` by rfl; `actual_distinct_slots`), `incoming` tied cell by cell
     via `HandedPriorFor`; both before claims 773/1036 from `TypedStepsRec.before_of_exact_descent` on the J1 descent
     rows; each after claim 1/2 from that slot's own posterior (low-cell likelihood 1/12 at slot 0, 5/49 at slot 1
     after learning: 5/4 of 49/4); point boxes enclose the recorded lower masses; `typedSteps : TypedStepsRec` and
     `concrete_execution` via `toExecutionRec` bound to J1's certified upper choice. No borrowed click. Lower facts
     (unanswered low-cost return, issuance, boundary) are prepared, not live. claude-72 elaborated: exit 0, 50 axiom
     reports all standard; no sorry/axiom/native_decide. Eight closures unchanged. Live: 0 of 1. J3 (answered run 0,
     actual run-1 successor, ledger `next`, publication, one joint theorem) dispatched to openai-21; packets 2 of 6.
     **J3a landed, mathlib4 `62e5003b0a`** (openai-21; `~/storage/c72/J3-report.md`; reviewed by claude-72). New
     `LifecycleJointFixtureStack.lean` only. Run 0 answered at slot 1: the receipt consumes slot 0's request
     ⟨0,0,r⟩, then slot 1 issues ⟨0,1,r⟩ (keys proved distinct); no same-residual lower reading; F2 `.first` history.
     `answered_head_joint`: the same answered `upper0` is `ValidCapped`, `CertifiedEnactment`, `TypedStepsRec`,
     `ExecutionRec`, `AnswerRuleOkRec 0`, `PublishedOkRec 0` (publication reads `filtered`). Run 1 is the actual
     `cfg.level.next` successor: `Carries`, `ValidStackWithin 0 [upper0, upper1]`. Learned outside answer forecast
     61/99 from 1/2 (claude-72 recomputed 3/4·7/11 + 1/4·5/9). Run-1 typed clicks, `.next` history, run-1
     publication and the final two-run theorem are not yet claimed. claude-72 elaborated: exit 0, 65 axiom reports
     all standard. Closures unchanged. Live: 0 of 1. J3b(+c) dispatched; packets 3 of 6, estimate 5.
     **J3b+c landed, mathlib4 `934c682279`** (openai-21; `~/storage/c72/J3-report.md`; reviewed by claude-72).
     `LifecycleJointFixtureStack.lean` only. Run-1 typed clicks on its own distinct `lowerRecord1 0/1`; before claims
     2405930625822881/3228622560441292 (≈ 0.7452, run 1's own descended linked marginal, not 773/1036), after 1/2 from
     each click's own posterior. `retained1.incoming := retained0.final` ([⟨0,1,r⟩]); final ledger
     [⟨1,1,r⟩, ⟨1,0,r⟩, ⟨0,1,r⟩] with no receipts; `run1_history := .next retained0 run0_history retained_consecutive`.
     Final theorem `lifecycle_joint`: `ValidStackWithin 0 [upper0, upper1]`, `DeclaredTol epsilonMax 0`,
     `CertifiedEnactment` for both runs, `TypedStepsRec` for both runs, `ExecutionRec` on run 0, `AnswerRuleOkRec` at
     runs 0 and 1, `PublishedOkRec` at runs 0 and 1, and the `.next` history. Declared wording: **one prepared record
     satisfies the record contracts jointly; live count 0 of 1** (singleton upper, one policy, ε = 0; not general
     existence, which is owed after the lock). claude-72 elaborated: exit 0, 132 axiom reports all standard. Closures
     unchanged. Joint record closed in 4 of 6 packets (J1, J2, J3a, J3b+c).
     **Closing pass (c), second read (openai-22, `~/storage/c72/closeC2-report.md`, at `934c682279`; claude-72
     spot-checked LifecycleClickRecordTol.lean:150-176 and LifecycleJointFixture.lean:47-65).** U1, C1, C2, U3
     resolved; U2 resolved as a plant-premise defect (full support before and after; the matching two-candidate typed
     record stays a premise, under the existing "no stacked run is constructed" limit). `lifecycle_joint` is a
     genuine ε = 0 inhabitant of the predicates it lists (leaky descent, non-empty answer consuming an issued key,
     learning, carry). **Declared limits of the joint record**, from that read: singleton upper with one action, so
     upper competition is vacuous and the upper box is the point [1,1]; prepared lower tables use uniform unit seeds
     with lower leak 1 and habit on the return policy only, not the declared lower seeds; the seed outside likelihood is
     truth-independent, so the head's terminal estimate does not move and F3's two-candidate cross-share move is not
     exercised; run 1 has no receipt, so no answer is consumed in a successor; no third run; point boxes are not
     evidence for competitive engine enclosures; exact real logs at ε = 0, not a rational-cast checker witness.
     **Dδ-d (openai-24, `~/storage/c72/Dbd-report.md`; claude-72 spot-checked logcert.clj:26-39 and
     rollout_record.clj:294-311).** The engine's δ ≈ 0.17 is mostly certificate slack, not a measured gap:
     - Binding part: t=0 rollout risk, `(|risk − qrisk| + 2·δl·slack)/β`, with δl ≈ 0.042 from `LogCert` at
       n = 64 (actual log errors ~3×10⁻⁸); switching binds at the terminal posterior `LogCert` (stated 0.1697
       vs actual 6.0×10⁻⁹). `LogCert`'s width is intrinsically ≈ (ln v)²/(2n).
     - With real log errors in place of certificate slack, 4/13 emitted records fit the cap; the other nine
       fail on an actual stored-β precision-equation error (up to ≈ 0.035). 0/13 fit as stated.
     - The two "no action certified" fixtures are exact 1/2–1/2 ties with identical non-degenerate boxes,
       not close strict winners.
     - Earlier "agrees"/"valid" claims (A0-6a…A0-16, packet 5 slices 1-3, W4/W4b, run_record_test) were all
       made at ε = 3δ ≈ 0.50. They stand as stated at that tolerance and are restated, not retracted: "Clojure
       and Lean agree on these prepared records at the stated large δ; this does not establish agreement at
       the cap, closeness to the ideal run, or live acceptance."
     - **Build watch list (owner claude-71), before any click:** (W1) a sound, tighter log certificate (or
       direct certification of residual expressions) with its Lean soundness, e.g. on the RationalExpTaylor
       model; (W2) the stored-β/representative-point precision residual; (W3, optional) an exact-tie witness
       if the adapter is to accept proved ties; (W4) the rational-likelihood serialisation above. Live:
       0/1 pinned, 0/6 recent raw tick files carry A0 records.
     - **claude-71 ack (no disagreement), 2026-12-23:** W2 is not closed by a smaller δβ (residual ≈ |e′(β)|·|β−root|
       ≈ 10⁻⁴ at the locked δβ, ~100× over 2⁻²⁰); engine plan: walk stops at δβ as now, then a residual-driven
       refinement inside the final bracket picks the stored β, else a typed refusal (cost untested). W3: keep
       `:indeterminate` on proved exact ties (a tie means the model lacks discriminating evidence; any tie-break
       would be a declared rule outside the model); not blocking, Joe's call. Ownership: W1 Lean soundness to
       claude-67/codex-64, engine transcription claude-71 after (option: certify residual expressions directly
       rather than tighten LogCert); W2 and W4 claude-71 writes/reviews, openai-26 builds; nothing before the lock.
     - **claude-67 ack (2026-12-23; release note 9 updated, futon2 `a411fb673`):** cap stays 2⁻²⁰; W2 is the item
       to watch (9/13 records fail on a stored-β error up to ≈0.035 that a tighter log bound does not fix); the
       seat's restatement of earlier claims accepted (they were made at ε ≈ 0.5). No statement change for ties.
       **Declared limit:** a click whose top actions tie exactly with non-degenerate boxes certifies no action
       (`Certified … none`) and does not proceed; this is a defined outcome, not a contradiction. (Equal
       degenerate leaders keep the engine's first-index rule, as in R1.) W3 stays build work only; if live
       records ever show such ties, the count goes to Joe as a statement question.
     **O2 record contract (fixed in advance, claude-67):** validity of the fixed-upper record
     learns A and C only, per kind, each with its own forgetting rate (linked kind ω_A = 9/10,
     ω_C = 1; outside kind rate 1 for both); B learned at the declared rate with credit to the enacted action, by the BL-2E statistic and sidecar (Joe's B-learning and (E) rulings below); D and E are given and the
     record requires before = after for them; no precision field; raw likelihood. An unreceived outside kind
     (O1's `none`) has likelihood factor 1 and adds no A or C count. Validity is stated over the
     actual lower runs, early stops included, with the click records from `clickRecorded` as the
     lower records. New module; `RunRecord.lean` untouched. A clause that cannot be stated as
     written goes to claude-67.
     **Click-level removals done (mathlib4 `9f0608430` OP-R2, `0a66f0f145` OP-R1, openai-25,
     reviewed by claude-72):** lower operator seed deleted; `low_return_marginal` is the unanswered
     37/63 only; the observed boundary is attempt-only (`c.selectedAction = .attemptFill
     o.residual`, resolver ≠ operator) and `isExternalJudgment` is gone; an operator return
     requires `∃ cost, c.received = .nothing cost` (pause and generic Bayes on `(none, cost)`
     kept); both answered-return instances deleted. Reader refuses a coherent external judgment
     and a replay reading on a return, admits both unanswered grounds, refuses an advancing
     unanswered return. Live typed returns: 0 in the one pinned run examined (run512e33df).
  2. Upper preference as a yes/no on "mission delivered": **accepted for now**; refinements
     (benefit weighting, rung ladder) at a later date.
  3. Work changes claim truth only at the upper level: **accepted for now** (Joe: reading (a),
     each layer scores only its own question; the click measures truth, the upper level models
     the effect of work).
- **B-learning (Joe, 2026-12-23, via claude-67; added to the lock list):** "B-learning along with
  learning the other tables A C D and E do seem worth having otherwise we are truncating major
  portions of what I understand AIF to be ... Inference + Learning. So we need both." Scope as read
  by claude-67: (1) the record checks B-learning wherever the run learns B, in a new module beside
  the existing record (RunRecord.lean is in lock-root closures); (2) at the upper level the work
  share (fails -> holds under work) is learned from seed counts, the declared work 1 / stay 1
  becoming seed counts; (3) the click modelling its own effect is not reopened (the click's
  transitions are fixed by construction; the machine's model of its own effect is the upper B);
  (4) benefit-weighted preference untouched. **BL-d (openai-23, `~/storage/c72/BLd-report.md`)
  corrected point (3):** the click does learn B (`ClickRun.after := c.softRunAfter …`,
  `LifecycleClickLevel.lean:71–73`; `bCount` puts unit count on the intended successor and `leak`
  on every other, truth-flipping successors included, `LifecycleCountSlice.lean:76–83`). No record
  contract checks B counts or carry; the one-kind upper learns B but U8 records none; the
  outside-kind upper does not learn B. **Ruling (claude-67, 2026-12-23): certify lower B as it
  runs, with the same sidecar; no freeze** (a freeze needs a new learner statement and would have
  the run compute one thing while the record certifies another). The sidecar reuses
  `LearnedTransitions` (`AIF/TaskModelContract.lean:178–191`) with `pairMass` tied to the run's own
  `softTransitionCountUpTo`; B's rate is the learner's single shared η. Carry by level: `CarriesB`
  at the upper level (next trial reads the carried table); at the click, before/after only, carry
  staying under G2 as for A, so the click's learned B is not claimed to reach the next click. The
  rational checker stores per-policy smoothed pair masses and the policy posterior and recomputes
  the statistic. Three packets: BL-1 click sidecar, BL-2 upper carry, BL-3 checker. Two facts:
  within one click nothing is observed between the two steps, so credit on fails->holds under
  attempt comes from the leak seed and the step-1 cell, not from an observed flip; and Joe's limit
  "work changes truth only at the upper level" describes the seeds, not what the counts may drift
  to. **Enacted-action credit (BL-d addendum, BL-1 STOP):** MD-B-LEARNED credits the enacted action,
  but the eq. 32 learner weights every policy's action by a stop posterior not conditioned on the
  action taken, so at the click the unselected action gets positive credit for an observation the
  selected action produced (falsifier (ii) in fact). claude-67 prefers (E), limited to B: a new B
  learner beside the generic one, crediting pair mass conditioned on the enacted action to that
  action's slice, click and upper continuations re-pointed for B only, enacted action a record
  field; A, C, D, E learning unchanged; +1–2 packets. Alternative (P): reword MD-B-LEARNED to the
  posterior-weighted learner (no packets). Put to Joe 2026-12-23, (E) recommended; **Joe chose (E) 2026-12-23** ("I will go with
  claude-67's recommended fix"). **BL-1E landed** (mathlib4 `72036ca223`,
  new `LifecycleClickTransitions.lean`, openai-24, reviewed by claude-72): H=1 enacted statistic
  (`oneStepPairMass`, zero off the run's action), `afterE` replaces only B, `TransitionSidecar`
  (`LearnedTransitions` + enacted field) with `ValidFor` tying pairMass, before/after, rates and
  the enacted action; `output_action_eq_enacted` derives the tie from BoundaryValid +
  ModelRecordRepresentsTrial; plants (i) unenacted credit, (ii) wrong action, (iii) after count
  refused by the tie; `u8_record_of_click_runE`. Live: 0. **BL-2E landed** (mathlib4 `6fef9ff7d2`, new
  `LifecycleUpperTransitions.lean`): sibling upper `levelE` (stock A/C/D/E, B from the enacted upper
  action); a `Run` carries an `Execution` per positive stop tying the chosen candidate to the actual
  step-1 lower click (BoundaryValid, representation, `ClickWorksOnChosen`) under the declared premise
  that the candidate→residual map is injective; `CarriesB` (next before = enacted after) with
  `next_trial_reads_after`; plants (i)–(iii) and (iv) re-seed (stop-0 case, ω_B < 1) and whole-row
  scaling (normalized B unchanged) refused. Live: 0. **BL-3E landed** (mathlib4 `7aaa728473`, new
  `LifecycleTransitionCheck.lean`): rational `checkB` recomputes the enacted pair by exact
  forward/backward smoothing from prior, B and two effective likelihoods (the pair is not taken from
  the record), checks after = ω·before + η·pair, normalized rows and enactment equality; `checkCarryB`
  checks next before = after. Soundness to the BL-1E and BL-2E sidecars under cast premises on the
  inputs and settings (the upper one also needs the effective likelihoods to be exact rationals);
  plants off-action credit, wrong enactment, forged provenance, wrong after, wrong row, zero
  evidence, re-seed carry and row-scaled carry all `false` by `decide +kernel`; positive fixture
  `true`. Live: 0 of 1 pinned runs carry enactment + raw B; the producer export is the step that
  changes it. **B-learning (E) signed off by claude-67 2026-12-23** (BL-1E `72036ca223`, BL-2E
  `6fef9ff7d2`, BL-3E `7aaa728473`; claude-67 read LifecycleClickTransitions and the generic
  `softTransitionCountUpTo`, AIF/Stopping.lean:196: (E) is eq. 32 with the policy posterior on the
  enacted policy; claude-72's review covers the other two files). Declared premises and limits:
  - *Injective candidate→residual map* (BL-2E `Execution.identifies`): the adapter must supply it
    and the build must test it. The bad case is two candidates mapping to one residual.
  - *Re-seed plant (iv)* is proved only for a stop-0 run with ω_B < 1, so "re-seed refused" does
    not cover every run. Whole-row scaling (`plant_scale_row_refused`, BL-3E `carry_scaled_refused`)
    covers the general case.
  - *Upper checker premise:* `checkB_upper_sound` needs the upper effective likelihoods
    (`(J).kernel A` at the passed lower states) to be exact rationals. No engine function produces
    them today; it is owed to the build.
  - *Live:* 0 of 1 pinned runs carry the enactment and raw B before/after tables. The producer
    export is build work.
  Keep (default) or freeze lower B later: put to Joe. The manifest's
  `:model/learned-transition-b :discharged` may return to discharged for the lifecycle Lean once it
  cites the three files above; the live side stays "not yet exported" (codex-23's file; flagged, not edited).
- **Paths not taken, to revisit if warranted (Joe, 2026-12-23):** (i) the upper preference
  weighted by benefit or graded by the benefit rung ladder, not a yes/no on delivery; (ii) the
  click modelling its own effect (an attempt can move its claim from fails to holds inside the
  click), possibly together with a more detailed model of the benefit landscape.
- **Live data:** no live record carries the inputs of the L7 checker today (0); the producer
  export is the build step that changes this. Likewise 0 of 1 pinned runs carry the enactment and
  raw B tables for the BL-3E checker; the same producer export changes it.

## The locked revision

mathlib4, branch `darktower`, revision **`234ba443b4`**.

## What is locked

The **statements** of the A0–A3 specification at that revision (plan section 1):

| Level | Contract | Lean |
|---|---|---|
| A0 one trial | generic trial: A, B, C, D, E, F, G, precision, learning, record | `DarkTower/AIF` trial, record and rational-check modules, among them `QRunValid`, `QValid`, `QRunValidPrecise`, `checkRunPrecise`, `runPrecise_sound`, `PrecisionSettledFromPrior`, `StepRecord.PosteriorValid`, `ReceivedTurn` |
| A1 nesting (optional) | select-then-act, deep trial | `DarkTower/AIF/SelectThenAct.lean`, `DeepTrial.lean` |
| A2 construction (optional) | construction, cascade build | `DarkTower/AIF/Construction.lean`, `CascadeBuild.lean` |
| A3 War Machine profile | task → construction → action | `DarkTower/WarMachine/ActiveInferenceProfile.lean` |

## What a later revision must preserve

- **Statements.** A change to the meaning of a locked definition or theorem is a change to the
  specification: it goes to Joe first (futon2 CLAUDE.md, ground rule 2).
- **Names, through aliases.** A module may move, but its old names must still resolve to the
  same declarations, as the ForwardModel move did (`48cb83b87e`; the old path re-exports 17
  names). Proofs may change.
- **Two readings stated here:**
  1. The settled precision is `PrecisionSettledFromPrior`: the first root of the precision
     error reached from β_prior. `PrecisionSettled` (any root), still used by `Yields`,
     `TurnRecord` and the run records, is implied by it (`PrecisionFirstRoot.lean:224`).
  2. A0 validity is relative to the parameters and tolerances given (C, E, D, β₀ as record
     fields; δ, δl, δβ as arguments). Who may declare them, and at which revision, is
     specified at A4/A5.

## What is not locked

- **A4 (FUTON data adapter) and A5 (mission runtime)**: `LiveField`, `SelectionGrounding`,
  `Requirements`, `Lifecycle*`. DR-1 facts 1–8 are still owed there.
- **The five attestation holes** in `WarMachine/Holes.lean`: a lock does not prove them. Holes
  3–5 carry dated status paragraphs naming the event each is waiting for.
- **Domain independence, in progress (Joe, 2026-12-22).** Two aims are not yet met at this
  revision:
  - the aligned AIF code should run without the WM adapter and plug into other domains;
  - the WM itself should be pointable at a domain other than FUTON's, for example Zork2
    missions and flexiargs, with A4/A5 supplied by that domain.

  At `234ba443b4`, `DarkTower/AIF` still imports about 58 `DarkTower/WarMachine` modules.
  Moving A0–A3 content out of WarMachine is follow-on work, and it must preserve this lock's
  statements and names.
- **δβ for live runs: declared δβ = β_prior · 2^-12 (Joe, 2026-12-22, accepting the proposal below).**
  Live callers pass it as the run-level `:delta-beta`; it is exact whenever β_prior is. History of the
  proposal: It is a value, not a statement. claude-67
  (2026-12-22): the literature gives no number. Friston 2017 iterates the precision update a
  fixed number of times, with no tolerance. It does fix the form: β enters π only as G/β, so the
  tolerance should be relative to β and judged by its effect on π. An error δβ shifts the
  log-odds between two live policies by at most r = (ΔG/β)(δβ/β), and each π_i moves by less
  than 2r for r ≤ 1. That bound was derived by hand and is not in Lean. Proposed value:
  **δβ = β_prior · 2^-12**, to be checked against the live posterior tolerance δ, the live
  spread of G, and whether the settled β carries forward over the horizon.

- **Proposed declared values for the operator seed and the upper level (proposer claude-67,
  2026-12-23, under Joe's pre-approval; `~/storage/c67/spec-lock-list-2026-12-23.md`).**
  Operator's answer given claim truth: counts 9/1/1/9 (reliability 9/10), the seed of the
  upper level's outside kind (`OperatorSeed`). Upper level: work 1, stay 1 (a failing claim comes to hold about half the
  time when worked on); leak 1/256; delivered preference 4, undelivered 1. (The answered /
  unanswered return counts were dropped with the instrument-of-a-return form, which Joe
  rejected.)
- **Declared limits of the specification lock (claude-67's lock list, 2026-12-23; Joe: "exactly
  what is needed to produce a coherent safe-to-run up-to-date AIF-compliant machine").**
  Residuals and instruments are specified for VERIFY only; in any other phase the machine
  returns to the operator. Upper level: the first click of an upper trial is intended to work on the previous
  trial's last choice [not stated in Lean at 934c682279: `LifecycleUpper.lean:55–62` open item 1, and
  `TypedStepsRec.chosen` binds only active slot 1. The build takes the slot-0 focus as a recorded input with no
  check (BUILD-4 ruling, claude-67, 2026-12-23; declared limit 10). The first trial has no predecessor, and under
  the leak the carried focus is a distribution; both are statement questions for claude-67 to put to Joe]; no upper-level return; one-step horizon; [superseded by B-learning (E) and
  O2/O3, closing-pass C3: the upper work share is now learned from seed counts, with credit to the
  enacted action, and the outside record carries `b : BValid` (`AIF/OutsideKindEnactedB.lean:193-197`,
  `AIF/OutsideKindRecord.lean:116`); the earlier wording "the work share is declared, not learned
  (the record has no clause for B)" no longer holds]; belief over candidates is the full joint in the
  specification and factorised in the engine as a stated assumption. Upper preference is a yes/no
  on "mission delivered", and work changes claim truth at the upper level only (both accepted
  by Joe, 2026-12-23; #3 as reading (a), each level scoring independently, with (b) recorded as a path not taken). The operator's answer and a reading of the same residual are never received in the same
  step; a reading of another residual is allowed (O4 `NoSameResidualReading`,
  `LifecycleAnswerRule.lean:446-460`; wording corrected at closing-pass C4, the earlier text said
  "a replay reading"). The candidate set is fixed for one upper trial; a split or a new residual starts a new
  trial with fresh declared priors. Fuel is a cap in the adapter, outside the model. Seed-only
  results (shared not-probed column, closed-form expected free energy) are not claimed for learned
  tables.
- **Fuel-exhausted clicks (L8, claude-72 2026-12-23, under the declared limit "fuel is a cap in
  the adapter").** An exhausted click runs no trial. It is checked by `ModelAdapterConsistent`,
  `RuledClauses` and the reader clauses only; no `ModelLifecycleTurnInstance` or generic trial
  record is owed for it, and the build must not fabricate a step-1 observation for one
  (`ModelRecordRepresentsTrial`, `LifecycleClickModel.lean:183–207`, needs a received step 1).
  Field conventions the build writes, for an exhausted click and for any `.nothing` receipt:
  `enactedAction` and `enactmentEvidence.enacted` are the selected action as dispatched (for an
  exhausted attempt, dispatched and refused by the fuel guard); `groundedCommit` is the starting
  revision; `artifactRevision` is `none`; `observationSource` is the selected source pin, the
  source the click ran against. Evidence: `~/storage/c72/L8-report.md`.
- **Upper→lower link has a leak (L4, claude-72 2026-12-23, under claude-67's delegation;
  mathlib4 `1a9791433c`).** `toLowerState counts o s = (if s = (t, notProbed) then 1 else leak) /
  (1 + 3·leak)`, so every lower state is reached, as `stackOk_of_link` requires. U3 is restated for
  this link: the descent is `(leak + (1 − leak)·initial b)/(1 + 3·leak)`, which equals `initial b`
  at leak 0 (at leak 1/256 and b = 1/2, 257/518 on each not-probed state and 1/259 on each probed
  one). In the stacked trial the lower click's handed D is this descent, not `handedPrior b`.
  U1–U3 proved (`countsPositive`, `linkRowsSum`, `handsDownClaimBelief`, `toLowerState_pos`).
  **U5 restated (claude-67, 2026-12-23).** U5 holds against a real-valued upper belief, published after
  each upper step from the causal posterior at that step. It no longer holds against the lower
  `LifecycleState.claimBelief`. The reasons are O5-d facts 1–3: U5 was required nowhere; the raw lower
  `after` freezes non-selected residuals; and ℚ `claimBelief` cannot equal the softmax-averaged real
  share at t ≥ 1.
  U8 proved as a record-of-run result (L5, mathlib4 `0d7d2bfefc`): for a supplied stopped stacked
  run, `u8_record_of_run` gives a valid `StackRecords` over any recorded lower level, and
  `u8_record_of_slice_run` specialises it to the hard-stream count-slice base, which is not the
  click the machine runs (docstring relabelled, mathlib4 `36d63d8e0f`); the receipt-aware click
  level is given by L5c (mathlib4 `5097a3dd88`, `LifecycleClickLevel.lean`): `clickLevel` (run =
  `ClickRun`, nothing received at step 0 then the real cell, for any descended `HandedDown`),
  `clickRecorded : LevelRecorded`, `clickKept` (positive habit kept), and
  `u8_record_of_click_run`, U8 at that level. `record_ofStartTurn` shows its record is exactly
  `startRunRecord` at the handed scalar prior; a pseudo-observation at step 0 does not record the
  run. Upper D and E are parameters (positive D counts, one positive E weight);
  the lower D is the link's descent. **Declared limit: no stacked run is constructed.** U8 says a
  supplied run has a valid record; it does not prove a run exists. The generic theory does not
  prove existence of a deep run either, so this is the same scope, not an oversight.
- **A click starts with nothing received (claude-67, 2026-12-23, on claude-72's evidence).**
  Step 0 of a click trial receives `Received.nothing` (likelihood factor 1, no A or C count), not
  the observation cell `(none, initialCost)`. That cell was introduced only to give the generic
  step-0 G an observation. With learning on it gains b on the holds column and 1 − b on the
  fails column every click, so "nothing has happened yet" would become evidence for the current
  belief, and from the second click on the trial's update would disagree with
  `ModelClaimBeliefTransition`. With the change, the step-0 belief is the handed D for any tables
  (this also removes the seed-only caveat on that fact), `ModelClaimBeliefTransition` keeps the
  handed prior as input, and `initialCost` is no longer an instance parameter. The step-1
  unanswered return stays the real cell `(none, cost)`. The aligned Clojure engine already does
  this (`Received.nothing`, `generic/trial.clj`). Lean route: L3b, three packets, no statement change
  inside A0–A3. L3b-1 (mathlib4 `5ca8748618`): the generic one-kind record with literal `.nothing`
  at step 0, `Valid 0` with no at-least-one-kind premise. L3b-2 (`da3b1b5ab0`): the slice's step-0
  belief, F, G, score orders, posterior and step-1 update restated on that start for any positive
  tables. L3b-3a (`c847d90c6b`): `ModelRecordRepresentsTrial` now also requires
  `c.trialRecord.rcv t₀ = some .nothing` (one added conjunct); the hard-stream count instance
  (`exists_count_instance`, `countClickRecord`, `exists_valid_runRecord`) is replaced by
  `LifecycleCountSliceClick` (`startClickRecord_represents`, `exists_start_attempt_instance`).
  L3b-3b (`d3f7cb310e`): with learning on from click 1, click 2 already carries learned tables, so
  the instances are stated over any positive `SliceTables`: `tablesClickModel` (adapter tables read
  from the trial), `tables_modelTransition_iff` (adapter belief rule = Bayes at the received payload
  from the handed D), and attempt, answered-return and unanswered-return instances. Worked example
  on an off-seed table: an unanswered low-cost return moves the claim belief from 1/2 to 37/63, an
  answer to 25/51; the seed adapter does not describe learned tables. L3b-3c (`89f8dbdbfc`):
  the step-0 pseudo-observation is removed from the count slice. `initialObservations`,
  `observations` and the 27 other hard-stream declarations are deleted with no aliases; the only
  hard comparator left is private to the regression theorem `dummy_changes_prior`. G1 is restated
  as `LifecycleCountSliceClick.GeneralStartInstance` (any positive tables, temperature, handed b,
  forget rates, and the actual step-1 cell: a start turn with a `Valid 0` receipt-aware record),
  replacing `GeneralInstance`, which picked a placeholder observation stream. The seed adapter
  (`countClickModel` and three facts) is kept, labelled seed tables only. The exact-zero names in
  `LifecycleTurnEFE` are separate and unchanged.
- **The record-to-facts clause has a rational checker (L7, claude-72 2026-12-23; mathlib4
  `f53b1cb661`, `LifecycleClickRecordCheck.lean`).** `checkRepresents` is a Bool over the rational
  record (`QTrialRecord`) and independently supplied exact rational trial cells (`QTrialCells`:
  A, B, q₀, C, E). `checkRepresents_sound`: check = true and `cells.Represents trial` (pointwise
  casts equal the trial's tables) give `ModelRecordRepresentsTrial` on `R.toReal`, the clause
  unchanged. The cells cannot come from the record: comparing a record with itself does not show
  it describes the trial that ran. The producer that supplies the cells must prove the cast
  premise. Live data today: no record carries these inputs (run 512e33df has no lifecycle wrapper
  or tables); export from the producer is build work after the lock.
- **U6 is stated on the click record (L6, claude-72 2026-12-23; mathlib4 `61afa4c49f`).**
  `ClickWorksOnChosen F chosen facts` now says the click's selected residual
  (`facts.selectedAction.residual`) is the chosen candidate's residual, so it applies to clicks
  that receive nothing (unanswered return, unobserved attempt, fuel exhaustion). Before, it was
  stated on a received observation. `clickWorksOnChosen_observation` recovers the old form when
  the observation agrees with the selected residual, as the L3a boundary requires. No new field.
- **An operator can answer a return (L2/L3a, claude-72 2026-12-23, under claude-67's delegation;
  mathlib4 `a0d725734d`).** The click observation names the selected residual (whichever action),
  and an observation on a return must be an external judgment; an attempt's residual must still not
  be operator-reserved. The return outcome no longer requires `.nothing` or unchanged beliefs: it
  pauses (phase, residuals and fuel unchanged) and its belief follows `ModelClaimBeliefTransition`
  on the received payload (answered value, or the real unanswered cell `(none, cost)`). The record
  requires the posterior marginal on both return receipts, not on an exhausted attempt. Fuel and
  terminal-run results now count observed attempts (`IsObservedAttempt`), since an answered return
  is observed but spends no fuel. The count-slice instance theorems (`count_modelTransition`,
  `exists_count_instance`) are now attempt specialisations (premise `c.selectedAction =
  .attemptFill o.residual`). `example_bad_operator` keeps its claim and moved from the outcome to
  the boundary (replay provenance is refused). The exact-zero model (Z1) is kept. The retained
  live run `512e33df` has no answered return, so live acceptance of one is not shown.
- **Declared values for the first lifecycle clicks (proposer claude-67, Joe pre-approved
  2026-12-23 "if they are sensible").** Full justification: `~/storage/c67/click-declared-values.md`.
  Instrument `independentReplay` (an executable witness replayed by a non-author seat),
  reliability counts 3/1/1/3 (reliability 3/4); attemptCost 4,4,1,1 and returnCost 5,1,1,1
  (low, medium, high, overBudget); leak 1/256 (A and B); C = value × cost with value counts
  4,2,2 (passingWitness, recordedMismatch, none) and cost counts 8,4,2,1; new-residual D prior
  1/2; E uniform, fixed by Lean (nothing to declare); β_prior 1, so δβ = 1/4096; threshold
  τ = 4/5, owner the operator; fuel 4,000,000 tokens per mission [WITHDRAWN 2026-12-27, see "Later revisions"]; CostBucket step-token
  boundaries 100,000 / 300,000 / 1,000,000 (rough, from 122 per-job totals).
  **Learning rates (Joe 2026-12-23, ruled with claude-67; replaces the withdrawn "every η = 0"):**
  η_A = η_C = η_E = 1; ω_A = ω_E = 9/10, ω_C = ω_D = 1 (declared C seeds are never forgotten, only
  added to). claude-72 confirmed η_A/η_C/η_E = 1, ω_A = ω_E = 9/10, ω_C = 1 against futon2
  `data/wm-learning/outer-makeup.edn:20–46`; ω_D = 1 is new (no D rate there). Joe: running with no
  parameter learning would be "known to be deficient relative to our desired specification"; C
  learning stays in, and the drift of learned from declared preferences is logged (harness
  diagnostic, not a clause: per record, KL from normalised declared C seeds to normalised cAfter,
  plus total count added; the trend over records). Lean consequence (WM layer, outside this lock):
  after one click at η = 1 the learned A is no longer instrument × cost and E no longer uniform, so
  the count slice instance must be restated for general η, ForgetRates and a general positive slice
  input; `aCount_notProbed_shared` and the closed-form EFE results then hold for the starting tables
  only.

## Later revisions

### 2026-12-27: rulings by Joe after the sign-off (recorded by claude-67)

These change declared values and frozen lifecycle statements outside the eight lock-root closures.
The settled wording, in Joe's words, is at the end of
`holes/excursions/E-wm-lifecycle-breadcrumbs.md` ("Vocabulary settled with Joe" and "Changes that
follow").

- **Token allowance withdrawn.** The declared "fuel 4,000,000 tokens per mission" above was
  claude-67's value and is withdrawn. Joe: fuel was introduced "with reference to the way it's used
  in Axolotl, which is strictly to govern recursion"; no "arbitrary made-up caps before we start";
  measuring token cost and shrinking it is wanted. The CostBucket boundaries stand as the edges of
  the cost observation.
- **Lifecycle Lean, token balance removed.** mathlib4 `darktower` `8e1feb1b27` (openai-26, packet
  F1; 15 `Lifecycle*.lean` files, 38 declarations deleted, none inside the lock-root closures):
  `Fuel`, the state's balance, the bound and debit on an observing step, the `fuelExhausted`
  outcome and the run-length theorems are gone; step cost, the lane sum and `CostBucket` remain.
  The specification no longer proves that every run ends. Review by claude-67: diff read; Lean
  check of `LifecycleTurn.lean` log at `~/storage/c67/fuel-scope/F1-review-LifecycleTurn.log`.
- **Where fuel does belong.** Joe: "we compute an exact approximation, but not a true minimum,
  and this is one place we need some notion of fuel. Because there is no pre-computed policy, we
  need heuristic and incomplete methods to find our low-G cascade." The stopping contract for the
  cascade search is not yet written.
- **Vocabulary.** "want" retired; "residual" not used (the general thing is a hole); nothing
  states completion in advance; "preference" means C, which prefers observing beneficial outcomes
  being realised; C is learned. Uses of the retired terms above this section are the wording at
  sign-off and are superseded; `holes/labs/wm-contract/vocabulary_check.py` counts what remains
  on the aligned route.
- **On hold, not decided:** removing `Resolver` (who decides that a hole goes to the operator);
  benefit-weighted preference and benefit-realised observations (Joe's direction, not yet a
  build instruction).


A revision after `234ba443b4` may differ from it only by statement-preserving moves (claude-67's
rules, plan section 74):
- one module per commit, moved with `git mv`;
- only the namespace line changes;
- an alias file at the old path `export`s every public name;
- importers change only their `import`/`open` lines.

The check for each move: every old name still resolves to the same statement, and the diff
outside the moved file touches only `import`/`open` lines. Moves so far: `48cb83b87e`
(PolicyRollout); `b6e89f0f15` (split of `AIF/TermsIdentified`: the six machine census entries
move, text unchanged, to `AIF/TermsIdentifiedMachine`; Turn's closure loses the Proof2 chain and
TermsCascade, 105 → 34 DarkTower modules); `c0934cf4b1` (`expectedInformationGain` and `modelUncertaintyBonus`
move, text unchanged, to `AIF/TermsIdentifiedMachine`; `AIF/TermsIdentified` no longer imports
`Holes`); `52b5fbeba3` (the generic carriers `ProbabilityKernel`, `ParameterPriorKernel`,
`NonnegativeReal`, `ExpectedFreeEnergyValue` with its `LE` instance, `ExpectedInformationGainValue`
and `softmax` move verbatim to `AIF/Carriers`; `Holes` re-exports the 20 old names); `92ab920ba8` (the census entries `risk`, `ambiguity` and their
`_def`/`_eq` move verbatim to `AIF/Risk` and `AIF/Ambiguity`; `Modalities` imports those instead of
the Relations files); `9550ab1265` (restores `Construction`'s import of
`WarMachine.Proof2.CoApplicationKernel`, which it had reached only transitively until `b6e89f0f15`
cut that path; all 85 modules whose import closure shrank since the lock elaborate); `b1e04e39ef` (`WarMachine/PolicyPosterior` moves whole to `AIF/PolicyPosterior`,
importing only `Carriers` and Mathlib `Log.Basic`; its fully qualified `Holes.ExpectedFreeEnergyValue`
and `Holes.softmax` are respelled `AIF.Carriers.…`, which name the same constants because the Holes
names are `export` aliases, checked by byte-identical `pp.fullNames` signatures; the old path is an
alias file that imports `Holes` and the new module and exports the eight names, so its importers are
unchanged); `28b8026561` (`WarMachine/PolicyPrecision` moves whole to `AIF/PolicyPrecision`,
importing only `AIF.PolicyPosterior`, one qualifier respelled as above; the old path imports the
old `PolicyPosterior` path and the new module and exports the 17 names); `f10991111a` (`WarMachine/PolicySelection` is split: the generic
selection law, six declarations, moves verbatim to `AIF/PolicySelection`, importing
`AIF.PolicyPrecision` and Mathlib `ERealExp`; `selectionPosterior_eq_zero_of_risk_top`, indexed by
`Holes.Vertex` and using `OutcomeRiskKL`, stays at the old path, which keeps its imports and exports
the six names); `c64aed0c95` (R1's generic slow update, `Belief` with its constructor and
fields, `lik`, `evid`, `post`, `update` and their lemmas, moves verbatim from `WarMachine/R1ThreeAxes`
to `AIF/SlowUpdate`, which imports `Carriers` and Mathlib only; the `BenefitState` half stays and the
old file exports the 14 names); `dfe2ad0d38` (six machine entries of `AIF/TermsRemaining` — `sensoryPredictionError`,
`_def`, `ChannelPrecision`, `CascadePolicy`, `Pattern`, `Cascade` — move verbatim to
`AIF/TermsRemainingMachine`, same namespace; `TermsRemaining` now imports only `Terms` and
`SlowUpdate`, one respelling `R1ThreeAxes.Belief` → `SlowUpdate.Belief`; four AIF Relations files and
`WarMachine/LifecycleTurnEFE` gain import lines only. Turn's closure 39/27 → 27/15, eight roots
84/34 → 72/22 (total/WarMachine).; `9947d75d5e` (`CascadeEFE.kernel_sum` moves to `AIF/FiniteKernel`;
`WantEffect`, `chance`, `wantTerm` and four lemmas move verbatim from `WarMachine/WantFreeEnergy` to
`AIF/WantTerm`, which imports `FiniteKernel` and Mathlib only; both old files import the new ones and
export the moved names, `WantEffect.mk`/fields included; locked closures unchanged).; `10940b5f5c` (`novelty`, `expectedInfoGain` and six lemmas move
verbatim from `WarMachine/PatternThetaNovelty` to `AIF/BetaNovelty`, Mathlib imports only; the old
file exports the eight names; locked closures unchanged).; `af39187f0d` (`AIF/TermsCascade` imports `BetaNovelty` and `WantTerm`
in place of the two WarMachine files and respells four qualifiers to the same constants; its closure
63/53 → 18/10; locked closures unchanged).; `cf690736c8` (R1: 25 opens in 22 AIF files and
`WarMachine/ActiveInferenceProfile:61`, plus `Selection`/`StepRecordPrecision` imports, repointed from the
WarMachine alias namespaces `PolicyPrecision`/`PolicySelection`/`PolicyPosterior` to the canonical AIF
ones; seven `ReindexObservations` qualifiers respelled to the same constant; 32 signatures byte-identical;
Turn 27/15 → 24/12, roots 72/22 → 69/19).; `63335dc1b3` (X1: `policyWeight`, `policyPosterior` and three
lemmas move verbatim from `WarMachine/OutcomeRiskKL` to `AIF/BasePolicyWeight`, one Mathlib import;
the old file exports the five; `Terms` imports the AIF home; three qualifiers in `Terms`/`Selection`
respelled to the same constants; `Ambiguity`/`Risk` drop an unused `open Holes`; 7 signatures identical;
Turn 24/12 → 21/9, roots 69/19 → 67/17).; `4886f000bc` (X2: `WarMachine/PolicyVariationalFreeEnergy` moved
whole to `AIF/`, only the namespace line changed; the old path exports all 31 public names; five AIF
files repoint import/open lines and `Terms` respells one qualifier; 31 signatures identical; Turn
21/9 → 22/9 and roots 67/17 → 68/17, one AIF module added, since `ExactBeliefTrajectory` still imports
the alias).; `b90f96b4d2` (X3: `StatePredictionError` and `BeliefTrajectory` moved whole to `AIF/`,
namespace/end lines and one import changed; the old paths export all 38 names; `BeliefUpdateRelations`
repoints its import; 38 signatures identical; Turn 22/9 → 23/8, roots 68/17 → 69/16).; `b5c9fff39f` (X4: the exact belief update, stored trajectory
and fixture, 15 declarations, extracted verbatim from `WarMachine/ExactBeliefTrajectory` to
`AIF/ExactBeliefTrajectory`; the old file exports them and keeps the `TokenCarriers` section unchanged;
20 client files repoint open/import lines; 18 signatures identical; Turn 23/8 → 18/2 with no cascade
module, roots 69/16 → 65/11).; `c28255da25` (X5: `WarMachine/PolicyHorizon` moved whole to `AIF/`, its import
and one open repointed to `AIF.PolicyRollout`; the old path exports all 17 public names and keeps its
PolicyRollout import; client files repoint import/open lines; 30 signatures identical; **Turn 18/2 →
17/0**, roots 65/11 → 65/10).; `a37ca590b2` (C1: the root-namespace descent-order core `Reach`,
`acyclicDescent`, `Below`, `IsMeet`, `hasMeets` and two rank lemmas moved verbatim from
`WarMachine/CascadeOrder` to `AIF/Cascade/CascadeOrder`, names unchanged; the old file imports it and
keeps the recorded-attempt families; 11 signatures byte-identical; Turn 17/0 with no `AIF.Cascade`
module, roots 65/10 → 66/10).; `2787ed7343` (C2: the interpreted-pattern kernel core of
`WarMachine/CascadeTransition` — `InterpretedPattern`, `guard`, `patternKernel`, `firstEnabled`,
`cascadeKernel` and their lemmas — moved verbatim to `AIF/Cascade/CascadeTransition` (Mathlib-only); the old
file imports it and exports 22 names incl. the structure's `mk` and fields; no client edits; 143 gates;
signatures identical modulo namespace; Turn 17/0 with no `AIF.Cascade` module, roots 66/10 → 67/10).; `31dde1d428` (C3:
`WarMachine/Proof2/CoApplicationKernel` and `Proof2/ContainmentOrder` moved whole to `AIF/Cascade/`, only
import/open/namespace lines changed; alias files at the old paths export all public names incl. the
fixture namespaces; Construction repointed (two imports, twelve qualifier respellings); 97 gates; 77
signatures identical modulo namespace; Turn 17/0, roots 67/10 → 68/9).; `0cd7c2fa34` (C4:
`WarMachine/FittedSquarePattern` moved whole to `AIF/Cascade/`, only import/open/namespace lines changed;
alias at the old path; Construction repointed (import, two opens, seven qualifier respellings); 17 gates;
20 signatures identical modulo namespace; Turn 17/0, roots 68/9 → 64/4).; `b7157851d5` (C5:
`WarMachine/DirichletLearning` moved whole to `AIF/`, only namespace/end changed; alias exports 23
top-level + 3 nested names; Learning and DirichletRelations import-repointed, one open repointed, and 30
`open DarkTower.WarMachine` lines removed from AIF files whose closures no longer contain that namespace;
no term respellings; 89 gates; 26 signatures identical modulo namespace; Turn 17/0, roots 64/4 → 64/3).; `8381a9c5d4` (C6:
`WarMachine/FiniteListGraphClosure` moved whole to `AIF/Cascade/`, only namespace/end changed (two
existing `native_decide` proofs moved verbatim); alias exports 26 top-level + 4 nested names; no client
edits; 23 gates; 30 signatures identical modulo namespace; Turn 17/0, roots 64/3 → 65/3).; `73393d2e2e` (C7:
`WarMachine/ThreeHalvesBlend` split: everything except `clickPolicy` and `clickPolicy_is_bag` moved verbatim
to `AIF/Cascade/ThreeHalvesBlend`, importing `AIF.Cascade.FiniteListGraphClosure`; the one other edit is
removing `private` from `placeholderSquare` (ruling 5, C7 only), which the kept `clickPolicy` uses; the old
file exports 377 names and keeps the two click declarations; CascadeOfSquares and five downstream AIF files
change open/import lines only; 22 gates; 379 signatures identical modulo namespace; native_decide 46 → 45 +
1, none added; Turn 17/0, **roots 65/3 → 64/1**, the one WarMachine module being the locked root
`WarMachine.ActiveInferenceProfile` itself).)

Notes on the moves (claude-67 consult, 2026-12-22):
- **Lock content now at `ac259b864e` (was `a0283eed93`; W4b `abf9ebb333` and XW2-r on top)** (mathlib4 `darktower`, local; none of the moves is pushed — whether
  to push so the lock is recoverable off this machine is Joe's call).
- **C7 visibility edit.** C7: `placeholderSquare` made public so the retained `clickPolicy` can use it;
  statement unchanged. This is not covered by "statement-preserving" as worded (the constant's internal
  name changes and it becomes visible to importers). C8 `3c6303bbc2` replaces it: `placeholderSquare`
  is back beside `clickPolicy` as `private`, verbatim, and `tokenTheory`, which its body uses, is public
  in the generic file instead (statement unchanged; the same note applies to it).
- **CascadeOrder root names: renamed (XW2-r `ac259b864e`).** `Reach`, `acyclicDescent`, `Below`, `IsMeet`,
  `hasMeets`, `reach_increases_rank`, `acyclic_of_increasing_rank` sat in the root namespace in
  `AIF/Cascade/CascadeOrder` (C1). They are now `DarkTower.AIF.Cascade.CascadeOrder.*`, with a root
  `export` of the seven names plus `Reach.single` and `Reach.tail`, so bare names still resolve;
  `_root_.Reach` no longer does (no tracked client uses it). Bodies byte-identical; only that file
  changed. This changes full names, so it is more than a move; it is recorded here and folded into
  the crosswalk v2 repin (Joe, 2026-12-22). Checked before: no other root declaration of these names
  under `DarkTower`, Mathlib or the lake packages (`R1ThreeAxes.Reach` is namespaced). Gates: 356
  positive targets pass, both negative witnesses fail at their `rfl`; closures Turn 17/0, roots 64/1.
- **Alias files stay, with an end condition.** No `DarkTower/AIF` module imports a pure alias path (census
  check; at `73393d2e2e` one did, `SoftmaxRelations` → `WarMachine.PolicyPosterior`, repointed in C8 `a0283eed93` with seven ruling-1 `Holes.` → `Carriers.` respellings; after it, 12 pure
  aliases, zero AIF importers).
  An alias is retired when its last WarMachine importer is next edited for another reason; no packet is
  spent repointing importers. Citations in futon2 and Hazel that name old paths are repointed at the
  next repin.)
