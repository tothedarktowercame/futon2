;; The War Machine reconstruction as one form.  Written 2026-12-12 by claude-15 at Joe's
;; request, after the model of ~/notes/claude-5/incubator-defproject.clj: the plan as a
;; structure an agent can read in one screen, beside the supplement page
;; (wip/wm-lean-supplement.html), whose plan table had become a running log.
;;
;; This is data, read with clojure.edn or bb; nothing evaluates it.
;; Rules for editing it:
;;   - a value is a keyword, a number, a sha, a path or ONE sentence.  History goes in
;;     the record (holes/excursions/E-final-plop-before-next-click.md), never here.
;;   - :status is one of :met :open :not-traced.  :not-traced means nobody has checked
;;     it against the code since the item was written; it is not a polite :open.
;;   - every entry that claims :met names :evidence (a sha or a test).
;; What claude-15 checked and did not check is at the end, under :provenance.

(defproject war-machine-reconstruction
  "Left alone, a click chooses a want of a mission, has it built and checked, records
what happened, and the next click's choice is different because of it; the run record
shows that each step did what its Lean statement says."

  :rule {:specification :lean            ; changed only with a reference to the literature
         :code          :clojure-aligned-to-lean
         :run-time      :checked-against-lean
         :unbacked-code :removed-from-the-click-path}

  ;; --- 0a. The build list (Joe 2026-12-29: "figure out what that short list is of
  ;; implementation details ... so we can sort them out one by one"; "start finishing up
  ;; those exploratory missions so that we can get the system actually locked in").
  ;; Kept by claude-67.  The Lean plan in :now below is closed; this is what the machine
  ;; must do to work a hole of a live mission file without Joe.  Missions:
  ;; futon0/holes/missions/M-mission-apparatus.md (A1..A9), M-mission-bookkeeping.md (B1..B4).
  :build-list
  {:updated "2026-12-29T02:07Z"
   :decided-by-joe ["2026-12-29: set the numeric starting values provisionally and run; fix it if it returns to him too often"
                    "2026-12-29: apparatus holes are not deferred to later missions; every future mission needs them, they are part of the specification. Only old missions (A5) may be deferred"]
   :items
   [{:id 1 :is "read a mission's holes from its file" :status :done :at "futon2 6897bc2fd lifecycle_hole_table.clj" :live "2 of 375 mission files"}
    {:id 2 :is "which moves are allowed on each hole" :status :in-review :at "futon2 branch p4-hole-actions 621fd9cc0; agrees with mathlib4 1465e598ff"}
    {:id 3 :is "compute attempt or return from settings" :status :in-review :at "futon2 branch p3-provisional-step becdd61f7; attempt 0.68 on B2" :note "one provisional settings def"}
    {:id 4 :is "choose which hole when several are open" :status :designed-not-built
     :joe "2026-12-29 ~02:05Z: it is not a matter of describing holes in the abstract; it has to be hooked up with the active inference methodology, which means G over cascades also for action selection and enaction"
     :design "claude-67 2026-12-29 02:07Z, replacing the 02:03Z design, whose tie rule (the hole most others need) was a hand rule outside the model. Each move on a hole is a unit of the plan level, a DoubleSquare (mathlib4 AIF/Construction.lean:140): IF = the hole's Needs and its present state, THEN = the hole typed or filled, BECAUSE and HOWEVER = from the pattern fitted to the hole's region. The situation is the set of facts 'hole h is typed', 'hole h is filled'. The plan level builds a cascade of these squares with the moves addSquare, addJoining, handOver (AIF/CascadeBuild.lean:137) and G is computed over cascades; what is handed down is a habit over the units whose IF holds at the start (WarMachine/CascadeBuildSituatedHabit.lean:77). The action level enacts one unit (attempt or return, item 3) and passes up its last state estimate; the plan level reads that as evidence about which facts now hold. Which hole goes first is then a consequence: a cascade that fills A4 must contain the square that fills A1."
     :ruled-since {:at "2026-12-29T10:05Z..10:12Z" :by "Joe" :what "reading B: a hole is assigned to an as yet unrealised THEN, the other elements matched in the existing context (HoleSquareFit.lean); Needs is relationships between holes (LifecycleHoleContext.lean). Rows B1, B8a-c and B3a may be cut, rewritten against those files; the design text of this item (Needs as IF) is superseded"}
     :not-ruled-superseded "Joe 2026-12-29 (earlier the same day): the reading of Needs as IF and THEN, with HOWEVER from elsewhere, is not his commitment; he will review it before it is firmed up. Rows B1, B8a-c and B3a are not to be dispatched until then. Two readings are on wip/aif-three-layers.html"
     :needs-first ["a Needs line per hole (apparatus mission has them, futon0 42b84e1b)" "a function from the hole table to the squares" "a preference over the situation facts (holes filled)" "the plan-level engine, item 9"]
     :not-checked "that the lifecycle hole records meet every field the situated run requires; the hole table gives IF and THEN, the other two corners need fitted patterns (items 10-12)"}
    {:id 5 :is "carry out the move: work to a seat and a check by a different seat, or a question to Joe" :status :absent}
    {:id 6 :is "write the result back: hole marked filled in the file; counts updated" :status :absent}
    {:id 7 :is "type an untyped hole (write its statement)" :status :designed-not-built :hole "A4 typed, futon0 9eb42f03"}
    {:id 8 :is "one entry point running these as named phases under the debugger" :status :absent :note "debugger.clj is wired only to the old full-loop runner"}
    {:id 9 :is "levels above one hole (plan, mission)" :status :lean-done-clojure-in-progress :who "claude-71, Axolotl"}
    {:id 10 :is "the mission's pattern record: where it is stored, and the quote check run on a mission section" :status :open :hole "A1 typed, A2"}
    {:id 11 :is "who judges a pattern fit" :status :open :hole "A3"}
    {:id 12 :is "no pattern fits: record the gap, write a new pattern from the data" :status :open :hole "A6"}
    {:id 13 :is "holding zone: no mission starts before its benefit reading" :status :open :hole "A7"}
    {:id 14 :is "the benefit probe after delivery" :status :open :hole "A8" :note "Joe 2026-12-28 made probing a separate mission (M-benefit-probing); what each mission must itself record is to be settled"}
    {:id 15 :is "advance a mission's phase: check exit conditions, write the exit line" :status :designed-not-built :hole "A9 typed, futon0 3e692a0f"}]
   :lean-gaps
   {:updated "2026-12-29T03:42Z"
    :sized {:at "2026-12-29T03:42Z" :units-total 41 :units-done 41
            :verification {:status :done :seat "codex-43" :job "invoke-1798542639526-80111-18a0d2da" :packet "~/storage/c67/packets/V-LEAN-1.md" :at "2026-12-29T11:17Z" :report "~/storage/codex-43/V-LEAN-1/REPORT.md"
                           :result "36 passed, 0 failed, 0 timed out at mathlib4 23add7220e; built in import order, every import among the 36 resolved to a freshly built .olean; no warnings; no sorry, axiom declaration, native_decide, admit or unsafe; 401 theorems queried: 14 with no axioms, 387 with only propext, Classical.choice, Quot.sound; HEAD unchanged, scratch deleted"
                           :limit "the 215 DarkTower modules outside the 36 were linked from the existing cache, not rebuilt; claude-67 read the report, did not re-run"}
            :verification-2 {:status :done :seat "codex-43" :job "invoke-1798549945520-80126-91fa453c" :packet "~/storage/c67/packets/V-LEAN-2.md" :at "2026-12-29T13:15Z" :report "~/storage/codex-43/V-LEAN-2/REPORT.md"
                             :result "9 passed, 0 failed at mathlib4 8a0714a05c: LifecycleHoleCandidates, LifecycleHoleAttemptModel, LifecycleHoleChoice, LifecycleHoleDispatch, LifecycleHoleEnaction, LifecyclePlanBoundary, LifecyclePlanAscent, OperatorReturn, LifecycleHoleNovelty; every import among the nine resolved to a fresh .olean; no other importers among the earlier 36; 135 theorems queried, standard axioms only; no warnings or forbidden tokens; scratch deleted"
                             :limit "118 unchanged dependencies linked from the cache; OperatorReturnHole.lean (G12 unit 2) is later than this pass; claude-67 read the report, did not re-run"}
            :verification-3 {:status :done :seat "codex-43" :job "invoke-1798550335260-80135-88306f91" :packet "~/storage/c67/packets/V-LEAN-3.md" :report "~/storage/codex-43/V-LEAN-3/REPORT.md"
                             :result "OperatorReturnHole.lean passed at mathlib4 a0cc2757e5 against four freshly rebuilt dependencies; 17 theorems queried, standard axioms only; no warnings or forbidden tokens"
                             :limit "claude-67 read the report, did not re-run"}
            :verification-4 {:status :done :seat "codex-43" :job "invoke-1798576807733-80696-8358935b" :packet "~/storage/c67/packets/V-LEAN-4.md" :at "2026-12-29T20:45Z" :report "~/storage/codex-43/V-LEAN-4/REPORT.md"
                             :covers "rows G13, G14, G15 (units 1 to 9), G16: the 16 new files, the comment-only edit to LifecycleHoleContext, and 14 earlier dependents"
                             :result "31 files passed, 0 failed at mathlib4 5fee39a9da, sequential, against fresh dependencies (36 internal import edges fresh, 124 others linked from cache); 382 theorems queried, standard axioms only; no warnings; one forbidden-token hit, the word admit in a prose comment at SituatedFixedBuildHabit.lean:6"
                             :not-covered "G15 unit 10 (soft finish messages, P-G15-10), dispatched after this run"
                             :limit "claude-67 read the report, did not re-run"}
            :settling-2026-12-29 {:joe "let's try to settle any oyhrr outstanding Lean design questiond first. I am not sure about what goes up from the plan layer, that may also have an AIF backed good reading to it. Joining all layers as a record might be straightforward enough, we were using compilation-history before." :at "2026-12-29T13:03Z"
              :items [{:item "what goes up from the plan layer" :settled-by "book pp. 148-149: the lower level's inference about the state the handed-down prior D was over is what is propagated back up; here that is the plan run's first state, so Stopped.estimate; mission status read from the start component (the file's state), last-state finish is a forecast" :action {:packet "~/storage/c67/packets/P-G9-6.md" :seat "codex-33" :job "invoke-1798549501170-80122-5367fc5f" :status :done :sha "3c2e53aed8"
                                :files ["DarkTower/WarMachine/LifecyclePlanAscent.lean (new)" "DarkTower/WarMachine/LifecyclePlanBoundary.lean (ReportsUp renamed ForecastsReport)"]
                                :read-by "claude-67 (statements read, proofs not): Ascends = the message up is Stopped.estimate; StatusFromStart = the report sums the estimate's mass by the report of each state's START; status/certain: when the run starts from the chosen mission's context and the estimate is normalised, the status is the report of the file's state with mass 1, whatever the finish belief; on the actual stop-zero handoff run: before the write the forecast gives delivered 1 while the status gives delivered 0 (disagreement); after A1 is filled the next run's status gives delivered 1 (after, next); importers LifecycleHoleEnaction and OperatorReturn gated by the author, no edits needed"
                                :not-shown "the estimate's finish and build components are not used as further evidence; the run's reading of the file into its start is supplied; no live file update; OperatorReturn.Resolved is tied to this status by a comment only; not re-run by claude-67"}}
                      {:item "three layers joined by a record, not one run type" :settled-by "Joe: a record might be straightforward enough, as with compilation history (AIF/OperationalEvidence.lean: Compilation inside Click)" :action "none; ThreeLevelSelectedRun.SelectedRun stands"}
                      {:item "operator-resolver hole still a candidate" :settled-by "Joe's operator-return ruling: the operator is not a step of ordinary work" :action {:packet "~/storage/c67/packets/P-G6-7.md" :seat "codex-41" :job "invoke-1798549501971-80123-9f73264e" :status :done :sha "9908ac409c"
                                :read-by "claude-67 (diff read): Workable now also requires an agent resolver with a nonempty seat; reserved_unworkable; reserved_mismatch (positive handed habit on such a hole is a HandedMismatch); dispatchable (every non-return candidate has an OK dispatch whenever a seat other than its resolver exists); only Candidates and Dispatch changed; author gated all five files that import Candidates"
                                :not-shown "what happens to an in-scope operator-resolver hole (asked Joe 2026-12-29 13:06Z); not re-run by claude-67"}}
                      {:item "no example where learning alone decides" :settled-by "Joe 10:32Z named learning as a benefit in its own right; count law is the one layer 3 already learns by" :action {:packet "~/storage/c67/packets/P-G6-8.md" :seat "codex-20" :job "invoke-1798549502928-80124-3bf4d92b" :status :done :sha "8a0714a05c" :file "DarkTower/WarMachine/LifecycleHoleNovelty.lean"
                                :read-by "claude-67 (statements read, proofs not): a one-step trial built from likelihood counts (Concentrations), so novelty is the count law's; two holes with the same predicted outcomes, risk, ambiguity and habit (same); the hole with counts scaled by 2 against 10 has strictly larger novelty and strictly lower G (learning) and SelectsFrom picks it at every positive precision (chosen); equal scales tie; a different forecast for the less-observed hole reverses the selection (reversed); one passing observation on it lowers its expected novelty from 11/60 to 11/62 (learned)"
                                :not-shown "a standalone count-built example labelled A4/A9, not built from Candidates or AttemptModel; counts supplied; the return has a noisy forecast because counts are positive; update is one fully attributed observation, not the stopped-run learning; layer 1 uses the cascade Beta law and has no such example; not re-run by claude-67"}}
                      {:item "the return never wins on score" :settled-by "Joe 01:43Z: provisional values in one place, tune after runs" :action "none in Lean"}
                      {:item "a final finish with no following start is not valued (G4)" :settled-by "reading: the plan preference values next starts; the last finish becomes a fact in the file and is valued one layer up, through the mission's benefit and the delivered report" :action "none; follows from P-G9-6"}
                      {:item "plan-layer writes to the mission file: action or model update" :settled-by "reading from the book, Box 7.3 p. 147: expanding or pruning model structure is model comparison (structure learning), not action; adding a square or typing a hole changes the plan layer's own model" :action "none in Lean; reading only, not ruled"}
                      {:item "pace: must an action run do work before the next plan turn" :settled-by "book pp. 147-148: one lower trajectory per higher step; SituatedPace states n plan turns and n+1 action runs; no minimum-work rule" :action "none unless Joe wants a minimum"}
                      {:item "max-mass or sampled selection" :settled-by "book p. 113 (selecting the policy with the lowest expected free energy); Lean SelectsFrom is max mass with ties admitted" :action "none"}
                      {:item "statement text to wanted facts (wantOf)" :settled-by "Joe 2026-12-28: pattern fitting is a Clojure implementation matter; Lean keeps it a parameter" :action "Clojure side"}
                      {:item "apparatus Needs lines and A4's self-judged statement" :settled-by "procedure: a seat other than the author judges (author is not reviewer); not a Lean question" :action "apparatus mission work, not dispatched here"}
                      {:item "should supplying another mission's need raise the supplier's score" :settled-by "not needed for the existing form: the linked benefit's reading already enters the supplier's score; valuing what is unblocked downstream would need a longer horizon at layer 1" :action "none; recorded"}]}
            :open-after-39 ["G8: selection trial and handoff trial bound by a record, not one run in one type" "last plan state (LifecyclePlanBoundary) vs Stopped.estimate (ThreeLevel files): which goes up" "operator-resolver row is still in Candidates" "provisional preference: the return never wins on score" "no example where novelty alone decides (layer 1, layer 3)" "apparatus Needs lines are claude-67's reading, unjudged" "statement text to wanted facts (wantOf) supplied by hand everywhere" "plan-layer writes to the mission file: action or model update, not settled by the book"] :conflicts-with-literature 0
            :checked-by "claude-67: opened ten cited Lean lines across the three reports; found four book quotations in the local PDF text"}
    :reopened {:at "2026-12-29T03:22Z"
               :joe "it does seem that we have to reopen the lean layer now ... the first thing to do is see which of them is actually easy and maybe just do the easy ones if we can and anything else make sure that ... it's not contradicting the active inference literature ... all three layers are meant to have the same G over cascade reading so if that's something that needs to be further firmed up in any one of the layers we should be able to refer to the other ones ... those ones in some cases maybe can be dealt with by examples"
               :method ["class each gap EASY, EXAMPLE or DESIGN" "do EASY first" "check each against the literature (Parr 2022)" "order the rest by general importance" "where one layer lacks something, reuse the layer that has it"]
               :discoveries [{:id "D-GAP-A" :gaps "G1 G2 G6 G8" :seat "codex-20" :job "invoke-1798514667671-79980-252678b4"}
                             {:id "D-GAP-B" :gaps "G3 G4 G5 G9" :seat "codex-55" :job "invoke-1798514668594-79982-3da1b12b"}
                             {:id "D-GAP-C" :gaps "G7 G10" :seat "codex-41" :job "invoke-1798514669588-79983-22118528"}
                             {:id "D-GAP-LIT" :gaps "G1 to G10" :seat "codex-43" :job "invoke-1798514671597-79985-d9a81980"}]
               :park "park-725b7e7e-c4e2-4ae3-9b40-0b9dbc98f7ca"}
    :joe "2026-12-29: with the amount of gaps that we have even in the lean phase, we're certainly not ready to start developing an aligned closure build because there's nothing for it to align to."
    :hold-lifted {:by "Joe" :at "2026-12-29T13:34Z" :how "voice, to claude-67: brief claude-75 (a new Opus agent) on the current situation and tell them to run the Clojure build; claude-71 has restarted the Axolotl work; not more than about six cores for the build, so sequentially rather than in parallel"
                  :coordinator "claude-75" :brief "~/storage/c67/packets/BRIEF-claude-75-clojure-build.md" :job "invoke-1798551374802-80160-870fcdee"
                  :limits "one build packet in flight at a time; a packet's own test namespaces only"
                  :sketch-rows-superseded ["B1 (hole as square: reading B, not Needs to IF)" "A3b (a layer-3 return goes up to the plan layer; only layer 1 returns to Joe, coded)" "A3a B8b (worker = Resolver; judge from the layer above, not the fitter)" "B5 D2 (first-state estimate goes up; status from the file)" "A5b (LifecycleWriteBack, FillByDispatch)" "D3 (LifecycleExitStep, statements from VERIFY on)"]}
    :hold "LIFTED 2026-12-29T13:34Z, see :hold-lifted. Was: No new Clojure build packets are cut or dispatched. Work already built (P1 P4 P3 merged; A1 A2 on branches) stays; its reviews may finish. The Lean plan was closed at E2; Joe reopened it 2026-12-29T03:22Z for the rows below."
    :source "~/storage/c67/wm-cell-ledger.md (surveys CELL-L1 L2 L3) and ~/storage/codex-64/D-LEAN-FINAL/REPORT.md"
    :rows
    [{:id "G1" :layer "1" :gap "The Lean upper action names the hole the next click works on, and its preference does not depend on the mission or the benefit (LifecycleUpper.lean:96-104,172-173). Nothing in Lean selects a mission by its benefit reading."
      :class "DESIGN" :units 4 :status :done :order 8 :literature "CONSISTENT (Parr 2022 p.151 context-sensitive priors; no benefit scale or mission rule in the book)" :reuse "layer 3: LifecycleCountSliceStart.lean:164,225 score to posterior; SituatedReturnDominance.lean:79; existing SelectionR1.lean:69-97 has the benefit changing the predicted ending" :design-choice "does a benefit change the predicted ending (as SelectionR1 does) or the value of delivery; winner by minimum G or by posterior action mass" :report "~/storage/codex-20/D-GAP-A/REPORT.md"
      :basis {:ending "benefit changes the predicted ending, as SelectionR1.lean (Joe 2026-11-25: if I'm going to select something, it will be because it could make these sentences true)"
              :rule "same choice rule as layers 2 and 3 (Joe 2026-12-29: all three layers are meant to have the same G over cascade reading)"
              :confirmed {:by "Joe" :at "2026-12-29T10:32Z" :words "your answers about G1 are good, and note that it reprises the same overall logic we have been talking about within missions, now accross missions. so, the benefit might be that a need is satisfied, which unblocks something that couldn't be done otherwise, or, the benefit might be for its own right in terms of EFE or learning something. so the mission selection can be strategic in the same way that work within a mission can be."}
              :for-units-3-4 "two kinds of benefit to exhibit: (a) a benefit that is another mission's need (delivering it ends that mission's wait, as filling a hole ends a hole's wait); (b) a benefit in its own right, through the preference (risk) or through learning (novelty). Reuse the Waiting/Owed/progress forms of LifecycleHoleContext at mission grain; do not invent a second dependency notion"}
      :unit-1 {:status :done :sha "c7a25c7972" :file "DarkTower/WarMachine/SelectionBenefitScore.lean" :by "codex-20" :job "invoke-1798539863202-80065-f3933870"
               :read-by "claude-67 (statements read, proofs not): benefitCandidate/benefitScore = initialR1 q and observedClassR1 through cascadeGrainG; mass one; predicted ending q on the pick's class and 1-q on unrelated; a pick that cannot begin is notYetEvaluated for every q; on the ready one-step pick score = riskTwo q (11/23) (1/23) - 1/4; q=1 equals selectionG (unlinked); B17 q=1/7 gives a finite score; q=1 scores strictly below q=0; only risk differs, ambiguity 0, novelty 1/4"
               :not-shown "one pick, one linked benefit, horizon one; reading supplied; no choice between missions; riskTwo is not monotone in q, so the order between two intermediate readings is not given by the q=1/q=0 result; not re-run by claude-67"}
      :unit-2 {:status :done :sha "34885b4f39" :file "DarkTower/WarMachine/SelectionMissionScore.lean" :by "codex-20" :job "invoke-1798540302496-80067-eb35c89f"
               :read-by "claude-67 (statements read, proofs not): missionScore reads belowMass only for the benefit the link names (localReading); no link = q 1 = selectionG at every horizon and preference (canonical, noLink); two ready missions: B17 reading q=1/7 scores riskTwo(1/7) - 1/4, example reading q=11/12 scores riskTwo(11/12) - 1/4 and is strictly lower (better); minimum: with weights 11/23 and 1/23 the risk is strictly smallest at q = 11/12; swapping links swaps scores; a missing reading gives none, not a default"
               :not-shown "readings prepared (B17's availability marginal plus one example value chosen at the minimum); horizon one; no mission chosen; q = 1 scores worse than q = 11/12, so 'more likely missing is better' holds only up to 11/12 on this preference; not re-run by claude-67"}
      :unit-3 {:status :done :sha "e2f02c6742" :file "DarkTower/WarMachine/SelectionMissionChoice.lean" :by "codex-20" :job "invoke-1798540665363-80074-feb018ae"
               :read-by "claude-67 (statements read, proofs not): a one-step task Trial with missions as actions whose G equals the mission score (exactG) and F = 0 (freeZero); taskMass: the Trial's action mass equals the posterior from the shared extendedPolicyPosterior; ranking: lower score has strictly more mass at every positive precision; selected: SelectsFrom picks the q=11/12 mission; swapMass; tie and tied (equal mass, SelectsFrom admits either); missingWeight and refusedWeight (no weight, no default); zeroHabit and excluded"
               :not-shown "my packet wrote the weight as exp(-precision*(F+G)); the shared rule is -F - precision*G; the seat's standalone `weight`/`scaled` follow my wording and differ from the shared rule when F differs between missions; the Trial-based statements (taskMass, selected, tied) use the shared rule and are the ones to align to; F is 0 here; novelty-only pair not done (needs variable pattern counts in the candidate); readings and habit supplied; horizon one; not re-run by claude-67"}
      :unit-4 {:status :done :sha "61249bd180" :file "DarkTower/WarMachine/SelectionMissionNeeds.lean" :by "codex-33" :job "invoke-1798540666128-80075-ea0300d4"
               :read-by "claude-67 (statements read, proofs not): MissionRow (id, linked benefit, needed benefits, delivered, in scope) mirrors the hole-level forms; Available = stated or delivered by a delivered mission; WaitingOn, MissionWaiting, MissionOwed, Selectable (in scope, undelivered, not waiting); delivering clears every wait and debt on that benefit; progress under Ranked + Covered + NoAsideNeed; example A delivers x, B needs x, C independent: A and C selectable, B waits on x owed by A, B selectable after A delivered; mutual need: both wait, no rank; uncovered: a need with no supplier leaves nothing selectable though rank and scope hold"
               :not-shown "no score changed; whether an owed benefit raises the supplier's score is not ruled; dependencies and availability supplied, not read from a store; no mission chosen; a need with no supplying mission is a stuck mission (candidate trigger for writing a new mission, not modelled); not re-run by claude-67"}}
     {:id "G2" :layer "1" :gap "Squares 7 and 9 have only the general rule; no declaration at this layer."
      :class "EASY" :units 1 :order 1 :literature "NOT FOUND (model design is left to the designer, p.116)" :reuse "layer 3: LifecycleCountSliceStart.lean:43,46,185; layer 2: SituatedFixtureSettlesUpper.lean:90" :report "~/storage/codex-20/D-GAP-A/REPORT.md"
      :status :done
      :unit-1 {:status :done :sha "7bd60f225b" :file "DarkTower/WarMachine/TaskTurnReadouts.lean" :by "codex-20" :read-by "claude-67: one file, 116 lines; taskBelief taskF taskPosterior taskSettled; taskTurn by Iff.rfl; the singleton upper run's recorded step matches the four readouts and is settled" :not-shown "the fixture has one policy, so nothing here ranks two missions (that is G1); the numeric value of F is not computed; no turn is shown to exist for arbitrary inputs"}}
     {:id "G3" :layer "2" :gap "The mapping from a mission's hole records to the particulars the build state is made of is not specified."
      :class "DESIGN" :units 3 :status :done :order 7 :literature "CONSISTENT (structure learning compares proposed mappings, p.145; cannot pick the particulars)" :reuse "LifecycleUpper.lean:321 CandidatesAreLive; LifecycleCountSlice.lean:131 handedPrior" :design-choice "which facts about each hole persist as particulars, and whether a set-aside hole contributes any" :report "~/storage/codex-55/D-GAP-B/REPORT.md"
      :ruling {:by "Joe" :at "2026-12-29T10:12Z" :offered "context = what the mission file states (cited) + THEN of each filled hole; typed unfilled, untyped and set-aside holes add nothing"
               :words "as I understood it, Needs is to do with relationships between holes, which could be added to what you said about G3. so an unfilled hole could supply a need, rather than nothing, in case some other hole depends on what it would build. otherwise, your reading seems accurate"
               :open "whether a set-aside hole's want counts as owed (the aside parameter of Owed); which corner a needed fact lands in"
               :ruled-2 {:by "Joe" :at "2026-12-29T14:32Z" :words "a hole that needs a set-aside hole waits seems sensible to me so let's make that decision and record it." :lean "LifecycleHoleContext.waits_while_aside, doc comment changed from provisional to ruled (comment-only commit; not re-gated)" :for-clojure "K1: implement as the Lean has it; the word provisional is no longer wanted"}}
      :unit-1 {:status :done :sha "4a8ebe61bb" :file "DarkTower/WarMachine/LifecycleHoleContext.lean" :by "codex-33" :job "invoke-1798539271271-80051-a478ae57"
               :read-by "claude-67: one file, 150 lines, read in full; contextOf = stated facts + wants of in-scope filled rows; Names/WaitingOn/Waiting read needs as depends-on only; Owed = a wanted fact of a typed eligible row that another row waits on and that is not held; available (not waiting => needed wants are held); refusal (a HoleFit using an owed fact as any of the three input corners is refused, owing hole named); moved (filling moves the want into the context and ends the wait); example on the real rows: A9 waits on typed A1, ready once A1 filled; A5 and an unneeded row owe nothing"
               :not-shown "wantOf and stated supplied; citations unchecked; no corner fixed for a needed fact; whether set-aside rows can be owed is a parameter (aside), with waits_while_aside as the provisional consequence; waiting does not imply owed when a cited passage already holds the fact; no acyclicity, order or progress; Belief unread; not re-run by claude-67"}
      :unit-2 {:status :done :sha "a83824818e" :file "DarkTower/WarMachine/LifecycleHoleContextTable.lean" :by "codex-33" :job "invoke-1798539569463-80056-9bac064b" :note "sized units 2 and 3 merged"
               :read-by "claude-67: one file, 133 lines, read in full; Ranked (a rank strictly smaller on every named need), NoAsideNeed, progress (under both, if an in-scope row is unfilled some in-scope unfilled row is not waiting); cycle_refused and cycle_ok: two rows naming each other pass TableOK, both wait, no rank exists; nine apparatus rows at pin b995a10f with TableOK, rank and NoAsideNeed proved; at the start exactly A1 is not waiting among in-scope rows; after A1 is filled A1 A2 A4 A9 are not waiting, A3 waits on A2, A6 on A2 and A3, A7 on A9"
               :not-shown "Needs lines are claude-67's reading, not judged by Joe; a non-waiting untyped row is ready to be typed, not filled; no typing order; progress gives a free row, not a successful fill or completion; whether waiting blocks typing as well as filling is not decided (the mission's worked example allows typing proposals while waiting); wantOf and stated supplied; no corner fixed; set-aside debt open, does not arise here; not re-run by claude-67"}}
     {:id "G4" :layer "2" :gap "Squares 4 7 8 9 have only the general rule; the one example sets every preference to 1 and novelty to 0. The predicted finish is a supplied parameter (CascadeBuildSituatedState.lean:50)."
      :class "EXAMPLE" :units 6 :status :done :order 4 :literature "CONSISTENT (uniform preference = no pragmatic value p.138; zero novelty = fixed parameters p.118,144)" :reuse "layer 3: Construction.lean:442,635,646 generated units; PolicyRollout.lean:38-94; LifecycleCountSlice.lean:117,142 preferences through counts" :report "~/storage/codex-55/D-GAP-B/REPORT.md"
      :unit-1 {:status :done :sha "c1af8e8968" :file "DarkTower/AIF/CascadeBuildGeneratedEnd.lean" :by "codex-33" :read-by "claude-67: one file, 100 lines; mixEnd row laws proved; GeneratedEnd; empty-cascade instance with every start predicting itself" :not-shown "existence only: the instance has no square and one no-op policy, so no two builds are compared"}
      :unit-2 {:status :done :sha "166b440b31" :file "DarkTower/AIF/CascadeBuildGeneratedEndCompare.lean" :by "codex-33" :read-by "claude-67: one file, 150 lines; generatedWeights = generatedUnitHabit over the uniform habit, normalized, with nonneg, row sum and support proved, so habitEnd needs no supplied weights; CertainSquare example: from the empty start the empty build predicts the start with mass 1, the build holding one certain square predicts 1/2 on the start and 1/2 on the square's yield; the two predictions differ" :not-shown "the base habit is uniform (no-op and firing get equal weight); one square, one step, two policies; no preference, F, G or posterior yet (units 3 to 5)"}
      :unit-3 {:status :done :sha "fd316a54e4" :file "DarkTower/AIF/CascadeBuildPlanPreference.lean" :by "codex-33" :read-by "claude-67: one file, 106 lines, no existing file edited; planPreferenceWith (two weights as parameters), PlanPreference (example weights 2 and 1, marked as such), normalizePlan, canonicalPlan with row sum one proved; WantedFact example: 1/576 with the wanted fact in the visible start, 1/1152 without; changing only the finish leaves the preference unchanged" :not-shown "weights are example values, not mission values; the preference is not wired into any run; it sees the visible start only, so a final finish with no following start does not affect it"}
      :unit-4 {:status :done :sha "f801d2cd69" :file "DarkTower/WarMachine/SituatedPlanScores.lean" :by "codex-33" :read-by "claude-67: one file, 140 lines; PlanScores = five projections of the general rules (belief, F, G, posterior, settled), no new equation; on the point-message example: belief 10/13 on the named finish and 1/13 elsewhere for every policy; F = -log(13/40) for every policy; G equals one risk-plus-ambiguity term with zero novelty and is finite; posterior is the G-only softmax; settled exactly when the temperature is 1" :not-shown "G values and individual posterior probabilities are equations, not numbers; the example uses the constant preference; sameStart proves that at horizon one every policy predicts the same next start, so this example cannot rank two builds whatever the preference: part (d) is open and needs a horizon of two or more"}
      :unit-5 {:status :done
               :part-a {:status :done :sha "f4e76cd302" :file "DarkTower/WarMachine/SituatedPlanSeparation.lean" :by "codex-33" :read-by "claude-67: one file, 150 lines; two-step trial using canonicalPlan and the finish prediction computed from the build (habitEnd); two allowable supported policies, pi = add the square then hand over, rho = hand over twice; same evidence and same first belief; predicted mass on starts holding the wanted fact at step 2 is 1/2 under pi and 0 under rho" :not-shown "prediction only: no F, G, posterior or chosen move; one square; uniform base habit; readers that always report fits"}
               :part-b {:status :done :sha "cb1be9424d" :file "DarkTower/WarMachine/SituatedPlanChoice.lean" :by "codex-33"
                        :read-by "claude-67: one file, 150 lines; on the separation trial F = 0 for every policy, ambiguity 0, novelty 0, step-one risk equal; G pi < G rho (ranking) and posterior pi > posterior rho at every positive policy precision; G rho - G pi = log 2 + (1/2) log(b/a) per the report (a = preference on empty-start outcomes, b on the wanted-start outcome); `constant` proves the same order under preference 1"
                        :not-shown "the order holds under the constant preference too, so the preference only widens it here (log 2 from the outcome split, (1/2) log 2 from the want); two policies only; no SelectsFrom witness, chosen move or settlement; example weights 2 and 1; one square; uniform habit; not re-run by claude-67"}}
      :unit-6 {:status :done :sha "1f7fd3a03a" :file "DarkTower/WarMachine/SituatedPlanPreferenceDecides.lean" :by "codex-33" :job "invoke-1798517830758-80032-6a6ac199"
               :read-by "claude-67 (statements read, proofs not): difference: G rho - G pi = log 2 + (1/2) log(z/y) for any positive preference equal on the empty-start outcomes (z = mass on the wanted-start outcome at step two, y on the empty-start one); threshold: pi first iff y < 4z, rho first iff 4z < y, tie iff 4z = y; examples 1:1 favoured, 1:8 reversed in G and in posterior at every positive policy precision, 1:4 tie"
               :not-shown "two policies only; one square; uniform habit; example weights; no SelectsFrom witness, chosen move or settlement; a final finish with no following start is still not valued (design point for Joe); not re-run by claude-67"}}
     {:id "G5" :layer "2" :gap "A hole read as a square (which corner comes from where) is not ruled by Joe and is not in Lean."
      :class "DESIGN" :units 2 :status :done :order 6 :literature "CONSISTENT (model reduction can compare encodings, Box 7.3 p.147; no warrant for assigning Needs to IF or a pattern to HOWEVER)" :reuse "none in another layer; CascadeBuildEvidenceLifecycle.lean:19,26 for the fit verdict only" :design-choice "what evidence warrants each corner and the causal relation between them; unit 1 (JointFit: nonempty HOWEVER, tension, common ground, result) assigns no hole field to a corner" :report "~/storage/codex-55/D-GAP-B/REPORT.md"
      :unit-1 {:status :done :sha "7d39d9eda8" :file "DarkTower/AIF/HoleJointFit.lean" :by "codex-33" :job "invoke-1798518963194-80034-171e374a"
               :read-by "claude-67: one file, 82 lines, read in full; JointFit = nonempty HOWEVER and three supplied judgments (tension IF/HOWEVER, ground, result); empty HOWEVER never fits; both ConstructionExample squares rejected; synthetic press example accepted; same example rejected when the tension judgment is denied"
               :not-shown "judgments are supplied, not computed; no hole field assigned to a corner and needs unread; the hole is only an index; example synthetic, no live evidence; chance and spoilers outside the test; not re-run by claude-67"}
      :ruling {:by "Joe" :at "2026-12-29" :words "reading B with a hole assigned to an as yet unrealised then, the other elements to be matched in the existing context"
               :worked-case "bookkeeping B1 with apparatus/one-authority-per-question: IF and HOWEVER quoted from MAP, THEN is the fill; ingested/marked counts are the done-test, not a corner"}
      :unit-2 {:status :done :sha "b729cb3f14" :file "DarkTower/AIF/HoleSquareFit.lean" :by "codex-33" :job "invoke-1798538767031-80044-7bf3a04d"
               :read-by "claude-67: one file, 144 lines, read in full; Context (facts that hold, each with a citation id); HoleFit = IF, HOWEVER, BECAUSE each a subset of the context, THEN = want exactly, want not already held, JointFit; HoleFit.guard: the existing square guard holds when no spoiler holds; HoleFit.success: after applying, want holds and the same fit is refused; example B1/one-authority accepted; refused: missing ground, THEN not the want, want already realised, have-versus-want square with empty HOWEVER"
               :not-shown "want is a parameter (the Lean Hole and Row have no finite wanted set; the example supplies statement -> fact by hand); no hole field read; judgments supplied; citation ids not checked against text; who judges not modelled; THEN = want exactly, so a square yielding more than the hole asks is refused (seat's choice); not re-run by claude-67"}}
     {:id "G6" :layer "3" :gap "Choosing among several holes: the Lean slice has one attempt and one return. Dispatch and enaction have no Lean counterpart. No preference values are chosen."
      :class "DESIGN" :units 6 :status :done :order 9 :literature "CONSISTENT (policy selection by lowest expected free energy p.113; preference values, dispatch and enactment left to the application)" :reuse "layer 1: SelectionGOverCascades.lean:127,140; CascadeCoApplyGNovelty.lean:40,64; layer 2: CascadeBuildSituatedHabit.lean:38" :design-choice "the eligible unit-to-hole map, the return's target, the preference values, and which novelty law governs" :report "~/storage/codex-20/D-GAP-A/REPORT.md"
      :basis {:at "2026-12-29T10:49Z" :joe "Your hand down approach sounds ok to me if it is indeed plausible; this seems general enough that AIF theory should help us settle it. where does action come from in active inference?"
              :book ["pp. 82-83: the only part of the free energy that depends directly on action is the lowest level of prediction error; action simply fulfills descending predictions"
                     "p. 93: expected observations under high-level states form empirical priors (E) that influence policy selection independently of the expected free energy"
                     "p. 148, Figure 7.12 caption: the higher level's outcomes are not directly observed; they form empirical priors for the lower level"]
              :reading "the plan layer hands down a prior (start belief and habit over units), not a command; the action layer selects by habit times exp(-G) over the handed support plus the return; a return is the ascending message to the plan layer, never routed to a person; only the action layer acts"
              :beyond-the-book "plan-layer moves write records to the mission file (add a pattern, type a hole); the book treats higher levels as not acting on the world; whether those writes are actions or changes to the agent's own model is not settled by the book"}
      :unit-1 {:status :done :sha "d1cab6d3d8" :file "DarkTower/WarMachine/LifecycleHoleCandidates.lean" :by "codex-41" :job "invoke-1798541341608-80088-ba898bbc"
               :read-by "claude-67 (statements read, proofs not): Pinned (reading + owner map from units to hole ids); Workable = in scope, typed, not waiting; Candidates = the empty unit (return) or a singleton unit with positive handed habit whose owner is the unique workable row on the pinned reading; HandedMismatch = positive handed habit on a non-candidate; unique_target, excluded, zero_excluded, return_candidate, grouped_refused; nine rows after A1 filled: habit on A4 and A9 gives exactly return, A4, A9; habit on A9 alone gives return and A9; mismatch for A2 (untyped), A5 (set aside), A3 (waiting), A1 (filled), a grouped unit, a different pin, and A9 before A1 is filled"
               :not-shown "owner map and handed habit supplied; how layer 2's cascade yields the habit not re-derived; grouped units refused pending an ownership rule; no scores, preferences, posterior, dispatch or upward message; not re-run by claude-67"}
      :unit-2 {:status :done :sha "eaad4d6dca" :file "DarkTower/WarMachine/LifecycleHoleAttemptModel.lean" :by "codex-20" :job "invoke-1798541580047-80089-f197bce6" :note "sized units 2 and 3 merged"
               :read-by "claude-67 (statements read, proofs not): provisionalPreference in one definition (4 on passing witness at low cost, 1 on the other eleven cells), doc comment marks it provisional with Joe's words; AttemptModel keeps the hole id beside its predicted law; attempt h q = passing/low with probability q, mismatch/high with 1-q; returning = no verdict, low cost, probability 1, no hole; model gives none for a non-candidate (refused); same hole under two unit names gets the same law; different claims give different laws; nine rows after A1 filled: A4 at 3/4, A9 at 1/4, return, grouped unit none"
               :not-shown "claims supplied as examples, independent of the Belief lines; cost fixed by verdict (pass = low, mismatch = high); no score; novelty law not chosen: count law (AIF/TrialLearning.lean:197) vs cascade Beta law (CascadeCoApplyGNovelty.lean:49-55), neither has inputs here; not re-run by claude-67"}
      :unit-4 {:status :done :sha "f023a94902" :file "DarkTower/WarMachine/LifecycleHoleChoice.lean" :by "codex-20" :job "invoke-1798541824970-80094-b72d5e9d"
               :read-by "claude-67 (statements read, proofs not): one-step Trial with actions A4, A9, return; habit = handed habit; preference = provisionalPreference / 15 (4/15 on passing/low, 1/15 on each other cell); F = 0, ambiguity 0, novelty 0; exactG: G = KL risk of the unit's forecast; G(q) = q log(q/(4/15)) + (1-q) log((1-q)/(1/15)), return G = log 15; order A4 (3/4) < A9 (1/4) < return; chosen: equal habit selects A4 at every positive precision; swapped; tied; excluded: zero habit gives zero mass; biased: at precision 1 an A9:A4 habit ratio of exp(G(1/4)-G(3/4)) + 1 = 3 selects A9 (the threshold itself is 2); beatsReturn: for every q in (0,1] an attempt scores strictly better than the return, tie only at q = 0; a non-candidate has no score and no weight; shared rule -F - precision*G used"
               :not-shown "with the provisional preference the return never wins on score: mismatch at high cost and no verdict at low cost both carry 1/15, so cost and failure are not penalised relative to giving the hole back; the return is selected only through the handed habit; claims, habit supplied; novelty zero pending counts; one step; no dispatch or enaction; not re-run by claude-67"}
      :unit-5 {:status :done :sha "9f82c3eb67" :file "DarkTower/WarMachine/LifecycleHoleDispatch.lean" :by "codex-41" :job "invoke-1798541934991-80097-7f864c9d"
               :read-by "claude-67 (statements read, proofs not): Dispatch (selected unit, unit, seat above, worker, judge, recipient = plan or a worker seat); DispatchOK: unit = selected, a candidate, and either a return (no worker, no judge, recipient plan) or an assignment (worker = the row's agent resolver, judge named and not the worker); FromAbove (judge = the seat above); preferred: when the seat above is not the worker, judging from above is OK; same_seat: when it is the worker, no OK dispatch is FromAbove; independent; FillByDispatch: fill only with an OK dispatch, a receipt whose author is the worker and judge the dispatch judge, and a passing witness; no_fill on mismatch; A9 examples: judged from plan; plan seat is the worker so a third seat judges; refused: self-judged, wrong worker, unit changed after selection, operator-resolver row (no dispatch OK), a return with a receipt"
               :not-shown "an operator-resolver row is still in Candidates although undispatchable (edit Candidates later); seat identities supplied; onward hand-off and Agency receipt not modelled; observation prepared, no enacted work; no mission file written; not re-run by claude-67"
               :ruling {:by "Joe" :at "2026-12-29T10:58Z" :words "yes to your resolver line; the reading from the book also suggests that the other seat would ideally be aligned with one layer above, where that is possible... our usual author is not reviewer pattern approximates that, i think."
                        :reading "worker = the hole's Resolver seat; judge outside the work, preferably the seat holding the layer above (the plan-layer seat that handed the hole down); when that seat is the worker, any other seat (author is not reviewer)"}}
      :unit-6 {:status :done :sha "23add7220e" :file "DarkTower/WarMachine/LifecycleHoleEnaction.lean" :by "codex-41" :job "invoke-1798542293758-80105-7f484949" :note "merged with G9 unit 4 (O5/O6)"
               :read-by "claude-67 (statements read, proofs not): Enaction (choice, dispatch, observation or none, rows and exits before and after, message up); EnactionOK: the choice trial picks the unit, dispatch selected = that unit, DispatchOK, ReceiptOK, exits unchanged, and by case: passing = FillByDispatch's write, mismatch = rows unchanged, return = no observation and rows unchanged; identity (choice, dispatch, forecast, observation, written row and message name one hole); moves (a fill adds exactly that hole's want to the mission's next start and ends waits on it); unchanged/no_start (mismatch or return change no row and no start); phases (no exit verdict changes); A9 passing (A7's wait ends, A4 still present), A9 mismatch, return selected through habit; refused: observation for A4, wrong author, a fill on a mismatch, a second row changed, a return that changes rows"
               :not-shown "observation supplied, no enacted work; Agency receipt and onward hand-off not modelled; no next plan turn executed; counts not updated; operator-resolver row still a candidate; not re-run by claude-67"}
      :cast-per-layer {:status :proposed-not-minted :at "2026-12-29T11:02Z"
                       :joe "all fine. this suggests adding roles beyond wm-author, wm-reviwer, so that roles can specialise per layer"
                       :existing "futon3c wm/cast_registry.clj default-specs: wm-author, wm-reviewer, wm-repair-reviewer (click cast only; Joe 2026-09-22)"
                       :proposal [{:role "wm-mission" :layer 1 :holds "selects the mission (SelectionMissionChoice); takes a mission on into MAP (the takeMap judgment of LifecycleExitBid); judges the plan layer's phase-exit bids"}
                                  {:role "wm-plan" :layer 2 :holds "fits patterns, proposes hole statements, hands holes down as a prior (start belief and habit); judges fills from layer 3 (FromAbove in LifecycleHoleDispatch)"}
                                  {:role "wm-author" :layer 3 :holds "works the hole it is Resolver for; returns go up to wm-plan"}
                                  {:role "wm-reviewer" :layer "any" :holds "judges where the layer above is itself the worker or proposer, and at layer 1, which has no layer above (author is not reviewer)"}]
                       :note "claude-67's proposal from Joe's suggestion; names and split not ruled; minting is a futon3c change and waits for the Clojure hold to lift"}}
     {:id "G7" :layer "3" :gap "The Lean Hole has no field for Needs, Belief or set aside; HoleStep allows retyping a typed hole and BoundaryValid does not."
      :class "EASY" :units 2 :order 0 :status :done :literature "NOT FOUND (our own record keeping)"
      :unit-1 {:status :done :sha "8de06e5c2b" :file "DarkTower/WarMachine/LifecycleHoleRows.lean" :by "codex-41" :read-by "claude-67: one file, 102 lines; A1 A5 A9 values match the mission file; no rule reads needs"}
      :unit-2 {:status :done :sha "68150b39b5" :file "DarkTower/WarMachine/LifecycleHoleWork.lean" :by "codex-41" :read-by "claude-67: one file, 84 lines; CanWork uses Available; nothing reads needs; refusals proved on A1 A5 A9"
               :not-shown "no click is proved to satisfy WorkClick; only refusals and CanWork on A1 and A9"}}
     {:id "G8" :layer "joins" :gap "The situated run is two-level. The three-level record uses the older first-state boundary (D-LEAN-FINAL). No run joins all three layers."
      :class "EXAMPLE" :units 5 :status :done :order 5 :literature "SUPPORTED for a three-level hierarchy in general (pp.111-112,148-150); our run is not shown" :reuse "AIF/Levels.lean:91 Level; AIF/Stopping.lean:630,762; SituatedReturnBuildRun.lean:71" :note "scratch joined three levels with the task stopping at zero; the stop-one check timed out" :report "~/storage/codex-20/D-GAP-A/REPORT.md"
      :unit-1 {:status :done :sha "b8bb28a195" :file "DarkTower/WarMachine/ThreeLevelSituatedRun.lean" :by "codex-20" :read-by "claude-67: one file, 132 lines; planLevel is a Level whose Run is the situated return-aware build run on the handed belief (estimate = stopped plan estimate, total steps = action steps, action tables carried); TaskRun = StoppedDeepRunOver on it; zeroRun instance on the existing situated run: task stops at 0, plan stops at 0, action takes 1 step, the task receives the plan's stopped estimate" :not-shown "one task outcome and one mission, so no selection; the join passes the plan prior through unchanged and reads unit evidence; the return predicate is fun _ => False, so no return is enacted; a stop later than zero is not shown; the plan prior is a prepared value, not derived from mission facts"}
      :unit-2 {:status :done :commit "25c325f21c" :file "DarkTower/WarMachine/ThreeLevelSituatedHandoff.lean" :seat "codex-20"
               :states "two-outcome task; join hands outcome b to plan start b (mass 1); evidence read up is (1,0) and (0,1); swapped start refused"
               :not-shown "both starts prepared; task and plan stop at zero; no selection by score (G1); return predicate impossible; not re-run by claude-67"}
      :unit-3 {:status :done :commit "4db2681a15" :file "DarkTower/WarMachine/ThreeLevelSituatedCarry.lean" :seat "codex-20" :job "invoke-1798517564594-80031-b7c5c1da"
               :states "task stops at 1; two plan runs reached; second plan run's state = action counts learned in the first (preference count at 0 goes 1 -> 2); both stopped plan estimates passed up; noReset: no TaskRun at this level and seed has lowerState 1 = seed"
               :not-shown "uses the one-outcome task of unit 1, not unit 2's two outcomes; task stops by horizon; action runs stop on a reading before acting, so no transition count changes; return predicate impossible; starts prepared; no selection by score (G1); not re-run by claude-67"}
      :unit-4 {:status :done :commit "c6311c508c" :file "DarkTower/WarMachine/ThreeLevelSituatedReturn.lean" :seat "codex-20" :job "invoke-1798517900593-80033-633e659a"
               :states "TaskRun (task and plan stop at zero) whose one action run ends by the E2 empty return (ending = returned, action-step count 1, return predicate u = empty); task receives that plan run's stopped estimate; second plan run on the same level ends by length with unit {1}, proved not Returned; the two endings differ; transition tables unchanged (learning rate 0)"
               :not-shown "the length-ended run is a level.Run, not inside a TaskRun; refusal is that this record did not return, not a general negation over false claims; habit is written by cases on the outcome and alone breaks equal F and G; both starts prepared; operator response between returns unmodelled; no selection by score (G1); not re-run by claude-67"}
      :unit-5 {:status :done :commit "0202737af2" :file "DarkTower/WarMachine/ThreeLevelSelectedRun.lean" :seat "codex-20" :job "invoke-1798541169727-80084-eb302674"
               :states "SelectedRun: the mission SelectsFrom picks, the handed prior, the plan run and every reached action record carry the same mission id (identity); start mass 1 on the selected mission's start; evidence back is that mission's; no SelectedRun selects true with false's start (noMismatch); true is the unique selection, and with links swapped false is, with start and evidence changing together; action steps 0"
               :not-shown "explicit binding record, not one run: the selection trial (outcomes EndingClass, actions Bool) and the handoff trial (outcomes Bool, actions PUnit) are separate trials with separate observation streams; a single TaskRun needs a join from EndingClass and a way to pass the selected action down; starts prepared, not derived from holes; return predicate impossible; action stops on its reading, zero steps; not re-run by claude-67"}
      :remaining "one three-level run in a single type (selection outcome alphabet joined to the plan layer); combining handoff, carry, enacted return and selection in one example; starts derived from the hole table (G9 unit 3)"}
     {:id "G9" :layer "open plan" :gap "Rows O1 to O9 (what the layers share, and the pace of plan turns) have no Lean."
      :class "DESIGN" :units 5 :status :done :order 2 :order-note "unit 1 (O8 pace, EASY) goes second; the other four units come after G3 G5 G6 G10"
      :unit-1 {:status :done :sha "9cb722a7e1" :file "DarkTower/WarMachine/SituatedPace.lean" :by "codex-55" :read-by "claude-67: one file, 93 lines; pace, pace_counts, zero_stop, one_turn_two_returns; adds no rule" :not-shown "no wall-clock rule; no requirement that an action run does work before the next plan turn; the two counts are the sizes of the index sets, true by how the record is indexed"} :literature "CONSISTENT (faster lower levels, slower higher, p.113; no prescribed ratio; record formats left open)" :reuse "LifecycleUpper.lean:292,298; AIF/Levels.lean:128,141 Join" :design-choice "what dated records and judgments each level shares, and when a lower run counts as complete for another plan turn" :report "~/storage/codex-55/D-GAP-B/REPORT.md"
      :unit-2 {:status :done :sha "3b38270503" :file "DarkTower/WarMachine/LifecyclePatternInput.lean" :by "codex-33" :job "invoke-1798539860855-80063-f9987ad4" :rows "O1-O3"
               :read-by "claude-67: one file, 148 lines, read in full; FittedPattern (pattern id and hash, pinned reading, row id, square, one span per fact in IF/HOWEVER/BECAUSE, fitter, judge, three judgments); PatternInput: every row on the same pinned reading, spans nonempty and inside the file length, judge named and not the fitter, exactly one in-scope unfilled row with that id, HoleFit over contextOf; fit/joint/noDebt (a fit never uses a fact its row is waiting on and owed); on the nine rows two different synthetic squares both admitted for A1 (several candidate fits per hole are allowed); refused: other content hash, self-judged, set-aside row A5, filled row, empty span, span past the file end"
               :not-shown "patterns, facts, context and judgments synthetic and supplied; byte length supplied; cited text not checked against facts; pattern file not read, hash not verified; nothing shows either layer consuming the record; not re-run by claude-67"}
      :unit-5 {:status :done :sha "a853ca3a90" :file "DarkTower/WarMachine/LifecycleWriteBack.lean" :by "codex-41" :job "invoke-1798540014346-80066-a9af6fbd" :rows "O9"
               :read-by "claude-67 (statements read, proofs not): WriteFill = one typed in-scope non-waiting row replaced by its filled form, all else unchanged; FillWrite leaves exits and firstOpen unchanged; ExitWrite leaves rows unchanged; advance: any change of first open phase came through ExitStep with Meets and an outside judgment on this bid; combined_refused: a write changing both rows and exits is neither; nine rows: A1 filled with exits unchanged, A9's wait ends, no_advance (every exit refused while A2 is untyped in scope); three-row prepared table: DERIVE bid refused stays, accepted advances, identical rows; WriteFill refused on untyped A2, set-aside A5, already filled A1"
               :not-shown "who fills and what evidence a fill needs (G6); identities, threshold, receipt and judgments supplied; no mission file written; the accepted exit is on the three-row prepared table, not the live nine rows; not re-run by claude-67"
               :first-try {:job "invoke-1798539861573-80064-4c560119" :outcome "blocker, no commit" :report "~/storage/codex-41/P-G9-5/REPORT.md"
                           :finding "on the nine-row apparatus table after A1 is filled, no ExitStep can advance any phase: A2 A3 A6 A7 are in scope and untyped and Meets refuses every Met while an in-scope row is untyped (LifecycleExitEvidence.lean:30-32; the mission's A9 statement says the same). My packet's instance was wrong."}}
      :unit-3 {:status :done :sha "c8d307f8f5" :file "DarkTower/WarMachine/LifecyclePlanBoundary.lean" :by "codex-33" :job "invoke-1798541170528-80085-581332ec" :rows "O4 O7"
               :read-by "claude-67 (statements read, proofs not): Mission = layer-1 row + hole table + stated context + wantOf; startOf chosen = that mission's contextOf; StartsFrom: the plan run's initial belief is supported on build states with exactly that start; report from a finish = delivered or partial with the in-scope holes still missing; ReportsUp sums the LAST plan state's mass by report (doc comment: Stopped.estimate is the first state at the stop, a different quantity); wrongStart: a start from another mission's table is refused; nextStart: filling a hole changes the chosen mission's next start and no other's; delivered: all in-scope wants in the finish gives a delivered report and deliver makes the linked benefit available; example: two missions sharing id A1 have starts {0,2} and {1,2} and different reports for the same finish; a last belief split 1/2, 1/2 reports 1/2 delivered and 1/2 partial missing A1"
               :not-shown "chosen id and the plan run's initial and last beliefs supplied; synthetic rows and facts; phase not in the report; a mixed report authorises no write-back; which of last-state report and Stopped.estimate the task layer should receive is not decided (G8 files pass Stopped.estimate up); not re-run by claude-67"}
      :unit-4 {:status :done :sha "23add7220e" :file "DarkTower/WarMachine/LifecycleHoleEnaction.lean" :note "merged with G6 unit 6; see G6 :unit-6"}}
     {:id "G10" :layer "exits" :gap "Joe 2026-12-29: work leads to a bid to exit; the judgment is a separate act from outside the work. Lean checks supplied evidence and has neither."
      :class "EXAMPLE" :units 4 :order 3 :literature "CONSISTENT (an outside observer infers from behaviour, p.173; no rule for bids or gates)" :reuse "F11OpenCascadeSearch.lean:31,53,77 ExternalJudgment; LifecycleHoleRows (G7) for scope" :report "~/storage/codex-41/D-GAP-C/REPORT.md"
      :unit-1 {:status :done :sha "7d38cc99cd" :file "DarkTower/WarMachine/LifecycleExitOrder.lean" :by "codex-41" :read-by "claude-67: one file, 149 lines; order, firstOpen, Update; three general lemmas; examples with and without HEAD, IDENTIFY to MAP, DOCUMENT to complete" :not-shown "Update itself refuses nothing: it will mark a later stage met while an earlier one is open, and a not-met on an earlier met stage reopens it; the check that only the first open stage is bid on belongs to unit 4"}
      :unit-2 {:status :done :sha "cd2f19b9f2" :file "DarkTower/WarMachine/LifecycleExitBid.lean" :by "codex-41" :read-by "claude-67: one file, 110 lines; Bid, Judgment (refuse, accept, takeMap), Outside (not empty, not the bidder, not a worker), DecideBid; every valid judgment names the exact bid and an outside judge; examples: bidder, worker, empty judge and changed bid refused; plain accept of IDENTIFY refused; takeMap by an outside seat gives met and MAP becomes first open; refusal leaves IDENTIFY open; MAP takes accept and not takeMap. No operator constructor or case." :not-shown "identities and the worker list are supplied inputs; nothing checks the phase criteria (unit 3) or that the bid is on the first open stage with a fresh reading (unit 4)"}
      :unit-3 {:status :done :sha "be94516bce" :file "DarkTower/WarMachine/LifecycleExitEvidence.lean" :by "codex-41" :read-by "claude-67: one file, 129 lines; Evidence, Cited, Has, Meets; nothing reads needs; all ten cases kept; IDENTIFY with gap, existing, missing, scope and benefit citations meets; absent benefit, absent scope, empty span, empty criteria refused; in-scope untyped row refused and the same row set aside allowed; INSTANTIATE with filled rows and one demonstration per criterion meets; a missing demonstration or a typed-not-filled row refused" :not-shown "checks that citations are present and nonempty, not that they point at the claimed text or that the criteria list is complete; the in-scope-rows-typed condition applies at every phase, IDENTIFY included; no judgment and no write"}
      :unit-4 {:status :done :sha "20dfe28306" :file "DarkTower/WarMachine/LifecycleExitStep.lean" :by "codex-41" :read-by "claude-67: one file, 125 lines; ExitStep = table agrees, reading fresh for the live pin, verdicts in lifecycle order, bid on the first open stage, nonempty cited bid, outside judgment on this bid, Meets required for met, output = Update; three general theorems: the judge is outside and names this bid; a refusal leaves the phase first open; any advance had the evidence; examples: IDENTIFY taken into MAP, stale pin refused, MAP bid while IDENTIFY is open refused, absent benefit refused, outside refusal stays at IDENTIFY, INSTANTIATE accepted moves to DOCUMENT" :not-shown "all inputs are supplied values: a Clojure reader must supply the pinned reading and a current pin, HEAD presence, ordered exit lines, hole rows, bidder and workers, criteria, citations (and check spans lie in the file); the first open stage is not checked against the state's phase field or a printed status line; no file write is authorised"}
      :status :done
      :unit-5 {:status :done :sha "1e2019c148" :kind "rule change" :by "codex-41" :job "invoke-1798540864873-80078-ec664f4e"
               :ruling {:by "Joe" :at "2026-12-29T10:39Z" :words "to the exit question, yes. types would be needed by tge end of VERIFY."}
               :files ["DarkTower/WarMachine/LifecycleExitEvidence.lean" "DarkTower/WarMachine/LifecycleExitStep.lean" "DarkTower/WarMachine/LifecycleWriteBack.lean"]
               :read-by "claude-67 (diff of Meets and the changed declarations read): NeedsStatements = VERIFY, INSTANTIATE, DOCUMENT; the untyped-row conjunct of Meets applies only then; one example flipped (IDENTIFY with an in-scope untyped row now meets); added: DERIVE with untyped row meets, VERIFY with untyped row refused, VERIFY with that row set aside or typed meets; WriteBack: late_blocked and late_stays replace after_a1_blocked and no_advance; nine_judgments: on the nine rows after A1 is filled a DERIVE bid refused stays and accepted opens ARGUE, identical rows"
               :not-shown "VERIFY's own criteria beyond statements; the LifecycleHoleRows a9 string still quotes the mission file at pin b995a10f, which predates the ruling (comment added); not re-run by claude-67"}}
     {:id "G12" :layer "above layer 1" :gap "The operator return: when the machine may come back to Joe. Added 2026-12-29 after the 39 sized units closed."
      :class "RULED" :units 1
      :ruling {:by "Joe" :at "2026-12-29T12:57Z" :words "Well, the top layer effectively has me beyond it, thst clarifies a bit about what the operator return does. it is for questions that cannot be resolved procedurally by following the other procedures described here OR for items that seem to have been fully resolved and need to be QA'd. The wide in between of normal operating ptocedures should cover everything else, assuming AIF is any good."
               :reading "lower layers return up one layer, never to a person; only the mission layer has the operator above it; an operator return is admissible in exactly two cases (unresolvable by procedure; apparently resolved and due QA) and refused otherwise; QA does not block other work (claude-67's reading)"}
      :status :done
      :unit-1 {:status :done :sha "283973a7ed" :file "DarkTower/WarMachine/OperatorReturn.lean" :by "codex-33" :job "invoke-1798549112543-80115-74895fb3"
               :read-by "claude-67 (statements read, proofs not): Reason = unresolved question | qa mission; Ordinary = some selectable mission has an ok score; Unresolved = undelivered in-scope work and not Ordinary; Resolved m = listed, report delivered, no open phase; OperatorReturnOK = nonempty question and Unresolved, or Resolved; ordinary_refuses; qa_refused (open phase or non-delivered report); qa_nonblocking (selectable set unchanged, m not in it); kinds (exactly two); exhaustive (ordinary work / unresolved / no work); finished (with no work only QA returns are OK); accepted: mutual-need cycle, need with no supplier, all scores missing, all scores refused, delivered mission with all phases met; refused: unresolved while A is selectable and scored, empty question, QA at open DERIVE, QA on a partial report"
               :not-shown "'cannot be resolved procedurally' modelled only as nothing selectable-and-scorable at the mission layer, narrower than Joe's words; non-blocking QA is claude-67's reading; what Joe does with a return and how his answer re-enters not modelled; operator-resolver holes not treated; the exits list is not checked to contain every phase; outside the 36-file verification pass; not re-run by claude-67"}
      :ruling-2 {:by "Joe" :at "2026-12-29T13:14Z" :words "sending a hole to me as a resolver if it can't be resolved some other wayseems like a fine way to do it. procedurally I might treat that as a :operator-error code because my view is that the machine should typically be self sufficient. but yes, raising anything that can't be resolved another way is good and would give me a chance both to clarify the immediate issue and also imrove the machine's ability to deal with similar issues"
                 :reading "a hole no agent can resolve is raised to the operator, not set aside silently; the raise carries the code :operator-error (a shortfall of the machine), unlike a QA return; a hole an agent can work, or one merely waiting, is not raised"
                 :for-clojure "returns to the operator carry a code: :operator-error for anything unresolved, a separate code for QA; operator-error returns are counted and are inputs to improving the machine"}
      :unit-2 {:status :done :sha "a0cc2757e5" :file "DarkTower/WarMachine/OperatorReturnHole.lean" :by "codex-33" :job "invoke-1798550091256-80129-e8b85213"
               :read-by "claude-67 (statements read, proofs not): Code = operatorError | qa; codeOf (unresolved -> operatorError, qa -> qa); qa_iff; Cause = reserved | noJudge worker; HoleUnresolvable = in the table, in scope, not filled, and blocked by one of the two causes; HoleRaiseOK names the mission, hole, cause and a nonempty question; raise_code (always operatorError); agent_refused and workable_refused (an agent-resolver hole with an outside judge available is not raised); aside_refused; empty_refused; only_waiting; nonblocking (candidates and selectable missions unchanged); still_waiting; instances: the in-scope operator-resolver row is raised; A9 is raised when its resolver is the only seat and refused when a second seat exists; A3 (waiting), A5 (set aside) refused"
               :correction "my packet asked for 'a Workable row is never raised'; the seat showed that false: Workable does not check that a judge exists, so a workable hole with no outside seat is correctly raised; the theorem landed with the judge condition"
               :not-shown "only two causes of 'cannot be resolved another way'; whether a hole waiting on a raised hole is itself raised is not ruled; how Joe's answer re-enters and how operator-error counts improve the machine not modelled; not re-run by claude-67"}}
     {:id "G13" :layer "layer 3" :gap "The attempt forecast had one fixed illustrative cost, and nothing said where a hole's starting counts for learning come from. Raised by claude-75's build (K12, K8) 2026-12-29."
      :class "EASY" :units 5 :status :done
      :unit-1 {:status :done :sha "5ca081db66" :file "DarkTower/WarMachine/LifecycleHoleAttemptCost.lean" :by "codex-33"
               :read-by "claude-67 (definitions read against the packet; risk values for q = 3/4 and for return recomputed by hand): CostMass; attemptWith; returningWith; cannotExpress (the old attempt is not a special case for 0 < q < 1); values; ordered (attempt 3/4 < attempt 1/4 < return under uniform cost)"
               :not-shown "cost independent of the verdict is an assumption; uniform 1/4 is provisional; not re-run by claude-67"}
      :unit-2 {:status :done :sha "244e685114" :file "DarkTower/WarMachine/LifecycleHoleStartCounts.lean" :by "codex-33" :job "invoke-1798561710968-80521-3d43b40b"
               :read-by "claude-67 (whole file read): startColumn = strength * forecast; total; normalized (gives back the forecast); inadmissible (no Concentrations column equals it, the four no-verdict cells are zero); floored adds eps to all 12 cells; floorForecast = (strength*p + eps)/(strength + 12 eps); starting (15/8, 5/8, 0 at strength 10, q 3/4, uniform); observedCount, unchanged, otherColumns for one medium-cost pass"
               :choice {:by "claude-67" :at "2026-12-29T16:35Z" :chose "the floor, not a separate eight-cell attempt alphabet"
                        :why "a dispatched attempt can end with no verdict (a job can die), so a small prior weight there is a fair model; the eight-cell alphabet needs separate observation domains through counts, predict, mean and updated"
                        :provisional "strength 10 and eps 1/8, in the one provisional settings place"
                        :consequence "the forecast used in the choice is read from the count table, so it differs from attemptWith; unit 1's risk values test the seed only"}
               :not-shown "the return column's floor is not in this file; not re-run by claude-67"}
      :unit-3 {:status :done :sha "9cf043692b" :file "DarkTower/WarMachine/LifecycleHoleStartRisk.lean" :by "codex-33" :job "invoke-1798562035484-80534-86328f2d"
               :read-by "claude-67 (whole file read; the three q = 3/4 cells checked by hand): counts (floored columns for two attempts and the return, strength 10, eps 1/8); law; cells (attempt 3/4: 4/23, 3/46, 1/92; return: 1/92, 1/92, 21/92); noVerdict (4 eps/(s + 12 eps) in total, 1/23 here); values; gap = (5/46) log 4; ordered (attempt 3/4 < attempt 1/4 < return, about 0.341, 0.492, 0.951)"
               :not-shown "risk only, from the likelihood columns: no rollout, ambiguity or novelty, so not the full score the choice uses; not re-run by claude-67"}
      :unit-4 {:status :done :sha "9dba2e4566" :file "DarkTower/WarMachine/LifecycleHoleNoVerdict.lean" :by "codex-33" :job "invoke-1798562299148-80539-88249f1e"
               :read-by "claude-67 (statements read, proofs not): NoVerdictOK (picked choice, DispatchOK on a nonempty unit with an assigned row, nothing seen, after = before, message noVerdict hole cost); exclusive (never also EnactionOK under any message); unchanged (rows, plan start, first open phase); persists (row unfilled, waiters still wait); increment and updated (one count at the no-verdict cell: 1/8 to 9/8, forecast 9/100); A9 instance with A7 still waiting"
               :not-shown "the claim belief staying unchanged is claude-67's ruling, not derived: the older LifecycleTurn slice gives a probed no-verdict zero likelihood and has no outcome rule for it (zeroLikelihood, noAttemptOutcome); how a dead job is detected; not re-run by claude-67"}
      :unit-5 {:status :done :sha "8a8fc78dac" :file "DarkTower/WarMachine/LifecycleNoVerdictBelief.lean" :by "codex-33" :job "invoke-1798562554268-80541-23011773"
               :read-by "claude-67 (statements read, proofs not): adapterLikelihoodNV (no-verdict mass nu on a probed attempt, the same under both truths); sum_one; different (no positive nu gives back the old table); verdict (posterior after a verdict = bayesClaim); nothing and agrees (posterior after no verdict = prior, and the same after a return); impossibleCell (a zero-mass cost class has no posterior); NoVerdictObligations and disjoint from OutcomeObligations; examplePosteriors (9/10 after a pass, 1/2 after no verdict or a return); discrepancy"
               :not-shown "this likelihood and the floored count table are two tables that differ (pass cell at q 3/4: 4/23 against 33/184, 1/184 apart); nu = 1/23 is claude-67's reading; bounds on nu and the cost masses are the caller's; the example click uses a placeholder in the old outcome slot; no full click validation; not re-run by claude-67"}}
     {:id "G14" :layer "2 to 3" :gap "The generic run installs a start belief and a habit in the lower trial (SituatedBuildRun.lean:24-38); the hole trial (LifecycleHoleChoice.lean:44-52) takes only the habit. No statement joined them (found by claude-75 before wiring B3b)."
      :class "EASY" :units 1 :status :done
      :unit-1 {:sha "c65ff03f66" :file "DarkTower/WarMachine/LifecycleHoleStartHand.lean" :by "codex-33" :read-by "claude-67 2026-12-29T19:36Z, whole file; seat ran the single-file gate and nine axiom checks, not re-run"
               :declarations ["ownStart" "install" "handed" "fields" "asHanded" "reindexed" "trialEquality" "scoreUnchangedByStart" "exampleHand" "fixedStart" "control"]
               :says "with the own-start join (descend P q = q) the installed hole trial keeps its initial belief and takes the descended habit; per-policy G is the forecast risk as before; a lawful other join changes the start"
               :not-shown "that own-start is the right join (claude-67's reading, not ruled by Joe); the hole trial is the fixed A4/A9 example index; that plan and step read the same pin is a runtime check"}}
     {:id "G15" :layer "2" :gap "A live plan trial over every cited passage is too large to enumerate. claude-67 ruled (2026-12-29, not ruled by Joe) that the model's facts at a pin are the Statement facts of in-scope rows, other cited passages being checked held at the pin and left out. No Lean statement says this leaves the choice unchanged."
      :class "DESIGN" :units 11 :status :done
      :discovery {:report "~/storage/codex-33/D-G15-1/REPORT.md" :by "codex-33" :says "F under point evidence equal, policy posterior equal, each G shifted by (H - t) log(Zfull/Zred); seven statements open at discovery" :limits "cited passage outside the fact set must be held at the pin or the square is refused; no further cut of the fact set; one trial at one pin"}
      :unit-1 {:sha "99497bedee" :file "DarkTower/AIF/CascadeFixedSupport.lean" :by "codex-33" :read-by "claude-67 2026-12-29T19:59Z, whole file; seat ran the single-file gate and eight axiom checks, not re-run"
               :declarations ["lift" "reduce" "Fixed" "frozen" "rolloutFrozen" "endFrozen" "Example.fixed" "Example.held" "Example.absent" "Example.witnesses"]
               :says "every finish with positive mass has the same fixed facts as the start: one cascade step, a rollout from a point start, the generated-habit mixture; example with the fixed fact held and with it absent"
               :not-shown "equality of probabilities with the reduced model (units 2 to 8)"}
      :unit-2 {:sha "b2d6aa17ec" :file "DarkTower/AIF/CascadeFixedFrontier.lean" :by "codex-33" :read-by "claude-67 2026-12-29T20:02Z, every statement and the example, not each proof body; seat ran the single-file gate and ten axiom checks, not re-run"
               :declarations ["guardAgreement" "orderAgreement" "reachAgreement" "frontier" "stepRow" "Example.reduced" "Example.enabled" "Example.certain" "Example.missing"]
               :says "with every fixed need held and all yields among the kept facts, guards, order, reach, the enabled frontier and the one-step probabilities agree between the full squares and the reduced ones; with the fixed fact absent the full frontier is empty and the reduced one is not"
               :not-shown "rollout, generated habit, end prediction and trial equality (units 3 to 8)"}
      :unit-3 {:sha "6c02b59f3d" :file "DarkTower/AIF/CascadeFixedHabit.lean" :by "codex-33" :read-by "claude-67 2026-12-29T20:05Z, every statement and the example, not each proof body; seat ran the single-file gate and eleven axiom checks, not re-run"
               :declarations ["available" "generated" "weights" "liftInjective" "liftedRollout" "endRow" "Example.exactReduced" "Example.builtWeights" "Example.builtRow" "Example.masses"]
               :says "the generated policies, their normalised weights, the rollout from a point start and the end prediction (habitEnd) agree between the full squares and the reduced ones on corresponding states; on the example, no-op and fire weigh 1/2 each and the two finishes have mass 1/2 each on the full side"
               :not-shown "the situated plan trial, F, G and posterior comparisons (units 4 to 8)"}
      :unit-4 {:sha "16277be49c" :file "DarkTower/WarMachine/SituatedFixedSlice.lean" :by "codex-33" :read-by "claude-67 2026-12-29T20:08Z, every statement and the example, not each proof body; seat ran the single-file gate and six axiom checks, not re-run"
               :declarations ["state" "obs" "Plan" "Paired" "kernelFrozen" "initialFrozen" "pairedTrials" "habitPaired" "Example.full" "Example.instancePair"]
               :says "given the same readers, hidden prior, plan habit, temperature and horizon, the full and reduced situated plan trials have equal initial, transition and observation probabilities on lifted states and outcomes, and the full model has zero mass off them; shown on the separation example with one fixed fact added"
               :not-shown "F, G and posterior comparisons (units 5 to 8); that the two habits are equal when each is built by buildHabit from its own squares (IsCascade agreement, planned for unit 8; the example uses one habit on both sides)"}
      :unit-5 {:sha "b50db577fc" :file "DarkTower/AIF/EmbeddedPointEvidence.lean" :by "codex-33" :job "invoke-1798574909645-80677-9df5b9c4" :read-by "claude-67 2026-12-29, the whole 150-line file including proofs; seat ran the single-file gate and seven axiom checks, not re-run"
               :declarations ["Copies" "Aligned" "Embedded" "sumImage" "predicted" "update" "transport" "Example.embedded" "Example.finite" "Example.outside"]
               :says "general, no situated types: when the full trial copies the reduced trial's habit, start, transition rows and reading rows on the image of two injective maps and has zero mass off the image, then for every policy and turn the two exact beliefs correspond (or both are refused) and accumulated F on the lifted observation sequence is equal; example: Bool into Option Bool, F = log 2 on both sides at turn zero; control: the observation outside the image gives F = top in the full trial"
               :not-shown "the corollary for the situated Paired trials (left to unit 7, so that AIF does not import WarMachine); Embedded says nothing about preference or temperature; G and the posterior (units 6 to 8)"}
      :unit-6 {:sha "5a380a8fec" :file "DarkTower/AIF/EmbeddedPlanRisk.lean" :by "codex-33" :job "invoke-1798575359236-80678-f02bd893" :read-by "claude-67 2026-12-29, the whole 150-line file including proofs; seat ran the single-file gate and 12 axiom checks, not re-run"
               :declarations ["Rows" "rollout" "outcomes" "entropy" "ambiguity" "risk" "term" "horizon" "Example.values" "Example.pointRows" "Example.control" "Example.notMultiple" "Example.noShift"]
               :says "for two forward models with start, transition rows and reading rows copied on the image and zero off it: rollout states and predicted outcomes correspond; row entropy and step ambiguity are equal; if the full preference on the image is k times the reduced one, k > 0, step risk is the reduced risk minus log k, top on both sides together; no condition on the full preference off the image; stepTerm shifts by the same amount and horizonEFE over T steps by T times it; example: reduced risk 0, full risk log 2; control: a preference that is not a constant multiple gives differences 0 and log 2 at two point starts, so no common shift"
               :not-shown "trial-level G (Trial.expectedFreeEnergy with planningModel from the current belief and the remaining horizon), the policy posterior, the situated corollary, the normaliser ratio as a number (units 7 and 8)"}
      :unit-7 {:sha "005957684e" :file "DarkTower/WarMachine/SituatedFixedScores.lean" :by "codex-33" :job "invoke-1798575582498-80682-bbc6160b" :read-by "claude-67 2026-12-29, the whole 150-line file including proofs; seat ran the single-file gate and nine axiom checks, not re-run"
               :declarations ["stateMap" "obsMap" "embedded" "evidence" "score" "comparison" "Z" "positiveZ" "normalized" "normalizedComparison" "onExample" "noCommonShift"]
               :says "for Paired full and reduced plan trials, every policy, turn and lifted observation sequence: beliefs correspond and F is equal; if the full preference on the image is k times the reduced one, G full = G reduced + (T - t)(-log k), top together when the belief is lost; the policy posterior is equal at every common temperature; with both preferences normalizePlan of planPreferenceWith and the dropped wanted facts all held (wc inside c), k = Zred/Zfull, so the shift is (T - t) log(Zfull/Zred); onExample applies this to the separation trial pair; control: without proportional preferences no common shift of the step term exists"
               :not-shown "Z values as numbers (1152 and 576 are from the discovery scratch, not yet Lean); a dropped wanted fact that is absent is outside normalized (wc must lie in the held set c); the pair in onExample shares one habit: equality of habits built independently by buildHabit, and IsCascade agreement under reduce, are unit 8"}
      :unit-8 {:sha "42eb5ff1b4" :file "DarkTower/WarMachine/SituatedFixedBuildHabit.lean" :by "codex-33" :job "invoke-1798575853551-80686-35f6c0ee" :read-by "claude-67 2026-12-29, the whole 149-line file including proofs; seat ran the single-file gate and ten axiom checks, not re-run"
               :declarations ["cascadeAgreement" "good" "goodAgreement" "habitAgreement" "ownPair" "Example.equal" "Example.weights" "Example.missingCascade" "Example.missingWeights" "Example.different" "Example.ownInstance"]
               :says "under Fixed c sq, for every start s and square set k: IsCascade sq (lift c s) k iff IsCascade (reduce of sq) s k (all four fields); so the live good predicate (IsCascade and empty joinings) is equal, buildHabit from the full squares equals buildHabit from the reduced squares for a common base habit, and the full and reduced situated trials each with its own built habit are Paired, which is the input of unit 7's comparison; example: prerequisite held, both habits give the two named policies weight 1; control: prerequisite absent (not Fixed), the full habit gives add-then-hand-over weight 0 and the reduced habit gives it 1, the habits differ"
               :not-shown "both sides share the readers, hidden prior, base habit, temperature and horizons; the preference ratio stays a hypothesis of unit 7; Z values and shifts as numbers (last file)"}
      :unit-9 {:sha "cb5a09c148" :file "DarkTower/WarMachine/SituatedFixedExample.lean" :by "codex-33" :job "invoke-1798576049015-80687-01e42292" :read-by "claude-67 2026-12-29, every statement and the header, proofs skimmed; seat ran the single-file gate and 11 axiom checks, not re-run"
               :declarations ["sizes" "normalizers" "agrees" "three" "shifts" "ownShifts" "pointScore" "reducedValues" "fullValues" "order" "freeSquare" "freeReduced" "missingWanted" "absentPref" "control"]
               :says "on the separation example with one held fixed fact added: Z full = 1152, Z reduced = 576 (12 partial builds, 16 verdict pairs); for every policy, observation sequence and temperature, F equal, posterior equal, full G = reduced G + 2 log 2 at turn 0, + log 2 at turn 1, + 0 at turn 2; the same with each side's own built habit; at turn 0 on the matching snapshot reduced G(pi) = log 576 + (log 288)/2 + (log 144)/2 and G(rho) = 2 log 576, full values 2 log 2 more, G(pi) < G(rho) on both sides; control (wanted fact absent and unyieldable): the absent fact stays absent, the full preference is a positive multiple of the flat one on the reachable slice, and keeping only the attainable wanted fact changes G(rho) - G(pi) by (log 2)/2 against the flat preference"
               :not-shown "the control compares the naive reduced trial with the flat reduced trial; it does not build the full trial with the absent wanted fact and score it"}
      :unit-10 {:sha "dd29a8a06d" :file "DarkTower/AIF/EmbeddedSoftEvidence.lean" :by "codex-33" :job "invoke-1798577093166-80700-16074b62" :why "claude-75's K53: normalizedComparison is stated for hard observations; the plan trial reads a soft finish message through softEndKernel"
               :read-by "claude-67 2026-12-29, the whole file; seat ran the single-file gate and 6 axiom checks, not re-run"
               :declarations ["factor" "lifted" "extra" "transportSoft" "score" "posterior"]
               :says "general trials, not the situated ones. If the full likelihood of each message on image states is a positive state-independent multiple d n of the reduced one, soft beliefs stay aligned, full soft F = reduced soft F + sum of -log d n, gFrom on the soft beliefs shifts by (T - t)(-log k) under the constant-multiple preference condition, and posteriorFrom is equal. A message carried along an embedding with weight 0 elsewhere has factor 1 (lifted); one extra off-image reading z has factor L(i s) z ^ eta z (extra)."
               :not-shown "no instance and no control in this file; the situated corollary for softEndKernel, a non-point example and a concrete off-image control are unit 11 (P-G15-11); not covered by V-LEAN-4"}
      :unit-11 {:sha "7184f875c1" :file "DarkTower/WarMachine/SituatedFixedSoftScores.lean" :by "codex-33" :job "invoke-1798577543181-80709-5d4fc7a1"
               :read-by "claude-67 2026-12-29, every statement, proofs skimmed; seat ran the single-file gate and 10 axiom checks, not re-run"
               :declarations ["finishMap" "liftMsg" "copies" "kernel" "beliefs" "free" "Results" "compare" "comparison" "freeEq" "normalizedComparison" "message" "extraMsg" "onExample" "control" "initialF" "positiveShift"]
               :says "for situated plans Paired along a fixed context c and leak > 0: a soft finish message carried to the lifted finishes with weight 0 elsewhere gives, for every policy, turn and temperature, aligned soft beliefs under softEndKernel, equal soft F, gFrom shifted by (T - t)(-log k) under the constant-multiple preference condition (by (T - t) log(Zfull/Zred) for the normalised wanted-fact preferences), and equal posteriorFrom. Example (the unit 4 pair, message weight 1 on the empty finish and 1/2 on the other, every turn): F equal, G shift (2 - t) log 2, posterior equal, reduced F at turn 0 = -(1/2) log leak. Control: extra weight w > 0 on the full empty finish (off the image) at turn 0 adds exactly -w log leak to full F for every policy and turn, positive for leak < 1; beliefs still aligned and posterior still equal"
               :not-shown "leak = 0; messages that change the weights on image finishes; the example uses the unit 4 pair (one shared habit), not each side's own built habit, though comparison takes any Paired; the off-image reading is at turn 0 only; not third-seat verified"}}
     {:id "G16" :layer "2" :gap "Trial.Stopped takes its test as a parameter and the only plan instance (SituatedBuildRunExists upperTest) holds for every estimate, so it always stops at step 0. claude-67 ruled (2026-12-29, after claude-75's K50; not ruled by Joe) that the plan's test is: one minus the largest entry of the first-state estimate is at most a bound, the bound being its own provisional setting (1/8), not the precision tolerance delta-beta."
      :class "DESIGN" :units 1 :status :done
      :unit-1 {:sha "5fee39a9da" :file "DarkTower/AIF/StopWhenSettled.lean" :by "codex-33" :job "invoke-1798576410115-80693-81cb2326" :read-by "claude-67 2026-12-29, every statement, proofs skimmed; seat ran the single-file gate and 14 axiom checks, not re-run"
               :declarations ["settledWithin" "settledWithin_point" "unsettled_half" "settledWithin_mono" "stop_zero_of_point" "StopExample.firstA" "StopExample.firstB" "StopExample.K50" "StopExample.tests" "StopExample.runA" "StopExample.runB" "StopExample.stops"]
               :says "settledWithin d b: some entry of b is within d of 1; a point estimate is settled for every d >= 0; an estimate with every entry at most 1/2 is not settled for d < 1/2; a Stopped value under this test whose step-0 first-state estimate is a point has stop 0; example A (two states, start 1/2 1/2, soft kernel 1 and 1/9): the first-state estimate is (1/2, 1/2) at step 0, where the test fails, and (9/10, 1/10) at step 1, where it holds, and a Stopped value with stop 1 exists; example B (point start): stop 0; control (K50): with both states sent to the first and uninformative evidence, the current-state estimate at step 1 is (1, 0) but the first-state estimate is still (1/2, 1/2) and the test fails on it"
               :not-shown "example A has horizon 1, so its run ends at the horizon: no example where the test ends a run strictly before the horizon; no situated plan trial is run under this test; the equivalence with the max form was left out; 1/8 is provisional"}}
     {:id "G17" :layer "2-3" :gap "No declaration turned the hole trial's last estimate (verdict x cost cells) into the plan's soft input over Finset V (claude-75's K54, ~/storage/c75/K54/REPORT.md). claude-67 ruled 2026-12-29 (not ruled by Joe): mass on passing cells goes to the finish start-union-want, all other mass and a return go to start."
      :class "DESIGN" :units 2 :status :in-progress
      :unit-1 {:sha "4b7f0479bb" :file "DarkTower/WarMachine/LifecycleHoleAscent.lean" :by "codex-33" :job "invoke-1798577464639-80707-155d3110" :read-by "claude-67 2026-12-29, every statement, proofs skimmed; seat ran the single-file gate and 13 axiom checks, not re-run"
               :declarations ["point" "dest" "holeUp" "returnUp" "laws" "already" "returnPoint" "pointUp" "holeJoin" "joinLaws" "seenUp" "returnedUp" "noVerdictUp" "last" "impossible" "apparatus" "nineStart" "nine" "mixed" "splitMessage"]
               :says "holeUp is a normalised message; holeJoin takes descend from ownStart and the kernel from situatedJoin; from a point estimate on the seen cell the message is the point at the start read from the rows after the step, for a pass, a mismatch, a no-verdict and a return (EnactionOK, NoVerdictOK); A9 example after A1 filled: pass gives the point at {0,1}, mismatch the point at {0}; control: a half-half estimate gives mass 1/2 on two finishes"
               :finding "last: in LifecycleHoleChoice.trial the last estimate is the point on the observed cell exactly when the final policy posterior sums to one. impossible: a medium-cost pass rules out every policy there (attempt allows only a low-cost pass or a high-cost mismatch), so the estimate is zero, not a point. The runtime forecasts use the floored counts (G13), where every cell has positive mass; that case is unit 2."
               :not-shown "no StoppedReadingDeepRunWithHabit witness for the hole trial; no lower carry; the example's row-effect statements use supplied point estimates, and its low-cost mismatch is outside the old trial's support"}
      :unit-2 {:status :stopped :packet "~/storage/c67/packets/P-G17-2.md" :seat "codex-33" :job "invoke-1798577945254-80716-65d2dbb0" :report "~/storage/codex-33/P-G17-2/REPORT.md"
               :finding "no file. The floored counts (LifecycleHoleStartRisk.counts) give Trial U O U 1: the hidden state is the unit, so the last estimate is over three units and cannot feed holeUp, which needs an estimate over the twelve cells. The cell-state trial (Trial O O U 1, identity reading) exists only with the old forecasts (LifecycleHoleChoice.trial). The general statement also needs positive initial evidence: with identity reading, a turn-0 observation of zero initial mass rules out every policy whatever the later forecasts."}
      :unit-3 {:status :dispatched :packet "~/storage/c67/packets/P-G17-3.md" :seat "codex-33" :job "invoke-1798578255244-80724-4fd4a0e3"
               :asks "the cell-state trial built from the floored forecast; point last estimate under full support and positive initial evidence; the medium-cost pass instance; control; posterior agreement with the unit-state trial if it fits"}
      :rulings-for-K54 {:by "claude-67 2026-12-29 20:50Z, answering claude-75's K54 bell; not read by Joe"
                        :pin "after the writer's own lines and fill, the kept plan trial continues with the pin advanced by that one write; any other change ends the kept trial with a record and the next plan turn starts a new trial"
                        :hand-down "exact rational point (:handedFirst at turn 0, the preceding :handedDown after); one lower run per reached turn including turn 0 and the stop, as StoppedReadingDeepRunWithHabit has it"
                        :base-habit "uniform weight 1 over the hole menu, one provisional settings value; a positive descended weight on a unit K2 does not admit refuses the turn (HandedMismatch), never dropped"
                        :wire "handed entries carry <hole id>@<square id>; Observation and NoVerdict lines carry unit=<square id> (futon0 8df64375, 31bd280f)"
                        :ascent "as the gap states; a non-point estimate is refused; the held facts read from the committed file after the step must equal the finish the message points at"
                        :carry "count update and claim update are the whole carry, rate 1; a committed write stands if a later refusal follows, and the kept plan trial ends with the refusal recorded"}}
     {:id "G11" :layer "all" :gap "The 13 rows of the three-layer table have not been checked one for one against the squares drawn at the top of the supplement page."
      :status :done :by "claude-67 2026-12-29T03:24Z"
      :result "The drawing has 14 squares (futon2 scripts/aif_cascade_squares.py:368 LEAN_NAME). 12 match a table row by name. The table's row 6 holds two of the drawing's squares, Starting temperature and Learning rate. Nothing else differs."}]}
   :pathway
   {:written "2026-12-29T02:25Z"
    :joe "2026-12-29: 'we need to get kind of proof that all of the different independent elements are working and proof that they can work together'; the table (wip/aif-three-layers.html) 'is like a guide to what needs to be built ... each square here inside the table is independently testable'"
    :table "13 squares of one step x 3 layers (select the mission, build the cascade, select an action and enact it); cells being filled in ~/storage/c71/GUIDE-1/cells.md"
    :stages
    [{:id :P-a :is "each cell: its Lean definition, the Clojure that computes it, one test that compares the two on the same input, and its live count" :shows "the cell on the page reads absent, built, tested or live"}
     {:id :P-b :is "each wire between squares, and each join between layers: the consumer reads what the producer wrote, with no recomputation" :shows "one test per wire"}
     {:id :P-c :is "one layer run end to end on a live mission under the debugger, stopping at each square with its value: layer 3 first, then 2, then 1" :shows "a stepped run kept under ~/storage with input shas"}
     {:id :P-d :is "the three layers in one run on one live mission (apparatus mission, the unit 'fill A1')" :shows "the run, and the mission file changed by it"}]
    :alignment "as before: the Hazel room and crosswalk per square (wm-lifecycle-click-v1.hz is the one that exists for this path); Lean is the authority, Clojure conforms"
    :order "the survey decides where each layer starts; nothing is rebuilt that the survey finds working on live data"}
   :packets
   {:written "2026-12-29T02:32Z"
    :joe "2026-12-29: 'in effect there is no aligned engine, so all of this needs work'; 'break this down into build packets or at least the sketch of build packets'; done with Hazel: 'point out what is the specification in Lean and indicate what, if any, Clojure exists'; 'hand this whole thing to Codex and have it work through it end to end ... with demos appearing and validation appearing as we go'; 'we may have to leave out the Axolotl stuff'"
    :each-packet-carries ["the Lean declarations it implements" "a Hazel room and crosswalk entry (hazel-lean-crosswalk-v2.edn form)" "the Clojure, with what exists today from ~/storage/c71/GUIDE-1/cells.md" "a test comparing Clojure and Lean values on the same input" "its live count" "the demo named in the row, kept under ~/storage"]
    :not-required "Axolotl verification of the generic engine"
    :squares-are "the numbered rows of wip/aif-three-layers.html"
    :range-limit "until B4 hands one hole down, layer 3 runs only on missions with exactly one eligible attempt: 1 of 28 today (bookkeeping B2)"
    :ledger "every cell of the 13 x 3 table has a row except layer 3 square 11 (nothing sits below the action layer); ledger at ~/storage/c67/wm-cell-ledger.md and on wip/aif-three-layers.html"
    :revised "2026-12-29 after claude-71 read the rows (splits A3, A5, B3, B8, C2, C3; added A0, A4b; B7 moved to layer 3 as A3c; C1 is a discovery)"
    :known-gap "lifecycle_hole_actions ignores Scope: a set-aside hole resolved by an agent would still be offered (claude-67 reading the diff 4545ae894)"
    :rows
    [
     {:id :P1 :layer "3" :squares "1" :builds "read a mission file into its holes" :demo "2 of 28 mission files read" :status :done :at "futon2 6897bc2fd"}
     {:id :P4 :layer "3" :squares "3" :builds "which moves are allowed on each hole" :demo "one attempt on B2; agrees with mathlib4 1465e598ff" :status :done :at "futon2 8fc65b0ca"}
     {:id :P3 :layer "3" :squares "8 9" :builds "G, posterior and selection for attempt or return, on the generic engine" :demo "B2: attempt selected" :status :done :at "futon2 968d544d4"}
     {:id :A0 :layer "3" :squares "wires" :builds "the lifecycle step runs under debugger.clj with a named stop; later rows show their result as a stop" :demo "one stop on the B2 step showing G and the posterior" :status :sketch}
     {:id :A1 :layer "3" :squares "4 5 6" :builds "settings: preference puts a passing check at low cost first (the provisional numbers rate a mismatch at high cost higher)" :demo "the same step on B2 with the corrected numbers" :status :reviewed :job "invoke-1798511667287-79911-34b4a0a0" :seat "codex-62" :base "p3-provisional-step becdd61f7" :branch "a1-lifecycle-preference" :sha "c99c0d7d9" :integration "a12-integrate" :review-job "invoke-1798513149285-79956-96d3643d" :reviewer "codex-23"}
     {:id :A2 :layer "3" :squares "1 7" :builds "the hole enters the calculation: its own belief, read from its record" :demo "two holes with different beliefs give different posteriors" :status :reviewed :job "invoke-1798511668307-79912-60f0cbf2" :seat "codex-33" :base "p3-provisional-step becdd61f7" :branch "a2-hole-belief" :sha "f61bd0744" :integration "a12-integrate" :review-job "invoke-1798513230452-79960-528c8f72" :reviewer "codex-35"}
     {:id :A3a :layer "3" :squares "10" :builds "enaction of an attempt: the work goes to one seat and the check to a different seat" :demo "a job id and a verdict from a second seat, on B2" :status :sketch}
     {:id :A3b :layer "3" :squares "10" :builds "enaction of a return: one question put to the operator, with the cited lines" :demo "the question as sent" :status :sketch}
     {:id :A3c :layer "3" :squares "10" :builds "the move that gives a hole its statement: a proposal and a verdict from another seat (apparatus A4); an action-level unit in Lean (LifecycleClickModelD.lean:23)" :demo "A2 given a statement" :status :sketch :was :B7}
     {:id :A4 :layer "3" :squares "2" :builds "observation: the verdict and the measured token cost become the click record" :demo "the record for the B2 attempt" :status :sketch}
     {:id :A4b :layer "3" :squares "2 7" :builds "the click observation is fed into step 1 of the trial and into its finish; today the trial stops at step 0" :demo "the trial record after one observed step" :status :sketch}
     {:id :A5a :layer "3" :squares "12" :builds "belief updated from the verdict (lifecycle_claim_update.clj:134 computes it)" :demo "the belief before and after" :status :sketch}
     {:id :A5b :layer "3" :squares "12" :builds "the hole heading and record written into the mission file" :demo "the mission file diff" :status :sketch :open "which seat may write into a mission file"}
     {:id :A6 :layer "3" :squares "13" :builds "learning: counts for the check's reliability and the costs updated and kept" :demo "counts before and after" :status :sketch}
     {:id :A7 :layer "3" :squares "all" :builds "layer 3 stepped on B2 under the debugger, one stop per square" :demo "the stepped run, kept with input shas" :status :sketch}
     {:id :B1 :layer "2" :squares "1 3" :builds "hole moves as squares: IF from Needs and state, THEN from the statement" :demo "the squares of the apparatus mission" :status :sketch}
     {:id :B2 :layer "2" :squares "4" :builds "preference as CascadeBuildPlanPreference.lean has it: higher weight when the visible start holds every wanted fact" :demo "the preference for the apparatus mission, or its refusal" :status :sketch
      :reading {:by "claude-67" :at "2026-12-29T19:16Z" :status "provisional; not ruled by Joe" :after "~/storage/c75/K38/REPORT.md"
                :wanted "union of wantOf over the in-scope rows, as LifecyclePlanBoundary missing/report; set-aside rows do not count"
                :unstated "an in-scope row with no Statement has an empty want, which Lean missing counts as met; the runtime refuses the preference (:want-unstated) until every in-scope row has a statement"
                :exits "phase exits are not facts in V and not part of this preference; they are judged outside the work (LifecycleExitStep) and fills change no phase verdict (LifecycleWriteBack)"
                :partial "all or nothing, as the Lean; weights 2 and 1 provisional in the one settings place; the build reports whether the preference separates any two plans on a live mission"
                :visible "a fill is visible at the next plan turn's start (LifecyclePlanBoundary nextStart), not in the turn that finishes it (final_finish_invisible)"}
      :revised "2026-12-29T19:16Z claude-67; was: preference over holes filled and phases exited"}
     {:id :B2b :layer "2" :squares "2" :builds "the plan observation: the start, the cascade so far, a fit verdict and a review verdict (AIF/CascadeBuildSituatedOutcome.lean:21)" :demo "the observation for the apparatus mission" :status :sketch}
     {:id :B2c :layer "2" :squares "5" :builds "the plan habit over policies, and what is handed down from it" :demo "the habit for two starts" :status :sketch}
     {:id :B2d :layer "2" :squares "6" :builds "plan-level settings in the one provisional settings place, taken from the Lean example values" :demo "the settings read by B3a" :status :sketch
      :provisional {:by "claude-67" :at "2026-12-29T19:30Z" :after "~/storage/c75/K41/REPORT.md" :joe "we could set any of these settings ... let's see if we can get it to run at all"
                    :beta2-prior 1 :delta-beta 1/1000 :T2 2 :T1 1 :E0 "uniform over the policies buildHabit allows" :d "uniform over the hidden states"
                    :Q "the generated end (CascadeBuildGeneratedEnd mixEnd over the normalized generated habit); UniformFixture is a test fixture and is not used"
                    :readers "uniform over the three verdict values" :leak 1/10 :plan-learning-rate "none; the plan habit is not learned in this build"}
      :revised "2026-12-29T19:30Z claude-67; was: Lean has no example of these"}
     {:id :B8a :layer "2" :squares "unit" :builds "where a mission pattern record is stored, and the quote check on a mission section (apparatus A1, A2)" :demo "one fitted pattern in the apparatus mission, quotes checked" :status :sketch}
     {:id :B8b :layer "2" :squares "unit" :builds "who judges a fit (apparatus A3)" :demo "a verdict from a judge that did not propose the fit" :status :sketch}
     {:id :B8c :layer "2" :squares "unit" :builds "no pattern fits: the gap recorded and a new pattern written (apparatus A6)" :demo "one recorded gap" :status :sketch}
     {:id :B3a :layer "2" :squares "1 7 8" :builds "the plan-level model, from Lean S1 to S3; says whether it runs on squares with only IF and THEN" :demo "G per cascade; fill A1 first" :status :sketch
      :answers {:if-then-only "claude-67 2026-12-29 (K45 item 8; mine, not ruled by Joe): on supplied inputs the model runs on squares with only IF and THEN; live it does not, because a counting Fit line needs all three citations nonempty (futon0 f42d7bf3), stricter than Lean HoleJointFit, which needs only a nonempty HOWEVER"
                :facts "the model's facts at a pin are the Statement facts of in-scope rows; Lean backing is the G15 row"
                :stop "the plan stops when one minus the largest entry of its first-state estimate is at most :plan :stop-bound (provisional 1/8, own key); Lean backing is the G16 row"}}
     {:id :B3b :layer "2" :squares "9 11" :builds "the situated run record beside the generic one, which hands down a belief and not a habit (Lean S6; ~/storage/codex-64/D-S56/REPORT.md)" :demo "one plan turn with its hand-down" :status :sketch :corrected "2026-12-29T19:36Z claude-67: for the hole trial the plan hands down the habit only and the trial keeps its own start (Lean G14, LifecycleHoleStartHand.lean c65ff03f66); earlier text saying a belief and not a habit is wrong for that trial"}
     {:id :B4 :layer "2" :squares "10 11" :builds "action and hand-down: add a square or hand over one unit with the start" :demo "the unit handed down" :status :sketch}
     {:id :B5 :layer "2" :squares "12" :builds "join: layer 3's last estimate read as evidence that the hole is filled" :demo "the belief after one fill" :status :sketch}
     {:id :B6 :layer "2" :squares "13" :builds "learning over squares" :demo "counts before and after" :status :sketch}
     {:id :B9 :layer "2" :squares "all" :builds "layer 2 stepped on the apparatus mission" :demo "the stepped run" :status :sketch}
     {:id :C1 :layer "1" :squares "2" :builds "discovery only: the reasons 189 of 377 missions are refused by the registry; the count exists" :demo "the count with reasons" :status :sketch :kind :discovery}
     {:id :C2a :layer "1" :squares "3" :mission-grain-reading {:by "claude-67" :at "2026-12-29T18:42Z" :status "provisional; not ruled by Joe" :after "~/storage/c75/K34/REPORT.md (0 of 171 selectable: no mission-level scope, needs, stated or delivered data)" :in-scope "admitted by project-field (171 at futon0 69b24bea)" :needs "the mission file field when one exists; absent reads as no stated need, as Lean reads an absent hole Needs; the count of missions with stated needs is reported with every selection (0 today)" :delivered "from the mission hole table through LifecyclePlanBoundary when the file has breadcrumbs; otherwise not delivered" :link "the R1 link when the mission has exactly one benefit (121); several (45) or none (4, apparatus among them) is unread and the mission gets no score" :pin "the link edge sha256s plus the mission file sha at read time; no link record is pinned to mission bytes, stated as a limit" :expected-live "121 missions scored; none of the 121 has a hole table, so layer 3 has no candidate and the run returns"} :builds "the candidates are the missions the live field admits (SelectionMissionNeeds.lean: in scope, every unstated need has a supplier); the older runner's ways of selecting are not kept (Joe 2026-12-22, quoted in LifecycleUpper.lean)" :demo "the candidates, with how many live missions are admitted and which" :status :sketch :revised "2026-12-29T18:36Z claude-67, after claude-75 asked; was: ways of selecting, carried over from the older runner"}
     {:id :C2b :layer "1" :squares "4" :builds "the benefit reading as the preference (apparatus A7)" :demo "the preference for the live field" :status :sketch}
     {:id :C2c :layer "1" :squares "5" :builds "habit over missions" :demo "the counts" :status :sketch :revised "2026-12-29T18:36Z claude-67; was: habit over ways of selecting"}
     {:id :C2d :layer "1" :squares "6" :builds "selection settings: temperature and rates, one provisional place" :demo "the settings read by C3b" :status :sketch}
     {:id :C3a :layer "1" :squares "1" :builds "the selection model" :demo "the model for the live field" :status :sketch}
     {:id :C3b :layer "1" :squares "7 8 9" :builds "the selection trial (SelectionBenefitScore, SelectionMissionScore, SelectionMissionChoice: posterior over missions by the same rule as layers 2 and 3)" :demo "G per mission" :status :sketch :revised "2026-12-29T18:36Z claude-67; was: G per way of selecting"}
     {:id :C3c :layer "1" :squares "10 11" :builds "the action and its hand-down: the mission hole table" :demo "a mission selected with its reason" :status :sketch}
     {:id :C4 :layer "1" :squares "12 13" :builds "join and learning" :demo "counts before and after" :status :sketch}
     {:id :D1 :layer "all" :squares "wires" :builds "one entry point with named phases; debugger stops show each square's value beside the Lean's" :demo "the entry point run on the apparatus mission" :status :sketch}
     {:id :D2 :layer "all" :squares "all" :builds "three layers in one run: select, build, fill A1" :demo "the run and the mission file it changed" :status :sketch}
     {:id :D3 :layer "all" :squares "A9" :builds "the phase advance when a phase's holes are filled (apparatus A9)" :demo "an exit line written by the run" :status :sketch}]}
   :open-plan
   {:written "2026-12-29T02:51Z"
    :joe "2026-12-29: 'the open plan itself probably needs to have its own alignment layers which aren't strictly pinned to any one of these other dimensions because the open plan is what allows the different dimensions to interoperate with each other'; and the pace at which cascades are constructed is not worked out"
    :rows-on "wip/aif-three-layers.html, section 'The open plan': O1 hole record, O2 pattern record, O3 records to particulars, O4 and O5 hand-downs, O6 and O7 pass-ups, O8 pace, O9 write-back and phase advance"
    :unsettled ["O3: what the plan level's particulars are for a mission; nothing in Lean says" "O2: the form of the pattern record" "O8: the pace; my reading of the Lean is one plan turn per ended action run"]
    :packets-touching ["P1" "B1" "B3b" "B4" "B5" "A5b" "C3c" "C4" "D3"]}
   :deferred [{:hole "A5" :is "old part-worked missions" :by "Joe 2026-12-29"}]}

  ;; --- 0. The plan being followed now (Joe 2026-12-28: "stick to that plan and help me
  ;; follow it via notes in our latest defproject").  Kept by claude-67.  One line per
  ;; step; a step is :done only with a mathlib4 darktower sha that claude-67 has read.
  ;; Detail and reasons: RELEASE-NOTES-wm-spec.md entry 17; design reports under :design.
  :now
  {:updated "2026-12-28T15:16Z"
   :goal "the plan level learns where each action run ended, and the next action run starts there"
   :decided-by-joe ["2026-12-28: the action level passes up its last state estimate, not its first"
                    "2026-12-28: the plan level infers its new situation from that estimate"
                    "2026-12-28: plan state holds a start and a finish situation beside the partial cascade"
                    "2026-12-28: the test that stops an action run early reads the last state too"]
   :not-from-the-literature "Friston 2018 passes up the first-state estimate (refs/friston2018deep.pdf.txt:411, :847); the last-state message and the start/finish pair are the War Machine's own"
   :rule-for-steps "one new Lean file per step; no existing Lean file is edited; each new record ships a two-element instance"
   :design ["~/storage/codex-29/D-UP/REPORT.md" "~/storage/codex-29/D-SIT/REPORT.md" "~/storage/codex-64/D-S56/REPORT.md"]
   :steps
   [{:id :L1 :is "action level passes up its last state" :status :done :at "2f075a647d AIF/LastStateLevel.lean"}
    {:id :L2 :is "the same for an action run that stops early" :status :done :at "40a64afc36 AIF/StoppedLastStateLevel.lean"}
    {:id :S1 :is "plan state (start, finish, partial cascade), the prediction parameter, the transition" :status :done :at "681a07e7ea AIF/CascadeBuildSituatedState.lean"}
    {:id :S2 :is "outcome and likelihood that show the start and the partial cascade, not the finish" :status :done :at "72d046a4b7 AIF/CascadeBuildSituatedOutcome.lean"}
    {:id :S3 :is "the plan-level model built from S1 and S2" :status :done :at "005e55ba51 AIF/CascadeBuildSituatedModel.lean"}
    {:id :S4 :is "the join: hand down the start; read what is passed up as evidence about the finish, with a leak" :status :done :at "cd93a84e25 AIF/SituatedBuildJoin.lean"}
    {:id :S5 :is "the habit handed down depends on each outcome's start" :status :done :at "57006f5b5a WarMachine/CascadeBuildSituatedHabit.lean" :note "proved in general; its fixture's squares have no preconditions, so no example yet where the start changes the habit: that is S5b"}
    {:id :S5b :is "an example where two starts with the same partial cascade give different habits" :status :done :at "1b4a13435a WarMachine/CascadeBuildSituatedHabitWitness.lean"}
    {:id :S6 :is "the open build run over S3, S4 and T1" :status :done :at "f6cc93695c WarMachine/SituatedBuildRun.lean" :note "a new run record beside the existing one: the generic record hands down a belief only, not a habit (~/storage/codex-64/D-S56/REPORT.md)"}
    {:id :S7 :is "predicted snapshot and habit support restated for that run" :status :done :at "b337446163 WarMachine/SituatedBuildRunModel.lean"}
    {:id :S8 :is "action step counts carried over to that run" :status :done :at "f6cc93695c WarMachine/SituatedBuildRun.lean"}
    {:id :T1 :is "an action run that stops early on a test of its last state" :status :done :at "e85fb553c5 AIF/StoppedReading.lean"}
    {:id :E1 :is "such a run exists for a small model" :status :done :at "80c2556f32 WarMachine/SituatedBuildRunExists.lean" :note "both levels stop at step 0 and both stop tests always hold, so this shows the record can be inhabited and nothing more"}
    {:id :E1b :is "a run with one plan turn, where the second prediction uses what the first action run passed up" :status :done :at "813d9668bf WarMachine/SituatedBuildRunOneStep.lean; dae4cd4d43 WarMachine/SituatedEvidenceSensitivity.lean" :note "the run has two action runs and one plan turn; its step-1 prediction is the model's prediction from the first passed-up vector. For a passed-up vector that names one finish, the start handed down next is 10/13 on that finish and 1/13 on each other, whatever the plan turn. Limits: the plan run ends on its length of one turn, not on a stop test; both action runs stop at step 0; the figures are for point vectors, not for the vector this run passes up. Pieces: bf4a07b841, bcc8a9ce60, 2d6a6b706b, 7dc9e0446e, 2bcf905f11"}
    {:id :E2 :is "an example, inside the situated run, of each of the three ways an action run ends"
           :status :done :who "codex-64, codex-29"
           :at "b23cee7a12 WarMachine/SituatedBuildRunActionLengthOne.lean; 6fbd4cc331 WarMachine/SituatedReturnBuildRunReturned.lean"
           :note "Test met: the E1 run. Planned length reached: b23cee7a12 (action run 4286e551b6). Returned: 6fbd4cc331, one plan step and two action runs that both return, the second over the counts learned from the first (c2f20bf0d9); the plan run goes on after the first return. The return is the empty unit, as the design table has it (E-wm-lifecycle-breadcrumbs.md:1276); files that treated unit {1} as the return are kept as lemmas, with the counterexample that showed why (82f5937c64). Limits: the return wins by the handed habit only (scores equal, 9d6dbedfdd); the plan fixture supports one move (506698dbe1); learning rate 0; the operator's answer between runs is not modelled. Chain: 49920f6307 record, e280e2edfb situated record, 821f93c296 8907bfa80f dominance, 340fc61dbd empty-unit weights, ce3fc4f48b action run, eb79e47798 step-1 prediction."}]
   :not-in-this-plan
   ["the plan level's own prediction of where a set of units leads: S1 takes it as a parameter; the mixture over generated policies is not defined"
    "a return to the operator chosen inside the profile: its habit always supports doing nothing, so the return must win on preference"
    "the lifecycle click as an instance of the three-level profile"
    "the supplement page, the Hazel rooms and the Clojure, which follow the Lean once it settles"
                      "fitting library patterns to a mission's reading (Joe 2026-12-28: Clojure, not Lean; futon3a is the prototype; modelled on per-turn pattern retrieval with the agent's ruling; not to be forgotten). Survey of what exists: ~/storage/codex-64/D-FIT/REPORT.md"]
   :closes-at "E2 (Joe 2026-12-28: wrap up the formal specification and move to practicalities; try it on examples). The items under :after-this-plan are not started; the lifecycle item waits on what the trials on real missions show (first trial: ~/storage/codex-64/X-FIT-1/)"
   :after-this-plan [:lifecycle-click-as-profile-instance :joining-evidence :two-G-values :mission-level :lock-revision]}

  ;; --- 1. What Joe asked for on 2026-12-04, before anything else was added. ----------
  ;; Source: E-final-plop-before-next-click.md, "Must be done first", items 1-10.
  ;; "cascades should be processed the way that we described that in this session".
  ;; The page tracks R1..R20 and S1..S6; it has no row for any of these ten.
  :asked
  [{:id :a1  :about :cascades  :kind :lean
    :want "the reading step is stated: concern reading, want recruitment, used-toward, row closure"
    :status :not-traced}
   {:id :a2  :about :cascades  :kind :lean
    :want "the blend (ThreeHalvesBlend and the five modules round it) is joined to R20Step, R20Run, SelectionGOverCascades"
    :status :not-traced}
   {:id :a3  :about :cascades  :kind :lean
    :want "one cascade score: CascadeCoApplyGNovelty.scoreCascadeCoN, with the run certificate restated over it"
    :status :not-traced}
   {:id :a4  :about :cascades  :kind :clojure
    :want "the reading step runs on the click path after selection, each file naming its Lean module"
    :files [concern_reading want_recruitment want_recruitment_reading]
    :status :not-traced}
   {:id :a5  :about :cascades  :kind :deletion
    :want "the judge, its scorers (cascade_shape_g, wm/cascade_decision) and the September loader (cascade_sources) are off the click path"
    :status :open
    :evidence "cascade-sources/load-declared is still the loader of the declared cascades (claude-11 called it on main 2026-12-12 21:12Z; flight_driver, cascade_proposals and candidate_derivations name it)"
    :note "the judge part is reported deleted (box S6, 2026-12-09), not traced"}
   {:id :a6  :about :cascades  :kind :run-time-check
    :want "the cascade executed is the one the reading step produced; the score used is the port of the one Lean score"
    :status :not-traced}
   {:id :a7  :about :selection :kind :lean
    :want "belowMass is stated for an item with several linked benefits (D24)"
    :status :not-traced}
   {:id :a8  :about :selection :kind :clojure
    :want "admission per the 12-04 rulings; run-time check that no closed item is in the admitted field"
    :status :not-traced}
   {:id :a9  :about :selection :kind :clojure
    :want "one retry when the benefit read answers refused on a passing store-read failure"
    :status :not-traced}
   {:id :a10 :about :selection :kind :fixture
    :want "nothing is dispatched before the stop-after-selection breakpoint"
    :status :not-traced}]

  ;; --- 2. The boxes, as the page's own rule colours them today. ----------------------
  ;; met = Lean matches code a click reaches, the choice reads it, no open item.
  ;; Read from wip/wm-lean-supplement-graph.svg, 2026-12-12 21:00Z.  5 of 28 met.
  :boxes
  {:met                   [S2 S3 S4 S5 S6]
   :lean-matches-not-met  [R1 R4 R5 R6 R10 R12 R13 R14 R16 R19 R20 cascade-scoring novelty]
   :no-lean-on-click-path [R2 R3 R7 R8 R9 R11 R15 R17 R18 S1]
   :also-need-click-data  [R5 R8 R12]}

  ;; --- 2a-0. No precomputed cascades (Joe 2026-12-13). ------------------------------
  ;; "If there are six predetermined ones then this is a facade over task-selection."
  :no-precomputed-cascades
  {:found   "futon3/library/task-selection/executable-steps.edn: 11 hand-written cascades as step lists
             (6 runnable, 5 marked not executable); outer_menu.clj and outer_select.clj read it"
   :wanted  "candidate cascades are constructed at the time of choice from the patterns of the library,
             fitted as double squares and joined at corners; the same construction at task selection
             and at task execution, over any library"
   :in-the-lean "Turn.lean takes every sequence of actions as a candidate policy; it has no list of
                 admitted cascades"
   :refined "Joe 2026-12-13: the step file is a facade in the programming sense, a simple interface to
             task selection, and it succeeds as one; the problem is that it is a stub not yet replaced by
             the real thing. Task selection is a special case of cascade construction."
   :construction-library "futon3/library/cascade-construction/ (12 patterns, 2026-09-17); its README says
             the War Machine has no model of construction and gives state = the partial cascade,
             actions = the construction moves; order-by-what-each-step-needs is the joining rule and
             hand-over-when-acting-is-worth-more the stopping rule"
   :status  :not-built}

  ;; --- 2a-1. What a click is (Joe 2026-12-13). ---------------------------------------
  :click
  {:is "a selection of a task, followed by execution of the task, followed by any learning or update
        that happens post selection (Joe's words)"
   :rejected "'a trial is three clicks' (supplement page, R14 row, claude-11): not Joe's; 'trials are an
              implementation detail (part of the AIF terminology) ... clicks depend on trials, not the
              other way around'"
   :in-the-lean "one outer trial: observe, select a task, the inner trial as the execution, observe how
                 it went, learn. The trial length is a parameter of the Lean; no number is fixed."
   :lean-correction "done 2026-12-13, mathlib4 c15/aif-turn 598445656a: a trial of T actions reads T+1
                 observations, so a click with one selection learns from how that selection went"
   :library-size "not a concern now (Joe): G is a bounded computation and an approximation; futon3a may
                  later assist query and construction"}

  ;; --- 2a. The build plan (Joe and claude-15, agreed 2026-12-13). ----------------------
  ;; This is the order of work.  :stages and :before-first-click below are claude-11's
  ;; earlier plans, kept as the record; where they disagree with this, this one holds.
  ;; No click before stage 5.  Stages 1 to 3 change no Clojure.
;; Joe 2026-12-13: "let's see if we can find a way to join our defproject with this formal object. Any
  ;; remaining Lean or data changes in the defproject should now provide a queue or funnel for things to
  ;; upgrade this diagram ... I'd like to start moving items off the defproject and into the formal model +
  ;; data specification where that makes sense (again, this doesn't implicate writing any Clojure yet
  ;; until we've flowed the formal backlog out of the defproject). ... the concept of 'aligned clojure' is
  ;; somewhat underspecified, but the concept of 'run-time certificates' is pretty robust: Lean should be
  ;; able to verify that when the Clojure runs, its functioning conforms to the Lean model, which means
  ;; that the data structures/shapes need to be verifiable in Lean and therefore also specified in Lean
  ;; to a suitable level. The November replays are in this regard only indicative, not definitive."
  ;;
  ;; The formal object is the drawing of one step of a trial read from the Lean (section 0 of
  ;; wip/aif-cascade-squares.html; squares in scripts/aif_cascade_squares.py LEAN_NAME; proved a cascade in
  ;; mathlib4 DarkTower/AIF/CascadeOfSquaresLeanTurn.lean). Each item below names the squares it would
  ;; change. The page shows the queue beside the drawing, read from here. An item leaves this list when
  ;; it is stated in Lean (model) or its shape is specified in Lean (data); the entry then keeps only
  ;; :state and :where. Kinds: :model changes a square or a wire; :data is the shape of what a square
  ;; yields, for run-time certificates; :proof changes nothing drawn; :decision needs Joe.
  :diagram-queue
  ;; Joe 2026-12-13: "clarify the meaning of 'partly' so that we have 1/2 or 2/3 or whatever and we can
  ;; work through the bullet points accordingly." Each item has a list of criteria; :done is true only
  ;; when :where names what meets it. An item's state is the count done of the count listed. An item
  ;; is closed when all are done. Items are worked one at a time with claude-11 and Joe; :working-on
  ;; names the current one. The criteria are claude-15's unless :criteria-by says otherwise.
  [
   {:id :DQ1 :kind :model :squares [OBS MODEL PREF G LEARN]
    :is "several kinds of outcome and several state factors"
    :criteria
    [{:done true :c "the kinds index the observation, the likelihood and the preference; the product likelihood is a model that Turn applies to" :where "Modalities.lean: Modal, joint_sum, Modal.whole"}
     {:done true :c "ambiguity splits by kind; risk is the per-kind sum plus the total correlation" :where "Modalities.lean: ambiguity_whole, risk_split, totalCorrelation_nonneg"}
     {:done true :c "state factors: per-factor transitions and first state; prediction from a product start stays a product" :where "Modalities.lean: Factored, rolloutState_forward"}
     {:done true :c "the risk-plus-ambiguity part of G on the whole observation equals the sum over steps of the per-kind terms plus the total correlation (reworded after r13 Q4: it was \"the trial's G\")" :where "Modalities.lean: stepTerm_whole, horizonEFE_whole, planningModel_whole (stated for the risk-plus-ambiguity part that Trial.expectedFreeEnergy calls; no Trial over the whole observation is constructed)"}
     {:done true :c "learning keeps one count table per kind, with a prior per kind: each step adds the rate times (the kind's outcome with the smoothed state estimate); preference counts per kind likewise; growth of totals stated with the estimate's mass; and a line saying per-kind counts are a different prior from one table over whole observations" :where "ModalLearning.lean: KindCounts, likelihood, preference, learn, learn_a_total, learn_c_total, and the header (Declared). The state estimate is a parameter there, meant to be Trial.softStateEstimate; it is not yet tied to a Trial over whole observations"}
     {:done true :from "r14 Q2" :c "the trial that per-kind counts give (likelihood the product over kinds, preference the product of per-kind preferences, novelty the per-kind sum), and learning with the state estimate that trial's own smoothed estimate and each kind's outcome vector the observed outcome" :where "ModalLearning.lean: KindCounts.trial, learnTrial, learnTrial_a_total"}
     {:done true :c "novelty on the whole observation is the sum of per-kind terms, proved (it has no extra term, unlike risk); needs the criterion above first" :where "ModalLearning.lean: novelty, noveltyWhole, novelty_whole (on the body of Trial.noveltyStep with a belief in place of the rolled-out state; the Trial-level form is the next criterion)"}
     {:done true :from "r13 Q4" :c "for a trial over the whole observation with the preference the product of per-kind preferences, Trial.expectedFreeEnergy equals the sum over steps of the per-kind risks and ambiguities plus the total correlation, less the per-kind novelties; needs the two criteria above and Turn's preference positive (DQ11)" :joe "2026-12-13: at the formal level the answer is \"yes, we want this\"" :where "ModalLearning.lean: KindCounts.trial_expectedFreeEnergy. Proved for the trial read from per-kind counts, whose preference is positive because it is read from positive counts; so it did not need Turn's preference changed (that stays a DQ11 criterion)"}
     {:done true :from "Joe 2026-12-13 (kinds extensible); r14 Q4, r15 Q5" :c "conservativity, general form: where a second trial's likelihood is the first's read through a map of outcomes and multiplied by a positive number that does not depend on the state, with the same transitions, first-state belief, habit and starting temperature, (1) the beliefs under every policy are equal" :where "ScaledLikelihood.lean: ReadsThrough, ReadsThrough.beliefUnder_eq"}
     {:done true :from "Joe 2026-12-13 (kinds extensible); r14 Q4, r15 Q5" :c "conservativity (2): F differs by a constant that does not mention the policy" :where "ScaledLikelihood.lean: ReadsThrough.stepFreeEnergy_eq, freeEnergy_eq"}
     {:done true :from "Joe 2026-12-13 (kinds extensible); r14 Q4, r15 Q5" :c "conservativity (4): where G also differs by a constant that does not mention the policy, the posterior and the prior over policies are equal at every temperature, and the same actions are selected" :where "ScaledLikelihood.lean: extendedPolicyWeight_shift, extendedPolicyPosterior_shift, ReadsThrough.policyPosterior_eq, policyPrior_eq, selects_iff"}
     {:done true :from "Joe 2026-12-13 (kinds extensible); r14 Q4, r15 Q5" :c "conservativity (5): a turn yields the same temperature and action (the precision equation has the same roots)" :where "ScaledLikelihood.lean: PrecisionExists.sum_sub_mul_shift, ReadsThrough.precisionError_eq, yields_iff (general form, where G differs by a constant)"}
     {:done true :from "Joe 2026-12-13 (kinds extensible); r14 Q4, r15 Q5" :c "conservativity (3), for the trial from per-kind counts with one more kind whose counts do not depend on the state: it is an instance of the general form, and its G differs by a constant that mentions neither policy nor belief (the total correlation does not grow)" :where "AddKind.lean: AddKind, KindCounts.addFlat, readsThrough_addFlat, addFlat_totalCorrelation, addFlat_step, expectedFreeEnergy_addFlat; with policyPosterior_addFlat and yields_addFlat as the instances of (4) and (5)"}
     {:done true :from "Joe 2026-12-13 (kinds extensible); r14 Q4, r15 Q5" :c "conservativity (6): a run of the larger trial restricts to a run of the smaller with the same state estimate (needs the scaled-likelihood statement for smoothing and for soft beliefs, r16 Q1)" :where "ScaledLikelihood.lean: Smoothing.smoothed_scaled, ReadsThrough.softSmoothedMass_eq, restrictRun, stateEstimate_restrictRun; AddKind.lean: restrictFlat, stateEstimate_restrictFlat"}
     {:done true :from "Joe 2026-12-13 (kinds extensible); r14 Q4, r15 Q5" :c "conservativity (7): the other kinds learn the same counts" :where "AddKind.lean: learnTrial_addFlat_a, learnTrial_addFlat_c"}
     {:done true :from "r15 Q5" :c "the contrast for DQ2: under the average over kinds, adding such a kind multiplies the rest of G by M/(M+1) and adds a constant, so the choice becomes less decisive; conservativity fails there" :where "AddKind.lean: kindAverageG_addFlat"}
     {:done true :c "the link between levels is per lower factor, at most one upper kind each; a factor that is not linked starts from its own first-state belief; what goes up is each linked factor's marginal, so correlation between lower factors is not passed up, declared" :where "FactorLink.lean: FactorLink, descend, descend_of_not_linked, descendJoint_sum, marginal, ascend, ascend_congr, ascend_prodMass; not yet used by DeepTrial.DeepRun"}
     {:done true :from "r15 Q3" :c "at most one lower factor per upper kind as well, so that what a kind receives from below is one outcome vector; the note on several factors per kind corrected (the reference overwrites, it does not multiply), and the reference's overwrite named as what is excluded" :where "FactorLink.lean: FactorLink.inj, ascend_unique, ascendKind, ascendKind_of_linked; header (Declared)"}
     {:done true :from "r15 Q3" :c "descent tied to the upper level: the predicted outcome of each kind is the upper belief through that kind's likelihood, and is the kind's marginal of the predicted whole observation, proved; ascent tied to the lower level: a lower run over the factors that starts from the descended belief, and passes up its estimate of its first state" :where "FactorLink.lean: marginal_predJoint, descendFrom, descendFrom_joint_sum, lowerTrial, ascendRun"}
     {:done true :from "r16 Q4" :c "in the lower trial under the upper belief, a factor that is not linked starts from its marginal of that trial's own first-state belief, not from a freely given one" :where "FactorLink.lean: lowerTrial"}
     {:done true :from "r16 Q2" :c "the precision statement says why it holds: G is computed from the same belief as F, so a policy with infinite F has infinite G" :where "ScaledLikelihood.lean: docstring of PrecisionExists.sum_sub_mul_shift"}
     {:done true :from "r15 Q1" :c "declared in ModalLearning: in the trial from per-kind counts the transitions, first-state belief and habit are given and not learned there, and the given model's own likelihood is unused" :where "ModalLearning.lean header"}
     {:done true :c "the header leaves the choice of form for several kinds open, and gives the sign of the paper's per-factor F correctly" :where "Modalities.lean after claude-11's r12 findings"}
     {:done true :c "read by claude-11 with no open finding" :where "r17 (2026-12-13), at mathlib4 c15/aif-turn f4a150b165: no open finding on DQ1 in Modalities, ModalLearning, FactorLink, ScaledLikelihood or AddKind; what remains is recorded under DQ3, DQ11 and DQ14. Earlier readings: r11 to r16"}]
    :criteria-by "claude-15, amended by claude-11 (whistle r12)"}
   {:id :DQ2 :kind :decision :squares [G POST TEMP0]
    :is "how much several kinds weigh: each kind counts in full (G for the whole observation), and a kind is made to count less by a precision on its likelihood (Parr 2022 eqs B.13 to B.20), not by dividing by the number of kinds"
    :criteria
    [{:done true :c "the question written as a design pattern against a run record" :where "futon3 library/aif/how-much-several-kinds-of-outcome-weigh.flexiarg"}
     {:done true :c "both forms stated in Lean with the relation between them" :where "Modalities.lean: kindAverageG, wholeG, wholeG_eq"}
     {:done true :from "r18 Q3" :c "declared as a remark, not proved: dividing G by the number of kinds corresponds to multiplying the starting temperature by it (argument checked by claude-11, r12); kindAverageG_addFlat shows the scaling in one case. Was: a proof of the correspondence of roots, no longer needed since the average is not adopted" :where "LikelihoodPrecision.lean header (Declared)"}
     {:done true :c "Joe's answer: should a choice that watches more kinds start out less decisive?" :case "AddKind.lean kindAverageG_addFlat against expectedFreeEnergy_addFlat: a kind that says nothing about the state changes nothing under G for the whole observation, and under the average over kinds shrinks every difference between policies by M/(M+1). It does not say which form is right, and part of the shrinkage may be absorbed where the temperature is solved from the precision equation (claude-11, r17 Q4)" :where "Joe 2026-12-13, after the worked example and the cue-combination and dilution-effect grounding: \"I think B.13 to B.15 is the right answer; I wasn't fishing for that but it sounds very suitable\". Read as: no division by the number of kinds; the weight of a kind is its likelihood precision"}
     {:done true :from "Joe 2026-12-13" :c "the likelihood with a precision stated in Lean: each entry raised to the precision and renormalised over outcomes (B.17, B.18); it is again a likelihood per kind, so everything proved for several kinds holds of it; at precision one it is the likelihood itself; at precision zero it does not depend on the state" :where "LikelihoodPrecision.lean: Modal.partition, partition_pos, temper, temper_one, temper_zero, temper_zero_const"}
     {:done true :from "Joe 2026-12-13" :c "the precision's prior rate, its expected value as one over the rate (B.14, B.15), and the update of the rate from the outcomes expected under the precise likelihood against those observed (B.19), stated as the book prints them; where the printed update differs from the derivative of the book's own F, the difference is recorded" :where "LikelihoodPrecision.lean: temperedOutcome, precisionRate, PrecisionSettled; header (Declared) records the difference from the derivative of B.17"}
     {:done true :from "Joe 2026-12-13" :c "declared: the book has one kind of outcome and one precision per state; which index the War Machine's precisions carry (per kind, per state, or both) is open, and the Lean form allows both" :where "LikelihoodPrecision.lean header; the precision is indexed by kind and state"}
     {:done true :from "r18 Q3" :c "declared: a settled precision need not exist; a run of well-predicted outcomes with a small prior rate drives the rate to zero or below, so the rate needs a floor or the gradient form with a stopping rule (B.20)" :where "LikelihoodPrecision.lean header (Declared)"}
     {:done true :c "the pattern how-much-several-kinds-of-outcome-weigh updated with the answer and its grounding (cue combination adds evidence; the dilution effect is what averaging reproduces)" :where "futon3 library/aif/how-much-several-kinds-of-outcome-weigh.flexiarg"}
     {:done true :from "r18 Q2" :c "the update of the rate is specified as the derivative of the book's F (each step's term weighted by the belief in that state, the expectation taken in that state), and the printed B.19 is stated beside it; proved: they agree at the entry of a state that is certain, and the printed form also moves the precision of states the agent is sure it is not in. Joe to confirm, since this departs from a printed equation (precedent: novelty in Turn, eq. 42 against eq. 58)" :so-far "in Lean: precisionRate (derivative), precisionRatePrinted (B.19), precisionRate_eq_printed_of_certain, precisionRate_of_certain_ne. Open only on Joe confirming the departure from the printed equation" :where "Joe 2026-12-13: \"I'm happy to follow the 'repaired literature' (we can include a comment or footnote mentioning that we have corrected an inconsistency)\". LikelihoodPrecision.lean: precisionRate, with the correction noted in the header and at the definition"}
     {:done true :from "r18 Q2" :c "the belief that enters the update is named: the belief about each step averaged over policies" :where "LikelihoodPrecision.lean header (Declared); it is a parameter of precisionRate, not yet tied to a Trial"}
     {:done true :from "r18 Q1" :c "declared: at precision zero a zero entry of the likelihood becomes uniform (the book's form is undefined there); and the reference code's zeta is a different thing (its window for pruning policies), the code having no likelihood precision" :where "LikelihoodPrecision.lean header (Declared)"}
     {:done true :from "r18 Q4" :c "the trial from per-kind counts with a precision: the likelihood is the precise one, novelty and learning stay on the counts (declared as a choice the literature leaves open); at precision one it is the trial without" :where "LikelihoodPrecision.lean: KindCounts.trialζ, trialζ_one, Modal.temper_eq_self"}
     {:done true :from "r18 Q4" :c "the header says what a kind at precision zero changes: no belief and no F beyond a constant; the choice is unchanged only if its novelty does not vary with the belief, since novelty stays on the counts" :where "LikelihoodPrecision.lean header, first list"}
     {:done true :from "r18 Q4" :c "Joe's word: when a kind is muted, should the machine still explore it (novelty kept on the counts) or not (novelty muted with it)?" :where "Joe 2026-12-13: \"giving it a chance of being explored seems fair. If we really want it gone we can delete it.\" So novelty stays on the counts (KindCounts.trialζ), and removing a kind is the way to stop the machine attending to it"}
     {:done true :c "the declared reductions (DQ13) no longer list the likelihood precision as left out" :where "Turn.lean header; :declared-reductions; DQ13 :is"}
     {:done true :from "r19 Q4" :c "the precision module's header claims only what the Lean shows: conservativity applies to a muted kind through the scaled-likelihood statements for beliefs and F, the instance not stated; the choice is unchanged where the muted kind's novelty does not vary with the belief and can change otherwise; the derivative is worked by hand, not proved" :where "LikelihoodPrecision.lean header and the docstring of precisionRate, mathlib4 30c9441388"}
     {:done true :c "read by claude-11 with no open finding" :where "r19 (2026-12-13): every r18 finding met; no open finding once three header sentences were reworded, done at mathlib4 30c9441388 in the words r19 gave. Leftovers recorded under DQ11, DQ14 and DQ15"}]}
   {:id :DQ3 :kind :model :squares [HAND OBS]
    :is "more than two levels: every level is a run to the level above"
    :criteria
    [{:done true :c "written as a design pattern" :where "futon3 library/aif/each-level-is-a-run-to-the-level-above.flexiarg"}
     {:done true :c "two levels stated in the literature's form" :where "DeepTrial.lean: DeepRun"}
     {:done true :c "an interface for a lower run: what is handed down and the carried state in; a first-state estimate and the carried state out" :design "r20 Q1: what is handed down is a structure holding the first-state belief, with room for preference and habit later; no F, evidence or action in the interface (those belong to the record, DQ11); the state type stays general, factors enter through the join; a run reports its own steps and the number of bottom-level steps" :where "Levels.lean: HandedDown, Level"}
     {:done true :from "r20" :c "the join between two levels is generic: a descent from the upper prediction to the lower first-state belief, and a reading of the lower estimate as the upper level's soft input with its kernel; the one-kind link and the per-factor link with the per-kind reading are both instances" :where "Levels.lean: Join, Link.join, DeepRunOver, DeepRun.toOver, DeepRunOver.toDeepRun; LevelsKinds.lean: FactorLink.join"}
     {:done true :from "r21 Q5" :c "a factor that is not linked starts from the lower level's own first-state belief, as the reference and FactorLink.lowerTrial have it: a level offers its own first-state belief, and the join's descent takes it" :where "Levels.lean: Level.prior, Join.descend, Join.hand, DeepRunOver.run; LevelsKinds.lean: FactorLink.join"}
     {:done true :from "r21 Q5" :c "the docstring of the one-kind upper level's learning says it is as DeepRun.learnUpper, not that it is it" :where "Levels.lean: Upper.ofCounts"}
     {:done true :from "r20 Q1" :c "declared: preference and habit are not handed down (the reference hands them down; the papers read state only the first-state belief); what is carried between runs is counts only (the reference's update between lower trials was not in our copy)" :where "Levels.lean header (Declared)"}
     {:done true :c "a plain trial satisfies the interface" :where "Levels.lean: Level.ofTrial"}
     {:done true :c "a two-level run satisfies the interface; what is passed up is the smoothed first-state estimate per linked factor (needs DQ1) and the length run (needs DQ4); the belief that descends is the upper level's prior at the step whose outcome the lower run produces, not its posterior after it (r16 Q4)" :where "Levels.lean: Upper, Upper.ofCounts, Level.stack (the estimate is the upper trial's softStateEstimate about its step 0); this is proved for the one-kind upper level; for several kinds and factors the join exists (FactorLink.join, softLikelihood_join) and the per-kind upper level is listed under DQ14 (r21 Q4); steps and totalSteps are reported, with fixed lengths (a run that ends on a condition is DQ4)"}
     {:done true :from "r20 Q3 F" :c "proved: what is predicted for a step, and so handed down, does not depend on what is passed up at that step or later; the statement compares two runs that agree only before the step, in what was passed up and in the results of their turns (r21: the first form asked the results of all turns to be equal, which fails exactly where the statement applies)" :where "Levels.lean: Trial.softBeliefUnder_congr_upTo, softFreeEnergy_congr_upTo, predictedStateAt_congr_before, predictedOutcomeAt_congr_before, DeepRunOver.predicted_congr_before"}
     {:done true :from "r20 Q2" :c "declared: a level whose first-state belief is handed down still learns its own first-state counts and never reads them; an upper kind with no linked factor reads nothing from below" :where "Levels.lean and LevelsKinds.lean headers (Declared); FactorLink.upKind_of_not_linked"}
     {:done true :c "any depth, by induction over the interface, as its own statement" :design "r20 Q3 E: stacking sends a level to a level; a tower with the same types at every level; and a theorem that uses the induction: with fixed lengths, a run of a tower of n+1 levels takes (T+1)^(n+1) bottom-level steps" :where "Levels.lean: Level.stack, Level.tower, Level.tower_totalSteps, Level.tower_steps"}
     {:done true :from "r12 Q6" :c "the link between levels drawn as a source in the Lean-derived drawing, with wires to what is handed down, to learning and to the observation (the upper level reads what is passed up through it; r20 Q3 H), and what is handed down kept apart from the action" :where "futon2 scripts/aif_cascade_squares.py LEAN_WIRES (LINK to HAND, BELIEF and LEARN); mathlib4 CascadeOfSquaresLeanTurn.lean regenerated: 14 squares, 32 joinings, a cascade settling in 5 rounds"}
     {:done true :from "r12 Q6" :c "in the Lean-derived drawing, what is handed down also takes the transitions and the policies; learning takes the smoothed beliefs over the trial and the final posterior, with the policies and the model; what is handed down is drawn as passing between levels" :where "futon2 scripts/aif_cascade_squares.py LEAN_WIRES; mathlib4 d1ede2c7a7 CascadeOfSquaresLeanTurn.lean (changed before the criterion was written)"}
     {:done true :from "r12 Q6" :c "learning's wires also show the learning rate and, at the upper level, the link" :where "the same: RATE to LEARN, LINK to LEARN"}
     {:done true :from "r15 Q5" :c "the upper level reads the per-kind outcome vectors passed up: its likelihood of them is the product over kinds of each vector through that kind's likelihood, and at point masses this is the likelihood of the whole observation (without this the vectors sent up by FactorLink have nothing that reads them)" :where "LevelsKinds.lean: Modal.softJoint, softJoint_point, meanJoint, meanJoint_point, FactorLink.softLikelihood_join"}
     {:done true :c "read by claude-11 with no open finding" :where "r22 (2026-12-13) at mathlib4 96b129ac4c: all three r21 findings met, no open finding; leftovers named under DQ4, DQ9 and DQ14. One nit left: the docstring of join_descend_of_not_linked mentions a product over factors that the theorem does not need"}]}
   {:id :DQ4 :kind :model :squares [BELIEF HAND LEARN PREF]
    :is "a lower run ends on a condition, with the planned length as an upper bound"
    :criteria
    [{:done true :c "written as a design pattern" :where "futon3 library/aif/a-lower-run-ends-when-the-question-from-above-is-answered.flexiarg"}
     {:done true :c "a stopping test on the estimate that would be passed up, read on the linked factors only (needs DQ1); whether it uses the joint uncertainty or the sum over factors is declared; the threshold is a field of the model; the run's length is the first step where it holds, else the planned length; what is passed up is the estimate at that step" :where "mathlib4 c15/aif-turn 597e40f164, Stopping.lean: Trial.Stopped (stop, not_before, met), Stopped.estimate, Stopped.stop_le_of_test; the test, and so the threshold, is an argument of the level's constructor (Level.ofStoppingTrial, Level.stackStopping), as the reference's chi is set once per level; it is not a field of Trial or of the counts (r24); entropyAtMost (the paper's test) and FactorLink.entropyAtMost (the sum over linked factors of the entropy of each marginal, declared as the reference's form, not the joint)"}
     {:done true :c "no action at the step where it stops; learning covers the steps run" :where "mathlib4 c15/aif-turn 597e40f164, Stopping.lean: Stopped.turn (results only for steps before stop), Stopped.stopTemperature; Concentrations.learnSoftUpTo, learnFromStopped, learnSoftUpTo_zero_b; StoppingUpper.learn"}
     {:done true :c "proved: when it stops, the estimate passed up meets the test" :where "mathlib4 c15/aif-turn 597e40f164, Stopping.lean: Stopped.test_estimate, Level.ofStoppingTrial_test, StoppedDeepRunOver.test_estimate"}
     {:done true :from "r22" :c "the count of bottom-level steps in a tower (Level.tower_totalSteps) restated as an upper bound, since a run that ends on a condition takes fewer" :where "mathlib4 c15/aif-turn 597e40f164, Stopping.lean: Level.stackStopping_totalSteps_le, Level.towerStopping_totalSteps_le; Level.towerStopping_never_totalSteps (the exact count when the test never holds)"}
     {:done true :c "a preference that depends on the step says where it counts from" :where "mathlib4 c15/aif-turn 597e40f164, Stopping.lean: header (Declared): it counts from the start of the trial (Turn: C.shift t); G rolls out to the planned length; an end-anchored preference cannot be stated; no Turn change"}
     {:done true :from "r23" :design "r23 (design agreed before any Lean): the end-of-trial quantities are restated as read at a step n, in the soft form, so that a run with hard observations and a run over a lower level share them; the posterior that averages the estimate at the stopping step is that turn's posterior at its settled temperature, G for the planned remaining steps included, as the reference (u(:,t) is formed before T is set to t); the test is a parameter" :c "the temperature at the stopping step follows one rule for every step: proved, precision is settled at the last step T exactly at the prior temperature (G is 0 there), so the end-of-trial posterior is the posterior at the settled temperature and a stopped run records a settled temperature at every step up to and including stop" :where "mathlib4 c15/aif-turn 597e40f164, Stopping.lean: Trial.gFrom_last_toReal, Trial.settledFrom_last_iff, Stopped.settled, Stopped.stopTemperature_of_last"}
     {:done true :from "r23" :c "at the stopping step a temperature is recorded and no action: the record of the stopping step is not a turn's result with an unused action" :where "mathlib4 c15/aif-turn 597e40f164, Stopping.lean: Trial.Stopped; StoppedDeepRunOver.predicted_eq is stated for every filling-in of the turns not taken (Stopped.Agrees)"}
     {:done true :from "r23" :c "the stopped forms are the general ones: a run of a trial is a stopped run under a test that never holds, both ways; a run over a lower level likewise, both ways; and under these maps the stopped stack of two levels agrees with Level.stack on the estimate, the bottom-level steps and the carried state" :where "mathlib4 c15/aif-turn 597e40f164, Stopping.lean: TrialRun.toStopped, StoppedRun.toTrialRun, toStopped_estimate, toTrialRun_estimate, learnFromStopped_toStopped, learnFrom_toTrialRun; DeepRunOver.toStopped, StoppedDeepRunOver.toOver, StoppingUpper.toUpper, ofCounts_toUpper, Level.stackStopping_toStopped_estimate/_totalSteps/_next, Level.stack_toOver_estimate/_totalSteps/_next"}
     {:done true :from "claude-15, with r23" :c "proved: the estimate at a step, and so the test and what is passed up, reads only what was read up to that step; a stopped run over a lower level uses no value passed up after it stopped" :where "mathlib4 c15/aif-turn 597e40f164, Stopping.lean: Smoothing.fwd_congr_upTo, bwd_congr_upTo, smoothed_congr_upTo, Trial.softStateEstimateUpTo_congr_upTo, Stopped.estimate_congr, StoppedDeepRunOver.estimate_congr"}
     {:done true :from "r23" :c "declared: transition counts use the posterior over policies at the stopping step throughout (Da Costa et al. 2020 eq. 32), where the reference weights each transition by the posterior at that transition's own step; a preference that depends on the step is not learned from counts (the counts have one column; the reference learns only the columns up to the stop); the factors the test reads are the linked ones, as the reference fills them; at or below the threshold follows the paper, the code tests strictly below; 0 log 0 is 0 where the reference puts a floor under the logarithm; only a level with a level above it has the test" :where "mathlib4 c15/aif-turn 597e40f164, Stopping.lean: header (Declared); reference lines checked against the file (posterior :963, estimate :992, test :1017, b :1139, e :1174)"}
     {:done true :from "r24 Q2" :c "proved: learning from the steps run reads nothing after the stop, in what was read and in the outcome vectors; so learning from a stopped run with hard observations is the same for any two records of observations that agree up to the stop (the record of observations is not cut off at the stop, and the estimates inside learning read it)" :where "mathlib4 c15/aif-turn e31f9e049a, Stopping.lean: Concentrations.learnSoftUpTo_congr_upTo, learnFromStopped_congr"}
     {:done true :c "read by claude-11 with no open finding" :where "r25 (2026-12-13) at mathlib4 e31f9e049a: the r24 finding met, no open finding; design r23, reading r24. Leftovers under DQ11 (the record of a stopped run) and DQ14 (the stopping form of the per-kind upper level); the G declaration under DQ9"}]}
   {:id :DQ5 :kind :model :squares [OBS LEARN]
    :is "what a finished run sends back is one observation in the kinds the choice predicted over"
    :criteria
    [{:done true :c "written as a design pattern" :where "futon3 library/aif/what-a-finished-run-sends-back.flexiarg"}
     {:done true :c "in Lean all learning is a function of the observations and the policy followed" :where "TrialLearning.lean: learnSoft"}
     {:done true :c "traced in the code (read only): what the next click does with the previous run's outcome" :where "holes/labs/wm-contract/dq5-trace-previous-run-outcome.md (futon2 a684ceb85)"}
     {:done true :c "the observation each level receives from below named as a type; 'could not say' is an outcome the likelihood models (a row of its own), and is kept apart from 'no observation'. Reworded on r26 Q3 (was: which updates nothing): nothing received adds no likelihood or preference count and leaves the belief at the prediction; the step still counts towards the trial, and transitions through it are learned from the smoothed beliefs" :where "mathlib4 c15/aif-turn a6acb62d78, Received.lean: Received, Received.vector, softLikelihood_said, softLikelihood_couldNotSay, softLikelihood_nothing, softUpdate_nothing, step_nothing, step_couldNotSay"}
     {:done true :from "r26 Q1" :c "the trace corrected against the code: the habit learned from receipts is read live at every choice and only the likelihood and preference counts have no reader; the retired counts were retired, not left un-updated; the discharge of an unreadable ending appends to the open trial and advances its step; the code has 'nothing received' and no 'could not say' (not-yet-evaluated is the prediction for a run still open); the observed gain enters no score" :where "futon2 a684ceb85, the same file; each correction checked against the source"}
     {:done true :from "r26 Q2" :c "in Lean: nothing received adds no preference count; declared: the zero vector is 'nothing received' only in the expected-log form of the soft likelihood, and in the mean form (the reference's, and meanJoint) it is the vector of ones; declared: Received is the outer choice's observation of a finished run, and a lower Level always passes up an estimate, so a lower run that ends with nothing to pass up cannot be stated there" :where "mathlib4 a6acb62d78, Received.lean: stream_nothing, sum_stream, meanLikelihood_nothing; header (Declared)"}
     {:done true :from "r26" :c "read by claude-11 with no open finding" :where "r27 (2026-12-13) at mathlib4 a6acb62d78 and futon2 a684ceb85: the r26 findings met, no open finding. Leftovers: DQ11 (F term absent for a step with nothing received), DQ14 (Received for several kinds), DQ13 (a lower run always passes up an estimate); held code work: a could-not-say outcome for a finished run"}
     {:done true :c "Joe's correction or acceptance of the pattern" :where "Joe 2026-12-13: \"I have looked at it and it looks quite clear\". Read as acceptance with no correction"}]}
   {:id :DQ6 :kind :model :squares [LEARN MODEL]
    :is "forgetting and model reduction: counts that only grow stop learning"
    :criteria
    [{:done true :c "written as a design pattern against the record" :where "futon3 library/aif/counts-that-only-grow-stop-learning.flexiarg (draft; against the settings file and the learning code, no run record read)"}
     {:done true :c "stated in Lean, or declared and left" :design "r28 (design agreed before any Lean): a rate per table in (0, 1]; forgetting is applied once per trial to the counts as they stood before it, with beliefs and novelty during the trial read from the unforgotten counts (Smith 2022 eq. 34); stated on learning from the steps run (learnSoftUpTo), learnSoft being the case of the planned length; model reduction for one Dirichlet column with SPM's and the paper's sign" :where "stated: mathlib4 c15/aif-turn 90e5b4205d, Forgetting.lean: see the criteria below"}
     {:done true :from "r28 F1, Q5" :c "forgetting in Lean: rates per table, the forgotten counts, learning with forgetting on the steps run (each table is the rate times the old counts plus the learning rate times what was observed, except the first-state counts, whose increment is unscaled as in the reference; reworded on r29), at all rates one it is the learning already stated; a level whose next carried state forgets" :where "mathlib4 c15/aif-turn 90e5b4205d, Forgetting.lean: ForgetRate, ForgetRates, Concentrations.forget, forget_one, learnForgetting, learnForgetting_one, learnForgetting_a/_b/_c/_d/_e, Level.ofForgettingTrial, ofForgettingTrial_one_next"}
     {:done true :from "r28 F2, Q2" :c "proved, the whole effect of forgetting on the trial the counts give: the model and the preference are unchanged, the habit is scaled, the novelty weight is divided by the likelihood's rate; and scaling the habit by a positive factor changes no posterior or prior over policies, so forgetting reaches the choice only through novelty and through how far the next observation moves the counts" :where "mathlib4 c15/aif-turn 90e5b4205d, Forgetting.lean: forget_model_A, forget_model_B, forget_model_q₀, forget_preference, forget_e_weight, forget_trial_novelty, extendedPolicyWeight_scale, extendedPolicyPosterior_scale, forget_e_posterior"}
     {:done true :from "r28 Q3" :c "proved, what the rate buys: with no forgetting the share of one trial's counts in the total falls (for a general sequence of added masses, and at most 1/(n+1) for a constant one, which is exact for the preference counts); with a rate below one the ceiling m/(1 - rate) is kept, and at or below it the share is at least 1 - rate; an entry of the model moves by at most the share" :where "mathlib4 c15/aif-turn 90e5b4205d, Forgetting.lean: Forgetting.total, total_one, share_one_le, total_le_ceiling, total_sub_ceiling, share_ge, entry_move_le, learnForgetting_c_total; the tie of the totals to the likelihood counts is declared as not proved"}
     {:done true :from "r28 F4, Q4" :c "model reduction for one Dirichlet column: the log beta function, the reduced posterior (posterior plus reduced prior minus prior), the change in free energy as the negative log evidence of the reduced model against the full one; proved: the full prior as reduced prior gives 0 and the same posterior; for a posterior one observation beyond the prior it is the log ratio of the two models' predicted probabilities of that observation; applied to a likelihood table column by column with the prior table beside the counts" :where "mathlib4 c15/aif-turn 90e5b4205d, Forgetting.lean: Reduction.logBeta, reducedPosterior, deltaF, reducedPosterior_self, deltaF_self, logBeta_add_single, deltaF_one_observation, tableDeltaF, reduceTable, reduceTable_self"}
     {:done true :from "r28" :c "declared: rate 0 excluded; under forgetting an entry never observed decays towards 0 and its novelty grows without bound; the War Machine's preference rate is 1 because the reference's update of the preference counts has no forgetting (outer-makeup.edn; r29 corrects r28, which gave the decay as the reason); the reference sums counts over independent factors before reducing and spreads them back, not stated; with the present settings only the preference table has rate 1 and so is eligible for reduction; the code's forgetting is not a uniform scaling of the habit, since a policy first seen later enters at an unforgotten seed (the Lean has a fixed policy type); the invariance to scaling is for the point habit, not for the expected-log form; model reduction is exact only for counts that are the prior plus data, so it is stated for tables whose rate is 1; SPM's 1/32 offset and clipping, which reduced priors are proposed, the averaging branch, replay, and reduction of the other tables are not stated; no relation to the older census module is stated" :where "mathlib4 c15/aif-turn 90e5b4205d, Forgetting.lean: header (Declared)"}
     {:done true :from "r28 Q1 (code finding, held)" :c "recorded as held code work, not done here: the code updates and forgets the habit inside an open trial (learned-e replays the open trial's receipts), where Smith eq. 34 and Da Costa eq. 21 keep it fixed within a trial; the fix is to replay closed trials only" :held true :where "recorded here and in the Forgetting.lean header (Declared), as claude-11's reading of task_learned_model.clj; the code change itself is not done and stays held with the rest of the code work"}
     {:done true :from "r29" :c "the upper level of a pair that forgets (counts with the one-kind link, learning from the forgotten counts), and that at rate 1 it is the one already stated; so a tower forgets at every level" :where "mathlib4 c15/aif-turn 90e5b4205d, Forgetting.lean: StoppingUpper.ofForgettingCounts, ofForgettingCounts_one, Level.towerForgetting"}
     {:done true :from "r29" :c "the module's words claim only what is proved: forgetting by itself changes novelty and the scale of the habit and nothing else of the trial; what it does to later choices comes through how far the next observation moves the counts (no 'next choice ... only'); the first-state increment has no learning rate" :where "mathlib4 c15/aif-turn 90e5b4205d, Forgetting.lean: header and the docstring of learnForgetting"}
     {:done true :c "read by claude-11 with no open finding" :where "r30 (2026-12-13) at mathlib4 90e5b4205d: the r29 findings met, no open finding; design r28, reading r29. Leftovers: DQ14 (forgetting for per-kind counts), DQ15 (the precision rate is not forgotten), held code (the habit is updated inside an open trial); declared in DQ6: the column-sum tie for the likelihood counts; optional: the forgetting tower at rate 1 as the stopping tower"}
     {:done true :c "Joe's word on which" :where "Joe 2026-12-13: \"this seems like the kind of thing that we would want to include in Lean\". Read as: state both in Lean, do not declare and leave"}]}
   {:id :DQ7 :kind :model :squares [POLICIES ACT]
    :is "the allowable policies are the cascades of squares"
    :criteria
    [{:done true :c "occurrence, joining and cascade stated; both drawings proved to be cascades" :where "CascadeOfSquares.lean; CascadeOfSquaresDrawing.lean; CascadeOfSquaresLeanTurn.lean"}
     {:done true :c "a policy that follows no cascade has posterior mass zero" :where "Construction.lean: policyPosterior_of_not_allowable (for the December form)"}
     {:done true :c "what can be applied now, and following a cascade, restated for CascadeOfSquares (O6, O7, O12)" :where "mathlib4 da2992f211 CascadeOfSquaresFollow.lean (canFire_iff, rounds, FiresInOrder; O7); 88cc925cb3 CascadeBuild.lean (the build level move by move, O12; BuildOverEnact, O6)"}
     {:done true :c "who judges the fit of an occurrence (O2)" :where "CascadeBuild.lean: Readers.reader, fitA_due, header: a reader outside the level; fit is an observation"}
     {:done true :c "what the cascade-building level observes (O4)" :where "CascadeBuild.lean: Kind, Ok, Readers.modal (fit, ran, review, handed)"}
     {:done true :from "r31 A" :c "following a cascade in the CascadeOfSquares form: applying together what can be applied fills every cascade within n rounds; a one-at-a-time list stays inside the rounds, can be continued until every square is applied, and one exists; declared: this form has no chances, and where squares yield with a chance the two readings can differ" :where "CascadeOfSquaresFollow.lean: IsCascade.rounds_eq_range, FiresInOrder.subset_rounds, IsCascade.firesInOrder_extend, IsCascade.exists_firesInOrder; header Declared"}
     {:done true :from "r31 B1, B7" :c "the build level as a trial of several moves (O12): add a square, add a joining, hand over; the state is the partial cascade; nothing changes after hand-over; declared: the order of moves is a real policy difference, since verdicts arrive between moves" :where "CascadeBuild.lean: Move, Partial, step, step_squares_of_not_building, Readers.model; header Declared"}
     {:done true :from "r31 B2" :c "the fit of each occurrence is a hidden state no move changes; a reader outside the level judges the square just added and the level receives the verdict as an outcome (fits, does not fit, could not say); at a state where no verdict is due the model predicts an outcome level 'none due' with probability 1, which is not DQ5's nothing received (that is a verdict that was due and did not arrive); the reader's error rates are the likelihood, per square and truth value as SPM learns a per column, or their tying over squares is declared" :where "CascadeBuild.lean: Hidden, kernel, Verdict, fitA_due, fitA_none; header (None due; Declared: rows per square, tying not stated)"}
     {:done true :from "r31 B3" :c "the two other kinds the level observes: the result of a run on a real case and a reviewer's verdict, each with the hidden state it reports on and the step at which it arrives" :where "CascadeBuild.lean: Readers.ran, Readers.review, ranA_due, ranA_none (due at the step after hand-over; rows read the hidden state and what was built)"}
     {:done true :from "r31 B4" :c "allowable move sequences are those whose state at hand-over is a cascade; a sequence that is not has posterior mass zero; allowability does not mention the hidden fit and is fixed before any verdict, so a cascade with a rejected square stays allowable and verdicts act only through G and the preferences" :where "CascadeBuild.lean: Allowable, goodOf, IsCascadeOn, isCascadeOn_range_iff, buildHabit, policyPosterior_of_not_allowable; header (allowability does not read the hidden state, by its type)"}
     {:done true :from "r31 B5" :c "the one-step build layer against the move-by-move one: `built` maps the allowable sequences onto the cascades (given enough steps), so the two rule out the same structures; declared: the posteriors are not claimed to agree" :where "CascadeBuild.lean: allowable_good, exists_built, exists_allowable_built; header Declared"}
     {:done true :from "r31 B6" :c "the join with the level that enacts (O6): the built cascade is a deterministic outcome kind of the build level at hand-over, and the lower level is set up from it and run once; declared: not an instance of Level.stack, since SPM runs the lower level at every upper step (spm_MDP_VB_X.m:558-647, as read by claude-11) and here it runs once" :where "CascadeBuild.lean: handedA_built, BuildOverEnact, lower_of_built_eq; header Declared (not Level.stack)"}
     {:done true :from "r32" :c "one policy per way of building: a move sequence is allowable only if every move after the hand-over is hand-over and no move adds a square or a joining already added (so a square's verdict is asked once, and a uniform habit does not favour handing over early by the number of idle tails); do-nothing is handing over the empty cascade, which is always allowable for goodOf, proved" :where "mathlib4 88cc925cb3 CascadeBuild.lean: Fresh, Tidy, Allowable, goodOf_empty"}
     {:done true :from "r32" :c "BuildOverEnact: the step after hand-over is at most T; fit is 'none due' at every step whose state has no square just added and review at every step but the one after hand-over; what is received as the run result is nonnegative and sums to one" :where "CascadeBuild.lean: BuildOverEnact.arrive_le, fit_else, review_else, ran_nonneg, ran_sum"}
     {:done true :from "r32" :c "wording: the one-step comparison is against a layer that chooses a `good` pair at once, not against Construction's December layer; the level below is set up from what was built, which is the `handed` outcome; declared: if the reviewer's row reads the fit, reader and reviewer are two kinds on one factor and the product assumes them independent given the state (see the DQ8 pattern)" :where "CascadeBuild.lean header"}
     {:done true :c "read by claude-11 with no open finding" :where "whistle r33 (after r31 design, r32 reading), at mathlib4 88cc925cb3"}]}
   {:id :DQ8 :kind :model :squares [POLICIES]
    :is "two joinings into one corner: in parallel, in sequence, or a choice; and whether equal data count once or once per source"
    :criteria
    [{:done true :c "juxtaposed, identified, and the count between them" :where "CascadeOfSquares.lean: Juxtaposed, Identified, card_supplied_add_card_overlap"}
     {:done true :c "the relation between feeders named: parallel, in sequence, or a choice" :where "mathlib4 43d8cdca8d CascadeOfSquaresFeeders.lean: InSequence, Parallel, Choice"}
     {:done true :c "set against multiset as a corner's container, as a design pattern about how evidence is counted" :where "CascadeOfSquaresFeeders.lean: suppliedMulti and its three theorems, TwoSources; futon3 library/aif/two-sources-count-twice-only-if-independent.flexiarg (9a26335)"}
     {:done true :from "r31 C1" :c "the three relations cover every pair of joinings into one corner and Parallel excludes the other two; InSequence and Choice can both hold, so there is no trichotomy; removing a joining whose supply another covers keeps `covered` and `acyclic` (connectedness is not claimed); no pair is a Choice under the hypotheses of juxtaposed_of_disjoint_yields, stated as such" :where "CascadeOfSquaresFeeders.lean: inSequence_or_parallel_or_choice, Parallel.not_inSequence, Parallel.not_choice, covered_erase, acyclic_erase, not_choice_of_disjoint_yields"}
     {:done true :from "r31 C2" :c "a multiset as the container: its size is the sum of the two supplies and an element counts twice exactly on the overlap; for evidence: two kinds reporting the same outcome through the same likelihood multiply it twice in the belief update, which is the tempered likelihood at precision 2 exactly when its normaliser is the same in every state; in learning each kind adds one count to its own table" :where "CascadeOfSquaresFeeders.lean: card_suppliedMulti, toFinset_suppliedMulti, count_suppliedMulti_eq_two_iff, twoSources_joint_same, temper_two, twoSources_proportional_iff; header Declared (learning)"}
     {:done true :from "r31 C2" :c "the pattern states the assumption: two sources count twice only if they are conditionally independent given the state; two feeders that copy one upstream source are not; written as our pattern, with no literature source claimed" :where "futon3 library/aif/two-sources-count-twice-only-if-independent.flexiarg"}
     {:done true :from "r32" :c "wording: the proportionality theorem is for every outcome at once; exactly then are the two proportional, and then they give the same belief; otherwise they can differ (for one observed outcome a weaker condition suffices). Pattern step 4: a joining can be removed if everything it supplies is supplied by the other; step 5: 'can give different beliefs'" :where "mathlib4 88cc925cb3 CascadeOfSquaresFeeders.lean header; futon3 9a26335"}
     {:done true :c "Joe's word on the pattern" :where "Joe 2026-12-14: \"It's clear enough\"; futon3 library/aif/two-sources-count-twice-only-if-independent accepted"}]}
   {:id :DQ9 :kind :proof :squares [POST]
    :is "the settled temperature"
    :criteria
    [{:done true :c "a settled temperature exists" :where "PrecisionExists.lean: exists_yields"}
     {:done true :c "the Turn header says any root of the precision equation is admissible" :where "Turn.lean header"}
     {:done true :from "r22, reworded on r23" :c "declared: at the last step our G is 0 for every policy, so precision settles at the prior temperature there and the end-of-trial average over policies is at the settled temperature (proved under DQ4); the reference differs in G, not in the temperature: its G at a step includes that step and the surprise about the first state (spm_MDP_VB_X.m:906-910, :912), so its temperature at the last step is not the prior one. Was (r22, withdrawn by claude-11 in r23): softFinalPosterior uses the starting temperature, not the one settled at the last turn" :where "mathlib4 597e40f164: Stopping.lean Trial.settledFrom_last_iff and header (Declared); TrialLearning.lean docstring of softFinalPosterior"}
     {:done true :c "the relation to the older PrecisionFromObservation, or a statement that there is none" :where "mathlib4 86763da8af PrecisionCensus.lean: toReal_posterior_eq_census, Trial.precisionError_eq_census, Trial.precisionSettled_iff_census; read by claude-11, r33, no finding"}
     {:done true :from "r33" :c "wording in PrecisionCensus: the case applies at the last step where no policy has been ruled out and the habit is positive" :where "mathlib4 4344b98908"}]}
   {:id :DQ10 :kind :proof :squares [BELIEF]
    :is "one quantity called F"
    :criteria
    [{:done true :c "F for a trial is minus the log evidence" :where "Smoothing.lean: freeEnergy_eq_neg_log_evidence"}
     {:done true :c "written as a design pattern" :where "futon3 library/aif/the-belief-is-carried-and-f-comes-with-it.flexiarg"}
     {:done true :from "reworded on r33" :c "the older half mean of weighted squared error given another name, or a header that relates the two says it is a different quantity (HolesModelRelations; Holes.lean is not edited, since its declarations are cited by line in records); the header claims only what is proved: the only stated relation is that both are 0 in one degenerate case" :where "mathlib4 03825707d6, 4344b98908 HolesModelRelations.lean header, section Two quantities called F; read by claude-11, r33"}
     {:done true :c "the paper's per-factor F is related to Turn's F with the right sign" :where "Modalities.lean header, corrected after r12"}]}
   {:id :DQ11 :kind :data :squares [MODEL PREF HABIT TEMP0 POLICIES OBS BELIEF G POST ACT HAND LEARN]
    :is "the shape of what each square yields in a run, specified in Lean so that a run can be certified"
    :criteria
    [{:done true :c "one step: fields for each square, and a first validity relation" :where "StepRecord.lean: StepRecord, Valid"}
     {:done true :from "r12 Q5.1" :c "the posterior check binds every policy that is not ruled out: log posteriors are recorded and their differences checked over all such pairs; the same for the prior over policies; a point mass on one policy among several live ones is refused, proved" :where "StepRecord.lean: PosteriorValid.posterior_odds, Valid.exp_logPosterior_le, Valid.posterior_pos, Valid.posterior_odds_exact"}
     {:done true :from "r12 Q5.2" :c "a policy with habit zero is ruled out (no log posterior, posterior zero), not scored as habit one" :where "StepRecord.lean: Live, PosteriorValid.logPosterior_iff, Valid.posterior_eq_zero_of_habit_zero"}
     {:done true :from "r12 Q5.3" :c "each policy's belief before this step's observation is recorded; the belief is checked as that prior times the likelihood of the observation, renormalised; F is checked as F before this step minus the log of the evidence; at step 0 the prior is the first-state belief and F before is 0" :where "StepRecord.lean: priorUnder, FBefore, logEvidence, BeliefValid, Valid.belief_eq"}
     {:done true :from "r12 Q5.4" :c "risk, ambiguity and novelty are each checked against a rollout from the recorded belief through the recorded model, policy and preferences, not only their sum" :where "StepRecord.lean: predState, riskOf, ambiguityOf, noveltyOf, GValid, Valid.G_last"}
     {:done true :from "r12 Q5.5" :c "the policy-averaged state is recorded and checked; what is handed down is checked as the likelihood applied to the policy-averaged predicted next state; there is no action and nothing handed down at the last step" :where "StepRecord.lean: stateEstimate, predictedNext, ActionValid, HandedDownValid"}
     {:done true :from "r12 Q5.6" :c "preferences are indexed by the steps of the trial and policies by its actions, so every clause ranges over a finite index; each step's preference is a positive distribution" :where "StepRecord.lean: C over Fin (H+1), policy over Fin H, PreferenceValid"}
     {:done true :from "r13 Q1" :c "tolerances on probabilities are relative: the recorded logarithm of the evidence is within the tolerance of the true logarithm, each posterior lies within a factor of its recorded logarithm's exponential, and Bayes is checked in quotient form; so a live policy has positive posterior at every tolerance, proved (the absolute form let a wrong posterior through when the observation was unlikely under every policy)" :where "StepRecord.lean: BeliefValid.logEvidence_eq, bayes; PosteriorValid.posterior_exp, prior_exp; Valid.posterior_pos, Valid.posterior_odds_le"}
     {:done true :from "r13 Q1" :c "what is handed down before the first step is recorded at step 0 and checked as the likelihood applied to the first-state belief" :where "StepRecord.lean: handedFirst, HandedDownValid.first_iff, first_eq"}
     {:done true :from "r14 Q1" :c "the tolerance on the terms of G is scaled by the temperature, since the score divides G by it (at an absolute tolerance and a temperature of 0.01 the recorded odds could be a factor of two from Turn's)" :where "StepRecord.lean: GValid (tolerance ε·β), Valid.G_last"}
     {:done true :from "r14 Q1" :c "a recorded belief gives a state zero exactly when the likelihood times the prior is zero there, so a state cannot be zeroed within tolerance and rule a policy out at the next step" :where "StepRecord.lean: BeliefValid.zero_iff"}
     {:done true :from "r14 Q1" :c "declared: an absolute tolerance on the precision equation bounds the temperature only where the equation is not nearly flat" :where "StepRecord.lean header"}
     {:done true :from "r13 Q3" :c "Turn's preference is a positive distribution at each step, as a learned preference always is, so that the record's clause is not stricter than Turn; or the record's G may be absent and a policy with infinite G is not live" :where "mathlib4 RunRecord.lean: Concentrations.preference_pos (a preference read from counts is positive at every step, so for a trial read from counts the clause asks no more than the trial has); header: a Turn trial with a zero in its preference is not read from counts and has no valid record, declared"}
     {:done true :c "proved: the quantities Turn defines give a valid record" :state "2026-12-14, wording by claude-11 (r39): proved for each step taken alone, every t < H (TurnRecord.lean Trial.turnRecord_valid) and the last step (Trial.lastRecord_valid), at tolerance 0. Not proved: the trial record (the chain between steps, the stop with its test, learning; RunRecord TrialRecord.Valid), the step with nothing received, two levels, the per-kind tables. Criterion open. 2026-12-14 later, split on claude-11's r40: the trial record with hard observations is the r40 D2 criterion below; what stays under this one is a step that receives a soft vector or nothing, two levels (the upper level learns from soft vectors, so the live two-level case is here) and the per-kind tables; and (r41 Q3) the carried precision, filed as its own criterion below. State after r44 (wording agreed with claude-11): proved for each step and for a stopped run of a trial with hard observations (TrialRecordOfRun.lean Concentrations.runRecord_valid); not proved for a step that receives a soft vector or nothing, two levels, the per-kind tables, the carried precision record, and a step at which some kinds received and others did not. State after r47: also proved for one step that reads a soft vector and one that receives nothing (SoftTurnRecord.lean). Not proved (claude-11's list, r46): a stopped soft run gives a valid trial record; the record of several levels; the per-kind tables; the carried precision record; a step at which some kinds received and others did not 2026-12-14 later still: soft steps, soft runs and stacks of levels are proved (SoftTurnRecord, SoftTrialRecordOfRun, LevelRecordOfRun; mathlib4 415436af7b). What remains is the trial with kinds. Design by whistle r54: a run of KindCounts.trialζ cannot meet TrialRecord.Valid as stated (its likelihood is a product of per-kind tables made precise, its learning is per kind, its first-state belief and habit are not read from counts, and its runs do not stop or forget); the remainder is the five r54 criteria below, in the order r54 Q4, Q2 step 1, step 2, step 3, Q3; no question for Joe. Criterion open until they close."}
     {:done true :from "r37 D3" :c "in that proof the belief, F, G, posterior, prior over policies, temperature, action, state estimate and what is handed down are Turn's own; the terms of G may be the record's rollout, so that the content is that their combination is Turn's G; the prior at a step is Turn's belief at the step before pushed through the action, and that the record's Bayes and F clauses hold of Turn's belief and F is proved, not defined; if the tie of what is handed down to Trial.predictedOutcomeAt is not proved the header says that clause is not proved; the last step may be declared" :where "TurnRecord.lean header (Which fields are Turn's own): belief_of_prior, belief_spec, freeEnergy_toReal_step, expectedFreeEnergy_eq_record, log_toReal_posterior, actionMass_toStepRecord, predictedOutcomeAt_eq_record; the state estimate is the posterior-weighted belief by definition, declared and accepted by claude-11 (r38)"}
     {:done true :c "an executable check over rationals, with a proof that passing it implies validity; the producer records every logarithm it used, so the relations are linear, and each recorded logarithm is checked against its value by rational bounds on the exponential" :state "2026-12-14, wording by claude-11 (r39): version 1 is proved sound for a step that observed an outcome, at three times the check's tolerance, except the three clauses that tie the terms of G to the rollout (RationalCheck.lean QStepRecord.check_sound); it is proved to pass a smallest record and refuse a wrong one (QSmallest.check_step, check_wrong). Not written: version 2 (the rollout clauses) and checks for anything in RunRecord. Criterion open. 2026-12-14 later: version 2 is written (the r40 D1 criterion); what stays under this one is checks for the records of RunRecord: the trial with hard observations is the r41 Q4 criterion below; soft steps, two levels and the kinds are not written. State after r44 (wording agreed with claude-11): written and proved sound for a step (RationalCheck, RationalCheckRollout) and for a trial whose steps received an outcome or nothing (RationalCheckTrial); not written for a soft step, two levels, the per-kind tables, the precision record, and a step at which some kinds received and others did not 2026-12-14 later (r52, r53): the check now covers a step that read a soft vector (RationalCheckSoft, sound at three times the tolerance) and a stack of levels of any depth with the outermost-record clause (RationalCheckLevels QRecLevel.check, checkTop), with two-state worked records; mathlib4 2bb37f3c52. Remaining, wording agreed with claude-11 r53 Q4: the per-kind tables (TrialKinds, with the precise likelihood certified through exp(zeta ln A)) and the carried precision (TrialPrecision, Follows, First). Closed later that day by the kinds check; see :where." :where "mathlib4 c15/aif-turn 9df1e9de52 (codex-23, packets P6a to P6f; each reviewed, all AIF built and axioms printed by claude-15). With the kinds check (criterion r56 Q3) every record part has a check proved sound: step (both versions), soft step, trial, levels (QRecLevel.check, checkTop), and a record with kinds (checkKinds_sound). Open and declared: a stacked record whose upper level has kinds (criterion r56 Q4) has no check; tolerance of the worked kinds records (criterion 'c15 review of P6f')."}
     {:done true :from "r37 D4" :c "the check in two versions: first, soundness for every clause but the three that tie the terms of G to the rollout, with the stored logarithms cast directly and certified by rational bounds on the exponential whose side conditions the check tests; second, those three clauses, where the cost of the stored logarithms is computed by the check (reworded on r40 Q1 and r41: was \"a logarithm known to δ costs at most 2δ in risk and δ in ambiguity and novelty\")" :where "RationalCheck.lean (version 1: check_sound), RationalCheckRollout.lean (version 2: check2_sound gives StepRecord.Valid at 3δ). claude-11 r41: met once reworded"}
     {:done true :from "r40 D1" :c "version 2 of the check: the producer stores the logarithms of the likelihood, the preferences and the predicted outcomes; the check computes the rollout and the three terms over the rationals, and the cost of the stored logarithms (per unit of their own tolerance, kept apart from the check's) is computed by the check and added before comparing, so that passing gives StepRecord.Valid at three times the check's tolerance whatever the horizon; run on the smallest record, on a record version 1 passes whose risk is not the rollout (refused), and on a record with unequal preferences so that the certificates of all three logarithms take part" :where "mathlib4 5f901c8579 RationalCheckRollout.lean: QRollout, qpredState/qpredOutcome (predState_cast, predOutcome_cast), qrisk/qambiguity/qnovelty, qriskSlack/qambiguitySlack, riskOf_close, ambiguityOf_close, QRolloutValid, check2, check2_sound; QSmallest.check2_step, check_wrongRisk, check2_wrongRisk; QTwoOutcomes.check2_step, check2_wrong, check2_wrongRisk, step_valid. Read by claude-11, r41: no open finding"}
     {:done true :from "r40 D2" :c "proved: a run of a trial read from counts, with hard observations, stopped on a test or run to its planned length, with forgetting, gives a valid TrialRecord at tolerance 0 (every step, the stop, the chain, learning, the test), with no hypothesis that some policy still has a belief (positive counts give it)" :where "mathlib4 1072699b8d TrialRecordOfRun.lean: Concentrations.runRecord, runRecord_valid; Trial.beliefUnder_isSome_of_pos, Smoothing.evidence_pos; the one hypothesis on the counts is that some policy has positive habit (a Habit is only nonnegative). Read by claude-11, r41: no open finding"}
     {:done true :from "r41 Q4" :c "a rational check of the record of a trial: the format allows every kind of step (an outcome, a soft vector, nothing); passing implies TrialRecord.Valid at three times the tolerance, proved for steps that received an outcome or nothing; a record with a soft step is refused until the soft step is proved (the remainder below); run on a one-step trial, a two-step trial, and records it must refuse" :where "mathlib4 23164d980e, 438289f499 RationalCheckTrial.lean: QRcv (said, soft with K, logK, ξ, lik, ℓ; nothing), QBeliefNothing, QBeliefRcv (False for soft), QBefore, QAtStop, QTrialRecord, QValid, check, check_sound (TrialRecord.Valid at 3δ); QOneStep.check_record/check_wrong, QTwoSteps.check_record/check_brokenChain/record_valid, QNothingSecond.check_record/check_counted, all by decide +kernel. Read by claude-11, r42, r43: no open finding"}
     {:done true :from "r41 Q4" :c "the end-of-run estimate about the stop step is the stop step's recorded state estimate: a clause of TrialRecord.Valid and of the check, and proved of a run; declared: the estimates about earlier steps are checked only to be distributions (the backward pass through B over each policy's recorded smoothed belief is not in the record)" :where "mathlib4 94ee9bcedf RunRecord.lean: TrialRecord.Valid.smoothed_stop (met by Smallest.valid and TwoPolicies.valid); TrialRecordOfRun.lean: Trial.softSmoothedMassUpTo_self, Concentrations.runEstimate_stop, runRecord_valid; RationalCheckTrial.lean: QLearn. Read by claude-11, r42: no open finding"}
     {:done true :from "r41 Q3" :c "the carried precision in the record (Joe chose to carry it, DQ15): the carry settings (the first prior rate, the forgetting rate of the precision, the floor), the next trial's prior rate checked as carriedRate of the trial's rate, and one trial's next rate being the following trial's prior rate" :where "mathlib4 59d6399883 RunRecord.lean: TrialPrecision (rate1, omega, next), TrialPrecision.Valid (omega_rate, rate1_pos, next_muted, next_eq), Valid.floor_le_next, zeta_mul_next, TrialPrecision.Follows, First, Follows.rate0_muted. Not proved (declared): that a run of the carried specification gives a valid TrialPrecision. Read by claude-11, r43, r44: no open finding"}
     {:done true :from "r42 Q2" :c "the soft step in the rational format carries the stored logarithms of its kernel, so that the format need not change when the soft step is proved; header: the kernel is the link, the same at every step, so a producer may write it once per trial" :where "mathlib4 59d6399883 RationalCheckTrial.lean: QRcv.soft carries logK; header. claude-11 r43: met"}
     {:done true :from "r42 Q4" :c "the record's precision is one per kind, replacing the per-kind-and-state form (which a run of the carried specification could meet only with one state): the per-kind tables hold a precision and a prior rate per kind; the trial's rate per kind is defined directly as the kind's prior rate plus the sum over states and steps of the per-state terms; the carry settings and the next prior rate are recorded and checked; across trials the next rate is the following trial's prior rate and the first trial's prior rate is the first prior rate; header: the per-kind-and-state form is the later extension, and where stored tempered values would go for a later rational check" :where "mathlib4 59d6399883 RunRecord.lean: KindTables.zeta and rate0 per kind, Az (the stored precise likelihood) with Flattens.stored, temperedAt and rateOf per kind, Flattens.precision per kind; header (Declared): the per-kind-and-state form is the later extension. Read by claude-11, r43, r44: no open finding"}
     {:done true :from "r43" :c "three points from the reading: the soft step in the rational format also stores its likelihood per state (the check will certify it against the sum of ξ times the stored logarithms); the per-kind tables of a step hold which kinds received something, the precision rate leaves out a kind that did not, and the mask is all false exactly where the step received nothing; header: TrialPrecision.Follows is about the precision only, and what chains the counts between trials. Declared: a step at which some kinds received and others did not has no belief clause yet" :where "mathlib4 438289f499 RationalCheckTrial.lean: QRcv.soft lik; RunRecord.lean: KindTables.rcvK, rateOf reading each step's mask, TrialKinds.mask, header on Follows and on a step where only some kinds received. claude-11 r44: no open finding, read from my description of the commit, not from the diff"}
     {:done true :from "claude-15 2026-12-14, agreed by claude-11 r45 Q1" :c "the record's likelihood of a soft vector is the specification's (the product of the kernel's entries raised to the vector's weights), not the exponential of the weighted logarithms: the two differ where the kernel has a zero entry with positive weight, which a link ordinarily has, since the logarithm of 0 is 0 here; the rational format's header says how a zero entry is to be handled; a sweep of the AIF modules for the same form" :where "mathlib4 9ba3ed6485 RunRecord.lean: StepRecord.likOf for a soft vector is softLikelihood; RationalCheckTrial.lean header on a zero entry; sweep: the exponential of a sum of logarithms occurred only there (DeepTrial, LevelsKinds, OutsideKind use softLikelihood). claude-11 r46: met"}
     {:done true :from "Joe 2026-12-14: \"Please prove the soft step\"; design r45 Q2" :c "proved: a step of Turn that reads a soft vector through a kernel gives a valid step record for that soft vector, at a turn and at a stop, generic in the kernel and the vector so that it serves the top level of two and a middle level of three; the hypothesis that some policy with positive habit still has a belief is on the run (with zeros in the kernel it does not follow from the counts)" :where "mathlib4 9ba3ed6485 SoftTurnRecord.lean: softVfe_of_update, Trial.softStepFreeEnergy_zero/_succ, softFreeEnergy_eq_top_iff, softStepRecord, softStepRecord_belief/_g/_posterior/_action/_handedDown, softTurnRecord_validRcv, softStepRecord_validAtStop. Read by claude-11, r46: no open finding. The file was generated from TurnRecord.lean by substitution and the belief section rewritten by hand; the hard step is not derived from it (declared)"}
     {:done true :from "r46 Q3" :c "proved: a step of Turn that receives nothing gives a valid step record for nothing received, as the soft step on the zero vector (likelihood 1 in every state, so the belief is the prior and F is F before) with the logarithm of the evidence left absent; at a turn and at a stop" :where "mathlib4 beab28fccc SoftTurnRecord.lean: StepRecord.withoutLogEvidence, withoutLogEvidence_parts, softStepRecord_beliefNothing, softTurnRecord_validNothing, softStepRecord_validAtStop_nothing. claude-11 r47: no open finding, read from my description, not the commit"}
     {:done true :from "r45 Q2" :c "a level whose first-state belief is handed down from above: TrialRecord.Valid ties each step's D to the level's own first-state counts, and the two-level record also ties the lower run's D to what was handed down, so a valid two-level record forces the two to agree; the trial record must say whether D was handed down, tie it by the descent clause, and ask the counts clause only when it was not; declared: whether such a level still learns its first-state counts" :where "mathlib4 c15/aif-turn 3b71806112: RunRecord TrialRecord.dHanded, Valid.model_D (asked only when none), Valid.handed_D, StackRecord.Valid.descend and handed_some; RationalCheckTrial check_handed, check_handedWrong; TrialRecordOfRun runRecord_valid over trialOf; SoftTrialRecordOfRun softRunRecord_valid (9c768b09bf); read by claude-11 r49 Q1. Declared in the header: a level handed its belief still learns its first-state counts"}
     {:done true :from "Joe 2026-12-14: \"we need to eventually get to three levels\"; design r45 Q3" :c "the record of several levels is recursive and follows Level.stack: a level's record is its trial record with, for each step run, the record of the level below; proved as the inductive step: if every run of the lower level has a valid record, every run of the stacked level has one (descent, ascent, what is received, counts carried); two levels are depth 2 and three levels the step applied twice; base case: a stopped soft run gives a valid trial record" :where "mathlib4 c15/aif-turn be06cc9668: LevelRecordOfRun.lean LevelRecorded, LevelRecorded.ofForgettingTrial (base), LevelRecorded.stack (the step), LevelRecorded.tower (any depth), LevelRecorded.three and Level.threeForgetting_exists_valid; base case for a soft run: SoftTrialRecordOfRun softRunRecord_valid (9c768b09bf); read by claude-11 r50 Q1, no open finding"}
     {:done true :from "r48 Q2" :c "the tie between a level's runs and their records must say that a record exists: for every run that meets the liveness asked of it there is a record the tie relates it to; without that clause the tie holds of the empty relation and the stack theorem proves nothing; base: results for the turns not taken exist for a stopped run; step: a stack record is assembled from the lower records and the upper record" :where "mathlib4 c15/aif-turn be06cc9668: LevelRecordOfRun.lean LevelRecorded.exists_records; Trial.Stopped.exists_agrees, baseRecords_exists, stackRecords_exists; read by claude-11 r50 Q2"}
     {:done true :from "r48 Q3" :c "what carries between two runs of a stack: the upper tables, the lower record at the upper stop to the next run's first lower record, the link unchanged, and the rates and the bound of the stopping test unchanged at both levels" :where "mathlib4 c15/aif-turn 3b71806112 RunRecord StackRecord.Carries, TrialRecord.Carries; be06cc9668 LevelRecordOfRun.lean StackRecords.carries, stack_learn_eq_after; read by claude-11 r49 Q2, r50 Q3"}
     {:done true :from "r48 Q5" :c "in the stack proof the upper level's soft vector, kernel and learning vector are given explicitly as what the lower run passed up, the link's kernel on the upper likelihood and the link applied to what was passed up, so that what the upper record says was received is what its counts learned from; and that the base level's estimate is its record's end-of-run estimate of step 0 is a lemma of its own, reused by the step" :where "mathlib4 c15/aif-turn be06cc9668: LevelRecordOfRun.lean Concentrations.upperRecord, the received clause of StackRecords.valid, runRecord_passed; read by claude-11 r50 Q4"}
     {:done true :from "r48 Q4" :c "declared in the module header: the record of a level is over one indexed state type; several state factors (FactorLink), a state with an outside kind and the per-kind tables of an upper level enter by numbering the whole state and are not written out" :where "mathlib4 c15/aif-turn 3b71806112: RunRecord.lean header, the bullet on RecLevel"}
     {:done true :from "r49 Q3" :c "in the stack step the liveness asked of the upper run is derived where it can be: if the link has no zero column (every lower state has a positive entry in some row) the link's kernel on a likelihood read from counts is positive, no policy is ruled out, and SoftLive follows from a policy of positive habit; for a link with a zero column SoftLive stays a hypothesis on the run and the header says so" :where "mathlib4 c15/aif-turn be06cc9668: LevelRecordOfRun.lean Link.kernel_pos, Trial.softBeliefUnder_isSome_of_pos, Concentrations.stackOk_of_link; header section on what is asked; read by claude-11 r50 Q5"}
     {:done true :from "r49 Q6" :c "what the base instance for Level.ofForgettingTrial needs beyond runRecord_valid: results for the turns not taken exist (from an action existing), so an agreeing out exists; the level's next counts are the record's counts after; the level's estimate is the record's end-of-run estimate of step 0; the base record always has its first-state belief handed down, and at the topmost level what is handed is the counts' own prior, so D is still tied to the counts there; declared: the base instance is for a test of the form f estimate <= bound" :where "mathlib4 c15/aif-turn be06cc9668: LevelRecordOfRun.lean Trial.Stopped.exists_agrees, runAfter_eq_next, runRecord_passed, runRecord_handed, runRecord_D_of_prior, softRunRecord_D_of_prior; the test's form declared in the header; read by claude-11 r50 Q6, whose finding is the r50 Q6 criterion"}
     {:done true :from "r50 Q6" :c "the record of the topmost level says its first-state belief is the counts' own: a top-level record with a handed belief passes Valid for any distribution, since the counts clause is skipped and the handed clause only asks every step to copy it; a validity for the top of a tower that adds: what was handed is the first-state counts normalised; proved for a run started from the level's own prior, at the base and at a stack; declared: the rational check has no level records yet and so does not ask it" :where "mathlib4 c15/aif-turn 26f4c8fb61: RunRecord RecLevel.dCounts, RecLevel.TopValid; LevelRecordOfRun.lean LevelRecorded.prior_counts, exists_topValid; read by claude-11 r51 Q1"}
     {:done true :from "r50 Q7" :c "what is asked of a run is derived from the starting counts where the links have no zero column: a condition on a level's carried state that gives what is asked of every run from it and is kept by the level's next state; base: some policy has positive habit; stack: that for the upper counts and the lower condition; three levels then ask only positive habit in the three starting count sets and no zero column in the two links; the per-run form stays for a link with a zero column" :where "mathlib4 c15/aif-turn 26f4c8fb61: LevelRecordOfRun.lean LevelRecorded.Kept, ofForgettingTrial_kept, StoppedDeepRunOver.lowerState_good, Kept.stack, three_kept, Level.threeForgetting_exists_topValid; read by claude-11 r51 Q2"}
     {:done true :from "r51 Q3" :c "declared in the header of the levels module: the theorems are about every run and do not show that a run exists; and no worked record shows the top-level validity refusing a record that Valid accepts, since that needs two states and the worked records have one" :where "mathlib4 c15/aif-turn 415436af7b: LevelRecordOfRun.lean header, Declared"}
     {:done true :from "r51 Q4" :c "declared in the record's header, for the producer: a single-level record, and the topmost record wherever the rational check is what reads it, is written with no handed belief, so that the counts clause is asked; a single-level record with a handed belief passes the trial check for any distribution" :where "mathlib4 c15/aif-turn 415436af7b: RunRecord.lean header, the bullet For the producer. The Clojure-side format note is to repeat it when the producer is written"}
     {:done true :from "r52 Q5" :c "one rule for the outermost record: the top-level validity, and its rational check, accept a record with no handed belief (then Valid already asks the counts clause of the top trial) or a handed belief that is the first-state counts normalised; the producer always calls the top check on the outermost record, single-level or stacked" :where "mathlib4 c15/aif-turn 9ea2d2090a: RunRecord RecLevel.TopValid (handed nothing, or the counts normalised); RationalCheckLevels QTopValid, checkTop_sound, check_oneTop; read by claude-11 r53 Q1"}
     {:done true :from "r52 Q3" :c "the soft check's bad cases are each shown refused by the clause named for them: a kernel whose stored logarithm is not its logarithm; a stored likelihood that is not the kernel's, with the kernel's logarithm certified, so that only the likelihood certificate can refuse it; and a two-state soft step that passes, in which the belief depends on the likelihood, so that the move from the stored likelihood to the specification's is exercised" :where "mathlib4 c15/aif-turn 9ea2d2090a RationalCheckTrial softWrongLik, softWrongLik_kernel, check_softWrongLik; 2bb37f3c52 QSoftTwoStates check_record, check_record_fine, check_wrongBelief, check_wrongColumn, check_priorBelief; read by claude-11 r53 Q2"}
     {:done true :from "r52 Q6" :c "a two-state worked record of two levels before the executable-check criterion closes: two lower states, two upper outcomes, a link that is not the identity, one action at each level; it passes with arithmetic that is not trivial; the top check refuses a handed belief that is a distribution but not the counts'; descent and what was received are refused with a slightly wrong link or kernel; one pair of runs exercises the carry; or else the first two-level record the Clojure producer writes passes the check by evaluation" :where "mathlib4 c15/aif-turn 2bb37f3c52: RationalCheckLevels QTwoStateLevels check_rec, check_recOther, checkTop_recOther, check_recLink, check_recKernelUpper, check_recKernel, carries_recNext, not_carries_rec, rec_topValid; one step and no action at each level, the limits declared in the header; numbers from futon2 holes/labs/wm-contract/lean-gen/two_state_levels_gen.py; read by claude-11 r53 Q3, which accepts one step and asks that the first Clojure two-level record be run through checkTop by evaluation"}
     {:done true :from "r54 Q4" :c "the carried precision on a run: for a run of a trial with kinds at the carried prior precision, a record that reads the run (its end-of-run estimates, each kind's observed outcome, the kind tables at the prior precision) with the trial's precision, its rate and the next prior rate has a valid precision record at tolerance 0; the one lemma is that the record's rate is the specification's rate per kind; needs no counts clause; the run's mask replaces 'every kind received' when the partial step is in" :where "mathlib4 c15/aif-turn f887923a7e (codex-23, packet P1) and review commit after it: PrecisionRecordOfRun.lean TrialKinds.Reads, Reads.rateOf_eq, precision_valid_of_reads, reads_recordOfRun (the relation is inhabited for every run); reviewed by claude-15"}
     {:done true :from "r54 Q2 step 1" :c "the trial record's validity is split into the part every trial has (which steps are stored, each step, the chain, the estimates, the stop and its test, the handed belief) and the counts part (the model read from the counts, learning); the first part is proved once for a stopped run of any trial with hard or soft input, and the two existing run theorems become that plus the single-kind counts part" :where "mathlib4 c15/aif-turn 9550f4dc49 (codex-23, packet P2): RunRecord.lean TrialRecord.RunValid, CountsValid, valid_iff_runValid_and_countsValid; SoftTrialRecordOfRun.lean Trial.stoppedRecord_runValid (any trial with positive preferences summing to one and a live policy at each stored step, soft input); softRunRecord_valid is that plus the counts part. Not as asked: the hard run's run part is not derived from the general theorem (its record stores said, not a point vector); the counts parts are proved alone and the earlier whole proofs are deleted (51e67270bd, packet P2b); reviewed by claude-15"}
     {:done true :from "r54 Q2 step 2" :c "the specification of a trial with kinds that stops and forgets: per-kind likelihood and preference counts, first-state and habit counts and transitions as in the single-kind case, the trial's first-state belief and habit read from the counts, learning with forgetting per kind and the first-state and habit counts learned as in the single-kind case; declared: one forgetting rate per table shared across kinds" :where "mathlib4 c15/aif-turn 32959005d9 (codex-23, packet P3): KindConcentrations.lean KindConcentrations, forward, trialζ, trialζ_eq_kindCounts, learnForgetting, learnForgetting_pos, learnForgetting_one_a, learnForgetting_one_c, oneKind_learnForgetting_tables. As written, learning takes the run's statistics (received vectors, state estimates, transition statistic, final policy posterior) as arguments; the definition that takes them from a stopped run of the kinds trial is asked for in step 3. With one kind the learned tables are proved equal entrywise; that the one-kind trial is the single-kind trial is not proved; reviewed by claude-15"}
     {:done true :from "r54 Q2 step 3" :c "the counts part of a record with kinds, mirroring that specification: each kind's likelihood and preference tables before and after, positive; the step's likelihood is the product over kinds of each kind's normalised table made precise; the preference is the product of each kind's normalised table; learning per kind with the mask; and a run of the kinds specification gives a record valid in the run part, the kinds counts part and the precision" :where "mathlib4 c15/aif-turn 585fa51f2f (codex-23; reviewed and built by claude-15). KindsRecordOfRun.lean: record_valid gives, for ONE record of a stopped kinds run, RunValid 0 (by Trial.stoppedRecordObs_runValid, not reproved), TrialKinds … 0 (Flattens at each stored step, TrialPrecision.Valid) and KindCountsValid … 0; record_next_trial: the after-tables and P.next are learnStoppedMasked's and nextRateStopped. RunRecord.lean: KindCountTables, kindVecAt, KindCountsValid. Supporting: ReindexObservations.lean, ReindexSoftInput.lean, KindsSoftRun.lean, KindConcentrations.learnStopped, SoftTrialRecordOfRun.stoppedRecordObs (a stored outcome stream on a soft step; the old constructor is its all-zero case). Hypotheses: the run agrees with the outputs; some policy with positive habit is not ruled out at each step up to the stop (OriginalRunLive, assumed); z settles the stopped precision (exists by exists_isStoppedPrecisionKind); at least one kind; the prior rate of every unmuted kind is positive. Limits: every kind observes a point at every stored step (vectors and kinds that receive nothing are r54 Q3); the record's whole-observation count fields are placeholders and CountsValid is not claimed for it; the stopped precision relation is not tied to the TrialRun form of r54 Q4; no worked instance; not yet read by claude-11."}
     {:done true :from "r54 Q3" :c "a step at which some kinds received and others did not is a soft step over the disjoint union of the kinds' outcomes: the kernel is each kind's precise likelihood row, the vector each kind's received vector (a point, a soft vector, or zero for nothing), and the soft likelihood over the union is the product over kinds of the per-kind ones, with factor 1 for a kind that received nothing; so no new step theorem is needed; in learning that kind's vector is zero; in the precision rate its term is left out, by the run's mask" :where "mathlib4 c15/aif-turn fc8942fcc5 (codex-23; statements and header read, all AIF built and axioms printed by claude-15). KindsRecordOfRun.lean is generalised from point vectors to per-kind vectors v with a mask rcv (MaskedVectors): kindTableAt stores rcvK := rcv t, vecK := v t; record_valid gives RunValid 0, TrialKinds … 0 and KindCountsValid … 0 for one record; record_valid_points is the earlier all-points theorem as a corollary (one application, no proof kept twice); record_kindVecAt_unreceived, learn_a_step_unreceived, precision_rate_step_unreceived: a kind not received at a step contributes zero to learning and to the precision rate. The factor 1 for a zero vector is KindsSoftRun.softLikelihood_kind_zero. Added hypothesis: at every stored step some kind received (hsome). Limits: a step at which no kind received is not constructed (it needs the receipt \"nothing\", and the constructor always stores a vector); the stored whole outcome and whole vector mean something only when every kind received a point; liveness is still a hypothesis (r55 F3); no worked instance."}
     {:done true :from "r55 F1" :c "the record of a step with kinds ties the soft input the step received to the kind tables: the kind tables carry a numbering of all the kinds' outcomes side by side and each kind's received vector; for a soft receipt the kernel is each kind's precise likelihood row under that numbering, and the received vector and the vector learning reads are the kinds' vectors under it; a record whose beliefs come from a kernel or vectors unrelated to the tables is refused; learning and the precision rate read the per-kind vectors directly, a kind marked not received has the zero vector, and the whole outcome is asked only when every kind received a point" :where "mathlib4 c15/aif-turn ae90b7c6c8 (codex-23; structures diff read whole and all AIF built by claude-15). RunRecord.lean: KindTables gains nΩ, tagged, vecK; TrialKinds.vectors (a kind not received has the zero vector, a received one a nonnegative vector) and TrialKinds.input (the soft receipt's kernel is Az under tagged, its vector is vecK under tagged; the whole vector ℓ is tied only when every kind received a point, since no whole vector has given non-point marginals in general, and no kinds clause reads ℓ otherwise); KindTables.Points; Flattens.outcome asked only under Points; rateOf and kindVecAt read vecK; kindVec_eq_vecK_of_points. PrecisionRecordOfRun.lean and KindsRecordOfRun.lean repaired; record_valid and precision_valid_of_reads keep their statements. Limits: a kinds record's receipt is soft or nothing, never an observed outcome; the numbering tagged is per step and not forced equal across steps; no worked bad record shows the refusal."}
     {:done true :from "c15 review of P5a" :c "a step with kinds at which no kind received can be recorded: the clause tying a step's soft input to the kind tables is asked only when some kind received, so that such a step is the receipt \"nothing\" as the mask clause says, and the two clauses do not contradict each other" :where "mathlib4 c15/aif-turn 51ced73a7c (claude-15): TrialKinds.input takes the premise that some kind received."}
     {:done true :from "r55 F2" :c "a record with kinds does not show whole-observation counts as numbers: where the trial record's likelihood and preference counts over whole observations are not recorded they are absent, not 1; the single-kind theorems are unchanged" :where "mathlib4 c15/aif-turn 4d882592f6 (codex-23 6b29b8799d, 6bd855cf99; RunRecord.lean diff read whole, all AIF built and axioms printed by claude-15; one fix by claude-15). RunRecord.lean: WholeCounts (the four tables); TrialRecord.wholeCounts : Option WholeCounts, so the four are present or absent together; CountsValid and Valid gain whole_present and state their likelihood, preference and learning clauses on the stored tables; RunValid unchanged; TrialRecord.Carries asks both records to have them. No accessor returns a default. Single-kind records store some; runRecord_valid, softRunRecord_valid, check_sound and the level theorems keep their statements. RationalCheckTrial.lean: QOneStep.check_absent, the good one-step record with the counts removed is refused (evaluated in the kernel). KindsRecordOfRun.record_wholeCounts_none. Fix by claude-15: PrecisionRecordOfRun.recordOfRun stored zeros as present counts; it now stores none. Limit: two records with kinds cannot satisfy Carries, which is stated for whole counts only; carrying per-kind counts between runs is record_next_trial, not a record relation."}
     {:done true :from "r55 F3" :c "for a run with kinds, that no policy is ruled out is derived from the positivity of the per-kind counts (every entry of the union kernel is positive), leaving only the hypothesis that some policy has positive habit" :where "mathlib4 c15/aif-turn 3c9594020b (codex-23; diff read whole, all AIF built and axioms printed by claude-15). KindsRecordOfRun.lean: rawKernel_pos (every entry of the union kernel is positive, including a muted kind, whose exponent is 0); originalRunLive_of_habit (from ∃ π, 0 < c.e.weight π, by Trial.softBeliefUnder_isSome_of_pos); record_valid_of_habit takes that in place of the liveness hypothesis. No hypothesis was added. record_valid, with liveness as a hypothesis, is kept."}
     {:done true :from "r55 F4" :c "the kinds relations name the trial's kind table once: one bundled validity for a record with kinds (kind tables, precision, per-kind counts), so that a record cannot use one table for the tables relation and another for the counts relation" :where "mathlib4 c15/aif-turn 3c9594020b (codex-23; diff read whole, all AIF built and axioms printed by claude-15). RunRecord.lean: TrialRecord.KindsValid R k kt P kc ε (run, kinds, counts), added with nothing else changed; KindsRecordOfRun.record_kindsValid proves it at 0 for the record of a stopped kinds run."}
     {:done true :from "r55 F5" :c "the header of the stopped-precision module says that a run to its planned length is a stopped run with stop at the planned length, so for soft input the stopped relation covers the planned-length case; what is not bridged is observed outcomes against point vectors only" :where "mathlib4 c15/aif-turn 3c9594020b (codex-23; diff read whole, all AIF built and axioms printed by claude-15). KindsSoftRun.lean header (2cb46771bb): a soft run to its planned length is a Trial.Stopped with stop at the planned length, where the final test obligation is vacuous and the turns, settling and earlier failed tests are still required; not bridged: observed outcomes in a hard TrialRun against point vectors."}
     {:done true :from "r56 Q2" :c "a sequence of trials with kinds has a relation on records: the per-kind counts after one trial are the counts before the next, the first-state and habit counts likewise, the rates and the test bound are equal, and the next trial's prior rate follows from the precision record; and the record of the next trial of the specification is proved to satisfy it" :where "mathlib4 c15/aif-turn 4b3a432b0b (codex-23; diff read, all AIF built and axioms printed by claude-15). RunRecord.lean: TrialRecord.KindsCarries R R' kc kc' P P' k k' (counts_a, counts_c, counts_de, rates, follows), added with nothing else changed. KindsRecordOfRun.lean: record_carries: the record of any stopped run of the kinds trial read from the learned counts (nextConcentrations) at the next prior rate (nextPriorRate) carries from the first record; no hypothesis beyond the two runs. Note: commit ab863151a1 does not build alone; its proof is corrected in 4b3a432b0b."}
     {:done true :from "r56 Q1 nit" :c "the headers say that in a record with kinds the vector over whole observations stored with a step is read only at a step where every kind received a point, and that a step with kinds is recorded as reading vectors, never as an observed outcome" :where "mathlib4 c15/aif-turn 4b3a432b0b (codex-23; diff read, all AIF built and axioms printed by claude-15). KindsRecordOfRun.lean header and the doc comment of TrialKinds.input: the whole vector is read only at an all-points step; a kinds step is .soft when any kind received, .nothing when none did, never .said; same does not compare the numbering across steps."}
     {:done true :from "r56 Q3" :c "the executable check covers a record with kinds: a run-only check sound to the run part, with the existing check as that and the whole-counts part together; the kinds tables with the tie of the step's input to them; tempered tables certified from stored logarithms, both at the step's prior precision and at the settled precision that the rate reads; the precision record; the per-kind counts; sound to the bundled validity at a stated multiple of the tolerance; two passing worked records (one kind receiving nothing at a step; one kind receiving a spread-out vector) and nine refused ones (unrelated kernel; table at the wrong precision; a rate leaving out a kind; a rate tempered at the prior precision; next rate not following; learning added to a kind not received; non-zero vector for a kind not received; muted kind with non-zero precision; all-points step with the wrong whole outcome)" :where "mathlib4 c15/aif-turn 9df1e9de52 (codex-23, packets P6a to P6f; each reviewed, all AIF built and axioms printed by claude-15). RationalCheckTrial.lean: checkRun, checkRun_sound (to RunValid), QCountsValid.sound; check = both, check_sound unchanged. RationalCheckKinds.lean: QKindTables, QKindCountTables, QTrialPrecision; QKindCounts.sound (same tolerance); QTemperCert, QTempered.sound (error δ + e^{2(B+1)δl} − 1, at most 2δ under a tested side condition); QFlattens.sound at (3 + 2·nK)δ; QPrecisionCert at the settled precision, qrateOf, rateSlack (computed), QPrecision.sound at the given ε; QTrialKinds.sound (including input: the receipt's kernel against Az under the numbering, its vector against vecK, the whole vector under Points); checkKinds_sound: passing implies KindsValid at ε. RationalCheckKindsExample.lean: two whole records (two kinds, two outcomes each, two states, one policy, two stored steps) pass checkKinds in the kernel, one with a kind receiving nothing and one with a spread-out vector, with KindsValid corollaries; nine refused whole records, as listed in the criterion. Generators: futon2 lean-gen/precision_record_numbers.py, kinds_run_records.py. Limits: the worked records pass at tolerance 1/2 (criterion 'c15 review of P6f'); LogCert is costly in the kernel for entries such as 1/3; a Decidable instance built with simp evaluated when compiled and was stuck in the kernel (repaired in fcf088b17c), so agreement of #eval is not agreement of the kernel; no stacked kinds record."}
     {:done true :from "c15 review of P6f" :c "a whole record of a kinds run passes the combined check at a tolerance small enough to bind: the two worked records pass at tolerance 1/2 (forced by 7 times the step tolerance 1/15 plus the computed slack of the rate), at which a clause such as 'the settled precision times the rate is 1' allows a factor of two; wanted: one whole record passing at 1/20 or tighter, or a stated reason why the kernel cannot reach it and what checks it instead" :where "mathlib4 c15/aif-turn 3c773ccfec, RationalCheckKindsExample.lean namespace TightInformative (codex-23; data read, built and axioms checked by claude-15): check_record passes checkKinds by decide +kernel at eps = 1/20 (delta 1/200, log tolerance 1/2000, 16384 series terms, about 4 s); record_valid is the KindsValid corollary; check_wrongSettled refuses a 10% error in settled precision by precision.settled. Unmuted kind has rows (1/4,3/4)/(3/4,1/4), prior precision 10000/11367, a point observation, posterior (0.724,0.276), rate update from 1.1367 to 1. Same size as before: 2 kinds, 2 states, 1 policy, 2 stored steps. Namespace Tight (cd76b81a8a, 55259f9c44) is an earlier flat record at the same tolerance; it exercises little. Limits: settled precision is exactly 1, so the settled tempered table equals the plain one; the two earlier passing records still pass only at 1/2."}
     {:done true :from "r56 Q4" :c "a level with kinds inside a stack of levels gives a valid record: kinds fed by vectors from the level below together with a kind supplied from outside, which is the form the War Machine's task level has; until then the criterion that every form of run gives a valid record stays open with this as its remainder" :where "mathlib4 c15/aif-turn 0d13622359, 9a14a90b86, ddc0968e24 (codex-23): RunRecord.lean KindsTrialRecord, KindsStackRecord, RecLevel.ofKinds, RecLevel.stackKinds; KindsLevelRecordOfRun.lean KindsStackInput.record_valid, stackKinds_exists_valid; RationalCheckKindsLevels.lean checkKindsWithLower_sound, informative passing composition and bad-lower falsifier; all AIF modules build, axioms propext/Classical.choice/Quot.sound"}
     {:done true :c "the record of a whole trial, with learning; it carries the chaining that one step cannot: the prior at a step is the previous belief pushed through the policy's last action, and F before is the previous F (r13 Q1)" :where "RunRecord.lean: TrialRecord, TrialRecord.Valid (chain_none, chain_some, chain_F, model_A/C/D/E, learn_a/c/d/e), Valid.ruledOut_stays; declared: the end-of-run estimates are recorded and not checked to be the smoothing of the recorded beliefs; transition counts are not in the record"}
     {:done true :from "r15 Q4" :c "in the whole-trial record the chained prior has exact support: it is zero at a state exactly when the previous belief pushed through the action is zero there" :where "RunRecord.lean: TrialRecord.Valid.chain_some"}
     {:done true :c "the record of two levels" :where "RunRecord.lean: TwoLevelRecord, TwoLevelRecord.Valid (descend, ascend, received, carried), Valid.lower_none_after; for the one-kind link"}
     {:done true :from "r26 (DQ5 leftover)" :c "for a step with nothing received the record marks the F term absent, not 0 (in the trial it computes to 0, since the evidence is 1; the code records no F there)" :where "RunRecord.lean: Rcv.nothing, BeliefValidNothing (logEvidence_absent), ValidRcv.logEvidence_none_of_nothing, vecAt_nothing"}
     {:done true :from "r24 (DQ4 leftover)" :c "the record of a stopped run: the stop, the temperature at the stop with no action, results of turns only for the steps before the stop; and no observation or passed-up value stored for a step after the stop" :where "RunRecord.lean: ValidAtStop, TrialRecord.Valid.step_iff/rcv_iff/smoothed_iff, Valid.step_none_after, rcv_none_after; TwoLevelRecord.Valid.passed_iff"}
     {:done true :c "several kinds of outcome as an index on the fields" :where "RunRecord.lean: KindTables, KindTables.Flattens, Flattens.obsK_eq"}
     {:done true :from "DQ2, moved on r18 Q3" :c "the step record holds the precision of each kind and its rate beside the likelihood, and G is for the whole observation (r19 Q3)" :where "RunRecord.lean: KindTables.zeta, rate0, muted; Flattens.likelihood (the step's likelihood is the product of the precise per-kind likelihoods, so GValid's G is for the whole observation); TrialPrecision"}
     {:done true :from "r34" :c "the per-kind tables record the precision the step's likelihood was computed at, which is the prior precision (one over the prior rate), and the set of muted kinds, whose precision is exactly 0; the trial's precision is recorded once for the trial, as one over the larger of the floor and the rate, the rate being the one computed from the recorded end-of-run estimates and what was received, leaving out steps with nothing received" :where "RunRecord.lean: Flattens.precision, TrialPrecision, TrialPrecision.Valid, KindTables.rateOf, Valid.zeta_pos"}
     {:done true :from "r34" :c "the trial record holds a forgetting rate and a learning rate for each table, and learning is checked as rate times the counts before plus learning rate times what was received (the live settings forget, so without this no real run has a valid record)" :where "RunRecord.lean: TrialRecord.etaA/etaC/etaE, omegaA/omegaC/omegaD/omegaE; Valid.omega_rate, learn_a/c/d/e"}
     {:done true :from "r34" :c "the stopping test: its value is recorded at each step run, it is met at the stop and at no earlier step, unless the run went to its planned length" :where "RunRecord.lean: TrialRecord.testValue, testBound; Valid.test_iff, test_met, test_not_before; declared: that the value is the entropy of the estimate is not checked"}
     {:done true :from "r34" :c "header: at the planned last step the precision equation with G = 0 forces the prior temperature (DQ4), so the stop's temperature needs no extra field; declared: the tie of a record's counts and rates to the settings file it ran under is outside the Lean" :where "RunRecord.lean header"}
     {:done true :from "r34 Q4" :c "a smallest record proved valid at tolerance 0 (one state, one outcome, one policy, no action), and the same record with one learned count off by one proved not valid; this shows the clauses are consistent and not vacuous and does not replace the proof that Turn gives a valid record" :where "RunRecord.lean: Smallest.step_validAtStop, Smallest.valid, Smallest.not_valid_of_wrong_count; the second, two-policy record claude-11 suggested is not written"}
     {:done true :from "r35" :c "the trial's precision is computed from the same per-kind tables the steps record: the tables a stored step holds agree with the trial's on the likelihood, the prior rate, the muted set, the precision, the preference and the numbering of whole observations; header slip under the smallest record corrected" :where "mathlib4 1e03cdf861 RunRecord.lean: TrialKinds (same, precision), TrialKinds.rateOf_eq; RunRecordExample.lean: TwoPolicies.valid, not_valid_of_counting_nothing"}
     {:done true :from "Joe 2026-12-15; lean-completeness-audit-codex23 L1-L7" :c "the bounded pre-Clojure freeze audit: concrete task outcomes use one joint completion/station kind and enforce stopped-with-station/pending versus completed-with-no-jam/non-pending, with positive examples and three falsifiers; the task stopping value is exactly 1-P(completed), with a forged value refused; the earlier smoothed estimates cross an explicit runtime-recomputation trust boundary; the candidate roster is finite, bounded, corpus-pinned, and carries retrieval/gating receipts while retrieval quality stays in Clojure; B is learned from pairwise smoothing under the enacted pattern/cascade binding, with a bad update refused; and the rational stacked-kinds checker now checks descent, ascent, linked/outside vectors and lower carry and is sound to KindsStackRecord.Valid" :where "mathlib4 c15/aif-turn 34fe9d78d7, 329c11a9d2, e36a5d8424: TaskModelContract.lean, RationalCheckKindsStack.lean, RationalCheckTaskContract.lean; wm-lean-supplement decisions MD-B-LEARNED and MD-JOINT-COMPLETION-STATION"
      :freeze "Lean is frozen after this criterion unless implementation supplies a counterexample"}
     {:done true :c "read by claude-11 with no open finding" :where "whistle r36 (after r34, r35), at mathlib4 1e03cdf861: no open finding apart from the two unproved criteria, which stay open"}]}
   {:id :DQ12 :kind :data :squares [MODEL PREF HABIT TEMP0 POLICIES OBS BELIEF G POST ACT HAND LEARN]
    :is "the November record's values set against the twelve squares"
    :criteria
    [{:done true :c "the values read from one record and set against the October squares" :where "section 2b of the page; data-flow-sketch.md"}
     {:done true :c "moved onto the twelve squares" :where "futon2 holes/labs/wm-contract/november-record-on-twelve-squares.md section 1 (d6b912423); the page's section 2b is not redrawn"}
     {:done true :c "each StepRecord validity clause marked: the November record would pass, would fail, or does not record it" :where "november-record-on-twelve-squares.md section 2: of 27 cells, 7 would pass, 3 would fail, 17 do not record"}
     {:done true :from "r35" :c "markings corrected: the policy's F is 'does not record' (the clause asks only that F is present exactly where a belief is, and no belief is recorded; that a value was computed and set aside is a fact about the producer); the G-sum markings say they take the one recorded belief as each class's belief; counts 7 pass, 2 fail, 19 not recorded" :where "futon2 6fb96447f november-record-on-twelve-squares.md"}
     {:done true :c "read by claude-11 with no open finding" :where "whistle r36"}]}
   {:id :DQ13 :kind :model :squares []
    :is "declared and left: action by most mass with no sampling; the likelihood precision stated but not learned in a trial, no transition precision, no pruning of policies; novelty for transitions and first state; the asymmetry between upper perception and learning; upward reweighting of preferences and habit; no generative process; a lower level's run always passes up an estimate (Level.estimate is total), so a lower run that ends with nothing to pass up is not stated (Received.lean, Declared)"
    :leave-declared true
    :criteria
    [{:done true :c "each is declared in a module header" :where ":aif-specification :declared-reductions"}]}
   {:id :DQ14 :kind :data :squares [OBS PREF MODEL]
    :is "which kinds of outcome there are: the four-way split is one dimension of preference; the rest are particulars of the War Machine, not of the theory"
    :joe "2026-12-13: \"It is worth looking into what 'kinds' are available. The previous 4-way split featuring stop-the-line and 3 others was no doubt a preliminary take, and only one dimension of 'preferences'. So the details here are not 'formal' but have to do with particulars of a Deleuzian War Machine.\""
    :criteria
    [{:done true :c "an inventory with sources: the kinds the code has, what a click records that is not a kind, the April channels and modes, and a reading of what the war machine texts add" :where "holes/labs/wm-contract/outcome-kinds-inventory.md"}
     {:done true :c "Joe's corrections to the inventory, and which kinds to take up" :where "Joe 2026-12-13: \"Those candidate kinds are good; NB on 'opening', kinds themselves could be extensible later too\". Read as: the four candidates (opening, exteriority, declared or recovered, sovereignty) are taken up beside the three the code has; whether the click-record candidates and the April channels are also taken up was not said"}
     {:done true :from "r14 Q5" :c "the inventory corrected against the code: two kinds in code and one read off a record; five endings, not four; thirteen channels and the vocabulary file the code names is absent; the tripwire channel's preferred range and health sign disagree; six modes and one override" :where "outcome-kinds-inventory.md sections 1 and 3"}
     {:done true :from "Joe 2026-12-13" :c "the set of kinds can grow: a kind is added without restating the others (see DQ1), and a run can mint a new kind, which is itself an opening" :where "mathlib4 AddKindInformation.lean: wholeG_addKind (the other kinds' terms are unchanged), KindCounts.mint with AddKind's conservativity; outcome-kinds-inventory.md (minting is an instance of opening)"}
     {:done true :from "Joe 2026-12-13 (kinds extensible); r14 Q4; moved from DQ1 on r16 Q5, since conservativity does not need it" :c "adding a kind, at a fixed belief: the total correlation of the predicted outcomes grows by the mutual information between the new kind and the old ones, which is nonnegative; so G for the whole observation grows by the new kind's risk and ambiguity, less its novelty, plus that" :where "AddKindInformation.lean: Modal.newInformation, totalCorrelation_addKind, newInformation_nonneg, wholeG_addKind; novelty apart: PrecisionLearning.lean KindCounts.noveltyWhole_addKind"}
     {:done true :c "for each kind taken up: its levels with a 'could not say' level, which level of the model observes it, its producer in a run, and whether any policy can change it" :where "futon2 holes/labs/wm-contract/outcome-kinds-taken-up.md section 1 (19936fd2b); the four candidate kinds' levels are proposals for Joe to correct"}
     {:done true :from "r19 Q3" :c "whether the War Machine's likelihood precision is one per kind, one per state, or both" :where "Joe 2026-12-14: one per kind for now, carried; one per kind and state may come later. Lean: PrecisionLearning.lean Modal.precisionRateKind"}
     {:done true :from "r21 Q4" :c "the upper level of a pair for per-kind counts: learning from the soft per-kind vectors passed up (FactorLink.upKind), assembled with FactorLink.join so that two levels with several kinds and factors are a level; forgetting for per-kind counts, the same definition kind by kind (r28 Q5); and its stopping form, which is what would use FactorLink.entropyAtMost (r24)" :where "mathlib4 13b2a0bb60 KindsUpper.lean: KindCounts.forget, StoppingUpper.ofKindCounts, Level.stackKinds, stackKinds_totalSteps_le; the lower level's test is FactorLink.entropyAtMost"}
     {:done true :c "each kind taken up checked against a run record: the value is there, or the record does not hold it" :where "outcome-kinds-taken-up.md section 2: observed for 2 of 7, counts for 2, the raw datum for 1, a prediction only for 1, nothing for 1"}
     {:done true :c "the kinds as the index of StepRecord's observation and preference fields (with DQ11)" :where "mathlib4 RunRecord.lean: KindTables, Flattens (likelihood, preference, outcome)"}
     {:done true :from "r33 K1" :c "corollary: a new kind whose counts do not vary with the state has mutual information 0 with the others, which recovers AddKind's results" :where "AddKindInformation.lean: KindCounts.newInformation_addFlat"}
     {:done true :from "r33 K2" :c "the tied case stated: a precision per kind is one that does not depend on the state; its prior rate is one per kind, and its rate is that plus the sum over states of the per-state terms; 'per kind' is proposed for the War Machine and the choice is Joe's" :where "PrecisionLearning.lean: Modal.precisionRateKind, precisionRateKind_eq, exists_kindSettled; outcome-kinds-taken-up.md section 3 (the proposal)"}
     {:done true :from "r33 K3" :c "at the upper level a kind with no linked factor is observed directly, from outside the pair, as the reference does (spm_MDP_VB_X.m:550, read by claude-11), and learns from that; nothing received applies only where the outside supplies nothing" :where "mathlib4 OutsideKind.lean: Level.withOutside, outsideJoin, up_outside, StoppingUpper.ofKindCountsOutside, ofKindCountsOutside_learn_a, Level.stackOutside; read by claude-11, r38: the criterion can be ticked"}
     {:done true :from "r37 D2" :c "stated as a wrapper on the lower level: a run of the wrapped level is a lower run together with the vector the outside supplied during it, one per upper step; the lower level's stopping test reads only its own part of the estimate; the upper level reads the two parts through per-kind tables (or under the hypothesis that the likelihood is the product of its two marginals); the outside kind learns from the vector supplied when the lower estimate sums to one, as a hypothesis of the theorem" :where "OutsideKind.lean (Supplied, Level.withOutside, up_outside with the sum-to-one hypothesis, up_linked; header Declared: one vector per upper step, the lower level's stopping is its own, marginals exact for a product likelihood)"}
     {:done true :from "r33 K4" :c "minting a kind between trials is adding a kind with flat counts: no belief, posterior or action changes at that moment (AddKind); declared: the new kind's outcome levels are fixed at minting, its preference counts are a parameter that is then learned, and the observation that led to minting is not itself counted" :where "AddKindInformation.lean: KindCounts.mint, mint_eq; header Declared (Minting)"}
     {:done true :from "r34" :c "declared: through the per-factor join a kind with no linked factor is forgotten once per run and never added to, so at a rate below one its counts shrink and its novelty grows without bound, drawing G towards a kind the pair cannot observe (Smith's eq. 34 forgets regardless); this goes away once such a kind is fed from outside" :where "KindsUpper.lean header; ofKindCounts_learn_unlinked_a, _c"}
     {:done true :from "r35" :c "the document of kinds taken up says: whether the run completed is part of the task level's hidden state, so that completion and relevance are independent given the state; an outcome only known at a later click (taken up later; recovered afterwards) is a separate kind observed at that later click, not a second observation about the earlier one; unblocking has no producer and is not taken up until it has one; nothing received means no F term and no term in the precision's rate; the per-kind or per-state question is put to Joe together with carrying the precision, since as specified the precision has no effect" :where "futon2 6fb96447f outcome-kinds-taken-up.md section 1 (three points; taking up and recovering split off) and section 3"}
     {:done true :c "read by claude-11 with no open finding" :where "whistle r36 (after r33, r34, r35): no open finding apart from the r33 K3 criterion (open) and the items that are Joe's"}]}
   {:id :DQ15 :kind :model :squares [MODEL LEARN OBS]
    :is "learning the likelihood precision from a run"
    :from "claude-11 r19 Q3, 2026-12-13: what DQ2 leaves once the precision and its update are stated"
    :criteria
    [{:done true :c "the update takes its belief from the run's end-of-trial state estimate and its outcome vectors from the outcomes observed, as per-kind learning does" :where "mathlib4 PrecisionLearning.lean: KindCounts.precisionRateTrial, IsTrialPrecision, learnTrialζ"}
     {:done true :c "which precision the next trial uses is stated" :where "PrecisionLearning.lean header (The precision is inferred within a trial): the prior precision again; KindCounts.priorPrecision"}
     {:done true :c "a floor on the rate, or the gradient form (B.20) with a stopping rule, so that a precision always exists" :where "PrecisionLearning.lean: Modal.flooredUpdate, FlooredSettled, exists_flooredSettled, exists_floored_fixed"}
     {:done true :from "r28 Q5" :c "declared: the precision's rate is not forgotten; the book's update (B.14 to B.19) has no forgetting rate and no source for one is known" :where "PrecisionLearning.lean header Declared"}
     {:done true :c "a muted kind in the trial with a precision, against the trial without that kind: beliefs equal and F differing by a constant, as an instance of the scaled-likelihood statements, with its novelty term stated" :where "PrecisionLearning.lean: KindCounts.addKind, muteNew, readsThrough_muted, beliefUnder_muted, freeEnergy_muted, noveltyWhole_addKind"}
     {:done true :from "r33 P2" :c "the precision is inferred within the trial, as the book has it (B.14 a prior with a fixed rate; B.19 and B.20 updated beside the states) and as the reference restarts the policy temperature (spm_MDP_VB_X.m:433-434): the trial's turns are computed at the prior precision, the trial's precision is the settled one computed from the prior rate and that trial's own end-of-trial beliefs, and the next trial starts again from the prior rate. Nothing is carried between trials" :where "PrecisionLearning.lean header; KindCounts.priorPrecision, IsTrialPrecision"}
     {:done true :from "r33 P2" :c "with a floor on the rate a settled precision always exists, proved: at each kind and state the rate depends on the precision only through that entry, and the floored update is a continuous map of an interval into itself" :where "PrecisionLearning.lean: precisionRateOn_eq_scalar, continuousOn_rateScalar, rateScalar_le, exists_floored_fixed, exists_flooredSettled, exists_isTrialPrecision"}
     {:done true :from "r33 P2" :c "declared: the beliefs that enter are from a run made at the prior precision, and a joint fixed point of beliefs and precision is not stated; carrying the precision or its rate from trial to trial has no source in Parr 2022 or Smith 2022 and is stated only as a variant" :where "PrecisionLearning.lean header Declared"}
     {:done true :from "r33 P1" :c "a step at which a kind received nothing is left out of that kind's sum (the zero vector would move the precision on a step with no observation); a 'none due' level is an outcome and counts" :where "PrecisionLearning.lean: Modal.precisionRateOn, precisionRateOn_all; RunRecord.lean KindTables.rateOf"}
     {:done true :from "r33 P5" :c "declared: a muted kind's precision is fixed at 0 and kept out of the update; the constant in F counts the steps at which the muted kind received an outcome" :where "PrecisionLearning.lean header Declared; FlooredSettledOff"}
     {:done true :from "r33; Joe's residual" :c "Joe's word: whether the War Machine wants the precision carried between trials (the item's title says learning; the literature infers it within a trial)" :where "Joe 2026-12-14: \"Let's go with carried 'one per kind' for now, we could extend to 'one per kind and state' later\""}
     {:done true :from "Joe 2026-12-14" :c "the precision is carried between trials, one per kind: what one trial infers is the next trial's prior, so the next trial's turns are computed at it; stated in Lean with what is and is not sourced, and with the earlier within-trial form kept as the case of no carrying" :where "mathlib4 7f83f54b90 PrecisionLearning.lean: PrecisionSettings, carriedRate, priorPrecision, priorPrecision_carried; header section Carried between trials"}
     {:done true :from "r37 D1" :c "carrying: the next trial's prior rate is the floored mixture of this trial's rate and the first prior rate, with a forgetting rate for the precision that is a setting (at 1, the rate alone is carried); the shape stays at 1 and is declared not stated; muted kinds are not carried; declared: with no forgetting old trials weigh as much as new ones, a run of well-predicted outcomes drives the rate to the floor, and a low precision recovers when outcomes are typical" :where "PrecisionLearning.lean: PrecisionSettings.omega, carriedRate, carriedRate_muted, floor_le_carriedRate, carriedRate_of_omega_one, carriedRate_le; header declarations"}
     {:done true :from "r38" :c "the carried rate is tied to a run: the trial's precision per kind is defined on a run of the trial at the carried prior precision (0 on muted kinds, else settled with the floor on that run's estimates and outcomes), it exists, and the next prior rate is the carried rate of the rate at that precision" :where "PrecisionLearning.lean: KindCounts.IsTrialPrecisionKind, exists_isTrialPrecisionKind, nextRate, priorPrecision_nextRate"}
     {:done true :from "r34" :c "muted kinds are a set given as a parameter: their precision is 0 in the turns and in the trial's precision, and the settled precision is asked, and exists, off that set" :where "PrecisionLearning.lean: Modal.FlooredSettledOff, exists_flooredSettledOff, flooredSettledOff_none, KindCounts.priorPrecision, priorPrecision_muted"}
     {:done true :from "r34" :c "the header says what the specification implies: with turns at the prior precision and nothing carried, the trial's precision changes no belief, F, G, choice or count in any trial; it is a reported quantity" :where "PrecisionLearning.lean header (What that implies)"}
     {:done true :c "read by claude-11 with no open finding" :where "whistle r35, at mathlib4 9a7057a3e3 (PrecisionLearning.lean); the criterion asking Joe's word stays for him"}]}]
  ;; Rule (Joe, 2026-12-13): "any changes should probably feed through the defproject rather than hotfixing
  ;; the Lean itself so we don't desync". So: a finding from a review becomes a criterion here first, with
  ;; :from naming the finding; the Lean commit that meets it names the item and criterion (DQ11.2); then the
  ;; criterion is ticked with :where. No Lean change to these modules without a criterion it answers.
  ;; Rule (Joe, 2026-12-13): where a paper's printed equation disagrees with the paper's own derivation, the
  ;; specification follows "the repaired literature", with a comment or footnote saying an inconsistency was
  ;; corrected. Instances: novelty in Turn (eq. 42 against eq. 58); the precision update (B.19 against B.17).
  :diagram-queue-rule {:finding-becomes-criterion-first true :lean-commit-names-criterion true
                       :unruled "which criteria may be ticked without claude-11's reading (at present: any, with the item's last criterion being its reading)"}
  :diagram-queue-working-on nil
  :diagram-queue-closed [{:id :DQ1 :at "2026-12-13" :lean "mathlib4 c15/aif-turn f4a150b165" :read-by "claude-11, whistle r17"}
                         {:id :DQ2 :at "2026-12-13" :lean "mathlib4 c15/aif-turn 30c9441388" :read-by "claude-11, whistle r19" :answered-by "Joe: each kind counts in full; a likelihood precision weights a kind; the repaired literature; a muted kind may still be explored"}
                         {:id :DQ3 :at "2026-12-13" :lean "mathlib4 c15/aif-turn 96b129ac4c" :read-by "claude-11, whistle r22"}
                         {:id :DQ4 :at "2026-12-13" :lean "mathlib4 c15/aif-turn e31f9e049a" :read-by "claude-11, whistle r25"}
                         {:id :DQ5 :at "2026-12-13" :lean "mathlib4 c15/aif-turn a6acb62d78" :read-by "claude-11, whistle r27" :answered-by "Joe: the pattern accepted as clear"}
                         {:id :DQ6 :at "2026-12-13" :lean "mathlib4 c15/aif-turn 90e5b4205d" :read-by "claude-11, whistle r30" :answered-by "Joe: state it in Lean" :held-code "the habit is updated and forgotten inside an open trial; fix is to replay closed trials only"}
                         {:id :DQ7 :at "2026-12-13" :lean "mathlib4 c15/aif-turn 88cc925cb3" :read-by "claude-11, whistle r33" :modules "CascadeOfSquaresFollow, CascadeBuild"}
                         {:id :DQ9 :at "2026-12-13" :lean "mathlib4 c15/aif-turn 4344b98908" :read-by "claude-11, whistle r33" :modules "PrecisionCensus"}
                         {:id :DQ10 :at "2026-12-13" :lean "mathlib4 c15/aif-turn 4344b98908" :read-by "claude-11, whistle r33"}
                         {:id :DQ8 :at "2026-12-14" :lean "mathlib4 c15/aif-turn 88cc925cb3" :read-by "claude-11, whistle r33" :answered-by "Joe: the pattern is clear enough"}
                         {:id :DQ14 :at "2026-12-14" :lean "mathlib4 c15/aif-turn 251c05d9a9" :read-by "claude-11, whistles r36, r38" :modules "AddKindInformation, KindsUpper, OutsideKind, PrecisionLearning" :answered-by "Joe: the kind levels are OK; one precision per kind; unblocking's producer is a later extension"}
                         {:id :DQ15 :at "2026-12-14" :lean "mathlib4 c15/aif-turn 251c05d9a9" :read-by "claude-11, whistle r39" :modules "PrecisionLearning" :answered-by "Joe: carried, one per kind for now"}
                         {:id :DQ12 :at "2026-12-13" :doc "futon2 holes/labs/wm-contract/november-record-on-twelve-squares.md (6fb96447f)" :read-by "claude-11, whistle r36"}
                         {:id :DQ11 :at "2026-12-15" :lean "mathlib4 c15/aif-turn freeze-audit series beginning 34fe9d78d7" :read-by "bounded completion audit; implementation counterexamples reopen it"}]
  ;; Worked through on 2026-12-13 at Joe's direction (DQ7 to DQ15 built with claude-11 reading) and
  ;; NOT closed: what each still waits for. :joe is a question for Joe; :lean is Lean work nobody has
  ;; done; neither is a finding from a reading.
  :diagram-queue-waiting []
  ;; Joe's answers, 2026-12-14, to the four residual questions of 2026-12-13:
  :joe-2026-12-14
  {:precision "carried, one per kind for now; one per kind and state could come later"
   :dq8-pattern "clear enough (accepted)"
   :kind-levels "OK with me (the levels proposed in outcome-kinds-taken-up.md, with taking up and recovering split off)"
   :unblocking "saved as a residual: its producer can be added as an extension later, after the checks"
   :next "the three pieces of Lean: Turn gives a valid record; an executable check; an upper kind observed from outside"}
  ;; Joe's answers, 2026-12-14 (second set), to the six questions on the task level's kinds
  ;; (~/storage/c15/dispatch-2026-12-14/kinds-shapes-codex23.md):
  :joe-2026-12-14-kinds
  {:first-kinds "candidate B: completion, relevance and ready gain, to get a reasonable model working; the further kinds of outcome-kinds-taken-up.md are a bonus round later"
   :unblocking "a legitimate outcome, part of Giraffe; Thor of the Gauntlet council knows about it"
   :linked-kind "yes. A cascade is also a design pattern in a suitable sense (not necessarily equality): a pattern is a predictive unit, 'in regard to this tension, for these reasons, take this action', implicitly because that eases the tension; the BECAUSE is a warrant for the action, not itself the prediction. Work out how the link works for a single design pattern first, then build up to cascades"
   :nothing-or-not-observed "Joe, same day, asked again in full: a run stopped with no work delivered is a case of stop-the-line; the other three outcome classes apply to completed work, and a stoppage is overtly a stoppage of play, not one of them. There may be a small trace of another outcome (a stop on a related problem against one on an unrelated problem). From the predictive standpoint the prediction is that the machine delivers work; if it stops the line it also does so for a reason, to improve or learn something. His example: a paper jam in a laser printer; stop-the-line comes with an indicator of where the jam is so that it can be repaired from outside, and the jam in no way corresponds to a completed print job. claude-15's reading, not Joe's words: on a stopped run the relevance kind receives nothing (no fourth outcome 'not observed'), and where the line stopped is a candidate kind of its own that receives only on a stopped run"
   :precision "carry it per kind at the task level"
   :none-due-refused "Joe, same day, on claude-11's proposal (r57 D4) that relevance on a stopped run be an outcome 'none due': no. 'None due' would mean the job aborts on a jam; modern printers continue the job after the jam is cleared. He does not know yet whether that is the behaviour wanted for the War Machine, but 'none due' would give the machine a pass to give up, abort or abstain and claim nothing was owed, 'which is just laziness by another name'. Tied to the pattern reading: it cannot claim 'none due' if it knows there is a tension to resolve or ease. claude-15's reading, not Joe's words: what is owed belongs to the task and its tension, not to the run; on a stopped run relevance is still due and has not arrived (nothing received at that step); it arrives on the run that completes the task; 'no jam' on a completed run is a real outcome of the where-stopped kind, since there nothing is owed"
   :abstention "Joe, same day: 'abstained' specifically does NOT mean nothing is due. The only way the machine can abstain without sounding like a spoiled brat is to produce a readable incident report or some such; it cannot simply be an electronic Bartleby. Found by claude-15: the two abstained runs among the live receipts both stopped at the stage selection with the error 'War Machine selection produced no addressable action'; each carries a typed refusal (one: zero posterior mass, an observation impossible under the policy; the other: target class required) in a machine-readable map with parts omitted at a depth limit; neither has a report written for a reader, and the terminal receipt's :abstention-status is nil"
   :logs-without-copies "Joe, same day: a crucial requirement for the Clojure layer: yes we want logs, but we cannot repeat the same mistakes about saving multiple copies of data unnecessarily. Measured by claude-15: data/wm-runs is 2.8 GB in 1504 files (865 run records, 265 selection records, 131 terminal publications; the three largest files 317, 317 and 258 MB); one stopped run record of 2026-11-07 is 5.2 million characters, of which :decision is 47 percent, :outer/selection 26 percent and :run-ending-classification 19 percent; in it the target's name occurs 9937 times, and the failure kind and stage are each written 4 or 5 times in different places"
   :inspectable-outputs "Joe, same day: another requirement for the Clojure / actual implementation: when the machine makes things (including incident reports in whatever agreed form), he should be able to inspect those. The Field Desk / Morning Bulletin infrastructure built earlier was 'pretty bad / not useful'. He proposes looking at https://github.com/djgoku/compilation-history as a way of tracking stop-the-lines and successful builds: 'a good start'. Read by claude-15 (its README, through a summariser; not the source): an Emacs package (29.1+, built-in SQLite, GPL-3.0) that records every M-x compile in a SQLite database with command, directory, start and end time, exit code, killed status, full output, git branch and commit; a table view with full-text search and filters state:running/success/failure/killed; recompile from history. No documented function to insert a record for something not started by compile"
   :pending "Joe, same day, on claude-11's r58 proposal of an outcome 'pending' (owed, not yet observed) for relevance on a stopped run: 'pending' is OK. What it means in practice: (1) the tension has not been resolved or significantly eased; (2) the selection of patterns was not helpful; (3) therefore 'pending' is a learning signal for pattern selection and other things. So the implication of stop-the-line is not just 'work is owed' (as with the printer) but also 'the way we do things around here has to change', which is the more interesting part"
   :pattern-reading "Joe, same day: 'your pattern reading is quite good' (the lower run is one application of a pattern; its state is the state of the tension; the THEN action's table is the prediction; the BECAUSE is the warrant and sets the starting counts)"
   :where-the-line-stopped "Joe, same day: NOT deferred; needed in the first model. In earlier implementations errors were fed back into the machine as standard tasks so it could self-heal, which led to long backlogs and worse jams; but without knowing where the jam occurs it cannot be healed or repaired. So the first model has a fourth kind: where the line stopped, received only on a stopped run. Found by claude-15 in the records: every one of the 14 stopped runs among the live receipts has [:failure :stage] and [:failure :kind] in its run record (stages: selection 4, revision-wait 2, author-wait 2, occurrence-square-authoring 2, selected-target-reading, artifact-binding, reviewer-dispatch, cascade-resume 1 each); across 184 November and December run records, 126 have :failure and 74 of those a :stage; the last stopped record lists 235 open stop lines. The stage vocabulary in full_loop_runtime.clj and full_loop_runner.clj has about 30 values and is not a fixed set"
   :first-extra-kind "residual, after the Clojure model works"}
  :residual-extensions
  [{:what "A-self-heal: the machine's own repair of a stop, fed back as something it can choose to do" :from "Joe 2026-12-14" :when "explicitly deferred until the machine runs stably, that is until the known bugs are fixed from outside; if not available by 2027-01-15 it is future work. Joe: it was the first of the A- series (algorithm) abilities, it caused many headaches when errors were fed back as tasks, it should be included later, and he would be surprised if self-repair had no theoretic justification in active inference. Until then: a baby War Machine that goes to Claude for help. The first model still OBSERVES where the line stopped (the fourth kind); it does not act on it"}
   {:what "the further kinds of outcome-kinds-taken-up.md (exteriority, declared, sovereignty, opening, taking up, recovering), each with its classifier" :from "Joe 2026-12-14 (kinds)" :when "a bonus round after the Clojure model works with completion, relevance and ready gain"}
   {:what "a producer for the unblocking kind" :from "Joe 2026-12-14" :when "after the record checks; until then the kind is wanted and has no counts"}
   {:what "a likelihood precision per kind and state" :from "Joe 2026-12-14" :when "later, if wanted"}]
  ;; Order (claude-11, r12; claude-15 agrees): DQ1, DQ4, DQ3, DQ11, DQ5, DQ2, then the rest. DQ4 needs DQ1's
  ;; linked factors; DQ3's interface carries DQ4's length run; DQ11 records the shapes those three fix;
  ;; DQ5 is a reading of the code and can run beside any of them; DQ2 waits on Joe's answer.
  :diagram-queue-order [:DQ1 :DQ2 :DQ14 :DQ4 :DQ3 :DQ11 :DQ5 :DQ15 :DQ7 :DQ8 :DQ9 :DQ10 :DQ12 :DQ6]
  :diagram-queue-review {:by "claude-11" :record "~/storage/c15/whistle-2026-12-13/w12.md, r12.md"
                         :drawing "three wires were wrong or missing in the Lean-derived drawing (what is handed down needs the transitions and the policies; learning takes the smoothed beliefs and the final posterior; what is handed down passes between levels); corrected the same day. The link between levels is still not drawn as a source"}
  ;; Moved off the defproject into Lean on 2026-12-13 (stated, not reviewed by claude-11, not ruled):
  ;;   O1 (occurrence), O3 (two data judged to correspond), O9 (how Construction relates to the October
  ;;   module): CascadeOfSquares.lean and its header. The October figure's four Lean gaps: see
  ;;   :design-questions. Their rows stay in :shortfalls for the record.
  :build-plan
  [{:stage 1 :is "finish the abstract Lean specification" :changes-code false :who [claude-15 joe]
    :parts [{:part :turn   :status :done :at "mathlib4 c15/aif-turn 5d93f9ad8b, DarkTower/AIF/Turn.lean"}
            {:part :trial  :status :done :at "mathlib4 c15/aif-turn 5a132d43bf, DarkTower/AIF/TrialLearning.lean"
             :ruled "Joe 2026-12-13: C is learned (Parr 2022 eq. B.12); tuning the definition of C is to be attended to later"}
            {:part :levels :status :done :at "mathlib4 c15/aif-turn 03175d8133, DarkTower/AIF/SelectThenAct.lean"
             :is "the selected task is data for the inner trial; the inner run is the outer observation"}
            {:part :construction :status :drafted :at "mathlib4 c15/aif-turn 51459ad9d2, DarkTower/AIF/Construction.lean"
             :is "a cascade is a SET of double squares with an order (one maker per particular, no cycle,
                  every need supplied by the situation or another square's THEN); it is not a sequence.
                  Actions are got out by the enabled frontier: what the cascade offers now, several
                  squares with no order among them, applied together. The theory's policy is 'follow
                  this cascade'."
             :corrected "768dc39f50 had defined a cascade as a sequence (Joe 2026-12-13; his 2026-10-05
                         ruling: a semilattice, not a list)"
             :built-on ["WarMachine/FittedSquarePattern.lean" "WarMachine/CascadeOrder.lean"
                        "WarMachine/Proof2/CoApplicationKernel.lean"]
             :ruled "Joe 2026-12-13: BECAUSE is needed, it is the common ground of the pattern; made concrete by
                     data like the other parts: the causal factors behind the rationale may or may not exist in
                     a given situation (mathlib4 bb56fe1c57)"
             :ruled-connected "Joe 2026-12-13: 'I think cascades should be connected.' In the Lean as
                               IsCascade.connected (mathlib4 c15/aif-turn). The empty set counts."
             :ruled-empty "Joe 2026-12-13: 'it is fine and appropriate to retain it as a \"do nothing\"
                           construction' (isCascade_empty; the October module excludes it)"
             :counting "Joe 2026-12-12 (spoken) and 12-13: one doubled square is eight things, four pattern
                        parts and the four data fitted to them. At one meeting corner there are four of
                        those: the THEN of one square with its datum, the receiving part of the other with
                        its datum; three when one datum serves both. Four is a count at the corner, not a
                        reduced model of the square."
             :to-study ["fitting" "the join of the build layer and the enact layer" "what each layer observes"
                        "task selection as build-then-draw"]
             :existing-work-to-build-on
             ["holes/labs/wm-contract/CASCADE-SPEC-v3-draft-2026-10-05.md sections 2 to 4 (occurrence = the
               four maps; combination by shared objects; quality order)"
              "mathlib4 DarkTower/WarMachine/ThreeHalvesBlend.lean (Square, Gluing with a correspondence
               map, Policy = squares + gluings + application order)"
              "mathlib4 DarkTower/WarMachine/WantStep.lean (one observed step: a reader's verdict on one
               pattern)"]
             :study-findings
             [{:question "is today's DoubleSquare the shadow of October's Square?"
               :found "no: they are the two squares of the double square. ThreeHalvesBlend.Square is the
                       pattern (four small theories and the four maps inside the pattern) with no situation;
                       DoubleSquare is four sets of particulars with no maps. The occurrence that joins them
                       (four maps from the pattern's parts to particulars) is not stated in ThreeHalvesBlend;
                       it exists in Clojure (futon2.aif.three-halves-square/build-from-situation-maps,
                       occurrence-square-registry)."
               :differences
               ["Gluing identifies a whole corner with a whole corner by a bijection at the pattern level;
                 Meets asks for one shared particular"
                "Gluing allows any pair of roles; Policy.constructionOrder keeps only gluings with exactly
                 one blend end, which is the shape of Meets"
                "October's cascade verdict is well-formed and connected; IsCascade is one maker, no cycle,
                 every need supplied, and does not ask for connection"
                "applicationOrder_independent: verdict and construction order do not depend on application
                 order; its meaning is left to an external ApplicationOrderLaw, the place the third layer
                 would fill"]
               :status :read-only-nothing-built}
              {:question "who does the matching in fitting?"
               :found "in the code as it stands, a reader: occurrence-square-authoring prompts an agent for
                       the four situation mappings (element and source each); the machine validates and
                       voids on a missing part. Not yet a ruling on what the Lean should say."}]
             :generates "a cascade is a pattern language (Joe 2026-12-13; Alexander's term). It generates
                         action sequences, not uniquely (Generates; two_generated_sequences, 969f8a30c8). No
                         proof that the orders agree is sought."
             :sources-for-the-third-layer
             ["futon5a/essays/moran-1971-agent-cascades/reading-moran-1971.md"
              "Moran 1971, Architectural Record March 1971 pp. 129-134 (metameso.org/~joe/docs/TPMoran.pdf):
               the operating procedure of a production system, step 5 'choose one of them'; the system 'is
               non-deterministic'; the designer 'can decide which pattern to apply next'"
              "futon4/holes/mission-lifecycle.md: IDENTIFY MAP DERIVE ARGUE VERIFY INSTANTIATE DOCUMENT, the
               usual kinds of action in a mission, each unique to circumstances (Joe 2026-12-13)"]
             :third-layer {:status :stated :at "mathlib4 c15/aif-turn e9f9aa0990"
                           :is "a trial that enacts a selected cascade: an action is one coherent finite unit
                                generated by it; a singleton is one fitted square, a larger unit co-applies a
                                sub-cascade, and the empty unit is the no-op. A policy is a sequence of such
                                non-repeating supplied units (GeneratesUnits, IsUnitEnactmentOf); one unit is
                                selected at a step and all members of that unit enact together. Nesting remains
                                Process and threeLayers in SelectThenAct.lean"
                           :joe "2026-12-13: 'Maybe we need a *third* layer in our AIF hierarchy, not only to
                                 build the cascade, but to select concrete action sequences from it'; 'our
                                 theory-stick isn't a different theory after all, just a more articulated
                                 version of hierarchical AIF'"}
             :mission-phases {:joe "2026-12-13" :not-in-lean true
                              :IDENTIFY "like task selection; sets the prior"
                              :MAP "gathering the data layer that ARGUE subsequently fits"
                              :ARGUE "roughly analogous to cascade construction"
                              :VERIFY "corresponds to action selection"
                              :unassigned [:DERIVE :INSTANTIATE :DOCUMENT]}
             :not-stated ["fitting a library pattern to particulars" "judged correspondence of two particulars"
                          "where a tension comes from; free parameters" "the search and when it stops"
                          "changing cascade part-way through a trial"]}]
    ;; Open items O1.. (renamed from S1.. on 2026-12-13: S1-S6 are claude-11's labels for the six
    ;; steps of removing the judge, scripts/wm_supplement_page.py :33-44).
    ;; Shortfalls of the Lean as it stands (Joe 2026-12-13: book-keep them here). Each closes by a
    ;; Lean statement or by a ruling that it is out of scope; :traced says whether the existing work
    ;; that bears on it has been read.
    :shortfalls
    [{:id :O1 :is "no occurrence: October's Square holds the four pattern parts, DoubleSquare the four
                   data; nothing holds all eight" :state :open :traced true
      :closes-by "an Occurrence definition, four maps from a Square's parts to particulars, with
                  DoubleSquare as its image"}
     {:id :O2 :is "who judges the fit is not stated" :state :open :traced :partly
      :note "the code uses a reader (occurrence-square-authoring); WantStep states a reader's verdict
             with error rates"
      :closes-by "fit stated as an observation, or a ruling"}
     {:id :O3 :is "two data judged to correspond (four at the corner) is not stated; only the shared
                   datum (three at the corner)" :state :open :traced true
      :closes-by "Meets generalised to a recorded correspondence"}
     {:id :O4 :is "what the cascade-building layer observes" :state :open :traced true
      :found "futon3/library/cascade-construction/README.md (claude-7, 2026-09-17, drafts): state is the
              partial cascade plus beliefs about each candidate pattern, interpretation and grain;
              actions are the twelve construction moves; two moves are mainly epistemic and their
              results are what is observed: run-it-on-a-real-case and
              separate-construction-from-meaning-review. In the Lean the slot is
              SelectThenAct.witness; what is missing is the outcome type it lands in."
      :closes-by "naming the build layer's outcomes: fit verdicts per occurrence, the result of a run on
                  a real case, a reviewer's corrections; Joe to confirm"}
     {:id :O5 :is "task selection as build-then-draw has only prose" :state :open :traced :partly
      :closes-by "an instance of SelectThenAct over the task-selection library"}
     {:id :O6 :is "the build layer and the enact layer are not joined in one definition" :state :open
      :traced true :closes-by "threeLayers instantiated with Construction"}
     {:id :O7 :is "two readings of following a cascade (apply what is offered together; one generated
                   sequence) were both in the module"
      :state :closed-by-ruling :traced true
      :ruled "Joe 2026-12-16: an action policy may contain individual patterns or coherent sub-cascades;
              no pattern is the no-op. One generated coherent unit is selected at a step, and every member
              of that selected unit is co-applied. Lean: GeneratesUnits and IsUnitEnactmentOf; the older
              single-square Generates/IsEnactmentOf remains the serial special case."}
     {:id :O8 :is "tensions and free parameters; the search and when it stops; changing cascade within
                   a trial" :state :open :traced :partly
      :found "stopping: cascade-construction/hand-over-when-acting-is-worth-more (draft 2026-09-17): stop
              when handing over is worth at least as much as the best further move; in the Lean that is
              hand-over as one action of the build layer, compared by G like the others, so no new
              rule. Search: WarMachine/F11OpenCascadeSearch.lean (2026-10-10) judges every member of a
              pinned domain by an outside authority and takes the first admissible in a priority
              list; that is exhaustive and is not a choice by G, so it is not built on. Tensions and
              free parameters: not traced."
      :closes-by "a ruling on which are in scope for stage 1"}
     {:id :O9 :is "the Construction header does not say how it relates to the October module"
      :state :open :traced true :closes-by "written with O1"}
     {:id :O10 :is "the Lean tree has at least eight structures named Cascade or CascadePolicy across 27
                    files (CascadeSpec.Cascade, CascadeEFE.Policy, ThreeHalvesBlend.Policy,
                    StructuralCascade, ExecutableCascade, PeripheralCascadePolicies.Cascade,
                    ArrangedCascade, BoundedCascade, ...); today's IsCascade is one more"
      :state :closed-by-ruling :traced false
      :ruled "Joe 2026-12-13: a census of cascade structures is 'the bullshit job that
              cascade-construction-on-the-fly totally obviates'. No census. The older carriers are left
              alone and are not built on unless named in a module's header; Construction.lean names
              the ones it uses."}
     {:id :O12 :is "the build layer in Construction.lean chooses a whole cascade in one step (its actions are
                    sets of squares); the construction library describes building move by move on a
                    partial cascade, which is what construction on the fly means"
      :state :open :traced true
      :closes-by "the build layer stated as a trial of several steps whose state is the partial cascade
                  and whose actions are moves, hand-over among them; the one-step version kept as its
                  special case"}
     {:id :O11 :is "settled temperature: existence not shown; agreement with PrecisionFromObservation
                    and the census TwoLevelModel not checked" :state :open :traced :partly}]
    :handover-readiness
    {:assessed "2026-12-13, claude-15"
     :verdict :not-yet
     :stage-1 "bounded once Joe rules O8's scope and confirms O4's outcomes: then O1, O2, O3, O4, O5, O6,
               O9, O12 as Lean statements, O7 and O11 as statement or ruling"
     :stage-2 "bounded: two choices times six parts of the turn, and the 44-row frozen list"
     :stage-4 "not bounded and no packet can be written until stage 2 names the differing parts"
     :remaining-tracing ["O8: tensions and free parameters"]}
    ;; Whistle exchange with claude-11, 2026-12-13 about 03:10-03:30Z, at Joe's request. Full text:
    ;; ~/storage/c15/whistle-2026-12-13/ (w1, r1, w2, r2). Positions both seats agree, each from the
    ;; theory or the record; none is Joe's ruling.
    :agreed-with-claude-11
    [{:on :O8 :position "changing cascade within a trial is out of scope: SPM fixes the policy set for the
                         whole time loop (spm_MDP_VB_X.m :445)"}
     {:on [:O2 :O4] :position "the build layer observes readers' verdicts: fit per occurrence, the result of
                               a run on a real case, a review; one Lean statement after WantStep. Fit is an
                               observation, not an action of the choosing layer"
      :caveat "the reader's measured error rates have no data: the reader-rate lanes went in acb73f61b;
               codex-3's unmerged 023efeeaf restores them as records only"}
     {:on :turn :position "T actions and T+1 observations is SPM's trial: MDP.T is the number of outcomes
                           (:10), action only if t < T (:1038), learning after the loop over t = 1..T
                           (:1112-1118). The Clojure records the last outcome before learning
                           (outer_state.clj :239, :256)"}
     {:on :want-level :position "the want level is the same Trial with a posterior; WantChoice.lean
                                 (27eb7d1ad0, argmin of G) is superseded; the three want_execution tie tests
                                 test something withdrawn"}
     {:on :O8 :position "tensions and free parameters are deferred from stage 1; neither seat knows a Lean
                         statement or passage that puts them in the generative model"}
     {:on :click :position "trial length is not fixed by the specification; max-chain-depth 3 (e8b72f832)
                            is a bound on computation; a test that pins 3 as a trial length tests something
                            withdrawn"
      :consequence "claude-11: if a click is one outer trial with one action, the task choice sees only
                    the common step-0 F before acting; outcomes reach it through the posterior at the end
                    of the trial and through learning (SPM with T = 2). The within-trial machinery built
                    for R14 (choice at t >= 2, beta carried) is then the inner level's"}]
    :what-claude-11-built
    {:source "its own account, whistle r1 and r2; not checked by claude-15 against the diffs"
     :is "the task choice as a trial-based posterior: 61 futon2 source commits c1061e275..bc65a7072, Lean
          Q11Posterior (6f6c897ba0), R20Step learning steps"
     :scored-over "ordered chains of up to 3 task picks from the hand-written step lists
                   (executable-steps.edn); not a set of squares. It agrees Joe's 'out of date' is fair"
     :three-clicks "its own reading (12-10), not the literature and not Joe"
     :construction "nothing built"
     :c-learned "in Lean (advanceCTrial) and replayed in task_learned_model.clj, never called on a click;
                 the click uses the makeup's 55/35/5/5. No reason beyond not wired"
     :known-defect "the F check at enactment (canonical-f-consumed?, deleted in 708a2bbc1) is missing: an
                    action can be enacted whose F the posterior never computed"
     :never-run "no real multi-click trial has run; every F > 0 came from fixtures or rehearsal"}
    :stage-4-estimate
    {:source "claude-11, by files touched; it has not read the 61 commits one by one"
     :replaced ["outer_menu.clj" "selection_cascade.clj" "outer_select.clj (chain-variants, giraffe-ordered,
                 max-chain-depth, the candidate build)" "futon3 library/task-selection/executable-steps.edn"]
     :parameters-change ["selection_canonical_g.clj" "selection_shared_prediction.clj"
                         "selection_remaining_g.clj" "task_trial.clj"]
     :kept ["task_posterior" "task_policy_free_energy" "task_epoch_choice" "task_learning"
            "task_learned_model" "task_a_replay" "policy_precision" "outer_state trial-observe and closing"]
     :commits "about 30 in kept files, 25 in parameter files, 10 replaced or rewritten"
     :task-level-fixed-parts 8
     :separate "the want level restated onto the shared machine (full_loop_runner's want posterior,
                reading-policy-class-free-energy)"}
    :for-joe []
    :joe-2026-12-13-after-the-whistles
    {:branches "hold; note their existence here as variants that need triage (see :held-variants)"
     :tokens-and-want-choice
     "not ruled in the abstract: 'these are implementation specific details that are not part of AIF.
      If our AIF model is complete we can then look at the implementation details *in practice* as we
      do the needed computing.' We may still specify such features in Lean, 'but there is no point
      going into Clojure implementation or fine-tuning of our operational vocabulary until we have
      locked in the AIF specification.'"
     :deferred-until-the-aif-specification-is-locked
     ["which slot tokens fill (the token belief removed in acb73f61b; four red-test files wait)"
      "where today's want choice (among reading policies) belongs among the three layers"]}
    ;; Seven futon2 branches with commits not on main (claude-11, whistle r3, checked by it with
    ;; git cherry; not checked by claude-15). HELD. Each is a variant to triage against the locked
    ;; specification, not a merge queue. Other c32/readiness-*, c32/ticket-prep-4 and c32/p4-horizon
    ;; branches are also held and are not red-test fixes.
    :held-variants
    [{:branch "codex/red-r20-reading-beta-test" :tip "1927d756c" :seat codex-19 :touches :test-only}
     {:branch "codex/red-full-loop-runner-test" :tip "59234a6bd" :seat codex-16 :touches :test-only}
     {:branch "c32/red-uniform-run-record" :tip "f150e088c" :seat claude-32 :touches :test-only
      :note "2 restated, 9 left failing"}
     {:branch "codex/red-measured-a-decision-test" :tip "bdbb5bded" :seat codex-3 :touches :source-and-test
      :note "023efeeaf puts back in cascade_decision.clj what acb73f61b removed (rate lanes, measured A),
             recorded only and never read; turns one cascade-decision-test assertion red"}
     {:branch "codex/red-wm01-bindings-test" :tip "9b6957808" :seat codex-4 :touches :test-only}
     {:branch "codex/red-theta-consumption-test" :tip "f4c2d4623" :seat codex-17 :touches :test-only
      :note "2 restated, 2 left failing; a comment '(F = 0)' needs correcting"}
     {:branch "codex/red-standing-enacted-policy-test" :tip "e29783ad6" :seat codex-5 :touches :test-only}]
    ;; What locking the AIF specification takes (claude-15's list, 2026-12-13, drawn from the "does not
    ;; claim" sections of Turn, TrialLearning and SelectThenAct; not yet read by Joe). These are
    ;; first-authority items, the theory itself. The O items above are second-authority, our
    ;; pattern-and-cascade formalism, and come after. Each closes by a Lean statement or by a
    ;; reduction declared in a header with its literature reference.
    :aif-lock-list
    [{:id :A1 :is "a settled temperature exists; relation to PrecisionFromObservation" :state :open
      :found "the reference does not solve the equation: 16 half-steps (spm_MDP_VB_X.m :244, :963-974).
              PrecisionSettled is our strengthening, labelled so in the Turn header. Existence argued by
              hand (intermediate value), for betaPrior > 0 and G finite on some policy; not in Lean"}
     {:id :A2 :is "beliefs are filtered" :state :open
      :found "for F a filtered belief is enough under exact inference (chain rule; claude-11). For the
              beliefs it is not: the reference uses smoothed states for what is passed up (:655) and for
              learning a (:1124-1126) and d (:1167)"}
     {:id :A3 :is "beliefUnder against the census exactBeliefAt" :state :open
      :found "the reference reads the first observation at step 1 (:844-846), as beliefUnder does;
              exactBeliefAt is the prior before it. One update relates them; theorem owed"}
     {:id :A4 :is "no generative process" :state :closed-by-declaration
      :found "Parr 2022 refs/parr2022.txt:1250-1261 and :7747-7748; declared in the Turn header
              (mathlib4 33d0492ec5)"}
     {:id :A5 :is "counts added to c by a trial" :state :open
      :found "the reference adds eta times the outcome vectors, only where c > 0, and c may be per step
              (:1146-1157); under a link the outcome vectors are the ascended ones"}
     {:id :A6 :is "how the levels join" :state :partly
      :found "the reference joins levels by the upper STATE belief, not the action: predicted outcome
              O = A.x, lower initial prior D = link.O, a whole lower trial, then O = link'.X passed up as
              soft evidence; at every upper step including the first (spm_MDP_VB_X.m :445, :589-590,
              :647, :655, :768-771; Da Costa 2020 A.4). Stated in DarkTower/AIF/DeepLink.lean (mathlib4
              7a006b8b32, 33d0492ec5): Link, descend, ascend, the soft update with the hard observation
              as its point-mass case, and SelectThenAct as a case on the descending side under two
              stated assumptions"
      :review "claude-11, whistle r5: two problems found and recorded in the header; it recommends
               restating SelectThenAct in the reference's form with the present form as a corollary"}
     {:id :A7 :is "what the selected task supplies" :state :partly
      :found "the lower level's prior over its initial state; optionally its preferences and habit
              (linkC, linkE, :625, :638). The first is stated (Trial.withInitial, lowerTrialAt_rest);
              the other two are not"}
     {:id :A8 :is "how inner learning reaches a later inner run" :state :open
      :found "spm_MDP_update(MDP.MDP(t), mdp(t-1)) (:563-568); that file is not in our copy of SPM and
              neither seat has read it"}
     {:id :A9 :is "the first outer observation" :state :open
      :found "in the reference it comes from a lower trial like every other (:445); SelectThenAct takes
              it as given"}]
    ;; The AIF specification: state after 2026-12-13. Worked through with claude-11 over eight whistles
    ;; (~/storage/c15/whistle-2026-12-13/, w1..w8 and r1..r8); claude-11 read the reference source and
    ;; reviewed each module; it made no edits. Its verdict (r8): on the theory side nothing further is
    ;; owed. Joe has not yet read this and has not declared it locked.
    :aif-specification
    {:state :complete-pending-joe
     :at "mathlib4 branch c15/aif-turn, tip 96d6e91d78; worktree ~/worktrees/mathlib4-c15-turn; not merged
          to darktower"
     :builds "lake build DarkTower.AIF.DeepTrial DarkTower.AIF.PrecisionExists DarkTower.AIF.Construction:
              success, no sorry in the nine modules"
     :modules
     [["Turn.lean" "one trial: per-policy belief and F, G over future steps, posterior, precision, action"]
      ["Smoothing.lean" "beliefs revised by later observations; F is the surprise of all observations so far and is the same read at any step"]
      ["SoftPerception.lean" "perception on soft outcomes; a turn from any perception; a hard observation is the point-mass case"]
      ["TrialLearning.lean" "counts a b c d e; one learning step over soft outcome streams, learning rate, smoothed beliefs"]
      ["PrecisionExists.lean" "a settled precision exists, so a turn has a result"]
      ["SelectThenAct.lean" "the simple picture: the action sets up the inner process, a hard outcome comes back"]
      ["DeepLink.lean" "the literature's link: starting belief and habit handed down, what is passed up, carrying lower learning"]
      ["DeepTrial.lean" "a run of two linked levels in the reference's form, with upper learning"]]
     :headline-theorems
     ["Trial.freeEnergy_eq_at_any_step" "Trial.softYields_point" "Trial.exists_yields"
      "Trial.exists_softYields" "Trial.beliefUnder_eq_exactBeliefAt" "DeepRun.yields_of_certain"]
     ;; Carried as declared, each written in the header of the module concerned. claude-11's final list
     ;; (whistle r10, 2026-12-13), which replaces the earlier fifteen.
     :declared-reductions
     ["exact inference in place of mean-field marginals and the process theory's prediction-error dynamics"
      "F scored at filtered beliefs, equal to the smoothed exact F; the free energy of a trajectory is not defined"
      "the full F with policy and precision terms (Parr B.16-B.17) is not stated"
      "precision: existence proved, uniqueness not shown, the reference's 16 half-steps not stated"
      "G covers steps after t, so 0 at the last step; the reference includes the current step"
      "novelty for the likelihood only: eq. 42's expectation under eq. 57's form; not eq. 56 (digamma), not eq. 58's product; none for b or d"
      "a soft input is read by the paper's expected log over lower states (deep temporal models Fig. 2 eq. 2.a); the reference's log of the expected likelihood is defined for comparison only"
      "what passes up is the lower posterior (the paper's asynchronous schedule); the upper prediction is used twice"
      "upper learning of a and c uses link'.X while upper perception uses D and X; they agree under a one-to-one link"
      "D, C and E are handed down (C and E through the predicted outcome); upward reweighting by linkC and linkE is not stated"
      "b is weighted by the final posterior (Da Costa eq. 32); the reference weights by the posterior at the later step"
      "c is one vector; per-step C from above is not learned; C is read as the mean"
      "lower trials have a fixed length (the paper ends them at an uncertainty threshold, 1/64 nats); one lower structure"
      "two levels in DeepRun"
      "one state factor and one outcome modality"
      "no generative process (Parr 2022)"
      "action by most posterior mass; no sampling at an action precision; ties not fixed"
      "the likelihood precision is stated (LikelihoodPrecision.lean) but no trial learns it; no transition precision, no Occam's window, no pruning of policies"
      "no forgetting, no Bayesian model reduction between trials"
      "two relations to older Lean modules not proved (PrecisionFromObservation; learning masses against smoothedBelief)"]
     ;; Joe 2026-12-13: 'given that there are 20 limitations listed ... I'm concerned that we might not be
     ;; ready to dive into Clojure yet. However that list may be out of date.' Checked: the list is
     ;; current (each item is in a header at 96d6e91d78). Sorted by kind on the overview page.
     :the-twenty-sorted
     {:papers-followed-where-code-differs 5
      :exact-statement-or-agent-boundary 3
      :proofs-and-relations-not-done 4
      :narrower-than-the-literature 8
      :recommended-before-any-code-is-aligned
      ["several state factors and outcome modalities (the machine's observations have many channels)"
       "the literature's form of the join for more than two levels (the working model has three layers)"
       "a lower trial that ends on a condition, not after a fixed number of steps"]
      :status "Joe 2026-12-13: 'I agree with making three changes at minimum before we work on the Clojure.'"
      :joe-on-outcome-kinds "we had four 'classes' of outcomes but that is pretty meagre compared to the different outcomes that could be observed or sought"
      :first-of-three
      {:module "DarkTower/AIF/Modalities.lean, mathlib4 c15/aif-turn 1a0b75e0a2; builds, no sorry; not yet read by claude-11"
       :states ["Modal: one likelihood per outcome kind over a finite index type that is a parameter; a whole observation is one outcome of each kind; the joint likelihood is the product and is a ForwardModel, so Turn and the rest apply unchanged"
                "ambiguity is the sum over kinds, exactly (ambiguity_whole)"
                "risk against a product preference = sum of per-kind risks + total correlation, which is nonnegative (risk_split, totalCorrelation_nonneg, sum_risk_le, risk_whole)"
                "Factored: per-factor transitions and initial states, one action per factor; the predicted state under a policy is the product of per-factor predictions (rolloutState_forward); the belief after an observation is the exact joint belief, where the papers use a product (mean field)"]
       :found "spm_MDP_G.m forms the distribution over whole observations, so the reference code agrees with the whole-observation form"
       :eq-A3 "read 2026-12-13 from the 2018 printing Joe supplied (refs/friston2018deep.pdf p. 498): G = (1/M) sum over steps and kinds of per-kind risk plus ambiguity. The paper states the per-kind average; the code computes the whole-observation form with no 1/M. Lean f498d426aa: kindAverageG (paper), wholeG (code), wholeG_eq (they differ by the factor M and the total correlation). By the 2026-12-13 ruling the paper's form is the specification's; putting it into Trial.expectedFreeEnergy is not yet done"
       :also-read-there ["A.2: F is the per-factor marginal free energy averaged over the N factors; by the lemma A.5 it is the log evidence at its minimum, which is what Turn states exactly"
                         "A.4: policies are sigma(-F - G) in this paper, with no habit and no precision"
                         "A.3: the preference of kind m is conditioned on the upper level's state, which is PreferenceLink"]
       :on-hold
       {:joe-2026-12-13 "this question about G and M is hard to answer without knowing more about what we are talking about. I think maybe we should put the Lean specification of AIF on hold b/c we are into fine-tuning 'which AIF treatment exactly' and my sense is that this will go much better if we start to build the *data flow model* for the War Machine ... the quality assurances that are created are distinct from a map of 'what is sent from node to node'"
        :state-at-hold "mathlib4 c15/aif-turn a786b90863. Nine modules reviewed complete by claude-11 at 96d6e91d78. Modalities stated, not covered by the verdict. Not started: counts per kind, link per factor, more than two levels, ending on a condition. Not ruled: which G for several kinds"
        :next-instead "the data flow model: for each of the 53 wires of aif-harness-wires-2026-10-04.json (drawn by scripts/aif_cascade_squares.py, page wip/aif-cascade-squares.html), what a run actually sends: producer, the record and field it travels in, its shape, the consumer, and whether it is sent, recomputed on the far side, computed and unread, or absent. That page says of itself: 'No corner is yet fitted to actual records of a run; the fitted half so far is words, not data.'"
        :records-for-the-data-flow-model
        {:checked "2026-12-13, by filename and run id over Lucy's whole filesystem and zone's storage, notes and futon2/futon3c data"
         :lucy-ladder "the ladder clicks of 2026-11-11..13 (Langton loop and the rest; run ids in zone ~/notes/wm-ladder/RUN-1.md) left their artefacts and commits, e.g. futon2 8ab76ecb9 and data/wm-d-task-enactment/T-ladder-02-langton-loop/run-record.edn (the task's own output, 1 KB), but no tick-run-record of those clicks was found on Lucy or zone; ~/wm-sandbox/checkpoints on Lucy is empty and the sandbox wm-runs holds six records dated 10-29..11-07"
         :lucy-tmp "six 2-second no-op records from /tmp/wm-seat-test on Lucy copied to zone ~/storage/c15/lucy-wm-seat-test-2026-11/; selection not reached in any; not useful"
         :zone-last-full-loops "futon2 data/wm-runs: 22 records from 2026-11-01..07 with no failure and outcome :grounded-progress; the latest are 2026-11-07-ebafc353, -e2a5debe, -0aa3ff9d. The two later records (11-25 f16d14b7, 12-04 ca312a0d) ended in selection"
         :use "fit the wires after selection from a 2026-11-07 record, and say on each wire which record it was read from; the code has changed since (the token-belief carry was removed in acb73f61b, among others), so a wire read from November is a November fact"}
        :first-facts ["latest run record: futon2 data/wm-runs/tick-run-record-2026-12-04-ca312a0d-....edn, 332 MB, ended at :selection (:failure :stage)"
                      "its :outer/selection holds 13 cascades with scores, field facts, 191 admitted items; the per-square readings in LEVELS of aif_cascade_squares.py are claude-11's by whistle, not checked against a record"]}
       :design-questions
       {:joe-2026-12-13 ["if ... we need to align our data layer and the AIF layer to make decisions, possibly *this* is where we need to start using design patterns"
                         "let's try to resolve the remaining issues with new design patterns. /home/joe/code/futon3/library/aif/ exists as a place to put them. Rather than trying to maintain multiple specifications, let's delete the old section and merge it into the defproject which will remain authoritative"]
        :authority "this defproject. Section 5 of wip/aif-cascade-squares.html ('Where the Lean layer itself has a gap', from claude-11 2026-12-12) was deleted from the page on 2026-12-13 and its four items are the first four rows here"
        :read-against "futon2 data/wm-runs/tick-run-record-2026-11-07-ebafc353-...edn; holes/labs/wm-contract/data-flow-sketch.md; section 2b of the squares page"
        :status-of-every-pattern "draft by claude-15 2026-12-13, for Joe to correct; none ruled"
        :questions
        [{:id :two-fs
          :was "Two Lean definitions of F, nothing joining them: AIF/Terms.variationalFreeEnergy (lik, prior, q) with the complexity term, and Holes.variationalFreeEnergy (precision, error), a half mean of weighted squared error. No Lean F for what a click computes"
          :since "Turn.freeEnergy is one F for a whole trial and Smoothing proves it is minus the log evidence; the Holes quantity is still called F"
          :pattern "futon3 library/aif/the-belief-is-carried-and-f-comes-with-it.flexiarg"}
         {:id :belief-update-for-a-removed-path
          :was "The Lean states the update for the token path whose Clojure was removed; none for the class belief or the task choice"
          :since "Turn.beliefUnder states the update for any trial; the record shows a belief at the task choice and no update step"
          :pattern "futon3 library/aif/the-belief-is-carried-and-f-comes-with-it.flexiarg"}
         {:id :the-two-levels
          :was "Stated separately: the task choice's Lean uses a posterior, the want choice's Lean is the strict minimum of G; nothing states they are one posterior, F and G applied twice"
          :since "SelectThenAct and DeepTrial join two levels; three levels and the record's two differently shaped choices remain"
          :pattern "futon3 library/aif/each-level-is-a-run-to-the-level-above.flexiarg"}
         {:id :the-square
          :was "FittedSquarePattern and FittedPolicyG (5 December drafts) import only each other. No Lean states a cascade as squares joined THEN to IF, HOWEVER or BECAUSE"
          :since "The row was out of date when written on 2026-12-13: Construction.lean (draft, same day) already states squares meeting at corners (DoubleSquare, Corner, Meets, IsCascade: one maker, no cycle, supplied, connected). What was missing was the join to October's ThreeHalvesBlend.Square"
          :joe-2026-12-13 "the Lean code does talk about cascades, but we have a bit of a free hand to talk about what a 'cascade' is. We have previously specified patterns as blends relative to 3/2 categories. The double-square formalism is a minor change. The joining at boundaries is a bit more complicated but this is where recalling Figure 1 from Moran ... which is actually from Alexander's 'A Pattern Language Which Generates Multi-Service Centers'"
          :now "mathlib4 c15/aif-turn, DarkTower/AIF/CascadeOfSquares.lean (builds, no sorry; claude-15's proposal, not reviewed, not ruled): Occurrence = a Square plus the particular each element of each of its four parts is fitted to (the eight things; O1). Joining = a partial map from one square's blend into a receiving corner of another, not an isomorphism of whole parts; agreement up to a relation R on particulars, with R = equality the shared datum and any other R two data judged to correspond (O3). holds_inter_nonempty: a joining that agrees by equality shows as Construction.Meets. IsCascade: joinings well formed and agreeing, no chain of arrows leads back, connected, every corner element supplied by a joining or by the situation; zero squares allowed"
          :two-joinings-into-one-corner
          {:joe-2026-12-13 "it is possible that in some cases the joining is just a parallel data transfer, not a blend. I imagine that the theory of monads or the BV logical material that we already surveyed could be useful ... a 'degenerate' blend is one that strictly juxtaposes the inputs, whereas another degenerate one is one that simply identifies them"
           :lean "mathlib4 c15/aif-turn 1 commit after 5a1cd9572f: overlap (what two joinings both supply; the part of a ground), Juxtaposed (overlap empty; parallel transfer), Identified (images equal), card_supplied_add_card_overlap (together = one + other - overlap), image_empty_of_juxtaposed_of_identified, juxtaposed_of_disjoint_yields"
           :found "Construction.IsCascade's 'no particular has two makers' forces every pair of joinings into one corner to be juxtaposed. The December cascade is the all-parallel case: no blending happens at a corner"
           :bv "in futon5a holes/excursions/E-the-dark-tower-2.md's reading, juxtaposition is the tensor. Identification, an order between feeders (seq) and a choice between them (either suffices) are different and an overlap does not tell them apart; not stated"
           :carrier "particulars are in a Finset, so two feeders fitted to the same particular count once. Two independent sources saying the same thing would need a multiset to count twice; not stated. This is the monad point: which collection the corner's data lives in decides whether equal inputs are identified or kept side by side"}
          :the-drawing-as-a-cascade
          {:joe-2026-12-13 "let's see if we can represent the diagram that we described formally in these terms; if we can, that's a good proof that we can represent complex cascades. There's still the question of how the data flows through to settle and maybe the formal structure can help us sort that out"
           :lean "mathlib4 c15/aif-turn fe6aaa6aec: DarkTower/AIF/CascadeOfSquaresDrawing.lean, generated by futon2 scripts/aif_cascade_squares_lean.py from aif-cascade-squares-v1.json. isCascade: the 19 squares and 45 meetings are a cascade (well formed, agreeing, no chain leads back, one piece, every corner supplied), proved by decide. settles / not_before: all have yielded after 7 rounds, not after 6"
           :not-represented "the four maps inside each square are left empty; a quantity is fitted to itself; the 8 wires to the next turn appear only as what the situation supplies"
           :rounds ["1: Horizon, Commitment temperature, Preferences, the model" "2: Class C-tau, Token C-tau, Structured observation"
                    "3: Belief state, the candidates, Scan observation model" "4: Prediction error, the rollout, Free energy F"
                    "5: Channel precision, Expected free energy G" "6: Belief update, the posterior" "7: Enactment, Structure learning"]
           :on-settling ["within a turn the cascade gives a schedule: each square once, seven rounds"
                         "a cascade has no loop, so quantities that must settle together are either inside one square or carried to the next turn; the 8 carried wires are the ones that would close a loop"
                         "the drawing puts Commitment temperature in round 1 with no input from G or the posterior, which come in rounds 5 and 6. In the model the temperature and the posterior are settled together (beta = beta0 + (pi - pi0).G). So in this drawing that settling is not shown: it is either inside the posterior's square, or the temperature used is last turn's. The November record has both: 16 iterations inside selection, and a prior carried from the run before"]}
          :the-lean-drawn-as-a-cascade
          {:joe-2026-12-13 "now we are close to getting a unified picture of the formal model (Lean AIF) and the informal design (picture). I suspect that the drawing is the one that is incorrect b/c we have been quite careful with the formal model"
           :done "section 0 of wip/aif-cascade-squares.html: one step of a trial drawn from the Lean definitions (tables LEAN_* in scripts/aif_cascade_squares.py, each square with the definitions it was read from). 12 squares, 23 meetings, 3 things carried to the next step, 6 to the next trial; fills in 5 rounds. Proved a cascade: mathlib4 DarkTower/AIF/CascadeOfSquaresLeanTurn.lean"
           :where-the-october-figure-differs ["belief state and belief update are one square, per policy, with F yielded alongside; F goes only to the posterior"
                                              "prediction error and channel precision are not in the Lean (exact update; declared)"
                                              "posterior and temperature are one square, settled together; only the starting temperature comes from outside. The figure had the temperature as a round-1 source"
                                              "G takes the novelty weight; the figure has no wire for it"
                                              "the rollout is inside G; horizon is a parameter, not a quantity"
                                              "preferences are one square (one preference per step), not three"
                                              "enactment is two squares: action, and what is handed to the level below (the predicted outcome, not the chosen action)"
                                              "learning yields five sets of counts, once per trial; the figure has E and the likelihood counts, every turn"]
           :status "claude-15's reading of the Lean into squares, especially which corner each quantity lands on; not reviewed. Sections 1 to 6 of the page, including the record section 2b, still follow the October figure"}
          :why-not-gluing "October's Gluing is an isomorphism between whole parts. In Alexander's drawing a circle has several arrows in; several land on one corner, each supplying some of its elements. An isomorphism of whole parts cannot say that; a partial map can"
          :figure "refs/alexander1968-msc-cover.jpeg (the right way up), refs/moran1971.pdf p. 133 Fig. 1"
          :not-done ["a Gluing out of a blend as a special case of Joining (Gluing.wellFormed is private)"
                     "a corner fed by several joinings as a 3/2-colimit of what feeds it (Goguen 1999 App. B Thm 13, for connected diagrams)"
                     "Construction's results (actionsNow, follow, the allowable policies) restated for this form"
                     "one top circle, as in the drawing, is not required: the situation can supply several squares"]
          :pattern "none; this is the pattern-and-cascade layer, not active inference"}
         {:id :g-for-several-kinds
          :was "the printed A.3 (divided by M) or the undivided A.10 form"
          :pattern "futon3 library/aif/how-much-several-kinds-of-outcome-weigh.flexiarg"
          :turns-on "should a choice that watches more kinds of outcome start out less decisive? Dividing G by M is the undivided G with the prior temperature multiplied by M"}
         {:id :what-flows-back
          :was "in the record a run made real progress and wants, patterns, valence and habit did not change"
          :pattern "futon3 library/aif/what-a-finished-run-sends-back.flexiarg"}
         {:id :ending-on-a-condition
          :was "the third of the three changes agreed before code; a lower trial of fixed length"
          :pattern "futon3 library/aif/a-lower-run-ends-when-the-question-from-above-is-answered.flexiarg"}
         {:id :more-than-two-levels
          :was "the second of the three changes; the paper's join stated for two levels only"
          :pattern "futon3 library/aif/each-level-is-a-run-to-the-level-above.flexiarg"}]
        :no-pattern-yet ["one count table per outcome kind, and novelty per kind"
                         "a link per lower factor"
                         "forgetting: counts that only grow stop learning (claude-11 would raise this next)"
                         "the emoji marks on wires: try the xiaoxiang marks; where one fits the wire is a handoff between parties, where none fits it is arithmetic inside one seat"]}
       :claude-11-w11
       {:record "~/storage/c15/whistle-2026-12-13/w11.md, r11.md"
        :verdict "r10 verdict now unconditional for the nine modules at 96d6e91d78; Modalities not yet covered"
        :for-joe "which G for several kinds: the printed A.3 (per-kind, divided by M) or the paper's own derivation A.10 applied to the whole observation (wholeG, which the code computes). claude-11 and claude-15 both recommend wholeG: adding a kind that is constant in every state leaves wholeG unchanged but divides the printed form by M, changing the policy posterior"
        :required-to-close-1 ["one count table per kind (a product of Dirichlets is not a Dirichlet on the product), novelty per kind"
                              "a link per lower factor, unlinked factors starting from their own D"
                              "theorem: Trial.expectedFreeEnergy on Modal.whole is the sum of wholeG over steps"]
        :for-2 "paper couples adjacent levels only; SPM recurses. State an interface LowerRun (prior over first state and counts in; first-state estimate and counts out), TrialRun and DeepRun both instances; depth by induction"
        :for-3 "stop is a decidable predicate on the first-state estimate passed up (paper: entropy <= chi, chi a model field; spm_MDP_VB_X.m:1005-1018, :229); realised length the least t <= T where it holds; no action at the realised last step; b and e learn over the realised length; a time-indexed C needs a stated origin"
        :of-the-other-seventeen "leave declared, except: say any root of the precision equation is admissible; the two census relations come first after the three; forgetting is the one to raise next"}
       :still-narrower ["likelihood learned as one joint table, not one count table per kind"
                        "link between levels is for the whole lower state, not per factor"
                        "kinds and factors fixed for a trial; none added while the agent runs"]
       :for-implementation-time "what the kinds are in the machine (the four classes :result :no-result :failure :timeout in held_out_split.clj are one kind with four values; a want being met, a check passing, a reviewer's verdict would each be further kinds). Not ruled; not part of the specification"}}
     :gap-review
     {:by "claude-11, whistles r9 and r10, 2026-12-13; the literature gone through element by element"
      :found ["the novelty term was missing from G" "the upper level read what is passed up over the wrong variable"
              "seven stale header lines"]
      :closed "mathlib4 524428f622 (novelty), 1d9b3b5d4b (reading through the paper's D; headers), 96d6e91d78 (wording)"
      :verdict "complete, every omission declared; given on tip 1d9b3b5d4b conditional on a docstring correction made in 96d6e91d78, which it has not re-read"}
     :page {:url "https://zone.hyperreal.enterprises/wip/wm-lean-supplement.html"
            :section "first section, from holes/labs/wm-contract/spec-turn-section.html; rebuilt 2026-12-13 by scripts/wm_supplement_html.sh"
            :note "Joe 2026-12-13: everything before Summary removed (overview, before-first-click, plan graph,
                   contents, badge key). Each R section now opens with what the specification holds for the
                   row; a light green block in the margin marks Clojure read and found to have the same form
                   (five rows: R6, R8, R12, R14, R19, task choice only, form only, nothing run). Kept by hand
                   in holes/labs/wm-contract/spec-by-row.json; rendered by scripts/wm_supplement_page.py"
            :overview "https://zone.hyperreal.enterprises/wip/wm-aif-specification.html (the removed overview, from spec-turn-section.html)"
            :not-done ["the other twelve rows' Clojure has not been read against the specification"
                       "the want choice's code was not read"
                       "the older text of each section is unchanged"]}
     :changed-understanding
     ["In the literature's form the lower level is set up by the upper level's belief about its state,
       averaged over policies, not by the selected action. An action changes what is handed down only
       through the posterior mass of the policies that take it. SelectThenAct is the case where that
       prediction is certain and depends only on the last action; DeepRun is the reference's form."
      "The upper level reads what comes back as a weighting over outcomes, at every step including the
       first, before any action."]
     :joe-2026-12-13-literature-not-code
     {:said "having a formalism that follows the literature is worth writing down even if we end up
             creating a different one. That's a decision to make that is separate from having a complete
             specification. ... At this point, I don't think following the code is necessarily a useful
             thing to do, since, for example, average of the log vs log of the average sounds like the
             code was maybe just a mistake not an intentional choice."
      :applied "mathlib4 c15/aif-turn: reductions 7 and 15 switched to the literature's forms; 4 already
                followed it. The code's forms are recorded as differences in the headers"
      :deferred-to-implementation
      ["whether to depart from the literature's formalism anywhere"
       "which free energy to use: FEEF, VFE, GFE, EFE (Joe's list)"
       "whether the machine uses the novelty term. Joe 2026-12-13: 'this is warranted by the VFE + FEEF
        literature but I'm not sure what choice we want to make in that regard.' The Lean states it as
        the literature has it; a trial whose novelty weight is 0 has none, so the choice stays open"]}
     :from-the-2017-deep-paper
     ["Confirms: Bayesian model averages of states, not the selected action, set the lower level's
       initial states (section 3)."
      "Its figure 2 omits F 'because the policies in this paper differ only in the next action. This means
       the evidence ... from past outcomes is the same for all policies.' That is the special case in
       which F is common; with policies that differ in past actions it is not."
      "Fig. 2's update equations were read by eye from the PDF Joe supplied and agree with the Lean in
       form (per-policy state prediction error with forward and backward terms, risk plus ambiguity with
       C conditioned on the level above, posterior sigma(-F - G), model average, action by most posterior
       mass), except for reduction 15. The figure has no habit E and no precision."
      "The appendix display equations (A.1 to A.9) are blank in the 2017 printing, which is why the 2018
       republication exists, and were not recoverable from the saved 2018 page. Not read."
      "In the paper a lower sequence ends when uncertainty about the states prescribed from above is
       1/64 nats or less."]
     :to-explain-on-the-supplement-page
     ["Joe 2026-12-13: the difference between the code's learning of B and Da Costa's eq. 32 'we will have
       to explain in the notes' (TrialLearning header has the three sources side by side)"]
     :distance-to-the-clojure
     "claude-11 (r8): a posterior with per-policy F, precision and learned E exists at the task level
      only, inside a three-click structure now withdrawn. Nothing on the live path joins levels this
      way: no upper prediction becomes a lower starting belief, nothing is passed up as a soft outcome,
      beliefs are not smoothed, A B C D are not learned, cascades are hand-written step lists. The
      task-posterior and precision code can be reused once its task-level assumptions are parameters."}
    :next "the O items (our pattern-and-cascade formalism, second authority): O1 occurrence first"
    :done-when "every part builds with no sorry and each header states what it does not claim; the
                supplement page is then corrected to match the Lean (Joe 2026-12-13), not before"
    :order-of-authority [:the-theory :our-pattern-and-cascade-formalism :implementation-details]}
   {:stage 2 :is "read-only comparison against the specification" :changes-code false :who [claude-15]
    :needs [1]
    :parts [{:part :choices :is "for the task choice and the want choice, which code computes each of the
                                 six parts of the turn, which are missing, which differ"}
            {:part :red-tests :is "each file on the frozen list is put in one group: tests something the
                                   specification requires / tests something removed or withdrawn / unrelated"
             :ledger "holes/labs/wm-contract/FROZEN-red-test-files-2026-12-12.md"}]
    :done-when "both tables are on the supplement page"}
   {:stage 3 :is "Joe rules on the gaps" :changes-code false :who [joe] :needs [2]
    :covers ["which copy of the selection code is deleted"
             "the five :removals-awaiting-a-ruling under :test-repair"
             "each differing or missing part from stage 2"]}
   {:stage 4 :is "align the Clojure to the specification" :changes-code true :who [codex-22]
    :reviewed-by claude-15 :needs [3]
    :packet-rule "one part of the turn, one file, one test taken from the Lean statement"
    :requires "Joe lifts :hold for this seat"}
   {:stage 5 :is "rehearse on copies, then propose a click to Joe" :changes-code false :needs [4]
    :who :to-be-agreed}]

  ;; Build order (the page's five stages).  A box leaves a stage only by turning :met.
  :stages
  [{:stage 1 :is "the task choice is a full active-inference choice"       :boxes [R8 R14 R6 R15 R4]}
   {:stage 2 :is "G is risk plus ambiguity, from a learned model"          :boxes [R5 R19 R13 novelty cascade-scoring]}
   {:stage 3 :is "beliefs and their updates"                               :boxes [R3 R1 R2 R7]}
   {:stage 4 :is "the loop closes across clicks"                           :boxes [S1 R12 R16 R17]}
   {:stage 5 :is "the machine checks itself and runs unattended"           :boxes [R18 R9 R20 R10 R11]}]

  ;; --- 3. Before the first click (claude-11's six steps, 2026-12-12). ----------------
  :before-first-click
  [{:step 1 :do :finish-builds-in-progress   :who [claude-8 claude-32]
    :done-when "no build branch is unmerged"}
   {:step 2 :do :settle-failing-tests        :who [claude-8 claude-32 codex-2 codex-3 codex-4 codex-5 codex-16 codex-17 codex-19 codex-21]
    :done-when "every file on the frozen list is green or marked U with the removing commit"
    :ledger "holes/labs/wm-contract/FROZEN-red-test-files-2026-12-12.md"
    :governed-by :test-repair}
   {:step 3 :do :recast-author-and-reviewer-seats :who [claude-11 claude-32]
    :done-when "one job authored on the new seat"}
   {:step 4 :do :reassess-tickets            :who [claude-32] :needs [3]
    :done-when "each of the 35 live tickets has a current readiness verdict"}
   {:step 5 :do :rehearse-two-clicks-on-copies :who [claude-11 claude-32] :needs [1 2]
    :done-when "Lean checks Q1 to Q12 pass on the exported run facts"}
   {:step 6 :do :propose-click-to-joe        :who [claude-11] :needs [1 2 3 4 5]}]

  ;; --- 4. The rule for changing a test, so that a fix cannot quietly undo work. -------
  :test-repair
  {:classes
   {:R {:means "the test was written before a later deliberate change to what the code requires"
        :allowed "restate the test"
        :must-name :the-commit-that-made-the-change
        ;; all three, or the test is U (red-codex/preamble.md rule 3b, claude-11 2026-12-12):
        :only-if ["the named change still stands on main"
                  "the change removed no named active-inference quantity, belief update or observation, even deliberately"
                  "the restated test keeps its subject and checks no fewer kinds of thing, with no check that passes whatever the input"]}
    :F {:means "the test is right and the code is at fault"
        :allowed "fix the code only where the test shows the defect; the test is not edited"
        :never "delete or bypass a guard, refusal or check in src"}
    :U {:means "the test describes behaviour a commit removed, and nobody has ruled the removal intended"
        :allowed "nothing; the test stays failing as written"
        :goes-to :joe}}
   :never ["delete an assertion without a class"
           "restate a test to match current output when no commit is named"
           "edit a test and the code it tests in one commit"]
   ;; U rows are where earlier work may have been removed.  Named so far; the first two
   ;; entries are from the ledger, the additions are claude-11's (2026-12-12 21:25Z).
   ;; Commit dates and subjects checked by claude-15; what each removed is not.
   :removals-awaiting-a-ruling
   [{:commit "acb73f61b" :dated "2026-10-15"
     :removed "the live token-belief stage, its input, joint-q0, habit E reads, the initial-belief receipt; measured A is still computed (measured-a-version) but nothing in production calls it"
     :tests [token_observation_initialization_test scoring_input_receipts_test token_belief_carry_test
             observation_labels_consume_test]}
    {:commit "7e369adea" :dated "2026-12-07"
     :subject "WIP: codex-3 partial runner change (quota cut at 18:40Z)"
     :removed "the :cascade-selection-posterior branch of full-loop-runner/selected-entry"
     :tests [certified_zero_history_test]
     :open-question "does the route from the task choice to enactment still check the prefix-F carrier and the history pin (codex-21 discovery, returned, unreviewed)"}
    {:commit "708a2bbc1" :dated "2026-12-07"
     :removed "judge-path functions the click no longer reaches, and the tests that pinned them; strategic-selection! among them"
     :tests [reading_family_decision_test full_loop_runtime_test]
     :note "the foreign-ledger-pin test is probably the same question as 7e369adea"}
    {:commit "a04b157d2" :dated "2026-10-28"
     :removed "outer selection machinery; a task is now supplied by the caller"
     :tests [self_documenting_stack_redecision_replay_test]}
    {:commit "4b34a46ec" :dated "2026-12-07"
     :removed "the judge fallback"
     :tests [resume_capability_contract_test]}]
   :ties-awaiting-a-ruling
   {:tests [want_execution_test] :count 3 :under "ties mean insufficient sagacity"}
   :refused-so-far            ; returns claude-11 sent back under :only-if
   [{:seat codex-2  :why "measured A rewritten to nil"}
    {:seat codex-19 :why "a foreign-pin test that passed whatever the pin"}
    {:seat codex-4  :why "a replay test that checked fewer kinds of thing"}]
   :measured-since "2026-12-10"       ; futon2 main, git log -- test, at 2026-12-12 21:00Z
   :measured {:commits-touching-tests 97
              :of-which-test-only     76
              :assertion-lines-removed 321
              :assertion-lines-added   698
              :test-files-deleted      0}}

  ;; --- 5. Where the programme has moved from its own rules. ---------------------------
  ;; A hold, not drift: no packet is sent to any seat (Joe 2026-12-12 21:14Z) until he lifts it.
  ;; Returns are recorded only; nothing merges to main.
  :hold {:since "2026-12-12T21:14Z" :by :joe :lifted nil
         :unmerged-returns 8 :still-running [codex-5 codex-17]}

  :drift
  [{:rule "call one box, freeze its list, a new finding goes on an open list (handoff 12-09)"
    :now  "the R14 row of the page's plan is one sentence of about 2000 words holding every fix since 12-10"}
   {:rule "no pre-click list is put to Joe while boxes are open (handoff 12-09)"
    :now  "a six-step pre-click list is the head of the page, with 23 of 28 boxes open"}
   {:rule "compare each full run with the baseline of 23 known failing tests (handoff 12-09)"
    :now  "the frozen list has 36 failing files from a run of 172 of 905 test files; a full census started 2026-12-12 20:35Z"}
   {:rule "Joe's ten items of 12-04 are what must be done first"
    :now  "none of the ten has a row on the page; items were renumbered in the record (up to 26)"}]

  ;; --- 6. What the commits since the handoff were for. -------------------------------
  ;; futon2 main, 2026-12-09 07:00Z to 2026-12-12 21:45Z.  Sorted by commit subject, not by
  ;; reading each diff.  Lines are lines under src only.
  :accounting
  {:commits 793
   :by-kind {:record-and-notes 464 :page-and-scripts 117 :test-only 111 :source 88 :other 13}
   :source-by-what-it-serves
   [{:serves "task choice: a posterior over policies, its precision, a trial of several clicks" :boxes [R14 R6]
     :commits 26 :added 2659 :removed 475 :first "c1061e275" :last "bc65a7072"}
    {:serves "likelihood A learned from endings; G as risk plus ambiguity; factored belief"     :boxes [R4 R5]
     :commits 9  :added 1138 :removed 63  :first "d850af14b" :last "d06f6bd5f"}
    {:serves "F for each policy from what was observed"                                          :boxes [R8]
     :commits 7  :added 1057 :removed 136 :first "c7c11e8ea" :last "ff2cd804f"
     :note "one of the seven is a revert of another (fee27e9c0 by 3e30f0721, Joe 2026-12-09)"}
    {:serves "preferences C learned, over two outcome measures"                                  :boxes [R19]
     :commits 12 :added 737  :removed 256 :first "f2fc9812c" :last "0f2f11549"}
    {:serves "habit E learned over the task policies"                                            :boxes [R15]
     :commits 6  :added 416  :removed 92  :first "5f0a3b4e3" :last "f2c017878"}
    {:serves "tickets prepared and refused by name on the want path"                             :boxes []
     :commits 8  :added 648  :removed 140 :first "8f481501d" :last "128bec180"
     :note "no box; Joe 2026-12-12: tickets are included"}
    {:serves "defects the rehearsal or the failing tests found"                                  :boxes []
     :commits 16 :added 460  :removed 147 :first "e6eed11a1" :last "dd493a7e5"}
    {:serves "the judge deleted from the click"                                                  :boxes [S6] :asked [:a5]
     :commits 2  :added 25   :removed 621 :first "d940f8b7c" :last "17f458bb5"}
    {:serves "code nothing called, removed"                                                      :boxes []
     :commits 2  :added 11   :removed 189 :first "cefd6f64f" :last "88ce8d127"}]
   ;; The two findings the table is for:
   :serves-the-fitted-cascade 0   ; no source commit touched want_cascade, three_halves_square,
                                  ; occurrence_square_*, want_recruitment*, concern_reading or cascade_coapply_g
   :which-choice "60 of the 88 source commits are on the task choice (which mission); the cascade inside a mission was not changed"
   :boxes-turned-met-by-this-work [S6]      ; the other four met boxes were done 2026-12-08, before the handoff
   :live "none of it is loaded in the serving process; a restart is planned only before the first click"
   :lean-commits 12                          ; mathlib4 DarkTower/WarMachine, same period
   :new-source-files 17}

  :provenance
  {:read-by-claude-15
   ["E-final-plop-before-next-click.md lines 1-87 (the 12-04 list)"
    "HANDOFF-wm-reconstruction-c27-to-c11.md, whole"
    "scripts/wm_supplement_page.py, whole (PLAN, PRECLICK, EDGES)"
    "FROZEN-red-test-files-2026-12-12.md, the table"
    "the published graph svg (box colours)"
    "git log --since=2026-12-10 -- test (the :measured counts; assertion lines are lines matching '(is ')"
    "git log --since='2026-12-09 07:00' --numstat on futon2 main: all 88 source commit subjects, with files and sizes (:accounting)"]
   :not-checked
   ["whether any of :a1 to :a10 is done; nine are :not-traced, not :open; :a5 is :open on claude-11's evidence"
    "claude-11's additions to :removals-awaiting-a-ruling beyond each commit's date and subject"
    "the 76 test-only commits one by one; the counts say how much changed, not whether each change was right"
    "the frozen list's R, F and U marks; they are the authoring seats' own classification"
    "the diffs of the 88 source commits; :accounting sorts them by subject, so a commit may do more or other than its subject says"
    "the :done-when lines of :before-first-click; steps are claude-11's, the done-when wording is claude-15's"]})
