# Stocktake: what reads the click's choice, and what each reader gets today

Started 2026-12-08 at Joe's direction. On 2026-12-07 the click's choice changed from the judge's decision (action with kind and precedence, certificate, selection law, …) to `{:action :controller-score :selection-boundary :beta}`, and the click's target from a mission id to a cascade id. This file lists every reader of the old shapes and what it does on a click now. It is the content of the box "what follows the choice reads the choice's record" in the graph on the supplement page. Nothing is built from it until it is whole.

Behaviour words: WORKS; REFUSAL (a typed absence is written); SILENT (nil, empty or default, nothing written); CANNOT-FIRE (a check whose condition is never true); WRONG-MATCH; THROWS; NOT-REACHED.
Source words: "kimi" = from the named report, not checked by me; "checked" = I read the code at that place.

## Slice b: selection law, checkpoint, trace, learning

Source: `kimi-inv-b-law-trace-report.md` (E-kimi-task-533), read whole 14:43Z. Its file list was incomplete: a recursive grep prints 20 files with `selection-law` in futon2 src; the report examined 10. The rest are in slice b2 (E-kimi-task-535, running).

| reader | reads | reached by a click | today | source |
|---|---|---|---|---|
| runner close, the decision binding (:1475) | checkpoint `:controller-decision` | yes | WORKS | kimi |
| `repair-obligation` finding validation | checkpoint `:selected-action`, `:selection-reasons`, `:selected-mission` | when a click produces a finding | WORKS | kimi |
| `run-narrative/decision` | checkpoint `:controller-decision` | reads run records | WORKS | kimi |
| `full-loop-cli/selected-target` | checkpoint `:selected-mission` | yes | WORKS | kimi |
| trace publish after construction (:10227) | the judgement | yes, when the click gets past construction | WORKS; a click that ends before construction publishes nothing (known loss) | kimi; the early case checked by me earlier today |
| `trace/strip-decision` | `:selection-law` | yes | WORKS (persists the decision whole); its docstring describes the old shape | kimi |
| `token-outcome/freeze-prediction` (:9950) | `:selection-certificate`, action `:kind`, `:precedence` | yes | REFUSAL `:prediction-input-unavailable` | checked earlier today |
| checkpoint `:selection-reasons` | `:rank` | yes | SILENT (nil) | kimi |
| `cascade-feedback/selected-patterns` | action `:precedence` | yes | SILENT (empty patterns) | kimi; same finding by claude-32 earlier |
| runner :8922, cascade-feedback measurement | `[:selection-law :enacted-steps]` | yes | SILENT | kimi |
| runner :8992, pattern b-update effect | `[:action :accepted-increment :acceptance]` | yes | SILENT | kimi |
| runner :9144, run-ending record | `[:selection-certificate :focus-receipt]` | yes | SILENT (`:focus-receipt nil` written) | checked |
| runner :9253, learning ledger b-update | action `:precedence` | yes | SILENT | kimi |
| `loop-node-exercise/receipt` (called at :1565) | `[:selection-law :posterior]`, `:beta`, `:applied` | yes | see slice a: the receipt records typed refusals per node (slice b's "silent" was wrong); CANNOT-FIRE for the meta-algorithm branch | checked |
| `g-term-decomposition/from-result` | `[… :selection-certificate :g-term-decomposition]` | caller not found | SILENT (typed `:missing` returned) | kimi |
| `flight-runner/click-summary` | `:precedence`, `[:selection-law :candidate]`, `:unreached-wants` | flight clicks | SILENT (empty `:precedence`, no candidate) | kimi |
| `run-narrative/candidate-rows` | `[:selection-law :posterior]`, certificate candidates | reads run records | SILENT (posterior column nil) | kimi |
| futon3c `loop-learning/enacted-cascade-pattern` | `[:selection-law :applied]`, `:precedence`, `:chosen-action-mass` | reads run records | SILENT (nil, same as an abstention) | checked |
| futon3c `live-recommendation` (four functions) | `[:selection-law :applied]`, `:posterior`, `:softmax-weights` | reads run records | SILENT | kimi |
| futon3c `war-machine-pilot/judgement->dT` | `[:selection-law …]` | reads run records | SILENT (`[]`, same as an abstention) | kimi |
| `controller-authority/authorize` | `:selection-law`, `:controller-score` | no caller on the want path | NOT-REACHED; would throw | kimi |
| `strategic-habit/accumulate` | `[:selection-law :applied]` | no caller found | NOT-REACHED; would throw | kimi |
| `machine-policy-set` | ranked actions' `:type`, `:rank` | no caller found | NOT-REACHED; would throw | kimi |
| `:selection-boundary` | — | no reader found | written, read by nothing | kimi |

Counts for this slice (kimi's): 9 WORKS, 2 REFUSAL, 12 SILENT, 1 CANNOT-FIRE, 3 NOT-REACHED that would throw, 5 not determined.

Classified since in slice b2 (below): `selection_rationale.clj` (called from `war_machine.clj`), `meta_outcome_dataset.clj` (called from `outer_learning_manifest.clj`), `evidence_emit.clj` (called from `scripts/wm_scheduled_run.clj`), `decision_gate.clj`, `construction_receipt_lean_adapter.clj`; seven files taken to be producers only, unverified; three rows above marked not determined.

## Slice b2: the selection-law readers slice b did not examine

Source: `kimi-inv-b2-law-rest-report.md` (E-kimi-task-535), read whole 14:54Z.

A fact several rows depend on (kimi, not checked by me): the judge still runs on every click, as the producer of the readings; its decision still has the old shape; its choice is discarded. So code inside the judge (`decision-gate`, `q4-preference/carrier`, `family-canonical-g`, the judge's pattern-evidence menu) still runs on every click against an old-shape decision and its output is thrown away.

| reader | reads | reached by a click | today | source |
|---|---|---|---|---|
| `full-loop-cli/learned-repeat-authorized?` | checkpoint `[:outer-task-selection :outer-learning]` | continuous mode, after each click | SILENT, with a consequence: the key written today is `:outer/learning` (runtime :1869, :1969), so this is never true and continuous running stops on the second selection of the same target | checked (the read, the two writes, the stop at cli :121) |
| `meta-outcome-dataset/projection` | the action via `enacted-action` | at close when the manifest path is set | WORKS; writes the target under the old key name `:per-policy-argmax` | kimi |
| `meta-outcome-dataset` row builder :445 | — | same | writes a `:target-source` label naming a path that was not read (label only) | kimi |
| `cascade-selection/enacted-action` | `:action` first, old keys as fallback | yes | WORKS | checked |
| `terminal-receipt` (two rows) | certificate scoring; action `:kind` | yes | REFUSAL (as in slice a) | kimi |
| `scripts/wm_run_facts.clj` Q4 facts | `[:selection-certificate :selection-route]` | script over run records | SILENT (no Q4 row for a want record) | kimi |
| `decision-gate`, `q4-preference/carrier`, `family-canonical-g` | the judge's own decision | yes, inside the judge | WORK on the judge's decision; output discarded | kimi |
| `selection-rationale`, `evidence-emit` | a tick record's decision | only from the scheduled-tick scripts; whether those still run is not known | WORK there; never see a want decision | kimi |
| `construction-receipt-lean-adapter` | run-record decision | no caller outside its test | NOT-REACHED; would throw on a want record, and refuses every record that has `:outer/selection` | kimi |
| `enact/decision-lane-entry` | — | no caller | NOT-REACHED | kimi |
| `cascade-feedback/pattern-evidence-prior` | feedback metadata, not the decision | in revision rounds | WORKS | kimi |

Counts (kimi's): 12 WORKS, 2 REFUSAL, 2 SILENT, 2 NOT-REACHED, 1 wrong label.

## Slice a: the certificate and its parts

Source: `kimi-inv-a-certificate-report.md` (E-kimi-task-532), read whole 14:47Z. 50 rows over the `:selection-certificate` reading sites in futon2 src; none in futon3c. My grep counts 164 hits in 46 files against the report's 138; five scripts are not in it (slice a2, E-kimi-task-536, running).

Reached by a click (the report's rows 1-22, 48):

| reader | reads | today | source |
|---|---|---|---|
| `loop-node-exercise/receipt` (record `:loop-node-exercise`) | the certificate, with fallbacks | REFUSAL: status `:incomplete`, nodes R6, R13, R14 and one more typed `:refused` (`:candidate-space-not-retained`, `:policy-rollout-evidence-not-retained`, `:selection-posterior-not-retained`) | checked (the refusal kinds in the file). This corrects slice b's row for the same function, which said silent |
| `apparatus-certificates/receipt`: precision row | `:policy-precision-state` | REFUSAL `:precision-update-not-retained` | kimi |
| same: class-preference row | `:scoring` | REFUSAL `:no-scored-class-emission-candidate` | kimi |
| same: strategic-focus row | `:focus-receipt`, `:scoring` | REFUSAL `:focus-record-not-retained` | kimi |
| `g-term-decomposition/from-result` (called at persist :1608) | `:g-term-decomposition` | REFUSAL `:no-recorded-cascade-selection`. Slice b did not find this caller | kimi |
| run-ending classification, at persist and at close | `:focus-receipt` | REFUSAL `:focus-receipt-unavailable` | kimi; the nil read at close checked by me |
| `token-outcome/freeze-prediction` | certificate, action `:kind` | REFUSAL `:prediction-input-unavailable` | checked earlier |
| `terminal-receipt` G decomposition | `:scoring` | REFUSAL `:selected-candidate-g-not-recorded` | kimi |
| `terminal-receipt` action kind | action `:kind` | REFUSAL `:no-recorded-action-kind` | kimi |
| `scoring-input-receipts/habit-fold-snapshot` | `:selection-route` | writes `:ln-e-source :not-observed` | kimi |
| persist :1509, valence carry | `:precision-row` | SILENT | kimi |
| persist :1605, the record's `:decision` | selects `:selection-law`, `:selection-certificate`, … from the decision | SILENT: the record's `:decision` is a map of nils | kimi |
| `retained-reading-frontiers` | `:target-policy-field` | SILENT | kimi |
| `ranked-candidates` (checkpoint `:ranked-candidates`) | `:candidates`, posterior | SILENT (rows say `:f-status :not-recorded`) | kimi |
| `previous-run` terminal and choice | `:q6`, action `:policy-key` | SILENT | kimi |
| `outer-learning-manifest` → `meta-outcome-dataset/projection` | `:selected-canonical-cascade :digest` | SILENT: a nil digest is written to the learning manifest on production clicks | checked (the read at :98-101); reachability is kimi's |
| `selection-world/live-enumerated-targets` | `:candidates` | SILENT (empty target list) | kimi |
| `meta-terminal-injury/partial-frontier-continuation?` | `:reading-frontier`, decision `:status` | CANNOT-FIRE | kimi |
| `cascade-selection/enacted-action` | `:action` first | WORKS | kimi |
| `want-execution/authoring-judgement` | — | WORKS: the want path builds a certificate-shaped map itself for the square-authoring step | kimi |

Counts for the reached rows (kimi's): 12 REFUSAL, 8 SILENT, 3 WORKS, 1 CANNOT-FIRE.

Not reached, by the report (rows 23-47): 8 judge-only, 5 flight-only, 1 off-click script, about 10 with no caller found in src (`preference-audit`, `focus-receipt/attach` and `build`, `policy-precision-carry/family`, `selected-reading/discharge-status`, the Lean adapter's record readers, `cascade-evaluation-trace`, `progress-read`, `revision-scanner`, `enactment-habit/policy-key-for`, `run-narrative`'s certificate readers).

Disputed by me: row 44, `d-predecessor-task-authority/context` (runner ~:10156), is given as not reached because "the want path has no cascade-execution phase". The runner has that phase (:9806) and slice b reports the lines just below :10156 as reached on a want click. Probably reached, reading a nil certificate. Sent back in slice a2, with the question whether flights run over want records (which would make the five flight-only rows reached).

## Slice a2: five scripts, the disputed row, flights

Source: `kimi-inv-a2-certificate-rest-report.md` (E-kimi-task-536), read whole 15:00Z.

| reader | reads | reached | today | source |
|---|---|---|---|---|
| `d-predecessor-task-authority/context` (runner :10155) | `[:selection-certificate :token-belief-stage :prospective-carry]`, `:precision-family` | yes, whenever cascade execution returns `:cascade-ready` (slice a's row 44 was wrong; its author corrected it) | REFUSAL: `:prospective-carry-not-retained`, and close records `:prospective-carry-unavailable`; `:precision-family` nil | checked (the reads in `context`); the path conditions are kimi's |
| `scripts/wm_report_card.clj` cascade section | `[:decision :selection-certificate]` of the run record | yes: futon3c `runner_service` generates the report card after every verified close | writes its own "absent" markers for candidates, scoring, G decomposition, chosen locator | kimi |
| `scripts/wm_run_validity.bb` | the certificate's `:policies` | manual only | would report a want record invalid, 0 of 5 | kimi |
| `scripts/futon2/report/war_machine.clj` (two sites) | the judge's own decision and previous judge trace | yes, inside the judge | WORK on the judge's decision | kimi |
| `scripts/argue_tick_record.bb` | certificate candidates of a tick file | manual | empty argument list | kimi |
| flight readers (slice a rows 39-43) | certificate of run records | flights are started only by hand (`flight-driver --run`), over the click endpoint; none has run since 2026-12-07 | would be reached by the next flight; not yet fired on want records | kimi |

## Slice c: the action and the target id

Source: `kimi-inv-c-action-target-report.md` (E-kimi-task-534), read whole 14:51Z. 54 rows. Its grep list covers futon2 src; futon3c and scripts were searched for one name only.

Shape facts (checked by me: `selected-target` :3576, `mission-target-id`, the `subject-` branch of `validate-revision-evidence-role`): the want action's `:id` and `:cascade-id` are the cascade id `<mission>#c-…`; its `:target` is the bare mission id; it has no `:kind` and no `:type`; its `:precedence` is a map `{:co-apply …}`, not a vector. The runner's own `target` (from `selected-target`, which falls through to `:cascade-id` when `:kind` is not `:cascade-candidate`) is the cascade id, and so is the checkpoint's `:selected-mission`.

| reader | reads | today | source |
|---|---|---|---|
| `mission-entry` (registry lookup for construction) | runner `target` against registry ids | WRONG-MATCH: `mission-target-id` returns `M-foo#c-…` unchanged, no registry entry equals it | checked (the two functions); the effect on construction is kimi's |
| `standing-decision-readback` | runner `target` against a standing record's `:entity/id` | WRONG-MATCH (also printed by kimi-2, E-kimi-task-530) | checked |
| `validate-revision-evidence-role` at close | `:selected-mission` against a `subject-*.edn` record's `:entity/id` | WRONG-MATCH, and THROWS `:subject-entity-mismatch` when such a pair exists | checked (the throw); reachability kimi |
| Lean adapter `enactment-grounding-input-from-run-record` | action `:kind` against the terminal receipt's `:action-kind` | throws `:adapter/terminal-receipt-mismatch`; whether a click reaches it is inferred | kimi |
| `selected-entity-belief` `:entity-id` | runner `target` | works, but the entity is named by the cascade id | kimi |
| author prompt | runner `target` | works; the author is given `<mission>#c-…` as the target's name | kimi |
| `repair-obligation` `:target` | `:selected-mission` first | works; an obligation from a want click is keyed by the cascade id | kimi |
| `selected-cascade` (checkpoint `:selected-cascade`) | action `:kind` | SILENT (nil; nothing written) | kimi |
| `ranked-candidates` | posterior | SILENT (`[]`) | kimi; same as slice a |
| `previous-run` predecessor targets | earlier runs' ranked rows | SILENT: want runs contribute no targets | kimi |
| `learning-trial-ledger/producer-of` | `:selected-cascade :precedence` | SILENT | kimi |
| `selection-world` candidate targets | certificate candidates | SILENT | kimi; same as slice a |
| `run-narrative`, `cascade-structure`, `flight-runner` | `:precedence` as a vector | SILENT (a map read as a sequence gives nothing useful) | kimi |
| `:policy-nondiscrimination` check (:10137) | posterior of ranked rows | CANNOT-FIRE (empty ranking passes) | checked earlier |
| `repair-action?`, `historical-action?`, `stop-line`, trace repair gate, `repair-discharge` | action `:type` | CANNOT-FIRE; these are the repair branches Joe's ruling of 2026-09-19 took out of ordinary clicks | kimi; consistent with the earlier repair-route finding |
| 20 further sites | `:target`, `:id`, `[:precedence :co-apply]`, arrangement | WORKS: cascade execution, occurrence minting, habit reinforcement event, mission contract, `learning-trial`, `attempt-learning`, compiled construction, resume | kimi |

Counts (kimi's): 20 WORKS, 11 SILENT, 5 CANNOT-FIRE, 3 REFUSAL, 3 WRONG-MATCH (one throws), 2 not determined, 15 judge-only or uncalled.

## What the slices show so far (facts, no choice made)
- Readers that take only `:controller-decision`, `:selected-action`, `:selected-mission`, `:selection-reasons` from the checkpoint work unchanged.
- Readers that test `[:selection-law :applied]` treat a want choice exactly as they treat an abstention. Three of them are in futon3c and read run records after the click.
- Readers that find patterns through the action's `:precedence` get none. The want entry names its patterns elsewhere; no join key is stated.
- About a dozen readers of the certificate record a typed refusal on every click (slice a); about twenty readers across both slices write nothing.
- The two slices disagreed on two readers (the loop-node receipt; the caller of the G decomposition). Rows from one report alone are not settled.
- One place on the want path already builds a certificate-shaped map for a step that needs one (`want-execution/authoring-judgement`).

## The whole, as of 14:51Z (two follow-up slices still out)

Every reader that misbehaves does so because of one of four changes of shape, none of which was stated anywhere as a change:
1. **The decision has no selection law and no certificate.** About 12 readers record a typed refusal on every click; about 20 write nothing; several treat a want choice as an abstention.
2. **The action has no `:kind` and no `:type`.** One refusal, one typed absence, one throw in the Lean adapter, several empty results; the repair branches correctly never fire.
3. **The action's `:precedence` is a map.** Readers that expect a vector get nothing; readers written for `:co-apply` work.
4. **The runner's target is the cascade id while the action's `:target` is the mission id.** Three comparisons never match (registry lookup, standing decision, subject revision pair, the last of which throws); obligations, the entity belief and the author prompt are named by the cascade id.

A fifth, found in slice b2: **a key renamed on one side only.** The learning certificate is written as `:outer/learning` and read by continuous mode as `:outer-learning`; continuous running therefore stops whenever the same target is selected twice.

Also from slice b2: the judge still runs on every click to produce the readings, and code inside it that gates and certifies its choice still runs, with the result discarded.

All five slices are read as of 15:00Z. Not settled: rows marked "kimi" rest on one report; the first two reports disagreed on two readers and one row of slice a was wrong, so about one row in thirty of those may be wrong. Not searched: test namespaces (so "no caller" means none in src or scripts), and futon3c beyond the names grepped.

Approximate totals over the slices, for sites a click or its close reaches: 35 work, 15 record a typed refusal or absence, 25 write nothing, 7 cannot fire, 4 compare against the wrong shape (one throws, one stops continuous running).

## S4 answered (15:47Z): the click's target is the mission; the cascade travels under its own key

Source: claude-8's step-1 report `c8-shot1-s4-step1-report.md` (read whole; the three commits, the `selected-cascade` gate, `cascade_revision.clj:151` and my 02:12Z entry checked by me).

- History: `05b856f89` (2026-09-21, "Fix cascade selection to carry the mission target through the full loop") made the target the mission id and put the cascade id under `:selected-cascade`, gated on `:kind :cascade-candidate`, with a test naming seven readers. The want action has no `:kind`, so since 12-07 it takes the older fall-through and the 09-21 fix is undone for it. No 12-07 commit touched the function.
- No design note says the target should be the cascade id. One entry accepted it for the revision prompt only: mine, 2026-12-08 02:12Z ("no src change"). That choice is withdrawn.
- 23 consumers of `target` / `:selected-mission` listed; none needs the cascade id under that name. Beyond the three in the stocktake, these also need the mission id: grounding's `:discharge/mission`, `cascade-revision/revise` (`:target-mismatch`), the history check in `receipt_construction` (:342), obligation keying.
- Answer: for a want entry `target` is the action's `:target`; the cascade id is `:selected-cascade`; nothing parses the `#c-` suffix; prompts name both. Done by one named predicate used by `selected-target` and `selected-cascade`, not by adding `:kind` to the want action (what the want action's kind is belongs to S2).
- Found beside it, not part of S4: the revision producer refuses a want action for lacking `:kind` (`cascade_revision.clj:151`). Goes to S2.
- Build: packet `c8-shot1-s4-step2-build.md`, with claude-8.

## S4 built (16:10Z); full run pending

claude-8's `d017b745f` cherry-picked to main as `004350158`; review fixes by me `d976af792`. Report `c8-shot1-s4-step2-report.md`.

- Source: one predicate `cascade-over-mission?` (judge cascade by `:kind`, or an action with both `:cascade-id` and `:target`), used by `selected-target` and `selected-cascade`; a `SELECTED CASCADE` line in five prompts. `build-entry` untouched. Read by me in the diff.
- Tests: the 09-21 readers test runs a want entry (seven readers hold the mission id, four hold the cascade id under `:selected-cascade`); new tests for the registry look-up, the standing read-back and the revision subject, each with the cascade id as its bad case; the three 02:12Z tests back to the mission id; the test helper's `<mission>#…` allowance removed.
- Review findings fixed by me: two readers from the 09-21 test (the morning-brief queue item and the tripwire finding's target) had been dropped from the re-aimed test without being reported; restored on the want entry. One row of a 09-21 precedence test expected the cascade id for exactly the want action's shape; it now expects the mission, with a new row for an action with no `:target`.
- Not re-executed by me yet: claude-8's own after-run was in a worktree with the source-drift check stubbed. A full run of the runner test namespace on main is in progress (`/tmp/c27/s4-main-full.log`); S4 stays red on the page until it is read.

Carried to S2 (shot 3): the novelty identity of a run (`effective-run-identity`) takes `:policy-id` from `[:action :policy-key 2]`, which the want action lacks, so it is nil and the novelty guard is `:incomparable` on every want click, before and after this change (a check that cannot fire; printed by claude-8). After S4 the identity's `:target` is the mission, so shot 3 must put the cascade id into the identity (`(:policy-id entry)` holds it) or two cascades over one mission will be told apart only by their check sets. Also carried: `cascade_revision.clj:151` refuses a want action for lacking `:kind`.

## S5 restated (16:26Z): the box is "nothing stops a click from repeating identical work"

Source: claude-8's `c8-shot2-s5-step1-report.md` (read; `6610a532a`, `a04b157d2` and the single caller of `continuous!` checked by me).

- The reader I called "an old key" reads a certificate whose producer (`meta_live_outer_selector`) was deleted on 2026-10-28 under Joe's ruling that removed the outer selection machinery. It is not a renamed key: nothing computes "a repeat is authorised" any more. The modern `:outer/learning` records only that the previous click's ending was consumed. My stocktake line "a key renamed on one side only" was wrong.
- `continuous!` is called only by the CLI subcommand; unattended running is `futon3c/scripts/wm_click_repair_loop.py --continuous`, which clicks over HTTP and has no repeated-target check (its stops: stall, repeated alert signature, repeated identical-input refusal, budget, STOP file). So the stop I reported as halting unattended running halts a mode nothing scripted uses.
- After shot 1 that CLI stop would fire on any two grounded clicks on one mission, which is ordinary progress.
- What protects every caller is the runner's duplicate-run guard (`effective-run-history`), and it is `:incomparable` on every want click (policy id and Giraffe manifest sha nil). That is the real gap.
- Intended answer, pending the second check: make that guard able to fire on a want click and to tell two cascades over one mission apart; then delete the CLI repeat stop and `learned-repeat-authorized?`, naming the guard as their replacement.
- Open before building (step 1b, with claude-8): `blocking-rows-for-target` excludes by target alone. Once identities are comparable and index rows carry the mission id, one finished want click might shut the whole mission out of later selections.

## S5 answered (16:29Z)

Source: claude-8's `c8-shot2-s5-step1b-report.md` (read whole; checked by me: `blocking-rows-for-target` has no caller in src or scripts, commit `1cbe9f55b` of 2026-11-01, the pinning test exists, the identity map at runner :10576-10581).

- My worry was unfounded: exclusion of a target before selection was removed on 2026-11-01 (audit decision, "Inner `require-novel!` unchanged"), and `completed-inner-work-does-not-remove-open-tasks` pins that finished work does not remove a target from outer selection. One finished click cannot shut a mission out.
- The only guard is the post-construction `require-novel!`: it refuses when target, Giraffe manifest, policy id, check set, mission source (and base head when both have one) all equal an earlier finished, measured run.
- On a production want click only `:policy-id` is nil (the Giraffe sha was nil only in test fixtures). Index: 322 rows, 50 comparable, 33 finished work; last comparable row 2026-11-07 (claude-8's print).
- Answer: for a want entry `:policy-id` is the action's `:cascade-digest`. The command-line repeat stop and `learned-repeat-authorized?` are deleted with the guard named as replacement. Finished work still does not remove a mission from selection.
- Named differences: the guard does not catch the same work repeated after an unrelated commit moved the base head, nor a repeat of work whose earlier run was not finished and measured.
- Found, not placed yet: `:compiled-check-set-sha256` is the hash of an empty list on both paths, so that key tells no runs apart. The repair loop's "identical input" stop reads `:pick-not-below-abstention`, not the duplicate-run refusal.
- Build: `c8-shot2-s5-step2-build.md`, with claude-8.

## S5 done (16:58Z)

`b1bcf8b76` (identity: `:policy-id` falls to the action's `:cascade-digest`; four runner tests on a real want entry) and `1efc501ce` (command-line repeat stop and its two tests deleted; message names the replacement and the two repeats the guard does not catch). Diff and assertions read by me; the reverted-line bad case was run by claude-8, not by me. Full run on main of the runner and command-line namespaces, read by me: 270 tests, 120 failures, 9 errors; the failing set is the same 22 tests as after shot 1, none joined.

## S2 answered (16:58Z): the want action carries `:kind :want-cascade`

Source: claude-8's `c8-shot3-s2-step1-report.md` (read whole). Its method: a tracing probe that logs every read of `:kind`, `:type`, `:policy-key` on the want action during four real want-path test clicks, and a counterfactual probe with `:kind :cascade-candidate` added. I have not re-run the probes or checked individual rows in code; the answer below rests on its printed tables.

- 18 readers reached on a click, plus the terminal receipt at close. Seven are repair gates on `:type` that are correctly false.
- Calling the want action a `:cascade-candidate` changes three readers and none then handles it correctly (the old constructor mis-reads the precedence map; revision refuses differently; the habit view gets a nil key).
- No design document states a kind.
- Answer: its own kind, `:want-cascade`, set where the action is built; `cascade-over-mission?` tests the kind by name and drops the shape test; each reached `:kind` reader gets a named branch that keeps today's behaviour. Not `:reading-policy`, which already names the judge's keyed reading-policy families.
- Carried to S1: `previous-run/choice`, the terminal receipt's action kind (the record's decision keeps no action).
- Found beside it: `construct-selected-action` is not reached in production; no want-path test builds its entry through the production constructor (the test helpers stub both the cascade execution's compiled digest and the construct function); nothing pins the revision step's refusal. The build packet asks for the first of these to be fixed if it is a helper change, and reported if it is more.
- Build: `c8-shot3-s2-step2-build.md`, with claude-8.

## S2 done (18:21Z)

`1e59debfc` (claude-8's `046f9a9c2`) and my review fix `de3d528f4`. Report `c8-shot3-s2-step2-report.md` read whole; src diff, the reader test and the per-branch tests read by me. I did not re-run claude-8's probes or bad cases.

- The kind is set in one place, `want-execution/build-entry`. `cascade-over-mission?` tests the kind by name; the shape test is gone.
- Named branches, behaviour unchanged: `freeze-prediction` (same refusal, plus `:action-kind`), `revise-from-blocker` (`:want-cascade-is-bound-not-provisional`), `policy-view` (nil), `selection-event` (`:want-cascade-habit-not-kept`).
- One difference from the packet: `construct-selected-action` throws a typed construction failure for a want cascade instead of returning a refusal map, because the construction phase does not read a returned map's `:status` (claude-8's first gate run: the refusal map passed as a construction).
- One reached reader is left unnamed and listed: `d-predecessor-task-authority/context`, a guard that refuses only `:algorithm`.
- `want_cascade_kind_readers_test`: fails when a function not on its list reads the want action's `:kind` during two real test clicks. It cannot tell a named branch from a default.
- Identity: the cascade digest is unchanged by the kind (claude-8's print; this corrects the step-1 report and my assertion message). The whole-action digest, `candidate-identity` and the d-predecessor identity change. No sealed record on disk held one.
- Full run on main, read by me: 362 tests, 121 failures, 9 errors, 23 failing tests: the 22 of `/tmp/c27/s5-main-failing.txt` plus `w1-a-want-cascade-resumes-through-d4-to-construction`, which is in a namespace my earlier runs did not include, fails in claude-8's baseline at `1efc501ce`, and fails at the same place (`:pre-author-baseline-durability-disabled`). `w1-a-reviewer-objecting-twice-holds-the-click-typed` failed in claude-8's worktree runs (base and branch) and passes on main; not looked into.
- Not closed, placed under R16: no want-path test builds its work through `compiled-cascade-construction`. The tests' stubbed executions carry no compiled digest, so a new helper `with-lane-construction` sends them through the old lane constructor, which production now refuses for a want cascade. About 15 runner tests assert on that lane construction.
- Carried to S1: `previous-run/choice` (`:foreign`), the terminal receipt's `:action-kind`, what a want cascade predicts, whether a habit is kept, the construction phase ignoring a refusal map's `:status`.

## S3 answered (18:29Z): one function gives the action's patterns; readers split in two parts

Source: claude-8's `c8-shot4-s3-step1-report.md` (read whole). Checked by me in code: `chosen-summary`, `enacted-step-pattern` and its use at the close, `cascade-feedback/selected-patterns`, `learning-trial/precedence-analysis`. Not re-run: its trace over 11 test clicks and its prints.

- Correction to this file's S3 rows: the vector readers do not all return nothing. Applied to the map, `first` or `mapv` returns the map entry `[:co-apply {…}]` as if it were one pattern. `chosen-summary` writes that into the run record's `[:decision :chosen :precedence]` on every want click; `flight-runner/click-summary` builds the same value (the row above saying "empty" is wrong); `enacted-step-pattern` returns it as the enacted pattern with `:id nil`; `cascade-revision/pattern-ids` puts it in the revision receipt.
- `cascade-structure` returns a typed absence and is no longer reached by a want action.
- At the close, the enacted pattern's `:produces` is nil, so the declared tokens are the empty set and the accepted-increment check's conjunct (b) has nothing to check; a want close is judged on (a) and (c).
- No producer of a vector precedence for a selected action is reachable on a click (claude-8, inferred). Vector branches serve old records.
- `learning-trial/precedence-analysis` already returns the patterns in unit order for both shapes and `:held` on a malformed map.
- Answer: (a) one function, built on `precedence-analysis`; no per-reader map branch. Part 1 (packet `c8-shot4-s3-step2a-build.md`): readers that write a record or show something: cascade feedback, the run record's chosen summary and the flight summary, surprises in the author prompt, the revision receipt, the run narrative; the two runner lines that test the map shape to mean "want cascade" test the kind instead. Part 2, after its own check: the close's declared tokens (changes a verdict: a want close accepted today can then fail (b)) and the ledger's `producer-of` / `theta-key` (starts attribution, so the b-update would write the ledger).
- Open for part 2: which pattern is "the enacted step" of a co-apply cascade. Unit order's first is not the same as the enabled frontier (`policy/enacted-step-of`).
- Not followed: on the compiled route the construction has no `:precedence` key of its own; four readers of that key get nil.

## S3 part 1 done (19:05Z)

`7fc7bc224` (claude-8's `9725b5141`). Report `c8-shot4-s3-step2a-report.md` and the src diff read by me; I ran `pattern-ids-of` on a vector of bare ids, a vector of maps and `[]` (all `:present`). Not re-run: claude-8's prints and bad case.

- `learning-trial/patterns-of` (on `precedence-analysis`): `:present` with patterns, `:absent :no-precedence`, or `:held` with the finding. `pattern-ids-of` reduces to ids.
- Readers now calling it: cascade feedback, `chosen-summary` and the flight click summary (shared `runner/chosen-precedence`), `surprise/records-for-action`, `cascade-revision/pattern-ids`, three places in `run-narrative`. Each passes a held or absent value on under a name (`:precedence-finding`, or `:unavailable :selected-precedence-unreadable`).
- The two runner lines that tested the map shape to mean "want cascade" test `:kind :want-cascade`.
- Tests: each reader on the map, on a vector of the same patterns, on a map without `:units`; a click-level assertion that the run record's chosen precedence holds the unit ids; a test that fails when a function off its list iterates the want precedence map during two clicks. Its list marks one entry `:shot-2b`: `enacted-step-pattern`.
- Changed beyond the packet: an action with no precedence now records `:precedence-finding` in place of `:precedence []` in the chosen summary; in cascade revision, two unreadable precedences compare equal, so such a proposal is dropped as no change.
- No run record on disk holds the map entry (claude-8's search).
- Full run on main, read by me: 420 tests, 121 failures, 9 errors, the same 23 failing tests as `/tmp/c27/s2-main-failing.txt`.
- Left for S3: `enacted-step-pattern` at close; ledger `producer-of` and `theta-key`; futon3c `loop-learning/enacted-cascade-pattern`, `first-acting-pattern` (two copies) and the pilot log line, which read the action itself; `scripts/wm_run_facts.clj` on the candidate side.
- Not settled: the flight's `enact-fn` now gets one step per pattern, keyed by unit id; whether a flight's interpretations are keyed by those ids is unknown without a flight.

## S3 part 2 answered (19:32Z): named, behaviour unchanged; the close's check is placed under R16

Source: claude-8's `c8-shot4-s3-step2b-check-report.md` (read whole). Checked by me in code: the close's reduction of tokens to their second element, the `keyword?` test before the b-update, the `:no-declared-product-measured` branch, `acceptance-criterion-block`. Not re-run: its traces over 76 tests and its constructed close.

- For the judge's vector cascade the enacted step was one pattern per click, the first whose guard holds (PROOF-wm-works ⟨1⟩6). A want click records no enacted step.
- On the production route one want click asks the author for every compiled step; the prompt lists each step's completion check. No test click reaches the author on that route.
- The want cascade's units declare `:regularity-stands` tokens. Nothing measures them; the only measured token is the want's checkbox token. The compiled steps' completion checks are a third thing, keyed by occurrence ids, a different set of ids from the units.
- So reading the units' tokens at the close (first unit, all units, or the enabled ones) makes the produced-results check fail every want close that gets that far, for the form of the tokens, not for the work. Of 97 want closes in the tests none is accepted today, so none would change.
- The ledger: with the corrected read the update still attributes nothing (the effect it asks about is the checkbox token, which no unit declares; and the runner credits only keyword pattern ids). The update's result goes to a retained file nothing reads. Test want clicks admit no trial rows.
- Answer: `enacted-step-pattern` returns a named absence for a want cascade (it asks every compiled step); the close record says by name that its declared tokens are not read for a want cascade; the ledger's `producer-of` reads through `patterns-of` with unchanged results. No verdict changes.
- Placed under R16: what the close of a want click checks. The candidate that agrees with the prompt is the compiled steps' completion checks, measured by the pattern-domain measurement; whether that runs on a production want click is not known.
- Placed under R12: attribution of an accepted want close to a pattern (token forms, vector ids).
- Found beside it: on a compiled construction the revision prompt says "ACCEPTANCE CRITERIA: not stated" because the block is handed the action, not the construction. In the build packet as a fix if small.
- Build: `c8-shot4-s3-step2b-build.md`, with claude-8. After it, S3 has the three futon3c readers left.

## S3 part 2 done (20:18Z)

`9c8eaef60` (claude-8's `1b4d9faad`). Src diff read by me; summary read; the report file not read whole this turn. Run by me: the ledger's derived keys over the 12 rows of the real ledger, before and after (identical: five pattern families, all attributed).

- `enacted-step-pattern`: for `:kind :want-cascade`, no pattern and `{:status :absent :source :want-cascade :reason :want-cascade-asks-every-compiled-step :units […]}`; every other action takes the unchanged vector path.
- The close record carries `:declared-tokens-finding {:status :not-read :reason :want-cascade-close-checks-not-settled :box "R16"}`; `evaluate-close` untouched.
- The lane-route prompt block names the absence.
- `producer-of` reads through `patterns-of`; an unreadable precedence gives `:precedence-not-read` where it gave `:no-declared-producer`. Ledger readers treat any map-valued key as unattributed, so counts do not move.
- `scripts/wm_run_facts.clj` reads candidate precedences through `pattern-ids-of`.
- The revision prompt on a compiled construction is handed the construction and lists its completion checks; test on the frozen construction, bad case caught (claude-8).
- A `:cascade-candidate` action with a map precedence (the retained 10-22 construction) still takes the vector path and falls back as before; no producer of one is reachable on a click.
- Full run on main, read by me: 441 tests, 121 failures, 9 errors, the same 23 failing tests as `/tmp/c27/s3a-main-failing.txt`.
- Not checked by claude-8 or me: that a real revision keeps the construction's kind and plan, which the revision prompt fix relies on.
- Left for S3: the three futon3c readers; check with kimi-2 (E-kimi-task-538).

## S3 done (20:19Z); three futon3c readers moved to S1

Source: kimi-2's `kimi-s3-futon3c-readers-report.md` (read whole; E-kimi-task-538 closed). Checked by me in code: 10 `:precedence` lines in futon3c/src in three files; the `:selection-law :applied` gate in `loop-learning` and in the pilot's `judgement->dT`; `live-judgement` reads `GET /api/alpha/war-machine`; no code caller of the pilot's begin/close cycle; `cascade-shape-g` builds the judge's candidates with a map precedence.

- The four futon3c sites (`loop-learning/enacted-cascade-pattern`, `live-recommendation/first-acting-pattern`, the pilot's `first-acting-pattern` and its log line) read the scheduler snapshot's judgement, which is the judge's decision made at scan time. No path puts the click's choice there. Three of the four are also gated on `:selection-law :applied`, which the click's decision does not carry.
- They are wrong on the judge's own decision too if its action has a map precedence (kimi-2, inferred; the endpoint returns 503 today, the scheduler has not ticked in this JVM).
- So they are not readers of the click's action. They are readers of the judge's law, and are counted under S1 with `scripts/futon2/report/war_machine.clj` :4497 (S1: 32 → 36).
- S3 as called is done: in futon2, every reader of the click's action that a want click, its close, or a reader of its record reaches gets the patterns from `learning-trial/patterns-of`, or says by name what it does with a want cascade. Left on the list and not reached by a want click: the B16 set (`revision_scanner`, `parameter_novelty`, `selection_rationale`, `decision_gate`, the two pattern-graph views, `strategic_habit`), still vector-only.

## S1 answered (20:29Z)

Source: claude-8's `c8-shot5-s1-step1-report.md` (read whole by me). Checked by me in code on main `d86e53b7d`: `g-term-decomposition/from-result` reads only the certificate's key and otherwise writes `:no-recorded-cascade-selection`; `selection-world/live-enumerated-targets` reads `[:selection-certificate :candidates]`; `chosen-summary` adds `:candidate` only when the law has it; `ranked-candidates` builds rows from the law's posterior; `class-preference-row` reads the certificate's `:scoring`; the runner keeps `(mapv :cascade-id (:policies result))` at :3431. Not re-run by me: claude-8's probes (logs in `~/notes/claude-8/s1-step1/`).

Corrections to earlier rows:
- "The record's `:decision` is a map of nils" is wrong. The record's `:decision` has three keys (`:abstention`, `:chosen`, `:g-term-decomposition`); the law and certificate keys are not there at all.
- Readers the stocktake lacked: `chosen-summary`'s `:candidate` read; `previous-run/typed-outcome`; `apparatus-certificates/consumed-target-classes`; `loop-node-exercise/require-complete!`, which writes a partial `:selection-certificate` onto the decision of a held cell; `full_loop_runtime/reselect-q6-refusal` :1251, which reads the certificate of a judge it calls itself.
- The want entry has keys named `:selection-law` and `:certificate`, but they hold only the cascade digest (from `selection-identity/bind-entry`).

Where the judge's decision goes: `run-aif-readings` calls the judge and keeps its digest and its thetas; the decision is not kept. In tests the judge is a stub.

What the want selection has that corresponds to a certificate: every scored policy with its score terms (`after-selection` `:policies`), the rule (`:selection-order`, strict minimum of G, ties refused), the menu ids and their digest, and the bound entry's score checked against the Lean port. What is dropped before the record: the scores of the policies that were not bound (only their ids are kept). The want selection computes no posterior over cascades and no chosen-action mass.

Readers by what they need (claude-8's classes; counts by primary class):
- A, 11: the fact is on the choice under another name (rank, candidate id, menu, action kind, route, cascade digest, precision row when beta is computed).
- B, 5, and half of 3 mixed: the fact is computed by the want selection and dropped (score terms of every scored policy).
- C, 7, and half of 3 mixed: only the judge's law has it (posterior and mass; class-emission scoring; the strategic focus receipt; the token-belief carry and precision family; Q4 rows).
- D, about 9: they read the judge's own decision or a tick record, never the click's choice.
- E, 7: reached only for kinds of action a click no longer produces.
- Already named or working, 4. Carriers that copy what is there, 2. Not determined, 1 (`retained-reading-frontiers`).

Answer: one function that every A and B reader calls to get the facts of the choice, reading both the judge's shape and the want shape; the want decision keeps the scored policies with their terms under a key of its own; C readers get a named "not applicable: the want choice has no posterior" (or the matching reason), behaviour otherwise unchanged. The old key names are not written on the want decision: with the old law name about 9 gates would pass and then read a posterior and mass that do not exist; filling the posterior would invent a mass (claude-8's bad case: `ranked-candidates` returns a row only when handed a posterior of 1.0).

Parts, smallest first:
1. Keep the scored policies on the decision; the function; two readers that write into every record or checkpoint today: `g-term-decomposition/from-result` and `selection-world/live-enumerated-targets`. Packet `c8-shot5-s1-part1-build.md`.
2. The other A and B readers through the function (rank, candidate, the precision rows, terminal receipt, route, scripts, the candidate rows of the three mixed readers). `previous-run`'s `:q6` against the outer repeat comparison is inferred; compare the contents first.
3. C readers named; the two carriers write a named absence; `require-complete!`'s partial certificate; `retained-reading-frontiers` determined. One trace test that fails when a reader not on the list reads the old keys on a want click.
4. D: what the futon3c displays and the report script show, given that they read the judge's scan-time decision and not the click's choice. Check first.

Placed elsewhere:
- `d-predecessor-task-authority/context` (C) feeds the universe the close's measurement filters by, so it is an input to a verdict. Its named branch is part 3; what the universe should be for a want click belongs with R16 (what the close checks).
- Whether the want choice should have a posterior belongs to R6 (the checklist's R6 row already says the posterior "does not choose the live cascade"). Class-emission preference: R20 (Lean `R20Witness` names `class-preference-row`) and checklist R10. The focus receipt: Lean R15/R20 prose only.
- E readers are listed and not changed.

## S1 part 1 done (21:05Z)

`a66c2166e` (claude-8's `ba48f34ca`). Report `c8-shot5-s1-part1-report.md` read whole; src diff read whole; the test file's first 60 lines read. Checked by me: `:selection-boundary :outer-selection` is written at one place in src (runner :3516), which is what `choice-facts/want-decision?` keys on.

- The want decision carries `:want-selection/scored-menu`: the target, the tie rule (the same def `:selection-order` uses), the score law, and every scored policy's id and score. No posterior, mass or rank.
- `futon2.aif.choice-facts/facts` returns one shape for the judge's decision and the want decision: kind of choice, chosen id, rule, score law, candidates with G and terms in their own law's names, and the posterior (the judge's, or `:not-applicable`). A want decision without its menu, nil, or neither shape is a named absence with no candidate list.
- `g-term-decomposition/from-result` and `selection-world/live-enumerated-targets` read through it. On the test click the record's decomposition is present with the chosen policy's terms (was `:no-recorded-cascade-selection`), and the enumerated targets hold the mission (was empty).
- Bad cases printed by claude-8, not re-run by me: menu removed gives the named absence in both readers; keeping ids only fails the two-policy test; the stub judge's output is identical before and after.
- `capture` no longer counts an absent enumeration as zero tasks.
- Full run on main by me: the 17 namespaces plus the new one; the same 23 failing tests as `/tmp/c27/s3b-main-failing.txt`.
- Changes outside the two readers: `wm_run_validity`'s g-terms check will read `:ok` on new want records; the selection cell's ground hash now covers the menu.
- Not determined: whether a production want click retains an outer population, in which case `capture` does not call `live-enumerated-targets` at all. Asked in part 2a.
- The judge branch of `facts` pairs candidates with census terms by index; no reader uses that pairing yet.
- Part 2 is split. 2a: readers that write on every click (rank, candidate, ranked candidates, terminal receipt, the two precision rows if they are the same fact). 2b: scripts, narrative, node exercise, previous-run, route, manifest digest.

## S1 part 2a done (21:40Z)

`78351ebcb` (claude-8's `ad66f73a3`) and my review fix `18fc620cc`. Report `c8-shot5-s1-part2a-report.md` and the src diff read whole. Checked by me in code: `want-reading-policies/sort-key` against the order check in `choice-facts`; `selection-discrimination` and the gate that throws `:policy-nondiscrimination`; `affective-level/valence-carry`'s read of `:beta-posterior`.

- Built: the selection reasons' `:rank`; the record's and flight summary's `:chosen :candidate`; the terminal receipt's G row; the valence carry's precision row (the want beta when computed, else an absence with beta's own reason).
- `facts` gives each want candidate `:rank`, its position in the kept menu, after checking that the menu is in the rule's order. The order is now stated twice (the sort key and this check); a test with the menu reversed holds them together.
- My fix: `chosen-candidate` wrote the action's id as the candidate without looking in the menu. It now writes `:candidate` only when that id is a kept policy, else a `:candidate-finding`. Test with the bad case; run by me.
- Full run on main by me: 19 namespaces, 449 tests, the same 23 failing tests as the baseline.
- Behaviour that changes on new want clicks: where beta is computed, the valence update runs (before, it always reported no precision row), so the next click's recorded precision prior can move. Beta is recorded and does not choose; the choice is the minimum of G.
- A production want click keeps an outer population, so `capture` does not call `live-enumerated-targets` there; that reader (part 1) is the fallback when the population part fails (claude-8, READ; not checked by me).
- Not built, and why:
  - `ranked-candidates`: with rows and no posterior, `selection-discrimination` says `:passes? false` and the selection checkpoint refuses the click. Answer (part 2b): for a want choice the discrimination compares G, by the rule the decision records.
  - The terminal receipt's action-kind row: the record does not hold the action's kind. Answer (part 2b): `chosen-summary` writes it.
  - `apparatus-certificates/precision-row`: reads the class precision carry with a solver, a different fact from the want beta. Class C, part 3.
- `previous-run`'s `:q6` against the outer repeat comparison: with kimi-2 (E-kimi-task-539).
- Part 2 is now 2a (done), 2b (rows, discrimination, kind; with claude-8), 2c (narrative, node exercise, scripts, route, manifest digest, previous-run).

## S1: the certificate's `:q6` is not the outer repeat comparison (21:41Z)

Source: kimi-2's `kimi-s1-q6-compare-report.md` (read whole; E-kimi-task-539 closed). Checked by me in code: `previous-run/terminal` takes `:input-digest` only from an intact `:q6` and writes `:q6-refusal` only on `:refused`; `typed-outcome`'s branches; the three places `cascade_decision` writes `[:selection-certificate :q6]`; `selection-judge` ends in `reselect-q6-refusal`.

- `:q6` is a sealed record about the judge's choice among policies inside one run: the digest of the judge's selector inputs, what the previous run refused, and the condition to re-arm. The outer repeat comparison is an unsealed status about the task, compared against an index of past refused runs, and it throws before a decision exists.
- So claude-8's step 1 placing of `previous-run`'s `:q6` reads in class A was wrong. They are class C: named branch in part 3, not a read through `choice-facts`.
- On a want click the terminal carrier has `:input-digest nil` and no `:q6-refusal`. The next run's exclusion then reports `:not-recomputable`. That exclusion guards the judge's choice, which no longer chooses.
- The judge is called once per click for its readings, and its Q6 exclusion and the `reselect-q6-refusal` wrapper run each time (kimi-2, caller chain READ; the last link checked by me). This is work done for a choice that is discarded; listed under part 4 (class D), not changed.

## S1 part 2b done (22:15Z)

`ddb8be459` (claude-8's `0781feed3`). Report `c8-shot5-s1-part2b-report.md` read whole; the src diff read whole in the worktree before it was committed, and the commit compared against that; the new test's assertions read.

- `ranked-candidates` on a want choice: the kept menu in the rule's order, each row with rank, G, the want terms and the score law. No posterior, mass or F key. A want decision without its menu gives the named absence, written under `:ranked-candidates-finding` so the CLI does not count the absence's keys as candidates.
- `selection-discrimination`: its caller passes the choice's facts. For a want choice it compares G under the recorded rule and names that as its basis: passes with one unrefused candidate, or when the bound G is strictly below the next; refused policies are not rivals; an absent menu fails by name. The judge's rows take the unchanged posterior check.
- The gate at the selection checkpoint is unchanged. It could not fire on a want click before (empty list); now it fires on a tie at the minimum or a missing menu. A click cannot reach either today: ties are refused upstream, and the runner keeps the menu (claude-8, INFERRED; bad cases printed by direct call).
- `chosen-summary` writes the action's `:kind` into the record; the terminal receipt's action-kind row reads it. The census test of readers of a want action's kind caught this as a new reader; it is registered as a copy, not a branch.
- `progress_read` `needs-for` names a want record (`:want-selection-record-has-no-certificate`).
- Full run on main by me: 20 namespaces, 454 tests, the same 23 failing tests as the baseline.
- claude-8 did not rerun its 37 namespaces after the one-line census fix; my run on main includes that namespace.
- Not checked: how the CLI's selection text renders want rows (the label has no name, G is shown; claude-8, READ).
- Next, part 2c: readers that have only a run record get the facts from one function over the record.

## S1 part 2c done (22:53Z)

`ba0a70da7` (claude-8's `cf7a663cd`) and my review fix `4be313aa9`. Report `c8-shot5-s1-part2c-report.md` read whole; the src diff of all seven src files and the report card script read whole; the test file's fixtures and first test read, the other four tests by name only.

- **New function:** `choice-facts/record-facts` gives the `facts` shape from a persisted run record. A want record with no kept menu (written before part 1, or stripped) is the named absence `:want-record-kept-no-menu`. A record with no sign of a want choice and no judge law is `:record-is-neither-judge-law-nor-want-selection`; such a record cannot be told from a record of no selection.
- **Added to the record:** `:route` (`:outer-selection`) in the want facts and the decomposition. It was the one field the record lacked.
- **Readers moved:** run-narrative rows (rule order, posterior named not-applicable) and its figure; loop-node-exercise R6 (reads the live decision through `facts`); report card `:why-it-won`; attempt `:selection-review` copies `:ranked-candidates-finding` (read only, no test reaches it); terminal receipt G row through `record-facts`.
- **Defect fixed on the way (claude-8's own, from 2a):** the terminal G row said `:present` with a nil G when the menu was missing; now `:missing` with the reason.
- **Review fix (mine):** `record-facts` counted the record's `:want-selection` carrier as a want sign before looking at the decision. A record whose decision holds the judge's law and which also retained a want selection would have been reported as a want record with no menu. The carrier now counts only when the decision is not the judge's. Bad case printed in the test. Whether such a record exists on disk I did not check.
- **Moved to class C (part 3):** `wm_run_facts` Q4 `:selection-route` and `scoring-input-receipts` `ln-e-source`. The judge's `:selection-route` names which of the judge's routes made the certificate; `:outer-selection` says the judge did not choose. Different questions.
- **Left out:** `meta-outcome-dataset/projection` digest; it runs every click and nothing reads the projected digest (claude-8's grep of futon2 src, scripts and futon3c src; not repeated by me).
- **Main run:** 23 namespaces (the 20, the new test, `loop-node-exercise-test`, `wm-report-card-test`): 471 tests, 121 failures, 9 errors; failing tests are the same 23 as `/tmp/c27/s3b-main-failing.txt`.
- **Not verified:** rendered narrative Markdown and SVG for a want run; whether records from 12-07 to 12-08 all carry `:selection-id`.

Part 3 is out as a check first (`c8-shot5-s1-part3-check.md`): what each class C reader writes on a want click today, who reads it next, and the named branch proposed; plus carriers, T18, T6 and the form of a trace test. The first job ended at 22:49Z before its report was written (probes are in `~/notes/claude-8/s1-part3-check/`); a finish packet is out.

## S1 part 3 check read (22:55Z)

claude-8's `c8-shot5-s1-part3-check-report.md` read whole. No src change in it. I read `require-complete!` and its one caller myself; the rest below is claude-8's, tagged as it tagged it.

**Findings that change the plan:**
- **A held want click writes a `:selection-certificate` onto the want decision** (PRINTED by claude-8; READ by me: `require-complete!` is one `assoc-in` to `[:selection-certificate :loop-node-exercise]`, called only from the held open-cascade cell). `judge-decision?` is then true on a want decision and on its record. Current readers still answer correctly because the want test comes first. Built first, as part 3a.
- **No measurement runs on a want close** (PRINTED on the fixture; INFERRED for a real close, since the fixture stops before the author). `d-predecessor-task-authority/context` finds no prospective carry, so `complete!` returns `:prospective-carry-unavailable` before it looks at the commit. No producer runs and no artifact tokens are compared. The record's `:d-task-enactment` is then read by `cascade_feedback` and `pattern_graph_diff` as "not enacted". This is R16's box, not S1's: a named not-applicable in S1 would say why, and would not make a comparison happen.
- **Four readers were misfiled as class C** (the want selection does have the fact): the apparatus precision row (the want `:beta`), the narrative's policy comparison (the want rule and part 2b's discrimination), the narrative's G spread (already works), the report card's `:document` (the want carrier keeps the chosen action's locators).
- **T6 determined:** `retained-reading-frontiers` writes `:selection-frontier :unavailable :target-policy-field-not-retained` under the record's `:reading-frontiers`. No reader in futon2 src, scripts or futon3c src. Class C: a want selection chooses among cascades for one target.
- **`:q6` on a want previous run:** the nil digest is never reached; the `:foreign` choice is tested first and gives `:previous-choice-foreign` or `:not-triggered`. This corrects the earlier wording that named `:previous-input-digest-absent`.
- **Carriers need no named absence.** Adding `:selection-law {:status :not-applicable}` would make `judge-decision?` true.
- **`wm_run_validity` `check-posterior`** reads the absent `:selection-law` as `:verdict :missing` on a want record; to become `:not-applicable`.
- **Census test is buildable:** a recording proxy on the want decision saw 15 readers of the old keys (14 on non-held clicks). Two were not on my list and already name the want case: `token-outcome/freeze-prediction`, close-core's `:enacted-steps` fallback. The proxy cannot see readers of the saved record; those need a record-side wrap per packet.

**Build order (claude-8's, taken):** 3a held want decision never the judge's; 3b census test; 3c loop-node not-applicable nodes; 3d apparatus rows; 3e run-ending focus receipt; 3f the D task context and `complete!`; 3g the three scripts; 3h run-narrative; 3i `previous-run` exclusion. T6 rides with 3f or 3g.

**Decided for 3c (mine):** a not-applicable node is counted on its own in `:counts`, not as refused, and the receipt's `:status` stays `:incomplete` unless every node is present or bypassed. A want receipt would read 0 refused, 3 not applicable, incomplete. Saying complete would claim the rollout, posterior and class-preference steps ran.

**Waiting on other boxes (named, not designed):** R6 the posterior; R16 the measurement universe for a want close and the habit fold's ln E; R20/R10 class-emission preference; R15/R20 the focus receipt.

**Out for reading (kimi-3, E-kimi-task-542):** the six record-level `[:q6 :terminal]` readers on a `:foreign` choice; `wm_run_facts`' historical reader; whether the discrimination reaches the record; futon3c readers of the old keys; whether the outer menu keeps eligible and assessed ids.

## S1 part 3: kimi-3's five open reads (23:05Z)

`kimi-s1-part3-open-reads-report.md` (E-kimi-task-542) read whole. Spot-checked by me against source: the class-history index's status rule (`reading_policy_class_history_index.clj` `index-entry`), the absence of `:selection-reasons` and `:discrimination` in `persist-run-record!` (grep over runner lines 1520–1870: 0), and `retained-reading-frontiers`' sources. All three as Kimi says. The rest is Kimi's reading.

1. **Six readers of a run's `[:q6 :terminal]`.** Five (`c1_exclusion`, `c3_exclusion`, `meta_terminal_injury`, `medic_ticket_closure`, `outer_pending_observation`) never read the terminal's `:choice`, `:focus` or `:input-digest`; a want terminal looks to them like any other. None throws. The sixth, `reading-policy-class-history-index`, runs on every persisted record and writes a `:not-applicable` entry for a want run (its `:indexed` branch needs `:choice :status :present` and a policy key); `history` keeps only `:indexed` rows. So no packet is needed for these six. Consequence to keep in view: the reading-policy class history gains no row from any want run.
2. **`wm_run_facts` with no Q4 carrier.** No throw. Every judge-era Q4 quantity is written as a not-recomputable string that names a missing judge fact ("selection posterior absent", "per-candidate G terms absent", "selection certificate candidates absent"). Two of those are false for a want record that kept its menu: the candidates and their G terms are on the record. Packet 3g changes those two to read `record-facts`, and the posterior string to the named not-applicable.
3. **The discrimination is not on the run record.** It stays on the selection checkpoint, and reaches a record only inside failure data when the check throws. So the run narrative (which reads the record) cannot quote it. For packet 3h: the narrative states the rule and the kept G values from `record-facts`, and does not restate a pass or fail it cannot read. Whether to persist the discrimination is left open; no reader needs it yet.
4. **futon3c readers** (part 4 input): `aif/loop_learning` `enacted-cascade-pattern` (nil on a want judgement: no enacted-pattern row), `aif/live_recommendation` `project` (`:authoritative-decision-unavailable`, actuation withheld), `peripheral/war_machine_pilot` `judgement->dT` (empty) and its "no admissible cascade decision in live judgement" error, `wm/scheduler` (display only). All key on `[:selection-law :applied]`. Whether futon3c is still served judgements of this kind was not determined.
5. **The outer selection's menu.** The retained receipt (`[:outer/selection]` on the record) keeps the eligible ids (`:outer-field/admitted`), the excluded rows and the census; the candidates' own rows are dropped on purpose. Assessed ids are not on the receipt; they are written only by `retained-reading-frontiers` from a preparation record. So for T6 on a want click the eligible ids exist under another name (class A for that half) and the assessed ids do not (named absence). Kimi's printed record is from 12-04 and predates the want path, so the key names are from the code, not from a want click's record.

## S1 part 3a done (23:29Z)

`515a2d36e` (claude-8's `a2c102a7b`). Report `c8-shot5-s1-part3a-report.md` and the src diff (two functions) read whole; test files by name only.

- `require-complete!` on a want decision writes the loop-node receipt at `:loop-node-exercise` beside the decision; other decisions unchanged. `judge-decision?` does not count a certificate whose only key is that receipt.
- Held want click, before and after (claude-8 PRINTED): `judge-decision?` true → false on the checkpoint decision and on the record's `:decision`; the record's `:decision` no longer has a `:selection-certificate` key. Judge output byte-identical.
- No reader had to follow: the only reader of the receipt inside a certificate is the runner's copy for a nil retained decision, which a held cell does not take.
- Side effect: a decision that is neither want nor judge, after `require-complete!`, now reads as neither (was `:judge-law`). Whether one reaches the held cell was not determined.
- **Found: a held click's record keeps no `:want-selection` carrier** (`:absent :no-want-selection-retained`). READ by me: the held cell replaces the checkpoint judgment with `{:decision …}`, so `:want-execution/after-selection` is gone before `want-selection-record` reads it. This is against that function's stated purpose ("a click that fails between selection and construction still names it"). Next packet but one (3b2).
- Main run: 23 namespaces, 474 tests, 121 failures, 9 errors; the same 23 failing tests as the baseline.
- Not verified: whether held want records with a receipt-only certificate exist on disk; claude-8 did not rerun its 45 namespaces after fixing its own test (src unchanged in between); my run covers 23 of them.

Part 3b (census test, test files only) is out: `c8-shot5-s1-part3b-build.md`.

## S1 part 3b done (23:32Z)

Census test on main as `363559547` (claude-8 `7bcf7b7cc`, test only): `test/futon2/aif/want_decision_judge_keys_census_test.clj`. I read the report and the test file whole; my run on main of this namespace with `want-cascade-kind-readers-test`: 9 tests, 94 assertions, 0 failures. No full run (no src change).

- 14 functions read the judge's keys of a want decision across three clicks (one policy, two policies, held). The list is keyed by function name; the comparison is exact on name, keys and clicks, both ways.
- Marks: 2 name the want case (`freeze-prediction`, close-core's enacted-steps fallback), 2 copy (`persist-run-record!`, `trace/strip-decision`), 10 read nil. The nil count is pinned at 10; each names the part 3 packet that removes it (3c: 1, 3d: 4, 3e: 1, 3f: 2, 3i: 2).
- Three bad cases print the reader by name (unlisted reader, entry removed, entry that does not read).
- Record side: `record-facts` reads none of the judge's keys on a want record. The three readers parts 2a-2c moved (terminal G row, narrative candidate rows, report card why-it-won) still read the old keys before taking the want branch; the nil does not reach the want answer. Pinned in the test as they are. Open: whether `want-facts` should ask `record-facts` first.
- Not seen by the census: readers of the saved record that no test names; cohort close, the D4 resume handler, a real author and close; reads through a copied plain map.
- Probe correction: the check's probe kept only `futon*` frames, so a read by `scripts/wm_report_card.clj` was credited to the next futon frame. The click census is unchanged by the fix.

## S1 part 3b2 done (23:43Z)

On main as `c15878e1a` (claude-8 `d4947295f`). I read the report and the runner diff whole; on main `want-held-selection-record-test`, the census and `choice-facts-record-test`: 16 tests, 162 assertions, 0 failures. The 25-namespace main run was started after this entry.

- One helper, `want-selection-carried`, takes the after-selection result, `:validated?` and the retention error from the pending cell's judgment. The cell built right after selection, the selected cell and the held cell all use it. The held cell also keeps the outer selection receipt in its judgment.
- A held want click's record `:want-selection` now has the selection id, `:validated? true` and `:after-selection`, as the ready click's has. Before: `:no-want-selection-retained`.
- Found by claude-8: a retention error was dropped on the ready path as well as the held one, so a failed retention read as "no want selection retained". Now the record names the error.
- `record-facts` on a held record already answered `:want-selection` (through the part 1 decomposition), so that answer is unchanged.
- Not shown: a held judge record before and after. No fixture builds one (`injury-94091-acceptance-test` now abstains with `no-outer-selection` on main and branch).
- `want-after-selection-click-test`: one assertion that failed on main now passes (`[:want-selection :validated?]` in the D4 resume test); the two `w1-*` tests still fail as before.
- Held want records already on disk keep the old absence; nothing rewrites them.

## S1 part 3c: step 0 stopped, decision, go-ahead (23:58Z)

- Main run after 3b2 (25 namespaces, `c15878e1a`): 483 tests, 121 failures, 9 errors; the same 23 failing tests as the baseline.
- claude-8 stopped part 3c at step 0 (report `c8-shot5-s1-part3c-report.md`, read whole): the want score reads a class preference, so "not applicable" for CTAU-CLASS would be false. I read `want-cascade-acceptance/score` and agree. Decision in OPTIONS-wm.md: refused, `:want-class-preference-not-kept`.
- The scorer's namespace docstring says it is "not on the click path"; it is called from `want-reading-policies/policy` and `validate-want-score!` (claude-8 READ; I did not read those two callers). To be corrected in the build.
- No reader of the receipt branches on node status or sums counts (claude-8 READ: runner copies; `meta-injury-observation` compares two like projections; futon3c and scripts only name it). Six test assertions compare counts by equality, all on judge receipts.
- Open for part 3d: `want-selection-precision` has a branch that runs `iterate-precision` over the want menu and keeps a beta when E, G and F are all present. The go-ahead packet asks for a printout on the two-policy click.
- This affects the R20/R10 box: the want choice does use a class preference (two outcomes), and does not keep it.

## S1 parts 3c and 3d done (00:14Z)

**3c** on main as `16b60b05d` (claude-8 `14e64b4ee`). Report build section and the whole `loop_node_exercise.clj` diff read. Main run of 25 namespaces after it: 489 tests, 121 failures, 9 errors; the same 23 failing tests as the baseline.
- `receipt` takes a want decision before any judge binding. R6 from the kept menu; R13 and R14 `:not-applicable`; CTAU-CLASS `:refused :want-class-preference-not-kept`. A want typed abstention keeps its old receipt.
- `:complete` needs zero refused and zero not-applicable. The not-applicable count is on want receipts only.
- Two-policy fixture click: the want `:beta` is `{:status :absent :reason :missing-e :missing [:missing-e :missing-f]}`. The computed branch of `want-selection-precision` is not reached by the fixture; whether a live click reaches it is not checked.
- Census: 13 readers, 9 reading nil.

**3d** on main as the cherry-pick of claude-8 `c6ef02b3c`. Report and the whole `apparatus_certificates.clj` diff read.
- The R20 certificate's precision, class-preference and strategic-focus rows take a want decision before any judge row. All stay `:not-recorded` (no new verdict; `:certified?` false): precision carries the want `:beta` map (`:want-precision-not-computed`, or `:want-precision-distributions-not-kept` when a beta was computed, or `:want-precision-not-kept`); class preference `:want-class-preference-not-kept` (one def in `choice-facts`, shared with CTAU-CLASS); strategic focus `:want-selection-keeps-no-focus-receipt`.
- claude-8 printed the fixture clicks: no focus is kept on the want decision or its outer selection. I then read `persist-run-record!`, which reads `[:policy :focus-receipt]` of the outer selection for the Q6 terminal; I found no writer of that key in `outer_select.clj`. The 3e packet asks for a printout.
- Both `want-decision?` and `judge-decision?` are true of a want decision that carries a stray certificate; the want branch is taken first in both receipts.
- Found, not fixed: `apparatus-certificates-test` has three tests failing on main before this change (its judge fixture no longer gets a class-emission score). They are outside my 25 namespaces.
- Census: 9 readers, 5 reading nil (3e: 1, 3f: 2, 3i: 2).

## S1 part 3e done (00:31Z)

On main as `1254cddb7` (claude-8 `d416678cf`). Report and the whole src diff read. Main run of 25 namespaces after 3d: 490 tests, 121 failures, 9 errors; the same 23 failing tests. On main after 3e the census, `run-ending-classification-test` and `want-cascade-kind-readers-test`: 30 tests, 0 failures.
- `run-ending/classify` takes an optional `:focus-receipt-absence {:status :not-applicable :reason kw}`, written as `[:sources :focus-receipt]` when there is no focus receipt. Both supplied, or a malformed absence, is refused by name. Class logic and `:input-sha256` unchanged.
- One runner helper, `run-ending-focus-input`, serves the terminal caller and the cohort-close caller. No fixture reaches cohort close on a want click; that caller is covered through the helper only.
- No writer of `[:policy :focus-receipt]` under an outer selection exists in futon2 src (claude-8 READ; my grep of `outer_select.clj` agrees), and `previous-run/terminal` gets `:focus nil` on the three clicks. That reader is part 3i's.
- Nothing reads `[:sources :focus-receipt]` (claude-8 READ).
- Test-order effect: `run-ending-failure-close-classification-test` reloads the runner and restores the real drift check, so later runner clicks in the same run refuse with `:stale-runner-source` in a worktree whose runner differs from `~/code/futon2`.
- Census: 8 readers, 4 reading nil (3f: 2, 3i: 2). Part 3f is split: the D task `context` now, `retained-reading-frontiers` after it.

## S1 part 3f done (01:05Z)

On main as `9d753509d` (claude-8 `c4afa0ec7`). Report and the whole src diff read. Main run of 25 namespaces after 3e: 492 tests, 121 failures, 9 errors; same 23 failing tests. On main after 3f the census and `d-predecessor-task-authority-test`: 32 tests, 221 assertions, 0 failures.
- `context` refuses a meta-algorithm action first, then answers a want decision before any judge key: its carry receipt is `{:status :not-applicable :reason :want-selection-keeps-no-prospective-carry}`, and it has no `:precision-family`.
- The carry validator in `capture` gained the `:not-applicable` case; without it a want click would close `:incomplete` at author dispatch (claude-8).
- `complete!` answers `:unavailable :prospective-carry-not-applicable`. A want close still runs no measurement; `verified-application?` and `verified-enactment?` are false on it, before and after.
- The judge's carry is the selection's occurrence id and the `[target token]` universe the next selection's token belief starts from (`token-belief-carry/stage`); the want selection builds no token-belief stage (claude-8 READ).
- On main before this, a want decision carrying a stray valid carry went into `produce!` and tried a measurement; now the want branch is taken. Whether a present carry should be ignored is open; claude-8 infers the runner never builds such a decision.
- **For R16:** all eight `:d-task-enactment` readers conclude "not enacted" or "no source" for a want close (list in `c8-shot5-s1-part3f-report.md`). Making a want close measurable needs a `complete!` path without a carry and a decision on what `verify-execution!` checks in place of the carry's occurrence id and universe.
- Census: 7 readers, 3 reading nil (3f2: 1, 3i: 2).

## S1 part 3f2 done (01:20Z)

On main as the cherry-pick of claude-8 `5ce0083dd`. Report and the whole runner diff read. Main run of 25 namespaces after 3f: 493 tests, 121 failures, 9 errors; same 23 failing tests.
- `retained-reading-frontiers` finds the selection checkpoint's decision (`:controller-decision`, then the judgment's and the sorry's `:decision`); on a want decision it does not read the certificate's `:target-policy-field`, and with no preparation frontier and no field on the outer selection the frontier is `{:status :not-applicable :reason :want-selection-reads-no-target-policy-field}`.
- The want selection the runner holds keeps only its selected target: no admitted, eligible or assessed ids (claude-8 PRINTED). `:outer-score/admitted` exists in `outer_select`'s evidence but is not kept on that selection. So no ids are given; my earlier plan to take eligible ids from the outer receipt had nothing to read.
- Nothing reads `:reading-frontiers` or `:selection-frontier` (claude-8 READ).
- **Open list (not S1's frozen list):** claude-8 reports the `outer-task-selection` passed to this function is `{:status :absent :reason :receipt-schema-invalid :observed-schema nil}` on every want click, because the want selection has no `:schema :wm/outer-task-selection-v1`. This disagrees with its part 3b2 report (the record's `:outer-task-selection` printed whole). The 3i packet asks for a printout of which is on the record.
- Census: 6 readers, 2 reading nil (both 3i).

## S1 part 3i done; part 3 ends; S1 paused (01:50Z)

On main as `8eb16e3d5` (claude-8 `f2fde984d`). Report and the whole `previous_run.clj` diff read. Main runs: after 3f2, 494 tests; after 3i, 500 tests (26 namespaces); both 121 failures, 9 errors and the same 23 failing tests as the baseline.
- `previous-run/terminal` and `typed-outcome` answer a want decision before reading `[:selection-certificate :q6]`. A want terminal keeps `:input-digest nil`, has no `:q6-refusal`, gains `:input-digest-absence {:status :not-applicable :reason :want-repeat-rule-reads-outer-repeat-inputs}`, and a not-applicable focus when none is passed.
- A want click's repeat rule is the runner's outer repeat comparison (`outer-refusal-history`, before author dispatch): target, selection-input digest at selection, the outer selection's identities, the run's artefact digests (claude-8 READ; I did not read it).
- **Census: 4 readers, 0 reading nil.** The four left either name the want case (2) or copy (2).
- Not confirmed by a passing test here: the focus reader in `focus_receipt` on a want terminal (`c5-focus-carry-test` fails on main for missing test data).
- **Open list:** the record's top-level `:outer-task-selection` is `{:status :absent :reason :receipt-schema-invalid}` on every census click, because the want selection has no `:schema :wm/outer-task-selection-v1` (claude-8 PRINTED; its 3b2 printout shows the same). Whether a real click's outer selection has the schema is not checked.

**R checklist re-run** (01:50Z, checklist `cf016abf1`): two pointers had changed bodies after S1 (`persist-run-record!`, `apparatus-certificates/receipt`); their call sites are unchanged and I re-pinned them. After that no R box changed state from the 12-07 run: 15 of 27 boxes not green, as before. The checker compares pinned function bodies and recorded readings; it cannot register what S1 changed.

**S1 is paused here.** Left on the frozen list: 9 named readers of the saved record (3g: `wm_run_validity` check-posterior, `wm_run_facts` Q4, `ln-e-source`, report card `:document`; 3h: four run-narrative items; 3i: `decide-exclusion` wording, unchanged by the build) and 6 names in part 4. Each is done when an R shot needs it.
