(ns futon2.aif.wm.start-table-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as fixture]
            [futon2.aif.wm.lifecycle-part-refuted :as refuted]
            [futon2.aif.wm.lifecycle-retype :as retype]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-test :as division]
            [futon2.aif.wm.plan-typing-choice :as plan]
            [futon2.aif.wm.start-table :as start]))

(def settings {:strength 10 :initial 1/2 :floor 1/6})
(def seed {:yes 5 :no 5})
(def floor-counts {:yes 1 :no 9})
(def initial {:counts seed :seen [] :used #{} :omitted 0})
(def miss :recorded-mismatch)
(def pass :passing-witness)

(defn receipt [mission row id verdict]
  {:key [mission row] :mark {:id id :kind :attempt-fill :mark [:whole :high]} :verdict verdict})

(def first-miss (receipt "m" "initial" "receipt-1" miss))
(def second-pass (receipt "n" "initial" "receipt-2" pass))

(deftest initial-value
  ;; initialValue, Counts.vector, and initial.
  (is (= seed (start/seed settings)))
  (is (= 10 (start/total seed)))
  (is (= 1/2 (start/raw seed) (start/start settings seed)))
  (is (= [1 9] (start/count-vector floor-counts)))
  (is (= initial (start/initial settings)))
  (is (= {:yes 3 :no 9} (start/seed {:strength 12 :initial 1/4 :floor 2/5})))
  (is (= 1/10 (start/raw floor-counts)))
  (is (= 1/6 (start/start settings floor-counts)))
  (is (= 2/5 (start/start (assoc settings :floor 2/5) floor-counts))))

(deftest first-readings
  ;; firstReadings, estimateBounds, addTotal, miss and learning.
  (is (= [1/10 9/10] [(start/estimate 1/2 miss) (start/estimate 1/2 pass)]))
  (is (= [1/10 9/10] (start/reading 1/2 miss)))
  (is (= [9/10 1/10] (start/reading 1/2 pass)))
  (is (= {:yes 51/10 :no 59/10} (start/add settings seed miss)))
  (is (= {:yes 59/10 :no 51/10} (start/add settings seed pass)))
  (is (= {:yes (+ 1 1/46) :no (+ 9 45/46)} (start/add settings floor-counts miss)))
  (doseq [i (range 21)
          :let [b (/ i 20)]]
    (is (= (/ b (- 9 (* 8 b))) (start/estimate b miss)))
    (doseq [v [pass miss]]
      (is (<= 0 (start/estimate b v) 1))
      (is (= 11 (start/total (start/add settings seed v)))))))

(deftest once-and-first-only
  ;; once, firstOnly and betweenClicks. Same row names in distinct missions count.
  (let [one (start/update-table settings initial first-miss)
        two (start/update-table settings one second-pass)]
    (is (= {:counts {:yes 51/10 :no 59/10}
            :seen [["m" "initial"]] :used #{"receipt-1"} :omitted 0} one))
    (is (= one (start/update-table settings one first-miss)))
    (is (= one (start/update-table settings one (assoc first-miss :verdict pass))))
    (is (= {:yes (+ 51/10 459/518) :no (+ 59/10 59/518)} (:counts two)))
    (is (= 12 (start/total (:counts two))))
    (is (= [["m" "initial"] ["n" "initial"]] (:seen two)))
    (is (= two (start/carry settings initial [first-miss second-pass])))
    (is (= two (start/carry settings (start/carry settings initial [first-miss]) [second-pass])))
    (is (not= two (start/carry settings initial [second-pass first-miss])))))

(deftest unmeasured
  ;; unmeasured, seenAfter and measured. A cost receipt id cannot be reused.
  (doseq [[mark used] [[nil #{}]
                       [{:id "partial" :kind :attempt-fill :mark [:incomplete :high ["job"]]} #{"partial"}]
                       [{:id "unknown" :kind :attempt-fill :mark [:unknown ["job"]]} #{"unknown"}]
                       [{:id "stop" :kind :stop :mark [:whole :low]} #{"stop"}]]]
    (let [one (start/update-table settings initial (assoc first-miss :mark mark))]
      (is (= {:counts seed :seen [["m" "initial"]] :used used :omitted 1} one))
      (is (= one (start/update-table settings one first-miss)))))
  (let [used (start/update-table settings initial first-miss)
        wrong-row (assoc first-miss :key ["m" "other"])
        blocked (start/update-table settings used wrong-row)]
    (is (= (:counts used) (:counts blocked)))
    (is (= 1 (:omitted blocked)))
    (is (= [["m" "initial"] ["m" "other"]] (:seen blocked)))
    (is (= (inc' Long/MAX_VALUE)
           (:omitted (start/update-table settings (assoc initial :omitted Long/MAX_VALUE)
                                         (assoc first-miss :mark nil)))))))

(def row-id "initial")
(def before (assoc-in fixture/typed [:mission :rows 0 :belief] nil))
(def fixed (assoc-in before [:mission :rows 0 :belief] 1/4))
(def mark (:mark first-miss))

(defn observed [saved reply]
  {:action fixture/fill :before saved
   :after (click/apply fixture/view saved fixture/fill reply) :receipt mark})

(deftest keeps-fresh-and-at-start
  ;; keeps, fresh, atStart, and storedAtBirth.
  (is (= 1/4 (start/recorded fixed row-id)))
  (is (nil? (start/recorded before row-id)))
  (is (= 1/4 (start/prior settings floor-counts fixed row-id)))
  (is (= 1/6 (start/prior settings floor-counts before row-id)))
  (is (= 1/2 (start/recorded fixture/fresh row-id)))
  (doseq [saved [before fixed fixture/fresh fixture/fitted]
          id [row-id "absent"]]
    (is (= (click/prior saved [:attempt-fill id]) (start/prior settings seed saved id))))
  (is (false? (start/fresh? fixed row-id)))
  (is (true? (start/fresh? fixture/fresh row-id)))
  (is (= 1/5 (start/prior (assoc settings :floor 1/5) floor-counts fixture/fresh row-id))))

(deftest first-judgment-and-no-second
  ;; Move.verdict, firstJudgment, quiet and noSecond.
  (let [missed (observed before fixture/failing)
        reversed (observed before (assoc fixture/failing 4 {:diagnosis nil :rebuttal ["review" fixture/pass]}))
        after-report (update-in missed [:after :trail] conj [:part-refuted {:reason nil}])
        key [(get-in before [:mission :entry :id]) row-id]]
    (is (= miss (start/move-verdict missed) (start/move-verdict after-report)))
    (is (= pass (start/move-verdict reversed)))
    (is (= {:key key :mark mark :verdict pass} (start/read-move reversed)))
    (is (= {:key key :mark nil :verdict miss} (start/read-move (dissoc missed :receipt))))
    (is (= {:key key :mark mark :verdict miss}
           (start/read-move (observed fixture/typed fixture/failing))))
    (is (nil? (start/read-move (assoc-in missed [:after :trail 0 2 :hole-id] "other"))))
    (is (nil? (start/read-move (observed (assoc-in before [:mission :rows] []) fixture/failing))))
    (doseq [move [(assoc missed :action :stop)
                  (assoc missed :action [:type-hole row-id ["name" "hash"]])
                  (assoc missed :after before)
                  (assoc-in missed [:after :trail] [[:rejected fixture/fill :wrong-row fixture/failing]])
                  (assoc-in missed [:after :trail] [[:not-done {:row row-id}]])
                  (assoc-in missed [:after :trail] [[:operator-answer 0 "yes" "receipt" true []]])]]
      (is (nil? (start/move-verdict move)))
      (is (nil? (start/read-move move)))))
  (let [prior-trail (update before :trail conj [:returned [] false])
        moved (observed prior-trail fixture/failing)]
    (is (= miss (start/move-verdict moved)))))

(deftest birth-half-and-retyping
  ;; LifecycleStartChoice.firstAttemptOnce.
  (let [view fixture/enlarged
        statement "proposal!"
        fitted (click/apply view fixture/fresh fixture/fitting
                            [:fit [[fixture/p "proposal" click/fit-yes]
                                   [fixture/alt statement click/fit-yes]]])
        typed (click/apply view fitted fixture/typing fixture/accept)
        failure (assoc fixture/failing 4 {:diagnosis {:fault :statement :judge "judge"
                                                      :receipt "fault" :words "The statement fails."}
                                          :rebuttal nil})
        failed (click/apply view typed fixture/fill failure)
        first-move {:action fixture/fill :before typed :after failed :receipt mark}
        withdrawal (retype/withdrawal view failed [fixture/p fixture/alt] fixture/typing-alt)
        typed-again (:saved (retype/write view failed withdrawal fixture/typing-alt
                                         [:typing fixture/alt statement "replacement" :adequate #{} ""]))
        later-move (assoc (observed typed-again [:fill statement fixture/pass [] nil])
                          :receipt (assoc mark :id "second"))
        after (start/replay settings initial [first-move later-move])]
    (is (= statement (:statement withdrawal)))
    (is (= 1/2 (start/recorded typed row-id) (start/recorded typed-again row-id)))
    (is (= miss (:verdict (start/read-move first-move))))
    (is (= :fill (first (peek (get-in later-move [:after :trail])))))
    (is (false? (start/fresh? typed-again row-id)))
    (is (nil? (start/read-move later-move)))
    (is (= 10 (start/total seed)))
    (is (= 11 (start/total (:counts after))))
    (is (= after (start/replay settings initial [first-move first-move later-move])
                 (start/replay settings after [first-move])))))

(deftest restored-parent-and-refused-split
  ;; LifecycleStartChoice.restoredParent and freshAfterRejectedSplit.
  (let [installed (:saved (split/split-row division/initial division/plan))
        reviewed (-> installed
                     (assoc-in [:mission :rows 0 :belief] 243/244)
                     (assoc-in [:mission :rows 0 :hole :typing :kind] :filled)
                     (assoc-in [:mission :rows 1 :belief] 122/243))
        reading (assoc fixture/mismatch :hole-id "B" :artifact-revision "refutation")
        {:keys [saved note]} (refuted/retire reviewed "B" 0 reading)
        restored (update saved :trail conj [:part-refuted note])
        refused-split (assoc (get-in installed [:splits 0]) :accepted false)
        refused (assoc fixture/fresh :splits [refused-split])]
    (is (= "initial" (:parent note)))
    (is (= [true] (mapv :ended (:splits restored))))
    (is (= (* 243/244 122/243) 1/2 (start/recorded restored row-id)))
    (is (false? (start/fresh? restored row-id)))
    (is (false? (start/fresh? restored "A")))
    (doseq [counts [seed floor-counts {:yes 7 :no 3}]]
      (is (= 1/2 (start/prior settings counts restored row-id))))
    (is (= true (start/fresh? fixture/fresh row-id) (start/fresh? refused row-id)))
    (is (= (start/prior settings floor-counts fixture/fresh row-id)
           (start/prior settings floor-counts refused row-id)))))

(deftest replay-cut
  ;; replayCut and betweenClicks. Retain the unmeasured row in seen at the cut.
  (let [one (observed before fixture/failing)
        unmeasured (assoc one :receipt nil)
        second-before (assoc-in before [:mission :entry :id] "another mission")
        two (assoc (observed second-before fixture/passing) :receipt
                   {:id "receipt-2" :kind :attempt-fill :mark [:whole :low]})
        moves [unmeasured one two]
        after (start/replay settings initial moves)]
    (is (= {:yes 59/10 :no 51/10} (:counts after)))
    (is (= 1 (:omitted after)))
    (doseq [cut (range 4)]
      (is (= after (start/replay settings
                                (start/replay settings initial (vec (take cut moves)))
                                (vec (drop cut moves))))))
    (is (= after (start/carry settings initial (mapv start/read-move moves))))))

(deftest initial-and-fresh-forecast
  ;; initialForecast and freshForecast.
  (let [declined (click/apply fixture/view fixture/fitted fixture/typing fixture/decline)]
    (doseq [saved [fixture/fresh fixture/fitted declined]]
      (is (= (plan/request-chance saved row-id) (start/request-chance settings seed saved row-id))))
    (is (= 1/4 (plan/added) (start/added settings seed)))
    (is (= 7/60 (start/added settings floor-counts)
           (start/request-chance settings floor-counts fixture/fresh row-id)))
    (is (= 21/500 (start/request-chance settings floor-counts declined row-id)))
    (is (= 1/5 (start/added settings {:yes 3 :no 5})))
    (is (= 3/20 (start/added (assoc settings :initial 1/4) {:yes 1 :no 3})))
    (let [out-of-bounds (assoc-in declined [:trail 1 1 :posterior-adequate] 2)]
      (is (= 21/100 (start/request-chance settings floor-counts out-of-bounds row-id))))))

;; LifecycleStartLearning.grid, lo and hi: enclose the exact raw recurrence.
(def grid
  [[500000 500000] [463636 463637] [432302 432304] [405048 405051]
   [381139 381143] [359999 360004] [341175 341181] [324306 324313]
   [309101 309109] [295324 295333] [282782 282792] [271314 271325]
   [260787 260798] [251088 251100] [242122 242135] [233808 233821]
   [226076 226090] [218867 218881] [212128 212143] [205814 205830]
   [199886 199903] [194309 194326] [189052 189069] [184088 184105]
   [179392 179410] [174944 174962] [170723 170742] [166713 166732]
   [162898 162917] [159263 159283] [155796 155817]])

(defn next-bound [n b]
  (/ (+ (* (+ 10 n) b) (start/estimate b miss)) (+ 11 n)))

(deftest sequence-and-guard
  ;; steps, increasing, enclosed, followsRaw, guardAt28 and actualPrefix.
  (is (= 1/2 (start/raw seed) (/ (ffirst grid) 1000000)))
  ;; Replay the proof of enclosure. Each monotone step maps the entire old
  ;; interval into the new one without expanding the exact fraction at step 30.
  (doseq [n (range 30)
          :let [[lo hi] (mapv #(/ % 1000000) (get grid n))
                [lo-next hi-next] (mapv #(/ % 1000000) (get grid (inc n)))]]
    (is (<= 0 lo hi 1))
    (is (<= lo-next (next-bound n lo) (next-bound n hi) hi-next)))
  (let [n 14
        receipts (mapv #(receipt "chain" (str "row-" %) (str "receipt-" %) miss) (range n))
        table (start/carry settings initial receipts)
        counts (:counts table)
        [lo hi] (mapv #(/ % 1000000) (get grid n))]
    (is (= (+ 10 n) (start/total counts)))
    (is (= n (count (:seen table)) (count (:used table))))
    (is (zero? (:omitted table)))
    (is (<= lo (start/raw counts) hi)))
  (doseq [end (get grid 28)
          :let [yes (* 38 (/ end 1000000))
                counts {:yes yes :no (- 38 yes)}]]
    (is (= 1/6 (start/start settings counts)))
    (is (= (+ yes 1/46) (:yes (start/add settings counts miss)))))
  (doseq [end (get grid 27)
          :let [yes (* 37 (/ end 1000000))]]
    (is (= (/ end 1000000) (start/start settings {:yes yes :no (- 37 yes)})))))

(defn refused [reason] {:status :refused :reason reason})

(deftest absent-splits-match-empty
  (let [empty-save (assoc fixture/typed :splits [])
        older-save (dissoc empty-save :splits)
        empty-move (observed empty-save fixture/failing)
        older-move (assoc empty-move :before older-save)
        key [(get-in empty-save [:mission :entry :id]) row-id]]
    (is (= true (start/fresh? older-save row-id) (start/fresh? empty-save row-id)))
    (is (= 1/6 (start/prior settings floor-counts older-save row-id)
               (start/prior settings floor-counts empty-save row-id)))
    (is (= {:key key :mark mark :verdict miss}
           (start/read-move older-move) (start/read-move empty-move)))
    (is (= (start/replay settings initial [older-move])
           (start/replay settings initial [empty-move])))
    (doseq [invalid [nil {}]
            :let [saved (assoc empty-save :splits invalid)
                  move (assoc empty-move :before saved)]]
      (is (= (refused :invalid-saved-splits)
             (start/fresh? saved row-id)
             (start/prior settings floor-counts saved row-id)
             (start/read-move move)
             (start/replay settings initial [move]))))))

(deftest malformed-carriers
  (doseq [bad [nil [] {} (assoc first-miss :key "key") (assoc first-miss :key ["m"])
                (assoc first-miss :key ["m" 1]) (assoc first-miss :key ["m" "r" "extra"])
                (assoc first-miss :verdict :other) (dissoc first-miss :mark)
                (assoc first-miss :mark []) (assoc-in first-miss [:mark :mark] [:whole :bad-level])
                (assoc-in first-miss [:mark :kind] :other) (assoc-in first-miss [:mark :id] 7)
                (assoc-in first-miss [:mark :mark] [:unknown [0]])
                (assoc first-miss :extra true) (sorted-map "key" "wrong carrier")]]
    (is (not (start/receipt? bad)))
    (is (= (refused :invalid-start-receipt) (start/update-table settings initial bad))))
  (doseq [bad [nil [] {} (assoc initial :counts nil) (assoc-in initial [:counts :yes] 0)
                (assoc-in initial [:counts :yes] 5.0) (assoc-in initial [:counts :no] -2)
                (assoc initial :seen #{}) (assoc initial :seen [["m"]])
                (assoc initial :seen [["m" "r"] ["m" "r"]])
                (assoc initial :used []) (assoc initial :used #{7})
                (assoc initial :used (sorted-set "m")) (assoc initial :omitted -1)
                (assoc initial :omitted 1/2) (assoc initial :extra true)
                (sorted-map "counts" seed)]]
    (is (not (start/table? bad)))
    (is (= (refused :invalid-table) (start/update-table settings bad first-miss))))
  (doseq [bad [nil {} (assoc settings :initial 1) (assoc settings :initial 0)
                (assoc settings :strength 0) (assoc settings :floor 1) (assoc settings :floor -1)
                (assoc settings :floor 0.1)]]
    (is (= (refused :invalid-settings) (start/seed bad))))
  (is (= (refused :invalid-counts) (start/raw {:yes 0 :no 0})))
  (is (= (refused :invalid-verdict) (start/estimate 1/2 nil)))
  (is (= (refused :invalid-belief) (start/estimate -1 miss)))
  (is (= (refused :invalid-start-receipt) (start/carry settings initial [first-miss nil])))
  (is (= (refused :invalid-start-receipts) (start/carry settings initial :bad)))
  (let [move (observed before fixture/failing)]
    (doseq [action [:attempt-fill :unknown [:attempt-fill] [:fit-row "i" 1]
                    [:split-by "i"] [:type-hole "i" ["key"]] [:stop]]]
      (is (= (refused :invalid-move) (start/read-move (assoc move :action action)))))
    (is (= (refused :invalid-move-entry) (start/move-verdict (assoc-in move [:after :trail] [nil])))))
  (doseq [[saved reason] [[(assoc before :trail [[:fill "statement" {}]]) :invalid-saved-trail]
                           [(assoc before :splits [false]) :invalid-saved-splits]]]
    (is (= (refused reason)
           (start/fresh? saved row-id)
           (start/prior settings seed saved row-id)
           (start/read-move (assoc (observed before fixture/failing) :before saved)))))
  (is (= (refused :invalid-saved-rows) (start/recorded {:mission {:rows [false]}} row-id)))
  (is (= (refused :invalid-typing-belief)
         (start/request-chance settings seed
           (assoc-in (click/apply fixture/view fixture/fitted fixture/typing fixture/accept)
                     [:trail 1 1 :posterior-adequate] "no value") row-id))))
