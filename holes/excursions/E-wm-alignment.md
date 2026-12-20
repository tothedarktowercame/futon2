# E-wm-alignment: how well does the WM Clojure match the Hazel specification?

claude-67, 2026-12-20, at Joe's request. Read-only assessment; nothing was changed.

Sources read: the twelve aligned-build Hazel rooms in `/home/joe/hazel/demo/wm-*-v1.hz`
(dated 15–17 Dec), `aligned-build-manifest-v1.edn`, `aligned-build-witness-map-v1.edn`
(head only), `check_aligned_build_state.sh`, `AUDIT-wm-adapter-add-remove-2026-12-16.md`,
`aligned-runtime-surface-v1.edn`, the three inventory namespaces
(`wm_effect_inventory`, `wm_shell_effect_inventory`, `wm_var_surface_inventory`),
codex-23's evidence session, and `data/wm-click-loop/ledger.jsonl`.
Not read: the Lean profile, `wm-defproject.clj`, the test bodies behind the witnesses.

## Opinion in brief

1. **By its own account the Clojure is not aligned.** `wm-three-layer-runtime-progress-v1.hz`
   evaluates `implementation_aligned` to false: nine named facts are false, including all four
   live ones (`canonical_click_consumes_layer_transition_learning`,
   `canonical_click_produces_carrier`, `canonical_click_checks_before_effects`,
   `runtime_certificate_kernel_checked`) and the action-layer trial
   (`canonical_action_trial_model_instantiated`). `wm-aligned-build-current-v1.hz` has
   54 of 63 obligations discharged, 9 residual, `greenlight` false. See the correction
   below: one click completed on 20 Dec.

2. **Hazel does not look at the Clojure.** Every room is a list of `let name = true|false`
   lines combined with `&&`. Two rooms are regenerated from the EDN manifest (counts only);
   the rest are edited by hand by the agent that did the work. Hazel checks that the
   conjunctions type-check and evaluate. It cannot tell whether a `true` is true. So a room
   is a signed checklist, with the tests named in the witness map as the actual evidence.
   Several "falsifiers" are of the form `wiring_preserved && false`, which is false whatever
   the first term is; those lines test nothing.

3. **The positive meaning (build spec) is in fair shape; the negative meaning (retract to
   the core) has hardly been exercised.** The inventories classify what the click reaches:

   | inventory | infrastructure | preserve | retract | build | residual |
   |---|---|---|---|---|---|
   | Clojure effects | 51 | 16 | 4 | 2 | 0 |
   | shell effects | 46 | 2 | 0 | 0 | 0 |
   | namespaces/vars | 47 | 20 | 7 | 2 | 3 |

   144 of 200 items were kept as "infrastructure" and 11 retracted, all 11 being the
   self-heal and automatic-repair modules. "Infrastructure" means "not an AIF variable and
   cannot choose work"; nobody asked whether the specification wants it. Since the audit
   of 16 Dec (which said "combine construction with retraction") the tree has gained
   6,984 lines and lost 416 across 84 files under `src`, `scripts` and `test`. The WM
   namespaces total about 146,000 lines in 529 files; `full_loop_runner.clj` alone is
   12,657 lines.

4. **The census misses the code that has been stopping clicks.**
   - The shell inventory covers `wm_qualified_click.sh` and `wm_click.sh` only.
     `wm_click_repair_loop.py` (2,776 lines), which is what codex-23 actually launches, is
     not in any inventory. The protected-path rule and the injury limit Joe had removed
     today both lived there, as does the dirty-checkout stop that fired at 04:00Z.
   - The shell inventory finds *commands* by regular expression (`curl`, `git`, `python3`…).
     It does not see *decisions*: `wm_click.sh` has about twenty places that exit 3
     ("cannot launch"), none of which is an inventory item.
   - So `delegated_click_launcher_effects_classified = true` and
     `canonical_shell_effects_classified = true` are true of what was counted and silent
     about the launcher's refusal logic.

5. **Today's repairs were mostly to code outside the specification.**
   - Protected-path rule: not in Hazel or Lean; deleted (correct under the retraction
     premise), after three turns spent treating it as a safeguard.
   - Injury limit: removed. But the six old injuries were then closed through the full
     authority-bundle route (43 minutes, new "catch-up transaction mechanism", commits
     `e64888559`, `87bc0b310`), which adds code to machinery Joe has marked for probable
     retraction.
   - Seven protected-path tests were left skipped, not deleted.
   - The prose-to-hole admission ledger (six commits today) answers a real fault
     (selecting a mission with no stated want), and it is recorded in
     `E-prose-to-hole.md`, but I found no Hazel room or manifest obligation for it. As
     things stand it is new unspecified surface, built the same way as the rules being
     deleted.

## What I think follows

- **Alignment of the three AIF layers** (task selection, cascade construction, action
  construction): partly built. Layers one and two have receipts on the canonical route
  (audit, "Resolved by `af9625331`"); layer three has a producer but no live trial. I
  would call this the honest state and it matches the Hazel room.
- **Alignment of everything around the layers** (launchers, gates, ledgers, repair
  machinery): not established in either direction. Hazel has no positive statement of what
  the launcher must do, so nothing there can be shown surplus except by Joe noticing it.
- The cheapest correction to the method is a rule for the word "infrastructure": an item
  keeps that disposition only if a named Hazel room or Lean declaration requires it;
  otherwise its disposition is `retract` (or `residual` with a reopen condition). Applied
  to the 144 items, plus the launcher's exit points and the Python loop, that gives the
  retraction list in one pass, before more repairs are made to things on it.
- If claude-68's formal-spec-in-Clojure layer can state the obligations as checkable
  predicates over the running namespaces, it would replace the hand-set booleans in point 2,
  which is where "alignment" is currently notional.

## Checks I did not make

- Whether each of the 54 discharged obligations' tests pins what its obligation says.
- Whether any of the 144 infrastructure items is in fact required by the Lean WM adapter.

## Correction, 2026-12-20 04:40Z (from codex-23, checked against the run records)

- The 04:02Z click completed. The dirty-checkout stop at 04:14Z only stopped the
  supervisor from dispatching an automatic repair; the run stayed held in the debugger at
  its selection breakpoint and codex-23 resumed it by hand through cascade execution,
  construction, author/reviewer revision, grounding, learning and terminal publication.
  Click `wm-click-83cb70b6-da2b-45d0-8e23-351864e4475b`, run
  `2026-12-20-005c0923-3247-4cfb-a482-b3be2ab75acb`, reported outcome `grounded-progress`.
  `data/wm-runs/terminal-publication-2026-12-20-005c0923-….edn` exists. I have not read
  the run record itself; its injury-evidence file reports `:loop-node-exercise` as
  `:incomplete` (2 present, 1 refused, 1 not applicable).
- The 03:47Z attempt was `not-launched` because the loop omitted the Lean/Hazel authority
  envelope the admission endpoint requires, not because of load.
- codex-23 agrees that prose-hole admission is specification-residual until an obligation
  admits it, and that "infrastructure" is not sufficient authority to keep an item.
- So point 1 stands as a statement about the Hazel rooms (they have not been updated for
  this run), but "no completed click" was wrong.
