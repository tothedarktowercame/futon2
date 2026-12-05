# PC-X1 — fit and glue squares for `E-final-plop-before-next-click`

## 1. Wants

Source throughout this section: `/home/joe/code/futon2/holes/excursions/E-final-plop-before-next-click.md`.

1. Lines 34–35: “**Lean: the reading step.** State concern reading, want recruitment, used-toward and row closure. No module has it.”
2. Lines 36–38: “**Lean: join the blend to the run.** Join `ThreeHalvesBlend` and the five modules round it to `R20Step`, `R20Run`, `SelectionGOverCascades`.”
3. Lines 39–42: “**Lean: one cascade score.** Keep the October statement (`CascadeCoApplyGNovelty.scoreCascadeCoN`, defined on joined cascades) and restate the run certificate over it.”
4. Lines 43–45: “**Clojure: the reading step on the click path** after selection, each file naming its Lean module”.
5. Lines 46–50: “**Delete from the click path:** the second choice step (`selection-judge` → `judge` in `war_machine.clj`), its scorers (`cascade_shape_g`, `wm/cascade_decision`), and the September declared-cascade loader with its hash-pinned files (`cascade_sources`).”
6. Lines 51–52: “**Run-time checks,** one per kept step, including: the cascade executed is the one the reading step produced; the score used is the port of the one Lean score.”
7. Lines 56–58: “**D24: several linked benefits.** `SelectionR1.belowMass` is stated for one benefit; the code takes one minus the product over an item's benefits”.
8. Lines 59–62: “**Admission per Joe's rulings of 12-04.** All open excursions are admitted without a benefit link in advance”.
9. Line 63: “**One retry** when the benefit read answers `refused` on a passing store-read failure.”
10. Lines 64–65: “**Confirm on a fixture** that nothing is dispatched before the stop-after-selection breakpoint.”

## 2. Recruit

I wrote two queries per want from the text above line 67. They are in `queries.json`; the top 14 returned for each are in `abduce-out.json`. The judgements below are mine. Full BECAUSE text, relation, falsifying test and judgement are also in the sealed JSON.

| Want | Kept regularity | Relation | Why / test that it is not in effect | Judgement |
|---|---|---|---|---|
| 1, 6 | `agent/evidence-over-assertion` | should close | Mission quotes, traces and mismatch tests turn “trust me” into “check this.” Not in effect if the claims can be reconstructed without any anchor. | strong |
| 2 | `cascade-construction/choose-the-grain-where-state-lives` | should close | The square/run bridge must choose the unit both scored and enacted. Not in effect if the old bridge already carries fitted facts into that unit. | moderate |
| 6 | `contracts/every-entry-has-a-falsifier` | should close | A runtime certificate matters by rejecting wrong implementations. Not in effect if checks pass after substituting another cascade or score. | strong |
| 3 | `aif/hierarchical-and-temporal-depth` | bears against plan | “One score” still needs explicit grain adapters; one quantity must not silently serve two levels. Not in effect if both names are definitionally one quantity at one grain. | moderate |
| 4 | `war-machine/inhabitation-threshold` | should close | Lab-only code produces no click evidence. Not in effect if an ordinary click already traverses it. | moderate |
| 5 | `proof-coherence/one-owner-per-displayed-chain` | should close | Two choosers make one apparent chain change owner. Not in effect if the stages have distinct nested roles and typed endpoints. | moderate |
| 7 | `aif/currency-before-merge` | bears against plan | The product requires a stated joint model, not just a formula. Not in effect if a theorem already entails it from named marginal/independence assumptions. | moderate |
| 8 | `pattern-coherence/scope-boundaries` | should close | Admission needs both an open-item inclusion and closed-item exclusion. Not in effect if either counterexample is admitted. | weak |
| 9 | `self-heal/retry-only-the-repaired-phase` | bears against plan | An unchanged-boundary retry merely repeats failure. Not in effect if repeated reads legitimately vary and that variation is evidenced. | strong |
| 10 | `musn/pause-backtrace` | should close | A stop is reliable only with an observable trace. Not in effect if dispatch can happen while the same pause record appears. | moderate |

Want 8 was thin: the library returned only generic boundary patterns, not the specific regularity that an inferred service relation cannot be required before the process that infers it. I drafted that missing pattern's IF/HOWEVER/THEN/BECAUSE in `stop-5b-squares.json` rather than padding the result.

## 3. Fit and seal

`stop-5b-squares.json` contains ten complete fit squares: ground roles and quoted regularity; quoted pattern and target IF/HOWEVER; role→particular fits with quotes; THEN, predictions, closing checks and could-fail conditions; and Boolean mechanisms. It was sealed before I read line 67 onward.

SHA-256: `5ee1c036e807dd42eb8dccd571c58c190f2faea67ca5346b64d56c3559681af9` (also in `stop-5b-squares.json.sha256`).

The reusable tokens are deliberately few. `reading-grounded` flows from evidence anchors into click-path inhabitation; `runtime-alignment-witnessed` flows into the falsifier; `reading-on-click` flows into deletion of the competing owner. All other squares are independent prerequisites of their own want. A token is reused only for the same proposition.

