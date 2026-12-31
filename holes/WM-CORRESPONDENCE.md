# War Machine: Lean to Clojure, declaration by declaration

One row per Lean declaration the build implements (`WM-BOARD.md`, section 3). Each coordinator keeps their own section current at every merge: layer 1 is claude-77's, layers 2 and 3 on a mission and the whole click are claude-78's, the frame around a click is claude-79's.

## Layers 2 and 3 on a mission, and the whole click (claude-78)

Code: futon2 main `68c967838`. State of every row below: **verified** in Lean and **built** in Clojure; **none is wired** to a live entry.

- **How it was made:** a script matched each Lean declaration to the function with the same name or whose docstring cites it, and to the tests whose comments cite it. I corrected the wrong matches by hand. It is a reading, not a proof that the two agree.
- **Checked by:** "names it" means the test's comment cites the declaration and checks a Lean value, refusal or law. "calls it" means the test only calls the function. An empty cell means neither was found: a private function reached through its caller, or a gap.
- **Private functions** are listed where they carry the definition.
- **Later Lean:** newer commits change some of these files (entry 6c, 5a3). The rows follow the commits given, not the newest.

### `LifecycleFirstFit.lean` at mathlib4 `6dd29103ce` (V-LEAN-58)

| Lean | Clojure | Checked by |
|---|---|---|
| `Cited`:30 | `lifecycle_first_fit/cited-conditions` 138 | `conditions` lifecycle_first_fit_test:146, names it |
| `CitedFit`:38 | `lifecycle_first_fit/cited-conditions` 138<br>`lifecycle_first_fit/row-conditions` 131 | `outstanding-goals` lifecycle_first_fit_test:125, names it |
| `proposal`:94 | `lifecycle_first_fit/proposal` 202 |  |
| `rejected_pattern`:124 (theorem) |  | `written-and-rejected` lifecycle_first_fit_test:58, names it |
| `facts`:147 | `lifecycle_first_fit/facts` 16 | `held-sources` lifecycle_click_test:488<br>`previous-menu` lifecycle_click_test:524, names it |
| `question`:149 | `lifecycle_first_fit/question` 97 | `latest-question` lifecycle_first_fit_test:88, names it |
| `asked`:152 | `lifecycle_first_fit/asked` 102 | `latest-question` lifecycle_first_fit_test:88, names it |
| `openQuestion`:155 | `lifecycle_first_fit/open-question?` 107 | `latest-question` lifecycle_first_fit_test:88, names it |
| `latest`:159 (theorem) | `lifecycle_first_fit/open-question?` 107 | `latest-question` lifecycle_first_fit_test:88, names it |
| `DistinctGoals`:164 | `lifecycle_first_fit/distinct-goals?` 155 | `distinct-goals` lifecycle_first_fit_test:102, names it |
| `EligibleIndex`:168 | `lifecycle_first_fit/row-conditions` 131<br>`lifecycle_first_fit/distinct-then?` 164<br>`lifecycle_first_fit/eligibility` 183 | `distinct-goals` lifecycle_first_fit_test:102<br>`outstanding-goals` lifecycle_first_fit_test:125<br>`conditions` lifecycle_first_fit_test:146, names it |
| `NoEligibleIndex`:181 | `lifecycle_first_fit/no-eligible?` 193 | `passages-and-fit` lifecycle_first_fit_test:40<br>`latest-question` lifecycle_first_fit_test:88<br>`malformed` lifecycle_first_fit_test:173, calls it |
| `transfer`:191 (theorem) | `lifecycle_first_fit/eligibility` 183 | `passages-and-fit` lifecycle_first_fit_test:40<br>`two-rows` lifecycle_first_fit_test:74<br>`latest-question` lifecycle_first_fit_test:88, calls it |
| `good`:228 | `plan_typing_choice/good?` 46 | `good-and-masked` plan_typing_choice_test:97, names it |
| `allowable`:248 (theorem) | `plan_typing_choice/good?` 46 | `good-and-masked` plan_typing_choice_test:97, names it |
| `entryFor`:281 | `lifecycle_first_fit/write` 216 | `written-and-rejected` lifecycle_first_fit_test:58<br>`two-rows` lifecycle_first_fit_test:74<br>`distinct-goals` lifecycle_first_fit_test:102, calls it |
| `breadcrumb`:287 | `lifecycle_first_fit/asked` 102<br>`lifecycle_first_fit/write` 216 | `written-and-rejected` lifecycle_first_fit_test:58<br>`two-rows` lifecycle_first_fit_test:74<br>`distinct-goals` lifecycle_first_fit_test:102, calls it |
| `replaceRow`:300 | `lifecycle_first_fit/replace-row` 211 |  |
| `write`:303 | `lifecycle_first_fit/write` 216 | `written-and-rejected` lifecycle_first_fit_test:58<br>`two-rows` lifecycle_first_fit_test:74<br>`distinct-goals` lifecycle_first_fit_test:102, calls it |
| `fresh_agrees`:311 (theorem) |  | `written-and-rejected` lifecycle_first_fit_test:58, names it |
| `keepsGoals`:386 (theorem) | `lifecycle_first_fit/write` 216 | `distinct-goals` lifecycle_first_fit_test:102<br>`click-keeps-goals` lifecycle_click_test:291, names it |

