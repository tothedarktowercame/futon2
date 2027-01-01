(ns futon2.aif.wm.plan-steps-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.click-ending :as ending]
            [futon2.aif.wm.click-steps :as page]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-move-test :as split-example]
            [futon2.aif.wm.lifecycle-split-test :as split-fixture]
            [futon2.aif.wm.plan-move :as move]
            [futon2.aif.wm.plan-steps :as steps]
            [futon2.aif.wm.plan-typing-choice-test :as fixture]
            [futon2.aif.wm.whole-click :as whole]))

(defn tied []
  ;; SituatedMove.ties, as in plan-move-test/ties-and-write.
  (let [saved (update-in (assoc fixture/mixed-menu :trail []) [:mission :rows] (comp vec reverse))]
    (move/decide-move fixture/view saved [] 3)))

(defn fresh []
  (move/decide-move fixture/fit-view fixture/fresh-request [] 4))

(defn- text [result part]
  (:text (first (filter #(= part (:part %)) (steps/steps result)))))

(deftest saved-steps
  (let [result (tied)
        parts (steps/steps result)
        plan (get-in result [:decision :plan])
        record (get-in plan [:record :step 0])]
    (is (= [:belief :observation :belief :preference :policies :g :choice :update]
           (mapv :part parts)))
    (is (= (range 1 9) (map :n parts)))
    (is (every? #(= 2 (:layer %)) parts))
    (is (= [[:gamma]] (keep :absent parts)))
    (is (= parts (steps/steps (select-keys result [:decision :action]))))
    (is (= (page/page parts) (page/page (steps/steps (select-keys result [:decision :action])))))
    (is (= (:state-names plan) (get-in parts [0 :values :state-names])))
    (is (= (:obs record) (get-in parts [1 :values :obs])))
    (is (= (:belief record) (get-in parts [2 :values :belief])))
    (is (= (:C record) (get-in parts [3 :values :C])))
    (is (= (:E record) (get-in parts [4 :values :E])))
    (is (= (:plans plan) (get-in parts [5 :values :plans])))
    (is (= (:engine-action record) (get-in parts [6 :values :engine-action])))
    (is (str/includes? (text result :belief) "“other” has no statement. Saved chance that its work succeeds: 0.5000."))
    (is (str/includes? (text result :policies) "It left out 22 sequences."))))

(deftest fresh-plans-scores
  ;; SituatedFitRow.Example.freshPlans, the four-move example checked
  ;; in plan-typing-choice-test/fresh-plans. The page shows both scales.
  (let [result (fresh)
        line (text result :g)]
    (is (str/includes? line "Plan 1. ask for a pattern that fits “initial”, then hand over."))
    (is (str/includes? line "34.4727 on the full scale."))
    (is (str/includes? line "36.5148 on the full scale."))
    (is (str/includes? (text result :choice) "Weight 0.8851 to ask for a pattern that fits “initial”."))
    (is (str/includes? (text result :choice) "Weight 0.1149 to hand over."))))

(deftest score-columns-stay-together
  ;; StepRecord.GValid.sum_eq. Check the exact saved values and the
  ;; sorted lines separately, including the two different scales.
  (doseq [result [(tied) (fresh)]]
    (let [{:keys [G risk ambiguity novelty plans]} (:values (nth (steps/steps result) 5))
          lines (filter #(str/starts-with? % "Plan ") (str/split-lines (text result :g)))]
      (is (= G (mapv (fn [r a n] (- (+ (:value r) (:value a)) (:value n))) risk ambiguity novelty)))
      (is (= (count plans) (count G) (count lines)))
      (doseq [[i line] (map vector (sort-by G (range (count G))) lines)]
        (is (str/starts-with? line (str "Plan " (inc i) ". ")))
        (is (str/includes? line (str "Risk " (page/decimal (:value (risk i)))
                                     ", ambiguity " (page/decimal (:value (ambiguity i)))
                                     ", novelty " (page/decimal (:value (novelty i)))
                                     ". G " (page/decimal (G i)) " on the kept scale, "
                                     (page/number-text (:full-g (plans i))) " on the full scale."))))))
  (let [lines (str/split-lines (text (tied) :g))]
    (is (some #(str/starts-with? % "Plan 2. ask for a pattern that fits “initial”, then hand over. Risk 9.3826") lines))
    (is (some #(str/starts-with? % "Plan 4. ask for a pattern that fits “other”, then hand over. Risk 9.3826") lines))))

(deftest grouped-preferences
  (let [result (tied)
        {:keys [C observation-names]} (:values (nth (steps/steps result) 3))
        groups (group-by first (map vector (first C) observation-names))
        lines (filter #(str/starts-with? % "Weight ") (str/split-lines (text result :preference)))]
    (is (= (count observation-names) (count (first C)) (reduce + (map count (vals groups)))))
    (is (= [9/38 3/38 1/38] (sort > (keys groups))))
    (doseq [[w n] [[9/38 2] [3/38 1] [1/38 0]]
            [_ [observed _]] (groups w)]
      (is (= n (count (first (:snapshot observed))))))
    (is (= ["Weight 0.2368 for 1 outcome. It shows 2 wanted facts."
            "Weight 0.0789 for each of 4 outcomes. Each shows 1 wanted fact."
            "Weight 0.0263 for each of 17 outcomes. None shows a wanted fact."] lines))))

(deftest tie-in-menu-order
  (let [result (tied)]
    (is (= [[:fit-row "other"] [:fit-row "initial"]] (:plan-ties result)))
    (is (str/includes? (text result :choice)
                       "Tied: ask for a pattern that fits “other”; ask for a pattern that fits “initial”. The first in listed order wins."))
    (is (str/ends-with? (text result :choice) "The planner chose to ask for a pattern that fits “other”."))))

(deftest choices-and-endings
  (let [fitted (move/decide-move ex/view ex/fitted [ex/p] 2)
        typed (move/decide-move ex/view ex/typed [] 2)
        written (move/decide-move ex/view (:saved (click/click ex/view ex/fresh ex/none-answer)) [] 2)
        held (move/decide-move ex/view (:saved (click/click ex/view ex/typed ex/passing)) [] 2)
        missing (move/decide-move ex/view ex/fitted [] 2)]
    (is (str/includes? (text fitted :choice) "chose to judge the statement for “initial” from pattern “name”."))
    (is (str/includes? (text typed :choice) "chose to hand over."))
    (is (str/includes? (text typed :choice) "The next layer compares doing the work with stopping."))
    (is (= [:hand-over] (get-in written [:decision :plan :tied])))
    (is (str/includes? (text written :choice) "The next move is to write a pattern for “initial”."))
    (is (not (str/includes? (text written :choice) "chose to write")))
    (doseq [[result sentence] [[held "already held"] [missing "“initial” has an accepted fit for pattern “name”"]
                               [{:refusal [:model :too-large]} "The calculation failed"]]]
      (is (= 1 (count (steps/steps result))))
      (is (str/includes? (text result :choice) sentence)))))

(deftest return-names-the-waiting-hole
  (let [s (-> ex/typed
              (assoc-in [:mission :rows 0 :hole :resolver] {:kind :operator})
              (assoc-in [:mission :rows 0 :needs] ["A1"]))
        result (move/decide-move ex/view s [] 2)
        last-step (last (steps/steps result))]
    (is (= :returned (:kind result)))
    (is (= 9 (:n last-step)))
    (is (= (:reasons result) (get-in last-step [:values :reasons])))
    (is (= "“initial”: you must act; it waits for “A1”." (:text last-step)))
    (is (= "Nothing has been learned from this choice. No seat is asked." (text result :update)))
    (is (= "“initial”: trying again scores worse than stopping."
           (:text (last (steps/steps (move/decide-move ex/view (:saved (click/click ex/view ex/typed ex/failing)) [] 2))))))
    (is (= "“initial”: there is nothing to ask."
           (:text (last (steps/steps (assoc result :reasons [["initial" [:nothing-to-ask]]]))))))))

(deftest return-says-that-a-split-needs-a-list
  ;; SituatedMove.lackingList, on both pages, from a return the planner made.
  (let [saved (-> split-example/refused-on-list
                  (update :trail #(subvec % 1))
                  (assoc-in [:mission :rows 0 :hole :resolver] {:kind :operator}))
        result (move/decide-move ex/view saved [] 4)
        words (str "a pattern was refused for leaving something out, and a split needs a "
                   "current judged list of conditions, which there is not")]
    (is (= :returned (:kind result)))
    (is (= [["initial" [:no-judged-list :operator]]] (:reasons result)))
    (is (= (str "“initial”: " words "; you must act.") (:text (last (steps/steps result)))))
    (is (= (str "The click returned the mission to you.\nThe hole \"initial\": " words
                "; it needs you.")
           (ending/return-text (:reasons result))))))

(deftest absent-values
  (let [result (fresh)
        path [:decision :plan]
        old (update-in result path dissoc :state-names :observation-names)
        scores (update-in result (conj path :record :step 0) dissoc :G)
        missing (update-in result path dissoc :selected)]
    (is (= [:state-names] (:absent (first (steps/steps old)))))
    (is (str/includes? (text old :belief) "Situation 1 has no name in the record."))
    (is (str/includes? (text old :observation) "Observation 1 has no name in the record."))
    (is (= [:G] (:absent (nth (steps/steps scores) 5))))
    (is (str/includes? (text scores :g) "G not in the record on the kept scale"))
    (is (not (str/includes? (text scores :g) "G 0.0000")))
    (is (= [:gamma :selected] (:absent (nth (steps/steps missing) 6))))
    (is (str/includes? (text missing :choice) "The move chosen is not in the record."))
    (is (not (str/includes? (text missing :choice) "chose to")))))

(deftest five-scores-at-most
  ;; Three requests at depth three give more than five allowable plans.
  (let [saved (-> fixture/mixed-menu
                  (assoc :trail [])
                  (update-in [:mission :rows] conj
                             (assoc-in (first (get-in fixture/mixed-menu [:mission :rows])) [:hole :id] "third"))
                  (assoc-in [:mission :want-of "third"] #{0}))
        result (move/decide-move fixture/view saved [] 3)
        scores (text result :g)]
    (is (= 10 (count (get-in result [:decision :plan :plans]))))
    (is (= 5 (count (filter #(str/starts-with? % "Plan ") (str/split-lines scores)))))
    (is (str/includes? scores "Scores for 5 other plans are left off this page."))
    (is (str/includes? (text result :policies) "It compared 10 plans."))
    (is (not (str/includes? (text result :policies) "Plan 1.")))))

(deftest held-passages-stay-readable
  ;; A mission started from a judged list holds whole passages of its file.
  (let [result (fresh)
        hold (fn [xs] (-> result
                          (assoc-in [:decision :plan :state-names 0 :start] xs)
                          (assoc-in [:decision :plan :state-names 0 :finish] xs)))]
    (is (str/includes? (text result :belief) "The mission holds no facts. The plan is still being built."))
    (is (str/includes? (text (hold #{"- [x] A report\n  with limits."}) :belief)
                       "The mission holds “- [x] A report with limits.”."))
    (is (str/includes? (text (hold #{"a" "b" "c" "d"}) :belief) "The mission holds 4 facts."))
    (is (str/includes? (text (assoc-in result [:decision :plan :state-names 0 :finish] #{"a"}) :belief)
                       "The mission starts with no facts and would end with “a”."))))

(deftest missing-field-in-a-column
  (let [result (fresh)
        no-full (update-in result [:decision :plan :plans 0] dissoc :full-g)
        no-choice (update result :decision dissoc :selected)]
    (is (= [:full-g] (:absent (nth (steps/steps no-full) 5))))
    (is (str/includes? (text no-full :g) "not in the record on the full scale."))
    (is (= [:gamma :selected] (:absent (nth (steps/steps no-choice) 6))))
    (is (str/includes? (text no-choice :choice) "The move chosen is not in the record."))))

;; WholeClickSplitMoves at 6eb3288f90. These are the saved states of the
;; narrow refusal, waiting division and accepted review. The planner makes
;; each choice at the full horizon, just as it does in the loopback click.
(defn- split-decision [saved]
  (whole/plan saved split-example/written-view [split-fixture/narrow-pattern split-example/q]))

(deftest the-planner-names-the-question-and-the-review
  (doseq [[saved action words score mass] [[split-example/refused-on-list split-example/ask
                                          "get a division of the hole “initial” into parts" "38.3179" "0.7303"]
                                         [split-example/drafted split-example/review
                                          "judge the division “two facts” of the hole “initial”" "38.3403" "0.7258"]]]
    (let [result (split-decision saved)
          decision (:decision result)
          parts (steps/steps result)
          policies (text result :policies)
          choice (text result :choice)
          scores (text result :g)]
      (is (= action (:action result)))
      (is (= [[:gamma]] (keep :absent parts)))
      (is (not (str/includes? (page/page parts) "not in the record")))
      (is (= (page/page parts) (page/page (steps/steps (select-keys result [:decision :action])))))
      (is (str/includes? (text result :belief) "“initial” has no accepted statement. An earlier statement was refused."))
      (is (= (:menu decision) (get-in parts [4 :values :menu])))
      (is (= (:proposal-adequacy decision) (get-in parts [4 :values :proposal-adequacy])))
      (is (str/includes? policies (str "The planner also considered this move: " words ".")))
      (is (str/includes? policies "Before review, the chance that a proposed division is adequate is 0.5000. This is a provisional setting."))
      (is (str/includes? policies "For “initial” the listed facts are “false”, “true”."))
      (is (str/includes? policies (str "Plan 2. " words ", then hand over.")))
      (is (str/includes? scores (str "Plan 2. " words ", then hand over. Risk ")))
      (is (str/includes? scores (str score " on the full scale.")))
      (is (str/includes? choice (str "Weight " mass " to " words ".")))
      (is (str/includes? choice (str "The planner chose to " words ".")))
      (is (str/includes? (text result :preference) "Each shows 2 wanted facts."))
      (is (not (str/includes? (text result :preference) "different numbers of wanted facts"))))))

(deftest a-question-and-an-ordinary-request-can-tie
  ;; A second fresh hole wants the same facts. The planner can add only
  ;; one of these pieces. No change to a decision or its scores is needed.
  (let [saved split-example/refused-on-list
        other (assoc-in (get-in saved [:mission :rows 0]) [:hole :id] "other")
        two (-> saved (update-in [:mission :rows] conj other)
                (assoc-in [:mission :want-of "other"] #{true false}))
        result (split-decision two)]
    ;; C62 offers another fit for the incomplete first row. Its question
    ;; precedes that fit, and therefore also precedes the second row.
    (is (= [split-example/ask [:fit-row "other"]] (:plan-ties result)))
    (is (= split-example/ask (:action result)))
    (is (str/includes? (text result :choice)
                       "Tied: get a division of the hole “initial” into parts; ask for a pattern that fits “other”. The first in listed order wins."))
    (is (str/ends-with? (text result :choice) "The planner chose to get a division of the hole “initial” into parts."))))

(deftest a-review-leaves-the-two-parts-open
  (let [result (split-decision split-example/accepted)
        parts (steps/steps result)
        start (text result :belief)]
    (is (= [:attempt-fill "A"] (:action result)))
    (is (= [[:gamma]] (keep :absent parts)))
    (is (not (str/includes? (page/page parts) "not in the record")))
    (is (str/starts-with? start "The mission has 2 open holes."))
    (is (str/includes? start "“A” has a statement. Saved chance that its work succeeds: 0.9643."))
    (is (str/includes? start "“B” has a statement. Saved chance that its work succeeds: 0.9474."))
    (is (not (str/includes? start "“initial”")))
    (is (str/includes? (text result :choice) "The next layer chose to do the work for “A”."))
    (is (not (str/includes? (text result :policies) "proposed division")))
    (is (str/includes? (text result :preference) "It shows 2 wanted facts."))))

(deftest split-pieces-already-added-and-missing-values
  (doseq [[state words] [[split-example/refused-on-list "get a division of the hole “initial” into parts"]
                         [split-example/drafted "judge the division “two facts” of the hole “initial”"]]]
    (let [result (split-decision state)
          ;; The initial reading never has a last piece. Exercise the
          ;; display of a named partial plan separately from the choice.
          partial {:squares #{1} :joinings #{} :phase :building :last 1}
          changed (assoc-in result [:decision :plan :state-names 0 :partial] partial)]
      (is (str/includes? (text changed :belief) (str "Pieces added: " words ". Last added: " words ".")))
      (is (not (str/includes? (text changed :belief) "The last statement is")))))
  (let [result (split-decision split-example/drafted)
        missing (-> result
                    (update-in [:decision :plan :entries 1 :proposal] dissoc :name)
                    (update-in [:decision :proposal-adequacy] dissoc :value))]
    (is (= [:proposal-adequacy :division-name] (:absent (nth (steps/steps missing) 4))))
    (is (str/includes? (text missing :policies) "judge the division “not in the record”"))
    (is (str/includes? (text missing :policies) "adequate is not in the record."))))

(deftest ordinary-pages-match-main-byte-for-byte
  ;; UTF-8 bytes from main d3ff00c88, before adding the split display, but
  ;; for one sentence: it now says what the price is the weight of.
  (doseq [[result digest] [[(fresh) "ab4ec0101e09da2d228a4fd619c2224d41644de87aca2cdeb6aa130838b0dde2"]
                           [(tied) "9152bdfc918022bfcf7bce0760de45c757df01b3a3e8f6e248b30baedddd84fb"]]]
    (let [text (page/page (steps/steps result))]
      (is (not (str/includes? text "proposed division")))
      (is (= digest (host/sha256 (.getBytes ^String text "UTF-8")))))))

(deftest earlier-declines-stay-attributed-to-their-text
  ;; SituatedMove.given and why at 53effdc754. A new reading clears
  ;; both closures. The old list cannot supply the new parent.
  (let [view split-example/view
        id "initial"
        write [:write-pattern id]
        ask [:ask-split id]
        decline (fn [s action words]
                  (click/apply view s action [:no-answer {:who "author" :words words}]))
        first-answer (decline split-example/refused-on-list ask "Not divisible.")
        none (click/apply view first-answer [:fit-row id] ex/none-answer)
        both (decline none write "No pattern.")
        changed (assoc view :text-hash "new")
        reading (assoc (get-in both [:mission :rows 0 :hole :place :reading]) :content-sha256 "new")
        refreshed (:saved (click/resume {:id "a" :text reading} "a" both))
        row (get-in refreshed [:mission :rows 0])
        again (click/apply changed refreshed [:fit-row id] (assoc-in ex/none-answer [1 :text-hash] "new"))
        finished (click/apply changed again write [:no-answer {:who "writer" :words "Still none."}])
        result (move/decide-move changed finished [] 4)
        reasons (:reasons result)
        text (:text (last (steps/steps result)))]
    (is (= text (:text (last (steps/steps (assoc result :view changed))))))
    (is (= :returned (:kind result)))
    (is (= [[:fit-row id] :stop] (click/actions changed refreshed)))
    (is (= [write :stop] (click/actions changed again)))
    (is (nil? (split/parent-statement refreshed row)))
    (doseq [kind [:split :write]]
      (is (click/closed? both id (:text-hash view) kind))
      (is (not (click/closed? refreshed id "new" kind))))
    (is (= [["initial" [[:no-answer :split "hash" "author" "Not divisible."]
                        [:no-answer :write "hash" "author" "No pattern."]
                        [:no-answer :write "new" "writer" "Still none."]]]] reasons))
    (doseq [page [text (ending/return-text reasons "new")]]
      (is (= 2 (count (re-seq #"This answer was about an earlier text" page))))
      (is (str/includes? page "author saw no division of the hole into parts. In the seat's words: “Not divisible.”. This answer was about an earlier text"))
      (is (str/includes? page "author declined to write a pattern. In the seat's words: “No pattern.”. This answer was about an earlier text"))
      (is (str/includes? page "“No pattern.”. This answer was about an earlier text"))
      (is (str/ends-with? page "“Still none.”.")))))
