(ns futon2.aif.wm.selection-feasibility-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.mission-classes :as lump]
            [futon2.aif.wm.mission-expanded-record :as expanded]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-survivors :as survivors]
            [futon2.aif.wm.mission-record :as record]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.mission-run-record-test :as fixtures]
            [futon2.aif.wm.saved-store :as disk]
            [futon2.aif.wm.selection-feasibility :as f]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as w]))

(def pass :passing-witness)
(def fail :recorded-mismatch)
(def passed (peek (:trail w/filled)))
(def failed (-> passed (assoc-in [2 :value] fail) (assoc 4 1/10)))
(def report [:not-done (assoc (second w/worker-report) :prior 1/2 :posterior 1/10 :text-hash "hash")])
(def after-result [:returned w/reason true])
(def no-result [:returned [["initial" [:operator]]] false])

(deftest exact-belief
  ;; SelectionFeasibility.prior, channel, initial, mismatch, twice, order,
  ;; direction and SelectionFeasibilityClicks.values.
  (is (= {:nothing 1/3 :part 1/3 :all 1/3} f/prior))
  (is (= {pass 1/10 fail 9/10} (:nothing f/channel)))
  (is (= {pass 9/10 fail 1/10} (:part f/channel) (:all f/channel)))
  (doseq [[values expected] [[[] 2/3] [[fail] 2/11] [[fail fail] 2/83]
                             [[pass] 18/19] [[pass fail] 2/3]]]
    (is (= expected (f/chance (f/belief values)))))
  (is (= (f/belief [fail pass pass]) (f/belief [pass fail pass]))))

(deftest first-result-only
  ;; SelectionFeasibility.observation, scan, repeatScan, returned and silent.
  (let [other-report (assoc-in report [1 :row] "other")
        other-fill (assoc-in passed [2 :hole-id] "other")
        trail [failed failed passed report report other-report other-fill
               after-result no-result no-result [:rejected :attempt-fill :invalid-fill passed]]
        result (f/from-save {:trail trail})]
    (is (= [fail fail fail pass fail fail] (mapv :value (:readings result))))
    (is (= [:fill :not-done :not-done :fill :return-without-attempt :return-without-attempt]
           (mapv :kind (:readings result))))
    (is (= 18/19 (:chance (f/from-save {:trail [passed failed after-result]}))))
    (is (= 2/11 (:chance (f/from-save {:trail [failed passed after-result]}))))
    (is (= 2/3 (:chance (f/from-save {:trail [[:fitted] [:typing] [:rejected] after-result]}))))
    (is (= 2/83 (:chance (f/from-save {:trail [no-result no-result]}))))
    (is (= {:chance 2/3 :readings []} (f/from-save nil)))))

(deftest first-key-and-distinct-reports
  ;; SelectionFeasibility.observation and scan. The fill keeps the first
  ;; value. A different worker or receipt is a different attempt.
  (let [trail [failed passed report (assoc-in report [1 :worker] "peer")
               (assoc-in report [1 :receipt] "second receipt") report]
        result (f/from-save {:trail trail})]
    (is (= [[:fill "initial" "commit"]
            [:report "initial" "worker" "worker receipt"]
            [:report "initial" "peer" "worker receipt"]
            [:report "initial" "worker" "second receipt"]]
           (mapv :key (:readings result))))
    (is (= [fail fail fail fail] (mapv :value (:readings result))))))