- Example declarations cited by a test: 25 of 43.
- No row (34; abbreviations, fixtures, proof steps, and theorems no test cites): `judge_differs`, `needs_citation`, `past_end`, `ofHoleFit`, `fromPatternInput`, `openRow`, `start_has_fit`, `judged`, `firstTyping`, `typed_after`, `rejected_unchanged`, `citedRecord`, `Catalogue`, `Index`, `noCitedFit_implies`, `appended`, `newPatterns_then_fit`, `newPattern_then_fit`, `addedSquare`, `sequence`, `weight`, `validWrite`, `after`, `rejectedWrite`, `refusalQuestion`, `refusedAgain`, `otherQuestion`, `acceptedWrite`, `otherGoal`, `others`, `sameHeld`, `partialReport`, `noRetyping`, `typedFit`.

### `LifecycleClick.lean` at mathlib4 `98e898ab67` (V-LEAN-62)

| Lean | Clojure | Checked by |
|---|---|---|
| `Action`:23 | `lifecycle_click/actions` 81 | `saved-and-actions` lifecycle_click_test:34<br>`agrees` lifecycle_click_test:51<br>`mixed-priors` lifecycle_click_test:69, calls it |
| `VerdictOn`:30 | `lifecycle_click/verdict?` 197 |  |
| `EntryOn`:36 | `lifecycle_click/apply` 229 | `mismatch-keeps-typing` lifecycle_click_test:342<br>`wrong-hole-and-invalid-receipts` lifecycle_click_test:370<br>`held-sources` lifecycle_click_test:488, calls it |
| `SavedOn`:41 | `lifecycle_click/resume` 23 | `saved-and-actions` lifecycle_click_test:34<br>`run-two` lifecycle_click_test:153<br>`fresh-agreement` lifecycle_click_test:242, calls it |
| `Verdict`:45 | `lifecycle_click/verdict?` 197 |  |
| `Saved`:47 | `lifecycle_click/resume` 23<br>`lifecycle_click/check` 264 | `saved-and-actions` lifecycle_click_test:34, names it |
| `judgments`:51 | `lifecycle_click/judgments` 153 | `exhausted-and-reopened` lifecycle_click_test:178<br>`refusal-bound` lifecycle_click_test:197<br>`blocked-second-and-other-row` lifecycle_click_test:216, calls it |
| `typingBelief`:56 | `lifecycle_click/typing-belief` 158 | `run-two` lifecycle_click_test:153<br>`fresh-agreement` lifecycle_click_test:242<br>`delivered-second` lifecycle_click_test:270, calls it |
| `fresh`:62 | `lifecycle_click/fresh` 13 | `fresh-agreement` lifecycle_click_test:242, calls it |
| `freshGoal`:66 (theorem) | `lifecycle_click/fresh` 13 | `fresh-agreement` lifecycle_click_test:242, names it |
| `resume`:71 | `lifecycle_click/resume` 23 | `saved-and-actions` lifecycle_click_test:34, names it |
| `settled`:76 | `lifecycle_click/settled?` 41 | `blocked-second-and-other-row` lifecycle_click_test:216<br>`fresh-agreement` lifecycle_click_test:242<br>`covered` lifecycle_click_test:446, calls it |
| `delivered`:81 | `lifecycle_click/delivered` 50 | `done-stays` lifecycle_click_test:403, names it |
| `finish`:85 | `lifecycle_click/finish` 32 | `finish-and-report` lifecycle_click_test:310, names it |
| `sources`:87 (theorem) | `lifecycle_click/sources` 58 | `held-sources` lifecycle_click_test:488, names it |
| `agrees`:95 (theorem) | `lifecycle_click/delivered` 50 | `agrees` lifecycle_click_test:51<br>`finish-and-report` lifecycle_click_test:310<br>`held-sources` lifecycle_click_test:488, names it |
| `freshOpen`:109 (theorem) |  | `fresh-agreement` lifecycle_click_test:242, names it |
| `filledDone`:113 (theorem) | `lifecycle_click/settled?` 41 | `blocked-second-and-other-row` lifecycle_click_test:216<br>`fresh-agreement` lifecycle_click_test:242<br>`covered` lifecycle_click_test:446, calls it |
| `canFill`:117 | `lifecycle_click/can-fill?` 72 | `saved-and-actions` lifecycle_click_test:34, names it |
| `actions`:126 | `lifecycle_click/actions` 81 | `saved-and-actions` lifecycle_click_test:34, names it |
| `noWork`:128 (theorem) | `lifecycle_click/actions` 81 | `held-sources` lifecycle_click_test:488, names it |
| `Work`:136 | `lifecycle_click/actions` 81 | `saved-and-actions` lifecycle_click_test:34<br>`agrees` lifecycle_click_test:51<br>`mixed-priors` lifecycle_click_test:69, calls it |
| `idle`:137 | `lifecycle_click/actions` 81 | `saved-and-actions` lifecycle_click_test:34, names it |
| `prior`:139 | `lifecycle_click/prior` 100 | `saved-and-actions` lifecycle_click_test:34, names it |
| `direct`:143 | `lifecycle_click/direct` 108 | `saved-and-actions` lifecycle_click_test:34<br>`mixed-priors` lifecycle_click_test:69, names it |
| `channel`:149 | `lifecycle_click/channel` 114 |  |
| `forecast`:153 | `lifecycle_click/forecast` 119 | `saved-and-actions` lifecycle_click_test:34<br>`mixed-priors` lifecycle_click_test:69, calls it |
| `trial`:168 | `lifecycle_click/trial` 126 | `decision-and-check` lifecycle_click_test:427, names it |
| `directG`:173 (theorem) | `lifecycle_click/trial` 126 | `mixed-priors` lifecycle_click_test:69, names it |
| `minimum`:200 (theorem) | `lifecycle_click/choose` 137 | `mixed-priors` lifecycle_click_test:69, names it |
| `best`:205 | `lifecycle_click/choose` 137 | `saved-and-actions` lifecycle_click_test:34<br>`agrees` lifecycle_click_test:51<br>`mixed-priors` lifecycle_click_test:69, calls it |
| `decision`:207 | `lifecycle_click/choose` 137 | `saved-and-actions` lifecycle_click_test:34<br>`agrees` lifecycle_click_test:51<br>`mixed-priors` lifecycle_click_test:69, calls it |
| `choose`:211 | `lifecycle_click/choose` 137 | `decision-and-check` lifecycle_click_test:427, names it |
| `previous`:215 (theorem) |  | `mixed-priors` lifecycle_click_test:69<br>`run-two` lifecycle_click_test:153<br>`delivered-second` lifecycle_click_test:270, names it |
| `selected`:247 (theorem) | `lifecycle_click/choose` 137 | `saved-and-actions` lifecycle_click_test:34<br>`agrees` lifecycle_click_test:51<br>`mixed-priors` lifecycle_click_test:69, calls it |
| `chooses`:272 (theorem) | `lifecycle_click/choose` 137 | `saved-and-actions` lifecycle_click_test:34<br>`agrees` lifecycle_click_test:51<br>`mixed-priors` lifecycle_click_test:69, calls it |
| `update`:279 | `lifecycle_click/update` 167 | `run-failed-fill` lifecycle_click_test:349, calls it |
| `marginal`:284 (theorem) | `lifecycle_click/update` 167 | `run-failed-fill` lifecycle_click_test:349, calls it |
| `writeFill`:288 | `lifecycle_click/write-fill` 207 |  |
| `apply`:292 | `lifecycle_click/apply` 229 | `wrong-hole-and-invalid-receipts` lifecycle_click_test:370<br>`done-stays` lifecycle_click_test:403<br>`decision-and-check` lifecycle_click_test:427, names it |
| `applyTyping`:319 (theorem) | `lifecycle_click/apply` 229 | `mismatch-keeps-typing` lifecycle_click_test:342<br>`wrong-hole-and-invalid-receipts` lifecycle_click_test:370<br>`held-sources` lifecycle_click_test:488, calls it |
| `refusedTyping`:332 (theorem) | `lifecycle_click/apply` 229 | `exhausted-and-reopened` lifecycle_click_test:178, names it |
| `click`:353 | `lifecycle_click/click` 254 | `decision-and-check` lifecycle_click_test:427, names it |
| `Refusals`:375 |  | `refusal-bound` lifecycle_click_test:197, names it |
| `afterRefusal`:382 (theorem) |  | `refusal-bound` lifecycle_click_test:197, names it |
| `refusalBound`:397 (theorem) |  | `refusal-bound` lifecycle_click_test:197, names it |
| `clickPattern`:429 (theorem) | `lifecycle_click/click` 254 | `exhausted-and-reopened` lifecycle_click_test:178, names it |
| `fillKeeps`:440 (theorem) |  | `click-keeps-goals` lifecycle_click_test:291, names it |
| `clickKeeps`:461 (theorem) | `lifecycle_click/click` 254 | `click-keeps-goals` lifecycle_click_test:291, names it |
| `click_total`:478 (theorem) | `lifecycle_click/click` 254 | `run-two` lifecycle_click_test:153<br>`exhausted-and-reopened` lifecycle_click_test:178<br>`refusal-bound` lifecycle_click_test:197, calls it |
| `done_stays`:480 (theorem) |  | `done-stays` lifecycle_click_test:403, names it |
| `retryScore`:486 (theorem) |  | `mixed-priors` lifecycle_click_test:69<br>`run-failed-fill` lifecycle_click_test:349, names it |
| `retryOrder`:505 (theorem) |  | `run-failed-fill` lifecycle_click_test:349, names it |
| `half`:522 (theorem) | `lifecycle_click/direct` 108 | `saved-and-actions` lifecycle_click_test:34, names it |
| `Wins`:528 |  | `run-two` lifecycle_click_test:153, names it |
| `two`:532 (theorem) |  | `run-two` lifecycle_click_test:153, names it |
| `typingChoice`:566 (theorem) |  | `run-two` lifecycle_click_test:153, names it |
| `fillChoice`:572 (theorem) |  | `run-two` lifecycle_click_test:153, names it |
| `fillClick`:632 (theorem) | `lifecycle_click/apply` 229 | `mismatch-keeps-typing` lifecycle_click_test:342, names it |
| `run_two`:643 (theorem) |  | `run-two` lifecycle_click_test:153, names it |
| `exhausted`:666 (theorem) |  | `exhausted-and-reopened` lifecycle_click_test:178, names it |
| `reopened`:693 (theorem) |  | `exhausted-and-reopened` lifecycle_click_test:178, names it |
| `run_rejected`:713 (theorem) |  | `run-rejected` lifecycle_click_test:325, names it |
| `run_failed_fill`:725 (theorem) |  | `run-failed-fill` lifecycle_click_test:349, names it |
| `unnamed_run`:737 (theorem) |  | `run-two` lifecycle_click_test:153, names it |
| `wrong_hole`:744 (theorem) |  | `wrong-hole-and-invalid-receipts` lifecycle_click_test:370, names it |
| `sharedGoal`:752 (theorem) |  | `blocked-second-and-other-row` lifecycle_click_test:216, names it |
| `blockedSecond`:769 (theorem) |  | `blocked-second-and-other-row` lifecycle_click_test:216, names it |
| `sameTrial`:927 (theorem) | `lifecycle_click/trial` 126 | `fresh-agreement` lifecycle_click_test:242, names it |
| `oneEligible`:962 (theorem) |  | `fresh-agreement` lifecycle_click_test:242, names it |
| `agreement`:982 (theorem) |  | `fresh-agreement` lifecycle_click_test:242, names it |
| `resume_run`:1013 (theorem) |  | `resume-run` lifecycle_click_test:416, names it |

