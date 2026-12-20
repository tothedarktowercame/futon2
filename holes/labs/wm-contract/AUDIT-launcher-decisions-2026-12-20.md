# Launcher decision audit: which stops does the specification ask for?

claude-67, 2026-12-20, read-only work order (a) from codex-23. No code or Hazel was changed.
Companion to `holes/excursions/E-wm-alignment.md`.

Scope: every decision, exit, hold, retry and repair-dispatch point I found in
`scripts/wm_qualified_click.sh` (QC, 94 lines, read in full), `scripts/wm_click.sh`
(WC, 936 lines, read in full except the bodies of embedded Python between 740 and 880) and
`scripts/wm_click_repair_loop.py` (RL, 2,776 lines: `run`, `main`, `handle_held_stop`,
the head of `fire`, and the dirty-checkout functions read; the other ~60 functions listed
by name only). Line numbers are at futon2 `4bc6a4205`. Commits are from `git blame` on the
deciding line, so a later reformat can hide an earlier origin.

**Rule used for the disposition.** `required` only when a named Hazel fact, a named audit
row that Hazel mirrors, or a quoted operator instruction asks for the behaviour.
`retract` when the behaviour contradicts a Hazel fact or serves machinery Hazel marks dark.
Everything else is `residual`, with the condition that would settle it.
**Lean column:** I did not read the Lean profile, so "—" means not looked up, not absent.
**Inventory column:** `shell` = a command on the line is in `wm_shell_effect_inventory`
(which lists commands, not decisions); `none` = not in any inventory. RL is in no inventory.

Hazel facts cited: SW = `wm-runtime-switchboard-v1.hz` (`aligned`: self-heal disabled,
aligned hook invoked, incident hook installed; `admitted`: makeup state current, artifact
roles unique, proof reduction bounded, durable alignment receipt). 3L =
`wm-three-layer-runtime-progress-v1.hz`. MF = `wm-aligned-build-manifest-v1.hz`.
Audit rows P01–P08, R01–R08 are in `AUDIT-wm-adapter-add-remove-2026-12-16.md`.

## wm_qualified_click.sh

| ID | Line | Predicate | Effect | Commit | Hazel / audit | Inv. | Disposition |
|---|---|---|---|---|---|---|---|
| QC-1 | 19–28, 39–40, 75–76 | Lean or Hazel checkout has tracked changes | return 4, blocked | f72f62e1a 12-16 | MF `authority_pins_match`; 3L `lean_profile_pinned` | shell | required |
| QC-2 | 33–38 | launcher, finaliser, evidence ledger missing or unwritable | exit (set -e) | f8e80f275 12-15 | SW `durable_alignment_receipt`; P05 | shell | required |
| QC-3 | 43–47 | compilation-history off or DB unwritable | exit 4 | f8e80f275 12-15 | P01; Joe 12-16 "run the click with compilation history enabled" | shell | required (operator, commissioning). Reopen: Joe ends commissioning instrumentation |
| QC-4 | 50, 78 | `wm-runtime-preflight` fails (makeup/state disagree, or self-heal enabled) | exit | bbe0b5923 12-15 | SW `aligned`, `makeup_state_current` | shell | required |
| QC-5 | 60–65 | `lake build OperationalEvidence` or four test namespaces fail | exit; preflight only | f8e80f275 12-15 | SW `proof_reduction_bounded` (loosely) | shell | residual. It reruns a build and tests before every click. Closure: replace with a lookup of a registered warrant for the current shas, or state in Hazel that the rerun is the check |
| QC-6 | 69–74 | `WM_CLICK_AUTHORIZED`≠1, or evidence dir / authorization ref unset | exit 4 | f8e80f275, bd4f80808 12-15 | P01 (interactive authorization) | shell | required (operator authorizes each click) |
| QC-7 | 83 | — (constant) | issuing caller hard-coded to `codex-repl:codex-23` | f8e80f275 | none | shell | retract the constant; take it from the caller |

## wm_click.sh

