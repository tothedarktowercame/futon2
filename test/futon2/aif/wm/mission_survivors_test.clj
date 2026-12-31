(ns futon2.aif.wm.mission-survivors-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.mission-choice :as choice]
            [futon2.aif.wm.mission-survivors :as survivors]))

;; SelectionBenefitRequired.Example.m and SelectionBenefitUnrealised.Example.m.
(def policy {:patterns [:only-what-can-start-now] :steps [:ready-gate]})
(def ready {:giraffe [:ready 0 0] :placed-work false :unmet-need false
            :named-later-item false :non-work-placement false})
(def a {:field [{:target 1 :reach 1} {:target 2 :reach 1}]
        :facts {1 ready 2 ready} :rank-keys [2 1]
        :mission-ids ["a" "c"]
        :kinds [[:single "x"] [:set ["y" "z"]]] :policies [policy]})
(def c {:field [{:target 1 :reach 1}] :facts {1 ready} :rank-keys [1]
        :mission-ids ["c"]
        :kinds [[:set ["y" "z"]]] :policies [policy]})
(def inputs {:store (constantly nil) :promised (constantly false)
             :observations (constantly [])
             :kernel (fn [[avail _ _] report] (if (= report (= avail :pending)) 3/4 1/4))
             :focus 1 :relation (fn [_ _] :focus) :temperature 1 :draw nil
             :preference [11/23 7/23 1/23 1/23 3/23]})

(defn certified [result]
  (is (false? (:lean-record? result)))
  (is (= :valid (get-in result [:certificate :run])))
  (is (= :valid (:run (engine/check-record (:trial result)))))
  result)

(defn encloses [box real]
  (is (<= (:lo box) real (:hi box)))
  (is (< (- (:hi box) (:lo box)) 1/1000000000)))