- Example declarations cited by a test: 11 of 16.
- No row (28; abbreviations, fixtures, proof steps, and theorems no test cites): `Entry`, `menu`, `trialOn`, `scoreOn`, `G`, `choose_eq`, `typingPattern`, `clickTyping`, `clickRefused`, `rowBound`, `retryG`, `state`, `evidence`, `passage`, `patternOn`, `pattern`, `catalogue`, `proposal`, `judge`, `eligible`, `typeClick`, `first`, `second`, `oneRefusal`, `alternative`, `retry`, `twoRows`, `oneProposal`.

### `LifecycleSplit.lean` at mathlib4 `e3c6ee6719` (V-LEAN-63)

| Lean | Clojure | Checked by |
|---|---|---|
| `Part`:17 | `lifecycle_split/part?` 59 | `verdict-controls-posterior` lifecycle_split_test:157, names it |
| `Proposal`:26 | `lifecycle_split/proposal?` 65 | `malformed` lifecycle_split_test:232, names it |
| `Part.posterior`:35 | `lifecycle_split/posterior` 74 | `verdict-controls-posterior` lifecycle_split_test:157, names it |
| `before`:40 | `lifecycle_split/before` 82 | `mixed-and-rise` lifecycle_split_test:169, names it |
| `after`:41 | `lifecycle_split/after` 88 | `refusals` lifecycle_split_test:109<br>`mixed-and-rise` lifecycle_split_test:169, names it |
| `child`:44 | `lifecycle_split/child` 234 |  |
| `replace`:47 | `lifecycle_split/install` 241 |  |
| `goals`:50 | `lifecycle_split/install` 241 | `row-order` lifecycle_split_test:273, names it |
| `install`:53 | `lifecycle_split/install` 241 |  |
| `mentioned`:66 | `lifecycle_split/mentioned` 91 | `history` lifecycle_split_test:254, names it |
| `used`:73 | `lifecycle_split/used` 106 | `history` lifecycle_split_test:254, names it |
| `ancestor`:77 | `lifecycle_split/ancestor?` 115 | `history` lifecycle_split_test:254, names it |
| `Valid`:81 | `lifecycle_split/part-failures` 134<br>`lifecycle_split/eligibility` 192 | `valid-conditions` lifecycle_split_test:185<br>`part-conditions` lifecycle_split_test:213<br>`malformed` lifecycle_split_test:232, names it |
| `voteOK`:99 | `lifecycle_split/vote-failures` 148 | `refused-votes` lifecycle_split_test:131, names it |
| `approved`:105 | `lifecycle_split/approved?` 185 | `refusals` lifecycle_split_test:109<br>`refused-votes` lifecycle_split_test:131, names it |
| `accepts`:110 | `lifecycle_split/accepts?` 229 | `accepted-plan` lifecycle_split_test:38<br>`refused-votes` lifecycle_split_test:131<br>`mixed-and-rise` lifecycle_split_test:169, calls it |
| `split`:113 | `lifecycle_split/split` 252 | `accepted-plan` lifecycle_split_test:38<br>`rows-and-scores` lifecycle_split_test:60<br>`refusals` lifecycle_split_test:109, calls it |
| `belief`:118 | `lifecycle_split/belief` 264 | `rows-and-scores` lifecycle_split_test:60<br>`nested` lifecycle_split_test:323<br>`settled-part` lifecycle_split_test:358, calls it |
| `complete`:121 | `lifecycle_split/complete?` 269 | `settled-part` lifecycle_split_test:358, names it |
| `parentNow`:124 | `lifecycle_split/parent-now` 279 | `settled-part` lifecycle_split_test:358, names it |
| `restored`:129 | `lifecycle_split/restored` 287 | `rows-and-scores` lifecycle_split_test:60<br>`nested` lifecycle_split_test:323<br>`settled-part` lifecycle_split_test:358, calls it |
| `work`:136 | `lifecycle_split/work` 296 | `rows-and-scores` lifecycle_split_test:60<br>`stable-work` lifecycle_split_test:288<br>`nested` lifecycle_split_test:323, names it |
| `keepsRecord`:141 (theorem) | `lifecycle_split/work` 296 | `rows-and-scores` lifecycle_split_test:60<br>`malformed` lifecycle_split_test:232<br>`stable-work` lifecycle_split_test:288, calls it |
| `install_unique`:145 (theorem) | `lifecycle_split/install` 241 | `stable-work` lifecycle_split_test:288, names it |
| `claim`:168 |  | `stable-work` lifecycle_split_test:288, names it |
| `Stable`:173 |  | `stable-work` lifecycle_split_test:288, names it |
| `preserves`:187 (theorem) |  | `stable-work` lifecycle_split_test:288, names it |
| `work_step`:245 (theorem) | `lifecycle_split/work` 296 | `stable-work` lifecycle_split_test:288, names it |
| `work_list`:252 (theorem) | `lifecycle_split/work` 296 | `stable-work` lifecycle_split_test:288, names it |
| `part_statements`:262 (theorem) |  | `stable-work` lifecycle_split_test:288, names it |
| `agreesWithSplit`:269 (theorem) |  | `row-order` lifecycle_split_test:273, names it |
| `listed`:288 (theorem) |  | `accepted-plan` lifecycle_split_test:38, names it |
| `unchanged`:299 (theorem) |  | `accepted-plan` lifecycle_split_test:38<br>`row-order` lifecycle_split_test:273, names it |
| `keepsGoals`:309 (theorem) |  | `accepted-plan` lifecycle_split_test:38<br>`row-order` lifecycle_split_test:273, names it |
| `filled_iff`:332 (theorem) | `lifecycle_split/parent-now` 279 | `rows-and-scores` lifecycle_split_test:60<br>`settled-part` lifecycle_split_test:358, names it |
| `heldFacts`:339 (theorem) |  | `rows-and-scores` lifecycle_split_test:60<br>`settled-part` lifecycle_split_test:358, names it |
| `rise`:401 (theorem) | `lifecycle_split/accepts?` 229 | `mixed-and-rise` lifecycle_split_test:169, names it |
| `unjudged`:410 (theorem) |  | `refusals` lifecycle_split_test:109, names it |
| `selfJudged`:414 (theorem) |  | `refusals` lifecycle_split_test:109, names it |
| `reserved`:420 (theorem) |  | `part-conditions` lifecycle_split_test:213, names it |
| `rejected`:424 (theorem) | `lifecycle_split/split` 252 | `refusals` lifecycle_split_test:109<br>`history` lifecycle_split_test:254<br>`stable-work` lifecycle_split_test:288, names it |