| ID | Line | Predicate | Effect | Commit | Hazel / audit | Inv. | Disposition |
|---|---|---|---|---|---|---|---|
| WC-1 | 111–119 | Agency not HTTP 200 | exit 1 | b389858a8 09-19 | none (nothing can run without it) | shell | required |
| WC-2 | 129–139 | park endpoint does not answer "invalid-json" | exit 3 | f3b047374 11-11 | none. Comment cites "R16 stop-line path", pre-rebuild | shell | residual. Closure: the aligned spec says whether a run that selects nothing parks a continuation; if not, retract |
| WC-3 | 143–155 | click budget unknown or ≤ 0 | exit 3 | 4b3ca8789 11-05 | P02 "durable click ration"; no Hazel fact | shell | residual. Closure: a manifest obligation for the ration. Defect seen 12-20: a click that never launched was recorded `spent: true` |
| WC-4 | 197–232 | Giraffe freshness probe fails, or newest field stale | return 3 → exit 3 | 81fac2e17 12-16 | 3L `stale_or_unknown_observation_refused`; R05 | shell | required. Cost: 66–94 s per click on 12-20 |
| WC-5 | 239–241 | `wm_click_prepare.py` does not verify loaded source = disk | exit 3 | 3f0a0c79a 10-24 | SW `makeup_state_current` | shell | required |
| WC-6 | 250–316, 324–327, 613–616 | heap after forced GC > 8192 MiB, or any `jcmd` step fails (six exits) | exit 3 | 551795a17 10-26, 1751838a3 11-23 | none | shell | residual. Forces a full GC on the shared JVM twice per launch. Closure: an operational-limits obligation admits it, or retract |
| WC-7 | 353–356 | author, reviewer, repair-reviewer not three distinct seats | exit 3 | b389858a8 09-19 | SW `artifact_roles_unique`; P04 | none | required for author≠reviewer. The third seat exists only for automatic repair (see RL-7) |
| WC-8 | 362–368 | issuing caller is a cast seat | exit 3 | 514d8dca5 09-22 | P04 | none | residual (operational) |
| WC-9 | 372–386 | — | default interpretation seats prefer `zai-4,5,6` | — | none. Joe 12-15: Z.ai subscription stopped, use Codex seats | none | retract the default |
| WC-10 | 424–437, 688–693 | another click running; server answers `rejected` | exit 3 | 3f0a0c79a 10-24 | P02 single-flight; no Hazel fact | none | residual. Closure: manifest obligation for single-flight |
| WC-11 | 462–526 | evaluates every tripwire evaluator and counts open repair obligations in the JVM | prints findings; never blocks | 514d8dca5 09-22 | 3L classifies tripwires as infrastructure; repair obligations belong to P08 (dark) | shell | retract. 19–41 s per click for output that cannot stop a click and describes machinery that is switched off |
| WC-12 | 550–555 | stop-line queue count | prints | 119afb538 09-19 | as WC-11 | none | retract with WC-11 |
| WC-13 | 561–572 | `--probe` given | whistles each cast seat for quota | 19d287ebb 10-16 | none | shell | residual (off by default) |
| WC-14 | 593–604 | cast seats busy | poll every 20 s, exit 3 after 30 min | 830dafae4 09-22 | P02 role availability | none | residual |
| WC-15 | 623–628 | exactly one of Lean/Hazel revision supplied | exit 3 | f72f62e1a 12-16 | MF `authority_pins_match` | none | required, and too weak: when neither is supplied the script still POSTs. On 12-20 03:47Z that cost 11 minutes before failing. Make absence a refusal before POST |
| WC-16 | 652–684 | POST timed out or empty | poll for the click up to `POST_RECOVERY_MAX_S`, then exit 1 with ALERT | 3f0a8b720, 49cb1fed1 10-26 | none | shell | residual |
| WC-17 | 697–701 | no click id in the response | exit 1 | 4b3ca8789 11-05 | none | none | required (cannot track an unnamed click) |
| WC-18 | 708–724 | click still running after 5400 s | exit 1 | 4b3ca8789 11-05 | none | shell | residual |
| WC-19 | 728–733 | `wm_click_wait_child.py` fails | exit 1 | 91c3cfcbe 10-26 | none; I did not read the script. If it waits for a self-heal child click it belongs to P08 | shell | residual. Closure: read it; retract if it serves only self-heal |
| WC-20 | 794–882 | run record's run/click ids are not this launch's | ALERT, exit 1 | 49cb1fed1 10-26 | 3L `three_trial_identity_chain_joins` (nearest) | none | required |
| WC-21 | 885–900 | route is `:trial-stopped` or has no ordinary record | exit 0, requirements "not applicable" | — | none | none | residual, goes with WC-22 |
| WC-22 | 910–933 | Q1–Q10 requirements verdict missing or failing | ALERT, exit 1 | 72439e9b7 09-30 | R04: "retract the legacy full-loop result as alignment authority" | shell | retract as a pass/fail authority once A08 (three-layer certificate) exists; until then residual, comparative evidence only |

