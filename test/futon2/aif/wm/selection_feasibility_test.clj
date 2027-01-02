(ns futon2.aif.wm.selection-feasibility-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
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

(defn channel-row [state]
  {pass (f/likelihood state pass) fail (f/likelihood state fail)})

(deftest preference-from-weights
  (let [weights [11 7 1 f/nowhere 3]
        total (reduce + weights)]
    (is (= (mapv #(/ % total) weights) f/preference))))

(deftest exact-belief
  ;; SelectionFeasibility.prior, channel, initial, mismatch, twice, order,
  ;; direction and SelectionFeasibilityClicks.values.
  (is (= {:nothing 1/3 :part 1/3 :all 1/3} f/prior))
  (is (= {pass 1/10 fail 9/10} (channel-row :nothing)))
  (is (= {pass 9/10 fail 1/10} (channel-row :part) (channel-row :all)))
  (doseq [[values expected] [[[] 2/3] [[fail] 2/11] [[fail fail] 2/83]
                             [[pass] 18/19] [[pass fail] 2/3]]]
    (is (= expected (f/chance (f/belief values)))))
  (is (= (f/belief [fail pass pass]) (f/belief [pass fail pass]))))

(deftest unusable-note-still-counts-the-failed-fill
  ;; SelectionFeasibility.Clicks.DiagnosisExamples.unusableNote and
  ;; LifecycleClick.typingOnFault.
  (let [row "initial"
        action [:attempt-fill row]
        view ((:view w/input) "a")
        [_ statement observation assumptions] (w/misses w/typed view action)
        diagnosis {:fault :statement :judge (:judge observation)
                   :receipt "" :words "The statement is wrong."}]
    (is (= 1/2 (lifecycle/prior w/typed action)))
    (is (= 9/10 (lifecycle/typing-belief w/typed row)))
    (doseq [[label note omitted typing-after]
            [["unusable note" diagnosis [diagnosis :missing-receipt] nil]
             ["usable note" (assoc diagnosis :receipt "note") nil 1/2]]]
      (testing label
        (let [review {:diagnosis note :rebuttal nil}
              attempted (lifecycle/apply view w/typed action
                                         [:fill statement observation assumptions review])
              saved (if omitted (lifecycle/append-return attempted w/reason true) attempted)
              decoded (:saved (disk/decode "a.edn" (disk/encode "a" saved [])))
              audit {:first observation :review {:diagnosis (when-not omitted note) :rebuttal nil}
                     :text-hash "hash" :typing-after typing-after}
              expected-audit (if omitted (assoc audit :omitted omitted) audit)
              feasibility (f/from-save decoded)]
          (is (= saved decoded))
          (is (= [:fill statement observation 1/2 1/10 assumptions expected-audit]
                 (get-in decoded [:trail 2])))
          (is (= 1/10 (lifecycle/prior decoded action)))
          (is (= (or typing-after 9/10) (lifecycle/typing-belief decoded row)))
          (is (= [fail] (mapv :value (:readings feasibility))))
          (is (= 2/11 (:chance feasibility)))
          (is (lifecycle/seen-fill? decoded row statement (:artifact-revision observation))))))))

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
               (assoc-in report [1 :receipt] "second receipt")
               (assoc-in report [1 :statement] "a restated report")]
        result (f/from-save {:trail trail})]
    (is (= [[:fill "initial" (second failed) "commit"]
            [:report "initial" "worker" "worker receipt"]
            [:report "initial" "peer" "worker receipt"]
            [:report "initial" "worker" "second receipt"]]
           (mapv :key (:readings result))))
    (is (= [fail fail fail fail] (mapv :value (:readings result))))))

(deftest retyped-statement-counts-at-the-same-revision
  ;; WholeClick.Retype.reading and SelectionFeasibility.Attempt.fill.
  (let [old (assoc failed 1 "Show the fact")
        new (assoc passed 1 "Show the fact!")
        revision (get-in old [2 :artifact-revision])
        first-key [:fill "initial" (second old) revision]
        second-key [:fill "initial" (second new) revision]
        first-read (f/from-save {:trail [old]})
        both (f/from-save {:trail [old new]})]
    (is (= revision (get-in new [2 :artifact-revision])))
    (is (= 2/11 (:chance first-read)))
    (is (= 2/3 (:chance both)))
    (is (= [fail pass] (mapv :value (:readings both))))
    (is (= [first-key second-key] (mapv :key (:readings both))))
    (is (= first-read (f/from-save {:trail [old (assoc new 1 (second old))]})))
    (is (= [second-key] (mapv :key (:readings (f/scan [first-key] [old new])))))
    (is (thrown? AssertionError (f/scan [[:fill "initial" revision]] [old new])))))

(deftest malformed-trail
  ;; EntryOn.fill and notDone require carriers. The disk refuses this
  ;; observation, and the reader refuses it on its own as well.
  (let [bad [:fill "s" {} 1/2 1/10 [] nil]
        saved (assoc w/fresh :trail [passed bad])
        refusal (disk/encode "a" saved [])]
    (is (= {:mission-id "a" :refusal :fill-observation :entry 1} refusal))
    (is (= {:refusal [:malformed-fill "a" 1]} (whole/feed {"a" saved} w/raw)))
    (doseq [[entry reason] [[[:fill "s"] :malformed-fill]
                            [(assoc passed 1 nil) :malformed-fill]
                            [(assoc passed 1 4) :malformed-fill]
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

(deftest operator-answers-filter-only-earlier-failures
  ;; resetScan, resetReadings, answeredReadings, unchangedReadings, duplicate.
  ;; Clicks.Answer.answerOnce, failedTwice, twoOnRecord, operatorAnswer,
  ;; Checkpoint.cutOff and Checkpoint.missingPattern.
  (let [yes [:operator-answer 0 "Ready" "receipt" true ["initial"]]
        no [:operator-answer 0 "Still blocked" "receipt" false []]
        later (assoc-in failed [2 :artifact-revision] "second")
        other-pass (assoc-in passed [2 :artifact-revision] "pass")]
    (doseq [[trail values chance]
            [[[failed] [fail] 2/11]
             [[failed yes] [] 2/3]
             [[failed yes later] [fail] 2/11]
             [[failed later] [fail fail] 2/83]
             [[failed later (assoc yes 1 1)] [] 2/3]
             [[other-pass failed (assoc yes 1 1)] [pass] 18/19]
             [[failed no] [fail] 2/11]
             [[no-result (assoc yes 5 [])] [] 2/3]
             [[failed yes failed] [] 2/3]
             [[failed yes passed] [] 2/3]
             [[report yes report] [] 2/3]
             [[failed yes later (assoc yes 1 2)] [] 2/3]
             [[no-result no (assoc yes 5 [])] [] 2/3]
             [[failed [:fitted] (assoc yes 1 1)] [] 2/3]
             [[failed [:rejected :attempt-fill :invalid-fill yes]] [fail] 2/11]
             [[[:length-reached 4 true true [] false]] [] 2/3]]]
      (let [saved {:trail trail}]
        (is (= values (mapv :value (:readings (f/readings saved)))) (pr-str trail))
        (is (= chance (:chance (f/from-save saved))) (pr-str trail))))
    (is (= [1 3] (mapv :set-aside-by (:set-aside (f/readings {:trail [failed yes later (assoc yes 1 2)]})))))))

(deftest malformed-operator-answer
  ;; EntryOn.operatorAnswer. Check the same boundary as the disk codec.
  (let [entry [:operator-answer 0 "Ready" "receipt" true ["initial"]]]
    (doseq [bad [(assoc entry 4 false) (assoc entry 1 1) (assoc entry 1 -1)
                 (assoc entry 1 1/2) (assoc entry 2 nil) (assoc entry 3 " ")
                 (assoc entry 3 1) (assoc entry 4 nil) (assoc entry 4 :yes)
                 (assoc entry 5 ["A" "A"]) (assoc entry 5 [" "]) (assoc entry 5 [nil])
                 (assoc entry 5 '("A")) (pop entry) (conj entry :extra) (apply list entry)]]
      (let [saved (assoc w/fresh :trail [failed bad])]
        (is (= {:mission-id "a" :entry 1 :refusal :operator-answer}
               (disk/encode "a" saved [])))
        (is (= {:refusal [:malformed-operator-answer "a" 1]} (whole/feed {"a" saved} pair)))))
    (is (= {:refusal [:malformed-operator-answer "f" 0]}
           (whole/feed {"f" (assoc w/fresh :trail [entry])} pair)))))

(deftest operator-answer-carrier-agrees-with-the-store
  ;; LifecycleClick.EntryOn.operatorAnswer. Check the two predicates directly,
  ;; including legal empty words and a "no" with an empty restoration list.
  (let [yes [:operator-answer 0 "" "receipt" true ["initial"]]
        no [:operator-answer 0 "Blocked" "receipt" false []]]
    (doseq [index [0 1 2]
            entry [yes no (assoc yes 5 []) (assoc yes 1 1) (assoc yes 1 -1)
                   (assoc yes 2 nil) (assoc yes 3 "\t") (assoc yes 4 nil)
                   (assoc yes 5 ["a" "a"]) (assoc yes 5 [" "]) (assoc yes 5 [nil])
                   (assoc no 5 ["a"]) (pop yes) (conj yes :extra) (apply list yes)]]
      (is (= (#'disk/operator-answer? index entry)
             (#'f/operator-answer? index entry))))))

(deftest length-endings
  ;; SelectionFeasibility.lengthScan, lengthReading, resetReadings,
  ;; LifecycleClick.oneLengthGrace, Clicks.Endpoint.dropped, OpenRow.outcome,
  ;; Answer.LastMove.afterLength and Checkpoint.cutOff.
  (let [bare [:length-reached 4 false false [] false]
        left [[:written "r" "hash" ["id" "v"]]
              [:fitted "r" "hash" ["id" "v"]]
              [:draft "r" "hash" "part"]]
        first-end (assoc bare 4 left)
        second-end (assoc first-end 5 true)
        yes [:operator-answer 0 "Ready" "receipt" true []]]
    (doseq [[trail values chance]
            [[[bare] [fail] 2/11]
             [[(assoc bare 1 0)] [fail] 2/11]
             [[(assoc bare 2 true)] [] 2/3]
             [[(assoc bare 3 true)] [] 2/3]
             [[first-end] [] 2/3]
             [[first-end second-end] [fail] 2/11]
             [[bare (assoc bare 5 true)] [fail fail] 2/83]
             [[bare yes] [] 2/3]
             [[failed (assoc bare 3 true)] [fail] 2/11]
             [[passed (assoc bare 3 true)] [pass] 18/19]
             [[(assoc first-end 4 [(first left) (first left)])] [] 2/3]
             [[bare yes (assoc bare 1 2)] [fail] 2/11]]]
      (let [saved {:trail trail}]
        (is (= values (mapv :value (:readings (f/readings saved)))) (pr-str trail))
        (is (= chance (:chance (f/from-save saved))) (pr-str trail))))
    (is (= [{:kind :length-reached :value fail :set-aside-by 1}]
           (:set-aside (f/readings {:trail [bare yes]}))))
    (doseq [work left]
      (is (= 2/3 (:chance (f/from-save {:trail [(assoc bare 4 [work])]})))))))

(deftest skim-readings
  ;; LifecycleClick.SkimNote.observed, SelectionSkim.observe,
  ;; SelectionFeasibility.scanSkim, skimReadings, skimReset and
  ;; Clicks.Answer.recoveredStore and recoveredNext.
  (let [yes [:skim {:refusal nil :reply {:answer :yes :disagreed nil}}]
        no (assoc-in yes [1 :reply :answer] :no)
        unknown (assoc-in yes [1 :reply :answer] :cannot-tell)
        refused (assoc-in yes [1 :refusal] :already-read)
        answer [:operator-answer 0 "Ready" "receipt" true []]]
    (doseq [[trail values chance]
            [[[yes] [pass] 18/19]
             [[no] [fail] 2/11]
             [[unknown] [] 2/3]
             [[refused] [] 2/3]
             [[failed yes] [fail pass] 2/3]
             [[no answer] [] 2/3]
             [[failed yes (assoc-in failed [2 :artifact-revision] "second")] [fail pass fail] 2/11]
             [[failed yes failed] [fail pass] 2/3]
             [[yes yes] [pass pass] 162/163]
             [[yes no (assoc answer 1 1)] [pass] 18/19]]]
      (let [saved {:trail trail}]
        (is (= values (mapv :value (:readings (f/readings saved)))) (pr-str trail))
        (is (= chance (:chance (f/from-save saved))) (pr-str trail))))
    (doseq [reason [:wrong-hash :outside-text :not-independent :missing-receipt
                    :already-read :missing-explanation]
            entry [yes no unknown]]
      (is (nil? (f/observation (assoc-in entry [1 :refusal] reason)))))
    (is (= (f/observation unknown)
           (f/observation (assoc-in unknown [1 :reply :disagreed]
                                    {:answer :yes :judge-words "I disagree"}))))
    (is (= [{:kind :skim :value fail :set-aside-by 1}]
           (:set-aside (f/readings {:trail [no answer]}))))))

(deftest malformed-endings-and-skims
  ;; LifecycleClick.EntryOn.lengthReached, LengthWork, SkimNote.observed,
  ;; SkimRefusal and SkimReply. The frame checks the rest of the skim.
  (let [end [:length-reached 4 false false [] false]
        skim [:skim {:refusal nil :reply {:answer :yes}}]]
    (doseq [[reason entries]
            [[:malformed-length-reached
              [[:length-reached 4] (pop end) (conj end :extra)
               (assoc end 1 -1) (assoc end 1 1/2) (assoc end 2 nil)
               (assoc end 3 0) (assoc end 4 nil) (assoc end 4 '())
               (assoc end 4 [[:fitted "r" "hash" ["id"]]])
               (assoc end 4 [[:written "r" "hash" ["id" 1]]])
               (assoc end 4 [[:draft "r" "hash" ["name"]]])
               (assoc end 4 [[:other "r" "hash" "name"]]) (assoc end 5 :no)]]
             [:malformed-skim
              [[:skim] (conj skim :extra) [:skim nil] (update skim 1 dissoc :refusal)
               (assoc-in skim [1 :refusal] :unknown) (assoc-in skim [1 :reply] nil)
               (assoc-in skim [1 :reply :answer] :maybe) (update-in skim [1 :reply] dissoc :answer)]]]
            bad entries]
      (let [saved (assoc w/fresh :trail [passed bad])]
        (is (= {:refusal [reason 1]} (f/from-save saved)))
        (is (= {:refusal [reason "a" 1]} (whole/feed {"a" saved} pair)))))))

(deftest answer-and-peer
  ;; Clicks.Answer.answerOnce and answeredReadings, with feedOn and ownChance.
  ;; Keep the peer fresh. The accepted typing makes a the stronger pick
  ;; once its failed attempt is set aside.
  (let [action [:attempt-fill "initial"]
        attempted (lifecycle/apply ((:view w/input) "a") w/typed action (w/misses nil nil action))
        saved (lifecycle/append-return attempted w/reason true)
        index (dec (count (:trail saved)))
        yes (lifecycle/answer saved index "Ready" "receipt" true)
        before (whole/feed {"a" saved} pair)
        after (whole/feed {"a" yes} pair)
        first-run (run/run before)
        second-run (run/run after)
        path [:outside-lean-record :feasibility]]
    (is (= [:operator-answer index "Ready" "receipt" true ["initial"]] (peek (:trail yes))))
    (is (= [2 1] (mapv run/selected [first-run second-run])))
    (is (= [2/11 2/3] (mapv :chance (get-in first-run path))))
    (is (= [2/3 2/3] (mapv :chance (get-in second-run path))))
    (is (= [] (get-in second-run (into path [0 :readings]))))
    (is (= [(assoc (f/observation failed) :set-aside-by (inc index))]
           (get-in second-run (into path [0 :set-aside]))))
    (is (= (second (get-in first-run path)) (second (get-in second-run path))))
    (is (:valid? (run/check after (w/round-trip second-run))))
    (is (false? (:valid? (run/check before second-run))))
    (is (false? (:valid? (run/check after (assoc-in second-run (into path [0 :set-aside 0 :set-aside-by]) 0)))))))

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
        result (run/run raw :wide)
        rec (:record result)
        classes (get-in rec [:outside-lean-record :classes])]
    (is (= [[:single "x"] :none] (mapv :link (:alternatives rec))))
    (is (apply = (map :label classes)))
    (is (= [[[3/5 :focused true 1] 18/19] [[3/5 :focused true 1] 2/3]]
           (mapv :key classes)))
    (is (= [[0] [1]] (mapv :members classes)))
    (is (= [1 0] (mapv :value (get-in rec [:outside-lean-record :trial :step 0 :E]))))
    (is (= 1 (run/selected result)))
    (is (:valid? (run/check raw result :wide)))))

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
                                           (case (first action)
                                             :attempt-fill w/worker-report
                                             :ask-split [:no-answer {:who "drafter" :words "No division"}]
                                             (w/replies s v action)))
                                   :not-done 5/7 3.114063]
                                  [(assoc input :saved {"a" operator}) w/replies
                                   :return-without-attempt 3/5 3.123302]]]
      ;; The report opens a fourth move. Allow the subsequent return.
      (let [n (if (= kind :not-done) 5 4)
            one (whole/click i reply n)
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
        (is (:valid? (whole/check i n one)))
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

(deftest counts-new-fill-and-refuses-old-form
  (is (= 18/19 (:chance (f/from-save {:trail [passed]}))))
  (doseq [level [:low nil]]
    (is (= {:refusal :malformed-fill}
           (f/observation (assoc-in passed [2 :cost] level))))
    (is (= {:refusal [:malformed-fill 0]}
           (f/from-save {:trail [(assoc-in passed [2 :cost] level)]})))))