- Example declarations cited by a test: 9 of 25.
- No row (6; abbreviations, fixtures, proof steps, and theorems no test cites): `Entry`, `Ledger`, `UniqueIds`, `Stable.trans`, `selected`, `growth`.

### `SituatedTypingChoice.lean` at mathlib4 `b719c835d2` (V-LEAN-61)

| Lean | Clojure | Checked by |
|---|---|---|
| `channel`:25 | `plan_typing_choice/adequacy` 86 |  |
| `channelValues`:27 (theorem) | `plan_typing_choice/adequacy` 86 | `product-and-restriction` plan_typing_choice_test:70, names it |
| `adequacy`:38 | `plan_typing_choice/adequacy` 86 | `product-and-restriction` plan_typing_choice_test:70, names it |
| `likelihood`:51 | `plan_typing_choice/emissions` 139 | `product-and-restriction` plan_typing_choice_test:70, names it |
| `preference`:58 | `plan_typing_choice/full-price` 154 | `kept-preference` plan_typing_choice_test:62<br>`product-and-restriction` plan_typing_choice_test:70, names it |
| `stay`:69 | `plan_typing_choice/stay` 56 |  |
| `reader`:98 | `plan_typing_choice/reader` 32 | `passing-and-adequate` plan_typing_choice_test:135, calls it |
| `settled`:108 | `plan_typing_choice/settled` 36 | `one-pattern` plan_typing_choice_test:50, calls it |
| `mass`:110 | `plan_typing_choice/mass` 79 |  |
| `model`:117 | `plan_typing_choice/model` 174 | `kept-preference` plan_typing_choice_test:62<br>`product-and-restriction` plan_typing_choice_test:70<br>`good-and-masked` plan_typing_choice_test:97, calls it |
| `trial`:120 | `plan_typing_choice/choose-two` 309 | `scores` plan_typing_choice_test:25<br>`one-pattern` plan_typing_choice_test:50<br>`good-and-masked` plan_typing_choice_test:97, calls it |
| `price`:220 (theorem) | `plan_typing_choice/full-price` 154 | `scores` plan_typing_choice_test:25, names it |
| `scores`:287 (theorem) |  | `scores` plan_typing_choice_test:25<br>`forecast-scores` plan_typing_choice_test:177, names it |
| `strict`:295 (theorem) |  | `scores` plan_typing_choice_test:25<br>`one-pattern` plan_typing_choice_test:50<br>`forecast-scores` plan_typing_choice_test:177, names it |
| `handAllowed`:310 (theorem) |  | `scores` plan_typing_choice_test:25<br>`good-and-masked` plan_typing_choice_test:97, names it |
| `exampleWins`:313 (theorem) |  | `scores` plan_typing_choice_test:25, names it |
| `Forecast.pass`:333 | `plan_typing_choice/pass` 97 | `passing-and-adequate` plan_typing_choice_test:135, calls it |
| `Forecast.passing`:337 (theorem) | `plan_typing_choice/pass` 97 | `passing-and-adequate` plan_typing_choice_test:135, names it |
| `Forecast.adequate`:344 | `plan_typing_choice/adequate` 103 | `passing-and-adequate` plan_typing_choice_test:135, calls it |
| `Forecast.adequateValue`:345 (theorem) | `plan_typing_choice/adequate` 103 | `passing-and-adequate` plan_typing_choice_test:135, names it |
| `Forecast.chance`:348 | `plan_typing_choice/chance` 109 | `passing-and-adequate` plan_typing_choice_test:135, names it |
| `Forecast.fresh`:349 (theorem) | `plan_typing_choice/chance` 109 | `passing-and-adequate` plan_typing_choice_test:135, names it |
| `Forecast.mix`:353 | `plan_typing_choice/mix` 125 | `slot-and-timing` plan_typing_choice_test:149, names it |
| `Forecast.forecast`:356 | `plan_typing_choice/forecast` 130 | `slot-and-timing` plan_typing_choice_test:149, calls it |
| `Forecast.noSlot`:371 (theorem) | `plan_typing_choice/forecast` 130 | `slot-and-timing` plan_typing_choice_test:149, names it |
| `Forecast.slot`:374 (theorem) | `plan_typing_choice/forecast` 130 | `slot-and-timing` plan_typing_choice_test:149, names it |
| `Forecast.grade`:379 | `plan_typing_choice/full-price` 154 | `forecast-ties` plan_typing_choice_test:230, names it |
| `Forecast.zeroFinish`:397 (theorem) |  | `certain-failure` plan_typing_choice_test:212, names it |
| `Forecast.tie`:402 (theorem) |  | `forecast-ties` plan_typing_choice_test:230<br>`one-row-foreign-goals` plan_typing_choice_test:244, names it |
| `Forecast.timing`:447 (theorem) | `plan_typing_choice/forecast` 130 | `slot-and-timing` plan_typing_choice_test:149, names it |
| `Forecast.model3`:464 | `plan_typing_choice/model` 174 | `kept-preference` plan_typing_choice_test:62<br>`product-and-restriction` plan_typing_choice_test:70<br>`good-and-masked` plan_typing_choice_test:97, calls it |
| `Forecast.trial3`:472 | `plan_typing_choice/choose` 304 | `certificate` plan_typing_choice_test:114<br>`forecast-scores` plan_typing_choice_test:177<br>`certain-failure` plan_typing_choice_test:212, calls it |
| `Forecast.price3`:477 (theorem) | `plan_typing_choice/full-price` 154 | `forecast-scores` plan_typing_choice_test:177, names it |
| `Forecast.atThree`:534 (theorem) |  | `slot-and-timing` plan_typing_choice_test:149, names it |
| `Forecast.outcomeThree`:554 (theorem) |  | `slot-and-timing` plan_typing_choice_test:149, names it |
| `Forecast.riskThree`:569 (theorem) |  | `forecast-scores` plan_typing_choice_test:177, names it |
| `Forecast.ambiguityThree`:595 (theorem) |  | `slot-and-timing` plan_typing_choice_test:149, names it |
| `Forecast.scores`:617 (theorem) |  | `scores` plan_typing_choice_test:25<br>`forecast-scores` plan_typing_choice_test:177, names it |
| `Forecast.strict`:627 (theorem) |  | `scores` plan_typing_choice_test:25<br>`one-pattern` plan_typing_choice_test:50<br>`forecast-scores` plan_typing_choice_test:177, names it |
| `Forecast.failComparison`:630 (theorem) | `plan_typing_choice/choose-two` 309 | `certain-failure` plan_typing_choice_test:212, names it |
| `Forecast.partTies`:639 (theorem) |  | `forecast-ties` plan_typing_choice_test:230, names it |

