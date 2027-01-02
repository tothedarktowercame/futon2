(ns futon2.aif.wm.lifecycle-cost-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-test :as parts]
            [futon2.aif.wm.plan-move :as move]
            [futon2.aif.wm.plan-next-move :as next-move]
            [futon2.aif.wm.plan-split-row :as proposal]
            [futon2.aif.wm.plan-split-row-test :as draft]
            [futon2.aif.wm.plan-typing-choice :as plan]))

(defn receipt [id kind mark]
  {:id id :kind kind :mark mark})

(defn high [kind n]
  (cost/carry-costs (cost/initial-costs)
                    (mapv #(receipt (str %) kind [:whole :high]) (range n))))

(defn- readout [counts]
  (when counts {:costs counts :learned nil}))

(deftest starting-columns
  ;; seedTotal, startLaw, one, many and otherColumn.
  (let [initial (cost/initial-costs)
        seed (:counts initial)
        one (:counts (high :attempt-fill 1))
        ten (:counts (high :attempt-fill 10))]
    (is (= {:seen #{} :partial 0 :unknown 0} (dissoc initial :counts)))
    (is (= (set cost/kinds) (set (keys seed))))
    (doseq [kind cost/kinds]
      (is (= {:low 135/14 :medium 5/42 :high 5/42 :over-budget 5/42} (seed kind)))
      (is (= 10 (reduce + (vals (seed kind)))))
      (is (= {:low 81/84 :medium 1/84 :high 1/84 :over-budget 1/84}
             (cost/cost-forecast seed kind)))
      (when-not (= kind :attempt-fill)
        (is (= (seed kind) (one kind) (ten kind)))))
    (is (= 47/462 (:high (cost/cost-forecast one :attempt-fill))))
    (is (= 85/168 (:high (cost/cost-forecast ten :attempt-fill))))
    (is (= 1 (reduce + (vals (cost/cost-forecast ten :attempt-fill)))))))

(deftest column-and-reading
  ;; column, usedForChoice, Receipt.level, mixed, partialStep, unknownStep,
  ;; firstReceipt, betweenClicks and updateNames. mixed in Lean uses a
  ;; low lower bound. partialStep also covers the medium bound here.
  (let [actions [ex/fitting ex/typing ex/writing [:ask-split "initial"]
                 [:split-by "initial" "draft"] ex/fill :stop]
        initial (cost/initial-costs)
        whole (receipt "1" :attempt-fill [:whole :high])
        partial (receipt "2" :attempt-fill [:incomplete :medium ["job"]])
        unknown (receipt "3" :stop [:unknown []])
        xs [whole partial]
        ys [unknown (assoc whole :mark [:whole :low])]
        mixed (cost/carry-costs initial xs)
        final (cost/carry-costs mixed ys)]
    (is (= cost/kinds (mapv cost/cost-kind actions)))
    (is (nil? (cost/cost-kind :done)))
    (is (= [:attempt-fill :stop] (filterv cost/used-for-choice? cost/kinds)))
    (is (= [:high nil nil] (mapv cost/receipt-level [whole partial unknown])))
    (is (= (high :attempt-fill 1) (cost/update-costs initial (assoc whole :id "0"))))
    (is (= (assoc (cost/update-costs initial whole) :partial 1 :seen #{"1" "2"}) mixed))
    (is (= (assoc mixed :unknown 1 :seen #{"1" "2" "3"}) final))
    (is (= final (cost/carry-costs initial (into xs ys))))
    (is (= final (cost/update-costs final (assoc unknown :mark [:whole :low]))))
    (is (= final (cost/update-costs final (assoc partial :mark [:whole :low]))))
    (is (= mixed (cost/carry-costs initial [whole (assoc partial :mark [:incomplete :medium []])])))
    (is (= final (cost/carry-costs mixed [(assoc unknown :mark [:unknown ["one" "two"]])])))))

(deftest malformed-costs
  (let [initial (cost/initial-costs)
        valid (receipt "1" :stop [:whole :low])
        bad-receipt {:status :refused :reason :invalid-receipt}
        bad-table {:status :refused :reason :invalid-cost-table}]
    (is (nil? (cost/receipt-error valid)))
    (is (nil? (cost/table-error initial)))
    (let [counts (dissoc (:counts initial) :stop)
          bad (assoc ex/typed :current (readout counts))]
      (is (= {:status :refused :reason :invalid-cost-counts} (cost/cost-forecast counts :stop)))
      (is (= :invalid-cost-counts (:build-error (click/choose ex/view bad))))
      (is (= {:refusal [:attempt-trial :invalid-cost-counts]} (click/beats bad "initial"))))
    (doseq [bad [nil (assoc valid :id 3) (assoc valid :more true) (assoc valid :kind :done)
                 (assoc valid :mark [:whole :not-a-level]) (assoc valid :mark [:unknown [42]])
                 (assoc valid :mark [:whole :low []]) (assoc valid :mark [:incomplete :low])]]
      (is (= bad-receipt (cost/receipt-error bad) (cost/receipt-level bad)
             (cost/update-costs initial bad) (cost/carry-costs initial [valid bad]))))
    (doseq [bad [nil (assoc initial :seen ["a"]) (assoc initial :partial -1)
                 (assoc initial :unknown 1/2) (assoc initial :more true)
                 (update initial :counts dissoc :stop)
                 (assoc-in initial [:counts :stop :low] 0)
                 (assoc-in initial [:counts :stop :low] 1.0)
                 (assoc-in initial [:counts :fit-row :other] 1)]]
      (is (= bad-table (cost/table-error bad) (cost/update-costs bad valid)
             (cost/carry-costs bad []))))))

(defn- scores [saved]
  (let [result (click/choose ex/view saved)
        indexed (ex/by-action result)]
    (is (= :valid (get-in result [:certificate :run])))
    (mapv :g [(indexed ex/fill) (indexed :stop)])))

(defn- check-scores [saved expected]
  ;; V-LEAN-146 §7, calculated to six places. The full enclosures must
  ;; fit within the requested tolerance of the independent calculations.
  (doseq [[{:keys [lo hi]} value] (map vector (scores saved) expected)]
    (is (<= (- value 1e-6) (double lo) (double hi) (+ value 1e-6)))))

(deftest learned-scores
  ;; startingScore, startingChoice, startWin, liveHalf and singlePair.
  (let [seed (:counts (cost/initial-costs))
        one (:counts (high :attempt-fill 1))
        ten (:counts (high :attempt-fill 10))
        many (:counts (high :attempt-fill 1000))
        pair [ex/fill :stop]
        fixed (step/run-trial (click/direct 1/2))
        seeded (assoc ex/typed :current (readout seed))]
    (is (= (click/trial-on ex/typed pair) (click/trial-on seeded pair)))
    (is (= 1 (get-in (click/direct 1/2) [:A 1 0])))
    (is (= 81/84 (get-in (click/trial-on seeded pair) [:A 1 0])))
    (is (= (scores ex/typed) (scores seeded)))
    (is (false? (click/wins (readout seed) 1/10)))
    (is (= (click/wins nil 1/10) (click/wins (readout seed) 1/10)))
    (doseq [[old new] (map vector (:actions fixed) (scores seeded))]
      (is (ex/encloses? new (ex/starting-score (double (get-in old [:g :lo]))))))
    (doseq [counts [nil seed one ten many]]
      (is (true? (click/wins (readout counts) 1/2)))
      (is (= ex/fill (:selected (click/choose ex/view (assoc ex/typed :current (readout counts)))))))
    (doseq [[counts value] [[seed 2.105226] [one 2.166739] [ten 2.443548]]]
      (check-scores (assoc ex/typed :current (readout counts)) [value 2.819864]))
    (let [other (-> (get-in ex/typed [:mission :rows 0]) (assoc-in [:hole :id] "other"))
          tied (-> ex/typed (update-in [:mission :rows] conj other)
                   (assoc-in [:mission :want-of "other"] #{:other}))]
      (doseq [counts [nil seed]]
        (let [result (next-move/choose ex/view (assoc tied :current (readout counts)) 4)]
          (is (= [ex/fill [:attempt-fill "other"]] (get-in result [:hole :tied])))
          (is (= ex/fill (:selected result))))))))

(deftest learned-retry
  ;; V-LEAN-146 §7 and staleAnswer. Four expensive stops reverse
  ;; the decision for the same failed row. No price enters plan G.
  (let [current (:counts (high :stop 4))
        failed (click/apply ex/view ex/typed ex/fill ex/failing)
        learned (assoc failed :current (readout current))
        row (get-in learned [:mission :rows 0])
        other (-> row (assoc-in [:hole :id] "other") (assoc :needs ["initial"] :belief 1/2))
        waiting (-> failed (update-in [:mission :rows] conj other)
                    (assoc-in [:mission :want-of "other"] #{:other}))
        offered (assoc waiting :current (readout current))
        returned (click/append-return failed [["initial" [:not-better]]] true)
        last-index (dec (count (:trail returned)))
        restored (click/answer returned last-index "yes" "receipt" true)
        same (click/answer (assoc returned :current (readout current)) last-index "yes" "receipt" true)]
    (is (= 1/10 (:belief row)))
    (is (= 89/294 (let [stop (cost/cost-forecast current :stop)]
                     (+ (:high stop) (:over-budget stop)))))
    (is (= 135/196 (get-in (click/trial ex/view learned) [:A 1 0])))
    (is (false? (click/beats failed "initial")))
    (is (true? (click/beats learned "initial")))
    (check-scores learned [2.992401 3.013191])
    (is (= :stop (:selected (click/choose ex/view failed))))
    (is (= ex/fill (:selected (click/choose ex/view learned))))
    (is (= ex/fill (:selected (next-move/choose ex/view learned 4))))
    (is (= [] (click/assumed waiting other)))
    (is (= ["initial"] (click/assumed offered other)))
    (is (= #{} (plan/attempts ex/view failed)))
    (is (= #{"initial"} (plan/attempts ex/view learned)))
    (is (= {#{} 1} (plan/predict ex/view failed draft/handed #{})))
    (is (= {#{} 41/50 #{:unit} 9/50} (plan/predict ex/view learned draft/handed #{})))
    (is (= [["initial" [:not-better]]] (move/reasons failed) (click/answer-target failed 0)))
    (is (= [["initial" []]] (move/reasons learned)))
    (is (= [] (click/answer-target learned 0)))
    (is (= 1/2 (click/prior restored ex/fill)))
    (is (= 1/10 (click/prior same ex/fill)))))

(deftest split-uses-current
  ;; SituatedSplitRow.fillChance. The pass at 1/82 gives 1/10.
  (let [current (:counts (high :stop 4))
        p (draft/proposal 1/82 1/2)
        part (first (:parts p))
        plain (proposal/forecast draft/view draft/start-save p)
        learned (proposal/forecast draft/view (assoc draft/start-save :current (readout current)) p)
        ledger (assoc-in parts/initial [:saved :current] (readout current))
        saved (:saved (split/split-row ledger parts/plan))]
    (is (= 1/10 (proposal/part-posterior part)))
    (is (= 0 (proposal/fill-chance part nil)))
    (is (= 9/50 (proposal/fill-chance part (readout current))))
    (is (= 0 (get plain #{true} 0) (get plain #{true false} 0)))
    (is (= (* (proposal/approval p) 9/50)
           (+ (get learned #{true} 0) (get learned #{true false} 0))))
    (is (= (readout current) (:current saved)))
    (is (= (:saved parts/initial) (get-in saved [:splits 0 :original])))))
