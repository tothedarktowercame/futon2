(ns futon2.aif.wm.plan-fuel-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.efe :as efe]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-first-fit :as first-fit]
            [futon2.aif.wm.lifecycle-first-fit-test :as fit]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-retype-test :as retype]
            [futon2.aif.wm.lifecycle-split-move-test :as split]
            [futon2.aif.wm.plan-fuel :as fuel]
            [futon2.aif.wm.plan-move :as move]
            [futon2.aif.wm.plan-next-move :as next-move]
            [futon2.aif.wm.plan-retype :as retype-menu]
            [futon2.aif.wm.plan-split-row :as split-trial]
            [futon2.aif.wm.plan-typing-choice :as plan]
            [futon2.aif.wm.plan-typing-choice-test :as fixture]))

(def supply [(dissoc fit/alt :statement :verdict)])
(def ra [:type-hole "initial" ["press-alt" "press-v1"]])
(def rb [:fit-row "other"])
(def mixed-view fixture/fit-view)
(def mixed-save fixture/mixed-menu)

(defn padded [h & entries]
  (into (mapv #(vector :add-square %) entries) (repeat (- h (count entries)) [:hand-over])))

(deftest mathlib-list-order
  ;; Mathlib.Data.List.Defs.permutations and SituatedPlanFuel.lengthsAtFour, 761fc87acf.
  (is (= [[] [1] [2] [1 2] [3] [1 3] [2 3] [1 2 3]]
         (fuel/sublists [1 2 3] 4)))
  (is (= [[] [1] [2] [1 2] [3] [1 3] [2 3] [1 2 3]
          [4] [1 4] [2 4] [1 2 4] [3 4] [1 3 4] [2 3 4]]
         (fuel/sublists [1 2 3 4] 4)))
  (is (= [[1 2 3] [2 1 3] [3 2 1] [2 3 1] [3 1 2] [1 3 2]]
         (fuel/permutations [1 2 3])))
  (is (= [[1 2 3 4] [2 1 3 4] [3 2 1 4] [2 3 1 4] [3 1 2 4] [1 3 2 4]
          [4 3 2 1] [3 4 2 1] [3 2 4 1] [4 2 3 1] [2 4 3 1] [2 3 4 1]
          [4 1 2 3] [1 4 2 3] [1 2 4 3] [4 2 1 3] [2 4 1 3] [2 1 4 3]
          [4 1 3 2] [1 4 3 2] [1 3 4 2] [4 3 1 2] [3 4 1 2] [3 1 4 2]]
         (fuel/permutations [1 2 3 4])))
  (let [row (get-in ex/fresh [:mission :rows 0])
        saved (assoc ex/fresh :mission
                     (assoc (:mission ex/fresh) :rows
                            (mapv #(assoc-in row [:hole :id] %) ["a" "b" "c" "d"])
                            :want-of {"a" #{:a} "b" #{:b} "c" #{:c} "d" #{:d}}))]
    (is (= 41 (count (:plans (fuel/listing ex/view saved 4)))))))

(deftest mixed-comparison
  ;; SituatedPlanFuel.Example.five, mixedLeaders and mixedChoices, 761fc87acf.
  (let [plans [(padded 3) (padded 3 0) (padded 3 1) (padded 3 0 1) (padded 3 1 0)]
        returned {:kind :returned :reasons [["initial" []] ["other" []]]}]
    (doseq [[n label leaders] [[0 [:nothing-looked-at 0 5] []]
                              [2 [:best-found-within 2 2 3] [ra]]
                              [4 [:best-found-within 4 4 1] [ra]]
                              [5 [:complete 5 5] [ra rb]]
                              [6 [:complete 6 5] [ra rb]]]
            :let [{:keys [record move]} (fuel/decide mixed-view mixed-save supply 3 n)]]
      (is (= [0 1] (:entries record)))
      (is (= {0 ra 1 rb} (:actions record)))
      (is (= plans (into (:looked record) (:left record))))
      (is (= (min n 5) (count (:looked record))))
      (is (= label (:label record)))
      (is (= leaders (:leaders record)))
      (if (< n 5)
        (is (= returned move))
        (do
          (is (= ra (:action move)))
          (is (= [ra rb] (:plan-ties move))))))))

(deftest zero-fuel-and-strict-stop
  ;; SituatedPlanFuel.Example.atHalf, atTenth, atZero and stopTie, 761fc87acf.
  (let [failed (click/apply ex/view ex/typed ex/fill ex/failing)
        held (click/apply ex/view ex/typed ex/fill ex/passing)
        half (fuel/decide ex/view ex/typed [] 4 0)
        tenth (fuel/decide ex/view failed [] 4 0)]
    (is (= {:kind :act :action ex/fill :plan-ties [] :hole-ties []} (:move half)))
    (is (= {:kind :returned :reasons [["initial" [:not-better]]]} (:move tenth)))
    (is (fuel/check ex/view ex/typed [] 4 0 half))
    (with-redefs [fuel/listing (fn [& _] (throw (ex-info "searched before preemption" {})))]
      (is (= {:move {:kind :missing-pattern :row "initial" :key (get ra 2)}}
             (fuel/decide mixed-view mixed-save [] 3 0)))
      (is (= {:move {:kind :held-already}} (fuel/decide ex/view held [] 4 0))))
    (let [run step/run-trial]
      (with-redefs [step/run-trial (fn [model] (assoc (run model) :selected #{ex/fill :stop}))]
        (is (= :returned (get-in (fuel/decide ex/view ex/typed [] 4 0) [:move :kind])))))
    (doseq [n [nil -1 1/2 0.0 "5" :fuel]]
      (is (= {:refusal :invalid-plan-fuel} (fuel/decide mixed-view mixed-save supply 3 n))))))

(deftest agrees-with-ordinary-choice
  ;; SituatedPlanFuel.completeChoice and short, 761fc87acf, on existing fixtures.
  (doseq [[view saved patterns kinds]
          [[mixed-view mixed-save supply [:type-hole :fit-row]]
           [ex/view ex/fresh [] [:fit-row]]
           [split/view split/refused-on-list [ex/p split/q] [:fit-row :ask-split]]
           [split/written-view split/drafted [ex/p split/q] [:fit-row :split-by]]]]
    (let [listed (fuel/listing view saved 4)
          n (count (:plans listed))
          done (fuel/decide view saved patterns 4 n)
          short (fuel/decide view saved patterns 4 (dec n))]
      (is (pos? n))
      (is (= kinds (mapv #(first (get (:actions listed) %)) (:entries listed))))
      (is (= (move/decide-move view saved patterns 4) (:move done)))
      (is (fuel/check view saved patterns 4 n done))
      (is (= (move/reasons saved) (get-in short [:move :reasons])))
      (is (= 1 (count (get-in short [:record :left])))))))

(deftest budget-count-and-replay
  ;; PlanSearch.partition, bookkeeping and complete, 761fc87acf. Observe the
  ;; actual EFE evaluator's input and inspect the same columns in the record.
  (let [calls (atom [])
        rate efe/expected-free-energies
        run (fn [n]
              (with-redefs [efe/expected-free-energies
                            (fn [f m ps os t]
                              (when (= 3 (:horizon m)) (swap! calls conj ps))
                              (rate f m ps os t))]
                (fuel/decide mixed-view mixed-save supply 3 n)))
        empty-scan (run 0)
        zero-batches @calls
        partial-scan (run 2)]
    (is (empty? zero-batches))
    ;; Action indices here are two entries followed by hand-over. The
    ;; trial checker can replay scores, but every batch must be this prefix.
    (is (seq @calls))
    (is (= #{[[2 2 2] [0 2 2]]} (set @calls)))
    (is (nil? (:trial empty-scan)))
    (is (fuel/check mixed-view mixed-save supply 3 2 partial-scan))
    (is (false? (fuel/check mixed-view mixed-save supply 3 3 partial-scan)))
    (doseq [altered [(assoc-in partial-scan [:record :fuel] 3)
                     (update-in partial-scan [:record :entries] (comp vec reverse))
                     (-> partial-scan (update-in [:record :looked] conj (padded 3 1))
                         (update-in [:record :left] #(vec (rest %))))
                     (assoc-in partial-scan [:record :leaders] [rb])
                     (assoc-in partial-scan [:trial :stop] 1)]]
      (is (false? (fuel/check mixed-view mixed-save supply 3 2 altered))))))

(deftest request-entries-keep-click-order
  ;; SituatedPlanFuel.requestOrder, 761fc87acf. These ids sort in reverse of
  ;; the click menu.
  (let [saved (-> mixed-save (assoc :trail []) (update-in [:mission :rows] (comp vec reverse)))
        result (fuel/listing mixed-view saved 3)]
    (is (= [[:fit-row "other"] [:fit-row "initial"]]
           (mapv #(get (:actions result) %) (:entries result))))))

(deftest catalogue-entries-keep-click-order
  ;; SituatedPlanFuel.catalogueOrder and SituatedMove.names, 761fc87acf.
  ;; The physical model indexes fits by row id. The scan lists the catalogue
  ;; in click order and retains the engine indices in its policies.
  (let [other (assoc-in fit/second-pattern [:square :then] #{1})
        saved (-> mixed-save
                  (assoc :trail (conj (:trail mixed-save) (fixture/fitted-note other)))
                  (update-in [:mission :rows] (comp vec reverse)))
        result (fuel/listing fixture/view saved 3)
        ordinary (move/catalogue fixture/view saved (conj supply (dissoc other :verdict :statement)))]
    (is (= ["other" "initial"] (mapv (comp :row-id first) ordinary)))
    (is (= [1 0] (:entries result)))
    (is (= [(padded 3) (padded 3 1) (padded 3 0) (padded 3 1 0) (padded 3 0 1)]
           (:plans result)))))

(defn- fault-context []
  {:menu [retype/typing ex/fill [:ask-split "initial"]]
   :base [(assoc ex/alt :statement retype/new-statement :verdict :fits)]
   :candidates ["initial"]
   :admissible #{0}})

(deftest search-after-statement-fault
  ;; WholeClickRetype.twoEntries, three, winner and shortOnFault.
  (let [view retype/view
        saved retype/failed
        context (fault-context)
        fit retype/typing
        question [:ask-split "initial"]
        plans [(padded 4) (padded 4 0) (padded 4 1)]
        done (fuel/search view saved context 4 3)
        short (fuel/search view saved context 4 2)
        denied (assoc context :admissible #{})
        without-fit (fuel/search view saved denied 4 3)]
    (is (empty? (plan/attempts view saved)))
    (is (true? (:complete? done)))
    (is (= {0 fit, 1 question} (get-in done [:record :actions])))
    (is (= [0 1] (get-in done [:record :entries])))
    (is (= plans (get-in done [:record :looked])))
    (is (= [:complete 3 3] (get-in done [:record :label])))
    (is (= #{fit question} (set (get-in done [:record :leaders]))))
    (is (= #{[:add-square 0] [:add-square 1]} (get-in done [:scored :selected])))
    (is (nil? (:move done)))
    (is (false? (:complete? short)))
    (is (= [(padded 4 1)] (get-in short [:record :left])))
    (is (= [fit] (get-in short [:record :leaders])))
    (is (= {:kind :returned :reasons (move/reasons saved)} (:move short)))
    (is (= (:trial short) (get-in short [:scored :record])))
    (is (fuel/check-search view saved context 4 3 done))
    (is (fuel/check-search view saved context 4 2 short))
    (is (= [(padded 4) (padded 4 1)] (get-in without-fit [:record :looked])))
    (is (false? (fuel/check-search view saved denied 4 3 done)))))

(deftest supplied-order-and-distinct-owners
  (let [other (assoc-in fit/second-pattern [:square :then] #{1})
        saved (assoc mixed-save :trail (conj (:trail mixed-save) (fixture/fitted-note other)))
        menu (click/actions fixture/view saved)
        [left right] (plan/mission-entries fixture/view saved menu)
        duplicate-owner (assoc left :pattern ["different" "key"])
        context {:menu (vec (reverse menu)) :base [left left duplicate-owner right]
                 :candidates [] :admissible #{0 1 2 3}}
        result (fuel/search fixture/view saved context 4 0)
        plans (get-in result [:record :left])
        allowed #{(padded 4) (padded 4 0) (padded 4 1) (padded 4 2)
                  (padded 4 0 2) (padded 4 2 0) (padded 4 1 2) (padded 4 2 1)}]
    (is (= "initial" (:row-id left) (:row-id duplicate-owner)))
    (is (= "other" (:row-id right)))
    (is (= [0 1 2] (get-in result [:record :entries])))
    (is (= [ra [:type-hole "initial" ["different" "key"]]
            [:type-hole "other" (:pattern right)]]
           (mapv (get-in result [:record :actions]) [0 1 2])))
    (is (= allowed (set plans)))
    (is (= (count plans) (count allowed)))
    (is (nil? (:scored result)))
    (is (fuel/check-search fixture/view saved context 4 0 result))))

(deftest search-uses-saved-attempts-and-displacement
  ;; Made up. Retain the single saved attempt while handing a future
  ;; request to the search in a menu that does not include that attempt.
  (let [entry {:kind :request :row-id retype/id :square {:then #{:unit}}}
        saved (assoc-in retype/failed [:mission :rows 0 :belief] 1/2)
        view retype/view
        context {:menu [ex/fitting :stop] :base [entry] :candidates [] :admissible #{}}
        [on off] (with-redefs [plan/mission-entries (constantly [entry])]
                   [(split-trial/choose view saved [] 4 true)
                    (split-trial/choose view saved [] 4 false)])
        result (fuel/search view saved context 4 2)
        forged (assoc result :scored off)]
    (is (= #{"initial"} (plan/attempts view saved)))
    (is (= :valid (:run (engine/check-record (:record off)))))
    (is (= on (:scored result)))
    (is (not= (:record on) (:record off)))
    (is (fuel/check-search view saved context 4 2 result))
    (is (false? (fuel/check-search view saved context 4 2 forged)))
    ;; Isolate the independent settings check from the replay equality.
    (with-redefs [fuel/search (constantly forged)]
      (is (false? (fuel/check-search view saved context 4 2 forged))))))

(defn- ordinary-context [view saved]
  (let [menu (click/actions view saved)
        base (plan/mission-entries view saved menu)
        mission (:mission saved)
        trail (click/judgments (:trail saved))]
    {:menu menu
     :base base
     :candidates (next-move/extra view saved)
     :admissible
     (into #{} (keep-indexed (fn [i entry]
                               (when (and (not= :request (:kind entry))
                                          (empty? (:failed (first-fit/eligibility mission (:text view) trail entry))))
                                 i))
                             base))}))

(deftest handed-ordinary-contexts-agree
  (let [other (assoc-in fit/second-pattern [:square :then] #{1})
        two-fits (assoc mixed-save :trail (conj (:trail mixed-save) (fixture/fitted-note other)))
        two-supply (conj supply (dissoc other :verdict :statement))]
    (doseq [[view saved patterns]
            [[ex/view ex/fresh []]
             [ex/view ex/fitted [ex/p]]
             [fixture/view two-fits two-supply]
             [split/view split/refused-on-list [ex/p split/q]]
             [split/written-view split/drafted [ex/p split/q]]]
            :let [n (count (:plans (fuel/listing view saved 4)))
                  context (ordinary-context view saved)]
            budget [n (dec n)]]
      (let [ordinary (fuel/decide view saved patterns 4 budget)
            result (fuel/search view saved context 4 budget)
            record (:record ordinary)
            supplied (:record result)]
        (is (pos? n))
        (is (= (:label record) (:label supplied)))
        (is (= (set (into (:looked record) (:left record)))
               (set (into (:looked supplied) (:left supplied)))))
        (is (= (set (:sums record)) (set (:sums supplied))))
        (is (= (set (:leaders record)) (set (:leaders supplied))))
        (when (< budget n)
          (is (= (select-keys ordinary [:move :hole :trial])
                 (select-keys result [:move :hole :trial]))))))))

(deftest handed-search-refusals
  (let [context (fault-context)
        refusal {:refusal :reader-unavailable}]
    (doseq [n [nil -1 1/2 "5"]]
      (is (= {:refusal :invalid-plan-fuel} (fuel/search retype/view retype/failed context 4 n))))
    (is (= refusal (fuel/search retype/view retype/failed refusal 4 3)))
    (with-redefs [click/actions (constantly refusal)]
      (is (= refusal (fuel/search retype/view retype/failed context 4 3))))))

(defn- current-readings [view saved]
  (let [menu (click/actions view saved)
        chances (plan/today saved (plan/mission-entries view saved menu))]
    (assoc (select-keys chances [:request :fill :question])
           :typing-row (:request chances))))

(deftest readings-through-the-three-scan-menus
  ;; SituatedPlanFuel.scanAtToday and learnedWinners, on three Clojure fixtures.
  (let [other (assoc-in fit/second-pattern [:square :then] #{1})
        named (assoc mixed-save :trail (conj (:trail mixed-save) (fixture/fitted-note other)))
        names (conj supply (dissoc other :verdict :statement))]
    (doseq [[view saved patterns changed]
            [[fixture/view named names {:typing-row {"initial" 1}}]
             [mixed-view mixed-save supply {:request {"other" 0}}]
             [split/view split/refused-on-list [ex/p split/q]
              {:question {"initial" 0}}]]]
      (let [today (current-readings view saved)
            chances (move/decision-chances view saved changed)
            chosen (next-move/choose view saved 3 chances)
            complete (fuel/decide view saved patterns 3 260 changed)
            old-complete (fuel/decide view saved patterns 3 260)]
        (doseq [n [0 1 2 260]]
          (let [plain (fuel/decide view saved patterns 3 n)
                supplied (fuel/decide view saved patterns 3 n today)]
            (is (= plain supplied))
            (is (= (pr-str plain) (pr-str supplied)))))
        (is (nil? (:refusal complete)))
        (is (= (set (get-in chosen [:plan :tied]))
               (set (get-in complete [:record :leaders]))))
        (is (false? (= old-complete complete)))
        (is (true? (fuel/check view saved patterns 3 260 complete changed)))
        (is (false? (fuel/check view saved patterns 3 260 complete)))))))

(deftest supplied-fill-reaches-the-exit-and-reasons
  (let [low {:fill {"initial" 1/10}}
        half {:fill {"initial" 1/2}}
        result (fuel/decide ex/view ex/typed [] 4 0 low)]
    (is (= [["initial" [:not-better]]] (move/reasons ex/typed low)))
    (is (= [["initial" []]] (move/reasons ex/typed half)))
    (is (= {:kind :returned :reasons [["initial" [:not-better]]]} (:move result)))
    (is (= ex/fill (get-in (fuel/decide ex/view ex/typed [] 4 0 half) [:move :action])))
    (is (true? (fuel/check ex/view ex/typed [] 4 0 result low)))
    (is (false? (fuel/check ex/view ex/typed [] 4 0 result half)))
    (let [row (get-in ex/typed [:mission :rows 0])
          other (assoc-in row [:hole :id] "other")
          both (-> ex/typed
                   (assoc-in [:mission :rows] [row other])
                   (assoc-in [:mission :want-of "other"] #{:different}))]
      (is (= [["initial" [:not-better]] ["other" []]]
             (move/reasons both low))))))

(deftest supplied-chance-reaches-the-exhausted-partition
  (let [readings {:typing-row {"initial" 1}}
        normal (fuel/decide mixed-view mixed-save supply 3 2)
        learned (fuel/decide mixed-view mixed-save supply 3 2 readings)]
    (is (= (:move normal) (:move learned)))
    (is (= (get-in normal [:record :looked]) (get-in learned [:record :looked])))
    (is (false? (= (:trial normal) (:trial learned))))
    (is (true? (fuel/check mixed-view mixed-save supply 3 2 learned readings)))
    (is (false? (fuel/check mixed-view mixed-save supply 3 2 learned)))))

(deftest readings-are-validated-before-comparison
  (doseq [[readings refusal]
          [[{:fill {"initial" -1/10}} :invalid-fill-belief]
           [{:typing-row {"initial" 11/10}} :invalid-typing-chance]
           [{:review {true 1}} :invalid-review-law]]]
    (with-redefs [click/actions (constantly {:refusal :menu-read-before-validation})]
      (is (= {:refusal refusal} (fuel/decide ex/view ex/typed [] 4 0 readings)))
      (doseq [n [0 260]]
        (is (false? (fuel/check ex/view ex/typed [] 4 n (fuel/decide ex/view ex/typed [] 4 n readings) readings))))
      (is (= {:refusal refusal} (move/decide-move ex/view ex/typed [] 4 readings)))
      (is (false? (move/check ex/view ex/typed [] 4 (move/decide-move ex/view ex/typed [] 4 readings) readings))))
    ;; A record made without readings does not pass with unusable ones.
    (doseq [n [0 260]]
      (is (false? (fuel/check ex/view ex/typed [] 4 n (fuel/decide ex/view ex/typed [] 4 n) readings))))
    (is (false? (move/check ex/view ex/typed [] 4 (move/decide-move ex/view ex/typed [] 4) readings))))
  (doseq [belief [0 1]]
    (is (nil? (:refusal (fuel/decide ex/view ex/typed [] 4 0 {:fill {"initial" belief}})))))
  (let [held (click/apply ex/view ex/typed ex/fill ex/passing)]
    (with-redefs [click/actions (fn [& _] (throw (ex-info "menu read before delivery" {})))]
      (is (= {:move {:kind :held-already}}
             (fuel/decide ex/view held [] 4 0 {:fill {"initial" -1}})))
      (is (= {:kind :held-already}
             (move/decide-move ex/view held [] 4 {:fill {"initial" -1}}))))))

(deftest ordered-request-learning
  ;; LifecycleRequestChoice.OrderedExample, V-LEAN-185 section 5.
  (let [saved (assoc-in mixed-save [:mission :want-of "other"] #{0 1})]
    (doseq [horizon [3 4]
            [request action] [[5/28 rb] [1/6 ra]]]
      (let [result (fuel/decide mixed-view saved supply horizon 5
                                {:typing-row {"initial" 1/4}
                                 :request {"other" request}})]
        (is (= [:complete 5 5] (get-in result [:record :label])))
        (is (= action (get-in result [:move :action])))))))

(deftest settings-use-the-callers-readings-even-with-equal-replay
  (let [supplied {:typing-row {"initial" 1}}
        other {:typing-row {"initial" 1/4}}]
    (doseq [n [2 260]]
      (let [decision (fuel/decide mixed-view mixed-save supply 3 n supplied)]
        (with-redefs [fuel/decide (constantly decision)]
          (is (true? (fuel/check mixed-view mixed-save supply 3 n decision supplied)))
          (is (false? (fuel/check mixed-view mixed-save supply 3 n decision other))))))))

(deftest learned-complete-handed-scan
  ;; SituatedRetyping.learnedFull applies after the whole scan.
  (let [view retype/view
        saved retype/failed
        context (fault-context)
        readings {:typing-row {"initial" 1} :question {"initial" 0}}
        done (fuel/search view saved context 4 260 readings)
        old (fuel/search view saved context 4 260)
        full (plan/choose-trial saved (split-trial/prepared-context view saved context 4 readings))
        selected (:selected full)
        winners (if (set? selected) selected [selected])
        translated (into #{} (map #(if (= :hand-over (first %))
                                     :hand-over
                                     (get-in done [:record :actions (second %)])))
                         winners)]
    (is (:complete? done))
    (is (= translated (set (get-in done [:record :leaders]))))
    (is (= [retype/typing] (get-in done [:record :leaders])))
    (is (not= (get-in old [:record :leaders]) (get-in done [:record :leaders])))
    (doseq [n [2 260]]
      (let [result (fuel/search view saved context 4 n readings)]
        (is (true? (fuel/check-search view saved context 4 n result readings)))
        (is (false? (fuel/check-search view saved context 4 n result)))))))

(deftest readings-follow-the-handed-fit-order
  ;; Made up: reverse the rows so catalogue order differs from in-hand order.
  (let [other (assoc-in fit/second-pattern [:square :then] #{1})
        saved (-> mixed-save
                  (assoc :trail (conj (:trail mixed-save) (fixture/fitted-note other)))
                  (update-in [:mission :rows] (comp vec reverse)))
        supply (conj supply (dissoc other :verdict :statement))
        view fixture/view
        own (plan/mission-entries view saved (click/actions view saved))
        context (retype-menu/context view saved supply)
        readings {:typing-row {"initial" 1/5 "other" 4/5}}
        listed (split-trial/prepared-context view saved context {:horizon 3 :stage :listing} readings)
        done (fuel/search view saved context 3 260 readings)]
    (is (= ["initial" "other"] (mapv :row-id own)))
    (is (= ["other" "initial"] (mapv :row-id (:base context))))
    (is (= [4/5 1/5] (get-in listed [:chances :typing])))
    (is (:complete? done))
    (is (= "other" (get-in done [:record :leaders 0 1])))))

(deftest handed-exit-uses-readings
  ;; Made up: keep the original attempt available beside an open fault.
  (let [context (fault-context)
        saved (assoc-in retype/failed [:mission :rows 0 :belief] 1/2)
        low {:fill {"initial" 1/10}}
        half {:fill {"initial" 1/2}}
        result (fuel/search retype/view saved context 4 0 low)]
    (is (= {:kind :returned :reasons [["initial" [:not-better]]]} (:move result)))
    (is (= ex/fill (get-in (fuel/search retype/view saved context 4 0 half) [:move :action])))
    (is (true? (fuel/check-search retype/view saved context 4 0 result low)))
    (is (false? (fuel/check-search retype/view saved context 4 0 result half)))
    (is (= {:refusal :invalid-fill-belief}
           (fuel/search retype/view saved context 4 0 {:fill {"initial" -1/10}})))
    (is (false? (fuel/check-search retype/view saved context 4 0 result {:fill {"initial" -1/10}})))))