- No separate example section.
- No row (86; abbreviations, fixtures, proof steps, and theorems no test cites): `D`, `Bits`, `S`, `O`, `sumVerdicts`, `adequacySum`, `normalized`, `preferenceSum`, `extend`, `A`, `P`, `H`, `State`, `Out`, `M`, `Plan`, `prior`, `massSum`, `wanted`, `point`, `path`, `rollout`, `visible`, `emit`, `average`, `pred`, `predict`, `entropy`, `row`, `ambiguity`, `risk`, `flatStep`, `flatComparison`, `G`, `hand`, `add`, `Forecast.riskAt`, `Forecast.riskPair`, `Forecast.riskPoint`, `Forecast.score`, `Forecast.whole`, `Forecast.cat`, `Forecast.Id`, `Forecast.a`, `Forecast.b`, `Forecast.yieldOf`, `Forecast.eligible`, `Forecast.P`, `Forecast.M`, `Forecast.Plan`, `Forecast.hand`, `Forecast.add`, `Forecast.Q`, `Forecast.first`, `Forecast.handed`, `Forecast.S3`, `Forecast.O3`, `Forecast.rd`, `Forecast.scale`, `Forecast.finishRisk`, `Forecast.F`, `Forecast.seq3`, `Forecast.visible3`, `Forecast.atOne`, `Forecast.atTwo`, `Forecast.readThree`, `Forecast.offset`, `Forecast.G`, `Forecast.handG`, `Forecast.scored`, `Forecast.handPath`, `Forecast.atHand`, `Forecast.seen`, `Forecast.readEarly`, `Forecast.rowEarly`, `Forecast.predicted`, `Forecast.averageEarly`, `Forecast.earlyTerm`, `Forecast.firstTwo`, `Forecast.handTerm`, `Forecast.initial`, `Forecast.initialBelief`, `Forecast.trialSum`, `Forecast.typingG`, `Forecast.handScore`, `Forecast.trialStrict`. `scores` tests check the same numbers, but none cites the last three as theorems about the trial.

