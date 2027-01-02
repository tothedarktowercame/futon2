(ns futon2.aif.wm.lifecycle-split-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as fixture]
            [futon2.aif.wm.lifecycle-first-fit :as fit]
            [futon2.aif.wm.lifecycle-first-fit-test :as example]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-start-test :as start]))

;; LifecycleSplit.Example.initial, whole, a, b and plan.
(def whole (-> example/typed-row
               (assoc :belief 1/100)
               (assoc-in [:hole :typing :statement] "Show both facts")))
(def initial {:saved {:mission (assoc example/mission :rows [whole]
                                      :want-of {"initial" #{true false}})
                      :trail [] :splits []}})
(defn- ballot
  "LifecycleSplit.Example.ballot."
  [id statement verdict]
  {:proposal statement :verdict verdict :pattern nil
   :evidence (assoc (if (= :adequate verdict) fixture/pass fixture/mismatch) :cost :low :hole-id id)})

(defn- part [id statement goal share]
  {:id id :statement statement :resolver {:kind :agent :identity "agent"}
   :goal goal :share share :needs [] :vote (ballot id statement :adequate) :built nil
   :feasibility (assoc fixture/pass :cost :low :hole-id id)})

(def a (part "A" "Show true" #{true} 1/10))
(def b (part "B" "Show false" #{false} 1/10))
(def assembly "Together the two facts exhaust Bool")
(defn- plan-for [parent text goal parts]
  (let [id (get-in parent [:hole :id])
        fact (if (contains? goal true) true 0)
        key ["split" "split-v1"]
        pattern {:pattern key :reading (get-in parent [:hole :place :reading])
                 :row-id id :fitter "author" :judge "judge"
                 :square {:if #{fact} :however #{fact} :because #{fact} :then goal}
                 :cite {fact {:start-byte 0 :end-byte 4}}
                 :joint {:tension true :ground true :result true}}]
    {:parent parent :proposer "author" :assembly text :parts parts
     :review (assoc (ballot id text :adequate) :pattern key)
     :text "Both" :fit [pattern :fits] :source {fact [:mission]}
     :name "" :blueprints [] :failures ""}))

(def plan (plan-for whole assembly #{true false} [a b]))

(def view {:text "" :text-hash "hash" :library []})

(defn- pass [part]
  [:fill (:statement part) (assoc fixture/pass :hole-id (:id part) :artifact-revision "fill") [] nil])

(defn- with-parent [parent]
  [(assoc-in initial [:saved :mission :rows 0] parent) (assoc plan :parent parent)])

;; LifecycleSplit.Refusal.conditions, listedStart, onList and refusedOnList.
(def conditions
  {:text-hash "hash" :lister "lister" :judge "reviewer" :receipt "list receipt"
   :conditions [{:words "Name" :place [0 4] :ticked false :fact true}
                {:words "required." :place [5 14] :ticked false :fact false}]})

(def listed-start (:saved (click/resume (first start/fixtures) true nil conditions)))
(def narrow-pattern
  (assoc fixture/p :square {:if #{} :however #{true} :because #{} :then #{true}}
         :cite {true {:start-byte 0 :end-byte 14}}))

(defn- refuse-one [saved]
  (let [fitted (click/apply fixture/view saved fixture/fitting
                            [:fit [[narrow-pattern "One fact" click/fit-yes]]])]
    (click/apply fixture/view fitted fixture/typing
                 [:typing narrow-pattern "One fact" "receipt" :inadequate #{false}
                  "This omits the second fact."])))

(deftest refusal-on-list
  ;; refusalOnList, askOnList, missingList, noSplitAtStart and noEarlyAsk.
  (let [row (get-in listed-start [:mission :rows 0])
        refused (refuse-one listed-start)
        without (assoc listed-start :trail [])
        missing (refuse-one without)
        observation (assoc-in (fixture/expected-observation "One fact" :inadequate ["name" "name-v1"])
                              [:evidence :evidence] [:external-judgment "receipt"])
        crumb (second (fixture/expected-typing (first start/fixtures) observation 1/10 {:kind :untyped}))]
    (is (= [[:conditions conditions]
            [:fitted (click/note narrow-pattern "One fact") :fits #{false}]
            [:typing crumb #{false} :inadequate #{false} #{true} "This omits the second fact."]]
           (:trail refused)))
    (is (= (:mission listed-start) (:mission refused)))
    (is (= [["One fact" {:row "initial" :name "name" :hash "name-v1" :text-hash "hash"} "judge" #{true}]]
           (click/narrow fixture/view refused row)))
    (doseq [s [listed-start without (click/fresh (first start/fixtures) true)]]
      (is (false? (click/may-split? fixture/view s row)))
      (is (false? (split/can-ask? fixture/view s row))))
    (is (true? (click/may-split? fixture/view refused row)))
    (is (true? (split/can-ask? fixture/view refused row)))
    (is (true? (click/may-split? fixture/view missing row)))
    (is (false? (split/can-ask? fixture/view missing row)))
    (is (= [fixture/fitting :stop] (click/actions fixture/view refused)))
    (doseq [s [(assoc-in refused [:trail 0 1 :text-hash] "old")
               (assoc-in refused [:trail 0 1 :lister] "reviewer")
               (assoc-in refused [:mission :want-of "initial"] #{true false :extra})
               (update refused :trail #(into [[:returned [] false]] %))]]
      (is (true? (click/may-split? fixture/view s row)))
      (is (false? (split/can-ask? fixture/view s row))))
    (doseq [r [(assoc-in row [:hole :resolver] {:kind :operator}) (assoc row :scope :set-aside)]]
      (let [s (assoc-in refused [:mission :rows 0] r)]
        (is (true? (click/may-split? fixture/view s r)))
        (is (false? (split/can-ask? fixture/view s r)))))
    (let [other (assoc-in row [:hole :id] "other")
          s (-> refused (assoc-in [:mission :rows 0] other)
                (assoc-in [:mission :want-of "other"] #{true false})
                (assoc-in [:trail 2 1 :before :id] "other"))]
      (is (true? (click/may-split? fixture/view s other)))
      (is (false? (split/can-ask? fixture/view s other))))
    (is (false? (click/may-split? fixture/view refused (assoc row :belief 1/10))))
    (is (false? (click/may-split? fixture/view (assoc-in refused [:mission :stated] #{true false}) row)))
    (doseq [r [(assoc-in row [:hole :place :reading :content-sha256] "old")
               (assoc-in row [:hole :typing] {:kind :typed :statement "One fact"})]]
      (is (false? (click/may-split? fixture/view (assoc-in refused [:mission :rows 0] r) r))))))

(deftest listed-parent
  ;; parentStatement, parentQuote, fromList and listedParent.
  (let [row (get-in listed-start [:mission :rows 0])
        tick {:words "Already done." :place [15 28] :ticked true :fact :done}
        judged (update conditions :conditions conj tick)
        saved (:saved (click/resume (first start/fixtures) true nil judged))]
    (is (= judged (split/parent-statement saved row)))
    (is (= tick (split/parent-quote saved row [15 28])))
    (is (nil? (split/parent-quote saved row [0 14])))
    (is (= #{true false} (get-in saved [:mission :want-of "initial"])))
    (doseq [[belief prior] [[nil 1/2] [1/2 1/2] [1/10 1/10]]]
      (let [r (assoc row :belief belief)
            s (assoc-in saved [:mission :rows 0] r)
            parent (split/from-list r judged)]
        (is (= {:kind :typed :statement "Name\nrequired.\nAlready done."} (get-in parent [:hole :typing])))
        (is (= prior (:belief parent) (click/prior s fixture/fill)))
        (is (= (dissoc r :belief) (dissoc (assoc-in parent [:hole :typing] {:kind :untyped}) :belief)))
        (is (true? (split/parent-on? s r parent)))))
    (is (nil? (split/parent-statement (update saved :trail #(into [[:returned [] false]] %)) row)))
    (is (nil? (split/parent-statement saved (assoc-in row [:hole :id] "other"))))
    (is (nil? (split/parent-statement saved (assoc-in row [:hole :place :reading :content-sha256] "old"))))))

(deftest install-listed-parent
  ;; Valid.available and Valid.starting. The proposal keeps the typed
  ;; parent. parentNow fills that statement when the two parts settle.
  (let [saved (refuse-one listed-start)
        row (get-in saved [:mission :rows 0])
        parent (split/from-list row conditions)
        proposal (assoc (plan-for parent assembly #{true false}
                                  [(assoc a :share 3/4) (assoc b :share 2/3)])
                        :text (:text fixture/view) :source {true [:words 2]}
                        :name "Both" :blueprints ["first" "second"] :failures "A comment.")
        proposal (assoc-in proposal [:fit 0 :cite true] {:start-byte 15 :end-byte 21})
        ledger {:saved saved}
        installed (split/split-row ledger proposal)
        entry (get-in installed [:saved :splits 0])
        first-fill (split/work view installed (pass a))
        done (:saved (split/work view first-fill (pass b)))]
    (is (= 1/2 (split/before proposal) (click/prior saved fixture/fill)))
    (is (= #{} (:failed (split/eligibility ledger proposal))))
    (is (true? (:accepted entry)))
    (is (= saved (:original entry)))
    (is (= proposal (:proposal entry)))
    (is (= parent (get-in entry [:proposal :parent])))
    (is (= ["A" "B"] (mapv #(get-in % [:hole :id]) (get-in installed [:saved :mission :rows]))))
    (is (= ["initial" "A" "B"] (mapv #(get-in % [:hole :id]) (get-in done [:mission :rows]))))
    (is (= (-> parent (assoc :belief 19683/19886) (assoc-in [:hole :typing :kind] :filled))
           (get-in done [:mission :rows 0])))
    (is (click/delivered done))
    (doseq [[p failures] [[(assoc-in proposal [:parent :hole :typing :statement] "Name") #{:available}]
                          [(assoc proposal :parent row) #{:typed}]
                          [(assoc-in proposal [:parent :belief] 1/10) #{:available :prior}]]]
      (is (= failures (:failed (split/eligibility ledger p))))
      (is (false? (split/accepts? ledger p))))
    (let [changed (assoc-in ledger [:saved :mission :want-of "initial"] #{true})]
      (is (contains? (:failed (split/eligibility changed proposal)) :available)))))

(deftest refusal-sources
  ;; Refusal.savedWords, onWords, onMission, otherRow and oldWords.
  ;; The Lean's proposal is fitted on this untyped row. Acceptance also
  ;; requires a typed parent, supplied by the list in install-listed-parent.
  (let [saved (refuse-one (assoc listed-start :trail []))
        parent (get-in saved [:mission :rows 0])
        words "This omits the second fact."
        text (:text fixture/view)
        p (-> plan (assoc :parent parent :text text :source {true [:words 1]})
              (assoc-in [:fit 0 :cite true] {:start-byte 15 :end-byte 21}))
        cited #(split/eligibility {:saved %1} %2)
        read #(split/source-text saved parent text %)
        statement (assoc-in p [:source true] [:statement 1])
        inside (assoc-in statement [:fit 0 :cite true] {:start-byte 0 :end-byte 8})
        other (-> p (assoc-in [:parent :hole :id] "other") (assoc-in [:fit 0 :row-id] "other"))]
    (is (= [[:fitted (click/note narrow-pattern "One fact") :fits #{false}]
            [:typing (get-in saved [:trail 1 1]) #{false} :inadequate #{false} #{true} words]]
           (:trail saved)))
    (is (= text (read [:mission])))
    (is (= "One fact" (read [:statement 1])))
    (is (= words (read [:words 1])))
    (is (= #{} (:fitted (cited saved p)) (:fitted (cited saved inside))))
    (is (= {true #{:citation}} (:citations (cited saved (assoc-in p [:source true] [:mission])))))
    (is (= {true #{:citation}} (:citations (cited saved statement))))
    (is (= {true #{:source}} (:citations (cited saved other))))
    (is (= {true #{:citation}} (:citations (cited (assoc-in saved [:trail 1 6] "") p))))
    (is (= {true #{:source}} (:citations (cited saved (assoc-in p [:source true] [:words 2])))))
    (is (= #{:source} (:fitted (cited saved (assoc-in p [:source true] [:words 2])))))
    (doseq [source [[:statement 0] [:words 2] [:words 999999999999999999999N] [:reason 1]]]
      (is (nil? (read source))))
    (let [entry (peek (:trail saved))
          rejected [:rejected fixture/typing :no-fit-in-hand
                    (click/describe [:typing narrow-pattern "One fact" "receipt" :inadequate #{false} words])]]
      (doseq [bad [(assoc-in entry [1 :observation :verdict] :adequate)
                   (assoc entry 2 #{} 4 #{}) (assoc entry 5 #{false})
                   (assoc-in entry [1 :observation :evidence :artifact-revision] "old")
                   (assoc-in entry [1 :before :id] "other") rejected]]
        (doseq [source [[:statement 1] [:words 1]]]
          (is (nil? (split/source-text (assoc-in saved [:trail 1] bad) parent text source)))))
      ;; No recency or nonempty-coverage premise in refusalText.
      (let [later (update saved :trail conj (assoc-in entry [1 :observation :verdict] :adequate))]
        (is (= [] (click/narrow fixture/view later parent)))
        (is (= words (split/source-text later parent text [:words 1])))
        (is (= words (split/source-text (assoc-in saved [:trail 1 5] #{}) parent text [:words 1])))))))

(deftest quote-sources
  (let [tick {:words "Already done." :place [15 28] :ticked true :fact :done}
        list (update conditions :conditions conj tick)
        saved (:saved (click/resume (first start/fixtures) true nil list))
        parent (get-in saved [:mission :rows 0])
        read #(split/source-text %1 %2 "" %3)]
    (is (= "Name" (read saved parent [:condition 0 0])))
    (is (= "Already done." (read saved parent [:condition 0 2])))
    (is (nil? (read saved parent [:condition 0 3])))
    (is (nil? (read (update saved :trail #(into [[:returned [] false]] %)) parent [:condition 1 0])))
    (is (nil? (read saved (assoc-in parent [:hole :id] "other") [:condition 0 0])))
    (is (nil? (read saved (assoc-in parent [:hole :place :reading :content-sha256] "old") [:condition 0 0])))))

(deftest reason-sources
  (let [reply (assoc-in fixture/report [1 :statement] "Show both facts")
        saved (click/apply view (:saved initial) fixture/fill reply)
        parent (get-in saved [:mission :rows 0])
        p (assoc plan :parent parent :source {true [:reason 0]} :text "")
        read #(split/source-text %1 %2 "" [:reason 0])]
    (is (= "The checker could not start." (read saved parent)))
    (is (= #{} (:fitted (split/eligibility {:saved saved} p))))
    (is (nil? (read saved (assoc-in parent [:hole :id] "other"))))
    (is (nil? (read saved (assoc-in parent [:hole :place :reading :content-sha256] "old"))))
    (is (nil? (read (assoc-in saved [:trail 0 1 :text-hash] "")
                    (assoc-in parent [:hole :place :reading :content-sha256] ""))))
    (is (nil? (read (assoc-in saved [:trail 0] [:rejected fixture/fill :wrong-row reply]) parent)))))

(deftest each-citation
  ;; citedAt. One fact fits in two UTF-8 bytes, the other only in
  ;; the judgment. Swapping sources leaves the first span valid.
  (let [saved (refuse-one (assoc listed-start :trail []))
        p (-> plan (assoc :text "é" :source {true [:mission] false [:words 1]})
              (assoc-in [:fit 0 :square :because] #{false})
              (assoc-in [:fit 0 :cite] (array-map true {:start-byte 0 :end-byte 2}
                                                   false {:start-byte 15 :end-byte 21})))
        check #(split/eligibility {:saved saved} %)
        swapped (assoc p :source {true [:words 1] false [:mission]})
        both-bad (assoc p :source {true [:words 9] false [:mission]})]
    (is (= #{} (:fitted (check p))))
    (is (= {false #{:citation}} (:citations (check swapped))))
    (is (= {true #{:source} false #{:citation}} (:citations (check both-bad))))
    (is (= #{:source :citation} (:fitted (check both-bad))))
    (is (= {true #{:citation}} (:citations (check (assoc-in p [:fit 0 :cite true :end-byte] 3)))))
    (let [empty-fit (-> plan (assoc :source {})
                        (assoc-in [:fit 0 :square] {:if #{} :however #{} :because #{} :then #{true false}})
                        (assoc-in [:fit 0 :cite] {}))]
      (is (= #{:however} (:fitted (check empty-fit))))
      (is (= #{:however :independent} (:fitted (check (assoc-in empty-fit [:fit 0 :judge] "author"))))))))

(deftest proposal-sources
  (doseq [p (concat (map #(dissoc plan %) [:source :name :blueprints :failures])
                    [(assoc plan :source {}) (assoc plan :fit nil)
                     (assoc-in plan [:source false] [:mission])
                     (assoc plan :name nil) (assoc plan :blueprints '("one"))
                     (assoc plan :blueprints [1]) (assoc plan :failures nil)]
                    (for [source [[:words -1] [:condition 0 -1] [:unknown] [:reason 2 3]
                                  [:mission 0] [:condition 0] [:statement 1.5] '(:words 1)]]
                      (assoc-in plan [:source true] source)))]
    (is (false? (split/proposal? p)))
    (is (= {:error :invalid-proposal} (split/eligibility initial p))))
  (is (split/proposal? (assoc plan :fit nil :source {}))))

(deftest proposal-metadata
  (let [p (assoc plan :name "Draft" :blueprints ["One" "Two"] :failures "A concern.")
        original (split/split-row initial plan)
        changed (split/split-row initial p)]
    (is (= (split/eligibility initial plan) (split/eligibility initial p)))
    (is (= (get-in original [:saved :splits 0 :posteriors])
           (get-in changed [:saved :splits 0 :posteriors])))
    (is (= (get-in original [:saved :mission]) (get-in changed [:saved :mission])))
    (is (true? (get-in changed [:saved :splits 0 :accepted])))
    (is (= p (get-in changed [:saved :splits 0 :proposal])))))

(deftest exact-shares
  ;; shares, halfShares, shares_equal and ratios. The final square root
  ;; has adjacent integers that round to the same double.
  (doseq [[belief n expected] [[1/100 2 [1/10 1/10]]
                               [1/2 2 [3/4 2/3]]
                               [1/2 3 [5/6 4/5 3/4]]
                               [1/4 3 [3/4 2/3 1/2]]
                               [8/27 3 [2/3 2/3 2/3]]
                               [1/1000 2 [1001/2000 2/1001]]
                               [0 3 [0 0 0]] [1 3 [1 1 1]]
                               [1/2 0 []] [-1/3 3 [-1/3 1 1]]
                               [81129638414606681695789005144064/81129638414606699710187514626049
                                2 [9007199254740992/9007199254740993
                                   9007199254740992/9007199254740993]]]]
    (is (= expected (split/shares belief n))))
  (is (= [1 5/6 2/3 1/2] (mapv #(split/cut 1/2 3 %) (range 4))))
  (is (= [5/6 4/5] (split/ratios 1/2 3 2)))
  ;; shares_product and shares_inside.
  (doseq [belief [1/1000 1/2 1/4 8/27 9/10 17/37] n (range 1 9)]
    (let [shares (split/shares belief n)]
      (is (= n (count shares)))
      (is (= belief (reduce *' 1 shares)))
      (is (every? #(< 0 % 1) shares)))))

(deftest accepted-plan
  ;; acceptedPlan, controls, listed, unchanged and keepsGoals.
  (let [result (split/split-row initial plan)
        saved (:saved result)]
    (is (= #{} (:failed (split/eligibility initial plan))))
    (is (= [:passing-witness :passing-witness] (mapv #(get-in % [:feasibility :value]) (:parts plan))))
    (is (split/approved? plan))
    (is (split/accepts? initial plan))
    (is (= 1/100 (split/before plan)))
    (is (= 1/4 (split/after plan)))
    (is (= 1/2 (split/posterior a) (split/posterior b)))
    (is (= [{:original (:saved initial) :proposal plan :accepted true :ended false :posteriors [1/2 1/2]}]
           (get-in result [:saved :splits])))
    (is (= {"initial" #{true false} "A" #{true} "B" #{false}} (get-in saved [:mission :want-of])))
    (is (= [] (:trail saved)))
    (is (fit/distinct-goals? (:mission saved)))
    (is (split/check initial plan (edn/read-string (pr-str result))))
    (doseq [changed [(assoc-in result [:saved :splits 0 :proposal :parts 0 :share] 1/4)
                     (assoc-in result [:saved :splits 0 :proposal :parts 0 :vote :evidence :judge] "altered")
                     (assoc-in result [:saved :splits 0 :posteriors 1] 1/10)
                     (assoc-in result [:saved :mission :rows 1 :belief] 1/10)]]
      (is (false? (split/check initial plan changed))))))

(deftest cited-split
  ;; citedSplit and Verify.judgesMayDiffer. The fit is independent of
  ;; the assembly's review, which must name that exact pattern.
  (let [p (assoc-in plan [:fit 0 :judge] "fit judge")
        result (split/split-row initial p)]
    (is (= ["split" "split-v1"] (get-in p [:review :pattern]) (get-in p [:fit 0 :pattern])))
    (is (= #{} (:fitted (split/eligibility initial p))))
    (is (split/accepts? initial p))
    (is (= p (get-in result [:saved :splits 0 :proposal])))
    (is (true? (get-in result [:saved :splits 0 :accepted]))))
  (doseq [pair [nil ["split" "other-hash"]]]
    (let [proposal (assoc-in plan [:review :pattern] pair)]
      (is (= #{:pattern} (:review (split/eligibility initial proposal))))
      (is (false? (split/accepts? initial proposal))))))

(deftest refused-fits
  ;; noFit, wrongRow, outsideText, Example.refusedFits and Fitted.
  (doseq [[p reason] [[(assoc plan :fit nil :source {}) :missing]
                      [(assoc-in plan [:fit 0 :row-id] "other") :row-id]
                      [(assoc plan :text "B") :citation]
                      [(assoc-in plan [:fit 0 :fitter] "someone else") :proposer]
                      [(assoc-in plan [:fit 0 :judge] "author") :independent]
                      [(assoc-in plan [:fit 0 :square :then] #{true false :extra}) :then-covered]
                      [(assoc-in plan [:fit 0 :square :then] #{true}) :outstanding-covered]
                      [(assoc-in plan [:fit 1] :does-not) :fits]]]
    (let [result (split/split-row initial p)]
      (is (= #{reason} (:fitted (split/eligibility initial p))))
      (is (= (dissoc (:saved initial) :splits) (dissoc (:saved result) :splits)))
      (is (= [false] (mapv :accepted (get-in result [:saved :splits]))))))
  ;; A held fact can be left out of THEN, but Valid.covers still needs it.
  (let [held (assoc-in initial [:saved :mission :stated] #{false})
        proposal (assoc-in plan [:fit 0 :square :then] #{true})]
    (is (split/accepts? held proposal))
    (is (= #{:covers} (:failed (split/eligibility held (assoc-in proposal [:parts 1 :goal] #{:extra})))))))

(deftest restated-fit
  ;; Fitted does not require openQuestion. Even a negative typing of this
  ;; exact question does not prevent a split on the same pattern.
  (let [crumb (second (fixture/expected-typing
                       {:text (get-in whole [:hole :place :reading])}
                       (fixture/expected-observation assembly :inadequate ["split" "split-v1"])
                       1/10 {:kind :untyped}))
        ledger (assoc-in initial [:saved :trail] [[:typing crumb #{} :inadequate #{} #{} ""]])]
    (is (false? (fit/open-question? (first (:fit plan)) [crumb])))
    (is (split/accepts? ledger plan))))

(deftest rows-and-scores
  ;; rows, scores, secondScores, deliveredBoth, filled_iff and heldFacts.
  (let [ledger (split/split-row initial plan)
        saved (:saved ledger)
        rows [{:hole {:id "A" :place (:place example/hole)
                      :resolver {:kind :agent :identity "agent"}
                      :typing {:kind :typed :statement "Show true"}}
               :scope :in-scope :needs [] :belief 1/2}
              {:hole {:id "B" :place (:place example/hole)
                      :resolver {:kind :agent :identity "agent"}
                      :typing {:kind :typed :statement "Show false"}}
               :scope :in-scope :needs [] :belief 1/2}]
        decision (click/choose view saved)
        scores (fixture/by-action decision)]
    (is (= rows (get-in saved [:mission :rows])))
    (is (= 1/4 (click/belief saved plan)))
    (is (= #{[:attempt-fill "A"] [:attempt-fill "B"]} (:tied decision)))
    (is (= [:attempt-fill "A"] (:selected decision)))
    (is (= :valid (get-in decision [:certificate :run])))
    (doseq [id ["A" "B"]]
      (is (fixture/encloses? (:g (scores [:attempt-fill id])) (fixture/starting-score 2.088722583458065))))
    (is (fixture/encloses? (:g (scores :stop)) (fixture/starting-score 2.803360380906535)))
    ;; Lean permits either first minimiser. Use apply for both orders,
    ;; then work for the unique remaining action.
    (doseq [[i first-part last-part] [[0 a b] [1 b a]]]
      (let [half (click/apply view saved [:attempt-fill (:id first-part)] (pass first-part))
            second-choice (click/choose view half)
            remaining [:attempt-fill (:id last-part)]
            result (split/work view (assoc ledger :saved half) (pass last-part))
            done (:saved result)]
        (is (= (-> rows (assoc-in [i :belief] 9/10) (assoc-in [i :hole :typing :kind] :filled))
               (get-in half [:mission :rows])))
        (is (= 9/20 (click/belief half plan)))
        (is (false? (click/complete? half plan)))
        (is (= whole (click/parent-now half plan)))
        (is (= half (click/restored half plan)))
        (is (= remaining (:selected second-choice)))
        (is (fixture/encloses? (:g ((fixture/by-action second-choice) remaining)) (fixture/starting-score 2.088722583458065)))
        (is (= (get-in ledger [:saved :splits]) (get-in result [:saved :splits])))
        (is (click/delivered done))
        (is (click/complete? done plan))
        (is (= #{true false} (fit/facts (:mission done))))
        (is (= 81/100 (click/belief done plan)))
        (is (= (into [(-> whole (assoc :belief 81/100) (assoc-in [:hole :typing :kind] :filled))]
                     (map #(-> % (assoc :belief 9/10) (assoc-in [:hole :typing :kind] :filled)) rows))
               (get-in done [:mission :rows])))
        (is (= done (click/restored done plan)))
        (is (= (:trail done) (:trail (click/restored done plan))))))
    (is (= [:fill :fill] (mapv first (get-in (split/work view (split/work view ledger (pass a)) (pass b)) [:saved :trail]))))))

(deftest refusals
  ;; controls, adequacyOnly, unjudged and noRise.
  (let [only (assoc plan :parts [(assoc a :feasibility nil) (assoc b :feasibility nil)])
        mixed (assoc-in plan [:parts 1 :feasibility :value] :recorded-mismatch)]
    (doseq [[p after posteriors failed]
            [[(assoc plan :review nil) 1/100 [1/10 1/10] #{:review}]
             [(assoc plan :review (assoc (ballot "initial" assembly :inadequate) :pattern ["split" "split-v1"])) 1/4 [1/2 1/2] #{:review}]
             [(assoc plan :review (assoc (:review plan) :proposal "Other assembly")) 1/4 [1/2 1/2] #{:review}]
             [only 1/100 [1/10 1/10] #{:feasibility}]
             [mixed 1/164 [1/2 1/82] #{:feasibility}]]]
      (let [result (split/split-row initial p)]
        (is (= 1/100 (split/before p)))
        (is (= after (split/after p)))
        (is (= failed (:failed (split/eligibility initial p))))
        (is (false? (split/accepts? initial p)))
        (is (= (dissoc (:saved initial) :splits) (dissoc (:saved result) :splits)))
        (is (= [{:original (:saved initial) :proposal p :accepted false :ended false :posteriors posteriors}]
               (get-in result [:saved :splits])))
        (is (split/check initial p result))))
    (is (= {0 {:id "A" :failed #{:missing}} 1 {:id "B" :failed #{:missing}}}
           (:feasibility (split/eligibility initial only))))
    (is (= {1 {:id "B" :failed #{:value}}} (:feasibility (split/eligibility initial mixed))))
    (is (false? (split/approved? mixed)))))

(deftest refused-votes
  ;; Example.refusedVotes, voteOK, observedBy and selfJudged.
  (doseq [[path value reason] [[[:evidence :judge] "author" :independent]
                               [[:evidence :hole-id] "B" :hole-id]
                               [[:proposal] "Show false" :statement]
                               [[:evidence :author] "other" :author]
                               [[:evidence :judge] "" :judge]
                               [[:evidence :evidence] :author-assertion :independent]
                               [[:evidence :instrument :revision] "another" :instrument]
                               [[:evidence :value] :recorded-mismatch :value]
                               [[:pattern] ["name" "name-v1"] :pattern]]
          [location base] [[:votes [:parts 0 :vote]] [:review [:review]]]]
    (let [p (assoc-in plan (into base path) value)
          result (split/split-row initial p)
          checks (split/eligibility initial p)
          expected (if (= location :review) #{reason} {0 {:id "A" :failed #{reason}}})]
      (is (= expected (get checks location)))
      (if (and (= location :votes) (= path [:evidence :judge]))
        (do
          (is (= #{:votes :feasibility} (:failed checks)))
          (is (= {0 {:id "A" :failed #{:same-judge}}} (:feasibility checks))))
        (is (= #{location} (:failed checks))))
      (is (false? (split/approved? p)))
      (is (= (dissoc (:saved initial) :splits) (dissoc (:saved result) :splits)))
      (is (= [{:original (:saved initial) :proposal p :accepted false :ended false :posteriors [1/2 1/2]}]
             (get-in result [:saved :splits])))
      (is (split/check initial p result))))
  (let [p (-> plan (assoc-in [:parts 1 :vote :evidence :judge] "second judge")
              (assoc-in [:parts 1 :feasibility :judge] "second judge"))]
    (is (split/accepts? initial p))
    (is (true? (get-in (split/split-row initial p) [:saved :splits 0 :accepted])))))

(deftest refused-readings
  ;; Example.refusedReadings and observedBy. A self-judgment also breaks
  ;; the requirement that both readings name the same judge.
  (doseq [[path value reasons] [[[:judge] "author" #{:independent :same-judge}]
                                [[:hole-id] "B" #{:hole-id}]
                                [[:artifact-revision] "other" #{:same-revision}]
                                [[:author] "other" #{:author}]
                                [[:judge] "" #{:judge :same-judge}]
                                [[:evidence] :author-assertion #{:independent}]
                                [[:instrument :revision] "other" #{:instrument}]
                                [[:judge] "other" #{:same-judge}]]]
    (let [p (assoc-in plan (into [:parts 0 :feasibility] path) value)
          result (split/split-row initial p)
          checks (split/eligibility initial p)]
      (is (= #{:feasibility} (:failed checks)))
      (is (= {0 {:id "A" :failed reasons}} (:feasibility checks)))
      (is (false? (split/approved? p)))
      (is (= (dissoc (:saved initial) :splits) (dissoc (:saved result) :splits)))
      (is (= [{:original (:saved initial) :proposal p :accepted false :ended false :posteriors [1/2 1/2]}]
             (get-in result [:saved :splits]))))))

(deftest feasibility-controls-posterior
  ;; Part.posterior and adequacyOnly. A vote cannot change a share.
  (let [bad (assoc (ballot "B" "Show false" :inadequate) :evidence (:feasibility b))
        p (assoc-in plan [:parts 1 :vote] bad)]
    (is (= 1/2 (split/posterior (assoc b :vote bad))))
    (is (= 1/4 (split/after p)))
    (is (= {1 {:id "B" :failed #{:verdict :value}}} (:votes (split/eligibility initial p))))
    (is (= [1/2 1/2] (get-in (split/split-row initial p) [:saved :splits 0 :posteriors]))))
  (is (= 1/10 (split/posterior (assoc b :feasibility nil))))
  (is (= 1/2 (split/posterior (assoc b :vote nil))))
  (is (= {1 {:id "B" :failed #{:missing}}}
         (:votes (split/eligibility initial (assoc-in plan [:parts 1 :vote] nil))))))

(deftest mixed-and-rise
  ;; Example.mixed, halfShares, part_moves, readings, mismatch, noRise and rise.
  (let [[ledger p] (with-parent (assoc whole :belief 1/2))
        half (assoc p :parts [(assoc a :share 3/4) (assoc b :share 2/3)])
        no :recorded-mismatch
        yes :passing-witness]
    (doseq [[av bv expected accepted]
            [[yes yes 243/266 true] [yes no 27/154 false] [no yes 9/38 false] [no no 1/22 false]]]
      (let [proposal (-> half (assoc-in [:parts 0 :feasibility :value] av)
                         (assoc-in [:parts 1 :feasibility :value] bv))
            result (split/split-row ledger proposal)]
        (is (= 1/2 (split/before proposal)))
        (is (= expected (split/after proposal)))
        (is (= (if accepted #{} #{:feasibility}) (:failed (split/eligibility ledger proposal))))
        (is (= accepted (split/approved? proposal)))
        (when (= no av bv) ;; allMismatch
          (is (<= (split/after proposal) (split/before proposal))))
        (is (= accepted (split/accepts? ledger proposal) (get-in result [:saved :splits 0 :accepted])))
        (is (= 1 (count (get-in result [:saved :splits]))))
        (when-not accepted (is (= (dissoc (:saved ledger) :splits) (dissoc (:saved result) :splits))))
        (doseq [part (:parts proposal)]
          (is ((if (= yes (get-in part [:feasibility :value])) > <)
               (split/posterior part) (:share part))))))
    ;; Valid.allocation. The product alone cannot identify the shares.
    (doseq [[x y] [[2/3 3/4] [1/2 1]]]
      (let [wrong (assoc p :parts [(assoc a :share x) (assoc b :share y)])]
        (is (= #{:allocation} (:failed (split/eligibility ledger wrong))))
        (is (false? (split/accepts? ledger wrong)))
        (is (= (dissoc (:saved ledger) :splits) (dissoc (:saved (split/split-row ledger wrong)) :splits)))
        (is (= [false] (mapv :accepted (get-in (split/split-row ledger wrong) [:saved :splits])))))))
  (doseq [endpoint [0 1]]
    (let [[ledger p] (with-parent (assoc whole :belief endpoint))
          proposal (assoc p :parts [(assoc a :share endpoint) (assoc b :share endpoint)])]
      (is (= #{} (:failed (split/eligibility ledger proposal))))
      (is (= endpoint (split/before proposal) (split/after proposal)))
      (is (false? (split/accepts? ledger proposal)))
      (is (= false (get-in (split/split-row ledger proposal) [:saved :splits 0 :accepted]))))))

(deftest one-negative-reading
  ;; mismatch. Two passes give 1/2 each, and one mismatch gives 1/82.
  ;; The product rises but the negative reading still refuses the split.
  (let [[ledger p] (with-parent (assoc whole :belief 1/1000))
        c (part "C" "Show another fact" #{:extra} 1/10)
        proposal (assoc p :parts [a b (assoc-in c [:feasibility :value] :recorded-mismatch)])]
    (is (= 1/1000 (split/before proposal)))
    (is (= 1/328 (split/after proposal)))
    (is (false? (split/approved? proposal)))
    (is (= {2 {:id "C" :failed #{:value}}} (:feasibility (split/eligibility ledger proposal))))
    (is (false? (get-in (split/split-row ledger proposal) [:saved :splits 0 :accepted])))))

(deftest retry
  ;; Example.retry. The parent stays available, the rejected ids do not.
  (let [[ledger p] (with-parent (assoc whole :belief 1/50))
        first-plan (assoc p :parts [(assoc a :share 51/100 :feasibility (assoc fixture/mismatch :cost :low :hole-id "A"))
                                    (assoc b :share 2/51)])
        restated (assoc p :parts [(part "C" "Prove true directly" #{true} 51/100)
                                  (part "D" "Show false" #{false} 2/51)])
        rejected (split/split-row ledger first-plan)
        result (split/split-row rejected restated)]
    (is (= 1/50 (split/before first-plan)))
    (is (= 153/5494 (split/after first-plan)))
    (is (< (split/before first-plan) (split/after first-plan)))
    (is (false? (split/accepts? ledger first-plan)))
    (is (= (dissoc (:saved ledger) :splits) (dissoc (:saved rejected) :splits)))
    (is (= [{:original (:saved ledger) :proposal first-plan :accepted false :ended false :posteriors [17/164 18/67]}]
           (get-in rejected [:saved :splits])))
    (is (= ["initial" "initial" "A" "B"] (split/used rejected)))
    (is (= 4131/17018 (split/after restated)))
    (is (split/accepts? rejected restated))
    (is (= [false true] (mapv :accepted (get-in result [:saved :splits]))))
    (is (= [459/508 18/67] (get-in result [:saved :splits 1 :posteriors])))
    (is (= ["C" "D"] (mapv #(get-in % [:hole :id]) (get-in result [:saved :mission :rows]))))
    (is (= #{"initial" "A" "B" "C" "D"} (set (split/used result))))))

(deftest valid-conditions
  ;; Valid. An extra fact can be shared, but equal goals cannot be repeated.
  (let [other (assoc-in whole [:hole :id] "other")
        [aside aside-plan] (with-parent (assoc whole :scope :set-aside))
        [untyped untyped-plan] (with-parent (assoc-in whole [:hole :typing] {:kind :untyped}))
        [absent absent-plan] (with-parent (assoc whole :belief nil))]
    (doseq [[ledger p reason]
            [[aside aside-plan :available]
             [untyped untyped-plan :typed]
             [absent absent-plan :prior]
             [initial (-> plan (assoc :assembly "") (assoc-in [:review :proposal] "")) :assembly]
             [initial (-> plan (assoc :proposer "") (assoc-in [:fit 0 :fitter] "") (assoc-in [:review :evidence :author] "")
                          (assoc-in [:parts 0 :vote :evidence :author] "")
                          (assoc-in [:parts 1 :vote :evidence :author] "")
                          (assoc-in [:parts 0 :feasibility :author] "")
                          (assoc-in [:parts 1 :feasibility :author] "")) :proposer]
             [(update-in initial [:saved :mission :rows] conj whole) plan :unique]
             [(assoc-in initial [:saved :mission :want-of "initial"] #{true :extra})
              (assoc plan :parts [(assoc a :share 1/100 :goal #{true :extra :more})]) :size]
             [initial (-> plan (assoc-in [:parts 1 :id] "A") (assoc-in [:parts 1 :vote :evidence :hole-id] "A")
                          (assoc-in [:parts 1 :feasibility :hole-id] "A")) :ids]
             [initial (assoc plan :parts [(assoc a :goal #{true false :extra})
                                          (assoc b :goal #{true false :extra})]) :distinct]
             [initial (assoc-in plan [:parts 1 :goal] #{:other}) :covers]
             [(-> initial (update-in [:saved :mission :rows] conj other)
                  (assoc-in [:saved :mission :want-of "other"] #{true})) plan :parts]]]
      (is (= (cond-> #{reason}
               (#{:available :proposer :size :covers} reason) (conj :fitted)
               (= :distinct reason) (conj :names))
             (:failed (split/eligibility ledger p))))
      (is (= (dissoc (:saved ledger) :splits) (dissoc (:saved (split/split-row ledger p)) :splits)))))
  (let [proposal (assoc-in plan [:parts 0 :goal] #{true false :new})]
    (is (split/accepts? initial proposal))))

(deftest part-conditions
  ;; Valid.parts and reserved. The operator restriction applies to children.
  (let [[ledger p] (with-parent (assoc-in whole [:hole :resolver] {:kind :operator}))]
    (doseq [[part reasons] [[(assoc a :id "") #{:id}]
                            [(assoc a :id "initial") #{:used}]
                            [(assoc a :statement "") #{:statement}]
                            [(assoc a :share -1/10) #{:lower-bound}]
                            [(assoc a :share 2) #{:upper-bound}]
                            [(assoc a :goal #{}) #{:goal}]
                            [(assoc a :goal #{true false}) #{:current-goal}]]]
      (is (= {0 {:id (:id part) :failed reasons}}
             (:parts (split/eligibility initial (assoc-in plan [:parts 0] part))))))
    (is (= #{:resolver} (get-in (split/eligibility ledger p) [:parts 0 :failed])))
    (let [reserved (update p :parts #(mapv (fn [part] (assoc part :resolver {:kind :operator})) %))]
      (is (split/accepts? ledger reserved))
      (is (= [{:kind :operator} {:kind :operator}]
             (mapv #(get-in % [:hole :resolver])
                   (get-in (split/split-row ledger reserved) [:saved :mission :rows])))))))

(deftest malformed
  ;; Proposal versus Valid. A malformed carrier adds no Entry.
  (doseq [bad [nil (dissoc plan :review) (assoc plan :extra 1)
               (assoc-in plan [:parts 0 :share] 0.1)
               (dissoc plan :text) (dissoc plan :fit)
               (assoc-in plan [:fit 0 :verdict] :fits)
               (assoc-in plan [:fit 1] click/fit-yes)
               (update-in plan [:parts 0] dissoc :needs)
               (assoc-in plan [:parts 0 :needs] nil)
               (assoc-in plan [:parts 0 :needs] '("A"))
               (assoc-in plan [:parts 0 :needs] [1])
               (update-in plan [:parts 0] dissoc :built)
               (assoc-in plan [:parts 0 :built] ["q" {}])
               (assoc-in plan [:parts 0 :built] (pass a))
               (update-in plan [:parts 0] dissoc :feasibility)
               (assoc-in plan [:parts 0 :feasibility] :adequate)
               (assoc plan :review fixture/pass)
               (assoc-in plan [:parts 0 :vote] :other)
               (assoc-in plan [:parts 0 :vote] :adequate)
               (assoc-in plan [:parts 0 :vote] :inadequate)
               (update-in plan [:parts 0 :vote] dissoc :pattern)
               (assoc-in plan [:parts 0 :vote :extra] 1)
               (assoc-in plan [:parts 0 :vote :pattern] ["bad"])
               (assoc-in plan [:parts 0 :vote :evidence :extra] 1)
               (assoc-in plan [:parts 0 :vote :verdict] :unknown)
               (assoc-in plan [:parts 0 :goal] [true])
               (assoc-in plan [:parent :hole :typing] {:kind :typed})
               (assoc-in plan [:parent :hole :place :reading] {})
               (assoc-in plan [:review :evidence :evidence] :other)]]
    (is (= {:error :invalid-proposal} (split/eligibility initial bad)))
    (is (= (assoc initial :error :invalid-proposal) (split/split-row initial bad))))
  (is (= (assoc initial :error :invalid-verdict) (split/work view initial [:fill])))
  (with-redefs [click/choose (constantly {:build-error :uncertified :saved (:saved initial)})]
    (is (= (assoc initial :build-error :uncertified) (split/work view initial :nothing)))))

(deftest history
  ;; mentioned, used, rejected and ancestor. A refusal reserves A and B
  ;; even though no child is installed.
  (let [rejected (split/split-row initial (assoc plan :review nil))
        trail [[:typing example/accepted #{} :adequate #{} #{} ""]
               [:fill "old" (assoc fixture/pass :hole-id "spent") 1/2 9/10 [] nil]
               [:rejected [:attempt-fill "asked"] :wrong-row (pass a)]
               [:rejected [:fit-row "chosen"] :wrong-row [:fit {:row "initial"} :fits]]
               [:rejected :stop :wrong-action :nothing]]
        history (assoc-in initial [:saved :trail] trail)]
    (is (= ["initial" "initial" "A" "B"] (split/used rejected)))
    (is (= ["initial" "initial" "initial" "initial" "spent" "asked" "A" "chosen" "initial"]
           (split/used history)))
    (is (= #{:used} (get-in (split/eligibility rejected plan) [:parts 1 :failed])))
    (is (= #{:used} (get-in (split/eligibility history (assoc-in plan [:parts 0 :id] "spent"))
                            [:parts 0 :failed])))
    (is (false? (split/ancestor? rejected "initial" "A")))
    (is (false? (split/ancestor? rejected "initial" "initial")))))

(deftest mentioned-answers
  ;; mentioned and used. A rejected batch reserves both the action's
  ;; target and all named rows even when none is currently in the ledger.
  (let [p (dissoc example/pattern :statement :verdict)
        note (click/note p "statement")
        cited (click/citation p)
        rejected (click/apply view (:saved initial) [:fit-row "asked"]
                              [:fit [[p "statement" click/fit-yes]]])]
    (is (= ["asked" "initial"] (split/mentioned (peek (:trail rejected)))))
    (is (= ["initial" "asked" "initial"] (split/used (assoc initial :saved rejected))))
    (doseq [[entry expected] [[[:fitted note :fits] ["initial"]]
                              [[:written {:row "write" :text-hash "hash" :patterns [[["p" "h"] "writer"]]}] ["write"]]
                              [[:none-fits {:row "none"}] ["none"]]
                              [[:rejected [:type-hole "t" ["a" "hash"]] :refused-before
                                [:typing cited "s" "writer" "judge" "c" :adequate #{} "words"]] ["t" "initial"]]
                              [[:rejected :stop :wrong-action [:supply [cited]]] ["initial"]]
                              [[:rejected [:fit-row "r"] :wrong-action
                                [:batch [[note :fits] [(assoc note :row "b") :does-not]]]]
                               ["r" "initial" "b"]]
                              [[:rejected [:fit-row "r"] :wrong-action
                                [:typing cited "s" "a" "b" "c" :adequate #{} ""]] ["r" "initial"]]]]
      (is (= expected (split/mentioned entry))))))

(deftest row-order
  ;; agreesWithSplit, unchanged and keepsGoals.
  (let [left (assoc-in whole [:hole :id] "left")
        right (assoc-in whole [:hole :id] "right")
        ledger (-> initial
                   (assoc-in [:saved :mission :rows] [left whole right])
                   (assoc-in [:saved :mission :want-of "left"] #{:left})
                   (assoc-in [:saved :mission :want-of "right"] #{:right}))
        mission (get-in (split/split-row ledger plan) [:saved :mission])]
    (is (= ["left" "A" "B" "right"] (mapv #(get-in % [:hole :id]) (:rows mission))))
    (is (= [left right] [(first (:rows mission)) (last (:rows mission))]))
    (is (= #{:left} (get-in mission [:want-of "left"])))
    (is (= #{:right} (get-in mission [:want-of "right"])))
    (is (fit/distinct-goals? mission))))

(deftest new-part-statement-fault
  ;; typingOnFault starts at 1/2 when the installed part has no typing entry.
  (let [installed (:saved (split/split-row initial plan))
        row (get-in installed [:mission :rows 0])
        failure (assoc fixture/mismatch :hole-id "A" :artifact-revision "fill")
        review {:rebuttal nil :diagnosis {:fault :statement :judge "judge" :receipt "fault" :words ""}}
        result (click/apply view installed [:attempt-fill "A"] [:fill "Show true" failure [] review])]
    (is (= 1/2 (click/typing-belief installed "A")))
    (is (= 1/10 (click/typing-belief result "A")))
    (is (= 1/10 (get-in result [:trail 0 6 :typing-after])))
    (is (= "" (split/source-text result row "" [:reason 0])))))

(deftest stable-work
  ;; install_unique, claim, Stable, preserves, work_step, work_list and
  ;; part_statements. A rejected verdict leaves A first. A mismatch on A
  ;; lowers its belief to 1/10, so the passing fill goes to B.
  (let [installed (split/split-row initial plan)
        rejected (split/work view installed (pass b))
        failed (split/work view rejected [:fill "Show true" (assoc fixture/mismatch :hole-id "A" :artifact-revision "fill") [] nil])
        passed (split/work view failed (pass b))
        rows #(get-in % [:saved :mission :rows])
        [row-a row-b] (rows installed)]
    (is (= (rows installed) (rows rejected)))
    ;; Example.afterMismatch and freshWins.
    (is (= [(assoc row-a :belief 1/10) row-b] (rows failed)))
    (is (= [:attempt-fill "B"] (:selected (click/choose view (:saved failed)))))
    (is (= [(assoc row-a :belief 1/10)
            (-> row-b (assoc :belief 9/10) (assoc-in [:hole :typing :kind] :filled))]
           (rows passed)))
    (is (= [:rejected :fill :fill] (mapv first (get-in passed [:saved :trail]))))
    (doseq [ledger [installed rejected failed passed]]
      (let [ids (mapv #(get-in % [:hole :id]) (rows ledger))]
        (is (= ["A" "B"] ids))
        (is (apply distinct? ids))
        (is (= ["Show true" "Show false"] (mapv #(get-in % [:hole :typing :statement]) (rows ledger))))
        (is (= (get-in installed [:saved :splits]) (get-in ledger [:saved :splits])))))
    ;; The new name belongs to X. The last part needs X to give A's goal.
    (let [x (part "X" "Show the lemma" #{:extra} 11/20)
          y (assoc (part "Y" "Show true" #{true} 2/11) :needs ["X"])
          inner (plan-for (first (rows passed)) assembly #{true} [x y])
          nested (split/split-row passed inner)
          ids (mapv #(get-in % [:hole :id]) (rows nested))]
      (is (= [true true] (mapv :accepted (get-in nested [:saved :splits]))))
      (is (= ["X" "Y" "B"] ids))
      (is (apply distinct? ids))
      (is (= (second (rows passed)) (last (rows nested)))))))

;; LifecycleNestedSplit.Nested.root, start, outer and inner.
(def nested-start (assoc-in initial [:saved :mission :want-of "initial"] #{0 1 2}))
(def nested-a (part "A" "A" #{0 1} 1/10))
(def nested-b (part "B" "B" #{2} 1/10))
(def nested-x (part "X" "X" #{0} 3/4))
(def nested-y (part "Y" "Y" #{1} 2/3))
(def outer-plan (plan-for whole "Combine the facts" #{0 1 2} [nested-a nested-b]))
(def nested-a-row (-> whole (assoc :belief 1/2)
                      (assoc-in [:hole :id] "A")
                      (assoc-in [:hole :typing :statement] "A")))
(def nested-b-row (-> nested-a-row (assoc-in [:hole :id] "B")
                      (assoc-in [:hole :typing :statement] "B")))
(def inner-plan (plan-for nested-a-row "Combine the facts" #{0 1} [nested-x nested-y]))

(defn- parent-prior [saved id]
  (click/prior saved [:attempt-fill id]))

(defn- check-entry [ledger n id expected filled?]
  ;; read_filled_iff and product. The suffix after n supplies the parts.
  (let [entry (nth (get-in ledger [:saved :splits]) n)
        before (split/at-entry ledger n)
        view (split/roll entry before)
        parent (first (filter #(= id (get-in % [:hole :id])) (get-in view [:mission :rows])))]
    ;; read_filled_iff assumes absence. A parent already present need
    ;; not be first, and rolling its entry must leave the table alone.
    (if (click/absent? before (:proposal entry))
      (is (= parent (first (get-in view [:mission :rows]))))
      (is (= before view)))
    (is (= filled? (fit/filled? parent) (click/complete? before (:proposal entry))))
    (is (= expected (:belief parent) (parent-prior view id)
           (click/belief before (:proposal entry))))
    (is (= (:splits (:saved ledger)) (:splits view)))
    (is (= (:trail (:saved ledger)) (:trail view)))))

(deftest nested-readings
  ;; Nested.first, oneRows, second, rows, choices, scores, order, stages
  ;; and parentsFilled. Every decision is from the active click trial.
  (let [one (split/split-row nested-start outer-plan)
        two (split/split-row one inner-plan)
        saved (:saved two)
        d1 (click/choose view saved)
        first-click (split/work view two (pass nested-x))
        d2 (click/choose view (:saved first-click))
        second-click (split/work view first-click (pass nested-y))
        d3 (click/choose view (:saved second-click))
        end-step (split/work view second-click (pass nested-b))
        first-scores (fixture/by-action d1)
        ;; Nested.sx and sy. Subtract .9 log(.9) + .1 log(.1) from
        ;; 61/70 log(2013/560) + 9/70 log(297/70) and
        ;; 163/190 log(5379/1520) + 27/190 log(891/190).
        sx (fixture/starting-score 1.6258437623532547)
        sy (fixture/starting-score 1.6288817617490523)]
    (is (split/accepts? nested-start outer-plan))
    (is (split/accepts? one inner-plan))
    (is (= [true true] (mapv :accepted (get-in two [:saved :splits]))))
    (is (= [nested-a-row nested-b-row] (get-in one [:saved :mission :rows])))
    (is (= {"initial" #{0 1 2} "A" #{0 1} "B" #{2}} (get-in one [:saved :mission :want-of])))
    (is (= [["X" "X" 27/28] ["Y" "Y" 18/19] ["B" "B" 1/2]]
           (mapv #(vector (get-in % [:hole :id]) (get-in % [:hole :typing :statement]) (:belief %))
                 (get-in saved [:mission :rows]))))
    (is (= {"initial" #{0 1 2} "A" #{0 1} "B" #{2} "X" #{0} "Y" #{1}}
           (get-in saved [:mission :want-of])))
    (is (= #{} (get-in saved [:mission :stated])))
    (is (= [[:attempt-fill "X"] [:attempt-fill "Y"] [:attempt-fill "B"]]
           (mapv :selected [d1 d2 d3])))
    ;; Nested.oldFirst. The reply for Y is rejected with a trail entry.
    (let [wrong (:saved (split/work view two (pass nested-y)))]
      (is (= (:mission saved) (:mission wrong)))
      (is (= (conj (:trail saved) [:rejected [:attempt-fill "X"] :wrong-row (pass nested-y)]) (:trail wrong))))
    (is (= [:valid :valid :valid] (mapv #(get-in % [:certificate :run]) [d1 d2 d3])))
    (doseq [[action expected] [[[:attempt-fill "Y"] sy] [[:attempt-fill "X"] sx]
                               [[:attempt-fill "B"] (fixture/starting-score 2.088722583458065)] [:stop (fixture/starting-score 2.803360380906535)]]]
      (is (fixture/encloses? (:g (first-scores action)) expected)))
    (let [[x y b stop] (mapv #(:g (first-scores %))
                             [[:attempt-fill "X"] [:attempt-fill "Y"] [:attempt-fill "B"] :stop])]
      (is (< (:hi x) (:lo y) (:hi y) (:lo b) (:hi b) (:lo stop))))
    (is (= (:saved nested-start) (split/read-all nested-start)))
    (is (= 1/100 (parent-prior (split/read-all nested-start) "initial")))
    (is (= (:saved one) (split/at-entry one 0)))
    (check-entry one 0 "initial" 1/4 false)
    ;; nestedProduct. Each entry is tested against its own suffix.
    ;; Completed parents and their parts remain in the table.
    (doseq [[ledger root-value inner-value inner-filled? outer-filled?]
            [[two 243/532 243/266 false false]
             [first-click 2187/4636 2187/2318 false false]
             [second-click 19683/39772 19683/19886 true false]
             [end-step 177147/198860 19683/19886 true true]]]
      (let [view (split/read-all ledger)
            inner-view (split/at-entry ledger 0)]
        (is (= (:saved ledger) (split/at-entry ledger 1)))
        (check-entry ledger 1 "A" inner-value inner-filled?)
        (check-entry ledger 0 "initial" root-value outer-filled?)
        (is (= root-value (parent-prior view "initial")))
        (is (= inner-value (parent-prior inner-view "A")))
        (is (= root-value (* inner-value (parent-prior inner-view "B"))))
        (is (= inner-value (* (parent-prior (:saved ledger) "X")
                              (parent-prior (:saved ledger) "Y"))))))
    (is (= ["initial" "A" "X" "Y" "B"]
           (mapv #(get-in % [:hole :id]) (get-in (split/read-all two) [:mission :rows]))))
    (is (= ["initial" "A" "X" "Y" "B"]
           (mapv #(get-in % [:hole :id]) (get-in (split/read-all second-click) [:mission :rows]))))
    (is (click/delivered (:saved end-step)))
    (is (= ["A" "X" "Y" "B"]
           (mapv #(get-in % [:hole :id]) (get-in second-click [:saved :mission :rows]))))
    (is (= [19683/19886 243/244 162/163 1/2]
           (mapv :belief (get-in second-click [:saved :mission :rows]))))
    (is (= ["initial" "A" "X" "Y" "B"]
           (mapv #(get-in % [:hole :id]) (get-in end-step [:saved :mission :rows]))))
    (is (= [177147/198860 19683/19886 243/244 162/163 9/10]
           (mapv :belief (get-in end-step [:saved :mission :rows]))))
    (is (= (:saved end-step) (split/read-all end-step) (split/at-entry end-step 0)))
    ;; The view cannot change the active ledger or the next choice.
    (let [original (edn/read-string (pr-str two))]
      (split/read-all two)
      (is (= original two))
      (is (= d1 (click/choose view (:saved two))))
      (is (= first-click (split/work view two (pass nested-x)))))))

(deftest rejected-between-splits
  ;; roll on a refusal is identity. V-LEAN-67 answer 7 gives no theorem
  ;; for this history as a whole. The refusal reserves fresh U and V.
  (let [one (split/split-row nested-start outer-plan)
        proposal (assoc inner-plan :review nil
                        :parts [(part "U" "U" #{0} 3/4) (part "V" "V" #{1} 2/3)])
        refused (split/split-row one proposal)
        two (split/split-row refused inner-plan)]
    (is (= [true false true] (mapv :accepted (get-in two [:saved :splits]))))
    (is (= (dissoc (split/read-all one) :splits) (dissoc (split/read-all refused) :splits)))
    (is (= (:saved one) (get-in refused [:saved :splits 1 :original])))
    (is (= (:saved refused) (get-in two [:saved :splits 2 :original])))
    (doseq [[ledger expected] (map vector (reductions (partial split/work view) two (map pass [nested-x nested-y nested-b]))
                                   [243/532 2187/4636 19683/39772 177147/198860])]
      (let [before (split/at-entry ledger 1)]
        (is (= before (split/roll (second (get-in ledger [:saved :splits])) before)
               (split/at-entry ledger 0)))
        (is (= expected (parent-prior (split/read-all ledger) "initial")))))))

(deftest open-parent-settled-by-coverage
  ;; V-LEAN-67 answer 6. The click chooses X first. Prepare X and B
  ;; filled with apply. This exercises the reader on a supplied state.
  (let [one (split/split-row (assoc-in nested-start [:saved :mission :stated] #{3}) outer-plan)
        x (assoc nested-x :goal #{0 1 3})
        y (assoc nested-y :goal #{4})
        inner (assoc inner-plan :parts [x y])
        two (split/split-row one inner)
        saved (:saved two)
        prepared (click/apply view (click/apply view saved [:attempt-fill "X"] (pass x))
                              [:attempt-fill "B"] (pass nested-b))
        ledger (assoc two :saved prepared)
        middle (split/at-entry ledger 0)
        view (split/read-all ledger)]
    (is (= [true true] (mapv :accepted (get-in two [:saved :splits]))))
    (is (= [:attempt-fill "X"] (:selected (click/choose view saved))))
    (is (= #{0 1 2 3} (click/finish prepared)))
    (is (false? (click/delivered prepared)))
    (is (false? (click/complete? prepared inner)))
    (is (= :typed (get-in middle [:mission :rows 0 :hole :typing :kind])))
    (is (click/settled? middle (first (get-in middle [:mission :rows]))))
    (is (click/complete? middle outer-plan))
    (is (= ["initial" "A" "X" "Y" "B"] (mapv #(get-in % [:hole :id]) (get-in view [:mission :rows]))))
    (is (fit/filled? (first (get-in view [:mission :rows]))))
    (is (= [[:attempt-fill "Y"] :stop] (click/actions view prepared)))))

(deftest nested
  ;; The final fill restores A and then its parent in the same move.
  (let [ledger (assoc-in initial [:saved :mission :want-of "initial"] #{0 1 2})
        outer (plan-for whole assembly #{0 1 2} [(assoc a :goal #{0 1}) (assoc b :goal #{2})])
        first-split (split/split-row ledger outer)
        x (part "X" "Show true" #{0} 3/4)
        y (part "Y" "Show false" #{1} 2/3)
        inner (plan-for (get-in first-split [:saved :mission :rows 0]) assembly #{0 1} [x y])
        nested (split/split-row first-split inner)
        state (:saved nested)
        deeper (plan-for (first (get-in state [:mission :rows])) assembly #{0} [(part "K" "Show true" #{0 1 2} 55/56)
                              (part "L" "Show false" #{3} 54/55)])
        ;; An arbitrary ledger can retain a refused proposal naming A.
        ;; Keep the same active rows to isolate the ancestry condition.
        refused (split/split-row ledger (assoc outer :review nil))
        rejected-edge (assoc-in nested [:saved :splits 0] (first (get-in refused [:saved :splits])))]
    (is (= [true true] (mapv :accepted (get-in nested [:saved :splits]))))
    (is (= [27/28 18/19 1/2] (mapv :belief (get-in state [:mission :rows]))))
    (is (split/ancestor? nested "initial" "X"))
    (is (false? (split/ancestor? nested "X" "initial")))
    (is (= #{:ancestor-goal} (get-in (split/eligibility nested deeper) [:parts 0 :failed])))
    (is (false? (split/ancestor? rejected-edge "initial" "X")))
    (is (= #{} (:failed (split/eligibility rejected-edge deeper))))
    (let [done (reduce (fn [s part] (click/apply view s [:attempt-fill (:id part)] (pass part)))
                       state [x y (second (:parts outer))])]
      (is (click/delivered done))
      (is (click/complete? done inner))
      (is (click/complete? done outer))
      (is (= 177147/198860 (click/belief done outer)))
      (is (= (first (get-in done [:mission :rows])) (click/parent-now done outer)))
      (is (= done (click/restored done outer))))))

(deftest settled-part
  ;; LifecycleSplit.complete, parentNow, filled_iff and heldFacts.
  ;; The V-LEAN-62 example now uses the ordered shares for 1/1000.
  ;; A moves from 1001/2000 to 1001/1112, then to 3003/3040.
  ;; B stays at 2/113, giving the restored product 3003/171760.
  (let [parent (assoc whole :belief 1/1000)
        ;; A set-aside row already names 1 without holding it. A and B
        ;; can therefore share it without introducing a duplicate new name.
        other-row (-> whole (assoc :scope :set-aside) (assoc-in [:hole :id] "aside"))
        ledger (-> initial
                   (assoc-in [:saved :mission :rows] [parent other-row])
                   (assoc-in [:saved :mission :want-of] {"initial" #{0} "aside" #{1 2}}))
        proposal (plan-for parent assembly #{0} [(assoc a :goal #{0 1} :share 1001/2000) (assoc b :goal #{1} :share 2/1001)])
        installed (split/split-row ledger proposal)
        done (:saved (split/work view installed (pass a)))
        other (get-in done [:mission :rows 2])
        aside (assoc-in done [:mission :rows 2 :scope] :set-aside)]
    (is (= 1/1000 (split/before proposal)))
    (is (= 1001/62828 (split/after proposal)))
    (is (= [1001/1112 2/113] (get-in installed [:saved :splits 0 :posteriors])))
    (is (= [3003/171760 3003/3040 2/113 1/100] (mapv :belief (get-in done [:mission :rows]))))
    (is (= :typed (get-in other [:hole :typing :kind])))
    (is (click/settled? done other))
    (is (= {1 ["A"]} (click/sources done other)))
    (is (= #{0 1} (click/finish done)))
    (is (click/delivered done))
    (is (click/complete? done proposal))
    (is (= 3003/171760 (click/belief done proposal)))
    (is (= (click/restored done proposal) (split/read-all (assoc installed :saved done))))
    (is (= (-> parent (assoc :belief 3003/171760) (assoc-in [:hole :typing :kind] :filled))
           (first (get-in (click/restored done proposal) [:mission :rows]))))
    (is (click/settled? aside (get-in aside [:mission :rows 2])))
    (is (false? (click/complete? aside proposal)))
    (is (= parent (click/parent-now aside proposal)))))

(defn- built-part [part]
  (assoc part :built [(:statement part) (assoc fixture/pass :cost :low :hole-id (:id part)
                                              :author "worker" :artifact-revision "built")]))

(deftest partial-delivery
  ;; builtFacts, builtIdle, openSibling, acceptedCases, startingRows,
  ;; startingGoals, starts, partialDelivery and Verify.sameAsClick.
  (let [ready (built-part a)
        partial (assoc plan :parts [ready b])
        installed (split/split-row initial partial)
        saved (:saved installed)
        after (:saved (split/work view installed (pass b)))
        row-a {:hole {:id "A" :place (:place example/hole) :resolver {:kind :agent :identity "agent"}
                      :typing {:kind :filled :statement "Show true"}}
               :scope :in-scope :needs [] :belief 9/10}
        row-b {:hole {:id "B" :place (:place example/hole) :resolver {:kind :agent :identity "agent"}
                      :typing {:kind :typed :statement "Show false"}}
               :scope :in-scope :needs [] :belief 1/2}
        single (-> saved (assoc :splits []) (assoc-in [:mission :rows] [(-> row-a (assoc :belief 1/2)
                                                          (assoc-in [:hole :typing :kind] :typed))]))
        built-evidence (dissoc (second (:built ready)) :cost)
        clicked (:saved (click/click view single [:fill (first (:built ready)) built-evidence [] nil]))]
    (is (split/accepts? initial partial))
    (is (= 1/100 (split/before partial)))
    (is (= 1/4 (split/after partial)))
    (is (= [1/2 1/2] (get-in installed [:saved :splits 0 :posteriors])))
    (is (= [row-a row-b] (get-in saved [:mission :rows])))
    (is (= row-a (split/child partial ready) (get-in clicked [:mission :rows 0])))
    (is (= [[:fill "Show true" built-evidence 1/2 9/10 [] nil]] (:trail clicked)))
    (is (= {"initial" #{true false} "A" #{true} "B" #{false}} (get-in saved [:mission :want-of])))
    (is (= #{} (get-in saved [:mission :stated])))
    (is (= #{true} (click/finish saved)))
    (is (= [] (:trail saved)))
    (is (= [[:attempt-fill "B"] :stop] (click/actions view saved)))
    (is (= [:attempt-fill "B"] (:selected (click/choose view saved))))
    (is (= 9/20 (click/belief saved partial)))
    (is (= 81/100 (click/belief after partial)))
    (is (click/delivered after))
    (is (= [(-> whole (assoc :belief 81/100) (assoc-in [:hole :typing :kind] :filled))
            row-a (-> row-b (assoc :belief 9/10) (assoc-in [:hole :typing :kind] :filled))]
           (get-in after [:mission :rows])))
    (is (= [[:fill "Show false" (assoc (dissoc (:feasibility b) :cost) :artifact-revision "fill") 1/2 9/10 [] nil]] (:trail after)))
    (is (split/check initial partial (edn/read-string (pr-str installed))))))

(deftest refused-builds
  ;; BuiltOK, badBuild and refusesBuiltMismatch.
  (let [partial (assoc-in plan [:parts 0] (built-part a))]
    (doseq [[path value reason] [[[:resolver] {:kind :operator} :resolver]
                                 [[:built 0] "Other statement" :statement]
                                 [[:built 1 :hole-id] "B" :hole-id]
                                 [[:built 1 :judge] "worker" :independent]
                                 [[:built 1 :instrument :revision] "other" :instrument]
                                 [[:built 1 :value] :recorded-mismatch :value]]]
      (let [p (assoc-in partial (into [:parts 0] path) value)
            result (split/split-row initial p)]
        (is (= #{:built} (:failed (split/eligibility initial p))))
        (is (= {0 {:id "A" :failed #{reason}}} (:built (split/eligibility initial p))))
        (is (= (dissoc (:saved initial) :splits) (dissoc (:saved result) :splits)))
        (is (= [false] (mapv :accepted (get-in result [:saved :splits]))))
        (is (= [1/2 1/2] (get-in result [:saved :splits 0 :posteriors])))))))

(deftest reserved-stop
  ;; acceptedCases, starts and reservedStop.
  (let [reserved (assoc-in plan [:parts 1 :resolver] {:kind :operator})
        installed (split/split-row initial reserved)
        saved (:saved installed)
        after (:saved (split/work view installed (pass a)))]
    (is (split/accepts? initial reserved))
    (is (= [[:attempt-fill "A"] :stop] (click/actions view saved)))
    (is (= [:attempt-fill "A"] (:selected (click/choose view saved))))
    (is (= {:kind :operator} (get-in after [:mission :rows 1 :hole :resolver])))
    (is (= [9/10 1/2] (mapv :belief (get-in after [:mission :rows]))))
    (is (false? (click/delivered after)))
    (is (= :stop (:selected (click/choose view after))))
    (is (= after (:saved (click/click view after :nothing))))))

(deftest refuses-repeated
  ;; Example.reused, refusesRepeated and sameRevision. Changing only the
  ;; build revision makes the same proposal acceptable.
  (let [reused (assoc a :built [(:statement a) (assoc (:feasibility a) :author "worker")])
        repeated (assoc-in plan [:parts 0] reused)
        different (assoc-in repeated [:parts 0 :built 1 :artifact-revision] "built")
        result (split/split-row initial repeated)
        checks (split/eligibility initial repeated)]
    (is (= #{:built} (:failed checks)))
    (is (= {0 {:id "A" :failed #{:different-revision}}} (:built checks)))
    (is (false? (split/accepts? initial repeated)))
    (is (= (dissoc (:saved initial) :splits) (dissoc (:saved result) :splits)))
    (is (= [false] (mapv :accepted (get-in result [:saved :splits]))))
    (is (split/accepts? initial different))
    (is (= :filled (get-in (split/split-row initial different) [:saved :mission :rows 0 :hole :typing :kind])))))

(def both-built (assoc plan :parts [(built-part a) (built-part b)]))

(deftest built-back
  ;; Example.bothBuilt, builtAccepted and builtBack. The feasibility
  ;; posteriors stay in the entry. The parent uses the built beliefs.
  (let [result (split/split-row initial both-built)
        saved (:saved result)
        parent (-> whole (assoc :belief 81/100) (assoc-in [:hole :typing :kind] :filled))
        parts (mapv #(split/child both-built %) (:parts both-built))
        rows (get-in saved [:mission :rows])]
    (is (split/accepts? initial both-built))
    (is (= [1/2 1/2] (get-in saved [:splits 0 :posteriors])))
    (is (= (into [parent] parts) rows))
    (is (= [81/100 9/10 9/10] (mapv :belief rows)))
    (is (every? fit/filled? rows))
    (is (= 1/4 (split/after both-built)))
    (is (= 81/100 (click/belief saved both-built)))
    (is (= saved (split/read-all result)))
    (is (click/complete? saved both-built))
    (is (= saved (:saved (click/resume fixture/revised-input nil saved))))
    (is (click/delivered saved))
    (is (= :done (:selected (click/choose view saved))))
    (is (= (:trail (:saved initial)) (:trail saved)))
    (is (= saved (:saved (click/click view saved :nothing))))
    (is (split/check initial both-built result))
    (is (false? (split/check initial both-built (assoc-in result [:saved :mission :rows] parts))))))

(deftest split-entries
  ;; splitEntries, splitOpen, planOpen, partialOpen and reservedOpen.
  (let [before (:saved initial)
        partial (assoc-in plan [:parts 0] (built-part a))
        reserved (assoc-in plan [:parts 1 :resolver] {:kind :operator})
        refused (assoc both-built :review nil)]
    (doseq [[p accepted posteriors] [[plan true [1/2 1/2]]
                                    [partial true [1/2 1/2]]
                                    [reserved true [1/2 1/2]]
                                    [both-built true [1/2 1/2]]
                                    [refused false [1/10 1/10]]]]
      (let [saved (:saved (split/split-row initial p))]
        (is (= [{:original before :proposal p :accepted accepted :ended false :posteriors posteriors}]
               (:splits saved)))
        (is (= (:trail before) (:trail saved)))
        (when-not accepted
          (is (= (dissoc saved :splits) (dissoc before :splits))))))
    (doseq [p [plan partial reserved]]
      (let [saved (:saved (split/split-row initial p))]
        (is (click/absent? saved p))
        (is (not (click/complete? saved p)))
        (is (= (mapv #(split/child p %) (:parts p)) (get-in saved [:mission :rows])))
        (is (= {"initial" #{true false} "A" #{true} "B" #{false}}
               (get-in saved [:mission :want-of])))))))

(deftest refused-split-does-not-restore
  ;; An earlier installation is complete on the supplied facts, with
  ;; the parent still absent. A refusal must not run even this entry.
  (let [open (split/split-row initial plan)
        ready (assoc-in open [:saved :mission :stated] #{true false})
        refused (assoc both-built :review nil)
        result (split/split-row ready refused)]
    (is (click/complete? (:saved ready) plan))
    (is (click/absent? (:saved ready) plan))
    (is (= (dissoc (:saved ready) :splits) (dissoc (:saved result) :splits)))
    (is (= [true false] (mapv :accepted (get-in result [:saved :splits]))))
    (is (= (:saved ready) (get-in result [:saved :splits 1 :original])))))

(deftest nested-built-back
  ;; Derived from restoreCompleted, not a separate Lean example.
  ;; B is built at 9/10. Restoring A first gives (243/244)(162/163),
  ;; then restoring initial multiplies that product by B's belief.
  (let [outer (assoc-in outer-plan [:parts 1] (built-part nested-b))
        one (split/split-row nested-start outer)
        inner (update inner-plan :parts #(mapv built-part %))
        two (split/split-row one inner)
        saved (:saved two)
        rows (get-in saved [:mission :rows])]
    (is (= ["A" "B"] (mapv #(get-in % [:hole :id]) (get-in one [:saved :mission :rows]))))
    (is (= [true true] (mapv :accepted (:splits saved))))
    (is (= (:saved one) (get-in saved [:splits 1 :original])))
    (is (= [27/28 18/19] (get-in saved [:splits 1 :posteriors])))
    (is (= ["initial" "A" "X" "Y" "B"] (mapv #(get-in % [:hole :id]) rows)))
    (is (= [177147/198860 19683/19886 243/244 162/163 9/10] (mapv :belief rows)))
    (is (every? fit/filled? rows))
    (is (= #{0 1 2} (click/finish saved)))
    (is (click/delivered saved))
    (is (split/check one inner two))))

(deftest built-parts-and-outside-needs
  ;; V-LEAN-109 §1. A built part can still lack credit. In the
  ;; converse direction, restoration rejoins an outside dependency.
  (let [outside (assoc-in whole [:hole :id] "Z")
        start (-> initial
                  (update-in [:saved :mission :rows] conj outside)
                  (assoc-in [:saved :mission :want-of "Z"] #{:z}))
        parent (assoc whole :needs ["Z"])
        waiting (assoc both-built :parent parent)
        blocked (-> start (assoc-in [:saved :mission :rows 0] parent)
                    (split/split-row waiting) :saved)
        parts (take 2 (get-in blocked [:mission :rows]))
        dependent (assoc outside :needs ["initial" "initial"])
        other (assoc-in start [:saved :mission :rows 1] dependent)
        restored (:saved (split/split-row other both-built))]
    (is (true? (get-in blocked [:splits 0 :accepted])))
    (is (= [["Z"] ["Z"]] (mapv :needs parts)))
    (is (every? fit/filled? parts))
    (is (not-any? #(click/settled? blocked %) parts))
    (is (= #{} (click/finish blocked)))
    (is (click/absent? blocked waiting))
    (is (not (click/complete? blocked waiting)))
    (is (true? (get-in restored [:splits 0 :accepted])))
    (is (= ["A" "B" "A" "B"] (:needs (split/route both-built dependent))))
    (is (= (assoc dependent :needs ["initial"]) (get-in restored [:mission :rows 3])))
    (is (= #{true false} (click/finish restored)))
    (is (every? split/names-present? [blocked restored]))))

(deftest stalled-sibling
  ;; V-LEAN-73 answer 7, Verify.stalled. The accepted split leaves a
  ;; low-belief B open. Repeated stops do not improve its belief.
  (let [[ledger p] (with-parent (assoc whole :belief 1/1000))
        proposal (assoc p :parts [(built-part (assoc a :share 1001/2000)) (assoc b :share 2/1001)])
        result (split/split-row ledger proposal)
        saved (:saved result)]
    (is (split/accepts? ledger proposal))
    (is (= 1001/62828 (split/after proposal)))
    (is (= [3003/3040 2/113] (mapv :belief (get-in saved [:mission :rows]))))
    (is (= 3003/171760 (click/belief saved proposal)))
    (is (false? (click/delivered saved)))
    (is (= [[:attempt-fill "B"] :stop] (click/actions view saved)))
    (is (= :stop (:selected (click/choose view saved))))
    (is (= result (split/work view (split/work view result :nothing) :nothing)))))

(deftest nested-built
  ;; V-LEAN-73 answer 9, Verify.Inner.immediate, nestedProduct.
  (let [one (split/split-row nested-start outer-plan)
        inner (assoc-in inner-plan [:parts 0] (built-part nested-x))
        two (split/split-row one inner)
        saved (:saved two)]
    (is (= [true true] (mapv :accepted (get-in two [:saved :splits]))))
    (is (= 2187/2318 (parent-prior (split/at-entry two 0) "A")))
    (is (= 2187/4636 (parent-prior (split/read-all two) "initial")))
    (is (= #{0} (click/finish saved)))
    (is (false? (click/complete? saved inner)))
    (is (= :typed (get-in saved [:mission :rows 1 :hole :typing :kind])))))

(deftest mentioned-assumptions
  ;; LifecycleSplit.mentioned. Reserve both the attempted row and the ids
  ;; in the answer, even when the answer was rejected.
  (let [ids ["A1" "A9" "A1"]
        accepted [:fill "proposal" fixture/pass 1/2 9/10 ids nil]
        rejected [:rejected [:attempt-fill "other"] :wrong-row
                  [:fill "proposal" fixture/pass ids nil]]]
    (is (= ["initial" "A1" "A9" "A1"] (split/mentioned accepted)))
    (is (= ["other" "initial" "A1" "A9" "A1"] (split/mentioned rejected)))))

(deftest no-later
  ;; Valid.earlier, parentNotSelf, noLater. The outside name exists,
  ;; but a part cannot take it as a need of its own.
  (let [one (split/split-row nested-start outer-plan)
        [self-ledger self-plan] (with-parent (assoc whole :needs ["initial"]))]
    (doseq [[ledger p reason] [[one (assoc-in inner-plan [:parts 0 :needs] ["X"]) :earlier]
                              [one (assoc-in inner-plan [:parts 0 :needs] ["Y"]) :earlier]
                              [one (assoc-in inner-plan [:parts 1 :needs] ["missing"]) :earlier]
                              [one (assoc-in inner-plan [:parts 1 :needs] ["B"]) :earlier]
                              [self-ledger self-plan :parent-not-self]]]
      (let [result (split/split-row ledger p)]
        (is (= #{reason} (:failed (split/eligibility ledger p))))
        (is (false? (split/accepts? ledger p)))
        (is (= (dissoc (:saved ledger) :splits) (dissoc (:saved result) :splits)))
        (is (= (conj (get-in ledger [:saved :splits])
                     {:accepted false :ended false :original (:saved ledger) :proposal p
                      :posteriors (mapv split/posterior (:parts p))})
               (get-in result [:saved :splits])))))
    ;; dangling. All existing needs must be named before the split.
    (let [[ledger p] (with-parent (assoc whole :needs ["missing"]))
          result (split/split-row ledger p)]
      (is (= #{:names-present} (:failed (split/eligibility ledger p))))
      (is (false? (get-in result [:saved :splits 0 :accepted])))
      (is (= (get-in ledger [:saved :mission]) (get-in result [:saved :mission]))))))

(deftest dangling
  (doseq [scope [:in-scope :set-aside]]
    (let [other (-> whole (assoc :scope scope :needs ["missing"])
                    (assoc-in [:hole :id] "other"))
          ledger (-> initial (update-in [:saved :mission :rows] conj other)
                     (assoc-in [:saved :mission :want-of "other"] #{:other}))]
      (is (false? (split/names-present? (:saved ledger))))
      (is (= #{:names-present} (:failed (split/eligibility ledger plan))))
      (is (false? (split/accepts? ledger plan)))
      (is (split/accepts? (assoc-in ledger [:saved :mission :rows 1 :needs] ["initial"]) plan)))))

(deftest routed-and-restored-needs
  ;; routed and restoredNeeds. eraseDups removes repeats even for
  ;; unrelated ids. Missing and explicit empty lines stay distinct.
  (let [p (assoc-in inner-plan [:parent :hole :id] "P")
        outside (assoc nested-b-row :needs ["P" "Z" "P"])
        routed (split/route p outside)]
    (is (= ["X" "Y" "Z" "X" "Y"] (:needs routed)))
    (is (= ["P" "Z"] (:needs (click/back p routed))))
    (is (= ["Z" "P" "W"] (:needs (click/back p (assoc outside :needs ["Z" "X" "Z" "Y" "W"])))))
    (doseq [line [nil []]]
      (let [r (assoc outside :needs line)]
        (is (= r (split/route p r) (click/back p r)))))
    (is (= [] (:needs (split/child (assoc-in p [:parent :needs] nil) nested-x))))))

(deftest stages-with-needs
  ;; Nested.dependentOK, installedRows, stagesWithNeeds and reverseNames.
  ;; beforeX is a menu probe. Passing fills use a fresh revision.
  (let [one (split/split-row nested-start outer-plan)
        prior (assoc-in one [:saved :mission :rows 1 :needs] ["A"])
        p (assoc-in inner-plan [:parts 1 :needs] ["X"])
        installed (split/split-row prior p)
        s (:saved installed)
        before-x (assoc-in s [:mission :rows 0 :hole :typing] {:kind :untyped})
        x [:attempt-fill "X"]
        y [:attempt-fill "Y"]
        b [:attempt-fill "B"]
        after-x (click/apply view s x (pass nested-x))
        after-y (click/apply view after-x y (pass nested-y))
        waiting-y (click/apply view s y (assoc (pass nested-y) 3 ["X"]))
        released-y (click/apply view waiting-y x (pass nested-x))
        restored (click/restored after-y p)]
    (is (split/accepts? prior p))
    (is (split/check prior p installed))
    (is (= [true true] (mapv :accepted (get-in installed [:saved :splits]))))
    (is (= [[] ["X"] ["X" "Y"]] (mapv :needs (get-in s [:mission :rows]))))
    (is (split/names-present? (:saved prior)))
    (is (split/names-present? s))
    (is (= [x y b :stop] (click/actions view s)))
    (is (= [[:fit-row "X"] :stop] (click/actions view before-x)))
    (is (= [y b :stop] (click/actions view after-x)))
    (is (= [b :stop] (click/actions view after-y)))
    (is (= [x b :stop] (click/actions view waiting-y)))
    (doseq [[state expected] [[before-x [[] [] ["Y"]]]
                              [s [[] ["X"] ["X" "Y"]]]
                              [after-x [[] [] ["Y"]]]
                              [after-y [[] [] [] []]]
                              [waiting-y [[] ["X"] ["X" "Y"]]]]]
      (is (= expected (mapv #(click/assumed state %) (get-in state [:mission :rows])))))
    (is (= #{} (click/finish waiting-y)))
    (is (= #{0 1} (click/finish released-y)))
    (is (= [243/266 2187/2318 19683/19886]
           (mapv #(click/belief % p) [s after-x after-y])))
    (is (= [[] [] ["X"] ["A"]] (mapv :needs (get-in restored [:mission :rows]))))
    (is (= after-y restored (assoc released-y :trail (:trail after-y))))
    (is (= restored (split/roll (peek (get-in installed [:saved :splits])) after-y)))
    (is (= ["X" "Y"] (get-in (split/roll (peek (get-in installed [:saved :splits])) s) [:mission :rows 3 :needs])))
    (is (= ["X"] (get-in waiting-y [:trail 0 5])))))

(deftest built-facts-wait-for-credit
  ;; builtFacts and builtIdle. A built dependent is filled immediately,
  ;; but its goal only enters finish when the open sibling settles.
  (let [p (assoc-in plan [:parts 1] (assoc (built-part b) :needs ["A"]))
        result (split/split-row initial p)
        s (:saved result)
        done (:saved (split/work view result (pass a)))]
    (is (split/accepts? initial p))
    (is (fit/filled? (get-in s [:mission :rows 1])))
    (is (= #{} (click/finish s)))
    (is (= [[:attempt-fill "A"] :stop] (click/actions view s)))
    (is (false? (click/complete? s p)))
    (is (= #{true false} (click/finish done)))
    (is (click/delivered done))
    (is (= 81/100 (click/belief done p)))
    (is (= 1 (count (:trail done))))))

(deftest nested-inherited-needs
  ;; inherited and namesAfter. The parent A already needs Z twice.
  ;; X and Y inherit both occurrences, ahead of Y's two own needs.
  (let [z (assoc-in whole [:hole :id] "Z")
        root (assoc whole :needs ["Z" "Z"])
        start (-> nested-start
                  (assoc-in [:saved :mission :rows] [z root])
                  (assoc-in [:saved :mission :want-of "Z"] #{:z}))
        outer (assoc outer-plan :parent root)
        one (split/split-row start outer)
        inner (-> inner-plan
                  (assoc :parent (get-in one [:saved :mission :rows 1]))
                  (assoc-in [:parts 1 :needs] ["X" "X"]))
        two (split/split-row one inner)
        saved (:saved two)]
    (is (= [true true] (mapv :accepted (get-in two [:saved :splits]))))
    (is (= [[] ["Z" "Z"] ["Z" "Z" "X" "X"] ["Z" "Z"]]
           (mapv :needs (get-in saved [:mission :rows]))))
    (is (every? split/names-present? [(:saved start) (:saved one) saved]))
    (is (= 243/266 (click/belief saved inner)))
    (is (= 243/532 (parent-prior (split/read-all two) "initial")))
    (is (= two (edn/read-string (pr-str two))))
    (is (= (:saved one) (get-in two [:saved :splits 1 :original])))
    (is (= inner (get-in two [:saved :splits 1 :proposal])))))

(deftest report-has-no-revision
  ;; reportHasNoRevision. A report goes through work without a revision
  ;; or another observation. mentioned reserves all ids, in order.
  (let [ledger (assoc initial :saved fixture/typed)
        after (split/work view ledger fixture/report)
        entry (peek (get-in after [:saved :trail]))
        ids ["A1" "A9" "A1"]
        reply (assoc-in fixture/report [1 :assumptions] ids)
        rejected (peek (:trail (click/apply view fixture/typed [:attempt-fill "other"] reply)))]
    (is (= (assoc ledger :saved (click/apply view fixture/typed fixture/fill fixture/report)) after))
    (is (= :not-done (first entry)))
    (is (= ["initial" "A1" "A9" "A1"] (split/mentioned (assoc-in entry [1 :assumptions] ids))))
    (is (= ["other" "initial" "A1" "A9" "A1"] (split/mentioned rejected)))))

(deftest revision-precedence
  ;; refuseRevision, uncheckedClick and refusedRevision. The initial
  ;; observation for A is also used by B in this fixture.
  (let [ledger (split/split-row initial plan)
        s (:saved ledger)
        action [:attempt-fill "A"]
        reused [:fill "Show true" (dissoc (:feasibility a) :cost) [] nil]
        expected (update s :trail conj [:rejected action :reused-revision reused])
        missing (update-in s [:mission :rows] subvec 1)
        built (split/split-row initial (assoc-in plan [:parts 0] (built-part a)))
        built-reply [:fill "Show true" (dissoc (second (:built (built-part a))) :cost) [] nil]]
    (is (= expected (:saved (click/click view s reused))))
    (is (= {:saved expected} (split/work view ledger reused)))
    (is (= (click/actions view s) (click/actions view expected)))
    (doseq [[saved reply reason] [[s (assoc reused 1 "wrong") :reused-revision]
                                  [s (assoc reused 3 ["other"]) :reused-revision]
                                  [missing reused :reused-revision]
                                  [s (assoc-in reused [2 :hole-id] "B") :wrong-row]
                                  [(:saved built) built-reply :reused-revision]]]
      (is (= (update saved :trail conj [:rejected action reason reply])
             (click/apply view saved action reply))))
    (let [sibling (-> plan (assoc-in [:parts 0 :feasibility :artifact-revision] "A-only")
                      (assoc-in [:parts 0 :vote :evidence :artifact-revision] "A-only"))
          state (:saved (split/split-row initial sibling))
          refused (split/split-row initial (assoc plan :review nil))
          other (assoc-in (:saved refused) [:mission :rows 0] (get-in s [:mission :rows 0]))]
      (is (= [true] (mapv :accepted (:splits state))))
      (is (= :fill (first (peek (:trail (click/apply view state action reused))))))
      (is (= :fill (first (peek (:trail (click/apply view other action reused)))))))))

(deftest rejoin-only-complete-dependencies
  ;; restored, absent, joined, joinedPart and canRejoin. Independently
  ;; supplied tables can have a goal outside the parts' union.
  (let [s (:saved (split/split-row initial plan))
        row (fn [id needs] (assoc (assoc-in whole [:hole :id] id) :needs needs))
        all (row "all" ["B" "A" "B" "outside" "outside"])
        some (row "some" ["A" "A"])
        part (row "A" ["A" "B"])
        ready (-> s (assoc-in [:mission :stated] #{true false})
                  (update-in [:mission :rows] into [all some]))
        restored (click/restored ready plan)]
    (is (= ready (click/restored ready (assoc plan :parts [a (assoc b :id "missing")]))))
    (is (= (click/restore-completed (assoc-in ready [:splits 0 :accepted] false))
           (assoc-in ready [:splits 0 :accepted] false)))
    (is (= (row "all" ["initial" "outside"]) (click/joined ready plan all)))
    (is (= some (click/joined ready plan some)))
    (is (= part (click/joined ready plan part)))
    (is (= [nil nil nil ["initial" "outside"] ["A" "A"]]
           (mapv #(when (seq (:needs %)) (:needs %)) (get-in restored [:mission :rows]))))
    (is (= restored (click/restored restored plan) (click/restore-completed restored)))
    ;; restoredDistinct assumes the parent goal differs from every
    ;; current goal. Here the two Boolean parts have that separation.
    (let [separate (assoc-in s [:mission :stated] #{true false})]
      (is (fit/distinct-goals? (:mission separate)))
      (is (fit/distinct-goals? (:mission (click/restored separate plan)))))
    (is (= (:trail ready) (:trail restored)))
    (is (= (:splits ready) (:splits restored)))
    (doseq [goal [#{} #{true false :uncovered}]]
      (let [changed (assoc-in ready [:mission :want-of "initial"] goal)]
        (is (not (click/can-rejoin? changed plan)))
        (is (= all (click/joined changed plan all)))
        (is (= all (get-in (click/restored changed plan) [:mission :rows 3])))))))

(deftest nested-both-at-once
  ;; Nested.stages, parentsFilled and V-LEAN-105 §5. B, X, Y are
  ;; valid direct writes. Only X, Y, B is the standalone choice order.
  (let [two (split/split-row (split/split-row nested-start outer-plan) inner-plan)
        s (:saved two)
        run (fn [parts] (reductions (fn [state part]
                                     (click/apply view state [:attempt-fill (:id part)] (pass part)))
                                   s parts))
        [before first-b next-x final] (run [nested-b nested-x nested-y])
        rows #(get-in % [:mission :rows])
        ids #(mapv (fn [r] (get-in r [:hole :id])) (rows %))]
    (is (= ["X" "Y" "B"] (ids before) (ids first-b) (ids next-x)))
    (is (= ["initial" "A" "X" "Y" "B"] (ids final)))
    (is (= (rows final) (rows (last (run [nested-x nested-y nested-b])))))
    (is (= [177147/198860 19683/19886 243/244 162/163 9/10] (mapv :belief (rows final))))
    (is (= (:splits before) (:splits final)))
    (is (= (get-in before [:mission :want-of]) (get-in final [:mission :want-of])))
    (is (= (get-in before [:mission :stated]) (get-in final [:mission :stated])))
    (doseq [[old new] (partition 2 1 [before first-b next-x final])]
      (let [added (- (count (rows new)) (count (rows old)))]
        (is (apply distinct? (ids new)))
        (is (= (ids old) (drop added (ids new))))
        (is (every? #{"initial" "A"} (take added (ids new))))
        (is (= (mapv #(get-in % [:hole :typing :statement]) (rows old))
               (mapv #(get-in % [:hole :typing :statement]) (drop added (rows new)))))))))

(deftest restored-either
  ;; Nested.doneRows, hasParent, eitherOrder and restoredEither.
  ;; C's goal is supplied by A and B, without a third attempt.
  (let [outside (-> whole (assoc-in [:hole :id] "C") (assoc :belief 1/10)
                    (assoc-in [:hole :typing :statement] "C"))
        start (-> initial (update-in [:saved :mission :rows] conj outside)
                  (assoc-in [:saved :mission :want-of] {"initial" #{0 1} "C" #{2 3}}))
        p (plan-for whole "Combine the facts" #{0 1 2 3} [(assoc a :goal #{0 1 2}) (assoc b :goal #{3})])
        installed (:saved (split/split-row start p))
        run (fn [parts] (reduce (fn [state part]
                                 (click/apply view state [:attempt-fill (:id part)] (pass part)))
                               installed parts))
        done (run [a b])]
    (is (= (:mission done) (:mission (run [b a]))))
    (is (= ["initial" "A" "B" "C"] (mapv #(get-in % [:hole :id]) (get-in done [:mission :rows]))))
    (is (= [] (get-in done [:mission :rows 3 :needs])))
    (is (= 81/100 (get-in done [:mission :rows 0 :belief])))
    (is (= #{0 1 2 3} (click/finish done)))
    (is (click/delivered done))
    (is (click/settled? done (get-in done [:mission :rows 3])))
    (is (= [:stop] (click/actions view done)))
    (is (= done (click/restored done p)))))

(deftest passing-fill-only
  ;; Independently supplied facts settle an open installation. Test the
  ;; fill trigger on an unrelated row with the parent still absent.
  (let [p plan
        complete (assoc-in (:saved (split/split-row initial p)) [:mission :stated] #{true false})
        other (assoc-in (get-in fixture/typed [:mission :rows 0]) [:hole :id] "other")
        s (-> complete (update-in [:mission :rows] conj other)
              (assoc-in [:mission :want-of "other"] #{:other}))
        action [:attempt-fill "other"]
        report (assoc-in fixture/report [1 :row] "other")
        failed (assoc-in fixture/failing [2 :hole-id] "other")
        passed (assoc-in fixture/passing [2 :hole-id] "other")
        typed (assoc fixture/fitted :splits (:splits complete))]
    (is (click/complete? s p))
    (is (click/absent? s p))
    (doseq [after [(click/apply view s action failed)
                   (click/apply view s action report)
                   (click/apply view s action :nothing)
                   (click/append-return s [["other" [:not-better]]] false)
                   (:saved (click/resume fixture/revised-input nil s))]]
      (is (click/absent? after p)))
    (let [after (click/apply fixture/view typed fixture/typing fixture/accept)]
      (is (= (:splits typed) (:splits after)))
      (is (= :typed (get-in after [:mission :rows 0 :hole :typing :kind])))
      (is (= 1 (count (get-in after [:mission :rows])))))
    (is (not (click/absent? (click/apply view s action passed) p)))))

(deftest parent-typing-belief
  ;; V-LEAN-106 §6. The saved row, not the split vote or its view,
  ;; determines whether the old judgment counts.
  (let [old (click/apply fixture/view fixture/fitted fixture/typing fixture/decline)
        start (assoc-in initial [:saved :trail] (:trail old))
        installed (split/split-row start plan)
        s (:saved installed)
        done (:saved (split/work view (split/work view installed (pass a)) (pass b)))]
    (is (= 1/10 (click/typing-belief (:saved start) "initial")))
    (is (= 1/2 (click/typing-belief s "initial")))
    (is (= 1/2 (click/typing-belief s "A") (click/typing-belief s "B")))
    (is (= 1/10 (click/typing-belief done "initial")))
    (is (= 81/100 (click/prior done fixture/fill)))))


(deftest owed-and-parts
  (let [v fixture/view
        row (get-in listed-start [:mission :rows 0])
        fitted (click/apply v listed-start fixture/fitting
                            [:fit [[narrow-pattern "One fact" click/fit-yes]]])
        refused (refuse-one listed-start)
        held (assoc-in fitted [:mission :stated] #{false})
        lost (assoc-in held [:mission :stated] #{})
        covers-held (assoc-in fitted [:mission :stated] #{true})
        outside (assoc-in fitted [:mission :want-of "initial"] #{:x :y})
        single (assoc-in fitted [:mission :want-of "initial"] #{true})
        partial (assoc-in refused [:trail 2 5] #{true :extra})]
    (is (= #{true} (click/owed held row)))
    (is (= [fixture/typing :stop] (click/actions v held)))
    (is (= [fixture/fitting :stop] (click/actions v lost)))
    (is (= [] (click/in-hand-parts v held row) (click/in-hand-parts v covers-held row)
           (click/in-hand-parts v outside row) (click/in-hand-parts v single row)))
    (is (not (click/may-split? v outside row)))
    (is (not (click/may-split? v single row)))
    (is (click/may-split? v lost row))
    (is (= [] (click/narrow v (assoc-in refused [:mission :stated] #{true}) row)))
    (is (= #{true} (last (first (click/narrow v (assoc-in partial [:mission :stated] #{:extra}) row)))))
    (is (= [fixture/writing] (click/offer v (click/apply v fitted fixture/fitting fixture/none-answer) row)))))

;; LifecycleLemmaNames. Direct ledger checks use two names only where stated.
(defn lemma-start [goal]
  {:saved {:mission (assoc example/mission :rows [(assoc-in whole [:hole :typing :statement] "T")]
                          :want-of {"initial" goal})
           :trail [] :splits []}})

(defn lemma-outer [ledger]
  (let [saved (:saved ledger)
        parent (click/find-row saved "initial")
        target (get-in saved [:mission :want-of "initial"])]
    (plan-for parent "T using L" target
              [(part "L" "L" #{1} 1/10)
               (assoc (part "T" "T using L" target 1/10) :needs ["L"])])))

(defn lemma-miss [ledger]
  (let [installed (:saved (split/split-row ledger (lemma-outer ledger)))]
    (click/apply view installed [:attempt-fill "L"]
                 [:not-done {:row "L" :statement "L" :worker "worker" :reason "Need L1"
                             :receipt "first" :assumptions []}])))

(defn lemma-inner [saved]
  (let [parent (click/find-row saved "L")
        proposal (plan-for parent "L using L1" #{1}
                           [(part "L1" "L1" #{2} 11/20)
                            (assoc (part "stepL" "L using L1" #{1} 2/11) :needs ["L1"])])]
    (-> proposal
        (assoc :name "inner" :source {1 [:mission]})
        (assoc-in [:fit 0 :square] {:if #{1} :however #{1} :because #{1} :then #{1}})
        (assoc-in [:fit 0 :cite] {1 {:start-byte 0 :end-byte 4}}))))

(defn lemma-view [proposal]
  {:text "Both" :text-hash "hash" :library [(fixture/listing (get-in proposal [:fit 0 :pattern]))]})

(deftest lemma-names
  (let [start (lemma-start #{0})
        outer (lemma-outer start)
        missed (lemma-miss start)
        inner (lemma-inner missed)
        v (lemma-view inner)
        old {:saved missed}
        two (:saved (split/split-row old inner 2))
        finish-part (fn [s part]
                      (click/apply v s [:attempt-fill (:id part)] (pass part)))
        one (finish-part two (first (:parts inner)))
        middle (finish-part one (last (:parts inner)))
        finished (finish-part middle (last (:parts outer)))]
    (is (= 1 (split/spare-names)))
    (is (split/accepts? start outer))
    (is (= #{0} (split/row-facts (:saved start))))
    (is (= #{0 1} (split/part-facts-of outer) (split/row-facts missed)))
    (is (= #{1} (split/reserved-names missed)))
    (is (= #{2} (split/new-names missed inner)))
    (is (= [#{0}] (split/ancestral-goals old "L")))
    (is (split/inherited-names? missed inner))
    (is (= 1/10 (click/prior missed [:attempt-fill "L"])))
    (is (= [11/20 2/11] (split/shares 1/10 2) (mapv :share (:parts inner))))
    (is (= #{:names} (:failed (split/eligibility old inner))))
    (is (not (split/accepts? old inner)))
    (is (split/accepts? old inner 2))
    (is (= [true true] (mapv :accepted (:splits two))))
    (is (= ["L1" "stepL" "T"] (mapv #(get-in % [:hole :id]) (get-in two [:mission :rows]))))
    (is (= ["L1" "stepL"] (:needs (click/find-row two "T"))))
    (is (= [11/12 2/3] (mapv :belief (take 2 (get-in two [:mission :rows])))))
    (is (= 99/100 (:belief (click/find-row one "L1"))))
    (is (= 18/19 (:belief (click/find-row middle "stepL"))))
    (is (= 891/950 (:belief (click/find-row middle "L"))))
    (is (= ["L"] (:needs (click/find-row middle "T"))))
    (is (= 9/10 (:belief (click/find-row finished "T"))))
    (is (= 8019/9500 (:belief (click/find-row finished "initial"))))
    (is (= ["initial" "L" "L1" "stepL" "T"]
           (mapv #(get-in % [:hole :id]) (get-in finished [:mission :rows]))))
    (is (= #{1 2} (split/reserved-names middle) (split/reserved-names finished)))
    (is (= #{0 1 2} (click/finish finished)))
    (is (click/delivered finished))
    (is (not (fit/distinct-goals? (:mission finished))))))

(deftest inherited-name-at-live-limit
  ;; V-LEAN-140 §4. The original goal already names 2.
  (let [start (lemma-start #{0 2})
        missed (lemma-miss start)
        inner (lemma-inner missed)]
    (is (split/accepts? start (lemma-outer start)))
    (is (= #{1} (split/reserved-names missed)))
    (is (= #{} (split/new-names missed inner)))
    (is (split/names-ok? missed inner))
    (is (split/accepts? {:saved missed} inner))
    (is (= [true true] (mapv :accepted (:splits (:saved (split/split-row {:saved missed} inner))))))))

(deftest inference-exception
  (let [start (lemma-start #{0})
        outer (lemma-outer start)
        first-part (first (:parts outer))
        last-part (last (:parts outer))
        no-need (assoc-in outer [:parts 1 :needs] [])
        early (assoc outer :parts [(assoc last-part :needs ["L"]) first-part])
        another (assoc-in (get-in start [:saved :mission :rows 0]) [:hole :id] "other")
        other (-> start (update-in [:saved :mission :rows] conj another)
                  (assoc-in [:saved :mission :want-of "other"] #{0}))
        inherited (-> other (assoc-in [:saved :mission :want-of "other"] #{2})
                      (assoc-in [:saved :mission :rows 0 :needs] ["other"]))
        inherited-draft (assoc no-need :parent (get-in inherited [:saved :mission :rows 0]))
        installed (split/split-row start outer)
        saved (:saved installed)
        repeated (plan-for (click/find-row saved "T") "Again" #{0}
                           [(part "X" "X" #{2} 3/4)
                            (assoc (part "Y" "Y" #{0} 2/3) :needs ["X"])])]
    (is (split/accepts? start outer))
    (is (= ["other"] (:needs (split/child inherited-draft (last (:parts inherited-draft))))))
    (doseq [[ledger p index] [[start no-need 1] [start early 0] [other outer 1]
                               [inherited inherited-draft 1]]]
      (is (not (split/accepts? ledger p)))
      (is (= #{:current-goal} (get-in (split/eligibility ledger p) [:parts index :failed]))))
    (is (= [#{0}] (split/ancestral-goals installed "T")))
    (is (= #{:ancestor-goal} (get-in (split/eligibility installed repeated 2) [:parts 1 :failed])))
    (is (not (split/accepts? installed repeated 2)))))
(deftest single-miss
  ;; singleMiss is a witness. listedAsk still requires the live list,
  ;; the correct row and text, and permission to work.
  (let [one (assoc-in conditions [:conditions 1 :ticked] true)
        start (:saved (click/resume (first start/fixtures) nil nil one))
        row (get-in start [:mission :rows 0])
        v fixture/view
        pattern (assoc narrow-pattern :square {:if #{} :however #{false} :because #{} :then #{false}}
                       :cite {false {:start-byte 0 :end-byte 14}})
        fitted (click/apply v start fixture/fitting [:fit [[pattern "One fact" click/fit-yes]]])
        refused (click/apply v fitted fixture/typing
                             [:typing pattern "One fact" "receipt" :adequate #{} ""])
        typing-only (assoc refused :trail [(first (:trail refused)) (peek (:trail refused))])
        full (click/apply v start fixture/fitting [:fit [[narrow-pattern "Both" click/fit-yes]]])
        typed (assoc-in fitted [:mission :rows 0 :hole :typing] {:kind :typed :statement "Old"})
        without (assoc fitted :trail [(peek (:trail fitted))])]
    (is (= "Name" (get-in (split/from-list row one) [:hole :typing :statement])))
    (is (= "Name\nrequired." (get-in (split/from-list row conditions) [:hole :typing :statement])))
    (is (= #{true} (get-in fitted [:trail 1 3])))
    (is (= #{true} (get-in refused [:trail 2 4])))
    (is (not (split/can-ask? v start row)))
    (doseq [s [fitted refused typing-only]]
      (is (click/single-miss-witness? v s row))
      (is (split/single-miss? v s row))
      (is (split/can-ask? v s row))
      (is (not (click/may-split? v s row)))
      (is (= [[:ask-split "initial"]] (split/split-offers v s row))))
    (is (click/single-miss-witness? v without row))
    (doseq [s [start without typed full
               (assoc-in fitted [:trail 1 3] nil)
               (assoc-in fitted [:trail 1 3] #{})
               (assoc-in fitted [:trail 1 1 :row] "other")
               (assoc-in fitted [:trail 1 1 :text-hash] "old")
               (assoc-in fitted [:trail 1 1 :then] #{true})
               (assoc-in fitted [:trail 1 1 :judgment] fixture/negative-fit)
               (assoc-in fitted [:trail 1 2] :does-not)
               (assoc-in fitted [:mission :stated] #{true})
               (assoc-in fitted [:mission :rows 0 :scope] :set-aside)
               (assoc-in fitted [:mission :rows 0 :hole :resolver] {:kind :operator})
               (assoc-in fitted [:mission :rows 0 :hole :place :reading :content-sha256] "old")
               (assoc-in fitted [:mission :want-of "initial"] #{true false})
               (assoc-in typing-only [:trail 1 1 :observation :evidence :artifact-revision] "old")]]
      (let [r (get-in s [:mission :rows 0])]
        (is (false? (split/single-miss? v s r)))
        (is (false? (split/can-ask? v s r)))))
    (is (not (split/single-miss? (assoc v :text-hash "old") fitted row)))
    (is (not (split/single-miss? v (assoc-in fitted [:mission :rows] []) row)))))

(deftest ended-splits-stay-in-history
  ;; endedRestored, skipped, and the historical reserve.
  (let [installed (:saved (split/split-row initial plan))
        entry (first (:splits installed))
        retired (-> installed
                    (assoc-in [:splits 0 :ended] true)
                    (assoc-in [:mission :stated] #{true false}))
        old (update-in installed [:splits 0] dissoc :ended)]
    (is (click/active? entry))
    (is (= retired (click/restored retired plan) (click/restore-completed retired)
           (split/read-all {:saved retired}) (split/at-entry {:saved retired} -1)))
    (is (not (split/ancestor? {:saved retired} "initial" "A")))
    (is (split/ancestor? {:saved installed} "initial" "A"))
    (is (= (split/used {:saved installed}) (split/used {:saved retired})))
    (is (= [:split-ended 0] (click/save-error old)))
    (is (= {:refusal [:split-ended 0]} (click/actions view old)))))

(deftest returned-needs-follow-the-current-division
  ;; returnKnown, returnFree and the latest-active rule. The supplied
  ;; history includes two accepted entries for A to distinguish the test.
  (let [a-parent (assoc-in whole [:hole :id] "A")
        t {:accepted true :ended false :proposal {:parent a-parent :parts [{:id "T"}]}}
        z {:accepted true :ended false :proposal {:parent a-parent :parts [{:id "Z"} {:id "W"}]}}
        x {:accepted true :ended false
           :proposal {:parent (assoc-in whole [:hole :id] "Z") :parts [{:id "X"}]}}
        row (assoc whole :needs ["A"])
        saved (-> (:saved initial)
                  (assoc-in [:mission :rows] [])
                  (assoc :splits [t z x]))
        updated (click/return-needs saved row)
        with-a (assoc-in saved [:mission :rows] [a-parent])]
    (is (= (assoc row :needs ["X" "W"]) updated))
    (is (= row (click/return-needs with-a row)))
    (is (= (assoc row :needs nil) (click/return-needs saved (assoc row :needs nil))))))

(deftest taken-name-stops-a-pending-draft
  (let [draft (split/draft plan)
        saved (:saved initial)
        ready (assoc saved :trail [[:proposals "initial" (:text-hash view) [draft]]])
        ended (assoc ready :splits [{:proposal (assoc plan :name "other")
                                     :accepted true :ended true}])]
    (is (= [draft] (split/pending view ready "initial")))
    (is (empty? (split/pending view ended "initial")))
    (is (= (:trail ready) (:trail ended)))))
