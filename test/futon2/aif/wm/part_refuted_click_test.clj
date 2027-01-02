(ns futon2.aif.wm.part-refuted-click-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as fixture]
            [futon2.aif.wm.click-ending-class :as ending]
            [futon2.aif.wm.lifecycle-first-fit :as fit]
            [futon2.aif.wm.lifecycle-part-refuted :as refuted]
            [futon2.aif.wm.lifecycle-part-refuted-test :as parts]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-move :as move]
            [futon2.aif.wm.lifecycle-split-test :as example]
            [futon2.aif.wm.lifecycle-start-test :as start]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.plan-move :as plan-move]
            [futon2.aif.wm.selection-feasibility :as feasibility]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as scenario]))

(defn- not-done [id statement]
  [:not-done {:row id :statement statement :worker "worker" :reason "cannot produce this part"
              :receipt "work-B" :assumptions []}])

(defn- attempt [id reply diagnosis]
  [:with-reading reply 0 (assoc diagnosis :hole-id id)])

(deftest reading-after-failure-only
  ;; ordinaryResult and the valid replacement's final value decide.
  (let [saved (:saved (split/split-row example/initial example/plan))
        action [:attempt-fill "B"]
        pass (#'example/pass example/b)
        fail (assoc-in pass [2 :value] :recorded-mismatch)
        already-failed (click/apply example/view saved action fail)
        reversed (assoc fail 4 {:diagnosis nil :rebuttal ["check the replay" (get pass 2)]})
        diagnosis (parts/impossible "B")]
    (doseq [[s reply] [[saved pass] [saved reversed] [already-failed fail]
                      [saved (assoc pass 1 "wrong statement")]]]
      (is (= (click/apply example/view s action reply)
             (move/apply example/view s action (attempt "B" reply diagnosis)))))
    (is (not (move/verdict? (attempt "B" fail (assoc diagnosis :cost :low)))))
    ;; LifecycleFillCostLabel.withReading: a level on either reading is refused by name.
    (doseq [level [:low nil]
            reply [(attempt "B" fail (assoc diagnosis :cost level))
                   (attempt "B" (assoc-in fail [2 :cost] level) diagnosis)]]
      (is (= {:error :observation-cost-label :saved saved}
             (move/apply example/view saved action reply)
             (plan-move/step example/view saved action reply))))
    (let [with-reading (attempt "B" fail diagnosis)
          result (move/apply example/view (assoc saved :current {:costs (:counts (cost/initial-costs)) :learned nil}) action with-reading)
          note (second (peek (:trail result)))]
      (is (= {:costs (:counts (cost/initial-costs)) :learned nil} (:current result)))
      (is (= [:fill :part-refuted] (mapv first (:trail result))))
      (is (= 1 (count (:readings (feasibility/from-save result)))))
      (is (= ["B" "initial" "A" "B"] (split/mentioned [:part-refuted
                                                      (assoc note :removed ["A"] :reopened ["B"])])))
      (is (nil? (:reason note))))
    (let [wrong (assoc-in (attempt "B" fail diagnosis) [3 :hole-id] "future")
          result (move/apply example/view saved action wrong)]
      (is (= (:mission already-failed) (:mission result)))
      (is (= :not-open (get-in result [:trail 1 1 :reason])))
      (is (some #{"future"} (split/used {:saved result}))))
    (let [wrapped (attempt "B" (attempt "B" fail diagnosis) diagnosis)]
      (is (= [:rejected action :wrong-action wrapped]
             (peek (:trail (move/apply example/view saved action wrapped))))))))

(defn- following [input result]
  (let [trace (get-in result [:record :trace])]
    (assoc input :saved (:store result) :view (constantly (:view trace))
           :patterns (constantly (:patterns trace)))))

(deftest three-clicks-and-the-return
  ;; PartRefutedClick.threeClicks, observed, and V-LEAN-151's fourthClick.
  (let [input (#'scenario/split-input)
        normal @#'scenario/split-reply
        first-run (whole/click input normal)
        second-input (following input first-run)
        second-run (whole/click second-input normal)
        third-input (following input second-run)
        try-b [:attempt-fill "B"]
        response (attempt "B" (not-done "B" (:statement example/b)) (parts/impossible "B"))
        reply (fn [s v a] (if (= a try-b) response (normal s v a)))
        third-run (whole/click third-input reply)
        trace (get-in third-run [:record :trace])
        [work] (:moves trace)
        saved (:last trace)
        note (second (peek (:trail saved)))
        returned (get-in third-run [:store "a"])
        fourth-input (following third-input third-run)
        fourth-run (whole/click fourth-input reply)]
    (is (= [try-b] (mapv :action (:moves trace))))
    (is (= :returned (first (:ending trace))))
    (is (whole/held-result? work))
    (is (= :stop-the-line (ending/ending-class trace nil)))
    (is (= ["initial" "A"] (mapv #(get-in % [:hole :id]) (get-in saved [:mission :rows]))))
    (is (= [81/122 243/244] (mapv :belief (get-in saved [:mission :rows]))))
    (is (= [nil "initial" ["A"] ["B"] [0] ["A"]]
           ((juxt :reason :parent :stayed :removed :ended :credited) note)))
    (is (= [:passing-witness :recorded-mismatch] (mapv :value (:readings (feasibility/from-save returned)))))
    (is (= 2/3 (:chance (feasibility/from-save returned))))
    (is (true? (get (peek (:trail returned)) 2)))
    (is (not (click/delivered returned)))
    (is (:valid? (whole/check third-input third-run)))
    (is (false? (:valid? (whole/check third-input
                                     (assoc-in third-run [:record :trace :moves 0 :after :splits 0 :ended] false)))))
    (is (= :returned (first (get-in fourth-run [:record :trace :ending]))))
    (is (empty? (get-in fourth-run [:record :trace :moves])))
    (is (= 2/11 (:chance (feasibility/from-save (get-in fourth-run [:store "a"])))))))

(deftest failure-spell-restarts-for-the-parent-and-reopened-rows
  ;; freshLimit and changes. The note adds no observation itself.
  (let [note [:part-refuted {:parent "initial" :reopened ["other"]}]
        failed (fn [id b n]
                 [:fill "statement" (assoc fixture/mismatch :hole-id id) b n [] nil])
        trail [(failed "initial" 1/2 1/10) (failed "other" 1/2 1/10) note
               (failed "initial" 9/20 1/12) (failed "other" 11/20 11/92)
               (failed "initial" 1/12 1/100)]]
    (is (= 9/20 (click/before-failures "initial" trail)))
    (is (= 11/20 (click/before-failures "other" trail)))
    (is (= 1/12 (click/update 9/20 :recorded-mismatch)))
    (is (= 1/100 (click/update 1/12 :recorded-mismatch)))))

(defn- split-part [id goal share]
  (#'example/part id id goal share))

(defn- split-as [saved parent goal parts]
  (let [p (#'example/plan-for parent "Combine" goal parts)
        result (split/split-row {:saved saved} p)]
    (is (true? (:accepted (peek (get-in result [:saved :splits])))))
    (:saved result)))

(deftest returning-a-parent-after-another-division-ended
  ;; PartReturn: all three divisions are installed by the ledger, and
  ;; X and Y pass through the ordinary fill operation.
  (let [text "Name required."
        conditions (assoc example/conditions :conditions
                          (mapv (fn [i] {:words (str (get (vec text) i)) :place [i (inc i)]
                                         :ticked false :fact i}) (range 5)))
        input (first start/fixtures)
        init (:saved (click/resume input 0 nil conditions))
        root (split/from-list (click/find-row init "initial") conditions)
        a (split-part "A" #{0 1} 3/4)
        b (assoc (split-part "B" #{2 3 4} 2/3) :needs ["A"])
        one (split-as init root #{0 1 2 3 4} [a b])
        t (#'example/built-part (split-part "T" #{0 1 4} 55/56))
        u (split-part "U" #{2 4} 54/55)
        two (split-as one (click/find-row one "A") #{0 1} [t u])
        x (split-part "X" #{2} 37/38)
        y (split-part "Y" #{3 4} 36/37)
        three (split-as two (click/find-row two "B") #{2 3 4} [x y])
        after (:saved (refuted/retire three "U" 1 (parts/impossible "U")))
        final (click/apply example/view
                           (click/apply example/view after [:attempt-fill "X"] (#'example/pass x))
                           [:attempt-fill "Y"] (#'example/pass y))
        back (click/find-row final "B")]
    (is (= ["T" "U"] (get-in three [:splits 2 :proposal :parent :needs])))
    (is (= ["T" "A"] (:needs back)))
    (is (split/names-present? final))
    (is (contains? (:credited (fit/credit (:mission final))) back))
    (is (split/parent-on? final back back))
    (is (= #{0 1 2 3 4} (click/finish final)))))

(deftest turn-back-before-expanding-the-latest-division
  ;; PartReturn.newParts, twoEnds, missingName and returnWithoutEnds.
  (let [t (assoc-in example/whole [:hole :id] "T")
        row (assoc example/whole :needs ["T" "U"])
        entry (fn [id parts ended]
                {:accepted true :ended ended
                 :proposal {:parent (assoc-in example/whole [:hole :id] id)
                            :parts (mapv #(hash-map :id %) parts)}})
        old (entry "A" ["T" "U"] true)
        newer (entry "A" ["Z" "W"] false)
        outer (entry "initial" ["A"] true)
        start (assoc-in (:saved example/initial) [:mission :rows] [t])
        run (fn [entries row] (:needs (click/return-needs (assoc start :splits entries) row)))]
    (is (= ["T" "Z" "W"] (run [old newer] row)))
    (is (= ["T" "initial"] (run [outer old] row)))
    (is (= ["A"] (run [old] (assoc row :needs ["U"]))))
    (is (= ["T" "U"] (run [(assoc old :ended false) newer] row)))
    (is (= ["T" "Z" "W"] (run [newer] (assoc row :needs ["T" "A"]))))
    (is (= ["A" "T"] (run [old] (assoc row :needs ["U" "A" "U" "T" "T"]))))))

(deftest yes-restores-the-first-prior-of-the-new-spell
  ;; PartRefutedClick.operatorReset, with the return and two failures supplied.
  (let [row (assoc (get-in fixture/typed [:mission :rows 0]) :belief 1/100)
        bad (fn [old new] [:fill "proposal" fixture/mismatch old new [] nil])
        ending [:returned [["initial" [:not-better]]] true]
        saved (-> fixture/typed
                  (assoc-in [:mission :rows 0] row)
                  (assoc :trail [(bad 1/2 1/10) [:part-refuted {:parent "initial" :reopened []}]
                                 (bad 9/20 1/12) (bad 1/12 1/100) ending]))
        result (click/answer saved 4 "Ready" "receipt" true)]
    (is (= 9/20 (click/prior result fixture/fill)))))

(deftest parent-returns-with-names-of-the-active-split
  ;; PartRouting.NameCase.routedB. Three accepted divisions, where the
  ;; third's built part settles both parts of the second.
  (let [root (assoc example/whole :belief 1/1000)
        start (-> (:saved example/initial)
                  (assoc-in [:mission :rows] [root])
                  (assoc-in [:mission :want-of "initial"] #{0 1 2 3 4}))
        a (split-part "A" #{0 1} 1/10)
        b (assoc (split-part "B" #{2 3} 1/10) :needs ["A"])
        c (split-part "C" #{4} 1/10)
        one (split-as start root #{0 1 2 3 4} [a b c])
        x (#'example/built-part (split-part "X" #{2} 3/4))
        y (#'example/built-part (split-part "Y" #{3} 2/3))
        two (split-as one (click/find-row one "B") #{2 3} [x y])
        z (#'example/built-part (split-part "Z" #{0 1 2 3} 3/4))
        w (split-part "W" #{4 0} 2/3)
        three (split-as two (click/find-row two "A") #{0 1} [z w])
        back (click/find-row three "B")]
    (is (= ["A"] (get-in three [:splits 1 :proposal :parent :needs])))
    (is (= ["Z" "W"] (:needs back)))
    (is (split/names-present? three))
    (is (not (contains? (:credited (fit/credit (:mission three))) back)))))