### `WholeClick.lean` at mathlib4 `98e898ab67` (V-LEAN-62)

| Lean | Clojure | Checked by |
|---|---|---|
| `ClickInput`:22 | `whole_click/click-input` 175 | `live-reading-boundary` whole_click_test:583, names it |
| `Failure`:27 | `whole_click/row-to-start` 57 | `errors-preserve-store` whole_click_test:507, names it |
| `Decision`:35 | `whole_click/decision-for-target` 74<br>`whole_click/kind` 101 | `ordered-failures` whole_click_test:85<br>`named-field` whole_click_test:135<br>`released-need` whole_click_test:293, calls it |
| `lookup`:41 | `whole_click/lookup` 47 | `fixture-decision` whole_click_test:54, names it |
| `decide`:44 | `whole_click/decide` 89 | `ordered-failures` whole_click_test:85<br>`live-reading-boundary` whole_click_test:583, names it |
| `ClickRecord`:63 | `whole_click/kind` 101 | `named-field` whole_click_test:135<br>`released-need` whole_click_test:293<br>`fresh-peer` whole_click_test:335, calls it |
| `complete`:69 | `whole_click/complete` 111 | `errors-preserve-store` whole_click_test:507, names it |
| `click`:77 | `whole_click/click` 129 | `named-field` whole_click_test:135<br>`fixture-clicks` whole_click_test:202<br>`three-passages-through-whole-click` whole_click_test:219, calls it |
| `store'`:79 | `whole_click/store'` 138 | `errors-preserve-store` whole_click_test:507, names it |
| `Decision.kind`:89 | `whole_click/kind` 101 | `named-field` whole_click_test:135<br>`released-need` whole_click_test:293<br>`fresh-peer` whole_click_test:335, calls it |
| `ClickRecord.kind`:94 | `whole_click/kind` 101 | `named-field` whole_click_test:135<br>`released-need` whole_click_test:293<br>`fresh-peer` whole_click_test:335, calls it |
| `exactly_one`:99 (theorem) | `whole_click/check` 143 | `others-and-verdict-independence` whole_click_test:522, names it |
| `noMission`:106 (theorem) |  | `no-mission` whole_click_test:409, names it |
| `others_untouched`:111 (theorem) | `whole_click/next-store` 124 | `others-and-verdict-independence` whole_click_test:522, names it |
| `chosen_is_layer1`:120 (theorem) | `whole_click/decision-for-target` 74 | `ordered-failures` whole_click_test:85, calls it |
| `worked`:135 (theorem) | `whole_click/check` 143 | `named-field` whole_click_test:135<br>`mixed-record-check` whole_click_test:163<br>`fixture-clicks` whole_click_test:202, calls it |