## 4. Glue and run

I ran, in its own process and exactly from `/home/joe/code/futon3c`:

```text
clojure -M /tmp/c27/ex/stop-5b/stop_5b_glued_squares.clj /tmp/c27/ex/stop-5b/stop-5b-glued.edn
```

The run succeeded. It emitted one harmless namespace warning because my helper `parents` shadows `clojure.core/parents`; this was not a gluing refusal.

### Needs, makes, and order

| Square | Needs | Makes |
|---|---|---|
| evidence-anchors | reading stated; mission anchors; runtime checks | reading grounded; runtime alignment witnessed |
| state-grain | blend content defined; run grain chosen | blend joined to run |
| runtime-falsifier | runtime alignment witnessed; mismatch fixtures | alignment falsifiable |
| one-score-levels | October score kept; September chain adapter only | one cascade score |
| inhabit-reading | reading grounded; click-path installation | reading on click |
| one-choice-owner | reading on click; old choice path deleted | one authoritative route |
| benefit-currency | multi-benefit statement; joint-model assumptions | multi-benefit rule justified |
| admission-boundary | open unlinked admitted; closed excluded | admission rule bounded |
| bounded-retry | one retry; transient-failure evidence | retry policy safe |
| pause-fixture | fixture run; zero dispatch observed | breakpoint verified |

The only cross-square order the sharing forces is:

1. `evidence-anchors` → `runtime-falsifier` on `runtime-alignment-witnessed`;
2. `evidence-anchors` → `inhabit-reading` on `reading-grounded`;
3. `inhabit-reading` → `one-choice-owner` on `reading-on-click`.

The other seven squares can proceed in parallel. This is substantially less serial than the target's prose order.

### Closure under the two plans

Under the plan literally stated in lines 34–65, wants 1–6, 8 and 10 close. Wants 7 and 9 do not:

- Want 7 lacks the joint-model assumption that would warrant the product.
- Want 9 says “passing store-read failure,” but does not state what observation makes the boundary changed rather than merely retried.

Under the adjusted plan—state the joint model for want 7, and require evidence of transient boundary change for want 9—all ten close. These are judgements encoded as world inputs, not facts established by the solver.

### Traces

Every full recursive trace is in `stop-5b-glued.edn` under `:traces`. Compactly:

- W1: `reading-step-stated` + `mission-anchors-present` —[evidence-anchors]→ `reading-grounded` —[want-1]→ closed.
- W2: `blend-content-defined` + `run-grain-chosen` —[state-grain]→ `blend-run-joined` —[want-2]→ closed.
- W3: `october-score-kept` + `september-chain-adapter-only` —[one-score-levels]→ `one-cascade-score` —[want-3]→ closed.
- W4: W1's `reading-grounded` + `click-path-reading-installed` —[inhabit-reading]→ `reading-on-click` —[want-4]→ closed.
- W5: W4's `reading-on-click` + `old-choice-path-deleted` —[one-choice-owner]→ `one-authoritative-route` —[want-5]→ closed.
- W6: `runtime-checks-installed` + `mission-anchors-present` —[evidence-anchors]→ `runtime-alignment-witnessed`; with `mismatch-fixtures-pass` —[runtime-falsifier]→ `alignment-falsifiable` —[want-6]→ closed.
- W7: `multi-benefit-statement-written` + `joint-model-assumptions-stated` —[benefit-currency]→ justified —[want-7]→ closed.
- W8: `open-unlinked-admitted` + `closed-items-excluded` —[admission-boundary]→ bounded —[want-8]→ closed.
- W9: `one-retry-implemented` + `transient-failure-evidence` —[bounded-retry]→ safe —[want-9]→ closed.
- W10: `breakpoint-fixture-run` + `zero-dispatch-observed` —[pause-fixture]→ verified —[want-10]→ closed.

### But-for and refusals

The EDN contains every per-action and per-square intervention. Each action is but-for its directly served want; shared actions also block downstream wants (for example turning off `mission-anchors-present` blocks 1, 4, 5 and 6). Turning off any square's mechanisms blocks exactly its served want plus the downstream chain where applicable.

No gluing refusal occurred while constructing the accepted theory (`:during-construction []`). Deliberate negative probes were refused as expected: `:double-mechanism` for two makers of `reading-on-click`; `:undeclared-sharing` for an undeclared consumer; and `:cycle` for `cycle-x ↔ cycle-y`.

## 5. Where the method got in the way

Easy: extracting the wants, writing target-grounded open/close statements, fitting evidence/falsifier/retry patterns, and gluing explicitly shared tokens. The fit-square shape forced useful falsifiers and made the three real dependencies visible.

Forced or distorted: for weak matches (especially wants 4, 5, 8 and 10), the required full square made a generic analogy look more causal than I believe it is. `proof-coherence/one-owner-per-displayed-chain` is a presentation regularity transferred to runtime ownership; that is plausible, not established. `scope-boundaries` does not explain why unlinked excursions should be admitted. I would not treat those BECAUSE clauses as empirical engines without trials.

