(ns futon2.aif.wm.selection-skim-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-skim :as saved]
            [futon2.aif.wm.mission-record :as record]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.selection-feasibility :as feasibility]
            [futon2.aif.wm.selection-feasibility-test :as ex]
            [futon2.aif.wm.selection-skim :as skim]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as w]))

(deftest readings
  ;; SelectionSkim.readings, total and silent.
  (doseq [[p yes-rate yes no] [[2/3 19/30 18/19 2/11]
                               [2/11 27/110 2/3 2/83]
                               [18/19 163/190 162/163 2/3]]]
    (is (= yes-rate (skim/r p)))
    (is (= yes (skim/after p :yes)))
    (is (= no (skim/after p :no)))
    (is (= p (skim/move p :cannot-tell)))
    (is (= p (+ (* yes-rate yes) (* (- 1 yes-rate) no))))))

(defn near? [{:keys [lo hi]} center tolerance]
  ;; The Lean estimates are rounded bounds, not exact decimals.
  (and (<= (- center tolerance) lo hi (+ center tolerance))
       (< (- hi lo) 1/1000000000)))

(defn score [label p]
  (skim/cost {:key label :preference feasibility/preference} p))

(defn price-of [p yes no]
  (:score (skim/price p yes no)))

(deftest examples
  ;; SelectionSkim.Example.estimates, examples, firstChosen and next.
  (let [u #(score [5/7 :not-yet-evaluated true 2] %)
        f #(score [3/5 :focused true 2] %)
        a (u 2/3) y (u 18/19) n (u 2/11) s (u 162/163)
        peer (score [3/5 :not-yet-evaluated true 2] 2/3)
        stop (record/stop-score feasibility/preference)
        z {:score (:interval stop) :terms [[[:stop] 1]]}]
    (doseq [[v center] [[a 1447402] [y 1151558] [n 2864063] [s 1200099]
                        [peer 1481277] [(f 2/3) 961564] [(f 18/19) 461157]
                        [(f 2/11) 2731562] [z 2005974]]]
      (is (near? (:score v) (/ center 1000000) 1/1000000)))
    (doseq [[yes no center] [[y a 1260034] [y peer 1272455] [(f 18/19) a 822780]]]
      (is (near? (price-of 2/3 yes no) (/ center 1000000) 2/1000000)))
    (is (< (get-in y [:score :hi]) (get-in a [:score :lo])))
    (is (< (get-in a [:score :hi]) (get-in peer [:score :lo])))
    (is (< (get-in peer [:score :hi]) (get-in z [:score :lo])))
    (is (< (get-in z [:score :hi]) (get-in n [:score :lo])))
    (is (< (get-in y [:score :hi]) (get-in s [:score :lo])))
    (is (= (:score y) (price-of 2/3 y y)))
    (is (< 17/1000 (- (:lo (price-of 2/3 y z)) (get-in a [:score :hi]))))
    (is (< (:hi (price-of 2/11 (f 2/3) z)) (get-in z [:score :lo])))
    (is (= z (skim/best z [n])))))

(defn field [rows]
  (let [ids (mapv :id rows)]
    (assoc w/input :raw (assoc w/raw :roster rows :budget 1000000
                               :pub (assoc (:pub w/raw) :candidates ids
                                           :sources (mapv (juxt :id :pin) rows))
                               :relation (constantly [:other 0])))))

(defn peer [id rank]
  (assoc w/a :id id :rank rank :kind [:single id] :link id))