- Example declarations cited by a test: 7 of 26.
- No row (4; abbreviations, fixtures, proof steps, and theorems no test cites): `MissionId`, `Store`, `click_total`, `Case`.

### `WholeClickDelivered.lean` at mathlib4 `98e898ab67` (V-LEAN-62)

| Lean | Clojure | Checked by |
|---|---|---|
| `mark`:19 | `whole_click/mark` 15 | `saved-delivery-feed` whole_click_test:187<br>`refused-typing-failed-fill-and-partial-fill` whole_click_test:479, calls it |
| `pending`:23 | `whole_click/pending` 23 |  |
| `feed`:26 | `whole_click/feed` 29 | `saved-delivery-feed` whole_click_test:187<br>`rejects-retired-peer` whole_click_test:369<br>`set-delivery-does-not-supply-members` whole_click_test:398, calls it |
| `feed_idem`:31 (theorem) | `whole_click/feed` 29 | `saved-delivery-feed` whole_click_test:187, names it |
| `feed_keeps`:34 (theorem) | `whole_click/mark` 15 | `saved-delivery-feed` whole_click_test:187, names it |
| `feed_none`:37 (theorem) | `whole_click/feed` 29 | `saved-delivery-feed` whole_click_test:187, names it |
| `feed_only_delivered`:41 (theorem) | `whole_click/feed` 29 | `saved-delivery-feed` whole_click_test:187, names it |
| `ready`:48 | `whole_click/ready` 42 | `delivered-never-chosen` whole_click_test:383<br>`no-mission` whole_click_test:409, names it |
| `click`:49 | `whole_click/click` 129 | `named-field` whole_click_test:135<br>`fixture-clicks` whole_click_test:202<br>`three-passages-through-whole-click` whole_click_test:219, calls it |
| `store'`:50 | `whole_click/store'` 138 | `errors-preserve-store` whole_click_test:507, names it |
| `delivered_never_chosen`:84 (theorem) | `whole_click/click` 129 | `delivered-never-chosen` whole_click_test:383, names it |

- Example declarations cited by a test: 24 of 59.
- No row (2; abbreviations, fixtures, proof steps, and theorems no test cites): `candidate`, `available`.

### `WholeClickEvidence.lean` at mathlib4 `98e898ab67` (V-LEAN-62)

