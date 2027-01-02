(ns futon2.aif.wm.fuel-steps-test
  "Decisions come from the base's plan-fuel/decide (and plan-fuel/search for
   a handed catalogue), withdrawals from lifecycle-retype/withdrawal, on the
   prepared missions of plan-fuel-test and lifecycle-retype-test."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.fuel-steps :as steps]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-first-fit-test :as fit]
            [futon2.aif.wm.lifecycle-retype :as retype]
            [futon2.aif.wm.lifecycle-retype-test :as rt]
            [futon2.aif.wm.plan-fuel :as fuel]
            [futon2.aif.wm.plan-fuel-test :as pf]
            [futon2.aif.wm.plan-typing-choice :as plan]
            [futon2.aif.wm.plan-typing-choice-test :as fixture]))

(def names {"initial" "Initial hole" "other" "Other hole"})

(defn- has? [lines text] (boolean (some #(= text %) lines)))
(defn- mentions? [lines text] (boolean (some #(str/includes? % text) lines)))

(def ra-text "write the statement of “Initial hole” from pattern “press-alt” (hash press-v1)")
(def rb-text "ask for a pattern that fits “Other hole”")
(def rother-text "write the statement of “Other hole” from pattern “other-press” (hash press-v1)")

(defn- reversed
  ;; plan-fuel-test catalogue-entries-keep-click-order: entries [1 0].
  []
  (let [other (assoc-in fit/second-pattern [:square :then] #{1})]
    {:saved (-> pf/mixed-save
                (assoc :trail (conj (:trail pf/mixed-save) (fixture/fitted-note other)))
                (update-in [:mission :rows] (comp vec reverse)))
     :supply (conj pf/supply (dissoc other :verdict :statement))}))

(deftest complete-on-a-fresh-mission
  (let [n (count (:plans (fuel/listing ex/view ex/fresh 4)))
        lines (steps/decision-lines (fuel/decide ex/view ex/fresh [] 4 2) 2 names)]
    (is (= 2 n))
    (is (= ["The number of plans allowed was 2."
            "Every plan was compared: all 2 of them."
            "The plans are built from 1 entry, in the order listed: entry 0, to ask for a pattern that fits “Initial hole”."
            "The move chosen: ask for a pattern that fits “Initial hole”."]
           lines))))

(deftest one-where-two-are-needed
  (let [lines (steps/decision-lines (fuel/decide ex/view ex/fresh [] 4 1) 1 names)]
    (is (has? lines "The number ran out: 1 of 2 plans was looked at."))
    (is (has? lines (str "The best found in 1 of 2 plans was: hand over. "
                         "This is evidence; it is not what the machine chose.")))
    (is (has? lines "Instead it returns to the operator. Reasons: “Initial hole”: nothing recorded blocks it."))
    (is (not (mentions? lines "The move chosen")))
    (is (not (mentions? lines "Every plan")))))

(deftest zero-looks-at-nothing
  (let [lines (steps/decision-lines (fuel/decide ex/view ex/fresh [] 4 0) 0 names)]
    (is (has? lines "The number of plans allowed was 0."))
    (is (has? lines "No plan was looked at, of 2 plans. So no plan was chosen."))
    (is (not (mentions? lines "best found")))
    (is (not (mentions? lines "The move chosen")))))

(deftest exhausted-ending-in-an-attempt
  ;; SituatedPlanFuel.Example.atHalf: fuel 0 on the typed save attempts.
  (let [decision (fuel/decide ex/view ex/typed [] 4 0)
        lines (steps/decision-lines decision 0 names)]
    (is (= :act (get-in decision [:move :kind])))
    (is (has? lines "No plan was looked at, of 1 plan. So no plan was chosen."))
    (is (has? lines "Instead it attempts the work for “Initial hole”, because attempting beats stopping."))
    (is (not (mentions? lines "The move chosen")))))

(deftest exhausted-ending-in-a-return
  ;; SituatedPlanFuel.Example.labels: 2 of 5 plans on the mixed save.
  (let [lines (steps/decision-lines (fuel/decide pf/mixed-view pf/mixed-save pf/supply 3 2) 2 names)]
    (is (has? lines "The number ran out: 2 of 5 plans were looked at."))
    (is (has? lines (str "The best found in 2 of 5 plans was: " ra-text
                         ". This is evidence; it is not what the machine chose.")))
    (is (has? lines (str "Instead it returns to the operator. Reasons: “Initial hole”: nothing recorded blocks it; "
                         "“Other hole”: nothing recorded blocks it.")))
    (is (not (mentions? lines "The move chosen")))))

(deftest a-negative-answer-keeps-the-seats-words
  ;; SituatedMove.why: the cause of a saved no-answer carries who and words.
  (let [lines (fn [words]
                (steps/decision-lines
                 (fuel/decide ex/view
                              (update ex/fresh :trail conj
                                      [:no-answer {:request :split :row "initial" :text-hash "old"
                                                   :who "codex-9" :words words}])
                              [] 4 0)
                 0 names))]
    (is (mentions? (lines "one idea only")
                   "“codex-9” answered no to the request “split”, in these words: “one idea only”"))
    (is (mentions? (lines "") "“codex-9” answered no to the request “split”, without words"))))

(deftest two-leaders-of-an-unfinished-search
  ;; SituatedPlanFuel.Example.mixedLeaders at 3: both heads tie.
  (let [decision (fuel/decide pf/mixed-view pf/mixed-save pf/supply 3 3)
        lines (steps/decision-lines decision 3 names)]
    (is (= [pf/ra pf/rb] (get-in decision [:record :leaders])))
    (is (has? lines (str "The best found in 3 of 5 plans were 2, tied: " ra-text "; " rb-text
                         ". No draw is made between them. This is evidence; it is not what the machine chose.")))
    (is (not (mentions? lines "The move chosen")))))

(deftest numbers-and-places-differ
  (let [{:keys [saved supply]} (reversed)
        short (fuel/decide fixture/view saved supply 3 1)
        done (fuel/decide fixture/view saved supply 3 5)
        entries (str "The plans are built from 2 entries, in the order listed: entry 1, to "
                     rother-text "; entry 0, to " ra-text ".")]
    (is (= [1 0] (get-in short [:record :entries])))
    (is (has? (steps/decision-lines short 1 names) entries))
    (is (has? (steps/decision-lines done 5 names) entries))
    (is (has? (steps/decision-lines done 5 names) (str "The move chosen: " rother-text ".")))
    (is (has? (steps/decision-lines done 5 names)
              (str "Plans tied: " rother-text "; " ra-text ". The first in the listed order is taken.")))))

(deftest two-entries-with-one-action-stay-two
  ;; plan-fuel/search on a handed catalogue: entries 0 and 1 are one action.
  (let [other (assoc-in fit/second-pattern [:square :then] #{1})
        saved (assoc pf/mixed-save :trail (conj (:trail pf/mixed-save) (fixture/fitted-note other)))
        menu (click/actions fixture/view saved)
        [left right] (plan/mission-entries fixture/view saved menu)
        twin (assoc left :square (assoc (:square left) :then #{:twin}))
        result (fuel/search fixture/view saved {:menu menu :base [left twin right] :candidates []
                                                :admissible #{0 1 2}} 4 0)
        actions (get-in result [:record :actions])
        lines (steps/decision-lines result 0 names)]
    (is (= (get actions 0) (get actions 1)))
    (is (has? lines "No plan was looked at, of 8 plans. So no plan was chosen."))
    (is (has? lines (str "The plans are built from 3 entries, in the order listed: entry 0, to " ra-text
                         "; entry 1, to " ra-text "; entry 2, to " rother-text ".")))))

(deftest no-search
  (let [held (click/apply ex/view ex/typed ex/fill ex/passing)
        missing (fuel/decide pf/mixed-view pf/mixed-save [] 3 0)]
    (is (= ["What the mission wants is already held, so no plans were searched."]
           (steps/decision-lines (fuel/decide ex/view held [] 4 0) 0 names)))
    (is (= ["The pattern “press-alt” (hash press-v1) named for “Initial hole” is missing, so no plans were searched."]
           (steps/decision-lines missing 0 names)))))

(deftest missing-and-unknown
  (let [decision (fuel/decide pf/mixed-view pf/mixed-save pf/supply 3 2)
        unknown (steps/decision-lines (assoc-in decision [:record :label] [:mystery 2]) 2 names)
        weird (steps/decision-lines (assoc decision :move {:kind :weird}) 2 names)]
    (is (has? unknown "The comparison ended in an unknown way: “mystery”."))
    (is (not (mentions? unknown "Every plan")))
    (is (has? weird "What it does instead is of an unknown kind: “weird”."))
    (is (has? (steps/decision-lines (assoc-in decision [:record :looked] nil) 2 names)
              "The plans looked at or left are missing."))
    (is (has? (steps/decision-lines (dissoc decision :record) 2 names)
              "The comparison of plans is missing."))
    (is (= ["The decision is missing."] (steps/decision-lines nil 2 names)))
    (is (has? (steps/decision-lines decision 2 {}) (str "The best found in 2 of 5 plans was: write the statement of "
                                                        "“initial” (its name is missing) from pattern “press-alt” (hash press-v1)"
                                                        ". This is evidence; it is not what the machine chose.")))
    ;; The click's pages pass no names: the id names the row, nothing is missing.
    (is (has? (steps/decision-lines decision 2 nil) (str "The best found in 2 of 5 plans was: write the statement of "
                                                         "“initial” from pattern “press-alt” (hash press-v1)"
                                                         ". This is evidence; it is not what the machine chose.")))
    (is (has? (steps/decision-lines decision 3 names) "The comparison's own number is 2, not 3."))
    (is (= ["The choice was refused: “invalid-plan-fuel”."]
           (steps/decision-lines (fuel/decide pf/mixed-view pf/mixed-save pf/supply 3 -1) -1 names)))))

(deftest numbers-of-a-click
  (let [held (fuel/decide ex/view (click/apply ex/view ex/typed ex/fill ex/passing) [] 4 0)
        decisions [held (fuel/decide ex/view ex/fresh [] 4 1)
                   (fuel/decide pf/mixed-view pf/mixed-save pf/supply 3 4)
                   (fuel/decide pf/mixed-view pf/mixed-save pf/supply 3 2)]
        result (steps/fuel-lines 4 decisions)]
    (is (= 4 (:largest result)))
    (is (= 4 (:fuel result)))
    (is (= ["The number of plans allowed at each choice was 4."
            "The most plans any choice of this click compared was 4."
            "No count yet comes from a mission really worked on, so the number 4 is provisional."]
           (:lines result)))
    (is (nil? (steps/largest-compared [held])))
    (is (nil? (steps/largest-compared [])))
    (is (has? (:lines (steps/fuel-lines 0 [held])) "No choice of this click searched plans."))
    (is (has? (:lines (steps/fuel-lines nil [])) "The number of plans allowed at each choice was missing."))))

(deftest a-statement-written-again
  (let [withdrawal (retype/withdrawal rt/view rt/failed rt/supply rt/typing)
        convention (retype/by-convention withdrawal [rt/typing [:ask-split "initial"]])
        plain (steps/withdrawal-lines withdrawal nil names)
        tied (steps/withdrawal-lines withdrawal convention names)]
    (is (= rt/expected withdrawal))
    (is (= :by-convention convention))
    (is (= ["The judge found the statement of “Initial hole” at fault, in the fill at place 3 of the trail."
            "The old statement: “proposal”."
            "The new statement: “proposal!”, from pattern “name-alt” (hash name-v2)."
            "The old statement was taken off the row."
            "The row's chance starts again only if the new statement is accepted."]
           plain))
    (is (= (conj plain "By convention: asking for a division of “Initial hole” was tied with writing the statement again.")
           tied))
    (is (has? (steps/withdrawal-lines (dissoc withdrawal :old) nil names) "The old statement: missing."))
    (is (has? (steps/withdrawal-lines withdrawal :odd names) "The convention is of an unknown kind: “odd”."))
    (is (= ["The statement written again is missing."] (steps/withdrawal-lines nil nil names)))))
