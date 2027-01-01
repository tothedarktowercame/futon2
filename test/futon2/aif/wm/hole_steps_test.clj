(ns futon2.aif.wm.hole-steps-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.click-steps :as page]
            [futon2.aif.wm.hole-steps :as steps]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-first-step :as first-step]
            [futon2.aif.wm.plan-move :as move]
            [futon2.aif.wm.plan-steps :as plan]))

(defn- decide [saved]
  (move/decide-move ex/view saved [] 4))

(defn- text [result part]
  (:text (first (filter #(= part (:part %)) (steps/steps result)))))

(defn- two-holes [belief needs]
  (let [row (first (get-in ex/typed [:mission :rows]))]
    (-> ex/typed
        (update-in [:mission :rows] conj (-> row (assoc-in [:hole :id] "other")
                                            (assoc :belief belief :needs needs)))
        (assoc-in [:mission :want-of "other"] #{:other}))))

(defn- failed []
  (decide (:saved (click/click ex/view ex/typed ex/failing))))

(deftest saved-steps
  (let [result (decide ex/typed)
        steps (steps/steps result)
        trial (get-in result [:decision :hole :trial])
        reading (get-in trial [:step 0])]
    (is (= [:belief :observation :belief :preference :policies :g :choice :update]
           (mapv :part steps)))
    (is (= (range 1 9) (map :n steps)))
    (is (every? #(= 3 (:layer %)) steps))
    (is (= [[:gamma]] (keep :absent steps)))
    (is (= steps (steps/steps (select-keys result [:decision :action]))))
    (is (= (page/page steps) (page/page (steps/steps (select-keys result [:decision :action])))))
    (is (= (:D reading) (get-in steps [0 :values :D])))
    (is (= (:obs reading) (get-in steps [1 :values :obs])))
    (is (= (:belief reading) (get-in steps [2 :values :belief])))
    (is (= (:C reading) (get-in steps [3 :values :C])))
    (is (= (:E reading) (get-in steps [4 :values :E])))
    (is (= (:G reading) (get-in steps [5 :values :G])))
    (is (= (get-in result [:decision :hole :actions]) (get-in steps [6 :values :actions])))
    (is (str/includes? (text result :observation) "nothing tried, no result and low cost"))
    (is (str/includes? (text result :observation) "convention"))
    (is (str/includes? (text result :update) "will update the saved chance"))))

(deftest fresh-and-failed-scores
  ;; LifecycleClick.wins and LifecycleFirstStep.scores, as checked in
  ;; lifecycle-click-test/mixed-priors and the failed attempt there.
  ;; SituatedNextMove.startingScore (mathlib4 10cdf1a1fb): the starting
  ;; cost law adds log(2)/42 to each fixed G. LifecycleCostLearning.startLaw
  ;; gives the cost entropy 0.1933, which moves from risk to ambiguity.
  (let [fresh (decide ex/typed)
        retry (failed)]
    (is (str/includes? (text fresh :belief) "“initial” has a saved chance of success of 0.5000."))
    (is (str/includes? (text retry :belief) "“initial” has a saved chance of success of 0.1000."))
    (is (str/includes? (text retry :belief) "The work can be done and has not been tried. Chance 0.5000."))
    (is (str/includes? (text fresh :g) "To do the work for “initial”. Risk 1.5868, ambiguity 0.5184, novelty 0.0000. G 2.1052."))
    (is (str/includes? (text retry :g) "To do the work for “initial”. Risk 2.4740, ambiguity 0.5184, novelty 0.0000. G 2.9924."))
    (doseq [result [fresh retry]]
      (is (str/includes? (text result :g) "To stop. Risk 2.6266, ambiguity 0.1933, novelty 0.0000. G 2.8199.")))
    (is (str/includes? (text retry :choice) "The trial chose to stop."))
    (is (str/includes? (text retry :choice) "The reasons are on the layer 2 page."))
    (is (str/includes? (page/page (plan/steps retry)) "trying again scores worse than stopping"))
    (is (not (str/includes? (page/page (steps/steps retry)) "trying again scores worse than stopping")))))

(deftest scores-belong-to-the-move
  (let [mixed (decide (two-holes 1/10 []))]
    (doseq [result [(decide ex/typed) (failed) mixed]]
      (let [{:keys [actions G risk ambiguity novelty]} (:values (nth (steps/steps result) 5))
            lines (filter #(str/starts-with? % "To ") (str/split-lines (text result :g)))]
        (is (= G (mapv (fn [r a n] (- (+ (:value r) (:value a)) (:value n))) risk ambiguity novelty)))
        (is (= (count actions) (count G) (count lines)))
        (doseq [[i line] (map vector (sort-by G (range (count G))) lines)]
          (is (str/starts-with? line (str "To " (plan/action-text (:action (actions i))) ".")))
          (is (str/ends-with? line (str "G " (page/decimal (G i)) "."))))))
    (is (str/includes? (text mixed :belief) "“other” has a saved chance of success of 0.1000."))
    (is (str/includes? (text mixed :g) "To do the work for “other”. Risk 2.4740"))
    (is (str/includes? (text mixed :g) "To do the work for “initial”. Risk 1.5868"))))

(deftest tie-in-listed-order
  (let [result (decide (two-holes 1/2 []))]
    (is (= [ex/fill [:attempt-fill "other"]] (:hole-ties result)))
    (is (= ex/fill (:action result)))
    (is (str/includes? (text result :choice)
                       "Tied: do the work for “initial”; do the work for “other”. The first in listed order wins, with stop last."))
    (is (str/ends-with? (text result :choice) "The trial chose to do the work for “initial”."))))

(deftest assumed-and-waiting
  (let [saved (two-holes 1/2 ["initial"])
        open (decide saved)
        waiting (decide (assoc-in saved [:mission :rows 0 :belief] 1/10))
        met (decide (assoc-in saved [:mission :stated] #{:unit}))]
    (is (= ["initial"] (click/assumed saved (get-in saved [:mission :rows 1]))))
    (is (str/includes? (text open :belief) "“other” has a saved chance of success of 0.5000. The work takes “initial” for granted."))
    (is (not (str/includes? (text waiting :policies) "other")))
    (is (not (str/includes? (text waiting :belief) "other")))
    (is (str/includes? (text met :belief) "“other”"))
    (is (not (str/includes? (text met :belief) "for granted")))))

(deftest weights-by-outcome
  (let [result (decide ex/typed)
        weights (first (get-in (steps/steps result) [3 :values :C]))
        groups (group-by first (map vector weights first-step/observations))
        lines (filter #(str/starts-with? % "Weight ") (str/split-lines (text result :preference)))]
    (is (= 12 (count weights) (count (set (map second (mapcat identity (vals groups)))))))
    (is (= [8/33 4/33 2/33 1/33 1/66] (sort > (keys groups))))
    (is (= ["Weight 0.2424 for 2 outcomes: a pass at low cost, a pass at medium cost."
            "Weight 0.1212 for 2 outcomes: a pass at high cost, a pass at over-budget cost."
            "Weight 0.0606 for 2 outcomes: no result at low cost, no result at medium cost."
            "Weight 0.0303 for 4 outcomes: no result at high cost, no result at over-budget cost, a recorded mismatch at low cost, a recorded mismatch at medium cost."
            "Weight 0.0152 for 2 outcomes: a recorded mismatch at high cost, a recorded mismatch at over-budget cost."] lines))
    (is (str/includes? (text result :preference) "Joe can change it."))))

(deftest stop-and-other-endings
  (let [writing (:saved (click/click ex/view ex/fresh ex/none-answer))
        result (decide writing)]
    (is (= [:write-pattern "initial"] (:action result)))
    (is (str/includes? (text result :choice) "The trial chose to stop."))
    (is (str/includes? (text result :choice) "The next move is to write a pattern for “initial”."))
    (is (= [] (steps/steps (decide ex/fresh))))
    (is (= [] (steps/steps (decide ex/fitted))))
    (is (= [] (steps/steps (decide (:saved (click/click ex/view ex/typed ex/passing))))))
    (with-redefs [first-step/run-trial (constantly {:refusal :bad-trial})]
      (let [refused (decide writing)]
        (is (= [:hole :bad-trial] (:refusal refused)))
        (is (= 1 (count (steps/steps refused))))
        (is (str/includes? (page/page (plan/steps refused)) "The calculation failed."))
        (is (str/includes? (page/page (steps/steps refused)) "The calculation failed."))
        (is (= [] (steps/steps (decide ex/typed))))))))

(deftest absent-values
  (let [result (decide ex/typed)
        path [:decision :hole :trial :step 0]
        scores (update-in result path dissoc :G)
        observation (update-in result path dissoc :obs)
        choice (update-in result [:decision :hole] dissoc :selected)]
    (is (= [:G] (:absent (nth (steps/steps scores) 5))))
    (is (str/includes? (text scores :g) "G not in the record."))
    (is (not (str/includes? (text scores :g) "G 0.0000")))
    (is (= [:obs] (:absent (nth (steps/steps observation) 1))))
    (is (str/includes? (text observation :observation) "not in the record"))
    (is (= [:gamma :selected] (:absent (nth (steps/steps choice) 6))))
    (is (str/includes? (text choice :choice) "The move chosen is not in the record."))))

(deftest missing-columns-and-partial-refusal
  (let [result (decide (two-holes 1/2 ["initial"]))
        old (update-in result [:decision :plan] dissoc :state-names)
        partial (assoc result :refusal [:hole :bad-trial])
        weights (assoc-in result [:decision :hole :trial :step 0 :C 0 0] nil)]
    (is (not (str/includes? (text old :belief) "for granted")))
    (is (str/includes? (text old :belief) "The starting situation is not in the record."))
    (is (= [:C] (:absent (nth (steps/steps weights) 3))))
    (is (str/includes? (text weights :preference) "Some weights are not in the record."))
    (is (= [:belief :observation :belief :preference :policies :g :choice]
           (mapv :part (steps/steps partial))))
    (is (str/includes? (:text (last (steps/steps partial))) "The calculation failed."))))

(deftest differing-beliefs-name-their-move
  (let [result (decide ex/typed)
        path [:decision :hole :trial :step 0 :belief]
        flipped (vec (reverse (get-in result (conj path 1))))
        lines (str/split-lines (:text (nth (steps/steps (assoc-in result (conj path 1) flipped)) 2)))
        [work stop] (split-with #(not= "If the move is to stop." %) lines)]
    (is (= "If the move is to do the work for “initial”." (first work)))
    (is (= "If the move is to stop." (first stop)))
    (is (some #(str/includes? % "has not been tried") work))
    (is (some #(str/includes? % "has been tried") stop))))