| Lean | Clojure | Checked by |
|---|---|---|
| `refusedTyping`:26 (theorem) |  | `refused-typing-failed-fill-and-partial-fill` whole_click_test:479, names it |
| `failedFill`:37 (theorem) |  | `refused-typing-failed-fill-and-partial-fill` whole_click_test:479, names it |
| `partialFill`:72 (theorem) |  | `refused-typing-failed-fill-and-partial-fill` whole_click_test:479, names it |
| `operatorAnswer`:84 (theorem) |  | `refused-typing-failed-fill-and-partial-fill` whole_click_test:479, names it |
| `dated`:90 (theorem) |  | `dated-and-undated` whole_click_test:465, names it |
| `undated`:95 (theorem) |  | `dated-and-undated` whole_click_test:465, names it |

- Example declarations cited by a test: 5 of 16.
- No row (1; abbreviations, fixtures, proof steps, and theorems no test cites): `sameFeed`.

### `WholeClickTotal.lean` at mathlib4 `98e898ab67` (V-LEAN-62)

Its theorems say that a click never ends in an error on consistent input. No test cites one, and no function is written from it.

- Example declarations cited by a test: 2 of 7.
- No row (18; abbreviations, fixtures, proof steps, and theorems no test cites): `chosenField`, `selected_lookup`, `lookup_facts`, `failure_kind`, `no_missingTarget`, `no_emptySet`, `no_missingPin`, `Consistent`, `feed_kept`, `resume_id`, `no_error`, `apply_id`, `consistent_kept`, `Record`, `Record.original`, `decode`, `click`, `agrees`.

### `WholeClickUnnamed.lean` at mathlib4 `cb59f7e0d0` (V-LEAN-59)

| Lean | Clojure | Checked by |
|---|---|---|
| `entry`:21 | `mission_menu/entry` 89 | `unnamed-dispositions` mission_menu_test:70<br>`unnamed-need` mission_menu_test:85, names it |
| `dispose`:25 | `mission_menu/dispose` 101 | `published-controls` mission_menu_test:47<br>`unnamed-dispositions` mission_menu_test:70, names it |
| `menu`:28 | `mission_menu/menu` 463 | `unnamed-prior` mission_classes_test:305, names it |
| `unnamedCandidate`:34 (theorem) |  | `unnamed-dispositions` mission_menu_test:70, names it |
| `prior`:39 (theorem) | `mission_run_record/beliefs` 154 | `unnamed-prior` mission_classes_test:305, names it |
| `priority`:55 | `mission_classes/eligible-classes` 168 | `priority-and-ordinary` mission_classes_test:329, names it |
| `habit`:57 | `mission_classes/weights` 179 | `mixed-record-check` whole_click_test:163, names it |
| `ordinary`:60 (theorem) |  | `priority-and-ordinary` mission_classes_test:329<br>`named-field` mission_classes_test:394, names it |
| `unnamed_scores_lower`:68 (theorem) |  | `priority-and-ordinary` mission_classes_test:329, names it |
| `namedWins`:87 (theorem) | `mission_classes/choose` 226 | `priority-and-ordinary` mission_classes_test:329, names it |
| `unnamedWins`:93 (theorem) | `mission_classes/choose` 226 | `priority-and-ordinary` mission_classes_test:329, names it |
| `named`:128 | `mission_classes/separate-mixed` 92 | `shared-key` mission_classes_test:360, names it |
| `sameTarget`:130 (theorem) |  | `shared-key` mission_classes_test:360, names it |
| `weights`:137 | `mission_classes/weights` 179 | `shared-key` mission_classes_test:360, names it |
| `outcome`:138 | `mission_classes/choose` 226 |  |
| `noUnnamed`:143 (theorem) | `mission_classes/choose` 226 | `priority-and-ordinary` mission_classes_test:329, names it |
| `comparison`:164 | `mission_classes/eligible-classes` 168 | `shared-key` mission_classes_test:360<br>`mixed-record-check` whole_click_test:163, names it |
| `explain`:191 | `mission_expanded_record/explain` 154 | `mixed-record-check` whole_click_test:163, names it |
| `run`:224 | `mission_run_record/run` 196 | `fixture-decision` whole_click_test:54, names it |
| `lookup`:233 | `whole_click/lookup` 47 | `unnamed-prior` mission_classes_test:305<br>`fixture-decision` whole_click_test:54, names it |
| `decide`:249 | `whole_click/decide` 89 | `fixture-decision` whole_click_test:54<br>`ordered-failures` whole_click_test:85<br>`fixture-click3` whole_click_test:244, calls it |
| `click`:260 | `whole_click/click` 129 | `named-field` mission_classes_test:394<br>`fixture-clicks` whole_click_test:202<br>`three-passages-through-whole-click` whole_click_test:219, calls it |
| `store'`:261 | `whole_click/store'` 138 | `errors-preserve-store` whole_click_test:507, names it |
| `firstAction`:266 (theorem) |  | `fixture-click3` whole_click_test:244, names it |
| `named_field`:271 (theorem) |  | `named-field` mission_classes_test:394<br>`named-field` whole_click_test:135, names it |

- Example declarations cited by a test: 17 of 46.
- No row (6; abbreviations, fixtures, proof steps, and theorems no test cites): `sameScore`, `namedOnly`, `reach`, `y`, `alternative`, `hand`.