The Boolean grammar erased three things. First, “passing store-read failure” is probabilistic/transient, but became the hard token `transient-failure-evidence`. Second, the multi-benefit issue is about a joint probability model, but became a Boolean assumption. Third, “all kept steps align” is quantified over a changing set, but became one token. I wanted probabilities for whether each ground regularity stands here, and a quantified predicate for per-step checks.

BECAUSE search often returned topical prose that could not fail on this target. It was useful as a reading queue, not as recruitment by itself. I also had to invent token names that already imply my interpretation (`one-authoritative-route`, `alignment-falsifiable`); the gluer then validates consistency of my naming, not truth of the interpretation.

At most three changes:

1. Let a fit reject a retrieved pattern after a short “no target-specific falsifier” check; require full square detail only for retained patterns.
2. Add typed equations for probability, quantification and observations, or allow an opaque checked predicate beside Boolean wiring.
3. Separate “world action,” “observed condition,” and “regularity-confidence” tokens so plans do not silently assert that uncertain conditions hold.

Process error: I accidentally invoked the supplied script itself once from this directory. Because that script hard-codes `/tmp/c27/queries.json` and `/tmp/c27/abduce-out.json`, it overwrote `/tmp/c27/abduce-out.json` despite the instruction not to do so (and recomputed `/tmp/c27/because-emb.npy`). I then ran a custom query against my own files. I cannot honestly claim the shared files were untouched or restore their prior bytes because no prior digest/copy was available. All deliverables remained confined to the requested directory, but this intermediate write did not.

## 6. Compare after sealing

The squares' partial order differed sharply from the owners' initial order. The target said: print/review Lean for 1, 2, 3, 7, then build 4–6 and 8–10 (target lines 117–123). The squares required only evidence-grounding before click-path reading, reading before deleting the second owner, and runtime witnesses before falsifier tests. They did **not** make item 3 or 7 prerequisites of items 4, 8 or 10.

The owners quickly found the same loosening: item 3 was “narrower than written” because Lean already names the canonical score (lines 130–138), and the reading-scoring framework already existed while formation of the reading was missing (lines 164–169). This agrees with the squares' separation of `one-cascade-score`, `reading-grounded` and `reading-on-click` rather than one serial chain.

For item 5, the actual blocker was more concrete than my “one owner” square: the deletion targets had live readers, and a want cascade lacked reading pins, per-occurrence squares, executable-cascade identity and certificate fields (lines 394–411). The owners therefore ordered removal after the replacement executes once: PC-R3 needs PC-D4 and PC-R2 (lines 297–300). My square predicted the replacement-before-deletion edge but missed those data-shape blockers.

For item 7, my square said the product needed joint-model assumptions. The owners initially found exactly such a mean-field product family but no theorem joining its types to `SelectionR1` (lines 172–177). Joe then rejected aggregation itself: “each linked benefit is treated as the one-benefit case” and “no ‘at least one’ event” (lines 234–243). Thus my adjusted product plan is wrong relative to the owner's eventual ruling; the correct adjustment removes the merge rather than warrants it.

For item 9, my square objected to retry without evidence of a changed/transient boundary. The owners' acceptance test instead operationalised boundedness: one injected failure recovers; two failures return a named refusal (lines 289–290). Later, only the mission-list dump had the retry and it was not on the click path (lines 1065–1070). The actual blocker was placement, not a missing probabilistic model, though the test does supply the “one new observation, then stop” discipline my square wanted.

For item 10, the squares treated the fixture as independent, and the owners did too: PC-R5 had no prerequisites (lines 297–301). The test landed even while most click-path work remained open (lines 1065–1070). That is a direct match.

The largest blocker the squares missed was architectural and discovered later: no function mapped square content to an interpreted transition, and existing square records had placeholder elements with no joinable content (lines 1291–1313). The squares assumed `blend-content-defined` and `run-grain-chosen` as world inputs; the owners found those inputs did not exist. Joe then changed priority to “underpinning stuff first” because selection was impossible without cascade architecture (lines 1272–1276). This is the main difference between a clean Boolean plan and the actual work.

The later owner plan converged on the method's desired join: an applied square needs IF/HOWEVER particulars, makes THEN-check tokens, joins on shared tokens, and measures mission rows rather than “last occurrence done” (lines 1358–1361). That agreement is significant, but it was reached by discovering a missing representation layer, not by executing the ten-item order.

## Completeness

Finished: wants, 20 queries/top-14 results, recruitment judgements, ten sealed fit squares, SHA, script, successful glued EDN, plan/adjusted worlds, traces, but-for interventions, refusal probes, method critique, and post-seal comparison.

Not finished: I did not restore the accidentally overwritten shared query output/embedding bytes; I did not test any claim against a live click or serving JVM (forbidden); and the weak want-8 regularity remains a drafted missing pattern rather than a library pattern.