## wm_click_repair_loop.py (in no inventory)

| ID | Line | Predicate | Effect | Commit | Hazel / audit | Disposition |
|---|---|---|---|---|---|---|
| RL-1 | 2455–2460 | another loop holds the lock | return 0 | 97eae1e03 09-29 | P02 | residual (with WC-10) |
| RL-2 | 2462–2469 | no Giraffe run could be pinned | stop `no-giraffe-pin` | 2273919a6 11-13 (hardening package 1) | 3L `stale_or_unknown_observation_refused` (nearest) | residual. Duplicates WC-4 unless the click consumes the pin. Closure: show the consumer, else retract |
| RL-3 | 2473–2474 | Drawbridge cwd is not the canonical checkout | stop | 9aaa92352 11-23 | none | residual (operational) |
| RL-4 | 2477–2487, 2699–2707 | a changed namespace will not load | **dispatch the repair seat**, reload, repeat up to `max_repairs` | 2b5326a24 11-05 | reload: SW `makeup_state_current`. Dispatch: contradicts 3L `autonomous_repair_actuation_retracted` | reload required; dispatch retract |
| RL-5 | 2496–2499 | stop file present | stop, legal | 2b5326a24 11-05 | operator override | required |
| RL-6 | 2508–2544 | debugger unreadable; more than one held stop; debugger not attached | stop, no click fired | 68072d1d9 11-04 | Joe 12-16/17: clicks run with Farolero breakpoints | required (operator, commissioning). Reopen with QC-3 |
| RL-7 | 1706–1770 (`handle_held_stop`), called 2527 and inside `fire` | a run is held at a breakpoint | **dispatch the repair seat**; on `repaired` hot-load and retry the phase; otherwise abort the held run. With `--observe-only`: abort the held run | 8028c54a4 10-18, 56a311f0e 11-06 | contradicts SW `aligned` (self-heal disabled) in spirit and 3L `autonomous_repair_actuation_retracted`; Joe 12-15: repairs "from outside following an incident report" | retract. See note 1 |
| RL-8 | 1798–1812 (`fire`) | — | launches `wm_click.sh` directly, not `wm_qualified_click.sh` | 97eae1e03 09-29 | the audit names the sanctioned route as qualified wrapper → `wm_click.sh`; QC-1, QC-4, QC-6 are skipped | retract the direct call. See note 2 |
| RL-9 | 1813–1817, 1828–1830 | click process alive after 3 h; debugger unreadable 30 polls | kill the process | 2edd58840 10-17, 36caa34c0 11-23 | none | residual |
| RL-10 | 2563–2573 | click record shows a failed machine self-heal | stop | f18d89924 11-04 | P08 dark | retract (unreachable while self-heal is disabled) |
| RL-11 | 2574–2597 | a seat's provider was unavailable after one retry | stop, "waiting for Joe" | dc714bf15 11-07 | none | residual (useful; needs an obligation) |
| RL-12 | 2602–2605 | click outcome `preflight-refused`, or rc 3 unspent | stop | e93175bb9 10-19 | passes QC/WC refusals upward | required |
| RL-13 | 2606–2624, 2634–2649, 2670–2675 | `--continuous`: same requirements failed twice; nothing beats stopping twice on one input; debugger page did not move | alert, sleep, or stop | b3cf25ce6, b92133500 11-01; 0f625af00 11-05 | depends on the Q1–Q10 verdict (WC-22, R04) | residual. Continuous mode is not in use. Closure: the aligned stopping rule (A10) replaces it, then retract |
| RL-14 | 2625–2629 | run record claims work exhausted | stop, legal | 27125400d 11-05 | 3L `stopping_evidence_bound_to_trial_and_test` (nearest) | residual. Closure: bind to the aligned stopping evidence |
| RL-15 | 2650–2659 | `stall` clicks in a row carried no tick | stop, or sleep | 97eae1e03 09-29 | none | residual |
| RL-16 | 2690–2698 | click ended in a debuggable outcome | **dispatch the repair seat**, up to `max_repairs` | 97eae1e03, e1a9dd563 09-29 | as RL-7 | retract |
| RL-17 | 177–256, 2210–2214, 2244–2252, 2761–2768 | any watched checkout has uncommitted files before a repair dispatch; foreign dirty paths after | raise → stop `dirty-checkout`; repair lease | b05bd0aa8 11-13 (hardening package 4) | none. Exists only to protect RL-4/7/16 | retract with them |
| RL-18 | 1138–1165, called in `fire` | — | resets the cast seats' conversations before every click | — | none | residual. Closure: an obligation saying each click starts with fresh seat conversations, or retract |
| RL-19 | 536–671 | — | write manifest attributing file writes to Agency jobs | — | none | residual. Defect 12-20: `FileExistsError` on `click-unknown-1.json` when a click has no id |
| RL-20 | 2769–2772 | any other exception | stop `debugger-error`, exit 2 | 97eae1e03 | — | required |

