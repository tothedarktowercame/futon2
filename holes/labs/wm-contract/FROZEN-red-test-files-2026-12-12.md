# Failing test files, frozen 2026-12-12

claude-11, after Joe (2026-12-12): "You are not convincing me that this is a bounded task." This is the whole list of already-failing test files that step 2 of "Before the first click" covers. It is frozen: files are struck off, never added. A test that a later change breaks is that change's defect, fixed in its own review, not added here.

Source: claude-8's base run on main a692da78a (2026-12-12 19:45Z), 172 test files that load the click's code; /tmp/q9-b3-wide2-base.log (398 failures, 150 errors). Count = failing assertions plus errors in the file.

| file | failures + errors | state |
|---|---|---|
| full_loop_runner_test.clj | 64 | open |
| target_policy_field_decision_test.clj | 30 | GREEN on main 12-12 (codex-17, 5a020e694 cherry-picked): 4 R, restated to a04b157d2 (outer selection removed, caller-supplied task) |
| reading_family_decision_test.clj | 30 | 9 of 10 green on main 12-12 (codex-19, dd493a7e5 F, d60ab42db R; claude-11 0c4fb3786): 1 F, the decision gate did stop-score arithmetic before checking the candidate's identity, so a forged action crashed (NPE) instead of the typed refusal; 8 R to a8a4caec6, b13461d2e, f289abefc. 1 U: foreign-ledger-pin-refuses-enactment, restored unchanged (the restatement made it pass vacuously since 708a2bbc1 retired the enactment route); open question whether the current route refuses a foreign policy-history pin. 10/68 with 1F; decision-gate 20/479/0, inner-abstention 4/38/0 on main |
| injury41_function_repair_test.clj | 24 | GREEN on main 12-12 (codex-21, dfa4bac2d from c2a3d0a81): 7 R, test only, to 329b280ac (delivery before reviewer), 79586afbd, 2e1d5f3a4, futon3c 45a6521bf; two deftests renamed retained-* -> synthetic-* because their fixture read the live futon3c source with a hard-coded digest, which 45a6521bf changed; they now load the authored namespace, same behaviour checks; the fixture-digest check went with the fixture (5 -> 4 is forms in the diff); 12/117/0 |
| observation_labels_consume_test.clj | 21 | R parts on main 12-12 (codex-2, fb8890455, f1432335e, test only): explicit task (a04b157d2), captured observation-label view stays stable after a later store write. U, left failing as written (17F in 5 tests, 51 assertions): every measured-A check. measured A, the learned likelihood, is still computed by measured-a-version (cascade_decision.clj:579) but has no production caller since acb73f61b, so the decision carries no measured A. Waits for learned A wired into the choice (I-AIF). Two of the restored checks pass vacuously (nil = nil, :103, :112) |
| measured_a_decision_test.clj | 21 | open |
| self_documenting_stack_redecision_replay_test.clj | 17 | 1 R on main 12-12 (codex-4, 7b91ed891, ec8f4e1b3): published-interpretations-... reads the SHA-pinned canonical record after b13461d2e. 1 U, unchanged (9 failures): admitted-real-candidate-retains-specific-loop-node-evidence tests the interpreted-candidate route a04b157d2 removed; with a production :task the current selector abstains :no-policy-family on this replay (no current graph/source row), so this candidate's R6/R13/R14/CTAU-CLASS evidence is not produced. Needs a ruling: replay through the current selector on a current row, or retire with the route |
| token_observation_initialization_test.clj | 16 | U, all four failing tests (codex-5, 12-12): acb73f61b (2026-10-15, select once by G over reading policy families) removed the live token-belief stage, its input and joint-q0, so observation-conditioned token belief no longer reaches the choice. Restating would hide a removed belief update. Waits for R3 (the belief updated by observation, item 9 of the 20); not restated |
| scoring_input_receipts_test.clj | 16 | U, one test actual-scoring-snapshots-and-initial-origin (codex-5, 12-12; other three tests green): acb73f61b removed habit E reads, the initial-belief receipt, the token-belief stage and node incoming belief from the live route, so the receipt validator has nothing to join. Restating would hide removed named quantities (I-AIF). Waits for R3, like token_observation_initialization; not restated |
| habit_fold_call_test.clj | 16 | GREEN on main 12-12 (codex-17, fdef409b2 from fa819232f, test only): 4 R to a8a4caec6 (class-history index required; fixture built by the production backfill), habit E now asserted present with its enactment-fold provenance; 1 R to 8c95a293d (the pre-fix judge namespace was deleted; the same no-fold input now goes to the current decision, which records a typed absence of the fold and a uniform E); 5/29/0 |
| full_loop_runtime_test.clj | 12 | 6 of 7 failing tests restated on main 12-12 (claude-32, 837a1f245 from 3ba9e0e77, test only): to 6a36b6006 (declared beta campaign deleted; beta is computed by the R20 precision step, so the test now checks no campaign is registered; plant re-registering it fails), 416f2817d (revision author and reviewer contacts), 79586afbd + 329b280ac (operational clause; the delivery gate is called with the author's patch), b06aa11d5 (repair only for a judgement naming a reading need; a case with a need added), 1bd7428d2 (one author attempt per injury; binding checks unchanged). 1 U: iteration-21-claim-forces-a-fresh-acceptance-proposal (2F): its recorded repair iteration names strategic-selection!, deleted by 708a2bbc1, and a recorded iteration cannot be regenerated; needs a ruling (retire, or name a recorded iteration whose diagnosis names live functions). contacted-readiness-retains-bounded-prompt-measurement not run (can contact a real seat); run on main by -v only |
| q1_preparation_runner_test.clj | 10 | green on main 12-12 (35f11af82) |
| declared_preference_scales_test.clj | 10 | 2 R on main 12-12 (codex-5, b2e18f3a3 from 72a104ebd, test only) to b2a6019b4 (a stale interpretation pin refuses only its own cascade): the invalid-scale fixture no longer carries another declaration's interpretation provenance; the live family no longer lists the EOI refusal; 20 -> 20 assertions. 1 U (1F 1E): declared-scales-reach-production-spec-and-weights: M-expressions-of-interest is refused at load (:refused-sources, :interpretation-source-hash-mismatch): its declaration pins the interpretation of futon3 library/futon-theory/stop-the-line.flexiarg, which futon3 0c21fd5 (pattern repair) changed. Not a code question: EOI's interpretation needs re-running by its writer, after which the test should pass as written. Until then EOI is out of the live field |
| resume_capability_contract_test.clj | 9 | 2 R on main 12-12 (claude-8, 6e314c2c1 from ef95466c5, test only): the negative arm read live src clauses, which dc4cb42a7 re-authored to a routable capability; it now reads the frozen fdba6f19d author source named in the witness README, SHA asserted; expectations unchanged; 23 -> 24 assertions. 1 U (3F): frozen-routable-clauses-reach-construction drives a judge-era selection, and 4b34a46ec removed the judge fallback (no outer selection -> abstain); needs a ruling: stub the want-execution with the frozen entry, or a new witness from a current click |
| certified_zero_history_test.clj | 9 | U, unchanged (codex-21, 12-12): 4 of 5 tests fail (9F) because 7e369adea removed the :cascade-selection-posterior branch from full-loop-runner/selected-entry; decisions still compute, certify, pin and consume prefix F but no longer reach runner enactment through that seam. Same question as reading_family foreign-ledger-pin: does the current enactment route validate the F carrier and history pin? Being investigated (codex-21) |
| token_belief_carry_test.clj | 8 | U, all four failing tests, unchanged (codex-4, 12-12): same cause as token_observation_initialization: acb73f61b removed the token-belief stage, the initial-belief receipt and joint-q0 (cascade-decision now records them :unavailable :retired-with-interpreted-route). Waits for R3 |
| r20_reading_beta_test.clj | 8 | open |
| uniform_run_record_test.clj | 7 | open |
| token_belief_predecessor_test.clj | 7 | open |
| eig_source_remaining_test.clj | 7 | open |
| wm01_bindings_test.clj | 6 | open |
| theta_consumption_test.clj | 6 | open |
| standing_enacted_policy_is_cascade_g_test.clj | 6 | open |
| open_cascade_relatedness_sut_test.clj | 6 | open |
| class_consumed_record_test.clj | 5 | open |
| ticket_queue_test.clj | 4 | open |
| occurrence_identity_repair_test.clj | 4 | open |
| temporal_consume_test.clj | 3 | open |
| focus_class_terminal_preference_test.clj | 3 | open |
| critical_source_registration_test.clj | 3 | open |
| cascade_problems_test.clj | 3 | open |
| outer_refusal_history_test.clj | 2 | open |
| new_wanted_token_admission_test.clj | 2 | open |
| cascade_runner_seam_test.clj | 2 | open |
| zaif_full_loop_test.clj | 1 | open |
| stop_after_selection_dispatch_test.clj | 1 | open |

outer_selection_history_test.clj (3 errors) had already been listed elsewhere; it was green on main at 24cf4f566 (12-12) and is not in this count.

## Known failing before the freeze, outside the 172-file source (to be confirmed by the full census)

| file | failures + errors | state |
|---|---|---|
| outer_consumption_test.clj | 9 + 1 (one deftest) | the chain tests are green (main f4a249519); retained-run-consumed-and-replaced-atomically-on-real-outer-path WAITS FOR THE R8 TRACE GAP: the runner does not record the outer observation its choice read, so no recorded observation with :rank exists to replay (claude-32, 12-12) |
| class_observation_scoring_test.clj | 7 | GREEN on main 12-12 (claude-8, f80f2f045 cherry-picked from 91f9f43b4): 7 R, test only; 6 to 7d522857f (repair source kind renamed :repaired-target; one also to a5733ad7c, :giraffe-graph in the precedence), 1 to 0b1eb9bd4 (ticket moved to records/repair, bytes copied into a temp dir); 134 assertions before and after |
| want_execution_test.clj | 3 (the tie tests) | open; ties need a ruling, not a restatement |
| interpretation_request_test.clj | 1 (non-git-symlink-source-remains-pinned) | open |