(deftest malformed-trail
  ;; EntryOn.fill and notDone require carriers. The disk refuses this
  ;; observation, and the reader refuses it on its own as well.
  (let [bad [:fill "s" {} 1/2 1/10 []]
        saved (assoc w/fresh :trail [passed bad])
        refusal (disk/encode "a" saved [])]
    (is (= {:mission-id "a" :refusal :fill-observation :entry 1} refusal))
    (is (= {:refusal [:malformed-fill "a" 1]} (whole/feed {"a" saved} w/raw)))
    (doseq [[entry reason] [[[:fill "s"] :malformed-fill]
                            [(assoc-in passed [2 :value] nil) :malformed-fill]
                            [[:not-done {}] :malformed-not-done]
                            [(update report 1 dissoc :worker) :malformed-not-done]
                            [(update report 1 dissoc :receipt) :malformed-not-done]
                            [(update report 1 dissoc :prior) :malformed-not-done]
                            [(update report 1 dissoc :text-hash) :malformed-not-done]
                            [(assoc-in report [1 :text-hash] nil) :malformed-not-done]
                            [nil :malformed-trail-entry] [42 :malformed-trail-entry]
                            ['(:fill) :malformed-trail-entry] [[] :malformed-trail-entry]
                            [[1 {}] :malformed-trail-entry]]]
      (let [input (assoc w/input :saved {"a" (assoc w/fresh :trail [passed entry])})
            decision (whole/decide input)]
        (is (= :outside-lean (:kind decision)))
        (is (= [reason "a" 1] (get-in decision [:run :refusal])))
        (is (= decision (w/round-trip decision)))))
    (let [rejected [:rejected [:attempt-fill "initial"] :invalid-fill bad]]
      (is (= {:chance 2/3 :readings []} (f/from-save {:trail [rejected]}))))))

(deftest unflagged-return
  ;; EntryOn.returned requires heldResult. The old two-field form is outside Lean.
  (doseq [entry [w/returned [:returned w/reason nil] [:returned w/reason 1]]]
    (let [input (assoc w/input :saved {"a" (assoc w/fresh :trail [failed entry])})
          raw (:raw (whole/ready input))
          decision (whole/decide input)]
      (is (= [:missing-held-result "a" 1] (:refusal raw)))
      (is (= :reader (:stage (run/run raw))))
      (is (= :outside-lean (:kind decision)))
      (is (= decision (w/round-trip decision))))))

(deftest score-table
  ;; SelectionLumped.termsOf, assess, SelectionFeasibility.failedAny,
  ;; preference and stop. The table is rounded to six places in V-LEAN-107 §6.
  (is (= [110/223 70/223 10/223 3/223 30/223] f/preference))
  (let [stop (:interval (record/stop-score f/preference))]
    (is (w/encloses? stop (Math/log (/ 223.0 30))))
    (doseq [[ending q scores] [[:focused 3/5 [1.211564 2.981562 0.711157]]
                               [:focused 5/7 [1.078695 2.945325 0.522344]]
                               [:not-yet-evaluated 3/5 [1.731277 3.123302 1.449697]]
                               [:not-yet-evaluated 5/7 [1.697402 3.114063 1.401558]]]
            [chance expected] (map vector [2/3 2/11 18/19] scores)]
      (let [g (:g (lump/evaluate f/preference [q ending true 1] chance))]
        (is (< (Math/abs (- (double (:lo g)) expected)) 0.0000005))
        (is (= (= chance 2/11) (> (:lo g) (:hi stop))))))
    (is (= [0 0 0 1/3 2/3] (lump/forecast 2/3 3/5 :focused false)))
    (is (= [0 0 2/3 1/3 0] (lump/forecast 2/3 3/5 :unrelated true)))))

(deftest weight-comparisons
  ;; SelectionFeasibility.forecast and SelectionLumped.evaluate.
  ;; Bracket each rounded crossing with exact weights and disjoint scores.
  (let [result (run/run (whole/feed {} w/raw))
        wording (get-in result [:outside-lean-record :provisional :feasibility :weight-range])
        delta 1/1000000]
    (is (= (str "At q=3/5 and one firing, the nowhere weights for focused, related and unrecorded are as follows. "
                "Certainty beats 80% below 0.676879 / 0.516100 / 0.310419. "
                "Stop beats 10% at or below 1.414902 / 1.458185 / 1.542924.")
           wording))
    (doseq [[ending certain-tie stop-tie] [[:focused 676879/1000000 1414902/1000000]
                                           [:related 516100/1000000 1458185/1000000]
                                           [:not-yet-evaluated 310419/1000000 1542924/1000000]]
            [tie chance reference] [[certain-tie 4/5 1] [stop-tie 1/10 :stop]]
            side [-1 1]]
      (let [weight (+ tie (* side delta))
            preference (mapv #(/ % (+ 22 weight)) [11 7 1 weight 3])
            score #(:g (lump/evaluate preference [3/5 ending true 1] %))
            other (if (= :stop reference) (:interval (record/stop-score preference)) (score reference))
            pick (score chance)]
        (is (if (neg? side) (< (:hi other) (:lo pick)) (< (:hi pick) (:lo other)))
            (str ending " weight " weight " against " reference))))))

(deftest certain
  ;; SelectionRunRecord.certainNumbered, sameChoice and SelectionForecast.certain.
  (doseq [raw [fixtures/one fixtures/two w/raw w/raw-peer w/three w/only-b]]
    (let [old (run/run raw)
          certain (run/run (assoc raw :feasible (constantly 1)))
          shifted (run/run (assoc raw :feasible (constantly 1) :preference f/preference))]
      (is (= old certain))
      (is (= (run/selected old) (run/selected shifted)))
      (is (:valid? (run/check raw certain))))))

(def pair
  (assoc w/raw-peer :relation (constantly [:other 0]) :budget 92 :draw 0))

(deftest id-and-classes
  ;; SelectionRunRecord.chanceById, recordedChance, SelectionLumped.classOf.
  (let [raw (assoc pair :feasible {"a" 2/11 "f" 2/3 1 1 2 1} :preference f/preference)
        result (run/run raw)
        rec (:record result)
        alts (:alternatives rec)
        classes (get-in rec [:outside-lean-record :classes])
        same (run/run (assoc raw :feasible {"a" 2/3 "f" 2/3}))]
    (is (= [2/11 2/3] (mapv :chance alts)))
    (is (= [:not-yet-evaluated :not-yet-evaluated] (mapv (comp second :key) alts)))
    (is (= [1 1] (mapv :size classes)))
    (is (= [2] (mapv :size (get-in same [:record :outside-lean-record :classes]))))
    (is (= 2 (run/selected result)))
    (is (= result (run/run (update raw :roster reverse))))
    (is (= 1 ((run/numbered-chance raw (:account rec)) 99)))
    (let [account (:account rec)
          inputs (run/decoded-inputs raw account (:contributors result))
          m (menu/build (menu/intake account) (:budget raw))
          plain (survivors/score-pairs m inputs (:budget raw))]
      (is (= [2/11 2/3] (mapv :chance (:rows plain))))
      (is (= (mapv :g alts) (mapv :g (:rows plain)) (mapv expanded/recompute alts)))
      ;; SelectionExplanation.line uses the original policy's first pick,
      ;; before SelectionSurvivors.expand makes one policy for each tie.
      (is (= [(:g (first alts))] (mapv :g (get-in (record/live-run inputs) [:record :rows])))))
    (is (:valid? (run/check raw result)))))

(deftest mixed-chances
  ;; SelectionLumped.classOf and WholeClickUnnamed.habit. A shared
  ;; label still yields distinct classes before applying named priority.
  (let [raw (-> w/raw
                (assoc-in [:roster 2 :facts] [:ready 0 0])
                (assoc :feasible {"a" 18/19 "b" 2/3} :preference f/preference))
        result (run/run raw)
        rec (:record result)
        classes (get-in rec [:outside-lean-record :classes])]
    (is (= [[:single "x"] :none] (mapv :link (:alternatives rec))))
    (is (apply = (map :label classes)))
    (is (= [[[3/5 :focused true 1] 18/19] [[3/5 :focused true 1] 2/3]]
           (mapv :key classes)))
    (is (= [[0] [1]] (mapv :members classes)))
    (is (= [1 0] (mapv :value (get-in rec [:outside-lean-record :trial :step 0 :E]))))
    (is (= 1 (run/selected result)))
    (is (:valid? (run/check raw result)))))

(deftest feed-and-check
  ;; WholeClickDelivered.feedOn, ownChance, sameReading, numberedReading.
  ;; SelectionExpandedExplanation.Alternative.recompute and recorded.
  (let [supplied (assoc pair :feasible {"a" 1/2 "f" 1/2} :preference [1 0 0 0 0])
        empty-feed (whole/feed {} supplied)
        saved (assoc w/typed :trail [failed report after-result no-result])
        raw (whole/feed {"a" saved} supplied)
        result (run/run raw)
        path [:outside-lean-record :feasibility]]
    (is (= f/preference (:preference empty-feed) (:preference raw)))
    (is (= [2/3 2/3 2/3] (mapv (:feasible empty-feed) ["a" "f" "absent"])))
    (is (= [2/731 2/3] (mapv (:feasible raw) ["a" "f"])))
    (is (= [{:id "a" :chance 2/731 :readings (:readings (f/from-save saved))}
            {:id "f" :chance 2/3 :readings []}] (get-in result path)))
    (is (= result (run/run (whole/feed {"a" saved} raw))))
    (is (= f/prior (get-in result [:outside-lean-record :provisional :feasibility :prior])))
    (is (= 3/10 (get-in result [:outside-lean-record :provisional :feasibility :nowhere-weight])))
    (is (:valid? (run/check raw result)))
    (doseq [[field value] [[[:record :alternatives 0 :chance] 2/3]
                           [[:record :alternatives 0 :preference] (:preference pair)]
                           [[:record :alternatives 0 :key] [3/5 :focused true 1]]
                           [[:record :alternatives 0 :g] {:lo 0 :hi 0}]
                           [(into path [0 :readings 0 :value]) pass]
                           [(into path [0 :chance]) 1]
                           [[:outside-lean-record :provisional :preference :value] (:preference pair)]]]
      (is (false? (:valid? (run/check raw (assoc-in result field value)))) (str field)))
    (is (false? (:valid? (run/check empty-feed result))))))

(deftest next-choice
  ;; SelectionFeasibilityClicks.first, failedFirst, afterFailure, afterOperator.
  ;; The second click takes the actual store written by the first one.
  (let [operator (assoc-in w/fresh [:mission :rows 0 :hole :resolver] {:kind :operator})
        input (assoc w/input :raw pair)]
    (doseq [[i reply kind q score] [[input w/misses :fill 5/7 3.114063]
                                  [input (fn [s v action]
                                           (if (= :attempt-fill (first action))
                                             w/worker-report (w/replies s v action)))
                                   :not-done 5/7 3.114063]
                                  [(assoc input :saved {"a" operator}) w/replies
                                   :return-without-attempt 3/5 3.123302]]]
      (let [one (whole/click i reply)
            next-input (assoc input :saved (:store one))
            two (whole/click next-input (constantly :nothing) 1)
            result (get-in two [:record :run])
            [initial peer] (get-in result [:record :alternatives])
            readings (get-in result [:outside-lean-record :feasibility])]
        (is (= "a" (get-in one [:record :id])))
        (is (= :returned (first (get-in one [:record :trace :ending]))))
        (is (= (not= kind :return-without-attempt) (peek (peek (get-in one [:store "a" :trail])))))
        (is (= "f" (get-in two [:record :id])))
        (is (= [2/11 2/3] (mapv :chance [initial peer])))
        (is (= ["a" "f"] (mapv :id readings)))
        (is (= [[kind :recorded-mismatch]]
               (mapv (juxt :kind :value) (:readings (first readings)))))
        (is (= [] (:readings (second readings))))
        (is (= q (second (:reading initial))))
        (is (< (Math/abs (- (double (get-in initial [:g :lo])) score)) 0.0000005))
        (is (:valid? (whole/check i one)))
        (is (:valid? (whole/check next-input 1 two)))
        (let [omitted (update next-input :saved dissoc "a")]
          (is (false? (:valid? (whole/check omitted 1 two))))
          (is (false? (:valid? (run/check (:raw (whole/ready omitted)) result)))))
        (is (:valid? (run/check (:raw (whole/ready next-input)) result)))))))

(deftest failed-alone
  ;; SelectionFeasibilityClicks.afterFailure and SelectionFeasibility.failedAny.
  (let [raw (assoc w/raw :roster [w/a] :budget 39
                   :pub (assoc (:pub w/raw) :candidates ["a"] :sources [["a" w/pin]]))]
    (doseq [entry [failed report]]
      (let [saved (update w/typed :trail conj entry after-result)
            decision (whole/decide (assoc w/input :raw raw :saved {"a" saved}))]
        (is (= :no-mission (:kind decision)))
        (is (= :stop-epoch (get-in decision [:run :record :outcome :outcome])))
        (is (= 2/11 (get-in decision [:run :record :alternatives 0 :chance])))
        (is (w/encloses? (get-in decision [:run :record :alternatives 0 :g]) 2.9453247641661147))))))

(deftest operator-left
  ;; SelectionFeasibilityClicks.values, histories and again. The first
  ;; completed fact leaves an operator row open. No typing was recorded.
  (let [raw (assoc w/raw :roster [w/a] :budget 39
                   :pub (assoc (:pub w/raw) :candidates ["a"] :sources [["a" w/pin]]))
        other (-> (get-in w/fresh [:mission :rows 0])
                  (assoc-in [:hole :id] "other")
                  (assoc-in [:hole :resolver] {:kind :operator}))
        state (-> w/filled
                  (update-in [:mission :rows] conj other)
                  (assoc-in [:mission :want-of "other"] #{"other"})
                  (assoc :trail []))
        returned [:returned [["other" [:operator]]] false]]
    (doseq [[entries chance chosen] [[[] 2/3 1] [[passed] 18/19 1]
                                     [[passed returned] 2/3 1]
                                     [[passed returned returned] 2/11 nil]]]
      (let [fed (whole/feed {"a" (assoc state :trail entries)} raw)
            result (run/run fed)]
        (is (= chance (get-in result [:record :alternatives 0 :chance])))
        (is (< (Math/abs (- (double (get-in result [:record :alternatives 0 :g :lo]))
                            ({2/3 1.211564 18/19 0.711157 2/11 2.981562} chance))) 0.0000005))
        (is (= chosen (run/selected result)))
        (is (= (if chosen :chosen :stop-epoch) (get-in result [:record :outcome :outcome])))
        (is (:valid? (run/check fed result)))))))