## Notes

1. **The loop is an automatic repair driver.** Three places (RL-4, RL-7, RL-16) send a
   failing click or a held phase to `wm-repair-reviewer`, hot-load its commit and retry,
   with no person in between. Hazel records `autonomous_repair_actuation_retracted = true`
   and the switchboard requires self-heal disabled, but those facts were established for
   the Clojure namespaces; this Python file was never in the census. On 12-20 04:14Z the
   only reason no repair seat was dispatched into the held run was RL-17 (other agents'
   uncommitted files). codex-23 then resumed the run by hand, which is the procedure Joe
   asked for on 12-15. `--observe-only` is not a substitute as written: it aborts the held
   run (line 1730), which would have ended that click.
2. **The loop bypasses the qualified wrapper.** `fire` calls `wm_click.sh` itself, so the
   authorization, authority-revision and runtime-preflight checks in
   `wm_qualified_click.sh` do not run unless the caller reproduces them by hand.
   codex-23 reports that the 03:47Z attempt failed for lack of the authority envelope,
   which is this gap.
3. **Counts.** 49 rows: 16 required, 10 retract (QC-7, WC-9, WC-11, WC-12, WC-22, RL-7,
   RL-8, RL-10, RL-16, RL-17; WC-22 only once the three-layer certificate exists),
   22 residual, and RL-4 split (reload required, dispatch retract). Of the 16 required,
   8 rest on a Hazel fact (QC-1, QC-2, QC-4, WC-4, WC-5, WC-7, WC-15, WC-20); the others
   rest on an operator instruction or audit row (QC-3, QC-6, RL-5, RL-6) or are trivial
   pass-throughs (WC-1, WC-17, RL-12, RL-20).

## Smallest coherent retraction batch (proposed, not implemented)

**"The supervisor observes and holds; it does not repair."**

- RL-7: on a held stop, record it, write the held page, and leave the run held. No repair
  dispatch, no abort. Exit with the run id so the owner can resume or abort.
- RL-4, RL-16: on reload failure or a debuggable outcome, stop with the evidence. No
  dispatch.
- RL-17: delete the dirty-checkout check, the foreign-dirty-paths check and the repair
  lease; nothing is left for them to protect.
- RL-10: delete the machine-self-heal-failure stop.
- Remove `--repair-seat`, `--max-repairs`, `--repair-timeout`, `--seat-model`, and the
  functions only the dispatch path uses (`repair_packet`, `dispatch`, `wait_job`,
  `tagged_commits`, `kondo_errors`, `repair`, `ensure_seat`). Check each for other callers
  first; I did not.
- RL-8: `fire` launches `wm_qualified_click.sh --run`.

Why this set: it is one behaviour, it removes the stop that ended automatic handling on
both 12-20 attempts, and it brings the file in line with two Hazel facts that are already
recorded as true. Controls to keep it honest: a held run is still held after the loop
exits; a planted failing click produces a stop and no Agency job; the 12-20 dirty
checkouts no longer stop anything.

**A second, independent batch** (launch time): WC-11 and WC-12 (tripwire preflight, 19–41 s
per click), WC-9 (dead Z.ai default), QC-7 (hard-coded caller), and tightening WC-15.

## Not checked

- Lean declarations for any row.
- `wm_click_prepare.py`, `wm_click_wait_child.py`, `wm_click_select_jvm.py`, and the
  server-side refusals in futon3c `runner_service/run-click!`, which are decisions on the
  same route and are not in this table.
- Callers of the functions proposed for deletion; tests that pin the retracted behaviour
  (the click-loop suite has 58 tests and 7 skipped).
- Whether the original commit for a line is earlier than `git blame` shows.
