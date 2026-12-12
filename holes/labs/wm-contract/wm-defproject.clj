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
    :status :not-traced
    :note "the page reports the judge deleted (box S6, 2026-12-09); cascade_shape_g.clj and cascade_sources.clj are still in src/futon2/aif"}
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
   {:step 2 :do :settle-failing-tests        :who [claude-8 claude-32 kimi]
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
        :must-name :the-commit-that-made-the-change}
    :F {:means "the test is right and the code is at fault"
        :allowed "fix the code; the test is not edited"}
    :U {:means "the test describes behaviour a commit removed, and nobody has ruled the removal intended"
        :allowed "nothing; the test stays failing as written"
        :goes-to :joe}}
   :never ["delete an assertion without a class"
           "restate a test to match current output when no commit is named"
           "edit a test and the code it tests in one commit"]
   ;; U rows are where earlier work may have been removed.  Named so far on the ledger:
   :removals-awaiting-a-ruling
   [{:commit "acb73f61b" :dated "2026-10-15"
     :removed "the live token-belief stage, its input, joint-q0, habit E reads, the initial-belief receipt"
     :tests [token_observation_initialization_test scoring_input_receipts_test token_belief_carry_test]}
    {:commit "7e369adea"
     :removed "the :cascade-selection-posterior branch of full-loop-runner/selected-entry"
     :tests [certified_zero_history_test]}]
   :measured-since "2026-12-10"       ; futon2 main, git log -- test, at 2026-12-12 21:00Z
   :measured {:commits-touching-tests 97
              :of-which-test-only     76
              :assertion-lines-removed 321
              :assertion-lines-added   698
              :test-files-deleted      0}}

  ;; --- 5. Where the programme has moved from its own rules. ---------------------------
  :drift
  [{:rule "call one box, freeze its list, a new finding goes on an open list (handoff 12-09)"
    :now  "the R14 row of the page's plan is one sentence of about 2000 words holding every fix since 12-10"}
   {:rule "no pre-click list is put to Joe while boxes are open (handoff 12-09)"
    :now  "a six-step pre-click list is the head of the page, with 23 of 28 boxes open"}
   {:rule "compare each full run with the baseline of 23 known failing tests (handoff 12-09)"
    :now  "the frozen list has 36 failing files from a run of 172 of 905 test files; a full census started 2026-12-12 20:35Z"}
   {:rule "Joe's ten items of 12-04 are what must be done first"
    :now  "none of the ten has a row on the page; items were renumbered in the record (up to 26)"}]

  :provenance
  {:read-by-claude-15
   ["E-final-plop-before-next-click.md lines 1-87 (the 12-04 list)"
    "HANDOFF-wm-reconstruction-c27-to-c11.md, whole"
    "scripts/wm_supplement_page.py, whole (PLAN, PRECLICK, EDGES)"
    "FROZEN-red-test-files-2026-12-12.md, the table"
    "the published graph svg (box colours)"
    "git log --since=2026-12-10 -- test (the :measured counts; assertion lines are lines matching '(is ')"]
   :not-checked
   ["whether any of :a1 to :a10 is done; all ten are :not-traced, not :open"
    "the 76 test-only commits one by one; the counts say how much changed, not whether each change was right"
    "the frozen list's R, F and U marks; they are the authoring seats' own classification"
    "the :done-when lines of :before-first-click; steps are claude-11's, the done-when wording is claude-15's"]})
