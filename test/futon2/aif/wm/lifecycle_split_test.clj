(ns futon2.aif.wm.lifecycle-split-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as fixture]
            [futon2.aif.wm.lifecycle-first-fit :as fit]
            [futon2.aif.wm.lifecycle-first-fit-test :as example]
            [futon2.aif.wm.lifecycle-split :as split]))

;; LifecycleSplit.Example.initial, whole, a, b and plan.
(def whole (-> example/typed-row
               (assoc :belief 1/100)
               (assoc-in [:hole :typing :statement] "Show both facts")))
(def initial {:saved {:mission (assoc example/mission :rows [whole]
                                      :want-of {"initial" #{true false}})
                      :trail []}
              :splits []})
(def a {:id "A" :statement "Show true" :resolver {:kind :agent :identity "agent"}
        :goal #{true} :share 1/10 :vote :adequate})
(def b {:id "B" :statement "Show false" :resolver {:kind :agent :identity "agent"}
        :goal #{false} :share 1/10 :vote :adequate})
(def plan {:parent whole :proposer "author" :assembly "Together the two facts exhaust Bool"
           :review fixture/pass :parts [a b]})

(defn- pass [part]
  [:fill (:statement part) (assoc fixture/pass :hole-id (:id part))])

(defn- with-parent [parent]
  [(assoc-in initial [:saved :mission :rows 0] parent) (assoc plan :parent parent)])

(deftest accepted-plan
  ;; acceptedPlan, controls, listed, unchanged and keepsGoals.
  (let [result (split/split initial plan)
        saved (:saved result)]
    (is (= #{} (:failed (split/eligibility initial plan))))
    (is (split/approved? plan))
    (is (split/accepts? initial plan))
    (is (= 1/100 (split/before plan)))
    (is (= 1/4 (split/after plan)))
    (is (= 1/2 (split/posterior a) (split/posterior b)))
    (is (= [{:original (:saved initial) :proposal plan :accepted true :posteriors [1/2 1/2]}]
           (:splits result)))
    (is (= {"initial" #{true false} "A" #{true} "B" #{false}} (get-in saved [:mission :want-of])))
    (is (= [] (:trail saved)))
    (is (fit/distinct-goals? (:mission saved)))
    (is (split/check initial plan (edn/read-string (pr-str result))))
    (doseq [changed [(assoc-in result [:splits 0 :proposal :parts 0 :share] 1/4)
                     (assoc-in result [:splits 0 :proposal :parts 0 :vote] :inadequate)
                     (assoc-in result [:splits 0 :posteriors 1] 1/10)
                     (assoc-in result [:saved :mission :rows 1 :belief] 1/10)]]
      (is (false? (split/check initial plan changed))))))

(deftest rows-and-scores
  ;; rows, scores, secondScores, deliveredBoth, filled_iff and heldFacts.
  (let [ledger (split/split initial plan)
        saved (:saved ledger)
        rows [{:hole {:id "A" :place (:place example/hole)
                      :resolver {:kind :agent :identity "agent"}
                      :typing {:kind :typed :statement "Show true"}}
               :scope :in-scope :needs [] :belief 1/2}
              {:hole {:id "B" :place (:place example/hole)
                      :resolver {:kind :agent :identity "agent"}
                      :typing {:kind :typed :statement "Show false"}}
               :scope :in-scope :needs [] :belief 1/2}]
        decision (click/choose saved)
        scores (fixture/by-action decision)]
    (is (= rows (get-in saved [:mission :rows])))
    (is (= 1/4 (split/belief saved plan)))
    (is (= #{[:attempt-fill "A"] [:attempt-fill "B"]} (:tied decision)))
    (is (= [:attempt-fill "A"] (:selected decision)))
    (is (= :valid (get-in decision [:certificate :run])))
    (doseq [id ["A" "B"]]
      (is (fixture/encloses? (:g (scores [:attempt-fill id])) 1.6468388133737677)))
    (is (fixture/encloses? (:g (scores :stop)) 2.70805020110221))
    ;; Lean permits either first minimiser. Use apply for both orders,
    ;; then work for the unique remaining action.
    (doseq [[i first-part last-part] [[0 a b] [1 b a]]]
      (let [half (click/apply saved [:attempt-fill (:id first-part)] (pass first-part))
            second-choice (click/choose half)
            remaining [:attempt-fill (:id last-part)]
            result (split/work (assoc ledger :saved half) (pass last-part))
            done (:saved result)]
        (is (= (-> rows (assoc-in [i :belief] 9/10) (assoc-in [i :hole :typing :kind] :filled))
               (get-in half [:mission :rows])))
        (is (= 9/20 (split/belief half plan)))
        (is (false? (split/complete? half plan)))
        (is (= whole (split/parent-now half plan)))
        (is (= half (split/restored half plan)))
        (is (= remaining (:selected second-choice)))
        (is (fixture/encloses? (:g ((fixture/by-action second-choice) remaining)) 1.6468388133737677))
        (is (= (:splits ledger) (:splits result)))
        (is (click/delivered done))
        (is (split/complete? done plan))
        (is (= #{true false} (fit/facts (:mission done))))
        (is (= 81/100 (split/belief done plan)))
        (is (= [(-> whole (assoc :belief 81/100) (assoc-in [:hole :typing :kind] :filled))]
               (get-in (split/restored done plan) [:mission :rows])))
        (is (= (:trail done) (:trail (split/restored done plan))))))
    (is (= [:fill :fill] (mapv first (get-in (-> ledger (split/work (pass a))
                                                  (split/work (pass b))) [:saved :trail]))))))

(deftest refusals
  ;; controls, unjudged, selfJudged, rejected and approved.
  (doseq [[p reason posteriors] [[(assoc plan :review nil) :review [1/10 1/10]]
                                  [(assoc plan :review fixture/mismatch) :value [1/2 1/2]]
                                  [(assoc-in plan [:parts 1 :vote] :inadequate) :votes [1/2 1/82]]
                                  [(assoc-in plan [:parts 1 :vote] nil) :votes [1/2 1/10]]
                                  [(assoc-in plan [:review :judge] "author") :independent [1/2 1/2]]
                                  [(assoc-in plan [:review :evidence] :author-assertion) :independent [1/2 1/2]]
                                  [(assoc-in plan [:review :author] "other") :author [1/2 1/2]]
                                  [(assoc-in plan [:review :judge] "") :judge [1/2 1/2]]
                                  [(assoc-in plan [:review :hole-id] "other") :hole-id [1/2 1/2]]
                                  [(assoc-in plan [:review :instrument :revision] "other") :instrument [1/2 1/2]]]]
    (let [result (split/split initial p)]
      (is (= #{reason} (:failed (split/eligibility initial p))))
      (is (false? (split/approved? p)))
      (is (= (:saved initial) (:saved result)))
      (is (= [{:original (:saved initial) :proposal p :accepted false :posteriors posteriors}]
             (:splits result)))
      (is (split/check initial p result))))
  (is (= 1/100 (split/after (assoc plan :review nil))))
  (is (= 1/164 (split/after (assoc-in plan [:parts 1 :vote] :inadequate)))))

(deftest mixed-and-rise
  ;; mixed and rise. An increase alone does not grant approval.
  (let [[ledger p] (with-parent (assoc whole :belief 9/10000))
        mixed (assoc p :parts [(assoc a :share 1/1000) (assoc b :share 9/10 :vote :inadequate)])]
    (is (= 9/10000 (split/before mixed)))
    (is (= 1/224 (split/after mixed)))
    (is (= #{:votes} (:failed (split/eligibility ledger mixed))))
    (is (false? (split/accepts? ledger mixed))))
  (doseq [endpoint [0 1]]
    (let [[ledger p] (with-parent (assoc whole :belief endpoint))
          proposal (assoc p :parts [(assoc a :share endpoint) (assoc b :share 1)])]
      (is (= #{} (:failed (split/eligibility ledger proposal))))
      (is (= endpoint (split/before proposal) (split/after proposal)))
      (is (false? (split/accepts? ledger proposal)))
      (is (= false (get-in (split/split ledger proposal) [:splits 0 :accepted]))))))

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
             [initial (assoc plan :assembly "") :assembly]
             [initial (-> plan (assoc :proposer "") (assoc-in [:review :author] "")) :proposer]
             [(update-in initial [:saved :mission :rows] conj whole) plan :unique]
             [(assoc-in initial [:saved :mission :want-of "initial"] #{true :extra})
              (assoc plan :parts [(assoc a :share 1/100 :goal #{true :extra :more})]) :size]
             [initial (assoc-in plan [:parts 1 :id] "A") :ids]
             [initial (assoc plan :parts [(assoc a :goal #{true false :extra})
                                          (assoc b :goal #{true false :extra})]) :distinct]
             [initial (assoc-in plan [:parts 1 :goal] #{:other}) :covers]
             [(-> initial (update-in [:saved :mission :rows] conj other)
                  (assoc-in [:saved :mission :want-of "other"] #{true})) plan :parts]]]
      (is (= #{reason} (:failed (split/eligibility ledger p))))
      (is (= (:saved ledger) (:saved (split/split ledger p))))))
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
                   (get-in (split/split ledger reserved) [:saved :mission :rows])))))))

(deftest malformed
  ;; Proposal versus Valid. A malformed carrier adds no Entry.
  (doseq [bad [nil (dissoc plan :review) (assoc plan :extra 1)
               (assoc-in plan [:parts 0 :share] 0.1)
               (assoc-in plan [:parts 0 :vote] :other)
               (assoc-in plan [:parts 0 :goal] [true])
               (assoc-in plan [:parent :hole :typing] {:kind :typed})
               (assoc-in plan [:parent :hole :place :reading] {})
               (assoc-in plan [:review :evidence] :other)]]
    (is (= {:error :invalid-proposal} (split/eligibility initial bad)))
    (is (= (assoc initial :error :invalid-proposal) (split/split initial bad))))
  (is (= (assoc initial :error :invalid-verdict) (split/work initial [:fill])))
  (with-redefs [click/choose (constantly {:build-error :uncertified :saved (:saved initial)})]
    (is (= (assoc initial :build-error :uncertified) (split/work initial :nothing)))))

(deftest history
  ;; mentioned, used, rejected and ancestor. A refusal reserves A and B
  ;; even though no child is installed.
  (let [rejected (split/split initial (assoc plan :review nil))
        trail [[:typing example/accepted]
               [:fill "old" (assoc fixture/pass :hole-id "spent") 1/2 9/10]
               [:rejected [:attempt-fill "asked"] (pass a)]
               [:rejected [:type-hole "chosen"] (example/verdict :adequate)]
               [:rejected :stop :nothing]]
        history (assoc-in initial [:saved :trail] trail)]
    (is (= ["initial" "initial" "A" "B"] (split/used rejected)))
    (is (= ["initial" "initial" "initial" "initial" "spent" "asked" "A" "chosen" "initial"]
           (split/used history)))
    (is (= #{:used} (get-in (split/eligibility rejected plan) [:parts 1 :failed])))
    (is (= #{:used} (get-in (split/eligibility history (assoc-in plan [:parts 0 :id] "spent"))
                            [:parts 0 :failed])))
    (is (false? (split/ancestor? rejected "initial" "A")))
    (is (false? (split/ancestor? rejected "initial" "initial")))))

(deftest row-order
  ;; agreesWithSplit, unchanged and keepsGoals.
  (let [left (assoc-in whole [:hole :id] "left")
        right (assoc-in whole [:hole :id] "right")
        ledger (-> initial
                   (assoc-in [:saved :mission :rows] [left whole right])
                   (assoc-in [:saved :mission :want-of "left"] #{:left})
                   (assoc-in [:saved :mission :want-of "right"] #{:right}))
        mission (get-in (split/split ledger plan) [:saved :mission])]
    (is (= ["left" "A" "B" "right"] (mapv #(get-in % [:hole :id]) (:rows mission))))
    (is (= [left right] [(first (:rows mission)) (last (:rows mission))]))
    (is (= #{:left} (get-in mission [:want-of "left"])))
    (is (= #{:right} (get-in mission [:want-of "right"])))
    (is (fit/distinct-goals? mission))))

(deftest nested
  ;; V-LEAN-60 answer 4. Completion is direct, and work never restores A.
  (let [ledger (assoc-in initial [:saved :mission :want-of "initial"] #{0 1 2})
        outer (assoc plan :parts [(assoc a :goal #{0 1}) (assoc b :goal #{2})])
        first-split (split/split ledger outer)
        x (assoc a :id "X" :goal #{0} :share 1/2)
        y (assoc b :id "Y" :goal #{1} :share 1)
        inner (assoc plan :parent (get-in first-split [:saved :mission :rows 0])
                     :review (assoc fixture/pass :hole-id "A") :parts [x y])
        nested (split/split first-split inner)
        state (:saved nested)
        deeper (assoc plan :parent (first (get-in state [:mission :rows]))
                      :review (assoc fixture/pass :hole-id "X")
                      :parts [(assoc a :id "K" :goal #{0 1 2} :share 9/10)
                              (assoc b :id "L" :goal #{3} :share 1)])
        ;; An arbitrary ledger can retain a refused proposal naming A.
        ;; Keep the same active rows to isolate the ancestry condition.
        refused (split/split ledger (assoc outer :review nil))
        rejected-edge (assoc-in nested [:splits 0] (first (:splits refused)))]
    (is (= [true true] (mapv :accepted (:splits nested))))
    (is (= [9/10 1 1/2] (mapv :belief (get-in state [:mission :rows]))))
    (is (split/ancestor? nested "initial" "X"))
    (is (false? (split/ancestor? nested "X" "initial")))
    (is (= #{:ancestor-goal} (get-in (split/eligibility nested deeper) [:parts 0 :failed])))
    (is (false? (split/ancestor? rejected-edge "initial" "X")))
    (is (= #{} (:failed (split/eligibility rejected-edge deeper))))
    (let [done (reduce (fn [s part] (click/apply s [:attempt-fill (:id part)] (pass part)))
                       state [x y (second (:parts outer))])]
      (is (click/delivered done))
      (is (split/complete? done inner))
      (is (false? (split/complete? done outer)))
      (is (= 9/20 (split/belief done outer)))
      (is (= whole (split/parent-now done outer)))
      (is (= done (split/restored done outer))))))

(deftest settled-part
  ;; LifecycleSplit.complete, parentNow, filled_iff and heldFacts.
  ;; V-LEAN-62 answer 8 is a calculation, not a Lean instance.
  (let [parent (assoc whole :belief 1/1000)
        ledger (-> initial
                   (assoc-in [:saved :mission :rows 0] parent)
                   (assoc-in [:saved :mission :want-of "initial"] #{0}))
        proposal (assoc plan :parent parent
                        :parts [(assoc a :goal #{0 1}) (assoc b :goal #{1} :share 1/100)])
        installed (split/split ledger proposal)
        done (:saved (split/work installed (pass a)))
        other (get-in done [:mission :rows 1])
        aside (assoc-in done [:mission :rows 1 :scope] :set-aside)]
    (is (= 1/1000 (split/before proposal)))
    (is (= 1/24 (split/after proposal)))
    (is (= [1/2 1/12] (get-in installed [:splits 0 :posteriors])))
    (is (= [9/10 1/12] (mapv :belief (get-in done [:mission :rows]))))
    (is (= :typed (get-in other [:hole :typing :kind])))
    (is (click/settled? done other))
    (is (= {1 ["A"]} (click/sources done other)))
    (is (= #{0 1} (click/finish done)))
    (is (click/delivered done))
    (is (split/complete? done proposal))
    (is (= 3/40 (split/belief done proposal)))
    (is (= [(-> parent (assoc :belief 3/40) (assoc-in [:hole :typing :kind] :filled))]
           (get-in (split/restored done proposal) [:mission :rows])))
    (is (click/settled? aside (get-in aside [:mission :rows 1])))
    (is (false? (split/complete? aside proposal)))
    (is (= parent (split/parent-now aside proposal)))))