(def pair (field [(peer "a" nil) (peer "b" nil)]))
(def three (assoc-in (field [(peer "a" nil) (peer "b" nil) (peer "c" nil)])
                     [:raw :pending] #{"a"}))

(defn answer [input ask value refusal]
  (let [id (:id ask)
        entry (get-in input [:saved id] (assoc-in w/fresh [:mission :entry :id] id))
        note (merge (skim/skim-fields input id)
                    {:key (get-in ask [:request :key])
                     :failure (saved/last-failure entry) :refusal refusal
                     :reply {:answer value} :raised nil})]
    (assoc-in input [:saved id] (update entry :trail conj [:skim note]))))

(defn drive [input reply]
  ;; WholeClickSkim.bounded and onePerMission, made-up replies only.
  (loop [state input left (skim/skim-pool input) ids []]
    (let [result (skim/skim-next state left)]
      (if-let [ask (:ask result)]
        (let [id (:id ask)]
          (is (contains? left id))
          (recur (answer state ask reply nil) (disj left id) (conj ids id)))
        {:ids ids :result result :state state}))))

(deftest peers-prices-tied-and-rankedFirst
  ;; WholeClickSkim.Example.Peers.prices, tied, rankedFirst, noReading.
  (let [left (skim/skim-pool pair)
        tie (:tie (skim/skim-next pair left))
        ranked (field [(peer "a" 2) (peer "b" 1)])
        ask (:ask (skim/skim-next ranked left))
        with-draw (assoc-in pair [:raw :draw] 1/3)
        fields (skim/skim-fields ranked "b")]
    (is (= #{"a" "b"} left))
    (is (= ["a" "b"] (mapv :id tie)))
    (is (= (:price (first tie)) (:price (second tie))))
    (is (= (:price (first tie)) (:price fields)))
    (is (= "b" (:id ask)))
    (is (:by-rank ask))
    (is (= [["a" 2] ["b" 1]] (:tied fields)))
    (is (= ["a" "b"] (mapv :id (:leaders ask))))
    (is (< (get-in fields [:price :hi]) (get-in ask [:best :lo])))
    (is (nil? (get-in (skim/skim-handoff with-draw tie) [:raw :draw])))
    (is (= with-draw (skim/skim-handoff with-draw [])))
    (is (= (skim/skim-next with-draw left) {:tie tie}))))

(deftest three-firstRead-peerAfterNo-and-bounded
  ;; WholeClickSkim.Example.Three.readAt, firstRead, noAfter, yesAfter,
  ;; noWorks, oneTurn, atMostThree and WholeClickSkim.bounded.
  (let [pool (skim/skim-pool three)
        ask (:ask (skim/skim-next three pool))
        first-fields (skim/skim-fields three "a")
        no (answer three ask :no nil)
        tie (:tie (skim/skim-next no (disj pool "a")))
        next-fields (skim/skim-fields no "b")
        before (skim/skim-fields three "b")]
    (is (= #{"a" "b" "c"} pool))
    (is (= "a" (:id ask)))
    (is (false? (:by-rank ask)))
    (is (= [["a" 1]] (:tied first-fields)))
    (is (= 2/3 (:before first-fields)))
    (is (near? (:best ask) 1697402/1000000 1/1000000))
    (is (near? (:if-yes first-fields) 1401558/1000000 1/1000000))
    (is (near? (:if-no first-fields) 1731277/1000000 1/1000000))
    (is (= ["b" "c"] (mapv :id tie)))
    (is (= (:price (first tie)) (:price (second tie)) (:price next-fields)))
    (is (= (:if-no first-fields) (:if-no next-fields)))
    (is (< (get-in before [:price :hi]) (get-in next-fields [:price :lo])))
    (is (= {} (skim/skim-next (answer three ask :yes nil) (disj pool "a"))))
    (is (= ["b" "c"] (mapv :id (:tie (skim/skim-next (answer three ask :cannot-tell nil)
                                                    (disj pool "a"))))))
    (doseq [reply [:no :yes :cannot-tell]]
      (let [result (drive three reply)]
        (is (= ["a"] (:ids result)))
        (is (<= (count (:ids result)) (count pool)))))))

(deftest second-question-after-no
  ;; WholeClickSkim.Example.Three.peerAfterNo, rankedFirst and bounded.
  (let [ranked (-> three (assoc-in [:raw :roster 1 :rank] 1)
                   (assoc-in [:raw :roster 2 :rank] 2))
        first-ask (:ask (skim/skim-next ranked (skim/skim-pool ranked)))
        after-no (answer ranked first-ask :no nil)
        second-ask (:ask (skim/skim-next after-no #{"b" "c"}))]
    (is (= "a" (:id first-ask)))
    (is (= "b" (:id second-ask)))
    (is (= (:best second-ask) (:if-no (skim/skim-fields ranked "a"))))
    (is (= (:price (first (:leaders second-ask))) (:price (skim/skim-fields after-no "b"))))
    (is (= ["a" "b" "c"] (:ids (drive ranked :no))))))

(deftest example-firstRead-once-and-savedFirst
  ;; WholeClickSkim.Example.prior, better, firstRead, once, pickedAgain,
  ;; WholeClick.SkimExample.savedFirst and WholeClickSkim.unanswered.
  (let [one (assoc-in (field [w/a]) [:raw :relation] (constantly :focus))
        s (update w/typed :trail conj ex/failed ex/after-result)
        failed (assoc-in one [:saved "a"] s)
        ask (:ask (skim/skim-next failed #{"a"}))
        fields (skim/skim-fields failed "a")
        initial (:ask (skim/skim-next one #{"a"}))
        accepted (answer one initial :yes nil)
        refused (answer one initial :no :wrong-hash)]
    (is (= 2/11 (:before fields)))
    (is (= 2/3 (:before (skim/skim-fields refused "a"))))
    (is (= (:best ask) (:if-no fields) (:interval (record/stop-score feasibility/preference))))
    (is (near? (:if-yes fields) 1078695/1000000 1/1000000))
    (is (< (get-in fields [:price :hi]) (get-in ask [:best :lo])))
    (is (= (get-in ask [:request :failure]) [2 ex/failed]))
    (is (= [["initial" [2 ex/failed]]] (get-in ask [:request :rows])))
    (is (= [] (get-in initial [:request :rows])))
    (is (nil? (get-in initial [:request :failure])))
    (is (= #{} (skim/skim-pool accepted)))
    (let [later (update-in accepted [:saved "a" :trail] conj ex/failed)]
      (is (= 2/3 (:before (skim/skim-fields later "a")))))
    (is (= #{"a"} (skim/skim-pool refused)))
    (is (= {} (skim/skim-next failed #{})))
    (is (= ["a"] (:ids (drive failed :yes))))))

(deftest noGain-nobody-missingScore-and-skipped
  ;; WholeClickSkim.noGain, nobody, missingScore, invalid, skipped, matching.
  (let [one (assoc-in (field [w/a]) [:saved "a"] (assoc w/fresh :trail [ex/passed]))
        better (assoc-in pair [:raw :relation] (fn [id] (if (= id "a") :focus [:other 0])))
        absent (field [(assoc w/a :pin nil)])
        stale (assoc pair :view (fn [id] (cond-> ((:view w/input) id)
                                          (= id "b") (assoc :text-hash "new"))))
        old-text (assoc pair :text (fn [id] (cond-> ((:text w/input) id)
                                             (= id "b") (assoc :content-sha256 "new"))))
        result (run/run (:raw (whole/ready pair)))]
    (is (= {} (skim/skim-next one #{"a"})))
    (is (= {} (skim/skim-next better #{"b"})))
    (is (= #{} (skim/skim-pool absent)))
    (is (= [[:missing-pin "a"]] (skim/skim-skipped absent)))
    (doseq [i [stale old-text]]
      (is (= [[:stale-reading "b"]] (skim/skim-skipped i)))
      (is (= #{"a"} (skim/skim-pool i)))
      (is (= {} (skim/skim-next i #{"b"})))
      ;; WholeClick.skimNote uses skimAvailable; the question uses matching.
      (is (= ["a" "b"] (mapv first (:tied (skim/skim-fields i "a")))))
      (is (= ["a"] (mapv :id (get-in (skim/skim-next i #{"a" "b"}) [:ask :leaders])))))
    (is (= {} (skim/skim-next (assoc-in pair [:raw :budget] 0) #{"a"})))
    (is (= #{} (skim/skim-pool (assoc-in pair [:raw :draw] 2))))
    (is (= #{} (skim/skim-pool (assoc-in pair [:raw :refusal] [:reader]))))
    (is (= #{} (skim/skim-pool (assoc-in pair [:view] (constantly {:text "other" :text-hash "new"})))))
    (with-redefs [run/run (constantly (assoc-in result [:record :alternatives 0 :g] nil))]
      (is (= #{} (skim/skim-pool pair)))
      (is (= {} (skim/skim-next pair #{"a"}))))))

(deftest selected-start-and-individual-matching
  ;; WholeClickSkim.account and matching, WholeClick.decide.
  (let [field (assoc-in pair [:raw :draw] 1/3)
        ask (:ask (skim/skim-next field #{"a"}))
        saved (answer field ask :yes nil)
        stale (assoc ((:view field) "a") :text-hash "new")
        unreadable {:refusal [:mission-reading-unavailable "a"]}]
    (doseq [base [field saved]]
      (is (= "a" (get-in (whole/decide base) [:row :id])))
      (doseq [view [stale unreadable]]
        (let [input (assoc base :view (assoc {"a" view} "b" ((:view base) "b")))]
          (is (not= :work (:kind (whole/decide input))))
          (is (= #{"b"} (skim/skim-pool input)))
          (is (= [[:stale-reading "a"]] (skim/skim-skipped input)))))
      (let [text (assoc ((:text base) "a") :content-sha256 "new")
            input (assoc base :text {"a" text "b" ((:text base) "b")})]
        (is (= [:stale-reading "a"] (:why (whole/decide input))))
        (is (= #{} (skim/skim-pool input)))))
    (let [wrong (assoc-in field [:saved "a"] (assoc-in w/fresh [:mission :entry :id] "b"))]
      (is (= [:wrong-saved-id "a"] (:why (whole/decide wrong))))
      (is (= #{} (skim/skim-pool wrong))))
    (with-redefs [whole/plan (constantly {:refusal :uncertified})]
      (is (= [:plan-refusal :uncertified] (:reason (whole/decide field))))
      (is (= #{"a" "b"} (skim/skim-pool field))))))

(deftest saved-answers-in-trail-order
  ;; SelectionFeasibility.skimReadings, skimReset and resetReadings.
  (let [ask (:ask (skim/skim-next pair #{"a"}))
        yes (answer pair ask :yes nil)
        no (answer pair ask :no nil)
        reading (peek (get-in no [:saved "a" :trail]))
        reset [:operator-answer 0 "Ready" "receipt" true []]]
    (doseq [[input expected] [[yes 18/19] [no 2/11]]]
      (is (= expected ((get-in (whole/ready input) [:raw :feasible]) "a")))
      ;; The same question is spent. Inspect the ordinary score it left behind.
      (let [alternatives (get-in (#'skim/account input) [:table :alternatives])]
        (is (= expected (:chance (first (filter #(= 1 (second (:pair %))) alternatives)))))))
    (doseq [[trail expected] [[[ex/no-result reading reset] 2/3]
                              [[ex/no-result reset reading] 2/11]]]
      (let [input (assoc-in no [:saved "a" :trail] trail)]
        (is (= expected (:before (skim/skim-fields input "a"))))
        (is (= expected ((get-in (whole/ready input) [:raw :feasible]) "a")))))))

(deftest one-reading-per-edge
  ;; WholeClickSkim.request, matching and WholeClick.readBase.
  (let [calls (atom {})
        read (fn [key id]
               (swap! calls update [key id] (fnil inc 0))
               ((key pair) id))
        i (assoc pair :text (partial read :text) :view (partial read :view))]
    (is (= "a" (get-in (skim/skim-next i #{"a"}) [:ask :id])))
    (is (= {[:text "a"] 1 [:text "b"] 1 [:view "a"] 1 [:view "b"] 1} @calls))))

(deftest lowest-needs-equality-or-separation
  ;; SelectionSkim.lowest. Distinct laws with identical enclosures do
  ;; not prove equality. Equal laws stay tied even with non-point scores.
  (let [a (score [3/5 :not-yet-evaluated true 1] 2/3)
        b (score [5/7 :not-yet-evaluated true 1] 2/3)
        overlap (assoc b :score (:score a))]
    (is (= :unseparated-skim-scores (:reason (skim/best a [overlap]))))
    (is (= a (skim/best a [a])))
    (is (= a (skim/best a [])))))