(deftest unit-twelve
  ;; SelectionSurvivors.Example.ready, two, scores, masses, cost.
  (is (= [1 2] (survivors/best-tied a 0)))
  (is (= [[0 1] [0 2]] (survivors/pairs a)))
  (is (= 92 (survivors/work a)))
  (let [expanded (survivors/expand a)
        scores (survivors/score-pairs a inputs 92)]
    (is (= [{:patterns [:only-what-can-start-now] :steps [[:gate :target 1]]}
            {:patterns [:only-what-can-start-now] :steps [[:gate :target 2]]}]
           (:policies expanded)))
    (is (= [[0 1] [0 2]] (mapv :pair (:rows scores))))
    (is (= {[[3/5 0 2/5 0 0] 1/4] 2} (:class-sizes scores)))
    (is (= 1 (:class-count scores)))
    (is (not-any? #(contains? scores %) [:trial :certificate :outcome]))
    (doseq [row (:rows scores)]
      (is (= 3/5 (:q row)))
      (encloses (:g row) 7737453852408709/10000000000000000)))
  ;; SelectionSurvivors.Example.draw, missing, atLimit and threshold.
  (doseq [[draw alternative] [[0 [1 [0]]] [1/2 [2 [0]]] [nil nil]]]
    (let [run (certified (survivors/live-run a (assoc inputs :draw draw) 92))]
      (is (= #{[1 [0]] [2 [0]]} (:tied run)))
      (is (= alternative (:alternative run)))
      (is (= 2 (count (get-in run [:trial :step 0 :posterior]))))
      (doseq [row (:rows run)] (encloses (:mass row) 1/2))
      (if draw
        (do (is (= [92 92] (:receipt run)))
            (is (= draw (:used run))))
        (is (= [:draw] (:refusal run))))))
  (is (= [:over-budget 92 91] (:refusal (survivors/live-run a inputs 91))))
  ;; SelectionSurvivors.refusesOver takes priority over an inadmissible stop.
  (is (= [:over-budget 92 91]
         (:refusal (survivors/live-run a (assoc inputs :preference [1 0 0 0 0]) 91))))
  (is (= [:inadmissible-risk]
         (:refusal (survivors/live-run a (assoc inputs :preference [1 0 0 0 0]) 92)))))

(deftest reversed-field
  ;; SelectionSurvivors.Example.reverse, orderFree and decisionFree.
  (let [reversed (update a :field reverse)]
    (is (= 1 (:target (choice/cascade-pick a policy))))
    (is (= 2 (:target (choice/cascade-pick reversed policy))))
    (is (= [[0 1] [0 2]] (survivors/pairs reversed)))
    (is (= (survivors/expand a) (survivors/expand reversed)))
    (doseq [draw [nil 0 1/2]]
      (let [args (assoc inputs :draw draw)]
        (is (= (certified (survivors/live-run a args 92))
               (certified (survivors/live-run reversed args 92))))))))

(deftest unit-thirteen
  ;; SelectionSurvivors.Example.unchanged, singleton and work.
  (is (= [[0 1]] (survivors/pairs c)))
  (is (= 39 (survivors/work c)))
  (let [result (certified (survivors/live-run c inputs 39))
        row (first (:rows result))]
    (is (= [1 [0]] (:alternative result)))
    (is (= [39 39] (:receipt result)))
    (is (nil? (:used result)))
    (is (= 1 (:pick row)))
    (encloses (:g row) 7737453852408709/10000000000000000)
    (is (= {:lo 1 :hi 1} (:mass row))))
  (is (= [:over-budget 39 38] (:refusal (survivors/live-run c inputs 38))))
  (is (= [:over-budget 39 24] (:refusal (survivors/live-run c inputs 24)))))

(deftest observations
  ;; SelectionSurvivors.Example.afterReport and setPrior.
  (let [observed (assoc inputs :observations {"y" [true]})
        result (certified (survivors/live-run a observed 92))]
    (is (= [[0 1] [0 2]] (:pairs result)))
    (is (= [:prior :set] (mapv #(get-in % [:reading :origin]) (:rows result))))
    (is (= [3/5 3/5] (mapv :q (:rows result))))
    (is (= [:draw] (:refusal result)))
    (doseq [r (:rows result)]
      (encloses (:g r) 7737453852408709/10000000000000000)
      (encloses (:mass r) 1/2))
    ;; Unit 19 report, verification pending. Here c is single y, unlike
    ;; the set-link fixture. Unit 17 supplies the updated q.
    (let [single (assoc-in a [:kinds 1] [:single "y"])
          run (certified (survivors/live-run single (assoc inputs :observations {"c" [true]}) 92))
          [x y] (:rows run)]
      (is (= [3/5 5/7] [(:q x) (:q y)]))
      (encloses (:g x) 7737453852408709/10000000000000000)
      (encloses (:g y) 5744422896307707/10000000000000000)
      (encloses (:mass x) 4503385040575281/10000000000000000)
      (encloses (:mass y) 5496614959424719/10000000000000000)
      (is (= [2 [0]] (:alternative run)))
      (is (nil? (:used run))))))

;; SelectionSurvivors.next and bestTied. The last order alone supplies
;; the comparison. A gate after it removes target 3 before maximisation.
(def ordered-menu
  {:field [{:target 3 :reach 1} {:target 2 :reach 1/2} {:target 1 :reach 1/2}]
   :facts {1 (assoc ready :giraffe [:ready 2 5])
           2 (assoc ready :giraffe [:ready 2 3])
           3 (assoc ready :giraffe [:not-ready 9 5])}
   :rank-keys [1 1 4]
   :mission-ids ["x" "y" "z"]
   :kinds [[:single "x"] [:single "y"] [:single "z"]]
   :policies [{:patterns [:what-others-wait-on-first] :steps [:by-unblocks :ready-gate]}
              {:patterns [:find-out-before-building] :steps [[:order :rank]]}
              {:patterns [:prepare-the-ground] :steps [:by-cone]}
              {:patterns [:only-what-can-start-now] :steps [[:order :reach]]}
              {:patterns [:what-others-wait-on-first] :steps [:by-cone :by-unblocks]}
              {:patterns [:only-what-can-start-now] :steps [[:gate :undetermined]]}]})

(deftest orders-and-gates
  ;; SelectionSurvivors.survivors, lastKey, sorted, bestTied and pairs.
  (is (= [2 1] (mapv :target (survivors/survivors ordered-menu 0))))
  (is (= [1 2] (survivors/best-tied ordered-menu 0)))
  (is (= [1 2] (survivors/best-tied ordered-menu 1)))
  (is (= [1 3] (survivors/best-tied ordered-menu 2)))
  (is (= [1 2] (survivors/best-tied ordered-menu 3)))
  (is (= [3] (survivors/best-tied ordered-menu 4)))
  (is (= [] (survivors/best-tied ordered-menu 5)))
  (is (= [[0 1] [0 2] [1 1] [1 2] [2 1] [2 3] [3 1] [3 2] [4 3]]
         (survivors/pairs ordered-menu)))
  ;; SelectionSurvivors.canonical, canonPerm and orderFree.
  (is (= [{:target 1 :reach 1/2} {:target 2 :reach 1/2} {:target 3 :reach 1}]
         (survivors/canonical ordered-menu)))
  (is (= (survivors/expand ordered-menu)
         (survivors/expand (update ordered-menu :field reverse))))
  (is (= [{:target 1 :reach 1/2} {:target 1 :reach 1}]
         (survivors/canonical {:field [{:target 1 :reach 1} {:target 1 :reach 1/2}]}))))

(deftest singleton
  ;; SelectionSurvivors.singleton and scoreAt. Unique rank leader is
  ;; target 2. At both scoring boundaries the same target supplies q and G.
  (let [m (assoc a :policies [(assoc policy :steps [:ready-gate [:order :rank]])])
        old (choice/score-policy m inputs (first (:policies m)))
        expanded (survivors/score-at m inputs [0 2])]
    (is (= [[0 2]] (survivors/pairs m)))
    (doseq [row [old expanded]]
      (is (= 2 (:pick row)))
      (is (= 3/5 (:q row)))
      (encloses (:g row) 7737453852408709/10000000000000000))))

(deftest empty-and-twins
  ;; SelectionSurvivors.pairs and SelectionDecision.empty. No pairs
  ;; in a nonempty field is a refusal, while an empty field abstains.
  (let [empty-row (assoc policy :steps [[:gate :undetermined]])
        no-pairs (assoc c :policies [empty-row])
        mixed (assoc c :policies [empty-row policy])
        twins (assoc c :policies [policy policy])]
    (is (= [] (survivors/pairs no-pairs)))
    (is (= [:empty-menu] (:refusal (survivors/live-run no-pairs inputs 100))))
    (is (= :abstain-empty-field
           (:outcome (survivors/live-run (assoc c :field [] :policies []) inputs 0))))
    (is (= [[1 1]] (survivors/pairs mixed)))
    (is (= [1 [0]] (:alternative (certified (survivors/live-run mixed inputs 39)))))
    ;; SelectionSurvivors.keys and SelectionDecision.members, Example.twinsWin.
    (let [result (certified (survivors/live-run twins inputs 54))]
      (is (= [[0 1] [1 1]] (:pairs result)))
      (is (= #{[1 [0]]} (:tied result)))
      (is (= #{0 1} (:indices result)))
      (is (nil? (:used result))))))
